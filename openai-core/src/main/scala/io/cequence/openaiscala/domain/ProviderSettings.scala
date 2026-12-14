package io.cequence.openaiscala.domain

import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettings

/**
 * A provider with an OpenAI-compatible chat completions API.
 *
 * @param coreUrl
 *   the base URL
 * @param apiKeyEnvVariable
 *   the env. variable with the API key
 * @param settingsConversion
 *   adjusts the settings of each call to what the provider's models take
 * @param toolConversion
 *   adjusts each tool of a call the same way
 *
 * A service factory given these provider settings applies both conversions to the sync calls
 * and the streams.
 */
case class ProviderSettings(
  coreUrl: String,
  apiKeyEnvVariable: String,
  settingsConversion: CreateChatCompletionSettings => CreateChatCompletionSettings =
    identity[CreateChatCompletionSettings],
  toolConversion: ChatCompletionTool => ChatCompletionTool = identity[ChatCompletionTool]
)
