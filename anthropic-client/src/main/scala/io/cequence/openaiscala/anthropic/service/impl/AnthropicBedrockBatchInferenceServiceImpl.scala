package io.cequence.openaiscala.anthropic.service.impl

import io.cequence.wsclient.stream.AsyncCall

import io.cequence.openaiscala.anthropic.domain.{
  BatchInferenceJob,
  BatchInferenceJobStatus,
  CreateBatchInferenceJobSettings,
  ListBatchInferenceJobsResponse
}
import io.cequence.openaiscala.anthropic.service.AnthropicBedrockBatchInferenceService
import io.cequence.openaiscala.service.PathSegment
import io.cequence.wsclient.ResponseImplicits.JsonSafeOps
import io.cequence.wsclient.domain.{EnumValue, NamedEnumValue, SiteBinding}
import io.cequence.wsclient.service.WSClientWithEngineTypes.WSClientWithEngine
import io.cequence.wsclient.service.spi.{TransportSettings, WSClientEngineRegistry}
import io.cequence.wsclient.service.ws.Timeouts
import io.cequence.wsclient.service.WSClientEngine
import play.api.libs.json.{JsValue, Json}

import scala.concurrent.{ExecutionContext, Future}

private[service] sealed abstract class BedrockBatchEndPoint(value: String = "")
    extends NamedEnumValue(value)

private[service] object BedrockBatchEndPoint {
  case object create extends BedrockBatchEndPoint("model-invocation-job")

  case class get(jobId: String) extends BedrockBatchEndPoint(s"model-invocation-job/$jobId")

  case class stop(jobId: String)
      extends BedrockBatchEndPoint(s"model-invocation-job/$jobId/stop")

  case class list(query: String) extends BedrockBatchEndPoint(s"model-invocation-jobs$query")
}

private[service] sealed trait BedrockBatchParam extends EnumValue

/**
 * REST-based impl of [[AnthropicBedrockBatchInferenceService]], hitting the Bedrock
 * control-plane host (`bedrock.{region}.amazonaws.com`) - distinct from the
 * `bedrock-runtime.{region}.amazonaws.com` host used for on-demand invoke. Every request is
 * signed individually with SigV4 (or, if a bearer token is configured, sent as `Authorization:
 * Bearer <token>`), mirroring [[AnthropicBedrockServiceImpl]]'s auth handling.
 */
