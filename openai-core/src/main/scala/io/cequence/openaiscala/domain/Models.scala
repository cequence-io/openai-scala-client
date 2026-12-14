package io.cequence.openaiscala.domain

import io.cequence.openaiscala.domain.models._

/**
 * Every model id the library knows (since 2.1.0), by its maker or the host whose API takes it
 * \- plain `String`s, so a constant goes wherever a model name does:
 * {{{
 * CreateChatCompletionSettings(Models.openai.gpt_6_2_sol)
 * Models.anthropic.claude_haiku_5_5               // "claude-haiku-5-5"   - the Claude API
 * Models.anthropic.bedrock.claude_haiku_5_5       // "anthropic.claude-haiku-5-5" - Bedrock
 * Models.bedrock.claude_haiku_5_5                 // the same - Bedrock's ids, of every maker
 * Models.openRouter.muse_wonder                   // "meta/muse-wonder"
 * Models.openai.llm.gpt_5_6_sol                   // a provider's models by kind
 * Models.decision.jev.jev_1_14_0                  // every provider's models of a kind
 * }}}
 * Each model is defined once (in a group trait of [[io.cequence.openaiscala.domain.models]])
 * and shown on every path above. What the library knows about an id - its kinds, providers,
 * whether it is deprecated, and for a host's spelling the maker's own id - is [[spec]]; the
 * hosts' spellings of a maker's model are [[hostIds]], or with `import Models.syntax._`
 * `Models.anthropic.claude_haiku_5_5.bedrock`. The retired models are apart, in each
 * provider's `graveyard` (`Models.openai.graveyard.gpt_3_5_turbo`, `Models.bedrock.graveyard`,
 * `Models.anthropic.bedrock.graveyard`) - every path above lists the models still served only,
 * among them the ones scheduled for retirement (`@deprecated` with the date): a model moves to
 * the graveyard once it is shut down, in the next minor release. Replaces `ModelId` /
 * `NonOpenAIModelId` / `DecisionModelId` (deprecated, kept as they are).
 */
object Models {

  // --------------------------------------------------------------------- makers' own APIs

  /**
   * OpenAI's models on its own API (chat / Responses, embeddings, images, video, audio,
   * moderation, decisions).
   */
  object openai
      extends OpenAILlmModels
      with OpenAIEmbeddingModels
      with OpenAIImageModels
      with OpenAIAudioModels
      with OpenAIModerationModels {
    object llm extends OpenAILlmModels
    object embedding extends OpenAIEmbeddingModels
    object image extends OpenAIImageModels
    object audio extends OpenAIAudioModels
    object moderation extends OpenAIModerationModels
    object decision extends OpenAIDecisionModels

    /**
     * The retired models (each `@deprecated`), kept for the record - apart from the current
     * ones above.
     */
    object graveyard
        extends OpenAILlmGraveyard
        with OpenAIImageGraveyard
        with OpenAIVideoGraveyard
        with OpenAIAudioGraveyard
        with OpenAIModerationGraveyard

    /** OpenAI models as Bedrock spells them - also in [[Models.bedrock]]. */
    object bedrock extends BedrockOpenAILlmModels

    /** OpenAI models as OpenRouter spells them - also in [[Models.openRouter]]. */
    object openRouter extends OpenRouterOpenAIDecisionModels

    /** OpenAI models as Vercel spells them - also in [[Models.vercel]]. */
    object vercel extends VercelOpenAIDecisionModels

    /** OpenAI models as Together spells them - also in [[Models.together]]. */
    object together extends TogetherOpenAILlmModels

    /** OpenAI models as Fireworks spells them - also in [[Models.fireworks]]. */
    object fireworks extends FireworksOpenAILlmModels

    /** OpenAI models as Groq spells them - also in [[Models.groq]]. */
    object groq extends GroqOpenAILlmModels with GroqOpenAIAudioModels

    /** OpenAI models as Novita spells them - also in [[Models.novita]]. */
    object novita extends NovitaOpenAILlmModels

    /** OpenAI models as Cerebras spells them - also in [[Models.cerebras]]. */
    object cerebras extends CerebrasOpenAILlmModels
  }

  /** Anthropic's Claude models on the Claude API. */
  object anthropic extends AnthropicLlmModels {
    object llm extends AnthropicLlmModels

    /**
     * The retired models (each `@deprecated`), kept for the record - apart from the current
     * ones above.
     */
    object graveyard extends AnthropicLlmGraveyard

    /** Anthropic models as Bedrock spells them - also in [[Models.bedrock]]. */
    object bedrock extends BedrockAnthropicLlmModels {

      /**
       * The retired models (each `@deprecated`), kept for the record - apart from the current
       * ones above.
       */
      object graveyard extends BedrockAnthropicLlmGraveyard
    }
  }

