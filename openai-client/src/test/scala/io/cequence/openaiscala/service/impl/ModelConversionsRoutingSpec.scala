package io.cequence.openaiscala.service.impl

import io.cequence.openaiscala.domain.Models

import io.cequence.openaiscala.domain.AssistantTool.FunctionTool
import io.cequence.openaiscala.domain.settings.{
  CreateChatCompletionSettings,
  ReasoningEffort,
  Verbosity
}
import io.cequence.openaiscala.domain.{JsonSchema, SystemMessage, UserMessage}
import io.cequence.openaiscala.service.adapter.ChatCompletionSettingsConversions
import io.cequence.openaiscala.service.adapter.ChatCompletionSettingsConversions._
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.libs.json.{JsValue, Json}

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
}
