# Verification 🔬

[← back to the README](../README.md)

Beyond its tests, the library checks a few of its parts formally (since 2.1.0), as its HTTP layer
[ws-client](https://github.com/cequence-io/ws-client/blob/master/docs/verification.md) does. There are two layers:

- **TLA+ specs** (`formal/tla`), model-checked with TLC: the concurrent DESIGNS of the chat
  observer's streams and of a managed-agent turn. TLC checks every interleaving of the model's threads.
- **Lean proofs** (`formal/lean`) about three pure parts that guard against untrusted input. Each theorem holds for
  EVERY input: the quoting of untrusted text in the guardrail and re-ranking prompts, the encoding of caller-supplied
  ids in URL paths, and the naming of the decision adapters' questions.

The models are written by hand. Two checks tie them to the shipped code:

- **Pins.** `formal/pins.txt` records the SHA-256 of each modelled Scala member's tokens (white space and comments
  left out), and `sbt formalPins` fails as soon as one changed. Re-read the model and its proofs, then renew the pin
  with `sbt "formalPins --pin"`.
- **Conformance.** `sbt leanConformance` runs each Lean model and the shipped Scala on the same random inputs (20,000
  per piece by default) and requires identical outputs.

| Layer | Run | Scope |
|---|---|---|
| TLA+ (TLC) | `formal/tla/check.sh --fetch` (seconds; downloads the pinned TLA+ tools jar) | 2 specs, 4 configurations that must hold, 1 superseded design that must fail, 11 mutants that must be rejected |
| Lean 4 | `formal/lean/check.sh` (the toolchain is pinned in `lean-toolchain`; elan installs it) | 9 headline theorems; no `sorry`, no axiom beyond Lean's three |
| Conformance | `sbt leanConformance [cases <n>] [seed <n>] [only defuse,segment,question]`, after `check.sh` | the shipped Scala against the Lean models, case by case |
| Pins | `sbt formalPins` | 8 members |

CI runs all four in the job "Formal Verification".

## What is proved

### Quoting untrusted text (`QuotedText`)

A guardrail sends the user's message to its guard model between `<USER_MESSAGE>` tags, and a re-ranker sends each
passage between `<document>` tags. A tag inside the text is defused: `<` becomes `[`. Otherwise the text could close
its own quote and add "instructions" after it. The proofs (`OpenAIScalaProofs/QuotedText`) cover the following:

- `startsTag_iff`: the check `defuse` makes is exactly the scaladoc's definition of a tag start. That is `<`, spaces,
  an optional `/`, spaces, then a tag name in any ASCII case that no name character continues.
- `defuse_no_tag_start`: no tag starts anywhere in a defused text, whatever the text.
- `defuse_eq_self`: a text without a tag start is left exactly as it is.
- `quote_tags_exact`: the only tags of a quote are its own two, the opening one at the start and the closing one at
  the end.

**Found on the way:** until 2.1.0 `defuse` replaced only whole tags, and a replaced tag could join the text around it
into a new one. `</USER_MESSAGE x<USER_MESSAGE>>` became `</USER_MESSAGE x[USER_MESSAGE]>`, a closing tag, so the
text could close its own quote after all. The released 2.0.x and 1.7.x have this defect. `defuse` now defuses every
tag START, whether or not its `>` follows. It also recognizes Unicode spaces and zero-width characters between `<`,
`/` and the name, and treats any character that cannot continue the name as its end (`</USER_MESSAGE!`). Planting the
old behaviour back into the model makes the proof of `defuse_no_tag_start` fail.

Out of scope: a tag spelled with look-alike letters (a Cyrillic `Е`) or escaped (`&lt;`). A model may read either as a
tag.

### Ids in URL paths (`PathSegment`)

Every caller-supplied id or model name that goes into a REST path is encoded by `PathSegment`: RFC 3986 unreserved
characters, sub-delims, `:` and `@` stay literal, every other UTF-8 byte becomes `%XX`, and `""`, `.` and `..` are
refused. The proofs (`OpenAIScalaProofs/PathSegment`) cover the following:

