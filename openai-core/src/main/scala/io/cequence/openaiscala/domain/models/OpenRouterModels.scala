// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * The ids on OpenRouter (`maker/model`): DeepSeek's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.deepseek]]`.openRouter`)
 * ([[io.cequence.openaiscala.domain.Models.openRouter]]).
 */
trait OpenRouterDeepSeekLlmModels {
  // DeepSeek-V4.1-Flash-1017 on OpenRouter (2026-10-17; 1M context, $0.15 / 1M input tokens):
  // live the same day every reasoning_effort (`none` turns reasoning off), strict json_schema
  // (enforced), tools, images, stop / logit_bias / verbosity; not linked - DeepSeek's own API
  // serves it as `deepseek-flash` (`deepseek-v4-1-flash-1017` is Mistral's spelling)
  val deepseek_v4_1_flash_1017: String =
    define("openRouter", Llm, "deepseek/deepseek-v4.1-flash-1017")

  // DeepSeek-V4.1-Flash-1214 (listed 2026-12-14; 1M context, $0.034 / $0.46 per 1M): not called
  // through OpenRouter (no credits) - the model itself was probed on Together
  // (`Models.together.deepseek_ai_deepseek_v4_1_flash_1214`)
  val deepseek_v4_1_flash_1214: String =
    define("openRouter", Llm, "deepseek/deepseek-v4.1-flash-1214")
}

/**
 * The ids on OpenRouter (`maker/model`): Meta's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.meta]]`.openRouter`)
 * ([[io.cequence.openaiscala.domain.Models.openRouter]]).
 */
trait OpenRouterMetaLlmModels {
  // Meta's Muse models on OpenRouter (`ChatProviderSettings.openRouter`; it gates them behind an 18+ age
  // confirmation in the account's settings - a 403 until then, 2026-10-13)
  val muse_wonder: String =
    define("openRouter", Llm, "meta/muse-wonder") // $4 / $20 per 1M tokens

  val muse_ember: String = define("openRouter", Llm, "meta/muse-ember")

  val muse_spark_1_3: String =
    define("openRouter", Llm, "meta/muse-spark-1.3", of = Some("muse-spark-1.3"))

  val muse_spark_1_3_contributor: String = define(
    "openRouter",
    Llm,
    "meta/muse-spark-1.3-contributor",
    of = Some("muse-spark-1.3-contributor")
  )

  val muse_spark_1_2: String =
    define("openRouter", Llm, "meta/muse-spark-1.2", of = Some("muse-spark-1.2"))

  val muse_spark_1_2_contributor: String = define(
    "openRouter",
    Llm,
    "meta/muse-spark-1.2-contributor",
    of = Some("muse-spark-1.2-contributor")
  )

  val muse_spark_1_1: String =
    define("openRouter", Llm, "meta/muse-spark-1.1", of = Some("muse-spark-1.1"))

  val muse_glimmer_30b: String = define("openRouter", Llm, "meta/muse-glimmer-30b")

  // Muse Spark Open (2026-10-15): Meta's open-weight Muse Spark - 816B total / 42B active
  // parameters, a 1,048,576-token context, text / image / video / audio in - on OpenRouter and
  // Vercel's AI Gateway (`meta/muse-spark-open`, $1.25 / $4.25 per 1M tokens), Together and
  // Fireworks (below), with its weights on Hugging Face; not on the Meta Model API. It always
  // reasons and returns the reasoning; its hosts take reasoning_effort differently
  // (each `ChatProviderSettings` preset adapts it, live 2026-10-15)
  val muse_spark_open: String = define("openRouter", Llm, "meta/muse-spark-open")
}

/**
 * The ids on OpenRouter (`maker/model`): Amazon's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.amazon]]`.openRouter`)
 * ([[io.cequence.openaiscala.domain.Models.openRouter]]).
 */
trait OpenRouterAmazonLlmModels {
  val amazon_ergo_1_0: String =
    define("openRouter", Llm, "amazon/ergo-1.0", of = Some("amazon.ergo-1.0"))
}

