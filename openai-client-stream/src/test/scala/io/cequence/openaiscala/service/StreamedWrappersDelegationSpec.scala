package io.cequence.openaiscala.service

import io.cequence.wsclient.stream.{AsyncPipe, AsyncStream}
import io.cequence.openaiscala.domain.response.ChatChunk._
import io.cequence.openaiscala.domain.response.{ChatChunk, ChatCompletionChunkResponse}
import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettings
import io.cequence.openaiscala.domain.{BaseMessage, ChatCompletionTool, UserMessage}
import io.cequence.openaiscala.domain.responsesapi.Inputs
import io.cequence.wsclient.domain.WsRequestContext
import io.cequence.openaiscala.service.OpenAIStreamedServiceImplicits._
import io.cequence.openaiscala.service.adapter.MappedModel
import io.cequence.openaiscala.testkit.StreamSpecSupport
import org.scalatest.BeforeAndAfterAll
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

import scala.concurrent.ExecutionContext
import scala.concurrent.duration.DurationInt

/**
 * The streamed wrappers must delegate `createChatToolCompletionStreamed` to the wrapped
 * service (and not fall back to the trait default, which would lose provider-native thinking /
 * tool support).
 */
class StreamedWrappersDelegationSpec
    extends AnyWordSpec
    with Matchers
    with BeforeAndAfterAll
    with StreamSpecSupport {

  private implicit val ec: ExecutionContext = ExecutionContext.global

  override def afterAll(): Unit = {
    ()
  }

  /** A stub whose typed stream reports its name plus the model / tools / messages it saw. */
  private class Stub(name: String) extends OpenAIChatCompletionStreamedServiceExtra {
    override def createChatCompletionStreamed(
      messages: Seq[BaseMessage],
      settings: CreateChatCompletionSettings
    ): AsyncStream[ChatCompletionChunkResponse] =
      AsyncStream.failed(new IllegalStateException("legacy path must not be used"))

    override def createChatToolCompletionStreamed(
      messages: Seq[BaseMessage],
      tools: Seq[ChatCompletionTool],
      responseToolChoice: Option[String],
      settings: CreateChatCompletionSettings
    ): AsyncStream[ChatChunk] =
      AsyncStream.fromIterable(
        List[ChatChunk](
          Start(name, settings.model),
          Text(
            s"tools=${tools.size} messages=${messages.size} choice=${responseToolChoice.getOrElse("-")}"
          )
        )
      )

    override def close(): Unit = ()
  }

  private val messages = Seq(UserMessage("hi"))

  private def collect(source: AsyncStream[ChatChunk]): Seq[ChatChunk] =
    runStream(source, 10.seconds)

  "the streamed router" should {
    "dispatch by model and apply the mapped model name" in {
      val a = new Stub("a")
      val default = new Stub("default")

      val router = OpenAIChatCompletionStreamedServiceRouter.applyMapped(
        Map(a -> Seq(MappedModel("alias-a", "real-a"))),
        default
      )

      collect(
        router.createChatToolCompletionStreamed(
          messages,
          Nil,
          Some("f"),
          CreateChatCompletionSettings("alias-a")
        )
      ) shouldBe Seq(Start("a", "real-a"), Text("tools=0 messages=1 choice=f"))

      collect(
        router.createChatToolCompletionStreamed(
          messages,
          Nil,
          None,
          CreateChatCompletionSettings("other")
        )
      ).head shouldBe Start("default", "other")
    }
  }

  "the round-robin service" should {
    "alternate between the underlying services" in {
      val rr = OpenAIChatCompletionStreamedRoundRobinService(Seq(new Stub("a"), new Stub("b")))
      val names = (1 to 4).map { _ =>
        collect(
          rr.createChatToolCompletionStreamed(
            messages,
            Nil,
            None,
            CreateChatCompletionSettings("m")
          )
        ).head
      }
      names shouldBe Seq(Start("a", "m"), Start("b", "m"), Start("a", "m"), Start("b", "m"))
    }
  }

  "the chat-shaped Responses API view" should {
    "resolve on a streamed OpenAI service and carry Responses-native tools in the settings" in {
      import io.cequence.openaiscala.domain.settings.ResponsesChatCompletionSettingsOps._
      import io.cequence.openaiscala.domain.responsesapi.tools.WebSearchTool
      import io.cequence.openaiscala.service.OpenAIStreamedServiceImplicits._

      val service = OpenAIServiceFactory.withStreaming(apiKey = "dummy")
      try {
        val view = service.responsesAsChatCompletion
        view should not be null

        // never run - only the wiring / implicit resolution is exercised here
        val source = service.createChatToolCompletionStreamedViaResponses(
          messages,
          Nil,
          None,
          CreateChatCompletionSettings("gpt-5.4").setResponsesTools(Seq(WebSearchTool()))
        )
        source should not be null

        CreateChatCompletionSettings("m")
          .setResponsesTools(Seq(WebSearchTool()))
          .responsesTools shouldBe
          Seq(WebSearchTool())
        CreateChatCompletionSettings("m").responsesTools shouldBe Nil
        CreateChatCompletionSettings("m")
          .setResponsesReasoningSummary(false)
          .responsesReasoningSummary shouldBe
          Some(false)
      } finally service.close()
    }
  }

  "the conversion adapters" should {
    "convert inputs and transform the typed output" in {
      val converted = OpenAIChatCompletionStreamedConversionAdapter(
        new Stub("conv"),
        messagesConversion = ms => ms ++ ms,
        settingsConversion = s => s.copy(model = s.model + "-converted")
      )

      val transformed = OpenAIChatCompletionStreamedOutputConversionAdapter(
        converted,
        AsyncPipe.identity[Seq[io.cequence.openaiscala.domain.response.ChunkMessageSpec]],
        AsyncPipe.of[ChatChunk].map {
          case Text(t) => Text(t.toUpperCase)
          case other   => other
        }
      )

      collect(
        transformed.createChatToolCompletionStreamed(
          messages,
          Nil,
          None,
          CreateChatCompletionSettings("m")
        )
      ) shouldBe Seq(Start("conv", "m-converted"), Text("TOOLS=0 MESSAGES=2 CHOICE=-"))
    }
  }

  "the streamed guardrails adapter" should {
    "pass the typed stream through, with its tools and tool choice" in {
      val stub = new Stub("guarded") with OpenAIChatCompletionService {
        override def createChatCompletion(
          messages: Seq[BaseMessage],
          settings: CreateChatCompletionSettings
        ): scala.concurrent.Future[
          io.cequence.openaiscala.domain.response.ChatCompletionResponse
        ] =
          scala.concurrent.Future.failed(new IllegalStateException("not streamed"))
      }

      val guarded = adapter.OpenAIServiceAdapters.guardrailsWithStreaming(
        input = Seq(new guardrails.InputGuardrail {
          override val name = "pass"
          private val verdict = io.cequence.openaiscala.domain.guardrails.GuardrailVerdict(
            name,
            io.cequence.openaiscala.domain.guardrails.GuardrailStage.Input
          )
          override def checkInput(messages: Seq[BaseMessage]) =
            scala.concurrent.Future.successful(verdict)
          // the check the streamed adapter runs - a call (native on every consumer)
          override def checkInputCall(messages: Seq[BaseMessage]) =
            io.cequence.wsclient.stream.AsyncCall.successful(verdict)
        })
      )(stub)

      collect(
        guarded.createChatToolCompletionStreamed(
          messages,
          Seq(io.cequence.openaiscala.domain.AssistantTool.FunctionTool("fn")),
          Some("fn"),
          CreateChatCompletionSettings("m")
        )
      ) shouldBe Seq(Start("guarded", "m"), Text("tools=1 messages=1 choice=fn"))
    }
  }

  "the merged (withStreaming) services" should {
    // the call twin of the wrapped service (built per run: `defer`), not the trait default (a
    // Future leaf over the wrapper's Future method: `future`) - so a call stays native
    "hand their sync calls on to the wrapped service" in {
      val settings = CreateChatCompletionSettings("gpt-5.4")
      val full = OpenAIServiceFactory.withStreaming(apiKey = "dummy")
      val chatOnly = OpenAIChatCompletionServiceFactory.withStreaming(
        "http://localhost:1/",
        WsRequestContext(),
        None
      )
      val core = OpenAICoreServiceFactory.withStreaming(coreUrl = "http://localhost:1/")

      try {
        Seq(full, chatOnly, core).foreach { service =>
          service.createChatCompletionCall(messages, settings).describe should startWith(
            "defer"
          )
          service
            .createChatToolCompletionCall(messages, Nil, None, settings)
            .describe should startWith("defer")
        }
        full.createModelResponseCall(Inputs.Text("hi")).describe should startWith("defer")
        full.getModelResponseCall("resp_1").describe should startWith("defer")
        // every other call too (the wrappers forward the twins through wrapCall)
        full.retrieveModelCall("gpt-5.4").describe should startWith("defer")
        core.listModelsCall.describe should startWith("defer")
      } finally {
        full.close()
        chatOnly.close()
        core.close()
      }
    }
  }
}
