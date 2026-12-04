package io.cequence.openaiscala.service

import io.cequence.wsclient.concurrent.AsyncScheduler
import io.cequence.wsclient.stream.AsyncCall
import io.cequence.jsonrepair.JsonRepair
import io.cequence.openaiscala.JsonFormats.eitherJsonSchemaFormat
import io.cequence.openaiscala.RetryHelpers.RetrySettings
import io.cequence.openaiscala.{RetryHelpers, Retryable}
import io.cequence.openaiscala.domain.response.ChatCompletionResponse
import io.cequence.openaiscala.domain.settings.{
  ChatCompletionResponseFormatType,
  CreateChatCompletionSettings
}
import io.cequence.openaiscala.domain.{
  BaseMessage,
  ChatCompletionBatchError,
  ChatCompletionBatchInfo,
  ChatCompletionBatchRequest,
  ChatCompletionBatchResultItem,
  ChatCompletionBatchStatus,
  ChatCompletionBatchTypedResultItem,
  ChatRole,
  TextContent,
  UserMessage,
  UserSeqMessage
}
import io.cequence.openaiscala.JsonFormats.jsonSchemaFormat
import org.slf4j.{Logger, LoggerFactory}
import play.api.libs.json.{Format, JsObject, JsValue, Json}

import java.util.concurrent.TimeoutException
import scala.concurrent.duration.{DurationInt, FiniteDuration}
import scala.concurrent.{ExecutionContext, Future}
import scala.util.{Failure, Success, Try}
import com.fasterxml.jackson.core.JsonProcessingException
import java.util.regex.Pattern
import io.cequence.openaiscala.{
  OpenAIScalaBatchTimeoutException,
  OpenAIScalaClientException,
  OpenAIScalaJsonParseException
}
import io.cequence.openaiscala.domain.JsonSchema
import io.cequence.openaiscala.domain.JsonSchema.JsonSchemaOrMap
import io.cequence.wsclient.JsonUtil

object OpenAIChatCompletionExtra extends OpenAIServiceConsts with HasOpenAIConfig {

  protected val logger: Logger =
    LoggerFactory.getLogger(this.getClass.getSimpleName.stripSuffix("$"))

  /**
   * The default `maxRetries` of the failover and JSON helpers
   * (`createChatCompletionWithFailover`, `createChatCompletionWithFailoverSettings`,
   * `createChatCompletionWithJSON`, `createChatCompletionWithJSONFullResponse`): how many
   * times a failed call is retried - on a retryable error, or on any with `retryOnAnyError` -
   * before the next failover model is tried. Public, so a wrapper that passes `maxRetries`
   * through can keep the same default.
   */
  val defaultMaxRetries: Int = 5

