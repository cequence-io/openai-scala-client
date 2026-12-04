package io.cequence.openaiscala.examples

import io.cequence.openaiscala.domain.Models
import scala.concurrent.Future

object RetrieveModel extends Example {

  override protected def run: Future[Unit] =
    service.retrieveModel(Models.openai.gpt_5_4_mini).map(println)
}
