// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * The ids on Amazon Bedrock (runtime and mantle) - other makers' models as Bedrock spells them
 * (Amazon's own Nova / Ergo ids are in `Models.amazon`; Bedrock runtime takes several only
 * through an inference profile, `us.` / `global.`): OpenAI's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.openai]]`.bedrock`)
 * ([[io.cequence.openaiscala.domain.Models.bedrock]]).
 */
trait BedrockOpenAILlmModels {
  // OpenAI models as served on Amazon Bedrock (`bedrock-mantle` and the OpenAI-compatible
  // `bedrock-runtime` surface) - the same models under a provider-prefixed id; the per-model
  // parameter rules apply to these ids too (see ChatCompletionSettingsConversions)
  // GPT-5.6 Sol/Terra/Luna (Bedrock launch 2026-07-13, 1M context); `openai.gpt-5.6-sol` is
  // verified against the AWS model card, Terra/Luna follow the same naming. On bedrock-runtime
  // use the `us.`/`global.` cross-region inference-profile prefix instead.
  // GPT-6 (live-verified 2026-09-22): inference profiles `us.`/`global.` only (no `eu.`),
  // `global.openai.gpt-6-luna` / `-sol` answer in eu-central-1
  val gpt_6_astra: String =
    define("bedrock", Llm, "openai.gpt-6-astra", of = Some("gpt-6-astra"))

  val gpt_6_sol: String = define("bedrock", Llm, "openai.gpt-6-sol", of = Some("gpt-6-sol"))

  val gpt_6_luna: String = define("bedrock", Llm, "openai.gpt-6-luna", of = Some("gpt-6-luna"))

  // GPT-6.1 Sol (live-verified 2026-09-29 on bedrock-runtime `/openai/v1` in eu-central-1 and
  // us-east-1): the `global.` inference profile, plus `us.` since 2026-09-30 (us-east-1,
  // us-west-2); no `eu.`, and the bare id is not on-demand. Same rules as on OpenAI, except
  // that Bedrock's chat completions also accept effort 'max' (still converted to 'xhigh'
  // here) and Bedrock rejects `reasoning.mode` and the `fast` service tier.
  val gpt_6_1_sol: String =
    define("bedrock", Llm, "openai.gpt-6.1-sol", of = Some("gpt-6.1-sol"))

  // GPT-6.1 Terra (live-verified 2026-10-29 on bedrock-runtime `/openai/v1`): `us.` (us-east-1,
  // us-west-2) and `global.` (also from eu-central-1), no `eu.`, the bare id not on-demand.
  // The OpenAI rules, plus Bedrock's: chat completions take effort 'max' too (still converted
  // to 'xhigh'), and reject `n` > 1, the priority / flex / fast tiers and `reasoning.mode`.
  val gpt_6_1_terra: String =
    define("bedrock", Llm, "openai.gpt-6.1-terra", of = Some("gpt-6.1-terra"))

  // GPT-6.2 Sol and Astra (live-verified 2026-11-18 on bedrock-runtime `/openai/v1` through the
  // client, SigV4): `us.` (us-east-1, us-west-2) and `global.` (also from eu-central-1), no
  // `eu.`; the bare id is not on-demand (400). Chat, effort 'max' (sent as 'xhigh'), tool calls
  // (via the Responses API) and native json_schema all answered.
  val gpt_6_2_sol: String =
    define("bedrock", Llm, "openai.gpt-6.2-sol", of = Some("gpt-6.2-sol"))

  val gpt_6_2_astra: String =
    define("bedrock", Llm, "openai.gpt-6.2-astra", of = Some("gpt-6.2-astra"))

  val gpt_5_6_sol: String =
    define("bedrock", Llm, "openai.gpt-5.6-sol", of = Some("gpt-5.6-sol"))

  val gpt_5_6_terra: String =
    define("bedrock", Llm, "openai.gpt-5.6-terra", of = Some("gpt-5.6-terra"))

  val gpt_5_6_luna: String =
    define("bedrock", Llm, "openai.gpt-5.6-luna", of = Some("gpt-5.6-luna"))

  val gpt_5_5: String = define("bedrock", Llm, "openai.gpt-5.5", of = Some("gpt-5.5"))

