// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * Liquid AI's decision models (d1): the decision models
 * ([[io.cequence.openaiscala.domain.Models.liquid]]).
 */
trait LiquidDecisionModels {
  // the paid d1 (listed since 2026-09-29), which also reads images: a top-level `images` array,
  // at most 8 and 10,000 32 x 32 patches in all, an image 1.5 tokens per patch for every
  // question; $0.02 / 1M input tokens by its `usage.cost` on 2026-10-15 (was $0.04 on
  // 2026-10-07); 65,536 tokens per question's prompt
  val d1: String = define("liquid", Decision, "d1")

  // d1.1 (listed 2026-10-27), d1's successor and Liquid's hosted default: text and images like
  // d1, $0.02 / 1M input tokens, 65,536 tokens of context (OpenRouter's listing)
  val d1_1: String = define("liquid", Decision, "d1.1")

  // d1-ultra (2026-10-15, "our most powerful decision model" on a larger open-weight base, 44
  // languages, 65 on Artificial Analysis' Decision Index): text and images like d1 (the
  // `images` array), $0.042 / 1M input tokens, every question billed as its own prompt (the
  // state and its images included), 32,768 tokens per question's prompt, 128 questions, 8
  // images (live 2026-10-15)
  val d1_ultra: String = define("liquid", Decision, "d1-ultra")

  // d1.2 / d1.2-ultra (2026-11-16) and d1.3-ultra (listed 2026-11-30): Liquid's successors of d1 /
  // d1-ultra, $0.02 / $0.042 per 1M input tokens, 65,536 tokens per question. Live 2026-12-02
  // (raw System One): all three answer the client's questions (a defect report: 0.94 / 0.97 /
  // 0.97). d1.2 adds answer types the client does not model yet (read a text / number / date,
  // spans, boxes, multi-select choices) and audio input
  val d1_2: String = define("liquid", Decision, "d1.2")

  val d1_2_ultra: String = define("liquid", Decision, "d1.2-ultra")

  val d1_3_ultra: String = define("liquid", Decision, "d1.3-ultra")

  // d1.3 (2026-12-09): d1.2's successor - live 2026-12-22 LiquidD1SmokeTest model=d1.3 passed
  val d1_3: String = define("liquid", Decision, "d1.3")

  // Open d1 (2026-10-07): the open-weight d1-3B (text + images) and d1-omni-600M (text +
  // images or audio, experimental) on a local llama.cpp server - router-mode ids as
  // `llama-server -hf` caches them (a server of one model ignores the name). Mainline
  // llama.cpp could not load either yet ("unsupported decision model type: d1", b11476)
  val d1_3b_gguf: String = define("liquid", Decision, "LiquidAI/d1-3B-GGUF:Q8_0")

  val d1_omni_600m_gguf: String = define("liquid", Decision, "LiquidAI/d1-omni-600M-GGUF:Q8_0")
}

/**
 * Liquid AI's decision models (d1): retired - the decision models
 * ([[io.cequence.openaiscala.domain.Models.liquid.graveyard]]).
 */
trait LiquidDecisionGraveyard {
  // Liquid AI's decision model d1 (launched 2026-09-30) - served on the SAME System One API
  // (`https://api.liquid.ai/decisions/v1/systemone`, `LIQUID_API_KEY`), so the typesafe-client
  // speaks it: `TypeSafeServiceFactory.liquid` / `liquidAsOpenAI`. Its free tier `d1:free`,
  // listed alone at launch (2026-09-30), was removed on 2026-10-14 (a 404 "The model `d1:free`
  // does not exist.")
  @deprecated(
    "Liquid removed d1:free on 2026-10-14 (a 404) - use liquid_d1 or liquid_d1_ultra",
    "1.6.0"
  )
  val d1_free: String = define("liquid", Decision, "d1:free", deprecated = true)
}
