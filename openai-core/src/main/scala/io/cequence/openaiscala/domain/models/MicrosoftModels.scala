// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * Microsoft's decision models (Microsoft Foundry deployments): the decision models
 * ([[io.cequence.openaiscala.domain.Models.microsoft]]).
 */
trait MicrosoftDecisionModels {
  // Microsoft's decision model on Microsoft Foundry (public preview 2026-10-09; built on Qwen3.5-9B;
  // TypeSafe's protocol at `<your Foundry endpoint>/providers/microsoft/v1/systemone`, $0.042 / 1M
  // input tokens; live-verified 2026-10-09) - `TypeSafeServiceFactory.microsoftFoundry`. The name as
  // the Foundry catalog and a deployment's `model` spell it; a request names your DEPLOYMENT of it
  // (`decision-1` by default), and the response reports the model lower-cased
  val microsoft_decision_1: String = define("microsoft", Decision, "Microsoft-Decision-1")
}
