// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * The ids on Fireworks AI - complete (`accounts/fireworks/models/...`), as its API takes them:
 * OpenAI's LLMs (also [[io.cequence.openaiscala.domain.Models.openai]]`.fireworks`)
 * ([[io.cequence.openaiscala.domain.Models.fireworks]]).
 */
trait FireworksOpenAILlmModels {
  // openai oss
  val gpt_oss_20b: String =
    define("fireworks", Llm, "accounts/fireworks/models/gpt-oss-20b") // fireworks

  val gpt_oss_120b: String =
    define("fireworks", Llm, "accounts/fireworks/models/gpt-oss-120b") // Fireworks, Cerebras
}

/**
 * The ids on Fireworks AI - complete (`accounts/fireworks/models/...`), as its API takes them:
 * Google's LLMs (also [[io.cequence.openaiscala.domain.Models.google]]`.fireworks`)
 * ([[io.cequence.openaiscala.domain.Models.fireworks]]).
 */
trait FireworksGoogleLlmModels {
  // Gemma
  val gemma2_9b_it: String =
    define("fireworks", Llm, "accounts/fireworks/models/gemma2-9b-it") // Fireworks AI

  val gemma_7b_it: String = define(
    "fireworks",
    Llm,
    "accounts/fireworks/models/gemma-7b-it"
  ) // Fireworks AI, OctoML, and Groq
}

/**
 * The ids on Fireworks AI - complete (`accounts/fireworks/models/...`), as its API takes them:
 * Mistral's LLMs (also [[io.cequence.openaiscala.domain.Models.mistral]]`.fireworks`)
 * ([[io.cequence.openaiscala.domain.Models.fireworks]]).
 */
trait FireworksMistralLlmModels {
  val mixtral_8x22b: String = define(
    "fireworks",
    Llm,
    "accounts/fireworks/models/mixtral-8x22b"
  ) // Fireworks AI and OctML (completion API)

  val mixtral_8x22b_instruct: String = define(
    "fireworks",
    Llm,
    "accounts/fireworks/models/mixtral-8x22b-instruct"
  ) // Fireworks AI and OctoML

  val mixtral_8x22b_hf: String =
    define("fireworks", Llm, "accounts/fireworks/models/mixtral-8x22b-hf") // Fireworks AI

  val mixtral_8x22b_instruct_hf: String = define(
    "fireworks",
    Llm,
    "accounts/fireworks/models/mixtral-8x22b-instruct-hf"
  ) // Fireworks AI

  val mixtral_8x7b_instruct: String = define(
    "fireworks",
    Llm,
    "accounts/fireworks/models/mixtral-8x7b-instruct"
  ) // Fireworks AI and OctoML

  val mistral_7b_instruct_4k: String = define(
    "fireworks",
    Llm,
    "accounts/fireworks/models/mistral-7b-instruct-4k"
  ) // Fireworks AI
}

/**
 * The ids on Fireworks AI - complete (`accounts/fireworks/models/...`), as its API takes them:
 * DeepSeek's LLMs (also [[io.cequence.openaiscala.domain.Models.deepseek]]`.fireworks`)
 * ([[io.cequence.openaiscala.domain.Models.fireworks]]).
 */
trait FireworksDeepSeekLlmModels {
  val deepseek_r1_distill_llama_70b: String = define(
    "fireworks",
    Llm,
    "accounts/fireworks/models/deepseek-r1-distill-llama-70b"
  ) // Groq and Fireworks (retired on Cerebras 2025-08-12)

  val deepseek_r1: String =
    define("fireworks", Llm, "accounts/fireworks/models/deepseek-r1") // Fireworks

  val deepseek_v3: String =
    define("fireworks", Llm, "accounts/fireworks/models/deepseek-v3") // Fireworks

  val deepseek_v3_0324: String =
    define("fireworks", Llm, "accounts/fireworks/models/deepseek-v3-0324") // Fireworks

  val deepseek_v2_lite_chat: String =
    define("fireworks", Llm, "accounts/fireworks/models/deepseek-v2-lite-chat") // Fireworks

