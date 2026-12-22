# Changelog

## 2.2.0 (2026-12-22)

### Upgrade notes

- **Provider rules come with the `ChatProviderSettings` preset.** The generic chat service used to guess the provider
  from the model id; now each preset carries its provider's settings conversion
  (`ProviderSettings.settingsConversion`) and `OpenAIChatCompletionServiceFactory` applies it. A service built from a bare
  URL, or Amazon Ergo through `OpenAIServiceFactory.forBedrock`, therefore sends Mistral, Muse, MiniMax, SubQ, Ergo and
  Gemini settings as they are - pass the preset instead (`ChatProviderSettings.bedrock(region)` for Ergo).
- `ChatCompletionSettingsConversions` has OpenAI's rules only: the other providers' members (`mistralLarge4`, `muse`,
  `miniMaxM3`, `gemini`, `groq`, ...) are gone.
- `ProviderSettings` has two more fields, `settingsConversion` and `toolConversion` (neither converts by default).
- **Tools on Cerebras, Together and Meta**: a non-strict tool's nullable fields go out as optional ones with the
  presets (`ChatProviderSettings.cerebras` / `togetherAI` / `meta`), no longer for any service at those URLs.
- **ws-client 1.4.0**: every ws-client artifact on the classpath moves to 1.4.0 (one version for all of them, as
  before). On its pekko-http engine a stream answered with a redirect (3xx) now fails; its body used to be read as
  data. A download cancelled just as its response arrives no longer leaves the request open, and on the jdk engine with
  Java 16+ a stream cancelled before the response arrives aborts its request at once. See ws-client's
  [1.4.0 release notes](https://github.com/cequence-io/ws-client/releases/tag/v1.4.0).

### New

- **Presets with your own key, timeouts or engine**: `OpenAIChatCompletionServiceFactory(provider, apiKey, timeouts)`,
  `withEngine(engine, provider)` and `withEngine(engine, provider, apiKey)`, with `.withStreaming` too. The
  streams-only `OpenAIChatCompletionStreamedServiceFactory` takes presets as well.
- **Tools can be adapted like settings**: `chatCompletionInput(adaptMessages, adaptSettings, adaptTool)` and, streamed,
  `OpenAIChatCompletionIOConversionAdapter`'s `inputToolConversion`.
- **Reasoning from typed streams goes back next round**: `ReasoningMessage.fromChunks(chunks)` builds a typed
  stream's reasoning as a `ReasoningMessage` - put it before the assistant message, as a sync reply's
  `historyMessages` do. The Anthropic, Gemini, Vertex AI and Responses API typed streams now remember the reasoning
  they stream, so their service sends it back (on the same service only, as before). Until now a streamed round's
  reasoning was dropped, so the model reasoned afresh each round. Blocks are cut as the adapters
  remember them: thinking accumulates until its signature, a redacted block stands alone, other content ends an
  unsigned thought. The chat completions providers' streams are not covered.
- **The Responses API typed stream asks for the encrypted reasoning** (`include = ["reasoning.encrypted_content"]`),
  as a sync call already did - what lets an unstored round's reasoning go back.
- **New models** (`Models`): Meta's Muse Ember 1.1 (`muse-ember-1.1`, the Muse rules, strict `json_schema`),
  MiniMax-M4 (`MiniMax-M4`, OpenRouter `minimax/minimax-m4` - it always thinks: `reasoning_effort = none` is sent as
  `minimal`, `stop` / logprobs dropped), Google's Nano Banana 3 (`gemini-nano-banana-3`), SubQ Snap 1.3
  (`subq-snap-1.3` - the `DecisionProviderSettings.subq` default now) and, on OpenRouter, GLM 5.4, Qwen4 35B A3B and
  Step 5 (listed, not verified).
- **More new models** (`Models`, live 2026-12-22 unless noted): OpenAI's GPT-6.3 Astra (`gpt-6.3-astra` - GPT-6.2
  Astra's rules, routed by tier and minor) and the healthcare variants of GPT-6 Luna, 6.1 Terra and 6.3 Astra, plus
  GPT-Live-1.2 (Realtime only); Google's Gemini Helium (`gemini-helium`, also `gemini-4-helium` - the first Gemini 4
  model taking thinking levels MINIMAL and XHIGH, so both go out as asked), Gemini Decision 2 (`gemini-decision-2`, in
  `DecisionProviderSettings.gemini`'s listing), Lyria 4 and the Live / Transcribe 1 models (listed); Mistral 5 Flash /
  Nano (`mistral-5-flash`, `mistral-5-nano` - they always reason and take effort `low` / `high` / `max` only, so
  `none` / `minimal` go out as `low`, `medium` as `high`, `xhigh` as `max`; temperature is sent as 1 and logprobs
  dropped); SubQ Savant 1.5 (`subq-savant-1.5`, Savant 1.4's rules, also OpenRouter `subquadratic/subq-savant-1.5`);
  MiniMax-M4-Highspeed (M4's rules); Liquid d1.3 (`d1.3`); TypeSafe's Jev 1.16 (`jev-1.16.0`, `jev-preview` now - there
  is no 1.15); DeepSeek-V4.1-Flash-1214 on Together (`deepseek-ai/DeepSeek-V4.1-Flash-1214`) and OpenRouter. The ones
  that enforce a strict schema are in `models-supporting-json-schema`.
- **Native JSON schema for more models** (`models-supporting-json-schema`): the rest of Mistral's chat models
  (Medium 3.5, Small 4, Large 3, Ministral 3 / 8 / 14B, Magistral, Codestral, Mistral Code, Voxtral Small, the Vibe CLI
  models, with their aliases), Gemma 4 and Gemini Robotics-ER 2 on the Gemini API - each enforced a strict schema in 4 of
  4 live calls (2026-12-22), so the JSON helpers now ask them natively instead of putting the schema in the prompt. The
  Mistral-hosted GLM 5 / 5.3 aliases stay unlisted (one of four answers broke into runs of whitespace).
- **Claude Opus 5.6 and Sonnet 5.6** (`Models.anthropic.claude_opus_5_6` / `claude_sonnet_5_6`, on Bedrock
  `anthropic.claude-*-5-6` through the `global.` / `us.` profiles): thinking is adaptive only, effort low to max,
  128k output, no forced `tool_choice` (it goes out as `auto` plus an instruction, as on Fable 5.2) and no sampling
  parameters. They refuse every way of turning thinking off, so `reasoning_effort = none` goes out as adaptive thinking
  at effort `low`, with a warning. Strict `json_schema` works on the Claude API and, for Sonnet 5.6, on Bedrock. Opus
  5.6 on Bedrock needs an account whose data retention mode is not the default.
- **Carried thinking is checked against its prefix.** Anthropic binds a thinking block to everything before it (the
  system prompt, the tools and the earlier messages): on Opus / Sonnet 5.6 and Fable / Mythos 5.2 a block sent back
  after a changed prefix is a 400 ("Invalid `signature` in `thinking` block"). For those models the Anthropic adapter
  (Claude API, Bedrock, batches) remembers each block's prefix and leaves out, with a warning, the blocks whose prefix
  changed - e.g. after a round whose forced tool choice became a system instruction. Only the oldest blocks of a run
  are left out, never one between two that are kept, as the API requires. The other Claude models accept such a block
  and read it, so it is still sent there.

### Fixed

- **`contentHead` of a streamed chunk** is `None` for a chunk without choices. It threw "No choices in the chat
  completion response", which since 2.1.0 failed `stream.map(_.contentHead)` at the end of every OpenAI stream: its last
  chunk carries the usage only.
- **Vertex AI streamed rounds** sent no carried thoughts back (sync calls did).
- **Anthropic streamed thinking lost its signature.** The API starts a thinking block as
  `{"thinking": "", "signature": ""}`, and the stream took that start as the whole block, so the block rebuilt from it
  had no signature and was dropped. As a result a typed stream's thinking never went back next round, and a streamed
  `pause_turn` continuation left the thinking out of the turn it sent back (since 1.3.0).
- **Gemini's Nano Banana models** (`gemini-nano-banana-2.1`, `-3`) got no thinking config, so a `reasoning_effort` was
  ignored: they take thinking levels MINIMAL / MEDIUM / HIGH (`low` goes out as MINIMAL). Nano Banana 3 refuses any
  output limit (a 400), so `max_tokens` is dropped there with a warning.

## 2.1.0 (2026-12-04)

Native ZIO everywhere: every method of every service is also a lazy call (ws-client's `AsyncCall`), and the ZIO
views run those calls natively - OpenAI's whole API, Anthropic, Gemini, Vertex AI, Perplexity, the decision services,
every provider's OpenAI adapter, the adapters and wrappers, the guardrails and the helpers. On the zio-http engine a
call is the engine's own effect: interrupting the `Task` aborts the HTTP request, and the request runs in the calling
fiber. Needs ws-client 1.3.1.

### Upgrading from 2.0.1

- **`ImageURLContent(url, detail)`**: a second field (`detail: Option[ImageDetail] = None`) - a pattern
  `ImageURLContent(url)` needs a second binder.
- **The batch helpers** (`OpenAIChatCompletionBatchImplicits`) take any `OpenAIChatCompletionBatchService` (it was the
  compound with `OpenAIChatCompletionService`), and `createChatCompletionBatchWithJSON` fails its Future on duplicate
  custom ids instead of throwing on the caller's thread.
- **`FailoverPolicy`** has a last field, `timeLimit`; **`JsonSchema`** a new case, `Raw` - an exhaustive match on it
  needs a case.
- **`ModelId`, `NonOpenAIModelId` and `DecisionModelId` are deprecated** - use `Models` (below): the same ids, by maker
  and host - a constant's name without the prefix that names its object (`ModelId.gpt_6_2_sol` is
  `Models.openai.gpt_6_2_sol`, `NonOpenAIModelId.bedrock_claude_haiku_5_5` is `Models.bedrock.claude_haiku_5_5`; a retired
  model's is in its object's `graveyard` - `ModelId.gpt_3_5_turbo` is `Models.openai.graveyard.gpt_3_5_turbo` - and one
  scheduled for retirement keeps its place, still deprecated). The old objects stay as they were;
  new models are only in `Models`. A Fireworks id there is complete (`accounts/fireworks/models/...`) - drop a prefix
  you added to the old constant. OctoAI's ids (OctoML, shut down in 2024; current in `NonOpenAIModelId`) are all in
  `Models.octoML.graveyard`.
- **Structured output with a free-form object** (an object without properties that is not closed - a `Map` field,
  `{"type": "object"}`) goes without the schema on Anthropic, Gemini and Vertex AI, with a warning naming where: none
  of them can express one. Anthropic answered such a schema with a 400 (it takes only objects with
  `additionalProperties: false` - live 2026-12-03; an open object that names its properties is now closed instead), Gemini
  got a placeholder field (`_filler_field`) in its place, Vertex AI an object without properties. Gemini and Vertex AI
  still ask for JSON.
- **New default models**: `createImage` / `createImageEdit` default to `gpt-image-2.6-sunburst` (was `gpt-image-2`,
  shut down by OpenAI on 2027-02-10), `createAudioSpeech` to `tts-1-1106` (was `gpt-4o-mini-tts`, shut down on
  2027-01-06; OpenAI's successor is a Realtime model). `tts-1-1106` refuses the `ballad` and `verse` voices (a 400),
  ignores `instructions` and answers `stream_format = sse` with plain audio (live 2026-12-03) - set the model to
  `gpt-4o-mini-tts` to keep them until 2027-01-06. The fine-tuning default stays `gpt-4o-2024-08-06`: OpenAI takes no new training jobs after
  2026-12-15 and shuts every fine-tunable base model down on 2027-01-14.
- **`gemini-2.5-flash` / `gemini-2.5-pro` are deprecated** (`Models.google.graveyard`): Google shut them down on
  2026-12-01 and answers them with `gemini-3.5-flash-lite` / `gemini-3.8-flash`.
- **`ThinkingLevel.XHIGH`** (google-gemini-client): a new value - an exhaustive match on `ThinkingLevel` needs a case
  for it.
- **ws-client 1.3.1**: every ws-client artifact on the classpath moves to 1.3.1 (one version for all of them, as
  before). Its zio-http engine now has a Scala 3 artifact (3.3+). A JVM whose TLS cannot start (e.g. a hybrid-only
  `jdk.tls.namedGroups` on JDK 21 or older - see [Post-quantum TLS](docs/http-engine.md#post-quantum-tls)) fails each
  https request at once with "TLS cannot start in this JVM" (up to 1.3.0 Pekko HTTP exited the JVM and, on JDK 21,
  the jdk and Play WS engines hung); zio-http reports a failed TLS handshake as a `CequenceWSException` (Netty's
  `PrematureChannelClosureException` is its cause). See ws-client's
  [1.3.1 release notes](https://github.com/cequence-io/ws-client/releases/tag/v1.3.1).
- **The Future methods now run as calls.** The services' Future methods (OpenAI and every OpenAI-shaped service of
  the factories, Anthropic, Gemini, Vertex AI's batch predictions, Perplexity, the decision services, the provider
  adapters) are their call twin run as a Future. The request is now built and sent on the service's
  `ExecutionContext` right after the method returns, not on the calling thread - a test that reads what an engine
  received must wait for the Future first. A failure while preparing a request (e.g. a refused setting) fails the
  Future instead of being thrown. The decision service's `systemOne` still refuses a request synchronously
  (`IllegalArgumentException`, before any I/O); its `systemOneCall` fails the call instead.
- **New trait methods with defaults** (binary compatible for implementers): a `<name>Call` twin of every Future
  method of every service trait (OpenAI's services, Anthropic's nine, `GeminiService`,
  `VertexAIBatchPredictionService`, `SonarService`, `TypeSafeService`, `ClaudeAgentService`), plus
  `InputGuardrail.checkInputCall` / `OutputGuardrail.checkOutputCall`. Each default runs the Future method per run (a
  Future leaf); the library's implementations override them natively. An implementation of your own that derives a
  Future method from its call twin must override the twin, or the two recurse.
- **Mocked service traits**: a Mockito mock stubs the twins too - with `null`, since they are not abstract - and the
  adapters and wrappers now run the twins. Stub the twins you use, or answer them with the real method (Mockito's
  `CALLS_REAL_METHODS` for the non-abstract ones), so a twin runs the mocked Future method.
- **Wrappers**: the library's service wrappers and adapters forward the twins through ws-client's
  `ServiceWrapper.wrapCall` (`roundRobin`, `randomOrder`, `log`, `preAction`, `repackExceptions`,
  `parallelTakeFirst`, `retry`, the chat adapters, the merged `withStreaming` services), so a wrapped service keeps
  its calls native. A `ServiceWrapper` of your own written for 2.0 keeps working: its calls go through `wrap` (a
  Future leaf). `log` names a twin's call after its Future method.
- **The failover helpers' call twins** take a call callback: `filterModels: Option[Seq[String] =>
  AsyncCall[Seq[String]]]` on `createChatCompletionWithFailoverCall` / `...SettingsCall` and
  `createChatCompletionWithJSONCall` / `...FullResponseCall` (the Future helpers keep the Future callback).
- **Deprecated**: `chatCompletionIntercept` / `chatCompletionErrorIntercept` - use `chatCompletionObserve` (below). A
  failing intercept callback no longer fails the completion it intercepted (it is logged), and an error-intercept
  callback that throws no longer replaces the call's own error with its exception.
- **The ZIO views** run the twins (`ZIOConversions.call`), and a ZIO callback - a failover `filterModels`, a
  tool-approval decision - now runs in the calling fiber (it used to run on the view's runtime, as a Future). The
  helpers' retry delays and try limits run on ZIO's clock there. In a ZIO `Task` on the zio-http engine a try that
  exceeds `FailoverPolicy.attemptTimeout` is interrupted - its request aborted - and reports no `LateAnswer` /
  `LateFailure`; on a Future-based engine (jdk, Play, sttp, pekko-http) the try runs on and reports its late outcome,
  as before. `ZIO.fromFuture` is left only on endpoints the providers shut down (the Assistants API, `createEdit`,
  `createImageVariation`, Sonar's chat completions - all `@deprecated`).

### New

- **`Models`, one catalog of model ids** ([docs/models.md](docs/models.md)): every model by its maker
  (`Models.anthropic.claude_haiku_5_5`) and by the host whose API takes it - per maker too
  (`Models.anthropic.bedrock.claude_haiku_5_5`, `Models.bedrock.claude_haiku_5_5`, `Models.meta.openRouter.muse_wonder`) -
  and by kind (`Models.openai.embedding`, `Models.decision.jev`); plain `String`s. Each model is defined once, in a group
  trait mixed into every path. `Models.spec(id)` says what an id is (kinds, providers, deprecated, a host spelling's
  maker id), `Models.hostIds(id)` where it is hosted, `import Models.syntax._` adds `.bedrock` / `.openRouter` / ... to
  an id. The retired models are kept apart, in each provider's `graveyard` (`Models.openai.graveyard`,
  `Models.anthropic.bedrock.graveyard`); every other path lists the models still served - a model scheduled for
  retirement there is `@deprecated` with its date, and moves to the graveyard in the first minor release after it is
  shut down.
- **The chain's time limit** (`FailoverPolicy.timeLimit`): on the run's own clock - on ZIO ZIO's `Clock`, so a `TestClock`
  drives it; the try in flight cancelled (on zio-http aborted). Proved on ZIO with `TestClock` (`ZioFailoverClockSpec`),
  next to the backoff and `attemptTimeout`, which run on ZIO's `Clock` as well.
- **The batch flows as calls** - `createChatCompletionBatchAndWaitForResultsCall` / `createChatCompletionBatchWithJSONCall`,
  polling on the run's clock - and their **ZIO views** (`OpenAIChatCompletionExtraZIO`'s `OpenAIChatCompletionBatchImplicitsZIO`).
- **Schemas as written**: `JsonSchema.Raw(json)` for tool parameters and structured output (`$defs` / `$ref`, `oneOf`,
  `const`, `pattern`, ...) - sent as is where a provider takes JSON Schema, read into the provider's own form by Gemini's
  structured output and Vertex AI (local refs inlined, what is left out named); a `JsonSchemaDef` in the map form is no
  longer dropped by the Anthropic, Gemini and Vertex AI adapters (unless it holds a free-form object, above).
- **A neutral tool choice mode**: `settings.setToolChoice(ToolChoiceMode.Required | Disabled)` (`ToolChoiceSettingsOps`) -
  OpenAI's `required` / `none`, Anthropic's `any` / `none`, Gemini's and Vertex AI's `ANY` / `NONE`.
- **`ImageURLContent.detail`** (`auto` / `low` / `high`) for OpenAI's chat completions and Responses API.
- **The OpenAI-shaped stream reports usage**: `createChatCompletionStreamed` asks for it (`stream_options.include_usage`,
  as the typed stream did) unless `extra_params` set `stream_options`.

- **Lazy call twins** (`io.cequence.wsclient.stream.AsyncCall`) of every service method: nothing is sent until a call
  runs, every run is a new request; `toFuture` runs it anywhere, `toZIO` (`ZioInterop`) compiles it for ZIO. Also the
  helpers `createChatCompletionWithJSONCall` / `...FullResponseCall`, `createChatCompletionWithFailoverCall` /
  `...SettingsCall`, the decision routines `decideCall`, `rerankCall`, `rerankByCall`, and `assembledCall` on a typed
  stream (its fold as a call).
- **Downloads as calls** (ws-client's `execStreamDownloadCall`): on zio-http the status check and the body are native -
  interrupting the call before the body began aborts the request. Anthropic's `subscribeSessionEventsCall` is
  preflighted the same way.
- **Work outside ws-client is cancellable**: Vertex AI chat (Google's SDK - a cancelled call cancels its future), the
  S3 / GCS batch storage and Gemini's file upload / download (a cancelled call disconnects), the Claude agent's
  control requests (a cancelled call fails the pending request).
- **Streams that start with a call** run it natively: Gemini's prompt-cache step, the streamed guardrails' input and
  output checks, the Responses adapter's lookup of a paused run's calls, the tool-approval rounds, an Anthropic
  managed-agent turn's session creation and event subscription. The two agent adapters' sync calls (Anthropic Managed
  Agents, OpenAI's Agents API) are their turn stream's fold.
- **Tool approval with a call callback**: `createChatToolCompletionStreamedWithApprovalsCall(...)(decide: request =>
  AsyncCall[decision])` and `ToolApprovalLoop.withCalls`; the ZIO view's `Task` decision runs through it.
- **Observing chat calls**: `chatCompletionObserve(observer, waitForObserver)` (+ `...WithBatch`, and
  `OpenAIServiceAdapters.chatCompletionObserveWithStreaming` for both streams) - one `ChatCompletionObservation` per run
  with the messages, settings, tools, an outcome ADT (`Answered` / `ToolAnswered` with the tool calls, `Streamed` with
  the assembled reply, `Failed`, `Cancelled` - interrupted, timed out or cancelled by the consumer, with a stream's reply
  so far), the timings (a stream's time to first token) and a per-call context (`ObservationSettingsOps.setObservationContext`,
  never sent to a provider). The observer is a call - on ZIO it runs in the caller's fiber - never fails the observed
  call, and is waited for or started detached (a cancelled run's always detached - a timeout never waits for it).
- **Guardrails**: `ModelGuardrail` checks natively (its guard's call), and so do both guardrails adapters.
- **ZIO views** run the twins, inherited ones included (`OpenAICoreService` re-declares `createChatCompletion`), and a
  stream method's twin taking call callbacks; the generator refuses a Future method without a twin (the build fails).
  New: `DecisionServiceExtraZIO` - `decide` / `rerank` / `rerankBy` over a `TypeSafeServiceZIO`.
- **The retry / failover engine is one lazy call** (`RetryEngine.runCall`); the Future engine runs it over Future tries
  with the same semantics as before (a synchronous throw is not retried, a timed-out try reports late outcomes). The
  retry adapter retries a twin as a call.
- **SigV4 (Bedrock)**: the signing engine's calls are signed per run and keep the underlying engine's own call.

### New models

- **Gemini 4 Neon** (`Models.google.gemini_4_neon`, 2026-11-18): thinking levels LOW .. XHIGH (MINIMAL a 400);
  `ThinkingLevel.XHIGH` is new, and `reasoning_effort` `xhigh` / `max` go out as XHIGH on Neon and Hydrogen, which take it
  (HIGH elsewhere). Live: `Gemini4ArgonSmokeTest model=gemini-4-neon` 19 of 19.
- **Amazon Ergo 1.0** on Bedrock runtime (`Models.bedrock.global_amazon_ergo_1_0` / `us_amazon_ergo_1_0`, 2026-12-01):
  `reasoning_effort` `none` / `minimal` as `low`, temperature / top_p / penalties dropped (defaults only); strict
  json_schema. Live: `examples/bedrock/AmazonErgoSmokeTest` 6 of 6.
- **SubQ Savant** (`Models.subq.subq_savant_1_4` / `subq_savant_latest`, `ChatProviderSettings.subq`, 2026-12-02): a
  4M-token context, always reasoning (returned as thinking) - `reasoning_effort` `none` as `low`, a temperature as 1,
  logprobs / top_logprobs / logit_bias dropped (400s there); strict json_schema enforced. Live:
  `examples/subq/SubQSavantSmokeTest`.
- **OpenAI**: GPT-Live-1.1 (`Models.openai.gpt_live_1_1`, Realtime API) and the healthcare variants
  `gpt-6-astra-healthcare`, `gpt-6.1-sol-healthcare`, `gpt-6.2-astra-healthcare`, `gpt-6.2-sol-healthcare` - their base
  models' rules (live 2026-12-02), in `models-supporting-json-schema`.
- **Listed by the providers** (2026-12-03, constants only): Google's `gemini-4-live` / `-live-translate`,
  `gemini-omni-1.2-flash`, `gemini-nano-banana-2.1`, `genie-4`, Lyria 3 (`lyria-3-clip-preview` / `-pro-preview`);
  Mistral's GLM 5.4 (`zai-glm-5-4`, every `reasoning_effort` taken, in `models-supporting-json-schema`), OCR 3 and the
  Voxtral 3 transcription / TTS family; Meta's `muse-image-1.0`, `muse-voice-transcribe-1.0`, `sam-3.1`; xAI's
  `grok-imagine-video-1.5-lite`. MiniMax's remaining M2.x ids are in `Models.minimax.graveyard`.
- **On Together AI**, strict json_schema verified: Tencent's Hy4, Kimi K3.1 Pro, Inkling 2 Small.
- **Decision models**: Liquid's `d1.2`, `d1.2-ultra`, `d1.3-ultra` (direct, OpenRouter, Vercel), Microsoft-Decision-1.1,
  Base Labs' Bison-1 / Groundhog-1, Modaic's Mo, NACE's Drex Max v1.2 and Ant Digital's free LingDT Decision Fast - all
  in `models-supporting-json-schema`; every one reachable without credits answered live (2026-12-02).

### Fixed

- **Gemini 2.5 Flash / Pro tool loops** (in 2.0.x too, since Google's reroute of 2026-12-01): Google serves
  `gemini-2.5-flash` / `gemini-2.5-pro` with Gemini 3.5 Flash-Lite / 3.8 Flash now, which refuse a function call sent
  back without its thought signature (400). The adapter restored the signatures of the calls it handed out, but sent the
  placeholder for any other call (a history built elsewhere, a failover) only for 3+ ids - it does for these two now.
- **Guardrail and re-ranking prompts: quoted text could close its own quote** (security; in 2.0.x and 1.7.x too). Untrusted
  text goes to a guard model or a re-ranker between the prompt's tags (`<USER_MESSAGE>`, `<document>`), each tag inside it
  defused to `[...]`. Only whole tags were defused, and a defused tag could join the text around it into a new one:
  `</USER_MESSAGE x<USER_MESSAGE>>` became `</USER_MESSAGE x[USER_MESSAGE]>`, a closing tag. Now every tag START is
  defused (`[/USER_MESSAGE x...`), with Unicode spaces and zero-width characters between `<`, `/` and the name, and any
  character that cannot continue the name ending it - proved for every text (see Verification below).

### Verification

- **Formal verification** (`formal/`, [docs/verification.md](docs/verification.md)), run by CI's job "Formal Verification":
  TLA+ specs of the chat observer's streams and of a managed-agent turn (TLC: 4 configurations hold, the superseded
  observer design and 11 mutants are rejected), Lean 4 proofs that quoted untrusted text has no tags but the quote's
  own, that an id in a URL path can never leave its segment (nor be a dot segment) and decodes back to its bytes, and
  that distinct paths never share a decision question's name. The Lean models are checked against the shipped code on
  random cases (`sbt leanConformance`), and every modelled member is pinned (`sbt formalPins`). The observer spec found
  a stream's observation lost when its consumer stopped while the observer ran (it was cancelled with the stream) -
  fixed before release: the observer runs as a `guaranteeCase` hook.

### Tests

- `ZioHttpNativeCallsSpec` and `ZioHttpNativeProvidersSpec` (openai-zio): 0 bridges on the zio-http engine
  (`CallDiagnostics.counted`) for chat, a GPT-6 Astra tool call through the Responses route, the JSON helper, `decide`
  and `rerank`, OpenAI's other endpoints, Anthropic (direct and its OpenAI adapter), Gemini, Perplexity, a decision
  service, the chat and full-service adapters (`retry`, `roundRobin`, `log`, router, input, guardrails), the merged
  streamed service, both kinds of download, a managed-agent session subscription, Gemini's and a guarded typed stream,
  and a ZIO failover callback reading the caller's FiberRef; 1 on the JDK engine; interrupting a call aborts the
  request (a local server sees the connection close). `ToolApprovalZIOSpec`: a decision runs in the stream's fiber.
  The views' remaining `ZIO.fromFuture` hops count as bridges (`ZIOConversions.task` is a Future leaf).
  `ZioHttpNativeRoundTripSpec` runs on Scala 3.3 too.
- `ChatCompletionObserveAdapterSpec`, `CancellableCallsSpec`, `RetryServiceAdapterCallSpec` (core); `StreamedWrappersDelegationSpec` pins the wrappers'
  forwarding.
- The engine matrix runs on Scala 3.3 (`ci_matrix33`: zio-http into ZIO), and the Scala 3 consumer check runs a ZIO
  plain call on zio-http (0 bridges).
- Live: `ZioNativeCallsSmokeTest` (openai-examples-zio) - one call per provider and adapter on zio-http, 0 bridges
  each, and a chat interrupted mid-answer.

## 2.0.1 (2026-11-18)

OpenAI's GPT-6.2 Sol and Astra (also on Bedrock), two fixes on the Responses API path (multi-agent responses of
GPT-6.2 failed to parse; `verbosity` was dropped), and smaller javadoc jars.

### Upgrading from 2.0.0

New model ids and entries in the model rules and the `models-supporting-json-schema` list. On GPT-6.2 the client
leaves a request's `n` out (the API refuses it, even 1): a larger `n` is dropped with a warning and one choice comes
back.

`TextResponseConfig` (the Responses API's `text` object) has a new field, `verbosity: Option[Verbosity] = None`.
- Code compiled against 2.0.0 keeps working: the one-argument constructor, `apply` and `copy` are kept, the companion
  is still a `Function1` on Scala 2 (`opt.map(TextResponseConfig)`), a Scala 3 `Mirror` of the one-field class still
  builds one, and pattern matches run unchanged. Only an explicit `TextResponseConfig.unapply(x)` call on Scala 2 -
  and so a play-json `Json.format[TextResponseConfig]` of your own compiled against 2.0.0, when it writes - gets the
  new pair and fails (`ClassCastException`); recompile such code.
- In source, a one-argument pattern `case TextResponseConfig(format)` needs the second binder:
  `case TextResponseConfig(format, _)`.

### New models

- **GPT-6.2 Sol and Astra** (`ModelId.gpt_6_2_sol` / `gpt_6_2_astra`, Bedrock `bedrock_openai_gpt_6_2_sol` /
  `bedrock_openai_gpt_6_2_astra`; created 2026-11-02 / 2026-10-31, on OpenRouter since 2026-11-17; 1,050,000 context,
  Sol $2 / $10 and Astra $8 / $40 per 1M tokens): both follow the GPT-6 Astra rules - reasoning always on
  (`reasoning_effort` `none` / `minimal` sent as `low`, `max` as `xhigh` on chat completions and kept on the Responses
  API); on chat completions `temperature` / `top_p` are sent as 1 and the penalties as 0 (the only values accepted),
  logprobs, `stop` and `logit_bias` dropped; function tools through the Responses API. New in
  6.2: `n` is refused even at 1, so the client leaves it out (`ChatCompletionSettingsConversions.gpt6SingleChoice`, for
  every GPT-6 minor from 2 on), and `service_tier = flex` is refused on both APIs ("Use background=true with
  background_options.completion_window instead") - left to the API. Strict `json_schema` works (both ids and their
  Bedrock ids in `models-supporting-json-schema`). On Bedrock through the `us.` / `global.` inference profiles (the bare
  id is not on-demand). Live 2026-11-18: `examples/OpenAIConversionsAudit` 27 of 27 per model on OpenAI (it has `n`
  cases now); on Bedrock chat, effort `max`, tool calls and the JSON helper answered in us-east-1 and eu-central-1.

### Fixed

- **Multi-agent responses of GPT-6.2** failed to parse (`CequenceWSException: Unexpected JSON`) - `createModelResponse`
  with `multiAgent` and the chat adapter's sync calls with `setResponsesMultiAgent`. Their output also lists each
  subagent's task as a `user` message of `input_text` content, which the output reads (the model's messages:
  `output_text` / `refusal`) refused; such messages are now skipped, like output items of an unknown type. GPT-6.1 Sol
  never sent them; streams were not affected. Pinned by a recorded GPT-6.2 response and stream in
  `MultiAgentResponsesSpec`.
- **`verbosity` on the Responses API path** was dropped with a warning ("'verbosity' parameter is not supported") on
  every chat call the full service sends through the Responses API - tool calls of GPT-6 Astra and 6.1+ Sol, reasoning
  summaries, pro mode, multi-agent, the ultrafast tier. It is sent as `text.verbosity` now (new
  `TextResponseConfig.verbosity`, which `createModelResponse` takes too; an unknown verbosity echoed in a response
  reads as absent). The o-series and `gpt-5-search-api` take only `medium` there too, so another value is dropped with
  a warning, as on chat completions (live: o3 answers `low` / `high` with a 400 on both APIs). Perplexity's
  `agentAsOpenAI`, whose API has no `text.verbosity` and no text format but `json_schema`, gets a `text` object only
  for a JSON schema (verbosity dropped with a warning). Live 2026-11-18: GPT-6.2 Sol / Astra answered a tool-call
  request with `verbosity = low` in 937 / 845 characters, with `high` in 1,083 / 1,114.

### Build

- The javadoc jars keep one format per web font (`.woff2` / `.woff`, which every current browser reads) instead of
  three or four - about 30 MB less per release, the same Scaladoc pages on every Scala line (`project/JavadocJars`).

## 2.0.0 (2026-11-17)

The 1.x API without Akka. Calls go through any ws-client 1.2.2 engine - the JDK's `java.net.http` (`jdk`) by default,
with no actor system - and every stream is ws-client's backend-neutral `AsyncStream`: cold (nothing is sent until it
runs, every run is a new request), back-pressured, run on plain `Future`s or handed to Akka, Pekko, fs2 or ZIO with one
import, and native on an engine of that library (an Akka engine's stream comes back as its own `Source`, with no bridge).
No factory or helper takes a `Materializer`, an `ActorSystem` or an Akka `Scheduler`; retries, failover and polling wait
on ws-client's `AsyncScheduler`. The new `openai-scala-zio` module gives every service as ZIO `Task`s, `ZStream`s and
`ZLayer`s. logback is no longer a dependency. Also in it: everything in 1.7.1, released with it - Google's Gemini
Decisions API as a decision-model host, Claude Fable 5.2 and Mythos 5.2, Gemini 4 Carbon and Hydrogen, Muse Ember 1.0,
Perplexity's v1.3 deciders, SubQ Snap 1.2 and more decision models. The 1.x line (1.7.x, the
[`1.7.x` branch](https://github.com/cequence-io/openai-scala-client/tree/1.7.x)) stays on Akka; 2.x is developed on
[master](https://github.com/cequence-io/openai-scala-client/tree/master).

### ⚠️ Upgrading from 1.7.x

Not binary compatible with 1.7.x - recompile against 2.0.0. [Migrating to 2.0](docs/migration-2.0.md) has before / after
code for Futures-only, Akka, Pekko, fs2 and ZIO users and for implementers of the service traits.

**Source breaks**:
- Streams are ws-client's `AsyncStream[A]` (`io.cequence.wsclient.stream`) instead of Akka's `Source[A, NotUsed]`, on every
  streaming method: `OpenAIChatCompletionStreamedServiceExtra` (`createChatCompletionStreamed`,
  `createChatToolCompletionStreamed`, `createChatToolCompletionStreamedWithApprovals`, `createChatCompletionStreamedTyped`),
  `OpenAIStreamedServiceExtra` (`createCompletionStreamed`, `createModelResponseStreamed(Typed)`,
  `createAgentSessionStreamed`, `streamAgentSessionEvents`), the client-stream implicits (`...ViaResponses`),
  `AnthropicService` (`createMessageStreamed`, `createMessageStreamedEvents`),
  `AnthropicMessageBatchService.streamMessageBatchResults`, `AnthropicSessionService.streamSessionEvents`,
  `GeminiService.generateContentStreamed`, `SonarService` (`createChatCompletionStreamed` - still deprecated -,
  `createAgentResponseStreamed`, `resumeAgentResponseStream`) and `ClaudeAgentService.events`, and so on every adapter
  built on them. Run a stream on `Future`s (`runForeach`, `runFold`, `runToSeq`, `runHead`, `runLast`, `runDrain` - with
  an implicit `ExecutionContext`) or convert it (see "New features"). `import io.cequence.wsclient.stream.SourceConversions._`
  (ws-client-core-akka) lets 1.x code - `.runWith(sink)`, `.via(flow)`, a `Source`-typed value - compile unchanged.
- Downloads: `createAudioSpeech` and `getAgentSessionArtifactContent` return `Future[AsyncStream[Bytes]]`;
  `retrieveFileContentAsSource` (name kept), Anthropic's `downloadFile` and Perplexity's `downloadAgentResponseFile`
  return `Future[Option[AsyncStream[Bytes]]]` - all were `Source[ByteString, _]`. `Bytes` is ws-client's immutable byte
  chunk (`toArray`, `utf8String`); `.toByteStringSource` gives Akka's `Source[ByteString, NotUsed]`.
- Stream transformations are `AsyncPipe[A, B]` instead of `Flow[A, B, NotUsed]`: `ChatChunks.fromOpenAIChunks` /
  `fromResponseEvents` / `toOpenAIChunks`, Anthropic's `impl.toOpenAIChunks` / `toChatChunks`,
  `VertexAIChatChunks.toChatChunks`, `AgentSessionEvents.untilSettled`, `MessageConversions.filterOutToThinkEndFlow`
  (still deprecated), `StreamingConsts.framing`, `ServerSentEvents.jsonPayloads`, and the conversions taken by
  `OpenAIChatCompletionIOConversionAdapter` (`Option[AsyncPipe]`) and `OpenAIChatCompletionStreamedOutputConversionAdapter`.
  An Akka `Flow` converts with `.toAsyncPipe` (or implicitly with `SourceConversions._`) and runs natively on Akka.
  `AwsEventStreamBytesDecoder.flow` / `AwsEventStreamEventParser.flow` are now `.pipe`.
- `ChatChunk.assembleSink` is an `AsyncPipe[ChatChunk, AssembledChatCompletion]` - a one-element stream,
  `stream.via(assembleSink).runHead` - instead of a `Sink`; `ChatChunkSourceOps` (`texts`, `toolCalls`, ...,
  `assembled`) is `ChatChunkStreamOps`, on `AsyncStream[ChatChunk]`.
- `PathSegment.inSource`, `ToolApprovalSettingsOps.refusingDecisionsStream` and `ToolApprovalLoop.apply` take and return
  `AsyncStream`s.
- Bedrock signing: `SigningWSClientEngine(...)` has no `renderJson` parameter - it signs the body its underlying engine
  sends (`engine.renderJsonBody`, ws-client 1.2.0), on every engine - and `SigningStreamedWSClientEngine` streams through
  `execJsonAsyncStream` / `execRawAsyncStream` (no Akka `Source` methods).
- `ClassifiedStreamingWSClient`, the base of the streamed services, extends ws-client's
  `WSClientWithEngineAsyncStreamingBase` (was `WSClientWithEngineOutputStreamingBase`): its `execJsonStream` /
  `execRawStream` return `AsyncStream`s.
- `AnthropicSessionService` (so `AnthropicService`) has a new method, `subscribeSessionEvents(sessionId):
  Future[AsyncStream[SessionEventEnvelope]]` - an implementation of the trait adds it (see "Fixed").
- Akka, Play WS and ws-client's Akka modules are no longer on the classpath. Code that used them through this library -
  Akka itself, `StreamedEngineRegistry`, `PollingHelper`, `PlayJsonUtil`, `asSafeSource` - adds them itself or moves to the
  neutral ones: `WSClientEngineRegistry.outputStreamed`, `PollingHelperCore`, `engine.renderJsonBody`.
- openai-scala-guice: `ExecutionContextModule` replaces `AkkaModule`, `BaseOpenAIClientApp` has no `system` /
  `materializer`, and `application.conf`'s `blocking-dispatcher` is gone - `openai-scala-client.guice.threads` (default
  40) sizes the new pool, which `GuiceContainer.terminate()` shuts down.
- Scala 2.13: the artifacts are built with 2.13.18 (was 2.13.11); sbt 1.10+ then asks for a `scalaVersion` of at least
  2.13.18.

**Binary breaks** (source compatible unless the argument was passed explicitly):
- No `Materializer`: `agentsAsChatCompletion`, `OpenAIAgentsChatCompletionService` (constructor and `apply`),
  `AnthropicServiceFactory.managedAgentAsOpenAI` (both) and `managedAgentAsOpenAIWithAuthToken`,
  `OpenAIAnthropicManagedAgentChatCompletionService.apply`, `ClaudeAgentServiceFactory.startSession`, `parallelTakeFirst`,
  and `assembled` (an implicit `ExecutionContext` now).
- `akka.actor.Scheduler` is `io.cequence.wsclient.concurrent.AsyncScheduler` in every retry, failover, JSON-helper,
  batch-polling and TypeSafe-retry signature - `RetryHelpers` (`retryOnFailure`, `retryOnFailureOrFailover`), the `retry`
  adapters, `createChatCompletionWithFailover(Settings)`, `createChatCompletionWithJSON(FullResponse)`,
  `createChatCompletionBatchAndWaitForResults`, `createChatCompletionBatchWithJSON`, `TypeSafeServiceAdapters.retry` - and
  in `agentsAsChatCompletion` / `OpenAIAgentsChatCompletionService`. Its default (one daemon thread) is in implicit scope,
  so no caller needs one; an implicit Akka `Scheduler` left in scope is not used - `ActorSchedulers._`
  (ws-client-core-akka / -pekko) adapts it.
- The engine parameters of `AnthropicServiceFactory.withEngine` / `forBedrockMantleWithEngine` /
  `bedrockAsOpenAIWithEngine` / `bedrockAsOpenAIWithBatchSupportAndEngine`, `GeminiServiceFactory.withEngine` and
  `SonarServiceFactory.withEngine` are `WSClientEngine with WSClientOutputStreamCore` (were
  `... with WSClientOutputStreamExtraAkka`, a subtype - a 1.x engine still fits).

**Behavior changes**:
- Streams are cold. A 1.x stream from the Play engine sent its request when the method was called; an `AsyncStream`
  sends nothing until it runs and a new request on every run - so running the same stream value twice asks (and bills)
  twice, `assembled` after printing a stream asks again, and a stream that is never run sends nothing. The same holds for
  the work a stream starts: Bedrock signs per run, the streamed guardrails' input check, Gemini's system-message cache
  and the first request of Anthropic's `pause_turn` continuation run per run, and the Anthropic Managed Agents adapter
  creates its session per run (see "Fixed"). Cancelling a run aborts its request. The two exceptions: a download is a
  `Future` whose request is sent at the call - its body stream runs once - and the Claude agent client's `events` stays
  hot. The full table is in [Migrating to 2.0](docs/migration-2.0.md#streams-are-cold).
- The default HTTP engine is `jdk` (`java.net.http`, `ws-client-jdk`, a dependency of openai-core) instead of Play WS on
  Akka. It speaks HTTP/2 where the server offers it (`TransportSettings.httpVersion` pins a version), bounds a
  non-streamed call by `requestTimeout` including its body, fails a stream after `readTimeout` without data and ignores
  `pooledConnectionIdleTimeout`, builds multipart bodies in memory, ignores Play's `play.shaded.ahc.*` system properties,
  and drops the headers `java.net.http` sets itself (`Host`, `Connection`, `Content-Length`, `Expect`, `Upgrade`) from
  extra headers with a one-time warning. Any engine added to the classpath wins (the highest priority);
  `-Dws-client.engine=<id>` names one, and applies to the streamed services too - a non-streaming engine named there
  fails them.
- The streamed services run on the highest-priority engine that streams: next to `play-akka`, `play-pekko` or `sttp`,
  which serve non-streamed calls only, streams run on `jdk`. The OpenAI streamed factories' `withEngine` fail on a
  non-streaming engine with an `OpenAIScalaClientException` naming the engines that stream.
- logback-classic is no longer a dependency (it came with openai-core). The library logs through SLF4J only: add the
  binding of your choice - without one, nothing is logged.
- Retries, failover, batch polling and the Agents adapter's grace timer wait on `AsyncScheduler.default` (one daemon
  thread) unless another implicit `AsyncScheduler` is in scope (e.g. an actor system's, via `ActorSchedulers._`).
- `ClaudeAgentServiceFactory.startSession(settings)` takes only an implicit `ExecutionContext`. `events` stays hot: every
  run joins the live session with the `system`/`init` message replayed first, the slowest running consumer paces the
  others, and with none the events are read and dropped. An Akka consumer crosses one bridge, at the session's hub.
- Anthropic: a message call's betas go out as ONE comma-joined `anthropic-beta` header (was one header per beta), as
  the official SDKs send them - an HTTP stack may keep only one value of a repeated header (ws-client 1.2.0's zio-http
  engine kept the last).
- Perplexity's `downloadAgentResponseFile`: an error status fails without the request id (`x-request-id`) the other
  calls' exceptions carry.
- `OpenAIChatCompletionStreamedOutputConversionAdapter`: the message conversion must be 1:1 - a pipe that emits more than
  one element per input fails the stream (1.x zipped the elements out of step).
- Vertex AI streams read the SDK's blocking iterator on ws-client's blocking pool, one gRPC stream per run, closed when
  the run ends, fails or is cancelled.
- openai-scala-guice: the services' `ExecutionContext` is a fixed pool of 40 daemon threads (was the actor system's
  `blocking-dispatcher`, also 40 threads). `BaseOpenAIClientApp`'s `closeAndExit()` still returns at once and now
  starts a non-daemon thread that keeps the JVM running until the future completes, then closes the service and the pool
  and exits - 0, or 1 after a failure or a fatal error on the pool (in 1.x the actor system kept the JVM running, and
  exited it on a fatal error).
- On the default `jdk` engine nothing keeps the JVM running while a call is in flight: its threads are daemon threads,
  like those of the global `ExecutionContext` (Play WS's were not). A `main` that returns before its futures complete
  ends the program at once, with exit code 0 - wait for them first, in a plain `def main`: a Scala 3 `App` body runs in
  its object's initializer, where blocking hangs as soon as a callback touches the object.
- As in 1.7.1: the Perplexity decision preset defaults to `pplx-decider-v1.3` (was v1.2), the SubQ preset to
  `subq-snap-1.2` (was 1.1). A call that names its model is not affected.

### New features

- 🔥 **Backend-neutral streams** (`AsyncStream`, ws-client 1.2.0): one stream type for every service and engine - cold
  and re-runnable, back-pressured, one consumer per run (`AsyncBroadcastHub` fans out); a non-2xx status fails it with
  the provider's classified exception, SSE comments and blank frames are skipped, a frame over the cap fails it. Operators
  (`map`, `mapConcat`, `filter`, `collect`, `evalMap`, `stateful` / `statefulMapConcat`, `scan`, `fold`, `zipWithIndex`,
  `take`, `takeWhile`, `drop`, `concat` / `++`, `flatMapConcat`, `via`, `mapError`, `recover`, `recoverWith`,
  `onTerminate`, `guaranteeCase`, `concurrently`, `preflight`) and runs (`runForeach`, `runFold`, `runToSeq`, `runHead`,
  `runLast`, `runDrain`, `toPublisher`) need nothing but an `ExecutionContext`. See
  [AsyncStream](docs/streaming.md#asyncstream).
- 🔥 **Interop with one import** (each a ws-client 1.2.2 module): Akka (`ws-client-core-akka`,
  `import io.cequence.wsclient.stream.SourceInterop._` - `.toSource`, `.toByteStringSource`, `.toFlow`, back with
  `.toAsyncStream` / `.toAsyncPipe`), Pekko (`ws-client-core-pekko`, the same names), fs2 (`ws-client-fs2`,
  `Fs2Interop._` - `.toFs2[F]`), ZIO (`ws-client-zio`, `ZioInterop._` - `.toZStream`, `.toZByteStream`), any Reactive
  Streams consumer (`.toPublisher`, a `java.util.concurrent.Flow.Publisher`). A stream round-trips as itself: consumed in its engine's own library it is that
  engine's stream with the library's operators as native stages - `play-akka-stream` an Akka `Source`,
  `play-pekko-stream` / `pekko-http` a Pekko `Source`, `zio-http` a `ZStream` - with no bridge; a `jdk` stream crosses one
  bridge per HTTP response into Akka, Pekko, fs2 or ZIO, none on plain `Future`s. `SourceConversions._` /
  `Fs2Conversions._` / `ZioConversions._` add opt-in implicit conversions. See
  [Consuming a stream](docs/streaming.md#consuming-a-stream-akka-pekko-fs2-zio).
- 🔥 **Any ws-client engine**: `jdk` (the default, included - no actor system), `play-akka-stream` / `play-akka` (Akka),
  `play-pekko-stream` / `play-pekko` / `pekko-http` (Pekko; Scala 2.13 and 3.3+), `zio-http` (Scala 2.12 / 2.13) and
  `sttp` - the highest priority on the classpath is used, `ws-client.engine` names one, `withEngine` shares one across
  services and providers. `StreamingEngines` (openai-core) resolves a streaming engine (`outputStreamed(settings)`) or
  checks one (`require(engine)`). See [HTTP engines](docs/http-engine.md#choosing-an-engine).
- 🔥 **No actor system for timers**: retries, failover, batch polling and `parallelTakeFirst` need no `ActorSystem` or
  `Materializer`; `AsyncScheduler.fromExecutor(executor)` or `ActorSchedulers._` put a timer of your own in place of the
  default.
- 🔥 **`openai-scala-zio`** (Scala 2.12, 2.13 and 3.3+): ZIO views of every service, generated from the service traits -
  `Future[A]` as `Task[A]`, `AsyncStream[A]` as `ZStream[Any, Throwable, A]`, a download's body as
  `ZStream[Any, Throwable, Byte]`, callbacks as `A => Task[B]`. `OpenAIServiceZIO`, `OpenAIStreamedServiceZIO` (the merged
  sync + streamed service), the OpenAI service parts (chat completion, Responses, Agents, Decisions, graders, batches,
  the JSON / failover helpers), `AnthropicServiceZIO` and the other Anthropic services, `GeminiServiceZIO`,
  `VertexAIBatchPredictionServiceZIO`, `SonarServiceZIO`, `TypeSafeServiceZIO`, `ClaudeAgentServiceZIO`; each with
  `apply(service)`, a `layer(() => service)` that closes the service with its scope, and `layerFromZIO(effect)` building it
  with a ZIO effect (e.g. on an engine from the environment) - the last two only on the views of services that close. The provider modules are
  `provided` - add the ones you use. On the `zio-http` engine a service stream is the engine's own `ZStream`. See
  [ZIO services](docs/zio.md).
- Downloads are binary-safe on every engine (1.x needed a Play engine): an engine without output streaming serves the
  body as one chunk; a missing file is still `None`.
- A runnable setup per engine (unpublished example projects, one per stream library): `openai-examples-akka` (Play WS),
  `openai-examples-pekko` (Play WS and pekko-http), `openai-examples-fs2`, `openai-examples-zio` and
  `openai-examples-sttp`. [Engine by engine](docs/http-engine.md#engine-by-engine) lists what each engine gives you, and
  the migration guide has a [step-by-step](docs/migration-2.0.md#step-by-step) order. Every engine was checked live on
  the published artifacts before the release, on each Scala line it supports and on Java 11 and 17.

- **Google's Gemini Decisions API** (as in 1.7.1; `DecisionProviderSettings.gemini`, `gemini-decision-1`, launched
  2026-11-11): Google's decision model - noul, choice and score questions over text and images, up to 1,000 questions and
  262,144 tokens per request, $0.10 per 1M input tokens - on its own protocol (`DecisionProtocol.Gemini`, `POST
  v1beta/decisions`), mapped both ways, so every typesafe-client routine runs on it. Live 2026-11-16:
  `GeminiDecisionSmokeTest` 15 of 15.

### Dependencies

- ws-client 1.2.2 (from 1.1.5): `AsyncStream`, `AsyncScheduler`, binary-safe downloads, `TransportSettings.httpVersion`
  and the fs2 / ZIO interop modules (1.2.0); 1.2.2 finds engines, reads its configuration and builds the Akka / Pekko
  engines' actor systems through its own class loader when the thread's context class loader cannot see it (before, a
  factory on such a thread found no engine, or threw `ConfigException.BugOrBroken` on a thread without one); 1.2.1
  builds every class for Java 11 (1.2.0 shipped one for Java 17, which
  failed on JDK 11), keeps repeated request headers on zio-http and sttp, keeps one `Content-Type` on every engine (the
  last value: a call's own overrides the site's - on the Play engines the site's used to win) and gives failures without
  a message one from their cause chain (a refused jdk connection is still a `ConnectException`, now saying "cannot
  connect"). Every ws-client artifact on a classpath must have the same version. A stream's
  non-2xx failure is logged at DEBUG instead of ERROR (it still reaches the caller). On Scala 2.13 its Akka engines
  (`play-akka`, `play-akka-stream`) run Play WS 2.2.18 and need Java 11+.
- No Akka: openai-core depends on ws-client-core, ws-client-jdk, json-repair and scala-logging; no module depends on
  Akka, Play WS or ws-client's Akka modules any more. logback-classic is a test dependency only.
- `openai-scala-zio` depends on ws-client-zio (ZIO 2.1) and openai-scala-client-stream.

### New models

Also in 1.7.1:

- **Claude Fable 5.2** (`NonOpenAIModelId.claude_fable_5_2`, released 2026-11-09; Bedrock
  `bedrock_claude_fable_5_2` through the `global.` profile, on an AWS account whose data retention mode is not the
  default) and **Claude Mythos 5.2** (`claude_mythos_5_2` / `bedrock_claude_mythos_5_2`, for Anthropic's verification
  programs only - a 404 for other keys; not live-verified): Fable 5.1's API - adaptive thinking only, effort low..max, no
  sampling parameters, no forced `tool_choice` (sent as `auto` plus an instruction), 128k output. Fable 5.2 costs $8 /
  $40 per 1M tokens. In `models-supporting-json-schema` (the Bedrock ids not). Live 2026-11-09 on the Claude API:
  `ClaudeHaiku55SmokeTest model=claude-fable-5-2` passed 35 of 36 sections (the one failure: adaptive thinking skipped
  the first round of a tool loop).
- **Gemini 4 Carbon** (`NonOpenAIModelId.gemini_4_carbon`, 2026-11-10; 1M context): Argon's API - thinking levels LOW /
  MEDIUM / HIGH, penalties and `n` > 1 dropped. In `models-supporting-json-schema`. Live 2026-11-11:
  `Gemini4ArgonSmokeTest model=gemini-4-carbon` 19 of 19.
- **Muse Ember 1.0** (`NonOpenAIModelId.muse_ember_1_0`, OpenRouter `openrouter_muse_ember`; 2026-11-09, Meta's
  efficient execution model, 1M context): the Muse rules (`none` sent as `minimal`; `stop`, `logit_bias`, `logprobs` and
  `verbosity` dropped). In `models-supporting-json-schema`. Live 2026-11-11: `MuseSmokeTest target=meta
  models=muse-ember-1.0` 9 of 9.
- **Decision models on OpenRouter** (listed 2026-10-29 .. 11-10, in `models-supporting-json-schema`; not called - the
  test account has no credits, except Parallel's free tier): Baseten's `baseten/joey-1`, Morph's `morph/reflex`, NACE
  AI's `nace-ai/drex-max-finance` and Parallel's `parallel/decisions-fast:free` (`openrouter_*` constants). Parallel's
  answered a noul without criteria live but refuses the criteria form the client sends, so planned questions fail there.
- **Gemini 4 Hydrogen** (`NonOpenAIModelId.gemini_4_hydrogen`, 2026-11-12, the fast Gemini 4 model): Argon's API -
  thinking levels LOW / MEDIUM / HIGH. In `models-supporting-json-schema`. Live 2026-11-16: `Gemini4ArgonSmokeTest
  model=gemini-4-hydrogen` 19 of 19.
- **Perplexity Decider v1.3 / Flash v1.3** (2026-11-12, the Perplexity preset's default) and **SubQ Snap 1.2** (+
  `subq-snap-latest`, the SubQ preset's default). Live 2026-11-16.
- **More decision models on OpenRouter** (Google's Gemini Decision 1, HeyGen's Decision 1 + Turbo, Parallel's paid
  Decisions Fast, Perplexity's free v1.3 ids) **and Vercel AI Gateway** (Perplexity's v1.3 deciders, Gemini Decision 1,
  NACE AI's Drex Max v1.1, Parallel's Decisions Fast); **GPT Image 2.6** (`gpt_image_2_6_flare` / `_sunburst`).

### Fixed

- Bedrock streams decode each event-stream frame as UTF-8. They used the JVM's default charset, so on a JVM whose
  default is not UTF-8 (before JDK 18 on Windows, for instance) non-ASCII text came out garbled.
- The Anthropic Managed Agents adapter created a turn's session when the streaming method was called, so a stream that
  was never run left a session behind; the session is created when the stream runs.
- The Anthropic Managed Agents adapter sends a turn's kickoff or tool confirmations once its event stream is subscribed
  (the new `AnthropicSessionService.subscribeSessionEvents`): a session delivers only to a live subscription, and with
  cold streams the POST sent alongside the subscription could arrive first - the turn's events were lost and the stream
  failed ("closed before the turn ended"). Seen on the Play WS (Akka) engine.
- Claude agent client: when the CLI exited right after writing its `system`/`init` message, `ready` could fail with
  "Claude process exited before system/init" (the process's exit raced the reading of its output); readiness is now
  decided once the output was read to its end, and the session's own failure (its exit code and stderr) reaches
  `events`.
- Vertex AI's sync calls waited for the SDK's future with a blocking `get`, holding a thread of the JVM's common pool per
  call in flight; they complete from the SDK's callback now.
- The client config (`openai-scala-client.conf`, or the application's with `OPENAI_SCALA_CLIENT_USE_APP_CONFIG_FILE`) is
  read through the thread's context class loader only when that loader sees the library, else through the library's own
  (also the guice `ConfigModule`). On a pool thread of an in-process `sbt run` a factory failed with "API key is not
  defined" (that thread's loader cannot see the config file), and on a thread without a context class loader with
  `ConfigException.BugOrBroken`.

## 1.7.1 (2026-11-17)

New models on the 1.x line, released together with 2.0.0: Claude Fable 5.2 and Mythos 5.2, Gemini 4 Carbon and
Hydrogen, Muse Ember 1.0, Perplexity's v1.3 deciders, SubQ Snap 1.2 and more decision models - and Google's Gemini
Decisions API (Gemini Decision 1) as a decision-model host.

### Upgrading from 1.7.0

Binary compatible with 1.7.0: new model ids, a new decision protocol and provider preset, entries in the model rules and
the `models-supporting-json-schema` list - nothing removed or changed. The new protocol is a new case of the sealed
`DecisionProtocol`, `Gemini`: an exhaustive match on `DecisionProtocol` needs a case for it (the compiler warns
otherwise). Two presets have a new default model:

- `DecisionProviderSettings.perplexity` (`TypeSafeServiceFactory.perplexity*`): `pplx-decider-v1.3` (was v1.2).
- `DecisionProviderSettings.subq`: `subq-snap-1.2` (was 1.1).

A call that names its model is not affected.

### New features

- **Google's Gemini Decisions API** (`DecisionProviderSettings.gemini`, typesafe-client; `gemini-decision-1`, launched
  2026-11-11): Google's decision model - noul, choice and score questions over text and images, up to 1,000 questions
  and 262,144 tokens per request, $0.10 per 1M input tokens, output free. It speaks a protocol of its own
  (`DecisionProtocol.Gemini`: `POST v1beta/decisions`, the Gemini API key in `x-goog-api-key`), which the client maps
  both ways, so every routine runs on it - `systemOne`, `decide[T]`, re-ranking, the guardrails, the JSON-schema chat
  adapter and OpenAI's Decisions interface (`asOpenAIDecisions`). The state goes as Gemini's `input` (text, or content
  blocks with the images), question names the API refuses as keys (`[A-Za-z0-9_-]`, 1-64 characters - e.g. the JSON
  schema planner's `customer.vip`) as `q<n>`, the answers back by name; a bad key is a
  `TypeSafeScalaUnauthorizedException`, the token limit a `TypeSafeScalaTokenCountExceededException`. Live 2026-11-16:
  `examples/typesafe/GeminiDecisionSmokeTest`, 15 of 15 (~0.3-0.5 s per call; 200 questions in 0.7 s; a blue square
  0.90 blue / 0.11 red). Through OpenRouter and Vercel AI Gateway it is `google/gemini-decision-1` on System One.

### New models

- **Claude Fable 5.2** (`NonOpenAIModelId.claude_fable_5_2`, Bedrock `bedrock_claude_fable_5_2`; released and
  live-verified 2026-11-09 on the Claude API; $8 / $40 per MTok, 1M context, 128k output): Fable 5.1's API - adaptive
  thinking only (`enabled`, `disabled`, `between_tools`, `temperature` and assistant prefill are 400s), effort
  low..max, `json_schema` (in `models-supporting-json-schema`) and no forced `tool_choice` (`any` / `tool` are 400s,
  so the adapter sends `auto` with an instruction). Listed in every model rule explicitly - `claude-fable-5-1` is no
  substring of `claude-fable-5-2`. On Bedrock it runs through the `global.` inference profile (not on-demand) and needs
  an AWS account whose data retention mode is not the default (a 400 otherwise). **Claude Mythos 5.2**
  (`claude_mythos_5_2`, `bedrock_claude_mythos_5_2`) is the same model with fewer safeguards, for Anthropic's Cyber /
  Life Sciences verification programs only (a key outside them gets a 404); treated like Fable 5.2, not verified live.
- **Gemini 4 Carbon** (`NonOpenAIModelId.gemini_4_carbon`, 2026-11-10): Google's strongest reasoning model, above Argon;
  1M context; $4 / $20 per 1M tokens after the introductory period (ends 2026-11-30). It has Argon's API - thinking
  levels LOW / MEDIUM / HIGH (MINIMAL a 400), penalties and `n` > 1 refused (dropped with a warning), `json_schema`,
  function calling, Google Search, URL context and code execution - so the Gemini 4 rules cover it unchanged; in
  `models-supporting-json-schema`. Live 2026-11-11: `examples/googlegemini/Gemini4ArgonSmokeTest model=gemini-4-carbon`,
  19 of 19.
- **Muse Ember 1.0** (`NonOpenAIModelId.muse_ember_1_0` on the Meta Model API, `openrouter_muse_ember` =
  `meta/muse-ember`; 2026-11-09): the efficient execution model of the Muse family (sub-agents, tool calls, routing);
  1,048,576 context, 524,288 output, Standard mode only. The Muse rules now match `muse-ember` too: reasoning always
  on and private, effort minimal..max (`none` sent as `minimal`), `stop` / `logit_bias` / logprobs / `verbosity`
  dropped, `tool_choice` `"auto"` only, strict `json_schema` enforced (both ids in `models-supporting-json-schema`).
  Live 2026-11-11: `examples/meta/MuseSmokeTest target=meta models=muse-ember-1.0`, 9 of 9.
- **OpenRouter decision models** (`openrouter_baseten_joey_1`, `openrouter_morph_reflex`, `openrouter_drex_max_finance`,
  `openrouter_parallel_decisions_fast_free` in `NonOpenAIModelId` and `DecisionModelId`; listed 2026-10-29 .. 11-10, in
  `models-supporting-json-schema`): Baseten's Joey-1 (2B, text + image, 16k context), Morph's Reflex (text + image, 64k,
  the state prefix-cached across requests), NACE AI's Drex Max Finance (Drex Max tuned on invoices, receipts and
  statements; text + image, 262k) and Parallel's Decisions Fast (web-grounded: it researches the live web before it
  answers; text, 32k). Only Decisions Fast was called (the test account has no OpenRouter credits): live 2026-11-11 it
  answered a noul without criteria (0.95, 0.7 s) but refused one with `{yes, no}` criteria and a choice whose criteria
  are not a record, so the questions the client plans from a JSON schema (which carry criteria) fail there.

- **Gemini 4 Hydrogen** (`NonOpenAIModelId.gemini_4_hydrogen`, 2026-11-12): the fast model of the Gemini 4 family,
  1M input / 64k output tokens. Argon's API - thinking levels LOW / MEDIUM / HIGH (MINIMAL a 400) - so the Gemini 4
  rules cover it; in `models-supporting-json-schema`. Live 2026-11-16: `Gemini4ArgonSmokeTest
  model=gemini-4-hydrogen`, 19 of 19.
- **Perplexity Decider v1.3 and Flash v1.3** (`DecisionModelId.pplx_decider_v1_3` / `pplx_decider_flash_v1_3`,
  2026-11-12; v1.3 is the Perplexity preset's default now - see the upgrade notes); on OpenRouter the free
  `perplexity/pplx-decider-v1.3:free` / `-flash-v1.3:free`, on Vercel `perplexity/pplx-decider-v1.3` / `-flash-v1.3`.
  Live 2026-11-16 on all three hosts (`PerplexityDeciderSmokeTest`, all sections). Like v1.2 not in
  `models-supporting-json-schema` (a decision model takes questions, not a schema; the JSON helper's fallback works).
- **SubQ Snap 1.2** and the rolling `subq-snap-latest` (the SubQ preset's default is 1.2 now); in
  `models-supporting-json-schema`. Live 2026-11-16: `SubQSnapSmokeTest`, 11 of 11.
- **More decision models on OpenRouter** (listed 2026-11-06 .. 11-13, in `models-supporting-json-schema`; not called -
  the test account has no credits): Google's Gemini Decision 1, HeyGen's Decision 1 and Decision 1 Turbo, and
  Parallel's paid Decisions Fast (which, like its free tier, refuses the questions with criteria the client sends).
  **On Vercel AI Gateway**: Gemini Decision 1 (paid credits only), NACE AI's Drex Max v1.1 (answered on a free-tier team)
  and Parallel's Decisions Fast (the same refusal).
- **GPT Image 2.6** (`ModelId.gpt_image_2_6_flare` / `gpt_image_2_6_sunburst`).

### Fixed

- The README's installation snippets and version badge, and the Claude agent client's page, named older releases
  (1.6.0, 1.4.0).

## 1.7.0 (2026-11-06)

The 2026-10-19 - 2026-11-06 work since v1.6.0: tool loops keep the model's reasoning between rounds on every backend
that returns it (a provider-neutral `ReasoningMessage`); a failover policy - a time limit per try, a deadline, a stop
flag, parse retries - over one retry engine; derived JSON schemas with required, nullable `Option` fields
(`JsonSchema.AnyOf`) and `@JsonSchemaIgnore`; Gemini's URL context tool and Vertex AI's global, EU and US endpoints;
GPT-6.1 Terra, MiniMax-M3.1-Flash and Mistral-hosted GLM 5.3 Flash / DeepSeek V4.1 Flash 1017; Sarvam Prism, Bespoke
Labs' Nimble, Liquid's d1.1 and SubQ Snap 1.1 as decision models; and ws-client 1.1.5. Security fixes: an id is one URL
path segment, streamed guardrails check everything a reply releases, OpenAI-shaped streams leave out provider-executed
tool calls, the Claude CLI no longer loads a working directory's settings and hooks, and the HTTP engine keeps no
cookies and follows no redirects.

### ⚠️ Upgrading from 1.6.0

Not binary compatible with 1.6.0 - recompile against 1.7.0.

**Source breaks**:
- Vertex AI: the factories' `location` is an `Option[String]` (default `VERTEXAI_LOCATION`, which is now optional;
  none = `global`) - `location = "us-central1"` becomes `location = Some("us-central1")`.
- `JsonSchema` is a schema of one JSON type - the new `JsonSchema.Typed` (`Object`, `Array`, `String`, `Number`,
  `Integer`, `Boolean`, `Null`) - or a union, the new `JsonSchema.AnyOf(schemas, description)` (JSON Schema's `anyOf`).
  `type` moved from `JsonSchema` to `Typed` (a union has no single type): `schema.type` on a `JsonSchema` no longer
  compiles - match on `JsonSchema.Typed`. Code that walks `JsonSchema` values meets the new case. The reader takes
  `anyOf` as written and a `type` array as a union (one branch per type) - both used to fail; `oneOf` / `allOf` are
  still refused. Reading keeps only the keywords `JsonSchema` models (as it always did for a single type): a
  `JsonSchemaDef` read from JSON whose optional field is an `anyOf` / type array used to stay a raw map
  (`eitherJsonSchemaFormat`'s fallback) and kept every keyword - it is typed now, so e.g. a `format` or `pattern` in
  it is dropped. To pass a foreign schema on verbatim, keep it as the map form (`Right(Map)`). Live 2026-11-03, a
  strict union of two objects answered right through OpenAI (chat completions and the Responses API), the Claude API,
  Bedrock, Gemini (its own `anyOf`), Groq, Cerebras and Mistral; OpenAI refuses `anyOf` at a schema's root; a
  decision model takes only the nullable form.
- `ChatCompletionChoiceInfo` and `ChatToolCompletionChoiceInfo` have a new last field, `reasoning:
  Option[ReasoningMessage] = None` (a binary break; source compatible except for positional patterns). A chat
  completion's JSON choice gains `reasoning_blocks` when it carries reasoning.
- `BaseMessage` has a new subtype, `ReasoningMessage` (see "New features"). An exhaustive match on `BaseMessage` needs
  a case for it; the compiler warns about a missing one.

**Binary breaks** (source compatible - new parameters and fields with defaults): the failover helpers' `policy` and
`retryOnFailureOrFailover`'s `failoverLogLevel` (see "New features"), `jsonSchemaFor`'s `nullableOptions`, the Jev
factory methods' `longContext` (`TypeSafeServiceFactory`), `ClaudeAgentSettings.settingSources`,
`AnthropicOAuthProfileTokenProvider`'s `connectTimeout` / `refreshTimeout` / `lockWaitTimeout`, and Gemini's
`Candidate.urlContextMetadata` and `FunctionDeclaration.parametersJsonSchema`.

**Behavior changes**:
- TypeSafe: the factory's Jev (`TypeSafeServiceFactory()`, `withEngine(engine, ...)`, `asOpenAI(...)`) opts in to long
  context by default - every request carries `TypeSafe-Danger-Zone-Long-Context: true`, so a request may take 262,400
  input tokens instead of 33,024 per question / ~65.8k in all; `longContext = false` keeps the default limits. Live
  2026-10-22: a short request answers the same with or without the header, in the same time and for the same tokens.
  `TypeSafeServiceFactory(DecisionProviderSettings.typeSafe)` is unchanged (no header).
- GPT-6's always-reasoning rules (`isGpt6ReasoningAlwaysOn` - `none` sent as `low`, function tools Responses-only)
  go by tier now: GPT-6 Astra and GPT-6.1+ Sol. Every `gpt-6.<minor>` with a minor of 1 or more used to get them, so
  GPT-6.1 Terra - which takes `none` and tools with `none` on chat completions - lost its `none` and had its tool
  calls refused by chat-only services; a newer Luna or Terra gets the Sol / Luna rules too. `gpt6Tier` reads the tier.
- TypeSafe-client presets follow their hosts' new defaults: `DecisionProviderSettings.liquid` /
  `TypeSafeServiceFactory.liquid*` ask Liquid's d1.1 (was d1), `DecisionProviderSettings.subq` SubQ Snap 1.1 (was SubQ
  Snap Preview, still listed); pass `defaultModel` / a model per call for the old ones.
- Groq's `qwen/qwen3.8-27b` left `models-supporting-json-schema`: the JSON helpers ask it in JSON-object mode with the
  schema in the prompt. Groq lists it under strict structured outputs but does not constrain its decoding - live
  2026-10-22, strict `json_schema` failed 7-9 of 20 calls with a 400 `json_validate_failed` (free prose, broken JSON),
  through the client 10 of 20; JSON-object mode answered 66 of 66, through the client 20 of 20.
  `enforceMode = Some(json_schema)` still forces the native mode.
- MiniMax-M3 on MiniMax's chat API (`ChatProviderSettings.minimax` / `minimaxChina`): every request carries
  `reasoning_split: true` (unless `extra_params` set it), so the thinking comes back as the choice's `reasoning` and
  the typed stream's `Thinking` instead of `<think>...</think>` at the start of `content` - live 2026-11-02 M3 wrote it
  into the content without the flag, also in JSON mode, where the JSON helper (reading from the first `{`) could
  take a draft quoted in the thinking for the answer. `reasoning_effort = none` is sent as `thinking.type = disabled`
  (M3 accepts `none` and thinks anyway); a `thinking` of the caller's own wins. On M3 and M3.1-Flash `stop`,
  `logprobs` and `top_logprobs` are dropped with a warning - MiniMax accepts and ignores them (the text ran past the
  stop string, no logprobs came back).
- The JSON helpers (`createChatCompletionWithJSON` / `...FullResponse`) choose the JSON mode PER MODEL of a failover
  chain: each of `failoverModels` gets native `json_schema` or JSON-object mode (the schema appended to the prompt) by
  its own id (`jsonSchemaModels` / `enforceMode` / `models-supporting-json-schema`). Every failover model used to
  inherit the first model's choice - `json_schema` sent to a model that does not take it, or the schema in the prompt
  of one that does. A failover model's request is prepared only when the chain reaches it; one that cannot be prepared
  (e.g. a deprecated `MessageSpec` as the last message, which JSON-object mode cannot append the schema to) fails
  that model's try and the chain moves on. The reply is parsed per try now (see "Failover policy" below); by default a
  parse failure still fails the call with the `OpenAIScalaJsonParseException`, without failover. A refused
  `enforceMode = Some(text)` fails the returned Future instead of throwing (still before `filterModels` runs).
- Derived JSON schemas (`jsonSchemaFor[T]`, `JsonSchemaOf[T]`, the JSON helpers' inferred schema, `decide[T]`):
  - an `Option` (or `java.util.Optional`) field is REQUIRED and may be null - `JsonSchema.Nullable(inner)`, a union of
    the schema and `Null` (see `JsonSchema.AnyOf` below), written as `{"anyOf": [<inner>, {"type": "null"}],
    "description": ...}` - instead of its type left out of `required`. A
    class with optional fields now takes OpenAI's strict mode (the inferred schema is `strict = true` for it), and the
    model answers `null` for a missing value (`Json.format` reads it as `None`). `jsonSchemaFor(nullableOptions =
    false)` derives the old shape; an `explicitTypes` schema of an `Option` field is made nullable too. Measured
    2026-11-03 (strict `json_schema` responses, a null and a value per field kind): OpenAI, Anthropic, Gemini's OpenAI
    endpoint, Mistral, Groq, Fireworks, Together, Cerebras, xAI and Meta take and honour the `anyOf` form (in tool
    parameters some hosts do not - see the function tools entry below) - the
    shorter `"type": [<t>, "null"]` is a 400 on Anthropic next to an `enum`, and an `enum` without `null` forces a
    value on OpenAI, Groq, Fireworks, Cerebras and xAI; OpenAPI's `nullable: true` (not JSON Schema) is a 400 on
    Anthropic and Cerebras and ignored by OpenAI, Fireworks, Together, xAI and Meta. The native Gemini and Vertex AI
    adapters send an `Option` field as its type with `nullable: true` (Gemini answered an `anyOf` null branch with ""
    or "None"; with `nullable` 2.5 Flash and `gemini-flash-latest` answered null for every missing value, where the
    old not-required form got placeholders such as "null" from 2.5 Flash - only 2.5 Flash-Lite still sometimes fills
    a missing optional OBJECT with one); the decision-model planner asks the field as its type.
  - a sealed trait's case objects keep their DECLARATION order when each level of the hierarchy is declared in one
    object (typically the trait's companion) - they were sorted by name; case objects at a package's top level stay
    sorted on both Scala versions (Scala 2's runtime reflection cannot see their order).
- Mistral Large 4 (`mistral-large-4` / `-4-0`): `reasoning_effort` `none` / `minimal` go out as `low`, `low` / `medium`
  as they are, `xhigh` / `max` as `high`. Mistral changed the model's accepted values to `low` / `medium` / `high`
  (re-probed 2026-11-03; it took only `none` / `high` in October), so the `none` the library sent for `none` /
  `minimal` was a 400 and `low` / `medium` were raised to `high`. Large 4 always reasons now. Medium 3.5 and Small 4
  still take `none` / `high`.
- Function tools with derived parameters (`FunctionTool(parameters = jsonSchemaFor[T]())`):
  - a NON-strict tool on the chat completions API sends its parameters as given (an `Option` field required and
    nullable), except to Cerebras, Together and Meta's Model API, which get the `Option` fields the pre-1.7.0 way - their
    type, not required (`JsonSchema.optionalFields`). Measured 2026-11-03, 6 calls per form on a derived schema: those
    three mishandle a nullable union in tool parameters (Cerebras / Together gpt-oss-120b sent a nullable object as a
    string - 3 and 1 of 6 right, Together also 500s; Meta Muse sent top-level nullable parameters as the string "null"
    - 3 of 6) and answered 6 of 6 with the optional form, while the others need the nullable form (Groq 6 vs 1 - its
    tool-call validator 400s a null for an optional field -, Fireworks 6 vs 0, xAI 6 vs 4, Mistral 6 vs 5, OpenAI 6 vs
    6). A strict tool keeps the required + nullable form, closed (see Fixed);
  - Gemini gets a tool's parameters as a JSON Schema (`FunctionDeclaration.parametersJsonSchema`, new) instead of its
    OpenAPI schema: live 2026-11-03 the optional fields came back null on 2.5 Flash, 2.5 Flash-Lite, 3.8 Flash and
    `gemini-flash-latest` in 24 of 24 calls, where the OpenAPI form with `nullable: true` got placeholders ("normal", 0,
    "") from 2.5 Flash-Lite every time and from 2.5 Flash 1 in 3. JSON responses keep the OpenAPI `responseSchema`
    (both forms answered 24 of 24). Vertex AI's tools are unchanged (not measured - no access).
- claude-agent-client: the CLI is started with `--setting-sources user` (new `ClaudeAgentSettings.settingSources`,
  default `Some(Seq("user"))`), so it no longer loads anything the working directory brings: `.claude/settings.json` /
  `settings.local.json` (hooks, permission rules, environment - the hooks ran host commands at session start,
  outside the tool-permission callback: security fix), and also the project's memory (`CLAUDE.md`,
  `.claude/CLAUDE.md`, `CLAUDE.local.md`, `.claude/rules/`), skills, slash commands and subagents (`.claude/skills`,
  `commands`, `agents` - checked with the CLI 2.1.310). An agent that relied on the repository's CLAUDE.md or its
  project subagents needs `settingSources = Some(Seq("user", "project"))` (`"local"` for `CLAUDE.local.md`), or
  `None` for the old behaviour (every source) - only for a trusted `cwd`.
- Resource ids and model names are one URL path segment now (new `io.cequence.openaiscala.service.PathSegment`):
  every id a service puts into a REST path (OpenAI incl. Agents and Responses, Anthropic incl. Bedrock invoke,
  Gemini, Perplexity, Vertex AI batch) is percent-encoded - `/`, `?`, `#`, `%`, whitespace, non-ASCII; `:` and `@`
  stay literal - and an empty, `.` or `..` id fails the call - its Future or stream, never a synchronous throw, so
  `.recover`, `Future.traverse` and the retry adapter handle it - with an `IllegalArgumentException` before any I/O.
  Raw, an id such
  as `../../vs_other` or `x?a=b` (forwarded from a less-trusted source) addressed another resource or endpoint with the
  integrator's key (security fix). An id that relied on a raw `/` (e.g. a slash-separated model id in `retrieveModel`
  on an OpenAI-compatible host) now goes out as `%2F`, as OpenAI's own SDK sends it.
- OpenAI-shaped streams (`createChatCompletionStreamed` over the Responses / Agents adapters and the full streamed
  service) omit provider-executed tool calls (hosted MCP, multi-agent delegation, hosted shell / code interpreter /
  web search): they came out as client `tool_calls`, which a consumer would try to run and answer. The typed stream
  still carries them (`ToolCall(serverSide = true)`).
- A chat completions reply's `reasoning_content` / `reasoning` (and Mistral's thinking chunks) is read into the choice's
  `reasoning`, and sent back on the next round to the same base URL and credentials when the history carries it (see
  "New features").
- Vertex AI tool replies no longer put thought summaries into the answer text.
- The full `OpenAIService` sends a chat call that carries `setResponsesReasoningSummary(true)` for an OpenAI reasoning
  model (GPT-5.x except `gpt-5-search-api`, GPT-6, the o-series; Bedrock ids too) through the Responses API - sync,
  tools and both streams. Until now the flag counted only on a typed stream that already went there; elsewhere it was
  dropped. A chat-only service still ignores it.
- Sync tool and chat completions through the Responses API adapter (`store = false`) on OpenAI's reasoning models ask
  for `include = ["reasoning.encrypted_content"]`. A reply that reasoned is bigger by its encrypted reasoning: live,
  1-8k characters per item on GPT-6, up to 63k on gpt-5.4-mini at effort high.
- ws-client 1.1.5 (from 1.1.3; security hardening - 1.1.4, then 1.1.5):
  - Query parameters are percent-encoded (1.1.5). The Play engine put parameter keys and values into the URL as they
    were: a `#` cut the query off, `&` and `=` split a value, and `+` read as a space - e.g. a pagination token or a
    cursor with such characters. A query written into the endpoint itself is still sent byte for byte.
  - A proxy's reply to `CONNECT` other than 200 fails the request (1.1.5). It used to be taken as the HTTPS site's own
    response, so a proxy - or anyone on the plain-HTTP hop to it - could answer for the site.
  - A response that does not match its expected JSON fails with a short excerpt of it (at most 500 characters, 1.1.5).
    The error used to carry the whole value pretty-printed twice, which for a large response could exhaust the heap.
  - Live 2026-11-06 with 1.1.5: `ProviderConnectivitySmokeTest` listed, chatted and streamed through 22 hosts with no
    TLS or connection failure; Bedrock's batch listing paged with a token holding `+`, `/` and `=` (its signed query
    goes out as written); Gemini's model listing paged one model at a time.
  - The Play engine keeps no cookie jar: it used to keep ONE cookie store per engine, so on a shared engine
    (`withEngine`) a `Set-Cookie` that one provider or tenant received was sent on later requests of every other
    service with a matching host. `Set-Cookie` still shows up in the response headers, but nothing is stored or
    replayed.
  - Redirects are never followed, even when `-Dplay.shaded.ahc.org.asynchttpclient.followRedirect=true` is set. A
    followed redirect re-sent the body and the auth headers (`Authorization`, `x-api-key`) to whatever host the
    redirect named.
  - A response whose decompressed body exceeds 256 MiB fails with a `DecompressionException` instead of exhausting
    the heap. The limit is set with `play.shaded.ahc.org.asynchttpclient.maxDecompressedResponseSize`.
  - On Scala 3, streams arrive incrementally. They used to be buffered whole before the first chunk came out.
  - Scala 2.12 now gets Akka 2.6.20 (it was 2.6.1, whose POM pulled protobuf-java 3.10.0). Akka refuses mixed
    versions, so a 2.12 project that pins other Akka modules (`akka-actor-typed`, `akka-slf4j`, testkits) at 2.6.1
    must move them to 2.6.20.

### New features

- **`@JsonSchemaIgnore`** (`io.cequence.openaiscala.domain`) leaves a case class field out of a derived JSON schema - a
  field your code sets, never asked of the model. It must be an `Option` or have a default value, else the derivation
  refuses it (Scala 2 when called, Scala 3 at compile time); a default needs `Json.using[Json.WithDefaultValues]` to
  read the answer back.
- **Failover policy**: the failover helpers (`createChatCompletionWithFailover`, `...WithFailoverSettings`,
  `createChatCompletionWithJSON`, `...WithJSONFullResponse`) take a last parameter `policy: FailoverPolicy`
  (`io.cequence.openaiscala.service`); `FailoverPolicy.default` changes nothing.
  - `attemptTimeout` limits ONE try. A try over it is abandoned and the chain fails over at once - never retried on
    the same model (`OpenAIScalaAttemptTimeoutException` - deliberately not retryable and not a timeout subtype, so a
    retry around the whole call does not run the chain again while the abandoned calls still run) - while transient
    errors keep the `maxRetries` ladder.
  - `deadline` (no new try once overdue; the time left caps a try's limit) and `shouldStop` (checked before every
    try, also after a backoff sleep) stop the chain with `OpenAIScalaChainStoppedException` (not retryable;
    `byDeadline`, `attempts`, the last error as its cause).
  - `parseRetries` asks the same model again after an unparseable JSON answer, `failoverOnParseError` then moves on
    to the next model.
  - `onAttempt` sees every try - `AttemptInfo(requestedModel, modelIndex, tryNumber, kind)` and its outcome
    (`Answered`, `Unparseable`, `Failed`, `TimedOut`, then `LateAnswer` / `LateFailure` when an abandoned call lands -
    billed, with its usage); it may be called concurrently. `wrapAttempt` wraps every raw call (an in-flight counter
    sees an abandoned call until it lands). `finalError` picks the error of a chain that ran out of models
    (`FailoverPolicy.lastError` by default, `tokenCountExceededFirst`).
  - `failoverLogLevel` (`Throwable => FailoverLogLevel` - `Error` / `Warn` / `Info` / `Debug`) sets the level of the
    "Initiating failover" line and of the final "No more failover inputs" one per error; only `Error` logs the stack
    trace. A guard that rules a model out for a request throws the new `OpenAIScalaModelSkippedException(message,
    model)` - from `wrapAttempt` or a decorating service: the chain fails over at once, never retries it on the same
    model (even with `retryOnAnyError`) and logs it at WARN by default (`FailoverLogLevel.default`); map your own
    exceptions to a level with a partial function falling back to the default.
  - One retry engine (core, private) now runs `retryOnFailure` (and so the retry adapters), `retryOnFailureOrFailover`
    and the failover helpers - the retry ladder is implemented once. `retryOnFailure` behaves exactly as before
    (pinned by the unchanged `RetryHelpersSpec`); `retryOnFailureOrFailover` takes the same `failoverLogLevel` as a
    new last parameter, and its failover line no longer doubles a trailing period ("X failed. after retries!").
  - Pinned by `FailoverPolicySpec`; live 2026-11-02 `examples/FailoverPolicySmokeTest`, 4 of 4: gpt-5.4 at effort
    xhigh abandoned after 4 s, gpt-5.4-mini answered, the abandoned call's late answer (264 output tokens) reached the
    listener; a JSON chain over a missing model; the stop flag (no call); a 1.5 s deadline; a guard skipping the
    first model.
- Tool loops keep the model's reasoning between rounds, on every backend that returns it.
  - Every adapter reads its provider's reasoning into the reply as the new provider-neutral message type
    `ReasoningMessage(blocks)` - `choice.reasoning`, `response.reasoningMessage` for the first choice. A
    `ReasoningBlock` is one case class whose fields are set as the provider returned them: `id` / `summary` /
    `encrypted` (+ `text`) for a Responses API reasoning item, `text` + `signature` for Anthropic thinking and Gemini /
    Vertex AI thoughts, `encrypted` alone for Anthropic redacted thinking, `text` + `field` for a chat completions
    `reasoning_content` / `reasoning` or Mistral's thinking chunks. `reasoningMessage.text` gives the readable reasoning.
  - `response.historyMessages` gives the messages to append: the `ReasoningMessage`, then the assistant message.
  - The next round converts it back to the provider's form and sends it before the reply: reasoning items (Responses
    API), thinking blocks opening the assistant turn (Anthropic), thought parts opening the model turn (Gemini, Vertex
    AI), the field it came in or a thinking chunk (chat completions).
  - Only the service that returned the reasoning sends it back (a Responses / Anthropic / Gemini / Vertex AI service
    instance; for the chat completions API, its base URL and credentials - `ProducedReasoning`, the last 16,384
    blocks). Reasoning is bound to the provider and account that made it (live 2026-10-26: OpenAI's encrypted reasoning
    is a 400 "invalid encrypted reasoning" on Bedrock, Bedrock's a 400 `invalid_encrypted_content` on OpenAI). Another
    model on the same service is fine (live 2026-10-25: GPT-6 Luna, 6.1 Sol and 5.4-mini on OpenAI; Luna and Sol on
    Bedrock, across the `us.` / `global.` profiles; live 2026-10-26: Claude Sonnet 5.5 and Opus 5.5 read Haiku 5.5's
    thinking, Haiku 5.5 reads Haiku 4.5's, Haiku 4.5 ignores 5.5's - nothing is refused, not even by a round with
    thinking turned off). Every other backend leaves it out, so a history survives a
    failover.
  - The Responses API adapter (`store = false`) asks OpenAI's reasoning models for their reasoning encrypted
    (`include = ["reasoning.encrypted_content"]`); a stateless request leaves out an item without encrypted content.
  - Readable reasoning from OpenAI's models on sync calls: `setResponsesReasoningSummary()` asks for reasoning
    summaries - the reply's `reasoningMessage.text` - also without a `reasoning_effort` (the model's default effort).
    Before, only the typed stream asked (by default, whenever `reasoning_effort` is set); sync replies carried the
    encrypted reasoning only. Live 2026-10-26: OpenAI (GPT-6 Luna, 6.1 Sol, gpt-5.4-mini, gpt-5-mini) and Bedrock
    (`us.openai.gpt-6.1-sol`, `us.openai.gpt-6-luna`) accept a summary request without an effort; GPT-6 summarized
    nothing on a one-step question and ~450 characters on a counting puzzle. A carried item that holds a summary goes
    back accepted (live through the client, GPT-6 Luna on OpenAI and `us.openai.gpt-6.1-sol` on Bedrock).
  - Gemini's and Vertex AI's sync calls ask for thought summaries with `setGeminiIncludeThoughts()` /
    `setVertexAIIncludeThoughts()` - the flag alone, no `reasoning_effort` needed (Gemini 2.5, 3.x and 4 think by
    default; a model that takes no thinking configuration is asked nothing). The typed streams already asked by
    default; an explicit `setGeminiIncludeThoughts()` there now works without an effort too.
  - The merged streamed OpenAI service (`OpenAIServiceFactory.withStreaming()`) shares the reasoning between its sync
    calls and its typed streams: a sync round's reasoning goes back in a streamed round, and the other way round
    through `responsesAsChatCompletion`.
  - Live (raw probes, 2026-10-26), what a chat completions provider reads back: DeepSeek (`deepseek-reasoner`) and
    Fireworks (gpt-oss) read `reasoning_content`, Mistral (Medium 3.5) its thinking chunks, Gemini (3.8 Flash, 2.5
    Flash) its thought parts; Together, xAI and Cerebras ignore it - Cerebras answers `reasoning_content` with a 400,
    hence the field it came in.
  - The message JSON (`messageWrites` / `messageReads`) writes a `ReasoningMessage` as an assistant message with
    `reasoning_blocks`, for persisting a history.
  - Streams do not produce a `ReasoningMessage` yet.
  - `examples/responsesapi/ReasoningCarrySmokeTest [responses] [anthropic] [gemini] [vertex] [chat]`: 12 of its 13
    sections passed live on 2026-10-26. Round 2 with the reasoning reads more input tokens than without it:
    gpt-5.4-mini 5,667 vs 208, GPT-6 Luna 935 vs 208, Bedrock's `us.openai.gpt-6.1-sol` 458 vs 162, GPT-6 Luna on the
    merged streamed service with a streamed round 2 1,591 vs 208, Claude Haiku 5.5 1,897 vs 549, Gemini 2.5 Flash 711
    vs 198 and 3.8 Flash 5,534 vs 5,022 (`setGeminiIncludeThoughts()` alone), DeepSeek 3,152 vs 431, Fireworks gpt-oss
    1,858 vs 248, Mistral Medium 14,749 vs 211. A failover between OpenAI and Bedrock is answered in both directions.
    The Vertex AI section got a 403 `PERMISSION_DENIED` for the test credentials; Vertex AI is verified through the
    SDK with a stubbed transport only.
- **Gemini's URL context tool** (`gemini.domain.Tool.UrlContext`, sent as `{"urlContext": {}}`): Gemini fetches the
  URLs named in the prompt (up to 20) and answers from them; combinable with `Tool.GoogleSearch`. Natively
  (`GenerateContentSettings.tools`) and through the adapter (`settings.setGeminiTools(Seq(Tool.UrlContext))`). Each
  URL's retrieval status comes back in the new `Candidate.urlContextMetadata` (`UrlContextMetadata` / `UrlMetadata` -
  `retrievedUrl`, `urlRetrievalStatus` as text, `succeeded`), on the adapter's sync reply in `originalResponse` and on
  its typed stream as `ChatChunk.Other("urlContextMetadata", ...)`; the pages used arrive as citations (the grounding
  metadata), the fetched content is billed as tool-use prompt tokens (in the adapter's `prompt_tokens`). Live
  2026-11-04 on 2.5 Flash, 3.8 Flash and 4 Argon (`examples/googlegemini/GeminiUrlContextSmokeTest`, 15 of 15 with the
  item under "Fixed"): a fetch that failed reported `URL_RETRIEVAL_STATUS_ERROR`, and 3.x / Argon may fetch another
  URL than the one asked for (`.../rfc/rfc2606` came back as `.../info/rfc2606/`).

### New models

- **Bespoke Labs' Nimble** (`DecisionModelId.bespoke_nimble_latest` = `nimble-latest`, today `nimble-v4-max`;
  `bespoke_nimble_v4_max`; launched ~2026-10-18): TypeSafe's protocol at `POST https://api.bespokelabs.ai/v1/systemone` -
  the preset `DecisionProviderSettings.bespoke` (`BESPOKE_API_KEY`, Bearer; text only, at most 64 questions per
  request - refused before sending -, a fixed model list; $0.04 per 1M input tokens, output free); in
  `models-supporting-json-schema`. S1Bench live (bench.jakecuth.com, 2026-11-05) scores `nimble-v4-max` 0.783 macro
  accuracy over its six suites vs Jev 1.13's published 0.768, with the lowest calibration error of the hosted models
  (ECE 0.024; SubQ Snap 1.1 0.027). Built from Bespoke's docs and OpenAPI spec, pinned by wire and error specs - NOT
  verified live (no key yet: new sign-ups go on a wait list); `examples/typesafe/NimbleSmokeTest` is the walkthrough.
- **Sarvam Prism** (`DecisionModelId.sarvam_prism` = `sarvam-prism`, announced 2026-11-03): Sarvam's System-1 decision
  model built on Sarvam 105B (English, ten Indian languages and Hinglish; ₹4 per 1M input tokens, output free), on
  TypeSafe's protocol at `POST https://api.sarvam.ai/v2/systemone` - the preset `DecisionProviderSettings.sarvam`
  (`SARVAM_API_KEY`, sent in an `api-subscription-key` header; text only, a fixed model list), so
  `TypeSafeServiceFactory(DecisionProviderSettings.sarvam)`, `asOpenAI(...)`, `asOpenAIDecisions(...)` and `decide[T]`
  work with it; in `models-supporting-json-schema`. Its 422 "question 'q' encodes to N tokens, over the 32768-token
  limit" is a `TypeSafeScalaTokenCountExceededException`. Live 2026-11-04 (`examples/typesafe/SarvamPrismSmokeTest`,
  11 of 11): Sarvam's docs example answered as documented (billing 0.80, severity 3.83, urgent 0.978), a Hindi state,
  `decide[T]`, both OpenAI interfaces; ~0.5 s per call at 1-20 questions and 0.9 s at 40 from Europe
  (`DecisionModelsLatencyBenchmark only=sarvam`), not the 44 ms Sarvam quotes. An image part in the state is read as
  text, so the preset sends no images (the chat adapter refuses image content).
- **MiniMax-M3.1-Flash** (`NonOpenAIModelId.minimax_m3_1_flash`, MiniMax's direct API - `ChatProviderSettings.minimax` /
  `minimaxChina`, and the Anthropic-compatible endpoint via `customInstance`; contributed in #131): 1M context, always
  thinks - `reasoning_effort` low..max (`max` when omitted); `none` (a 400, confirmed live) and the undocumented
  `minimal` are sent as `low`, and `service_tier` (not supported on Flash) is dropped. `CreateMiniMaxChatCompletion`.
  Live 2026-11-02 (a raw probe of 47 cases per model, then `examples/minimax/MiniMaxSmokeTest`, 20 of 20 on Flash and
  M3): `minimal` is accepted and thinks like `low`; strict `json_schema` is accepted but NOT enforced on either model
  (`{"answer": 391}` for a schema requiring `result` and `unit`), so neither is in `models-supporting-json-schema` and
  the JSON helpers use JSON-object mode (parsed right on both); forced `tool_choice` (`required` / a named function)
  and `parallel_tool_calls = false` are ignored; images only as data URLs. Both models' reasoning is carried in a tool
  loop (`ReasoningCarrySmokeTest chat`: round 2 read 2,358 vs 596 input tokens with vs without it on Flash, 7,969 vs
  592 on M3). `NonOpenAIModelId.minimax_m2_7` is deprecated: MiniMax answers every M2.x id it still lists with a 404
  "no longer available".
- **GPT-6.1 Terra** (`ModelId.gpt_6_1_terra`, released 2026-10-26; on Bedrock `us.` / `global.` +
  `ModelId.bedrock_openai_gpt_6_1_terra`): the tier between Luna and Sol - 1,050,000 tokens of context, text + images
  in, $1 / $5 per 1M tokens. Unlike GPT-6.1 Sol it keeps GPT-6 Sol / Luna's rules (measured live 2026-10-29 on OpenAI
  and Bedrock): `reasoning_effort` `none` works on both APIs, `minimal` is sent as `low`, `max` as `xhigh` on chat
  completions (kept on the Responses API), sampling parameters are dropped, and function tools stay on chat
  completions with `none` - the full service sends a tool call with any other effort through the Responses API, a
  chat-only service forces `none`. `reasoning.mode = pro` works (`setResponsesReasoningMode`; OpenRouter serves it as
  `openai/gpt-6.1-terra-pro`); the Ultrafast tier is a 400. In `models-supporting-json-schema`. Live through the
  client: `OpenAIConversionsAudit` 25 of 25 cases, a tool loop with its reasoning carried on OpenAI and Bedrock.
- **Mistral-hosted GLM 5.3 Flash and DeepSeek V4.1 Flash 1017** (`NonOpenAIModelId.mistral_zai_glm_5_3_flash` /
  `mistral_deepseek_v4_1_flash_1017`, listed 2026-10-29, 1M context, vision): GLM 5.3 Flash takes `reasoning_effort`
  `low` / `high` / `max` only, like GLM 5.3 (none / minimal -> low, medium -> high, xhigh -> max); the DeepSeek takes
  everything but `minimal` (-> low) and `medium` (-> high) there. Both enforce a strict `json_schema` and are in
  `models-supporting-json-schema`.
- **Decision models** (typesafe-client; all in `models-supporting-json-schema` but Perplexity's, whose deciders stay out
  by design):
  - Liquid's **d1.1** (`DecisionModelId.liquid_d1_1`, 2026-10-27): d1's successor at the same price ($0.02 / 1M input
    tokens), text and images - the `liquid` default now. Live 2026-10-29: `LiquidD1SmokeTest` and
    `LiquidD1ImagesSmokeTest model=d1.1` passed (natively and through the OpenAI adapter).
  - SubQ's **Snap 1.1** (`DecisionModelId.subq_snap_1_1`): SubQ's default decision model (public preview) and the
    `subq` default now, next to Snap Preview. Live 2026-10-29: `SubQSnapSmokeTest` passed all 11 sections on it (images,
    a ~95k-token state, the token-limit refusal, the OpenAI interface).
  - On OpenRouter (listed 2026-10-21 / 27; not called - the test account has no credits): `liquid/d1.1`, the rolling
    `~liquid/d1-latest` / `~liquid/d1-ultra-latest`, Baseten's `baseten/elephant-1` (9B) / `baseten/mammoth-1` (27B)
    and NACE's `nace-ai/drex-max` (Drex 2.0's successor, images too) - `openrouter_*` constants.
  - On Vercel AI Gateway (`vercel_*`): Baseten's Elephant-1 / Mammoth-1, `liquid/d1-ultra` and Perplexity's v1.2
    deciders - all five answered a free-tier team on 2026-10-29 (`VercelAIGatewaySmokeTest`).

