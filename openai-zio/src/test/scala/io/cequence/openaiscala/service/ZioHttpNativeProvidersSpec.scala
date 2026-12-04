package io.cequence.openaiscala.service

import com.sun.net.httpserver.{HttpExchange, HttpHandler, HttpServer}
import io.cequence.openaiscala.anthropic.domain.Message
import io.cequence.openaiscala.anthropic.domain.settings.AnthropicCreateMessageSettings
import io.cequence.openaiscala.anthropic.service.{AnthropicServiceFactory, AnthropicServiceZIO}
import io.cequence.openaiscala.domain.guardrails.{GuardrailCheck, ModelGuardrailSettings}
import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettings
import io.cequence.openaiscala.domain.{Models, UserMessage}
import io.cequence.openaiscala.gemini.domain.{ChatRole, Content}
import io.cequence.openaiscala.gemini.domain.settings.GenerateContentSettings
import io.cequence.openaiscala.gemini.service.impl.GeminiAtUrl
import io.cequence.openaiscala.gemini.service.{GeminiServiceFactory, GeminiServiceZIO}
import io.cequence.openaiscala.perplexity.domain.agent.{
  AgentInput,
  CreateAgentResponseSettings
}
import io.cequence.openaiscala.perplexity.service.{SonarServiceFactory, SonarServiceZIO}
import io.cequence.openaiscala.RetryHelpers.RetrySettings
import io.cequence.openaiscala.domain.response.ChatChunk
import io.cequence.openaiscala.service.OpenAIChatCompletionExtraZIO._
import io.cequence.openaiscala.service.OpenAIStreamedServiceImplicits._
import io.cequence.openaiscala.domain.{ChatCompletionObservation, ChatCompletionOutcome}
import io.cequence.openaiscala.domain.settings.ObservationSettingsOps._
import io.cequence.wsclient.stream.ZioInterop._
import io.cequence.openaiscala.service.adapter.OpenAIServiceAdapters
import io.cequence.openaiscala.service.guardrails.ModelGuardrail
import io.cequence.openaiscala.typesafe.service.{TypeSafeServiceFactory, TypeSafeServiceZIO}
import io.cequence.wsclient.domain.WsRequestContext
import io.cequence.wsclient.service.spi.{TransportSettings, WSClientEngineRegistry}
import io.cequence.wsclient.stream.CallDiagnostics
import org.scalatest.BeforeAndAfterAll
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import zio.{FiberRef, Runtime, Unsafe, ZIO}

import java.io.IOException
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.{CountDownLatch, TimeUnit}
import scala.concurrent.ExecutionContext

/**
 * Native ZIO everywhere (since 2.1.0): on the zio-http engine every provider's plain calls and
 * the chat adapters run as the engine's own effect - no bridge (`CallDiagnostics.counted`), so
 * interrupting the Task aborts the request - and a ZIO callback handed to a call runs in the
 * calling fiber. Complements [[ZioHttpNativeCallsSpec]] (the OpenAI chat / Responses routes,
 * the JSON helper, the decision routines).
 */
class ZioHttpNativeProvidersSpec extends AnyWordSpec with Matchers with BeforeAndAfterAll {

  private implicit val ec: ExecutionContext = ExecutionContext.global

  private val chatBody =
    """{"id":"chatcmpl_1","object":"chat.completion","created":1700000000,"model":"gpt-5.4",
      |"choices":[{"index":0,"message":{"role":"assistant","content":"Oslo"},"finish_reason":"stop"}],
      |"usage":{"prompt_tokens":10,"completion_tokens":2,"total_tokens":12}}""".stripMargin

  // the guard's verdict: the one check passes
  private val guardBody =
    """{"id":"chatcmpl_g","object":"chat.completion","created":1700000000,"model":"gpt-5.4-mini",
      |"choices":[{"index":0,"message":{"role":"assistant","content":"{\"mentions_x\":false}"},"finish_reason":"stop"}],
      |"usage":{"prompt_tokens":10,"completion_tokens":2,"total_tokens":12}}""".stripMargin

  private val embeddingsBody =
    """{"object":"list","data":[{"object":"embedding","embedding":[0.1,0.2],"index":0}],
      |"model":"text-embedding-3-small","usage":{"prompt_tokens":1,"total_tokens":1}}""".stripMargin

