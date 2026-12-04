package io.cequence.openaiscala.testkit

import io.cequence.wsclient.stream.AsyncCall
import org.mockito.invocation.InvocationOnMock
import org.mockito.stubbing.Answer
import org.mockito.{Answers, Mockito}

import java.lang.reflect.Modifier

/**
 * Mockito mocks of the service traits whose lazy call twins (`xCall` returning `AsyncCall`,
 * since 2.1.0) run their default body - the trait's `AsyncCall.future(x(...))` - so a test
 * stubs and verifies the Future method `x` as before, while the code under test calls the
 * twin. A plain mock would answer the twin with null.
 */
object CallTwinMocks {

  def mockService[T](cls: Class[T]): T =
    Mockito.mock(cls, Mockito.withSettings().defaultAnswer(TwinsRunTheirDefault))

  private object TwinsRunTheirDefault extends Answer[AnyRef] {
    override def answer(invocation: InvocationOnMock): AnyRef = {
      val method = invocation.getMethod
      if (
        classOf[AsyncCall[_]].isAssignableFrom(method.getReturnType) &&
        !Modifier.isAbstract(method.getModifiers)
      )
        invocation.callRealMethod()
      else
        Answers.RETURNS_DEFAULTS.answer(invocation)
    }
  }
}
