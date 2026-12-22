// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * Subquadratic's models (SubQ Snap decision models, SubQ Savant): the LLMs
 * ([[io.cequence.openaiscala.domain.Models.subq]]).
 */
trait SubQLlmModels {
  // SubQ Savant (Subquadratic, preview since 2026-12-02; `ChatProviderSettings.subq`): a
  // long-context model - 4M tokens, text and images in - over OpenAI-compatible chat
  // completions and the Responses API, $0.10 / $0.50 per 1M tokens (cached input $0.01), no long
  // context premium. Live 2026-12-02 (raw): it always reasons (`reasoning_effort` low / high /
  // max, minimal / medium / xhigh run as low / high / max, `none` a 400) and returns the reasoning
  // as `reasoning` (sync) / `delta.reasoning` (stream); temperature only 1, logprobs /
  // top_logprobs / logit_bias 400s - all handled by `ChatProviderSettings.subq`;
  // strict json_schema enforced, json_object, tools (auto / none / required / named - forced
  // choices accepted despite the docs), n up to 8, stop, seed, penalties fine; a stream reports
  // its usage with or without stream_options. `subq-savant-latest` = 1.4 that day
  val subq_savant_1_4: String = define("subq", Llm, "subq-savant-1.4")

  // SubQ Savant 1.5 (listed 2026-12-21; OpenRouter `subquadratic/subq-savant-1.5` $0.05 / $0.25
  // per 1M, 4,194,304 context): live 2026-12-22 (raw, 15 cases) exactly 1.4's rules - `none`,
  // temperature other than 1, logprobs and logit_bias 400s, strict json_schema enforced;
  // SubQSavantSmokeTest 12/12. `subq-savant-latest` answers under its own name, so which build it
  // is cannot be told
  val subq_savant_1_5: String = define("subq", Llm, "subq-savant-1.5")

  val subq_savant_latest: String = define("subq", Llm, "subq-savant-latest")
}

/**
 * Subquadratic's models (SubQ Snap decision models, SubQ Savant): the decision models
 * ([[io.cequence.openaiscala.domain.Models.subq]]).
 */
trait SubQDecisionModels {
  // SubQ Snap (Subquadratic, public preview since 2026-10-12) - a long-context decision model
  // on TypeSafe's protocol at `POST https://api.subq.ai/v1/systemone` (typesafe-client's
  // `DecisionProviderSettings.subq`): text + up to 4 images, at most 295,957 input tokens (its
  // own count, live 2026-10-12), $0.05 / 1M
  val subq_snap_preview: String = define("subq", Decision, "subq-snap-preview")

  // SubQ Snap 1.1 (listed by 2026-10-29, public preview) - SubQ's default decision model
  val subq_snap_1_1: String = define("subq", Decision, "subq-snap-1.1")

  // SubQ Snap 1.2 (listed 2026-11-16) and the rolling `subq-snap-latest` (= 1.2 that day - the
  // same answers, live)
  val subq_snap_1_2: String = define("subq", Decision, "subq-snap-1.2")

  val subq_snap_latest: String = define("subq", Decision, "subq-snap-latest")

  // SubQ Snap 1.3 (listed 2026-12-09)
  val subq_snap_1_3: String = define("subq", Decision, "subq-snap-1.3")
}