private[service] class AnthropicBedrockBatchInferenceServiceImpl(
  connectionInfo: BedrockConnectionSettings,
  explTimeouts: Option[Timeouts] = None,
  externalEngine: Option[WSClientEngine] = None
)(
  implicit val ec: ExecutionContext
) extends AnthropicBedrockBatchInferenceService
    with WSClientWithEngine
    with BedrockAuthHelper
    with BedrockBatchJsonFormats {

  override protected type PEP = BedrockBatchEndPoint
  override protected type PT = BedrockBatchParam

  private val serviceName = "bedrock"

  // a caller-supplied shared engine, or a privately-owned classpath-discovered engine
  override protected val engine: WSClientEngine =
    externalEngine.getOrElse(
      WSClientEngineRegistry(TransportSettings(timeouts = explTimeouts.getOrElse(Timeouts())))
    )

  override protected def ownsEngine: Boolean = externalEngine.isEmpty

  override protected val site: SiteBinding =
    SiteBinding(
      coreUrl = s"https://bedrock.${connectionInfo.region}.amazonaws.com/",
      label = Some("bedrock-batch")
    )

  private def signedHeaders(
    method: String,
    endpointPath: String,
    body: String
  ): Seq[(String, String)] =
    connectionInfo.bearerToken match {
      case Some(token) =>
        Seq("Authorization" -> s"Bearer $token")

      case None =>
        addAuthHeaders(
          method,
          createURL(Some(endpointPath)),
          headers = Map.empty,
          body = body,
          accessKey = connectionInfo.accessKey,
          secretKey = connectionInfo.secretKey,
          region = connectionInfo.region,
          service = serviceName,
          sessionToken = connectionInfo.sessionToken
        ).toSeq
    }

  override def createBatchInferenceJob(
    settings: CreateBatchInferenceJobSettings
  ): Future[BatchInferenceJob] =
    createBatchInferenceJobCall(settings).toFuture

  override def createBatchInferenceJobCall(
    settings: CreateBatchInferenceJobSettings
  ): AsyncCall[BatchInferenceJob] =
    AsyncCall.defer {
      val body = Json.obj(
        "jobName" -> settings.jobName,
        "modelId" -> settings.modelId,
        "roleArn" -> settings.roleArn,
        "inputDataConfig" -> Json.obj(
          "s3InputDataConfig" -> Json.obj("s3Uri" -> settings.inputS3Uri)
        ),
        "outputDataConfig" -> Json.obj(
          "s3OutputDataConfig" -> Json.obj("s3Uri" -> settings.outputS3Uri)
        )
      ) ++ settings.timeoutDurationInHours
        .map(hours => Json.obj("timeoutDurationInHours" -> hours))
        .getOrElse(Json.obj())

      val endpoint = BedrockBatchEndPoint.create
      val extraHeaders =
        signedHeaders("POST", endpoint.toString, engine.renderJsonBody(body))

      execPOSTBodyCall(endpoint, body = body, extraHeaders = extraHeaders).map { response =>
        val jobArn = (response.asSafeJson[JsValue] \ "jobArn").as[String]

        BatchInferenceJob(
          jobArn = jobArn,
          jobName = Some(settings.jobName),
          modelId = Some(settings.modelId),
          status = Some(BatchInferenceJobStatus.Submitted),
          inputS3Uri = Some(settings.inputS3Uri),
          outputS3Uri = Some(settings.outputS3Uri),
          roleArn = Some(settings.roleArn)
        )
      }
    }

  override def getBatchInferenceJob(jobIdentifier: String): Future[BatchInferenceJob] =
    getBatchInferenceJobCall(jobIdentifier).toFuture

  override def getBatchInferenceJobCall(
    jobIdentifier: String
  ): AsyncCall[BatchInferenceJob] =
    AsyncCall.defer {
      val encodedId = encodeOnce(PathSegment.validate(jobIdentifier))
      val endpoint = BedrockBatchEndPoint.get(encodedId)
      // the canonical request signed for SigV4 needs the path segment doubly URI-encoded - see
      // the scaladoc on encodeOnce below
      val extraHeaders =
        signedHeaders("GET", s"model-invocation-job/${encodeOnce(encodedId)}", "")

      execGETCall(endpoint, extraHeaders = extraHeaders).map(_.asSafeJson[BatchInferenceJob])
    }

  override def listBatchInferenceJobs(
    maxResults: Option[Int],
    nextToken: Option[String],
    statusEquals: Option[BatchInferenceJobStatus],
    nameContains: Option[String]
  ): Future[ListBatchInferenceJobsResponse] =
    listBatchInferenceJobsCall(maxResults, nextToken, statusEquals, nameContains).toFuture

  override def listBatchInferenceJobsCall(
    maxResults: Option[Int],
    nextToken: Option[String],
    statusEquals: Option[BatchInferenceJobStatus],
    nameContains: Option[String]
  ): AsyncCall[ListBatchInferenceJobsResponse] =
    AsyncCall.defer {
      {
        val queryParams = Seq(
          "maxResults" -> maxResults.map(_.toString),
          "nextToken" -> nextToken,
          "statusEquals" -> statusEquals.map(_.toString),
          "nameContains" -> nameContains
        ).collect { case (key, Some(v)) => s"$key=${rfc3986Encode(v)}" }

        val query = if (queryParams.nonEmpty) s"?${queryParams.mkString("&")}" else ""

        val endpoint = BedrockBatchEndPoint.list(query)
        val extraHeaders = signedHeaders("GET", endpoint.toString, "")

        execGETCall(endpoint, extraHeaders = extraHeaders)
          .map(_.asSafeJson[ListBatchInferenceJobsResponse])
      }
    }

  override def stopBatchInferenceJob(jobIdentifier: String): Future[Unit] =
    stopBatchInferenceJobCall(jobIdentifier).toFuture

  override def stopBatchInferenceJobCall(
    jobIdentifier: String
  ): AsyncCall[Unit] =
    AsyncCall.defer {
      val encodedId = encodeOnce(PathSegment.validate(jobIdentifier))
      val endpoint = BedrockBatchEndPoint.stop(encodedId)
      val extraHeaders =
        signedHeaders("POST", s"model-invocation-job/${encodeOnce(encodedId)}/stop", "")

      execPOSTCall(endpoint, extraHeaders = extraHeaders).map(_ => ())
    }

  // Get/Stop's jobIdentifier pattern documents that a bare 12-char id is accepted alongside the
  // full ARN - live-verified that only the full ARN actually works. The ARN's colons/slashes
  // must be percent-encoded once to form a single opaque path segment for the real request, and
  // encoded a second time for the SigV4 canonical request the signature is computed over (a
  // standard SigV4 requirement whenever a path segment itself contains encoded reserved chars,
  // e.g. S3 object keys with slashes).
  private def encodeOnce(value: String): String = rfc3986Encode(value)

  // ownsEngine defaults to true (this engine is privately owned, not caller-supplied), so the
  // base WSClientWithEngineBase.close() already closes it - no override needed here.
}
