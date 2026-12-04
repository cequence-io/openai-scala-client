package io.cequence.openaiscala.claudeagent.service.impl

import io.cequence.openaiscala.service.CancellableCalls
import io.cequence.wsclient.stream.AsyncCall
import java.util.concurrent.CancellationException

import io.cequence.openaiscala.claudeagent.JsonFormats
import io.cequence.openaiscala.claudeagent.domain.{
  ClaudeAgentEvent,
  ClaudeAgentProcessExit,
  InterruptResult,
  PermissionDecision
}
import io.cequence.openaiscala.claudeagent.service.ClaudeAgentService
import io.cequence.wsclient.concurrent.Futures
import io.cequence.wsclient.stream.{AsyncBroadcastHub, AsyncStream}
import play.api.libs.json.{JsObject, JsValue, Json}

import java.util.UUID
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.{AtomicBoolean, AtomicReference}
import scala.collection.concurrent.TrieMap
import scala.concurrent.duration.DurationInt
import scala.concurrent.{ExecutionContext, Future, Promise}
import scala.util.{Failure, Success}

/**
 * Default [[ClaudeAgentService]] implementation, wrapping a [[ClaudeAgentProcessTransport]].
 *
 * Runs `transport.rawEvents` exactly once (in the constructor) and broadcasts the parsed
 * [[ClaudeAgentEvent]]s through a hub - this way side effects of processing a raw line
 * (completing a pending control-request promise, updating `sessionId`) happen exactly once no
 * matter how many times callers run `events`.
 */
