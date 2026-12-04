package io.cequence.openaiscala

import io.cequence.openaiscala.domain.AssistantTool.FunctionTool
import io.cequence.openaiscala.domain.Batch._
import io.cequence.openaiscala.domain.ChunkingStrategy.StaticChunkingStrategy
import io.cequence.openaiscala.domain.FineTune.WeightsAndBiases
import io.cequence.openaiscala.domain.ThreadAndRun.Content.ContentBlock.ImageDetail
import io.cequence.openaiscala.domain.settings.{
  ApproximateLocation,
  ChatCompletionResponseFormatType,
  JsonSchemaDef,
  ReasoningEffort,
  SearchContextSize,
  ServiceTier,
  UserLocation,
  WebSearchOptions
}
import io.cequence.openaiscala.domain.Run.TruncationStrategy
import io.cequence.openaiscala.domain.StepDetail.{MessageCreation, ToolCalls}
import io.cequence.openaiscala.domain.response.AssistantToolResourceResponse.{
  CodeInterpreterResourcesResponse,
  FileSearchResourcesResponse
}
import io.cequence.openaiscala.domain.response.ResponseFormat.{
  JsonObjectResponse,
  StringResponse,
  TextResponse
}
import io.cequence.openaiscala.domain.response._
import io.cequence.openaiscala.domain.{HasType, ThreadMessageFile, _}
import io.cequence.wsclient.JsonUtil
import io.cequence.wsclient.JsonUtil.{enumFormat, snakeEnumFormat}
import play.api.libs.functional.syntax._
import play.api.libs.json.Json.toJson
import play.api.libs.json.JsonNaming.SnakeCase
import play.api.libs.json.{Format, JsValue, Json, _}

import java.{util => ju}
import io.cequence.openaiscala.domain.settings.Verbosity

object JsonFormats {
  private implicit lazy val dateFormat: Format[ju.Date] = JsonUtil.SecDateFormat

  implicit lazy val permissionFormat: Format[Permission] = Json.format[Permission]
  // `created` as Unix seconds (a number or a numeric string) or an ISO-8601 date-time string
  // (Anthropic's `created_at`); anything else reads as unknown
  private def modelDate(json: JsValue): Option[ju.Date] =
    JsonUtil.SecDateFormat
      .reads(json)
      .asOpt
      .orElse(json match {
        case JsString(text) =>
          scala.util
            .Try(java.time.OffsetDateTime.parse(text).toInstant)
            .orElse(scala.util.Try(java.time.Instant.parse(text)))
            .toOption
            .map(ju.Date.from)
        case _ => None
      })

  // only the `id` is required - the OpenAI-compatible hosts send different fields (see
  // `ModelInfo`); a field of an unexpected type reads as absent
  implicit lazy val modelSpecFormat: Format[ModelInfo] = {
    val reads: Reads[ModelInfo] = (
      (__ \ "id").read[String] and
        (__ \ "created").readNullable[JsValue] and
        (__ \ "created_at").readNullable[JsValue] and
        (__ \ "owned_by").readNullable[JsValue] and
        (__ \ "root").readNullable[JsValue] and
        (__ \ "parent").readNullable[JsValue] and
        (__ \ "permission").read[Seq[Permission]].orElse(Reads.pure(Nil))
    ) {
      (
        id,
        created,
        createdAt,
        ownedBy,
        root,
        parent,
        permission
      ) =>
        ModelInfo(
          id,
          created.flatMap(modelDate).orElse(createdAt.flatMap(modelDate)),
          ownedBy.flatMap(_.asOpt[String]),
          root.flatMap(_.asOpt[String]),
          parent.flatMap(_.asOpt[String]),
          permission
        )
    }

    val writes: Writes[ModelInfo] = Json.writes[ModelInfo]
    Format(reads, writes)
  }

  implicit lazy val completionTokenDetailsFormat: Format[CompletionTokenDetails] =
    Json.format[CompletionTokenDetails]

  implicit lazy val promptTokensDetailsFormat: Format[PromptTokensDetails] =
    Json.format[PromptTokensDetails]

  implicit lazy val usageInfoFormat: Format[UsageInfo] = Json.format[UsageInfo]

  private implicit lazy val stringDoubleMapFormat: Format[Map[String, Double]] =
    JsonUtil.StringDoubleMapFormat
  private implicit lazy val stringStringMapFormat: Format[Map[String, String]] =
    JsonUtil.StringStringMapFormat

  implicit lazy val logprobsInfoFormat: Format[LogprobsInfo] =
    Json.format[LogprobsInfo]
  implicit lazy val textCompletionChoiceInfoFormat: Format[TextCompletionChoiceInfo] =
    Json.format[TextCompletionChoiceInfo]
  implicit lazy val textCompletionFormat: Format[TextCompletionResponse] =
    Json.format[TextCompletionResponse]

  implicit lazy val chatRoleFormat: Format[ChatRole] = enumFormat[ChatRole](
    ChatRole.User,
    ChatRole.Developer,
    ChatRole.System,
    ChatRole.Assistant,
    ChatRole.Function,
    ChatRole.Tool
  )

  implicit lazy val contentWrites: Writes[Content] = Writes[Content] {
    case c: TextContent =>
      Json.obj("type" -> "text", "text" -> c.text)

    case c: ImageURLContent =>
      Json.obj(
        "type" -> "image_url",
        "image_url" ->
          (Json.obj("url" -> c.url) ++ c.detail.fold(Json.obj())(d =>
            Json.obj("detail" -> d.toString)
          ))
      )

    case c: FileContent =>
      val fileObj =
        c.fileId.fold(Json.obj())(v => Json.obj("file_id" -> v)) ++
          c.fileData.fold(Json.obj())(v => Json.obj("file_data" -> v)) ++
          c.filename.fold(Json.obj())(v => Json.obj("filename" -> v))
      Json.obj("type" -> "file", "file" -> fileObj)
  }

  implicit lazy val contentReads: Reads[Content] = Reads[Content] { (json: JsValue) =>
    (json \ "type").validate[String].flatMap {
      case "text" => (json \ "text").validate[String].map(TextContent.apply)
      case "image_url" =>
        (json \ "image_url" \ "url").validate[String].map { url =>
          // an unknown detail level reads as none
          val detail = (json \ "image_url" \ "detail")
            .asOpt[String]
            .flatMap(name =>
              io.cequence.openaiscala.domain.ImageDetail.values.find(_.toString == name)
            )
          ImageURLContent(url, detail)
        }
      case "file" =>
        val file = json \ "file"
        JsSuccess(
          FileContent(
            fileId = (file \ "file_id").asOpt[String],
            fileData = (file \ "file_data").asOpt[String],
            filename = (file \ "filename").asOpt[String]
          )
        )
      case _ => JsError("Invalid type")
    }
  }

  implicit val functionCallSpecFormat: Format[FunctionCallSpec] =
    Json.format[FunctionCallSpec]

  implicit val systemMessageFormat: Format[SystemMessage] = Json.format[SystemMessage]
  implicit val developerMessageFormat: Format[DeveloperMessage] = Json.format[DeveloperMessage]
  implicit val userMessageFormat: Format[UserMessage] = Json.format[UserMessage]
  implicit val userSeqMessageFormat: Format[UserSeqMessage] = Json.format[UserSeqMessage]

  implicit val toolMessageFormat: Format[ToolMessage] = Json.format[ToolMessage]

  /**
   * A message (or streamed delta) whose `content` is a list of chunks, as Mistral answers a
   * reasoning turn - `[{"type": "thinking", "thinking": [{"type": "text", "text": ...}]},
   * {"type": "text", "text": ...}]`, a delta carrying one or both (live 2026-10-07: Large 4,
   * Medium 3.5, Small 4, GLM 5.3) - with the text chunks as its `content` and the thinking as
   * its `reasoning_content` (unless it has one); a string `content` stays as it is. Chunks of
   * other kinds - Mistral's `reference` citations (live 2026-10-09: Medium 3.5 and Magistral
   * stream one as a delta of its own, Large 3 answers `[text, reference, text]`) - ride raw in
   * `content_chunks`, which a streamed delta keeps (`ChunkMessageSpec.content_chunks`) and a
   * message read drops (it has no field for them); a list without text is read as no content,
   * never refused - a 200 must not fail on an unmodelled chunk kind.
   */
  private[openaiscala] def withChunkedContent(json: JsValue): JsValue =
    json match {
      case obj: JsObject =>
        (obj \ "content").toOption match {
          case Some(JsArray(chunks)) =>
            def kind(chunk: JsValue) = (chunk \ "type").asOpt[String]
            def ofType(name: String) = chunks.filter(kind(_).contains(name))
            val text = ofType("text").flatMap(c => (c \ "text").asOpt[String])
            val thinking =
              ofType("thinking").flatMap(c => chunkText((c \ "thinking").toOption))
            val others = chunks.filterNot(kind(_).exists(k => k == "text" || k == "thinking"))

            (obj - "content") ++
              (if (text.nonEmpty) Json.obj("content" -> text.mkString) else Json.obj()) ++
              (if (
                 thinking.nonEmpty && (obj \ "reasoning_content").toOption.forall(
                   _ == JsNull
                 )
               )
                 Json.obj("reasoning_content" -> thinking.mkString)
               else Json.obj()) ++
              (if (others.nonEmpty) Json.obj("content_chunks" -> JsArray(others))
               else Json.obj())
          case _ => obj
        }
      case other => other
    }

  // a thinking chunk's text: a string, or a list of text chunks
  private def chunkText(json: Option[JsValue]): Option[String] =
    json.collect {
      case JsString(text) => text
      case JsArray(parts) => parts.flatMap(p => (p \ "text").asOpt[String]).mkString
    }

