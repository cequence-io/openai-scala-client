package io.cequence.openaiscala.service.adapter

import io.cequence.wsclient.stream.{AsyncCall, AsyncStream, Bytes}
import io.cequence.openaiscala.domain.Batch._
import io.cequence.openaiscala.domain._
import io.cequence.openaiscala.domain.graders.Grader
import io.cequence.openaiscala.domain.response._
import io.cequence.openaiscala.domain.settings._
import io.cequence.openaiscala.service.adapter.ServiceWrapperTypes._
import io.cequence.openaiscala.service.{
  OpenAIChatCompletionService,
  OpenAICoreService,
  OpenAIService
}
import io.cequence.wsclient.service.adapter.DelegatedCloseableServiceWrapper
import io.cequence.wsclient.service.adapter.ServiceWrapperTypes.CloseableServiceWrapper
import io.cequence.openaiscala.domain.responsesapi.{
  InputItemsResponse,
  InputTokensCount,
  Inputs,
  Response
}
import io.cequence.openaiscala.domain.responsesapi.{
  CreateModelResponseSettings,
  GetInputTokensCountSettings
}
import io.cequence.openaiscala.domain.responsesapi.{
  DeleteResponse => ResponsesAPIDeleteResponse
}

import io.cequence.openaiscala.domain.decisions.{
  CreateDecisionSettings,
  Decision,
  DecisionInput,
  DecisionQuestion
}
import io.cequence.openaiscala.domain.agents.{
  Agent,
  AgentConfig,
  AgentEnvironmentTemplate,
  AgentInput,
  AgentSession,
  AgentSessionArtifact,
  AgentSessionInput,
  AgentSessionItem,
  AgentSubagent,
  AgentTurn,
  AgentsDeleted,
  AgentsPage,
  CreateAgentSessionSettings,
  CreateAgentSettings,
  UpdateAgentSettings
}
import play.api.libs.json.JsObject

import java.io.File
import scala.concurrent.Future

private class OpenAIServiceWrapperImpl(
  val delegate: CloseableServiceWrapper[OpenAIService]
) extends OpenAIServiceWrapper

private class OpenAIServiceExtWrapperImpl(
  val delegate: ChatCompletionCloseableServiceWrapper[OpenAIService]
) extends OpenAIServiceWrapper
    with DelegatedChatCompletionCloseableServiceWrapper[OpenAIService]

private class OpenAIServiceBatchExtWrapperImpl(
  val delegate: ChatCompletionBatchCloseableServiceWrapper[OpenAIService]
) extends OpenAIServiceWrapper
    with DelegatedChatCompletionBatchCloseableServiceWrapper[OpenAIService]

