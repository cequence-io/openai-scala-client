package io.cequence.openaiscala.anthropic.service.impl

import io.cequence.wsclient.stream.AsyncCall

import io.cequence.openaiscala.service.{PathSegment, StreamingConsts}
import io.cequence.wsclient.stream.{AsyncStream, Bytes}
import io.cequence.openaiscala.anthropic.domain.{
  FileDeleteResponse,
  FileListResponse,
  FileMetadata,
  ListMessageBatchesResponse,
  Message,
  MessageBatch,
  MessageBatchDeleteResponse,
  MessageBatchIndividualResponse,
  MessageBatchRequest
}
import io.cequence.openaiscala.anthropic.domain.response.{
  ContentBlockDelta,
  CreateMessageResponse,
  MessageStreamEvent
}
import io.cequence.openaiscala.anthropic.domain.OutputFormat
import io.cequence.openaiscala.anthropic.domain.managedagents.{
  Agent,
  Deployment,
  DeploymentRun,
  Environment,
  EnvironmentDeleteResponse,
  PagedResponse,
  SelfHostedWork,
  Session,
  SessionDeleteResponse,
  SessionEvent,
  SessionEventEnvelope,
  SessionResource,
  SessionStatus,
  SessionThread,
  Credential,
  Memory,
  MemoryEntry,
  MemoryStore,
  MemoryVersion,
  MemoryVersionOperation,
  MemoryView,
  Vault,
  WorkHeartbeatResponse,
  WorkQueueStats
}
import io.cequence.openaiscala.anthropic.domain.settings.{
  AnthropicCreateAgentSettings,
  AnthropicCreateCredentialSettings,
  AnthropicCreateDeploymentSettings,
  AnthropicCreateEnvironmentSettings,
  AnthropicCreateMemoryStoreSettings,
  AnthropicCreateMessageSettings,
  AnthropicCreateSessionSettings,
  AnthropicCreateVaultSettings,
  AnthropicUpdateAgentSettings,
  AnthropicUpdateCredentialSettings,
  AnthropicUpdateDeploymentSettings,
  AnthropicUpdateEnvironmentSettings,
  AnthropicUpdateMemoryStoreSettings,
  AnthropicUpdateSessionSettings,
  AnthropicUpdateVaultSettings,
  OutputConfig
}
import io.cequence.openaiscala.domain.JsonSchema
import io.cequence.openaiscala.anthropic.domain.skills.{
  DeleteSkillResponse,
  DeleteSkillVersionResponse,
  ListSkillVersionsResponse,
  ListSkillsResponse,
  Skill,
  SkillSource,
  SkillVersion
}
import io.cequence.wsclient.ResponseImplicits.JsonSafeOps
import play.api.libs.json.{JsObject, JsString, JsValue}

import java.io.File
import scala.concurrent.Future

/**
 * Anthropic-on-Bedrock service implementation. Speaks the Anthropic Messages API over AWS
 * Bedrock's `model/{modelId}/invoke` and `invoke-with-response-stream` endpoints.
 *
 * Auth is dispatched in [[createSignatureHeaders]] based on [[BedrockConnectionSettings]]:
 *   - if `bearerToken` is set, SigV4 is bypassed and the token is sent as `Authorization:
 *     Bearer <token>`;
 *   - otherwise the request is SigV4-signed with `accessKey`/`secretKey`/`region`, plus
 *     `X-Amz-Security-Token` when `sessionToken` is set.
 *
 * The Skills and Files APIs are not exposed by Bedrock and fail with
 * `UnsupportedOperationException`.
 */
