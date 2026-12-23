package io.cequence.openaiscala.service.adapter.provider

import io.cequence.openaiscala.domain.Models
import io.cequence.openaiscala.domain.settings.ReasoningEffort
import io.cequence.openaiscala.service.adapter.ChatCompletionSettingsConversions.{
  FieldConversions,
  SettingsConversion,
  generic,
  reasoningEffortTo
}

/**
 * Mistral's API (its own models and the ones it hosts): which reasoning efforts each takes.
 */
private[openaiscala] object MistralSettingsConversions extends ProviderSettingsConversions {

  override def forModel(model: String): Option[SettingsConversion] =
    if (isMistral5(model)) Some(mistral5)
    else if (isLarge4(model)) Some(large4)
    else if (isSwitchReasoning(model)) Some(switchReasoning)
    else if (isGlm(model)) Some(glm)
    else if (isDeepSeek(model)) Some(deepSeek)
    else None

  // every alias of Medium 3.5 and Small 4
  private val switchReasoningModels = Set(
    Models.mistral.mistral_medium_2604,
    Models.mistral.mistral_medium_3_5,
    "mistral-medium-3-5",
    "mistral-medium-3",
    "mistral-medium",
    "mistral-medium-latest",
    Models.mistral.magistral_medium_latest,
    Models.mistral.mistral_small_2603,
    "mistral-small-latest",
    Models.mistral.magistral_small_latest,
    Models.mistral.mistral_vibe_cli_latest,
    Models.mistral.mistral_vibe_cli_with_tools,
    Models.mistral.mistral_vibe_cli_fast
  )

  // GLM 5.4 took every effort when it was listed (2026-12-03), three since (live 2026-12-22)
  private val glmModels = Set(
    Models.mistral.mistral_zai_glm_5_4,
    Models.mistral.mistral_zai_glm_5_3,
    "zai-glm-5",
    "zai-glm-latest",
    "glm-5-latest",
    "glm-5-latest-short",
    Models.mistral.mistral_zai_glm_5_3_flash
  )

  // Mistral 5 Flash / Nano and their `-5-0-` aliases
  def isMistral5(model: String): Boolean = model.startsWith("mistral-5-")

  // the rolling alias moved from Large 3 to Large 4 (live 2026-12-22)
  def isLarge4(model: String): Boolean =
    model.startsWith(Models.mistral.mistral_large_4) ||
      model == Models.mistral.mistral_large_latest

  def isSwitchReasoning(model: String): Boolean = switchReasoningModels.contains(model)

  def isGlm(model: String): Boolean = glmModels.contains(model)

  def isDeepSeek(model: String): Boolean =
    model.startsWith(Models.mistral.mistral_deepseek_v4_1_flash_1017)

  // low / medium / high - always reasons
  val large4: SettingsConversion = generic(
    Seq(
      reasoningEffortTo(
        Set(ReasoningEffort.none, ReasoningEffort.minimal),
        ReasoningEffort.low
      ),
      reasoningEffortTo(Set(ReasoningEffort.xhigh, ReasoningEffort.max), ReasoningEffort.high)
    )
  )

  // none / high - reasoning is a switch
  val switchReasoning: SettingsConversion = generic(
    Seq(
      reasoningEffortTo(Set(ReasoningEffort.minimal), ReasoningEffort.none),
      reasoningEffortTo(
        Set(
          ReasoningEffort.low,
          ReasoningEffort.medium,
          ReasoningEffort.xhigh,
          ReasoningEffort.max
        ),
        ReasoningEffort.high
      )
    )
  )

  // low / high / max - always reasons
  val glm: SettingsConversion = generic(
    Seq(
      reasoningEffortTo(
        Set(ReasoningEffort.none, ReasoningEffort.minimal),
        ReasoningEffort.low
      ),
      reasoningEffortTo(Set(ReasoningEffort.medium), ReasoningEffort.high),
      reasoningEffortTo(Set(ReasoningEffort.xhigh), ReasoningEffort.max)
    )
  )

  // low / high / max - always reasons; temperature 1 only, no logprobs
  val mistral5: SettingsConversion = generic(
    Seq(
      reasoningEffortTo(
        Set(ReasoningEffort.none, ReasoningEffort.minimal),
        ReasoningEffort.low
      ),
      reasoningEffortTo(Set(ReasoningEffort.medium), ReasoningEffort.high),
      reasoningEffortTo(Set(ReasoningEffort.xhigh), ReasoningEffort.max),
      FieldConversions.temperatureOneOnly,
      FieldConversions.logProbsUnsupported,
      FieldConversions.topLogprobsUnsupported
    )
  )

  // every effort but minimal and medium
  val deepSeek: SettingsConversion = generic(
    Seq(
      reasoningEffortTo(Set(ReasoningEffort.minimal), ReasoningEffort.low),
      reasoningEffortTo(Set(ReasoningEffort.medium), ReasoningEffort.high)
    )
  )
}
