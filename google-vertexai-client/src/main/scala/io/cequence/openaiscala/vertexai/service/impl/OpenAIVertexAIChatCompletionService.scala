package io.cequence.openaiscala.vertexai.service.impl

import io.cequence.openaiscala.service.RawJsonSchemas
import io.cequence.openaiscala.domain.settings.{ToolChoiceMode, ToolChoiceSettingsOps}
import io.cequence.wsclient.stream.AsyncCall

import io.cequence.openaiscala.domain.settings.ToolApprovalSettingsOps
import com.google.cloud.vertexai.VertexAI
import com.google.cloud.vertexai.api.{GenerateContentResponse, GenerationConfig}
import com.google.cloud.vertexai.generativeai.GenerativeModel
import com.google.auth.oauth2.GoogleCredentials
import com.google.protobuf.util.JsonFormat
import com.typesafe.scalalogging.Logger
import io.cequence.openaiscala.OpenAIScalaClientException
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
  ChatRole,
  FunctionCallSpec,
  JsonSchema
}
import io.cequence.openaiscala.domain.response.{ChatChunk, PromptTokensDetails, UsageInfo}
import io.cequence.openaiscala.vertexai.domain.{
  BatchJobInput,
  BatchJobOutput,
  BatchPredictionJob,
  CreateBatchPredictionJobSettings,
  JobState
}
import io.cequence.openaiscala.vertexai.service.VertexAIBatchSupport
import io.cequence.wsclient.stream.AsyncStream
import org.slf4j.LoggerFactory
import play.api.libs.json.{JsArray, JsObject, JsValue, Json}
import io.cequence.openaiscala.domain.AssistantTool.FunctionTool
import io.cequence.openaiscala.domain.response.{
  ChatCompletionChoiceChunkInfo,
  ChatCompletionChoiceInfo,
  ChatCompletionChunkResponse,
  ChatCompletionResponse,
  ChatToolCompletionChoiceInfo,
  ChatToolCompletionResponse,
  ChunkMessageSpec
}
import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettings
import io.cequence.openaiscala.service.{
  CancellableCalls,
  OpenAIChatCompletionBatchService,
  OpenAIChatCompletionService,
  OpenAIChatCompletionStreamedServiceExtra,
  ProducedReasoning
}
import io.cequence.openaiscala.vertexai.domain.{
  FunctionDeclaration => VertexAIFunctionDeclaration,
  Schema => VertexAISchema,
  SchemaType => VertexAISchemaType,
  Tool => VertexAITool
}
import io.cequence.openaiscala.vertexai.domain.settings.{
  FunctionCallingMode,
  ToolConfig,
  CreateChatCompletionSettingsOps
}
import CreateChatCompletionSettingsOps._

import com.google.api.core.{ApiFuture, ApiFutureCallback, ApiFutures}

import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicReference
import scala.collection.convert.ImplicitConversions.`list asScalaBuffer`
import scala.collection.convert.ImplicitConversions.`seq AsJavaList`
import scala.concurrent.{ExecutionContext, Future, Promise}

