package io.cequence.openaiscala.anthropic.service.impl

import io.cequence.openaiscala.anthropic.JsonFormats._
import io.cequence.openaiscala.anthropic.domain.Content.ContentBlock.{
  RedactedThinkingBlock,
  ThinkingBlock
}
import io.cequence.openaiscala.anthropic.domain.Content.ContentBlockBase
import io.cequence.openaiscala.anthropic.domain.Message
import io.cequence.openaiscala.anthropic.domain.Message.{
  AssistantMessage,
  AssistantMessageContent,
  SystemMessage,
  SystemMessageContent
}
import io.cequence.openaiscala.anthropic.domain.settings.AnthropicCreateMessageSettings
import play.api.libs.json._

import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Keeps the thinking the adapter carries back within Anthropic's prefix check. A thinking
 * block is bound to what came before it when Claude produced it - `system`, `tools` and the
 * earlier messages - and to the thinking block before it; the models with preserved thinking
 * answer a request that sends a block whose prefix changed with a 400 "The block is bound to a
 * different conversation" (Opus / Sonnet 5.6 and Fable / Mythos 5.2 - live 2026-12-22: Sonnet
 * 5.6 refused carried thinking once the system prompt had gained a line, while Claude 4.6,
 * Haiku 4.5, Sonnet / Opus 5.5 and Fable 5.1 accepted and read it; the adapter binds only for
 * the former, `bindsThinkingToPrefix`). The adapter changes the prefix itself (a forced tool
 * choice that the model refuses becomes an instruction in `system` for that round only, every
 * system message goes to `system`), and so can its caller.
 *
 * So each block the service returns is recorded with a digest of its request's prefix and the
 * block before it ([[record]]), and [[bind]] sends a carried block only while all of that is
 * unchanged: the newest run of carried blocks whose prefixes match and which follow each other
 * as produced (Anthropic lets the oldest blocks be left out, never one in between), each
 * opening its turn as it did (a block that followed other content in its turn cannot be put
 * back in place - the OpenAI-shaped messages keep thinking apart). The digests leave thinking
 * blocks and `cache_control` markers out, as the check does.
 *
 * Thread-safe: the map is guarded by its own lock. One per underlying service ([[of]]).
 */
private[impl] final class ThinkingBindings(maxEntries: Int = 16384) {

  import ThinkingBindings._

  private val bindings =
    new java.util.LinkedHashMap[String, Binding](64, 0.75f, true) {
      override def removeEldestEntry(eldest: java.util.Map.Entry[String, Binding]): Boolean =
        size() > maxEntries
    }

  /**
   * Records the thinking blocks of a response (one call, a continuation round included) with
   * what its request sent before them.
   */
  def record(
    request: Seq[Message],
    settings: AnthropicCreateMessageSettings,
    response: Seq[ContentBlockBase]
  ): Unit = {
    val prefix = prefixDigests(request, settings).last
    val (_, _, recorded) =
      response.foldLeft((lastThinking(request), true, List.empty[(String, Binding)])) {
        case ((previous, leading, acc), block) =>
          thinkingKey(block) match {
            case Some(key) =>
              (Some(key), leading, (key, Binding(prefix, previous, leading)) :: acc)
            case None => (previous, false, acc)
          }
      }

    if (recorded.nonEmpty)
      bindings.synchronized {
        recorded.reverse.foreach { case (key, binding) => bindings.put(key, binding) }
      }
  }

  /**
   * The request with only the carried thinking that passes the prefix check, and how many
   * carried blocks were left out.
   */
  def bind(
    messages: Seq[Message],
    settings: AnthropicCreateMessageSettings
  ): (Seq[Message], Int) = {
    // every thinking block in the request: (message index, block index, key, opens its turn)
    val carried = messages.zipWithIndex.flatMap {
      case (AssistantMessageContent(blocks), messageIndex) =>
        val leadingCount = blocks.takeWhile(thinkingKey(_).isDefined).size
        blocks.zipWithIndex.flatMap { case (block, blockIndex) =>
          thinkingKey(block).map(key =>
            (messageIndex, blockIndex, key, blockIndex < leadingCount)
          )
        }
      case _ => Nil
    }

    if (carried.isEmpty)
      (messages, 0)
    else {
      lazy val prefixes = prefixDigests(messages, settings)
      val known = bindings.synchronized {
        carried.map { case (_, _, key, _) => Option(bindings.get(key)) }
      }

      val sendable = carried.zip(known).map {
        case ((messageIndex, _, _, opensTurn), Some(binding)) =>
          opensTurn && binding.leading && binding.prefix == prefixes(messageIndex)
        case (_, None) => false
      }

      // block k follows block k - 1 as produced
      def follows(k: Int): Boolean =
        known(k).exists(_.previous.contains(carried(k - 1)._3))

      val start =
        if (!sendable.last) carried.size
        else {
          var k = carried.size - 1
          while (k > 0 && sendable(k - 1) && follows(k)) k -= 1
          k
        }

      if (start == 0)
        (messages, 0)
      else {
        val dropped = carried.take(start).map { case (m, b, _, _) => (m, b) }.toSet
        val bound = messages.zipWithIndex.map {
          case (AssistantMessageContent(blocks), messageIndex)
              if dropped.exists(_._1 == messageIndex) =>
            val kept = blocks.zipWithIndex.collect {
              case (block, blockIndex) if !dropped((messageIndex, blockIndex)) => block
            }
            if (kept.nonEmpty) AssistantMessageContent(kept) else AssistantMessage("")

          case (message, _) => message
        }
        (bound, start)
      }
    }
  }
}

