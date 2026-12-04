package io.cequence.openaiscala.gemini.service.impl

import io.cequence.wsclient.stream.AsyncCall

import io.cequence.openaiscala.service.{
  CancellableCalls,
  ClassifiedStreamingWSClient,
  PathSegment
}
import io.cequence.wsclient.stream.AsyncStream
import io.cequence.openaiscala.OpenAIScalaClientException
import io.cequence.openaiscala.gemini.JsonFormats._
import io.cequence.openaiscala.gemini.domain.response.{
  GenerateContentResponse,
  ListCachedContentsResponse,
  ListModelsResponse
}
import io.cequence.openaiscala.gemini.domain.settings.GenerateContentSettings
import io.cequence.openaiscala.gemini.domain.{
  BatchOutput,
  BatchRequestItem,
  BatchRpcError,
  CachedContent,
  Content,
  Expiration,
  GeminiFile,
  GenerateContentBatch,
  ListBatchesResponse
}
import io.cequence.openaiscala.gemini.service.{GeminiService, HandleGeminiErrorCodes}
import io.cequence.wsclient.JsonUtil.JsonOps
import io.cequence.wsclient.ResponseImplicits.JsonSafeOps
import io.cequence.wsclient.domain.{SiteBinding, WsRequestContext}
import io.cequence.wsclient.service.spi.{TransportSettings, WSClientEngineRegistry}
import io.cequence.wsclient.service.{WSClientEngine, WSClientOutputStreamCore}
import play.api.libs.json._

import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.{Files => JFiles}
import scala.concurrent.{blocking, ExecutionContext, Future}
import scala.util.Try
import io.cequence.wsclient.service.ws.Timeouts

/**
 * @param timeouts
 *   client-level timeouts for the PRIVATELY-created engine - mutually exclusive with
 *   `externalEngine` (the factory passes one or the other, never both): a caller-supplied
 *   engine already carries its own `TransportSettings`, so `timeouts` is ignored with it -
 *   pass `engine.copy(TransportSettings(timeouts = ...))` instead if that engine's timeouts
 *   don't fit
 * @param externalEngine
 *   a caller-supplied, site-stateless engine (e.g. one shared with other providers); not
 *   closed by this service
 */
