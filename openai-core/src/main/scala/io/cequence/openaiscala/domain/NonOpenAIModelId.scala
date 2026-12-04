package io.cequence.openaiscala.domain

// TODO: split by providers
@deprecated(
  "Use io.cequence.openaiscala.domain.Models - by maker and host (e.g. Models.anthropic.claude_haiku_5_5, Models.bedrock.claude_haiku_5_5), the retired models in a provider's graveyard (Models.bedrock.graveyard) - the same ids, except Fireworks', complete there (accounts/fireworks/models/...).",
  "2.1.0"
)
object NonOpenAIModelId {

  // Anthropic
  // Fable 5.2 (released 2026-11-09, live-verified the same day on the Claude API): Fable 5.1's
  // API - adaptive thinking only (thinking `enabled` / `disabled` / `between_tools`, sampling
  // params and assistant prefill are 400s), no forced tool_choice (`any` / `tool` are 400s),
  // effort low..max, json_schema, 1M context, 128k output; $8 / $40 per MTok (5.1: $10 / $50)
  val claude_fable_5_2 = "claude-fable-5-2"
  val claude_fable_5_1 = "claude-fable-5-1"
  // Claude Mythos 5.2: Fable 5.2 with fewer safeguards - only for organizations in Anthropic's
  // Cyber / Life Sciences verification programs (the id follows the 5.1 pattern; a key outside
  // the programs gets a 404)
  val claude_mythos_5_2 = "claude-mythos-5-2"
  // Claude Mythos 5.1 / 5: the same underlying models as Fable 5.1 / 5 with fewer cyber/bio
  // safeguards - invite-only (Project Glasswing) on the Claude API, Bedrock, and Vertex AI.
  // Released 2026-09-01 (5.1) and 2026-06-09 (5); same specs/pricing as the Fable twins.
  val claude_mythos_5_1 = "claude-mythos-5-1"
  val claude_mythos_5 = "claude-mythos-5"
  val claude_fable_5 = "claude-fable-5"
  // Opus 5.5 (released 2026-09-21, live-verified 2026-09-22): adaptive thinking only (thinking
  // `enabled` AND `disabled` are 400s - omit thinking instead), no sampling params, no forced
  // tool_choice (`any`/`tool` are 400s, like Fable 5.1), 128k max output
  val claude_opus_5_5 = "claude-opus-5-5"
  val claude_opus_5 = "claude-opus-5"
  val claude_opus_4_8 = "claude-opus-4-8"
  val claude_opus_4_7 = "claude-opus-4-7"
  val claude_opus_4_6 = "claude-opus-4-6"
  // Sonnet 5.5 (released 2026-09-28, live-verified 2026-09-29): adaptive thinking by default
  // (thinking `enabled` and `disabled` are 400s - its lowest setting is `between_tools`, no
  // up-front thinking, at effort high or below), no sampling params, no forced tool_choice
  // (`any`/`tool` are 400s, like Opus 5.5), 128k max output, 1M context
  val claude_sonnet_5_5 = "claude-sonnet-5-5"
  val claude_sonnet_5 = "claude-sonnet-5"
  val claude_sonnet_4_6 = "claude-sonnet-4-6"
  val claude_opus_4_5_20251101 = "claude-opus-4-5-20251101"
  val claude_opus_4_5 = "claude-opus-4-5"
  val claude_sonnet_4_5_20250929 = "claude-sonnet-4-5-20250929"
  val claude_sonnet_4_5 = "claude-sonnet-4-5"
  // Haiku 5.5 (released 2026-10-07, live-verified the same day): adaptive thinking ON by default
  // (thinking `enabled` and `between_tools` are 400s; `disabled` turns it off, at effort high or
  // below), effort low..max, no sampling params (only temperature 1 / top_p 0.99 pass), no
  // assistant prefill, forced tool_choice kept (unlike Opus / Sonnet 5.5), json_schema on the
  // Claude API, no fast mode, 128k max output, 1M context; $0.10 / $0.50 per MTok
  val claude_haiku_5_5 = "claude-haiku-5-5"
  val claude_haiku_4_5_20251001 = "claude-haiku-4-5-20251001"
  val claude_haiku_4_5 = "claude-haiku-4-5"
  @deprecated(
    "Retired by Anthropic on 2026-08-05 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_opus_4_1_20250805 = "claude-opus-4-1-20250805"
  @deprecated(
    "Retired by Anthropic on 2026-06-15 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_opus_4_20250514 = "claude-opus-4-20250514"
  @deprecated(
    "Retired by Anthropic on 2026-06-15 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_sonnet_4_20250514 = "claude-sonnet-4-20250514"
  @deprecated(
    "Retired by Anthropic on 2026-02-19 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_3_7_sonnet_latest = "claude-3-7-sonnet-latest"
  @deprecated(
    "Retired by Anthropic on 2026-02-19 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_3_7_sonnet_20250219 = "claude-3-7-sonnet-20250219"
  @deprecated(
    "Retired by Anthropic on 2026-02-19 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_3_5_haiku_latest = "claude-3-5-haiku-latest"
  @deprecated(
    "Retired by Anthropic on 2025-10-28 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_3_5_sonnet_20241022 = "claude-3-5-sonnet-20241022"
  @deprecated(
    "Retired by Anthropic on 2025-10-28 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_3_5_sonnet_20240620 = "claude-3-5-sonnet-20240620"
  @deprecated(
    "Retired by Anthropic on 2026-02-19 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_3_5_haiku_20241022 = "claude-3-5-haiku-20241022"
  @deprecated(
    "Retired by Anthropic on 2026-01-05 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_3_opus_20240229 = "claude-3-opus-20240229"
  @deprecated(
    "Retired by Anthropic on 2025-07-21 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_3_sonnet_20240229 = "claude-3-sonnet-20240229"
  @deprecated(
    "Retired by Anthropic on 2026-04-20 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_3_haiku_20240307 = "claude-3-haiku-20240307"
  @deprecated(
    "Retired by Anthropic on 2025-07-21 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_2_1 = "claude-2.1"
  @deprecated(
    "Retired by Anthropic on 2025-07-21 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_2_0 = "claude-2.0"
  @deprecated(
    "Retired by Anthropic on 2024-11-06 - see https://platform.claude.com/docs/en/about-claude/model-deprecations",
    "1.4.0"
  )
  val claude_instant_1_2 = "claude-instant-1.2"

  // Anthropic Bedrock
  // through an inference profile (`global.`), not on-demand; needs a data retention mode other
  // than the default on the AWS account (live 2026-11-09)
  val bedrock_claude_fable_5_2 = "anthropic.claude-fable-5-2"
  val bedrock_claude_fable_5_1 = "anthropic.claude-fable-5-1"
  // verification programs only
  val bedrock_claude_mythos_5_2 = "anthropic.claude-mythos-5-2"
  // invite-only; served on the bedrock-mantle `/anthropic/v1/messages` endpoint only
  val bedrock_claude_mythos_5_1 = "anthropic.claude-mythos-5-1"
  val bedrock_claude_mythos_5 = "anthropic.claude-mythos-5"
  val bedrock_claude_fable_5 = "anthropic.claude-fable-5"
  val bedrock_claude_opus_5_5 = "anthropic.claude-opus-5-5"
  val bedrock_claude_opus_5 = "anthropic.claude-opus-5"
  val bedrock_claude_opus_4_8 = "anthropic.claude-opus-4-8"
  val bedrock_claude_opus_4_7 = "anthropic.claude-opus-4-7"
  val bedrock_claude_opus_4_6_v1 = "anthropic.claude-opus-4-6-v1"
  // inference profiles `global.` and, since October 2026, `eu.` / `us.` (2026-09-29 only `global.`)
  val bedrock_claude_sonnet_5_5 = "anthropic.claude-sonnet-5-5"
  val bedrock_claude_sonnet_5 = "anthropic.claude-sonnet-5"
  val bedrock_claude_sonnet_4_6 = "anthropic.claude-sonnet-4-6"
  // invoked through an inference profile only (`global.` / `eu.` / `us.`; the bare id 400s "on-demand
  // throughput isn't supported"), output_config.format json_schema accepted on all of them - despite
  // Anthropic's docs (live 2026-10-07)
  val bedrock_claude_haiku_5_5 = "anthropic.claude-haiku-5-5"
  val bedrock_claude_haiku_4_5 = "anthropic.claude-haiku-4-5"
  val bedrock_claude_opus_4_5_20251101_v1_0 = "anthropic.claude-opus-4-5-20251101-v1:0"
  val bedrock_claude_sonnet_4_5_20250929_v1_0 = "anthropic.claude-sonnet-4-5-20250929-v1:0"
  val bedrock_claude_haiku_4_5_20251001_v1_0 = "anthropic.claude-haiku-4-5-20251001-v1:0"
  @deprecated(
    "Legacy on Amazon Bedrock and retired on the Claude API - migrate to a Claude 4.5+ model",
    "1.4.0"
  )
  val bedrock_claude_opus_4_1_20250805_v1_0 = "anthropic.claude-opus-4-1-20250805-v1:0"
  @deprecated(
    "No longer offered on Amazon Bedrock (removed from the model catalog as of 2026-09-25)",
    "1.4.0"
  )
  val bedrock_claude_opus_4_20250514_v1_0 = "anthropic.claude-opus-4-20250514-v1:0"
  @deprecated(
    "Legacy on Amazon Bedrock and retired on the Claude API - migrate to a Claude 4.5+ model",
    "1.4.0"
  )
  val bedrock_claude_sonnet_4_20250514_v1_0 = "anthropic.claude-sonnet-4-20250514-v1:0"
  @deprecated(
    "No longer offered on Amazon Bedrock (removed from the model catalog as of 2026-09-25)",
    "1.4.0"
  )
  val bedrock_claude_3_7_sonnet_20250219_v1_0 = "anthropic.claude-3-7-sonnet-20250219-v1:0"
  @deprecated(
    "No longer offered on Amazon Bedrock (removed from the model catalog as of 2026-09-25)",
    "1.4.0"
  )
  val bedrock_claude_3_5_sonnet_20241022_v2_0 = "anthropic.claude-3-5-sonnet-20241022-v2:0"
  @deprecated(
    "No longer offered on Amazon Bedrock (removed from the model catalog as of 2026-09-25)",
    "1.4.0"
  )
  val bedrock_claude_3_5_sonnet_20240620_v1_0 = "anthropic.claude-3-5-sonnet-20240620-v1:0"
  @deprecated(
    "No longer offered on Amazon Bedrock (removed from the model catalog as of 2026-09-25)",
    "1.4.0"
  )
  val bedrock_claude_3_5_haiku_20241022_v1_0 = "anthropic.claude-3-5-haiku-20241022-v1:0"
  @deprecated(
    "No longer offered on Amazon Bedrock (removed from the model catalog as of 2026-09-25)",
    "1.4.0"
  )
  val bedrock_claude_3_opus_20240229_v1_0 = "anthropic.claude-3-opus-20240229-v1:0"
  @deprecated(
    "No longer offered on Amazon Bedrock (removed from the model catalog as of 2026-09-25)",
    "1.4.0"
  )
  val bedrock_claude_3_sonnet_20240229_v1_0 = "anthropic.claude-3-sonnet-20240229-v1:0"
  @deprecated(
    "No longer offered on Amazon Bedrock (removed from the model catalog as of 2026-09-25)",
    "1.4.0"
  )
  val bedrock_claude_3_haiku_20240307_v1_0 = "anthropic.claude-3-haiku-20240307-v1:0"

  // Other providers (Bedrock - bedrock-mantle endpoint, `/v1/chat/completions`)
  // xAI Grok on Bedrock: served from the OpenAI-style `/openai/v1` base path (like the OpenAI
  // models above) - use `forBedrock(isOpenAIModel = true)`. Grok 4.6: 500K context,
  // reasoning low/medium/high/xhigh; Grok 4.3: 1M context, reasoning none/low/medium/high.
  val bedrock_xai_grok_4_6 = "xai.grok-4.6"
  val bedrock_xai_grok_4_3 = "xai.grok-4.3"
  // Gemma 4 (bedrock-mantle only, `/openai/v1` base path)
  val bedrock_google_gemma_4_31b = "google.gemma-4-31b"
  val bedrock_google_gemma_4_26b_a4b = "google.gemma-4-26b-a4b"
  // standard `/v1` base path
  val bedrock_moonshotai_kimi_k2_5 = "moonshotai.kimi-k2.5"
  val bedrock_deepseek_v3_2 = "deepseek.v3.2"
  val bedrock_minimax_m2_5 = "minimax.minimax-m2.5"
  val bedrock_zai_glm_4_7_flash = "zai.glm-4.7-flash"
  val bedrock_google_gemma_3_27b_it = "google.gemma-3-27b-it"
  val bedrock_qwen_qwen3_coder_next = "qwen.qwen3-coder-next"
  val bedrock_qwen_qwen3_235b_a22b_2507 = "qwen.qwen3-235b-a22b-2507"
  val bedrock_mistral_mistral_large_3_675b_instruct = "mistral.mistral-large-3-675b-instruct"
  val bedrock_zai_glm_5 = "zai.glm-5"
  val bedrock_nvidia_nemotron_nano_3_30b = "nvidia.nemotron-nano-3-30b"
  val bedrock_mistral_ministral_3_8b_instruct = "mistral.ministral-3-8b-instruct"

  // Nova (Bedrock)
  val amazon_nova_pro_v1_0 = "amazon.nova-pro-v1:0"
  val amazon_nova_lite_v1_0 = "amazon.nova-lite-v1:0"
  val amazon_nova_micro_v1_0 = "amazon.nova-micro-v1:0"

  // Llama

  // 17B x 128E, 400B total params, 1M context window (500k currently supported)
  val meta_llama_llama_4_maverick_17b_128e_instruct_fp8 =
    "meta-llama/Llama-4-Maverick-17B-128E-Instruct-FP8" // Together AI

  // 17B x 16E, 109B total params, 10M token context (300k currently supported)
  val meta_llama_llama_4_scout_17b_1eE_instruct =
    "meta-llama/Llama-4-Scout-17B-16E-Instruct" // Together AI

  // 17B x 128E, 400B params, 1 mil context
  val llama4_maverick_instruct_basic = "llama4-maverick-instruct-basic" // Fireworks AI
  // 17B x 16E, 107B params, 128k context
  val llama4_scout_instruct_basic = "llama4-scout-instruct-basic" // Fireworks AI
  // 17B x 16E, 107B params
  @Deprecated // not listed by the Groq models endpoint as of 2026-09-10
  val groq_llama_4_scout_17b_16e_instruct = "meta-llama/llama-4-scout-17b-16e-instruct" // Groq
  val groq_llama_4_maverick_17b_128e_instruct =
    "meta-llama/llama-4-maverick-17b-128e-instruct" // Groq

  // 17B x 16E, 107B params
  // Cerebras public endpoints (2026-09) serve only gpt-oss-120b and qwen-3.8-27b; everything
  // else below tagged "Cerebras" has been retired there (see
  // https://inference-docs.cerebras.ai/support/deprecation).
  // Qwen 3.8 27B on Cerebras: 128K context / 40K output (paid; 64K / 32K free), tool calling,
  // strict structured outputs, image input (base64 PNG/JPEG), reasoning on by default
  // (`reasoning_effort = none` disables it)
  val cerebras_qwen_3_8_27b = "qwen-3.8-27b" // Cerebras
  @Deprecated // deprecated on Cerebras 2026-09-03 (use qwen-3.8-27b); still served 2026-09-10
  val cerebras_gemma_4_31b = "gemma-4-31b" // Cerebras
  @Deprecated // retired on Cerebras 2025-11-03 (use gpt-oss-120b / qwen-3.8-27b)
  val cerebras_llama_4_scout_17b_16e_instruct = "llama-4-scout-17b-16e-instruct" // Cerebras

  @Deprecated // not listed by the Groq models endpoint as of 2026-09-10
  val llama_3_3_70b_versatile = "llama-3.3-70b-versatile" // Groq
  @Deprecated // not listed by the Groq models endpoint as of 2026-09-10
  val llama_3_3_70b_specdec = "llama-3.3-70b-specdec" // Groq
  val llama_v3p3_70b_instruct = "llama-v3p3-70b-instruct" // Fireworks AI
  val llama_3_3_70B_instruct_turbo = "meta-llama/Llama-3.3-70B-Instruct-Turbo" // Together AI
  val llama_3_3_70B_instruct_turbo_free =
    "meta-llama/Llama-3.3-70B-Instruct-Turbo-Free" // Together AI
  @Deprecated // retired on Cerebras 2026-02-16 (use gpt-oss-120b)
  val llama_3_3_70b = "llama-3.3-70b" // Cerebras
  val llama_v3p2_1b_instruct = "llama-v3p2-1b-instruct" // Fireworks AI
  val llama_v3p2_3b_instruct = "llama-v3p2-3b-instruct" // Fireworks AI
  val llama_v3p2_11b_vision_instruct = "llama-v3p2-11b-vision-instruct" // Fireworks AI
  val llama_v3p2_90b_vision_instruct = "llama-v3p2-90b-vision-instruct" // Fireworks AI
  val llama_3_2_90b_vision_instruct_turbo =
    "meta-llama/Llama-3.2-90B-Vision-Instruct-Turbo" // Together AI
  val llama_3_2_11b_vision_instruct_turbo =
    "meta-llama/Llama-3.2-11B-Vision-Instruct-Turbo" // Together AI
  val llama_3_2_3b_instruct_turbo = "meta-llama/Llama-3.2-3B-Instruct-Turbo" // Together AI
  val llama_vision_free = "meta-llama/Llama-Vision-Free" // Together AI
  @Deprecated // not listed by the Groq models endpoint as of 2026-09-10
  val llama_3_2_1b_preview = "llama-3.2-1b-preview" // Groq
  @Deprecated // not listed by the Groq models endpoint as of 2026-09-10
  val llama_3_2_3b_preview = "llama-3.2-3b-preview" // Groq
  @Deprecated
  val llama_3_2_11b_text_preview = "llama-3.2-11b-text-preview" // Groq
  @Deprecated
  val llama_3_2_90b_text_preview = "llama-3.2-90b-text-preview" // Groq
  @Deprecated // retired on Cerebras 2026-05-27 (use gpt-oss-120b)
  val llama3_1_8b = "llama3.1-8b" // Cerebras
  @Deprecated // retired on Cerebras 2025-01-17
  val llama3_1_70b = "llama3.1-70b" // Cerebras
  val meta_llama_3_1_405b_instruct = "meta-llama-3.1-405b-instruct" // OctoML
  val meta_llama_3_1_70b_instruct = "meta-llama-3.1-70b-instruct" // OctoML
  val meta_llama_3_1_8b_instruct = "meta-llama-3.1-8b-instruct" // OctoML
  val meta_llama_3_70b_instruct = "meta-llama-3-70b-instruct" // OctoML
  val meta_llama_3_8b_instruct = "meta-llama-3-8b-instruct" // OctoML
  val llama_v3p1_405b_instruct = "llama-v3p1-405b-instruct" // Fireworks AI
  val llama_v3p1_70b_instruct = "llama-v3p1-70b-instruct" // Fireworks AI
  val llama_v3p1_8b_instruct = "llama-v3p1-8b-instruct" // Fireworks AI
  val llama_v3_70b_instruct = "llama-v3-70b-instruct" // Fireworks AI
  val llama_v3_8b_instruct = "llama-v3-8b-instruct" // Fireworks AI
  @Deprecated // not listed by the Groq models endpoint as of 2026-09-10
  val llama_3_1_405b_reasoning = "llama-3.1-405b-reasoning" // Groq
  @Deprecated // not listed by the Groq models endpoint as of 2026-09-10
  val llama_3_1_70b_versatile = "llama-3.1-70b-versatile" // Groq
  @Deprecated // not listed by the Groq models endpoint as of 2026-09-10
  val llama_3_1_8b_instant = "llama-3.1-8b-instant" // Groq
  @Deprecated // not listed by the Groq models endpoint as of 2026-09-10
  val llama3_70b_8192 = "llama3-70b-8192" // Groq
  @Deprecated // not listed by the Groq models endpoint as of 2026-09-10
  val llama3_8b_8192 = "llama3-8b-8192" // Groq
  val hermes_2_pro_llama_3_8b = "hermes-2-pro-llama-3-8b" // OctoML
  val llama2 = "llama2" // Ollama
  val llama_2_7b_chat = "llama-2-7b-chat"
  val llama_v2_7b_chat = "llama-v2-7b-chat" // Fireworks AI
  val llama_2_13b_chat = "llama-2-13b-chat" // OctoML
  val llama_v2_13b_chat = "llama-v2-13b-chat" // Fireworks AI
  val llama_2_70b_chat = "llama-2-70b-chat" // OctoML
  val llama_v2_70b_chat = "llama-v2-70b-chat" // Fireworks AI
  @Deprecated // not listed by the Groq models endpoint as of 2026-09-10
  val llama2_70b_4096 = "llama2-70b-4096" // Groq
  val llama2_7b_summarize = "llama2-7b-summarize" // Fireworks AI (completion)
  val llamaguard_7b = "llamaguard-7b" // OctoML
  val medllama2 = "medllama2" // Ollama
  val meta_llama_3_1_405b_instruct_turbo =
    "meta-llama/Meta-Llama-3.1-405B-Instruct-Turbo" // Together AI
  val meta_llama_3_1_70b_instruct_turbo =
    "meta-llama/Meta-Llama-3.1-70B-Instruct-Turbo" // Together AI
  val meta_llama_3_1_8b_instruct_turbo =
    "meta-llama/Meta-Llama-3.1-8B-Instruct-Turbo" // Together AI
  val llama_2_13b_chat_hf = "meta-llama/Llama-2-13b-chat-hf" // Together AI
  val llama_2_70b_chat_hf = "meta-llama/Llama-2-70b-chat-hf" // Together AI
  val llama_2_7b_chat_hf = "meta-llama/Llama-2-7b-chat-hf" // Together AI
  val llama_3_70b_chat_hf = "meta-llama/Llama-3-70b-chat-hf" // Together AI
  val meta_llama_3_70B_instruct_turbo =
    "meta-llama/Meta-Llama-3-70B-Instruct-Turbo" // Together AI
  val llama_3_8b_chat_hf = "meta-llama/Llama-3-8b-chat-hf" // Together AI
  @Deprecated
  val meta_llama_3_70b_instruct_to_ai = "meta-llama/Meta-Llama-3-70B-Instruct" // Together AI
  @Deprecated
  val meta_llama_3_8b_instruct_to_ai = "meta-llama/Meta-Llama-3-8B-Instruct" // Together AI
  val groq_llama_prompt_guard_2_22m = "meta-llama/llama-prompt-guard-2-22m" // Groq
  val groq_llama_prompt_guard_2_86m = "meta-llama/llama-prompt-guard-2-86m" // Groq
  // Groq (preview) - Qwen 3.8 / 3.6 27B dense; Groq's agentic compound systems are gone from its
  // catalog (404 `model_not_found` and absent from `/v1/models` on 2026-10-09)
  val groq_qwen3_8_27b = "qwen/qwen3.8-27b" // Groq
  val groq_qwen3_6_27b = "qwen/qwen3.6-27b" // Groq
  @deprecated("Gone from Groq's catalog (404 since 2026-10-09)", "1.5.0")
  val groq_compound =
    "groq/compound" // Groq (agentic system with built-in web search / code exec)
  @deprecated("Gone from Groq's catalog (404 since 2026-10-09)", "1.5.0")
  val groq_compound_mini = "groq/compound-mini" // Groq
  val groq_allam_2_7b = "allam-2-7b" // Groq (Arabic)
  val groq_orpheus_v1_english = "canopylabs/orpheus-v1-english" // Groq (TTS)
  val groq_orpheus_arabic_saudi = "canopylabs/orpheus-arabic-saudi" // Groq (TTS)

  // Mistral
  @Deprecated // not listed by the Groq models endpoint as of 2026-09-10
  val mistral_saba_24b = "mistral-saba-24b" // Groq
  // Mistral - ids as listed by `GET /v1/models` on 2026-09-10; the `*-latest` aliases are
  // rolling pointers
  // Mistral Large 4 (public preview 2026-10-06, open weights promised for the end of October;
  // live-verified 2026-10-07): 1.05T parameters / 52B active, vision, 512k context per
  // /v1/models (1M per the docs), $0.68 / $2.09 per MTok (sale; $1.36 / $4.18 list). Reasons by
  // default and then answers `content` as a list of thinking / text chunks;
  // reasoning_effort only `none` / `high`; json_schema, tools (auto / required / named),
  // images, prefix; `max_completion_tokens` is a 422. `mistral-large-latest` is still Large 3
  val mistral_large_4 = "mistral-large-4"
  val mistral_large_4_0 = "mistral-large-4-0" // alias of mistral-large-4
  val mistral_large_2512 = "mistral-large-2512" // Mistral Large 3
  val mistral_medium_2604 = "mistral-medium-2604" // Mistral Medium 3.5
  val mistral_medium_3_5 = "mistral-medium-3.5" // Mistral (alias of mistral-medium-2604)
  // not in the /models listing any more but still resolves (live-verified 2026-09-10)
  val mistral_medium_2508 = "mistral-medium-2508" // Mistral Medium 3.1
  val mistral_small_2603 = "mistral-small-2603" // Mistral Small 4
  val ministral_14b_2512 = "ministral-14b-2512" // Ministral 3 14B
  val ministral_8b_2512 = "ministral-8b-2512" // Ministral 3 8B
  val ministral_3b_2512 = "ministral-3b-2512" // Ministral 3 3B
  val ministral_14b_latest = "ministral-14b-latest" // Mistral (rolling alias)
  val ministral_8b_latest = "ministral-8b-latest" // Mistral (rolling alias)
  val ministral_3b_latest = "ministral-3b-latest" // Mistral (rolling alias)
  val magistral_medium_latest = "magistral-medium-latest" // Mistral (reasoning)
  val magistral_small_latest = "magistral-small-latest" // Mistral (reasoning)
  val codestral_2508 = "codestral-2508" // Mistral (code)
  val codestral_latest = "codestral-latest" // Mistral (rolling alias)
  val mistral_code_latest = "mistral-code-latest" // Mistral (code)
  val mistral_code_fim_latest = "mistral-code-fim-latest" // Mistral (fill-in-the-middle)
  val mistral_vibe_cli_latest = "mistral-vibe-cli-latest" // Mistral (coding agent)
  val mistral_vibe_cli_fast = "mistral-vibe-cli-fast" // Mistral (coding agent)
  val mistral_vibe_cli_with_tools = "mistral-vibe-cli-with-tools" // Mistral (coding agent)
  // Mistral-hosted Z.ai GLM 5.3 (listed 2026-09-29; aliases "zai-glm-5", "zai-glm-latest")
  val mistral_zai_glm_5_3 = "zai-glm-5-3"
  // Mistral-hosted Z.ai GLM 5.3 Flash (listed 2026-10-29, 1M context, vision; effort low /
  // high / max only, like GLM 5.3)
  val mistral_zai_glm_5_3_flash = "zai-glm-5-3-flash"
  // Mistral-hosted DeepSeek V4.1 Flash 1017 (listed 2026-10-29, 1M context, vision; effort
  // none / low / high / xhigh / max - minimal and medium are 400s there)
  val mistral_deepseek_v4_1_flash_1017 = "deepseek-v4-1-flash-1017"
  val mistral_zai_glm_5_2 = "zai-glm-5-2" // Mistral-hosted Z.ai GLM 5.2 (also "glm-5-2")
  // Mistral (Lean 4 proof engineering) - "labs-leanstral-1-5" is now an alias of 1.5.1
  val labs_leanstral_1_5_1 = "labs-leanstral-1-5-1"
  val labs_leanstral_1_5 =
    "labs-leanstral-1-5" // Mistral (Lean 4 proof engineering; retires 2026-09-30)
  val mistral_ocr_4_1 = "mistral-ocr-4-1" // Mistral OCR 4.1 (GA 2026-08-31)
  val mistral_ocr_4_0 = "mistral-ocr-4-0" // Mistral OCR 4.0
  val mistral_ocr_2512 = "mistral-ocr-2512" // Mistral OCR 3
  val mistral_ocr_latest = "mistral-ocr-latest" // Mistral (rolling alias)
  val mistral_embed = "mistral-embed" // Mistral (embeddings)
  val codestral_embed = "codestral-embed" // Mistral (code embeddings)
  val mistral_moderation_2603 = "mistral-moderation-2603" // Mistral (moderation)
  val voxtral_small_2507 = "voxtral-small-2507" // Mistral (audio understanding)
  val voxtral_mini_2602 = "voxtral-mini-2602" // Mistral (audio transcription)
  val voxtral_mini_realtime_2602 = "voxtral-mini-realtime-2602" // Mistral (realtime audio)
  val voxtral_mini_transcribe_realtime_2602 =
    "voxtral-mini-transcribe-realtime-2602" // Mistral (realtime transcription)
  val voxtral_mini_tts_2603 = "voxtral-mini-tts-2603" // Mistral (text-to-speech)
  // rolling alias (resolves to the current Mistral Large)
  val mistral_large_latest = "mistral-large-latest" // Mistral
  @Deprecated // not listed by the Mistral models endpoint as of 2026-09-10
  val mistral_large_2407 = "mistral-large-2407" // Mistral
  @Deprecated // not listed by the Mistral models endpoint as of 2026-09-10
  val mistral_large_240 = "mistral-large-240" // Mistral
  // rolling alias (resolves to the current Mistral Medium)
  val mistral_medium_latest = "mistral-medium-latest" // Mistral
  @Deprecated // not listed by the Mistral models endpoint as of 2026-09-10
  val mistral_medium_2312 = "mistral-medium-2312" // Mistral
  // rolling alias (resolves to the current Mistral Small)
  val mistral_small_latest = "mistral-small-latest" // Mistral
  @Deprecated // not listed by the Mistral models endpoint as of 2026-09-10
  val mistral_small_2402 = "mistral-small-2402" // Mistral
  // open-mistral-nemo: currently points to open-mistral-nemo-2407.
  @Deprecated // not listed by the Mistral models endpoint as of 2026-09-10
  val open_mistral_nemo = "open-mistral-nemo" // Mistral
  @Deprecated // not listed by the Mistral models endpoint as of 2026-09-10
  val open_mistral_nemo_2407 = "open-mistral-nemo-2407" // Mistral
  val mixtral_8x22b = "mixtral-8x22b" // Fireworks AI and OctML (completion API)
  @Deprecated
  val mixtral_8x22b_instruct_preview = "mixtral-8x22b-instruct-preview" // Fireworks AI
  val mixtral_8x22b_instruct = "mixtral-8x22b-instruct" // Fireworks AI and OctoML
  val mixtral_8x22b_hf = "mixtral-8x22b-hf" // Fireworks AI
  val mixtral_8x22b_instruct_hf = "mixtral-8x22b-instruct-hf" // Fireworks AI
  val mixtral_8x22b_finetuned = "mixtral-8x22b-finetuned" // OctoML
  val mistral_7b_instruct = "mistral-7b-instruct" // OctoML
  val mixtral_8x7b_instruct = "mixtral-8x7b-instruct" // Fireworks AI and OctoML
  @Deprecated // not listed by the Groq models endpoint as of 2026-09-10
  val mixtral_8x7b_32768 = "mixtral-8x7b-32768" // Groq
  val mistral_7b_instruct_4k = "mistral-7b-instruct-4k" // Fireworks AI
  val new_mixtral_chat = "new-mixtral-chat" // Fireworks AI
  val nous_hermes_2_mixtral_8x7b_dpo = "nous-hermes-2-mixtral-8x7b-dpo" // OctoML
  val nous_hermes_2_mistral_7b_dpo = "nous-hermes-2-mistral-7b-dpo" // OctoML
  val hermes_2_pro_mistral_7b = "hermes-2-pro-mistral-7b" // Fireworks
  val nous_hermes_2_mistral_7b_dpo_to_ai =
    "NousResearch/Nous-Hermes-2-Mistral-7B-DPO" // Together AI
  val nous_hermes_2_mixtral_8x7b_dpo_to_ai =
    "NousResearch/Nous-Hermes-2-Mixtral-8x7B-DPO" // Together AI
  val nous_hermes_2_mixtral_8x7b_sft_to_ai =
    "NousResearch/Nous-Hermes-2-Mixtral-8x7B-SFT" // Together AI
  val mistral_large = "mistral-large"
  val mistral_7b_instruct_v0_1 = "mistralai/Mistral-7B-Instruct-v0.1" // Together AI
  val mistral_7b_instruct_v0_2 = "mistralai/Mistral-7B-Instruct-v0.2" // Together AI
  val mistral_7b_instruct_v0_3 = "mistralai/Mistral-7B-Instruct-v0.3" // Together AI
  val mixtral_8x22b_instruct_v0_1 = "mistralai/Mixtral-8x22B-Instruct-v0.1" // Together AI
  val mixtral_8x7b_instruct_v0_1 = "mistralai/Mixtral-8x7B-Instruct-v0.1" // Together AI
  val mistral_7b_openorca = "Open-Orca/Mistral-7B-OpenOrca" // Together AI

  // Gemma
  val gemma2_9b_it = "gemma2-9b-it" // Fireworks AI
  val gemma = "gemma" // Ollama
  val gemma_7b_it = "gemma-7b-it" // Fireworks AI, OctoML, and Groq
  val gemma_2b_it_to_ai = "google/gemma-2b-it" // Together AI
  val gemma_7b_it_to_ai = "google/gemma-7b-it" // Together AI
  val gemma_2_9b_it_to_ai = "google/gemma-2-9b-it" // Together AI

  // Qwen
  val qwen2_vl_72b_instruct = "Qwen/Qwen2-VL-72B-Instruct" // Together AI - vision
  val qwen2_5_72b_instruct_turbo = "Qwen/Qwen2.5-72B-Instruct-Turbo" // Together AI
  val qwen_qwq_32b_preview = "qwen/qwq-32b-preview" // Together AI - reasoning
  val qwen1_5_0_5b_chat = "Qwen/Qwen1.5-0.5B-Chat" // Together AI
  val qwen1_5_1_8b_chat = "Qwen/Qwen1.5-1.8B-Chat" // Together AI
  val qwen1_5_110b_chat = "Qwen/Qwen1.5-110B-Chat" // Together AI
  val qwen1_5_14b_chat = "Qwen/Qwen1.5-14B-Chat" // Together AI
  val qwen1_5_32b_chat = "Qwen/Qwen1.5-32B-Chat" // Together AI
  val qwen1_5_4b_chat = "Qwen/Qwen1.5-4B-Chat" // Together AI
  val qwen1_5_72b_chat = "Qwen/Qwen1.5-72B-Chat" // Together AI
  val qwen1_5_7b_chat = "Qwen/Qwen1.5-7B-Chat" // Together AI
  val qwen2_72b_instruct = "Qwen/Qwen2-72B-Instruct" // Together AI

  // Zhipu AI / GLM
  val glm_4_6 = "glm-4.6"
  val glm_4_7 = "glm-4.7"
  val zhipu_glm_4_6 = "zhipu/glm-4.6"
  val zhipu_glm_4_7 = "zhipu/glm-4.7"

  // Google Gemini and Vertex AI

  // rolling aliases (resolve to the current stable model, e.g. gemini-flash-latest -> gemini-3.7-flash as of 2026-09)
  val gemini_flash_latest = "gemini-flash-latest"
  val gemini_flash_lite_latest = "gemini-flash-lite-latest"
  val gemini_pro_latest = "gemini-pro-latest"

  // Gemini 4 Argon (on the Gemini API since 2026-10-13; announced 2026-09-30 for trusted cyber
  // defenders first): Google's flagship reasoning model - 1,048,576 input tokens, the listing
  // says 32,768 output but `maxOutputTokens` up to 1M is accepted (OpenRouter: ~944k through AI
  // Studio, 65,536 through Vertex AI); $2 / $10 per 1M tokens (OpenRouter's listing); thinking
  // levels LOW / MEDIUM / HIGH (MINIMAL is a 400), json_schema, function calling, Google Search,
  // code execution and URL context; no penalties and one candidate only, like Gemini 3.x
  val gemini_4_argon = "gemini-4-argon"
  // Gemini 4 Carbon (2026-11-10): Google's strongest reasoning model, above Argon (software
  // engineering, multimodal knowledge work, scientific reasoning, cyber defense) - 1M context;
  // $4 / $20 per 1M tokens after the introductory period (ends 2026-11-30). Live 2026-11-11:
  // Argon's API - thinking levels LOW / MEDIUM / HIGH (MINIMAL a 400), `thinkingBudget` taken,
  // json_schema, function calling, Google Search, URL context; penalties and n > 1 are 400s
  val gemini_4_carbon = "gemini-4-carbon"
  // Gemini 4 Hydrogen (2026-11-12, the fast model of the Gemini 4 family; also OpenRouter's
  // `google/gemini-4-hydrogen`) - 1,048,576 input / 65,536 output tokens. Live 2026-11-16:
  // thinking levels LOW / MEDIUM / HIGH (MINIMAL a 400), Argon's API otherwise - covered by
  // isGemini4 (Gemini4ArgonSmokeTest model=gemini-4-hydrogen, 19 of 19)
  val gemini_4_hydrogen = "gemini-4-hydrogen"

  val gemini_3_1_pro = "gemini-3.1-pro"
  val gemini_3_1_pro_preview = "gemini-3.1-pro-preview"
  val gemini_3_1_pro_preview_customtools = "gemini-3.1-pro-preview-customtools"
  // Input token limit: 1048576; Output token limit: 65536
  val gemini_3_flash_preview = "gemini-3-flash-preview"
  // Input token limit: 1048576; Output token limit: 65536
  val gemini_3_pro = "gemini-3-pro"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_3_pro_preview = "gemini-3-pro-preview"
  val gemini_3_pro_image = "gemini-3-pro-image"
  val gemini_3_pro_image_preview = "gemini-3-pro-image-preview"
  val gemini_2_5_pro = "gemini-2.5-pro"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_5_pro_preview_06_05 = "gemini-2.5-pro-preview-06-05"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_5_pro_preview_05_06 = "gemini-2.5-pro-preview-05-06"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_5_pro_preview_03_25 = "gemini-2.5-pro-preview-03-25"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_5_pro_exp_03_25 = "gemini-2.5-pro-exp-03-25"

  // Input token limit: 1048576; Output token limit: 65536
  // Gemini 3.8 Flash (GA 2026-09-02): 1,048,576 context, 65,536 max output; thinking levels
  // LOW/MEDIUM/HIGH only (MINIMAL returns an error, like 3.7 Flash); structured outputs,
  // function calling, and Batch API supported
  val gemini_3_8_flash = "gemini-3.8-flash"
  val gemini_3_7_flash = "gemini-3.7-flash"
  val gemini_3_6_flash = "gemini-3.6-flash"
  val gemini_3_5_flash = "gemini-3.5-flash"
  val gemini_3_5_flash_lite = "gemini-3.5-flash-lite"
  val gemini_3_1_flash_lite = "gemini-3.1-flash-lite"
  val gemini_3_1_flash_lite_preview = "gemini-3.1-flash-lite-preview"
  val gemini_3_1_flash_image = "gemini-3.1-flash-image"
  val gemini_3_1_flash_image_preview = "gemini-3.1-flash-image-preview"
  val gemini_3_1_flash_lite_image = "gemini-3.1-flash-lite-image"

  // Gemini TTS / transcription / live (audio)
  val gemini_3_8_flash_tts = "gemini-3.8-flash-tts" // listed 2026-09-29
  val gemini_3_8_flash_lite_tts = "gemini-3.8-flash-lite-tts" // listed 2026-09-29
  // Live API only (bidiGenerateContent) - not usable by the chat adapter
  val gemini_3_8_live = "gemini-3.8-live" // listed 2026-09-29
  val gemini_3_8_live_extended_thinking =
    "gemini-3.8-live-extended-thinking" // listed 2026-09-29
  val gemini_2_5_flash_preview_tts = "gemini-2.5-flash-preview-tts"
  val gemini_2_5_pro_preview_tts = "gemini-2.5-pro-preview-tts"
  val gemini_3_1_flash_tts_preview = "gemini-3.1-flash-tts-preview"
  val gemini_3_5_transcribe = "gemini-3.5-transcribe"
  val gemini_3_5_transcribe_live = "gemini-3.5-transcribe-live"
  val gemini_3_5_live_translate_preview = "gemini-3.5-live-translate-preview"
  val gemini_3_1_flash_live_preview = "gemini-3.1-flash-live-preview"
  val gemini_2_5_flash_native_audio_latest = "gemini-2.5-flash-native-audio-latest"
  val gemini_2_5_flash_native_audio_preview_09_2025 =
    "gemini-2.5-flash-native-audio-preview-09-2025"
  val gemini_2_5_flash_native_audio_preview_12_2025 =
    "gemini-2.5-flash-native-audio-preview-12-2025"

  // Gemini specialised (robotics / computer use)
  val gemini_robotics_er_2_preview = "gemini-robotics-er-2-preview"
  val gemini_robotics_er_2_streaming_preview = "gemini-robotics-er-2-streaming-preview"
  val gemini_2_5_computer_use_preview_10_2025 = "gemini-2.5-computer-use-preview-10-2025"

  // Gemini Omni (native multimodal)
  // the omni models answer generateContent with 400 "This model only supports Interactions API"
  // (live 2026-09-26) - the Gemini adapter cannot serve them
  val gemini_omni_1_1_flash = "gemini-omni-1.1-flash"
  val gemini_omni_flash_preview = "gemini-omni-flash-preview"
  // Other models served by the Gemini API (listed 2026-09-10)
  val gemma_4_31b_it = "gemma-4-31b-it" // Gemini API
  val gemma_4_26b_a4b_it = "gemma-4-26b-a4b-it" // Gemini API
  val deep_research_preview_04_2026 = "deep-research-preview-04-2026" // Gemini API (agent)
  val deep_research_max_preview_04_2026 =
    "deep-research-max-preview-04-2026" // Gemini API (agent)
  val deep_research_pro_preview_12_2025 =
    "deep-research-pro-preview-12-2025" // Gemini API (agent)
  val antigravity_preview_09_2026 = "antigravity-preview-09-2026" // Gemini API (agent)
  val antigravity_preview_05_2026 = "antigravity-preview-05-2026" // Gemini API (agent)
  val antigravity_preview_latest = "antigravity-preview-latest" // Gemini API (agent, alias)
  val nano_banana_pro_preview = "nano-banana-pro-preview" // Gemini API (image)
  val veo_3_1_generate_preview = "veo-3.1-generate-preview" // Gemini API (video)
  val veo_3_1_fast_generate_preview = "veo-3.1-fast-generate-preview" // Gemini API (video)
  val veo_3_1_lite_generate_preview = "veo-3.1-lite-generate-preview" // Gemini API (video)
  val lyria_3_5 = "lyria-3.5" // Gemini API (music)

  val gemini_2_5_flash = "gemini-2.5-flash"
  val gemini_2_5_flash_lite = "gemini-2.5-flash-lite"
  val gemini_2_5_flash_image = "gemini-2.5-flash-image"
  val gemini_2_5_flash_live_api = "gemini-2.5-flash-live-api"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_5_flash_preview_04_17_thinking = "gemini-2.5-flash-preview-04-17-thinking"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_5_flash_preview_04_17 = "gemini-2.5-flash-preview-04-17"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_5_flash_preview_05_20 = "gemini-2.5-flash-preview-05-20"

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_0_pro_exp_02_05 = "gemini-2.0-pro-exp-02-05"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_0_pro_exp = "gemini-2.0-pro-exp"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_0_flash_thinking_exp_01_21 = "gemini-2.0-flash-thinking-exp-01-21"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_0_flash_thinking_exp_1219 = "gemini-2.0-flash-thinking-exp-1219"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_0_flash_thinking_exp = "gemini-2.0-flash-thinking-exp"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_0_flash_lite_preview_02_05 = "gemini-2.0-flash-lite-preview-02-05"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_0_flash_lite_preview = "gemini-2.0-flash-lite-preview"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_0_flash_lite = "gemini-2.0-flash-lite"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_0_flash_001 = "gemini-2.0-flash-001"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_0_flash = "gemini-2.0-flash"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_2_0_flash_exp = "gemini-2.0-flash-exp"

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_flash_8b_exp_0924 = "gemini-1.5-flash-8b-exp-0924"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_flash_8b_exp_0827 = "gemini-1.5-flash-8b-exp-0827"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_flash_8b_latest = "gemini-1.5-flash-8b-latest"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_flash_8b_001 = "gemini-1.5-flash-8b-001"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_flash_8b = "gemini-1.5-flash-8b"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_flash_002 = "gemini-1.5-flash-002"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_flash = "gemini-1.5-flash"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_flash_001_tuning = "gemini-1.5-flash-001-tuning"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_flash_001 = "gemini-1.5-flash-001"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_flash_latest = "gemini-1.5-flash-latest"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_pro = "gemini-1.5-pro"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_pro_002 = "gemini-1.5-pro-002"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_pro_001 = "gemini-1.5-pro-001"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_5_pro_latest = "gemini-1.5-pro-latest"

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_0_pro_vision_001 = "gemini-1.0-pro-vision-001"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_0_pro_vision_latest = "gemini-1.0-pro-vision-latest"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_0_pro_001 = "gemini-1.0-pro-001"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_0_pro = "gemini-1.0-pro"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_1_0_pro_latest = "gemini-1.0-pro-latest"

  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_pro = "gemini-pro"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_pro_vision = "gemini-pro-vision"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_exp_1206 = "gemini-exp-1206"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_flash_experimental = "gemini-flash-experimental"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_pro_experimental = "gemini-pro-experimental"
  @deprecated("No longer served by the Gemini API (404 as of 2026-09-25)", "1.4.0")
  val gemini_experimental = "gemini-experimental"
  val text_embedding_004 = "text-embedding-004"
  val gemini_embedding_2 = "gemini-embedding-2"
  val gemini_embedding_2_preview = "gemini-embedding-2-preview"
  val gemini_embedding_001 = "gemini-embedding-001"

  // Minimax

  // MiniMax direct API (api.minimax.io / api.minimaxi.com) - the models MiniMax's docs list
  // (2026-10-24, 1M context each); Flash always thinks (`miniMaxFlash` conversions), M3 thinks
  // into `content` unless `reasoning_split` (`miniMaxM3` conversions)
  val minimax_m3_1_flash = "MiniMax-M3.1-Flash" // MiniMax
  val minimax_m3 = "MiniMax-M3" // MiniMax
  @deprecated(
    "MiniMax retired M2.7 on its direct API - a 404 \"The model is no longer available.\" " +
      "(2026-11-02, every M2.x id it still lists) - use minimax_m3 or minimax_m3_1_flash",
    "1.7.0"
  )
  val minimax_m2_7 = "MiniMax-M2.7" // MiniMax

  // MiniMax M2.x - MoE 230B total / 10B active, coding & agentic
  // Fireworks AI uses short form (full path: accounts/fireworks/models/minimax-m2*)
  val minimax_m2 = "minimax-m2" // Fireworks AI
  val minimax_m2p1 = "minimax-m2p1" // Fireworks AI
  val minimax_m2p5 = "minimax-m2p5" // Fireworks AI
  val minimax_m2p7 = "minimax-m2p7" // Fireworks AI
  val minimaxai_minimax_m2 = "MiniMaxAI/MiniMax-M2" // Together AI
  val minimaxai_minimax_m2_1 = "MiniMaxAI/MiniMax-M2.1" // Together AI
  val minimaxai_minimax_m2_5 = "MiniMaxAI/MiniMax-M2.5" // Together AI
  val minimaxai_minimax_m2_7 = "MiniMaxAI/MiniMax-M2.7" // Together AI
  val sambanova_minimax_m2 = "MiniMax-M2" // SambaNova
  val sambanova_minimax_m2_5 = "MiniMax-M2.5" // SambaNova
  val sambanova_minimax_m2_7 = "MiniMax-M2.7" // SambaNova
  @Deprecated // not listed by the Groq models endpoint as of 2026-09-10
  val moonshotai_kimi_k2_instruct = "moonshotai/kimi-k2-instruct" // Groq
  // context 262,144
  val moonshotai_kimi_k2_instruct_0905 = "moonshotai/kimi-k2-instruct-0905"

  // Other
  val phi_3_vision_128k_instruct = "phi-3-vision-128k-instruct" // Fireworks AI
  val drbx_instruct = "dbrx-instruct" // Fireworks AI
  val dbrx_instruct_databricks_to_ai = "databricks/dbrx-instruct" // Together AI
  val dbrx_instruct_medaltv = "medaltv/dbrx-instruct" // Together AI
  val firellava_13b = "firellava-13b" // Fireworks AI
  val firefunction_v1 = "firefunction-v1" // Fireworks AI
  val bleat_adapter = "bleat-adapter" // Fireworks AI (completion)
  val smaug_72b_chat = "smaug-72b-chat" // OctoML
  val cohere_command_r_plus = "cohere-command-r-plus"
  val yi_large = "yi-large" // Fireworks AI - accounts/yi-01-ai/models/yi-large
  val nous_hermes_2_yi_34b = "NousResearch/Nous-Hermes-2-Yi-34B" // Together AI
  val yi_34b_chat = "zero-one-ai/Yi-34B-Chat" // Together AI
  val whisper_large_v3 = "whisper-large-v3" // Groq (audio)
  val whisper_large_v3_turbo = "whisper-large-v3-turbo" // Groq (audio)

  val chronos_hermes_13b = "Austism/chronos-hermes-13b" // Together AI
  val mythomax_l2_13b = "Gryphe/MythoMax-L2-13b" // Together AI
  val nous_capybara_7b_v1p9 = "NousResearch/Nous-Capybara-7B-V1p9" // Together AI
  val nous_hermes_llama2_13b = "NousResearch/Nous-Hermes-Llama2-13b" // Together AI
  val nous_hermes_llama_2_7b = "NousResearch/Nous-Hermes-llama-2-7b" // Together AI
  val snowflake_arctic_instruct = "Snowflake/snowflake-arctic-instruct" // Together AI
  val remm_slerp_l2_13b = "Undi95/ReMM-SLERP-L2-13B" // Together AI
  val toppy_m_7b = "Undi95/Toppy-M-7B" // Together AI
  val wizardlm_13b_v1_2 = "WizardLM/WizardLM-13B-V1.2" // Together AI
  val olmo_7b_instruct = "allenai/OLMo-7B-Instruct" // Together AI
  val codellama_13b_instruct_hf = "codellama/CodeLlama-13b-Instruct-hf" // Together AI
  val codellama_34b_instruct_hf = "codellama/CodeLlama-34b-Instruct-hf" // Together AI
  val codellama_70b_instruct_hf = "codellama/CodeLlama-70b-Instruct-hf" // Together AI
  val codellama_7b_instruct_hf = "codellama/CodeLlama-7b-Instruct-hf" // Together AI
  val dolphin_2_5_mixtral_8x7b =
    "cognitivecomputations/dolphin-2.5-mixtral-8x7b" // Together AI
  val deepseek_coder_33b_instruct = "deepseek-ai/deepseek-coder-33b-instruct" // Together AI
  val deepseek_llm_67b_chat = "deepseek-ai/deepseek-llm-67b-chat" // Together AI
  val platypus2_70b_instruct = "garage-bAInd/Platypus2-70B-instruct" // Together AI
  val vicuna_13b_v1_5 = "lmsys/vicuna-13b-v1.5" // Together AI
  val vicuna_7b_v1_5 = "lmsys/vicuna-7b-v1.5" // Together AI
  val wizardlm_2_8x22b = "microsoft/WizardLM-2-8x22B" // Together AI
  val openchat_3_5_1210 = "openchat/openchat-3.5-1210" // Together AI
  val snorkel_mistral_pairrm_dpo = "snorkelai/Snorkel-Mistral-PairRM-DPO" // Together AI
  val openhermes_2_mistral_7b = "teknium/OpenHermes-2-Mistral-7B" // Together AI
  val openhermes_2p5_mistral_7b = "teknium/OpenHermes-2p5-Mistral-7B" // Together AI
  val stripedhyena_nous_7b = "togethercomputer/StripedHyena-Nous-7B" // Together AI
  val alpaca_7b = "togethercomputer/alpaca-7b" // Together AI
  val solar_10_7b_instruct_v1_0 = "upstage/SOLAR-10.7B-Instruct-v1.0" // Together AI

  // Grok
  // Grok 4.7 (listed by xAI 2026-09-26): json_schema and reasoning_effort accepted,
  // presence_penalty rejected
  val grok_4_7 = "grok-4.7"
  // Grok 4.6 (2026-08-12): 500K context, knowledge cutoff 2026-02-01, reasoning effort
  // low/medium/high/xhigh - xAI's current flagship for coding and agentic work
  val grok_4_6 = "grok-4.6"
  // Grok 4.5 (2026-07): 500K context, coding / agent workflows
  val grok_4_5 = "grok-4.5"
  val grok_4_5_latest = "grok-4.5-latest"
  // Grok Build 0.1: 256K context, xAI's coding-agent model
  val grok_build_0_1 = "grok-build-0.1"
  // context 1,000,000
  val grok_4_3 = "grok-4.3"
  val grok_4_3_latest = "grok-4.3-latest"
  val grok_4_20_0309_reasoning = "grok-4.20-0309-reasoning"
  val grok_4_20_0309_non_reasoning = "grok-4.20-0309-non-reasoning"
  val grok_4_20_multi_agent_0309 = "grok-4.20-multi-agent-0309"
  // stable aliases of the dated 4.20 ids above (live-verified 2026-09-11)
  val grok_4_20 = "grok-4.20" // -> grok-4.20-0309-reasoning
  val grok_4_20_non_reasoning = "grok-4.20-non-reasoning"
  // multi-agent is rejected by the chat completions API ("Multi Agent requests are not
  // allowed on chat completions") - use it through the Responses API
  val grok_4_20_multi_agent = "grok-4.20-multi-agent"
  // Grok image / video gen
  val grok_imagine_image = "grok-imagine-image"
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_imagine_image_pro = "grok-imagine-image-pro"
  val grok_imagine_image_quality = "grok-imagine-image-quality"
  val grok_imagine_video = "grok-imagine-video"
  val grok_imagine_image_2_0 = "grok-imagine-image-2.0" // recommended for images
  val grok_imagine_video_1_5 = "grok-imagine-video-1.5" // recommended for videos
  // Grok voice (speech-to-speech)
  val grok_voice_think_fast_2_0 = "grok-voice-think-fast-2.0"
  @Deprecated
  val grok_voice_think_fast_1_0 = "grok-voice-think-fast-1.0"
  // context 2,000,000
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_4_1_fast_reasoning = "grok-4-1-fast-reasoning"
  // context 2,000,000
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_4_1_fast_non_reasoning = "grok-4-1-fast-non-reasoning"
  // context 256,000
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_4 = "grok-4"
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_4_latest = "grok-4-latest"
  // context 256,000
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_4_0709 = "grok-4-0709"
  // context 2,000,000
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_4_fast_reasoning = "grok-4-fast-reasoning"
  // context 2,000,000
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_4_fast_non_reasoning = "grok-4-fast-non-reasoning"
  // context 256,000
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_code_fast_1 = "grok-code-fast-1"
  // context 131,072
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_3_beta = "grok-3-beta"
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_3 = "grok-3"
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_3_latest = "grok-3-latest"

  // context 131,072
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_3_fast_beta = "grok-3-fast-beta"
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_3_fast = "grok-3-fast"
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_3_fast_latest = "grok-3-fast-latest"

  // context 131,072
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_3_mini_beta = "grok-3-mini-beta"
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_3_mini = "grok-3-mini"
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_3_mini_latest = "grok-3-mini-latest"

  // context 131,072
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_3_mini_fast_beta = "grok-3-mini-fast-beta"
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_3_mini_fast = "grok-3-mini-fast"
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_3_mini_fast_latest = "grok-3-mini-fast-latest"

  // context 131072
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_2_latest = "grok-2-latest"
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_2 = "grok-2"
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_2_1212 = "grok-2-1212"
  // context 131072
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_beta = "grok-beta"
  // context 32768
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_2_vision_latest = "grok-2-vision-latest"
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_2_vision = "grok-2-vision"
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_2_vision_1212 = "grok-2-vision-1212"
  // context 8192
  @Deprecated // not listed by the xAI models endpoint as of 2026-09-10
  val grok_vision_beta = "grok-vision-beta"

  // Deepseek
  // DeepSeek V4 (direct API). `GET /models` lists `deepseek-flash` and `deepseek-v4-pro`
  // (2026-09-10); `deepseek-v4-flash` (-> DeepSeek-V4-Flash-0731) still resolves as an alias,
  // `deepseek-v4-pro` -> DeepSeek-V4-Pro-0813. Thinking vs non-thinking is a request mode, not
  // a separate model id anymore. Since 2026-10-17 `deepseek-flash` is served by
  // DeepSeek-V4.1-Flash-1017 (open weights, MIT, image input), and the retired
  // `deepseek-v4-flash` / `deepseek-v4-flash-vision-exp` names are routed to it too
  val deepseek_flash = "deepseek-flash" // Deepseek
  val deepseek_v4_flash = "deepseek-v4-flash" // Deepseek
  val deepseek_v4_pro = "deepseek-v4-pro" // Deepseek
  val deepseek_v4_flash_vision_exp =
    "deepseek-v4-flash-vision-exp" // Deepseek (experimental, image input)
  // Legacy aliases: DeepSeek announced their retirement for 2026-07-24, but `deepseek-chat`
  // still resolved to V4 Flash on 2026-09-10 - don't rely on it, use the V4 ids above.
  @Deprecated // retirement announced (2026-07-24), use deepseek_v4_flash / deepseek_flash
  val deepseek_chat = "deepseek-chat" // Deepseek
  @Deprecated // legacy
  val deepseek_coder = "deepseek-coder" // Deepseek
  @Deprecated // retirement announced (2026-07-24), use deepseek_v4_flash (thinking mode)
  val deepseek_reasoner = "deepseek-reasoner" // Deepseek
  val deepseek_r1_distill_llama_70b =
    "deepseek-r1-distill-llama-70b" // Groq and Fireworks (retired on Cerebras 2025-08-12)
  @Deprecated // not listed by the Groq models endpoint as of 2026-09-10
  val deepseek_r1_distill_qwen_32b = "deepseek-r1-distill-qwen-32b" // Groq
  val deepseek_ai_deepseek_r1_distill_llama_70b_free =
    "deepseek-ai/DeepSeek-R1-Distill-Llama-70B-free" // Together AI
  val deepseek_ai_deepseek_r1_distill_llama_70b =
    "deepseek-ai/DeepSeek-R1-Distill-Llama-70B" // Together AI
  val deepseek_ai_deepseek_r1_distill_qwen_14b =
    "deepseek-ai/DeepSeek-R1-Distill-Qwen-14B" // Together AI
  val deepseek_ai_deepseek_r1_distill_qwen_1_5b =
    "deepseek-ai/DeepSeek-R1-Distill-Qwen-1.5B" // Together AI
  val deepseek_ai_deepseek_r1 = "deepseek-ai/DeepSeek-R1" // Together AI
  val deepseek_r1 = "deepseek-r1" // Fireworks
  val deepseek_v3 = "deepseek-v3" // Fireworks
  val deepseek_v3_0324 = "deepseek-v3-0324" // Fireworks
  val deepseek_v2_lite_chat = "deepseek-v2-lite-chat" // Fireworks
  val deepseek_ai_deepseek_v3 = "deepseek-ai/DeepSeek-V3" // Together AI
  val deepseek_ai_deepseek_v4_pro = "deepseek-ai/DeepSeek-V4-Pro" // Together AI
  val deepseek_ai_deepseek_v4_pro_0813 = "deepseek-ai/DeepSeek-V4-Pro-0813" // Together AI
  val deepseek_ai_deepseek_v4_flash_0731 = "deepseek-ai/DeepSeek-V4-Flash-0731" // Together AI
  // DeepSeek V4.1 Flash - reasoning model, 1M context, tools + image input + strict json_schema
  // (live-verified 2026-09-11). Fireworks spells decimals with "p" (cf. glm-5p2, qwen3p8-max);
  // prepend "accounts/fireworks/models/" as the other Fireworks ids here do. Novita's form is
  // `novita_deepseek_v4_1_flash` below; Together AI lists it since 2026-09-12. Not served by
  // DeepSeek's own API, SambaNova, Cerebras, Groq or Bedrock, whose newest DeepSeek is V3.2.
  val deepseek_v4p1_flash = "deepseek-v4p1-flash" // Fireworks
  val deepseek_ai_deepseek_v4_1_flash = "deepseek-ai/DeepSeek-V4.1-Flash" // Together AI
  // Fireworks Research's Ember-1: Kimi K3 post-trained for ~40% fewer reasoning tokens; 1M
  // context, tools, image input (released 2026-09-24 as a two-week research preview)
  val ember_1 = "ember-1" // Fireworks
  // Together AI - other 2026 open-weight flagships (listed 2026-09-10)
  val qwen_qwen3_8_flash = "Qwen/Qwen3.8-Flash" // Together AI
  val qwen_qwen3_8_2_4t_a95b = "Qwen/Qwen3.8-2.4T-A95B" // Together AI
  val qwen_qwen3_6_plus = "Qwen/Qwen3.6-Plus" // Together AI
  val moonshotai_kimi_k3 = "moonshotai/Kimi-K3" // Together AI
  val moonshotai_kimi_k2_7_code = "moonshotai/Kimi-K2.7-Code" // Together AI
  val moonshotai_kimi_k2_6 = "moonshotai/Kimi-K2.6" // Together AI
  val zai_org_glm_5_3 = "zai-org/GLM-5.3" // Together AI
  val zai_org_glm_5_3_flash = "zai-org/GLM-5.3-Flash" // Together AI
  val zai_org_glm_5_2 = "zai-org/GLM-5.2" // Together AI
  val zai_org_glm_5_1 = "zai-org/GLM-5.1" // Together AI
  val zai_org_glm_5 = "zai-org/GLM-5" // Together AI
  val minimaxai_minimax_m3 = "MiniMaxAI/MiniMax-M3" // Together AI
  val google_gemma_4_31b_it = "google/gemma-4-31B-it" // Together AI
  val google_gemma_4_26b_a4b_it = "google/gemma-4-26B-A4B-it" // Together AI
  val nvidia_nemotron_3_super_120b_a12b_fp8 =
    "nvidia/NVIDIA-Nemotron-3-Super-120B-A12B-FP8" // Together AI
  val nvidia_nemotron_3_ultra_550b_a55b = "nvidia/nemotron-3-ultra-550b-a55b" // Together AI
  // Meta Muse Glimmer 30B - dense ~30B open-weights (Apache 2.0) multimodal agentic model,
  // distilled from Muse Spark. A reasoning model: its reasoning comes back as
  // `message.reasoning` / `delta.reasoning` and counts toward max_tokens (a small budget can
  // end in empty content); 128k context, tools (auto and forced - a forced call reports
  // finish_reason "stop", which the typed stream reports as tool_calls), image input, strict
  // json_schema (live-verified 2026-09-29).
  val meta_models_muse_glimmer_30b = "meta-models/Muse-Glimmer-30B" // Together AI
  // Fireworks lists it (accounts/fireworks/models/muse-glimmer-30b) for on-demand deployments
  // only: `supportsServerless = false`, a plain serverless call is a 404 (2026-09-29)
  val muse_glimmer_30b = "muse-glimmer-30b" // Fireworks AI (on-demand deployment)

  // Meta Model API (`ChatProviderSettings.meta`: https://api.meta.ai/v1, `MODEL_API_KEY`):
  // Muse Wonder (2026-10-12, preview - Meta's most capable, for coding and long-horizon agentic
  // work) and Muse Spark (agentic / coding work at scale). Text, image, video, audio and PDF in,
  // text out, a 1,048,576-token context; they always reason - reasoning_effort minimal..max,
  // `none` is a 400, `max` on Muse Wonder and every Muse Spark 1.3 (not 1.2 / 1.1); json_schema
  // with constrained decoding; tool_choice "auto" only. A `-contributor` id is the cheaper
  // Contributor mode (prompts may train Meta's models). Muse Wonder Full is in Muse Code only.
  // Live-verified 2026-10-13 on the Meta Model API (examples/meta/MuseSmokeTest).
  val muse_wonder_1_0 = "muse-wonder-1.0"
  // Muse Ember (2026-11-09): the efficient execution model of the family (sub-agent tasks, tool
  // calls, routing); 1,048,576 context, 524,288 output, Standard mode only (no contributor id).
  // Live 2026-11-11: the Muse rules - reasoning always on and private, effort minimal..max (max
  // the default, `none` a 400), stop / logit_bias / logprobs / verbosity 400s, n = 1,
  // tool_choice "auto" only, strict json_schema enforced
  val muse_ember_1_0 = "muse-ember-1.0"
  val muse_spark_1_3 = "muse-spark-1.3"
  val muse_spark_1_3_contributor = "muse-spark-1.3-contributor"
  val muse_spark_1_2 = "muse-spark-1.2"
  val muse_spark_1_2_contributor = "muse-spark-1.2-contributor"
  val muse_spark_1_1 = "muse-spark-1.1"
  // the same on OpenRouter (`ChatProviderSettings.openRouter`; it gates them behind an 18+ age
  // confirmation in the account's settings - a 403 until then, 2026-10-13)
  val openrouter_muse_wonder = "meta/muse-wonder" // $4 / $20 per 1M tokens
  val openrouter_muse_ember = "meta/muse-ember"
  val openrouter_muse_spark_1_3 = "meta/muse-spark-1.3"
  val openrouter_muse_spark_1_3_contributor = "meta/muse-spark-1.3-contributor"
  val openrouter_muse_spark_1_2 = "meta/muse-spark-1.2"
  val openrouter_muse_spark_1_2_contributor = "meta/muse-spark-1.2-contributor"
  val openrouter_muse_spark_1_1 = "meta/muse-spark-1.1"
  val openrouter_muse_glimmer_30b = "meta/muse-glimmer-30b"
  // Muse Spark Open (2026-10-15): Meta's open-weight Muse Spark - 816B total / 42B active
  // parameters, a 1,048,576-token context, text / image / video / audio in - on OpenRouter and
  // Vercel's AI Gateway (`meta/muse-spark-open`, $1.25 / $4.25 per 1M tokens), Together and
  // Fireworks (below), with its weights on Hugging Face; not on the Meta Model API. It always
  // reasons and returns the reasoning; its hosts take reasoning_effort differently
  // (`ChatCompletionSettingsConversions.isMuseSparkOpen`, live 2026-10-15)
  val openrouter_muse_spark_open = "meta/muse-spark-open"
  val meta_models_muse_spark_open_816b_a42b =
    "meta-models/Muse-Spark-Open-816B-A42B" // Together AI (and the Hugging Face weights)
  val muse_spark_open = "muse-spark-open" // Fireworks AI (prepend accounts/fireworks/models/)

  // Tencent HY4 preview (2026-10) and HY3 - the same id on Novita and OpenRouter. Live 2026-10-13
  // through OpenRouter (served by Novita, SiliconFlow or Makora): HY4 preview reasons and calls
  // tools, but its json_schema output is flaky - runs of whitespace, once an empty field - while
  // JSON-object mode with the schema in the prompt answered 5 of 5, so it is left out of
  // `models-supporting-json-schema`; its text may end in a stray `</think:opensource>` tag
  val tencent_hy4_preview = "tencent/hy4-preview"
  val tencent_hy3 = "tencent/hy3"

  // openai oss
  val gpt_oss_20b = "gpt-oss-20b" // fireworks
  val gpt_oss_120b = "gpt-oss-120b" // Fireworks, Cerebras
  val openai_gpt_oss_120b = "openai/gpt-oss-120b" // groq, Together AI, Novita
  val openai_gpt_oss_20b = "openai/gpt-oss-20b" // groq, Together AI, Novita
  // context 131,072
  val openai_gpt_oss_safeguard_20b = "openai/gpt-oss-safeguard-20b"

  // Sonar (Perplexity)
  // NOTE: Perplexity is retiring the Sonar Chat Completions endpoint (`/chat/completions`) on
  // 2026-09-27 in favour of its Agent API (`POST /v1/agent`, Responses-style contract). The
  // model ids below stay valid on the Agent API, but this library's SonarService/asOpenAI adapter
  // targets the chat-completions contract.
  // 128k context length
  val sonar_deep_research = "sonar-deep-research"
  // 128k context length
  val sonar_reasoning_pro = "sonar-reasoning-pro"
  // 128k context length
  @deprecated(
    "Removed by Perplexity - see https://docs.perplexity.ai/getting-started/models",
    "1.4.0"
  )
  val sonar_reasoning = "sonar-reasoning"
  // 200k context length
  val sonar_pro = "sonar-pro"
  // 128k context length
  val sonar = "sonar"
  // 128k context length
  @deprecated(
    "Removed by Perplexity - see https://docs.perplexity.ai/getting-started/models",
    "1.4.0"
  )
  val r1_1776 = "r1-1776"
  // These models will be deprecated and will no longer be available to use after 2/22/2025
  // 127k context window
  @deprecated(
    "Removed by Perplexity - see https://docs.perplexity.ai/getting-started/models",
    "1.4.0"
  )
  val llama_3_1_sonar_small_128k_online = "llama-3.1-sonar-small-128k-online"
  @deprecated(
    "Removed by Perplexity - see https://docs.perplexity.ai/getting-started/models",
    "1.4.0"
  )
  val llama_3_1_sonar_large_128k_online = "llama-3.1-sonar-large-128k-online"
  @deprecated(
    "Removed by Perplexity - see https://docs.perplexity.ai/getting-started/models",
    "1.4.0"
  )
  val llama_3_1_sonar_huge_128k_online = "llama-3.1-sonar-huge-128k-online"

  // Novita
  // Novita - 2026 additions (listed 2026-09-10)
  // the only spelling Novita accepts - the `deepseek/` prefix is mandatory and `v4p1` is
  // rejected there (Fireworks is the mirror image: see `deepseek_v4p1_flash`)
  val novita_deepseek_v4_1_flash = "deepseek/deepseek-v4.1-flash"
  // DeepSeek-V4.1-Flash-1017 on OpenRouter (2026-10-17; 1M context, $0.15 / 1M input tokens):
  // live the same day every reasoning_effort (`none` turns reasoning off), strict json_schema
  // (enforced), tools, images, stop / logit_bias / verbosity
  val openrouter_deepseek_v4_1_flash_1017 = "deepseek/deepseek-v4.1-flash-1017"
  val novita_deepseek_v4_flash = "deepseek/deepseek-v4-flash"
  val novita_deepseek_v4_flash_vision_exp = "deepseek/deepseek-v4-flash-vision-exp"
  val novita_deepseek_v4_pro = "deepseek/deepseek-v4-pro"
  val novita_deepseek_v3_2 = "deepseek/deepseek-v3.2"
  val novita_qwen3_8_max = "qwen/qwen3.8-max"
  val novita_qwen3_8_flash = "qwen/qwen3.8-flash"
  val novita_qwen3_8_2_4t_a95b = "qwen/qwen3.8-2.4t-a95b"
  val novita_qwen3_6_plus = "qwen/qwen3.6-plus"
  val novita_kimi_k3 = "moonshotai/kimi-k3"
  val novita_kimi_k2_7_code = "moonshotai/kimi-k2.7-code"
  val novita_kimi_k2_6 = "moonshotai/kimi-k2.6"
  val novita_kimi_k2_5 = "moonshotai/kimi-k2.5"
  val novita_glm_5_3 = "zai-org/glm-5.3"
  val novita_glm_5_3_flash = "zai-org/glm-5.3-flash"
  val novita_glm_5_2 = "zai-org/glm-5.2"
  val novita_glm_5 = "zai-org/glm-5"
  val novita_minimax_m3 = "minimax/minimax-m3"
  val novita_minimax_m2_7 = "minimax/minimax-m2.7"
  val novita_minimax_m2_5 = "minimax/minimax-m2.5"
  val novita_gemma_4_31b_it = "google/gemma-4-31b-it"
  val novita_deepseek_v3_1 = "deepseek/deepseek-v3.1"
  val novita_deepseek_r1 = "deepseek/deepseek-r1"
  val novita_deepseek_v3 = "deepseek/deepseek_v3"
  val novita_llama_3_3_70b_instruct = "meta-llama/llama-3.3-70b-instruct"
  val novita_deepseek_r1_distill_llama_70b = "deepseek/deepseek-r1-distill-llama-70b"
  val novita_llama_3_1_8b_instruct = "meta-llama/llama-3.1-8b-instruct"
  val novita_llama_3_1_70b_instruct = "meta-llama/llama-3.1-70b-instruct"
  val novita_mistral_nemo = "mistralai/mistral-nemo"
  val novita_deepseek_r1_distill_qwen_14b = "deepseek/deepseek-r1-distill-qwen-14b"
  val novita_deepseek_r1_distill_qwen_32b = "deepseek/deepseek-r1-distill-qwen-32b"
  val novita_l3_8b_stheno_v3_2 = "Sao10K/L3-8B-Stheno-v3.2"
  val novita_mythomax_l2_13b = "gryphe/mythomax-l2-13b"
  val novita_deepseek_r1_distill_llama_8b = "deepseek/deepseek-r1-distill-llama-8b"
  val novita_qwen_2_5_72b_instruct = "qwen/qwen-2.5-72b-instruct"
  val novita_llama_3_8b_instruct = "meta-llama/llama-3-8b-instruct"
  val novita_wizardlm_2_8x22b = "microsoft/wizardlm-2-8x22b"
  val novita_gemma_2_9b_it = "google/gemma-2-9b-it"
  val novita_mistral_7b_instruct = "mistralai/mistral-7b-instruct"
  val novita_llama_3_70b_instruct = "meta-llama/llama-3-70b-instruct"
  val novita_openchat_7b = "openchat/openchat-7b"
  val novita_hermes_2_pro_llama_3_8b = "nousresearch/hermes-2-pro-llama-3-8b"
  val novita_l3_70b_euryale_v2_1 = "sao10k/l3-70b-euryale-v2.1"
  val novita_dolphin_mixtral_8x22b = "cognitivecomputations/dolphin-mixtral-8x22b"
  val novita_airoboros_l2_70b = "jondurbin/airoboros-l2-70b"
  val novita_nous_hermes_llama2_13b = "nousresearch/nous-hermes-llama2-13b"
  val novita_openhermes_2_5_mistral_7b = "teknium/openhermes-2.5-mistral-7b"
  val novita_midnight_rose_70b = "sophosympatheia/midnight-rose-70b"
  val novita_l3_8b_lunaris = "sao10k/l3-8b-lunaris"
  val novita_qwen_2_vl_72b_instruct = "qwen/qwen-2-vl-72b-instruct"
  val novita_llama_3_2_1b_instruct = "meta-llama/llama-3.2-1b-instruct"
  val novita_llama_3_2_11b_vision_instruct = "meta-llama/llama-3.2-11b-vision-instruct"
  val novita_llama_3_2_3b_instruct = "meta-llama/llama-3.2-3b-instruct"
  val novita_llama_3_1_8b_instruct_bf16 = "meta-llama/llama-3.1-8b-instruct-bf16"
  val novita_l31_70b_euryale_v2_2 = "sao10k/l31-70b-euryale-v2.2"
  val novita_qwen_2_7b_instruct = "qwen/qwen-2-7b-instruct"

  // TypeSafe AI (typesafe.ai) - System One decision models, `POST /v1/systemone` via the
  // typesafe-client module (not chat). Facts as of 2026-09-17 (docs.typesafe.ai/models +
  // live probes): input $0.042 / 1M tokens ($42 / 1B), output tokens FREE (unmetered);
  // input limits 33,024 tokens per question and ~65.8k per request (state + every question) by
  // Jev's own count (live 2026-10-14; the docs say 32k / 64k) - one more is a 400
  // max_tokens_exceeded (-> OpenAIScalaTokenCountExceededException); 262,400 for both with the
  // long-context opt-in (typesafe-client's `DecisionProviderSettings.typeSafeLongContext`);
  // rate limits 250k tokens/s and 1,200 requests/min, adjusting dynamically; ~70-500 ms per
  // call; a choice takes at most 255 options. The response names the build an alias resolved
  // to. Both builds read images since 2026-10-14 (experimental; typesafe-client sends them as
  // TypeSafe's assets).
  // rolling alias: "the most recent stable, official release" (jev-1.13.0; it moves to
  // jev-1.14.0 about a week after 2026-10-14)
  val jev_latest = "jev-latest"
  // rolling alias for the most recent release, official or not - jev-1.14.0 since 2026-10-14
  val jev_preview = "jev-preview"
  // pin a build to keep answers stable across alias moves (builds are accepted by name but not
  // listed by /v1/models; jev-1.12 is gone, `jev-1.14` without the patch is a 400)
  val jev_1_13_0 = "jev-1.13.0"
  // Jev 1.14 (2026-10-14): "small, subtle improvements to everything", most in multilingual
  // support; the only build with box questions (where something is in an image)
  val jev_1_14_0 = "jev-1.14.0"

  // Liquid AI's decision model d1 (launched 2026-09-30) - served on the SAME System One API
  // (`https://api.liquid.ai/decisions/v1/systemone`, `LIQUID_API_KEY`), so the typesafe-client
  // speaks it: `TypeSafeServiceFactory.liquid` / `liquidAsOpenAI`. Its free tier `d1:free`,
  // listed alone at launch (2026-09-30), was removed on 2026-10-14 (a 404 "The model `d1:free`
  // does not exist.")
  @deprecated(
    "Liquid removed d1:free on 2026-10-14 (a 404) - use liquid_d1 or liquid_d1_ultra",
    "1.6.0"
  )
  val liquid_d1_free = "d1:free"
  // the paid d1 (listed since 2026-09-29), which also reads images: a top-level `images` array,
  // at most 8 and 10,000 32 x 32 patches in all, an image 1.5 tokens per patch for every
  // question; $0.02 / 1M input tokens by its `usage.cost` on 2026-10-15 (was $0.04 on
  // 2026-10-07); 65,536 tokens per question's prompt
  val liquid_d1 = "d1"
  // d1.1 (listed 2026-10-27), d1's successor and Liquid's hosted default: text and images like
  // d1, $0.02 / 1M input tokens, 65,536 tokens of context (OpenRouter's listing)
  val liquid_d1_1 = "d1.1"
  // d1-ultra (2026-10-15, "our most powerful decision model" on a larger open-weight base, 44
  // languages, 65 on Artificial Analysis' Decision Index): text and images like d1 (the
  // `images` array), $0.042 / 1M input tokens, every question billed as its own prompt (the
  // state and its images included), 32,768 tokens per question's prompt, 128 questions, 8
  // images (live 2026-10-15)
  val liquid_d1_ultra = "d1-ultra"
  // Open d1 (2026-10-07): the open-weight d1-3B (text + images) and d1-omni-600M (text +
  // images or audio, experimental) on a local llama.cpp server - router-mode ids as
  // `llama-server -hf` caches them (a server of one model ignores the name). Mainline
  // llama.cpp could not load either yet ("unsupported decision model type: d1", b11476)
  val liquid_d1_3b_gguf = "LiquidAI/d1-3B-GGUF:Q8_0"
  val liquid_d1_omni_600m_gguf = "LiquidAI/d1-omni-600M-GGUF:Q8_0"

  // Perplexity's multimodal decision models, served by its Decisions API (`POST
  // https://api.perplexity.ai/v1/decisions`, the System One question / answer format plus
  // images in the state) - `TypeSafeServiceFactory.perplexity` / `perplexityAsOpenAI`. v1.1
  // (2026-10-06; open weights under Apache-2.0 on a Qwen3.8-27B backbone, Decision Index 61.56
  // against v1's 56.4 per its model card, a 250k context) - live 2026-10-08 the two ids answered
  // byte for byte alike on nine questions, so the API serves one model under both names
  val pplx_decider_v1_1_27b = "pplx-decider-v1.1-27b"
  val pplx_decider_v1_27b = "pplx-decider-v1-27b" // 2026-10-01
  // v1.2 (2026-10-16): the next generation in two sizes, open weights on Hugging Face - 27B at
  // $0.02 / 1M input tokens and the 4B Flash at $0.01, all questions of a request answered in one
  // pass (up to 5x faster, per Perplexity); both read images. Live 2026-10-16 v1.1's id answered
  // exactly like v1.2 (the same probabilities and usage). `pplx-decider-latest` / `-flash-latest`
  // are the rolling aliases
  val pplx_decider_v1_2 = "pplx-decider-v1.2"
  val pplx_decider_flash_v1_2 = "pplx-decider-flash-v1.2"
  val pplx_decider_latest = "pplx-decider-latest"
  val pplx_decider_flash_latest = "pplx-decider-flash-latest"
  // v1.3 (2026-11-12): the next 27B / Flash pair, the same API contract; 262,144 tokens of
  // context, text + images. Live 2026-11-16 both answered (and `pplx-decider-latest`)
  val pplx_decider_v1_3 = "pplx-decider-v1.3"
  val pplx_decider_flash_v1_3 = "pplx-decider-flash-v1.3"
  // Google's decision model (2026-11-11), the one model of the Gemini Decisions API (`POST
  // https://generativelanguage.googleapis.com/v1beta/decisions` - its own wire format, mapped by
  // typesafe-client's `DecisionProviderSettings.gemini`): noul / choice / score questions over
  // text, images, audio, video and PDFs, up to 1,000 questions and 262,144 tokens per request,
  // $0.10 / 1M input tokens, output free. Live 2026-11-16 (~0.3-0.5 s)
  val gemini_decision_1 = "gemini-decision-1"
  // Microsoft's decision model on Microsoft Foundry (public preview 2026-10-09; built on Qwen3.5-9B;
  // TypeSafe's protocol at `<your Foundry endpoint>/providers/microsoft/v1/systemone`, $0.042 / 1M
  // input tokens; live-verified 2026-10-09) - `TypeSafeServiceFactory.microsoftFoundry`. The name as
  // the Foundry catalog and a deployment's `model` spell it; a request names your DEPLOYMENT of it
  // (`decision-1` by default), and the response reports the model lower-cased
  val microsoft_decision_1 = "Microsoft-Decision-1"

  // decision models on OpenRouter - TypeSafe's protocol at `POST
  // https://openrouter.ai/api/v1/systemone` (typesafe-client's
  // `DecisionProviderSettings.openRouter`), listed only by `GET
  // /api/v1/models?output_modalities=decisions` (live 2026-10-02; the Span-01 ones judge with
  // noul questions only, over a text state or a conversation trace)
  val openrouter_jev_latest = "~typesafe/jev-latest"
  val openrouter_jev_1_13 = "typesafe/jev-1.13"
  val openrouter_liquid_d1 = "liquid/d1"
  // listed 2026-10-07, not live-verified (no key)
  val openrouter_pplx_decider_v1_1_27b = "perplexity/pplx-decider-v1.1-27b"
  val openrouter_pplx_decider_v1_27b = "perplexity/pplx-decider-v1-27b"
  // live 2026-10-09 through OpenRouter (the same questions as to Jev; see OpenRouterDecisionsSmokeTest)
  val openrouter_gpt_6_luna_decisions =
    "openai/gpt-6-luna-decisions" // OpenAI's Decisions API model
  val openrouter_clef = "cloudflare/clef" // Cloudflare's decision model
  val openrouter_clef_flash = "cloudflare/clef-flash"
  // Clef Omni (listed 2026-10-09): the mixture-of-experts member of the family, a Qwen3-Omni-30B-A3B
  // fine-tune (3B active), text + image, $0.15 / 1M input tokens - the fastest decision model on
  // OpenRouter that day (~0.2-0.3 s at 1-40 questions, DecisionModelsLatencyBenchmark)
  val openrouter_clef_omni = "cloudflare/clef-omni"
  // listed 2026-10-09, live 2026-10-10 through OpenRouter: Microsoft-Decision-1 without a Foundry
  // deployment ($0.042 / 1M input tokens, 32k context) and NACE AI's small Drex 1.5 (128k context,
  // $0.04 / 1M) - both text only
  val openrouter_microsoft_decision_1 = "microsoft/microsoft-decision-1"
  val openrouter_drex_v1_5 = "nace-ai/drex-v1.5"
  // listed 2026-10-12, live 2026-10-13 through OpenRouter: NACE AI's Drex 2.0 (128k context, $0.06
  // / 1M, text only) and the rolling alias of Perplexity's latest decider (262k context, $0.02 / 1M;
  // listed as `~perplexity/pplx-decider-27b-latest` until OpenRouter relisted it on 2026-10-14)
  val openrouter_drex_v2_0 = "nace-ai/drex-v2.0"
  val openrouter_pplx_decider_latest = "~perplexity/pplx-decider-latest"
  // listed and live 2026-10-16 through OpenRouter: Perplexity's v1.2 deciders (dated
  // `...-20261016` in the response) and the 4B Flash's rolling alias
  val openrouter_pplx_decider_v1_2 = "perplexity/pplx-decider-v1.2"
  val openrouter_pplx_decider_flash_v1_2 = "perplexity/pplx-decider-flash-v1.2"
  val openrouter_pplx_decider_flash_latest = "~perplexity/pplx-decider-flash-latest"
  // ScaleDown's Classify-1 (2026-10-13; 1M context, $0.04 / 1M through OpenRouter, billed per
  // question): text only - plus one document - so typesafe-client sends it ScaleDown's protocol
  // (`DecisionProtocol.ScaleDown`, the `scaledown/` prefix in `openRouter.modelProtocols`)
  val openrouter_scaledown_classify_1 = "scaledown/classify-1"
  // listed 2026-10-15 / 16, live 2026-10-16 through OpenRouter: TypeSafe's Jev 1.14 (OpenRouter's
  // `~typesafe/jev-latest` already resolves to it, while TypeSafe's own `jev-latest` stays 1.13
  // until ~2026-10-21; its images and boxes not checked there - OpenRouter dropped `assets` and
  // refused `box` on 2026-10-14), Liquid's d1-ultra and Respan's Span-02 (unlike Span-01 it takes
  // choice and score questions and object states)
  val openrouter_jev_1_14 = "typesafe/jev-1.14"
  val openrouter_liquid_d1_ultra = "liquid/d1-ultra"
  val openrouter_span_02 = "respan/span-02"
  // listed 2026-10-21 / 27: Liquid's d1.1 and the rolling aliases of its d1 / d1-ultra families
  // (`~liquid/d1-latest` = d1.1), Baseten's Elephant-1 (9B, Qwen3.5-9B base, $0.035 / 1M) and
  // Mammoth-1 (27B, Qwen3.5-27B base, $0.10 / 1M; both text only, 16,384 tokens of context) and
  // NACE AI's Drex Max (Drex 2.0's successor, text + up to 4 images, 262k context, $0.06 / 1M)
  val openrouter_liquid_d1_1 = "liquid/d1.1"
  val openrouter_liquid_d1_latest = "~liquid/d1-latest"
  val openrouter_liquid_d1_ultra_latest = "~liquid/d1-ultra-latest"
  val openrouter_baseten_elephant_1 = "baseten/elephant-1"
  val openrouter_baseten_mammoth_1 = "baseten/mammoth-1"
  val openrouter_drex_max = "nace-ai/drex-max"
  // listed 2026-10-29 .. 11-10 (not called - the test account has no OpenRouter credits, except
  // Parallel's free tier): Baseten's Joey 1 (2B, Qwen3.5-2B base, $0.01 / 1M, 16k context, text
  // + image), Morph's Reflex (text + image, 64k, $0.042 / 1M, the state prefix-cached across
  // requests), NACE AI's Drex Max Finance (Drex Max tuned on invoices / receipts / statements,
  // text + image, 262k, $0.06 / 1M) and Parallel's Decisions Fast (web-grounded: it researches
  // the live web before answering; text, 32k). Live 2026-11-11 Decisions Fast answered a noul
  // WITHOUT criteria (0.95, 0.7 s) but refused one with `{yes, no}` criteria ("missing or null
  // instructions or criteria") and a choice whose criteria are not a record - so questions the
  // client plans from a schema (which carry criteria) fail there until its format is mapped.
  // Cloudflare's Clairic (listed 2026-11-03) is an extraction model with typed fields - no System
  // One endpoint on OpenRouter (404), not listed here.
  val openrouter_baseten_joey_1 = "baseten/joey-1"
  val openrouter_morph_reflex = "morph/reflex"
  val openrouter_drex_max_finance = "nace-ai/drex-max-finance"
  val openrouter_parallel_decisions_fast_free = "parallel/decisions-fast:free"
  // listed 2026-11-06 .. 11-13: Google's Gemini Decision 1 (text, images, audio, video, files;
  // $0.10 / 1M), HeyGen's Decision 1 (text + image, 131k, $0.14 / 1M) and its Turbo (262k, $0.09 /
  // 1M), Parallel's paid Decisions Fast (the criteria form refused as by its free tier, above) -
  // not called (no OpenRouter credits) - and Perplexity's v1.3 deciders, free (live 2026-11-16:
  // both answered, as `...-v1.3-20261112`)
  val openrouter_gemini_decision_1 = "google/gemini-decision-1"
  val openrouter_heygen_decision_1 = "heygen/heygen-decision-1"
  val openrouter_heygen_decision_1_turbo = "heygen/heygen-decision-1-turbo"
  val openrouter_parallel_decisions_fast = "parallel/decisions-fast"
  val openrouter_pplx_decider_v1_3_free = "perplexity/pplx-decider-v1.3:free"
  val openrouter_pplx_decider_flash_v1_3_free = "perplexity/pplx-decider-flash-v1.3:free"

  // decision models on Vercel AI Gateway - TypeSafe's protocol at `POST
  // https://ai-gateway.vercel.sh/typesafe/v1/systemone` (typesafe-client's
  // `DecisionProviderSettings.vercel`), listed by `GET /typesafe/v1/models`; live 2026-10-10: a
  // free-tier team gets Laya only (5 requests per minute), the others need paid credits
  val vercel_jev = "typesafe-ai/jev" // the bare `jev` works too
  val vercel_liquid_d1 = "liquid/d1" // text + images
  val vercel_microsoft_decision_1 = "microsoft/microsoft-decision-1"
  val vercel_gpt_6_luna_decisions = "openai/gpt-6-luna-decisions"
  val vercel_laya = "convaiinnovations/laya" // Convai Innovations' Laya, 8k context
  val vercel_laya_free = "convaiinnovations/laya-free"
  // ScaleDown's Classify-1 (2026-10-13), open to a free-tier team; text only, as on OpenRouter
  val vercel_scaledown_classify_1 = "scaledown/scaledown-classify-1"
  // listed by 2026-10-29 and answered on a free-tier team that day: Baseten's Elephant-1 /
  // Mammoth-1 (2026-10-21, text only), Liquid's d1-ultra and Perplexity's v1.2 deciders (Jev, d1,
  // Microsoft-Decision-1 and Luna still need paid credits there)
  val vercel_baseten_elephant_1 = "baseten/elephant-1"
  val vercel_baseten_mammoth_1 = "baseten/mammoth-1"
  val vercel_liquid_d1_ultra = "liquid/d1-ultra"
  val vercel_pplx_decider_v1_2 = "perplexity/pplx-decider-v1.2"
  val vercel_pplx_decider_flash_v1_2 = "perplexity/pplx-decider-flash-v1.2"
  // listed 2026-11-09 .. 11-13; live 2026-11-16 on a free-tier team: Perplexity's v1.3 deciders
  // and NACE AI's Drex Max v1.1 answered, Gemini Decision 1 needs paid credits (403), Parallel's
  // Decisions Fast refused the client's criteria form (422 "Request validation error.", as on
  // OpenRouter)
  val vercel_pplx_decider_v1_3 = "perplexity/pplx-decider-v1.3"
  val vercel_pplx_decider_flash_v1_3 = "perplexity/pplx-decider-flash-v1.3"
  val vercel_gemini_decision_1 = "google/gemini-decision-1"
  val vercel_drex_max_v1_1 = "nace-ai/drex-max-v1.1"
  val vercel_parallel_decisions_fast = "parallel/parallel-decisions-fast"

  // SubQ Snap (Subquadratic, public preview since 2026-10-12) - a long-context decision model
  // on TypeSafe's protocol at `POST https://api.subq.ai/v1/systemone` (typesafe-client's
  // `DecisionProviderSettings.subq`): text + up to 4 images, at most 295,957 input tokens (its
  // own count, live 2026-10-12), $0.05 / 1M
  val subq_snap_preview = "subq-snap-preview"
  // SubQ Snap 1.1 (listed by 2026-10-29, public preview) - SubQ's default decision model
  val subq_snap_1_1 = "subq-snap-1.1"
  // SubQ Snap 1.2 (listed 2026-11-16) and the rolling `subq-snap-latest` (= 1.2 that day - the
  // same answers, live)
  val subq_snap_1_2 = "subq-snap-1.2"
  val subq_snap_latest = "subq-snap-latest"

  // Sarvam Prism (announced 2026-11-03): Sarvam's System-1 decision model on Sarvam 105B,
  // English, 10 Indian languages and Hinglish, TypeSafe's protocol at
  // `POST https://api.sarvam.ai/v2/systemone` (typesafe-client's `DecisionProviderSettings.sarvam`)
  val sarvam_prism = "sarvam-prism"

  // Bespoke Labs' Nimble decision models (launched ~2026-10-18): TypeSafe's protocol at
  // `POST https://api.bespokelabs.ai/v1/systemone` (typesafe-client's
  // `DecisionProviderSettings.bespoke`); `nimble-latest` moves to newer models, today it is
  // `nimble-v4-max` (27B)
  val bespoke_nimble_latest = "nimble-latest"
  val bespoke_nimble_v4_max = "nimble-v4-max"

  // ScaleDown's Classify (2026-10-13), a Constrained Decoding Model: TypeSafe's protocol in text
  // only at `POST https://api.scaledown.xyz/v1/scaledown` (typesafe-client's
  // `DecisionProviderSettings.scaleDown`, key in `x-api-key`); text + one document (an image or a
  // PDF), 1M context, $0.05 / 1M input tokens billed once per question. `classify` is always the
  // latest version, `classify-1` pinned (the same model on its launch day)
  val scaledown_classify_1 = "classify-1"
  val scaledown_classify = "classify"
  val openrouter_solar_decide_flash = "upstage/solar-decide-flash"
  val openrouter_mercury_decide =
    "inception/mercury-decide" // the paid tier of the :free one below
  val openrouter_solar_decide = "upstage/solar-decide"
  val openrouter_mercury_decide_free = "inception/mercury-decide:free"
  val openrouter_tev1_4b_experimental = "togethercomputer/tev1-4b-experimental"
  val openrouter_kev_4b = "jaredpalmer/kev-4b"
  val openrouter_span_01 = "respan/span-01"
  val openrouter_span_01_lite = "respan/span-01-lite"
  val openrouter_span_01_lite_free = "respan/span-01-lite:free"
}