private[service] trait AnthropicBedrockServiceImpl extends Anthropic with BedrockAuthHelper {

  override protected type PEP = String
  override protected type PT = Param

  // the model id (an id, an inference profile id or an ARN) is ONE path segment
  private def invokeEndpoint(model: String) = s"model/${PathSegment(model)}/invoke"
  private def invokeWithResponseStreamEndpoint(model: String) =
    s"model/${PathSegment(model)}/invoke-with-response-stream"

  // the path SigV4 signs: the segment as sent (already encoded once) encoded once more, as
  // for any non-S3 AWS service - the same as the Bedrock batch-job paths
  private def invokeSigningEndpoint(model: String) =
    s"model/${rfc3986Encode(PathSegment(model))}/invoke"
  private def invokeWithResponseStreamSigningEndpoint(model: String) =
    s"model/${rfc3986Encode(PathSegment(model))}/invoke-with-response-stream"
  private val serviceName = "bedrock"

  private val bedrockAnthropicVersion = "bedrock-2023-05-31"

  override def createMessage(
    messages: Seq[Message],
    settings: AnthropicCreateMessageSettings
  ): Future[CreateMessageResponse] =
    createMessageCall(messages, settings).toFuture

  override def createMessageCall(
    messages: Seq[Message],
    settings: AnthropicCreateMessageSettings
  ): AsyncCall[CreateMessageResponse] =
    AsyncCall.defer {
      val bedrockSettings = relocateOutputFormatToOutputConfig(settings)
      val coreBodyParams =
        createBodyParamsForMessageCreation(
          messages,
          bedrockSettings,
          stream = None,
          ignoreModel = true,
          ignoreOutputFormat = true
        )
      val bodyParams =
        coreBodyParams :+ (Param.anthropic_version -> Some(JsString(bedrockAnthropicVersion)))

      val jsBodyObject = toJsBodyObject(paramTuplesToStrings(bodyParams))
      val endpoint = invokeEndpoint(settings.model)
      val signingEndpoint = invokeSigningEndpoint(settings.model)

      val extraSignatureHeaders = createSignatureHeaders(
        "POST",
        createURL(Some(signingEndpoint)),
        headers = requestContext.authHeaders,
        jsBodyObject
      )

      val extraSkillsHeaders = if (settings.container.isDefined) skillHeaders else Nil

      execPOSTCall(
        endpoint,
        bodyParams = bodyParams,
        extraHeaders = extraSignatureHeaders ++ extraSkillsHeaders
      ).map(
        _.asSafeJson[CreateMessageResponse]
      )
    }

  private def streamMessageEvents(
    messages: Seq[Message],
    settings: AnthropicCreateMessageSettings
  ): AsyncStream[MessageStreamEvent] = PathSegment.inSource {
    val bedrockSettings = relocateOutputFormatToOutputConfig(settings)
    val coreBodyParams =
      createBodyParamsForMessageCreation(
        messages,
        bedrockSettings,
        stream = None,
        ignoreModel = true,
        ignoreOutputFormat = true
      )
    val bodyParams =
      coreBodyParams :+ (Param.anthropic_version -> Some(JsString(bedrockAnthropicVersion)))

    val stringParams = paramTuplesToStrings(bodyParams)
    val jsBodyObject = toJsBodyObject(stringParams)
    val endpoint = invokeWithResponseStreamEndpoint(settings.model)
    val signingEndpoint = invokeWithResponseStreamSigningEndpoint(settings.model)

    val extraSkillsHeaders = if (settings.container.isDefined) skillHeaders else Nil

    // signed per run: a SigV4 signature carries its timestamp, so a stream run again later
    // (a retry) must not reuse the first run's headers
    AsyncStream.defer {
      val extraHeaders = createSignatureHeaders(
        "POST",
        createURL(Some(signingEndpoint)),
        headers = requestContext.authHeaders,
        jsBodyObject
      )

      execRawStream(
        endpoint,
        "POST",
        bodyParams = bodyParams,
        extraHeaders = extraHeaders ++ extraSkillsHeaders
      ).via(StreamingConsts.framing(":content-type")) // server-tool result blocks can be large
        .via(AwsEventStreamEventParser.pipe) // parse frames into JSON with "bytes"
        .collect { case Some(x) => x }
        .via(AwsEventStreamBytesDecoder.pipe) // decode the "bytes" payload
        .map(parseStreamEvent)
    }
  }

  override def createMessageStreamedEvents(
    messages: Seq[Message],
    settings: AnthropicCreateMessageSettings
  ): AsyncStream[MessageStreamEvent] =
    streamMessageEvents(messages, settings)

  override def createMessageStreamed(
    messages: Seq[Message],
    settings: AnthropicCreateMessageSettings
  ): AsyncStream[ContentBlockDelta] =
    streamMessageEvents(messages, settings).collect {
      case MessageStreamEvent.ContentBlockDeltaEvent(delta) => delta
    }

  // Bedrock structured outputs live under `output_config.format` (not the top-level
  // `output_format` field used by the direct Anthropic API). Move the JSON schema across
  // and apply the standard additionalProperties=false default.
  private def relocateOutputFormatToOutputConfig(
    settings: AnthropicCreateMessageSettings
  ): AnthropicCreateMessageSettings =
    settings.output_format match {
      case Some(OutputFormat.JsonSchemaFormat(schema)) =>
        val cleaned = OutputFormat.JsonSchemaFormat(
          JsonSchema.setAdditionalPropertiesToFalse(schema)
        )
        val mergedOutputConfig = settings.output_config match {
          case Some(cfg) => cfg.copy(format = Some(cleaned))
          case None      => OutputConfig(format = Some(cleaned))
        }
        settings.copy(
          output_format = None,
          output_config = Some(mergedOutputConfig)
        )
      case None => settings
    }

  protected def createSignatureHeaders(
    method: String,
    url: String,
    headers: Seq[(String, String)],
    body: JsValue
  ): Seq[(String, String)] = {
    val connectionSettings = connectionInfo

    connectionSettings.bearerToken match {
      case Some(token) =>
        // Bedrock API key - skip SigV4 entirely.
        headers :+ ("Authorization" -> s"Bearer $token")

      case None =>
        addAuthHeaders(
          method,
          url,
          headers.toMap,
          engine.renderJsonBody(body),
          accessKey = connectionSettings.accessKey,
          secretKey = connectionSettings.secretKey,
          region = connectionSettings.region,
          service = serviceName,
          sessionToken = connectionSettings.sessionToken
        ).toSeq
    }
  }

  // Skills API is not supported in Bedrock
  override def createSkill(
    displayTitle: Option[String],
    files: Seq[(File, String)]
  ): Future[Skill] =
    createSkillCall(displayTitle, files).toFuture

  override def createSkillCall(
    displayTitle: Option[String],
    files: Seq[(File, String)]
  ): AsyncCall[Skill] =
    AsyncCall.defer {
      AsyncCall.failed(
        new UnsupportedOperationException("Skills API is not supported in Anthropic Bedrock")
      )
    }

  override def listSkills(
    page: Option[String],
    limit: Option[Int],
    source: Option[SkillSource]
  ): Future[ListSkillsResponse] =
    listSkillsCall(page, limit, source).toFuture

  override def listSkillsCall(
    page: Option[String],
    limit: Option[Int],
    source: Option[SkillSource]
  ): AsyncCall[ListSkillsResponse] =
    AsyncCall.defer {
      AsyncCall.failed(
        new UnsupportedOperationException("Skills API is not supported in Anthropic Bedrock")
      )
    }

  override def getSkill(skillId: String): Future[Skill] =
    getSkillCall(skillId).toFuture

  override def getSkillCall(
    skillId: String
  ): AsyncCall[Skill] =
    AsyncCall.defer {
      AsyncCall.failed(
        new UnsupportedOperationException("Skills API is not supported in Anthropic Bedrock")
      )
    }

  override def deleteSkill(skillId: String): Future[DeleteSkillResponse] =
    deleteSkillCall(skillId).toFuture

  override def deleteSkillCall(
    skillId: String
  ): AsyncCall[DeleteSkillResponse] =
    AsyncCall.defer {
      AsyncCall.failed(
        new UnsupportedOperationException("Skills API is not supported in Anthropic Bedrock")
      )
    }

  override def createSkillVersion(
    skillId: String,
    files: Seq[(File, String)]
  ): Future[SkillVersion] =
    createSkillVersionCall(skillId, files).toFuture

  override def createSkillVersionCall(
    skillId: String,
    files: Seq[(File, String)]
  ): AsyncCall[SkillVersion] =
    AsyncCall.defer {
      AsyncCall.failed(
        new UnsupportedOperationException("Skills API is not supported in Anthropic Bedrock")
      )
    }

  override def listSkillVersions(
    skillId: String,
    page: Option[String],
    limit: Option[Int]
  ): Future[ListSkillVersionsResponse] =
    listSkillVersionsCall(skillId, page, limit).toFuture

  override def listSkillVersionsCall(
    skillId: String,
    page: Option[String],
    limit: Option[Int]
  ): AsyncCall[ListSkillVersionsResponse] =
    AsyncCall.defer {
      AsyncCall.failed(
        new UnsupportedOperationException("Skills API is not supported in Anthropic Bedrock")
      )
    }

  override def getSkillVersion(
    skillId: String,
    version: String
  ): Future[SkillVersion] =
    getSkillVersionCall(skillId, version).toFuture

  override def getSkillVersionCall(
    skillId: String,
    version: String
  ): AsyncCall[SkillVersion] =
    AsyncCall.defer {
      AsyncCall.failed(
        new UnsupportedOperationException("Skills API is not supported in Anthropic Bedrock")
      )
    }

  override def deleteSkillVersion(
    skillId: String,
    version: String
  ): Future[DeleteSkillVersionResponse] =
    deleteSkillVersionCall(skillId, version).toFuture

  override def deleteSkillVersionCall(
    skillId: String,
    version: String
  ): AsyncCall[DeleteSkillVersionResponse] =
    AsyncCall.defer {
      AsyncCall.failed(
        new UnsupportedOperationException("Skills API is not supported in Anthropic Bedrock")
      )
    }

  override def createFile(
    file: File,
    filename: Option[String] = None
  ): Future[FileMetadata] =
    createFileCall(file, filename).toFuture

  override def createFileCall(
    file: File,
    filename: Option[String]
  ): AsyncCall[FileMetadata] =
    AsyncCall.defer {
      AsyncCall.failed(
        new UnsupportedOperationException("Files API is not supported in Anthropic Bedrock")
      )
    }

  override def listFiles(
    beforeId: Option[String] = None,
    afterId: Option[String] = None,
    limit: Option[Int] = None
  ): Future[FileListResponse] =
    listFilesCall(beforeId, afterId, limit).toFuture

  override def listFilesCall(
    beforeId: Option[String],
    afterId: Option[String],
    limit: Option[Int]
  ): AsyncCall[FileListResponse] =
    AsyncCall.defer {
      AsyncCall.failed(
        new UnsupportedOperationException("Files API is not supported in Anthropic Bedrock")
      )
    }

  override def getFileMetadata(fileId: String): Future[Option[FileMetadata]] =
    getFileMetadataCall(fileId).toFuture

  override def getFileMetadataCall(
    fileId: String
  ): AsyncCall[Option[FileMetadata]] =
    AsyncCall.defer {
      AsyncCall.failed(
        new UnsupportedOperationException("Files API is not supported in Anthropic Bedrock")
      )
    }

  override def downloadFile(fileId: String): Future[Option[AsyncStream[Bytes]]] =
    downloadFileCall(fileId).toFuture

  override def downloadFileCall(
    fileId: String
  ): AsyncCall[Option[AsyncStream[Bytes]]] =
    AsyncCall.defer {
      AsyncCall.failed(
        new UnsupportedOperationException("Files API is not supported in Anthropic Bedrock")
      )
    }

  override def deleteFile(fileId: String): Future[FileDeleteResponse] =
    deleteFileCall(fileId).toFuture

  override def deleteFileCall(
    fileId: String
  ): AsyncCall[FileDeleteResponse] =
    AsyncCall.defer {
      AsyncCall.failed(
        new UnsupportedOperationException("Files API is not supported in Anthropic Bedrock")
      )
    }

  // Message Batches — not available on Bedrock (use Bedrock's own batch inference instead)

  private def messageBatchesUnsupported[T]: AsyncCall[T] =
    AsyncCall.failed(
      new UnsupportedOperationException(
        "Message Batches API is not supported in Anthropic Bedrock"
      )
    )

  override def createMessageBatch(
    requests: Seq[MessageBatchRequest]
  ): Future[MessageBatch] =
    createMessageBatchCall(requests).toFuture

  override def createMessageBatchCall(
    requests: Seq[MessageBatchRequest]
  ): AsyncCall[MessageBatch] =
    AsyncCall.defer {
      messageBatchesUnsupported
    }

  override def getMessageBatch(batchId: String): Future[MessageBatch] =
    getMessageBatchCall(batchId).toFuture

  override def getMessageBatchCall(
    batchId: String
  ): AsyncCall[MessageBatch] =
    AsyncCall.defer {
      messageBatchesUnsupported
    }

  override def listMessageBatches(
    limit: Option[Int],
    beforeId: Option[String],
    afterId: Option[String]
  ): Future[ListMessageBatchesResponse] =
    listMessageBatchesCall(limit, beforeId, afterId).toFuture

  override def listMessageBatchesCall(
    limit: Option[Int],
    beforeId: Option[String],
    afterId: Option[String]
  ): AsyncCall[ListMessageBatchesResponse] =
    AsyncCall.defer {
      messageBatchesUnsupported
    }

  override def streamMessageBatchResults(
    batchId: String
  ): AsyncStream[MessageBatchIndividualResponse] =
    AsyncStream.failed(
      new UnsupportedOperationException(
        "Message Batches API is not supported in Anthropic Bedrock"
      )
    )

  override def retrieveMessageBatchResults(
    batchId: String
  ): Future[Seq[MessageBatchIndividualResponse]] =
    retrieveMessageBatchResultsCall(batchId).toFuture

  override def retrieveMessageBatchResultsCall(
    batchId: String
  ): AsyncCall[Seq[MessageBatchIndividualResponse]] =
    AsyncCall.defer {
      messageBatchesUnsupported
    }

  override def cancelMessageBatch(batchId: String): Future[MessageBatch] =
    cancelMessageBatchCall(batchId).toFuture

  override def cancelMessageBatchCall(
    batchId: String
  ): AsyncCall[MessageBatch] =
    AsyncCall.defer {
      messageBatchesUnsupported
    }

  override def deleteMessageBatch(
    batchId: String
  ): Future[MessageBatchDeleteResponse] =
    deleteMessageBatchCall(batchId).toFuture

  override def deleteMessageBatchCall(
    batchId: String
  ): AsyncCall[MessageBatchDeleteResponse] =
    AsyncCall.defer {
      messageBatchesUnsupported
    }

  // Managed Agents — not available on Bedrock

  private def managedAgentsUnsupported[T]: AsyncCall[T] =
    AsyncCall.failed(
      new UnsupportedOperationException(
        "Managed Agents API is not supported in Anthropic Bedrock"
      )
    )

  override def createAgent(
    settings: AnthropicCreateAgentSettings
  ): Future[Agent] =
    createAgentCall(settings).toFuture

  override def createAgentCall(
    settings: AnthropicCreateAgentSettings
  ): AsyncCall[Agent] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def listAgents(
    limit: Option[Int],
    page: Option[String],
    createdAtGte: Option[String],
    createdAtLte: Option[String],
    includeArchived: Option[Boolean]
  ): Future[PagedResponse[Agent]] =
    listAgentsCall(limit, page, createdAtGte, createdAtLte, includeArchived).toFuture

  override def listAgentsCall(
    limit: Option[Int],
    page: Option[String],
    createdAtGte: Option[String],
    createdAtLte: Option[String],
    includeArchived: Option[Boolean]
  ): AsyncCall[PagedResponse[Agent]] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def getAgent(
    agentId: String,
    version: Option[Int]
  ): Future[Agent] =
    getAgentCall(agentId, version).toFuture

  override def getAgentCall(
    agentId: String,
    version: Option[Int]
  ): AsyncCall[Agent] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def updateAgent(
    agentId: String,
    settings: AnthropicUpdateAgentSettings
  ): Future[Agent] =
    updateAgentCall(agentId, settings).toFuture

  override def updateAgentCall(
    agentId: String,
    settings: AnthropicUpdateAgentSettings
  ): AsyncCall[Agent] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def archiveAgent(agentId: String): Future[Agent] =
    archiveAgentCall(agentId).toFuture

  override def archiveAgentCall(
    agentId: String
  ): AsyncCall[Agent] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def listAgentVersions(
    agentId: String,
    limit: Option[Int],
    page: Option[String]
  ): Future[PagedResponse[Agent]] =
    listAgentVersionsCall(agentId, limit, page).toFuture

  override def listAgentVersionsCall(
    agentId: String,
    limit: Option[Int],
    page: Option[String]
  ): AsyncCall[PagedResponse[Agent]] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def createEnvironment(
    settings: AnthropicCreateEnvironmentSettings
  ): Future[Environment] =
    createEnvironmentCall(settings).toFuture

  override def createEnvironmentCall(
    settings: AnthropicCreateEnvironmentSettings
  ): AsyncCall[Environment] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def listEnvironments(
    includeArchived: Option[Boolean],
    limit: Option[Int],
    page: Option[String]
  ): Future[PagedResponse[Environment]] =
    listEnvironmentsCall(includeArchived, limit, page).toFuture

  override def listEnvironmentsCall(
    includeArchived: Option[Boolean],
    limit: Option[Int],
    page: Option[String]
  ): AsyncCall[PagedResponse[Environment]] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def getEnvironment(environmentId: String): Future[Environment] =
    getEnvironmentCall(environmentId).toFuture

  override def getEnvironmentCall(
    environmentId: String
  ): AsyncCall[Environment] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def updateEnvironment(
    environmentId: String,
    settings: AnthropicUpdateEnvironmentSettings
  ): Future[Environment] =
    updateEnvironmentCall(environmentId, settings).toFuture

  override def updateEnvironmentCall(
    environmentId: String,
    settings: AnthropicUpdateEnvironmentSettings
  ): AsyncCall[Environment] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def deleteEnvironment(
    environmentId: String
  ): Future[EnvironmentDeleteResponse] =
    deleteEnvironmentCall(environmentId).toFuture

  override def deleteEnvironmentCall(
    environmentId: String
  ): AsyncCall[EnvironmentDeleteResponse] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def archiveEnvironment(environmentId: String): Future[Environment] =
    archiveEnvironmentCall(environmentId).toFuture

  override def archiveEnvironmentCall(
    environmentId: String
  ): AsyncCall[Environment] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def listWork(
    environmentId: String,
    limit: Option[Int],
    page: Option[String]
  ): Future[PagedResponse[SelfHostedWork]] =
    listWorkCall(environmentId, limit, page).toFuture

  override def listWorkCall(
    environmentId: String,
    limit: Option[Int],
    page: Option[String]
  ): AsyncCall[PagedResponse[SelfHostedWork]] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def getWork(
    environmentId: String,
    workId: String
  ): Future[SelfHostedWork] =
    getWorkCall(environmentId, workId).toFuture

  override def getWorkCall(
    environmentId: String,
    workId: String
  ): AsyncCall[SelfHostedWork] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def pollWork(
    environmentId: String,
    blockMs: Option[Int],
    reclaimOlderThanMs: Option[Int],
    workerId: Option[String]
  ): Future[SelfHostedWork] =
    pollWorkCall(environmentId, blockMs, reclaimOlderThanMs, workerId).toFuture

  override def pollWorkCall(
    environmentId: String,
    blockMs: Option[Int],
    reclaimOlderThanMs: Option[Int],
    workerId: Option[String]
  ): AsyncCall[SelfHostedWork] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def acknowledgeWork(
    environmentId: String,
    workId: String
  ): Future[SelfHostedWork] =
    acknowledgeWorkCall(environmentId, workId).toFuture

  override def acknowledgeWorkCall(
    environmentId: String,
    workId: String
  ): AsyncCall[SelfHostedWork] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def recordWorkHeartbeat(
    environmentId: String,
    workId: String,
    desiredTtlSeconds: Option[Int],
    expectedLastHeartbeat: Option[String]
  ): Future[WorkHeartbeatResponse] =
    recordWorkHeartbeatCall(
      environmentId,
      workId,
      desiredTtlSeconds,
      expectedLastHeartbeat
    ).toFuture

  override def recordWorkHeartbeatCall(
    environmentId: String,
    workId: String,
    desiredTtlSeconds: Option[Int],
    expectedLastHeartbeat: Option[String]
  ): AsyncCall[WorkHeartbeatResponse] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def stopWork(
    environmentId: String,
    workId: String,
    force: Option[Boolean]
  ): Future[SelfHostedWork] =
    stopWorkCall(environmentId, workId, force).toFuture

  override def stopWorkCall(
    environmentId: String,
    workId: String,
    force: Option[Boolean]
  ): AsyncCall[SelfHostedWork] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def updateWork(
    environmentId: String,
    workId: String,
    metadata: Map[String, Option[String]]
  ): Future[SelfHostedWork] =
    updateWorkCall(environmentId, workId, metadata).toFuture

  override def updateWorkCall(
    environmentId: String,
    workId: String,
    metadata: Map[String, Option[String]]
  ): AsyncCall[SelfHostedWork] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def getWorkQueueStats(environmentId: String): Future[WorkQueueStats] =
    getWorkQueueStatsCall(environmentId).toFuture

  override def getWorkQueueStatsCall(
    environmentId: String
  ): AsyncCall[WorkQueueStats] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def createSession(
    settings: AnthropicCreateSessionSettings
  ): Future[Session] =
    createSessionCall(settings).toFuture

  override def createSessionCall(
    settings: AnthropicCreateSessionSettings
  ): AsyncCall[Session] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def listSessions(
    agentId: Option[String],
    agentVersion: Option[Int],
    deploymentId: Option[String],
    memoryStoreId: Option[String],
    statuses: Seq[SessionStatus],
    createdAtGte: Option[String],
    createdAtLte: Option[String],
    order: Option[String],
    includeArchived: Option[Boolean],
    limit: Option[Int],
    page: Option[String]
  ): Future[PagedResponse[Session]] =
    listSessionsCall(
      agentId,
      agentVersion,
      deploymentId,
      memoryStoreId,
      statuses,
      createdAtGte,
      createdAtLte,
      order,
      includeArchived,
      limit,
      page
    ).toFuture

  override def listSessionsCall(
    agentId: Option[String],
    agentVersion: Option[Int],
    deploymentId: Option[String],
    memoryStoreId: Option[String],
    statuses: Seq[SessionStatus],
    createdAtGte: Option[String],
    createdAtLte: Option[String],
    order: Option[String],
    includeArchived: Option[Boolean],
    limit: Option[Int],
    page: Option[String]
  ): AsyncCall[PagedResponse[Session]] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def getSession(sessionId: String): Future[Session] =
    getSessionCall(sessionId).toFuture

  override def getSessionCall(
    sessionId: String
  ): AsyncCall[Session] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def updateSession(
    sessionId: String,
    settings: AnthropicUpdateSessionSettings
  ): Future[Session] =
    updateSessionCall(sessionId, settings).toFuture

  override def updateSessionCall(
    sessionId: String,
    settings: AnthropicUpdateSessionSettings
  ): AsyncCall[Session] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def deleteSession(sessionId: String): Future[SessionDeleteResponse] =
    deleteSessionCall(sessionId).toFuture

  override def deleteSessionCall(
    sessionId: String
  ): AsyncCall[SessionDeleteResponse] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def archiveSession(sessionId: String): Future[Session] =
    archiveSessionCall(sessionId).toFuture

  override def archiveSessionCall(
    sessionId: String
  ): AsyncCall[Session] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def sendSessionEvents(
    sessionId: String,
    events: Seq[SessionEvent]
  ): Future[Unit] =
    sendSessionEventsCall(sessionId, events).toFuture

  override def sendSessionEventsCall(
    sessionId: String,
    events: Seq[SessionEvent]
  ): AsyncCall[Unit] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def listSessionEvents(
    sessionId: String,
    limit: Option[Int],
    page: Option[String]
  ): Future[PagedResponse[SessionEventEnvelope]] =
    listSessionEventsCall(sessionId, limit, page).toFuture

  override def listSessionEventsCall(
    sessionId: String,
    limit: Option[Int],
    page: Option[String]
  ): AsyncCall[PagedResponse[SessionEventEnvelope]] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def streamSessionEvents(
    sessionId: String
  ): AsyncStream[SessionEventEnvelope] =
    AsyncStream.failed(
      new UnsupportedOperationException(
        "Managed Agents API is not supported in Anthropic Bedrock"
      )
    )

  override def subscribeSessionEvents(
    sessionId: String
  ): Future[AsyncStream[SessionEventEnvelope]] =
    subscribeSessionEventsCall(sessionId).toFuture

  override def subscribeSessionEventsCall(
    sessionId: String
  ): AsyncCall[AsyncStream[SessionEventEnvelope]] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def addSessionResource(
    sessionId: String,
    resource: SessionResource
  ): Future[SessionResource] =
    addSessionResourceCall(sessionId, resource).toFuture

  override def addSessionResourceCall(
    sessionId: String,
    resource: SessionResource
  ): AsyncCall[SessionResource] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def listSessionResources(
    sessionId: String,
    limit: Option[Int],
    page: Option[String]
  ): Future[PagedResponse[SessionResource]] =
    listSessionResourcesCall(sessionId, limit, page).toFuture

  override def listSessionResourcesCall(
    sessionId: String,
    limit: Option[Int],
    page: Option[String]
  ): AsyncCall[PagedResponse[SessionResource]] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def getSessionResource(
    sessionId: String,
    resourceId: String
  ): Future[SessionResource] =
    getSessionResourceCall(sessionId, resourceId).toFuture

  override def getSessionResourceCall(
    sessionId: String,
    resourceId: String
  ): AsyncCall[SessionResource] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def updateSessionResource(
    sessionId: String,
    resourceId: String,
    authorizationToken: String
  ): Future[SessionResource] =
    updateSessionResourceCall(sessionId, resourceId, authorizationToken).toFuture

  override def updateSessionResourceCall(
    sessionId: String,
    resourceId: String,
    authorizationToken: String
  ): AsyncCall[SessionResource] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def deleteSessionResource(
    sessionId: String,
    resourceId: String
  ): Future[Unit] =
    deleteSessionResourceCall(sessionId, resourceId).toFuture

  override def deleteSessionResourceCall(
    sessionId: String,
    resourceId: String
  ): AsyncCall[Unit] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def listSessionThreads(
    sessionId: String,
    limit: Option[Int],
    page: Option[String]
  ): Future[PagedResponse[SessionThread]] =
    listSessionThreadsCall(sessionId, limit, page).toFuture

  override def listSessionThreadsCall(
    sessionId: String,
    limit: Option[Int],
    page: Option[String]
  ): AsyncCall[PagedResponse[SessionThread]] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def getSessionThread(
    sessionId: String,
    threadId: String
  ): Future[SessionThread] =
    getSessionThreadCall(sessionId, threadId).toFuture

  override def getSessionThreadCall(
    sessionId: String,
    threadId: String
  ): AsyncCall[SessionThread] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def archiveSessionThread(
    sessionId: String,
    threadId: String
  ): Future[SessionThread] =
    archiveSessionThreadCall(sessionId, threadId).toFuture

  override def archiveSessionThreadCall(
    sessionId: String,
    threadId: String
  ): AsyncCall[SessionThread] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def createDeployment(
    settings: AnthropicCreateDeploymentSettings
  ): Future[Deployment] =
    createDeploymentCall(settings).toFuture

  override def createDeploymentCall(
    settings: AnthropicCreateDeploymentSettings
  ): AsyncCall[Deployment] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def listDeployments(
    agentId: Option[String],
    status: Option[String],
    createdAtGte: Option[String],
    createdAtLte: Option[String],
    includeArchived: Option[Boolean],
    limit: Option[Int],
    page: Option[String]
  ): Future[PagedResponse[Deployment]] =
    listDeploymentsCall(
      agentId,
      status,
      createdAtGte,
      createdAtLte,
      includeArchived,
      limit,
      page
    ).toFuture

  override def listDeploymentsCall(
    agentId: Option[String],
    status: Option[String],
    createdAtGte: Option[String],
    createdAtLte: Option[String],
    includeArchived: Option[Boolean],
    limit: Option[Int],
    page: Option[String]
  ): AsyncCall[PagedResponse[Deployment]] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def getDeployment(deploymentId: String): Future[Deployment] =
    getDeploymentCall(deploymentId).toFuture

  override def getDeploymentCall(
    deploymentId: String
  ): AsyncCall[Deployment] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def updateDeployment(
    deploymentId: String,
    settings: AnthropicUpdateDeploymentSettings
  ): Future[Deployment] =
    updateDeploymentCall(deploymentId, settings).toFuture

  override def updateDeploymentCall(
    deploymentId: String,
    settings: AnthropicUpdateDeploymentSettings
  ): AsyncCall[Deployment] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def archiveDeployment(deploymentId: String): Future[Deployment] =
    archiveDeploymentCall(deploymentId).toFuture

  override def archiveDeploymentCall(
    deploymentId: String
  ): AsyncCall[Deployment] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def pauseDeployment(deploymentId: String): Future[Deployment] =
    pauseDeploymentCall(deploymentId).toFuture

  override def pauseDeploymentCall(
    deploymentId: String
  ): AsyncCall[Deployment] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def unpauseDeployment(deploymentId: String): Future[Deployment] =
    unpauseDeploymentCall(deploymentId).toFuture

  override def unpauseDeploymentCall(
    deploymentId: String
  ): AsyncCall[Deployment] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def runDeployment(deploymentId: String): Future[DeploymentRun] =
    runDeploymentCall(deploymentId).toFuture

  override def runDeploymentCall(
    deploymentId: String
  ): AsyncCall[DeploymentRun] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def listDeploymentRuns(
    deploymentId: String,
    limit: Option[Int],
    page: Option[String]
  ): Future[PagedResponse[DeploymentRun]] =
    listDeploymentRunsCall(deploymentId, limit, page).toFuture

  override def listDeploymentRunsCall(
    deploymentId: String,
    limit: Option[Int],
    page: Option[String]
  ): AsyncCall[PagedResponse[DeploymentRun]] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def createVault(settings: AnthropicCreateVaultSettings): Future[Vault] =
    createVaultCall(settings).toFuture

  override def createVaultCall(
    settings: AnthropicCreateVaultSettings
  ): AsyncCall[Vault] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def listVaults(
    includeArchived: Option[Boolean],
    limit: Option[Int],
    page: Option[String]
  ): Future[PagedResponse[Vault]] =
    listVaultsCall(includeArchived, limit, page).toFuture

  override def listVaultsCall(
    includeArchived: Option[Boolean],
    limit: Option[Int],
    page: Option[String]
  ): AsyncCall[PagedResponse[Vault]] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def getVault(vaultId: String): Future[Vault] =
    getVaultCall(vaultId).toFuture

  override def getVaultCall(
    vaultId: String
  ): AsyncCall[Vault] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def updateVault(
    vaultId: String,
    settings: AnthropicUpdateVaultSettings
  ): Future[Vault] =
    updateVaultCall(vaultId, settings).toFuture

  override def updateVaultCall(
    vaultId: String,
    settings: AnthropicUpdateVaultSettings
  ): AsyncCall[Vault] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def deleteVault(vaultId: String): Future[Unit] =
    deleteVaultCall(vaultId).toFuture

  override def deleteVaultCall(
    vaultId: String
  ): AsyncCall[Unit] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def archiveVault(vaultId: String): Future[Vault] =
    archiveVaultCall(vaultId).toFuture

  override def archiveVaultCall(
    vaultId: String
  ): AsyncCall[Vault] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def createCredential(
    vaultId: String,
    settings: AnthropicCreateCredentialSettings
  ): Future[Credential] =
    createCredentialCall(vaultId, settings).toFuture

  override def createCredentialCall(
    vaultId: String,
    settings: AnthropicCreateCredentialSettings
  ): AsyncCall[Credential] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def listCredentials(
    vaultId: String,
    includeArchived: Option[Boolean],
    limit: Option[Int],
    page: Option[String]
  ): Future[PagedResponse[Credential]] =
    listCredentialsCall(vaultId, includeArchived, limit, page).toFuture

  override def listCredentialsCall(
    vaultId: String,
    includeArchived: Option[Boolean],
    limit: Option[Int],
    page: Option[String]
  ): AsyncCall[PagedResponse[Credential]] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def getCredential(
    vaultId: String,
    credentialId: String
  ): Future[Credential] =
    getCredentialCall(vaultId, credentialId).toFuture

  override def getCredentialCall(
    vaultId: String,
    credentialId: String
  ): AsyncCall[Credential] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def updateCredential(
    vaultId: String,
    credentialId: String,
    settings: AnthropicUpdateCredentialSettings
  ): Future[Credential] =
    updateCredentialCall(vaultId, credentialId, settings).toFuture

  override def updateCredentialCall(
    vaultId: String,
    credentialId: String,
    settings: AnthropicUpdateCredentialSettings
  ): AsyncCall[Credential] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def deleteCredential(
    vaultId: String,
    credentialId: String
  ): Future[Unit] =
    deleteCredentialCall(vaultId, credentialId).toFuture

  override def deleteCredentialCall(
    vaultId: String,
    credentialId: String
  ): AsyncCall[Unit] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def archiveCredential(
    vaultId: String,
    credentialId: String
  ): Future[Credential] =
    archiveCredentialCall(vaultId, credentialId).toFuture

  override def archiveCredentialCall(
    vaultId: String,
    credentialId: String
  ): AsyncCall[Credential] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def mcpOAuthValidateCredential(
    vaultId: String,
    credentialId: String
  ): Future[JsObject] =
    mcpOAuthValidateCredentialCall(vaultId, credentialId).toFuture

  override def mcpOAuthValidateCredentialCall(
    vaultId: String,
    credentialId: String
  ): AsyncCall[JsObject] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def createMemoryStore(
    settings: AnthropicCreateMemoryStoreSettings
  ): Future[MemoryStore] =
    createMemoryStoreCall(settings).toFuture

  override def createMemoryStoreCall(
    settings: AnthropicCreateMemoryStoreSettings
  ): AsyncCall[MemoryStore] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def listMemoryStores(
    includeArchived: Option[Boolean],
    limit: Option[Int],
    page: Option[String]
  ): Future[PagedResponse[MemoryStore]] =
    listMemoryStoresCall(includeArchived, limit, page).toFuture

  override def listMemoryStoresCall(
    includeArchived: Option[Boolean],
    limit: Option[Int],
    page: Option[String]
  ): AsyncCall[PagedResponse[MemoryStore]] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def getMemoryStore(memoryStoreId: String): Future[MemoryStore] =
    getMemoryStoreCall(memoryStoreId).toFuture

  override def getMemoryStoreCall(
    memoryStoreId: String
  ): AsyncCall[MemoryStore] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def updateMemoryStore(
    memoryStoreId: String,
    settings: AnthropicUpdateMemoryStoreSettings
  ): Future[MemoryStore] =
    updateMemoryStoreCall(memoryStoreId, settings).toFuture

  override def updateMemoryStoreCall(
    memoryStoreId: String,
    settings: AnthropicUpdateMemoryStoreSettings
  ): AsyncCall[MemoryStore] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def deleteMemoryStore(memoryStoreId: String): Future[Unit] =
    deleteMemoryStoreCall(memoryStoreId).toFuture

  override def deleteMemoryStoreCall(
    memoryStoreId: String
  ): AsyncCall[Unit] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def archiveMemoryStore(memoryStoreId: String): Future[MemoryStore] =
    archiveMemoryStoreCall(memoryStoreId).toFuture

  override def archiveMemoryStoreCall(
    memoryStoreId: String
  ): AsyncCall[MemoryStore] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def createMemory(
    memoryStoreId: String,
    path: String,
    content: String
  ): Future[Memory] =
    createMemoryCall(memoryStoreId, path, content).toFuture

  override def createMemoryCall(
    memoryStoreId: String,
    path: String,
    content: String
  ): AsyncCall[Memory] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def listMemories(
    memoryStoreId: String,
    pathPrefix: Option[String],
    depth: Option[Int],
    view: Option[MemoryView],
    orderBy: Option[String],
    order: Option[String],
    limit: Option[Int],
    page: Option[String]
  ): Future[PagedResponse[MemoryEntry]] =
    listMemoriesCall(
      memoryStoreId,
      pathPrefix,
      depth,
      view,
      orderBy,
      order,
      limit,
      page
    ).toFuture

  override def listMemoriesCall(
    memoryStoreId: String,
    pathPrefix: Option[String],
    depth: Option[Int],
    view: Option[MemoryView],
    orderBy: Option[String],
    order: Option[String],
    limit: Option[Int],
    page: Option[String]
  ): AsyncCall[PagedResponse[MemoryEntry]] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def getMemory(
    memoryStoreId: String,
    memoryId: String,
    view: Option[MemoryView]
  ): Future[Memory] =
    getMemoryCall(memoryStoreId, memoryId, view).toFuture

  override def getMemoryCall(
    memoryStoreId: String,
    memoryId: String,
    view: Option[MemoryView]
  ): AsyncCall[Memory] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def updateMemory(
    memoryStoreId: String,
    memoryId: String,
    content: Option[String],
    path: Option[String],
    expectedContentSha256: Option[String]
  ): Future[Memory] =
    updateMemoryCall(memoryStoreId, memoryId, content, path, expectedContentSha256).toFuture

  override def updateMemoryCall(
    memoryStoreId: String,
    memoryId: String,
    content: Option[String],
    path: Option[String],
    expectedContentSha256: Option[String]
  ): AsyncCall[Memory] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def deleteMemory(
    memoryStoreId: String,
    memoryId: String,
    expectedContentSha256: Option[String]
  ): Future[Unit] =
    deleteMemoryCall(memoryStoreId, memoryId, expectedContentSha256).toFuture

  override def deleteMemoryCall(
    memoryStoreId: String,
    memoryId: String,
    expectedContentSha256: Option[String]
  ): AsyncCall[Unit] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def listMemoryVersions(
    memoryStoreId: String,
    memoryId: Option[String],
    operation: Option[MemoryVersionOperation],
    limit: Option[Int],
    page: Option[String]
  ): Future[PagedResponse[MemoryVersion]] =
    listMemoryVersionsCall(memoryStoreId, memoryId, operation, limit, page).toFuture

  override def listMemoryVersionsCall(
    memoryStoreId: String,
    memoryId: Option[String],
    operation: Option[MemoryVersionOperation],
    limit: Option[Int],
    page: Option[String]
  ): AsyncCall[PagedResponse[MemoryVersion]] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def getMemoryVersion(
    memoryStoreId: String,
    memoryVersionId: String
  ): Future[MemoryVersion] =
    getMemoryVersionCall(memoryStoreId, memoryVersionId).toFuture

  override def getMemoryVersionCall(
    memoryStoreId: String,
    memoryVersionId: String
  ): AsyncCall[MemoryVersion] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  override def redactMemoryVersion(
    memoryStoreId: String,
    memoryVersionId: String
  ): Future[MemoryVersion] =
    redactMemoryVersionCall(memoryStoreId, memoryVersionId).toFuture

  override def redactMemoryVersionCall(
    memoryStoreId: String,
    memoryVersionId: String
  ): AsyncCall[MemoryVersion] =
    AsyncCall.defer {
      managedAgentsUnsupported
    }

  def connectionInfo: BedrockConnectionSettings
}

