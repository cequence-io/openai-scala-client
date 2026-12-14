package io.cequence.openaiscala.service.impl

import io.cequence.openaiscala.domain.Models

import io.cequence.openaiscala.domain.AssistantTool.FunctionTool
import io.cequence.openaiscala.domain.settings.{
  CreateChatCompletionSettings,
  ReasoningEffort,
  ServiceTier,
  Verbosity
}
import io.cequence.openaiscala.domain.{JsonSchema, SystemMessage, UserMessage}
import io.cequence.openaiscala.service.adapter.ChatCompletionSettingsConversions
import io.cequence.openaiscala.service.adapter.ChatCompletionSettingsConversions._
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.libs.json.{JsObject, JsValue, Json}

/**
 * The per-model routing and conversions of `ChatCompletionBodyMaker`, pinned to what the live
 * chat completions API accepts (every rule below was measured 2026-09-26 with
 * `examples/OpenAIConversionsAudit` and raw probes).
 */
class ModelConversionsRoutingSpec extends AnyWordSpec with Matchers {

  private object maker extends ChatCompletionBodyMaker {
    def body(settings: CreateChatCompletionSettings): Map[String, JsValue] =
      createBodyParamsForChatCompletion(
        Seq(SystemMessage("s"), UserMessage("hi")),
        settings,
        stream = false
      ).collect { case (param, Some(json)) => param.toString -> json }.toMap

    def tools(settings: CreateChatCompletionSettings): CreateChatCompletionSettings =
      settingsForChatToolCompletion(settings)
  }

  private def effortSent(
    model: String,
    effort: ReasoningEffort
  ): Option[String] =
    maker
      .body(CreateChatCompletionSettings(model, reasoning_effort = Some(effort)))
      .get("reasoning_effort")
      .map(_.as[String])

  private val weather = FunctionTool(
    name = "get_weather",
    parameters = JsonSchema.Object(properties = Nil)
  )

  "gpt5Minor" should {

    "parse the minor version, with or without a Bedrock prefix" in {
      gpt5Minor("gpt-5") shouldBe Some(0)
      gpt5Minor("gpt-5-mini") shouldBe Some(0)
      gpt5Minor("gpt-5-2025-08-07") shouldBe Some(0)
      gpt5Minor("gpt-5.1") shouldBe Some(1)
      gpt5Minor("gpt-5.4-mini-2026-03-17") shouldBe Some(4)
      gpt5Minor("global.openai.gpt-5.6-luna") shouldBe Some(6)
    }

    "not mistake gpt-5.10 for gpt-5.1, and ignore other families" in {
      gpt5Minor("gpt-5.10") shouldBe Some(10)
      gpt5Minor("gpt-5.4.1-mini") shouldBe Some(4)
      gpt5Minor("gpt-5.6.2") shouldBe Some(6)
      gpt5Minor("gpt-5.12-mini") shouldBe Some(12)
      gpt5Minor("gpt-50") shouldBe None
      gpt5Minor("gpt-5o") shouldBe Some(0)
      gpt5Minor("gpt-6-luna") shouldBe None
      gpt5Minor("gpt-4.1") shouldBe None
    }
  }

  "isOSeries / isO1PreviewOrMini" should {

    "cover the o-series by pattern, incl. ids the old static set missed" in {
      Seq(
        "o1",
        "o1-pro",
        "o3",
        "o3-mini",
        "o3-pro",
        "o3-2025-04-16",
        "o4-mini",
        "us.openai.o3"
      ).foreach(model => withClue(model)(isOSeries(model) shouldBe true))
    }

    "exclude the retired o1-preview / o1-mini and anything else starting with o" in {
      Seq("o1-preview", "o1-mini-2024-09-12", "omni-moderation-latest", "o5", "gpt-4o")
        .foreach(model => withClue(model)(isOSeries(model) shouldBe false))
      isO1PreviewOrMini("o1-mini") shouldBe true
    }
  }