/**
 * The ids on OpenRouter (`maker/model`): MiniMax's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.minimax]]`.openRouter`)
 * ([[io.cequence.openaiscala.domain.Models.openRouter]]).
 */
trait OpenRouterMiniMaxLlmModels {
  // listed 2026-12-03; not called through OpenRouter (the test account has no credits) - the
  // model itself was probed on MiniMax's API (`Models.minimax.minimax_m4`)
  val minimax_m4: String =
    define("openRouter", Llm, "minimax/minimax-m4", of = Some("MiniMax-M4"))
}

/**
 * The ids on OpenRouter (`maker/model`): the LLMs of other makers
 * ([[io.cequence.openaiscala.domain.Models.openRouter]]).
 */
trait OpenRouterOtherLlmModels {
  // Tencent HY4 preview (2026-10) and HY3 - the same id on Novita and OpenRouter. Live 2026-10-13
  // through OpenRouter (served by Novita, SiliconFlow or Makora): HY4 preview reasons and calls
  // tools, but its json_schema output is flaky - runs of whitespace, once an empty field - while
  // JSON-object mode with the schema in the prompt answered 5 of 5, so it is left out of
  // `models-supporting-json-schema`; its text may end in a stray `</think:opensource>` tag
  val tencent_hy4_preview: String = define("openRouter", Llm, "tencent/hy4-preview")

  val tencent_hy3: String = define("openRouter", Llm, "tencent/hy3")

  // Listed 2026-11-30 .. 12-04, NOT called (the test account has no credits; Novita, which lists
  // the last two, had no balance either): Z.ai's GLM 5.4 (its first flagship with native vision,
  // 1M context, $1.40 / $4.40 per 1M), Alibaba's open-weight Qwen4 35B A3B (1M context, text /
  // image / video in, $0.024 / $0.144) and StepFun's Step 5 (600B MoE, 27B active, 1M context,
  // $1 / $2.70) - none in `models-supporting-json-schema` until verified
  val z_ai_glm_5_4: String = define("openRouter", Llm, "z-ai/glm-5.4")

  val qwen4_35b_a3b: String = define("openRouter", Llm, "qwen/qwen4-35b-a3b")

  val stepfun_step_5: String = define("openRouter", Llm, "stepfun/step-5")

  // SubQ Savant 1.5 on OpenRouter (listed 2026-12-21, $0.05 / $0.25 per 1M): not called (no
  // credits); `ChatProviderSettings.openRouter` applies SubQ's rules by the id's last segment
  val subquadratic_subq_savant_1_5: String =
    define("openRouter", Llm, "subquadratic/subq-savant-1.5", of = Some("subq-savant-1.5"))
}

/**
 * The ids on OpenRouter (`maker/model`): OpenAI's decision models (also
 * [[io.cequence.openaiscala.domain.Models.openai]]`.openRouter`)
 * ([[io.cequence.openaiscala.domain.Models.openRouter]]).
 */
trait OpenRouterOpenAIDecisionModels {
  // live 2026-10-09 through OpenRouter (the same questions as to Jev; see OpenRouterDecisionsSmokeTest)
  val gpt_6_luna_decisions: String = define(
    "openRouter",
    Decision,
    "openai/gpt-6-luna-decisions"
  ) // OpenAI's Decisions API model
}

/**
 * The ids on OpenRouter (`maker/model`): Google's decision models (also
 * [[io.cequence.openaiscala.domain.Models.google]]`.openRouter`)
 * ([[io.cequence.openaiscala.domain.Models.openRouter]]).
 */
trait OpenRouterGoogleDecisionModels {
  // listed 2026-11-06 .. 11-13: Google's Gemini Decision 1 (text, images, audio, video, files;
  // $0.10 / 1M), HeyGen's Decision 1 (text + image, 131k, $0.14 / 1M) and its Turbo (262k, $0.09 /
  // 1M), Parallel's paid Decisions Fast (the criteria form refused as by its free tier, above) -
  // not called (no OpenRouter credits) - and Perplexity's v1.3 deciders, free (live 2026-11-16:
  // both answered, as `...-v1.3-20261112`)
  val gemini_decision_1: String =
    define("openRouter", Decision, "google/gemini-decision-1", of = Some("gemini-decision-1"))
}

