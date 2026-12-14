package io.cequence.openaiscala.service.adapter

import io.cequence.openaiscala.domain.settings.ResponsesChatCompletionSettingsOps
import io.cequence.openaiscala.domain.settings.ToolApprovalSettingsOps
import io.cequence.openaiscala.domain.{AssistantTool, ChatCompletionTool}

import io.cequence.openaiscala.domain.Models
import io.cequence.openaiscala.domain.settings.{
  ChatCompletionResponseFormatType,
  CreateChatCompletionSettings,
  ReasoningEffort,
  ServiceTier
}
import io.cequence.openaiscala.domain.settings.GroqCreateChatCompletionSettingsOps._
import org.slf4j.LoggerFactory
import io.cequence.openaiscala.domain.settings.Verbosity

object ChatCompletionSettingsConversions {

  /**
   * Whether function tools for this model are accepted only on the Responses API (GPT-6 Astra
   * and GPT-6.1 Sol reject them on the chat completions API outright - see
   * [[isGpt6ReasoningAlwaysOn]]), so tool completions must be routed through the Responses
   * API. GPT-6 Sol/Luna accept them there with reasoning_effort 'none' (see
   * [[gpt5_6ChatTools]]).
   */
  def chatToolsRequireResponsesAPI(model: String): Boolean =
    isGpt6ReasoningAlwaysOn(model)

  /**
   * GPT-6 Astra (any minor) - the first GPT-6 tier that rejects reasoning_effort 'none' and
   * function tools on the chat completions API (Sol/Luna follow the GPT-5.6 rules).
   */
  def isGpt6Astra(model: String): Boolean =
    gpt6Tier(model).contains("astra")

  // `gpt-6[.<minor>]-<tier>` (Bedrock ids canonicalized): the tier - astra, sol, terra, luna
  private val gpt6TierRegex = "^gpt-6(?:\\.\\d+)?[a-z]*-([a-z]+)".r

  /** The tier of a GPT-6 model id (`gpt-6.1-terra` -> terra), or None for anything else. */
  def gpt6Tier(model: String): Option[String] =
    gpt6TierRegex.findFirstMatchIn(canonicalOpenAIModel(model)).map(_.group(1))

  /**
   * The minor version of a GPT-6 model id (`gpt-6-sol` -> 0, `gpt-6.1-sol` -> 1, Bedrock ids
   * canonicalized), or None for anything else.
   */
  def gpt6Minor(model: String): Option[Int] = minorVersion(gpt6VersionRegex, model)

  /**
   * The GPT-6 models whose reasoning is always on, by TIER: GPT-6 Astra and GPT-6.1+ Sol. They
   * reject reasoning_effort 'none' and 'minimal' on both APIs, so function tools - which the
   * chat completions API accepts only with 'none' - are Responses-API-only (live-verified
   * 2026-09-29, incl. Bedrock's `global.openai.gpt-6.1-sol`). GPT-6.1 Terra keeps the Sol/Luna
   * rules - 'none' and tools with 'none' accepted on both hosts (live 2026-10-29, OpenAI and
   * Bedrock `us.openai.gpt-6.1-terra`) - so a newer minor of the other tiers gets them too.
   */
  def isGpt6ReasoningAlwaysOn(model: String): Boolean =
    isGpt6Astra(model) || gpt6Minor(model).exists(_ >= 1) && gpt6Tier(model).contains("sol")

  /**
   * [[chatToolsRequireResponsesAPI]] for a concrete tool list: besides the model rule, the
   * provider-neutral [[io.cequence.openaiscala.domain.ChatCompletionTool.MCPServerTool]] and
   * [[io.cequence.openaiscala.domain.ChatCompletionTool.SkillTool]] exist on OpenAI only as
   * Responses API tools (`mcp`, the hosted `shell`), whatever the model.
   */
  def chatToolsRequireResponsesAPI(
    model: String,
    tools: Seq[ChatCompletionTool]
  ): Boolean =
    chatToolsRequireResponsesAPI(model) || tools.exists {
      case _: AssistantTool.FunctionTool => false
      case _                             => true
    }

  /**
   * Whether function tools for this model are accepted on the chat completions API only with
   * reasoning_effort 'none' (GPT-5.6 and every newer GPT-5 minor, and GPT-6 Sol/Luna - see
   * [[gpt5_6ChatTools]]), so any reasoning is lost there.
   */
  def chatToolsForceNoReasoning(model: String): Boolean =
    gpt5Minor(model).exists(_ >= 6) ||
      (gpt6Minor(model).isDefined && !isGpt6ReasoningAlwaysOn(model))

  /**
   * Whether function tools for this model are rejected on the chat completions API together
   * with an explicit reasoning_effort other than 'none' (GPT-5.4 and GPT-5.5 - live-verified
   * 2026-09-26; without an effort, or with 'none', they work).
   */
  def chatToolsRejectExplicitReasoning(model: String): Boolean =
    gpt5Minor(model).exists(minor => minor == 4 || minor == 5)

  // `gpt-<major>`, the minor, an optional letter suffix (like 4o), then anything after a '.'
  // or '-' (so `gpt-5.4.1-mini` is minor 4, like the old `gpt-5.4` prefix match; `gpt-5.10` is
  // minor 10, not 1; `gpt-6-sol` is minor 0, `gpt-6.1-sol` 1; `gpt-60` is not GPT-6)
  private def versionRegex(major: Int) = s"^gpt-$major(?:\\.(\\d+))?[a-z]*(?:[.-].*)?$$".r
  private val gpt5VersionRegex = versionRegex(5)
  private val gpt6VersionRegex = versionRegex(6)

  private def minorVersion(
    pattern: scala.util.matching.Regex,
    model: String
  ): Option[Int] =
    canonicalOpenAIModel(model) match {
      case pattern(minor) => Some(Option(minor).map(_.toInt).getOrElse(0))
      case _              => None
    }

  /**
   * The minor version of a GPT-5 model id (`gpt-5.4-mini` -> 4, `gpt-5-mini` -> 0, Bedrock ids
   * canonicalized), or None for anything else. The per-version rules dispatch on it rather
   * than on string prefixes, so `gpt-5.10` is not mistaken for `gpt-5.1` and future minors get
   * the newest rules.
   */
  def gpt5Minor(model: String): Option[Int] = minorVersion(gpt5VersionRegex, model)

  /**
   * Whether this model rejects function tools on the chat completions API outright with no
   * Responses API alternative (`gpt-5-search-api`: "tools is not supported in this model",
   * live 2026-09-26) - tool completions fail fast instead of sending a request that must 400.
   */
  def chatToolsUnsupported(model: String): Boolean = isGpt5SearchApi(model)

  /**
   * `gpt-5-search-api(-<date>)` - a search model with its own, much narrower parameter set.
   */
  def isGpt5SearchApi(model: String): Boolean =
    canonicalOpenAIModel(model).startsWith("gpt-5-search-api")

  private val oSeriesRegex = "^o[134](?:-.*)?$".r

  /**
   * The o-series reasoning models (o1, o3, o4 and their -mini / -pro / dated ids) by pattern,
   * except the retired o1-preview / o1-mini, which have their own conversion.
   */
  def isOSeries(model: String): Boolean = {
    val bare = canonicalOpenAIModel(model)
    oSeriesRegex.findFirstIn(bare).isDefined && !isO1PreviewOrMini(bare)
  }

