package io.cequence.openaiscala.anthropic.service.impl

import io.cequence.openaiscala.anthropic.domain.{ChatRole, Message}
import io.cequence.openaiscala.anthropic.domain.Content.ContentBlock.{
  RedactedThinkingBlock,
  TextBlock,
  ThinkingBlock,
  ToolUseBlock
}
import io.cequence.openaiscala.anthropic.domain.Content.{ContentBlockBase, ContentBlocks}
import io.cequence.openaiscala.anthropic.domain.response.CreateMessageResponse
import io.cequence.openaiscala.anthropic.domain.response.CreateMessageResponse.UsageInfo
import io.cequence.openaiscala.anthropic.domain.settings.{OutputEffort, ThinkingSettings}
import io.cequence.openaiscala.anthropic.domain.tools.ToolChoice
import io.cequence.openaiscala.domain.Models
import io.cequence.openaiscala.OpenAIScalaClientException
import io.cequence.openaiscala.domain.{
  AssistantMessage,
  AssistantToolMessage,
  BaseMessage,
  FunctionCallSpec,
  ReasoningBlock,
  ReasoningMessage,
  ToolMessage,
  UserMessage
}
import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettingsOps._
import io.cequence.openaiscala.domain.settings.{CreateChatCompletionSettings, ReasoningEffort}
import play.api.libs.json.Json
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

class AnthropicAsOpenAIServiceSpec extends AnyWordSpec with Matchers {

  // a model on the LEGACY thinking path: no output_config.effort support, budget_tokens ok
  private val legacyThinkingModel = "claude-3-7-sonnet-20250219"

  private val defaultMaxTokens = 2048

  "toAnthropicSettings (thinking budget vs max_tokens)" should {

    "raise the default max_tokens above an explicit thinking budget (legacy path)" in {
      val out = toAnthropicSettings(
        CreateChatCompletionSettings(model = legacyThinkingModel)
          .setAnthropicThinkingBudgetTokens(4096)
      )

      out.thinking.flatMap(_.budget_tokens) shouldBe Some(4096)
      // budget + default response headroom
      out.max_tokens shouldBe 4096 + defaultMaxTokens
    }

    "raise the default max_tokens above a reasoning_effort-mapped budget (legacy path)" in {
      val out = toAnthropicSettings(
        CreateChatCompletionSettings(
          model = legacyThinkingModel,
          reasoning_effort = Some(ReasoningEffort.medium) // -> 4096 via config mapping
        )
      )

      out.thinking.flatMap(_.budget_tokens) shouldBe Some(4096)
      out.max_tokens shouldBe 4096 + defaultMaxTokens
    }

    "keep a caller-chosen max_tokens that already exceeds the budget" in {
      val out = toAnthropicSettings(
        CreateChatCompletionSettings(
          model = legacyThinkingModel,
          max_tokens = Some(50000)
        ).setAnthropicThinkingBudgetTokens(4096)
      )

      out.max_tokens shouldBe 50000
    }

    "raise a caller-chosen max_tokens at or below the budget" in {
      val out = toAnthropicSettings(
        CreateChatCompletionSettings(
          model = legacyThinkingModel,
          max_tokens = Some(8192)
        ).setAnthropicThinkingBudgetTokens(16384)
      )

      out.max_tokens shouldBe 16384 + defaultMaxTokens
    }

    "use the model's real output cap - not the flat default - on the adaptive/output-effort path (no budget_tokens)" in {
      val out = toAnthropicSettings(
        CreateChatCompletionSettings(
          model = Models.anthropic.claude_opus_4_8,
          reasoning_effort = Some(ReasoningEffort.high)
        )
      )

      out.thinking.flatMap(_.budget_tokens) shouldBe None
      out.output_config.flatMap(_.effort) should not be empty
      // claude-opus-4-8's real max output (128k), NOT the flat 2048 default - budget_tokens
      // is never involved for an adaptive-thinking model, so the flat-default bug could not
      // have been caught by the budget-vs-max_tokens fix above
      out.max_tokens shouldBe 128000
    }

    "not touch max_tokens when thinking is off, for a model without a known output cap" in {
      val out = toAnthropicSettings(
        CreateChatCompletionSettings(model = legacyThinkingModel)
      )

      out.thinking shouldBe None
      out.max_tokens shouldBe defaultMaxTokens
    }
  }

