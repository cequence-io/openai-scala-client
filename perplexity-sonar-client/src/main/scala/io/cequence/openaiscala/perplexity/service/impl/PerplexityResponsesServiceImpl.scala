package io.cequence.openaiscala.perplexity.service.impl

import io.cequence.wsclient.stream.AsyncCall

import io.cequence.wsclient.stream.AsyncStream

import io.cequence.openaiscala.domain.agents.{
  AgentInput,
  AgentSessionEvent,
  CreateAgentSessionSettings
}
import io.cequence.openaiscala._
import io.cequence.openaiscala.domain.{BaseMessage, SortOrder}
import io.cequence.openaiscala.domain.response.{
  ChatCompletionChunkResponse,
  TextCompletionResponse
}
import io.cequence.openaiscala.domain.responsesapi.JsonFormats._
import io.cequence.openaiscala.domain.responsesapi._
import io.cequence.openaiscala.domain.settings.{
  CreateChatCompletionSettings,
  CreateCompletionSettings
}
import io.cequence.openaiscala.perplexity.service._
import io.cequence.openaiscala.service.{
  ClassifiedStreamingWSClient,
  OpenAIResponsesService,
  OpenAIStreamedServiceExtra,
  PathSegment,
  ResponsesToolApprovalsUnsupported
}
import io.cequence.wsclient.JsonUtil.JsonOps
import io.cequence.wsclient.ResponseImplicits.JsonSafeOps
import io.cequence.wsclient.domain.{
  CequenceWSTimeoutException,
  CequenceWSUnknownHostException,
  SiteBinding,
  WsRequestContext
}
import io.cequence.wsclient.service.spi.{WSClientEngineRegistry, TransportSettings}
import io.cequence.wsclient.service.{WSClientEngine, WSClientOutputStreamCore}
import play.api.libs.json.{JsObject, Json}

import org.slf4j.LoggerFactory

import java.net.UnknownHostException
import java.util.concurrent.TimeoutException
import scala.concurrent.{ExecutionContext, Future}

/**
 * The OpenAI Responses API surface of Perplexity's Agent API - `POST /v1/responses` is
 * Perplexity's alias of `/v1/agent` for OpenAI SDK compatibility - backing
 * `SonarServiceFactory.agentAsOpenAI` (the core Responses chat adapter runs on top of it). It
 * speaks the core Responses domain and JSON; create, retrieve and the typed stream are
 * supported, the rest of the OpenAI Responses API is not. Errors are classified as
 * [[PerplexityScalaClientException]]s and repacked onto the shared `OpenAIScala*` types (the
 * Perplexity exception - with its `errorType` / `requestId` - as the cause).
 */
