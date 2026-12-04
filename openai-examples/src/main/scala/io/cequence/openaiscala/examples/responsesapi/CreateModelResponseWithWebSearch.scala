package io.cequence.openaiscala.examples.responsesapi

import scala.concurrent.Future
import io.cequence.openaiscala.domain.responsesapi.{CreateModelResponseSettings, Inputs}
import io.cequence.openaiscala.examples.Example
import io.cequence.openaiscala.domain.Models
import io.cequence.openaiscala.domain.responsesapi.OutputMessageContent.OutputText
import io.cequence.openaiscala.domain.responsesapi.tools.Tool
import io.cequence.openaiscala.domain.responsesapi.Annotation

object CreateModelResponseWithWebSearch extends Example {

  override def run: Future[Unit] =
    service
      .createModelResponse(
        Inputs.Text("What was a positive news story from today?"),
        settings = CreateModelResponseSettings(
          model = Models.openai.gpt_6_1_terra,
          tools = Seq(Tool.webSearch())
        )
      )
      .map { response =>
        println(response.outputText.getOrElse("N/A"))

        // citations
        val citations: Seq[Annotation.UrlCitation] = response.outputMessageContents.collect {
          case e: OutputText =>
            e.annotations.collect { case citation: Annotation.UrlCitation => citation }
        }.flatten

        println("Citations:")
        citations.foreach { citation =>
          println(s"${citation.title} - ${citation.url}")
        }
      }
}