  "toAnthropicMessages" should {

    "reject malformed assistant tool arguments" in {
      val exception = intercept[OpenAIScalaClientException] {
        toAnthropicMessages(
          Seq(
            AssistantToolMessage(
              tool_calls = Seq("call-1" -> FunctionCallSpec("lookup", "not json"))
            )
          ),
          CreateChatCompletionSettings(model = legacyThinkingModel)
        )
      }

      exception.getMessage should include("call-1")
      exception.getMessage should include("lookup")
    }

    "leave a ReasoningMessage out - the history converts like the one without it" in {
      val settings = CreateChatCompletionSettings(model = legacyThinkingModel)
      val reasoning = ReasoningMessage(
        Seq(ReasoningBlock(id = Some("rs_1"), encrypted = Some("enc")))
      )

      val history: Seq[BaseMessage] = Seq(
        UserMessage("What's the weather in Oslo and in Paris?"),
        AssistantToolMessage(
          None,
          None,
          Seq(
            "call_1" -> FunctionCallSpec("get_weather", """{"city":"Oslo"}"""),
            "call_2" -> FunctionCallSpec("get_weather", """{"city":"Paris"}""")
          )
        ),
        ToolMessage(Some("4C"), "call_1", "get_weather"),
        ToolMessage(Some("9C"), "call_2", "get_weather")
      )

      val expected = toAnthropicMessages(history, settings)
      expected.map(_.role) shouldBe Seq(ChatRole.User, ChatRole.Assistant, ChatRole.User)

      // in front of the reply, where the Responses adapter's history puts it, and between the
      // parallel tool results, which still merge into one user turn
      toAnthropicMessages(history.patch(1, Seq(reasoning), 0), settings) shouldBe expected
      toAnthropicMessages(history.patch(3, Seq(reasoning), 0), settings) shouldBe expected

      toAnthropicMessages(Seq(reasoning), settings) shouldBe Nil
    }

    "open the next assistant turn with carried thinking - signed or redacted only" in {
      val settings = CreateChatCompletionSettings(model = legacyThinkingModel)
      val reasoning = ReasoningMessage(
        Seq(
          ReasoningBlock(text = Some("Oslo first."), signature = Some("sig-1")),
          ReasoningBlock(encrypted = Some("opaque")),
          ReasoningBlock(text = Some("unsigned - a Gemini thought")),
          ReasoningBlock(text = Some("a chat completions text"))
        )
      )
      val call = AssistantToolMessage(
        Some("Checking."),
        None,
        Seq("call_1" -> FunctionCallSpec("get_weather", """{"city":"Oslo"}"""))
      )

      val messages = toAnthropicMessages(
        Seq(
          UserMessage("Weather in Oslo?"),
          reasoning,
          call,
          ToolMessage(Some("4C"), "call_1", "get_weather")
        ),
        settings
      )

      messages(1) shouldBe Message.AssistantMessageContent(
        Seq(
          ContentBlockBase(ThinkingBlock("Oslo first.", "sig-1")),
          ContentBlockBase(RedactedThinkingBlock("opaque")),
          ContentBlockBase(TextBlock("Checking.")),
          ContentBlockBase(ToolUseBlock("call_1", "get_weather", Json.obj("city" -> "Oslo")))
        )
      )

      // a plain answer turn too
      toAnthropicMessages(
        Seq(UserMessage("Hi"), reasoning, AssistantMessage("Hello")),
        settings
      )(1) shouldBe Message.AssistantMessageContent(
        Seq(
          ContentBlockBase(ThinkingBlock("Oslo first.", "sig-1")),
          ContentBlockBase(RedactedThinkingBlock("opaque")),
          ContentBlockBase(TextBlock("Hello"))
        )
      )
    }

    "read a reply's thinking blocks as its reasoning" in {
      val response = CreateMessageResponse(
        id = "msg_1",
        role = ChatRole.Assistant,
        content = ContentBlocks(
          Seq(
            ContentBlockBase(ThinkingBlock("Oslo first.", "sig-1")),
            ContentBlockBase(RedactedThinkingBlock("opaque")),
            ContentBlockBase(TextBlock("It is 4C."))
          )
        ),
        model = "claude-x",
        stop_reason = Some("end_turn"),
        stop_sequence = None,
        usage = UsageInfo(
          input_tokens = 10,
          output_tokens = 5,
          cache_creation_input_tokens = None,
          cache_read_input_tokens = None
        )
      )

      val openAI = toOpenAI(response)
      openAI.reasoningMessage shouldBe Some(
        ReasoningMessage(
          Seq(
            ReasoningBlock(text = Some("Oslo first."), signature = Some("sig-1")),
            ReasoningBlock(encrypted = Some("opaque"))
          )
        )
      )
      openAI.historyMessages.map(_.getClass.getSimpleName) shouldBe Seq(
        "ReasoningMessage",
        "AssistantMessage"
      )
    }
  }

