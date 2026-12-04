# Model ids

`Models` (`io.cequence.openaiscala.domain`, since 2.1.0) is the catalog of every model id the library knows, by its
maker or by the host whose API takes it. Each constant is a plain `String`, so it goes wherever a model name does:

```scala
import io.cequence.openaiscala.domain.Models

CreateChatCompletionSettings(Models.openai.gpt_6_2_sol)

Models.anthropic.claude_haiku_5_5          // "claude-haiku-5-5"            - the Claude API
Models.anthropic.bedrock.claude_haiku_5_5  // "anthropic.claude-haiku-5-5"  - Anthropic's models on Bedrock
Models.bedrock.claude_haiku_5_5            // the same - every model on Bedrock
Models.meta.openRouter.muse_wonder         // "meta/muse-wonder"           - Meta's models on OpenRouter
Models.fireworks.gpt_oss_120b              // "accounts/fireworks/models/gpt-oss-120b"
```

## The paths

- **By maker** - `Models.<maker>.<model>`: `openai`, `anthropic`, `google`, `xai`, `mistral`, `deepseek`, `meta`,
  `perplexity`, `amazon`, `minimax`, `zai`, `cohere` and the decision-model makers `typesafe`, `liquid`, `subq`, `sarvam`,
  `bespoke`, `scaledown`, `microsoft`.
- **By host** - `Models.<host>.<model>`: the ids as `bedrock`, `openRouter`, `vercel`, `together`, `fireworks`, `groq`,
  `novita`, `cerebras`, `sambanova` and `ollama` spell them (and OctoAI's, `octoML` - shut down in 2024, so in its
  graveyard only) - and per maker, `Models.<maker>.<host>`
  (`Models.anthropic.bedrock`, `Models.typesafe.openRouter`). Fireworks ids are complete (`accounts/fireworks/models/...`),
  so they need no prefix.
- **By kind** - a provider's models of one kind, `Models.<provider>.<kind>` (`Models.openai.llm`, `Models.openai.embedding`,
  `Models.google.video`, `Models.openRouter.decision`), and every provider's, `Models.<kind>.<provider>`
  (`Models.decision.typesafe`, `Models.llm.anthropic`); `Models.decision.jev` is TypeSafe's. The kinds: `llm`,
  `embedding`, `image`, `video`, `audio` (speech, transcription, realtime), `moderation`, `decision`, `other`.

Each model is defined once, in a group trait of `io.cequence.openaiscala.domain.models`, and shows up on every path above.

## The graveyard

The retired models (each `@deprecated`) are kept for the record, apart from the current ones: every provider's are in
its `graveyard`, and the paths above list only the models still served. A model scheduled for retirement stays on its
current path, `@deprecated` with the date (`Models.anthropic.claude_opus_4_5`: "Scheduled for shutdown by Anthropic on
2027-01-22"), and moves to the graveyard in the first minor release after it is shut down - the move takes its constant
off the current path, which a patch release must not do.

```scala
Models.openai.graveyard.gpt_3_5_turbo                          // "gpt-3.5-turbo"
Models.anthropic.graveyard.claude_3_haiku_20240307
Models.bedrock.graveyard.claude_3_haiku_20240307_v1_0          // a host's
Models.anthropic.bedrock.graveyard.claude_3_haiku_20240307_v1_0 // the same, under its maker
```

`Models.spec(id).deprecated` tells for an id whether it is retired or scheduled to be. An id a host still serves while
its maker retired it is current on that host (`MiniMax-M2.7`: in `Models.minimax.graveyard`, current in
`Models.sambanova`; `Models.hostIds("MiniMax-M2.7")` is `Map(sambanova -> List(MiniMax-M2.7))`).

Gemini 2.5 Flash and Pro are in `Models.google.graveyard`: Google shut them down on the Gemini API on 2026-12-01 (the
ids now answer as Gemini 3.x models there). Vertex AI still serves them by region - use
`Models.google.graveyard.gemini_2_5_flash` / `gemini_2_5_pro` there (with a deprecation warning) or the id itself.

## What is known about an id

```scala
Models.spec("anthropic.claude-haiku-5-5")
// Some(ModelSpec(anthropic.claude-haiku-5-5, List(bedrock), List(Llm), false, Some(claude-haiku-5-5)))

Models.hostIds("claude-haiku-5-5")  // Map(bedrock -> List(anthropic.claude-haiku-5-5))
Models.hostIds("amazon.ergo-1.0")   // Bedrock's two inference profiles, OpenRouter's amazon/ergo-1.0
Models.all                          // every ModelSpec, in definition order

import Models.syntax._
Models.anthropic.claude_haiku_5_5.bedrock  // Seq("anthropic.claude-haiku-5-5")
Models.liquid.d1_2.openRouter              // Seq("liquid/d1.2") - also .vercel, .together, .novita, .on(host)
"gpt-6-luna".kinds                         // Seq(Llm, Decision)
```

A `ModelSpec` has the id, the providers that list it, its kinds, whether it is deprecated and - for a host's spelling of
another maker's model - the maker's own id. A host's spelling is linked to a maker's model when it is
that model's id in the host's packaging - a maker prefix (`anthropic.`, `meta/`, `deepseek-ai/`), an inference profile
(`us.`, `global.`), a Bedrock version (`-v1:0`) - or has its name (`Models.bedrock.claude_haiku_5_5` to
`Models.anthropic.claude_haiku_5_5`). A host's own name for a model is not linked (OpenRouter's `meta/muse-wonder` is not
`muse-wonder-1.0`), nor are the hosts' models whose maker has no object here (Llama, Qwen, gpt-oss on Fireworks, Groq,
Cerebras). A host that takes a maker's id as the maker spells it is listed for it too (SambaNova's `MiniMax-M2.7`). A
Bedrock spelling is the id as Bedrock lists it; Bedrock runtime takes some only through an inference profile
(`"us." + id`).

Whether a model takes a native JSON schema stays the `models-supporting-json-schema` setting (`openai-scala-client.conf`,
overridable) - the JSON helpers read it, not the catalog.

## From `ModelId`, `NonOpenAIModelId` and `DecisionModelId`

The three objects are deprecated since 2.1.0 and kept as they were in 2.0.1 - no new ids; the newer models are in
`Models` only. A constant moves to the maker or host its id belongs to, its name without the prefix that names that
object (`bedrock_`, `openrouter_`, `vercel_`, `novita_`, `groq_`, `together_`, `liquid_`, ...; a prefix that is part of
the model's own name stays - `amazon_ergo_1_0`, `subq_snap_1_2`): `ModelId.gpt_6_2_sol` is `Models.openai.gpt_6_2_sol`,
`NonOpenAIModelId.bedrock_claude_haiku_5_5` is `Models.bedrock.claude_haiku_5_5`, `NonOpenAIModelId.openrouter_muse_wonder`
is `Models.openRouter.muse_wonder`, `DecisionModelId.liquid_d1_1` is `Models.liquid.d1_1`. A retired model's constant moves to that object's `graveyard` (`ModelId.gpt_3_5_turbo` is
`Models.openai.graveyard.gpt_3_5_turbo`); one scheduled for retirement keeps its place, still `@deprecated`
(`NonOpenAIModelId.claude_opus_4_5` is `Models.anthropic.claude_opus_4_5`). One value changed: a Fireworks
id is complete in `Models` (`NonOpenAIModelId.gpt_oss_20b` was `gpt-oss-20b`; `Models.fireworks.gpt_oss_20b` is
`accounts/fireworks/models/gpt-oss-20b`), so drop a prefix you added.
