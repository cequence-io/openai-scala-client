package io.cequence.openaiscala.service

import io.cequence.wsclient.stream.AsyncPipe
import io.cequence.openaiscala.domain.response.ChatChunk

import io.cequence.openaiscala.domain.response.ChunkMessageSpec
import io.cequence.openaiscala.domain.{AssistantMessage, BaseMessage, ChatCompletionTool}
import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettings
import io.cequence.openaiscala.service.OpenAIStreamedServiceImplicits.ChatCompletionStreamExt
import io.cequence.openaiscala.service.StreamedServiceTypes.OpenAIChatCompletionStreamedService
import io.cequence.openaiscala.service.adapter.OpenAIServiceAdapters

import scala.concurrent.ExecutionContext

object OpenAIChatCompletionIOConversionAdapter {

  private val chatCompletionAdapters = OpenAIServiceAdapters.forChatCompletionService

  protected type Conversion[T] = Option[T => T]
  protected type FlowConversion[T] = Option[AsyncPipe[T, T]]

  def apply(
    service: OpenAIChatCompletionStreamedService,
    inputMessagesConversion: Conversion[Seq[BaseMessage]] = None,
    inputSettingsConversion: Conversion[CreateChatCompletionSettings] = None,
    outputMessageConversion: Conversion[AssistantMessage] = None,
    outputChunkMessageConversion: FlowConversion[Seq[ChunkMessageSpec]] = None,
    outputChatChunkConversion: FlowConversion[ChatChunk] = None,
    inputToolConversion: Conversion[ChatCompletionTool] = None
  )(
    implicit ec: ExecutionContext
  ): OpenAIChatCompletionStreamedService = {
    val inputMessagesConversionFinal =
      inputMessagesConversion.getOrElse(identity[Seq[BaseMessage]] _)
    val inputSettingsConversionFinal =
      inputSettingsConversion.getOrElse(identity[CreateChatCompletionSettings] _)
    val inputToolConversionFinal =
      inputToolConversion.getOrElse(identity[ChatCompletionTool] _)
    val convertsInput =
      inputMessagesConversion.isDefined || inputSettingsConversion.isDefined ||
        inputToolConversion.isDefined

    // input conversion
    val nonStreamedServiceAux =
      if (convertsInput) {
        chatCompletionAdapters.chatCompletionInput(
          inputMessagesConversionFinal,
          inputSettingsConversionFinal,
          inputToolConversionFinal
        )(service)
      } else
        service

    val streamedServiceAux =
      if (convertsInput) {
        OpenAIChatCompletionStreamedConversionAdapter(
          service,
          inputMessagesConversionFinal,
          inputSettingsConversionFinal,
          inputToolConversionFinal
        )
      } else
        service

    // output conversion
    val nonStreamedService = outputMessageConversion.map {
      chatCompletionAdapters.chatCompletionOutput(_)(nonStreamedServiceAux)
    }.getOrElse(nonStreamedServiceAux)

    val streamedService =
      if (outputChunkMessageConversion.isDefined || outputChatChunkConversion.isDefined)
        OpenAIChatCompletionStreamedOutputConversionAdapter(
          streamedServiceAux,
          outputChunkMessageConversion.getOrElse(AsyncPipe.identity[Seq[ChunkMessageSpec]]),
          outputChatChunkConversion.getOrElse(AsyncPipe.identity[ChatChunk])
        )
      else
        streamedServiceAux

    nonStreamedService.withStreaming(streamedService)
  }
}
