// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * Google's models on the Gemini API and Vertex AI (Gemini, Gemma, Veo, Lyria, embeddings,
 * agents): the LLMs ([[io.cequence.openaiscala.domain.Models.google]]).
 */
trait GoogleLlmModels {
  // Google Gemini and Vertex AI
  // rolling aliases (resolve to the current stable model, e.g. gemini-flash-latest -> gemini-3.7-flash as of 2026-09)
  val gemini_flash_latest: String = define("google", Llm, "gemini-flash-latest")

  val gemini_flash_lite_latest: String = define("google", Llm, "gemini-flash-lite-latest")

  val gemini_pro_latest: String = define("google", Llm, "gemini-pro-latest")

  // Gemini 4 Carbon (2026-11-10): Google's strongest reasoning model, above Argon (software
  // engineering, multimodal knowledge work, scientific reasoning, cyber defense) - 1M context;
  // $4 / $20 per 1M tokens after the introductory period (ends 2026-11-30). Live 2026-11-11:
  // Argon's API - thinking levels LOW / MEDIUM / HIGH (MINIMAL a 400), `thinkingBudget` taken,
  // json_schema, function calling, Google Search, URL context; penalties and n > 1 are 400s
  val gemini_4_carbon: String = define("google", Llm, "gemini-4-carbon")

  // Gemini 4 Hydrogen (2026-11-12, the fast model of the Gemini 4 family; also OpenRouter's
  // `google/gemini-4-hydrogen`) - 1,048,576 input / 65,536 output tokens. Live 2026-11-16:
  // thinking levels LOW / MEDIUM / HIGH (MINIMAL a 400), Argon's API otherwise - covered by
  // isGemini4 (Gemini4ArgonSmokeTest model=gemini-4-hydrogen, 19 of 19). It also takes XHIGH
  // (live 2026-12-02; Google's thinking docs: low / medium / high / xhigh, default high) -
  // reasoning_effort xhigh / max is sent as that
  val gemini_4_hydrogen: String = define("google", Llm, "gemini-4-hydrogen")

  // Gemini 4 Neon (2026-11-18): the middle of the Gemini 4 family, between Hydrogen and Carbon,
  // for coding and agentic work - 1,048,576 input / 65,536 output tokens, $3 / $15 per 1M (cached
  // input $0.15), not on the free tier. Live 2026-12-02: thinking levels LOW / MEDIUM / HIGH /
  // XHIGH (default HIGH; MINIMAL a 400) - reasoning_effort xhigh / max is sent as XHIGH
  val gemini_4_neon: String = define("google", Llm, "gemini-4-neon")

  // Gemini Helium (2026-12-18; `gemini-4-helium` is the same model - it answers as
  // `gemini-helium`; OpenRouter `google/gemini-helium` and `~google/gemini-helium-latest`,
  // $1.50 / $7.50 per 1M) - 1,048,576 input / 65,536 output tokens. Live 2026-12-22: thinking
  // levels MINIMAL / LOW / MEDIUM / HIGH / XHIGH (the first Gemini 4 model taking MINIMAL) and
  // thinking budgets; penalties and n > 1 400s (dropped by the shared Gemini rule); json_schema,
  // function tools, Google Search. Gemini4ArgonSmokeTest 19/19 on both ids
  val gemini_helium: String = define("google", Llm, "gemini-helium")

  val gemini_4_helium: String = define("google", Llm, "gemini-4-helium")

  val gemini_3_1_pro: String = define("google", Llm, "gemini-3.1-pro")

  val gemini_3_1_pro_preview: String = define("google", Llm, "gemini-3.1-pro-preview")

  val gemini_3_1_pro_preview_customtools: String =
    define("google", Llm, "gemini-3.1-pro-preview-customtools")

  // Input token limit: 1048576; Output token limit: 65536
  val gemini_3_flash_preview: String = define("google", Llm, "gemini-3-flash-preview")

  // Input token limit: 1048576; Output token limit: 65536
  val gemini_3_pro: String = define("google", Llm, "gemini-3-pro")

