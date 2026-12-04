package io.cequence.openaiscala.service

import io.cequence.openaiscala.JsonFormats.jsonSchemaFormat
import io.cequence.openaiscala.domain.JsonSchema
import io.cequence.wsclient.JsonUtil
import play.api.libs.json.{
  JsArray,
  JsBoolean,
  JsError,
  JsNumber,
  JsObject,
  JsString,
  JsSuccess,
  JsValue,
  Json
}

import scala.collection.mutable

/**
 * Schemas as written ([[JsonSchema.Raw]], since 2.1.0) for the places that need the typed
 * form: a provider's own schema type (Gemini's structured output, Vertex AI) or a schema the
 * library plans from.
 */
object RawJsonSchemas {

  // the keywords the typed form models
  private val modelled = Set(
    "type",
    "properties",
    "required",
    "additionalProperties",
    "description",
    "items",
    "enum",
    "minimum",
    "maximum",
    "anyOf",
    // read as anyOf / enum below
    "oneOf",
    "const",
    // resolved below
    "$ref",
    "$defs",
    "definitions",
    // no meaning for generation
    "title",
    "$schema",
    "$id",
    "$comment",
    "examples",
    "default"
  )

  /** A `JsonSchemaDef`'s structure as a schema: the map form as written. */
  def ofStructure(structure: Either[JsonSchema, Map[String, Any]]): JsonSchema =
    structure match {
      case Left(schema) => schema
      case Right(map) =>
        Json.toJson(map)(JsonUtil.StringAnyMapFormat) match {
          case json: JsObject => JsonSchema.Raw(json)
          case other =>
            throw new IllegalArgumentException(s"A JSON schema must be an object: $other")
        }
    }

  /**
   * The typed form of a schema: a raw one with its local `$ref`s inlined (`#/$defs/<name>`,
   * `#/definitions/<name>`; a recursive or remote one is read as a string), `oneOf` read as
   * `anyOf`, `const` as a one-value `enum`, a free-form object (no `properties`) as an object
   * without properties, an array without one item schema as strings (a tuple as any of its
   * items), and read with the typed reader - with the keywords left out, by path. Other
   * schemas come back as they are. A schema the typed form still cannot read (an unknown
   * `type`) is an `IllegalArgumentException` naming why.
   */
  def typed(schema: JsonSchema): (JsonSchema, Seq[String]) =
    schema match {
      case raw: JsonSchema.Raw =>
        val dropped = mutable.LinkedHashSet.empty[String]
        val definitions =
          Seq("$defs", "definitions")
            .flatMap(key => (raw.json \ key).asOpt[JsObject])
            .foldLeft(
              Map.empty[String, JsObject]
            ) {
              (
                acc,
                defs
              ) =>
                acc ++ defs.fields.collect { case (name, d: JsObject) => name -> d }
            }

        def resolve(
          ref: String,
          path: String,
          seen: Set[String]
        ): Option[JsObject] = {
          val name = ref.split('/').lastOption.getOrElse("")
          val local = ref.startsWith("#/$defs/") || ref.startsWith("#/definitions/")
          if (!local || seen.contains(name)) {
            dropped += s"$path ($$ref $ref)"
            None
          } else
            definitions.get(name)
        }

        def walk(
          json: JsObject,
          path: String,
          seen: Set[String]
        ): JsObject =
          (json \ "$ref").asOpt[String] match {
            case Some(ref) =>
              resolve(ref, path, seen).fold(Json.obj("type" -> "string"): JsObject) { target =>
                val name = ref.split('/').last
                // the referring schema's own keywords (a description) win over the target's
                walk(target ++ (json - "$ref"), path, seen + name)
              }

            case None =>
              withShape(
                withType(
                  JsObject(json.fields.flatMap {
                    case ("properties", props: JsObject) =>
                      Seq("properties" -> JsObject(props.fields.map {
                        case (name, p: JsObject) => name -> walk(p, s"$path.$name", seen)
                        case other               => other
                      }))
                    case ("items", items: JsObject) =>
                      Seq("items" -> walk(items, s"$path[]", seen))
                    // a tuple: the typed form has one item schema - any of the tuple's
                    case ("items", JsArray(tuple)) if tuple.exists(_.isInstanceOf[JsObject]) =>
                      dropped += s"$path (tuple items - read as any of them)"
                      Seq("items" -> Json.obj("anyOf" -> JsArray(tuple.zipWithIndex.collect {
                        case (item: JsObject, i) => walk(item, s"$path[$i]", seen)
                      })))
                    // an open object's value schema has no place in the typed form - it stays
                    // an open object (a map)
                    case ("additionalProperties", _: JsObject) =>
                      dropped += s"$path (additionalProperties schema - read as an open object)"
                      Seq("additionalProperties" -> JsBoolean(true))
                    case ("anyOf" | "oneOf", JsArray(branches)) =>
                      Seq("anyOf" -> JsArray(branches.zipWithIndex.map {
                        case (b: JsObject, i) => walk(b, s"$path|$i", seen)
                        case (other, _)       => other
                      }))
                    case ("const", value) =>
                      Seq("enum" -> JsArray(Seq(value)))
                    case ("$defs" | "definitions", _) =>
                      Nil
                    case (key, value) if modelled.contains(key) =>
                      Seq(key -> value)
                    case (key, _) =>
                      dropped += s"$path ($key)"
                      Nil
                  }),
                  path
                ),
                path
              )
          }

        // the typed form needs `properties` on an object and one `items` schema on an array: a
        // free-form object (a map, `{"type": "object"}`) gets no properties, an array without
        // items gets string items (named among what was left out)
        def withShape(
          json: JsObject,
          path: String
        ): JsObject = {
          val types = (json \ "type").toOption.toSeq.flatMap {
            case JsString(single) => Seq(single)
            case JsArray(several) => several.collect { case JsString(t) => t }
            case _                => Nil
          }
          val withProperties =
            if (types.contains("object") && (json \ "properties").asOpt[JsObject].isEmpty)
              json + ("properties" -> Json.obj())
            else
              json
          if (types.contains("array") && (withProperties \ "items").asOpt[JsObject].isEmpty) {
            dropped += s"$path (array without items - read as strings)"
            withProperties + ("items" -> Json.obj("type" -> "string"))
          } else
            withProperties
        }

        // the typed form needs a type: from the values of an enum, from properties / items -
        // else a string, named among what was left out
        def withType(
          json: JsObject,
          path: String
        ): JsObject =
          if (json.keys.contains("type") || json.keys.contains("anyOf"))
            json
          else {
            val fromEnum = (json \ "enum").asOpt[JsArray].flatMap(_.value.headOption).map {
              case _: JsString                    => "string"
              case _: JsBoolean                   => "boolean"
              case n: JsNumber if n.value.isWhole => "integer"
              case _: JsNumber                    => "number"
              case _                              => "string"
            }
            val inferred = fromEnum
              .orElse(if (json.keys.contains("properties")) Some("object") else None)
              .orElse(if (json.keys.contains("items")) Some("array") else None)
              .getOrElse {
                dropped += s"$path (no type - read as a string)"
                "string"
              }
            json + ("type" -> JsString(inferred))
          }

        val inlined = walk(raw.json, "<root>", Set.empty)
        inlined.validate[JsonSchema] match {
          case JsSuccess(schema, _) =>
            (schema, dropped.toSeq)

          case JsError(errors) =>
            val reasons = errors.flatMap { case (at, failures) =>
              failures.map(failure => s"$at: ${failure.message}")
            }
            throw new IllegalArgumentException(
              s"The JSON Schema cannot be read into a typed one: ${reasons.mkString("; ")}"
            )
        }

      case other => (other, Nil)
    }

