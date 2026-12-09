package io.cequence.openaiscala.service.impl

import io.cequence.openaiscala.domain.Models

import io.cequence.openaiscala.JsonFormats._
import io.cequence.openaiscala.OpenAIScalaClientException
import io.cequence.openaiscala.domain.{
  AssistantTool,
  BaseMessage,
  ChatCompletionTool,
  ChatRole,
  JsonSchema,
  ReasoningBlock,
  ReasoningMessage
}
import io.cequence.openaiscala.domain.response._
import io.cequence.openaiscala.domain.settings._
import io.cequence.openaiscala.domain.settings.ToolApprovalSettingsOps._
import io.cequence.openaiscala.service.adapter.{
  ChatCompletionSettingsConversions,
  MessageConversions
}
import io.cequence.openaiscala.service.{
  OpenAIChatCompletionExtra,
  OpenAIChatCompletionService,
  ProducedReasoning
}
import io.cequence.wsclient.JsonUtil
import io.cequence.wsclient.ResponseImplicits._
import io.cequence.wsclient.stream.AsyncCall
import org.slf4j.LoggerFactory
import play.api.libs.json.{JsArray, JsObject, JsString, JsValue, Json}

import scala.concurrent.Future

/**
 * Private impl. of [[OpenAIChatCompletionService]].
 *
 * @since March
 *   2024
 */