  def isO1PreviewOrMini(model: String): Boolean = {
    val bare = canonicalOpenAIModel(model)
    bare.startsWith("o1-preview") || bare.startsWith("o1-mini")
  }

  /**
   * OpenAI's reasoning models on the Responses API - GPT-5.x (but `gpt-5-search-api`, which
   * the Responses API does not serve: 400 "not supported with the Responses API", live
   * 2026-10-26), GPT-6 and the o-series; Bedrock ids canonicalized. Their replies carry
   * reasoning items: encrypted content and, when asked for, summaries.
   */
  def isOpenAIReasoningModel(model: String): Boolean =
    gpt5Minor(model).isDefined && !isGpt5SearchApi(model) ||
      gpt6Minor(model).isDefined ||
      isOSeries(model)

  /**
   * Whether a chat completion with these settings must be served by the Responses API,
   * whatever its tools: a call resuming a run paused for approval (the run is there -
   * `setToolApprovalDecisions`), carrying Responses-native tools (`setResponsesTools`), a
   * reasoning mode (`setResponsesReasoningMode`) or multi-agent execution
   * (`setResponsesMultiAgent`) - parameters the chat completions API doesn't have -, asking an
   * OpenAI reasoning model for reasoning summaries (`setResponsesReasoningSummary(true)` - the
   * chat completions API returns no reasoning text for them), or asking for the Ultrafast
   * service tier, which the chat completions API rejects for every model (400 "Invalid
   * service_tier argument", live-verified 2026-09-29 - GPT-6 Astra serves it on the Responses
   * API).
   */
  def chatRequiresResponsesAPI(settings: CreateChatCompletionSettings): Boolean = {
    val responsesSettings =
      ResponsesChatCompletionSettingsOps.RichResponsesCreateChatCompletionSettings(settings)

    ToolApprovalSettingsOps
      .RichToolApprovalCreateChatCompletionSettings(settings)
      .toolApprovalDecisions
      .nonEmpty ||
    responsesSettings.responsesTools.nonEmpty ||
    responsesSettings.responsesReasoningMode.nonEmpty ||
    responsesSettings.responsesMultiAgent.nonEmpty ||
    (responsesSettings.responsesReasoningSummary.contains(true) &&
      isOpenAIReasoningModel(settings.model)) ||
    settings.service_tier.contains(ServiceTier.ultrafast)
  }

  /**
   * Whether a tool completion SHOULD go through the Responses API when the service can reach
   * it: whenever it must ([[chatToolsRequireResponsesAPI]]), and also when the chat
   * completions API would force reasoning_effort to 'none' ([[chatToolsForceNoReasoning]])
   * while the caller did not ask for 'none' - the Responses API keeps the requested (or the
   * model's default) reasoning with tools; and on GPT-5.4 / 5.5 when an explicit reasoning
   * effort is set ([[chatToolsRejectExplicitReasoning]]). A chat-only service falls back to
   * chat completions ('none' forced, or the effort dropped). Settings that only the Responses
   * API can serve ([[chatRequiresResponsesAPI]]) always go there, with or without tools.
   */
  def chatToolsPreferResponsesAPI(
    settings: CreateChatCompletionSettings,
    tools: Seq[ChatCompletionTool]
  ): Boolean =
    chatRequiresResponsesAPI(settings) || tools.nonEmpty && (
      chatToolsRequireResponsesAPI(settings.model, tools) ||
        (chatToolsForceNoReasoning(settings.model) &&
          !settings.reasoning_effort.contains(ReasoningEffort.none)) ||
        (chatToolsRejectExplicitReasoning(settings.model) &&
          settings.reasoning_effort.exists(_ != ReasoningEffort.none))
    )

  // Amazon Bedrock serves OpenAI models under a provider prefix, optionally behind a
  // cross-region inference profile: `openai.gpt-5.6-luna`, `us.openai.gpt-6-astra`,
  // `global.openai.gpt-5.6-sol`. The per-model parameter rules key on the bare id.
  private val bedrockOpenAIPrefix = "^(?:[a-z0-9-]+\\.)*openai\\.".r

  /**
   * The bare OpenAI model id behind a Bedrock provider / inference-profile prefix (e.g.
   * `global.openai.gpt-5.6-luna` -> `gpt-5.6-luna`); any other id is returned unchanged. Use
   * it wherever a conversion or routing rule is keyed on the model id, so the rules apply on
   * Bedrock too.
   */
  def canonicalOpenAIModel(model: String): String =
    // the regex only matters for Bedrock ids - skip it for the common bare id (called several
    // times per request by the dispatch and the JSON-schema matcher)
    if (model.contains("openai.")) bedrockOpenAIPrefix.replaceFirstIn(model, "") else model

  private val logger = LoggerFactory.getLogger(getClass)

  type SettingsConversion = CreateChatCompletionSettings => CreateChatCompletionSettings

  case class FieldConversionDef(
    doConversion: CreateChatCompletionSettings => Boolean,
    convert: CreateChatCompletionSettings => CreateChatCompletionSettings,
    loggingMessage: Option[CreateChatCompletionSettings => String],
    warning: Boolean = false
  )

  def generic(
    fieldConversions: Seq[FieldConversionDef]
  ): SettingsConversion = (settings: CreateChatCompletionSettings) =>
    fieldConversions.foldLeft(settings) {
      case (acc, FieldConversionDef(isDefined, convert, maybeLoggingMessage, warning)) =>
        if (isDefined(acc)) {
          maybeLoggingMessage.foreach { messageFun =>
            val message = messageFun(acc)
            if (warning) logger.warn(message) else logger.debug(message)
          }
          convert(acc)
        } else acc
    }

  object FieldConversions {
    val maxTokensToMaxCompletionTokens: FieldConversionDef = FieldConversionDef(
      _.max_tokens.isDefined,
      settings =>
        settings.copy(
          max_tokens = None,
          extra_params =
            settings.extra_params + ("max_completion_tokens" -> settings.max_tokens.get)
        ),
      Some(settings =>
        s"${settings.model} model doesn't support max_tokens, converting to max_completion_tokens"
      )
    )

    val temperatureOneOnly: FieldConversionDef = FieldConversionDef(
      settings => settings.temperature.isDefined && settings.temperature.get != 1,
      _.copy(temperature = Some(1d)),
      Some(settings =>
        s"${settings.model} model doesn't support temperature values other than the default of 1, converting to 1."
      ),
      warning = true
    )

    val topPOneOnly: FieldConversionDef = FieldConversionDef(
      settings => settings.top_p.isDefined && settings.top_p.get != 1,
      _.copy(top_p = Some(1d)),
      Some(settings =>
        s"${settings.model} model doesn't support top p values other than the default of 1, converting to 1."
      ),
      warning = true
    )

    val logProbsUnsupported: FieldConversionDef = FieldConversionDef(
      settings => settings.logprobs.isDefined && settings.logprobs.get,
      _.copy(logprobs = None),
      Some(settings =>
        s"${settings.model} model doesn't support logprobs, converting to None."
      ),
      warning = true
    )