private[service] class GeminiServiceImpl(
  apiKey: String,
  timeouts: Option[Timeouts] = None,
  externalEngine: Option[WSClientEngine with WSClientOutputStreamCore] = None
)(
  override implicit val ec: ExecutionContext
) extends GeminiService
    with HandleGeminiErrorCodes
    with ClassifiedStreamingWSClient {

  // the calls go to the engine's own calls - native on zio-http (since 2.1.0). Safe: this
  // service overrides no `execXRich` the calls would bypass
  override protected def nativeCalls: Boolean = true

  override protected type PEP = EndPoint
  override protected type PT = Param

  // a caller-supplied, site-stateless engine (e.g. one shared with other providers), or a
  // privately-owned classpath-discovered engine with output streaming (SSE) support; note that
  // the raw upload/download paths below use the apiKey directly (via GeminiRawHttp), engine or
  // not
  override protected val engine: WSClientEngine with WSClientOutputStreamCore =
    externalEngine.getOrElse(
      WSClientEngineRegistry.outputStreamed(
        TransportSettings(timeouts = timeouts.getOrElse(Timeouts()))
      )
    )

  // the engine is only closed by this service when it was privately created here - a
  // caller-supplied engine is closed by its creator
  override protected def ownsEngine: Boolean = externalEngine.isEmpty

  override protected val site: SiteBinding =
    SiteBinding(
      coreUrl,
      WsRequestContext(authHeaders = Seq("x-goog-api-key" -> apiKey)),
      label = Some("gemini")
    )

  override def generateContent(
    contents: Seq[Content],
    settings: GenerateContentSettings
  ): Future[GenerateContentResponse] =
    generateContentCall(contents, settings).toFuture

  override def generateContentCall(
    contents: Seq[Content],
    settings: GenerateContentSettings
  ): AsyncCall[GenerateContentResponse] =
    AsyncCall.defer {
      execPOSTCall(
        EndPoint.generateContent(settings.model),
        bodyParams = createBodyParams(contents, settings)
      ).map(
        _.asSafeJson[GenerateContentResponse].copy(cachedContent = settings.cachedContent)
      )
    }

  override def generateContentStreamed(
    contents: Seq[Content],
    settings: GenerateContentSettings
  ): AsyncStream[GenerateContentResponse] = PathSegment.inSource {
    execJsonStream(
      EndPoint.streamGenerateContent(settings.model),
      "POST",
      // `alt=sse`: standard `data: {compact json}` server-sent events, as the Google SDKs
      // request them. Without it Gemini returns one pretty-printed JSON array whose element
      // separator (`\n,\r\n`) the client had to rely on, which broke on a large MCP
      // tool-result frame (2026-09-16). Gemini terminates its events with CRLF pairs.
      params = Seq(Param.alt -> Some("sse")),
      bodyParams = createBodyParams(contents, settings),
      // one JSON event per frame, capped by the shared StreamingConsts.maxFrameLength - an
      // image in base64, grounding metadata or a tool result can take several MB
      framingDelimiter = "\r\n\r\n"
    ).map { json =>
      // a mid-stream error frame ({"error": {"code", "status", ...}}), classified like its status
      inBandStreamError(json).foreach(throw _)
      json.asSafe[GenerateContentResponse].copy(cachedContent = settings.cachedContent)
    }
  }

  private def createBodyParams(
    contents: Seq[Content],
    settings: GenerateContentSettings
  ): Seq[(Param, Option[JsValue])] = {
    assert(contents.nonEmpty, "At least one content/message expected.")

    jsonBodyParams(
      Param.contents -> Some(Json.toJson(contents)),
      Param.tools -> settings.tools.map(Json.toJson(_)),
      Param.tool_config -> settings.toolConfig.map(Json.toJson(_)),
      Param.safety_settings -> settings.safetySettings.map(Json.toJson(_)),
      Param.system_instruction -> settings.systemInstruction.map(Json.toJson(_)),
      Param.generation_config -> settings.generationConfig.map(Json.toJson(_)),
      Param.cached_content -> settings.cachedContent.map(Json.toJson(_))
    )
  }

  override def listModels(
    pageSize: Option[Int],
    pageToken: Option[String]
  ): Future[ListModelsResponse] =
    listModelsCall(pageSize, pageToken).toFuture

  override def listModelsCall(
    pageSize: Option[Int],
    pageToken: Option[String]
  ): AsyncCall[ListModelsResponse] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.models,
        params = Seq(
          Param.page_size -> pageSize,
          Param.page_token -> pageToken
        )
      ).map(
        _.asSafeJson[ListModelsResponse]
      )
    }

  override def listCachedContents(
    pageSize: Option[Int],
    pageToken: Option[String]
  ): Future[ListCachedContentsResponse] =
    listCachedContentsCall(pageSize, pageToken).toFuture

  override def listCachedContentsCall(
    pageSize: Option[Int],
    pageToken: Option[String]
  ): AsyncCall[ListCachedContentsResponse] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.cachedContents,
        params = Seq(
          Param.page_size -> pageSize,
          Param.page_token -> pageToken
        )
      ).map(
        _.asSafeJson[ListCachedContentsResponse]
      )
    }

  override def createCachedContent(
    cachedContent: CachedContent
  ): Future[CachedContent] =
    createCachedContentCall(cachedContent).toFuture

  override def createCachedContentCall(
    cachedContent: CachedContent
  ): AsyncCall[CachedContent] =
    AsyncCall.defer {
      execPOSTBodyCall(
        EndPoint.cachedContents,
        body = Json.toJson(cachedContent)(cachedContentFormat)
      ).map(
        _.asSafeJson[CachedContent]
      )
    }

  override def updateCachedContent(
    name: String,
    expiration: Expiration
  ): Future[CachedContent] =
    updateCachedContentCall(name, expiration).toFuture

  override def updateCachedContentCall(
    name: String,
    expiration: Expiration
  ): AsyncCall[CachedContent] =
    AsyncCall.defer {
      val (updateMask, value) = expiration match {
        case Expiration.ExpireTime(value) =>
          (Param.expireTime, value)
        case Expiration.TTL(value) =>
          (Param.ttl, value)
      }

      execPATCHCall(
        EndPoint.cachedContents(name),
        bodyParams = jsonBodyParams(
//        Param.name -> Some(name),
//        Param.updateMask -> Some(updateMask),
//       Param.cachedContent -> Some(Json.obj(updateMask -> JsString(value)))
          updateMask -> Some(value)
        )
      ).map(
        _.asSafeJson[CachedContent]
      )
    }

  override def getCachedContent(name: String): Future[CachedContent] =
    getCachedContentCall(name).toFuture

  override def getCachedContentCall(
    name: String
  ): AsyncCall[CachedContent] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.cachedContents(name)
      ).map(
        _.asSafeJson[CachedContent]
      )
    }

  override def deleteCachedContent(name: String): Future[Unit] =
    deleteCachedContentCall(name).toFuture

  override def deleteCachedContentCall(
    name: String
  ): AsyncCall[Unit] =
    AsyncCall.defer {
      execDELETECall(
        EndPoint.cachedContents(name)
      ).map(_ => ())
    }

  // -- Batches (Batch Mode) --

  override def createBatchGenerateContent(
    displayName: String,
    requests: Seq[BatchRequestItem],
    settings: GenerateContentSettings,
    priority: Option[Long],
    useFileInput: Boolean
  ): Future[GenerateContentBatch] =
    createBatchGenerateContentCall(
      displayName,
      requests,
      settings,
      priority,
      useFileInput
    ).toFuture

  override def createBatchGenerateContentCall(
    displayName: String,
    requests: Seq[BatchRequestItem],
    settings: GenerateContentSettings,
    priority: Option[Long],
    useFileInput: Boolean
  ): AsyncCall[GenerateContentBatch] =
    AsyncCall.defer {
      require(requests.nonEmpty, "At least one batch request expected.")

      val keyedRequestBodies = requests.map { item =>
        val baseRequestBody = JsObject(
          createBodyParams(item.contents, settings).collect { case (param, Some(value)) =>
            param.toString -> value
          }
        )

        // a per-item systemInstruction (if set on the BatchRequestItem) overrides the
        // batch-wide (settings-level) one for this request only; when unset, the batch-wide
        // systemInstruction (e.g. from explicit caching) is kept as-is.
        val requestBody = withOverriddenContentField(
          baseRequestBody,
          Param.system_instruction.toString,
          item.systemInstruction
        )

        item.key -> requestBody
      }

      def createBatchCall(inputConfigJson: JsObject): AsyncCall[GenerateContentBatch] = {
        val batchJson = Json.obj(
          "display_name" -> displayName,
          "input_config" -> inputConfigJson
        ) ++ priority.map(p => Json.obj("priority" -> p)).getOrElse(Json.obj())

        execPOSTBodyCall(
          EndPoint.batchGenerateContent(settings.model),
          body = Json.obj("batch" -> batchJson)
        ).map(response => toBatch(response.json))
      }

      val inlineRequestJsons = keyedRequestBodies.map { case (key, requestBody) =>
        Json.obj(
          "request" -> requestBody,
          "metadata" -> Json.obj("key" -> key)
        )
      }

      val estimatedPayloadBytes =
        inlineRequestJsons.foldLeft(0L)(
          (
            size,
            json
          ) => size + json.toString().length
        )

      if (!useFileInput && estimatedPayloadBytes <= inlineBatchPayloadLimitBytes)
        createBatchCall(
          Json.obj("requests" -> Json.obj("requests" -> JsArray(inlineRequestJsons)))
        )
      else {
        // too large for the 20 MB inline limit (or forced) - stage the requests as a JSONL file
        val lines = keyedRequestBodies.map { case (key, requestBody) =>
          Json.obj("key" -> key, "request" -> requestBody).toString()
        }

        val tempPath = blocking {
          val path = JFiles.createTempFile("gemini-batch-", ".jsonl")
          JFiles.write(path, lines.mkString("\n").getBytes(StandardCharsets.UTF_8))
        }

        val result = for {
          file <- uploadFileCall(
            tempPath.toFile,
            displayName = Some(displayName),
            mimeType = Some("application/jsonl")
          )
          batch <- createBatchCall(Json.obj("file_name" -> file.name))
        } yield batch

        // the temp file goes once the run ends, whatever its outcome (a cancelled run too)
        result.onTerminate(_ => Try(JFiles.deleteIfExists(tempPath)))
      }
    }

  // stay well below the documented 20 MB inline-request cap (envelope + escaping overhead)
  private val inlineBatchPayloadLimitBytes = 15L * 1024 * 1024

  override def getBatch(name: String): Future[GenerateContentBatch] =
    getBatchCall(name).toFuture

  override def getBatchCall(
    name: String
  ): AsyncCall[GenerateContentBatch] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.batches(name)
      ).map(response => toBatch(response.json))
    }

  override def listBatches(
    pageSize: Option[Int],
    pageToken: Option[String]
  ): Future[ListBatchesResponse] =
    listBatchesCall(pageSize, pageToken).toFuture

  override def listBatchesCall(
    pageSize: Option[Int],
    pageToken: Option[String]
  ): AsyncCall[ListBatchesResponse] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.batches,
        params = Seq(
          Param.page_size -> pageSize,
          Param.page_token -> pageToken
        )
      ).map { response =>
        val json = response.json
        ListBatchesResponse(
          batches = (json \ "operations").asOpt[Seq[JsValue]].getOrElse(Nil).map(toBatch),
          nextPageToken = (json \ "nextPageToken").asOpt[String]
        )
      }
    }

  override def cancelBatch(name: String): Future[Unit] =
    cancelBatchCall(name).toFuture

  override def cancelBatchCall(
    name: String
  ): AsyncCall[Unit] =
    AsyncCall.defer {
      execPOSTCall(
        EndPoint.cancelBatch(name)
      ).map(_ => ())
    }

  override def deleteBatch(name: String): Future[Unit] =
    deleteBatchCall(name).toFuture

  override def deleteBatchCall(
    name: String
  ): AsyncCall[Unit] =
    AsyncCall.defer {
      execDELETECall(
        EndPoint.batches(name)
      ).map(_ => ())
    }

  // -- Files --

  override def uploadFile(
    file: File,
    displayName: Option[String],
    mimeType: Option[String]
  ): Future[GeminiFile] =
    uploadFileCall(file, displayName, mimeType).toFuture

  override def uploadFileCall(
    file: File,
    displayName: Option[String],
    mimeType: Option[String]
  ): AsyncCall[GeminiFile] =
    CancellableCalls.blocking("gemini-files") { hook =>
      {
        val fileLength = file.length()
        val contentType = mimeType.getOrElse("application/octet-stream")

        // step 1: start a resumable upload - the actual upload URL rides on a response header
        val startConnection =
          GeminiRawHttp.openConnection(s"${uploadBaseUrl}files", "POST", apiKey)
        hook.onCancel(startConnection.disconnect()) // a cancelled run stops its transfer
        startConnection.setDoOutput(true)
        startConnection.setRequestProperty("X-Goog-Upload-Protocol", "resumable")
        startConnection.setRequestProperty("X-Goog-Upload-Command", "start")
        startConnection.setRequestProperty(
          "X-Goog-Upload-Header-Content-Length",
          fileLength.toString
        )
        startConnection.setRequestProperty("X-Goog-Upload-Header-Content-Type", contentType)
        startConnection.setRequestProperty("Content-Type", "application/json")

        val metadata = Json
          .obj(
            "file" -> JsObject(
              displayName.map(name => "display_name" -> (JsString(name): JsValue)).toSeq
            )
          )
          .toString()

        val startOut = startConnection.getOutputStream
        try startOut.write(metadata.getBytes(StandardCharsets.UTF_8))
        finally startOut.close()

        GeminiRawHttp.readResponse(startConnection, "start of the file upload")

        val uploadUrl = Option(startConnection.getHeaderField("X-Goog-Upload-URL")).getOrElse(
          throw new OpenAIScalaClientException(
            "The file-upload start response carries no X-Goog-Upload-URL header."
          )
        )

        // step 2: upload the bytes and finalize - streamed from disk in fixed-size chunks so
        // neither the file (up to the 2 GB Files API limit) nor its HttpURLConnection copy is
        // ever held in memory in full
        val uploadConnection = GeminiRawHttp.openConnection(uploadUrl, "POST", apiKey)
        hook.onCancel(uploadConnection.disconnect()) // a cancelled run stops its transfer
        uploadConnection.setDoOutput(true)
        uploadConnection.setFixedLengthStreamingMode(fileLength)
        uploadConnection.setRequestProperty("X-Goog-Upload-Offset", "0")
        uploadConnection.setRequestProperty("X-Goog-Upload-Command", "upload, finalize")

        val uploadOut = uploadConnection.getOutputStream
        val fileIn = new java.io.FileInputStream(file)
        try {
          val buffer = new Array[Byte](8192)
          var read = fileIn.read(buffer)
          while (read != -1) {
            uploadOut.write(buffer, 0, read)
            read = fileIn.read(buffer)
          }
        } finally {
          fileIn.close()
          uploadOut.close()
        }

        val responseBody =
          GeminiRawHttp.readResponse(uploadConnection, "finalization of the file upload")
        (Json.parse(responseBody) \ "file").as[GeminiFile]
      }
    }

  override def getFile(name: String): Future[GeminiFile] =
    getFileCall(name).toFuture

  override def getFileCall(
    name: String
  ): AsyncCall[GeminiFile] =
    AsyncCall.defer {
      execGETCall(
        EndPoint.files(name)
      ).map(_.asSafeJson[GeminiFile])
    }

  override def deleteFile(name: String): Future[Unit] =
    deleteFileCall(name).toFuture

  override def deleteFileCall(
    name: String
  ): AsyncCall[Unit] =
    AsyncCall.defer {
      execDELETECall(
        EndPoint.files(name)
      ).map(_ => ())
    }

  override def downloadFile(name: String): Future[String] =
    downloadFileCall(name).toFuture

  override def downloadFileCall(
    name: String
  ): AsyncCall[String] =
    CancellableCalls.blocking("gemini-files") { hook =>
      {
        val fileId = PathSegment(name.stripPrefix("files/"))
        val connection = GeminiRawHttp.openConnection(
          s"${downloadBaseUrl}files/$fileId:download?alt=media",
          "GET",
          apiKey
        )
        hook.onCancel(connection.disconnect()) // a cancelled run stops its transfer
        GeminiRawHttp.readResponse(connection, s"download of the file '$name'")
      }
    }

  // the upload/download endpoints live under dedicated base paths and use raw bodies,
  // which the JSON ws engine does not support - hence plain HTTP connections
  private lazy val uploadBaseUrl = coreUrl.replace("/v1beta/", "/upload/v1beta/")
  private lazy val downloadBaseUrl = coreUrl.replace("/v1beta/", "/download/v1beta/")

  /**
   * The batches endpoints return a long-running Operation whose `metadata` carries the
   * [[GenerateContentBatch]]; once done, results may additionally ride on the `response`
   * union. Unwrap both (tolerating a bare batch object too).
   */
  private def toBatch(json: JsValue): GenerateContentBatch = {
    val batchJson = (json \ "metadata").asOpt[JsObject].getOrElse(json.as[JsObject])
    val batch = batchJson.asSafe[GenerateContentBatch]

    val responseOutput = (json \ "response").asOpt[JsObject].flatMap { response =>
      val direct = response.asSafe[BatchOutput]
      if (direct.responsesFile.isDefined || direct.inlinedResponses.nonEmpty)
        Some(direct)
      else
        (response \ "output").asOpt[BatchOutput]
    }

    batch.copy(
      output = responseOutput.orElse(batch.output),
      done = (json \ "done").asOpt[Boolean],
      error = (json \ "error").asOpt[BatchRpcError]
    )
  }
}
