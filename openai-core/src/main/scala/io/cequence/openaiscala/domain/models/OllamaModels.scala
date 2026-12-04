// Generated from ModelId / NonOpenAIModelId (2.1.0); maintained by hand since.
package io.cequence.openaiscala.domain.models

import io.cequence.openaiscala.domain.ModelKind._

/**
 * The ids of a local Ollama: Google's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.google]]`.ollama`)
 * ([[io.cequence.openaiscala.domain.Models.ollama]]).
 */
trait OllamaGoogleLlmModels {
  val gemma: String = define("ollama", Llm, "gemma") // Ollama
}

/**
 * The ids of a local Ollama: Meta's LLMs (also
 * [[io.cequence.openaiscala.domain.Models.meta]]`.ollama`)
 * ([[io.cequence.openaiscala.domain.Models.ollama]]).
 */
trait OllamaMetaLlmModels {
  val llama2: String = define("ollama", Llm, "llama2") // Ollama
}

/**
 * The ids of a local Ollama: the LLMs of other makers
 * ([[io.cequence.openaiscala.domain.Models.ollama]]).
 */
trait OllamaOtherLlmModels {
  val medllama2: String = define("ollama", Llm, "medllama2") // Ollama
}