    val reasoningEffortMediumOnly: FieldConversionDef = FieldConversionDef(
      settings =>
        settings.reasoning_effort.isDefined && !settings.reasoning_effort
          .contains(ReasoningEffort.medium),
      _.copy(reasoning_effort = None),
      Some(settings =>
        s"${settings.model} model doesn't support reasoning_effort values other than 'medium', converting to None (model default)."
      ),
      warning = true
    )

    // Versions that only apply when reasoning_effort is not None
    val temperatureOneOnlyWithReasoning: FieldConversionDef = FieldConversionDef(
      settings =>
        settings.temperature.isDefined && settings.temperature.get != 1 &&
          settings.reasoning_effort.exists(_ != ReasoningEffort.none),
      _.copy(temperature = Some(1d)),
      Some(settings =>
        s"${settings.model} model doesn't support temperature values other than the default of 1 when reasoning_effort is set, converting to 1."
      ),
      warning = true
    )

    val topPOneOnlyWithReasoning: FieldConversionDef = FieldConversionDef(
      settings =>
        settings.top_p.isDefined && settings.top_p.get != 1 &&
          settings.reasoning_effort.exists(_ != ReasoningEffort.none),
      _.copy(top_p = Some(1d)),
      Some(settings =>
        s"${settings.model} model doesn't support top p values other than the default of 1 when reasoning_effort is set, converting to 1."
      ),
      warning = true
    )

    val logProbsUnsupportedWithReasoning: FieldConversionDef = FieldConversionDef(
      settings =>
        settings.logprobs.isDefined && settings.logprobs.get &&
          settings.reasoning_effort.exists(_ != ReasoningEffort.none),
      _.copy(logprobs = None),
      Some(settings =>
        s"${settings.model} model doesn't support logprobs when reasoning_effort is set, converting to None."
      ),
      warning = true
    )

    val presencePenaltyZeroOnly: FieldConversionDef = FieldConversionDef(
      settings => settings.presence_penalty.isDefined && settings.presence_penalty.get != 0,
      _.copy(presence_penalty = Some(0d)),
      Some(settings =>
        s"${settings.model} model doesn't support presence penalty values other than the default of 0, converting to 0."
      ),
      warning = true
    )

    val frequencyPenaltyZeroOnly: FieldConversionDef = FieldConversionDef(
      settings => settings.frequency_penalty.isDefined && settings.frequency_penalty.get != 0,
      _.copy(frequency_penalty = Some(0d)),
      Some(settings =>
        s"${settings.model} model doesn't support frequency penalty values other than the default of 0, converting to 0."
      ),
      warning = true
    )

    val presencePenaltyZeroOnlyWithReasoning: FieldConversionDef = FieldConversionDef(
      settings =>
        settings.presence_penalty.isDefined && settings.presence_penalty.get != 0 &&
          settings.reasoning_effort.exists(_ != ReasoningEffort.none),
      _.copy(presence_penalty = Some(0d)),
      Some(settings =>
        s"${settings.model} model doesn't support presence penalty values other than the default of 0 when reasoning_effort is set, converting to 0."
      ),
      warning = true
    )

    val frequencyPenaltyZeroOnlyWithReasoning: FieldConversionDef = FieldConversionDef(
      settings =>
        settings.frequency_penalty.isDefined && settings.frequency_penalty.get != 0 &&
          settings.reasoning_effort.exists(_ != ReasoningEffort.none),
      _.copy(frequency_penalty = Some(0d)),
      Some(settings =>
        s"${settings.model} model doesn't support frequency penalty values other than the default of 0 when reasoning_effort is set, converting to 0."
      ),
      warning = true
    )

    val parallelToolCallsUnsupported: FieldConversionDef = FieldConversionDef(
      settings => settings.parallel_tool_calls.isDefined,
      _.copy(parallel_tool_calls = None),
      Some(settings =>
        s"${settings.model} model doesn't support parallel tool calls, converting to None."
      ),
      warning = true
    )

    val verbosityMediumOnly: FieldConversionDef = FieldConversionDef(
      settings => settings.verbosity.isDefined && settings.verbosity.get != Verbosity.medium,
      _.copy(verbosity = None),
      Some(settings =>
        s"${settings.model} model doesn't support verbosity values other than 'medium', converting to None."
      ),
      warning = true
    )

    // 'max' is Responses-API-only on GPT-5.6; the chat completions API rejects it with a 400,
    // so downgrade to the highest chat-completions-supported effort.
    val reasoningEffortMaxToXHigh: FieldConversionDef = FieldConversionDef(
      settings => settings.reasoning_effort.contains(ReasoningEffort.max),
      _.copy(reasoning_effort = Some(ReasoningEffort.xhigh)),
      Some(settings =>
        s"${settings.model} model doesn't support reasoning_effort 'max' on the chat completions API (Responses API only), downgrading to 'xhigh'."
      ),
      warning = true
    )

    val reasoningEffortMinimalToLow: FieldConversionDef = FieldConversionDef(
      settings => settings.reasoning_effort.contains(ReasoningEffort.minimal),
      _.copy(reasoning_effort = Some(ReasoningEffort.low)),
      Some(settings =>
        s"${settings.model} model doesn't support reasoning_effort 'minimal', converting to 'low'."
      ),
      warning = true
    )

    // the dated gpt-5.4 / gpt-5.4-mini snapshots answer logprobs with 403 even without reasoning;
    // the aliases and gpt-5.4-nano(-2026-03-17) accept it then (live 2026-09-26)
    private val logprobsForbiddenSnapshots =
      Set("gpt-5.4-2026-03-05", "gpt-5.4-mini-2026-03-17")

    val logProbsUnsupportedOnForbiddenSnapshots: FieldConversionDef = FieldConversionDef(
      settings =>
        settings.logprobs.contains(true) &&
          logprobsForbiddenSnapshots.contains(canonicalOpenAIModel(settings.model)),
      _.copy(logprobs = None),
      Some(settings =>
        s"${settings.model} snapshot doesn't allow logprobs (403), converting to None."
      ),
      warning = true
    )

    val reasoningEffortNoneToMinimal: FieldConversionDef = FieldConversionDef(
      settings => settings.reasoning_effort.contains(ReasoningEffort.none),
      _.copy(reasoning_effort = Some(ReasoningEffort.minimal)),
      Some(settings =>
        s"${settings.model} model doesn't support reasoning_effort 'none', converting to 'minimal'."
      ),
      warning = true
    )

    val reasoningEffortXHighToHigh: FieldConversionDef = FieldConversionDef(
      settings => settings.reasoning_effort.contains(ReasoningEffort.xhigh),
      _.copy(reasoning_effort = Some(ReasoningEffort.high)),
      Some(settings =>
        s"${settings.model} model doesn't support reasoning_effort 'xhigh', converting to 'high'."
      ),
      warning = true
    )

    val reasoningEffortMaxToHigh: FieldConversionDef = FieldConversionDef(
      settings => settings.reasoning_effort.contains(ReasoningEffort.max),
      _.copy(reasoning_effort = Some(ReasoningEffort.high)),
      Some(settings =>
        s"${settings.model} model doesn't support reasoning_effort 'max', converting to 'high'."
      ),
      warning = true
    )