### Fixed

- Gemini refuses two OpenAI settings the library passed through, so such a call failed with a 400. Live 2026-11-04 on
  11 models (2.5 Flash / Flash-Lite / Pro, 3.1 Flash-Lite, 3.1 Pro preview, 3.5 / 3.8 Flash, the `-latest` aliases,
  4 Argon, Gemma 4), natively and through Google's OpenAI-compatible endpoint:
  - a non-zero `presence_penalty` / `frequency_penalty` is a 400 on every model ("Penalty is not enabled for this
    model"), and the OpenAI endpoint does not know `frequency_penalty` at all (a 400 even for 0) - both are dropped
    now, with a warning unless 0;
  - `n` > 1 (`candidateCount`) works on Gemini 2.x only and is a 400 on every newer model ("Multiple candidates is not
    enabled for this model") - dropped there with a warning, so the reply has one choice.

  One rule, `ChatCompletionSettingsConversions.gemini(model)`: the Gemini adapter applies it to every model (Gemma
  too - it is Google's API), the chat completions body to `gemini-*` ids (`isGemini`, any host - Google serves every
  Gemini; a Gemma id is left alone, other hosts take penalties for it).
- Gemini: a function call's arguments (and a function response) lost their nulls - read with ws-client's
  `StringAnyMapFormat`, which turns a JSON null into "" at any depth - so an argument the model answered null came
  back as `Some("")` or failed to read (`error.expected.jsnumber`). Live 2026-11-03 Gemini 3.8 Flash answered a derived
  tool's optional fields with null and the adapter handed over "". Nulls are kept now (written back as null).
- A strict function tool (`FunctionTool(strict = Some(true))`) on the chat completions API went out with its objects
  open: OpenAI, Cerebras and Meta answer 400 "'additionalProperties' is required to be supplied and to be false". It is
  closed now (`toStrictSchema`), as the Responses API path already did.
- Perplexity's Agent API behind `agentAsOpenAI` answers `text.format = json_object` with an empty `{}`, and the JSON
  helper used that format for every Perplexity model (its `provider/model` ids are not in
  `models-supporting-json-schema`). The format is dropped now - the schema is already in the prompt, and live the same
  request without it answered right.
- The Responses chat adapter sent a map-form `json_schema` (`JsonSchemaDef(..., Right(map))`) as `json_object` without
  the schema (in schema mode the JSON helper does not put it in the prompt, so the model never saw it). It is read as a
  typed schema now and sent as `json_schema`; one that cannot be read falls back as before, with a clearer warning.
- A strict `json_schema` on the chat completions API (OpenAI and every OpenAI-compatible provider) closed only the
  objects reached through other objects: one inside an array - an `anyOf` branch of a caller's map-form schema, now
  also a derived `Option` field's - kept no `additionalProperties: false`, which OpenAI, Groq and Cerebras refuse with
  a 400. The body now uses the shared `OpenAIChatCompletionExtra.toStrictSchema`, which walks arrays and closes a
  nullable object (`"type": ["object", "null"]`) too.
- The `JsonSchema` reader kept an object's properties in their order only up to four - it read them into a `Map`, so
  a schema read from JSON (e.g. a tool's `parameters`) with five or more properties came back reordered.
- Streamed output guardrails (`guardrailsWithStreaming`) checked only the answer text but released everything else
  unchecked - reasoning (`Thinking` / `reasoning_content`), a typed stream's further choices, refusals, server-side
  tool output and citations - so a secret the guard blocks in the answer reached the consumer in the reasoning
  (security fix). Everything released is checked now (only tool-call arguments stay unchecked, as on the sync path),
  a reply with only non-answer text is checked instead of passing unasked, and a reprompt quotes the answer only. The
  sync guardrails check a choice's `refusal` and its reasoning (the new `choice.reasoning`, see "New features") with
  its content - a tool-call-only reply that reasoned is checked too, and a flagged one answered with the block message
  loses its reasoning. Each text is checked once: a server-side tool result by its textual view (its raw content only
  when it has none), a code execution's or web search's result once although both the tool layer and the semantic
  layer report it, the Responses API's `content_part` / `reasoning_summary_part` events (repeating the answer and the
  summary) not at all, and no identifier or status fields (`type`, `id`, `*_id`, `status`, ...) of a raw payload -
  the guard prompt carried the answer about twice and code output up to three times, enough to overflow a guard
  model's input limit and block a clean reply.
- Anthropic OAuth profiles (`forOAuthProfile`): the token refresh had no timeout and ran under the provider's lock, so a
  token endpoint that accepted the connection and never answered blocked every request of the service, even while the
  cached token was valid. The refresh now has a connect timeout and a deadline on the whole exchange, an
  advisory-window caller never waits for a refresh in flight (it gets the cached token), and a mandatory-window caller
  waits at most `lockWaitTimeout`. `AnthropicOAuthProfileTokenProvider` takes `connectTimeout` (10 s),
  `refreshTimeout` (30 s) and `lockWaitTimeout` (45 s).
- Gemini batches with `enableCacheSystemMessage`: one cache was built from the FIRST request's system message and every
  item ran under it, its own system message dropped. The cache is used only when every request carries that same
  message; otherwise each item keeps its own (with a warning). `setSystemCacheName` is unchanged.
- The SSE decoder of the Agents API / Perplexity Agent API streams (`ServerSentEvents`) copied and re-scanned the rest
  of a chunk for every event in it - quadratic in the events per chunk; one 48 KiB chunk of comment events exhausted a
  128 MiB heap. Each chunk is now copied once and walked in one pass.
- Vertex AI chat and streams reached only regional locations: the SDK derives `<location>-aiplatform.googleapis.com`,
  which does not exist for `global`, `eu` or `us`. `VertexAILocation` now picks the endpoint for chat, streams and
  batch prediction alike - `aiplatform.googleapis.com` for none / `global`, the jurisdictional
  `aiplatform.eu.rep.googleapis.com` / `aiplatform.us.rep.googleapis.com` for `eu` / `us` (ML processing stays in the
  EU / US), `<region>-aiplatform.googleapis.com` otherwise. Live 2026-10-19: chat, stream and the batch listing on
  none, `global`, `eu`, `us`, `us-central1` and `europe-west4`.

## 1.6.0 (2026-10-18)

The 2026-10-12 - 2026-10-16 work since v1.5.0: the JSON helpers infer the response schema from `T`; Meta's Muse
models (on the Meta Model API, and the open-weight Muse Spark Open on Together, Fireworks, OpenRouter and Vercel) and
Gemini 4 Argon; TypeSafe's Jev 1.14 with images, bounding boxes and long context; Perplexity's v1.2 deciders, SubQ Snap,
ScaleDown's Classify and Liquid's d1-ultra as decision models; OpenRouter and Vercel AI Gateway as chat presets; and ws-client 1.1.3, which
reaches TLS 1.3-only hosts and skips server-sent-event comments (OpenRouter's keep-alives). Fixed on the way: every
Gemini 3+ tool loop failed on its second turn, Google Search answers often failed to parse, and listing models failed on
six OpenAI-compatible providers. Everything below is live-verified against the providers unless stated otherwise.

Artifacts (Scala 2.12 / 2.13 / 3): `openai-scala-client`, `openai-scala-client-stream`, `openai-scala-anthropic-client`,
`openai-scala-google-gemini-client`, `openai-scala-google-vertexai-client`, `openai-scala-perplexity-sonar-client`,
`openai-scala-typesafe-client`, `openai-scala-claude-agent-client`, `openai-scala-count-tokens`, `openai-scala-guice` and
the envelope `openai-scala-all`.

### ⚠️ Upgrading from 1.5.x

**Recompile** - 1.6.0 is not binary compatible with 1.5.0 (a `javap` diff of the published 1.5.0 jars: `ModelInfo`'s
`created` / `owned_by` are `Option`s, the JSON helpers take an implicit `InferredJsonSchema[T]`, the TypeSafe
`DecisionProvider` gained fields); ws-client goes from 1.1.1 to 1.1.3.

**Source breaks** - typical code compiles unchanged:
- `ModelInfo.created` is an `Option[java.util.Date]` and `owned_by` an `Option[String]` - several OpenAI-compatible
  hosts leave them out (see "Fixed"); every field but `id` has a default, so `ModelInfo(id)` works;
- generic code calling `createChatCompletionWithJSON[T]`, `createChatCompletionWithJSONFullResponse[T]` or
  `createChatCompletionBatchWithJSON[T]` with an abstract `T` passes the inference on with a context bound
  (`T: Format: InferredJsonSchema`), or opts out with a local `implicit val noSchema: InferredJsonSchema[T] =
  InferredJsonSchema.none`; code passing the helpers' implicits explicitly passes the new one too;
- TypeSafe: a `DecisionProvider` built or matched positionally meets four new fields, all defaulted (`apiKeyHeader`,
  `modelProtocols`, `extraHeaders`, `boxQuestions`); an exhaustive match on `Question` / `Answer` needs `BoxQuestion` /
  `BoxAnswer`, one on `DecisionImages` `Assets` / `ImageObjects`, one on `DecisionProtocol` `ScaleDown`.

**Behavior changes** (details below):
- the JSON helpers ask with the schema inferred from `T` when the settings carry no `jsonSchema` - 1.5.0 sent such a
  call as it was and only parsed the reply as JSON; now it goes out like one with an explicit schema (native
  `json_schema` for a model in `models-supporting-json-schema`, else the JSON-object mode with the schema in the
  prompt). An explicit `jsonSchema` always wins; a JSON value (`JsObject`), a non-object schema or an abstract `T`
  infers nothing;
- ws-client 1.1.3: the Play engine offers TLS 1.3 and 1.2 (1.1.1 offered at most 1.2, so a TLS 1.3-only host -
  ScaleDown's API - failed every call with "Received close_notify during handshake"; pinning
  `play.shaded.ahc.org.asynchttpclient.enabledProtocols` or `jdk.tls.client.protocols` still wins), and a server-sent
  event made only of comments (`: OPENROUTER PROCESSING`, a bare `:`) is skipped instead of failing the stream with
  "response is not a JSON";
- `listModels` reads a bare array as well as `{"data": [...]}`;
- the `liquid` decision preset defaults to `d1` - Liquid removed its free tier `d1:free` on 2026-10-14 (a 404), and `d1`
  is billed ($0.02 / 1M input tokens); the `perplexity` preset defaults to `pplx-decider-v1.2` (was
  `pplx-decider-v1.1-27b`, which the API now answers exactly like v1.2; the same price);
- TypeSafe: `TypeSafeServiceFactory.asOpenAI()` passes the images of user messages to Jev (as image assets), and
  `asOpenAI(service)` / `asOpenAIDecisions(service)` do so whenever the service's host reads images (the new
  `TypeSafeService.readsImages`); the schema planner (`asOpenAI`, `decide[T]`) asks an object of exactly the `number`
  edges `top` / `bottom` / `left` / `right`, each a fraction (`minimum` 0, `maximum` 1, as `BoundingBox` declares them),
  as a box question; a box question to any host but TypeSafe is refused before I/O; Liquid's 422 "over the model's input
  limit" is a `TypeSafeScalaTokenCountExceededException`.

### New models

- **Meta Muse on the Meta Model API** (`ChatProviderSettings.meta`, `MODEL_API_KEY`): Muse Wonder (`muse-wonder-1.0`,
  preview since 2026-10-12) and Muse Spark (`muse-spark-1.3` / `1.2` / `1.1`, a `-contributor` id for the cheaper
  Contributor mode). They always reason, privately; `reasoning_effort = none` goes as `minimal`, `max` as `xhigh` on
  Spark 1.2 / 1.1, and `stop`, `logit_bias`, `verbosity` and logprobs are dropped (Meta refuses them); tools (`auto`
  only), strict `json_schema`, images. `MuseSmokeTest target=meta`.
- **Muse Spark Open** (2026-10-15, open weights, 816B / 42B active, 1M context) - Together
  (`meta-models/Muse-Spark-Open-816B-A42B`), Fireworks (`accounts/fireworks/models/muse-spark-open`), OpenRouter and
  Vercel (`meta/muse-spark-open`). It returns its reasoning, and each host takes `reasoning_effort` differently
  (`museSparkOpen`): Fireworks and OpenRouter refuse `none` (sent as `minimal`; Vercel takes it but reasons anyway, so
  the `meta/` ids send `minimal` too), the model's own chat template (Together) refuses `minimal` / `max` (sent as
  `low` / `xhigh`), and Fireworks / Together refuse `verbosity` (dropped). `json_schema` is listed for the Together and
  Fireworks ids - Vercel does not enforce a strict schema. 9 of 9 sections on each host.
- **Gemini 4 Argon** (`gemini-4-argon`, on the Gemini API since 2026-10-13): thinking levels LOW / MEDIUM / HIGH
  (MINIMAL is a 400, assumed for the whole `gemini-4` family), `json_schema`, tools, Google Search, code execution, URL
  context and images. `Gemini4ArgonSmokeTest`.
- **DeepSeek V4.1 Flash 1017** (2026-10-17, open weights under MIT, image input): DeepSeek's `deepseek-flash` serves it
  (the retired `deepseek-v4-flash` names are routed to it), and on OpenRouter it is
  `deepseek/deepseek-v4.1-flash-1017` (`NonOpenAIModelId.openrouter_deepseek_v4_1_flash_1017`, 1M context): every
  `reasoning_effort` taken (`none` turns reasoning off), strict `json_schema` enforced (listed), tools, images.
- **Tencent HY4 preview** (`tencent/hy4-preview`, OpenRouter / Novita): reasons and calls tools; its `json_schema`
  output is flaky, so it is not in `models-supporting-json-schema` (the JSON helper's JSON-object mode answered 5 of 5).
- **Decision models**: Perplexity's **v1.2** deciders (2026-10-16, open weights, all questions of a request in one
  pass): `pplx-decider-v1.2` (27B, $0.02 / 1M input tokens, the preset's default) and `pplx-decider-flash-v1.2` (4B,
  $0.01; 0.22 s for three questions), the aliases `pplx-decider-latest` / `pplx-decider-flash-latest`, and on OpenRouter
  `perplexity/pplx-decider-v1.2`, `perplexity/pplx-decider-flash-v1.2` and `~perplexity/pplx-decider-flash-latest`;
  Jev 1.14 (below); Liquid's **d1-ultra** (`d1-ultra`, 2026-10-15, Liquid's strongest decision
  model: text and images, $0.042 / 1M input tokens, a flat ~210-240 ms from 1 to 40 questions); **SubQ Snap**
  (`DecisionProviderSettings.subq`, 2026-10-12: a long-context decision model - 295,957 input tokens by its own count -
  that takes images as `{mediaType, base64}` objects, `DecisionImages.ImageObjects`); ScaleDown's **Classify**
  (`DecisionProviderSettings.scaleDown`, 2026-10-13: text plus one document, the key in an `x-api-key` header -
  `DecisionProvider.apiKeyHeader` - and a text-only protocol of its own, `DecisionProtocol.ScaleDown`, also used for the
  `scaledown/` models on OpenRouter and Vercel via `DecisionProvider.modelProtocols`); on OpenRouter `nace-ai/drex-v2.0`,
  `~perplexity/pplx-decider-latest`, `scaledown/classify-1`, `typesafe/jev-1.14`, `liquid/d1-ultra` and `respan/span-02`
  (unlike Span-01 it takes choice and score questions and object states) - all 25 of OpenRouter's decision models
  answered on 2026-10-16. Constants in `DecisionModelId` / `NonOpenAIModelId`; all but Perplexity's v1.2 ids are in
  `models-supporting-json-schema` - which only keeps the JSON helper in schema mode: a decision model takes state and
  questions, not a schema, and for an unlisted id the decision adapter reads the schema back from the JSON-object
  prompt.
