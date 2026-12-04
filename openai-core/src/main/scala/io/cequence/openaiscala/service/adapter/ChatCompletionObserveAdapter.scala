package io.cequence.openaiscala.service.adapter

import io.cequence.openaiscala.domain.response.{
  AssembledChatCompletion,
  ChatChunk,
  ChatCompletionChunkResponse,
  ChatCompletionResponse,
  ChatToolCompletionResponse
}
import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettings
import io.cequence.openaiscala.domain.settings.ObservationSettingsOps._
import io.cequence.openaiscala.domain.{
  BaseMessage,
  ChatCompletionBatchInfo,
  ChatCompletionBatchRequest,
  ChatCompletionBatchResultItem,
  ChatCompletionObservation,
  ChatCompletionOutcome,
  ChatCompletionTool,
  ObservedChatCall
}
import io.cequence.openaiscala.service.StreamedServiceTypes.OpenAIChatCompletionStreamedService
import io.cequence.openaiscala.service.{
  ChatChunks,
  OpenAIChatCompletionBatchService,
  OpenAIChatCompletionService,
  OpenAIChatCompletionStreamedServiceExtra
}
import io.cequence.wsclient.service.CloseableService
import io.cequence.wsclient.service.adapter.ServiceWrapper
import io.cequence.wsclient.stream.{AsyncCall, AsyncStream, Termination}
import org.slf4j.LoggerFactory

import java.time.Instant
import java.util.concurrent.atomic.{AtomicBoolean, AtomicReference}
import scala.concurrent.{ExecutionContext, Future}
import scala.util.control.NonFatal

/**
 * Observes chat calls (since 2.1.0): one [[ChatCompletionObservation]] per run - see
 * `OpenAIServiceAdapters.chatCompletionObserve`. The observer runs as a call: natively on ZIO
 * (in the caller's fiber), never failing the observed call (a failing observer is logged).
 */
