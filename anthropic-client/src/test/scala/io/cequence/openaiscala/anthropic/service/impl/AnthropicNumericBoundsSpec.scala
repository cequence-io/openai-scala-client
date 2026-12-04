package io.cequence.openaiscala.anthropic.service.impl

import io.cequence.openaiscala.anthropic.domain.OutputFormat
import io.cequence.openaiscala.domain.JsonSchema
import io.cequence.openaiscala.domain.settings.{
  ChatCompletionResponseFormatType,
  CreateChatCompletionSettings,
  JsonSchemaDef
}
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.libs.json.{JsObject, Json}

/**
 * Anthropic's structured output 400s on `minimum` / `maximum` for numeric properties ("For
 * 'integer' type, properties maximum, minimum are not supported"), so the adapter drops them;
 * `enum` is supported and must survive.
 */
class AnthropicNumericBoundsSpec extends AnyWordSpec with Matchers {

  private val nested: JsonSchema = JsonSchema.Object(
    properties = Seq(
      "stars" -> JsonSchema.Integer(Some("Stars"), minimum = Some(1), maximum = Some(5)),
      "risk" -> JsonSchema.Number(Some("Risk"), `enum` = Seq(0, 0.5, 1)),
      "plain" -> JsonSchema.Integer(Some("Plain")),
      "scores" -> JsonSchema.Array(JsonSchema.Number(maximum = Some(10))),
      "nested" -> JsonSchema.Object(
        properties = Seq("weight" -> JsonSchema.Number(minimum = Some(0)))
      ),
      // an Option field
      "rating" -> JsonSchema.Nullable(JsonSchema.Integer(maximum = Some(10)))
    )
  )

  "dropNumericBounds" should {

    "strip minimum / maximum everywhere, naming the paths, and keep everything else" in {
      val (sanitized, dropped) = dropNumericBounds(nested)

      dropped shouldBe Seq("stars", "scores.[]", "nested.weight", "rating")

      val properties = sanitized.asInstanceOf[JsonSchema.Object].properties.toMap
      properties("stars") shouldBe JsonSchema.Integer(Some("Stars"))
      // enum survives - Anthropic honours it
      properties("risk") shouldBe JsonSchema.Number(Some("Risk"), `enum` = Seq(0, 0.5, 1))
      properties("plain") shouldBe JsonSchema.Integer(Some("Plain"))
      properties("scores") shouldBe JsonSchema.Array(JsonSchema.Number())
      properties("nested") shouldBe JsonSchema.Object(
        properties = Seq("weight" -> JsonSchema.Number())
      )
      properties("rating") shouldBe JsonSchema.Nullable(JsonSchema.Integer())
    }

    "leave a schema without bounds untouched" in {
      val schema: JsonSchema =
        JsonSchema.Object(properties = Seq("a" -> JsonSchema.String(`enum` = Seq("x"))))
      dropNumericBounds(schema) shouldBe (schema, Nil)
    }
  }

  "toAnthropicSettings" should {

    "send the sanitized schema as the output format" in {
      val settings = CreateChatCompletionSettings(
        model = "claude-haiku-4-5",
        response_format_type = Some(ChatCompletionResponseFormatType.json_schema),
        jsonSchema = Some(JsonSchemaDef("rating", strict = false, structure = Left(nested)))
      )

      val outputFormat = toAnthropicSettings(settings).output_format

      val schema = outputFormat.collect { case OutputFormat.JsonSchemaFormat(s) => s }.get
      val properties = schema.asInstanceOf[JsonSchema.Object].properties.toMap
      properties("stars") shouldBe JsonSchema.Integer(Some("Stars"))
      properties("risk") shouldBe JsonSchema.Number(Some("Risk"), `enum` = Seq(0, 0.5, 1))
    }
  }