  "toAnthropicSettings (default max_tokens without any thinking - reported production bug)" should {

    "use claude-sonnet-4-6's real 128k output cap when max_tokens and reasoning_effort are both unset" in {
      // exact reproduction: an unspecified max_tokens (the OpenAI adapter sends this whenever
      // the caller doesn't set one) used to fall back to a flat 2048, silently truncating
      // large completions (live-verified: an 85-entity JSON extraction cut off mid-JSON)
      val out = toAnthropicSettings(
        CreateChatCompletionSettings(model = Models.anthropic.claude_sonnet_4_6)
      )

      out.thinking shouldBe None
      out.max_tokens shouldBe 128000
    }

    "match a Bedrock-prefixed model id the same way as the bare model id" in {
      // the exact (gateway-prefixed) model string from the production report
      val out = toAnthropicSettings(
        CreateChatCompletionSettings(model = "anthropic_bedrock-anthropic.claude-sonnet-4-6")
      )

      out.max_tokens shouldBe 128000
    }

    "keep the flat default for a model with no freshly-verified output cap" in {
      val out = toAnthropicSettings(
        CreateChatCompletionSettings(model = legacyThinkingModel)
      )

      out.max_tokens shouldBe defaultMaxTokens
    }

    "still honor a caller-supplied max_tokens over the model default" in {
      val out = toAnthropicSettings(
        CreateChatCompletionSettings(
          model = Models.anthropic.claude_sonnet_4_6,
          max_tokens = Some(500)
        )
      )

      out.max_tokens shouldBe 500
    }
  }

  "Claude Fable 5.1" should {

    "map reasoning_effort=xhigh to adaptive thinking + OutputEffort.xhigh and drop temperature/top_p" in {
      val out = toAnthropicSettings(
        CreateChatCompletionSettings(
          model = Models.anthropic.claude_fable_5_1,
          reasoning_effort = Some(ReasoningEffort.xhigh),
          temperature = Some(0.2),
          top_p = Some(0.9)
        )
      )

      out.thinking shouldBe Some(ThinkingSettings.adaptive)
      out.output_config.flatMap(_.effort) shouldBe Some(OutputEffort.xhigh)
      out.temperature shouldBe None
      out.top_p shouldBe None
    }

    "ignore an explicit thinking budget and use adaptive thinking with no output_config effort" in {
      val out = toAnthropicSettings(
        CreateChatCompletionSettings(model = Models.anthropic.claude_fable_5_1)
          .setAnthropicThinkingBudgetTokens(4096)
      )

      out.thinking shouldBe Some(ThinkingSettings.adaptive)
      out.thinking.flatMap(_.budget_tokens) shouldBe None
      out.output_config.flatMap(_.effort) shouldBe None
    }

    "use the model's 128k real output cap when max_tokens is unset (bare and Bedrock-prefixed ids)" in {
      val out = toAnthropicSettings(
        CreateChatCompletionSettings(model = Models.anthropic.claude_fable_5_1)
      )
      out.max_tokens shouldBe 128000

      val bedrockOut = toAnthropicSettings(
        CreateChatCompletionSettings(model = "eu." + Models.bedrock.claude_fable_5_1)
      )
      bedrockOut.max_tokens shouldBe 128000
    }

    "downgrade a forced tool_choice to auto plus a system instruction" in {
      val (toolChoice, extraSystemMessages) =
        toAnthropicToolChoice(
          Models.anthropic.claude_fable_5_1,
          Some("get_weather"),
          Some(true)
        )

      toolChoice shouldBe ToolChoice.Auto(Some(true))
      extraSystemMessages should have size 1
      extraSystemMessages.head.content should include("get_weather")
    }

    "downgrade a forced tool_choice on a Bedrock-prefixed Fable 5.1 id too" in {
      val (toolChoice, extraSystemMessages) =
        toAnthropicToolChoice(
          "us." + Models.bedrock.claude_fable_5_1,
          Some("get_weather"),
          None
        )

      toolChoice shouldBe ToolChoice.Auto(None)
      extraSystemMessages should have size 1
      extraSystemMessages.head.content should include("get_weather")
    }

    "treat Claude Mythos 5.1 (same model, invite-only) like Fable 5.1" in {
      val out = toAnthropicSettings(
        CreateChatCompletionSettings(model = Models.anthropic.claude_mythos_5_1)
      )
      out.max_tokens shouldBe 128000

      val (toolChoice, extraSystemMessages) =
        toAnthropicToolChoice(Models.anthropic.claude_mythos_5_1, Some("get_weather"), None)

      toolChoice shouldBe ToolChoice.Auto(None)
      extraSystemMessages should have size 1
      extraSystemMessages.head.content should include("get_weather")
    }

    "still support forced tool_choice on Claude Fable 5 (predecessor)" in {
      val (toolChoice, extraSystemMessages) =
        toAnthropicToolChoice(Models.anthropic.claude_fable_5, Some("get_weather"), None)

      toolChoice shouldBe ToolChoice.Tool("get_weather", None)
      extraSystemMessages shouldBe empty
    }

    "leave tool_choice as auto with no extra system messages when no tool is forced" in {
      val (toolChoice, extraSystemMessages) =
        toAnthropicToolChoice(Models.anthropic.claude_fable_5_1, None, None)

      toolChoice shouldBe ToolChoice.Auto(None)
      extraSystemMessages shouldBe empty
    }
  }

