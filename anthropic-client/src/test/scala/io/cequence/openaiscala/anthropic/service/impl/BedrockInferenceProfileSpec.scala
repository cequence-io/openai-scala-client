package io.cequence.openaiscala.anthropic.service.impl

import io.cequence.openaiscala.anthropic.service.AnthropicServiceFactory
import io.cequence.openaiscala.domain.UserMessage
import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettings
import io.cequence.wsclient.domain.RichResponse
import io.cequence.wsclient.service.{WSClientEngine, WSClientOutputStreamCore}
import org.mockito.ArgumentMatchers.{any, anyString}
import org.mockito.Mockito.when
import org.mockito.invocation.InvocationOnMock
import org.mockito.stubbing.Answer
import org.mockito.{Answers, Mockito}
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

import java.lang.reflect.Modifier
import java.util.concurrent.ConcurrentLinkedQueue
import scala.concurrent.duration._
import scala.concurrent.{Await, ExecutionContext, Future}
import scala.util.Try

// an engine whose concrete methods (the call twins over the Future ones) run for real and whose
// POST records the endpoint and fails - no I/O
private[impl] abstract class BedrockRecordingEngine
    extends WSClientEngine
    with WSClientOutputStreamCore

/**
 * The Bedrock inference profile goes on the sync request path too: the OpenAI adapter (and the
 * ZIO view) call the `createMessageCall` twin, which must carry the profile like the Future
 * method and the streams do (a 2.1.0 review finding - the profile was applied in the Future
 * override only, so a profile-only model 400ed on every sync call).
 */
class BedrockInferenceProfileSpec extends AnyWordSpec with Matchers {

  private implicit val ec: ExecutionContext = ExecutionContext.global

  private object RealUnlessAbstract extends Answer[AnyRef] {
    override def answer(invocation: InvocationOnMock): AnyRef =
      if (Modifier.isAbstract(invocation.getMethod.getModifiers))
        Answers.RETURNS_DEFAULTS.answer(invocation)
      else
        invocation.callRealMethod()
  }

  private def postedEndpoints(inferenceProfilePrefix: Option[String]): Seq[String] = {
    val endpoints = new ConcurrentLinkedQueue[String]()
    val engine = Mockito.mock(
      classOf[BedrockRecordingEngine],
      Mockito.withSettings().defaultAnswer(RealUnlessAbstract)
    )
    when(
      engine.execPOSTRich(any(), anyString(), any(), any(), any(), any(), any())
    ).thenAnswer { (invocation: InvocationOnMock) =>
      endpoints.add(invocation.getArgument[String](1))
      Future.failed[RichResponse](new RuntimeException("recorded"))
    }

    val service = AnthropicServiceFactory.bedrockAsOpenAIWithEngine(
      engine,
      accessKey = "a",
      secretKey = "s",
      region = "eu-central-1",
      inferenceProfilePrefix = inferenceProfilePrefix,
      sessionToken = None
    )
    try {
      Try(
        Await.result(
          service.createChatCompletion(
            Seq(UserMessage("hi")),
            CreateChatCompletionSettings("anthropic.claude-haiku-5-5", max_tokens = Some(16))
          ),
          20.seconds
        )
      )
    } finally service.close()

    endpoints.toArray(Array.empty[String]).toSeq
  }

  "The Bedrock OpenAI adapter" should {

    "send a sync chat completion to the inference profile's model" in {
      postedEndpoints(Some("eu")) shouldBe Seq("model/eu.anthropic.claude-haiku-5-5/invoke")
    }

    "send the bare model without a profile" in {
      postedEndpoints(None) shouldBe Seq("model/anthropic.claude-haiku-5-5/invoke")
    }
  }
}