- **Chat presets**: `ChatProviderSettings.openRouter` (`OPENROUTER_API_KEY`) and `ChatProviderSettings.vercel`
  (`AI_GATEWAY_API_KEY`, a key of the gateway).

### 🔥 The JSON helpers infer the response schema from `T`

`createChatCompletionWithJSON[T]`, `createChatCompletionWithJSONFullResponse[T]` and `createChatCompletionBatchWithJSON[T]`
take `[T: Format: InferredJsonSchema]` and, when the settings carry no `jsonSchema`, ask with `T`'s schema the way
`decide[T]` does: a case class with its `@JsonSchemaDescription` / `@JsonSchemaRange` annotations, or a `JsonSchemaOf` of
your own in scope, as a `JsonSchemaDef` named after the type, `strict` unless an `Option` or `Map` field would make
OpenAI's strict mode refuse it. `JsonSchemaOf` gains a `name`. Scala 3 has a macro of its own
(`InferredJsonSchemaMacros`) that gives up quietly on a type that does not derive. `CreateChatCompletionJsonInferredSchema`
passed 6 of 6 on Scala 2.13 and 3 (gpt-5.4-mini strict and non-strict, a schema-less `JsObject`, Claude Haiku 5.5,
Gemini 2.5 Flash-Lite, Jev).