  // Some OpenAI-compatible providers (e.g. gpt-oss on Bedrock mantle) can return
  // "content": null in a completion - typically a reasoning-only response where the model
  // decided to output nothing. A null/absent content is read as an empty string instead of
  // failing the whole response parse; the write side is unchanged (content always written).
  // A list of chunks (Mistral's reasoning turns) is read as its text (`withChunkedContent`).
  implicit val assistantMessageFormat: Format[AssistantMessage] = {
    val format: OFormat[AssistantMessage] = (
      (__ \ "content").formatNullable[String] and
        (__ \ "name").formatNullable[String] and
        (__ \ "refusal").formatNullable[String]
    )(
      (
        content,
        name,
        refusal
      ) => AssistantMessage(content.getOrElse(""), name, refusal),
      (m: AssistantMessage) => (Some(m.content), m.name, m.refusal)
    )
    Format(Reads(json => format.reads(withChunkedContent(json))), format)
  }

  implicit val urlCitationFormat: Format[UrlCitation] = Json.format[UrlCitation]
  implicit val annotationFormat: Format[Annotation] = Json.format[Annotation]
  implicit val assistantWebSearchMessageFormat: Format[AssistantWebSearchMessage] =
    Json.format[AssistantWebSearchMessage]

  implicit val assistantToolMessageReads: Reads[AssistantToolMessage] =
    Reads(json => assistantToolMessageBaseReads.reads(withChunkedContent(json)))

  private lazy val assistantToolMessageBaseReads: Reads[AssistantToolMessage] = (
    (__ \ "content").readNullable[String] and
      (__ \ "name").readNullable[String] and
      (__ \ "tool_calls").readNullable[JsArray]
  ) {
    (
      content,
      name,
      tool_calls
    ) =>
      val idToolCalls = tool_calls.getOrElse(JsArray()).value.toSeq.map { toolCall =>
        val callId = (toolCall \ "id").as[String]
        val callType = (toolCall \ "type").as[String]
        val call: ToolCallSpec = callType match {
          case "function" => (toolCall \ "function").as[FunctionCallSpec]
          case _          => throw new Exception(s"Unknown tool call type: $callType")
        }
        (callId, call)
      }
      AssistantToolMessage(content, name, idToolCalls)
  }
  implicit lazy val assistantFunMessageFormat: Format[AssistantFunMessage] =
    Json.format[AssistantFunMessage]

  implicit lazy val funMessageFormat: Format[FunMessage] = Json.format[FunMessage]

  implicit lazy val messageSpecFormat: Format[MessageSpec] = Json.format[MessageSpec]

  implicit lazy val chatCompletionToolFormat: Format[FunctionTool] =
    Json.format[FunctionTool]

  implicit lazy val messageAttachmentToolFormat: Format[MessageAttachmentTool] = {
    val typeDiscriminatorKey = "type"

    Format[MessageAttachmentTool](
      (json: JsValue) => {
        (json \ typeDiscriminatorKey).validate[String].flatMap {
          case "code_interpreter" => JsSuccess(MessageAttachmentTool.CodeInterpreterSpec)
          case "file_search"      => JsSuccess(MessageAttachmentTool.FileSearchSpec)
          case _                  => JsError("Unknown type")
        }
      },
      {
        case MessageAttachmentTool.CodeInterpreterSpec =>
          Json.obj(typeDiscriminatorKey -> "code_interpreter")
        case MessageAttachmentTool.FileSearchSpec =>
          Json.obj(typeDiscriminatorKey -> "file_search")
      }
    )
  }

  implicit lazy val assistantToolFormat: Format[AssistantTool] = {
    val typeDiscriminatorKey = "type"

    lazy val assistantFunctionToolFormat: Format[AssistantTool.FunctionTool] = {
      val reads = Reads[AssistantTool.FunctionTool] { json =>
        for {
          name <- (json \ "name").validate[String]
          description <- (json \ "description").validateOpt[String]
          parameters <- (json \ "parameters").validate[JsonSchema]
          strict <- (json \ "strict").validateOpt[Boolean]
        } yield AssistantTool.FunctionTool(name, description, parameters, strict)
      }
      val writes = Json.writes[AssistantTool.FunctionTool]
      Format(reads, writes)
    }
    lazy val assistantFileSearchToolFormat: Format[AssistantTool.FileSearchTool] = {
      implicit val config: JsonConfiguration = JsonConfiguration(SnakeCase)
      Json.format[AssistantTool.FileSearchTool]
    }

    Format[AssistantTool](
      (json: JsValue) => {
        (json \ typeDiscriminatorKey).validate[String].flatMap {
          case "code_interpreter" => JsSuccess(AssistantTool.CodeInterpreterTool)
          case "file_search" =>
            (json \ "file_search")
              .validate[AssistantTool.FileSearchTool](assistantFileSearchToolFormat)
          case "function" =>
            (json \ "function")
              .validate[AssistantTool.FunctionTool](assistantFunctionToolFormat)
          case _ => JsError("Unknown type")
        }
      },
      { (tool: AssistantTool) =>
        val typeField = Json.obj {
          val discriminatorValue = tool match {
            case AssistantTool.CodeInterpreterTool      => "code_interpreter"
            case AssistantTool.FileSearchTool(_)        => "file_search"
            case AssistantTool.FunctionTool(_, _, _, _) => "function"
          }
          typeDiscriminatorKey -> discriminatorValue
        }
        val customFields = tool match {
          case AssistantTool.CodeInterpreterTool => JsObject.empty
          case fileSearchTool: AssistantTool.FileSearchTool =>
            JsObject(
              Seq(
                "file_search" -> Json
                  .toJson(fileSearchTool)(assistantFileSearchToolFormat)
                  .as[JsObject]
              )
            )
          case functionTool: AssistantTool.FunctionTool =>
            JsObject(
              Seq(
                "function" -> Json
                  .toJson(functionTool)(assistantFunctionToolFormat)
                  .as[JsObject]
              )
            )
        }
        typeField ++ customFields
      }
    )
  }

  // a block of a ReasoningMessage, for persisting a history (and a response's choices)
  implicit lazy val reasoningBlockFormat: Format[ReasoningBlock] = (
    (__ \ "text").formatNullable[String] and
      (__ \ "summary").formatWithDefault[Seq[String]](Nil) and
      (__ \ "signature").formatNullable[String] and
      (__ \ "encrypted").formatNullable[String] and
      (__ \ "id").formatNullable[String] and
      (__ \ "field").formatNullable[String]
  )(
    (
      text: Option[String],
      summary: Seq[String],
      signature: Option[String],
      encrypted: Option[String],
      id: Option[String],
      field: Option[String]
    ) => ReasoningBlock(text, summary, signature, encrypted, id, field),
    (block: ReasoningBlock) =>
      (block.text, block.summary, block.signature, block.encrypted, block.id, block.field)
  )

  implicit val messageReads: Reads[BaseMessage] = Reads { (json: JsValue) =>
    val role = (json \ "role").as[ChatRole]
    (json \ "name").asOpt[String]

    val message: BaseMessage = role match {
      case ChatRole.System => json.as[SystemMessage]

      case ChatRole.Developer => json.as[DeveloperMessage]

      case ChatRole.User =>
        json.asOpt[UserMessage] match {
          case Some(userMessage) => userMessage
          case None              => json.as[UserSeqMessage]
        }

      case ChatRole.Tool => json.as[ToolMessage]

      case ChatRole.Assistant =>
        if ((json \ "reasoning_blocks").isDefined) {
          // carried reasoning (a persisted history) - never sent as such
          ReasoningMessage((json \ "reasoning_blocks").as[Seq[ReasoningBlock]])
        } else if ((json \ "tool_calls").isDefined) {
          // if contains tool_calls, then it is AssistantToolMessage
          json.as[AssistantToolMessage]
        } else if ((json \ "annotations").isDefined) {
          json.as[AssistantWebSearchMessage]
        } else if ((json \ "function_call").isDefined) {
          // legacy function calling - must be checked BEFORE the plain assistant fallback:
          // since content became nullable, an AssistantMessage read always succeeds, so a
          // "try assistant, else function" order would silently drop the function call
          json.as[AssistantFunMessage]
        } else {
          json.as[AssistantMessage]
        }

      case ChatRole.Function => json.as[FunMessage]
    }

    JsSuccess(message)
  }

  implicit lazy val messageWrites: Writes[BaseMessage] = Writes { (message: BaseMessage) =>
    def optionalJsObject(
      fieldName: String,
      value: Option[JsValue]
    ) =
      value.map(x => Json.obj(fieldName -> x)).getOrElse(Json.obj())

    val role = Json.obj("role" -> toJson(message.role))
    val name = optionalJsObject("name", message.nameOpt.map(JsString(_)))

    val json = message match {
      case m: SystemMessage => toJson(m)

      case m: DeveloperMessage => toJson(m)

      case m: UserMessage => toJson(m)

      case m: UserSeqMessage => Json.obj("content" -> toJson(m.content))

      case m: AssistantMessage => toJson(m)

      case m: AssistantWebSearchMessage => toJson(m)

      case m: AssistantToolMessage =>
        val calls = m.tool_calls.map { case (callId, call) =>
          call match {
            case c: FunctionCallSpec =>
              Json.obj("id" -> callId, "type" -> "function", "function" -> toJson(c))
          }
        }

        optionalJsObject(
          "tool_calls",
          if (calls.nonEmpty) Some(JsArray(calls)) else None
        ) ++ optionalJsObject(
          "content",
          m.content.map(JsString(_))
        )

      case m: AssistantFunMessage => toJson(m)

      case m: ToolMessage => toJson(m)

      case m: FunMessage => toJson(m)

      case m: MessageSpec => toJson(m)

      // for persisting a history - the chat request bodies leave it out
      case m: ReasoningMessage =>
        Json.obj("reasoning_blocks" -> m.blocks)
    }

    json.as[JsObject] ++ role ++ name
  }

  implicit val approximateLocationFormat: Format[ApproximateLocation] =
    Json.format[ApproximateLocation]

  implicit val userLocationFormat: Format[UserLocation] =
    Json.format[UserLocation]

  implicit val searchContextSizeFormat: Format[SearchContextSize] =
    enumFormat[SearchContextSize](
      SearchContextSize.low,
      SearchContextSize.medium,
      SearchContextSize.high
    )

  implicit val webSearchOptionsFormat: Format[WebSearchOptions] =
    Json.format[WebSearchOptions]

  implicit lazy val assistantToolOutputFormat: Format[AssistantToolOutput] =
    Json.format[AssistantToolOutput]