  "reasoning_effort" should {

    "be mapped onto what each family accepts" in {
      // gpt-5 / -mini / -nano: minimal, low, medium, high
      effortSent("gpt-5-mini", ReasoningEffort.none) shouldBe Some("minimal")
      effortSent("gpt-5", ReasoningEffort.xhigh) shouldBe Some("high")
      effortSent("gpt-5-nano", ReasoningEffort.max) shouldBe Some("high")
      effortSent("gpt-5", ReasoningEffort.minimal) shouldBe Some("minimal")
      // 5.1: none, low, medium, high
      effortSent(Models.openai.gpt_5_1, ReasoningEffort.minimal) shouldBe Some("low")
      effortSent(Models.openai.gpt_5_1, ReasoningEffort.xhigh) shouldBe Some("high")
      effortSent(Models.openai.gpt_5_1, ReasoningEffort.max) shouldBe Some("high")
      effortSent(Models.openai.gpt_5_1, ReasoningEffort.none) shouldBe Some("none")
      // 5.2 / 5.4 / 5.5: none .. xhigh
      Seq(Models.openai.gpt_5_2, Models.openai.gpt_5_4_mini, Models.openai.gpt_5_5).foreach {
        model =>
          withClue(model) {
            effortSent(model, ReasoningEffort.minimal) shouldBe Some("low")
            effortSent(model, ReasoningEffort.max) shouldBe Some("xhigh")
            effortSent(model, ReasoningEffort.xhigh) shouldBe Some("xhigh")
            effortSent(model, ReasoningEffort.none) shouldBe Some("none")
          }
      }
      // o-series: low .. xhigh
      Seq("o1", "o3", "o3-mini", "o4-mini").foreach { model =>
        withClue(model) {
          effortSent(model, ReasoningEffort.none) shouldBe Some("low")
          effortSent(model, ReasoningEffort.minimal) shouldBe Some("low")
          effortSent(model, ReasoningEffort.max) shouldBe Some("xhigh")
          effortSent(model, ReasoningEffort.xhigh) shouldBe Some("xhigh")
        }
      }
    }

    "give GPT-6.1+ Sol and 6.2 Astra (also on Bedrock) the Astra rules, not Sol's" in {
      Seq(
        Models.openai.gpt_6_1_sol,
        "global." + Models.bedrock.gpt_6_1_sol,
        Models.openai.gpt_6_2_sol,
        Models.openai.gpt_6_2_astra,
        "us." + Models.bedrock.gpt_6_2_sol,
        "global." + Models.bedrock.gpt_6_2_astra
      ).foreach { model =>
        withClue(model) {
          // measured 2026-09-29: low / medium / high / xhigh only on chat completions
          effortSent(model, ReasoningEffort.none) shouldBe Some("low")
          effortSent(model, ReasoningEffort.minimal) shouldBe Some("low")
          effortSent(model, ReasoningEffort.max) shouldBe Some("xhigh")
          effortSent(model, ReasoningEffort.xhigh) shouldBe Some("xhigh")

          val body = maker.body(
            CreateChatCompletionSettings(
              model,
              max_tokens = Some(100),
              temperature = Some(0.2),
              top_p = Some(0.5),
              logprobs = Some(true)
            )
          )
          body.get("max_tokens") shouldBe None
          // sent through extra_params, flattened into the body by the transport
          (body(Param.extra_params.toString) \ "max_completion_tokens").as[Int] shouldBe 100
          body("temperature") shouldBe Json.toJson(1d)
          body.get("logprobs") shouldBe None
        }
      }
      // GPT-6 Sol itself keeps 'none'
      effortSent(Models.openai.gpt_6_sol, ReasoningEffort.none) shouldBe Some("none")
    }

    "leave n out for GPT-6.2 (even n = 1; also on Bedrock), keep it for 6.1 and older" in {
      // live 2026-11-18: "Unsupported parameter: 'n' is not supported with this model. Omit 'n'
      // from the request." on 6.2 Sol and Astra, for n = 1 too; 6.1 Sol / Terra, 6 Astra / Sol /
      // Luna accept n = 1 and 2
      Seq(
        Models.openai.gpt_6_2_sol,
        Models.openai.gpt_6_2_astra,
        "us." + Models.bedrock.gpt_6_2_sol,
        "gpt-6.2-luna"
      ).foreach { model =>
        withClue(model) {
          Seq(1, 3).foreach { n =>
            maker.body(CreateChatCompletionSettings(model, n = Some(n))).get("n") shouldBe None
          }
        }
      }
      Seq(
        Models.openai.gpt_6_1_sol,
        Models.openai.gpt_6_1_terra,
        Models.openai.gpt_6_astra,
        Models.openai.gpt_6_luna
      ).foreach { model =>
        withClue(model) {
          maker.body(CreateChatCompletionSettings(model, n = Some(2))).get("n") shouldBe Some(
            Json.toJson(2)
          )
        }
      }
    }

    "give GPT-6.1 Terra (also on Bedrock) the GPT-6 Sol / Luna rules, not 6.1 Sol's" in {
      Seq(
        Models.openai.gpt_6_1_terra,
        "us." + Models.bedrock.gpt_6_1_terra,
        "global." + Models.bedrock.gpt_6_1_terra
      ).foreach { model =>
        withClue(model) {
          // measured 2026-10-29: none / low / medium / high / xhigh on chat completions
          effortSent(model, ReasoningEffort.none) shouldBe Some("none")
          effortSent(model, ReasoningEffort.minimal) shouldBe Some("low")
          effortSent(model, ReasoningEffort.max) shouldBe Some("xhigh")
          effortSent(model, ReasoningEffort.xhigh) shouldBe Some("xhigh")

          val body = maker.body(
            CreateChatCompletionSettings(
              model,
              max_tokens = Some(100),
              temperature = Some(0.2),
              top_p = Some(0.5),
              logprobs = Some(true),
              stop = Seq("xyz")
            )
          )
          body.get("max_tokens") shouldBe None
          (body(Param.extra_params.toString) \ "max_completion_tokens").as[Int] shouldBe 100
          // the default value, which it accepts (live 2026-10-29)
          body("temperature") shouldBe Json.toJson(1d)
          body("top_p") shouldBe Json.toJson(1d)
          body.get("logprobs") shouldBe None
          body.get("stop") shouldBe None

          // function tools on chat completions need 'none' - a full service sends any other
          // effort through the Responses API, a chat-only one forces 'none'
          chatToolsRequireResponsesAPI(model) shouldBe false
          chatToolsPreferResponsesAPI(
            CreateChatCompletionSettings(model, reasoning_effort = Some(ReasoningEffort.high)),
            Seq(weather)
          ) shouldBe true
          chatToolsPreferResponsesAPI(
            CreateChatCompletionSettings(model, reasoning_effort = Some(ReasoningEffort.none)),
            Seq(weather)
          ) shouldBe false
          maker.tools(CreateChatCompletionSettings(model)).reasoning_effort shouldBe Some(
            ReasoningEffort.none
          )
        }
      }
    }

    "give a future GPT-5 minor the newest (5.6) rules, not the oldest" in {
      effortSent("gpt-5.10", ReasoningEffort.none) shouldBe Some("none")
      effortSent("gpt-5.7-mini", ReasoningEffort.max) shouldBe Some("xhigh")
      maker.body(CreateChatCompletionSettings("gpt-5.7", temperature = Some(0.2)))(
        "temperature"
      ) shouldBe Json.toJson(1d)
    }
  }