trait OpenAIServiceWrapper
    extends DelegatedCloseableServiceWrapper[OpenAIService, CloseableServiceWrapper[
      OpenAIService
    ]]
    with OpenAICoreServiceWrapper
    with OpenAIService {

  override def retrieveModel(
    modelId: String
  ): Future[Option[ModelInfo]] = wrap(
    _.retrieveModel(modelId)
  )

  override def retrieveModelCall(
    modelId: String
  ): AsyncCall[Option[ModelInfo]] = wrapCall(
    _.retrieveModelCall(modelId)
  )

  override def createChatFunCompletion(
    messages: Seq[BaseMessage],
    functions: Seq[ChatCompletionTool],
    responseFunctionName: Option[String],
    settings: CreateChatCompletionSettings
  ): Future[ChatFunCompletionResponse] = wrap(
    _.createChatFunCompletion(
      messages,
      functions,
      responseFunctionName,
      settings
    )
  )

  override def createChatFunCompletionCall(
    messages: Seq[BaseMessage],
    functions: Seq[ChatCompletionTool],
    responseFunctionName: Option[String],
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatFunCompletionResponse] = wrapCall(
    _.createChatFunCompletionCall(
      messages,
      functions,
      responseFunctionName,
      settings
    )
  )

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  def createRun(
    threadId: String,
    assistantId: String,
    instructions: Option[String],
    additionalInstructions: Option[String],
    additionalMessages: Seq[BaseMessage],
    tools: Seq[AssistantTool],
    responseToolChoice: Option[ToolChoice] = None,
    settings: CreateRunSettings = DefaultSettings.CreateRun,
    stream: Boolean
  ): Future[Run] = wrap(
    _.createRun(
      threadId,
      assistantId,
      instructions,
      additionalInstructions,
      additionalMessages,
      tools,
      responseToolChoice,
      settings,
      stream
    )
  )

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def cancelRun(
    threadId: String,
    runId: String
  ): Future[Run] = wrap(
    _.cancelRun(threadId, runId)
  )

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def modifyRun(
    threadId: String,
    runId: String,
    metadata: Map[String, String]
  ): Future[Run] = wrap(
    _.modifyRun(threadId, runId, metadata)
  )

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  def submitToolOutputs(
    threadId: String,
    runId: String,
    toolOutputs: Seq[AssistantToolOutput],
    stream: Boolean
  ): Future[Run] = wrap(
    _.submitToolOutputs(threadId, runId, toolOutputs, stream)
  )

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  def retrieveRun(
    threadId: String,
    runId: String
  ): Future[Option[Run]] = wrap(
    _.retrieveRun(threadId, runId)
  )

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def retrieveRunStep(
    threadID: String,
    runId: String,
    stepId: String
  ): Future[Option[RunStep]] =
    wrap(_.retrieveRunStep(threadID, runId, stepId))

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def listRunSteps(
    threadId: String,
    runId: String,
    pagination: Pagination,
    order: Option[SortOrder]
  ): Future[Seq[RunStep]] = wrap(
    _.listRunSteps(threadId, runId, pagination, order)
  )

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def listRuns(
    threadId: String,
    pagination: Pagination,
    order: Option[SortOrder] = None
  ): Future[Seq[Run]] = wrap(
    _.listRuns(threadId, pagination, order)
  )

  override def createChatWebSearchCompletion(
    messages: Seq[BaseMessage],
    searchOptions: WebSearchOptions,
    settings: CreateChatCompletionSettings
  ): Future[ChatWebSearchCompletionResponse] = wrap(
    _.createChatWebSearchCompletion(messages, searchOptions, settings)
  )

  override def createChatWebSearchCompletionCall(
    messages: Seq[BaseMessage],
    searchOptions: WebSearchOptions,
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatWebSearchCompletionResponse] = wrapCall(
    _.createChatWebSearchCompletionCall(messages, searchOptions, settings)
  )

  @deprecated(
    "The /v1/edits endpoint and its models are gone - use createChatCompletion",
    "1.4.0"
  )
  override def createEdit(
    input: String,
    instruction: String,
    settings: CreateEditSettings
  ): Future[TextEditResponse] = wrap(
    _.createEdit(input, instruction, settings)
  )

  override def createImage(
    prompt: String,
    settings: CreateImageSettings
  ): Future[ImageInfo] = wrap(
    _.createImage(prompt, settings)
  )

  override def createImageCall(
    prompt: String,
    settings: CreateImageSettings
  ): AsyncCall[ImageInfo] = wrapCall(
    _.createImageCall(prompt, settings)
  )

  override def createImageEdit(
    prompt: String,
    image: File,
    mask: Option[File],
    settings: CreateImageEditSettings
  ): Future[ImageInfo] = wrap(
    _.createImageEdit(prompt, image, mask, settings)
  )

  override def createImageEditCall(
    prompt: String,
    image: File,
    mask: Option[File],
    settings: CreateImageEditSettings
  ): AsyncCall[ImageInfo] = wrapCall(
    _.createImageEditCall(prompt, image, mask, settings)
  )

  @deprecated(
    "The /v1/images/variations endpoint is gone (dall-e-2, its only model, was shut down) - use createImageEdit with a gpt-image model",
    "1.4.0"
  )
  override def createImageVariation(
    image: File,
    settings: CreateImageEditSettings
  ): Future[ImageInfo] = wrap(
    _.createImageVariation(image, settings)
  )

  override def createAudioSpeech(
    input: String,
    settings: CreateSpeechSettings
  ): Future[AsyncStream[Bytes]] = wrap(
    _.createAudioSpeech(input, settings)
  )

  override def createAudioSpeechCall(
    input: String,
    settings: CreateSpeechSettings
  ): AsyncCall[AsyncStream[Bytes]] = wrapCall(
    _.createAudioSpeechCall(input, settings)
  )

  override def createAudioTranscription(
    file: File,
    prompt: Option[String],
    settings: CreateTranscriptionSettings
  ): Future[TranscriptResponse] = wrap(
    _.createAudioTranscription(file, prompt, settings)
  )

  override def createAudioTranscriptionCall(
    file: File,
    prompt: Option[String],
    settings: CreateTranscriptionSettings
  ): AsyncCall[TranscriptResponse] = wrapCall(
    _.createAudioTranscriptionCall(file, prompt, settings)
  )

  @deprecated(
    "whisper-1, the only model serving /v1/audio/translations, is scheduled for shutdown by OpenAI on 2027-02-26 - transcribe with gpt-transcribe and translate with a chat model",
    "1.4.0"
  )
  override def createAudioTranslation(
    file: File,
    prompt: Option[String],
    settings: CreateTranslationSettings
  ): Future[TranscriptResponse] = wrap(
    _.createAudioTranslation(file, prompt, settings)
  )

  override def createAudioTranslationCall(
    file: File,
    prompt: Option[String],
    settings: CreateTranslationSettings
  ): AsyncCall[TranscriptResponse] = wrapCall(
    _.createAudioTranslationCall(file, prompt, settings)
  )

  override def listFiles: Future[Seq[FileInfo]] = wrap(
    _.listFiles
  )

  override def listFilesCall: AsyncCall[Seq[FileInfo]] = wrapCall(
    _.listFilesCall
  )

  override def uploadFile(
    file: File,
    displayFileName: Option[String],
    purpose: FileUploadPurpose
  ): Future[FileInfo] = wrap(
    _.uploadFile(file, displayFileName, purpose)
  )

  override def uploadFileCall(
    file: File,
    displayFileName: Option[String],
    purpose: FileUploadPurpose
  ): AsyncCall[FileInfo] = wrapCall(
    _.uploadFileCall(file, displayFileName, purpose)
  )

  override def uploadBatchFile(
    file: File,
    displayFileName: Option[String]
  ): Future[FileInfo] =
    wrap(
      _.uploadBatchFile(file, displayFileName)
    )

  override def uploadBatchFileCall(
    file: File,
    displayFileName: Option[String]
  ): AsyncCall[FileInfo] = wrapCall(
    _.uploadBatchFileCall(file, displayFileName)
  )

  override def buildAndUploadBatchFile(
    model: String,
    requests: Seq[BatchRowBase],
    displayFileName: Option[String]
  ): Future[FileInfo] =
    wrap(
      _.buildAndUploadBatchFile(model, requests, displayFileName)
    )

  override def buildAndUploadBatchFileCall(
    model: String,
    requests: Seq[BatchRowBase],
    displayFileName: Option[String]
  ): AsyncCall[FileInfo] = wrapCall(
    _.buildAndUploadBatchFileCall(model, requests, displayFileName)
  )

  override def buildBatchFileContent(
    model: String,
    requests: Seq[BatchRowBase]
  ): Future[Seq[BatchRow]] =
    wrap(
      _.buildBatchFileContent(model, requests)
    )

  override def buildBatchFileContentCall(
    model: String,
    requests: Seq[BatchRowBase]
  ): AsyncCall[Seq[BatchRow]] = wrapCall(
    _.buildBatchFileContentCall(model, requests)
  )

  override def deleteFile(
    fileId: String
  ): Future[DeleteResponse] = wrap(
    _.deleteFile(fileId)
  )

  override def deleteFileCall(
    fileId: String
  ): AsyncCall[DeleteResponse] = wrapCall(
    _.deleteFileCall(fileId)
  )

  override def retrieveFile(
    fileId: String
  ): Future[Option[FileInfo]] = wrap(
    _.retrieveFile(fileId)
  )

  override def retrieveFileCall(
    fileId: String
  ): AsyncCall[Option[FileInfo]] = wrapCall(
    _.retrieveFileCall(fileId)
  )

  override def retrieveFileContent(
    fileId: String
  ): Future[Option[String]] = wrap(
    _.retrieveFileContent(fileId)
  )

  override def retrieveFileContentCall(
    fileId: String
  ): AsyncCall[Option[String]] = wrapCall(
    _.retrieveFileContentCall(fileId)
  )

  override def retrieveFileContentAsSource(
    fileId: String
  ): Future[Option[AsyncStream[Bytes]]] = wrap(
    _.retrieveFileContentAsSource(fileId)
  )

  override def retrieveFileContentAsSourceCall(
    fileId: String
  ): AsyncCall[Option[AsyncStream[Bytes]]] = wrapCall(
    _.retrieveFileContentAsSourceCall(fileId)
  )

  override def createFineTune(
    training_file: String,
    validation_file: Option[String],
    settings: CreateFineTuneSettings
  ): Future[FineTuneJob] = wrap(
    _.createFineTune(training_file, validation_file, settings)
  )

  override def createFineTuneCall(
    training_file: String,
    validation_file: Option[String],
    settings: CreateFineTuneSettings
  ): AsyncCall[FineTuneJob] = wrapCall(
    _.createFineTuneCall(training_file, validation_file, settings)
  )

  override def listFineTunes(
    after: Option[String],
    limit: Option[Int]
  ): Future[Seq[FineTuneJob]] = wrap(
    _.listFineTunes(after, limit)
  )

  override def listFineTunesCall(
    after: Option[String],
    limit: Option[Int]
  ): AsyncCall[Seq[FineTuneJob]] = wrapCall(
    _.listFineTunesCall(after, limit)
  )

  override def retrieveFineTune(
    fineTuneId: String
  ): Future[Option[FineTuneJob]] = wrap(
    _.retrieveFineTune(fineTuneId)
  )

  override def retrieveFineTuneCall(
    fineTuneId: String
  ): AsyncCall[Option[FineTuneJob]] = wrapCall(
    _.retrieveFineTuneCall(fineTuneId)
  )

  override def cancelFineTune(
    fineTuneId: String
  ): Future[Option[FineTuneJob]] = wrap(
    _.cancelFineTune(fineTuneId)
  )

  override def cancelFineTuneCall(
    fineTuneId: String
  ): AsyncCall[Option[FineTuneJob]] = wrapCall(
    _.cancelFineTuneCall(fineTuneId)
  )

  override def listFineTuneEvents(
    fineTuneId: String,
    after: Option[String],
    limit: Option[Int]
  ): Future[Option[Seq[FineTuneEvent]]] = wrap(
    _.listFineTuneEvents(fineTuneId, after, limit)
  )

  override def listFineTuneEventsCall(
    fineTuneId: String,
    after: Option[String],
    limit: Option[Int]
  ): AsyncCall[Option[Seq[FineTuneEvent]]] = wrapCall(
    _.listFineTuneEventsCall(fineTuneId, after, limit)
  )

  override def listFineTuneCheckpoints(
    fineTuneId: String,
    after: Option[String],
    limit: Option[Int]
  ): Future[Option[Seq[FineTuneCheckpoint]]] = wrap(
    _.listFineTuneCheckpoints(fineTuneId, after, limit)
  )

  override def listFineTuneCheckpointsCall(
    fineTuneId: String,
    after: Option[String],
    limit: Option[Int]
  ): AsyncCall[Option[Seq[FineTuneCheckpoint]]] = wrapCall(
    _.listFineTuneCheckpointsCall(fineTuneId, after, limit)
  )

  override def deleteFineTuneModel(
    modelId: String
  ): Future[DeleteResponse] = wrap(
    _.deleteFineTuneModel(modelId)
  )

  override def deleteFineTuneModelCall(
    modelId: String
  ): AsyncCall[DeleteResponse] = wrapCall(
    _.deleteFineTuneModelCall(modelId)
  )

  override def createVectorStore(
    fileIds: Seq[String],
    name: Option[String],
    metadata: Map[String, Any]
  ): Future[VectorStore] = wrap(
    _.createVectorStore(fileIds, name, metadata)
  )

  override def createVectorStoreCall(
    fileIds: Seq[String],
    name: Option[String],
    metadata: Map[String, Any]
  ): AsyncCall[VectorStore] = wrapCall(
    _.createVectorStoreCall(fileIds, name, metadata)
  )

  override def modifyVectorStore(
    vectorStoreId: String,
    name: Option[String],
    metadata: Map[String, Any]
  ): Future[VectorStore] = wrap(
    _.modifyVectorStore(vectorStoreId, name, metadata)
  )

  override def modifyVectorStoreCall(
    vectorStoreId: String,
    name: Option[String],
    metadata: Map[String, Any]
  ): AsyncCall[VectorStore] = wrapCall(
    _.modifyVectorStoreCall(vectorStoreId, name, metadata)
  )

  override def listVectorStores(
    pagination: Pagination,
    order: Option[SortOrder]
  ): Future[Seq[VectorStore]] = wrap(
    _.listVectorStores(pagination, order)
  )

  override def listVectorStoresCall(
    pagination: Pagination,
    order: Option[SortOrder]
  ): AsyncCall[Seq[VectorStore]] = wrapCall(
    _.listVectorStoresCall(pagination, order)
  )

  override def retrieveVectorStore(
    vectorStoreId: String
  ): Future[Option[VectorStore]] = wrap(
    _.retrieveVectorStore(vectorStoreId)
  )

  override def retrieveVectorStoreCall(
    vectorStoreId: String
  ): AsyncCall[Option[VectorStore]] = wrapCall(
    _.retrieveVectorStoreCall(vectorStoreId)
  )

  override def deleteVectorStore(
    vectorStoreId: String
  ): Future[DeleteResponse] = wrap(
    _.deleteVectorStore(vectorStoreId)
  )

  override def deleteVectorStoreCall(
    vectorStoreId: String
  ): AsyncCall[DeleteResponse] = wrapCall(
    _.deleteVectorStoreCall(vectorStoreId)
  )

  override def createVectorStoreFile(
    vectorStoreId: String,
    fileId: String,
    chunkingStrategy: ChunkingStrategy = ChunkingStrategy.AutoChunkingStrategy
  ): Future[VectorStoreFile] =
    wrap(
      _.createVectorStoreFile(vectorStoreId, fileId, chunkingStrategy)
    )

  override def createVectorStoreFileCall(
    vectorStoreId: String,
    fileId: String,
    chunkingStrategy: ChunkingStrategy
  ): AsyncCall[VectorStoreFile] = wrapCall(
    _.createVectorStoreFileCall(vectorStoreId, fileId, chunkingStrategy)
  )

  override def listVectorStoreFiles(
    vectorStoreId: String,
    pagination: Pagination = Pagination.default,
    order: Option[SortOrder] = None,
    filter: Option[VectorStoreFileStatus] = None
  ): Future[Seq[VectorStoreFile]] =
    wrap(
      _.listVectorStoreFiles(vectorStoreId, pagination, order, filter)
    )

  override def listVectorStoreFilesCall(
    vectorStoreId: String,
    pagination: Pagination,
    order: Option[SortOrder],
    filter: Option[VectorStoreFileStatus]
  ): AsyncCall[Seq[VectorStoreFile]] = wrapCall(
    _.listVectorStoreFilesCall(vectorStoreId, pagination, order, filter)
  )

  override def retrieveVectorStoreFile(
    vectorStoreId: String,
    fileId: FileId
  ): Future[VectorStoreFile] =
    wrap(
      _.retrieveVectorStoreFile(vectorStoreId, fileId)
    )

  override def retrieveVectorStoreFileCall(
    vectorStoreId: String,
    fileId: FileId
  ): AsyncCall[VectorStoreFile] = wrapCall(
    _.retrieveVectorStoreFileCall(vectorStoreId, fileId)
  )

  override def deleteVectorStoreFile(
    vectorStoreId: String,
    fileId: String
  ): Future[DeleteResponse] =
    wrap(
      _.deleteVectorStoreFile(vectorStoreId, fileId)
    )

  override def deleteVectorStoreFileCall(
    vectorStoreId: String,
    fileId: String
  ): AsyncCall[DeleteResponse] = wrapCall(
    _.deleteVectorStoreFileCall(vectorStoreId, fileId)
  )

  override def createModeration(
    input: String,
    settings: CreateModerationSettings
  ): Future[ModerationResponse] = wrap(
    _.createModeration(input, settings)
  )

  override def createModerationCall(
    input: String,
    settings: CreateModerationSettings
  ): AsyncCall[ModerationResponse] = wrapCall(
    _.createModerationCall(input, settings)
  )

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def createThread(
    messages: Seq[ThreadMessage],
    toolResources: Seq[AssistantToolResource] = Nil,
    metadata: Map[String, String]
  ): Future[Thread] = wrap(
    _.createThread(messages, toolResources, metadata)
  )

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
  ): Future[Run] =
    wrap(
      _.createThreadAndRun(
        assistantId,
        thread,
        instructions,
        tools,
        toolResources,
        toolChoice,
        settings,
        stream
      )
    )

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def retrieveThread(
    threadId: String
  ): Future[Option[Thread]] = wrap(
    _.retrieveThread(threadId)
  )

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def modifyThread(
    threadId: String,
    metadata: Map[String, String]
  ): Future[Option[Thread]] = wrap(
    _.modifyThread(threadId, metadata)
  )

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def deleteThread(
    threadId: String
  ): Future[DeleteResponse] = wrap(
    _.deleteThread(threadId)
  )

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def createThreadMessage(
    threadId: String,
    content: String,
    role: ChatRole,
    attachments: Seq[Attachment],
    metadata: Map[String, String]
  ): Future[ThreadFullMessage] = wrap(
    _.createThreadMessage(threadId, content, role, attachments, metadata)
  )

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def retrieveThreadMessage(
    threadId: String,
    messageId: String
  ): Future[Option[ThreadFullMessage]] = wrap(
    _.retrieveThreadMessage(threadId, messageId)
  )

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def modifyThreadMessage(
    threadId: String,
    messageId: String,
    metadata: Map[String, String]
  ): Future[Option[ThreadFullMessage]] = wrap(
    _.modifyThreadMessage(threadId, messageId, metadata)
  )

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def listThreadMessages(
    threadId: String,
    pagination: Pagination,
    order: Option[SortOrder]
  ): Future[Seq[ThreadFullMessage]] = wrap(
    _.listThreadMessages(threadId, pagination, order)
  )

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  def deleteThreadMessage(
    threadId: String,
    messageId: String
  ): Future[DeleteResponse] = wrap(
    _.deleteThreadMessage(threadId, messageId)
  )

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def retrieveThreadMessageFile(
    threadId: String,
    messageId: String,
    fileId: String
  ): Future[Option[ThreadMessageFile]] = wrap(
    _.retrieveThreadMessageFile(threadId, messageId, fileId)
  )

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def listThreadMessageFiles(
    threadId: String,
    messageId: String,
    pagination: Pagination,
    order: Option[SortOrder]
  ): Future[Seq[ThreadMessageFile]] = wrap(
    _.listThreadMessageFiles(threadId, messageId, pagination, order)
  )

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def createAssistant(
    model: String,
    name: Option[String] = None,
    description: Option[String] = None,
    instructions: Option[String] = None,
    tools: Seq[AssistantTool] = Seq.empty[AssistantTool],
    toolResources: Option[AssistantToolResource] = None,
    metadata: Map[String, String] = Map.empty
  ): Future[Assistant] = wrap(
    _.createAssistant(model, name, description, instructions, tools, toolResources, metadata)
  )

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def listAssistants(
    pagination: Pagination,
    order: Option[SortOrder]
  ): Future[Seq[Assistant]] =
    wrap(
      _.listAssistants(pagination, order)
    )

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def retrieveAssistant(assistantId: String): Future[Option[Assistant]] =
    wrap(_.retrieveAssistant(assistantId))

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
    wrap(
      _.modifyAssistant(
        assistantId,
        model,
        name,
        description,
        instructions,
        tools,
        fileIds,
        metadata
      )
    )

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def deleteAssistant(assistantId: String): Future[DeleteResponse] =
    wrap(_.deleteAssistant(assistantId))

  @deprecated(
    "The Assistants API (assistants, threads, messages, runs) was shut down by OpenAI on 2026-08-26 - use the Responses API: createModelResponse / createModelResponseStreamed",
    "1.4.0"
  )
  override def deleteAssistantFile(
    assistantId: String,
    fileId: String
  ): Future[DeleteResponse] =
    wrap(_.deleteAssistantFile(assistantId, fileId))

  override def createBatch(
    inputFileId: String,
    endpoint: BatchEndpoint,
    completionWindow: CompletionWindow,
    metadata: Map[String, String]
  ): Future[Batch] =
    wrap(
      _.createBatch(inputFileId, endpoint, completionWindow, metadata)
    )

  override def createBatchCall(
    inputFileId: String,
    endpoint: BatchEndpoint,
    completionWindow: CompletionWindow,
    metadata: Map[String, String]
  ): AsyncCall[Batch] = wrapCall(
    _.createBatchCall(inputFileId, endpoint, completionWindow, metadata)
  )

  override def retrieveBatch(batchId: String): Future[Option[Batch]] =
    wrap(_.retrieveBatch(batchId))

  override def retrieveBatchCall(
    batchId: String
  ): AsyncCall[Option[Batch]] = wrapCall(_.retrieveBatchCall(batchId))

  override def retrieveBatchFile(batchId: String): Future[Option[FileInfo]] =
    wrap(_.retrieveBatchFile(batchId))

  override def retrieveBatchFileCall(
    batchId: String
  ): AsyncCall[Option[FileInfo]] = wrapCall(_.retrieveBatchFileCall(batchId))

  override def retrieveBatchFileContent(batchId: String): Future[Option[String]] =
    wrap(_.retrieveBatchFileContent(batchId))

  override def retrieveBatchFileContentCall(
    batchId: String
  ): AsyncCall[Option[String]] = wrapCall(_.retrieveBatchFileContentCall(batchId))

  override def retrieveBatchResponses(batchId: String): Future[Option[CreateBatchResponses]] =
    wrap(_.retrieveBatchResponses(batchId))

  override def retrieveBatchResponsesCall(
    batchId: String
  ): AsyncCall[Option[CreateBatchResponses]] = wrapCall(_.retrieveBatchResponsesCall(batchId))

  override def cancelBatch(batchId: String): Future[Option[Batch]] =
    wrap(_.cancelBatch(batchId))

  override def cancelBatchCall(
    batchId: String
  ): AsyncCall[Option[Batch]] = wrapCall(_.cancelBatchCall(batchId))

  override def listBatches(
    pagination: Pagination,
    order: Option[SortOrder]
  ): Future[Seq[Batch]] =
    wrap(_.listBatches(pagination, order))

  ///////////////////

  override def listBatchesCall(
    pagination: Pagination,
    order: Option[SortOrder]
  ): AsyncCall[Seq[Batch]] = wrapCall(_.listBatchesCall(pagination, order))

  ///////////////////
  // Decisions API //
  ///////////////////

  override def createDecision(
    input: DecisionInput,
    questions: Seq[DecisionQuestion],
    settings: CreateDecisionSettings
  ): Future[Decision] = wrap(_.createDecision(input, questions, settings))

  ////////////////

  override def createDecisionCall(
    input: DecisionInput,
    questions: Seq[DecisionQuestion],
    settings: CreateDecisionSettings
  ): AsyncCall[Decision] = wrapCall(_.createDecisionCall(input, questions, settings))

  ////////////////
  // Agents API //
  ////////////////

  override def createAgent(settings: CreateAgentSettings): Future[Agent] =
    wrap(_.createAgent(settings))

  override def createAgentCall(
    settings: CreateAgentSettings
  ): AsyncCall[Agent] = wrapCall(_.createAgentCall(settings))

  override def listAgents(
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String]
  ): Future[AgentsPage[Agent]] = wrap(_.listAgents(limit, order, after))

  override def listAgentsCall(
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String]
  ): AsyncCall[AgentsPage[Agent]] = wrapCall(_.listAgentsCall(limit, order, after))

  override def getAgent(agentId: String): Future[Agent] = wrap(_.getAgent(agentId))

  override def getAgentCall(
    agentId: String
  ): AsyncCall[Agent] = wrapCall(_.getAgentCall(agentId))

  override def updateAgent(
    agentId: String,
    settings: UpdateAgentSettings
  ): Future[Agent] = wrap(_.updateAgent(agentId, settings))

  override def updateAgentCall(
    agentId: String,
    settings: UpdateAgentSettings
  ): AsyncCall[Agent] = wrapCall(_.updateAgentCall(agentId, settings))

  override def deleteAgent(agentId: String): Future[AgentsDeleted] =
    wrap(_.deleteAgent(agentId))

  override def deleteAgentCall(
    agentId: String
  ): AsyncCall[AgentsDeleted] = wrapCall(_.deleteAgentCall(agentId))

  override def createAgentSession(
    settings: CreateAgentSessionSettings,
    input: Option[AgentInput]
  ): Future[AgentSession] = wrap(_.createAgentSession(settings, input))

  override def createAgentSessionCall(
    settings: CreateAgentSessionSettings,
    input: Option[AgentInput]
  ): AsyncCall[AgentSession] = wrapCall(_.createAgentSessionCall(settings, input))

  override def listAgentSessions(
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String],
    agentId: Option[String]
  ): Future[AgentsPage[AgentSession]] = wrap(_.listAgentSessions(limit, order, after, agentId))

  override def listAgentSessionsCall(
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String],
    agentId: Option[String]
  ): AsyncCall[AgentsPage[AgentSession]] = wrapCall(
    _.listAgentSessionsCall(limit, order, after, agentId)
  )

  override def getAgentSession(sessionId: String): Future[AgentSession] =
    wrap(_.getAgentSession(sessionId))

  override def getAgentSessionCall(
    sessionId: String
  ): AsyncCall[AgentSession] = wrapCall(_.getAgentSessionCall(sessionId))

  override def updateAgentSession(
    sessionId: String,
    agent: Option[AgentConfig],
    metadata: Option[Map[String, String]]
  ): Future[AgentSession] = wrap(_.updateAgentSession(sessionId, agent, metadata))

  override def updateAgentSessionCall(
    sessionId: String,
    agent: Option[AgentConfig],
    metadata: Option[Map[String, String]]
  ): AsyncCall[AgentSession] = wrapCall(_.updateAgentSessionCall(sessionId, agent, metadata))

  override def deleteAgentSession(sessionId: String): Future[AgentsDeleted] =
    wrap(_.deleteAgentSession(sessionId))

  override def deleteAgentSessionCall(
    sessionId: String
  ): AsyncCall[AgentsDeleted] = wrapCall(_.deleteAgentSessionCall(sessionId))

  override def sendAgentSessionEvents(
    sessionId: String,
    events: Seq[AgentSessionInput],
    idempotencyKey: Option[String]
  ): Future[Unit] = wrap(_.sendAgentSessionEvents(sessionId, events, idempotencyKey))

  override def sendAgentSessionEventsCall(
    sessionId: String,
    events: Seq[AgentSessionInput],
    idempotencyKey: Option[String]
  ): AsyncCall[Unit] = wrapCall(
    _.sendAgentSessionEventsCall(sessionId, events, idempotencyKey)
  )

  override def listAgentSessionItems(
    sessionId: String,
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String],
    subagentId: Option[String],
    turnId: Option[String]
  ): Future[AgentsPage[AgentSessionItem]] =
    wrap(_.listAgentSessionItems(sessionId, limit, order, after, subagentId, turnId))

  override def listAgentSessionItemsCall(
    sessionId: String,
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String],
    subagentId: Option[String],
    turnId: Option[String]
  ): AsyncCall[AgentsPage[AgentSessionItem]] = wrapCall(
    _.listAgentSessionItemsCall(sessionId, limit, order, after, subagentId, turnId)
  )

  override def listAgentSessionTurns(
    sessionId: String,
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String],
    subagentId: Option[String]
  ): Future[AgentsPage[AgentTurn]] =
    wrap(_.listAgentSessionTurns(sessionId, limit, order, after, subagentId))

  override def listAgentSessionTurnsCall(
    sessionId: String,
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String],
    subagentId: Option[String]
  ): AsyncCall[AgentsPage[AgentTurn]] = wrapCall(
    _.listAgentSessionTurnsCall(sessionId, limit, order, after, subagentId)
  )

  override def getAgentSessionTurn(
    sessionId: String,
    turnId: String,
    subagentId: Option[String]
  ): Future[AgentTurn] = wrap(_.getAgentSessionTurn(sessionId, turnId, subagentId))

  override def getAgentSessionTurnCall(
    sessionId: String,
    turnId: String,
    subagentId: Option[String]
  ): AsyncCall[AgentTurn] = wrapCall(_.getAgentSessionTurnCall(sessionId, turnId, subagentId))

  override def listAgentSessionSubagents(
    sessionId: String,
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String]
  ): Future[AgentsPage[AgentSubagent]] =
    wrap(_.listAgentSessionSubagents(sessionId, limit, order, after))

  override def listAgentSessionSubagentsCall(
    sessionId: String,
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String]
  ): AsyncCall[AgentsPage[AgentSubagent]] = wrapCall(
    _.listAgentSessionSubagentsCall(sessionId, limit, order, after)
  )

  override def getAgentSessionSubagent(
    sessionId: String,
    subagentId: String
  ): Future[AgentSubagent] = wrap(_.getAgentSessionSubagent(sessionId, subagentId))

  override def getAgentSessionSubagentCall(
    sessionId: String,
    subagentId: String
  ): AsyncCall[AgentSubagent] = wrapCall(_.getAgentSessionSubagentCall(sessionId, subagentId))

  override def listAgentSessionArtifacts(
    sessionId: String,
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String],
    environmentId: Option[String]
  ): Future[AgentsPage[AgentSessionArtifact]] =
    wrap(_.listAgentSessionArtifacts(sessionId, limit, order, after, environmentId))

  override def listAgentSessionArtifactsCall(
    sessionId: String,
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String],
    environmentId: Option[String]
  ): AsyncCall[AgentsPage[AgentSessionArtifact]] = wrapCall(
    _.listAgentSessionArtifactsCall(sessionId, limit, order, after, environmentId)
  )

  override def getAgentSessionArtifact(
    sessionId: String,
    artifactId: String
  ): Future[AgentSessionArtifact] = wrap(_.getAgentSessionArtifact(sessionId, artifactId))

  override def getAgentSessionArtifactCall(
    sessionId: String,
    artifactId: String
  ): AsyncCall[AgentSessionArtifact] = wrapCall(
    _.getAgentSessionArtifactCall(sessionId, artifactId)
  )

  override def getAgentSessionArtifactContent(
    sessionId: String,
    artifactId: String
  ): Future[AsyncStream[Bytes]] =
    wrap(_.getAgentSessionArtifactContent(sessionId, artifactId))

  override def getAgentSessionArtifactContentCall(
    sessionId: String,
    artifactId: String
  ): AsyncCall[AsyncStream[Bytes]] = wrapCall(
    _.getAgentSessionArtifactContentCall(sessionId, artifactId)
  )

  override def deleteAgentSessionArtifact(
    sessionId: String,
    artifactId: String
  ): Future[AgentsDeleted] = wrap(_.deleteAgentSessionArtifact(sessionId, artifactId))

  override def deleteAgentSessionArtifactCall(
    sessionId: String,
    artifactId: String
  ): AsyncCall[AgentsDeleted] = wrapCall(
    _.deleteAgentSessionArtifactCall(sessionId, artifactId)
  )

  override def createAgentEnvironmentTemplate(
    settings: JsObject
  ): Future[AgentEnvironmentTemplate] = wrap(_.createAgentEnvironmentTemplate(settings))

  override def createAgentEnvironmentTemplateCall(
    settings: JsObject
  ): AsyncCall[AgentEnvironmentTemplate] = wrapCall(
    _.createAgentEnvironmentTemplateCall(settings)
  )

  override def listAgentEnvironmentTemplates(
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String]
  ): Future[AgentsPage[AgentEnvironmentTemplate]] =
    wrap(_.listAgentEnvironmentTemplates(limit, order, after))

  override def listAgentEnvironmentTemplatesCall(
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String]
  ): AsyncCall[AgentsPage[AgentEnvironmentTemplate]] = wrapCall(
    _.listAgentEnvironmentTemplatesCall(limit, order, after)
  )

  override def getAgentEnvironmentTemplate(
    templateId: String
  ): Future[AgentEnvironmentTemplate] = wrap(_.getAgentEnvironmentTemplate(templateId))

  override def getAgentEnvironmentTemplateCall(
    templateId: String
  ): AsyncCall[AgentEnvironmentTemplate] = wrapCall(
    _.getAgentEnvironmentTemplateCall(templateId)
  )

  override def updateAgentEnvironmentTemplate(
    templateId: String,
    settings: JsObject
  ): Future[AgentEnvironmentTemplate] =
    wrap(_.updateAgentEnvironmentTemplate(templateId, settings))

  override def updateAgentEnvironmentTemplateCall(
    templateId: String,
    settings: JsObject
  ): AsyncCall[AgentEnvironmentTemplate] = wrapCall(
    _.updateAgentEnvironmentTemplateCall(templateId, settings)
  )

  override def deleteAgentEnvironmentTemplate(templateId: String): Future[AgentsDeleted] =
    wrap(_.deleteAgentEnvironmentTemplate(templateId))

  override def deleteAgentEnvironmentTemplateCall(
    templateId: String
  ): AsyncCall[AgentsDeleted] = wrapCall(_.deleteAgentEnvironmentTemplateCall(templateId))

  override def getAgentEnvironment(environmentId: String): Future[JsObject] =
    wrap(_.getAgentEnvironment(environmentId))

  override def getAgentEnvironmentCall(
    environmentId: String
  ): AsyncCall[JsObject] = wrapCall(_.getAgentEnvironmentCall(environmentId))

  override def listAgentEnvironmentFiles(
    environmentId: String,
    path: Option[String],
    limit: Option[Int],
    order: Option[SortOrder],
    page: Option[String]
  ): Future[JsObject] =
    wrap(_.listAgentEnvironmentFiles(environmentId, path, limit, order, page))

  override def listAgentEnvironmentFilesCall(
    environmentId: String,
    path: Option[String],
    limit: Option[Int],
    order: Option[SortOrder],
    page: Option[String]
  ): AsyncCall[JsObject] = wrapCall(
    _.listAgentEnvironmentFilesCall(environmentId, path, limit, order, page)
  )

  override def addAgentEnvironmentFile(
    environmentId: String,
    file: JsObject
  ): Future[JsObject] = wrap(_.addAgentEnvironmentFile(environmentId, file))

  ///////////////////

  override def addAgentEnvironmentFileCall(
    environmentId: String,
    file: JsObject
  ): AsyncCall[JsObject] = wrapCall(_.addAgentEnvironmentFileCall(environmentId, file))

  ///////////////////
  // Responses API //
  ///////////////////

  override def createModelResponse(
    inputs: Inputs,
    settings: CreateModelResponseSettings
  ): Future[Response] = wrap(
    _.createModelResponse(inputs, settings)
  )

  override def createModelResponseCall(
    inputs: Inputs,
    settings: CreateModelResponseSettings
  ): AsyncCall[Response] = wrapCall(
    _.createModelResponseCall(inputs, settings)
  )

  override def getModelResponse(
    responseId: String,
    include: Seq[String]
  ): Future[Response] = wrap(
    _.getModelResponse(responseId, include)
  )

  override def getModelResponseCall(
    responseId: String,
    include: Seq[String]
  ): AsyncCall[Response] = wrapCall(
    _.getModelResponseCall(responseId, include)
  )

  override def deleteModelResponse(
    responseId: String
  ): Future[ResponsesAPIDeleteResponse] = wrap(
    _.deleteModelResponse(responseId)
  )

  override def deleteModelResponseCall(
    responseId: String
  ): AsyncCall[ResponsesAPIDeleteResponse] = wrapCall(
    _.deleteModelResponseCall(responseId)
  )

  override def cancelModelResponse(
    responseId: String
  ): Future[Response] = wrap(
    _.cancelModelResponse(responseId)
  )

  override def cancelModelResponseCall(
    responseId: String
  ): AsyncCall[Response] = wrapCall(
    _.cancelModelResponseCall(responseId)
  )

  override def getModelResponseInputTokenCounts(
    inputs: Inputs,
    settings: GetInputTokensCountSettings
  ): Future[InputTokensCount] = wrap(
    _.getModelResponseInputTokenCounts(inputs, settings)
  )

  override def getModelResponseInputTokenCountsCall(
    inputs: Inputs,
    settings: GetInputTokensCountSettings
  ): AsyncCall[InputTokensCount] = wrapCall(
    _.getModelResponseInputTokenCountsCall(inputs, settings)
  )

  override def listModelResponseInputItems(
    responseId: String,
    after: Option[String],
    before: Option[String],
    include: Seq[String],
    limit: Option[Int],
    order: Option[SortOrder]
  ): Future[InputItemsResponse] = wrap(
    _.listModelResponseInputItems(responseId, after, before, include, limit, order)
  )

  /////////////

  override def listModelResponseInputItemsCall(
    responseId: String,
    after: Option[String],
    before: Option[String],
    include: Seq[String],
    limit: Option[Int],
    order: Option[SortOrder]
  ): AsyncCall[InputItemsResponse] = wrapCall(
    _.listModelResponseInputItemsCall(responseId, after, before, include, limit, order)
  )

  /////////////
  // Graders //
  /////////////

  override def runGrader(
    grader: Grader,
    modelSample: String,
    item: Map[String, Any]
  ): Future[String] = wrap(
    _.runGrader(grader, modelSample, item)
  )

  override def runGraderCall(
    grader: Grader,
    modelSample: String,
    item: Map[String, Any]
  ): AsyncCall[String] = wrapCall(
    _.runGraderCall(grader, modelSample, item)
  )

  override def validateGrader(grader: Grader): Future[Grader] = wrap(
    _.validateGrader(grader)
  )

  ////////////////////////////////

  override def validateGraderCall(
    grader: Grader
  ): AsyncCall[Grader] = wrapCall(
    _.validateGraderCall(grader)
  )

  ////////////////////////////////
  // Chat-completion batch (full service carries it via OpenAIChatCompletionBatchService)
  ////////////////////////////////

  override def createChatCompletionBatch(
    requests: Seq[ChatCompletionBatchRequest],
    settings: CreateChatCompletionSettings
  ): Future[ChatCompletionBatchInfo] = wrap(
    _.createChatCompletionBatch(requests, settings)
  )

  override def createChatCompletionBatchCall(
    requests: Seq[ChatCompletionBatchRequest],
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatCompletionBatchInfo] = wrapCall(
    _.createChatCompletionBatchCall(requests, settings)
  )

  override def getChatCompletionBatch(
    batchId: String,
    model: String
  ): Future[ChatCompletionBatchInfo] = wrap(
    _.getChatCompletionBatch(batchId, model)
  )

  override def getChatCompletionBatchCall(
    batchId: String,
    model: String
  ): AsyncCall[ChatCompletionBatchInfo] = wrapCall(
    _.getChatCompletionBatchCall(batchId, model)
  )

  override def retrieveChatCompletionBatchResults(
    batchId: String,
    model: String
  ): Future[Seq[ChatCompletionBatchResultItem]] = wrap(
    _.retrieveChatCompletionBatchResults(batchId, model)
  )

  override def retrieveChatCompletionBatchResultsCall(
    batchId: String,
    model: String
  ): AsyncCall[Seq[ChatCompletionBatchResultItem]] = wrapCall(
    _.retrieveChatCompletionBatchResultsCall(batchId, model)
  )

  override def cancelChatCompletionBatch(
    batchId: String,
    model: String
  ): Future[ChatCompletionBatchInfo] = wrap(
    _.cancelChatCompletionBatch(batchId, model)
  )

  override def cancelChatCompletionBatchCall(
    batchId: String,
    model: String
  ): AsyncCall[ChatCompletionBatchInfo] = wrapCall(
    _.cancelChatCompletionBatchCall(batchId, model)
  )

  override def deleteChatCompletionBatch(
    batchId: String,
    model: String
  ): Future[Unit] = wrap(
    _.deleteChatCompletionBatch(batchId, model)
  )

  override def deleteChatCompletionBatchCall(
    batchId: String,
    model: String
  ): AsyncCall[Unit] = wrapCall(
    _.deleteChatCompletionBatchCall(batchId, model)
  )
}