  implicit lazy val chatCompletionToolWrites: Writes[ChatCompletionTool] =
    Writes[ChatCompletionTool] {
      _ match {
        case x: FunctionTool =>
          Json.obj("type" -> "function", "function" -> Json.toJson(x))

        // the provider-neutral tools have no chat-completions wire shape (the adapters map
        // them per provider) - a descriptive rendering for logging / interception
        case x: ChatCompletionTool.MCPServerTool =>
          Json.obj(
            "type" -> "mcp_server",
            "name" -> x.name,
            "url" -> x.url,
            "allowed_tools" -> x.allowedTools,
            "description" -> x.description,
            "timeout_ms" -> x.timeout.map(_.toMillis),
            "require_approval" -> x.requireApproval,
            "authorization" -> x.authorizationToken.map(_ => "***"),
            "headers" -> x.headers.keys.toSeq
          )

        case x: ChatCompletionTool.SkillTool =>
          Json.obj(
            "type" -> "skill",
            "skill_id" -> x.skillId,
            "version" -> x.version,
            "source" -> (x.source match {
              case ChatCompletionTool.SkillSource.Provider => "provider"
              case ChatCompletionTool.SkillSource.Custom   => "custom"
            })
          )
      }
    }

  implicit val chatCompletionResponseFormatTypeFormat
    : Format[ChatCompletionResponseFormatType] = enumFormat[ChatCompletionResponseFormatType](
    ChatCompletionResponseFormatType.json_object,
    ChatCompletionResponseFormatType.json_schema,
    ChatCompletionResponseFormatType.text
  )

  implicit val reasoningEffortFormat: Format[ReasoningEffort] =
    enumFormat[ReasoningEffort](ReasoningEffort.values: _*)

  implicit val verbosityFormat: Format[Verbosity] = enumFormat[Verbosity](
    Verbosity.low,
    Verbosity.medium,
    Verbosity.high
  )

  implicit val serviceTierFormat: Format[ServiceTier] =
    enumFormat[ServiceTier](ServiceTier.values: _*)

  implicit lazy val topLogprobInfoFormat: Format[TopLogprobInfo] = {
    val reads: Reads[TopLogprobInfo] = (
      (__ \ "token").read[String] and
        (__ \ "logprob").read[Double] and
        (__ \ "bytes").read[Seq[Short]].orElse(Reads.pure(Nil))
    )(TopLogprobInfo.apply _)

    val writes: Writes[TopLogprobInfo] = Json.writes[TopLogprobInfo]
    Format(reads, writes)
  }

  implicit val byteArrayReads: Reads[Seq[Byte]] = new Reads[Seq[Byte]] {

    /**
     * Parses a JSON representation of a `Seq[Byte]` into a `JsResult[Seq[Byte]]`. This method
     * expects the JSON to be an array of numbers, where each number represents a valid byte
     * value (between -128 and 127, inclusive). If the JSON structure is correct and all
     * numbers are valid byte values, it returns a `JsSuccess` containing the sequence of
     * bytes. Otherwise, it returns a `JsError` detailing the parsing issue encountered.
     *
     * @param json
     *   The `JsValue` to be parsed, expected to be a `JsArray` of `JsNumber`.
     * @return
     *   A `JsResult[Seq[Byte]]` which is either a `JsSuccess` containing the parsed sequence
     *   of bytes, or a `JsError` with parsing error details.
     */
    def reads(json: JsValue): JsResult[Seq[Byte]] = json match {
      case JsArray(elements) =>
        try {
          JsSuccess(elements.map {
            case JsNumber(n) if n.isValidInt => n.toIntExact.toByte
            case _ => throw new RuntimeException("Invalid byte value")
          }.toIndexedSeq)
        } catch {
          case e: Exception => JsError("Error parsing byte array: " + e.getMessage)
        }
      case _ => JsError("Expected JSON array for byte array")
    }
  }

  implicit lazy val logprobInfoFormat: Format[LogprobInfo] =
    Json.format[LogprobInfo]

  implicit lazy val logprobsFormat: Format[Logprobs] =
    Json.format[Logprobs]

  // a choice's reasoning: its own `reasoning_blocks` (written by the client), else the
  // message's `reasoning_content` / `reasoning` text (DeepSeek, Groq, OpenRouter, vLLM, ...;
  // Mistral's thinking chunks via `withChunkedContent`)
  private def choiceReasoning(choice: JsValue): Option[ReasoningMessage] =
    (choice \ "reasoning_blocks").asOpt[Seq[ReasoningBlock]] match {
      case Some(blocks) =>
        if (blocks.nonEmpty)
          Some(ReasoningMessage(blocks))
        else
          None

      case None =>
        val rawMessage = (choice \ "message").getOrElse(JsNull)
        val message = withChunkedContent(rawMessage)
        // thinking chunks (Mistral) are read into `reasoning_content` - and go back as chunks
        val fromChunks = (rawMessage \ "reasoning_content").toOption.forall(_ == JsNull) &&
          (rawMessage \ "content").toOption.exists {
            case JsArray(chunks) =>
              chunks.exists(chunk => (chunk \ "type").asOpt[String].contains("thinking"))
            case _ => false
          }
        Seq("reasoning_content", "reasoning").flatMap { field =>
          (message \ field).asOpt[String].filter(_.trim.nonEmpty).map { text =>
            val source =
              if (field == "reasoning_content" && fromChunks)
                ReasoningBlock.ThinkingChunk
              else
                field
            ReasoningMessage(Seq(ReasoningBlock(text = Some(text), field = Some(source))))
          }
        }.headOption
    }

  private def reasoningBlocksJson(reasoning: Option[ReasoningMessage]): JsObject =
    reasoning.map(r => Json.obj("reasoning_blocks" -> r.blocks)).getOrElse(Json.obj())

  implicit lazy val chatCompletionChoiceInfoFormat: Format[ChatCompletionChoiceInfo] = {
    val format: OFormat[ChatCompletionChoiceInfo] = (
      (__ \ "message").format[AssistantMessage] and
        (__ \ "index").format[Int] and
        (__ \ "finish_reason").formatNullable[String] and
        (__ \ "logprobs").formatNullable[Logprobs]
    )(
      (
        message: AssistantMessage,
        index: Int,
        finishReason: Option[String],
        logprobs: Option[Logprobs]
      ) => ChatCompletionChoiceInfo(message, index, finishReason, logprobs),
      (choice: ChatCompletionChoiceInfo) =>
        (choice.message, choice.index, choice.finish_reason, choice.logprobs)
    )
    Format(
      Reads(json => format.reads(json).map(_.copy(reasoning = choiceReasoning(json)))),
      Writes(choice => format.writes(choice) ++ reasoningBlocksJson(choice.reasoning))
    )
  }

  implicit lazy val chatCompletionResponseFormat: Format[ChatCompletionResponse] =
    (
      (__ \ "id").format[String] and
        (__ \ "created").format[ju.Date] and
        (__ \ "model").format[String] and
        (__ \ "system_fingerprint").formatNullable[String] and
        (__ \ "choices").format[Seq[ChatCompletionChoiceInfo]] and
        (__ \ "usage").formatNullable[UsageInfo]
    )(
      (
        id,
        created,
        model,
        system_fingerprint,
        choices,
        usage
      ) =>
        // here we ignore originalResponse
        ChatCompletionResponse(id, created, model, system_fingerprint, choices, usage, None),
      (x: ChatCompletionResponse) =>
        (
          x.id,
          x.created,
          x.model,
          x.system_fingerprint,
          x.choices,
          x.usage
        )
    )

  implicit lazy val chatToolCompletionChoiceInfoReads: Reads[ChatToolCompletionChoiceInfo] = {
    val reads: Reads[ChatToolCompletionChoiceInfo] = (
      (__ \ "message").read[AssistantToolMessage] and
        (__ \ "index").read[Int] and
        (__ \ "finish_reason").readNullable[String]
    )(
      (
        message: AssistantToolMessage,
        index: Int,
        finishReason: Option[String]
      ) => ChatToolCompletionChoiceInfo(message, index, finishReason)
    )
    Reads(json => reads.reads(json).map(_.copy(reasoning = choiceReasoning(json))))
  }
  implicit lazy val chatToolCompletionResponseReads: Reads[ChatToolCompletionResponse] =
    (
      (__ \ "id").read[String] and
        (__ \ "created").read[ju.Date] and
        (__ \ "model").read[String] and
        (__ \ "system_fingerprint").readNullable[String] and
        (__ \ "choices").read[Seq[ChatToolCompletionChoiceInfo]] and
        (__ \ "usage").readNullable[UsageInfo]
    )(
      // here we ignore originalResponse
      (
        id,
        created,
        model,
        system_fingerprint,
        choices,
        usage
      ) =>
        ChatToolCompletionResponse(
          id,
          created,
          model,
          system_fingerprint,
          choices,
          usage,
          None
        )
    )

  implicit lazy val chatWebSearchCompletionChoiceInfoFormat
    : Format[ChatWebSearchCompletionChoiceInfo] =
    Json.format[ChatWebSearchCompletionChoiceInfo]
  implicit lazy val chatWebSearchCompletionResponseFormat
    : Format[ChatWebSearchCompletionResponse] =
    Json.format[ChatWebSearchCompletionResponse]

  implicit lazy val chatFunCompletionChoiceInfoFormat: Format[ChatFunCompletionChoiceInfo] =
    Json.format[ChatFunCompletionChoiceInfo]
  implicit lazy val chatFunCompletionResponseFormat: Format[ChatFunCompletionResponse] =
    Json.format[ChatFunCompletionResponse]

