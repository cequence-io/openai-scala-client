// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * Bespoke Labs' decision models (Nimble): the decision models
 * ([[io.cequence.openaiscala.domain.Models.bespoke]]).
 */
trait BespokeDecisionModels {
  // Bespoke Labs' Nimble decision models (launched ~2026-10-18): TypeSafe's protocol at
  // `POST https://api.bespokelabs.ai/v1/systemone` (typesafe-client's
  // `DecisionProviderSettings.bespoke`); `nimble-latest` moves to newer models, today it is
  // `nimble-v4-max` (27B)
  val nimble_latest: String = define("bespoke", Decision, "nimble-latest")

  val nimble_v4_max: String = define("bespoke", Decision, "nimble-v4-max")
}