/**
 * Connection settings for Anthropic-on-Bedrock. Encodes one of three mutually-exclusive auth
 * modes:
 *
 *   1. Static IAM user — accessKey + secretKey only (long-lived AKIA-prefixed creds). 2. STS
 *      temporary credentials — accessKey + secretKey + sessionToken (the ASIA triple from `aws
 *      sts get-session-token` / `assume-role` / IMDS). 3. Bearer token — bearerToken set;
 *      SigV4 bypassed, accessKey/secretKey ignored.
 *
 * @param accessKey
 *   AWS access key (AKIA for static, ASIA for STS). Ignored when bearerToken is set.
 * @param secretKey
 *   Secret matching accessKey. Ignored when bearerToken is set.
 * @param region
 *   AWS region for Bedrock (e.g. us-east-1, eu-central-1). Required in all modes.
 * @param inferenceProfilePrefix
 *   Optional cross-region inference profile (`eu`, `us`, `global`, ... - with or without its
 *   trailing dot) prepended to the model id at request time when not already present - see
 *   [[withInferenceProfile]].
 * @param sessionToken
 *   STS session token. When set, included as `X-Amz-Security-Token` in SigV4 signed headers.
 *   Must come from the same STS triple as accessKey/secretKey.
 * @param bearerToken
 *   Bedrock API key. When set, SigV4 is skipped entirely and the token is sent as
 *   `Authorization: Bearer <token>`. Mutually exclusive with the SigV4 fields.
 */