private[service] trait OpenAIChatCompletionServiceImpl
    extends OpenAIChatCompletionService
    with OpenAIServiceWSBase
    with ChatCompletionBodyMaker {

  // the calls go to the engine's own calls - native on zio-http. Safe: no OpenAI service (this
  // private trait is in all of them, the full one with its Responses calls) overrides an
  // `execXRich` the calls would bypass
  override protected def nativeCalls: Boolean = true

  override def createChatCompletion(
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings
  ): Future[ChatCompletionResponse] =
    createChatCompletionCall(messages, settings).toFuture

  // native: the engine's own call (on the zio-http engine its effect); the request is built
  // per run
  override def createChatCompletionCall(
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatCompletionResponse] =
    AsyncCall.defer {
      if (ChatCompletionSettingsConversions.chatRequiresResponsesAPI(settings))
        // a run paused for approval, Responses-native tools, a reasoning mode, reasoning
        // summaries and the Ultrafast tier live on the Responses API
        responsesBackedChatCompletion match {
          case Some(service) =>
            service.createChatCompletionCall(messages, settings)

          case None if settings.toolApprovalDecisions.nonEmpty =>
            unsupportedToolApprovalDecisions(settings)

          case None =>
            // refused, never dropped; a chat-only service leaves the tier to the API (another
            // OpenAI-compatible provider may serve it) and ignores the summary flag
            unsupportedResponsesSettings(settings)
              .map(e => AsyncCall.failed[ChatCompletionResponse](e))
              .getOrElse(createChatCompletionAux(messages, settings))
        }
      else
        createChatCompletionAux(messages, settings)
    }

  private def createChatCompletionAux(
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatCompletionResponse] =
    execPOSTCall(
      EndPoint.chat_completions,
      bodyParams =
        createBodyParamsForChatCompletion(messages.toList, settings, stream = false).toList
    ).map { json =>
      val response = json.asSafeJson[ChatCompletionResponse]
      response.choices.foreach(choice =>
        producedChatReasoning.foreach(_.remember(choice.reasoning))
      )
      response
    }

  // Responses-native tools / a reasoning mode on a chat-only service
  private def unsupportedResponsesSettings(
    settings: CreateChatCompletionSettings
  ): Option[OpenAIScalaClientException] =
    ResponsesChatCompletionSettingsOps.unsupportedResponsesSettings(
      settings,
      "A chat-only OpenAI service (chat completions API)"
    )

  private def unsupportedToolApprovalDecisions[T](
    settings: CreateChatCompletionSettings
  ): AsyncCall[T] =
    AsyncCall.failed(
      ToolApprovalSettingsOps
        .unsupportedDecisions(settings, "A chat-only OpenAI service (chat completions API)")
        .getOrElse(new OpenAIScalaClientException("No tool approval decisions."))
    )

  private val logger = LoggerFactory.getLogger(getClass)

  // the reasoning texts this site (provider account) returned - shared with its streamed
  // implementation; see ChatCompletionBodyMaker.withCarriedReasoning
  override protected lazy val producedChatReasoning: Option[ProducedReasoning] =
    Some(ProducedReasoning.forSite(site))

  override protected lazy val optionalToolFields: Boolean =
    ChatCompletionBodyMaker.optionalToolFieldHost(site.coreUrl)

  /**
   * The Responses-backed chat completion of this service, when it also serves the Responses
   * API (the full `OpenAIService` overrides this): completions the chat completions API cannot
   * carry are routed through it - GPT-6 Astra / 6.1 function tools, the provider-neutral
   * MCPServerTool / SkillTool and the Responses-only settings of
   * `ChatCompletionSettingsConversions.chatRequiresResponsesAPI`. `None` (the default) makes
   * such calls fail fast instead, except the Ultrafast tier, which is left to the API.
   */
  protected def responsesBackedChatCompletion: Option[OpenAIChatCompletionService] = None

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
    responseToolChoice: Option[String] = None,
    settings: CreateChatCompletionSettings = DefaultSettings.CreateChatToolCompletion
  ): AsyncCall[ChatToolCompletionResponse] =
    AsyncCall.defer {
      if (
        tools.nonEmpty && ChatCompletionSettingsConversions.chatToolsUnsupported(
          settings.model
        )
      )
        AsyncCall.failed(
          new OpenAIScalaClientException(
            ChatCompletionBodyMaker.toolsUnsupportedMessage(settings.model)
          )
        )
      else if (ChatCompletionSettingsConversions.chatToolsPreferResponsesAPI(settings, tools))
        responsesBackedChatCompletion match {
          case Some(service) =>
            logger.debug(
              s"Routing createChatToolCompletion (${settings.model}) through the Responses API - the chat completions API cannot serve it (with reasoning)."
            )
            service.createChatToolCompletionCall(messages, tools, responseToolChoice, settings)

          case None if settings.toolApprovalDecisions.nonEmpty =>
            unsupportedToolApprovalDecisions(settings)

          case None if unsupportedResponsesSettings(settings).isDefined =>
            AsyncCall.failed(unsupportedResponsesSettings(settings).get)

          // chat-only service: GPT-5.6 / GPT-6 Sol/Luna still work there with reasoning 'none'
          case None if !chatToolsRequireResponsesAPI(settings.model, tools) =>
            createChatToolCompletionAux(
              messages,
              tools,
              responseToolChoice,
              settingsForChatToolCompletion(settings)
            )

          case None =>
            AsyncCall.failed(
              new OpenAIScalaClientException(
                ChatCompletionBodyMaker.responsesOnlyToolsMessage(settings.model, tools) +
                  " Use the full OpenAIService (OpenAIServiceFactory), which routes such tool completions through the Responses API automatically, " +
                  "or wrap a Responses-capable service in OpenAIResponsesChatCompletionService."
              )
            )
        }
      else
        createChatToolCompletionAux(
          messages,
          tools,
          responseToolChoice,
          settingsForChatToolCompletion(settings)
        )
    }

  private def createChatToolCompletionAux(
    messages: Seq[BaseMessage],
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String],
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatToolCompletionResponse] = {
    val coreParams =
      createBodyParamsForChatCompletion(messages, settings, stream = false)

    execPOSTCall(
      EndPoint.chat_completions,
      bodyParams = coreParams ++ createToolBodyParams(
        tools,
        responseToolChoice,
        ToolChoiceSettingsOps.ToolChoiceSettingsExt(settings).toolChoiceMode
      )
    ).map { json =>
      val response = json.asSafeJson[ChatToolCompletionResponse]
      response.choices.foreach(choice =>
        producedChatReasoning.foreach(_.remember(choice.reasoning))
      )
      response
    }
  }

}

