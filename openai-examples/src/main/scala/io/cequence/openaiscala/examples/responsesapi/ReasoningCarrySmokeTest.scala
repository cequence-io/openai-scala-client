package io.cequence.openaiscala.examples.responsesapi

import io.cequence.openaiscala.anthropic.service.AnthropicServiceFactory
import io.cequence.openaiscala.domain.AssistantTool.FunctionTool
import io.cequence.openaiscala.domain._
import io.cequence.openaiscala.domain.response.{ChatChunk, ChatToolCompletionResponse}
import io.cequence.openaiscala.domain.settings.{CreateChatCompletionSettings, ReasoningEffort}
import io.cequence.openaiscala.domain.settings.ResponsesChatCompletionSettingsOps._
import io.cequence.openaiscala.gemini.domain.settings.CreateChatCompletionSettingsOps._
import io.cequence.openaiscala.gemini.service.GeminiServiceFactory
import io.cequence.openaiscala.service.OpenAIStreamedServiceImplicits._
import io.cequence.openaiscala.service.{
  BedrockEndpoint,
  ChatProviderSettings,
  OpenAIChatCompletionService,
  OpenAIChatCompletionServiceFactory,
  OpenAIChatCompletionStreamedServiceExtra,
  OpenAIServiceFactory
}
import io.cequence.openaiscala.vertexai.domain.settings.CreateChatCompletionSettingsOps.RichVertexAICreateChatCompletionSettings
import io.cequence.openaiscala.vertexai.service.VertexAIServiceFactory

import io.cequence.wsclient.service.ws.Timeouts

import scala.concurrent.duration._
import scala.concurrent.{Await, ExecutionContext, Future}
import scala.util.{Failure, Success, Try}

/**
 * Live smoke test for reasoning carried between the rounds of a tool loop: a reply's reasoning
 * comes back as a [[ReasoningMessage]] in its `historyMessages`, and the next round sends it
 * back - to the service that returned it only, in its provider's form.
 *
 *   - `responses`: OpenAI direct (gpt-5.4-mini with effort high, GPT-6 Luna) and Bedrock
 *     runtime (`us.openai.gpt-6.1-sol`, us-east-1) through the Responses API (encrypted
 *     reasoning items), plus a failover in both directions (the other service leaves the
 *     reasoning out - sent, it would be a 400 - and the round is answered), GPT-6 Luna on the
 *     merged streamed service (`OpenAIServiceFactory.withStreaming()`): a sync round 1, then
 *     round 2 as a typed stream, Bedrock's `global.openai.gpt-6.1-sol` at the default effort
 *     and at xhigh (round 1 must reason), and reasoning summaries on sync calls
 *     (`setResponsesReasoningSummary()`, no effort): a plain chat completion (which the flag
 *     sends through the Responses API) and a carry whose items hold summaries, on OpenAI and
 *     Bedrock
 *   - `anthropic`: Claude Haiku 5.5, Sonnet 5.6 and Opus 5.6 (signed thinking blocks), plus a
 *     forced tool in round 1 and none in round 2 (its thinking must then stay out)
 *   - `gemini`: Gemini 2.5 Flash and 3.8 Flash with thought summaries asked for
 *     (`setGeminiIncludeThoughts()`, no reasoning effort - thought parts)
 *   - `vertex`: Gemini 2.5 Flash on Vertex AI with thoughts asked for
 *   - `responses-stream` (GPT-6 Luna on the merged streamed service, OpenAI only), and in each
 *     of `anthropic`, `gemini` (3.8 Flash) and `vertex`: round 1 as a typed stream, its
 *     reasoning built from the chunks (`ReasoningMessage.fromChunks`, since 2.2.0)
 *     (`setVertexAIIncludeThoughts()`; `VERTEXAI_PROJECT_ID`, optional `VERTEXAI_LOCATION`,
 *     Google application-default credentials)
 *   - `chat`: chat completions providers - DeepSeek (`reasoning_content`), Fireworks gpt-oss
 *     (`reasoning_content`), Mistral Medium (thinking chunks), MiniMax-M3.1-Flash and
 *     MiniMax-M3 (`reasoning_content`; M3 with the `reasoning_split` its conversion sends)
 *
 * Each carry section checks that round 2 with the reasoning reads more input tokens than round
 * 2 without it, i.e. that it was sent and read. A model sometimes answers without reasoning -
 * then there is nothing to carry and the section says so. Every section prints PASS/FAIL; the
 * exit code is 1 if any failed. Args: `[responses] [responses-stream] [anthropic] [gemini]
 * [vertex] [chat]` (all by default). Requires the keys of the groups run:
 * `OPENAI_SCALA_CLIENT_API_KEY` and a Bedrock API key (`AWS_BEARER_TOKEN_BEDROCK`),
 * `ANTHROPIC_API_KEY`, `GOOGLE_API_KEY`, `DEEPSEEK_API_KEY` / `FIREWORKS_API_KEY` /
 * `MISTRAL_API_KEY` / `MINIMAX_API_KEY`.
 */
