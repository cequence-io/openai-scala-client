// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * Mistral AI's models on its own API (incl. the GLM / DeepSeek models it hosts): the LLMs
 * ([[io.cequence.openaiscala.domain.Models.mistral]]).
 */
trait MistralLlmModels {
  // Mistral - ids as listed by `GET /v1/models` on 2026-09-10; the `*-latest` aliases are
  // rolling pointers
  // Mistral Large 4 (public preview 2026-10-06, open weights promised for the end of October;
  // live-verified 2026-10-07): 1.05T parameters / 52B active, vision, 512k context per
  // /v1/models (1M per the docs), $0.68 / $2.09 per MTok (sale; $1.36 / $4.18 list). Reasons by
  // default and then answers `content` as a list of thinking / text chunks;
  // reasoning_effort only `low` / `medium` / `high` (since 2026-11); json_schema, tools (auto /
  // required / named), images, prefix; `max_completion_tokens` is a 422.
  // `mistral-large-latest` is this model too (live 2026-12-22), before it was Large 3
  val mistral_large_4: String = define("mistral", Llm, "mistral-large-4")

  val mistral_large_4_0: String =
    define("mistral", Llm, "mistral-large-4-0") // alias of mistral-large-4

  val mistral_medium_2604: String =
    define("mistral", Llm, "mistral-medium-2604") // Mistral Medium 3.5

  val mistral_medium_3_5: String =
    define("mistral", Llm, "mistral-medium-3.5") // Mistral (alias of mistral-medium-2604)

  val mistral_small_2603: String =
    define("mistral", Llm, "mistral-small-2603") // Mistral Small 4

  val ministral_14b_2512: String =
    define("mistral", Llm, "ministral-14b-2512") // Ministral 3 14B

  val ministral_8b_2512: String = define("mistral", Llm, "ministral-8b-2512") // Ministral 3 8B

  val ministral_3b_2512: String = define("mistral", Llm, "ministral-3b-2512") // Ministral 3 3B

  val ministral_14b_latest: String =
    define("mistral", Llm, "ministral-14b-latest") // Mistral (rolling alias)

  val ministral_8b_latest: String =
    define("mistral", Llm, "ministral-8b-latest") // Mistral (rolling alias)

  val ministral_3b_latest: String =
    define("mistral", Llm, "ministral-3b-latest") // Mistral (rolling alias)

  val magistral_medium_latest: String =
    define("mistral", Llm, "magistral-medium-latest") // Mistral (reasoning)

  val magistral_small_latest: String =
    define("mistral", Llm, "magistral-small-latest") // Mistral (reasoning)

  val mistral_code_latest: String =
    define("mistral", Llm, "mistral-code-latest") // Mistral (code)

  val mistral_code_fim_latest: String =
    define("mistral", Llm, "mistral-code-fim-latest") // Mistral (fill-in-the-middle)

  val mistral_vibe_cli_latest: String =
    define("mistral", Llm, "mistral-vibe-cli-latest") // Mistral (coding agent)

  val mistral_vibe_cli_fast: String =
    define("mistral", Llm, "mistral-vibe-cli-fast") // Mistral (coding agent)

  val mistral_vibe_cli_with_tools: String =
    define("mistral", Llm, "mistral-vibe-cli-with-tools") // Mistral (coding agent)

  // Mistral-hosted Z.ai GLM 5.3 (listed 2026-09-29; aliases "zai-glm-5", "zai-glm-latest")
  val mistral_zai_glm_5_3: String = define("mistral", Llm, "zai-glm-5-3")

  // Mistral-hosted Z.ai GLM 5.3 Flash (listed 2026-10-29, 1M context, vision; effort low /
  // high / max only, like GLM 5.3)
  val mistral_zai_glm_5_3_flash: String = define("mistral", Llm, "zai-glm-5-3-flash")

  // Mistral-hosted DeepSeek V4.1 Flash 1017 (listed 2026-10-29, 1M context, vision; effort
  // none / low / high / xhigh / max - minimal and medium are 400s there)
  val mistral_deepseek_v4_1_flash_1017: String =
    define("mistral", Llm, "deepseek-v4-1-flash-1017")

