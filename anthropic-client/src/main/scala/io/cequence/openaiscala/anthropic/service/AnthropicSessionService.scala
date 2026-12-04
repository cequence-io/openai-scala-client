package io.cequence.openaiscala.anthropic.service

import io.cequence.wsclient.stream.AsyncCall

import io.cequence.wsclient.stream.AsyncStream
import io.cequence.openaiscala.anthropic.domain.managedagents.{
  PagedResponse,
  Session,
  SessionDeleteResponse,
  SessionEvent,
  SessionEventEnvelope,
  SessionResource,
  SessionStatus,
  SessionThread
}
import io.cequence.openaiscala.anthropic.domain.settings.{
  AnthropicCreateSessionSettings,
  AnthropicUpdateSessionSettings
}

import io.cequence.openaiscala.service.CancellableCalls

import scala.concurrent.Future

/**
 * Anthropic Managed Agents API — session management, events, resources, and threads. A session
 * is a stateful run of an agent inside an environment. Requires the
 * `managed-agents-2026-04-01` beta; not available on Bedrock.
 *
 * @see
 *   <a href="https://platform.claude.com/docs/en/api/beta/sessions">Anthropic Sessions API</a>
 */
trait AnthropicSessionService {

  /**
   * Creates a session (`POST /v1/sessions`). Blocks until resources are mounted.
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/sessions">Anthropic Sessions
   *   API</a>
   */
  def createSession(settings: AnthropicCreateSessionSettings): Future[Session]

  /**
   * `createSession` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def createSessionCall(settings: AnthropicCreateSessionSettings): AsyncCall[Session] =
    AsyncCall.future(createSession(settings))

  /**
   * Lists sessions (`GET /v1/sessions`).
   *
   * @param statuses
   *   Filter by session status.
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/sessions">Anthropic Sessions
   *   API</a>
   */
  def listSessions(
    agentId: Option[String] = None,
    agentVersion: Option[Int] = None,
    deploymentId: Option[String] = None,
    memoryStoreId: Option[String] = None,
    statuses: Seq[SessionStatus] = Nil,
    createdAtGte: Option[String] = None,
    createdAtLte: Option[String] = None,
    order: Option[String] = None,
    includeArchived: Option[Boolean] = None,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): Future[PagedResponse[Session]]

  /**
   * `listSessions` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def listSessionsCall(
    agentId: Option[String] = None,
    agentVersion: Option[Int] = None,
    deploymentId: Option[String] = None,
    memoryStoreId: Option[String] = None,
    statuses: Seq[SessionStatus] = Nil,
    createdAtGte: Option[String] = None,
    createdAtLte: Option[String] = None,
    order: Option[String] = None,
    includeArchived: Option[Boolean] = None,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): AsyncCall[PagedResponse[Session]] =
    AsyncCall.future(
      listSessions(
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
      )
    )

  /**
   * Retrieves a session (`GET /v1/sessions/{id}`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/sessions">Anthropic Sessions
   *   API</a>
   */
  def getSession(sessionId: String): Future[Session]

  /**
   * `getSession` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def getSessionCall(sessionId: String): AsyncCall[Session] =
    AsyncCall.future(getSession(sessionId))

  /**
   * Updates a session's title/metadata (`POST /v1/sessions/{id}`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/sessions">Anthropic Sessions
   *   API</a>
   */
  def updateSession(
    sessionId: String,
    settings: AnthropicUpdateSessionSettings
  ): Future[Session]

  /**
   * `updateSession` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def updateSessionCall(
    sessionId: String,
    settings: AnthropicUpdateSessionSettings
  ): AsyncCall[Session] =
    AsyncCall.future(updateSession(sessionId, settings))

  /**
   * Deletes a session (`DELETE /v1/sessions/{id}`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/sessions">Anthropic Sessions
   *   API</a>
   */
  def deleteSession(sessionId: String): Future[SessionDeleteResponse]

  /**
   * `deleteSession` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def deleteSessionCall(sessionId: String): AsyncCall[SessionDeleteResponse] =
    AsyncCall.future(deleteSession(sessionId))

  /**
   * Archives a session (`POST /v1/sessions/{id}/archive`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/sessions">Anthropic Sessions
   *   API</a>
   */
  def archiveSession(sessionId: String): Future[Session]

  /**
   * `archiveSession` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def archiveSessionCall(sessionId: String): AsyncCall[Session] =
    AsyncCall.future(archiveSession(sessionId))

  // -- Events --

  /**
   * Sends one or more events to a session (`POST /v1/sessions/{id}/events`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/sessions/events">Anthropic Session
   *   Events API</a>
   */
  def sendSessionEvents(
    sessionId: String,
    events: Seq[SessionEvent]
  ): Future[Unit]

  /**
   * `sendSessionEvents` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def sendSessionEventsCall(
    sessionId: String,
    events: Seq[SessionEvent]
  ): AsyncCall[Unit] =
    AsyncCall.future(sendSessionEvents(sessionId, events))

  /**
   * Lists a session's events (`GET /v1/sessions/{id}/events`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/sessions/events">Anthropic Session
   *   Events API</a>
   */
  def listSessionEvents(
    sessionId: String,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): Future[PagedResponse[SessionEventEnvelope]]

  /**
   * `listSessionEvents` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def listSessionEventsCall(
    sessionId: String,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): AsyncCall[PagedResponse[SessionEventEnvelope]] =
    AsyncCall.future(listSessionEvents(sessionId, limit, page))

  /**
   * Streams a session's events via SSE (`GET /v1/sessions/{id}/events/stream`). The stream is
   * cold: it connects when it runs, and the session delivers only the events that happen while
   * a subscription is live - to send events (a kickoff, tool confirmations) without missing
   * what they cause, use [[subscribeSessionEvents]].
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/sessions/events">Anthropic Session
   *   Events API</a>
   */
  def streamSessionEvents(sessionId: String): AsyncStream[SessionEventEnvelope]