trait ChatCompletionBodyMaker {

  /**
   * The reasoning this service's site (provider account) returned - the only reasoning a
   * request passes back. None (the default): no carried reasoning is sent.
   */
  protected def producedChatReasoning: Option[ProducedReasoning] = None

  /**
   * Whether a non-strict function tool's nullable fields go out as optional ones
   * (`JsonSchema.optionalFields`) - for the hosts that mishandle a nullable union in tool
   * parameters, see [[ChatCompletionBodyMaker.optionalToolFieldHost]]. False by default.
   */
  protected def optionalToolFields: Boolean = false

  // GPT-5.x / GPT-6.x are dispatched on the parsed minor version
  // (ChatCompletionSettingsConversions.gpt5Minor / gpt6Minor)

  // Function tools on the chat completions API - see ChatCompletionSettingsConversions.gpt5_5ChatTools
  // & gpt5_6ChatTools. GPT-6 Astra and GPT-6.1 Sol don't support them at all (Responses API only).
  protected def chatToolsRequireResponsesAPI(model: String): Boolean =
    ChatCompletionSettingsConversions.chatToolsRequireResponsesAPI(model)

  protected def chatToolsRequireResponsesAPI(
    model: String,
    tools: Seq[ChatCompletionTool]
  ): Boolean =
    ChatCompletionSettingsConversions.chatToolsRequireResponsesAPI(model, tools)

  protected def settingsForChatToolCompletion(
    settings: CreateChatCompletionSettings
  ): CreateChatCompletionSettings = {
    // the bare id, so the rules also apply to Bedrock's `openai.` / `us.openai.` ids
    val model = ChatCompletionSettingsConversions.canonicalOpenAIModel(settings.model)

    val gpt5Minor = ChatCompletionSettingsConversions.gpt5Minor(model)

    // GPT-6 Astra / 6.1 never get here (routed to the Responses API); GPT-6 Sol/Luna follow
    // GPT-5.6
    if (
      gpt5Minor.exists(_ >= 6) || ChatCompletionSettingsConversions.gpt6Minor(model).isDefined
    )
      ChatCompletionSettingsConversions.gpt5_6ChatTools(settings)
    else if (ChatCompletionSettingsConversions.chatToolsRejectExplicitReasoning(model))
      // GPT-5.4 / 5.5: an explicit effort (other than 'none') is rejected with tools
      ChatCompletionSettingsConversions.gpt5_5ChatTools(settings)
    else
      settings
  }

