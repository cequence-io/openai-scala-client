package io.cequence.openaiscala.service

import io.cequence.wsclient.stream.AsyncCall

import io.cequence.wsclient.stream.{AsyncStream, Bytes}
import io.cequence.openaiscala.domain.SortOrder
import io.cequence.openaiscala.domain.agents._
import play.api.libs.json.JsObject

import scala.concurrent.Future

/**
 * The Agents API (public beta, `OpenAI-Beta: agents=v1` - sent for you): durable cloud agents
 * on a managed Codex harness. An agent (reusable, or configured inline per session) runs in a
 * session, optionally with an environment (an OpenAI-hosted sandbox, a self-hosted machine, or
 * none); the application sends input events and receives the session's events and items.
 *
 * Streaming lives on the streamed service (`OpenAIStreamedServiceExtra`):
 * `createAgentSessionStreamed` (the create call's own stream, closed once the session idles)
 * and `streamAgentSessionEvents` (a subscription, held open - see
 * [[io.cequence.openaiscala.service.AgentSessionEvents]] to end it at the turn's end).
 *
 * Live facts (2026-09-30): a client function call pauses the session (`requires_action`, the
 * arguments a JSON object) until its [[AgentSessionInput.ToolResult]] is posted - answer it
 * promptly (the platform eventually moves on); a subscription opened mid-turn replays the
 * turn's items without text deltas; a session paused mid-turn cannot be deleted (409) before
 * it is cancelled ([[AgentSessionInput.Cancel]]).
 *
 * @see
 *   <a href="https://developers.openai.com/api/docs/guides/agents-api/overview">OpenAI Doc</a>
 */
trait OpenAIAgentsService extends OpenAIServiceConsts {

  // ---- agents ----

  /** Creates a reusable agent. */
  def createAgent(settings: CreateAgentSettings): Future[Agent]

  /**
   * `createAgent` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def createAgentCall(settings: CreateAgentSettings): AsyncCall[Agent] =
    AsyncCall.future(createAgent(settings))

  def listAgents(
    limit: Option[Int] = None,
    order: Option[SortOrder] = None,
    after: Option[String] = None
  ): Future[AgentsPage[Agent]]

  /**
   * `listAgents` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def listAgentsCall(
    limit: Option[Int] = None,
    order: Option[SortOrder] = None,
    after: Option[String] = None
  ): AsyncCall[AgentsPage[Agent]] =
    AsyncCall.future(listAgents(limit, order, after))

  def getAgent(agentId: String): Future[Agent]

  /**
   * `getAgent` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def getAgentCall(agentId: String): AsyncCall[Agent] =
    AsyncCall.future(getAgent(agentId))

  def updateAgent(
    agentId: String,
    settings: UpdateAgentSettings
  ): Future[Agent]

  /**
   * `updateAgent` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def updateAgentCall(
    agentId: String,
    settings: UpdateAgentSettings
  ): AsyncCall[Agent] =
    AsyncCall.future(updateAgent(agentId, settings))

  def deleteAgent(agentId: String): Future[AgentsDeleted]

  /**
   * `deleteAgent` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def deleteAgentCall(agentId: String): AsyncCall[AgentsDeleted] =
    AsyncCall.future(deleteAgent(agentId))

  // ---- sessions ----

  /**
   * Creates a session - the first `input`, if given, starts a turn that runs asynchronously
   * (follow it with `streamAgentSessionEvents`, or create the session with
   * `createAgentSessionStreamed` instead).
   */
  def createAgentSession(
    settings: CreateAgentSessionSettings,
    input: Option[AgentInput] = None
  ): Future[AgentSession]

