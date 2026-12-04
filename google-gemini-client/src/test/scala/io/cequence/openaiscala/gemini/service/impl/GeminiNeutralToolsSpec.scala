package io.cequence.openaiscala.gemini.service.impl

import io.cequence.openaiscala.OpenAIScalaClientException
import io.cequence.openaiscala.domain.AssistantTool.FunctionTool
import io.cequence.openaiscala.domain.ChatCompletionTool.{MCPServerTool, SkillTool}
import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettings
import io.cequence.openaiscala.domain.{JsonSchema, UserMessage}
import io.cequence.openaiscala.gemini.domain.ChatRole.Model
import io.cequence.openaiscala.gemini.domain.response.{
  Candidate,
  GenerateContentResponse,
  UsageMetadata,
  FinishReason => GeminiFinishReason
}
import io.cequence.openaiscala.gemini.domain.settings.GenerateContentSettings
import io.cequence.openaiscala.gemini.domain.{
  Content,
  McpServer,
  Part,
  StreamableHttpTransport,
  Tool
}
import io.cequence.openaiscala.gemini.service.GeminiService
import io.cequence.openaiscala.testkit.CallTwinMocks
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{verify, when}
import org.scalatest.concurrent.ScalaFutures
import org.scalatest.matchers.should.Matchers
import org.scalatest.time.{Millis, Seconds, Span}
import org.scalatest.wordspec.AnyWordSpec

import scala.concurrent.duration._
import scala.concurrent.{ExecutionContext, Future}

/** The provider-neutral MCPServerTool / SkillTool on the Gemini adapter. */
class GeminiNeutralToolsSpec extends AnyWordSpec with Matchers with ScalaFutures {

  private implicit val ec: ExecutionContext = ExecutionContext.global

  implicit override val patienceConfig: PatienceConfig =
    PatienceConfig(timeout = Span(10, Seconds), interval = Span(50, Millis))

  private val deepwiki = MCPServerTool(
    "deepwiki",
    "https://mcp.deepwiki.com/mcp",
    authorizationToken = Some("tok"),
    headers = Map("x-api-key" -> "k"),
    timeout = Some(2.minutes)
  )

  "toGeminiMcpServersTool" should {

    "fold the servers into one mcpServers tool, the bearer as an Authorization header" in {
      OpenAIGeminiChatCompletionService.toGeminiMcpServersTool(
        Seq(deepwiki, MCPServerTool("exa", "https://mcp.exa.ai/mcp"))
      ) shouldBe Some(
        Tool.McpServers(
          Seq(
            McpServer(
              "deepwiki",
              StreamableHttpTransport(
                "https://mcp.deepwiki.com/mcp",
                headers = Some(Map("x-api-key" -> "k", "Authorization" -> "Bearer tok")),
                timeout = Some("120s")
              )
            ),
            McpServer("exa", StreamableHttpTransport("https://mcp.exa.ai/mcp"))
          )
        )
      )
    }

    "send nothing without MCP servers" in {
      OpenAIGeminiChatCompletionService.toGeminiMcpServersTool(
        Seq(FunctionTool("f", parameters = JsonSchema.Object(Nil)))
      ) shouldBe None
    }

    "refuse an MCPServerTool that requires approval - Gemini cannot ask" in {
      (the[OpenAIScalaClientException] thrownBy OpenAIGeminiChatCompletionService
        .toGeminiMcpServersTool(Seq(deepwiki.copy(requireApproval = true)))).getMessage should
        include("requireApproval")
    }

    "refuse approval decisions instead of starting a fresh run" in {
      import io.cequence.openaiscala.domain.response.ChatChunk
      import io.cequence.openaiscala.domain.settings.ToolApprovalSettingsOps._
      import play.api.libs.json.Json

      val request =
        ChatChunk.ToolApprovalRequest("mcpr_1", "t", "{}", Some("s"), "resp_1", Json.obj())
      val decisions = CreateChatCompletionSettings("gemini-2.5-flash")
        .setToolApprovalDecisions(Seq(request.approve))
      val adapter = new OpenAIGeminiChatCompletionService(
        CallTwinMocks.mockService(classOf[GeminiService])
      )

      adapter
        .createChatCompletion(Seq(UserMessage("hi")), decisions)
        .failed
        .futureValue
        .getMessage should include("cannot resume a run paused for tool approval")
    }

    "refuse a SkillTool - Gemini has no skills" in {
      (the[OpenAIScalaClientException] thrownBy OpenAIGeminiChatCompletionService
        .toGeminiMcpServersTool(Seq(SkillTool("pptx")))).getMessage should include(
        "no agent skills"
      )
    }
  }

