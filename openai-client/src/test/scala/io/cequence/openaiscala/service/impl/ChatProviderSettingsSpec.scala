package io.cequence.openaiscala.service.impl

import io.cequence.openaiscala.domain._
import io.cequence.openaiscala.domain.settings._
import io.cequence.openaiscala.service.ChatProviderSettings
import io.cequence.openaiscala.service.adapter.provider.{
  GeminiSettingsConversions,
  MuseSparkOpen
}
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.libs.json.{JsObject, JsValue, Json}

/**
 * The settings conversion each [[ChatProviderSettings]] preset carries, seen in the request
 * body it leads to - pinned to what the provider's live API accepts.
 */
class ChatProviderSettingsSpec extends AnyWordSpec with Matchers {

  private object maker extends ChatCompletionBodyMaker {
    def body(settings: CreateChatCompletionSettings): Map[String, JsValue] =
      createBodyParamsForChatCompletion(
        Seq(SystemMessage("s"), UserMessage("hi")),
        settings,
        stream = false
      ).collect { case (param, Some(json)) => param.toString -> json }.toMap
  }

  private def bodySent(
    provider: ProviderSettings,
    settings: CreateChatCompletionSettings
  ): Map[String, JsValue] =
    maker.body(provider.settingsConversion(settings))

  private def effortSent(
    provider: ProviderSettings,
    model: String,
    effort: ReasoningEffort
  ): Option[String] =
    bodySent(provider, CreateChatCompletionSettings(model, reasoning_effort = Some(effort)))
      .get("reasoning_effort")
      .map(_.as[String])

  "a provider without rules of its own" should {
    "send the settings as they are, and so should the generic service without a preset" in {
      effortSent(ChatProviderSettings.groq, "mistral-large-4", ReasoningEffort.none) shouldBe
        Some("none")
      maker
        .body(
          CreateChatCompletionSettings(
            "mistral-large-4",
            reasoning_effort = Some(ReasoningEffort.none)
          )
        )
        .get("reasoning_effort")
        .map(_.as[String]) shouldBe Some("none")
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
        effortSent(ChatProviderSettings.mistral, model, ReasoningEffort.none) shouldBe Some(
          "none"
        )
        effortSent(ChatProviderSettings.mistral, model, ReasoningEffort.minimal) shouldBe Some(
          "none"
        )
        Seq(
          ReasoningEffort.low,
          ReasoningEffort.medium,
          ReasoningEffort.xhigh,
          ReasoningEffort.max
        ).foreach(effort =>
          effortSent(ChatProviderSettings.mistral, model, effort) shouldBe Some("high")
        )
        effortSent(ChatProviderSettings.mistral, model, ReasoningEffort.high) shouldBe Some(
          "high"
        )
      }
    }

    "keep Large 4 within low / medium / high - it always reasons (since 2026-11)" in {
      Seq("mistral-large-4", "mistral-large-4-0", "mistral-large-latest").foreach { model =>
        effortSent(ChatProviderSettings.mistral, model, ReasoningEffort.none) shouldBe Some(
          "low"
        )
        effortSent(ChatProviderSettings.mistral, model, ReasoningEffort.minimal) shouldBe Some(
          "low"
        )
        effortSent(ChatProviderSettings.mistral, model, ReasoningEffort.low) shouldBe Some(
          "low"
        )
        effortSent(ChatProviderSettings.mistral, model, ReasoningEffort.medium) shouldBe Some(
          "medium"
        )
        effortSent(ChatProviderSettings.mistral, model, ReasoningEffort.high) shouldBe Some(
          "high"
        )
        effortSent(ChatProviderSettings.mistral, model, ReasoningEffort.xhigh) shouldBe Some(
          "high"
        )
        effortSent(ChatProviderSettings.mistral, model, ReasoningEffort.max) shouldBe Some(
          "high"
        )
      }
    }

