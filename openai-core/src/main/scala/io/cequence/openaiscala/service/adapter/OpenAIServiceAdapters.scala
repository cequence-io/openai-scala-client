package io.cequence.openaiscala.service.adapter

import io.cequence.wsclient.stream.AsyncCall
import io.cequence.openaiscala.domain.{
  AssistantMessage,
  BaseMessage,
  ChatCompletionErrorInterceptData,
  ChatCompletionInterceptData,
  ChatCompletionObservation,
  ChatCompletionTool
}
import io.cequence.openaiscala.domain.guardrails.{GuardrailAction, GuardrailVerdict}
import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettings
import io.cequence.openaiscala.service._
import io.cequence.openaiscala.service.StreamedServiceTypes.OpenAIChatCompletionStreamedService
import io.cequence.openaiscala.service.guardrails.{InputGuardrail, OutputGuardrail}
import io.cequence.openaiscala.service.adapter.ServiceWrapperTypes._
import io.cequence.wsclient.service.CloseableService
import io.cequence.wsclient.service.adapter.ServiceWrapperTypes.CloseableServiceWrapper
import org.slf4j.LoggerFactory

import scala.concurrent.{ExecutionContext, Future}

object OpenAIServiceAdapters {

  private lazy val logger = LoggerFactory.getLogger("OpenAIServiceAdapters")

  def forChatCompletionService: OpenAIServiceAdapters[OpenAIChatCompletionService] =
    new OpenAIChatCompletionServiceAdaptersImpl()

  def forCoreService: OpenAIServiceAdapters[OpenAICoreService] =
    new OpenAICoreServiceAdaptersImpl()

  def forFullService: OpenAIServiceAdapters[OpenAIService] =
    new OpenAIServiceAdaptersImpl()

  /**
   * Makes a plain (non-batch) [[OpenAIChatCompletionService]] batch-capable by '''emulating'''
   * batch on top of synchronous chat completion: each batch is run as ordinary chat-completion
   * calls (up to `maxParallelism` concurrently), with a warning logged (via [[warn]]) that
   * native batch is unavailable. Use it to register an otherwise-unsupported provider in
   * [[OpenAIServiceAdapters.chatCompletionBatchRouter]] as a fallback, so the router can mix
   * natively-batching providers with emulated ones. See
   * [[ChatCompletionBatchEmulationAdapter]] for the caveats (no batch discount, no async
   * processing, results held in memory, bounded by `maxRetainedBatches`).
   *
   * @param maxParallelism
   *   Max number of requests run concurrently per emulated batch.
   * @param maxRetainedBatches
   *   Max number of emulated batches kept in memory at once; past this, the oldest one is
   *   evicted on a FIFO basis.
   */
  def chatCompletionBatchEmulated(
    service: OpenAIChatCompletionService,
    warn: String => Unit = logger.warn,
    maxParallelism: Int = 10,
    maxRetainedBatches: Int = 100
  )(
    implicit ec: ExecutionContext
  ): OpenAIChatCompletionService with OpenAIChatCompletionBatchService =
    new ChatCompletionBatchEmulationAdapter(service, warn, maxParallelism, maxRetainedBatches)

