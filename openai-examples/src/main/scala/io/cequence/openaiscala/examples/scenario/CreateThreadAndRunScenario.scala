package io.cequence.openaiscala.examples.scenario

import io.cequence.openaiscala.domain.AssistantTool.FileSearchTool
import io.cequence.openaiscala.domain._
import io.cequence.openaiscala.domain.settings.FileUploadPurpose
import io.cequence.openaiscala.examples.Example
import io.cequence.wsclient.service.PollingHelperCore

import java.io.File
import scala.concurrent.Future

object CreateThreadAndRunScenario extends Example with PollingHelperCore {

  private def scheduleFile(): File = {
    val resource = getClass.getResource("/CRA.txt")
    if (resource == null) {
      throw new RuntimeException("Failed to load CRA.txt from resources")
    }
    new File(resource.getFile)
  }

  override protected def run: Future[_] = {
    for {
      fileInfo <- service.uploadFile(
        scheduleFile(),
        purpose = FileUploadPurpose.assistants
      )

      vectorStore <- service.createVectorStore(
        fileIds = Seq(fileInfo.id),
        name = Some("CUSTOMER RELATIONSHIP AGREEMENT")
      )

      assistant <- service.createAssistant(
        model = Models.openai.gpt_4o,
        name = Some("Customer Relationship Assistant"),
        description = Some(
          "You are a trustworthy and reliable assistant that helps businesses with their customer relationship agreements."
        ),
        instructions = Some(
          "Please assist with customer relationship agreements based on the provided document."
        ),
        tools = Seq(FileSearchTool()),
        toolResources = Some(
          AssistantToolResource(
            AssistantToolResource.FileSearchResources(
              vectorStoreIds = Seq(vectorStore.id)
            )
          )
        )
      )

      run <- service.createThreadAndRun(
        assistantId = assistant.id,
        thread = None,
        stream = false
      )

      runNew <- pollUntilDone((run: Run) => run.isFinished) {
        service
          .retrieveRun(run.thread_id, run.id)
          .map(
            _.getOrElse(throw new IllegalStateException(s"Run with id ${run.id} not found."))
          )
      }

      // get the messages
      threadMessages <- service.listThreadMessages(runNew.thread_id)

    } yield {
      println(s"File created: ${fileInfo.id}")
      println(s"Vector store created: ${vectorStore.id}")
      println(s"Assistant created: ${assistant.id}")
      println(s"Thread created: ${run.thread_id}")
      println(s"Run created: ${run.id}")
      threadMessages.foreach(println)
    }
  }

}
