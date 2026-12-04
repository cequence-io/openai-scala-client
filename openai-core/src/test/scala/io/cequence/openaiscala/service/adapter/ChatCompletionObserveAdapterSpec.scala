package io.cequence.openaiscala.service.adapter

import io.cequence.openaiscala.OpenAIScalaServerErrorException
import io.cequence.openaiscala.domain.ChatCompletionOutcome._
import io.cequence.openaiscala.domain.response.ChatChunk._
import io.cequence.openaiscala.domain.response._
import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettings
import io.cequence.openaiscala.domain.settings.ObservationSettingsOps._
import io.cequence.openaiscala.domain._
import io.cequence.openaiscala.service.{
  OpenAIChatCompletionService,
  OpenAIChatCompletionStreamedServiceExtra
}
import io.cequence.openaiscala.testkit.StreamSpecSupport
import io.cequence.wsclient.stream.{AsyncCall, AsyncStream}
import org.scalatest.concurrent.{Eventually, ScalaFutures}
import org.scalatest.matchers.should.Matchers
import org.scalatest.time.{Millis, Seconds, Span}
import org.scalatest.wordspec.AnyWordSpec

import java.util.concurrent.{ConcurrentLinkedQueue, CountDownLatch, TimeUnit}
import scala.collection.JavaConverters._
import scala.concurrent.duration._
import scala.concurrent.{ExecutionContext, Future, Promise}

/**
 * `chatCompletionObserve` / `...WithStreaming` (since 2.1.0): one observation per run - its
 * outcome (answered with tool calls, failed, cancelled), timings and the context, which never
 * reaches the provider; the observer never fails the call and is waited for or not.
 */