    // search models reject these outright - even the default values
    private def unsupported(
      name: String,
      isSet: CreateChatCompletionSettings => Boolean,
      drop: CreateChatCompletionSettings => CreateChatCompletionSettings
    ): FieldConversionDef = FieldConversionDef(
      isSet,
      drop,
      Some(settings => s"${settings.model} model doesn't support $name, dropping it."),
      warning = true
    )

    val temperatureUnsupported: FieldConversionDef =
      unsupported("temperature", _.temperature.isDefined, _.copy(temperature = None))
    val topPUnsupported: FieldConversionDef =
      unsupported("top_p", _.top_p.isDefined, _.copy(top_p = None))
    val presencePenaltyUnsupported: FieldConversionDef =
      unsupported(
        "presence_penalty",
        _.presence_penalty.isDefined,
        _.copy(presence_penalty = None)
      )
    val frequencyPenaltyUnsupported: FieldConversionDef = unsupported(
      "frequency_penalty",
      _.frequency_penalty.isDefined,
      _.copy(frequency_penalty = None)
    )
    val reasoningEffortUnsupported: FieldConversionDef =
      unsupported(
        "reasoning_effort",
        _.reasoning_effort.isDefined,
        _.copy(reasoning_effort = None)
      )

    // Live-verified 2026-09-30 ("Unsupported parameter: 'stop' / 'logit_bias' is not supported
    // with this model"): every GPT-5.x and GPT-6 model rejects both - with any reasoning_effort,
    // 'none' included - and so do chat-latest and gpt-5-search-api; the o-series rejects
    // logit_bias, and stop too except o1 / o3-mini. Bedrock's OpenAI models reject stop as well
    // and accept logit_bias but IGNORE it (a +100 bias changes nothing), so it is dropped there
    // too rather than silently lost.
    val stopUnsupported: FieldConversionDef =
      unsupported("stop", _.stop.nonEmpty, _.copy(stop = Nil))
    val logitBiasUnsupported: FieldConversionDef =
      unsupported("logit_bias", _.logit_bias.nonEmpty, _.copy(logit_bias = Map()))

    // Meta's Muse on the Meta Model API refuses both ("is not supported"); Muse Spark Open's
    // hosts refuse verbosity (Fireworks: "Extra inputs are not permitted", Together reads it as
    // an integer) - live 2026-10-13 / 15
    val topLogprobsUnsupported: FieldConversionDef =
      unsupported("top_logprobs", _.top_logprobs.isDefined, _.copy(top_logprobs = None))
    val verbosityUnsupported: FieldConversionDef =
      unsupported("verbosity", _.verbosity.isDefined, _.copy(verbosity = None))

    // MiniMax-M3.1-Flash "does not support this field" (MiniMax's docs, 2026-10-24; accepted
    // live 2026-11-02, not a 400)
    val serviceTierUnsupported: FieldConversionDef =
      unsupported("service_tier", _.service_tier.isDefined, _.copy(service_tier = None))

    // several choices refused: Gemini (candidateCount > 1, every model but 2.x) and GPT-6.2+ -
    // n > 1 is dropped with a warning (one choice comes back)
    private[adapter] val severalChoicesUnsupported: FieldConversionDef = FieldConversionDef(
      _.n.exists(_ > 1),
      _.copy(n = None),
      Some(settings =>
        s"${settings.model} model returns one choice only (n > 1 is a 400), dropping n = ${settings.n.mkString}."
      ),
      warning = true
    )

    // o1 and o3-mini (and their dated snapshots) still accept stop; o3 / o4-mini (and any newer
    // o-model) reject it
    private val oSeriesAcceptingStop = "^o(?:1|3-mini)(?:-\\d{4}-\\d{2}-\\d{2})?$".r

    val stopUnsupportedOnNewerOSeries: FieldConversionDef = FieldConversionDef(
      settings =>
        settings.stop.nonEmpty &&
          !oSeriesAcceptingStop.pattern
            .matcher(canonicalOpenAIModel(settings.model))
            .matches(),
      _.copy(stop = Nil),
      Some(settings => s"${settings.model} model doesn't support stop, dropping it."),
      warning = true
    )

    val reasoningEffortNoneToLow: FieldConversionDef = FieldConversionDef(
      settings => settings.reasoning_effort.contains(ReasoningEffort.none),
      _.copy(reasoning_effort = Some(ReasoningEffort.low)),
      Some(settings =>
        s"${settings.model} model doesn't support reasoning_effort 'none', converting to 'low'."
      ),
      warning = true
    )

    // Function tools on the chat completions API reject an explicit reasoning_effort (other than
    // 'none') on GPT-5.4 / 5.5 (the model default works) - see the chat-tool conversions below.
    // ('none' is accepted with tools - live-verified 2026-09-26 on 5.4 and 5.5)
    val reasoningEffortUnsupportedWithTools: FieldConversionDef = FieldConversionDef(
      settings => settings.reasoning_effort.exists(_ != ReasoningEffort.none),
      _.copy(reasoning_effort = None),
      Some(settings =>
        s"${settings.model} model doesn't support an explicit reasoning_effort together with function tools on the chat completions API, converting to None (model default)."
      ),
      warning = true
    )

    // Function tools on the chat completions API require reasoning_effort = 'none' on GPT-5.6
    // (any other value, or omitting it, is rejected with a 400).
    val reasoningEffortNoneRequiredWithTools: FieldConversionDef = FieldConversionDef(
      settings => !settings.reasoning_effort.contains(ReasoningEffort.none),
      _.copy(reasoning_effort = Some(ReasoningEffort.none)),
      Some(settings =>
        s"${settings.model} model supports function tools on the chat completions API only with reasoning_effort 'none', converting to 'none' (use the Responses API to keep reasoning with tools)."
      ),
      warning = true
    )

    val responseFormatTypeMustBeText: FieldConversionDef = FieldConversionDef(
      settings =>
        settings.response_format_type.isDefined && settings.response_format_type.get != ChatCompletionResponseFormatType.text,
      _.copy(response_format_type = None),
      Some(settings =>
        s"${settings.model} model doesn't support json object/schema response format, converting to None."
      ),
      warning = true
    )
  }

  import FieldConversions._

  private lazy val oBaseConversions =
    Seq(
      maxTokensToMaxCompletionTokens,
      temperatureOneOnly,
      topPOneOnly,
      presencePenaltyZeroOnly,
      frequencyPenaltyZeroOnly,
      parallelToolCallsUnsupported,
      verbosityMediumOnly
    )

  private val o1PreviewConversions =
    oBaseConversions :+ responseFormatTypeMustBeText

  // o1 / o3 / o3-mini / o4-mini, live-verified 2026-09-26: logprobs is a 403, reasoning_effort
  // accepts only low / medium / high / xhigh; 2026-09-30: logit_bias is rejected by all of
  // them, stop by o3 / o4-mini
  private val oConversions =
    oBaseConversions ++ Seq(
      logProbsUnsupported,
      logitBiasUnsupported,
      stopUnsupportedOnNewerOSeries,
      reasoningEffortNoneToLow,
      reasoningEffortMinimalToLow,
      reasoningEffortMaxToXHigh
    )