  "Claude Fable 5.2" should {

    "map reasoning_effort=xhigh to adaptive thinking + OutputEffort.xhigh and drop temperature/top_p" in {
      val out = toAnthropicSettings(
        CreateChatCompletionSettings(
          model = Models.anthropic.claude_fable_5_2,
          reasoning_effort = Some(ReasoningEffort.xhigh),
          temperature = Some(0.2),
          top_p = Some(0.9)
        )
      )

      out.thinking shouldBe Some(ThinkingSettings.adaptive)
      out.output_config.flatMap(_.effort) shouldBe Some(OutputEffort.xhigh)
      out.temperature shouldBe None
      out.top_p shouldBe None
    }

    "use the 128k output cap when max_tokens is unset (bare and Bedrock-profiled ids)" in {
      toAnthropicSettings(
        CreateChatCompletionSettings(model = Models.anthropic.claude_fable_5_2)
      ).max_tokens shouldBe 128000
      toAnthropicSettings(
        CreateChatCompletionSettings(model = "global." + Models.bedrock.claude_fable_5_2)
      ).max_tokens shouldBe 128000
    }

    "downgrade a forced tool_choice to auto plus a system instruction - Mythos 5.2 too" in {
      Seq(
        Models.anthropic.claude_fable_5_2,
        "global." + Models.bedrock.claude_fable_5_2,
        Models.anthropic.claude_mythos_5_2
      ).foreach { model =>
        val (toolChoice, extraSystemMessages) =
          toAnthropicToolChoice(model, Some("get_weather"), None)

        toolChoice shouldBe ToolChoice.Auto(None)
        extraSystemMessages should have size 1
        extraSystemMessages.head.content should include("get_weather")
      }
    }
  }

  "Claude Opus 5" should {

    "map reasoning_effort=xhigh to adaptive thinking + OutputEffort.xhigh and drop temperature/top_p" in {
      val out = toAnthropicSettings(
        CreateChatCompletionSettings(
          model = Models.anthropic.claude_opus_5,
          reasoning_effort = Some(ReasoningEffort.xhigh),
          temperature = Some(0.2),
          top_p = Some(0.9)
        )
      )

      out.thinking shouldBe Some(ThinkingSettings.adaptive)
      out.output_config.flatMap(_.effort) shouldBe Some(OutputEffort.xhigh)
      out.temperature shouldBe None
      out.top_p shouldBe None
    }

    "ignore an explicit thinking budget and use adaptive thinking with no output_config effort" in {
      val out = toAnthropicSettings(
        CreateChatCompletionSettings(model = Models.anthropic.claude_opus_5)
          .setAnthropicThinkingBudgetTokens(4096)
      )

      out.thinking shouldBe Some(ThinkingSettings.adaptive)
      out.thinking.flatMap(_.budget_tokens) shouldBe None
      out.output_config.flatMap(_.effort) shouldBe None
    }

    "still support forced tool_choice and use the model's 128k real output cap when max_tokens is unset" in {
      val (toolChoice, extraSystemMessages) =
        toAnthropicToolChoice(Models.anthropic.claude_opus_5, Some("get_weather"), None)

      toolChoice shouldBe ToolChoice.Tool("get_weather", None)
      extraSystemMessages shouldBe empty

      val out = toAnthropicSettings(
        CreateChatCompletionSettings(model = Models.anthropic.claude_opus_5)
      )
      out.max_tokens shouldBe 128000
    }
  }

