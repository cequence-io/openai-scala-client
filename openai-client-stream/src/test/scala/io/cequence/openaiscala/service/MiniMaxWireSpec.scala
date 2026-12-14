package io.cequence.openaiscala.service

import com.sun.net.httpserver.{HttpExchange, HttpHandler, HttpServer}
import io.cequence.openaiscala.domain.AssistantTool.FunctionTool
import io.cequence.openaiscala.domain._
import io.cequence.openaiscala.domain.settings.{
  CreateChatCompletionSettings,
  ReasoningEffort,
  ServiceTier
}
import io.cequence.openaiscala.service.OpenAIStreamedServiceImplicits._
import io.cequence.openaiscala.service.StreamedServiceTypes.OpenAIChatCompletionStreamedService
import io.cequence.openaiscala.testkit.{StreamSpecSupport, TestEngines}
import org.scalatest.BeforeAndAfterAll
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.libs.json.{JsObject, Json}

import java.net.{InetSocketAddress, URI}
import java.nio.charset.StandardCharsets
import scala.concurrent.duration._
import scala.concurrent.{Await, ExecutionContext, Future}

/**
 * The `ChatProviderSettings.minimax` preset on the wire: the real request serializers and
 * transports against a local server, no API key. The Messages API side is
 * `MiniMaxMessagesWireSpec` (anthropic-client).
 */
