// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * The ids on Together AI: OpenAI's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.openai]]`.together`)
 * ([[io.cequence.openaiscala.domain.Models.together]]).
 */
trait TogetherOpenAILlmModels {
  val openai_gpt_oss_120b: String =
    define("together", Llm, "openai/gpt-oss-120b") // groq, Together AI, Novita

  val openai_gpt_oss_20b: String =
    define("together", Llm, "openai/gpt-oss-20b") // groq, Together AI, Novita
}

/**
 * The ids on Together AI: Google's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.google]]`.together`)
 * ([[io.cequence.openaiscala.domain.Models.together]]).
 */
trait TogetherGoogleLlmModels {
  val gemma_2b_it: String = define("together", Llm, "google/gemma-2b-it") // Together AI

  val gemma_7b_it: String = define("together", Llm, "google/gemma-7b-it") // Together AI

  val gemma_2_9b_it: String = define("together", Llm, "google/gemma-2-9b-it") // Together AI

  val google_gemma_4_31b_it: String = define(
    "together",
    Llm,
    "google/gemma-4-31B-it",
    of = Some("gemma-4-31b-it")
  ) // Together AI

  val google_gemma_4_26b_a4b_it: String = define(
    "together",
    Llm,
    "google/gemma-4-26B-A4B-it",
    of = Some("gemma-4-26b-a4b-it")
  ) // Together AI
}

/**
 * The ids on Together AI: Mistral's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.mistral]]`.together`)
 * ([[io.cequence.openaiscala.domain.Models.together]]).
 */
trait TogetherMistralLlmModels {
  val mistral_7b_instruct_v0_1: String =
    define("together", Llm, "mistralai/Mistral-7B-Instruct-v0.1") // Together AI

  val mistral_7b_instruct_v0_2: String =
    define("together", Llm, "mistralai/Mistral-7B-Instruct-v0.2") // Together AI

  val mistral_7b_instruct_v0_3: String =
    define("together", Llm, "mistralai/Mistral-7B-Instruct-v0.3") // Together AI

  val mixtral_8x22b_instruct_v0_1: String =
    define("together", Llm, "mistralai/Mixtral-8x22B-Instruct-v0.1") // Together AI

  val mixtral_8x7b_instruct_v0_1: String =
    define("together", Llm, "mistralai/Mixtral-8x7B-Instruct-v0.1") // Together AI
}

/**
 * The ids on Together AI: DeepSeek's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.deepseek]]`.together`)
 * ([[io.cequence.openaiscala.domain.Models.together]]).
 */
trait TogetherDeepSeekLlmModels {
  val deepseek_coder_33b_instruct: String =
    define("together", Llm, "deepseek-ai/deepseek-coder-33b-instruct") // Together AI

  val deepseek_llm_67b_chat: String =
    define("together", Llm, "deepseek-ai/deepseek-llm-67b-chat") // Together AI

  val deepseek_ai_deepseek_r1_distill_llama_70b_free: String =
    define("together", Llm, "deepseek-ai/DeepSeek-R1-Distill-Llama-70B-free") // Together AI

  val deepseek_ai_deepseek_r1_distill_llama_70b: String =
    define("together", Llm, "deepseek-ai/DeepSeek-R1-Distill-Llama-70B") // Together AI

  val deepseek_ai_deepseek_r1_distill_qwen_14b: String =
    define("together", Llm, "deepseek-ai/DeepSeek-R1-Distill-Qwen-14B") // Together AI

  val deepseek_ai_deepseek_r1_distill_qwen_1_5b: String =
    define("together", Llm, "deepseek-ai/DeepSeek-R1-Distill-Qwen-1.5B") // Together AI

  val deepseek_ai_deepseek_r1: String =
    define("together", Llm, "deepseek-ai/DeepSeek-R1") // Together AI

  val deepseek_ai_deepseek_v3: String =
    define("together", Llm, "deepseek-ai/DeepSeek-V3") // Together AI

  val deepseek_ai_deepseek_v4_pro: String = define(
    "together",
    Llm,
    "deepseek-ai/DeepSeek-V4-Pro",
    of = Some("deepseek-v4-pro")
  ) // Together AI