  implicit lazy val functionCallChunkSpecFormat: Format[FunctionCallChunkSpec] =
    Json.format[FunctionCallChunkSpec]
  implicit lazy val toolCallChunkSpecFormat: Format[ToolCallChunkSpec] =
    Json.format[ToolCallChunkSpec]
  // a delta whose `content` is a list of chunks (Mistral's reasoning turns) is read as its text
  // plus `reasoning_content` (`withChunkedContent`)
  implicit lazy val chatChunkMessageFormat: Format[ChunkMessageSpec] = {
    val format = Json.format[ChunkMessageSpec]
    Format(Reads(json => format.reads(withChunkedContent(json))), format)
  }
  implicit lazy val chatCompletionChoiceChunkInfoFormat
    : Format[ChatCompletionChoiceChunkInfo] =
    Json.format[ChatCompletionChoiceChunkInfo]
  implicit lazy val chatCompletionChunkResponseFormat: Format[ChatCompletionChunkResponse] =
    Json.format[ChatCompletionChunkResponse]

  implicit lazy val chatChunkFinishReasonFormat: Format[ChatChunk.FinishReason] =
    enumFormat[ChatChunk.FinishReason](ChatChunk.FinishReason.values: _*)

  // typed streamed chunks, keyed on "type" (snake_case field names) - for logging, replay
  // fixtures and re-emitting streams to clients
  implicit lazy val chatChunkFormat: Format[ChatChunk] = {
    import ChatChunk._

    def obj(fields: (String, Option[JsValue])*): JsObject =
      JsObject(fields.collect { case (name, Some(value)) => name -> value })

    def str(s: String): Option[JsValue] = Some(JsString(s))
    def optStr(s: Option[String]): Option[JsValue] = s.map(JsString(_))

    val writes: Writes[ChatChunk] = Writes[ChatChunk] {
      case Start(id, model) =>
        obj("type" -> str("start"), "id" -> str(id), "model" -> str(model))
      case Text(text) =>
        obj("type" -> str("text"), "text" -> str(text))
      case Thinking(text) =>
        obj("type" -> str("thinking"), "text" -> str(text))
      case ThinkingSignature(signature, callId) =>
        obj(
          "type" -> str("thinking_signature"),
          "signature" -> str(signature),
          "call_id" -> optStr(callId)
        )
      case RedactedThinking(data) =>
        obj("type" -> str("redacted_thinking"), "data" -> str(data))
      case ToolCallStart(index, callId, toolName, serverSide) =>
        obj(
          "type" -> str("tool_call_start"),
          "index" -> Some(JsNumber(index)),
          "call_id" -> str(callId),
          "tool_name" -> str(toolName),
          "server_side" -> Some(JsBoolean(serverSide))
        )
      case ToolCallDelta(index, fragment) =>
        obj(
          "type" -> str("tool_call_delta"),
          "index" -> Some(JsNumber(index)),
          "arguments_fragment" -> str(fragment)
        )
      case ToolCall(index, callId, toolName, arguments, serverSide) =>
        obj(
          "type" -> str("tool_call"),
          "index" -> Some(JsNumber(index)),
          "call_id" -> str(callId),
          "tool_name" -> str(toolName),
          "arguments" -> str(arguments),
          "server_side" -> Some(JsBoolean(serverSide))
        )
      case ToolResult(callId, toolName, content, text, isError) =>
        obj(
          "type" -> str("tool_result"),
          "call_id" -> str(callId),
          "tool_name" -> str(toolName),
          "content" -> Some(content),
          "text" -> optStr(text),
          "is_error" -> Some(JsBoolean(isError))
        )
      case CodeExecution(callId, language, code) =>
        obj(
          "type" -> str("code_execution"),
          "call_id" -> str(callId),
          "language" -> optStr(language),
          "code" -> str(code)
        )
      case CodeExecutionResult(callId, output, isError, raw) =>
        obj(
          "type" -> str("code_execution_result"),
          "call_id" -> str(callId),
          "output" -> optStr(output),
          "is_error" -> Some(JsBoolean(isError)),
          "raw" -> Some(raw)
        )
      case WebSearch(callId, queries) =>
        obj(
          "type" -> str("web_search"),
          "call_id" -> str(callId),
          "queries" -> Some(JsArray(queries.map(JsString(_))))
        )
      case WebSearchResult(callId, results, raw) =>
        obj(
          "type" -> str("web_search_result"),
          "call_id" -> str(callId),
          "results" -> Some(
            JsArray(
              results.map(r => obj("title" -> optStr(r.title), "url" -> str(r.url)))
            )
          ),
          "raw" -> Some(raw)
        )
      case Image(mimeType, base64Data, url) =>
        obj(
          "type" -> str("image"),
          "mime_type" -> optStr(mimeType),
          "base64_data" -> optStr(base64Data),
          "url" -> optStr(url)
        )
      case Refusal(text) =>
        obj("type" -> str("refusal"), "text" -> str(text))
      case Citation(citedText, url, title, raw) =>
        obj(
          "type" -> str("citation"),
          "cited_text" -> optStr(citedText),
          "url" -> optStr(url),
          "title" -> optStr(title),
          "raw" -> Some(raw)
        )
      case Finish(reason, providerReason) =>
        obj(
          "type" -> str("finish"),
          "reason" -> Some(Json.toJson(reason)),
          "provider_reason" -> optStr(providerReason)
        )
      case Usage(usage) =>
        obj("type" -> str("usage"), "usage" -> Some(Json.toJson(usage)))
      case Other(kind, raw) =>
        obj("type" -> str("other"), "kind" -> str(kind), "raw" -> Some(raw))
      case ToolApprovalRequest(requestId, toolName, arguments, serverName, runId, raw) =>
        obj(
          "type" -> str("tool_approval_request"),
          "request_id" -> str(requestId),
          "tool_name" -> str(toolName),
          "arguments" -> str(arguments),
          "server_name" -> optStr(serverName),
          "run_id" -> str(runId),
          "raw" -> Some(raw)
        )
      // control events get their own `type`, not Other's provider-namespaced `kind`
      case Retry(attempt, model) =>
        obj(
          "type" -> str("retry"),
          "attempt" -> Some(JsNumber(attempt)),
          "model" -> optStr(model)
        )
      case Done =>
        obj("type" -> str("done"))
    }

    val reads: Reads[ChatChunk] = Reads[ChatChunk] { json =>
      def s(name: String) = (json \ name).validate[String]
      def optS(name: String) = (json \ name).asOpt[String]
      def i(name: String) = (json \ name).validate[Int]
      def b(name: String) = (json \ name).validate[Boolean]
      def js(name: String) = (json \ name).validate[JsValue]

      s("type").flatMap {
        case "start"    => for { id <- s("id"); model <- s("model") } yield Start(id, model)
        case "text"     => s("text").map(Text(_))
        case "thinking" => s("text").map(Thinking(_))
        case "thinking_signature" =>
          s("signature").map(ThinkingSignature(_, optS("call_id")))
        case "redacted_thinking" => s("data").map(RedactedThinking(_))
        case "tool_call_start" =>
          for {
            index <- i("index"); callId <- s("call_id"); toolName <- s("tool_name")
            serverSide <- b("server_side")
          } yield ToolCallStart(index, callId, toolName, serverSide)
        case "tool_call_delta" =>
          for { index <- i("index"); fragment <- s("arguments_fragment") } yield ToolCallDelta(
            index,
            fragment
          )
        case "tool_call" =>
          for {
            index <- i("index"); callId <- s("call_id"); toolName <- s("tool_name")
            arguments <- s("arguments"); serverSide <- b("server_side")
          } yield ToolCall(index, callId, toolName, arguments, serverSide)
        case "tool_result" =>
          for {
            callId <- s("call_id"); toolName <- s("tool_name"); content <- js("content")
            isError <- b("is_error")
          } yield ToolResult(callId, toolName, content, optS("text"), isError)
        case "code_execution" =>
          for { callId <- s("call_id"); code <- s("code") } yield CodeExecution(
            callId,
            optS("language"),
            code
          )
        case "code_execution_result" =>
          for {
            callId <- s("call_id"); isError <- b("is_error"); raw <- js("raw")
          } yield CodeExecutionResult(callId, optS("output"), isError, raw)
        case "web_search" =>
          for {
            callId <- s("call_id"); queries <- (json \ "queries").validate[Seq[String]]
          } yield WebSearch(callId, queries)
        case "web_search_result" =>
          for {
            callId <- s("call_id")
            raw <- js("raw")
            results <- (json \ "results").validate[Seq[JsObject]]
          } yield WebSearchResult(
            callId,
            results.map(r =>
              WebSearchResultItem((r \ "title").asOpt[String], (r \ "url").as[String])
            ),
            raw
          )
        case "image" =>
          JsSuccess(Image(optS("mime_type"), optS("base64_data"), optS("url")))
        case "refusal" => s("text").map(Refusal(_))
        case "citation" =>
          js("raw").map(raw => Citation(optS("cited_text"), optS("url"), optS("title"), raw))
        case "finish" =>
          (json \ "reason")
            .validate[ChatChunk.FinishReason]
            .map(reason => Finish(reason, optS("provider_reason")))
        case "usage" => (json \ "usage").validate[UsageInfo].map(Usage(_))
        case "other" => for { kind <- s("kind"); raw <- js("raw") } yield Other(kind, raw)
        case "tool_approval_request" =>
          for {
            requestId <- s("request_id"); toolName <- s("tool_name")
            arguments <- s("arguments"); runId <- s("run_id"); raw <- js("raw")
          } yield ToolApprovalRequest(
            requestId,
            toolName,
            arguments,
            optS("server_name"),
            runId,
            raw
          )
        case "retry" => i("attempt").map(Retry(_, optS("model")))
        case "done"  => JsSuccess(Done)
        case other   => JsError(s"Unknown chat chunk type '$other'.")
      }
    }

    Format(reads, writes)
  }

  implicit lazy val textEditChoiceInfoFormat: Format[TextEditChoiceInfo] =
    Json.format[TextEditChoiceInfo]
  implicit lazy val textEditFormat: Format[TextEditResponse] =
    Json.format[TextEditResponse]

  implicit lazy val imageFormat: Format[ImageInfo] = Json.format[ImageInfo]

  implicit lazy val embeddingInfoFormat: Format[EmbeddingInfo] =
    Json.format[EmbeddingInfo]
  implicit lazy val embeddingUsageInfoFormat: Format[EmbeddingUsageInfo] =
    Json.format[EmbeddingUsageInfo]
  implicit lazy val embeddingFormat: Format[EmbeddingResponse] =
    Json.format[EmbeddingResponse]

