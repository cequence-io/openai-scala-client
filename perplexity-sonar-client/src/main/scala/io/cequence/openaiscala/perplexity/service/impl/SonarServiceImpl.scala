package io.cequence.openaiscala.perplexity.service.impl

import io.cequence.wsclient.stream.AsyncCall

import io.cequence.wsclient.stream.{AsyncStream, Bytes}

import io.cequence.openaiscala.ResponseHeaders
import io.cequence.openaiscala.perplexity.AgentJsonFormats
import io.cequence.openaiscala.perplexity.AgentJsonFormats._
import io.cequence.openaiscala.perplexity.domain.agent._
import io.cequence.openaiscala.perplexity.domain.Message
import io.cequence.openaiscala.perplexity.domain.settings.SonarCreateChatCompletionSettings
import io.cequence.openaiscala.perplexity.JsonFormats._
import io.cequence.openaiscala.perplexity.domain.response.{
  SonarChatCompletionChunkResponse,
  SonarChatCompletionResponse
}
import io.cequence.openaiscala.perplexity.service.{
  HandlePerplexityErrorCodes,
  PerplexityScalaClientException,
  PerplexityScalaClientTimeoutException,
  PerplexityScalaClientUnknownHostException,
  SonarService
}
import io.cequence.openaiscala.service.{
  ClassifiedStreamingWSClient,
  DownloadCalls,
  PathSegment
}
import io.cequence.wsclient.JsonUtil.JsonOps
import io.cequence.wsclient.ResponseImplicits.JsonSafeOps
import io.cequence.wsclient.domain.{
  CequenceWSTimeoutException,
  CequenceWSUnknownHostException,
  Response,
  RichResponse,
  SiteBinding,
  WsRequestContext
}
import io.cequence.wsclient.service.{WSClientEngine, WSClientOutputStreamCore}
import io.cequence.wsclient.service.spi.{WSClientEngineRegistry, TransportSettings}
import play.api.libs.json._

import java.net.UnknownHostException
import java.util.concurrent.TimeoutException
import scala.concurrent.{ExecutionContext, Future}