private[adapter] final class ChatCompletionObserving(
  observer: ChatCompletionObservation => AsyncCall[Unit],
  waitForObserver: Boolean
)(
  implicit ec: ExecutionContext
) {

  private val logger = LoggerFactory.getLogger(classOf[ChatCompletionObserving])

  /** A call, its outcome observed once it ended - also when interrupted or timed out. */
  def call[R](
    call: ObservedChatCall,
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings,
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String]
  )(
    run: CreateChatCompletionSettings => AsyncCall[R]
  )(
    answered: R => ChatCompletionOutcome
  ): AsyncCall[R] =
    AsyncCall.defer {
      // per run: its start, and its value for the hook
      val started = Instant.now()
      val callSettings = settings.withoutObservationContext
      val value = new AtomicReference[Option[R]](None)

      def observation(outcome: ChatCompletionOutcome) =
        ChatCompletionObservation(
          call,
          messages,
          callSettings,
          tools,
          responseToolChoice,
          settings.observationContext,
          outcome,
          started,
          firstChunk = None,
          ended = Instant.now()
        )

      // deferred: a `run` that throws is a failure of the run, observed like any other
      AsyncCall
        .defer(run(callSettings))
        .map { result =>
          value.set(Some(result))
          result
        }
        .guaranteeCase {
          case Termination.Completed =>
            val outcome = value.get match {
              case Some(result) => answered(result)
              case None =>
                ChatCompletionOutcome.Failed(
                  new IllegalStateException("A completed call without a value"),
                  partial = None
                )
            }
            observe(observation(outcome))

          case Termination.Failed(error) =>
            observe(observation(ChatCompletionOutcome.Failed(error, partial = None)))

          // a cancel is not waited for - the hook is not interrupted, so a waited-for observer
          // would hold a timeout or an interrupt up for as long as it runs: it runs detached
          case Termination.Cancelled =>
            detached(observation(ChatCompletionOutcome.Cancelled(partial = None)))
            AsyncCall.unit
        }
    }

  /**
   * A stream, observed once per run when it completed, failed or was cancelled: the reply so
   * far assembled from `toChunks` (fed the elements in order), and the arrival of the first
   * generated content.
   */
  def stream[C](
    call: ObservedChatCall,
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings,
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String],
    toChunks: () => C => List[ChatChunk]
  )(
    run: CreateChatCompletionSettings => AsyncStream[C]
  ): AsyncStream[C] =
    AsyncStream.defer {
      // per run: its start, its reply so far, and whether it was observed already (a cancel
      // during the completion's observer must not observe the run twice)
      val started = Instant.now()
      val callSettings = settings.withoutObservationContext
      val reply = new StreamReply(toChunks())
      val observed = new AtomicBoolean(false)

      def observation(outcome: ChatCompletionOutcome) =
        ChatCompletionObservation(
          call,
          messages,
          callSettings,
          tools,
          responseToolChoice,
          settings.observationContext,
          outcome,
          started,
          reply.firstChunk,
          ended = Instant.now()
        )

      // the observer as a call ahead of the end signal: natively on ZIO, awaited when asked to,
      // and run as a `guaranteeCase` hook, which is never interrupted - `fromCall` cancels its
      // call with the stream, so a consumer that stopped while the observer ran (one that ends
      // right after the last element) took the run's observation along, and `onTerminate`
      // found it claimed (formal/tla/ObserveStream.tla, configuration ObserveStreamInterruptible)
      def observeEnd(outcome: => ChatCompletionOutcome): AsyncStream[Unit] =
        AsyncStream.fromCall(
          AsyncCall.unit.guaranteeCase { _ =>
            if (observed.compareAndSet(false, true))
              observe(observation(outcome))
            else
              AsyncCall.unit
          }
        )

      // deferred: a `run` that throws building its stream is a failure, observed as one
      (AsyncStream.defer(run(callSettings)).map { element =>
        reply.add(element)
        element
      } ++ observeEnd(
        ChatCompletionOutcome.Streamed(reply.assembled, reply.count)
      ).flatMapConcat(_ => AsyncStream.empty[C])).recoverWith { case error =>
        observeEnd(ChatCompletionOutcome.Failed(error, Some(reply.assembled))).flatMapConcat(
          _ => AsyncStream.failed[C](error)
        )
      }.onTerminate {
        // a cancel is not waited for (the consumer is gone): the observer runs detached
        case Termination.Cancelled =>
          if (observed.compareAndSet(false, true))
            detached(observation(ChatCompletionOutcome.Cancelled(Some(reply.assembled))))

        case Termination.Completed | Termination.Failed(_) =>
          ()
      }
    }

  private def observe(observation: ChatCompletionObservation): AsyncCall[Unit] =
    if (waitForObserver)
      guarded(observation)
    else
      AsyncCall.defer {
        detached(observation)
        AsyncCall.unit
      }

  // never fails the observed call
  private def guarded(observation: ChatCompletionObservation): AsyncCall[Unit] =
    AsyncCall.defer(observer(observation)).recover { case NonFatal(e) =>
      logger.warn(
        s"The chat completion observer failed (${observation.call}) - the call goes on.",
        e
      )
    }

  // started on the Future interpreter, not waited for (on ZIO: off the caller's fiber)
  private def detached(observation: ChatCompletionObservation): Unit = {
    guarded(observation).run()
    ()
  }
}

// a stream run's reply so far - fed by the run's element stage, read at its end (another
// thread on a cancel, hence the lock)
private final class StreamReply[C](toChunks: C => List[ChatChunk]) {
  private val builder = new AssembledChatCompletion.Builder
  private var elements = 0
  private var first: Option[Instant] = None

  def add(element: C): Unit = synchronized {
    elements += 1
    toChunks(element).foreach { chunk =>
      if (first.isEmpty && StreamReply.generated(chunk))
        first = Some(Instant.now())
      builder.add(chunk)
    }
  }

  def assembled: AssembledChatCompletion = synchronized(builder.result())

  def count: Int = synchronized(elements)

  def firstChunk: Option[Instant] = synchronized(first)
}

private object StreamReply {