  /**
   * [[OpenAIServiceAdapters.guardrails]] for a service that also streams (e.g. one from
   * `OpenAIServiceFactory.withStreaming()`, or any provider's streamed `asOpenAI`): the calls
   * that are not streamed are guarded exactly like there, and so are the streams - the
   * OpenAI-shaped `createChatCompletionStreamed` and the typed
   * `createChatToolCompletionStreamed` (with `createChatCompletionStreamedTyped` and
   * `createChatToolCompletionStreamedWithApprovals` built on it).
   *
   * A stream starts only once the input guardrails passed. With output guardrails, its reply
   * is held back until the stream finishes, checked once, then released - so no unchecked text
   * reaches the consumer, and a flagged reply can be asked for again (`outputReprompts`), as
   * without streaming; without output guardrails the stream passes through as it comes. The
   * check covers everything released - the answer, reasoning, refusals, server-side tool
   * output, citations and further choices; tool-call arguments are not checked, as on the sync
   * path. A block either fails the stream with an
   * [[io.cequence.openaiscala.OpenAIScalaGuardrailException]] (`Reject`) or answers it with
   * the block message and finish reason `content_filter` (`Respond`; the typed stream also
   * carries the verdicts in an `Other("guardrail_block")` chunk).
   */
  def guardrailsWithStreaming(
    input: Seq[InputGuardrail] = Nil,
    output: Seq[OutputGuardrail] = Nil,
    onViolation: GuardrailAction = GuardrailAction.Reject,
    outputReprompts: Int = 0,
    onVerdict: GuardrailVerdict => Unit = _ => ()
  )(
    service: OpenAIChatCompletionStreamedService
  )(
    implicit ec: ExecutionContext
  ): OpenAIChatCompletionStreamedService =
    new GuardrailsStreamedAdapter(input, output, onViolation, outputReprompts, onVerdict)(
      service
    )

  /**
   * [[OpenAIServiceAdapters.chatCompletionObserve]] for a service that also streams (e.g. one
   * from `OpenAIServiceFactory.withStreaming()`, or any provider's streamed `asOpenAI`) (since
   * 2.1.0): the sync calls are observed exactly like there, and so is every run of both
   * streams
   *   - the OpenAI-shaped `createChatCompletionStreamed` and the typed
   *     `createChatToolCompletionStreamed` (with `createChatCompletionStreamedTyped` and
   *     `createChatToolCompletionStreamedWithApprovals` built on it) - once it completed (the
   *     reply assembled), failed or was cancelled by its consumer (the reply so far), with the
   *     arrival of its first generated content (the time to first token). The stream's end
   *     goes on once the observer finished (with `waitForObserver`); a cancelled run's
   *     observer runs detached.
   */
  def chatCompletionObserveWithStreaming(
    observer: ChatCompletionObservation => AsyncCall[Unit],
    waitForObserver: Boolean = true
  )(
    service: OpenAIChatCompletionStreamedService
  )(
    implicit ec: ExecutionContext
  ): OpenAIChatCompletionStreamedService =
    new ChatCompletionObserveStreamedAdapter(observer, waitForObserver)(service)
}

trait OpenAIServiceAdapters[S <: CloseableService] extends ServiceAdapters[S] {

  def chatCompletion(
    chatCompletionService: OpenAIChatCompletionService,
    service: S
  ): S =
    wrapAndDelegateChatCompletion(
      new ChatCompletionServiceAdapter(chatCompletionService, service)
    )

  def chatCompletionInput(
    adaptMessages: Seq[BaseMessage] => Seq[BaseMessage],
    adaptSettings: CreateChatCompletionSettings => CreateChatCompletionSettings,
    adaptTool: ChatCompletionTool => ChatCompletionTool = identity[ChatCompletionTool]
  )(
    service: S with OpenAIChatCompletionService
  ): S =
    wrapAndDelegateChatCompletion(
      new ChatCompletionInputAdapter(adaptMessages, adaptSettings, adaptTool)(service)
    )

  /**
   * Batch-preserving sibling of [[chatCompletionInput]] for batch-capable services (e.g. the
   * Anthropic/Gemini `asOpenAI` adapters): the plain variant's wrapper exposes only the chat
   * endpoints, so batch capability would be lost - a runtime `isInstanceOf` check (as done by
   * the mixed batch router) no longer sees [[OpenAIChatCompletionBatchService]]. This variant
   * keeps the batch endpoints, applying `adaptMessages`/`adaptSettings` on batch submission as
   * well - see [[ChatCompletionInputBatchAdapter]].
   */
  def chatCompletionInputWithBatch(
    adaptMessages: Seq[BaseMessage] => Seq[BaseMessage],
    adaptSettings: CreateChatCompletionSettings => CreateChatCompletionSettings
  )(
    service: S with OpenAIChatCompletionService with OpenAIChatCompletionBatchService
  ): S with OpenAIChatCompletionBatchService =
    wrapAndDelegateChatCompletionBatch(
      new ChatCompletionInputBatchAdapter(adaptMessages, adaptSettings)(service)
    )