  // DeepSeek V4.1 Flash - reasoning model, 1M context, tools + image input + strict json_schema
  // (live-verified 2026-09-11). Fireworks spells decimals with "p" (cf. glm-5p2, qwen3p8-max);
  // Novita's form is `Models.novita.deepseek_v4_1_flash`; Together AI lists it since
  // 2026-09-12. Not served by
  // DeepSeek's own API, SambaNova, Cerebras, Groq or Bedrock, whose newest DeepSeek is V3.2.
  val deepseek_v4p1_flash: String =
    define("fireworks", Llm, "accounts/fireworks/models/deepseek-v4p1-flash") // Fireworks
}

/**
 * The ids on Fireworks AI - complete (`accounts/fireworks/models/...`), as its API takes them:
 * Meta's LLMs (also [[io.cequence.openaiscala.domain.Models.meta]]`.fireworks`)
 * ([[io.cequence.openaiscala.domain.Models.fireworks]]).
 */
trait FireworksMetaLlmModels {
  // 17B x 128E, 400B params, 1 mil context
  val llama4_maverick_instruct_basic: String = define(
    "fireworks",
    Llm,
    "accounts/fireworks/models/llama4-maverick-instruct-basic"
  ) // Fireworks AI

  // 17B x 16E, 107B params, 128k context
  val llama4_scout_instruct_basic: String = define(
    "fireworks",
    Llm,
    "accounts/fireworks/models/llama4-scout-instruct-basic"
  ) // Fireworks AI

  val llama_v3p3_70b_instruct: String = define(
    "fireworks",
    Llm,
    "accounts/fireworks/models/llama-v3p3-70b-instruct"
  ) // Fireworks AI

  val llama_v3p2_1b_instruct: String = define(
    "fireworks",
    Llm,
    "accounts/fireworks/models/llama-v3p2-1b-instruct"
  ) // Fireworks AI

  val llama_v3p2_3b_instruct: String = define(
    "fireworks",
    Llm,
    "accounts/fireworks/models/llama-v3p2-3b-instruct"
  ) // Fireworks AI

  val llama_v3p2_11b_vision_instruct: String = define(
    "fireworks",
    Llm,
    "accounts/fireworks/models/llama-v3p2-11b-vision-instruct"
  ) // Fireworks AI

  val llama_v3p2_90b_vision_instruct: String = define(
    "fireworks",
    Llm,
    "accounts/fireworks/models/llama-v3p2-90b-vision-instruct"
  ) // Fireworks AI

  val llama_v3p1_405b_instruct: String = define(
    "fireworks",
    Llm,
    "accounts/fireworks/models/llama-v3p1-405b-instruct"
  ) // Fireworks AI

  val llama_v3p1_70b_instruct: String = define(
    "fireworks",
    Llm,
    "accounts/fireworks/models/llama-v3p1-70b-instruct"
  ) // Fireworks AI

  val llama_v3p1_8b_instruct: String = define(
    "fireworks",
    Llm,
    "accounts/fireworks/models/llama-v3p1-8b-instruct"
  ) // Fireworks AI

  val llama_v3_70b_instruct: String =
    define("fireworks", Llm, "accounts/fireworks/models/llama-v3-70b-instruct") // Fireworks AI

  val llama_v3_8b_instruct: String =
    define("fireworks", Llm, "accounts/fireworks/models/llama-v3-8b-instruct") // Fireworks AI

  val llama_v2_7b_chat: String =
    define("fireworks", Llm, "accounts/fireworks/models/llama-v2-7b-chat") // Fireworks AI

  val llama_v2_13b_chat: String =
    define("fireworks", Llm, "accounts/fireworks/models/llama-v2-13b-chat") // Fireworks AI

  val llama_v2_70b_chat: String =
    define("fireworks", Llm, "accounts/fireworks/models/llama-v2-70b-chat") // Fireworks AI

  val llama2_7b_summarize: String = define(
    "fireworks",
    Llm,
    "accounts/fireworks/models/llama2-7b-summarize"
  ) // Fireworks AI (completion)

