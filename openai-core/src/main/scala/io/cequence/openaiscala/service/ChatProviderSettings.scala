package io.cequence.openaiscala.service

import io.cequence.openaiscala.domain.ProviderSettings
import io.cequence.openaiscala.domain.settings.CreateChatCompletionSettings
import io.cequence.openaiscala.service.adapter.provider._

/**
 * The providers with an OpenAI-compatible chat completions API, each with the conversions of
 * the settings and tools its models need.
 */
object ChatProviderSettings {

  val cerebras = ProviderSettings(
    "https://api.cerebras.ai/v1/",
    "CEREBRAS_API_KEY",
    toolConversion = ToolConversions.optionalFields
  )
  val groq = ProviderSettings("https://api.groq.com/openai/v1/", "GROQ_API_KEY")
  val fireworks =
    ProviderSettings(
      "https://api.fireworks.ai/inference/v1/",
      "FIREWORKS_API_KEY",
      MuseSparkOpen.fireworks.conversion
    )
  val mistral = ProviderSettings(
    "https://api.mistral.ai/v1/",
    "MISTRAL_API_KEY",
    MistralSettingsConversions.conversion
  )
  val octoML = ProviderSettings("https://text.octoai.run/v1/", "OCTOAI_TOKEN")
  val togetherAI =
    ProviderSettings(
      "https://api.together.xyz/v1/",
      "TOGETHERAI_API_KEY",
      MuseSparkOpen.template.conversion,
      ToolConversions.optionalFields
    )
  val grok = ProviderSettings("https://api.x.ai/v1/", "GROK_API_KEY")
  val deepseek = ProviderSettings("https://api.deepseek.com/", "DEEPSEEK_API_KEY")
  val deepseekBeta = ProviderSettings("https://api.deepseek.com/beta/", "DEEPSEEK_API_KEY")
  val sonar = ProviderSettings("https://api.perplexity.ai/", "SONAR_API_KEY")
  val geminiCoreURL = "https://generativelanguage.googleapis.com/v1beta/"
  val gemini = ProviderSettings(
    s"${geminiCoreURL}openai/",
    "GOOGLE_API_KEY",
    GeminiSettingsConversions.conversion
  )
  val novita = ProviderSettings("https://api.novita.ai/v3/openai/", "NOVITA_API_KEY")
  // MiniMax direct API, OpenAI-compatible endpoints (requires MINIMAX_API_KEY).
  // `minimax` is the global endpoint, `minimaxChina` the China (minimaxi.com) endpoint.
  val minimax = ProviderSettings(
    "https://api.minimax.io/v1/",
    "MINIMAX_API_KEY",
    MiniMaxSettingsConversions.conversion
  )
  // Liquid AI's OpenAI-compatible surface (live 2026-09-30: it answers in OpenAI's format but
  // lists no chat models for a free-tier key - Liquid's hosted model is the decision model d1,
  // see the typesafe-client's TypeSafeServiceFactory.liquid)
  val liquid = ProviderSettings("https://api.liquid.ai/openai/v1/", "LIQUID_API_KEY")
  val minimaxChina = ProviderSettings(
    "https://api.minimaxi.com/v1/",
    "MINIMAX_API_KEY",
    MiniMaxSettingsConversions.conversion
  )
  // Meta Model API (dev.meta.ai) - Muse Wonder and Muse Spark over OpenAI's chat completions;
  // the key variable is the one Meta's docs use
  val meta = ProviderSettings(
    "https://api.meta.ai/v1/",
    "MODEL_API_KEY",
    MuseSettingsConversions.conversion,
    ToolConversions.optionalFields
  )
  // OpenRouter's OpenAI-compatible chat API - `provider/model` ids, e.g. `meta/muse-wonder`
  val openRouter =
    ProviderSettings("https://openrouter.ai/api/v1/", "OPENROUTER_API_KEY", gatewayConversion)
  // Vercel's AI Gateway chat API - `provider/model` ids, e.g. `meta/muse-spark-open`; a key of
  // the gateway (`vck_...`), not a Vercel account token
  val vercel = ProviderSettings(
    "https://ai-gateway.vercel.sh/v1/",
    "AI_GATEWAY_API_KEY",
    gatewayConversion
  )
  // Subquadratic's API - SubQ Savant over OpenAI's chat completions (its decision model, SubQ
  // Snap, is the typesafe-client's `DecisionProviderSettings.subq`)
  val subq = ProviderSettings(
    "https://api.subq.ai/v1/",
    "SUBQ_API_KEY",
    SubQSettingsConversions.conversion
  )

  /**
   * Amazon Bedrock's runtime API with Amazon's own models (Ergo), authenticated with a Bedrock
   * API key. OpenAI's models on Bedrock go through `OpenAIServiceFactory.forBedrock`.
   */
  def bedrock(region: String): ProviderSettings =
    ProviderSettings(
      BedrockEndpoint.Runtime.coreUrl(region, isOpenAIModel = false),
      "AWS_BEARER_TOKEN_BEDROCK",
      AmazonErgoSettingsConversions.conversion
    )

  // the gateways serve many makers' models, so each maker's rules apply to its own
  private def gatewayConversion: CreateChatCompletionSettings => CreateChatCompletionSettings =
    Seq(
      MuseSettingsConversions,
      MuseSparkOpen.gateway,
      AmazonErgoSettingsConversions,
      GeminiSettingsConversions,
      SubQSettingsConversions,
      MiniMaxSettingsConversions.gateway
    ).map(_.conversion).reduce(_ andThen _)
}