  /**
   * Google's models on the Gemini API and Vertex AI (Gemini, Gemma, Veo, Lyria, embeddings,
   * agents).
   */
  object google
      extends GoogleLlmModels
      with GoogleEmbeddingModels
      with GoogleImageModels
      with GoogleVideoModels
      with GoogleAudioModels
      with GoogleDecisionModels {
    object llm extends GoogleLlmModels
    object embedding extends GoogleEmbeddingModels
    object image extends GoogleImageModels
    object video extends GoogleVideoModels
    object audio extends GoogleAudioModels
    object decision extends GoogleDecisionModels

    /**
     * The retired models (each `@deprecated`), kept for the record - apart from the current
     * ones above.
     */
    object graveyard
        extends GoogleLlmGraveyard
        with GoogleEmbeddingGraveyard
        with GoogleImageGraveyard
        with GoogleVideoGraveyard
        with GoogleAudioGraveyard

    /** Google models as Bedrock spells them - also in [[Models.bedrock]]. */
    object bedrock extends BedrockGoogleLlmModels

    /** Google models as OpenRouter spells them - also in [[Models.openRouter]]. */
    object openRouter extends OpenRouterGoogleDecisionModels

    /** Google models as Vercel spells them - also in [[Models.vercel]]. */
    object vercel extends VercelGoogleDecisionModels

    /** Google models as Together spells them - also in [[Models.together]]. */
    object together extends TogetherGoogleLlmModels

    /** Google models as Fireworks spells them - also in [[Models.fireworks]]. */
    object fireworks extends FireworksGoogleLlmModels

    /** Google models as Groq spells them - also in [[Models.groq]]. */
    object groq {

      /**
       * The retired models (each `@deprecated`), kept for the record - apart from the current
       * ones above.
       */
      object graveyard extends GroqGoogleLlmGraveyard
    }

    /** Google models as Novita spells them - also in [[Models.novita]]. */
    object novita extends NovitaGoogleLlmModels

    /** Google models as Cerebras spells them - also in [[Models.cerebras]]. */
    object cerebras {

      /**
       * The retired models (each `@deprecated`), kept for the record - apart from the current
       * ones above.
       */
      object graveyard extends CerebrasGoogleLlmGraveyard
    }

    /** Google models as OctoML spells them - also in [[Models.octoML]]. */
    object octoML {

      /**
       * The retired models (each `@deprecated`), kept for the record - apart from the current
       * ones above.
       */
      object graveyard extends OctoMLGoogleLlmGraveyard
    }

    /** Google models as Ollama spells them - also in [[Models.ollama]]. */
    object ollama extends OllamaGoogleLlmModels
  }

  /** xAI's Grok models. */
  object xai extends XAILlmModels with XAIImageModels with XAIVideoModels with XAIAudioModels {
    object llm extends XAILlmModels
    object image extends XAIImageModels
    object video extends XAIVideoModels
    object audio extends XAIAudioModels

    /**
     * The retired models (each `@deprecated`), kept for the record - apart from the current
     * ones above.
     */
    object graveyard extends XAILlmGraveyard with XAIImageGraveyard with XAIAudioGraveyard

    /** XAI models as Bedrock spells them - also in [[Models.bedrock]]. */
    object bedrock extends BedrockXAILlmModels
  }

  /** Mistral AI's models on its own API (incl. the GLM / DeepSeek models it hosts). */
  object mistral
      extends MistralLlmModels
      with MistralEmbeddingModels
      with MistralAudioModels
      with MistralModerationModels
      with MistralOtherModels {
    object llm extends MistralLlmModels
    object embedding extends MistralEmbeddingModels
    object audio extends MistralAudioModels
    object moderation extends MistralModerationModels
    object other extends MistralOtherModels

    /**
     * The retired models (each `@deprecated`), kept for the record - apart from the current
     * ones above.
     */
    object graveyard
        extends MistralLlmGraveyard
        with MistralAudioGraveyard
        with MistralOtherGraveyard

    /** Mistral models as Bedrock spells them - also in [[Models.bedrock]]. */
    object bedrock extends BedrockMistralLlmModels

    /** Mistral models as Together spells them - also in [[Models.together]]. */
    object together extends TogetherMistralLlmModels

    /** Mistral models as Fireworks spells them - also in [[Models.fireworks]]. */
    object fireworks extends FireworksMistralLlmModels {

      /**
       * The retired models (each `@deprecated`), kept for the record - apart from the current
       * ones above.
       */
      object graveyard extends FireworksMistralLlmGraveyard
    }

    /** Mistral models as Groq spells them - also in [[Models.groq]]. */
    object groq {

      /**
       * The retired models (each `@deprecated`), kept for the record - apart from the current
       * ones above.
       */
      object graveyard extends GroqMistralLlmGraveyard
    }

    /** Mistral models as Novita spells them - also in [[Models.novita]]. */
    object novita extends NovitaMistralLlmModels

    /** Mistral models as OctoML spells them - also in [[Models.octoML]]. */
    object octoML {

      /**
       * The retired models (each `@deprecated`), kept for the record - apart from the current
       * ones above.
       */
      object graveyard extends OctoMLMistralLlmGraveyard
    }
  }

  /** DeepSeek's models on its own API. */
  object deepseek extends DeepSeekLlmModels {
    object llm extends DeepSeekLlmModels

    /**
     * The retired models (each `@deprecated`), kept for the record - apart from the current
     * ones above.
     */
    object graveyard extends DeepSeekLlmGraveyard

