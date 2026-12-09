package io.cequence.openaiscala.gemini.service.impl

import io.cequence.openaiscala.service.RawJsonSchemas
import io.cequence.openaiscala.domain.settings.{ToolChoiceMode, ToolChoiceSettingsOps}
import io.cequence.wsclient.stream.AsyncCall

import io.cequence.openaiscala.domain.settings.ToolApprovalSettingsOps
import io.cequence.wsclient.stream.{AsyncPipe, AsyncStream}
import io.cequence.openaiscala.OpenAIScalaClientException
import io.cequence.openaiscala.domain.BaseMessage.getTextContent
import io.cequence.openaiscala.domain.response.{
  ChatCompletionChoiceChunkInfo,
  ChatCompletionChoiceInfo,
  ChatCompletionChunkResponse,
  ChatCompletionResponse,
  ChunkMessageSpec,
  CompletionTokenDetails,
  PromptTokensDetails,
  UsageInfo => OpenAIUsageInfo
}
import io.cequence.openaiscala.domain.settings.{CreateChatCompletionSettings, ReasoningEffort}
import io.cequence.openaiscala.domain.{
  AssistantMessage,
  AssistantToolMessage,
  BaseMessage,
  ChatCompletionBatchError,
  ChatCompletionBatchInfo,
  ChatCompletionBatchRequest,
  ChatCompletionBatchResultItem,
  ChatCompletionBatchStatus,
  ChatCompletionTool,
  DeveloperMessage,
  FileContent,
  ImageURLContent,
  JsonSchema,
  ReasoningBlock,
  ReasoningMessage,
  SystemMessage,
  TextContent,
  ToolMessage,
  UserMessage,
  UserSeqMessage,
  ChatRole => OpenAIChatRole
}
import io.cequence.openaiscala.domain.AssistantTool.FunctionTool
import io.cequence.openaiscala.gemini.domain.ChatRole.User
import io.cequence.openaiscala.gemini.domain.Part.{FileData, InlineData}
import io.cequence.openaiscala.gemini.domain.response.{GenerateContentResponse, UsageMetadata}
import io.cequence.openaiscala.gemini.domain.settings.CreateChatCompletionSettingsOps._
import io.cequence.openaiscala.gemini.domain.settings.{
  FunctionCallingMode,
  GenerateContentSettings,
  GenerationConfig,
  ThinkingConfig,
  ToolConfig
}
import io.cequence.openaiscala.gemini.JsonFormats.{
  batchRpcErrorReads,
  candidateFormat,
  generateContentResponseFormat,
  partFormat,
  urlContextMetadataFormat
}
import io.cequence.openaiscala.domain.response.ChatChunk
import play.api.libs.json.{JsNull, JsString}
import scala.collection.mutable
import io.cequence.openaiscala.gemini.domain.{
  BatchRequestItem,
  BatchRpcError,
  BatchState,
  CachedContent,
  ChatRole,
  Content,
  GenerateContentBatch,
  Part,
  ThinkingLevel
}
import io.cequence.openaiscala.gemini.service.{
  GeminiScalaMcpCallNotExecutedException,
  GeminiService
}
import io.cequence.openaiscala.service.adapter.ChatCompletionSettingsConversions
import io.cequence.openaiscala.service.{
  HasOpenAIConfig,
  OpenAIChatCompletionBatchService,
  OpenAIChatCompletionService,
  OpenAIChatCompletionStreamedServiceExtra,
  ProducedReasoning
}

import scala.concurrent.{ExecutionContext, Future}
import io.cequence.openaiscala.domain.settings.ChatCompletionResponseFormatType
import io.cequence.openaiscala.domain.FunctionCallSpec
import io.cequence.openaiscala.domain.response.{
  ChatToolCompletionChoiceInfo,
  ChatToolCompletionResponse
}
import io.cequence.openaiscala.gemini.domain.{
  FunctionDeclaration,
  McpServer,
  StreamableHttpTransport,
  Tool => GeminiTool
}
import io.cequence.openaiscala.gemini.domain.Schema
import io.cequence.wsclient.JsonUtil
import com.typesafe.scalalogging.Logger
import io.cequence.openaiscala.gemini.domain.SchemaType
import org.slf4j.LoggerFactory
import io.cequence.openaiscala.JsonFormats.jsonSchemaFormat
import play.api.libs.json.{JsObject, Json}

import scala.collection.immutable.Traversable

