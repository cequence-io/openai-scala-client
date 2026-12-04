package io.cequence.openaiscala.service.impl

import io.cequence.openaiscala.JsonFormats.chatCompletionToolFormat
import io.cequence.openaiscala.domain.AssistantTool.FunctionTool
import io.cequence.openaiscala.OpenAIScalaClientException
import io.cequence.openaiscala.domain.{ChatCompletionTool, JsonSchema, Models, UserMessage}
import io.cequence.openaiscala.domain.settings.{
  CreateChatCompletionSettings,
  ReasoningEffort,
  ToolChoiceMode
}
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.libs.json.{JsObject, JsValue, Json}

/**
 * `ChatCompletionBodyMaker.createToolBodyParams` (shared by the sync and the typed streamed
 * tool completion) and `createStreamOptionsParams`.
 */
class ChatToolBodyParamsSpec extends AnyWordSpec with Matchers {

  private object maker extends ChatCompletionBodyMaker {
    def toolParams(
      tools: Seq[ChatCompletionTool],
      choice: Option[String],
      mode: Option[ToolChoiceMode] = None
    ): Map[String, JsValue] =
      createToolBodyParams(tools, choice, mode).collect { case (param, Some(json)) =>
        param.toString -> json
      }.toMap

    def body(settings: CreateChatCompletionSettings): Map[String, JsValue] =
      createBodyParamsForChatCompletion(
        Seq(UserMessage("hi")),
        settings,
        stream = false
      ).collect { case (param, Some(json)) =>
        param.toString -> json
      }.toMap

    def toolSettings(settings: CreateChatCompletionSettings): CreateChatCompletionSettings =
      settingsForChatToolCompletion(settings)

    def toolsViaResponses(model: String): Boolean = chatToolsRequireResponsesAPI(model)

    def streamOptions(settings: CreateChatCompletionSettings): Map[String, JsValue] =
      createStreamOptionsParams(settings).collect { case (param, Some(json)) =>
        param.toString -> json
      }.toMap
  }

  private val weather = FunctionTool(
    name = "get_weather",
    description = Some("Get the weather"),
    parameters = JsonSchema.Object(properties = Nil)
  )

  "createToolBodyParams" should {

    "send a tool choice mode - a forced function wins over it (since 2.1.0)" in {
      maker.toolParams(Seq(weather), None, Some(ToolChoiceMode.Required))(
        "tool_choice"
      ) shouldBe Json.toJson("required")
      maker.toolParams(Seq(weather), None, Some(ToolChoiceMode.Disabled))(
        "tool_choice"
      ) shouldBe Json.toJson("none")
      (maker.toolParams(Seq(weather), Some("get_weather"), Some(ToolChoiceMode.Disabled))(
        "tool_choice"
      ) \ "function" \ "name").as[String] shouldBe "get_weather"
      maker.toolParams(Seq(weather), None).get("tool_choice") shouldBe None
    }

    "send a raw parameter schema as written, closed in strict mode (since 2.1.0)" in {
      val raw = Json
        .parse(
          """{"type":"object","properties":{"item":{"$ref":"#/$defs/Item"}},"required":["item"],
          |"$defs":{"Item":{"type":"object","properties":{"sku":{"type":"string","pattern":"^[A-Z]+$"}},"required":["sku"]}}}""".stripMargin
        )
        .as[JsObject]

      val loose = maker.toolParams(
        Seq(FunctionTool("order", parameters = JsonSchema.Raw(raw))),
        None
      )
      (loose("tools")(0) \ "function" \ "parameters").as[JsObject] shouldBe raw

      val strict = maker.toolParams(
        Seq(FunctionTool("order", parameters = JsonSchema.Raw(raw), strict = Some(true))),
        None
      )
      val parameters = (strict("tools")(0) \ "function" \ "parameters").as[JsObject]
      (parameters \ "additionalProperties").as[Boolean] shouldBe false
      (parameters \ "$defs" \ "Item" \ "additionalProperties").as[Boolean] shouldBe false
      (parameters \ "$defs" \ "Item" \ "properties" \ "sku" \ "pattern")
        .as[String] shouldBe "^[A-Z]+$"
    }

    "emit OpenAI-shaped tools and a forced tool_choice" in {
      val params = maker.toolParams(Seq(weather), Some("get_weather"))

      params("tools") shouldBe Json.arr(
        Json.obj("type" -> "function", "function" -> Json.toJson(weather))
      )
      params("tool_choice") shouldBe Json.obj(
        "type" -> "function",
        "function" -> Json.obj("name" -> "get_weather")
      )
    }

    "omit tool_choice when no tool is forced" in {
      maker.toolParams(Seq(weather), None).keySet shouldBe Set("tools")
    }

    "refuse the provider-neutral tools, which the chat completions API cannot carry" in {
      val e = the[OpenAIScalaClientException] thrownBy maker.toolParams(
        Seq(
          weather,
          ChatCompletionTool.MCPServerTool("deepwiki", "https://mcp.deepwiki.com/mcp")
        ),
        None
      )
      e.getMessage should include("MCPServerTool(deepwiki)")
      e.getMessage should include("Responses API")

      (the[OpenAIScalaClientException] thrownBy maker.toolParams(
        Seq(ChatCompletionTool.SkillTool("pptx")),
        None
      )).getMessage should include("SkillTool(pptx)")
    }
  }

