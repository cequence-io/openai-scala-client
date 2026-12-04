package io.cequence.openaiscala.examples.adapters

import io.cequence.openaiscala.domain.Models

import io.cequence.openaiscala.domain.ChatCompletionOutcome._
import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettings
import io.cequence.openaiscala.domain.settings.ObservationSettingsOps._
import io.cequence.openaiscala.domain.{ChatCompletionObservation, SystemMessage, UserMessage}
import io.cequence.openaiscala.examples.ExampleBase
import io.cequence.openaiscala.service._
import io.cequence.openaiscala.service.adapter.OpenAIServiceAdapters
import io.cequence.wsclient.stream.AsyncCall

import scala.concurrent.Future

/**
 * Observes chat calls (since 2.1.0): one observation per call - its outcome, timings and the
 * per-call context set on the settings (never sent to OpenAI). Needs
 * `OPENAI_SCALA_CLIENT_API_KEY`.
 */
object ChatCompletionObserveAdapterExample extends ExampleBase[OpenAIService] {

  private final case class RequestInfo(
    tenant: String,
    requestId: String
  )

  private def log(observation: ChatCompletionObservation): Unit = {
    val outcome = observation.outcome match {
      case Answered(response) =>
        s"answered, ${response.usage.flatMap(_.completion_tokens).getOrElse("N/A")} tokens"
      case ToolAnswered(response) =>
        s"answered with ${response.assistantToolMessage.tool_calls.size} tool call(s)"
      case Streamed(reply, chunks) =>
        s"streamed ${reply.text.length} chars in $chunks chunks"
      case Failed(error, _) =>
        s"failed: ${error.getMessage}"
      case Cancelled(_) =>
        "cancelled"
    }
    val request =
      observation.contextAs[RequestInfo].fold("-")(r => s"${r.tenant}/${r.requestId}")

    println(
      s"[$request] ${observation.call} ${observation.settings.model} in ${observation.duration.toMillis} ms - $outcome"
    )
  }

  override val service: OpenAIService =
    OpenAIServiceAdapters.forFullService.chatCompletionObserve(observation =>
      AsyncCall.future(Future(log(observation)))
    )(
      OpenAIServiceFactory()
    )

  private val messages = Seq(
    SystemMessage("You are a helpful assistant."),
    UserMessage("What is the weather like in Norway?")
  )

  override protected def run: Future[_] =
    service
      .createChatCompletion(
        messages,
        CreateChatCompletionSettings(Models.openai.gpt_5_4_mini)
          .setObservationContext(RequestInfo("acme", "req-42"))
      )
      .map(response => println(response.contentHead))
}
