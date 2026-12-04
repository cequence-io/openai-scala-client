package io.cequence.openaiscala.domain

import io.cequence.openaiscala.domain.response.{
  AssembledChatCompletion,
  ChatCompletionResponse,
  ChatToolCompletionResponse
}
import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettings

import java.time.{Duration, Instant}
import scala.reflect.ClassTag

/**
 * One chat call seen by `OpenAIServiceAdapters.chatCompletionObserve` (since 2.1.0): what was
 * asked, how it ended and when - one per run of the call or stream, also for a run that
 * failed, was interrupted or timed out, or whose consumer cancelled it.
 *
 * @param call
 *   the entry point
 * @param messages
 *   the call's messages
 * @param settings
 *   the call's settings, without the observation context
 * @param tools
 *   the tools of a tool call or typed stream (none for the other calls)
 * @param responseToolChoice
 *   the tool choice of a tool call or typed stream
 * @param context
 *   the value the call's settings carried (`setObservationContext`) - never sent to the
 *   provider
 * @param outcome
 *   how the call ended
 * @param started
 *   when the run started
 * @param firstChunk
 *   when a stream's first generated content arrived (text, thinking, a refusal or a tool
 *   call): the time to first token; none for the sync calls
 * @param ended
 *   when the run ended
 */
final case class ChatCompletionObservation(
  call: ObservedChatCall,
  messages: Seq[BaseMessage],
  settings: CreateChatCompletionSettings,
  tools: Seq[ChatCompletionTool],
  responseToolChoice: Option[String],
  context: Option[Any],
  outcome: ChatCompletionOutcome,
  started: Instant,
  firstChunk: Option[Instant],
  ended: Instant
) {

  def duration: Duration = Duration.between(started, ended)

  def timeToFirstChunk: Option[Duration] = firstChunk.map(Duration.between(started, _))

  /** The context if it is a `T`. */
  def contextAs[T](
    implicit tag: ClassTag[T]
  ): Option[T] =
    context.collect { case value: T => value }
}

/** The entry point of an observed chat call. */
sealed trait ObservedChatCall

object ObservedChatCall {

  /** `createChatCompletion` (and the JSON / failover helpers on it). */
  case object ChatCompletion extends ObservedChatCall

  /** `createChatToolCompletion`. */
  case object ChatToolCompletion extends ObservedChatCall

  /** `createChatCompletionStreamed` - OpenAI-shaped chunks. */
  case object ChatCompletionStreamed extends ObservedChatCall

  /** `createChatToolCompletionStreamed` - the typed stream (and the variants on it). */
  case object ChatToolCompletionStreamed extends ObservedChatCall
}

/** How an observed chat call ended. */
sealed trait ChatCompletionOutcome

object ChatCompletionOutcome {

  /** A chat call answered. */
  final case class Answered(response: ChatCompletionResponse) extends ChatCompletionOutcome

  /** A tool call answered - its tool calls included. */
  final case class ToolAnswered(response: ChatToolCompletionResponse)
      extends ChatCompletionOutcome

  /**
   * A stream completed: its reply assembled (id, model, text, thinking, tool calls, finish
   * reason, usage) and how many elements it streamed.
   */
  final case class Streamed(
    reply: AssembledChatCompletion,
    chunks: Int
  ) extends ChatCompletionOutcome

  /** The call or stream failed - a stream with what it had streamed until then. */
  final case class Failed(
    error: Throwable,
    partial: Option[AssembledChatCompletion]
  ) extends ChatCompletionOutcome

  /**
   * The call was interrupted or timed out, or a stream's consumer cancelled it - a stream with
   * what it had streamed until then.
   */
  final case class Cancelled(partial: Option[AssembledChatCompletion])
      extends ChatCompletionOutcome
}
