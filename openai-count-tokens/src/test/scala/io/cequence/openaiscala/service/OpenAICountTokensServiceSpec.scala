package io.cequence.openaiscala.service

import io.cequence.openaiscala.domain.Models

import io.cequence.openaiscala.domain.{
  AssistantMessage,
  BaseMessage,
  JsonSchema,
  ReasoningBlock,
  ReasoningMessage,
  SystemMessage,
  UserMessage
}
import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettings
import com.typesafe.config.{Config, ConfigFactory}
import io.cequence.openaiscala.domain.AssistantTool.FunctionTool
import org.scalatestplus.mockito.MockitoSugar
import org.scalatest.concurrent.ScalaFutures
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpecLike

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.duration.DurationInt

class OpenAICountTokensServiceSpec
    extends AnyWordSpecLike
    with Matchers
    with MockitoSugar
    with ScalaFutures {

  protected implicit val patience: PatienceConfig = PatienceConfig(timeout = 10.seconds)

  trait TestCase extends OpenAICountTokensHelper {
    protected lazy val config: Config = ConfigFactory.load()
    private val verbose = false
    private lazy val validateWithChatGPT = config.getBoolean("validateWithChatGPT")
    protected lazy val openAIServiceExternal: OpenAIService = OpenAIServiceFactory(config)

    private def print(
      expectedTokens: Int,
      countedTokens: Int,
      tokensFromOpenAI: Option[Int]
    ): Unit = {
      if (verbose) {
        if (tokensFromOpenAI.isDefined) {
          println(
            "Test tokens counted: " + countedTokens + " tokens from OpenAI: " + tokensFromOpenAI + " expected: " + expectedTokens
          )
        } else {
          println(
            "Test tokens counted: " + countedTokens + " expected: " + expectedTokens
          )
        }
      } else ()
    }

    protected def checkTokensForMessageCall(
      messages: Seq[BaseMessage],
      expectedModelTokenCounts: (String, Int)*
    ): Unit = {
      expectedModelTokenCounts.foreach { case (model, expectedTokens) =>
        checkTokensForMessageCall(messages, expectedTokens, model)
      }
    }

    protected def checkTokensForMessageCall(
      messages: Seq[BaseMessage],
      expectedTokens: Int,
      model: String
    ): Unit = {
      val countedTokens = countMessageTokens(model, messages)

      if (validateWithChatGPT) {
        val tokensFromOpenAI = openAIServiceExternal
          .createChatCompletion(
            messages,
            CreateChatCompletionSettings(
              model = model,
              temperature = Some(0.0),
              max_tokens = Some(1)
            )
          )
          .futureValue
          .usage
          .get
          .prompt_tokens

        print(expectedTokens, countedTokens, Some(tokensFromOpenAI))
        tokensFromOpenAI shouldEqual expectedTokens
      } else {
        print(expectedTokens, countedTokens, None)
        countedTokens shouldEqual expectedTokens
      }
      ()
    }

    protected def checkTokensForFunctionCall(
      functions: Seq[FunctionTool],
      messages: Seq[BaseMessage],
      expectedTokens: Int,
      responseFunctionName: Option[String] = None,
      model: String = Models.openai.graveyard.gpt_3_5_turbo
    ): Unit = {
      val countedTokens = countFunMessageTokens(
        model,
        messages = messages,
        functions = functions,
        responseFunctionName = responseFunctionName
      )

      if (validateWithChatGPT) {
        val tokensFromOpenAI = openAIServiceExternal
          .createChatFunCompletion(
            messages = messages,
            functions = functions,
            settings = CreateChatCompletionSettings(
              model = model,
              temperature = Some(0.0),
              max_tokens = Some(1)
            ),
            responseFunctionName = responseFunctionName
          )
          .futureValue
          .usage
          .get
          .prompt_tokens
        print(expectedTokens, countedTokens, Some(tokensFromOpenAI))
        tokensFromOpenAI shouldEqual expectedTokens
      } else {
        print(expectedTokens, countedTokens, None)
      }
      countedTokens shouldEqual expectedTokens
      ()
    }
  }

  "message call token count calculation" should {
    val systemMessage = SystemMessage(
      "You are a helpful consultant assisting with the translation of corporate jargon into plain English."
    )

    // TODO: add gpt-4-turbo-2024-04-09, gpt-4-0125-preview, gpt-4-1106-preview
    "count tokens for a system message" in new TestCase {
      checkTokensForMessageCall(
        chat(systemMessage),
        Models.openai.graveyard.gpt_4_turbo_2024_04_09 -> 24,
        Models.openai.graveyard.gpt_4_1106_preview -> 24,
        Models.openai.graveyard.gpt_4_0613 -> 24,
        Models.openai.graveyard.gpt_4_0125_preview -> 24,
        Models.openai.graveyard.gpt_4 -> 24,
        Models.openai.graveyard.gpt_3_5_turbo -> 24,
        Models.openai.graveyard.gpt_3_5_turbo_0301 -> 25,
        Models.openai.graveyard.gpt_3_5_turbo_0613 -> 24
      )
    }

    "count tokens for a named system message" in new TestCase {
      checkTokensForMessageCall(
        chat(systemMessage.withName("James")),
        Models.openai.graveyard.gpt_4_turbo_2024_04_09 -> 26,
        Models.openai.graveyard.gpt_4_1106_preview -> 26,
        Models.openai.graveyard.gpt_4_0613 -> 26,
        Models.openai.graveyard.gpt_4_0125_preview -> 26,
        Models.openai.graveyard.gpt_4 -> 26,
        Models.openai.graveyard.gpt_3_5_turbo -> 26,
        Models.openai.graveyard.gpt_3_5_turbo_0301 -> 25,
        Models.openai.graveyard.gpt_3_5_turbo_0613 -> 26
      )
    }

    val userMessage = UserMessage(
      "Let's circle back and synergize our core competencies to leverage our bandwidth for a paradigm shift in our market-driven deliverables."
    )

    "count tokens for a user message" in new TestCase {
      checkTokensForMessageCall(
        chat(userMessage),
        Models.openai.graveyard.gpt_4_turbo_2024_04_09 -> 33,
        Models.openai.graveyard.gpt_4_1106_preview -> 33,
        Models.openai.graveyard.gpt_4_0613 -> 33,
        Models.openai.graveyard.gpt_4_0125_preview -> 33,
        Models.openai.graveyard.gpt_4 -> 33,
        Models.openai.graveyard.gpt_3_5_turbo -> 33,
        Models.openai.graveyard.gpt_3_5_turbo_0301 -> 34,
        Models.openai.graveyard.gpt_3_5_turbo_0613 -> 33
      )
    }

    "count tokens for a user message with name" in new TestCase {
      checkTokensForMessageCall(
        chat(userMessage.withName("Alice")),
        Models.openai.graveyard.gpt_4_turbo_2024_04_09 -> 35,
        Models.openai.graveyard.gpt_4_1106_preview -> 35,
        Models.openai.graveyard.gpt_4_0613 -> 35,
        Models.openai.graveyard.gpt_4_0125_preview -> 35,
        Models.openai.graveyard.gpt_4 -> 35,
        Models.openai.graveyard.gpt_3_5_turbo -> 35,
        Models.openai.graveyard.gpt_3_5_turbo_0301 -> 34,
        Models.openai.graveyard.gpt_3_5_turbo_0613 -> 35
      )
    }

    val assistantMessage = AssistantMessage(
      "Let's go back and use what we're good at to make the most of what we have. This way, we can really change how we make things that people want to buy."
    )

    "count tokens for an assistant message" in new TestCase {
      checkTokensForMessageCall(
        chat(assistantMessage),
        Models.openai.graveyard.gpt_4_turbo_2024_04_09 -> 44,
        Models.openai.graveyard.gpt_4_1106_preview -> 44,
        Models.openai.graveyard.gpt_4_0613 -> 44,
        Models.openai.graveyard.gpt_4_0125_preview -> 44,
        Models.openai.graveyard.gpt_4 -> 44,
        Models.openai.graveyard.gpt_3_5_turbo -> 44,
        Models.openai.graveyard.gpt_3_5_turbo_0301 -> 45,
        Models.openai.graveyard.gpt_3_5_turbo_0613 -> 44
      )
    }

    "count tokens for an assistant message with name" in new TestCase {
      checkTokensForMessageCall(
        chat(assistantMessage.withName("Bob")),
        Models.openai.graveyard.gpt_4_turbo_2024_04_09 -> 46,
        Models.openai.graveyard.gpt_4_1106_preview -> 46,
        Models.openai.graveyard.gpt_4_0613 -> 46,
        Models.openai.graveyard.gpt_4_0125_preview -> 46,
        Models.openai.graveyard.gpt_4 -> 46,
        Models.openai.graveyard.gpt_3_5_turbo -> 46,
        Models.openai.graveyard.gpt_3_5_turbo_0301 -> 45,
        Models.openai.graveyard.gpt_3_5_turbo_0613 -> 46
      )
    }

    "count tokens of a chat with two messages" in new TestCase {
      checkTokensForMessageCall(
        chat(systemMessage, userMessage),
        Models.openai.graveyard.gpt_4_turbo_2024_04_09 -> 54,
        Models.openai.graveyard.gpt_4_1106_preview -> 54,
        Models.openai.graveyard.gpt_4_0613 -> 54,
        Models.openai.graveyard.gpt_4_0125_preview -> 54,
        Models.openai.graveyard.gpt_4 -> 54,
        Models.openai.graveyard.gpt_3_5_turbo -> 54,
        Models.openai.graveyard.gpt_3_5_turbo_0301 -> 56,
        Models.openai.graveyard.gpt_3_5_turbo_0613 -> 54
      )
    }

    "count tokens of a chat with two messages with names" in new TestCase {
      checkTokensForMessageCall(
        chat(systemMessage.withName("James"), userMessage.withName("Alice")),
        Models.openai.graveyard.gpt_4_turbo_2024_04_09 -> 58,
        Models.openai.graveyard.gpt_4_1106_preview -> 58,
        Models.openai.graveyard.gpt_4_0613 -> 58,
        Models.openai.graveyard.gpt_4_0125_preview -> 58,
        Models.openai.graveyard.gpt_4 -> 58,
        Models.openai.graveyard.gpt_3_5_turbo -> 58,
        Models.openai.graveyard.gpt_3_5_turbo_0301 -> 56,
        Models.openai.graveyard.gpt_3_5_turbo_0613 -> 58
      )
    }

    // test case taken from: https://github.com/openai/openai-cookbook/blob/main/examples/How_to_count_tokens_with_tiktoken.ipynb
    val openAICookbookTestCaseMessages: Seq[BaseMessage] = chat(
      SystemMessage(
        "You are a helpful, pattern-following assistant that translates corporate jargon into plain English.",
        None
      ),
      SystemMessage("New synergies will help drive top-line growth.").withName("example_user"),
      SystemMessage("Things working well together will increase revenue.")
        .withName("example_assistant"),
      SystemMessage(
        "Let's circle back when we have more bandwidth to touch base on opportunities for increased leverage."
      ).withName("example_user"),
      SystemMessage("Let's talk later when we're less busy about how to do better.")
        .withName("example_assistant"),
      UserMessage(
        "This late pivot means we don't have time to boil the ocean for the client deliverable."
      )
    )

    "count tokens of a chat with multiple messages" in new TestCase {
      checkTokensForMessageCall(
        openAICookbookTestCaseMessages,
        Models.openai.graveyard.gpt_4_turbo_2024_04_09 -> 129,
        Models.openai.graveyard.gpt_4_1106_preview -> 129,
        Models.openai.graveyard.gpt_4_0613 -> 129,
        Models.openai.graveyard.gpt_4_0125_preview -> 129,
        Models.openai.graveyard.gpt_4 -> 129,
        Models.openai.graveyard.gpt_3_5_turbo -> 129,
        Models.openai.graveyard.gpt_3_5_turbo_0301 -> 127,
        Models.openai.graveyard.gpt_3_5_turbo_0613 -> 129
      )
    }

  }

  val weatherFunction = FunctionTool(
    name = "getWeather",
    parameters = JsonSchema.Object(
      properties = Seq(
        "location" -> JsonSchema.String(
          description = Some("The city to get the weather for")
        ),
        "unit" -> JsonSchema.String(
          `enum` = Seq("celsius", "fahrenheit")
        )
      )
    )
  )

  "countFunMessageTokens" should {
    "count tokens for a chat with function - enum" in new TestCase {
      // FIXME: What will be the weather like in Rome tomorrow? -> 68 tokens, however fails with 400:
      // Could not finish the message because max_tokens was reached. Please try again with higher max_tokens.
      checkTokensForFunctionCall(Seq(weatherFunction), chat(UserMessage("Hello")), 59)
    }

    "count tokens for a chat with function - nested description" in new TestCase {
      private val function1 = FunctionTool(
        name = "function",
        description = Some("description"),
        parameters = JsonSchema.Object(
          properties = Seq(
            "quality" -> JsonSchema.Object(
              properties = Seq(
                "pros" -> JsonSchema.Array(
                  items = JsonSchema.String(),
                  description = Some("Write 3 points why this text is well written")
                )
              )
            )
          )
        )
      )

      val messages: Seq[BaseMessage] = Seq(UserMessage("hello"))

      checkTokensForFunctionCall(Seq(function1), messages, expectedTokens = 46)
    }

    "count tokens for a chat with function - required field" in new TestCase {
      private val function1 = FunctionTool(
        name = "function",
        description = Some("description"),
        parameters = JsonSchema.Object(
          properties = Seq(
            "title" -> JsonSchema.String(description = Some("Write something"))
          ),
          required = Seq("title")
        )
      )
      val messages: Seq[BaseMessage] = Seq(UserMessage("text1\ntext2\ntext3\n"))

      checkTokensForFunctionCall(Seq(function1), messages, expectedTokens = 53)
    }

    "count tokens for a chat with function - nested description, enums" in new TestCase {
      private val function1 = FunctionTool(
        name = "function",
        description = Some("description1"),
        parameters = JsonSchema.Object(
          properties = Seq(
            "mainField" -> JsonSchema.String(description = Some("description3")),
            "field number one" -> JsonSchema.Object(
              properties = Seq(
                "yesNoField" -> JsonSchema.String(
                  description = Some("description5"),
                  `enum` = Seq("Yes", "No")
                ),
                "howIsInteresting" -> JsonSchema.String(
                  description = Some("description6")
                ),
                "scoreInteresting" -> JsonSchema.Number(
                  description = Some("description7")
                ),
                "isInteresting" -> JsonSchema.String(
                  description = Some("description8"),
                  `enum` = Seq("Yes", "No")
                )
              ),
              description = Some("description4")
            )
          )
        )
      )
      val messages: Seq[BaseMessage] = Seq(UserMessage("hello"))

      checkTokensForFunctionCall(Seq(function1), messages, expectedTokens = 93)
    }

    "count tokens for a chat with function - two fields in object" in new TestCase {
      private val function1 = FunctionTool(
        name = "get_recipe",
        parameters = JsonSchema.Object(
          properties = Seq(
            "ingredients" -> JsonSchema.Array(
              items = JsonSchema.Object(
                properties = Seq(
                  "name" -> JsonSchema.String(),
                  "unit" -> JsonSchema.String(
                    `enum` = Seq("grams", "ml", "cups", "pieces", "teaspoons")
                  ),
                  "amount" -> JsonSchema.Number()
                ),
                required = Seq("name", "unit", "amount")
              )
            ),
            "instructions" -> JsonSchema.Array(
              items = JsonSchema.String(),
              description = Some("Steps to prepare the recipe (no numbering)")
            ),
            "time_to_cook" -> JsonSchema.Number(
              description = Some("Total time to prepare the recipe in minutes")
            )
          ),
          required = Seq("ingredients", "instructions", "time_to_cook")
        )
      )
      val messages: Seq[BaseMessage] = Seq(UserMessage("hello"))

      checkTokensForFunctionCall(Seq(function1), messages, expectedTokens = 106)
    }

    "count tokens for a chat with function - many messages" in new TestCase {
      private val function1 = FunctionTool(
        name = "do_stuff",
        parameters = JsonSchema.Object(Nil)
      )
      val messages: Seq[BaseMessage] = Seq(
        SystemMessage("Hello:"),
        SystemMessage("Hello"),
        UserMessage("Hi there")
      )

      checkTokensForFunctionCall(Seq(function1), messages, expectedTokens = 40)
    }

    "count tokens for a chat with function - empty properties in object" in new TestCase {
      private val function1 = FunctionTool(
        name = "do_stuff",
        parameters = JsonSchema.Object(Nil)
      )
      val messages: Seq[BaseMessage] =
        Seq(
          SystemMessage("Hello:"),
          UserMessage("Hi there")
        )
      checkTokensForFunctionCall(Seq(function1), messages, expectedTokens = 35)
    }

    "count tokens for a chat with function - gpt4 model" in new TestCase {
      private val function1 = FunctionTool(
        name = "function",
        description = Some("description"),
        parameters = JsonSchema.Object(
          properties = Seq(
            "quality" -> JsonSchema.Object(
              properties = Seq(
                "pros" -> JsonSchema.Array(
                  items = JsonSchema.String()
                )
              )
            )
          )
        )
      )
      val messages: Seq[BaseMessage] = Seq(UserMessage("hello"))

      checkTokensForFunctionCall(
        Seq(function1),
        messages,
        expectedTokens = 46,
        model = Models.openai.graveyard.gpt_4
      )
    }

    "count tokens for a chat with function - responseFunctionName is set to Some" in new TestCase {
      private val function1 = FunctionTool(
        name = "function",
        description = Some("description"),
        parameters = JsonSchema.Object(
          properties = Seq(
            "quality" -> JsonSchema.Object(
              properties = Seq(
                "pros" -> JsonSchema.Array(
                  items = JsonSchema.String()
                )
              )
            )
          )
        )
      )

      val messages: Seq[BaseMessage] = Seq(UserMessage("hello"))

      private val model = Models.openai.graveyard.gpt_3_5_turbo
      private val responseFunctionName = Some("function")
      checkTokensForFunctionCall(
        Seq(function1),
        messages,
        expectedTokens = 51,
        responseFunctionName = responseFunctionName,
        model = model
      )
    }

    "count tokens for a chat with function - array with enum" in new TestCase {
      private val function1 = FunctionTool(
        name = "function",
        description = Some("description"),
        parameters = JsonSchema.Object(
          properties = Seq(
            "quality" -> JsonSchema.Object(
              properties = Seq(
                "pros" -> JsonSchema.Array(
                  items = JsonSchema.String(
                    `enum` = Seq(
                      "Basketball",
                      "Football",
                      "Golf",
                      "F1",
                      "Baseball",
                      "Soccer"
                    )
                  ),
                  description = Some("Select few connected categories")
                )
              )
            )
          )
        )
      )

      val messages: Seq[BaseMessage] = Seq(UserMessage("hello"))

      private val model = Models.openai.graveyard.gpt_3_5_turbo
      private val responseFunctionName = Some("function")
      checkTokensForFunctionCall(
        Seq(function1),
        messages,
        expectedTokens = 78,
        responseFunctionName = responseFunctionName,
        model = model
      )
    }
  }

  "a ReasoningMessage" should {
    val reasoning = ReasoningMessage(
      Seq(ReasoningBlock(id = Some("rs_1"), encrypted = Some("enc")))
    )

    "count no tokens in a message call - not even the per-message overhead" in new TestCase {
      val messages = chat(UserMessage("Hello"), AssistantMessage("Hi there!"))

      for (
        model <- Seq(
          Models.openai.gpt_4o,
          Models.openai.graveyard.gpt_4_0613,
          Models.openai.graveyard.gpt_3_5_turbo_0301
        )
      ) {
        withClue(model) {
          val expected = countMessageTokens(model, messages)
          expected should be > 3

          countMessageTokens(model, messages :+ reasoning) shouldBe expected
          countMessageTokens(model, reasoning +: messages) shouldBe expected
          // only the priming of the reply is left
          countMessageTokens(model, Seq(reasoning)) shouldBe countMessageTokens(model, Nil)
          countMessageTokens(model, reasoning) shouldBe 0
        }
      }
    }

    "count no tokens in a function call count" in new TestCase {
      val messages = chat(SystemMessage("Be brief."), UserMessage("Hello"))
      val functions = Seq(weatherFunction)
      val model = Models.openai.graveyard.gpt_3_5_turbo

      countFunMessageTokens(model, messages :+ reasoning, functions, None) shouldBe
        countFunMessageTokens(model, messages, functions, None)
    }
  }

  private def chat(messages: BaseMessage*): Seq[BaseMessage] = Seq(messages: _*)
}
