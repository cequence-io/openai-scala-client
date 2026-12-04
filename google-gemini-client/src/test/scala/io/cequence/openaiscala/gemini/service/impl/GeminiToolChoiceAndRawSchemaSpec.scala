package io.cequence.openaiscala.gemini.service.impl

import io.cequence.openaiscala.domain.AssistantTool.FunctionTool
import io.cequence.openaiscala.domain.settings.ToolChoiceSettingsOps._
import io.cequence.openaiscala.domain.settings.{
  ChatCompletionResponseFormatType,
  CreateChatCompletionSettings,
  JsonSchemaDef,
  ToolChoiceMode
}
import io.cequence.openaiscala.domain.{JsonSchema, UserMessage}
import io.cequence.openaiscala.gemini.domain.ChatRole.Model
import io.cequence.openaiscala.gemini.domain.response.{
  Candidate,
  GenerateContentResponse,
  UsageMetadata,
  FinishReason => GeminiFinishReason
}
import io.cequence.openaiscala.gemini.domain.settings.{
  FunctionCallingMode,
  GenerateContentSettings,
  ToolConfig
}
import io.cequence.openaiscala.gemini.domain.{Content, Part, SchemaType}
import io.cequence.openaiscala.gemini.service.GeminiService
import io.cequence.openaiscala.testkit.CallTwinMocks
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.when
import org.mockito.invocation.InvocationOnMock
import org.scalatest.concurrent.ScalaFutures
import org.scalatest.matchers.should.Matchers
import org.scalatest.time.{Millis, Seconds, Span}
import org.scalatest.wordspec.AnyWordSpec

import scala.collection.mutable
import scala.concurrent.{ExecutionContext, Future}

/**
 * The Gemini adapter (since 2.1.0): the neutral tool choice mode as Gemini's function-calling
 * mode, and a structured-output schema in the map form - dropped before - read into Gemini's
 * schema.
 */
class GeminiToolChoiceAndRawSchemaSpec extends AnyWordSpec with Matchers with ScalaFutures {

  private implicit val ec: ExecutionContext = ExecutionContext.global

  implicit override val patienceConfig: PatienceConfig =
    PatienceConfig(timeout = Span(10, Seconds), interval = Span(50, Millis))

  private val answer = GenerateContentResponse(
    candidates = Seq(
      Candidate(
        content = Content(Seq(Part.Text("""{"stars": 4}""")), Some(Model)),
        finishReason = Some(GeminiFinishReason.STOP),
        index = Some(0)
      )
    ),
    usageMetadata = UsageMetadata(promptTokenCount = 10, totalTokenCount = 12),
    modelVersion = "gemini-2.5-flash-lite"
  )

  private class Recording {
    val settings = mutable.ArrayBuffer.empty[GenerateContentSettings]
    val underlying: GeminiService = CallTwinMocks.mockService(classOf[GeminiService])

    when(underlying.generateContent(any(), any())).thenAnswer {
      (invocation: InvocationOnMock) =>
        settings.synchronized(settings += invocation.getArgument[GenerateContentSettings](1))
        Future.successful(answer)
    }

    val adapter = new OpenAIGeminiChatCompletionService(underlying)
  }

  private val weather = FunctionTool(
    name = "get_weather",
    parameters = JsonSchema.Object(properties = Seq("city" -> JsonSchema.String()))
  )

  private val messages = Seq(UserMessage("Weather in Oslo?"))

  "the tool choice mode" should {

    "be Gemini's ANY / NONE - a forced function wins" in {
      def configFor(
        settings: CreateChatCompletionSettings,
        choice: Option[String] = None
      ): Option[ToolConfig] = {
        val recording = new Recording
        recording.adapter
          .createChatToolCompletion(messages, Seq(weather), choice, settings)
          .futureValue
        recording.settings.head.toolConfig
      }

      val base = CreateChatCompletionSettings("gemini-2.5-flash-lite")

      configFor(base.setToolChoice(ToolChoiceMode.Required)) shouldBe Some(
        ToolConfig.FunctionCallingConfig(Some(FunctionCallingMode.ANY), None)
      )
      configFor(base.setToolChoice(ToolChoiceMode.Disabled)) shouldBe Some(
        ToolConfig.FunctionCallingConfig(Some(FunctionCallingMode.NONE), None)
      )
      configFor(
        base.setToolChoice(ToolChoiceMode.Disabled),
        Some("get_weather")
      ) shouldBe Some(
        ToolConfig
          .FunctionCallingConfig(Some(FunctionCallingMode.ANY), Some(Seq("get_weather")))
      )
    }
  }

  "a structured-output schema in the map form" should {

    "be read into Gemini's schema, its local refs resolved" in {
      val recording = new Recording
      val map = Map(
        "type" -> "object",
        "properties" -> Map(
          "stars" -> Map("type" -> "integer"),
          "item" -> Map("$ref" -> "#/$defs/Item")
        ),
        "required" -> Seq("stars"),
        "$defs" -> Map(
          "Item" -> Map(
            "type" -> "object",
            "properties" -> Map("sku" -> Map("type" -> "string"))
          )
        )
      )

      recording.adapter
        .createChatCompletion(
          messages,
          CreateChatCompletionSettings(
            "gemini-2.5-flash-lite",
            response_format_type = Some(ChatCompletionResponseFormatType.json_schema),
            jsonSchema = Some(JsonSchemaDef("rating", strict = false, structure = Right(map)))
          )
        )
        .futureValue

      val schema = recording.settings.head.generationConfig.flatMap(_.responseSchema).get
      schema.`type` shouldBe SchemaType.OBJECT
      val properties = schema.properties.get
      properties("stars").`type` shouldBe SchemaType.INTEGER
      properties("item").`type` shouldBe SchemaType.OBJECT
      properties("item").properties.get("sku").`type` shouldBe SchemaType.STRING
    }

    // Gemini needs properties on an object; a placeholder field in place of a free-form one
    // would hold the answer to {"_filler_field": "none"}
    "go without the schema, as JSON, when it holds a free-form object" in {
      Seq[Map[String, Any]](
        Map("type" -> "object"),
        Map("type" -> Seq("object", "null")),
        Map("type" -> "object", "additionalProperties" -> Map("type" -> "string"))
      ).foreach { meta =>
        val recording = new Recording
        val map = Map(
          "type" -> "object",
          "properties" -> Map("stars" -> Map("type" -> "integer"), "meta" -> meta),
          "required" -> Seq("stars", "meta")
        )

        recording.adapter
          .createChatCompletion(
            messages,
            CreateChatCompletionSettings(
              "gemini-2.5-flash-lite",
              response_format_type = Some(ChatCompletionResponseFormatType.json_schema),
              jsonSchema =
                Some(JsonSchemaDef("rating", strict = false, structure = Right(map)))
            )
          )
          .futureValue

        val config = recording.settings.head.generationConfig.get
        withClue(meta) {
          config.responseSchema shouldBe None
          config.responseMimeType shouldBe Some("application/json")
        }
      }
    }
  }
}
