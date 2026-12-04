// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * Perplexity's Sonar models and its decision models (the deciders): the LLMs
 * ([[io.cequence.openaiscala.domain.Models.perplexity]]).
 */
trait PerplexityLlmModels {
  // Sonar (Perplexity)
  // NOTE: Perplexity is retiring the Sonar Chat Completions endpoint (`/chat/completions`) on
  // 2026-09-27 in favour of its Agent API (`POST /v1/agent`, Responses-style contract). The
  // model ids below stay valid on the Agent API, but this library's SonarService/asOpenAI adapter
  // targets the chat-completions contract.
  // 128k context length
  val sonar_deep_research: String = define("perplexity", Llm, "sonar-deep-research")

  // 128k context length
  val sonar_reasoning_pro: String = define("perplexity", Llm, "sonar-reasoning-pro")

  // 200k context length
  val sonar_pro: String = define("perplexity", Llm, "sonar-pro")

  // 128k context length
  val sonar: String = define("perplexity", Llm, "sonar")
}

/**
 * Perplexity's Sonar models and its decision models (the deciders): the decision models
 * ([[io.cequence.openaiscala.domain.Models.perplexity]]).
 */
trait PerplexityDecisionModels {
  // Perplexity's multimodal decision models, served by its Decisions API (`POST
  // https://api.perplexity.ai/v1/decisions`, the System One question / answer format plus
  // images in the state) - `TypeSafeServiceFactory.perplexity` / `perplexityAsOpenAI`. v1.1
  // (2026-10-06; open weights under Apache-2.0 on a Qwen3.8-27B backbone, Decision Index 61.56
  // against v1's 56.4 per its model card, a 250k context) - live 2026-10-08 the two ids answered
  // byte for byte alike on nine questions, so the API serves one model under both names
  val pplx_decider_v1_1_27b: String = define("perplexity", Decision, "pplx-decider-v1.1-27b")

  val pplx_decider_v1_27b: String =
    define("perplexity", Decision, "pplx-decider-v1-27b") // 2026-10-01

  // v1.2 (2026-10-16): the next generation in two sizes, open weights on Hugging Face - 27B at
  // $0.02 / 1M input tokens and the 4B Flash at $0.01, all questions of a request answered in one
  // pass (up to 5x faster, per Perplexity); both read images. Live 2026-10-16 v1.1's id answered
  // exactly like v1.2 (the same probabilities and usage). `pplx-decider-latest` / `-flash-latest`
  // are the rolling aliases
  val pplx_decider_v1_2: String = define("perplexity", Decision, "pplx-decider-v1.2")

  val pplx_decider_flash_v1_2: String =
    define("perplexity", Decision, "pplx-decider-flash-v1.2")

  val pplx_decider_latest: String = define("perplexity", Decision, "pplx-decider-latest")

  val pplx_decider_flash_latest: String =
    define("perplexity", Decision, "pplx-decider-flash-latest")

  // v1.3 (2026-11-12): the next 27B / Flash pair, the same API contract; 262,144 tokens of
  // context, text + images. Live 2026-11-16 both answered (and `pplx-decider-latest`)
  val pplx_decider_v1_3: String = define("perplexity", Decision, "pplx-decider-v1.3")

  val pplx_decider_flash_v1_3: String =
    define("perplexity", Decision, "pplx-decider-flash-v1.3")
}

/**
 * Perplexity's Sonar models and its decision models (the deciders): retired - the LLMs
 * ([[io.cequence.openaiscala.domain.Models.perplexity.graveyard]]).
 */
trait PerplexityLlmGraveyard {
  // 128k context length
  @deprecated(
    "Removed by Perplexity - see https://docs.perplexity.ai/getting-started/models",
    "1.4.0"
  )
  val sonar_reasoning: String = define("perplexity", Llm, "sonar-reasoning", deprecated = true)

  // 128k context length
  @deprecated(
    "Removed by Perplexity - see https://docs.perplexity.ai/getting-started/models",
    "1.4.0"
  )
  val r1_1776: String = define("perplexity", Llm, "r1-1776", deprecated = true)

  // These models will be deprecated and will no longer be available to use after 2/22/2025
  // 127k context window
  @deprecated(
    "Removed by Perplexity - see https://docs.perplexity.ai/getting-started/models",
    "1.4.0"
  )
  val llama_3_1_sonar_small_128k_online: String =
    define("perplexity", Llm, "llama-3.1-sonar-small-128k-online", deprecated = true)

  @deprecated(
    "Removed by Perplexity - see https://docs.perplexity.ai/getting-started/models",
    "1.4.0"
  )
  val llama_3_1_sonar_large_128k_online: String =
    define("perplexity", Llm, "llama-3.1-sonar-large-128k-online", deprecated = true)

  @deprecated(
    "Removed by Perplexity - see https://docs.perplexity.ai/getting-started/models",
    "1.4.0"
  )
  val llama_3_1_sonar_huge_128k_online: String =
    define("perplexity", Llm, "llama-3.1-sonar-huge-128k-online", deprecated = true)
}
