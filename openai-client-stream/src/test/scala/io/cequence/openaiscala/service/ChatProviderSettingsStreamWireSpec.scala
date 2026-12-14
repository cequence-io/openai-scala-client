package io.cequence.openaiscala.service

import com.sun.net.httpserver.{HttpExchange, HttpHandler, HttpServer}
import io.cequence.openaiscala.domain.AssistantTool.FunctionTool
import io.cequence.openaiscala.domain._
import io.cequence.openaiscala.domain.settings.{CreateChatCompletionSettings, ReasoningEffort}
import io.cequence.openaiscala.service.OpenAIStreamedServiceImplicits._
import io.cequence.openaiscala.testkit.{StreamSpecSupport, TestEngines}
import io.cequence.wsclient.stream.AsyncStream
import org.scalatest.BeforeAndAfterAll
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.libs.json.{JsObject, Json}

import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import scala.concurrent.duration._
import scala.concurrent.{Await, ExecutionContext}

/**
 * Each `ChatProviderSettings` preset with rules applies them to the streams exactly as to the
 * sync calls, whichever factory builds the service - seen in the bodies a local server gets.
 */
class ChatProviderSettingsStreamWireSpec
    extends AnyWordSpec
    with Matchers
    with BeforeAndAfterAll
    with StreamSpecSupport {

  private implicit val ec: ExecutionContext = ExecutionContext.global

  private val server = HttpServer.create(new InetSocketAddress("localhost", 0), 0)
  @volatile private var lastBody: JsObject = Json.obj()

  private val chatResponse =
    """{"id":"c","object":"chat.completion","created":1700000000,"model":"m","choices":[{"index":0,"message":{"role":"assistant","content":"Hi"},"finish_reason":"stop"}]}"""

  private val chatStream =
    """data: {"id":"c","object":"chat.completion.chunk","created":1700000000,"model":"m","choices":[{"index":0,"delta":{"role":"assistant","content":"Hi"},"finish_reason":"stop"}]}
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
          val (response, contentType) =
            if ((lastBody \ "stream").asOpt[Boolean].contains(true))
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

  private val messages = Seq(UserMessage("Hello!"))
  private val tools = Seq(
    FunctionTool(
      "now",
      parameters = JsonSchema.Object(
        Seq("zone" -> JsonSchema.Nullable(JsonSchema.String())),
        required = Seq("zone")
      )
    )
  )

  // the presets whose tools' nullable fields go out as optional ones
  private val optionalToolFields = Set("cerebras", "togetherAI", "meta")

  // preset, a model with rules, an effort it does not take and the one sent (None = left out)
  private val cases = Seq(
    (
      "cerebras",
      ChatProviderSettings.cerebras,
      "gpt-oss-120b",
      ReasoningEffort.low,
      Some("low")
    ),
    (
      "openRouter",
      ChatProviderSettings.openRouter,
      "subquadratic/subq-savant-1.4",
      ReasoningEffort.none,
      Some("low")
    ),
    (
      "vercel",
      ChatProviderSettings.vercel,
      "subquadratic/subq-savant-1.4",
      ReasoningEffort.none,
      Some("low")
    ),
    (
      "mistral",
      ChatProviderSettings.mistral,
      "mistral-large-4",
      ReasoningEffort.none,
      Some("low")
    ),
    (
      "minimax",
      ChatProviderSettings.minimax,
      Models.minimax.minimax_m4,
      ReasoningEffort.none,
      Some("minimal")
    ),
    (
      "minimaxChina",
      ChatProviderSettings.minimaxChina,
      Models.minimax.minimax_m3,
      ReasoningEffort.none,
      None
    ),
    (
      "meta",
      ChatProviderSettings.meta,
      "muse-ember-1.1",
      ReasoningEffort.none,
      Some("minimal")
    ),
    (
      "fireworks",
      ChatProviderSettings.fireworks,
      "accounts/fireworks/models/muse-spark-open",
      ReasoningEffort.none,
      Some("minimal")
    ),
    (
      "togetherAI",
      ChatProviderSettings.togetherAI,
      "meta-models/Muse-Spark-Open-816B-A42B",
      ReasoningEffort.max,
      Some("xhigh")
    ),
    (
      "openRouter",
      ChatProviderSettings.openRouter,
      "meta/muse-spark-open",
      ReasoningEffort.none,
      Some("minimal")
    ),
    (
      "vercel",
      ChatProviderSettings.vercel,
      "meta/muse-spark-open",
      ReasoningEffort.none,
      Some("minimal")
    ),
    (
      "subq",
      ChatProviderSettings.subq,
      "subq-savant-1.4",
      ReasoningEffort.none,
      Some("low")
    ),
    (
      "bedrock",
      ChatProviderSettings.bedrock("us-east-1"),
      "us.amazon.ergo-1.0",
      ReasoningEffort.none,
      Some("low")
    )
  )

  private def local(preset: ProviderSettings): ProviderSettings =
    preset.copy(coreUrl = s"http://localhost:${server.getAddress.getPort}/v1/")

  // what a request carries besides its being a stream
  private def content(body: JsObject): JsObject = body - "stream" - "stream_options"

  private def streamedBody(stream: AsyncStream[_]): JsObject = {
    lastBody = Json.obj()
    runStream(stream, 20.seconds)
    (lastBody \ "stream").as[Boolean] shouldBe true
    content(lastBody)
  }

  private def checkStreams(
    service: OpenAIChatCompletionStreamedServiceExtra,
    settings: CreateChatCompletionSettings,
    plain: JsObject,
    withTools: JsObject
  ) = {
    streamedBody(service.createChatCompletionStreamed(messages, settings)) shouldBe plain
    streamedBody(service.createChatCompletionStreamedTyped(messages, settings)) shouldBe plain
    streamedBody(
      service.createChatToolCompletionStreamed(messages, tools, None, settings)
    ) shouldBe withTools
  }

  "a preset's rules" should {
    cases.foreach { case (name, preset, model, effort, expected) =>
      s"reach the streams as they reach the sync calls ($name, $model)" in {
        val provider = local(preset)
        val settings = CreateChatCompletionSettings(model, reasoning_effort = Some(effort))
        val engine = TestEngines.streaming()
        val merged = OpenAIChatCompletionServiceFactory.withStreaming(provider, "key", None)
        val streamedOnly = OpenAIChatCompletionStreamedServiceFactory(provider, "key", None)

        try {
          Await.result(merged.createChatCompletion(messages, settings), 20.seconds)
          val plain = content(lastBody)
          (plain \ "reasoning_effort").asOpt[String] shouldBe expected

          Await.result(
            merged.createChatToolCompletion(messages, tools, None, settings),
            20.seconds
          )
          val withTools = content(lastBody)
          (withTools \ "reasoning_effort").asOpt[String] shouldBe expected
          (withTools \ "tools" \ 0 \ "function" \ "parameters" \ "required")
            .asOpt[Seq[String]]
            .exists(_.nonEmpty) shouldBe !optionalToolFields(name)

          Seq[OpenAIChatCompletionStreamedServiceExtra](
            merged,
            streamedOnly,
            OpenAIChatCompletionServiceFactory.withStreaming
              .withEngine(engine, provider, "key"),
            OpenAIChatCompletionStreamedServiceFactory.withEngine(engine, provider, "key")
          ).foreach(checkStreams(_, settings, plain, withTools))
        } finally {
          merged.close()
          streamedOnly.close()
          engine.close()
        }
      }
    }

    "drop the penalties Gemini's OpenAI endpoint refuses from the streams too" in {
      val service =
        OpenAIChatCompletionStreamedServiceFactory(
          local(ChatProviderSettings.gemini),
          "key",
          None
        )
      val settings = CreateChatCompletionSettings(
        Models.google.gemini_4_argon,
        temperature = Some(0.5),
        presence_penalty = Some(0.5),
        frequency_penalty = Some(0.5)
      )
      try {
        val body = streamedBody(service.createChatCompletionStreamed(messages, settings))
        body.keys should contain("temperature")
        body.keys should contain noneOf ("presence_penalty", "frequency_penalty")
      } finally service.close()
    }
  }
}
