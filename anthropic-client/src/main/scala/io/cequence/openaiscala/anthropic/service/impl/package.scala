package io.cequence.openaiscala.anthropic.service

import io.cequence.openaiscala.domain.Models

import io.cequence.openaiscala.service.RawJsonSchemas
import io.cequence.openaiscala.domain.settings.ToolChoiceMode
import com.typesafe.scalalogging.Logger
import io.cequence.openaiscala.{
  OpenAIScalaClientException,
  OpenAIScalaClientTimeoutException,
  OpenAIScalaClientUnknownHostException,
  OpenAIScalaEngineOverloadedException,
  OpenAIScalaRateLimitException,
  OpenAIScalaServerErrorException,
  OpenAIScalaTokenCountExceededException,
  OpenAIScalaUnauthorizedException
}
import io.cequence.openaiscala.anthropic.domain.CacheControl.Ephemeral
import io.cequence.openaiscala.anthropic.domain.Content.ContentBlock.{
  TextBlock,
  ToolResultBlock,
  ToolUseBlock
}
import io.cequence.openaiscala.anthropic.domain.Content.{ContentBlockBase, ContentBlocks}
import io.cequence.openaiscala.anthropic.domain.Message.SystemMessageContent
import io.cequence.openaiscala.anthropic.domain.response.CreateMessageResponse.UsageInfo
import io.cequence.openaiscala.anthropic.domain.response.{
  ContentBlockDelta,
  CreateMessageResponse,
  DeltaBlock,
  MessageDeltaUsage,
  MessageStreamEvent
}
import io.cequence.openaiscala.anthropic.JsonFormats.contentBlockFormat
import io.cequence.openaiscala.anthropic.domain.Content.ContentBlock
import io.cequence.openaiscala.anthropic.domain.{
  BashCodeExecutionToolResultContent,
  CodeExecutionToolResultContent,
  McpToolResultString,
  McpToolResultStructured,
  TextEditorCodeExecutionToolResultContent,
  WebFetchToolResultContent,
  WebSearchToolResultContent
}
import io.cequence.openaiscala.domain.response.ChatChunk
import play.api.libs.json.JsNull
import scala.collection.mutable
import io.cequence.openaiscala.anthropic.domain.settings.{
  AnthropicCreateMessageSettings,
  OutputConfig,
  OutputEffort,
  Speed,
  ThinkingSettings
}
import io.cequence.openaiscala.anthropic.domain.{CacheControl, Content, Message, OutputFormat}
import io.cequence.openaiscala.anthropic.domain.tools.ToolChoice
import io.cequence.openaiscala.domain.response.{
  ChatCompletionChoiceChunkInfo,
  ChatCompletionChoiceInfo,
  ChatCompletionChunkResponse,
  ChatCompletionResponse,
  ChunkMessageSpec,
  CompletionTokenDetails,
  PromptTokensDetails,
  TracedBlock,
  UsageInfo => OpenAIUsageInfo
}
import io.cequence.openaiscala.domain.settings.{
  ChatCompletionResponseFormatType,
  CreateChatCompletionSettings,
  ReasoningEffort
}
import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettingsOps.RichCreateChatCompletionSettings
import io.cequence.openaiscala.domain.{
  ChatRole,
  FunctionCallChunkSpec,
  JsonSchema,
  FunctionCallSpec,
  MessageSpec,
  ReasoningBlock,
  ReasoningMessage,
  SystemMessage,
  ToolCallChunkSpec,
  AssistantMessage => OpenAIAssistantMessage,
  AssistantToolMessage => OpenAIAssistantToolMessage,
  ToolMessage => OpenAIToolMessage,
  BaseMessage => OpenAIBaseMessage,
  Content => OpenAIContent,
  FileContent => OpenAIFileContent,
  ImageURLContent => OpenAIImageContent,
  TextContent => OpenAITextContent,
  UserMessage => OpenAIUserMessage,
  UserSeqMessage => OpenAIUserSeqMessage
}
import io.cequence.openaiscala.service.HasOpenAIConfig
import io.cequence.wsclient.stream.AsyncPipe
import org.slf4j.LoggerFactory
import play.api.libs.json.{JsObject, Json}

import java.{util => ju}
import scala.concurrent.Future