  private val modelBody =
    """{"id":"gpt-5.4","object":"model","created":1700000000,"owned_by":"openai"}"""

  private val anthropicBody =
    """{"id":"msg_1","type":"message","role":"assistant","model":"claude-x",
      |"content":[{"type":"text","text":"Hi"}],"stop_reason":"end_turn","stop_sequence":null,
      |"usage":{"input_tokens":5,"output_tokens":1}}""".stripMargin

  private val geminiBody =
    """{"candidates":[{"content":{"parts":[{"text":"Hi"}],"role":"model"},"finishReason":"STOP","index":0}],
      |"usageMetadata":{"promptTokenCount":2,"candidatesTokenCount":1,"totalTokenCount":3},
      |"modelVersion":"gemini-2.5-flash"}""".stripMargin

  private val agentBody =
    """{"id":"resp_1","object":"response","created_at":1790000000,"model":"openai/gpt-6-luna",
      |"status":"completed","output":[{"type":"message","id":"msg_1","status":"completed","role":"assistant",
      |"content":[{"type":"output_text","text":"Oslo","annotations":[]}]}],
      |"usage":{"input_tokens":10,"output_tokens":2,"total_tokens":12}}""".stripMargin

  // the Responses API's shape, as Perplexity's v1/responses alias answers
  private val responsesBody =
    """{"id":"resp_1","object":"response","created_at":1700000000,"status":"completed","model":"openai/gpt-6-luna",
      |"output":[{"type":"message","id":"msg_1","status":"completed","role":"assistant","content":[{"type":"output_text","text":"Oslo","annotations":[]}]}],
      |"parallel_tool_calls":true,"text":{"format":{"type":"text"}},
      |"usage":{"input_tokens":10,"input_tokens_details":{"cached_tokens":0},"output_tokens":2,"output_tokens_details":{"reasoning_tokens":0},"total_tokens":12}}""".stripMargin

  private def chunk(text: String) =
    s"""data: {"id":"c1","object":"chat.completion.chunk","created":1700000000,"model":"gpt-5.4","choices":[{"index":0,"delta":{"content":"$text"},"finish_reason":null}]}\n\n"""

  private val chatStreamBody =
    chunk("Os") + chunk("lo") + "data: [DONE]\n\n"

  // every byte value - the downloads are binary
  private val downloadBytes = (0 to 255).map(_.toByte).toArray

  private val sessionEventsBody =
    ": connected\n\n" +
      "event: message\ndata: {\"type\":\"session.status_idle\",\"id\":\"ev_1\"}\n\n"

  private val decisionModelsBody =
    """{"models":[{"name":"jev-latest","description":"Jev","release_date":"2026-10-14"}]}"""

  private val server = HttpServer.create(new InetSocketAddress("localhost", 0), 0)
  private lazy val baseUrl = s"http://localhost:${server.getAddress.getPort}"

  private val zioHttp =
    WSClientEngineRegistry.outputStreamed(TransportSettings(), Some("zio-http"))

  private val context = WsRequestContext(authHeaders = Seq("Authorization" -> "Bearer k"))

  private lazy val openAIService =
    OpenAIServiceFactory.customEngineInstance(zioHttp, s"$baseUrl/", context)
  private lazy val openAI = OpenAIServiceZIO(openAIService)

  private lazy val guardService =
    OpenAIServiceFactory.customEngineInstance(zioHttp, s"$baseUrl/guard/", context)

  // the factories discover the highest-priority streaming engine: zio-http here
  private lazy val anthropicService =
    AnthropicServiceFactory.customInstance(
      s"$baseUrl/anthropic/",
      WsRequestContext(authHeaders = Seq("x-api-key" -> "k"))
    )
  private lazy val anthropic = AnthropicServiceZIO(anthropicService)
  private lazy val slowAnthropicService =
    AnthropicServiceFactory.customInstance(
      s"$baseUrl/anthropic-slow/",
      WsRequestContext(authHeaders = Seq("x-api-key" -> "k"))
    )
  private lazy val anthropicSlow = AnthropicServiceZIO(slowAnthropicService)

