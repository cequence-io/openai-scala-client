// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * OpenAI's models on its own API (chat / Responses, embeddings, images, video, audio,
 * moderation, decisions): the LLMs ([[io.cequence.openaiscala.domain.Models.openai]]).
 */
trait OpenAILlmModels {
  // GPT-5.6 (GA; created 2026-06-23). Sol/Terra/Luna reasoning tiers replace pro/mini/nano.
  // Reasoning-first: sampling params rejected. reasoning_effort on chat completions supports
  // none/low/medium/high/xhigh; 'max' is Responses-API-only (chat completions rejects it) and
  // 'minimal' is rejected by both APIs. Verified against the live API 2026-07-11.
  // rolling ChatGPT-style alias (chat completions; reasoning_effort supports only 'medium',
  // sampling params rejected - see ChatCompletionSettingsConversions.chatLatest)
  val chat_latest: String = define("openai", Llm, "chat-latest")

  // GPT-6 Astra (limited preview 2026-09-03, API GA 2026-09-04, live-verified 2026-09-05): 1,050,000 context, 128,000
  // max output, knowledge cutoff 2026-04-30, text+image in / text out, chat completions +
  // Responses API + Batch API, structured outputs, prompt caching, MCP/web search/etc. on the
  // Responses API. reasoning_effort low/medium/high/xhigh on chat completions ('max' is
  // Responses-API-only; 'none' and 'minimal' are rejected everywhere); all sampling params
  // (temperature/top_p/penalties/logprobs) are rejected. Function tools are NOT supported on the
  // chat completions API at all - createChatToolCompletion is routed through the Responses API.
  val gpt_6_astra: String = define("openai", Llm, "gpt-6-astra")

  // GPT-6 Sol/Luna (created 2026-09-14, live-verified 2026-09-22). Unlike Astra they keep
  // GPT-5.6's rules: all sampling params rejected, max_tokens -> max_completion_tokens,
  // reasoning_effort none/low/medium/high/xhigh on chat completions ('max' Responses-API-only,
  // 'minimal' rejected everywhere), and function tools on chat completions only with
  // reasoning_effort 'none' (any other value, or none at all, is a 400). There is no
  // `gpt-6-terra` (404) as of 2026-09-22.
  val gpt_6_sol: String = define("openai", Llm, "gpt-6-sol")

  val gpt_6_luna: String = define("openai", Llm, "gpt-6-luna")

  // GPT-6.1 Sol (created 2026-09-27, DevDay 2026-09-29, live-verified 2026-09-29): 1,050,000
  // context (922k max input), 128,000 max output, knowledge cutoff 2026-04-30, text+image in /
  // text out, chat completions + Responses + Batch API. Reasoning is always on - it follows
  // the GPT-6 ASTRA rules, not GPT-6 Sol's: reasoning_effort low/medium (default)/high/xhigh
  // on chat completions, plus 'max' on the Responses API; 'none' and 'minimal' are rejected
  // everywhere; all sampling params are rejected; function tools are Responses-API-only
  // (createChatToolCompletion is routed there). Responses API `reasoning.mode = pro` works.
  val gpt_6_1_sol: String = define("openai", Llm, "gpt-6.1-sol")

  // GPT-6.1 Terra (released 2026-10-26, created 2026-10-13; live-verified 2026-10-29): the
  // mid tier between Luna and Sol - 1,050,000 context, text + image in, $1 / $5 per 1M tokens.
  // Unlike GPT-6.1 Sol it keeps the GPT-6 Sol/Luna rules: reasoning_effort none (kept on both
  // APIs) / low / medium / high / xhigh on chat completions, 'max' Responses-API-only,
  // 'minimal' rejected everywhere; all sampling params rejected; function tools on chat
  // completions only with 'none'. Responses API `reasoning.mode = pro` works (OpenRouter
  // serves it as `openai/gpt-6.1-terra-pro`); the Ultrafast tier is a 400 on both APIs.
  val gpt_6_1_terra: String = define("openai", Llm, "gpt-6.1-terra")

  // GPT-6.2 Sol and Astra (created 2026-11-02 / 2026-10-31, live-verified 2026-11-18;
  // OpenRouter lists them since 2026-11-17 - 1,050,000 context, Sol $2 / $10 and Astra $8 /
  // $40 per 1M tokens): the Astra rules, reasoning always on - reasoning_effort low / medium /
  // high / xhigh on chat completions plus 'max' on the Responses API, 'none' and 'minimal'
  // rejected on both; all sampling params, logprobs, stop and logit_bias rejected; function
  // tools Responses-API-only. New in 6.2: `n` is rejected even at 1 (left out -
  // gpt6SingleChoice), and service_tier 'flex' is a 400 on both APIs ("Use background=true
  // with background_options.completion_window instead"). Images in, strict json_schema,
  // json_object, the priority / fast / ultrafast tiers and `reasoning.mode = pro` work.
  val gpt_6_2_sol: String = define("openai", Llm, "gpt-6.2-sol")

  val gpt_6_2_astra: String = define("openai", Llm, "gpt-6.2-astra")

