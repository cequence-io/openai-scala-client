package io.cequence.openaiscala.examples.interop

import io.cequence.openaiscala.RetryHelpers.RetrySettings
import io.cequence.openaiscala.anthropic.domain.Message
import io.cequence.openaiscala.anthropic.domain.settings.AnthropicCreateMessageSettings
import io.cequence.openaiscala.anthropic.service.{AnthropicServiceFactory, AnthropicServiceZIO}
import io.cequence.openaiscala.domain.guardrails.{GuardrailCheck, ModelGuardrailSettings}
import io.cequence.openaiscala.domain.response.ChatChunk
import io.cequence.openaiscala.domain.settings.{
  CreateChatCompletionSettings,
  CreateEmbeddingsSettings
}
import io.cequence.openaiscala.domain.{Models, UserMessage}
import io.cequence.openaiscala.gemini.domain.settings.GenerateContentSettings
import io.cequence.openaiscala.gemini.domain.{ChatRole, Content}
import io.cequence.openaiscala.gemini.service.{GeminiServiceFactory, GeminiServiceZIO}
import io.cequence.openaiscala.perplexity.domain.agent.{
  AgentInput,
  CreateAgentResponseSettings
}
import io.cequence.openaiscala.perplexity.service.{SonarServiceFactory, SonarServiceZIO}
import io.cequence.openaiscala.service.adapter.OpenAIServiceAdapters
import io.cequence.openaiscala.service.guardrails.ModelGuardrail
import io.cequence.openaiscala.service.{
  OpenAIChatCompletionServiceZIO,
  OpenAIChatCompletionStreamedServiceExtraZIO,
  OpenAIServiceFactory,
  OpenAIServiceZIO
}
import io.cequence.openaiscala.typesafe.domain.NoulQuestion
import io.cequence.openaiscala.typesafe.service.{TypeSafeServiceFactory, TypeSafeServiceZIO}
import io.cequence.wsclient.service.spi.{TransportSettings, WSClientEngineRegistry}
import io.cequence.wsclient.stream.CallDiagnostics
import play.api.libs.json.JsString
import zio.{durationInt, Task, ZIO, ZIOAppDefault}

import scala.concurrent.ExecutionContext

/**
 * Native ZIO, live: one call per provider and adapter on the zio-http engine, each with the
 * bridges it built (`CallDiagnostics.counted` - 0 means the call was the engine's own effect,
 * no `Future` in between), plus a chat interrupted mid-answer (on zio-http the interrupt
 * aborts the request; the local specs check the server side, this the latency).
 *
 * Needs `OPENAI_SCALA_CLIENT_API_KEY`, `ANTHROPIC_API_KEY`, `GOOGLE_API_KEY`,
 * `PERPLEXITY_API_KEY` and `TYPESAFE_API_KEY` (a few cents per run). Exits 1 when a check
 * fails or builds a bridge.
 */
object ZioNativeCallsSmokeTest extends ZIOAppDefault {

  private implicit val ec: ExecutionContext = ExecutionContext.global
  private implicit val retrySettings: RetrySettings = RetrySettings(maxRetries = 2)

  private val engine =
    WSClientEngineRegistry.outputStreamed(TransportSettings(), Some("zio-http"))

  private val openAIService = OpenAIServiceFactory.withEngine(engine)
  private val openAI = OpenAIServiceZIO(openAIService)
  private val anthropicService = AnthropicServiceFactory.withEngine(engine)
  private val anthropic = AnthropicServiceZIO(anthropicService)
  private val geminiService = GeminiServiceFactory.withEngine(engine)
  private val gemini = GeminiServiceZIO(geminiService)
  private val perplexity = SonarServiceZIO(SonarServiceFactory.withEngine(engine))
  private val decisions = TypeSafeServiceZIO(TypeSafeServiceFactory.withEngine(engine))

  private val sayOk = Seq(UserMessage("Answer with the single word OK."))
  private val mini = CreateChatCompletionSettings(Models.openai.gpt_5_4_mini)

  // the outcome and the bridges its run built; true when it succeeded with none
  private def check[A](
    name: String
  )(
    task: => Task[A]
  )(
    show: A => String
  ): Task[Boolean] = {
    val (built, bridges) = CallDiagnostics.counted(task)
    built.timed.either.map {
      case Right((took, value)) =>
        val ok = bridges.get == 0
        val verdict =
          if (ok)
            "PASS"
          else
            "FAIL"
        println(
          f"$verdict  $name%-44s ${bridges.get} bridge(s)  ${took.toMillis}%5d ms  ${show(value)}"
        )
        ok

      case Left(e) =>
        println(f"FAIL  $name%-44s ${e.getClass.getSimpleName}: ${e.getMessage}")
        false
    }
  }

