package io.cequence.openaiscala.anthropic.service

import io.cequence.wsclient.stream.AsyncCall

import io.cequence.openaiscala.anthropic.domain.managedagents.{
  Memory,
  MemoryEntry,
  MemoryStore,
  MemoryVersion,
  MemoryVersionOperation,
  MemoryView,
  PagedResponse
}
import io.cequence.openaiscala.anthropic.domain.settings.{
  AnthropicCreateMemoryStoreSettings,
  AnthropicUpdateMemoryStoreSettings
}

import scala.concurrent.Future

/**
 * Anthropic Managed Agents API — memory stores, memories, and memory versions. A memory store
 * is workspace-scoped persistent text that survives across sessions. Requires the
 * `managed-agents-2026-04-01` beta; not available on Bedrock.
 *
 * @see
 *   <a href="https://platform.claude.com/docs/en/api/beta/memory_stores">Anthropic Memory
 *   Stores API</a>
 */
trait AnthropicMemoryStoreService {

  /**
   * Creates a memory store (`POST /v1/memory_stores`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/memory_stores">Anthropic Memory
   *   Stores API</a>
   */
  def createMemoryStore(settings: AnthropicCreateMemoryStoreSettings): Future[MemoryStore]

  /**
   * `createMemoryStore` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def createMemoryStoreCall(settings: AnthropicCreateMemoryStoreSettings)
    : AsyncCall[MemoryStore] =
    AsyncCall.future(createMemoryStore(settings))

  /**
   * Lists memory stores (`GET /v1/memory_stores`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/memory_stores">Anthropic Memory
   *   Stores API</a>
   */
  def listMemoryStores(
    includeArchived: Option[Boolean] = None,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): Future[PagedResponse[MemoryStore]]

  /**
   * `listMemoryStores` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def listMemoryStoresCall(
    includeArchived: Option[Boolean] = None,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): AsyncCall[PagedResponse[MemoryStore]] =
    AsyncCall.future(listMemoryStores(includeArchived, limit, page))

  /**
   * Retrieves a memory store (`GET /v1/memory_stores/{id}`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/memory_stores">Anthropic Memory
   *   Stores API</a>
   */
  def getMemoryStore(memoryStoreId: String): Future[MemoryStore]

  /**
   * `getMemoryStore` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def getMemoryStoreCall(memoryStoreId: String): AsyncCall[MemoryStore] =
    AsyncCall.future(getMemoryStore(memoryStoreId))

  /**
   * Updates a memory store (`POST /v1/memory_stores/{id}`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/memory_stores">Anthropic Memory
   *   Stores API</a>
   */
  def updateMemoryStore(
    memoryStoreId: String,
    settings: AnthropicUpdateMemoryStoreSettings
  ): Future[MemoryStore]

  /**
   * `updateMemoryStore` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def updateMemoryStoreCall(
    memoryStoreId: String,
    settings: AnthropicUpdateMemoryStoreSettings
  ): AsyncCall[MemoryStore] =
    AsyncCall.future(updateMemoryStore(memoryStoreId, settings))

  /**
   * Deletes a memory store (`DELETE /v1/memory_stores/{id}`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/memory_stores">Anthropic Memory
   *   Stores API</a>
   */
  def deleteMemoryStore(memoryStoreId: String): Future[Unit]

  /**
   * `deleteMemoryStore` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def deleteMemoryStoreCall(memoryStoreId: String): AsyncCall[Unit] =
    AsyncCall.future(deleteMemoryStore(memoryStoreId))

  /**
   * Archives a memory store (`POST /v1/memory_stores/{id}/archive`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/memory_stores">Anthropic Memory
   *   Stores API</a>
   */
  def archiveMemoryStore(memoryStoreId: String): Future[MemoryStore]

  /**
   * `archiveMemoryStore` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def archiveMemoryStoreCall(memoryStoreId: String): AsyncCall[MemoryStore] =
    AsyncCall.future(archiveMemoryStore(memoryStoreId))

  // -- Memories --

  /**
   * Creates a memory at `path` (`POST /v1/memory_stores/{id}/memories`). Fails with a 409
   * conflict if the path is already occupied.
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/memory_stores/memories">Anthropic
   *   Memories API</a>
   */
  def createMemory(
    memoryStoreId: String,
    path: String,
    content: String
  ): Future[Memory]

  /**
   * `createMemory` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def createMemoryCall(
    memoryStoreId: String,
    path: String,
    content: String
  ): AsyncCall[Memory] =
    AsyncCall.future(createMemory(memoryStoreId, path, content))

  /**
   * Lists memories (`GET /v1/memory_stores/{id}/memories`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/memory_stores/memories">Anthropic
   *   Memories API</a>
   */
  def listMemories(
    memoryStoreId: String,
    pathPrefix: Option[String] = None,
    depth: Option[Int] = None,
    view: Option[MemoryView] = None,
    orderBy: Option[String] = None,
    order: Option[String] = None,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): Future[PagedResponse[MemoryEntry]]