  // `tools` / `tool_choice` body params shared by the sync and streamed tool completions
  protected def createToolBodyParams(
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String],
    toolChoiceMode: Option[ToolChoiceMode] = None
  ): Seq[(Param, Option[JsValue])] = {
    val toolJsons: Seq[Map[String, Object]] = tools.map {
      case tool: AssistantTool.FunctionTool =>
        // strict: OpenAI / Cerebras / Meta 400 an open object, so every object is closed;
        // non-strict: as given, but the nullable fields as optional ones for the hosts that
        // mishandle a nullable union in tool parameters (ChatCompletionBodyMaker.optionalToolFieldHost)
        val parameters =
          if (tool.strict.contains(true))
            OpenAIChatCompletionExtra.toStrictSchema(tool.parameters)
          else if (optionalToolFields)
            JsonSchema.optionalFields(tool.parameters)
          else
            tool.parameters

        Map(
          "type" -> "function",
          "function" -> Json.toJson(tool.copy(parameters = parameters))
        )
      case other =>
        // MCPServerTool / SkillTool: Responses API only - never silently dropped
        throw new OpenAIScalaClientException(
          ChatCompletionBodyMaker.responsesOnlyToolsMessage("this", Seq(other))
        )
    }

    JsonUtil.jsonBodyParams(
      Param.tools -> Some(toolJsons),
      // a forced function wins over a mode (ToolChoiceSettingsOps)
      Param.tool_choice -> responseToolChoice
        .map(name =>
          Map(
            "type" -> "function",
            "function" -> Map("name" -> name)
          ): Any
        )
        .orElse(toolChoiceMode.map {
          case ToolChoiceMode.Required => "required"
          case ToolChoiceMode.Disabled => "none"
        })
    )
  }

  // asks for the trailing usage-only chunk on streamed chat completions, unless the caller
  // already controls `stream_options` through extra_params
  protected def createStreamOptionsParams(
    settings: CreateChatCompletionSettings
  ): Seq[(Param, Option[JsValue])] =
    if (settings.extra_params.contains("stream_options")) Nil
    else JsonUtil.jsonBodyParams(Param.stream_options -> Some(Map("include_usage" -> true)))
  protected def createBodyParamsForChatCompletion(
    messagesAux: Seq[BaseMessage],
    settings: CreateChatCompletionSettings,
    stream: Boolean
  ): Seq[(Param, Option[JsValue])] = {
    assert(messagesAux.nonEmpty, "At least one message expected.")
    // never dropped silently: the entry points route or refuse them before this point
    ResponsesChatCompletionSettingsOps
      .unsupportedResponsesSettings(settings, "The chat completions API")
      .foreach(throw _)

    // carried reasoning goes back on the assistant message that follows it, in the field it
    // came in - only the reasoning texts this service's site returned (see
    // producedChatReasoning); anything else (another provider's, a Responses item, Anthropic
    // thinking) is left out
    val messages =
      ChatCompletionBodyMaker.withCarriedReasoning(messagesAux, producedChatReasoning)

    val messageJsons =
      if (ChatCompletionSettingsConversions.isO1PreviewOrMini(settings.model))
        // the retired o1-preview / o1-mini took no system messages (nor reasoning back)
        MessageConversions
          .systemToUserMessages(messages.map(_._1))
          .map(Json.toJson(_)(messageWrites))
      else
        messages.map { case (message, reasoning) =>
          ChatCompletionBodyMaker.withReasoning(
            Json.toJson(message)(messageWrites).as[JsObject],
            reasoning
          )
        }

    // the bare id, so the rules also apply to Bedrock's `openai.` / `us.openai.` ids; the
    // request itself still carries settings.model untouched
    val model = ChatCompletionSettingsConversions.canonicalOpenAIModel(settings.model)

    val settingsFinal = {
      import ChatCompletionSettingsConversions._

      if (isO1PreviewOrMini(model))
        o1Preview(settings)
      else if (isOSeries(model))
        o(settings)
      else if (model == Models.openai.chat_latest)
        chatLatest(settings)
      else if (isGpt6ReasoningAlwaysOn(model)) // Astra, 6.1+ Sol
        gpt6SingleChoice(model)(gpt6(settings))
      else if (gpt6Minor(model).isDefined) // Sol / Luna, 6.1 Terra
        gpt6SingleChoice(model)(gpt6SolLuna(settings))
      else if (isGpt5SearchApi(model))
        gpt5SearchApi(settings)
      else if (isMistralLarge4(model))
        mistralLarge4(settings)
      else if (isMistralSwitchReasoning(model))
        mistralSwitchReasoning(settings)
      else if (isMistralGlm(model))
        mistralGlm(settings)
      else if (isMistralDeepSeek(model))
        mistralDeepSeek(settings)
      else if (isMuseSparkOpen(model))
        museSparkOpen(model)(settings)
      else if (isMuseReasoning(model))
        muse(settings)
      else if (isAmazonErgo(model))
        amazonErgo(settings)
      else if (isSubQSavant(model))
        subqSavant(settings)
      else if (model == Models.minimax.minimax_m4)
        miniMaxM4(settings)
      else if (isMiniMaxFlash(model))
        miniMaxFlash(settings)
      else if (isMiniMaxM3(model))
        miniMaxM3(settings)
      else if (isGemini(model))
        gemini(model)(settings)
      else
        gpt5Minor(model) match {
          case Some(0)                   => gpt5(settings)
          case Some(1)                   => gpt5_1(settings)
          case Some(2)                   => gpt5_2(settings)
          case Some(3)                   => gpt5_3(settings)
          case Some(4)                   => gpt5_4(settings)
          case Some(5)                   => gpt5_5(settings)
          case Some(minor) if minor >= 6 => gpt5_6(settings) // 5.6 and any newer minor
          case _                         => settings
        }
    }

    JsonUtil.jsonBodyParams(
      Param.messages -> Some(messageJsons),
      Param.model -> Some(settingsFinal.model),
      Param.temperature -> settingsFinal.temperature,
      Param.top_p -> settingsFinal.top_p,
      Param.n -> settingsFinal.n,
      Param.stream -> Some(stream),
      Param.stop -> {
        settingsFinal.stop.size match {
          case 0 => None
          case 1 => Some(settingsFinal.stop.head)
          case _ => Some(settingsFinal.stop)
        }
      },
      Param.max_tokens -> settingsFinal.max_tokens,
      Param.presence_penalty -> settingsFinal.presence_penalty,
      Param.frequency_penalty -> settingsFinal.frequency_penalty,
      Param.logit_bias -> {
        if (settingsFinal.logit_bias.isEmpty) None else Some(settingsFinal.logit_bias)
      },
      Param.user -> settingsFinal.user,
      Param.logprobs -> settingsFinal.logprobs,
      Param.top_logprobs -> settingsFinal.top_logprobs,
      Param.seed -> settingsFinal.seed,
      Param.response_format -> {
        settingsFinal.response_format_type.map {
          (formatType: ChatCompletionResponseFormatType) =>
            if (formatType != ChatCompletionResponseFormatType.json_schema)
              Map("type" -> formatType.toString)
            else
              handleJsonSchema(settingsFinal)
        }
      },
      Param.parallel_tool_calls -> settingsFinal.parallel_tool_calls,
      Param.store -> settingsFinal.store,
      Param.reasoning_effort -> settingsFinal.reasoning_effort.map(_.toString()),
      Param.verbosity -> settingsFinal.verbosity.map(_.toString()),
      Param.service_tier -> settingsFinal.service_tier.map(_.toString()),
      Param.metadata -> (if (settingsFinal.metadata.nonEmpty) Some(settingsFinal.metadata)
                         else None),
      Param.extra_params -> {
        // the adapter-only keys (consumed by the Responses / observe adapters, never an API
        // parameter)
        val extraParams = settingsFinal.extra_params --
          ResponsesChatCompletionSettingsOps.knownParams -- ToolApprovalSettingsOps.knownParams --
          AdapterOnlyParams.keys
        if (extraParams.nonEmpty) Some(extraParams) else None
      }
    )
  }

  private def handleJsonSchema(
    settings: CreateChatCompletionSettings
  ): Map[String, Any] =
    settings.jsonSchema.map { case JsonSchemaDef(name, strict, structure) =>
      // strict: "additionalProperties" -> false on every object, as OpenAI's strict mode needs
      val adjustedSchema: Map[String, Any] =
        if (strict)
          OpenAIChatCompletionExtra.toStrictSchema(structure)
        else
          structure match {
            case Left(schema)  => JsonUtil.toValueMap(Json.toJson(schema).as[JsObject])
            case Right(schema) => schema
          }

      Map(
        "type" -> "json_schema",
        "json_schema" -> Map(
          "name" -> name,
          "strict" -> strict,
          "schema" -> adjustedSchema
        )
      )
    }.getOrElse(
      // TODO: is it legal?
      Map("type" -> "json_schema")
    )
}

