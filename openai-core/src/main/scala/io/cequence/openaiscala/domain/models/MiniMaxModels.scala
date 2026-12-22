// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * MiniMax's models on its own API: the LLMs
 * ([[io.cequence.openaiscala.domain.Models.minimax]]).
 */
trait MiniMaxLlmModels {
  // Minimax
  // MiniMax direct API (api.minimax.io / api.minimaxi.com) - the models MiniMax's docs list
  // (2026-10-24, 1M context each); Flash always thinks, M3 thinks
  // into `content` unless `reasoning_split` (`ChatProviderSettings.minimax` adapts the settings)
  val minimax_m3_1_flash: String = define("minimax", Llm, "MiniMax-M3.1-Flash") // MiniMax

  val minimax_m3: String = define("minimax", Llm, "MiniMax-M3") // MiniMax

  // MiniMax M4 (2026-12-03): MiniMax's open-weight multimodal flagship (66B active / 2.74T total,
  // 1M context; OpenRouter $0.80 / $3.10 per 1M). Live 2026-12-09 (raw): it always thinks -
  // `none` and `thinking.type = disabled` are 400s, `minimal` thinks no tokens on easy prompts (none is sent as minimal);
  // its reasoning comes as `reasoning_content` (it requires `reasoning_split = true`, the
  // default); stop and logprobs are accepted and ignored (dropped); n > 1 a 400; forced tool_choice works; strict json_schema is NOT enforced
  // (`{"answer": 391}` for a schema requiring `result`), so it is not in
  // `models-supporting-json-schema`
  val minimax_m4: String = define("minimax", Llm, "MiniMax-M4") // MiniMax

  // MiniMax-M4-Highspeed (listed 2026-12): M4 served faster - the M4 rules apply by prefix;
  // live 2026-12-22 MiniMaxSmokeTest 10/10
  val minimax_m4_highspeed: String = define("minimax", Llm, "MiniMax-M4-Highspeed") // MiniMax
}

/**
 * MiniMax's models on its own API: retired - the LLMs
 * ([[io.cequence.openaiscala.domain.Models.minimax.graveyard]]).
 */
trait MiniMaxLlmGraveyard {
  @deprecated(
    "MiniMax retired M2.7 on its direct API - a 404 \"The model is no longer available.\" " + "(2026-11-02, every M2.x id it still lists) - use minimax_m3 or minimax_m3_1_flash",
    "1.7.0"
  )
  val minimax_m2_7: String =
    define("minimax", Llm, "MiniMax-M2.7", deprecated = true) // MiniMax

  @deprecated(
    "MiniMax retired the M2.x models on its direct API - a 404 \"The model ... is no longer available.\" (2026-11-02) - use minimax_m3 or minimax_m3_1_flash",
    "2.1.0"
  )
  val minimax_m2: String = define("minimax", Llm, "MiniMax-M2", deprecated = true)

  @deprecated(
    "MiniMax retired the M2.x models on its direct API - a 404 \"The model ... is no longer available.\" (2026-11-02) - use minimax_m3 or minimax_m3_1_flash",
    "2.1.0"
  )
  val minimax_m2_1: String = define("minimax", Llm, "MiniMax-M2.1", deprecated = true)

  @deprecated(
    "MiniMax retired the M2.x models on its direct API - a 404 \"The model ... is no longer available.\" (2026-11-02) - use minimax_m3 or minimax_m3_1_flash",
    "2.1.0"
  )
  val minimax_m2_1_highspeed: String =
    define("minimax", Llm, "MiniMax-M2.1-highspeed", deprecated = true)

  @deprecated(
    "MiniMax retired the M2.x models on its direct API - a 404 \"The model ... is no longer available.\" (2026-11-02) - use minimax_m3 or minimax_m3_1_flash",
    "2.1.0"
  )
  val minimax_m2_5: String = define("minimax", Llm, "MiniMax-M2.5", deprecated = true)

  @deprecated(
    "MiniMax retired the M2.x models on its direct API - a 404 \"The model ... is no longer available.\" (2026-11-02) - use minimax_m3 or minimax_m3_1_flash",
    "2.1.0"
  )
  val minimax_m2_5_highspeed: String =
    define("minimax", Llm, "MiniMax-M2.5-highspeed", deprecated = true)

  @deprecated(
    "MiniMax retired the M2.x models on its direct API - a 404 \"The model ... is no longer available.\" (2026-11-02) - use minimax_m3 or minimax_m3_1_flash",
    "2.1.0"
  )
  val minimax_m2_7_highspeed: String =
    define("minimax", Llm, "MiniMax-M2.7-highspeed", deprecated = true)
}
