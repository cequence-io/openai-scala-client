package io.cequence.openaiscala.service.adapter

import io.cequence.openaiscala.domain.AssistantTool.FunctionTool
import io.cequence.openaiscala.domain.responsesapi.{
  ReasoningConfig,
  ResponseFormat,
  TextResponseConfig
}
import io.cequence.openaiscala.domain.settings.{
  ChatCompletionResponseFormatType,
  CreateChatCompletionSettings,
  JsonSchemaDef,
  ReasoningEffort,
  Verbosity
}
import io.cequence.openaiscala.domain.settings.ResponsesChatCompletionSettingsOps._
import io.cequence.openaiscala.domain.{JsonSchema, Models}
import io.cequence.openaiscala.service.OpenAIResponsesService
import io.cequence.wsclient.service.CloseableService
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

import scala.concurrent.ExecutionContext.Implicits.global

/**
 * Tool completions of the reasoning-first OpenAI models (GPT-5.6, GPT-6) and the Responses API
 * route that keeps their reasoning with tools (all rules live-verified 2026-09-22).
 */
class ReasoningModelsResponsesRoutingSpec extends AnyWordSpec with Matchers {

  private val weather = FunctionTool(
    name = "get_weather",
    parameters = JsonSchema.Object(
      properties = Seq("city" -> JsonSchema.String()),
      required = Seq("city")
    )
  )

  "chatToolsPreferResponsesAPI" should {

    "prefer the Responses API for GPT-5.6 / GPT-6 Sol/Luna tools unless reasoning is 'none'" in {
      Seq(
        Models.openai.gpt_6_luna,
        Models.openai.gpt_6_sol,
        Models.openai.gpt_5_6_sol,
        "global.openai.gpt-6-luna"
      ).foreach { model =>
        val unset = CreateChatCompletionSettings(model)
        ChatCompletionSettingsConversions.chatToolsPreferResponsesAPI(
          unset,
          Seq(weather)
        ) shouldBe true
        ChatCompletionSettingsConversions.chatToolsPreferResponsesAPI(
          unset.copy(reasoning_effort = Some(ReasoningEffort.high)),
          Seq(weather)
        ) shouldBe true
        ChatCompletionSettingsConversions.chatToolsPreferResponsesAPI(
          unset.copy(reasoning_effort = Some(ReasoningEffort.none)),
          Seq(weather)
        ) shouldBe false
      }
    }

    "always route GPT-6 Astra tools, and never a call without tools or an older model" in {
      ChatCompletionSettingsConversions.chatToolsPreferResponsesAPI(
        CreateChatCompletionSettings(
          Models.openai.gpt_6_astra,
          reasoning_effort = Some(ReasoningEffort.none)
        ),
        Seq(weather)
      ) shouldBe true
      ChatCompletionSettingsConversions.chatToolsPreferResponsesAPI(
        CreateChatCompletionSettings(Models.openai.gpt_6_luna),
        Nil
      ) shouldBe false
      ChatCompletionSettingsConversions.chatToolsPreferResponsesAPI(
        CreateChatCompletionSettings(Models.openai.gpt_5_5),
        Seq(weather)
      ) shouldBe false
    }
  }

  "isOpenAIReasoningModel" should {

    "know OpenAI's reasoning models, also by a Bedrock id, but not gpt-5-search-api" in {
      Seq(
        Models.openai.gpt_6_luna,
        Models.openai.gpt_6_1_sol,
        Models.openai.gpt_5_4_mini,
        Models.openai.gpt_5_mini,
        Models.openai.o3,
        "us.openai.gpt-6.1-sol"
      ).foreach { model =>
        withClue(model) {
          ChatCompletionSettingsConversions.isOpenAIReasoningModel(model) shouldBe true
        }
      }

      Seq(
        Models.openai.gpt_4_1_mini,
        Models.openai.gpt_5_search_api,
        Models.openai.chat_latest,
        "openai/gpt-5.4",
        "claude-haiku-5-5"
      ).foreach { model =>
        withClue(model) {
          ChatCompletionSettingsConversions.isOpenAIReasoningModel(model) shouldBe false
        }
      }
    }
  }

