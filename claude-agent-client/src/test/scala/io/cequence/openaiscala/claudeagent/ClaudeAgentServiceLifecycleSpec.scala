package io.cequence.openaiscala.claudeagent

import io.cequence.openaiscala.claudeagent.domain.{
  ClaudeAgentEvent,
  ClaudeAgentSettings,
  InterruptResult
}
import io.cequence.openaiscala.claudeagent.service.ClaudeAgentServiceFactory
import io.cequence.openaiscala.claudeagent.service.impl.ClaudeAgentProcessException
import io.cequence.openaiscala.testkit.{StreamRunner, StreamSpecSupport}
import org.scalatest.BeforeAndAfterAll
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

import java.nio.charset.StandardCharsets
import java.nio.file.{Files, Path}
import scala.concurrent.duration.{DurationInt, FiniteDuration}
import scala.concurrent.{Await, ExecutionContext, Promise}

class ClaudeAgentServiceLifecycleSpec
    extends AnyWordSpec
    with Matchers
    with BeforeAndAfterAll
    with StreamSpecSupport {

  private implicit val ec: ExecutionContext = ExecutionContext.global

  // `events` is HOT: one AsyncBroadcastHub per service, run by the neutral interpreter, so a
  // native consumer crosses exactly one bridge at the hub per run (the neutral consumer none) -
  // inherent to a hot stream, not a missing native path. ZIO also counts the wait for the
  // replayed init (`ready`, the subprocess's readiness - a Future, as a non-HTTP transport's)
  override protected def expectedBridges: Option[Long] =
    super.expectedBridges.map { bridges =>
      if (streamRunner.name == StreamRunner.Neutral.name)
        bridges
      else if (streamRunner.name == "zio")
        bridges + 2
      else
        bridges + 1
    }

  // generous: CI runs these under coverage instrumentation on a cold JVM
  private val timeout: FiniteDuration = 15.seconds

  private val fakeCli: Path = Files.createTempFile("fake-claude-cli", ".sh")

  Files.write(fakeCli, fakeCliScript.getBytes(StandardCharsets.UTF_8))
  fakeCli.toFile.setExecutable(true)

  override def afterAll(): Unit = {
    Files.deleteIfExists(fakeCli)
    ()
  }

  "ClaudeAgentService" should {

    "replay system init through ready and complete a successful turn" in {
      val service = newService("success")

      try {
        val init = Await.result(service.ready, timeout)
        init.model shouldBe "fake-model"

        // `events` is hot: a run only sees what is published after it has registered with the
        // hub. Registration is asynchronous, so wait for the replayed init (the first element
        // this run emits, which cannot arrive before it has registered) before sending -
        // otherwise the result can be published before the registration lands and this run
        // never sees the end of the turn (CI flake).
        val subscribed = Promise[Unit]()
        val events = startStream(
          service.events.map { event =>
            subscribed.trySuccess(())
            event
          }.takeWhile(event => !isTurnEnd(event), inclusive = true)
        )

        Await.result(subscribed.future, timeout)
        Await.result(service.send("hello"), timeout)
        Await
          .result(events, timeout)
          .collect { case event: ClaudeAgentEvent.ResultSuccess => event }
          .head
          .result shouldBe "ok"
      } finally service.close()
    }

    "surface an unexpected nonzero process exit through events and completion" in {
      val service = newService("crash")

      try {
        val streamFailure = intercept[ClaudeAgentProcessException] {
          runStream(service.events, timeout)
        }

        // the process's own failure (its stderr tail), not a readiness failure: the init it
        // wrote before exiting is read, so the session was ready
        streamFailure.getMessage should include("code 23: fake CLI crashed")
        Await.result(service.ready, timeout).model shouldBe "fake-model"
        Await.result(service.completion, timeout).exitCode shouldBe Some(23)
      } finally service.close()
    }

    "replay the init to every run of events, then broadcast the live ones to all of them" in {
      val service = newService("success")

      try {
        Await.result(service.ready, timeout)

        def turn() = {
          val subscribed = Promise[Unit]()
          val events = startStream(
            service.events.map { event =>
              subscribed.trySuccess(())
              event
            }.takeWhile(event => !isTurnEnd(event), inclusive = true)
          )

          (subscribed.future, events)
        }

        // two runs, both started long after the init went by
        val (subscribed1, events1) = turn()
        val (subscribed2, events2) = turn()

        Await.result(subscribed1, timeout)
        Await.result(subscribed2, timeout)
        Await.result(service.send("hello"), timeout)

        Seq(events1, events2).foreach { events =>
          val seen = Await.result(events, timeout)

          seen.head shouldBe a[ClaudeAgentEvent.SystemInit]
          seen.count(_.isInstanceOf[ClaudeAgentEvent.SystemInit]) shouldBe 1
          seen.last shouldBe a[ClaudeAgentEvent.ResultSuccess]
        }

        // a run started after the turn gets the init and the NEXT turn only
        val (subscribed3, events3) = turn()

        Await.result(subscribed3, timeout)
        Await.result(service.send("again"), timeout)

        val later = Await.result(events3, timeout)
        later.head shouldBe a[ClaudeAgentEvent.SystemInit]
        later.count(isTurnEnd) shouldBe 1
      } finally service.close()
    }

    "correlate an interrupt control response" in {
      val service = newService("success")

      try {
        Await.result(service.ready, timeout)
        Await.result(service.interrupt(), timeout) shouldBe InterruptResult(Seq("queued-1"))
      } finally service.close()
    }

    "never send a control request cancelled before the CLI was ready" in {
      val read = Files.createTempFile("fake-claude-read", ".txt")
      val service = ClaudeAgentServiceFactory.startSession(
        ClaudeAgentSettings(
          executablePath = Some(fakeCli.toString),
          env = Map(
            "FAKE_CLAUDE_MODE" -> "success",
            "FAKE_CLAUDE_INIT_DELAY" -> "1",
            "FAKE_CLAUDE_READ" -> read.toString
          )
        )
      )

      try {
        // cancelled while the CLI has not sent its init yet
        val run = service.interruptCall().run()
        run.cancel()
        intercept[java.util.concurrent.CancellationException](
          Await.result(run.result, timeout)
        )

        Await.result(service.ready, timeout)
        Await.result(service.send("after"), timeout)

        // the CLI read the user turn - and nothing before it
        def lines = new String(Files.readAllBytes(read), StandardCharsets.UTF_8)
        val deadline = System.nanoTime() + timeout.toNanos
        while (!lines.contains("after") && System.nanoTime() < deadline) Thread.sleep(20)
        lines should include("after")
        lines should not include "interrupt"
      } finally {
        service.close()
        Files.deleteIfExists(read)
        ()
      }
    }

    "fail an outstanding control request when closed" in {
      val service = newService("no_response")

      try {
        Await.result(service.ready, timeout)
        val pending = service.interrupt()

        Thread.sleep(100)
        service.close()

        intercept[ClaudeAgentProcessException] {
          Await.result(pending, timeout)
        }.getMessage should include("closed")
      } finally service.close()
    }
  }

  "ClaudeAgentService argv" should {

    "load only the user's own settings by default (no project / local hooks from cwd)" in {
      argsOf(ClaudeAgentSettings()) should contain inOrderElementsOf Seq(
        "--setting-sources",
        "user"
      )
    }

    "load no filesystem settings for Nil and leave the flag out for None" in {
      val none = argsOf(ClaudeAgentSettings(settingSources = Some(Nil)))
      none(none.indexOf("--setting-sources") + 1) shouldBe ""

      argsOf(ClaudeAgentSettings(settingSources = None)) should not contain "--setting-sources"
    }

    "let an explicit extraArgs entry win" in {
      val args = argsOf(
        ClaudeAgentSettings(extraArgs = Map("setting-sources" -> Some("user,project")))
      )
      args.count(_ == "--setting-sources") shouldBe 1
      args(args.indexOf("--setting-sources") + 1) shouldBe "user,project"
    }
  }

  "ClaudeAgentSettings" should {

    "allow a system prompt to be extended" in {
      noException shouldBe thrownBy {
        ClaudeAgentSettings(systemPrompt = Some("a"), appendSystemPrompt = Some("b"))
      }
    }

    "reject incompatible flag combinations and invalid values" in {
      an[IllegalArgumentException] shouldBe thrownBy {
        ClaudeAgentSettings(resume = Some("session"), continueSession = true)
      }
      an[IllegalArgumentException] shouldBe thrownBy {
        ClaudeAgentSettings(maxTurns = Some(0))
      }
      an[IllegalArgumentException] shouldBe thrownBy {
        ClaudeAgentSettings(settingSources = Some(Seq("user", "policy")))
      }
    }
  }

  private def newService(mode: String) =
    ClaudeAgentServiceFactory.startSession(
      ClaudeAgentSettings(
        executablePath = Some(fakeCli.toString),
        env = Map("FAKE_CLAUDE_MODE" -> mode)
      )
    )

  // the argv the fake CLI was started with, one element per line
  private def argsOf(settings: ClaudeAgentSettings): Seq[String] = {
    val argsFile = Files.createTempFile("fake-claude-args", ".txt")

    try {
      val service = ClaudeAgentServiceFactory.startSession(
        settings.copy(
          executablePath = Some(fakeCli.toString),
          env = Map("FAKE_CLAUDE_MODE" -> "success", "FAKE_CLAUDE_ARGS" -> argsFile.toString)
        )
      )

      try Await.result(service.ready, timeout)
      finally service.close()

      new String(Files.readAllBytes(argsFile), StandardCharsets.UTF_8)
        .split("\n", -1)
        .toSeq
        .init
    } finally Files.deleteIfExists(argsFile)
  }

  private def isTurnEnd(event: ClaudeAgentEvent): Boolean = event match {
    case _: ClaudeAgentEvent.ResultSuccess => true
    case _: ClaudeAgentEvent.ResultError   => true
    case _                                 => false
  }

  private lazy val fakeCliScript =
    """#!/bin/sh
      |if [ -n "$FAKE_CLAUDE_ARGS" ]; then
      |  printf '%s\n' "$@" > "$FAKE_CLAUDE_ARGS"
      |fi
      |if [ -n "$FAKE_CLAUDE_INIT_DELAY" ]; then
      |  sleep "$FAKE_CLAUDE_INIT_DELAY"
      |fi
      |printf '%s\n' '{"type":"system","subtype":"init","apiKeySource":"none","model":"fake-model","tools":[],"permissionMode":"default","session_id":"session-1","cwd":"/tmp","claude_code_version":"test"}'
      |
      |if [ "$FAKE_CLAUDE_MODE" = "crash" ]; then
      |  printf '%s\n' 'fake CLI crashed' >&2
      |  exit 23
      |fi
      |
      |while IFS= read -r line; do
      |  if [ -n "$FAKE_CLAUDE_READ" ]; then
      |    printf '%s\n' "$line" >> "$FAKE_CLAUDE_READ"
      |  fi
      |  case "$line" in
      |    *'"subtype":"interrupt"'*)
      |      if [ "$FAKE_CLAUDE_MODE" != "no_response" ]; then
      |        request_id=$(printf '%s' "$line" | sed -n 's/.*"request_id":"\([^"]*\)".*/\1/p')
      |        printf '%s\n' "{\"type\":\"control_response\",\"response\":{\"subtype\":\"success\",\"request_id\":\"$request_id\",\"response\":{\"still_queued\":[\"queued-1\"]}}}"
      |      fi
      |      ;;
      |    *'"type":"user"'*)
      |      printf '%s\n' '{"type":"result","subtype":"success","result":"ok","total_cost_usd":0.0,"num_turns":1,"duration_ms":1,"is_error":false,"session_id":"session-1"}'
      |      ;;
      |  esac
      |done
      |""".stripMargin
}