    /** DeepSeek models as Bedrock spells them - also in [[Models.bedrock]]. */
    object bedrock extends BedrockDeepSeekLlmModels

    /** DeepSeek models as OpenRouter spells them - also in [[Models.openRouter]]. */
    object openRouter extends OpenRouterDeepSeekLlmModels

    /** DeepSeek models as Together spells them - also in [[Models.together]]. */
    object together extends TogetherDeepSeekLlmModels

    /** DeepSeek models as Fireworks spells them - also in [[Models.fireworks]]. */
    object fireworks extends FireworksDeepSeekLlmModels

    /** DeepSeek models as Groq spells them - also in [[Models.groq]]. */
    object groq {

      /**
       * The retired models (each `@deprecated`), kept for the record - apart from the current
       * ones above.
       */
      object graveyard extends GroqDeepSeekLlmGraveyard
    }

    /** DeepSeek models as Novita spells them - also in [[Models.novita]]. */
    object novita extends NovitaDeepSeekLlmModels

    /** DeepSeek models as Cerebras spells them - also in [[Models.cerebras]]. */
    object cerebras {

      /**
       * The retired models (each `@deprecated`), kept for the record - apart from the current
       * ones above.
       */
      object graveyard extends CerebrasDeepSeekLlmGraveyard
    }
  }

  /** Meta's Muse models on the Meta Model API. */
  object meta
      extends MetaLlmModels
      with MetaImageModels
      with MetaAudioModels
      with MetaOtherModels {
    object llm extends MetaLlmModels
    object image extends MetaImageModels
    object audio extends MetaAudioModels
    object other extends MetaOtherModels

    /** Meta models as OpenRouter spells them - also in [[Models.openRouter]]. */
    object openRouter extends OpenRouterMetaLlmModels

    /** Meta models as Together spells them - also in [[Models.together]]. */
    object together extends TogetherMetaLlmModels {

      /**
       * The retired models (each `@deprecated`), kept for the record - apart from the current
       * ones above.
       */
      object graveyard extends TogetherMetaLlmGraveyard
    }

    /** Meta models as Fireworks spells them - also in [[Models.fireworks]]. */
    object fireworks extends FireworksMetaLlmModels

    /** Meta models as Groq spells them - also in [[Models.groq]]. */
    object groq extends GroqMetaModerationModels {

      /**
       * The retired models (each `@deprecated`), kept for the record - apart from the current
       * ones above.
       */
      object graveyard extends GroqMetaLlmGraveyard
    }

    /** Meta models as Novita spells them - also in [[Models.novita]]. */
    object novita extends NovitaMetaLlmModels

    /** Meta models as Cerebras spells them - also in [[Models.cerebras]]. */
    object cerebras {

      /**
       * The retired models (each `@deprecated`), kept for the record - apart from the current
       * ones above.
       */
      object graveyard extends CerebrasMetaLlmGraveyard
    }

    /** Meta models as OctoML spells them - also in [[Models.octoML]]. */
    object octoML {

      /**
       * The retired models (each `@deprecated`), kept for the record - apart from the current
       * ones above.
       */
      object graveyard extends OctoMLMetaLlmGraveyard with OctoMLMetaModerationGraveyard
    }

    /** Meta models as Ollama spells them - also in [[Models.ollama]]. */
    object ollama extends OllamaMetaLlmModels
  }

  /** Perplexity's Sonar models and its decision models (the deciders). */
  object perplexity extends PerplexityLlmModels with PerplexityDecisionModels {
    object llm extends PerplexityLlmModels
    object decision extends PerplexityDecisionModels

    /**
     * The retired models (each `@deprecated`), kept for the record - apart from the current
     * ones above.
     */
    object graveyard extends PerplexityLlmGraveyard

    /** Perplexity models as OpenRouter spells them - also in [[Models.openRouter]]. */
    object openRouter extends OpenRouterPerplexityDecisionModels

    /** Perplexity models as Vercel spells them - also in [[Models.vercel]]. */
    object vercel extends VercelPerplexityDecisionModels
  }

  /** Amazon's own models (Nova, Ergo) - served by Bedrock. */
  object amazon extends AmazonLlmModels {
    object llm extends AmazonLlmModels

    /** Amazon models as Bedrock spells them - also in [[Models.bedrock]]. */
    object bedrock extends BedrockAmazonLlmModels

    /** Amazon models as OpenRouter spells them - also in [[Models.openRouter]]. */
    object openRouter extends OpenRouterAmazonLlmModels
  }

  /** MiniMax's models on its own API. */
  object minimax extends MiniMaxLlmModels {
    object llm extends MiniMaxLlmModels

    /**
     * The retired models (each `@deprecated`), kept for the record - apart from the current
     * ones above.
     */
    object graveyard extends MiniMaxLlmGraveyard

    /** MiniMax models as Bedrock spells them - also in [[Models.bedrock]]. */
    object bedrock extends BedrockMiniMaxLlmModels

    /** MiniMax models as Together spells them - also in [[Models.together]]. */
    object together extends TogetherMiniMaxLlmModels

    /** MiniMax models as Fireworks spells them - also in [[Models.fireworks]]. */
    object fireworks extends FireworksMiniMaxLlmModels

