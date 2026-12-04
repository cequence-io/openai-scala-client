package io.cequence.openaiscala.service

import io.cequence.wsclient.stream.{AsyncCall, AsyncStream, CallRun, NativeCall}

import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.{AtomicBoolean, AtomicReference}
import scala.concurrent.{ExecutionContext, ExecutionContextExecutor, Future, Promise}
import scala.util.control.NonFatal

/**
 * Calls over a transport outside ws-client (since 2.1.0) - an SDK's cancellable future (Vertex
 * AI's gRPC), a blocking HTTP connection (S3 staging), a subprocess (the Claude CLI) - as
 * cancellable leaves: every run starts the work anew, and cancelling the run (interrupting it
 * on ZIO) cancels the work. They are no effect system's own calls: one bridge each on ZIO.
 */
object CancellableCalls {

  /**
   * A call whose every run is `start()`: the run's outcome and the action that cancels it.
   * After a cancel the run fails with a `CancellationException` (unless it ended first).
   */
  def apply[A](
    backend: String
  )(
    start: () => (Future[A], () => Unit)
  ): AsyncCall[A] = {
    val name = backend
    val starter = start
    AsyncCall.fromNative(new NativeCall[A] {
      override def start(): CallRun[A] = {
        val (outcome, cancelAction) = starter()
        val promise = Promise[A]()
        promise.tryCompleteWith(outcome)

        new CallRun[A] {
          override def result: Future[A] = promise.future

          override def cancel(): Unit =
            if (!promise.isCompleted) {
              try cancelAction()
              catch { case NonFatal(_) => () }
              promise.tryFailure(new CancellationException(s"$name call cancelled"))
              ()
            }
        }
      }

      override def backend: String = name
    })
  }

  /**
   * A call over a `Future` of a stream that holds a connection open from the moment it arrives
   * (a preflighted subscription): a run cancelled before the stream arrived releases it once
   * it does - starts it and cancels it at once - instead of leaving its connection open.
   */
  def releasingLateStream[A](
    backend: String
  )(
    open: () => Future[AsyncStream[A]]
  ): AsyncCall[AsyncStream[A]] =
    apply(backend) { () =>
      val stream = open()
      (
        stream,
        () => stream.foreach(late => late.run(_ => ())(CallingThread).cancel())(CallingThread)
      )
    }

  // runs a task on the thread that hands it over - for the release above, which only starts and
  // cancels a stream (its I/O is asynchronous)
  private object CallingThread extends ExecutionContextExecutor {
    override def execute(task: Runnable): Unit = task.run()
    override def reportFailure(cause: Throwable): Unit = ()
  }

  /**
   * Blocking work run on `ec` (inside `blocking`) per run; `body` registers how to cancel it
   * with the hook - e.g. a connection's `disconnect`, which makes its blocked read fail -
   * right before each step it starts (each connection of a multi-step body). A run cancelled
   * before its body starts never starts it, and a registration after the cancel stops the body
   * (see [[CancelHook.onCancel]]).
   */
  def blocking[A](
    backend: String
  )(
    body: CancelHook => A
  )(
    implicit ec: ExecutionContext
  ): AsyncCall[A] =
    apply(backend) { () =>
      val hook = new CancelHook
      val outcome = Future(scala.concurrent.blocking {
        hook.throwIfCancelled() // cancelled while queued: nothing started
        body(hook)
      })
      (outcome, () => hook.cancel())
    }
}

/**
 * Where a [[CancellableCalls.blocking]] body registers its cancel action (since 2.1.0). Each
 * registered action runs at most once: when the run is cancelled while it is the current one,
 * or at once when it is registered after the cancel - and then [[onCancel]] throws, so the
 * body stops before the step it guards. (A cancel landing between a registration and the
 * step's start - a connection's `disconnect` before it connected does nothing - is the
 * remaining, microseconds-wide window.)
 */
final class CancelHook private[service] () {

  private val cancelled = new AtomicBoolean(false)
  private val action = new AtomicReference[Option[() => Unit]](None)

  /**
   * Registers the cancel action of the step about to start (it replaces the previous step's).
   * After the run was cancelled it runs the action and throws a `CancellationException`.
   */
  def onCancel(f: => Unit): Unit = {
    action.set(Some(() => f))
    if (cancelled.get) {
      runPending()
      throw new CancellationException("The call was cancelled.")
    }
  }

  /** Whether the run was cancelled - a body may check it between steps. */
  def isCancelled: Boolean = cancelled.get

  /** Throws a `CancellationException` when the run was cancelled. */
  def throwIfCancelled(): Unit =
    if (cancelled.get)
      throw new CancellationException("The call was cancelled.")

  private[service] def cancel(): Unit = {
    cancelled.set(true)
    runPending()
  }

  // the current action, taken - so each one runs at most once
  private def runPending(): Unit =
    action.getAndSet(None).foreach { f =>
      try f()
      catch { case NonFatal(_) => () }
    }
}
