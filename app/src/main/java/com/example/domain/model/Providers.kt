package com.example.domain.model

enum class ProviderApi {
    OPENAI,
    ANTHROPIC,
}

enum class ModelProviderId(val wireId: String) {
    FREEBUFF("freebuff"),
    OPENAI("openai"),
    ANTHROPIC("anthropic"),
    GOOGLE("google"),
    OPENROUTER("openrouter"),
    CUSTOM("custom");

    companion object {
        fun fromWire(value: String): ModelProviderId =
            entries.firstOrNull { it.wireId == value } ?: CUSTOM
    }
}

data class ModelProviderOption(
    val id: ModelProviderId,
    val label: String,
    val baseUrl: String,
    val defaultModel: String,
    val api: ProviderApi,
    val keyUrl: String,
    val note: String? = null,
    val requiresEndpoint: Boolean = false,
)

val MODEL_PROVIDERS: List<ModelProviderOption> = listOf(
    ModelProviderOption(
        id = ModelProviderId.FREEBUFF,
        label = "Freebuff",
        baseUrl = "https://freebuff.com/api/v1/paid",
        defaultModel = "gpt-4o-mini",
        api = ProviderApi.OPENAI,
        keyUrl = "https://freebuff.com/account/api",
        note = "Your own Freebuff API key, from Account -> Developer API.",
    ),
    ModelProviderOption(
        id = ModelProviderId.OPENAI,
        label = "ChatGPT (OpenAI)",
        baseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        api = ProviderApi.OPENAI,
        keyUrl = "https://platform.openai.com/api-keys",
        note = "A ChatGPT Plus or Pro plan is not API access; create a platform API key.",
    ),
    ModelProviderOption(
        id = ModelProviderId.ANTHROPIC,
        label = "Claude (Anthropic)",
        baseUrl = "https://api.anthropic.com/v1",
        defaultModel = "claude-sonnet-4-5",
        api = ProviderApi.ANTHROPIC,
        keyUrl = "https://console.anthropic.com/settings/keys",
        note = "Claude Pro and Max cannot be used by other apps, so this is a Claude Console API key.",
    ),
    ModelProviderOption(
        id = ModelProviderId.GOOGLE,
        label = "Gemini (Google)",
        baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
        defaultModel = "gemini-2.5-flash",
        api = ProviderApi.OPENAI,
        keyUrl = "https://aistudio.google.com/app/apikey",
        note = "A Gemini API key from Google AI Studio, used through Gemini's OpenAI-compatible endpoint.",
    ),
    ModelProviderOption(
        id = ModelProviderId.OPENROUTER,
        label = "OpenRouter",
        baseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "openai/gpt-4o-mini",
        api = ProviderApi.OPENAI,
        keyUrl = "https://openrouter.ai/keys",
        note = "One key for many models; the model name below picks which.",
    ),
    ModelProviderOption(
        id = ModelProviderId.CUSTOM,
        label = "Custom (any OpenAI-compatible API)",
        baseUrl = "",
        defaultModel = "",
        api = ProviderApi.OPENAI,
        keyUrl = "",
        requiresEndpoint = true,
    ),
)

fun findModelProvider(id: ModelProviderId): ModelProviderOption =
    MODEL_PROVIDERS.first { it.id == id }

fun findModelProviderByWire(wireId: String): ModelProviderOption? =
    MODEL_PROVIDERS.firstOrNull { it.id.wireId == wireId }
