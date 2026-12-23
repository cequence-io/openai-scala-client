package io.cequence.openaiscala.service.adapter.provider

import io.cequence.openaiscala.domain.Models
import io.cequence.openaiscala.domain.settings.ReasoningEffort
import io.cequence.openaiscala.service.adapter.ChatCompletionSettingsConversions.{
  FieldConversionDef,
  FieldConversions,
  SettingsConversion,
  generic,
  reasoningEffortTo
}

/** MiniMax's own API. */
private[openaiscala] object MiniMaxSettingsConversions extends ProviderSettingsConversions {

  override def forModel(model: String): Option[SettingsConversion] =
    if (isFlash(model)) Some(flash)
    else if (isM3(model)) Some(m3)
    else if (model.startsWith(Models.minimax.minimax_m4)) Some(m4)
    else None

  def isFlash(model: String): Boolean = model.startsWith(Models.minimax.minimax_m3_1_flash)

  // Flash's id starts with M3's
  def isM3(model: String): Boolean =
    model.startsWith(Models.minimax.minimax_m3) && !isFlash(model)

  // accepted by every model but without effect, so dropped with a warning
  private val ignoredFields = Seq(
    FieldConversions.stopUnsupported,
    FieldConversions.logProbsUnsupported,
    FieldConversions.topLogprobsUnsupported
  )

  // always thinks: `none` is a 400, `minimal` is undocumented and thinks like `low`
  val flash: SettingsConversion = generic(
    Seq(
      reasoningEffortTo(
        Set(ReasoningEffort.none, ReasoningEffort.minimal),
        ReasoningEffort.low
      ),
      FieldConversions.serviceTierUnsupported
    ) ++ ignoredFields
  )

  // without `reasoning_split` the thinking is written into the content, in <think> tags
  private val splitReasoning = FieldConversionDef(
    !_.extra_params.contains("reasoning_split"),
    settings =>
      settings.copy(extra_params = settings.extra_params + ("reasoning_split" -> true)),
    None
  )

  // `none` is accepted but does not stop the thinking, only `thinking.type = disabled` does
  private val noneDisablesThinking = FieldConversionDef(
    settings =>
      settings.reasoning_effort.contains(ReasoningEffort.none) &&
        !settings.extra_params.contains("thinking"),
    settings =>
      settings.copy(
        reasoning_effort = None,
        extra_params = settings.extra_params + ("thinking" -> Map("type" -> "disabled"))
      ),
    Some(settings =>
      s"${settings.model} model keeps thinking with reasoning_effort 'none', sending thinking.type 'disabled' instead."
    )
  )

  val m3: SettingsConversion = generic(
    Seq(splitReasoning, noneDisablesThinking) ++ ignoredFields
  )

  // always thinks: `none` is a 400, while `minimal` can spend no thinking tokens at all
  val m4: SettingsConversion = generic(
    reasoningEffortTo(Set(ReasoningEffort.none), ReasoningEffort.minimal) +: ignoredFields
  )

  /**
   * MiniMax's models on OpenRouter and Vercel (`minimax/minimax-m4`), where other hosts serve
   * them too - so only the effort is converted, `stop` and `logprobs` have an effect there.
   * All but M3 always think: OpenRouter refuses `none` for them and lists `low` as the lowest
   * effort.
   */
  object gateway extends ProviderSettingsConversions {
    private val rules = generic(
      Seq(
        reasoningEffortTo(
          Set(ReasoningEffort.none, ReasoningEffort.minimal),
          ReasoningEffort.low
        )
      )
    )

    private val alwaysThinking = Seq("minimax-m4", "minimax-m3.1-flash", "minimax-m2")

    override def forModel(model: String): Option[SettingsConversion] = {
      val id = ProviderSettingsConversions.lastSegment(model).toLowerCase
      if (alwaysThinking.exists(id.startsWith)) Some(rules) else None
    }
  }
}
