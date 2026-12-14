package dev.eightsix.opencode.core.ui

/** Rune provider marks, converted from the upstream SVG paths. */
internal fun providerMark(id: String): Int? {
    val bare = id.lowercase().removePrefix("console-")
    return sequenceOf(id.lowercase(), bare, bare.replace("-", ""), bare.substringBefore('-'))
        .filter { it != "synthetic" }
        .firstNotNullOfOrNull(::namedProviderMark)
}

private fun namedProviderMark(id: String): Int? =
    when (id) {
        "302ai" -> R.drawable.provider_302ai
        "abacus" -> R.drawable.provider_abacus
        "aihubmix" -> R.drawable.provider_aihubmix
        "alibaba" -> R.drawable.provider_alibaba
        "alibaba-cn" -> R.drawable.provider_alibaba_cn
        "amazon-bedrock" -> R.drawable.provider_amazon_bedrock
        "anthropic" -> R.drawable.provider_anthropic
        "azure" -> R.drawable.provider_azure
        "azure-cognitive-services" -> R.drawable.provider_azure_cognitive_services
        "bailing" -> R.drawable.provider_bailing
        "baseten" -> R.drawable.provider_baseten
        "berget" -> R.drawable.provider_berget
        "cerebras" -> R.drawable.provider_cerebras
        "chutes" -> R.drawable.provider_chutes
        "claude-agent" -> R.drawable.provider_claude_agent
        "cloudferro-sherlock" -> R.drawable.provider_cloudferro_sherlock
        "cloudflare-ai-gateway" -> R.drawable.provider_cloudflare_ai_gateway
        "cloudflare-workers-ai" -> R.drawable.provider_cloudflare_workers_ai
        "cohere" -> R.drawable.provider_cohere
        "cortecs" -> R.drawable.provider_cortecs
        "deepinfra" -> R.drawable.provider_deepinfra
        "deepseek" -> R.drawable.provider_deepseek
        "digitalocean" -> R.drawable.provider_digitalocean
        "evroc" -> R.drawable.provider_evroc
        "fastrouter" -> R.drawable.provider_fastrouter
        "fireworks-ai" -> R.drawable.provider_fireworks_ai
        "firmware" -> R.drawable.provider_firmware
        "friendli" -> R.drawable.provider_friendli
        "github-copilot" -> R.drawable.provider_github_copilot
        "github-models" -> R.drawable.provider_github_models
        "gitlab" -> R.drawable.provider_gitlab
        "google" -> R.drawable.provider_google
        "google-vertex" -> R.drawable.provider_google_vertex
        "google-vertex-anthropic" -> R.drawable.provider_google_vertex_anthropic
        "groq" -> R.drawable.provider_groq
        "helicone" -> R.drawable.provider_helicone
        "huggingface" -> R.drawable.provider_huggingface
        "iflowcn" -> R.drawable.provider_iflowcn
        "inception" -> R.drawable.provider_inception
        "inference" -> R.drawable.provider_inference
        "io-net" -> R.drawable.provider_io_net
        "jiekou" -> R.drawable.provider_jiekou
        "kilo" -> R.drawable.provider_kilo
        "kimi-for-coding" -> R.drawable.provider_kimi_for_coding
        "kuae-cloud-coding-plan" -> R.drawable.provider_kuae_cloud_coding_plan
        "llama" -> R.drawable.provider_llama
        "lmstudio" -> R.drawable.provider_lmstudio
        "lucidquery" -> R.drawable.provider_lucidquery
        "meganova" -> R.drawable.provider_meganova
        "meituan" -> R.drawable.provider_meituan
        "meta" -> R.drawable.provider_meta
        "minimax" -> R.drawable.provider_minimax
        "minimax-cn" -> R.drawable.provider_minimax_cn
        "minimax-cn-coding-plan" -> R.drawable.provider_minimax_cn_coding_plan
        "minimax-coding-plan" -> R.drawable.provider_minimax_coding_plan
        "mistral" -> R.drawable.provider_mistral
        "moark" -> R.drawable.provider_moark
        "modelscope" -> R.drawable.provider_modelscope
        "moonshotai" -> R.drawable.provider_moonshotai
        "moonshotai-cn" -> R.drawable.provider_moonshotai_cn
        "morph" -> R.drawable.provider_morph
        "nano-gpt" -> R.drawable.provider_nano_gpt
        "nebius" -> R.drawable.provider_nebius
        "nova" -> R.drawable.provider_nova
        "novita-ai" -> R.drawable.provider_novita_ai
        "nvidia" -> R.drawable.provider_nvidia
        "ollama-cloud" -> R.drawable.provider_ollama_cloud
        "openai" -> R.drawable.provider_openai
        "opencode" -> R.drawable.provider_opencode
        "opencode-go" -> R.drawable.provider_opencode_go
        "openrouter" -> R.drawable.provider_openrouter
        "ovhcloud" -> R.drawable.provider_ovhcloud
        "perplexity" -> R.drawable.provider_perplexity
        "poe" -> R.drawable.provider_poe
        "privatemode-ai" -> R.drawable.provider_privatemode_ai
        "qihang-ai" -> R.drawable.provider_qihang_ai
        "qiniu-ai" -> R.drawable.provider_qiniu_ai
        "reflection" -> R.drawable.provider_reflection
        "requesty" -> R.drawable.provider_requesty
        "sap-ai-core" -> R.drawable.provider_sap_ai_core
        "scaleway" -> R.drawable.provider_scaleway
        "siliconflow" -> R.drawable.provider_siliconflow
        "siliconflow-cn" -> R.drawable.provider_siliconflow_cn
        "stackit" -> R.drawable.provider_stackit
        "stepfun" -> R.drawable.provider_stepfun
        "submodel" -> R.drawable.provider_submodel
        "synthetic" -> R.drawable.provider_synthetic
        "tencent" -> R.drawable.provider_tencent
        "thinkingmachines" -> R.drawable.provider_thinkingmachines
        "togetherai" -> R.drawable.provider_togetherai
        "upstage" -> R.drawable.provider_upstage
        "v0" -> R.drawable.provider_v0
        "venice" -> R.drawable.provider_venice
        "vercel" -> R.drawable.provider_vercel
        "vivgrid" -> R.drawable.provider_vivgrid
        "vultr" -> R.drawable.provider_vultr
        "wandb" -> R.drawable.provider_wandb
        "xai" -> R.drawable.provider_xai
        "xiaomi" -> R.drawable.provider_xiaomi
        "zai" -> R.drawable.provider_zai
        "zai-coding-plan" -> R.drawable.provider_zai_coding_plan
        "zenmux" -> R.drawable.provider_zenmux
        "zhipuai" -> R.drawable.provider_zhipuai
        "zhipuai-coding-plan" -> R.drawable.provider_zhipuai_coding_plan
        else -> null
    }
