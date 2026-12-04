// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * The ids on Groq: OpenAI's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.openai]]`.groq`)
 * ([[io.cequence.openaiscala.domain.Models.groq]]).
 */
trait GroqOpenAILlmModels {
  val openai_gpt_oss_120b: String =
    define("groq", Llm, "openai/gpt-oss-120b") // groq, Together AI, Novita

  val openai_gpt_oss_20b: String =
    define("groq", Llm, "openai/gpt-oss-20b") // groq, Together AI, Novita

  // context 131,072
  val openai_gpt_oss_safeguard_20b: String =
    define("groq", Llm, "openai/gpt-oss-safeguard-20b")
}

/**
 * The ids on Groq: the LLMs of other makers ([[io.cequence.openaiscala.domain.Models.groq]]).
 */
trait GroqOtherLlmModels {
  // Groq (preview) - Qwen 3.8 / 3.6 27B dense; Groq's agentic compound systems are gone from its
  // catalog (404 `model_not_found` and absent from `/v1/models` on 2026-10-09)
  val qwen3_8_27b: String = define("groq", Llm, "qwen/qwen3.8-27b") // Groq

  val qwen3_6_27b: String = define("groq", Llm, "qwen/qwen3.6-27b") // Groq

  val allam_2_7b: String = define("groq", Llm, "allam-2-7b") // Groq (Arabic)
}

/**
 * The ids on Groq: OpenAI's audio models (speech, transcription, realtime) (also
 * [[io.cequence.openaiscala.domain.Models.openai]]`.groq`)
 * ([[io.cequence.openaiscala.domain.Models.groq]]).
 */
trait GroqOpenAIAudioModels {
  val whisper_large_v3: String = define("groq", Audio, "whisper-large-v3") // Groq (audio)

  val whisper_large_v3_turbo: String =
    define("groq", Audio, "whisper-large-v3-turbo") // Groq (audio)
}

/**
 * The ids on Groq: the audio models (speech, transcription, realtime) of other makers
 * ([[io.cequence.openaiscala.domain.Models.groq]]).
 */
trait GroqOtherAudioModels {
  val orpheus_v1_english: String =
    define("groq", Audio, "canopylabs/orpheus-v1-english") // Groq (TTS)

  val orpheus_arabic_saudi: String =
    define("groq", Audio, "canopylabs/orpheus-arabic-saudi") // Groq (TTS)
}

/**
 * The ids on Groq: Meta's moderation and guard models (also
 * [[io.cequence.openaiscala.domain.Models.meta]]`.groq`)
 * ([[io.cequence.openaiscala.domain.Models.groq]]).
 */
trait GroqMetaModerationModels {
  val llama_prompt_guard_2_22m: String =
    define("groq", Moderation, "meta-llama/llama-prompt-guard-2-22m") // Groq

  val llama_prompt_guard_2_86m: String =
    define("groq", Moderation, "meta-llama/llama-prompt-guard-2-86m") // Groq
}

/**
 * The ids on Groq: retired - Google's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.google]]`.groq.graveyard`)
 * ([[io.cequence.openaiscala.domain.Models.groq.graveyard]]).
 */
trait GroqGoogleLlmGraveyard {
  @deprecated(
    "No longer served by Groq - see https://console.groq.com/docs/deprecations",
    "2.1.0"
  )
  val gemma_7b_it: String =
    define("groq", Llm, "gemma-7b-it", deprecated = true) // Fireworks AI, OctoML, and Groq
}

/**
 * The ids on Groq: retired - Mistral's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.mistral]]`.groq.graveyard`)
 * ([[io.cequence.openaiscala.domain.Models.groq.graveyard]]).
 */
trait GroqMistralLlmGraveyard {
  // Mistral
  @deprecated("not listed by the Groq models endpoint as of 2026-09-10", "2.1.0")
  val mistral_saba_24b: String =
    define("groq", Llm, "mistral-saba-24b", deprecated = true) // Groq

  @deprecated("not listed by the Groq models endpoint as of 2026-09-10", "2.1.0")
  val mixtral_8x7b_32768: String =
    define("groq", Llm, "mixtral-8x7b-32768", deprecated = true) // Groq
}

/**
 * The ids on Groq: retired - DeepSeek's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.deepseek]]`.groq.graveyard`)
 * ([[io.cequence.openaiscala.domain.Models.groq.graveyard]]).
 */
trait GroqDeepSeekLlmGraveyard {
  @deprecated(
    "No longer served by Groq - see https://console.groq.com/docs/deprecations",
    "2.1.0"
  )
  val deepseek_r1_distill_llama_70b: String = define(
    "groq",
    Llm,
    "deepseek-r1-distill-llama-70b",
    deprecated = true
  ) // Groq and Fireworks (retired on Cerebras 2025-08-12)

  @deprecated("not listed by the Groq models endpoint as of 2026-09-10", "2.1.0")
  val deepseek_r1_distill_qwen_32b: String =
    define("groq", Llm, "deepseek-r1-distill-qwen-32b", deprecated = true) // Groq
}