/**
 * The ids on OpenRouter (`maker/model`): Perplexity's decision models (also
 * [[io.cequence.openaiscala.domain.Models.perplexity]]`.openRouter`)
 * ([[io.cequence.openaiscala.domain.Models.openRouter]]).
 */
trait OpenRouterPerplexityDecisionModels {
  // listed 2026-10-07, not live-verified (no key)
  val pplx_decider_v1_1_27b: String = define(
    "openRouter",
    Decision,
    "perplexity/pplx-decider-v1.1-27b",
    of = Some("pplx-decider-v1.1-27b")
  )

  val pplx_decider_v1_27b: String = define(
    "openRouter",
    Decision,
    "perplexity/pplx-decider-v1-27b",
    of = Some("pplx-decider-v1-27b")
  )

  val pplx_decider_latest: String = define(
    "openRouter",
    Decision,
    "~perplexity/pplx-decider-latest",
    of = Some("pplx-decider-latest")
  )

  // listed and live 2026-10-16 through OpenRouter: Perplexity's v1.2 deciders (dated
  // `...-20261016` in the response) and the 4B Flash's rolling alias
  val pplx_decider_v1_2: String = define(
    "openRouter",
    Decision,
    "perplexity/pplx-decider-v1.2",
    of = Some("pplx-decider-v1.2")
  )

  val pplx_decider_flash_v1_2: String = define(
    "openRouter",
    Decision,
    "perplexity/pplx-decider-flash-v1.2",
    of = Some("pplx-decider-flash-v1.2")
  )

  val pplx_decider_flash_latest: String = define(
    "openRouter",
    Decision,
    "~perplexity/pplx-decider-flash-latest",
    of = Some("pplx-decider-flash-latest")
  )

  val pplx_decider_v1_3_free: String =
    define("openRouter", Decision, "perplexity/pplx-decider-v1.3:free")

  val pplx_decider_flash_v1_3_free: String =
    define("openRouter", Decision, "perplexity/pplx-decider-flash-v1.3:free")
}

/**
 * The ids on OpenRouter (`maker/model`): TypeSafe's decision models (also
 * [[io.cequence.openaiscala.domain.Models.typesafe]]`.openRouter`)
 * ([[io.cequence.openaiscala.domain.Models.openRouter]]).
 */
trait OpenRouterTypeSafeDecisionModels {
  // decision models on OpenRouter - TypeSafe's protocol at `POST
  // https://openrouter.ai/api/v1/systemone` (typesafe-client's
  // `DecisionProviderSettings.openRouter`), listed only by `GET
  // /api/v1/models?output_modalities=decisions` (live 2026-10-02; the Span-01 ones judge with
  // noul questions only, over a text state or a conversation trace)
  val jev_latest: String =
    define("openRouter", Decision, "~typesafe/jev-latest", of = Some("jev-latest"))

  val jev_1_13: String = define("openRouter", Decision, "typesafe/jev-1.13")

  // listed 2026-10-15 / 16, live 2026-10-16 through OpenRouter: TypeSafe's Jev 1.14 (OpenRouter's
  // `~typesafe/jev-latest` already resolves to it, while TypeSafe's own `jev-latest` stays 1.13
  // until ~2026-10-21; its images and boxes not checked there - OpenRouter dropped `assets` and
  // refused `box` on 2026-10-14), Liquid's d1-ultra and Respan's Span-02 (unlike Span-01 it takes
  // choice and score questions and object states)
  val jev_1_14: String = define("openRouter", Decision, "typesafe/jev-1.14")
}

/**
 * The ids on OpenRouter (`maker/model`): Liquid's decision models (also
 * [[io.cequence.openaiscala.domain.Models.liquid]]`.openRouter`)
 * ([[io.cequence.openaiscala.domain.Models.openRouter]]).
 */
trait OpenRouterLiquidDecisionModels {
  val liquid_d1: String = define("openRouter", Decision, "liquid/d1", of = Some("d1"))

  val liquid_d1_ultra: String =
    define("openRouter", Decision, "liquid/d1-ultra", of = Some("d1-ultra"))

