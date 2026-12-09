package io.cequence.openaiscala.service

import io.cequence.openaiscala.domain.response.ChatChunk
import io.cequence.openaiscala.domain.response.ChatChunk._
import io.cequence.openaiscala.domain.{
  AssistantMessage,
  ReasoningBlock,
  ReasoningMessage,
  UserMessage
}
import io.cequence.openaiscala.testkit.StreamSpecSupport
import io.cequence.wsclient.stream.AsyncStream
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

import scala.concurrent.ExecutionContext
import scala.concurrent.duration.DurationInt

/**
 * A typed stream's reasoning as blocks: [[ReasoningMessage.fromChunks]] and the typed streams'
 * remembering ([[ProducedReasoning.remembering]]) cut the chunks by one rule, and a block
 * built from a streamed Responses API item resolves to the item it stands for.
 */
class StreamedReasoningSpec extends AnyWordSpec with Matchers with StreamSpecSupport {

  private implicit val ec: ExecutionContext = ExecutionContext.global

  private def blocks(chunks: ChatChunk*): Seq[ReasoningBlock] =
    ReasoningMessage.fromChunks(chunks).map(_.blocks).getOrElse(Nil)

  "ReasoningMessage.fromChunks" should {

    "close a thinking block at its signature" in {
      blocks(
        Start("m", "x"),
        Thinking("Weigh "),
        Thinking("it."),
        ThinkingSignature("sig-1"),
        Text("Answer")
      ) shouldBe Seq(ReasoningBlock(text = Some("Weigh it."), signature = Some("sig-1")))
    }

    "give a signature without thinking before it an empty text" in {
      blocks(ThinkingSignature("sig-1"), Text("Answer")) shouldBe Seq(
        ReasoningBlock(text = Some(""), signature = Some("sig-1"))
      )
    }

    "keep a redacted block apart, closing open thinking before it" in {
      blocks(Thinking("unsigned"), RedactedThinking("opaque")) shouldBe Seq(
        ReasoningBlock(text = Some("unsigned")),
        ReasoningBlock(encrypted = Some("opaque"))
      )
    }

    "end unsigned thinking at the next content, and leave a call's signature out" in {
      // Gemini 3 / 4: thoughts without a signature, the signature on the function call
      blocks(
        Thinking("Oslo first."),
        ToolCallStart(0, "call_1", "get_weather", serverSide = false),
        ToolCall(0, "call_1", "get_weather", "{}", serverSide = false),
        ThinkingSignature("call-sig", Some("call_1")),
        Thinking("Then the answer."),
        Finish(FinishReason.tool_calls, None)
      ) shouldBe Seq(
        ReasoningBlock(text = Some("Oslo first.")),
        ReasoningBlock(text = Some("Then the answer."))
      )
    }

    "close thinking left open at the end" in {
      blocks(Thinking("open")) shouldBe Seq(ReasoningBlock(text = Some("open")))
    }

    "keep thinking open across Start, Usage and Other chunks" in {
      blocks(
        Thinking("a"),
        Other("meta", play.api.libs.json.JsNull),
        Thinking("b"),
        ThinkingSignature("s")
      ) shouldBe Seq(ReasoningBlock(text = Some("ab"), signature = Some("s")))
    }

    "drop what came before a Retry" in {
      blocks(
        Thinking("first try"),
        ThinkingSignature("s1"),
        Retry(1, Some("x")),
        Thinking("second try"),
        ThinkingSignature("s2")
      ) shouldBe Seq(ReasoningBlock(text = Some("second try"), signature = Some("s2")))
    }

    "be None without reasoning" in {
      ReasoningMessage.fromChunks(
        Seq(Text("Answer"), Finish(FinishReason.stop, None))
      ) shouldBe None
    }
  }

  "ProducedReasoning.remembering" should {

    "remember each kept block as it closes, so a message built from the chunks is carried" in {
      val produced = new ProducedReasoning()
      val chunks = Seq[ChatChunk](
        Thinking("Weigh it."),
        ThinkingSignature("sig-1"),
        Thinking("unsigned"),
        Text("Answer"),
        Finish(FinishReason.stop, None)
      )
      val streamed = runStream(
        AsyncStream
          .fromIterable(chunks.toList)
          .via(ProducedReasoning.remembering(produced)(_.signature.isDefined)),
        5.seconds
      )
      streamed shouldBe chunks

      val reasoning = ReasoningMessage.fromChunks(streamed).get
      // the unsigned block was not kept, so it is not sent back
      produced.carried(Seq(UserMessage("q"), reasoning, AssistantMessage("a")), "test")(_ =>
        true
      ) shouldBe Seq(
        UserMessage("q"),
        ReasoningMessage(
          Seq(ReasoningBlock(text = Some("Weigh it."), signature = Some("sig-1")))
        ),
        AssistantMessage("a")
      )
    }
  }

  "ProducedReasoning.rememberStreamedItem" should {

    "resolve a block built from a streamed Responses item's chunks to the item" in {
      val produced = new ProducedReasoning()
      val item = ReasoningBlock(
        summary = Seq("Checking Oslo."),
        encrypted = Some("enc-1"),
        id = Some("rs_1")
      )
      produced.rememberStreamedItem(item)

      // the stream's chunks: the summary as Thinking, the encrypted content as the signature
      val fromChunks = ReasoningMessage
        .fromChunks(Seq(Thinking("Checking Oslo."), ThinkingSignature("enc-1")))
        .get

      produced.carried(Seq(fromChunks), "test")(_.id.isDefined) shouldBe Seq(
        ReasoningMessage(Seq(item))
      )
    }

    "not resolve another item's encrypted content" in {
      val produced = new ProducedReasoning()
      produced.rememberStreamedItem(
        ReasoningBlock(encrypted = Some("enc-1"), id = Some("rs_1"))
      )

      val foreign =
        ReasoningMessage.fromChunks(Seq(Thinking("x"), ThinkingSignature("enc-2"))).get

      produced.carried(Seq(foreign), "test")(_ => true) shouldBe empty
    }
  }
}
