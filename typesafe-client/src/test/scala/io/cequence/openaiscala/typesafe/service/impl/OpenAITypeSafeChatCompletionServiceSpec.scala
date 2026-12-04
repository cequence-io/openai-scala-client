package io.cequence.openaiscala.typesafe.service.impl

import io.cequence.openaiscala._
import io.cequence.openaiscala.domain._
import io.cequence.openaiscala.domain.settings.{
  ChatCompletionResponseFormatType,
  CreateChatCompletionSettings,
  JsonSchemaDef,
  ReasoningEffort,
  ServiceTier,
  Verbosity
}
import io.cequence.openaiscala.typesafe.domain._
import io.cequence.openaiscala.typesafe.domain.settings.CreateChatCompletionSettingsOps
import io.cequence.openaiscala.typesafe.domain.settings.CreateChatCompletionSettingsOps._
import io.cequence.openaiscala.typesafe.service._
import io.cequence.wsclient.concurrent.AsyncScheduler
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.libs.json._

import scala.concurrent.duration._
import scala.concurrent.{Await, ExecutionContext, Future}

class OpenAITypeSafeChatCompletionServiceSpec extends AnyWordSpec with Matchers {

  private implicit val ec: ExecutionContext = ExecutionContext.global

  /** Records the request and answers from a canned map. */
  private class Stub(answers: Map[String, Answer]) extends RecordingTypeSafeService(answers)

  private val schema = JsonSchemaDef(
    name = "triage",
    strict = true,
    structure = Left(
      JsonSchema.Object(
        properties = Seq(
          "department" -> JsonSchema.String(`enum` = Seq("billing", "technical")),
          "is_urgent" -> JsonSchema.Boolean(Some("Conveys urgency"))
        ),
        required = Seq("department", "is_urgent")
      )
    )
  )

  private val answers: Map[String, Answer] = Map(
    "department" -> ChoiceAnswer("billing", 0.5, Map("billing" -> 0.7, "technical" -> 0.3)),
    "is_urgent" -> NoulAnswer(0.6)
  )

  private val jsonSchemaSettings = CreateChatCompletionSettings(
    model = "jev-preview",
    response_format_type = Some(ChatCompletionResponseFormatType.json_schema),
    jsonSchema = Some(schema)
  )

  private def await[T](f: Future[T]): T = Await.result(f, 5.seconds)

  private def failure(f: Future[_]): Throwable = await(f.failed)