  // Input token limit: 1048576; Output token limit: 65536
  // Gemini 3.8 Flash (GA 2026-09-02): 1,048,576 context, 65,536 max output; thinking levels
  // LOW/MEDIUM/HIGH only (MINIMAL returns an error, like 3.7 Flash); structured outputs,
  // function calling, and Batch API supported
  val gemini_3_8_flash: String = define("google", Llm, "gemini-3.8-flash")

  val gemini_3_6_flash: String = define("google", Llm, "gemini-3.6-flash")

  val gemini_3_5_flash_lite: String = define("google", Llm, "gemini-3.5-flash-lite")

  // Gemini specialised (robotics / computer use)
  val gemini_robotics_er_2_preview: String =
    define("google", Llm, "gemini-robotics-er-2-preview")

  val gemini_robotics_er_2_streaming_preview: String =
    define("google", Llm, "gemini-robotics-er-2-streaming-preview")

  // Other models served by the Gemini API (listed 2026-09-10)
  val gemma_4_31b_it: String = define("google", Llm, "gemma-4-31b-it") // Gemini API

  val gemma_4_26b_a4b_it: String = define("google", Llm, "gemma-4-26b-a4b-it") // Gemini API

  val deep_research_preview_04_2026: String =
    define("google", Llm, "deep-research-preview-04-2026") // Gemini API (agent)

  val deep_research_max_preview_04_2026: String =
    define("google", Llm, "deep-research-max-preview-04-2026") // Gemini API (agent)

  val antigravity_preview_09_2026: String =
    define("google", Llm, "antigravity-preview-09-2026") // Gemini API (agent)

  val antigravity_preview_latest: String =
    define("google", Llm, "antigravity-preview-latest") // Gemini API (agent, alias)

  val gemini_2_5_flash_lite: String = define("google", Llm, "gemini-2.5-flash-lite")

  // listed 2026-12-03
  val gemini_omni_1_2_flash: String =
    define("google", Llm, "gemini-omni-1.2-flash") // Interactions API only

