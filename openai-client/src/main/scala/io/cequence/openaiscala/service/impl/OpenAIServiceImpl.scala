package io.cequence.openaiscala.service.impl

import io.cequence.wsclient.stream.AsyncCall

import io.cequence.wsclient.stream.{AsyncStream, Bytes}
import io.cequence.openaiscala.domain.settings.ToolApprovalSettingsOps
import io.cequence.openaiscala.JsonFormats._
import io.cequence.openaiscala.OpenAIScalaClientException
import io.cequence.openaiscala.domain.Batch.BatchRow.buildBatchRows
import io.cequence.openaiscala.domain.Batch._
import io.cequence.openaiscala.domain._
import io.cequence.openaiscala.domain.response._
import io.cequence.openaiscala.domain.settings._
import io.cequence.openaiscala.service.adapter.OpenAIResponsesChatCompletionService
import io.cequence.openaiscala.service.{
  HandleOpenAIErrorCodes,
  OpenAIChatCompletionService,
  OpenAIService,
  PathSegment
}
import io.cequence.wsclient.JsonUtil.JsonOps
import io.cequence.wsclient.ResponseImplicits._
import io.cequence.wsclient.domain.RichResponse
import play.api.libs.json.{JsObject, JsValue, Json, Reads}

import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import scala.concurrent.{blocking, Future}
import scala.util.Try

/**
 * Private impl. of [[OpenAIService]].
 *
 * @since Jan
 *   2023
 */