  private lazy val geminiService = GeminiAtUrl(s"$baseUrl/v1beta/", zioHttp)
  private lazy val gemini = GeminiServiceZIO(geminiService)

  private lazy val perplexity =
    SonarServiceZIO(SonarServiceFactory.withEngine(zioHttp, "k", Some(s"$baseUrl/pplx/")))

  private lazy val decisions = TypeSafeServiceZIO(
    TypeSafeServiceFactory.withEngine(
      zioHttp,
      apiKey = "k",
      baseUrl = baseUrl,
      defaultModel = "jev-latest"
    )
  )

  @volatile private var slowReceived = new CountDownLatch(1)
  @volatile private var slowAborted = new CountDownLatch(1)

  override protected def beforeAll(): Unit = {
    server.createContext("/chat/completions", replyOrStream(chatBody, chatStreamBody))
    server.createContext("/guard/chat/completions", reply(guardBody))
    server.createContext("/embeddings", reply(embeddingsBody))
    server.createContext("/models/", reply(modelBody))
    server.createContext("/anthropic/messages", reply(anthropicBody))
    server.createContext(
      "/v1beta/models/",
      replyOrStream(geminiBody, s"data: ${geminiBody.replace("\n", "")}\n\n")
    )
    server.createContext("/files/", replyBytes(downloadBytes))
    server.createContext("/audio/speech", replyBytes(downloadBytes))
    server.createContext("/anthropic/sessions/", replySse(sessionEventsBody))
    server.createContext("/pplx/v1/agent", reply(agentBody))
    server.createContext("/pplx/v1/responses", reply(responsesBody))
    server.createContext("/v1/models", reply(decisionModelsBody))
    // headers at once, then a byte every 50 ms: the request stays in flight until the client
    // lets go - a write fails once it has
    server.createContext(
      "/anthropic-slow/messages",
      new HttpHandler {
        override def handle(exchange: HttpExchange): Unit = {
          exchange.getRequestBody.readAllBytes()
          exchange.getResponseHeaders.add("Content-Type", "application/json")
          exchange.sendResponseHeaders(200, 0)
          slowReceived.countDown()
          val out = exchange.getResponseBody
          try {
            (1 to 300).foreach { _ =>
              out.write(' '.toInt)
              out.flush()
              Thread.sleep(50)
            }
          } catch {
            case _: IOException => slowAborted.countDown()
          } finally exchange.close()
        }
      }
    )
    server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool())
    server.start()
  }

  override protected def afterAll(): Unit = {
    run(openAI.close)
    guardService.close()
    run(anthropic.close)
    run(anthropicSlow.close)
    run(gemini.close)
    run(perplexity.close)
    run(decisions.close)
    zioHttp.close()
    server.stop(0)
  }

  private def reply(body: String): HttpHandler =
    new HttpHandler {
      override def handle(exchange: HttpExchange): Unit = {
        exchange.getRequestBody.readAllBytes()
        val bytes = body.getBytes(StandardCharsets.UTF_8)
        exchange.getResponseHeaders.add("Content-Type", "application/json")
        exchange.sendResponseHeaders(200, bytes.length.toLong)
        exchange.getResponseBody.write(bytes)
        exchange.close()
      }
    }

  // a streamed request (OpenAI's `"stream":true`, Gemini's `streamGenerateContent`) gets the SSE
  // the request bodies the OpenAI-shaped endpoints got
  private val requestBodies = new java.util.concurrent.ConcurrentLinkedQueue[String]()

  private def replyOrStream(
    body: String,
    sse: String
  ): HttpHandler =
    new HttpHandler {
      override def handle(exchange: HttpExchange): Unit = {
        val request =
          new String(exchange.getRequestBody.readAllBytes(), StandardCharsets.UTF_8)
        requestBodies.add(request)
        val streamed =
          request.replace(" ", "").contains("\"stream\":true") ||
            exchange.getRequestURI.getPath.contains("streamGenerateContent")
        val (contentType, text) =
          if (streamed)
            ("text/event-stream", sse)
          else
            ("application/json", body)
        val bytes = text.getBytes(StandardCharsets.UTF_8)
        exchange.getResponseHeaders.add("Content-Type", contentType)
        exchange.sendResponseHeaders(200, bytes.length.toLong)
        exchange.getResponseBody.write(bytes)
        exchange.close()
      }
    }

  private def replyBytes(bytes: Array[Byte]): HttpHandler =
    new HttpHandler {
      override def handle(exchange: HttpExchange): Unit = {
        exchange.getRequestBody.readAllBytes()
        exchange.getResponseHeaders.add("Content-Type", "application/octet-stream")
        exchange.sendResponseHeaders(200, bytes.length.toLong)
        exchange.getResponseBody.write(bytes)
        exchange.close()
      }
    }

  private def replySse(body: String): HttpHandler =
    new HttpHandler {
      override def handle(exchange: HttpExchange): Unit = {
        exchange.getRequestBody.readAllBytes()
        val bytes = body.getBytes(StandardCharsets.UTF_8)
        exchange.getResponseHeaders.add("Content-Type", "text/event-stream")
        exchange.sendResponseHeaders(200, bytes.length.toLong)
        exchange.getResponseBody.write(bytes)
        exchange.close()
      }
    }

  private def run[A](effect: ZIO[Any, Throwable, A]): A =
    Unsafe.unsafe(implicit unsafe =>
      Runtime.default.unsafe.run(effect).getOrThrowFiberFailure()
    )

  // the Task's result and the bridges its run built
  private def counted[A](task: => ZIO[Any, Throwable, A]): (A, Long) = {
    val (built, bridges) = CallDiagnostics.counted(task)
    (run(built), bridges.get)
  }

  private val messages = Seq(UserMessage("hi"))
  private val gpt54 = CreateChatCompletionSettings(Models.openai.gpt_5_4)

  "OpenAI's other endpoints" should {

    "create embeddings with no bridge" in {
      val (response, bridges) = counted(openAI.createEmbeddings(Seq("hi")))
      response.data.head.embedding shouldBe Seq(0.1, 0.2)
      bridges shouldBe 0
    }

    "retrieve a model with no bridge" in {
      val (model, bridges) = counted(openAI.retrieveModel("gpt-5.4"))
      model.map(_.id) shouldBe Some("gpt-5.4")
      bridges shouldBe 0
    }
  }

  "Anthropic" should {

    "create a message with no bridge" in {
      val (response, bridges) = counted(
        anthropic.createMessage(
          Seq(Message.UserMessage("hi")),
          AnthropicCreateMessageSettings(model = "claude-x", max_tokens = 10)
        )
      )
      response.id shouldBe "msg_1"
      bridges shouldBe 0
    }

    "complete a chat through the OpenAI adapter with no bridge" in {
      val adapter =
        OpenAIChatCompletionServiceZIO(AnthropicServiceFactory.asOpenAI(anthropicService))
      val (response, bridges) =
        counted(
          adapter.createChatCompletion(messages, CreateChatCompletionSettings("claude-x"))
        )
      response.contentHead shouldBe "Hi"
      bridges shouldBe 0
    }

    "abort the request when the Task is interrupted" in {
      slowReceived = new CountDownLatch(1)
      slowAborted = new CountDownLatch(1)

      val exit = run(
        for {
          fiber <- anthropicSlow
            .createMessage(
              Seq(Message.UserMessage("hi")),
              AnthropicCreateMessageSettings(model = "claude-x", max_tokens = 10)
            )
            .fork
          _ <- ZIO.attemptBlocking(slowReceived.await(20, TimeUnit.SECONDS))
          exit <- fiber.interrupt
        } yield exit
      )

      exit.isInterrupted shouldBe true
      slowAborted.await(10, TimeUnit.SECONDS) shouldBe true
    }
  }

  "Gemini" should {

    "generate content with no bridge" in {
      val (response, bridges) = counted(
        gemini.generateContent(
          Seq(Content.textPart("hi", ChatRole.User)),
          GenerateContentSettings(model = "gemini-2.5-flash")
        )
      )
      response.contentHeadText shouldBe "Hi"
      bridges shouldBe 0
    }

    "complete a chat through the OpenAI adapter with no bridge" in {
      val adapter =
        OpenAIChatCompletionServiceZIO(GeminiServiceFactory.asOpenAI(geminiService))
      val (response, bridges) = counted(
        adapter
          .createChatCompletion(messages, CreateChatCompletionSettings("gemini-2.5-flash"))
      )
      response.contentHead shouldBe "Hi"
      bridges shouldBe 0
    }
  }

  "Perplexity" should {

    "create an agent response with no bridge" in {
      val (response, bridges) = counted(
        perplexity.createAgentResponse(
          AgentInput.Text("hi"),
          CreateAgentResponseSettings(model = Some("openai/gpt-6-luna"))
        )
      )
      response.id shouldBe "resp_1"
      bridges shouldBe 0
    }

    "complete a chat through the agent's OpenAI adapter with no bridge" in {
      val adapter = OpenAIChatCompletionServiceZIO(
        SonarServiceFactory.agentAsOpenAI("k", Some(s"$baseUrl/pplx/"))
      )
      val (response, bridges) = counted(
        adapter
          .createChatCompletion(messages, CreateChatCompletionSettings("openai/gpt-6-luna"))
      )
      response.contentHead shouldBe "Oslo"
      bridges shouldBe 0
    }
  }

  "a decision service" should {

    "list its models with no bridge" in {
      val (models, bridges) = counted(decisions.listModels)
      models.map(_.name) shouldBe Seq("jev-latest")
      bridges shouldBe 0
    }
  }

  "the chat adapters" should {

    val adapters = OpenAIServiceAdapters.forChatCompletionService

    "adapt the input with no bridge" in {
      val adapted = OpenAIChatCompletionServiceZIO(
        adapters.chatCompletionInput(identity, identity)(openAIService)
      )
      val (response, bridges) = counted(adapted.createChatCompletion(messages, gpt54))
      response.contentHead shouldBe "Oslo"
      bridges shouldBe 0
    }

    "route a model with no bridge" in {
      val routed = OpenAIChatCompletionServiceZIO(
        adapters.chatCompletionRouter(
          Map[OpenAIChatCompletionService, Seq[String]](openAIService -> Seq("gpt-5.4")),
          guardService
        )
      )
      val (response, bridges) = counted(routed.createChatCompletion(messages, gpt54))
      response.contentHead shouldBe "Oslo"
      bridges shouldBe 0
    }

    "check the input with a model guardrail and make the call with no bridge" in {
      val guarded = OpenAIChatCompletionServiceZIO(
        adapters.guardrails(input =
          Seq(
            ModelGuardrail(
              guardService,
              ModelGuardrailSettings(
                model = "gpt-5.4-mini",
                inputChecks = Seq(GuardrailCheck("mentions_x", "mention the letter x")),
                outputChecks = Nil
              )
            )
          )
        )(openAIService)
      )
      val (response, bridges) = counted(guarded.createChatCompletion(messages, gpt54))
      response.contentHead shouldBe "Oslo"
      bridges shouldBe 0
    }
  }

  "the full-service adapters" should {

    val adapters = OpenAIServiceAdapters.forFullService
    implicit val retrySettings: RetrySettings = RetrySettings(maxRetries = 2)

    "retry with no bridge" in {
      val retried = OpenAIServiceZIO(adapters.retry(openAIService))
      val (response, bridges) = counted(retried.createEmbeddings(Seq("hi")))
      response.data.head.embedding shouldBe Seq(0.1, 0.2)
      bridges shouldBe 0
    }

    "distribute the calls round robin with no bridge" in {
      val distributed = OpenAIServiceZIO(adapters.roundRobin(openAIService, openAIService))
      val (models, bridges) = counted(
        distributed.retrieveModel("gpt-5.4").zip(distributed.retrieveModel("gpt-5.4"))
      )
      models._1.map(_.id) shouldBe Some("gpt-5.4")
      models._2.map(_.id) shouldBe Some("gpt-5.4")
      bridges shouldBe 0
    }

    "log the calls with no bridge, named after the Future method" in {
      val lines = new java.util.concurrent.ConcurrentLinkedQueue[String]()
      val logged = OpenAIServiceZIO(adapters.log(openAIService, "openai", lines.add(_)))
      val (response, bridges) = counted(logged.createEmbeddings(Seq("hi")))
      response.data.head.embedding shouldBe Seq(0.1, 0.2)
      bridges shouldBe 0
      lines.toArray.toSeq shouldBe Seq("openai - calling 'createEmbeddings'")
    }
  }

  "the merged streamed service" should {

    "hand on every call with no bridge" in {
      val merged = OpenAIStreamedServiceZIO(
        OpenAIServiceFactory.withStreaming.customEngineInstance(zioHttp, s"$baseUrl/", context)
      )
      val (results, bridges) = counted(
        merged.createEmbeddings(Seq("hi")).zip(merged.createChatCompletion(messages, gpt54))
      )
      results._1.data.head.embedding shouldBe Seq(0.1, 0.2)
      results._2.contentHead shouldBe "Oslo"
      bridges shouldBe 0
    }
  }

  "the downloads" should {

    "read a file's content with no bridge" in {
      val (bytes, bridges) = counted(
        openAI
          .retrieveFileContentAsSource("file-1")
          .flatMap(body => ZIO.fromOption(body).orElseFail(new NoSuchElementException("none")))
          .flatMap(_.runCollect)
      )
      bytes.toArray.toSeq shouldBe downloadBytes.toSeq
      bridges shouldBe 0
    }

    "read a speech with no bridge" in {
      val (bytes, bridges) =
        counted(openAI.createAudioSpeech("hi").flatMap(_.runCollect))
      bytes.toArray.toSeq shouldBe downloadBytes.toSeq
      bridges shouldBe 0
    }
  }

  "a managed-agent session subscription" should {

    "open (preflighted) and stream its events with no bridge" in {
      val (events, bridges) =
        counted(anthropic.subscribeSessionEvents("s1").flatMap(_.runCollect))
      events.map(_.`type`).toList shouldBe List("session.status_idle")
      bridges shouldBe 0
    }
  }

  "the streams that start with a call" should {

    "stream Gemini through the OpenAI adapter (the cache step first) with no bridge" in {
      val adapter = OpenAIChatCompletionStreamedServiceExtraZIO(
        GeminiServiceFactory.asOpenAI(geminiService)
      )
      val (chunks, bridges) = counted(
        adapter
          .createChatCompletionStreamedTyped(
            messages,
            CreateChatCompletionSettings("gemini-2.5-flash")
          )
          .runCollect
      )
      chunks.collect { case ChatChunk.Text(text) => text }.mkString shouldBe "Hi"
      bridges shouldBe 0
    }

    "check the input of a guarded stream with no bridge" in {
      val streamed =
        OpenAIChatCompletionServiceFactory.withStreaming.withEngine(
          zioHttp,
          s"$baseUrl/",
          context
        )
      val guarded = OpenAIChatCompletionStreamedServiceExtraZIO(
        OpenAIServiceAdapters.guardrailsWithStreaming(input =
          Seq(
            ModelGuardrail(
              guardService,
              ModelGuardrailSettings(
                model = "gpt-5.4-mini",
                inputChecks = Seq(GuardrailCheck("mentions_x", "mention the letter x")),
                outputChecks = Nil
              )
            )
          )
        )(streamed)
      )
      val (chunks, bridges) =
        counted(guarded.createChatCompletionStreamedTyped(messages, gpt54).runCollect)
      chunks.collect { case ChatChunk.Text(text) => text }.mkString shouldBe "Oslo"
      bridges shouldBe 0
      streamed.close()
    }
  }

  "the chat observer" should {

    "run a ZIO observer natively, in the caller's fiber, with the context kept off the wire" in {
      val ref = Unsafe.unsafe(implicit unsafe => FiberRef.unsafe.make("unset"))
      val seen = new java.util.concurrent.ConcurrentLinkedQueue[String]()
      val observations =
        new java.util.concurrent.ConcurrentLinkedQueue[ChatCompletionObservation]()
      val runtime = Runtime.default

      val observed = OpenAIChatCompletionServiceZIO(
        OpenAIServiceAdapters.forChatCompletionService.chatCompletionObserve(observation =>
          ref.get.map { caller =>
            seen.add(caller)
            observations.add(observation)
            ()
          }.toAsyncCall(runtime)
        )(openAIService)
      )
      requestBodies.clear()

      val (response, bridges) = counted(
        ref.locally("caller")(
          observed.createChatCompletion(messages, gpt54.setObservationContext("request-7"))
        )
      )

      response.contentHead shouldBe "Oslo"
      bridges shouldBe 0
      seen.peek() shouldBe "caller"
      observations.peek().contextAs[String] shouldBe Some("request-7")
      observations.peek().outcome shouldBe a[ChatCompletionOutcome.Answered]
      requestBodies.size shouldBe 1
      requestBodies.peek() should not include ObservationContextParam
    }

    "keep the context off the wire without the observer too" in {
      requestBodies.clear()
      run(openAI.createChatCompletion(messages, gpt54.setObservationContext("request-8")))
      requestBodies.size shouldBe 1
      requestBodies.peek() should not include ObservationContextParam
    }

    "observe an interrupted call as cancelled" in {
      slowReceived = new CountDownLatch(1)
      slowAborted = new CountDownLatch(1)
      val outcomes = new java.util.concurrent.ConcurrentLinkedQueue[ChatCompletionOutcome]()

      val observed = OpenAIChatCompletionServiceZIO(
        OpenAIServiceAdapters.forChatCompletionService.chatCompletionObserve(observation =>
          io.cequence.wsclient.stream.AsyncCall.defer {
            outcomes.add(observation.outcome)
            io.cequence.wsclient.stream.AsyncCall.unit
          }
        )(AnthropicServiceFactory.asOpenAI(slowAnthropicService))
      )

      val exit = run(
        for {
          fiber <- observed
            .createChatCompletion(messages, CreateChatCompletionSettings("claude-x"))
            .fork
          _ <- ZIO.attemptBlocking(slowReceived.await(20, TimeUnit.SECONDS))
          exit <- fiber.interrupt
        } yield exit
      )

      exit.isInterrupted shouldBe true
      slowAborted.await(10, TimeUnit.SECONDS) shouldBe true
      outcomes.toArray.toList shouldBe List(ChatCompletionOutcome.Cancelled(None))
    }

    // the stream's observer runs ahead of its end signal: a consumer interrupted in that window
    // (one that stops right after the last element) must not take the run's observation along
    "deliver a stream's observation when its consumer is interrupted during the observer" in {
      val streamed =
        OpenAIChatCompletionServiceFactory.withStreaming.withEngine(
          zioHttp,
          s"$baseUrl/",
          context
        )
      val started = new CountDownLatch(1)
      val outcomes = new java.util.concurrent.ConcurrentLinkedQueue[ChatCompletionOutcome]()

      val observed = OpenAIChatCompletionStreamedServiceExtraZIO(
        OpenAIServiceAdapters.chatCompletionObserveWithStreaming(observation =>
          (ZIO.succeed(started.countDown()) *>
            ZIO.sleep(zio.Duration.fromMillis(300)) *>
            ZIO.succeed {
              outcomes.add(observation.outcome)
              ()
            }).toAsyncCall(Runtime.default)
        )(streamed)
      )

      run(
        for {
          fiber <- observed.createChatCompletionStreamedTyped(messages, gpt54).runDrain.fork
          _ <- ZIO.attemptBlocking(started.await(20, TimeUnit.SECONDS))
          _ <- fiber.interrupt
        } yield ()
      )

      // a detached observation may still be on its way
      val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3)
      while (outcomes.isEmpty && System.nanoTime() < deadline) Thread.sleep(20)

      outcomes.size shouldBe 1
      streamed.close()
    }
  }

  "a ZIO callback handed to a call" should {

    "run in the calling fiber, with no bridge" in {
      val ref = Unsafe.unsafe(implicit unsafe => FiberRef.unsafe.make("unset"))
      val seen = new AtomicReference[String]("not called")

      val (response, bridges) = counted(
        ref.locally("caller")(
          openAI.createChatCompletionWithFailover(
            messages,
            gpt54,
            failoverModels = Seq("gpt-5.4-mini"),
            failureMessage = "failed",
            filterModels = Some(models => ref.get.map { value => seen.set(value); models })
          )
        )
      )

      response.contentHead shouldBe "Oslo"
      seen.get shouldBe "caller"
      bridges shouldBe 0
    }
  }
}
