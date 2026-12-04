// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * Sarvam AI's decision model: the decision models
 * ([[io.cequence.openaiscala.domain.Models.sarvam]]).
 */
trait SarvamDecisionModels {
  // Sarvam Prism (announced 2026-11-03): Sarvam's System-1 decision model on Sarvam 105B,
  // English, 10 Indian languages and Hinglish, TypeSafe's protocol at
  // `POST https://api.sarvam.ai/v2/systemone` (typesafe-client's `DecisionProviderSettings.sarvam`)
  val prism: String = define("sarvam", Decision, "sarvam-prism")
}