  /**
   * `createAgentSession` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def createAgentSessionCall(
    settings: CreateAgentSessionSettings,
    input: Option[AgentInput] = None
  ): AsyncCall[AgentSession] =
    AsyncCall.future(createAgentSession(settings, input))

  def listAgentSessions(
    limit: Option[Int] = None,
    order: Option[SortOrder] = None,
    after: Option[String] = None,
    agentId: Option[String] = None
  ): Future[AgentsPage[AgentSession]]

  /**
   * `listAgentSessions` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def listAgentSessionsCall(
    limit: Option[Int] = None,
    order: Option[SortOrder] = None,
    after: Option[String] = None,
    agentId: Option[String] = None
  ): AsyncCall[AgentsPage[AgentSession]] =
    AsyncCall.future(listAgentSessions(limit, order, after, agentId))

  def getAgentSession(sessionId: String): Future[AgentSession]

  /**
   * `getAgentSession` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def getAgentSessionCall(sessionId: String): AsyncCall[AgentSession] =
    AsyncCall.future(getAgentSession(sessionId))

  /** Changes the session's agent configuration and / or metadata. */
  def updateAgentSession(
    sessionId: String,
    agent: Option[AgentConfig] = None,
    metadata: Option[Map[String, String]] = None
  ): Future[AgentSession]

  /**
   * `updateAgentSession` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def updateAgentSessionCall(
    sessionId: String,
    agent: Option[AgentConfig] = None,
    metadata: Option[Map[String, String]] = None
  ): AsyncCall[AgentSession] =
    AsyncCall.future(updateAgentSession(sessionId, agent, metadata))

  /** Deletes a session (and its environment); a turn in progress must be cancelled first. */
  def deleteAgentSession(sessionId: String): Future[AgentsDeleted]

  /**
   * `deleteAgentSession` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def deleteAgentSessionCall(sessionId: String): AsyncCall[AgentsDeleted] =
    AsyncCall.future(deleteAgentSession(sessionId))

  /**
   * Sends input events to a session - new messages, a function result, a cancellation, a
   * computer-use approval (accepted with 202; the effects arrive as session events).
   *
   * @param idempotencyKey
   *   makes a retried send safe (the `Idempotency-Key` header)
   */
  def sendAgentSessionEvents(
    sessionId: String,
    events: Seq[AgentSessionInput],
    idempotencyKey: Option[String] = None
  ): Future[Unit]

  /**
   * `sendAgentSessionEvents` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def sendAgentSessionEventsCall(
    sessionId: String,
    events: Seq[AgentSessionInput],
    idempotencyKey: Option[String] = None
  ): AsyncCall[Unit] =
    AsyncCall.future(sendAgentSessionEvents(sessionId, events, idempotencyKey))

  /**
   * The items of a session, or of one of its subagents (`subagentId`), or of one subagent turn
   * (`subagentId` + `turnId`).
   */
  def listAgentSessionItems(
    sessionId: String,
    limit: Option[Int] = None,
    order: Option[SortOrder] = None,
    after: Option[String] = None,
    subagentId: Option[String] = None,
    turnId: Option[String] = None
  ): Future[AgentsPage[AgentSessionItem]]

  /**
   * `listAgentSessionItems` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def listAgentSessionItemsCall(
    sessionId: String,
    limit: Option[Int] = None,
    order: Option[SortOrder] = None,
    after: Option[String] = None,
    subagentId: Option[String] = None,
    turnId: Option[String] = None
  ): AsyncCall[AgentsPage[AgentSessionItem]] =
    AsyncCall.future(listAgentSessionItems(sessionId, limit, order, after, subagentId, turnId))

  /** The turns of a session, or of one of its subagents. */
  def listAgentSessionTurns(
    sessionId: String,
    limit: Option[Int] = None,
    order: Option[SortOrder] = None,
    after: Option[String] = None,
    subagentId: Option[String] = None
  ): Future[AgentsPage[AgentTurn]]

