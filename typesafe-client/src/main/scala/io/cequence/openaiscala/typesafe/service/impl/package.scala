package io.cequence.openaiscala.typesafe.service

import io.cequence.openaiscala._

import scala.concurrent.Future

package object impl {

  /**
   * The OpenAI adapter's view of the native exceptions: every [[TypeSafeScalaClientException]]
   * becomes the matching `OpenAIScala*` one (so the shared `Retryable` matcher, routers and
   * retry adapters treat it right), with the native exception - and its `httpCode` /
   * `errorType` / `requestId` - as the cause.
   */
  def repackAsOpenAIException[T]: PartialFunction[Throwable, Future[T]] =
    toOpenAIException.andThen(Future.failed[T](_))

  /** [[repackAsOpenAIException]] as a mapping (since 2.1.0) - for calls' `mapError`. */
  def toOpenAIException: PartialFunction[Throwable, Throwable] = {
    case e: TypeSafeScalaTokenCountExceededException =>
      new OpenAIScalaTokenCountExceededException(e.getMessage, e)
    case e: TypeSafeScalaUnauthorizedException =>
      new OpenAIScalaUnauthorizedException(e.getMessage, e)
    case e: TypeSafeScalaRateLimitException =>
      new OpenAIScalaRateLimitException(e.getMessage, e)
    case e: TypeSafeScalaEngineOverloadedException =>
      new OpenAIScalaEngineOverloadedException(e.getMessage, e)
    case e: TypeSafeScalaServerErrorException =>
      new OpenAIScalaServerErrorException(e.getMessage, e)
    case e: TypeSafeScalaClientTimeoutException =>
      new OpenAIScalaClientTimeoutException(e.getMessage, e)
    case e: TypeSafeScalaClientUnknownHostException =>
      new OpenAIScalaClientUnknownHostException(e.getMessage, e)
    // api usage, invalid request, not found and the base: plain client errors
    case e: TypeSafeScalaClientException =>
      new OpenAIScalaClientException(e.getMessage, e)
    // a request the service refuses before sending (a host limit, an image it cannot take)
    case e: IllegalArgumentException =>
      new OpenAIScalaClientException(e.getMessage, e)
  }
}