    "keep GLM 5.3 within low / high / max - it cannot turn reasoning off" in {
      effortSent(
        ChatProviderSettings.mistral,
        "zai-glm-5-3",
        ReasoningEffort.none
      ) shouldBe Some("low")
      effortSent(
        ChatProviderSettings.mistral,
        "zai-glm-latest",
        ReasoningEffort.medium
      ) shouldBe Some("high")
      effortSent(
        ChatProviderSettings.mistral,
        "zai-glm-5",
        ReasoningEffort.xhigh
      ) shouldBe Some("max")
      effortSent(
        ChatProviderSettings.mistral,
        "zai-glm-5-3",
        ReasoningEffort.max
      ) shouldBe Some("max")
      // GLM 5.3 Flash (2026-10-29) the same
      effortSent(
        ChatProviderSettings.mistral,
        Models.mistral.mistral_zai_glm_5_3_flash,
        ReasoningEffort.none
      ) shouldBe
        Some("low")
      effortSent(
        ChatProviderSettings.mistral,
        Models.mistral.mistral_zai_glm_5_3_flash,
        ReasoningEffort.medium
      ) shouldBe
        Some("high")
      // GLM 5.2 takes every value
      effortSent(
        ChatProviderSettings.mistral,
        "zai-glm-5-2",
        ReasoningEffort.medium
      ) shouldBe Some("medium")
    }

    "keep GLM 5.4 and the glm-5-latest aliases within low / high / max too (live 2026-12-22)" in {
      Seq(Models.mistral.mistral_zai_glm_5_4, "glm-5-latest", "glm-5-latest-short").foreach {
        model =>
          Seq(
            ReasoningEffort.none -> "low",
            ReasoningEffort.minimal -> "low",
            ReasoningEffort.low -> "low",
            ReasoningEffort.medium -> "high",
            ReasoningEffort.high -> "high",
            ReasoningEffort.xhigh -> "max",
            ReasoningEffort.max -> "max"
          ).foreach { case (effort, sent) =>
            withClue(s"$model $effort: ") {
              effortSent(ChatProviderSettings.mistral, model, effort) shouldBe Some(sent)
            }
          }
      }
    }

    "keep Mistral 5 Flash / Nano within low / high / max, temperature 1, no logprobs" in {
      Seq(
        Models.mistral.mistral_5_flash,
        Models.mistral.mistral_5_0_flash,
        Models.mistral.mistral_5_nano,
        Models.mistral.mistral_5_0_nano
      ).foreach { model =>
        Seq(
          ReasoningEffort.none -> "low",
          ReasoningEffort.minimal -> "low",
          ReasoningEffort.low -> "low",
          ReasoningEffort.medium -> "high",
          ReasoningEffort.high -> "high",
          ReasoningEffort.xhigh -> "max",
          ReasoningEffort.max -> "max"
        ).foreach { case (effort, sent) =>
          effortSent(ChatProviderSettings.mistral, model, effort) shouldBe Some(sent)
        }
        val body = bodySent(
          ChatProviderSettings.mistral,
          CreateChatCompletionSettings(
            model,
            temperature = Some(0.2),
            logprobs = Some(true),
            top_logprobs = Some(2),
            stop = Seq("END"),
            n = Some(2)
          )
        )
        body.get("temperature").map(_.as[Double]) shouldBe Some(1.0)
        Seq("logprobs", "top_logprobs").foreach(key => body.get(key) shouldBe None)
        Seq("stop", "n").foreach(key => body.get(key) shouldBe defined)
      }
    }

    "keep the Mistral-hosted DeepSeek V4.1 Flash off minimal and medium" in {
      val deepSeek = Models.mistral.mistral_deepseek_v4_1_flash_1017
      effortSent(
        ChatProviderSettings.mistral,
        deepSeek,
        ReasoningEffort.minimal
      ) shouldBe Some("low")
      effortSent(ChatProviderSettings.mistral, deepSeek, ReasoningEffort.medium) shouldBe Some(
        "high"
      )
      Seq(
        ReasoningEffort.none,
        ReasoningEffort.low,
        ReasoningEffort.high,
        ReasoningEffort.xhigh,
        ReasoningEffort.max
      ).foreach(effort =>
        effortSent(ChatProviderSettings.mistral, deepSeek, effort) shouldBe Some(
          effort.toString
        )
      )
      // OpenRouter's id of the same model takes every value
      effortSent(
        ChatProviderSettings.openRouter,
        Models.openRouter.deepseek_v4_1_flash_1017,
        ReasoningEffort.medium
      ) shouldBe
        Some("medium")
    }