  implicit class OpenAIChatCompletionImplicits(
    openAIChatCompletionService: OpenAIChatCompletionService
  ) extends RetryHelpers {

    def createChatCompletionWithFailover(
      messages: Seq[BaseMessage],
      settings: CreateChatCompletionSettings,
      failoverModels: Seq[String],
      maxRetries: Option[Int] = Some(defaultMaxRetries),
      retryOnAnyError: Boolean = false,
      failureMessage: String,
      filterModels: Option[Seq[String] => Future[Seq[String]]] = None,
      policy: FailoverPolicy = FailoverPolicy.default
    )(
      implicit ec: ExecutionContext,
      scheduler: AsyncScheduler
    ): Future[ChatCompletionResponse] =
      createChatCompletionWithFailoverSettings(
        messages,
        settings,
        failoverModels.map(model => settings.copy(model = model)),
        maxRetries,
        retryOnAnyError,
        failureMessage,
        filterModels,
        policy
      )

    /**
     * Same as [[createChatCompletionWithFailover]], with a full settings object per failover
     * model.
     *
     * @param policy
     *   Tunes the chain - per-try timeout, deadline / stop flag, attempt listener, final-error
     *   rule (see [[FailoverPolicy]]); the default changes nothing.
     */
    def createChatCompletionWithFailoverSettings(
      messages: Seq[BaseMessage],
      settings: CreateChatCompletionSettings,
      failoverSettings: Seq[CreateChatCompletionSettings],
      maxRetries: Option[Int] = Some(defaultMaxRetries),
      retryOnAnyError: Boolean = false,
      failureMessage: String,
      filterModels: Option[Seq[String] => Future[Seq[String]]] = None,
      policy: FailoverPolicy = FailoverPolicy.default
    )(
      implicit ec: ExecutionContext,
      scheduler: AsyncScheduler
    ): Future[ChatCompletionResponse] =
      failoverCall(
        messages,
        settings +: failoverSettings,
        maxRetries,
        retryOnAnyError,
        failureMessage,
        filterModels.map(callFilter),
        policy,
        futureTriesOn = Some(ec)
      ).toFuture

    /**
     * [[createChatCompletionWithFailover]] as a lazy call (since 2.1.0): nothing is sent until
     * it runs, every run is a new chain. Each try is the service's `createChatCompletionCall`,
     * so ZIO runs it natively (`call.toZIO`) - on the zio-http engine interrupting it aborts
     * the try in flight. A try over its `attemptTimeout` on zio-http is interrupted (its
     * request aborted) and reports no `LateAnswer` / `LateFailure`; on a Future-based engine
     * (jdk, Play, sttp, pekko-http) it runs on and reports its late outcome, as in
     * [[createChatCompletionWithFailover]].
     */
    def createChatCompletionWithFailoverCall(
      messages: Seq[BaseMessage],
      settings: CreateChatCompletionSettings,
      failoverModels: Seq[String],
      maxRetries: Option[Int] = Some(defaultMaxRetries),
      retryOnAnyError: Boolean = false,
      failureMessage: String,
      filterModels: Option[Seq[String] => AsyncCall[Seq[String]]] = None,
      policy: FailoverPolicy = FailoverPolicy.default
    )(
      implicit scheduler: AsyncScheduler
    ): AsyncCall[ChatCompletionResponse] =
      createChatCompletionWithFailoverSettingsCall(
        messages,
        settings,
        failoverModels.map(model => settings.copy(model = model)),
        maxRetries,
        retryOnAnyError,
        failureMessage,
        filterModels,
        policy
      )

    /**
     * [[createChatCompletionWithFailoverSettings]] as a lazy call (since 2.1.0) - see
     * [[createChatCompletionWithFailoverCall]].
     */
    def createChatCompletionWithFailoverSettingsCall(
      messages: Seq[BaseMessage],
      settings: CreateChatCompletionSettings,
      failoverSettings: Seq[CreateChatCompletionSettings],
      maxRetries: Option[Int] = Some(defaultMaxRetries),
      retryOnAnyError: Boolean = false,
      failureMessage: String,
      filterModels: Option[Seq[String] => AsyncCall[Seq[String]]] = None,
      policy: FailoverPolicy = FailoverPolicy.default
    )(
      implicit scheduler: AsyncScheduler
    ): AsyncCall[ChatCompletionResponse] =
      failoverCall(
        messages,
        settings +: failoverSettings,
        maxRetries,
        retryOnAnyError,
        failureMessage,
        filterModels,
        policy,
        futureTriesOn = None
      )

    private def failoverCall(
      messages: Seq[BaseMessage],
      allSettingsInOrder: Seq[CreateChatCompletionSettings],
      maxRetries: Option[Int],
      retryOnAnyError: Boolean,
      failureMessage: String,
      filterModels: Option[Seq[String] => AsyncCall[Seq[String]]],
      policy: FailoverPolicy,
      futureTriesOn: Option[ExecutionContext]
    )(
      implicit scheduler: AsyncScheduler
    ): AsyncCall[ChatCompletionResponse] =
      filterSettings(allSettingsInOrder, filterModels).flatMap { filteredSettings =>
        FailoverChain.chainCall[ChatCompletionResponse](
          openAIChatCompletionService,
          filteredSettings.map { s =>
            val step = FailoverChain.Step(messages, s)
            new FailoverChain.LazyStep(s.model, () => step)
          },
          accept = response => Right(response),
          policy = policy,
          retrySettings = RetrySettings(maxRetries = maxRetries.getOrElse(0)),
          isRetryable = isRetryable(retryOnAnyError),
          failureMessage = failureMessage,
          logger = logger,
          futureTriesOn = futureTriesOn
        )
      }

    // the filter is a call: a ZIO view's callback runs natively, in the calling fiber
    // a Future helper's filter as the call the builders take (a Future leaf)
    private def callFilter(
      filter: Seq[String] => Future[Seq[String]]
    ): Seq[String] => AsyncCall[Seq[String]] =
      models => AsyncCall.future(filter(models))

    private def filterSettings(
      allSettingsInOrder: Seq[CreateChatCompletionSettings],
      filterModels: Option[Seq[String] => AsyncCall[Seq[String]]]
    ): AsyncCall[Seq[CreateChatCompletionSettings]] = {
      val filtered = filterModels match {
        case Some(filter) =>
          AsyncCall.defer(filter(allSettingsInOrder.map(_.model))).map { filteredModelNames =>
            allSettingsInOrder.filter(s => filteredModelNames.contains(s.model))
          }

        case None =>
          AsyncCall.successful(allSettingsInOrder)
      }

      filtered.flatMap { filteredSettings =>
        if (filteredSettings.isEmpty)
          AsyncCall.failed(
            new OpenAIScalaClientException(
              "At least one model/settings must remain after filtering."
            )
          )
        else
          AsyncCall.successful(filteredSettings)
      }
    }

    /**
     * Creates a chat completion that returns a JSON-parseable response and converts it to the
     * specified type T.
     *
     * This function handles:
     *   - Proper JSON schema formatting based on model capabilities
     *   - Automatic failover to alternative models if specified
     *   - Retry logic for transient errors
     *   - JSON response parsing and validation
     *   - Logging of operation progress and timing
     *
     * **The schema:** `settings.jsonSchema`, else the one inferred from `T` - a case class
     * (its `@JsonSchemaDescription` / `@JsonSchemaRange` annotations included) or your own
     * `JsonSchemaOf[T]` in scope, see [[InferredJsonSchema]]; a JSON value (`JsObject`, ...)
     * or a type that does not derive is asked without one, the reply just parsed.
     *
     * **The mode:** native `json_schema` for a model listed in `models-supporting-json-schema`
     * (or in `jsonSchemaModels`), else JSON-object mode - `response_format: json_object` with
     * the schema appended to the last user message, the reply parsed and repaired here.
     * `enforceMode` overrides that choice in either direction.
     *
     * @tparam T
     *   The target type to deserialize the JSON response into (must have an implicit Format;
     *   its schema is inferred when the settings carry none)
     * @param messages
     *   The chat messages (prompts) to send to the model
     * @param settings
     *   Chat completion settings including model, temperature, etc.
     * @param failoverModels
     *   Alternative models to try if the primary model fails
     * @param maxRetries
     *   Maximum number of retry attempts (defaults to 5)
     * @param retryOnAnyError
     *   If true, retry on any error; if false, only on errors marked as Retryable. Default is
     *   false.
     * @param taskNameForLogging
     *   Optional name to identify this task in logs
     * @param jsonSchemaModels
     *   Models that support JSON schema mode (important to specify if using non-default
     *   models)
     * @param enforceMode
     *   `Some(json_schema)` sends the schema natively whatever the model lists say,
     *   `Some(json_object)` always uses JSON-object mode (the schema in the prompt) - e.g. for
     *   a provider whose `json_schema` refuses parts of a schema; None (default) decides by
     *   the lists. `text` is refused.
     * @param parseJson
     *   Custom JSON parsing function (defaults to standard parser with error handling)
     * @param policy
     *   Tunes the chain (see [[FailoverPolicy]]): per-try timeout, deadline / stop flag,
     *   attempt listener, `parseRetries` (re-asks of the same model on an unparseable answer)
     *   and `failoverOnParseError`. Each failover model gets its OWN mode - native
     *   `json_schema` or JSON-object with the schema in the prompt - by the lists /
     *   `enforceMode`.
     * @return
     *   Future containing the parsed response of type T
     */
    def createChatCompletionWithJSON[T: Format: InferredJsonSchema](
      messages: Seq[BaseMessage],
      settings: CreateChatCompletionSettings,
      failoverModels: Seq[String] = Nil,
      maxRetries: Option[Int] = Some(defaultMaxRetries),
      retryOnAnyError: Boolean = false,
      taskNameForLogging: Option[String] = None,
      jsonSchemaModels: Seq[String] = Nil,
      enforceMode: Option[ChatCompletionResponseFormatType] = None,
      parseJson: String => JsValue = defaultParseJsonOrRepair,
      filterModels: Option[Seq[String] => Future[Seq[String]]] = None,
      policy: FailoverPolicy = FailoverPolicy.default
    )(
      implicit ec: ExecutionContext,
      scheduler: AsyncScheduler
    ): Future[T] =
      jsonCall[T](
        messages,
        settings,
        failoverModels,
        maxRetries,
        retryOnAnyError,
        taskNameForLogging,
        jsonSchemaModels,
        enforceMode,
        parseJson,
        filterModels.map(callFilter),
        policy,
        futureTriesOn = Some(ec)
      ).map(_._1).toFuture

    /**
     * [[createChatCompletionWithJSON]] as a lazy call (since 2.1.0): nothing is sent until it
     * runs, and every run is a new chain (the JSON mode per model, the parse with repair, the
     * re-asks and failover as in [[createChatCompletionWithJSON]]). Each try is the service's
     * `createChatCompletionCall`, so ZIO runs it natively (`call.toZIO`) - on the zio-http
     * engine interrupting it aborts the try in flight. A try over its `attemptTimeout` on
     * zio-http is interrupted (its request aborted) and reports no `LateAnswer` /
     * `LateFailure`; on a Future-based engine (jdk, Play, sttp, pekko-http) it runs on and
     * reports its late outcome, as in [[createChatCompletionWithJSON]].
     */
    def createChatCompletionWithJSONCall[T: Format: InferredJsonSchema](
      messages: Seq[BaseMessage],
      settings: CreateChatCompletionSettings,
      failoverModels: Seq[String] = Nil,
      maxRetries: Option[Int] = Some(defaultMaxRetries),
      retryOnAnyError: Boolean = false,
      taskNameForLogging: Option[String] = None,
      jsonSchemaModels: Seq[String] = Nil,
      enforceMode: Option[ChatCompletionResponseFormatType] = None,
      parseJson: String => JsValue = defaultParseJsonOrRepair,
      filterModels: Option[Seq[String] => AsyncCall[Seq[String]]] = None,
      policy: FailoverPolicy = FailoverPolicy.default
    )(
      implicit scheduler: AsyncScheduler
    ): AsyncCall[T] =
      jsonCall[T](
        messages,
        settings,
        failoverModels,
        maxRetries,
        retryOnAnyError,
        taskNameForLogging,
        jsonSchemaModels,
        enforceMode,
        parseJson,
        filterModels,
        policy,
        futureTriesOn = None
      ).map(_._1)

    /**
     * [[createChatCompletionWithJSONFullResponse]] as a lazy call (since 2.1.0) - see
     * [[createChatCompletionWithJSONCall]].
     */
    def createChatCompletionWithJSONFullResponseCall[T: Format: InferredJsonSchema](
      messages: Seq[BaseMessage],
      settings: CreateChatCompletionSettings,
      failoverModels: Seq[String] = Nil,
      maxRetries: Option[Int] = Some(defaultMaxRetries),
      retryOnAnyError: Boolean = false,
      taskNameForLogging: Option[String] = None,
      jsonSchemaModels: Seq[String] = Nil,
      enforceMode: Option[ChatCompletionResponseFormatType] = None,
      parseJson: String => JsValue = defaultParseJsonOrRepair,
      filterModels: Option[Seq[String] => AsyncCall[Seq[String]]] = None,
      policy: FailoverPolicy = FailoverPolicy.default
    )(
      implicit scheduler: AsyncScheduler
    ): AsyncCall[(T, ChatCompletionResponse)] =
      jsonCall[T](
        messages,
        settings,
        failoverModels,
        maxRetries,
        retryOnAnyError,
        taskNameForLogging,
        jsonSchemaModels,
        enforceMode,
        parseJson,
        filterModels,
        policy,
        futureTriesOn = None
      )

    /**
     * Creates a chat completion that returns a JSON-parseable response, converts it to the
     * specified type T, and also returns the full [[ChatCompletionResponse]].
     *
     * Same as [[createChatCompletionWithJSON]] but returns a tuple of `(T,
     * ChatCompletionResponse)` so callers can inspect usage, finish reason, model, and other
     * response metadata.
     *
     * @return
     *   Future containing a tuple of the parsed response of type T and the raw
     *   ChatCompletionResponse. If the model's content cannot be parsed as JSON (even after
     *   repair) or converted to `T`, the future fails with a
     *   [[io.cequence.openaiscala.OpenAIScalaJsonParseException]] that carries the raw
     *   response, so the (billed) token usage of the failed attempt remains accessible.
     */
    def createChatCompletionWithJSONFullResponse[T: Format: InferredJsonSchema](
      messages: Seq[BaseMessage],
      settings: CreateChatCompletionSettings,
      failoverModels: Seq[String] = Nil,
      maxRetries: Option[Int] = Some(defaultMaxRetries),
      retryOnAnyError: Boolean = false,
      taskNameForLogging: Option[String] = None,
      jsonSchemaModels: Seq[String] = Nil,
      enforceMode: Option[ChatCompletionResponseFormatType] = None,
      parseJson: String => JsValue = defaultParseJsonOrRepair,
      filterModels: Option[Seq[String] => Future[Seq[String]]] = None,
      policy: FailoverPolicy = FailoverPolicy.default
    )(
      implicit ec: ExecutionContext,
      scheduler: AsyncScheduler
    ): Future[(T, ChatCompletionResponse)] =
      jsonCall[T](
        messages,
        settings,
        failoverModels,
        maxRetries,
        retryOnAnyError,
        taskNameForLogging,
        jsonSchemaModels,
        enforceMode,
        parseJson,
        filterModels.map(callFilter),
        policy,
        futureTriesOn = Some(ec)
      ).toFuture

    // the JSON helpers' chain; the schema, the mode lists and the enforceMode refusal are
    // settled when the call is BUILT, on the caller's thread (the config is read through its
    // context class loader), everything else per run
    private def jsonCall[T: Format: InferredJsonSchema](
      messages: Seq[BaseMessage],
      settings: CreateChatCompletionSettings,
      failoverModels: Seq[String],
      maxRetries: Option[Int],
      retryOnAnyError: Boolean,
      taskNameForLogging: Option[String],
      jsonSchemaModels: Seq[String],
      enforceMode: Option[ChatCompletionResponseFormatType],
      parseJson: String => JsValue,
      filterModels: Option[Seq[String] => AsyncCall[Seq[String]]],
      policy: FailoverPolicy,
      futureTriesOn: Option[ExecutionContext]
    )(
      implicit scheduler: AsyncScheduler
    ): AsyncCall[(T, ChatCompletionResponse)] = {
      val taskNameForLoggingFinal = taskNameForLogging.getOrElse("JSON-based chat-completion")

      val settingsWithSchema = withInferredSchema[T](settings, taskNameForLoggingFinal)

      val allSettings =
        settingsWithSchema +: failoverModels.map(model =>
          settingsWithSchema.copy(model = model)
        )

      // both failure flavors (unparseable JSON and JSON-to-T conversion) surface as
      // OpenAIScalaJsonParseException carrying the response, so callers can account for
      // the token usage of the failed attempt (it was billed by the provider)
      def accept(
        start: java.util.Date
      )(
        response: ChatCompletionResponse
      ): Either[OpenAIScalaJsonParseException, (T, ChatCompletionResponse)] = {
        val outcome = Try(parseJsonResponse[T](response, taskNameForLoggingFinal, parseJson))

        outcome match {
          case Success(Right(result)) =>
            logger.debug(
              s"${taskNameForLoggingFinal.capitalize} finished in " + (new java.util.Date().getTime - start.getTime) + " ms."
            )
            Right(result)

          case Success(Left(errorMessage)) =>
            Left(new OpenAIScalaJsonParseException(errorMessage, response))

          case Failure(e) =>
            Left(
              new OpenAIScalaJsonParseException(
                s"${taskNameForLoggingFinal.capitalize} failed - the response content could not be parsed as JSON (even after repair): ${e.getMessage}",
                response,
                e
              )
            )
        }
      }

      // once per call, on the caller's thread: the enforceMode refusal (before filterModels
      // runs) and the models taking json_schema (the config's list unless given)
      val jsonSchemaModelsFinal = Try {
        if (settingsWithSchema.jsonSchema.isDefined) {
          requireJsonEnforceMode(enforceMode)

          if (jsonSchemaModels.nonEmpty)
            jsonSchemaModels
          else
            getJsonSchemaModelsFromConfig()
        } else
          jsonSchemaModels
      }

      // each model gets its own JSON mode (json_schema vs JSON-object with the schema in the
      // prompt), prepared only when the chain reaches it
      def step(s: CreateChatCompletionSettings): FailoverChain.Step =
        if (s.jsonSchema.isDefined) {
          val (messagesFinal, settingsFinal) = handleOutputJsonSchema(
            messages,
            s,
            taskNameForLoggingFinal,
            jsonSchemaModelsFinal.get,
            enforceMode
          )

          FailoverChain.Step(messagesFinal, settingsFinal)
        } else
          FailoverChain.Step(messages, s)

      AsyncCall.fromTry(jsonSchemaModelsFinal).flatMap { _ =>
        val start = new java.util.Date()

        filterSettings(allSettings, filterModels).flatMap { filteredSettings =>
          FailoverChain.chainCall[(T, ChatCompletionResponse)](
            openAIChatCompletionService,
            filteredSettings.map(s => new FailoverChain.LazyStep(s.model, () => step(s))),
            accept = accept(start),
            policy = policy,
            retrySettings = RetrySettings(maxRetries = maxRetries.getOrElse(0)),
            isRetryable = isRetryable(retryOnAnyError),
            failureMessage = s"${taskNameForLoggingFinal.capitalize} failed.",
            logger = logger,
            futureTriesOn = futureTriesOn
          )
        }
      }
    }

    private def isRetryable(
      retryOnAnyError: Boolean
    ): Throwable => Boolean =
      if (retryOnAnyError) { _ =>
        true
      } else {
        case Retryable(_) => true
        case _            => false
      }
  }

