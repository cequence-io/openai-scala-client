package io.cequence.openaiscala.anthropic.service.impl

import io.cequence.openaiscala.anthropic.domain.CacheControl
import io.cequence.openaiscala.anthropic.domain.Content.ContentBlock.{
  RedactedThinkingBlock,
  TextBlock,
  ThinkingBlock,
  ToolUseBlock
}
import io.cequence.openaiscala.anthropic.domain.Content.ContentBlockBase
import io.cequence.openaiscala.anthropic.domain.Message
import io.cequence.openaiscala.anthropic.domain.Message.{
  AssistantMessageContent,
  SystemMessage,
  UserMessage
}
import io.cequence.openaiscala.anthropic.domain.settings.AnthropicCreateMessageSettings
import io.cequence.openaiscala.anthropic.domain.tools.CustomTool
import io.cequence.openaiscala.domain.JsonSchema
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.libs.json.Json

class ThinkingBindingsSpec extends AnyWordSpec with Matchers {

  private val weather = CustomTool(
    name = "get_weather",
    inputSchema = JsonSchema.Object(Seq("city" -> JsonSchema.String())),
    description = Some("The weather in a city")
  )

  private val settings =
    AnthropicCreateMessageSettings(
      model = "claude-sonnet-5-6",
      max_tokens = 1000,
      tools = Seq(weather)
    )

  private def thinking(signature: String) = ContentBlockBase(ThinkingBlock("", signature))
  private def text(value: String) = ContentBlockBase(TextBlock(value))
  private def toolUse(id: String) =
    ContentBlockBase(ToolUseBlock(id, "get_weather", Json.obj("city" -> "Oslo")))

  private val system = SystemMessage("You are terse.")
  private val question = UserMessage("The weather in Oslo?")

  // the thinking blocks a request carries, in order
  private def signatures(messages: Seq[Message]): Seq[String] =
    messages.collect { case AssistantMessageContent(blocks) => blocks }.flatten.collect {
      case ContentBlockBase(ThinkingBlock(_, signature), _) => signature
    }

  // round 1 answered with [thinking s1, tool_use]; round 2 carries it back
  private def roundOne(
    bindings: ThinkingBindings,
    request: Seq[Message] = Seq(system, question)
  ) =
    bindings.record(request, settings, Seq(thinking("s1"), toolUse("t1")))

  private def roundTwo(systemMessage: Message = system): Seq[Message] =
    Seq(
      systemMessage,
      question,
      AssistantMessageContent(Seq(thinking("s1"), toolUse("t1"))),
      UserMessage("Sunny.")
    )

  "ThinkingBindings.bind" should {

    "keep carried thinking whose prefix is unchanged" in {
      val bindings = new ThinkingBindings()
      roundOne(bindings)

      val (bound, dropped) = bindings.bind(roundTwo(), settings)

      dropped shouldBe 0
      bound shouldBe roundTwo()
    }

    "leave out thinking produced after another system prompt (e.g. a forced tool's instruction)" in {
      val bindings = new ThinkingBindings()
      roundOne(bindings, Seq(system, SystemMessage("Call get_weather."), question))

      val (bound, dropped) = bindings.bind(roundTwo(), settings)

      dropped shouldBe 1
      signatures(bound) shouldBe Nil
      bound(2) shouldBe AssistantMessageContent(Seq(toolUse("t1")))
    }

    "leave out thinking when the tools changed" in {
      val bindings = new ThinkingBindings()
      roundOne(bindings)

      bindings.bind(roundTwo(), settings.copy(tools = Nil))._2 shouldBe 1
    }

    "leave out thinking when an earlier message changed" in {
      val bindings = new ThinkingBindings()
      roundOne(bindings)

      val edited = roundTwo().updated(1, UserMessage("The weather in Bergen?"))
      bindings.bind(edited, settings)._2 shouldBe 1
    }

    "ignore cache markers, as the prefix check does" in {
      val bindings = new ThinkingBindings()
      roundOne(bindings)

      val cached = roundTwo(SystemMessage("You are terse.", Some(CacheControl.Ephemeral())))
      bindings.bind(cached, settings)._2 shouldBe 0
    }

    "leave out thinking it never recorded" in {
      val bindings = new ThinkingBindings()

      bindings.bind(roundTwo(), settings)._2 shouldBe 1
    }

    "keep the newest run when an older turn's thinking is missing in between" in {
      val bindings = new ThinkingBindings()
      roundOne(bindings)

      // round 2 answered [thinking s2, tool_use t2] after carrying s1
      val round2 = roundTwo()
      bindings.record(round2, settings, Seq(thinking("s2"), toolUse("t2")))
      val turn2 = AssistantMessageContent(Seq(thinking("s2"), toolUse("t2")))

      // round 3 carries both - the chain s1 -> s2 holds
      val round3 = round2 ++ Seq(turn2, UserMessage("Rainy."))
      bindings.bind(round3, settings)._2 shouldBe 0

      // round 3 without s1: s2 is the first block sent - allowed
      val withoutOldest = round3.updated(2, AssistantMessageContent(Seq(toolUse("t1"))))
      bindings.bind(withoutOldest, settings)._2 shouldBe 0

      // round 3 answered s3; round 4 carries s1 and s3 but not s2: a gap - s1 must go too
      bindings.record(round3, settings, Seq(thinking("s3"), text("Done.")))
      val round4 = round3.updated(4, AssistantMessageContent(Seq(toolUse("t2")))) ++ Seq(
        AssistantMessageContent(Seq(thinking("s3"), text("Done."))),
        UserMessage("Thanks.")
      )
      val (bound, dropped) = bindings.bind(round4, settings)
      dropped shouldBe 1
      signatures(bound) shouldBe Seq("s3")
    }

    "leave out a block that followed other content in its turn, and what precedes it" in {
      val bindings = new ThinkingBindings()
      bindings.record(
        Seq(system, question),
        settings,
        Seq(thinking("s1"), text("Checking."), thinking("s2"), toolUse("t1"))
      )

      // the adapter puts carried thinking first: s2 no longer follows the text
      val carried = Seq(
        system,
        question,
        AssistantMessageContent(
          Seq(thinking("s1"), thinking("s2"), text("Checking."), toolUse("t1"))
        ),
        UserMessage("Sunny.")
      )
      val (bound, dropped) = bindings.bind(carried, settings)
      dropped shouldBe 2
      signatures(bound) shouldBe Nil
    }

    "treat redacted thinking like thinking" in {
      val bindings = new ThinkingBindings()
      val redacted = ContentBlockBase(RedactedThinkingBlock("opaque"))
      bindings.record(Seq(system, question), settings, Seq(redacted, toolUse("t1")))

      val carried = Seq(
        system,
        question,
        AssistantMessageContent(Seq(redacted, toolUse("t1"))),
        UserMessage("Sunny.")
      )
      bindings.bind(carried, settings)._2 shouldBe 0
      bindings.bind(carried, settings.copy(tools = Nil))._2 shouldBe 1
    }
  }
}
