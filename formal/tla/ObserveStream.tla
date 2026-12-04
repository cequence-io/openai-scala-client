---------------------------- MODULE ObserveStream ----------------------------
(***************************************************************************)
(* One run of a chat stream observed by                                    *)
(* OpenAIServiceAdapters.chatCompletionObserve (openai-core,               *)
(* ChatCompletionObserving.stream): ONE observation per run - when the     *)
(* provider's stream completed, failed or the consumer cancelled - and,    *)
(* with waitForObserver, the end signal reaches the consumer only after    *)
(* the observer finished.                                                  *)
(*                                                                         *)
(*   (defer(run).map(add) ++ observeEnd(Streamed)).recoverWith {           *)
(*     e => observeEnd(Failed(e)) ++ failed(e) }                           *)
(*   .onTerminate { Cancelled => if (claim) detached(Cancelled) }          *)
(*                                                                         *)
(* observeEnd is AsyncStream.fromCall over the claim (an AtomicBoolean's   *)
(* compare-and-set) and the observer. Four threads: the stream's stages,   *)
(* the consumer (who may cancel at any point), the onTerminate hook (after *)
(* a cancel; the neutral interpreter does not wait for the upstream) - and *)
(* the observer, a step of the stream's stage when waited for.             *)
(*                                                                         *)
(* Interruptible = TRUE is the design until the fix: fromCall's call is    *)
(* cancelled (on ZIO interrupted) with the stream, so a consumer that      *)
(* stopped while the observer ran interrupted it - and the hook found the  *)
(* run claimed: no observation (configuration                              *)
(* ObserveStreamInterruptible, expected to fail). The fix runs the         *)
(* observer as a guaranteeCase hook, which is never interrupted.           *)
(* A detached observer (waitForObserver = false, or the cancel hook's) is  *)
(* never interrupted either: it is done as it starts, for these           *)
(* properties.                                                             *)
(***************************************************************************)
EXTENDS Naturals, Sequences, FiniteSets, TLC

CONSTANTS
  N,              \* the elements the provider streams before it ends
  Wait,           \* waitForObserver
  Interruptible   \* the end observer is cancelled with the stream (the design until the fix)

(*--algorithm ObserveStream
variables
  claimed = FALSE,            \* the run's AtomicBoolean
  observations = <<>>,        \* every observation started: its outcome, and its state
  upstream = "streaming",     \* the provider's stream: streaming | ok | failed
  emitted = 0,
  cancelled = FALSE,          \* the consumer cancelled the run
  delivered = "none";         \* the end signal the consumer got: none | completed | failed

define
  DoneCount == Cardinality({i \in DOMAIN observations : observations[i].state = "done"})
end define;

process stream = "stream"
variables obs = 0;
begin
S1: while upstream = "streaming" do
      if cancelled then
        goto SDone;                       \* the run was cancelled while streaming
      end if;
S1e:  either
        await emitted < N;
        emitted := emitted + 1;           \* an element (reply.add)
      or
        upstream := "ok";                 \* the provider's stream completed
      or
        upstream := "failed";             \* it failed: recoverWith
      end either;
    end while;
S2: if cancelled then                     \* cancelled before observeEnd started
      goto SDone;
    end if;
S2c: if ~claimed then                     \* observed.compareAndSet(false, true)
      claimed := TRUE;
      observations := Append(observations,
        [outcome |-> IF upstream = "ok" THEN "Streamed" ELSE "Failed",
         state |-> IF Wait THEN "running" ELSE "done"]);
      obs := Len(observations);
    end if;
S3: if obs > 0 /\ Wait then               \* the observer, waited for in this stage
      either
        observations[obs].state := "done";
      or
        await Interruptible /\ cancelled; \* cancelled with the stream
        observations[obs].state := "interrupted";
        goto SDone;
      end either;
    end if;
S4: if ~cancelled then                    \* the end signal
      delivered := IF upstream = "ok" THEN "completed" ELSE "failed";
    end if;
SDone: skip;
end process;

process consumer = "consumer"
begin
C1: either
      skip;                               \* reads to the end
    or
      await delivered = "none";           \* stops before the end signal
      cancelled := TRUE;
    end either;
end process;

process cancelHook = "cancelHook"
begin
H1: either
      await cancelled;                    \* onTerminate(Cancelled)
      if ~claimed then
        claimed := TRUE;
        observations := Append(observations, [outcome |-> "Cancelled", state |-> "done"]);
      end if;
    or
      await delivered /= "none";          \* completed or failed: no cancel
    end either;
end process;

end algorithm; *)
\* BEGIN TRANSLATION
\* END TRANSLATION

Finished == \A self \in ProcSet : pc[self] = "Done"

\* never two observations of one run
AtMostOne == Len(observations) <= 1

\* every run ends with exactly one observation its observer finished
ObservationDelivered == Finished => DoneCount = 1

\* an observation says how the run ended
Truthful ==
  \A i \in DOMAIN observations :
    /\ observations[i].outcome = "Streamed" => upstream = "ok"
    /\ observations[i].outcome = "Failed" => upstream = "failed"
    /\ observations[i].outcome = "Cancelled" => cancelled

\* waited for: the consumer sees the end only after the observer finished
ObservedBeforeEnd == (Wait /\ delivered /= "none") => DoneCount = 1
=============================================================================
