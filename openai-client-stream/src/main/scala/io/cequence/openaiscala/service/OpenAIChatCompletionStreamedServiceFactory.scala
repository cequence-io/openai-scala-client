package io.cequence.openaiscala.service

import io.cequence.openaiscala.domain.ProviderSettings
import io.cequence.openaiscala.service.impl.OpenAIChatCompletionServiceStreamedExtraImpl
import io.cequence.wsclient.domain.{SiteBinding, WsRequestContext}
import io.cequence.wsclient.service.spi.TransportSettings
import io.cequence.wsclient.service.ws.Timeouts
import io.cequence.wsclient.service.{WSClientEngine, WSClientOutputStreamCore}

import scala.concurrent.ExecutionContext

/**
 * Streamed-only chat completion services - of a `ChatProviderSettings` preset, whose
 * conversions apply to both streams, or of a base URL.
 */
object OpenAIChatCompletionStreamedServiceFactory
    extends IOpenAIChatCompletionServiceFactory[OpenAIChatCompletionStreamedServiceExtra] {

  override def apply(
    coreUrl: String,
    requestContext: WsRequestContext = WsRequestContext(),
    timeouts: Option[Timeouts] = None
  )(
    implicit ec: ExecutionContext
  ): OpenAIChatCompletionStreamedServiceExtra =
    new OpenAIChatCompletionStreamedServiceExtraClassImpl(coreUrl, requestContext, timeouts)

  override def withEngine(
    engine: WSClientEngine,
    coreUrl: String,
    requestContext: WsRequestContext = WsRequestContext()
  )(
    implicit ec: ExecutionContext
  ): OpenAIChatCompletionStreamedServiceExtra =
    new OpenAIChatCompletionStreamedServiceExtraEngineImpl(
      StreamingEngines.require(engine),
      ProjectWSClientEngine.siteBinding(coreUrl, requestContext)
    )

  override protected def withConversions(
    service: OpenAIChatCompletionStreamedServiceExtra,
    providerSettings: ProviderSettings
  )(
    implicit ec: ExecutionContext
  ): OpenAIChatCompletionStreamedServiceExtra =
    OpenAIChatCompletionStreamedConversionAdapter(
      service,
      identity,
      providerSettings.settingsConversion,
      providerSettings.toolConversion
    )

  private final class OpenAIChatCompletionStreamedServiceExtraEngineImpl(
    override protected val engine: WSClientEngine with WSClientOutputStreamCore,
    protected val site: SiteBinding
  )(
    implicit val ec: ExecutionContext
  ) extends OpenAIChatCompletionServiceStreamedExtraImpl {
    // the engine is shared/caller-supplied - closed by its creator, not by this service
    override protected def ownsEngine: Boolean = false
  }

  private final class OpenAIChatCompletionStreamedServiceExtraClassImpl(
    coreUrl: String,
    requestContext: WsRequestContext,
    timeouts: Option[Timeouts] = None
  )(
    implicit val ec: ExecutionContext
  ) extends OpenAIChatCompletionServiceStreamedExtraImpl {
    // a private classpath-discovered engine with output streaming (SSE) support, owned (and
    // closed) by this service
    override protected val engine: WSClientEngine with WSClientOutputStreamCore =
      StreamingEngines.outputStreamed(
        TransportSettings(timeouts = timeouts.getOrElse(Timeouts()))
      )

    protected val site: SiteBinding =
      ProjectWSClientEngine.siteBinding(coreUrl, requestContext)
  }
}
