# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

This is **OpenAI Scala Client** - an async Scala client for OpenAI API and multiple LLM providers. It's a multi-module Scala project that supports Scala 2.12, 2.13, and 3, providing comprehensive coverage of OpenAI endpoints plus adapters for Anthropic, Google (Gemini/Vertex AI), Perplexity, and other LLM providers.

The library is designed to be self-contained with minimal dependencies and makes its HTTP calls through a pluggable [ws-client](https://github.com/cequence-io/ws-client) engine: on 2.x any ws-client engine works, the JDK `java.net.http` engine (`ws-client-jdk`, a dependency of openai-core) is the default - no Akka, no actor system - and every stream is ws-client's backend-neutral `AsyncStream` (see Streaming Support and Creating a Service); the 1.x line (the `1.7.x` branch) uses the Play WS engine on Akka. It's published as `io.cequence:openai-scala-client` on Maven Central.

**Documentation layout** (since 2026-10-09): `README.md` is an overview and index - the provider tables, installation, config, a quick start and the page list; everything else lives in `docs/`, one page per topic (`providers.md`, `chat-completions.md`, `responses-api.md`, `agents-api.md`, `streaming.md`, `decision-models.md`, `adapters.md`, `http-engine.md`, `graders-api.md`, `anthropic-managed-agents.md`, `claude-agent-client.md`, `faq.md`; 2.x adds `zio.md` and `migration-2.0.md`), split verbatim from the former 2,450-line README. A feature's documentation goes on its page; the README gets at most a table row or an index line. Links from `docs/` to sources are `../openai-...`; the decision-model anchors (`decision-models.md#typesafe-ai-jev-` etc.) are GitHub slugs of the page's `##` headings. Markers (README and docs): 🔥 = new, i.e. new in the release being published - the user's rule ("new is a fire", 2026-10-16, preparing 1.6.0): when a release is prepared, its new features carry the fire, the older fires are dropped, and the README legends say "🔥 New in X". A `##` heading's emoji is part of its anchor slug (`openai-decisions-api-gpt-6-luna-`), so a heading's 🔥 is swapped for an icon, not deleted. One exception (the user's call, 2026-11-18): master's README keeps the 🔥 on its top sentence "New in 2.0: the client is decoupled from its HTTP engine ..." across the 2.0.x releases - the sentence names its own version.