private[service] class OpenAIVertexAIChatCompletionService(
  underlying: VertexAI,
  batchSupport: Option[VertexAIBatchSupport] = None
)(
  implicit executionContext: ExecutionContext
) extends OpenAIChatCompletionService
    with OpenAIChatCompletionStreamedServiceExtra
    with OpenAIChatCompletionBatchService {

  private val logger: Logger = Logger(LoggerFactory.getLogger(this.getClass))

  // the thoughts this service returned - the only carried reasoning sent back, see
  // ProducedReasoning
  private val producedReasoning = ProducedReasoning.of(underlying)

  // label riding on every batch request line so results (returned in no particular order)
  // can be matched back to requests
  private val customIdLabel = "custom_id"

  private lazy val gcsStorage = new GcsBatchStorage(
    GoogleCredentials.getApplicationDefault.createScoped(
      "https://www.googleapis.com/auth/cloud-platform"
    )
  )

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
      ToolApprovalSettingsOps.refusingDecisionsCall(settings, "The Vertex AI adapter") {
        val model = createModel(messages, settings, requestedThoughts(settings))

        sdkCall(
          model.generateContentAsync(
            toNonSystemVertexAI(
              messages.filter(message =>
                message.role != ChatRole.System && message.role != ChatRole.Developer
              ),
              producedReasoning.contains
            )
          )
        ).map { response =>
          val openAIResponse = toOpenAI(response, settings.model)
          openAIResponse.choices.foreach(choice =>
            producedReasoning.remember(choice.reasoning)
          )
          openAIResponse
        }.mapError(toOpenAIException)
      }
    }

  override def createChatToolCompletion(
    messages: Seq[BaseMessage],
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String],
    settings: CreateChatCompletionSettings
  ): Future[ChatToolCompletionResponse] =
    createChatToolCompletionCall(messages, tools, responseToolChoice, settings).toFuture

  override def createChatToolCompletionCall(
    messages: Seq[BaseMessage],
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String],
    settings: CreateChatCompletionSettings
  ): AsyncCall[ChatToolCompletionResponse] =
    AsyncCall.defer {
      ToolApprovalSettingsOps.refusingDecisionsCall(settings, "The Vertex AI adapter") {
        val model = createModel(
          messages,
          toVertexAIToolSettings(tools, responseToolChoice, settings),
          requestedThoughts(settings)
        )

        sdkCall(
          model.generateContentAsync(
            toNonSystemVertexAI(
              messages.filter(message =>
                message.role != ChatRole.System && message.role != ChatRole.Developer
              ),
              producedReasoning.contains
            )
          )
        ).map { response =>
          toOpenAIToolResponse(response, settings.model)
        }.mapError(toOpenAIException)
      }
    }

  // a sync call asks for thoughts (its reply's reasoning) only when told to
  private def requestedThoughts(settings: CreateChatCompletionSettings): Boolean =
    settings.vertexAIIncludeThoughts.contains(true)

  /**
   * Adds the OpenAI function tools (as Vertex function declarations, merged with any tools
   * already set via `setVertexAITools`, e.g. Google Search or code execution) and the tool
   * config. Precedence (as in the Gemini adapter): an explicit `responseToolChoice` wins, then
   * a config set via `setVertexAIToolConfig`, then `AUTO` whenever function declarations are
   * sent.
   */
  private def toVertexAIToolSettings(
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String],
    settings: CreateChatCompletionSettings
  ): CreateChatCompletionSettings = {
    OpenAIVertexAIChatCompletionService.rejectUnsupportedTools(tools)

    val functionDeclarations = tools.collect { case ft: FunctionTool =>
      VertexAIFunctionDeclaration(
        name = ft.name,
        description = ft.description.getOrElse(""),
        parameters = Some(toVertexAISchema(ft.parameters))
      )
    }

    val existingTools = settings.getVertexAITools.getOrElse(Nil)

    val allTools =
      if (functionDeclarations.nonEmpty)
        existingTools :+ VertexAITool.FunctionDeclarations(functionDeclarations)
      else existingTools

    val toolConfig = responseToolChoice.map { name =>
      // sent even without function declarations, so the API rejects it loudly rather than
      // the forced choice being dropped silently
      if (functionDeclarations.isEmpty)
        logger.warn(
          s"Vertex AI adapter: tool choice '$name' requested but no function tools were provided"
        )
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
    }).orElse(settings.getVertexAIToolConfig)
      .orElse(
        if (functionDeclarations.isEmpty) None
        else
          Some(
            ToolConfig.FunctionCallingConfig(
              mode = Some(FunctionCallingMode.AUTO),
              allowedFunctionNames = None
            )
          )
      )

    val settingsWithTools =
      if (allTools.nonEmpty) settings.setVertexAITools(allTools) else settings

    toolConfig.map(settingsWithTools.setVertexAIToolConfig).getOrElse(settingsWithTools)
  }

  /**
   * Typed streaming: thoughts (requested by default, see `setVertexAIIncludeThoughts`), text,
   * function calls, server-side code execution, inline images and grounding are mapped to
   * [[ChatChunk]]s by [[VertexAIChatChunks.toChatChunks]]; function tools (plus any Vertex
   * tools set via `setVertexAITools`) are sent along.
   */
  override def createChatToolCompletionStreamed(
    messages: Seq[BaseMessage],
    tools: Seq[ChatCompletionTool],
    responseToolChoice: Option[String],
    settings: CreateChatCompletionSettings
  ): AsyncStream[ChatChunk] =
    ToolApprovalSettingsOps.refusingDecisionsStream(settings, "The Vertex AI adapter") {
      val model = createModel(
        messages,
        toVertexAIToolSettings(tools, responseToolChoice, settings),
        includeThoughts = settings.vertexAIIncludeThoughts.getOrElse(true)
      )

      // its thoughts, remembered as this service's: a ReasoningMessage built from the chunks
      // (ReasoningMessage.fromChunks) goes back next round as thought parts
      lazyContentStream(model, messages)
        .via(VertexAIChatChunks.toChatChunks(settings.model))
        .via(
          ProducedReasoning.remembering(producedReasoning)(block =>
            block.text.exists(_.nonEmpty) && block.id.isEmpty && block.encrypted.isEmpty
          )
        )
        .mapError(toOpenAIException)
    }

  private def toVertexAISchema(jsonSchema: JsonSchema): VertexAISchema =
    jsonSchema match {
      case raw: JsonSchema.Raw =>
        toVertexAISchema(
          RawJsonSchemas.typedWarned(raw, logger.warn(_), "Vertex AI's tool parameters")
        )

      case JsonSchema.String(description, enumVals) =>
        VertexAISchema(
          `type` = VertexAISchemaType.STRING,
          description = description,
          `enum` = if (enumVals.nonEmpty) Some(enumVals) else None
        )

      case JsonSchema.Number(description, _, _, _) =>
        VertexAISchema(`type` = VertexAISchemaType.NUMBER, description = description)

      case JsonSchema.Integer(description, _, _, _) =>
        VertexAISchema(`type` = VertexAISchemaType.INTEGER, description = description)

      case JsonSchema.Boolean(description) =>
        VertexAISchema(`type` = VertexAISchemaType.BOOLEAN, description = description)

      case JsonSchema.Null() =>
        VertexAISchema(`type` = VertexAISchemaType.TYPE_UNSPECIFIED)

      case JsonSchema.Object(properties, required, _, description) =>
        VertexAISchema(
          `type` = VertexAISchemaType.OBJECT,
          description = description,
          properties =
            if (properties.nonEmpty)
              Some(properties.map { case (k, v) => k -> toVertexAISchema(v) }.toMap)
            else None,
          required = if (required.nonEmpty) Some(required) else None
        )

      case JsonSchema.Array(items, description) =>
        VertexAISchema(
          `type` = VertexAISchemaType.ARRAY,
          description = description,
          items = Some(toVertexAISchema(items))
        )

      // a schema or null: the schema's flag, as for Gemini (see its adapter)
      case JsonSchema.Nullable(inner) =>
        toVertexAISchema(inner).copy(nullable = Some(true))

      case JsonSchema.AnyOf(schemas, description) =>
        val (nulls, others) = schemas.partition(_.isInstanceOf[JsonSchema.Null])
        VertexAISchema(
          `type` = VertexAISchemaType.TYPE_UNSPECIFIED,
          description = description,
          nullable =
            if (nulls.nonEmpty)
              Some(true)
            else
              None,
          anyOf = Some(others.map(toVertexAISchema))
        )
    }

  private def toOpenAIToolResponse(
    response: GenerateContentResponse,
    model: String
  ): ChatToolCompletionResponse = {
    val candidates = response.getCandidatesList.toSeq

    val choices = candidates.map { candidate =>
      val parts = candidate.getContent.getPartsList.toSeq

      val toolCalls = parts.filter(_.hasFunctionCall).map { part =>
        val fc = part.getFunctionCall
        val argsJson = com.google.protobuf.util.JsonFormat.printer().print(fc.getArgs)
        // Vertex FunctionCall has no server-assigned id, so synthesize a unique one
        // (function name alone collides on parallel calls to the same function).
        val callId = java.util.UUID.randomUUID().toString
        (
          callId,
          FunctionCallSpec(fc.getName, argsJson): io.cequence.openaiscala.domain.ToolCallSpec
        )
      }

      // thought summaries are the reasoning, not the answer
      val texts =
        parts.filter(p => p.hasText && p.getText.nonEmpty && !p.getThought).map(_.getText)

      val message = AssistantToolMessage(
        content = if (texts.nonEmpty) Some(texts.mkString("\n")) else None,
        name = None,
        tool_calls = toolCalls
      )

      ChatToolCompletionChoiceInfo(
        message = message,
        index = candidate.getIndex,
        finish_reason = Option(candidate.getFinishReason).map(_.toString),
        reasoning = {
          val reasoning = toReasoningMessage(candidate.getContent)
          producedReasoning.remember(reasoning)
          reasoning
        }
      )
    }

    ChatToolCompletionResponse(
      id = "vertexai",
      created = new java.util.Date(),
      model = model,
      system_fingerprint = None,
      choices = choices,
      usage = Some(toOpenAI(response.getUsageMetadata))
    )
  }

  override def createChatCompletionStreamed(
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings
  ): AsyncStream[ChatCompletionChunkResponse] =
    ToolApprovalSettingsOps.refusingDecisionsStream(settings, "The Vertex AI adapter") {
      val model = createModel(messages, settings)

      lazyContentStream(model, messages).map { response =>
        val openAIResponse = toOpenAI(response, settings.model)

        ChatCompletionChunkResponse(
          id = openAIResponse.id,
          created = openAIResponse.created,
          model = openAIResponse.model,
          system_fingerprint = openAIResponse.system_fingerprint,
          choices = openAIResponse.choices.map { info =>
            ChatCompletionChoiceChunkInfo(
              delta = ChunkMessageSpec(
                Some(ChatRole.Assistant),
                Some(info.message.content)
              ),
              index = info.index,
              finish_reason = info.finish_reason
            )
          },
          usage = openAIResponse.usage
        )
      }.mapError(toOpenAIException)
    }

  // the Vertex SDK opens the gRPC stream (and fetches credentials) inside generateContentStream
  // and reads it by blocking, so each run opens its own stream on the blocking pool and closes
  // it when the run ends, fails or is cancelled
  // one SDK call per run, cancelled (its gRPC call) when the run is - a cancellable leaf, not
  // a ws-client call (since 2.1.0)
  private def sdkCall[T](start: => ApiFuture[T]): AsyncCall[T] =
    CancellableCalls("vertexai") { () =>
      val apiFuture = start
      (toScalaFuture(apiFuture), () => { apiFuture.cancel(true); () })
    }

  // the SDK's future completes on a gRPC thread; nothing waits for it on a pool thread
  private def toScalaFuture[T](apiFuture: ApiFuture[T]): Future[T] = {
    val promise = Promise[T]()
    val sameThread: Executor = (task: Runnable) => task.run()

    ApiFutures.addCallback(
      apiFuture,
      new ApiFutureCallback[T] {
        override def onSuccess(result: T): Unit = {
          promise.trySuccess(result)
          ()
        }

        override def onFailure(error: Throwable): Unit = {
          promise.tryFailure(error)
          ()
        }
      },
      sameThread
    )
    promise.future
  }

  private def lazyContentStream(
    model: GenerativeModel,
    messages: Seq[BaseMessage]
  ): AsyncStream[GenerateContentResponse] = {
    // carried thoughts go back as on a sync call - only those this service returned
    val contents = toNonSystemVertexAI(
      messages.filter(message =>
        message.role != ChatRole.System && message.role != ChatRole.Developer
      ),
      producedReasoning.contains
    )

    AsyncStream.defer {
      // set by `open`, read by `close` - both run for this one run only
      val opened = new AtomicReference[java.util.stream.Stream[GenerateContentResponse]]()

      AsyncStream.fromBlockingIterator[GenerateContentResponse](
        open = () => {
          val responses = model.generateContentStream(contents).stream()
          opened.set(responses)
          val javaIterator = responses.iterator()
          new Iterator[GenerateContentResponse] {
            override def hasNext: Boolean = javaIterator.hasNext
            override def next(): GenerateContentResponse = javaIterator.next()
          }
        },
        close = () => Option(opened.get()).foreach(_.close())
      )
    }
  }

  private def createModel(
    messages: Seq[BaseMessage],
    settings: CreateChatCompletionSettings,
    includeThoughts: Boolean = false
  ): GenerativeModel = {
    val baseConfig = toVertexAI(settings)

    val config =
      if (includeThoughts) {
        val thinkingConfig =
          (if (baseConfig.hasThinkingConfig) baseConfig.getThinkingConfig.toBuilder
           else GenerationConfig.ThinkingConfig.newBuilder()).setIncludeThoughts(true)
        baseConfig.toBuilder.setThinkingConfig(thinkingConfig).build()
      } else baseConfig

    var modelAux = new GenerativeModel(settings.model, underlying).withGenerationConfig(config)

    // Add tools if present
    toVertexAITools(settings).foreach { tools =>
      modelAux = modelAux.withTools(`seq AsJavaList`(tools))
    }

    // Add tool config if present
    toVertexAIToolConfig(settings).foreach { toolConfig =>
      modelAux = modelAux.withToolConfig(toolConfig)
    }

    // TODO: system messages not support e.g. for gemini-1.0-pro-001
    toSystemVertexAI(messages)
      .map(
        modelAux.withSystemInstruction
      )
      .getOrElse(
        modelAux
      )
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
      withBatchSupport { support =>
        val protoPrinter = JsonFormat.printer().omittingInsignificantWhitespace()
        val batchDirName =
          s"${support.gcsPathPrefix}/batch-${java.util.UUID.randomUUID().toString}"
        val inputObjectName = s"$batchDirName/input.jsonl"

        val generationConfigJson = Json.parse(protoPrinter.print(toVertexAI(settings)))

        val lines = requests.map { request =>
          val systemInstruction = toSystemVertexAI(request.messages)
          val contents = toNonSystemVertexAI(
            request.messages.filter(message =>
              message.role != ChatRole.System && message.role != ChatRole.Developer
            )
          )

          val requestJson = JsObject(
            Seq(
              "contents" -> JsArray(
                contents.map(content => Json.parse(protoPrinter.print(content)))
              ),
              "generationConfig" -> generationConfigJson,
              "labels" -> Json.obj(customIdLabel -> request.customId)
            ) ++ systemInstruction.map(content =>
              "systemInstruction" -> Json.parse(protoPrinter.print(content))
            )
          )

          Json.obj("request" -> requestJson).toString()
        }

        for {
          // validation is run here (inside the call) rather than eagerly at the top of
          // this closure, so a failure surfaces as a failed call - not a synchronous throw that
          // would escape .recover/retry adapters
          _ <- AsyncCall.fromTry(
            scala.util.Try {
              require(requests.nonEmpty, "At least one batch request expected.")
              // custom ids ride as GCP request labels, which are restricted to [a-z0-9_-]
              require(
                requests.forall(_.customId.matches("[a-z0-9_-]{1,63}")),
                "Vertex AI batch custom ids must match [a-z0-9_-]{1,63} (GCP label-value constraints)."
              )
            }
          )

          _ <- gcsStorage.upload(support.gcsBucket, inputObjectName, lines.mkString("\n"))

          job <- support.batchService.createBatchPredictionJobCall(
            CreateBatchPredictionJobSettings(
              displayName = "openai-scala-client chat-completion batch",
              model = settings.model,
              input = BatchJobInput.Gcs(s"gs://${support.gcsBucket}/$inputObjectName"),
              output = BatchJobOutput.Gcs(s"gs://${support.gcsBucket}/$batchDirName/output")
            )
          )
        } yield toBatchInfo(job)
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
      withBatchSupport(_.batchService.getBatchPredictionJobCall(batchId).map(toBatchInfo))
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
      withBatchSupport { support =>
        for {
          job <- support.batchService.getBatchPredictionJobCall(batchId)

          outputDirectory = job.outputInfo
            .flatMap(_.gcsOutputDirectory)
            .getOrElse(
              throw new OpenAIScalaClientException(
                s"Batch prediction job '$batchId' has no GCS output directory (state: ${job.state.map(_.toString).getOrElse("unknown")})."
              )
            )

          (bucket, prefix) = parseGsUri(outputDirectory)

          objectNames <- gcsStorage.listObjects(bucket, prefix)

          predictionFiles = objectNames.filter(name =>
            name.endsWith(".jsonl") && name.contains("prediction")
          )

          fileContents <- AsyncCall.traverse(
            predictionFiles.toList,
            parallelism = math.max(predictionFiles.size, 1)
          )(gcsStorage.download(bucket, _))
        } yield fileContents
          .flatMap(_.split("\n").toSeq.map(_.trim).filter(_.nonEmpty))
          .map(Json.parse)
          .zipWithIndex
          .map((toBatchResultItem _).tupled)
      }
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
      withBatchSupport { support =>
        for {
          _ <- support.batchService.cancelBatchPredictionJobCall(batchId)
          job <- support.batchService.getBatchPredictionJobCall(batchId)
        } yield toBatchInfo(job)
      }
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
      withBatchSupport { support =>
        for {
          job <- support.batchService.getBatchPredictionJobCall(batchId)

          // a running job still owns its staged input/output objects - deleting them out from
          // under it would corrupt the job, so refuse unless it has reached a terminal state
          _ <-
            if (job.isTerminated)
              AsyncCall.successful(())
            else {
              val state = job.state.map(_.toString).getOrElse("unknown")
              AsyncCall.failed(
                new OpenAIScalaClientException(
                  s"Batch prediction job '$batchId' is still running ('$state') - cancel it before deleting its files."
                )
              )
            }

          // the staged input file plus everything the job wrote under its output directory
          inputObjects = job.input.toSeq.collect { case BatchJobInput.Gcs(uris) =>
            uris
          }.flatten

          outputObjects <- job.outputInfo.flatMap(_.gcsOutputDirectory) match {
            case Some(outputDirectory) =>
              val (bucket, prefix) = parseGsUri(outputDirectory)
              gcsStorage.listObjects(bucket, prefix).map(_.map(name => s"gs://$bucket/$name"))
            case None =>
              AsyncCall.successful(Nil)
          }

          // best-effort cleanup of the staged objects before deleting the job itself
          _ <- AsyncCall.traverse(
            (inputObjects ++ outputObjects).toList,
            parallelism = math.max(inputObjects.size + outputObjects.size, 1)
          ) { uri =>
            val (bucket, objectName) = parseGsUri(uri)
            gcsStorage.delete(bucket, objectName).recover { case e =>
              logger.warn(s"Failed to delete the staged batch object '$uri': ${e.getMessage}")
            }
          }

          _ <- support.batchService.deleteBatchPredictionJobCall(batchId)
        } yield ()
      }
    }

  private def withBatchSupport[T](
    fun: VertexAIBatchSupport => AsyncCall[T]
  ): AsyncCall[T] =
    batchSupport
      .map(fun(_).mapError(toOpenAIException))
      .getOrElse(
        AsyncCall.failed(
          new OpenAIScalaClientException(
            "Vertex AI batch processing requires a Cloud Storage staging bucket - create the service via VertexAIServiceFactory.asOpenAIWithBatchSupport(...)."
          )
        )
      )

  private def toBatchInfo(job: BatchPredictionJob): ChatCompletionBatchInfo = {
    val status = job.state match {
      case Some(JobState.JOB_STATE_SUCCEEDED) | Some(JobState.JOB_STATE_PARTIALLY_SUCCEEDED) =>
        ChatCompletionBatchStatus.Completed
      case Some(JobState.JOB_STATE_FAILED)    => ChatCompletionBatchStatus.Failed
      case Some(JobState.JOB_STATE_CANCELLED) => ChatCompletionBatchStatus.Cancelled
      case Some(JobState.JOB_STATE_EXPIRED)   => ChatCompletionBatchStatus.Expired
      // queued, pending, running, cancelling, paused, updating, unspecified, or absent
      case _ => ChatCompletionBatchStatus.InProgress
    }

    ChatCompletionBatchInfo(
      job.name,
      status,
      job.state.map(_.toString).getOrElse("unknown")
    )
  }

  private def parseGsUri(uri: String): (String, String) = {
    val withoutScheme = uri.stripPrefix("gs://")
    val slashIndex = withoutScheme.indexOf('/')
    if (slashIndex < 0)
      (withoutScheme, "")
    else
      (withoutScheme.take(slashIndex), withoutScheme.drop(slashIndex + 1))
  }

  private def toBatchResultItem(
    json: JsValue,
    index: Int
  ): ChatCompletionBatchResultItem = {
    val customId =
      (json \ "request" \ "labels" \ customIdLabel).asOpt[String].getOrElse {
        logger.warn(
          s"Batch prediction result line carries no '$customIdLabel' label - falling back to the line index for correlation."
        )
        index.toString
      }

    val statusError = (json \ "status").asOpt[String].filter(_.nonEmpty)

    val result = statusError match {
      case Some(error) =>
        Left(ChatCompletionBatchError(error))

      case None =>
        (json \ "response")
          .asOpt[JsObject]
          .map(response => Right(toOpenAIBatchResponse(response)))
          .getOrElse(
            Left(
              ChatCompletionBatchError(
                s"The batch prediction result line carries no response and no error status: $json"
              )
            )
          )
    }

    ChatCompletionBatchResultItem(customId, result)
  }

  // the response of a batch-prediction line is a REST-JSON GenerateContentResponse
  private def toOpenAIBatchResponse(responseJson: JsObject): ChatCompletionResponse = {
    val choices =
      (responseJson \ "candidates").asOpt[Seq[JsValue]].getOrElse(Nil).zipWithIndex.map {
        case (candidate, index) =>
          val text = (candidate \ "content" \ "parts")
            .asOpt[Seq[JsValue]]
            .getOrElse(Nil)
            .flatMap(part => (part \ "text").asOpt[String])
            .mkString("")

          ChatCompletionChoiceInfo(
            message = AssistantMessage(text),
            index = (candidate \ "index").asOpt[Int].getOrElse(index),
            finish_reason = (candidate \ "finishReason").asOpt[String],
            logprobs = None
          )
      }

    val usage = (responseJson \ "usageMetadata").asOpt[JsObject].map { usageJson =>
      val promptTokens = (usageJson \ "promptTokenCount").asOpt[Int].getOrElse(0)
      val completionTokens = (usageJson \ "candidatesTokenCount").asOpt[Int]
      UsageInfo(
        prompt_tokens = promptTokens,
        total_tokens = (usageJson \ "totalTokenCount")
          .asOpt[Int]
          .getOrElse(promptTokens + completionTokens.getOrElse(0)),
        completion_tokens = completionTokens,
        prompt_tokens_details = Some(
          PromptTokensDetails(
            cached_tokens = (usageJson \ "cachedContentTokenCount").asOpt[Int].getOrElse(0),
            audio_tokens = None
          )
        )
      )
    }

    ChatCompletionResponse(
      id = "vertexai-batch",
      created = new java.util.Date(),
      model = (responseJson \ "modelVersion").asOpt[String].getOrElse(""),
      system_fingerprint = None,
      choices = choices,
      usage = usage,
      originalResponse = None
    )
  }

  /**
   * Closes the underlying ws client, and releases all its resources.
   */
  override def close(): Unit = {
    underlying.close()
    batchSupport.foreach(_.batchService.close())
  }
}

object OpenAIVertexAIChatCompletionService {

  /**
   * The Vertex AI SDK's `Tool` knows function declarations, Google Search and code execution
   * only - a provider-neutral MCPServerTool / SkillTool cannot be sent and is refused rather
   * than dropped.
   */
  private[impl] def rejectUnsupportedTools(tools: Seq[ChatCompletionTool]): Unit =
    tools.collectFirst {
      case t: ChatCompletionTool.MCPServerTool => s"MCPServerTool '${t.name}'"
      case t: ChatCompletionTool.SkillTool     => s"SkillTool '${t.skillId}'"
    }.foreach { unsupported =>
      throw new OpenAIScalaClientException(
        s"Vertex AI has no remote MCP servers or agent skills on generateContent - $unsupported cannot be sent " +
          "(use the Gemini API adapter for MCP servers, Anthropic or OpenAI for skills)."
      )
    }
}