  // Mistral 5 Flash / Nano (listed 2026-12-17; aliases `mistral-5-0-flash` / `-0-nano`; 1M
  // context, vision, tools; OpenRouter `mistralai/mistral-5-flash` $0.084 / $0.24 and
  // `-nano` $0.042 / $0.12 per 1M). Live 2026-12-22 (raw): always reason, effort low / high /
  // max only (none / minimal / medium / xhigh 400s), temperature only 1 ("controlled by
  // reasoning_effort"), logprobs a 400 - all handled by `ChatProviderSettings.mistral`; stop,
  // n, tools (incl. required) and strict json_schema (enforced) work; content comes as thinking
  // + text chunks
  val mistral_5_flash: String = define("mistral", Llm, "mistral-5-flash")

  val mistral_5_0_flash: String =
    define("mistral", Llm, "mistral-5-0-flash") // alias of mistral-5-flash

  val mistral_5_nano: String = define("mistral", Llm, "mistral-5-nano")

  val mistral_5_0_nano: String =
    define("mistral", Llm, "mistral-5-0-nano") // alias of mistral-5-nano

  // rolling alias (resolves to the current Mistral Large)
  val mistral_large_latest: String = define("mistral", Llm, "mistral-large-latest") // Mistral

  // rolling alias (resolves to the current Mistral Medium)
  val mistral_medium_latest: String =
    define("mistral", Llm, "mistral-medium-latest") // Mistral

  // rolling alias (resolves to the current Mistral Small)
  val mistral_small_latest: String = define("mistral", Llm, "mistral-small-latest") // Mistral

  // listed 2026-12-03: Mistral-hosted Z.ai GLM 5.4 (reasoning_effort low / high / max only, live
  // 2026-12-22; it took every value on 2026-12-03)
  val mistral_zai_glm_5_4: String = define("mistral", Llm, "zai-glm-5-4")

  // Scheduled for retirement and still served - moved to the graveyard once shut down
  @deprecated(
    "Scheduled for shutdown by Mistral on 2027-04-30 - see https://docs.mistral.ai/getting-started/models/models_overview/",
    "2.1.0"
  )
  val mistral_large_2512: String =
    define("mistral", Llm, "mistral-large-2512", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by Mistral on 2026-12-31 - see https://docs.mistral.ai/getting-started/models/models_overview/",
    "2.1.0"
  )
  val codestral_2508: String =
    define("mistral", Llm, "codestral-2508", deprecated = true)

  @deprecated(
    "Scheduled for shutdown by Mistral on 2026-12-31 - see https://docs.mistral.ai/getting-started/models/models_overview/",
    "2.1.0"
  )
  val codestral_latest: String =
    define("mistral", Llm, "codestral-latest", deprecated = true)
}

/**
 * Mistral AI's models on its own API (incl. the GLM / DeepSeek models it hosts): the embedding
 * models ([[io.cequence.openaiscala.domain.Models.mistral]]).
 */
trait MistralEmbeddingModels {
  val mistral_embed: String =
    define("mistral", Embedding, "mistral-embed") // Mistral (embeddings)

  val codestral_embed: String =
    define("mistral", Embedding, "codestral-embed") // Mistral (code embeddings)
}

/**
 * Mistral AI's models on its own API (incl. the GLM / DeepSeek models it hosts): the audio
 * models (speech, transcription, realtime)
 * ([[io.cequence.openaiscala.domain.Models.mistral]]).
 */
trait MistralAudioModels {
  val voxtral_small_2507: String =
    define("mistral", Audio, "voxtral-small-2507") // Mistral (audio understanding)

  val voxtral_mini_realtime_2602: String =
    define("mistral", Audio, "voxtral-mini-realtime-2602") // Mistral (realtime audio)

  val voxtral_mini_transcribe_3: String =
    define("mistral", Audio, "voxtral-mini-transcribe-3") // transcription