private[service] class PerplexityResponsesServiceImpl(
  apiKey: String,
  baseUrl: String,
  externalEngine: Option[WSClientEngine with WSClientOutputStreamCore] = None
)(
  override implicit val ec: ExecutionContext
) extends OpenAIResponsesService
    with OpenAIStreamedServiceExtra
    with ResponsesToolApprovalsUnsupported
    with ClassifiedStreamingWSClient {

  // the calls go to the engine's own calls - native on zio-http (since 2.1.0). Safe: this
  // service overrides no `execXRich` the calls would bypass
  override protected def nativeCalls: Boolean = true

  private val logger = LoggerFactory.getLogger(getClass)

  override protected type PEP = EndPoint
  override protected type PT = Param

  override protected val engine: WSClientEngine with WSClientOutputStreamCore =
    externalEngine.getOrElse(WSClientEngineRegistry.outputStreamed(TransportSettings()))

  override protected def ownsEngine: Boolean = externalEngine.isEmpty

  override protected val site: SiteBinding =
    SiteBinding(
      baseUrl,
      WsRequestContext(authHeaders = Seq(("Authorization", s"Bearer $apiKey"))),
      label = Some("perplexity-responses")
    )

  override protected def handleErrorCodes(
    httpCode: Int,
    message: String
  ): Nothing =
    throw PerplexityResponsesServiceImpl.toOpenAIException(
      HandlePerplexityErrorCodes.toException(httpCode, message)
    )

  override def createModelResponse(
    inputs: Inputs,
    settings: CreateModelResponseSettings
  ): Future[Response] =
    createModelResponseCall(inputs, settings).toFuture

  override def createModelResponseCall(
    inputs: Inputs,
    settings: CreateModelResponseSettings
  ): AsyncCall[Response] =
    AsyncCall.defer {
      execPOSTBodyCall(
        EndPoint.responses,
        body = requestBody(inputs, settings, stream = false)
      ).map(_.asSafeJson[Response]).mapError(transportError)
    }

  override def getModelResponse(
    responseId: String,
    include: Seq[String]
  ): Future[Response] =
    getModelResponseCall(responseId, include).toFuture

  override def getModelResponseCall(
    responseId: String,
    include: Seq[String]
  ): AsyncCall[Response] =
    AsyncCall.defer {
      execGETCall(EndPoint.responses, endPointParam = Some(PathSegment(responseId)))
        .map(_.asSafeJson[Response])
        .mapError(transportError)
    }

  override def createModelResponseStreamed(
    inputs: Inputs,
    settings: CreateModelResponseSettings
  ): AsyncStream[ResponseStreamEvent] =
    execRawStream(
      EndPoint.responses,
      "POST",
      bodyParams = requestBody(inputs, settings, stream = true).fields.toList.map {
        case (name, value) => Param.Raw(name) -> Some(value)
      },
      extraHeaders = Seq("Accept" -> "text/event-stream")
    ).via(ServerSentEvents.jsonPayloads()).map { json =>
      if ((json \ "type").isEmpty && (json \ "error").isDefined)
        throw PerplexityResponsesServiceImpl.toOpenAIException(
          HandlePerplexityErrorCodes
            .fromErrorBody(json)
            .getOrElse(new PerplexityScalaClientException(json.toString()))
        )
      else
        json.asSafe[ResponseStreamEvent]
    }

  private def requestBody(
    inputs: Inputs,
    settings: CreateModelResponseSettings,
    stream: Boolean
  ): JsObject = {
    // Perplexity answers text.format = json_object with an empty {} (json_schema works)
    val jsonObjectDropped =
      settings.text.exists(_.format == ResponseFormat.JsonObject)

    if (jsonObjectDropped)
      logger.debug(
        "Perplexity Responses: dropping text.format = json_object (answered with an empty object)"
      )

    // Perplexity's Agent API documents no text.verbosity and no format but json_schema (its
    // OpenAPI spec, 2026-09-25) - so only a JSON schema is sent, without the verbosity
    if (settings.text.exists(_.verbosity.isDefined))
      logger.warn("Perplexity Responses: text.verbosity is not supported, dropping it")

    val text =
      settings.text.collect {
        case config @ TextResponseConfig(_: ResponseFormat.JsonSchemaSpec, _) =>
          config.copy(verbosity = None)
      }

    val effective = settings.copy(text = text)

    Json
      .toJsObject(effective.copy(stream = Some(stream)))(createModelResponseSettingsFormat) ++
      Json.obj("input" -> inputsWrites.writes(inputs))
  }

  private def transportError: PartialFunction[Throwable, Throwable] = {
    case e @ (_: CequenceWSTimeoutException | _: TimeoutException) =>
      new OpenAIScalaClientTimeoutException(e.getMessage, e)
    case e @ (_: CequenceWSUnknownHostException | _: UnknownHostException) =>
      new OpenAIScalaClientUnknownHostException(e.getMessage, e)
  }

  // ---- not offered by Perplexity's Responses alias ----

  private def unsupported(what: String) =
    new OpenAIScalaClientException(
      s"$what is not supported by Perplexity's Agent API (OpenAI Responses alias) - use SonarService for its native operations."
    )

  override def deleteModelResponse(responseId: String): Future[DeleteResponse] =
    deleteModelResponseCall(responseId).toFuture

  override def deleteModelResponseCall(
    responseId: String
  ): AsyncCall[DeleteResponse] =
    AsyncCall.defer {
      AsyncCall.failed(unsupported("deleteModelResponse"))
    }

  override def cancelModelResponse(responseId: String): Future[Response] =
    cancelModelResponseCall(responseId).toFuture

  override def cancelModelResponseCall(
    responseId: String
  ): AsyncCall[Response] =
    AsyncCall.defer {
      AsyncCall.failed(
        unsupported("cancelModelResponse (use SonarService.cancelAgentResponse)")
      )
    }

  override def getModelResponseInputTokenCounts(
    inputs: Inputs,
    settings: GetInputTokensCountSettings
  ): Future[InputTokensCount] =
    getModelResponseInputTokenCountsCall(inputs, settings).toFuture

  override def getModelResponseInputTokenCountsCall(
    inputs: Inputs,
    settings: GetInputTokensCountSettings
  ): AsyncCall[InputTokensCount] =
    AsyncCall.defer {
      AsyncCall.failed(unsupported("getModelResponseInputTokenCounts"))
    }

  override def listModelResponseInputItems(
    responseId: String,
    after: Option[String],
    before: Option[String],
    include: Seq[String],
    limit: Option[Int],
    order: Option[SortOrder]
  ): Future[InputItemsResponse] =
    listModelResponseInputItemsCall(responseId, after, before, include, limit, order).toFuture

  override def listModelResponseInputItemsCall(
    responseId: String,
    after: Option[String],
    before: Option[String],
    include: Seq[String],
    limit: Option[Int],
    order: Option[SortOrder]
  ): AsyncCall[InputItemsResponse] =
    AsyncCall.defer {
      AsyncCall.failed(unsupported("listModelResponseInputItems"))
    }

  override def createCompletionStreamed(
    prompt: String,
    settings: CreateCompletionSettings
  ): AsyncStream[TextCompletionResponse] =
    AsyncStream.failed(unsupported("createCompletionStreamed"))

  override def createChatCompletionStreamed(
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings
  ): AsyncStream[ChatCompletionChunkResponse] =
    AsyncStream.failed(
      unsupported("createChatCompletionStreamed on the raw Responses service")
    )

  override def createAgentSessionStreamed(
    settings: CreateAgentSessionSettings,
    input: AgentInput
  ): AsyncStream[AgentSessionEvent] =
    AsyncStream.failed(unsupported("the OpenAI Agents API (createAgentSessionStreamed)"))

  override def streamAgentSessionEvents(
    sessionId: String
  ): AsyncStream[AgentSessionEvent] =
    AsyncStream.failed(unsupported("the OpenAI Agents API (streamAgentSessionEvents)"))
}

private[service] object PerplexityResponsesServiceImpl {

  /** The shared `OpenAIScala*` view of a Perplexity exception (kept as the cause). */
  def toOpenAIException(e: PerplexityScalaClientException): OpenAIScalaClientException =
    e match {
      case _: PerplexityScalaUnauthorizedException =>
        new OpenAIScalaUnauthorizedException(e.getMessage, e)
      case _: PerplexityScalaRateLimitException =>
        new OpenAIScalaRateLimitException(e.getMessage, e)
      case _: PerplexityScalaEngineOverloadedException =>
        new OpenAIScalaEngineOverloadedException(e.getMessage, e)
      case _: PerplexityScalaServerErrorException =>
        new OpenAIScalaServerErrorException(e.getMessage, e)
      case _: PerplexityScalaClientTimeoutException =>
        new OpenAIScalaClientTimeoutException(e.getMessage, e)
      case _: PerplexityScalaClientUnknownHostException =>
        new OpenAIScalaClientUnknownHostException(e.getMessage, e)
      case _ => new OpenAIScalaClientException(e.getMessage, e)
    }
}
