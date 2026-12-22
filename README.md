# OpenAI Scala Client 🤖
[![version](https://img.shields.io/badge/version-2.2.0-green.svg)](https://cequence.io) [![License](https://img.shields.io/badge/License-MIT-lightgrey.svg)](https://opensource.org/licenses/MIT) ![GitHub Stars](https://img.shields.io/github/stars/cequence-io/openai-scala-client?style=social) [![Follow on X](https://img.shields.io/badge/X-%400xbnd-black?logo=x)](https://x.com/0xbnd) ![GitHub CI](https://github.com/cequence-io/openai-scala-client/actions/workflows/continuous-integration.yml/badge.svg)

This is a no-nonsense async Scala client for OpenAI API and multiple LLM providers supporting all the available endpoints and params **including streaming** (with a provider-neutral typed stream of text / thinking / tool-call / tool-result chunks), **chat completion**, **responses API**, **agents API**, **tools** (including MCP), **graders**, **vision** (with provider-uniform file/image attachments), **batch processing**, and **voice routines** (as defined [here](https://platform.openai.com/docs/api-reference)), provided in a single, convenient service called [OpenAIService](./openai-core/src/main/scala/io/cequence/openaiscala/service/OpenAIService.scala) with adapters for Anthropic (incl. Bedrock and Managed Agents), Google Gemini/Vertex AI, Groq, Perplexity (incl. its decision model), TypeSafe AI (Jev), Liquid AI (d1), Microsoft Foundry (Microsoft-Decision-1), SubQ (SubQ Snap), ScaleDown (Classify), the decision models on OpenRouter and Vercel AI Gateway, and others. The supported calls are:

🔥 **New in 2.2**: provider rules travel with the provider - each `ChatProviderSettings` preset (Mistral, MiniMax, Meta, SubQ, Gemini's OpenAI endpoint, Bedrock, ...) carries its parameter conversions, applied on sync calls and both streams alike, and takes your own key, timeouts or engine (see [Services and providers](docs/providers.md)). Plus reasoning that a typed stream returned goes back next round (Anthropic, Gemini, Vertex AI, the Responses API), Claude Opus / Sonnet 5.6, GPT-6.3 Astra, Gemini Helium, Mistral 5, MiniMax-M4 and ws-client 1.4.0.

**New in 2.1**: every call is native - each service method is also a lazy call, and on ZIO's zio-http engine a call is the engine's own effect: interrupting the `Task` aborts its HTTP request (see [ZIO services](docs/zio.md)). Plus one catalog of model ids, [`Models`](docs/models.md), and post-quantum TLS on JDK 25.0.5+ (see below).

**New in 2.0**: the client is decoupled from its HTTP engine - it runs on any of [ws-client](https://github.com/cequence-io/ws-client)'s six engines: the JDK's `java.net.http` (the default, no Akka), Play WS on Akka or Pekko, Pekko HTTP, zio-http and sttp - and its streams run on plain `Future`s or natively in Akka, Pekko, fs2 or ZIO (see [HTTP engines](docs/http-engine.md)).

* **Models**: [listModels](https://platform.openai.com/docs/api-reference/models/list), and [retrieveModel](https://platform.openai.com/docs/api-reference/models/retrieve)
* **Completions**: [createCompletion](https://platform.openai.com/docs/api-reference/completions/create) (deprecated on `OpenAIService` - OpenAI shuts down its last completions models on 2026-09-28; OpenAI-compatible servers keep it via `OpenAICoreService`)
* **Chat Completions**: [createChatCompletion](https://platform.openai.com/docs/api-reference/chat/create), [createChatFunCompletion](https://platform.openai.com/docs/api-reference/chat/create) (deprecated), [createChatToolCompletion](https://platform.openai.com/docs/api-reference/chat/create), and [createChatWebSearchCompletion](https://platform.openai.com/docs/guides/tools-web-search?api-mode=chat)
* **Edits**: [createEdit](https://platform.openai.com/docs/api-reference/edits/create) (deprecated - the endpoint is gone)
* **Images**: [createImage](https://platform.openai.com/docs/api-reference/images/create), [createImageEdit](https://platform.openai.com/docs/api-reference/images/create-edit), and [createImageVariation](https://platform.openai.com/docs/api-reference/images/create-variation) (deprecated - the endpoint is gone with dall-e-2; defaults now use `gpt-image-2.6-sunburst`)
* **Embeddings**: [createEmbeddings](https://platform.openai.com/docs/api-reference/embeddings/create)
* **Batches**: [createBatch](https://platform.openai.com/docs/api-reference/batch/create), [retrieveBatch](https://platform.openai.com/docs/api-reference/batch/retrieve), [cancelBatch](https://platform.openai.com/docs/api-reference/batch/cancel), and [listBatches](https://platform.openai.com/docs/api-reference/batch/list), plus the helpers `uploadBatchFile`, `buildAndUploadBatchFile`, `buildBatchFileContent`, `retrieveBatchFile`, `retrieveBatchFileContent`, and `retrieveBatchResponses`
* **Audio**: [createAudioTranscription](https://platform.openai.com/docs/api-reference/audio/createTranscription), [createAudioTranslation](https://platform.openai.com/docs/api-reference/audio/createTranslation) (deprecated - whisper-1, its only model, shuts down 2027-02-26), and [createAudioSpeech](https://platform.openai.com/docs/api-reference/audio/createSpeech)
* **Files**: [listFiles](https://platform.openai.com/docs/api-reference/files/list), [uploadFile](https://platform.openai.com/docs/api-reference/files/upload), [deleteFile](https://platform.openai.com/docs/api-reference/files/delete), [retrieveFile](https://platform.openai.com/docs/api-reference/files/retrieve), [retrieveFileContent](https://platform.openai.com/docs/api-reference/files/retrieve-content), and `retrieveFileContentAsSource` (streamed)
* **Fine-tunes**: [createFineTune](https://platform.openai.com/docs/api-reference/fine-tunes/create), [listFineTunes](https://platform.openai.com/docs/api-reference/fine-tunes/list), [retrieveFineTune](https://platform.openai.com/docs/api-reference/fine-tunes/retrieve), [cancelFineTune](https://platform.openai.com/docs/api-reference/fine-tunes/cancel), [listFineTuneEvents](https://platform.openai.com/docs/api-reference/fine-tunes/events), [listFineTuneCheckpoints](https://platform.openai.com/docs/api-reference/fine-tuning/list-checkpoints), and [deleteFineTuneModel](https://platform.openai.com/docs/api-reference/fine-tunes/delete-model)
* **Moderations**: [createModeration](https://platform.openai.com/docs/api-reference/moderations/create)
* ⚠️ **Assistants, Threads, Thread Messages, Runs and Run Steps** are deprecated since 1.4.0 - OpenAI shut the Assistants API down on 2026-08-26; use the Responses API (`createModelResponse` / `createModelResponseStreamed`) instead
* **Assistants**: [createAssistant](https://platform.openai.com/docs/api-reference/messages/createMessage), [listAssistants](https://platform.openai.com/docs/api-reference/assistants/listAssistants), [retrieveAssistant](https://platform.openai.com/docs/api-reference/assistants/retrieveAssistant), [modifyAssistant](https://platform.openai.com/docs/api-reference/assistants/modifyAssistant), [deleteAssistant](https://platform.openai.com/docs/api-reference/assistants/deleteAssistant), and `deleteAssistantFile`
* **Threads**: [createThread](https://platform.openai.com/docs/api-reference/threads/createThread), [retrieveThread](https://platform.openai.com/docs/api-reference/threads/getThread), [modifyThread](https://platform.openai.com/docs/api-reference/threads/modifyThread), and [deleteThread](https://platform.openai.com/docs/api-reference/threads/deleteThread)
* **Thread Messages**: [createThreadMessage](https://platform.openai.com/docs/api-reference/assistants/createAssistant), [retrieveThreadMessage](https://platform.openai.com/docs/api-reference/messages/getMessage), [modifyThreadMessage](https://platform.openai.com/docs/api-reference/messages/modifyMessage), [listThreadMessages](https://platform.openai.com/docs/api-reference/messages/listMessages), [retrieveThreadMessageFile](https://platform.openai.com/docs/api-reference/messages/getMessageFile), [listThreadMessageFiles](https://platform.openai.com/docs/api-reference/messages/listMessageFiles), and [deleteThreadMessage](https://platform.openai.com/docs/api-reference/messages/deleteMessage)
* **Runs**: [createRun](https://platform.openai.com/docs/api-reference/runs/createRun), [createThreadAndRun](https://platform.openai.com/docs/api-reference/runs/createThreadAndRun), [listRuns](https://platform.openai.com/docs/api-reference/runs/listRuns), [retrieveRun](https://platform.openai.com/docs/api-reference/runs/retrieveRun), [modifyRun](https://platform.openai.com/docs/api-reference/runs/modifyRun), [submitToolOutputs](https://platform.openai.com/docs/api-reference/runs/submitToolOutputs), and [cancelRun](https://platform.openai.com/docs/api-reference/runs/cancelRun)
* **Run Steps**: [listRunSteps](https://platform.openai.com/docs/api-reference/run-steps/listRunSteps), and [retrieveRunStep](https://platform.openai.com/docs/api-reference/run-steps/getRunStep) 
* **Vector Stores**: [createVectorStore](https://platform.openai.com/docs/api-reference/vector-stores/create), [listVectorStores](https://platform.openai.com/docs/api-reference/vector-stores/list), [retrieveVectorStore](https://platform.openai.com/docs/api-reference/vector-stores/retrieve), [modifyVectorStore](https://platform.openai.com/docs/api-reference/vector-stores/modify), and [deleteVectorStore](https://platform.openai.com/docs/api-reference/vector-stores/delete)
* **Vector Store Files**: [createVectorStoreFile](https://platform.openai.com/docs/api-reference/vector-stores-files/createFile), [listVectorStoreFiles](https://platform.openai.com/docs/api-reference/vector-stores-files/listFiles), [retrieveVectorStoreFile](https://platform.openai.com/docs/api-reference/vector-stores-files/getFile), and [deleteVectorStoreFile](https://platform.openai.com/docs/api-reference/vector-stores-files/deleteFile)  
* **Responses**: [createModelResponse](https://platform.openai.com/docs/api-reference/responses/create) (with tools support), [getModelResponse](https://platform.openai.com/docs/api-reference/responses/get), [deleteModelResponse](https://platform.openai.com/docs/api-reference/responses/delete), [cancelModelResponse](https://platform.openai.com/docs/api-reference/responses/cancel), [getModelResponseInputTokenCounts](https://platform.openai.com/docs/api-reference/responses/token-counts), [listModelResponseInputItems](https://platform.openai.com/docs/api-reference/responses/input-items), and [createModelResponseStreamed](https://platform.openai.com/docs/api-reference/responses-streaming) (typed events or `ChatChunk`s)
* **Graders**: [runGrader](https://platform.openai.com/docs/api-reference/graders/run), and [validateGrader](https://platform.openai.com/docs/api-reference/graders/validate)

The Anthropic client additionally covers the native **Messages** (incl. typed stream events), **Message Batches**, **Files**, **Skills**, and the whole **Managed Agents** API surface (agents, environments and their work queue, sessions, deployments, vaults and credentials, memory stores) - see the [Anthropic Managed Agents](docs/anthropic-managed-agents.md) page.

Note that in order to be consistent with the OpenAI API naming, the service function names match exactly the API endpoint titles/descriptions in camelCase.
Also, we aimed for the library to be self-contained with the fewest dependencies possible. Therefore, we implemented our own generic WS client, [ws-client](https://github.com/cequence-io/ws-client), with pluggable HTTP engines, JDK by default: out of the box the library runs on `java.net.http` - no Akka, no actor system - and an Akka, Pekko, ZIO or sttp engine is one dependency away (see [HTTP engines](docs/http-engine.md)). Every stream is a backend-neutral `AsyncStream`, run on plain `Future`s or handed to Akka, Pekko, fs2 or ZIO. Additionally, if dependency injection is required, we use the `scala-guice` library.

---

👉 **No time to read a lengthy tutorial? Sure, we hear you! Check out the [examples](./openai-examples/src/main/scala/io/cequence/openaiscala/examples) to see how to use the lib in practice.**

👉 **Follow [@0xbnd](https://x.com/0xbnd) on X for release announcements and LLM provider news.**

---

In addition to OpenAI, this library supports many other LLM providers. For providers that aren't natively compatible with the chat completion API, we've implemented adapters to streamline integration (see [examples](./openai-examples/src/main/scala/io/cequence/openaiscala/examples)).

| Provider | Structured output | Tools | Batch | Notes |
|----------|-------------------|-------|-------|-------|
| [OpenAI](https://platform.openai.com) | Full | Yes, Responses API too | Yes | Full API support; GPT-6.3 Astra 🔥 |
| [Azure OpenAI](https://azure.microsoft.com/en-us/products/ai-services/openai-service) | Full | Yes, Responses API too | Yes | OpenAI on Azure |
| [Anthropic](https://www.anthropic.com/api) | Full | Yes, MCP and Skills too | Yes | Claude models; Opus 5.6 and Sonnet 5.6 🔥 |
| [Anthropic Bedrock](https://aws.amazon.com/bedrock/claude/) | Full | Yes, MCP too | Yes ¹ | Claude on AWS |
| [OpenAI Bedrock](https://docs.aws.amazon.com/bedrock/latest/userguide/bedrock-mantle.html) | Full | Yes, Responses API too | – | GPT-5.x, gpt-oss, Grok and more on AWS ² |
| [Azure AI](https://azure.microsoft.com/en-us/products/ai-studio) | Varies | – | – | Open-source models |
| [Cerebras](https://cerebras.ai/) | Full ³ | Yes | – | Fast inference |
| [Deepseek](https://deepseek.com/) | JSON object mode only | – | – | Chinese provider; `deepseek-flash` is V4.1 Flash 1017 |
| [FastChat](https://github.com/lm-sys/FastChat) | Varies | – | – | Local LLMs |
| [Fireworks AI](https://fireworks.ai/) | Full | – | – | Cloud provider |
| [Google Gemini](https://ai.google.dev/) | Full | Yes | Yes | Google's models; Gemini Helium and the Gemini 4 family 🔥 |
| [Google Vertex AI](https://cloud.google.com/vertex-ai) | Full | Yes | Yes | Gemini models; the global, EU and US endpoints |
| [Grok](https://x.ai/) | Full | Yes | – | x.AI models |
| [Groq](https://groq.com/) | Full ³ | Yes, MCP and server-side tools too | Yes | Fast inference |
| [Meta Model API](https://dev.meta.ai/) | Full ⁶ | Yes | – | Muse Wonder, Muse Ember, Muse Spark (open weights: Muse Spark Open on Together, Fireworks, OpenRouter, Vercel) ⁶ |
| [MiniMax](https://www.minimax.io/) | Varies ⁴ | – | – | Chinese provider (global and China); MiniMax-M4 🔥 |
| [Mistral](https://mistral.ai/) | Full | – | – | Open-source leader; Mistral 5 Flash and Nano 🔥 |
| [Novita](https://novita.ai/) | Model-dependent | – | – | Cloud provider |
| [Octo AI](https://octo.ai/) | JSON object mode only | – | – | Cloud provider (obsolete) |
| [Ollama](https://ollama.com/) | Varies | – | – | Local LLMs |
| [OpenRouter](https://openrouter.ai/) | Model-dependent | Model-dependent | – | `provider/model` ids, e.g. `meta/muse-wonder` |
| [Perplexity](https://www.perplexity.ai/) | Implied only | – | – | Agent API ⁵ |
| [SubQ](https://subq.ai/) | Full | Yes | – | SubQ Savant 1.5: 4M-token context |
| [TogetherAI](https://www.together.ai/) | Model-dependent | – | – | Cloud provider |
| [Vercel AI Gateway](https://vercel.com/docs/ai-gateway) | Model-dependent | Model-dependent | – | `provider/model` ids, e.g. `meta/muse-spark-open` |

¹ No prompt caching in batches.\
² Through `bedrock-mantle` or `bedrock-runtime`.\
³ Cerebras: `gpt-oss-120b`, `qwen-3.8-27b`; Groq: `openai/gpt-oss-*`, `qwen/qwen3.x-27b`.\
⁴ JSON-object mode: M3 / M3.1-Flash / M4 accept strict `json_schema` but do not enforce it (live 2026-11-02, M4 2026-12-09).\
⁵ Perplexity's Sonar chat completions retired on 2026-09-27 (see [Services and providers](docs/providers.md)).\
⁶ `ChatProviderSettings.meta` (`MODEL_API_KEY`); Muse Wonder (2026-10-12) and Muse Spark live-verified with strict `json_schema`, tools and streams (see [Services and providers](docs/providers.md)).\
🔥 New in 2.2.0.

**Decision models** give typed answers with calibrated probabilities. Two APIs serve them - TypeSafe AI's System One
(`TypeSafeService.systemOne`: Jev, Liquid's d1, Perplexity's decider, Google's Gemini Decision 1, Microsoft-Decision-1, SubQ Snap, ScaleDown's Classify, Sarvam Prism, Bespoke's Nimble, OpenRouter, Vercel AI Gateway, llama.cpp) and OpenAI's Decisions API
(`OpenAIService.createDecision`: `gpt-6-luna`) - and the client speaks either interface to either host: `asOpenAIDecisions`
puts OpenAI's interface on a System One host, `DecisionProviderSettings.openAI` runs the System One routines (typed
decisions, re-ranking, the `json_schema`-only chat adapter) on OpenAI's. No tools or batch. See
[Decision models](docs/decision-models.md).

| Provider | Models | Factory method |
|----------|--------|----------------|
| [TypeSafe AI](https://typesafe.ai/) | Jev; images, bounding boxes (Jev 1.14) and long context (the factory's default) - experimental | `asOpenAI()` |
| [Liquid AI](https://www.liquid.ai/) | d1.1 (the default), d1, images too; d1-ultra | `liquidAsOpenAI()` |
| [llama.cpp](https://github.com/ggml-org/llama.cpp) (local) | Liquid's Open d1 (d1-3B, d1-omni-600M) once llama.cpp loads them; Julia-1, Laya, Lev, Kev, OpenJev, Nimble, Clef | `asOpenAI(DecisionProviderSettings.llamaCpp)` |
| [Perplexity Decisions](https://docs.perplexity.ai/docs/decisions/quickstart) | pplx-decider-v1.3 and the 4B pplx-decider-flash-v1.3, v1.2 (+ Flash), v1.1-27b / v1-27b; images too | `perplexityAsOpenAI()` |
| [Gemini Decisions](https://aistudio.google.com/docs/decisions-api) | Gemini Decision 1 (up to 1,000 questions, 262k tokens); images too | `asOpenAI(DecisionProviderSettings.gemini)` |
| [OpenRouter](https://openrouter.ai/models?output_modalities=decisions) | Jev, d1, Perplexity's deciders, OpenAI's Luna, Microsoft-Decision-1, Cloudflare's Clef (+ Flash, Omni), Solar Decide, Mercury Decide, Tev1, Kev 4B, NACE's Drex, Span-01, ScaleDown's Classify-1, Jev 1.14, d1-ultra, Span-02; d1.1, Baseten's Elephant-1 / Mammoth-1, NACE's Drex Max; Baseten's Joey-1, Morph's Reflex, NACE's Drex Max Finance and Parallel's Decisions Fast; Google's Gemini Decision 1, HeyGen's Decision 1 (+ Turbo) and Perplexity's v1.3 deciders; images too | `asOpenAI(DecisionProviderSettings.openRouter)` |
| [OpenAI Decisions](https://developers.openai.com/api/docs/guides/decisions) | gpt-6-luna, images too | `asOpenAI(DecisionProviderSettings.openAI)` |
| [Vercel AI Gateway](https://vercel.com/docs/ai-gateway/sdks-and-apis/typesafe) | Jev, d1 (images too), Microsoft-Decision-1, OpenAI's Luna; on the free tier Convai's Laya and ScaleDown's Classify-1, also Baseten's Elephant-1 / Mammoth-1, d1-ultra, Perplexity's v1.2 and v1.3 deciders and NACE's Drex Max v1.1; Gemini Decision 1 | `asOpenAI(DecisionProviderSettings.vercel)` |
| [SubQ](https://docs.subq.ai/) | SubQ Snap 1.2 (the default), 1.1 and Snap Preview (public preview; long context - 295,957 input tokens, up to 4 images) | `asOpenAI(DecisionProviderSettings.subq)` |
| [Sarvam](https://docs.sarvam.ai/) | Sarvam Prism (English, ten Indian languages and Hinglish) | `asOpenAI(DecisionProviderSettings.sarvam)` |
| [Bespoke Labs](https://docs.bespokelabs.ai/) | Nimble (`nimble-latest` = Nimble v4 Max, 27B; text only, at most 64 questions) | `asOpenAI(DecisionProviderSettings.bespoke)` |
| [ScaleDown](https://docs.scaledown.ai/) | Classify (a constrained decoding model; text plus one document, 1M context) | `asOpenAI(DecisionProviderSettings.scaleDown)` |
| [Microsoft Foundry](https://ai.azure.com/catalog/models/microsoft-decision-1) | Microsoft-Decision-1 (public preview; your own deployment in a Foundry resource) | `microsoftFoundryAsOpenAI()` |

**Post-quantum TLS**: on JDK 25.0.5+ and 27 every engine offers the hybrid key exchange X25519MLKEM768 - which
providers take it, and how to refuse the classical fallback: [HTTP engines](docs/http-engine.md#post-quantum-tls).

---

👉 For background information how the project started read an article about the lib/client on [Medium](https://medium.com/@0xbnd/openai-scala-client-is-out-d7577de934ad).


**✔️ Important**: this is a "community-maintained" library and, as such, has no relation to OpenAI company.

## Installation 🚀

The currently supported Scala versions are **2.12, 2.13**, and **3** (built with 2.12.18, 2.13.18 and 3.2.2 - on 2.13,
sbt 1.10+ asks for a `scalaVersion` of at least 2.13.18), on Java 11+.

👉 **Coming from 1.x?** The 1.x line - 1.7.x, on the [`1.7.x` branch](https://github.com/cequence-io/openai-scala-client/tree/1.7.x) - runs
on Akka (Play WS, Akka `Source` streams); 2.0.0 needs neither. 1.7.2 is the last 1.x release, so please upgrade: see
[Migrating to 2.0](docs/migration-2.0.md).

To install the library, add the following dependency to your *build.sbt*

```
"io.cequence" %% "openai-scala-client" % "2.2.0"
```

or to *pom.xml* (if you use maven)

```
<dependency>
    <groupId>io.cequence</groupId>
    <artifactId>openai-scala-client_2.12</artifactId>
    <version>2.2.0</version>
</dependency>
```

If you want streaming support, use `"io.cequence" %% "openai-scala-client-stream" % "2.2.0"` instead.

For a single dependency that includes all provider clients (Anthropic, Gemini, Vertex AI, Perplexity, TypeSafe AI, token counting):

```
"io.cequence" %% "openai-scala-all" % "2.2.0"
```

For ZIO, `"io.cequence" %% "openai-scala-zio" % "2.2.0"` (Scala 2.12, 2.13 and 3.3+) gives every service as ZIO
`Task`s and `ZStream`s, with `ZLayer`s. It brings the OpenAI client and its streaming module; add the provider modules
you use (Anthropic, Gemini, ...) yourself. See [ZIO services](docs/zio.md).

**Logging:** the library logs through SLF4J and, since 2.0.0, brings no logging backend (1.x brought logback-classic) -
add the binding of your choice, e.g. logback-classic; without one, nothing is logged.

**HTTP engines**: calls go through an engine of [ws-client](https://github.com/cequence-io/ws-client) 1.4.0. The
default, `jdk` (`java.net.http`), comes with the library: no Akka, no actor system, streaming included. For another
engine add its artifact - `"io.cequence" %% "<artifact>" % "1.4.0"`, one version for every ws-client artifact - and
the engine with the highest priority on the classpath is used; `-Dws-client.engine=<id>` names one instead. See
[Choosing an engine](docs/http-engine.md#choosing-an-engine).

| Engine id | Artifact | Priority | Streams | Scala |
|-----------|----------|----------|---------|-------|
| `play-pekko-stream` | `ws-client-play-pekko-stream` | 21 | Yes | 2.13, 3.3+ |
| `play-pekko` | `ws-client-play-pekko` | 20 | – | 2.13, 3.3+ |
| `pekko-http` | `ws-client-pekko-http` | 15 | Yes | 2.13, 3.3+ |
| `play-akka-stream` | `ws-client-play-akka-stream` | 11 | Yes | 2.12, 2.13, 3 |
| `play-akka` | `ws-client-play-akka` | 10 | – | 2.12, 2.13, 3 |
| `zio-http` | `ws-client-zio-http` | 7 | Yes | 2.12, 2.13, 3.3+ |
| `sttp` | `ws-client-sttp` | 5 | – | 2.12, 2.13 |
| `jdk` (the default) | `ws-client-jdk` (included) | 0 | Yes | 2.12, 2.13, 3 |

Streamed services pick the highest-priority engine that streams (`jdk` at least). Akka and Pekko artifacts must not
share a classpath. Each engine with what the factories pick and a runnable example:
[Engine by engine](docs/http-engine.md#engine-by-engine).

## Config ⚙️

- Env. variables: `OPENAI_SCALA_CLIENT_API_KEY` and optionally also `OPENAI_SCALA_CLIENT_ORG_ID` (if you have one)
- File config (default):  [openai-scala-client.conf](./openai-client/src/main/resources/openai-scala-client.conf)
- Streams: one frame (a server-sent event or JSON line) may take up to 32 MiB - a generated image in base64 arrives in one
  event. Change the cap with `openai-scala-client.streaming.maxFrameLength` (e.g. `128 MiB`) or the env. variable
  `OPENAI_SCALA_CLIENT_STREAM_MAX_FRAME_LENGTH`; a larger frame fails the stream with an exception naming both the
  setting and the variable (see the [FAQ](docs/faq.md)).

## Quick start 🏁

```scala
import io.cequence.openaiscala.domain._
import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettings
import io.cequence.openaiscala.service.OpenAIServiceFactory

import scala.concurrent.ExecutionContext.Implicits.global

val service = OpenAIServiceFactory() // the key from OPENAI_SCALA_CLIENT_API_KEY

service
  .createChatCompletion(
    Seq(UserMessage("What is the capital of Norway? One word.")),
    CreateChatCompletionSettings(model = Models.openai.gpt_5_4_mini)
  )
  .map(response => println(response.contentHead))
  .andThen { case _ => service.close() } // close a service when done with it - it owns its HTTP client
```

Every provider in the tables above is reached the same way - through its factory's `asOpenAI()` (or
`OpenAIChatCompletionServiceFactory(ChatProviderSettings.<provider>)`), after which the calls, adapters and streams are the
same. See [Services and providers](docs/providers.md).

Streaming (with `openai-scala-client-stream`):

```scala
import io.cequence.openaiscala.domain._
import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettings
import io.cequence.openaiscala.service.OpenAIServiceFactory
import io.cequence.openaiscala.service.OpenAIStreamedServiceImplicits._

import scala.concurrent.ExecutionContext.Implicits.global

val streamedService = OpenAIServiceFactory.withStreaming()

streamedService
  .createChatCompletionStreamedTyped(
    Seq(UserMessage("Name three Norwegian fjords.")),
    CreateChatCompletionSettings(model = Models.openai.gpt_5_4_mini)
  )
  .texts // the answer's text; the typed chunks also carry thinking, tool calls and usage
  .runForeach(text => print(text)) // nothing is sent until the stream runs - each run is a new request
  .andThen { case _ => streamedService.close() }
```

**Consuming a stream**: every stream is a back-pressured, cold `AsyncStream` (ws-client) - nothing is sent until it
runs, and each run is a new request. Run it on plain `Future`s (`runForeach`, `runFold`, `runToSeq`, ...) or hand it to
your streaming library with one import (each module is ws-client's, version 1.4.0):

- Akka (`ws-client-core-akka`): `import io.cequence.wsclient.stream.SourceInterop._`, then `stream.toSource` - on the
  `play-akka-stream` engine it compiles to that engine's own `Source`, with no bridge
- Pekko (`ws-client-core-pekko`): the same import, then `stream.toSource` - native on `play-pekko-stream` and
  `pekko-http`
- fs2 (`ws-client-fs2`): `import io.cequence.wsclient.stream.Fs2Interop._`, then `stream.toFs2[IO]`
- ZIO (`ws-client-zio`): `import io.cequence.wsclient.stream.ZioInterop._`, then `stream.toZStream` - native on
  `zio-http`; or the [ZIO services](docs/zio.md), which return `ZStream`s
- Reactive Streams: `stream.toPublisher` (a `java.util.concurrent.Flow.Publisher`)

See [Consuming a stream](docs/streaming.md#consuming-a-stream-akka-pekko-fs2-zio).

## Documentation 📚

| Page | What it covers |
|------|----------------|
| [Services and providers](docs/providers.md) 🔥 | Factories, config and keys; every provider's adapter - Azure, Anthropic and Bedrock, Gemini and Vertex AI, Mistral, Groq, Grok, Cerebras, DeepSeek, Perplexity, Liquid AI, any OpenAI-compatible endpoint |
| [Model ids](docs/models.md) | `Models`: every model id by maker, host and kind (`Models.anthropic.bedrock.claude_haiku_5_5`), what is known about an id; from `ModelId` / `NonOpenAIModelId` |
| [Chat completions](docs/chat-completions.md) | Calls, JSON / structured output (schemas from case classes), failover, tools, reasoning effort, files and images |
| [Responses API](docs/responses-api.md) | Inputs and images, file / web search, function calls, MCP, multi-agent execution |
| [Agents API](docs/agents-api.md) | Durable cloud agents (beta): sessions, events, the chat adapter |
| [Streaming](docs/streaming.md) | `AsyncStream` and consuming it from Akka, Pekko, fs2 or ZIO; OpenAI-shaped and typed streams (`ChatChunk`), the frame cap, human approval mid-stream |
| [Decision models](docs/decision-models.md) | OpenAI's Decisions API, TypeSafe (Jev), Liquid (d1), Perplexity's decider, Google's Gemini Decision 1, Microsoft-Decision-1, SubQ Snap, ScaleDown's Classify, Sarvam Prism, Bespoke's Nimble, OpenRouter, Vercel AI Gateway, llama.cpp; either API on either host, typed decisions, re-ranking, the models' execution time side by side |
| [Adapters](docs/adapters.md) | Round robin, retry, logging, routing, batch processing, interception, guardrails |
| [HTTP engines](docs/http-engine.md) | Choosing an engine - JDK by default; Akka, Pekko, ZIO, sttp; one engine for many services and providers; timeouts, proxy and HTTP version; post-quantum TLS per provider; embedding in an Akka, Pekko or ZIO application |
| [ZIO services](docs/zio.md) | `openai-scala-zio`: every service with ZIO `Task`s and `ZStream`s, and `ZLayer`s; native calls on zio-http |
| [Graders API](docs/graders-api.md) | Evaluating model outputs |
| [Anthropic Managed Agents](docs/anthropic-managed-agents.md) | Server-hosted agents with tool-permission pauses |
| [Claude Agent Client](docs/claude-agent-client.md) | The `claude` CLI as a subprocess transport |
| [FAQ](docs/faq.md) | Timeouts, errors, the stream frame cap, ... |
| [Verification](docs/verification.md) | Beyond the tests: TLA+ specs of the concurrent designs, Lean proofs of the parts that guard against untrusted input, and the checks tying both to the code |
| [Migrating to 2.0](docs/migration-2.0.md) | From 1.x: Futures-only, Akka, Pekko, fs2 and ZIO code; cold streams; logging; Materializer and Scheduler arguments; implementing the service traits; the guice module |


Ready-to-run examples (on plain `Future`s and `AsyncStream`s) are in
[openai-examples](./openai-examples/src/main/scala/io/cequence/openaiscala/examples); the release notes are in
[CHANGELOG.md](./CHANGELOG.md). Run one with the provider's key set, in a forked JVM on the default `jdk` engine:
`sbt "examples/runMain io.cequence.openaiscala.examples.CreateChatCompletion"`; the same on another engine and stream
library: `examples_akka`, `examples_pekko`, `examples_fs2`, `examples_zio`, `examples_sttp`
([Engine by engine](docs/http-engine.md#engine-by-engine)). In a program of your own, wait for a call's `Future`
before `main` returns (`Await.result`, or your effect system's runner): the `jdk` engine's threads are daemons, so a
`main` that returns first ends the JVM at once - exit code 0, nothing printed. Wait in a plain `def main`: a Scala 3
`App` body runs in its object's initializer, where blocking hangs as soon as a callback touches the object.

## License ⚖️

This library is available and published as open source under the terms of the [MIT License](https://opensource.org/licenses/MIT).

## Contributors 🙏

This project is open-source and welcomes any contribution or feedback ([here](https://github.com/cequence-io/openai-scala-client/issues)).

Development of this library has been supported by  [<img src="https://cequence.io/favicon-16x16.png"> - Cequence.io](https://cequence.io) - `The future of contracting` 

Created and maintained by [Peter Banda](https://peterbanda.net) (on X [here](https://x.com/0xbnd)).