  "sampling params" should {

    "be kept on 5.1 / 5.2 without reasoning (incl. 'none') and clamped with it" in {
      Seq(Models.openai.gpt_5_1, Models.openai.gpt_5_2).foreach { model =>
        withClue(model) {
          val plain = maker.body(
            CreateChatCompletionSettings(
              model,
              temperature = Some(0.2),
              presence_penalty = Some(0.5),
              frequency_penalty = Some(0.5)
            )
          )
          plain("presence_penalty") shouldBe Json.toJson(0.5)
          plain("frequency_penalty") shouldBe Json.toJson(0.5)
          plain("temperature") shouldBe Json.toJson(0.2)

          val none = maker.body(
            CreateChatCompletionSettings(
              model,
              presence_penalty = Some(0.5),
              reasoning_effort = Some(ReasoningEffort.none)
            )
          )
          none("presence_penalty") shouldBe Json.toJson(0.5)

          val reasoning = maker.body(
            CreateChatCompletionSettings(
              model,
              temperature = Some(0.2),
              presence_penalty = Some(0.5),
              reasoning_effort = Some(ReasoningEffort.low)
            )
          )
          reasoning("presence_penalty") shouldBe Json.toJson(0d)
          reasoning("temperature") shouldBe Json.toJson(1d)
        }
      }
    }

    "keep logprobs on GPT-5.4 without reasoning, except on the two snapshots that 403 it" in {
      def logprobsSent(
        model: String,
        effort: Option[ReasoningEffort]
      ) =
        maker
          .body(
            CreateChatCompletionSettings(
              model,
              logprobs = Some(true),
              reasoning_effort = effort
            )
          )
          .get("logprobs")

      Seq(
        Models.openai.gpt_5_4,
        Models.openai.gpt_5_4_mini,
        Models.openai.gpt_5_4_nano,
        "gpt-5.4-nano-2026-03-17"
      ).foreach { model =>
        withClue(model) {
          logprobsSent(model, None) shouldBe Some(Json.toJson(true))
          logprobsSent(model, Some(ReasoningEffort.none)) shouldBe Some(Json.toJson(true))
          logprobsSent(model, Some(ReasoningEffort.low)) shouldBe None
        }
      }
      Seq(
        "gpt-5.4-2026-03-05",
        "gpt-5.4-mini-2026-03-17",
        "openai.gpt-5.4-2026-03-05"
      ).foreach { model =>
        withClue(model)(logprobsSent(model, None) shouldBe None)
      }
    }

    "drop logprobs on the o-series (a 403 there)" in {
      maker
        .body(CreateChatCompletionSettings("o3", logprobs = Some(true)))
        .get("logprobs") shouldBe
        None
    }
  }

