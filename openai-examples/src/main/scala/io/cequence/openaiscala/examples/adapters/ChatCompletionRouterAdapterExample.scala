package io.cequence.openaiscala.examples.adapters

import io.cequence.openaiscala.anthropic.service.AnthropicServiceFactory
import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettings
import io.cequence.openaiscala.domain.{Models, SystemMessage, UserMessage}
import io.cequence.openaiscala.examples.ExampleBase
import io.cequence.openaiscala.service._
import io.cequence.openaiscala.service.adapter.OpenAIServiceAdapters
import io.cequence.wsclient.domain.WsRequestContext

import scala.concurrent.Future

/**
 * Requirements:
 *   - `OCTOAI_TOKEN` environment variable to be set
 *   - Ollama service running locally
 *   - `ANTHROPIC_API_KEY` environment variable to be set
 *   - `FIREWORKS_API_KEY` environment variable to be set
 */
object ChatCompletionRouterAdapterExample extends ExampleBase[OpenAIService] {

  // OctoML
  private val octoMLService = OpenAIChatCompletionServiceFactory(
    coreUrl = "https://text.octoai.run/v1/",
    WsRequestContext(
      authHeaders = Seq(("Authorization", s"Bearer ${sys.env("OCTOAI_TOKEN")}"))
    )
  )

  // Ollama
  private val ollamaService = OpenAIChatCompletionServiceFactory(
    coreUrl = "http://localhost:11434/v1/"
  )

  // Fireworks AI
  private val fireworksService = OpenAIChatCompletionServiceFactory(
    coreUrl = "https://api.fireworks.ai/inference/v1/",
    WsRequestContext(
      authHeaders = Seq(("Authorization", s"Bearer ${sys.env("FIREWORKS_API_KEY")}"))
    )
  )

  // Anthropic
  private val anthropicService = AnthropicServiceFactory.asOpenAI()

  // OpenAI
  private val openAIService = OpenAIServiceFactory()

  override val service: OpenAIService =
    OpenAIServiceAdapters.forFullService.chatCompletionRouter(
      // OpenAI service is default so no need to specify its models here
      serviceModels = Map(
        octoMLService -> Seq(Models.octoML.graveyard.mixtral_8x22b_instruct),
        ollamaService -> Seq(Models.ollama.llama2),
        fireworksService -> Seq(
          Models.fireworks.llama_v3_8b_instruct,
          Models.fireworks.drbx_instruct
        ),
        anthropicService -> Seq(
          Models.anthropic.claude_sonnet_5,
          Models.anthropic.claude_opus_5,
          Models.anthropic.claude_haiku_4_5
        )
      ),
      openAIService
    )

  private val messages = Seq(
    SystemMessage("You are a helpful assistant."),
    UserMessage("What is the weather like in Norway?")
  )

  override protected def run: Future[_] =
    for {
      // runs on OctoML
      _ <- runChatCompletionAux(Models.octoML.graveyard.mixtral_8x22b_instruct)

      // runs on Ollama
      _ <- runChatCompletionAux(Models.ollama.llama2)

      // runs on Fireworks AI
      _ <- runChatCompletionAux(Models.fireworks.llama_v3_8b_instruct)

      // runs on Fireworks AI
      _ <- runChatCompletionAux(Models.fireworks.drbx_instruct)

      // runs on Anthropic
      _ <- runChatCompletionAux(Models.anthropic.claude_haiku_4_5)

      // runs on OpenAI
      _ <- runChatCompletionAux(Models.openai.gpt_5_4_mini)

      // runs on OpenAI (non-chat-completion function)
      _ <- service.listModels.map(_.foreach(println))
    } yield ()

  private def runChatCompletionAux(model: String) = {
    println(s"Running chat completion with the model '$model'\n")

    service
      .createChatCompletion(
        messages = messages,
        settings = CreateChatCompletionSettings(
          model = model,
          temperature = Some(0.1),
          max_tokens = Some(1024),
          top_p = Some(0.9),
          presence_penalty = Some(0)
        )
      )
      .map { response =>
        printMessageContent(response)
        println("--------")
      }
  }
}