class ChatCompletionObserveAdapterSpec
    extends AnyWordSpec
    with Matchers
    with ScalaFutures
    with Eventually
    with StreamSpecSupport {

  private implicit val ec: ExecutionContext = ExecutionContext.global

  implicit override val patienceConfig: PatienceConfig =
    PatienceConfig(Span(10, Seconds), Span(20, Millis))

  private val messages = Seq(UserMessage("hi"))
  private val settings = CreateChatCompletionSettings("m")
  private val tools: Seq[ChatCompletionTool] = Seq(AssistantTool.FunctionTool("weather"))

  private def response(text: String) = ChatCompletionResponse(
    id = "r1",
    created = new java.util.Date(0L),
    model = "m",
    system_fingerprint = None,
    choices = Seq(ChatCompletionChoiceInfo(AssistantMessage(text), 0, Some("stop"), None)),
    usage = None,
    originalResponse = None
  )

  private val toolResponse = ChatToolCompletionResponse(
    id = "t1",
    created = new java.util.Date(0L),
    model = "m",
    system_fingerprint = None,
    choices = Seq(
      ChatToolCompletionChoiceInfo(
        AssistantToolMessage(tool_calls = Seq("c1" -> FunctionCallSpec("weather", "{}"))),
        0,
        Some("tool_calls")
      )
    ),
    usage = None
  )

  private def openAIChunk(
    text: String,
    finish: Option[String] = None
  ) = ChatCompletionChunkResponse(
    id = "s1",
    created = new java.util.Date(0L),
    model = "m",
    system_fingerprint = None,
    choices = Seq(
      ChatCompletionChoiceChunkInfo(
        ChunkMessageSpec(role = None, content = Some(text)),
        0,
        finish
      )
    ),
    usage = None
  )

  // a native (call / stream) provider recording the settings it was called with
  private class Provider(
    chat: () => AsyncCall[ChatCompletionResponse] = () =>
      AsyncCall.successful(response("Oslo")),
    typed: () => AsyncStream[ChatChunk] = () =>
      AsyncStream(
        Start("s1", "m"),
        Text("Os"),
        Text("lo"),
        Finish(FinishReason.stop, Some("stop"))
      )
  ) extends OpenAIChatCompletionService
      with OpenAIChatCompletionStreamedServiceExtra {
    val seen = new ConcurrentLinkedQueue[CreateChatCompletionSettings]()

    override def createChatCompletion(
      messages: Seq[BaseMessage],
      settings: CreateChatCompletionSettings
    ): Future[ChatCompletionResponse] = createChatCompletionCall(messages, settings).toFuture

    override def createChatCompletionCall(
      messages: Seq[BaseMessage],
      settings: CreateChatCompletionSettings
    ): AsyncCall[ChatCompletionResponse] =
      AsyncCall.defer {
        seen.add(settings)
        chat()
      }

    override def createChatToolCompletion(
      messages: Seq[BaseMessage],
      tools: Seq[ChatCompletionTool],
      responseToolChoice: Option[String],
      settings: CreateChatCompletionSettings
    ): Future[ChatToolCompletionResponse] =
      createChatToolCompletionCall(messages, tools, responseToolChoice, settings).toFuture

    override def createChatToolCompletionCall(
      messages: Seq[BaseMessage],
      tools: Seq[ChatCompletionTool],
      responseToolChoice: Option[String],
      settings: CreateChatCompletionSettings
    ): AsyncCall[ChatToolCompletionResponse] =
      AsyncCall.defer {
        seen.add(settings)
        AsyncCall.successful(toolResponse)
      }

    override def createChatCompletionStreamed(
      messages: Seq[BaseMessage],
      settings: CreateChatCompletionSettings
    ): AsyncStream[ChatCompletionChunkResponse] =
      AsyncStream.defer {
        seen.add(settings)
        AsyncStream(openAIChunk("Os"), openAIChunk("lo", Some("stop")))
      }

    override def createChatToolCompletionStreamed(
      messages: Seq[BaseMessage],
      tools: Seq[ChatCompletionTool],
      responseToolChoice: Option[String],
      settings: CreateChatCompletionSettings
    ): AsyncStream[ChatChunk] =
      AsyncStream.defer {
        seen.add(settings)
        typed()
      }

    override def close(): Unit = ()
  }

  private final class Recorder {
    val observations = new ConcurrentLinkedQueue[ChatCompletionObservation]()

    val observer: ChatCompletionObservation => AsyncCall[Unit] = observation =>
      AsyncCall.defer {
        observations.add(observation)
        AsyncCall.unit
      }

    def all: List[ChatCompletionObservation] = observations.asScala.toList
  }

  private def observed(
    provider: Provider,
    recorder: Recorder,
    waitForObserver: Boolean = true
  ) =
    OpenAIServiceAdapters.forChatCompletionService.chatCompletionObserve(
      recorder.observer,
      waitForObserver
    )(provider)

  private def observedStreams(
    provider: Provider,
    recorder: Recorder
  ) =
    OpenAIServiceAdapters.chatCompletionObserveWithStreaming(recorder.observer)(provider)

  "chatCompletionObserve" should {

    "observe an answered call once its outcome is known, with the context kept off the call" in {
      val provider = new Provider()
      val recorder = new Recorder

      val call = observed(provider, recorder)
        .createChatCompletionCall(messages, settings.setObservationContext("request-7"))
      recorder.all shouldBe empty // lazy

      call.toFuture.futureValue.contentHead shouldBe "Oslo"

      val List(observation) = recorder.all
      observation.call shouldBe ObservedChatCall.ChatCompletion
      observation.outcome shouldBe Answered(response("Oslo"))
      observation.contextAs[String] shouldBe Some("request-7")
      observation.messages shouldBe messages
      observation.settings shouldBe settings
      observation.firstChunk shouldBe None
      observation.ended.isBefore(observation.started) shouldBe false
      // the provider never saw the context
      provider.seen.asScala.toList shouldBe List(settings)
    }

    "keep a tool call's tool calls, tools and tool choice" in {
      val recorder = new Recorder

      observed(new Provider(), recorder)
        .createChatToolCompletion(messages, tools, Some("weather"), settings)
        .futureValue

      val List(observation) = recorder.all
      observation.call shouldBe ObservedChatCall.ChatToolCompletion
      observation.outcome shouldBe ToolAnswered(toolResponse)
      observation.tools shouldBe tools
      observation.responseToolChoice shouldBe Some("weather")
      observation.context shouldBe None
    }

    "observe a failed call, which fails as it did" in {
      val boom = new OpenAIScalaServerErrorException("overloaded")
      val recorder = new Recorder

      observed(new Provider(chat = () => AsyncCall.failed(boom)), recorder)
        .createChatCompletion(messages, settings)
        .failed
        .futureValue shouldBe boom

      recorder.all.map(_.outcome) shouldBe List(Failed(boom, None))
    }

    "observe a cancelled call" in {
      val recorder = new Recorder
      val provider =
        new Provider(chat = () => AsyncCall.sleep(30.seconds).map(_ => response("late")))

      val run = observed(provider, recorder).createChatCompletionCall(messages, settings).run()
      eventually(provider.seen.size shouldBe 1)
      run.cancel()

      eventually(recorder.all.map(_.outcome) shouldBe List(Cancelled(None)))
    }

    "never hold a cancel up for its observer, which runs detached" in {
      val provider =
        new Provider(chat = () => AsyncCall.sleep(30.seconds).map(_ => response("late")))
      val observing = new CountDownLatch(1)
      val release = Promise[Unit]()
      // waited for on an answer - a cancel must not wait for it
      val hanging: ChatCompletionObservation => AsyncCall[Unit] = _ =>
        AsyncCall.defer {
          observing.countDown()
          AsyncCall.future(release.future)
        }

      val run = OpenAIServiceAdapters.forChatCompletionService
        .chatCompletionObserve(hanging)(provider)
        .createChatCompletionCall(messages, settings)
        .run()
      eventually(provider.seen.size shouldBe 1)
      run.cancel()

      run.result.failed.futureValue shouldBe a[java.util.concurrent.CancellationException]
      observing.await(10, TimeUnit.SECONDS) shouldBe true
      release.success(())
    }

    "observe a call whose provider method throws" in {
      val recorder = new Recorder
      val boom = new IllegalArgumentException("bad request")

      // the twin itself throws (not a failed call)
      val throwing = new Provider() {
        override def createChatCompletionCall(
          messages: Seq[BaseMessage],
          settings: CreateChatCompletionSettings
        ): AsyncCall[ChatCompletionResponse] = throw boom
      }

      observed(throwing, recorder)
        .createChatCompletion(messages, settings)
        .failed
        .futureValue shouldBe boom

      recorder.all.map(_.outcome) shouldBe List(Failed(boom, None))
    }

    "never fail the call when the observer fails or throws" in {
      val provider = new Provider()

      Seq[ChatCompletionObservation => AsyncCall[Unit]](
        _ => AsyncCall.failed(new RuntimeException("log down")),
        _ => throw new RuntimeException("log broken")
      ).foreach { observer =>
        OpenAIServiceAdapters.forChatCompletionService
          .chatCompletionObserve(observer)(provider)
          .createChatCompletion(messages, settings)
          .futureValue
          .contentHead shouldBe "Oslo"
      }
    }

    "wait for the observer by default, and not when told not to" in {
      def answeredWhileObserving(waitForObserver: Boolean): Boolean = {
        val observing = Promise[Unit]()
        val service = OpenAIServiceAdapters.forChatCompletionService.chatCompletionObserve(
          _ => AsyncCall.future(observing.future),
          waitForObserver
        )(new Provider())

        val answer = service.createChatCompletion(messages, settings)
        val answered =
          try {
            answer.futureValue(timeout(Span(300, Millis)))
            true
          } catch {
            case _: org.scalatest.exceptions.TestFailedException => false
          }
        observing.success(())
        answer.futureValue.contentHead shouldBe "Oslo"
        answered
      }

      answeredWhileObserving(waitForObserver = true) shouldBe false
      answeredWhileObserving(waitForObserver = false) shouldBe true
    }

    "keep the batch endpoints of a batch-capable service" in {
      val batchCapable = new Provider()
        with io.cequence.openaiscala.service.OpenAIChatCompletionBatchService {
        override def createChatCompletionBatch(
          requests: Seq[ChatCompletionBatchRequest],
          settings: CreateChatCompletionSettings
        ): Future[ChatCompletionBatchInfo] = Future.failed(new UnsupportedOperationException)
        override def getChatCompletionBatch(
          batchId: String,
          model: String
        ): Future[ChatCompletionBatchInfo] = Future.failed(new UnsupportedOperationException)
        override def retrieveChatCompletionBatchResults(
          batchId: String,
          model: String
        ): Future[Seq[ChatCompletionBatchResultItem]] = Future.successful(Nil)
        override def cancelChatCompletionBatch(
          batchId: String,
          model: String
        ): Future[ChatCompletionBatchInfo] = Future.failed(new UnsupportedOperationException)
        override def deleteChatCompletionBatch(
          batchId: String,
          model: String
        ): Future[Unit] = Future.unit
      }

      val service = OpenAIServiceAdapters.forChatCompletionService
        .chatCompletionObserveWithBatch(new Recorder().observer)(batchCapable)

      service.retrieveChatCompletionBatchResults("b1", "m").futureValue shouldBe Nil
      service.deleteChatCompletionBatchCall("b1", "m").toFuture.futureValue shouldBe (())
    }
  }

  "chatCompletionObserveWithStreaming" should {

    "observe a typed stream that completed - the reply assembled, the time to first token" in {
      val provider = new Provider()
      val recorder = new Recorder

      val chunks = runStream(
        observedStreams(provider, recorder).createChatToolCompletionStreamed(
          messages,
          tools,
          None,
          settings.setObservationContext(42)
        )
      )
      chunks.collect { case Text(text) => text }.mkString shouldBe "Oslo"

      val List(observation) = recorder.all
      observation.call shouldBe ObservedChatCall.ChatToolCompletionStreamed
      observation.contextAs[Integer] shouldBe Some(42)
      observation.tools shouldBe tools
      observation.firstChunk.isDefined shouldBe true
      observation.outcome match {
        case Streamed(reply, count) =>
          reply.text shouldBe "Oslo"
          reply.finishReason shouldBe Some(FinishReason.stop)
          count shouldBe 4
        case other => fail(s"not streamed: $other")
      }
      provider.seen.asScala.toList shouldBe List(settings)
    }

    "observe an OpenAI-shaped stream, its chunks assembled" in {
      val recorder = new Recorder

      runStream(
        observedStreams(new Provider(), recorder)
          .createChatCompletionStreamed(messages, settings)
      ).size shouldBe 2

      val List(observation) = recorder.all
      observation.call shouldBe ObservedChatCall.ChatCompletionStreamed
      observation.outcome match {
        case Streamed(reply, count) =>
          reply.text shouldBe "Oslo"
          count shouldBe 2
        case other => fail(s"not streamed: $other")
      }
    }

    "observe a failed stream with what it had streamed" in {
      val boom = new OpenAIScalaServerErrorException("dropped")
      val recorder = new Recorder
      val provider = new Provider(typed =
        () => AsyncStream[ChatChunk](Start("s1", "m"), Text("Os")) ++ AsyncStream.failed(boom)
      )

      runStreamFailure(
        observedStreams(provider, recorder)
          .createChatToolCompletionStreamed(messages, Nil, None, settings)
      ) shouldBe boom

      recorder.all.map(_.outcome) match {
        case List(Failed(error, Some(partial))) =>
          error shouldBe boom
          partial.text shouldBe "Os"
        case other => fail(s"not failed: $other")
      }
    }

    "observe a stream its consumer cancelled" in {
      val recorder = new Recorder
      val provider = new Provider(typed =
        () => AsyncStream[ChatChunk](Start("s1", "m"), Text("Os"), Text("lo"), Text("!"))
      )

      runStreamTake(
        observedStreams(provider, recorder)
          .createChatToolCompletionStreamed(messages, Nil, None, settings),
        2
      )

      eventually {
        recorder.all.map(_.outcome) match {
          case List(Cancelled(Some(partial))) => partial.text should startWith("Os")
          case other                          => fail(s"not cancelled: $other")
        }
      }
    }
  }
}