  val deepseek_ai_deepseek_v4_pro_0813: String =
    define("together", Llm, "deepseek-ai/DeepSeek-V4-Pro-0813") // Together AI

  val deepseek_ai_deepseek_v4_flash_0731: String =
    define("together", Llm, "deepseek-ai/DeepSeek-V4-Flash-0731") // Together AI

  val deepseek_ai_deepseek_v4_1_flash: String =
    define("together", Llm, "deepseek-ai/DeepSeek-V4.1-Flash") // Together AI

  // DeepSeek-V4.1-Flash-1214 (2026-12-14): live 2026-12-22 every parameter taken, `none` = no
  // reasoning tokens, reasoning in `reasoning_content`, tools, strict json_schema enforced - no
  // rules needed
  val deepseek_ai_deepseek_v4_1_flash_1214: String =
    define("together", Llm, "deepseek-ai/DeepSeek-V4.1-Flash-1214") // Together AI
}

/**
 * The ids on Together AI: Meta's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.meta]]`.together`)
 * ([[io.cequence.openaiscala.domain.Models.together]]).
 */
trait TogetherMetaLlmModels {
  // Llama
  // 17B x 128E, 400B total params, 1M context window (500k currently supported)
  val meta_llama_llama_4_maverick_17b_128e_instruct_fp8: String =
    define("together", Llm, "meta-llama/Llama-4-Maverick-17B-128E-Instruct-FP8") // Together AI

  // 17B x 16E, 109B total params, 10M token context (300k currently supported)
  val meta_llama_llama_4_scout_17b_1eE_instruct: String =
    define("together", Llm, "meta-llama/Llama-4-Scout-17B-16E-Instruct") // Together AI

  val llama_3_3_70B_instruct_turbo: String =
    define("together", Llm, "meta-llama/Llama-3.3-70B-Instruct-Turbo") // Together AI

  val llama_3_3_70B_instruct_turbo_free: String =
    define("together", Llm, "meta-llama/Llama-3.3-70B-Instruct-Turbo-Free") // Together AI

  val llama_3_2_90b_vision_instruct_turbo: String =
    define("together", Llm, "meta-llama/Llama-3.2-90B-Vision-Instruct-Turbo") // Together AI

  val llama_3_2_11b_vision_instruct_turbo: String =
    define("together", Llm, "meta-llama/Llama-3.2-11B-Vision-Instruct-Turbo") // Together AI

  val llama_3_2_3b_instruct_turbo: String =
    define("together", Llm, "meta-llama/Llama-3.2-3B-Instruct-Turbo") // Together AI

  val llama_vision_free: String =
    define("together", Llm, "meta-llama/Llama-Vision-Free") // Together AI

  val meta_llama_3_1_405b_instruct_turbo: String =
    define("together", Llm, "meta-llama/Meta-Llama-3.1-405B-Instruct-Turbo") // Together AI

  val meta_llama_3_1_70b_instruct_turbo: String =
    define("together", Llm, "meta-llama/Meta-Llama-3.1-70B-Instruct-Turbo") // Together AI

  val meta_llama_3_1_8b_instruct_turbo: String =
    define("together", Llm, "meta-llama/Meta-Llama-3.1-8B-Instruct-Turbo") // Together AI

  val llama_2_13b_chat_hf: String =
    define("together", Llm, "meta-llama/Llama-2-13b-chat-hf") // Together AI

  val llama_2_70b_chat_hf: String =
    define("together", Llm, "meta-llama/Llama-2-70b-chat-hf") // Together AI

  val llama_2_7b_chat_hf: String =
    define("together", Llm, "meta-llama/Llama-2-7b-chat-hf") // Together AI

  val llama_3_70b_chat_hf: String =
    define("together", Llm, "meta-llama/Llama-3-70b-chat-hf") // Together AI

  val meta_llama_3_70B_instruct_turbo: String =
    define("together", Llm, "meta-llama/Meta-Llama-3-70B-Instruct-Turbo") // Together AI

  val llama_3_8b_chat_hf: String =
    define("together", Llm, "meta-llama/Llama-3-8b-chat-hf") // Together AI