private[claudeagent] class ClaudeAgentServiceImpl(
  transport: ClaudeAgentProcessTransport
)(
  implicit ec: ExecutionContext
) extends ClaudeAgentService {

  private val controlResponseTimeout = 1.minutes
  private val readyTimeout = 30.seconds

  private val pendingControlRequests = TrieMap.empty[String, Promise[JsValue]]
  private val currentSessionId = new AtomicReference[Option[String]](None)
  private val closed = new AtomicBoolean(false)
  private val pendingLock = new Object
  private val readyPromise = Promise[ClaudeAgentEvent.SystemInit]()

  private val readyFuture: Future[ClaudeAgentEvent.SystemInit] =
    Futures.timeout(
      readyPromise.future,
      readyTimeout,
      new ClaudeAgentProcessException(
        s"Claude process did not emit system/init within $readyTimeout"
      )
    )

  // The live events without the init message, which every run of `events` gets replayed from
  // `ready`. The hub drains: the process's stdout is read and the lifecycle side effects stay
  // active even before (or without) a caller's own subscriber.
  private val liveEvents: AsyncBroadcastHub[ClaudeAgentEvent] =
    AsyncBroadcastHub(
      transport.rawEvents.collect { case obj: JsObject => obj }
        .mapConcat(handleRawEvent)
        .filter(event => !event.isInstanceOf[ClaudeAgentEvent.SystemInit]),
      bufferSize = 256,
      drain = true
    )

  // Not ready is decided once stdout was read to its end (the hub's upstream waits for the
  // process too): an init the process wrote just before exiting is still seen - deciding on
  // the process's exit alone raced the hub reading that line.
  liveEvents.completion.onComplete {
    case Failure(e) =>
      readyPromise.tryFailure(e)

    case Success(_) =>
      transport.completion.foreach { exit =>
        readyPromise.tryFailure(
          new ClaudeAgentProcessException(
            s"Claude process exited before system/init (code ${exit.exitCode.getOrElse("unknown")})"
          )
        )
      }
  }

  override def completion: Future[ClaudeAgentProcessExit] = transport.completion

  override def ready: Future[ClaudeAgentEvent.SystemInit] = readyFuture

  // A run registers with the hub when it starts, so the live events arriving while it waits
  // for the replayed init are buffered for it, not lost.
  override def events: AsyncStream[ClaudeAgentEvent] =
    liveEvents.source(prefix = AsyncStream.future(ready))

  override def sessionId: Option[String] = currentSessionId.get()

  override def send(text: String): Future[Unit] =
    writeWhenReady(JsonFormats.userMessageJson(text, sessionId.getOrElse("")))

  override def sendToolResult(
    toolUseId: String,
    content: String,
    isError: Boolean
  ): Future[Unit] =
    writeWhenReady(
      JsonFormats.toolResultMessageJson(toolUseId, content, isError, sessionId.getOrElse(""))
    )

  override def interrupt(): Future[InterruptResult] = {
    val requestId = UUID.randomUUID().toString

    sendControlRequestAndAwait(
      requestId,
      JsonFormats.controlRequestJson(requestId, "interrupt")
    ).map(json => InterruptResult((json \ "still_queued").asOpt[Seq[String]].getOrElse(Nil)))
  }

  override def respondToolPermission(
    requestId: String,
    decision: PermissionDecision
  ): Future[Unit] =
    // Answers an already-open request initiated BY the CLI - no correlation/timeout needed on
    // our side, we're not waiting on anything.
    transport
      .writeLine(
        JsonFormats.controlResponseJson(
          requestId,
          response = Some(JsonFormats.permissionResultJson(decision))
        )
      )
      .map(_ => ())

  override def sendControlRequest(
    subtype: String,
    payload: JsObject
  ): Future[JsValue] = {
    val requestId = UUID.randomUUID().toString

    sendControlRequestAndAwait(
      requestId,
      JsonFormats.controlRequestJson(requestId, subtype, payload)
    )
  }

  // the control requests as cancellable calls (since 2.1.0): every run sends a new request;
  // cancelling the run stops waiting for its control_response (the CLI may still act on a
  // request already written) - and a request not yet written (the CLI not ready) is never sent
  override def interruptCall(): AsyncCall[InterruptResult] =
    controlRequestCall(JsonFormats.controlRequestJson(_, "interrupt")).map(json =>
      InterruptResult((json \ "still_queued").asOpt[Seq[String]].getOrElse(Nil))
    )

  override def sendControlRequestCall(
    subtype: String,
    payload: JsObject
  ): AsyncCall[JsValue] =
    controlRequestCall(JsonFormats.controlRequestJson(_, subtype, payload))

  private def controlRequestCall(wireJson: String => JsValue): AsyncCall[JsValue] =
    CancellableCalls("claude-cli") { () =>
      val requestId = UUID.randomUUID().toString
      val cancelled = new AtomicBoolean(false)
      val outcome = sendControlRequestAndAwait(requestId, wireJson(requestId), cancelled)
      val cancel = () => {
        // under the lock the registration checks the flag in: it either sees the cancel, or
        // registered the request, which is then failed here
        val pending = pendingLock.synchronized {
          cancelled.set(true)
          pendingControlRequests.remove(requestId)
        }
        pending.foreach(
          _.tryFailure(new CancellationException(s"Control request $requestId cancelled"))
        )
        ()
      }
      (outcome, cancel)
    }

  override def close(): Unit = {
    val pendingToFail = pendingLock.synchronized {
      if (closed.compareAndSet(false, true)) {
        val registered = pendingControlRequests.values.toSeq
        pendingControlRequests.clear()
        registered
      } else
        Nil
    }

    val closedException = new ClaudeAgentProcessException("Claude agent session is closed")
    readyPromise.tryFailure(closedException)
    pendingToFail.foreach(_.tryFailure(closedException))
    transport.shutdown()
    ()
  }

  // -- event pipeline --------------------------------------------------------------------

  private def handleRawEvent(json: JsObject): List[ClaudeAgentEvent] =
    (json \ "type").asOpt[String] match {
      case Some("control_response") =>
        // Answers to a control_request WE sent - complete the matching pending promise (if
        // any); never surfaced as a public event.
        completePendingControlResponse(json)
        Nil

      case _ =>
        val event = JsonFormats.parseEvent(json)
        trackSessionId(event)
        List(event)
    }

  private def completePendingControlResponse(json: JsObject): Unit = {
    val requestIdOpt = (json \ "response" \ "request_id").asOpt[String]
    val subtypeOpt = (json \ "response" \ "subtype").asOpt[String]

    requestIdOpt.foreach { requestId =>
      pendingControlRequests.remove(requestId).foreach { promise =>
        if (subtypeOpt.contains("error"))
          promise.tryFailure(
            new ClaudeAgentControlRequestException(
              (json \ "response" \ "error").asOpt[String].getOrElse("unknown error")
            )
          )
        else
          promise.trySuccess(
            (json \ "response" \ "response").asOpt[JsValue].getOrElse(Json.obj())
          )
      }
    }
  }

  private def trackSessionId(event: ClaudeAgentEvent): Unit = {
    val sessionIdOpt = event match {
      case e: ClaudeAgentEvent.SystemInit    => Some(e.sessionId)
      case e: ClaudeAgentEvent.ResultSuccess => Some(e.sessionId)
      case e: ClaudeAgentEvent.ResultError   => Some(e.sessionId)
      case _                                 => None
    }

    sessionIdOpt.filter(_.nonEmpty).foreach(id => currentSessionId.set(Some(id)))
    event match {
      case init: ClaudeAgentEvent.SystemInit => readyPromise.trySuccess(init)
      case _                                 => ()
    }
  }

  // -- control-request/response correlation -----------------------------------------------

  /**
   * Registers a pending promise for `requestId` BEFORE writing (so a response that arrives
   * fast can never race ahead of the registration), sends `wireJson`, then races the matching
   * `control_response` against the configured timeout. The pending-map entry is removed in
   * every case (success, error response, write failure, or timeout) so it never leaks. A
   * request whose call was `cancelled` before it was registered is neither registered nor
   * written.
   */
  private def sendControlRequestAndAwait(
    requestId: String,
    wireJson: JsValue,
    cancelled: AtomicBoolean = new AtomicBoolean(false)
  ): Future[JsValue] = ready.flatMap { _ =>
    val promise = Promise[JsValue]()
    val refusal = pendingLock.synchronized {
      if (closed.get())
        Some(new ClaudeAgentProcessException("Claude agent session is closed"))
      else if (cancelled.get())
        Some(new CancellationException(s"Control request $requestId cancelled"))
      else {
        pendingControlRequests.put(requestId, promise)
        None
      }
    }

    refusal match {
      case Some(error) =>
        Future.failed(error)

      case None =>
        transport.writeLine(wireJson).failed.foreach(promise.tryFailure)

        Futures
          .timeout(
            promise.future,
            controlResponseTimeout,
            new TimeoutException(
              s"No control_response for request $requestId within $controlResponseTimeout"
            )
          )
          .andThen { case _ =>
            pendingControlRequests.remove(requestId)
          }
    }
  }

  private def writeWhenReady(json: => JsValue): Future[Unit] =
    if (closed.get())
      Future.failed(new ClaudeAgentProcessException("Claude agent session is closed"))
    else
      ready.flatMap { _ =>
        if (closed.get())
          Future.failed(new ClaudeAgentProcessException("Claude agent session is closed"))
        else
          transport.writeLine(json)
      }
}

/**
 * Thrown into a failed `Future` when a `control_response` comes back with `subtype:"error"`.
 */
class ClaudeAgentControlRequestException(message: String) extends RuntimeException(message)
