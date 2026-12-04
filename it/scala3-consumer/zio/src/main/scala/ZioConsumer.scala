package consumer

import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettings
import io.cequence.openaiscala.domain.{Models, UserMessage}
import io.cequence.openaiscala.service.OpenAIStreamedServiceImplicits._
import io.cequence.openaiscala.service.{OpenAIServiceFactory, OpenAIStreamedServiceZIO}
import io.cequence.wsclient.stream.{CallDiagnostics, StreamDiagnostics}
import zio.{Console, Runtime, Task, Unsafe, ZIO}

import scala.concurrent.ExecutionContext.Implicits.global

// docs/migration-2.0.md, "ZIO" - the "after" code (compiled, not run: it calls OpenAI)
object ZioSnippets {

  val program: Task[Unit] =
    ZIO
      .serviceWithZIO[OpenAIStreamedServiceZIO](
        _.createChatCompletionStreamedTyped(
          Seq(UserMessage("Name three Norwegian fjords.")),
          CreateChatCompletionSettings(Models.openai.gpt_5_4_mini)
        ).runForeach(chunk => Console.printLine(chunk))
      )
      .provide(OpenAIStreamedServiceZIO.layer(() => OpenAIServiceFactory.withStreaming()))
}

object ZioRoundTrip {

  def main(args: Array[String]): Unit = {
    val server = LocalChatServer.start()
    val service = OpenAIStreamedServiceZIO(
      OpenAIServiceFactory.withStreaming.customInstance(server.coreUrl, server.requestContext)
    )

    try {
      val (stream, bridges) = StreamDiagnostics.counted(
        service.createChatCompletionStreamed(
          Seq(UserMessage("hi")),
          CreateChatCompletionSettings("local")
        )
      )
      val chunks = Unsafe.unsafe { implicit unsafe =>
        Runtime.default.unsafe.run(stream.runCollect).getOrThrowFiberFailure()
      }
      // the zio-http engine (picked over jdk): its own ZStream, no bridge
      LocalChatServer.check(
        "zio (Scala 3.3) stream",
        chunks.flatMap(_.contentHead).mkString,
        bridges.get,
        expectedBridges = 0
      )

      // a plain call: the engine's own effect, no Future in between
      val (call, callBridges) = CallDiagnostics.counted(
        service.createChatCompletion(Seq(UserMessage("hi")), CreateChatCompletionSettings("local"))
      )
      val response = Unsafe.unsafe { implicit unsafe =>
        Runtime.default.unsafe.run(call).getOrThrowFiberFailure()
      }
      LocalChatServer.check(
        "zio (Scala 3.3) call",
        response.contentHead,
        callBridges.get,
        expectedBridges = 0
      )
    } finally {
      service.asFuture.close()
      server.stop()
    }
  }
}