  implicit lazy val fileStatisticsFormat: Format[FileStatistics] = Json.format[FileStatistics]
  implicit lazy val fileInfoFormat: Format[FileInfo] = Json.format[FileInfo]

  implicit lazy val fineTuneEventFormat: Format[FineTuneEvent] = {
    implicit lazy val stringAnyMapFormat: Format[Map[String, Any]] =
      JsonUtil.StringAnyMapFormat
    Json.format[FineTuneEvent]
  }

  implicit lazy val eitherIntStringFormat: Format[Either[Int, String]] =
    JsonUtil.eitherFormat[Int, String]
  implicit lazy val fineTuneMetricsFormat: Format[Metrics] = Json.format[Metrics]
  implicit lazy val fineTuneCheckpointFormat: Format[FineTuneCheckpoint] =
    Json.format[FineTuneCheckpoint]
  implicit lazy val fineTuneHyperparamsFormat: Format[FineTuneHyperparams] =
    Json.format[FineTuneHyperparams]
  implicit lazy val fineTuneErrorFormat: Format[Option[FineTuneError]] =
    new Format[Option[FineTuneError]] {
      def reads(json: JsValue): JsResult[Option[FineTuneError]] = json match {
        case JsObject(underlying) if underlying.isEmpty => JsSuccess(None)
        case JsNull                                     => JsSuccess(None)
        case _ => Json.reads[FineTuneError].reads(json).map(Some(_))
      }

      def writes(o: Option[FineTuneError]): JsValue = o match {
        case None        => JsObject.empty
        case Some(error) => Json.writes[FineTuneError].writes(error)
      }
    }

  implicit lazy val fineTuneIntegrationFormat: Format[FineTune.Integration] = {
    val typeDiscriminatorKey = "type"
    val weightsAndBiasesType = "wandb"
    implicit val weightsAndBiasesIntegrationFormat: Format[WeightsAndBiases] =
      Json.format[WeightsAndBiases]

    Format[FineTune.Integration](
      (json: JsValue) => {
        (json \ typeDiscriminatorKey).validate[String].flatMap { case `weightsAndBiasesType` =>
          (json \ weightsAndBiasesType)
            .validate[WeightsAndBiases](weightsAndBiasesIntegrationFormat)
        }
      },
      { (integration: FineTune.Integration) =>
        val commonJson = Json.obj {
          val discriminatorValue = integration match {
            case _: WeightsAndBiases => weightsAndBiasesType
          }
          typeDiscriminatorKey -> discriminatorValue
        }
        integration match {
          case integration: WeightsAndBiases =>
            commonJson ++ JsObject(
              Seq(
                weightsAndBiasesType -> weightsAndBiasesIntegrationFormat.writes(integration)
              )
            )
        }
      }
    )
  }

  implicit val fineTuneJobFormat: Format[FineTuneJob] = (
    (__ \ "id").format[String] and
      (__ \ "model").format[String] and
      (__ \ "created_at").format[ju.Date] and
      (__ \ "finished_at").formatNullable[ju.Date] and
      (__ \ "fine_tuned_model").formatNullable[String] and
      (__ \ "organization_id").format[String] and
      (__ \ "status").format[String] and
      (__ \ "training_file").format[String] and
      (__ \ "validation_file").formatNullable[String] and
      (__ \ "result_files").format[Seq[String]] and
      (__ \ "trained_tokens").formatNullable[Int] and
      (__ \ "error").format[Option[FineTuneError]](fineTuneErrorFormat) and
      (__ \ "hyperparameters").format[FineTuneHyperparams] and
      (__ \ "integrations").formatNullable[Seq[FineTune.Integration]] and
      (__ \ "seed").format[Int]
  )(
    FineTuneJob.apply,
    // somehow FineTuneJob.unapply is not working in Scala3
    (x: FineTuneJob) =>
      (
        x.id,
        x.model,
        x.created_at,
        x.finished_at,
        x.fine_tuned_model,
        x.organization_id,
        x.status,
        x.training_file,
        x.validation_file,
        x.result_files,
        x.trained_tokens,
        x.error,
        x.hyperparameters,
        x.integrations,
        x.seed
      )
  )

  implicit lazy val moderationCategoriesFormat: Format[ModerationCategories] = (
    (__ \ "hate").format[Boolean] and
      (__ \ "hate/threatening").format[Boolean] and
      (__ \ "self-harm").format[Boolean] and
      (__ \ "sexual").format[Boolean] and
      (__ \ "sexual/minors").format[Boolean] and
      (__ \ "violence").format[Boolean] and
      (__ \ "violence/graphic").format[Boolean]
  )(
    ModerationCategories.apply,
    // somehow ModerationCategories.unapply is not working in Scala3
    (x: ModerationCategories) =>
      (
        x.hate,
        x.hate_threatening,
        x.self_harm,
        x.sexual,
        x.sexual_minors,
        x.violence,
        x.violence_graphic
      )
  )

  // somehow ModerationCategoryScores.unapply is not working in Scala3
  implicit lazy val moderationCategoryScoresFormat: Format[ModerationCategoryScores] = (
    (__ \ "hate").format[Double] and
      (__ \ "hate/threatening").format[Double] and
      (__ \ "self-harm").format[Double] and
      (__ \ "sexual").format[Double] and
      (__ \ "sexual/minors").format[Double] and
      (__ \ "violence").format[Double] and
      (__ \ "violence/graphic").format[Double]
  )(
    ModerationCategoryScores.apply,
    { (x: ModerationCategoryScores) =>
      (
        x.hate,
        x.hate_threatening,
        x.self_harm,
        x.sexual,
        x.sexual_minors,
        x.violence,
        x.violence_graphic
      )
    }
  )

  implicit lazy val moderationResultFormat: Format[ModerationResult] =
    Json.format[ModerationResult]
  implicit lazy val moderationFormat: Format[ModerationResponse] =
    Json.format[ModerationResponse]
  implicit lazy val threadMessageFormat: Format[ThreadMessage] =
    Json.format[ThreadMessage]

  implicit lazy val assistantToolResourceResponsesFormat
    : Reads[Seq[AssistantToolResourceResponse]] = Reads { json =>
    val codeInterpreter = (json \ "code_interpreter" \ "file_ids")
      .asOpt[Seq[FileId]]
      .map(CodeInterpreterResourcesResponse.apply)

    val fileSearch = (json \ "file_search" \ "vector_store_ids")
      .asOpt[Seq[String]]
      .map(FileSearchResourcesResponse.apply)

    Seq(codeInterpreter, fileSearch).flatten match {
      case Nil       => JsError("Expected code_interpreter or file_search response")
      case responses => JsSuccess(responses)
    }
  }

  implicit lazy val assistantToolResourceResponsesWrites
    : Writes[Seq[AssistantToolResourceResponse]] = Writes { items =>
    items.map {
      case c: CodeInterpreterResourcesResponse =>
        Json.obj("code_interpreter" -> Json.obj("file_ids" -> c.file_ids))

      case f: FileSearchResourcesResponse =>
        Json.obj("file_search" -> Json.obj("vector_store_ids" -> f.vector_store_ids))
    }.foldLeft(Json.obj())(_ ++ _)
  }

  implicit lazy val assistantToolResourceCodeInterpreterResourceWrites
    : Writes[AssistantToolResource.CodeInterpreterResources] =
    Writes { c =>
      Json.obj("code_interpreter" -> Json.obj("file_ids" -> c.fileIds))
    }

  implicit lazy val assistantToolResourceFileSearchResourceWrites
    : Writes[AssistantToolResource.FileSearchResources] =
    Writes { f =>
      assert(
        f.vectorStoreIds.isEmpty || f.vectorStores.isEmpty,
        "Only one of vector_store_ids or vector_stores should be provided."
      )

      val vectorStoreIdsJson =
        if (f.vectorStoreIds.nonEmpty) Json.obj("vector_store_ids" -> f.vectorStoreIds)
        else Json.obj()

      val vectorStoresJson =
        if (f.vectorStores.nonEmpty) Json.obj("vector_stores" -> f.vectorStores)
        else Json.obj()

      Json.obj("file_search" -> (vectorStoreIdsJson ++ vectorStoresJson))
    }

  implicit lazy val assistantToolResourceWrites: Writes[AssistantToolResource] = Writes {
    case AssistantToolResource(Some(codeInterpreter), _) =>
      Json.toJson(codeInterpreter)(assistantToolResourceCodeInterpreterResourceWrites)
    case AssistantToolResource(_, Some(fileSearch)) =>
      Json.toJson(fileSearch)(assistantToolResourceFileSearchResourceWrites)
    case _ => Json.obj()
  }

  implicit lazy val codeInterpreterResourcesReads
    : Reads[AssistantToolResource.CodeInterpreterResources] = {
    implicit val config: JsonConfiguration = JsonConfiguration(JsonNaming.SnakeCase)
    Json.reads[AssistantToolResource.CodeInterpreterResources]
  }

  implicit lazy val fileSearchResourcesReads
    : Reads[AssistantToolResource.FileSearchResources] = {
    JsonConfiguration(JsonNaming.SnakeCase)

    (
      (__ \ "vector_store_ids").readNullable[Seq[String]].map(_.getOrElse(Seq.empty)) and
        (__ \ "vector_stores")
          .readNullable[Seq[AssistantToolResource.VectorStore]]
          .map(_.getOrElse(Seq.empty))
    )(AssistantToolResource.FileSearchResources.apply _)
  }

  implicit lazy val assistantToolResourceReads: Reads[AssistantToolResource] = (
    (__ \ "code_interpreter").readNullable[AssistantToolResource.CodeInterpreterResources] and
      (__ \ "file_search").readNullable[AssistantToolResource.FileSearchResources]
  )(
    (
      codeInterpreter,
      fileSearch
    ) => AssistantToolResource(codeInterpreter, fileSearch)
  )

  implicit lazy val threadAndRunCodeInterpreterResourceWrites
    : Writes[ThreadAndRunToolResource.CodeInterpreterResource] = {
    implicit val config: JsonConfiguration = JsonConfiguration(JsonNaming.SnakeCase)
    Json.writes[ThreadAndRunToolResource.CodeInterpreterResource]
  }

