package io.cequence.openaiscala.service.adapter.provider

import io.cequence.openaiscala.domain.settings.ReasoningEffort
import io.cequence.openaiscala.service.adapter.ChatCompletionSettingsConversions.{
  FieldConversions,
  SettingsConversion,
  generic,
  reasoningEffortTo
}

/** SubQ Savant on SubQ's API and the gateways. */
private[openaiscala] object SubQSettingsConversions extends ProviderSettingsConversions {

  override def forModel(model: String): Option[SettingsConversion] =
    if (isSavant(model)) Some(savant) else None

  def isSavant(model: String): Boolean =
    ProviderSettingsConversions.lastSegment(model).startsWith("subq-savant")

  // always reasons; temperature must be 1
  val savant: SettingsConversion = generic(
    Seq(
      reasoningEffortTo(Set(ReasoningEffort.none), ReasoningEffort.low),
      FieldConversions.temperatureOneOnly,
      FieldConversions.logProbsUnsupported,
      FieldConversions.topLogprobsUnsupported,
      FieldConversions.logitBiasUnsupported
    )
  )
}