  // generated content - the time to first token
  def generated(chunk: ChatChunk): Boolean =
    chunk match {
      case _: ChatChunk.Text | _: ChatChunk.Thinking | _: ChatChunk.Refusal |
          _: ChatChunk.ToolCallStart | _: ChatChunk.ToolCallDelta | _: ChatChunk.ToolCall =>
        true
      case _: ChatChunk.Start | _: ChatChunk.ThinkingSignature |
          _: ChatChunk.RedactedThinking | _: ChatChunk.ToolResult |
          _: ChatChunk.CodeExecution | _: ChatChunk.CodeExecutionResult |
          _: ChatChunk.WebSearch | _: ChatChunk.WebSearchResult | _: ChatChunk.Image |
          _: ChatChunk.Citation | _: ChatChunk.Finish | _: ChatChunk.ToolApprovalRequest |
          _: ChatChunk.Usage | _: ChatChunk.Other | _: ChatChunk.Retry | ChatChunk.Done =>
        false
    }
}

/** The sync chat calls observed; everything else passes through. */
private class ChatCompletionObserveAdapter[S <: OpenAIChatCompletionService](
  observer: ChatCompletionObservation => AsyncCall[Unit],
  waitForObserver: Boolean
)(
  underlying: S
)(
  implicit ec: ExecutionContext
) extends ServiceWrapper[S]
    with CloseableService
    with OpenAIChatCompletionService {

  private val observing = new ChatCompletionObserving(observer, waitForObserver)

  override def wrap[T](
    fun: S => Future[T]
  ): Future[T] = fun(underlying)

  override def wrapCall[T](
    fun: S => AsyncCall[T]
  ): AsyncCall[T] = AsyncCall.defer(fun(underlying))

  override def createChatCompletion(
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings
  ): Future[ChatCompletionResponse] =
    createChatCompletionCall(messages, settings).toFuture

  override def createChatCompletionCall(
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatCompletionResponse] =
    observing.call(ObservedChatCall.ChatCompletion, messages, settings, Nil, None)(
      underlying.createChatCompletionCall(messages, _)
    )(ChatCompletionOutcome.Answered(_))

  override def createChatToolCompletion(
    messages: Seq[BaseMessage],
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String],
    settings: CreateChatCompletionSettings
  ): Future[ChatToolCompletionResponse] =
    createChatToolCompletionCall(messages, tools, responseToolChoice, settings).toFuture

  override def createChatToolCompletionCall(
    messages: Seq[BaseMessage],
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String],
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatToolCompletionResponse] =
    observing.call(
      ObservedChatCall.ChatToolCompletion,
      messages,
      settings,
      tools,
      responseToolChoice
    )(
      underlying.createChatToolCompletionCall(messages, tools, responseToolChoice, _)
    )(ChatCompletionOutcome.ToolAnswered(_))

  override def close(): Unit =
    underlying.close()
}