- `percentDecode_segment`: a server's percent-decoding of the segment gives back exactly the id's UTF-8 bytes.
- `segment_confined`: the segment never contains `/`, `?`, `#` or `\`, so an id cannot reach another path segment,
  the query or the fragment.
- `segment_not_dot`: an encoded id is never a dot segment, neither as written nor after percent-decoding.

### Question names (`SchemaQuestions.questionName`)

The decision adapters ask one question per field of a JSON schema, named after the field's path. A `.` or `\` inside a
property name is escaped (issue #128). The proofs (`OpenAIScalaProofs/QuestionName`) cover the following:

- `parse_questionName`: reading a name back gives its path.
- `questionName_injective`: two distinct non-empty paths never share a name. The empty path is the one exception, and
  the planner never asks a question about it.

## What is model-checked

### One observation per streamed run (`ObserveStream.tla`)

`chatCompletionObserve` observes every run of a stream exactly once, whether it completed, failed or its consumer
cancelled it. Its observer is awaited by default. The spec models four threads: the stream's stages, the consumer (who
may cancel at any point), the `onTerminate` hook, and the observer. It checks:

- `AtMostOne`: never two observations of a run.
- `ObservationDelivered`: every run ends with exactly one observation whose observer finished.
- `Truthful`: an outcome says how the run ended.
- `ObservedBeforeEnd`: with `waitForObserver`, the consumer sees the end only after the observer finished.

**Found on the way:** the end observer ran as `AsyncStream.fromCall`'s call, which is cancelled (on ZIO, interrupted)
with the stream. A consumer that stopped while the observer ran, such as one that ends right after the last element,
interrupted it. The `onTerminate` hook then found the run claimed and did not observe it either, so the observation was
lost. TLC finds this in the configuration `ObserveStreamInterruptible`, kept as a record and expected to fail, and a
ZIO test (`ZioHttpNativeProvidersSpec`) reproduces it against the real adapter. The observer now runs as a
`guaranteeCase` hook, which is never interrupted. This defect was never released.

### A managed-agent turn (`ManagedAgentTurn.tla`)

The typed stream of an Anthropic managed-agent turn involves several parties:

- the session's SSE subscription, which is preflighted;
- the POST of the turn's events, sent once the subscription is open (the session delivers only to a live
  subscription);
- the server, the stream, the consumer, the `onTerminate` hook;
- the session cleanup.

For a new turn and for a resume, the spec checks:

- `SessionSettled`: the session is deleted exactly when it is not kept. It is kept while paused, and for a resume that
  can be retried.
- `DeleteOnce`: the session is never deleted twice.
- `DeleteAfterPostOutcome`: the session is deleted only once the POST's outcome is known.
- `PostAfterSubscribe`: the POST goes out only while the subscription is open.
- `NoPostAfterReport`: no POST goes out once the run reported that it never sent one.
- `SettledBeforeCompletion`: a completed stream has settled its session already, so a `close()` right after the last
  chunk cannot race the deletion.
- `SubscriptionReleased`: the subscription never outlives the run.

Each of these invariants but `DeleteOnce` has a mutant, a seeded bug that TLC must reject. `DeleteOnce` holds by
construction - one cleanup process, which runs once - and guards a later change to that design.

## Not covered

- **The links to the code.** The TLA+ specs model the designs, not the classes. They are tied to the code by review,
  by their pins, and by the tests of the same races (`ChatCompletionObserveAdapterSpec`, `ZioHttpNativeProvidersSpec`,
  `ManagedAgentToolApprovalWireSpec`). The Lean models are hand-written rather than extracted from the Scala (as
  ws-client does for its pure parts), and the conformance run samples the link between them and the code.
- **The models' scope.** Texts are Unicode scalar values, so a Java string with an unpaired surrogate is outside the
  models. The `QuotedText` model follows `java.util.regex` with ASCII-only case-insensitivity, as the shipped pattern
  does.
- **Not yet modelled.** The other concurrent designs: the OpenAI Agents adapter's pauses and cleanups, the retry
  engine's per-try timeouts, and the tool-approval loop. The Gemini decision codec's question keys are not proved
  either.