  val codellama_13b_instruct_hf: String =
    define("together", Llm, "codellama/CodeLlama-13b-Instruct-hf") // Together AI

  val codellama_34b_instruct_hf: String =
    define("together", Llm, "codellama/CodeLlama-34b-Instruct-hf") // Together AI

  val codellama_70b_instruct_hf: String =
    define("together", Llm, "codellama/CodeLlama-70b-Instruct-hf") // Together AI

  val codellama_7b_instruct_hf: String =
    define("together", Llm, "codellama/CodeLlama-7b-Instruct-hf") // Together AI

  // Meta Muse Glimmer 30B - dense ~30B open-weights (Apache 2.0) multimodal agentic model,
  // distilled from Muse Spark. A reasoning model: its reasoning comes back as
  // `message.reasoning` / `delta.reasoning` and counts toward max_tokens (a small budget can
  // end in empty content); 128k context, tools (auto and forced - a forced call reports
  // finish_reason "stop", which the typed stream reports as tool_calls), image input, strict
  // json_schema (live-verified 2026-09-29).
  val meta_models_muse_glimmer_30b: String =
    define("together", Llm, "meta-models/Muse-Glimmer-30B") // Together AI

  val meta_models_muse_spark_open_816b_a42b: String = define(
    "together",
    Llm,
    "meta-models/Muse-Spark-Open-816B-A42B"
  ) // Together AI (and the Hugging Face weights)
}

/**
 * The ids on Together AI: MiniMax's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.minimax]]`.together`)
 * ([[io.cequence.openaiscala.domain.Models.together]]).
 */
trait TogetherMiniMaxLlmModels {
  val minimaxai_minimax_m2: String =
    define("together", Llm, "MiniMaxAI/MiniMax-M2", of = Some("MiniMax-M2")) // Together AI

  val minimaxai_minimax_m2_1: String =
    define("together", Llm, "MiniMaxAI/MiniMax-M2.1", of = Some("MiniMax-M2.1")) // Together AI

  val minimaxai_minimax_m2_5: String =
    define("together", Llm, "MiniMaxAI/MiniMax-M2.5", of = Some("MiniMax-M2.5")) // Together AI

  val minimaxai_minimax_m2_7: String =
    define("together", Llm, "MiniMaxAI/MiniMax-M2.7", of = Some("MiniMax-M2.7")) // Together AI

  val minimaxai_minimax_m3: String =
    define("together", Llm, "MiniMaxAI/MiniMax-M3", of = Some("MiniMax-M3")) // Together AI
}

/**
 * The ids on Together AI: ZAI's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.zai]]`.together`)
 * ([[io.cequence.openaiscala.domain.Models.together]]).
 */
trait TogetherZAILlmModels {
  val zai_org_glm_5_3: String = define("together", Llm, "zai-org/GLM-5.3") // Together AI

  val zai_org_glm_5_3_flash: String =
    define("together", Llm, "zai-org/GLM-5.3-Flash") // Together AI

  val zai_org_glm_5_2: String = define("together", Llm, "zai-org/GLM-5.2") // Together AI

  val zai_org_glm_5_1: String = define("together", Llm, "zai-org/GLM-5.1") // Together AI

  val zai_org_glm_5: String = define("together", Llm, "zai-org/GLM-5") // Together AI
}

/**
 * The ids on Together AI: Microsoft's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.microsoft]]`.together`)
 * ([[io.cequence.openaiscala.domain.Models.together]]).
 */
trait TogetherMicrosoftLlmModels {
  val wizardlm_2_8x22b: String =
    define("together", Llm, "microsoft/WizardLM-2-8x22B") // Together AI
}

/**
 * The ids on Together AI: the LLMs of other makers
 * ([[io.cequence.openaiscala.domain.Models.together]]).
 */
trait TogetherOtherLlmModels {
  val nous_hermes_2_mistral_7b_dpo: String =
    define("together", Llm, "NousResearch/Nous-Hermes-2-Mistral-7B-DPO") // Together AI

