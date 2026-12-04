// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * The ids on OctoAI (OctoML; the service was shut down in 2024): retired - Google's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.google]]`.octoML.graveyard`)
 * ([[io.cequence.openaiscala.domain.Models.octoML.graveyard]]).
 */
trait OctoMLGoogleLlmGraveyard {
  @deprecated("No longer served - OctoAI (OctoML) was shut down in 2024", "2.1.0")
  val gemma_7b_it: String =
    define("octoML", Llm, "gemma-7b-it", deprecated = true) // Fireworks AI, OctoML, and Groq
}

/**
 * The ids on OctoAI (OctoML; the service was shut down in 2024): retired - Mistral's LLMs
 * (also [[io.cequence.openaiscala.domain.Models.mistral]]`.octoML.graveyard`)
 * ([[io.cequence.openaiscala.domain.Models.octoML.graveyard]]).
 */
trait OctoMLMistralLlmGraveyard {
  @deprecated("No longer served - OctoAI (OctoML) was shut down in 2024", "2.1.0")
  val mixtral_8x22b: String =
    define(
      "octoML",
      Llm,
      "mixtral-8x22b",
      deprecated = true
    ) // Fireworks AI and OctML (completion API)

  @deprecated("No longer served - OctoAI (OctoML) was shut down in 2024", "2.1.0")
  val mixtral_8x22b_instruct: String =
    define(
      "octoML",
      Llm,
      "mixtral-8x22b-instruct",
      deprecated = true
    ) // Fireworks AI and OctoML

  @deprecated("No longer served - OctoAI (OctoML) was shut down in 2024", "2.1.0")
  val mixtral_8x22b_finetuned: String =
    define("octoML", Llm, "mixtral-8x22b-finetuned", deprecated = true) // OctoML

  @deprecated("No longer served - OctoAI (OctoML) was shut down in 2024", "2.1.0")
  val mistral_7b_instruct: String =
    define("octoML", Llm, "mistral-7b-instruct", deprecated = true) // OctoML

  @deprecated("No longer served - OctoAI (OctoML) was shut down in 2024", "2.1.0")
  val mixtral_8x7b_instruct: String =
    define(
      "octoML",
      Llm,
      "mixtral-8x7b-instruct",
      deprecated = true
    ) // Fireworks AI and OctoML
}

/**
 * The ids on OctoAI (OctoML; the service was shut down in 2024): retired - Meta's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.meta]]`.octoML.graveyard`)
 * ([[io.cequence.openaiscala.domain.Models.octoML.graveyard]]).
 */
trait OctoMLMetaLlmGraveyard {
  @deprecated("No longer served - OctoAI (OctoML) was shut down in 2024", "2.1.0")
  val meta_llama_3_1_405b_instruct: String =
    define("octoML", Llm, "meta-llama-3.1-405b-instruct", deprecated = true) // OctoML

  @deprecated("No longer served - OctoAI (OctoML) was shut down in 2024", "2.1.0")
  val meta_llama_3_1_70b_instruct: String =
    define("octoML", Llm, "meta-llama-3.1-70b-instruct", deprecated = true) // OctoML

  @deprecated("No longer served - OctoAI (OctoML) was shut down in 2024", "2.1.0")
  val meta_llama_3_1_8b_instruct: String =
    define("octoML", Llm, "meta-llama-3.1-8b-instruct", deprecated = true) // OctoML

  @deprecated("No longer served - OctoAI (OctoML) was shut down in 2024", "2.1.0")
  val meta_llama_3_70b_instruct: String =
    define("octoML", Llm, "meta-llama-3-70b-instruct", deprecated = true) // OctoML

  @deprecated("No longer served - OctoAI (OctoML) was shut down in 2024", "2.1.0")
  val meta_llama_3_8b_instruct: String =
    define("octoML", Llm, "meta-llama-3-8b-instruct", deprecated = true) // OctoML

  @deprecated("No longer served - OctoAI (OctoML) was shut down in 2024", "2.1.0")
  val llama_2_7b_chat: String = define("octoML", Llm, "llama-2-7b-chat", deprecated = true)

  @deprecated("No longer served - OctoAI (OctoML) was shut down in 2024", "2.1.0")
  val llama_2_13b_chat: String =
    define("octoML", Llm, "llama-2-13b-chat", deprecated = true) // OctoML

  @deprecated("No longer served - OctoAI (OctoML) was shut down in 2024", "2.1.0")
  val llama_2_70b_chat: String =
    define("octoML", Llm, "llama-2-70b-chat", deprecated = true) // OctoML
}

/**
 * The ids on OctoAI (OctoML; the service was shut down in 2024): retired - the LLMs of other
 * makers ([[io.cequence.openaiscala.domain.Models.octoML.graveyard]]).
 */
trait OctoMLOtherLlmGraveyard {
  @deprecated("No longer served - OctoAI (OctoML) was shut down in 2024", "2.1.0")
  val hermes_2_pro_llama_3_8b: String =
    define("octoML", Llm, "hermes-2-pro-llama-3-8b", deprecated = true) // OctoML

  @deprecated("No longer served - OctoAI (OctoML) was shut down in 2024", "2.1.0")
  val nous_hermes_2_mixtral_8x7b_dpo: String =
    define("octoML", Llm, "nous-hermes-2-mixtral-8x7b-dpo", deprecated = true) // OctoML

  @deprecated("No longer served - OctoAI (OctoML) was shut down in 2024", "2.1.0")
  val nous_hermes_2_mistral_7b_dpo: String =
    define("octoML", Llm, "nous-hermes-2-mistral-7b-dpo", deprecated = true) // OctoML

  @deprecated("No longer served - OctoAI (OctoML) was shut down in 2024", "2.1.0")
  val smaug_72b_chat: String =
    define("octoML", Llm, "smaug-72b-chat", deprecated = true) // OctoML
}

/**
 * The ids on OctoAI (OctoML; the service was shut down in 2024): retired - Meta's moderation
 * and guard models (also [[io.cequence.openaiscala.domain.Models.meta]]`.octoML.graveyard`)
 * ([[io.cequence.openaiscala.domain.Models.octoML.graveyard]]).
 */
trait OctoMLMetaModerationGraveyard {
  @deprecated("No longer served - OctoAI (OctoML) was shut down in 2024", "2.1.0")
  val llamaguard_7b: String =
    define("octoML", Moderation, "llamaguard-7b", deprecated = true) // OctoML
}
