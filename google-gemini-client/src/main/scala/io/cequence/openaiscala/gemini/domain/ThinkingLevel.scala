package io.cequence.openaiscala.gemini.domain

import io.cequence.wsclient.domain.EnumValue

sealed trait ThinkingLevel extends EnumValue

object ThinkingLevel {
  case object THINKING_LEVEL_UNSPECIFIED extends ThinkingLevel
  case object MINIMAL
      extends ThinkingLevel // Gemini 3 Flash / Flash-Lite / Flash-Image only (not Pro, not Gemini 3.7/3.8 Flash)
  case object LOW extends ThinkingLevel
  case object MEDIUM extends ThinkingLevel
  case object HIGH extends ThinkingLevel
  case object XHIGH extends ThinkingLevel // Gemini 4 Neon / Hydrogen only (since 2.1.0)

  def values: Seq[ThinkingLevel] = Seq(
    THINKING_LEVEL_UNSPECIFIED,
    MINIMAL,
    LOW,
    MEDIUM,
    HIGH,
    XHIGH
  )
}