object ReasoningCarrySmokeTest {

  private implicit val ec: ExecutionContext = ExecutionContext.global
  // only the typed stream of the merged streamed service needs one

  private val weather = FunctionTool(
    name = "get_weather",
    description = Some("Current weather for a city"),
    parameters = JsonSchema.Object(
      properties = Seq("city" -> JsonSchema.String()),
      required = Seq("city")
    )
  )

  // a question that needs some thinking before the tool calls
  private val question = UserMessage(
    "A courier leaves Oslo at 07:40 and drives at 83 km/h; a second leaves Madrid at 09:15 at 97 km/h towards " +
      "each other on a 2,800 km route with a 35-minute stop each. Work out which city each courier is closest to " +
      "when they meet, then call the weather tool for exactly those cities, and answer in one sentence with the " +
      "warmer one."
  )

  // a question to reason about, with no tools - a one-step question gets an empty summary
  private val puzzle = UserMessage(
    "How many positive integers below 10,000 are divisible by 7 or 11 but not by both, and have a digit sum " +
      "divisible by 3? Give only the final number."
  )

  private def toolResults(response: ChatToolCompletionResponse): Seq[ToolMessage] =
    response.assistantToolMessage.tool_calls.collect { case (id, call: FunctionCallSpec) =>
      toolResult(id, call)
    }

  private def toolResult(
    id: String,
    call: FunctionCallSpec
  ): ToolMessage = {
    val celsius =
      if (call.arguments.contains("slo"))
        4
      else
        21
    ToolMessage(Some(s"""{"temp_c": $celsius}"""), id, call.name)
  }

  private def await[T](future: Future[T]): T = Await.result(future, 11.minutes)

  private def promptTokens(response: ChatToolCompletionResponse): Int =
    response.usage.map(_.prompt_tokens).getOrElse(0)

  private def describe(reasoning: ReasoningMessage): String = {
    def chars(value: Option[String]) = value.map(_.length).getOrElse(0)
    val kinds = reasoning.blocks.map { block =>
      val parts = Seq(
        block.field
          .map(field => s"$field text ${chars(block.text)}")
          .orElse(block.text.map(text => s"text ${text.length}")),
        Some(block.summary)
          .filter(_.nonEmpty)
          .map(summary => s"summary ${summary.map(_.length).sum}"),
        block.signature.map(signature => s"signature ${signature.length}"),
        block.encrypted.map(encrypted => s"encrypted ${encrypted.length}")
      ).flatten
      s"block (${parts.mkString(", ")} chars)"
    }
    kinds.mkString(" + ")
  }