  def chatCompletionOutput(
    adaptMessage: AssistantMessage => AssistantMessage
  )(
    service: S with OpenAIChatCompletionService
  )(
    implicit ec: ExecutionContext
  ): S =
    wrapAndDelegateChatCompletion(
      new ChatCompletionOutputAdapter(adaptMessage)(service)
    )

  /**
   * Observes chat calls (since 2.1.0) - for a chat log, metrics or tracing: `observer` gets
   * one [[ChatCompletionObservation]] per run of `createChatCompletion` /
   * `createChatToolCompletion` (so the JSON and failover helpers too) with the messages,
   * settings, tools, an outcome - answered (tool calls included), failed, or cancelled
   * (interrupted or timed out) - and the timings; the rest of `service` passes through. For a
   * service that streams, see [[OpenAIServiceAdapters.chatCompletionObserveWithStreaming]]; to
   * keep the batch endpoints, [[chatCompletionObserveWithBatch]].
   *
   * {{{
   * import io.cequence.openaiscala.domain.settings.ObservationSettingsOps._
   *
   * val observed = OpenAIServiceAdapters.forFullService.chatCompletionObserve(observation =>
   *   AsyncCall.future(chatLog.save(observation)) // or a ZIO effect: task.toAsyncCall(runtime)
   * )(service)
   *
   * observed.createChatCompletion(messages, settings.setObservationContext(requestInfo))
   * }}}
   *
   * The observer is a call, so a ZIO observer (`ZioInterop`'s `task.toAsyncCall(runtime)`)
   * runs natively in the caller's fiber - its FiberRefs reach it; a Future one is
   * `AsyncCall.future`. It never fails the observed call: a failing observer is logged. A
   * per-call context - any value, set with `ObservationSettingsOps.setObservationContext` -
   * comes with the observation and is never sent to the provider.
   *
   * @param observer
   *   gets every observation
   * @param waitForObserver
   *   true (default): a call's outcome goes on once the observer finished (a slow observer
   *   delays the call; on ZIO run `.forkDaemon` inside it to detach it there, keeping the
   *   fiber's context); false: the observer is started detached (on the `Future` interpreter -
   *   on ZIO off the caller's fiber) and not waited for. A cancelled (interrupted, timed-out)
   *   run's observer is always started detached - a cancel never waits for it.
   */
  def chatCompletionObserve(
    observer: ChatCompletionObservation => AsyncCall[Unit],
    waitForObserver: Boolean = true
  )(
    service: S with OpenAIChatCompletionService
  )(
    implicit ec: ExecutionContext
  ): S =
    wrapAndDelegateChatCompletion(
      new ChatCompletionObserveAdapter(observer, waitForObserver)(service)
    )

  /**
   * [[chatCompletionObserve]] keeping a batch-capable service's batch endpoints (passed
   * through, not observed) - e.g. for the Anthropic / Gemini `asOpenAI` adapters.
   */
  def chatCompletionObserveWithBatch(
    observer: ChatCompletionObservation => AsyncCall[Unit],
    waitForObserver: Boolean = true
  )(
    service: S with OpenAIChatCompletionService with OpenAIChatCompletionBatchService
  )(
    implicit ec: ExecutionContext
  ): S with OpenAIChatCompletionBatchService =
    wrapAndDelegateChatCompletionBatch(
      new ChatCompletionObserveBatchAdapter(observer, waitForObserver)(service)
    )

