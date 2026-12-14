package io.cequence.openaiscala.service.adapter.provider

import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettings
import io.cequence.openaiscala.service.adapter.ChatCompletionSettingsConversions.{
  FieldConversionDef,
  FieldConversions,
  SettingsConversion,
  generic
}
import io.cequence.openaiscala.service.adapter.provider.ProviderSettingsConversions.lastSegment

/**
 * The settings Google's API refuses - natively and on its OpenAI-compatible endpoint alike, so
 * both the Gemini adapter and the OpenAI-shaped services use it.
 */
private[openaiscala] object GeminiSettingsConversions extends ProviderSettingsConversions {

  // not Gemma: other hosts serve it with penalties and `n`
  override def forModel(model: String): Option[SettingsConversion] =
    if (isGemini(model)) Some(gemini(model)) else None

  def isGemini(model: String): Boolean = lastSegment(model).startsWith("gemini-")

  private def geminiTakesSeveralCandidates(model: String) =
    lastSegment(model).startsWith("gemini-2.")

  private def geminiPenaltyDropped(
    name: String,
    value: CreateChatCompletionSettings => Option[Double],
    drop: CreateChatCompletionSettings => CreateChatCompletionSettings
  ) = Seq(
    FieldConversionDef(
      value(_).exists(_ != 0),
      drop,
      Some(settings =>
        s"${settings.model} model doesn't support $name (Gemini answers a 400), dropping it."
      ),
      warning = true
    ),
    // 0 is a no-op, yet the OpenAI endpoint refuses even that for frequency_penalty
    FieldConversionDef(value(_).contains(0), drop, None)
  )

  // a non-zero penalty is a 400 on every model, several candidates on every one but 2.x
  def gemini(model: String): SettingsConversion = generic(
    geminiPenaltyDropped(
      "presence_penalty",
      _.presence_penalty,
      _.copy(presence_penalty = None)
    ) ++ geminiPenaltyDropped(
      "frequency_penalty",
      _.frequency_penalty,
      _.copy(frequency_penalty = None)
    ) ++ (
      if (geminiTakesSeveralCandidates(model))
        Nil
      else
        Seq(FieldConversions.severalChoicesUnsupported)
    ) ++ (
      if (geminiRefusesOutputLimit(model))
        Seq(geminiOutputLimitDropped)
      else
        Nil
    )
  )

  // Nano Banana 3 refuses any output limit (2.1 takes one)
  private def geminiRefusesOutputLimit(model: String) =
    lastSegment(model).startsWith("gemini-nano-banana-3")

  private val geminiOutputLimitDropped = FieldConversionDef(
    settings =>
      settings.max_tokens.isDefined || settings.extra_params.contains("max_completion_tokens"),
    settings =>
      settings.copy(
        max_tokens = None,
        extra_params = settings.extra_params - "max_completion_tokens"
      ),
    Some(settings =>
      s"${settings.model} model takes no output limit, dropping max_tokens / max_completion_tokens."
    )
  )
}