### 🔥 Jev 1.14: images, bounding boxes, long context

TypeSafe's 2026-10-14 release (`jev-1.14.0` = `jev-preview`; `jev-latest` stays on 1.13 until about 2026-10-21):
- **images** (both builds): the `typeSafe` preset sends image parts - in the state or in the questions - as a top-level
  `assets` map with placeholders plus the `TypeSafe-Danger-Zone-Images` header (`DecisionImages.Assets`); PNG / JPEG of
  256..1,568 px a side, checked before I/O;
- **bounding boxes** (1.14 only): `BoxQuestion(instructions)` answers `BoxAnswer(BoundingBox(top, bottom, left, right),
  confidence)`, fractions of the image (`inPixels`, `padded`, `width`, `height`); a `BoundingBox` field of a schema or of
  `decide[T]` is asked as one; `DecisionProvider.boxQuestions` (true on the TypeSafe presets only) refuses them for any
  other host before I/O, and Jev 1.13's bare 400 "Invalid request." for one gets a hint;
- **long context**: `DecisionProviderSettings.typeSafeLongContext` sends `TypeSafe-Danger-Zone-Long-Context: true` (the
  new `DecisionProvider.extraHeaders`) - 262,400 input tokens instead of 33,024 for a one-question request (~65.8k per
  request).

