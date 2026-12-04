// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * The ids on Vercel's AI Gateway (`maker/model`): OpenAI's decision models (also
 * [[io.cequence.openaiscala.domain.Models.openai]]`.vercel`)
 * ([[io.cequence.openaiscala.domain.Models.vercel]]).
 */
trait VercelOpenAIDecisionModels {
  val gpt_6_luna_decisions: String = define("vercel", Decision, "openai/gpt-6-luna-decisions")
}

/**
 * The ids on Vercel's AI Gateway (`maker/model`): Google's decision models (also
 * [[io.cequence.openaiscala.domain.Models.google]]`.vercel`)
 * ([[io.cequence.openaiscala.domain.Models.vercel]]).
 */
trait VercelGoogleDecisionModels {
  val gemini_decision_1: String =
    define("vercel", Decision, "google/gemini-decision-1", of = Some("gemini-decision-1"))
}

/**
 * The ids on Vercel's AI Gateway (`maker/model`): Perplexity's decision models (also
 * [[io.cequence.openaiscala.domain.Models.perplexity]]`.vercel`)
 * ([[io.cequence.openaiscala.domain.Models.vercel]]).
 */
trait VercelPerplexityDecisionModels {
  val pplx_decider_v1_2: String =
    define("vercel", Decision, "perplexity/pplx-decider-v1.2", of = Some("pplx-decider-v1.2"))

  val pplx_decider_flash_v1_2: String = define(
    "vercel",
    Decision,
    "perplexity/pplx-decider-flash-v1.2",
    of = Some("pplx-decider-flash-v1.2")
  )

  // listed 2026-11-09 .. 11-13; live 2026-11-16 on a free-tier team: Perplexity's v1.3 deciders
  // and NACE AI's Drex Max v1.1 answered, Gemini Decision 1 needs paid credits (403), Parallel's
  // Decisions Fast refused the client's criteria form (422 "Request validation error.", as on
  // OpenRouter)
  val pplx_decider_v1_3: String =
    define("vercel", Decision, "perplexity/pplx-decider-v1.3", of = Some("pplx-decider-v1.3"))

  val pplx_decider_flash_v1_3: String = define(
    "vercel",
    Decision,
    "perplexity/pplx-decider-flash-v1.3",
    of = Some("pplx-decider-flash-v1.3")
  )
}

/**
 * The ids on Vercel's AI Gateway (`maker/model`): TypeSafe's decision models (also
 * [[io.cequence.openaiscala.domain.Models.typesafe]]`.vercel`)
 * ([[io.cequence.openaiscala.domain.Models.vercel]]).
 */
trait VercelTypeSafeDecisionModels {
  // decision models on Vercel AI Gateway - TypeSafe's protocol at `POST
  // https://ai-gateway.vercel.sh/typesafe/v1/systemone` (typesafe-client's
  // `DecisionProviderSettings.vercel`), listed by `GET /typesafe/v1/models`; live 2026-10-10: a
  // free-tier team gets Laya only (5 requests per minute), the others need paid credits
  val jev: String = define("vercel", Decision, "typesafe-ai/jev") // the bare `jev` works too
}

/**
 * The ids on Vercel's AI Gateway (`maker/model`): Liquid's decision models (also
 * [[io.cequence.openaiscala.domain.Models.liquid]]`.vercel`)
 * ([[io.cequence.openaiscala.domain.Models.vercel]]).
 */
trait VercelLiquidDecisionModels {
  val liquid_d1: String =
    define("vercel", Decision, "liquid/d1", of = Some("d1")) // text + images

  val liquid_d1_ultra: String =
    define("vercel", Decision, "liquid/d1-ultra", of = Some("d1-ultra"))

  val liquid_d1_2: String = define("vercel", Decision, "liquid/d1.2", of = Some("d1.2"))

  val liquid_d1_3_ultra: String =
    define("vercel", Decision, "liquid/d1.3-ultra", of = Some("d1.3-ultra"))
}

/**
 * The ids on Vercel's AI Gateway (`maker/model`): ScaleDown's decision models (also
 * [[io.cequence.openaiscala.domain.Models.scaledown]]`.vercel`)
 * ([[io.cequence.openaiscala.domain.Models.vercel]]).
 */
trait VercelScaleDownDecisionModels {
  // ScaleDown's Classify-1 (2026-10-13), open to a free-tier team; text only, as on OpenRouter
  val scaledown_classify_1: String =
    define("vercel", Decision, "scaledown/scaledown-classify-1")
}

/**
 * The ids on Vercel's AI Gateway (`maker/model`): Microsoft's decision models (also
 * [[io.cequence.openaiscala.domain.Models.microsoft]]`.vercel`)
 * ([[io.cequence.openaiscala.domain.Models.vercel]]).
 */
trait VercelMicrosoftDecisionModels {
  val microsoft_decision_1: String = define(
    "vercel",
    Decision,
    "microsoft/microsoft-decision-1",
    of = Some("Microsoft-Decision-1")
  )

  // listed 2026-11-16 .. 12-01, all answered on the free tier 2026-12-02 (raw System One):
  // Microsoft-Decision-1.1, Modaic's Mo (up to 4 images, 262k context), NACE's Drex Max v1.2,
  // Base Labs' Bison-1 and Groundhog-1, Liquid's d1.2 and d1.3-ultra
  val microsoft_decision_1_1: String = define("vercel", Decision, "microsoft/decision-1.1")
}

/**
 * The ids on Vercel's AI Gateway (`maker/model`): the decision models of other makers
 * ([[io.cequence.openaiscala.domain.Models.vercel]]).
 */
trait VercelOtherDecisionModels {
  val laya: String = define(
    "vercel",
    Decision,
    "convaiinnovations/laya"
  ) // Convai Innovations' Laya, 8k context

  val laya_free: String = define("vercel", Decision, "convaiinnovations/laya-free")

  // listed by 2026-10-29 and answered on a free-tier team that day: Baseten's Elephant-1 /
  // Mammoth-1 (2026-10-21, text only), Liquid's d1-ultra and Perplexity's v1.2 deciders (Jev, d1,
  // Microsoft-Decision-1 and Luna still need paid credits there)
  val baseten_elephant_1: String = define("vercel", Decision, "baseten/elephant-1")

  val baseten_mammoth_1: String = define("vercel", Decision, "baseten/mammoth-1")

  val drex_max_v1_1: String = define("vercel", Decision, "nace-ai/drex-max-v1.1")

  val parallel_decisions_fast: String =
    define("vercel", Decision, "parallel/parallel-decisions-fast")

  val modaic_mo: String = define("vercel", Decision, "modaic/mo")

  val drex_max_v1_2: String = define("vercel", Decision, "nace-ai/drex-max-v1.2")

  val baseten_bison_1: String = define("vercel", Decision, "baseten/bison-1")

  val baseten_groundhog_1: String = define("vercel", Decision, "baseten/groundhog-1")
}
