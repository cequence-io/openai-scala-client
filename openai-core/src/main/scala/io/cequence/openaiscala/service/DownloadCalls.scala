package io.cequence.openaiscala.service

import io.cequence.wsclient.service.WSClientEngine
import io.cequence.wsclient.service.WSClientWithEngineBase
import io.cequence.wsclient.stream.{AsyncCall, AsyncStream, Bytes}
import play.api.libs.json.JsValue

/**
 * ws-client's downloads as lazy calls (since 2.1.0): the request is sent per run, the call
 * completes once the body started (`None` for a 404), and the stream reads that body - run it
 * once. Native on an engine with native calls (zio-http): interrupting the call before the
 * body started aborts the request, and the body is the engine's own stream.
 */
trait DownloadCalls[E <: WSClientEngine] extends WSClientWithEngineBase[E] {

  protected def streamDownloadCall(
    endPoint: PEP,
    method: String,
    endPointParam: Option[String] = None,
    params: Seq[(PT, Option[Any])] = Nil,
    bodyParams: Seq[(PT, Option[JsValue])] = Nil,
    extraHeaders: Seq[(String, String)] = Nil
  ): AsyncCall[Option[AsyncStream[Bytes]]] =
    execStreamDownloadCall(endPoint, method, endPointParam, params, bodyParams, extraHeaders)

  /**
   * [[streamDownloadCall]] for a resource that must exist: a 404 fails like any other error.
   */
  protected def streamDownloadExistingCall(
    endPoint: PEP,
    method: String,
    endPointParam: Option[String] = None,
    params: Seq[(PT, Option[Any])] = Nil,
    bodyParams: Seq[(PT, Option[JsValue])] = Nil,
    extraHeaders: Seq[(String, String)] = Nil
  ): AsyncCall[AsyncStream[Bytes]] =
    streamDownloadCall(endPoint, method, endPointParam, params, bodyParams, extraHeaders).map(
      _.getOrElse(handleErrorCodes(404, s"'$endPoint' not found."))
    )
}