    /** MiniMax models as Novita spells them - also in [[Models.novita]]. */
    object novita extends NovitaMiniMaxLlmModels

    /** MiniMax models as SambaNova spells them - also in [[Models.sambanova]]. */
    object sambanova extends SambaNovaMiniMaxLlmModels

    /** MiniMax models as OpenRouter spells them - also in [[Models.openRouter]]. */
    object openRouter extends OpenRouterMiniMaxLlmModels
  }

  /** Z.ai's (Zhipu AI's) GLM models. */
  object zai extends ZAILlmModels {
    object llm extends ZAILlmModels

    /** ZAI models as Bedrock spells them - also in [[Models.bedrock]]. */
    object bedrock extends BedrockZAILlmModels

    /** ZAI models as Together spells them - also in [[Models.together]]. */
    object together extends TogetherZAILlmModels

    /** ZAI models as Novita spells them - also in [[Models.novita]]. */
    object novita extends NovitaZAILlmModels
  }

  /** Cohere's models. */
  object cohere extends CohereLlmModels {
    object llm extends CohereLlmModels
  }

  /** TypeSafe AI's decision models (Jev). */
  object typesafe extends TypeSafeDecisionModels {
    object decision extends TypeSafeDecisionModels

    /** TypeSafe models as OpenRouter spells them - also in [[Models.openRouter]]. */
    object openRouter extends OpenRouterTypeSafeDecisionModels

    /** TypeSafe models as Vercel spells them - also in [[Models.vercel]]. */
    object vercel extends VercelTypeSafeDecisionModels
  }

  /** Liquid AI's decision models (d1). */
  object liquid extends LiquidDecisionModels {
    object decision extends LiquidDecisionModels

    /**
     * The retired models (each `@deprecated`), kept for the record - apart from the current
     * ones above.
     */
    object graveyard extends LiquidDecisionGraveyard

    /** Liquid models as OpenRouter spells them - also in [[Models.openRouter]]. */
    object openRouter extends OpenRouterLiquidDecisionModels

    /** Liquid models as Vercel spells them - also in [[Models.vercel]]. */
    object vercel extends VercelLiquidDecisionModels
  }

  /** Subquadratic's models (SubQ Snap decision models, SubQ Savant). */
  object subq extends SubQLlmModels with SubQDecisionModels {
    object llm extends SubQLlmModels
    object decision extends SubQDecisionModels
  }

  /** Sarvam AI's decision model. */
  object sarvam extends SarvamDecisionModels {
    object decision extends SarvamDecisionModels
  }

  /** Bespoke Labs' decision models (Nimble). */
  object bespoke extends BespokeDecisionModels {
    object decision extends BespokeDecisionModels
  }

  /** ScaleDown's decision models (Classify). */
  object scaledown extends ScaleDownDecisionModels {
    object decision extends ScaleDownDecisionModels

    /** ScaleDown models as OpenRouter spells them - also in [[Models.openRouter]]. */
    object openRouter extends OpenRouterScaleDownDecisionModels

    /** ScaleDown models as Vercel spells them - also in [[Models.vercel]]. */
    object vercel extends VercelScaleDownDecisionModels
  }

  /** Microsoft's decision models (Microsoft Foundry deployments). */
  object microsoft extends MicrosoftDecisionModels {
    object decision extends MicrosoftDecisionModels

    /** Microsoft models as OpenRouter spells them - also in [[Models.openRouter]]. */
    object openRouter extends OpenRouterMicrosoftDecisionModels

    /** Microsoft models as Vercel spells them - also in [[Models.vercel]]. */
    object vercel extends VercelMicrosoftDecisionModels

    /** Microsoft models as Together spells them - also in [[Models.together]]. */
    object together extends TogetherMicrosoftLlmModels

    /** Microsoft models as Novita spells them - also in [[Models.novita]]. */
    object novita extends NovitaMicrosoftLlmModels
  }

  // --------------------------------------------------------------------- hosts

  /**
   * The ids on Amazon Bedrock (runtime and mantle) - other makers' models as Bedrock spells
   * them (Amazon's own Nova / Ergo ids are in `Models.amazon`; Bedrock runtime takes several
   * only through an inference profile, `us.` / `global.`).
   */
  object bedrock
      extends BedrockOpenAILlmModels
      with BedrockAnthropicLlmModels
      with BedrockGoogleLlmModels
      with BedrockXAILlmModels
      with BedrockMistralLlmModels
      with BedrockDeepSeekLlmModels
      with BedrockAmazonLlmModels
      with BedrockMiniMaxLlmModels
      with BedrockZAILlmModels
      with BedrockOtherLlmModels {
    object llm
        extends BedrockOpenAILlmModels
        with BedrockAnthropicLlmModels
        with BedrockGoogleLlmModels
        with BedrockXAILlmModels
        with BedrockMistralLlmModels
        with BedrockDeepSeekLlmModels
        with BedrockAmazonLlmModels
        with BedrockMiniMaxLlmModels
        with BedrockZAILlmModels
        with BedrockOtherLlmModels

    /**
     * The retired models (each `@deprecated`), kept for the record - apart from the current
     * ones above.
     */
    object graveyard extends BedrockAnthropicLlmGraveyard
  }