  val nous_hermes_2_mixtral_8x7b_dpo: String =
    define("together", Llm, "NousResearch/Nous-Hermes-2-Mixtral-8x7B-DPO") // Together AI

  val nous_hermes_2_mixtral_8x7b_sft: String =
    define("together", Llm, "NousResearch/Nous-Hermes-2-Mixtral-8x7B-SFT") // Together AI

  val mistral_7b_openorca: String =
    define("together", Llm, "Open-Orca/Mistral-7B-OpenOrca") // Together AI

  // Qwen
  val qwen2_vl_72b_instruct: String =
    define("together", Llm, "Qwen/Qwen2-VL-72B-Instruct") // Together AI - vision

  val qwen2_5_72b_instruct_turbo: String =
    define("together", Llm, "Qwen/Qwen2.5-72B-Instruct-Turbo") // Together AI

  val qwen_qwq_32b_preview: String =
    define("together", Llm, "qwen/qwq-32b-preview") // Together AI - reasoning

  val qwen1_5_0_5b_chat: String =
    define("together", Llm, "Qwen/Qwen1.5-0.5B-Chat") // Together AI

  val qwen1_5_1_8b_chat: String =
    define("together", Llm, "Qwen/Qwen1.5-1.8B-Chat") // Together AI

  val qwen1_5_110b_chat: String =
    define("together", Llm, "Qwen/Qwen1.5-110B-Chat") // Together AI

  val qwen1_5_14b_chat: String =
    define("together", Llm, "Qwen/Qwen1.5-14B-Chat") // Together AI

  val qwen1_5_32b_chat: String =
    define("together", Llm, "Qwen/Qwen1.5-32B-Chat") // Together AI

  val qwen1_5_4b_chat: String = define("together", Llm, "Qwen/Qwen1.5-4B-Chat") // Together AI

  val qwen1_5_72b_chat: String =
    define("together", Llm, "Qwen/Qwen1.5-72B-Chat") // Together AI

  val qwen1_5_7b_chat: String = define("together", Llm, "Qwen/Qwen1.5-7B-Chat") // Together AI

  val qwen2_72b_instruct: String =
    define("together", Llm, "Qwen/Qwen2-72B-Instruct") // Together AI

  val dbrx_instruct_databricks: String =
    define("together", Llm, "databricks/dbrx-instruct") // Together AI

  val dbrx_instruct_medaltv: String =
    define("together", Llm, "medaltv/dbrx-instruct") // Together AI

  val nous_hermes_2_yi_34b: String =
    define("together", Llm, "NousResearch/Nous-Hermes-2-Yi-34B") // Together AI

  val yi_34b_chat: String = define("together", Llm, "zero-one-ai/Yi-34B-Chat") // Together AI

  val chronos_hermes_13b: String =
    define("together", Llm, "Austism/chronos-hermes-13b") // Together AI

  val mythomax_l2_13b: String =
    define("together", Llm, "Gryphe/MythoMax-L2-13b") // Together AI

  val nous_capybara_7b_v1p9: String =
    define("together", Llm, "NousResearch/Nous-Capybara-7B-V1p9") // Together AI

  val nous_hermes_llama2_13b: String =
    define("together", Llm, "NousResearch/Nous-Hermes-Llama2-13b") // Together AI

  val nous_hermes_llama_2_7b: String =
    define("together", Llm, "NousResearch/Nous-Hermes-llama-2-7b") // Together AI

  val snowflake_arctic_instruct: String =
    define("together", Llm, "Snowflake/snowflake-arctic-instruct") // Together AI

  val remm_slerp_l2_13b: String =
    define("together", Llm, "Undi95/ReMM-SLERP-L2-13B") // Together AI

  val toppy_m_7b: String = define("together", Llm, "Undi95/Toppy-M-7B") // Together AI

  val wizardlm_13b_v1_2: String =
    define("together", Llm, "WizardLM/WizardLM-13B-V1.2") // Together AI

  val olmo_7b_instruct: String =
    define("together", Llm, "allenai/OLMo-7B-Instruct") // Together AI

  val dolphin_2_5_mixtral_8x7b: String =
    define("together", Llm, "cognitivecomputations/dolphin-2.5-mixtral-8x7b") // Together AI

