package io.cequence.openaiscala.examples.subq

import io.cequence.openaiscala.domain.AssistantTool.FunctionTool
import io.cequence.openaiscala.domain._
import io.cequence.openaiscala.domain.response.ChatChunk
import io.cequence.openaiscala.domain.settings.{
  ChatCompletionResponseFormatType,
  CreateChatCompletionSettings,
  JsonSchemaDef,
  ReasoningEffort
}
import io.cequence.openaiscala.service.OpenAIChatCompletionExtra._
import io.cequence.openaiscala.service.OpenAIStreamedServiceImplicits._
import io.cequence.openaiscala.service.{
  ChatProviderSettings,
  OpenAIChatCompletionServiceFactory
}
import play.api.libs.json.{Format, JsObject, Json}

import java.util.concurrent.atomic.AtomicInteger
import scala.concurrent.duration._
import scala.concurrent.{Await, ExecutionContext, Future}
import scala.util.{Failure, Success, Try}

/**
 * Live walkthrough of SubQ Savant (Subquadratic, preview since 2026-12-02) over SubQ's
 * OpenAI-compatible chat completions (`ChatProviderSettings.subq`, `SUBQ_API_KEY`): a
 * long-context model (4M tokens), text and images in, always reasoning - its reasoning comes
 * as the `reasoning` field / delta. `models=a,b` runs other ids (default `subq-savant-1.4`);
 * `nolong` skips the long-context section.
 *
 * Per model: a chat completion; the reasoning efforts `none` (a 400 there - sent as `low`),
 * `minimal` and `max`; a temperature and logprobs (400s there - dropped, see
 * `ChatCompletionSettingsConversions.subqSavant`); a tool call answered in a second turn;
 * `createChatCompletionWithJSON` with a strict inferred schema, a non-strict one and a raw
 * schema with `$defs`; an image; both streams (the reasoning as thinking, the usage); and a
 * fact hidden in a ~120k-token text. Every section prints PASS/FAIL; the exit code is 1 if any
 * failed. A run costs about a cent.
 */
object SubQSavantSmokeTest {

  case class Capital(
    @JsonSchemaDescription("The capital city") capital: String,
    @JsonSchemaDescription("The country") country: String
  )
  private implicit val capitalFormat: Format[Capital] = Json.format[Capital]

  // an optional field makes the inferred schema non-strict
  case class City(
    city: String,
    @JsonSchemaDescription("A well-known nickname, if the city has one") nickname: Option[
      String
    ]
  )
  private implicit val cityFormat: Format[City] = Json.format[City]

  private def bluePngDataUrl: String = {
    val image =
      new java.awt.image.BufferedImage(64, 64, java.awt.image.BufferedImage.TYPE_INT_RGB)
    val graphics = image.createGraphics()
    graphics.setColor(java.awt.Color.BLUE)
    graphics.fillRect(0, 0, 64, 64)
    graphics.dispose()
    val bytes = new java.io.ByteArrayOutputStream()
    javax.imageio.ImageIO.write(image, "png", bytes)
    "data:image/png;base64," + java.util.Base64.getEncoder.encodeToString(bytes.toByteArray)
  }

  private val weather = FunctionTool(
    name = "get_weather",
    description = Some("The current weather in a city"),
    parameters = JsonSchema.Object(
      properties = Seq("city" -> JsonSchema.String()),
      required = Seq("city")
    )
  )

  // a Pydantic-style schema as written: the department behind a $ref
  private val triageSchema = JsonSchemaDef(
    name = "triage",
    strict = true,
    structure = Left(
      JsonSchema.Raw(
        Json
          .parse(
            """{"type":"object","properties":{"department":{"$ref":"#/$defs/Department"},
              |"urgent":{"type":"boolean"}},"required":["department","urgent"],
              |"additionalProperties":false,
              |"$defs":{"Department":{"type":"string","enum":["billing","technical","sales"]}}}""".stripMargin
          )
          .as[JsObject]
      )
    )
  )