  implicit class OpenAIResponsesChatCompletionImplicits(service: OpenAIService) {

    /**
     * A chat-completion-shaped view of the Responses API: `createChatCompletion` /
     * `createChatToolCompletion` take the usual messages + `CreateChatCompletionSettings` and
     * are served by `createModelResponse`. Responses-native tools come from
     * `settings.setResponsesTools(...)`. Closing the view closes `service`.
     *
     * The typed streamed methods (`createChatToolCompletionStreamed` /
     * `createChatCompletionStreamedTyped`) are exposed by the same-named extension in
     * `OpenAIStreamedServiceImplicits` (openai-client-stream), whose receiver is statically a
     * streaming-capable service - a plain `OpenAIService` cannot stream, so this view does not
     * advertise it.
     */
    def responsesAsChatCompletion(
      implicit ec: ExecutionContext
    ): OpenAIChatCompletionService =
      adapter.OpenAIResponsesChatCompletionService(service)
  }

  // the batch endpoints are all the helpers use - any batch service (since 2.1.0; it was the
  // compound `OpenAIChatCompletionService with OpenAIChatCompletionBatchService`)
  implicit class OpenAIChatCompletionBatchImplicits(
    batchService: OpenAIChatCompletionBatchService
  ) {

    /**
     * Convenience for small/interactive batches: runs the whole chat-completion batch flow in
     * one call - submits the requests via
     * [[OpenAIChatCompletionBatchService.createChatCompletionBatch]], polls
     * [[OpenAIChatCompletionBatchService.getChatCompletionBatch]] until the batch is done, and
     * returns the results. Works with every service/adapter implementing the batch endpoints
     * (OpenAI, Anthropic, Gemini, Vertex AI).
     *
     * '''For large production batches (thousands of requests), prefer the split flow''' -
     * batches take up to 24h and blocking a process on them is fragile. Submit with
     * `createChatCompletionBatch` (returns a durable, provider-scoped batch id), persist the
     * id, and later - typically from a different process - check `getChatCompletionBatch(id)`
     * and fetch `retrieveChatCompletionBatchResults(id)` once done. All four providers resolve
     * the id statelessly, so nothing but the id needs to survive between submission and
     * retrieval.
     *
     * @param requests
     *   Requests to batch, each with a unique `customId` and its messages.
     * @param settings
     *   Chat-completion settings (model, ...) shared by all requests in the batch.
     * @param pollingInterval
     *   How often to poll the batch status (default 30 seconds).
     * @param timeout
     *   Optional max wait for the batch to finish, from its submission (on the run's clock -
     *   on ZIO ZIO's `Clock`); on expiry the call fails with
     *   [[io.cequence.openaiscala.OpenAIScalaBatchTimeoutException]] (the batch keeps
     *   processing - its id is included in the error message so it can be picked up later).
     * @param deleteBatchAfterUse
     *   Whether to delete the batch - including all the files it created or staged - once the
     *   results are retrieved (default false). On OpenAI the batch's input/output/error files
     *   are deleted; the batch object itself remains listed (no delete endpoint).
     * @return
     *   the batch results - one item per request, each carrying either a response or an error
     */
    def createChatCompletionBatchAndWaitForResults(
      requests: Seq[ChatCompletionBatchRequest],
      settings: CreateChatCompletionSettings,
      pollingInterval: FiniteDuration = 30.seconds,
      timeout: Option[FiniteDuration] = None,
      deleteBatchAfterUse: Boolean = false
    )(
      implicit ec: ExecutionContext,
      scheduler: AsyncScheduler
    ): Future[Seq[ChatCompletionBatchResultItem]] =
      createChatCompletionBatchAndWaitForResultsCall(
        requests,
        settings,
        pollingInterval,
        timeout,
        deleteBatchAfterUse
      ).toFuture

    /**
     * [[createChatCompletionBatchAndWaitForResults]] as a lazy call (since 2.1.0): nothing is
     * sent until it runs, and every run is a new batch. Polling sleeps on the run's clock - on
     * ZIO ZIO's `Clock`, so a `TestClock` drives it - and every request is the service's own
     * call (on zio-http native).
     */
    def createChatCompletionBatchAndWaitForResultsCall(
      requests: Seq[ChatCompletionBatchRequest],
      settings: CreateChatCompletionSettings,
      pollingInterval: FiniteDuration = 30.seconds,
      timeout: Option[FiniteDuration] = None,
      deleteBatchAfterUse: Boolean = false
    )(
      implicit scheduler: AsyncScheduler
    ): AsyncCall[Seq[ChatCompletionBatchResultItem]] = AsyncCall.defer {
      val model = settings.model

      def pollUntilDone(batchId: String): AsyncCall[ChatCompletionBatchInfo] =
        batchService.getChatCompletionBatchCall(batchId, model).flatMap { info =>
          if (info.isDone)
            AsyncCall.successful(info)
          else {
            logger.debug(
              s"Chat-completion batch '$batchId' still in progress (${info.providerStatus}) - polling again in $pollingInterval."
            )
            AsyncCall.sleep(pollingInterval).flatMap(_ => pollUntilDone(batchId))
          }
        }

      // the wait - not the submission, nor the results' download - is what the timeout limits;
      // when it passes, one last look: a batch finished since the last poll is not timed out
      // (a timer the scheduler refuses leaves the wait unlimited, with a warning)
      def waitForIt(batchId: String): AsyncCall[ChatCompletionBatchInfo] =
        timeout match {
          case None => pollUntilDone(batchId)
          case Some(limit) =>
            val limitPassed =
              new TimeoutException(s"The wait for batch '$batchId' passed $limit.")
            pollUntilDone(batchId).timeout(limit, limitPassed).recoverWith {
              case e if e eq limitPassed =>
                batchService.getChatCompletionBatchCall(batchId, model).flatMap { info =>
                  if (info.isDone)
                    AsyncCall.successful(info)
                  else
                    AsyncCall.failed(
                      new OpenAIScalaBatchTimeoutException(
                        s"Chat-completion batch '$batchId' did not finish within the requested timeout of $limit. " +
                          "The batch keeps processing - poll getChatCompletionBatch with this id to pick it up later."
                      )
                    )
                }
            }
        }

      def cleanup(batchId: String): AsyncCall[Unit] =
        if (deleteBatchAfterUse)
          batchService.deleteChatCompletionBatchCall(batchId, model).map(_ => ()).recover {
            case e =>
              logger.warn(
                s"Failed to delete the chat-completion batch '$batchId': ${e.getMessage}"
              )
          }
        else
          AsyncCall.unit

      for {
        batch <- batchService.createChatCompletionBatchCall(requests, settings)

        _ = logger.debug(
          s"Chat-completion batch '${batch.id}' with ${requests.size} request(s) submitted."
        )

        finishedBatch <- waitForIt(batch.id)

        results <- finishedBatch.status match {
          case ChatCompletionBatchStatus.Completed | ChatCompletionBatchStatus.Cancelled =>
            // cancelled batches may still contain partial results
            batchService
              .retrieveChatCompletionBatchResultsCall(batch.id, model)
              .transformWith(result =>
                cleanup(batch.id).transformWith(_ => AsyncCall.fromTry(result))
              )

          case failedStatus =>
            AsyncCall.failed[Seq[ChatCompletionBatchResultItem]](
              new OpenAIScalaClientException(
                s"Chat-completion batch '${batch.id}' finished with the status '$failedStatus' (provider status: '${finishedBatch.providerStatus}')."
              )
            )
        }
      } yield results
    }

    /**
     * Typed sibling of [[createChatCompletionBatchAndWaitForResults]] - the batch counterpart
     * of `createChatCompletionWithJSONFullResponse`: runs the whole batch flow and JSON-parses
     * each response into `T`, returning one typed item per request '''in request order'''
     * (provider batch results are unordered - re-association by `customId` happens here).
     *
     * JSON schema handling mirrors the synchronous path: the schema is `settings.jsonSchema`,
     * else the one inferred from `T` ([[InferredJsonSchema]]); when there is one,
     * [[handleOutputJsonSchema]] is applied to '''each''' request's messages (the
     * prompt-appendix fallback for non-json-schema models is per-message) and once to the
     * shared settings (that half depends only on the model, so it is identical across
     * requests).
     *
     * Per-item outcomes never fail the whole future: a provider-side error passes through as
     * `Left`, an unparseable response maps to `Left(code = "response_parse_error")`, and a
     * request whose `customId` is absent from the results maps to `Left(code =
     * "missing_result")`. The future itself fails only for batch-level errors (submit failure,
     * terminal `Failed`/`Expired` status, or `timeout` - the timeout error message carries the
     * batch id so it can be picked up later).
     *
     * Failover mirrors the sync path's `failoverModels`: on a terminal batch-level failure the
     * whole batch is resubmitted with the next model (json-schema handling recomputed per
     * model). A wait timeout ([[io.cequence.openaiscala.OpenAIScalaBatchTimeoutException]])
     * deliberately does NOT fail over - the batch keeps processing server-side, so
     * resubmitting the work elsewhere would double it.
     *
     * @param requests
     *   Requests to batch, each with a unique `customId` and its messages.
     * @param settings
     *   Chat-completion settings (model, jsonSchema, ...) shared by all requests.
     * @param failoverModels
     *   Models to resubmit the whole batch with (in order) after a terminal batch-level
     *   failure of the previous one.
     */
    def createChatCompletionBatchWithJSON[T: Format: InferredJsonSchema](
      requests: Seq[ChatCompletionBatchRequest],
      settings: CreateChatCompletionSettings,
      pollingInterval: FiniteDuration = 30.seconds,
      timeout: Option[FiniteDuration] = None,
      deleteBatchAfterUse: Boolean = false,
      failoverModels: Seq[String] = Nil,
      taskNameForLogging: Option[String] = None,
      jsonSchemaModels: Seq[String] = Nil,
      enforceMode: Option[ChatCompletionResponseFormatType] = None,
      parseJson: String => JsValue = defaultParseJsonOrRepair
    )(
      implicit ec: ExecutionContext,
      scheduler: AsyncScheduler
    ): Future[Seq[ChatCompletionBatchTypedResultItem[T]]] =
      createChatCompletionBatchWithJSONCall[T](
        requests,
        settings,
        pollingInterval,
        timeout,
        deleteBatchAfterUse,
        failoverModels,
        taskNameForLogging,
        jsonSchemaModels,
        enforceMode,
        parseJson
      ).toFuture

    /**
     * [[createChatCompletionBatchWithJSON]] as a lazy call (since 2.1.0): nothing is sent
     * until it runs; polling sleeps on the run's clock (on ZIO ZIO's `Clock`) and every
     * request is the service's own call. Non-unique custom ids fail the call (an
     * `IllegalArgumentException`).
     */
    def createChatCompletionBatchWithJSONCall[T: Format: InferredJsonSchema](
      requests: Seq[ChatCompletionBatchRequest],
      settings: CreateChatCompletionSettings,
      pollingInterval: FiniteDuration = 30.seconds,
      timeout: Option[FiniteDuration] = None,
      deleteBatchAfterUse: Boolean = false,
      failoverModels: Seq[String] = Nil,
      taskNameForLogging: Option[String] = None,
      jsonSchemaModels: Seq[String] = Nil,
      enforceMode: Option[ChatCompletionResponseFormatType] = None,
      parseJson: String => JsValue = defaultParseJsonOrRepair
    )(
      implicit scheduler: AsyncScheduler
    ): AsyncCall[Seq[ChatCompletionBatchTypedResultItem[T]]] = AsyncCall.defer {
      require(
        requests.map(_.customId).distinct.size == requests.size,
        "Batch request custom ids must be unique."
      )

      val taskNameForLoggingFinal =
        taskNameForLogging.getOrElse("JSON-based chat-completion batch")

      def parseItem(
        customId: String,
        response: ChatCompletionResponse
      ): ChatCompletionBatchTypedResultItem[T] = {
        val outcome =
          try {
            parseJsonResponse[T](
              response,
              taskNameForLoggingFinal,
              parseJson,
              itemLabelForLogging = Some(customId)
            ).left.map(errorMessage =>
              ChatCompletionBatchError(errorMessage, code = Some("response_parse_error"))
            )
          } catch {
            case e: Exception =>
              Left(
                ChatCompletionBatchError(
                  s"Failed to parse the response as JSON: ${e.getMessage}",
                  code = Some("response_parse_error")
                )
              )
          }

        // on a parse failure keep the raw response on the item - it was billed, so callers
        // can still account for its usage
        ChatCompletionBatchTypedResultItem(
          customId,
          outcome,
          errorResponse = if (outcome.isLeft) Some(response) else None
        )
      }

      if (requests.isEmpty)
        AsyncCall.successful(Nil)
      else {
        // mirror the sync JSON path: adapt each request's messages and the shared settings
        // (recomputed per candidate model - json-schema mode is model-dependent)
        def adaptForSettings(
          currentSettings: CreateChatCompletionSettings
        ): (Seq[ChatCompletionBatchRequest], CreateChatCompletionSettings) =
          if (currentSettings.jsonSchema.isDefined) {
            val adapted = requests.map { request =>
              val (newMessages, newSettings) = handleOutputJsonSchema(
                request.messages,
                currentSettings,
                taskNameForLoggingFinal,
                jsonSchemaModels,
                enforceMode
              )
              (request.copy(messages = newMessages), newSettings)
            }
            // the settings transformation depends only on the model, hence identical for all
            (adapted.map(_._1), adapted.head._2)
          } else {
            (requests, currentSettings)
          }

        // submit with the primary model; on a terminal batch-level failure (submit error,
        // Failed/Expired status) fail over to the next model. A wait TIMEOUT deliberately
        // does NOT fail over - the batch keeps processing server-side, so resubmitting the
        // work elsewhere would double it.
        def attempt(
          allSettingsInOrder: Seq[CreateChatCompletionSettings]
        ): AsyncCall[Seq[ChatCompletionBatchResultItem]] = {
          val currentSettings = allSettingsInOrder.head
          val (requestsFinal, settingsFinal) = adaptForSettings(currentSettings)

          createChatCompletionBatchAndWaitForResultsCall(
            requestsFinal,
            settingsFinal,
            pollingInterval,
            timeout,
            deleteBatchAfterUse
          ).recoverWith {
            case e: OpenAIScalaBatchTimeoutException =>
              AsyncCall.failed(e)

            case e if allSettingsInOrder.tail.nonEmpty =>
              logger.warn(
                s"${taskNameForLoggingFinal.capitalize} batch failed for the model '${currentSettings.model}' - failing over to '${allSettingsInOrder.tail.head.model}'. Cause: ${e.getMessage}"
              )
              attempt(allSettingsInOrder.tail)
          }
        }

        val settingsWithSchema = withInferredSchema[T](settings, taskNameForLoggingFinal)

        attempt(
          settingsWithSchema +: failoverModels.map(model =>
            settingsWithSchema.copy(model = model)
          )
        ).map { items =>
          val itemsByCustomId = items.map(item => item.customId -> item).toMap

          // emit results in request order; a request with no result gets a typed error
          requests.map { request =>
            itemsByCustomId.get(request.customId) match {
              case Some(item) =>
                item.result match {
                  case Right(response) => parseItem(request.customId, response)
                  case Left(error) =>
                    ChatCompletionBatchTypedResultItem[T](request.customId, Left(error))
                }

              case None =>
                ChatCompletionBatchTypedResultItem[T](
                  request.customId,
                  Left(
                    ChatCompletionBatchError(
                      s"No result returned for the custom id '${request.customId}'.",
                      code = Some("missing_result")
                    )
                  )
                )
            }
          }
        }
      }
    }
  }

