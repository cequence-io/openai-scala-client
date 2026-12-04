package io.cequence.openaiscala.typesafe.service

import io.cequence.openaiscala.typesafe.domain.{ModelMetadata, Question, SystemOneResponse}
import io.cequence.wsclient.service.CloseableService
import io.cequence.wsclient.stream.AsyncCall
import play.api.libs.json.{JsString, JsValue}

import scala.concurrent.Future

/**
 * TypeSafe AI's System One API: send a `state` plus named typed questions, get typed answers
 * with calibrated probabilities back - a decision model, not a chat one, so there is no
 * streaming; `TypeSafeServiceFactory.asOpenAI` puts it behind the chat interface for
 * JSON-schema structured output. Liquid AI's d1 and Perplexity's Decisions API
 * (`pplx-decider-v1.1-27b`, images in the state too) take the same questions
 * (`TypeSafeServiceFactory.liquid` / `perplexity`).
 *
 * Errors are [[TypeSafeScalaClientException]]s classified by status and body
 * (`TypeSafeScalaUnauthorizedException`, `TypeSafeScalaTokenCountExceededException`,
 * `TypeSafeScalaRateLimitException`, `TypeSafeScalaEngineOverloadedException`, ...), each
 * carrying the HTTP code, the API's `error_type` and the request id; [[TypeSafeRetryable]]
 * says which to retry and [[TypeSafeServiceAdapters.retry]] does so. Through the OpenAI
 * adapter ([[TypeSafeServiceFactory.asOpenAI]]) they surface as the shared `OpenAIScala*`
 * exceptions with the native one as the cause.
 *
 * @see
 *   <a href="https://docs.typesafe.ai/api">TypeSafe API reference</a>
 */
trait TypeSafeService extends CloseableService {

  /** The model used when a call names none - `jev-latest` unless configured otherwise. */
  def defaultModel: String

  /**
   * Whether this service's host reads images (`DecisionProvider.readsImages`) - the OpenAI
   * adapters over it ([[TypeSafeServiceFactory.asOpenAI(service* asOpenAI(service)]],
   * `asOpenAIDecisions(service)`) map image content only then. A service of
   * [[TypeSafeServiceFactory]] knows it from its provider, the retry adapter from the service
   * it wraps; any other implementation says `false` unless it overrides this.
   */
  def readsImages: Boolean = false

  /**
   * Evaluates every question against the state, in one call. Ask everything you might need at
   * once (questions are evaluated independently and in parallel) and let your code decide what
   * matters.
   *
   * @param state
   *   the content the questions refer to - text, or a JSON object / array
   * @param questions
   *   questions keyed by a name of your choosing (at least one)
   * @param model
   *   a model name or alias from [[listModels]]
   * @return
   *   one [[io.cequence.openaiscala.typesafe.domain.Answer]] per question, under its name
   */
  def systemOne(
    state: JsValue,
    questions: Map[String, Question],
    model: String = defaultModel
  ): Future[SystemOneResponse]

  /** [[systemOne]] over a text state. */
  def systemOne(
    state: String,
    questions: Map[String, Question]
  ): Future[SystemOneResponse] =
    systemOne(JsString(state), questions, defaultModel)

  /** [[systemOne]] over a text state, with an explicit model. */
  def systemOne(
    state: String,
    questions: Map[String, Question],
    model: String
  ): Future[SystemOneResponse] =
    systemOne(JsString(state), questions, model)

  /**
   * [[systemOne]] as a lazy call (since 2.1.0): nothing is sent until it runs, and every run
   * is a new request; the request checks fail the call instead of throwing. ZIO runs it
   * natively (`call.toZIO`) - on the zio-http engine the request is the engine's own effect,
   * so interrupting the fiber aborts it. The default runs [[systemOne]] per run; the service
   * the factory builds overrides it natively.
   */
  def systemOneCall(
    state: JsValue,
    questions: Map[String, Question],
    model: String = defaultModel
  ): AsyncCall[SystemOneResponse] =
    AsyncCall.future(systemOne(state, questions, model))

  /** [[systemOneCall]] over a text state. */
  def systemOneCall(
    state: String,
    questions: Map[String, Question]
  ): AsyncCall[SystemOneResponse] =
    systemOneCall(JsString(state), questions, defaultModel)

  /** [[systemOneCall]] over a text state, with an explicit model. */
  def systemOneCall(
    state: String,
    questions: Map[String, Question],
    model: String
  ): AsyncCall[SystemOneResponse] =
    systemOneCall(JsString(state), questions, model)

  /** The models and aliases available to the account. */
  def listModels: Future[Seq[ModelMetadata]]

  /**
   * `listModels` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def listModelsCall: AsyncCall[Seq[ModelMetadata]] =
    AsyncCall.future(listModels)
}
