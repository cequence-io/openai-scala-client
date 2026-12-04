// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * DeepSeek's models on its own API: the LLMs
 * ([[io.cequence.openaiscala.domain.Models.deepseek]]).
 */
trait DeepSeekLlmModels {
  // Deepseek
  // DeepSeek V4 (direct API). `GET /models` lists `deepseek-flash` and `deepseek-v4-pro`
  // (2026-09-10); `deepseek-v4-flash` (-> DeepSeek-V4-Flash-0731) still resolves as an alias,
  // `deepseek-v4-pro` -> DeepSeek-V4-Pro-0813. Thinking vs non-thinking is a request mode, not
  // a separate model id anymore. Since 2026-10-17 `deepseek-flash` is served by
  // DeepSeek-V4.1-Flash-1017 (open weights, MIT, image input), and the retired
  // `deepseek-v4-flash` / `deepseek-v4-flash-vision-exp` names are routed to it too
  val deepseek_flash: String = define("deepseek", Llm, "deepseek-flash") // Deepseek

  val deepseek_v4_pro: String = define("deepseek", Llm, "deepseek-v4-pro") // Deepseek
}

/**
 * DeepSeek's models on its own API: retired - the LLMs
 * ([[io.cequence.openaiscala.domain.Models.deepseek.graveyard]]).
 */
trait DeepSeekLlmGraveyard {
  @deprecated(
    "Retired by DeepSeek (the name is routed to deepseek-flash) - see https://api-docs.deepseek.com/quick_start/pricing",
    "2.1.0"
  )
  val deepseek_v4_flash: String =
    define("deepseek", Llm, "deepseek-v4-flash", deprecated = true) // Deepseek

  @deprecated(
    "Retired by DeepSeek (the name is routed to deepseek-flash) - see https://api-docs.deepseek.com/quick_start/pricing",
    "2.1.0"
  )
  val deepseek_v4_flash_vision_exp: String = define(
    "deepseek",
    Llm,
    "deepseek-v4-flash-vision-exp",
    deprecated = true
  ) // Deepseek (experimental, image input)

  // Legacy aliases: DeepSeek announced their retirement for 2026-07-24, but `deepseek-chat`
  // still resolved to V4 Flash on 2026-09-10 - don't rely on it, use the V4 ids above.
  @deprecated(
    "retirement announced (2026-07-24), use deepseek_v4_flash / deepseek_flash",
    "2.1.0"
  )
  val deepseek_chat: String =
    define("deepseek", Llm, "deepseek-chat", deprecated = true) // Deepseek

  @deprecated("legacy", "2.1.0")
  val deepseek_coder: String =
    define("deepseek", Llm, "deepseek-coder", deprecated = true) // Deepseek

  @deprecated(
    "retirement announced (2026-07-24), use deepseek_v4_flash (thinking mode)",
    "2.1.0"
  )
  val deepseek_reasoner: String =
    define("deepseek", Llm, "deepseek-reasoner", deprecated = true) // Deepseek
}
