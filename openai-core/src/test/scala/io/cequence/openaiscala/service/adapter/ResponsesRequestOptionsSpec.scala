package io.cequence.openaiscala.service.adapter

import io.cequence.openaiscala.domain.Models

import io.cequence.openaiscala.domain.AssistantTool.FunctionTool
import io.cequence.openaiscala.domain.responsesapi.tools.ToolChoice
import io.cequence.openaiscala.domain.responsesapi.{
  CreateModelResponseSettings,
  InputMessageContent,
  Inputs,
  Message
}
import io.cequence.openaiscala.domain.settings.ToolChoiceSettingsOps._
import io.cequence.openaiscala.domain.settings.{CreateChatCompletionSettings, ToolChoiceMode}
import io.cequence.openaiscala.domain.{
  ImageDetail,
  ImageURLContent,
  JsonSchema,
  TextContent,
  UserMessage,
  UserSeqMessage
}
import io.cequence.openaiscala.service.OpenAIResponsesService
import io.cequence.openaiscala.testkit.CallTwinMocks
import io.cequence.wsclient.service.CloseableService
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.when
import org.mockito.invocation.InvocationOnMock
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

import java.util.concurrent.atomic.AtomicReference
import scala.concurrent.duration.DurationInt
import scala.concurrent.{Await, ExecutionContext, Future}
import scala.util.Try

/**
 * The Responses adapter's request (since 2.1.0): the tool choice mode and an image's detail.
 */
class ResponsesRequestOptionsSpec extends AnyWordSpec with Matchers {

  private implicit val ec: ExecutionContext = ExecutionContext.global

  // the request the adapter builds - the call itself fails, unanswered
  private def request(
    messages: Seq[io.cequence.openaiscala.domain.BaseMessage],
    settings: CreateChatCompletionSettings,
    tools: Boolean
  ): (Inputs, CreateModelResponseSettings) = {
    val underlying = CallTwinMocks.mockService(classOf[OpenAIResponsesService])
    val captured = new AtomicReference[(Inputs, CreateModelResponseSettings)]()
    when(underlying.createModelResponse(any(), any())).thenAnswer {
      (invocation: InvocationOnMock) =>
        captured.set((invocation.getArgument[Inputs](0), invocation.getArgument(1)))
        Future.failed(new RuntimeException("unanswered"))
    }
    val adapter = OpenAIResponsesChatCompletionService(
      underlying.asInstanceOf[OpenAIResponsesService with CloseableService]
    )
    val weather = FunctionTool("get_weather", parameters = JsonSchema.Object(properties = Nil))

    Try(
      Await.result(
        if (tools)
          adapter.createChatToolCompletion(messages, Seq(weather), None, settings)
        else
          adapter.createChatCompletion(messages, settings),
        10.seconds
      )
    )
    captured.get
  }

  private val settings = CreateChatCompletionSettings(Models.openai.gpt_6_1_sol)

  "the Responses adapter" should {

    "send the tool choice mode as the Responses API's mode" in {
      request(
        Seq(UserMessage("hi")),
        settings.setToolChoice(ToolChoiceMode.Required),
        tools = true
      )._2.toolChoice shouldBe Some(ToolChoice.Mode.Required)
      request(
        Seq(UserMessage("hi")),
        settings.setToolChoice(ToolChoiceMode.Disabled),
        tools = true
      )._2.toolChoice shouldBe Some(ToolChoice.Mode.None)
      request(Seq(UserMessage("hi")), settings, tools = true)._2.toolChoice shouldBe Some(
        ToolChoice.Mode.Auto
      )
    }

    "send an image's detail level" in {
      val (inputs, _) = request(
        Seq(
          UserSeqMessage(
            Seq(TextContent("Look"), ImageURLContent("https://x/i.png", Some(ImageDetail.low)))
          )
        ),
        settings,
        tools = false
      )

      val images = inputs match {
        case Inputs.Items(items @ _*) =>
          items.collect { case m: Message.InputContent => m.content }.flatten.collect {
            case i: InputMessageContent.Image => i
          }
        case _ => Nil
      }
      images.map(_.detail) shouldBe Seq(Some("low"))
    }
  }
}