  "stop / logit_bias" should {

    // (stop sent, logit_bias sent) - measured 2026-09-30 on the chat completions API with and
    // without reasoning_effort ('none' included), Bedrock's OpenAI models for the ids below
    def sent(
      model: String,
      effort: Option[ReasoningEffort]
    ): (Boolean, Boolean) = {
      val body = maker.body(
        CreateChatCompletionSettings(
          model,
          stop = Seq("zzqq"),
          logit_bias = Map("1734" -> -100),
          reasoning_effort = effort
        )
      )
      (body.contains("stop"), body.contains("logit_bias"))
    }

    "be dropped on every GPT-5.x / GPT-6 model, chat-latest, the search model, o3 and o4-mini" in {
      Seq(
        "chat-latest",
        Models.openai.gpt_5,
        Models.openai.gpt_5_mini,
        Models.openai.gpt_5_nano,
        Models.openai.gpt_5_search_api,
        "gpt-5-search-api-2025-10-14",
        Models.openai.gpt_5_1,
        Models.openai.gpt_5_2,
        Models.openai.gpt_5_4,
        "gpt-5.4-2026-03-05",
        Models.openai.gpt_5_4_mini,
        Models.openai.gpt_5_4_nano,
        Models.openai.gpt_5_5,
        "gpt-5.6-luna",
        "gpt-5.6-terra",
        "gpt-5.6-sol",
        "gpt-6-luna",
        "gpt-6-sol",
        "gpt-6-astra",
        Models.openai.gpt_6_1_sol,
        "global.openai.gpt-6.1-sol",
        "global.openai.gpt-6-astra",
        "us.openai.gpt-5.6-sol",
        "o3",
        "o3-2025-04-16",
        "o4-mini"
      ).foreach { model =>
        withClue(model) {
          sent(model, None) shouldBe ((false, false))
          sent(model, Some(ReasoningEffort.none)) shouldBe ((false, false))
          sent(model, Some(ReasoningEffort.low)) shouldBe ((false, false))
        }
      }
    }

    "keep stop on o1 / o3-mini (logit_bias dropped) and both on the non-reasoning models" in {
      Seq("o1", "o1-2024-12-17", "o3-mini", "o3-mini-2025-01-31").foreach { model =>
        withClue(model) {
          sent(model, None) shouldBe ((true, false))
          sent(model, Some(ReasoningEffort.low)) shouldBe ((true, false))
        }
      }
      Seq(
        "gpt-3.5-turbo",
        "gpt-4",
        "gpt-4o",
        "gpt-4o-mini",
        "gpt-4.1",
        "gpt-4.1-nano"
      ).foreach { model =>
        withClue(model)(sent(model, None) shouldBe ((true, true)))
      }
    }
  }

  "gpt-5-search-api" should {

    "drop what it rejects even at the default values, and keep the rest" in {
      val body = maker.body(
        CreateChatCompletionSettings(
          Models.openai.gpt_5_search_api,
          max_tokens = Some(300),
          temperature = Some(1),
          top_p = Some(1),
          presence_penalty = Some(0.5),
          frequency_penalty = Some(0.5),
          logprobs = Some(true),
          reasoning_effort = Some(ReasoningEffort.low),
          verbosity = Some(Verbosity.low)
        )
      )

      body.keySet should contain noneOf (
        "temperature",
        "top_p",
        "presence_penalty",
        "frequency_penalty",
        "logprobs",
        "reasoning_effort",
        "verbosity"
      )
      body("model") shouldBe Json.toJson(Models.openai.gpt_5_search_api)
      // the dated snapshot too, and it is not treated as plain gpt-5
      maker
        .body(
          CreateChatCompletionSettings("gpt-5-search-api-2025-10-14", temperature = Some(1))
        )
        .get("temperature") shouldBe None
    }
  }

  "chatToolsUnsupported" should {

    "flag gpt-5-search-api (incl. its snapshot) and nothing else" in {
      chatToolsUnsupported(Models.openai.gpt_5_search_api) shouldBe true
      chatToolsUnsupported("gpt-5-search-api-2025-10-14") shouldBe true
      chatToolsUnsupported(Models.openai.gpt_5_4) shouldBe false
      chatToolsUnsupported("gpt-5") shouldBe false
    }
  }

  "function tools with reasoning" should {

    "drop an explicit effort on 5.4 / 5.5 for chat completions and prefer the Responses API" in {
      Seq(
        Models.openai.gpt_5_4,
        Models.openai.gpt_5_4_nano,
        Models.openai.gpt_5_5
      ).foreach { model =>
        withClue(model) {
          val low =
            CreateChatCompletionSettings(model, reasoning_effort = Some(ReasoningEffort.low))
          maker.tools(low).reasoning_effort shouldBe None
          chatToolsPreferResponsesAPI(low, Seq(weather)) shouldBe true

          // no effort or 'none' works on chat completions - no detour
          val none = low.copy(reasoning_effort = Some(ReasoningEffort.none))
          maker.tools(none).reasoning_effort shouldBe Some(ReasoningEffort.none)
          chatToolsPreferResponsesAPI(none, Seq(weather)) shouldBe false
          chatToolsPreferResponsesAPI(
            low.copy(reasoning_effort = None),
            Seq(weather)
          ) shouldBe false
        }
      }
    }

    "route GPT-6.1 Sol function tools to the Responses API even with 'none'" in {
      Seq(ReasoningEffort.none, ReasoningEffort.high).foreach { effort =>
        chatToolsPreferResponsesAPI(
          CreateChatCompletionSettings(
            Models.openai.gpt_6_1_sol,
            reasoning_effort = Some(effort)
          ),
          Seq(weather)
        ) shouldBe true
      }
      chatToolsPreferResponsesAPI(
        CreateChatCompletionSettings(Models.openai.gpt_6_1_sol),
        Nil
      ) shouldBe false
    }

    "leave older models alone and keep the 5.6+ / GPT-6 rules" in {
      val gpt52 =
        CreateChatCompletionSettings(
          Models.openai.gpt_5_2,
          reasoning_effort = Some(ReasoningEffort.low)
        )
      maker.tools(gpt52) shouldBe gpt52
      chatToolsPreferResponsesAPI(gpt52, Seq(weather)) shouldBe false

      val future =
        CreateChatCompletionSettings("gpt-5.8", reasoning_effort = Some(ReasoningEffort.low))
      maker.tools(future).reasoning_effort shouldBe Some(ReasoningEffort.none)
      ChatCompletionSettingsConversions.chatToolsForceNoReasoning("gpt-5.8") shouldBe true
    }
  }