  private def clip(text: String) = text.replace("\n", " ").take(40)

  private val checks: Seq[Task[Boolean]] = Seq(
    check("OpenAI chat")(openAI.createChatCompletion(sayOk, mini))(r => clip(r.contentHead)),
    check("OpenAI embeddings")(
      openAI.createEmbeddings(
        Seq("hello"),
        CreateEmbeddingsSettings(Models.openai.text_embedding_3_small)
      )
    )(r => s"${r.data.head.embedding.size} dimensions"),
    check("OpenAI speech (a download)")(
      openAI.createAudioSpeech("OK").flatMap(_.runCollect)
    )(bytes => s"${bytes.size} bytes"),
    check("OpenAI through the retry adapter")(
      OpenAIServiceZIO(OpenAIServiceAdapters.forFullService.retry(openAIService))
        .retrieveModel(Models.openai.gpt_5_4_mini)
    )(m => m.map(_.id).getOrElse("none")),
    check("OpenAI through a model guardrail")(
      OpenAIChatCompletionServiceZIO(
        OpenAIServiceAdapters.forChatCompletionService.guardrails(input =
          Seq(
            ModelGuardrail(
              openAIService,
              ModelGuardrailSettings(
                model = Models.openai.gpt_5_4_mini,
                inputChecks = Seq(GuardrailCheck("insult", "insult anyone")),
                outputChecks = Nil
              )
            )
          )
        )(openAIService)
      ).createChatCompletion(sayOk, mini)
    )(r => clip(r.contentHead)),
    check("Anthropic message")(
      anthropic.createMessage(
        Seq(Message.UserMessage("Answer with the single word OK.")),
        AnthropicCreateMessageSettings(model = "claude-haiku-5-5", max_tokens = 20)
      )
    )(r => clip(r.text)),
    check("Anthropic through its OpenAI adapter")(
      OpenAIChatCompletionServiceZIO(AnthropicServiceFactory.asOpenAI(anthropicService))
        .createChatCompletion(sayOk, CreateChatCompletionSettings("claude-haiku-5-5"))
    )(r => clip(r.contentHead)),
    check("Gemini content")(
      gemini.generateContent(
        Seq(Content.textPart("Answer with the single word OK.", ChatRole.User)),
        GenerateContentSettings(model = "gemini-2.5-flash-lite")
      )
    )(r => clip(r.contentHeadText)),
    check("Gemini typed stream (its cache step a call)")(
      OpenAIChatCompletionStreamedServiceExtraZIO(GeminiServiceFactory.asOpenAI(geminiService))
        .createChatCompletionStreamedTyped(
          sayOk,
          CreateChatCompletionSettings("gemini-2.5-flash-lite")
        )
        .runCollect
    )(chunks => clip(chunks.collect { case ChatChunk.Text(text) => text }.mkString)),
    check("Perplexity agent response")(
      perplexity.createAgentResponse(
        AgentInput.Text("Answer with the single word OK."),
        CreateAgentResponseSettings(model = Some("openai/gpt-5.4-mini"))
      )
    )(r => r.id),
    check("TypeSafe decision")(
      decisions.systemOne(
        "The package arrived with a cracked screen.",
        Map("damaged" -> NoulQuestion(Some(JsString("Is the item damaged?"))))
      )
    )(r => f"damaged ${r.noul("damaged").noul}%.2f")
  )

  // a long answer interrupted after a second: the interrupt must not wait for the answer
  private val interrupted: Task[Boolean] =
    for {
      fiber <- openAI
        .createChatCompletion(
          Seq(UserMessage("Write a 3,000-word essay on the history of the Norwegian fjords.")),
          mini
        )
        .fork
      _ <- ZIO.sleep(1.second)
      timed <- fiber.interrupt.timed
      (took, exit) = timed
    } yield {
      val ok = exit.isInterrupted && took.toMillis < 2000
      val verdict =
        if (ok)
          "PASS"
        else
          "FAIL"
      println(
        f"$verdict  ${"OpenAI chat interrupted mid-answer"}%-44s ${took.toMillis} ms to stop"
      )
      ok
    }

  override def run: ZIO[Any, Throwable, Unit] =
    (for {
      results <- ZIO.collectAll(checks :+ interrupted)
      failed = results.count(!_)
      _ <- ZIO.succeed(println(s"\n${results.size - failed} of ${results.size} passed"))
      _ <- ZIO.when(failed > 0)(
        ZIO.fail(new IllegalStateException(s"$failed check(s) failed"))
      )
    } yield ()).ensuring(ZIO.succeed {
      openAIService.close()
      anthropicService.close()
      geminiService.close()
      engine.close()
    })
}