private[impl] object OpenAIGeminiChatCompletionService {

  /**
   * Google's placeholder for a function call whose thought signature is not known (a history
   * built by hand or taken from another model): it skips the signature check. Live 2026-10-13,
   * Gemini 3.8 Flash, 3.1 Pro, `gemini-flash-lite-latest` and 4 Argon answer a function call
   * sent back without a signature with a 400 "Function call is missing a thought_signature in
   * functionCall parts", and take one with this placeholder - also next to a parallel call's
   * real signature (Gemini signs the first call of a turn only); 2.5 and Gemma need none
   * (Gemma 4 answered the placeholder with no text, so it gets none).
   */
  val SkipThoughtSignatureValidator = "skip_thought_signature_validator"

  /** The content with the placeholder on each function call that carries no signature. */
  private[impl] def withPlaceholderSignatures(content: Content): Content =
    if (!content.parts.exists(isUnsignedCall)) content
    else
      content.copy(parts = content.parts.map {
        case call: Part.FunctionCall if call.thoughtSignature.isEmpty =>
          call.copy(thoughtSignature = Some(SkipThoughtSignatureValidator))
        case part => part
      })

  private def isUnsignedCall(part: Part) =
    part match {
      case call: Part.FunctionCall => call.thoughtSignature.isEmpty
      case _                       => false
    }

  /**
   * The thought signatures of the most recent function calls handed to the caller, by the
   * call's id, name and arguments (Gemini's ids - `call_145482` - are short, so the id alone
   * could collide across conversations) - the oldest dropped beyond `maxEntries`.
   */
  private[impl] final class FunctionCallSignatures(maxEntries: Int = 4096) {

    private val signatures =
      new java.util.LinkedHashMap[(String, String, String), String](64, 0.75f, true) {
        override def removeEldestEntry(
          eldest: java.util.Map.Entry[(String, String, String), String]
        ): Boolean = size() > maxEntries
      }

    def remember(
      id: String,
      name: String,
      arguments: String,
      signature: String
    ): Unit = signatures.synchronized {
      signatures.put((id, name, arguments), signature)
      ()
    }

    def get(
      id: String,
      name: String,
      arguments: String
    ): Option[String] = signatures.synchronized {
      Option(signatures.get((id, name, arguments)))
    }
  }

  /**
   * Converts a streamed [[GenerateContentResponse]] sequence (candidate 0) into typed
   * [[ChatChunk]]s: thought parts -> Thinking, text -> Text, thought signatures ->
   * ThinkingSignature, `functionCall` -> ToolCallStart + ToolCall (Gemini sends complete
   * calls), `executableCode` / `codeExecutionResult` -> server-side ToolCall + ToolResult,
   * grounding chunks -> Citation, the finish reason -> Finish + Usage. Other parts and further
   * candidates pass through as [[ChatChunk.Other]].
   *
   * Without MCP server names every `functionCall` is a client-side call; see
   * [[chatChunksFlow]] for the `mcpServers` handling.
   */
  private[impl] def toChatChunks: AsyncPipe[GenerateContentResponse, ChatChunk] =
    chatChunksFlow(McpCallRule.none)

  /**
   * [[toChatChunks]] aware of the request's `Tool.McpServers`: Gemini runs those tools itself
   * and (Gemini 2.5; Gemini 3 echoes nothing) streams the round back as a `functionCall` part
   * named `<server>_<tool>` in a chunk that carries its own `finishReason: STOP`, then a
   * `functionResponse` part, then the answer with the real `STOP`. So, for a call the
   * [[McpCallRule]] attributes to an MCP server:
   *   - `ToolCallStart` / `ToolCall` are `serverSide = true` (nothing for the caller to run)
   *   - the `functionResponse` becomes a `ToolResult` paired with that call (Gemini gives no
   *     ids - pairing is by name, in order); its `result` / `call_tool_result_json` is the
   *     text
   *   - the `STOP` of the chunk that made the call is held back while the result is pending
   *     and dropped once more chunks arrive, so the stream carries ONE `Finish` and ONE
   *     `Usage`
   *   - if the stream ends with the call still unanswered (Gemini's MCP executor fails
   *     transiently - the same request also shows up as HTTP 500 / 503 on `generateContent`),
   *     the failure is surfaced instead of an empty answer: a warning is logged and a
   *     `ToolResult(isError = true)` precedes the held `Finish`
   */
  private[impl] def chatChunksFlow(
    mcpServerNames: Seq[String]
  ): AsyncPipe[GenerateContentResponse, ChatChunk] =
    chatChunksFlow(McpCallRule(mcpServerNames, Set.empty))

  private[impl] def chatChunksFlow(
    mcp: McpCallRule
  ): AsyncPipe[GenerateContentResponse, ChatChunk] =
    AsyncPipe
      .of[GenerateContentResponse]
      .map(Option(_))
      .concat(AsyncStream.single(Option.empty[GenerateContentResponse]))
      .statefulMapConcat { () =>
        var started = false
        var toolCount = 0
        var sawClientFunctionCall = false
        var lastCodeExecutionCallId: Option[String] = None
        // server-side (MCP) calls whose functionResponse has not arrived: (callId, name)
        val pendingMcpCalls = mutable.ListBuffer.empty[(String, String)]
        // the Finish + Usage of a chunk that ended while MCP calls were pending
        var heldBoundary: List[ChatChunk] = Nil

        def isMcpCall(name: String): Boolean = mcp.isMcpCall(name)

        def mapResponse(response: GenerateContentResponse): List[ChatChunk] = {
          val out = mutable.ListBuffer.empty[ChatChunk]

          // more chunks after a held boundary: it was a round boundary, not the end
          heldBoundary = Nil

          if (!started) {
            started = true
            out += ChatChunk.Start("gemini", response.modelVersion)
          }

          response.candidates.foreach { candidate =>
            val candidateIndex = candidate.index.getOrElse(0)

            if (candidateIndex != 0)
              out += ChatChunk.Other(s"candidate[$candidateIndex]", Json.toJson(candidate))
            else {
              candidate.content.parts.foreach {
                case Part.Text(text, thought, signature) =>
                  if (text.nonEmpty)
                    out += (if (thought.contains(true)) ChatChunk.Thinking(text)
                            else ChatChunk.Text(text))
                  signature.foreach(s => out += ChatChunk.ThinkingSignature(s))

                case Part.FunctionCall(id, name, args, signature) =>
                  val serverSide = isMcpCall(name)
                  if (!serverSide) sawClientFunctionCall = true
                  val ordinal = toolCount
                  toolCount += 1
                  val callId = id.getOrElse(java.util.UUID.randomUUID().toString)
                  if (serverSide) pendingMcpCalls += ((callId, name))
                  val argsJson = Json.toJson(args)(JsonUtil.StringAnyMapFormat).toString
                  out += ChatChunk.ToolCallStart(ordinal, callId, name, serverSide)
                  out += ChatChunk.ToolCall(ordinal, callId, name, argsJson, serverSide)
                  signature.foreach(s => out += ChatChunk.ThinkingSignature(s, Some(callId)))

                case Part.FunctionResponse(id, name, functionResponse) =>
                  val pendingIndex = pendingMcpCalls.indexWhere(_._2 == name)
                  val callId =
                    if (pendingIndex >= 0) pendingMcpCalls.remove(pendingIndex)._1
                    else id.getOrElse("")
                  val (text, isError) = mcpResultSummary(functionResponse)
                  out += ChatChunk.ToolResult(
                    callId,
                    name,
                    Json.toJson(functionResponse)(JsonUtil.StringAnyMapFormat),
                    text,
                    isError
                  )

                case Part.ExecutableCode(language, code) =>
                  val ordinal = toolCount
                  toolCount += 1
                  val callId = java.util.UUID.randomUUID().toString
                  lastCodeExecutionCallId = Some(callId)
                  val arguments = Json.obj("language" -> language, "code" -> code).toString
                  out += ChatChunk.ToolCallStart(
                    ordinal,
                    callId,
                    "code_execution",
                    serverSide = true
                  )
                  out += ChatChunk.ToolCall(
                    ordinal,
                    callId,
                    "code_execution",
                    arguments,
                    serverSide = true
                  )
                  out += ChatChunk.CodeExecution(callId, Some(language.toLowerCase), code)

                case Part.CodeExecutionResult(outcome, output) =>
                  val callId = lastCodeExecutionCallId.getOrElse("")
                  val content = Json.obj(
                    "outcome" -> outcome,
                    "output" -> output
                      .map(JsString(_))
                      .getOrElse[play.api.libs.json.JsValue](JsNull)
                  )
                  val isError = outcome != "OUTCOME_OK"
                  out += ChatChunk.ToolResult(
                    callId,
                    "code_execution",
                    content,
                    output.filter(_.nonEmpty),
                    isError
                  )
                  out += ChatChunk.CodeExecutionResult(
                    callId,
                    output.filter(_.nonEmpty),
                    isError,
                    content
                  )

                case Part.InlineData(mimeType, data) if mimeType.startsWith("image/") =>
                  out += ChatChunk.Image(Some(mimeType), Some(data), None)

                case other =>
                  out += ChatChunk.Other(other.prefix.toString, Json.toJson(other))
              }

              candidate.groundingMetadata.foreach { grounding =>
                if (grounding.webSearchQueries.nonEmpty)
                  out += ChatChunk.WebSearch("", grounding.webSearchQueries)
                if (grounding.groundingChunks.nonEmpty)
                  out += ChatChunk.WebSearchResult(
                    "",
                    grounding.groundingChunks
                      .map(c => ChatChunk.WebSearchResultItem(Some(c.web.title), c.web.uri)),
                    Json.toJson(
                      grounding.groundingChunks
                        .map(c => Json.obj("uri" -> c.web.uri, "title" -> c.web.title))
                    )
                  )
                grounding.groundingChunks.foreach { chunk =>
                  out += ChatChunk.Citation(
                    citedText = None,
                    url = Some(chunk.web.uri),
                    title = Some(chunk.web.title),
                    raw = Json.obj("uri" -> chunk.web.uri, "title" -> chunk.web.title)
                  )
                }
              }

              // the URL context tool's fetches with their statuses (the pages it used are in
              // the grounding above, so this adds what failed - kept raw)
              candidate.urlContextMetadata.foreach { metadata =>
                out += ChatChunk.Other("urlContextMetadata", Json.toJson(metadata))
              }

              candidate.finishReason.foreach { finishReason =>
                val boundary = List(
                  ChatChunk.Finish(
                    ChatChunk.FinishReason
                      .fromGemini(finishReason.toString, sawClientFunctionCall),
                    Some(finishReason.toString)
                  ),
                  ChatChunk.Usage(toOpenAIUsage(response.usageMetadata))
                )
                // a server-side call is still running: this STOP is (normally) the end of
                // the round, not of the turn - decided when the next chunk / the end arrives
                if (pendingMcpCalls.nonEmpty) heldBoundary = boundary
                else out ++= boundary
              }
            }
          }

          out.toList
        }

        def endOfStream(): List[ChatChunk] = {
          val unanswered = pendingMcpCalls.toList
          pendingMcpCalls.clear()
          val held = heldBoundary
          heldBoundary = Nil

          val failures = unanswered.map { case (callId, name) =>
            val message = danglingMcpCallMessage(name)
            logger.warn(s"Gemini adapter: $message")
            ChatChunk.ToolResult(
              callId,
              name,
              Json.obj("error" -> message),
              Some(message),
              isError = true
            )
          }
          failures ++ held
        }

        (maybeResponse: Option[GenerateContentResponse]) =>
          maybeResponse match {
            case Some(response) => mapResponse(response)
            case None           => endOfStream()
          }
      }

  private val logger: Logger = Logger(LoggerFactory.getLogger(getClass))

  /**
   * Which `functionCall`s of a response are calls Gemini ran itself against the request's
   * `Tool.McpServers`. Gemini normally names them `<server name>_<tool name>`, but at times
   * (live-observed 2026-09-16) by the bare tool name - so with MCP servers configured, every
   * call that is not one of the client tools the caller declared is an MCP call.
   */
  private[impl] final case class McpCallRule(
    serverNames: Seq[String],
    clientToolNames: Set[String]
  ) {
    def isMcpCall(name: String): Boolean =
      serverNames.nonEmpty &&
        (serverNames.exists(server => name.startsWith(server + "_")) ||
          !clientToolNames.contains(name))
  }

  private[impl] object McpCallRule {
    val none: McpCallRule = McpCallRule(Nil, Set.empty)
  }

  /** The rule for a request: its `Tool.McpServers` names and its declared function tools. */
  private[impl] def mcpCallRule(
    settings: CreateChatCompletionSettings,
    tools: Seq[ChatCompletionTool] = Nil
  ): McpCallRule =
    McpCallRule(
      serverNames = settings.getGeminiTools.getOrElse(Nil).flatMap {
        case GeminiTool.McpServers(servers) => servers.map(_.name)
        case _                              => Nil
      } ++ tools.collect { case mcp: ChatCompletionTool.MCPServerTool => mcp.name },
      clientToolNames = tools.collect { case ft: FunctionTool => ft.name }.toSet
    )

  /**
   * Gemini refuses an `mcpServers` tool next to any other tool type (`400: MCP tools cannot be
   * used with other tool types`, live 2026-09-16) - fail before the call, naming the conflict,
   * rather than surfacing the raw 400.
   */
  private[impl] def requireMcpServersAlone(tools: Seq[GeminiTool]): Unit = {
    val (mcp, others) = tools.partition(_.isInstanceOf[GeminiTool.McpServers])
    if (mcp.nonEmpty && others.nonEmpty)
      throw new OpenAIScalaClientException(
        "Gemini's mcpServers tool cannot share a request with other tool types (the API " +
          "rejects it: 'MCP tools cannot be used with other tool types') - also sent: " +
          s"${others.map(_.prefix.toString).mkString(", ")}. Send the MCP servers in a request of their own."
      )
  }

  /**
   * The provider-neutral [[ChatCompletionTool.MCPServerTool]]s as ONE Gemini `mcpServers`
   * tool: the bearer token becomes an `Authorization` header (Gemini has no dedicated field),
   * the timeout its duration string; `allowedTools` cannot be expressed - warned about, all of
   * the server's tools are offered. A [[ChatCompletionTool.SkillTool]] is refused: Gemini has
   * no skills.
   */
  private[impl] def toGeminiMcpServersTool(
    tools: Seq[ChatCompletionTool]
  ): Option[GeminiTool.McpServers] = {
    tools.collect { case skill: ChatCompletionTool.SkillTool => skill }.headOption.foreach {
      skill =>
        throw new OpenAIScalaClientException(
          s"Gemini has no agent skills - SkillTool '${skill.skillId}' cannot be sent. " +
            "Skills are supported by the Anthropic and OpenAI (Responses API) adapters."
        )
    }

    val servers = tools.collect { case mcp: ChatCompletionTool.MCPServerTool =>
      if (mcp.requireApproval)
        throw new OpenAIScalaClientException(
          s"Gemini runs MCP calls server-side without asking - MCPServerTool '${mcp.name}' has " +
            "requireApproval = true, which it cannot honour (use the OpenAI Responses API)."
        )
      if (mcp.allowedTools.nonEmpty)
        logger.warn(
          "Gemini's mcpServers tool cannot restrict a server's tools - offering all tools of " +
            s"MCPServerTool '${mcp.name}' (allowedTools ${mcp.allowedTools.mkString(", ")} ignored)."
        )
      val authHeader = mcp.authorizationToken.map(token => "Authorization" -> s"Bearer $token")
      val headers = mcp.headers ++ authHeader
      McpServer(
        name = mcp.name,
        streamableHttpTransport = StreamableHttpTransport(
          url = mcp.url,
          headers = if (headers.nonEmpty) Some(headers) else None,
          timeout = mcp.timeout.map(t => s"${t.toSeconds}s")
        )
      )
    }

    if (servers.nonEmpty) Some(GeminiTool.McpServers(servers)) else None
  }

  /**
   * The text of an MCP `functionResponse` and whether the tool reported an error: Gemini wraps
   * the MCP result either as `{"result": "<text>"}` or as `{"call_tool_result_json": "<the MCP
   * CallToolResult as a JSON string>"}` (with its `content[].text` and `isError`).
   */
  private[impl] def mcpResultSummary(response: Map[String, Any]): (Option[String], Boolean) =
    response.get("result") match {
      case Some(result: String) => (Some(result).filter(_.nonEmpty), false)
      case _ =>
        response.get("call_tool_result_json") match {
          case Some(raw: String) =>
            scala.util.Try(Json.parse(raw)).toOption match {
              case Some(json) =>
                val texts = (json \ "content")
                  .asOpt[Seq[JsObject]]
                  .getOrElse(Nil)
                  .flatMap(item => (item \ "text").asOpt[String])
                (
                  Some(texts.mkString("\n")).filter(_.nonEmpty),
                  (json \ "isError").asOpt[Boolean].getOrElse(false)
                )
              case None => (Some(raw), false)
            }
          case _ => (None, false)
        }
    }

  private[impl] def danglingMcpCallMessage(name: String): String =
    s"Gemini did not execute the server-side MCP call '$name' - the response ended right " +
      "after the functionCall, without a functionResponse. Gemini's MCP executor fails " +
      "transiently (the same request also surfaces as HTTP 500 / 503 on generateContent); " +
      "retry the request."

  /**
   * MCP calls of a (non-streamed) response that got no `functionResponse` - Gemini answered
   * with a call it never ran.
   */
  private[impl] def danglingMcpCalls(
    response: GenerateContentResponse,
    mcp: McpCallRule
  ): Seq[Part.FunctionCall] = {
    val parts = response.candidates.headOption.toSeq.flatMap(_.content.parts)
    val answered = mutable.Map.empty[String, Int].withDefaultValue(0)
    parts.foreach {
      case fr: Part.FunctionResponse => answered(fr.name) += 1
      case _                         => ()
    }
    parts.collect {
      case fc: Part.FunctionCall if mcp.isMcpCall(fc.name) => fc
    }.filter { fc =>
      if (answered(fc.name) > 0) {
        answered(fc.name) -= 1
        false
      } else true
    }
  }

  /**
   * Maps Gemini's usage accounting onto OpenAI's, preserving the OpenAI invariant
   * `prompt_tokens + completion_tokens == total_tokens`. Gemini's identity is `totalTokenCount
   * \= promptTokenCount + candidatesTokenCount + toolUsePromptTokenCount +
   * thoughtsTokenCount`, so:
   *   - `toolUsePromptTokenCount` (input-side context of server-side tool use, e.g.
   *     `Tool.McpServers`) folds into `prompt_tokens`
   *   - `thoughtsTokenCount` folds into `completion_tokens` (OpenAI semantics: reasoning
   *     tokens are INCLUDED in `completion_tokens` and broken out in
   *     `completion_tokens_details.reasoning_tokens`)
   */
  private[impl] def toOpenAIUsage(
    usageMetadata: UsageMetadata
  ): OpenAIUsageInfo = {
    val toolUseTokens = usageMetadata.toolUsePromptTokenCount.getOrElse(0)
    val thoughtsTokens = usageMetadata.thoughtsTokenCount

    OpenAIUsageInfo(
      prompt_tokens = usageMetadata.promptTokenCount + toolUseTokens,
      total_tokens = usageMetadata.totalTokenCount,
      completion_tokens = usageMetadata.candidatesTokenCount
        .map(_ + thoughtsTokens.getOrElse(0))
        .orElse(thoughtsTokens),
      prompt_tokens_details = Some(
        PromptTokensDetails(
          cached_tokens = usageMetadata.cachedContentTokenCount.getOrElse(0),
          audio_tokens = None
        )
      ),
      completion_tokens_details = thoughtsTokens.map { thinkingTokens =>
        CompletionTokenDetails(
          reasoning_tokens = Some(thinkingTokens),
          accepted_prediction_tokens = None,
          rejected_prediction_tokens = None
        )
      }
    )
  }
}

