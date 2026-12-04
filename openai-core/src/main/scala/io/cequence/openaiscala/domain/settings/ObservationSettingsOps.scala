package io.cequence.openaiscala.domain.settings

/**
 * The observation context of a chat call (since 2.1.0): an opaque value - a request id, a
 * tenant, a whole case class - that `OpenAIServiceAdapters.chatCompletionObserve` hands to its
 * observer with the call's [[io.cequence.openaiscala.domain.ChatCompletionObservation]]. It
 * rides in `extra_params` under [[ObservationContextParam]] and is never sent to a provider:
 * the observe adapter takes it out before the call, and the OpenAI-shaped request bodies leave
 * it out too.
 *
 * {{{
 * import io.cequence.openaiscala.domain.settings.ObservationSettingsOps._
 *
 * service.createChatCompletion(messages, settings.setObservationContext(RequestInfo(tenant, id)))
 * }}}
 */
object ObservationSettingsOps {

  val ObservationContextParam = "openai_scala_client_observation_context"

  /** The adapter-only keys - never an API parameter. */
  val knownParams: Set[String] = Set(ObservationContextParam)

  implicit class ObservationSettingsExt(settings: CreateChatCompletionSettings) {

    /** The settings with `context` for the call's observation (replacing an earlier one). */
    def setObservationContext(context: Any): CreateChatCompletionSettings =
      settings.copy(extra_params =
        settings.extra_params + (ObservationContextParam -> context)
      )

    def observationContext: Option[Any] =
      settings.extra_params.get(ObservationContextParam)

    def withoutObservationContext: CreateChatCompletionSettings =
      if (settings.extra_params.contains(ObservationContextParam))
        settings.copy(extra_params = settings.extra_params - ObservationContextParam)
      else
        settings
  }
}
