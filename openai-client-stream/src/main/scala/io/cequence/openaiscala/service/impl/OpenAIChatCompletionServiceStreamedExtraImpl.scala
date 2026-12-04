package io.cequence.openaiscala.service.impl

import io.cequence.wsclient.stream.AsyncStream
import io.cequence.openaiscala.domain.ChatCompletionTool
import io.cequence.openaiscala.domain.response.ChatChunk
import io.cequence.openaiscala.service.ChatChunks
import io.cequence.openaiscala.service.adapter.ChatCompletionSettingsConversions

import io.cequence.openaiscala.service.{
  ClassifiedStreamingWSClient,
  HandleOpenAIErrorCodes,
  ProducedReasoning,
  StreamingConsts
}
import io.cequence.openaiscala.JsonFormats._
import io.cequence.openaiscala.OpenAIScalaClientException
import io.cequence.openaiscala.domain.BaseMessage
import io.cequence.openaiscala.domain.response._
import io.cequence.openaiscala.domain.settings._
import io.cequence.openaiscala.domain.settings.ToolApprovalSettingsOps._
import io.cequence.openaiscala.service.OpenAIChatCompletionStreamedServiceExtra
import io.cequence.wsclient.JsonUtil.JsonOps
import play.api.libs.json.JsValue

/**
 * Private impl. class of [[OpenAIChatCompletionStreamedServiceExtra]] which offers chat
 * completion with streaming support.
 *
 * @since March
 *   2024
 */
private[service] trait OpenAIChatCompletionServiceStreamedExtraImpl
    extends OpenAIChatCompletionStreamedServiceExtra
    with ChatCompletionBodyMaker
    with ClassifiedStreamingWSClient
    with HandleOpenAIErrorCodes {

  override protected type PEP = EndPoint
  override protected type PT = Param

  // the reasoning texts this site (provider account) returned - the sync implementation's
  // registry, so a history it answered passes its reasoning back here too
  override protected lazy val producedChatReasoning: Option[ProducedReasoning] =
    Some(ProducedReasoning.forSite(site))

  override protected lazy val optionalToolFields: Boolean =
    ChatCompletionBodyMaker.optionalToolFieldHost(site.coreUrl)

  override def createChatCompletionStreamed(
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings
  ): AsyncStream[ChatCompletionChunkResponse] =
    unsupportedToolApprovalDecisions(settings)
      .orElse(
        ResponsesChatCompletionSettingsOps
          .unsupportedResponsesSettings(
            settings,
            "The OpenAI-shaped createChatCompletionStreamed"
          )
          .map(AsyncStream.failed)
      )
      .getOrElse(
        // the trailing usage chunk, as on the typed stream (since 2.1.0 - without it OpenAI's
        // OpenAI-shaped stream reported no usage at all)
        execChunkStream(
          createBodyParamsForChatCompletion(messages, settings, stream = true) ++
            createStreamOptionsParams(settings)
        )
      )

  // Responses-native tools / a reasoning mode: refused, never dropped (the Ultrafast tier is
  // left to the API - another OpenAI-compatible provider may serve it)
  private def unsupportedResponsesSettings(
    settings: CreateChatCompletionSettings
  ): Option[OpenAIScalaClientException] =
    ResponsesChatCompletionSettingsOps.unsupportedResponsesSettings(
      settings,
      "A chat-only streamed OpenAI service (chat completions API)"
    )

  // a run paused for approval lives on the Responses API - not reachable from here
  private def unsupportedToolApprovalDecisions(
    settings: CreateChatCompletionSettings
  ): Option[AsyncStream[Nothing]] =
    ToolApprovalSettingsOps
      .unsupportedDecisions(
        settings,
        "A chat-only streamed OpenAI service (chat completions API)"
      )
      .map(AsyncStream.failed)

  override def createChatToolCompletionStreamed(
    messages: Seq[BaseMessage],
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String],
    settings: CreateChatCompletionSettings
  ): AsyncStream[ChatChunk] =
    if (settings.toolApprovalDecisions.nonEmpty)
      unsupportedToolApprovalDecisions(settings).getOrElse(AsyncStream.empty)
    else if (unsupportedResponsesSettings(settings).isDefined)
      AsyncStream.failed(unsupportedResponsesSettings(settings).get)
    else if (
      tools.nonEmpty && ChatCompletionSettingsConversions.chatToolsUnsupported(settings.model)
    )
      AsyncStream.failed(
        new OpenAIScalaClientException(
          ChatCompletionBodyMaker.toolsUnsupportedMessage(settings.model)
        )
      )
    else if (tools.nonEmpty && chatToolsRequireResponsesAPI(settings.model, tools))
      AsyncStream.failed(
        new OpenAIScalaClientException(
          ChatCompletionBodyMaker.responsesOnlyToolsMessage(settings.model, tools) +
            " Use the full streamed OpenAIService (OpenAIServiceFactory.withStreaming()), which routes such typed tool streams through the Responses API automatically, " +
            "or wrap a Responses-capable streamed service in OpenAIResponsesChatCompletionService."
        )
      )
    else {
      val settingsFinal =
        if (tools.nonEmpty) settingsForChatToolCompletion(settings) else settings

      val bodyParams =
        createBodyParamsForChatCompletion(messages, settingsFinal, stream = true) ++
          (if (tools.nonEmpty)
             createToolBodyParams(
               tools,
               responseToolChoice,
               ToolChoiceSettingsOps.ToolChoiceSettingsExt(settingsFinal).toolChoiceMode
             )
           else Nil) ++
          createStreamOptionsParams(settingsFinal)

      execChunkStream(bodyParams).via(ChatChunks.fromOpenAIChunks)
    }

  private def execChunkStream(
    bodyParams: Seq[(Param, Option[JsValue])]
  ): AsyncStream[ChatCompletionChunkResponse] =
    execJsonStream(
      EndPoint.chat_completions,
      "POST",
      bodyParams = bodyParams
    ).map { (json: JsValue) =>
      inBandStreamError(json).foreach(throw _)
      json.asSafe[ChatCompletionChunkResponse]
    }
}

object OpenAIChatCompletionServiceStreamedExtraImpl {

  /**
   * The cap on one streamed frame - the shared, configurable
   * [[StreamingConsts.maxFrameLength]] (applied to every stream by
   * `ClassifiedStreamingWSClient`).
   */
  def maxFrameLength: Int = StreamingConsts.maxFrameLength
}
