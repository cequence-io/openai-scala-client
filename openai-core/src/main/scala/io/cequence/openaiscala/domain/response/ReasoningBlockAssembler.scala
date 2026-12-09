package io.cequence.openaiscala.domain.response

import io.cequence.openaiscala.domain.ReasoningBlock

/**
 * Cuts a typed stream's reasoning chunks into [[ReasoningBlock]]s - the one rule shared by
 * `ReasoningMessage.fromChunks` and the typed streams that remember what they streamed (see
 * `ProducedReasoning.remembering`), so a block a caller builds from the chunks has the key the
 * stream remembered it under:
 *   - [[ChatChunk.Thinking]] texts accumulate into the open block;
 *   - a [[ChatChunk.ThinkingSignature]] without a call id closes it with that signature (with
 *     no thinking before it, a block of an empty text - Anthropic's thinking that was not
 *     displayed); one with a call id is a function call's (Gemini, Vertex AI), not a block;
 *   - a [[ChatChunk.RedactedThinking]] is a block of its own (its data as `encrypted`);
 *   - any other content, the `Finish` and `Done` close the open block as a text-only one
 *     (Gemini's unsigned thoughts before a function call); `Start`, `Usage` and `Other` leave
 *     it open.
 *
 * Not thread-safe: one per stream run.
 */
private[openaiscala] final class ReasoningBlockAssembler {

  private var openText: Option[StringBuilder] = None

  /** The blocks the chunk closes, in order. */
  def add(chunk: ChatChunk): List[ReasoningBlock] =
    chunk match {
      case ChatChunk.Thinking(text) =>
        openText match {
          case Some(builder) =>
            builder.append(text)

          case None =>
            openText = Some(new StringBuilder(text))
        }
        Nil

      case ChatChunk.ThinkingSignature(signature, None) =>
        val text = takeText().getOrElse("")
        List(ReasoningBlock(text = Some(text), signature = Some(signature)))

      case ChatChunk.ThinkingSignature(_, Some(_)) =>
        Nil

      case ChatChunk.RedactedThinking(data) =>
        close() :+ ReasoningBlock(encrypted = Some(data))

      case _: ChatChunk.Start | _: ChatChunk.Usage | _: ChatChunk.Other =>
        Nil

      case _ =>
        close()
    }

  /** The open block as a text-only one, if it has text. */
  def close(): List[ReasoningBlock] =
    takeText().filter(_.nonEmpty).map(text => ReasoningBlock(text = Some(text))).toList

  private def takeText(): Option[String] = {
    val text = openText.map(_.toString)
    openText = None
    text
  }
}