  // dated snapshots, live-verified on bedrock-mantle 2026-09-14; unlike the undated ids they
  // are not (yet) served by the OpenAI-compatible bedrock-runtime surface
  val gpt_5_5_2026_04_23: String =
    define("bedrock", Llm, "openai.gpt-5.5-2026-04-23", of = Some("gpt-5.5-2026-04-23"))

  val gpt_5_4: String = define("bedrock", Llm, "openai.gpt-5.4", of = Some("gpt-5.4"))

  val gpt_5_4_2026_03_05: String =
    define("bedrock", Llm, "openai.gpt-5.4-2026-03-05", of = Some("gpt-5.4-2026-03-05"))

  val gpt_oss_120b: String = define("bedrock", Llm, "openai.gpt-oss-120b")

  val gpt_oss_20b: String = define("bedrock", Llm, "openai.gpt-oss-20b")
}

/**
 * The ids on Amazon Bedrock (runtime and mantle) - other makers' models as Bedrock spells them
 * (Amazon's own Nova / Ergo ids are in `Models.amazon`; Bedrock runtime takes several only
 * through an inference profile, `us.` / `global.`): Anthropic's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.anthropic]]`.bedrock`)
 * ([[io.cequence.openaiscala.domain.Models.bedrock]]).
 */
trait BedrockAnthropicLlmModels {
  // Anthropic Bedrock
  // through an inference profile (`global.`), not on-demand; needs a data retention mode other
  // than the default on the AWS account (live 2026-11-09)
  val claude_fable_5_2: String =
    define("bedrock", Llm, "anthropic.claude-fable-5-2", of = Some("claude-fable-5-2"))

  val claude_fable_5_1: String =
    define("bedrock", Llm, "anthropic.claude-fable-5-1", of = Some("claude-fable-5-1"))

  // verification programs only
  val claude_mythos_5_2: String =
    define("bedrock", Llm, "anthropic.claude-mythos-5-2", of = Some("claude-mythos-5-2"))

  // invite-only; served on the bedrock-mantle `/anthropic/v1/messages` endpoint only
  val claude_mythos_5_1: String =
    define("bedrock", Llm, "anthropic.claude-mythos-5-1", of = Some("claude-mythos-5-1"))

  val claude_mythos_5: String =
    define("bedrock", Llm, "anthropic.claude-mythos-5", of = Some("claude-mythos-5"))

  val claude_fable_5: String =
    define("bedrock", Llm, "anthropic.claude-fable-5", of = Some("claude-fable-5"))

  // inference profiles `global.` / `us.` (2026-12-22; no `eu.`), and like Fable 5.2 only for an
  // account whose data retention mode is not the default
  val claude_opus_5_6: String =
    define("bedrock", Llm, "anthropic.claude-opus-5-6", of = Some("claude-opus-5-6"))

  val claude_opus_5_5: String =
    define("bedrock", Llm, "anthropic.claude-opus-5-5", of = Some("claude-opus-5-5"))

  val claude_opus_5: String =
    define("bedrock", Llm, "anthropic.claude-opus-5", of = Some("claude-opus-5"))

  val claude_opus_4_8: String =
    define("bedrock", Llm, "anthropic.claude-opus-4-8", of = Some("claude-opus-4-8"))

  val claude_opus_4_7: String =
    define("bedrock", Llm, "anthropic.claude-opus-4-7", of = Some("claude-opus-4-7"))

  val claude_opus_4_6_v1: String =
    define("bedrock", Llm, "anthropic.claude-opus-4-6-v1", of = Some("claude-opus-4-6"))

  // inference profiles `global.` / `us.` (2026-12-22; no `eu.`), output_config.format
  // json_schema accepted on both
  val claude_sonnet_5_6: String =
    define("bedrock", Llm, "anthropic.claude-sonnet-5-6", of = Some("claude-sonnet-5-6"))

  // inference profiles `global.` and, since October 2026, `eu.` / `us.` (2026-09-29 only `global.`)
  val claude_sonnet_5_5: String =
    define("bedrock", Llm, "anthropic.claude-sonnet-5-5", of = Some("claude-sonnet-5-5"))

