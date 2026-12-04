package io.cequence.openaiscala.anthropic.service

import io.cequence.wsclient.stream.AsyncCall

import io.cequence.openaiscala.anthropic.domain.managedagents.{
  Deployment,
  DeploymentRun,
  PagedResponse
}
import io.cequence.openaiscala.anthropic.domain.settings.{
  AnthropicCreateDeploymentSettings,
  AnthropicUpdateDeploymentSettings
}

import scala.concurrent.Future

/**
 * Anthropic Managed Agents API — deployment management. A deployment launches sessions for an
 * agent in an environment, on a schedule or on demand. Requires the
 * `managed-agents-2026-04-01` beta; not available on Bedrock.
 *
 * @see
 *   <a href="https://platform.claude.com/docs/en/api/beta/deployments">Anthropic Deployments
 *   API</a>
 */
trait AnthropicDeploymentService {

  /**
   * Creates a deployment (`POST /v1/deployments`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/deployments">Anthropic Deployments
   *   API</a>
   */
  def createDeployment(settings: AnthropicCreateDeploymentSettings): Future[Deployment]

  /**
   * `createDeployment` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def createDeploymentCall(settings: AnthropicCreateDeploymentSettings)
    : AsyncCall[Deployment] =
    AsyncCall.future(createDeployment(settings))

  /**
   * Lists deployments (`GET /v1/deployments`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/deployments">Anthropic Deployments
   *   API</a>
   */
  def listDeployments(
    agentId: Option[String] = None,
    status: Option[String] = None,
    createdAtGte: Option[String] = None,
    createdAtLte: Option[String] = None,
    includeArchived: Option[Boolean] = None,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): Future[PagedResponse[Deployment]]

  /**
   * `listDeployments` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def listDeploymentsCall(
    agentId: Option[String] = None,
    status: Option[String] = None,
    createdAtGte: Option[String] = None,
    createdAtLte: Option[String] = None,
    includeArchived: Option[Boolean] = None,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): AsyncCall[PagedResponse[Deployment]] =
    AsyncCall.future(
      listDeployments(
        agentId,
        status,
        createdAtGte,
        createdAtLte,
        includeArchived,
        limit,
        page
      )
    )

  /**
   * Retrieves a deployment (`GET /v1/deployments/{id}`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/deployments">Anthropic Deployments
   *   API</a>
   */
  def getDeployment(deploymentId: String): Future[Deployment]

  /**
   * `getDeployment` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def getDeploymentCall(deploymentId: String): AsyncCall[Deployment] =
    AsyncCall.future(getDeployment(deploymentId))

  /**
   * Updates a deployment (`POST /v1/deployments/{id}`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/deployments">Anthropic Deployments
   *   API</a>
   */
  def updateDeployment(
    deploymentId: String,
    settings: AnthropicUpdateDeploymentSettings
  ): Future[Deployment]

  /**
   * `updateDeployment` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def updateDeploymentCall(
    deploymentId: String,
    settings: AnthropicUpdateDeploymentSettings
  ): AsyncCall[Deployment] =
    AsyncCall.future(updateDeployment(deploymentId, settings))

  /**
   * Archives a deployment (`POST /v1/deployments/{id}/archive`); its status becomes `paused`.
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/deployments">Anthropic Deployments
   *   API</a>
   */
  def archiveDeployment(deploymentId: String): Future[Deployment]

  /**
   * `archiveDeployment` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def archiveDeploymentCall(deploymentId: String): AsyncCall[Deployment] =
    AsyncCall.future(archiveDeployment(deploymentId))

  /**
   * Pauses a deployment (`POST /v1/deployments/{id}/pause`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/deployments">Anthropic Deployments
   *   API</a>
   */
  def pauseDeployment(deploymentId: String): Future[Deployment]

  /**
   * `pauseDeployment` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def pauseDeploymentCall(deploymentId: String): AsyncCall[Deployment] =
    AsyncCall.future(pauseDeployment(deploymentId))

  /**
   * Resumes a paused deployment (`POST /v1/deployments/{id}/unpause`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/deployments">Anthropic Deployments
   *   API</a>
   */
  def unpauseDeployment(deploymentId: String): Future[Deployment]

  /**
   * `unpauseDeployment` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def unpauseDeploymentCall(deploymentId: String): AsyncCall[Deployment] =
    AsyncCall.future(unpauseDeployment(deploymentId))

  /**
   * Triggers an immediate run of a deployment (`POST /v1/deployments/{id}/run`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/deployments">Anthropic Deployments
   *   API</a>
   */
  def runDeployment(deploymentId: String): Future[DeploymentRun]

  /**
   * `runDeployment` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def runDeploymentCall(deploymentId: String): AsyncCall[DeploymentRun] =
    AsyncCall.future(runDeployment(deploymentId))

  /**
   * Lists a deployment's runs (`GET /v1/deployment_runs?deployment_id=...`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/deployments">Anthropic Deployments
   *   API</a>
   */
  def listDeploymentRuns(
    deploymentId: String,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): Future[PagedResponse[DeploymentRun]]

  /**
   * `listDeploymentRuns` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def listDeploymentRunsCall(
    deploymentId: String,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): AsyncCall[PagedResponse[DeploymentRun]] =
    AsyncCall.future(listDeploymentRuns(deploymentId, limit, page))
}