  @deprecated(
    "Use chatCompletionObserve - one observer for every outcome (answered, failed, cancelled), a call-based observer that never fails the call, tool calls kept, and a per-call context",
    "2.1.0"
  )
  def chatCompletionIntercept(
    intercept: ChatCompletionInterceptData => Future[Unit],
    adjustSettingsForCall: CreateChatCompletionSettings => CreateChatCompletionSettings =
      identity[CreateChatCompletionSettings]
  )(
    service: S with OpenAIChatCompletionService
  )(
    implicit ec: ExecutionContext
  ): S =
    wrapAndDelegateChatCompletion(
      new ChatCompletionInterceptAdapter(intercept, adjustSettingsForCall)(service)
    )

  @deprecated(
    "Use chatCompletionObserve - one observer for every outcome (answered, failed, cancelled), a call-based observer that never fails the call, tool calls kept, and a per-call context",
    "2.1.0"
  )
  def chatCompletionErrorIntercept(
    intercept: ChatCompletionErrorInterceptData => Future[Unit],
    adjustSettingsForCall: CreateChatCompletionSettings => CreateChatCompletionSettings =
      identity[CreateChatCompletionSettings]
  )(
    service: S with OpenAIChatCompletionService
  )(
    implicit ec: ExecutionContext
  ): S =
    wrapAndDelegateChatCompletion(
      new ChatCompletionErrorInterceptAdapter(intercept, adjustSettingsForCall)(service)
    )

  /**
   * Guards chat completions with guardrails - checks of a call's input before it is made and
   * of its replies before they are returned. Covers `createChatCompletion` and
   * `createChatToolCompletion` (so the JSON helpers built on them too); batches and the rest
   * of `service` pass through unguarded - for a service that streams, see
   * [[OpenAIServiceAdapters.guardrailsWithStreaming]], which guards its streams too.
   *
   * {{{
   * val guard = ModelGuardrail(guardService, "jev-latest") // or an LLM, e.g. "gpt-5.4-mini"
   * val guarded = OpenAIServiceAdapters.forFullService.guardrails(
   *   input = Seq(guard),
   *   output = Seq(guard)
   * )(service)
   * }}}
   *
   * The input guardrails run concurrently before the call; when one blocks, the call is not
   * made. The output guardrails check every non-empty reply (a tool-call-only reply has no
   * text to check). Every verdict goes to `onVerdict`.
   *
   * @param input
   *   checks of the call's messages, e.g. a
   *   [[io.cequence.openaiscala.service.guardrails.ModelGuardrail]]
   * @param output
   *   checks of each reply
   * @param onViolation
   *   `Reject` (default) fails the call with an
   *   [[io.cequence.openaiscala.OpenAIScalaGuardrailException]]; `Respond` answers with a
   *   message instead (finish reason `content_filter`, the verdicts in `originalResponse` as a
   *   [[io.cequence.openaiscala.domain.guardrails.GuardrailBlock]])
   * @param outputReprompts
   *   how many times a blocked reply is asked for again - the blocked reply and a note naming
   *   the flagged checks are appended to the messages - before `onViolation` applies; not when
   *   the guard was unavailable
   * @param onVerdict
   *   gets every verdict, passing or not - e.g. to log or store them (a failing callback is
   *   logged and ignored)
   */
  def guardrails(
    input: Seq[InputGuardrail] = Nil,
    output: Seq[OutputGuardrail] = Nil,
    onViolation: GuardrailAction = GuardrailAction.Reject,
    outputReprompts: Int = 0,
    onVerdict: GuardrailVerdict => Unit = _ => ()
  )(
    service: S with OpenAIChatCompletionService
  )(
    implicit ec: ExecutionContext
  ): S =
    wrapAndDelegateChatCompletion(
      new GuardrailsAdapter(input, output, onViolation, outputReprompts, onVerdict)(service)
    )

