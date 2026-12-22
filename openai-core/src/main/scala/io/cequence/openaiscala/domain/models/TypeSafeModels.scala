// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * TypeSafe AI's decision models (Jev): the decision models
 * ([[io.cequence.openaiscala.domain.Models.typesafe]]).
 */
trait TypeSafeDecisionModels {
  // TypeSafe AI (typesafe.ai) - System One decision models, `POST /v1/systemone` via the
  // typesafe-client module (not chat). Facts as of 2026-09-17 (docs.typesafe.ai/models +
  // live probes): input $0.042 / 1M tokens ($42 / 1B), output tokens FREE (unmetered);
  // input limits 33,024 tokens per question and ~65.8k per request (state + every question) by
  // Jev's own count (live 2026-10-14; the docs say 32k / 64k) - one more is a 400
  // max_tokens_exceeded (-> OpenAIScalaTokenCountExceededException); 262,400 for both with the
  // long-context opt-in (typesafe-client's `DecisionProviderSettings.typeSafeLongContext`);
  // rate limits 250k tokens/s and 1,200 requests/min, adjusting dynamically; ~70-500 ms per
  // call; a choice takes at most 255 options. The response names the build an alias resolved
  // to. Both builds read images since 2026-10-14 (experimental; typesafe-client sends them as
  // TypeSafe's assets).
  // rolling alias: "the most recent stable, official release" (jev-1.13.0; it moves to
  // jev-1.14.0 about a week after 2026-10-14)
  val jev_latest: String = define("typesafe", Decision, "jev-latest")

  // rolling alias for the most recent release, official or not - jev-1.14.0 since 2026-10-14
  val jev_preview: String = define("typesafe", Decision, "jev-preview")

  // pin a build to keep answers stable across alias moves (builds are accepted by name but not
  // listed by /v1/models; jev-1.12 is gone, `jev-1.14` without the patch is a 400)
  val jev_1_13_0: String = define("typesafe", Decision, "jev-1.13.0")

  // Jev 1.14 (2026-10-14): "small, subtle improvements to everything", most in multilingual
  // support; the only build with box questions (where something is in an image)
  val jev_1_14_0: String = define("typesafe", Decision, "jev-1.14.0")

  // Jev 1.16 (`jev-preview` since December 2026; `jev-latest` is 1.14.0 that day, and there is
  // no 1.15 - "Unknown model"): live 2026-12-22 TypeSafeSmokeTest 17/17 and
  // JevDangerZoneSmokeTest (images, boxes, long context) on it
  val jev_1_16_0: String = define("typesafe", Decision, "jev-1.16.0")
}
