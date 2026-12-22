package io.cequence.openaiscala.anthropic.service.impl

import io.cequence.wsclient.stream.AsyncStream
import io.cequence.openaiscala.anthropic.domain.Content.ContentBlock.{
  RedactedThinkingBlock,
  ThinkingBlock,
  ToolUseBlock
}
import io.cequence.openaiscala.anthropic.domain.Content.{ContentBlockBase, ContentBlocks}
import io.cequence.openaiscala.anthropic.domain.Message.AssistantMessageContent
import io.cequence.openaiscala.anthropic.domain.response.CreateMessageResponse.UsageInfo
import io.cequence.openaiscala.anthropic.domain.response.DeltaBlock._
import io.cequence.openaiscala.anthropic.domain.response.MessageStreamEvent._
import io.cequence.openaiscala.anthropic.domain.response.{
  ContentBlockDelta,
  CreateMessageResponse,
  MessageDeltaUsage,
  MessageStreamEvent
}
import io.cequence.openaiscala.anthropic.domain.{ChatRole, Message}
import io.cequence.openaiscala.anthropic.service.AnthropicService
import io.cequence.openaiscala.domain.response.ChatChunk
import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettings
import io.cequence.openaiscala.domain.{
  AssistantToolMessage,
  FunctionCallSpec,
  Models,
  ReasoningBlock,
  ReasoningMessage,
  SystemMessage,
  ToolMessage,
  UserMessage
}
import io.cequence.openaiscala.testkit.{CallTwinMocks, StreamSpecSupport}
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.when
import org.mockito.invocation.InvocationOnMock
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.libs.json.Json

import scala.collection.mutable.ListBuffer
import scala.concurrent.ExecutionContext
import scala.concurrent.duration.DurationInt

/**
 * The thinking a typed stream returns goes back next round: the stream remembers each signed
 * and redacted block as it closes, and a [[ReasoningMessage]] built from the chunks
 * ([[ReasoningMessage.fromChunks]]) opens the next assistant turn - on the service that
 * streamed it only.
 */
