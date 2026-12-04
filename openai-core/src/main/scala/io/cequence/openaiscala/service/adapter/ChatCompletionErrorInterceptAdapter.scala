package io.cequence.openaiscala.service.adapter

import io.cequence.wsclient.stream.AsyncCall

import io.cequence.openaiscala.domain.{
  BaseMessage,
  ChatCompletionErrorInterceptData,
  ChatCompletionTool
}
import io.cequence.openaiscala.domain.response.{
  ChatCompletionResponse,
  ChatToolCompletionResponse
}
import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettings
import io.cequence.openaiscala.service.OpenAIChatCompletionService
import io.cequence.wsclient.service.CloseableService
import io.cequence.wsclient.service.adapter.ServiceWrapper

import scala.concurrent.{ExecutionContext, Future}

private class ChatCompletionErrorInterceptAdapter[S <: OpenAIChatCompletionService](
  intercept: ChatCompletionErrorInterceptData => Future[Unit],
  adjustSettingsForCall: CreateChatCompletionSettings => CreateChatCompletionSettings
)(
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

  // but for the chat completions we intercept errors - one implementation, the calls (since
  // 2.1.0): a throwing or failing interceptor never replaces the call's own error
  override def createChatCompletion(
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings
  ): Future[ChatCompletionResponse] =
    createChatCompletionCall(messages, settings).toFuture

  override def createChatCompletionCall(
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatCompletionResponse] =
    AsyncCall.defer {
      {
        val timeRequestSent = new java.util.Date()

        underlying
          .createChatCompletionCall(
            messages,
            adjustSettingsForCall(settings)
          )
          .recoverWith { case e: Throwable =>
            val timeErrorReceived = new java.util.Date()

            interceptCall(
              ChatCompletionErrorInterceptData(
                messages,
                settings,
                e,
                timeRequestSent,
                timeErrorReceived
              )
            ).recover { case _ => () }.flatMap(_ => AsyncCall.failed(e))
          }
      }
    }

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
    AsyncCall.defer {
      {
        val timeRequestSent = new java.util.Date()

        underlying
          .createChatToolCompletionCall(
            messages,
            tools,
            responseToolChoice,
            adjustSettingsForCall(settings)
          )
          .recoverWith { case e: Throwable =>
            val timeErrorReceived = new java.util.Date()

            interceptCall(
              ChatCompletionErrorInterceptData(
                messages,
                settings,
                e,
                timeRequestSent,
                timeErrorReceived
              )
            ).recover { case _ => () }.flatMap(_ => AsyncCall.failed(e))
          }
      }
    }

  // the interceptor, run per run of a call (a Future leaf - it is the caller's code)
  private def interceptCall(data: ChatCompletionErrorInterceptData): AsyncCall[Unit] =
    AsyncCall.future(intercept(data))

  override def close(): Unit =
    underlying.close()
}