  // gpt-5 / -mini / -nano, live-verified 2026-09-26: reasoning_effort accepts only minimal /
  // low / medium / high
  val gpt5: SettingsConversion = generic(
    Seq(
      maxTokensToMaxCompletionTokens,
      temperatureOneOnly,
      topPOneOnly,
      presencePenaltyZeroOnly,
      frequencyPenaltyZeroOnly,
      logProbsUnsupported,
      stopUnsupported,
      logitBiasUnsupported,
      reasoningEffortNoneToMinimal,
      reasoningEffortXHighToHigh,
      reasoningEffortMaxToHigh
    )
  )

  // gpt-5-search-api, live-verified 2026-09-26: temperature / top_p / penalties are rejected
  // even at their defaults, logprobs and reasoning_effort are unknown, verbosity is 'medium'
  // only (function tools are not supported at all - left to the API's error)
  val gpt5SearchApi: SettingsConversion = generic(
    Seq(
      maxTokensToMaxCompletionTokens,
      temperatureUnsupported,
      topPUnsupported,
      presencePenaltyUnsupported,
      frequencyPenaltyUnsupported,
      logProbsUnsupported,
      stopUnsupported,
      logitBiasUnsupported,
      reasoningEffortUnsupported,
      verbosityMediumOnly
    )
  )

  // live-verified 2026-09-26: sampling params, penalties and logprobs work without reasoning
  // (no effort, or 'none') and are rejected with it; reasoning_effort accepts none / low /
  // medium / high
  val gpt5_1: SettingsConversion = generic(
    Seq(
      maxTokensToMaxCompletionTokens,
      temperatureOneOnlyWithReasoning,
      topPOneOnlyWithReasoning,
      logProbsUnsupportedWithReasoning,
      presencePenaltyZeroOnlyWithReasoning,
      frequencyPenaltyZeroOnlyWithReasoning,
      stopUnsupported,
      logitBiasUnsupported,
      reasoningEffortMinimalToLow,
      reasoningEffortXHighToHigh,
      reasoningEffortMaxToHigh
    )
  )

  // as 5.1, but reasoning_effort also accepts xhigh (live-verified 2026-09-26)
  val gpt5_2: SettingsConversion = generic(
    Seq(
      maxTokensToMaxCompletionTokens,
      temperatureOneOnlyWithReasoning,
      topPOneOnlyWithReasoning,
      logProbsUnsupportedWithReasoning,
      presencePenaltyZeroOnlyWithReasoning,
      frequencyPenaltyZeroOnlyWithReasoning,
      stopUnsupported,
      logitBiasUnsupported,
      reasoningEffortMinimalToLow,
      reasoningEffortMaxToXHigh
    )
  )

  val gpt5_3: SettingsConversion = generic(
    Seq(
      maxTokensToMaxCompletionTokens,
      temperatureOneOnly,
      topPOneOnly,
      presencePenaltyZeroOnly,
      frequencyPenaltyZeroOnly,
      logProbsUnsupported,
      stopUnsupported,
      logitBiasUnsupported
    )
  )

  // sampling params, penalties and logprobs work without reasoning and are rejected with it -
  // except that the dated gpt-5.4 / 5.4-mini snapshots 403 logprobs always (live 2026-09-26);
  // reasoning_effort accepts none / low / medium / high / xhigh
  val gpt5_4: SettingsConversion = generic(
    Seq(
      maxTokensToMaxCompletionTokens,
      temperatureOneOnlyWithReasoning,
      topPOneOnlyWithReasoning,
      presencePenaltyZeroOnlyWithReasoning,
      frequencyPenaltyZeroOnlyWithReasoning,
      logProbsUnsupportedWithReasoning,
      logProbsUnsupportedOnForbiddenSnapshots,
      stopUnsupported,
      logitBiasUnsupported,
      reasoningEffortMinimalToLow,
      reasoningEffortMaxToXHigh
    )
  )

  // GPT-5.5 restricts all sampling params unconditionally unlike 5.4 which only restricts them when reasoning_effort is set.
  val gpt5_5: SettingsConversion = generic(
    Seq(
      maxTokensToMaxCompletionTokens,
      temperatureOneOnly,
      topPOneOnly,
      presencePenaltyZeroOnly,
      frequencyPenaltyZeroOnly,
      logProbsUnsupported,
      stopUnsupported,
      logitBiasUnsupported,
      reasoningEffortMinimalToLow,
      reasoningEffortMaxToXHigh
    )
  )

  // GPT-5.6 (Sol/Terra/Luna) is reasoning-first; restrict all sampling params unconditionally like 5.5.
  // Verified against the live API 2026-07-11: temperature/top_p/presence_penalty/frequency_penalty/logprobs
  // all return 400 for every tier, and max_tokens must be sent as max_completion_tokens.
  // reasoning_effort on chat completions supports none/low/medium/high/xhigh only - 'max' is
  // Responses-API-only and 'minimal' is rejected by both APIs, so downgrade both here.
  val gpt5_6: SettingsConversion = generic(
    Seq(
      maxTokensToMaxCompletionTokens,
      temperatureOneOnly,
      topPOneOnly,
      presencePenaltyZeroOnly,
      frequencyPenaltyZeroOnly,
      logProbsUnsupported,
      stopUnsupported,
      logitBiasUnsupported,
      reasoningEffortMaxToXHigh,
      reasoningEffortMinimalToLow
    )
  )

  // GPT-6 Astra is reasoning-first like GPT-5.6. Verified against the live API 2026-09-05 (and
  // unchanged on 2026-09-22 and 2026-09-29):
  // temperature/top_p/presence_penalty/frequency_penalty/logprobs all return 400, max_tokens
  // must be sent as max_completion_tokens, and reasoning_effort on chat completions accepts
  // only low/medium/high/xhigh - 'max' is Responses-API-only, while 'minimal' AND 'none' are
  // rejected by both APIs (unlike GPT-5.6, which still accepts 'none' on chat completions).
  // GPT-6.1 Sol follows exactly these rules (live-verified 2026-09-29), GPT-6.1 Terra does not
  // (the Sol/Luna rules) - see isGpt6ReasoningAlwaysOn.
  val gpt6: SettingsConversion = generic(
    Seq(
      maxTokensToMaxCompletionTokens,
      temperatureOneOnly,
      topPOneOnly,
      presencePenaltyZeroOnly,
      frequencyPenaltyZeroOnly,
      logProbsUnsupported,
      stopUnsupported,
      logitBiasUnsupported,
      reasoningEffortMaxToXHigh,
      reasoningEffortMinimalToLow,
      reasoningEffortNoneToLow
    )
  )

  // GPT-6 Sol/Luna keep the GPT-5.6 rules exactly (live-verified 2026-09-22, unchanged on
  // 2026-09-29): sampling params and logprobs are 400s, max_tokens must be
  // max_completion_tokens, reasoning_effort accepts none/low/medium/high/xhigh on chat
  // completions ('max' is Responses-API-only, 'minimal' is rejected by both APIs). GPT-6.1 Sol
  // does NOT - it gets the Astra rules (gpt6).
  val gpt6SolLuna: SettingsConversion = gpt5_6