  // GPT-6.3 Astra (created 2026-12-06; live 2026-12-22 raw and through the client): GPT-6.2
  // Astra's rules - reasoning low / medium / high / xhigh on chat completions plus 'max' on the
  // Responses API ('none' / 'minimal' 400s on both), sampling params, logprobs, stop, logit_bias,
  // `n` (even 1), max_tokens and service_tier 'flex' rejected, function tools Responses-API-only;
  // strict json_schema works. The parsers route it by tier and minor, no rule of its own
  val gpt_6_3_astra: String = define("openai", Llm, "gpt-6.3-astra")

  val gpt_5_6_sol: String = define("openai", Llm, "gpt-5.6-sol")

  val gpt_5_6_terra: String = define("openai", Llm, "gpt-5.6-terra")

  val gpt_5_6_luna: String = define("openai", Llm, "gpt-5.6-luna")

  // Daybreak Red: GPT-5.6 Cyber - vulnerability research / exploit reproduction specialist;
  // requires Trusted Access for Cyber enrollment (not generally available)
  val gpt_5_6_cyber: String = define("openai", Llm, "gpt-5.6-cyber")

  // GPT-5.5
  val gpt_5_5: String = define("openai", Llm, "gpt-5.5")

  val gpt_5_5_2026_04_23: String = define("openai", Llm, "gpt-5.5-2026-04-23")

  val gpt_5_5_pro: String = define("openai", Llm, "gpt-5.5-pro")

  val gpt_5_5_pro_2026_04_23: String = define("openai", Llm, "gpt-5.5-pro-2026-04-23")

  // GPT-5.4
  // 1,050,000 context window, 128k max output tokens, Aug 31, 2025 knowledge cutoff, Reasoning token support
  val gpt_5_4: String = define("openai", Llm, "gpt-5.4")

  val gpt_5_4_2026_03_05: String = define("openai", Llm, "gpt-5.4-2026-03-05")

  val gpt_5_4_pro: String = define("openai", Llm, "gpt-5.4-pro")

  val gpt_5_4_pro_2026_03_05: String = define("openai", Llm, "gpt-5.4-pro-2026-03-05")

  // 400,000 context window, 128k max output tokens, Aug 31, 2025 knowledge cutoff, Reasoning token support
  val gpt_5_4_mini: String = define("openai", Llm, "gpt-5.4-mini")

  val gpt_5_4_mini_2026_03_17: String = define("openai", Llm, "gpt-5.4-mini-2026-03-17")

  val gpt_5_3_codex_mini: String = define("openai", Llm, "gpt-5.3-codex-mini")

  val gpt_5_3_codex_max: String = define("openai", Llm, "gpt-5.3-codex-max")

  // GPT-5.2
  // 400k context window, 128k max output tokens, Aug 31, 2025 knowledge cutoff, Reasoning token support
  val gpt_5_2: String = define("openai", Llm, "gpt-5.2")

  val gpt_5_2_2025_12_11: String = define("openai", Llm, "gpt-5.2-2025-12-11")

  val gpt_5_2_pro: String = define("openai", Llm, "gpt-5.2-pro")

  val gpt_5_2_pro_2025_12_11: String = define("openai", Llm, "gpt-5.2-pro-2025-12-11")

  val gpt_5_search_api: String = define("openai", Llm, "gpt-5-search-api")

  val gpt_5_search_api_2025_10_14: String =
    define("openai", Llm, "gpt-5-search-api-2025-10-14")

  // GPT 4.1
  // 1,047,576 context window, 32,768 max output tokens, Jun 01, 2024 knowledge cutoff
  val gpt_4_1: String = define("openai", Llm, "gpt-4.1")

  // 1,047,576 context window, 32,768 max output tokens, Jun 01, 2024 knowledge cutoff
  val gpt_4_1_mini: String = define("openai", Llm, "gpt-4.1-mini")

  // flagship multimodal model, 128K context, currently points to "gpt-4o-2024-08-06, training data up to Oct 2023
  val gpt_4o: String = define("openai", Llm, "gpt-4o")

  // cost-efficient small model, 128K context, currently points to gpt-4o-mini-2024-07-18
  val gpt_4o_mini: String = define("openai", Llm, "gpt-4o-mini")

  // The healthcare variants (OpenAI for Healthcare; created 2026-10-16 .. 11-02, listed for our
  // org): live 2026-12-02 the rules of their base models - reasoning always on (`none` a 400),
  // temperature 1 only, function tools Responses-only, strict json_schema; the 6.2 ones refuse
  // `n` even at 1 - and ChatCompletionSettingsConversions routes them by tier and minor as the
  // base ids
  val gpt_6_astra_healthcare: String = define("openai", Llm, "gpt-6-astra-healthcare")

  val gpt_6_1_sol_healthcare: String = define("openai", Llm, "gpt-6.1-sol-healthcare")

  val gpt_6_2_astra_healthcare: String = define("openai", Llm, "gpt-6.2-astra-healthcare")

  val gpt_6_2_sol_healthcare: String = define("openai", Llm, "gpt-6.2-sol-healthcare")

  // listed 2026-11-19 (Luna, 6.1 Terra) and 2026-12-05 (6.3 Astra); live 2026-12-22 their base
  // models' rules (OpenAIConversionsAudit 27/27 each)
  val gpt_6_luna_healthcare: String = define("openai", Llm, "gpt-6-luna-healthcare")

