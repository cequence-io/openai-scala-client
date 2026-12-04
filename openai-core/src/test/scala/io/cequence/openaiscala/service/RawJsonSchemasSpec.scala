package io.cequence.openaiscala.service

import io.cequence.openaiscala.JsonFormats.jsonSchemaFormat
import io.cequence.openaiscala.domain.{
  ImageDetail,
  ImageURLContent,
  JsonSchema,
  TextContent,
  UserSeqMessage
}
import io.cequence.openaiscala.JsonFormats.{contentReads, contentWrites}
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.libs.json.{JsObject, Json}

/** Schemas as written ([[JsonSchema.Raw]], since 2.1.0) and image detail levels. */
class RawJsonSchemasSpec extends AnyWordSpec with Matchers {

  private def raw(json: String) = JsonSchema.Raw(Json.parse(json).as[JsObject])

  // a Pydantic-style schema: nested models in $defs, a constant, a pattern
  private val order = raw(
    """{"title":"Order","type":"object","properties":{
      |  "item":{"$ref":"#/$defs/Item","description":"what was ordered"},
      |  "kind":{"const":"order"},
      |  "note":{"type":"string","maxLength":200},
      |  "status":{"oneOf":[{"type":"string","enum":["open"]},{"type":"null"}]}
      |},"required":["item","kind"],
      |"$defs":{"Item":{"type":"object","properties":{"sku":{"type":"string","pattern":"^[A-Z]+$"},
      |  "qty":{"type":"integer","minimum":1}},"required":["sku","qty"]}}}""".stripMargin
  )

  "RawJsonSchemas.typed" should {

    "inline local refs, read oneOf as anyOf and const as an enum, naming what it left out" in {
      val (typed, dropped) = RawJsonSchemas.typed(order)

      val obj = typed.asInstanceOf[JsonSchema.Object]
      val props: Map[String, JsonSchema] = obj.properties.toMap
      val item = props("item").asInstanceOf[JsonSchema.Object]
      item.description shouldBe Some("what was ordered")
      item.properties.map(_._1) shouldBe Seq("sku", "qty")
      item.properties.toMap
        .apply("qty")
        .asInstanceOf[JsonSchema.Integer]
        .minimum shouldBe Some(1)
      props("status") shouldBe a[JsonSchema.AnyOf]
      (Json.toJson(props("kind")) \ "enum").as[Seq[String]] shouldBe Seq("order")

      dropped should contain allOf ("<root>.note (maxLength)", "<root>.item.sku (pattern)")
    }

    "leave out a recursive or remote ref" in {
      val (typed, dropped) = RawJsonSchemas.typed(
        raw(
          """{"type":"object","properties":{"node":{"$ref":"#/$defs/Node"},"ext":{"$ref":"https://example.com/s.json"}},
            |"$defs":{"Node":{"type":"object","properties":{"next":{"$ref":"#/$defs/Node"}}}}}""".stripMargin
        )
      )
      typed shouldBe a[JsonSchema.Object]
      dropped.exists(_.contains("https://example.com/s.json")) shouldBe true
      dropped.exists(_.contains("#/$defs/Node")) shouldBe true
    }

    "read free-form objects and arrays without one item schema, never throw" in {
      // a Pydantic dict field, a nullable open map, an untyped list, a tuple
      val (typed, dropped) = RawJsonSchemas.typed(
        raw(
          """{"type":"object","properties":{
            |  "meta":{"type":"object","additionalProperties":true},
            |  "labels":{"type":["object","null"],"additionalProperties":{"type":"string"}},
            |  "tags":{"type":"array"},
            |  "point":{"type":"array","items":[{"type":"number"},{"type":"string"}]}
            |},"required":["meta"]}""".stripMargin
        )
      )

      val props = typed.asInstanceOf[JsonSchema.Object].properties.toMap
      props("meta") shouldBe JsonSchema.Object(Nil, Nil, Some(true))
      props("labels") shouldBe JsonSchema.AnyOf(
        Seq(JsonSchema.Object(Nil, Nil, Some(true)), JsonSchema.Null())
      )
      props("tags") shouldBe JsonSchema.Array(JsonSchema.String())
      props("point") shouldBe JsonSchema.Array(
        JsonSchema.AnyOf(Seq(JsonSchema.Number(), JsonSchema.String()))
      )
      dropped should contain allOf (
        "<root>.labels (additionalProperties schema - read as an open object)",
        "<root>.tags (array without items - read as strings)",
        "<root>.point (tuple items - read as any of them)"
      )
    }

    "refuse a schema it cannot read with an IllegalArgumentException" in {
      val error = the[IllegalArgumentException] thrownBy RawJsonSchemas.typed(
        raw("""{"type":"object","properties":{"x":{"type":"any"}}}""")
      )
      error.getMessage should startWith("The JSON Schema cannot be read into a typed one: ")
      error.getMessage should include("Schema must have a 'type' field.")
    }

    "leave a typed schema as it is" in {
      val typed = JsonSchema.Object(properties = Seq("a" -> JsonSchema.String()))
      RawJsonSchemas.typed(typed) shouldBe ((typed, Nil))
    }
  }

