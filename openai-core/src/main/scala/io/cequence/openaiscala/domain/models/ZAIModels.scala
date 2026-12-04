// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * Z.ai's (Zhipu AI's) GLM models: the LLMs ([[io.cequence.openaiscala.domain.Models.zai]]).
 */
trait ZAILlmModels {
  // Zhipu AI / GLM
  val glm_4_6: String = define("zai", Llm, "glm-4.6")

  val glm_4_7: String = define("zai", Llm, "glm-4.7")

  val zhipu_glm_4_6: String = define("zai", Llm, "zhipu/glm-4.6")

  val zhipu_glm_4_7: String = define("zai", Llm, "zhipu/glm-4.7")
}