  /**
   * Applied after [[gpt6]] / [[gpt6SolLuna]]: GPT-6.2+ refuses `n` - even 1 - so it is left
   * out (live 2026-11-18 on 6.2 Sol and Astra; 6.1 and older accept it). Assumed for every
   * tier of 6.2 and newer minors until one is measured otherwise.
   */
  def gpt6SingleChoice(model: String): SettingsConversion =
    if (gpt6Minor(model).exists(_ >= 2))
      gpt6_2Choices
    else
      identity

  // GPT-6.2 (live 2026-11-18, Sol and Astra): "Unsupported parameter: 'n' is not supported with
  // this model. Omit 'n' from the request." - even n = 1, which is left out without a warning
  private lazy val gpt6_2Choices: SettingsConversion = generic(
    Seq(
      FieldConversions.severalChoicesUnsupported,
      FieldConversionDef(_.n.isDefined, _.copy(n = None), None)
    )
  )

  // Function tools on the CHAT COMPLETIONS API (createChatToolCompletion) - verified live
  // 2026-09-26: GPT-5.3 and older accept tools with any reasoning_effort; GPT-5.4 and 5.5
  // reject an explicit reasoning_effort other than 'none' when tools are present (dropped by
  // gpt5_5ChatTools, or routed to the Responses API); GPT-5.6+ and GPT-6 Sol/Luna require
  // reasoning_effort 'none' with tools; GPT-6 Astra and GPT-6.1 Sol require 'none' with tools
  // but reject 'none' altogether, so on them function tools are Responses-API-only
  // (OpenAIChatCompletionServiceImpl routes them there).
  val gpt5_5ChatTools: SettingsConversion = generic(Seq(reasoningEffortUnsupportedWithTools))

  val gpt5_6ChatTools: SettingsConversion = generic(Seq(reasoningEffortNoneRequiredWithTools))

  /**
   * `reasoning_effort` for the RESPONSES API, where the chat-completions conversions above
   * don't apply. Live-verified 2026-09-22 (and 2026-09-29 for GPT-6.1 Sol): GPT-5.6 and GPT-6
   * accept 'max' there (so it is kept) but reject 'minimal' (-> 'low'); GPT-6 Astra and
   * GPT-6.1 Sol also reject 'none' (-> 'low'), GPT-6.1 Terra takes it (live 2026-10-29). Other
   * models are passed through unchanged.
   */
  /**
   * The verbosity to send on the Responses API (`text.verbosity`) - the chat rule sets'
   * counterpart: the o-series and gpt-5-search-api take only 'medium' there too (live
   * 2026-11-18: o3 answers 'low' / 'high' with a 400 on both APIs), so another value is
   * dropped with a warning, as `verbosityMediumOnly` does on chat completions. Any other model
   * gets the value as it is (a non-reasoning model's 400 is left to the API, as on chat
   * completions).
   */
  def responsesVerbosity(
    model: String,
    verbosity: Verbosity
  ): Option[Verbosity] =
    if ((isOSeries(model) || isGpt5SearchApi(model)) && verbosity != Verbosity.medium) {
      logger.warn(
        s"$model model doesn't support verbosity values other than 'medium', dropping it."
      )
      None
    } else
      Some(verbosity)

  def responsesReasoningEffort(
    model: String,
    effort: ReasoningEffort
  ): ReasoningEffort = {
    val gpt5_6OrGpt6 = gpt5Minor(model).exists(_ >= 6) || gpt6Minor(model).isDefined

    effort match {
      case ReasoningEffort.minimal if gpt5_6OrGpt6 =>
        logger.warn(
          s"$model model doesn't support reasoning_effort 'minimal' on the Responses API, converting to 'low'."
        )
        ReasoningEffort.low
      case ReasoningEffort.none if isGpt6ReasoningAlwaysOn(model) =>
        logger.warn(
          s"$model model doesn't support reasoning_effort 'none', converting to 'low'."
        )
        ReasoningEffort.low
      case other => other
    }
  }

  /**
   * Whether the RESPONSES API rejects `temperature` / `top_p` other than the default and
   * `top_logprobs` for this model - live-verified 2026-09-22 on GPT-5.6 and GPT-6 (Astra, Sol,
   * Luna) and 2026-09-29 on GPT-6.1 Sol: "Unsupported parameter" / "logprobs are not supported
   * with reasoning models".
   */
  def responsesSamplingUnsupported(model: String): Boolean =
    gpt5Minor(model).exists(_ >= 6) || gpt6Minor(model).isDefined

  // 'chat-latest' is a rolling ChatGPT-style alias. Verified against the live API 2026-09-02:
  // max_tokens must be sent as max_completion_tokens; temperature/top_p/presence_penalty/
  // frequency_penalty/logprobs all return 400; reasoning_effort accepts only 'medium'.
  val chatLatest: SettingsConversion = generic(
    Seq(
      maxTokensToMaxCompletionTokens,
      temperatureOneOnly,
      topPOneOnly,
      presencePenaltyZeroOnly,
      frequencyPenaltyZeroOnly,
      logProbsUnsupported,
      stopUnsupported,
      logitBiasUnsupported,
      reasoningEffortMediumOnly
    )
  )

  val o: SettingsConversion = generic(oConversions)

  val o1Preview: SettingsConversion = generic(o1PreviewConversions)

