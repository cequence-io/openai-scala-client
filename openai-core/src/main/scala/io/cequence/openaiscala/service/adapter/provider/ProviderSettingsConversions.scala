package io.cequence.openaiscala.service.adapter.provider

import io.cequence.openaiscala.service.adapter.ChatCompletionSettingsConversions.SettingsConversion

/**
 * The chat completion settings a provider's models take, where they differ from what the
 * caller may set - carried by the provider's `ChatProviderSettings` preset.
 */
private[openaiscala] trait ProviderSettingsConversions {

  /** The conversion for a model, or None if its settings go out as they are. */
  def forModel(model: String): Option[SettingsConversion]

  final val conversion: SettingsConversion = settings =>
    forModel(settings.model).fold(settings)(_(settings))
}

private[openaiscala] object ProviderSettingsConversions {

  /** The id after its last `/`, e.g. `google/gemini-4-neon` -> `gemini-4-neon`. */
  def lastSegment(model: String): String = model.substring(model.lastIndexOf('/') + 1)
}