  /** The ids on OpenRouter (`maker/model`). */
  object openRouter
      extends OpenRouterDeepSeekLlmModels
      with OpenRouterMetaLlmModels
      with OpenRouterAmazonLlmModels
      with OpenRouterMiniMaxLlmModels
      with OpenRouterOtherLlmModels
      with OpenRouterOpenAIDecisionModels
      with OpenRouterGoogleDecisionModels
      with OpenRouterPerplexityDecisionModels
      with OpenRouterTypeSafeDecisionModels
      with OpenRouterLiquidDecisionModels
      with OpenRouterScaleDownDecisionModels
      with OpenRouterMicrosoftDecisionModels
      with OpenRouterOtherDecisionModels {
    object llm
        extends OpenRouterDeepSeekLlmModels
        with OpenRouterMetaLlmModels
        with OpenRouterAmazonLlmModels
        with OpenRouterMiniMaxLlmModels
        with OpenRouterOtherLlmModels
    object decision
        extends OpenRouterOpenAIDecisionModels
        with OpenRouterGoogleDecisionModels
        with OpenRouterPerplexityDecisionModels
        with OpenRouterTypeSafeDecisionModels
        with OpenRouterLiquidDecisionModels
        with OpenRouterScaleDownDecisionModels
        with OpenRouterMicrosoftDecisionModels
        with OpenRouterOtherDecisionModels
  }

  /** The ids on Vercel's AI Gateway (`maker/model`). */
  object vercel
      extends VercelOpenAIDecisionModels
      with VercelGoogleDecisionModels
      with VercelPerplexityDecisionModels
      with VercelTypeSafeDecisionModels
      with VercelLiquidDecisionModels
      with VercelScaleDownDecisionModels
      with VercelMicrosoftDecisionModels
      with VercelOtherDecisionModels {
    object decision
        extends VercelOpenAIDecisionModels
        with VercelGoogleDecisionModels
        with VercelPerplexityDecisionModels
        with VercelTypeSafeDecisionModels
        with VercelLiquidDecisionModels
        with VercelScaleDownDecisionModels
        with VercelMicrosoftDecisionModels
        with VercelOtherDecisionModels
  }

  /** The ids on Together AI. */
  object together
      extends TogetherOpenAILlmModels
      with TogetherGoogleLlmModels
      with TogetherMistralLlmModels
      with TogetherDeepSeekLlmModels
      with TogetherMetaLlmModels
      with TogetherMiniMaxLlmModels
      with TogetherZAILlmModels
      with TogetherMicrosoftLlmModels
      with TogetherOtherLlmModels {
    object llm
        extends TogetherOpenAILlmModels
        with TogetherGoogleLlmModels
        with TogetherMistralLlmModels
        with TogetherDeepSeekLlmModels
        with TogetherMetaLlmModels
        with TogetherMiniMaxLlmModels
        with TogetherZAILlmModels
        with TogetherMicrosoftLlmModels
        with TogetherOtherLlmModels

    /**
     * The retired models (each `@deprecated`), kept for the record - apart from the current
     * ones above.
     */
    object graveyard extends TogetherMetaLlmGraveyard
  }

  /**
   * The ids on Fireworks AI - complete (`accounts/fireworks/models/...`), as its API takes
   * them.
   */
  object fireworks
      extends FireworksOpenAILlmModels
      with FireworksGoogleLlmModels
      with FireworksMistralLlmModels
      with FireworksDeepSeekLlmModels
      with FireworksMetaLlmModels
      with FireworksMiniMaxLlmModels
      with FireworksOtherLlmModels {
    object llm
        extends FireworksOpenAILlmModels
        with FireworksGoogleLlmModels
        with FireworksMistralLlmModels
        with FireworksDeepSeekLlmModels
        with FireworksMetaLlmModels
        with FireworksMiniMaxLlmModels
        with FireworksOtherLlmModels

    /**
     * The retired models (each `@deprecated`), kept for the record - apart from the current
     * ones above.
     */
    object graveyard extends FireworksMistralLlmGraveyard
  }

  /** The ids on Groq. */
  object groq
      extends GroqOpenAILlmModels
      with GroqOtherLlmModels
      with GroqOpenAIAudioModels
      with GroqOtherAudioModels
      with GroqMetaModerationModels {
    object llm extends GroqOpenAILlmModels with GroqOtherLlmModels
    object audio extends GroqOpenAIAudioModels with GroqOtherAudioModels
    object moderation extends GroqMetaModerationModels

    /**
     * The retired models (each `@deprecated`), kept for the record - apart from the current
     * ones above.
     */
    object graveyard
        extends GroqGoogleLlmGraveyard
        with GroqMistralLlmGraveyard
        with GroqDeepSeekLlmGraveyard
        with GroqMetaLlmGraveyard
        with GroqOtherLlmGraveyard
  }

