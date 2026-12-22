// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * Anthropic's Claude models on the Claude API: the LLMs
 * ([[io.cequence.openaiscala.domain.Models.anthropic]]).
 */
trait AnthropicLlmModels {
  // Anthropic
  // Fable 5.2 (released 2026-11-09, live-verified the same day on the Claude API): Fable 5.1's
  // API - adaptive thinking only (thinking `enabled` / `disabled` / `between_tools`, sampling
  // params and assistant prefill are 400s), no forced tool_choice (`any` / `tool` are 400s),
  // effort low..max, json_schema, 1M context, 128k output; $8 / $40 per MTok (5.1: $10 / $50)
  val claude_fable_5_2: String = define("anthropic", Llm, "claude-fable-5-2")

  val claude_fable_5_1: String = define("anthropic", Llm, "claude-fable-5-1")

  // Claude Mythos 5.2: Fable 5.2 with fewer safeguards - only for organizations in Anthropic's
  // Cyber / Life Sciences verification programs (the id follows the 5.1 pattern; a key outside
  // the programs gets a 404)
  val claude_mythos_5_2: String = define("anthropic", Llm, "claude-mythos-5-2")

  // Claude Mythos 5.1 / 5: the same underlying models as Fable 5.1 / 5 with fewer cyber/bio
  // safeguards - invite-only (Project Glasswing) on the Claude API, Bedrock, and Vertex AI.
  // Released 2026-09-01 (5.1) and 2026-06-09 (5); same specs/pricing as the Fable twins.
  val claude_mythos_5_1: String = define("anthropic", Llm, "claude-mythos-5-1")

  val claude_mythos_5: String = define("anthropic", Llm, "claude-mythos-5")

  val claude_fable_5: String = define("anthropic", Llm, "claude-fable-5")

  // Opus 5.6 (released 2026-12-21, live-verified 2026-12-22): Opus 5.5's API - adaptive thinking
  // only (`enabled`, `disabled`, `between_tools` and `temperature` are 400s), effort low..max
  // (default medium), no forced tool_choice, json_schema on the Claude API, 128k output, 1M
  // context, $4 / $20 per MTok; carried thinking must keep its prefix unchanged (a 400
  // otherwise); on Bedrock `global.` / `us.`, for accounts whose data retention mode is not the
  // default (like Fable 5.2)
  val claude_opus_5_6: String = define("anthropic", Llm, "claude-opus-5-6")

  // Opus 5.5 (released 2026-09-21, live-verified 2026-09-22): adaptive thinking only (thinking
  // `enabled` AND `disabled` are 400s - omit thinking instead), no sampling params, no forced
  // tool_choice (`any`/`tool` are 400s, like Fable 5.1), 128k max output
  val claude_opus_5_5: String = define("anthropic", Llm, "claude-opus-5-5")

  val claude_opus_5: String = define("anthropic", Llm, "claude-opus-5")

  val claude_opus_4_8: String = define("anthropic", Llm, "claude-opus-4-8")

  val claude_opus_4_7: String = define("anthropic", Llm, "claude-opus-4-7")

  val claude_opus_4_6: String = define("anthropic", Llm, "claude-opus-4-6")

  // Sonnet 5.6 (released 2026-12-21, live-verified 2026-12-22): thinking always on - unlike
  // Sonnet 5.5 `between_tools` is a 400 too, as are `enabled`, `disabled` and `temperature` -,
  // effort low..max (default medium), no forced tool_choice, json_schema, 128k output, 1M
  // context, $2 / $10 per MTok; carried thinking must keep its prefix unchanged (a 400
  // otherwise); on Bedrock `global.` / `us.`
  val claude_sonnet_5_6: String = define("anthropic", Llm, "claude-sonnet-5-6")

  // Sonnet 5.5 (released 2026-09-28, live-verified 2026-09-29): adaptive thinking by default
  // (thinking `enabled` and `disabled` are 400s - its lowest setting is `between_tools`, no
  // up-front thinking, at effort high or below), no sampling params, no forced tool_choice
  // (`any`/`tool` are 400s, like Opus 5.5), 128k max output, 1M context
  val claude_sonnet_5_5: String = define("anthropic", Llm, "claude-sonnet-5-5")

  val claude_sonnet_5: String = define("anthropic", Llm, "claude-sonnet-5")

  val claude_sonnet_4_6: String = define("anthropic", Llm, "claude-sonnet-4-6")