  def chatCompletionRouter[T <: OpenAIChatCompletionService](
    serviceModels: Map[T, Seq[String]],
    service: S with OpenAIChatCompletionService
  ): S = {
    val chatCompletionService =
      OpenAIChatCompletionServiceRouter(serviceModels, service)
    wrapAndDelegateChatCompletion(
      new ChatCompletionServiceAdapter(chatCompletionService, service)
    )
  }

  def chatCompletionRouterMapped[T <: OpenAIChatCompletionService](
    serviceModels: Map[T, Seq[MappedModel]],
    service: S with OpenAIChatCompletionService
  ): S = {
    val chatCompletionService =
      OpenAIChatCompletionServiceRouter.applyMapped(serviceModels, service)
    wrapAndDelegateChatCompletion(
      new ChatCompletionServiceAdapter(chatCompletionService, service)
    )
  }

  /**
   * Batch-aware sibling of [[chatCompletionRouter]]: routes chat completion '''and''' the
   * provider-agnostic batch endpoints by model, while keeping the rest of `service`'s
   * capabilities. Every registered service and the default (`service`) must be batch-capable,
   * so the result additionally exposes [[OpenAIChatCompletionBatchService]]. Works with all
   * three factories - e.g. `forFullService.chatCompletionBatchRouter(...)` returns an
   * `OpenAIService` whose chat completion and batch are routed but whose files/assistants/...
   * still delegate to `service`.
   */
  def chatCompletionBatchRouter[T <: OpenAIChatCompletionServiceRouter.BatchChatService](
    serviceModels: Map[T, Seq[String]],
    service: S with OpenAIChatCompletionService with OpenAIChatCompletionBatchService
  ): S with OpenAIChatCompletionBatchService = {
    val batchChatService =
      OpenAIChatCompletionServiceRouter.applyWithBatch(serviceModels, service)
    wrapAndDelegateChatCompletionBatch(
      new ChatCompletionBatchServiceAdapter[S](batchChatService, service)
    )
  }

  def chatCompletionBatchRouterMapped[T <: OpenAIChatCompletionServiceRouter.BatchChatService](
    serviceModels: Map[T, Seq[MappedModel]],
    service: S with OpenAIChatCompletionService with OpenAIChatCompletionBatchService
  ): S with OpenAIChatCompletionBatchService = {
    val batchChatService =
      OpenAIChatCompletionServiceRouter.applyWithBatchMapped(serviceModels, service)
    wrapAndDelegateChatCompletionBatch(
      new ChatCompletionBatchServiceAdapter[S](batchChatService, service)
    )
  }

  /**
   * Mixed-capability sibling of [[chatCompletionBatchRouter]] for maps that combine
   * batch-capable and plain (non-batch) chat-completion services under a single key type -
   * e.g. OpenAI/Anthropic/Gemini (batch-capable) mixed with Groq/Grok/Mistral/... (chat-only)
   * in one `Map[OpenAIChatCompletionService, Seq[String]]`. Chat completion routes to
   * '''all''' registered services by model, exactly like [[chatCompletionRouter]]. Batch calls
   * route to a registered service only if it is actually batch-capable; a model mapped to a
   * non-batch service fails fast with a helpful error instead of silently falling back to the
   * default or crashing with an erasure-related `IncompatibleClassChangeError` - see
   * [[OpenAIChatCompletionServiceRouter.applyWithBatchMixed]].
   */
  def chatCompletionBatchRouterMixed[T <: OpenAIChatCompletionService](
    serviceModels: Map[T, Seq[String]],
    service: S with OpenAIChatCompletionService with OpenAIChatCompletionBatchService
  ): S with OpenAIChatCompletionBatchService = {
    val batchChatService =
      OpenAIChatCompletionServiceRouter.applyWithBatchMixed(serviceModels, service)
    wrapAndDelegateChatCompletionBatch(
      new ChatCompletionBatchServiceAdapter[S](batchChatService, service)
    )
  }