  "createChatCompletion" should {

    "answer a json_schema request with a document of the schema" in {
      val stub = new Stub(answers)
      val service = TypeSafeServiceFactory.asOpenAI(stub)

      val response = await(
        service
          .createChatCompletion(Seq(UserMessage("I was charged twice!")), jsonSchemaSettings)
      )

      Json.parse(response.contentHead) shouldBe
        Json.obj("department" -> "billing", "is_urgent" -> true)
      response.model shouldBe "jev-1.13.0"
      response.id shouldBe "req-1"
      response.choices.head.finish_reason shouldBe Some("stop")
      response.usage.map(u => (u.prompt_tokens, u.completion_tokens, u.total_tokens)) shouldBe
        Some((300, Some(40), 340))
      response.originalResponse.collect { case r: SystemOneResponse => r.requestId } shouldBe
        Some(Some("req-1"))

      // a single user message is sent as plain text, the schema as questions, the model as is
      stub.lastState shouldBe Some(JsString("I was charged twice!"))
      stub.lastQuestions shouldBe Map(
        "department" -> ChoiceQuestion.ofLabels("Department", "billing", "technical"),
        "is_urgent" -> NoulQuestion("Conveys urgency")
      )
      stub.lastModel shouldBe Some("jev-preview")
    }

    "serve the JSON helper's JSON-object fallback for a model it does not list" in {
      import io.cequence.openaiscala.service.OpenAIChatCompletionExtra._

      implicit val scheduler: AsyncScheduler = AsyncScheduler.default

      val stub = new Stub(answers)
      val service = TypeSafeServiceFactory.asOpenAI(stub)

      // no openai-scala-client.conf on this classpath - no model is listed as json_schema-capable,
      // so the schema rides in the prompt
      val json =
        await(
          service.createChatCompletionWithJSON[JsValue](
            Seq(UserMessage("I was charged twice!")),
            jsonSchemaSettings.copy(model = "jev-1.14.0", response_format_type = None)
          )
        )

      json shouldBe Json.obj("department" -> "billing", "is_urgent" -> true)
      // the schema is read back from the prompt and kept out of the state
      stub.lastState shouldBe Some(JsString("I was charged twice!"))
      stub.lastQuestions.keySet shouldBe Set("department", "is_urgent")
      stub.lastModel shouldBe Some("jev-1.14.0")
    }

    "resolve a schema as written in the JSON-object fallback, as in json_schema mode" in {
      import io.cequence.openaiscala.service.OpenAIChatCompletionExtra._

      implicit val scheduler: AsyncScheduler = AsyncScheduler.default

      // a Pydantic-style schema: the department an enum behind a $ref into $defs
      val raw = JsonSchemaDef(
        name = "triage",
        strict = true,
        structure = Left(
          JsonSchema.Raw(
            Json.obj(
              "type" -> "object",
              "properties" -> Json.obj(
                "department" -> Json.obj("$ref" -> "#/$defs/Department"),
                "is_urgent" -> Json
                  .obj("type" -> "boolean", "description" -> "Conveys urgency")
              ),
              "required" -> Json.arr("department", "is_urgent"),
              "$defs" -> Json.obj(
                "Department" -> Json.obj(
                  "type" -> "string",
                  "enum" -> Json.arr("billing", "technical")
                )
              )
            )
          )
        )
      )

      val stub = new Stub(answers)
      val service = TypeSafeServiceFactory.asOpenAI(stub)

      // an unlisted model: the schema rides in the prompt, refs and all
      val json =
        await(
          service.createChatCompletionWithJSON[JsValue](
            Seq(UserMessage("I was charged twice!")),
            jsonSchemaSettings.copy(
              model = "pplx-decider-v1.2",
              response_format_type = None,
              jsonSchema = Some(raw)
            )
          )
        )

      json shouldBe Json.obj("department" -> "billing", "is_urgent" -> true)
      stub.lastQuestions("department") shouldBe
        ChoiceQuestion.ofLabels("Department", "billing", "technical")
    }

    "read a schema as written without types in the JSON-object fallback, as in json_schema mode" in {
      import io.cequence.openaiscala.service.OpenAIChatCompletionExtra._

      implicit val scheduler: AsyncScheduler = AsyncScheduler.default

      // an enum without a type - no $ref, no oneOf, no const
      val raw = JsonSchemaDef(
        name = "triage",
        strict = false,
        structure = Left(
          JsonSchema.Raw(
            Json.obj(
              "type" -> "object",
              "properties" -> Json.obj(
                "department" -> Json.obj("enum" -> Json.arr("billing", "technical")),
                "is_urgent" -> Json
                  .obj("type" -> "boolean", "description" -> "Conveys urgency")
              ),
              "required" -> Json.arr("department", "is_urgent")
            )
          )
        )
      )

      val stub = new Stub(answers)
      val json = await(
        TypeSafeServiceFactory
          .asOpenAI(stub)
          .createChatCompletionWithJSON[JsValue](
            Seq(UserMessage("I was charged twice!")),
            jsonSchemaSettings.copy(
              model = "pplx-decider-v1.2",
              response_format_type = None,
              jsonSchema = Some(raw)
            )
          )
      )

      json shouldBe Json.obj("department" -> "billing", "is_urgent" -> true)
    }

    "fill confidence fields from the answers instead of asking for them" in {
      val stub = new Stub(answers)
      val withConfidences = jsonSchemaSettings.copy(
        jsonSchema = Some(
          schema.copy(structure =
            Left(
              JsonSchema.Object(
                properties = Seq(
                  "department" -> JsonSchema.String(`enum` = Seq("billing", "technical")),
                  "department_confidence" -> JsonSchema.Number(),
                  "is_urgent" -> JsonSchema.Boolean(Some("Conveys urgency")),
                  "is_urgentConfidence" -> JsonSchema.Number()
                ),
                required = Seq(
                  "department",
                  "department_confidence",
                  "is_urgent",
                  "is_urgentConfidence"
                )
              )
            )
          )
        )
      )

      val response = await(
        TypeSafeServiceFactory
          .asOpenAI(stub)
          .createChatCompletion(Seq(UserMessage("I was charged twice!")), withConfidences)
      )

      stub.lastQuestions.keySet shouldBe Set("department", "is_urgent")
      Json.parse(response.contentHead) shouldBe Json.obj(
        "department" -> "billing",
        "department_confidence" -> 0.5,
        "is_urgent" -> true,
        "is_urgentConfidence" -> 0.6
      )
    }

    "put system messages under `instructions` and a lone user message under `message`" in {
      val stub = new Stub(answers)
      await(
        TypeSafeServiceFactory
          .asOpenAI(stub)
          .createChatCompletion(
            Seq(
              SystemMessage("You triage support tickets."),
              DeveloperMessage("Route Stripe issues to sales."),
              UserMessage("My Stripe webhook is failing.")
            ),
            jsonSchemaSettings
          )
      )

      stub.lastState shouldBe Some(
        Json.obj(
          "instructions" -> "You triage support tickets.\n\nRoute Stripe issues to sales.",
          "message" -> "My Stripe webhook is failing."
        )
      )
    }

    "embed a JSON user message as JSON, alone or under instructions" in {
      val payload = Json.obj("subject" -> "Stripe payout", "order_id" -> "A-104")
      val stub = new Stub(answers)
      val service = TypeSafeServiceFactory.asOpenAI(stub)

      await(
        service
          .createChatCompletion(Seq(UserMessage(Json.stringify(payload))), jsonSchemaSettings)
      )
      stub.lastState shouldBe Some(payload)

      await(
        service.createChatCompletion(
          Seq(
            SystemMessage("Triage."),
            UserMessage(" " + Json.prettyPrint(Json.arr(1, 2)) + "\n")
          ),
          jsonSchemaSettings
        )
      )
      stub.lastState shouldBe Some(
        Json.obj("instructions" -> "Triage.", "message" -> Json.arr(1, 2))
      )

      // not an object or array -> stays text, even when it parses as JSON
      await(service.createChatCompletion(Seq(UserMessage("42")), jsonSchemaSettings))
      stub.lastState shouldBe Some(JsString("42"))
      await(service.createChatCompletion(Seq(UserMessage("{not json")), jsonSchemaSettings))
      stub.lastState shouldBe Some(JsString("{not json"))
    }

    "send several turns as a conversation" in {
      val stub = new Stub(answers)
      await(
        TypeSafeServiceFactory
          .asOpenAI(stub)
          .createChatCompletion(
            Seq(
              SystemMessage("You triage support tickets."),
              UserMessage("Hi"),
              AssistantMessage("Hello, how can I help?"),
              UserSeqMessage(Seq(TextContent("I was charged"), TextContent("twice")))
            ),
            jsonSchemaSettings
          )
      )

      stub.lastState shouldBe Some(
        Json.obj(
          "instructions" -> "You triage support tickets.",
          "conversation" -> Json.arr(
            Json.obj("role" -> "user", "content" -> "Hi"),
            Json.obj("role" -> "assistant", "content" -> "Hello, how can I help?"),
            Json.obj("role" -> "user", "content" -> "I was charged\ntwice")
          )
        )
      )

      // no instructions -> no field
      await(
        TypeSafeServiceFactory
          .asOpenAI(stub)
          .createChatCompletion(Seq(UserMessage("a"), UserMessage("b")), jsonSchemaSettings)
      )
      stub.lastState shouldBe Some(
        Json.obj(
          "conversation" -> Json.arr(
            Json.obj("role" -> "user", "content" -> "a"),
            Json.obj("role" -> "user", "content" -> "b")
          )
        )
      )
    }

    "honour the noul threshold" in {
      val response = await(
        TypeSafeServiceFactory
          .asOpenAI(new Stub(answers))
          .createChatCompletion(
            Seq(UserMessage("x")),
            jsonSchemaSettings.setTypeSafeNoulThreshold(0.9)
          )
      )
      (Json.parse(response.contentHead) \ "is_urgent").as[Boolean] shouldBe false
    }

    "fail (in the future, not by throwing) without json_schema" in {
      val service = TypeSafeServiceFactory.asOpenAI(new Stub(answers))

      val plain = failure(
        service.createChatCompletion(
          Seq(UserMessage("x")),
          CreateChatCompletionSettings("jev-latest")
        )
      )
      plain shouldBe an[OpenAIScalaClientException]
      plain.getMessage should include("json_schema")

      val jsonObject = failure(
        service.createChatCompletion(
          Seq(UserMessage("x")),
          CreateChatCompletionSettings(
            "jev-latest",
            response_format_type = Some(ChatCompletionResponseFormatType.json_object)
          )
        )
      )
      jsonObject.getMessage should include("got json_object")

      val noSchema = failure(
        service.createChatCompletion(
          Seq(UserMessage("x")),
          jsonSchemaSettings.copy(jsonSchema = None)
        )
      )
      noSchema.getMessage should include("no jsonSchema")
    }

    "refuse n > 1, an unanswerable schema, non-text content and other message kinds" in {
      val service = TypeSafeServiceFactory.asOpenAI(new Stub(answers))

      failure(
        service.createChatCompletion(
          Seq(UserMessage("x")),
          jsonSchemaSettings.copy(n = Some(2))
        )
      ).getMessage should include("n = 2")

      val freeText = jsonSchemaSettings.copy(jsonSchema =
        Some(
          JsonSchemaDef(
            "s",
            strict = true,
            structure = Left(JsonSchema.Object(Seq("summary" -> JsonSchema.String())))
          )
        )
      )
      failure(service.createChatCompletion(Seq(UserMessage("x")), freeText)).getMessage should
        include("summary: a free-form string")

      failure(
        service.createChatCompletion(
          Seq(UserSeqMessage(Seq(ImageURLContent("data:image/png;base64,AAA")))),
          jsonSchemaSettings
        )
      ).getMessage should include("Image content goes only to a host that reads images")

      failure(
        service.createChatCompletion(
          Seq(ToolMessage(Some("out"), "call-1", "tool")),
          jsonSchemaSettings
        )
      ).getMessage should include("ToolMessage is not supported")

      failure(service.createChatCompletion(Nil, jsonSchemaSettings)).getMessage should
        include("At least one user")
      failure(
        service.createChatCompletion(
          Seq(SystemMessage("only instructions")),
          jsonSchemaSettings
        )
      ).getMessage should include("At least one user")
    }

    "leave a ReasoningMessage out - the state is that of the history without it" in {
      val reasoning =
        ReasoningMessage(
          Seq(ReasoningBlock(id = Some("rs_1"), encrypted = Some("enc")))
        )
      val stub = new Stub(answers)
      val service = TypeSafeServiceFactory.asOpenAI(stub)

      def stateOf(messages: Seq[BaseMessage]): Option[JsValue] = {
        await(service.createChatCompletion(messages, jsonSchemaSettings))
        stub.lastState
      }

      // it is no turn: a lone user message stays the whole state
      stateOf(Seq(UserMessage("I was charged twice!"), reasoning)) shouldBe
        Some(JsString("I was charged twice!"))

      val conversation: Seq[BaseMessage] = Seq(
        SystemMessage("You triage support tickets."),
        UserMessage("Hi"),
        AssistantMessage("Hello, how can I help?"),
        UserMessage("I was charged twice")
      )
      val expected = stateOf(conversation)
      (expected.get \ "conversation").as[Seq[JsValue]] should have size 3

      stateOf(conversation.patch(2, Seq(reasoning), 0)) shouldBe expected
      stateOf(conversation :+ reasoning) shouldBe expected

      // and so is the mapping preview
      TypeSafeChatMapping.toState(Seq(reasoning, UserMessage("x"))) shouldBe JsString("x")
    }

    "put the images of a user message into the state for a host that reads them" in {
      val stub = new Stub(answers)
      val service = TypeSafeServiceFactory.asOpenAI(stub, imageInput = true)
      val image = "data:image/png;base64," + java.util.Base64.getEncoder.encodeToString {
        val out = new java.io.ByteArrayOutputStream()
        javax.imageio.ImageIO.write(
          new java.awt.image.BufferedImage(8, 8, java.awt.image.BufferedImage.TYPE_INT_RGB),
          "png",
          out
        )
        out.toByteArray
      }

      await(
        service.createChatCompletion(
          Seq(
            SystemMessage("Judge the photo."),
            UserSeqMessage(
              Seq(
                TextContent("Which team?"),
                TextContent("Ticket #7."),
                ImageURLContent(image)
              )
            )
          ),
          jsonSchemaSettings
        )
      )

      // consecutive text parts joined, the image an OpenAI-style part
      stub.lastState shouldBe Some(
        Json.obj(
          "instructions" -> "Judge the photo.",
          "message" -> Json.arr(
            "Which team?\nTicket #7.",
            Json.obj("type" -> "image_url", "image_url" -> Json.obj("url" -> image))
          )
        )
      )
    }

    "report a request the service refuses before sending as the library's client exception" in {
      val refusing = new Stub(answers) {
        override def systemOne(
          state: JsValue,
          questions: Map[String, Question],
          model: String
        ): Future[SystemOneResponse] =
          throw new IllegalArgumentException(
            "perplexity takes at most 128 questions per request"
          )
      }

      val e = failure(
        TypeSafeServiceFactory
          .asOpenAI(refusing)
          .createChatCompletion(
            Seq(UserMessage("x")),
            jsonSchemaSettings
          )
      )
      e shouldBe an[OpenAIScalaClientException]
      e.getMessage should include("at most 128 questions")
      e.getCause shouldBe an[IllegalArgumentException]
    }

    "refuse an image the host would not take, before calling it" in {
      val stub = new Stub(answers)
      val service = TypeSafeServiceFactory.asOpenAI(stub, imageInput = true)

      failure(
        service.createChatCompletion(
          Seq(
            UserSeqMessage(Seq(TextContent("x"), ImageURLContent("https://example.com/a.png")))
          ),
          jsonSchemaSettings
        )
      ).getMessage should include("never fetches")
      stub.lastState shouldBe None
    }

    "name every dropped setting in one warning, and warn about nothing else" in {
      import OpenAITypeSafeChatCompletionService.{
        unsupportedSettings,
        unsupportedSettingsMessage
      }

      // the four settings that DO mean something here, plus the TypeSafe threshold
      unsupportedSettings(
        jsonSchemaSettings.copy(n = Some(1)).setTypeSafeNoulThreshold(0.8)
      ) shouldBe empty
      unsupportedSettingsMessage(jsonSchemaSettings) shouldBe None

      val noisy = jsonSchemaSettings
        .copy(
          temperature = Some(0.7),
          top_p = Some(0.9),
          stop = Seq("END"),
          max_tokens = Some(500),
          presence_penalty = Some(0.1),
          frequency_penalty = Some(0.2),
          logit_bias = Map("1" -> 1),
          logprobs = Some(true),
          top_logprobs = Some(3),
          user = Some("u1"),
          seed = Some(42),
          store = Some(true),
          reasoning_effort = Some(ReasoningEffort.high),
          verbosity = Some(Verbosity.low),
          service_tier = Some(ServiceTier.auto),
          parallel_tool_calls = Some(true),
          metadata = Map("k" -> "v"),
          extra_params = Map("some_vendor_flag" -> true)
        )
        .setTypeSafeNoulThreshold(0.7)

      unsupportedSettings(noisy) shouldBe Seq(
        "temperature",
        "top_p",
        "stop",
        "max_tokens",
        "presence_penalty",
        "frequency_penalty",
        "logit_bias",
        "logprobs",
        "top_logprobs",
        "user",
        "seed",
        "store",
        "reasoning_effort",
        "verbosity",
        "service_tier",
        "parallel_tool_calls",
        "metadata",
        "extra_params.some_vendor_flag"
      )

      val message = unsupportedSettingsMessage(noisy).getOrElse(fail("expected a warning"))
      message should startWith("Dropping temperature, top_p, stop")
      message should include("they are not supported by TypeSafe System One (Jev)")
      message should not include "typesafe_noul_threshold"

      unsupportedSettingsMessage(jsonSchemaSettings.copy(seed = Some(1)))
        .getOrElse(fail("expected a warning")) should startWith(
        "Dropping seed because it is not supported"
      )
    }

    "still answer when unsupported settings are set" in {
      val stub = new Stub(answers)
      val response = await(
        TypeSafeServiceFactory
          .asOpenAI(stub)
          .createChatCompletion(
            Seq(UserMessage("x")),
            jsonSchemaSettings.copy(temperature = Some(0.7), max_tokens = Some(100))
          )
      )
      Json.parse(response.contentHead) shouldBe
        Json.obj("department" -> "billing", "is_urgent" -> true)
    }

    "repack the native exceptions onto the OpenAI hierarchy, keeping them as the cause" in {
      def failingWith(e: Throwable) = TypeSafeServiceFactory.asOpenAI(new Stub(answers) {
        override def systemOne(
          state: JsValue,
          questions: Map[String, Question],
          model: String
        ): Future[SystemOneResponse] = Future.failed(e)
      })

      val cases: Seq[(TypeSafeScalaClientException, Class[_])] = Seq(
        new TypeSafeScalaUnauthorizedException("u") -> classOf[
          OpenAIScalaUnauthorizedException
        ],
        new TypeSafeScalaTokenCountExceededException("t") -> classOf[
          OpenAIScalaTokenCountExceededException
        ],
        new TypeSafeScalaRateLimitException("r") -> classOf[OpenAIScalaRateLimitException],
        new TypeSafeScalaEngineOverloadedException("o") -> classOf[
          OpenAIScalaEngineOverloadedException
        ],
        new TypeSafeScalaServerErrorException("s") -> classOf[OpenAIScalaServerErrorException],
        new TypeSafeScalaClientTimeoutException("ti") -> classOf[
          OpenAIScalaClientTimeoutException
        ],
        new TypeSafeScalaClientUnknownHostException("h") -> classOf[
          OpenAIScalaClientUnknownHostException
        ],
        new TypeSafeScalaApiUsageException("a") -> classOf[OpenAIScalaClientException],
        new TypeSafeScalaInvalidRequestException("i") -> classOf[OpenAIScalaClientException],
        new TypeSafeScalaNotFoundException("n") -> classOf[OpenAIScalaClientException],
        new TypeSafeScalaClientException("c") -> classOf[OpenAIScalaClientException]
      )

      cases.foreach { case (native, expected) =>
        val e = failure(
          failingWith(native).createChatCompletion(Seq(UserMessage("x")), jsonSchemaSettings)
        )
        withClue(s"${native.getClass.getSimpleName}: ") {
          e.getClass shouldBe expected
          e.getCause shouldBe theSameInstanceAs(native)
          e.getMessage shouldBe native.getMessage
        }
      }

      // the shared Retryable matcher now sees them right
      Retryable(
        failure(
          failingWith(new TypeSafeScalaRateLimitException("r"))
            .createChatCompletion(Seq(UserMessage("x")), jsonSchemaSettings)
        ).asInstanceOf[OpenAIScalaClientException]
      ) shouldBe true
      Retryable(
        failure(
          failingWith(new TypeSafeScalaUnauthorizedException("u"))
            .createChatCompletion(Seq(UserMessage("x")), jsonSchemaSettings)
        ).asInstanceOf[OpenAIScalaClientException]
      ) shouldBe false

      // a foreign exception passes through untouched
      val foreign = new IllegalStateException("boom")
      failure(
        failingWith(foreign).createChatCompletion(Seq(UserMessage("x")), jsonSchemaSettings)
      ) shouldBe theSameInstanceAs(foreign)
    }

    "fail with the library's exception on a threshold that is not a number within 0..1" in {
      val service = TypeSafeServiceFactory.asOpenAI(new Stub(answers))
      Seq[Any]("high", 1.5, -0.1, Seq(1)).foreach { bad =>
        val e = failure(
          service.createChatCompletion(
            Seq(UserMessage("x")),
            jsonSchemaSettings.copy(extra_params =
              Map(CreateChatCompletionSettingsOps.NoulThresholdParam -> bad)
            )
          )
        )
        withClue(s"$bad: ") {
          e shouldBe an[OpenAIScalaClientException]
          e.getMessage should include("must be a number within 0..1")
        }
      }
      // numbers of any kind, and numeric strings, are accepted
      Seq[Any](0.7, 0.7f, "0.7", BigDecimal("0.7")).foreach { ok =>
        jsonSchemaSettings
          .copy(extra_params = Map(CreateChatCompletionSettingsOps.NoulThresholdParam -> ok))
          .typeSafeNoulThreshold shouldBe 0.7 +- 0.0001
      }
      jsonSchemaSettings
        .copy(extra_params = Map(CreateChatCompletionSettingsOps.NoulThresholdParam -> 1))
        .typeSafeNoulThreshold shouldBe 1.0
    }

    "expose the provider error details through the cause of a repacked exception" in {
      val native = new TypeSafeScalaRateLimitException(
        "r",
        httpCode = Some(429),
        errorType = Some("rate_limit"),
        requestId = Some("req-9")
      )
      val stub = new Stub(answers) {
        override def systemOne(
          state: JsValue,
          questions: Map[String, Question],
          model: String
        ): Future[SystemOneResponse] = Future.failed(native)
      }
      val e = failure(
        TypeSafeServiceFactory
          .asOpenAI(stub)
          .createChatCompletion(Seq(UserMessage("x")), jsonSchemaSettings)
      )
      e shouldBe an[OpenAIScalaRateLimitException]
      (e match {
        case ProviderErrorDetails(d) => (d.httpCode, d.errorType, d.requestId)
        case _                       => fail("no details")
      }) shouldBe ((Some(429), Some("rate_limit"), Some("req-9")))
    }

    "throw one exception brand from the mapping previews" in {
      val freeText = JsonSchemaDef(
        "s",
        strict = true,
        structure = Left(JsonSchema.Object(Seq("summary" -> JsonSchema.String())))
      )
      an[OpenAIScalaClientException] should be thrownBy TypeSafeChatMapping.toQuestions(
        freeText
      )
      an[OpenAIScalaClientException] should be thrownBy TypeSafeChatMapping.toState(Nil)
      TypeSafeChatMapping.toQuestions(schema).keySet shouldBe Set("department", "is_urgent")
    }

    "not support tool completions" in {
      failure(
        TypeSafeServiceFactory
          .asOpenAI(new Stub(answers))
          .createChatToolCompletion(Seq(UserMessage("x")), Nil)
      ) shouldBe an[OpenAIScalaClientException]
    }
  }
}