  val claude_sonnet_5: String =
    define("bedrock", Llm, "anthropic.claude-sonnet-5", of = Some("claude-sonnet-5"))

  val claude_sonnet_4_6: String =
    define("bedrock", Llm, "anthropic.claude-sonnet-4-6", of = Some("claude-sonnet-4-6"))

  // invoked through an inference profile only (`global.` / `eu.` / `us.`; the bare id 400s "on-demand
  // throughput isn't supported"), output_config.format json_schema accepted on all of them - despite
  // Anthropic's docs (live 2026-10-07)
  val claude_haiku_5_5: String =
    define("bedrock", Llm, "anthropic.claude-haiku-5-5", of = Some("claude-haiku-5-5"))

  val claude_haiku_4_5: String =
    define("bedrock", Llm, "anthropic.claude-haiku-4-5", of = Some("claude-haiku-4-5"))

  val claude_opus_4_5_20251101_v1_0: String = define(
    "bedrock",
    Llm,
    "anthropic.claude-opus-4-5-20251101-v1:0",
    of = Some("claude-opus-4-5-20251101")
  )

  val claude_sonnet_4_5_20250929_v1_0: String = define(
    "bedrock",
    Llm,
    "anthropic.claude-sonnet-4-5-20250929-v1:0",
    of = Some("claude-sonnet-4-5-20250929")
  )

  val claude_haiku_4_5_20251001_v1_0: String = define(
    "bedrock",
    Llm,
    "anthropic.claude-haiku-4-5-20251001-v1:0",
    of = Some("claude-haiku-4-5-20251001")
  )

  // Scheduled for retirement and still served - moved to the graveyard once shut down
  @deprecated(
    "Legacy on Amazon Bedrock and retired on the Claude API - migrate to a Claude 4.5+ model",
    "1.4.0"
  )
  val claude_opus_4_1_20250805_v1_0: String = define(
    "bedrock",
    Llm,
    "anthropic.claude-opus-4-1-20250805-v1:0",
    deprecated = true,
    of = Some("claude-opus-4-1-20250805")
  )
}

/**
 * The ids on Amazon Bedrock (runtime and mantle) - other makers' models as Bedrock spells them
 * (Amazon's own Nova / Ergo ids are in `Models.amazon`; Bedrock runtime takes several only
 * through an inference profile, `us.` / `global.`): Google's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.google]]`.bedrock`)
 * ([[io.cequence.openaiscala.domain.Models.bedrock]]).
 */
trait BedrockGoogleLlmModels {
  // Gemma 4 (bedrock-mantle only, `/openai/v1` base path)
  val google_gemma_4_31b: String = define("bedrock", Llm, "google.gemma-4-31b")

  val google_gemma_4_26b_a4b: String = define("bedrock", Llm, "google.gemma-4-26b-a4b")

  val google_gemma_3_27b_it: String = define("bedrock", Llm, "google.gemma-3-27b-it")
}

/**
 * The ids on Amazon Bedrock (runtime and mantle) - other makers' models as Bedrock spells them
 * (Amazon's own Nova / Ergo ids are in `Models.amazon`; Bedrock runtime takes several only
 * through an inference profile, `us.` / `global.`): XAI's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.xai]]`.bedrock`)
 * ([[io.cequence.openaiscala.domain.Models.bedrock]]).
 */
trait BedrockXAILlmModels {
  // Other providers (Bedrock - bedrock-mantle endpoint, `/v1/chat/completions`)
  // xAI Grok on Bedrock: served from the OpenAI-style `/openai/v1` base path (like the OpenAI
  // models above) - use `forBedrock(isOpenAIModel = true)`. Grok 4.6: 500K context,
  // reasoning low/medium/high/xhigh; Grok 4.3: 1M context, reasoning none/low/medium/high.
  val xai_grok_4_6: String = define("bedrock", Llm, "xai.grok-4.6", of = Some("grok-4.6"))

  val xai_grok_4_3: String = define("bedrock", Llm, "xai.grok-4.3", of = Some("grok-4.3"))
}