  // Mistral's reasoning models take reasoning_effort as a switch (live 2026-10-07, re-probed
  // 2026-11-03): every alias of Medium 3.5 and Small 4 (incl. magistral-* and mistral-vibe-cli-*)
  // accepts only `none` and `high` - the other values are 400s; Mistral-hosted GLM 5.3 (zai-glm-5
  // / -5-3 / -latest) and GLM 5.3 Flash (zai-glm-5-3-flash, listed 2026-10-29) only `low`, `high`
  // and `max`, so they cannot turn reasoning off (GLM 5.2 takes every value). Large 4 took the
  // switch too until Mistral changed it (see `mistralLarge4`). Large 4 and GLM 5.3 reason by
  // default, the others do not.
  private val mistralSwitchReasoningModels = Set(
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

  def isMistralSwitchReasoning(model: String): Boolean =
    mistralSwitchReasoningModels.contains(model)

  // Mistral Large 4 (`mistral-large-4` / `-4-0`): `low`, `medium` and `high` (re-probed
  // 2026-11-03 - `none`, `minimal`, `xhigh` and `max` are 400s; on 2026-10-07 it took only `none`
  // and `high`, so a `none` sent then is refused now). It always reasons: `none` / `minimal` go
  // out as `low`, `xhigh` / `max` as `high`.
  def isMistralLarge4(model: String): Boolean =
    model.startsWith(Models.mistral.mistral_large_4)

  private val mistralGlmModels =
    Set(
      Models.mistral.mistral_zai_glm_5_3,
      "zai-glm-5",
      "zai-glm-latest",
      Models.mistral.mistral_zai_glm_5_3_flash
    )

  def isMistralGlm(model: String): Boolean = mistralGlmModels.contains(model)

  private def reasoningEffortTo(
    from: Set[ReasoningEffort],
    to: ReasoningEffort
  ): FieldConversionDef = FieldConversionDef(
    settings => settings.reasoning_effort.exists(from.contains),
    _.copy(reasoning_effort = Some(to)),
    Some(settings =>
      s"${settings.model} model doesn't support reasoning_effort " +
        s"'${settings.reasoning_effort.getOrElse("")}', converting to '$to'."
    ),
    warning = true
  )

  // reasoning on (`high`) or off (`none`)
  val mistralSwitchReasoning: SettingsConversion = generic(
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

  val mistralLarge4: SettingsConversion = generic(
    Seq(
      reasoningEffortTo(
        Set(ReasoningEffort.none, ReasoningEffort.minimal),
        ReasoningEffort.low
      ),
      reasoningEffortTo(Set(ReasoningEffort.xhigh, ReasoningEffort.max), ReasoningEffort.high)
    )
  )

  // Mistral-hosted DeepSeek V4.1 Flash 1017 (`deepseek-v4-1-flash-1017`, listed 2026-10-29 -
  // DeepSeek's own API and OpenRouter take every value): `none`, `low`, `high`, `xhigh` and
  // `max`; `minimal` and `medium` are 400s (live 2026-10-29)
  def isMistralDeepSeek(model: String): Boolean =
    model.startsWith(Models.mistral.mistral_deepseek_v4_1_flash_1017)

  val mistralDeepSeek: SettingsConversion = generic(
    Seq(
      reasoningEffortTo(Set(ReasoningEffort.minimal), ReasoningEffort.low),
      reasoningEffortTo(Set(ReasoningEffort.medium), ReasoningEffort.high)
    )
  )

  // Meta's Muse Wonder and Muse Spark (the Meta Model API's ids and OpenRouter's `meta/` ones),
  // live 2026-10-13 on the Meta Model API: they always reason - reasoning_effort minimal..max,
  // `none` a 400 ("Supported values: [minimal, low, medium, high, xhigh, max]") - and `max` works
  // on Muse Wonder and Muse Spark 1.3, its Contributor variant included (Meta's docs say it is
  // not), but is a 400 on 1.2 / 1.1. `stop`, `logit_bias` and `verbosity` are 400s ("is not
  // supported"), and so are logprobs, since reasoning is always on - all dropped here; `n` must be
  // 1 and `tool_choice` only "auto" (a forced / required choice is a 400) - left to the API
  def isMuseReasoning(model: String): Boolean = {
    val bare = model.stripPrefix("meta/")
    (bare.startsWith("muse-wonder") || bare.startsWith("muse-spark") ||
      bare.startsWith("muse-ember")) && !isMuseSparkOpen(
      model
    )
  }

  // the versions known to lack `max` - a newer one passes it on
  private def museLacksMax(model: String): Boolean = {
    val bare = model.stripPrefix("meta/")
    bare.startsWith(Models.meta.muse_spark_1_2) || bare.startsWith(
      Models.meta.muse_spark_1_1
    )
  }

  private val museUnsupported = Seq(
    FieldConversions.stopUnsupported,
    FieldConversions.logitBiasUnsupported,
    FieldConversions.logProbsUnsupported,
    FieldConversions.topLogprobsUnsupported,
    FieldConversions.verbosityUnsupported
  )

  val muse: SettingsConversion = settings =>
    generic(
      museUnsupported ++
        (reasoningEffortTo(Set(ReasoningEffort.none), ReasoningEffort.minimal) +:
          (if (museLacksMax(settings.model))
             Seq(reasoningEffortTo(Set(ReasoningEffort.max), ReasoningEffort.xhigh))
           else Nil))
    )(settings)

  // Meta's open-weight Muse Spark Open (2026-10-15): it always reasons and RETURNS the reasoning
  // (unlike the Meta Model API's Muse), and stop, logit_bias, logprobs, penalties, tools with a
  // forced tool_choice and images all work - so none of the Meta Model API's Muse rules apply.
  // Its hosts take reasoning_effort differently (live 2026-10-15):
  //   - Fireworks (`accounts/fireworks/models/muse-spark-open`): `none` is a 400 ("Muse Spark is a
  //     reasoning model; disabling thinking ..."), minimal..max fine - none is sent as minimal
  //   - the model's own chat template - Together (`meta-models/Muse-Spark-Open-816B-A42B`) or the
  //     weights on a server of your own: `none` turns thinking off, low..xhigh fine, `minimal` /
  //     `max` a 400 ("Failed to apply chat template ... Unsupported reasoning effort") - sent as
  //     low / xhigh
  //   - OpenRouter and Vercel's AI Gateway (`meta/muse-spark-open`): minimal..max fine; `none` a
  //     400 on OpenRouter ("Reasoning is mandatory for this endpoint and cannot be disabled.",
  //     live 2026-10-16) and taken by Vercel, which reasons anyway - sent as minimal on both
  // Fireworks and the template refuse verbosity, so it is dropped there; n > 1 is a 400 on
  // Fireworks only - left to the API
  def isMuseSparkOpen(model: String): Boolean =
    lastSegment(model).toLowerCase.startsWith("muse-spark-open")

  private val museSparkOpenFireworks: SettingsConversion = generic(
    Seq(
      reasoningEffortTo(Set(ReasoningEffort.none), ReasoningEffort.minimal),
      FieldConversions.verbosityUnsupported
    )
  )

  private val museSparkOpenGateway: SettingsConversion = generic(
    Seq(reasoningEffortTo(Set(ReasoningEffort.none), ReasoningEffort.minimal))
  )

  private val museSparkOpenTemplate: SettingsConversion = generic(
    Seq(
      reasoningEffortTo(Set(ReasoningEffort.minimal), ReasoningEffort.low),
      reasoningEffortTo(Set(ReasoningEffort.max), ReasoningEffort.xhigh),
      FieldConversions.verbosityUnsupported
    )
  )

  def museSparkOpen(model: String): SettingsConversion =
    if (model.startsWith("accounts/fireworks/")) museSparkOpenFireworks
    else if (model.startsWith("meta/")) museSparkOpenGateway
    else museSparkOpenTemplate

  // low / high / max - no way to turn reasoning off
  val mistralGlm: SettingsConversion = generic(
    Seq(
      reasoningEffortTo(
        Set(ReasoningEffort.none, ReasoningEffort.minimal),
        ReasoningEffort.low
      ),
      reasoningEffortTo(Set(ReasoningEffort.medium), ReasoningEffort.high),
      reasoningEffortTo(Set(ReasoningEffort.xhigh), ReasoningEffort.max)
    )
  )

  // MiniMax-M3.1-Flash on MiniMax's direct API (api.minimax.io / api.minimaxi.com): it always
  // thinks - reasoning_effort low..max per MiniMax's docs (2026-10-24), `max` when omitted. Live
  // 2026-11-02 (raw, 47 cases): `none` is a 400 ("requires adaptive thinking; reasoning effort
  // none is not allowed", code 2013), so it is sent as low; `minimal` is accepted though not
  // listed ("allowed: low, medium, high, xhigh, max") and thinks like low - sent as low too;
  // `service_tier` is accepted, yet Flash "does not support this field" per the docs - dropped;
  // `stop` and `logprobs` are accepted and IGNORED (the text runs past the stop string, no
  // logprobs come back) - dropped with a warning rather than silently lost, on M3 too
  def isMiniMaxFlash(model: String): Boolean =
    model.startsWith(Models.minimax.minimax_m3_1_flash)

  private val miniMaxIgnoredFields = Seq(
    FieldConversions.stopUnsupported,
    FieldConversions.logProbsUnsupported,
    FieldConversions.topLogprobsUnsupported
  )

  val miniMaxFlash: SettingsConversion = generic(
    Seq(
      reasoningEffortTo(
        Set(ReasoningEffort.none, ReasoningEffort.minimal),
        ReasoningEffort.low
      ),
      FieldConversions.serviceTierUnsupported
    ) ++ miniMaxIgnoredFields
  )

  // Amazon Ergo 1.0 (Bedrock runtime's chat completions; OpenRouter / Vercel `amazon/ergo-1.0`),
  // live 2026-12-02 on `global.` / `us.amazon.ergo-1.0`: it always reasons - reasoning_effort
  // low / medium / high / xhigh / max, `none` and `minimal` 400s ("Supported values are: 'low',
  // ...") - sent as low; temperature, top_p and both penalties are accepted only at their
  // defaults (1, 0.99, 0 - "This model accepts 'temperature' only with the value 1") - dropped;
  // stop, logprobs, logit_bias, seed, verbosity and max_tokens are accepted; n > 1 is a 400,
  // left to the API
  def isAmazonErgo(model: String): Boolean =
    model.contains(Models.amazon.amazon_ergo_1_0) ||
      model.startsWith(Models.openRouter.amazon_ergo_1_0)

  val amazonErgo: SettingsConversion = generic(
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

  // SubQ Savant (Subquadratic's long-context model, preview since 2026-12-02) on SubQ's chat
  // completions, live 2026-12-02 (raw): it always reasons - `none` a 400 ("Thinking cannot be
  // disabled for this model."), minimal / medium / xhigh accepted and run as low / high / max - so
  // none is sent as low; temperature only 1 ("'temperature' must be 1") - another value sent as 1;
  // logprobs, top_logprobs and logit_bias 400s ("is not supported for this model") - dropped;
  // top_p, stop, n, seed, penalties, verbosity, max_completion_tokens and unknown fields accepted
  def isSubQSavant(model: String): Boolean =
    lastSegment(model).startsWith("subq-savant")

  val subqSavant: SettingsConversion = generic(
    Seq(
      reasoningEffortTo(Set(ReasoningEffort.none), ReasoningEffort.low),
      FieldConversions.temperatureOneOnly,
      FieldConversions.logProbsUnsupported,
      FieldConversions.topLogprobsUnsupported,
      FieldConversions.logitBiasUnsupported
    )
  )

  // MiniMax-M3 on MiniMax's direct API, live 2026-11-02 (raw): it writes its thinking INTO
  // `content` as `<think>...</think>` (a JSON answer starts with it) unless `reasoning_split =
  // true` - then the thinking comes as `reasoning_content` plus `reasoning_details` (sync and
  // stream), and either is read back in a tool loop (round 2 prompt tokens 653 -> 807) - so the
  // split is sent unless extra_params set it. Its reasoning_effort is accepted (none / minimal
  // too) but `none` does not stop the thinking (86-124 reasoning tokens) - only `thinking.type =
  // disabled` does (`enabled` is a 400, "allowed: adaptive, disabled"), so none is sent as that,
  // unless extra_params set a `thinking`. n > 1 is a 400, left to the API
  def isMiniMaxM3(model: String): Boolean =
    model.startsWith(Models.minimax.minimax_m3) && !isMiniMaxFlash(model)

  val miniMaxM3: SettingsConversion = generic(
    Seq(
      FieldConversionDef(
        !_.extra_params.contains("reasoning_split"),
        settings =>
          settings.copy(extra_params = settings.extra_params + ("reasoning_split" -> true)),
        None
      ),
      FieldConversionDef(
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
    ) ++ miniMaxIgnoredFields
  )

  // Gemini on Google's API, live 2026-11-04 on 11 models (2.5 Flash / Flash-Lite / Pro, 3.1
  // Flash-Lite, 3.1 Pro preview, 3.5 / 3.8 Flash, gemini-flash-latest / -flash-lite-latest, 4
  // Argon, Gemma 4 31B), natively and through its OpenAI-compatible endpoint alike: a non-zero
  // presence / frequency penalty is a 400 on every one ("Penalty is not enabled for this
  // model"), and the OpenAI endpoint does not know `frequency_penalty` at all (a 400 "Unknown name
  // \"frequency_penalty\"" even for 0) - so both are dropped, with a warning unless 0. More than
  // one candidate (`n` / `candidateCount` > 1) works on Gemini 2.x only; every newer model, the
  // `-latest` aliases and Gemma 4 answer a 400 "Multiple candidates is not enabled for this
  // model" - dropped there with a warning (the reply has one choice)

  /**
   * Whether the chat completions body gets the [[gemini]] rules: an id whose last `/` segment
   * starts with `gemini-` (Google serves every Gemini, whichever host routes it). A Gemma id
   * is left alone - other hosts serve Gemma with penalties and `n`.
   */
  def isGemini(model: String): Boolean = lastSegment(model).startsWith("gemini-")

  // the id after its last `/` ("" for an id ending in one - `split('/').last` threw on "/")
  private def lastSegment(model: String) = model.substring(model.lastIndexOf('/') + 1)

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

  /**
   * The settings Gemini refuses, for any model on Google's API (the Gemini adapter applies it
   * to every model, Gemma included; the chat completions body to [[isGemini]] ids).
   */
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

  // Nano Banana 3 refuses any output limit - natively and on the OpenAI endpoint alike, a 400
  // "max_output_tokens is not supported for this model" (live 2026-12-09; 2.1 takes one)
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

  private def groqConversions(
    reasoningFormat: Option[ReasoningFormat] = None
  ) = Seq(
    // max tokens
    FieldConversionDef(
      settings =>
        (
          settings.model.endsWith(
            Models.groq.graveyard.deepseek_r1_distill_llama_70b
          ) || settings.model.endsWith(
            Models.groq.graveyard.deepseek_r1_distill_qwen_32b
          )
        ) && settings.max_tokens.isDefined,
      settings =>
        settings.copy(max_tokens = None).setMaxCompletionTokens(settings.max_tokens.get),
      Some(settings =>
        s"Groq deepseek R1 model ${settings.model} model doesn't support max_tokens, converting to max_completion_tokens."
      )
    ),
    // reasoning format
    FieldConversionDef(
      settings =>
        (
          settings.model.endsWith(
            Models.groq.graveyard.deepseek_r1_distill_llama_70b
          ) || settings.model.endsWith(
            Models.groq.graveyard.deepseek_r1_distill_qwen_32b
          )
        ) && reasoningFormat.isDefined,
      _.setReasoningFormat(reasoningFormat.get),
      Some(settings =>
        s"Setting reasoning format '${reasoningFormat.get}' for Groq deepseek R1 mode ${settings.model}."
      )
    )
  )

  def groq(reasoningFormat: Option[ReasoningFormat] = None): SettingsConversion =
    generic(groqConversions(reasoningFormat))
}