  val gpt_6_1_terra_healthcare: String = define("openai", Llm, "gpt-6.1-terra-healthcare")

  val gpt_6_3_astra_healthcare: String = define("openai", Llm, "gpt-6.3-astra-healthcare")

  // Scheduled for retirement and still served - moved to the graveyard once shut down
  @deprecated(
    "Scheduled for shutdown by OpenAI on 2026-12-11 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val o3_pro_2025_06_10: String = define("openai", Llm, "o3-pro-2025-06-10", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2026-12-11 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val o3_pro: String = define("openai", Llm, "o3-pro", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2026-12-11 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val o3: String = define("openai", Llm, "o3", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2026-12-11 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val o3_2025_04_16: String = define("openai", Llm, "o3-2025-04-16", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-04-01 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_5_4_nano: String = define("openai", Llm, "gpt-5.4-nano", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-04-01 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_5_4_nano_2026_03_17: String =
    define("openai", Llm, "gpt-5.4-nano-2026-03-17", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-04-01 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_5_3_codex: String = define("openai", Llm, "gpt-5.3-codex", deprecated = true)

  // GPT-5.1
  // 400k context window, 128k max output tokens, Sep 30, 2024 knowledge cutoff, Reasoning token support
  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-04-01 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_5_1: String = define("openai", Llm, "gpt-5.1", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-04-01 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_5_1_2025_11_13: String =
    define("openai", Llm, "gpt-5.1-2025-11-13", deprecated = true)

  // GPT-5
  @deprecated(
    "Scheduled for shutdown by OpenAI on 2026-12-11 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_5: String = define("openai", Llm, "gpt-5", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2026-12-11 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_5_pro: String = define("openai", Llm, "gpt-5-pro", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2026-12-11 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_5_pro_2025_10_06: String =
    define("openai", Llm, "gpt-5-pro-2025-10-06", deprecated = true)

  // 400k context window, 128k max output tokens, Oct 01, 2024 knowledge cutoff
  @deprecated(
    "Scheduled for shutdown by OpenAI on 2026-12-11 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_5_2025_08_07: String = define("openai", Llm, "gpt-5-2025-08-07", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2026-12-11 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_5_mini: String = define("openai", Llm, "gpt-5-mini", deprecated = true)

  // 400k context window, 128,000 max output tokens, May 31, 2024 knowledge cutoff
  @deprecated(
    "Scheduled for shutdown by OpenAI on 2026-12-11 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_5_mini_2025_08_07: String =
    define("openai", Llm, "gpt-5-mini-2025-08-07", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2026-12-11 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_5_nano: String = define("openai", Llm, "gpt-5-nano", deprecated = true)

  // 400k context window, 128,000 max output tokens, May 31, 2024 knowledge cutoff
  @deprecated(
    "Scheduled for shutdown by OpenAI on 2026-12-11 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_5_nano_2025_08_07: String =
    define("openai", Llm, "gpt-5-nano-2025-08-07", deprecated = true)

  // 1,047,576 context window, 32,768 max output tokens, Jun 01, 2024 knowledge cutoff
  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-01-14 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_4_1_2025_04_14: String =
    define("openai", Llm, "gpt-4.1-2025-04-14", deprecated = true)

  // 1,047,576 context window, 32,768 max output tokens, Jun 01, 2024 knowledge cutoff
  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-01-14 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_4_1_mini_2025_04_14: String =
    define("openai", Llm, "gpt-4.1-mini-2025-04-14", deprecated = true)

  // context window: 128,000 tokens, output tokens:	16,384 tokens, Up to Oct 2023
  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-01-14 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_4o_2024_11_20: String = define("openai", Llm, "gpt-4o-2024-11-20", deprecated = true)

  // context window: 128,000 tokens, output tokens:	16,384 tokens, Up to Oct 2023
  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-01-14 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_4o_2024_08_06: String = define("openai", Llm, "gpt-4o-2024-08-06", deprecated = true)

  // cost-efficient small model, 128K context, training data up to Oct 2023
  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-01-14 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_4o_mini_2024_07_18: String =
    define("openai", Llm, "gpt-4o-mini-2024-07-18", deprecated = true)
}

/**
 * OpenAI's models on its own API (chat / Responses, embeddings, images, video, audio,
 * moderation, decisions): the embedding models
 * ([[io.cequence.openaiscala.domain.Models.openai]]).
 */
trait OpenAIEmbeddingModels {
  // Embeddings
  val text_embedding_ada_002: String = define("openai", Embedding, "text-embedding-ada-002")

  val text_embedding_3_large: String = define("openai", Embedding, "text-embedding-3-large")

  val text_embedding_3_small: String = define("openai", Embedding, "text-embedding-3-small")
}

/**
 * OpenAI's models on its own API (chat / Responses, embeddings, images, video, audio,
 * moderation, decisions): the image models ([[io.cequence.openaiscala.domain.Models.openai]]).
 */
trait OpenAIImageModels {
  // GPT Image 2.5 (released 2026-09-08): Flare = fast default (~50% lower latency than
  // gpt-image-2), Sunburst = slower, higher-precision editing tier
  val gpt_image_2_5_flare: String = define("openai", Image, "gpt-image-2.5-flare")

  val gpt_image_2_5_flare_2026_09_08: String =
    define("openai", Image, "gpt-image-2.5-flare-2026-09-08")

  val gpt_image_2_5_sunburst: String = define("openai", Image, "gpt-image-2.5-sunburst")

  val gpt_image_2_5_sunburst_2026_09_08: String =
    define("openai", Image, "gpt-image-2.5-sunburst-2026-09-08")

  // GPT Image 2.6 (listed 2026-10-28) - the same two tiers
  val gpt_image_2_6_flare: String = define("openai", Image, "gpt-image-2.6-flare")

  val gpt_image_2_6_sunburst: String = define("openai", Image, "gpt-image-2.6-sunburst")

  // Scheduled for retirement and still served - moved to the graveyard once shut down
  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-02-10 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_image_2: String = define("openai", Image, "gpt-image-2", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-02-10 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_image_2_2026_04_21: String =
    define("openai", Image, "gpt-image-2-2026-04-21", deprecated = true)
}

/**
 * OpenAI's models on its own API (chat / Responses, embeddings, images, video, audio,
 * moderation, decisions): the audio models (speech, transcription, realtime)
 * ([[io.cequence.openaiscala.domain.Models.openai]]).
 */
trait OpenAIAudioModels {
  val tts_1_1106: String = define("openai", Audio, "tts-1-1106")

  val tts_1_hd_1106: String = define("openai", Audio, "tts-1-hd-1106")

  val gpt_transcribe: String = define("openai", Audio, "gpt-transcribe")

  val gpt_live_transcribe: String = define("openai", Audio, "gpt-live-transcribe")

  val gpt_audio_1_5: String = define("openai", Audio, "gpt-audio-1.5")

  val gpt_realtime_1_5: String = define("openai", Audio, "gpt-realtime-1.5")

  val gpt_realtime_2_1: String = define("openai", Audio, "gpt-realtime-2.1")

  val gpt_realtime_2_1_mini: String = define("openai", Audio, "gpt-realtime-2.1-mini")

  val gpt_realtime_translate: String = define("openai", Audio, "gpt-realtime-translate")

  val gpt_realtime_whisper: String = define("openai", Audio, "gpt-realtime-whisper")

  // GPT-Live-1.1 (created 2026-11-18; the Live API since 2026-11-19): gpt-live-1's successor -
  // Realtime API only, not a chat model
  val gpt_live_1_1: String = define("openai", Audio, "gpt-live-1.1")

  // GPT-Live-1.2 (created 2026-12-15): the Live API's newest model - Realtime API only, not a
  // chat model
  val gpt_live_1_2: String = define("openai", Audio, "gpt-live-1.2")

  // Scheduled for retirement and still served - moved to the graveyard once shut down
  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-02-26 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val whisper_1: String = define("openai", Audio, "whisper-1", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-01-06 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val tts_1: String = define("openai", Audio, "tts-1", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-01-06 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val tts_1_hd: String = define("openai", Audio, "tts-1-hd", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-02-26 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4o_transcribe: String =
    define("openai", Audio, "gpt-4o-transcribe", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-02-26 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4o_mini_transcribe: String =
    define("openai", Audio, "gpt-4o-mini-transcribe", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-01-20 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4o_mini_transcribe_2025_03_20: String =
    define("openai", Audio, "gpt-4o-mini-transcribe-2025-03-20", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-02-26 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_4o_mini_transcribe_2025_12_15: String =
    define("openai", Audio, "gpt-4o-mini-transcribe-2025-12-15", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-02-26 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4o_transcribe_diarize: String =
    define("openai", Audio, "gpt-4o-transcribe-diarize", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-01-06 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_4o_mini_tts: String = define("openai", Audio, "gpt-4o-mini-tts", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-01-06 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_4o_mini_tts_2025_12_15: String =
    define("openai", Audio, "gpt-4o-mini-tts-2025-12-15", deprecated = true)

  // full-duplex voice model (API launch 2026-09-08) - Realtime API only, not a chat model
  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-06-01 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_live_1: String = define("openai", Audio, "gpt-live-1", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-01-20 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_audio: String = define("openai", Audio, "gpt-audio", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-01-20 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_audio_2025_08_28: String =
    define("openai", Audio, "gpt-audio-2025-08-28", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-01-20 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_audio_mini_2025_12_15: String =
    define("openai", Audio, "gpt-audio-mini-2025-12-15", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-01-20 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_realtime: String = define("openai", Audio, "gpt-realtime", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-06-01 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_realtime_2: String = define("openai", Audio, "gpt-realtime-2", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-01-20 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_realtime_2025_08_28: String =
    define("openai", Audio, "gpt-realtime-2025-08-28", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-01-20 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_realtime_mini_2025_12_15: String =
    define("openai", Audio, "gpt-realtime-mini-2025-12-15", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-01-20 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_audio_mini: String = define("openai", Audio, "gpt-audio-mini", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by OpenAI on 2027-01-20 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_realtime_mini: String =
    define("openai", Audio, "gpt-realtime-mini", deprecated = true)
}

/**
 * OpenAI's models on its own API (chat / Responses, embeddings, images, video, audio,
 * moderation, decisions): the moderation and guard models
 * ([[io.cequence.openaiscala.domain.Models.openai]]).
 */
trait OpenAIModerationModels {
  val omni_moderation_latest: String = define("openai", Moderation, "omni-moderation-latest")

  val omni_moderation_2024_09_26: String =
    define("openai", Moderation, "omni-moderation-2024-09-26")
}

/**
 * OpenAI's models on its own API (chat / Responses, embeddings, images, video, audio,
 * moderation, decisions): the decision models
 * ([[io.cequence.openaiscala.domain.Models.openai]]`.decision` - `gpt-6-luna` is an LLM too).
 */
trait OpenAIDecisionModels {
  val gpt_6_luna: String = define("openai", Decision, "gpt-6-luna")
}

/**
 * OpenAI's models on its own API (chat / Responses, embeddings, images, video, audio,
 * moderation, decisions): retired - the LLMs
 * ([[io.cequence.openaiscala.domain.Models.openai.graveyard]]).
 */
trait OpenAILlmGraveyard {
  // Ada
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val ada: String = define("openai", Llm, "ada", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val ada_code_search_code: String =
    define("openai", Llm, "ada-code-search-code", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val ada_code_search_text: String =
    define("openai", Llm, "ada-code-search-text", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val ada_search_document: String =
    define("openai", Llm, "ada-search-document", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val ada_search_query: String = define("openai", Llm, "ada-search-query", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val ada_similarity: String = define("openai", Llm, "ada-similarity", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val ada_2020_05_03: String = define("openai", Llm, "ada:2020-05-03", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val code_search_ada_code_001: String =
    define("openai", Llm, "code-search-ada-code-001", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val code_search_ada_text_001: String =
    define("openai", Llm, "code-search-ada-text-001", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_search_ada_doc_001: String =
    define("openai", Llm, "text-search-ada-doc-001", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_search_ada_query_001: String =
    define("openai", Llm, "text-search-ada-query-001", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_ada_001: String = define("openai", Llm, "text-ada-001", deprecated = true)

  //  val text_ada_001 = "text-ada:001"
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_similarity_ada_001: String =
    define("openai", Llm, "text-similarity-ada-001", deprecated = true)

  // Babbage
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val babbage: String = define("openai", Llm, "babbage", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val babbage_code_search_code: String =
    define("openai", Llm, "babbage-code-search-code", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val babbage_code_search_text: String =
    define("openai", Llm, "babbage-code-search-text", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val babbage_search_document: String =
    define("openai", Llm, "babbage-search-document", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val babbage_search_query: String =
    define("openai", Llm, "babbage-search-query", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val babbage_similarity: String =
    define("openai", Llm, "babbage-similarity", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val babbage_2020_05_03: String =
    define("openai", Llm, "babbage:2020-05-03", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val code_search_babbage_code_001: String =
    define("openai", Llm, "code-search-babbage-code-001", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val code_search_babbage_text_001: String =
    define("openai", Llm, "code-search-babbage-text-001", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_babbage_001: String = define("openai", Llm, "text-babbage-001", deprecated = true)

  //  val text_babbage_001 = "text-babbage:001"
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_search_babbage_doc_001: String =
    define("openai", Llm, "text-search-babbage-doc-001", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_search_babbage_query_001: String =
    define("openai", Llm, "text-search-babbage-query-001", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_similarity_babbage_001: String =
    define("openai", Llm, "text-similarity-babbage-001", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-09-28 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val babbage_002: String = define("openai", Llm, "babbage-002", deprecated = true)

  // Curie
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val curie: String = define("openai", Llm, "curie", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val curie_instruct_beta: String =
    define("openai", Llm, "curie-instruct-beta", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val curie_search_document: String =
    define("openai", Llm, "curie-search-document", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val curie_search_query: String =
    define("openai", Llm, "curie-search-query", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val curie_similarity: String = define("openai", Llm, "curie-similarity", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val curie_2020_05_03: String = define("openai", Llm, "curie:2020-05-03", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val if_curie_v2: String = define("openai", Llm, "if-curie-v2", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_curie_001: String = define("openai", Llm, "text-curie-001", deprecated = true)

  //  val text_curie_001 = "text-curie:001"
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_search_curie_doc_001: String =
    define("openai", Llm, "text-search-curie-doc-001", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_search_curie_query_001: String =
    define("openai", Llm, "text-search-curie-query-001", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_similarity_curie_001: String =
    define("openai", Llm, "text-similarity-curie-001", deprecated = true)

  // Davinci
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val davinci: String = define("openai", Llm, "davinci", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val davinci_if_3_0_0: String = define("openai", Llm, "davinci-if:3.0.0", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val davinci_instruct_beta: String =
    define("openai", Llm, "davinci-instruct-beta", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val davinci_instruct_beta_2_0_0: String =
    define("openai", Llm, "davinci-instruct-beta:2.0.0", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val davinci_search_document: String =
    define("openai", Llm, "davinci-search-document", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val davinci_search_query: String =
    define("openai", Llm, "davinci-search-query", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val davinci_similarity: String =
    define("openai", Llm, "davinci-similarity", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val davinci_2020_05_03: String =
    define("openai", Llm, "davinci:2020-05-03", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-09-28 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val davinci_002: String = define("openai", Llm, "davinci-002", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val code_davinci_001: String = define("openai", Llm, "code-davinci-001", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val code_davinci_002: String = define("openai", Llm, "code-davinci-002", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val code_davinci_edit_001: String =
    define("openai", Llm, "code-davinci-edit-001", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val if_davinci_v2: String = define("openai", Llm, "if-davinci-v2", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val if_davinci_3_0_0: String = define("openai", Llm, "if-davinci:3.0.0", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_davinci_001: String = define("openai", Llm, "text-davinci-001", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_davinci_002: String = define("openai", Llm, "text-davinci-002", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_davinci_003: String = define("openai", Llm, "text-davinci-003", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_davinci_edit_001: String =
    define("openai", Llm, "text-davinci-edit-001", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_davinci_insert_001: String =
    define("openai", Llm, "text-davinci-insert-001", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_davinci_insert_002: String =
    define("openai", Llm, "text-davinci-insert-002", deprecated = true)

  //  val text_davinci_001 = "text-davinci:001"
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_search_davinci_doc_001: String =
    define("openai", Llm, "text-search-davinci-doc-001", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_search_davinci_query_001: String =
    define("openai", Llm, "text-search-davinci-query-001", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_similarity_davinci_001: String =
    define("openai", Llm, "text-similarity-davinci-001", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-07-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4o_mini_search_preview_2025_03_11: String =
    define("openai", Llm, "gpt-4o-mini-search-preview-2025-03-11", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-07-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4o_search_preview_2025_03_11: String =
    define("openai", Llm, "gpt-4o-search-preview-2025-03-11", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4o_mini_vision_preview: String =
    define("openai", Llm, "gpt-4o-mini-vision-preview", deprecated = true)

  // 128K context (with training data upto April 2023)
  // includes supports for vision in addition to gpt-4-turbo capabilities
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4_vision_preview: String =
    define("openai", Llm, "gpt-4-vision-preview", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4_1106_vision_preview: String =
    define("openai", Llm, "gpt-4-1106-vision-preview", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-07-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val computer_use_preview: String =
    define("openai", Llm, "computer-use-preview", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-07-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val computer_use_preview_2025_03_11: String =
    define("openai", Llm, "computer-use-preview-2025-03-11", deprecated = true)

  // GPT-3.5 (ChatGPT)
  // The default 'gpt-3.5-turbo' will point to gpt-3.5-turbo-0125 starting Feb 15th.
  @deprecated(
    "Shut down by OpenAI on 2026-10-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_3_5_turbo: String = define("openai", Llm, "gpt-3.5-turbo", deprecated = true)

  @deprecated("supported till 09/13/2023, 4k context (March 1st snapshot)", "2.1.0")
  val gpt_3_5_turbo_0301: String =
    define("openai", Llm, "gpt-3.5-turbo-0301", deprecated = true)

  // 4k context (June 13th snapshot), fine-tuned for function calling
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_3_5_turbo_0613: String =
    define("openai", Llm, "gpt-3.5-turbo-0613", deprecated = true)

  // 16k context
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_3_5_turbo_16k: String = define("openai", Llm, "gpt-3.5-turbo-16k", deprecated = true)

  // 16k context (June 13th snapshot), fine-tuned for function calling
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_3_5_turbo_16k_0613: String =
    define("openai", Llm, "gpt-3.5-turbo-16k-0613", deprecated = true)

  // 16k context (Jan 25th 2024 snapshot)
  @deprecated(
    "Shut down by OpenAI on 2026-10-23 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_3_5_turbo_0125: String =
    define("openai", Llm, "gpt-3.5-turbo-0125", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_3_5_turbo_instruct_0914: String =
    define("openai", Llm, "gpt-3.5-turbo-instruct-0914", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-09-28 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_3_5_turbo_instruct: String =
    define("openai", Llm, "gpt-3.5-turbo-instruct", deprecated = true)

  // 16k context, gpt_3_5_turbo will point to this model from Dec 11, 2023
  @deprecated(
    "Shut down by OpenAI on 2026-09-28 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_3_5_turbo_1106: String =
    define("openai", Llm, "gpt-3.5-turbo-1106", deprecated = true)

  // O models - Q*/Strawberry
  @deprecated(
    "Shut down by OpenAI on 2026-10-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val o4_mini: String = define("openai", Llm, "o4-mini", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-07-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val o4_mini_deep_research: String =
    define("openai", Llm, "o4-mini-deep-research", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-07-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val o4_mini_deep_research_2025_06_26: String =
    define("openai", Llm, "o4-mini-deep-research-2025-06-26", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-10-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val o4_mini_2025_04_16: String =
    define("openai", Llm, "o4-mini-2025-04-16", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-07-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val o3_deep_research_2025_06_26: String =
    define("openai", Llm, "o3-deep-research-2025-06-26", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-07-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val o3_deep_research: String = define("openai", Llm, "o3-deep-research", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-10-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val o3_mini: String = define("openai", Llm, "o3-mini", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-10-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val o3_mini_2025_01_31: String =
    define("openai", Llm, "o3-mini-2025-01-31", deprecated = true)

  // High-compute version of o3-mini
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val o3_mini_high: String = define("openai", Llm, "o3-mini-high", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-10-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val o1: String = define("openai", Llm, "o1", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-10-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val o1_2024_12_17: String = define("openai", Llm, "o1-2024-12-17", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val o1_preview: String = define("openai", Llm, "o1-preview", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val o1_preview_2024_09_12: String =
    define("openai", Llm, "o1-preview-2024-09-12", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val o1_mini: String = define("openai", Llm, "o1-mini", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val o1_mini_2024_09_12: String =
    define("openai", Llm, "o1-mini-2024-09-12", deprecated = true)

  // High-compute version of o1 for advanced reasoning
  @deprecated(
    "Shut down by OpenAI on 2026-10-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val o1_pro: String = define("openai", Llm, "o1-pro", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-10-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val o1_pro_2025_03_19: String = define("openai", Llm, "o1-pro-2025-03-19", deprecated = true)

  // GPT-5.3
  @deprecated(
    "Shut down by OpenAI on 2026-08-10 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_5_3_chat_latest: String =
    define("openai", Llm, "gpt-5.3-chat-latest", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-08-10 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_5_2_chat_latest: String =
    define("openai", Llm, "gpt-5.2-chat-latest", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-07-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_5_2_codex: String = define("openai", Llm, "gpt-5.2-codex", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-07-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_5_1_codex_mini: String =
    define("openai", Llm, "gpt-5.1-codex-mini", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-07-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_5_1_codex_max: String = define("openai", Llm, "gpt-5.1-codex-max", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-07-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_5_1_chat_latest: String =
    define("openai", Llm, "gpt-5.1-chat-latest", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-07-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_5_1_codex: String = define("openai", Llm, "gpt-5.1-codex", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-07-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_5_chat_latest: String = define("openai", Llm, "gpt-5-chat-latest", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-07-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_5_codex: String = define("openai", Llm, "gpt-5-codex", deprecated = true)

  // GPT-4.5
  // currently points to gpt-4.5-preview-2025-02-27
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4_5_preview: String = define("openai", Llm, "gpt-4.5-preview", deprecated = true)

  // 128k context, knowledge cutoff is Oct 2023
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4_5_preview_2025_02_27: String =
    define("openai", Llm, "gpt-4.5-preview-2025-02-27", deprecated = true)

  // 1,047,576 context window, 32,768 max output tokens, Jun 01, 2024 knowledge cutoff
  @deprecated(
    "Shut down by OpenAI on 2026-10-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4_1_nano: String = define("openai", Llm, "gpt-4.1-nano", deprecated = true)

  // 1,047,576 context window, 32,768 max output tokens, Jun 01, 2024 knowledge cutoff
  @deprecated(
    "Shut down by OpenAI on 2026-10-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4_1_nano_2025_04_14: String =
    define("openai", Llm, "gpt-4.1-nano-2025-04-14", deprecated = true)

  // GPT-4
  // web search
  @deprecated(
    "Shut down by OpenAI (the alias answers 404 \"deprecated\" as of 2026-09-26) - use gpt-5-search-api",
    "1.4.0"
  )
  val gpt_4o_search_preview: String =
    define("openai", Llm, "gpt-4o-search-preview", deprecated = true)

  // web search
  @deprecated(
    "Shut down by OpenAI (the alias answers 404 \"deprecated\" as of 2026-09-26) - use gpt-5-search-api",
    "1.4.0"
  )
  val gpt_4o_mini_search_preview: String =
    define("openai", Llm, "gpt-4o-mini-search-preview", deprecated = true)

  // context window: 128,000 tokens, output tokens:	4,096 tokens, Up to Oct 2023
  @deprecated(
    "Shut down by OpenAI on 2026-10-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4o_2024_05_13: String = define("openai", Llm, "gpt-4o-2024-05-13", deprecated = true)

  // dynamic model continuously updated to the current version of GPT-4o in ChatGPT.
  // Intended for research and evaluation [2].	128,000 tokens	16,384 tokens	Up to Oct 2023
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val chatgpt_4o_latest: String = define("openai", Llm, "chatgpt-4o-latest", deprecated = true)

  // 8k context, uses the version 0301 till June 27th, then 0613
  @deprecated(
    "Shut down by OpenAI on 2026-10-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4: String = define("openai", Llm, "gpt-4", deprecated = true)

  @deprecated("supported till 09/13/2023, 8k context (March 14th snapshot)", "2.1.0")
  val gpt_4_0314: String = define("openai", Llm, "gpt-4-0314", deprecated = true)

  // 8k context (June 13th snapshot), fine-tuned for function calling
  @deprecated(
    "Shut down by OpenAI on 2026-10-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4_0613: String = define("openai", Llm, "gpt-4-0613", deprecated = true)

  // 32k context, uses the version 0314 till June 27th, then 0613
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4_32k: String = define("openai", Llm, "gpt-4-32k", deprecated = true)

  @deprecated("supported till 09/13/2023, 32k context (March 14th snapshot)", "2.1.0")
  val gpt_4_32k_0314: String = define("openai", Llm, "gpt-4-32k-0314", deprecated = true)

  // 32k context (June 13th snapshot), fine-tuned for function calling
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4_32k_0613: String = define("openai", Llm, "gpt-4-32k-0613", deprecated = true)

  // GPT-4 Turbo
  // The latest GPT-4 Turbo model with vision capabilities. Points to gpt-4-turbo-2024-04-09.
  @deprecated(
    "Shut down by OpenAI on 2026-10-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4_turbo: String = define("openai", Llm, "gpt-4-turbo", deprecated = true)

  // GPT-4 Turbo + Vision model (with training data up to Dec 2023)
  @deprecated(
    "Shut down by OpenAI on 2026-10-23 - see https://platform.openai.com/docs/deprecations",
    "2.1.0"
  )
  val gpt_4_turbo_2024_04_09: String =
    define("openai", Llm, "gpt-4-turbo-2024-04-09", deprecated = true)

  // name alias, which will always point to the latest GPT-4 Turbo preview model
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4_turbo_preview: String =
    define("openai", Llm, "gpt-4-turbo-preview", deprecated = true)

  // 128K context (with training data upto April 2023) - Nov 6th 2023 snapshot
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4_1106_preview: String =
    define("openai", Llm, "gpt-4-1106-preview", deprecated = true)

  // 128K context (with training data upto April 2023) - Jan 25th 2024 snapshot
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4_0125_preview: String =
    define("openai", Llm, "gpt-4-0125-preview", deprecated = true)

  // Other
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val code_cushman_001: String = define("openai", Llm, "code-cushman-001", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val code_cushman_002: String = define("openai", Llm, "code-cushman-002", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val cushman_2020_05_03: String =
    define("openai", Llm, "cushman:2020-05-03", deprecated = true)
}

/**
 * OpenAI's models on its own API (chat / Responses, embeddings, images, video, audio,
 * moderation, decisions): retired - the image models
 * ([[io.cequence.openaiscala.domain.Models.openai.graveyard]]).
 */
trait OpenAIImageGraveyard {
  // Image gen
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val dall_e_3: String = define("openai", Image, "dall-e-3", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val dall_e_2: String = define("openai", Image, "dall-e-2", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-12-01 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_image_1_mini: String = define("openai", Image, "gpt-image-1-mini", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-12-01 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_image_1_5: String = define("openai", Image, "gpt-image-1.5", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-12-01 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val chatgpt_image_latest: String =
    define("openai", Image, "chatgpt-image-latest", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-10-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_image_1: String = define("openai", Image, "gpt-image-1", deprecated = true)
}

/**
 * OpenAI's models on its own API (chat / Responses, embeddings, images, video, audio,
 * moderation, decisions): retired - the video models
 * ([[io.cequence.openaiscala.domain.Models.openai.graveyard]]).
 */
trait OpenAIVideoGraveyard {
  // Video gen
  @deprecated(
    "Shut down by OpenAI on 2026-09-24 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val sora_2: String = define("openai", Video, "sora-2", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-09-24 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val sora_2_pro: String = define("openai", Video, "sora-2-pro", deprecated = true)
}

/**
 * OpenAI's models on its own API (chat / Responses, embeddings, images, video, audio,
 * moderation, decisions): retired - the audio models (speech, transcription, realtime)
 * ([[io.cequence.openaiscala.domain.Models.openai.graveyard]]).
 */
trait OpenAIAudioGraveyard {
  // Audio
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val audio_transcribe_001: String =
    define("openai", Audio, "audio-transcribe-001", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val audio_transcribe_deprecated: String =
    define("openai", Audio, "audio-transcribe-deprecated", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val whisper_1_2: String = define("openai", Audio, "whisper-1.2", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val canary_tts: String = define("openai", Audio, "canary-tts", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val canary_whisper: String = define("openai", Audio, "canary-whisper", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-07-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4o_mini_tts_2025_03_20: String =
    define("openai", Audio, "gpt-4o-mini-tts-2025-03-20", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4o_mini_audio_preview: String =
    define("openai", Audio, "gpt-4o-mini-audio-preview", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4o_mini_voice_preview: String =
    define("openai", Audio, "gpt-4o-mini-voice-preview", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4o_audio_preview: String =
    define("openai", Audio, "gpt-4o-audio-preview", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4o_realtime_preview: String =
    define("openai", Audio, "gpt-4o-realtime-preview", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4o_realtime_2024_12_17: String =
    define("openai", Audio, "gpt-4o-realtime-2024-12-17", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_4o_realtime_2024_10_01_preview: String =
    define("openai", Audio, "gpt-4o-realtime-2024-10-01-preview", deprecated = true)

  @deprecated(
    "Shut down by OpenAI on 2026-07-23 - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_audio_mini_2025_10_06: String =
    define("openai", Audio, "gpt-audio-mini-2025-10-06", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val gpt_realtime_mini_2025_10_06: String =
    define("openai", Audio, "gpt-realtime-mini-2025-10-06", deprecated = true)
}

/**
 * OpenAI's models on its own API (chat / Responses, embeddings, images, video, audio,
 * moderation, decisions): retired - the moderation and guard models
 * ([[io.cequence.openaiscala.domain.Models.openai.graveyard]]).
 */
trait OpenAIModerationGraveyard {
  // Moderation
  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_moderation_latest: String =
    define("openai", Moderation, "text-moderation-latest", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_moderation_stable: String =
    define("openai", Moderation, "text-moderation-stable", deprecated = true)

  @deprecated(
    "No longer served by OpenAI - see https://platform.openai.com/docs/deprecations",
    "1.4.0"
  )
  val text_moderation_007: String =
    define("openai", Moderation, "text-moderation-007", deprecated = true)
}