package object impl extends AnthropicServiceConsts with HasOpenAIConfig {

  private val logger: Logger = Logger(
    LoggerFactory.getLogger("io.cequence.openaiscala.anthropic.service.impl")
  )

  def toAnthropicSystemMessages(
    messages: Seq[OpenAIBaseMessage],
    settings: CreateChatCompletionSettings
  ): Seq[Message] = {
    assert(
      messages.forall(_.isSystem),
      "All messages must be system messages"
    )

    val useSystemCache: Option[CacheControl] =
      if (settings.useAnthropicSystemMessagesCache) Some(Ephemeral()) else None

    val messageStrings =
      messages.zipWithIndex.collect { case (SystemMessage(content, _), index) =>
        useSystemCache match {
          case Some(cacheControl) =>
            if (index == messages.size - 1)
              ContentBlockBase(TextBlock(content), Some(cacheControl))
            else ContentBlockBase(TextBlock(content), None)

          case None => ContentBlockBase(TextBlock(content))
        }
      }

    if (messageStrings.isEmpty)
      Seq.empty
    else
      Seq(SystemMessageContent(messageStrings))
  }

  def toAnthropicMessages(
    messages: Seq[OpenAIBaseMessage],
    settings: CreateChatCompletionSettings
  ): Seq[Message] = {

    // carried reasoning (a ReasoningMessage) opens the assistant turn that follows it as its
    // thinking blocks - Anthropic wants them first; one followed by anything else is left out.
    // Only signed thinking and redacted thinking go back (the adapter passes only the
    // reasoning its own service returned)
    val conversation: List[(Seq[ContentBlockBase], OpenAIBaseMessage)] =
      messages.foldRight(List.empty[(Seq[ContentBlockBase], OpenAIBaseMessage)]) {
        case (ReasoningMessage(blocks), following) =>
          // signed thinking, or redacted thinking (encrypted, no id - an id is a Responses item)
          val thinking = blocks.filter(_.id.isEmpty).flatMap { block =>
            block.signature
              .map(signature =>
                ContentBlockBase(
                  ContentBlock.ThinkingBlock(block.text.getOrElse(""), signature)
                )
              )
              .orElse(
                block.encrypted
                  .map(data => ContentBlockBase(ContentBlock.RedactedThinkingBlock(data)))
              )
          }
          following match {
            case (noThinking, next) :: rest
                if noThinking.isEmpty && next.role == ChatRole.Assistant =>
              (thinking, next) :: rest
            case _ => following
          }

        case (message, following) => (Nil, message) :: following
      }

    val anthropicMessages: Seq[Message] = conversation.collect {
      case (_, OpenAIUserMessage(content, _)) => Message.UserMessage(content)

      case (_, OpenAIUserSeqMessage(contents, _)) =>
        Message.UserMessageContent(contents.map(toAnthropic))

      case (thinking, OpenAIAssistantMessage(content, _, _)) =>
        if (thinking.isEmpty)
          Message.AssistantMessage(content)
        else
          Message.AssistantMessageContent(
            thinking ++ Seq(ContentBlockBase(TextBlock(content))).filter(_ => content.nonEmpty)
          )

      // assistant tool calls -> assistant turn with tool_use blocks
      case (thinking, OpenAIAssistantToolMessage(content, _, toolCalls)) =>
        val toolUseBlocks = toolCalls.collect {
          case (toolCallId, FunctionCallSpec(name, arguments)) =>
            val input = scala.util.Try(Json.parse(arguments).as[JsObject]) match {
              case scala.util.Success(value) => value
              case scala.util.Failure(cause) =>
                throw new OpenAIScalaClientException(
                  s"Tool call '$toolCallId' ($name) has invalid JSON object arguments",
                  cause
                )
            }
            ContentBlockBase(ToolUseBlock(toolCallId, name, input))
        }
        val textBlocks = content.map(text => ContentBlockBase(TextBlock(text))).toSeq
        Message.AssistantMessageContent(thinking ++ textBlocks ++ toolUseBlocks)

      // client-executed tool result -> user turn with a tool_result block
      case (_, OpenAIToolMessage(content, toolCallId, _)) =>
        Message.UserMessageContent(
          Seq(
            ContentBlockBase(
              ToolResultBlock(content.getOrElse(""), isError = None, toolUseId = toolCallId)
            )
          )
        )

      // legacy message type
      case (_, MessageSpec(role, content, _)) if role == ChatRole.User =>
        Message.UserMessage(content)

      case _ => throw new OpenAIScalaClientException("Unsupported message type")
    }

    // merge consecutive tool-result user turns into one - parallel tool calls arrive as
    // separate OpenAI tool messages but Anthropic expects a single user turn with all results
    val anthropicMessagesMerged: Seq[Message] =
      anthropicMessages.foldLeft(List.empty[Message]) {
        case (
              init :+ Message.UserMessageContent(prevBlocks),
              Message.UserMessageContent(newBlocks)
            )
            if prevBlocks.forall(_.content.isInstanceOf[ToolResultBlock]) &&
              newBlocks.forall(_.content.isInstanceOf[ToolResultBlock]) =>
          init :+ Message.UserMessageContent(prevBlocks ++ newBlocks)

        case (acc, message) => acc :+ message
      }

    // apply cache control to user messages
    // crawl through anthropicMessages, and apply to the first N user messages cache control, where N = countUserMessagesToCache
    val countUserMessagesToCache = settings.anthropicCachedUserMessagesCount

    val anthropicMessagesWithCache: Seq[Message] = anthropicMessagesMerged
      .foldLeft((List.empty[Message], countUserMessagesToCache)) {
        case ((acc, userMessagesToCacheCount), message) =>
          message match {
            case Message.UserMessage(contentString, _) =>
              val newCacheControl =
                if (userMessagesToCacheCount > 0) Some(Ephemeral()) else None
              (
                acc :+ Message.UserMessage(contentString, newCacheControl),
                userMessagesToCacheCount - newCacheControl.map(_ => 1).getOrElse(0)
              )

            case Message.UserMessageContent(contentBlocks) =>
              val (newContentBlocks, remainingCache) =
                contentBlocks.foldLeft(
                  (Seq.empty[ContentBlockBase], userMessagesToCacheCount)
                ) { case ((acc, cacheLeft), content) =>
                  val cacheControl = if (cacheLeft > 0) Some(Ephemeral()) else None
                  val newCacheLeft = cacheLeft - cacheControl.map(_ => 1).getOrElse(0)
                  val block = content.copy(cacheControl = cacheControl)
                  (acc :+ block, newCacheLeft)
                }
              (acc :+ Message.UserMessageContent(newContentBlocks), remainingCache)

            case assistant: Message.AssistantMessage =>
              (acc :+ assistant, userMessagesToCacheCount)

            case assistants: Message.AssistantMessageContent =>
              (acc :+ assistants, userMessagesToCacheCount)
          }
      }
      ._1
    anthropicMessagesWithCache
  }

  def toAnthropic(content: OpenAIContent): Content.ContentBlockBase = {
    content match {
      case OpenAITextContent(text) =>
        ContentBlockBase(TextBlock(text))

      case OpenAIImageContent(url, _) =>
        if (url.startsWith("data:")) {
          val mediaTypeEncodingAndData = url.drop(5)
          val mediaType = mediaTypeEncodingAndData.takeWhile(_ != ';')
          val encodingAndData = mediaTypeEncodingAndData.drop(mediaType.length + 1)
          val encoding = encodingAndData.takeWhile(_ != ',')
          val data = encodingAndData.drop(encoding.length + 1)

          val `type` = if (mediaType.startsWith("image/")) "image" else "document"

          ContentBlockBase(
            Content.ContentBlock.MediaBlock(`type`, encoding, mediaType, data)
          )
        } else {
          throw new IllegalArgumentException(
            "Image content only supported by providing image data directly."
          )
        }

      case OpenAIFileContent(fileIdOpt, fileDataOpt, filenameOpt) =>
        (fileIdOpt, fileDataOpt) match {
          case (Some(fileId), _) =>
            ContentBlockBase(
              Content.ContentBlock.FileDocumentContentBlock(fileId, title = filenameOpt)
            )

          case (_, Some(fileData)) if fileData.startsWith("data:") =>
            val mediaTypeEncodingAndData = fileData.drop(5)
            val mediaType = mediaTypeEncodingAndData.takeWhile(_ != ';')
            val encodingAndData = mediaTypeEncodingAndData.drop(mediaType.length + 1)
            val encoding = encodingAndData.takeWhile(_ != ',')
            val data = encodingAndData.drop(encoding.length + 1)
            val isImage = mediaType.startsWith("image/")
            val `type` = if (isImage) "image" else "document"
            // Anthropic only accepts `title` on document blocks; image blocks reject it.
            val title = if (isImage) None else filenameOpt
            ContentBlockBase(
              Content.ContentBlock.MediaBlock(`type`, encoding, mediaType, data, title = title)
            )

          case _ =>
            throw new IllegalArgumentException(
              "FileContent for Anthropic requires either fileId or fileData as a data URL " +
                "(e.g. data:application/pdf;base64,... or data:image/jpeg;base64,...)."
            )
        }
    }
  }

  /**
   * Converts OpenAI's reasoning_effort to Anthropic's thinking budget using the configured
   * mapping.
   *
   * @param reasoningEffort
   *   The reasoning effort level from OpenAI settings
   * @return
   *   Thinking budget in tokens, or None if reasoning_effort is None or budget is 0
   */
  private def toThinkingBudget(
    reasoningEffort: Option[ReasoningEffort]
  ): Option[Int] = {
    import io.cequence.wsclient.ConfigImplicits._

    reasoningEffort.flatMap { effort =>
      val effortKey = effort.toString.toLowerCase
      val configPath =
        s"$configPrefix.reasoning-effort-thinking-budget-mapping.$effortKey.anthropic"

      clientConfig.optionalInt(configPath) match {
        case Some(budget) =>
          logger.debug(
            s"Converting reasoning effort '$effortKey' to Anthropic thinking budget: $budget"
          )

          if (budget == 0) {
            // budget = 0 means "don't enable extended thinking at all"
            // Return None to omit the thinking block instead of sending budget_tokens=0
            None
          } else if (budget < 1024) {
            // Anthropic minimum is 1024
            logger.warn(
              s"Thinking budget $budget is below Anthropic minimum of 1024. Clamping to 1024."
            )
            Some(1024)
          } else {
            Some(budget)
          }

        case None =>
          logger.warn(
            s"No thinking budget mapping found for reasoning effort '$effortKey' in config path: $configPath"
          )
          None
      }
    }
  }

  // Short ids are substrings of their Bedrock equivalents
  // (e.g. "anthropic.claude-opus-4-7-v1" contains "claude-opus-4-7"),
  // so a `contains` check covers both direct API and Bedrock model IDs.
  // NOTE: "claude-fable-5" is a substring of "claude-fable-5-1", so it already matches Fable
  // 5.1 via `contains`; claude_fable_5_1 is still listed explicitly for clarity. The same holds
  // for "claude-mythos-5" / "claude-mythos-5-1" (Mythos = Fable with fewer safeguards, same API
  // behaviour). Likewise "claude-opus-5" matches "claude-opus-5-5" and "claude-sonnet-5"
  // matches "claude-sonnet-5-5" (and both their 5.6 successors); the point releases are listed
  // anyway.
  private val outputEffortModels: Set[String] = Set(
    Models.anthropic.claude_fable_5_2,
    Models.anthropic.claude_fable_5_1,
    Models.anthropic.claude_fable_5,
    Models.anthropic.claude_mythos_5_2,
    Models.anthropic.claude_mythos_5_1,
    Models.anthropic.claude_mythos_5,
    Models.anthropic.claude_opus_5_6,
    Models.anthropic.claude_opus_5_5,
    Models.anthropic.claude_opus_5,
    Models.anthropic.claude_opus_4_8,
    Models.anthropic.claude_opus_4_7,
    Models.anthropic.claude_opus_4_6,
    Models.anthropic.claude_sonnet_5_6,
    Models.anthropic.claude_sonnet_5_5,
    Models.anthropic.claude_sonnet_5,
    Models.anthropic.claude_sonnet_4_6,
    Models.anthropic.claude_haiku_5_5
  )

  // Models that accept output_config.effort = xhigh - narrower than outputEffortModels:
  // Opus 4.6 / Sonnet 4.6 reject xhigh though they do accept max (live-verified 2026-07-11).
  private val xhighOutputEffortModels: Set[String] = Set(
    Models.anthropic.claude_fable_5_2,
    Models.anthropic.claude_fable_5_1,
    Models.anthropic.claude_fable_5,
    Models.anthropic.claude_mythos_5_2,
    Models.anthropic.claude_mythos_5_1,
    Models.anthropic.claude_mythos_5,
    Models.anthropic.claude_opus_5_6,
    Models.anthropic.claude_opus_5_5,
    Models.anthropic.claude_opus_5,
    Models.anthropic.claude_opus_4_8,
    Models.anthropic.claude_opus_4_7,
    Models.anthropic.claude_sonnet_5_6,
    Models.anthropic.claude_sonnet_5_5,
    Models.anthropic.claude_sonnet_5,
    Models.anthropic.claude_haiku_5_5
  )

  // Models where extended thinking with budget_tokens and the sampling params
  // (temperature, top_p, top_k) are fully removed - sending them returns a 400.
  // Adaptive thinking is the only thinking mode.
  private val adaptiveOnlyThinkingModels: Set[String] = Set(
    Models.anthropic.claude_fable_5_2,
    Models.anthropic.claude_fable_5_1,
    Models.anthropic.claude_fable_5,
    Models.anthropic.claude_mythos_5_2,
    Models.anthropic.claude_mythos_5_1,
    Models.anthropic.claude_mythos_5,
    Models.anthropic.claude_opus_5_6,
    Models.anthropic.claude_opus_5_5,
    Models.anthropic.claude_opus_5,
    Models.anthropic.claude_opus_4_8,
    Models.anthropic.claude_opus_4_7,
    Models.anthropic.claude_sonnet_5_6,
    Models.anthropic.claude_sonnet_5_5,
    Models.anthropic.claude_sonnet_5,
    Models.anthropic.claude_haiku_5_5
  )

  private def isAdaptiveOnlyThinkingModel(model: String): Boolean = {
    val m = model.toLowerCase
    adaptiveOnlyThinkingModels.exists(m.contains)
  }

  // Models where forced tool use is removed: tool_choice of type "any" or "tool" returns
  // 400 ("tool_choice: type "tool" and "any" are not supported for this model."). Only
  // "auto" / "none" are accepted; disable_parallel_tool_use still works with "auto".
  // Same `contains` convention as above so Bedrock/Vertex-prefixed ids match too.
  // NOTE: "claude-fable-5" (Fable 5) is deliberately NOT in this set - Fable 5 still supports
  // forced tool_choice, only its successors Fable 5.1 and 5.2 dropped it (5.2 live-verified
  // 2026-11-09 - "claude-fable-5-1" does not match "claude-fable-5-2", so each is listed).
  // Mythos 5.1 / 5.2 are the same models as Fable 5.1 / 5.2 (not live-verified here -
  // invite-only), so they are treated identically. Opus
  // 5.5 and Sonnet 5.5 dropped it too (live-verified 2026-09-22 / 2026-09-29 on the Claude API
  // and Bedrock), while Opus 5 and Sonnet 5 still accept it - "claude-opus-5" and
  // "claude-sonnet-5" are NOT listed, they would match their 5.5 successors only. Opus 5.6 and
  // Sonnet 5.6 refuse it too (live-verified 2026-12-22).
  private val forcedToolChoiceUnsupportedModels: Set[String] = Set(
    Models.anthropic.claude_fable_5_2,
    Models.anthropic.claude_fable_5_1,
    Models.anthropic.claude_mythos_5_2,
    Models.anthropic.claude_mythos_5_1,
    Models.anthropic.claude_opus_5_6,
    Models.anthropic.claude_opus_5_5,
    Models.anthropic.claude_sonnet_5_6,
    Models.anthropic.claude_sonnet_5_5
  )

  // Models that think by default (omitting `thinking` means adaptive thinking at the default
  // effort), so reasoning_effort = none needs their lowest setting sent explicitly: Sonnet 5.5
  // rejects `disabled` - its lowest is `between_tools`, no up-front thinking, progress updates
  // between tool calls only (live-verified 2026-09-29); Haiku 5.5 takes `disabled` (at effort
  // high or below - no effort goes with it) and rejects `between_tools` (live-verified
  // 2026-10-07).
  private val noneThinkingByModel: Seq[(String, ThinkingSettings)] = Seq(
    Models.anthropic.claude_sonnet_5_5 -> ThinkingSettings.betweenTools,
    Models.anthropic.claude_haiku_5_5 -> ThinkingSettings.disabled
  )

  // Models that cannot turn thinking off at all (`disabled` and `between_tools` are 400s): for
  // reasoning_effort = none the least thinking is adaptive at effort low, Anthropic's advice
  // (live-verified 2026-12-22 on Opus 5.6 / Sonnet 5.6, whose default effort is medium)
  private val noneAsLowEffortModels: Seq[String] = Seq(
    Models.anthropic.claude_opus_5_6,
    Models.anthropic.claude_sonnet_5_6
  )

  // Models that refuse carried thinking whose prefix changed (400 "Invalid `signature` in
  // `thinking` block") - live 2026-12-22 on Sonnet 5.6; Anthropic documents it for Opus / Sonnet
  // 5.6 and Fable / Mythos 5.2. Claude 4.6, Haiku 4.5, Sonnet / Opus 5.5 and Fable 5.1 accepted
  // and read such a block the same day, so it is kept for them (see ThinkingBindings)
  private val prefixBoundThinkingModels: Seq[String] = Seq(
    Models.anthropic.claude_opus_5_6,
    Models.anthropic.claude_sonnet_5_6,
    Models.anthropic.claude_fable_5_2,
    Models.anthropic.claude_mythos_5_2
  )

  private[impl] def bindsThinkingToPrefix(model: String): Boolean = {
    val m = model.toLowerCase
    prefixBoundThinkingModels.exists(m.contains)
  }

  private def noneAsLowEffort(model: String): Boolean = {
    val m = model.toLowerCase
    noneAsLowEffortModels.exists(m.contains)
  }

  private def noneThinking(model: String): Option[ThinkingSettings] = {
    val m = model.toLowerCase
    noneThinkingByModel.collectFirst { case (id, thinking) if m.contains(id) => thinking }
  }

  def supportsForcedToolChoice(model: String): Boolean = {
    val m = model.toLowerCase
    !forcedToolChoiceUnsupportedModels.exists(m.contains)
  }

  /**
   * Maps the OpenAI-style `responseToolChoice` (a forced tool name, or None for auto) to
   * Anthropic's ToolChoice. On models that reject forced tool use (Fable 5.1, Opus / Sonnet
   * 5.5) a forced tool name is downgraded to `auto` plus a system-prompt instruction naming
   * the tool, which is Anthropic's recommended replacement. Returns the tool choice and any
   * extra system messages that must be appended to the caller's system messages.
   */
  def toAnthropicToolChoice(
    model: String,
    responseToolChoice: Option[String],
    disableParallelToolUse: Option[Boolean],
    toolChoiceMode: Option[ToolChoiceMode] = None
  ): (ToolChoice, Seq[SystemMessage]) =
    responseToolChoice match {
      case Some(name) if supportsForcedToolChoice(model) =>
        (ToolChoice.Tool(name, disableParallelToolUse), Nil)

      case Some(name) =>
        logger.warn(
          s"Model '$model' does not support forced tool_choice (type 'tool'/'any' returns 400). " +
            s"Downgrading to tool_choice=auto with a system instruction to call tool '$name'."
        )
        (
          ToolChoice.Auto(disableParallelToolUse),
          Seq(SystemMessage(s"You must respond by calling the tool named '$name'."))
        )

      // no forced function: the mode (ToolChoiceSettingsOps), else auto
      case None =>
        toolChoiceMode match {
          case Some(ToolChoiceMode.Required) if supportsForcedToolChoice(model) =>
            (ToolChoice.Any(disableParallelToolUse), Nil)

          case Some(ToolChoiceMode.Required) =>
            logger.warn(
              s"Model '$model' does not support forced tool_choice (type 'any' returns 400). " +
                "Downgrading to tool_choice=auto with a system instruction to call a tool."
            )
            (
              ToolChoice.Auto(disableParallelToolUse),
              Seq(SystemMessage("You must respond by calling one of the tools."))
            )

          case Some(ToolChoiceMode.Disabled) =>
            (ToolChoice.None, Nil)

          case None =>
            (ToolChoice.Auto(disableParallelToolUse), Nil)
        }
    }

  /**
   * Models that support the adaptive thinking + output_config.effort parameter. For these we
   * map OpenAI's reasoning_effort directly to Anthropic's OutputEffort and skip the legacy
   * thinking.budget_tokens flow.
   */
  private def supportsOutputEffort(model: String): Boolean = {
    val m = model.toLowerCase
    outputEffortModels.exists(m.contains)
  }

  private def toOutputEffort(
    reasoningEffort: Option[ReasoningEffort],
    model: String
  ): Option[OutputEffort] = reasoningEffort.flatMap {
    case ReasoningEffort.none => None
    case ReasoningEffort.minimal =>
      logger.warn(
        "Mapping reasoning_effort 'minimal' to Anthropic OutputEffort 'low' - Anthropic has no equivalent 'minimal' level, so the mapping is not one-to-one."
      )
      Some(OutputEffort.low)
    case ReasoningEffort.low    => Some(OutputEffort.low)
    case ReasoningEffort.medium => Some(OutputEffort.medium)
    case ReasoningEffort.high   => Some(OutputEffort.high)
    case ReasoningEffort.xhigh  =>
      // OutputEffort.xhigh is supported only on Opus 4.7+ (Opus 4.7, 4.8, 5, 5.5), Fable
      // 5/5.1, and Sonnet 5/5.5; downgrade to high on Opus 4.6 / Sonnet 4.6 to avoid a remote 400
      // from Anthropic.
      val m = model.toLowerCase
      if (xhighOutputEffortModels.exists(m.contains)) {
        Some(OutputEffort.xhigh)
      } else {
        logger.warn(
          s"reasoning_effort=xhigh is Opus 4.7+ only; downgrading to 'high' for model '$model'."
        )
        Some(OutputEffort.high)
      }
    case ReasoningEffort.max =>
      // OutputEffort.max is supported by every output-effort model - including Opus 4.6 and
      // Sonnet 4.6, which reject xhigh (live-verified 2026-07-11) - and toOutputEffort is only
      // reached when supportsOutputEffort(model) holds, so no model gate is needed here.
      Some(OutputEffort.max)
  }

  /**
   * Strips `minimum` / `maximum` off every numeric property of a STRUCTURED-OUTPUT schema,
   * returning the sanitized schema and the paths it changed. Anthropic answers 400
   * ("output_format.schema: For 'integer' type, properties maximum, minimum are not
   * supported", live-verified 2026-09-17 on Haiku 4.5 and Fable 5.1) rather than ignoring
   * them, which would fail requests that work everywhere else; `enum` IS supported and is left
   * untouched.
   *
   * TODO revisit: drop this sanitizing once Anthropic accepts the bounds - and note it is
   * deliberately NOT applied to TOOL input schemas, which accept `minimum` / `maximum` today.
   */
  private[impl] def dropNumericBounds(schema: JsonSchema): (JsonSchema, Seq[String]) = {
    val dropped = mutable.ListBuffer.empty[String]

    def pathOf(path: Seq[String]): String =
      if (path.isEmpty) "<root>" else path.mkString(".")

    def aux(
      path: Seq[String],
      schema: JsonSchema
    ): JsonSchema =
      schema match {
        case number: JsonSchema.Number
            if number.minimum.isDefined || number.maximum.isDefined =>
          dropped += pathOf(path)
          number.copy(minimum = None, maximum = None)

        case integer: JsonSchema.Integer
            if integer.minimum.isDefined || integer.maximum.isDefined =>
          dropped += pathOf(path)
          integer.copy(minimum = None, maximum = None)

        case obj: JsonSchema.Object =>
          obj.copy(properties = obj.properties.map { case (name, property) =>
            name -> aux(path :+ name, property)
          })

        case array: JsonSchema.Array =>
          array.copy(items = aux(path :+ "[]", array.items))

        case union: JsonSchema.AnyOf =>
          union.copy(schemas = union.schemas.map(aux(path, _)))

        // a schema as written: its numeric bounds removed from the JSON
        case raw: JsonSchema.Raw =>
          val (withoutBounds, paths) = RawJsonSchemas.withoutNumericBounds(raw)
          dropped ++= paths
          withoutBounds

        case other => other
      }

    (aux(Nil, schema), dropped.toSeq)
  }

  def toAnthropicSettings(
    settings: CreateChatCompletionSettings
  ): AnthropicCreateMessageSettings = {
    val useOutputEffort = supportsOutputEffort(settings.model)
    val adaptiveOnly = isAdaptiveOnlyThinkingModel(settings.model)
    val explicitBudget = settings.anthropicThinkingBudgetTokens

    // Priority:
    //   1. Explicit anthropicThinkingBudgetTokens -> legacy manual thinking
    //      (preserves pre-existing behavior; user explicitly chose this mode).
    //      Exception: on adaptive-only models (Fable 5/5.1, Opus 5/4.8/4.7) budget_tokens
    //      returns a 400, so we switch to adaptive thinking instead.
    //   2. Model supports output_config.effort and reasoning_effort is set ->
    //      adaptive thinking + OutputEffort.
    //   3. Otherwise -> legacy reasoning_effort -> thinking budget via config.
    val (thinkingSettings, outputEffort): (Option[ThinkingSettings], Option[OutputEffort]) =
      explicitBudget match {
        case Some(budget) if adaptiveOnly =>
          logger.warn(
            s"Model '${settings.model}' does not support thinking budget_tokens (returns 400). " +
              s"Ignoring anthropicThinkingBudgetTokens=$budget and using adaptive thinking instead."
          )
          (Some(ThinkingSettings.adaptive), None)
        case Some(budget) =>
          (Some(ThinkingSettings.enabled(budget)), None)
        // no thinking: the lowest setting of a model that thinks by default
        case None
            if settings.reasoning_effort.contains(ReasoningEffort.none) &&
              noneThinking(settings.model).isDefined =>
          (noneThinking(settings.model), None)
        case None
            if settings.reasoning_effort.contains(ReasoningEffort.none) &&
              noneAsLowEffort(settings.model) =>
          logger.warn(
            s"Model '${settings.model}' cannot turn thinking off - reasoning_effort 'none' is sent as adaptive thinking at effort 'low'."
          )
          (Some(ThinkingSettings.adaptive), Some(OutputEffort.low))
        case None if useOutputEffort =>
          val effort = toOutputEffort(settings.reasoning_effort, settings.model)
          (effort.map(_ => ThinkingSettings.adaptive), effort)
        case None =>
          val budget = toThinkingBudget(settings.reasoning_effort)
          (budget.map(ThinkingSettings.enabled), None)
      }

    // Enabled if either adaptive thinking or legacy budget-based thinking is active.
    val thinkingEnabled = thinkingSettings.isDefined

    // handle json schema
    val responseFormat =
      settings.response_format_type.getOrElse(ChatCompletionResponseFormatType.text)

    val jsonSchema =
      if (
        responseFormat == ChatCompletionResponseFormatType.json_schema && settings.jsonSchema.isDefined
      ) {
        val jsonSchemaDef = settings.jsonSchema.get

        // the map form goes out as written too (since 2.1.0 - it was dropped)
        val schema = RawJsonSchemas.ofStructure(jsonSchemaDef.structure)

        // Anthropic takes only closed objects (live 2026-12-03: an object without
        // `additionalProperties: false` - absent, true or a schema - is a 400), so a free-form
        // one would be closed to `{}`: a schema with one goes without it, as the map form did
        val freeForm = RawJsonSchemas.freeFormObjects(schema).mkString(", ")

        if (freeForm.nonEmpty) {
          logger.warn(
            s"Anthropic's structured output cannot express a free-form object (an object without properties that is not closed - a map, or any object; at $freeForm) - '${jsonSchemaDef.name}' is sent without a schema."
          )
          None
        } else {
          if (jsonSchemaDef.strict)
            logger.warn(
              "OpenAI's 'strict' mode is not supported by Anthropic. The schema will be used without strict validation, and 'additionalProperties' will be set to false by default on all objects."
            )

          // an object open to more properties than it names: closed, holding only those
          val closed =
            JsonSchema.setAdditionalPropertiesToFalse(schema, overrideExisting = true)
          if (closed != JsonSchema.setAdditionalPropertiesToFalse(schema))
            logger.warn(
              s"Anthropic's structured output takes no open object ('additionalProperties' true or a schema) - the open objects of '${jsonSchemaDef.name}' are closed, holding only the properties they name."
            )

          val (sanitizedSchema, droppedBounds) = dropNumericBounds(closed)

          if (droppedBounds.nonEmpty)
            logger.warn(
              "Anthropic's structured output rejects 'minimum' / 'maximum' on numeric " +
                s"properties - dropped from: ${droppedBounds.mkString(", ")}. Constrain the " +
                "values with 'enum' instead, which Anthropic does honour."
            )

          Some(sanitizedSchema)
        }
      } else
        None

    // Adaptive-only models (Fable 5/5.1, Opus 5/4.8/4.7) reject temperature/top_p/top_k with a 400
    // - drop them entirely. Otherwise, when thinking is enabled, temperature must be 1.0.
    val temperature =
      if (adaptiveOnly) {
        settings.temperature.foreach { temp =>
          logger.warn(
            s"Model '${settings.model}' does not support the temperature parameter (returns 400). Dropping temperature=$temp."
          )
        }
        None
      } else if (thinkingEnabled) {
        settings.temperature match {
          case Some(temp) if temp != 1.0 =>
            logger.warn(
              s"Temperature is set to $temp but thinking is enabled. Anthropic requires temperature=1 when using extended thinking. Overriding to 1.0."
            )
            Some(1.0)
          case other =>
            // No temperature set or already 1.0, keep as is
            other
        }
      } else {
        // No thinking, use original temperature
        settings.temperature
      }

    val topP =
      if (adaptiveOnly) {
        settings.top_p.foreach { p =>
          logger.warn(
            s"Model '${settings.model}' does not support the top_p parameter (returns 400). Dropping top_p=$p."
          )
        }
        None
      } else
        settings.top_p

    // When the caller doesn't set max_tokens, fall back to the MODEL's real output cap
    // (defaultMaxTokens) rather than a flat constant - adaptive-thinking models (Sonnet 4.6,
    // Fable 5/5.1, ...) never send budget_tokens, so nothing below catches an unset max_tokens
    // being too small; live-verified: an 85-entity JSON extraction on claude-sonnet-4-6 was
    // silently truncated mid-JSON at exactly 2048 tokens (the old flat default) instead of
    // using the model's real 128k-token cap.
    //
    // Separately, Anthropic requires budget_tokens < max_tokens on the legacy (budget-based)
    // thinking path; adaptive thinking carries no budget_tokens, so it is unaffected. Already
    // broken at the 2048 default with medium/high/xhigh budgets - raise max_tokens above the
    // budget, keeping the default response headroom on top.
    val baseMaxTokens = settings.max_tokens.getOrElse(defaultMaxTokens(settings.model))
    val maxTokens = thinkingSettings.flatMap(_.budget_tokens) match {
      case Some(budget) if budget >= baseMaxTokens =>
        val raised = budget + DefaultSettings.CreateMessage.max_tokens
        logger.warn(
          s"max_tokens ($baseMaxTokens) must exceed the thinking budget_tokens ($budget). " +
            s"Raising max_tokens to $raised (budget + ${DefaultSettings.CreateMessage.max_tokens} response headroom)."
        )
        raised
      case _ => baseMaxTokens
    }

    AnthropicCreateMessageSettings(
      model = settings.model,
      max_tokens = maxTokens,
      metadata = Map.empty,
      stop_sequences = settings.stop,
      temperature = temperature,
      top_p = topP,
      top_k = None,
      thinking = thinkingSettings,
      output_config = outputEffort.map(e => OutputConfig(effort = Some(e))),
      output_format = jsonSchema.map { schema =>
        OutputFormat.JsonSchemaFormat(schema)
      },
      speed = if (settings.anthropicFastSpeed) Some(Speed.fast) else None,
      mcp_servers = settings.anthropicMcpServers
    )
  }

  /**
   * The thinking of a reply (its thinking and redacted thinking blocks, in order) as a
   * [[ReasoningMessage]], to be passed back next round.
   */
  def toReasoningMessage(response: CreateMessageResponse): Option[ReasoningMessage] = {
    val blocks = response.content.blocks.collect {
      case ContentBlockBase(ContentBlock.ThinkingBlock(thinking, signature), _) =>
        ReasoningBlock(text = Some(thinking), signature = Some(signature))
      case ContentBlockBase(ContentBlock.RedactedThinkingBlock(data), _) =>
        ReasoningBlock(encrypted = Some(data))
    }
    if (blocks.nonEmpty)
      Some(ReasoningMessage(blocks))
    else
      None
  }

  def toOpenAI(response: CreateMessageResponse): ChatCompletionResponse = {
    // Extract thinking blocks and estimate token count
    val thinkingText = response.thinkingText
    val thinkingTokens = if (thinkingText.nonEmpty) {
      Some(estimateTokenCount(thinkingText))
    } else {
      None
    }

    ChatCompletionResponse(
      id = response.id,
      created = new ju.Date(),
      model = response.model,
      system_fingerprint = response.stop_reason,
      choices = Seq(
        ChatCompletionChoiceInfo(
          message = toOpenAIAssistantMessage(response.content),
          index = 0,
          finish_reason = response.stop_reason,
          logprobs = None,
          reasoning = toReasoningMessage(response)
        )
      ),
      usage = Some(toOpenAI(response.usage, thinkingTokens)),
      originalResponse = Some(response)
    )
  }

  @deprecated(
    "use toOpenAIChunks - it carries id/model/finish_reason/usage/tool calls, index 0",
    "1.3.0"
  )
  def toOpenAI(blockDelta: ContentBlockDelta): ChatCompletionChunkResponse =
    ChatCompletionChunkResponse(
      id = "",
      created = new ju.Date,
      model = "",
      system_fingerprint = None,
      choices = Seq(
        ChatCompletionChoiceChunkInfo(
          delta = ChunkMessageSpec(
            role = None,
            content = blockDelta.delta match {
              case DeltaBlock.DeltaText(text) => Some(text)
              case _                          => None
            }
          ),
          index = 0,
          finish_reason = None
        )
      ),
      usage = None
    )

  /**
   * Converts a raw Anthropic [[MessageStreamEvent]] stream into an OpenAI-shaped
   * [[ChatCompletionChunkResponse]] stream. Unlike the deprecated single-delta [[toOpenAI]],
   * every emitted chunk carries the message `id`/`model` (from `message_start`), uses OpenAI's
   * choice index (always 0, never Anthropic's content-block index), surfaces streamed tool
   * calls (`tool_use` block starts + `input_json_delta`s), and emits a final chunk with
   * `finish_reason`/`usage` on `message_delta`.
   */
  def toOpenAIChunks: AsyncPipe[MessageStreamEvent, ChatCompletionChunkResponse] =
    AsyncPipe.of[MessageStreamEvent].statefulMapConcat { () =>
      var id: String = ""
      var model: String = ""
      var startUsage: Option[UsageInfo] = None
      var toolIndexByBlock: Map[Int, Int] = Map.empty
      var toolCount: Int = 0
      val created: ju.Date = new ju.Date()

      def toolOrdinalFor(blockIndex: Int): Int =
        toolIndexByBlock.getOrElse(
          blockIndex, {
            val ordinal = toolCount
            toolIndexByBlock = toolIndexByBlock + (blockIndex -> ordinal)
            toolCount += 1
            ordinal
          }
        )

      def chunk(
        delta: ChunkMessageSpec,
        finishReason: Option[String] = None,
        usage: Option[OpenAIUsageInfo] = None
      ): ChatCompletionChunkResponse =
        ChatCompletionChunkResponse(
          id = id,
          created = created,
          model = model,
          system_fingerprint = None,
          choices = Seq(
            ChatCompletionChoiceChunkInfo(
              delta = delta,
              index = 0,
              finish_reason = finishReason
            )
          ),
          usage = usage
        )

      def toolCallChunk(
        toolCallSpec: ToolCallChunkSpec
      ): ChunkMessageSpec =
        ChunkMessageSpec(role = None, content = None, tool_calls = Some(Seq(toolCallSpec)))

      (event: MessageStreamEvent) =>
        event match {
          case MessageStreamEvent.MessageStart(message) =>
            id = message.id
            model = message.model
            startUsage = Some(message.usage)
            List(chunk(ChunkMessageSpec(role = Some(ChatRole.Assistant), content = Some(""))))

          case MessageStreamEvent.ContentBlockStart(
                index,
                "tool_use",
                Some(Content.ContentBlock.ToolUseBlock(toolId, name, _)),
                _
              ) =>
            val ordinal = toolOrdinalFor(index)
            List(
              chunk(
                toolCallChunk(
                  ToolCallChunkSpec(
                    index = ordinal,
                    id = Some(toolId),
                    `type` = Some("function"),
                    function =
                      Some(FunctionCallChunkSpec(name = Some(name), arguments = Some("")))
                  )
                )
              )
            )

          case MessageStreamEvent.ContentBlockStart(_, _, _, _) =>
            Nil

          case MessageStreamEvent.ContentBlockDeltaEvent(
                ContentBlockDelta(_, _, DeltaBlock.DeltaText(text))
              ) =>
            List(chunk(ChunkMessageSpec(role = None, content = Some(text))))

          // thinking -> `reasoning_content`, the field the OpenAI-compatible reasoning providers
          // stream it in (the typed stream derived from such chunks reads it as `Thinking`)
          case MessageStreamEvent.ContentBlockDeltaEvent(
                ContentBlockDelta(_, _, DeltaBlock.DeltaThinking(thinking))
              ) if thinking.nonEmpty =>
            List(
              chunk(
                ChunkMessageSpec(
                  role = None,
                  content = None,
                  reasoning_content = Some(thinking)
                )
              )
            )

          case MessageStreamEvent.ContentBlockDeltaEvent(
                ContentBlockDelta(_, blockIndex, DeltaBlock.DeltaInputJson(partialJson))
              ) =>
            val ordinal = toolOrdinalFor(blockIndex)
            List(
              chunk(
                toolCallChunk(
                  ToolCallChunkSpec(
                    index = ordinal,
                    function = Some(FunctionCallChunkSpec(arguments = Some(partialJson)))
                  )
                )
              )
            )

          case MessageStreamEvent.ContentBlockDeltaEvent(_) =>
            Nil

          case MessageStreamEvent.MessageDelta(stopReason, _, deltaUsage) =>
            val mergedUsage = deltaUsage.map(du => toOpenAI(mergeUsage(startUsage, du)))

            List(
              chunk(
                ChunkMessageSpec(role = None, content = None),
                finishReason = stopReason,
                usage = mergedUsage
              )
            )

          case MessageStreamEvent.ContentBlockStop(_) | MessageStreamEvent.MessageStop |
              MessageStreamEvent.Ping | MessageStreamEvent.UnknownEvent(_, _) =>
            Nil
        }
    }

  // message_delta usage is output-only; fold it into the message_start usage
  private def mergeUsage(
    start: Option[UsageInfo],
    du: MessageDeltaUsage
  ): UsageInfo =
    start match {
      case Some(su) =>
        su.copy(
          output_tokens = du.output_tokens,
          input_tokens = du.input_tokens.getOrElse(su.input_tokens),
          cache_creation_input_tokens =
            du.cache_creation_input_tokens.orElse(su.cache_creation_input_tokens),
          cache_read_input_tokens =
            du.cache_read_input_tokens.orElse(su.cache_read_input_tokens)
        )
      case None =>
        UsageInfo(
          input_tokens = du.input_tokens.getOrElse(0),
          output_tokens = du.output_tokens,
          cache_creation_input_tokens = du.cache_creation_input_tokens,
          cache_read_input_tokens = du.cache_read_input_tokens
        )
    }

  // ---------------------------------------------------------------------------------------
  // Typed streaming: MessageStreamEvent -> ChatChunk
  // ---------------------------------------------------------------------------------------

  private final class PendingStreamedToolCall(
    val ordinal: Int,
    val callId: String,
    val toolName: String,
    val serverSide: Boolean
  ) {
    val arguments = new StringBuilder
  }

  private def toChunkFinishReason(stopReason: String): ChatChunk.FinishReason =
    stopReason match {
      case "end_turn" | "stop_sequence" => ChatChunk.FinishReason.stop
      case "tool_use"                   => ChatChunk.FinishReason.tool_calls
      case "max_tokens"                 => ChatChunk.FinishReason.length
      case "refusal"                    => ChatChunk.FinishReason.content_filter
      case _                            => ChatChunk.FinishReason.unknown
    }

  private def toolResultChunk(
    block: ContentBlock,
    callId: String,
    toolName: String,
    text: Option[String],
    isError: Boolean
  ): ChatChunk =
    ChatChunk.ToolResult(
      callId,
      toolName,
      Json.toJson(block)(contentBlockFormat),
      text.filter(_.nonEmpty),
      isError
    )

  // server-side tool result blocks -> tool-layer ToolResult (+ the semantic-layer
  // WebSearchResult / CodeExecutionResult); Nil for every other block type
  private def toToolResultChunks(block: ContentBlock): List[ChatChunk] =
    block match {
      case b: ContentBlock.WebSearchToolResultBlock =>
        val (text, isError, items) = b.content match {
          case WebSearchToolResultContent.Success(results) =>
            (
              Some(results.map(r => s"${r.title} - ${r.url}").mkString("\n")),
              false,
              results.map(r => ChatChunk.WebSearchResultItem(Some(r.title), r.url))
            )
          case WebSearchToolResultContent.Error(code) => (Some(code.toString), true, Nil)
        }
        List(
          toolResultChunk(b, b.toolUseId, "web_search", text, isError),
          ChatChunk.WebSearchResult(
            b.toolUseId,
            items,
            Json.toJson(b: ContentBlock)(contentBlockFormat)
          )
        )

      case b: ContentBlock.WebFetchToolResultBlock =>
        val (text, isError) = b.content match {
          case WebFetchToolResultContent.Success(document, _, _) =>
            (if (document.source.`type` == "text") Some(document.source.data) else None, false)
          case WebFetchToolResultContent.Error(code) => (Some(code.toString), true)
        }
        List(toolResultChunk(b, b.toolUseId, "web_fetch", text, isError))

      case b: ContentBlock.CodeExecutionToolResultBlock =>
        val (text, isError) = b.content match {
          case CodeExecutionToolResultContent.Success(_, returnCode, stderr, stdout) =>
            (Some(Seq(stdout, stderr).filter(_.nonEmpty).mkString("\n")), returnCode != 0)
          case CodeExecutionToolResultContent.Error(code) => (Some(code.toString), true)
        }
        List(
          toolResultChunk(b, b.toolUseId, "code_execution", text, isError),
          ChatChunk.CodeExecutionResult(
            b.toolUseId,
            text.filter(_.nonEmpty),
            isError,
            Json.toJson(b: ContentBlock)(contentBlockFormat)
          )
        )

      case b: ContentBlock.BashCodeExecutionToolResultBlock =>
        val (text, isError) = b.content match {
          case BashCodeExecutionToolResultContent.Success(_, returnCode, stderr, stdout) =>
            (Some(Seq(stdout, stderr).filter(_.nonEmpty).mkString("\n")), returnCode != 0)
          case BashCodeExecutionToolResultContent.Error(code) => (Some(code.toString), true)
        }
        List(
          toolResultChunk(b, b.toolUseId, "bash_code_execution", text, isError),
          ChatChunk.CodeExecutionResult(
            b.toolUseId,
            text.filter(_.nonEmpty),
            isError,
            Json.toJson(b: ContentBlock)(contentBlockFormat)
          )
        )

      case b: ContentBlock.TextEditorCodeExecutionToolResultBlock =>
        val (text, isError) = b.content match {
          case TextEditorCodeExecutionToolResultContent.Error(code, message) =>
            (message.orElse(Some(code.toString)), true)
          case v: TextEditorCodeExecutionToolResultContent.ViewResult =>
            (Some(v.content), false)
          case _ => (None, false)
        }
        List(toolResultChunk(b, b.toolUseId, "text_editor_code_execution", text, isError))

      case b: ContentBlock.McpToolResultBlock =>
        val text = b.content match {
          case McpToolResultString(value)     => Some(value)
          case McpToolResultStructured(items) => Some(items.map(_.text).mkString("\n"))
        }
        List(toolResultChunk(b, b.toolUseId, "mcp", text, b.isError))

      case _ => Nil
    }

  // the semantic-layer chunk of a completed server-side call, derived from its input JSON
  private def toSemanticToolCallChunk(
    toolName: String,
    callId: String,
    arguments: String
  ): List[ChatChunk] = {
    val input = scala.util.Try(Json.parse(arguments)).getOrElse(JsNull)
    toolName match {
      case "web_search" =>
        List(ChatChunk.WebSearch(callId, (input \ "query").asOpt[String].toSeq))
      case "code_execution" =>
        (input \ "code")
          .asOpt[String]
          .toList
          .map(code => ChatChunk.CodeExecution(callId, Some("python"), code))
      case "bash_code_execution" =>
        (input \ "command")
          .asOpt[String]
          .toList
          .map(command => ChatChunk.CodeExecution(callId, Some("bash"), command))
      case _ => Nil
    }
  }

  /**
   * Converts a raw Anthropic [[MessageStreamEvent]] stream into provider-neutral typed
   * [[ChatChunk]]s: text / thinking / signature deltas, tool calls (client `tool_use` and
   * server-side `server_tool_use` / `mcp_tool_use`, with `input_json_delta` fragments and the
   * assembled call at `content_block_stop`), server-side tool results, citations, the stop
   * reason and merged usage. Unmodeled events / blocks pass through as [[ChatChunk.Other]].
   */
  def toChatChunks: AsyncPipe[MessageStreamEvent, ChatChunk] =
    AsyncPipe.of[MessageStreamEvent].statefulMapConcat { () =>
      val mapper = new StreamedChunkMapper()
      (event: MessageStreamEvent) => mapper(event)
    }

  /**
   * The stateful event-to-chunk mapping behind [[toChatChunks]], one instance per streamed
   * message. Besides emitting the chunks it rebuilds the assistant turn's content blocks from
   * the events ([[contentBlocks]]) and records the stop reason and merged usage, which is what
   * a `pause_turn` continuation has to send back (see `OpenAIAnthropicChatCompletionService`).
   *
   * @param initialToolCount
   *   ordinal of the first tool call - a continuation round keeps counting where the previous
   *   round stopped, so ordinals stay unique across the whole turn
   */
  private[impl] final class StreamedChunkMapper(initialToolCount: Int = 0)
      extends (MessageStreamEvent => List[ChatChunk]) {

    private var startUsage: Option[UsageInfo] = None
    private var toolCount: Int = initialToolCount
    private val pendingByBlock = mutable.LinkedHashMap.empty[Int, PendingStreamedToolCall]

    // the assistant content, block by block, for echoing the turn back
    private val openBlocks = mutable.LinkedHashMap.empty[Int, StreamedBlockBuilder]
    private val closedBlocks = mutable.ListBuffer.empty[ContentBlockBase]
    private var _stopReason: Option[String] = None
    private var _usage: Option[UsageInfo] = None

    /** Content blocks of the message so far, in order (blocks still open are not included). */
    def contentBlocks: Seq[ContentBlockBase] = closedBlocks.toList

    /** The `message_delta` stop reason, once it arrived. */
    def stopReason: Option[String] = _stopReason

    /**
     * `message_start` usage merged with the `message_delta` usage, once the latter arrived.
     */
    def usage: Option[UsageInfo] = _usage

    /** Ordinal the next tool call would get. */
    def nextToolOrdinal: Int = toolCount

    private def startToolCall(
      blockIndex: Int,
      callId: String,
      toolName: String,
      serverSide: Boolean,
      input: JsObject
    ): List[ChatChunk] = {
      val pending = new PendingStreamedToolCall(toolCount, callId, toolName, serverSide)
      toolCount += 1
      if (input.fields.nonEmpty) pending.arguments.append(input.toString)
      pendingByBlock.put(blockIndex, pending)
      List(ChatChunk.ToolCallStart(pending.ordinal, callId, toolName, serverSide))
    }

    private def completeToolCall(pending: PendingStreamedToolCall): List[ChatChunk] = {
      val arguments = if (pending.arguments.isEmpty) "{}" else pending.arguments.toString
      ChatChunk.ToolCall(
        pending.ordinal,
        pending.callId,
        pending.toolName,
        arguments,
        pending.serverSide
      ) :: (if (pending.serverSide)
              toSemanticToolCallChunk(pending.toolName, pending.callId, arguments)
            else Nil)
    }

    private def openBlock(
      index: Int,
      builder: StreamedBlockBuilder
    ): Unit =
      openBlocks.put(index, builder)

    private def closeBlock(index: Int): Unit =
      openBlocks.remove(index).flatMap(_.result()).foreach(closedBlocks += _)

    private def closeAllBlocks(): Unit = {
      openBlocks.keys.toList.foreach(closeBlock)
      openBlocks.clear()
    }

    def apply(event: MessageStreamEvent): List[ChatChunk] =
      event match {
        case MessageStreamEvent.MessageStart(message) =>
          startUsage = Some(message.usage)
          List(ChatChunk.Start(message.id, message.model))

        case MessageStreamEvent.ContentBlockStart(
              index,
              _,
              Some(block @ ToolUseBlock(id, name, input)),
              _
            ) =>
          openBlock(index, new StreamedBlockBuilder.ToolUse(block, input))
          startToolCall(index, id, name, serverSide = false, input)

        case MessageStreamEvent.ContentBlockStart(
              index,
              _,
              Some(block @ ContentBlock.ServerToolUseBlock(id, name, input)),
              _
            ) =>
          openBlock(index, new StreamedBlockBuilder.ToolUse(block, input))
          startToolCall(index, id, name.toString, serverSide = true, input)

        case MessageStreamEvent.ContentBlockStart(
              index,
              _,
              Some(block @ ContentBlock.McpToolUseBlock(id, name, _, input)),
              _
            ) =>
          openBlock(index, new StreamedBlockBuilder.ToolUse(block, input))
          startToolCall(index, id, name, serverSide = true, input)

        case MessageStreamEvent.ContentBlockStart(index, _, Some(TextBlock(text, _)), _) =>
          openBlock(index, new StreamedBlockBuilder.Text(text))
          if (text.nonEmpty) List(ChatChunk.Text(text)) else Nil

        // the API starts a thinking block as `{"thinking": "", "signature": ""}`: its text and
        // signature follow as deltas (taking the start as the whole block lost the signature)
        case MessageStreamEvent.ContentBlockStart(
              index,
              _,
              Some(ContentBlock.ThinkingBlock(thinking, signature)),
              _
            ) =>
          openBlock(index, new StreamedBlockBuilder.Thinking(thinking, signature))
          if (thinking.nonEmpty) List(ChatChunk.Thinking(thinking)) else Nil

        case MessageStreamEvent.ContentBlockStart(
              index,
              _,
              Some(block @ ContentBlock.RedactedThinkingBlock(data)),
              _
            ) =>
          openBlock(index, new StreamedBlockBuilder.Complete(block))
          List(ChatChunk.RedactedThinking(data))

        case MessageStreamEvent.ContentBlockStart(index, blockType, Some(block), raw) =>
          openBlock(index, new StreamedBlockBuilder.Complete(block))
          toToolResultChunks(block) match {
            case Nil if blockType == "thinking" => Nil
            case Nil    => List(ChatChunk.Other(blockType, raw.getOrElse(JsNull)))
            case chunks => chunks
          }

        // text / thinking block starts carry no content yet - the deltas follow
        case MessageStreamEvent.ContentBlockStart(index, "text", None, _) =>
          openBlock(index, new StreamedBlockBuilder.Text(""))
          Nil

        case MessageStreamEvent.ContentBlockStart(index, "thinking", None, _) =>
          openBlock(index, new StreamedBlockBuilder.Thinking)
          Nil

        case MessageStreamEvent.ContentBlockStart(_, blockType, None, raw) =>
          List(ChatChunk.Other(blockType, raw.getOrElse(JsNull)))

        case MessageStreamEvent.ContentBlockDeltaEvent(
              ContentBlockDelta(_, index, DeltaBlock.DeltaText(text))
            ) =>
          openBlocks.get(index).foreach(_.append(DeltaBlock.DeltaText(text)))
          List(ChatChunk.Text(text))

        case MessageStreamEvent.ContentBlockDeltaEvent(
              ContentBlockDelta(_, index, DeltaBlock.DeltaThinking(thinking))
            ) =>
          openBlocks.get(index).foreach(_.append(DeltaBlock.DeltaThinking(thinking)))
          List(ChatChunk.Thinking(thinking))

        case MessageStreamEvent.ContentBlockDeltaEvent(
              ContentBlockDelta(_, index, DeltaBlock.DeltaSignature(signature))
            ) =>
          openBlocks.get(index).foreach(_.append(DeltaBlock.DeltaSignature(signature)))
          List(ChatChunk.ThinkingSignature(signature))

        case MessageStreamEvent.ContentBlockDeltaEvent(
              ContentBlockDelta(_, blockIndex, DeltaBlock.DeltaInputJson(partialJson))
            ) =>
          openBlocks.get(blockIndex).foreach(_.append(DeltaBlock.DeltaInputJson(partialJson)))
          pendingByBlock.get(blockIndex) match {
            case Some(pending) =>
              pending.arguments.append(partialJson)
              List(ChatChunk.ToolCallDelta(pending.ordinal, partialJson))
            case None =>
              List(
                ChatChunk.Other("input_json_delta", Json.obj("partial_json" -> partialJson))
              )
          }

        case MessageStreamEvent.ContentBlockDeltaEvent(
              ContentBlockDelta(_, _, DeltaBlock.DeltaCitations(citation))
            ) =>
          List(
            ChatChunk.Citation(
              citedText = (citation \ "cited_text").asOpt[String],
              url = (citation \ "url").asOpt[String],
              title = (citation \ "title")
                .asOpt[String]
                .orElse((citation \ "document_title").asOpt[String]),
              raw = citation
            )
          )

        case MessageStreamEvent.ContentBlockDeltaEvent(
              ContentBlockDelta(_, _, DeltaBlock.DeltaUnknown(deltaType, raw))
            ) =>
          List(ChatChunk.Other(deltaType, raw))

        case MessageStreamEvent.ContentBlockStop(index) =>
          closeBlock(index)
          pendingByBlock.remove(index).toList.flatMap(completeToolCall)

        case MessageStreamEvent.MessageDelta(stopReason, _, deltaUsage) =>
          closeAllBlocks()
          _stopReason = stopReason
          _usage = deltaUsage.map(du => mergeUsage(startUsage, du)).orElse(startUsage)

          val stillPending =
            pendingByBlock.values.toList.sortBy(_.ordinal).flatMap(completeToolCall)
          pendingByBlock.clear()
          stillPending ++
            stopReason.map(r => ChatChunk.Finish(toChunkFinishReason(r), Some(r))).toList ++
            deltaUsage.map(du => ChatChunk.Usage(toOpenAI(mergeUsage(startUsage, du)))).toList

        case MessageStreamEvent.MessageStop | MessageStreamEvent.Ping =>
          Nil

        case MessageStreamEvent.UnknownEvent(eventType, raw) =>
          List(ChatChunk.Other(eventType, raw))
      }
  }

  /** Rebuilds one content block of a streamed assistant message from its start + deltas. */
  private sealed trait StreamedBlockBuilder {
    def append(delta: DeltaBlock): Unit = ()
    def result(): Option[ContentBlockBase]
  }

  private object StreamedBlockBuilder {

    final class Text(initial: String) extends StreamedBlockBuilder {
      private val text = new StringBuilder(initial)

      override def append(delta: DeltaBlock): Unit =
        delta match {
          case DeltaBlock.DeltaText(t) => text.append(t); ()
          case _                       => ()
        }

      def result(): Option[ContentBlockBase] = Some(ContentBlockBase(TextBlock(text.toString)))
    }

    final class Thinking(
      initialThinking: String = "",
      initialSignature: String = ""
    ) extends StreamedBlockBuilder {
      private val thinking = new StringBuilder(initialThinking)
      private val signature = new StringBuilder(initialSignature)

      override def append(delta: DeltaBlock): Unit =
        delta match {
          case DeltaBlock.DeltaThinking(t)  => thinking.append(t); ()
          case DeltaBlock.DeltaSignature(s) => signature.append(s); ()
          case _                            => ()
        }

      // a thinking block is only replayable with its signature
      def result(): Option[ContentBlockBase] =
        if (signature.isEmpty) None
        else
          Some(
            ContentBlockBase(
              ContentBlock.ThinkingBlock(thinking.toString, signature.toString)
            )
          )
    }

    /**
     * `tool_use` / `server_tool_use` / `mcp_tool_use`: the input arrives as JSON fragments.
     */
    final class ToolUse(
      block: ContentBlock,
      initialInput: JsObject
    ) extends StreamedBlockBuilder {
      private val partialJson = new StringBuilder

      override def append(delta: DeltaBlock): Unit =
        delta match {
          case DeltaBlock.DeltaInputJson(json) => partialJson.append(json); ()
          case _                               => ()
        }

      def result(): Option[ContentBlockBase] = {
        val input =
          if (partialJson.isEmpty) initialInput
          else
            scala.util
              .Try(Json.parse(partialJson.toString).as[JsObject])
              .getOrElse(initialInput)

        val withInput = block match {
          case b: ToolUseBlock                    => b.copy(input = input)
          case b: ContentBlock.ServerToolUseBlock => b.copy(input = input)
          case b: ContentBlock.McpToolUseBlock    => b.copy(input = input)
          case other                              => other
        }
        Some(ContentBlockBase(withInput))
      }
    }

    /** A block that arrived whole in `content_block_start` (results, redacted thinking). */
    final class Complete(block: ContentBlock) extends StreamedBlockBuilder {
      def result(): Option[ContentBlockBase] = Some(ContentBlockBase(block))
    }
  }

  def toOpenAIAssistantMessage(
    content: ContentBlocks,
    lastTextBlockOnly: Boolean = true
  ): OpenAIAssistantMessage = {
    val textContents = content.blocks.collect { case ContentBlockBase(TextBlock(text, _), _) =>
      text
    }

    // Tool-only / thinking-only responses are legal (e.g. stop_reason "tool_use" or
    // "max_tokens") - the assistant text is simply empty in that case. The actual reason is
    // carried on the enclosing response's `finish_reason`, not here.
    val singleTextContent =
      if (textContents.isEmpty) ""
      else if (lastTextBlockOnly) textContents.last
      else concatenateMessages(textContents)

    OpenAIAssistantMessage(singleTextContent, name = None)
  }

  private def concatenateMessages(messageContent: Seq[String]): String =
    messageContent.mkString("\n")

  def toOpenAI(
    usageInfo: UsageInfo,
    thinkingTokens: Option[Int] = None
  ): OpenAIUsageInfo = {
    val promptTokens =
      usageInfo.input_tokens +
        usageInfo.cache_creation_input_tokens.getOrElse(0) +
        usageInfo.cache_read_input_tokens.getOrElse(0)

    OpenAIUsageInfo(
      prompt_tokens = promptTokens,
      completion_tokens = Some(usageInfo.output_tokens),
      total_tokens = promptTokens + usageInfo.output_tokens,
      prompt_tokens_details = Some(
        PromptTokensDetails(
          cached_tokens = usageInfo.cache_read_input_tokens.getOrElse(0),
          audio_tokens = None
        )
      ),
      completion_tokens_details = thinkingTokens.map { tokens =>
        CompletionTokenDetails(
          reasoning_tokens = Some(tokens),
          accepted_prediction_tokens = None,
          rejected_prediction_tokens = None
        )
      }
    )
  }

  /**
   * Estimates the number of tokens in a given text using a simple heuristic. This is an
   * approximation: tokens ≈ characters / 4 (average for English text) For more accurate
   * counting, a proper tokenizer should be used.
   */
  // TODO
  private def estimateTokenCount(text: String): Int = {
    math.max(1, text.length / 4)
  }

  /**
   * Pure mapping of an Anthropic exception to its OpenAI-adapter equivalent. Any throwable not
   * recognized as an Anthropic-specific type is passed through unchanged (identity fallback),
   * so this is total - safe to use directly with `AsyncStream.mapError`.
   */
  def toOpenAIException: PartialFunction[Throwable, Throwable] = {
    case e: AnthropicScalaTokenCountExceededException =>
      new OpenAIScalaTokenCountExceededException(e.getMessage, e)
    case e: AnthropicScalaUnauthorizedException =>
      new OpenAIScalaUnauthorizedException(e.getMessage, e)
    case e: AnthropicScalaRateLimitException =>
      new OpenAIScalaRateLimitException(e.getMessage, e)
    case e: AnthropicScalaServerErrorException =>
      new OpenAIScalaServerErrorException(e.getMessage, e)
    case e: AnthropicScalaEngineOverloadedException =>
      new OpenAIScalaEngineOverloadedException(e.getMessage, e)
    case e: AnthropicScalaClientTimeoutException =>
      new OpenAIScalaClientTimeoutException(e.getMessage, e)
    case e: AnthropicScalaClientUnknownHostException =>
      new OpenAIScalaClientUnknownHostException(e.getMessage, e)
    case e: AnthropicScalaNotFoundException =>
      new OpenAIScalaClientException(e.getMessage, e)
    case e: AnthropicScalaClientException =>
      new OpenAIScalaClientException(e.getMessage, e)
    case e =>
      e
  }

  /**
   * Repackages Anthropic exceptions as OpenAI exceptions for consistent error handling in
   * adapter services.
   */
  def repackAsOpenAIException[T]: PartialFunction[Throwable, Future[T]] = {
    case e if toOpenAIException.isDefinedAt(e) =>
      Future.failed(toOpenAIException(e))
  }

  def toTracedBlocks(response: CreateMessageResponse): Seq[TracedBlock] =
    response.blockContents.map { blockContent =>
      import Content.ContentBlock._

      def truncate(
        s: String,
        maxLen: Int = 50
      ): String =
        if (s.length <= maxLen) s else s.take(maxLen) + "..."

      val (content, trace) = blockContent match {
        case TextBlock(text, citations) =>
          val citationInfo = if (citations.nonEmpty) s" [${citations.size} citations]" else ""
          (Some(text), truncate(text) + citationInfo)
        case ThinkingBlock(thinking, _) =>
          (Some(thinking), truncate(thinking))
        case RedactedThinkingBlock(data) =>
          (Some(data), "[redacted]")
        case ToolUseBlock(id, name, input) =>
          (Some(input.toString), s"$name (id: $id)")
        case ServerToolUseBlock(id, name, input) =>
          (Some(input.toString), s"$name (id: $id)")
        case WebSearchToolResultBlock(content, toolUseId) =>
          (Some(content.toString), s"toolUseId: $toolUseId")
        case WebFetchToolResultBlock(content, toolUseId) =>
          (Some(content.toString), s"toolUseId: $toolUseId")
        case McpToolUseBlock(id, name, serverName, input) =>
          (Some(input.toString), s"$name @ $serverName (id: $id)")
        case McpToolResultBlock(content, isError, toolUseId) =>
          (Some(content.toString), s"toolUseId: $toolUseId${if (isError) " [error]" else ""}")
        case ContainerUploadBlock(fileId) =>
          (None, s"fileId: $fileId")
        case CodeExecutionToolResultBlock(content, toolUseId) =>
          (Some(content.toString), s"toolUseId: $toolUseId")
        case BashCodeExecutionToolResultBlock(content, toolUseId) =>
          (Some(content.toString), s"toolUseId: $toolUseId")
        case TextEditorCodeExecutionToolResultBlock(content, toolUseId) =>
          (Some(content.toString), s"toolUseId: $toolUseId")
        case MediaBlock(_, _, mediaType, data, title, _, _) =>
          (Some(data), s"$mediaType${title.map(t => s" ($t)").getOrElse("")}")
        case TextsContentBlock(texts, title, _, _) =>
          (Some(texts.mkString("\n")), title.getOrElse(s"${texts.size} text(s)"))
        case FileDocumentContentBlock(fileId, title, _, _) =>
          (None, title.getOrElse(s"fileId: $fileId"))
      }

      TracedBlock(blockContent.`type`.toString, text = content, summary = trace, blockContent)
    }
}
