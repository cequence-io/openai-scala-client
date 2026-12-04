// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * Amazon's own models (Nova, Ergo) - served by Bedrock: the LLMs
 * ([[io.cequence.openaiscala.domain.Models.amazon]]).
 */
trait AmazonLlmModels {
  // Nova (Bedrock)
  val amazon_nova_pro_v1_0: String = define("amazon", Llm, "amazon.nova-pro-v1:0")

  val amazon_nova_lite_v1_0: String = define("amazon", Llm, "amazon.nova-lite-v1:0")

  val amazon_nova_micro_v1_0: String = define("amazon", Llm, "amazon.nova-micro-v1:0")

  // Amazon Ergo 1.0 (2026-12-01): an open-weight mixture of experts (1.1T / 55B active) for
  // agentic coding and professional work - text only, 1M context, 131,072 output tokens, $1 / $3
  // per 1M (the global profile). On Bedrock runtime's chat completions (and Responses, Converse)
  // through an inference profile only - `global.` and `us.`; the bare id is a 400 ("on-demand
  // throughput isn't supported"), `eu.` an invalid id. Live 2026-12-02: always reasons -
  // reasoning_effort low..max (none / minimal 400s, sent as low), temperature / top_p /
  // penalties only at their defaults (1 / 0.99 / 0 - dropped: ChatCompletionSettingsConversions.
  // amazonErgo), n > 1 a 400; strict json_schema enforced, tools incl. required, flex / priority
  val amazon_ergo_1_0: String = define("amazon", Llm, "amazon.ergo-1.0")
}
