// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * The ids on Novita AI: OpenAI's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.openai]]`.novita`)
 * ([[io.cequence.openaiscala.domain.Models.novita]]).
 */
trait NovitaOpenAILlmModels {
  val openai_gpt_oss_120b: String =
    define("novita", Llm, "openai/gpt-oss-120b") // groq, Together AI, Novita

  val openai_gpt_oss_20b: String =
    define("novita", Llm, "openai/gpt-oss-20b") // groq, Together AI, Novita
}

/**
 * The ids on Novita AI: Google's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.google]]`.novita`)
 * ([[io.cequence.openaiscala.domain.Models.novita]]).
 */
trait NovitaGoogleLlmModels {
  val gemma_4_31b_it: String =
    define("novita", Llm, "google/gemma-4-31b-it", of = Some("gemma-4-31b-it"))

  val gemma_2_9b_it: String = define("novita", Llm, "google/gemma-2-9b-it")
}

/**
 * The ids on Novita AI: Mistral's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.mistral]]`.novita`)
 * ([[io.cequence.openaiscala.domain.Models.novita]]).
 */
trait NovitaMistralLlmModels {
  val mistral_nemo: String = define("novita", Llm, "mistralai/mistral-nemo")

  val mistral_7b_instruct: String = define("novita", Llm, "mistralai/mistral-7b-instruct")
}

/**
 * The ids on Novita AI: DeepSeek's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.deepseek]]`.novita`)
 * ([[io.cequence.openaiscala.domain.Models.novita]]).
 */
trait NovitaDeepSeekLlmModels {
  // Novita
  // Novita - 2026 additions (listed 2026-09-10)
  // the only spelling Novita accepts - the `deepseek/` prefix is mandatory and `v4p1` is
  // rejected there (Fireworks is the mirror image: see `deepseek_v4p1_flash`)
  val deepseek_v4_1_flash: String = define("novita", Llm, "deepseek/deepseek-v4.1-flash")

  val deepseek_v4_flash: String =
    define("novita", Llm, "deepseek/deepseek-v4-flash", of = Some("deepseek-v4-flash"))

  val deepseek_v4_flash_vision_exp: String = define(
    "novita",
    Llm,
    "deepseek/deepseek-v4-flash-vision-exp",
    of = Some("deepseek-v4-flash-vision-exp")
  )

  val deepseek_v4_pro: String =
    define("novita", Llm, "deepseek/deepseek-v4-pro", of = Some("deepseek-v4-pro"))

  val deepseek_v3_2: String = define("novita", Llm, "deepseek/deepseek-v3.2")

  val deepseek_v3_1: String = define("novita", Llm, "deepseek/deepseek-v3.1")

  val deepseek_r1: String = define("novita", Llm, "deepseek/deepseek-r1")

  val deepseek_v3: String = define("novita", Llm, "deepseek/deepseek_v3")

  val deepseek_r1_distill_llama_70b: String =
    define("novita", Llm, "deepseek/deepseek-r1-distill-llama-70b")

  val deepseek_r1_distill_qwen_14b: String =
    define("novita", Llm, "deepseek/deepseek-r1-distill-qwen-14b")

  val deepseek_r1_distill_qwen_32b: String =
    define("novita", Llm, "deepseek/deepseek-r1-distill-qwen-32b")

  val deepseek_r1_distill_llama_8b: String =
    define("novita", Llm, "deepseek/deepseek-r1-distill-llama-8b")
}

/**
 * The ids on Novita AI: Meta's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.meta]]`.novita`)
 * ([[io.cequence.openaiscala.domain.Models.novita]]).
 */
trait NovitaMetaLlmModels {
  val llama_3_3_70b_instruct: String =
    define("novita", Llm, "meta-llama/llama-3.3-70b-instruct")

  val llama_3_1_8b_instruct: String = define("novita", Llm, "meta-llama/llama-3.1-8b-instruct")

  val llama_3_1_70b_instruct: String =
    define("novita", Llm, "meta-llama/llama-3.1-70b-instruct")

  val llama_3_8b_instruct: String = define("novita", Llm, "meta-llama/llama-3-8b-instruct")

  val llama_3_70b_instruct: String = define("novita", Llm, "meta-llama/llama-3-70b-instruct")

  val llama_3_2_1b_instruct: String = define("novita", Llm, "meta-llama/llama-3.2-1b-instruct")

  val llama_3_2_11b_vision_instruct: String =
    define("novita", Llm, "meta-llama/llama-3.2-11b-vision-instruct")

  val llama_3_2_3b_instruct: String = define("novita", Llm, "meta-llama/llama-3.2-3b-instruct")

  val llama_3_1_8b_instruct_bf16: String =
    define("novita", Llm, "meta-llama/llama-3.1-8b-instruct-bf16")
}

/**
 * The ids on Novita AI: MiniMax's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.minimax]]`.novita`)
 * ([[io.cequence.openaiscala.domain.Models.novita]]).
 */
