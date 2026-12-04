package io.cequence.openaiscala.domain

/**
 * The model groups behind [[io.cequence.openaiscala.domain.Models]] (since 2.1.0): one trait
 * per provider and kind (`AnthropicLlmModels`, `OpenRouterTypeSafeDecisionModels`, ...), each
 * model written once and mixed into every path that shows it - `Models.anthropic`,
 * `Models.anthropic.llm` and the kind-first `Models.llm.anthropic`. Use the paths of `Models`;
 * the traits are not meant to be extended.
 */
package object models {

  // a model's id, registered with what it is (see Models.spec)
  private[domain] def define(
    provider: String,
    kind: ModelKind,
    id: String,
    deprecated: Boolean = false,
    of: Option[String] = None
  ): String =
    ModelRegistry.define(provider, kind, id, deprecated, of)
}
