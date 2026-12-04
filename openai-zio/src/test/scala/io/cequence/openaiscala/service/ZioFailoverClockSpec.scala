package io.cequence.openaiscala.service

import com.sun.net.httpserver.{HttpExchange, HttpHandler, HttpServer}
import io.cequence.openaiscala.{
  OpenAIScalaBatchTimeoutException,
  OpenAIScalaChainStoppedException
}
import io.cequence.openaiscala.domain.response.{
  ChatCompletionResponse,
  ChatCompletionChoiceInfo
}
import io.cequence.openaiscala.domain.{
  AssistantMessage,
  ChatCompletionBatchInfo,
  ChatCompletionBatchRequest,
  ChatCompletionBatchResultItem,
  ChatCompletionBatchStatus,
  UserMessage
}
import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettings
import io.cequence.openaiscala.service.OpenAIChatCompletionExtraZIO._
import io.cequence.wsclient.domain.WsRequestContext
import io.cequence.wsclient.service.spi.{TransportSettings, WSClientEngineRegistry}
import org.scalatest.BeforeAndAfterAll
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import zio.test.{testEnvironment, TestClock}
import zio.{Runtime, Unsafe, ZIO}

import java.io.IOException
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.{ConcurrentLinkedQueue, CountDownLatch, TimeUnit}
import scala.concurrent.{ExecutionContext, Future}
import scala.concurrent.duration._

/**
 * The failover helpers' time on ZIO (since 2.1.0): the chain's time limit, a try's time limit
 * and the backoff between retries run on ZIO's `Clock` - a `TestClock` drives them, no wall
 * time passes - and a try cut short is interrupted, its zio-http request aborted. One engine
 * with the Future helpers (RetryEngine.runCall), compiled to ZIO. The limits stay below the
 * zio-http engine's own request timeout (120 s), which is on ZIO's Clock too: advancing the
 * TestClock past it fails the slow try first.
 */
class ZioFailoverClockSpec extends AnyWordSpec with Matchers with BeforeAndAfterAll {

  private implicit val ec: ExecutionContext = ExecutionContext.global

  private def chat(text: String) =
    s"""{"id":"c1","object":"chat.completion","created":1700000000,"model":"m",
       |"choices":[{"index":0,"message":{"role":"assistant","content":"$text"},"finish_reason":"stop"}],
       |"usage":{"prompt_tokens":1,"completion_tokens":1,"total_tokens":2}}""".stripMargin

  private val server = HttpServer.create(new InetSocketAddress("localhost", 0), 0)
  private val zioHttp =
    WSClientEngineRegistry.outputStreamed(TransportSettings(), Some("zio-http"))

  private lazy val service = OpenAIChatCompletionServiceZIO(
    OpenAIChatCompletionServiceFactory.withEngine(
      zioHttp,
      s"http://localhost:${server.getAddress.getPort}/",
      WsRequestContext(authHeaders = Seq("Authorization" -> "Bearer k"))
    )
  )

  // per test: the models asked, in order; the slow model's request seen / aborted
  private val asked = new ConcurrentLinkedQueue[String]()
  @volatile private var slowReceived = new CountDownLatch(1)
  @volatile private var slowAborted = new CountDownLatch(1)
  // the flaky model fails this many times with a 500, then answers
  private val flakyFailures = new AtomicInteger(0)

