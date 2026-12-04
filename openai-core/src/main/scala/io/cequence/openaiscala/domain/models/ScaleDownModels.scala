// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * ScaleDown's decision models (Classify): the decision models
 * ([[io.cequence.openaiscala.domain.Models.scaledown]]).
 */
trait ScaleDownDecisionModels {
  // ScaleDown's Classify (2026-10-13), a Constrained Decoding Model: TypeSafe's protocol in text
  // only at `POST https://api.scaledown.xyz/v1/scaledown` (typesafe-client's
  // `DecisionProviderSettings.scaleDown`, key in `x-api-key`); text + one document (an image or a
  // PDF), 1M context, $0.05 / 1M input tokens billed once per question. `classify` is always the
  // latest version, `classify-1` pinned (the same model on its launch day)
  val classify_1: String = define("scaledown", Decision, "classify-1")

  val classify: String = define("scaledown", Decision, "classify")
}