  /** The ids on Novita AI. */
  object novita
      extends NovitaOpenAILlmModels
      with NovitaGoogleLlmModels
      with NovitaMistralLlmModels
      with NovitaDeepSeekLlmModels
      with NovitaMetaLlmModels
      with NovitaMiniMaxLlmModels
      with NovitaZAILlmModels
      with NovitaMicrosoftLlmModels
      with NovitaOtherLlmModels {
    object llm
        extends NovitaOpenAILlmModels
        with NovitaGoogleLlmModels
        with NovitaMistralLlmModels
        with NovitaDeepSeekLlmModels
        with NovitaMetaLlmModels
        with NovitaMiniMaxLlmModels
        with NovitaZAILlmModels
        with NovitaMicrosoftLlmModels
        with NovitaOtherLlmModels
  }

  /** The ids on Cerebras. */
  object cerebras extends CerebrasOpenAILlmModels with CerebrasOtherLlmModels {
    object llm extends CerebrasOpenAILlmModels with CerebrasOtherLlmModels

    /**
     * The retired models (each `@deprecated`), kept for the record - apart from the current
     * ones above.
     */
    object graveyard
        extends CerebrasGoogleLlmGraveyard
        with CerebrasDeepSeekLlmGraveyard
        with CerebrasMetaLlmGraveyard
  }

  /** The ids on SambaNova. */
  object sambanova extends SambaNovaMiniMaxLlmModels {
    object llm extends SambaNovaMiniMaxLlmModels
  }

  /** The ids on OctoAI (OctoML; the service was shut down in 2024) - all retired. */
  object octoML {

    /** The retired models (each `@deprecated`), kept for the record. */
    object graveyard
        extends OctoMLGoogleLlmGraveyard
        with OctoMLMistralLlmGraveyard
        with OctoMLMetaLlmGraveyard
        with OctoMLOtherLlmGraveyard
        with OctoMLMetaModerationGraveyard
  }

  /** The ids of a local Ollama. */
  object ollama
      extends OllamaGoogleLlmModels
      with OllamaMetaLlmModels
      with OllamaOtherLlmModels {
    object llm extends OllamaGoogleLlmModels with OllamaMetaLlmModels with OllamaOtherLlmModels
  }

  // --------------------------------------------------------------------- by kind

  /** Every provider's LLMs - `Models.llm.<provider>` is `Models.<provider>.llm`. */
  object llm {
    val openai: Models.openai.llm.type = Models.openai.llm
    val anthropic: Models.anthropic.llm.type = Models.anthropic.llm
    val google: Models.google.llm.type = Models.google.llm
    val xai: Models.xai.llm.type = Models.xai.llm
    val mistral: Models.mistral.llm.type = Models.mistral.llm
    val deepseek: Models.deepseek.llm.type = Models.deepseek.llm
    val meta: Models.meta.llm.type = Models.meta.llm
    val perplexity: Models.perplexity.llm.type = Models.perplexity.llm
    val amazon: Models.amazon.llm.type = Models.amazon.llm
    val minimax: Models.minimax.llm.type = Models.minimax.llm
    val zai: Models.zai.llm.type = Models.zai.llm
    val cohere: Models.cohere.llm.type = Models.cohere.llm
    val subq: Models.subq.llm.type = Models.subq.llm
    val bedrock: Models.bedrock.llm.type = Models.bedrock.llm
    val openRouter: Models.openRouter.llm.type = Models.openRouter.llm
    val together: Models.together.llm.type = Models.together.llm
    val fireworks: Models.fireworks.llm.type = Models.fireworks.llm
    val groq: Models.groq.llm.type = Models.groq.llm
    val novita: Models.novita.llm.type = Models.novita.llm
    val cerebras: Models.cerebras.llm.type = Models.cerebras.llm
    val sambanova: Models.sambanova.llm.type = Models.sambanova.llm
    val ollama: Models.ollama.llm.type = Models.ollama.llm
  }

  /**
   * Every provider's embedding models - `Models.embedding.<provider>` is
   * `Models.<provider>.embedding`.
   */
  object embedding {
    val openai: Models.openai.embedding.type = Models.openai.embedding
    val google: Models.google.embedding.type = Models.google.embedding
    val mistral: Models.mistral.embedding.type = Models.mistral.embedding
  }

  /**
   * Every provider's image models - `Models.image.<provider>` is `Models.<provider>.image`.
   */
  object image {
    val openai: Models.openai.image.type = Models.openai.image
    val google: Models.google.image.type = Models.google.image
    val xai: Models.xai.image.type = Models.xai.image
    val meta: Models.meta.image.type = Models.meta.image
  }

  /**
   * Every provider's video models - `Models.video.<provider>` is `Models.<provider>.video`.
   */
  object video {
    val google: Models.google.video.type = Models.google.video
    val xai: Models.xai.video.type = Models.xai.video
  }

  /**
   * Every provider's audio models (speech, transcription, realtime) -
   * `Models.audio.<provider>` is `Models.<provider>.audio`.
   */
  object audio {
    val openai: Models.openai.audio.type = Models.openai.audio
    val google: Models.google.audio.type = Models.google.audio
    val xai: Models.xai.audio.type = Models.xai.audio
    val mistral: Models.mistral.audio.type = Models.mistral.audio
    val meta: Models.meta.audio.type = Models.meta.audio
    val groq: Models.groq.audio.type = Models.groq.audio
  }