  "the max_tokens fallback" should {

    "take the longest matching model id, whatever the table order" in {
      def maxTokens(model: String) =
        toAnthropicSettings(CreateChatCompletionSettings(model = model)).max_tokens

      maxTokens(Models.anthropic.claude_opus_5_5) shouldBe 128000
      maxTokens(Models.anthropic.claude_fable_5_1) shouldBe 128000
      maxTokens(
        "global." + Models.bedrock.claude_haiku_4_5_20251001_v1_0
      ) shouldBe 64000
      maxTokens(Models.anthropic.graveyard.claude_sonnet_4_5_20250929) shouldBe 64000
    }
  }

  "Claude Opus 5.5" should {

    "map reasoning_effort=max to adaptive thinking + OutputEffort.max and drop temperature/top_p" in {
      val out = toAnthropicSettings(
        CreateChatCompletionSettings(
          model = Models.anthropic.claude_opus_5_5,
          reasoning_effort = Some(ReasoningEffort.max),
          temperature = Some(0.2),
          top_p = Some(0.9)
        )
      )

      out.thinking shouldBe Some(ThinkingSettings.adaptive)
      out.output_config.flatMap(_.effort) shouldBe Some(OutputEffort.max)
      out.temperature shouldBe None
      out.top_p shouldBe None
      out.max_tokens shouldBe 128000
    }

    "send no thinking at all for reasoning_effort=none (the API rejects thinking.type=disabled)" in {
      val out = toAnthropicSettings(
        CreateChatCompletionSettings(
          model = Models.anthropic.claude_opus_5_5,
          reasoning_effort = Some(ReasoningEffort.none)
        )
      )

      out.thinking shouldBe None
      out.output_config.flatMap(_.effort) shouldBe None
    }

    "downgrade a forced tool_choice to auto plus a system instruction (direct and Bedrock ids)" in {
      Seq(
        Models.anthropic.claude_opus_5_5,
        "eu." + Models.bedrock.claude_opus_5_5,
        "global." + Models.bedrock.claude_opus_5_5
      ).foreach { model =>
        val (toolChoice, extraSystemMessages) =
          toAnthropicToolChoice(model, Some("get_weather"), Some(true))

        toolChoice shouldBe ToolChoice.Auto(Some(true))
        extraSystemMessages should have size 1
        extraSystemMessages.head.content should include("get_weather")
      }
    }
  }

