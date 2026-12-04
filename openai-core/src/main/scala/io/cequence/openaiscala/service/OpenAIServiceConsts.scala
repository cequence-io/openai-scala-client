package io.cequence.openaiscala.service

import io.cequence.openaiscala.domain.Models
import io.cequence.openaiscala.domain.settings._
import io.cequence.openaiscala.domain.responsesapi.{
  CreateModelResponseSettings,
  GetInputTokensCountSettings
}

/**
 * Constants of [[OpenAIService]], mostly defaults
 */
trait OpenAIServiceConsts {

  protected val defaultCoreUrl = "https://api.openai.com/v1/"

  // Amazon Bedrock. The base URLs live on `BedrockEndpoint` itself so that callers building a
  // service by hand can reuse them; the auth env var lives on `BedrockAuth`.
  protected val bedrockRegionEnvKey = "AWS_BEDROCK_REGION"

  object DefaultSettings {

    val CreateJsonCompletion = CreateCompletionSettings(
      model = Models.openai.gpt_4_1,
      temperature = Some(0.0),
      max_tokens = Some(4000)
    )

    // OpenAI's last completions models shut down on 2026-09-28 - there is no OpenAI successor, pass
    // the model of your OpenAI-compatible server (vLLM, Ollama, ...) explicitly
    val CreateCompletion = CreateCompletionSettings(
      model = "gpt-3.5-turbo-instruct",
      temperature = Some(0.7),
      max_tokens = Some(4000)
    )

    val CreateRun = CreateRunSettings(
      model = Some(Models.openai.gpt_4o_mini),
      maxPromptTokens = Some(4000)
    )

    val CreateThreadAndRun = CreateThreadAndRunSettings(
      model = Some(Models.openai.gpt_5_4_mini)
    )

    val CreateChatCompletion = CreateChatCompletionSettings(
      model = Models.openai.gpt_5_4_mini,
      max_tokens = Some(4000)
    )

    val CreateChatWebSearchCompletion = CreateChatCompletionSettings(
      model = Models.openai.gpt_5_search_api,
      max_tokens = Some(4000)
    )

    val CreateChatFunCompletion = CreateChatCompletionSettings(
      model = Models.openai.gpt_5_4_mini,
      max_tokens = Some(4000)
    )

    val CreateChatToolCompletion = CreateChatCompletionSettings(
      model = Models.openai.gpt_5_4_mini,
      max_tokens = Some(4000)
    )

    @deprecated(
      "The /v1/edits endpoint and its models are gone - use createChatCompletion",
      "1.4.0"
    )
    val CreateEdit = CreateEditSettings(
      model = "text-davinci-edit-001",
      temperature = Some(0.7)
    )

    // the API no longer defaults the model (dall-e-2/3 are shut down) - otherwise keep OpenAI's defaults
    val CreateImage = CreateImageSettings(model = Some(Models.openai.gpt_image_2_6_sunburst))

    val CreateImageEdit =
      CreateImageEditSettings(model = Some(Models.openai.gpt_image_2_6_sunburst))

    @deprecated(
      "The /v1/images/variations endpoint is gone - use createImageEdit with a gpt-image model",
      "1.4.0"
    )
    val CreateImageVariation = CreateImageEditSettings()

    val CreateEmbeddings = CreateEmbeddingsSettings(
      model = Models.openai.text_embedding_ada_002
    )

    // gpt-4o-mini-tts / tts-1 / tts-1-hd shut down on 2027-01-06 (OpenAI's successor is a Realtime
    // model, not a speech-endpoint one); the 1106 snapshot is not on the list - live 2026-12-03 it
    // refuses the ballad / verse voices (a 400), ignores `instructions` and answers sse with audio
    val CreateSpeech = CreateSpeechSettings(
      model = Models.openai.tts_1_1106,
      voice = VoiceType.shimmer
    )

    val CreateTranscription = CreateTranscriptionSettings(
      model = Models.openai.gpt_transcribe,
      language = Some("en")
    )

    @deprecated(
      "whisper-1, the only translations model, is scheduled for shutdown on 2027-02-26",
      "1.4.0"
    )
    val CreateTranslation = CreateTranslationSettings(
      model = "whisper-1"
    )

    // OpenAI is winding fine-tuning down: no new training jobs after 2026-12-15, and every base model
    // that takes one (gpt-4o, gpt-4.1, gpt-4.1-mini snapshots) shuts down on 2027-01-14 - no successor
    val CreateFineTune = CreateFineTuneSettings(
      model = Models.openai.gpt_4o_2024_08_06
    )

    val CreateModeration = CreateModerationSettings()

    val CreateModelResponse = CreateModelResponseSettings(
      model = Models.openai.gpt_5_4_mini
    )

    val CreateModelResponseInputTokensCount = GetInputTokensCountSettings(
      model = Some(Models.openai.gpt_5_4_mini)
    )
  }
}
