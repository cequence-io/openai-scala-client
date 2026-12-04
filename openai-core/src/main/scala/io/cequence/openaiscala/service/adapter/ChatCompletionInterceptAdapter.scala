package io.cequence.openaiscala.service.adapter

import io.cequence.wsclient.stream.AsyncCall

import io.cequence.openaiscala.domain.{
  BaseMessage,
  ChatCompletionInterceptData,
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

import org.slf4j.LoggerFactory

import scala.concurrent.{ExecutionContext, Future}
import scala.util.Try
import scala.util.control.NonFatal

private class ChatCompletionInterceptAdapter[S <: OpenAIChatCompletionService](
  intercept: ChatCompletionInterceptData => Future[Unit],
  adjustSettingsForCall: CreateChatCompletionSettings => CreateChatCompletionSettings
)(
  underlying: S
)(
  implicit ec: ExecutionContext
) extends ServiceWrapper[S]
    with CloseableService
    with OpenAIChatCompletionService {

  private val logger = LoggerFactory.getLogger(getClass)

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
  ): Future[ChatCompletionResponse] = {
    val timeRequestReceived = new java.util.Date()

    for {
      response <- underlying.createChatCompletion(
        messages,
        adjustSettingsForCall(settings)
      )

      _ <- {
        val timeResponseReceived = new java.util.Date()

        guardedIntercept(
          ChatCompletionInterceptData(
            messages,
            settings,
            response,
            timeRequestReceived,
            timeResponseReceived
          )
        )
      }
    } yield response
  }

  override def createChatCompletionCall(
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatCompletionResponse] =
    AsyncCall.defer {
      {
        val timeRequestReceived = new java.util.Date()

        for {
          response <- underlying.createChatCompletionCall(
            messages,
            adjustSettingsForCall(settings)
          )

          _ <- {
            val timeResponseReceived = new java.util.Date()

            interceptCall(
              ChatCompletionInterceptData(
                messages,
                settings,
                response,
                timeRequestReceived,
                timeResponseReceived
              )
            )
          }
        } yield response
      }
    }

  override def createChatToolCompletion(
    messages: Seq[BaseMessage],
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String],
    settings: CreateChatCompletionSettings
  ): Future[ChatToolCompletionResponse] = {
    val timeRequestReceived = new java.util.Date()

    for {
      response <- underlying.createChatToolCompletion(
        messages,
        tools,
        responseToolChoice,
        adjustSettingsForCall(settings)
      )

      _ <- {
        val timeResponseReceived = new java.util.Date()

        // TODO: toChatCompletionResponse strips tool_calls from the intercept payload.
        guardedIntercept(
          ChatCompletionInterceptData(
            messages,
            settings,
            response.toChatCompletionResponse,
            timeRequestReceived,
            timeResponseReceived
          )
        )
      }
    } yield response
  }

  override def createChatToolCompletionCall(
    messages: Seq[BaseMessage],
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String],
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatToolCompletionResponse] =
    AsyncCall.defer {
      {
        val timeRequestReceived = new java.util.Date()

        for {
          response <- underlying.createChatToolCompletionCall(
            messages,
            tools,
            responseToolChoice,
            adjustSettingsForCall(settings)
          )

          _ <- {
            val timeResponseReceived = new java.util.Date()

            // TODO: toChatCompletionResponse strips tool_calls from the intercept payload.
            interceptCall(
              ChatCompletionInterceptData(
                messages,
                settings,
                response.toChatCompletionResponse,
                timeRequestReceived,
                timeResponseReceived
              )
            )
          }
        } yield response
      }
    }

  // the interceptor, run per run of a call (a Future leaf - it is the caller's code)
  private def interceptCall(data: ChatCompletionInterceptData): AsyncCall[Unit] =
    AsyncCall.future(guardedIntercept(data))

  // a failing interceptor (a failed Future or a throw) never fails the completion it observes
  private def guardedIntercept(data: ChatCompletionInterceptData): Future[Unit] =
    Future.fromTry(Try(intercept(data))).flatten.recover { case NonFatal(e) =>
      logger.warn("The chat completion interceptor failed - the completion goes on.", e)
    }

  override def close(): Unit =
    underlying.close()
}