  /**
   * `listMemories` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def listMemoriesCall(
    memoryStoreId: String,
    pathPrefix: Option[String] = None,
    depth: Option[Int] = None,
    view: Option[MemoryView] = None,
    orderBy: Option[String] = None,
    order: Option[String] = None,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): AsyncCall[PagedResponse[MemoryEntry]] =
    AsyncCall.future(
      listMemories(memoryStoreId, pathPrefix, depth, view, orderBy, order, limit, page)
    )

  /**
   * Retrieves a memory by id (`GET /v1/memory_stores/{id}/memories/{memoryId}`).
   *
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/memory_stores/memories">Anthropic
   *   Memories API</a>
   */
  def getMemory(
    memoryStoreId: String,
    memoryId: String,
    view: Option[MemoryView] = None
  ): Future[Memory]

  /**
   * `getMemory` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def getMemoryCall(
    memoryStoreId: String,
    memoryId: String,
    view: Option[MemoryView] = None
  ): AsyncCall[Memory] =
    AsyncCall.future(getMemory(memoryStoreId, memoryId, view))

  /**
   * Updates a memory's content and/or path (`POST
   * /v1/memory_stores/{id}/memories/{memoryId}`).
   *
   * @param expectedContentSha256
   *   Optimistic-concurrency precondition; on mismatch the call fails with a 409.
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/memory_stores/memories">Anthropic
   *   Memories API</a>
   */
  def updateMemory(
    memoryStoreId: String,
    memoryId: String,
    content: Option[String] = None,
    path: Option[String] = None,
    expectedContentSha256: Option[String] = None
  ): Future[Memory]

  /**
   * `updateMemory` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def updateMemoryCall(
    memoryStoreId: String,
    memoryId: String,
    content: Option[String] = None,
    path: Option[String] = None,
    expectedContentSha256: Option[String] = None
  ): AsyncCall[Memory] =
    AsyncCall.future(
      updateMemory(memoryStoreId, memoryId, content, path, expectedContentSha256)
    )

  /**
   * Deletes a memory (`DELETE /v1/memory_stores/{id}/memories/{memoryId}`).
   *
   * @param expectedContentSha256
   *   Optimistic-concurrency precondition; on mismatch the call fails with a 409.
   * @see
   *   <a href="https://platform.claude.com/docs/en/api/beta/memory_stores/memories">Anthropic
   *   Memories API</a>
   */
  def deleteMemory(
    memoryStoreId: String,
    memoryId: String,
    expectedContentSha256: Option[String] = None
  ): Future[Unit]

  /**
   * `deleteMemory` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def deleteMemoryCall(
    memoryStoreId: String,
    memoryId: String,
    expectedContentSha256: Option[String] = None
  ): AsyncCall[Unit] =
    AsyncCall.future(deleteMemory(memoryStoreId, memoryId, expectedContentSha256))

  // -- Memory versions --

  /**
   * Lists memory versions (`GET /v1/memory_stores/{id}/memory_versions`), newest first.
   *
   * @see
   *   <a
   *   href="https://platform.claude.com/docs/en/api/beta/memory_stores/memory_versions">Anthropic
   *   Memory Versions API</a>
   */
  def listMemoryVersions(
    memoryStoreId: String,
    memoryId: Option[String] = None,
    operation: Option[MemoryVersionOperation] = None,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): Future[PagedResponse[MemoryVersion]]

  /**
   * `listMemoryVersions` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def listMemoryVersionsCall(
    memoryStoreId: String,
    memoryId: Option[String] = None,
    operation: Option[MemoryVersionOperation] = None,
    limit: Option[Int] = None,
    page: Option[String] = None
  ): AsyncCall[PagedResponse[MemoryVersion]] =
    AsyncCall.future(listMemoryVersions(memoryStoreId, memoryId, operation, limit, page))

  /**
   * Retrieves a memory version (`GET /v1/memory_stores/{id}/memory_versions/{versionId}`).
   *
   * @see
   *   <a
   *   href="https://platform.claude.com/docs/en/api/beta/memory_stores/memory_versions">Anthropic
   *   Memory Versions API</a>
   */
  def getMemoryVersion(
    memoryStoreId: String,
    memoryVersionId: String
  ): Future[MemoryVersion]

  /**
   * `getMemoryVersion` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def getMemoryVersionCall(
    memoryStoreId: String,
    memoryVersionId: String
  ): AsyncCall[MemoryVersion] =
    AsyncCall.future(getMemoryVersion(memoryStoreId, memoryVersionId))

  /**
   * Redacts a memory version's content while preserving the audit row (`POST
   * /v1/memory_stores/{id}/memory_versions/{versionId}/redact`).
   *
   * @see
   *   <a
   *   href="https://platform.claude.com/docs/en/api/beta/memory_stores/memory_versions">Anthropic
   *   Memory Versions API</a>
   */
  def redactMemoryVersion(
    memoryStoreId: String,
    memoryVersionId: String
  ): Future[MemoryVersion]

  /**
   * `redactMemoryVersion` as a lazy call (since 2.1.0) - see
   * `OpenAIChatCompletionService.createChatCompletionCall`.
   */
  def redactMemoryVersionCall(
    memoryStoreId: String,
    memoryVersionId: String
  ): AsyncCall[MemoryVersion] =
    AsyncCall.future(redactMemoryVersion(memoryStoreId, memoryVersionId))
}
