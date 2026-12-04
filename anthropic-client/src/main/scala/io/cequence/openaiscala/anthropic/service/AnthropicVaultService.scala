package io.cequence.openaiscala.anthropic.service

import io.cequence.wsclient.stream.AsyncCall

import io.cequence.openaiscala.anthropic.domain.managedagents.{
  Credential,
  PagedResponse,
  Vault
}
import io.cequence.openaiscala.anthropic.domain.settings.{
  AnthropicCreateCredentialSettings,
  AnthropicCreateVaultSettings,
  AnthropicUpdateCredentialSettings,
  AnthropicUpdateVaultSettings
}
import play.api.libs.json.JsObject

import scala.concurrent.Future

/**
 * Anthropic Managed Agents API — vault management. Vaults store credentials (e.g. MCP OAuth
 * tokens) attached to sessions via `vaultIds`. Requires the `managed-agents-2026-04-01` beta;
 * not available on Bedrock.
 *
 * @see
 *   <a href="https://platform.claude.com/docs/en/api/beta/vaults">Anthropic Vaults API</a>
 */
trait AnthropicVaultService {

  /**
   * Creates a vault (`POST /v1/vaults`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/vaults">Anthropic Vaults API</a>
   */
  def createVault(settings: AnthropicCreateVaultSettings): Future[Vault]

  /**
   * `createVault` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def createVaultCall(settings: AnthropicCreateVaultSettings): AsyncCall[Vault] =
    AsyncCall.future(createVault(settings))

  /**
   * Lists vaults (`GET /v1/vaults`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/vaults">Anthropic Vaults API</a>
   */
  def listVaults(
    includeArchived: Option[Boolean] = None,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): Future[PagedResponse[Vault]]

  /**
   * `listVaults` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def listVaultsCall(
    includeArchived: Option[Boolean] = None,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): AsyncCall[PagedResponse[Vault]] =
    AsyncCall.future(listVaults(includeArchived, limit, page))

  /**
   * Retrieves a vault (`GET /v1/vaults/{id}`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/vaults">Anthropic Vaults API</a>
   */
  def getVault(vaultId: String): Future[Vault]

  /**
   * `getVault` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def getVaultCall(vaultId: String): AsyncCall[Vault] =
    AsyncCall.future(getVault(vaultId))

  /**
   * Updates a vault (`POST /v1/vaults/{id}`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/vaults">Anthropic Vaults API</a>
   */
  def updateVault(
    vaultId: String,
    settings: AnthropicUpdateVaultSettings
  ): Future[Vault]

  /**
   * `updateVault` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def updateVaultCall(
    vaultId: String,
    settings: AnthropicUpdateVaultSettings
  ): AsyncCall[Vault] =
    AsyncCall.future(updateVault(vaultId, settings))

  /**
   * Deletes a vault (`DELETE /v1/vaults/{id}`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/vaults">Anthropic Vaults API</a>
   */
  def deleteVault(vaultId: String): Future[Unit]

  /**
   * `deleteVault` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def deleteVaultCall(vaultId: String): AsyncCall[Unit] =
    AsyncCall.future(deleteVault(vaultId))

  /**
   * Archives a vault (`POST /v1/vaults/{id}/archive`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/vaults">Anthropic Vaults API</a>
   */
  def archiveVault(vaultId: String): Future[Vault]

  /**
   * `archiveVault` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def archiveVaultCall(vaultId: String): AsyncCall[Vault] =
    AsyncCall.future(archiveVault(vaultId))

  // -- Credentials (vault sub-resource) --

  /**
   * Creates a credential (`POST /v1/vaults/{vaultId}/credentials`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/vaults/credentials">Anthropic
   *   Credentials API</a>
   */
  def createCredential(
    vaultId: String,
    settings: AnthropicCreateCredentialSettings
  ): Future[Credential]

  /**
   * `createCredential` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def createCredentialCall(
    vaultId: String,
    settings: AnthropicCreateCredentialSettings
  ): AsyncCall[Credential] =
    AsyncCall.future(createCredential(vaultId, settings))

  /**
   * Lists credentials in a vault (`GET /v1/vaults/{vaultId}/credentials`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/vaults/credentials">Anthropic
   *   Credentials API</a>
   */
  def listCredentials(
    vaultId: String,
    includeArchived: Option[Boolean] = None,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): Future[PagedResponse[Credential]]

  /**
   * `listCredentials` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def listCredentialsCall(
    vaultId: String,
    includeArchived: Option[Boolean] = None,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): AsyncCall[PagedResponse[Credential]] =
    AsyncCall.future(listCredentials(vaultId, includeArchived, limit, page))

  /**
   * Retrieves a credential (`GET /v1/vaults/{vaultId}/credentials/{credentialId}`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/vaults/credentials">Anthropic
   *   Credentials API</a>
   */
  def getCredential(
    vaultId: String,
    credentialId: String
  ): Future[Credential]

  /**
   * `getCredential` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def getCredentialCall(
    vaultId: String,
    credentialId: String
  ): AsyncCall[Credential] =
    AsyncCall.future(getCredential(vaultId, credentialId))

  /**
   * Updates a credential (`POST /v1/vaults/{vaultId}/credentials/{credentialId}`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/vaults/credentials">Anthropic
   *   Credentials API</a>
   */
  def updateCredential(
    vaultId: String,
    credentialId: String,
    settings: AnthropicUpdateCredentialSettings
  ): Future[Credential]

  /**
   * `updateCredential` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def updateCredentialCall(
    vaultId: String,
    credentialId: String,
    settings: AnthropicUpdateCredentialSettings
  ): AsyncCall[Credential] =
    AsyncCall.future(updateCredential(vaultId, credentialId, settings))

  /**
   * Deletes a credential (`DELETE /v1/vaults/{vaultId}/credentials/{credentialId}`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/vaults/credentials">Anthropic
   *   Credentials API</a>
   */
  def deleteCredential(
    vaultId: String,
    credentialId: String
  ): Future[Unit]

  /**
   * `deleteCredential` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def deleteCredentialCall(
    vaultId: String,
    credentialId: String
  ): AsyncCall[Unit] =
    AsyncCall.future(deleteCredential(vaultId, credentialId))

  /**
   * Archives a credential (`POST /v1/vaults/{vaultId}/credentials/{credentialId}/archive`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/vaults/credentials">Anthropic
   *   Credentials API</a>
   */
  def archiveCredential(
    vaultId: String,
    credentialId: String
  ): Future[Credential]

  /**
   * `archiveCredential` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def archiveCredentialCall(
    vaultId: String,
    credentialId: String
  ): AsyncCall[Credential] =
    AsyncCall.future(archiveCredential(vaultId, credentialId))

  /**
   * Validates an MCP OAuth credential (`POST
   * /v1/vaults/{vaultId}/credentials/{credentialId}/mcp_oauth_validate`). The probe result
   * schema is detailed and unpublished, so the raw JSON response is returned.
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/vaults/credentials">Anthropic
   *   Credentials API</a>
   */
  def mcpOAuthValidateCredential(
    vaultId: String,
    credentialId: String
  ): Future[JsObject]

  /**
   * `mcpOAuthValidateCredential` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def mcpOAuthValidateCredentialCall(
    vaultId: String,
    credentialId: String
  ): AsyncCall[JsObject] =
    AsyncCall.future(mcpOAuthValidateCredential(vaultId, credentialId))
}