  "Mistral's reasoning models" should {

    "take reasoning_effort as a switch - none or high (Medium 3.5, Small 4)" in {
      Seq(
        "mistral-medium-3.5",
        "mistral-medium-latest",
        "magistral-small-latest",
        "mistral-small-2603"
      ).foreach { model =>
        effortSent(model, ReasoningEffort.none) shouldBe Some("none")
        effortSent(model, ReasoningEffort.minimal) shouldBe Some("none")
        Seq(
          ReasoningEffort.low,
          ReasoningEffort.medium,
          ReasoningEffort.xhigh,
          ReasoningEffort.max
        ).foreach(effort => effortSent(model, effort) shouldBe Some("high"))
        effortSent(model, ReasoningEffort.high) shouldBe Some("high")
      }
    }

    "keep Large 4 within low / medium / high - it always reasons (since 2026-11)" in {
      Seq("mistral-large-4", "mistral-large-4-0").foreach { model =>
        effortSent(model, ReasoningEffort.none) shouldBe Some("low")
        effortSent(model, ReasoningEffort.minimal) shouldBe Some("low")
        effortSent(model, ReasoningEffort.low) shouldBe Some("low")
        effortSent(model, ReasoningEffort.medium) shouldBe Some("medium")
        effortSent(model, ReasoningEffort.high) shouldBe Some("high")
        effortSent(model, ReasoningEffort.xhigh) shouldBe Some("high")
        effortSent(model, ReasoningEffort.max) shouldBe Some("high")
      }
    }

    "keep GLM 5.3 within low / high / max - it cannot turn reasoning off" in {
      effortSent("zai-glm-5-3", ReasoningEffort.none) shouldBe Some("low")
      effortSent("zai-glm-latest", ReasoningEffort.medium) shouldBe Some("high")
      effortSent("zai-glm-5", ReasoningEffort.xhigh) shouldBe Some("max")
      effortSent("zai-glm-5-3", ReasoningEffort.max) shouldBe Some("max")
      // GLM 5.3 Flash (2026-10-29) the same
      effortSent(Models.mistral.mistral_zai_glm_5_3_flash, ReasoningEffort.none) shouldBe
        Some("low")
      effortSent(Models.mistral.mistral_zai_glm_5_3_flash, ReasoningEffort.medium) shouldBe
        Some("high")
      // GLM 5.2 takes every value
      effortSent("zai-glm-5-2", ReasoningEffort.medium) shouldBe Some("medium")
    }

    "keep the Mistral-hosted DeepSeek V4.1 Flash off minimal and medium" in {
      val deepSeek = Models.mistral.mistral_deepseek_v4_1_flash_1017
      effortSent(deepSeek, ReasoningEffort.minimal) shouldBe Some("low")
      effortSent(deepSeek, ReasoningEffort.medium) shouldBe Some("high")
      Seq(
        ReasoningEffort.none,
        ReasoningEffort.low,
        ReasoningEffort.high,
        ReasoningEffort.xhigh,
        ReasoningEffort.max
      ).foreach(effort => effortSent(deepSeek, effort) shouldBe Some(effort.toString))
      // OpenRouter's id of the same model takes every value
      effortSent(
        Models.openRouter.deepseek_v4_1_flash_1017,
        ReasoningEffort.medium
      ) shouldBe
        Some("medium")
    }

    "leave Large 3 alone - the API's 400 for any effort is clear" in {
      effortSent("mistral-large-2512", ReasoningEffort.low) shouldBe Some("low")
    }
  }

