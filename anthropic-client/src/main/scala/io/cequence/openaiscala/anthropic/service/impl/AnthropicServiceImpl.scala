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
  AnthropicUpdateVaultSettings
}
import io.cequence.openaiscala.anthropic.domain.skills.{
  DeleteSkillResponse,
  DeleteSkillVersionResponse,
  ListSkillVersionsResponse,
  ListSkillsResponse,
  Skill,
  SkillSource,
  SkillVersion
}
import io.cequence.wsclient.JsonUtil.JsonOps
import io.cequence.wsclient.ResponseImplicits.JsonSafeOps
import play.api.libs.json.{
  JsArray,
  JsBoolean,
  JsNull,
  JsNumber,
  JsObject,
  JsString,
  JsValue,
  Json
}

import java.io.File
import scala.concurrent.Future

private[service] trait AnthropicServiceImpl extends Anthropic {

  override protected type PEP = EndPoint
  override protected type PT = Param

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
      {
        val bodyParams =
          createBodyParamsForMessageCreation(messages, settings, stream = Some(false))

        execPOSTCall(
          EndPoint.messages,
          bodyParams = bodyParams,
          // message-feature betas + skill headers if a container (with skills) is passed
          extraHeaders = betaHeaders(messageBetas ++ containerBetas(settings))
        ).map(
          _.asSafeJson[CreateMessageResponse]
        )
      }
    }

  // a container (with skills) needs the skills beta
  private def containerBetas(settings: AnthropicCreateMessageSettings): Seq[String] =
    if (settings.container.isDefined)
      skillBetas
    else
      Nil

  private def streamMessageEvents(
    messages: Seq[Message],
    settings: AnthropicCreateMessageSettings
  ): AsyncStream[MessageStreamEvent] = {
    execJsonStream(
      EndPoint.messages,
      "POST",
      bodyParams = createBodyParamsForMessageCreation(messages, settings, stream = Some(true)),
      // message-feature betas + skill headers if a container (with skills) is passed;
      // a frame carries a whole content block start - a server-tool result such as
      // `web_search_tool_result` (21 KB live on 2026-09-10) or a fetched document can be
      // large, hence the shared StreamingConsts.maxFrameLength (ws-client's default is 20 KB)
      extraHeaders = betaHeaders(messageBetas ++ containerBetas(settings))
    ).map(parseStreamEvent)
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

  // ============================================================================
  // Message batches
  // ============================================================================

  override def createMessageBatch(
    requests: Seq[MessageBatchRequest]
  ): Future[MessageBatch] =
    createMessageBatchCall(requests).toFuture

  override def createMessageBatchCall(
    requests: Seq[MessageBatchRequest]
  ): AsyncCall[MessageBatch] =
    AsyncCall.defer {
      {
        require(requests.nonEmpty, "At least one batch request expected.")

        val requestJsons = requests.map { request =>
          val params = JsObject(
            createBodyParamsForMessageCreation(
              request.messages,
              request.settings,
              stream = None
            ).collect { case (param, Some(value)) => param.toString -> value }
          )

          Json.obj("custom_id" -> request.customId, "params" -> params)
        }

        execPOSTBodyCall(
          EndPoint.messageBatches,
          body = Json.obj("requests" -> JsArray(requestJsons)),
          // beta features used inside the batched requests are enabled at the batch level
          extraHeaders = messageBetaHeaders
        ).map(_.asSafeJson[MessageBatch])
      }
    }

  override def getMessageBatch(batchId: String): Future[MessageBatch] =
    getMessageBatchCall(batchId).toFuture

  override def getMessageBatchCall(
    batchId: String
  ): AsyncCall[MessageBatch] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.messageBatches,
        Some(PathSegment(batchId))
      ).map(_.asSafeJson[MessageBatch])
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
      execGETCall(
        EndPoint.messageBatches,
        params = Seq(
          Param.limit -> limit.map(_.toString),
          Param.before_id -> beforeId,
          Param.after_id -> afterId
        )
      ).map(_.asSafeJson[ListMessageBatchesResponse])
    }

  override def streamMessageBatchResults(
    batchId: String
  ): AsyncStream[MessageBatchIndividualResponse] =
    PathSegment.inSource {
      execRawStream(
        EndPoint.messageBatches,
        "GET",
        endPointParam = Some(s"${PathSegment(batchId)}/results")
      ).via(StreamingConsts.framing("\n")) // a line carries a whole message response
        .map(_.utf8String.trim)
        .filter(_.nonEmpty)
        .map(line => Json.parse(line).asSafe[MessageBatchIndividualResponse])
    }

  override def retrieveMessageBatchResults(
    batchId: String
  ): Future[Seq[MessageBatchIndividualResponse]] =
    retrieveMessageBatchResultsCall(batchId).toFuture

  override def retrieveMessageBatchResultsCall(
    batchId: String
  ): AsyncCall[Seq[MessageBatchIndividualResponse]] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.messageBatches,
        Some(s"${PathSegment(batchId)}/results")
      ).map(
        _.string
          .split("\n")
          .toSeq
          .map(_.trim)
          .filter(_.nonEmpty)
          .map(line => Json.parse(line).asSafe[MessageBatchIndividualResponse])
      )
    }

  override def cancelMessageBatch(batchId: String): Future[MessageBatch] =
    cancelMessageBatchCall(batchId).toFuture

  override def cancelMessageBatchCall(
    batchId: String
  ): AsyncCall[MessageBatch] =
    AsyncCall.defer {
      execPOSTCall(
        EndPoint.messageBatches,
        Some(s"${PathSegment(batchId)}/cancel"),
        bodyParams = Nil
      ).map(_.asSafeJson[MessageBatch])
    }

  override def deleteMessageBatch(batchId: String): Future[MessageBatchDeleteResponse] =
    deleteMessageBatchCall(batchId).toFuture

  override def deleteMessageBatchCall(
    batchId: String
  ): AsyncCall[MessageBatchDeleteResponse] =
    AsyncCall.defer {
      execDELETECall(
        EndPoint.messageBatches,
        Some(PathSegment(batchId))
      ).map(_.asSafeJson[MessageBatchDeleteResponse])
    }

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
      {
        require(files.nonEmpty, "At least one file is required to create a skill")

        val fileParams = files.map { case (file, filename) =>
          (Param.files, file, Some(filename))
        }
        val bodyParams = Seq(
          Param.display_title -> displayTitle
        )

        execPOSTMultipartCall(
          EndPoint.skills,
          fileParams = fileParams,
          bodyParams = bodyParams
        ).map(
          _.asSafeJson[Skill]
        )
      }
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
      {
        val queryParams = Seq(
          Param.page -> page,
          Param.limit -> limit.map(_.toString),
          Param.source -> source.map(_.toString)
        )

        execGETCall(
          EndPoint.skills,
          params = queryParams,
          extraHeaders = skillHeaders
        ).map(
          _.asSafeJson[ListSkillsResponse]
        )
      }
    }

  override def getSkill(skillId: String): Future[Skill] =
    getSkillCall(skillId).toFuture

  override def getSkillCall(
    skillId: String
  ): AsyncCall[Skill] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.skills,
        Some(PathSegment(skillId)),
        extraHeaders = skillHeaders
      ).map(
        _.asSafeJson[Skill]
      )
    }

  override def deleteSkill(skillId: String): Future[DeleteSkillResponse] =
    deleteSkillCall(skillId).toFuture

  override def deleteSkillCall(
    skillId: String
  ): AsyncCall[DeleteSkillResponse] =
    AsyncCall.defer {
      execDELETECall(
        EndPoint.skills,
        Some(PathSegment(skillId)),
        extraHeaders = skillHeaders
      ).map(
        _.asSafeJson[DeleteSkillResponse]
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
      require(files.nonEmpty, "At least one file is required to create a skill version")

      val fileParams = files.map { case (file, filename) =>
        (Param.files, file, Some(filename))
      }

      execPOSTMultipartCall(
        EndPoint.skills,
        endPointParam = Some(s"${PathSegment(skillId)}/versions"),
        fileParams = fileParams,
        extraHeaders = skillHeaders
      ).map(
        _.asSafeJson[SkillVersion]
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
      val queryParams = Seq(
        Param.page -> page,
        Param.limit -> limit.map(_.toString)
      )

      execGETCall(
        EndPoint.skills,
        Some(s"${PathSegment(skillId)}/versions"),
        params = queryParams,
        extraHeaders = skillHeaders
      ).map(
        _.asSafeJson[ListSkillVersionsResponse]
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
      execGETCall(
        EndPoint.skills,
        Some(s"${PathSegment(skillId)}/versions/${PathSegment(version)}"),
        extraHeaders = skillHeaders
      ).map(
        _.asSafeJson[SkillVersion]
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
      execDELETECall(
        EndPoint.skills,
        Some(s"${PathSegment(skillId)}/versions/${PathSegment(version)}"),
        extraHeaders = skillHeaders
      ).map(
        _.asSafeJson[DeleteSkillVersionResponse]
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
      {
        val fileParams = Seq(
          (Param.file, file, Some(filename.getOrElse(file.getName)))
        )

        execPOSTMultipartCall(
          EndPoint.files,
          fileParams = fileParams,
          extraHeaders = fileBetaHeaders
        ).map(
          _.asSafeJson[FileMetadata]
        )
      }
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
      {
        val queryParams = Seq(
          Param.before_id -> beforeId,
          Param.after_id -> afterId,
          Param.limit -> limit.map(_.toString)
        )

        execGETCall(
          EndPoint.files,
          params = queryParams,
          extraHeaders = fileBetaHeaders
        ).map(
          _.asSafeJson[FileListResponse]
        )
      }
    }

  override def getFileMetadata(
    fileId: String
  ): Future[Option[FileMetadata]] =
    getFileMetadataCall(fileId).toFuture

  override def getFileMetadataCall(
    fileId: String
  ): AsyncCall[Option[FileMetadata]] =
    AsyncCall.defer {
      execGETRichCall(
        EndPoint.files,
        Some(PathSegment(fileId)),
        extraHeaders = fileBetaHeaders
      ).map { response =>
        handleNotFoundAndError(response).map(
          _.asSafeJson[FileMetadata]
        )
      }
    }

  override def downloadFile(
    fileId: String
  ): Future[Option[AsyncStream[Bytes]]] =
    downloadFileCall(fileId).toFuture

  override def downloadFileCall(
    fileId: String
  ): AsyncCall[Option[AsyncStream[Bytes]]] =
    AsyncCall.defer {
      streamDownloadCall(
        EndPoint.files,
        "GET",
        Some(s"${PathSegment(fileId)}/content"),
        extraHeaders = fileBetaHeaders
      )
    }

  override def deleteFile(
    fileId: String
  ): Future[FileDeleteResponse] =
    deleteFileCall(fileId).toFuture

  override def deleteFileCall(
    fileId: String
  ): AsyncCall[FileDeleteResponse] =
    AsyncCall.defer {
      execDELETECall(
        EndPoint.files,
        Some(PathSegment(fileId)),
        extraHeaders = fileBetaHeaders
      ).map(
        _.asSafeJson[FileDeleteResponse]
      )
    }

  // ============================================================================
  // Managed Agents — agents
  // ============================================================================

  override def createAgent(
    settings: AnthropicCreateAgentSettings
  ): Future[Agent] =
    createAgentCall(settings).toFuture

  override def createAgentCall(
    settings: AnthropicCreateAgentSettings
  ): AsyncCall[Agent] =
    AsyncCall.defer {
      {
        val bodyParams: Seq[(Param, Option[JsValue])] = Seq(
          Param.name -> Some(JsString(settings.name)),
          Param.model -> Some(Json.toJson(settings.model)),
          Param.description -> settings.description.map(JsString),
          Param.system -> settings.system.map(JsString),
          Param.tools -> optSeq(settings.tools),
          Param.mcp_servers -> optSeq(settings.mcpServers),
          Param.skills -> optSeq(settings.skills),
          Param.metadata -> (if (settings.metadata.nonEmpty)
                               Some(Json.toJson(settings.metadata))
                             else None),
          Param.multiagent -> settings.multiagent.map(Json.toJson(_))
        )

        execPOSTCall(
          EndPoint.agents,
          bodyParams = bodyParams,
          extraHeaders = managedAgentsHeaders
        ).map(_.asSafeJson[Agent])
      }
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
      {
        val queryParams = Seq(
          Param.limit -> limit.map(_.toString),
          Param.page -> page,
          Param.created_at_gte -> createdAtGte,
          Param.created_at_lte -> createdAtLte,
          Param.include_archived -> includeArchived.map(_.toString)
        )

        execGETCall(
          EndPoint.agents,
          params = queryParams,
          extraHeaders = managedAgentsHeaders
        ).map(_.asSafeJson[PagedResponse[Agent]])
      }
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
      execGETCall(
        EndPoint.agents,
        Some(PathSegment(agentId)),
        params = Seq(Param.version -> version.map(_.toString)),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Agent])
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
      val bodyParams: Seq[(Param, Option[JsValue])] = Seq(
        Param.version -> Some(JsNumber(settings.version)),
        Param.name -> settings.name.map(JsString),
        Param.description -> settings.description.map(JsString),
        Param.system -> settings.system.map(JsString),
        Param.model -> settings.model.map(Json.toJson(_)),
        Param.tools -> settings.tools.map(Json.toJson(_)),
        Param.mcp_servers -> settings.mcpServers.map(Json.toJson(_)),
        Param.skills -> settings.skills.map(Json.toJson(_)),
        Param.metadata -> settings.metadata.map(metadataPatchJson),
        Param.multiagent -> settings.multiagent.map(Json.toJson(_))
      )

      execPOSTCall(
        EndPoint.agents,
        Some(PathSegment(agentId)),
        bodyParams = bodyParams,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Agent])
    }

  override def archiveAgent(agentId: String): Future[Agent] =
    archiveAgentCall(agentId).toFuture

  override def archiveAgentCall(
    agentId: String
  ): AsyncCall[Agent] =
    AsyncCall.defer {
      execPOSTCall(
        EndPoint.agents,
        Some(s"${PathSegment(agentId)}/archive"),
        bodyParams = Nil,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Agent])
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
      val queryParams = Seq(
        Param.limit -> limit.map(_.toString),
        Param.page -> page
      )

      execGETCall(
        EndPoint.agents,
        Some(s"${PathSegment(agentId)}/versions"),
        params = queryParams,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[PagedResponse[Agent]])
    }

  // Serialize a sequence as a JSON array body param only when non-empty.
  private def optSeq[T](
    items: Seq[T]
  )(
    implicit writes: play.api.libs.json.Writes[T]
  ): Option[JsValue] =
    if (items.nonEmpty) Some(Json.toJson(items)) else None

  // metadata patch: a None value clears the key (sent as JSON null).
  private def metadataPatchJson(metadata: Map[String, Option[String]]): JsObject =
    JsObject(metadata.map { case (k, v) => k -> v.map(JsString(_)).getOrElse(JsNull) })

  // ============================================================================
  // Managed Agents — environments
  // ============================================================================

  override def createEnvironment(
    settings: AnthropicCreateEnvironmentSettings
  ): Future[Environment] =
    createEnvironmentCall(settings).toFuture

  override def createEnvironmentCall(
    settings: AnthropicCreateEnvironmentSettings
  ): AsyncCall[Environment] =
    AsyncCall.defer {
      {
        val bodyParams: Seq[(Param, Option[JsValue])] = Seq(
          Param.name -> Some(JsString(settings.name)),
          Param.config -> settings.config.map(Json.toJson(_)),
          Param.description -> settings.description.map(JsString),
          Param.metadata -> (if (settings.metadata.nonEmpty)
                               Some(Json.toJson(settings.metadata))
                             else None),
          Param.scope -> settings.scope.map(Json.toJson(_))
        )

        execPOSTCall(
          EndPoint.environments,
          bodyParams = bodyParams,
          extraHeaders = managedAgentsHeaders
        ).map(_.asSafeJson[Environment])
      }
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
      {
        val queryParams = Seq(
          Param.include_archived -> includeArchived.map(_.toString),
          Param.limit -> limit.map(_.toString),
          Param.page -> page
        )

        execGETCall(
          EndPoint.environments,
          params = queryParams,
          extraHeaders = managedAgentsHeaders
        ).map(_.asSafeJson[PagedResponse[Environment]])
      }
    }

  override def getEnvironment(environmentId: String): Future[Environment] =
    getEnvironmentCall(environmentId).toFuture

  override def getEnvironmentCall(
    environmentId: String
  ): AsyncCall[Environment] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.environments,
        Some(PathSegment(environmentId)),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Environment])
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
      val bodyParams: Seq[(Param, Option[JsValue])] = Seq(
        Param.config -> settings.config.map(Json.toJson(_)),
        Param.name -> settings.name.map(JsString),
        Param.description -> settings.description.map(JsString),
        Param.metadata -> settings.metadata.map(metadataPatchJson),
        Param.scope -> settings.scope.map(Json.toJson(_))
      )

      execPOSTCall(
        EndPoint.environments,
        Some(PathSegment(environmentId)),
        bodyParams = bodyParams,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Environment])
    }

  override def deleteEnvironment(
    environmentId: String
  ): Future[EnvironmentDeleteResponse] =
    deleteEnvironmentCall(environmentId).toFuture

  override def deleteEnvironmentCall(
    environmentId: String
  ): AsyncCall[EnvironmentDeleteResponse] =
    AsyncCall.defer {
      execDELETECall(
        EndPoint.environments,
        Some(PathSegment(environmentId)),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[EnvironmentDeleteResponse])
    }

  override def archiveEnvironment(environmentId: String): Future[Environment] =
    archiveEnvironmentCall(environmentId).toFuture

  override def archiveEnvironmentCall(
    environmentId: String
  ): AsyncCall[Environment] =
    AsyncCall.defer {
      execPOSTCall(
        EndPoint.environments,
        Some(s"${PathSegment(environmentId)}/archive"),
        bodyParams = Nil,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Environment])
    }

  // -- Self-hosted work queue --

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
      execGETCall(
        EndPoint.environments,
        Some(s"${PathSegment(environmentId)}/work"),
        params = Seq(Param.limit -> limit.map(_.toString), Param.page -> page),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[PagedResponse[SelfHostedWork]])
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
      execGETCall(
        EndPoint.environments,
        Some(s"${PathSegment(environmentId)}/work/${PathSegment(workId)}"),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[SelfHostedWork])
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
      val headers =
        managedAgentsHeaders ++ workerId.map(id => ("Anthropic-Worker-ID", id)).toSeq
      execGETCall(
        EndPoint.environments,
        Some(s"${PathSegment(environmentId)}/work/poll"),
        params = Seq(
          Param.block_ms -> blockMs.map(_.toString),
          Param.reclaim_older_than_ms -> reclaimOlderThanMs.map(_.toString)
        ),
        extraHeaders = headers
      ).map(_.asSafeJson[SelfHostedWork])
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
      execPOSTCall(
        EndPoint.environments,
        Some(s"${PathSegment(environmentId)}/work/${PathSegment(workId)}/ack"),
        bodyParams = Nil,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[SelfHostedWork])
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
      execPOSTCall(
        EndPoint.environments,
        Some(s"${PathSegment(environmentId)}/work/${PathSegment(workId)}/heartbeat"),
        params = Seq(
          Param.desired_ttl_seconds -> desiredTtlSeconds.map(_.toString),
          Param.expected_last_heartbeat -> expectedLastHeartbeat
        ),
        bodyParams = Nil,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[WorkHeartbeatResponse])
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
      execPOSTCall(
        EndPoint.environments,
        Some(s"${PathSegment(environmentId)}/work/${PathSegment(workId)}/stop"),
        bodyParams = Seq(Param.force -> force.map(JsBoolean(_))),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[SelfHostedWork])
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
      execPOSTCall(
        EndPoint.environments,
        Some(s"${PathSegment(environmentId)}/work/${PathSegment(workId)}"),
        bodyParams = Seq(Param.metadata -> Some(metadataPatchJson(metadata))),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[SelfHostedWork])
    }

  override def getWorkQueueStats(environmentId: String): Future[WorkQueueStats] =
    getWorkQueueStatsCall(environmentId).toFuture

  override def getWorkQueueStatsCall(
    environmentId: String
  ): AsyncCall[WorkQueueStats] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.environments,
        Some(s"${PathSegment(environmentId)}/work/stats"),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[WorkQueueStats])
    }

  // ============================================================================
  // Managed Agents — sessions
  // ============================================================================

  override def createSession(
    settings: AnthropicCreateSessionSettings
  ): Future[Session] =
    createSessionCall(settings).toFuture

  override def createSessionCall(
    settings: AnthropicCreateSessionSettings
  ): AsyncCall[Session] =
    AsyncCall.defer {
      {
        // agent: bare string id, or {type:agent, id, version} when a version is pinned.
        val agentJson: JsValue = settings.agentVersion match {
          case Some(v) => Json.obj("type" -> "agent", "id" -> settings.agentId, "version" -> v)
          case None    => JsString(settings.agentId)
        }

        val bodyParams: Seq[(Param, Option[JsValue])] = Seq(
          Param.agent -> Some(agentJson),
          Param.environment_id -> Some(JsString(settings.environmentId)),
          Param.title -> settings.title.map(JsString),
          Param.metadata -> (if (settings.metadata.nonEmpty)
                               Some(Json.toJson(settings.metadata))
                             else None),
          Param.resources -> optSeq(settings.resources),
          Param.vault_ids -> (if (settings.vaultIds.nonEmpty)
                                Some(Json.toJson(settings.vaultIds))
                              else None)
        )

        execPOSTCall(
          EndPoint.sessions,
          bodyParams = bodyParams,
          extraHeaders = managedAgentsHeaders
        ).map(_.asSafeJson[Session])
      }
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
      {
        val queryParams = Seq(
          Param.agent_id -> agentId,
          Param.agent_version -> agentVersion.map(_.toString),
          Param.deployment_id -> deploymentId,
          Param.memory_store_id -> memoryStoreId,
          Param.created_at_gte -> createdAtGte,
          Param.created_at_lte -> createdAtLte,
          Param.order -> order,
          Param.include_archived -> includeArchived.map(_.toString),
          Param.limit -> limit.map(_.toString),
          Param.page -> page
        ) ++ statuses.map(s => Param.statuses -> Some(s.toString))

        execGETCall(
          EndPoint.sessions,
          params = queryParams,
          extraHeaders = managedAgentsHeaders
        ).map(_.asSafeJson[PagedResponse[Session]])
      }
    }

  override def getSession(sessionId: String): Future[Session] =
    getSessionCall(sessionId).toFuture

  override def getSessionCall(
    sessionId: String
  ): AsyncCall[Session] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.sessions,
        Some(PathSegment(sessionId)),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Session])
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
      val bodyParams: Seq[(Param, Option[JsValue])] = Seq(
        Param.title -> settings.title.map(JsString),
        Param.metadata -> settings.metadata.map(metadataPatchJson),
        Param.agent -> settings.agent.map(Json.toJson(_)),
        Param.vault_ids -> settings.vaultIds.map(Json.toJson(_))
      )

      execPOSTCall(
        EndPoint.sessions,
        Some(PathSegment(sessionId)),
        bodyParams = bodyParams,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Session])
    }

  override def deleteSession(sessionId: String): Future[SessionDeleteResponse] =
    deleteSessionCall(sessionId).toFuture

  override def deleteSessionCall(
    sessionId: String
  ): AsyncCall[SessionDeleteResponse] =
    AsyncCall.defer {
      execDELETECall(
        EndPoint.sessions,
        Some(PathSegment(sessionId)),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[SessionDeleteResponse])
    }

  override def archiveSession(sessionId: String): Future[Session] =
    archiveSessionCall(sessionId).toFuture

  override def archiveSessionCall(
    sessionId: String
  ): AsyncCall[Session] =
    AsyncCall.defer {
      execPOSTCall(
        EndPoint.sessions,
        Some(s"${PathSegment(sessionId)}/archive"),
        bodyParams = Nil,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Session])
    }

  // -- Events --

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
      val body = Json.obj("events" -> JsArray(events.map(Json.toJson(_))))
      execPOSTBodyCall(
        EndPoint.sessions,
        Some(s"${PathSegment(sessionId)}/events"),
        body = body,
        extraHeaders = managedAgentsHeaders
      ).map(_ => ())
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
      execGETCall(
        EndPoint.sessions,
        Some(s"${PathSegment(sessionId)}/events"),
        params = Seq(Param.limit -> limit.map(_.toString), Param.page -> page),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[PagedResponse[SessionEventEnvelope]])
    }

  override def streamSessionEvents(
    sessionId: String
  ): AsyncStream[SessionEventEnvelope] =
    PathSegment.inSource(sessionEventEnvelopes(sessionEventFrames(sessionId)))

  // preflighted at the frame level: the first frame is the server's ": connected" comment
  override def subscribeSessionEvents(
    sessionId: String
  ): Future[AsyncStream[SessionEventEnvelope]] =
    subscribeSessionEventsCall(sessionId).toFuture

  override def subscribeSessionEventsCall(
    sessionId: String
  ): AsyncCall[AsyncStream[SessionEventEnvelope]] =
    // per run (a refused id fails the call); native on zio-http - interrupting the call before
    // the first frame arrived aborts the subscription
    AsyncCall.defer(
      sessionEventFrames(sessionId).preflightCall.map(sessionEventEnvelopes)
    )

  // Raw SSE parsing instead of execJsonStream: the managed-agents stream sends frames without a
  // `data:` line - an initial ": connected" comment and a ":keepalive" one every 30 s - which the generic
  // JSON stream would reject as malformed JSON.
  private def sessionEventFrames(sessionId: String): AsyncStream[Bytes] =
    execRawStream(
      EndPoint.sessions,
      "GET",
      endPointParam = Some(s"${PathSegment(sessionId)}/events/stream"),
      extraHeaders = managedAgentsHeaders
    ).via(StreamingConsts.framing("\n\n")) // an agent.message event can carry a long response

  private def sessionEventEnvelopes(
    frames: AsyncStream[Bytes]
  ): AsyncStream[SessionEventEnvelope] =
    frames.mapConcat { frameBytes =>
      // An SSE frame consists of `event:`/`id:` lines, comment lines (starting with ':'), and
      // one or more `data:` lines (joined with a newline per the SSE spec).
      val dataLines = frameBytes.utf8String.split("\n").toList.collect {
        case line if line.startsWith("data:") => line.drop("data:".length).trim
      }

      if (dataLines.isEmpty)
        Nil
      else
        List(Json.parse(dataLines.mkString("\n")))
    }.map(_.asOpt[SessionEventEnvelope]).collect { case Some(e) => e }

  // -- Resources --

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
      execPOSTBodyCall(
        EndPoint.sessions,
        Some(s"${PathSegment(sessionId)}/resources"),
        body = Json.toJson(resource),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[SessionResource])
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
      execGETCall(
        EndPoint.sessions,
        Some(s"${PathSegment(sessionId)}/resources"),
        params = Seq(Param.limit -> limit.map(_.toString), Param.page -> page),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[PagedResponse[SessionResource]])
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
      execGETCall(
        EndPoint.sessions,
        Some(s"${PathSegment(sessionId)}/resources/${PathSegment(resourceId)}"),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[SessionResource])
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
      execPOSTBodyCall(
        EndPoint.sessions,
        Some(s"${PathSegment(sessionId)}/resources/${PathSegment(resourceId)}"),
        body = Json.obj("authorization_token" -> authorizationToken),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[SessionResource])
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
      execDELETECall(
        EndPoint.sessions,
        Some(s"${PathSegment(sessionId)}/resources/${PathSegment(resourceId)}"),
        extraHeaders = managedAgentsHeaders
      ).map(_ => ())
    }

  // -- Threads --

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
      execGETCall(
        EndPoint.sessions,
        Some(s"${PathSegment(sessionId)}/threads"),
        params = Seq(Param.limit -> limit.map(_.toString), Param.page -> page),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[PagedResponse[SessionThread]])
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
      execGETCall(
        EndPoint.sessions,
        Some(s"${PathSegment(sessionId)}/threads/${PathSegment(threadId)}"),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[SessionThread])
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
      execPOSTCall(
        EndPoint.sessions,
        Some(s"${PathSegment(sessionId)}/threads/${PathSegment(threadId)}/archive"),
        bodyParams = Nil,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[SessionThread])
    }

  // ============================================================================
  // Managed Agents — deployments
  // ============================================================================

  // agent: bare string id, or {type:agent, id, version} when a version is pinned.
  private def agentRefJson(
    agentId: String,
    agentVersion: Option[Int]
  ): JsValue =
    agentVersion match {
      case Some(v) => Json.obj("type" -> "agent", "id" -> agentId, "version" -> v)
      case None    => JsString(agentId)
    }

  override def createDeployment(
    settings: AnthropicCreateDeploymentSettings
  ): Future[Deployment] =
    createDeploymentCall(settings).toFuture

  override def createDeploymentCall(
    settings: AnthropicCreateDeploymentSettings
  ): AsyncCall[Deployment] =
    AsyncCall.defer {
      {
        val bodyParams: Seq[(Param, Option[JsValue])] = Seq(
          Param.agent -> Some(agentRefJson(settings.agentId, settings.agentVersion)),
          Param.environment_id -> Some(JsString(settings.environmentId)),
          Param.name -> Some(JsString(settings.name)),
          Param.initial_events -> Some(Json.toJson(settings.initialEvents)),
          Param.description -> settings.description.map(JsString),
          Param.metadata -> (if (settings.metadata.nonEmpty)
                               Some(Json.toJson(settings.metadata))
                             else None),
          Param.resources -> optSeq(settings.resources),
          Param.schedule -> settings.schedule.map(Json.toJson(_)),
          Param.vault_ids -> (if (settings.vaultIds.nonEmpty)
                                Some(Json.toJson(settings.vaultIds))
                              else None)
        )

        execPOSTCall(
          EndPoint.deployments,
          bodyParams = bodyParams,
          extraHeaders = managedAgentsHeaders
        ).map(_.asSafeJson[Deployment])
      }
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
      {
        val queryParams = Seq(
          Param.agent_id -> agentId,
          Param.status -> status,
          Param.created_at_gte -> createdAtGte,
          Param.created_at_lte -> createdAtLte,
          Param.include_archived -> includeArchived.map(_.toString),
          Param.limit -> limit.map(_.toString),
          Param.page -> page
        )

        execGETCall(
          EndPoint.deployments,
          params = queryParams,
          extraHeaders = managedAgentsHeaders
        ).map(_.asSafeJson[PagedResponse[Deployment]])
      }
    }

  override def getDeployment(deploymentId: String): Future[Deployment] =
    getDeploymentCall(deploymentId).toFuture

  override def getDeploymentCall(
    deploymentId: String
  ): AsyncCall[Deployment] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.deployments,
        Some(PathSegment(deploymentId)),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Deployment])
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
      val agentJson = settings.agentId.map(agentRefJson(_, settings.agentVersion))
      val bodyParams: Seq[(Param, Option[JsValue])] = Seq(
        Param.agent -> agentJson,
        Param.environment_id -> settings.environmentId.map(JsString),
        Param.name -> settings.name.map(JsString),
        Param.description -> settings.description.map(JsString),
        Param.initial_events -> settings.initialEvents.map(Json.toJson(_)),
        Param.metadata -> settings.metadata.map(metadataPatchJson),
        Param.resources -> settings.resources.map(Json.toJson(_)),
        Param.schedule -> settings.schedule.map(Json.toJson(_)),
        Param.vault_ids -> settings.vaultIds.map(Json.toJson(_))
      )

      execPOSTCall(
        EndPoint.deployments,
        Some(PathSegment(deploymentId)),
        bodyParams = bodyParams,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Deployment])
    }

  override def archiveDeployment(deploymentId: String): Future[Deployment] =
    archiveDeploymentCall(deploymentId).toFuture

  override def archiveDeploymentCall(
    deploymentId: String
  ): AsyncCall[Deployment] =
    AsyncCall.defer {
      execPOSTCall(
        EndPoint.deployments,
        Some(s"${PathSegment(deploymentId)}/archive"),
        bodyParams = Nil,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Deployment])
    }

  override def pauseDeployment(deploymentId: String): Future[Deployment] =
    pauseDeploymentCall(deploymentId).toFuture

  override def pauseDeploymentCall(
    deploymentId: String
  ): AsyncCall[Deployment] =
    AsyncCall.defer {
      execPOSTCall(
        EndPoint.deployments,
        Some(s"${PathSegment(deploymentId)}/pause"),
        bodyParams = Nil,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Deployment])
    }

  override def unpauseDeployment(deploymentId: String): Future[Deployment] =
    unpauseDeploymentCall(deploymentId).toFuture

  override def unpauseDeploymentCall(
    deploymentId: String
  ): AsyncCall[Deployment] =
    AsyncCall.defer {
      execPOSTCall(
        EndPoint.deployments,
        Some(s"${PathSegment(deploymentId)}/unpause"),
        bodyParams = Nil,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Deployment])
    }

  override def runDeployment(deploymentId: String): Future[DeploymentRun] =
    runDeploymentCall(deploymentId).toFuture

  override def runDeploymentCall(
    deploymentId: String
  ): AsyncCall[DeploymentRun] =
    AsyncCall.defer {
      execPOSTCall(
        EndPoint.deployments,
        Some(s"${PathSegment(deploymentId)}/run"),
        bodyParams = Nil,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[DeploymentRun])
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
      execGETCall(
        EndPoint.deployment_runs,
        params = Seq(
          Param.deployment_id -> Some(deploymentId),
          Param.limit -> limit.map(_.toString),
          Param.page -> page
        ),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[PagedResponse[DeploymentRun]])
    }

  // ============================================================================
  // Managed Agents — vaults
  // ============================================================================

  override def createVault(settings: AnthropicCreateVaultSettings): Future[Vault] =
    createVaultCall(settings).toFuture

  override def createVaultCall(
    settings: AnthropicCreateVaultSettings
  ): AsyncCall[Vault] =
    AsyncCall.defer {
      {
        val bodyParams: Seq[(Param, Option[JsValue])] = Seq(
          Param.display_name -> Some(JsString(settings.displayName)),
          Param.metadata -> (if (settings.metadata.nonEmpty)
                               Some(Json.toJson(settings.metadata))
                             else None)
        )
        execPOSTCall(
          EndPoint.vaults,
          bodyParams = bodyParams,
          extraHeaders = managedAgentsHeaders
        ).map(_.asSafeJson[Vault])
      }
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
      execGETCall(
        EndPoint.vaults,
        params = Seq(
          Param.include_archived -> includeArchived.map(_.toString),
          Param.limit -> limit.map(_.toString),
          Param.page -> page
        ),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[PagedResponse[Vault]])
    }

  override def getVault(vaultId: String): Future[Vault] =
    getVaultCall(vaultId).toFuture

  override def getVaultCall(
    vaultId: String
  ): AsyncCall[Vault] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.vaults,
        Some(PathSegment(vaultId)),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Vault])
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
      val bodyParams: Seq[(Param, Option[JsValue])] = Seq(
        Param.display_name -> settings.displayName.map(JsString),
        Param.metadata -> settings.metadata.map(metadataPatchJson)
      )
      execPOSTCall(
        EndPoint.vaults,
        Some(PathSegment(vaultId)),
        bodyParams = bodyParams,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Vault])
    }

  override def deleteVault(vaultId: String): Future[Unit] =
    deleteVaultCall(vaultId).toFuture

  override def deleteVaultCall(
    vaultId: String
  ): AsyncCall[Unit] =
    AsyncCall.defer {
      execDELETECall(
        EndPoint.vaults,
        Some(PathSegment(vaultId)),
        extraHeaders = managedAgentsHeaders
      ).map(_ => ())
    }

  override def archiveVault(vaultId: String): Future[Vault] =
    archiveVaultCall(vaultId).toFuture

  override def archiveVaultCall(
    vaultId: String
  ): AsyncCall[Vault] =
    AsyncCall.defer {
      execPOSTCall(
        EndPoint.vaults,
        Some(s"${PathSegment(vaultId)}/archive"),
        bodyParams = Nil,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Vault])
    }

  // -- Credentials --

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
      val bodyParams: Seq[(Param, Option[JsValue])] = Seq(
        Param.auth -> Some(Json.toJson(settings.auth)),
        Param.display_name -> settings.displayName.map(JsString),
        Param.metadata -> (if (settings.metadata.nonEmpty) Some(Json.toJson(settings.metadata))
                           else None)
      )
      execPOSTCall(
        EndPoint.vaults,
        Some(s"${PathSegment(vaultId)}/credentials"),
        bodyParams = bodyParams,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Credential])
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
      execGETCall(
        EndPoint.vaults,
        Some(s"${PathSegment(vaultId)}/credentials"),
        params = Seq(
          Param.include_archived -> includeArchived.map(_.toString),
          Param.limit -> limit.map(_.toString),
          Param.page -> page
        ),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[PagedResponse[Credential]])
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
      execGETCall(
        EndPoint.vaults,
        Some(s"${PathSegment(vaultId)}/credentials/${PathSegment(credentialId)}"),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Credential])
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
      val bodyParams: Seq[(Param, Option[JsValue])] = Seq(
        Param.auth -> settings.auth.map(Json.toJson(_)),
        Param.display_name -> settings.displayName.map(JsString),
        Param.metadata -> settings.metadata.map(metadataPatchJson)
      )
      execPOSTCall(
        EndPoint.vaults,
        Some(s"${PathSegment(vaultId)}/credentials/${PathSegment(credentialId)}"),
        bodyParams = bodyParams,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Credential])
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
      execDELETECall(
        EndPoint.vaults,
        Some(s"${PathSegment(vaultId)}/credentials/${PathSegment(credentialId)}"),
        extraHeaders = managedAgentsHeaders
      ).map(_ => ())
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
      execPOSTCall(
        EndPoint.vaults,
        Some(s"${PathSegment(vaultId)}/credentials/${PathSegment(credentialId)}/archive"),
        bodyParams = Nil,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Credential])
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
      execPOSTCall(
        EndPoint.vaults,
        Some(
          s"${PathSegment(vaultId)}/credentials/${PathSegment(credentialId)}/mcp_oauth_validate"
        ),
        bodyParams = Nil,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[JsObject])
    }

  // ============================================================================
  // Managed Agents — memory stores
  // ============================================================================

  override def createMemoryStore(
    settings: AnthropicCreateMemoryStoreSettings
  ): Future[MemoryStore] =
    createMemoryStoreCall(settings).toFuture

  override def createMemoryStoreCall(
    settings: AnthropicCreateMemoryStoreSettings
  ): AsyncCall[MemoryStore] =
    AsyncCall.defer {
      {
        val bodyParams: Seq[(Param, Option[JsValue])] = Seq(
          Param.name -> Some(JsString(settings.name)),
          Param.description -> settings.description.map(JsString),
          Param.metadata -> (if (settings.metadata.nonEmpty)
                               Some(Json.toJson(settings.metadata))
                             else None)
        )
        execPOSTCall(
          EndPoint.memory_stores,
          bodyParams = bodyParams,
          extraHeaders = managedAgentsHeaders
        ).map(_.asSafeJson[MemoryStore])
      }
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
      execGETCall(
        EndPoint.memory_stores,
        params = Seq(
          Param.include_archived -> includeArchived.map(_.toString),
          Param.limit -> limit.map(_.toString),
          Param.page -> page
        ),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[PagedResponse[MemoryStore]])
    }

  override def getMemoryStore(memoryStoreId: String): Future[MemoryStore] =
    getMemoryStoreCall(memoryStoreId).toFuture

  override def getMemoryStoreCall(
    memoryStoreId: String
  ): AsyncCall[MemoryStore] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.memory_stores,
        Some(PathSegment(memoryStoreId)),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[MemoryStore])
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
      val bodyParams: Seq[(Param, Option[JsValue])] = Seq(
        Param.name -> settings.name.map(JsString),
        Param.description -> settings.description.map(JsString),
        Param.metadata -> settings.metadata.map(metadataPatchJson)
      )
      execPOSTCall(
        EndPoint.memory_stores,
        Some(PathSegment(memoryStoreId)),
        bodyParams = bodyParams,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[MemoryStore])
    }

  override def deleteMemoryStore(memoryStoreId: String): Future[Unit] =
    deleteMemoryStoreCall(memoryStoreId).toFuture

  override def deleteMemoryStoreCall(
    memoryStoreId: String
  ): AsyncCall[Unit] =
    AsyncCall.defer {
      execDELETECall(
        EndPoint.memory_stores,
        Some(PathSegment(memoryStoreId)),
        extraHeaders = managedAgentsHeaders
      ).map(_ => ())
    }

  override def archiveMemoryStore(memoryStoreId: String): Future[MemoryStore] =
    archiveMemoryStoreCall(memoryStoreId).toFuture

  override def archiveMemoryStoreCall(
    memoryStoreId: String
  ): AsyncCall[MemoryStore] =
    AsyncCall.defer {
      execPOSTCall(
        EndPoint.memory_stores,
        Some(s"${PathSegment(memoryStoreId)}/archive"),
        bodyParams = Nil,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[MemoryStore])
    }

  // -- Memories --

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
      execPOSTCall(
        EndPoint.memory_stores,
        Some(s"${PathSegment(memoryStoreId)}/memories"),
        bodyParams = Seq(
          Param.path -> Some(JsString(path)),
          Param.content -> Some(JsString(content))
        ),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Memory])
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
      execGETCall(
        EndPoint.memory_stores,
        Some(s"${PathSegment(memoryStoreId)}/memories"),
        params = Seq(
          Param.path_prefix -> pathPrefix,
          Param.depth -> depth.map(_.toString),
          Param.view -> view.map(_.toString),
          Param.order_by -> orderBy,
          Param.order -> order,
          Param.limit -> limit.map(_.toString),
          Param.page -> page
        ),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[PagedResponse[MemoryEntry]])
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
      execGETCall(
        EndPoint.memory_stores,
        Some(s"${PathSegment(memoryStoreId)}/memories/${PathSegment(memoryId)}"),
        params = Seq(Param.view -> view.map(_.toString)),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Memory])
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
      val bodyParams: Seq[(Param, Option[JsValue])] = Seq(
        Param.content -> content.map(JsString),
        Param.path -> path.map(JsString),
        Param.precondition -> expectedContentSha256.map(sha =>
          Json.obj("type" -> "content_sha256", "content_sha256" -> sha)
        )
      )
      execPOSTCall(
        EndPoint.memory_stores,
        Some(s"${PathSegment(memoryStoreId)}/memories/${PathSegment(memoryId)}"),
        bodyParams = bodyParams,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[Memory])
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
      execDELETECall(
        EndPoint.memory_stores,
        Some(s"${PathSegment(memoryStoreId)}/memories/${PathSegment(memoryId)}"),
        params = Seq(Param.expected_content_sha256 -> expectedContentSha256),
        extraHeaders = managedAgentsHeaders
      ).map(_ => ())
    }

  // -- Memory versions --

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
      execGETCall(
        EndPoint.memory_stores,
        Some(s"${PathSegment(memoryStoreId)}/memory_versions"),
        params = Seq(
          Param.memory_id -> memoryId,
          Param.operation -> operation.map(_.toString),
          Param.limit -> limit.map(_.toString),
          Param.page -> page
        ),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[PagedResponse[MemoryVersion]])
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
      execGETCall(
        EndPoint.memory_stores,
        Some(s"${PathSegment(memoryStoreId)}/memory_versions/${PathSegment(memoryVersionId)}"),
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[MemoryVersion])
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
      execPOSTCall(
        EndPoint.memory_stores,
        Some(
          s"${PathSegment(memoryStoreId)}/memory_versions/${PathSegment(memoryVersionId)}/redact"
        ),
        bodyParams = Nil,
        extraHeaders = managedAgentsHeaders
      ).map(_.asSafeJson[MemoryVersion])
    }
}