  def main(args: Array[String]): Unit = {
    implicit val ec: ExecutionContext = ExecutionContext.global

    def arg(name: String) = args.find(_.startsWith(name + "=")).map(_.drop(name.length + 1))

    val models = arg("models")
      .map(_.split(',').map(_.trim).toSeq)
      .getOrElse(Seq(Models.subq.subq_savant_1_4))
    val longContext = !args.contains("nolong")

    val service = OpenAIChatCompletionServiceFactory.withStreaming(ChatProviderSettings.subq)
    val failures = new AtomicInteger(0)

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
          println(s"[FAIL] $name: ${e.getClass.getSimpleName}: ${e.getMessage.take(300)}")
          Success(())
      }
    }

    def check(
      condition: Boolean,
      message: => String
    ): Unit =
      if (!condition)
        sys.error(message)

    val arithmetic = Seq(UserMessage("What is 17*23? Answer with the number only."))

    def walk(model: String): Future[Unit] = {
      val settings = CreateChatCompletionSettings(model, max_tokens = Some(16000))

      def answer(adjusted: CreateChatCompletionSettings) =
        service.createChatCompletion(arithmetic, adjusted).map { r =>
          check(r.contentHead.contains("391"), s"answered '${r.contentHead}'")
          s"'${r.contentHead.trim}', usage ${r.usage.map(u => (u.prompt_tokens, u.completion_tokens))}"
        }

      def efforts = Seq(ReasoningEffort.none, ReasoningEffort.minimal, ReasoningEffort.max)

      for {
        _ <- section(s"$model: chat completion")(answer(settings))

        _ <- efforts.foldLeft(Future.unit) {
          (
            acc,
            effort
          ) =>
            acc.flatMap(_ =>
              section(s"$model: reasoning_effort=$effort - converted as it needs")(
                answer(settings.copy(reasoning_effort = Some(effort)))
              )
            )
        }

        _ <- section(s"$model: temperature 0.2 and logprobs - dropped") {
          answer(settings.copy(temperature = Some(0.2), logprobs = Some(true)))
        }

        _ <- section(s"$model: a tool call, answered in a second turn") {
          val ask = Seq(UserMessage("What's the weather in Oslo right now?"))
          service.createChatToolCompletion(ask, Seq(weather), settings = settings).flatMap {
            first =>
              val message = first.choices.head.message
              val calls = message.tool_calls.collect { case (id, call: FunctionCallSpec) =>
                id -> call
              }
              check(calls.nonEmpty, s"no tool call: '${message.content.getOrElse("")}'")
              val results = calls.map { case (id, call) =>
                ToolMessage(
                  Some("""{"temperature_c": 7, "sky": "light rain"}"""),
                  id,
                  call.name
                )
              }
              service
                .createChatToolCompletion(
                  ask ++ (message +: results),
                  Seq(weather),
                  settings = settings
                )
                .map { second =>
                  val text = second.choices.head.message.content.getOrElse("")
                  check(text.nonEmpty, "no answer after the tool result")
                  s"${calls.map(_._2.name).mkString(", ")} -> '${text.take(80)}'"
                }
          }
        }

        _ <- section(s"$model: createChatCompletionWithJSON[Capital], strict json_schema") {
          service
            .createChatCompletionWithJSON[Capital](
              Seq(UserMessage("The capital of Norway?")),
              settings,
              enforceMode = Some(ChatCompletionResponseFormatType.json_schema)
            )
            .map { capital =>
              check(capital.capital.contains("Oslo"), s"parsed $capital")
              s"parsed=$capital"
            }
        }

        _ <- section(s"$model: createChatCompletionWithJSON[City], an Option - non-strict") {
          service
            .createChatCompletionWithJSON[City](
              Seq(UserMessage("Tell me about the capital of Norway.")),
              settings
            )
            .map { city =>
              check(city.city.contains("Oslo"), s"parsed $city")
              s"parsed=$city"
            }
        }

        _ <- section(s"$model: a raw schema with $$defs") {
          service
            .createChatCompletionWithJSON[JsObject](
              Seq(UserMessage("Ticket: 'I was charged twice this month!' Triage it.")),
              settings.copy(jsonSchema = Some(triageSchema))
            )
            .map { json =>
              check((json \ "department").asOpt[String].contains("billing"), s"parsed $json")
              s"parsed=$json"
            }
        }

        _ <- section(s"$model: an image") {
          service
            .createChatCompletion(
              Seq(
                UserSeqMessage(
                  Seq(
                    TextContent("What color is this square? Answer with one word."),
                    ImageURLContent(bluePngDataUrl)
                  )
                )
              ),
              settings
            )
            .map { r =>
              check(r.contentHead.toLowerCase.contains("blue"), s"answered '${r.contentHead}'")
              s"'${r.contentHead.trim}'"
            }
        }

        _ <- section(s"$model: typed stream, the reasoning as thinking") {
          val puzzle = Seq(
            UserMessage(
              "A bat and a ball cost 1.10 in total. The bat costs 1.00 more than the ball. " +
                "How much is the ball? Answer with the amount only."
            )
          )
          service
            .createChatCompletionStreamedTyped(
              puzzle,
              settings.copy(reasoning_effort = Some(ReasoningEffort.high))
            )
            .runToSeq
            .map { chunks =>
              val text = chunks.collect { case ChatChunk.Text(t) => t }.mkString
              val thinking = chunks.collect { case ChatChunk.Thinking(t) => t }.mkString
              check(text.contains("0.05") || text.contains("5 cents"), s"text='$text'")
              s"text='${text.trim}', thinking ${thinking.length} chars, ${chunks.size} chunks"
            }
        }

        _ <- section(s"$model: OpenAI-shaped stream, with its usage") {
          service.createChatCompletionStreamed(arithmetic, settings).runToSeq.map { chunks =>
            val text = chunks.flatMap(_.choices.flatMap(_.delta.content)).mkString
            val usage = chunks.flatMap(_.usage)
            check(text.contains("391"), s"text='$text'")
            check(usage.nonEmpty, "no usage chunk")
            s"text='${text.trim}', usage ${usage.map(u => (u.prompt_tokens, u.total_tokens))}"
          }
        }

        _ <-
          if (longContext)
            section(s"$model: a fact hidden in ~120k tokens") {
              val filler =
                "The quarterly report lists revenue, costs, staffing, and a customer complaint about a double charge. "
              val (before, after) = (filler * 3000, filler * 3000)
              val haystack =
                before + "The access code for the archive room is 7319. " + after
              service
                .createChatCompletion(
                  Seq(
                    UserMessage(haystack),
                    UserMessage(
                      "What is the access code for the archive room? Answer with it only."
                    )
                  ),
                  settings.copy(reasoning_effort = Some(ReasoningEffort.low))
                )
                .map { r =>
                  check(r.contentHead.contains("7319"), s"answered '${r.contentHead}'")
                  s"'${r.contentHead.trim}', prompt tokens ${r.usage.map(_.prompt_tokens)}"
                }
            }
          else
            Future.unit
      } yield ()
    }

    val run = models.foldLeft(Future.unit)(
      (
        acc,
        model
      ) => acc.flatMap(_ => walk(model))
    )
    Try(Await.result(run, 20.minutes))
    service.close()
    println(
      if (failures.get == 0)
        "ALL PASSED"
      else
        s"${failures.get} FAILED"
    )
    System.exit(
      if (failures.get == 0)
        0
      else
        1
    )
  }
}