  /**
   * `listAgentSessionTurns` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def listAgentSessionTurnsCall(
    sessionId: String,
    limit: Option[Int] = None,
    order: Option[SortOrder] = None,
    after: Option[String] = None,
    subagentId: Option[String] = None
  ): AsyncCall[AgentsPage[AgentTurn]] =
    AsyncCall.future(listAgentSessionTurns(sessionId, limit, order, after, subagentId))

  def getAgentSessionTurn(
    sessionId: String,
    turnId: String,
    subagentId: Option[String] = None
  ): Future[AgentTurn]

  /**
   * `getAgentSessionTurn` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def getAgentSessionTurnCall(
    sessionId: String,
    turnId: String,
    subagentId: Option[String] = None
  ): AsyncCall[AgentTurn] =
    AsyncCall.future(getAgentSessionTurn(sessionId, turnId, subagentId))

  def listAgentSessionSubagents(
    sessionId: String,
    limit: Option[Int] = None,
    order: Option[SortOrder] = None,
    after: Option[String] = None
  ): Future[AgentsPage[AgentSubagent]]

  /**
   * `listAgentSessionSubagents` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def listAgentSessionSubagentsCall(
    sessionId: String,
    limit: Option[Int] = None,
    order: Option[SortOrder] = None,
    after: Option[String] = None
  ): AsyncCall[AgentsPage[AgentSubagent]] =
    AsyncCall.future(listAgentSessionSubagents(sessionId, limit, order, after))

  def getAgentSessionSubagent(
    sessionId: String,
    subagentId: String
  ): Future[AgentSubagent]

  /**
   * `getAgentSessionSubagent` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def getAgentSessionSubagentCall(
    sessionId: String,
    subagentId: String
  ): AsyncCall[AgentSubagent] =
    AsyncCall.future(getAgentSessionSubagent(sessionId, subagentId))

  // ---- artifacts ----

  def listAgentSessionArtifacts(
    sessionId: String,
    limit: Option[Int] = None,
    order: Option[SortOrder] = None,
    after: Option[String] = None,
    environmentId: Option[String] = None
  ): Future[AgentsPage[AgentSessionArtifact]]

  /**
   * `listAgentSessionArtifacts` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def listAgentSessionArtifactsCall(
    sessionId: String,
    limit: Option[Int] = None,
    order: Option[SortOrder] = None,
    after: Option[String] = None,
    environmentId: Option[String] = None
  ): AsyncCall[AgentsPage[AgentSessionArtifact]] =
    AsyncCall.future(listAgentSessionArtifacts(sessionId, limit, order, after, environmentId))

  def getAgentSessionArtifact(
    sessionId: String,
    artifactId: String
  ): Future[AgentSessionArtifact]

  /**
   * `getAgentSessionArtifact` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def getAgentSessionArtifactCall(
    sessionId: String,
    artifactId: String
  ): AsyncCall[AgentSessionArtifact] =
    AsyncCall.future(getAgentSessionArtifact(sessionId, artifactId))

  /**
   * The artifact's content as a byte stream: the future completes once the response started,
   * with a SINGLE-RUN stream of the body (run or cancel it).
   */
  def getAgentSessionArtifactContent(
    sessionId: String,
    artifactId: String
  ): Future[AsyncStream[Bytes]]

  /**
   * `getAgentSessionArtifactContent` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def getAgentSessionArtifactContentCall(
    sessionId: String,
    artifactId: String
  ): AsyncCall[AsyncStream[Bytes]] =
    AsyncCall.future(getAgentSessionArtifactContent(sessionId, artifactId))

  def deleteAgentSessionArtifact(
    sessionId: String,
    artifactId: String
  ): Future[AgentsDeleted]

  /**
   * `deleteAgentSessionArtifact` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def deleteAgentSessionArtifactCall(
    sessionId: String,
    artifactId: String
  ): AsyncCall[AgentsDeleted] =
    AsyncCall.future(deleteAgentSessionArtifact(sessionId, artifactId))

  // ---- environments ----

  /**
   * Creates a reusable environment template - `settings` as JSON (`name`, `packages`,
   * `setup_commands`, `network`, `desktop`, `env`, `capability_directories`, `skills`,
   * `plugins`, `files`).
   */
  def createAgentEnvironmentTemplate(settings: JsObject): Future[AgentEnvironmentTemplate]