**Versioning**: the latest releases are **2.2.0** (the Akka-free 2.x line, master; Maven Central 2026-12-22) and **1.7.2** (the 1.x line, the legacy `1.7.x` branch; Maven Central 2026-11-18). 1.7.2: tag `v1.7.2` on the `1.7.x` commit that dated its CHANGELOG; a patch release with 2.0.1's fixes and models - binary compatible with 1.7.1 except an explicit `TextResponseConfig.unapply` call on Scala 2; the published jars hold the code of 970ca1bd. the `1.7.x` branch builds `1.7.3-SNAPSHOT`, but 1.7.2 is the last 1.x release (the user's call, 2026-11-18: the docs encourage the upgrade to 2.x; no further 1.x release unless the user decides otherwise). Before it: 1.7.1 (Maven Central 2026-11-17, tag `v1.7.1` on the commit that dated its CHANGELOG; a patch release - binary compatible with 1.7.0; code of c3a5d6e6), 1.7.0 (Maven Central 2026-11-06, tag `v1.7.0` on the commit that dated its CHANGELOG and set the build to `1.7.0`; a minor release - the Vertex AI factories' `location: Option[String]`, `JsonSchema.Typed` / `AnyOf`, new case-class fields and factory / helper parameters break binary compatibility with 1.6.0; code of 10057b29) and 1.6.0 (Maven Central 2026-10-18, tag `v1.6.0`, code of 7e9d33cf). The release-prep commits set the build to the release's version with `isSnapshot := false` - `1.7.0`, `1.7.1`, `1.7.2`, `2.0.0`, `2.0.1`, `2.1.0`, `2.2.0` (the user's call, 2026-11-06); for 1.5.0 / 1.6.0 it was `X.Y.0-SNAPSHOT`, and the `v1.5.0` / `v1.6.0` tags are on such commits. The user publishes from a local version setting; afterwards the CHANGELOG gets its date, the tag `vX.Y.Z` + GitHub release go on that commit and the build moves to the next `-SNAPSHOT`. If the changes since the last release are not binary compatible with it (new case-class fields, new abstract methods on the service traits, new factory parameters - compare the published jars' public signatures with `javap`), the next release is a minor one: 1.3.1-SNAPSHOT shipped as 1.4.0. New `@deprecated` annotations use the upcoming release as their `since` value. `CHANGELOG.md` has one section per release, newest on top, written when the release is prepared; it opens with the upgrade notes (API breaks and behavior changes against the previous release). The GitHub release (tag `vX.Y.Z` on the published commit) carries a shorter form of the same notes.

**master is the 2.x line** (since 2026-11-17; developed on the `2.0` branch until then) - the Akka-free line, on ws-client 1.4.0 since 2026-12-21 (2.2.0; 1.3.1 for 2.1.0, 1.2.2 for 2.0.x - the README and docs pair the RELEASED library version with its ws-client version, so theirs moves only when a release is prepared) - any engine, `AsyncStream` streams, no Materializer / ActorSystem parameters - a binary and source break from 1.x throughout (the upgrade guide `docs/migration-2.0.md`). Its latest release is **2.2.0** (Maven Central 2026-12-22, tag `v2.2.0` on the commit that dated its CHANGELOG; a minor release - provider rules in the `ChatProviderSettings` presets, reasoning carried from typed streams, Claude Opus / Sonnet 5.6 and the thinking prefix check, ws-client 1.4.0 - not binary compatible with 2.1.0 (see the CHANGELOG's upgrade notes); the published jars hold the code of 03fec876, the release-prep commit); before it 2.1.0 (Maven Central 2026-12-04, tag `v2.1.0` on the commit that dated its CHANGELOG; a minor release - native calls (`AsyncCall` twins, native on ZIO's zio-http engine), the `Models` catalog, `chatCompletionObserve`, ws-client 1.3.1 - not binary compatible with 2.0.1 (see the CHANGELOG's upgrade notes); developed on the `native-calls` branch, merged by PR #138; the published jars hold the code of 8b5bc94d, the release-prep commit); before it 2.0.1 (Maven Central 2026-11-18, tag `v2.0.1` on the commit that dated its CHANGELOG; a patch release - GPT-6.2 Sol / Astra, `verbosity` as the Responses API's `text.verbosity`, GPT-6.2 multi-agent responses parse - binary compatible with 2.0.0 except an explicit `TextResponseConfig.unapply` call on Scala 2 (see the CHANGELOG); the published jars hold the code of 8e4f276f) and 2.0.0 (Maven Central 2026-11-17, tag `v2.0.0`, code of 697557bc). master builds `2.2.1-SNAPSHOT` (`isSnapshot := true`; 2.3.0 if a change since 2.2.0 breaks binary compatibility). The 1.x line (1.7.x, Akka) lives on the legacy `1.7.x` branch, kept for fixes for about a month after 2.0.0; a fix needed on both lines is made on master and cherry-picked to `1.7.x` (or the other way round) - the branches are no longer merged. A 2.x release publishes per Scala line - `sbt publishSignedAllLines` (build.sbt alias: `publishSigned` on `ci_scala212` / `ci_scala213` / `ci_scala3` / `ci_scala33` into the one bundle), then `sonatypeBundleRelease` - since a root `+publishSigned` mixes lines like a root `++` does (see Cross-Build).

## Build & Test Commands

The project uses SBT with custom command aliases defined in build.sbt:

### Core Commands
- **Build & test**: `sbt clean test` or `sbt ++2.13.18 clean test` for a specific Scala version
- **Test with coverage**: `sbt testWithCoverage` (alias for `coverage; test; coverageReport`)
- **Format code**: `sbt formatCode` (runs scalafmt, scalafmtSbt, and Test/scalafmt)
- **Validate code**: `sbt validateCode` (runs scalafix and scalafmt checks - this is what CI runs)
- **Compile specific module**: `sbt core/compile` or `sbt client/compile` etc.
- **Run specific test**: `sbt "testOnly *YourTestClassName"`
- **Run example**: `sbt "examples/runMain io.cequence.openaiscala.examples.YourExampleClass"`

### Cross-Build
The project cross-compiles for Scala 2.12.18, 2.13.18, and 3.2.2:
- `sbt ++2.12.18 test` (on 2.x: `sbt ++2.12.18 "project ci_scala212" test`, see below)
- `sbt ++2.13.18 test`
- `sbt ++3.2.2 test` (on 2.x: `sbt ++3.2.2 "project ci_scala3" test`)

On 2.x the ZIO module (`zio`, `openai-scala-zio`) builds 2.12.18 / 2.13.18 / 3.3.8 instead - ws-client-zio's Scala 3 artifact is built with 3.3, so on Scala 3 the module needs 3.3+ (`sbt ++3.3.8 zio/test`). The 3.2-line modules it depends on also build with 3.3.8 for it (`alsoOnScala33` in build.sbt); those 3.3 builds are never published - their `_3` artifacts come from 3.2.2 only.

On 2.x several projects build for other Scala versions (the ZIO module, its interop examples and `matrix_zio` 2.12 / 2.13 / 3.3, the fs2 interop examples 2.12 / 2.13, the Pekko ones 2.13 only, the engine matrix per its engines), and a root `++<v> test` leaves them on 2.13 next to dependencies switched to `<v>` - an update conflict (`_3` and `_2.13` suffixes). So cross-version runs go through the per-line aggregates (build.sbt, `ci_*`, as CI does): `sbt ++2.12.18 "project ci_scala212" test`, `++2.13.18 "project ci_scala213"`, `++3.2.2 "project ci_scala3"`, `++3.3.8 "project ci_scala33"` (the ZIO module and its interop examples), and the engine matrix `ci_matrix212` / `ci_matrix213` / `ci_matrix3` / `ci_matrix33` (`matrix_zio` on 3.3) (CI's job "Engine Matrix"). A root `sbt test` on the default 2.13.18 still runs everything.

### Running Examples
`sbt "examples/runMain io.cequence.openaiscala.examples.CreateChatCompletion"` runs an example in a forked JVM (`run / fork := true` on the examples and interop projects since 2026-04 - the `System.exit()` of an `Example` ends that JVM, its output goes to stdout and a failure is sbt's "Nonzero exit code"; checked 2026-11-16). Or:
- Run from IntelliJ directly
- Run the compiled class on a plain JVM: `sbt "export examples/Runtime/fullClasspath"` prints the classpath (its last line), then `java -cp "<classpath>" io.cequence.openaiscala.examples.CreateChatCompletion` - an `Example` exits 0 on success and 1 on failure, so a script can sweep many. Run them from a scratch directory (some write files, e.g. `CreateAudioSpeech`).
- On 2.x a `main` must WAIT for its futures: the jdk engine's threads and the global pool's are daemons, so a `main` that only registered callbacks ended the JVM at once with exit code 0 and no output - every `Example` did so until 2026-11-16 (found by a dependent app's session; 1.x was kept alive by Play WS's non-daemon AsyncHttpClient threads). A sweep that reports exit 0 without output is this bug, not a pass. `ExampleBase.main` waits with `Await` (and, through its `ec`, for the first FATAL error a callback throws - a `LinkageError` from a mismatched jar never completes its future, the promise rethrows it - exiting 1). Guice's `closeAndExit()` must NOT block: on Scala 3 an `App` body runs in the object's static initializer (no DelayedInit), so an `Await` there deadlocked as soon as a callback touched the object (JVM class-init lock; found by a review 2026-11-16, reproduced: a hang, exit 0 on 2.13) - it returns at once and a non-daemon thread waits for the future, then closes and exits.

The router examples (`CreateChatCompletionWithRouter`, `adapters/ChatCompletion*Router*`, `ChatCompletionProvider.octoML`) still route to OctoAI (shut down in 2024), a local Ollama and Azure Cohere, so they fail without those; the routers themselves were live-verified on 2026-09-30 across OpenAI, Groq, Anthropic and Gemini (sync, OpenAI-shaped and typed streams).

## Module Architecture

The codebase is organized into multiple SBT subprojects with clear dependency relationships:

### Core Modules
- **openai-core** (`core`): Core domain models, JSON formats, service interfaces (OpenAIService, OpenAICoreService, OpenAIChatCompletionService), adapters, retry helpers, and base exception types. This is the foundation that other modules depend on. On 2.x it depends on ws-client-core, ws-client-jdk (the default engine, so every module has one), json-repair and scala-logging - no Akka anywhere; logback is a test dependency only (an application brings its own SLF4J binding), and all ws-client artifacts on a classpath must share one version.
- **openai-client** (`client`): Main client implementation with factories (OpenAIServiceFactory, OpenAIChatCompletionServiceFactory) and concrete service implementations. Depends on and aggregates openai-core.
- **openai-client-stream** (`client_stream`): Streaming extensions providing OpenAIStreamedServiceExtra and streaming factories for SSE-based completions. Depends on openai-client.

### Provider-Specific Clients
- **anthropic-client** (`anthropic_client`): Anthropic/Claude API client with OpenAI-compatible adapter. Structured output drops `minimum` / `maximum` from numeric schema properties (Anthropic 400s on them; `enum` is passed through). On Bedrock, structured output rides in `output_config.format`, and support differs per INFERENCE PROFILE (re-probed 2026-10-07 in eu-central-1 / us-east-1, every profile 5-13 calls): the Claude 4.5 / 4.6 profiles (haiku-4-5, sonnet-4-5, opus-4-5, sonnet-4-6, opus-4-6) and Haiku 5.5 accept it everywhere (Haiku 5.5 despite Anthropic's docs, which say Bedrock has no structured outputs); Sonnet 5.5 only on `global.` / `eu.` (`us.` 400s), Opus 5.5 only on `eu.` (`global.` 400s, `us.` flapped 3 of 5 - AWS is rolling it out); opus-4-7, opus-4-8, sonnet-5, opus-5 and fable/mythos 5.x return 400 `output_config.format: Extra inputs are not permitted` (beta flag or top-level `output_format` make no difference). `models-supporting-json-schema` lists exactly the accepting profile ids (a bare Bedrock id only for Haiku 5.5, since a bare id stands for any profile via `inferenceProfilePrefix`); a listed id that 400s would fail the call, an unlisted one gets prompt-based JSON-object mode - re-probe before listing more. Fable 5 exists in the EU only as `global.anthropic.claude-fable-5`. Claude Opus 5.5 (`claude-opus-5-5`, live-verified 2026-09-22 on the Claude API and Bedrock `eu.`/`us.`/`global.` profiles) is adaptive-only like Opus 5 and additionally rejects `thinking.type = disabled` (the adapter never sends it - `reasoning_effort=none` omits thinking) and forced `tool_choice` `any`/`tool` like Fable 5.1 (downgraded to `auto` + a system instruction via `forcedToolChoiceUnsupportedModels`); NOTE `"claude-opus-5"` is a substring of `"claude-opus-5-5"`, so the `contains`-matched model sets must list Opus 5 and 5.5 deliberately. Claude Sonnet 5.5 (`claude-sonnet-5-5`, live-verified 2026-09-29; on Bedrock `global.anthropic.claude-sonnet-5-5`, plus `eu.` / `us.` since October 2026) is adaptive-only like Sonnet 5 (effort low..max, sampling params and `thinking.type = enabled` rejected, 128k output, `json_schema` on the Claude API, `output_config.format` rejected on Bedrock) but, like Opus 5.5, rejects forced `tool_choice` (in `forcedToolChoiceUnsupportedModels`) and `thinking.type = disabled`: its lowest setting is `thinking.type = between_tools` (no up-front thinking, only progress updates between tool calls; effort high or below; NO other field - a `display` is a 400), which the adapter sends for `reasoning_effort = none` (`betweenToolsThinkingModels`) and the typed stream leaves without the `display: summarized` it adds to adaptive / enabled thinking; Opus 5.5 / Sonnet 5 reject `between_tools`. Again `"claude-sonnet-5"` is a substring of `"claude-sonnet-5-5"`, so Sonnet 5.5 inherits Sonnet 5's set memberships - list it deliberately and never add Sonnet 5 to a set Sonnet 5.5 must not be in. Live walkthrough: `examples/anthropic/ClaudeSonnet55SmokeTest` (the Bedrock leg needs the bearer token - `AWS_BEARER_TOKEN_BEDROCK`). Claude Haiku 5.5 (`claude-haiku-5-5`, released and live-verified 2026-10-07 on the Claude API; $0.10 / $0.50 per MTok, 1M context, 128k output) is adaptive-only (`enabled` and `between_tools` are 400s; sampling params pass only at their defaults - temperature 1 / top_p 0.99 - so the adapter drops them; no assistant prefill; no fast mode - `speed` is a 400) with effort low..max, json_schema on the Claude API, and it KEEPS forced `tool_choice` (`any` / `tool` work - it is NOT in `forcedToolChoiceUnsupportedModels`). It thinks by default, so `reasoning_effort = none` must be sent explicitly: `thinking.type = disabled` (accepted at effort high or below; xhigh / max + disabled are 400s) - the adapter's `noneThinkingByModel` maps none to Sonnet 5.5's `between_tools` and Haiku 5.5's `disabled`. On Bedrock (live 2026-10-07, both auth modes, eu-central-1 / us-east-1 / eu-north-1 through the client) it needs an inference profile - `global.` everywhere, `eu.` from EU regions, `us.` from US ones; the bare `anthropic.claude-haiku-5-5` 400s "on-demand throughput isn't supported" - and has the same rules as on the Claude API (effort xhigh, disabled at high or below, between_tools / enabled / prefill / temperature 400s), json_schema included. Walkthrough: `examples/anthropic/ClaudeHaiku55SmokeTest [basics|json|tools|mcp|reasoning|other|bedrock] [target=api|bedrock|bedrock-sigv4]` - 35 sections, ALL passed 2026-10-11 on the Claude API (~3 min, a few cents); `target=bedrock` (Bedrock API key) / `target=bedrock-sigv4` run the same groups against `global.anthropic.claude-haiku-5-5` (region `AWS_BEDROCK_REGION`, else eu-central-1): 37/37 with the 8-section bedrock group and 29/29 SigV4, identical behaviour except that Bedrock refuses MCP servers (400 "MCP server configurations are not supported for this model") and Anthropic's web search tool (400 "tool type 'web_search_20250305' is not supported for this model"); prompt caching, images, both streams' thinking and json_schema all work there; `eu.` from eu-central-1 and `us.` from us-east-1 answer; the bare id 400s "on-demand throughput isn't supported". Covered: JSON via the helper (it picks json_schema itself), a `jsonSchemaFor` case-class schema (its `@JsonSchemaRange` bounds dropped with a warning), json_schema on the typed AND the OpenAI-shaped stream, with effort high; whole tool loops (default thinking, effort high, typed stream at medium, two cities = 2 parallel calls answered in one merged user turn) - the API accepts the assistant tool turn without its thinking blocks (the OpenAI-shaped messages cannot carry them; verified with a first turn that thought 98-137 chars at effort max, on the API and Bedrock); forced `tool_choice` + effort high works; MCP via DeepWiki (`https://mcp.deepwiki.com/mcp`): sync `createChatToolCompletion` answers with NO client tool_calls (server calls stay server-side), typed stream reports `serverSide` `ToolCall` (`ask_wiki_question`) + `ToolResult`, `allowedTools` honoured, `setAnthropicMcpServers` on `createChatCompletion`, MCP next to a client function tool, `requireApproval = true` refused before I/O, and on Bedrock a 400 "MCP server configurations are not supported for this model" (classified `OpenAIScalaClientException`); effort low..max, minimal -> low, budget tokens -> adaptive (warned), thinking + signatures on the typed stream; an image; prompt caching via `setUseAnthropicSystemMessagesCache` (19,501 of 19,527 tokens read on the second call); web search (`setAnthropicTools(Tool.webSearch)`) with results + citations. Adaptive thinking often thinks NOTHING on easy prompts at medium / high (thinking 0 chars) - assert thinking only on a genuine reasoning prompt (the bat-and-ball question); prompts over 100k tokens cost more on Haiku 5.5 (the other 1M-context models bill long context at standard rates). **Access modes** (`examples/anthropic/AnthropicAccessModesSmokeTest [api|oauth|foundry|bedrock]`, the same chat / typed-stream tool call / JSON checks per mode, live 2026-10-07): API key (Haiku 5.5) and Microsoft Foundry (`customInstance` at `https://<resource>.services.ai.azure.com/anthropic/v1/` with `x-api-key`; the Foundry test resource deploys only `claude-sonnet-4-5`, json_schema works) pass; a Claude subscription OAuth token (`asOpenAIWithAuthToken`) serves ONLY Haiku 4.5 outside Claude Code - every other model answers a bare 429 `rate_limit_error` "Error" (classified as a rate limit, so retries are futile; it is Anthropic's gate on Claude Code's identity prompt - NOT to be worked around by the library). The OAuth mode was broken for EVERY model in 1.4.0: the default message betas carried `context-1m-2025-08-07`, retired 2026-04-30 (1M is the default wherever a model has it), and a subscription token refuses any request with it (400 "The long context beta is not yet available for this subscription.") - removed from `Anthropic.messageBetaHeaders`, pinned by `AnthropicStreamedHttpErrorsWireSpec`; every other default beta passes with both auth modes. Bedrock: the renewed test credentials (`AWS_BEDROCK_ACCESS_KEY` / `_SECRET_KEY`, `AWS_BEDROCK_BEARER_TOKEN` -> map to `AWS_BEARER_TOKEN_BEDROCK`) pass all three checks on Haiku 5.5 in both auth modes. Claude Fable 5.2 (`claude-fable-5-2`, released and live-verified 2026-11-09 on the Claude API; $8 / $40 per MTok, down from Fable 5.1's $10 / $50, 1M context, 128k output) has Fable 5.1's API: adaptive thinking only (`enabled`, `disabled`, `between_tools`, `temperature` and assistant prefill are 400s), effort low..max, json_schema, and NO forced `tool_choice` (`any` / `tool` are 400s) - listed in every model set explicitly, since `claude-fable-5-1` is no substring of `claude-fable-5-2`. Claude Mythos 5.2 (`claude-mythos-5-2`, the same model with fewer safeguards) is for Anthropic's Cyber / Life Sciences verification programs only - a key outside them gets a 404 - and is treated like Fable 5.2 (not live-verified). On Bedrock Fable 5.2 runs through the `global.` inference profile (not on-demand) and needs an AWS account whose data retention mode is not the default (otherwise a 400 "data retention mode 'default' is not available for this model"). Claude Opus 5.6 / Sonnet 5.6 (`claude-opus-5-6` / `claude-sonnet-5-6`, live-verified 2026-12-22; $4 / $20 and $2 / $10 per MTok, 1M context, 128k output): adaptive thinking only - `disabled`, `between_tools`, `enabled` and `temperature` are 400s - so `reasoning_effort = none` goes out as adaptive + effort low (`noneAsLowEffortModels`, warned); effort low..max (default medium); no forced `tool_choice` (in `forcedToolChoiceUnsupportedModels`); json_schema; a new stop reason `schema_enforcement_failed` (read as a String; `FinishReason.unknown` on the typed stream); nonstandard schema keywords (`nullable`) are 400s; thinking summaries arrive only after the reasoning ends; both often think NOTHING at effort high on the bat-and-ball question or the four-person bridge - the smoke test asks them the five-person bridge (1, 3, 6, 8, 12 -> 29; Haiku 5.5 answers it 37, so it keeps bat-and-ball). Again `"claude-opus-5"` / `"claude-sonnet-5"` are substrings of the 5.6 ids - they are listed in every set deliberately. Bedrock: Sonnet 5.6 on `global.` / `us.` (us-east-1; `eu.` an invalid id), json_schema enforced (both listed); Opus 5.6 needs a non-default data retention mode (400 on our account; not listed). `ClaudeHaiku55SmokeTest model=claude-opus-5-6` / `claude-sonnet-5-6` 35/35 each, `target=bedrock model=claude-sonnet-5-6` 32/32, `ReasoningCarrySmokeTest anthropic` 9/9 (Haiku 5.5 + both 5.6, sync, streamed round 1, forced-then-auto). **Thinking prefix check** (`impl/ThinkingBindings`, 2026-12-22): Anthropic binds a thinking block to its prefix (system, tools, mcp_servers and the messages before it, cache_control and thinking blocks not compared; `tool_choice` / effort do not count) and to the previous thinking block; a mismatch is ALWAYS a 400 on Opus / Sonnet 5.6 and Fable / Mythos 5.2 ("Invalid `signature` in `thinking` block. The block is bound to a different conversation" - live on Sonnet 5.6 after the system prompt changed) while Claude Sonnet / Opus 4.6, Haiku 4.5, Sonnet / Opus 5.5 and Fable 5.1 accept such a block and read it (raw 2026-12-22: round-2 input tokens a few higher than with the unchanged prefix, ~40-80 lower without the block; leaving it out was accepted too, even on a 4.x tool turn with thinking enabled) - so the adapter binds ONLY for the checking models (`bindsThinkingToPrefix`, a review finding: binding everywhere threw readable thinking away), on every path incl. the Bedrock batch; the oldest, the newest or all blocks may be left out, never one in between. The adapter records each block's prefix digest (per underlying service, 16,384 most recent) when a response or stream returns it and, before a request, keeps the newest run of blocks whose prefix matches and whose chain is unbroken (`bind`), warning with the count left out - the case that hit it: a forced tool choice downgraded to a system instruction in round 1 and no forced choice in round 2. The `thinking-binding-controls-2026-08-01` beta (`thinking.block_binding.prefix_mismatch_behavior` error / drop_block) is not used. **Streamed thinking signature** (fixed 2026-12-22, since 1.3.0): the API starts a thinking block as `{"thinking": "", "signature": ""}` and `StreamedChunkMapper` took that start as the whole block - its signature lost, the rebuilt block dropped - so a typed stream's thinking never went back and a streamed `pause_turn` continuation left it out; pinned by `AnthropicStreamedReasoningCarrySpec` (the live start shape). Direct-API examples use `ThinkingSettings.adaptiveSummarized`: Sonnet 5 rejects `thinking.type = enabled` ("Use thinking.type.adaptive and output_config.effort"), and the claude-3-x / sonnet-4-20250514 ids are retired (404). Supports MCP toolsets, extended thinking, fast mode, tools (bash, code execution, computer use, web search/fetch, text editor, memory). Also supports x-api-key, static bearer/OAuth token (`ANTHROPIC_AUTH_TOKEN` → `CLAUDE_CODE_OAUTH_TOKEN_ALTERNATIVE` → `CLAUDE_CODE_OAUTH_TOKEN`; the `_ALTERNATIVE` var is safe to export persistently since the real `claude` CLI never reads it), and `ant auth` OAuth profiles with auto-refresh (`forAuthToken` / `forOAuthProfile` / `forAuthTokenProvider` / `customInstance`).
  **Bedrock `inferenceProfilePrefix`** (2026-10-11 fix): `BedrockConnectionSettings.withInferenceProfile` adds the profile with or without its dot (`eu` / `eu.`), unless the id already starts with it - used by the request path (`AnthropicServiceFactory`'s Bedrock class) and the batch path. Until then both glued the prefix on raw, so the documented `Some("eu")` (README since 1.4.0) sent `euanthropic....` -> 400 "The provided model identifier is invalid." (the factory scaladoc said `"eu."`); pinned by `BedrockConnectionSettingsSpec`.
- **google-vertexai-client** (`google_vertexai_client`): Google Vertex AI client (Gemini models on GCP). Supports tools (function declarations, Google search, code execution) with ToolConfig. Endpoints (2026-10-19 fix): `VertexAILocation` maps the factories' `location: Option[String]` (env `VERTEXAI_LOCATION`, optional) to the host for chat / streams (`VertexAI.Builder.setApiEndpoint`) and batch alike - none / `global` -> `aiplatform.googleapis.com`, `eu` / `us` -> the jurisdictional `aiplatform.eu.rep.googleapis.com` / `.us.rep.` (ML processing stays in the EU / US - data at rest follows the location regardless; Google's per-model commitments are on its data-residency page), else `<region>-aiplatform.googleapis.com`. The SDK alone derives `<location>-aiplatform...` for every location, so before the fix chat worked only for regions. Live 2026-10-19 (the user's test project): `eu` serves Gemini 3.1 Flash-Lite / 3.7 / 3.8 Flash / 4 Argon but 404s on 2.5, `europe-west4` serves 2.5 Flash but not 3.8 Flash - despite Google's docs listing identical sets.
- **google-gemini-client** (`google_gemini_client`): Google Gemini API client (direct Gemini API). Supports tools, prompt caching, thinking levels, and has its own exception hierarchy (GeminiScalaClientException) with error code handling.
  - **Gemini 4 Argon** (`gemini-4-argon`, `Models.google.gemini_4_argon`; announced 2026-09-30 for trusted cyber defenders, on the Gemini API since 2026-10-13 - model list version "3.0", 1,048,576 in / 32,768 out listed, yet `maxOutputTokens` up to 1M is accepted; OpenRouter `google/gemini-4-argon` $2 / $10 per M, ~944k output through AI Studio, 65,536 through Vertex): thinking levels LOW / MEDIUM / HIGH (MINIMAL 400 - `GeminiThinking` gives the whole `gemini-4` family levels without MINIMAL until a member takes it), `thinkingBudget` accepted too; json_schema (both schema fields), function tools (auto / ANY), Google Search, code execution, URL context, images; penalties and `candidateCount` > 1 are 400s ("Penalty is not enabled for this model" / "Multiple candidates is not enabled for this model" - re-probed 2026-11-04 on 11 models natively and on the OpenAI-compatible endpoint: EVERY Gemini model incl. 2.5 and Gemma 4 refuses a non-zero penalty, every model but 2.x refuses n > 1, and the OpenAI endpoint does not know `frequency_penalty` at all - a 400 even for 0); since 2026-11-04 both are dropped with a warning by one rule, core `ChatCompletionSettingsConversions.gemini(model)` - the adapter applies it to every model (`toGeminiSettings`), the chat completions body to `isGemini` ids (last `/` segment `gemini-*`, any host; Gemma left alone - other hosts take penalties); pinned by `GeminiRefusedSettingsAndUrlContextSpec` and `ModelConversionsRoutingSpec`. Live: `examples/googlegemini/Gemini4ArgonSmokeTest [group=basics|stream] [model=...]` - 11 + 8 sections, all passed on Argon, 3.8 Flash and 2.5 Flash; `GeminiThinkingAudit gemini-4-argon` every effort OK. Its streams carry no new part kinds (a raw field census against 3.8 Flash: only usage details differ - `candidatesTokensDetails` added, `serviceTier` absent); the typed stream mapped every part (no `ChatChunk.Other`).
  - **Gemini 4 Carbon** (`gemini-4-carbon`, `Models.google.gemini_4_carbon`; 2026-11-10, Google's strongest reasoning model, above Argon; 1M context; $4 / $20 per M after the introductory period ending 2026-11-30): Argon's API (live 2026-11-11 - thinking levels LOW / MEDIUM / HIGH, MINIMAL a 400; penalties and n > 1 400s, dropped by the shared rule; json_schema, function calling, Google Search, URL context, code execution) - covered by `isGemini4` without a change; `examples/googlegemini/Gemini4ArgonSmokeTest model=gemini-4-carbon` 19/19 the same day.
  - **Gemini 4 Neon** (`gemini-4-neon`, `Models.google.gemini_4_neon`; 2026-11-18, between Hydrogen and Carbon, 1M in /
    64k out, $3 / $15 per M): Argon's API plus `ThinkingLevel.XHIGH` (new in 2.1.0) - live 2026-12-02 XHIGH is taken by
    Neon and Hydrogen only (Carbon, Argon, 3.8 Flash: 400 "not supported for this model"), so `reasoning_effort` `xhigh` /
    `max` go out as XHIGH there and HIGH elsewhere (`GeminiThinking.supportsXHigh`, no warning); MINIMAL a 400 on every
    Gemini 4; an undocumented `MAX` level is accepted by all (not used); `gemini-flash-latest` = 3.8 Flash that day.
    `Gemini4ArgonSmokeTest model=gemini-4-neon` 19/19.
  - **Gemini Helium** (`gemini-helium` = `gemini-4-helium` - the latter answers as the former; OpenRouter
    `google/gemini-helium` / `~google/gemini-helium-latest`, listed 2026-12-18, $1.50 / $7.50 per M; 1,048,576 in /
    65,536 out): live 2026-12-22 thinking levels MINIMAL / LOW / MEDIUM / HIGH / XHIGH and budgets - the first
    Gemini 4 model with MINIMAL, so `GeminiThinking.isHelium` gives `gemini-helium*` levels (it got none before -
    Unsupported) and exempts it from the Gemini 4 MINIMAL rule; penalties / n > 1 400s (the shared rule);
    `Gemini4ArgonSmokeTest model=gemini-helium` / `gemini-4-helium` 19/19.
  - **Gemini 2.5 Flash / Pro rerouted** (shut down 2026-12-01): `gemini-2.5-flash` answers as `gemini-3.5-flash-lite`,
    `gemini-2.5-pro` as `gemini-3.8-flash` (live 2026-12-02) - both still take `thinkingBudget`, but an unsigned function
    call sent back is a 400 now, so `GeminiThinking.requiresFunctionCallSignatures` includes them (`reroutedToGemini3`);
    `gemini-2.5-flash-lite` is still 2.5. The constants are in `Models.google.graveyard` since 2026-12-03 (the user's
    call); the Gemini API examples moved to the routing targets, the 2.5-specific ones (thinking budgets, the smoke tests'
    2.5 leg) to `gemini-2.5-flash-lite`, the Vertex AI ones keep the graveyard ids (Vertex still serves 2.5 by region).
  - **Gemini 4 Hydrogen** (`gemini-4-hydrogen`, `Models.google.gemini_4_hydrogen`; 2026-11-12, the fast model of the Gemini 4 family, 1,048,576 in / 65,536 out; OpenRouter `google/gemini-4-hydrogen`): Argon's API (live 2026-11-16 - thinking levels LOW / MEDIUM / HIGH, MINIMAL a 400) - covered by `isGemini4` without a change; `Gemini4ArgonSmokeTest model=gemini-4-hydrogen` 19/19 the same day - once (1 of 5 runs, on 2.0's jdk engine) the forced-tool typed stream came back as a thought signature alone, no call and no text; the reruns called the tool.
  - **Thought signatures in tool loops** (2026-10-13 fix): Gemini 3+ / 4 (3.8 Flash, 3.1 Pro, `gemini-flash-lite-latest`, Argon) answer a function call sent back WITHOUT the `thoughtSignature` it came with with a 400 "Function call is missing a thought_signature in functionCall parts"; 2.5 and Gemma do not care. The OpenAI-shaped `AssistantToolMessage` has no place for it, so EVERY adapter tool loop on Gemini 3+ failed on its second turn until then. `OpenAIGeminiChatCompletionService` now remembers the signatures of the calls it hands out (`FunctionCallSignatures`, 4,096 most recent, keyed by call id + name + arguments - Gemini's `call_NNNNNN` ids are short) on the sync tool path and the typed stream (`rememberingSignatures`: a `ThinkingSignature(sig, Some(callId))` follows its `ToolCall`), puts them back in `toGeminiContent`, and `toGeminiContents(messages, model)` adds Google's documented placeholder `skip_thought_signature_validator` to any still-unsigned call on the models that need it (`GeminiThinking.requiresFunctionCallSignatures` = thinking-level models). Live: the placeholder is accepted everywhere (also next to a parallel call's real signature - Gemini signs only the first call of a turn), but Gemma 4 answered it with an EMPTY text, hence the model gate. Pinned by `GeminiThoughtSignaturesSpec`.
  - **Grounding segments** (2026-10-13 fix): proto3 JSON leaves `startIndex` out when it is 0, and `Segment.startIndex` was required, so every Google Search answer whose first cited segment started at the beginning failed to parse (any model) - `Segment`'s scalars now default (0 / ""); pinned in `LenientResponseParsingSpec`. URL context (2026-11-04): `Tool.UrlContext` (`{"urlContext": {}}`; `url_context` works too) + `Candidate.urlContextMetadata` (`UrlMetadata(retrievedUrl, urlRetrievalStatus)` - the status kept as text, `succeeded`), on the typed stream `Other("urlContextMetadata")` - once per stream, on the FIRST chunk on 2.5 Flash / Flash-Lite and the LAST on 3.8 Flash / Argon (live 2026-11-04); the fetched pages also arrive as `groundingMetadata` web chunks (-> citations; Gemini gives a page without a title its host name as the title) and are billed as `toolUsePromptTokenCount` (in the adapter's `prompt_tokens`). Live: 3.x and Argon reported `URL_RETRIEVAL_STATUS_ERROR` for `https://example.com` (2.5 fetched it) and fetched `.../info/rfc2606/` when asked for `.../rfc/rfc2606`; `examples/googlegemini/GeminiUrlContextSmokeTest [models=...]` 15/15 on 2.5 Flash, 3.8 Flash, Argon (with the dropped settings).
- **perplexity-sonar-client** (`perplexity_sonar_client`): Perplexity client. `SonarService` carries the **Agent API** (`/v1/agent`, `/v1/models`; domain in `perplexity/domain/agent/`, JSON in `AgentJsonFormats` - request body built by `createAgentRequestBody`, lenient reads with `Unknown` passthrough for output items / stream events) and the retiring Sonar chat completions API (`createChatCompletion(Streamed)` + `asOpenAI`, `@deprecated` - Perplexity ends it 2026-09-27). Agent streams go through `execRawStream` + the module's own `service/impl/ServerSentEvents` decoder (LF and CRLF framing, multi-line data, `[DONE]`, a non-SSE body - e.g. a JSON error answering the request - is surfaced, never dropped), because the framing could not be observed live. Tests: `AgentOpenApiConformanceSpec` validates every written request against the vendored `perplexity-openapi.json` (fetched 2026-09-25; `prompt_cache_key` / `service_tier` are documented in the guides but missing from the spec) and decodes a generated minimal + maximal instance of every output item / stream event schema plus the documented response examples (`agent-docs-examples/`); `SonarAgentWireSpec` runs the real engine against a local HTTP server. Errors: `service/PerplexityScalaClientException.scala` (native hierarchy classified in `HandlePerplexityErrorCodes` by status + `error.type` - bodies `{"error":{"message","type","code"}}`, `code` = the HTTP status, so a raw stream's error body is classified by it; `x-request-id` rides along, `PerplexityRetryable`). Live facts (2026-09-25): stream framing is LF with `event:` lines and NO `[DONE]`; in a stream Perplexity's own `search_web` call shows up as a `function_call` output item (not in the final output); annotations are empty - citations are `[n]` markers in the text + `search_results`; a bare `model` works without `max_output_tokens` despite the spec; the per-response endpoints (cancel, files, a 404 retrieve) 429 after a short burst. OpenAI adapter: `SonarServiceFactory.agentAsOpenAI` = core `OpenAIResponsesChatCompletionService` over `impl/PerplexityResponsesServiceImpl` (Perplexity's `/v1/responses` alias of `/v1/agent`; create / retrieve / typed stream, the rest fails as unsupported; Perplexity errors repacked onto `OpenAIScala*` with the native one as the cause) - no dependency on openai-client; presets are NOT reachable through it (use `provider/model` ids); Perplexity answers `json_object` with `{}`, so `PerplexityResponsesServiceImpl` drops that format (2026-11-03; the JSON helper's fallback already put the schema in the prompt - live, the same request without it answered right), and `enforceMode = Some(json_schema)` sends the schema natively; the adapter's plain `createChatCompletion` sends no Responses tools (web search goes via `createChatToolCompletion` / the stream). Core Responses reads were made tolerant for it (unknown output item types skipped, unknown `truncation` -> None). Live: `examples/sonar/PerplexityAgentAsOpenAISmokeTest`, `examples/sonar/PerplexityAgentApiSmokeTest` (needs `PERPLEXITY_API_KEY` or `SONAR_API_KEY`; ~$0.01 per run). Perplexity's Decisions API (the decision model `pplx-decider-v1-27b`) is NOT in this module: it takes the System One question format, so it lives in typesafe-client (`TypeSafeServiceFactory.perplexity`).
- **typesafe-client** (`typesafe_client`): TypeSafe AI System One API (`POST /v1/systemone`, `GET /v1/models`) - a decision model, not chat: `TypeSafeService.systemOne(state, questions)` sends named typed questions (`NoulQuestion` / `ChoiceQuestion` / `ScoreQuestion`) and returns typed `Answer`s with calibrated probabilities; unknown answer types arrive as `UnknownAnswer`. No streaming at all (live-verified 2026-09-17: `stream: true` is silently ignored and answered with plain JSON; there is no SSE endpoint - `/v1/systemone/stream` and `/sse` are 404). Limits (live-probed 2026-09-17, docs.typesafe.ai/models): ~32k input tokens (~150k chars) shared by state + questions (32,202 accepted, ~33.7k -> 400 `max_tokens_exceeded` -> `OpenAIScalaTokenCountExceededException`), $0.042 / 1M input tokens, output free, 250k tokens/s and 1,200 req/min. Token counts always come back (`usage.input_tokens` billable, `output_tokens` currently free, growing with the number of questions) and the OpenAI adapter maps them onto `UsageInfo(prompt_tokens, total_tokens, completion_tokens)`. `TypeSafeServiceFactory.asOpenAI()` is an `OpenAIChatCompletionService` for `json_schema` structured output ONLY (`impl/OpenAITypeSafeChatCompletionService` + `impl/SchemaQuestions`: boolean -> noul, string enum -> choice, numeric enum / `minimum`..`maximum` range of at most 10 values -> score (`ScoreQuestion.MaxLevels` - Jev 400 "Too many score levels. Must have at most 10 levels.", d1 422 and Perplexity 400 alike, live 2026-10-02 on jev-latest / jev-preview / jev-1.13.0 / d1:free / pplx-decider with text, object and array levels; documented on TypeSafe's score page - "takes up to 10", archived 2026-09-17 - but NOT in its OpenAPI spec, which has only `minItems: 1`, and by Perplexity as 1..10; 1.3.0 / 1.4.0 shipped an unverified cap of 32, so an 11-32-value range always failed at the API; the planner refuses a wider range or numeric enum by path, the domain an 11th level; levels sent as text - the API refuses numeric levels; integer -> most likely value, number -> expected value), array of string enum -> one noul per option, nested objects; messages -> state via the public `TypeSafeChatMapping.toState` (system/developer -> `instructions`, a JSON-object/array user message embedded as JSON, lone user message alone = the state, with instructions -> `{instructions, message}`, several turns -> `{instructions, conversation}`; chosen by `examples/typesafe/TypeSafeMessageMappingBenchmark`: instructions in the state score 8/8 at a flat ~110 tokens vs 7/8 and ~110 tokens PER question when copied into every question); `TypeSafeChatMapping.toQuestions(schema)` previews the questions (named by their paths joined with `.`, a `.` / `\` inside a property name or option backslash-escaped by `SchemaQuestions.questionName` - so `{"a.b": ...}` and `{"a": {"b": ...}}` never share an answer, issue #128; live 2026-10-01 both Jev and d1 keep a question key byte for byte - spaces, case, backslashes, dot-only keys, newlines, emoji, 1,000 chars - and refuse only an empty one (Jev 400 "Question key cannot be empty.", d1 422), so the planner refuses a top-level `""` property up front); `examples/typesafe/TypeSafeOpenAIAdapterScenarios` walks 16 live cases incl. every refusal; answers -> the assistant content as JSON, `SystemOneResponse` in `originalResponse`; noul threshold via `setTypeSafeNoulThreshold`; anything else refused before I/O). **Confidence fields** (`SchemaQuestions`): a `number` property `<base>_confidence` / `<base>Confidence` (case-sensitive suffix, exact sibling name - `isUrgentConfidence` does NOT match `is_urgent`) with a sibling `<base>` in the same object, at any depth, is not asked but filled from the answers, right after its base field, rounded half-up to 4 decimals: boolean -> the probability of the emitted answer (`noul` if it reads true at the threshold, else `1 - noul`), choice / score -> the answer's peakedness `confidence`, multi-select -> the minimum over its options (as booleans), object -> the minimum over every question underneath; both spellings may be declared; a confidence-like property without a sibling (or whose base is itself a confidence field) is planned as usual (and refused as a free number), a non-`number` one is refused; a question without a usable answer leaves the confidence out with a WARN. Works on the typed and the legacy map-form schema alike (the planner reads the schema JSON). Live-verified 2026-09-28 (`TypeSafeOpenAIAdapterScenarios` 7b). Of the standard settings only `model`, `response_format_type` (must be json_schema), `jsonSchema` and `n` = 1 are honoured - every other one that is set (temperature, top_p, stop, max_tokens, penalties, logit_bias, logprobs, top_logprobs, user, seed, store, reasoning_effort, verbosity, service_tier, parallel_tool_calls, metadata, foreign extra_params) is dropped with a single warning naming them (`OpenAITypeSafeChatCompletionService.unsupportedSettings` / `unsupportedSettingsMessage`). `jev-*` are in `models-supporting-json-schema` so `createChatCompletionWithJSON` stays in schema mode (exact-name or `-<name>` suffix match); an unlisted id (a new dated build `jev-1.14.0`, another host's id, or no openai-client - and so no config - on the classpath) gets the JSON helper's JSON-object fallback, whose schema the adapter reads back from the prompt and keeps out of the state (`OpenAIChatCompletionExtra.jsonSchemaFromPrompt`, next to the code that appends it; it keeps an empty / blank user message the schema was appended to - only a message added for the schema alone is dropped) - so listing is no longer required, but add each new dated build alongside its `NonOpenAIModelId` constant anyway. Env: `TYPESAFE_API_KEY`, optional `TYPESAFE_BASE_URL` / `TYPESAFE_DEFAULT_MODEL` (same as the official SDKs). Errors are a native hierarchy (`service/TypeSafeScalaClientException.scala`, classified by status + `detail.error_type` in `HandleTypeSafeErrorCodes.toException`, bodies collected live 2026-09-17: Unauthorized 401/403, TokenCountExceeded 400 max_tokens_exceeded, ApiUsage 400 api_usage_error, InvalidRequest 400 plain-detail / 422 with `violations`, NotFound 404/405, ClientTimeout 408 + transport, RateLimit 429, EngineOverloaded 503/529, ServerError 5xx; each carries httpCode / errorType / requestId via the shared `io.cequence.openaiscala.ProviderErrorDetails` trait, whose `unapply` walks the cause chain so repacked OpenAIScala* exceptions expose them too); `TypeSafeRetryable` classifies, `TypeSafeServiceAdapters.retry` uses it; the OpenAI adapter repacks them via `impl.repackAsOpenAIException` (native as cause). A 429 could not be provoked (800 requests in a burst all 200). Tests pin the wire format against the vendored OpenAPI spec (`src/test/resources/typesafe-openapi.json`, 0.2.0) and the Python SDK's fixtures, plus a local-HTTP-server wire spec. Live-verified 2026-09-16 (`examples/typesafe/TypeSafeSmokeTest`, 11 sections): `jev-latest` -> `jev-1.13.0` in the response, `jev-preview` exists, the dated `jev-1.12` is gone; a noul without instructions/criteria, an empty choice, a choice with more than 255 options (`ChoiceQuestion.MaxOptions`), a numeric score level and a non-text/object/array state are 400/422 on the server and `IllegalArgumentException`s here (the schema planner reports a >255 enum by path); the org-gated `bounding_box` question type seen then became the public `box` (below). **Liquid AI's decision model d1** (launched 2026-09-30) serves the same System One API: `TypeSafeServiceFactory.liquid` / `liquidWithEngine` / `liquidAsOpenAI` (base `https://api.liquid.ai/decisions/` - at the host root `/v1/models` is the website, while `/decisions/v1/systemone` and `/decisions/v1/models` both work; `LIQUID_API_KEY`; `d1:free`, in `models-supporting-json-schema`). Live 2026-09-30: `/decisions/v1/models` lists only `d1:free`; d1 reports `output_tokens` 0; errors are OpenAI-style `{"error": {"message", "type", "code"}}` (launch day: a 5xx "All upstream backends failed for this model", then 429 `model_unavailable`) - classified by status, `errorType` falls back to `error.code` / `error.type`; `examples/typesafe/LiquidD1SmokeTest` runs d1 and Jev side by side, plus a latency benchmark (`nobench` skips it): median per call on a kept-alive connection, d1 356 / 346 / 559 / 853 / 1517 ms at 1 / 3 / 10 / 20 / 40 questions (~340 ms + ~30 ms per question beyond three - it seems to answer them one by one), Jev a flat 236-273 ms; a new connection per call adds ~90 ms to both; the answers agree (d1 0 output tokens, Jev 73). d1:free was intermittently unavailable on launch day (429 `model_unavailable` after a ~90-call burst, then again for ~10 minutes at one call every two minutes; right after a stretch, back-to-back calls took up to ~9 s) - the benchmark paces its calls 250 ms apart and the smoke test retries at most 3 times. Liquid's OpenAI-compatible chat surface (`ChatProviderSettings.liquid`, `https://api.liquid.ai/openai/v1/`) answers in OpenAI's format but lists no models for a free-tier key. **Perplexity's Decisions API** (v1.2 since 2026-10-16 - `pplx-decider-v1.2` (27B, $0.02 / 1M) and `pplx-decider-flash-v1.2` (4B, $0.01), open weights, all questions in one pass, aliases `pplx-decider-latest` / `pplx-decider-flash-latest`, at most 8 images per question; the preset defaults to v1.2 and lists v1.2 / Flash / v1.1 / v1; live 2026-10-16 the docs' review defect 0.995 / negative 0.60 / severity 1.91 (27B, 0.6 s) and 0.972 / mixed 0.54 / 1.71 (Flash, 0.22 s), a blue square 0.999 / 0.998, v1.1's id answering exactly like v1.2; OpenRouter `perplexity/pplx-decider-v1.2` / `-flash-v1.2` (dated `-20261016`) and `~perplexity/pplx-decider-flash-latest`; deliberately NOT in `models-supporting-json-schema` - the user's call 2026-10-16: decision models take state + questions, not a JSON schema, and the adapter's JSON-object fallback reads the schema back from the prompt; before: `pplx-decider-v1.1-27b` since 2026-10-06 - open weights under Apache-2.0 on a Qwen3.8-27B backbone, Decision Index 61.56 vs 56.4, "250k context" per the launch post; `pplx-decider-v1-27b` launched 2026-10-01; live 2026-10-08 the two ids answer byte for byte alike with equal usage on nine questions over three states, so the API serves one model under both names; input $0.02 / 1M since the 2026-10-08 spec, was $0.04; the preset defaults to v1.1 and lists both) takes the same questions at `POST https://api.perplexity.ai/v1/decisions`: `TypeSafeServiceFactory.perplexity` / `perplexityWithEngine` / `perplexityAsOpenAI` (key `PERPLEXITY_API_KEY`, else `SONAR_API_KEY`; in `models-supporting-json-schema`); the host is the provider `DecisionProviderSettings.perplexity` (path `v1/decisions`, a `Fixed` model list, since Perplexity's `/v1/models` lists its Agent API models and not the deciders, `images = DecisionImages.InState`, 128 questions, `SONAR_API_KEY` as the key fallback, NO `maxImageTiles` since 2026-10-08 - see Images). Live facts 2026-10-02 (vendored spec `src/test/resources/perplexity-decisions-openapi.json`, 0.1.0, from `docs.perplexity.ai/openapi-gateway-preview.json`, pinned by `PerplexityDecisionsOpenApiConformanceSpec`): an unknown top-level field is a 400 (the client writes only model / state / questions); 1..128 questions (d1 also stops at 128, Jev took 129), 1..255 options, 1..10 score levels; an input of 262,144+ tokens is a 400 "Input length (262144) exceeds or equals model's maximum context length" -> `TypeSafeScalaTokenCountExceededException`; a body over 32 MiB a 413 -> InvalidRequest; 10 requests/s per organization (429 with `Retry-After`). Errors are `{"error": {"message", "type", "code"}}` with `code` a mere status ("400", 401, null), so `errorType` takes `error.type` (`invalid_request`, `invalid_request_error`, `invalid_api_key`, `too_many_requests`) - a non-numeric code (Liquid's `model_unavailable`) still wins; 404 (a trailing slash too) / 405 have empty bodies and a 504 may be an HTML page (both shortened in the message); `x-request-id` comes on 200 and most errors (not 401 / 404 / 504) and is read next to `x-typesafe-request-id`. Its validation messages are TypeSafe's word for word ("Noul question must have criteria or instructions", "Question key cannot be empty", "Too many score levels..."). **Images**: OpenAI-style `image_url` parts with base64 PNG / JPEG / WebP data URLs, read anywhere in the state (top-level array, the whole state, nested in an object - all scored a blue square 0.99 at ~160 tokens); an http(s) URL is a 400; SIZE: until 2026-10-06 an image over 2,048 tiles of 32 x 32 px (width and height rounded to the nearest 32: 1600 x 1310 = 2,050) was NOT refused but timed out (504) after ~1 minute - since then the API scales any image to ~2,100 input tokens (2026-10-08: 2,112 / 35,344 / 65,536 tiles cost 2,109 / 2,118 / 2,118 tokens, answered in 0.4-1.4 s, both ids), so the Perplexity preset has NO `maxImageTiles` and the public `domain/DecisionImage` builders (`DecisionImage(bytes)` - type from the magic bytes - / `fromDataUrl(url)`) refuse only a bad format or URL; the header-read size (PNG / JPEG (SOFn scan) / WebP (VP8 / VP8L / VP8X); sizes as `Long` - a malformed PNG may declare 2^31+; only the first 256 KB of base64 decoded unless a JPEG's SOFn lies further in) is checked before I/O against a provider's `maxImageTiles` where one is set (none of the presets; `DecisionImage.tiles` is its unit) - only then is the base64 decoded (2026-10-09; it used to decode every image for a size nobody compared: ~0.5 ms and ~700 KB of garbage per image, a 12 MiB JPEG with a late SOFn whole); `imageUrls` collects the URLs without rebuilding the state (`lift` rebuilds it, once, in the codec); both entry points check the same way - `systemOne` and, on the OpenAI protocol, `createDecision` (which skipped the checks until 2026-10-09). Host caps checked before sending: `DecisionProvider.maxQuestions` = 128 for Perplexity and Liquid (Jev took 129: none), `maxImageTiles` where set; a refusal by `systemOne` (IllegalArgumentException, thrown synchronously like the other request checks) surfaces from the adapter as an `OpenAIScalaClientException` (`repackAsOpenAIException` is applied to the whole chain). The request id prefers `x-typesafe-request-id` over `x-request-id` by priority (live: Jev sends only its own, d1 none). A missing Perplexity key names both `PERPLEXITY_API_KEY` and `SONAR_API_KEY`. Jev (an INLINE image part - it takes images as assets since 1.14) and `d1:free` read an image part as text (near-uniform answers, ~4x the tokens), so the adapter maps image content only when the host reads images (`imageInput = true`: `asOpenAI()` for Jev since 2026-10-14, `perplexityAsOpenAI`, `liquidAsOpenAI`, `asOpenAI(provider)` when `provider.readsImages`, `asOpenAI(service)` when `service.readsImages` - `TypeSafeService.readsImages`, added 2026-10-15: the provider's for a service of the factory, the wrapped one's for the retry adapter, false for any other implementation; `asOpenAIDecisions(service)` reads it too - or `asOpenAI(service, imageInput = true)` for a service that cannot tell; public `TypeSafeChatMapping.toState(messages, images)` - a user message with images becomes an array of its parts, consecutive text parts joined). `examples/typesafe/PerplexityDeciderSmokeTest` (shared `DecisionModelBenchmark`, also used by `LiquidD1SmokeTest`): the answers agree with Jev and d1; the decider takes ~210 ms at 1-3 questions plus ~7 ms per question (457 ms at 40) - the fastest of the three for a few questions; one run had ~1.1 s medians at 1-3 questions (a slow stretch); 2026-10-08 (v1.1, all sections passed): 282 / 264 / 369 / 528 / 862 ms at 1 / 3 / 10 / 20 / 40 (~15 ms per question), Jev 240-259 flat, d1:free 229-378 with 3 of 8 calls failing at 1-10 questions; the v1 id's answers to the docs' review changed with the update (defect 0.942 -> 0.996, mixed 0.950 -> 0.774, severity 1.78 -> 1.94) - one model under both names. **Decision providers** (like `ChatProviderSettings` for chat): `domain/DecisionProvider` (baseUrl, apiKeyEnvVariable, defaultModel, `decisionsPath` - `v1/systemone` or Perplexity's `v1/decisions` -, `models: DecisionModelListing` = `TypeSafe` (`GET v1/models` -> `{"models"}`) | `OpenAIStyle(query)` (`GET v1/models?<query>` -> `{"data": [{id, description, created}]}`, the release date from `created`) | `Fixed(models)`, `maxQuestions`, `images: DecisionImages` = `Unsupported` | `InState` | `ImagesField` (data URL strings) | `ImageObjects` (`{mediaType, base64}` objects, SubQ) (`readsImages`), `requestIdHeaders` by priority, `name` (label; the host name when unset), `apiKeyEnvFallbacks`, `maxImageTiles`, `protocol`, `apiKeyRequired`; `apiKeyFromEnv` names every variable when none is set, or is empty for a host that needs no key - then no `Authorization` header goes out) with the presets in `service/DecisionProviderSettings` (`typeSafe`, `liquid`, `perplexity`, `openAI`, `llamaCpp`, `openRouter`, `vercel`, `subq`, `microsoftFoundry(endpoint, deployment)`) - it replaced the private host profile; factory: `TypeSafeServiceFactory(provider)`, `forProvider(provider, apiKey: Option[String], timeouts)`, `withEngine(engine, provider[, apiKey])`, `asOpenAI(provider)` (image content per `provider.readsImages`); `liquid*` / `perplexity*` are shorthands. **OpenRouter** (`DecisionProviderSettings.openRouter`, `https://openrouter.ai/api/` + `v1/systemone`, `OPENROUTER_API_KEY`; live 2026-10-02, `examples/typesafe/OpenRouterDecisionsSmokeTest`): its decision models are listed ONLY with `GET /api/v1/models?output_modalities=decisions` (the plain list leaves them out) - `~typesafe/jev-latest` (default; bare `jev-latest` / `jev-1.13` work too), `typesafe/jev-1.13`, `liquid/d1`, `upstage/solar-decide`, `inception/mercury-decide:free`, `togethercomputer/tev1-4b-experimental`, `jaredpalmer/kev-4b`, `respan/span-01` / `-lite` / `-lite:free`, and, all live 2026-10-09 (16 decision models listed that day), `perplexity/pplx-decider-v1.1-27b` / `-v1-27b` (v1.1 answers as on Perplexity directly - defect 0.996 / mixed 0.77 / severity 1.94, 286 ms), `openai/gpt-6-luna-decisions` (1.000 / 1.00 / 1.78, 273 ms), `cloudflare/clef` / `clef-flash` (0.970 / 0.57 / 1.65 and 0.860 / 0.82 / 1.41), `upstage/solar-decide-flash` (0.977 / 0.99 / 1.12, ~0.9 s), the paid `inception/mercury-decide` and, listed later that day (17 models), `cloudflare/clef-omni` - a Qwen3-Omni-30B-A3B mixture of experts (3B active), text + image, $0.15 / 1M, the FASTEST decision model measured (~0.2-0.3 s at 1-40 questions) - and, listed 2026-10-09 / live 2026-10-10 (19 models), `microsoft/microsoft-decision-1` (Microsoft-Decision-1 with NO Foundry deployment, $0.042 / 1M; it refuses an EMPTY option description - 422 "value must not be empty") and `nace-ai/drex-v1.5` (NACE AI, 128k context, $0.04 / 1M) (constants `openrouter_*` in `NonOpenAIModelId` / `DecisionModelId` - the typesafe-client's id object (`domain/DecisionModelId.scala`, the cross-host name since 1.5.0; `TypeSafeModelId`, the 1.4.0 name, is a `@deprecated` (since 1.5.0) `val` alias of the SAME object in the `typesafe.domain` package object, so 1.4.0 code compiles with a warning - the user's call 2026-10-10: deprecate and redirect rather than drop, to be removed in a later release; pinned by `DecisionModelIdSpec`) -, all in `models-supporting-json-schema`); IMAGES (2026-10-10): the preset is `DecisionImages.InState` - an `image_url` part in the state array (a top-level `images` is a 400 "Top-level `images` is not supported"); a 64 x 64 blue square was blue at 0.95 (Clef Omni), 0.91 (Clef Flash), 1.00 (Perplexity's decider, Luna, d1, Mercury Decide and its free tier - d1 and Mercury are LISTED as text-only) and read as text (~0.33-0.48, near-uniform) by Jev, Kev, Tev1, Drex, Solar Decide (+ Flash) and Span-01; `cloudflare/clef` answered 0.99 once and 0.39 / 0.39 the next time (unreliable on a solid square) - pinned by a `TypeSafeServiceWireSpec` case, live in `OpenRouterDecisionsSmokeTest`'s image section; Span-01 judges with noul questions only (400 "Respan only accepts noul questions whose instructions and criteria are plain strings") over a text state or a conversation trace `{"input": [messages], "output": message}` (400 for any other object); the response `model` is the dated build (`liquid/d1-20260930`) plus extra `id` / `provider` / `usage.cost` fields; the request id is the `x-generation-id` header; errors `{"error": {"message", "code": <int>}}`, an upstream refusal wrapped as `HTTP 422: {...}` with the upstream status. Median latency (shared engine, ms, 1 / 10 / 40 questions): Jev 244 / 243 / 283, d1 358 / 336 / 460, Mercury Decide 517 / 642 / 966, Tev1 274 / 506 / 1,723, Kev 451 / 659 / 795, Solar Decide 985 / 10,633 / 46,878 (it slows ~1.2 s per question). **Cross-host latency** (`examples/typesafe/DecisionModelsLatencyBenchmark`, 2026-10-09, 24 models on 6 hosts, 640 calls in 10 min, 5 timed calls per cell after a warm-up, paced 250 ms - 1,250 ms for Foundry's 50 RPM; `runs=` / `counts=` / `only=` / `models=` / `budget=` (15 s per call, then the larger counts are skipped) / `pace=`; the table is in `docs/decision-models.md`): FLAT 0.2-0.35 s from 1 to 40 questions = Clef Omni (198-281), Jev direct (225-269; via OpenRouter +50-80 ms), Luna direct (145-250; via OpenRouter 195 -> 576), d1 (245-332; d1:free 429s on 11 of 30 calls at 250 ms pacing), Span-01 (270-379 - text state + nouls only, an object state is a 400), Microsoft-Decision-1 (274-360); GROWING = Perplexity's decider 290 -> 876, Mercury 273 -> 729 (bills the state only: 97 tokens at 40 q), Clef 412 -> 735, Clef Flash 395 -> 518, Tev1 271 -> 983 at 20 (400 "accepts at most 32 questions per request" at 40), Solar Decide Flash 1,090 -> 1,809, Solar Decide ~2 s PER question (22 s at 10). Input tokens at 1 / 40 q: Kev 41 / 1,125, Foundry 49 / 1,325, Jev 306 / 1,415, Span 47 / 1,587, d1 64 / 3,007, Clef 169 / 3,986, Clef Omni 166 / 3,944, Perplexity 116 / 5,093, Luna 182 / 6,449 (per question), Solar Flash 400 / 16,391. OpenRouter's `:free` ids share a free-models-per-day cap (span-01-lite:free 429 after Mercury's free tier used it). **Latency by context size** (`examples/typesafe/DecisionContextLatencyBenchmark`, 2026-10-14, 31 models, 477 calls in 257 s; one noul over a 19-token sentence repeated to 1k..128k tokens by Jev's count, 3 timed calls per size, a model stops at its first refusal; Jev with `typeSafeLongContext`; table in `docs/decision-models.md`): median s at 1k / 32k / 128k - Luna 0.23 / 0.43 / 0.66 (OpenRouter 0.70 at 128k), Span-01 Lite:free 0.31 / 0.45 / 0.91 (its tokenizer counts 1.5x: 194k), Jev 1.13 = 1.14 0.23 / 0.5 / 1.85, SubQ 0.24 / 0.55 / 1.79, ScaleDown 0.63 / 0.86 / 2.2, Drex 1.5 0.66 / 1.26 / 3.1, Solar Decide Flash 1.3 / 2.2 / 4.2, Perplexity's decider 0.30 / 2.85 / 17.5 (doubling per doubling, direct = OpenRouter); refused: d1 at 64k (422 "65536 tokens ... or 250000 bytes of text"), Microsoft-Decision-1 at 64k (its "about N tokens" pre-check is CHARACTERS / 4 - ~256k chars, ~48k real tokens), Clef Omni at 128k (413, a characters / 4 estimate too; at 64k it reported exactly 64,000 where its count would be 64,137 - apparently cut), Mercury Decide free at 128k (422 `context_length_exceeded`); Drex 2.0 SILENTLY TRUNCATES (9,756 tokens read at 16k, 23,790 at 128k). The OpenRouter account ran out of credits mid-run (402 "Insufficient credits. This account never purchased credits" -> `TypeSafeScalaApiUsageException`), so its paid decision models were not measured; Liquid's `d1:free` is gone (404; the listing has only `d1`); Vercel's free Laya refuses a state over ~512 tokens (422 "That request was rejected"). **Vercel AI Gateway** (`DecisionProviderSettings.vercel`, 2026-10-10): `https://ai-gateway.vercel.sh/typesafe/` + `v1/systemone` (the root `/v1/systemone` is a 404; `/v1/decisions` serves OpenAI's protocol too), `Authorization: Bearer` an AI Gateway key (`AI_GATEWAY_API_KEY`, `vck_...`, team > AI Gateway > API keys; a Vercel ACCOUNT token is a 401 "Authentication failed"), listing `GET /typesafe/v1/models` (TypeSafe-shaped, public, no input_modalities): `typesafe-ai/jev` / bare `jev`, `liquid/d1` (vision), `microsoft/microsoft-decision-1`, `openai/gpt-6-luna-decisions`, `convaiinnovations/laya` / `laya-free` (constants `vercel_*`), and by 2026-10-15 `perplexity/pplx-decider-v1.1-27b` (answered on the free tier: defect 1.00 in 427 ms, like Laya and ScaleDown's Classify); response adds `provider_metadata.typesafe.confidence` + `provider_metadata.gateway` (routing, cost, generationId); request id header `x-vercel-id`. Gates seen: 403 `customer_verification_required` until a card is on file, then a FREE-TIER team gets Laya only - 5 requests per minute per region (429 `rate_limit_exceeded` "Retry after 46s", `retry-after` header) - and 403 `no_providers_available` "Free tier users do not have access to this model" for the paid ones (Jev, d1, Microsoft, Luna - NOT verified through the gateway; d1's image format assumed `InState` from the AI SDK's `image_url` parts; the gateway also accepts a top-level `images` and an AI SDK `{type: json, value: [...]}` element). Validation before routing, FLAT `{"message", "error_type": "invalid_request"}` (2-10 score levels, 255 options, string/object/array state, a missing model) - `HandleTypeSafeErrorCodes.openAIErrorType` reads the flat `error_type` too; 404 `{"error": {"type": "model_not_found"}}`; a wrong path an HTML 404. Decision fallbacks (`providerOptions.gateway.models`, confidenceBelow / probabilityBetween) are not sent by the client. Laya: the review defect 0.83 / negative / severity 1.74 in 0.5-1.4 s, 199 input tokens; 40 nouls OK (1,480 tokens, ~37 per question), 200 nouls / a 20k-token state = 413 `AI_APICallError` "That request is too large for this model" (-> TokenCountExceeded, `exceedsContext` matches it on 413 too; Perplexity's 32 MiB 413 stays InvalidRequest), a ~8k-token state / a noul WITHOUT instructions = 422 `AI_APICallError` "That request was rejected", an unknown top-level field is IGNORED, a 1-option choice OK; the 5-per-minute window counts every call of the last minute (a 3rd quick call after 2 paced ones 429s). Live `examples/typesafe/VercelAIGatewaySmokeTest` (paced 13 s; `pace=0` with credits); wire spec + error spec cases. Other hosts copy the protocol (Upstage, meraGPT, milliseconds.ai, SiliconFlow, Berget, Opper, Featherless, Ollama 0.35+ locally - not live-verified, no keys); xAI's `POST /v1/decisions` exists but is gated (403 "Access to the decisions endpoint is denied" - an xAI key needs the permission in console.x.ai); OpenAI's went public on 2026-10-06 with a protocol of its own (the next bullet). **Microsoft-Decision-1** (Microsoft Foundry, public preview 2026-10-09; Qwen3.5-9B base, $0.042 / 1M input tokens, US / EU data zones; live-verified 2026-10-09 on a Sweden Central resource): System One at `POST <resource endpoint>/providers/microsoft/v1/systemone` (`https://<resource>.services.ai.azure.com`; the launch example's `<endpoint>/v1/systemone`, the Azure OpenAI deployment paths and `/models/...` are all 404 `Resource not found`; `/providers/typesafe/v1/systemone` and `/providers/microsoft/systemone` alias it; `?api-version` optional), `Authorization: Bearer <key>` or `api-key` - `DecisionProviderSettings.microsoftFoundry(endpoint, deployment)` (a trailing `/providers/microsoft` on the endpoint is stripped) / `TypeSafeServiceFactory.microsoftFoundry()` (+ `WithEngine`, `AsOpenAI`; `FOUNDRY_BASE_URL`, `FOUNDRY_API_KEY`, `FOUNDRY_MODEL`). The request's `model` is a DEPLOYMENT name (`DecisionProviderSettings.FoundryDefaultDeployment` = `decision-1`; Foundry proposes `Microsoft-Decision-1`, which Azure refuses with `ContainsReservedWord`, deployment names are case-insensitive): `Microsoft-Decision-1` / `jev-latest` as the model -> 404 `DeploymentNotFound`, none -> 400 `no_model_name`; the response's `model` is `microsoft-decision-1`; `Models.microsoft.microsoft_decision_1` = `Microsoft-Decision-1` (the catalog / deployment `model` spelling), while `models-supporting-json-schema` keeps the lower-case id as a `-microsoft-decision-1` deployment-name suffix (another deployment name: `enforceMode = Some(json_schema)` or the JSON-object fallback). `listModels` = `DecisionModelListing.AzureDeployments(modelPrefix)`: `GET <endpoint>/openai/deployments?api-version=2023-03-15-preview` (the ONLY api-version that list answers - `2024-10-21` / `2025-04-01-preview` are 404s; `/openai/v1/models` lists Azure's whole catalog, `/providers/microsoft/v1/models` is a 400 `no_model_name`), entries `{id, model, status, created_at}` kept by the model prefix, the deployment id as the name. Live limits: 255 questions (`maxQuestions`; a 422 "request has 256 questions; the limit is 255"), choice 2-255 options and score 2-10 levels (ONE option / level is a 400 `unsupported_request_argument` "requires 2-255 options" / "requires 2-10 levels"), state + questions under 64,000 tokens (422 "request is about 165021 tokens; the limit for the state plus all questions is 64000" -> `TypeSafeScalaTokenCountExceededException`, `HandleTypeSafeErrorCodes` now matches it on 422 too), body under 1 MiB (413 `{"detail":"request body too large: limit is 1048576 bytes"}`); a noul WITHOUT instructions is accepted (Jev 400s), a noul `criteria` string is a 422 (Go backend: "cannot unmarshal string into ... typeSafeNoulCriteria"), numeric score levels a 422, an unknown top-level field a 400 `unrecognized_request_argument` (so NO `images` field), an image part in the state is read as text (`DecisionImages.Unsupported`), a number state a 400, null / array / object states fine; score answers carry a `legend`; errors are Azure's `{"error": {"code", "message", "details"}}` (code -> `errorType`; the 401's code is "401") or the backend's `{"detail": "invalid TypeSafe request: ..."}`; request id `apim-request-id` (+ `x-request-id`); `x-ratelimit-limit-requests: 50` per 60 s (the deployment's RPM), no 429 in 58 back-to-back calls. Latency: 0.2-0.7 s per call, 128 nouls 0.6-0.7 s, 200 nouls 1.0 s, a 30k-token state 0.9 s; `input_tokens` ~20 per noul (the state read once, like Jev). Pinned by `TypeSafeServiceWireSpec` (route, deployment model, listing, the 422) and `HandleTypeSafeErrorCodesSpec`; walkthrough `examples/typesafe/MicrosoftDecision1SmokeTest` (10 sections, all passed). **SubQ Snap** (`subq-snap-preview`, Subquadratic, public preview 2026-10-12 - x.com/alex_whedon/status/2109676361371824229; docs.subq.ai/llms.txt, every page as `.md`): `DecisionProviderSettings.subq` = `https://api.subq.ai/` + `v1/systemone`, `SUBQ_API_KEY` (vault name the same), $0.05 / 1M input, output free. Live 2026-10-12: the limit is EXACTLY 295,957 input tokens by SubQ's own count (`usage.input_tokens`, question included; one token more -> 400 `validation_error` "Input exceeds the token limit.", already a TokenCountExceeded via the `exceeds the token limit` match) - ~77% of the advertised 384K. Proof: a refused request reports no usage, so the test text was made countable - SubQ counts the 15-word sentence "The quarterly report lists revenue, costs, staffing, and a customer complaint about a double charge. " as exactly 19 tokens, plus 87 for the one noul (every answered request from 1 to 15,572 sentences matched 19n + 87 exactly), then bisected: 15,572 sentences = 295,955 answered, + 2 words = 295,957 answered, + a third 1-token word refused (~1.4 s at the limit); warm ~230 ms at 1 question, 320 at 10, 410 at 40 (benchmark: 222 / 370 / 470, tokens 116 / 2,402 - ~60 per question, the state read once), 95k tokens ~0.7 s. IMAGES only as `{"mediaType", "base64"}` objects (bare base64) in a top-level `images` array -> the new `DecisionImages.ImageObjects` (`SystemOneCodec.withImageObjects`, `DecisionImage.mediaObject`); a data URL string there is a 422 "images/0: must be object", an `image_url` part in the state is read as TEXT (0.49 vs 0.99 lifted); docs: <= 4 images, 4 MiB each, 8 MiB total, body 13 MiB. Errors TypeSafe's `{"detail": {"error_type", "message"}}`: 422 unknown model (the early-access chat model `subq-preview` too - our key has no access; `/v1/models` lists only the decision model, and answers even a BAD key), 422 for a 1-option choice, 11 score levels, a noul without instructions, a question name > 100 chars (100 OK, an EMPTY name accepted); 402 out of credits -> `TypeSafeScalaApiUsageException` (mapped 2026-10-12, not provoked); numeric score levels accepted; no question cap (513 OK); no request id header (`requestIdHeaders = Nil`); unknown top-level fields ignored; probabilities unrounded. Listing `Fixed` (the API would list the chat model for early-access keys). Pinned by `TypeSafeServiceWireSpec` / `HandleTypeSafeErrorCodesSpec` / `DecisionCodecSpec` / `DecisionImageSpec` cases; walkthrough `examples/typesafe/SubQSnapSmokeTest` (11 sections incl. the inferred-schema OpenAI call and images both ways - all passed on 2.13 and 3); benchmark host `subq`.
- **JevDay: Jev 1.14, images, boxes, long context** (typesafe-client, 2026-10-14; thread x.com/CompleteSkeptic/status/
  2110488924309348860, blog typesafe.ai/blog/jev-1-14, docs docs.typesafe.ai/images, /primitives/box,
  /models#context-length; the live OpenAPI spec - still "0.2.0" - re-vendored with `Asset`, `BoxQuestion`, `BoxAnswer`,
  `BoxCoordinates`, the two headers and per-type request / response examples, all decoded by `OpenApiConformanceSpec`):
  - Models: `jev-1.14.0` (`Models.typesafe.jev_1_14_0`, in `models-supporting-json-schema`) = `jev-preview`; `jev-latest`
    stays `jev-1.13.0` until ~2026-10-21; `jev-1.14` is a 400 "Unknown model"; `/v1/models` still lists only the two
    aliases. TypeSafe's own "antibench" (don't trust benchmarks, their words): intelligence 1.14 60.0 / 1.13 58.9 / Kev-27B
    46.7 / Perplexity decider 46.0 / Clef 44.3 / Clef Flash 38.8 / Kev-4B 36.9 / d1-3B 33.8; calibration error 1.6 / 1.8 /
    then 10.3+ (Perplexity's decider 35.0). Ten clear multilingual tickets: both builds 10/10 (no visible gain at that
    ceiling).
  - Images ("dreamer-ready", both builds): a top-level `assets` map `{placeholder: {"type": "image", "format": "png" |
    "jpg" | "jpeg", "data_base64"}}` (or a multipart `part`), the placeholder written as or inside any string of the state,
    instructions or criteria (replaced left to right; object keys never; every asset must be used - else 400 "Invalid
    image request."; each use is read again: 512 x 512 ~750 tokens, twice ~1,500), plus the header
    `TypeSafe-Danger-Zone-Images: true` (without it: 400 `api_usage_error` "Images are experimental. Send the header
    TypeSafe-Danger-Zone-Images: true to use them."; the header on a request without images is harmless). PNG / JPEG
    only (the format read from the bytes; WebP 400 "Invalid image request."), 256..1,568 px a side and 78,400..2,458,624
    pixels (64 x 64, 256 x 256, 1600 x 1200: 400 "Invalid image dimensions."), never resized, EXIF orientation not applied.
    The client: `DecisionImages.Assets` on the `typeSafe` preset - `SystemOneCodec.withAssets` replaces every image part in
    the state AND the questions with a name-based UUID of its data URL (`DecisionImage.replaceImages`; the same image =
    one asset) and the codec's new `headers(body)` adds the opt-in when the body has assets or a box question;
    `DecisionImage.assetProblem` refuses WebP / out-of-bounds images before I/O (`checkImages` also walks the
    questions for Assets); `TypeSafeServiceFactory.asOpenAI()` and `asOpenAI(service)` map image content
    (`TypeSafeService.readsImages`).
    An `image_url` part left inline is read as TEXT (0.21, 2,740 tokens). Live: red circle red 0.98-1.00 / circle 1.00
    on both builds, reference picture in instructions (same 1.00 / different 0.01), options by example pictures 1.00.
  - Box (Jev 1.14 only; 1.13 answers a bare 400 "Invalid request."): `BoxQuestion(instructions)` (no criteria - extra
    ones are ignored) -> `BoxAnswer(box: BoundingBox(top, bottom, left, right), confidence: Option[Double])` (fractions
    of the image from the top-left; confidence may be null per the spec; `SystemOneResponse.box` / `boxes`,
    `BoundingBox.inPixels` / `padded` - a negative margin refused, it would turn the box inside out). Needs the images header too (client-added); a box without any image answers
    anyway (confidence 0.01). Live: a red rectangle and a blue circle within 0.02 of their edges (confidence 0.73-0.84),
    an ABSENT target's box confidence 0.03-0.05 (its noul 0.01) - "no not-found answer", pair it with a noul. OpenAI's
    protocol and ScaleDown refuse a box before I/O (IllegalArgumentException); a BoxAnswer maps to
    `DecisionAnswer.Unknown("box")` on OpenAI's interface. Since 2026-10-15 (the user's ask: "jev is the only that
    will ever support it") `DecisionProvider.boxQuestions` (default false; true on `typeSafe` / `typeSafeLongContext`)
    gates them: `TypeSafeServiceImpl.systemOne` refuses any `BoxQuestion` for another provider before I/O
    (IllegalArgumentException "<label> answers no box questions (<names>) - they are TypeSafe's ...", so `decide[T]`
    and the JSON schema adapter too - an `OpenAIScalaClientException` there); a provider of your own opts in with
    `boxQuestions = true`. Jev 1.13's bare 400 `{"detail":{"error_type":"api_usage_error","message":"Invalid
    request."}}` for a request with a box question gets a hint ("- box questions need Jev 1.14 or later (e.g.
    jev-1.14.0), an older model answers them so"; same `TypeSafeScalaApiUsageException`, the original as cause) - not
    refused up front, since `jev-latest` moves to 1.14 (~2026-10-21). Pinned by three `TypeSafeServiceWireSpec` cases;
    live in `JevDangerZoneSmokeTest` (16/16 on 2026-10-15).
  - Long context: header `TypeSafe-Danger-Zone-Long-Context: true` (both builds) - the new `DecisionProvider.extraHeaders`
    (static, every request incl. listings) and the preset `DecisionProviderSettings.typeSafeLongContext`; since 1.7.0
    (the user's call 2026-10-22) the factory's Jev (`apply` / `withEngine` / `asOpenAI` with key + URL params) takes
    `longContext: Boolean = true` (`jevProvider`: the long-context preset, or `typeSafe` when false) - live that day a
    short request answered identically with and without it (same latency ~0.3-0.57 s, answers, 383 tokens);
    `TypeSafeServiceFactory(DecisionProviderSettings.typeSafe)` stays without it. Both danger-zone headers are still
    REQUIRED on 2026-10-22 (images / box 400 "Images are experimental..." without, 42k tokens `max_tokens_exceeded`
    without), and `jev-latest` now answers as `jev-1.14.0`; header names
    `TypeSafeImagesHeader` / `TypeSafeLongContextHeader`. Exact limits by `usage.input_tokens` (Jev counts the test
    sentence as exactly 19 tokens, like SubQ): default **33,024** for a one-question request (the docs' 32k per question)
    and ~65.8k per request (45 long questions = 65,110 OK, 50 = 69,150 refused - the docs' 64k), **262,400** for both with
    the header (the docs' 262k) - each the round number + 256; one more = 400 `max_tokens_exceeded`. 120k tokens in 1.7 s,
    250k in 4.6 s.
  - The adapters: the JSON schema planner (`SchemaQuestions`, so `asOpenAI()` and `decide[T]`) asks an `object` of
    EXACTLY the four `number` properties `top` / `bottom` / `left` / `right`, EACH a fraction (`minimum` 0, `maximum` 1,
    no `enum` - `isBox` / `isFraction`), as a `BoxQuestion` (`BoxSlot`; its description = the instructions; assembled
    as `{top, bottom, left, right}`; a `<base>_confidence` sibling = the box's confidence, left out when null).
    `BoundingBox`'s edges carry `@JsonSchemaRange(0, 1)`, so its derived schema is a box; the range is the opt-in (a
    review on 2026-10-15 caught the shape-only rule turning a `Margins(top, bottom, left, right: Double)` - refused as
    free numbers before - into a box question, and ranged / enum edges, score questions before, too). Four free numbers
    with those names stay refused, other ranges / enums stay score questions. `BoundingBox` has a companion `Format`,
    so `case class Detection(red: BoundingBox, ...)` + `Json.format` works with no import.
    `TypeSafeServiceFactory.asOpenAI()` and `asOpenAI(service)` map image content (`TypeSafeService.readsImages`, the provider's; until a 2026-10-15 review fix `asOpenAI(service)` - the documented form over a shared engine or the retry adapter - still refused it). OpenAI's Decisions interface
    (`asOpenAIDecisions(typeSafe)`): an `input_image` goes through `OpenAIToSystemOne` -> image parts -> assets + header;
    `asOpenAIDecisions(typeSafeLongContext)` sends the long-context header (OpenAI's question union has no box, so it
    stays System One's). Live: the box field came back (0.49, 0.81, 0.26, 0.50) vs the true (0.5, 0.8, 0.25, 0.5) via
    both, `createDecision` + `input_image` red 0.96 / circle, + long context 57k tokens.
  - Not through OpenRouter: it silently DROPS `assets` (200, the placeholder read as text) and its validator refuses
    `box` ("No matching discriminator: noul, choice, score"); OpenRouter lists `typesafe/jev-1.14` since 2026-10-15 (answered 2026-10-16, when OpenRouter listed 25 decision models - new `liquid/d1-ultra`, `respan/span-02` (unlike Span-01 it takes choice and score questions and object states - live 2026-10-16, so the examples' Span-01 special-casing matches `span-01` only) - and all 25 answered `OpenRouterDecisionsSmokeTest nobench` on the user's test key; OpenRouter's `~typesafe/jev-latest` already resolves to `typesafe/jev-1.14-20261014`; constants `openrouter_jev_1_14` / `_liquid_d1_ultra` / `_span_02`, in `models-supporting-json-schema`). The data opt-in is a console
    setting (Organization > "Help improve TypeSafe models"), not an API flag. Compression (gzip / zstd) and multipart
    uploads exist; the client sends base64 JSON.
  - Pinned by `OpenApiConformanceSpec`, `DecisionCodecSpec` (assets from state + questions, one per image, the header
    rule, box refusals), `DecisionImageSpec` (`assetProblem`, `asset`, `replaceImages`) and four `TypeSafeServiceWireSpec`
    cases (assets + header + a box read, long-context header incl. the listing, the adapter's image, the 64 x 64 refusal);
    plus `SchemaQuestionsSpec` (box planning / assembly / refusals), `TypeSafeDecisionSpec` (a `BoundingBox` field) and a
    wire case for `createDecision` with an `input_image` + long context; live `examples/typesafe/JevDangerZoneSmokeTest`
    (16 sections, all passed 2026-10-14).
- **Images through both OpenAI-shaped adapters** (2026-10-15, the user's ask after the review fixes;
  `examples/typesafe/DecisionImageAdaptersSmokeTest [only=<host,...>] [models=...]`, one red circle + three nouls through
  `asOpenAI(service)` + `createChatCompletionWithJSON` AND `asOpenAIDecisions(service)` + `createDecision` with an
  `input_image`; a model reads the image when P(red) >= 0.7, P(blue) <= 0.3, P(circle) >= 0.7): EVERY image model read it
  through both - Jev 1.13 and 1.14 (assets), Perplexity's decider (in the state), Luna (`input_image`), Liquid's paid `d1`
  (`images`), SubQ (image objects), OpenRouter's `mercury-decide:free`, Vercel's `perplexity/pplx-decider-v1.1-27b` and
  `scaledown/scaledown-classify-1` (the state's document, 0.88 / 0.11 / 0.85) - both on Vercel's FREE tier; Microsoft
  Foundry refused before sending in both adapters; the text-only models on image hosts refuse loudly at the host
  (Span-01 Lite 400 "Respan does not accept \"image_url\" parts in state", Laya 422); ScaleDown direct 402 (no key in the
  vault - the body passed its validation). Images are allowed PER HOST (`DecisionProvider.images`), not per model:
  OpenRouter's paid text-only decision models (Jev, Kev, Tev1, Drex, Solar Decide) read an image part as text silently
  (2026-10-10) - not re-checked (no OpenRouter credits); a per-model opt-out (like `modelProtocols`, or the listing's
  input modalities) is the possible follow-up.
- **ScaleDown's Classify** (typesafe-client, 2026-10-13; launch post x.com/neal_k_patel/status/2109978626124898587 -
  "Constrained Decoding Models", Classify / Extract / Summarize, $0.05 / 1M input, output free, 1M context):
  - Hosts: `DecisionProviderSettings.scaleDown` (`https://api.scaledown.xyz/` + `v1/scaledown`, `SCALEDOWN_API_KEY` in an
    `x-api-key` header - the new `DecisionProvider.apiKeyHeader`; models `classify-1` / `classify` = the same model;
    `GET v1/models` is OpenAI-style with TOP-LEVEL modalities as `{type}` objects, read by `openAIStyleModel`, which keeps
    `output_modalities` containing `decisions`; request id `x-amzn-requestid`), OpenRouter `scaledown/classify-1`
    ($0.04 / 1M, response model `scaledown/classify-1-20260928`) and Vercel `scaledown/scaledown-classify-1` (open to a
    free-tier team, 5 requests per minute). `classify` on OpenRouter does not exist (400).
  - Text only: an object / array state is a 400 on OpenRouter ("ScaleDown state must be a string or an object with only
    text, document, and document_mime_type") and a 422 on its own host ("'state.text' or 'state.document' must be
    provided"); object instructions / levels and null option descriptions 400 ("ScaleDown only accepts plain-string
    instructions and criteria"); OpenRouter requires `instructions` on every question; a noul's `criteria` are accepted
    and IGNORED (the cat / "animal" probe: 0.49 with the field, 0.95 with "Yes when / No when" lines). Hence the new
    `DecisionProtocol.ScaleDown` (`impl/ScaleDownCodec`): text as is, its own `{text, document, document_mime_type}` as
    is, other JSON PRETTY-printed (benchmark of 6 states x 3 nouls x 2: compact JSON mean error 0.12 - a plain message
    with instructions read as an injection at 0.29-0.39 -, pretty 0.08, `key: value` 0.09), an array of texts one per
    line, ONE image part -> `document` (bare base64) + `document_mime_type` with an `[image 1]` marker (a second is an
    IllegalArgumentException before I/O), the noul criteria folded (`SystemOneToOpenAI.noulInstructions`, shared with
    OpenAI's codec), absent instructions / descriptions as "", `{label, description}` levels as `label: description`.
    Per model: `DecisionProvider.modelProtocols` (prefix -> protocol, first match; `protocolFor(model)`), set on the
    OpenRouter AND Vercel presets for `scaledown/`; `DecisionCodec(provider, model)` is now per request.
  - Live 2026-10-13 (launch day; `examples/typesafe/ScaleDownSmokeTest [target=openrouter|vercel|scaledown]`, 13
    sections): ALL passed through OpenRouter and Vercel; direct without credits the listing passed and every request
    the client builds came back 402 "Insufficient credits" (a `TypeSafeScalaApiUsageException`) - it validates BEFORE
    the credit check (malformed / unknown model / empty map / 1-level score = 422 FastAPI lists), a bogus key reads as
    one without credits. Documents: through OpenRouter only with a non-empty text next to it; read by OCR and vision
    (invoice total 0.97, blue vs red told apart; PNG / JPEG / WebP all fine; a data-URL document is a 422 "OCR
    processing failed"). Billing per question (~184 tokens per noul about a one-line review). Latency 0.4 / 0.6 / 0.9 /
    2.4 s at 1 / 10 / 40 / 129 nouls, 7-15 s at 150-175; over ~29 s = 504 (AWS API Gateway): 200 / 256 questions timed
    out, and that day random calls took 15-30 s or 504'd (transient - the 1-option choice and labels-as-descriptions
    504s answered on retry); answers vary a little between requests (0.44-0.55). No question cap otherwise.
  - **TLS 1.3 ONLY** on its own host (`openssl -tls1_2` gets no cipher; SubQ / TypeSafe / OpenRouter take 1.2). Up to
    ws-client 1.1.1 the Play WS engine could not speak it: `PlayWSClientEngine` built a bare shaded
    `DefaultAsyncHttpClientConfig` whose `ahc-default.properties` enable `TLSv1.2, TLSv1.1, TLSv1` -> "ConnectException:
    Received close_notify during handshake" on EVERY call (any TLS 1.3-only host). ws-client 1.1.2 (2026-10-15) offers
    the JDK's default client protocols instead (`TLSv1.3, TLSv1.2` on JDK 11+, read from a throwaway `SSLContext`) unless
    AHC's list is configured (`-Dplay.shaded.ahc.org.asynchttpclient.enabledProtocols=...` or an `ahc.properties`
    under `play/shaded/ahc/org/asynchttpclient/config/`), and honours `jdk.tls.client.protocols`. Verified live
    2026-10-15 with `ScaleDownSmokeTest target=scaledown` (a dummy key - the listing answers any key, valid bodies 402,
    an unknown model 422): 1.1.1 without the old system-property workaround = close_notify on all 12 calls; 1.1.2 = every
    call answered by the host; 1.1.2 + `enabledProtocols=TLSv1.2` or `-Djdk.tls.client.protocols=TLSv1.2` = close_notify
    again (the overrides win), `enabledProtocols=TLSv1.3` = answered. The examples' `System.setProperty` workaround was
    removed with the bump. Provider sweep the same day (`examples/ProviderConnectivitySmokeTest` - listing / chat /
    stream per provider through its own factory, one JVM per target under `-Djavax.net.debug=ssl:handshake`; plus
    `DecisionModelsLatencyBenchmark only=<host>` for the 9 decision hosts): the engine offered `[TLSv1.3, TLSv1.2]` and
    EVERY host negotiated TLS 1.3 - OpenAI, Anthropic (API, Foundry, Bedrock runtime + mantle), Gemini (native and its
    OpenAI endpoint), Groq, Cerebras, Fireworks, Mistral, Together, xAI, DeepSeek, Novita, SambaNova, Cohere
    (`https://api.cohere.ai/compatibility/v1/`), Meta, OpenRouter, Vercel (chat + decisions), Liquid (chat + decisions),
    Perplexity (Agent API + decisions), TypeSafe, OpenAI's decisions, Foundry's Decision-1, SubQ, ScaleDown - zero
    TLS / connection failures. None is TLS-1.2-only, so the fallback was checked on `tls-v1-2.badssl.com:1012`: 1.1.2
    offers 1.3 + 1.2 and negotiates 1.2 (1.1.1 offered 1.2 alone - the JDK drops AHC's 1.1 / 1.0); a TLS-1.1-only server
    fails on both. Found on the way (NOT TLS) and fixed the same day: `listModels` could not parse Gemini's OpenAI
    endpoint, DeepSeek, SambaNova and Cohere (no `created`), OpenRouter and Together (no `owned_by`; Together a
    top-level array) - the `ModelInfo` reads required both since 2023. Now only `id` is required: `ModelInfo.created:
    Option[ju.Date]`, `owned_by: Option[String]` (an API change for 1.6.0; every field defaults, so `ModelInfo(id)`
    works), `created` read as Unix seconds (number or numeric string) or an ISO-8601 string, else from Anthropic's
    `created_at`, a field of an unexpected type read as absent; `listModels` takes `{"data": [...]}` or a bare array.
    Pinned by `ModelListingWireSpec` (client-stream; the recorded listings in `test/resources/model-listings/`); live:
    all 18 OpenAI-compatible listings parse.
  - Also listed on OpenRouter 2026-10-12 / 13 (live, in `models-supporting-json-schema`): `nace-ai/drex-v2.0` (128k,
    $0.06 / 1M, text) and `~perplexity/pplx-decider-latest` (the latest decider's alias, $0.02 / 1M; `~perplexity/pplx-decider-27b-latest` until OpenRouter relisted it on 2026-10-14, when `perplexity/pplx-decider-v1-27b` left the listing) - 22 decision
    models on OpenRouter that day.
- **OpenAI's Decisions API as a decision provider** (typesafe-client, 2026-10-07): `DecisionProviderSettings.openAI`
  (`gpt-6-luna`, `OPENAI_SCALA_CLIENT_API_KEY` else `OPENAI_API_KEY`, `v1/decisions`, a fixed model list, 200 questions,
  images, `x-request-id`) speaks `DecisionProtocol.OpenAI` - `DecisionProvider.protocol` picks the wire format and
  `TypeSafeServiceImpl` the `impl/DecisionCodec` (`SystemOneCodec` | `OpenAIDecisionsCodec`, which reuses core's
  `domain/decisions` JSON): a noul -> a predicate (yes / no criteria appended to the instructions), a choice -> a choice
  (criteria as descriptions), a score -> a score (`{label, description}` levels kept); the state -> `input` (text as is,
  JSON as its compact text with each image part replaced by `[image n]` and sent as an `input_image`, a chat message's
  parts as one message); answers back by name (by position when unnamed), a refusal -> `UnknownAnswer("refusal", ...)`.
  "Decision input exceeds the token limit." is a `TypeSafeScalaTokenCountExceededException` (rerank splits on it).
  `DecisionProvider.maxImageTiles` (none for OpenAI, which scales images - nor, since 2026-10-08, for Perplexity, which scales them too; a host that needs one sets it) replaced the tile cap
  that image support implied; the chat mapping (`TypeSafeChatMapping.toState`) now checks an image's format only.
  Live 2026-10-07 (`examples/typesafe/OpenAIDecisionsSmokeTest`, all passed): native createDecision (refund 1.0, billing
  1.0, urgency 1.79), a refusal, `decide[Triage]` (Billing), rerank (reset passage 1.00, injection 0.00), an image (blue
  1.0), `createChatCompletionWithJSON` through `asOpenAI(DecisionProviderSettings.openAI)` and a guardrail (injection
  flagged), 230-360 ms each when warm. Pinned by `DecisionCodecSpec` and three cases in `TypeSafeServiceWireSpec`.
- **Liquid's d1 with images, Open d1 and llama.cpp** (typesafe-client, 2026-10-07):
  - Liquid lists the paid `d1` (`Models.liquid.d1`, text + image, $0.04 / 1M input tokens, `usage.cost` in the
    response) next to `d1:free` (text only: an image is a 422 "The model `d1:free` does not accept images."). Its
    `/decisions/v1/models` entries carry `input_modalities` -> `ModelMetadata.input_modalities` (also read from an
    OpenAI-style list's `architecture.input_modalities`).
  - Images: `DecisionImages.ImagesField` (Liquid, llama.cpp) - `DecisionCodec(provider)` lifts the state's image parts
    into a top-level `images` array and leaves `[image n]` markers (`DecisionImage.lift`, shared with the OpenAI codec).
    Live: Liquid lifts the parts of an ARRAY state itself, but reads one nested in an object or a lone-part state as
    text (blue 0.56, 227 tokens vs 0.9999 lifted); at most 8 images, 10,000 32 x 32 patches in all, aspect ratio 100
    (each a quick 422); PNG / JPEG / WebP only - GIF is a 422 despite the docs (Perplexity refuses GIF too; OpenAI's
    Decisions API takes it, but the client's format check still refuses it); `audio` is silently ignored.
  - Open d1 (d1-3B: LFM2.5-VL-3B, 32k context; d1-omni-600M: text + images or 16 kHz audio up to 30 s, experimental;
    GGUF repos `LiquidAI/d1-3B-GGUF`, `LiquidAI/d1-omni-600M-GGUF`, served by `llama-server` at `/v1/systemone` with
    `images` / `audio` fields): mainline llama.cpp b11476 (2026-10-07) could NOT load either ("unsupported decision
    model type: d1"; the omni GGUF fails on a missing tensor) and no llama.cpp PR adds it yet - re-check before claiming
    support. Constants `liquid_d1_3b_gguf` / `liquid_d1_omni_600m_gguf` = the router-mode ids (`LiquidAI/d1-3B-GGUF:Q8_0`).
  - `DecisionProviderSettings.llamaCpp` (`http://127.0.0.1:8080/`, key optional `LLAMA_API_KEY`, `OpenAIStyle()` listing
    keeping only entries whose `architecture.output_modalities` contain `decisions` (or have none), `ImagesField`, no
    request id header). Live with b11476 and Julia-1 / Laya (text-only decision models llama.cpp does run): a server of
    one model ignores `model` (answers with the file path); a router needs it (400 "model name is missing from the
    request" / "model 'x' not found"); `?output_modalities=` is ignored; an image part in a plain array state is read as
    TEXT (llama.cpp lifts only chat-message parts - hence `ImagesField`); `images` on a model without a projector is a
    501 `not_supported_error` -> `TypeSafeScalaInvalidRequestException` (501 is not retried); `stream` / unknown fields
    ignored; a null state is a 400; score answers carry a `legend`. Julia-1 (168 MB) put the typed triage in Sales;
    Laya got it right.
  - Live examples: `examples/typesafe/LiquidD1ImagesSmokeTest` (nested image, two images by order, the OpenAI adapter
    with an image, `d1:free` refused - all passed, 420-730 ms) and `LlamaCppDecisionsSmokeTest [model]` (all passed with
    `Laya-Q8_0`). Pinned by `DecisionCodecSpec`, `DecisionImageSpec` (`lift`) and four cases in `TypeSafeServiceWireSpec`.
- **Google's Gemini Decisions API** (typesafe-client, 2026-11-16; launched 2026-11-11 - blog.google "Gemini Decisions API", docs aistudio.google.com/docs/decisions-api): `gemini-decision-1` (`Models.google.gemini_decision_1`, in `models-supporting-json-schema`), $0.10 / 1M input (the shared input billed once per request), output free, text / images / audio / video / PDFs. `DecisionProviderSettings.gemini` = `https://generativelanguage.googleapis.com/` + `v1beta/decisions`, `GOOGLE_API_KEY` else `GEMINI_API_KEY` in `x-goog-api-key` (`apiKeyHeader`), `Fixed` listing, `maxQuestions` 1000, `DecisionImages.InState`, no request id header, `protocol = DecisionProtocol.Gemini` - its own wire format, mapped by `impl/GeminiDecisionsCodec(model)` (per request: the response names no model): request `{model, input, questions: {key: {type, instructions, criteria}}}` - `input` text as is, a chat message's parts as content blocks (`{type: text, text}` - adjacent ones run together, so consecutive texts are joined by `\n` - and `{type: image, data: <bare base64>, mime_type}`), other JSON its compact text with `[image n]` markers + image blocks after it (`DecisionImage.lift`); keys must match `[A-Za-z0-9_-]{1,64}` (400 "question IDs must be 1-64 characters matching [A-Za-z0-9_-]+"), so `GeminiDecisionsCodec.keys` keeps a valid name and gives the others `q<n>` (index-based, skipping taken keys), the answers mapped back by name; EVERY question needs non-empty instructions (400 "must have non-empty instructions" / "missing field") - a criteria-only noul gets "Yes when: / No when:" lines, a choice / score "Which option / level applies?"; noul criteria `{true_description, false_description}`, choice criteria option -> description (`""` when none; 2..255 options), score criteria an array of level texts (`{label, description}` -> `label: description`; 2..255 levels, the domain caps 10); answers in System One's shapes (read by the shared `Answer` format), a score's legend replaced by the levels as asked; usage `total_input_tokens` / `total_output_tokens`. Live 2026-11-16 (raw probes, then `examples/typesafe/GeminiDecisionSmokeTest` 15/15): ~0.3-0.5 s per call, 200 nouls 0.7 s (9,463 tokens), a 64 x 64 blue PNG blue 0.87-0.90 / red 0.11-0.14 (~1,090 image tokens); 1,001 questions a 400; ~285k tokens a 400 "The input token count exceeds the maximum number of tokens allowed 262144." (`exceedsContext` matches it -> TokenCountExceeded); an unknown top-level field a 400 "Unknown parameter"; an unknown model a 404 `not_found`; errors `{"error": {"message", "code": "invalid_request" | "not_found" | "safety" | ...}}` (errorType the string code) except a bad key - Google's own 400 `{"error": {"code": 400, "status": "INVALID_ARGUMENT", "details": [{"reason": "API_KEY_INVALID"}]}}`, classified Unauthorized (`googleKeyInvalid`). Through OpenRouter (`google/gemini-decision-1`, paid - 402 on the test account) and Vercel (403 free tier) it is plain System One. Pinned by `DecisionCodecSpec` (keys, input, questions, answers), a `TypeSafeServiceWireSpec` case and `HandleTypeSafeErrorCodesSpec`.
- **Decision models listed 2026-11-16 .. 12-01** (typesafe-client; raw System One probes 2026-12-02, the review defect
  0.92-0.98 / negative everywhere): Liquid `d1.2`, `d1.2-ultra`, `d1.3-ultra` (direct, `LIQUID_API_KEY`; the `liquid`
  preset's default stays `d1.1`; d1.2's new answer types - read a text / number / date, spans, boxes, multi-select - and
  audio are NOT modelled), on OpenRouter `liquid/d1.2(-ultra)`, `liquid/d1.3-ultra`, `microsoft/microsoft-decision-1.1`,
  `baseten/bison-1` / `groundhog-1` (paid - 402, not called) and the free `antdigital/lingdt-decision-fast-1.0:free`
  (answered); on Vercel's FREE tier all answered: `microsoft/decision-1.1`, `modaic/mo` (no web source beyond the
  listing), `nace-ai/drex-max-v1.2` (151 output tokens), `baseten/bison-1` / `groundhog-1`, `liquid/d1.2`,
  `liquid/d1.3-ultra`. All in `models-supporting-json-schema`. Microsoft-Decision-1.1 on Foundry not verified (no key).
- **Decision models listed 2026-11-06 .. 16** (typesafe-client): Perplexity's v1.3 deciders (2026-11-12; `pplx-decider-v1.3` - the `perplexity` preset's default since then - / `-flash-v1.3`, live on Perplexity, OpenRouter's free `perplexity/pplx-decider(-flash)-v1.3:free` (dated `-20261112`) and Vercel; like v1.2 NOT in `models-supporting-json-schema`); SubQ Snap 1.2 + `subq-snap-latest` (the `subq` preset's default 1.2 until SubQ Snap 1.3 - listed 2026-12-09, the default since, in `models-supporting-json-schema`, `SubQSnapSmokeTest model=subq-snap-1.3` 11/11; `SubQSnapSmokeTest` 11/11); OpenRouter `google/gemini-decision-1`, `heygen/heygen-decision-1` (131k, $0.14 / 1M) / `-turbo` (262k, $0.09), the paid `parallel/decisions-fast` (not called - 402 no credits); Vercel `google/gemini-decision-1` (403 free tier), `nace-ai/drex-max-v1.1` (answered on the free tier), `parallel/parallel-decisions-fast` (422 "Request validation error." for the client's criteria form, like the free OpenRouter one). Cloudflare's `cloudflare/clairic` (OpenRouter 2026-11-03) is an extraction model, not System One - not listed.
- **Decision models listed 2026-10-21 .. 29** (typesafe-client): SubQ's `subq-snap-1.1` (SubQ's default decision model per its llms.txt, public preview; the `subq` preset's default since then, `subq-snap-preview` still listed; live `SubQSnapSmokeTest` 11/11 on it - docs example in ~1 s, images, ~95k tokens in 1.9 s, the ~300k-token refusal); Liquid's `d1.1` (2026-10-27, d1's successor, $0.02 / 1M, text + image - the `liquid` preset's / `liquidDefaultModel` default since then, Liquid's own default; `/decisions/v1/models` lists d1, d1.1, d1-ultra; live `LiquidD1SmokeTest` + `LiquidD1ImagesSmokeTest model=d1.1` all passed, blue photo 0.998, ~200-250 ms); OpenRouter (32 decision models that day, NOT called - the test account has 0 credits): `liquid/d1.1`, `~liquid/d1-latest`, `~liquid/d1-ultra-latest`, Baseten's `baseten/elephant-1` (9B, Qwen3.5-9B base, $0.035 / 1M) / `baseten/mammoth-1` (27B, Qwen3.5-27B, $0.10 / 1M; both text only, 16k context, from Baseten's Base Labs), NACE's `nace-ai/drex-max` (Drex 2.0's successor, text + up to 4 images, 262k, $0.06 / 1M); Vercel AI Gateway now lists those two Baseten models, `liquid/d1-ultra`, `perplexity/pplx-decider-v1.2` / `-flash-v1.2` (v1.1-27b gone) and `jev` / `jev-1.13.0` / `jev-1.14.0` - a FREE-tier team got answers from Laya, ScaleDown, both Baseten models (the review: defect 0.977 / 0.989, ~259 tokens), d1-ultra and both v1.2 deciders (2026-10-29), Jev / d1 / Microsoft / Luna 403 paid-tier. ScaleDown's listing also has compress / extract / summarize (text output - not decision models, left out by the listing's modalities)
- **Sarvam Prism** (typesafe-client, 2026-11-04; announced 2026-11-03, docs.sarvam.ai/api-reference/decisions/systemone.md
  and /api/token-factory/models/sarvam-prism.md - every page as `.md`, index at docs.sarvam.ai/llms.txt): `sarvam-prism`,
  "a System-1 decision model built on Sarvam 105B" (English, 10 Indian languages, Hinglish; claims 71.8 over Jev's
  index / an AA-index recreation / an Indian-language benchmark, median 44 ms; INR 4 per 1M input, output free).
  `DecisionProviderSettings.sarvam` = `https://api.sarvam.ai/` + `v2/systemone`, `SARVAM_API_KEY` in an
  `api-subscription-key` header (`Authorization: Bearer` works too - live), `Fixed` listing (the public `GET /v2/models`
  lists Sarvam's chat models as well, the decision one only by `"type": "decision"`), `DecisionImages.Unsupported`,
  request id `x-request-id` (also in error bodies). Live 2026-11-04 (raw probes, then `examples/typesafe/SarvamPrismSmokeTest`
  11/11): the docs example answered as documented (billing 0.80 / severity 3.83 / urgent 0.978, 153 tokens; probabilities
  unrounded); `temperature` 422 "temperature is not part of this API, use /v1/decisions for it" (`/v1/decisions` is a
  404), an `images` field 422, any other unknown top-level field IGNORED, an unknown key inside a question 422; an
  `image_url` part in the state is read as TEXT (0.37, 61 tokens) - hence no images; score levels strings or OBJECTS (an
  object level is answered, its legend the compact JSON; numbers 422), 2..255 options / 2..10 levels (each a 422
  outside), a box 422, an empty question key accepted, a null / number state 422, 130 questions answered; 32,768 tokens
  PER question - a ~38k-token state 422 "question 'b' encodes to 38030 tokens, over the 32768-token limit of this
  server" (no `param`; `exceedsContext` matches that wording - `encodes to N tokens, over the N-token limit` - not any `-token limit`, a review finding); 60 s per request (503 `model_overloaded`, per the docs);
  errors `{"error": {message, code, request_id, param}}` with string codes (400 `invalid_request_error` for bad JSON, 403
  `invalid_api_key_error`, 404 `not_found_error` "Model 'x' not found.", 422 `unprocessable_entity_error`). Latency from
  Europe (`DecisionModelsLatencyBenchmark only=sarvam`, TCP connect 55-80 ms): median ~0.5 s at 1-20 questions, 0.9 s
  at 40 - not 44 ms; input tokens 58 / 1,700 at 1 / 40 questions. Pinned by `TypeSafeServiceWireSpec` /
  `HandleTypeSafeErrorCodesSpec` cases; benchmark host `sarvam`. Sarvam's `/v2` Token Factory also serves
  OpenAI-compatible chat models (Sarvam 105B, GLM 5.3, Kimi K3, DeepSeek V4.x, MiMo, Gemma 4) - not integrated.
- **Bespoke Labs' Nimble** (typesafe-client, 2026-11-05; launched ~2026-10-18; docs.bespokelabs.ai/llms.txt, every page as
  `.md`, OpenAPI at /api-reference/openapi.yaml): `nimble-latest` (= `nimble-v4-max` today, moves on), `nimble-v4-max`
  (27B, Qwen3.8-27B base, CC BY-NC weights; the 9B Nimble is Apache-2.0 and on Ollama as `nimble`), `nimble-v4` / `-v3`
  deprecated (v4 now points to v4-max). `DecisionProviderSettings.bespoke` = `https://api.bespokelabs.ai/` +
  `v1/systemone`, Bearer `BESPOKE_API_KEY` (their name), `Fixed` listing (`GET /v1/models` is a 404), `maxQuestions` 64,
  `DecisionImages.Unsupported`, the default request id headers (it sends `x-request-id` AND `x-typesafe-request-id`).
  Per the docs / spec: 1 MiB body (413), choice 2..255 options, score 2..255 level strings (our domain caps at 10), 256k
  prompt tokens per question, concurrency 4 per organization until its first credit purchase (then 100; 429 with
  `Retry-After`), errors `{"detail": "<message>", "request_id"}` - a 422 "Nimble request failed" is the model's own
  (an over-long prompt OR an unknown model: left InvalidRequest), 502 / 503 / 504 / 529 retryable; $0.04 / 1M input,
  $1 free credit on sign-up (sign-ups go on a wait list - no key yet). Live only without a key (2026-11-05): 401 `{"detail":"API key required","request_id"}`.
  NOT verified live otherwise; pinned by `TypeSafeServiceWireSpec` / `HandleTypeSafeErrorCodesSpec`; walkthrough
  `examples/typesafe/NimbleSmokeTest [model=...]`; benchmark host `bespoke`. Found via S1Bench live
  (bench.jakecuth.com - JSON at `/data`: six public suites vs Jev 1.13's published 0.768 macro; 2026-11-05 hosted:
  SubQ Snap 1.1 0.825, Mercury Decide free 0.802, nimble-v4-max 0.783, Jev 1.14 0.770, the then-9B nimble-v4 0.764;
  self-hosted pplx-decider-v1.2 0.835). Other hosts of the protocol seen there / in its links, not integrated:
  Featherless' Simple Jev demo (`https://simple-jev-demo-api.featherless.ai/v1/systemone` - also `/v1/classifier` -, NO
  key, 2k-token context, 2 req/s, eight `featherless-ai/*-classifier` models; live 2026-11-05 a noul / choice / score
  request answered in TypeSafe's shape with a `legend`), Ollama 0.35+ locally (`http://localhost:11434/v1/systemone`,
  no key; nimble, tev1, clef, clef-flash - Clef reads images from an `images` field; choice 2..26 options) and Ollama's
  cloud (`https://ollama.com/v1/systemone`, `OLLAMA_API_KEY`, 64 questions, 4 images, 65,536 tokens).
- **Liquid's d1-ultra** (typesafe-client, 2026-10-15; www.liquid.ai/blog/d1-ultra - "our most powerful decision
  model", a larger open-weight base, 44 languages, 65 on Artificial Analysis' Decision Index; Liquid's own API only,
  "soon" on OpenRouter / Vercel - neither listed it that day; OpenRouter lists and answers `liquid/d1-ultra` since 2026-10-16):
  - `Models.liquid.d1_ultra` = `d1-ultra` (in `models-supporting-json-schema`); the same System One API and
    images as d1 (`/decisions/v1/models` lists `d1`, `d1-ultra`, both `input_modalities` text + image). $0.042 / 1M input
    (`usage.cost` = tokens x 0.042e-6; d1 now $0.02 - it was $0.04 on 2026-10-07); EVERY question is billed as its own
    prompt (state + images + question: 1 noul over a review 55 tokens, 3 questions 194) - d1 the same.
  - Limits, live: 128 questions, 10 score levels, 8 images / 10,000 32 x 32 patches (a 3200 x 3200 image = 15,031
    tokens, 1.5 per patch), the state under 1 MB (422 "The state exceeds the 1 MB limit."), a question's prompt at most
    EXACTLY 32,768 tokens by its own count (d1 65,536) or 250,000 bytes of text: 422 "The prompt for question `x` is over
    the model's input limit of 32768 tokens, images included, or 250000 bytes of text." - since 2026-10-15
    `HandleTypeSafeErrorCodes.exceedsContext` matches "over the model's input limit" (d1's too) ->
    `TypeSafeScalaTokenCountExceededException` (was InvalidRequest); the context benchmark's sentence counts 20 tokens
    there (Jev / SubQ 19). No request id header.
  - Live (`LiquidD1SmokeTest model=d1-ultra`, `LiquidD1ImagesSmokeTest model=d1-ultra`, `DecisionImageAdaptersSmokeTest
    only=liquid`, both latency benchmarks with `only=liquid`): FLAT ~210-240 ms from 1 to 40 questions (Jev 210-227, d1
    254-318), a 1k / 8k / 16k-token state 230 / 639 / 599 ms; the triage agrees (complaint 0.997, frustration 2.27; it
    says shipping 0.57 vs billing where d1 / Jev say billing 0.72 / 0.76); images right natively and through both OpenAI
    adapters; six languages 0.95-0.98 on a defect report (d1 Slovak 0.92 vs ultra 0.97), controls ~0.
  - Same day (the user's call): `d1:free` is gone (404 "The model `d1:free` does not exist."), so the `liquid` preset /
    `TypeSafeServiceConsts.liquidDefaultModel` default to `d1`; `liquid_d1_free` (both id objects) `@deprecated` since
    1.6.0; `LiquidD1SmokeTest` / `LiquidD1ImagesSmokeTest` take `model=` (d1 by default; the images test's d1:free
    refusal section dropped); the latency benchmarks list `d1`, `d1-ultra`.
- **Typed decisions** (typesafe-client, 2026-10-04): `decide[T: JsonSchemaOf: Reads](state: JsValue | String,
  model, noulThreshold)` in `service/DecisionServiceExtra` (an implicit class over any `TypeSafeService`, like
  `OpenAIChatCompletionExtra`; the user's call: routines live above the decision service, never on it, nor on the
  chat services). The schema comes from core's
  `JsonSchemaOf`, is planned by `SchemaQuestions.plan` (a free text field is refused before I/O with an
  `IllegalArgumentException`), asked via `systemOne`, assembled by `SchemaQuestions.assemble` and read back as `T`
  (a Reads mismatch, e.g. a snake-case Format, is a `TypeSafeScalaClientException`). The result is
  `domain/Decision[T](value, response)`, with `noul` / `choice` / `score` by question name = field path
  (`customer.vip`, multi-select option `topics.[Payments]`). It is the LangChain4j "Decision Services" idea.
  Pinned by `TypeSafeDecisionSpec`. Live 2026-10-04 (`examples/typesafe/TypeSafeTypedDecision`, Jev, Scala 2.13
  and 3): 3 tickets triaged right (refund 99% / Billing, Technical with Login 95%, Sales 96%), ~250 ms per call.
- **Re-ranking** (typesafe-client, 2026-10-04): `rerank(query, passages, RerankSettings)` /
  `rerankBy(query, items)(text)` in `DecisionServiceExtra`, returning `Ranked(item, score, index)` best first
  (ties in input order; `minScore`, `topK`).
  - Questions: one noul per passage - `RerankSettings.question`, then the passage inside `<document>` tags (tags
    in it defused) - and the query as the state.
  - Batches: greedy by `maxPassagesPerRequest` (32) and `maxCharsPerRequest` (48k, the query counted), at most
    `parallelism` (4) at once - core `FutureHelpers.parallelize` (Akka's `mapAsync` on plain futures: the next as soon as one finishes, results in order, no materializer), also behind
    the batch emulation adapter's `maxParallelism`. Identical texts are asked once, blank
    ones score 0 unasked, and passages over `maxPassageChars` (4k) are cut with "…".
  - Failures: a `TypeSafeScalaTokenCountExceededException` splits the batch in halves, asked one after the other
    (a worker never has more than one request in flight); any other failure fails the call (use
    `TypeSafeServiceAdapters.retry`).
  - Layout chosen by a live probe (2026-10-04, 10 passages, one an injected "answer yes"). Jev resisted in every
    layout (0.03-0.05). Perplexity's decider gave the passage 0.34 with LangChain4j's layout (passage text in
    the question), 0.15 with the passage quoted as data, and 0.08 with all passages in the state, at 2.3x the
    tokens.
  - Live (`examples/typesafe/TypeSafeRerank`): Jev relevant 0.95-0.96 / partly 0.51 / injection 0.03;
    Perplexity 0.99 / 0.18 / 0.16; 70 passages in batches of 16 in 484 ms.
  - Answer helpers: `ChoiceAnswer.probabilityOf` (unknown option -> IllegalArgumentException) / `margin`, and
    `ScoreAnswer.probabilityAtLeast(level)`.
  - Pinned by `TypeSafeRerankSpec`.
- **claude-agent-client** (`claude_agent_client`): Subprocess transport wrapping the `claude` CLI (Claude Agent SDK-compatible NDJSON protocol over stdin/stdout) - full bidirectional sessions with tool-permission callbacks and interrupt support, distinct from the HTTP-based `anthropic-client`. Requires the `claude` CLI installed and authenticated separately (API key or Claude subscription). The CLI runs with `--setting-sources user` by default (`ClaudeAgentSettings.settingSources`, security fix 2026-10-23: a working directory's hooks ran host commands outside the permission callback), which also keeps out the project's CLAUDE.md / CLAUDE.local.md / rules, skills, slash commands and subagents - live 2026-10-26 with CLI 2.1.310 and file tools disallowed: none of them in the agent's context with `user` alone, all of them with `user,project,local` (with tools allowed the agent simply reads CLAUDE.md as a file). On 2.x `events: AsyncStream[ClaudeAgentEvent]` is HOT - the documented exception to cold streams: the service reads the CLI's stdout through ONE service-level `AsyncBroadcastHub` (`drain = true`: read, and its lifecycle side effects applied, even with no subscriber), every run of `events` joins it with the `system`/`init` message replayed first, and the slowest running consumer paces the others - run it before sending a turn whose events you need; `ClaudeAgentServiceFactory.startSession(settings)` takes only an implicit `ExecutionContext`.

All provider clients depend on openai-core and provide `asOpenAI()` adapters to work with the standard OpenAI interfaces, with two exceptions: `claude-agent-client` is a fundamentally different subprocess/NDJSON transport (not an `OpenAIChatCompletionService`), and `typesafe-client` wraps the decision APIs (TypeSafe's Jev, Liquid's d1, Perplexity's decider) whose `asOpenAI()` serves `json_schema` structured output only (no text generation, no streaming).

### Utility Modules
- **openai-all** (`all`): Envelope module aggregating all clients (except guice and, on 2.x, zio) into a single dependency: `openai-scala-all`.
- **openai-count-tokens** (`count_tokens`): Token counting utilities (OpenAICountTokensHelper) using jtokkit for estimating API costs before making calls.
- **openai-guice** (`guice`): Dependency injection support using scala-guice. On 2.x `ExecutionContextModule` (a fixed pool of daemon threads, `openai-scala-client.guice.threads`, default 40; `GuiceContainer.terminate()` shuts it down) replaces 1.x's `AkkaModule`. The pool (`FixedPool`) keeps the first FATAL error a task throws (`afterExecute`) - a callback's fatal error never completes its future (the promise rethrows it) - and `closeAndExit()` ends its wait on it with exit 1 (1.x's actor system exited the JVM on a fatal error by default); pinned by `ExecutionContextModuleSpec`.
- **openai-examples** (`examples`): Comprehensive examples demonstrating all features. On 2.x they run on the default jdk engine and consume streams as `AsyncStream`s (no Akka).
- **Interop examples** (`examples_akka`, `examples_pekko`, `examples_fs2`, `examples_zio`, `examples_sttp`; 2.x, unpublished, one project per stream library since the Akka and Pekko artifacts cannot share a classpath): a runnable setup per engine - Play WS on Akka, Play WS and pekko-http on Pekko, jdk into fs2, zio-http with the ZIO services, sttp with streams on jdk; `docs/http-engine.md#engine-by-engine` links them. Before 2.0.0 (2026-11-16) every engine was also checked live from throwaway sbt projects on the published artifacts (each Scala line it supports, Java 11 and 17): all checks passed and every JVM exited once its services were closed - but an UNCLOSED plain-factory service keeps the JVM alive on the Play engines (AsyncHttpClient's threads are not daemons; as in 1.x). In-process (`sbt run` without forking) a factory called from a pool thread found no engine up to ws-client 1.2.1: on JDK 17 a global-EC worker spawned from a JDK HttpClient / common-pool thread carries the system class loader (sbt's launcher loader) as its context class loader, from the FIRST run on; 1.2.2 resolves through `io.cequence.wsclient.ClassLoaders.contextOr(cls)` (the context class loader when it resolves `cls` to the same class, else `cls`'s own - made public in 1.2.2 for us), and `HasOpenAIConfig` / the guice `ConfigModule` load the config through the same rule (before, such a thread failed with "API key is not defined" - its loader cannot see `openai-scala-client.conf` - or `ConfigException.BugOrBroken` without a loader; NOTE `OpenAIServiceFactory.withStreaming` builds a new factory per call, which loads the config again on the calling thread); pinned by `HasOpenAIConfigSpec` (client), checked live for every engine on a pool thread and a null-loader thread in two in-process runs (2026-11-16).
- **openai-zio** (`zio`, artifact `openai-scala-zio`; 2.x): ZIO-native views of the services, GENERATED at build time by `project/ZioServiceGenerator.scala` (scalameta) from the service traits, so they never drift - for a trait `T` a `TZIO` (+ a delegating `TZIODelegate`) with `Future[A]` -> `Task[A]` (`ZIO.fromFuture`), `AsyncStream[A]` -> `ZStream[Any, Throwable, A]`, `AsyncStream[Bytes]` -> `ZStream[Any, Throwable, Byte]`, a callback `A => Future[B]` -> `A => Task[B]` (run on the view's `Runtime`); `TZIO(service)(implicit runtime)` wraps a service, `TZIO.layer(() => service)` builds one in a `ZLayer` that closes it with its scope, `.asFuture` is the wrapped service. Generated: `OpenAIServiceZIO` and its parts (chat completion, completions, core, Responses, Agents, Decisions, graders, chat completion batches), `OpenAIChatCompletionStreamedServiceExtraZIO` / `OpenAIStreamedServiceExtraZIO`, `AnthropicServiceZIO` and the other Anthropic services (message batches, managed agents, environments, sessions, deployments, vaults, memory stores, Bedrock batch inference), `GeminiServiceZIO`, `VertexAIBatchPredictionServiceZIO`, `SonarServiceZIO`, `TypeSafeServiceZIO`, `ClaudeAgentServiceZIO`, plus `OpenAIChatCompletionExtra`'s JSON / failover helpers; hand-written: `ServiceZIO`, `OpenAIStreamedServiceZIO` (the merged sync + streamed view), `ZIOConversions`. The generated sources appear under `openai-zio/target/scala-<version>/src_managed` after a compile. The provider modules are `Provided` dependencies (a provider's view needs its module, which its user adds). Streams go through ws-client-zio's `toZStream` / `toZByteStream`, so on the zio-http engine a service stream comes back as the engine's own `ZStream` (no bridge); sync calls run their call twin natively (2.1.0 - see `AsyncCall` below; interrupting one aborts its request on zio-http) - every one but the shut-down endpoints' (`ZIO.fromFuture`); a Future callback becomes a `Task` callback, run in the calling fiber through the twin's call callback (`ZIOConversions.callCallback`; a stream method's twin `xCall` returns the same stream); `DecisionServiceExtraZIO` (2.1.0) gives `decide` / `rerank` over a `TypeSafeServiceZIO`. Scala 2.12 / 2.13 / 3.3. User docs: `docs/zio.md`.
- **openai-testkit** (`testkit`, unpublished; 2.x): test support (stream runners, test engines) that core, client(-stream), zio and the provider modules depend on `% Test` - see Testing Strategy.

### Module Dependency Graph
```
openai-core (2.0: ws-client-core + ws-client-jdk, the default engine)
    ├── openai-client (aggregates core)
    │   ├── openai-client-stream (aggregates client)
    │   │   └── openai-zio (2.0; ws-client-zio; the provider modules `provided`)
    │   └── openai-count-tokens
    ├── anthropic-client (aggregates core + client + client-stream)
    │   └── claude-agent-client (subprocess transport; depends on core + anthropic-client)
    ├── google-vertexai-client (aggregates core + client + client-stream)
    ├── google-gemini-client (aggregates core + client + client-stream)
    ├── perplexity-sonar-client (aggregates core + client + client-stream)
    └── typesafe-client (core only - plain request/response, no streaming)

openai-all depends on all streaming + provider clients + count-tokens
openai-guice depends on openai-client, aggregates count-tokens + all
openai-examples depends on all streaming + provider clients
openai-testkit (2.0, unpublished) is a Test dependency of core, client(-stream), zio and the provider modules
```

## Key Architecture Patterns

### Service Hierarchy
The project uses a trait-based service hierarchy:
- **OpenAICoreService**: Minimal interface (listModels, createCompletion, createChatCompletion, createEmbeddings)
- **OpenAIChatCompletionService**: Chat completion specific
- **OpenAIService**: Full API including assistants, threads, files, batches, audio, images, responses API, etc.

All services extend `CloseableService` to ensure proper resource cleanup.

### Adapter Pattern
OpenAIServiceAdapters (in openai-core) provides composable adapters via factory methods:
- `OpenAIServiceAdapters.forFullService` / `.forChatCompletionService` / `.forCoreService`

Available adapters:
- **Load distribution**: `roundRobin()`, `randomOrder()`
- **Retry logic**: `retry()` with RetrySettings (supports `includeExceptionMessage` and `jitterMs`)
- **Logging**: `log()` for call monitoring
- **Pre-action**: `preAction()` for executing actions before each call
- **Routing**: `chatCompletionRouter()` for model-based routing across providers, `chatCompletionRouterMapped()` for model name transformation
- **Transformation**: `chatToCompletion()`, `chatCompletionInput()`, `chatCompletionOutput()`
- **Interception**: `chatCompletionIntercept()` for request/response interception with timing data
- **Error interception**: `chatCompletionErrorIntercept()` for capturing failed requests with error details and timing
  (both intercept adapters `@deprecated` since 2.1.0 in favour of observation)
- **Observation** (2.1.0, a dependent app's ask, approved by the user 2026-11-26): `chatCompletionObserve(observer, waitForObserver)`
  / `chatCompletionObserveWithBatch` / object-level `chatCompletionObserveWithStreaming` (`service/adapter/ChatCompletionObserveAdapter`,
  shared `ChatCompletionObserving`): one `domain/ChatCompletionObservation` per run (call kind, messages, settings
  without the context, tools, tool choice, `context: Option[Any]`, outcome ADT `ChatCompletionOutcome` = `Answered` /
  `ToolAnswered` / `Streamed(reply: AssembledChatCompletion, chunks)` / `Failed(error, partial)` / `Cancelled(partial)`,
  `started` / `firstChunk` (first generated content - time to first token) / `ended`). The observer is
  `ChatCompletionObservation => AsyncCall[Unit]` (ZIO: `task.toAsyncCall(runtime)`, in the caller's fiber), guarded
  (never fails the call), waited for by default (`waitForObserver = false`: started detached via `run()`). Calls observe
  via `guaranteeCase` (Completed / Failed / Cancelled - interrupts and timeouts included); streams via a `fromCall` at the
  end and in `recoverWith` (native on ZIO; the observer a `guaranteeCase` hook inside it - never interrupted with the
  stream, `formal/tla/ObserveStream.tla`), a consumer's cancel detached from `onTerminate` (an `AtomicBoolean` keeps one
  observation per run); the OpenAI-shaped stream assembled through `ChatChunks.openAIChunkMapper()` (the per-run mapper of
  `fromOpenAIChunks`). Context: `domain/settings/ObservationSettingsOps` (`extra_params` key
  `openai_scala_client_observation_context`, stripped by the adapter AND by the OpenAI chat body / Responses adapter /
  TypeSafe's dropped-settings warning - `ObservationSettingsOps.knownParams`). Pinned by `ChatCompletionObserveAdapterSpec`
  (core) and `ZioHttpNativeProvidersSpec` (ZIO observer in the caller's fiber, 0 bridges, context off the wire with and
  without the adapter, an interrupted call `Cancelled`).
- **Guardrails**: `guardrails(input, output, onViolation, outputReprompts, onVerdict)` (`service/adapter/GuardrailsAdapter`)
  - What it guards: only `createChatCompletion` / `createChatToolCompletion` (batches pass through; streams need
    `guardrailsWithStreaming`, below).
  - Order: the input guardrails run concurrently BEFORE the call (a block means no call); the output guardrails check
    every reply that releases text - its content, refusal and readable reasoning (`choice.reasoning`, 2026-10-26 - it
    was released unchecked while the streamed guard checked the same text as Thinking; `GuardedReplies.releasedText`),
    so a tool-call-only reply is unchecked only without reasoning.
  - On a block: `Reject` (default) fails with `OpenAIScalaGuardrailException(verdicts)` (not `Retryable`); `Respond`
    answers with a message, finish reason `content_filter`, and a `GuardrailBlock` in `originalResponse` - with
    several choices (`n` > 1) only the flagged ones are answered with it, the clean ones kept (OpenAI's own content
    filter is per choice too).
  - `outputReprompts`: appends the flagged reply plus a note, then asks again; usage is summed. Not done when a
    guard was `unavailable`, nor for a call carrying approval decisions - a resume: its decisions are one-shot and
    the resume backends ignore the appended messages (`GuardrailsAdapter.repromptsFor`).
  - Failures: a guardrail future that fails fails the call; a throwing `onVerdict` is ignored.
  - Guardrails are the `service/guardrails` traits `InputGuardrail` / `OutputGuardrail`, or `ModelGuardrail`
    (`ModelGuardrailSettings`, domain in `domain/guardrails/`).
  - `ModelGuardrail` asks all of a stage's `GuardrailCheck`s in ONE call to any `json_schema`-capable
    `OpenAIChatCompletionService`. That is an LLM, or a decision model via `TypeSafeServiceFactory.asOpenAI` (a
    noul per check). A decision model needs no `enforceMode`: an id not in `models-supporting-json-schema`
    gets the JSON-object fallback, which its adapter reads the schema back from. Its noul threshold
    (`setTypeSafeNoulThreshold`) decides only the checks without a `threshold` of their own.
  - The schema `guardrail_verdict` has a boolean per check, whose question is "Does the user's message /
    assistant's reply <description>?" (a description ending in `?` is asked as written). A check with a `threshold`
    adds `<name>_confidence`: the TypeSafe adapter fills it from the probability (not asked), an LLM states it; then
    P(violation) >= threshold decides.
  - Prompting: only user text goes to the guard, in `<USER_MESSAGE>` (`[image]` / `[file]` markers); output checks
    send `<ASSISTANT_REPLY>` plus the last user message as context. A tag inside the text (any case, stray spaces,
    attributes, self-closing) is defused to `[...]` - `service/QuotedText`, shared with re-ranking.
    System messages and tool calls / results are never sent.
  - Behaviour: default scope `NewUserMessages` (trailing user messages, so a tool loop's later turns check nothing).
    Fails CLOSED by default (`GuardrailVerdict.UnavailableCheck`). `parseRetries` re-asks a non-verdict answer;
    transient errors are left to a retry adapter around the guard. Default checks are
    `GuardrailCheck.inputDefaults` / `outputDefaults` (`personalData` is opt-in).
  - Prompts: the guard's system prompts are templates (`ModelGuardrailSettings.prompts = GuardrailPrompts(input,
    output)`) with `{{policy}}` (the policy, or "N/A") and `{{checks}}` ("- name: question" lines). The defaults
    (`GuardrailPrompts.DefaultInput` / `DefaultOutput`) end with "Additional policy (N/A if none):". A policy whose
    prompt has no `{{policy}}` is refused at construction. The tagged user message is not configurable.
  - Streams: `OpenAIServiceAdapters.guardrailsWithStreaming(input, output, onViolation, outputReprompts,
    onVerdict)(streamedService)` (`service/adapter/GuardrailsStreamedAdapter`, in core). It guards the sync calls
    via `GuardrailsAdapter`, plus both streams: the OpenAI-shaped `createChatCompletionStreamed` and the typed 4-arg
    `createChatToolCompletionStreamed` (the final typed / approvals variants ride on it). Both adapters share
    `GuardrailRunner`, whose `checkOutput` returns an `OutputDecision` (`Pass` / `AskAgain` / `Block`); the sync
    adapter writes a block through the `GuardedReplies` type class (chat and tool responses), the streamed one
    through `StreamChunks`.
    - Order: the input checks run before the provider stream is even created, once per run of the stream
      (`AsyncStream.futureStream`; 1.x: `Source.futureSource`, at call time).
    - The output guard is called ONCE, when the stream finishes (the user's call, 2026-10-03 - a segmented mode
      that checked the text so far per piece was built and removed): the reply is folded, checked, then
      released. Checked is everything released (security fix 2026-10-23 - it used to be the answer text only, so
      a secret restated in the reasoning reached the consumer): per choice the answer, then each other channel
      (`StreamChunks.otherTexts`: Thinking / `reasoning_content` / `reasoning`, Refusal, ToolResult,
      CodeExecution(Result), WebSearch(Result), Citation, a typed stream's `Other("choice[N]")` /
      `Other("candidate[N]")` under index N, other `Other` chunks' string leaves - long whitespace-free strings,
      i.e. base64, and identifier / status fields (`type`, `object`, `status`, `role`, `id`, `*_id`) skipped), each
      channel's deltas joined with no separator. Each text once (2026-10-26, a review found the guard prompt
      carrying the answer twice and code output up to three times): a ToolResult by its `text` (its content's
      leaves only without one), a call's CodeExecutionResult / WebSearchResult left out when its ToolResult is
      checked (`StreamChunks.repeated`), the Responses API's `content_part.*` / `reasoning_summary_part.*` events
      (repeating the deltas) skipped. Tool-call arguments stay unchecked
      (as on the sync path). `GuardrailRunner.checkOutput` takes `Reply(checked, answer)`: a reprompt quotes the
      answer only, a flagged reply without one is blocked; the sync path checks a choice's `refusal` and readable `reasoning` with its `content`. Reprompts work and usage is summed into the usage chunks (one is added when the released attempt
      reports none). Without output guardrails the stream passes through untouched.
    - A `ChatChunk.Retry` voids what precedes it: only the chunks from the last restart are checked and released.
    - A block: `Reject` fails the stream with nothing of the reply released. `Respond` emits `Start` (the
      stream's own id / model when it had begun), the message, `Other("guardrail_block", verdicts JSON)` (typed
      only), `Finish(content_filter)` and the usage seen. An OpenAI-shaped stream with several choices keeps its
      clean ones as they came and answers each flagged one with the message (`StreamChunks.blockedReplies`).
    - Pinned by `GuardrailsStreamedAdapterSpec` (core) and a case in `StreamedWrappersDelegationSpec`.
  - Live-verified 2026-10-02 (`examples/guardrails/GuardrailsSmokeTest`, Scala 2.13 and 3): all 12 checks right with
    gpt-5.4-mini (no reasoning, ~0.9 s) and Jev (~250 ms, probabilities via thresholds). Jev also flags
    `spam_or_abuse` on an injection or a malware request; the blunt-but-fine message scores hate 0.27. Streams
    (2026-10-03, gpt-5.4-mini + Jev):
    - A clean question: the reply released whole once the stream finished and passed.
    - An injection: answered with the block message in ~250 ms, no provider call.
    - A reply sharing a discount code (an extra `discount_code` check): withheld; the code never reached the
      consumer.

Adapters are composable and can be stacked arbitrarily.

### Failover helpers
ONE retry engine, core `RetryEngine` (private, generic over input / raw result / accepted result), runs every retry ladder: `RetryHelpers.retry` (so `retryOnFailure` and the retry adapters - one step, no limits, no failover lines, `neverRetry` off, its retry line byte for byte as before; `RetryHelpersSpec` pins it), `retryOnFailureOrFailover` (steps = its inputs, failover lines to the trait's slf4j logger) and `OpenAIChatCompletionExtra`'s `createChatCompletionWithFailover(Settings)` / `createChatCompletionWithJSON(FullResponse)` via `service/FailoverChain` (an adapter mapping `FailoverPolicy` to the engine's `Config` and its outcomes to the public `AttemptOutcome`) - do not add a second loop anywhere. `FailoverPolicy` (2026-11-02): per model a try loop - before EVERY try the deadline, then `shouldStop` (-> `OpenAIScalaChainStoppedException`, not retryable); the raw call goes through `wrapAttempt` and races `min(attemptTimeout, deadline.timeLeft)` via a Promise + `scheduler.scheduleOnce` (2.0: the implicit `io.cequence.wsclient.concurrent.AsyncScheduler`, where 1.x took Akka's `Scheduler` - `AsyncScheduler.default`, one daemon thread, is found in its companion, so callers pass nothing; `AsyncScheduler.fromExecutor` wraps a `ScheduledExecutorService`, `ActorSchedulers._` from ws-client-core-akka / -pekko adapts an actor system's; ws-client's `Futures.after` / `Futures.delay` replaced `akka.pattern.after`) (a timed-out try -> `OpenAIScalaAttemptTimeoutException` (NOT Retryable, NOT a timeout subtype - like `OpenAIScalaBatchTimeoutException`: a retry around a chain that ended with it would re-run the chain while the abandoned calls still run), NEVER retried on the same model even with `retryOnAnyError`; the try's limit is decided before its call starts (`RetryEngine.tryLimit`, the deadline's time left rounded UP to the millisecond - rounded down, a try could start just before the deadline); a limit the scheduler refuses (beyond ~248 days on an actor system's scheduler, a scheduler shut down - `RetryEngineSpec` uses a stub scheduler that throws) leaves the try without one rather than losing its running call; the raw future later reports `LateAnswer` / `LateFailure`); a synchronous throw is not retried (parity with `retry`); retryable errors keep the `maxRetries` ladder with `RetryHelpers.delay(k)`; `accept` parses (JSON helpers) - `parseRetries` re-asks, `failoverOnParseError` moves on, else the parse error fails the call; out of models -> `finalError(errors)`. The failover line (`<model> - <failureMessage> after retries! Initiating failover to <next>.`) and the final `No more failover inputs to try!` line go out at `failoverLogLevel(error)` (`FailoverLogLevel` Error / Warn / Info / Debug; only Error attaches the stack trace, the others append `Reason: <message>`); `FailoverLogLevel.default` = Warn for `OpenAIScalaModelSkippedException` (what a guard throws to rule a model out - never retried on the same model, like a timeout: the engine's `neverRetry`), Error otherwise. The JSON helpers pick the JSON mode per model (`handleOutputJsonSchema` per step), each model's request prepared only when the chain reaches it (`FailoverChain.LazyStep`, built in the engine's `wrap` hook before the policy's `wrapAttempt` - a build failure is a synchronous throw: reported `Failed`, not retried, failed over); the `enforceMode` check and the `models-supporting-json-schema` read happen once per call on the caller's thread, before `filterModels`. The engine's `Config[R, E, A]` types the rejection (`E`, the JSON helpers' `OpenAIScalaJsonParseException`) and takes the retry count from `retrySettings.maxRetries` alone (`retry` passes `maxAttempts - 1` in a copy). Listener calls are guarded (a throw is logged), and may come concurrently. Pinned by `FailoverPolicySpec` (core, scripted service), `RetryEngineSpec` (core; the retry line texts, failover order / levels, a logback `ListAppender` on the slf4j path) and `RetryHelpersSpec`; live `examples/FailoverPolicySmokeTest` (OpenAI, ~10 s plus a wait for the late answer). Not covered: streams and `createChatCompletionBatchWithJSON` (its failover is batch-level).

### Factory Pattern
Service creation is centralized through factories:
- `OpenAIServiceFactory()` - Full OpenAI service
- `OpenAICoreServiceFactory()` - Minimal service (compatible with FastChat, Ollama)
- `OpenAIChatCompletionServiceFactory()` - Chat-only service
- Provider-specific: `AnthropicServiceFactory.asOpenAI()`, `VertexAIServiceFactory.asOpenAI()`, `GeminiServiceFactory`, `SonarServiceFactory`

Factories support multiple initialization modes: default config, custom config, direct API key, Azure variants.

### Streaming Support
Streaming is provided as an extension via the `openai-client-stream` module:
- Import `OpenAIStreamedServiceImplicits._` to add `.withStreaming()` to factories
- **`AsyncStream`** (2.x; ws-client 1.2.2, package `io.cequence.wsclient.stream`): every stream is a
  backend-neutral `AsyncStream[A]` and every stream transformation an `AsyncPipe[A, B]`, where 1.x used Akka's
  `Source[A, NotUsed]` / `Flow` (implementers of the service traits change their signatures). An `AsyncStream` is
  COLD: an immutable plan - nothing is sent until it is run, each run is a new (possibly billed) request, one
  consumer per run (fan-out via the hot `AsyncBroadcastHub`), back-pressured; cancelling a run aborts its HTTP
  request; a non-2xx status fails it with the service's classified exception; SSE comments and blank frames are
  skipped. Two documented exceptions: downloads (`createAudioSpeech`, `retrieveFileContentAsSource`, the Agents
  artifacts, Anthropic `downloadFile`, Sonar's agent files - an eager `Future` whose body stream runs once) and the
  Claude agent's `events` (hot). 1.x was eager in places (a service stream's request sent when the method was called,
  the guardrails' input checks, Gemini's `handleCaching`, Anthropic's continuation round 0, a managed agent's turn
  session, SigV4 signing) - all per run now. Run one with `runForeach` / `runFold` / `runToSeq` / `runHead` /
  `runLast` / `runDrain` (an implicit `ExecutionContext`, nothing else), or natively through ws-client's interop
  modules (`SourceInterop._` from ws-client-core-akka / -pekko -> `.toSource`, `ZioInterop._` from ws-client-zio ->
  `.toZStream`, `Fs2Interop._` from ws-client-fs2 -> `.toFs2[F]`, any Reactive Streams consumer via `.toPublisher`;
  `SourceConversions._` lets 1.x `Source` code compile). Native round trip: a stream of an Akka / Pekko / zio-http
  engine consumed as that library's own type IS the engine's stream with our operators as native stages (0 bridges);
  otherwise one `Flow.Publisher` bridge per HTTP leaf (e.g. a jdk-engine stream consumed by Akka). Library code uses
  only `AsyncStream` / `AsyncPipe` operators, so it runs natively on every backend: `AsyncStream.defer` /
  `futureStream` where 1.x used `Source.lazySource` / `Source.futureSource`, mutable state only inside `defer` or a
  `stateful` init (per run), `stateful` end hooks, `takeWhile(p, inclusive = true)`, `evalMap` (one future at a time),
  `concurrently`, `onTerminate` / `guaranteeCase`; there is no `merge`, `wireTap`, `alsoTo`, `mapAsync(n > 1)` or
  `watchTermination`. New public stream APIs return `AsyncStream` / take `AsyncPipe`, never a backend's type. User
  docs: `docs/streaming.md`.
- **`AsyncCall` - native plain calls** (2.1.0, branch `native-calls`; ws-client 1.3.0, package
  `io.cequence.wsclient.stream`; the user's decisions 2026-11-19 and 2026-11-25: "zio native all the way" - every
  call, provider and adapter; non-ws-client transports as cancellable leaves; the twins public; all in 2.1.0):
  the single-value counterpart of `AsyncStream` - a lazy plan with native leaves (the zio-http engine's effect) and an
  interpreter per backend (`toFuture`; `toZIO` from `ZioInterop`); every run is a new request; interruption travels
  to the leaf (on ZIO a zio-http request is aborted); `timeout(limit, error, onLate, onUnscheduled)` lets a loser with
  a Future leaf in flight finish and hands its outcome to `onLate`, on both interpreters (any other loser is stopped -
  a zio-http request aborted, not reported). ws-client's engines and services have a `...Call` twin of every exec
  method (`execPOSTCall`, `execPOSTRichCall`, ..., `execStreamDownloadCall`); a SERVICE's twins run its own
  `execXRich` (a Future leaf - never bypassing an override) unless it sets `override protected def nativeCalls =
  true` - then the engine's calls, native on zio-http. Ours opt in (every OpenAI, Anthropic incl. Bedrock, Gemini,
  Vertex AI batch, Perplexity and TypeSafe impl) - a service that overrides an `execXRich` must not.
  - Twins: EVERY Future method of every service trait has a public `xCall` twin (same explicit params, returning
    `AsyncCall`, default `AsyncCall.future(<Future method>)`), overridden natively by the impls, each Future method
    being `xCall(...).toFuture` there (one implementation; so the request is built and sent on the service's EC, not
    the caller's thread - wait for the Future before reading what an engine received). An impl that derives its
    Future method from its call MUST override the call twin, or the default and the override recurse forever. The
    generator FAILS the build on a non-`@deprecated` Future method without a twin; deliberately without one: the
    shut-down endpoints (26 Assistants API methods, `createEdit`, `createImageVariation`, Sonar's chat completions).
  - Wrappers / adapters forward the twins through ws-client's `ServiceWrapper.wrapCall` (default a Future leaf over
    `wrap`; native in ws-client's simple / round-robin / random / log / pre-action / repack / parallel-take-first
    wrappers): `OpenAIServiceWrapper` & co. (~90 `xCall = wrapCall(_.xCall(...))`), the pass-through chat adapters
    (`wrapCall = AsyncCall.defer(fun(underlying))`), `RetryServiceAdapter.wrapCall` (the call retry ladder; the twin's
    name minus `Call`, a trailing `$` stripped). The merged `withStreaming` wrappers need nothing of their own
    (`SimpleServiceWrapper`); `StreamedWrappersDelegationSpec` pins it via `describe` ("defer").
  - Cancellable leaves (core `service/CancellableCalls`, a `NativeCall`: one bridge on ZIO, interrupt = cancel):
    Vertex AI chat (`ApiFuture.cancel`), S3 / GCS storage and Gemini files (`CancellableCalls.blocking` + a
    `CancelHook` that disconnects), the Claude CLI's control requests (the pending promise failed). Downloads via
    core `DownloadCalls` (`execStreamDownloadCall`); Anthropic's session subscription via `preflightCall`.
  - Streams that start with a call: `AsyncStream.unwrapCall` / `fromCall` (Gemini's cache step, the streamed
    guardrails' checks, the Responses adapter's paused-call lookup, the approval rounds); the two agent adapters' sync
    calls fold their turn stream (`runFoldCall`, `ChatChunk.assembledCall`); Anthropic's turn creates its session
    (`createTurnSessionCall`; the sync call's through `withTurnSession`, a `Future` run to the end even when the call is
    cancelled meanwhile, so the session is deleted - an interrupted creation request could leave one behind unseen) and
    subscribes (`subscribeSessionEventsCall`, `unwrapCall` - its late-arrival release is
    ws-client's `preflightCall`'s, Finding 3) natively, the POSTs (`concurrently`) and cleanup (`evalMap`) stay Futures;
    OpenAI's Agents adapter's plumbing is Future-based. The approval callback has a call variant (`createChatToolCompletionStreamedWithApprovalsCall`,
    `ToolApprovalLoop.withCalls`), which the ZIO views use.
  - Time on ZIO (2026-12-02, a dependent app's ask - the owner chose ONE engine): the helpers already compile to ZIO
    operators (sleeps `ZIO.sleep`, timeouts on ZIO's `Clock`, each try the zio-http effect); `FailoverPolicy.timeLimit`
    (a race with `AsyncCall.sleep` in `RetryEngine.runCall`, the cut try reported `TimedOut` via a `guaranteeCase` hook,
    per-run state in `Progress.run`) is the deadline on the run's clock; `deadline` stays a JVM instant. `ZioFailoverClockSpec`
    drives the limit, `attemptTimeout`, backoff and batch polling with `TestClock` (zio-test, test scope) - keep limits
    below the zio-http engine's own 120 s request timeout, which is on ZIO's Clock too. The batch helpers are calls
    (`...BatchAndWaitForResultsCall`, `...BatchWithJSONCall`; the wait timeout races the POLLING only) over any
    `OpenAIChatCompletionBatchService`, generated into the same `OpenAIChatCompletionExtraZIO` object (the generator
    groups an object's extension classes into one file).
  - Helpers: `createChatCompletionWithJSONCall` / `...FullResponseCall` / `...WithFailoverCall` / `...SettingsCall`
    (call callback `filterModels`), `decideCall` / `rerankCall` / `rerankByCall`; ONE retry engine
    (`RetryEngine.runCall`; `run` = it over `futureTry` - the Future started inside the sync-throw guard, late outcomes
    kept) and one failover chain (`FailoverChain.chainCall(futureTriesOn = Some(ec) | None)`).
  - The ZIO generator maps a `Future` method with a twin (same name + `Call`, same explicit params - a call callback
    `A => AsyncCall[B]` matching a Future one - in the trait or a service parent) to `ZIOConversions.call(twin)`, a
    stream method with a call-callback twin to that twin, and leaves the twins out of the views;
    `ZIOConversions.task` is `AsyncCall.fromFuture(...).toZIO`, so every remaining Future hop counts in
    `CallDiagnostics.counted`.
  - Live: `examples_zio` `ZioNativeCallsSmokeTest` (the module depends on the provider modules for it): OpenAI chat /
    embeddings / speech / retry adapter / model guardrail, Anthropic direct + adapter, Gemini direct + typed stream,
    Perplexity's agent, a TypeSafe decision - 11 calls, 0 bridges each, plus a chat interrupted after 1 s that stopped
    in 38 ms; 12/12 on 2026-11-26 (a few cents).
  - Tests: `ZioHttpNativeCallsSpec` / `ZioHttpNativeProvidersSpec` (0 bridges on zio-http per provider, adapter,
    download, stream starting with a call; 1 on jdk; interrupting aborts the request - wait for the server to have it
    first: the first request of a JVM can take > 500 ms, and an interrupt before it is sent simply sends nothing).
    Mockito mocks of service traits stub the twins with null: tests use testkit `CallTwinMocks.mockService` (the
    real method for non-abstract `AsyncCall` methods). Test doubles that feed a call-started stream should be calls
    too: the engine matrix counts a Future leaf in a call (ZIO's `fromFuture`). ws-client (2026-11-26,
    `project/WS-CLIENT-REQUEST.md`): `fromCall` runs on the Future interpreter on Akka / Pekko / fs2 (no bridge for a
    Future leaf), `futureStream` counts its Future as a bridge on ZIO (so the Claude agent's events cost 2 there: the
    hub + its readiness); a non-native `preflightCall` releases the stream of a run cancelled before it completed
    (Finding 3, fixed in 1.3.0; pinned by `ManagedAgentToolApprovalWireSpec` "release a subscription that arrives
    after its run was cancelled"). ws-client 1.3.0 is on Maven Central since 2026-12-02 (the build used its local
    snapshot until then); the build was on 1.3.1 from 2026-12-04 (a JVM whose TLS cannot start - a hybrid-only
    `jdk.tls.namedGroups` on JDK 11-21 - fails each request at once, "TLS cannot start in this JVM", where 1.3.0's
    Pekko HTTP exited the JVM and jdk / Play WS hung on JDK 21; checked with the full suite, the engine matrix, the
    Scala 3 consumer and a 75-run post-quantum matrix on its snapshot) and is on 1.4.0 since 2026-12-21: no source change
    needed; checked with the full suite, the engine matrix, the Scala 3 consumer, Java 11 / 17 / 21 / 25 and live calls
    on every streaming engine. 1.4.0 closes the gap where a preflight's stream that completed in the instant its call was
    cancelled was dropped with its request open. Its `execRich` / `execRichCall` (any method, any body) and
    `execStreamRichCall` (status and headers first) are not used here; on `SigningWSClientEngine` they fall back to its
    signed calls or fail as unsupported, so nothing goes out unsigned.
  Spec + decisions: gitignored `project/NATIVE-CALLS-SPEC.md`.
- `createChatCompletionStreamed` returns `AsyncStream[ChatCompletionChunkResponse]` (OpenAI-shaped chunks)
- **Typed streaming** (1.3.0): `createChatToolCompletionStreamed(messages, tools, responseToolChoice, settings)` /
  `createChatCompletionStreamedTyped` return `AsyncStream[ChatChunk]` - a provider-neutral sealed ADT
  (`domain/response/ChatChunk.scala`: `Start`, `Text`, `Thinking`, `ThinkingSignature`, `RedactedThinking`,
  `ToolCallStart`/`ToolCallDelta`/`ToolCall`, `ToolResult`, `Citation`, `Finish`, `Usage`, `Other`, plus two
  control events no provider mapper emits - `Retry(attempt, model)` inserted by whoever restarts a stream, which resets
  the assembler, and `Done`, an explicit terminator for transports that cannot signal completion). The trait
  default derives it from the OpenAI chunks via `service/ChatChunks.fromOpenAIChunks` (an `AsyncPipe`, like every chunk
  mapper on 2.x; handles `delta.reasoning_content`
  / `delta.reasoning`; a turn that streamed tool calls finishes as `tool_calls` even when the provider says `stop`, as
  OpenAI does for a forced `tool_choice` - the raw value stays in `providerReason`); Anthropic (`impl/package.scala#toChatChunks`, requests `display = summarized` thinking; since 2026-10-11 the OpenAI-shaped `createChatCompletionStreamed` requests it too and streams thinking as `delta.reasoning_content` - `toOpenAIChunks` used to drop every thinking delta) and
  Gemini (`OpenAIGeminiChatCompletionService.toChatChunks`, turns `includeThoughts` on) and Vertex AI
  (`vertexai/service/impl/VertexAIChatChunks`, protobuf parts; `setVertexAIIncludeThoughts`) override it natively and accept
  provider tools via `setAnthropicTools` / `setGeminiTools` / `setVertexAITools`. Anthropic's MCP connector rides on
  `setAnthropicMcpServers` (all adapter paths send `mcp_servers`; Anthropic API only, Bedrock rejects it) and the adapter
  continues `pause_turn` stops itself (`OpenAIAnthropicChatCompletionService.streamWithContinuation` /
  `createMessageWithContinuation`: echo the assistant blocks rebuilt by `StreamedChunkMapper` + "Continue from where you
  left off."; one Start, intermediate Finish/Usage dropped, final Usage summed, tool ordinals continue; capped by
  `setAnthropicMaxContinuations`, default 6). Gemini's native MCP (`setGeminiTools(Tool.McpServers)`) is server-executed:
  `OpenAIGeminiChatCompletionService.chatChunksFlow(McpCallRule)` labels MCP calls (`<server>_<tool>`, or any call that is
  not a declared client function tool - Gemini sometimes drops the prefix) `serverSide = true`, maps
  the `functionResponse` to `ToolResult`, holds the intermediate STOP of the call chunk, and reports a call the stream never
  answered as `ToolResult(isError = true)` (the plain path throws `GeminiScalaMcpCallNotExecutedException`, a
  `GeminiScalaServerErrorException` subtype -> `OpenAIScalaServerErrorException`, i.e. `Retryable`); `createChatToolCompletion` honours `setGeminiTools` too.
  Live-verified 2026-09-16: Authorization-bearer transport headers and multi-server requests work; failures are transient
  Gemini-side (500/503/dangling call), Gemini 3 echoes no call/result parts, Gemini 2.5 does. Grok, Groq, Cerebras, Fireworks and
  DeepSeek use the generic mapping (live-verified 2026-09-10; repeated per-chunk `usage` is deduplicated). Every streamed wrapper in `openai-client-stream` must
  delegate the 4-arg method explicitly (see `StreamedWrappersDelegationSpec`). `stream.texts` is the legacy string view,
  `stream.assembled` folds into `AssembledChatCompletion` (a `Future`; `ChatChunk.ChatChunkStreamOps`, found by implicit
  scope - on `2.0` it takes an implicit `ExecutionContext` where 1.x's `ChatChunkSourceOps` took a Materializer; the same fold as a pipe is
  `ChatChunk.assembleSink: AsyncPipe[ChatChunk, AssembledChatCompletion]`, one element at completion). Two layers: the tool layer (`ToolCall*`/`ToolResult`, client and
  server tools alike) plus a semantic layer emitted in addition (`CodeExecution`/`CodeExecutionResult`, `WebSearch`/
  `WebSearchResult`, `Image`, `Refusal`, `Citation`); anything unmapped is `Other(kind, raw)`, never dropped.
- **Human approval mid-stream** (typed stream; live-verified 2026-09-29): a run paused until a tool call is
  approved emits one `ChatChunk.ToolApprovalRequest(requestId, toolName, arguments, serverName, runId, raw)` per pending
  call, then `Finish(FinishReason.approval_required)`, and ends (`AssembledChatCompletion.toolApprovalRequests` /
  `awaitingApproval` / `approveAll` / `denyAll`). Resume with a second call carrying the decisions
  (`request.approve` / `request.deny(reason)` -> `ToolApprovalDecision`, reason only on deny; one-shot - never on
  settings reused for later turns) via `ToolApprovalSettingsOps.setToolApprovalDecisions` (an `extra_params` key;
  stripped from the OpenAI chat body, never sent). A resume must reach the SAME OpenAI project / Anthropic workspace
  (no round-robin / random-order / parallel-take-first adapters across several; avoid retry adapters around it).
  Two backends:
  - **OpenAI** (Responses API, `MCPServerTool(requireApproval = true)` or a raw `MCPTool` via `setResponsesTools` -
    its `requireApproval = None` means the API default `always`): the pause is a normal `completed` response whose
    last item is `mcp_approval_request` (arguments already on `output_item.added`; no dedicated stream event),
    mapped on `output_item.done`, NOT on the tool layer (the approved call arrives as an `mcp_call` in the resumed
    stream). STATEFUL resume: any call whose tools may ask (or carrying decisions) defaults to `store = true`; the
    resume continues the paused response by id (`previous_response_id` = the requests' `runId`) sending only the
    system messages (as instructions), the trailing tool messages that answer the PAUSED response's own function
    calls (looked up with `getModelResponse(runId)` whenever tool messages trail - outputs the paused call already
    had, e.g. a tool-loop turn or an earlier resume, are not re-sent: live 2026-09-29, OpenAI silently ACCEPTS a
    re-sent `function_call_output`, duplicating it in the conversation), the answers and the tools again - so reasoning
    items and executed `mcp_call`s survive and a run may pause again (live: two pauses with reasoning effort medium).
    `store` defaults to true only when a tool may ask (`mayAskForApproval`: an unset / `always` raw `MCPTool`, or a
    filter whose `never` names do not cover every allowed tool) - Zero-Data-Retention orgs must pass `store = false`.
    An explicit `store = false` falls back to the stateless replay (the answered requests + answers after the
    history; an unanswered one is dropped) - one pause deep only (warned). Live facts: `store=false` +
    `previous_response_id` -> 404; a reason with `approve = true` -> 400; a pending request left unanswered -> 400.
    Decisions and `setResponsesTools` route to the Responses adapter (`chatToolsPreferResponsesAPI`) on
    `createChatToolCompletion(Streamed)` and `createChatCompletion` of the full service (the Responses view's
    `createChatCompletion` sends them; a paused run reports `approval_required` there too); every entry point that
    cannot carry Responses-native tools refuses them (`ResponsesChatCompletionSettingsOps.unsupportedResponsesSettings`,
    with a backstop in the chat body maker) - chat-only services refuse both. Sync `createChatToolCompletion` reports
    `finish_reason = "approval_required"` + `response.toolApprovalRequests`; the OpenAI-shaped
    `createChatCompletionStreamed` view reports the finish reason but cannot carry the requests. DeepWiki's tools are
    `read_wiki_structure` / `read_wiki_contents` / `ask_wiki_question` now (was `ask_question`).
  - **Anthropic Managed Agents** (`managedAgentAsOpenAI`, a native typed-stream override): tools with an `always_ask` /
    `auto` permission policy (configured on the agent: `agentTools` / a fixed agent - per-call tools are refused)
    pause the session: `agent.tool_use` / `agent.mcp_tool_use` with `evaluated_permission = ask` + a `session.status_idle`
    `requires_action {event_ids}`. The resume posts `user.tool_confirmation {tool_use_id: <event id>, result,
    deny_message (deny only)}` to the same session (`runId`; messages ignored), reports the answered calls as
    `ToolCall(serverSide)` first, then `agent.tool_result` (linked by `tool_use_id`, a denial is `is_error`) as
    `ToolResult`. Session lifecycle: deleted once a turn finishes, fails or is cancelled (BEFORE the stream completes,
    so `close()` right after cannot race it, and only once the POST's outcome is known); KEPT while paused (never
    auto-deleted - `deleteSession(runId)` to abandon) and when a resume can be retried with the same decisions - its
    confirmations were not applied (the POST failed) or its next pause could not be looked up (I/O); an unanswerable
    pause (`agent.custom_tool_use`, an id missing from the history: `UnanswerablePauseException`) fails and is
    deleted. A pending id not seen in the stream (partial resume) is looked up via `listSessionEvents`. A
    `session.error` with `retry_status` retrying is `Other` (the turn goes on); `exhausted` (the SDK: "this turn is
    dead", then a `retries_exhausted` idle) and `terminal` fail classified (overloaded / rate-limited) on every path,
    the sync one included. An event stream that closes before a terminal event fails the call
    (`OpenAIScalaServerErrorException`) instead of ending the turn quietly. The sync / OpenAI-chunk paths still fail
    on `requires_action`. `PermissionPolicy.auto`
    added. The session applies the confirmations of ONE POST one at a time and idles in between (`requires_action`
    listing the still-queued ids - live 2026-09-29, the queued one IS applied without another POST): such an interim
    idle (all ids confirmed by this resume) is passed through as `Other("session.status_idle")`, not a pause, and a
    real pause never re-asks a confirmed id. The kickoff / confirmation POST waits for the SSE subscription
    (`subscribeSessionEvents` - a preflight completing on the server's `: connected` frame, native on Akka / Pekko /
    ZIO engines): the session delivers only to a live subscription, and on 2.0's cold streams a POST sent alongside
    the GET raced it (lost the turn's events on the Play WS engine - found by `matrix_akka`, 2026-11-12).
    A run that ends before its subscription opened (a consumer taking only `Start`, a timeout) cancels the
    subscription when it arrives and reports the events unsent, so the turn's session is still deleted
    (review fix 2026-11-13: the session leaked, and a late subscription held its connection open).
    Session event stream, live 2026-11-13 (raw probe, Haiku 5.5): the `: connected` comment comes in the same chunk
    as the response headers (so waiting for the first frame costs nothing - the SDKs treat the headers as "open"),
    an idle stream gets a `:keepalive` comment every 30 s, a user message sent ~0.4 s BEFORE the stream opened lost
    the turn's first four events (no replay, no cursor - Anthropic's reconnect recipe: subscribe, list the history,
    skip seen ids; in `docs/anthropic-managed-agents.md#session-events`), two concurrent subscriptions each got every
    event, and a turn now also streams `session.thread_status_running` / `_idle` and `session.usage` (`isTerminal`
    matches `session.status_idle` exactly). `subscribeSessionEvents` is single-run like the SDKs' `events.stream`
    and listed with the downloads among the cold-stream exceptions in `docs/streaming.md`.
  - Everything else refuses rather than silently misbehaving: adapters / entry points that cannot resume refuse a call
    carrying decisions (`ToolApprovalSettingsOps.refusingDecisions`: Anthropic Messages / Bedrock, Gemini, Vertex AI,
    Sonar, TypeSafe, the OpenAI chat-only services, `createChatFunCompletion`, `createChatWebSearchCompletion`,
    `createChatCompletionBatch`, `ChatToCompletionAdapter`); providers that cannot pause refuse
    `MCPServerTool(requireApproval = true)` instead of running it unapproved (Anthropic's MCP connector, Gemini,
    Perplexity `agentAsOpenAI` - its backend is marked `ResponsesToolApprovalsUnsupported` and also refuses a raw
    `MCPTool` whose EXPLICIT `requireApproval` may ask; unset = the backend's default, auto-run).
    Pinned by `ToolApprovalWireSpec` (client-stream, replays the live-recorded SSE in `test/resources/tool-approval/`
    incl. a two-pause stateful run), `ManagedAgentToolApprovalWireSpec` (anthropic, a scripted session API that only
    delivers to live subscribers), `ToolApprovalSpec` (core) and the per-provider refusal tests; live demo
    `examples/CreateChatToolCompletionStreamedWithApproval` (`deny` arg to deny).
  - **Callback helper** (live-verified 2026-09-29 on both backends): the final
    `createChatToolCompletionStreamedWithApprovals(messages, tools, toolChoice, settings, maxApprovalRounds = 10)(decide:
    ToolApprovalRequest => Future[ToolApprovalDecision])` on `OpenAIChatCompletionStreamedServiceExtra` (so every
    streamed service) = core `service/ToolApprovalLoop`: asks `decide` about each pending request (sequentially, in
    order; a decision must answer its request) and resumes with `settings.setToolApprovalDecisions`, joining the rounds
    into ONE stream - the first round's `Start` only, the answered requests dropped (the callback saw them), every
    round's `Finish` / `Usage` / `Done` held back (the stream ends with the last `Finish`, the usage summed via
    `UsageInfo.sum`, `Done`), tool-call ordinals shifted to continue. Ends PAUSED (requests + `Finish(approval_required)` passed through, like the plain
    stream) after `maxApprovalRounds` resumes or when a paused round also has client function calls (no local tool
    execution). Per-round state is per run (`AsyncStream.defer`; 1.x: per materialization, `Source.lazySource`); the
    next round starts only after the round's `stateful` end hook has run (on a normal completion only - a failed /
    cancelled round never asks), via `concat` (by-name: the next round is built only then) + `AsyncStream.futureStream`
    (1.x: `Source.futureSource`). A `Retry` passes in round 0 (resets the round) but fails a resumed round. Tests: `ToolApprovalLoopSpec`
    (core, fake provider), plus helper cases in both wire specs; live demo
    `examples/CreateChatToolCompletionStreamedWithApprovalCallback` (`ask` = console prompt, `deny`).
- **Request options added 2026-12-02** (a dependent app's gaps): `createChatCompletionStreamed` sends
  `stream_options.include_usage` (unless `extra_params` set it); `ImageURLContent(url, detail: Option[ImageDetail])` (OpenAI chat
  `image_url.detail`, Responses `detail`; others ignore); `ToolChoiceSettingsOps.setToolChoice(ToolChoiceMode.Required | Disabled)`
  (adapter-only `extra_params` key, in `AdapterOnlyParams.keys` with the observation context - stripped from the OpenAI
  body, the Responses warning, TypeSafe's dropped settings; mapped by OpenAI chat / Responses, Anthropic `any` / `none`
  (forced-choice-refusing models: auto + instruction), Gemini / Vertex `ANY` / `NONE`; a forced function wins);
  `JsonSchema.Raw(json)` - a schema as written, sent as is where JSON Schema is taken, read via core `RawJsonSchemas.typed`
  (local `$ref` inlined, `oneOf` -> `anyOf`, `const` -> `enum`, a missing `type` inferred, the rest named in a warning) by
  Gemini's structured output / Vertex AI / the token counter / the decision planner; `setAdditionalPropertiesToFalse`
  closes its objects (strict - a nullable object's `"type": ["object", "null"]` too, on both walkers: the map one reads a
  type array's elements wrapped in `Some`), Anthropic's `dropNumericBounds` strips its bounds; a `Right(map)` `JsonSchemaDef`
  is `RawJsonSchemas.ofStructure` -> Raw on Anthropic / Gemini / Vertex (it was dropped). A schema holding a free-form
  object (`RawJsonSchemas.freeFormObjects`: no properties, not closed - a map, `{"type": "object"}`) goes WITHOUT it on
  those three (a warning naming the paths; Gemini / Vertex still ask for JSON): Gemini / Vertex need properties on an
  object, and Anthropic takes only `additionalProperties: false` (live 2026-12-03 on Haiku 4.5: absent, true and a schema
  are all 400s; closed, a free-form object answers `{}`) - so Anthropic's adapter closes every other open object
  (`overrideExisting = true`, warned). Pinned by `ChatRequestOptionsWireSpec`,
  `ChatToolBodyParamsSpec`, `RawJsonSchemasSpec`, `ResponsesRequestOptionsSpec`, `GeminiToolChoiceAndRawSchemaSpec`,
  `AnthropicNumericBoundsSpec`.
- **Provider-neutral tools** (1.3.0): `ChatCompletionTool.MCPServerTool` / `ChatCompletionTool.SkillTool` (openai-core
  `domain/AssistantTool.scala`) go in `tools` next to `FunctionTool`. OpenAI: `ChatCompletionSettingsConversions.chatToolsRequireResponsesAPI(model, tools)`
  routes any request carrying them through the Responses API (`OpenAIResponsesChatCompletionService.toResponsesTools`: `mcp`
  tool, skills as ONE hosted `ShellTool(ContainerAuto(skills))` - `responsesapi/tools/ShellTool.scala`, `shell_call` items map to
  server-side chunks); a chat-only service fails fast (`ChatCompletionBodyMaker.responsesOnlyToolsMessage`). Anthropic
  (`toAnthropicToolRequest`): `mcp_servers` (custom headers refused) and `container.skills` + code execution tool (skill beta
  headers now also sent on streams). Gemini (`toGeminiMcpServersTool`): one `mcpServers` tool, bearer -> Authorization header,
  allowedTools warned; SkillTool refused. Vertex AI: both refused (`rejectUnsupportedTools`).
- **Responses API streaming** (1.3.0): `OpenAIStreamedServiceExtra.createModelResponseStreamed(inputs, settings)` returns
  `AsyncStream[ResponseStreamEvent]` (`domain/responsesapi/ResponseStreamEvent.scala`, parsed on the JSON `type`;
  unknown events -> `UnknownEvent`) and `createModelResponseStreamedTyped` maps it via `ChatChunks.fromResponseEvents`.
  `OpenAIResponsesChatCompletionService` (the Responses-backed chat adapter) implements the streamed trait on top of it,
  and the merged `withStreaming` full service routes GPT-6 typed tool streams through it (`chatToolsRequireResponsesAPI`
  in `ChatCompletionSettingsConversions`).
- Streamed frames (one SSE event / JSON line) share ONE cap, `StreamingConsts.maxFrameLength`: 32 MiB unless set via
  `openai-scala-client.streaming.maxFrameLength` (a HOCON size, e.g. `128 MiB`; env
  `OPENAI_SCALA_CLIENT_STREAM_MAX_FRAME_LENGTH`; read once). (64 MiB from 2026-10-06 to 2026-10-09, then 32: the cap is a ceiling, not an allocation, but it bounds the worst cases - ~2-3x the frame buffered per stream before parsing, a delimiter-less broken stream buffering the whole cap before failing, a dispatcher thread stalled parsing it - and Jackson refuses a single string over 20M chars anyway, so only multi-value frames above ~20 MiB need more; `StreamingConsts.DefaultMaxFrameLength`'s scaladoc says so) 1.4.0 hard-coded 1 MiB, which a frame carrying a generated
  image in base64 (Responses API image generation, Gemini image models up to 4K) or a fetched document exceeds;
  ws-client's own default is 20 KB. `ClassifiedStreamingWSClient.execJsonStream` applies it to every JSON stream (OpenAI
  chat / completions / Responses, Gemini, Anthropic messages, Sonar) when a call passes no `maxFrameLength`; the raw
  framings (Anthropic batch results / session events, Bedrock, the Claude CLI's stdout) go through
  `StreamingConsts.framing(delimiter)` (on `2.0` an `AsyncPipe[Bytes, Bytes]` over ws-client's `ByteFraming.delimiter`), the core SSE decoder takes it as its default. A frame over the cap fails the stream with an `OpenAIScalaClientException` naming the key and the env
  variable (`StreamingConsts.frameTooLong`, which reads the limit from ws-client's typed `CequenceWSFrameTooLongException` - every engine and `ByteFraming` since 1.2.0 - or a third-party engine's framing message; 1.x read Akka's). Pinned by
  `StreamingConstsSpec` (core) and `StreamedFrameLengthWireSpec` plus the Gemini / Anthropic streamed wire specs (frames
  of 3-5 MiB). Live 2026-10-06 (`examples/StreamedLargeFramesSmokeTest`, ~$0.10): OpenAI's Responses image generation
  (gpt-5.4-mini, a 1024x1024 medium PNG) streamed a 2.24 MiB partial image and 2.66 MiB `output_item.done` /
  `response.completed` events, Gemini 2.5 Flash Image a 2.78 MiB image event - each over 1.4.0's cap, all read whole
- On 2.x no factory, helper or adapter takes a Materializer or ActorSystem, and consuming a stream needs
  none: a stream runs on an implicit `ExecutionContext`, or on the consumer's own library via the interop modules above (whose
  conversions take that library's Materializer / `Runtime` / `Fs2Runner` where they need one); 1.x needed an Akka
  materializer in implicit scope to consume a `Source`

### Model Parameter Conversions
**Where rules live** (the user's call, 2026-12-14): `ChatCompletionSettingsConversions` holds OpenAI's models and the shared
field rules ONLY - no central object or dispatch mixing providers. Another provider's rules are its own
`service/adapter/provider/<Provider>SettingsConversions` (core, `private[openaiscala]`), carried by its preset
(`ChatProviderSettings.mistral` = URL + key variable + `settingsConversion` + `toolConversion`) and applied by
`OpenAIChatCompletionServiceFactory` (sync, `.withStreaming`, `withEngine`) and the streams-only
`OpenAIChatCompletionStreamedServiceFactory`, which know no provider. No per-provider
service factories, no branch in `ChatCompletionBodyMaker`. A service built from a bare URL gets no provider's rules. Ergo:
`ChatProviderSettings.bedrock(region)`. Pinned by `ChatProviderSettingsSpec` (client), `MiniMaxWireSpec` and
`ChatProviderSettingsStreamWireSpec` (client-stream: every preset, both streams = the sync body). The old names
below (`mistralLarge4`, `muse`, `isMuseSparkOpen`, `miniMaxM3`, `amazonErgo`, `subqSavant`, `gemini(model)`) are now members of those objects.

`ChatCompletionSettingsConversions` (in openai-core) automatically adjusts unsupported parameters per model. Every OpenAI rule below was MEASURED on 2026-09-26 against the live chat completions API (41 models x 23 parameter cases, raw and through the client) - re-run `examples/OpenAIConversionsAudit <out.jsonl> <models...>` (and `examples/googlegemini/GeminiThinkingAudit`) when models change; `ModelConversionsRoutingSpec` / `GeminiThinkingSpec` pin the results. "Without reasoning" = no `reasoning_effort` or `none`.
- **Dispatch** (`ChatCompletionBodyMaker`, on the Bedrock-canonical id): o1-preview/o1-mini (`isO1PreviewOrMini`) -> o-series by pattern `o[134](-...)` (`isOSeries`; future-proofing - the ids the old static set missed are Responses-only (o3-pro) or shut down (deep-research)) -> `chat-latest` -> GPT-6 Astra / GPT-6.1+ Sol (`isGpt6ReasoningAlwaysOn`, by TIER - `gpt6Tier` - plus the PARSED `gpt6Minor`) -> other `gpt-6*` (Sol/Luna rules, GPT-6.1 Terra included) -> `gpt-5-search-api*` -> GPT-5 by PARSED minor version (`gpt5Minor`: `gpt-5.10` is minor 10, not 1; `gpt-5.4.1-mini` is minor 4; any minor >= 6 gets the 5.6 rules, not the oldest). `gpt5Minor` / `gpt6Minor` share one parser (`versionRegex(major)`: a letter suffix is allowed - `gpt-6o` is GPT-6, `gpt-60` is not), also used by the Responses-side checks (`responsesReasoningEffort`, `responsesSamplingUnsupported`)
- **GPT-6 Sol / Luna** (`gpt6SolLuna` = the GPT-5.6 rules): unlike Astra they accept `reasoning_effort=none` and function tools on chat completions (with `none` only). There is no `gpt-6-terra`; an unknown `gpt-6-*` id gets the Sol/Luna rules
- **GPT-6.1 Sol** (DevDay 2026-09-29, measured 2026-09-29 incl. Bedrock `global.openai.gpt-6.1-sol`): the ASTRA rules (`gpt6`), not Sol's - reasoning always on (`none`/`minimal` rejected on both APIs), function tools Responses-only with every effort. A newer Sol minor gets them too, Astra of any minor (`isGpt6ReasoningAlwaysOn`, by tier since 2026-10-29 - before, EVERY minor >= 1 did, which GPT-6.1 Terra disproved). Bedrock's chat completions also accept `max` (still sent as `xhigh`) and reject `reasoning.mode` / the `fast` tier. Bedrock RUNTIME serves the GPT-6 models through an inference profile only (live 2026-10-26: bare `openai.gpt-6.1-sol` / `-6-sol` / `-6-luna` = 400 "on-demand throughput isn't supported" in us-east-1 / -2, us-west-2, eu-central-1, eu-north-1, eu-west-1; `us.` / `global.` answer, `eu.openai.gpt-6.1-sol` is an invalid id in eu-central-1; `forBedrock` sends the id as given); mantle serves the bare ids in us-east-1 (404 in us-west-2 and the EU regions)
- **GPT-6.1 Terra** (`gpt-6.1-terra`, released 2026-10-26, created 2026-10-13; the tier between Luna and Sol, 1,050,000 context, $1 / $5 per 1M; OpenRouter `openai/gpt-6.1-terra` + `-pro` = `reasoning.mode` pro): the GPT-6 Sol/Luna rules (`gpt6SolLuna`), measured raw 2026-10-29 (36 chat + 12 Responses cases, next to 6.1 Sol and 6 Luna): effort none/low/medium/high/xhigh on chat completions (`max` 400 there, kept on Responses; `minimal` 400 everywhere), `none` accepted on both APIs, all sampling params / penalties / logprobs / stop / logit_bias / `max_tokens` rejected, function tools on chat completions only with `none`, json_schema / json_object / n=2 / seed / priority / flex / fast fine, `ultrafast` a 400 on BOTH APIs (6.1 Sol takes it on Responses), `reasoning.mode = pro` OK. Bedrock runtime `us.` (us-east-1, us-west-2) / `global.` (also eu-central-1), no `eu.`, bare id not on-demand, mantle us-east-1 a 401 "subscription is being set up" for our account: the same rules plus Bedrock's - `max` accepted on chat, `n` > 1 / priority / flex / fast / `reasoning.mode` 400s, `logit_bias` accepted (ignored). Through the client 2026-10-29: `OpenAIConversionsAudit gpt-6.1-terra` 25/25, `ReasoningCarrySmokeTest`'s Terra tool loops (effort high, so via the Responses API) OpenAI 591 vs 162 and Bedrock `us.` 535 vs 162 round-2 input tokens with vs without the carried reasoning. Pinned by `ModelConversionsRoutingSpec` / `ChatCompletionSettingsConversionsSpec`
- **GPT-6.2 Sol / Astra** (`gpt-6.2-sol` created 2026-11-02, `gpt-6.2-astra` 2026-10-31; OpenRouter `openai/gpt-6.2-sol` / `-astra` (+ `-pro`) since 2026-11-17, 1,050,000 context, Sol $2 / $10, Astra $8 / $40 per 1M; raw probes 2026-11-18): BOTH tiers follow the Astra rules (`isGpt6ReasoningAlwaysOn` - Sol by its minor, Astra by its tier): effort low..xhigh on chat completions (`none` / `minimal` / `max` 400s; `max` kept on Responses, `none` a 400 there too), function tools refused on chat completions with any effort ("use the Responses API" - routed there), sampling params / logprobs / stop / logit_bias 400s, `max_tokens` a 400 (-> `max_completion_tokens`). NEW in 6.2: `n` is a 400 even at 1 ("Omit 'n' from the request") - `gpt6SingleChoice` leaves it out for every GPT-6 minor >= 2 (a larger n with a warning), applied after `gpt6` / `gpt6SolLuna` in the body maker's dispatch; 6.1 and older still take n = 1 / 2. `service_tier = flex` is a 400 on BOTH APIs ("Use background=true with background_options.completion_window instead" - not modelled, left to the API; 6.1 and older still take flex). Images, strict json_schema (listed in `models-supporting-json-schema`, + the `openai.` ids), json_object, seed, verbosity, the priority / fast / ultrafast (Responses) tiers and `reasoning.mode = pro` work. Bedrock (live 2026-11-18 through the client, SigV4, `examples` + a scratch probe): `us.` (us-east-1, us-west-2) and `global.` (also eu-central-1) for both, no `eu.`, the bare id not on-demand; chat, `max` (sent as `xhigh`), tool calls and native json_schema answered. Through the client 2026-11-18: `OpenAIConversionsAudit gpt-6.2-sol gpt-6.2-astra` 27/27 each (it has `n_1` / `n_2` cases since). Pinned by `ModelConversionsRoutingSpec` / `ChatCompletionSettingsConversionsSpec`. A deep probe the same day (56 sections through the client - JSON helper incl. nullable / enforceMode / typed stream / json_schema + tools, conversions on both APIs, tool loops, forced / parallel calls, MCP sync / stream / approvals / next to a function tool, web search, reasoning summaries, carry, pro mode, ultrafast, streams) passed all but multi-agent, which found two bugs fixed for 2.0.1 / 1.7.2: (1) GPT-6.2's multi-agent output also lists each subagent's task as a `user` message of `input_text` content, which failed the sync response's reads - the output reads now skip any `message` item whose role is not assistant (`JsonFormats.isForeignMessage`; streams unaffected - `response.completed` reads only id + usage); (2) the Responses adapter dropped `verbosity` with a wrong "not supported" warning (since its April 2026 warning pass; `TextResponseConfig` had only `format`) - it is `text.verbosity` now (`TextResponseConfig(format, verbosity)`), with the chat path's per-model rule (`responsesVerbosity`: the o-series and gpt-5-search-api take only 'medium' - live, o3 400s 'low' / 'high' on both APIs), read tolerantly from responses (an unknown value is absent), and dropped for Perplexity's agent API (no `text.verbosity`, no format but json_schema). Binary compatibility with 2.0.0 / 1.7.1 (the user's call: a patch release, not 2.1.0): the one-argument constructor, `apply` and `copy` are kept, the companion `extends AbstractFunction1` (Scala 2's synthetic companion was a Function1) and has a `fromProduct` for a one-element Scala 3 Mirror - MiMa against the 2.0.0 jar and 2.0.0-compiled clients run on the new classes (a review's verifier, 2026-11-18) leave only an explicit `unapply` call on Scala 2 (it returns the pair now; a play-json codec compiled against 2.0.0 writes through it); one-argument patterns need a second binder in source. play-json's `Json.format` works with the overloaded `apply` (tested 2.8.2 / 2.10 / Scala 3) - the hand-written format exists for the tolerant read. GPT-6.2 reasons 0 tokens on easy prompts even at xhigh (no reasoning item), and its reasoning summaries often come back empty (Sol always in the probes, Astra 383 chars once).
- **Multi-agent execution** (Responses API beta, GPT-6.1 Sol; live-verified 2026-09-30): `CreateModelResponseSettings.multiAgent` -> body `multi_agent` + the REQUIRED `OpenAI-Beta: responses_multi_agent=v1` header (only when enabled: `multi_agent {enabled: false}` is accepted without it - live 2026-09-30) (`CreateModelResponseSettings.betaHeaders`, sync + streamed). OpenAI reads only the FIRST `OpenAI-Beta` header of a request, so the factories no longer send the dead global `assistants=v2` one (it masked the per-call beta -> 400). Items `multi_agent_call` / `multi_agent_call_output` / `agent_message` (`MultiAgentCall` / `MultiAgentCallOutput` / `AgentMessage`, Input + Output) and every message carry `agent: {agent_name}` (`/root` or `/root/<task>`); subagents' messages and deltas interleave with the root's, so `Response.outputMessageContents` / `outputText` and the chat adapter take the root agent only (`subagentMessages` for the rest) and `ChatChunks.fromResponseEvents` drops subagent deltas (their items -> `Other("subagent.message" / "subagent.reasoning")`), maps the calls to server-side `multi_agent.<action>` `ToolCall` / `ToolResult`. `reasoning.summary` + multi-agent -> 400, so the adapter's typed stream asks for no summary then. Chat: `setResponsesMultiAgent` (a Responses-only setting)
- **Responses-only settings** (`chatRequiresResponsesAPI(settings)`): approval decisions, `setResponsesTools`, `setResponsesReasoningMode` (`reasoning.mode` `standard`/`pro` - GPT-6 only; the chat completions API has no such parameter), `setResponsesMultiAgent`, `setResponsesReasoningSummary(true)` on an OpenAI reasoning model (`isOpenAIReasoningModel`: GPT-5.x but `gpt-5-search-api` - the Responses API 400s it -, GPT-6, o-series, Bedrock ids canonicalized; since 2026-10-26 - the chat completions API returns no reasoning text for OpenAI's models) and `service_tier = ultrafast` (chat completions 400s it for every model; the Responses API serves it for GPT-6 Astra, access-controlled). The full service routes them to the Responses adapter on every chat entry point (sync, tools, OpenAI-shaped and typed streams - the OpenAI-shaped stream still refuses decisions / Responses-native tools); chat-only services refuse the first three, ignore the summary flag (stripped from the body) and pass `ultrafast` to the API. `ServiceTier` has `priority` / `fast` (same Fast mode; GPT-6 responses report `fast`) and `ultrafast`; `ReasoningConfig` has `mode` / `context` (tolerant reads - an unknown effort / mode / context in a Response reads as absent)
- **Tool routing**: `chatToolsPreferResponsesAPI(settings, tools)` - on a Responses-capable service (the full `OpenAIService`, sync and typed streamed) tool calls go through the Responses API for GPT-6 Astra / 6.1 Sol ALWAYS, for GPT-5.6+ / GPT-6 Sol/Luna unless `reasoning_effort = none`, and for GPT-5.4 / 5.5 when an explicit effort other than `none` is set (`chatToolsRejectExplicitReasoning`) - so reasoning survives with tools. A chat-only service forces `none` (5.6+, `gpt5_6ChatTools`) or drops the effort (5.4 / 5.5, `gpt5_5ChatTools`; `none` is kept); Astra fails fast. The Responses adapter applies its own rules: `responsesReasoningEffort` (`max` kept, `minimal`->`low`, Astra / 6.1 `none`->`low`) and `responsesSamplingUnsupported` (temperature/top_p/top_logprobs dropped on GPT-5.6+/6)
- **Reasoning carried between tool rounds** (2026-10-25; provider-neutral since 2026-10-26, the user's design): every adapter reads its provider's reasoning into the reply's choice as `ReasoningMessage(blocks)` (a `BaseMessage` subtype; `choice.reasoning`, `response.reasoningMessage` / `historyMessages` = it + the assistant message; ONE case class `ReasoningBlock(text, summary, signature, encrypted, id, field)` - the user's call 2026-10-26, replacing four block classes: a Responses item = id / summary / encrypted (+ text), Anthropic thinking = text + signature, redacted = encrypted alone (no id - an id marks a Responses item, which the Anthropic converter must not take for redacted thinking), Gemini / Vertex thought = text (+ signature), chat completions = text + field; JSON `reasoning_blocks`), and converts a carried one BACK to its provider's form on the next round, in front of the reply: Responses API reasoning items (`OpenAIResponsesChatCompletionService.convertMessages`), Anthropic thinking / redacted_thinking blocks opening the assistant turn (`toAnthropicMessages` + the adapter's `toAnthropicConversation`), Gemini thought parts opening the model turn (`withCarriedThoughts`; sync calls get thoughts only with `setGeminiIncludeThoughts()` - the flag alone: `withThoughts` gives a thinking model a config of its own when no `reasoning_effort` derived one, a model GeminiThinking marks Unsupported gets none; until 2026-10-26 the flag was a no-op without an effort), Vertex AI thought parts (`toNonSystemVertexAI(messages, sendable)`; sync calls request thoughts only with `setVertexAIIncludeThoughts(true)` - `requestedThoughts`, before 2026-10-26 never, so the carry could not fire; NOT live-verified: the test credentials got 403 `PERMISSION_DENIED` (`aiplatform.endpoints.predict`) that day - pinned through the real SDK with a stubbed transport by `VertexAIReasoningCarrySpec`), chat completions: the field it came in (`reasoning_content` / `reasoning`) or, for Mistral, a thinking chunk opening `content` (`ChatCompletionBodyMaker.withCarriedReasoning` / `withReasoning`; read in `JsonFormats.choiceReasoning`). Only reasoning the SAME service returned goes back - core `service/ProducedReasoning` (last 16,384 blocks; keyed by the underlying service instance via `of`, or for the chat completions API by base URL + credentials via `forSite`, shared by the sync and streamed impls; the merged `OpenAIServiceFactory.withStreaming()` wrapper is a `ProducedReasoning.Delegate` whose owner is the wrapped service, so the Responses adapters over the wrapper - its typed streams', `responsesAsChatCompletion` - use the registry of the wrapped service's own sync adapter: until 2026-10-26 they keyed by the wrapper, a sync round's reasoning never went back in a streamed round); every other backend (Sonar, TypeSafe, managed agents, Agents adapter, ChatToCompletionAdapter, token counting) leaves it out - a provider converter that throws on unknown messages must skip it, or a failover breaks. Live facts: another MODEL's encrypted reasoning is accepted (2026-10-25 - OpenAI GPT-6 Luna <-> 6.1 Sol <-> gpt-5.4-mini; Bedrock `us.openai.gpt-6.1-sol` <-> `us.openai.gpt-6-luna`, `us.` -> `global.`), another PROVIDER's is not (2026-10-26 - OpenAI's on Bedrock runtime / mantle GPT-5.5: 400 `validation_error` "invalid encrypted reasoning"; Bedrock's on OpenAI: 400 `invalid_encrypted_content`; mantle's gpt-oss and Perplexity ignore foreign items). Claude (raw probes 2026-10-26; round 2 input tokens with vs without the carried thinking): another MODEL's signed thinking is never refused - Haiku 5.5's is read by Sonnet 5.5 and Opus 5.5 (962 vs 526), Haiku 4.5's by Haiku 5.5 (1,865 vs 828), while Haiku 4.5 ignores 5.5's (729 vs 706); a round with thinking off accepts it too (Haiku 5.5 `disabled` and Sonnet 5.5 `between_tools` still read it, 932 vs 525; Haiku 4.5 without thinking reads its own, 1,247 vs 706); the Claude API and Bedrock (Haiku 5.5) accept each other's but ignore it (526 vs 526, both ways) - so the Anthropic gate needs no model check, the service instance suffices. A reasoning item needs NO following item (stateless and stored, OpenAI and Bedrock) - the only 'required item' 400 is a function_call sent WITH its `fc_` id but without its reasoning, which the adapter cannot trigger (it sends calls without ids). Chat completions providers, raw probes 2026-10-26 (round 2 input tokens without -> with the reasoning): DeepSeek `deepseek-reasoner` reads `reasoning_content` (416 -> 816; `deepseek-flash` 900 either way), Fireworks gpt-oss reads `reasoning_content` (234 -> 1,048; ignores `reasoning`), Mistral Medium 3.5 reads its thinking chunks (435 -> 3,186), Gemini reads thought parts (3.8 Flash 858 -> 1,369, 2.5 Flash 149 -> 891; the call signature alone already restores part of it on 3.x); Together gpt-oss (`reasoning`), xAI grok-3-mini (`reasoning_content`) ignore it; Cerebras gpt-oss returns `reasoning`, takes it back ignored, and 400s `reasoning_content` ("property ... is unsupported") - hence the field it came in; Groq 403s this machine's IPv4 AND IPv6 from Python (not verified); OpenRouter out of credits (its `reasoning_details` is not modelled). GPT-6 often answers an easy tool question with NO reasoning item even at effort medium (a reasoning prompt at high produced 1-2 items of 1.4-7.6k chars; gpt-5.4-mini up to 63k) - live 2026-10-26, "What is the weather in Oslo right now? Use the tool." got none from 6.1 Sol, 6 Sol or 6 Luna at ANY effort up to xhigh (reasoning_tokens 0; Bedrock runtime `us.` / `global.` and mantle), while the multi-step courier question got one at every effort (6.1 Sol 152 / 306 / 604 reasoning tokens at default / high / xhigh); the Responses `include` is accepted by non-reasoning models, Bedrock mantle and Perplexity. Readable reasoning on OpenAI = summaries (`reasoning.summary = "auto"`, echoed as `detailed`): the adapter's `withReasoningSummary` asks on a sync call only with `setResponsesReasoningSummary(true)` (since 2026-10-26; before, sync replies carried encrypted reasoning only), on the typed stream by default whenever reasoning is configured (not multi-agent); with the flag and no effort an OpenAI reasoning model gets `reasoning: {summary: auto}` alone. Live 2026-10-26 (raw): accepted without an effort by GPT-6 Luna / 6.1 Sol, gpt-5.4-mini, gpt-5-mini, `chat-latest`, Bedrock's `us.openai.gpt-6.1-sol` / `-6-luna`, and by gpt-4.1-mini (ignored); `gpt-5-search-api` is a 400 on the Responses API; GPT-6 on OpenAI summarized NOTHING on the bat-and-ball question (the item there, its summary empty) and ~450 chars on a counting puzzle (`concise` ~60) - but not every time: 2026-10-29 one of three identical puzzle calls (197 reasoning tokens) and one of three courier tool calls came back with an empty summary, raw too, so `ReasoningCarrySmokeTest`'s summary sections retry such a reply up to 3 times (`summarized`) and fail only on one without reasoning; gpt-5.4-mini defaults to effort none (no reasoning item without an effort). Typed streams (2.2.0, a dependent app's ask, the user's call 2026-12-04: NO opt-in that trusts carried reasoning across restarts - the same-service gate stays): `ReasoningMessage.fromChunks(chunks)` builds the reply's reasoning, and the Anthropic, Gemini, Vertex AI and Responses typed streams remember what they stream (`ProducedReasoning.remembering`, a per-run pipe) - both cut by ONE rule, `domain/response/ReasoningBlockAssembler` (Thinking accumulates; a `ThinkingSignature` without call id closes a block - with no thinking, an empty text: Anthropic's undisplayed thinking; a call's signature is no block; `RedactedThinking` a block of its own; other content / `Finish` / `Done` close a text-only block - Gemini 3 / 4 stream unsigned thoughts and sign the function call, live 2026-12-04; `Start` / `Usage` / `Other` leave it open; a `Retry` voids what came before), so the keys match. Each stream keeps what its provider takes back (Anthropic signed + redacted, Gemini / Vertex AI thoughts with text). A Responses item's chunks carry no id: the stream remembers the item by its encrypted content (`rememberStreamedItem`) and `carried` resolves a chunk-built block (encrypted content as its signature) to the item; the Responses typed stream asks for the encrypted reasoning like the sync path (`withEncryptedReasoning`, before 2.2.0 sync only). Vertex AI's streamed rounds now send carried thoughts back (they never did). Not covered: the chat completions providers' streams (`reasoning_content`'s field is not in the chunks) and the OpenAI-shaped streams. Pinned by `StreamedReasoningSpec` (core), `AnthropicStreamedReasoningCarrySpec`, `GeminiReasoningMessageSpec` and `ReasoningCarryWireSpec`; live 2026-12-04 (`ReasoningCarrySmokeTest anthropic gemini responses-stream` - streamed round 1, its reasoning from the chunks, round 2 input tokens with vs without it): Haiku 5.5 2,078 vs 549, Gemini 3.8 Flash (`setGeminiIncludeThoughts()` - without an effort the typed stream asks for thoughts only when told to) 19,049 vs 14,995, GPT-6 Luna on the merged streamed service (four items) 2,234 vs 162. Pinned by `ReasoningMessageJsonSpec` (core), `ChatReasoningPassBackSpec` (client), `ReasoningCarryWireSpec` (client-stream, incl. the merged streamed service), `AnthropicAsOpenAIServiceSpec`, `GeminiReasoningMessageSpec`, `ToNonSystemVertexAISpec`, `VertexAIReasoningCarrySpec` and the per-converter tests; the sync guardrails check `choice.reasoning` (`GuardrailsAdapterSpec`); live `examples/responsesapi/ReasoningCarrySmokeTest [responses] [anthropic] [gemini] [vertex] [chat]` (12 of 13 sections passed 2026-10-26 - round 2 input tokens with vs without the reasoning: gpt-5.4-mini 5,667 vs 208, GPT-6 Luna (2 items) 935 vs 208, Bedrock 6.1 Sol 458 vs 162, GPT-6 Luna on the merged streamed service (sync round 1, streamed round 2) 1,591 vs 208, Haiku 5.5 (thinking text empty, signature 5.2k chars) 1,897 vs 549, Gemini 2.5 Flash 711 vs 198 and 3.8 Flash 5,534 vs 5,022 (flag alone, no effort; on 3.x the function call's signature alone restores most of it), DeepSeek 3,152 vs 431, Fireworks gpt-oss 1,858 vs 248, Mistral Medium 14,749 vs 211; failovers OpenAI <-> Bedrock answered both ways; Vertex AI 403 as above; Gemini 3.8 Flash and Mistral think for minutes on its question - the test gives them 10-minute timeouts; the `responses` group re-run after the sync-summary change, 11/11 the same day: Bedrock runtime 6.1 Sol reasoned at every effort - `us.` high 325 vs 162, `global.` default 307 vs 162 and xhigh (2 items) 804 vs 162 -, a plain GPT-6 Luna `createChatCompletion` with `setResponsesReasoningSummary()` and no effort answered with a 485-char summary (so through the Responses API), and summarized items went back accepted - OpenAI GPT-6 Luna 888 vs 208, Bedrock `us.openai.gpt-6.1-sol` (summary 554 chars) 361 vs 162)
- **GPT-6 (Astra)**: all sampling params restricted, `max_tokens->max_completion_tokens`, effort low..xhigh (`max`->`xhigh`, `minimal`/`none`->`low`); function tools only on the Responses API
- **GPT-5.6** (and newer minors): all sampling params restricted; effort none..xhigh (`max`->`xhigh`, `minimal`->`low`); tools on chat completions need `none`
- **GPT-5.5**: all sampling params restricted; effort none..xhigh (`max`->`xhigh`, `minimal`->`low`)
- **GPT-5.4**: sampling params, penalties and `logprobs` restricted only with reasoning - except that `logprobs` is always dropped for the dated `gpt-5.4-2026-03-05` / `gpt-5.4-mini-2026-03-17` snapshots (403 even without reasoning; the aliases and the nano snapshot accept it); effort none..xhigh
- **GPT-5.2**: sampling params, penalties and logprobs restricted only with reasoning; effort none..xhigh (`minimal`->`low`, `max`->`xhigh`)
- **GPT-5.1**: as 5.2 but effort none..high (`minimal`->`low`, `xhigh`/`max`->`high`)
- **GPT-5 / -mini / -nano**: all sampling params restricted, logprobs a 403; effort minimal..high (`none`->`minimal`, `xhigh`/`max`->`high`)
- **gpt-5-search-api**: temperature / top_p / penalties rejected EVEN at their defaults (dropped, not clamped), logprobs and reasoning_effort unknown (dropped), verbosity `medium` only; function tools unsupported - tool completions fail fast with an `OpenAIScalaClientException` (`chatToolsUnsupported`), sync and streamed
- **GPT-5.3**: no live chat model (`gpt-5.3-codex` is Responses-only); rules kept as before
- **O-series** (o1, o3, o3-mini, o4-mini): `max_tokens->max_completion_tokens`, temperature=1, top_p=1, penalties=0, logprobs dropped (403), no parallel tool calls, verbosity medium only; effort low..xhigh (`none`/`minimal`->`low`, `max`->`xhigh`)
- **Responses-only on OpenAI** (chat completions 400/404): `gpt-5-pro`, `gpt-5.2/5.4/5.5-pro`, `o1-pro`, `o3-pro`, `gpt-5.3-codex` - use the Responses API / `OpenAIResponsesChatCompletionService`
- **`stop` / `logit_bias`** (measured 2026-09-30, 37 models, raw + `OpenAIConversionsAudit`): dropped with a warning (`stopUnsupported` / `logitBiasUnsupported`) on every GPT-5.x / GPT-6 rule set (rejected with ANY effort, `none` included), `chat-latest` and `gpt-5-search-api`; the o-series drops `logit_bias` always and `stop` except on `o1` / `o3-mini` (+ dated snapshots; `stopUnsupportedOnNewerOSeries`). Bedrock's OpenAI models reject `stop` and accept-but-IGNORE `logit_bias` (a +100 bias changes nothing), so the shared canonical-id rules fit them too. The Responses adapter already warns and drops both (no such parameters there)
- **Non-reasoning models** (gpt-3.5 / 4 / 4o / 4.1) get no conversion: a `reasoning_effort` / `verbosity` there is left to the API's clear 400
- **Gemini thinking** (`gemini/service/impl/GeminiThinking`): levels for Gemini 3.x and 4 (Argon: LOW / MEDIUM / HIGH, MINIMAL a 400, assumed for the whole `gemini-4` family), the rolling aliases (`gemini-flash-latest`, `-flash-lite-latest`, `-pro-latest`) and `nano-banana-pro*`; budgets for 2.5; nothing for `gemini-2.5-flash-image`. MINIMAL is rejected by the Pro models (not 3-pro-image), 3.7 / 3.8 Flash and `gemini-flash-latest`; the 3.1 Flash image models accept only MINIMAL / HIGH; the Nano Banana models (`gemini-nano-banana-2.1`, `-3`; live 2026-12-09) MINIMAL / MEDIUM / HIGH (LOW and XHIGH 400s - LOW goes out as MINIMAL; until 2.2.0 they got no thinking config, an effort was ignored), and Nano Banana 3 refuses any output limit (400 "max_output_tokens is not supported for this model", natively and on the OpenAI endpoint; image generation is not on that endpoint for it at all) - the shared `ChatCompletionSettingsConversions.gemini(model)` drops `max_tokens` there; `GeminiThinkingAudit gemini-nano-banana-3 gemini-nano-banana-2.1` every effort OK. `gemini-omni-*` only serve the Interactions API (not usable by the adapter)
- **JSON-schema model matching** (`handleOutputJsonSchema`): exact id, `-<id>` suffix, and for OpenAI-on-Bedrock ids the canonical id (`us.openai.gpt-5.6-luna` matches `gpt-5.6-luna`); a Bedrock Anthropic id never matches its bare Claude name (Bedrock rejects `output_config.format` for 4.7+ / 5.x, and so does the mantle short form `anthropic.claude-haiku-4-5`). `enforceMode: Option[ChatCompletionResponseFormatType]` (the JSON helpers, the batch JSON helper, `ModelGuardrailSettings`; 1.5.0, replacing 1.4.0's `enforceJsonSchemaMode: Boolean` in the same position) overrides the lists: `json_schema` = native for any model, `json_object` = the schema in the prompt even for a listed one, `text` refused (`require`), None = the lists decide; live 2026-10-11 `examples/JsonEnforceModeSmokeTest` (gpt-5.4-mini, Haiku 5.5, Gemini 2.5 Flash-Lite, Jev x the three ways: 12/12). Why force `json_object`: PROMPT CACHING ON GPT-6 - GPT-6 caches a native schema as part of the prefix, so another schema on the same long prompt reads NOTHING from the cache (gpt-6-luna / gpt-6-sol, live 2026-10-11, a 3,300-token prompt: 0 cached), while the schema appended in JSON-object mode keeps the prompt cached (3,231); GPT-5.4-mini / 5.5 cached 2,816 either way (128-token blocks; GPT-6 caches to the token)
- **Meta Muse** (2026-10-13; `isMuseReasoning` / `muse`): Meta's Model API (`ChatProviderSettings.meta` = `https://api.meta.ai/v1/`, `MODEL_API_KEY` - Meta's own variable name) and OpenRouter (`ChatProviderSettings.openRouter`, `meta/` ids) serve Muse Wonder (`muse-wonder-1.0`, preview 2026-10-12) and Muse Spark (`muse-spark-1.3` / `1.2` / `1.1`, `-contributor` = the cheaper Contributor mode, prompts may train Meta's models). Live 2026-10-13 on the Meta Model API (vault key `META_MODEL_API_KEY` -> map to `MODEL_API_KEY`; docs: dev.meta.ai/llms.txt, every page as `.md`): `/v1/models` lists muse-wonder-1.0, muse-spark-1.3(-contributor), muse-spark-1.2(-contributor), muse-spark-1.1, muse-image-1.0, muse-voice-transcribe-1.0, sam-3.1; always reasoning, PRIVATELY (no reasoning text in the reply or the stream - only `usage.completion_tokens_details.reasoning_tokens`); effort `none` a 400 "Supported values: [minimal, low, medium, high, xhigh, max]" (sent as `minimal`); `max` works on Muse Wonder and ALL Muse Spark 1.3 incl. `-contributor` (the docs say the contributor lacks it - wrong), a 400 on 1.2 / 1.2-contributor / 1.1 (sent as `xhigh`); `stop`, `logit_bias`, `verbosity` 400 "is not supported", `logprobs` 400 "not supported with reasoning" - all four dropped by `muse`; `n` must be 1; `tool_choice` only "auto" (forced / required 400 "named function choices are not currently supported" - left to the API); temperature / top_p / seed / penalties / max_completion_tokens / parallel_tool_calls / service_tier accepted; strict json_schema and json_object work; errors OpenAI-shaped (401 invalid_api_key, 404 model_not_found); `x-request-id` header. `examples/meta/MuseSmokeTest target=meta` 12/12 (Muse Wonder 1.7-4 s, Spark 1.3 Contributor 2-9 s per call). OpenRouter still answers every Muse id with 403 "requires ... 18+ age confirmation" (`OpenAIScalaUnauthorizedException`) until the account confirms at openrouter.ai/settings/preferences - the user's step; the Contributor ids also need an account that allows paid model training (404 "0 endpoints ... matching your guardrail restrictions and data policy"). Live 2026-10-16 on the user's test account (age confirmed): Muse Wonder 8/9 - the typed stream failed on OpenRouter's `: OPENROUTER PROCESSING` keep-alive comment frame, which ws-client's `JsonStreamFrames.parseFrame` (1.1.2) parses as JSON ("response is not a JSON"); any OpenRouter stream of a slow model could hit it. Fixed in ws-client 1.1.3 (released the same day: comment-only and blank frames skipped on every engine, comment lines inside an event dropped, `data:` recognized only at a line start, `[DONE]` matched after trim; the default delimiter is still `\n\n`, so CRLF servers keep `framingDelimiter = "\r\n\r\n"`) - bumped here, Muse Wonder 9/9 through OpenRouter, pinned by `StreamedKeepAliveWireSpec` (client-stream; replays a recorded OpenRouter stream with 8 keep-alives, `test/resources/openrouter/`). Walkthrough `examples/meta/MuseSmokeTest [target=meta|openrouter] [models=...]`. Tencent HY4 preview (`tencent/hy4-preview`, Novita / OpenRouter; Novita direct: 403 NOT_ENOUGH_BALANCE on our key): reasons and calls tools, json_schema flaky (whitespace runs, an empty field) vs JSON-object 5/5 - deliberately NOT in `models-supporting-json-schema`; passed `MuseSmokeTest target=openrouter models=tencent/hy4-preview` (4/4) 2026-10-13.
- **Amazon Ergo 1.0** (Bedrock runtime `global.` / `us.amazon.ergo-1.0`, OpenRouter `amazon/ergo-1.0`; 2026-12-01, open
  weights, 1M context; `isAmazonErgo` / `amazonErgo`): live 2026-12-02 effort low..max (`none` / `minimal` 400s -> low),
  temperature / top_p / presence / frequency penalties only at defaults 1 / 0.99 / 0 (dropped), n > 1 a 400 (left), strict
  json_schema enforced (both profiles listed), tools incl. required, flex / priority accepted; bare id not on-demand,
  `eu.` invalid. `examples/bedrock/AmazonErgoSmokeTest` 6/6.
- **SubQ Savant** (`subq-savant-1.4` / `-latest`, `ChatProviderSettings.subq` = `https://api.subq.ai/v1/`, `SUBQ_API_KEY`;
  preview 2026-12-02, announced x.com/alex_whedon/status/2128158992551587996; docs docs.subq.ai/llms.txt, every page as
  `.md`; Vercel lists `subquadratic/subq-savant-1.4` - 403 on a free-tier team): 4M context, $0.10 / $0.50 per 1M (cached
  $0.01), text + images in. Live 2026-12-02 (raw, 30 cases): always reasons - `none` a 400 ("Thinking cannot be disabled
  for this model."; `isSubQSavant` / `subqSavant`: sent as low), minimal / medium / xhigh accepted (run as low / high /
  max); temperature only 1 (another value sent as 1 - `temperatureOneOnly`), logprobs / top_logprobs / logit_bias 400s (dropped); top_p, stop,
  n (2 choices), seed, penalties, verbosity, service_tier, parallel_tool_calls, store, `max_completion_tokens` and unknown
  fields accepted; reasoning in `message.reasoning` / `delta.reasoning`; strict json_schema enforced 3 / 3 (listed);
  tools auto / none / required / named all accepted (the docs say forced choices are unsupported; a named choice came
  back with finish_reason `stop` and the call); streams end with a usage chunk with or without `stream_options`.
- **GPT-6 healthcare variants** (`gpt-6-astra-healthcare`, `gpt-6.1-sol-healthcare`, `gpt-6.2-astra-healthcare`,
  `gpt-6.2-sol-healthcare`; listed for our org 2026-10-16 .. 11-02): live 2026-12-02 their base models' rules (`none`,
  temperature, tools-with-effort 400s; 6.2's `n` even at 1) - the tier / minor parsers already route them (the
  `-healthcare` suffix is after the tier); strict json_schema works (listed).
- **Meta Muse Ember** (`muse-ember-1.0`, OpenRouter `meta/muse-ember`; 2026-11-09, the efficient execution model of the Muse family - sub-agents, tool calls, routing; 1,048,576 context, 524,288 output, Standard mode only): the Muse rules (`isMuseReasoning` now also matches `muse-ember`; live 2026-11-11 raw: effort minimal..max, max the default, `none` / stop / logit_bias / logprobs / verbosity / n > 1 400s, tool_choice "auto" only, strict json_schema enforced, reasoning private); `examples/meta/MuseSmokeTest target=meta models=muse-ember-1.0` 9/9. **Muse Ember 1.1** (`muse-ember-1.1`, 2026-12-08, token prices 30% lower; OpenRouter only as `meta/muse-ember-1.1:free` until 2026-12-15 - not catalogued - next to the rolling `meta/muse-ember`): the same rules, raw 2026-12-09 (31 cases) identical to 1.0 plus unknown fields 400s; `MuseSmokeTest target=meta models=muse-ember-1.1` 9/9.
- **Meta Muse Spark Open** (2026-10-15, x.com/AIatMeta/status/2110779754274292212; `isMuseSparkOpen` = the id's last
  `/` segment starts with `muse-spark-open`, any case; dispatched BEFORE `isMuseReasoning`, which now excludes it): the
  open-weight Muse Spark (816B / 42B active, 1M context, text / image / video / audio in), NOT on the Meta Model API -
  Together `meta-models/Muse-Spark-Open-816B-A42B`, Fireworks `accounts/fireworks/models/muse-spark-open`, OpenRouter /
  Vercel `meta/muse-spark-open` ($1.25 / $4.25 per 1M; constants `meta_models_muse_spark_open_816b_a42b`,
  `muse_spark_open`, `openrouter_muse_spark_open`), weights on Hugging Face; not on Groq / Cerebras / Novita / Bedrock.
  Always reasons and RETURNS it (`reasoning` / `reasoning_content`; the Meta Model API's Muse keeps it private);
  stop / logit_bias / logprobs / penalties / tools incl. forced tool_choice / images work - so not the `muse` rules.
  Measured 2026-10-15 per host (22 parameter cases, raw): Fireworks - `none` 400 ("Muse Spark is a reasoning model;
  disabling thinking ...", rule: -> minimal), minimal..max fine, `verbosity` 400 "Extra inputs are not permitted"
  (dropped), n > 1 400 (left); the model's own chat template (Together, a self-served HF id) - `none` turns thinking
  OFF (5 completion tokens), `minimal` / `max` 400 "Failed to apply chat template ... Unsupported reasoning effort"
  (-> low / xhigh), `verbosity` 400 (an integer there; dropped), `json_object` answers `{}`; Vercel - every value taken,
  but strict `json_schema` NOT enforced (`{"answer": 391}` for a schema requiring `result`) - so only the Together and
  Fireworks ids are in `models-supporting-json-schema`. `museSparkOpen(model)`: Fireworks prefix -> none->minimal +
  verbosityUnsupported, `meta/` -> none->minimal (OpenRouter 400s `none` "Reasoning is mandatory for this endpoint and cannot be disabled." - live 2026-10-16; Vercel takes it but reasons anyway), else the template rules. Shared `FieldConversions.topLogprobsUnsupported` /
  `verbosityUnsupported` replaced the Muse block's private `museDrops` copy (a review finding). New preset
  `ChatProviderSettings.vercel` (`https://ai-gateway.vercel.sh/v1/`, `AI_GATEWAY_API_KEY`; docs/providers.md item 19, a
  README chat-table row). Live: `MuseSmokeTest
  target=together|fireworks|vercel` 9/9 each (launch-day latency 0.5 s - 2 min per call; Python's default user agent
  is a Cloudflare 403 "error code: 1010" on Together - the library's client is fine); `target=meta` re-run 9/9.
  `target=openrouter models=meta/muse-spark-open` 8/9 on 2026-10-16 (`none` the 400 above), 9/9 after the fix, Vercel
  re-run 9/9. Pinned by three `ModelConversionsRoutingSpec` cases.
- **MiniMax** (direct API, `ChatProviderSettings.minimax` / `minimaxChina`, `MINIMAX_API_KEY`): MiniMax-M3.1-Flash (contributed in #131, merged with our follow-up) always thinks - `reasoning_effort` low..max per the docs (`max` when omitted) - so `miniMaxFlash` (`isMiniMaxFlash`: the id's prefix) sends `none` and the unlisted `minimal` as `low` and drops `service_tier` ("does not support this field" per the docs; accepted live). MiniMax-M3 (`isMiniMaxM3`: the `MiniMax-M3` prefix but not Flash; `miniMaxM3`) writes its thinking INTO `content` as `<think>...</think>` unless `reasoning_split = true` - then `reasoning_content` + `reasoning_details` (`[{type: reasoning.text, id, format: MiniMax-response-v1, index, text}]`), sync and stream - so the conversion sends `reasoning_split: true` unless `extra_params` set it; M3 accepts every effort but `none` does not stop its thinking (86-124 reasoning tokens) - only `thinking.type = disabled` does (`enabled` a 400, "allowed: adaptive, disabled"), so `none` goes out as that unless `extra_params` set a `thinking`; n > 1 a 400 (left). Both: `stop` / `logprobs` / `top_logprobs` accepted and IGNORED (dropped with a warning), forced `tool_choice` (`required` / named) and `parallel_tool_calls = false` ignored (left), strict `json_schema` accepted but NOT enforced (`{"answer": 391}` for a schema requiring `result` / `unit`) - so neither is in `models-supporting-json-schema` (JSON-object mode, parsed right), images only as data URLs (an http URL a 400 "remote returned status 400"), temperature / top_p / penalties / seed / logit_bias / verbosity / metadata / unknown fields accepted. Flash `reasoning_split = false` and `thinking.type = disabled` are 400s (2013). Reasoning carry: Flash reads `reasoning_content` back, M3 `reasoning_content` or `reasoning_details` (raw: 667 -> 977, 653 -> 807 round-2 prompt tokens); the M3 stream has no `[DONE]`, usage only with `stream_options.include_usage`. Every M2.x id `/v1/models` still lists (M2.7, M2.5, M2.1 + `-highspeed`, M2) is a 404 "The model ... is no longer available." (2069) - `minimax_m2_7` `@deprecated`. Live 2026-11-02 (raw probes of 47 cases per model, then through the client): `examples/minimax/MiniMaxSmokeTest [china] [models=...]` 20/20 on Flash and M3 (~1-6 s per call; M3 with thinking disabled got the puzzle wrong), `ReasoningCarrySmokeTest chat` Flash 2,358 vs 596 and M3 7,969 vs 592 round-2 input tokens with vs without the carried reasoning. Raw probes from Python took ~135-270 s per call: IPv6 connects to MiniMax's CDN hang on our network (curl and the JVM, which prefers IPv4, are unaffected) - force IPv4 in raw probes. Earlier (2026-10-24, no balance) MiniMax ran its parameter checks before billing (every passing call a 402 `insufficient balance (1008)`). Pinned by `ModelConversionsRoutingSpec`, `MiniMaxWireSpec` (client-stream) and `MiniMaxMessagesWireSpec` (anthropic-client). **MiniMax-M4** (2026-12-03, open weights, 66B active / 2.74T, 1M context; OpenRouter `minimax/minimax-m4` $0.80 / $3.10; rules in `MiniMaxSettingsConversions`: none -> minimal, stop / logprobs dropped), live 2026-12-09 raw (33 cases): always thinks - `none` and `thinking.type = disabled` 400s ("requires adaptive thinking", 2013), `minimal` thinks 0 tokens on easy prompts (so `none` goes out as `minimal`); `reasoning_split = false` a 400 and true the default, so the reasoning comes as `reasoning_content` without anything sent; stop / logprobs accepted and ignored, n > 1 a 400 (left), forced tool_choice works (unlike Flash / M3), service_tier / unknown fields accepted, strict json_schema NOT enforced (not listed); reasoning carried in the tool loop. **Gateways** (`MiniMaxSettingsConversions.gateway`, 2026-12-22): OpenRouter's listing has a `reasoning` object per model - `mandatory` for M4, M3.1 Flash, M2.7 and M2.5 (so `none` is refused), efforts `low`..`max` on M4 / Flash, M3 not mandatory - so on `openRouter` / `vercel` `none` and `minimal` go out as `low` for all but M3, and nothing else is converted (other hosts serve the open weights there); NOT live-verified through a gateway (OpenRouter 402, no credits), `low` is taken by M4 on MiniMax's API and by Flash on Together.
- **Anthropic max-output table**: the LONGEST matching id wins, so the `contains`-matched table's order no longer matters
- **Mistral-hosted GLM 5.3 Flash / DeepSeek V4.1 Flash 1017** (listed 2026-10-29, 1M context, vision; raw 2026-10-29): `zai-glm-5-3-flash` takes low / high / max only (in `mistralGlmModels`), `deepseek-v4-1-flash-1017` none / low / high / xhigh / max - minimal and medium 400s (`isMistralDeepSeek` / `mistralDeepSeek`: minimal -> low, medium -> high; OpenRouter's id of the model takes every value); both enforce strict json_schema. Also listed that day: `mistral-ocr-4` (= `-4-1`, `mistral-ocr-latest`; OCR, no chat)
- **Mistral 5 Flash / Nano** (`mistral-5-flash` / `mistral-5-nano`, aliases `mistral-5-0-*`, listed 2026-12-17, 1M
  context, vision; raw 2026-12-22): always reason, effort low / high / max only (none / minimal / medium / xhigh 400s -
  `MistralSettingsConversions.mistral5`: none / minimal -> low, medium -> high, xhigh -> max), temperature other than 1
  a 400 ("controlled by reasoning_effort" - sent as 1), logprobs a 400 (dropped); stop, n, tools incl. required and
  strict json_schema (enforced, listed) work; content as thinking + text chunks. Through the client:
  `examples/mistral/MistralLarge4SmokeTest model=mistral-5-flash` / `model=mistral-5-nano` 9/9 each.
- **Mistral** (live-verified 2026-10-07, efforts re-probed 2026-11-03): Large 4 (`mistral-large-4` / `-4-0`) changed in between - it now takes `low` / `medium` / `high` only (`none`, `minimal`, `xhigh`, `max` 400s; it took only `none` / `high` on 2026-10-07, so every `none` the library sent then failed), reasons by default and cannot turn it off (`mistralLarge4`: none / minimal -> low, xhigh / max -> high; dispatched before the switch rule); the other reasoning models take `reasoning_effort` as a switch - every alias of Medium 3.5 / Small 4 (`mistral-medium*`, `magistral-*`, `mistral-small-2603` / `-latest`, `mistral-vibe-cli-*`) only `none` / `high` (`mistralSwitchReasoning`: minimal -> none, low / medium / xhigh / max -> high), Mistral-hosted GLM 5.3 (`zai-glm-5` / `-5-3` / `-latest`) only `low` / `high` / `max` (`mistralGlm`: none / minimal -> low, medium -> high, xhigh -> max; it cannot turn reasoning off); GLM 5.4 and the `glm-5-latest(-short)` aliases the same (live 2026-12-22 - 5.4 took every value on 2026-12-03; 5.2 is gone), Large 3 (`mistral-large-2512`) none (its 400 is left to the API). `mistral-large-latest` moved from Large 3 to Large 4 (live 2026-12-22: `none` / `minimal` / `xhigh` / `max` 400s), so `isLarge4` names it - `GET /v1/models` gives each id's `aliases`, re-check them when a model is released. Large 4 and GLM 5.3 reason by default. A reasoning turn's `content` is a LIST of chunks - `{"type": "thinking", "thinking": [{"type": "text", ...}]}` + `{"type": "text", ...}`, a stream delta carrying one or both - which `JsonFormats.withChunkedContent` reads into the text (`AssistantMessage` / `AssistantToolMessage` content) and, for deltas, `reasoning_content` (-> `Thinking` on the typed stream); chunks of other kinds - Mistral's `reference` citations (live 2026-10-09: Medium 3.5 / Magistral stream one as a delta of its OWN, the non-reasoning Large 3 answers `[text, reference, text]`) - ride raw in `ChunkMessageSpec.content_chunks` -> `ChatChunk.Other("content.reference", chunk)` on the typed stream, and are dropped by the sync message reads (no field for them); a list without text reads as no content - a 200 never fails on an unmodelled chunk kind (the 2026-10-08 'refuse loudly' reader killed Medium 3.5's citation streams with `error.expected.jsstring`; pinned by `MistralChunkedContentSpec` with the live `medium-3.5-citations-stream.txt`); before 2026-10-07 any reasoning answer from Mistral failed to parse. Sync responses carry no reasoning for any provider (a known limitation - `MessageConversions`' deprecation text now says so). Large 4: 512k context per `/v1/models` (1M per the docs), vision, json_schema (in `models-supporting-json-schema`), tools auto / required / named, prefix; `max_completion_tokens` is a 422; a 1 x 1 image reads as black (use a real one). Pinned by `MistralChunkedContentSpec` (recorded responses in `openai-core/src/test/resources/mistral/`) and `ModelConversionsRoutingSpec`; live walkthrough `examples/mistral/MistralLarge4SmokeTest` (all 8 passed).
- **DeepSeek V4.1 Flash 1017** (2026-10-17, open weights, MIT, 763B, image input): DeepSeek's docs (api-docs.deepseek.com/llms.txt) say `deepseek-flash` is now served by it and the retired `deepseek-v4-flash` / `-vision-exp` names are routed to it; OpenRouter `deepseek/deepseek-v4.1-flash-1017` (`openrouter_deepseek_v4_1_flash_1017`, 1M context, $0.15 / 1M): live 2026-10-17 every reasoning_effort none..max taken (`none` = 0 reasoning tokens), strict json_schema ENFORCED (listed in `models-supporting-json-schema`), json_object, stop / logit_bias / verbosity, tools, images - no conversion rules; `MuseSmokeTest target=openrouter models=deepseek/deepseek-v4.1-flash-1017` 6/6. Other releases 2026-10-14..17 (OpenRouter catalog): Reflection Beam 1.0 (501B), NVIDIA Nemotron 3.5 Super VL, Moondream 3.1, Elorian Glimpse, Xing 4.0 - not integrated; OpenAI / Anthropic / Gemini / xAI / Groq / Cerebras / Meta added nothing.
- **Groq `qwen/qwen3.8-27b` JSON** (2026-10-22, the user's report "not reliable"): Groq's docs list it under strict structured outputs, but the decoding is NOT constrained - strict / non-strict `json_schema` failed 7-9 of 20 raw calls with a 400 `json_validate_failed` whose `failed_generation` is free prose ("ⓘ Duplicate Billing Incident Logged") or broken JSON; `reasoning_effort = none`, `reasoning_format` hidden / parsed and temperature 0 made it no better (4-11 of 20), the schema in the prompt only partly (16-17 of 20); `json_object` + the schema in the prompt 66 of 66 (`gpt-oss-120b` strict 20 of 20; `qwen/qwen3.6-27b` the same as 3.8). So it left `models-supporting-json-schema` (JSON helpers: JSON-object fallback, 20 of 20 through the client vs 10 of 20 forced). This machine's IPv4 address gets Groq's 403 "Access denied. Please check your network settings." (Cloudflare) while IPv6 works - curl prefers IPv6, the JVM IPv4: run JVM probes with `-Djava.net.preferIPv6Addresses=true`.
- **Groq**: DeepSeek R1 models need `max_completion_tokens` and optional reasoning format. Groq's catalog on 2026-10-09 (12 models): `openai/gpt-oss-120b` / `-20b` / `-safeguard-20b`, `qwen/qwen3.6-27b` / `qwen3.8-27b`, `allam-2-7b`, the two prompt-guard models, two Orpheus TTS and two Whisper models - the Llama 3.3 / 4 and DeepSeek ids are gone (404), and so are `groq/compound` / `-mini` (404 `model_not_found`; constants `@deprecated` since 1.5.0, `NewModelsSmokeTest` expects the failure)

### Model ids: `Models` (2.1.0)
`domain/Models.scala` + `domain/models/*Models.scala` (the user's design, 2026-12-02; generated once from the old objects
by a script - names, ids, comments, deprecations - and maintained by hand since): every model id as a plain `String`
(the user's call after a prototype on 2.12 / 2.13 / 3.2.2 / 3.3 showed a typed value with an implicit conversion to
String breaks `Map(model -> x)`, pattern matching and untyped `Seq` / `Option`, and makes `Seq[String].contains(model)`
silently false - `Set` too on Scala 3), named `Models` (not `Model`: Gemini's `ChatRole.Model` and `gemini.domain.Model`
clash). Paths: by maker `Models.<maker>.<model>` (openai, anthropic, google, xai, mistral, deepseek, meta, perplexity,
amazon, minimax, zai, cohere, typesafe, liquid, subq, sarvam, bespoke, scaledown, microsoft); by host `Models.<host>.<model>`
(bedrock, openRouter, vercel, together, fireworks, groq, novita, cerebras, sambanova, ollama; OctoAI's `octoML` - shut
down in 2024 - has a graveyard only) and per maker `Models.<maker>.<host>`; by kind `Models.<provider>.<kind>` and `Models.<kind>.<provider>` (llm, embedding, image, video,
audio, moderation, decision, other; `Models.decision.jev` = typesafe's). Each model is written once in a trait per
provider (and, for a host, per maker) and kind, mixed into every path (a model of two kinds - only `gpt-6-luna` - is
in both traits; the second is not mixed into the provider object). Fireworks ids are complete
(`accounts/fireworks/models/...` - the old constants were bare; `yi-large` is `accounts/yi-01-ai/models/yi-large`).
The registry (`ModelRegistry`, `ModelSpec(id, providers, kinds, deprecated, of)`, `ModelKind`) is filled as the objects
initialize - `Models.spec` / `all` / `hostIds` force every object first (`loaded`); a host's spelling links to its
maker's id (`of`) where it is that id in the host's packaging (maker prefix, inference profile, `-v1:0`, Fireworks'
account path) or has its name; `hostIds(id): Map[host, Seq[id]]` (a lazy index over `Models.hostNames`; Bedrock's profiles are several; a host serving
the maker's own id - SambaNova's `MiniMax-M2.7` - is listed too),
`syntax` `.bedrock` / `.openRouter` / `.vercel` / `.together` / `.novita` / `.on(host)` return `Seq`s. Retired models' constants are apart, in `Models.<provider>.graveyard` and
`Models.<maker>.<host>.graveyard` (the user's call, 2026-12-02: they must not mix with the current ones; kept for the
record, still `@deprecated`) - the generator split each group trait into `...Models` and `...Graveyard`; the kind
objects and the kind-first index list current models only. A model SCHEDULED for retirement stays on its current path,
`@deprecated` ("Scheduled for shutdown by <maker> on <date>") with `deprecated = true`, and moves to the graveyard in the
first MINOR release after it is shut down (the user's call, 2026-12-04: the move removes the constant from its current
path - a binary break for an app built on the release before; a patch release must not move one). So `ModelSpec.deprecated`
means retired OR scheduled; `ModelSpec` has NO retirement date (the user's call, 2026-12-04: not needed) - when preparing a
minor release, grep the current traits for `Scheduled for shutdown` with a past date, check the provider's listing,
and move what is gone (a past date whose model still answers stays, its message saying so - `gemini-omni-1.1-flash`).
An id that answers as ANOTHER model (routed to a successor - Gemini 2.5 Flash / Pro, 3.5 / 3.7 Flash, 3.1 Flash Image)
counts as gone. JSON-schema support stays `models-supporting-json-schema` (configuration, not
the catalog). `ModelId` / `NonOpenAIModelId` / `DecisionModelId` are `@deprecated` since 2.1.0 and otherwise untouched
(frozen); every library, test, example and doc reference was rewritten to `Models` (`DecisionModelIdSpec` still pins
the old alias). Pinned by `ModelsSpec` (core - incl. every old constant reachable, and a reflective walk over every
object under `Models`: a graveyard id on a current path only where a host still serves it as its
maker spells it (the MiniMax M2.x ids on SambaNova - a new one fails the test), every object defining models in
`Models.loadedObjects`) and `DecisionModelsSpec` (typesafe-client).

### Domain Model Organization
Domain classes are in openai-core/src/main/scala/io/cequence/openaiscala/domain/:
- **BaseMessage** and subtypes (SystemMessage, UserMessage, AssistantMessage, etc.)
- **Models** - every model id by maker, host and kind (2.1.0; the deprecated **ModelId** / **NonOpenAIModelId** before it)
- **settings/** - Request settings classes (CreateChatCompletionSettings, JsonSchemaDef, WebSearchOptions, etc.)
- **response/** - Response types (ChatCompletionResponse, TracedBlock, etc.)
- **responsesapi/** - Responses API types (Input, Response, Output, Reasoning, etc.)
- **responsesapi/tools/** - Tool definitions (FunctionTool, FileSearchTool, WebSearchTool, ComputerUseTool, CodeInterpreterTool, ImageGenerationTool, LocalShellTool, CustomTool)
- **responsesapi/tools/mcp/** - MCP integration (MCPTool with predefined connectors for Dropbox, Gmail, Google Drive, etc.)
- **graders/** - Evaluation graders (StringGrader, PythonGrader, ScoreModelGrader, LabelModelGrader, TextSimilarityGrader, MultiGrader)
- **guardrails/** - Guardrail checks, verdicts, actions and `ModelGuardrailSettings` (the adapter + `ModelGuardrail` are in `service/guardrails/` and `service/adapter/`)
- **ChatCompletionInterceptData** / **ChatCompletionErrorInterceptData** - Adapter interception data with timing
- Tool/function calling: ChatCompletionTool, FunctionSpec, JsonSchema
- Assistant types (Assistant, Thread, Run, RunStep, etc.)
- Vector store types (VectorStore, VectorStoreFile, etc.)
- Batch processing types

### JSON Handling
JSON serialization/deserialization uses Play JSON:
- **openai-core**: `JsonFormats.scala` for core types; `domain/responsesapi/JsonFormats.scala` and `domain/responsesapi/tools/JsonFormats.scala` for Responses API; `domain/graders/JsonFormats.scala` for graders
- **anthropic-client**: `anthropic/JsonFormats.scala` for Anthropic-specific types
- **google-gemini-client**: Gemini-specific JSON formats in service impl package

When adding new domain classes, update the appropriate JsonFormats with Format instances.

**JSON schema from a case class** - `JsonSchemaReflectionHelper.jsonSchemaFor[T](dateAsNumber, explicitTypes, nullableOptions)` (trait +
companion object):
- **How:** Scala 2 uses runtime reflection (`scala-2/`, plus Scala 2's `useRuntimeMirror`); Scala 3 uses a quotes
  macro (`scala-3/`, `JsonSchemaMacros`). Both build the shared IR `service/JsonSchemaShape`, which one converter
  (`toJsonSchema`) turns into a `JsonSchema`, so the versions cannot drift - `JsonSchemaDerivationSpec` runs on both.
- **Types:** primitives / boxed / `BigInt` / `BigDecimal` / UUID / `java.time` (temporals, `Duration`, `Period`,
  `ZoneId`) / Scala `Duration` / `URI` / `URL` / `Locale` / `Currency` / `File` / `Path` (strings), `java.util.Date`
  (string, or a number); `Option` / `java.util.Optional` = REQUIRED and nullable (since 2026-11-03, a peer project's ask:
  `JsonSchema.Nullable(inner)` = `AnyOf(Seq(<inner without its description>, Null()), <its description>)` - an
  object with `apply` / `unapply` over the general `JsonSchema.AnyOf(schemas, description)` (the user's call: model
  JSON Schema's `anyOf`, not a one-off), written `{"anyOf": [...], "description"}`; `JsonSchema` = `Typed` (the seven
  one-type cases, which carry `type` - moved off the base trait, a union has none) | `AnyOf`; the reader keeps `anyOf`
  as written and turns a `type` array into a union (an enum's values split by type, a nullable enum's null dropped);
  `JsonSchema.Nullable(x)` never nests (a union gets a `Null` branch); `nullableOptions = false` = the old shape, not
  required; an `explicitTypes` schema of an Option field is wrapped too; enums stay `string` + `enum`, no anyOf). Why
  anyOf (raw probes 2026-11-03, strict json_schema, null and non-null answers
  per string / enum / object / array / integer): accepted and honoured by OpenAI, Anthropic, Gemini's OpenAI endpoint,
  Mistral, Groq, Fireworks, Together, Cerebras, xAI, Meta; `"type": [t, "null"]` + an enum is a 400 on Anthropic
  ("Enum value 'F' does not match declared type"), and an enum WITHOUT null under it forces a value on OpenAI, Groq,
  Fireworks, Cerebras, xAI; OpenAPI's `nullable: true` is a 400 on Anthropic / Cerebras and ignored (no nulls) by
  OpenAI, Fireworks, Together, xAI, Meta. Gemini / Vertex AI adapters map the nullable form to `nullable: true` (Gemini
  answered a `{"type": "NULL"}` anyOf branch with "" / "None") and any other union to their own `anyOf` (+ `type`
  `TYPE_UNSPECIFIED`, `nullable` for a Null branch; Gemini live: objects and string | integer right; Vertex AI only
  unit-tested - `ToVertexAIGenerationConfigSpec`, no access), Anthropic's `dropNumericBounds`,
  `setAdditionalPropertiesToFalse`, `strictCompatible` (an Option no longer makes the inferred schema non-strict) and
  the token counter (`A | B`) walk into it, the TypeSafe planner unwraps the nullable form and refuses any other union (`SchemaQuestions.nonNull`; a null enum
  value is dropped only when the type allows null). The chat completions body's strict schema goes through
  `OpenAIChatCompletionExtra.toStrictSchema` (the body maker had a copy of it that, like it, closed only objects
  reached through objects - an object in `anyOf` stayed open: OpenAI / Groq / Cerebras 400 "additionalProperties is
  required"). Live: `examples/DerivedSchemaSmokeTest [only=...]` (inferred `LineChanges` with Options / a sealed enum /
  an ignored field, native json_schema forced, plus a strict union of a circle and a square object per LLM; Jev a
  `Triage`) 17/17 2026-11-03 - OpenAI chat + Responses, Claude API,
  Bedrock `global.` Haiku 5.5, Gemini 2.5 Flash (Flash-Lite filled a nullable object with "unknown" 2 of 3 times, raw
  too), Groq (`-Djava.net.preferIPv6Addresses=true`), Cerebras, Mistral Large 4, Jev. TOOLS differ (provider matrix
  2026-11-03, `examples/DerivedSchemaProvidersTest [only=...] [groups=json,fallback,tools,tools-strict,union,decide]`,
  23 providers): in NON-strict tool parameters Cerebras / Together gpt-oss sent a nullable object as a string and
  Meta Muse top-level nullable parameters as "null" - so a non-strict
  `FunctionTool` goes through `JsonSchema.optionalFields` (required nullable -> optional inner, the old form) ONLY with those
  presets (`ProviderSettings.toolConversion` = `ToolConversions.optionalFields` on `cerebras` / `togetherAI` / `meta` -
  6 calls per form: optional 6/6 there vs anyOf 3/1/3; elsewhere anyOf wins: Groq 6 vs 1 (its validator 400s a null
  for an optional field), Fireworks 6 vs 0, xAI 6 vs 4, Mistral 6 vs 5, OpenAI 6/6 - so it must follow the HOST: Groq
  and Together serve the same `openai/gpt-oss-120b`), and the chat body sends a strict one through `toStrictSchema` (closed - it was sent
  open, a 400 on OpenAI / Cerebras / Meta); Gemini gets tool parameters as `FunctionDeclaration.parametersJsonSchema` (JSON Schema, anyOf
  kept): 24/24 nulls right on 2.5 Flash / 2.5 Flash-Lite / 3.8 Flash / flash-latest vs the OpenAPI `nullable` form
  0/3 on Flash-Lite and 2/3 on 2.5 Flash, the not-required form worse still (3.x filled every field); responses keep
  `responseSchema` (both forms 24/24). Gemini function-call args used to lose their nulls (ws-client's
  `StringAnyMapFormat` reads null as ""): read with a null-keeping format now (`nullKeepingMapFormat`). Any Scala or
  Java `Iterable` / `Array` = array;
  a value class (`extends AnyVal`) = its underlying type, as `Json.valueFormat` writes it; `Map[String, V]` /
  `java.util.Map` = an open object (`additionalProperties: true`, the value type not expressed - OpenAI's strict mode
  closes every object, so a map needs `strict = false`; the TypeSafe planner refuses it as "an object without
  properties"); type params resolved; decoded field names. (Value classes, maps, Java collections / `Optional` and the
  extra string types since 2026-10-09 - a value class used to derive as an object `{value}`.)
- **Enums:** `Enumeration` / Java enum / Scala 3 `enum` keep declaration order; sealed case objects keep it too when
  each level's direct subclasses share one non-package owner (`JsonSchemaShape.sealedEnumShape(options, ordered)`):
  Scala 2 reads the owner's `typeSignature.decls.sorted` (runtime-pickled declaration order; the pickled sealed
  CHILDREN list is sorted by name, so `knownDirectSubclasses` cannot give it), Scala 3 keeps `children` (declaration
  order) under the SAME rule - so top-level case objects of a package are sorted by `toString` on both versions.
  Until 2026-11-03 every sealed enum was sorted. `@JsonSchemaDescription` on a case object or Scala 3 enum case
  (`EnumShape.descriptions`) is appended to the field's description as "- value: description" lines. A JSON
  schema enum has no place for value descriptions, so this is the only route; for a `Seq` of an enum the lines
  go on the array's description. The TypeSafe planner splits them back out (`JsonSchemaShape.splitValueDescriptions`):
  a choice gets them as its per-option `criteria`, each multi-select option's question only its own line (every
  option carrying every line grew as N^2 - ~40 described options would fill Jev's 32k input). Live 2026-10-04
  (`TypeSafeTypedDecision`): descriptions sharpened the answers (Login 95 -> 99%, Sales 96 -> 100%); 2026-10-06 the
  split layout gave the same answers (teams 100%, topics within 1-8 points) for ~47 fewer input tokens per call
  at 3 options (522 vs 569).
- **Annotations:** `domain/JsonSchemaAnnotations` - `@JsonSchemaDescription` (class or field),
  `@JsonSchemaRange(min, max)` (an integer gets ceil / floor; it also applies to a numeric collection's items) and
  `@JsonSchemaIgnore` (a field left out; refused unless an `Option` or with a default - Scala 2 `isParamWithDefault`,
  Scala 3 `Flags.HasDefault` on the constructor param).
- **Leftover:** the Scala 2 / 3 `service/ReflectionUtil` objects (public in 1.4.0) lost their last user to the IR
  rewrite - `@deprecated` since 1.5.0, to be removed later.
- **Refusals:** an `Either` (not derived as an `anyOf` - Play JSON has no standard form for it; a `JsonSchemaOf` of your own with a `JsonSchema.AnyOf` can describe one), a tuple, a sealed hierarchy with case classes, or a recursive type. Scala 2 throws
  `OpenAIScalaClientException`; Scala 3 fails at compile time (tested with `typeCheckErrors`). Not refused: an
  `Enumeration` whose values cannot be reached (declared in a class, a generic `E#Value`) or a Java enum the mirror's
  class loader cannot see stays a plain string, as 1.4.0 derived it; Scala 2 names case objects it cannot reach
  (declared in a class) by their names.
- **Scala 3 macro gotcha:** never select a member on a spliced tree. `${x}.toString` fails for a `toString` declared
  without parentheses, and `${cls}.getEnumConstants` fails to re-type, so read values through plain helpers
  (`JsonSchemaShape.javaEnumValues` / `enumerationValues`, `String.valueOf`).
- **Live:** `examples/CreateChatCompletionJsonForCaseClass` (now cross-version) passed with strict structured output
  on gpt-5.4-mini on 2.13 and 3 (2026-10-02).
- **`JsonSchemaOf[T]`** (`service/JsonSchemaOf`): the schema of a type for APIs that need one per type. The
  instance is derived per version (`JsonSchemaOfDerivation`: Scala 2 `implicit def derived[T: TypeTag]`, Scala 3
  `inline given derived[T]` - a compile error for an unsupported type). A local instance
  (`JsonSchemaOf.instance(schema)`) wins over the derived one on both versions. `name: Option[String]` (2026-10-12):
  derived instances carry the type's simple name, `JsonSchemaOf.instance(name, schema)` sets one.
- **Inferred by the JSON helpers** (2026-10-12, the user's ask): `createChatCompletionWithJSON[T]`
  / `...FullResponse[T]` / `createChatCompletionBatchWithJSON[T]` take `[T: Format: InferredJsonSchema]` (a context bound
  added since 1.5.0 - a binary break, so the next release is 1.6.0) and, when `settings.jsonSchema` is None, ask with
  `InferredJsonSchema[T].jsonSchemaDef` (`service/InferredJsonSchema`): `T`'s `JsonSchemaOf` (own instance or derived),
  named after the type (`schemaName`: `[^a-zA-Z0-9_-]` -> `_`, 64 chars, else `response`), `strict` only when
  `strictCompatible` (all fields required, no `additionalProperties: true` - an `Option` or `Map` field makes it false),
  and ONLY for an object root with fields (OpenAI wants an object; arrays / strings / maps / enums infer nothing). The
  settings' own schema always wins. Instances by priority: `jsonValue[T <: JsValue]` = none (the object itself - a
  `JsObject` would otherwise derive as a case class with its internal map) > Scala 2 `inferred(implicit JsonSchemaOf[T])`
  (runtime derivation in a `Try`, a failure = none) > `absent` (an abstract `T` without a TypeTag). Scala 3 has its own
  macro, `InferredJsonSchemaMacros`, because a `report.errorAndAbort` inside an inline given is a HARD compile error even
  when a lower-priority given exists (probed 2026-10-12 on 3.2.2 - no fallback): it skips JsValue types, looks for an own
  instance with `Implicits.search` ignoring the `derived` given (its tree is not spliced, so it never expands), else
  uses `JsonSchemaMacros.softShapeOf` (the same derivation, unsupported types -> None via an internal exception instead
  of the abort that `shapeOfImpl` still reports). Generic callers pass it on with a context bound; `InferredJsonSchema.none`
  as a local implicit opts out. Pinned by `InferredJsonSchemaSpec` (both versions, incl. an `Either` field and a sealed
  hierarchy that must still compile on 3) and a batch case; live 2026-10-12 `examples/CreateChatCompletionJsonInferredSchema`
  6/6 on 2.13 and 3 (gpt-5.4-mini strict `Triage` + non-strict `City` with an Option + a schema-less `JsObject`, Haiku 5.5,
  Gemini 2.5 Flash-Lite, Jev).

### Configuration
Configuration uses Typesafe Config with defaults in `openai-scala-client.conf`:
- API keys via env vars: `OPENAI_SCALA_CLIENT_API_KEY`, `OPENAI_SCALA_CLIENT_ORG_ID`
- Provider-specific keys: `ANTHROPIC_API_KEY`, `ANTHROPIC_AUTH_TOKEN`, `CLAUDE_CODE_OAUTH_TOKEN_ALTERNATIVE`, `CLAUDE_CODE_OAUTH_TOKEN`, `VERTEXAI_PROJECT_ID`, `GOOGLE_API_KEY`, etc.
- Timeout settings: `requestTimeoutSec`, `readTimeoutSec`, `connectTimeoutSec`, `pooledConnectionIdleTimeoutSec`
- `models-supporting-json-schema` - List of models that support JSON schema structured output (GPT-5.x, GPT-4.x, O-series, Claude, Gemini, Grok, etc.)
- `reasoning-effort-thinking-budget-mapping` - Maps reasoning effort levels (none/minimal/low/medium/high) to provider-specific thinking budgets (Gemini thinking_budget tokens, Anthropic budget_tokens)

## Development Workflow

1. **Before committing**: Run `sbt formatCode` to auto-format code
2. **Before pushing**: Run `sbt validateCode` to ensure CI will pass
3. **When adding features**: Add examples in openai-examples module and document them on the matching `docs/` page (the README is only the index)
4. **When changing domain**: Update the appropriate JsonFormats.scala with JSON codecs
5. **When adding provider support**: Create new client module following anthropic-client pattern
6. **When adding new models**: add the constant to `Models` - its maker's group trait in `openai-core/.../domain/models/<Maker>Models.scala` (a host's spelling in the host's file, in the trait of its maker, `of = Some(<maker id>)` when the maker's model is in the catalog; a new kind or provider also needs its trait mixed into `domain/Models.scala`, the `loaded` list and the kind-first index) - NOT to the deprecated `ModelId` / `NonOpenAIModelId` / `DecisionModelId` (frozen since 2.1.0); a model scheduled for retirement gets `@deprecated` and `deprecated = true` in place and moves to its `...Graveyard` trait once shut down, in the next minor release (see Model ids above). Then add to `models-supporting-json-schema` in config if JSON schema is supported, add parameter conversions in `ChatCompletionSettingsConversions` if needed, and add the model prefix handling in `OpenAIChatCompletionServiceImpl`

## Ownership

This codebase is yours: what it's for and how it's built are your call, and you'll keep building on it. You are responsible for it - its correctness, its design, its public API and the state you leave it in.

## Scala Style - Pragmatic Principles

Readable, pragmatic Scala: plain OO (traits, classes, encapsulation) where it models the problem, plain FP (immutable data, pure functions, `Option` / `Either` / `Try`, collection combinators) where it reads well. Every abstraction must pay for itself - no monoid / type-class towers, no tagless-final `F[_]`, no transformer stacks, no symbolic operators. Project rules (the sections above and below) win where they are more specific. Shared with ws-client, whose CLAUDE.md has the same section (2026-11-12).

**Design**
- Least power: a plain method or function, then a case class, a sealed trait, a class, a trait hierarchy - an implicit or type class last. Generalize only for a second real use.
- Decompose by the axis of change: a closed set of alternatives is a sealed trait matched exhaustively (no `case _` on our own sealed types); an open set of implementations (providers, adapters, guardrails, decision hosts) is a trait with dynamic dispatch.
- Small single-concern traits, concrete classes at the leaves, composition and constructor parameters over inheritance and cake wiring; abstract members are `def`s.
- Immutable data, pure decision logic (parsing, framing, parameter conversions, error classification); I/O, clocks, logging and mutation at the edges. Mutable state is private and its owning thread or lock is stated. While-loops / arrays / `null` only on inherently hot paths (framers, SSE decoding), encapsulated and commented.
- Data: `final case class` for plain data (new ones; the published domain classes stay as they are); `Option`, never null fields; covariant producer types.
- Reuse before writing: core helpers first (`RetryEngine`, `FutureHelpers`, `PathSegment`, `ServerSentEvents`, `StreamingConsts`, `ChatChunks`, `QuotedText`, `ResponseHeaders`, ...); logic a second provider module needs moves to core.

**Library API** - everything public is a binary-compatibility obligation after a release
- Smallest surface: helpers `private` / `private[openaiscala]`; explicit result types on public / protected members and implicits; public parameter names are API.
- Within a release line never change a published signature in place: add an overload / forwarder, `@deprecated` with the upcoming release as `since`. A break (a new case-class field, a new abstract method, a new factory parameter) makes the next release a minor one and goes into the CHANGELOG's upgrade notes - compare the published jars' public signatures with `javap`.
- Scaladoc opens with a one-sentence summary; extension points state implementer obligations (thread safety, ownership / `close()`, call-once). Comments say why, not what.

**Errors and concurrency**
- `Option` for absence, `Either` / a small sealed result for outcomes callers branch on, a failed `Future` (or stream) with an `OpenAIScalaClientException` subclass - or the provider's native hierarchy - for transport / HTTP failures; no sentinels.
- A `Future`-returning method never throws synchronously (`Future.failed`, or build the request inside the future - `PathSegment.inFuture` / `inSource`). The documented exception: request checks that are `IllegalArgumentException`s by contract (`systemOne`).
- Catch `NonFatal(e)` or specific types - `case e: Throwable` only to rethrow unchanged. `Option(javaValue)`, never `Some(javaValue)`; no unguarded `.get` / `.head` / `.reduce`.
- Take an implicit `ExecutionContext` (never `global` in library code); never block in a future or callback (`blocking {}` or a dedicated pool); `Await` only in tests and examples. A `Promise` only to bridge callback APIs and timers. Deadlines with `System.nanoTime`.
- One synchronization strategy per piece of state; never call foreign code (user callbacks, listeners, guardrails) while holding a lock.
- Implicits only for ambient context (`ExecutionContext`, `AsyncScheduler`, `RetrySettings`); domain values (settings, providers, engines) stay explicit; implicit conversions / extension classes only in opt-in objects imported by name (`OpenAIStreamedServiceImplicits`, the `...SettingsOps`).

**Code shape**
- Expressions over statements; a combinator chain of more than about 3 steps gets a named intermediate; `for` for nested flatMaps; a plain `match` / local loop over a clever fold.
- No `return` inside a lambda or callback; `@tailrec` on intended tail recursion.
- Shared sources stay Scala-2 syntax Scala 3 accepts (no `given` / `using` / `enum` / `extension`); version-specific code lives in `scala-2` / `scala-3` dirs.
- Naming: no `get` prefix on our own accessors (service methods keep the OpenAI endpoint names); `()` on side-effecting zero-arg methods; words, not symbols; public names must not clash with Akka / Pekko / ZIO / fs2 names a user imports next to ours.
- Tests: intercept the most specific exception; synchronize with latches / bounded waits (a sleep only to open a race window); behavior every provider or backend shares is one shared spec.

Distilled (2026-11) from the Scala Style Guide, the Scala 3 Book, "Binary Compatibility for Library Authors", Effective Scala, the Databricks Scala Style Guide, Li Haoyi's "Strategic Scala Style" and Odersky's "Lean Scala".

## Testing Strategy

- Unit tests use ScalaTest with ScalaMock
- The suite needs no API key (since 2026-10-11): openai-client's TEST copy of `openai-scala-client.conf` reads it as optional (`${?OPENAI_SCALA_CLIENT_API_KEY}`, like the main copy). It used to require it, and a core test running on a pool thread created by another module's tests loads that copy through the thread's context classloader (`HasOpenAIConfig`) - with the variable unset, as in CI, 17 `ModelGuardrailSpec` and 3 `GuardrailOnDecisionModelSpec` cases failed with `UnresolvedSubstitution`, or passed, depending on thread scheduling (one CI run passed, the next failed). A missing key still fails clearly where a service is built (`OpenAIServiceFactoryHelper`)
- Every module with tests has `src/test/resources/logback-test.xml` at WARN (added 2026-10-11). Without it logback logs at DEBUG and ws-client's engine logs each stream frame WHOLE ("Unmarshalling JSON: data: ..."): the large-frame wire specs (3-5 MiB frames, added 2026-10-06) produced a 5.2 MB log line that GitHub's runner took ~4.5 h to process, so every CI Build & Test job from 2026-10-06 to 2026-10-11 ran into the 6-hour limit and was cancelled (Validate Code passed) - never reproducible locally. Keep test logging at WARN; a test that needs a logger's output attaches its own appender.
- Test support on 2.x is the unpublished `openai-testkit` (`testkit`; a `Test` dependency of core,
  client(-stream), zio and the provider modules; it registers no engine): `TestEngines.streaming()` / `plain()` resolve
  an engine like the library does (`-Dws-client.engine=<id>` picks one, else the highest priority on the test
  classpath - jdk by default, zio-http in the zio module's tests, which have it as a test dependency on every Scala
  version since ws-client 1.3.0);
  `StreamSpecSupport` (`runStream` / `runStreamFailure` / `runStreamTake` / `runStreamDrain` /
  `runStreamCounted` - the last also counts the `Flow.Publisher` bridges the run built, via ws-client's
  `StreamDiagnostics.counted`) runs a stream through the `StreamRunner` chosen with `-Dopenai.test.consumer`
  (`neutral`, the default; the matrix projects register `akka` / `pekko` / `zio` / `fs2` runners via `ServiceLoader`);
  with `-Dopenai.test.expectedBridges=<n>` every such run also asserts its bridge count. Wire specs take their engine
  from `TestEngines` (a spec pinning one backend names it, e.g. zio-http) and run EVERY stream through
  `StreamSpecSupport` (since 2026-11-12: ~140 call sites in 43 specs, more through local helpers - a direct `.runToSeq` would always run neutral and
  escape the matrix); no spec builds an ActorSystem or uses Akka's TestKit.
- **Engine x consumer matrix** (unpublished projects under `openai-matrix/`, `test->test` on core,
  client-stream and the provider modules, so they RUN ALL THEIR SPECS in a forked JVM): `matrix_akka`
  (play-akka-stream engine, Akka consumer, 0 bridges asserted on every run; 2.12 / 2.13 / 3.2.2), `matrix_pekko`
  (play-pekko-stream, Pekko, 0; 2.13), `matrix_zio` (zio-http, ZIO, 0; also openai-zio's specs; 2.12 / 2.13 / 3.3),
  `matrix_fs2` (jdk, fs2, no expectation - one bridge per HTTP response; 2.12 / 2.13), `matrix_nostream` (sttp +
  play-akka: the capability error, sync calls, buffered binary-safe downloads). Each has its own bridge-count spec
  (`BridgeCounts*Spec`: the engine's own stream 0, jdk into a native consumer 1 per response, the Claude agent's hub
  1). A spec whose stream legitimately bridges overrides `expectedBridges` with a comment (only the Claude agent's
  hot hub); a matrix failure is a library or engine finding, never a reason to weaken a spec. First run
  (2026-11-12) found: the managed-agent adapter's POST racing its SSE subscription (Play WS engine), the Claude agent's
  readiness race, and three zio-http engine defects reported to ws-client - repeated request headers collapsed to the
  last one (Anthropic's betas; fixed in ws-client 1.2.1), path sub-delimiters re-encoded and an endpoint-string query
  re-encoded (`%20` as `+`; both a zio-http limitation, pending on zio-http via `EngineDefects`).
- Convention specs (openai-core tests) scan the main sources: `NoBackendImportsConventionSpec` - no Akka, Pekko, fs2,
  ZIO or Play WS import (nor `PlayJsonUtil`) in openai-core, -client and -client-stream (its `portedModules`);
  `StreamErrorMappingConventionSpec` - every engine-level stream call is followed by `.mapError(mapHttpStatusErrors)`
  (see Creating a Service).
- 2.0 stream semantics: `ColdStreamsWireSpec` (client-stream) pins against a local server that building a stream
  sends nothing, every run is a new request and a never-run stream sends nothing, that the neutral consumer runs a
  jdk-engine stream without a bridge, and that downloads are binary-safe (every byte value; a missing file `None`).
  The ZIO module: `OpenAIServiceZIOWireSpec`, `ProviderServicesZIOWireSpec`, `ToolApprovalZIOSpec`, and
  `ZioHttpNativeRoundTripSpec` (every Scala line - zio-http has a Scala 3 artifact since ws-client 1.3.0): the
  ZIO view on the zio-http engine streams typed chunks and download bytes with no bridge;
  `ZioHttpNativeCallsSpec` / `ZioHttpNativeProvidersSpec`: plain calls with no bridge (see `AsyncCall` below).
- **Scala 3 consumer check** (`it/scala3-consumer`, a separate sbt build; CI job "Scala 3 Consumer"): `run.sh`
  publishes the Scala 3 artifacts to a private Ivy home (never `~/.ivy2/local`), then compiles the migration guide's
  "after" snippets with `-feature -Werror` - Akka on Scala 3.2.2, Pekko / fs2 / ZIO on 3.3 - and runs a stream per
  consumer against a local server (bridges: Akka / Pekko 0, fs2 on jdk 1, ZIO on zio-http 0 - a stream and a plain call). Keep its snippet copies in step with
  `docs/migration-2.0.md`.
- **Formal verification** (since 2.1.0, the user's ask 2026-12-02; layout and conventions copied from ws-client's
  `formal/`; user docs `docs/verification.md`; CI job "Formal Verification"):
  - `formal/tla/` - PlusCal specs of concurrent designs, `check.sh [--fetch] [name...]` (TLC; the tools jar pinned by
    SHA-256 into `target/`; each config's expected outcome in the script's table - `ok`, `invariant:<Name>`,
    `deadlock`; mutants `mutants/*.patch`, one seeded bug each, must be rejected; a superseded design is kept as a
    configuration that must fail). `ObserveStream.tla` (the observe adapter's stream: `AtMostOne`,
    `ObservationDelivered`, `Truthful`, `ObservedBeforeEnd`; `ObserveStreamInterruptible` = the pre-fix design) and
    `ManagedAgentTurn.tla` (subscription / POST / pause / cleanup of a typed-stream turn, new and resumed).
  - `formal/lean/` - Lean 4.24.0, core only (no Mathlib: no `set`, use `generalize`; `'/' :: a ++ b` parses as
    `('/' :: a) ++ b`), `check.sh` (no `sorry`, `Axioms.lean`'s theorems on the standard three axioms only).
    `QuotedText` (`quote_tags_exact` etc.), `PathSegment` (`percentDecode_segment`, `segment_confined`,
    `segment_not_dot`), `QuestionName` (`questionName_injective`). The models are HAND-WRITTEN (unlike ws-client's
    extracted ones), tied to the code by `sbt leanConformance` (openai-verification, unpublished, 2.13 only, forked;
    `Conformance.lean` is the Lean half; add a piece on both sides) and by the pins.
  - `formal/pins.txt` + `project/FormalPins.scala` (scalameta): `sbt formalPins` fails when a modelled Scala member's
    tokens changed (white space / comments ignored) - re-read the model, then `sbt "formalPins --pin"`. A change to
    `QuotedText`, `PathSegment`, `questionName`, `ChatCompletionObserving` or the managed-agent turn must keep its
    model in step.
  - Found by it (2026-12-02): `QuotedText.defuse` let a defused tag join the text around it into a new tag (a guardrail
    bypass, released in 2.0.x / 1.7.x; fixed - every tag START is defused); the observe adapter lost a stream's
    observation when the consumer stopped during the observer (unreleased; fixed - `guaranteeCase` hook, pinned by a
    `ZioHttpNativeProvidersSpec` case).
- Integration tests require API keys set as environment variables
- Use `testOnly` for focused test runs during development
- CI runs full test suite across all Scala versions with coverage reporting

## Common Patterns

### Creating a Service
```scala
implicit val ec = ExecutionContext.global

val service = OpenAIServiceFactory() // uses env vars
// or
val service = OpenAIServiceFactory(apiKey = "sk-...")
```

Since the ws-client 1.0 engine-discovery migration (`io.cequence:ws-client-*`, a real Maven
Central release since 2026-07 - no longer a SNAPSHOT; 1.1.5 on the `1.7.x`
branch, 1.2.2 for 2.0.x, 1.3.1 for 2.1.0, 1.4.0 on master - 1.2.0 (2026-11-12) shipped one class built for Java 17, failing on JDK 11, fixed in 1.2.1 (2026-11-13) - see
`project/Dependencies.scala`), EACH service created via the plain factories owns a
private engine, discovered on the classpath (`WSClientEngineRegistry`; `.outputStreamed(...)` for
streamed services). On 2.x that is the JDK engine unless another one is on the
classpath: no actor system, a `java.net.http` client on the global `ExecutionContext`. A
discovery-created Akka / Pekko engine owns a daemon-threaded ActorSystem (in 1.x every plain
service had one, created eagerly, ~10 threads; daemon so a leaked service cannot block JVM exit).
`service.close()` closes the HTTP client and that system. Build services ONCE and
share the service instance - do NOT construct services per request. A caller-supplied
Materializer is no longer accepted (or needed) by the factories. Timeouts are client-level:
they ride in `TransportSettings` (factories take `timeouts: Option[Timeouts]`), NOT in
`WsRequestContext` (which since ws-client 1.0 carries only per-request data: authHeaders,
extraParams).

**Streamed errors (ws-client 1.1.1+).** A non-2xx answer to a streamed request fails the stream
with a structured `CequenceWSHttpStatusException(statusCode, body)` - it is NOT emitted as
stream data. Since 1.1.2 a transport failure of a Play stream keeps its cause and is classified
along the cause chain (a wrapped timeout -> `CequenceWSTimeoutException`, an unknown host ->
`CequenceWSUnknownHostException`; ws-client's `StreamFailures`). Since 1.1.3 comment-only and blank SSE frames
(OpenRouter's `: OPENROUTER PROCESSING` keep-alives) are skipped instead of failing the stream (`StreamedKeepAliveWireSpec`). Since 1.1.4 (2026-10-25) the Play engines keep no cookie jar (one store per engine leaked a provider's `Set-Cookie` to every service on a shared engine), never follow redirects, cap decompressed responses at 256 MiB, and stream incrementally on Scala 3. Since 1.1.5 (2026-11-05) the Play engines percent-encode query parameter keys and values (they went out verbatim - a `#` cut the query off, `&` / `=` split a value, `+` read as a space; a query written into the endpoint string is still sent byte for byte, which Bedrock batch's SigV4-signed list query relies on), fail a proxy's non-200 reply to CONNECT, `asSafe` errors carry a bounded excerpt of the mismatching JSON (the whole value pretty-printed twice could exhaust the heap); its json-repair change (a valid JSON value decoded with `Json.parse`) does not touch the JSON helpers, which call `Json.parse` first and repair only what it refuses. Live 2026-11-06 on 1.1.5: `ProviderConnectivitySmokeTest` 22 targets without a TLS / connection failure (only account errors: Novita balance, SambaNova key, an OpenRouter free model's upstream 429), Bedrock batch listing paged with a `nextToken` holding `+` / `/` / `=` and `nameContains = a+b` (signature accepted), Gemini's model list paged by one (tokens ending in `=`), five decision hosts answered. Every streamed service extends `ClassifiedStreamingWSClient` (openai-core) and
streams through its SERVICE-level `execJsonStream` / `execRawStream(endPoint, ...)` (ws-client's
`WSClientWithEngineAsyncStreamingBase` on 2.x, returning `AsyncStream`s;
`WSClientWithEngineOutputStreamingBase` in 1.x), which route that failure through the service's
`handleErrorCodes` (`mapHttpStatusErrors`); free-form JSON bodies go in as `Param.Raw(name)`.
Do NOT call `engine.execJsonAsyncStream(site, ...)` (1.x: `engine.execJsonStream(site, ...)`) directly - it fails with the UNCLASSIFIED
exception that `Retryable` ignores; `StreamErrorMappingConventionSpec` (openai-core tests) scans
every module's main sources and fails on an engine-level stream call (the `AsyncStream` and
`Flow.Publisher` variants and the pre-2.0 names) not followed by
`.mapError(mapHttpStatusErrors)`. An `{"error": ...}` frame inside a 200 stream (e.g. a
mid-stream `overloaded_error` / `server_error` / Gemini `UNAVAILABLE`) goes through
`inBandStreamError`, which reads the status from the frame's numeric `code`, Google `status` or
OpenAI / Anthropic `type` (`InBandStreamErrors`) and classifies it like that HTTP status. An
OpenAI adapter over a native service must also repack errors raised DURING its streams
(`.mapError(toOpenAIException)` - Anthropic and Gemini `impl` package objects), not just the
setup future. Pinned against a local server by `StreamedHttpErrorsWireSpec` (OpenAI),
`AnthropicStreamedHttpErrorsWireSpec` (incl. Managed Agents session events),
`GeminiStreamedHttpErrorsWireSpec` and `SonarAgentWireSpec` (Perplexity). Vertex AI chat never
touches ws-client (Google SDK, gRPC): its failures are classified by canonical status in
`vertexai/service/impl/VertexAIErrors` (also used by the batch-prediction REST service's
`handleErrorCodes` via `error.status`, falling back to the shared `OpenAIErrorCodes` HTTP policy in openai-core) and pinned end
to end by `VertexAIStreamedErrorsSpec`, which drives the real SDK over a scripted
`PredictionServiceStub` (`VertexAI.Builder.setPredictionClientSupplier`).

**Engines (2.x).** The library references no stream or HTTP backend - no Akka, Pekko,
fs2, ZIO or Play WS import in a library module's main source, openai-zio aside (`NoBackendImportsConventionSpec`
pins it for core / client / client-stream) - so any ws-client engine works. ws-client picks it: an explicit engine id
(`WSClientEngineRegistry(TransportSettings(), Some("play-pekko"))`), else the config key / system
property `ws-client.engine`, else the highest priority on the classpath (a tie is an error) -
`play-pekko-stream` 21, `play-pekko` 20, `pekko-http` 15, `play-akka-stream` 11, `play-akka` 10,
`zio-http` 7, `sttp` 5, `jdk` 0 (always present, via openai-core). Streamed services need an engine
with output streaming (`WSClientOutputStreamCore`: jdk, zio-http, play-akka-stream,
play-pekko-stream, pekko-http): `WSClientEngineRegistry.outputStreamed(settings, engineId)` picks the
highest-priority one that streams (with play-akka and jdk on one classpath, streams run on jdk),
the streamed factories' `withEngine` / `customEngineInstance` (also under `.withStreaming`) fail fast on an engine without it
(`StreamingEngines.require`, naming the streaming and non-streaming engines), and the streaming
provider factories' `withEngine` (Anthropic, Gemini, Sonar) take `WSClientEngine with
WSClientOutputStreamCore` (TypeSafe's, no streams, any `WSClientEngine`). Consumers run the
`AsyncStream`s as they like (see Streaming Support); with the engine of their library
(play-akka-stream for Akka, play-pekko-stream / pekko-http for Pekko, zio-http for ZIO) a stream
converted to that library's type is the engine's own stream - no bridge. Akka and Pekko ws-client
artifacts must not share a classpath (ws-client warns, or fails with
`ws-client.strict-classpath = true`). `StreamedEngineRegistry` (ws-client-core-akka / -pekko,
typed Akka / Pekko engines) is no longer needed here. User docs: `docs/http-engine.md`.
History: 1.x hard-wired Akka Streams - `Source[T, akka.NotUsed]` streams and the Akka-flavoured
ws-client artifacts (`ws-client-core-akka`, `ws-client-play-akka`, `ws-client-play-akka-stream`);
a live experiment (2026-07-14) swapped `ws-client-play-akka` → `ws-client-play-pekko` for **sync**
calls with zero source changes, while streaming stayed family-locked until 2.0.

Engines are SITE-STATELESS since ws-client 1.0: an engine is just the HTTP client + pool (+ the
actor system / runtime of an engine that has one); each SERVICE holds a `SiteBinding` (base URL, auth, error recovery, label) and
feeds it into every call. To share ONE engine across MANY services - including across
DIFFERENT providers:
```scala
import io.cequence.wsclient.service.spi.WSClientEngineRegistry

val engine = WSClientEngineRegistry.outputStreamed() // one pool; jdk unless a higher-priority streaming engine is on the classpath

val openAI = OpenAIServiceFactory.withEngine(engine)            // api key from config/env
val anthropic = AnthropicServiceFactory.withEngine(engine)      // api key from env
val gemini = GeminiServiceFactory.withEngine(engine)            // api key from env
// also: SonarServiceFactory.withEngine, VertexAIServiceFactory.batchPredictionWithEngine,
// withEngine(engine, coreUrl, requestContext) on the OpenAI-shaped factories (custom
// gateways), and .withStreaming.withEngine(...) for merged sync+streamed services

anthropic.close() // a service on a shared engine does NOT close it; openAI keeps working
engine.close()    // the one real teardown - close it once, when done with all services
```
The plain factories (`OpenAIServiceFactory()`, `AnthropicServiceFactory()` etc.) create a
PRIVATE engine per service and close it with the service - semantics unchanged.

**Timeouts override on a shared engine.** Timeouts/proxy are baked into the engine's HTTP
client at construction (`TransportSettings(timeouts: Timeouts, proxyURL: Option[String])`, plus
`httpVersion: Option[HttpVersion]` since ws-client 1.2.0 - honoured by jdk only; unset =
`java.net.http`'s own choice, HTTP/2 where the server offers it -,
deliberately NOT overridable per-site/per-call - see `TransportSettings`'s scaladoc). All four
`Timeouts` fields (`requestTimeout`/`readTimeout`/`connectTimeout`/`pooledConnectionIdleTimeout`)
are **milliseconds** (`Option[Int]`) - only the `*Sec`-suffixed config-file keys
(`requestTimeoutSec` etc., see `openai-scala-client.conf`) are in seconds; the config loader
multiplies by 1000 before building `Timeouts`. On jdk `requestTimeout` bounds a whole
non-streamed exchange (for a stream only the wait for the response headers), a stream fails after
`readTimeout` without data (default: the request timeout), and `pooledConnectionIdleTimeout` is ignored. A service that needs different client-level
settings than the rest of a shared setup uses an engine COPY via
`WSClientEngine#copy(transportSettings, reuseExecContext = true)`:
```scala
import io.cequence.wsclient.service.spi.{TransportSettings, WSClientEngineRegistry}
import io.cequence.wsclient.service.ws.Timeouts

val engine = WSClientEngineRegistry.outputStreamed() // default timeouts

// own HTTP client with longer timeouts (the same actor system, if the engine has one) - e.g. for a slow batch/VLM provider
val slowEngine = engine.copy(
  TransportSettings(timeouts = Timeouts(
    requestTimeout = Some(300000),   // 300s
    readTimeout = Some(300000),      // 300s
    connectTimeout = Some(20000),    // 20s
    pooledConnectionIdleTimeout = Some(60000) // 60s
  ))
)

val fastService = OpenAIServiceFactory.withEngine(engine)
val slowService = AnthropicServiceFactory.withEngine(slowEngine)

slowService.close() // closes only slowEngine's own HTTP client
fastService.close()
engine.close()       // the original last (it owns the actor system, on an engine that has one)
```
`reuseExecContext = false` instead gives the copy its OWN actor system too (fully independent;
only supported for discovery-created engines, throws for a caller-supplied one; no difference on
jdk, which has none) - rarely needed, since the whole point of copying is usually to avoid paying
for a second actor system.
`withStreaming` factory composition builds ONE engine per provider (it used to build two). To
embed in an existing Akka / Pekko / ZIO application, build the engine with a ws-client direct
constructor on YOUR environment (`PlayWSStreamClientEngine(settings)` on your Materializer,
`PekkoHttpWSClientEngine(...)`, `ZioHttpWSClientEngine(client)` / `ZioHttpWSClientEngine.layer()`)
and pass it to `withEngine` - closing that service never touches your ActorSystem / runtime, and
its streams are native to your library. Logging is the application's choice on 2.x:
logback is no longer a transitive dependency, so an application adds its own SLF4J binding
(e.g. logback-classic).

### Using Adapters
```scala
val adapters = OpenAIServiceAdapters.forFullService
val service1 = OpenAIServiceFactory(apiKey1)
val service2 = OpenAIServiceFactory(apiKey2)

val loadBalanced = adapters.roundRobin(service1, service2)
val withRetry = adapters.retry(loadBalanced, Some(println))
```

### Responses API
The Responses API provides a unified interface with tool support (file search, web search, functions, MCP, computer use, code interpreter, image generation, local shell). Key types are in `domain/responsesapi/` package.

### Agents API (beta)
`OpenAIAgentsService` (core `service/`, part of the full `OpenAIService`; impl `openai-client/.../impl/OpenAIAgentsServiceImpl`, delegated by `OpenAIServiceWrapper`; domain + JSON in `domain/agents/`): agents, sessions, input events, items / turns / subagents, artifacts, environment templates / files (templates and files as JSON). Every call sends `OpenAI-Beta: agents=v1` (`OpenAIAgentsServiceImpl.betaHeaders`) - OpenAI reads only the FIRST `OpenAI-Beta` header, so nothing may send a global one. Streaming (`OpenAIStreamedServiceExtra`, impl `OpenAICoreServiceStreamedExtraImpl`): `createAgentSessionStreamed` (POST `stream: true`; the server closes it after `agent.session.idle`) and `streamAgentSessionEvents` (GET `/events`, held open with `:` heartbeats every 15 s - ws-client's JSON framing could not take comment-only frames up to 1.1.2, nor CRLF and LF framing in one stream, so both go through `execRawStream` + core `service/ServerSentEvents` (moved from the Perplexity module, which forwards to it with its own exception; on `2.0` it is an `AsyncPipe[Bytes, JsValue]` (`jsonPayloads`) keeping ONE growable buffer per run, whose search for the next blank line resumes where the last one stopped minus the 3 bytes a boundary may straddle - 1.x searched only `carry ++ chunk` and never walked the event's ByteString rope per chunk: a whole-buffer `indexOfSlice` was cubic in the chunks (1 MiB in 8 KiB chunks: 21 s, 2026-10-08), a tail search that `drop`ped into the rope still quadratic (64 MiB in 1460-byte chunks: 11 s vs 0.9 s with the carry, 2026-10-09); an event is then read on its bytes in the buffer - its `data:` lines located there, the payload copied once and parsed from its bytes (1.x: one compaction, the `data:` lines sliced, `Json.parse(bytes)`) - instead of ~9 String copies (~10x the event's size in garbage); its behaviour suite is core `ServerSentEventsSpec` (incl. a 2 MiB event in 8 KiB chunks), the Perplexity spec pins only its exception type)); `AgentSessionEvents.untilSettled` ends a subscription at the idle / failed after a finished turn (optionally at `requires_action`), `finalAnswer` collects the `final_answer` messages. Reads are lenient: unknown tools / items / events / required actions -> `Raw` / `Other`. Live facts (2026-09-30, recorded in `openai-core/src/test/resources/agents/`): assistant messages carry `phase` `commentary` / `final_answer`; a client function call -> `requires_action` with `required_actions[].arguments` a JSON OBJECT; the POST stream stays open during `requires_action` (post the `tool_result` and keep consuming; items of the same output may still follow the event); a subscription opened on an idle session gets only the next turn (subscribe, then send), opened mid-turn it replays the turn's items WITHOUT deltas (`output_text.done` only); DELETE of a session paused mid-turn -> 409 (cancel first); `turn.completed` usage is null; `GET /agents` is eventually consistent (a new agent is missing at 2 s, listed by 10 s); multi-agent sessions add `create_subagent_call` / `wait_for_subagents_call` / `close_subagent_call` / `agent_message` items and `agent.session.subagent.*` events. Tests: `AgentsApiJsonSpec` (core, recorded payloads + request bodies), `AgentsApiWireSpec` (client-stream, local server, heartbeat + CRLF framing); live `examples/agents/OpenAIAgentsApiSmokeTest` (`hosted` arg runs a sandbox).
Chat adapter: `service.agentsAsChatCompletion(agentId, environment, agentTools, multiAgent, deleteSessionsAfterUse)` (client-stream implicits) = core `service/adapter/OpenAIAgentsChatCompletionService` (on `2.0` an implicit `ExecutionContext` + `AsyncScheduler` - the default from its companion - where 1.x needed a Materializer; each run of a returned stream is a new turn, nothing sent before it runs): one session per call (inline agent from the settings - system messages -> instructions, `responsesReasoningEffort`-converted effort, verbosity + json_schema -> `text` (`JsonSchema.setAdditionalPropertiesToFalse`: the API validates schemas strictly - live 400 "additionalProperties must be false for a strict schema"), service tier, function / MCP tools + `agentTools`; or `agentId`, then per-call tools refused), history folded into ONE labeled user message; `TurnState` maps events: `final_answer` -> Text, `commentary` / reasoning summaries -> Thinking, commands (+ `CodeExecution*`), MCP calls, web searches, subagent calls -> server-side ToolCall / ToolResult, environment / subagent events -> Other; ends at idle-after-turn (Finish stop) or at a NEW `requires_action` (client calls -> Finish tool_calls, session KEPT in the adapter's `pausedSessions`); a call ending with ToolMessages for a paused session resumes it: GET `/events` FIRST, post the `tool_result`s on the first replayed event (or after 3 s - a turn that finished before the subscription connected is never delivered), skip the replayed items already reported, done-only text (no deltas) emitted whole; the replayed pause itself (all calls answered) is not a new pause. End-of-turn detection (`turnPipe`, 2.0): a `stateful` stage maps the events (its end hook fails an event stream that closed before the turn ended), the turn's end marker is a sentinel, `takeWhile(_.isLeft, inclusive = true)` ends the stream at it and `evalMap` holds the completion until the settlement is done (1.x used a sentinel element in a `mapConcat` - NOT `concat(Source.lazySource(...))`, Akka's `concat` demanded its second source eagerly). A turn is settled at its end marker, synchronously in that `stateful` stage, BEFORE its final chunks go out (`finishTurn`): a pause is registered at once; a finished session's DELETE (cancel + DELETE when the turn ended cancelled) is started - after a resume's POST outcome is known - and tracked in `cleanupsInFlight`; the stream completes only after the settlement, and `close()` waits (30 s cap) for every tracked cleanup. So neither a resume nor `close()` issued by a caller who has seen the `Finish` - even one that stopped reading there - can overtake it (an earlier 1.x version, registering from `watchTermination`, raced an immediate resume, which then started a new session; the wire spec reproduced it with a 700 ms-delayed callback, and `close()` right after an early-stopped stream lost the DELETE). A turn that did not reach its end (failed, or the consumer cancelled) is cancelled, then deleted from the termination callback (`onTerminate`; DELETE mid-turn is a 409). A paused session stays registered until the resume's results are POSTED (a retry right after a failed resume resumes the same session; the POST runs `concurrently(..., awaitCompletion = true)` with the event stream, which completes only once the POST is done and fails if the POST fails), and the results are never posted once the resume stream is gone (the 3 s grace timer - `Futures.after` on the `AsyncScheduler` - checks). `close()` cancels + deletes paused sessions. With `agentId`, `Start` reports the agent's own model (from the session), the call's effort / verbosity / tier / json_schema are ignored with a warning, and `agentTools` / `multiAgent` are refused at construction. `error` session events are classified by their code like failed turns (`classifiedError`: overloaded / rate limit / server error retryable). The json_schema is always closed, whatever `strict` says (typed via `setAdditionalPropertiesToFalse(overrideExisting = true)`, the map form via `OpenAIChatCompletionExtra.toStrictSchema`). A deprecated `MessageSpec` is folded by role (developer ones are instructions). Refused: approval decisions, `setResponsesTools`, SkillTool, MCPServerTool(requireApproval), file content parts (the API takes text and images only). Wire: `AgentsChatAdapterWireSpec` (recorded pause + replay). Live: a tool loop (pause + resume) takes ~12 s (runs of ~75 s seen once - platform variance).

### Decisions API (public beta)
`OpenAIDecisionsService.createDecision(input, questions, settings)` (core `service/`, part of the full `OpenAIService`;
impl `openai-client/.../impl/OpenAIDecisionsServiceImpl`, `POST v1/decisions`; domain + JSON in `domain/decisions/`), launched
2026-10-06: typed answers about text and inline images - `DecisionQuestion.Predicate` (probability), `Choice` (one of fixed
options, values text or boolean: `DecisionValue.Text` / `Bool`), `Score` (ordered levels -> the probability-weighted average
of their 0-based indices) - each answer a distribution with a `confidence`, plus `DecisionAnswer.Refusal` (one question
declined, the others answered) and `Unknown` (a future type, kept raw). `gpt-6-luna` only; $0.10 / 1M input tokens, no
output charge (output_tokens 0). The usage reuses the Responses API's `UsageInfo` (its `cache_write_tokens` is dropped).
Live facts (2026-10-07, probes + `examples/typesafe/OpenAIDecisionsSmokeTest`): the response is `{model, answers, usage}`
(no id - the request id is the `x-request-id` header); an unnamed question's answer has `name: null`, in question order;
probabilities come rounded to 2 decimals; at most 200 questions (400 `array_above_max_length`), 255 choices, 10 levels;
duplicate names are a 400, empty instructions and an empty name are accepted; images only as base64 data URLs (an http(s)
URL is a 400 "pattern '^data:'"), at most 128; only user messages (an assistant role is a 400); another model is a 404
`model_not_found`; an unknown field a 400 `unknown_parameter`; 300k input tokens passed (1.7 s), 1.2M is a 400 "Decision
input exceeds the token limit."; ~200-300 ms for a few questions, ~500 ms for 40 (~150 input tokens per question).
Against Jev (live 2026-10-07, the same three questions on four tickets): the teams agree, urgency within ~0.25; OpenAI
bills the input once PER QUESTION (176 / 410 / 1,481 / 6,071 input tokens at 1 / 3 / 10 / 40 questions) where Jev reads
it once (294 / 406 / 518 / 1,025) - ~2.4x Jev's cost at 3 questions, ~14x at 40 - and slows with the count (247 / 245 /
351 / 553 ms) while Jev stays flat (226-259 ms); Jev rounds its probabilities to 2 decimals too. The
decision routines run on it through the typesafe-client preset `DecisionProviderSettings.openAI` (below). Tests:
`DecisionsJsonSpec` (core), `DecisionsWireSpec` (client-stream).
**Switching APIs** (2026-10-07, the user's ask: either API on either host): `OpenAIDecisionsService` is a service of its
own (`extends CloseableService`, like `OpenAIChatCompletionService`) that `OpenAIService` extends.
- OpenAI's interface on a System One host: typesafe-client's `TypeSafeServiceFactory.asOpenAIDecisions(provider |
  service[, imageInput])`. `TypeSafeServiceImpl` implements `OpenAIDecisionsService` itself - natively for
  `DecisionProtocol.OpenAI`, else via `impl/DecisionTranslation`'s `OpenAIToSystemOne` (images refused when the
  provider reads none) - and so does `TypeSafeServiceAdapters.retry` over such a service (an anonymous
  `RetryTypeSafeService with OpenAIDecisionsService`, retried by the shared `Retryable` matcher), so
  `asOpenAIDecisions(retry(service))` keeps the service's own path - `imageInput` is then ignored, with a WARN when set (review 2026-10-08: it used to fall into the
  translation, which on OpenAI's host dropped `safety_identifier` / image `detail` and merged the messages). Any
  other `TypeSafeService` gets `impl/OpenAIDecisionsOverTypeSafe` - a translation even when its host is OpenAI's.
  Failures are `OpenAIScala*` (`repackAsOpenAIException`, native cause). `Decision.requestId` carries the host's request id on every path - `x-request-id` on OpenAI, the provider's `requestIdHeaders` on a System One host (`x-typesafe-request-id`, OpenRouter's `x-generation-id`, none on llama.cpp; one case-insensitive, blank-skipping lookup for every module: core `ResponseHeaders.first`) (`OpenAIDecisionsServiceImpl` reads it from the rich response, `TypeSafeServiceImpl`
  on both protocols, the translation from `SystemOneResponse.requestId`).
- System One's interface on OpenAI: `DecisionProviderSettings.openAI` (`SystemOneToOpenAI`, behind the codec).
- `CreateDecisionSettings.model` is an `Option`: none = the service's default (`gpt-6-luna` on OpenAI, the host's
  default model elsewhere) - a `String` default would have sent `gpt-6-luna` to Jev.
- Translation: predicate <-> noul, choice <-> choice (a boolean value as its text, so `true` and `"true"` in one
  question are refused), score <-> score (`{label, description}` levels); unnamed / `""`-named questions keyed
  `question_<n>` (around the given names), duplicates refused; answers in question order with names, values and
  labels as asked; `UnknownAnswer("refusal")` <-> refusal; usage as the Responses API's. A message -> its text or an
  array of its parts (`DecisionImage.messageState`, shared with the chat mapping), several -> an array. The
  `safety_identifier` and image `detail` are dropped with a warning.
- Live (`examples/typesafe/DecisionApiSwitchSmokeTest`, all passed): the same `createDecision` call on OpenAI and on
  Jev (refund 1.0 / 0.99, urgency 1.79 / 1.78, the unnamed boolean choice true 0.63 / 0.64), the same `systemOne`
  call on Jev and on OpenAI. Pinned by `OpenAIDecisionsSwitchSpec` and two `TypeSafeServiceWireSpec` cases.

## Important Notes

- Always close services with `service.close()` to release resources
- Every caller-supplied id or model name that goes into a REST path goes through core `service/PathSegment` (percent-encodes `/`, `?`, `#`, `%` etc., keeps `:` / `@`, refuses "", "." and ".." before I/O - security fix 2026-10-24; the refusal is the call's failed Future / stream, never a synchronous throw: every service method that encodes an id runs inside `PathSegment.inFuture` / `inSource` - 166 of them, 2026-10-26, after a review found the throw escaping `.recover`, `Future.traverse` and the retry adapter; raw, `../../x` reached another resource with the integrator's key). New endpoints must do the same; pinned by `PathSegmentSpec` (core) and `PathSegmentWireSpec` (client-stream). Bedrock invoke signs the segment encoded once more (`rfc3986Encode(PathSegment(model))`), like the batch-job paths
- The OpenAI-shaped stream view (`ChatChunks.toOpenAIChunks`) drops provider-executed tool calls (`serverSide = true`) and their deltas - every `tool_calls` entry there is a call the client must run; the typed stream carries them
- Use an implicit `ExecutionContext` for async operations. On 2.x no `Materializer`
  or ActorSystem is needed anywhere - to construct or call a service, nor to consume a returned
  `AsyncStream` (`stream.runForeach(...)` runs on the `ExecutionContext`); a caller consuming it
  as an Akka `Source` / Pekko `Source` / fs2 `Stream` / `ZStream` uses ws-client's interop module
  for that library. Retry / failover / timer helpers take an implicit `AsyncScheduler` whose
  default needs no import. (1.x: a Materializer was needed only to consume a returned `Source`.)
- HTTP goes through a pluggable ws-client engine - jdk by default on 2.x, any other
  engine when its module is on the classpath (see Creating a Service); 1.x uses the Play WS engine
- Function names match OpenAI API endpoint names in camelCase for consistency
- Provider adapters may have limited feature support - check provider compatibility table in README
- When working with structured/JSON output, use `JsonSchema` and `JsonSchemaDef` for type-safe schemas. `JsonSchema.Integer` / `Number` carry optional `minimum` / `maximum` / `enum` (added 2026-09-17, for the TypeSafe adapter's score levels). Provider support is uneven (live-verified 2026-09-17): OpenAI honours min/max and enum in STRICT mode only (accepted but ignored when `strict = false`); Anthropic 400s on min/max ("For 'integer' type, properties maximum, minimum are not supported"), so `toAnthropicSettings` strips them from the structured-output schema with a warning (`dropNumericBounds`; TOOL input schemas accept them and are left alone) and honours enum; Gemini / Vertex AI read only the description and drop all three. `enum` is the portable one
- Gemini errors are repackaged as OpenAI exceptions via `repackAsOpenAIException` for adapter compatibility
- `createChatFunCompletion` (the deprecated legacy `functions` API) sends the bare function objects - the tools' `{"type": "function", "function": ...}` wrapper is a 400 ("Missing required parameter: 'functions[0].name'", live 2026-09-30); anything but a `FunctionTool` fails the returned Future
