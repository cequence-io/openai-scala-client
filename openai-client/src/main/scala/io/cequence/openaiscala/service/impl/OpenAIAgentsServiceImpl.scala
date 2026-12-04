package io.cequence.openaiscala.service.impl

import io.cequence.wsclient.stream.AsyncCall

import io.cequence.wsclient.stream.{AsyncStream, Bytes}
import io.cequence.openaiscala.domain.SortOrder
import io.cequence.openaiscala.domain.agents.JsonFormats._
import io.cequence.openaiscala.domain.agents._
import io.cequence.openaiscala.service.{OpenAIAgentsService, PathSegment}
import io.cequence.wsclient.ResponseImplicits._
import play.api.libs.json.{JsObject, Json}

import scala.concurrent.Future

/**
 * The Agents API (beta) - every call carries `OpenAI-Beta: agents=v1` (see
 * [[OpenAIAgentsServiceImpl.betaHeaders]]).
 */
trait OpenAIAgentsServiceImpl extends OpenAIAgentsService with OpenAIServiceWSBase {

  import OpenAIAgentsServiceImpl.betaHeaders

  private def listParams(
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String]
  ): Seq[(Param, Option[Any])] =
    Seq(
      Param.limit -> limit,
      Param.order -> order.map(_.toString),
      Param.after -> after
    )

  // ---- agents ----

  override def createAgent(settings: CreateAgentSettings): Future[Agent] =
    createAgentCall(settings).toFuture

  override def createAgentCall(
    settings: CreateAgentSettings
  ): AsyncCall[Agent] =
    AsyncCall.defer {
      execPOSTBodyCall(
        EndPoint.agents,
        body = Json.toJsObject(settings),
        extraHeaders = betaHeaders
      ).map(_.asSafeJson[Agent])
    }

  override def listAgents(
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String]
  ): Future[AgentsPage[Agent]] =
    listAgentsCall(limit, order, after).toFuture

  override def listAgentsCall(
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String]
  ): AsyncCall[AgentsPage[Agent]] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.agents,
        params = listParams(limit, order, after),
        extraHeaders = betaHeaders
      ).map(_.asSafeJson[AgentsPage[Agent]])
    }

  override def getAgent(agentId: String): Future[Agent] =
    getAgentCall(agentId).toFuture

  override def getAgentCall(
    agentId: String
  ): AsyncCall[Agent] =
    AsyncCall.defer {
      execGETCall(EndPoint.agents, Some(PathSegment(agentId)), extraHeaders = betaHeaders)
        .map(_.asSafeJson[Agent])
    }

  override def updateAgent(
    agentId: String,
    settings: UpdateAgentSettings
  ): Future[Agent] =
    updateAgentCall(agentId, settings).toFuture

  override def updateAgentCall(
    agentId: String,
    settings: UpdateAgentSettings
  ): AsyncCall[Agent] =
    AsyncCall.defer {
      execPOSTBodyCall(
        EndPoint.agents,
        Some(PathSegment(agentId)),
        body = Json.toJsObject(settings),
        extraHeaders = betaHeaders
      ).map(_.asSafeJson[Agent])
    }

  override def deleteAgent(agentId: String): Future[AgentsDeleted] =
    deleteAgentCall(agentId).toFuture

  override def deleteAgentCall(
    agentId: String
  ): AsyncCall[AgentsDeleted] =
    AsyncCall.defer {
      execDELETECall(EndPoint.agents, Some(PathSegment(agentId)), extraHeaders = betaHeaders)
        .map(_.asSafeJson[AgentsDeleted])
    }

  // ---- sessions ----

  override def createAgentSession(
    settings: CreateAgentSessionSettings,
    input: Option[AgentInput]
  ): Future[AgentSession] =
    createAgentSessionCall(settings, input).toFuture

  override def createAgentSessionCall(
    settings: CreateAgentSessionSettings,
    input: Option[AgentInput]
  ): AsyncCall[AgentSession] =
    AsyncCall.defer {
      execPOSTBodyCall(
        EndPoint.agent_sessions,
        body = createAgentSessionBody(settings, input, stream = false),
        extraHeaders = betaHeaders
      ).map(_.asSafeJson[AgentSession])
    }

  override def listAgentSessions(
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String],
    agentId: Option[String]
  ): Future[AgentsPage[AgentSession]] =
    listAgentSessionsCall(limit, order, after, agentId).toFuture

  override def listAgentSessionsCall(
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String],
    agentId: Option[String]
  ): AsyncCall[AgentsPage[AgentSession]] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.agent_sessions,
        params = listParams(limit, order, after) :+ (Param.agent_id -> agentId),
        extraHeaders = betaHeaders
      ).map(_.asSafeJson[AgentsPage[AgentSession]])
    }

  override def getAgentSession(sessionId: String): Future[AgentSession] =
    getAgentSessionCall(sessionId).toFuture

  override def getAgentSessionCall(
    sessionId: String
  ): AsyncCall[AgentSession] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.agent_sessions,
        Some(PathSegment(sessionId)),
        extraHeaders = betaHeaders
      ).map(_.asSafeJson[AgentSession])
    }

  override def updateAgentSession(
    sessionId: String,
    agent: Option[AgentConfig],
    metadata: Option[Map[String, String]]
  ): Future[AgentSession] =
    updateAgentSessionCall(sessionId, agent, metadata).toFuture

  override def updateAgentSessionCall(
    sessionId: String,
    agent: Option[AgentConfig],
    metadata: Option[Map[String, String]]
  ): AsyncCall[AgentSession] =
    AsyncCall.defer {
      val body = JsObject(
        agent.map(a => "agent" -> Json.toJson(a)).toSeq ++
          metadata.map(m => "metadata" -> Json.toJson(m)).toSeq
      )
      execPOSTBodyCall(
        EndPoint.agent_sessions,
        Some(PathSegment(sessionId)),
        body = body,
        extraHeaders = betaHeaders
      ).map(_.asSafeJson[AgentSession])
    }

  override def deleteAgentSession(sessionId: String): Future[AgentsDeleted] =
    deleteAgentSessionCall(sessionId).toFuture

  override def deleteAgentSessionCall(
    sessionId: String
  ): AsyncCall[AgentsDeleted] =
    AsyncCall.defer {
      execDELETECall(
        EndPoint.agent_sessions,
        Some(PathSegment(sessionId)),
        extraHeaders = betaHeaders
      ).map(_.asSafeJson[AgentsDeleted])
    }

  override def sendAgentSessionEvents(
    sessionId: String,
    events: Seq[AgentSessionInput],
    idempotencyKey: Option[String]
  ): Future[Unit] =
    sendAgentSessionEventsCall(sessionId, events, idempotencyKey).toFuture

  override def sendAgentSessionEventsCall(
    sessionId: String,
    events: Seq[AgentSessionInput],
    idempotencyKey: Option[String]
  ): AsyncCall[Unit] =
    AsyncCall.defer {
      execPOSTBodyCall(
        EndPoint.agent_sessions,
        Some(s"${PathSegment(sessionId)}/events"),
        body = Json.obj("events" -> events),
        extraHeaders = betaHeaders ++ idempotencyKey.map("Idempotency-Key" -> _)
      ).map(_ => ())
    }

  override def listAgentSessionItems(
    sessionId: String,
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String],
    subagentId: Option[String],
    turnId: Option[String]
  ): Future[AgentsPage[AgentSessionItem]] =
    listAgentSessionItemsCall(sessionId, limit, order, after, subagentId, turnId).toFuture

  override def listAgentSessionItemsCall(
    sessionId: String,
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String],
    subagentId: Option[String],
    turnId: Option[String]
  ): AsyncCall[AgentsPage[AgentSessionItem]] =
    AsyncCall.defer {
      val session = PathSegment(sessionId)
      val path = (subagentId, turnId) match {
        case (Some(subagent), Some(turn)) =>
          Some(s"$session/subagents/${PathSegment(subagent)}/turns/${PathSegment(turn)}/items")
        case (Some(subagent), None) =>
          Some(s"$session/subagents/${PathSegment(subagent)}/items")
        case (None, Some(_)) => None
        case (None, None)    => Some(s"$session/items")
      }

      path match {
        // a failed Future, never a synchronous throw (it would escape .recover and the adapters)
        case None =>
          AsyncCall.failed(
            new IllegalArgumentException(
              "The items of one turn are listed for a subagent only - pass subagentId too."
            )
          )
        case Some(path) =>
          execGETCall(
            EndPoint.agent_sessions,
            Some(path),
            params = listParams(limit, order, after),
            extraHeaders = betaHeaders
          ).map(_.asSafeJson[AgentsPage[AgentSessionItem]])
      }
    }

  override def listAgentSessionTurns(
    sessionId: String,
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String],
    subagentId: Option[String]
  ): Future[AgentsPage[AgentTurn]] =
    listAgentSessionTurnsCall(sessionId, limit, order, after, subagentId).toFuture

  override def listAgentSessionTurnsCall(
    sessionId: String,
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String],
    subagentId: Option[String]
  ): AsyncCall[AgentsPage[AgentTurn]] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.agent_sessions,
        Some(
          subagentId.fold(s"${PathSegment(sessionId)}/turns")(id =>
            s"${PathSegment(sessionId)}/subagents/${PathSegment(id)}/turns"
          )
        ),
        params = listParams(limit, order, after),
        extraHeaders = betaHeaders
      ).map(_.asSafeJson[AgentsPage[AgentTurn]])
    }

  override def getAgentSessionTurn(
    sessionId: String,
    turnId: String,
    subagentId: Option[String]
  ): Future[AgentTurn] =
    getAgentSessionTurnCall(sessionId, turnId, subagentId).toFuture

  override def getAgentSessionTurnCall(
    sessionId: String,
    turnId: String,
    subagentId: Option[String]
  ): AsyncCall[AgentTurn] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.agent_sessions,
        Some(
          subagentId.fold(s"${PathSegment(sessionId)}/turns/${PathSegment(turnId)}")(id =>
            s"${PathSegment(sessionId)}/subagents/${PathSegment(id)}/turns/${PathSegment(turnId)}"
          )
        ),
        extraHeaders = betaHeaders
      ).map(_.asSafeJson[AgentTurn])
    }

  override def listAgentSessionSubagents(
    sessionId: String,
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String]
  ): Future[AgentsPage[AgentSubagent]] =
    listAgentSessionSubagentsCall(sessionId, limit, order, after).toFuture

  override def listAgentSessionSubagentsCall(
    sessionId: String,
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String]
  ): AsyncCall[AgentsPage[AgentSubagent]] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.agent_sessions,
        Some(s"${PathSegment(sessionId)}/subagents"),
        params = listParams(limit, order, after),
        extraHeaders = betaHeaders
      ).map(_.asSafeJson[AgentsPage[AgentSubagent]])
    }

  override def getAgentSessionSubagent(
    sessionId: String,
    subagentId: String
  ): Future[AgentSubagent] =
    getAgentSessionSubagentCall(sessionId, subagentId).toFuture

  override def getAgentSessionSubagentCall(
    sessionId: String,
    subagentId: String
  ): AsyncCall[AgentSubagent] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.agent_sessions,
        Some(s"${PathSegment(sessionId)}/subagents/${PathSegment(subagentId)}"),
        extraHeaders = betaHeaders
      ).map(_.asSafeJson[AgentSubagent])
    }

  // ---- artifacts ----

  override def listAgentSessionArtifacts(
    sessionId: String,
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String],
    environmentId: Option[String]
  ): Future[AgentsPage[AgentSessionArtifact]] =
    listAgentSessionArtifactsCall(sessionId, limit, order, after, environmentId).toFuture

  override def listAgentSessionArtifactsCall(
    sessionId: String,
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String],
    environmentId: Option[String]
  ): AsyncCall[AgentsPage[AgentSessionArtifact]] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.agent_sessions,
        Some(s"${PathSegment(sessionId)}/artifacts"),
        params = listParams(limit, order, after) :+ (Param.environment_id -> environmentId),
        extraHeaders = betaHeaders
      ).map(_.asSafeJson[AgentsPage[AgentSessionArtifact]])
    }

  override def getAgentSessionArtifact(
    sessionId: String,
    artifactId: String
  ): Future[AgentSessionArtifact] =
    getAgentSessionArtifactCall(sessionId, artifactId).toFuture

  override def getAgentSessionArtifactCall(
    sessionId: String,
    artifactId: String
  ): AsyncCall[AgentSessionArtifact] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.agent_sessions,
        Some(s"${PathSegment(sessionId)}/artifacts/${PathSegment(artifactId)}"),
        extraHeaders = betaHeaders
      ).map(_.asSafeJson[AgentSessionArtifact])
    }

  override def getAgentSessionArtifactContent(
    sessionId: String,
    artifactId: String
  ): Future[AsyncStream[Bytes]] =
    getAgentSessionArtifactContentCall(sessionId, artifactId).toFuture

  override def getAgentSessionArtifactContentCall(
    sessionId: String,
    artifactId: String
  ): AsyncCall[AsyncStream[Bytes]] =
    AsyncCall.defer {
      streamDownloadExistingCall(
        EndPoint.agent_sessions,
        "GET",
        Some(s"${PathSegment(sessionId)}/artifacts/${PathSegment(artifactId)}/content"),
        extraHeaders = betaHeaders
      )
    }

  override def deleteAgentSessionArtifact(
    sessionId: String,
    artifactId: String
  ): Future[AgentsDeleted] =
    deleteAgentSessionArtifactCall(sessionId, artifactId).toFuture

  override def deleteAgentSessionArtifactCall(
    sessionId: String,
    artifactId: String
  ): AsyncCall[AgentsDeleted] =
    AsyncCall.defer {
      execDELETECall(
        EndPoint.agent_sessions,
        Some(s"${PathSegment(sessionId)}/artifacts/${PathSegment(artifactId)}"),
        extraHeaders = betaHeaders
      ).map(_.asSafeJson[AgentsDeleted])
    }

  // ---- environments ----

  override def createAgentEnvironmentTemplate(
    settings: JsObject
  ): Future[AgentEnvironmentTemplate] =
    createAgentEnvironmentTemplateCall(settings).toFuture

  override def createAgentEnvironmentTemplateCall(
    settings: JsObject
  ): AsyncCall[AgentEnvironmentTemplate] =
    AsyncCall.defer {
      execPOSTBodyCall(
        EndPoint.agent_environment_templates,
        body = settings,
        extraHeaders = betaHeaders
      ).map(_.asSafeJson[AgentEnvironmentTemplate])
    }

  override def listAgentEnvironmentTemplates(
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String]
  ): Future[AgentsPage[AgentEnvironmentTemplate]] =
    listAgentEnvironmentTemplatesCall(limit, order, after).toFuture

  override def listAgentEnvironmentTemplatesCall(
    limit: Option[Int],
    order: Option[SortOrder],
    after: Option[String]
  ): AsyncCall[AgentsPage[AgentEnvironmentTemplate]] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.agent_environment_templates,
        params = listParams(limit, order, after),
        extraHeaders = betaHeaders
      ).map(_.asSafeJson[AgentsPage[AgentEnvironmentTemplate]])
    }

  override def getAgentEnvironmentTemplate(
    templateId: String
  ): Future[AgentEnvironmentTemplate] =
    getAgentEnvironmentTemplateCall(templateId).toFuture

  override def getAgentEnvironmentTemplateCall(
    templateId: String
  ): AsyncCall[AgentEnvironmentTemplate] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.agent_environment_templates,
        Some(PathSegment(templateId)),
        extraHeaders = betaHeaders
      ).map(_.asSafeJson[AgentEnvironmentTemplate])
    }

  override def updateAgentEnvironmentTemplate(
    templateId: String,
    settings: JsObject
  ): Future[AgentEnvironmentTemplate] =
    updateAgentEnvironmentTemplateCall(templateId, settings).toFuture

  override def updateAgentEnvironmentTemplateCall(
    templateId: String,
    settings: JsObject
  ): AsyncCall[AgentEnvironmentTemplate] =
    AsyncCall.defer {
      execPOSTBodyCall(
        EndPoint.agent_environment_templates,
        Some(PathSegment(templateId)),
        body = settings,
        extraHeaders = betaHeaders
      ).map(_.asSafeJson[AgentEnvironmentTemplate])
    }

  override def deleteAgentEnvironmentTemplate(templateId: String): Future[AgentsDeleted] =
    deleteAgentEnvironmentTemplateCall(templateId).toFuture

  override def deleteAgentEnvironmentTemplateCall(
    templateId: String
  ): AsyncCall[AgentsDeleted] =
    AsyncCall.defer {
      execDELETECall(
        EndPoint.agent_environment_templates,
        Some(PathSegment(templateId)),
        extraHeaders = betaHeaders
      ).map(_.asSafeJson[AgentsDeleted])
    }

  override def getAgentEnvironment(environmentId: String): Future[JsObject] =
    getAgentEnvironmentCall(environmentId).toFuture

  override def getAgentEnvironmentCall(
    environmentId: String
  ): AsyncCall[JsObject] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.agent_environments,
        Some(PathSegment(environmentId)),
        extraHeaders = betaHeaders
      ).map(_.asSafeJson[JsObject])
    }

  override def listAgentEnvironmentFiles(
    environmentId: String,
    path: Option[String],
    limit: Option[Int],
    order: Option[SortOrder],
    page: Option[String]
  ): Future[JsObject] =
    listAgentEnvironmentFilesCall(environmentId, path, limit, order, page).toFuture

  override def listAgentEnvironmentFilesCall(
    environmentId: String,
    path: Option[String],
    limit: Option[Int],
    order: Option[SortOrder],
    page: Option[String]
  ): AsyncCall[JsObject] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.agent_environments,
        Some(s"${PathSegment(environmentId)}/files"),
        params = Seq(
          Param.path -> path,
          Param.limit -> limit,
          Param.order -> order.map(_.toString),
          Param.page -> page
        ),
        extraHeaders = betaHeaders
      ).map(_.asSafeJson[JsObject])
    }

  override def addAgentEnvironmentFile(
    environmentId: String,
    file: JsObject
  ): Future[JsObject] =
    addAgentEnvironmentFileCall(environmentId, file).toFuture

  override def addAgentEnvironmentFileCall(
    environmentId: String,
    file: JsObject
  ): AsyncCall[JsObject] =
    AsyncCall.defer {
      execPOSTBodyCall(
        EndPoint.agent_environments,
        Some(s"${PathSegment(environmentId)}/files"),
        body = file,
        extraHeaders = betaHeaders
      ).map(_.asSafeJson[JsObject])
    }
}

object OpenAIAgentsServiceImpl {

  /** The beta header every Agents API call needs (the only `OpenAI-Beta` one sent). */
  val betaHeaders: Seq[(String, String)] = Seq("OpenAI-Beta" -> "agents=v1")
}