  def chatCompletionBatchRouterMixedMapped[T <: OpenAIChatCompletionService](
    serviceModels: Map[T, Seq[MappedModel]],
    service: S with OpenAIChatCompletionService with OpenAIChatCompletionBatchService
  ): S with OpenAIChatCompletionBatchService = {
    val batchChatService =
      OpenAIChatCompletionServiceRouter.applyWithBatchMixedMapped(serviceModels, service)
    wrapAndDelegateChatCompletionBatch(
      new ChatCompletionBatchServiceAdapter[S](batchChatService, service)
    )
  }

  def chatToCompletion(
    service: S with OpenAICompletionService with OpenAIChatCompletionService
  )(
    implicit ec: ExecutionContext
  ): S =
    wrapAndDelegateChatCompletion(new ChatToCompletionAdapter(service))

  protected def wrapAndDelegateChatCompletion(
    delegate: ChatCompletionCloseableServiceWrapper[S]
  ): S

  protected def wrapAndDelegateChatCompletionBatch(
    delegate: ChatCompletionBatchCloseableServiceWrapper[S]
  ): S with OpenAIChatCompletionBatchService
}

private class OpenAIChatCompletionServiceAdaptersImpl
    extends OpenAIServiceAdapters[OpenAIChatCompletionService] {
  override protected def wrapAndDelegate(
    delegate: CloseableServiceWrapper[OpenAIChatCompletionService]
  ): OpenAIChatCompletionService =
    new OpenAIChatCompletionServiceWrapperImpl(delegate)

  override protected def wrapAndDelegateChatCompletion(
    delegate: ChatCompletionCloseableServiceWrapper[OpenAIChatCompletionService]
  ): OpenAIChatCompletionService =
    new OpenAIChatCompletionServiceExtWrapperImpl(delegate)

  override protected def wrapAndDelegateChatCompletionBatch(
    delegate: ChatCompletionBatchCloseableServiceWrapper[OpenAIChatCompletionService]
  ): OpenAIChatCompletionService with OpenAIChatCompletionBatchService =
    new OpenAIChatCompletionServiceBatchExtWrapperImpl(delegate)

}

private class OpenAICoreServiceAdaptersImpl extends OpenAIServiceAdapters[OpenAICoreService] {
  override protected def wrapAndDelegate(
    delegate: CloseableServiceWrapper[OpenAICoreService]
  ): OpenAICoreService =
    new OpenAICoreServiceWrapperImpl(delegate)

  override protected def wrapAndDelegateChatCompletion(
    delegate: ChatCompletionCloseableServiceWrapper[OpenAICoreService]
  ): OpenAICoreService =
    new OpenAICoreServiceExtWrapperImpl(delegate)

  override protected def wrapAndDelegateChatCompletionBatch(
    delegate: ChatCompletionBatchCloseableServiceWrapper[OpenAICoreService]
  ): OpenAICoreService with OpenAIChatCompletionBatchService =
    new OpenAICoreServiceBatchExtWrapperImpl(delegate)
}

private class OpenAIServiceAdaptersImpl extends OpenAIServiceAdapters[OpenAIService] {
  override protected def wrapAndDelegate(
    delegate: CloseableServiceWrapper[OpenAIService]
  ): OpenAIService =
    new OpenAIServiceWrapperImpl(delegate)

  override protected def wrapAndDelegateChatCompletion(
    delegate: ChatCompletionCloseableServiceWrapper[OpenAIService]
  ): OpenAIService =
    new OpenAIServiceExtWrapperImpl(delegate)

  override protected def wrapAndDelegateChatCompletionBatch(
    delegate: ChatCompletionBatchCloseableServiceWrapper[OpenAIService]
  ): OpenAIService with OpenAIChatCompletionBatchService =
    new OpenAIServiceBatchExtWrapperImpl(delegate)
}
