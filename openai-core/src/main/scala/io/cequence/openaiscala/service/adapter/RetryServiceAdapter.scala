package io.cequence.openaiscala.service.adapter

import io.cequence.wsclient.concurrent.AsyncScheduler
import io.cequence.openaiscala.RetryHelpers
import io.cequence.openaiscala.RetryHelpers.RetrySettings
import io.cequence.wsclient.service.CloseableService
import io.cequence.wsclient.service.adapter.{FunctionNameHelper, ServiceWrapper}
import io.cequence.wsclient.stream.AsyncCall

import scala.concurrent.{ExecutionContext, Future}

private class RetryServiceAdapter[+S <: CloseableService](
  underlying: S,
  log: Option[String => Unit] = None,
  isRetryable: Throwable => Boolean,
  includeExceptionMessage: Boolean = false
)(
  implicit ec: ExecutionContext,
  retrySettings: RetrySettings,
  scheduler: AsyncScheduler
) extends ServiceWrapper[S]
    with CloseableService
    with FunctionNameHelper
    with RetryHelpers {

  override def wrap[T](
    fun: S => Future[T]
  ): Future[T] =
    fun(underlying).retryOnFailure(
      Some(s"${getFunctionName().capitalize} call failed"),
      log,
      isRetryable,
      includeExceptionMessage
    )

  // the same ladder over the call: every attempt is a new run of the underlying service's call,
  // so a native call stays native (on ZIO an interrupt stops the attempt in flight and the
  // ladder); the name is read here, where the stack still has the twin (`fooCall` -> `foo`)
  override def wrapCall[T](
    fun: S => AsyncCall[T]
  ): AsyncCall[T] = {
    val failureMessage =
      s"${RetryServiceAdapter.callName(getFunctionName()).capitalize} call failed"

    AsyncCall
      .defer(fun(underlying))
      .retryOnFailure(
        Some(failureMessage),
        log,
        isRetryable,
        includeExceptionMessage
      )
  }

  override def close(): Unit =
    underlying.close()
}

private object RetryServiceAdapter {

  private val CallSuffix = "Call"

  // a call twin's name without its suffix, as the Future method's line names it (a trait
  // method's body may run in its static `name$` form)
  def callName(frameName: String): String = {
    val twinName = frameName.stripSuffix("$")
    if (twinName.length > CallSuffix.length && twinName.endsWith(CallSuffix))
      twinName.dropRight(CallSuffix.length)
    else
      twinName
  }
}