  "Claude Sonnet 5.5" should {

    "turn up-front thinking off with between_tools for reasoning_effort=none (it rejects disabled)" in {
      Seq(
        Models.anthropic.claude_sonnet_5_5,
        "global." + Models.bedrock.claude_sonnet_5_5
      ).foreach { model =>
        val out = toAnthropicSettings(
          CreateChatCompletionSettings(
            model = model,
            reasoning_effort = Some(ReasoningEffort.none)
          )
        )

        out.thinking shouldBe Some(ThinkingSettings.betweenTools)
        // between_tools takes no other field and needs effort high or below (the default)
        Json.toJson(out.thinking.get)(
          io.cequence.openaiscala.anthropic.JsonFormats.thinkingSettingsFormat
        ) shouldBe Json.obj("type" -> "between_tools")
        out.output_config.flatMap(_.effort) shouldBe None
      }
    }

    "keep Sonnet 5 on the plain path: no thinking for none, forced tool_choice kept" in {
      toAnthropicSettings(
        CreateChatCompletionSettings(
          model = Models.anthropic.claude_sonnet_5,
          reasoning_effort = Some(ReasoningEffort.none)
        )
      ).thinking shouldBe None
      toAnthropicToolChoice(
        Models.anthropic.claude_sonnet_5,
        Some("get_weather"),
        None
      )._1 shouldBe
        ToolChoice.Tool("get_weather", None)
    }

    "map xhigh / max to adaptive thinking + effort, drop sampling params, cap output at 128k" in {
      Seq(
        ReasoningEffort.xhigh -> OutputEffort.xhigh,
        ReasoningEffort.max -> OutputEffort.max
      ).foreach { case (effort, expected) =>
        val out = toAnthropicSettings(
          CreateChatCompletionSettings(
            model = Models.anthropic.claude_sonnet_5_5,
            reasoning_effort = Some(effort),
            temperature = Some(0.2),
            top_p = Some(0.9)
          )
        )

        out.thinking shouldBe Some(ThinkingSettings.adaptive)
        out.output_config.flatMap(_.effort) shouldBe Some(expected)
        out.temperature shouldBe None
        out.top_p shouldBe None
        out.max_tokens shouldBe 128000
      }
    }

    "downgrade a forced tool_choice to auto plus a system instruction (direct and Bedrock ids)" in {
      Seq(
        Models.anthropic.claude_sonnet_5_5,
        "global." + Models.bedrock.claude_sonnet_5_5
      ).foreach { model =>
        val (toolChoice, extraSystemMessages) =
          toAnthropicToolChoice(model, Some("get_weather"), Some(true))

        toolChoice shouldBe ToolChoice.Auto(Some(true))
        extraSystemMessages.head.content should include("get_weather")
      }
    }
  }

  "Claude Opus 5.6 and Sonnet 5.6" should {

    val models = Seq(
      Models.anthropic.claude_opus_5_6,
      Models.anthropic.claude_sonnet_5_6,
      "global." + Models.bedrock.claude_opus_5_6,
      "us." + Models.bedrock.claude_sonnet_5_6
    )

    "send reasoning_effort=none as adaptive thinking at effort low (they cannot turn it off)" in {
      models.foreach { model =>
        val out = toAnthropicSettings(
          CreateChatCompletionSettings(
            model = model,
            reasoning_effort = Some(ReasoningEffort.none)
          )
        )

        out.thinking shouldBe Some(ThinkingSettings.adaptive)
        out.output_config.flatMap(_.effort) shouldBe Some(OutputEffort.low)
      }
    }

    "map xhigh / max to adaptive thinking + effort, drop sampling params, cap output at 128k" in {
      for {
        model <- models
        (effort, expected) <- Seq(
          ReasoningEffort.xhigh -> OutputEffort.xhigh,
          ReasoningEffort.max -> OutputEffort.max
        )
      } {
        val out = toAnthropicSettings(
          CreateChatCompletionSettings(
            model = model,
            reasoning_effort = Some(effort),
            temperature = Some(0.2),
            top_p = Some(0.9)
          )
        )

        out.thinking shouldBe Some(ThinkingSettings.adaptive)
        out.output_config.flatMap(_.effort) shouldBe Some(expected)
        out.temperature shouldBe None
        out.top_p shouldBe None
        out.max_tokens shouldBe 128000
      }
    }

    "take a thinking budget as adaptive thinking (budget_tokens is a 400)" in {
      models.foreach { model =>
        toAnthropicSettings(
          CreateChatCompletionSettings(model = model).setAnthropicThinkingBudgetTokens(2000)
        ).thinking shouldBe Some(ThinkingSettings.adaptive)
      }
    }

    "downgrade a forced tool_choice to auto plus a system instruction" in {
      models.foreach { model =>
        val (toolChoice, extraSystemMessages) =
          toAnthropicToolChoice(model, Some("get_weather"), Some(true))

        toolChoice shouldBe ToolChoice.Auto(Some(true))
        extraSystemMessages.head.content should include("get_weather")
      }
    }

    "leave Opus 5 and Sonnet 5 as they were (their ids are substrings of the 5.6 ones)" in {
      Seq(Models.anthropic.claude_opus_5, Models.anthropic.claude_sonnet_5).foreach { model =>
        toAnthropicSettings(
          CreateChatCompletionSettings(
            model = model,
            reasoning_effort = Some(ReasoningEffort.none)
          )
        ).thinking shouldBe None
        toAnthropicToolChoice(model, Some("get_weather"), None)._1 shouldBe
          ToolChoice.Tool("get_weather", None)
      }
    }
  }