class MiniMaxWireSpec
    extends AnyWordSpec
    with Matchers
    with BeforeAndAfterAll
    with StreamSpecSupport {

  private implicit val ec: ExecutionContext = ExecutionContext.global

  private val server = HttpServer.create(new InetSocketAddress("localhost", 0), 0)
  @volatile private var lastBody: JsObject = Json.obj()
  @volatile private var lastPath = ""
  @volatile private var lastAuthorization = ""

  private val chatResponse =
    """{"id":"chat-1","object":"chat.completion","created":1700000000,"model":"MiniMax-M3.1-Flash","choices":[{"index":0,"message":{"role":"assistant","content":"Hi"},"finish_reason":"stop"}],"usage":{"prompt_tokens":1,"completion_tokens":1,"total_tokens":2}}"""

  private val chatStream =
    """data: {"id":"chat-1","object":"chat.completion.chunk","created":1700000000,"model":"MiniMax-M3.1-Flash","choices":[{"index":0,"delta":{"role":"assistant","content":"Hi"},"finish_reason":"stop"}]}
      |
      |data: [DONE]
      |
      |""".stripMargin

  override protected def beforeAll(): Unit = {
    server.createContext(
      "/",
      new HttpHandler {
        override def handle(exchange: HttpExchange): Unit = {
          lastBody = Json.parse(exchange.getRequestBody.readAllBytes()).as[JsObject]
          lastPath = exchange.getRequestURI.getPath
          lastAuthorization = exchange.getRequestHeaders.getFirst("Authorization")

          val streamed = (lastBody \ "stream").asOpt[Boolean].contains(true)
          val (response, contentType) =
            if (streamed)
              (chatStream, "text/event-stream")
            else
              (chatResponse, "application/json")

          val bytes = response.getBytes(StandardCharsets.UTF_8)
          exchange.getResponseHeaders.add("Content-Type", contentType)
          exchange.sendResponseHeaders(200, bytes.length.toLong)
          exchange.getResponseBody.write(bytes)
          exchange.close()
        }
      }
    )
    server.start()
  }

  override protected def afterAll(): Unit = {
    server.stop(0)
    ()
  }

  private def await[A](future: Future[A]): A = Await.result(future, 20.seconds)

  // the provider's path under a per-region prefix on the local server
  private def localUrl(
    region: String,
    path: String
  ): String =
    s"http://localhost:${server.getAddress.getPort}/$region$path"

  private val regions = Seq(
    ("global", ChatProviderSettings.minimax, "api.minimax.io"),
    ("china", ChatProviderSettings.minimaxChina, "api.minimaxi.com")
  )

  private val messages = Seq(UserMessage("Hello!"))
  private val flash = CreateChatCompletionSettings(Models.minimax.minimax_m3_1_flash)
  private val m3 = CreateChatCompletionSettings(Models.minimax.minimax_m3)
  private val m4 = CreateChatCompletionSettings(Models.minimax.minimax_m4)

  // the preset with its own conversion, pointed at the local server
  private def local(region: String): ProviderSettings =
    ChatProviderSettings.minimax.copy(coreUrl = localUrl(region, "/v1/"))

  private def streamed(region: String): OpenAIChatCompletionStreamedService =
    OpenAIChatCompletionServiceFactory.withStreaming(local(region), "key", None)

  private def withService[A](
    test: OpenAIChatCompletionStreamedService => A
  ): A = {
    val service = streamed("global")
    try test(service)
    finally service.close()
  }

  // the body a chat completion with these settings sends
  private def sent(
    settings: CreateChatCompletionSettings
  )(
    implicit service: OpenAIChatCompletionStreamedService
  ): JsObject = {
    await(service.createChatCompletion(messages, settings))
    lastBody
  }

  private def effortSent(
    settings: CreateChatCompletionSettings,
    effort: ReasoningEffort
  )(
    implicit service: OpenAIChatCompletionStreamedService
  ): Option[String] =
    (sent(settings.withReasoningEffort(effort)) \ "reasoning_effort").asOpt[String]

  "the MiniMax preset" should {

    "reach both regional endpoints with the key, adding nothing to a plain Flash request" in {
      regions.foreach { case (region, provider, host) =>
        val endpoint = new URI(provider.coreUrl)
        endpoint.getHost shouldBe host
        endpoint.getPath shouldBe "/v1/"

        val service = streamed(region)
        try {
          await(service.createChatCompletion(messages, flash))
          lastPath shouldBe s"/$region/v1/chat/completions"
          lastAuthorization shouldBe "Bearer key"
          lastBody.keys shouldBe Set("model", "messages", "stream")
        } finally service.close()
      }
    }

    "send Flash's none / minimal as low, the documented efforts as they are, no service_tier" in
      withService { implicit service =>
        effortSent(flash, ReasoningEffort.none) shouldBe Some("low")
        effortSent(flash, ReasoningEffort.minimal) shouldBe Some("low")
        Seq(
          ReasoningEffort.low,
          ReasoningEffort.medium,
          ReasoningEffort.high,
          ReasoningEffort.xhigh,
          ReasoningEffort.max
        ).foreach(effort => effortSent(flash, effort) shouldBe Some(effort.toString))

        sent(flash.copy(service_tier = Some(ServiceTier.priority))).keys should not contain
          "service_tier"
      }

    "split M3's thinking from the content and send none as thinking disabled" in
      withService { implicit service =>
        (sent(m3) \ "reasoning_split").as[Boolean] shouldBe true

        val none = sent(m3.withReasoningEffort(ReasoningEffort.none))
        none.keys should not contain "reasoning_effort"
        (none \ "thinking" \ "type").as[String] shouldBe "disabled"
        effortSent(m3, ReasoningEffort.high) shouldBe Some("high")

        // the caller's own choices win
        val own = sent(
          m3.copy(extra_params =
            Map("reasoning_split" -> false, "thinking" -> Map("type" -> "adaptive"))
          )
        )
        (own \ "reasoning_split").as[Boolean] shouldBe false
        (own \ "thinking" \ "type").as[String] shouldBe "adaptive"
      }

    "send M4's none as minimal and nothing else of Flash's or M3's rules" in
      withService { implicit service =>
        effortSent(m4, ReasoningEffort.none) shouldBe Some("minimal")
        Seq(
          ReasoningEffort.minimal,
          ReasoningEffort.low,
          ReasoningEffort.high,
          ReasoningEffort.max
        ).foreach(effort => effortSent(m4, effort) shouldBe Some(effort.toString))

        sent(m4.copy(service_tier = Some(ServiceTier.priority))).keys shouldBe
          Set("model", "messages", "stream", "service_tier")
      }

    "drop stop and logprobs, which MiniMax ignores, and leave an unknown id alone" in
      withService { implicit service =>
        def keysSent(settings: CreateChatCompletionSettings) =
          sent(
            settings.copy(
              stop = Seq("5"),
              logprobs = Some(true),
              top_logprobs = Some(2),
              temperature = Some(0.5)
            )
          ).keys

        val ignored = Set("stop", "logprobs", "top_logprobs")
        Seq(flash, m3, m4).foreach { settings =>
          withClue(settings.model) {
            keysSent(settings) should contain("temperature")
            keysSent(settings).intersect(ignored) shouldBe empty
          }
        }
        keysSent(
          CreateChatCompletionSettings("saved-custom-model")
        ) should contain allElementsOf
          ignored
      }

    "apply the rules to tool calls and both streams" in withService { service =>
      val none = m4.withReasoningEffort(ReasoningEffort.none)
      val tool = FunctionTool("now", parameters = JsonSchema.Object(Nil))

      def check(streamed: Boolean) = {
        (lastBody \ "reasoning_effort").as[String] shouldBe "minimal"
        (lastBody \ "stream").as[Boolean] shouldBe streamed
        lastBody = Json.obj()
      }

      await(service.createChatToolCompletion(messages, Seq(tool), None, none))
      (lastBody \ "tools" \ 0 \ "function" \ "name").as[String] shouldBe "now"
      check(streamed = false)

      runStream(service.createChatCompletionStreamed(messages, none), 20.seconds)
      check(streamed = true)

      runStream(
        service.createChatToolCompletionStreamed(messages, Seq(tool), None, none),
        20.seconds
      )
      check(streamed = true)
    }

    "apply the rules on the plain factory and its call twin too" in {
      val service = OpenAIChatCompletionServiceFactory(local("global"), "key", None)
      val none = m4.withReasoningEffort(ReasoningEffort.none)
      try {
        await(service.createChatCompletion(messages, none))
        (lastBody \ "reasoning_effort").as[String] shouldBe "minimal"
        lastBody = Json.obj()
        await(service.createChatCompletionCall(messages, none).toFuture)
        (lastBody \ "reasoning_effort").as[String] shouldBe "minimal"
      } finally service.close()
    }

    "keep a shared engine open when the service closes" in {
      val engine = TestEngines.streaming()
      try {
        def service =
          OpenAIChatCompletionServiceFactory.withStreaming.withEngine(
            engine,
            local("global"),
            "key"
          )
        service.close()

        await(
          service.createChatCompletion(messages, m4.withReasoningEffort(ReasoningEffort.none))
        ).contentHead shouldBe "Hi"
        (lastBody \ "reasoning_effort").as[String] shouldBe "minimal"
      } finally engine.close()
    }

    "keep image content on the streaming transport" in withService { service =>
      val media = Seq(
        UserSeqMessage(
          Seq(TextContent("Describe"), ImageURLContent("https://example.com/image.png"))
        )
      )
      runStream(service.createChatCompletionStreamed(media, flash), 20.seconds)

      (lastBody \ "messages" \ 0 \ "content").get shouldBe Json.arr(
        Json.obj("type" -> "text", "text" -> "Describe"),
        Json.obj(
          "type" -> "image_url",
          "image_url" -> Json.obj("url" -> "https://example.com/image.png")
        )
      )
    }
  }
}