  val voxtral_mini_transcribe_3_0: String =
    define("mistral", Audio, "voxtral-mini-transcribe-3-0") // transcription

  val voxtral_mini_transcribe_realtime_3: String =
    define("mistral", Audio, "voxtral-mini-transcribe-realtime-3") // realtime transcription

  val voxtral_mini_transcribe_realtime_3_0: String =
    define("mistral", Audio, "voxtral-mini-transcribe-realtime-3-0") // realtime transcription

  val voxtral_mini_tts_3: String =
    define("mistral", Audio, "voxtral-mini-tts-3") // text-to-speech

  val voxtral_mini_tts_3_0: String =
    define("mistral", Audio, "voxtral-mini-tts-3-0") // text-to-speech

  val voxtral_small_transcribe_3: String =
    define("mistral", Audio, "voxtral-small-transcribe-3") // transcription

  val voxtral_small_transcribe_3_0: String =
    define("mistral", Audio, "voxtral-small-transcribe-3-0") // transcription

  // Scheduled for retirement and still served - moved to the graveyard once shut down
  @deprecated(
    "Scheduled for shutdown by Mistral on 2027-04-30 - see https://docs.mistral.ai/getting-started/models/models_overview/",
    "2.1.0"
  )
  val voxtral_mini_2602: String = define(
    "mistral",
    Audio,
    "voxtral-mini-2602",
    deprecated = true
  )

  @deprecated(
    "Scheduled for shutdown by Mistral on 2027-04-30 - see https://docs.mistral.ai/getting-started/models/models_overview/",
    "2.1.0"
  )
  val voxtral_mini_transcribe_realtime_2602: String = define(
    "mistral",
    Audio,
    "voxtral-mini-transcribe-realtime-2602",
    deprecated = true
  )

  @deprecated(
    "Scheduled for shutdown by Mistral on 2027-04-30 - see https://docs.mistral.ai/getting-started/models/models_overview/",
    "2.1.0"
  )
  val voxtral_mini_tts_2603: String = define(
    "mistral",
    Audio,
    "voxtral-mini-tts-2603",
    deprecated = true
  )
}

/**
 * Mistral AI's models on its own API (incl. the GLM / DeepSeek models it hosts): the
 * moderation and guard models ([[io.cequence.openaiscala.domain.Models.mistral]]).
 */
trait MistralModerationModels {
  val mistral_moderation_2603: String =
    define("mistral", Moderation, "mistral-moderation-2603") // Mistral (moderation)
}

/**
 * Mistral AI's models on its own API (incl. the GLM / DeepSeek models it hosts): the other
 * models (OCR, ...) ([[io.cequence.openaiscala.domain.Models.mistral]]).
 */
trait MistralOtherModels {
  val mistral_ocr_4_1: String =
    define("mistral", Other, "mistral-ocr-4-1") // Mistral OCR 4.1 (GA 2026-08-31)

  val mistral_ocr_2512: String = define("mistral", Other, "mistral-ocr-2512") // Mistral OCR 3

  val mistral_ocr_latest: String =
    define("mistral", Other, "mistral-ocr-latest") // Mistral (rolling alias)

  // listed 2026-12-03 - OCR 3 and the Voxtral 3 family
  val mistral_ocr_3: String = define("mistral", Other, "mistral-ocr-3") // OCR

  val mistral_ocr_3_0: String = define("mistral", Other, "mistral-ocr-3-0") // OCR
}

/**
 * Mistral AI's models on its own API (incl. the GLM / DeepSeek models it hosts): retired - the
 * LLMs ([[io.cequence.openaiscala.domain.Models.mistral.graveyard]]).
 */
trait MistralLlmGraveyard { // Mistral Large 3

  // not in the /models listing any more but still resolves (live-verified 2026-09-10)
  @deprecated(
    "Shut down by Mistral on 2026-08-31 - see https://docs.mistral.ai/getting-started/models/models_overview/",
    "2.1.0"
  )
  val mistral_medium_2508: String =
    define("mistral", Llm, "mistral-medium-2508", deprecated = true) // Mistral Medium 3.1
  // Mistral (code)
  // Mistral (rolling alias)

