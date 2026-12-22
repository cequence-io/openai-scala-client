package io.cequence.openaiscala.gemini.service.impl

import io.cequence.openaiscala.gemini.domain.ThinkingLevel

/**
 * Which thinking configuration a Gemini API model takes, and which thinking levels it accepts
 * \- measured against the live `generateContent` API on 2026-09-26 (every thinkingLevel and a
 * range of thinkingBudget values per model):
 *
 *   - Gemini 3.x and 4 (Gemini 4 Argon, measured 2026-10-13), the rolling aliases
 *     (`gemini-flash-latest`, `gemini-flash-lite-latest`, `gemini-pro-latest`) and
 *     `nano-banana-pro*` take `thinkingLevel`
 *   - Gemini 2.5 takes `thinkingBudget`, except `gemini-2.5-flash-image`, which rejects any
 *     thinking config
 *   - MINIMAL is rejected by the Pro models (the 3-pro-image ones excepted), by 3.7 / 3.8
 *     Flash, by `gemini-flash-latest` (3.8 Flash on 2026-12-02) and by every Gemini 4 model
 *     (Argon, Carbon, Hydrogen, Neon - live 2026-12-02; LOW works everywhere) but Helium
 *   - XHIGH is taken by Gemini 4 Neon and Hydrogen only (Carbon, Argon and 3.8 Flash: 400 "not
 *     supported for this model", live 2026-12-02). An undocumented MAX is accepted by all of
 *     them - not used.
 *   - the 3.1 Flash image models (`gemini-3.1-flash-image`, `-lite-image`) accept only MINIMAL
 *     and HIGH - LOW / MEDIUM are 400s
 *   - Gemini Helium (`gemini-helium` = `gemini-4-helium`, live 2026-12-22) takes every level,
 *     MINIMAL and XHIGH included
 *   - the Nano Banana models (`gemini-nano-banana-2.1`, `-3`; live 2026-12-09) take MINIMAL,
 *     MEDIUM and HIGH - LOW and XHIGH are 400s; before, they got no thinking config at all
 *
 * A `models/` resource prefix is ignored.
 */
object GeminiThinking {

  sealed trait Mode
  case object Levels extends Mode
  case object Budget extends Mode
  case object Unsupported extends Mode

  private val rollingAliases =
    Set("gemini-flash-latest", "gemini-flash-lite-latest", "gemini-pro-latest")

  def bare(model: String): String = EndPoint.stripModelsPrefix(model)

  def mode(model: String): Mode = {
    val m = bare(model)
    if (m.startsWith("gemini-2.5-flash-image")) Unsupported
    else if (
      isGemini3(m) || isGemini4(m) || isHelium(m) || rollingAliases.contains(m) ||
      m.startsWith("nano-banana-pro") || isNanoBanana(m)
    )
      Levels
    else if (m.startsWith("gemini-2.5")) Budget
    else Unsupported
  }

  /**
   * Whether the model refuses a function call sent back without its thought signature (400
   * "Function call is missing a thought_signature in functionCall parts") - the models that
   * take thinking levels (Gemini 3+, live 2026-10-13); Gemini 2.5 and Gemma need none.
   */
  def requiresFunctionCallSignatures(model: String): Boolean =
    mode(model) == Levels || reroutedToGemini3.contains(bare(model))

  /**
   * Ids Google shut down and serves with a Gemini 3+ model since 2026-12-01 (its deprecations
   * page; live 2026-12-02: `gemini-2.5-flash` answers as `gemini-3.5-flash-lite`,
   * `gemini-2.5-pro` as `gemini-3.8-flash`). They still take `thinkingBudget`, but a function
   * call sent back without its thought signature is a 400 now - so they get the placeholder
   * too.
   */
  private val reroutedToGemini3 = Set("gemini-2.5-flash", "gemini-2.5-pro")

  def isGemini3(model: String): Boolean = {
    val m = bare(model)
    m.startsWith("gemini-3-") || m.startsWith("gemini-3.")
  }

  def isGemini4(model: String): Boolean = {
    val m = bare(model)
    m.startsWith("gemini-4-") || m.startsWith("gemini-4.")
  }

  // Gemini Helium, also served as `gemini-4-helium` (and OpenRouter's `gemini-helium-latest`)
  private def isHelium(m: String): Boolean =
    m.startsWith("gemini-helium") || m.startsWith("gemini-4-helium")

  private def isPro(m: String): Boolean =
    (isGemini3(m) && m.contains("-pro") || m == "gemini-pro-latest") && !m.contains("image")

  // only MINIMAL and HIGH
  private def isFlashImage(m: String): Boolean =
    m.startsWith("gemini-3.1-flash-image") || m.startsWith("gemini-3.1-flash-lite-image")

  // MINIMAL, MEDIUM and HIGH - no LOW (nor XHIGH)
  private def isNanoBanana(m: String): Boolean =
    m.startsWith("gemini-nano-banana-")

  // Flash releases that dropped MINIMAL; `gemini-flash-latest` resolves to 3.7 Flash today
  private val minimalUnsupportedPrefixes =
    Seq("gemini-3.7", "gemini-3.8", "gemini-flash-latest")

  /**
   * The models that take XHIGH (Gemini 4 Neon and Hydrogen, live 2026-12-02; Gemini Helium,
   * 2026-12-22).
   */
  def supportsXHigh(model: String): Boolean = {
    val m = bare(model)
    m.startsWith("gemini-4-neon") || m.startsWith("gemini-4-hydrogen") || isHelium(m)
  }

  def supportsMinimal(model: String): Boolean = {
    val m = bare(model)
    isHelium(m) ||
    !isPro(m) && !isGemini4(m) && !minimalUnsupportedPrefixes.exists(m.startsWith)
  }

  /**
   * The level for an effort (`none` / `minimal` -> MINIMAL where supported, else LOW; `low`,
   * `medium`, `high` -> LOW / MEDIUM / HIGH, `xhigh` / `max` -> XHIGH where taken, else HIGH),
   * moved onto the levels the model accepts.
   */
  def level(
    model: String,
    requested: ThinkingLevel
  ): ThinkingLevel = {
    val m = bare(model)
    if (isFlashImage(m))
      requested match {
        case ThinkingLevel.MINIMAL | ThinkingLevel.LOW => ThinkingLevel.MINIMAL
        case _                                         => ThinkingLevel.HIGH
      }
    else if (isNanoBanana(m) && requested == ThinkingLevel.LOW)
      ThinkingLevel.MINIMAL
    else if (requested == ThinkingLevel.MINIMAL && !supportsMinimal(m))
      ThinkingLevel.LOW
    else if (requested == ThinkingLevel.XHIGH && !supportsXHigh(m))
      ThinkingLevel.HIGH
    else
      requested
  }
}