  "chatRequiresResponsesAPI" should {

    "take an OpenAI reasoning model asked for reasoning summaries, with or without tools" in {
      val summarized =
        CreateChatCompletionSettings(Models.openai.gpt_6_luna).setResponsesReasoningSummary()

      ChatCompletionSettingsConversions.chatRequiresResponsesAPI(summarized) shouldBe true
      ChatCompletionSettingsConversions.chatToolsPreferResponsesAPI(summarized, Nil) shouldBe
        true
      // with 'none', the chat completions API would serve the tools - not the summaries
      ChatCompletionSettingsConversions.chatToolsPreferResponsesAPI(
        summarized.copy(reasoning_effort = Some(ReasoningEffort.none)),
        Seq(weather)
      ) shouldBe true
      ChatCompletionSettingsConversions.chatRequiresResponsesAPI(
        CreateChatCompletionSettings("us.openai.gpt-6.1-sol").setResponsesReasoningSummary()
      ) shouldBe true
    }

    "leave the rest to the chat completions API" in {
      Seq(
        CreateChatCompletionSettings(Models.openai.gpt_6_luna),
        CreateChatCompletionSettings(Models.openai.gpt_6_luna)
          .setResponsesReasoningSummary(false),
        CreateChatCompletionSettings(Models.openai.gpt_4_1_mini)
          .setResponsesReasoningSummary(),
        CreateChatCompletionSettings(Models.openai.gpt_5_search_api)
          .setResponsesReasoningSummary()
      ).foreach { settings =>
        withClue(settings) {
          ChatCompletionSettingsConversions.chatRequiresResponsesAPI(settings) shouldBe false
        }
      }
    }
  }

  "toResponsesSettings" should {

    // settings mapping only - the underlying service is never called
    val adapter = OpenAIResponsesChatCompletionService(
      null.asInstanceOf[OpenAIResponsesService with CloseableService]
    )

    "drop temperature / top_p / top_logprobs and keep 'max' for GPT-6 Luna" in {
      val out = adapter.toResponsesSettings(
        CreateChatCompletionSettings(
          model = Models.openai.gpt_6_luna,
          temperature = Some(0.2),
          top_p = Some(0.5),
          top_logprobs = Some(2),
          reasoning_effort = Some(ReasoningEffort.max)
        ),
        None,
        Nil,
        None
      )

      out.temperature shouldBe None
      out.topP shouldBe None
      out.topLogprobs shouldBe None
      out.reasoning shouldBe Some(ReasoningConfig(effort = Some(ReasoningEffort.max)))
    }

    "downgrade 'minimal' for GPT-6 and 'none' for Astra, and keep sampling params elsewhere" in {
      adapter
        .toResponsesSettings(
          CreateChatCompletionSettings(
            Models.openai.gpt_6_sol,
            reasoning_effort = Some(ReasoningEffort.minimal)
          ),
          None,
          Nil,
          None
        )
        .reasoning shouldBe Some(ReasoningConfig(effort = Some(ReasoningEffort.low)))

      adapter
        .toResponsesSettings(
          CreateChatCompletionSettings(
            Models.openai.gpt_6_astra,
            reasoning_effort = Some(ReasoningEffort.none)
          ),
          None,
          Nil,
          None
        )
        .reasoning shouldBe Some(ReasoningConfig(effort = Some(ReasoningEffort.low)))

      adapter
        .toResponsesSettings(
          CreateChatCompletionSettings(Models.openai.gpt_4_1, temperature = Some(0.2)),
          None,
          Nil,
          None
        )
        .temperature shouldBe Some(0.2)
    }

    "send verbosity as text.verbosity, next to a JSON schema or alone" in {
      val schema = JsonSchemaDef(
        "answer",
        strict = true,
        Left(JsonSchema.Object(Seq("answer" -> JsonSchema.String()), Seq("answer")))
      )
      val withSchema = adapter.toResponsesSettings(
        CreateChatCompletionSettings(
          Models.openai.gpt_6_2_sol,
          verbosity = Some(Verbosity.low),
          response_format_type = Some(ChatCompletionResponseFormatType.json_schema),
          jsonSchema = Some(schema)
        ),
        None,
        Nil,
        None
      )
      withSchema.text.flatMap(_.verbosity) shouldBe Some(Verbosity.low)
      withSchema.text.map(_.format.`type`) shouldBe Some("json_schema")

      adapter
        .toResponsesSettings(
          CreateChatCompletionSettings(
            Models.openai.gpt_6_2_astra,
            verbosity = Some(Verbosity.high)
          ),
          None,
          Nil,
          None
        )
        .text shouldBe Some(TextResponseConfig(ResponseFormat.Text, Some(Verbosity.high)))

      adapter
        .toResponsesSettings(
          CreateChatCompletionSettings(Models.openai.gpt_6_2_sol),
          None,
          Nil,
          None
        )
        .text shouldBe None

      // the o-series takes only 'medium' (live 2026-11-18: o3 'low' / 'high' are 400s on the
      // Responses API too) - another value is dropped, as on chat completions
      adapter
        .toResponsesSettings(
          CreateChatCompletionSettings(
            Models.openai.o3,
            verbosity = Some(Verbosity.low)
          ),
          None,
          Nil,
          None
        )
        .text shouldBe None
      adapter
        .toResponsesSettings(
          CreateChatCompletionSettings(
            Models.openai.o3,
            verbosity = Some(Verbosity.medium)
          ),
          None,
          Nil,
          None
        )
        .text shouldBe Some(TextResponseConfig(ResponseFormat.Text, Some(Verbosity.medium)))
    }
  }
}
