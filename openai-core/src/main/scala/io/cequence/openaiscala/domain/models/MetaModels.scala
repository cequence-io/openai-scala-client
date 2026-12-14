// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * Meta's Muse models on the Meta Model API: the LLMs
 * ([[io.cequence.openaiscala.domain.Models.meta]]).
 */
trait MetaLlmModels {
  // Meta Model API (`ChatProviderSettings.meta`: https://api.meta.ai/v1, `MODEL_API_KEY`):
  // Muse Wonder (2026-10-12, preview - Meta's most capable, for coding and long-horizon agentic
  // work) and Muse Spark (agentic / coding work at scale). Text, image, video, audio and PDF in,
  // text out, a 1,048,576-token context; they always reason - reasoning_effort minimal..max,
  // `none` is a 400, `max` on Muse Wonder and every Muse Spark 1.3 (not 1.2 / 1.1); json_schema
  // with constrained decoding; tool_choice "auto" only. A `-contributor` id is the cheaper
  // Contributor mode (prompts may train Meta's models). Muse Wonder Full is in Muse Code only.
  // Live-verified 2026-10-13 on the Meta Model API (examples/meta/MuseSmokeTest).
  val muse_wonder_1_0: String = define("meta", Llm, "muse-wonder-1.0")

  // Muse Ember (2026-11-09): the efficient execution model of the family (sub-agent tasks, tool
  // calls, routing); 1,048,576 context, 524,288 output, Standard mode only (no contributor id).
  // Live 2026-11-11: the Muse rules - reasoning always on and private, effort minimal..max (max
  // the default, `none` a 400), stop / logit_bias / logprobs / verbosity 400s, n = 1,
  // tool_choice "auto" only, strict json_schema enforced
  val muse_ember_1_0: String = define("meta", Llm, "muse-ember-1.0")

  // Muse Ember 1.1 (2026-12-08): Muse Ember's successor - higher agent / coding / multimodal
  // scores at about half the cost per task, token prices 30% lower. Live 2026-12-09 (raw): the
  // same Muse rules as 1.0 - reasoning always on and private, effort minimal..max (`none` a
  // 400), stop / logit_bias / logprobs / verbosity / n > 1 / unknown fields 400s, tool_choice
  // "auto" only, strict json_schema enforced, images read
  val muse_ember_1_1: String = define("meta", Llm, "muse-ember-1.1")

  val muse_spark_1_3: String = define("meta", Llm, "muse-spark-1.3")

  val muse_spark_1_3_contributor: String = define("meta", Llm, "muse-spark-1.3-contributor")

  val muse_spark_1_2: String = define("meta", Llm, "muse-spark-1.2")

  val muse_spark_1_2_contributor: String = define("meta", Llm, "muse-spark-1.2-contributor")

  val muse_spark_1_1: String = define("meta", Llm, "muse-spark-1.1")
}

/**
 * Meta's Muse models on the Meta Model API: the image models
 * ([[io.cequence.openaiscala.domain.Models.meta]]).
 */
trait MetaImageModels {
  // listed 2026-12-03
  val muse_image_1_0: String = define("meta", Image, "muse-image-1.0")
}

/**
 * Meta's Muse models on the Meta Model API: the audio models (speech, transcription, realtime)
 * ([[io.cequence.openaiscala.domain.Models.meta]]).
 */
trait MetaAudioModels {
  val muse_voice_transcribe_1_0: String =
    define("meta", Audio, "muse-voice-transcribe-1.0") // transcription
}

/**
 * Meta's Muse models on the Meta Model API: the other models (OCR, ...)
 * ([[io.cequence.openaiscala.domain.Models.meta]]).
 */
trait MetaOtherModels {
  val sam_3_1: String = define("meta", Other, "sam-3.1") // Segment Anything
}