  // Fireworks lists it (accounts/fireworks/models/muse-glimmer-30b) for on-demand deployments
  // only: `supportsServerless = false`, a plain serverless call is a 404 (2026-09-29)
  val muse_glimmer_30b: String = define(
    "fireworks",
    Llm,
    "accounts/fireworks/models/muse-glimmer-30b"
  ) // Fireworks AI (on-demand deployment)

  val muse_spark_open: String =
    define("fireworks", Llm, "accounts/fireworks/models/muse-spark-open") // Fireworks AI
}

/**
 * The ids on Fireworks AI - complete (`accounts/fireworks/models/...`), as its API takes them:
 * MiniMax's LLMs (also [[io.cequence.openaiscala.domain.Models.minimax]]`.fireworks`)
 * ([[io.cequence.openaiscala.domain.Models.fireworks]]).
 */
trait FireworksMiniMaxLlmModels {
  // MiniMax M2.x - MoE 230B total / 10B active, coding & agentic
  val minimax_m2: String = define(
    "fireworks",
    Llm,
    "accounts/fireworks/models/minimax-m2",
    of = Some("MiniMax-M2")
  ) // Fireworks AI

  val minimax_m2p1: String =
    define("fireworks", Llm, "accounts/fireworks/models/minimax-m2p1") // Fireworks AI

  val minimax_m2p5: String =
    define("fireworks", Llm, "accounts/fireworks/models/minimax-m2p5") // Fireworks AI

  val minimax_m2p7: String =
    define("fireworks", Llm, "accounts/fireworks/models/minimax-m2p7") // Fireworks AI
}

/**
 * The ids on Fireworks AI - complete (`accounts/fireworks/models/...`), as its API takes them:
 * the LLMs of other makers ([[io.cequence.openaiscala.domain.Models.fireworks]]).
 */
trait FireworksOtherLlmModels {
  val new_mixtral_chat: String =
    define("fireworks", Llm, "accounts/fireworks/models/new-mixtral-chat") // Fireworks AI

  val hermes_2_pro_mistral_7b: String =
    define("fireworks", Llm, "accounts/fireworks/models/hermes-2-pro-mistral-7b") // Fireworks

  // Other
  val phi_3_vision_128k_instruct: String = define(
    "fireworks",
    Llm,
    "accounts/fireworks/models/phi-3-vision-128k-instruct"
  ) // Fireworks AI

  val drbx_instruct: String =
    define("fireworks", Llm, "accounts/fireworks/models/dbrx-instruct") // Fireworks AI

  val firellava_13b: String =
    define("fireworks", Llm, "accounts/fireworks/models/firellava-13b") // Fireworks AI

  val firefunction_v1: String =
    define("fireworks", Llm, "accounts/fireworks/models/firefunction-v1") // Fireworks AI

  val bleat_adapter: String = define(
    "fireworks",
    Llm,
    "accounts/fireworks/models/bleat-adapter"
  ) // Fireworks AI (completion)

  val yi_large: String = define(
    "fireworks",
    Llm,
    "accounts/yi-01-ai/models/yi-large"
  ) // Fireworks AI - accounts/yi-01-ai/models/yi-large

  // Fireworks Research's Ember-1: Kimi K3 post-trained for ~40% fewer reasoning tokens; 1M
  // context, tools, image input (released 2026-09-24 as a two-week research preview)
  val ember_1: String =
    define("fireworks", Llm, "accounts/fireworks/models/ember-1") // Fireworks
}

/**
 * The ids on Fireworks AI - complete (`accounts/fireworks/models/...`), as its API takes them:
 * retired - Mistral's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.mistral]]`.fireworks.graveyard`)
 * ([[io.cequence.openaiscala.domain.Models.fireworks.graveyard]]).
 */
trait FireworksMistralLlmGraveyard {
  @deprecated("no longer served", "2.1.0")
  val mixtral_8x22b_instruct_preview: String = define(
    "fireworks",
    Llm,
    "accounts/fireworks/models/mixtral-8x22b-instruct-preview",
    deprecated = true
  ) // Fireworks AI
}