object ChatCompletionBodyMaker {

  // the hosts whose non-strict tool parameters mishandle a nullable union (anyOf with null) -
  // live 2026-11-03, 6 calls per form on a derived schema: Cerebras and Together gpt-oss-120b
  // sent a nullable object as a string (3 and 1 of 6 right; Together also 500
  // harmony_parsing_failed), Meta Muse top-level nullable parameters as the string "null" (3 of
  // 6) - the optional form (`JsonSchema.optionalFields`) 6 of 6 on each; elsewhere the anyOf
  // form is the better one: Groq 6 vs 1 (its tool-call validator 400s a null for an optional
  // field), Fireworks 6 vs 0 (placeholders), xAI 6 vs 4, Mistral 6 vs 5, OpenAI 6 vs 6
  private val optionalToolFieldHosts =
    Seq("api.cerebras.ai", "api.together.xyz", "api.meta.ai")

  /**
   * Whether a service at this base URL gets a non-strict tool's nullable fields as optional.
   */
  def optionalToolFieldHost(coreUrl: String): Boolean =
    optionalToolFieldHosts.exists(coreUrl.contains)

  /**
   * The messages without the carried [[ReasoningMessage]]s, each paired with the reasoning
   * texts to send with it: those a ReasoningMessage carries go with the assistant message
   * right after it - only those `produced` holds (the reasoning this service's site returned);
   * without a registry none goes back.
   */
  def withCarriedReasoning(
    messages: Seq[BaseMessage],
    produced: Option[ProducedReasoning]
  ): Seq[(BaseMessage, Seq[ReasoningBlock])] =
    messages.foldRight(List.empty[(BaseMessage, Seq[ReasoningBlock])]) {
      case (ReasoningMessage(blocks), following) =>
        val texts = produced.toSeq.flatMap { registry =>
          blocks.filter(block => block.text.isDefined && registry.contains(block))
        }
        following match {
          case (next, noTexts) :: rest if noTexts.isEmpty && next.role == ChatRole.Assistant =>
            (next, texts) :: rest
          case _ => following
        }

      case (message, following) => (message, Nil) :: following
    }