  // listed 2026-10-21 / 27: Liquid's d1.1 and the rolling aliases of its d1 / d1-ultra families
  // (`~liquid/d1-latest` = d1.1), Baseten's Elephant-1 (9B, Qwen3.5-9B base, $0.035 / 1M) and
  // Mammoth-1 (27B, Qwen3.5-27B base, $0.10 / 1M; both text only, 16,384 tokens of context) and
  // NACE AI's Drex Max (Drex 2.0's successor, text + up to 4 images, 262k context, $0.06 / 1M)
  val liquid_d1_1: String = define("openRouter", Decision, "liquid/d1.1", of = Some("d1.1"))

  val liquid_d1_latest: String = define("openRouter", Decision, "~liquid/d1-latest")

  val liquid_d1_ultra_latest: String =
    define("openRouter", Decision, "~liquid/d1-ultra-latest")

  // listed 2026-11-16 .. 30 (OpenRouter's free LingDT answered 2026-12-02; the paid ones were not
  // called - no OpenRouter credits): Liquid's d1.2 / d1.2-ultra / d1.3-ultra, Microsoft-Decision-
  // 1.1 (reads images, up to 8 per call), Base Labs' Bison-1 (31B) and Groundhog-1 (26B / 4B
  // active, both open weights on Gemma 4), Ant Digital's LingDT Decision Fast (free)
  val liquid_d1_2: String = define("openRouter", Decision, "liquid/d1.2", of = Some("d1.2"))

  val liquid_d1_2_ultra: String =
    define("openRouter", Decision, "liquid/d1.2-ultra", of = Some("d1.2-ultra"))

  val liquid_d1_3_ultra: String =
    define("openRouter", Decision, "liquid/d1.3-ultra", of = Some("d1.3-ultra"))
}

/**
 * The ids on OpenRouter (`maker/model`): ScaleDown's decision models (also
 * [[io.cequence.openaiscala.domain.Models.scaledown]]`.openRouter`)
 * ([[io.cequence.openaiscala.domain.Models.openRouter]]).
 */
trait OpenRouterScaleDownDecisionModels {
  // ScaleDown's Classify-1 (2026-10-13; 1M context, $0.04 / 1M through OpenRouter, billed per
  // question): text only - plus one document - so typesafe-client sends it ScaleDown's protocol
  // (`DecisionProtocol.ScaleDown`, the `scaledown/` prefix in `openRouter.modelProtocols`)
  val scaledown_classify_1: String =
    define("openRouter", Decision, "scaledown/classify-1", of = Some("classify-1"))
}

/**
 * The ids on OpenRouter (`maker/model`): Microsoft's decision models (also
 * [[io.cequence.openaiscala.domain.Models.microsoft]]`.openRouter`)
 * ([[io.cequence.openaiscala.domain.Models.openRouter]]).
 */
trait OpenRouterMicrosoftDecisionModels {
  // listed 2026-10-09, live 2026-10-10 through OpenRouter: Microsoft-Decision-1 without a Foundry
  // deployment ($0.042 / 1M input tokens, 32k context) and NACE AI's small Drex 1.5 (128k context,
  // $0.04 / 1M) - both text only
  val microsoft_decision_1: String = define(
    "openRouter",
    Decision,
    "microsoft/microsoft-decision-1",
    of = Some("Microsoft-Decision-1")
  )

  val microsoft_decision_1_1: String =
    define("openRouter", Decision, "microsoft/microsoft-decision-1.1")
}

/**
 * The ids on OpenRouter (`maker/model`): the decision models of other makers
 * ([[io.cequence.openaiscala.domain.Models.openRouter]]).
 */
trait OpenRouterOtherDecisionModels {
  val clef: String =
    define("openRouter", Decision, "cloudflare/clef") // Cloudflare's decision model

  val clef_flash: String = define("openRouter", Decision, "cloudflare/clef-flash")

  // Clef Omni (listed 2026-10-09): the mixture-of-experts member of the family, a Qwen3-Omni-30B-A3B
  // fine-tune (3B active), text + image, $0.15 / 1M input tokens - the fastest decision model on
  // OpenRouter that day (~0.2-0.3 s at 1-40 questions, DecisionModelsLatencyBenchmark)
  val clef_omni: String = define("openRouter", Decision, "cloudflare/clef-omni")

