package io.cequence.openaiscala.service.adapter

import io.cequence.wsclient.stream.AsyncCall

import io.cequence.openaiscala.domain.settings.ToolApprovalSettingsOps
import io.cequence.openaiscala.OpenAIScalaClientException
import io.cequence.openaiscala.domain.{
  AssistantMessage,
  BaseMessage,
  ChatCompletionTool,
  ReasoningMessage,
  SystemMessage,
  UserMessage
}
import io.cequence.openaiscala.domain.response.{
  ChatCompletionChoiceInfo,
  ChatCompletionResponse,
  ChatToolCompletionResponse,
  TextCompletionResponse
}
import io.cequence.openaiscala.domain.settings.{
  CreateChatCompletionSettings,
  CreateCompletionSettings
}
import io.cequence.openaiscala.service.{OpenAIChatCompletionService, OpenAICompletionService}
import io.cequence.wsclient.service.CloseableService
import io.cequence.wsclient.service.adapter.ServiceWrapper

import scala.concurrent.{ExecutionContext, Future}

private class ChatToCompletionAdapter[
  S <: OpenAICompletionService with OpenAIChatCompletionService
](
  underlying: S
)(
  implicit ec: ExecutionContext
) extends ServiceWrapper[S]
    with CloseableService
    with OpenAIChatCompletionService {

  // we just delegate all the calls to the underlying service
  override def wrap[T](
    fun: S => Future[T]
  ): Future[T] = fun(underlying)

  override def wrapCall[T](
    fun: S => AsyncCall[T]
  ): AsyncCall[T] = AsyncCall.defer(fun(underlying))

  // but for the chat completion we adapt the messages and settings
  override def createChatCompletion(
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings
  ): Future[ChatCompletionResponse] =
    ToolApprovalSettingsOps.refusingDecisions(
      settings,
      "The chat-to-completion adapter (legacy completions API)"
    ) {
      // a ReasoningMessage (carried reasoning) is no part of the prompt
      val conversation = messages.filterNot(_.isInstanceOf[ReasoningMessage])

      underlying
        .createCompletion(
          prompt = conversation.map {
            case m: SystemMessage    => m.content
            case m: UserMessage      => s"Q: ${m.content}"
            case m: AssistantMessage => s"A: ${m.content}"
            case m => throw new OpenAIScalaClientException("Unsupported message type: " + m)
          }.mkString("\n"),
          settings = toCompletionSettings(settings)
        )
        .map(toChatCompletionResponse)
    }

  override def createChatCompletionCall(
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatCompletionResponse] =
    AsyncCall.defer {
      ToolApprovalSettingsOps.refusingDecisionsCall(
        settings,
        "The chat-to-completion adapter (legacy completions API)"
      ) {
        // a ReasoningMessage (carried reasoning) is no part of the prompt
        val conversation = messages.filterNot(_.isInstanceOf[ReasoningMessage])

        underlying
          .createCompletionCall(
            prompt = conversation.map {
              case m: SystemMessage    => m.content
              case m: UserMessage      => s"Q: ${m.content}"
              case m: AssistantMessage => s"A: ${m.content}"
              case m => throw new OpenAIScalaClientException("Unsupported message type: " + m)
            }.mkString("\n"),
            settings = toCompletionSettings(settings)
          )
          .map(toChatCompletionResponse)
      }
    }

  override def createChatToolCompletion(
    messages: Seq[BaseMessage],
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String],
    settings: CreateChatCompletionSettings
  ): Future[ChatToolCompletionResponse] =
    Future.failed(
      new OpenAIScalaClientException(
        "createChatToolCompletion is not supported by the legacy completion API"
      )
    )

  override def createChatToolCompletionCall(
    messages: Seq[BaseMessage],
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String],
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatToolCompletionResponse] =
    AsyncCall.defer {
      AsyncCall.failed(
        new OpenAIScalaClientException(
          "createChatToolCompletion is not supported by the legacy completion API"
        )
      )
    }

  private def toCompletionSettings(
    settings: CreateChatCompletionSettings
  ) = CreateCompletionSettings(
    model = settings.model,
    suffix = None,
    max_tokens = settings.max_tokens,
    temperature = settings.temperature,
    top_p = settings.top_p,
    n = settings.n,
    logprobs = settings.top_logprobs,
    echo = None,
    stop = settings.stop,
    presence_penalty = settings.presence_penalty,
    frequency_penalty = settings.frequency_penalty,
    best_of = None,
    logit_bias = settings.logit_bias,
    user = settings.user,
    seed = settings.seed
  )

  private def toChatCompletionResponse(
    response: TextCompletionResponse
  ) = ChatCompletionResponse(
    id = response.id,
    created = response.created,
    model = response.model,
    system_fingerprint = response.system_fingerprint,
    choices = response.choices.map { choice =>
      ChatCompletionChoiceInfo(
        message = AssistantMessage(choice.text),
        index = choice.index,
        finish_reason = choice.finish_reason,
        logprobs = None // TODO: convert log probs
      )
    },
    usage = response.usage,
    originalResponse = Some(response)
  )

  override def close(): Unit =
    underlying.close()

}