    "leave Large 3 alone - the API's 400 for any effort is clear" in {
      effortSent(
        ChatProviderSettings.mistral,
        "mistral-large-2512",
        ReasoningEffort.low
      ) shouldBe Some("low")
    }
  }

  "Meta's Muse models" should {

    def host(model: String) =
      if (model.startsWith("meta/")) ChatProviderSettings.openRouter
      else ChatProviderSettings.meta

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
        effortSent(host(model), model, ReasoningEffort.none) shouldBe Some("minimal")
        effortSent(host(model), model, ReasoningEffort.minimal) shouldBe Some("minimal")
        effortSent(host(model), model, ReasoningEffort.xhigh) shouldBe Some("xhigh")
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
      ).foreach(model =>
        effortSent(host(model), model, ReasoningEffort.max) shouldBe Some("max")
      )
      Seq("muse-spark-1.2", "muse-spark-1.2-contributor", "meta/muse-spark-1.1").foreach(
        model => effortSent(host(model), model, ReasoningEffort.max) shouldBe Some("xhigh")
      )
      // a newer version passes max on
      effortSent(
        ChatProviderSettings.meta,
        "muse-spark-1.4",
        ReasoningEffort.max
      ) shouldBe Some("max")
    }

    "drop the parameters Meta's API refuses - stop, logit_bias, logprobs, verbosity" in {
      Seq("muse-spark-1.3", "muse-ember-1.0", "muse-ember-1.1").foreach { model =>
        val body = bodySent(
          host(model),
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
      effortSent(
        ChatProviderSettings.togetherAI,
        "meta-models/Muse-Glimmer-30B",
        ReasoningEffort.none
      ) shouldBe Some("none")
      effortSent(
        ChatProviderSettings.openRouter,
        "meta/muse-glimmer-30b",
        ReasoningEffort.max
      ) shouldBe Some("max")
    }
  }

  "Meta's Muse Spark Open (open weights, each host its own reasoning_effort)" should {

    def withAll(
      provider: ProviderSettings,
      model: String
    ) =
      bodySent(
        provider,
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
      effortSent(
        ChatProviderSettings.fireworks,
        fireworks,
        ReasoningEffort.none
      ) shouldBe Some("minimal")
      effortSent(
        ChatProviderSettings.fireworks,
        fireworks,
        ReasoningEffort.minimal
      ) shouldBe Some("minimal")
      effortSent(ChatProviderSettings.fireworks, fireworks, ReasoningEffort.max) shouldBe Some(
        "max"
      )
      val body = withAll(ChatProviderSettings.fireworks, fireworks)
      body.get("verbosity") shouldBe None
      Seq("stop", "logit_bias", "logprobs").foreach(key => body.get(key) shouldBe defined)
    }

    "send minimal as low and max as xhigh to the model's chat template (Together), none kept" in {
      Seq("meta-models/Muse-Spark-Open-816B-A42B", "muse-spark-open").foreach { model =>
        effortSent(ChatProviderSettings.togetherAI, model, ReasoningEffort.none) shouldBe Some(
          "none"
        )
        effortSent(
          ChatProviderSettings.togetherAI,
          model,
          ReasoningEffort.minimal
        ) shouldBe Some("low")
        effortSent(ChatProviderSettings.togetherAI, model, ReasoningEffort.high) shouldBe Some(
          "high"
        )
        effortSent(ChatProviderSettings.togetherAI, model, ReasoningEffort.max) shouldBe Some(
          "xhigh"
        )
        val body = withAll(ChatProviderSettings.togetherAI, model)
        body.get("verbosity") shouldBe None
        Seq("stop", "logit_bias", "logprobs").foreach(key => body.get(key) shouldBe defined)
      }
    }

    "send only none as minimal through OpenRouter and Vercel - not the Meta Model API's Muse rules" in {
      val routed = "meta/muse-spark-open"
      Seq(ChatProviderSettings.openRouter, ChatProviderSettings.vercel).foreach { gateway =>
        // OpenRouter: 400 "Reasoning is mandatory for this endpoint and cannot be disabled."
        effortSent(gateway, routed, ReasoningEffort.none) shouldBe Some("minimal")
        effortSent(gateway, routed, ReasoningEffort.minimal) shouldBe Some("minimal")
        effortSent(gateway, routed, ReasoningEffort.max) shouldBe Some("max")
        val body = withAll(gateway, routed)
        Seq("stop", "logit_bias", "logprobs", "verbosity").foreach(key =>
          body.get(key) shouldBe defined
        )
      }
    }
  }

  "Amazon Ergo 1.0 on Bedrock (live 2026-12-02)" should {

    val bedrock = ChatProviderSettings.bedrock("us-east-1")

    "never send none or minimal - it always reasons, low is the lowest" in {
      Seq(
        bedrock -> Models.bedrock.global_amazon_ergo_1_0,
        bedrock -> Models.bedrock.us_amazon_ergo_1_0,
        ChatProviderSettings.openRouter -> Models.openRouter.amazon_ergo_1_0
      ).foreach { case (provider, ergo) =>
        withClue(ergo) {
          effortSent(provider, ergo, ReasoningEffort.none) shouldBe Some("low")
          effortSent(provider, ergo, ReasoningEffort.minimal) shouldBe Some("low")
          Seq(ReasoningEffort.low, ReasoningEffort.xhigh, ReasoningEffort.max).foreach(
            effort => effortSent(provider, ergo, effort) shouldBe Some(effort.toString)
          )
        }
      }
    }

    "drop temperature, top_p and the penalties - accepted at their defaults only" in {
      val body = bodySent(
        bedrock,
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
          effortSent(ChatProviderSettings.subq, savant, ReasoningEffort.none) shouldBe Some(
            "low"
          )
          Seq(ReasoningEffort.minimal, ReasoningEffort.high, ReasoningEffort.max).foreach(
            effort =>
              effortSent(ChatProviderSettings.subq, savant, effort) shouldBe Some(
                effort.toString
              )
          )
        }
      }
    }

    "send temperature 1 only, drop the logprobs family, keep the rest" in {
      val body = bodySent(
        ChatProviderSettings.subq,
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

      bodySent(
        ChatProviderSettings.subq,
        CreateChatCompletionSettings(Models.subq.subq_savant_1_4, temperature = Some(1))
      ).get("temperature") shouldBe defined
    }
  }

  "MiniMax's direct API (per MiniMax's docs)" should {

    "never send none or minimal to MiniMax-M3.1-Flash - it always thinks, low is the lowest" in {
      val flash = Models.minimax.minimax_m3_1_flash
      effortSent(ChatProviderSettings.minimax, flash, ReasoningEffort.none) shouldBe Some(
        "low"
      )
      effortSent(ChatProviderSettings.minimax, flash, ReasoningEffort.minimal) shouldBe Some(
        "low"
      )
      Seq(
        ReasoningEffort.low,
        ReasoningEffort.medium,
        ReasoningEffort.high,
        ReasoningEffort.xhigh,
        ReasoningEffort.max
      ).foreach(effort =>
        effortSent(ChatProviderSettings.minimax, flash, effort) shouldBe Some(effort.toString)
      )
      // omitted = MiniMax's own default (max)
      bodySent(ChatProviderSettings.minimax, CreateChatCompletionSettings(flash))
        .get("reasoning_effort") shouldBe None
    }

    "drop service_tier on MiniMax-M3.1-Flash, which does not support it" in {
      val body = bodySent(
        ChatProviderSettings.minimax,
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
        bodySent(ChatProviderSettings.minimax, settings)
          .get(Param.extra_params.toString)
          .fold(Json.obj())(_.as[JsObject])

      val plain = extra(CreateChatCompletionSettings(m3))
      (plain \ "reasoning_split").as[Boolean] shouldBe true
      (plain \ "thinking").isDefined shouldBe false

      // none still thinks (live), only thinking.type = disabled stops it
      val none =
        CreateChatCompletionSettings(m3, reasoning_effort = Some(ReasoningEffort.none))
      bodySent(ChatProviderSettings.minimax, none).get("reasoning_effort") shouldBe None
      (extra(none) \ "thinking" \ "type").as[String] shouldBe "disabled"
      Seq(ReasoningEffort.low, ReasoningEffort.high, ReasoningEffort.max).foreach(effort =>
        effortSent(ChatProviderSettings.minimax, m3, effort) shouldBe Some(effort.toString)
      )

      // the caller's own choices win
      val own = CreateChatCompletionSettings(
        m3,
        reasoning_effort = Some(ReasoningEffort.none),
        extra_params = Map("reasoning_split" -> false, "thinking" -> Map("type" -> "adaptive"))
      )
      (extra(own) \ "reasoning_split").as[Boolean] shouldBe false
      (extra(own) \ "thinking" \ "type").as[String] shouldBe "adaptive"
      effortSent(ChatProviderSettings.minimax, m3, ReasoningEffort.none) shouldBe None
      bodySent(ChatProviderSettings.minimax, own)
        .get("reasoning_effort")
        .map(_.as[String]) shouldBe Some("none")

      bodySent(
        ChatProviderSettings.minimax,
        CreateChatCompletionSettings(m3, service_tier = Some(ServiceTier.priority))
      ).get("service_tier").map(_.as[String]) shouldBe Some("priority")
      // Flash is not M3, though its id starts with it
      (extra(CreateChatCompletionSettings(Models.minimax.minimax_m3_1_flash)) \
        "reasoning_split").isDefined shouldBe false
    }

    "drop stop and logprobs, which MiniMax accepts and ignores" in {
      Seq(Models.minimax.minimax_m3_1_flash, Models.minimax.minimax_m3).foreach { model =>
        val body = bodySent(
          ChatProviderSettings.minimax,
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

    "send MiniMax-M4's none as minimal, on the China endpoint too" in {
      val m4 = Models.minimax.minimax_m4
      Seq(ChatProviderSettings.minimax, ChatProviderSettings.minimaxChina).foreach {
        provider =>
          effortSent(provider, m4, ReasoningEffort.none) shouldBe Some("minimal")
          Seq(ReasoningEffort.minimal, ReasoningEffort.low, ReasoningEffort.max).foreach(
            effort => effortSent(provider, m4, effort) shouldBe Some(effort.toString)
          )
      }
      val sent = bodySent(
        ChatProviderSettings.minimax,
        CreateChatCompletionSettings(
          m4,
          stop = Seq("5"),
          logprobs = Some(true),
          service_tier = Some(ServiceTier.priority)
        )
      )
      sent.get("stop") shouldBe None
      sent.get("logprobs") shouldBe None
      // unlike Flash it takes a service tier, unlike M3 it needs no reasoning_split
      sent.get("service_tier") shouldBe defined
      sent.get(Param.extra_params.toString) shouldBe None
    }
  }

  "MiniMax's models through OpenRouter and Vercel" should {

    val gateways = Seq(ChatProviderSettings.openRouter, ChatProviderSettings.vercel)

    "send none and minimal as low to the ones that always think, the rest as it is" in {
      for {
        gateway <- gateways
        model <- Seq(
          Models.openRouter.minimax_m4,
          "minimax/minimax-m3.1-flash",
          "minimax/minimax-m2.7"
        )
      } withClue(s"$model: ") {
        effortSent(gateway, model, ReasoningEffort.none) shouldBe Some("low")
        effortSent(gateway, model, ReasoningEffort.minimal) shouldBe Some("low")
        Seq(ReasoningEffort.low, ReasoningEffort.high, ReasoningEffort.max).foreach(effort =>
          effortSent(gateway, model, effort) shouldBe Some(effort.toString)
        )
        // other hosts serve the open weights there, so MiniMax's own drops do not apply
        val body = bodySent(
          gateway,
          CreateChatCompletionSettings(model, stop = Seq("5"), logprobs = Some(true))
        )
        Seq("stop", "logprobs").foreach(key => body.get(key) shouldBe defined)
      }
    }

    "leave M3 alone - its thinking can be turned off, and MiniMax's own parameters stay out" in {
      gateways.foreach { gateway =>
        val body = bodySent(
          gateway,
          CreateChatCompletionSettings(
            "minimax/minimax-m3",
            reasoning_effort = Some(ReasoningEffort.none)
          )
        )
        body.get("reasoning_effort").map(_.as[String]) shouldBe Some("none")
        body.get(Param.extra_params.toString) shouldBe None
      }
    }
  }

  "Gemini (Google's OpenAI-compatible endpoint, live 2026-11-04)" should {

    // OpenRouter's ids come with the maker's prefix
    def sent(
      model: String,
      presence: Option[Double] = None,
      frequency: Option[Double] = None,
      n: Option[Int] = None
    ): Map[String, JsValue] =
      bodySent(
        if (model.contains("/")) ChatProviderSettings.openRouter
        else ChatProviderSettings.gemini,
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
      GeminiSettingsConversions.isGemini("gemma-4-31b-it") shouldBe false
      GeminiSettingsConversions.isGemini("models/gemini-2.5-flash") shouldBe true
      // an id of slashes alone is no Gemini (the old split('/').last threw on it)
      GeminiSettingsConversions.isGemini("/") shouldBe false
      MuseSparkOpen.is("//") shouldBe false
      bodySent(ChatProviderSettings.openRouter, CreateChatCompletionSettings("/", n = Some(2)))
        .get("n")
        .map(_.as[Int]) shouldBe
        Some(2)
    }
  }
}
