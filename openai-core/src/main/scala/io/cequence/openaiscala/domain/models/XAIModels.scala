// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/** xAI's Grok models: the LLMs ([[io.cequence.openaiscala.domain.Models.xai]]). */
trait XAILlmModels {
  // Grok
  // Grok 4.7 (listed by xAI 2026-09-26): json_schema and reasoning_effort accepted,
  // presence_penalty rejected
  val grok_4_7: String = define("xai", Llm, "grok-4.7")

  // Grok 4.6 (2026-08-12): 500K context, knowledge cutoff 2026-02-01, reasoning effort
  // low/medium/high/xhigh - xAI's current flagship for coding and agentic work
  val grok_4_6: String = define("xai", Llm, "grok-4.6")

  // Grok 4.5 (2026-07): 500K context, coding / agent workflows
  val grok_4_5: String = define("xai", Llm, "grok-4.5")

  val grok_4_5_latest: String = define("xai", Llm, "grok-4.5-latest")

  // Grok Build 0.1: 256K context, xAI's coding-agent model
  val grok_build_0_1: String = define("xai", Llm, "grok-build-0.1")

  // context 1,000,000
  val grok_4_3: String = define("xai", Llm, "grok-4.3")

  val grok_4_3_latest: String = define("xai", Llm, "grok-4.3-latest")

  val grok_4_20_0309_reasoning: String = define("xai", Llm, "grok-4.20-0309-reasoning")

  val grok_4_20_0309_non_reasoning: String = define("xai", Llm, "grok-4.20-0309-non-reasoning")

  val grok_4_20_multi_agent_0309: String = define("xai", Llm, "grok-4.20-multi-agent-0309")

  // stable aliases of the dated 4.20 ids above (live-verified 2026-09-11)
  val grok_4_20: String = define("xai", Llm, "grok-4.20") // -> grok-4.20-0309-reasoning

  val grok_4_20_non_reasoning: String = define("xai", Llm, "grok-4.20-non-reasoning")

  // multi-agent is rejected by the chat completions API ("Multi Agent requests are not
  // allowed on chat completions") - use it through the Responses API
  val grok_4_20_multi_agent: String = define("xai", Llm, "grok-4.20-multi-agent")
}

/** xAI's Grok models: the image models ([[io.cequence.openaiscala.domain.Models.xai]]). */
trait XAIImageModels {
  // Grok image / video gen
  val grok_imagine_image: String = define("xai", Image, "grok-imagine-image")

  val grok_imagine_image_quality: String = define("xai", Image, "grok-imagine-image-quality")

  val grok_imagine_image_2_0: String =
    define("xai", Image, "grok-imagine-image-2.0") // recommended for images
}

/** xAI's Grok models: the video models ([[io.cequence.openaiscala.domain.Models.xai]]). */
trait XAIVideoModels {
  val grok_imagine_video: String = define("xai", Video, "grok-imagine-video")

  val grok_imagine_video_1_5: String =
    define("xai", Video, "grok-imagine-video-1.5") // recommended for videos

  // listed 2026-12-03
  val grok_imagine_video_1_5_lite: String = define("xai", Video, "grok-imagine-video-1.5-lite")
}

/**
 * xAI's Grok models: the audio models (speech, transcription, realtime)
 * ([[io.cequence.openaiscala.domain.Models.xai]]).
 */
trait XAIAudioModels {
  // Grok voice (speech-to-speech)
  val grok_voice_think_fast_2_0: String = define("xai", Audio, "grok-voice-think-fast-2.0")
}

/**
 * xAI's Grok models: retired - the LLMs
 * ([[io.cequence.openaiscala.domain.Models.xai.graveyard]]).
 */
trait XAILlmGraveyard {
  // context 2,000,000
  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_4_1_fast_reasoning: String =
    define("xai", Llm, "grok-4-1-fast-reasoning", deprecated = true)

  // context 2,000,000
  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_4_1_fast_non_reasoning: String =
    define("xai", Llm, "grok-4-1-fast-non-reasoning", deprecated = true)

  // context 256,000
  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_4: String = define("xai", Llm, "grok-4", deprecated = true)

  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_4_latest: String = define("xai", Llm, "grok-4-latest", deprecated = true)

  // context 256,000
  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_4_0709: String = define("xai", Llm, "grok-4-0709", deprecated = true)

  // context 2,000,000
  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_4_fast_reasoning: String =
    define("xai", Llm, "grok-4-fast-reasoning", deprecated = true)

  // context 2,000,000
  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_4_fast_non_reasoning: String =
    define("xai", Llm, "grok-4-fast-non-reasoning", deprecated = true)

  // context 256,000
  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_code_fast_1: String = define("xai", Llm, "grok-code-fast-1", deprecated = true)

  // context 131,072
  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_3_beta: String = define("xai", Llm, "grok-3-beta", deprecated = true)

  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_3: String = define("xai", Llm, "grok-3", deprecated = true)

  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_3_latest: String = define("xai", Llm, "grok-3-latest", deprecated = true)

  // context 131,072
  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_3_fast_beta: String = define("xai", Llm, "grok-3-fast-beta", deprecated = true)

  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_3_fast: String = define("xai", Llm, "grok-3-fast", deprecated = true)

  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_3_fast_latest: String = define("xai", Llm, "grok-3-fast-latest", deprecated = true)

  // context 131,072
  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_3_mini_beta: String = define("xai", Llm, "grok-3-mini-beta", deprecated = true)

  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_3_mini: String = define("xai", Llm, "grok-3-mini", deprecated = true)

  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_3_mini_latest: String = define("xai", Llm, "grok-3-mini-latest", deprecated = true)

  // context 131,072
  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_3_mini_fast_beta: String =
    define("xai", Llm, "grok-3-mini-fast-beta", deprecated = true)

  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_3_mini_fast: String = define("xai", Llm, "grok-3-mini-fast", deprecated = true)

  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_3_mini_fast_latest: String =
    define("xai", Llm, "grok-3-mini-fast-latest", deprecated = true)

  // context 131072
  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_2_latest: String = define("xai", Llm, "grok-2-latest", deprecated = true)

  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_2: String = define("xai", Llm, "grok-2", deprecated = true)

  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_2_1212: String = define("xai", Llm, "grok-2-1212", deprecated = true)

  // context 131072
  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_beta: String = define("xai", Llm, "grok-beta", deprecated = true)

  // context 32768
  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_2_vision_latest: String =
    define("xai", Llm, "grok-2-vision-latest", deprecated = true)

  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_2_vision: String = define("xai", Llm, "grok-2-vision", deprecated = true)

  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_2_vision_1212: String = define("xai", Llm, "grok-2-vision-1212", deprecated = true)

  // context 8192
  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_vision_beta: String = define("xai", Llm, "grok-vision-beta", deprecated = true)
}

/**
 * xAI's Grok models: retired - the image models
 * ([[io.cequence.openaiscala.domain.Models.xai.graveyard]]).
 */
trait XAIImageGraveyard {
  @deprecated("not listed by the xAI models endpoint as of 2026-09-10", "2.1.0")
  val grok_imagine_image_pro: String =
    define("xai", Image, "grok-imagine-image-pro", deprecated = true)
}

/**
 * xAI's Grok models: retired - the audio models (speech, transcription, realtime)
 * ([[io.cequence.openaiscala.domain.Models.xai.graveyard]]).
 */
trait XAIAudioGraveyard {
  @deprecated("no longer served", "2.1.0")
  val grok_voice_think_fast_1_0: String =
    define("xai", Audio, "grok-voice-think-fast-1.0", deprecated = true)
}