private[service] trait OpenAIServiceImpl
    extends OpenAICoreServiceImpl
    with OpenAIResponseServiceImpl
    with OpenAIAgentsServiceImpl
    with OpenAIDecisionsServiceImpl
    with OpenAIGraderServiceImpl
    with OpenAIService
    with HandleOpenAIErrorCodes { // TODO: should HandleOpenAIErrorCodes be here?

  // this service serves the Responses API too, so tool completions the chat completions API
  // cannot carry go through it (see OpenAIChatCompletionServiceImpl.createChatToolCompletion)
  override protected lazy val responsesBackedChatCompletion
    : Option[OpenAIChatCompletionService] =
    Some(OpenAIResponsesChatCompletionService(this)(ec))

  override def retrieveModel(
    modelId: String
  ): Future[Option[ModelInfo]] =
    retrieveModelCall(modelId).toFuture

  override def retrieveModelCall(
    modelId: String
  ): AsyncCall[Option[ModelInfo]] =
    AsyncCall.defer {
      execGETRichCall(
        EndPoint.models,
        Some(PathSegment(modelId))
      ).map { response =>
        handleNotFoundAndError(response).map(_.asSafeJson[ModelInfo])
      }
    }

  override def createChatFunCompletion(
    messages: Seq[BaseMessage],
    functions: Seq[ChatCompletionTool],
    responseFunctionName: Option[String],
    settings: CreateChatCompletionSettings
  ): Future[ChatFunCompletionResponse] =
    createChatFunCompletionCall(messages, functions, responseFunctionName, settings).toFuture

  override def createChatFunCompletionCall(
    messages: Seq[BaseMessage],
    functions: Seq[ChatCompletionTool],
    responseFunctionName: Option[String],
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatFunCompletionResponse] =
    AsyncCall.defer {
      ToolApprovalSettingsOps.refusingDecisionsCall(
        settings,
        "createChatFunCompletion (chat completions API)"
      ) {
        val coreParams =
          createBodyParamsForChatCompletion(messages, settings, stream = false)

        // the legacy `functions` parameter takes the function objects themselves - not the tools'
        // `{"type": "function", "function": ...}` wrapper, which the API rejects with a 400
        // ("Missing required parameter: 'functions[0].name'", live 2026-09-30)
        val functionsJson = functions.map {
          case function: AssistantTool.FunctionTool => Json.toJson(function)
          case other =>
            throw new OpenAIScalaClientException(
              s"createChatFunCompletion takes function tools only, not ${other.getClass.getSimpleName}."
            )
        }

        val extraParams = jsonBodyParams(
          Param.functions -> Some(functionsJson),
          Param.function_call -> responseFunctionName.map(name =>
            Map("name" -> name)
          ) // otherwise "auto" is used by default (if functions are present)
        )

        execPOSTCall(
          EndPoint.chat_completions,
          bodyParams = coreParams ++ extraParams
        ).map(
          _.asSafeJson[ChatFunCompletionResponse]
        )
      }
    }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def createRun(
    threadId: String,
    assistantId: String,
    instructions: Option[String],
    additionalInstructions: Option[String],
    additionalMessages: Seq[BaseMessage],
    tools: Seq[AssistantTool],
    responseToolChoice: Option[ToolChoice] = None,
    settings: CreateRunSettings = DefaultSettings.CreateRun,
    stream: Boolean
  ): Future[Run] = PathSegment.inFuture {
    val coreParams = createBodyParamsForRun(settings, stream)

    val toolParam = toolParams(tools, responseToolChoice)

    val messageJsons = additionalMessages.map(Json.toJson(_)(messageWrites))

    val runParams = jsonBodyParams(
      Param.assistant_id -> Some(assistantId),
      Param.additional_instructions -> instructions,
      Param.additional_messages ->
        (if (messageJsons.nonEmpty) Some(messageJsons) else None)
    )

    execPOST(
      EndPoint.threads,
      Some(s"${PathSegment(threadId)}/runs"),
      bodyParams = coreParams ++ toolParam ++ runParams
    ).map(
      _.asSafeJson[Run]
    )
  }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def createThreadAndRun(
    assistantId: String,
    thread: Option[ThreadAndRun],
    instructions: Option[String],
    tools: Seq[AssistantTool],
    toolResources: Option[ThreadAndRunToolResource],
    toolChoice: Option[ToolChoice],
    settings: CreateThreadAndRunSettings,
    stream: Boolean
  ): Future[Run] = {
    val coreParams = createBodyParamsForThreadAndRun(settings, stream)
    val runParams = jsonBodyParams(
      Param.assistant_id -> Some(assistantId),
      Param.thread -> thread.map(Json.toJson(_)),
      Param.instructions -> Some(instructions),
      Param.tools -> Some(Json.toJson(tools)),
      Param.tool_resources -> toolResources.map(Json.toJson(_)),
      Param.tool_choice -> toolChoice.map(Json.toJson(_))
    )
    execPOST(
      EndPoint.threads_and_runs,
      bodyParams = coreParams ++ runParams
    ).map(
      _.asSafeJson[Run]
    )
  }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def modifyRun(
    threadId: String,
    runId: String,
    metadata: Map[String, String]
  ): Future[Run] =
    PathSegment.inFuture {
      execPOST(
        EndPoint.threads,
        Some(s"${PathSegment(threadId)}/runs/${PathSegment(runId)}"),
        bodyParams = jsonBodyParams(
          Param.metadata -> (
            if (metadata.nonEmpty)
              Some(metadata)
            else None
          )
        )
      ).map(
        _.asSafeJson[Run]
      )
    }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  def submitToolOutputs(
    threadId: String,
    runId: String,
    toolOutputs: Seq[AssistantToolOutput],
    stream: Boolean
  ): Future[Run] =
    PathSegment.inFuture {
      execPOST(
        EndPoint.threads,
        Some(s"${PathSegment(threadId)}/runs/${PathSegment(runId)}/submit_tool_outputs"),
        bodyParams = jsonBodyParams(
          Param.tool_outputs -> Some(
            toolOutputs.map(Json.toJson(_)(assistantToolOutputFormat))
          ),
          Param.stream -> Some(stream)
        )
      ).map(
        _.asSafeJson[Run]
      )
    }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def cancelRun(
    threadId: String,
    runId: String
  ): Future[Run] = PathSegment.inFuture {
    execPOST(
      EndPoint.threads,
      Some(s"${PathSegment(threadId)}/runs/${PathSegment(runId)}/cancel")
    ).map(
      _.asSafeJson[Run]
    )

  }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def retrieveRun(
    threadId: String,
    runId: String
  ): Future[Option[Run]] =
    PathSegment.inFuture {
      execGETRich(
        EndPoint.threads,
        Some(s"${PathSegment(threadId)}/runs/${PathSegment(runId)}")
      ).map { response =>
        handleNotFoundAndError(response).map(_.asSafeJson[Run])
      }
    }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def listRuns(
    threadId: String,
    pagination: Pagination,
    order: Option[SortOrder] = None
  ): Future[Seq[Run]] =
    PathSegment.inFuture {
      execGET(
        EndPoint.threads,
        Some(s"${PathSegment(threadId)}/runs"),
        params = paginationParams(pagination) :+ Param.order -> order
      ).map { response =>
        readAttribute(response.json, "data").asSafeArray[Run]
      }
    }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def retrieveRunStep(
    threadID: String,
    runId: String,
    stepId: String
  ): Future[Option[RunStep]] =
    PathSegment.inFuture {
      execGETRich(
        EndPoint.threads,
        Some(
          s"${PathSegment(threadID)}/runs/${PathSegment(runId)}/steps/${PathSegment(stepId)}"
        )
      ).map { response =>
        handleNotFoundAndError(response).map(_.asSafeJson[RunStep])
      }
    }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def listRunSteps(
    threadId: String,
    runId: String,
    pagination: Pagination,
    order: Option[SortOrder]
  ): Future[Seq[RunStep]] =
    PathSegment.inFuture {
      execGET(
        EndPoint.threads,
        Some(s"${PathSegment(threadId)}/runs/${PathSegment(runId)}/steps"),
        params = paginationParams(pagination) :+ Param.order -> order
      ).map { response =>
        readAttribute(response.json, "data").asSafeArray[RunStep]
      }
    }

  private def toolParams(
    tools: Seq[AssistantTool],
    maybeResponseToolChoice: Option[ToolChoice]
  ): Seq[(Param, Option[JsValue])] = {
    val extraParams = jsonBodyParams(
      Param.tools -> Some(tools.map(Json.toJson(_))),
      Param.tool_choice -> maybeResponseToolChoice.map(Json.toJson(_))
    )

    extraParams
  }

  override def createChatWebSearchCompletion(
    messages: Seq[BaseMessage],
    searchOptions: WebSearchOptions,
    settings: CreateChatCompletionSettings
  ): Future[ChatWebSearchCompletionResponse] =
    createChatWebSearchCompletionCall(messages, searchOptions, settings).toFuture

  override def createChatWebSearchCompletionCall(
    messages: Seq[BaseMessage],
    searchOptions: WebSearchOptions,
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatWebSearchCompletionResponse] =
    AsyncCall.defer {
      ToolApprovalSettingsOps.refusingDecisionsCall(
        settings,
        "createChatWebSearchCompletion (chat completions API)"
      ) {
        val coreParams =
          createBodyParamsForChatCompletion(messages, settings, stream = false)

        val searchParams = Json.toJson(searchOptions)

        execPOSTCall(
          EndPoint.chat_completions,
          bodyParams = coreParams ++ Seq(Param.web_search_options -> Some(searchParams))
        ).map(
          _.asSafeJson[ChatWebSearchCompletionResponse]
        )
      }
    }

  @deprecated(
    "The /v1/edits endpoint and its models are gone - use createChatCompletion",
    "1.4.0"
  )
  override def createEdit(
    input: String,
    instruction: String,
    settings: CreateEditSettings
  ): Future[TextEditResponse] =
    execPOST(
      EndPoint.edits,
      bodyParams = jsonBodyParams(
        Param.model -> Some(settings.model),
        Param.input -> Some(input),
        Param.instruction -> Some(instruction),
        Param.n -> settings.n,
        Param.temperature -> settings.temperature,
        Param.top_p -> settings.top_p
      )
    ).map(
      _.asSafeJson[TextEditResponse]
    )

  override def createImage(
    prompt: String,
    settings: CreateImageSettings
  ): Future[ImageInfo] =
    createImageCall(prompt, settings).toFuture

  override def createImageCall(
    prompt: String,
    settings: CreateImageSettings
  ): AsyncCall[ImageInfo] =
    AsyncCall.defer {
      execPOSTCall(
        EndPoint.images_generations,
        bodyParams = jsonBodyParams(
          Param.model -> settings.model,
          Param.prompt -> Some(prompt),
          Param.n -> settings.n,
          Param.size -> settings.size.map(_.toString),
          Param.response_format -> settings.response_format.map(_.toString),
          Param.quality -> settings.quality.map(_.toString),
          Param.style -> settings.style.map(_.toString),
          Param.user -> settings.user
        )
      ).map(
        _.asSafeJson[ImageInfo]
      )
    }

  override def createImageEdit(
    prompt: String,
    image: File,
    mask: Option[File] = None,
    settings: CreateImageEditSettings
  ): Future[ImageInfo] =
    createImageEditCall(prompt, image, mask, settings).toFuture

  override def createImageEditCall(
    prompt: String,
    image: File,
    mask: Option[File],
    settings: CreateImageEditSettings
  ): AsyncCall[ImageInfo] =
    AsyncCall.defer {
      execPOSTMultipartCall(
        EndPoint.images_edits,
        fileParams = Seq((Param.image, image, None)) ++ mask.map((Param.mask, _, None)),
        bodyParams = Seq(
          Param.model -> settings.model,
          Param.prompt -> Some(prompt),
          Param.n -> settings.n,
          Param.size -> settings.size.map(_.toString),
          Param.response_format -> settings.response_format.map(_.toString),
          Param.user -> settings.user
        )
      ).map(
        _.asSafeJson[ImageInfo]
      )
    }

  @deprecated(
    "The /v1/images/variations endpoint is gone (dall-e-2, its only model, was shut down) - use createImageEdit with a gpt-image model",
    "1.4.0"
  )
  override def createImageVariation(
    image: File,
    settings: CreateImageEditSettings
  ): Future[ImageInfo] =
    execPOSTMultipart(
      EndPoint.images_variations,
      fileParams = Seq((Param.image, image, None)),
      bodyParams = Seq(
        Param.model -> settings.model,
        Param.n -> settings.n,
        Param.size -> settings.size.map(_.toString),
        Param.response_format -> settings.response_format.map(_.toString),
        Param.user -> settings.user
      )
    ).map(
      _.asSafeJson[ImageInfo]
    )

  def createAudioSpeech(
    input: String,
    settings: CreateSpeechSettings = DefaultSettings.CreateSpeech
  ): Future[AsyncStream[Bytes]] =
    createAudioSpeechCall(input, settings).toFuture

  override def createAudioSpeechCall(
    input: String,
    settings: CreateSpeechSettings
  ): AsyncCall[AsyncStream[Bytes]] =
    AsyncCall.defer {
      streamDownloadExistingCall(
        EndPoint.audio_speech,
        "POST",
        bodyParams = jsonBodyParams(
          Param.input -> Some(input),
          Param.model -> Some(settings.model),
          Param.voice -> Some(settings.voice.toString),
          Param.instructions -> settings.instructions,
          Param.speed -> settings.speed,
          Param.response_format -> settings.response_format.map(_.toString),
          Param.stream_format -> settings.stream_format.map(_.toString)
        )
      )
    }

  override def createAudioTranscription(
    file: File,
    prompt: Option[String],
    settings: CreateTranscriptionSettings
  ): Future[TranscriptResponse] =
    createAudioTranscriptionCall(file, prompt, settings).toFuture

  override def createAudioTranscriptionCall(
    file: File,
    prompt: Option[String],
    settings: CreateTranscriptionSettings
  ): AsyncCall[TranscriptResponse] =
    AsyncCall.defer {
      execPOSTMultipartRichCall(
        EndPoint.audio_transcriptions,
        fileParams = Seq((Param.file, file, None)),
        bodyParams = Seq(
          Param.prompt -> prompt,
          Param.model -> Some(settings.model),
          Param.response_format -> settings.response_format.map(_.toString),
          Param.temperature -> settings.temperature,
          Param.language -> settings.language
        )
      ).map(
        processAudioTranscriptResponse(settings.response_format)
      )
    }

  @deprecated(
    "whisper-1, the only model serving /v1/audio/translations, is scheduled for shutdown by OpenAI on 2027-02-26 - transcribe with gpt-transcribe and translate with a chat model",
    "1.4.0"
  )
  override def createAudioTranslation(
    file: File,
    prompt: Option[String],
    settings: CreateTranslationSettings
  ): Future[TranscriptResponse] =
    createAudioTranslationCall(file, prompt, settings).toFuture

  override def createAudioTranslationCall(
    file: File,
    prompt: Option[String],
    settings: CreateTranslationSettings
  ): AsyncCall[TranscriptResponse] =
    AsyncCall.defer {
      execPOSTMultipartRichCall(
        EndPoint.audio_translations,
        fileParams = Seq((Param.file, file, None)),
        bodyParams = Seq(
          Param.prompt -> prompt,
          Param.model -> Some(settings.model),
          Param.response_format -> settings.response_format.map(_.toString),
          Param.temperature -> settings.temperature
        )
      ).map(processAudioTranscriptResponse(settings.response_format))
    }

  private def processAudioTranscriptResponse(
    responseFormat: Option[TranscriptResponseFormatType]
  )(
    richResponse: RichResponse
  ) = {
    val stringResponse = getResponseOrError(richResponse).string

    def textFromJsonString(json: JsValue) = readAttribute(json, "text").asSafe[String]

    val FormatType = TranscriptResponseFormatType

    responseFormat.getOrElse(FormatType.json) match {
      case FormatType.json =>
        val json = Json.parse(stringResponse)
        TranscriptResponse(textFromJsonString(json))

      case FormatType.verbose_json =>
        val json = Json.parse(stringResponse)
        TranscriptResponse(
          text = textFromJsonString(json),
          verboseJson = Some(Json.prettyPrint(json))
        )

      case FormatType.text | FormatType.srt | FormatType.vtt =>
        TranscriptResponse(stringResponse)
    }
  }

  override def listFiles: Future[Seq[FileInfo]] =
    listFilesCall.toFuture

  override def listFilesCall: AsyncCall[Seq[FileInfo]] =
    AsyncCall.defer {
      execGETCall(EndPoint.files).map { response =>
        readAttribute(response.json, "data").asSafeArray[FileInfo]
      }
    }

  override def uploadFile(
    file: File,
    displayFileName: Option[String],
    purpose: FileUploadPurpose
  ): Future[FileInfo] =
    uploadFileCall(file, displayFileName, purpose).toFuture

  override def uploadFileCall(
    file: File,
    displayFileName: Option[String],
    purpose: FileUploadPurpose
  ): AsyncCall[FileInfo] =
    AsyncCall.defer {
      execPOSTMultipartCall(
        EndPoint.files,
        fileParams = Seq((Param.file, file, displayFileName)),
        bodyParams = Seq(Param.purpose -> Some(purpose))
      ).map(
        _.asSafeJson[FileInfo]
      )
    }

  override def uploadBatchFile(
    file: File,
    displayFileName: Option[String]
  ): Future[FileInfo] =
    uploadBatchFileCall(file, displayFileName).toFuture

  override def uploadBatchFileCall(
    file: File,
    displayFileName: Option[String]
  ): AsyncCall[FileInfo] =
    AsyncCall.defer {
      uploadFileCall(file, displayFileName, FileUploadPurpose.batch)
    }

  override def buildAndUploadBatchFile(
    model: String,
    requests: Seq[BatchRowBase],
    displayFileName: Option[String]
  ): Future[FileInfo] =
    buildAndUploadBatchFileCall(model, requests, displayFileName).toFuture

  override def buildAndUploadBatchFileCall(
    model: String,
    requests: Seq[BatchRowBase],
    displayFileName: Option[String]
  ): AsyncCall[FileInfo] =
    AsyncCall.defer {
      val fileContent = buildBatchRows(model, requests)
      val json = Json.toJson(fileContent).toString()
      val tempPath = blocking {
        val path = Files.createTempFile("openai-batch-", ".jsonl")
        Files.write(path, json.getBytes(StandardCharsets.UTF_8))
      }

      // the temp file goes once the run ends, whatever its outcome (a cancelled run too)
      uploadBatchFileCall(tempPath.toFile, displayFileName).onTerminate(_ =>
        Try(Files.deleteIfExists(tempPath))
      )
    }

  override def buildBatchFileContent(
    model: String,
    requests: Seq[BatchRowBase]
  ): Future[Seq[BatchRow]] =
    buildBatchFileContentCall(model, requests).toFuture

  override def buildBatchFileContentCall(
    model: String,
    requests: Seq[BatchRowBase]
  ): AsyncCall[Seq[BatchRow]] =
    AsyncCall.defer {
      AsyncCall.successful(buildBatchRows(model, requests))
    }

  // TODO: Azure returns http code 204
  override def deleteFile(
    fileId: String
  ): Future[DeleteResponse] =
    deleteFileCall(fileId).toFuture

  override def deleteFileCall(
    fileId: String
  ): AsyncCall[DeleteResponse] =
    AsyncCall.defer {
      execDELETERichCall(
        EndPoint.files,
        endPointParam = Some(PathSegment(fileId))
      ).map(handleDeleteEndpointResponse)
    }

  override def retrieveFile(
    fileId: String
  ): Future[Option[FileInfo]] =
    retrieveFileCall(fileId).toFuture

  override def retrieveFileCall(
    fileId: String
  ): AsyncCall[Option[FileInfo]] =
    AsyncCall.defer {
      execGETRichCall(
        EndPoint.files,
        endPointParam = Some(PathSegment(fileId))
      ).map { response =>
        handleNotFoundAndError(response).map(_.asSafeJson[FileInfo])
      }
    }

  // because the output type here is string we need to do bit of a manual request building and calling
  override def retrieveFileContent(
    fileId: String
  ): Future[Option[String]] =
    retrieveFileContentCall(fileId).toFuture

  override def retrieveFileContentCall(
    fileId: String
  ): AsyncCall[Option[String]] =
    AsyncCall.defer {
      execGETRichCall(
        endPoint = EndPoint.files,
        endPointParam = Some(s"${PathSegment(fileId)}/content")
      ).map(response => handleNotFoundAndError(response).map(_.string))
    }

  override def retrieveFileContentAsSource(
    fileId: String
  ): Future[Option[AsyncStream[Bytes]]] =
    retrieveFileContentAsSourceCall(fileId).toFuture

  override def retrieveFileContentAsSourceCall(
    fileId: String
  ): AsyncCall[Option[AsyncStream[Bytes]]] =
    AsyncCall.defer {
      streamDownloadCall(
        EndPoint.files,
        "GET",
        endPointParam = Some(s"${PathSegment(fileId)}/content")
      )
    }

  override def createVectorStore(
    fileIds: Seq[String],
    name: Option[String],
    metadata: Map[String, Any]
  ): Future[VectorStore] =
    createVectorStoreCall(fileIds, name, metadata).toFuture

  override def createVectorStoreCall(
    fileIds: Seq[String],
    name: Option[String],
    metadata: Map[String, Any]
  ): AsyncCall[VectorStore] =
    AsyncCall.defer {
      execPOSTCall(
        EndPoint.vector_stores,
        bodyParams = jsonBodyParams(
          Param.file_ids -> (if (fileIds.nonEmpty) Some(fileIds) else None),
          Param.name -> name,
          Param.metadata -> (if (metadata.nonEmpty) Some(metadata) else None)
        )
      ).map(
        _.asSafeJson[VectorStore]
      )
    }

  override def modifyVectorStore(
    vectorStoreId: String,
    name: Option[String] = None,
    metadata: Map[String, Any]
  ): Future[VectorStore] =
    modifyVectorStoreCall(vectorStoreId, name, metadata).toFuture

  override def modifyVectorStoreCall(
    vectorStoreId: String,
    name: Option[String],
    metadata: Map[String, Any]
  ): AsyncCall[VectorStore] =
    AsyncCall.defer {
      execPOSTCall(
        EndPoint.vector_stores,
        endPointParam = Some(PathSegment(vectorStoreId)),
        bodyParams = jsonBodyParams(
          Param.name -> name,
          Param.metadata -> (if (metadata.nonEmpty) Some(metadata) else None)
        )
      ).map(
        _.asSafeJson[VectorStore]
      )
    }

  override def listVectorStores(
    pagination: Pagination,
    order: Option[SortOrder]
  ): Future[Seq[VectorStore]] =
    listVectorStoresCall(pagination, order).toFuture

  override def listVectorStoresCall(
    pagination: Pagination,
    order: Option[SortOrder]
  ): AsyncCall[Seq[VectorStore]] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.vector_stores,
        params = paginationParams(pagination) :+ Param.order -> order
      ).map { response =>
        readAttribute(response.json, "data").asSafeArray[VectorStore]
      }
    }

  override def retrieveVectorStore(
    vectorStoreId: String
  ): Future[Option[VectorStore]] =
    retrieveVectorStoreCall(vectorStoreId).toFuture

  override def retrieveVectorStoreCall(
    vectorStoreId: String
  ): AsyncCall[Option[VectorStore]] =
    AsyncCall.defer {
      execGETRichCall(
        EndPoint.vector_stores,
        endPointParam = Some(PathSegment(vectorStoreId))
      ).map { response =>
        handleNotFoundAndError(response).map(_.asSafeJson[VectorStore])
      }
    }

  override def deleteVectorStore(
    vectorStoreId: String
  ): Future[DeleteResponse] =
    deleteVectorStoreCall(vectorStoreId).toFuture

  override def deleteVectorStoreCall(
    vectorStoreId: String
  ): AsyncCall[DeleteResponse] =
    AsyncCall.defer {
      execDELETERichCall(
        EndPoint.vector_stores,
        endPointParam = Some(PathSegment(vectorStoreId))
      ).map(handleDeleteEndpointResponse)
    }

  override def createVectorStoreFile(
    vectorStoreId: String,
    fileId: String,
    chunkingStrategy: ChunkingStrategy = ChunkingStrategy.AutoChunkingStrategy
  ): Future[VectorStoreFile] =
    createVectorStoreFileCall(vectorStoreId, fileId, chunkingStrategy).toFuture

  override def createVectorStoreFileCall(
    vectorStoreId: String,
    fileId: String,
    chunkingStrategy: ChunkingStrategy
  ): AsyncCall[VectorStoreFile] =
    AsyncCall.defer {
      execPOSTCall(
        EndPoint.vector_stores,
        endPointParam = Some(s"${PathSegment(vectorStoreId)}/files"),
        bodyParams = jsonBodyParams(
          Param.file_id -> Some(fileId),
          Param.chunking_strategy -> Some(Json.toJson(chunkingStrategy))
        )
      ).map(
        _.asSafeJson[VectorStoreFile]
      )
    }

  override def listVectorStoreFiles(
    vectorStoreId: String,
    pagination: Pagination = Pagination.default,
    order: Option[SortOrder] = None,
    filter: Option[VectorStoreFileStatus] = None
  ): Future[Seq[VectorStoreFile]] =
    listVectorStoreFilesCall(vectorStoreId, pagination, order, filter).toFuture

  override def listVectorStoreFilesCall(
    vectorStoreId: String,
    pagination: Pagination,
    order: Option[SortOrder],
    filter: Option[VectorStoreFileStatus]
  ): AsyncCall[Seq[VectorStoreFile]] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.vector_stores,
        endPointParam = Some(s"${PathSegment(vectorStoreId)}/files"),
        params = paginationParams(pagination) :+
          Param.order -> order :+
          Param.filter -> filter
      ).map { response =>
        readAttribute(response.json, "data").asSafeArray[VectorStoreFile]
      }
    }

  def retrieveVectorStoreFile(
    vectorStoreId: String,
    fileId: FileId
  ): Future[VectorStoreFile] =
    retrieveVectorStoreFileCall(vectorStoreId, fileId).toFuture

  override def retrieveVectorStoreFileCall(
    vectorStoreId: String,
    fileId: FileId
  ): AsyncCall[VectorStoreFile] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.vector_stores,
        endPointParam =
          Some(s"${PathSegment(vectorStoreId)}/files/${PathSegment(fileId.file_id)}")
      ).map(
        _.asSafeJson[VectorStoreFile]
      )
    }

  override def deleteVectorStoreFile(
    vectorStoreId: String,
    fileId: String
  ): Future[DeleteResponse] =
    deleteVectorStoreFileCall(vectorStoreId, fileId).toFuture

  override def deleteVectorStoreFileCall(
    vectorStoreId: String,
    fileId: String
  ): AsyncCall[DeleteResponse] =
    AsyncCall.defer {
      execDELETERichCall(
        EndPoint.vector_stores,
        endPointParam = Some(s"${PathSegment(vectorStoreId)}/files/${PathSegment(fileId)}")
      ).map(handleDeleteEndpointResponse)
    }

  override def createFineTune(
    training_file: String,
    validation_file: Option[String] = None,
    settings: CreateFineTuneSettings
  ): Future[FineTuneJob] =
    createFineTuneCall(training_file, validation_file, settings).toFuture

  override def createFineTuneCall(
    training_file: String,
    validation_file: Option[String],
    settings: CreateFineTuneSettings
  ): AsyncCall[FineTuneJob] =
    AsyncCall.defer {
      execPOSTCall(
        EndPoint.fine_tunes,
        bodyParams = jsonBodyParams(
          Param.training_file -> Some(training_file),
          Param.validation_file -> validation_file,
          Param.model -> Some(settings.model),
          Param.suffix -> settings.suffix,
          Param.hyperparameters -> {
            if (
              Seq(settings.batch_size, settings.learning_rate_multiplier, settings.n_epochs)
                .exists(_.isDefined)
            ) {
              // all three params have "auto" as default value which we pass explicitly if not defined
              Some(
                Map(
                  Param.batch_size.toString -> settings.batch_size.getOrElse("auto"),
                  Param.learning_rate_multiplier.toString -> settings.learning_rate_multiplier
                    .getOrElse("auto"),
                  Param.n_epochs.toString -> settings.n_epochs.getOrElse("auto")
                )
              )
            } else
              None
          },
          Param.integrations -> (if (settings.integrations.nonEmpty)
                                   Some(settings.integrations)
                                 else None),
          Param.seed -> settings.seed
        )
      ).map(
        _.asSafeJson[FineTuneJob]
      )
    }

  override def listFineTunes(
    after: Option[String] = None,
    limit: Option[Int] = None
  ): Future[Seq[FineTuneJob]] =
    listFineTunesCall(after, limit).toFuture

  override def listFineTunesCall(
    after: Option[String],
    limit: Option[Int]
  ): AsyncCall[Seq[FineTuneJob]] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.fine_tunes,
        params = Seq(
          Param.after -> after,
          Param.limit -> limit
        )
      ).map { response =>
        readAttribute(response.json, "data").asSafeArray[FineTuneJob]
      }
    }

  override def retrieveFineTune(
    fineTuneId: String
  ): Future[Option[FineTuneJob]] =
    retrieveFineTuneCall(fineTuneId).toFuture

  override def retrieveFineTuneCall(
    fineTuneId: String
  ): AsyncCall[Option[FineTuneJob]] =
    AsyncCall.defer {
      execGETRichCall(
        EndPoint.fine_tunes,
        endPointParam = Some(PathSegment(fineTuneId))
      ).map(response => handleNotFoundAndError(response).map(_.asSafeJson[FineTuneJob]))
    }

  override def cancelFineTune(
    fineTuneId: String
  ): Future[Option[FineTuneJob]] =
    cancelFineTuneCall(fineTuneId).toFuture

  override def cancelFineTuneCall(
    fineTuneId: String
  ): AsyncCall[Option[FineTuneJob]] =
    AsyncCall.defer {
      execPOSTRichCall(
        EndPoint.fine_tunes,
        endPointParam = Some(s"${PathSegment(fineTuneId)}/cancel")
      ).map(response => handleNotFoundAndError(response).map(_.asSafeJson[FineTuneJob]))
    }

  override def listFineTuneEvents(
    fineTuneId: String,
    after: Option[String] = None,
    limit: Option[Int] = None
  ): Future[Option[Seq[FineTuneEvent]]] =
    listFineTuneEventsCall(fineTuneId, after, limit).toFuture

  override def listFineTuneEventsCall(
    fineTuneId: String,
    after: Option[String],
    limit: Option[Int]
  ): AsyncCall[Option[Seq[FineTuneEvent]]] =
    AsyncCall.defer {
      execGETRichCall(
        EndPoint.fine_tunes,
        endPointParam = Some(s"${PathSegment(fineTuneId)}/events"),
        params = Seq(
          Param.after -> after,
          Param.limit -> limit
        )
      ).map { richResponse =>
        handleNotFoundAndError(richResponse).map(response =>
          readAttribute(response.json, "data").asSafeArray[FineTuneEvent]
        )
      }
    }

  override def listFineTuneCheckpoints(
    fineTuneId: String,
    after: Option[String],
    limit: Option[Int]
  ): Future[Option[Seq[FineTuneCheckpoint]]] =
    listFineTuneCheckpointsCall(fineTuneId, after, limit).toFuture

  override def listFineTuneCheckpointsCall(
    fineTuneId: String,
    after: Option[String],
    limit: Option[Int]
  ): AsyncCall[Option[Seq[FineTuneCheckpoint]]] =
    AsyncCall.defer {
      execGETRichCall(
        EndPoint.fine_tunes,
        endPointParam = Some(s"${PathSegment(fineTuneId)}/checkpoints"),
        params = Seq(
          Param.after -> after,
          Param.limit -> limit
        )
      ).map { richResponse =>
        handleNotFoundAndError(richResponse).map(response =>
          readAttribute(response.json, "data").asSafeArray[FineTuneCheckpoint]
        )
      }
    }

  override def deleteFineTuneModel(
    modelId: String
  ): Future[DeleteResponse] =
    deleteFineTuneModelCall(modelId).toFuture

  override def deleteFineTuneModelCall(
    modelId: String
  ): AsyncCall[DeleteResponse] =
    AsyncCall.defer {
      execDELETERichCall(
        EndPoint.models,
        endPointParam = Some(PathSegment(modelId))
      ).map(handleDeleteEndpointResponse)
    }

  override def createModeration(
    input: String,
    settings: CreateModerationSettings
  ): Future[ModerationResponse] =
    createModerationCall(input, settings).toFuture

  override def createModerationCall(
    input: String,
    settings: CreateModerationSettings
  ): AsyncCall[ModerationResponse] =
    AsyncCall.defer {
      execPOSTCall(
        EndPoint.moderations,
        bodyParams = jsonBodyParams(
          Param.input -> Some(input),
          Param.model -> settings.model
        )
      ).map(
        _.asSafeJson[ModerationResponse]
      )
    }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def createThread(
    messages: Seq[ThreadMessage],
    toolResources: Seq[AssistantToolResource] = Nil,
    metadata: Map[String, String]
  ): Future[Thread] =
    execPOST(
      EndPoint.threads,
      bodyParams = jsonBodyParams(
        Param.messages -> (
          if (messages.nonEmpty)
            Some(messages.map(Json.toJson(_)(threadMessageFormat)))
          else None
        ),
        Param.metadata -> (if (metadata.nonEmpty) Some(metadata) else None),
        Param.tool_resources -> (if (toolResources.nonEmpty)
                                   Some(Json.toJson(toolResources.head))
                                 else None)
      )
    ).map(
      _.asSafeJson[Thread]
    )

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def retrieveThread(
    threadId: String
  ): Future[Option[Thread]] =
    PathSegment.inFuture {
      execGETRich(
        EndPoint.threads,
        Some(PathSegment(threadId))
      ).map { response =>
        handleNotFoundAndError(response).map(_.asSafeJson[Thread])
      }
    }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def modifyThread(
    threadId: String,
    metadata: Map[String, String]
  ): Future[Option[Thread]] =
    PathSegment.inFuture {
      execPOSTRich(
        EndPoint.threads,
        endPointParam = Some(PathSegment(threadId)),
        bodyParams = jsonBodyParams(
          Param.metadata -> (
            if (metadata.nonEmpty)
              Some(metadata)
            else None
          )
        )
      ).map { response =>
        handleNotFoundAndError(response).map(_.asSafeJson[Thread])
      }
    }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def deleteThread(
    threadId: String
  ): Future[DeleteResponse] =
    PathSegment.inFuture {
      execDELETERich(
        EndPoint.threads,
        endPointParam = Some(PathSegment(threadId))
      ).map(handleDeleteEndpointResponse)
    }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def createThreadMessage(
    threadId: String,
    content: String,
    role: ChatRole,
    attachments: Seq[Attachment] = Nil,
    metadata: Map[String, String] = Map()
  ): Future[ThreadFullMessage] =
    PathSegment.inFuture {
      execPOST(
        EndPoint.threads,
        endPointParam = Some(s"${PathSegment(threadId)}/messages"),
        bodyParams = jsonBodyParams(
          Param.role -> Some(role.toString),
          Param.content -> Some(content),
//        Param.attachments -> (
//          if (attachments.nonEmpty)
//            Some(Json.toJson(attachments))
//          else None
//        ),
          Param.metadata -> (
            if (metadata.nonEmpty)
              Some(metadata)
            else None
          )
        )
      ).map(
        _.asSafeJson[ThreadFullMessage]
      )
    }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def retrieveThreadMessage(
    threadId: String,
    messageId: String
  ): Future[Option[ThreadFullMessage]] =
    PathSegment.inFuture {
      execGETRich(
        EndPoint.threads,
        endPointParam = Some(s"${PathSegment(threadId)}/messages/${PathSegment(messageId)}")
      ).map { response =>
        handleNotFoundAndError(response).map(_.asSafeJson[ThreadFullMessage])
      }
    }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def modifyThreadMessage(
    threadId: String,
    messageId: String,
    metadata: Map[String, String]
  ): Future[Option[ThreadFullMessage]] =
    PathSegment.inFuture {
      execPOSTRich(
        EndPoint.threads,
        endPointParam = Some(s"${PathSegment(threadId)}/messages/${PathSegment(messageId)}"),
        bodyParams = jsonBodyParams(
          Param.metadata -> (
            if (metadata.nonEmpty)
              Some(metadata)
            else None
          )
        )
      ).map { response =>
        handleNotFoundAndError(response).map(_.asSafeJson[ThreadFullMessage])
      }
    }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def listThreadMessages(
    threadId: String,
    pagination: Pagination = Pagination.default,
    order: Option[SortOrder]
  ): Future[Seq[ThreadFullMessage]] =
    PathSegment.inFuture {
      execGET(
        EndPoint.threads,
        endPointParam = Some(s"${PathSegment(threadId)}/messages"),
        params = paginationParams(pagination) :+ Param.order -> order
      ).map { response =>
        readAttribute(response.json, "data").asSafeArray[ThreadFullMessage]
      }
    }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def deleteThreadMessage(
    threadId: String,
    messageId: String
  ): Future[DeleteResponse] =
    PathSegment.inFuture {
      execDELETERich(
        EndPoint.threads,
        endPointParam = Some(s"${PathSegment(threadId)}/messages/${PathSegment(messageId)}")
      ).map(handleDeleteEndpointResponse)
    }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def retrieveThreadMessageFile(
    threadId: String,
    messageId: String,
    fileId: String
  ): Future[Option[ThreadMessageFile]] =
    PathSegment.inFuture {
      execGETRich(
        EndPoint.threads,
        endPointParam = Some(
          s"${PathSegment(threadId)}/messages/${PathSegment(messageId)}/files/${PathSegment(fileId)}"
        )
      ).map { response =>
        handleNotFoundAndError(response).map(_.asSafeJson[ThreadMessageFile])
      }
    }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def listThreadMessageFiles(
    threadId: String,
    messageId: String,
    pagination: Pagination,
    order: Option[SortOrder]
  ): Future[Seq[ThreadMessageFile]] =
    PathSegment.inFuture {
      execGET(
        EndPoint.threads,
        endPointParam =
          Some(s"${PathSegment(threadId)}/messages/${PathSegment(messageId)}/files"),
        params = paginationParams(pagination) :+ Param.order -> order
      ).map { response =>
        readAttribute(response.json, "data").asSafeArray[ThreadMessageFile]
      }
    }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def createAssistant(
    model: String,
    name: Option[String],
    description: Option[String],
    instructions: Option[String],
    tools: Seq[AssistantTool],
    toolResources: Option[AssistantToolResource] = None,
    metadata: Map[String, String]
  ): Future[Assistant] = {
    toolResources.map(Json.toJson(_).as[JsObject]).foldLeft(Json.obj()) { case (acc, json) =>
      acc.deepMerge(json)
    }

    execPOST(
      EndPoint.assistants,
      bodyParams = jsonBodyParams(
        Param.model -> Some(model),
        Param.name -> Some(name),
        Param.description -> Some(description),
        Param.instructions -> Some(instructions),
        Param.tools -> Some(Json.toJson(tools)),
        Param.tool_resources -> toolResources.map(Json.toJson(_)),
        Param.metadata -> (if (metadata.nonEmpty) Some(metadata) else None)
      )
    ).map(
      _.asSafeJson[Assistant]
    )
  }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def listAssistants(
    pagination: Pagination = Pagination.default,
    order: Option[SortOrder]
  ): Future[Seq[Assistant]] = {
    execGET(
      EndPoint.assistants,
      params = paginationParams(pagination) :+ Param.order -> order
    ).map { response =>
      readAttribute(response.json, "data").asSafeArray[Assistant]
    }
  }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def retrieveAssistant(assistantId: String): Future[Option[Assistant]] =
    PathSegment.inFuture {
      execGETRich(
        EndPoint.assistants,
        Some(PathSegment(assistantId))
      ).map { response =>
        handleNotFoundAndError(response).map(_.asSafeJson[Assistant])
      }
    }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def modifyAssistant(
    assistantId: String,
    model: Option[String],
    name: Option[String],
    description: Option[String],
    instructions: Option[String],
    tools: Seq[AssistantTool],
    fileIds: Seq[String],
    metadata: Map[String, String]
  ): Future[Option[Assistant]] =
    PathSegment.inFuture {
      execPOSTRich(
        EndPoint.assistants,
        endPointParam = Some(PathSegment(assistantId)),
        bodyParams = jsonBodyParams(
          Param.model -> model,
          Param.name -> name,
          Param.description -> description,
          Param.instructions -> instructions,
          Param.tools -> Some(Json.toJson(tools)),
          Param.file_ids -> (if (fileIds.nonEmpty) Some(fileIds) else None),
          Param.metadata -> (if (metadata.nonEmpty) Some(metadata) else None)
        )
      ).map { response =>
        handleNotFoundAndError(response).map(_.asSafeJson[Assistant])
      }
    }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def deleteAssistant(assistantId: String): Future[DeleteResponse] =
    PathSegment.inFuture {
      execDELETERich(
        EndPoint.assistants,
        endPointParam = Some(PathSegment(assistantId))
      ).map(handleDeleteEndpointResponse)
    }

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def deleteAssistantFile(
    assistantId: String,
    fileId: String
  ): Future[DeleteResponse] =
    PathSegment.inFuture {
      execDELETERich(
        EndPoint.assistants,
        endPointParam = Some(s"${PathSegment(assistantId)}/files/${PathSegment(fileId)}")
      ).map(handleDeleteEndpointResponse)
    }

  private def handleDeleteEndpointResponse(richResponse: RichResponse): DeleteResponse = {
    handleNotFoundAndError(richResponse)
      .map(response =>
        if (readAttribute(response.json, "deleted").asSafe[Boolean]) {
          DeleteResponse.Deleted
        } else {
          DeleteResponse.NotDeleted
        }
      )
      .getOrElse(
        // we got a not-found http code (404)
        DeleteResponse.NotFound
      )
  }

  private def readAttribute(
    json: JsValue,
    attribute: String
  ): JsValue =
    (json.asSafe[JsObject] \ attribute).toOption.getOrElse(
      throw new OpenAIScalaClientException(
        s"The attribute '$attribute' is not present in the response: ${json.toString()}."
      )
    )

  private def paginationParams(pagination: Pagination) =
    Seq(
      Param.limit -> pagination.limit,
      Param.after -> pagination.after,
      Param.before -> pagination.before
    )

  override def createBatch(
    inputFileId: String,
    endpoint: BatchEndpoint,
    completionWindow: CompletionWindow,
    metadata: Map[String, String]
  ): Future[Batch] =
    createBatchCall(inputFileId, endpoint, completionWindow, metadata).toFuture

  override def createBatchCall(
    inputFileId: String,
    endpoint: BatchEndpoint,
    completionWindow: CompletionWindow,
    metadata: Map[String, String]
  ): AsyncCall[Batch] =
    AsyncCall.defer {
      execPOSTCall(
        EndPoint.batches,
        endPointParam = None,
        bodyParams = jsonBodyParams(
          Param.input_file_id -> Some(inputFileId),
          Param.endpoint -> Some(Json.toJson(endpoint.toString)),
          Param.completion_window -> Some(Json.toJson(completionWindow)),
          Param.metadata -> Some(metadata)
        )
      ).map(_.asSafeJson[Batch])
    }

  override def retrieveBatch(batchId: String): Future[Option[Batch]] =
    retrieveBatchCall(batchId).toFuture

  override def retrieveBatchCall(
    batchId: String
  ): AsyncCall[Option[Batch]] =
    AsyncCall.defer {
      asSafeJsonIfFound[Batch](
        execGETRichCall(
          EndPoint.batches,
          Some(PathSegment(batchId))
        )
      )
    }

  override def retrieveBatchFile(batchId: String): Future[Option[FileInfo]] =
    retrieveBatchFileCall(batchId).toFuture

  override def retrieveBatchFileCall(
    batchId: String
  ): AsyncCall[Option[FileInfo]] =
    AsyncCall.defer {
      for {
        maybeBatch <- retrieveBatchCall(batchId)
        output_file_id <-
          (for {
            batch <- maybeBatch
            output_file_id <- batch.output_file_id
          } yield retrieveFileCall(output_file_id)).getOrElse(AsyncCall.successful(None))
      } yield output_file_id
    }

  def retrieveBatchFileContent(batchId: String): Future[Option[String]] =
    retrieveBatchFileContentCall(batchId).toFuture

  override def retrieveBatchFileContentCall(
    batchId: String
  ): AsyncCall[Option[String]] =
    AsyncCall.defer {
      // TODO: Content?
      for {
        maybeFileInfo <- retrieveBatchFileCall(batchId)
        maybeFile <- maybeFileInfo.map { fileInfo =>
          retrieveFileContentCall(fileInfo.id)
        }.getOrElse(AsyncCall.successful(None))
      } yield maybeFile
    }

  override def retrieveBatchResponses(batchId: String): Future[Option[CreateBatchResponses]] =
    retrieveBatchResponsesCall(batchId).toFuture

  override def retrieveBatchResponsesCall(
    batchId: String
  ): AsyncCall[Option[CreateBatchResponses]] =
    AsyncCall.defer {
      for {
        maybeFileInfo <- retrieveBatchFileCall(batchId)
        maybeFile <- maybeFileInfo.map { fileInfo =>
          retrieveFileContentCall(fileInfo.id)
        }.getOrElse(AsyncCall.successful(None))
      } yield maybeFile.map { file =>
        CreateBatchResponses(
          file.split("\n").map(Json.parse(_).as[CreateBatchResponse]).toSeq
        )
      }
    }

  override def cancelBatch(batchId: String): Future[Option[Batch]] =
    cancelBatchCall(batchId).toFuture

  override def cancelBatchCall(
    batchId: String
  ): AsyncCall[Option[Batch]] =
    AsyncCall.defer {
      asSafeJsonIfFound[Batch](
        execPOSTRichCall(
          EndPoint.batches,
          endPointParam = Some(s"${PathSegment(batchId)}/cancel")
        )
      )
    }

  override def listBatches(
    pagination: Pagination = Pagination.default,
    order: Option[SortOrder]
  ): Future[Seq[Batch]] =
    listBatchesCall(pagination, order).toFuture

  override def listBatchesCall(
    pagination: Pagination,
    order: Option[SortOrder]
  ): AsyncCall[Seq[Batch]] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.batches,
        params = paginationParams(pagination) :+ Param.order -> order
      ).map { response =>
        readAttribute(response.json, "data").asSafeArray[Batch]
      }
    }

  // -- Batch processing (provider-agnostic) --

  override def createChatCompletionBatch(
    requests: Seq[ChatCompletionBatchRequest],
    settings: CreateChatCompletionSettings
  ): Future[ChatCompletionBatchInfo] =
    createChatCompletionBatchCall(requests, settings).toFuture

  override def createChatCompletionBatchCall(
    requests: Seq[ChatCompletionBatchRequest],
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatCompletionBatchInfo] =
    AsyncCall.defer {
      ToolApprovalSettingsOps.refusingDecisionsCall(settings, "A chat-completion batch") {
        require(requests.nonEmpty, "At least one batch request expected.")

        // one full chat-completion request body per JSONL line - route through the shared
        // `toJsBodyObject` so the blank-named `extra_params` param is spread into the body (exactly
        // as the synchronous chat-completion path does) instead of being written as a literal " "
        // key, which OpenAI's Batch API rejects with `unknown_parameter: Unknown parameter: ' '`.
        val lines = requests.map { request =>
          val body = toJsBodyObject(
            createBodyParamsForChatCompletion(request.messages, settings, stream = false).map {
              case (param, value) => param.toString -> value
            }
          )

          Json
            .obj(
              "custom_id" -> request.customId,
              "method" -> "POST",
              "url" -> BatchEndpoint.`/v1/chat/completions`.toString,
              "body" -> body
            )
            .toString()
        }

        val tempPath = blocking {
          val path = Files.createTempFile("openai-chat-completion-batch-", ".jsonl")
          Files.write(path, lines.mkString("\n").getBytes(StandardCharsets.UTF_8))
        }

        val result = for {
          fileInfo <- uploadBatchFileCall(tempPath.toFile)

          batch <- createBatchCall(fileInfo.id, BatchEndpoint.`/v1/chat/completions`)
        } yield toBatchInfo(batch)

        // the temp file goes once the run ends, whatever its outcome (a cancelled run too)
        result.onTerminate(_ => Try(Files.deleteIfExists(tempPath)))
      }
    }

  override def getChatCompletionBatch(
    batchId: String,
    model: String
  ): Future[ChatCompletionBatchInfo] =
    getChatCompletionBatchCall(batchId, model).toFuture

  override def getChatCompletionBatchCall(
    batchId: String,
    model: String
  ): AsyncCall[ChatCompletionBatchInfo] =
    AsyncCall.defer {
      retrieveBatchCall(batchId).map(batch => toBatchInfo(getBatchOrFail(batchId, batch)))
    }

  override def retrieveChatCompletionBatchResults(
    batchId: String,
    model: String
  ): Future[Seq[ChatCompletionBatchResultItem]] =
    retrieveChatCompletionBatchResultsCall(batchId, model).toFuture

  override def retrieveChatCompletionBatchResultsCall(
    batchId: String,
    model: String
  ): AsyncCall[Seq[ChatCompletionBatchResultItem]] =
    AsyncCall.defer {
      for {
        batch <- retrieveBatchCall(batchId).map(getBatchOrFail(batchId, _))

        _ <-
          if (batch.isRunning)
            AsyncCall.failed(
              new OpenAIScalaClientException(
                s"Chat-completion batch '$batchId' is still running ('${batch.status}') - results are not available yet."
              )
            )
          else
            AsyncCall.successful(())

        // successfully executed requests land in the output file, failed ones in the error file
        outputLines <- readBatchResultFile(batch.output_file_id)

        errorLines <- readBatchResultFile(batch.error_file_id)
      } yield (outputLines ++ errorLines).map(toBatchResultItem)
    }

  override def cancelChatCompletionBatch(
    batchId: String,
    model: String
  ): Future[ChatCompletionBatchInfo] =
    cancelChatCompletionBatchCall(batchId, model).toFuture

  override def cancelChatCompletionBatchCall(
    batchId: String,
    model: String
  ): AsyncCall[ChatCompletionBatchInfo] =
    AsyncCall.defer {
      cancelBatchCall(batchId).map(batch => toBatchInfo(getBatchOrFail(batchId, batch)))
    }

  override def deleteChatCompletionBatch(
    batchId: String,
    model: String
  ): Future[Unit] =
    deleteChatCompletionBatchCall(batchId, model).toFuture

  override def deleteChatCompletionBatchCall(
    batchId: String,
    model: String
  ): AsyncCall[Unit] =
    AsyncCall.defer {
      for {
        batch <- retrieveBatchCall(batchId).map(getBatchOrFail(batchId, _))

        _ <-
          if (batch.isRunning)
            AsyncCall.failed(
              new OpenAIScalaClientException(
                s"Batch '$batchId' is still running ('${batch.status}') - cancel it before deleting its files."
              )
            )
          else
            AsyncCall.successful(())

        // the OpenAI Batch API has no delete endpoint for the batch object itself -
        // we delete all the files it references instead (input, output, and error file)
        fileIds = Seq(batch.input_file_id) ++ batch.output_file_id ++ batch.error_file_id
        _ <- AsyncCall.traverse(fileIds.toList, parallelism = fileIds.size)(deleteFileCall)
      } yield ()
    }

  private def getBatchOrFail(
    batchId: String,
    batch: Option[Batch]
  ): Batch =
    batch.getOrElse(
      throw new OpenAIScalaClientException(s"Batch '$batchId' not found.")
    )

  private def toBatchInfo(batch: Batch): ChatCompletionBatchInfo = {
    val status = batch.status match {
      case "completed" => ChatCompletionBatchStatus.Completed
      case "failed"    => ChatCompletionBatchStatus.Failed
      case "expired"   => ChatCompletionBatchStatus.Expired
      case "cancelled" => ChatCompletionBatchStatus.Cancelled
      // validating, in_progress, finalizing, cancelling
      case _ => ChatCompletionBatchStatus.InProgress
    }

    ChatCompletionBatchInfo(batch.id, status, batch.status)
  }

  private def readBatchResultFile(fileId: Option[String]): AsyncCall[Seq[JsValue]] =
    fileId
      .map(
        retrieveFileContentCall(_).map(
          _.toSeq.flatMap(_.split("\n").toSeq.map(_.trim).filter(_.nonEmpty).map(Json.parse))
        )
      )
      .getOrElse(AsyncCall.successful(Nil))

  private def toBatchResultItem(json: JsValue): ChatCompletionBatchResultItem = {
    val customId = (json \ "custom_id").as[String]

    val error = (json \ "error").toOption
      .filterNot(_ == play.api.libs.json.JsNull)
      .map { error =>
        ChatCompletionBatchError(
          message = (error \ "message").asOpt[String].getOrElse(error.toString()),
          code = (error \ "code").asOpt[String]
        )
      }
      .orElse(
        // failed requests carry an error body instead of a chat completion
        (json \ "response" \ "body" \ "error").toOption.map { error =>
          ChatCompletionBatchError(
            message = (error \ "message").asOpt[String].getOrElse(error.toString()),
            code = (error \ "code").asOpt[String]
          )
        }
      )

    val result = error
      .map(Left(_))
      .getOrElse(
        (json \ "response" \ "body")
          .asOpt[ChatCompletionResponse]
          .map(Right(_))
          .getOrElse(
            Left(
              ChatCompletionBatchError(
                s"Cannot parse a chat completion response from the batch result line: $json"
              )
            )
          )
      )

    ChatCompletionBatchResultItem(customId, result)
  }

  private def asSafeJsonIfFound[T: Reads](response: AsyncCall[RichResponse])
    : AsyncCall[Option[T]] =
    response.map { response =>
      handleNotFoundAndError(response).map(_.asSafeJson[T])
    }
}