  implicit lazy val threadAndRunCodeInterpreterResourceReads
    : Reads[ThreadAndRunToolResource.CodeInterpreterResource] = {
    implicit val config: JsonConfiguration = JsonConfiguration(JsonNaming.SnakeCase)
    Json.reads[ThreadAndRunToolResource.CodeInterpreterResource]
  }

  implicit lazy val threadAndRunFileSearchResourceWrites
    : Writes[ThreadAndRunToolResource.FileSearchResource] =
    Json.writes[ThreadAndRunToolResource.FileSearchResource]

  implicit lazy val threadAndRunFileSearchResourceReads
    : Reads[ThreadAndRunToolResource.FileSearchResource] =
    Json.reads[ThreadAndRunToolResource.FileSearchResource]

  implicit lazy val threadAndRunToolResourceWrites: Writes[ThreadAndRunToolResource] = {
    implicit val config: JsonConfiguration = JsonConfiguration(JsonNaming.SnakeCase)
    Json.writes[ThreadAndRunToolResource]
  }

  implicit lazy val threadReads: Reads[Thread] =
    (
      (__ \ "id").read[String] and
        (__ \ "created_at").read[ju.Date] and
        (__ \ "tool_resources")
          .read[Seq[AssistantToolResourceResponse]]
          .orElse(Reads.pure(Nil)) and
        (__ \ "metadata").read[Map[String, String]].orElse(Reads.pure(Map()))
    )(Thread.apply _)

  implicit val fileIdFormat: Format[FileId] = Format(
    Reads.StringReads.map(FileId.apply),
    Writes[FileId](fileId => JsString(fileId.file_id))
  )

  implicit lazy val threadMessageContentTypeFormat: Format[ThreadMessageContentType] =
    enumFormat[ThreadMessageContentType](
      ThreadMessageContentType.image_file,
      ThreadMessageContentType.text
    )

  implicit lazy val fileAnnotationTypeFormat: Format[FileAnnotationType] =
    enumFormat[FileAnnotationType](
      FileAnnotationType.file_citation,
      FileAnnotationType.file_path
    )

  implicit lazy val fileAnnotationFormat: Format[FileAnnotation] =
    Json.format[FileAnnotation]

  implicit lazy val fileCitationFormat: Format[FileCitation] =
    Json.format[FileCitation]

  implicit lazy val threadMessageTextFormat: Format[ThreadMessageText] =
    Json.format[ThreadMessageText]

  implicit lazy val threadMessageContentFormat: Format[ThreadMessageContent] =
    Json.format[ThreadMessageContent]

  implicit lazy val threadFullMessageReads: Reads[ThreadFullMessage] =
    (
      (__ \ "id").read[String] and
        (__ \ "created_at").read[ju.Date] and
        (__ \ "thread_id").read[String] and
        (__ \ "role").read[ChatRole].orElse(Reads.pure(ChatRole.User)) and
        (__ \ "content").read[Seq[ThreadMessageContent]].orElse(Reads.pure(Nil)) and
        (__ \ "assistant_id").readNullable[String] and
        (__ \ "run_id").readNullable[String] and
        (__ \ "attachments").read[Seq[Attachment]].orElse(Reads.pure(Nil)) and
        (__ \ "metadata").read[Map[String, String]].orElse(Reads.pure(Map()))
    )(ThreadFullMessage.apply _)

  implicit lazy val threadFullMessageWrites: Writes[ThreadFullMessage] =
    Json.writes[ThreadFullMessage]

  implicit lazy val threadMessageFileFormat: Format[ThreadMessageFile] =
    Json.format[ThreadMessageFile]

  implicit lazy val assistantToolResourceVectorStoreFormat
    : Format[AssistantToolResource.VectorStore] = {
    implicit val stringStringMapFormat: Format[Map[String, String]] =
      JsonUtil.StringStringMapFormat
    (
      (__ \ "file_ids").format[Seq[FileId]] and
        (__ \ "metadata").format[Map[String, String]] and
        (__ \ "chunking_strategy").formatNullable[ChunkingStrategy]
    )(
      AssistantToolResource.VectorStore.apply,
      unlift(AssistantToolResource.VectorStore.unapply)
    )
  }

  implicit lazy val codeInterpreterResourcesResponseFormat
    : Format[CodeInterpreterResourcesResponse] =
    Json.format[CodeInterpreterResourcesResponse]

  implicit lazy val fileSearchResourcesResponseFormat: Format[FileSearchResourcesResponse] =
    Json.format[FileSearchResourcesResponse]

  implicit lazy val responseFormatFormat: Format[ResponseFormat] = {
    def error(json: JsValue) = JsError(
      s"Expected String response, JSON Object response, or Text response format, but got $json"
    )

    Format(
      Reads {
        case JsString("auto") => JsSuccess(StringResponse)
        case JsObject(fields) =>
          fields
            .get("type")
            .map {
              case JsString("json_object") => JsSuccess(JsonObjectResponse)
              case JsString("text")        => JsSuccess(TextResponse)
              case json                    => error(json)
            }
            .getOrElse(error(JsObject(fields)))
        case json => error(json)
      },
      Writes {
        case StringResponse     => JsString("auto")
        case JsonObjectResponse => Json.obj("type" -> "json_object")
        case TextResponse       => Json.obj("type" -> "text")
      }
    )
  }

  implicit lazy val attachmentFormat: Format[Attachment] = (
    (__ \ "file_id").formatNullable[FileId] and
      (__ \ "tools").format[Seq[MessageAttachmentTool]]
  )(Attachment.apply, unlift(Attachment.unapply))

  implicit lazy val assistantReads: Reads[Assistant] = (
    (__ \ "id").read[String] and
      (__ \ "created_at").read[ju.Date] and
      (__ \ "name").readNullable[String] and
      (__ \ "description").readNullable[String] and
      (__ \ "model").read[String] and
      (__ \ "instructions").readNullable[String] and
      (__ \ "tools").read[Seq[AssistantTool]] and
      (__ \ "tool_resources")
        .read[Seq[AssistantToolResourceResponse]]
        .orElse(Reads.pure(Nil)) and
      (__ \ "metadata").read[Map[String, String]].orElse(Reads.pure(Map())) and
      (__ \ "temperature").readNullable[Double].orElse(Reads.pure(None)) and
      (__ \ "top_p").readNullable[Double].orElse(Reads.pure(None)) and
      (__ \ "response_format").read[ResponseFormat]
  )(Assistant.apply _)

//  implicit lazy val assistantWrites: Writes[Assistant] =
//    Json.writes[Assistant]

  implicit lazy val batchEndPointFormat: Format[BatchEndpoint] = enumFormat[BatchEndpoint](
    BatchEndpoint.`/v1/chat/completions`,
    BatchEndpoint.`/v1/embeddings`
  )

  implicit lazy val completionWindowFormat: Format[CompletionWindow] =
    enumFormat[CompletionWindow](
      CompletionWindow.`24h`
    )

  implicit lazy val batchProcessingErrorFormat: Format[BatchProcessingError] =
    Json.format[BatchProcessingError]
  implicit lazy val batchProcessingErrorsFormat: Format[BatchProcessingErrors] =
    Json.format[BatchProcessingErrors]
  implicit lazy val batchFormat: Format[Batch] = Json.format[Batch]
  implicit lazy val batchInputFormat: Format[BatchRow] = Json.format[BatchRow]

  implicit lazy val chatCompletionBatchResponseFormat: Format[ChatCompletionBatchResponse] =
    Json.format[ChatCompletionBatchResponse]
  implicit lazy val embeddingBatchResponseFormat: Format[EmbeddingBatchResponse] =
    Json.format[EmbeddingBatchResponse]

  implicit lazy val batchResponseFormat: Format[BatchResponse] = {
    val reads: Reads[BatchResponse] = Reads { json =>
      chatCompletionBatchResponseFormat
        .reads(json)
        .orElse(embeddingBatchResponseFormat.reads(json))
    }

    val writes: Writes[BatchResponse] = Writes {
      case chatCompletionResponse: ChatCompletionResponse =>
        chatCompletionResponseFormat.writes(chatCompletionResponse)
      case embeddingResponse: EmbeddingResponse =>
        embeddingFormat.writes(embeddingResponse)
    }

    Format(reads, writes)
  }

  implicit lazy val batchErrorFormat: Format[BatchError] = Json.format[BatchError]
  implicit lazy val createBatchResponseFormat: Format[CreateBatchResponse] =
    Json.format[CreateBatchResponse]
  implicit lazy val createBatchResponsesFormat: Format[CreateBatchResponses] =
    Json.format[CreateBatchResponses]

  implicit lazy val fileCountsFormat: Format[FileCounts] = {
    implicit val config: JsonConfiguration = JsonConfiguration(SnakeCase)
    Json.format[FileCounts]
  }

  implicit lazy val vectorStoreFormat: Format[VectorStore] =
    Json.format[VectorStore]

  implicit lazy val vectorStoreFileFormat: Format[VectorStoreFile] = {
    implicit val config: JsonConfiguration = JsonConfiguration(SnakeCase)
    Json.format[VectorStoreFile]
  }

  implicit lazy val vectorStoreFileStatusFormat: Format[VectorStoreFileStatus] = {
    import VectorStoreFileStatus._
    enumFormat(Cancelled, Completed, InProgress, Failed)
  }

  implicit lazy val lastErrorFormat: Format[LastError] = Json.format[LastError]
  implicit lazy val lastErrorCodeFormat: Format[LastErrorCode] = {
    import LastErrorCode._
    snakeEnumFormat(ServerError, RateLimitExceeded)
  }
  implicit lazy val chunkingStrategyAutoFormat
    : Format[ChunkingStrategy.AutoChunkingStrategy.type] =
    Json.format[ChunkingStrategy.AutoChunkingStrategy.type]
  implicit lazy val chunkingStrategyStaticFormat
    : Format[ChunkingStrategy.StaticChunkingStrategy.type] =
    Json.format[ChunkingStrategy.StaticChunkingStrategy.type]