private class OpenAICoreServiceWrapperImpl(
  val delegate: CloseableServiceWrapper[OpenAICoreService]
) extends OpenAICoreServiceWrapper

private class OpenAICoreServiceExtWrapperImpl(
  val delegate: ChatCompletionCloseableServiceWrapper[OpenAICoreService]
) extends OpenAICoreServiceWrapper
    with DelegatedChatCompletionCloseableServiceWrapper[OpenAICoreService]

private class OpenAICoreServiceBatchExtWrapperImpl(
  val delegate: ChatCompletionBatchCloseableServiceWrapper[OpenAICoreService]
) extends OpenAICoreServiceWrapper
    with DelegatedChatCompletionBatchCloseableServiceWrapper[OpenAICoreService]

trait OpenAICoreServiceWrapper
    extends DelegatedCloseableServiceWrapper[OpenAICoreService, CloseableServiceWrapper[
      OpenAICoreService
    ]]
    with OpenAIChatCompletionServiceWrapper
    with OpenAICoreService {

  override def listModels: Future[Seq[ModelInfo]] = wrap(
    _.listModels
  )

  override def listModelsCall: AsyncCall[Seq[ModelInfo]] = wrapCall(
    _.listModelsCall
  )

  override def createCompletion(
    prompt: String,
    settings: CreateCompletionSettings
  ): Future[TextCompletionResponse] = wrap(
    _.createCompletion(prompt, settings)
  )

  override def createCompletionCall(
    prompt: String,
    settings: CreateCompletionSettings
  ): AsyncCall[TextCompletionResponse] = wrapCall(
    _.createCompletionCall(prompt, settings)
  )

  override def createEmbeddings(
    input: Seq[String],
    settings: CreateEmbeddingsSettings
  ): Future[EmbeddingResponse] = wrap(
    _.createEmbeddings(input, settings)
  )

  override def createEmbeddingsCall(
    input: Seq[String],
    settings: CreateEmbeddingsSettings
  ): AsyncCall[EmbeddingResponse] = wrapCall(
    _.createEmbeddingsCall(input, settings)
  )
}

