package io.cequence.openaiscala.typesafe.service

import io.cequence.wsclient.stream.AsyncCall

import io.cequence.wsclient.concurrent.AsyncScheduler
import io.cequence.openaiscala.RetryHelpers
import io.cequence.openaiscala.RetryHelpers.RetrySettings
import io.cequence.openaiscala.domain.decisions.{
  CreateDecisionSettings,
  Decision,
  DecisionInput,
  DecisionQuestion
}
import io.cequence.openaiscala.service.OpenAIDecisionsService
import io.cequence.openaiscala.typesafe.domain.{ModelMetadata, Question, SystemOneResponse}
import play.api.libs.json.JsValue

import scala.concurrent.{ExecutionContext, Future}

/** Adapters composable over a [[TypeSafeService]]. */
object TypeSafeServiceAdapters {

  /**
   * Retries failed calls with exponential backoff, as TypeSafe asks for 429 / 529 responses.
   * What is retried is decided by [[io.cequence.openaiscala.Retryable]] (rate limits,
   * overloads, 5xx and timeouts - never auth or validation errors). A service that also serves
   * OpenAI's Decisions API interface (one of `TypeSafeServiceFactory`) keeps serving it,
   * retried the same way, so `TypeSafeServiceFactory.asOpenAIDecisions(retry(service))` stays
   * on the service's own path - native on OpenAI's host.
   *
   * @param log
   *   where to report each retry (nothing by default)
   */
  def retry(
    underlying: TypeSafeService,
    log: Option[String => Unit] = None,
    includeExceptionMessage: Boolean = false
  )(
    implicit ec: ExecutionContext,
    retrySettings: RetrySettings,
    scheduler: AsyncScheduler
  ): TypeSafeService =
    underlying match {
      case decisions: OpenAIDecisionsService =>
        new RetryTypeSafeService(underlying, log, includeExceptionMessage)
          with OpenAIDecisionsService {

          // its failures are the OpenAIScala* exceptions, which the shared matcher knows
          override def createDecision(
            input: DecisionInput,
            questions: Seq[DecisionQuestion],
            settings: CreateDecisionSettings
          ): Future[Decision] =
            decisions
              .createDecision(input, questions, settings)
              .retryOnFailure(
                Some("CreateDecision call failed"),
                log,
                includeExceptionMessage = includeExceptionMessage
              )

          // native: the wrapped call, retried per run
          override def createDecisionCall(
            input: DecisionInput,
            questions: Seq[DecisionQuestion],
            settings: CreateDecisionSettings
          ): AsyncCall[Decision] =
            decisions
              .createDecisionCall(input, questions, settings)
              .retryOnFailure(
                Some("CreateDecision call failed"),
                log,
                includeExceptionMessage = includeExceptionMessage
              )
        }

      case _ =>
        new RetryTypeSafeService(underlying, log, includeExceptionMessage)
    }
}

private class RetryTypeSafeService(
  underlying: TypeSafeService,
  log: Option[String => Unit],
  includeExceptionMessage: Boolean
)(
  implicit ec: ExecutionContext,
  retrySettings: RetrySettings,
  scheduler: AsyncScheduler
) extends TypeSafeService
    with RetryHelpers {

  override def defaultModel: String = underlying.defaultModel

  override def readsImages: Boolean = underlying.readsImages

  override def systemOne(
    state: JsValue,
    questions: Map[String, Question],
    model: String
  ): Future[SystemOneResponse] =
    underlying
      .systemOne(state, questions, model)
      .retryOnFailure(
        Some("SystemOne call failed"),
        log,
        isRetryable = retryable,
        includeExceptionMessage = includeExceptionMessage
      )

  override def listModels: Future[Seq[ModelMetadata]] =
    underlying.listModels.retryOnFailure(
      Some("ListModels call failed"),
      log,
      isRetryable = retryable,
      includeExceptionMessage = includeExceptionMessage
    )

  // native: the wrapped calls, retried per run
  override def systemOneCall(
    state: JsValue,
    questions: Map[String, Question],
    model: String
  ): AsyncCall[SystemOneResponse] =
    underlying
      .systemOneCall(state, questions, model)
      .retryOnFailure(
        Some("SystemOne call failed"),
        log,
        isRetryable = retryable,
        includeExceptionMessage = includeExceptionMessage
      )

  override def listModelsCall: AsyncCall[Seq[ModelMetadata]] =
    underlying.listModelsCall.retryOnFailure(
      Some("ListModels call failed"),
      log,
      isRetryable = retryable,
      includeExceptionMessage = includeExceptionMessage
    )

  // the native exceptions, not the OpenAI ones the shared Retryable matcher knows
  private val retryable: Throwable => Boolean = {
    case TypeSafeRetryable(_) => true
    case _                    => false
  }

  override def close(): Unit = underlying.close()
}