  /**
   * [[streamSessionEvents]], subscribed: the future completes once the server confirmed the
   * subscription (its first frame, which comes with the response), with the session's events
   * from then on as a SINGLE-RUN stream - the shape of the official SDKs'
   * `events.stream(...)`. Send the events that start or resume a turn after it completed, then
   * run the stream; run it once, or cancel it (`run(_ => ()).cancel()`) - an abandoned one
   * holds its connection (the server keeps it open with a keepalive every 30 s). A second run
   * fails: it could not be the same subscription. To reconnect without missing events,
   * subscribe, list the history ([[listSessionEvents]]) and skip the events it had, by id. On
   * an Akka, Pekko or ZIO engine the stream stays the engine's own.
   */
  def subscribeSessionEvents(sessionId: String): Future[AsyncStream[SessionEventEnvelope]]

  /**
   * `subscribeSessionEvents` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`. The default runs
   * `subscribeSessionEvents` per run, and a run cancelled before the subscription arrived
   * releases it once it does (its connection is not left open); the library's services
   * override it natively.
   */
  def subscribeSessionEventsCall(sessionId: String)
    : AsyncCall[AsyncStream[SessionEventEnvelope]] =
    CancellableCalls.releasingLateStream("anthropic-sessions")(() =>
      subscribeSessionEvents(sessionId)
    )

  // -- Resources --

  /**
   * Attaches a resource to a session (`POST /v1/sessions/{id}/resources`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/sessions/resources">Anthropic
   *   Session Resources API</a>
   */
  def addSessionResource(
    sessionId: String,
    resource: SessionResource
  ): Future[SessionResource]

  /**
   * `addSessionResource` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def addSessionResourceCall(
    sessionId: String,
    resource: SessionResource
  ): AsyncCall[SessionResource] =
    AsyncCall.future(addSessionResource(sessionId, resource))

  /**
   * Lists a session's resources (`GET /v1/sessions/{id}/resources`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/sessions/resources">Anthropic
   *   Session Resources API</a>
   */
  def listSessionResources(
    sessionId: String,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): Future[PagedResponse[SessionResource]]

  /**
   * `listSessionResources` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def listSessionResourcesCall(
    sessionId: String,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): AsyncCall[PagedResponse[SessionResource]] =
    AsyncCall.future(listSessionResources(sessionId, limit, page))

  /**
   * Retrieves a session resource (`GET /v1/sessions/{id}/resources/{resourceId}`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/sessions/resources">Anthropic
   *   Session Resources API</a>
   */
  def getSessionResource(
    sessionId: String,
    resourceId: String
  ): Future[SessionResource]

  /**
   * `getSessionResource` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def getSessionResourceCall(
    sessionId: String,
    resourceId: String
  ): AsyncCall[SessionResource] =
    AsyncCall.future(getSessionResource(sessionId, resourceId))

  /**
   * Updates a session resource (`POST /v1/sessions/{id}/resources/{resourceId}`). Currently
   * the only mutable field is the refreshed GitHub `authorization_token`.
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/sessions/resources">Anthropic
   *   Session Resources API</a>
   */
  def updateSessionResource(
    sessionId: String,
    resourceId: String,
    authorizationToken: String
  ): Future[SessionResource]

  /**
   * `updateSessionResource` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def updateSessionResourceCall(
    sessionId: String,
    resourceId: String,
    authorizationToken: String
  ): AsyncCall[SessionResource] =
    AsyncCall.future(updateSessionResource(sessionId, resourceId, authorizationToken))

  /**
   * Removes a session resource (`DELETE /v1/sessions/{id}/resources/{resourceId}`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/sessions/resources">Anthropic
   *   Session Resources API</a>
   */
  def deleteSessionResource(
    sessionId: String,
    resourceId: String
  ): Future[Unit]

  /**
   * `deleteSessionResource` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def deleteSessionResourceCall(
    sessionId: String,
    resourceId: String
  ): AsyncCall[Unit] =
    AsyncCall.future(deleteSessionResource(sessionId, resourceId))

  // -- Threads (multiagent) --

  /**
   * Lists a session's subagent threads (`GET /v1/sessions/{id}/threads`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/sessions/threads">Anthropic
   *   Session Threads API</a>
   */
  def listSessionThreads(
    sessionId: String,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): Future[PagedResponse[SessionThread]]

  /**
   * `listSessionThreads` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def listSessionThreadsCall(
    sessionId: String,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): AsyncCall[PagedResponse[SessionThread]] =
    AsyncCall.future(listSessionThreads(sessionId, limit, page))

  /**
   * Retrieves a thread (`GET /v1/sessions/{id}/threads/{threadId}`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/sessions/threads">Anthropic
   *   Session Threads API</a>
   */
  def getSessionThread(
    sessionId: String,
    threadId: String
  ): Future[SessionThread]

  /**
   * `getSessionThread` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def getSessionThreadCall(
    sessionId: String,
    threadId: String
  ): AsyncCall[SessionThread] =
    AsyncCall.future(getSessionThread(sessionId, threadId))

  /**
   * Archives a thread (`POST /v1/sessions/{id}/threads/{threadId}/archive`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/sessions/threads">Anthropic
   *   Session Threads API</a>
   */
  def archiveSessionThread(
    sessionId: String,
    threadId: String
  ): Future[SessionThread]

  /**
   * `archiveSessionThread` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def archiveSessionThreadCall(
    sessionId: String,
    threadId: String
  ): AsyncCall[SessionThread] =
    AsyncCall.future(archiveSessionThread(sessionId, threadId))
}