  "Meta's Muse models" should {

    "never send none - they always reason, minimal is the lowest" in {
      Seq(
        "muse-wonder-1.0",
        "muse-spark-1.3",
        "muse-ember-1.0",
        "muse-ember-1.1",
        "meta/muse-wonder",
        "meta/muse-ember",
        "meta/muse-spark-1.1"
      ).foreach { model =>
        effortSent(model, ReasoningEffort.none) shouldBe Some("minimal")
        effortSent(model, ReasoningEffort.minimal) shouldBe Some("minimal")
        effortSent(model, ReasoningEffort.xhigh) shouldBe Some("xhigh")
      }
    }

    "keep max on Muse Wonder and Muse Spark 1.3 (its Contributor variant too) only" in {
      Seq(
        "muse-wonder-1.0",
        "meta/muse-wonder",
        "muse-spark-1.3",
        "meta/muse-spark-1.3",
        "muse-spark-1.3-contributor",
        "meta/muse-spark-1.3-contributor",
        "muse-ember-1.0",
        "muse-ember-1.1",
        "meta/muse-ember"
      ).foreach(model => effortSent(model, ReasoningEffort.max) shouldBe Some("max"))
      Seq("muse-spark-1.2", "muse-spark-1.2-contributor", "meta/muse-spark-1.1").foreach(
        model => effortSent(model, ReasoningEffort.max) shouldBe Some("xhigh")
      )
      // a newer version passes max on
      effortSent("muse-spark-1.4", ReasoningEffort.max) shouldBe Some("max")
    }

    "drop the parameters Meta's API refuses - stop, logit_bias, logprobs, verbosity" in {
      Seq("muse-spark-1.3", "muse-ember-1.0", "muse-ember-1.1").foreach { model =>
        val body = maker.body(
          CreateChatCompletionSettings(
            model,
            stop = Seq("\n"),
            logit_bias = Map("16" -> 5),
            logprobs = Some(true),
            top_logprobs = Some(2),
            verbosity = Some(Verbosity.low),
            temperature = Some(0.2)
          )
        )
        Seq("stop", "logit_bias", "logprobs", "top_logprobs", "verbosity").foreach(key =>
          body.get(key) shouldBe None
        )
        // the sampling parameters it takes stay
        body.get("temperature").map(_.as[Double]) shouldBe Some(0.2)
      }
    }

    "leave the open-weight Muse Glimmer alone" in {
      effortSent("meta-models/Muse-Glimmer-30B", ReasoningEffort.none) shouldBe Some("none")
      effortSent("meta/muse-glimmer-30b", ReasoningEffort.max) shouldBe Some("max")
    }
  }

  "Meta's Muse Spark Open (open weights, each host its own reasoning_effort)" should {

    def withAll(model: String) =
      maker.body(
        CreateChatCompletionSettings(
          model,
          stop = Seq("\n"),
          logit_bias = Map("16" -> 5),
          logprobs = Some(true),
          verbosity = Some(Verbosity.low)
        )
      )

    "send none as minimal on Fireworks, which takes minimal..max, and drop verbosity" in {
      val fireworks = "accounts/fireworks/models/muse-spark-open"
      effortSent(fireworks, ReasoningEffort.none) shouldBe Some("minimal")
      effortSent(fireworks, ReasoningEffort.minimal) shouldBe Some("minimal")
      effortSent(fireworks, ReasoningEffort.max) shouldBe Some("max")
      val body = withAll(fireworks)
      body.get("verbosity") shouldBe None
      Seq("stop", "logit_bias", "logprobs").foreach(key => body.get(key) shouldBe defined)
    }

    "send minimal as low and max as xhigh to the model's chat template (Together), none kept" in {
      Seq("meta-models/Muse-Spark-Open-816B-A42B", "muse-spark-open").foreach { model =>
        effortSent(model, ReasoningEffort.none) shouldBe Some("none")
        effortSent(model, ReasoningEffort.minimal) shouldBe Some("low")
        effortSent(model, ReasoningEffort.high) shouldBe Some("high")
        effortSent(model, ReasoningEffort.max) shouldBe Some("xhigh")
        val body = withAll(model)
        body.get("verbosity") shouldBe None
        Seq("stop", "logit_bias", "logprobs").foreach(key => body.get(key) shouldBe defined)
      }
    }

    "send only none as minimal through OpenRouter and Vercel - not the Meta Model API's Muse rules" in {
      val routed = "meta/muse-spark-open"
      // OpenRouter: 400 "Reasoning is mandatory for this endpoint and cannot be disabled."
      effortSent(routed, ReasoningEffort.none) shouldBe Some("minimal")
      effortSent(routed, ReasoningEffort.minimal) shouldBe Some("minimal")
      effortSent(routed, ReasoningEffort.max) shouldBe Some("max")
      val body = withAll(routed)
      Seq("stop", "logit_bias", "logprobs", "verbosity").foreach(key =>
        body.get(key) shouldBe defined
      )
    }
  }

