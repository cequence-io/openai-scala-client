package io.cequence.openaiscala.service.adapter.provider

import io.cequence.openaiscala.domain.Models
import io.cequence.openaiscala.domain.settings.ReasoningEffort
import io.cequence.openaiscala.service.adapter.ChatCompletionSettingsConversions.{
  FieldConversions,
  SettingsConversion,
  generic,
  reasoningEffortTo
}

/** Amazon Ergo on Bedrock and the gateways. */
private[openaiscala] object AmazonErgoSettingsConversions extends ProviderSettingsConversions {

  override def forModel(model: String): Option[SettingsConversion] =
    if (isErgo(model)) Some(ergo) else None

  // `contains`: Bedrock ids come with an inference profile prefix
  def isErgo(model: String): Boolean =
    model.contains(Models.amazon.amazon_ergo_1_0) ||
      model.startsWith(Models.openRouter.amazon_ergo_1_0)

  // always reasons, low is the lowest effort; the sampling settings are accepted only at their
  // defaults
  val ergo: SettingsConversion = generic(
    Seq(
      reasoningEffortTo(
        Set(ReasoningEffort.none, ReasoningEffort.minimal),
        ReasoningEffort.low
      ),
      FieldConversions.temperatureUnsupported,
      FieldConversions.topPUnsupported,
      FieldConversions.presencePenaltyUnsupported,
      FieldConversions.frequencyPenaltyUnsupported
    )
  )
}