/** [[ChatCompletionObserveAdapter]] keeping the batch endpoints (passed through). */
private class ChatCompletionObserveBatchAdapter[
  S <: OpenAIChatCompletionService with OpenAIChatCompletionBatchService
](
  observer: ChatCompletionObservation => AsyncCall[Unit],
  waitForObserver: Boolean
)(
  underlying: S
)(
  implicit ec: ExecutionContext
) extends ChatCompletionObserveAdapter[S](observer, waitForObserver)(underlying)
    with OpenAIChatCompletionBatchService {

  // a batch is not observed, but its settings carry no observation context to the provider
  override def createChatCompletionBatch(
    requests: Seq[ChatCompletionBatchRequest],
    settings: CreateChatCompletionSettings
  ): Future[ChatCompletionBatchInfo] =
    underlying.createChatCompletionBatch(requests, settings.withoutObservationContext)

  override def createChatCompletionBatchCall(
    requests: Seq[ChatCompletionBatchRequest],
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatCompletionBatchInfo] =
    AsyncCall.defer {
      underlying.createChatCompletionBatchCall(requests, settings.withoutObservationContext)
    }

  override def getChatCompletionBatch(
    batchId: String,
    model: String
  ): Future[ChatCompletionBatchInfo] =
    underlying.getChatCompletionBatch(batchId, model)

  override def getChatCompletionBatchCall(
    batchId: String,
    model: String
  ): AsyncCall[ChatCompletionBatchInfo] =
    AsyncCall.defer(underlying.getChatCompletionBatchCall(batchId, model))

  override def retrieveChatCompletionBatchResults(
    batchId: String,
    model: String
  ): Future[Seq[ChatCompletionBatchResultItem]] =
    underlying.retrieveChatCompletionBatchResults(batchId, model)

  override def retrieveChatCompletionBatchResultsCall(
    batchId: String,
    model: String
  ): AsyncCall[Seq[ChatCompletionBatchResultItem]] =
    AsyncCall.defer(underlying.retrieveChatCompletionBatchResultsCall(batchId, model))

  override def cancelChatCompletionBatch(
    batchId: String,
    model: String
  ): Future[ChatCompletionBatchInfo] =
    underlying.cancelChatCompletionBatch(batchId, model)

  override def cancelChatCompletionBatchCall(
    batchId: String,
    model: String
  ): AsyncCall[ChatCompletionBatchInfo] =
    AsyncCall.defer(underlying.cancelChatCompletionBatchCall(batchId, model))

  override def deleteChatCompletionBatch(
    batchId: String,
    model: String
  ): Future[Unit] =
    underlying.deleteChatCompletionBatch(batchId, model)

  override def deleteChatCompletionBatchCall(
    batchId: String,
    model: String
  ): AsyncCall[Unit] =
    AsyncCall.defer(underlying.deleteChatCompletionBatchCall(batchId, model))
}

/** The sync calls and both streams observed. */
private class ChatCompletionObserveStreamedAdapter(
  observer: ChatCompletionObservation => AsyncCall[Unit],
  waitForObserver: Boolean
)(
  underlying: OpenAIChatCompletionStreamedService
)(
  implicit ec: ExecutionContext
) extends OpenAIChatCompletionService
    with OpenAIChatCompletionStreamedServiceExtra {

  private val sync =
    new ChatCompletionObserveAdapter(observer, waitForObserver)(underlying)

  private val observing = new ChatCompletionObserving(observer, waitForObserver)

  override def createChatCompletion(
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings
  ): Future[ChatCompletionResponse] =
    sync.createChatCompletion(messages, settings)

  override def createChatCompletionCall(
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatCompletionResponse] =
    sync.createChatCompletionCall(messages, settings)

  override def createChatToolCompletion(
    messages: Seq[BaseMessage],
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String],
    settings: CreateChatCompletionSettings
  ): Future[ChatToolCompletionResponse] =
    sync.createChatToolCompletion(messages, tools, responseToolChoice, settings)

  override def createChatToolCompletionCall(
    messages: Seq[BaseMessage],
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String],
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatToolCompletionResponse] =
    sync.createChatToolCompletionCall(messages, tools, responseToolChoice, settings)

  override def createChatCompletionStreamed(
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings
  ): AsyncStream[ChatCompletionChunkResponse] =
    observing.stream[ChatCompletionChunkResponse](
      ObservedChatCall.ChatCompletionStreamed,
      messages,
      settings,
      Nil,
      None,
      () => ChatChunks.openAIChunkMapper()
    )(underlying.createChatCompletionStreamed(messages, _))

  // the typed stream - its final variants (no tools, with approvals) go through it as well
  override def createChatToolCompletionStreamed(
    messages: Seq[BaseMessage],
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String],
    settings: CreateChatCompletionSettings
  ): AsyncStream[ChatChunk] =
    observing.stream[ChatChunk](
      ObservedChatCall.ChatToolCompletionStreamed,
      messages,
      settings,
      tools,
      responseToolChoice,
      () => (chunk: ChatChunk) => List(chunk)
    )(underlying.createChatToolCompletionStreamed(messages, tools, responseToolChoice, _))

  override def close(): Unit =
    underlying.close()
}