  "a structured-output schema as written (since 2.1.0)" should {

    "go out as written - the map form too, no longer dropped - without its numeric bounds" in {
      val map = Map(
        "type" -> "object",
        "properties" -> Map(
          "stars" -> Map("type" -> "integer", "minimum" -> 1, "maximum" -> 5),
          "item" -> Map("$ref" -> "#/$defs/Item")
        ),
        "$defs" -> Map(
          "Item" -> Map(
            "type" -> "object",
            "properties" -> Map("sku" -> Map("type" -> "string"))
          )
        )
      )
      val settings = CreateChatCompletionSettings(
        model = "claude-haiku-4-5",
        response_format_type = Some(ChatCompletionResponseFormatType.json_schema),
        jsonSchema = Some(JsonSchemaDef("rating", strict = false, structure = Right(map)))
      )

      val schema = toAnthropicSettings(settings).output_format.collect {
        case OutputFormat.JsonSchemaFormat(s) => s
      }.get

      val json = schema.asInstanceOf[JsonSchema.Raw].json
      (json \ "properties" \ "stars" \ "minimum").toOption shouldBe None
      (json \ "properties" \ "stars" \ "type").as[String] shouldBe "integer"
      (json \ "properties" \ "item" \ "$ref").as[String] shouldBe "#/$defs/Item"
      // closed - Anthropic takes no other object
      (json \ "$defs" \ "Item").as[JsObject] shouldBe Json.obj(
        "type" -> "object",
        "properties" -> Json.obj("sku" -> Json.obj("type" -> "string")),
        "additionalProperties" -> false
      )
    }
  }

  "a structured-output schema with an open object" should {

    def outputSchema(structure: Either[JsonSchema, Map[String, Any]]) =
      toAnthropicSettings(
        CreateChatCompletionSettings(
          model = "claude-haiku-4-5",
          response_format_type = Some(ChatCompletionResponseFormatType.json_schema),
          jsonSchema = Some(JsonSchemaDef("item", strict = false, structure = structure))
        )
      ).output_format.collect { case OutputFormat.JsonSchemaFormat(s) => s }

    // live 2026-12-03: an object without `additionalProperties: false` is a 400
    "go without the schema when it holds a free-form object - closed, it could only be {}" in {
      // a Map field
      outputSchema(
        Left(
          JsonSchema.Object(
            Seq("counts" -> JsonSchema.Object(Nil, Nil, additionalProperties = Some(true))),
            Seq("counts")
          )
        )
      ) shouldBe None

      // as written: a free-form object, also a nullable one
      outputSchema(
        Right(
          Map(
            "type" -> "object",
            "properties" -> Map("meta" -> Map("type" -> Seq("object", "null")))
          )
        )
      ) shouldBe None
    }

    "be closed where the object names its properties" in {
      val typed = outputSchema(
        Left(
          JsonSchema.Object(
            Seq("name" -> JsonSchema.String()),
            Seq("name"),
            additionalProperties = Some(true)
          )
        )
      )
      typed.collect { case obj: JsonSchema.Object => obj.additionalProperties } shouldBe
        Some(Some(false))

      val raw = outputSchema(
        Right(
          Map(
            "type" -> "object",
            "properties" -> Map("name" -> Map("type" -> "string")),
            "additionalProperties" -> Map("type" -> "string")
          )
        )
      )
      raw.collect { case JsonSchema.Raw(json) =>
        (json \ "additionalProperties").as[Boolean]
      } shouldBe
        Some(false)

      // an empty object already closed stays as it is
      outputSchema(
        Left(JsonSchema.Object(Nil, Nil, additionalProperties = Some(false)))
      ) shouldBe
        Some(JsonSchema.Object(Nil, Nil, additionalProperties = Some(false)))
    }
  }

  "the tool choice mode (since 2.1.0)" should {

    "be any / none - and on a model refusing a forced choice auto plus an instruction" in {
      import io.cequence.openaiscala.anthropic.domain.tools.ToolChoice
      import io.cequence.openaiscala.domain.settings.ToolChoiceMode

      toAnthropicToolChoice(
        "claude-haiku-4-5",
        None,
        None,
        Some(ToolChoiceMode.Required)
      ) shouldBe
        ((ToolChoice.Any(None), Nil))
      toAnthropicToolChoice(
        "claude-haiku-4-5",
        None,
        None,
        Some(ToolChoiceMode.Disabled)
      ) shouldBe
        ((ToolChoice.None, Nil))
      // a forced function wins
      toAnthropicToolChoice(
        "claude-haiku-4-5",
        Some("get_weather"),
        None,
        Some(ToolChoiceMode.Disabled)
      )._1 shouldBe ToolChoice.Tool("get_weather", None)

      val (choice, extra) =
        toAnthropicToolChoice("claude-fable-5-1", None, None, Some(ToolChoiceMode.Required))
      choice shouldBe ToolChoice.Auto(None)
      extra.map(_.content) shouldBe Seq("You must respond by calling one of the tools.")
    }
  }
}
