package io.cequence.openaiscala.domain.settings

import io.cequence.wsclient.domain.EnumValue

/**
 * How a tool call may use its tools, beyond the forced function of `responseToolChoice` and
 * the default `auto` (since 2.1.0) - for any provider adapter.
 */
sealed trait ToolChoiceMode extends EnumValue

object ToolChoiceMode {

  /**
   * The model must call at least one of the tools: OpenAI's `required`, Anthropic's `any` (on
   * a model that refuses a forced choice: `auto` plus an instruction to call one), Gemini's
   * and Vertex AI's `ANY`.
   */
  case object Required extends ToolChoiceMode

  /**
   * The model must call no tool (the tools stay declared): OpenAI's `none`, Anthropic's
   * `none`, Gemini's and Vertex AI's `NONE`.
   */
  case object Disabled extends ToolChoiceMode

  def values: Seq[ToolChoiceMode] = Seq(Required, Disabled)
}

/**
 * The tool choice mode of a call (since 2.1.0): rides in `extra_params` under
 * [[ToolChoiceParam]] and is never sent as such - each adapter maps it (OpenAI's chat
 * completions and Responses API, Anthropic, Gemini, Vertex AI; the others ignore it). A forced
 * function (`responseToolChoice`) wins over it.
 *
 * {{{
 * import io.cequence.openaiscala.domain.settings.ToolChoiceSettingsOps._
 *
 * service.createChatToolCompletion(messages, tools, settings = settings.setToolChoice(ToolChoiceMode.Required))
 * }}}
 */
object ToolChoiceSettingsOps {

  val ToolChoiceParam = "openai_scala_client_tool_choice"

  /** The adapter-only keys - never an API parameter. */
  val knownParams: Set[String] = Set(ToolChoiceParam)

  implicit class ToolChoiceSettingsExt(settings: CreateChatCompletionSettings) {

    def setToolChoice(mode: ToolChoiceMode): CreateChatCompletionSettings =
      settings.copy(extra_params = settings.extra_params + (ToolChoiceParam -> mode))

    def toolChoiceMode: Option[ToolChoiceMode] =
      settings.extra_params.get(ToolChoiceParam).collect { case mode: ToolChoiceMode => mode }
  }
}

/**
 * The provider-neutral `extra_params` keys only the library's adapters read (the observation
 * context, the tool choice mode), which the OpenAI-shaped request bodies leave out. Not every
 * adapter-only key: the provider-specific settings keys (`setAnthropicTools`,
 * `setTypeSafeNoulThreshold`, ...) are read by their adapters and not stripped elsewhere.
 */
object AdapterOnlyParams {

  val keys: Set[String] =
    ObservationSettingsOps.knownParams ++ ToolChoiceSettingsOps.knownParams
}