  /**
   * `createAgentEnvironmentTemplate` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def createAgentEnvironmentTemplateCall(settings: JsObject)
    : AsyncCall[AgentEnvironmentTemplate] =
    AsyncCall.future(createAgentEnvironmentTemplate(settings))

  def listAgentEnvironmentTemplates(
    limit: Option[Int] = None,
    order: Option[SortOrder] = None,
    after: Option[String] = None
  ): Future[AgentsPage[AgentEnvironmentTemplate]]

  /**
   * `listAgentEnvironmentTemplates` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def listAgentEnvironmentTemplatesCall(
    limit: Option[Int] = None,
    order: Option[SortOrder] = None,
    after: Option[String] = None
  ): AsyncCall[AgentsPage[AgentEnvironmentTemplate]] =
    AsyncCall.future(listAgentEnvironmentTemplates(limit, order, after))

  def getAgentEnvironmentTemplate(templateId: String): Future[AgentEnvironmentTemplate]

  /**
   * `getAgentEnvironmentTemplate` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def getAgentEnvironmentTemplateCall(templateId: String)
    : AsyncCall[AgentEnvironmentTemplate] =
    AsyncCall.future(getAgentEnvironmentTemplate(templateId))

  def updateAgentEnvironmentTemplate(
    templateId: String,
    settings: JsObject
  ): Future[AgentEnvironmentTemplate]

  /**
   * `updateAgentEnvironmentTemplate` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def updateAgentEnvironmentTemplateCall(
    templateId: String,
    settings: JsObject
  ): AsyncCall[AgentEnvironmentTemplate] =
    AsyncCall.future(updateAgentEnvironmentTemplate(templateId, settings))

  def deleteAgentEnvironmentTemplate(templateId: String): Future[AgentsDeleted]

  /**
   * `deleteAgentEnvironmentTemplate` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def deleteAgentEnvironmentTemplateCall(templateId: String): AsyncCall[AgentsDeleted] =
    AsyncCall.future(deleteAgentEnvironmentTemplate(templateId))

  /** A session's (hosted) environment - `type`, `status`, `plugins`, `skills`, `files`. */
  def getAgentEnvironment(environmentId: String): Future[JsObject]

  /**
   * `getAgentEnvironment` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def getAgentEnvironmentCall(environmentId: String): AsyncCall[JsObject] =
    AsyncCall.future(getAgentEnvironment(environmentId))

  /** The files of an environment, as returned (`data`, `next`, `has_more`). */
  def listAgentEnvironmentFiles(
    environmentId: String,
    path: Option[String] = None,
    limit: Option[Int] = None,
    order: Option[SortOrder] = None,
    page: Option[String] = None
  ): Future[JsObject]

  /**
   * `listAgentEnvironmentFiles` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def listAgentEnvironmentFilesCall(
    environmentId: String,
    path: Option[String] = None,
    limit: Option[Int] = None,
    order: Option[SortOrder] = None,
    page: Option[String] = None
  ): AsyncCall[JsObject] =
    AsyncCall.future(listAgentEnvironmentFiles(environmentId, path, limit, order, page))

  /**
   * Adds a file to an environment - `file` as JSON: an uploaded file's `file_id`, or its
   * inline content (see the API reference).
   */
  def addAgentEnvironmentFile(
    environmentId: String,
    file: JsObject
  ): Future[JsObject]

  /**
   * `addAgentEnvironmentFile` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def addAgentEnvironmentFileCall(
    environmentId: String,
    file: JsObject
  ): AsyncCall[JsObject] =
    AsyncCall.future(addAgentEnvironmentFile(environmentId, file))
}