private[service] class OpenAIGeminiChatCompletionService(
  underlying: GeminiService
)(
  implicit executionContext: ExecutionContext
) extends OpenAIChatCompletionService
    with OpenAIChatCompletionStreamedServiceExtra
    with OpenAIChatCompletionBatchService
    with HasOpenAIConfig {

  protected val logger: Logger = Logger(LoggerFactory.getLogger(this.getClass))

  import OpenAIGeminiChatCompletionService.{mcpCallRule, McpCallRule}

  // Gemini 3+ refuses a function call sent back without the thought signature it came with,
  // and an OpenAI-shaped assistant message has no place for one: the signatures of the calls
  // handed out (sync and typed stream) are remembered here, and put back when a call returns
  private val functionCallSignatures =
    new OpenAIGeminiChatCompletionService.FunctionCallSignatures()

  // the contents of a request: a function call whose signature is not remembered (an older
  // one, from another service, or built by hand) carries Google's placeholder on the models
  // that require a signature
  // the thought summaries this service returned - the only carried reasoning sent back, see
  // ProducedReasoning
  private val producedReasoning = ProducedReasoning.of(underlying)

  // carried reasoning opens the model turn that follows it as thought parts, as Gemini
  // returned them (live 2026-10-26: Gemini 3.8 Flash and 2.5 Flash read them back - a tool
  // loop's round 2 grew from 858 to 1,369 and from 149 to 891 input tokens); only thoughts this
  // service returned, and none before anything but a model turn
  private def withCarriedThoughts(messages: Seq[BaseMessage]): Seq[(Seq[Part], BaseMessage)] =
    messages.foldRight(List.empty[(Seq[Part], BaseMessage)]) {
      case (ReasoningMessage(blocks), following) =>
        val thoughts = blocks.collect {
          case block @ ReasoningBlock(Some(text), _, signature, _, _, _)
              if producedReasoning.contains(block) =>
            Part.Text(text, thought = Some(true), thoughtSignature = signature)
        }
        following match {
          case (noThoughts, next) :: rest
              if noThoughts.isEmpty && next.role == io.cequence.openaiscala.domain.ChatRole.Assistant =>
            (thoughts, next) :: rest
          case _ => following
        }

      case (message, following) => (Nil, message) :: following
    }

  // the blocks that go back as thought parts: a thought's text, with its signature if it had one
  private def isThought(block: ReasoningBlock): Boolean =
    block.text.exists(_.nonEmpty) && block.id.isEmpty && block.encrypted.isEmpty

  private def toGeminiContents(
    messages: Seq[BaseMessage],
    model: String
  ): Seq[Content] = {
    val contents = withCarriedThoughts(messages).map { case (thoughts, message) =>
      val content = toGeminiContent(message)
      content.copy(parts = thoughts ++ content.parts)
    }
    if (GeminiThinking.requiresFunctionCallSignatures(model))
      contents.map(OpenAIGeminiChatCompletionService.withPlaceholderSignatures)
    else contents
  }

  // remembers the typed stream's function-call signatures - a call's `ThinkingSignature`
  // follows its `ToolCall`
  private def rememberingSignatures: AsyncPipe[ChatChunk, ChatChunk] =
    AsyncPipe.of[ChatChunk].statefulMapConcat[ChatChunk] { () =>
      val calls = mutable.Map.empty[String, (String, String)]

      (chunk: ChatChunk) => {
        chunk match {
          case ChatChunk.ToolCall(_, callId, name, arguments, false) =>
            calls(callId) = (name, arguments)

          case ChatChunk.ThinkingSignature(signature, Some(callId)) =>
            calls.get(callId).foreach { case (name, arguments) =>
              functionCallSignatures.remember(callId, name, arguments, signature)
            }

          case _ => ()
        }
        chunk :: Nil
      }
    }

  override def createChatCompletion(
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings
  ): Future[ChatCompletionResponse] =
    createChatCompletionCall(messages, settings).toFuture

  override def createChatCompletionCall(
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatCompletionResponse] =
    AsyncCall.defer {
      ToolApprovalSettingsOps
        .refusingDecisionsCall(settings, "The Gemini adapter") {
          val (userMessages, systemMessage) = splitMessage(messages)
          val mcp = mcpCallRule(settings)

          for {
            geminiSettings <- handleCaching(systemMessage, userMessages, settings)

            response <- underlying.generateContentCall(
              toGeminiContents(userMessages, settings.model),
              withRequestedThoughts(geminiSettings, settings)
            )
          } yield toOpenAIResponse(requireMcpCallsExecuted(response, mcp), mcp)
        }
        .mapError(toOpenAIException)
    }

  /**
   * Gemini's `mcpServers` executor fails transiently: `generateContent` then answers with the
   * `functionCall` it meant to run, no `functionResponse` and no text - which the adapter
   * would otherwise pass on as an empty answer. Thrown as a
   * [[GeminiScalaMcpCallNotExecutedException]] instead (when there is no answer text at all;
   * otherwise only warned about) - a server-error subtype, so through
   * `repackAsOpenAIException` it is an `OpenAIScalaServerErrorException` and retryable.
   */
  private def requireMcpCallsExecuted(
    response: GenerateContentResponse,
    mcp: McpCallRule
  ): GenerateContentResponse = {
    val dangling = OpenAIGeminiChatCompletionService.danglingMcpCalls(response, mcp)

    if (dangling.nonEmpty) {
      val message = OpenAIGeminiChatCompletionService.danglingMcpCallMessage(
        dangling.map(_.name).mkString(", ")
      )
      val hasAnswer = response.candidates.headOption.exists(_.content.parts.exists {
        case t: Part.Text => !t.thought.contains(true) && t.text.nonEmpty
        case _            => false
      })
      if (hasAnswer) logger.warn(s"Gemini adapter: $message")
      else throw new GeminiScalaMcpCallNotExecutedException(message)
    }
    response
  }

  override def createChatCompletionStreamed(
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings
  ): AsyncStream[ChatCompletionChunkResponse] =
    ToolApprovalSettingsOps.refusingDecisionsStream(settings, "The Gemini adapter") {
      val (userMessages, systemMessage) = splitMessage(messages)

      // per run: the cache lookup / creation happens when the stream is run, not when it is
      // built - a call ahead of the stream (on ZIO both native)
      AsyncStream.unwrapCall(
        AsyncCall.defer(
          handleCaching(systemMessage, userMessages, settings)
            .map(settings =>
              underlying
                .generateContentStreamed(
                  toGeminiContents(userMessages, settings.model),
                  settings
                )
                .map(toOpenAIChunkResponse)
                .mapError(toOpenAIException)
            )
            .mapError(toOpenAIException)
        )
      )
    }

  // only system message is cached
  private def handleCaching(
    systemMessage: Option[BaseMessage],
    userMessages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings
  ): AsyncCall[GenerateContentSettings] =
    settings.getSystemCacheName.map { cacheName =>
      // we use the cached system message instead of the provided one
      logger.info(s"Using a system message for Gemini from cache: $cacheName")
      AsyncCall.successful(
        toGeminiSettings(settings, systemMessage = None).copy(cachedContent = Some(cacheName))
      )
    }.getOrElse(
      if (settings.isCacheSystemMessageEnabled && systemMessage.isDefined) {
        // we cache only the system message
        cacheMessages(systemMessage.get, userMessage = None, settings).map { cacheName =>
          logger.info(s"System message for Gemini cached as: $cacheName")

          // we skip the system message, as it is cached, plus we set the cache name
          toGeminiSettings(settings, systemMessage = None)
            .copy(cachedContent = Some(cacheName))
        }
      } else {
        if (settings.isCacheSystemMessageEnabled)
          logger.warn("No system message provided for caching.")

        AsyncCall.successful(
          // no cache, we pass the system message
          toGeminiSettings(settings, systemMessage)
        )
      }
    )

  // returns the cache name
  private def cacheMessages(
    systemMessage: BaseMessage,
    userMessage: Option[BaseMessage],
    settings: CreateChatCompletionSettings
  ): AsyncCall[String] = AsyncCall.defer {
    val systemMessageContent = getTextContent(systemMessage).getOrElse(
      throw new OpenAIScalaClientException("System message content is missing.")
    )
    val userMessageContent = userMessage.flatMap(getTextContent)

    underlying
      .createCachedContentCall(
        CachedContent(
          // the first is considered the system message
          systemInstruction = Some(Content.textPart(systemMessageContent, User)),
          // the rest goes to the user messages/contents
          contents = userMessageContent
            .map(content => Seq(Content.textPart(content, User)))
            .getOrElse(Nil),
          model = settings.model
        )
      )
      .map(_.name.get)
  }

  // -- Batch processing (provider-agnostic) --

  override def createChatCompletionBatch(
    requests: Seq[ChatCompletionBatchRequest],
    settings: CreateChatCompletionSettings
  ): Future[ChatCompletionBatchInfo] =
    createChatCompletionBatchCall(requests, settings).toFuture

  override def createChatCompletionBatchCall(
    requests: Seq[ChatCompletionBatchRequest],
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatCompletionBatchInfo] =
    AsyncCall.defer {
      {
        // each inlined batch request is a full generateContent request and supports its own
        // systemInstruction (see BatchRequestItem), so a request's own system message does not
        // have to match any other request's
        val systemMessages = requests.map(request => splitMessage(request.messages)._2)

        // a cache created from a system message (enableCacheSystemMessage) holds that ONE message,
        // so it may stand in for the per-request system message only when every request carries
        // exactly that message - otherwise it would replace the others' own system prompts
        val sharedSystemMessage =
          systemMessages.headOption.flatten.filter(first =>
            systemMessages.forall(_.contains(first))
          )

        if (
          settings.getSystemCacheName.isEmpty && settings.isCacheSystemMessageEnabled &&
          systemMessages.exists(_.isDefined) && sharedSystemMessage.isEmpty
        )
          logger.warn(
            "The batched requests carry different system messages - not caching them, each request keeps its own."
          )

        // handleCaching resolves the explicit-caching route, which is the one that works with
        // batches (implicit caching does not apply to Batch Mode): a cached-content reference
        // (setSystemCacheName, taken as is - it replaces the per-request system messages) or a
        // cache freshly created from the system message shared by all the requests
        val cachingActive =
          settings.getSystemCacheName.isDefined ||
            (settings.isCacheSystemMessageEnabled && sharedSystemMessage.isDefined)

        val items = requests.zip(systemMessages).map { case (request, systemMessage) =>
          val (userMessages, _) = splitMessage(request.messages)
          BatchRequestItem(
            key = request.customId,
            contents = toGeminiContents(userMessages, settings.model),
            // while a cache is in use, the cached system message replaces the per-request one
            // for every item, so no per-item override in that case; otherwise each item carries
            // its own system message, if any
            systemInstruction =
              if (cachingActive)
                None
              else
                systemMessage.map(toGeminiContent)
          )
        }

        (for {
          // outside of caching, no batch-wide systemInstruction is passed on - each item carries
          // its own (see above), so one request's system prompt cannot leak into another's
          geminiSettings <- handleCaching(
            if (cachingActive)
              sharedSystemMessage
            else
              None,
            Nil,
            if (cachingActive)
              settings
            else
              settings.enableCacheSystemMessage(false)
          )

          batch <- underlying.createBatchGenerateContentCall(
            displayName = "openai-scala-client chat-completion batch",
            requests = items,
            settings = geminiSettings
          )
        } yield toBatchInfo(batch)).mapError(toOpenAIException)
      }
    }

  override def getChatCompletionBatch(
    batchId: String,
    model: String
  ): Future[ChatCompletionBatchInfo] =
    getChatCompletionBatchCall(batchId, model).toFuture

  override def getChatCompletionBatchCall(
    batchId: String,
    model: String
  ): AsyncCall[ChatCompletionBatchInfo] =
    AsyncCall.defer {
      underlying.getBatchCall(batchId).map(toBatchInfo).mapError(toOpenAIException)
    }

  override def retrieveChatCompletionBatchResults(
    batchId: String,
    model: String
  ): Future[Seq[ChatCompletionBatchResultItem]] =
    retrieveChatCompletionBatchResultsCall(batchId, model).toFuture

  override def retrieveChatCompletionBatchResultsCall(
    batchId: String,
    model: String
  ): AsyncCall[Seq[ChatCompletionBatchResultItem]] =
    AsyncCall.defer {
      underlying
        .getBatchCall(batchId)
        .flatMap { batch =>
          val output = batch.output.getOrElse(
            throw new OpenAIScalaClientException(
              s"Batch '$batchId' has no output (state: ${batch.state.map(_.toString).getOrElse("unknown")})."
            )
          )

          output.responsesFile match {
            // file-based batches (large payloads) produce a downloadable results file
            case Some(fileName) =>
              underlying.downloadFileCall(fileName).map { content =>
                content
                  .split("\n")
                  .toSeq
                  .map(_.trim)
                  .filter(_.nonEmpty)
                  .map(Json.parse)
                  .zipWithIndex
                  .map { case (json, index) =>
                    toBatchResultItem(
                      key = (json \ "key")
                        .asOpt[String]
                        .orElse((json \ "metadata" \ "key").asOpt[String]),
                      response = (json \ "response").asOpt[GenerateContentResponse],
                      error = (json \ "error").asOpt[BatchRpcError],
                      index = index
                    )
                  }
              }

            case None =>
              AsyncCall.successful(
                output.inlinedResponses.zipWithIndex.map { case (inlined, index) =>
                  toBatchResultItem(inlined.key, inlined.response, inlined.error, index)
                }
              )
          }
        }
        .mapError(toOpenAIException)
    }

  private def toBatchResultItem(
    key: Option[String],
    response: Option[GenerateContentResponse],
    error: Option[BatchRpcError],
    index: Int
  ): ChatCompletionBatchResultItem = {
    val customId = key.getOrElse(index.toString)

    val result = (response, error) match {
      case (Some(response), None) =>
        Right(toOpenAIResponse(response))
      case (_, Some(error)) =>
        Left(
          ChatCompletionBatchError(
            error.message.getOrElse(s"Request failed: $error"),
            error.code.map(_.toString)
          )
        )
      case _ =>
        Left(
          ChatCompletionBatchError("The batch response carries no response and no error.")
        )
    }

    ChatCompletionBatchResultItem(customId, result)
  }

  override def cancelChatCompletionBatch(
    batchId: String,
    model: String
  ): Future[ChatCompletionBatchInfo] =
    cancelChatCompletionBatchCall(batchId, model).toFuture

  override def cancelChatCompletionBatchCall(
    batchId: String,
    model: String
  ): AsyncCall[ChatCompletionBatchInfo] =
    AsyncCall.defer {
      (for {
        _ <- underlying.cancelBatchCall(batchId)
        batch <- underlying.getBatchCall(batchId)
      } yield toBatchInfo(batch)).mapError(toOpenAIException)
    }

  override def deleteChatCompletionBatch(
    batchId: String,
    model: String
  ): Future[Unit] =
    deleteChatCompletionBatchCall(batchId, model).toFuture

  override def deleteChatCompletionBatchCall(
    batchId: String,
    model: String
  ): AsyncCall[Unit] =
    AsyncCall.defer {
      (for {
        batch <- underlying.getBatchCall(batchId)

        // file-based batches leave a staged input file and a generated results file behind -
        // clean both up (best-effort) along with the batch
        batchFiles = batch.inputFileName.toSeq ++ batch.output.flatMap(_.responsesFile)

        _ <- AsyncCall.traverse(
          batchFiles.toList,
          parallelism = math.max(batchFiles.size, 1)
        ) { fileName =>
          underlying.deleteFileCall(fileName).recover { case e =>
            logger.warn(s"Failed to delete the batch file '$fileName': ${e.getMessage}")
          }
        }

        _ <- underlying.deleteBatchCall(batchId)
      } yield ()).mapError(toOpenAIException)
    }

  private def toBatchInfo(batch: GenerateContentBatch): ChatCompletionBatchInfo = {
    val status = batch.state match {
      case Some(BatchState.BATCH_STATE_SUCCEEDED) => ChatCompletionBatchStatus.Completed
      case Some(BatchState.BATCH_STATE_FAILED)    => ChatCompletionBatchStatus.Failed
      case Some(BatchState.BATCH_STATE_CANCELLED) => ChatCompletionBatchStatus.Cancelled
      case Some(BatchState.BATCH_STATE_EXPIRED)   => ChatCompletionBatchStatus.Expired
      // pending, running, unspecified, or absent
      case _ => ChatCompletionBatchStatus.InProgress
    }

    ChatCompletionBatchInfo(
      batch.name,
      status,
      batch.state.map(_.toString).getOrElse("unknown")
    )
  }

  private def splitMessage(messages: Seq[BaseMessage])
    : (Seq[BaseMessage], Option[BaseMessage]) = {
    // a ReasoningMessage (carried reasoning) stays - toGeminiContents puts it back
    val (systemMessages, userMessages) = messages.partition {
      case _: SystemMessage    => true
      case _: DeveloperMessage => true
      case _                   => false
    }

    if (systemMessages.size > 1)
      throw new OpenAIScalaClientException("Only one system message is supported.")

    (userMessages, systemMessages.headOption)
  }

  private def toGeminiContent(message: BaseMessage): Content =
    message match {
      case SystemMessage(content, _) =>
        Content(Seq(Part.Text(content)), Some(ChatRole.User))

      case DeveloperMessage(content, _) =>
        Content(Seq(Part.Text(content)), Some(ChatRole.User))

      case UserMessage(content, _) =>
        Content(Seq(Part.Text(content)), Some(ChatRole.User))

      case UserSeqMessage(content, _) =>
        val parts = content.map {
          case TextContent(content) => Part.Text(content)
          case ImageURLContent(url, _) =>
            if (url.startsWith("data:")) {
              val mediaTypeEncodingAndData = url.drop(5)
              val mediaType = mediaTypeEncodingAndData.takeWhile(_ != ';')
              val encodingAndData = mediaTypeEncodingAndData.drop(mediaType.length + 1)
              val encoding = encodingAndData.takeWhile(_ != ',')
              val data = encodingAndData.drop(encoding.length + 1)

              InlineData(
                mimeType = mediaType,
                data = data
              )
            } else
              FileData(
                mimeType = None,
                fileUri = url
              )

          case FileContent(_, Some(fileData), _) if fileData.startsWith("data:") =>
            val mediaTypeEncodingAndData = fileData.drop(5)
            val mediaType = mediaTypeEncodingAndData.takeWhile(_ != ';')
            val encodingAndData = mediaTypeEncodingAndData.drop(mediaType.length + 1)
            val encoding = encodingAndData.takeWhile(_ != ',')
            val data = encodingAndData.drop(encoding.length + 1)

            if (encoding != "base64") {
              throw new IllegalArgumentException(
                s"FileContent for Gemini: only base64-encoded data URLs are supported, got '$encoding'."
              )
            }

            InlineData(mimeType = mediaType, data = data)

          case _: FileContent =>
            throw new IllegalArgumentException(
              "FileContent for Gemini: only base64 fileData as a data URL is supported " +
                "(e.g. data:application/pdf;base64,...). OpenAI file_id is not portable."
            )
        }

        Content(parts, Some(ChatRole.User))

      case AssistantMessage(content, _, _) =>
        Content(Seq(Part.Text(content)), Some(ChatRole.Model))

      case AssistantToolMessage(content, _, toolCalls) =>
        val parts = collection.mutable.ArrayBuffer.empty[Part]
        content.foreach(text => parts += Part.Text(text))
        toolCalls.foreach { case (id, spec) =>
          spec match {
            case FunctionCallSpec(name, arguments) =>
              val args = parseJsonObjectToMap(arguments, s"function_call args for '$name'")
              parts += Part.FunctionCall(
                id = Some(id),
                name = name,
                args = args,
                thoughtSignature = functionCallSignatures.get(id, name, arguments)
              )
            case other =>
              logger.warn(
                s"Unsupported tool call spec for Gemini: ${other.getClass.getSimpleName}"
              )
          }
        }
        Content(parts.toSeq, Some(ChatRole.Model))

      case ToolMessage(content, toolCallId, name) =>
        val response = content
          .map(parseJsonObjectToMap(_, s"function_response for '$name'"))
          .getOrElse(Map.empty)
        Content(
          Seq(
            Part.FunctionResponse(
              id = Some(toolCallId),
              name = name,
              response = response
            )
          ),
          Some(ChatRole.User)
        )

      case _ => throw new OpenAIScalaClientException("Unsupported message type for Gemini.")
    }

  private def toGeminiSettings(
    settingsAux: CreateChatCompletionSettings,
    systemMessage: Option[BaseMessage]
  ): GenerateContentSettings = {
    // penalties and several candidates are 400s (the latter but on Gemini 2.x) - dropped
    val settings = ChatCompletionSettingsConversions.gemini(settingsAux.model)(settingsAux)

    // handle json schema
    val responseFormat =
      settings.response_format_type.getOrElse(ChatCompletionResponseFormatType.text)

    val jsonOutput =
      responseFormat == ChatCompletionResponseFormatType.json_schema && settings.jsonSchema.isDefined

    val jsonSchema =
      if (jsonOutput) {
        val jsonSchemaDef = settings.jsonSchema.get

        if (jsonSchemaDef.strict)
          logger.warn(
            "OpenAI's 'strict' mode is not supported by Gemini. The schema will be used without strict validation. Note: Gemini does not support 'additionalProperties'."
          )

        // the map form too (since 2.1.0 - it was dropped), read into Gemini's schema
        val structure = RawJsonSchemas.ofStructure(jsonSchemaDef.structure) match {
          case raw: JsonSchema.Raw =>
            RawJsonSchemas.typedWarned(raw, logger.warn(_), "Gemini's structured output")
          case typed =>
            typed
        }

        // Gemini's schema has no free-form objects (an object needs properties): a schema with
        // one goes without it - JSON still, unconstrained - rather than with a placeholder field
        // in its place
        val freeForm = RawJsonSchemas.freeFormObjects(structure).mkString(", ")
        if (freeForm.nonEmpty) {
          logger.warn(
            s"Gemini's response schema cannot express a free-form object (an object without properties that is not closed - a map, or any object; at $freeForm) - '${jsonSchemaDef.name}' is sent without a schema, as JSON."
          )
          None
        } else
          Some(toGeminiJSONSchema(structure))
      } else
        None

    // check for unsupported fields
    checkNotSupported(settings)

    GenerateContentSettings(
      model = settings.model,
      tools = settings.getGeminiTools,
      toolConfig = settings.getGeminiToolConfig,
      safetySettings = None,
      systemInstruction = systemMessage.map(toGeminiContent),
      generationConfig = Some(
        GenerationConfig(
          stopSequences = (if (settings.stop.nonEmpty) Some(settings.stop) else None),
          responseMimeType =
            if (jsonOutput)
              Some("application/json")
            else
              None,
          responseSchema = jsonSchema,
          responseModalities = None,
          candidateCount = settings.n,
          maxOutputTokens = settings.max_tokens,
          temperature = settings.temperature,
          topP = settings.top_p,
          topK = None,
          seed = settings.seed,
          presencePenalty = settings.presence_penalty,
          frequencyPenalty = settings.frequency_penalty,
          responseLogprobs = settings.logprobs,
          logprobs = settings.top_logprobs,
          enableEnhancedCivicAnswers = None,
          speechConfig = None,
          thinkingConfig = toThinkingConfig(
            settings.model,
            settings.reasoning_effort
          )
        )
      ),
      cachedContent = None
    )
  }

  private def checkNotSupported(
    settings: CreateChatCompletionSettings
  ) = {
    def notSupported(
      field: CreateChatCompletionSettings => Option[_],
      fieldName: String
    ): Unit =
      field(settings).foreach { _ =>
        logger.warn(s"OpenAI param '$fieldName' is not yet supported by Gemini. Skipping...")
      }

    def notSupportedCollection(
      field: CreateChatCompletionSettings => Traversable[_],
      fieldName: String
    ): Unit =
      if (field(settings).nonEmpty) {
        logger.warn(s"OpenAI param '$fieldName' is not yet supported by Gemini. Skipping...")
      }

    // reasoning_effort is now supported via thinkingConfig conversion
    notSupported(_.service_tier, "service_tier")
    notSupported(_.parallel_tool_calls, "parallel_tool_calls")
    notSupportedCollection(_.metadata, "metadata")
    notSupportedCollection(_.logit_bias, "logit_bias")
    notSupported(_.user, "user")
    notSupported(_.store, "store")
  }

  /**
   * Converts OpenAI's reasoning_effort to Gemini's ThinkingConfig - `thinkingLevel` or
   * `thinkingBudget` (never both) or nothing, per [[GeminiThinking]] (live-measured per
   * model).
   *
   * @return
   *   ThinkingConfig, or None if reasoning_effort is None or model doesn't support thinking
   */
  private def toThinkingConfig(
    model: String,
    reasoningEffort: Option[ReasoningEffort]
  ): Option[ThinkingConfig] = reasoningEffort.flatMap { effort =>
    GeminiThinking.mode(model) match {
      case GeminiThinking.Levels => toThinkingLevelConfig(model, effort)
      case GeminiThinking.Budget => toThinkingBudgetConfig(GeminiThinking.bare(model), effort)
      case GeminiThinking.Unsupported =>
        logger.warn(
          s"Skipping thinking config for model '$model' - it takes no thinking configuration. Reasoning effort '${effort.toString.toLowerCase}' will be ignored."
        )
        None
    }
  }

  private def toThinkingLevelConfig(
    model: String,
    effort: ReasoningEffort
  ): Option[ThinkingConfig] = {
    val requested: ThinkingLevel = effort match {
      case ReasoningEffort.none | ReasoningEffort.minimal => ThinkingLevel.MINIMAL
      case ReasoningEffort.low                            => ThinkingLevel.LOW
      case ReasoningEffort.medium                         => ThinkingLevel.MEDIUM
      case ReasoningEffort.high                           => ThinkingLevel.HIGH
      // the highest level the model takes - no warning for a model without XHIGH
      case ReasoningEffort.xhigh | ReasoningEffort.max =>
        if (GeminiThinking.supportsXHigh(model))
          ThinkingLevel.XHIGH
        else
          ThinkingLevel.HIGH
    }
    val level = GeminiThinking.level(model, requested)

    if (level != requested)
      logger.warn(
        s"Model '$model' does not support thinking level $requested; mapping reasoning_effort '${effort.toString.toLowerCase}' to $level instead."
      )
    else
      logger.debug(
        s"Converting reasoning effort '${effort.toString.toLowerCase}' to Gemini thinking level: $level (model: $model)"
      )

    Some(
      ThinkingConfig(
        includeThoughts = Some(false),
        thinkingBudget = None, // mutually exclusive with thinkingLevel on Gemini 3
        thinkingLevel = Some(level)
      )
    )
  }

  private def toThinkingBudgetConfig(
    model: String,
    effort: ReasoningEffort
  ): Option[ThinkingConfig] = {
    import io.cequence.wsclient.ConfigImplicits._
    val effortKey = effort.toString.toLowerCase
    val configPath =
      s"$configPrefix.reasoning-effort-thinking-budget-mapping.$effortKey.gemini"

    clientConfig
      .optionalInt(configPath)
      .map { budget =>
        logger.debug(
          s"Converting reasoning effort '$effortKey' to thinking budget: $budget"
        )

        // budget = 0 is out of range for 2.5 Pro (min 128), so clamp to the minimum.
        // 2.5 Flash-Lite's non-zero range is 512-24576 (live-verified: values below 512
        // return 400), so raise sub-floor budgets - notably the 'minimal' mapping (256).
        // Conversely, 2.5 Flash / Flash-Lite cap thinkingBudget at 24576 (Pro allows up to
        // 32768), so clamp the 'max' effort mapping (32768) down on non-Pro models.
        val nonProMaxBudget = 24576
        val flashLiteMinBudget = 512
        val isPro = model.startsWith("gemini-2.5-pro")
        val isFlashLite = model.startsWith("gemini-2.5-flash-lite")
        val budgetFinal =
          if (budget == 0 && isPro) 128
          else if (isFlashLite && budget > 0 && budget < flashLiteMinBudget) {
            logger.warn(
              s"Thinking budget $budget is below the minimum of $flashLiteMinBudget for model '$model'. Clamping to $flashLiteMinBudget."
            )
            flashLiteMinBudget
          } else if (!isPro && budget > nonProMaxBudget) {
            logger.warn(
              s"Thinking budget $budget exceeds the maximum of $nonProMaxBudget for model '$model'. Clamping to $nonProMaxBudget."
            )
            nonProMaxBudget
          } else budget

        ThinkingConfig(
          includeThoughts = Some(false),
          thinkingBudget = Some(budgetFinal),
          thinkingLevel = None
        )
      }
      .orElse {
        logger.warn(
          s"No thinking budget mapping found for reasoning effort '$effortKey' in config path: $configPath"
        )
        None
      }
  }

  private def toGeminiJSONSchema(
    jsonSchema: JsonSchema
  ): Schema = jsonSchema match {
    case raw: JsonSchema.Raw =>
      toGeminiJSONSchema(
        RawJsonSchemas.typedWarned(raw, logger.warn(_), "Gemini's structured output")
      )

    case JsonSchema.String(description, enumVals) =>
      Schema(
        `type` = SchemaType.STRING,
        description = description,
        `enum` = Some(enumVals)
      )

    case JsonSchema.Number(description, _, _, _) =>
      Schema(
        `type` = SchemaType.NUMBER,
        description = description
      )

    case JsonSchema.Integer(description, _, _, _) =>
      Schema(
        `type` = SchemaType.INTEGER,
        description = description
      )

    case JsonSchema.Boolean(description) =>
      Schema(
        `type` = SchemaType.BOOLEAN,
        description = description
      )

    case JsonSchema.Null() =>
      Schema(
        `type` = SchemaType.TYPE_UNSPECIFIED
      )

    case JsonSchema.Object(properties, required, additionalProperties, description) =>
      // additional properties not supported
      if (additionalProperties.nonEmpty && additionalProperties.get)
        logger.warn(
          "Gemini does not support 'additionalProperties' in JSON schema - this field will be ignored"
        )

      val propertiesFinal =
        if (properties.nonEmpty)
          properties
        else
          // GenerateContentRequest.generation_config.response_schema.properties: should be non-empty for OBJECT type
          Seq(
            "_filler_field" -> JsonSchema.String(
              Some(
                "Required field to satisfy Gemini's non-empty object schema requirement. Always output 'none'."
              )
            )
          )

      Schema(
        `type` = SchemaType.OBJECT,
        description = description,
        properties = Some(
          propertiesFinal.map { case (key, jsonSchema) =>
            key -> toGeminiJSONSchema(jsonSchema)
          }.toMap
        ),
        required = Some(required)
      )

    case JsonSchema.Array(items, description) =>
      Schema(
        `type` = SchemaType.ARRAY,
        description = description,
        items = Some(toGeminiJSONSchema(items))
      )

    // a schema or null: Gemini's flag - live 2026-11-03 it answered a {"type": "NULL"} branch of
    // an anyOf with "" or "None", never null
    case JsonSchema.Nullable(inner) =>
      toGeminiJSONSchema(inner).copy(nullable = Some(true))

    // a union: Gemini's own anyOf (live 2026-11-03: objects and string | integer answered right)
    case JsonSchema.AnyOf(schemas, description) =>
      val (nulls, others) = schemas.partition(_.isInstanceOf[JsonSchema.Null])
      Schema(
        `type` = SchemaType.TYPE_UNSPECIFIED,
        description = description,
        nullable =
          if (nulls.nonEmpty)
            Some(true)
          else
            None,
        anyOf = Some(others.map(toGeminiJSONSchema))
      )
  }

  private def toOpenAIResponse(
    response: GenerateContentResponse,
    mcp: McpCallRule = McpCallRule.none
  ): ChatCompletionResponse =
    ChatCompletionResponse(
      id = "gemini",
      created = new java.util.Date(),
      model = response.modelVersion,
      system_fingerprint = None,
      choices = response.candidates.map { candidate =>
        ChatCompletionChoiceInfo(
          index = candidate.index.getOrElse(0),
          message = toOpenAIAssistantMessage(candidate.content, mcp),
          finish_reason = candidate.finishReason.map(_.toString),
          logprobs = None,
          reasoning = rememberedReasoning(candidate.content)
        )
      },
      usage = Some(toOpenAIUsage(response.usageMetadata)),
      originalResponse = Some(response)
    )

  // a candidate's thought summaries (returned when thoughts are included) as a
  // ReasoningMessage, remembered as this service's - sent back as thought parts (see
  // withCarriedThoughts); the function calls' signatures go back via FunctionCallSignatures
  private def rememberedReasoning(content: Content): Option[ReasoningMessage] = {
    val reasoning = toReasoningMessage(content)
    producedReasoning.remember(reasoning)
    reasoning
  }

  private def toReasoningMessage(content: Content): Option[ReasoningMessage] = {
    val blocks = content.parts.collect {
      case part: Part.Text if part.thought.contains(true) =>
        ReasoningBlock(text = Some(part.text), signature = part.thoughtSignature)
    }
    if (blocks.nonEmpty)
      Some(ReasoningMessage(blocks))
    else
      None
  }

  private def toOpenAIChunkResponse(
    response: GenerateContentResponse
  ): ChatCompletionChunkResponse =
    ChatCompletionChunkResponse(
      id = "gemini",
      created = new java.util.Date(),
      model = response.modelVersion,
      system_fingerprint = None,
      choices = response.candidates.map { candidate =>
        ChatCompletionChoiceChunkInfo(
          index = candidate.index.getOrElse(0),
          delta = toOpenAIAssistantChunkMessage(candidate.content),
          finish_reason = candidate.finishReason.map(_.toString)
        )
      },
      usage = Some(toOpenAIUsage(response.usageMetadata))
    )

  private def toOpenAIAssistantMessage(
    content: Content,
    mcp: McpCallRule = McpCallRule.none
  ): AssistantMessage = {
    val texts = content.parts.collect {
      case t: Part.Text if !t.thought.contains(true) => t.text
    }
    val hasClientToolCalls = content.parts.exists {
      case fc: Part.FunctionCall => !mcp.isMcpCall(fc.name)
      case _                     => false
    }

    if (hasClientToolCalls)
      logger.warn(
        "Gemini response includes function calls; OpenAI adapter will expose only text content. " +
          "Inspect originalResponse for tool call details."
      )

    AssistantMessage(texts.mkString("\n"))
  }

  private def toOpenAIAssistantChunkMessage(
    content: Content
  ): ChunkMessageSpec = {
    val texts = content.parts.collect {
      case t: Part.Text if !t.thought.contains(true) => t.text
    }

    ChunkMessageSpec(
      Some(OpenAIChatRole.Assistant),
      if (texts.nonEmpty) Some(texts.mkString("\n")) else None
    )
  }

  private def parseJsonObjectToMap(
    jsonString: String,
    context: String
  ): Map[String, Any] = {
    if (jsonString.trim.isEmpty) {
      Map.empty
    } else {
      try {
        Json.parse(jsonString) match {
          case obj: JsObject =>
            JsonUtil.toValueMap(obj)
          case other =>
            logger.warn(s"Gemini $context is not a JSON object; wrapping as value.")
            JsonUtil.toValueMap(Json.obj("value" -> other))
        }
      } catch {
        case ex: Exception =>
          logger.warn(
            s"Failed to parse Gemini $context as JSON object; sending as raw string.",
            ex
          )
          Map("raw" -> jsonString)
      }
    }
  }

  // see the companion - kept there so the token accounting is unit-testable
  private def toOpenAIUsage(
    usageMetadata: UsageMetadata
  ) = OpenAIGeminiChatCompletionService.toOpenAIUsage(usageMetadata)

  /**
   * Typed streaming with tools: OpenAI function tools become function declarations, merged
   * with any Gemini-native tools from `settings.setGeminiTools(...)` (Google Search, code
   * execution, MCP servers, ...). Thought summaries are requested (`includeThoughts = true`)
   * whenever a thinking config is derived from `reasoning_effort`, unless
   * `settings.setGeminiIncludeThoughts(false)`.
   */
  override def createChatToolCompletionStreamed(
    messages: Seq[BaseMessage],
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String],
    settings: CreateChatCompletionSettings
  ): AsyncStream[ChatChunk] =
    ToolApprovalSettingsOps.refusingDecisionsStream(settings, "The Gemini adapter") {
      val (userMessages, systemMessage) = splitMessage(messages)

      def cachedStream = handleCaching(systemMessage, userMessages, settings).map {
        baseSettings =>
          val geminiSettings =
            withThoughts(
              withTools(baseSettings, tools, responseToolChoice, settings),
              settings
            )

          underlying
            .generateContentStreamed(
              toGeminiContents(userMessages, settings.model),
              geminiSettings
            )
            .via(
              OpenAIGeminiChatCompletionService.chatChunksFlow(mcpCallRule(settings, tools))
            )
            .via(rememberingSignatures)
            // its thoughts, remembered as this service's: a ReasoningMessage built from the
            // chunks (ReasoningMessage.fromChunks) goes back next round as thought parts
            .via(ProducedReasoning.remembering(producedReasoning)(isThought))
            .mapError(toOpenAIException)
      }.mapError(toOpenAIException)

      // the cache step a call ahead of the stream, per run (on ZIO both native)
      AsyncStream.unwrapCall(AsyncCall.defer(cachedStream))
    }

  private def withTools(
    base: GenerateContentSettings,
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String],
    settings: CreateChatCompletionSettings
  ): GenerateContentSettings = {
    // the parameters as a JSON Schema (Gemini's parametersJsonSchema), not Gemini's OpenAPI
    // schema: live 2026-11-03 a derived schema's optional fields (anyOf with null) came back
    // null on 2.5 Flash, 2.5 Flash-Lite, 3.8 Flash and gemini-flash-latest (24 of 24), where
    // the OpenAPI form with nullable: true got placeholders ("normal", 0, "") from 2.5
    // Flash-Lite every time and from 2.5 Flash 1 in 3, and the not-required form was worse
    // still (3.x filled every field); closed objects and an empty object were accepted
    val functionDeclarations = tools.collect { case ft: FunctionTool =>
      FunctionDeclaration(
        name = ft.name,
        description = ft.description.getOrElse(""),
        parametersJsonSchema = Some(Json.toJson(ft.parameters)(jsonSchemaFormat))
      )
    }

    val allTools =
      (if (functionDeclarations.nonEmpty)
         Seq(GeminiTool.FunctionDeclarations(functionDeclarations))
       else Nil) ++ settings.getGeminiTools.getOrElse(Nil) ++
        OpenAIGeminiChatCompletionService.toGeminiMcpServersTool(tools).toSeq

    OpenAIGeminiChatCompletionService.requireMcpServersAlone(allTools)

    // a forced function, else the mode (ToolChoiceSettingsOps), else the native config
    val toolConfig = responseToolChoice.map { name =>
      ToolConfig.FunctionCallingConfig(
        mode = Some(FunctionCallingMode.ANY),
        allowedFunctionNames = Some(Seq(name))
      )
    }.orElse(ToolChoiceSettingsOps.ToolChoiceSettingsExt(settings).toolChoiceMode.map { mode =>
      ToolConfig.FunctionCallingConfig(
        mode = Some(mode match {
          case ToolChoiceMode.Required => FunctionCallingMode.ANY
          case ToolChoiceMode.Disabled => FunctionCallingMode.NONE
        }),
        allowedFunctionNames = None
      )
    }).orElse(settings.getGeminiToolConfig)

    base.copy(
      tools = if (allTools.nonEmpty) Some(allTools) else None,
      toolConfig = toolConfig
    )
  }

  // a sync call asks for thought summaries (its reply's reasoning) only when told to
  private def withRequestedThoughts(
    base: GenerateContentSettings,
    settings: CreateChatCompletionSettings
  ): GenerateContentSettings =
    if (settings.geminiIncludeThoughts.contains(true))
      withThoughts(base, settings)
    else
      base

  // the typed stream exists to surface thinking, so thought summaries default to on - within
  // the thinking config a reasoning_effort derives; asked for explicitly
  // (setGeminiIncludeThoughts(true)), they come from any model that thinks, which Gemini 2.5,
  // 3.x and 4 do by default - so without a reasoning_effort a config carrying just the flag
  private def withThoughts(
    base: GenerateContentSettings,
    settings: CreateChatCompletionSettings
  ): GenerateContentSettings = {
    val includeThoughts = settings.geminiIncludeThoughts.getOrElse(true)

    def ownConfig: Option[ThinkingConfig] =
      if (!settings.geminiIncludeThoughts.contains(true))
        None
      else if (GeminiThinking.mode(settings.model) == GeminiThinking.Unsupported) {
        logger.warn(
          s"Model '${settings.model}' takes no thinking configuration - no thought summaries requested."
        )
        None
      } else
        Some(ThinkingConfig(includeThoughts = Some(true)))

    base.copy(
      generationConfig = base.generationConfig.map(config =>
        config.copy(
          thinkingConfig = config.thinkingConfig match {
            case Some(thinking) => Some(thinking.copy(includeThoughts = Some(includeThoughts)))
            case None           => ownConfig
          }
        )
      )
    )
  }

  override def createChatToolCompletion(
    messages: Seq[BaseMessage],
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String] = None,
    settings: CreateChatCompletionSettings = DefaultSettings.CreateChatToolCompletion
  ): Future[ChatToolCompletionResponse] =
    createChatToolCompletionCall(messages, tools, responseToolChoice, settings).toFuture

  override def createChatToolCompletionCall(
    messages: Seq[BaseMessage],
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String],
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatToolCompletionResponse] =
    AsyncCall.defer {
      ToolApprovalSettingsOps.refusingDecisionsCall(settings, "The Gemini adapter") {
        val (userMessages, systemMessage) = splitMessage(messages)

        // the same tool wiring as the typed stream: function declarations + Gemini-native tools
        // from `setGeminiTools` (MCP servers, Google search, ...)
        (for {
          baseSettings <- handleCaching(systemMessage, userMessages, settings)
          geminiSettings = withTools(baseSettings, tools, responseToolChoice, settings)
          response <- underlying.generateContentCall(
            toGeminiContents(userMessages, settings.model),
            withRequestedThoughts(geminiSettings, settings)
          )
        } yield toOpenAIToolResponse(
          requireMcpCallsExecuted(response, mcpCallRule(settings, tools)),
          mcpCallRule(settings, tools)
        )).mapError(toOpenAIException)
      }
    }

  private def toOpenAIToolResponse(
    response: GenerateContentResponse,
    mcp: McpCallRule = McpCallRule.none
  ): ChatToolCompletionResponse = {
    val choices = response.candidates.map { candidate =>
      // MCP-server calls were run by Gemini - they are not for the caller to execute
      val toolCalls = candidate.content.parts.collect {
        case fc: Part.FunctionCall if !mcp.isMcpCall(fc.name) =>
          val callId = fc.id.getOrElse(java.util.UUID.randomUUID().toString)
          val argsJson = Json.toJson(fc.args)(JsonUtil.StringAnyMapFormat).toString
          fc.thoughtSignature.foreach(
            functionCallSignatures.remember(callId, fc.name, argsJson, _)
          )
          (
            callId,
            FunctionCallSpec(fc.name, argsJson): io.cequence.openaiscala.domain.ToolCallSpec
          )
      }

      val texts = candidate.content.parts.collect {
        case t: Part.Text if !t.thought.contains(true) => t.text
      }

      val message = AssistantToolMessage(
        content = if (texts.nonEmpty) Some(texts.mkString("\n")) else None,
        name = None,
        tool_calls = toolCalls
      )

      ChatToolCompletionChoiceInfo(
        message = message,
        index = candidate.index.getOrElse(0),
        finish_reason = candidate.finishReason.map(_.toString),
        reasoning = rememberedReasoning(candidate.content)
      )
    }

    ChatToolCompletionResponse(
      id = "gemini",
      created = new java.util.Date(),
      model = response.modelVersion,
      system_fingerprint = None,
      choices = choices,
      usage = Some(toOpenAIUsage(response.usageMetadata)),
      originalResponse = Some(response)
    )
  }

  /**
   * Closes the underlying ws client, and releases all its resources.
   */
  override def close(): Unit = underlying.close()
}