  /**
   * An assistant message's JSON with its reasoning texts back where each came from: a
   * `reasoning_content` / `reasoning` field, or (`thinking`) a thinking chunk opening its
   * `content` - Mistral's form (live 2026-10-26: Medium 3.5 reads it back).
   */
  def withReasoning(
    message: JsObject,
    texts: Seq[ReasoningBlock]
  ): JsObject =
    texts.foldLeft(message) {
      (
        json,
        block
      ) =>
        val content = block.text.getOrElse("")
        block.field.getOrElse("reasoning_content") match {
          case ReasoningBlock.ThinkingChunk =>
            val thinkingChunk = Json.obj(
              "type" -> "thinking",
              "thinking" -> Json.arr(Json.obj("type" -> "text", "text" -> content))
            )
            val chunks = (json \ "content").toOption match {
              case Some(JsArray(existing)) => existing.toSeq
              case Some(JsString(text)) if text.nonEmpty =>
                Seq(Json.obj("type" -> "text", "text" -> text))
              case _ => Nil
            }
            json ++ Json.obj("content" -> JsArray(thinkingChunk +: chunks))

          case field =>
            json ++ Json.obj(field -> ((json \ field).asOpt[String].getOrElse("") + content))
        }
    }

  def toolsUnsupportedMessage(model: String): String =
    s"Model '$model' does not support function tools (on the chat completions API nor the Responses API) - use a tool-capable model."

  /** Why a tool list cannot go to the chat completions API. */
  def responsesOnlyToolsMessage(
    model: String,
    tools: Seq[ChatCompletionTool]
  ): String = {
    val neutral = tools.collect {
      case t: ChatCompletionTool.MCPServerTool => s"MCPServerTool(${t.name})"
      case t: ChatCompletionTool.SkillTool     => s"SkillTool(${t.skillId})"
    }
    if (neutral.nonEmpty)
      s"${neutral.mkString(", ")} exist on OpenAI only as Responses API tools (mcp / hosted shell), which the chat completions API doesn't have."
    else
      s"$model model doesn't support function tools on the chat completions API (OpenAI: 'To use function tools, use /v1/responses')."
  }
}