private[impl] object ThinkingBindings {

  private final case class Binding(
    prefix: String,
    previous: Option[String],
    leading: Boolean
  )

  private val byService = new java.util.WeakHashMap[AnyRef, ThinkingBindings]()

  /** The bindings of the thinking the given (underlying) service returned. */
  def of(service: AnyRef): ThinkingBindings =
    byService.synchronized {
      Option(byService.get(service)).getOrElse {
        val bindings = new ThinkingBindings()
        byService.put(service, bindings)
        bindings
      }
    }

  private def thinkingKey(block: ContentBlockBase): Option[String] =
    block.content match {
      case ThinkingBlock(_, signature) => Some(digest("t:" + signature))
      case RedactedThinkingBlock(data) => Some(digest("r:" + data))
      case _                           => None
    }

  private def lastThinking(messages: Seq[Message]): Option[String] =
    messages.reverseIterator.collectFirst {
      case AssistantMessageContent(blocks) if blocks.exists(thinkingKey(_).isDefined) =>
        blocks.flatMap(thinkingKey).last
    }

  /**
   * The prefix digest before each message, and after the last one (one more element than there
   * are messages): a hash chain over `system`, `tools` / MCP servers and each message, without
   * thinking blocks or cache markers.
   */
  private def prefixDigests(
    messages: Seq[Message],
    settings: AnthropicCreateMessageSettings
  ): IndexedSeq[String] = {
    val system = messages.filter(_.isSystem)

    val systemJson = JsArray(system.map {
      case SystemMessage(text, _) => JsString(text)
      case SystemMessageContent(blocks) =>
        Json.toJson(blocks)(Writes.seq(contentBlockBaseWrites))
      case other => Json.toJson(other)
    })
    val header = Json.arr(
      systemJson,
      Json.toJson(settings.tools)(Writes.seq(toolWrites)),
      Json.toJson(settings.mcp_servers)(Writes.seq(mcpServerURLDefinitionWrites))
    )

    // system messages go to `system`, so they take no place among the messages' indices
    val start = digest(Json.stringify(canonical(header)))
    messages
      .scanLeft(start) {
        (
          previous,
          message
        ) =>
          if (message.isSystem) previous
          else digest(previous + Json.stringify(canonical(Json.toJson(message))))
      }
      .toIndexedSeq
  }

  // what the prefix check compares: no thinking blocks, no cache markers
  private def canonical(json: JsValue): JsValue =
    json match {
      case JsObject(fields) =>
        JsObject(fields.collect {
          case (name, value) if name != "cache_control" => name -> canonical(value)
        })

      case JsArray(values) =>
        JsArray(values.filterNot(isThinkingJson).map(canonical))

      case other => other
    }

  private def isThinkingJson(json: JsValue): Boolean =
    (json \ "type").asOpt[String].exists(t => t == "thinking" || t == "redacted_thinking")

  private def digest(value: String): String =
    MessageDigest
      .getInstance("SHA-256")
      .digest(value.getBytes(StandardCharsets.UTF_8))
      .map("%02x".format(_))
      .mkString
}