  "Amazon Ergo 1.0 on Bedrock (live 2026-12-02)" should {

    "never send none or minimal - it always reasons, low is the lowest" in {
      Seq(
        Models.bedrock.global_amazon_ergo_1_0,
        Models.bedrock.us_amazon_ergo_1_0,
        Models.openRouter.amazon_ergo_1_0
      ).foreach { ergo =>
        withClue(ergo) {
          effortSent(ergo, ReasoningEffort.none) shouldBe Some("low")
          effortSent(ergo, ReasoningEffort.minimal) shouldBe Some("low")
          Seq(ReasoningEffort.low, ReasoningEffort.xhigh, ReasoningEffort.max).foreach(
            effort => effortSent(ergo, effort) shouldBe Some(effort.toString)
          )
        }
      }
    }

    "drop temperature, top_p and the penalties - accepted at their defaults only" in {
      val body = maker.body(
        CreateChatCompletionSettings(
          Models.bedrock.global_amazon_ergo_1_0,
          temperature = Some(0.2),
          top_p = Some(0.5),
          presence_penalty = Some(0.5),
          frequency_penalty = Some(0.5),
          seed = Some(1)
        )
      )
      Seq("temperature", "top_p", "presence_penalty", "frequency_penalty").foreach(field =>
        withClue(field)(body.get(field) shouldBe None)
      )
      body.get("seed").map(_.toString) shouldBe Some("1")
    }
  }

  "SubQ Savant on SubQ's API (live 2026-12-02)" should {

    "never send none - it always reasons, low is the lowest" in {
      Seq(Models.subq.subq_savant_1_4, Models.subq.subq_savant_latest).foreach { savant =>
        withClue(savant) {
          effortSent(savant, ReasoningEffort.none) shouldBe Some("low")
          Seq(ReasoningEffort.minimal, ReasoningEffort.high, ReasoningEffort.max).foreach(
            effort => effortSent(savant, effort) shouldBe Some(effort.toString)
          )
        }
      }
    }

    "send temperature 1 only, drop the logprobs family, keep the rest" in {
      val body = maker.body(
        CreateChatCompletionSettings(
          Models.subq.subq_savant_1_4,
          temperature = Some(0.2),
          logprobs = Some(true),
          top_logprobs = Some(2),
          logit_bias = Map("16" -> 5),
          top_p = Some(0.5),
          n = Some(2),
          stop = Seq("zzz"),
          seed = Some(7)
        )
      )
      Seq("logprobs", "top_logprobs", "logit_bias").foreach(field =>
        withClue(field)(body.get(field) shouldBe None)
      )
      body.get("temperature").map(_.as[Double]) shouldBe Some(1)
      Seq("top_p", "n", "stop", "seed").foreach(field =>
        withClue(field)(body.get(field) shouldBe defined)
      )

      maker
        .body(CreateChatCompletionSettings(Models.subq.subq_savant_1_4, temperature = Some(1)))
        .get("temperature") shouldBe defined
    }
  }

  "the GPT-6 healthcare variants (live 2026-12-02)" should {

    "follow their base models' rules - routed by tier and minor" in {
      Seq(
        Models.openai.gpt_6_astra_healthcare,
        Models.openai.gpt_6_1_sol_healthcare,
        Models.openai.gpt_6_2_astra_healthcare,
        Models.openai.gpt_6_2_sol_healthcare
      ).foreach { model =>
        withClue(model) {
          // reasoning always on: none is a 400 there; temperature 1 only
          effortSent(model, ReasoningEffort.none) shouldBe Some("low")
          maker
            .body(CreateChatCompletionSettings(model, temperature = Some(0.2)))
            .get("temperature")
            .map(_.as[Double]) shouldBe Some(1)
        }
      }
      // GPT-6.2 refuses n even at 1
      Seq(Models.openai.gpt_6_2_astra_healthcare, Models.openai.gpt_6_2_sol_healthcare)
        .foreach(model =>
          withClue(model)(
            maker.body(CreateChatCompletionSettings(model, n = Some(1))).get("n") shouldBe None
          )
        )
    }
  }

