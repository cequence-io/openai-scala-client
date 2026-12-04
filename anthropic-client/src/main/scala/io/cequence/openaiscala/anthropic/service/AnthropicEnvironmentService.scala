package io.cequence.openaiscala.anthropic.service

import io.cequence.wsclient.stream.AsyncCall

import io.cequence.openaiscala.anthropic.domain.managedagents.{
  Environment,
  EnvironmentDeleteResponse,
  PagedResponse,
  SelfHostedWork,
  WorkHeartbeatResponse,
  WorkQueueStats
}
import io.cequence.openaiscala.anthropic.domain.settings.{
  AnthropicCreateEnvironmentSettings,
  AnthropicUpdateEnvironmentSettings
}

import scala.concurrent.Future

/**
 * Anthropic Managed Agents API — environment management. An environment is a reusable
 * container-provisioning template (cloud or self-hosted) that sessions reference. Requires the
 * `managed-agents-2026-04-01` beta; not available on Bedrock.
 *
 * @see
 *   <a href="https://platform.claude.com/docs/en/api/beta/environments">Anthropic Environments
 *   API</a>
 */
trait AnthropicEnvironmentService {

  /**
   * Creates an environment (`POST /v1/environments`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/environments">Anthropic
   *   Environments API</a>
   */
  def createEnvironment(
    settings: AnthropicCreateEnvironmentSettings
  ): Future[Environment]

  /**
   * `createEnvironment` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def createEnvironmentCall(
    settings: AnthropicCreateEnvironmentSettings
  ): AsyncCall[Environment] =
    AsyncCall.future(createEnvironment(settings))

  /**
   * Lists environments (`GET /v1/environments`).
   *
   * @param includeArchived
   *   Whether to include archived environments.
   * @param limit
   *   Max results per page.
   * @param page
   *   Pagination cursor from a previous response's `nextPage`.
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/environments">Anthropic
   *   Environments API</a>
   */
  def listEnvironments(
    includeArchived: Option[Boolean] = None,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): Future[PagedResponse[Environment]]

  /**
   * `listEnvironments` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def listEnvironmentsCall(
    includeArchived: Option[Boolean] = None,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): AsyncCall[PagedResponse[Environment]] =
    AsyncCall.future(listEnvironments(includeArchived, limit, page))

  /**
   * Retrieves an environment (`GET /v1/environments/{id}`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/environments">Anthropic
   *   Environments API</a>
   */
  def getEnvironment(environmentId: String): Future[Environment]

  /**
   * `getEnvironment` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def getEnvironmentCall(environmentId: String): AsyncCall[Environment] =
    AsyncCall.future(getEnvironment(environmentId))

  /**
   * Updates an environment (`POST /v1/environments/{id}`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/environments">Anthropic
   *   Environments API</a>
   */
  def updateEnvironment(
    environmentId: String,
    settings: AnthropicUpdateEnvironmentSettings
  ): Future[Environment]

  /**
   * `updateEnvironment` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def updateEnvironmentCall(
    environmentId: String,
    settings: AnthropicUpdateEnvironmentSettings
  ): AsyncCall[Environment] =
    AsyncCall.future(updateEnvironment(environmentId, settings))

  /**
   * Deletes an environment (`DELETE /v1/environments/{id}`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/environments">Anthropic
   *   Environments API</a>
   */
  def deleteEnvironment(environmentId: String): Future[EnvironmentDeleteResponse]

  /**
   * `deleteEnvironment` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def deleteEnvironmentCall(environmentId: String): AsyncCall[EnvironmentDeleteResponse] =
    AsyncCall.future(deleteEnvironment(environmentId))

  /**
   * Archives an environment (`POST /v1/environments/{id}/archive`). Archived environments
   * cannot back new sessions. Permanent — there is no unarchive.
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/environments">Anthropic
   *   Environments API</a>
   */
  def archiveEnvironment(environmentId: String): Future[Environment]

  /**
   * `archiveEnvironment` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def archiveEnvironmentCall(environmentId: String): AsyncCall[Environment] =
    AsyncCall.future(archiveEnvironment(environmentId))

  // -- Self-hosted work queue --
  // These endpoints are normally driven automatically by the SDK/CLI environment worker; they
  // are exposed here for completeness and advanced/self-hosted orchestration.

  /**
   * Lists work items in an environment (`GET /v1/environments/{id}/work`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/environments/work">Anthropic
   *   Environment Work API</a>
   */
  def listWork(
    environmentId: String,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): Future[PagedResponse[SelfHostedWork]]