`JevDangerZoneSmokeTest` passed all 16 sections. Images through both OpenAI-shaped adapters (`asOpenAI(service)` +
`createChatCompletionWithJSON`, `asOpenAIDecisions(service)` + `createDecision` with an `input_image`) were checked on
every image-reading decision host (`DecisionImageAdaptersSmokeTest`).

### Streams and HTTP

- ws-client 1.1.3 (see "Behavior changes"). `ProviderConnectivitySmokeTest` lists, chats and streams through each
  provider's own factory: on 2026-10-15 every host negotiated TLS 1.3, and on 2026-10-16 the listing, chat and stream of
  all 22 targets passed on 1.1.3 (two accounts aside). `StreamedKeepAliveWireSpec` replays a stream recorded from
  OpenRouter with eight `: OPENROUTER PROCESSING` keep-alives - it fails on 1.1.2 and passes on 1.1.3.
- `DecisionContextLatencyBenchmark`: the decision models' execution time by context size, 1k to 128k tokens, 31 models
  (the table is in `docs/decision-models.md`).

### Fixed

- Gemini 3+ / 4 tool loops: a function call sent back without its `thoughtSignature` was a 400 on the second turn
  ("Function call is missing a thought_signature"), and the OpenAI-shaped messages have no place for it - the adapter
  remembers the signatures of the calls it hands out and puts them back (Google's placeholder for an unknown one, on
  the models that need it).
- Gemini: a Google Search answer whose first cited segment starts at 0 failed to parse (proto3 JSON omits
  `startIndex: 0`).
- `listModels` failed on Gemini's OpenAI endpoint, DeepSeek, SambaNova and Cohere (no `created`), OpenRouter and
  Together (no `owned_by`; Together answers a bare array) - `ModelInfo` requires only `id` now, and `created` is read as
  Unix seconds (a number or a numeric string), an ISO-8601 string or Anthropic's `created_at`.
- TLS 1.3-only hosts and server-sent-event comments (ws-client 1.1.3, above).
- TypeSafe: `asOpenAI(service)` refused image content even for a host that reads images; the warning for a
  confidence field left out reports a box answered without a confidence as such.
- CI: a 20-minute timeout on the build jobs (#129).

### Deprecated

- `DecisionModelId.liquid_d1_free` / `NonOpenAIModelId.liquid_d1_free` (`d1:free` is gone - use `liquid_d1` or
  `liquid_d1_ultra`).

## 1.5.0 (2026-10-12)

The 2026-10-01 - 2026-10-12 work since v1.4.0 (2026-09-30): OpenAI's Decisions API (natively and as a
decision provider), decision models from Perplexity, Liquid AI (with images), OpenRouter, llama.cpp, Microsoft Foundry
(Microsoft-Decision-1) and Vercel AI Gateway behind one `DecisionProvider` abstraction with their execution time compared side by side, typed decisions and re-ranking on any decision model, a guardrails adapter, JSON schemas
derived from case classes by one shared IR on Scala 2 and 3, a switch that forces the JSON helpers' mode either way, Claude Haiku 5.5 with the Anthropic access modes re-verified,
Mistral Large 4 with its chunked content and citations, Perplexity's decider v1.1, a 32 MiB stream frame cap (1.4.0:
1 MiB) and a server-sent-events decoder built for large events. Everything below is live-verified against the providers
unless stated otherwise.

Artifacts (Scala 2.12 / 2.13 / 3): `openai-scala-client`, `openai-scala-client-stream`, `openai-scala-anthropic-client`,
`openai-scala-google-gemini-client`, `openai-scala-google-vertexai-client`, `openai-scala-perplexity-sonar-client`,
`openai-scala-typesafe-client`, `openai-scala-claude-agent-client`, `openai-scala-count-tokens`, `openai-scala-guice` and
the envelope `openai-scala-all`.

### ⚠️ Upgrading from 1.4.x

**Recompile** - 1.5.0 is not binary compatible with 1.4.0 (a `javap` diff of the published jars: `OpenAIService` gained
the Decisions API, `ChunkMessageSpec` and the TypeSafe `ModelMetadata` gained a field, the TypeSafe `impl` constructors
changed, the JSON helpers take `enforceMode`, and `TypeSafeModelId` is an alias of `DecisionModelId` now, without a
class of its own); ws-client stays at 1.1.1.

**Source breaks** - typical code compiles unchanged:
- your own implementations of `OpenAIService` need `createDecision` (`OpenAIService extends OpenAIDecisionsService`;
  wrappers delegate it);
