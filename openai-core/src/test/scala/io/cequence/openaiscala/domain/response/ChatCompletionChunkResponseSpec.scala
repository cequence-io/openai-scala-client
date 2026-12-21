package io.cequence.openaiscala.domain.response

import io.cequence.openaiscala.JsonFormats._
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.libs.json.Json

/** The chunks of an OpenAI stream as it sends them, the last one with the usage only. */
class ChatCompletionChunkResponseSpec extends AnyWordSpec with Matchers {

  private def chunk(
    choices: String,
    usage: String
  ): ChatCompletionChunkResponse =
    Json
      .parse(
        s"""{"id": "chatcmpl-1", "object": "chat.completion.chunk", "created": 1766312198,
           | "model": "gpt-5.4-mini", "choices": $choices, "usage": $usage}""".stripMargin
      )
      .as[ChatCompletionChunkResponse]

  "contentHead" should {

    "read a whole stream's text, the usage chunk without choices included" in {
      val stream = Seq(
        chunk(
          """[{"index": 0, "delta": {"role": "assistant", "content": "Hi"}, "finish_reason": null}]""",
          "null"
        ),
        chunk("""[{"index": 0, "delta": {"content": "!"}, "finish_reason": null}]""", "null"),
        chunk("""[{"index": 0, "delta": {}, "finish_reason": "stop"}]""", "null"),
        chunk("[]", """{"prompt_tokens": 9, "completion_tokens": 2, "total_tokens": 11}""")
      )

      stream.map(_.contentHead) shouldBe Seq(Some("Hi"), Some("!"), None, None)
      stream.last.usage.map(_.total_tokens) shouldBe Some(11)
    }
  }
}