  "Claude Haiku 5.5" should {

    "turn thinking off with disabled for reasoning_effort=none (it thinks by default)" in {
      Seq(
        Models.anthropic.claude_haiku_5_5,
        "global." + Models.bedrock.claude_haiku_5_5
      ).foreach { model =>
        val out = toAnthropicSettings(
          CreateChatCompletionSettings(
            model = model,
            reasoning_effort = Some(ReasoningEffort.none)
          )
        )

        out.thinking shouldBe Some(ThinkingSettings.disabled)
        // disabled needs effort high or below - none goes with it (the default is medium)
        out.output_config.flatMap(_.effort) shouldBe None
      }
    }

    "map low..max to adaptive thinking + effort, drop sampling params, cap output at 128k" in {
      Seq(
        ReasoningEffort.low -> OutputEffort.low,
        ReasoningEffort.xhigh -> OutputEffort.xhigh,
        ReasoningEffort.max -> OutputEffort.max
      ).foreach { case (effort, expected) =>
        val out = toAnthropicSettings(
          CreateChatCompletionSettings(
            model = Models.anthropic.claude_haiku_5_5,
            reasoning_effort = Some(effort),
            temperature = Some(0.2),
            top_p = Some(0.9)
          )
        )

        out.thinking shouldBe Some(ThinkingSettings.adaptive)
        out.output_config.flatMap(_.effort) shouldBe Some(expected)
        out.temperature shouldBe None
        out.top_p shouldBe None
        out.max_tokens shouldBe 128000
      }
    }

    "use adaptive thinking for an explicit budget, which it rejects" in {
      toAnthropicSettings(
        CreateChatCompletionSettings(model = Models.anthropic.claude_haiku_5_5)
          .setAnthropicThinkingBudgetTokens(2048)
      ).thinking shouldBe Some(ThinkingSettings.adaptive)
    }

    "keep a forced tool_choice (unlike Opus / Sonnet 5.5)" in {
      toAnthropicToolChoice(
        Models.anthropic.claude_haiku_5_5,
        Some("get_weather"),
        None
      ) shouldBe ((ToolChoice.Tool("get_weather", None), Nil))
    }

    "leave Haiku 4.5 on the budget path" in {
      toAnthropicSettings(
        CreateChatCompletionSettings(
          model = Models.anthropic.claude_haiku_4_5,
          reasoning_effort = Some(ReasoningEffort.none)
        )
      ).thinking shouldBe None
    }
  }

  "toOpenAIAssistantMessage (A3 - tool-only/thinking-only responses must not throw)" should {

    "return empty content for a tool-only response (no text block)" in {
      val content = ContentBlocks(
        Seq(ContentBlockBase(ToolUseBlock("tool_1", "get_weather", Json.obj())))
      )

      toOpenAIAssistantMessage(content).content shouldBe ""
    }

    "return empty content for a thinking-only response (no text block)" in {
      val content = ContentBlocks(
        Seq(ContentBlockBase(ThinkingBlock("pondering...", "sig")))
      )

      toOpenAIAssistantMessage(content).content shouldBe ""
    }

    "default to the last text block when multiple text blocks are present" in {
      val content = ContentBlocks(
        Seq(
          ContentBlockBase(TextBlock("first")),
          ContentBlockBase(TextBlock("second"))
        )
      )

      toOpenAIAssistantMessage(content).content shouldBe "second"
    }

    "toOpenAI(CreateMessageResponse) with a tool_use-only body yields empty content and passes finish_reason through" in {
      val response = CreateMessageResponse(
        id = "msg_1",
        role = ChatRole.Assistant,
        content = ContentBlocks(
          Seq(ContentBlockBase(ToolUseBlock("tool_1", "get_weather", Json.obj())))
        ),
        model = "claude-x",
        stop_reason = Some("tool_use"),
        stop_sequence = None,
        usage = UsageInfo(
          input_tokens = 10,
          output_tokens = 5,
          cache_creation_input_tokens = None,
          cache_read_input_tokens = None
        )
      )

      val out = toOpenAI(response)

      out.choices.head.message.content shouldBe ""
      out.choices.head.finish_reason shouldBe Some("tool_use")
    }
  }
}