  @deprecated(
    "Shut down by Mistral on 2026-10-31 - see https://docs.mistral.ai/getting-started/models/models_overview/",
    "2.1.0"
  )
  val mistral_zai_glm_5_2: String = define(
    "mistral",
    Llm,
    "zai-glm-5-2",
    deprecated = true
  ) // Mistral-hosted Z.ai GLM 5.2 (also "glm-5-2")

  // Mistral (Lean 4 proof engineering) - "labs-leanstral-1-5" is now an alias of 1.5.1
  @deprecated(
    "Shut down by Mistral on 2026-09-30 - see https://docs.mistral.ai/getting-started/models/models_overview/",
    "2.1.0"
  )
  val labs_leanstral_1_5_1: String =
    define("mistral", Llm, "labs-leanstral-1-5-1", deprecated = true)

  @deprecated(
    "Shut down by Mistral on 2026-09-30 - see https://docs.mistral.ai/getting-started/models/models_overview/",
    "2.1.0"
  )
  val labs_leanstral_1_5: String = define(
    "mistral",
    Llm,
    "labs-leanstral-1-5",
    deprecated = true
  ) // Mistral (Lean 4 proof engineering; retires 2026-09-30)

  @deprecated("not listed by the Mistral models endpoint as of 2026-09-10", "2.1.0")
  val mistral_large_2407: String =
    define("mistral", Llm, "mistral-large-2407", deprecated = true) // Mistral

  @deprecated("not listed by the Mistral models endpoint as of 2026-09-10", "2.1.0")
  val mistral_large_240: String =
    define("mistral", Llm, "mistral-large-240", deprecated = true) // Mistral

  @deprecated("not listed by the Mistral models endpoint as of 2026-09-10", "2.1.0")
  val mistral_medium_2312: String =
    define("mistral", Llm, "mistral-medium-2312", deprecated = true) // Mistral

  @deprecated("not listed by the Mistral models endpoint as of 2026-09-10", "2.1.0")
  val mistral_small_2402: String =
    define("mistral", Llm, "mistral-small-2402", deprecated = true) // Mistral

  // open-mistral-nemo: currently points to open-mistral-nemo-2407.
  @deprecated("not listed by the Mistral models endpoint as of 2026-09-10", "2.1.0")
  val open_mistral_nemo: String =
    define("mistral", Llm, "open-mistral-nemo", deprecated = true) // Mistral

  @deprecated("not listed by the Mistral models endpoint as of 2026-09-10", "2.1.0")
  val open_mistral_nemo_2407: String =
    define("mistral", Llm, "open-mistral-nemo-2407", deprecated = true) // Mistral

  @deprecated(
    "No longer served by Mistral - see https://docs.mistral.ai/getting-started/models/models_overview/",
    "2.1.0"
  )
  val mistral_large: String = define("mistral", Llm, "mistral-large", deprecated = true)
}

/**
 * Mistral AI's models on its own API (incl. the GLM / DeepSeek models it hosts): retired - the
 * audio models (speech, transcription, realtime)
 * ([[io.cequence.openaiscala.domain.Models.mistral.graveyard]]).
 */
trait MistralAudioGraveyard { // Mistral (audio transcription)
  // Mistral (realtime transcription)
  // Mistral (text-to-speech)
}

/**
 * Mistral AI's models on its own API (incl. the GLM / DeepSeek models it hosts): retired - the
 * other models (OCR, ...) ([[io.cequence.openaiscala.domain.Models.mistral.graveyard]]).
 */
trait MistralOtherGraveyard {
  @deprecated(
    "Shut down by Mistral on 2026-09-30 - see https://docs.mistral.ai/getting-started/models/models_overview/",
    "2.1.0"
  )
  val mistral_ocr_4_0: String =
    define("mistral", Other, "mistral-ocr-4-0", deprecated = true) // Mistral OCR 4.0
}