  "the GPT-6 dispatch" should {

    "keep reasoning_effort 'none' for gpt-6-luna/sol but lift it to 'low' for gpt-6-astra" in {
      val none = CreateChatCompletionSettings(
        model = Models.openai.gpt_6_luna,
        max_tokens = Some(100),
        temperature = Some(0.2),
        reasoning_effort = Some(ReasoningEffort.none)
      )

      val luna = maker.body(none)
      luna("reasoning_effort") shouldBe Json.toJson("none")
      luna.get("max_tokens") shouldBe None
      luna("temperature") shouldBe Json.toJson(1d)

      maker.body(none.copy(model = Models.openai.gpt_6_sol))("reasoning_effort") shouldBe
        Json.toJson("none")
      maker.body(none.copy(model = "global." + Models.bedrock.gpt_6_sol))(
        "reasoning_effort"
      ) shouldBe Json.toJson("none")
      maker.body(none.copy(model = Models.openai.gpt_6_astra))("reasoning_effort") shouldBe
        Json.toJson("low")
      maker.body(none.copy(model = Models.openai.gpt_6_1_sol))("reasoning_effort") shouldBe
        Json.toJson("low")
    }

    "force reasoning_effort 'none' for gpt-6-luna/sol function tools on chat completions" in {
      val high = CreateChatCompletionSettings(
        model = Models.openai.gpt_6_luna,
        reasoning_effort = Some(ReasoningEffort.high)
      )

      maker.toolSettings(high).reasoning_effort shouldBe Some(ReasoningEffort.none)
      maker
        .toolSettings(high.copy(model = Models.openai.gpt_6_sol, reasoning_effort = None))
        .reasoning_effort shouldBe Some(ReasoningEffort.none)
      maker.toolsViaResponses(Models.openai.gpt_6_luna) shouldBe false
      maker.toolsViaResponses(Models.openai.gpt_6_astra) shouldBe true
      maker.toolsViaResponses(Models.openai.gpt_6_1_sol) shouldBe true
    }
  }

  "createStreamOptionsParams" should {

    "ask for the trailing usage chunk by default" in {
      maker.streamOptions(CreateChatCompletionSettings("gpt-x")) shouldBe
        Map("stream_options" -> Json.obj("include_usage" -> true))
    }

    "leave stream_options alone when the caller set it via extra_params" in {
      val settings = CreateChatCompletionSettings("gpt-x")
        .copy(extra_params = Map("stream_options" -> Map("include_usage" -> false)))

      maker.streamOptions(settings) shouldBe empty
    }
  }
}