- positional pattern matches on `ChunkMessageSpec` (new `content_chunks`) and on the TypeSafe `ModelMetadata` (new
  `input_modalities`), both defaulted; an exhaustive match on the TypeSafe `DecisionModelListing` needs a case for the
  new `AzureDeployments` (Microsoft Foundry's deployment list);
- TypeSafe: `SchemaQuestions.MaxRangeLevels` (32) is gone - `ScoreQuestion.MaxLevels` (10) is the real limit;
  `TypeSafeServiceImpl` and `OpenAITypeSafeChatCompletionService` are built from a `DecisionProvider` / with an
  `imageInput` flag now (use `TypeSafeServiceFactory`, which did not change for the existing calls);
- `TypeSafeServiceAdapters.retry` over a factory service returns a `RetryTypeSafeService with OpenAIDecisionsService`
  (the static type is still `TypeSafeService`);
- the JSON helpers' `enforceJsonSchemaMode: Boolean` is now `enforceMode: Option[ChatCompletionResponseFormatType]`
  (`createChatCompletionWithJSON`, `createChatCompletionWithJSONFullResponse`, `createChatCompletionBatchWithJSON`,
  `handleOutputJsonSchema`, same position): `enforceJsonSchemaMode = true` becomes
  `enforceMode = Some(ChatCompletionResponseFormatType.json_schema)`.

**Behavior changes** (details below):
- streamed frames: one event / JSON line may now be up to **32 MiB** (1.4.0: 1 MiB - the 2-3 MiB image frames of the
  Responses image generation and of Gemini's image models failed the stream); configurable, see "Streams";
- a chat `content` that is a list of chunks (Mistral) is read instead of failing the response - 1.4.0 could not parse
  any Mistral reasoning answer;
- the JSON helper (`createChatCompletionWithJSON`) picks its mode as before - native `json_schema` for a model listed in
  `models-supporting-json-schema` (or in the call's `jsonSchemaModels`), the prompt-based `json_object` fallback for one
  that is not - unless `enforceMode` says otherwise (see "Changed"); the TypeSafe adapter now reads the schema back
  from that fallback's prompt, so an unlisted decision-model id (a new dated `jev-1.14.0`, an OpenRouter id) works
  instead of failing loudly as in 1.4.0;
- the TypeSafe adapter plans at most **10** score levels (`ScoreQuestion.MaxLevels`; 1.4.0 shipped an unverified 32 -
  the API refuses more than 10) and names its questions by escaped paths, so `{"a.b": ...}` and `{"a": {"b": ...}}`
  never share an answer (#128);
- `OpenAIErrorCodes` types two more token limits as `OpenAIScalaTokenCountExceededException` (batch splitters rely
  on it): the embeddings endpoint's per-request limit - a 400 `max_tokens_per_request` ("Requested 468160 tokens, max
  300000 tokens per request"; its per-input limit, "maximum input length is 8192 tokens", was typed already) - and
  the Decisions API's "Decision input exceeds the token limit." (`OpenAIErrorCodesSpec`);
- Anthropic: the retired `context-1m-2025-08-07` beta header is no longer sent (a Claude-subscription OAuth token
  refused every request carrying it); Bedrock structured outputs (`output_config.format`) are sent only to the
  inference profiles that accept them (see "Claude Haiku 5.5"); the OpenAI-shaped stream (`createChatCompletionStreamed`)
  carries Claude's thinking as `delta.reasoning_content` and asks for summarized thinking, as the typed stream does -
  1.4.0 dropped every thinking delta there, so extra chunks with `content = None` now arrive while Claude thinks;
- the chat-completion batch emulation adapter runs its requests through `FutureHelpers.parallelize` (the next as soon
  as one finishes, results in order) instead of fixed-size groups.

### New models

- **Claude Haiku 5.5** (2026-10-07) - `NonOpenAIModelId.claude_haiku_5_5` / `bedrock_claude_haiku_5_5`: adaptive-only
  thinking (`enabled` and `between_tools` are 400s) with effort `low`..`max`, sampling params only at their defaults
  (the adapter drops them), no prefill, no fast mode, `json_schema` on the Claude API and on Bedrock; it keeps forced
  `tool_choice`. It thinks by default, so `reasoning_effort = none` sends `thinking.type = disabled` (effort `high`
  or below) - `noneThinkingByModel` maps `none` to Sonnet 5.5's `between_tools` and Haiku 5.5's `disabled`. On Bedrock
  it needs an inference profile (`global.` everywhere, `eu.` / `us.` regionally). `ClaudeHaiku55SmokeTest` walks it
  in 35 sections, all passing on 2026-10-11 on the Claude API, and with `target=bedrock` / `target=bedrock-sigv4` the
  same groups on Bedrock (a Bedrock API key: 37 of 37 with the Bedrock group; SigV4 keys: 29 of 29) - there MCP servers
  and the web search tool are refused with a classified 400, everything else behaves as on the Claude API:
  structured output (the JSON helper, a schema derived from case classes with its numeric bounds dropped, on both
  streams, with reasoning on), whole tool loops with thinking on (default, `high`, on the typed stream, two parallel
  calls answered in one turn), a forced tool choice with reasoning, MCP servers through `MCPServerTool` and
  `setAnthropicMcpServers` (server-side calls never surface as client calls; an allowed-tools filter; next to a
  client function tool; `requireApproval = true` refused before any I/O; Bedrock answers an MCP server with a 400
  "MCP server configurations are not supported for this model"), every effort level with summarized thinking and its
  signatures, an image, prompt caching (19,501 of 19,527 prompt tokens read from the cache) and the web search tool.
  A tool loop whose first turn thought is accepted without that thinking sent back (the OpenAI-shaped messages carry
  none).
- **Anthropic access modes** re-verified (`AnthropicAccessModesSmokeTest api|oauth|foundry|bedrock`): API key, a
  Claude-subscription OAuth token (`asOpenAIWithAuthToken`; outside Claude Code only Haiku 4.5 answers, every other
  model a bare 429 - Anthropic's gate), Microsoft Foundry (`customInstance` at
  `https://<resource>.services.ai.azure.com/anthropic/v1/`) and Bedrock (SigV4 and bearer token). Bedrock structured
  outputs re-probed per inference profile: the Claude 4.5 / 4.6 profiles and Haiku 5.5 accept `output_config.format`
  everywhere, Sonnet 5.5 on `global.` / `eu.`, Opus 5.5 on `eu.`; 4.7+ / 5.x profiles 400 - `models-supporting-json-schema`
  lists exactly the accepting ids.
- **Mistral Large 4** (`NonOpenAIModelId.mistral_large_4`, public preview 2026-10-06; 512k context, vision,
  `json_schema`, tools, prefix) and Mistral-hosted **GLM 5.3** (`zai-glm-5*`): `reasoning_effort` is a switch on
  Mistral's reasoning models (`mistralSwitchReasoning`: only `none` / `high`; `minimal` → `none`, the rest → `high`;
  GLM 5.3 `low` / `high` / `max`). A reasoning turn's `content` arrives as a LIST of `thinking` / `text` chunks, read into
  the text plus `reasoning_content` (→ `ChatChunk.Thinking`); Mistral's `reference` citation chunks ride raw in
  `ChunkMessageSpec.content_chunks` → `ChatChunk.Other("content.reference", chunk)` on the typed stream (Medium 3.5 and
  Magistral stream one as a delta of its own; the sync message reads drop them). `MistralLarge4SmokeTest`,
  `MistralCitationsSmokeTest`.
- **Perplexity's decider v1.1** - `pplx-decider-v1.1-27b` (2026-10-06; open weights, Decision Index 61.56 against
  56.4; the launch id answers alike - one model under two names), the Perplexity preset's default; input $0.02 / 1M
  (was $0.04). Images of any size: the API scales them to ~2,100 tokens, so the client's 2,048-tile refusal is gone -
  `DecisionImage(bytes)` / `fromDataUrl` check the format only, and a size cap applies only through a provider's
  `maxImageTiles` (no preset sets one).
- **Liquid AI d1 with images** - the paid `d1` (`DecisionModelId.liquid_d1`, text + image, $0.04 / 1M) next to `d1:free`
  (text only); `DecisionImages.ImagesField` lifts a state's image parts into Liquid's top-level `images` array (at most
  8 images, 10,000 patches in all). **Open d1** (d1-3B, d1-omni-600M; `liquid_d1_3b_gguf` / `liquid_d1_omni_600m_gguf`)
  and the local **llama.cpp** preset (`DecisionProviderSettings.llamaCpp`, `/v1/systemone`, router or single-model
  server) - llama.cpp b11476 could not yet load the d1 GGUFs; verified with Julia-1 / Laya.
- **OpenRouter's decision models** (`DecisionProviderSettings.openRouter`; listed with `output_modalities=decisions`):
  `~typesafe/jev-latest`, `liquid/d1`, `upstage/solar-decide`, `inception/mercury-decide:free`,
  `togethercomputer/tev1-4b-experimental`, `jaredpalmer/kev-4b`, `respan/span-01` (+ `-lite`, `-lite:free`; noul
  questions only) and, live 2026-10-09, the two `perplexity/pplx-decider-*` ids, `openai/gpt-6-luna-decisions`,
  `cloudflare/clef` / `clef-flash`, `upstage/solar-decide-flash` and `inception/mercury-decide` - 16 decision models,
  all answering the same review alike; `cloudflare/clef-omni` (a Qwen3-Omni-30B-A3B mixture of experts, text + image)
  joined the list later that day, `microsoft/microsoft-decision-1` (no Foundry deployment needed) and `nace-ai/drex-v1.5`
  on 2026-10-10 (19 models). The preset now takes **images**, as `image_url` parts in the state array (`DecisionImages.InState`;
  a top-level `images` is a 400 there) - live 2026-10-10 a blue square was blue at 0.9+ for Clef Omni, Clef Flash,
  Perplexity's decider, Luna, d1 and Mercury Decide (the listing understates: d1 and Mercury are listed as text), read
  as text by Jev, Kev, Tev1, Drex, the Solar Decides and Span-01; `asOpenAI(DecisionProviderSettings.openRouter)` maps
  the image content of user messages accordingly.
- **`examples/typesafe/DecisionModelsLatencyBenchmark`**: the execution time of every decision model this library reaches,
  side by side - the same review with 1 to 40 questions on one shared engine, every host with a key (TypeSafe, Liquid,
  Perplexity, OpenAI, Microsoft Foundry, OpenRouter's whole decision list, a local llama.cpp), a row per model with the
  median per call, the input tokens billed and a sanity answer; the table and its reading are in `docs/decision-models.md`
  (live 2026-10-09, 24 models: Clef Omni, Jev, Luna, d1, Span-01 and Microsoft-Decision-1 answer 1-10 questions in
  0.2-0.3 s and stay flat to 40; Perplexity's decider, Mercury, Clef, Tev1 and the Solar Decides slow with the count;
  Luna bills the input per question).
- **Microsoft-Decision-1** (Microsoft Foundry, public preview 2026-10-09; Qwen3.5-9B base, $0.042 / 1M input tokens;
  live-verified the same day): TypeSafe's protocol at `<your Foundry resource>/providers/microsoft/v1/systemone` with a
  `Bearer` key - `DecisionProviderSettings.microsoftFoundry(endpoint, deployment)`,
  `TypeSafeServiceFactory.microsoftFoundry()` / `microsoftFoundryAsOpenAI()` (`FOUNDRY_BASE_URL`, `FOUNDRY_API_KEY`,
  `FOUNDRY_MODEL`), `NonOpenAIModelId.microsoft_decision_1`. A request names your DEPLOYMENT of the model (`decision-1`
  by default - Foundry's proposed `Microsoft-Decision-1` is refused by Azure's reserved-word rule), which `listModels`
  lists from Azure's deployment list (`DecisionModelListing.AzureDeployments`). Limits: 255 questions, 2-255 options,
  2-10 levels, 64k tokens per request (a 422, now a `TypeSafeScalaTokenCountExceededException`), 1 MiB bodies, no
  images. `examples/typesafe/MicrosoftDecision1SmokeTest` (10 sections) passed; pinned against a local server.
- **`DecisionModelId`** - the ids of every decision model the typesafe-client reaches (Jev, d1, Perplexity's decider,
  Microsoft-Decision-1, OpenRouter's and Vercel AI Gateway's lists), the same constants as `NonOpenAIModelId`'s
  decision-model section. `TypeSafeModelId`, its name in 1.4.0, is a deprecated alias of the same object, so 1.4.0
  code compiles unchanged (with a deprecation warning pointing to `DecisionModelId`).
- **Vercel AI Gateway** (`DecisionProviderSettings.vercel`, `AI_GATEWAY_API_KEY`; `DecisionModelId.vercel_*`): its
  TypeSafe-compatible API at `https://ai-gateway.vercel.sh/typesafe/v1/systemone` with TypeSafe's model listing -
  `typesafe-ai/jev`, `liquid/d1`, `microsoft/microsoft-decision-1`, `openai/gpt-6-luna-decisions`,
  `convaiinnovations/laya` / `laya-free` - billed through the gateway (`provider_metadata.gateway` in the response, the
  `x-vercel-id` request id); images as `image_url` parts in the state. Live 2026-10-10 on a free-tier team: Laya answers
  (5 requests per minute), the paid models 403 until credits are bought - `examples/typesafe/VercelAIGatewaySmokeTest`,
  paced to that tier. The gateway's flat `{"message", "error_type"}` errors keep their type in `errorType`.
- **Groq's catalog** re-listed (`openai/gpt-oss-*`, `qwen/qwen3.6-27b` / `qwen3.8-27b`, `allam-2-7b`; the Llama 3.3 /
  4 and DeepSeek ids are gone).

### 🔥 OpenAI Decisions API (public beta)

`OpenAIDecisionsService.createDecision(input, questions, settings)` - part of the full `OpenAIService` - typed answers
about text and inline images from `gpt-6-luna` (launched 2026-10-06; $0.10 / 1M input tokens, no output charge):
`DecisionQuestion.Predicate` (a probability), `Choice` (text or boolean values) and `Score` (ordered levels, the
probability-weighted index), each answer a distribution with a `confidence`, plus `DecisionAnswer.Refusal`. Domain and
JSON in `domain/decisions/`; the request id (`x-request-id`) on `Decision.requestId`. Limits: 200 questions, 255
choices, 10 levels, 128 images as base64 data URLs, user messages only. `OpenAIDecisionsSmokeTest`.

**Either API on either host.** `TypeSafeServiceFactory.asOpenAIDecisions(provider | service)` serves OpenAI's interface
on a System One host (the questions translated; a factory service and the retry adapter over one serve it natively),
and `DecisionProviderSettings.openAI` serves System One's interface - `systemOne`, `decide[T]`, `rerank`, the guardrails
and the `asOpenAI` chat adapter - on OpenAI's Decisions API (`DecisionProtocol.OpenAI`, `impl/DecisionCodec`).
`CreateDecisionSettings.model` is optional (the host's default). Against Jev: the answers agree; OpenAI bills the input
once per question (~2.4x Jev at 3 questions, ~14x at 40) and slows with the count. `DecisionApiSwitchSmokeTest`.

### 🔥 Decision providers

`DecisionProvider` (`domain/`) describes a host of decision models like `ChatProviderSettings` describes a chat host:
base URL, key variable (+ fallbacks), default model, `decisionsPath` (`v1/systemone` or Perplexity's `v1/decisions`),
`models` (`TypeSafe` / `OpenAIStyle(query)` / `Fixed`), `maxQuestions`, `images` (`Unsupported` / `InState` /
`ImagesField`), `maxImageTiles`, `requestIdHeaders`, `protocol` (`SystemOne` / `OpenAI`), `apiKeyRequired`. Presets in
`DecisionProviderSettings`: `typeSafe`, `liquid`, `perplexity`, `openAI`, `llamaCpp`, `openRouter`;
`TypeSafeServiceFactory(provider)` / `withEngine(engine, provider)` / `asOpenAI(provider)` (image content per
`provider.readsImages`). Every host check runs before I/O: the question cap, the image format and a host's tile cap -
on `systemOne` and on `createDecision` alike.

### 🔥 Typed decisions and re-ranking

- `decide[T: JsonSchemaOf: Reads](state, model, noulThreshold)` (`DecisionServiceExtra`, an implicit class over any
  `TypeSafeService`): the schema of `T` planned into questions, asked, assembled and read back as `T` -
  `Decision[T](value, response)` with `noul` / `choice` / `score` by field path. `TypeSafeTypedDecision`.
- `rerank(query, passages, RerankSettings)` / `rerankBy(query, items)(text)`: one noul per passage (the passage in
  `<document>` tags, defused), batched by count and size, at most `parallelism` requests at once, identical texts asked
  once, a token-limit failure split in halves. `TypeSafeRerank` (Jev relevant 0.95 / partly 0.51 / injection 0.03).
- `ChoiceAnswer.probabilityOf` / `margin`, `ScoreAnswer.probabilityAtLeast`.

### 🔥 Guardrails adapter

`OpenAIServiceAdapters.guardrails(input, output, onViolation, outputReprompts, onVerdict)` and
`guardrailsWithStreaming(...)` guard `createChatCompletion` / `createChatToolCompletion` and both streams: the input
guardrails run before the call, the output guardrails check the reply (a stream's once it finished); a block fails with
`OpenAIScalaGuardrailException` (`Reject`) or answers with a message and `finish_reason = content_filter` (`Respond`);
`outputReprompts` asks again with the flagged reply. `ModelGuardrail` asks a stage's `GuardrailCheck`s in ONE
`json_schema` call to any chat service - an LLM or a decision model (`TypeSafeServiceFactory.asOpenAI`, a noul per check,
probabilities via `threshold`); only user text goes to the guard, tags inside it defused (`QuotedText`). Live: all 12
default checks right with gpt-5.4-mini (~0.9 s) and Jev (~250 ms). `GuardrailsSmokeTest`.

### JSON schema from a case class, on Scala 2 and 3

`JsonSchemaReflectionHelper.jsonSchemaFor[T]` builds one IR (`JsonSchemaShape`) by runtime reflection on Scala 2 and a
quotes macro on Scala 3, converted by one function - the versions cannot drift (`JsonSchemaDerivationSpec` on both).
The commonly used Scala and Java types are covered: the boxed and `java.math` numbers, `UUID` / `URI` / `URL` / `Locale`
/ `Currency` / `File` / `Path`, the `java.time` values, `Duration`s and `Period`s (Scala's `Duration` too), `Option` and
`java.util.Optional`, Scala and Java collections, a value class (`extends AnyVal`) as its underlying type (1.4.0 derived
it as an object `{value}`), and `Map[String, V]` / `java.util.Map` as an open object (`additionalProperties: true` - not
for OpenAI's strict mode, which closes every object). Enums keep their declaration order; `@JsonSchemaDescription`
(class, field, enum value) and `@JsonSchemaRange(min, max)` (`domain/JsonSchemaAnnotations`); an `Either`, a tuple, a
sealed hierarchy of case classes or a recursive type is refused (a compile error on Scala 3). `JsonSchemaOf[T]` (`service/`) is the derived-per-version instance for APIs that need a
schema per type (`decide[T]`). Value descriptions reach a decision model as per-option criteria.

### Streams

- **Frame cap** `StreamingConsts.maxFrameLength`: 32 MiB unless set via `openai-scala-client.streaming.maxFrameLength`
  (a HOCON size, e.g. `128 MiB`; env `OPENAI_SCALA_CLIENT_STREAM_MAX_FRAME_LENGTH`), applied to every JSON stream and to
  the raw framings; a frame over it fails the stream with an exception naming the setting. Why 32 and not more: the cap
  bounds a stream's worst-case memory (~2-3x the frame), how much a delimiter-less broken stream buffers before failing
  and how long a dispatcher thread stalls parsing one; the JSON parser refuses a single string over 20M characters
  anyway. Live: the Responses image generation (2.2-2.7 MiB events) and Gemini 2.5 Flash Image (2.8 MiB), both over
  1.4.0's cap, read whole (`StreamedLargeFramesSmokeTest`).
- **Server-sent events decoder** (core `ServerSentEvents`, used by the Agents API session streams and the Perplexity
  Agent API): the pending event's rope is never walked per chunk - only its last 3 bytes plus the new chunk are
  searched for the boundary (a whole-buffer search was cubic in the chunks: 21 s for 1 MiB in 8 KiB chunks) - and an
  event is read on its bytes (one compaction, `Json.parse(bytes)`) instead of ~9 String copies.

### Changed

- **JSON helpers: the mode can be forced either way** - `enforceMode = Some(ChatCompletionResponseFormatType.json_object)`
  puts the schema in the prompt with `response_format: json_object` even for a model listed in
  `models-supporting-json-schema`, `Some(json_schema)` sends it natively to an unlisted one (1.4.0's
  `enforceJsonSchemaMode = true`), `None` keeps the lists' choice and `text` is refused. The same switch on
  `createChatCompletionBatchWithJSON` and on `ModelGuardrailSettings` (the guard's verdict call). Live: gpt-5.4-mini,
  Claude Haiku 5.5, Gemini 2.5 Flash-Lite and Jev give the same answer all three ways (`JsonEnforceModeSmokeTest`).
  JSON-object mode keeps prompt caching on GPT-6 when calls share a prompt but differ in schema: GPT-6 caches a native
  schema as part of the prompt's prefix (another schema: 0 tokens cached on gpt-6-luna / gpt-6-sol, 3,231 of 3,312 in
  JSON-object mode; GPT-5.4-mini / 5.5 cache across schemas either way).
- `OpenAIChatCompletionExtra.defaultMaxRetries` (5, the failover and JSON helpers' default `maxRetries`) is public, so
  a wrapper that passes `maxRetries` through can keep the library's default.
- `TypeSafeServiceAdapters.retry` over a factory service keeps the service's own Decisions path
  (`asOpenAIDecisions(retry(service))` no longer translates); `imageInput` is ignored, with a warning, for a service
  that serves the interface itself.
- `Decision.requestId` / `SystemOneResponse.requestId` read the host's id headers through one core helper,
  `ResponseHeaders.first` (case-insensitive, by priority, blank values skipped).
- `UsageInfo.sumOption`; `FutureHelpers.parallelize` (core).
- `OpenAIChatCompletionExtra.jsonSchemaFromPrompt` keeps an empty or blank user message the schema was appended to.
- TypeSafe: `TypeSafeChatMapping.toState(messages, images)` is public; errors carry `httpCode` / `errorType` /
  `requestId` via the shared `ProviderErrorDetails`; Liquid's and Perplexity's OpenAI-style error bodies are classified
  by status with `error.type` / `error.code`; `ModelMetadata.input_modalities`.
- Perplexity's Decisions OpenAPI spec vendored (`perplexity-decisions-openapi.json`) and pinned; Perplexity Agent /
  TypeSafe wire specs extended.

### Fixed

- Bedrock `inferenceProfilePrefix` takes the profile with or without its dot (`Some("eu")` and `Some("eu.")` alike,
  `BedrockConnectionSettings.withInferenceProfile`). 1.4.0 glued it on as it was, so the form its README documented,
  `Some("eu")`, sent the model id `euanthropic.claude-...` - a 400 "The provided model identifier is invalid." on
  every call.

### Deprecated

- `TypeSafeModelId` (typesafe-client) - renamed to `DecisionModelId`, whose constants cover every decision host; the old
  name is an alias of the same object, to be removed in a later release.
- `NonOpenAIModelId.groq_compound` / `groq_compound_mini` - gone from Groq's catalog (404 since 2026-10-09).
- `ReflectionUtil` (Scala 2 and 3) - unused since the IR rewrite, to be removed.
- `MessageConversions`' reasoning helpers now point at `ChunkMessageSpec.reasoningText` / `ChatChunk.Thinking` (a sync
  response carries no reasoning).

### Changed defaults

- Stream frame cap 1 MiB → 32 MiB (configurable).
- `DecisionProviderSettings.perplexity` defaults to `pplx-decider-v1.1-27b` and lists both deciders; no image size cap.
- `ScoreQuestion.MaxLevels` 32 → 10 (the APIs' real limit).

## 1.4.0 (2026-09-30)

39 commits since v1.3.0 (2026-09-18), 235 files, +35k lines: GPT-6.1 Sol with the Fast / Ultrafast tiers and the
Responses reasoning mode, the OpenAI Agents API and Responses multi-agent execution (both beta), human approval
mid-stream, Perplexity's Agent API, classified streaming errors (ws-client 1.1.1), Claude Opus 5.5 / Sonnet 5.5, Liquid
AI's decision model d1, model conversions re-measured against the live APIs, and the retirement sweep of dead models and
endpoints. Everything below is live-verified against the providers unless stated otherwise. 1.3.1 was never released -
its changes are part of 1.4.0.

Artifacts (Scala 2.12 / 2.13 / 3): `openai-scala-client`, `openai-scala-client-stream`, `openai-scala-anthropic-client`,
`openai-scala-google-gemini-client`, `openai-scala-google-vertexai-client`, `openai-scala-perplexity-sonar-client`,
`openai-scala-typesafe-client`, `openai-scala-claude-agent-client`, `openai-scala-count-tokens`, `openai-scala-guice` and
the envelope `openai-scala-all`.

### ⚠️ Upgrading from 1.3.x

**Recompile** - 1.4.0 is not binary compatible with 1.3.0 (case classes gained fields, service traits gained methods);
nothing public was removed. ws-client moves from 1.0.0 to 1.1.1.

**Source breaks** - typical code (building settings, calling services, reading results) compiles unchanged:
- positional pattern matches on `ReasoningConfig`, `CreateModelResponseSettings`, `Message.OutputContent` and
  `AssembledChatCompletion` (new fields, all defaulted);
- `UsageInfo.tupled` / `curried` are gone (Scala 2) - use `(UsageInfo.apply _).tupled`;
- your own implementations of `OpenAIService`, `OpenAIStreamedServiceExtra` or `SonarService` need the new methods;
- exhaustive matches meet new cases (`ChatChunk.ToolApprovalRequest`, `FinishReason.approval_required`, new
  `ServiceTier`, `ThinkingType` and image size / quality values).

**Behavior changes** (details below):
- streamed HTTP errors and in-band error frames fail classified (so the retry adapters retry them); Vertex AI errors are
  classified by gRPC status; native Sonar calls fail with `PerplexityScalaClientException`;
- per-model settings re-measured - the OpenAI conversions (now also dropping `stop` / `logit_bias` where rejected),
  Gemini thinking, the JSON-schema model list; OpenAI tool calls that keep reasoning go through the Responses API; no
  global `OpenAI-Beta: assistants=v2` header;
- refusals instead of silent drops: `setResponsesTools` outside the Responses API, `MCPServerTool(requireApproval)` on
  Anthropic and Gemini;
- new default models for image generation, web search, speech and transcription (the old ones are shut down);
- the typed stream finishes as `tool_calls` after tool calls; Responses reads are more lenient.

### New models

- **GPT-6.1 Sol** (DevDay 2026-09-29) - `ModelId.gpt_6_1_sol` plus Bedrock `openai.gpt-6.1-sol` (the `global.` and,
  since 2026-09-30, `us.` inference profiles), both with `json_schema` structured output. Reasoning is always on, so it gets the GPT-6
  **Astra** rules, not GPT-6 Sol's (live-verified 2026-09-29): `reasoning_effort` `none` / `minimal` → `low` (both APIs
  reject them), `max` → `xhigh` on chat completions (kept on the Responses API), sampling params stripped, `max_tokens` →
  `max_completion_tokens`, and function tools always go through the Responses API (chat completions rejects them with
  every effort) - a chat-only service fails fast. GPT-6 minors are now dispatched on the parsed version
  (`ChatCompletionSettingsConversions.gpt6Minor`; any newer GPT-6 minor gets the 6.1 rules). See `GPT61SolSmokeTest`.
- **GPT-6 Sol / Luna** - `ModelId.gpt_6_sol` / `gpt_6_luna`, plus Bedrock `openai.gpt-6-sol` / `openai.gpt-6-luna` /
  `openai.gpt-6-astra` (`us.` / `global.` inference profiles), all with `json_schema` structured output. Unlike GPT-6
  Astra they keep the GPT-5.6 rules: sampling params stripped, `max_tokens` → `max_completion_tokens`, `reasoning_effort`
  `max` → `xhigh` and `minimal` → `low` on chat completions while `none` is kept. There is no `gpt-6-terra` yet.
- **Tools keep reasoning on GPT-5.6 / GPT-6** - the chat completions API takes function tools from these models only with
  `reasoning_effort = none`, so the full OpenAI service now routes their `createChatToolCompletion` and typed
  `createChatToolCompletionStreamed` calls through the Responses API unless `none` is requested (GPT-6 Astra always). The
  Responses adapter keeps `max`, maps `minimal` → `low` (and `none` → `low` on Astra), and drops `temperature` / `top_p` /
  `top_logprobs`, which the Responses API rejects for these models. A chat-only service still forces `none`.
- **Claude Opus 5.5** - `NonOpenAIModelId.claude_opus_5_5` / `bedrock_claude_opus_5_5`: adaptive thinking with
  `output_config.effort` up to `max`, no sampling params, a 128k output cap, `json_schema` structured output on the Claude
  API (on Bedrock it rejects `output_config.format` like Opus 5, so the JSON helper uses prompt mode there), and no forced
  `tool_choice` - a forced tool is downgraded to `auto` plus a system instruction, as for Fable 5.1.
- **Claude Sonnet 5.5** - `NonOpenAIModelId.claude_sonnet_5_5` / `bedrock_claude_sonnet_5_5` (Bedrock serves it through
  the `global.` inference profile only): adaptive thinking with `output_config.effort` up to `max`, no sampling params, a
  128k output cap, `json_schema` structured output on the Claude API (prompt-mode JSON on Bedrock, which rejects
  `output_config.format`), and no forced `tool_choice` (downgraded to `auto` plus a system instruction). It rejects
  `thinking.type = disabled`; its lowest setting is the new `between_tools` (no up-front thinking), which
  `reasoning_effort = none` now maps to - `ThinkingType` gains `between_tools` and `disabled` (with
  `ThinkingSettings.betweenTools` / `disabled`), and the typed stream no longer adds a `display` to them.
- **OpenAI** - `ModelId.gpt_live_1` (the full-duplex voice model; Realtime API only). `gpt-3.5-turbo-instruct`,
  `gpt-3.5-turbo-1106`, `babbage-002` and `davinci-002` were shut down on 2026-09-28 (their deprecation notes say so now).
- **Other providers** (listed 2026-09-29) - Gemini `gemini-3.8-flash-tts` / `-flash-lite-tts`, `gemini-3.8-live` /
  `-live-extended-thinking` (Live API only) and `antigravity-preview-09-2026` / `-latest`; Mistral-hosted GLM 5.3
  (`zai-glm-5-3`) and `labs-leanstral-1-5-1`; Together AI `deepseek-ai/DeepSeek-V4.1-Flash`; Fireworks `ember-1`.
- **Meta Muse Glimmer 30B** - `NonOpenAIModelId.meta_models_muse_glimmer_30b` (Together AI): Meta's open-weights agentic
  model, a reasoning model (its reasoning arrives as `Thinking` chunks and counts toward `max_tokens`) with tools, image
  input and strict `json_schema` (added to `models-supporting-json-schema`). Fireworks lists it as `muse_glimmer_30b` for
  on-demand deployments only (not serverless). See `togetherai/MuseGlimmer30BSmokeTest`.

See `GPT61SolSmokeTest`, `GPT6SolLunaOpus55SmokeTest` and `anthropic/ClaudeSonnet55SmokeTest` for live walkthroughs.

### OpenAI DevDay 2026: service tiers, reasoning mode and multi-agent execution

- **`ServiceTier.priority` / `fast` / `ultrafast`** - `priority` and `fast` are the same Fast mode (a GPT-6 response
  reports `fast`, older models `priority`); `ultrafast` is the Ultrafast tier (about 6x the price and up to 6x the speed,
  US / global processing only), which only the Responses API serves - GPT-6 Astra as of 2026-09-29 (GPT-5.6 Sol in
  preview, GPT-6.1 Sol announced), while the chat completions API answers every model with 400 "Invalid service_tier
  argument". The full `OpenAIService` therefore routes a chat
  completion asking for it through the Responses API (sync, tools, the OpenAI-shaped and the typed stream); a chat-only
  service leaves it to the API.
- **Reasoning mode and context on the Responses API** - `ReasoningConfig.mode` (`ReasoningMode.standard` / `pro`: more
  model work for difficult tasks; GPT-6 models - GPT-5.5 and Bedrock reject it) and `ReasoningConfig.context`
  (`ReasoningContext.auto` / `current_turn` / `all_turns`). A Response echoing a value this client doesn't know yet
  (also for `effort`) reads it as absent instead of failing. From the chat interface,
  `settings.setResponsesReasoningMode(ReasoningMode.pro)` routes the call through the Responses API on the full service;
  everything that would send it to chat completions refuses it (`ResponsesChatCompletionSettingsOps.unsupportedResponsesSettings`,
  which also covers `setResponsesTools`).
- **Multi-agent execution (beta, GPT-6.1 Sol)** - `CreateModelResponseSettings.multiAgent = Some(MultiAgentConfig(...))`
  lets the model spawn, message and wait for subagents on the server; the client adds the required
  `OpenAI-Beta: responses_multi_agent=v1` header when it is enabled (sync and streamed; `enabled = false` needs none). The run's items - `MultiAgentCall`,
  `MultiAgentCallOutput`, `AgentMessage` - and every message carry the producing agent (`AgentTag`, `/root` or
  `/root/<task>`), valid as input for a stateless follow-up too; `Response.outputText` / `outputMessageContents` are the
  root agent's answer only (the subagents' messages, which the API interleaves with it, are in `subagentMessages`). From
  the chat interface `settings.setResponsesMultiAgent()` routes the call through the Responses API (refused on chat-only
  services); the typed stream shows the delegation as server-side `multi_agent.<action>` tool calls / results, the
  subagents' messages as `Other("subagent.message", ...)`, and never asks for reasoning summaries, which the API rejects
  with multi-agent (live-verified 2026-09-30). See `responsesapi/CreateModelResponseMultiAgent`.
- `ChatCompletionSettingsConversions.chatRequiresResponsesAPI(settings)` - the one predicate for settings only the
  Responses API can serve (approval decisions, Responses-native tools, a reasoning mode, multi-agent execution, the
  Ultrafast tier).
- **No always-on `OpenAI-Beta: assistants=v2` header any more** - the Assistants API it opted into is shut down (vector
  stores answer without it), and OpenAI reads only the FIRST `OpenAI-Beta` header of a request (live-verified
  2026-09-30), so the global header masked per-call betas such as `responses_multi_agent=v1` (a 400).

### 🔥 OpenAI Agents API (beta)

- **`OpenAIAgentsService`**, part of the full `OpenAIService` (every call sends `OpenAI-Beta: agents=v1`): durable cloud
  agents on a managed Codex harness - reusable agents (`createAgent` / `listAgents` / `getAgent` / `updateAgent` /
  `deleteAgent`), sessions (`createAgentSession` / `getAgentSession` / `listAgentSessions` / `updateAgentSession` /
  `deleteAgentSession`), input events (`sendAgentSessionEvents`: messages, client function results, cancellation,
  computer-use approvals; `Idempotency-Key`), a session's items / turns / subagents (incl. a subagent's items and turns),
  artifacts (incl. their content as a byte stream) and environments (templates, files - as JSON).
- **Streaming** on the streamed service: `createAgentSessionStreamed(settings, input)` - the create call's own stream,
  which the server closes once the session idles - and `streamAgentSessionEvents(sessionId)`, the subscription the server
  holds open (heartbeats every 15 s; end it with `.via(AgentSessionEvents.untilSettled())`). Typed `AgentSessionEvent`s
  (`SessionUpdated`, `TurnUpdated`, `ItemAdded` / `ItemDone`, text / reasoning-summary deltas, command output, `Error`)
  and `AgentSessionItem`s (messages with their `commentary` / `final_answer` phase, reasoning, client function calls and
  outputs, MCP calls, commands, web searches); everything else - content parts, environment and subagent events, subagent
  call items, computer use - arrives raw (`Other`), never failing a stream. `AgentSessionEvents.finalAnswer` collects the
  answer.
- Domain: `AgentConfig` (model, instructions, reasoning, text, service tier incl. `ultrafast`, tools, multi-agent),
  `AgentTool` (`Function`, `Mcp` over `Http` / `Stdio`, `WebSearch`, `ComputerUse`, `ToolSearch`,
  `ProgrammaticToolCalling`, `Raw` for anything else), `AgentEnvironment` (`NoEnvironment`, `OpenAIHosted`,
  `SelfHosted`), `AgentSessionInput`, `AgentRequiredAction` (a pending function call's arguments are a JSON object).
- Live facts (2026-09-30), also in the scaladoc: a client function call pauses the session (`requires_action`) until its
  result is posted - the created session's stream stays open, so post the result and keep consuming; a subscription
  opened on an idle session delivers the next turn (subscribe first, then send), one opened mid-turn replays the turn's
  items without text deltas; a session paused mid-turn cannot be deleted before it is cancelled (409). See
  `agents/OpenAIAgentsApiSmokeTest` (six live sections incl. a hosted sandbox command and a multi-agent session).
- **`service.agentsAsChatCompletion(...)`** (`OpenAIAgentsChatCompletionService`): the OpenAI chat-completion view of the
  Agents API - each call runs one session turn with an inline agent (`settings.model`, system messages as instructions,
  reasoning effort, verbosity, service tier, json_schema output as the agent's text format - closed objects, the API
  validates strictly - the call's function / MCP tools plus the adapter's `agentTools`, optional multi-agent) or a
  reusable `agentId`, in the adapter's `environment` (none by default, or an OpenAI-hosted sandbox). The typed stream
  reports the `final_answer` messages as `Text`, the agent's `commentary` and reasoning summaries as `Thinking`, commands
  (plus `CodeExecution*`), MCP calls, web searches and subagent calls as server-side tool calls / results. Client function
  tools work as a chat tool loop: a call pauses the session (`Finish(tool_calls)`, the session kept), and the next call
  carrying the `ToolMessage`s resumes it - subscribe, post the results once the subscription is live, skip the replayed
  items. A turn's session is settled at the turn's end, before its final chunks go out (a pause registered, a finished
  session's DELETE started and tracked), so neither a resume nor `close()` - which waits for cleanups still in flight -
  can overtake it, even after a consumer that stopped reading at the `Finish`; a turn that failed or was abandoned
  mid-way is cancelled, then deleted; a session stays paused - and resumable - until a resume has posted its results;
  `close()` cancels and deletes paused ones. History is folded into one labeled user message (the API takes user
  messages only; a deprecated `MessageSpec` by its role); a json_schema is always closed, the map form too; `error`
  session events are classified by their code (transient ones retryable); file content parts are refused. Live:
  `OpenAIAgentsApiSmokeTest`, five adapter sections.
- `io.cequence.openaiscala.service.ServerSentEvents` - the SSE decoder over a raw byte stream (comment heartbeats, CRLF
  framing, multi-line data, a non-SSE error body surfaced), moved to core from the Perplexity module, which now uses it.

### 🔥 Human approval mid-stream (typed stream)

- A run the provider pauses until a tool call is approved now surfaces on the typed stream as one
  `ChatChunk.ToolApprovalRequest` per pending call followed by `Finish(FinishReason.approval_required)`
  (`AssembledChatCompletion.toolApprovalRequests` / `awaitingApproval` / `approveAll` / `denyAll`), and is resumed by a
  second call carrying the decisions - `request.approve` / `request.deny(reason)` via
  `ToolApprovalSettingsOps.setToolApprovalDecisions`:
  - **OpenAI** (Responses API): `MCPServerTool(requireApproval = true)` (or a raw `MCPTool`) pauses the run. Such a run
    is stored by default (only when a tool may actually ask - Zero-Data-Retention organisations pass `store = false`)
    and the resume continues it by `previous_response_id`, sending the same tools and only the answers plus the
    outputs of the paused response's own client function calls (looked up from the stored response; outputs it already
    had are not sent again) - so reasoning and executed MCP calls carry over and a run may pause several times. With
    an explicit `store = false` the adapter replays the answered requests instead (one pause deep). The sync
    `createChatToolCompletion` and `createChatCompletion` report `finish_reason = "approval_required"` with
    `response.toolApprovalRequests`.
  - **Anthropic Managed Agents**: a native typed stream for `managedAgentAsOpenAI` - tools with an `always_ask` / `auto`
    permission policy pause the session, which is kept until a resume posts the `user.tool_confirmation`s to it (and
    kept when a resume can be retried: its confirmations were not applied, or its next pause could not be looked up);
    the typed stream also reports the agent's tool calls and results, usage and a proper finish reason, deletes a
    finished (or failed) session before completing, rides out `session.error`s the platform retries, and streams on
    through the idle the session reports between the confirmations of one resume. An `exhausted` session error (the
    turn is dead) now fails the call classified - on the sync path too - as does an event stream that closes before
    the turn ended. `PermissionPolicy.auto` added; a confirmation's `deny_message` is only sent with a denial.
  - Everything that cannot pause or resume now refuses instead of silently misbehaving: a call carrying decisions is
    refused by every other adapter / entry point (rather than starting a fresh run), and
    `MCPServerTool(requireApproval = true)` is refused by Anthropic's MCP connector, Gemini and Perplexity's
    `agentAsOpenAI` (rather than running the calls unapproved - it also refuses a raw `MCPTool` whose explicit
    `requireApproval` may ask). Responses-native tools (`setResponsesTools`) now route to the Responses API on the
    full OpenAI service's `createChatCompletion` / `createChatToolCompletion(Streamed)`; every other entry point (and a
    chat-only service) refuses them instead of dropping them, and the adapter-only `extra_params` keys are no longer
    sent to the chat completions API.
  - **Or let a callback answer**: `createChatToolCompletionStreamedWithApprovals(messages, tools, ...) { request => ... }`
    (on every streamed service) asks the callback (`ToolApprovalRequest => Future[ToolApprovalDecision]`) about each
    pending call, resumes the run with the answers and joins all rounds into one stream that ends with the final
    answer - one `Start`, no intermediate `Finish(approval_required)`, tool-call ordinals continuing, usage summed. It
    stops, paused as before, after `maxApprovalRounds` resumes (default 10) or when a paused round also asks for client
    function calls. `UsageInfo.sum` adds up usage.
  - `ChatChunk` gains a case (`ToolApprovalRequest`) and `FinishReason` a value (`approval_required`): exhaustive
    matches over them need a new branch.
  - See `CreateChatToolCompletionStreamedWithApproval` (resuming by hand) and
    `CreateChatToolCompletionStreamedWithApprovalCallback` (the callback), both live-verified on both providers - the
    latter with a two-pause OpenAI run and two parallel confirmations on Managed Agents.

### TypeSafe (Jev): confidence fields

- The OpenAI adapter (`TypeSafeServiceFactory.asOpenAI`) fills **confidence fields** instead of asking for them: a
  `number` property named `<field>_confidence` or `<field>Confidence` next to a sibling `<field>` (at any depth; both
  spellings may be declared) is dropped from the questions and filled with System One's confidence in that field's
  answer, right after it, rounded to 4 decimals - a boolean's probability of the emitted answer, a choice's / score's
  `confidence`, the weakest option of a multi-select, the minimum over everything under an object. A confidence field
  without a sibling is planned (and refused) as usual; a non-number one is refused. See `SchemaQuestions` and
  `TypeSafeOpenAIAdapterScenarios` (7b).

### 🔥 Liquid AI d1 - a second System One provider

Liquid AI's first decision model **d1** (launched 2026-09-30) is served on the same System One API as TypeSafe's Jev, so
the typesafe-client reaches it unchanged - only the host, the key and the model differ:
- **Works - decisions**: `TypeSafeServiceFactory.liquid()` / `liquidWithEngine(engine)` for the native `systemOne` /
  `listModels`, and `liquidAsOpenAI()` - the Jev OpenAI adapter, `json_schema` structured output only (base
  `https://api.liquid.ai/decisions`, `LIQUID_API_KEY`, model `NonOpenAIModelId.liquid_d1_free` = `d1:free`, listed in
  `models-supporting-json-schema`).
- **Not yet - chat**: Liquid's OpenAI-compatible surface is `ChatProviderSettings.liquid`
  (`https://api.liquid.ai/openai/v1/`); it answers in OpenAI's format but lists no chat models for a free-tier key.
- **d1 vs Jev** (live 2026-09-30, the free tier): the answers agree and d1 bills no output tokens; d1 takes ~340 ms per
  call plus ~30 ms per question beyond three (1,517 ms at 40 questions) - and far more under load (medians up to 6.7 s
  in a later run) - Jev a flat ~240-270 ms. The free tier was
  intermittently unavailable on launch day (stretches of 429 `model_unavailable`, seconds-long answers right after one) -
  `TypeSafeServiceAdapters.retry` treats a 429 as transient.
- Liquid's error bodies come in OpenAI's shape; they are classified by status into the same `TypeSafeScala*Exception`s,
  and the exception's `errorType` now falls back to the body's `error.code` / `error.type` (e.g. `model_unavailable`).
- See `typesafe/LiquidD1SmokeTest`: the models, a native call, the OpenAI adapter, Jev side by side and a latency
  benchmark.

### ws-client 1.1.1 - classified streaming errors

- Upgraded to `io.cequence:ws-client-*:1.1.1`. A streamed request answered with a non-2xx status now fails the stream
  with a structured `CequenceWSHttpStatusException` (status + bounded body) instead of emitting the error body as stream
  data. Every streamed service now extends the new `ClassifiedStreamingWSClient` (openai-core) and streams through
  ws-client's service-level stream methods, which route it through the service's own `handleErrorCodes` - OpenAI chat /
  completions / Responses, Anthropic messages / batch results / Managed Agents session events / Bedrock, Gemini,
  Perplexity Sonar / Agent / Responses - so streamed calls fail with the same classified exceptions and `Retryable`
  verdicts as the non-streamed ones (e.g. a 429 is an `OpenAIScalaRateLimitException`, not an unclassified failure).
  `StreamErrorMappingConventionSpec` fails the build on any engine-level stream call left without the mapping. The
  OpenAI streamed services now mix in `HandleOpenAIErrorCodes`.
- **In-band stream errors classified**: an `{"error": ...}` frame inside a 200 stream (a mid-stream Anthropic
  `overloaded_error`, an OpenAI `server_error`, a Gemini `UNAVAILABLE`, a Perplexity `code: 429`) used to fail the stream
  with a plain, never-retried `OpenAIScalaClientException`; it is now classified like the HTTP status it stands for
  (from its numeric `code`, Google `status` or OpenAI / Anthropic `type` - `InBandStreamErrors`).
- The Gemini OpenAI adapter now also repacks errors raised DURING its streams onto `OpenAIScala*` (before only the setup
  future was repacked; Anthropic already did it). Pinned per provider against a local server:
  `StreamedHttpErrorsWireSpec` (OpenAI), `AnthropicStreamedHttpErrorsWireSpec` (direct API, batch results, session
  events, Bedrock, adapter), `GeminiStreamedHttpErrorsWireSpec` (native + adapter) and `SonarAgentWireSpec`
  (Perplexity).
- **Vertex AI errors classified by canonical status** (`vertexai/service/impl/VertexAIErrors`): the adapter maps every
  gRPC status (`RESOURCE_EXHAUSTED` -> rate limit, `UNAVAILABLE` -> overloaded, `DEADLINE_EXCEEDED` -> timeout,
  `INTERNAL` / `UNKNOWN` / `DATA_LOSS` -> server error, `UNAUTHENTICATED` / `PERMISSION_DENIED` -> unauthorized, a
  token-count `INVALID_ARGUMENT` -> token count exceeded, the rest -> client error) by status rather than by exception
  class, finds the gax / raw gRPC exception anywhere in the cause chain, and keeps it as the cause. The batch-prediction
  REST service, which had no error classification at all, now classifies Google's error bodies by `error.status`
  (falling back to the shared HTTP policy, now `OpenAIErrorCodes` in openai-core - `HandleOpenAIErrorCodes.toException`
  delegates to it) and maps transport timeouts / unknown hosts, so
  429 / 503 / 5xx are `Retryable`.
  Pinned end to end: `VertexAIStreamedErrorsSpec` (the real SDK over a scripted transport stub - failures at stream
  open, mid-stream after a delivered chunk, wrapped, and unary), `VertexAIBatchHttpErrorsWireSpec` (local server) and
  `VertexAIErrorsSpec` (every status).

### 🔥 Perplexity Agent API

`SonarService` gains Perplexity's Agent API (`/v1/agent`, `/v1/models`), the successor of the Sonar chat completions API:
`createAgentResponse` / `createAgentResponseStreamed` (typed `AgentStreamEvent`s; an SSE decoder that accepts LF and CRLF
framing and surfaces non-SSE error bodies), `retrieveAgentResponse` (404 -> `None`), `resumeAgentResponseStream`
(`starting_after` reconnect), `cancelAgentResponse`, `listAgentResponseFiles`, `downloadAgentResponseFile` and
`listAgentModels`. Typed inputs (text, message / function-call replay, image parts), every tool of the spec (web search
with filters and location, fetch URL, finance / people search, sandbox, custom functions, MCP, connectors, raw), skills,
profiles, presets, structured output, background mode; unknown output items and events are kept raw, never dropped.
Verified against Perplexity's OpenAPI document (vendored; every output item and event schema decoded in minimal and
maximal form, every written request validated) and the documented response examples, plus a local-HTTP wire spec.
Errors are a native hierarchy (`PerplexityScalaClientException`: `Unauthorized`, `InvalidRequest` / `InvalidModel`,
`NotFound`, `RateLimit`, `ClientTimeout`, `ServerError` / `EngineOverloaded`, `ClientUnknownHost`), classified by HTTP status
and Perplexity's `error.type` (bodies collected live), carrying `httpCode` / `errorType` / the `x-request-id` via
`ProviderErrorDetails`; `PerplexityRetryable` says which to retry, and a streamed request's error body is classified by its
`code` too. Live-verified 2026-09-25 (`PerplexityAgentApiSmokeTest`: models, web search run, structured output, streaming,
custom function round trip, multi-turn, background submit / retrieve / cancel, 404).
`PERPLEXITY_API_KEY` now works next to `SONAR_API_KEY`; `SonarServiceFactory` takes an optional `baseUrl`.

`SonarServiceFactory.agentAsOpenAI()` - an OpenAI chat-completion service (chat, function tools, JSON, typed and legacy
streaming, web search) on the Agent API through Perplexity's OpenAI-compatible `/v1/responses` alias: a small
Responses service in the Perplexity module behind the core `OpenAIResponsesChatCompletionService`; errors are the shared
`OpenAIScala*` exceptions with the Perplexity exception as the cause (so the retry adapters work). Live-verified
(`PerplexityAgentAsOpenAISmokeTest`).

### Changed
- **`createChatFunCompletion` works again** - the deprecated legacy `functions` API sends the function objects
  themselves; it sent the tools' `{"type": "function", "function": ...}` wrapper, which the API now rejects with a 400
  ("Missing required parameter: 'functions[0].name'", found by the 2026-09-30 example sweep). A non-function tool fails
  the returned Future.
- **Typed stream: a turn that streamed tool calls finishes as `tool_calls`** on every OpenAI-compatible provider, also
  when the provider answers `stop` - OpenAI itself does so for a forced `tool_choice` (live-verified 2026-09-29), as does
  Together AI's Muse Glimmer. The provider's value stays in `Finish.providerReason`; the non-streamed `finish_reason`
  is the provider's own text, as before.
- **Model routing and conversions re-measured** against the live chat completions API (41 OpenAI models x 23
  parameter cases, raw and through the client - `OpenAIConversionsAudit`), fixing every missing conversion found:
  per-family `reasoning_effort` mappings (gpt-5: `none`->`minimal`, `xhigh`/`max`->`high`; 5.1: `minimal`->`low`,
  `xhigh`/`max`->`high`; 5.2 / 5.4 / 5.5: `minimal`->`low`, `max`->`xhigh`; o-series: `none`/`minimal`->`low`, `max`->`xhigh`,
  logprobs dropped); 5.1 / 5.2 penalties now kept without reasoning (they were always zeroed); a `gpt-5-search-api` rule
  (temperature / top_p / penalties rejected even at defaults, reasoning_effort dropped); GPT-5 dispatched on the parsed
  minor version (`gpt-5.10` is no longer treated as 5.1, future minors get the 5.6 rules) and the o-series by pattern
  (future-proofing: the ids the old set missed are Responses-only or shut down); GPT-5.4 / 5.5 tool calls with an explicit
  effort go through the Responses API on the full service (chat completions rejects the combination), while `none` is
  kept; GPT-5.4 `logprobs` kept without reasoning except on the two dated snapshots that 403 it; tool calls on
  `gpt-5-search-api` (which supports none) fail fast with a clear error.
- **`stop` / `logit_bias` dropped where OpenAI rejects them** (measured 2026-09-30 on 37 chat models, raw and through the
  client): every GPT-5.x and GPT-6 model (with any `reasoning_effort`, `none` included), `chat-latest` and
  `gpt-5-search-api` reject both ("Unsupported parameter"), the o-series rejects `logit_bias` and - except `o1` /
  `o3-mini` - `stop`; they are now dropped with a warning instead of failing the call. Bedrock's OpenAI models reject
  `stop` too and accept `logit_bias` but ignore it (a +100 bias changes nothing), so it is dropped there as well. The
  non-reasoning models (gpt-3.5 / 4 / 4o / 4.1) keep both. `OpenAIConversionsAudit` gained the cases and an
  `AUDIT_CASES` filter.
- **Gemini thinking** re-measured per model (`GeminiThinkingAudit`): the rolling aliases (`gemini-flash-latest` etc.) and
  `nano-banana-pro*` now get thinking levels (reasoning_effort was dropped for them), the 3.1 Flash image models get only
  MINIMAL / HIGH, `gemini-2.5-flash-image` gets no thinking config.
- `models-supporting-json-schema`: added `gpt-4o-mini`, `gpt-5-search-api`, `gemini-2.5-flash-lite`, `grok-4.7`
  (registered too); the Bedrock cross-region spelling of an OpenAI model matches its bare id. The Anthropic max-output
  table resolves by the longest matching id. `gpt-4o(-mini)-search-preview` deprecated (404).

- Responses API reads are tolerant of Responses-compatible providers: output items of an unknown type are skipped with a
  warning instead of failing the whole response, and an unknown `truncation` value reads as `None` (Perplexity sends
  `search_results` items and `"truncation": ""`). Malformed items of known types still fail.

### Deprecated

- **Assistants API** - the 26 `OpenAIService` methods for assistants, threads, thread messages, runs and run steps are
  `@deprecated`: OpenAI shut the Assistants API down on 2026-08-26 (its endpoints now return 404). Use the Responses API
  (`createModelResponse`, `createModelResponseStreamed`) instead. Vector stores are unaffected. Streamed runs
  (`stream = true`, [#87](https://github.com/cequence-io/openai-scala-client/issues/87)) will not be added.
- **Dead and retiring models** - 225 model-id constants are `@deprecated`, each with its source and date:
  - OpenAI: every id with a `shutdown_date` in `/v1/models` (past or scheduled - e.g. `gpt-3.5-turbo-instruct`,
    `davinci-002`, `babbage-002` on 2026-09-28, `gpt-4*` / `gpt-3.5-turbo` / `o1*` / `o3-mini` / `o4-mini` /
    `gpt-image-1` on 2026-10-23, `whisper-1` on 2027-02-26) plus the ids OpenAI no longer serves at all (ada / babbage /
    curie / davinci, `dall-e-2/3`, `o1-preview/mini`, `gpt-4-32k`, `gpt-4.5-preview`, `text-moderation-*`, ...)
  - Anthropic: the retired Claude 2 / Instant / 3 / 3.5 / 3.7 / Opus 4 / Sonnet 4 / Opus 4.1 ids (retirement dates from
    Anthropic's deprecation page) and the Bedrock ids no longer in its catalog
  - Gemini API: the 1.0 / 1.5 / 2.0 families and the dated 2.5 preview / experimental ids (404 on 2026-09-25)
  - Perplexity: `sonar-reasoning`, `r1-1776`, `llama-3.1-sonar-*`
- **Dead and retiring endpoints** - `createEdit` (gone), `createImageVariation` (gone with dall-e-2),
  `createAudioTranslation` (whisper-1 only, shuts down 2027-02-26), `createCompletion` on `OpenAIService` (OpenAI's
  last completions models shut down 2026-09-28; `OpenAICoreService` keeps it for OpenAI-compatible servers), and the
  Sonar chat completions calls - `SonarService.createChatCompletion(Streamed)` and `SonarServiceFactory.asOpenAI`
  (Perplexity ends that API on 2026-09-27; use the Agent API above).
- **dall-e-only image options** - `ImageSizeType.Small` / `Medium` / `LargeLandscape` / `LargePortrait` and
  `ImageQualityType.standard` / `hd`; new `gpt-image` values `ImageSizeType.Landscape` / `Portrait` / `Auto` and
  `ImageQualityType.low` / `medium` / `high` / `auto`.

### Changed defaults

- `createImage` / `createImageEdit` default to `gpt-image-2` (the API no longer picks a model, dall-e is shut down).
- `createChatWebSearchCompletion` defaults to `gpt-5-search-api` (`gpt-4o-search-preview` is shut down).
- `createAudioSpeech` defaults to `gpt-4o-mini-tts` (was `tts-1-1106`), `createAudioTranscription` to `gpt-transcribe`
  (was `whisper-1`).
- Examples moved off every retired model; `CreateEdit` was removed and `CreateChatCompletionWithO1` became
  `CreateChatCompletionWithO3`.

## 1.3.0 (2026-09-18)

292 commits since v1.2.0 (2025-04-23), 646 files, +69k lines. Three release candidates along the way
(RC.1 2025-11-05, RC.2 2026-03-06, RC.3 2026-06-11). Everything below is live-verified against the
providers unless stated otherwise.

Artifacts (Scala 2.12 / 2.13 / 3): `openai-scala-client`, `openai-scala-client-stream`,
`openai-scala-anthropic-client`, `openai-scala-google-gemini-client`, `openai-scala-google-vertexai-client`,
`openai-scala-perplexity-sonar-client`, `openai-scala-typesafe-client` (new), `openai-scala-claude-agent-client` (new),
`openai-scala-count-tokens`, `openai-scala-guice`, and the new envelope `openai-scala-all`.

---

### 🔥 TypeSafe AI System One (`Jev`) - new `typesafe-client` module

A client for a decision model, not a chat model. You send a `state` (text or JSON) plus named, typed
questions and get typed answers with calibrated probabilities in ~100 ms.

- `TypeSafeService.systemOne(state, questions)` with `ChoiceQuestion` (one of a fixed set),
  `ScoreQuestion` (a level on an ordered rubric) and `NoulQuestion` (yes/no); typed `ChoiceAnswer` /
  `ScoreAnswer` / `NoulAnswer` (probabilities, confidence, `ranked`, `mostLikelyLevel`, expected score);
  unknown answer types arrive as `UnknownAnswer`. `listModels`. Env `TYPESAFE_API_KEY`
  (optional `TYPESAFE_BASE_URL`, `TYPESAFE_DEFAULT_MODEL`), same as the official SDKs.
- Model ids `NonOpenAIModelId.jev_latest` / `jev_preview` / `jev_1_13_0` with pricing ($0.042 / 1M input
  tokens, output free), the ~32k-token input limit and the rate limits documented on the constants.
- **OpenAI adapter** `TypeSafeServiceFactory.asOpenAI()` - an `OpenAIChatCompletionService` for
  `json_schema` structured output only: the schema becomes the questions (boolean → noul, string enum →
  choice, numeric enum or a small `minimum`..`maximum` range → score, array of string enum →
  multi-select, nested objects), the messages become the state (`TypeSafeChatMapping.toState` /
  `toQuestions` preview it), the assistant content is a JSON document of the schema, and the
  `SystemOneResponse` rides in `originalResponse`. Works unchanged with `createChatCompletionWithJSON`,
  routers, retry, logging and interception adapters. Only `model`, `response_format_type`, `jsonSchema`
  and `n = 1` are honoured; every other setting is dropped with one warning naming it; free-form
  strings, plain requests, `n > 1`, tools, streaming and images are refused before any I/O.
  `setTypeSafeNoulThreshold` tunes the yes/no cut-off.
- Native exception hierarchy `TypeSafeScalaClientException` classified by status and body
  (`Unauthorized`, `TokenCountExceeded`, `ApiUsage`, `InvalidRequest` with `violations`, `NotFound`,
  `ClientTimeout`, `RateLimit`, `EngineOverloaded`, `ServerError`), each carrying `httpCode`,
  `errorType` and the `x-typesafe-request-id`; `TypeSafeRetryable` + `TypeSafeServiceAdapters.retry`;
  repacked to `OpenAIScala*` by the adapter with the native exception as the cause.
- `JsonSchema.Integer` / `Number` gained `minimum`, `maximum` and `enum` (core). OpenAI honours them in
  strict mode, Anthropic honours `enum` and the adapter strips the bounds (Anthropic 400s on them),
  Gemini / Vertex AI read only the description.
- `TypeSafeServiceFactory.withEngine(engine)` shares one HTTP engine with the other providers. Wire format
  pinned against the published OpenAPI spec and the Python SDK fixtures; 84 tests; live smoke test,
  15-scenario adapter walkthrough and a message-mapping benchmark under `examples/typesafe`.

### 🔥 Typed streaming and unified tool calls (`ChatChunk`)

One provider-neutral event stream for text, thinking, tool calls and tool results.

- `createChatToolCompletionStreamed(messages, tools, responseToolChoice, settings)` and the tool-less
  alias `createChatCompletionStreamedTyped` return `Source[ChatChunk, NotUsed]`. The sealed ADT
  (`domain/response/ChatChunk.scala`): `Start`, `Text`, `Thinking`, `ThinkingSignature`,
  `RedactedThinking`, `ToolCallStart` / `ToolCallDelta` / `ToolCall`, `ToolResult` (`serverSide` flag),
  `CodeExecution(Result)`, `WebSearch(Result)`, `Image`, `Refusal`, `Citation`, `Finish`, `Usage`,
  `Other(kind, raw)` (nothing is dropped), plus the control events `Retry(attempt, model)` and `Done`.
  `source.assembled` folds into `AssembledChatCompletion`; `source.texts` is the legacy string view.
- Native mappers: OpenAI and every OpenAI-compatible provider via `ChatChunks.fromOpenAIChunks`
  (handles `delta.tool_calls`, `reasoning_content` / `reasoning`, deduplicates repeated `usage`;
  live-verified on Grok, Groq, Cerebras, Fireworks, DeepSeek); Anthropic (thinking with
  `display = summarized`, server-tool results, MCP connector, `pause_turn` continuation); Gemini
  (thoughts, function calls, code execution, grounding, server-executed MCP); Vertex AI (protobuf parts,
  `setVertexAIIncludeThoughts`).
- **Responses API streaming**: `createModelResponseStreamed(inputs, settings)` returns
  `Source[ResponseStreamEvent, NotUsed]` (typed SSE events, unknown ones as `UnknownEvent`) and
  `createModelResponseStreamedTyped` maps them to `ChatChunk`. `OpenAIResponsesChatCompletionService`
  runs chat completions over the Responses API (`responsesAsChatCompletion`,
  `createChatToolCompletionStreamedViaResponses`); GPT-6 function tools are routed there automatically.
- **Provider-neutral MCP servers and skills**: `ChatCompletionTool.MCPServerTool` and
  `ChatCompletionTool.SkillTool` go in `tools` next to `FunctionTool`. OpenAI routes them through the
  Responses API (`mcp` tool, skills as one hosted `ShellTool` container); Anthropic maps them to
  `mcp_servers` and `container.skills` + code execution; Gemini to one `mcpServers` tool; Vertex AI refuses
  them explicitly. Chat-only services fail fast with an explanatory exception.
- Anthropic SSE frames are now capped at 1 MB (ws-client's 20 KB default broke web-search result blocks);
  Gemini streams as real SSE (`alt=sse`, CRLF framing); Sonar's frame cap raised likewise.
- Deprecated: the `<think>`-tag filtering helpers in `MessageConversions` - use `reasoningText` /
  `ChatChunk.Thinking`.

### 🔥 Unified batch processing

Provider-agnostic batches at ~50% of the standard cost, with the same API on every provider that has one.

- `OpenAIChatCompletionBatchService`: `createChatCompletionBatch`, `getChatCompletionBatch`,
  `retrieveChatCompletionBatchResults`, `cancelChatCompletionBatch`, `deleteChatCompletionBatch`
  (mixed into `OpenAIService`). Domain `ChatCompletionBatchRequest`, `ChatCompletionBatchInfo`,
  `ChatCompletionBatchStatus`, `ChatCompletionBatchResultItem` / `ChatCompletionBatchTypedResultItem[T]`.
- Implemented natively for OpenAI (Batch API), Anthropic (Message Batches), Anthropic on Bedrock
  (batch inference jobs staged through S3, `bedrockAsOpenAIWithBatchSupport`), Gemini (Batch Mode with
  automatic JSONL upload through the Files API) and Vertex AI (batch prediction jobs staged through Cloud
  Storage, `asOpenAIWithBatchSupport`).
- `chatCompletionBatchEmulated(service)` runs batches as parallel synchronous calls for providers without
  a batch endpoint. Routers: `chatCompletionBatchRouter`, `chatCompletionBatchRouterMapped` and the
  mixed variants that combine batch-capable and chat-only providers in one map.
- Typed helpers: `createChatCompletionBatchAndWaitForResults` (polling + cleanup) and
  `createChatCompletionBatchWithJSON[T]` with model failover; `OpenAIScalaBatchTimeoutException`
  (deliberately not retryable); `chatCompletionInputWithBatch` batch-preserving input adapter;
  `extra_params` spread into the JSONL bodies. Live VLM smoke tests across all batch paths.

### 🔥 HTTP engine sharing and the multi-backend groundwork (ws-client 1.0)

- Migrated to `io.cequence:ws-client-*:1.0.0` (a Maven Central release, no SNAPSHOT). Engines are now
  **site-stateless**: an engine is the HTTP client + pool + actor system, each service holds a
  `SiteBinding` (base URL, auth, error taxonomy). Every service created via the plain factories owns a
  private engine and closes it with `service.close()`; the actor system's threads are daemon.
- **One engine for many services, across providers**: `StreamedEngineRegistry.outputStreamed()` plus
  `withEngine(engine)` on `OpenAIServiceFactory`, `AnthropicServiceFactory`, `GeminiServiceFactory`,
  `SonarServiceFactory`, `TypeSafeServiceFactory`, `VertexAIServiceFactory.batchPredictionWithEngine`
  and the Bedrock variants. A service on a shared engine never closes it; `engine.close()` is the one
  teardown. `engine.copy(TransportSettings(...), reuseExecContext = true)` gives a service different
  timeouts on the same actor system.
- Timeouts are client-level (`TransportSettings(timeouts)`, every factory takes
  `timeouts: Option[Timeouts]`, milliseconds; the `*Sec` config keys are seconds). A caller-supplied
  `Materializer` is no longer accepted or needed by any factory, including the Guice provider.
- **Akka / Pekko readiness**: the artifacts are now the Akka-flavoured `ws-client-core-akka`,
  `ws-client-play-akka`, `ws-client-play-akka-stream`; ws-client also ships Pekko engines and backend-only
  JDK / sttp engines behind the same SPI. Synchronous calls already run unchanged on the Pekko engine
  (verified); streaming is still pinned to `akka.NotUsed` / `Source` in this repo's public API and will be
  abstracted in a later release. Embedding in an existing Akka app: build the engine on your materializer
  and pass it to `withEngine`.
- Engine selectable with `-Dws-client.engine=<id>`; `apiKey` config is optional with a descriptive
  failure at use time.

### 🔥 Claude Agent Client - new `claude-agent-client` module

- Wraps the `claude` CLI as a subprocess (NDJSON over stdin/stdout, Claude Agent SDK protocol) so an
  application can drive Claude Code sessions and bill against a Claude subscription rather than API tokens.
- `ClaudeAgentServiceFactory.startSession(settings)` → `ClaudeAgentService`: `ready`, `events`
  (`Source[ClaudeAgentEvent, NotUsed]`, BroadcastHub-backed so it can be subscribed more than once),
  `send`, `sendToolResult`, `respondToolPermission` (`PermissionDecision.Allow/Deny`), `interrupt`,
  `sendControlRequest`, `completion`, `sessionId`. Events: `SystemInit`, `Assistant` (reusing the
  Anthropic content-block codecs), `UserEcho`, `ResultSuccess` / `ResultError`, `StreamDelta`,
  `ToolPermissionRequest`, `Unknown` (each with the raw JSON).
- `ClaudeAgentSettings` covers model, system prompt (set or append), allowed / disallowed tools,
  permission mode, max turns, cwd, resume / continue / fork session, partial messages, executable path,
  env and extra args. Requires the `claude` CLI installed and authenticated (subscription login or
  `ANTHROPIC_API_KEY` / `ANTHROPIC_AUTH_TOKEN` / `CLAUDE_CODE_OAUTH_TOKEN`).

### Anthropic Managed Agents

- The full Managed Agents REST API (beta `managed-agents-2026-04-01`) on `AnthropicService`: agents (+
  versions), environments (+ the self-hosted work queue: poll, acknowledge, heartbeat, stop, stats),
  sessions (events incl. SSE `streamSessionEvents`, resources, threads), deployments (+ runs, pause /
  unpause), vaults, credentials (incl. MCP OAuth validation), memory stores (memories + versions +
  redaction). Domain package `anthropic.domain.managedagents`, per-method `@see` doc links.
- `managedAgentAsOpenAI` / `managedAgentAsOpenAIWithAuthToken` expose an agent as an
  `OpenAIChatCompletionService`. Not available on Bedrock.

### Anthropic client

- **Auth**: API key; static bearer / OAuth tokens (`forAuthToken`, `asOpenAIWithAuthToken`;
  `ANTHROPIC_AUTH_TOKEN` → `CLAUDE_CODE_OAUTH_TOKEN_ALTERNATIVE` → `CLAUDE_CODE_OAUTH_TOKEN`);
  `ant auth` profiles with automatic refresh (`forOAuthProfile`); `forAuthTokenProvider`; and
  `customInstance(coreUrl, requestContext)` for Anthropic-compatible endpoints (e.g. MiniMax).
- **Bedrock**: SigV4 (`forBedrock`, with `inferenceProfilePrefix` for `eu.` / `us.` cross-region
  profiles), STS session tokens minted in-process (`forBedrockWithSessionToken`), Bedrock API keys
  (`forBedrockWithBearerToken`), Bedrock Mantle (`forBedrockMantle`), batch inference jobs, structured
  outputs relocated into `output_config.format`. Live-verified 2026-09-18: Bedrock accepts structured
  outputs only for the Claude 4.5 / 4.6 profiles; Opus 4.7+, Sonnet 5, Opus 5 and the 5.x family reject
  them, so those ids are deliberately not in `models-supporting-json-schema` (the JSON helper falls back to
  prompt mode). Bedrock rejects `mcp_servers`, Files, Skills, Message Batches and Managed Agents with
  explicit exceptions.
- **Messages API**: `createMessageStreamedEvents` (typed `MessageStreamEvent` SSE stream); Message
  Batches; Files API; Skills API (+ versions); per-model default `max_tokens` (128k on the 5.x / 4.6+
  families); default model `claude-haiku-4-5`.
- **Thinking and effort**: `ThinkingSettings` `enabled(budget)` / `adaptive` / `adaptiveSummarized` with
  `display = summarized | omitted | updates`; `OutputConfig(effort)` with `low` … `xhigh` / `max`;
  OpenAI `reasoning_effort` mapped per model family (adaptive-only models switch automatically, `xhigh`
  downgraded where rejected, legacy models via the configurable thinking-budget mapping); fast mode
  (`speed`, `setAnthropicFastSpeed`).
- **Tools and content**: bash, code execution, computer use, custom, memory, text editor, web search,
  web fetch, MCP connector (`mcp_servers`, `MCPToolset`), skills containers; `ToolChoice`; content blocks
  for tool use / results, server tools, MCP, container uploads, code-execution results, documents by
  `file_id`; citations as a sealed hierarchy; prompt caching with `CacheTTL` 5m / 1h; provider-uniform
  `FileContent` / `VLMContent` attachments (PDF, images).
- **OpenAI adapter**: `json_schema` structured output (numeric bounds stripped with a warning), typed
  `ChatChunk` streaming, `setAnthropicTools`, `setAnthropicMcpServers`, transparent `pause_turn`
  continuation capped by `setAnthropicMaxContinuations` (default 6), raw `CreateMessageResponse` in
  `originalResponse`, batch adapter.
- Error mapping: 403 → unauthorized, 408 → client timeout, 429 → rate limit, 503 / 529 → engine
  overloaded, any other 5xx → retryable server error; token-count and max-output phrases detected.

### OpenAI client and core

- **Service traits**: `OpenAIService` is now `OpenAICoreService with OpenAIResponsesService with
  OpenAIGraderService with OpenAIChatCompletionBatchService`; `createChatToolCompletion` moved down to
  `OpenAIChatCompletionService` with `tools: Seq[ChatCompletionTool]`.
- **Responses API**: `cancelModelResponse`, `getModelResponseInputTokenCounts`,
  `listModelResponseInputItems`; tools remodeled with shortcuts (`Tool.function / fileSearch / webSearch
  / computerUse / codeInterpreter / imageGeneration / localShell / custom / customWithGrammar / mcp /
  mcpWithConnector`), MCP package (`MCPTool`, `MCPToolCall`, `MCPListTools`, approval request /
  response, `MCPToolError`), hosted `ShellTool`, `Input.of*` factories for every call / output kind,
  `CreateModelResponseSettings` gained `prompt`, `promptCacheKey`, `background`, `maxToolCalls`,
  `safetyIdentifier`, `serviceTier`, `streamOptions`, `topLogprobs`; `toTracedBlocks`.
- **Graders API**: `runGrader`, `validateGrader`; `StringGrader`, `TextSimilarityGrader`,
  `LabelModelGrader`, `ScoreModelGrader`, `PythonGrader`, `MultiGrader`.
- **Amazon Bedrock for OpenAI models** (`bedrock-mantle` and the classic `bedrock-runtime` endpoint):
  one entry point `OpenAIServiceFactory.forBedrock(auth, region, endpoint)` with `BedrockAuth.BearerToken`
  / `BedrockAuth.SigV4` and `BedrockEndpoint.Mantle` / `Runtime`; SigV4 signer and credentials provider in
  core (`aws/AwsSigV4`, `AwsCredentialsProvider`, per-request resolution for rotating STS / IRSA
  credentials); `forAwsSigV4Custom` for other signed endpoints; Bedrock-hosted OpenAI ids in `ModelId`
  with the per-model parameter rules applied to the prefixed ids.
- **Per-model settings conversions** (`ChatCompletionSettingsConversions`): GPT-5, 5.1, 5.2, 5.3, 5.4,
  5.5, 5.6 (Sol / Terra / Luna / Cyber), GPT-6 Astra, `chat-latest`, o-series, Groq; `reasoning_effort`
  tiers `none`, `minimal`, `xhigh`, `max` with the documented downgrades; `verbosity`; `ServiceTier.flex`;
  GPT-6 function tools routed to the Responses API.
- **Adapters**: `chatCompletionRouter[T]` / `chatCompletionRouterMapped[T]` keyed by service subtype,
  `chatCompletionIntercept` (with `adjustSettingsForCall`), `chatCompletionErrorIntercept` with timing,
  `chatCompletionInput` / `chatCompletionOutput`, retry with `includeExceptionMessage` and `jitterMs`,
  failover with model filtering. `FutureWithRetry` now takes the future by name so retries re-run the call.
- **JSON helpers**: `createChatCompletionWithJSONFullResponse`, `createChatCompletionWithFailoverSettings`,
  `toStrictSchema`, `JsonSchema.setAdditionalPropertiesToFalse`; billed usage preserved on JSON parse
  failures (`OpenAIScalaJsonParseException` carries the response); `models-supporting-json-schema` moved
  into the config file (~250 ids across providers) with a `reasoning-effort-thinking-budget-mapping`
  block for Gemini and Anthropic budgets.
- **Domain**: `CreateChatCompletionSettings` builders (`withTemperature`, `withMaxTokens`, …),
  `FileContent` + `VLMContent` (files, images incl. BMP / TIFF, base64, `[file #N: NAME]` labels),
  `ChatCompletionResponse.originalResponse`, speech `instructions` / `stream_format` / new voices,
  `HasType`, `ProviderErrorDetails` (httpCode / errorType / requestId on provider exceptions, walks the
  cause chain), `OpenAIScalaCapacityExceededException` (498), any 5xx retryable, null assistant content
  tolerated, legacy `function_call` assistant messages kept.
- **Model ids**: OpenAI GPT-5 … GPT-5.6, GPT-6 Astra, o3-pro, deep-research, audio / realtime /
  transcribe, gpt-image-1 / 1.5 / 2 / 2.5, Sora 2; Claude 4 … Opus 5 / Sonnet 5 / Fable 5.x / Mythos
  5.x (direct + Bedrock EU / US); Gemini 2.5 / 3 … 3.8 with rolling aliases, Gemma 4; Grok 4 … 4.6 and
  Build; DeepSeek V3.1 / V4 / V4.1 Flash; Groq, Cerebras, Fireworks, Together, Novita, SambaNova,
  Mistral 2026 listing, Zhipu GLM 4.6 … 5.2, MiniMax M2.x / M3 (direct provider settings `minimax` /
  `minimaxChina` contributed in #127), Moonshot Kimi K2, Qwen 3.x, gpt-oss; TypeSafe `jev-*`. The GPT-5.3
  ids that never shipped were removed.

### Google Gemini and Vertex AI

- Gemini: Batch Mode and Files API; `ThinkingConfig` with `thinkingBudget` / `thinkingLevel` (`MINIMAL`
  … `HIGH`) and `includeThoughts`; tools reachable through the adapter (`setGeminiTools`,
  `setGeminiToolConfig`, `FunctionCallingMode`); **server-executed MCP servers** (`Tool.McpServers`,
  `McpCallRule`, dangling calls surface as `GeminiScalaMcpCallNotExecutedException`, retryable);
  `x-goog-api-key` header auth; tolerant parsing (blocked candidates, unknown enums, `Part.Unknown`);
  a `GeminiScalaClientException` hierarchy with status-code mapping repacked by the adapter; usage
  accounting folds thoughts and tool-use prompt tokens; typed `ChatChunk` streaming with
  `setGeminiIncludeThoughts`; batch adapter with shared system caches; default model `gemini-3.6-flash`.
- Vertex AI: `google-cloud-vertexai` 1.52.0; tools (`setVertexAITools`, `setVertexAIToolConfig`);
  `reasoning_effort` → thinking budget; typed streaming over the Java SDK parts (unit-tested only);
  assistant tool messages and tool results forwarded, `logprobs` and `seed` wired; gax exceptions mapped
  to the OpenAI hierarchy; batch prediction jobs staged in Cloud Storage; `n` → candidate count.

### Perplexity Sonar

- Shared-engine factory, 1 MB frame cap. **Note**: Perplexity retires the Sonar chat-completions
  endpoint on 2026-09-27 in favour of the Agent API; this release still targets chat completions.

### Count tokens, Guice, envelope

- `openai-scala-all` aggregates every client module (streaming, Anthropic, Gemini, Vertex AI, Perplexity,
  TypeSafe, Claude Agent, count-tokens).
- Count tokens: function-call serialization over the typed `JsonSchema` (enums, nested descriptions),
  one shared jtokkit registry per JVM, `o200k_base` routing for the GPT-4.1+ / 5.x / 6 / o-series families
  with a warned fallback for unknown ids.
- Guice: `OpenAIServiceProvider` needs only an `ExecutionContext`.

### Other

- Weekly Scala Steward dependency updates; default `scalaVersion` moved to 2.13; LICENSE range extended
  to 2026; README restructured (provider table with live-probed JSON-schema support, engine sharing,
  typed streaming, batches, TypeSafe AI, Managed Agents, Claude Agent Client).

---

### Breaking changes

- **Service traits grew**: `OpenAIService` (Responses, graders, batches), `AnthropicService`
  (batches, files, skills, Managed Agents, `createMessageStreamedEvents`), `GeminiService` (batches,
  files). Third-party implementations must add the new methods; callers are unaffected.
- `createChatToolCompletion` moved from `OpenAIService` to `OpenAIChatCompletionService`; `tools` is
  `Seq[ChatCompletionTool]`.
- `AssistantTool.FunctionTool.parameters` is a `JsonSchema` (was `Map[String, Any]`);
  `JsonSchema.Object(Map, …)` renamed to `ObjectAsMap`; `JsonSchemaOrMap` deprecated.
- ws-client 1.0: artifacts renamed to the `-akka` variants; `ProjectWSClientEngine.apply` takes
  `TransportSettings` only; `PlayWSClientEngine` / `PlayWSStreamClientEngine` no longer used; no implicit
  `Materializer` on any factory (`OpenAIServiceFactory`, `AnthropicServiceFactory`, `GeminiServiceFactory`,
  `SonarServiceFactory`, `VertexAIServiceFactory`) or on the Guice provider; timeouts moved out of
  `WsRequestContext` into `TransportSettings`.
- `CompletionTokenDetails` fields are all `Option` with defaults; `UsageMetadata` (Gemini) gained fields in
  the middle; `Part.Text` / `Part.FunctionCall` (Gemini) gained `thought` / `thoughtSignature` - pattern
  matches on positional arity must be updated.
- Anthropic: `CacheControl.Ephemeral` is a case class with `ttl`; `Citation` is a sealed hierarchy;
  `ContentBlock` / `DeltaBlock` extend `HasType`; `SourceContentBlockRaw` lost `type`; default message model
  `claude-haiku-4-5` and per-model default `max_tokens`; `AnthropicCreateMessageSettings` gained fields
  (use named arguments).
- `OpenAIServiceConsts`: `configPrefix` / `configFileName` moved to `HasOpenAIConfig`; default models are
  now `gpt-5.4-mini`. Gemini default model `gemini-3.6-flash`; Gemini auth via header; Gemini streaming is
  SSE.
- Error mapping: 403 → unauthorized, 408 → timeout, every 5xx → retryable server error (OpenAI, Anthropic).
- `RetryHelpers.FutureWithRetry` takes the future by name.
- Removed: the local repack-exception adapter (ws-client provides it), the GPT-5.3 ids that never shipped.

### Deprecations

- `MessageConversions` `<think>`-tag filtering; `ReasoningConfig`'s pre-`summary` field;
  `JsonSchemaOrMap`; the `context-1m-2025-08-07` Anthropic beta header (retired 2026-04-30).
- Perplexity Sonar chat completions (external, 2026-09-27).

---

## 1.2.0 (2025-04-23)

See the [GitHub release](https://github.com/cequence-io/openai-scala-client/releases/tag/v1.2.0).