  "MiniMax's direct API (per MiniMax's docs)" should {

    "never send none or minimal to MiniMax-M3.1-Flash - it always thinks, low is the lowest" in {
      val flash = Models.minimax.minimax_m3_1_flash
      effortSent(flash, ReasoningEffort.none) shouldBe Some("low")
      effortSent(flash, ReasoningEffort.minimal) shouldBe Some("low")
      Seq(
        ReasoningEffort.low,
        ReasoningEffort.medium,
        ReasoningEffort.high,
        ReasoningEffort.xhigh,
        ReasoningEffort.max
      ).foreach(effort => effortSent(flash, effort) shouldBe Some(effort.toString))
      // omitted = MiniMax's own default (max)
      maker.body(CreateChatCompletionSettings(flash)).get("reasoning_effort") shouldBe None
    }

    "drop service_tier on MiniMax-M3.1-Flash, which does not support it" in {
      val body = maker.body(
        CreateChatCompletionSettings(
          Models.minimax.minimax_m3_1_flash,
          service_tier = Some(ServiceTier.priority)
        )
      )
      body.get("service_tier") shouldBe None
    }

    "split MiniMax-M3's thinking out of the content and send none as thinking disabled" in {
      val m3 = Models.minimax.minimax_m3
      def extra(settings: CreateChatCompletionSettings): JsObject =
        maker.body(settings).get(Param.extra_params.toString).fold(Json.obj())(_.as[JsObject])

      val plain = extra(CreateChatCompletionSettings(m3))
      (plain \ "reasoning_split").as[Boolean] shouldBe true
      (plain \ "thinking").isDefined shouldBe false

      // none still thinks (live), only thinking.type = disabled stops it
      val none =
        CreateChatCompletionSettings(m3, reasoning_effort = Some(ReasoningEffort.none))
      maker.body(none).get("reasoning_effort") shouldBe None
      (extra(none) \ "thinking" \ "type").as[String] shouldBe "disabled"
      Seq(ReasoningEffort.low, ReasoningEffort.high, ReasoningEffort.max).foreach(effort =>
        effortSent(m3, effort) shouldBe Some(effort.toString)
      )

      // the caller's own choices win
      val own = CreateChatCompletionSettings(
        m3,
        reasoning_effort = Some(ReasoningEffort.none),
        extra_params = Map("reasoning_split" -> false, "thinking" -> Map("type" -> "adaptive"))
      )
      (extra(own) \ "reasoning_split").as[Boolean] shouldBe false
      (extra(own) \ "thinking" \ "type").as[String] shouldBe "adaptive"
      effortSent(m3, ReasoningEffort.none) shouldBe None
      maker.body(own).get("reasoning_effort").map(_.as[String]) shouldBe Some("none")

      maker
        .body(CreateChatCompletionSettings(m3, service_tier = Some(ServiceTier.priority)))
        .get("service_tier")
        .map(_.as[String]) shouldBe Some("priority")
      // Flash is not M3, though its id starts with it
      (extra(CreateChatCompletionSettings(Models.minimax.minimax_m3_1_flash)) \
        "reasoning_split").isDefined shouldBe false
    }

    "drop stop and logprobs, which MiniMax accepts and ignores" in {
      Seq(Models.minimax.minimax_m3_1_flash, Models.minimax.minimax_m3).foreach { model =>
        val body = maker.body(
          CreateChatCompletionSettings(
            model,
            stop = Seq("5"),
            logprobs = Some(true),
            top_logprobs = Some(2),
            temperature = Some(0.5)
          )
        )
        Seq("stop", "logprobs", "top_logprobs").foreach(key => body.get(key) shouldBe None)
        body.get("temperature").map(_.as[Double]) shouldBe Some(0.5)
      }
    }
  }

  "Gemini (Google's OpenAI-compatible endpoint, live 2026-11-04)" should {

    def sent(
      model: String,
      presence: Option[Double] = None,
      frequency: Option[Double] = None,
      n: Option[Int] = None
    ): Map[String, JsValue] =
      maker.body(
        CreateChatCompletionSettings(
          model,
          presence_penalty = presence,
          frequency_penalty = frequency,
          n = n,
          temperature = Some(0.3)
        )
      )

    "drop both penalties on every Gemini - non-zero ones are 400s, frequency_penalty even 0" in {
      Seq(
        "gemini-2.5-flash",
        "gemini-3.8-flash",
        "gemini-flash-latest",
        "gemini-4-argon",
        "google/gemini-3.8-flash"
      ).foreach { model =>
        Seq(Some(0.5), Some(0d)).foreach { value =>
          val body = sent(model, presence = value, frequency = value)
          body.get("presence_penalty") shouldBe None
          body.get("frequency_penalty") shouldBe None
          body.get("temperature").map(_.as[Double]) shouldBe Some(0.3)
        }
      }
    }

    "keep several candidates on Gemini 2.x only" in {
      sent("gemini-2.5-flash", n = Some(2)).get("n").map(_.as[Int]) shouldBe
        Some(2)
      Seq("gemini-3.8-flash", "gemini-3.1-flash-lite", "gemini-flash-latest", "gemini-4-argon")
        .foreach(model => sent(model, n = Some(2)).get("n") shouldBe None)
      sent("gemini-3.8-flash", n = Some(1)).get("n").map(_.as[Int]) shouldBe Some(1)
    }

    "leave Gemma alone - other hosts serve it with penalties and n" in {
      val body =
        sent("gemma-4-31b-it", presence = Some(0.5), frequency = Some(0.5), n = Some(2))
      body.get("presence_penalty").map(_.as[Double]) shouldBe Some(0.5)
      body.get("frequency_penalty").map(_.as[Double]) shouldBe Some(0.5)
      body.get("n").map(_.as[Int]) shouldBe Some(2)
      isGemini("gemma-4-31b-it") shouldBe false
      isGemini("models/gemini-2.5-flash") shouldBe true
      // an id of slashes alone is no Gemini (the old split('/').last threw on it)
      isGemini("/") shouldBe false
      isMuseSparkOpen("//") shouldBe false
      maker
        .body(CreateChatCompletionSettings("/", n = Some(2)))
        .get("n")
        .map(_.as[Int]) shouldBe
        Some(2)
    }
  }
}
