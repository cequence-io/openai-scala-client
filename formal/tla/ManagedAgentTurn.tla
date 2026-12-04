--------------------------- MODULE ManagedAgentTurn ---------------------------
(***************************************************************************)
(* One run of a managed-agent turn on the typed stream (anthropic-client,  *)
(* OpenAIAnthropicManagedAgentChatCompletionService:                       *)
(* createChatToolCompletionStreamed and turnEventSource): the session's    *)
(* SSE subscription is preflighted, the turn's events (a kickoff, or a     *)
(* resume's confirmations) are POSTed once it is open - the session        *)
(* delivers only to a live subscription - and the session is deleted once  *)
(* the turn finished, failed or was cancelled, but KEPT while paused for   *)
(* tool confirmation, and kept for a resume that can be retried (its POST  *)
(* failed, or its next pause could not be looked up).                      *)
(*                                                                         *)
(* Threads: the subscription's preflight, the POST (the `concurrently`     *)
(* task; `claimed` - a compare-and-set - decides whether it or the report  *)
(* "never sent" completes `sent`), the server's session, the stream (its   *)
(* end marker runs cleanupOnce and waits for it - the session goes BEFORE  *)
(* the stream completes, so a close() right after the last chunk cannot    *)
(* race it), the consumer (who may cancel), the onTerminate hook (it       *)
(* reports a POST that never went out, closes the subscription, starts     *)
(* cleanupOnce without waiting) and the cleanup (it waits for the POST's   *)
(* outcome, then deletes or keeps the session). A late subscription - one  *)
(* that opens after the run ended - is released (ws-client's preflight).   *)
(***************************************************************************)
EXTENDS Naturals, TLC

CONSTANTS
  Resuming   \* the turn resumes a paused session with decisions (else a new turn)

(*--algorithm ManagedAgentTurn
variables
  subscription = "none",       \* none | open | closed | released
  claimed = FALSE,             \* the AtomicBoolean: the POST or the report claims `sent`
  sent = "pending",            \* the promise: pending | ok | failed | notSent
  postSent = FALSE,            \* the POST went out ...
  postOpen = FALSE,            \* ... while the subscription was open
  postedAfterReport = FALSE,   \* ... after the run reported it never sent
  session = "idle",            \* what the session did with the events: idle | finished | paused | failed
  paused = FALSE,              \* the pause was resolved: the requests went out
  pauseUnresolved = FALSE,     \* the pause's calls could not be looked up
  cleaned = FALSE,             \* cleanupOnce's compare-and-set
  cleanupStarted = FALSE,
  deletes = 0,                 \* DELETE requests that went out
  runEnd = "running",          \* what the consumer saw: running | completed | failed | cancelled
  ended = FALSE;               \* the run terminated

process subscriber = "subscriber"
begin
P1: if ended then
      subscription := "released";     \* opened after the run ended: released
    else
      subscription := "open";
    end if;
end process;

process poster = "poster"
begin
Q1: await subscription /= "none";
    if subscription /= "open" \/ ended then
      goto QDone;                     \* the event stream never ran: no POST
    end if;
Q2: if ~claimed then                  \* claimed.compareAndSet(false, true)
      claimed := TRUE;
      postSent := TRUE;
      postOpen := subscription = "open";
      postedAfterReport := sent = "notSent";
    else
      goto QDone;
    end if;
Q3: either
      sent := "ok";
    or
      sent := "failed";               \* the kickoff / confirmations were not applied
    end either;
QDone: skip;
end process;

process server = "server"
begin
V1: either
      await sent = "ok";
      either
        session := "finished";
      or
        session := "paused";
      or
        session := "failed";          \* a terminal session.error
      end either;
    or
      await sent \in {"failed", "notSent"};
    end either;
end process;

process stream = "stream"
begin
T1: await ended \/ sent = "failed" \/
      (session \in {"finished", "paused", "failed"} /\ subscription = "open");
    if ended then
      goto TDone;
    elsif sent = "failed" \/ session = "failed" then
      goto TFail;                     \* the POST failed, or the session's error
    elsif session = "paused" then
      either
        paused := TRUE;               \* resolvePause: the requests go out
      or
        pauseUnresolved := TRUE;      \* the lookup failed: the stream fails
        goto TFail;
      end either;
    end if;
T2: if ~cleaned then                  \* the end marker: cleanupOnce, waited for
      cleaned := TRUE;
      cleanupStarted := TRUE;
T3:   await pc["cleaner"] = "Done";
    end if;
T4: if ~ended then
      runEnd := "completed";
      ended := TRUE;
    end if;
    goto TDone;
TFail: if ~ended then
      runEnd := "failed";
      ended := TRUE;
    end if;
TDone: skip;
end process;

process consumer = "consumer"
begin
C1: either
      skip;
    or
      await ~ended;
      runEnd := "cancelled";
      ended := TRUE;
    end either;
end process;

process terminator = "terminator"
begin
E1: await ended;                      \* onTerminate
E2: if ~claimed then                  \* nothing was sent: the cleanup must know
      claimed := TRUE;
      sent := "notSent";
    end if;
E3: if subscription = "open" then
      subscription := "closed";
    end if;
E4: if ~cleaned then                  \* cleanupOnce, not waited for
      cleaned := TRUE;
      cleanupStarted := TRUE;
    end if;
end process;

process cleaner = "cleaner"
begin
K1: await cleanupStarted;
K2: await sent /= "pending";          \* sent.future.transformWith
K3: if paused \/ (Resuming /\ (sent \in {"failed", "notSent"} \/ pauseUnresolved)) then
      skip;                           \* kept
    else
      deletes := deletes + 1;
    end if;
end process;

end algorithm; *)
\* BEGIN TRANSLATION
\* END TRANSLATION

Finished == \A self \in ProcSet : pc[self] = "Done"

\* the session is kept: paused, or a resume that can be retried
Kept == paused \/ (Resuming /\ (sent \in {"failed", "notSent"} \/ pauseUnresolved))

\* never deleted twice
DeleteOnce == deletes <= 1

\* every run settles its session: deleted exactly when it is not kept
SessionSettled == Finished => (IF Kept THEN deletes = 0 ELSE deletes = 1)

\* deleted only once the POST's outcome is known
DeleteAfterPostOutcome == deletes > 0 => sent /= "pending"

\* the turn's events go out only to a live subscription
PostAfterSubscribe == postSent => postOpen

\* no POST once the run reported it never sent one
NoPostAfterReport == ~postedAfterReport

\* a completed stream has settled its session already
SettledBeforeCompletion == runEnd = "completed" => pc["cleaner"] = "Done"

\* the subscription never outlives the run
SubscriptionReleased == Finished => subscription \in {"closed", "released"}
=============================================================================