  val drex_v1_5: String = define("openRouter", Decision, "nace-ai/drex-v1.5")

  // listed 2026-10-12, live 2026-10-13 through OpenRouter: NACE AI's Drex 2.0 (128k context, $0.06
  // / 1M, text only) and the rolling alias of Perplexity's latest decider (262k context, $0.02 / 1M;
  // listed as `~perplexity/pplx-decider-27b-latest` until OpenRouter relisted it on 2026-10-14)
  val drex_v2_0: String = define("openRouter", Decision, "nace-ai/drex-v2.0")

  val span_02: String = define("openRouter", Decision, "respan/span-02")

  val baseten_elephant_1: String = define("openRouter", Decision, "baseten/elephant-1")

  val baseten_mammoth_1: String = define("openRouter", Decision, "baseten/mammoth-1")

  val drex_max: String = define("openRouter", Decision, "nace-ai/drex-max")

  // listed 2026-10-29 .. 11-10 (not called - the test account has no OpenRouter credits, except
  // Parallel's free tier): Baseten's Joey 1 (2B, Qwen3.5-2B base, $0.01 / 1M, 16k context, text
  // + image), Morph's Reflex (text + image, 64k, $0.042 / 1M, the state prefix-cached across
  // requests), NACE AI's Drex Max Finance (Drex Max tuned on invoices / receipts / statements,
  // text + image, 262k, $0.06 / 1M) and Parallel's Decisions Fast (web-grounded: it researches
  // the live web before answering; text, 32k). Live 2026-11-11 Decisions Fast answered a noul
  // WITHOUT criteria (0.95, 0.7 s) but refused one with `{yes, no}` criteria ("missing or null
  // instructions or criteria") and a choice whose criteria are not a record - so questions the
  // client plans from a schema (which carry criteria) fail there until its format is mapped.
  // Cloudflare's Clairic (listed 2026-11-03) is an extraction model with typed fields - no System
  // One endpoint on OpenRouter (404), not listed here.
  val baseten_joey_1: String = define("openRouter", Decision, "baseten/joey-1")

  val baseten_bison_1: String = define("openRouter", Decision, "baseten/bison-1")

  val baseten_groundhog_1: String = define("openRouter", Decision, "baseten/groundhog-1")

  val lingdt_decision_fast_1_0_free: String =
    define("openRouter", Decision, "antdigital/lingdt-decision-fast-1.0:free")

  val morph_reflex: String = define("openRouter", Decision, "morph/reflex")

  val drex_max_finance: String = define("openRouter", Decision, "nace-ai/drex-max-finance")

  val parallel_decisions_fast_free: String =
    define("openRouter", Decision, "parallel/decisions-fast:free")

  val heygen_decision_1: String = define("openRouter", Decision, "heygen/heygen-decision-1")

  val heygen_decision_1_turbo: String =
    define("openRouter", Decision, "heygen/heygen-decision-1-turbo")

  val parallel_decisions_fast: String =
    define("openRouter", Decision, "parallel/decisions-fast")

  val solar_decide_flash: String = define("openRouter", Decision, "upstage/solar-decide-flash")

  val mercury_decide: String = define(
    "openRouter",
    Decision,
    "inception/mercury-decide"
  ) // the paid tier of the :free one below

  val solar_decide: String = define("openRouter", Decision, "upstage/solar-decide")

  val mercury_decide_free: String =
    define("openRouter", Decision, "inception/mercury-decide:free")

  val tev1_4b_experimental: String =
    define("openRouter", Decision, "togethercomputer/tev1-4b-experimental")

  val kev_4b: String = define("openRouter", Decision, "jaredpalmer/kev-4b")

  val span_01: String = define("openRouter", Decision, "respan/span-01")

  val span_01_lite: String = define("openRouter", Decision, "respan/span-01-lite")

  val span_01_lite_free: String = define("openRouter", Decision, "respan/span-01-lite:free")
}
