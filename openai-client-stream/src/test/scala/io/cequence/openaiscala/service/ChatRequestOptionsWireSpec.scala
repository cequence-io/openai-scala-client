package io.cequence.openaiscala.service

import com.sun.net.httpserver.{HttpExchange, HttpHandler, HttpServer}
import io.cequence.openaiscala.domain.AssistantTool.FunctionTool
import io.cequence.openaiscala.domain.settings.ToolChoiceSettingsOps._
import io.cequence.openaiscala.domain.settings.{CreateChatCompletionSettings, ToolChoiceMode}
import io.cequence.openaiscala.domain.{
  ImageDetail,
  ImageURLContent,
  JsonSchema,
  TextContent,
  UserMessage,
  UserSeqMessage
}
import io.cequence.openaiscala.service.OpenAIStreamedServiceImplicits._
import io.cequence.openaiscala.testkit.StreamSpecSupport
import org.scalatest.BeforeAndAfterAll
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.libs.json.{JsObject, Json}

import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import scala.concurrent.duration.DurationInt
import scala.concurrent.{Await, ExecutionContext}

/**
 * What the OpenAI-shaped chat body carries since 2.1.0: the streamed usage on the
 * OpenAI-shaped stream, an image's detail level and the neutral tool choice mode - and the
 * adapter-only key of that mode never on the wire.
 */
class ChatRequestOptionsWireSpec
    extends AnyWordSpec
    with Matchers
    with BeforeAndAfterAll
    with StreamSpecSupport {

  private implicit val ec: ExecutionContext = ExecutionContext.global

  private val server = HttpServer.create(new InetSocketAddress("localhost", 0), 0)
  @volatile private var lastBody: JsObject = Json.obj()

  private val chatResponse =
    """{"id":"c1","object":"chat.completion","created":1700000000,"model":"m","choices":[{"index":0,"message":{"role":"assistant","content":"Hi"},"finish_reason":"stop"}],"usage":{"prompt_tokens":1,"completion_tokens":1,"total_tokens":2}}"""

  private val chatStream =
    """data: {"id":"c1","object":"chat.completion.chunk","created":1700000000,"model":"m","choices":[{"index":0,"delta":{"role":"assistant","content":"Hi"},"finish_reason":"stop"}]}
      |
      |data: {"id":"c1","object":"chat.completion.chunk","created":1700000000,"model":"m","choices":[],"usage":{"prompt_tokens":1,"completion_tokens":1,"total_tokens":2}}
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

  override protected def afterAll(): Unit = server.stop(0)

  private lazy val service =
    OpenAIChatCompletionServiceFactory.withStreaming(
      s"http://localhost:${server.getAddress.getPort}/v1/"
    )

  private val settings = CreateChatCompletionSettings("m")
  private val messages = Seq(UserMessage("hi"))

  "the OpenAI-shaped stream" should {

    "ask for the usage chunk, and report it" in {
      val chunks =
        runStream(service.createChatCompletionStreamed(messages, settings), 20.seconds)

      (lastBody \ "stream_options" \ "include_usage").as[Boolean] shouldBe true
      chunks.flatMap(_.usage).map(_.total_tokens) shouldBe Seq(2)
    }

    "keep the caller's own stream_options" in {
      runStream(
        service.createChatCompletionStreamed(
          messages,
          settings.copy(extra_params = Map("stream_options" -> Map("include_usage" -> false)))
        ),
        20.seconds
      )

      (lastBody \ "stream_options" \ "include_usage").as[Boolean] shouldBe false
    }
  }

  "an image" should {

    "carry its detail level" in {
      Await.result(
        service.createChatCompletion(
          Seq(
            UserSeqMessage(
              Seq(
                TextContent("Look"),
                ImageURLContent("https://x/i.png", Some(ImageDetail.high))
              )
            )
          ),
          settings
        ),
        20.seconds
      )

      ((lastBody \ "messages")(0) \ "content")(1) shouldBe Json.obj(
        "type" -> "image_url",
        "image_url" -> Json.obj("url" -> "https://x/i.png", "detail" -> "high")
      )
    }
  }

  "a tool choice mode" should {

    "go out as tool_choice, its adapter-only key not at all" in {
      val weather =
        FunctionTool("get_weather", parameters = JsonSchema.Object(properties = Nil))

      Await.result(
        service.createChatToolCompletion(
          messages,
          Seq(weather),
          settings = settings.setToolChoice(ToolChoiceMode.Required)
        ),
        20.seconds
      )
      (lastBody \ "tool_choice").as[String] shouldBe "required"
      lastBody.keys.exists(_.startsWith("openai_scala_client")) shouldBe false

      runStream(
        service.createChatToolCompletionStreamed(
          messages,
          Seq(weather),
          settings = settings.setToolChoice(ToolChoiceMode.Disabled)
        ),
        20.seconds
      )
      (lastBody \ "tool_choice").as[String] shouldBe "none"
      lastBody.keys.exists(_.startsWith("openai_scala_client")) shouldBe false
    }
  }
}