private[service] class SonarServiceImpl(
  apiKey: String,
  externalEngine: Option[WSClientEngine with WSClientOutputStreamCore] = None,
  baseUrl: Option[String] = None
)(
  override implicit val ec: ExecutionContext
) extends SonarService
    with ClassifiedStreamingWSClient
    with DownloadCalls[WSClientEngine with WSClientOutputStreamCore] {

  // the calls go to the engine's own calls - native on zio-http (since 2.1.0). Safe: this
  // service overrides no `execXRich` the calls would bypass
  override protected def nativeCalls: Boolean = true

  override protected type PEP = EndPoint
  override protected type PT = Param

  // a caller-supplied, site-stateless engine (e.g. one shared with other providers), or a
  // privately-owned classpath-discovered engine with output streaming (SSE) support
  override protected val engine: WSClientEngine with WSClientOutputStreamCore =
    externalEngine.getOrElse(
      WSClientEngineRegistry.outputStreamed(TransportSettings())
    )

  // the engine is only closed by this service when it was privately created here - a
  // caller-supplied engine is closed by its creator
  override protected def ownsEngine: Boolean = externalEngine.isEmpty

  override protected val site: SiteBinding =
    SiteBinding(
      baseUrl.getOrElse(coreUrl),
      WsRequestContext(authHeaders = Seq(("Authorization", s"Bearer ${apiKey}"))),
      label = Some("sonar")
    )

  @deprecated(
    "Perplexity ends support for the Sonar chat completions API on 2026-09-27 - use the Agent API: createAgentResponse / createAgentResponseStreamed",
    "1.4.0"
  )
  override def createChatCompletion(
    messages: Seq[Message],
    settings: SonarCreateChatCompletionSettings
  ): Future[SonarChatCompletionResponse] =
    execPOST(
      EndPoint.chatCompletion,
      bodyParams = createBodyParamsForChatCompletion(messages, settings, stream = false)
    ).map(
      _.asSafeJson[SonarChatCompletionResponse]
    )

  @deprecated(
    "Perplexity ends support for the Sonar chat completions API on 2026-09-27 - use the Agent API: createAgentResponse / createAgentResponseStreamed",
    "1.4.0"
  )
  override def createChatCompletionStreamed(
    messages: Seq[Message],
    settings: SonarCreateChatCompletionSettings
  ): AsyncStream[SonarChatCompletionChunkResponse] = {
    execJsonStream(
      EndPoint.chatCompletion,
      "POST",
      bodyParams = createBodyParamsForChatCompletion(messages, settings, stream = true),
      framingDelimiter = "\r\n\r\n"
    ).map { json =>
      inBandStreamError(json).foreach(throw _)
      json.asSafe[SonarChatCompletionChunkResponse]
    }
  }

  // every other call (the Sonar chat completions) goes through ws-client's error hook
  override protected def handleErrorCodes(
    httpCode: Int,
    message: String
  ): Nothing =
    throw HandlePerplexityErrorCodes.toException(httpCode, message)

  // ---- Agent API ----

  override def createAgentResponse(
    input: AgentInput,
    settings: CreateAgentResponseSettings
  ): Future[AgentResponse] =
    createAgentResponseCall(input, settings).toFuture

  override def createAgentResponseCall(
    input: AgentInput,
    settings: CreateAgentResponseSettings
  ): AsyncCall[AgentResponse] =
    AsyncCall.defer {
      execPOSTRichCall(
        EndPoint.agent,
        bodyParams = agentBodyParams(input, settings, stream = false)
      ).map(responseOrError(_).asSafeJson[AgentResponse]).mapError(transportError)
    }

  override def createAgentResponseStreamed(
    input: AgentInput,
    settings: CreateAgentResponseSettings
  ): AsyncStream[AgentStreamEvent] =
    agentEvents(
      execRawStream(
        EndPoint.agent,
        "POST",
        bodyParams = agentBodyParams(input, settings, stream = true),
        extraHeaders = Seq("Accept" -> "text/event-stream")
      )
    )

  override def retrieveAgentResponse(responseId: String): Future[Option[AgentResponse]] =
    retrieveAgentResponseCall(responseId).toFuture

  override def retrieveAgentResponseCall(
    responseId: String
  ): AsyncCall[Option[AgentResponse]] =
    AsyncCall.defer {
      execGETRichCall(
        EndPoint.agent,
        endPointParam = Some(PathSegment(responseId))
      ).map(responseOrNone(_).map(_.asSafeJson[AgentResponse])).mapError(transportError)
    }

  override def resumeAgentResponseStream(
    responseId: String,
    startingAfter: Option[Int]
  ): AsyncStream[AgentStreamEvent] =
    PathSegment.inSource {
      agentEvents(
        execRawStream(
          EndPoint.agent,
          "GET",
          endPointParam = Some(PathSegment(responseId)),
          params = Seq(
            Param.stream -> Some("true"),
            Param.starting_after -> startingAfter.map(_.toString)
          ),
          extraHeaders = Seq("Accept" -> "text/event-stream")
        )
      )
    }

  override def cancelAgentResponse(responseId: String): Future[AgentCancelResponse] =
    cancelAgentResponseCall(responseId).toFuture

  override def cancelAgentResponseCall(
    responseId: String
  ): AsyncCall[AgentCancelResponse] =
    AsyncCall.defer {
      execPOSTRichCall(
        EndPoint.agent,
        endPointParam = Some(s"${PathSegment(responseId)}/cancel")
      ).map(responseOrError(_).asSafeJson[AgentCancelResponse]).mapError(transportError)
    }

  override def listAgentResponseFiles(responseId: String): Future[Seq[AgentResponseFile]] =
    listAgentResponseFilesCall(responseId).toFuture

  override def listAgentResponseFilesCall(
    responseId: String
  ): AsyncCall[Seq[AgentResponseFile]] =
    AsyncCall.defer {
      execGETRichCall(
        EndPoint.agent,
        endPointParam = Some(s"${PathSegment(responseId)}/files")
      ).map(rich =>
        dataOf[AgentResponseFile](responseOrError(rich), s"v1/agent/$responseId/files")
      ).mapError(transportError)
    }

  override def downloadAgentResponseFile(
    responseId: String,
    fileId: String
  ): Future[Option[AsyncStream[Bytes]]] =
    downloadAgentResponseFileCall(responseId, fileId).toFuture

  override def downloadAgentResponseFileCall(
    responseId: String,
    fileId: String
  ): AsyncCall[Option[AsyncStream[Bytes]]] =
    AsyncCall.defer {
      streamDownloadCall(
        EndPoint.agent,
        "GET",
        endPointParam =
          Some(s"${PathSegment(responseId)}/files/${PathSegment(fileId)}/content")
      ).mapError(transportError)
    }

  override def listAgentModels: Future[Seq[AgentModel]] =
    listAgentModelsCall.toFuture

  override def listAgentModelsCall: AsyncCall[Seq[AgentModel]] =
    AsyncCall.defer {
      execGETRichCall(EndPoint.models)
        .map(rich => dataOf[AgentModel](responseOrError(rich), "v1/models"))
        .mapError(transportError)
    }

  private def dataOf[T: Reads](
    response: Response,
    path: String
  ): Seq[T] =
    (response.asSafeJson[JsObject] \ "data").validate[Seq[T]] match {
      case JsSuccess(items, _) => items
      case JsError(errors) =>
        throw new PerplexityScalaClientException(s"Unexpected response of GET $path: $errors")
    }

  // like ws-client's getResponseOrError, but the exception also carries the request id
  private def responseOrError(rich: RichResponse): Response =
    rich.response.getOrElse(
      throw HandlePerplexityErrorCodes.toException(
        rich.status.code,
        rich.status.message,
        SonarServiceImpl.requestId(rich)
      )
    )

  private def responseOrNone(rich: RichResponse): Option[Response] =
    if (rich.status.code == 404)
      None
    else
      Some(responseOrError(rich))

  private def transportError: PartialFunction[Throwable, Throwable] = {
    case e @ (_: CequenceWSTimeoutException | _: TimeoutException) =>
      new PerplexityScalaClientTimeoutException(e.getMessage, e)
    case e @ (_: CequenceWSUnknownHostException | _: UnknownHostException) =>
      new PerplexityScalaClientUnknownHostException(e.getMessage, e)
  }

  private def agentBodyParams(
    input: AgentInput,
    settings: CreateAgentResponseSettings,
    stream: Boolean
  ): Seq[(Param, Option[JsValue])] =
    AgentJsonFormats.createAgentRequestBody(input, settings, stream).fields.toList.map {
      case (name, value) => Param.Raw(name) -> Some(value)
    }

  // SSE bytes -> typed events; an `{"error": ...}` payload - the error body answering the
  // request (its `code` is the HTTP status, which itself does not reach a raw stream) - fails
  // the stream with the classified exception
  private def agentEvents(bytes: AsyncStream[Bytes]): AsyncStream[AgentStreamEvent] =
    bytes.via(ServerSentEvents.jsonPayloads()).map { json =>
      if ((json \ "type").isEmpty && (json \ "error").isDefined)
        throw HandlePerplexityErrorCodes
          .fromErrorBody(json)
          .getOrElse(new PerplexityScalaClientException(json.toString()))
      else
        json.asSafe[AgentStreamEvent]
    }

  private def createBodyParamsForChatCompletion(
    messages: Seq[Message],
    settings: SonarCreateChatCompletionSettings,
    stream: Boolean
  ): Seq[(Param, Option[JsValue])] = {
    assert(messages.nonEmpty, "At least one message expected.")

    jsonBodyParams(
      Param.messages -> Some(Json.toJson(messages)),
      Param.model -> Some(settings.model),
      Param.frequency_penalty -> settings.frequency_penalty,
      Param.max_tokens -> settings.max_tokens,
      Param.presence_penalty -> settings.presence_penalty,
      Param.response_format -> settings.response_format.map(Json.toJson(_)),
      Param.return_images -> settings.return_images,
      Param.return_related_questions -> settings.return_related_questions,
      Param.search_domain_filter -> (if (settings.search_domain_filter.nonEmpty)
                                       Some(settings.search_domain_filter)
                                     else None),
      Param.search_recency_filter -> settings.search_recency_filter.map(_.toString()),
      Param.stream -> Some(stream),
      Param.temperature -> settings.temperature,
      Param.top_k -> settings.top_k,
      Param.top_p -> settings.top_p
    )
  }
}

private[service] object SonarServiceImpl {

  val requestIdHeader = "x-request-id"

  def requestId(rich: RichResponse): Option[String] =
    ResponseHeaders.first(rich.headers, Seq(requestIdHeader))
}
