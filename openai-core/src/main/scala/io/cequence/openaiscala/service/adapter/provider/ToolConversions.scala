package io.cequence.openaiscala.service.adapter.provider

import io.cequence.openaiscala.domain.AssistantTool.FunctionTool
import io.cequence.openaiscala.domain.{ChatCompletionTool, JsonSchema}

private[openaiscala] object ToolConversions {

  /**
   * A non-strict function tool's nullable fields as optional ones - for the hosts whose models
   * mishandle a nullable union (`anyOf` with null) in tool parameters. Live 2026-11-03, right
   * answers of 6 calls per form on a derived schema: Cerebras and Together gpt-oss-120b sent a
   * nullable object as a string (3 and 1 of 6), Meta Muse top-level nullable parameters as the
   * string "null" (3 of 6) - the optional form 6 of 6 on each. Elsewhere the `anyOf` form is
   * the better one: Groq 6 vs 1, Fireworks 6 vs 0, xAI 6 vs 4, Mistral 6 vs 5, OpenAI 6 vs 6.
   */
  val optionalFields: ChatCompletionTool => ChatCompletionTool = {
    case tool: FunctionTool if !tool.strict.contains(true) =>
      tool.copy(parameters = JsonSchema.optionalFields(tool.parameters))
    case other =>
      other
  }
}