  /** [[typed]], or None for a schema the typed form cannot read - for estimates. */
  def typedOption(schema: JsonSchema): Option[JsonSchema] =
    try Some(typed(schema)._1)
    catch { case _: IllegalArgumentException => None }

  /** [[typed]], naming what was left out in a warning (`where`: the destination). */
  def typedWarned(
    schema: JsonSchema,
    warn: String => Unit,
    where: String
  ): JsonSchema = {
    val (result, dropped) = typed(schema)
    if (dropped.nonEmpty)
      warn(
        s"$where takes no JSON Schema as written - read into its own form, without: ${dropped.mkString(", ")}"
      )
    result
  }

  /**
   * The paths of a schema's free-form objects: objects without `properties` that are not
   * closed (`additionalProperties` absent, true or a schema - a map, or any object). Gemini's
   * and Vertex AI's structured output need properties on an object, and Anthropic's needs
   * `additionalProperties: false` on every one, so none of them can hold such an object (a raw
   * schema is read in its typed form first; one that form cannot read has none).
   */
  def freeFormObjects(schema: JsonSchema): Seq[String] = {
    def pathOf(path: Seq[String]): String =
      if (path.isEmpty)
        "<root>"
      else
        path.mkString(".")

    def aux(
      path: Seq[String],
      schema: JsonSchema
    ): Seq[String] =
      schema match {
        case JsonSchema.Object(properties, _, additionalProperties, _) =>
          val here =
            if (properties.isEmpty && !additionalProperties.contains(false))
              Seq(pathOf(path))
            else
              Nil
          here ++ properties.flatMap { case (name, property) => aux(path :+ name, property) }

        case JsonSchema.Array(items, _) =>
          aux(path :+ "[]", items)

        case JsonSchema.AnyOf(schemas, _) =>
          schemas.flatMap(aux(path, _)).distinct

        case raw: JsonSchema.Raw =>
          typedOption(raw).fold(Seq.empty[String])(aux(path, _))

        case _: JsonSchema.Typed =>
          Nil
      }

    aux(Nil, schema)
  }

  /**
   * A raw schema without `minimum` / `maximum` (and their exclusive forms) - with the paths.
   */
  def withoutNumericBounds(raw: JsonSchema.Raw): (JsonSchema.Raw, Seq[String]) = {
    val bounds = Set("minimum", "maximum", "exclusiveMinimum", "exclusiveMaximum")
    val dropped = mutable.ListBuffer.empty[String]

    def walk(
      value: JsValue,
      path: String
    ): JsValue =
      value match {
        case obj: JsObject =>
          // `"type": "integer"`, or a type array with it (`["integer", "null"]`)
          val types = (obj \ "type").toOption.toSeq.flatMap {
            case JsString(single) => Seq(single)
            case JsArray(several) => several.collect { case JsString(t) => t }
            case _                => Nil
          }
          val isNumber = types.exists(t => t == "number" || t == "integer")
          if (isNumber && obj.keys.exists(bounds.contains))
            dropped += path
          JsObject(obj.fields.collect {
            case (key, v) if !(isNumber && bounds.contains(key)) =>
              val childPath = key match {
                case "properties" | "$defs" | "definitions" => path
                case "items"                                => s"$path[]"
                case other if path == "<root>"              => other
                case other                                  => s"$path.$other"
              }
              key -> walk(v, childPath)
          })
        case JsArray(items) => JsArray(items.map(walk(_, path)))
        case other          => other
      }

    (JsonSchema.Raw(walk(raw.json, "<root>").as[JsObject]), dropped.toSeq)
  }
}