/**
 * The ids on Amazon Bedrock (runtime and mantle) - other makers' models as Bedrock spells them
 * (Amazon's own Nova / Ergo ids are in `Models.amazon`; Bedrock runtime takes several only
 * through an inference profile, `us.` / `global.`): Mistral's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.mistral]]`.bedrock`)
 * ([[io.cequence.openaiscala.domain.Models.bedrock]]).
 */
trait BedrockMistralLlmModels {
  val mistral_mistral_large_3_675b_instruct: String =
    define("bedrock", Llm, "mistral.mistral-large-3-675b-instruct")

  val mistral_ministral_3_8b_instruct: String =
    define("bedrock", Llm, "mistral.ministral-3-8b-instruct")
}

/**
 * The ids on Amazon Bedrock (runtime and mantle) - other makers' models as Bedrock spells them
 * (Amazon's own Nova / Ergo ids are in `Models.amazon`; Bedrock runtime takes several only
 * through an inference profile, `us.` / `global.`): DeepSeek's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.deepseek]]`.bedrock`)
 * ([[io.cequence.openaiscala.domain.Models.bedrock]]).
 */
trait BedrockDeepSeekLlmModels {
  val deepseek_v3_2: String = define("bedrock", Llm, "deepseek.v3.2")
}

/**
 * The ids on Amazon Bedrock (runtime and mantle) - other makers' models as Bedrock spells them
 * (Amazon's own Nova / Ergo ids are in `Models.amazon`; Bedrock runtime takes several only
 * through an inference profile, `us.` / `global.`): Amazon's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.amazon]]`.bedrock`)
 * ([[io.cequence.openaiscala.domain.Models.bedrock]]).
 */
trait BedrockAmazonLlmModels {
  val global_amazon_ergo_1_0: String =
    define("bedrock", Llm, "global.amazon.ergo-1.0", of = Some("amazon.ergo-1.0"))

  val us_amazon_ergo_1_0: String =
    define("bedrock", Llm, "us.amazon.ergo-1.0", of = Some("amazon.ergo-1.0"))
}

/**
 * The ids on Amazon Bedrock (runtime and mantle) - other makers' models as Bedrock spells them
 * (Amazon's own Nova / Ergo ids are in `Models.amazon`; Bedrock runtime takes several only
 * through an inference profile, `us.` / `global.`): MiniMax's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.minimax]]`.bedrock`)
 * ([[io.cequence.openaiscala.domain.Models.bedrock]]).
 */
trait BedrockMiniMaxLlmModels {
  val minimax_m2_5: String =
    define("bedrock", Llm, "minimax.minimax-m2.5", of = Some("MiniMax-M2.5"))
}

/**
 * The ids on Amazon Bedrock (runtime and mantle) - other makers' models as Bedrock spells them
 * (Amazon's own Nova / Ergo ids are in `Models.amazon`; Bedrock runtime takes several only
 * through an inference profile, `us.` / `global.`): ZAI's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.zai]]`.bedrock`)
 * ([[io.cequence.openaiscala.domain.Models.bedrock]]).
 */
trait BedrockZAILlmModels {
  val zai_glm_4_7_flash: String = define("bedrock", Llm, "zai.glm-4.7-flash")

  val zai_glm_5: String = define("bedrock", Llm, "zai.glm-5")
}

/**
 * The ids on Amazon Bedrock (runtime and mantle) - other makers' models as Bedrock spells them
 * (Amazon's own Nova / Ergo ids are in `Models.amazon`; Bedrock runtime takes several only
 * through an inference profile, `us.` / `global.`): the LLMs of other makers
 * ([[io.cequence.openaiscala.domain.Models.bedrock]]).
 */
trait BedrockOtherLlmModels {
  // standard `/v1` base path
  val moonshotai_kimi_k2_5: String = define("bedrock", Llm, "moonshotai.kimi-k2.5")

  val qwen_qwen3_coder_next: String = define("bedrock", Llm, "qwen.qwen3-coder-next")

  val qwen_qwen3_235b_a22b_2507: String = define("bedrock", Llm, "qwen.qwen3-235b-a22b-2507")

  val nvidia_nemotron_nano_3_30b: String = define("bedrock", Llm, "nvidia.nemotron-nano-3-30b")
}