  /**
   * Every provider's moderation and guard models - `Models.moderation.<provider>` is
   * `Models.<provider>.moderation`.
   */
  object moderation {
    val openai: Models.openai.moderation.type = Models.openai.moderation
    val mistral: Models.mistral.moderation.type = Models.mistral.moderation
    val groq: Models.groq.moderation.type = Models.groq.moderation
  }

  /**
   * Every provider's decision models - `Models.decision.<provider>` is
   * `Models.<provider>.decision`.
   */
  object decision {
    val openai: Models.openai.decision.type = Models.openai.decision
    val google: Models.google.decision.type = Models.google.decision
    val perplexity: Models.perplexity.decision.type = Models.perplexity.decision
    val typesafe: Models.typesafe.decision.type = Models.typesafe.decision
    val liquid: Models.liquid.decision.type = Models.liquid.decision
    val subq: Models.subq.decision.type = Models.subq.decision
    val sarvam: Models.sarvam.decision.type = Models.sarvam.decision
    val bespoke: Models.bespoke.decision.type = Models.bespoke.decision
    val scaledown: Models.scaledown.decision.type = Models.scaledown.decision
    val microsoft: Models.microsoft.decision.type = Models.microsoft.decision
    val openRouter: Models.openRouter.decision.type = Models.openRouter.decision
    val vercel: Models.vercel.decision.type = Models.vercel.decision
    val jev: Models.typesafe.decision.type = Models.typesafe.decision
  }

  /**
   * Every provider's other models (OCR, ...) - `Models.other.<provider>` is
   * `Models.<provider>.other`.
   */
  object other {
    val mistral: Models.mistral.other.type = Models.mistral.other
    val meta: Models.meta.other.type = Models.meta.other
  }

  // --------------------------------------------------------------------- what is known

  /**
   * What the library knows about a model id: its kinds, the providers that list it, whether it
   * is deprecated and - for a host's spelling of another maker's model - the maker's own id.
   */
  def spec(id: String): Option[ModelSpec] = {
    loaded
    ModelRegistry.spec(id)
  }

  /** Every model, in definition order. */
  def all: Seq[ModelSpec] = {
    loaded
    ModelRegistry.all
  }

  /**
   * The hosts' spellings of a maker's model, by host - `bedrock` ->
   * `anthropic.claude-haiku-5-5` for `claude-haiku-5-5`; several where a host has several
   * (Bedrock's inference profiles: `global.amazon.ergo-1.0`, `us.amazon.ergo-1.0`) - the hosts
   * that list it under its maker.
   */
  def hostIds(id: String): Map[String, Seq[String]] =
    hostIndex.getOrElse(id, Map.empty)

  // the host objects' names (as the providers of their ids)
  private[domain] val hostNames: Set[String] = Set(
    "bedrock",
    "openRouter",
    "vercel",
    "together",
    "fireworks",
    "groq",
    "novita",
    "cerebras",
    "sambanova",
    "octoML",
    "ollama"
  )

  // maker id -> host -> the host's spellings, in definition order (built once: the registry is
  // complete and fixed once every object is initialized) - a host's spelling linked to the
  // maker's id, or the maker's own id where a host serves it as it is (SambaNova's MiniMax ids)
  private lazy val hostIndex: Map[String, Map[String, Seq[String]]] =
    all.flatMap { spec =>
      val makerId =
        if (spec.providers.exists(provider => !hostNames.contains(provider)))
          Some(spec.id)
        else
          None
      spec.of.orElse(makerId).toSeq.flatMap { base =>
        spec.providers.filter(hostNames.contains).map(host => (base, host, spec.id))
      }
    }.groupBy(_._1).map { case (base, hosted) =>
      base -> hosted.groupBy(_._2).map { case (host, ids) => host -> ids.map(_._3) }
    }

  /**
   * `import Models.syntax._` for lookups on any model id:
   * `Models.anthropic.claude_haiku_5_5.spec`, `.bedrock`
   * (`Seq("anthropic.claude-haiku-5-5")`), `.openRouter`, `.on("novita")`, ...
   */
  object syntax {

    implicit class ModelIdSyntax(private val id: String) extends AnyVal {
      def spec: Option[ModelSpec] = Models.spec(id)

      def kinds: Seq[ModelKind] = Models.spec(id).map(_.kinds).getOrElse(Nil)

      /** The ids on the given host (a [[Models]] host object's name) that are this model. */
      def on(host: String): Seq[String] = Models.hostIds(id).getOrElse(host, Nil)

      def bedrock: Seq[String] = on("bedrock")
      def openRouter: Seq[String] = on("openRouter")
      def vercel: Seq[String] = on("vercel")
      def together: Seq[String] = on("together")
      def novita: Seq[String] = on("novita")
    }
  }

  // every object and sub-object initialized - each registers its models as it is (ModelsSpec
  // checks that the list has every object that defines models)
  private lazy val loaded: Unit = {
    require(loadedObjects.forall(_ != null), "a model object could not be initialized")
  }