/**
 * The ids on Groq: retired - Meta's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.meta]]`.groq.graveyard`)
 * ([[io.cequence.openaiscala.domain.Models.groq.graveyard]]).
 */
trait GroqMetaLlmGraveyard {
  // 17B x 16E, 107B params
  @deprecated("not listed by the Groq models endpoint as of 2026-09-10", "2.1.0")
  val llama_4_scout_17b_16e_instruct: String =
    define("groq", Llm, "meta-llama/llama-4-scout-17b-16e-instruct", deprecated = true) // Groq

  @deprecated(
    "No longer served by Groq - see https://console.groq.com/docs/deprecations",
    "2.1.0"
  )
  val llama_4_maverick_17b_128e_instruct: String = define(
    "groq",
    Llm,
    "meta-llama/llama-4-maverick-17b-128e-instruct",
    deprecated = true
  ) // Groq

  @deprecated("not listed by the Groq models endpoint as of 2026-09-10", "2.1.0")
  val llama_3_3_70b_versatile: String =
    define("groq", Llm, "llama-3.3-70b-versatile", deprecated = true) // Groq

  @deprecated("not listed by the Groq models endpoint as of 2026-09-10", "2.1.0")
  val llama_3_3_70b_specdec: String =
    define("groq", Llm, "llama-3.3-70b-specdec", deprecated = true) // Groq

  @deprecated("not listed by the Groq models endpoint as of 2026-09-10", "2.1.0")
  val llama_3_2_1b_preview: String =
    define("groq", Llm, "llama-3.2-1b-preview", deprecated = true) // Groq

  @deprecated("not listed by the Groq models endpoint as of 2026-09-10", "2.1.0")
  val llama_3_2_3b_preview: String =
    define("groq", Llm, "llama-3.2-3b-preview", deprecated = true) // Groq

  @deprecated("no longer served", "2.1.0")
  val llama_3_2_11b_text_preview: String =
    define("groq", Llm, "llama-3.2-11b-text-preview", deprecated = true) // Groq

  @deprecated("no longer served", "2.1.0")
  val llama_3_2_90b_text_preview: String =
    define("groq", Llm, "llama-3.2-90b-text-preview", deprecated = true) // Groq

  @deprecated("not listed by the Groq models endpoint as of 2026-09-10", "2.1.0")
  val llama_3_1_405b_reasoning: String =
    define("groq", Llm, "llama-3.1-405b-reasoning", deprecated = true) // Groq

  @deprecated("not listed by the Groq models endpoint as of 2026-09-10", "2.1.0")
  val llama_3_1_70b_versatile: String =
    define("groq", Llm, "llama-3.1-70b-versatile", deprecated = true) // Groq

  @deprecated("not listed by the Groq models endpoint as of 2026-09-10", "2.1.0")
  val llama_3_1_8b_instant: String =
    define("groq", Llm, "llama-3.1-8b-instant", deprecated = true) // Groq

  @deprecated("not listed by the Groq models endpoint as of 2026-09-10", "2.1.0")
  val llama3_70b_8192: String =
    define("groq", Llm, "llama3-70b-8192", deprecated = true) // Groq

  @deprecated("not listed by the Groq models endpoint as of 2026-09-10", "2.1.0")
  val llama3_8b_8192: String = define("groq", Llm, "llama3-8b-8192", deprecated = true) // Groq

  @deprecated("not listed by the Groq models endpoint as of 2026-09-10", "2.1.0")
  val llama2_70b_4096: String =
    define("groq", Llm, "llama2-70b-4096", deprecated = true) // Groq
}

/**
 * The ids on Groq: retired - the LLMs of other makers
 * ([[io.cequence.openaiscala.domain.Models.groq.graveyard]]).
 */
trait GroqOtherLlmGraveyard {
  @deprecated("Gone from Groq's catalog (404 since 2026-10-09)", "1.5.0")
  val groq_compound: String = define(
    "groq",
    Llm,
    "groq/compound",
    deprecated = true
  ) // Groq (agentic system with built-in web search / code exec)

  @deprecated("Gone from Groq's catalog (404 since 2026-10-09)", "1.5.0")
  val groq_compound_mini: String =
    define("groq", Llm, "groq/compound-mini", deprecated = true) // Groq

  @deprecated("not listed by the Groq models endpoint as of 2026-09-10", "2.1.0")
  val moonshotai_kimi_k2_instruct: String =
    define("groq", Llm, "moonshotai/kimi-k2-instruct", deprecated = true) // Groq

  // context 262,144
  @deprecated(
    "No longer served by Groq - see https://console.groq.com/docs/deprecations",
    "2.1.0"
  )
  val moonshotai_kimi_k2_instruct_0905: String =
    define("groq", Llm, "moonshotai/kimi-k2-instruct-0905", deprecated = true)
}