  /**
   * `listWork` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def listWorkCall(
    environmentId: String,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): AsyncCall[PagedResponse[SelfHostedWork]] =
    AsyncCall.future(listWork(environmentId, limit, page))

  /**
   * Retrieves a work item (`GET /v1/environments/{id}/work/{workId}`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/environments/work">Anthropic
   *   Environment Work API</a>
   */
  def getWork(
    environmentId: String,
    workId: String
  ): Future[SelfHostedWork]

  /**
   * `getWork` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def getWorkCall(
    environmentId: String,
    workId: String
  ): AsyncCall[SelfHostedWork] =
    AsyncCall.future(getWork(environmentId, workId))

  /**
   * Long-polls for a work item (`GET /v1/environments/{id}/work/poll`).
   *
   * @param blockMs
   *   How long (1-999 ms) to wait for work; non-blocking if omitted.
   * @param reclaimOlderThanMs
   *   Reclaim unacknowledged work older than this (default 5000ms).
   * @param workerId
   *   Worker identifier, sent as the `Anthropic-Worker-ID` header for queue metrics.
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/environments/work">Anthropic
   *   Environment Work API</a>
   */
  def pollWork(
    environmentId: String,
    blockMs: Option[Int] = None,
    reclaimOlderThanMs: Option[Int] = None,
    workerId: Option[String] = None
  ): Future[SelfHostedWork]

  /**
   * `pollWork` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def pollWorkCall(
    environmentId: String,
    blockMs: Option[Int] = None,
    reclaimOlderThanMs: Option[Int] = None,
    workerId: Option[String] = None
  ): AsyncCall[SelfHostedWork] =
    AsyncCall.future(pollWork(environmentId, blockMs, reclaimOlderThanMs, workerId))

  /**
   * Acknowledges a work item (`POST /v1/environments/{id}/work/{workId}/ack`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/environments/work">Anthropic
   *   Environment Work API</a>
   */
  def acknowledgeWork(
    environmentId: String,
    workId: String
  ): Future[SelfHostedWork]

  /**
   * `acknowledgeWork` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def acknowledgeWorkCall(
    environmentId: String,
    workId: String
  ): AsyncCall[SelfHostedWork] =
    AsyncCall.future(acknowledgeWork(environmentId, workId))

  /**
   * Records a heartbeat (`POST /v1/environments/{id}/work/{workId}/heartbeat`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/environments/work">Anthropic
   *   Environment Work API</a>
   */
  def recordWorkHeartbeat(
    environmentId: String,
    workId: String,
    desiredTtlSeconds: Option[Int] = None,
    expectedLastHeartbeat: Option[String] = None
  ): Future[WorkHeartbeatResponse]

  /**
   * `recordWorkHeartbeat` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def recordWorkHeartbeatCall(
    environmentId: String,
    workId: String,
    desiredTtlSeconds: Option[Int] = None,
    expectedLastHeartbeat: Option[String] = None
  ): AsyncCall[WorkHeartbeatResponse] =
    AsyncCall.future(
      recordWorkHeartbeat(environmentId, workId, desiredTtlSeconds, expectedLastHeartbeat)
    )

  /**
   * Stops a work item (`POST /v1/environments/{id}/work/{workId}/stop`).
   *
   * @param force
   *   Stop even if the worker has not acknowledged; defaults to the server's behavior.
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/environments/work">Anthropic
   *   Environment Work API</a>
   */
  def stopWork(
    environmentId: String,
    workId: String,
    force: Option[Boolean] = None
  ): Future[SelfHostedWork]

  /**
   * `stopWork` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def stopWorkCall(
    environmentId: String,
    workId: String,
    force: Option[Boolean] = None
  ): AsyncCall[SelfHostedWork] =
    AsyncCall.future(stopWork(environmentId, workId, force))

  /**
   * Updates a work item's metadata with merge semantics (`POST
   * /v1/environments/{id}/work/{workId}`). A `None` value deletes the key.
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/environments/work">Anthropic
   *   Environment Work API</a>
   */
  def updateWork(
    environmentId: String,
    workId: String,
    metadata: Map[String, Option[String]]
  ): Future[SelfHostedWork]

  /**
   * `updateWork` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def updateWorkCall(
    environmentId: String,
    workId: String,
    metadata: Map[String, Option[String]]
  ): AsyncCall[SelfHostedWork] =
    AsyncCall.future(updateWork(environmentId, workId, metadata))

  /**
   * Work-queue statistics (`GET /v1/environments/{id}/work/stats`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/environments/work">Anthropic
   *   Environment Work API</a>
   */
  def getWorkQueueStats(environmentId: String): Future[WorkQueueStats]

  /**
   * `getWorkQueueStats` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def getWorkQueueStatsCall(environmentId: String): AsyncCall[WorkQueueStats] =
    AsyncCall.future(getWorkQueueStats(environmentId))
}
