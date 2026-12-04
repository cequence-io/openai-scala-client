package io.cequence.openaiscala.service.adapter

import io.cequence.openaiscala.OpenAIScalaServerErrorException
import io.cequence.openaiscala.RetryHelpers.RetrySettings
import io.cequence.openaiscala.domain.response.{
  ChatCompletionChoiceInfo,
  ChatCompletionResponse
}
import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettings
import io.cequence.openaiscala.domain.{AssistantMessage, BaseMessage, UserMessage}
import io.cequence.openaiscala.service.OpenAIChatCompletionService
import io.cequence.wsclient.stream.AsyncCall
import org.scalatest.concurrent.ScalaFutures
import org.scalatest.matchers.should.Matchers
import org.scalatest.time.{Seconds, Span}
import org.scalatest.wordspec.AnyWordSpec

import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger
import scala.collection.JavaConverters._
import scala.concurrent.duration._
import scala.concurrent.{ExecutionContext, Future}

/**
 * The retry adapter over a call twin (since 2.1.0): every attempt is a new run of the wrapped
 * service's call (never its Future method), and the retry line names the Future method.
 */
class RetryServiceAdapterCallSpec extends AnyWordSpec with Matchers with ScalaFutures {

  private implicit val ec: ExecutionContext = ExecutionContext.global
  private implicit val retrySettings: RetrySettings =
    RetrySettings(maxRetries = 2).constantInterval(10.millis)

  override implicit val patienceConfig: PatienceConfig = PatienceConfig(Span(10, Seconds))

  // fails its first call run with a retryable error, then answers; its Future method is not
  // meant to be used by a call
  private class FlakyOnce extends OpenAIChatCompletionService {
    val callRuns = new AtomicInteger(0)
    val futureCalls = new AtomicInteger(0)

    override def createChatCompletion(
      messages: Seq[BaseMessage],
      settings: CreateChatCompletionSettings
    ): Future[ChatCompletionResponse] = {
      futureCalls.incrementAndGet()
      Future.successful(response("future"))
    }

    override def createChatCompletionCall(
      messages: Seq[BaseMessage],
      settings: CreateChatCompletionSettings
    ): AsyncCall[ChatCompletionResponse] =
      AsyncCall.defer {
        if (callRuns.incrementAndGet() == 1)
          AsyncCall.failed(new OpenAIScalaServerErrorException("overloaded"))
        else
          AsyncCall.successful(response("call"))
      }

    override def close(): Unit = ()
  }

  private def response(content: String) = ChatCompletionResponse(
    id = "id",
    created = new java.util.Date(0L),
    model = "m",
    system_fingerprint = None,
    choices = Seq(ChatCompletionChoiceInfo(AssistantMessage(content), 0, Some("stop"), None)),
    usage = None,
    originalResponse = None
  )

  "the retry adapter" should {

    "retry a call twin through the wrapped service's call, logging the Future method's name" in {
      val flaky = new FlakyOnce
      val lines = new ConcurrentLinkedQueue[String]()
      val retried = OpenAIServiceAdapters.forChatCompletionService.retry(
        flaky,
        log = Some(line => { lines.add(line); () })
      )

      val call = retried.createChatCompletionCall(
        Seq(UserMessage("hi")),
        CreateChatCompletionSettings("m")
      )
      flaky.callRuns.get shouldBe 0 // lazy: nothing runs before the call does

      call.toFuture.futureValue.choices.head.message.content shouldBe "call"
      flaky.callRuns.get shouldBe 2
      flaky.futureCalls.get shouldBe 0
      lines.asScala.toList.exists(_.contains("CreateChatCompletion call failed")) shouldBe true
    }
  }
}