class AnthropicStreamedReasoningCarrySpec
    extends AnyWordSpec
    with Matchers
    with StreamSpecSupport {

  private implicit val ec: ExecutionContext = ExecutionContext.global

  private val settings = CreateChatCompletionSettings(Models.anthropic.claude_haiku_5_5)
  private val question = UserMessage("Weather in Oslo?")

  private def start(id: String): MessageStart =
    MessageStart(
      CreateMessageResponse(
        id = id,
        role = ChatRole.Assistant,
        content = ContentBlocks(Nil),
        model = "claude-x",
        stop_reason = None,
        stop_sequence = None,
        usage = UsageInfo(10, 1, None, None)
      )
    )

  private def delta(
    index: Int,
    block: io.cequence.openaiscala.anthropic.domain.response.DeltaBlock
  ) = ContentBlockDeltaEvent(ContentBlockDelta("content_block_delta", index, block))

  private def end(stop: String) =
    MessageDelta(Some(stop), None, Some(MessageDeltaUsage(5, None, None, None)))

  private val toolUse = ToolUseBlock("toolu_1", "get_weather", Json.obj())

  /**
   * Thinking in two deltas with its signature, thinking that was not displayed (a signature
   * only), redacted thinking, then a tool call.
   */
  private val thinkingRound: List[MessageStreamEvent] = List(
    start("msg_1"),
    ContentBlockStart(0, "thinking", None),
    delta(0, DeltaThinking("Weighing ")),
    delta(0, DeltaThinking("the trip.")),
    delta(0, DeltaSignature("sig-1")),
    ContentBlockStop(0),
    ContentBlockStart(1, "thinking", None),
    delta(1, DeltaSignature("sig-2")),
    ContentBlockStop(1),
    ContentBlockStart(2, "redacted_thinking", Some(RedactedThinkingBlock("opaque"))),
    ContentBlockStop(2),
    ContentBlockStart(3, "tool_use", Some(toolUse)),
    delta(3, DeltaInputJson("{\"city\":\"Oslo\"}")),
    ContentBlockStop(3),
    end("tool_use"),
    MessageStop
  )

  private val answerRound: List[MessageStreamEvent] = List(
    start("msg_2"),
    ContentBlockStart(0, "text", None),
    delta(0, DeltaText("4C")),
    ContentBlockStop(0),
    end("end_turn"),
    MessageStop
  )

  /** A scripted underlying service recording every streamed request it receives. */
  private final class Scripted(rounds: Seq[Seq[MessageStreamEvent]]) {
    val requests = ListBuffer.empty[Seq[Message]]

    val underlying: AnthropicService = CallTwinMocks.mockService(classOf[AnthropicService])

    when(underlying.createMessageStreamedEvents(any(), any())).thenAnswer {
      (invocation: InvocationOnMock) =>
        requests += invocation.getArgument[Seq[Message]](0)
        AsyncStream.fromIterable(rounds(requests.size - 1).toList)
    }

    val adapter = new OpenAIAnthropicChatCompletionService(underlying)
  }

  private def nextRound(reasoning: ReasoningMessage) = Seq(
    question,
    reasoning,
    AssistantToolMessage(
      tool_calls = Seq("toolu_1" -> FunctionCallSpec("get_weather", """{"city":"Oslo"}"""))
    ),
    ToolMessage(Some("4C"), "toolu_1", "get_weather")
  )

  // the thinking blocks that open the assistant turn of a request
  private def thinkingOf(request: Seq[Message]) =
    request.collect { case AssistantMessageContent(blocks) =>
      blocks.collect {
        case ContentBlockBase(block: ThinkingBlock, _)         => block
        case ContentBlockBase(block: RedactedThinkingBlock, _) => block
      }
    }.flatten

  "ReasoningMessage.fromChunks" should {

    "cut a streamed Anthropic turn into its thinking blocks" in {
      val scripted = new Scripted(Seq(thinkingRound))
      val chunks: Seq[ChatChunk] = runStream(
        scripted.adapter.createChatToolCompletionStreamed(Seq(question), Nil, None, settings),
        10.seconds
      )

      ReasoningMessage.fromChunks(chunks) shouldBe Some(
        ReasoningMessage(
          Seq(
            ReasoningBlock(text = Some("Weighing the trip."), signature = Some("sig-1")),
            ReasoningBlock(text = Some(""), signature = Some("sig-2")),
            ReasoningBlock(encrypted = Some("opaque"))
          )
        )
      )
    }
  }

  "The Anthropic adapter's typed stream" should {

    "send the thinking it streamed back next round, opening the assistant turn" in {
      val scripted = new Scripted(Seq(thinkingRound, answerRound))
      val chunks = runStream(
        scripted.adapter.createChatToolCompletionStreamed(Seq(question), Nil, None, settings),
        10.seconds
      )
      val reasoning = ReasoningMessage.fromChunks(chunks).get

      runStream(
        scripted.adapter
          .createChatToolCompletionStreamed(nextRound(reasoning), Nil, None, settings),
        10.seconds
      )

      thinkingOf(scripted.requests(1)) shouldBe Seq(
        ThinkingBlock("Weighing the trip.", "sig-1"),
        ThinkingBlock("", "sig-2"),
        RedactedThinkingBlock("opaque")
      )
    }

    "send it back next round with the same tools (the prefix the thinking was produced after)" in {
      val weather = io.cequence.openaiscala.domain.AssistantTool.FunctionTool(
        name = "get_weather",
        parameters = io.cequence.openaiscala.domain.JsonSchema.Object(
          Seq("city" -> io.cequence.openaiscala.domain.JsonSchema.String())
        )
      )
      // as the API streams it: a thinking block starts as {"thinking": "", "signature": ""}
      val liveShaped = thinkingRound.map {
        case ContentBlockStart(index, "thinking", None, raw) =>
          ContentBlockStart(index, "thinking", Some(ThinkingBlock("", "")), raw)
        case event => event
      }
      val scripted = new Scripted(Seq(liveShaped, answerRound))
      val reasoning = ReasoningMessage
        .fromChunks(
          runStream(
            scripted.adapter
              .createChatToolCompletionStreamed(Seq(question), Seq(weather), None, settings),
            10.seconds
          )
        )
        .get

      runStream(
        scripted.adapter.createChatToolCompletionStreamed(
          nextRound(reasoning),
          Seq(weather),
          None,
          settings
        ),
        10.seconds
      )

      thinkingOf(scripted.requests(1)) shouldBe Seq(
        ThinkingBlock("Weighing the trip.", "sig-1"),
        ThinkingBlock("", "sig-2"),
        RedactedThinkingBlock("opaque")
      )
    }

    "leave it out after the system prompt changed only on the models that check the prefix" in {
      def secondRound(model: String) = {
        val scripted = new Scripted(Seq(thinkingRound, answerRound))
        val modelSettings = settings.copy(model = model)
        val reasoning = ReasoningMessage
          .fromChunks(
            runStream(
              scripted.adapter.createChatToolCompletionStreamed(
                SystemMessage("Be terse.") +: Seq(question),
                Nil,
                None,
                modelSettings
              ),
              10.seconds
            )
          )
          .get
        runStream(
          scripted.adapter.createChatToolCompletionStreamed(
            SystemMessage("Be terse. Today is Tuesday.") +: nextRound(reasoning),
            Nil,
            None,
            modelSettings
          ),
          10.seconds
        )
        thinkingOf(scripted.requests(1))
      }

      // Sonnet 5.6 refuses such a block (a 400), so it goes without it
      secondRound(Models.anthropic.claude_sonnet_5_6) shouldBe Nil
      // Haiku 5.5 reads it - kept
      secondRound(Models.anthropic.claude_haiku_5_5) should have size 3
    }

    "send it back on a sync call of the same service too" in {
      val scripted = new Scripted(Seq(thinkingRound))
      val reasoning = ReasoningMessage
        .fromChunks(
          runStream(
            scripted.adapter
              .createChatToolCompletionStreamed(Seq(question), Nil, None, settings),
            10.seconds
          )
        )
        .get

      val plainRequests = ListBuffer.empty[Seq[Message]]
      when(scripted.underlying.createMessage(any(), any())).thenAnswer {
        (invocation: InvocationOnMock) =>
          plainRequests += invocation.getArgument[Seq[Message]](0)
          scala.concurrent.Future.failed(new RuntimeException("recorded"))
      }
      scala.util.Try(
        scala.concurrent.Await.result(
          scripted.adapter.createChatCompletion(nextRound(reasoning), settings),
          10.seconds
        )
      )

      thinkingOf(plainRequests.head).collect { case ThinkingBlock(_, signature) =>
        signature
      } shouldBe Seq("sig-1", "sig-2")
    }

    "not send another service's streamed thinking" in {
      val streamedOn = new Scripted(Seq(thinkingRound))
      val reasoning = ReasoningMessage
        .fromChunks(
          runStream(
            streamedOn.adapter
              .createChatToolCompletionStreamed(Seq(question), Nil, None, settings),
            10.seconds
          )
        )
        .get

      val other = new Scripted(Seq(answerRound))
      runStream(
        other.adapter
          .createChatToolCompletionStreamed(nextRound(reasoning), Nil, None, settings),
        10.seconds
      )

      thinkingOf(other.requests.head) shouldBe empty
    }
  }
}