  private[domain] lazy val loadedObjects: Seq[AnyRef] =
    Seq[AnyRef](
      Models.openai,
      Models.openai.llm,
      Models.openai.embedding,
      Models.openai.image,
      Models.openai.audio,
      Models.openai.moderation,
      Models.openai.decision,
      Models.openai.graveyard,
      Models.openai.bedrock,
      Models.openai.openRouter,
      Models.openai.vercel,
      Models.openai.together,
      Models.openai.fireworks,
      Models.openai.groq,
      Models.openai.novita,
      Models.openai.cerebras,
      Models.anthropic,
      Models.anthropic.llm,
      Models.anthropic.graveyard,
      Models.anthropic.bedrock,
      Models.anthropic.bedrock.graveyard,
      Models.google,
      Models.google.llm,
      Models.google.embedding,
      Models.google.image,
      Models.google.video,
      Models.google.audio,
      Models.google.decision,
      Models.google.graveyard,
      Models.google.bedrock,
      Models.google.openRouter,
      Models.google.vercel,
      Models.google.together,
      Models.google.fireworks,
      Models.google.groq,
      Models.google.groq.graveyard,
      Models.google.novita,
      Models.google.cerebras,
      Models.google.cerebras.graveyard,
      Models.google.octoML.graveyard,
      Models.google.ollama,
      Models.xai,
      Models.xai.llm,
      Models.xai.image,
      Models.xai.video,
      Models.xai.audio,
      Models.xai.graveyard,
      Models.xai.bedrock,
      Models.mistral,
      Models.mistral.llm,
      Models.mistral.embedding,
      Models.mistral.audio,
      Models.mistral.moderation,
      Models.mistral.other,
      Models.mistral.graveyard,
      Models.mistral.bedrock,
      Models.mistral.together,
      Models.mistral.fireworks,
      Models.mistral.fireworks.graveyard,
      Models.mistral.groq,
      Models.mistral.groq.graveyard,
      Models.mistral.novita,
      Models.mistral.octoML.graveyard,
      Models.deepseek,
      Models.deepseek.llm,
      Models.deepseek.graveyard,
      Models.deepseek.bedrock,
      Models.deepseek.openRouter,
      Models.deepseek.together,
      Models.deepseek.fireworks,
      Models.deepseek.groq,
      Models.deepseek.groq.graveyard,
      Models.deepseek.novita,
      Models.deepseek.cerebras,
      Models.deepseek.cerebras.graveyard,
      Models.meta,
      Models.meta.llm,
      Models.meta.image,
      Models.meta.audio,
      Models.meta.other,
      Models.meta.openRouter,
      Models.meta.together,
      Models.meta.together.graveyard,
      Models.meta.fireworks,
      Models.meta.groq,
      Models.meta.groq.graveyard,
      Models.meta.novita,
      Models.meta.cerebras,
      Models.meta.cerebras.graveyard,
      Models.meta.octoML.graveyard,
      Models.meta.ollama,
      Models.perplexity,
      Models.perplexity.llm,
      Models.perplexity.decision,
      Models.perplexity.graveyard,
      Models.perplexity.openRouter,
      Models.perplexity.vercel,
      Models.amazon,
      Models.amazon.llm,
      Models.amazon.bedrock,
      Models.amazon.openRouter,
      Models.minimax,
      Models.minimax.llm,
      Models.minimax.graveyard,
      Models.minimax.bedrock,
      Models.minimax.together,
      Models.minimax.fireworks,
      Models.minimax.novita,
      Models.minimax.sambanova,
      Models.minimax.openRouter,
      Models.zai,
      Models.zai.llm,
      Models.zai.bedrock,
      Models.zai.together,
      Models.zai.novita,
      Models.cohere,
      Models.cohere.llm,
      Models.typesafe,
      Models.typesafe.decision,
      Models.typesafe.openRouter,
      Models.typesafe.vercel,
      Models.liquid,
      Models.liquid.decision,
      Models.liquid.graveyard,
      Models.liquid.openRouter,
      Models.liquid.vercel,
      Models.subq,
      Models.subq.llm,
      Models.subq.decision,
      Models.sarvam,
      Models.sarvam.decision,
      Models.bespoke,
      Models.bespoke.decision,
      Models.scaledown,
      Models.scaledown.decision,
      Models.scaledown.openRouter,
      Models.scaledown.vercel,
      Models.microsoft,
      Models.microsoft.decision,
      Models.microsoft.openRouter,
      Models.microsoft.vercel,
      Models.microsoft.together,
      Models.microsoft.novita,
      Models.bedrock,
      Models.bedrock.llm,
      Models.bedrock.graveyard,
      Models.openRouter,
      Models.openRouter.llm,
      Models.openRouter.decision,
      Models.vercel,
      Models.vercel.decision,
      Models.together,
      Models.together.llm,
      Models.together.graveyard,
      Models.fireworks,
      Models.fireworks.llm,
      Models.fireworks.graveyard,
      Models.groq,
      Models.groq.llm,
      Models.groq.audio,
      Models.groq.moderation,
      Models.groq.graveyard,
      Models.novita,
      Models.novita.llm,
      Models.cerebras,
      Models.cerebras.llm,
      Models.cerebras.graveyard,
      Models.sambanova,
      Models.sambanova.llm,
      Models.octoML.graveyard,
      Models.ollama,
      Models.ollama.llm
    )
}