/**
 * The ids on Amazon Bedrock (runtime and mantle) - other makers' models as Bedrock spells them
 * (Amazon's own Nova / Ergo ids are in `Models.amazon`; Bedrock runtime takes several only
 * through an inference profile, `us.` / `global.`): retired - Anthropic's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.anthropic]]`.bedrock.graveyard`)
 * ([[io.cequence.openaiscala.domain.Models.bedrock.graveyard]]).
 */
trait BedrockAnthropicLlmGraveyard {
  @deprecated(
    "No longer offered on Amazon Bedrock (removed from the model catalog as of 2026-09-25)",
    "1.4.0"
  )
  val claude_opus_4_20250514_v1_0: String = define(
    "bedrock",
    Llm,
    "anthropic.claude-opus-4-20250514-v1:0",
    deprecated = true,
    of = Some("claude-opus-4-20250514")
  )

  @deprecated(
    "No longer offered on Amazon Bedrock (removed from the model catalog as of 2026-12-04)",
    "1.4.0"
  )
  val claude_sonnet_4_20250514_v1_0: String = define(
    "bedrock",
    Llm,
    "anthropic.claude-sonnet-4-20250514-v1:0",
    deprecated = true,
    of = Some("claude-sonnet-4-20250514")
  )

  @deprecated(
    "No longer offered on Amazon Bedrock (removed from the model catalog as of 2026-09-25)",
    "1.4.0"
  )
  val claude_3_7_sonnet_20250219_v1_0: String = define(
    "bedrock",
    Llm,
    "anthropic.claude-3-7-sonnet-20250219-v1:0",
    deprecated = true,
    of = Some("claude-3-7-sonnet-20250219")
  )

  @deprecated(
    "No longer offered on Amazon Bedrock (removed from the model catalog as of 2026-09-25)",
    "1.4.0"
  )
  val claude_3_5_sonnet_20241022_v2_0: String = define(
    "bedrock",
    Llm,
    "anthropic.claude-3-5-sonnet-20241022-v2:0",
    deprecated = true,
    of = Some("claude-3-5-sonnet-20241022")
  )

  @deprecated(
    "No longer offered on Amazon Bedrock (removed from the model catalog as of 2026-09-25)",
    "1.4.0"
  )
  val claude_3_5_sonnet_20240620_v1_0: String = define(
    "bedrock",
    Llm,
    "anthropic.claude-3-5-sonnet-20240620-v1:0",
    deprecated = true,
    of = Some("claude-3-5-sonnet-20240620")
  )

  @deprecated(
    "No longer offered on Amazon Bedrock (removed from the model catalog as of 2026-09-25)",
    "1.4.0"
  )
  val claude_3_5_haiku_20241022_v1_0: String = define(
    "bedrock",
    Llm,
    "anthropic.claude-3-5-haiku-20241022-v1:0",
    deprecated = true,
    of = Some("claude-3-5-haiku-20241022")
  )

  @deprecated(
    "No longer offered on Amazon Bedrock (removed from the model catalog as of 2026-09-25)",
    "1.4.0"
  )
  val claude_3_opus_20240229_v1_0: String = define(
    "bedrock",
    Llm,
    "anthropic.claude-3-opus-20240229-v1:0",
    deprecated = true,
    of = Some("claude-3-opus-20240229")
  )

  @deprecated(
    "No longer offered on Amazon Bedrock (removed from the model catalog as of 2026-09-25)",
    "1.4.0"
  )
  val claude_3_sonnet_20240229_v1_0: String = define(
    "bedrock",
    Llm,
    "anthropic.claude-3-sonnet-20240229-v1:0",
    deprecated = true,
    of = Some("claude-3-sonnet-20240229")
  )

  @deprecated(
    "No longer offered on Amazon Bedrock (removed from the model catalog as of 2026-09-25)",
    "1.4.0"
  )
  val claude_3_haiku_20240307_v1_0: String = define(
    "bedrock",
    Llm,
    "anthropic.claude-3-haiku-20240307-v1:0",
    deprecated = true,
    of = Some("claude-3-haiku-20240307")
  )
}