  // Haiku 5.5 (released 2026-10-07, live-verified the same day): adaptive thinking ON by default
  // (thinking `enabled` and `between_tools` are 400s; `disabled` turns it off, at effort high or
  // below), effort low..max, no sampling params (only temperature 1 / top_p 0.99 pass), no
  // assistant prefill, forced tool_choice kept (unlike Opus / Sonnet 5.5), json_schema on the
  // Claude API, no fast mode, 128k max output, 1M context; $0.10 / $0.50 per MTok
  val claude_haiku_5_5: String = define("anthropic", Llm, "claude-haiku-5-5")

  val claude_haiku_4_5_20251001: String = define("anthropic", Llm, "claude-haiku-4-5-20251001")

  val claude_haiku_4_5: String = define("anthropic", Llm, "claude-haiku-4-5")

  // Scheduled for retirement and still served - moved to the graveyard once shut down
  @deprecated(
    "Scheduled for shutdown by Anthropic on 2027-01-22 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "2.1.0"
  )
  val claude_opus_4_5_20251101: String =
    define("anthropic", Llm, "claude-opus-4-5-20251101", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by Anthropic on 2027-01-22 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "2.1.0"
  )
  val claude_opus_4_5: String = define("anthropic", Llm, "claude-opus-4-5", deprecated = true)
}

/**
 * Anthropic's Claude models on the Claude API: retired - the LLMs
 * ([[io.cequence.openaiscala.domain.Models.anthropic.graveyard]]).
 */
trait AnthropicLlmGraveyard {
  @deprecated(
    "Shut down by Anthropic on 2026-11-30 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "2.1.0"
  )
  val claude_sonnet_4_5_20250929: String =
    define("anthropic", Llm, "claude-sonnet-4-5-20250929", deprecated = true)

  @deprecated(
    "Shut down by Anthropic on 2026-11-30 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "2.1.0"
  )
  val claude_sonnet_4_5: String =
    define("anthropic", Llm, "claude-sonnet-4-5", deprecated = true)

  @deprecated(
    "Retired by Anthropic on 2026-08-05 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_opus_4_1_20250805: String =
    define("anthropic", Llm, "claude-opus-4-1-20250805", deprecated = true)

  @deprecated(
    "Retired by Anthropic on 2026-06-15 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_opus_4_20250514: String =
    define("anthropic", Llm, "claude-opus-4-20250514", deprecated = true)

  @deprecated(
    "Retired by Anthropic on 2026-06-15 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_sonnet_4_20250514: String =
    define("anthropic", Llm, "claude-sonnet-4-20250514", deprecated = true)

  @deprecated(
    "Retired by Anthropic on 2026-02-19 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_3_7_sonnet_latest: String =
    define("anthropic", Llm, "claude-3-7-sonnet-latest", deprecated = true)

  @deprecated(
    "Retired by Anthropic on 2026-02-19 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_3_7_sonnet_20250219: String =
    define("anthropic", Llm, "claude-3-7-sonnet-20250219", deprecated = true)

  @deprecated(
    "Retired by Anthropic on 2026-02-19 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_3_5_haiku_latest: String =
    define("anthropic", Llm, "claude-3-5-haiku-latest", deprecated = true)

  @deprecated(
    "Retired by Anthropic on 2025-10-28 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_3_5_sonnet_20241022: String =
    define("anthropic", Llm, "claude-3-5-sonnet-20241022", deprecated = true)

  @deprecated(
    "Retired by Anthropic on 2025-10-28 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_3_5_sonnet_20240620: String =
    define("anthropic", Llm, "claude-3-5-sonnet-20240620", deprecated = true)

  @deprecated(
    "Retired by Anthropic on 2026-02-19 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_3_5_haiku_20241022: String =
    define("anthropic", Llm, "claude-3-5-haiku-20241022", deprecated = true)

  @deprecated(
    "Retired by Anthropic on 2026-01-05 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_3_opus_20240229: String =
    define("anthropic", Llm, "claude-3-opus-20240229", deprecated = true)

  @deprecated(
    "Retired by Anthropic on 2025-07-21 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_3_sonnet_20240229: String =
    define("anthropic", Llm, "claude-3-sonnet-20240229", deprecated = true)

  @deprecated(
    "Retired by Anthropic on 2026-04-20 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_3_haiku_20240307: String =
    define("anthropic", Llm, "claude-3-haiku-20240307", deprecated = true)

  @deprecated(
    "Retired by Anthropic on 2025-07-21 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_2_1: String = define("anthropic", Llm, "claude-2.1", deprecated = true)

  @deprecated(
    "Retired by Anthropic on 2025-07-21 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_2_0: String = define("anthropic", Llm, "claude-2.0", deprecated = true)

  @deprecated(
    "Retired by Anthropic on 2024-11-06 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_instant_1_2: String =
    define("anthropic", Llm, "claude-instant-1.2", deprecated = true)
}