  "RawJsonSchemas.freeFormObjects" should {

    "name the objects without properties that are not closed - maps and any objects" in {
      val typed = JsonSchema.Object(
        Seq(
          "name" -> JsonSchema.String(),
          "counts" -> JsonSchema.Object(Nil, Nil, additionalProperties = Some(true)),
          "empty" -> JsonSchema.Object(Nil, Nil, additionalProperties = Some(false)),
          "open" -> JsonSchema.Object(Seq("a" -> JsonSchema.String()), Nil, Some(true)),
          "items" -> JsonSchema.Array(JsonSchema.Nullable(JsonSchema.Object(Nil)))
        )
      )
      RawJsonSchemas.freeFormObjects(typed) shouldBe Seq("counts", "items.[]")

      RawJsonSchemas.freeFormObjects(
        raw("""{"type": "object", "properties": {
          "meta": {"type": ["object", "null"]},
          "tags": {"type": "object", "additionalProperties": {"type": "string"}},
          "item": {"$ref": "#/$defs/Item"},
          "closed": {"type": "object", "additionalProperties": false}
        }, "$defs": {"Item": {"type": "object"}}}""")
      ) shouldBe Seq("meta", "tags", "item")

      RawJsonSchemas.freeFormObjects(raw("""{"type": "object"}""")) shouldBe Seq("<root>")
      RawJsonSchemas.freeFormObjects(
        JsonSchema.Object(Seq("a" -> JsonSchema.String()))
      ) shouldBe Nil
    }
  }

  "RawJsonSchemas.ofStructure" should {

    "take the map form as written" in {
      RawJsonSchemas.ofStructure(Right(Map("type" -> "object"))) shouldBe raw(
        """{"type":"object"}"""
      )
    }
  }

  "a schema as written" should {

    "be written as it is" in {
      Json.toJson(order: JsonSchema) shouldBe order.json
    }

    "be closed at every object in strict mode, its definitions included" in {
      val closed =
        JsonSchema
          .setAdditionalPropertiesToFalse(order, overrideExisting = true)
          .asInstanceOf[JsonSchema.Raw]
          .json
      (closed \ "additionalProperties").as[Boolean] shouldBe false
      (closed \ "$defs" \ "Item" \ "additionalProperties").as[Boolean] shouldBe false
      (closed \ "properties" \ "note" \ "additionalProperties").toOption shouldBe None
    }

    "lose its numeric bounds on request" in {
      val (sanitized, paths) = RawJsonSchemas.withoutNumericBounds(order)
      (sanitized.json \ "$defs" \ "Item" \ "properties" \ "qty" \ "minimum").toOption shouldBe None
      paths should have size 1
    }

    "carry its description" in {
      JsonSchema.descriptionOf(raw("""{"type":"string","description":"d"}""")) shouldBe Some(
        "d"
      )
      JsonSchema.withDescription(raw("""{"type":"string"}"""), Some("e")) shouldBe
        raw("""{"type":"string","description":"e"}""")
    }
  }

  "an image's detail level" should {

    "be written to image_url and read back (an unknown one as none)" in {
      val content: io.cequence.openaiscala.domain.Content =
        ImageURLContent("https://x/i.png", Some(ImageDetail.low))
      val json = Json.toJson(content)
      (json \ "image_url" \ "detail").as[String] shouldBe "low"
      json.as[io.cequence.openaiscala.domain.Content] shouldBe content

      Json
        .parse("""{"type":"image_url","image_url":{"url":"u","detail":"ultra"}}""")
        .as[io.cequence.openaiscala.domain.Content] shouldBe ImageURLContent("u")
      UserSeqMessage(Seq(TextContent("t"), ImageURLContent("u"))).content should have size 2
    }
  }
}