  // Scheduled for retirement and still served - moved to the graveyard once shut down
  // Gemini 4 Argon (on the Gemini API since 2026-10-13; announced 2026-09-30 for trusted cyber
  // defenders first): Google's flagship reasoning model - 1,048,576 input tokens, the listing
  // says 32,768 output but `maxOutputTokens` up to 1M is accepted (OpenRouter: ~944k through AI
  // Studio, 65,536 through Vertex AI); $2 / $10 per 1M tokens (OpenRouter's listing); thinking
  // levels LOW / MEDIUM / HIGH (MINIMAL is a 400), json_schema, function calling, Google Search,
  // code execution and URL context; no penalties and one candidate only, like Gemini 3.x
  @deprecated(
    "Scheduled for shutdown by Google on 2026-12-15 - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val gemini_4_argon: String = define("google", Llm, "gemini-4-argon", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by Google on 2027-05-07 - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val gemini_3_1_flash_lite: String =
    define("google", Llm, "gemini-3.1-flash-lite", deprecated = true)

  // Gemini Omni (native multimodal)
  // the omni models answer generateContent with 400 "This model only supports Interactions API"
  // (live 2026-09-26) - the Gemini adapter cannot serve them
  @deprecated(
    "Scheduled for shutdown by Google on 2026-12-03 (still served on 2026-12-04) - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val gemini_omni_1_1_flash: String =
    define("google", Llm, "gemini-omni-1.1-flash", deprecated = true)
}

/**
 * Google's models on the Gemini API and Vertex AI (Gemini, Gemma, Veo, Lyria, embeddings,
 * agents): the embedding models ([[io.cequence.openaiscala.domain.Models.google]]).
 */
trait GoogleEmbeddingModels {
  val gemini_embedding_2: String = define("google", Embedding, "gemini-embedding-2")

  // Scheduled for retirement and still served - moved to the graveyard once shut down
  @deprecated(
    "Scheduled for shutdown by Google on 2028-05-14 - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val gemini_embedding_001: String =
    define("google", Embedding, "gemini-embedding-001", deprecated = true)
}

/**
 * Google's models on the Gemini API and Vertex AI (Gemini, Gemma, Veo, Lyria, embeddings,
 * agents): the image models ([[io.cequence.openaiscala.domain.Models.google]]).
 */
trait GoogleImageModels {
  val gemini_3_pro_image: String = define("google", Image, "gemini-3-pro-image")

  val gemini_3_1_flash_lite_image: String =
    define("google", Image, "gemini-3.1-flash-lite-image")

  val nano_banana_pro_preview: String =
    define("google", Image, "nano-banana-pro-preview") // Gemini API (image)

  // listed 2026-12-03
  val gemini_nano_banana_2_1: String =
    define("google", Image, "gemini-nano-banana-2.1") // Gemini API (image)

  // Nano Banana 3 (2026-12-08; 131,072 in / 65,536 out, text + image in, image + text out):
  // like 2.1 it takes thinking levels MINIMAL / MEDIUM / HIGH only (LOW, XHIGH 400s - live
  // 2026-12-09; `GeminiThinking`)
  val gemini_nano_banana_3: String =
    define("google", Image, "gemini-nano-banana-3") // Gemini API (image)

  // Scheduled for retirement and still served - moved to the graveyard once shut down
  @deprecated(
    "Scheduled for shutdown by Google on 2027-03-15 - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val gemini_2_5_flash_image: String =
    define("google", Image, "gemini-2.5-flash-image", deprecated = true)
}

/**
 * Google's models on the Gemini API and Vertex AI (Gemini, Gemma, Veo, Lyria, embeddings,
 * agents): the video models ([[io.cequence.openaiscala.domain.Models.google]]).
 */
trait GoogleVideoModels {
  // listed 2026-12-03
  val genie_4: String = define("google", Video, "genie-4") // world model
}

/**
 * Google's models on the Gemini API and Vertex AI (Gemini, Gemma, Veo, Lyria, embeddings,
 * agents): the audio models (speech, transcription, realtime)
 * ([[io.cequence.openaiscala.domain.Models.google]]).
 */
trait GoogleAudioModels {
  // Gemini TTS / transcription / live (audio)
  val gemini_3_8_flash_tts: String =
    define("google", Audio, "gemini-3.8-flash-tts") // listed 2026-09-29

  val gemini_3_8_flash_lite_tts: String =
    define("google", Audio, "gemini-3.8-flash-lite-tts") // listed 2026-09-29

  // Live API only (bidiGenerateContent) - not usable by the chat adapter
  val gemini_3_8_live: String = define("google", Audio, "gemini-3.8-live") // listed 2026-09-29

  val gemini_3_8_live_extended_thinking: String =
    define("google", Audio, "gemini-3.8-live-extended-thinking") // listed 2026-09-29

  val gemini_3_5_transcribe: String = define("google", Audio, "gemini-3.5-transcribe")

  val gemini_3_5_transcribe_live: String =
    define("google", Audio, "gemini-3.5-transcribe-live")

  val gemini_3_5_live_translate_preview: String =
    define("google", Audio, "gemini-3.5-live-translate-preview")

  val gemini_3_1_flash_live_preview: String =
    define("google", Audio, "gemini-3.1-flash-live-preview")

  val gemini_2_5_flash_native_audio_latest: String =
    define("google", Audio, "gemini-2.5-flash-native-audio-latest")

  val gemini_2_5_flash_native_audio_preview_09_2025: String =
    define("google", Audio, "gemini-2.5-flash-native-audio-preview-09-2025")

  val lyria_3_5: String = define("google", Audio, "lyria-3.5") // Gemini API (music)

  val gemini_2_5_flash_live_api: String = define("google", Audio, "gemini-2.5-flash-live-api")

  // listed 2026-12-03 - the Live API models
  val gemini_4_live: String =
    define("google", Audio, "gemini-4-live") // Gemini Live API (realtime audio)

  val gemini_4_live_translate: String =
    define("google", Audio, "gemini-4-live-translate") // Gemini Live API (speech translation)

  // listed 2026-12-03 - Lyria 3
  val lyria_3_clip_preview: String =
    define("google", Audio, "lyria-3-clip-preview") // Gemini API (music)

  val lyria_3_pro_preview: String =
    define("google", Audio, "lyria-3-pro-preview") // Gemini API (music)

  // listed 2026-12-15 .. 22 - Lyria 4 (music) and the Live / Transcribe 1 models (Live API /
  // transcription - not usable by the chat adapter)
  val lyria_4: String = define("google", Audio, "lyria-4") // Gemini API (music)

  val gemini_live_1: String = define("google", Audio, "gemini-live-1")

  val gemini_live_duplex_1: String = define("google", Audio, "gemini-live-duplex-1")

  val gemini_transcribe_1: String = define("google", Audio, "gemini-transcribe-1")

  val gemini_transcribe_live_1: String = define("google", Audio, "gemini-transcribe-live-1")

  // Scheduled for retirement and still served - moved to the graveyard once shut down
  @deprecated(
    "Scheduled for shutdown by Google on 2026-12-18 - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val gemini_2_5_flash_preview_tts: String =
    define("google", Audio, "gemini-2.5-flash-preview-tts", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by Google on 2026-12-18 - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val gemini_2_5_pro_preview_tts: String =
    define("google", Audio, "gemini-2.5-pro-preview-tts", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by Google on 2026-12-18 - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val gemini_3_1_flash_tts_preview: String =
    define("google", Audio, "gemini-3.1-flash-tts-preview", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by Google on 2027-03-31 - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val gemini_2_5_flash_native_audio_preview_12_2025: String =
    define("google", Audio, "gemini-2.5-flash-native-audio-preview-12-2025", deprecated = true)
}

/**
 * Google's models on the Gemini API and Vertex AI (Gemini, Gemma, Veo, Lyria, embeddings,
 * agents): the decision models ([[io.cequence.openaiscala.domain.Models.google]]).
 */
trait GoogleDecisionModels {
  // Google's decision model (2026-11-11), the one model of the Gemini Decisions API (`POST
  // https://generativelanguage.googleapis.com/v1beta/decisions` - its own wire format, mapped by
  // typesafe-client's `DecisionProviderSettings.gemini`): noul / choice / score questions over
  // text, images, audio, video and PDFs, up to 1,000 questions and 262,144 tokens per request,
  // $0.10 / 1M input tokens, output free. Live 2026-11-16 (~0.3-0.5 s)
  val gemini_decision_1: String = define("google", Decision, "gemini-decision-1")

  // Gemini Decision 2 (listed 2026-12-22; 262,144 input tokens): the same Decisions API -
  // live 2026-12-22 (raw) it answers Decision 1's requests in the same shapes
  val gemini_decision_2: String = define("google", Decision, "gemini-decision-2")
}

/**
 * Google's models on the Gemini API and Vertex AI (Gemini, Gemma, Veo, Lyria, embeddings,
 * agents): retired - the LLMs ([[io.cequence.openaiscala.domain.Models.google.graveyard]]).
 */
trait GoogleLlmGraveyard {
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_3_pro_preview: String =
    define("google", Llm, "gemini-3-pro-preview", deprecated = true)

  // shut down 2026-12-01: Google serves the id with gemini-3.8-flash (live 2026-12-02), so a
  // function call sent back needs its thought signature (GeminiThinking.reroutedToGemini3)
  @deprecated(
    "Shut down by Google on 2026-12-01 (the id is routed to gemini-3.8-flash) - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val gemini_2_5_pro: String = define("google", Llm, "gemini-2.5-pro", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_5_pro_preview_06_05: String =
    define("google", Llm, "gemini-2.5-pro-preview-06-05", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_5_pro_preview_05_06: String =
    define("google", Llm, "gemini-2.5-pro-preview-05-06", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_5_pro_preview_03_25: String =
    define("google", Llm, "gemini-2.5-pro-preview-03-25", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_5_pro_exp_03_25: String =
    define("google", Llm, "gemini-2.5-pro-exp-03-25", deprecated = true)

  @deprecated(
    "Deprecated by Google (routed to its successor, no shutdown date yet) - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val gemini_3_7_flash: String = define("google", Llm, "gemini-3.7-flash", deprecated = true)

  @deprecated(
    "Deprecated by Google (routed to its successor, no shutdown date yet) - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val gemini_3_5_flash: String = define("google", Llm, "gemini-3.5-flash", deprecated = true)

  @deprecated(
    "Shut down by Google on 2026-05-25 - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val gemini_3_1_flash_lite_preview: String =
    define("google", Llm, "gemini-3.1-flash-lite-preview", deprecated = true)

  @deprecated(
    "Shut down by Google on 2026-07-28 - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val gemini_2_5_computer_use_preview_10_2025: String =
    define("google", Llm, "gemini-2.5-computer-use-preview-10-2025", deprecated = true)

  @deprecated(
    "Shut down by Google on 2026-10-22 - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val gemini_omni_flash_preview: String =
    define("google", Llm, "gemini-omni-flash-preview", deprecated = true)

  @deprecated(
    "Shut down by Google on 2026-10-23 - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val deep_research_pro_preview_12_2025: String = define(
    "google",
    Llm,
    "deep-research-pro-preview-12-2025",
    deprecated = true
  ) // Gemini API (agent)

  @deprecated(
    "Shut down by Google on 2026-10-05 - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val antigravity_preview_05_2026: String = define(
    "google",
    Llm,
    "antigravity-preview-05-2026",
    deprecated = true
  ) // Gemini API (agent)

  // shut down 2026-12-01: Google serves the id with gemini-3.5-flash-lite (live 2026-12-02), so a
  // function call sent back needs its thought signature (GeminiThinking.reroutedToGemini3)
  @deprecated(
    "Shut down by Google on 2026-12-01 (the id is routed to gemini-3.5-flash-lite) - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val gemini_2_5_flash: String = define("google", Llm, "gemini-2.5-flash", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_5_flash_preview_04_17_thinking: String =
    define("google", Llm, "gemini-2.5-flash-preview-04-17-thinking", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_5_flash_preview_04_17: String =
    define("google", Llm, "gemini-2.5-flash-preview-04-17", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_5_flash_preview_05_20: String =
    define("google", Llm, "gemini-2.5-flash-preview-05-20", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_0_pro_exp_02_05: String =
    define("google", Llm, "gemini-2.0-pro-exp-02-05", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_0_pro_exp: String =
    define("google", Llm, "gemini-2.0-pro-exp", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_0_flash_thinking_exp_01_21: String =
    define("google", Llm, "gemini-2.0-flash-thinking-exp-01-21", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_0_flash_thinking_exp_1219: String =
    define("google", Llm, "gemini-2.0-flash-thinking-exp-1219", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_0_flash_thinking_exp: String =
    define("google", Llm, "gemini-2.0-flash-thinking-exp", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_0_flash_lite_preview_02_05: String =
    define("google", Llm, "gemini-2.0-flash-lite-preview-02-05", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_0_flash_lite_preview: String =
    define("google", Llm, "gemini-2.0-flash-lite-preview", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_0_flash_lite: String =
    define("google", Llm, "gemini-2.0-flash-lite", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_0_flash_001: String =
    define("google", Llm, "gemini-2.0-flash-001", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_0_flash: String = define("google", Llm, "gemini-2.0-flash", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_0_flash_exp: String =
    define("google", Llm, "gemini-2.0-flash-exp", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_flash_8b_exp_0924: String =
    define("google", Llm, "gemini-1.5-flash-8b-exp-0924", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_flash_8b_exp_0827: String =
    define("google", Llm, "gemini-1.5-flash-8b-exp-0827", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_flash_8b_latest: String =
    define("google", Llm, "gemini-1.5-flash-8b-latest", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_flash_8b_001: String =
    define("google", Llm, "gemini-1.5-flash-8b-001", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_flash_8b: String =
    define("google", Llm, "gemini-1.5-flash-8b", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_flash_002: String =
    define("google", Llm, "gemini-1.5-flash-002", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_flash: String = define("google", Llm, "gemini-1.5-flash", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_flash_001_tuning: String =
    define("google", Llm, "gemini-1.5-flash-001-tuning", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_flash_001: String =
    define("google", Llm, "gemini-1.5-flash-001", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_flash_latest: String =
    define("google", Llm, "gemini-1.5-flash-latest", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_pro: String = define("google", Llm, "gemini-1.5-pro", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_pro_002: String =
    define("google", Llm, "gemini-1.5-pro-002", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_pro_001: String =
    define("google", Llm, "gemini-1.5-pro-001", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_pro_latest: String =
    define("google", Llm, "gemini-1.5-pro-latest", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_0_pro_vision_001: String =
    define("google", Llm, "gemini-1.0-pro-vision-001", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_0_pro_vision_latest: String =
    define("google", Llm, "gemini-1.0-pro-vision-latest", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_0_pro_001: String =
    define("google", Llm, "gemini-1.0-pro-001", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_0_pro: String = define("google", Llm, "gemini-1.0-pro", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_0_pro_latest: String =
    define("google", Llm, "gemini-1.0-pro-latest", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_pro: String = define("google", Llm, "gemini-pro", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_pro_vision: String = define("google", Llm, "gemini-pro-vision", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_exp_1206: String = define("google", Llm, "gemini-exp-1206", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_flash_experimental: String =
    define("google", Llm, "gemini-flash-experimental", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_pro_experimental: String =
    define("google", Llm, "gemini-pro-experimental", deprecated = true)

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_experimental: String =
    define("google", Llm, "gemini-experimental", deprecated = true)
}

/**
 * Google's models on the Gemini API and Vertex AI (Gemini, Gemma, Veo, Lyria, embeddings,
 * agents): retired - the embedding models
 * ([[io.cequence.openaiscala.domain.Models.google.graveyard]]).
 */
trait GoogleEmbeddingGraveyard {
  @deprecated(
    "Shut down by Google on 2026-01-14 - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val text_embedding_004: String =
    define("google", Embedding, "text-embedding-004", deprecated = true)

  @deprecated(
    "Shut down by Google on 2026-11-06 - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val gemini_embedding_2_preview: String =
    define("google", Embedding, "gemini-embedding-2-preview", deprecated = true)
}

/**
 * Google's models on the Gemini API and Vertex AI (Gemini, Gemma, Veo, Lyria, embeddings,
 * agents): retired - the image models
 * ([[io.cequence.openaiscala.domain.Models.google.graveyard]]).
 */
trait GoogleImageGraveyard {
  @deprecated(
    "Shut down by Google on 2026-06-25 - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val gemini_3_pro_image_preview: String =
    define("google", Image, "gemini-3-pro-image-preview", deprecated = true)

  @deprecated(
    "Deprecated by Google (routed to its successor, no shutdown date yet) - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val gemini_3_1_flash_image: String =
    define("google", Image, "gemini-3.1-flash-image", deprecated = true)

  @deprecated(
    "Shut down by Google on 2026-06-25 - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val gemini_3_1_flash_image_preview: String =
    define("google", Image, "gemini-3.1-flash-image-preview", deprecated = true)
}

/**
 * Google's models on the Gemini API and Vertex AI (Gemini, Gemma, Veo, Lyria, embeddings,
 * agents): retired - the video models
 * ([[io.cequence.openaiscala.domain.Models.google.graveyard]]).
 */
trait GoogleVideoGraveyard {
  @deprecated(
    "Shut down by Google on 2026-10-22 - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val veo_3_1_generate_preview: String = define(
    "google",
    Video,
    "veo-3.1-generate-preview",
    deprecated = true
  ) // Gemini API (video)

  @deprecated(
    "Shut down by Google on 2026-10-22 - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val veo_3_1_fast_generate_preview: String = define(
    "google",
    Video,
    "veo-3.1-fast-generate-preview",
    deprecated = true
  ) // Gemini API (video)

  @deprecated(
    "Shut down by Google on 2026-10-22 - see https://ai.google.dev/gemini-api/docs/deprecations",
    "2.1.0"
  )
  val veo_3_1_lite_generate_preview: String = define(
    "google",
    Video,
    "veo-3.1-lite-generate-preview",
    deprecated = true
  ) // Gemini API (video)
}

/**
 * Google's models on the Gemini API and Vertex AI (Gemini, Gemma, Veo, Lyria, embeddings,
 * agents): retired - the audio models (speech, transcription, realtime)
 * ([[io.cequence.openaiscala.domain.Models.google.graveyard]]).
 */
trait GoogleAudioGraveyard {}
