package io.cequence.openaiscala.anthropic.service

import io.cequence.openaiscala.anthropic.domain.settings.AnthropicCreateMessageSettings
import io.cequence.openaiscala.domain.Models

/**
 * Constants of [[AnthropicService]], mostly defaults
 */
trait AnthropicServiceConsts {

  protected val defaultCoreUrl = "https://api.anthropic.com/v1/"

  protected def bedrockCoreUrl(region: String): String =
    s"https://bedrock-runtime.$region.amazonaws.com/"

  // Amazon Bedrock `bedrock-mantle` endpoint: Claude models are served from the
  // provider-scoped `anthropic/v1` base path as the Anthropic-native Messages API
  // (they reject the OpenAI-compatible `/v1/chat/completions` and `/v1/responses` paths)
  protected def bedrockMantleCoreUrl(region: String): String =
    s"https://bedrock-mantle.$region.api.aws/anthropic/v1/"

  object DefaultSettings {

    val CreateMessage = AnthropicCreateMessageSettings(
      model = Models.anthropic.claude_haiku_4_5,
      max_tokens = 2048
    )
  }

  /**
   * The model's real max output (sync Messages API) - used as the `max_tokens` fallback when
   * the caller doesn't set one, instead of the flat, tiny `DefaultSettings.CreateMessage.
   * max_tokens` (2048), which silently truncates large completions (live-verified: an
   * 85-entity JSON extraction on claude-sonnet-4-6 was cut off mid-JSON at exactly 2048 tokens
   * with no error, because `max_tokens: null` fell back to that flat constant instead of the
   * model's real cap). Source:
   * https://platform.claude.com/docs/en/about-claude/models/overview (checked 2026-07-20) -
   * values are for the SYNCHRONOUS Messages API (the Batches API allows up to 300k on several
   * of these models via the `output-300k-2026-03-24` beta header, not modeled here). Short ids
   * match Bedrock/Vertex-prefixed model strings too (see `outputEffortModels` above for the
   * same `contains` convention). Models not covered here (older/legacy families we have no
   * freshly-verified numbers for) keep the flat 2048 fallback rather than a guessed value.
   */
  private val maxOutputTokensByModel: Seq[(String, Int)] = Seq(
    Models.anthropic.claude_fable_5_2 -> 128000,
    Models.anthropic.claude_fable_5_1 -> 128000,
    Models.anthropic.claude_fable_5 -> 128000,
    Models.anthropic.claude_mythos_5_2 -> 128000,
    Models.anthropic.claude_mythos_5_1 -> 128000,
    Models.anthropic.claude_mythos_5 -> 128000,
    Models.anthropic.claude_opus_5_6 -> 128000,
    Models.anthropic.claude_opus_5_5 -> 128000,
    Models.anthropic.claude_opus_5 -> 128000,
    Models.anthropic.claude_opus_4_8 -> 128000,
    Models.anthropic.claude_opus_4_7 -> 128000,
    Models.anthropic.claude_opus_4_6 -> 128000,
    Models.anthropic.claude_sonnet_5_6 -> 128000,
    Models.anthropic.claude_sonnet_5_5 -> 128000,
    Models.anthropic.claude_sonnet_5 -> 128000,
    Models.anthropic.claude_sonnet_4_6 -> 128000,
    Models.anthropic.claude_haiku_5_5 -> 128000,
    Models.anthropic.claude_opus_4_5 -> 64000,
    Models.anthropic.graveyard.claude_sonnet_4_5 -> 64000,
    Models.anthropic.claude_haiku_4_5 -> 64000
  )

  protected def defaultMaxTokens(model: String): Int = {
    val m = model.toLowerCase
    // the LONGEST matching id wins, so the table's order does not matter ("claude-opus-5" is a
    // substring of "claude-opus-5-5", "claude-fable-5" of "claude-fable-5-1")
    // (a single pass, no intermediate collections - runs on every request)
    maxOutputTokensByModel
      .foldLeft(Option.empty[(String, Int)]) {
        case (best, entry @ (id, _)) if m.contains(id) && best.forall { case (bestId, _) =>
              id.length > bestId.length
            } =>
          Some(entry)
        case (best, _) => best
      }
      .map(_._2)
      .getOrElse(DefaultSettings.CreateMessage.max_tokens)
  }
}
