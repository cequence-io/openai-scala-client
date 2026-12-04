package io.cequence.openaiscala.service

import io.cequence.wsclient.concurrent.AsyncScheduler
import io.cequence.wsclient.stream.{AsyncCall, AsyncStream, Termination}
import org.scalatest.concurrent.ScalaFutures
import org.scalatest.matchers.should.Matchers
import org.scalatest.time.{Seconds, Span}
import org.scalatest.wordspec.AnyWordSpec

import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.{CancellationException, CountDownLatch, TimeUnit}
import scala.concurrent.duration.DurationInt
import scala.concurrent.{ExecutionContext, Promise}

class CancellableCallsSpec extends AnyWordSpec with Matchers with ScalaFutures {

  private implicit val ec: ExecutionContext = ExecutionContext.global

  override implicit val patienceConfig: PatienceConfig = PatienceConfig(Span(10, Seconds))

  "CancellableCalls" should {

    "start the work anew on every run" in {
      val starts = new AtomicInteger(0)
      val call = CancellableCalls("test") { () =>
        val n = starts.incrementAndGet()
        (scala.concurrent.Future.successful(n), () => ())
      }

      starts.get shouldBe 0
      call.toFuture.futureValue shouldBe 1
      call.toFuture.futureValue shouldBe 2
    }

    "cancel the work when the run is cancelled, once, and fail the run" in {
      val cancels = new AtomicInteger(0)
      val started = new CountDownLatch(1)
      val never = Promise[Int]()
      val call = CancellableCalls("test") { () =>
        started.countDown()
        (never.future, () => { cancels.incrementAndGet(); () })
      }

      val run = call.run()
      // cancelled once the work started (a run cancelled before it starts nothing)
      started.await(10, TimeUnit.SECONDS) shouldBe true
      run.cancel()
      run.cancel()

      run.result.failed.futureValue shouldBe a[CancellationException]
      cancels.get shouldBe 1
    }

    "leave a finished run alone on a late cancel" in {
      val cancels = new AtomicInteger(0)
      val call = CancellableCalls("test") { () =>
        (scala.concurrent.Future.successful(7), () => { cancels.incrementAndGet(); () })
      }

      val run = call.run()
      run.result.futureValue shouldBe 7
      run.cancel()
      cancels.get shouldBe 0
    }

    "run blocking work whose registered cancel action stops it" in {
      val started = new CountDownLatch(1)
      val stopped = new CountDownLatch(1)
      val call = CancellableCalls.blocking("test") { hook =>
        hook.onCancel(stopped.countDown())
        started.countDown()
        stopped.await(10, TimeUnit.SECONDS)
        if (hook.isCancelled)
          "stopped"
        else
          "timed out"
      }

      val run = call.run()
      started.await(10, TimeUnit.SECONDS) shouldBe true
      run.cancel()

      run.result.failed.futureValue shouldBe a[CancellationException]
      stopped.getCount shouldBe 0
    }

    "run each cancel action registered after the cancel at once, and stop the body" in {
      val hook = new CancelHook
      val runs = new AtomicInteger(0)

      hook.cancel()
      a[CancellationException] should be thrownBy hook.onCancel(runs.incrementAndGet())
      a[CancellationException] should be thrownBy hook.onCancel(runs.incrementAndGet())

      hook.isCancelled shouldBe true
      runs.get shouldBe 2
    }

    "run the next step's action when an earlier step's already ran" in {
      // a multi-step body (the next page of a listing, an upload after its start request)
      val hook = new CancelHook
      val first = new AtomicInteger(0)
      val second = new AtomicInteger(0)

      hook.onCancel(first.incrementAndGet())
      hook.cancel()
      hook.cancel()
      first.get shouldBe 1

      a[CancellationException] should be thrownBy hook.onCancel(second.incrementAndGet())
      second.get shouldBe 1
      first.get shouldBe 1
    }

    "release a stream that arrives after its run was cancelled" in {
      val hourAway = AsyncCall.sleep(1.hour)(AsyncScheduler.default).map(_ => 1)
      val arrives = Promise[AsyncStream[Int]]()
      val released = Promise[Unit]()
      // a stream that holds on (its element is an hour away) until it is cancelled
      val late = AsyncStream.fromCall(hourAway).onTerminate {
        case Termination.Cancelled => released.trySuccess(()); ()
        case _                     => ()
      }

      val opened = new CountDownLatch(1)
      val run = CancellableCalls
        .releasingLateStream[Int]("test") { () =>
          opened.countDown()
          arrives.future
        }
        .run()
      // cancelled once the subscription was asked for (a run cancelled before asks for nothing)
      opened.await(10, TimeUnit.SECONDS) shouldBe true
      run.cancel()
      run.result.failed.futureValue shouldBe a[CancellationException]

      arrives.success(late)
      released.future.futureValue shouldBe (())
    }

    "never start a body whose run was cancelled while it was queued" in {
      val executor = java.util.concurrent.Executors.newSingleThreadExecutor()
      val single = ExecutionContext.fromExecutor(executor)
      val busy = new CountDownLatch(1)
      val started = new AtomicInteger(0)
      try {
        single.execute(() => { busy.await(10, TimeUnit.SECONDS); () })
        val run = CancellableCalls
          .blocking("test") { _ =>
            started.incrementAndGet()
          }(single)
          .run()
        run.cancel()
        busy.countDown()

        run.result.failed.futureValue shouldBe a[CancellationException]
        // the queued body ran its check and stopped before the work
        val drained = new CountDownLatch(1)
        single.execute(() => drained.countDown())
        drained.await(10, TimeUnit.SECONDS) shouldBe true
        started.get shouldBe 0
      } finally executor.shutdown()
    }
  }
}