  val platypus2_70b_instruct: String =
    define("together", Llm, "garage-bAInd/Platypus2-70B-instruct") // Together AI

  val vicuna_13b_v1_5: String = define("together", Llm, "lmsys/vicuna-13b-v1.5") // Together AI

  val vicuna_7b_v1_5: String = define("together", Llm, "lmsys/vicuna-7b-v1.5") // Together AI

  val openchat_3_5_1210: String =
    define("together", Llm, "openchat/openchat-3.5-1210") // Together AI

  val snorkel_mistral_pairrm_dpo: String =
    define("together", Llm, "snorkelai/Snorkel-Mistral-PairRM-DPO") // Together AI

  val openhermes_2_mistral_7b: String =
    define("together", Llm, "teknium/OpenHermes-2-Mistral-7B") // Together AI

  val openhermes_2p5_mistral_7b: String =
    define("together", Llm, "teknium/OpenHermes-2p5-Mistral-7B") // Together AI

  val stripedhyena_nous_7b: String =
    define("together", Llm, "togethercomputer/StripedHyena-Nous-7B") // Together AI

  val alpaca_7b: String = define("together", Llm, "togethercomputer/alpaca-7b") // Together AI

  val solar_10_7b_instruct_v1_0: String =
    define("together", Llm, "upstage/SOLAR-10.7B-Instruct-v1.0") // Together AI

  // Together AI - other 2026 open-weight flagships (listed 2026-09-10)
  val qwen_qwen3_8_flash: String = define("together", Llm, "Qwen/Qwen3.8-Flash") // Together AI

  val qwen_qwen3_8_2_4t_a95b: String =
    define("together", Llm, "Qwen/Qwen3.8-2.4T-A95B") // Together AI

  val qwen_qwen3_6_plus: String = define("together", Llm, "Qwen/Qwen3.6-Plus") // Together AI

  val moonshotai_kimi_k3: String = define("together", Llm, "moonshotai/Kimi-K3") // Together AI

  val moonshotai_kimi_k2_7_code: String =
    define("together", Llm, "moonshotai/Kimi-K2.7-Code") // Together AI

  val moonshotai_kimi_k2_6: String =
    define("together", Llm, "moonshotai/Kimi-K2.6") // Together AI

  val nvidia_nemotron_3_super_120b_a12b_fp8: String =
    define("together", Llm, "nvidia/NVIDIA-Nemotron-3-Super-120B-A12B-FP8") // Together AI

  val nvidia_nemotron_3_ultra_550b_a55b: String =
    define("together", Llm, "nvidia/nemotron-3-ultra-550b-a55b") // Together AI

  // On Together AI (live 2026-12-02): strict json_schema enforced, reasoning_effort none taken
  // (0 reasoning tokens). Hy4 (Tencent, 2026-11-04, the general release of HY4 preview), Kimi
  // K3.1 Pro (Moonshot, 2026-10-23, always reasons - effort low / high / max per its docs) and
  // Inkling 2 Small (Thinking Machines, 2026-11-05, a 594B / 17B-active mixture of experts)
  val tencent_hy4: String = define("together", Llm, "tencent/Hy4")

  val kimi_k3_1_pro: String = define("together", Llm, "moonshotai/Kimi-K3.1-Pro")

  val inkling_2_small: String = define("together", Llm, "thinkingmachines/Inkling-2-Small")
}

/**
 * The ids on Together AI: retired - Meta's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.meta]]`.together.graveyard`)
 * ([[io.cequence.openaiscala.domain.Models.together.graveyard]]).
 */
trait TogetherMetaLlmGraveyard {
  @deprecated("no longer served", "2.1.0")
  val meta_llama_3_70b_instruct: String = define(
    "together",
    Llm,
    "meta-llama/Meta-Llama-3-70B-Instruct",
    deprecated = true
  ) // Together AI

  @deprecated("no longer served", "2.1.0")
  val meta_llama_3_8b_instruct: String = define(
    "together",
    Llm,
    "meta-llama/Meta-Llama-3-8B-Instruct",
    deprecated = true
  ) // Together AI
}