  def main(args: Array[String]): Unit = {
    val groups =
      if (args.nonEmpty)
        args.toSet
      else
        Set("responses", "responses-stream", "anthropic", "gemini", "vertex", "chat")

    var failures = 0
    def section(name: String)(body: => String): Unit =
      Try(body) match {
        case Success(message) => println(s"PASS $name - $message")
        case Failure(e) =>
          failures += 1
          println(s"FAIL $name - ${e.getClass.getSimpleName}: ${e.getMessage}")
      }

    // round 1, then round 2 with and without the carried reasoning
    def carry(
      service: OpenAIChatCompletionService,
      settings: CreateChatCompletionSettings
    ): (ChatToolCompletionResponse, String) = {
      val first = await(
        service.createChatToolCompletion(Seq(question), Seq(weather), None, settings)
      )
      val results = toolResults(first)
      require(results.nonEmpty, "round 1 made no tool call")

      first.reasoningMessage match {
        case None =>
          (first, "round 1 answered without reasoning - nothing to carry")

        case Some(reasoning) =>
          val withReasoning = await(
            service.createChatToolCompletion(
              Seq(question) ++ first.historyMessages ++ results,
              Seq(weather),
              None,
              settings
            )
          )
          val without = await(
            service.createChatToolCompletion(
              Seq(question, first.assistantToolMessage) ++ results,
              Seq(weather),
              None,
              settings
            )
          )
          require(
            promptTokens(withReasoning) > promptTokens(without),
            s"round 2 read ${promptTokens(withReasoning)} input tokens with the reasoning, ${promptTokens(without)} without - it was not sent"
          )
          (
            first,
            s"${describe(reasoning)}; round 2 read ${promptTokens(withReasoning)} input tokens with it, ${promptTokens(without)} without; answer: ${withReasoning.assistantToolMessage.content.getOrElse("(tool calls)").take(100)}"
          )
      }
    }

    // OpenAI's GPT-6 at times returns a reasoning item with an EMPTY summary although one was
    // asked for (raw, 2026-10-29: 1 of 3 identical calls) - so a reply that reasoned but
    // summarized nothing is asked again, at most 3 times; one without reasoning is not
    def summarized[T](attempt: () => (T, Option[ReasoningMessage])): (T, String) = {
      def go(n: Int): (T, String) = {
        val (result, reasoning) = attempt()
        if (reasoning.forall(_.text.nonEmpty))
          (
            result,
            if (n == 1) "first try" else s"try $n of 3 - the earlier ones summarized nothing"
          )
        else if (n < 3)
          go(n + 1)
        else
          sys.error(s"reasoned but summarized nothing in 3 tries: ${reasoning.map(describe)}")
      }
      go(1)
    }

    // round 1 sync, then round 2 as a typed stream - with and without the carried reasoning
    def carryIntoStream(
      service: OpenAIChatCompletionService with OpenAIChatCompletionStreamedServiceExtra,
      settings: CreateChatCompletionSettings
    ): String = {
      val first = await(
        service.createChatToolCompletion(Seq(question), Seq(weather), None, settings)
      )
      val results = toolResults(first)
      require(results.nonEmpty, "round 1 made no tool call")

      def streamedInputTokens(messages: Seq[BaseMessage]): Int =
        await(
          service
            .createChatToolCompletionStreamed(messages, Seq(weather), None, settings)
            .runToSeq
        ).collect { case ChatChunk.Usage(usage) => usage.prompt_tokens }.lastOption
          .getOrElse(0)

      first.reasoningMessage match {
        case None =>
          "round 1 answered without reasoning - nothing to carry"

        case Some(reasoning) =>
          val withReasoning = streamedInputTokens(
            Seq(question) ++ first.historyMessages ++ results
          )
          val without = streamedInputTokens(
            Seq(question, first.assistantToolMessage) ++ results
          )
          require(
            withReasoning > without,
            s"streamed round 2 read $withReasoning input tokens with the reasoning, $without without - it was not sent"
          )
          s"${describe(reasoning)}; streamed round 2 read $withReasoning input tokens with it, $without without"
      }
    }

    // round 1 as a typed stream, its reasoning built from the chunks, then round 2 with and
    // without it - on the same service (its stream remembered the reasoning it streamed)
    def carryFromStream(
      service: OpenAIChatCompletionService with OpenAIChatCompletionStreamedServiceExtra,
      settings: CreateChatCompletionSettings
    ): String = {
      val chunks = await(
        service
          .createChatToolCompletionStreamed(Seq(question), Seq(weather), None, settings)
          .runToSeq
      )
      val calls = chunks.collect {
        case ChatChunk.ToolCall(_, callId, name, arguments, false) =>
          callId -> FunctionCallSpec(name, arguments)
      }
      require(calls.nonEmpty, "streamed round 1 made no tool call")
      val text = chunks.collect { case ChatChunk.Text(t) => t }.mkString
      val assistant = AssistantToolMessage(Some(text).filter(_.nonEmpty), None, calls)
      val results = calls.map { case (id, call) => toolResult(id, call) }

      ReasoningMessage.fromChunks(chunks) match {
        case None =>
          "streamed round 1 answered without reasoning - nothing to carry"

        case Some(reasoning) =>
          val withReasoning = await(
            service.createChatToolCompletion(
              Seq(question, reasoning, assistant) ++ results,
              Seq(weather),
              None,
              settings
            )
          )
          val without = await(
            service.createChatToolCompletion(
              Seq(question, assistant) ++ results,
              Seq(weather),
              None,
              settings
            )
          )
          require(
            promptTokens(withReasoning) > promptTokens(without),
            s"round 2 read ${promptTokens(withReasoning)} input tokens with the streamed reasoning, ${promptTokens(without)} without - it was not sent"
          )
          s"${describe(reasoning)} from the chunks; round 2 read ${promptTokens(withReasoning)} input tokens with it, ${promptTokens(without)} without"
      }
    }

    // round 2 of one service's history on another service
    def failover(
      first: ChatToolCompletionResponse,
      to: OpenAIChatCompletionService,
      settings: CreateChatCompletionSettings
    ): String = {
      val second = await(
        to.createChatToolCompletion(
          Seq(question) ++ first.historyMessages ++ toolResults(first),
          Seq(weather),
          None,
          settings
        )
      )
      s"history with ${first.reasoningMessage.map(describe).getOrElse("no reasoning")} answered: " +
        second.assistantToolMessage.content.getOrElse("(tool calls)").take(100)
    }

    val high = Some(ReasoningEffort.high)
    // Gemini and Mistral think for minutes about the courier question
    val slow = Some(Timeouts(requestTimeout = Some(600000), readTimeout = Some(600000)))

    if (groups.contains("responses")) {
      val openAI = OpenAIServiceFactory()
      val openAIStreamed = OpenAIServiceFactory.withStreaming()
      val bedrock = OpenAIServiceFactory.forBedrock(
        region = "us-east-1",
        endpoint = BedrockEndpoint.Runtime,
        isOpenAIModel = true
      )
      val openAISolSettings =
        CreateChatCompletionSettings(Models.openai.gpt_6_1_sol, reasoning_effort = high)
      val bedrockSolSettings =
        CreateChatCompletionSettings(
          "us." + Models.bedrock.gpt_6_1_sol,
          reasoning_effort = high
        )

      var openAIFirst: Option[ChatToolCompletionResponse] = None
      var bedrockFirst: Option[ChatToolCompletionResponse] = None

      try {
        section("OpenAI gpt-5.4-mini") {
          val (first, message) = carry(
            openAI,
            CreateChatCompletionSettings(Models.openai.gpt_5_4_mini, reasoning_effort = high)
          )
          openAIFirst = Some(first)
          message
        }

        section("OpenAI gpt-6-luna") {
          carry(
            openAI,
            CreateChatCompletionSettings(Models.openai.gpt_6_luna, reasoning_effort = high)
          )._2
        }

        // GPT-6.1 Terra (2026-10-26): the Sol / Luna rules - a tool call with an effort goes
        // through the Responses API
        section("OpenAI gpt-6.1-terra") {
          carry(
            openAI,
            CreateChatCompletionSettings(Models.openai.gpt_6_1_terra, reasoning_effort = high)
          )._2
        }

        section("Bedrock us.openai.gpt-6.1-terra") {
          carry(
            bedrock,
            CreateChatCompletionSettings(
              "us." + Models.bedrock.gpt_6_1_terra,
              reasoning_effort = high
            )
          )._2
        }

        section("Bedrock us.openai.gpt-6.1-sol") {
          val (first, message) = carry(bedrock, bedrockSolSettings)
          bedrockFirst = Some(first)
          message
        }

        // the runtime host serves GPT-6 through an inference profile only - the bare
        // `openai.gpt-6.1-sol` is a 400 "on-demand throughput isn't supported" (live 2026-10-26)
        Seq(None, Some(ReasoningEffort.xhigh)).foreach { effort =>
          section(
            s"Bedrock global.openai.gpt-6.1-sol, effort ${effort.getOrElse("default")}"
          ) {
            val (first, message) = carry(
              bedrock,
              CreateChatCompletionSettings(
                "global." + Models.bedrock.gpt_6_1_sol,
                reasoning_effort = effort
              )
            )
            require(
              first.reasoningMessage.isDefined,
              s"round 1 brought no reasoning: $message"
            )
            message
          }
        }

        section("failover Bedrock -> OpenAI gpt-6.1-sol") {
          failover(
            bedrockFirst.getOrElse(sys.error("no Bedrock round 1")),
            openAI,
            openAISolSettings
          )
        }

        section("failover OpenAI -> Bedrock us.openai.gpt-6.1-sol") {
          failover(
            openAIFirst.getOrElse(sys.error("no OpenAI round 1")),
            bedrock,
            bedrockSolSettings
          )
        }

        section("OpenAI gpt-6-luna, merged streamed service: sync round 1, streamed round 2") {
          carryIntoStream(
            openAIStreamed,
            CreateChatCompletionSettings(Models.openai.gpt_6_luna, reasoning_effort = high)
          )
        }

        section("OpenAI gpt-6-luna, plain chat completion with summaries asked (no effort)") {
          val (response, tries) = summarized { () =>
            val response = await(
              openAI.createChatCompletion(
                Seq(puzzle),
                CreateChatCompletionSettings(Models.openai.gpt_6_luna)
                  .setResponsesReasoningSummary()
              )
            )
            // the chat completions API returns no reasoning for OpenAI's models
            require(
              response.reasoningMessage.isDefined,
              "no reasoning at all - not answered by the Responses API?"
            )
            (response, response.reasoningMessage)
          }
          val summary = response.reasoningMessage.flatMap(_.text).getOrElse("")
          s"${response.reasoningMessage.map(describe).getOrElse("")} ($tries): " +
            s"${summary.take(80).replace('\n', ' ')}...; answer: ${response.contentHead}"
        }

        // round 1's items hold summaries now - sent back with the encrypted reasoning
        Seq(
          "OpenAI gpt-6-luna" -> (
            openAI,
            CreateChatCompletionSettings(Models.openai.gpt_6_luna)
          ),
          "Bedrock us.openai.gpt-6.1-sol" -> (
            bedrock,
            CreateChatCompletionSettings("us." + Models.bedrock.gpt_6_1_sol)
          )
        ).foreach { case (name, (service, settings)) =>
          section(s"$name, summaries asked (no effort), carried") {
            val ((_, message), tries) = summarized { () =>
              val (first, message) = carry(service, settings.setResponsesReasoningSummary())
              ((first, message), first.reasoningMessage)
            }
            s"$message ($tries)"
          }
        }
      } finally {
        openAI.close()
        openAIStreamed.close()
        bedrock.close()
      }
    }

    if (groups.contains("responses-stream")) {
      val openAIStreamed = OpenAIServiceFactory.withStreaming()
      try {
        section(
          "OpenAI gpt-6-luna, merged streamed service: streamed round 1, reasoning from its chunks"
        ) {
          carryFromStream(
            openAIStreamed,
            CreateChatCompletionSettings(Models.openai.gpt_6_luna, reasoning_effort = high)
          )
        }
      } finally {
        openAIStreamed.close()
      }
    }

    if (groups.contains("anthropic")) {
      val anthropic = AnthropicServiceFactory.asOpenAI()
      try {
        Seq(
          Models.anthropic.claude_haiku_5_5,
          Models.anthropic.claude_sonnet_5_6,
          Models.anthropic.claude_opus_5_6
        ).foreach { model =>
          val settings = CreateChatCompletionSettings(model, reasoning_effort = high)
          section(s"Anthropic $model") {
            carry(anthropic, settings)._2
          }
          section(s"Anthropic $model, streamed round 1") {
            carryFromStream(anthropic, settings)
          }
          // the 5.x models refuse a forced tool choice, so round 1 gets it as an instruction in
          // the system prompt - which round 2 does not send: the thinking carried from round 1
          // would fail Anthropic's prefix check (a 400 on the 5.6 models), so it is left out
          section(s"Anthropic $model, a forced tool in round 1, auto in round 2") {
            val first = await(
              anthropic.createChatToolCompletion(
                Seq(question),
                Seq(weather),
                Some(weather.name),
                settings
              )
            )
            val results = toolResults(first)
            require(results.nonEmpty, "round 1 made no tool call")
            val second = await(
              anthropic.createChatToolCompletion(
                Seq(question) ++ first.historyMessages ++ results,
                Seq(weather),
                None,
                settings
              )
            )
            s"round 1 ${first.reasoningMessage.map(describe).getOrElse("without reasoning")}; " +
              s"round 2 answered: ${second.assistantToolMessage.content.getOrElse("(tool calls)").take(80)}"
          }
        }
      } finally {
        anthropic.close()
      }
    }

    if (groups.contains("gemini")) {
      val gemini = GeminiServiceFactory.asOpenAI(timeouts = slow)
      try {
        // no reasoning effort: the models think by default, the flag alone asks for thoughts
        Seq(Models.google.gemini_3_5_flash_lite, Models.google.gemini_3_8_flash).foreach {
          model =>
            section(s"Gemini $model") {
              carry(
                gemini,
                CreateChatCompletionSettings(model).setGeminiIncludeThoughts()
              )._2
            }
        }
        // without a reasoning effort the typed stream asks for thoughts only when told to
        section(s"Gemini ${Models.google.gemini_3_8_flash}, streamed round 1") {
          carryFromStream(
            gemini,
            CreateChatCompletionSettings(Models.google.gemini_3_8_flash)
              .setGeminiIncludeThoughts()
          )
        }
      } finally {
        gemini.close()
      }
    }

    if (groups.contains("vertex")) {
      val vertex = VertexAIServiceFactory.asOpenAI()
      try {
        section("Vertex AI gemini-2.5-flash") {
          carry(
            vertex,
            CreateChatCompletionSettings(Models.google.graveyard.gemini_2_5_flash)
              .setVertexAIIncludeThoughts()
          )._2
        }
        section("Vertex AI gemini-2.5-flash, streamed round 1") {
          carryFromStream(
            vertex,
            CreateChatCompletionSettings(Models.google.graveyard.gemini_2_5_flash)
              .setVertexAIIncludeThoughts()
          )
        }
      } finally {
        vertex.close()
      }
    }

    if (groups.contains("chat")) {
      def chatSection(
        name: String,
        provider: io.cequence.openaiscala.domain.ProviderSettings,
        settings: CreateChatCompletionSettings
      ): Unit = {
        val service = OpenAIChatCompletionServiceFactory(
          provider,
          sys.env(provider.apiKeyEnvVariable),
          slow
        )
        try section(name)(carry(service, settings)._2)
        finally service.close()
      }

      chatSection(
        "DeepSeek deepseek-reasoner",
        ChatProviderSettings.deepseek,
        CreateChatCompletionSettings("deepseek-reasoner")
      )
      chatSection(
        "Fireworks gpt-oss-120b",
        ChatProviderSettings.fireworks,
        CreateChatCompletionSettings("accounts/fireworks/models/gpt-oss-120b")
      )
      chatSection(
        "Mistral mistral-medium-latest",
        ChatProviderSettings.mistral,
        CreateChatCompletionSettings("mistral-medium-latest", reasoning_effort = high)
      )
      chatSection(
        "MiniMax MiniMax-M3.1-Flash",
        ChatProviderSettings.minimax,
        CreateChatCompletionSettings(Models.minimax.minimax_m3_1_flash)
      )
      chatSection(
        "MiniMax MiniMax-M3",
        ChatProviderSettings.minimax,
        CreateChatCompletionSettings(Models.minimax.minimax_m3)
      )
    }

    val passed = failures == 0
    val summary =
      if (passed)
        "ALL PASSED"
      else
        s"$failures FAILED"
    println(s"\n$summary")
    System.exit(
      if (passed)
        0
      else
        1
    )
  }
}