case class BedrockConnectionSettings(
  accessKey: String,
  secretKey: String,
  region: String,
  inferenceProfilePrefix: Option[String] = None,
  sessionToken: Option[String] = None,
  bearerToken: Option[String] = None
) {

  // Redacted toString: this settings object is a tempting thing to log/println for debugging,
  // and the default case-class toString would print secretKey, sessionToken and bearerToken
  // (and the full accessKey) verbatim. Only a truncated access key and non-secret fields are
  // shown in full; equality/copy semantics (generated separately by the compiler) are untouched.
  override def toString: String = {
    val redactedAccessKey =
      if (accessKey.length > 4) s"...${accessKey.takeRight(4)}" else "***"

    "BedrockConnectionSettings(" +
      s"accessKey=$redactedAccessKey, " +
      "secretKey=***, " +
      s"region=$region, " +
      s"inferenceProfilePrefix=$inferenceProfilePrefix, " +
      s"sessionToken=${sessionToken.map(_ => "***")}, " +
      s"bearerToken=${bearerToken.map(_ => "***")})"
  }

  /**
   * The model id a request goes out with: the inference profile in front of it - `eu` and
   * `eu.` alike, the dot added when missing (1.4.0 glued the prefix on as it was, so the
   * documented `Some("eu")` sent `euanthropic....`, an invalid id) - unless the id already
   * starts with it.
   */
  def withInferenceProfile(modelId: String): String =
    inferenceProfilePrefix.map(_.trim).filter(_.nonEmpty) match {
      case Some(raw) =>
        val prefix = if (raw.endsWith(".")) raw else raw + "."
        if (modelId.startsWith(prefix)) modelId else prefix + modelId
      case None => modelId
    }
}