  private def getJsonSchemaModelsFromConfig(): Seq[String] = {
    import scala.collection.JavaConverters._
    val configPath = s"$configPrefix.models-supporting-json-schema"
    if (clientConfig.hasPath(configPath)) {
      clientConfig.getStringList(configPath).asScala.toSeq
    } else {
      Nil
    }
  }

  /**
   * Shared JSON tail of the typed sync
   * ([[OpenAIChatCompletionImplicits.createChatCompletionWithJSONFullResponse]]) and batch
   * ([[OpenAIChatCompletionBatchImplicits.createChatCompletionBatchWithJSON]]) paths: cleans
   * up the response content, parses it, logs an empty-object diagnostic (incl. usage), and
   * converts it to `T`. Exceptions thrown by `parseJson` propagate to the caller - the sync
   * path wraps them (and the `Left` conversion failure) into a response-carrying
   * [[io.cequence.openaiscala.OpenAIScalaJsonParseException]] failing the future, the batch
   * path maps them to a per-item error.
   */
  private def parseJsonResponse[T: Format](
    response: ChatCompletionResponse,
    taskNameForLogging: String,
    parseJson: String => JsValue,
    itemLabelForLogging: Option[String] = None
  ): Either[String, (T, ChatCompletionResponse)] = {
    val contentJson = cleanupJsonContent(response.contentHead)
    val json = parseJson(contentJson)

    // logging only block
    json match {
      case obj: JsObject if obj.fields.isEmpty =>
        val stopReason = response.choices.headOption.flatMap(_.finish_reason).getOrElse("N/A")
        val usageInfo = response.usage.map { u =>
          val reasoning = u.completion_tokens_details.flatMap(_.reasoning_tokens).getOrElse(0)
          s"input: ${u.prompt_tokens}, output: ${u.completion_tokens.getOrElse(0)}, reasoning: $reasoning"
        }.getOrElse("N/A")
        val itemPart =
          itemLabelForLogging.map(label => s" for the request '$label'").getOrElse("")

        logger.error(
          s"${taskNameForLogging.capitalize} returned an empty JSON object$itemPart. Stop reason: $stopReason, model: ${response.model}, usage: [$usageInfo]."
        )
      case _ =>
    }

    json
      .asOpt[T]
      .map(value => Right((value, response)))
      .getOrElse(
        Left(s"Failed to parse JSON response into the expected type. Response: $contentJson")
      )
  }

