package io.cequence.openaiscala.gemini.service.impl

import io.cequence.openaiscala.gemini.service.GeminiService
import io.cequence.wsclient.domain.{SiteBinding, WsRequestContext}
import io.cequence.wsclient.service.{WSClientEngine, WSClientOutputStreamCore}

import scala.concurrent.ExecutionContext

/** The Gemini service against a test server (its base URL is otherwise fixed). */
object GeminiAtUrl {

  def apply(
    baseUrl: String,
    engine: WSClientEngine with WSClientOutputStreamCore
  )(
    implicit ec: ExecutionContext
  ): GeminiService =
    new GeminiServiceImpl("k", None, Some(engine)) {
      override protected val site: SiteBinding = SiteBinding(
        baseUrl,
        WsRequestContext(authHeaders = Seq("x-goog-api-key" -> "k")),
        label = Some("gemini")
      )
    }
}