  val chunkingStrategyFormatReads: Reads[ChunkingStrategy] =
    (
      (__ \ "max_chunk_size_tokens").readNullable[Int] and
        (__ \ "chunk_overlap_tokens").readNullable[Int]
    )(
      (
        maxChunkSizeTokens: Option[Int],
        chunkOverlapTokens: Option[Int]
      ) => StaticChunkingStrategy(maxChunkSizeTokens, chunkOverlapTokens)
    )

  implicit lazy val chunkingStrategyFormat: Format[ChunkingStrategy] = {
    val reads: Reads[ChunkingStrategy] = Reads { json =>
      import ChunkingStrategy._
      (json \ "type").validate[String].flatMap {
        case "auto" => JsSuccess(AutoChunkingStrategy)
        case "static" =>
          (json.validate[ChunkingStrategy](chunkingStrategyFormatReads))
        case "" => JsSuccess(AutoChunkingStrategy)
        case _  => JsError("Unknown chunking strategy type")
      }
    }

    val writes: Writes[ChunkingStrategy] = Writes {
      case ChunkingStrategy.AutoChunkingStrategy => Json.obj("type" -> "auto")
      case ChunkingStrategy.StaticChunkingStrategy(maxChunkSizeTokens, chunkOverlapTokens) =>
        Json.obj(
          "type" -> "static",
          "max_chunk_size_tokens" -> maxChunkSizeTokens,
          "chunk_overlap_tokens" -> chunkOverlapTokens
        )
    }

    Format(reads, writes)
  }

  implicit lazy val runReasonFormat: Format[Run.Reason] = Json.format[Run.Reason]

  implicit lazy val lastRunErrorCodeFormat: Format[Run.LastErrorCode] = {
    import Run.LastErrorCode._
    snakeEnumFormat(ServerError, RateLimitExceeded, InvalidPrompt)
  }

  implicit lazy val truncationStrategyTypeFormat: Format[Run.TruncationStrategyType] = {
    import Run.TruncationStrategyType._
    snakeEnumFormat(Auto, LastMessages)
  }

  implicit lazy val runStatusFormat: Format[RunStatus] = {
    import RunStatus._
    snakeEnumFormat(
      Queued,
      InProgress,
      RequiresAction,
      Cancelling,
      Cancelled,
      Failed,
      Completed,
      Incomplete,
      Expired
    )
  }

  implicit lazy val runFormat: Format[Run] = Json.format[Run]

  implicit lazy val functionToolFormat: Format[RunTool.FunctionTool] =
    Json.format[RunTool.FunctionTool]

  implicit lazy val runToolFormat: Format[RunTool] = {
    val runToolWrites: Writes[RunTool] = Writes {
      case RunTool.CodeInterpreterTool => Json.obj("type" -> "code_interpreter")
      case RunTool.FileSearchTool      => Json.obj("type" -> "file_search")
      case RunTool.FunctionTool(name) =>
        Json.obj("type" -> "function", "function" -> Json.obj("name" -> name))
    }

    val runToolReads: Reads[RunTool] = Reads { json =>
      (json \ "type").validate[String].flatMap {
        case "code_interpreter" => JsSuccess(RunTool.CodeInterpreterTool)
        case "file_search"      => JsSuccess(RunTool.FileSearchTool)
        case "function" =>
          (json \ "function" \ "name").validate[String].map(RunTool.FunctionTool.apply)
        case _ => JsError("Unknown type")
      }
    }

    Format(runToolReads, runToolWrites)
  }

//  implicit lazy val forcableToolFormat: Format[ForcableTool] = {
//    val reades: Reads[ForcableTool] = Reads { json =>
//      (json \ "type").validate[String].flatMap {
//        case "code_interpreter" => JsSuccess(CodeInterpreterSpec)
//        case "file_search"      => JsSuccess(FileSearchSpec)
//        case "function"         => json.validate[FunctionSpec]
//        case unsupportedType =>
//          JsError(s"Unsupported type of a forceable tool: $unsupportedType")
//      }
//    }
//
//    val writes: Writes[ForcableTool] = Writes {
//      case CodeInterpreterSpec => Json.obj("type" -> "code_interpreter")
//      case FileSearchSpec      => Json.obj("type" -> "file_search")
//      case functionTool: FunctionSpec =>
//        Json.toJson(functionTool).as[JsObject] + ("type" -> JsString("function"))
//    }
//
//    Format(reades, writes)
//  }

  implicit val toolChoiceFormat: Format[ToolChoice] = {
    import ToolChoice._

    val reads: Reads[ToolChoice] = Reads { json =>
      json.validate[String].flatMap {
        case "none"     => JsSuccess(None)
        case "auto"     => JsSuccess(Auto)
        case "required" => JsSuccess(Required)
        case _          => runToolFormat.reads(json).map(EnforcedTool.apply)
      }
    }

    val writes: Writes[ToolChoice] = Writes {
      case None                  => JsString("none")
      case Auto                  => JsString("auto")
      case Required              => JsString("required")
      case EnforcedTool(runTool) => runToolFormat.writes(runTool)
    }

    Format(reads, writes)
  }

  implicit lazy val runResponseFormat: Format[RunResponse] = Json.format[RunResponse]

  implicit lazy val toolCallFormat: Format[ToolCall] = Json.format[ToolCall]
  implicit lazy val submitToolOutputsFormat: Format[SubmitToolOutputs] =
    Json.format[SubmitToolOutputs]
  implicit lazy val requiredActionFormat: Format[RequiredAction] = Json.format[RequiredAction]

//  implicit lazy val runStepLastErrorFormat: Format[RunStep.LastError] =
//    Json.format[RunStep.LastError]
//
//  implicit lazy val runStepLastErrorCodeFormat: Format[RunStep.LastErrorCode] = {
//    import RunStep.LastErrorCode._
//    snakeEnumFormat[RunStep.LastErrorCode](ServerError, RateLimitExceeded)
//  }
//
//  implicit lazy val runStepLastErrorFormat: Format[RunStep.LastError] = {
//    format[RunStep.LastError]
//  }

  implicit lazy val runStepFormat: Format[RunStep] = {
    implicit val jsonConfig: JsonConfiguration = JsonConfiguration(SnakeCase)
    Json.format[RunStep]
  }

  implicit val messageCreationReads: Reads[MessageCreation] =
    (__ \ "message_creation" \ "message_id").read[String].map(MessageCreation.apply)

  implicit val messageCreationWrites: Writes[MessageCreation] = Writes { messageCreation =>
    Json.obj("message_creation" -> Json.obj("message_id" -> messageCreation.messageId))
  }

  implicit val messageCreationFormat: Format[MessageCreation] =
    Format(messageCreationReads, messageCreationWrites)

  implicit val toolCallsFormat: Format[ToolCalls] = Json.format[ToolCalls]

  implicit val stepDetailFormat: Format[StepDetail] = {
    JsonConfiguration(SnakeCase)

    implicit val stepDetailReads: Reads[StepDetail] = Reads[StepDetail] { json =>
      (json \ "type").as[String] match {
        case "message_creation" => messageCreationFormat.reads(json)
        case "tool_calls"       => toolCallsFormat.reads(json)
      }
    }

    implicit val stepDetailWrites: Writes[StepDetail] = Writes[StepDetail] {
      case mc: MessageCreation =>
        messageCreationFormat.writes(mc).as[JsObject] + ("type" -> JsString("MessageCreation"))
      case tc: ToolCalls =>
        toolCallsFormat.writes(tc).as[JsObject] + ("type" -> JsString("ToolCalls"))
    }

    Format(stepDetailReads, stepDetailWrites)
  }

  implicit lazy val truncationStrategyWrites: Writes[TruncationStrategy] =
    Json.format[TruncationStrategy]

  implicit lazy val threadWrites: Writes[Thread] = Json.writes[Thread]

  implicit lazy val threadAndRunRoleWrites: Writes[ThreadAndRunRole] =
    Writes {
      case ChatRole.Assistant => JsString("assistant")
      case ChatRole.User      => JsString("user")
    }

  implicit lazy val theadAndRunImageFileDetailsWrites
    : Writes[ThreadAndRun.Content.ContentBlock.ImageFileDetail] = Writes {
    case ImageDetail.Low  => JsString("low")
    case ImageDetail.High => JsString("high")
  }

  implicit lazy val threadAndRunContentBlockWrites
    : Writes[ThreadAndRun.Content.ContentBlock] = {
    JsonUtil.StringAnyMapFormat
    Writes {
      case ThreadAndRun.Content.ContentBlock.TextBlock(text) =>
        Json.toJson("type" -> "text", "text" -> text)
      case ThreadAndRun.Content.ContentBlock.ImageFileBlock(fileId, detail) =>
        Json.toJson(
          "type" -> "image_file",
          "image_file" -> Json.obj("file_id" -> fileId, "detail" -> Json.toJson(detail))
        )
    }
  }

  implicit lazy val threadAndRunContentWrites: Writes[ThreadAndRun.Content] = Writes {
    case ThreadAndRun.Content.SingleString(text)  => JsString(text)
    case ThreadAndRun.Content.ContentBlocks(tool) => JsArray(tool.map(Json.toJson(_)))
  }

  implicit lazy val theadAndRunMessageWrites: Writes[ThreadAndRun.Message] = {
    implicit val mapFormat = JsonUtil.StringAnyMapFormat
    Writes { case message =>
      Json.obj(
        "content" -> Json.toJson(message.content),
        "role" -> Json.toJson(message.role),
        "attachments" -> Json.toJson(message.attachments),
        "metadata" -> Json.toJson(message.metadata)
      )
    }
  }

  implicit lazy val threadAndRunWrites: Writes[ThreadAndRun] = {
    // snake case naming strategy
    implicit val config: JsonConfiguration = JsonConfiguration(SnakeCase)
    implicit val mapFormat = JsonUtil.StringAnyMapFormat
    Json.writes[ThreadAndRun]
  }

  implicit lazy val jsonTypeFormat: Format[JsonType] = enumFormat[JsonType](
    JsonType.Object,
    JsonType.String,
    JsonType.Number,
    JsonType.Integer,
    JsonType.Boolean,
    JsonType.Null,
    JsonType.Array
  )