  def cleanupJsonContent(content: String): String = {
    val trimmed = content.trim.stripPrefix("```json").stripSuffix("```").trim
    trimmed.dropWhile(char => char != '{' && char != '[')
  }

  def defaultParseJsonOrRepair(
    jsonString: String
  ): JsValue = try {
    Json.parse(jsonString)
  } catch {
    case e: JsonProcessingException =>
      logger.error(
        s"Failed to parse JSON response normally; attempting to repair it now. Error: ${e.getMessage()}."
      )
      val repairedJsonString = JsonRepair.repair(jsonString)
      Json.parse(repairedJsonString)
  }

  // the settings' own schema, else the one inferred from T (none for a JSON value or a type
  // that does not derive)
  private def withInferredSchema[T: InferredJsonSchema](
    settings: CreateChatCompletionSettings,
    taskNameForLogging: String
  ): CreateChatCompletionSettings =
    if (settings.jsonSchema.isDefined) settings
    else
      InferredJsonSchema[T].jsonSchemaDef match {
        case Some(definition) =>
          logger.debug(
            s"Inferred the JSON schema '${definition.name}' (strict: ${definition.strict}) for ${taskNameForLogging}."
          )
          settings.copy(jsonSchema = Some(definition))

        case None => settings
      }

  private def requireJsonEnforceMode(
    enforceMode: Option[ChatCompletionResponseFormatType]
  ): Unit =
    require(
      !enforceMode.contains(ChatCompletionResponseFormatType.text),
      "enforceMode takes json_schema or json_object - text asks for no JSON."
    )