  "requireMcpServersAlone" should {

    "refuse mcpServers next to function declarations or other Gemini tools, naming them" in {
      val mcp = OpenAIGeminiChatCompletionService.toGeminiMcpServersTool(Seq(deepwiki)).get

      (the[OpenAIScalaClientException] thrownBy OpenAIGeminiChatCompletionService
        .requireMcpServersAlone(
          Seq(Tool.FunctionDeclarations(Nil), mcp, Tool.GoogleSearch)
        )).getMessage should include("functionDeclarations, googleSearch")

      OpenAIGeminiChatCompletionService.requireMcpServersAlone(Seq(mcp))
      OpenAIGeminiChatCompletionService.requireMcpServersAlone(
        Seq(Tool.FunctionDeclarations(Nil), Tool.GoogleSearch)
      )
    }
  }

  "mcpCallRule" should {

    "count the neutral tools' servers as MCP servers" in {
      val rule = OpenAIGeminiChatCompletionService.mcpCallRule(
        CreateChatCompletionSettings("gemini-2.5-flash"),
        Seq(deepwiki, FunctionTool("get_weather", parameters = JsonSchema.Object(Nil)))
      )

      rule.isMcpCall("deepwiki_ask_question") shouldBe true
      rule.isMcpCall("ask_question") shouldBe true
      rule.isMcpCall("get_weather") shouldBe false
    }
  }

  "createChatToolCompletion" should {

    def adapter(captor: ArgumentCaptor[GenerateContentSettings]) = {
      val underlying = CallTwinMocks.mockService(classOf[GeminiService])
      when(underlying.generateContent(any(), any())).thenReturn(
        Future.successful(
          GenerateContentResponse(
            candidates = Seq(
              Candidate(
                Content(Seq(Part.Text("ok")), Some(Model)),
                finishReason = Some(GeminiFinishReason.STOP),
                index = Some(0)
              )
            ),
            usageMetadata = UsageMetadata(promptTokenCount = 1, totalTokenCount = 2),
            modelVersion = "gemini-2.5-flash"
          )
        )
      )
      (new OpenAIGeminiChatCompletionService(underlying), underlying)
    }

    "send the mcpServers tool on its own" in {
      val captor = ArgumentCaptor.forClass(classOf[GenerateContentSettings])
      val (service, underlying) = adapter(captor)

      service
        .createChatToolCompletion(
          Seq(UserMessage("hi")),
          Seq(deepwiki),
          None,
          CreateChatCompletionSettings("gemini-2.5-flash")
        )
        .futureValue

      verify(underlying).generateContent(any(), captor.capture())
      captor.getValue.tools
        .getOrElse(Nil)
        .collect { case t: Tool.McpServers =>
          t.mcpServers.map(_.name)
        }
        .flatten shouldBe Seq("deepwiki")
    }

    "send a function tool's parameters as a JSON Schema - nullable fields as anyOf" in {
      val captor = ArgumentCaptor.forClass(classOf[GenerateContentSettings])
      val (service, underlying) = adapter(captor)
      val parameters = JsonSchema.Object(
        Seq(
          "city" -> JsonSchema.String(Some("The city")),
          "zip" -> JsonSchema.Nullable(JsonSchema.String(Some("Postal code, null if unknown")))
        ),
        Seq("city", "zip")
      )

      service
        .createChatToolCompletion(
          Seq(UserMessage("hi")),
          Seq(FunctionTool("get_weather", Some("Weather"), parameters)),
          None,
          CreateChatCompletionSettings("gemini-2.5-flash")
        )
        .futureValue

      verify(underlying).generateContent(any(), captor.capture())
      val declaration = captor.getValue.tools
        .getOrElse(Nil)
        .collect { case t: Tool.FunctionDeclarations => t.functionDeclarations }
        .flatten
        .head

      declaration.parameters shouldBe None
      declaration.parametersJsonSchema shouldBe Some(
        play.api.libs.json.Json.toJson[JsonSchema](parameters)(
          io.cequence.openaiscala.JsonFormats.jsonSchemaFormat
        )
      )
      (declaration.parametersJsonSchema.get \ "properties" \ "zip" \ "anyOf").isDefined shouldBe
        true
    }

    "fail fast when an MCPServerTool is combined with a function tool" in {
      val captor = ArgumentCaptor.forClass(classOf[GenerateContentSettings])
      val (service, _) = adapter(captor)

      val e = service
        .createChatToolCompletion(
          Seq(UserMessage("hi")),
          Seq(deepwiki, FunctionTool("get_weather", parameters = JsonSchema.Object(Nil))),
          None,
          CreateChatCompletionSettings("gemini-2.5-flash")
        )
        .failed
        .futureValue

      e shouldBe an[OpenAIScalaClientException]
      e.getMessage should include("functionDeclarations")
    }
  }
}
