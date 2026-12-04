package io.cequence.openaiscala.examples

import io.cequence.openaiscala.domain.Models
import io.cequence.openaiscala.domain.settings.{
  CreateTranslationSettings,
  TranscriptResponseFormatType
}

import scala.concurrent.Future

// translates to English
object CreateAudioTranslation extends Example {

  private val audioFile: String = Option(
    getClass.getClassLoader.getResource("wolfgang.mp3")
  ).map(_.getFile).getOrElse(throw new RuntimeException("Audio file not found"))

  override protected def run: Future[Unit] =
    service
      .createAudioTranslation(
        file = new java.io.File(audioFile),
        prompt = Some("Translate to English"),
        settings = CreateTranslationSettings(
          model = Models.openai.whisper_1,
          temperature = Some(1),
          response_format = Some(TranscriptResponseFormatType.text)
        )
      )
      .map(response => println(response.text))
}
