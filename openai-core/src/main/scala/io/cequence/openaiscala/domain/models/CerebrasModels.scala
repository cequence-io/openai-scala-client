// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * The ids on Cerebras: OpenAI's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.openai]]`.cerebras`)
 * ([[io.cequence.openaiscala.domain.Models.cerebras]]).
 */
trait CerebrasOpenAILlmModels {
  val gpt_oss_120b: String = define("cerebras", Llm, "gpt-oss-120b") // Cerebras
}

/**
 * The ids on Cerebras: the LLMs of other makers
 * ([[io.cequence.openaiscala.domain.Models.cerebras]]).
 */
trait CerebrasOtherLlmModels {
  // Cerebras public endpoints (2026-09) serve only gpt-oss-120b and qwen-3.8-27b; the models it
  // retired are in its graveyard (see https://inference-docs.cerebras.ai/support/deprecation).
  // Qwen 3.8 27B on Cerebras: 128K context / 40K output (paid; 64K / 32K free), tool calling,
  // strict structured outputs, image input (base64 PNG/JPEG), reasoning on by default
  // (`reasoning_effort = none` disables it)
  val qwen_3_8_27b: String = define("cerebras", Llm, "qwen-3.8-27b") // Cerebras
}

/**
 * The ids on Cerebras: retired - Google's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.google]]`.cerebras.graveyard`)
 * ([[io.cequence.openaiscala.domain.Models.cerebras.graveyard]]).
 */
trait CerebrasGoogleLlmGraveyard {
  @deprecated(
    "deprecated on Cerebras 2026-09-03 (use qwen-3.8-27b); still served 2026-09-10",
    "2.1.0"
  )
  val gemma_4_31b: String =
    define("cerebras", Llm, "gemma-4-31b", deprecated = true) // Cerebras
}

/**
 * The ids on Cerebras: retired - DeepSeek's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.deepseek]]`.cerebras.graveyard`)
 * ([[io.cequence.openaiscala.domain.Models.cerebras.graveyard]]).
 */
trait CerebrasDeepSeekLlmGraveyard {
  @deprecated("No longer served by Cerebras", "2.1.0")
  val deepseek_r1_distill_llama_70b: String = define(
    "cerebras",
    Llm,
    "deepseek-r1-distill-llama-70b",
    deprecated = true
  ) // Groq and Fireworks (retired on Cerebras 2025-08-12)
}

/**
 * The ids on Cerebras: retired - Meta's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.meta]]`.cerebras.graveyard`)
 * ([[io.cequence.openaiscala.domain.Models.cerebras.graveyard]]).
 */
trait CerebrasMetaLlmGraveyard {
  @deprecated("retired on Cerebras 2025-11-03 (use gpt-oss-120b / qwen-3.8-27b)", "2.1.0")
  val llama_4_scout_17b_16e_instruct: String =
    define("cerebras", Llm, "llama-4-scout-17b-16e-instruct", deprecated = true) // Cerebras

  @deprecated("retired on Cerebras 2026-02-16 (use gpt-oss-120b)", "2.1.0")
  val llama_3_3_70b: String =
    define("cerebras", Llm, "llama-3.3-70b", deprecated = true) // Cerebras

  @deprecated("retired on Cerebras 2026-05-27 (use gpt-oss-120b)", "2.1.0")
  val llama3_1_8b: String =
    define("cerebras", Llm, "llama3.1-8b", deprecated = true) // Cerebras

  @deprecated("retired on Cerebras 2025-01-17", "2.1.0")
  val llama3_1_70b: String =
    define("cerebras", Llm, "llama3.1-70b", deprecated = true) // Cerebras
}