private class OpenAIChatCompletionServiceWrapperImpl(
  val delegate: CloseableServiceWrapper[OpenAIChatCompletionService]
) extends OpenAIChatCompletionServiceWrapper

private class OpenAIChatCompletionServiceExtWrapperImpl(
  val delegate: ChatCompletionCloseableServiceWrapper[OpenAIChatCompletionService]
) extends OpenAIChatCompletionServiceWrapper
    with DelegatedChatCompletionCloseableServiceWrapper[OpenAIChatCompletionService]

private class OpenAIChatCompletionServiceBatchExtWrapperImpl(
  val delegate: ChatCompletionBatchCloseableServiceWrapper[OpenAIChatCompletionService]
) extends OpenAIChatCompletionServiceWrapper
    with DelegatedChatCompletionBatchCloseableServiceWrapper[OpenAIChatCompletionService]

trait OpenAIChatCompletionServiceWrapper
    extends DelegatedCloseableServiceWrapper[
      OpenAIChatCompletionService,
      CloseableServiceWrapper[OpenAIChatCompletionService]
    ]
    with OpenAIChatCompletionService {

  override def createChatCompletion(
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings
  ): Future[ChatCompletionResponse] = wrap(
    _.createChatCompletion(messages, settings)
  )

  override def createChatCompletionCall(
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatCompletionResponse] = wrapCall(
    _.createChatCompletionCall(messages, settings)
  )

  override def createChatToolCompletion(
    messages: Seq[BaseMessage],
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String],
    settings: CreateChatCompletionSettings
  ): Future[ChatToolCompletionResponse] = wrap(
    _.createChatToolCompletion(messages, tools, responseToolChoice, settings)
  )

  override def createChatToolCompletionCall(
    messages: Seq[BaseMessage],
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String],
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatToolCompletionResponse] = wrapCall(
    _.createChatToolCompletionCall(messages, tools, responseToolChoice, settings)
  )
}