  /**
   * The messages and settings of a JSON call: native `json_schema` (`response_format:
   * json_schema`, the schema sent as it is) for a model listed in `jsonSchemaModels` - or,
   * when that is empty, in `models-supporting-json-schema` - else JSON-object mode
   * (`response_format: json_object`, the schema appended to the last user message, see
   * [[jsonSchemaFromPrompt]]). `enforceMode` overrides the lists: `Some(json_schema)` or
   * `Some(json_object)` picks that mode for any model; `Some(text)` is refused.
   */
  def handleOutputJsonSchema(
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings,
    taskNameForLogging: String,
    jsonSchemaModels: Seq[String] = Nil,
    enforceMode: Option[ChatCompletionResponseFormatType] = None
  ): (Seq[BaseMessage], CreateChatCompletionSettings) = {
    requireJsonEnforceMode(enforceMode)

    // Use explicitly provided JSON schema models if available,
    // otherwise fall back to models configured in openai-scala-client.conf
    val jsonSchemaModelsFinal =
      if (jsonSchemaModels.nonEmpty)
        jsonSchemaModels
      else
        getJsonSchemaModelsFromConfig()

    val jsonSchemaDef = settings.jsonSchema.getOrElse(
      throw new IllegalArgumentException("JSON schema is not defined but expected.")
    )
    val jsonSchemaJson = Json.toJson(jsonSchemaDef.structure)
    val jsonSchemaString = Json.prettyPrint(jsonSchemaJson)

    // the Bedrock cross-region spelling of an OpenAI model (`us.openai.gpt-5.6-luna`,
    // `global.openai.gpt-6-sol`) matches its bare id too - live-verified 2026-09-26 that those
    // profiles honour json_schema like the direct API
    val canonicalModel =
      io.cequence.openaiscala.service.adapter.ChatCompletionSettingsConversions
        .canonicalOpenAIModel(settings.model)

    // to be more robust we also match models with a suffix
    def listed =
      jsonSchemaModelsFinal.exists { model =>
        settings.model.equals(model) || settings.model.endsWith("-" + model) ||
        (canonicalModel != settings.model && canonicalModel.equals(model))
      }

    val schemaMode = enforceMode match {
      case Some(ChatCompletionResponseFormatType.json_schema) => true
      case Some(ChatCompletionResponseFormatType.json_object) => false
      case _                                                  => listed
    }
    val how = if (enforceMode.isDefined) "enforced" else "by the model lists"

    val (settingsFinal, addJsonToPrompt) = {
      if (schemaMode) {
        logger.debug(
          s"Using OpenAI json schema mode ($how) for ${taskNameForLogging} and the model '${settings.model}' - name: ${jsonSchemaDef.name}, strict: ${jsonSchemaDef.strict}, structure:\n${jsonSchemaString}"
        )

        (
          settings.copy(
            response_format_type = Some(ChatCompletionResponseFormatType.json_schema)
          ),
          false
        )
      } else {
        // otherwise we failover to json object format and pass json schema to the user prompt

        logger.debug(
          s"Using JSON object mode ($how) for ${taskNameForLogging} and the model '${settings.model}'. Also passing a JSON schema as part of a user prompt."
        )

        (
          settings.copy(
            response_format_type = Some(ChatCompletionResponseFormatType.json_object),
            jsonSchema = None
          ),
          true
        )
      }
    }

    val messagesFinal = if (addJsonToPrompt) {
      if (messages.nonEmpty && messages.last.role == ChatRole.User) {
        val outputJSONFormatAppendix = "\n\n" + jsonSchemaAppendix(jsonSchemaString)

        val newUserMessage = messages.last match {
          case x: UserMessage =>
            x.copy(
              content = x.content + outputJSONFormatAppendix
            )
          case x: UserSeqMessage =>
            // Append the schema as a new TextContent block so VLM messages
            // (UserSeqMessage with FileContent / ImageURLContent attached) still work.
            x.copy(
              content = x.content :+ TextContent(outputJSONFormatAppendix)
            )
          case _ => throw new IllegalArgumentException("Invalid message type")
        }

        logger.debug(s"Appended a JSON schema to a message:\n${newUserMessage match {
            case m: UserMessage    => m.content
            case m: UserSeqMessage => m.content.toString
            case other             => other.toString
          }}")

        messages.dropRight(1) :+ newUserMessage
      } else {
        val outputJSONFormatAppendix = jsonSchemaAppendix(jsonSchemaString)

        logger.debug(
          s"Appended a JSON schema to an empty message:\n${outputJSONFormatAppendix}"
        )

        // need to create a new user message
        messages :+ UserMessage(outputJSONFormatAppendix)
      }
    } else {
      messages
    }

