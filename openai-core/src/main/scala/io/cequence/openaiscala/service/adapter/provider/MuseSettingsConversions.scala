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
 * Meta's Muse models on the Meta Model API and, under `meta/`, on the gateways. The
 * open-weight Muse Spark Open is not served there and has rules of its own
 * ([[MuseSparkOpen]]).
 */
private[openaiscala] object MuseSettingsConversions extends ProviderSettingsConversions {

  override def forModel(model: String): Option[SettingsConversion] =
    if (isMuse(model)) Some(muse) else None

  private val families = Seq("muse-wonder", "muse-spark", "muse-ember")

  // the versions without `max`; a newer one is taken to have it
  private val withoutMax = Seq(Models.meta.muse_spark_1_2, Models.meta.muse_spark_1_1)

  def isMuse(model: String): Boolean =
    families.exists(bare(model).startsWith) && !MuseSparkOpen.is(model)

  private def bare(model: String) = model.stripPrefix("meta/")

  // always reasons (`none` is a 400) and refuses the dropped fields
  private val common = Seq(
    FieldConversions.stopUnsupported,
    FieldConversions.logitBiasUnsupported,
    FieldConversions.logProbsUnsupported,
    FieldConversions.topLogprobsUnsupported,
    FieldConversions.verbosityUnsupported,
    reasoningEffortTo(Set(ReasoningEffort.none), ReasoningEffort.minimal)
  )

  private val withMax = generic(common)
  private val upToXHigh = generic(
    common :+ reasoningEffortTo(Set(ReasoningEffort.max), ReasoningEffort.xhigh)
  )

  val muse: SettingsConversion = settings =>
    if (withoutMax.exists(bare(settings.model).startsWith)) upToXHigh(settings)
    else withMax(settings)
}

/** Meta's open-weight Muse Spark Open: its hosts take reasoning_effort differently. */
private[openaiscala] object MuseSparkOpen {

  def is(model: String): Boolean =
    ProviderSettingsConversions.lastSegment(model).toLowerCase.startsWith("muse-spark-open")

  private val noneToMinimal =
    reasoningEffortTo(Set(ReasoningEffort.none), ReasoningEffort.minimal)

  /** Fireworks: always reasons, refuses verbosity. */
  object fireworks extends ProviderSettingsConversions {
    private val rules = generic(Seq(noneToMinimal, FieldConversions.verbosityUnsupported))

    override def forModel(model: String): Option[SettingsConversion] =
      if (is(model)) Some(rules) else None
  }

  /** OpenRouter and Vercel: always reasons (Vercel takes `none`, but reasons anyway). */
  object gateway extends ProviderSettingsConversions {
    private val rules = generic(Seq(noneToMinimal))

    override def forModel(model: String): Option[SettingsConversion] =
      if (is(model)) Some(rules) else None
  }

  /** The model's own chat template (Together, a server of your own): none, low..xhigh. */
  object template extends ProviderSettingsConversions {
    private val rules = generic(
      Seq(
        reasoningEffortTo(Set(ReasoningEffort.minimal), ReasoningEffort.low),
        reasoningEffortTo(Set(ReasoningEffort.max), ReasoningEffort.xhigh),
        FieldConversions.verbosityUnsupported
      )
    )

    override def forModel(model: String): Option[SettingsConversion] =
      if (is(model)) Some(rules) else None
  }
}