  override protected def beforeAll(): Unit = {
    server.createContext(
      "/chat/completions",
      new HttpHandler {
        override def handle(exchange: HttpExchange): Unit = {
          val body = new String(exchange.getRequestBody.readAllBytes(), StandardCharsets.UTF_8)
          val model =
            """"model"\s*:\s*"([^"]+)"""".r.findFirstMatchIn(body).map(_.group(1)).get
          asked.add(model)
          model match {
            case "slow" =>
              // headers at once, then a byte every 50 ms until the client lets go
              exchange.getResponseHeaders.add("Content-Type", "application/json")
              exchange.sendResponseHeaders(200, 0)
              slowReceived.countDown()
              val out = exchange.getResponseBody
              try {
                (1 to 600).foreach { _ =>
                  out.write(' '.toInt)
                  out.flush()
                  Thread.sleep(50)
                }
              } catch {
                case _: IOException => slowAborted.countDown()
              } finally exchange.close()

            case "flaky" if flakyFailures.getAndDecrement() > 0 =>
              val bytes = """{"error":{"message":"down","type":"server_error"}}""".getBytes
              exchange.sendResponseHeaders(500, bytes.length.toLong)
              exchange.getResponseBody.write(bytes)
              exchange.close()

            case other =>
              val bytes = chat(other).getBytes(StandardCharsets.UTF_8)
              exchange.getResponseHeaders.add("Content-Type", "application/json")
              exchange.sendResponseHeaders(200, bytes.length.toLong)
              exchange.getResponseBody.write(bytes)
              exchange.close()
          }
        }
      }
    )
    server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool())
    server.start()
  }

  override protected def afterAll(): Unit = {
    Unsafe.unsafe(implicit unsafe => Runtime.default.unsafe.run(service.close))
    zioHttp.close()
    server.stop(0)
  }

  // the effect under ZIO's test environment: its Clock is the TestClock
  private def runOnTestClock[A](effect: ZIO[Any, Throwable, A]): A =
    Unsafe.unsafe(implicit unsafe =>
      Runtime.default.unsafe.run(effect.provideLayer(testEnvironment)).getOrThrowFiberFailure()
    )

  // waits (bounded, on the wall clock) until the TestClock holds the sleeps `ready` asks for -
  // an adjust that runs before a sleep is registered never wakes it
  private def sleepsRegistered(
    ready: (java.time.Instant, List[java.time.Instant]) => Boolean
  ): ZIO[Any, Throwable, Unit] = {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20)
    def check: ZIO[Any, Throwable, Unit] =
      zio.Clock.instant.zip(TestClock.sleeps).flatMap { case (now, sleeps) =>
        if (ready(now, sleeps))
          ZIO.unit
        else if (System.nanoTime() > deadline)
          ZIO.fail(new IllegalStateException(s"The expected sleeps never came: $sleeps"))
        else
          ZIO.attemptBlocking(Thread.sleep(10)) *> check
      }
    check
  }

  private def reset(): Unit = {
    asked.clear()
    slowReceived = new CountDownLatch(1)
    slowAborted = new CountDownLatch(1)
  }

  private val messages = Seq(UserMessage("hi"))

  "the failover chain's time limit" should {

    "end the chain on the TestClock, aborting the try in flight" in {
      reset()
      val started = System.nanoTime()

      val outcome = runOnTestClock(
        for {
          fiber <- service
            .createChatCompletionWithFailover(
              messages,
              CreateChatCompletionSettings("slow"),
              failoverModels = Seq("fast"),
              failureMessage = "failed",
              policy = FailoverPolicy(timeLimit = Some(30.seconds))
            )
            .either
            .fork
          _ <- ZIO.attemptBlocking(slowReceived.await(20, TimeUnit.SECONDS))
          _ <- TestClock.adjust(zio.Duration.fromScala(31.seconds))
          outcome <- fiber.join
        } yield outcome
      )

      outcome.left.toOption.get shouldBe a[OpenAIScalaChainStoppedException]
      outcome.left.toOption.get.getMessage should include("time limit")
      slowAborted.await(10, TimeUnit.SECONDS) shouldBe true
      asked.toArray.toList shouldBe List("slow") // no new try after the limit
      (System.nanoTime() - started).nanos should be < 30.seconds
    }
  }

  "a try's time limit" should {

    "fail over on the TestClock, aborting the try it cut" in {
      reset()

      val response = runOnTestClock(
        for {
          fiber <- service
            .createChatCompletionWithFailover(
              messages,
              CreateChatCompletionSettings("slow"),
              failoverModels = Seq("fast"),
              failureMessage = "failed",
              policy = FailoverPolicy(attemptTimeout = Some(10.seconds))
            )
            .fork
          _ <- ZIO.attemptBlocking(slowReceived.await(20, TimeUnit.SECONDS))
          _ <- TestClock.adjust(zio.Duration.fromScala(11.seconds))
          response <- fiber.join
        } yield response
      )

      response.contentHead shouldBe "fast"
      slowAborted.await(10, TimeUnit.SECONDS) shouldBe true
      asked.toArray.toList shouldBe List("slow", "fast")
    }
  }

  "the backoff between retries" should {

    "wait for the TestClock" in {
      reset()
      flakyFailures.set(1)

      val (askedBeforeAdjust, response) = runOnTestClock(
        for {
          fiber <- service
            .createChatCompletionWithFailover(
              messages,
              CreateChatCompletionSettings("flaky"),
              failoverModels = Nil,
              maxRetries = Some(1),
              failureMessage = "failed"
            )
            .fork
          // the failed first try is in; the retry waits for its backoff on the TestClock (a
          // sleep within a minute - the engine's own request timeout is 120 s)
          _ <- sleepsRegistered(
            (
              now,
              sleeps
            ) => sleeps.exists(_.isBefore(now.plusSeconds(60)))
          )
          before <- ZIO.succeed(asked.size)
          // past the first backoff (3 s by default), well below the engine's own 120 s request
          // timeout - also on ZIO's Clock, it would fire on a longer advance
          _ <- TestClock.adjust(zio.Duration.fromScala(10.seconds))
          response <- fiber.join
        } yield (before, response)
      )

      askedBeforeAdjust shouldBe 1
      response.contentHead shouldBe "flaky"
      asked.toArray.toList shouldBe List("flaky", "flaky")
    }
  }

  // a batch that is in progress for `pollsUntilDone` polls, then completed
  private class ScriptedBatches(pollsUntilDone: Int) extends OpenAIChatCompletionBatchService {
    val polls = new AtomicInteger(0)

    override def createChatCompletionBatch(
      requests: Seq[ChatCompletionBatchRequest],
      settings: CreateChatCompletionSettings
    ): Future[ChatCompletionBatchInfo] =
      Future.successful(
        ChatCompletionBatchInfo("batch_1", ChatCompletionBatchStatus.InProgress, "in_progress")
      )

    override def getChatCompletionBatch(
      batchId: String,
      model: String
    ): Future[ChatCompletionBatchInfo] = Future.successful {
      if (polls.incrementAndGet() > pollsUntilDone)
        ChatCompletionBatchInfo(batchId, ChatCompletionBatchStatus.Completed, "completed")
      else
        ChatCompletionBatchInfo(batchId, ChatCompletionBatchStatus.InProgress, "in_progress")
    }

    override def retrieveChatCompletionBatchResults(
      batchId: String,
      model: String
    ): Future[Seq[ChatCompletionBatchResultItem]] =
      Future.successful(
        Seq(
          ChatCompletionBatchResultItem(
            "r1",
            Right(
              ChatCompletionResponse(
                id = "c1",
                created = new java.util.Date(),
                model = "m",
                system_fingerprint = None,
                choices = Seq(
                  ChatCompletionChoiceInfo(
                    AssistantMessage("{\"n\": 1}"),
                    0,
                    Some("stop"),
                    None
                  )
                ),
                usage = None,
                originalResponse = None
              )
            )
          )
        )
      )

    override def cancelChatCompletionBatch(
      batchId: String,
      model: String
    ): Future[ChatCompletionBatchInfo] =
      Future.successful(
        ChatCompletionBatchInfo(batchId, ChatCompletionBatchStatus.Cancelled, "x")
      )

    override def deleteChatCompletionBatch(
      batchId: String,
      model: String
    ): Future[Unit] = Future.unit
  }

  private val batchRequests = Seq(ChatCompletionBatchRequest("r1", Seq(UserMessage("hi"))))

  "the batch flow's polling" should {

    "wait for the TestClock between polls" in {
      val batches = new ScriptedBatches(pollsUntilDone = 2)
      val zioBatches = OpenAIChatCompletionBatchServiceZIO(batches)(Runtime.default)

      val (pollsBeforeAdjust, results) = runOnTestClock(
        for {
          fiber <- zioBatches
            .createChatCompletionBatchAndWaitForResults(
              batchRequests,
              CreateChatCompletionSettings("m"),
              pollingInterval = 1.minute
            )
            .fork
          _ <- sleepsRegistered(
            (
              _,
              sleeps
            ) => sleeps.nonEmpty
          ) // the first poll's interval
          before <- ZIO.succeed(batches.polls.get)
          _ <- TestClock.adjust(zio.Duration.fromScala(2.minutes))
          results <- fiber.join
        } yield (before, results)
      )

      pollsBeforeAdjust shouldBe 1
      batches.polls.get shouldBe 3
      results.map(_.customId) shouldBe Seq("r1")
    }

    "time out on the TestClock, naming the batch" in {
      val batches = new ScriptedBatches(pollsUntilDone = Int.MaxValue)
      val zioBatches = OpenAIChatCompletionBatchServiceZIO(batches)(Runtime.default)

      val outcome = runOnTestClock(
        for {
          fiber <- zioBatches
            .createChatCompletionBatchWithJSON[play.api.libs.json.JsValue](
              batchRequests,
              CreateChatCompletionSettings("m"),
              pollingInterval = 1.minute,
              timeout = Some(5.minutes)
            )
            .either
            .fork
          _ <- sleepsRegistered(
            (
              _,
              sleeps
            ) => sleeps.size >= 2
          ) // the interval, the limit
          _ <- TestClock.adjust(zio.Duration.fromScala(6.minutes))
          outcome <- fiber.join
        } yield outcome
      )

      val error = outcome.left.toOption.get
      error shouldBe a[OpenAIScalaBatchTimeoutException]
      error.getMessage should include("batch_1")
    }

    "take the results of a batch that finished after the last poll, when the limit passes" in {
      // polled once (in progress); the next poll is a minute away, the limit 30 s
      val batches = new ScriptedBatches(pollsUntilDone = 1)
      val zioBatches = OpenAIChatCompletionBatchServiceZIO(batches)(Runtime.default)

      val results = runOnTestClock(
        for {
          fiber <- zioBatches
            .createChatCompletionBatchAndWaitForResults(
              batchRequests,
              CreateChatCompletionSettings("m"),
              pollingInterval = 1.minute,
              timeout = Some(30.seconds)
            )
            .fork
          _ <- sleepsRegistered(
            (
              _,
              sleeps
            ) => sleeps.size >= 2
          ) // the interval, the limit
          _ <- TestClock.adjust(zio.Duration.fromScala(31.seconds))
          results <- fiber.join
        } yield results
      )

      // the last look at the limit found it done
      batches.polls.get shouldBe 2
      results.map(_.customId) shouldBe Seq("r1")
    }
  }
}