    (messagesFinal, settingsFinal)
  }

  private val JsonSchemaOpenTag = "<output_json_schema>"
  private val JsonSchemaCloseTag = "</output_json_schema>"

  // the schema as handleOutputJsonSchema appends it to the prompt in JSON-object mode
  private def jsonSchemaAppendix(jsonSchemaString: String) =
    s"$JsonSchemaOpenTag\n$jsonSchemaString\n$JsonSchemaCloseTag"

  // a text ending with the appendix: the text before it (null for a message of its own), and
  // the schema
  private val EndingWithJsonSchema = (
    "(?s)(?:(.*)\\n\\n)?" + Pattern.quote(JsonSchemaOpenTag) + "\\n(.*)\\n" +
      Pattern.quote(JsonSchemaCloseTag) + "\\s*"
  ).r

  /**
   * The JSON schema [[handleOutputJsonSchema]] appended to the last user message in
   * JSON-object mode (for a model not listed under `models-supporting-json-schema`), and the
   * messages without it - None when the last message carries no such schema. It lets a service
   * that can only answer with a schema (a decision model's adapter) serve such a request
   * anyway.
   */
  def jsonSchemaFromPrompt(
    messages: Seq[BaseMessage]
  ): Option[(Seq[BaseMessage], JsValue)] = {
    // the text before the appendix (None for a message of the schema alone), and the schema
    def split(text: String): Option[(Option[String], JsValue)] =
      text match {
        case EndingWithJsonSchema(before, schema) =>
          Try(Json.parse(schema)).toOption.collect { case json: JsObject =>
            Option(before) -> json
          }
        case _ => None
      }

    messages.lastOption.flatMap {
      case message: UserMessage =>
        split(message.content).map { case (before, schema) =>
          // a message of the schema alone was added for it; one the schema was appended to
          // keeps its text, even an empty one
          val others = messages.init
          before.fold(others)(rest => others :+ message.copy(content = rest)) -> schema
        }

      case message: UserSeqMessage =>
        // the appendix was added as a part of its own
        message.content.lastOption.collect { case TextContent(text) => text }
          .flatMap(split)
          .collect {
            case (before, schema) if before.forall(_.trim.isEmpty) =>
              (messages.init :+ message.copy(content = message.content.init)) -> schema
          }

      case _ => None
    }
  }

  def toStrictSchema(jsonSchema: JsonSchemaOrMap): Map[String, Any] = {
    val schemaMap: Map[String, Any] = jsonSchema match {
      case Left(schema) =>
        val json = Json.toJson(schema).as[JsObject]
        JsonUtil.toValueMap(json)

      case Right(schema) => schema
    }

    // "additionalProperties" -> false on every "object" type - also inside arrays (`anyOf`, how
    // an Option field derives) and on a nullable object (`"type": ["object", "null"]`)
    def addFlag(value: Any): Any =
      value match {
        case Some(inner)                      => addFlag(inner)
        case map: Map[String, Any] @unchecked => addFlagAux(map)
        case seq: scala.collection.Seq[_]     => seq.map(addFlag)
        case other                            => other
      }

    // a type array's elements come wrapped in `Some` from `JsonUtil.toValueMap`
    def isObject(tpe: Any): Boolean =
      tpe match {
        case Some(inner)                  => isObject(inner)
        case "object"                     => true
        case seq: scala.collection.Seq[_] => seq.exists(isObject)
        case _                            => false
      }

    def addFlagAux(map: Map[String, Any]): Map[String, Any] = {
      val newMap = map.map { case (key, value) => key -> addFlag(value) }

      if (map.get("type").exists(isObject))
        newMap + ("additionalProperties" -> false)
      else
        newMap
    }

    addFlagAux(schemaMap)
  }

  /**
   * Typed variant of [[toStrictSchema]]: forces `additionalProperties = Some(false)` on every
   * nested [[JsonSchema.Object]] (overrides any caller-supplied value, as OpenAI strict mode
   * requires).
   */
  def toStrictSchema(jsonSchema: JsonSchema): JsonSchema =
    JsonSchema.setAdditionalPropertiesToFalse(jsonSchema, overrideExisting = true)
}
