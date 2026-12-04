package io.cequence.openaiscala.examples.bedrock

import io.cequence.openaiscala.domain.AssistantTool.FunctionTool
import io.cequence.openaiscala.domain._
import io.cequence.openaiscala.domain.response.ChatChunk
import io.cequence.openaiscala.domain.settings.{CreateChatCompletionSettings, ReasoningEffort}
import io.cequence.openaiscala.service.OpenAIChatCompletionExtra._
import io.cequence.openaiscala.service.OpenAIStreamedServiceImplicits._
import io.cequence.openaiscala.service.{BedrockAuth, BedrockEndpoint, OpenAIServiceFactory}
import play.api.libs.json.{Format, Json}

import java.util.concurrent.atomic.AtomicInteger
import scala.concurrent.duration._
import scala.concurrent.{Await, ExecutionContext, Future}
import scala.util.{Failure, Success, Try}

/**
 * Live smoke test for Amazon Ergo 1.0 (2026-12-01) on Bedrock runtime's chat completions
 * (`OpenAIServiceFactory.forBedrock(endpoint = BedrockEndpoint.Runtime)`), through the
 * `global.` inference profile and the `us.` one from us-east-1 - what the client adapts
 * (`ChatCompletionSettingsConversions.amazonErgo`): reasoning_effort `none` / `minimal` sent
 * as `low`, temperature / top_p / penalties dropped (accepted at their defaults only). Strict
 * json_schema (the schema inferred from a case class), a tool call answered in a second turn,
 * and the typed stream.
 *
 * Every section prints PASS/FAIL; the exit code is 1 if any failed. Needs a Bedrock API key in
 * `AWS_BEARER_TOKEN_BEDROCK`; region from `AWS_BEDROCK_REGION` (default eu-central-1).
 */
object AmazonErgoSmokeTest {

  private case class Capital(
    country: String,
    capital: String
  )

  private implicit val capitalFormat: Format[Capital] = Json.format[Capital]

  private val weatherTool = FunctionTool(
    name = "get_weather",
    description = Some("Get the current weather in a city"),
    parameters = JsonSchema.Object(
      properties = Seq("city" -> JsonSchema.String(description = Some("City name"))),
      required = Seq("city")
    )
  )

  private def describe(e: Throwable): String =
    s"${e.getClass.getSimpleName}: ${Option(e.getMessage).getOrElse("(no message)").take(400)}"

  def main(args: Array[String]): Unit = {
    implicit val ec: ExecutionContext = ExecutionContext.global

    val token = BedrockAuth.bearerTokenFromEnv().getOrElse {
      println("AWS_BEARER_TOKEN_BEDROCK is not set")
      sys.exit(1)
    }
    val region = sys.env.getOrElse("AWS_BEDROCK_REGION", "eu-central-1")
    val bedrock = OpenAIServiceFactory.withStreaming.forBedrock(
      BedrockAuth.BearerToken(token),
      region = region,
      endpoint = BedrockEndpoint.Runtime
    )
    val bedrockUs = OpenAIServiceFactory.forBedrock(
      BedrockAuth.BearerToken(token),
      region = "us-east-1",
      endpoint = BedrockEndpoint.Runtime
    )
    val model = Models.bedrock.global_amazon_ergo_1_0
    val failures = new AtomicInteger(0)
    val question = Seq(UserMessage("What is 17*23? Answer with the number only."))

    def section(
      name: String
    )(
      f: => Future[String]
    ): Future[Unit] = {
      val start = System.currentTimeMillis()
      Try(f).fold(Future.failed, identity).transform {
        case Success(msg) =>
          println(s"[PASS] $name (${System.currentTimeMillis() - start} ms): $msg")
          Success(())
        case Failure(e) =>
          failures.incrementAndGet()
          println(s"[FAIL] $name: ${describe(e)}")
          Success(())
      }
    }

    val all = for {
      _ <- section(s"$model: none, sampling and penalties converted") {
        bedrock
          .createChatCompletion(
            question,
            CreateChatCompletionSettings(
              model,
              reasoning_effort = Some(ReasoningEffort.none),
              temperature = Some(0.2),
              top_p = Some(0.5),
              presence_penalty = Some(0.5),
              frequency_penalty = Some(0.5)
            )
          )
          .map(response => s"'${response.contentHead}'")
      }

      _ <- section(s"$model: reasoning_effort=max") {
        bedrock
          .createChatCompletion(
            question,
            CreateChatCompletionSettings(model, reasoning_effort = Some(ReasoningEffort.max))
          )
          .map(response =>
            s"'${response.contentHead}', reasoning tokens ${response.usage.flatMap(_.completion_tokens_details).flatMap(_.reasoning_tokens)}"
          )
      }

      _ <- section(s"$model: createChatCompletionWithJSON[Capital], the schema inferred") {
        bedrock
          .createChatCompletionWithJSON[Capital](
            Seq(UserMessage("The capital of Norway, as JSON.")),
            CreateChatCompletionSettings(model)
          )
          .map(capital => s"parsed=$capital")
      }

      _ <- section(s"$model: a tool call, answered in a second turn") {
        val messages = Seq(UserMessage("What's the weather in Oslo right now? Use the tool."))
        for {
          first <- bedrock.createChatToolCompletion(
            messages,
            Seq(weatherTool),
            settings = CreateChatCompletionSettings(model)
          )
          calls = first.choices.head.message.tool_calls
          _ = if (calls.isEmpty) throw new IllegalStateException("no tool call")
          second <- bedrock.createChatToolCompletion(
            messages ++ Seq(first.choices.head.message) ++ calls.map { case (id, call) =>
              val name = call match {
                case fc: FunctionCallSpec => fc.name
                case _                    => "get_weather"
              }
              ToolMessage(
                Some("""{"temperature_c": 7, "conditions": "light rain"}"""),
                id,
                name
              )
            },
            Seq(weatherTool),
            settings = CreateChatCompletionSettings(model)
          )
        } yield s"${calls.map(_._2).mkString(", ")} -> '${second.choices.head.message.content.getOrElse("").take(80)}'"
      }

      _ <- section(s"$model: typed stream") {
        bedrock
          .createChatCompletionStreamedTyped(question, CreateChatCompletionSettings(model))
          .runToSeq
          .map { chunks =>
            val text = chunks.collect { case ChatChunk.Text(t) => t }.mkString
            if (!text.contains("391")) throw new IllegalStateException(s"text '$text'")
            s"text='$text', ${chunks.size} chunks"
          }
      }

      _ <- section(s"${Models.bedrock.us_amazon_ergo_1_0}: us-east-1") {
        bedrockUs
          .createChatCompletion(
            question,
            CreateChatCompletionSettings(Models.bedrock.us_amazon_ergo_1_0)
          )
          .map(response => s"'${response.contentHead}'")
      }
    } yield ()

    Try(Await.result(all, 10.minutes)).failed.foreach { e =>
      failures.incrementAndGet()
      println(s"[FAIL] the run did not complete: ${describe(e)}")
    }
    println(if (failures.get == 0) "ALL PASSED" else s"${failures.get} FAILED")

    bedrock.close()
    bedrockUs.close()
    System.exit(if (failures.get == 0) 0 else 1)
  }
}