trait NovitaMiniMaxLlmModels {
  val minimax_m3: String = define("novita", Llm, "minimax/minimax-m3", of = Some("MiniMax-M3"))

  val minimax_m2_7: String =
    define("novita", Llm, "minimax/minimax-m2.7", of = Some("MiniMax-M2.7"))

  val minimax_m2_5: String =
    define("novita", Llm, "minimax/minimax-m2.5", of = Some("MiniMax-M2.5"))
}

/**
 * The ids on Novita AI: ZAI's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.zai]]`.novita`)
 * ([[io.cequence.openaiscala.domain.Models.novita]]).
 */
trait NovitaZAILlmModels {
  val glm_5_3: String = define("novita", Llm, "zai-org/glm-5.3")

  val glm_5_3_flash: String = define("novita", Llm, "zai-org/glm-5.3-flash")

  val glm_5_2: String = define("novita", Llm, "zai-org/glm-5.2")

  val glm_5: String = define("novita", Llm, "zai-org/glm-5")
}

/**
 * The ids on Novita AI: Microsoft's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.microsoft]]`.novita`)
 * ([[io.cequence.openaiscala.domain.Models.novita]]).
 */
trait NovitaMicrosoftLlmModels {
  val wizardlm_2_8x22b: String = define("novita", Llm, "microsoft/wizardlm-2-8x22b")
}

/**
 * The ids on Novita AI: the LLMs of other makers
 * ([[io.cequence.openaiscala.domain.Models.novita]]).
 */
trait NovitaOtherLlmModels {
  // Tencent HY4 preview (2026-10) and HY3 - the same id on Novita and OpenRouter. Live 2026-10-13
  // through OpenRouter (served by Novita, SiliconFlow or Makora): HY4 preview reasons and calls
  // tools, but its json_schema output is flaky - runs of whitespace, once an empty field - while
  // JSON-object mode with the schema in the prompt answered 5 of 5, so it is left out of
  // `models-supporting-json-schema`; its text may end in a stray `</think:opensource>` tag
  val tencent_hy4_preview: String = define("novita", Llm, "tencent/hy4-preview")

  val tencent_hy3: String = define("novita", Llm, "tencent/hy3")

  val qwen3_8_max: String = define("novita", Llm, "qwen/qwen3.8-max")

  val qwen3_8_flash: String = define("novita", Llm, "qwen/qwen3.8-flash")

  val qwen3_8_2_4t_a95b: String = define("novita", Llm, "qwen/qwen3.8-2.4t-a95b")

  val qwen3_6_plus: String = define("novita", Llm, "qwen/qwen3.6-plus")

  val kimi_k3: String = define("novita", Llm, "moonshotai/kimi-k3")

  val kimi_k2_7_code: String = define("novita", Llm, "moonshotai/kimi-k2.7-code")

  val kimi_k2_6: String = define("novita", Llm, "moonshotai/kimi-k2.6")

  val kimi_k2_5: String = define("novita", Llm, "moonshotai/kimi-k2.5")

  val l3_8b_stheno_v3_2: String = define("novita", Llm, "Sao10K/L3-8B-Stheno-v3.2")

  val mythomax_l2_13b: String = define("novita", Llm, "gryphe/mythomax-l2-13b")

  val qwen_2_5_72b_instruct: String = define("novita", Llm, "qwen/qwen-2.5-72b-instruct")

  val openchat_7b: String = define("novita", Llm, "openchat/openchat-7b")

  val hermes_2_pro_llama_3_8b: String =
    define("novita", Llm, "nousresearch/hermes-2-pro-llama-3-8b")

  val l3_70b_euryale_v2_1: String = define("novita", Llm, "sao10k/l3-70b-euryale-v2.1")

  val dolphin_mixtral_8x22b: String =
    define("novita", Llm, "cognitivecomputations/dolphin-mixtral-8x22b")

  val airoboros_l2_70b: String = define("novita", Llm, "jondurbin/airoboros-l2-70b")

  val nous_hermes_llama2_13b: String =
    define("novita", Llm, "nousresearch/nous-hermes-llama2-13b")

  val openhermes_2_5_mistral_7b: String =
    define("novita", Llm, "teknium/openhermes-2.5-mistral-7b")

  val midnight_rose_70b: String = define("novita", Llm, "sophosympatheia/midnight-rose-70b")

  val l3_8b_lunaris: String = define("novita", Llm, "sao10k/l3-8b-lunaris")

  val qwen_2_vl_72b_instruct: String = define("novita", Llm, "qwen/qwen-2-vl-72b-instruct")

  val l31_70b_euryale_v2_2: String = define("novita", Llm, "sao10k/l31-70b-euryale-v2.2")

  val qwen_2_7b_instruct: String = define("novita", Llm, "qwen/qwen-2-7b-instruct")
}