  //     implicit val config = JsonConfiguration(optionHandlers = OptionHandlers.WritesNull)

  def jsonSchemaWrites(config: Option[JsonConfiguration]): Writes[JsonSchema] = {
    implicit val implConfig: JsonConfiguration = config.getOrElse(JsonConfiguration())

    implicit val stringWrites = Json.writes[JsonSchema.String]
    implicit val numberWrites = Json.writes[JsonSchema.Number]
    implicit val integerWrites = Json.writes[JsonSchema.Integer]
    implicit val booleanWrites = Json.writes[JsonSchema.Boolean]

    def withDescription(
      json: JsObject,
      description: Option[String]
    ): JsObject =
      description.fold(json)(desc => json + ("description" -> toJson(desc)))

    def withoutEmptyEnum(json: JsObject): JsObject =
      if ((json \ "enum").asOpt[JsArray].exists(_.value.isEmpty))
        json - "enum"
      else
        json

    def writesAux(o: JsonSchema): JsObject =
      o match {
        case union: JsonSchema.AnyOf =>
          withDescription(
            Json.obj("anyOf" -> JsArray(union.schemas.map(writesAux))),
            union.description
          )

        case typed: JsonSchema.Typed =>
          writesTyped(typed) ++ Json.obj("type" -> typed.`type`.toString)

        // a schema as written goes out as it is
        case raw: JsonSchema.Raw =>
          raw.json
      }

    def writesTyped(o: JsonSchema.Typed): JsObject =
      o match {
        case c: JsonSchema.String =>
          withoutEmptyEnum(Json.toJsObject(c))

        case c: JsonSchema.Number =>
          withoutEmptyEnum(Json.toJsObject(c))

        case c: JsonSchema.Integer =>
          withoutEmptyEnum(Json.toJsObject(c))

        case c: JsonSchema.Boolean =>
          Json.toJsObject(c)

        case _: JsonSchema.Null =>
          Json.obj()

        case c: JsonSchema.Object =>
          val baseObj = Json.obj(
            "properties" -> JsObject(
              c.properties.map { case (key, value) => (key, writesAux(value)) }
            ),
            "required" -> c.required
          )

          val withAdditional = c.additionalProperties match {
            case Some(value) => baseObj + ("additionalProperties" -> toJson(value))
            case None        => baseObj
          }

          withDescription(withAdditional, c.description)

        case c: JsonSchema.Array =>
          withDescription(Json.obj("items" -> writesAux(c.items)), c.description)
      }

    (o: JsonSchema) => writesAux(o)
  }

  implicit lazy val jsonSchemaWrites: Writes[JsonSchema] = jsonSchemaWrites(None)

  implicit lazy val jsonSchemaReads: Reads[JsonSchema] = new Reads[JsonSchema] {
    implicit val stringReads: Reads[JsonSchema.String] = (
      (__ \ "description").readNullable[String] and
        (__ \ "enum").readWithDefault[Seq[String]](Nil)
    )(JsonSchema.String.apply _)

    implicit val numberReads: Reads[JsonSchema.Number] = (
      (__ \ "description").readNullable[String] and
        (__ \ "minimum").readNullable[Double] and
        (__ \ "maximum").readNullable[Double] and
        (__ \ "enum").readWithDefault[Seq[Double]](Nil)
    )(JsonSchema.Number.apply _)

    implicit val integerReads: Reads[JsonSchema.Integer] = (
      (__ \ "description").readNullable[String] and
        (__ \ "minimum").readNullable[Long] and
        (__ \ "maximum").readNullable[Long] and
        (__ \ "enum").readWithDefault[Seq[Long]](Nil)
    )(JsonSchema.Integer.apply _)
    implicit val booleanReads: Reads[JsonSchema.Boolean] = Json.reads[JsonSchema.Boolean]
    //    implicit val nullReads = Json.reads[JsonSchema.Null]

    def readsAux(o: JsValue): JsResult[JsonSchema] =
      o match {
        case obj: JsObject =>
          ((obj \ "anyOf").toOption, (obj \ "type").toOption) match {
            // as written
            case (Some(JsArray(branches)), _) =>
              sequence(branches.toSeq.map(readsAux))
                .map(JsonSchema.AnyOf(_, (obj \ "description").asOpt[String]))

            // several types: one branch per type, the description on the union
            case (None, Some(JsArray(types))) =>
              val branches = types.toSeq.map { tpe =>
                // a value of another type in an enum (e.g. a nullable enum's null) is dropped
                val enumOfType =
                  (obj \ "enum").asOpt[JsArray].fold(obj - "description") { values =>
                    (obj - "description") + ("enum" -> JsArray(
                      values.value.filter(v => jsonTypeOf(v).contains(tpe))
                    ))
                  }
                readsTyped(enumOfType + ("type" -> tpe))
              }

              sequence(branches).map { schemas =>
                val description = (obj \ "description").asOpt[String]
                schemas match {
                  case Seq(single) => JsonSchema.withDescription(single, description)
                  case _           => JsonSchema.AnyOf(schemas, description)
                }
              }

            case _ => readsTyped(o)
          }

        case _ => readsTyped(o)
      }

    // all the schemas, or the first failure
    def sequence(results: Seq[JsResult[JsonSchema]]): JsResult[Vector[JsonSchema]] =
      results.foldLeft(JsSuccess(Vector.empty[JsonSchema]): JsResult[Vector[JsonSchema]]) {
        (
          acc,
          result
        ) => acc.flatMap(done => result.map(done :+ _))
      }

    // the JSON type names a value is valid for
    def jsonTypeOf(value: JsValue): Seq[JsValue] =
      value match {
        case JsNull                         => Seq(JsString("null"))
        case _: JsString                    => Seq(JsString("string"))
        case _: JsBoolean                   => Seq(JsString("boolean"))
        case n: JsNumber if n.value.isWhole => Seq(JsString("integer"), JsString("number"))
        case _: JsNumber                    => Seq(JsString("number"))
        case _: JsArray                     => Seq(JsString("array"))
        case _: JsObject                    => Seq(JsString("object"))
      }

    def readsTyped(o: JsValue): JsResult[JsonSchema] = {
      (o \ "type")
        .asOpt[JsonType]
        .map {
          case JsonType.String =>
            Json.fromJson[JsonSchema.String](o)

          case JsonType.Number =>
            Json.fromJson[JsonSchema.Number](o)

          case JsonType.Integer =>
            Json.fromJson[JsonSchema.Integer](o)

          case JsonType.Boolean =>
            Json.fromJson[JsonSchema.Boolean](o)

          case JsonType.Null =>
            JsSuccess(JsonSchema.Null())

          case JsonType.Object =>
            (o \ "properties")
              .asOpt[JsObject]
              .map { propertiesJson =>
                // in their order (a Map would reorder more than four)
                val propertiesResults = propertiesJson.fields.map { case (key, jsValue) =>
                  (key, readsAux(jsValue))
                }

                val propertiesErrors = propertiesResults.collect { case (_, JsError(errors)) =>
                  errors
                }
                val properties = propertiesResults.collect { case (key, JsSuccess(value, _)) =>
                  (key, value)
                }

                val required = (o \ "required").asOpt[Seq[String]].getOrElse(Nil)
                val additionalProperties = (o \ "additionalProperties").asOpt[Boolean]
                val description = (o \ "description").asOpt[String]

                if (propertiesErrors.isEmpty)
                  JsSuccess(
                    JsonSchema.Object(
                      properties.toSeq,
                      required,
                      additionalProperties,
                      description
                    )
                  )
                else
                  JsError(propertiesErrors.reduce(_ ++ _))
              }
              .getOrElse(
                JsError("Object schema must have a 'properties' field.")
              )

          case JsonType.Array =>
            (o \ "items")
              .asOpt[JsObject]
              .map { itemsJson =>
                val description = (o \ "description").asOpt[String]
                readsAux(itemsJson).map { items =>
                  JsonSchema.Array(items, description)
                }
              }
              .getOrElse(
                JsError("Array schema must have an 'items' field.")
              )
        }
        .getOrElse(
          JsError("Schema must have a 'type' field.")
        )
    }

    override def reads(json: JsValue): JsResult[JsonSchema] = readsAux(json)
  }

  implicit lazy val jsonSchemaFormat: Format[JsonSchema] =
    Format(jsonSchemaReads, jsonSchemaWrites)

  implicit lazy val eitherJsonSchemaReads: Reads[Either[JsonSchema, Map[String, Any]]] = {
    implicit val stringAnyMapFormat: Format[Map[String, Any]] =
      JsonUtil.StringAnyMapFormat

    Reads[Either[JsonSchema, Map[String, Any]]] { (json: JsValue) =>
      json
        .validate[JsonSchema]
        .map(Left(_))
        .orElse(
          json.validate[Map[String, Any]].map(Right(_))
        )
    }
  }

  implicit lazy val eitherJsonSchemaWrites: Writes[Either[JsonSchema, Map[String, Any]]] = {
    implicit val stringAnyMapFormat: Format[Map[String, Any]] =
      JsonUtil.StringAnyMapFormat

    Writes[Either[JsonSchema, Map[String, Any]]] {
      case Left(schema) => Json.toJson(schema)
      case Right(map)   => Json.toJson(map)
    }
  }

  implicit lazy val eitherJsonSchemaFormat: Format[Either[JsonSchema, Map[String, Any]]] =
    Format(eitherJsonSchemaReads, eitherJsonSchemaWrites)

  implicit val jsonSchemaDefFormat: Format[JsonSchemaDef] = Json.format[JsonSchemaDef]

  /**
   * Wraps an OFormat with type field handling for classes extending HasType. Automatically
   * adds the `type` field during serialization and validates it during deserialization.
   *
   * @param format
   *   The underlying OFormat to wrap
   * @tparam T
   *   The type extending HasType
   * @return
   *   A Format that handles type field serialization and validation
   */
  def formatWithType[T <: HasType](format: OFormat[T]): OFormat[T] =
    TypeJsonWrapper(format)
}
