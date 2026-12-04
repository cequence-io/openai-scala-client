package io.cequence.openaiscala.domain

import scala.collection.mutable

/**
 * What a model is for (since 2.1.0) - the kind sub-objects of [[Models]] are named after it.
 */
sealed trait ModelKind

object ModelKind {

  /** Text generation - chat completions, the Responses API, completions. */
  case object Llm extends ModelKind

  case object Embedding extends ModelKind

  case object Image extends ModelKind

  case object Video extends ModelKind

  /** Speech, transcription, translation and realtime voice. */
  case object Audio extends ModelKind

  /** Moderation and guard models. */
  case object Moderation extends ModelKind

  /**
   * Decision models - typed answers with probabilities (System One, OpenAI's Decisions API).
   */
  case object Decision extends ModelKind

  /** Anything else (OCR, ...). */
  case object Other extends ModelKind

  val values: Seq[ModelKind] =
    Seq(Llm, Embedding, Image, Video, Audio, Moderation, Decision, Other)
}

/**
 * What the library knows about a model id (since 2.1.0) - see [[Models.spec]].
 *
 * @param id
 *   the id as the API takes it
 * @param providers
 *   the [[Models]] objects that list it: its maker's (`anthropic`) or a host's (`bedrock`,
 *   `openRouter`, ...) - an id several hosts share is listed by each
 * @param kinds
 *   what it is for
 * @param deprecated
 *   retired or scheduled for retirement wherever it is listed - every constant of the id is
 *   `@deprecated` (an id a host still serves next to its maker's deprecated constant is not:
 *   `MiniMax-M2.7`, gone from MiniMax's API, on SambaNova)
 * @param of
 *   for a host's spelling of another maker's model, the maker's own id (`anthropic.claude-
 *   haiku-5-5` is `claude-haiku-5-5` on Bedrock) - see [[Models.hostIds]]
 */
final case class ModelSpec(
  id: String,
  providers: Seq[String],
  kinds: Seq[ModelKind],
  deprecated: Boolean,
  of: Option[String]
)

/** Where the [[Models]] constants register as they are defined (since 2.1.0). */
private[domain] object ModelRegistry {

  // guarded by `this`: the provider objects are initialized on any thread
  private val byId = mutable.LinkedHashMap.empty[String, ModelSpec]

  def define(
    provider: String,
    kind: ModelKind,
    id: String,
    deprecated: Boolean,
    of: Option[String]
  ): String = synchronized {
    val merged = byId.get(id) match {
      case None =>
        ModelSpec(id, Seq(provider), Seq(kind), deprecated, of)

      case Some(spec) =>
        spec.copy(
          providers = (spec.providers :+ provider).distinct,
          kinds = (spec.kinds :+ kind).distinct,
          deprecated = spec.deprecated && deprecated,
          of = spec.of.orElse(of)
        )
    }
    byId.update(id, merged)
    id
  }

  def spec(id: String): Option[ModelSpec] = synchronized(byId.get(id))

  def all: Seq[ModelSpec] = synchronized(byId.values.toList)
}
