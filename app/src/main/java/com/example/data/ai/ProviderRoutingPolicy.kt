package com.example.data.ai

import com.example.model.ProviderConfig
import com.example.model.ProviderType

/**
 * Keeps provider selection and candidate ordering deterministic and provider-scoped.
 * API-key ordering is credential-scoped; model fallback candidates are supplied separately
 * from the provider's model catalogue.
 */
internal object ProviderRoutingPolicy {
    fun activeProfiles(
        providers: List<ProviderConfig>,
        selectedProvider: ProviderType
    ): List<ProviderConfig> = providers
        .asSequence()
        .filter {
            it.provider == selectedProvider &&
                it.enabled &&
                it.apiKey.isNotBlank()
        }
        .sortedWith(
            compareBy<ProviderConfig> { it.lastUsedAtEpochMs }
                .thenBy { it.priority }
                .thenBy { it.createdAt }
        )
        .toList()

    fun exactModelCandidate(requestedModelId: String): List<String> {
        val exact = requestedModelId.trim()
        require(exact.isNotBlank()) { "An explicit catalogue model ID is required." }
        return listOf(exact)
    }

    fun orderedProfiles(
        providers: List<ProviderConfig>,
        selectedProvider: ProviderType,
        preferredProfileId: String
    ): List<ProviderConfig> = activeProfiles(providers, selectedProvider)
        .sortedWith(
            compareBy<ProviderConfig> { if (it.id == preferredProfileId) 0 else 1 }
                .thenBy { it.priority }
                .thenBy { it.lastUsedAtEpochMs }
                .thenBy { it.createdAt }
        )

    fun modelCandidates(profile: ProviderConfig): List<String> {
        val primary = profile.model.trim()
        if (primary.isBlank()) return emptyList()
        if (profile.strictModel) return listOf(primary)
        return (listOf(primary) + profile.fallbackModels.map { it.trim() })
            .filter { it.isNotBlank() }
            .distinct()
    }

    /** The selected model and provider-catalogue fallbacks are independent of API-key records. */
    fun modelCandidates(
        profile: ProviderConfig,
        preferredModelId: String,
        providerFallbackIds: List<String>
    ): List<String> {
        val preferred = preferredModelId.trim()
        require(preferred.isNotBlank()) { "An explicit catalogue model ID is required." }
        if (profile.strictModel) return listOf(preferred)
        return (listOf(preferred) + providerFallbackIds)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }

    /** Backward-compatible adapter for legacy profile-specific model settings. */
    fun modelCandidates(profile: ProviderConfig, preferredModelId: String): List<String> {
        val preferred = preferredModelId.trim()
        require(preferred.isNotBlank()) { "An explicit catalogue model ID is required." }
        if (profile.strictModel) return listOf(preferred)
        return (listOf(preferred) + modelCandidates(profile))
            .filter { it.isNotBlank() }
            .distinct()
    }
}

/**
 * Requires HTTPS for remote OpenAI-compatible endpoints so API keys and lesson content
 * are never transmitted in cleartext over the network. Plain HTTP is allowed only for
 * explicit local loopback / emulator addresses (e.g. Ollama, LM Studio, MockWebServer).
 */
object OpenAiEndpointPolicy {
    const val VALIDATION_MESSAGE_AR =
        "أدخل رابطاً آمناً يبدأ بـ https:// (أو http:// للخوادم المحلية مثل localhost أو 127.0.0.1 فقط)."

    private val localHosts = setOf("localhost", "127.0.0.1", "10.0.2.2", "::1", "[::1]")

    fun isAllowed(rawBaseUrl: String): Boolean {
        val trimmed = rawBaseUrl.trim()
        if (trimmed.length < 10) return false
        val uri = runCatching { java.net.URI(trimmed) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host?.lowercase()?.takeIf { it.isNotBlank() } ?: return false
        if (!uri.userInfo.isNullOrBlank()) return false
        return when (scheme) {
            "https" -> true
            "http" -> host in localHosts
            else -> false
        }
    }

    fun isLocalHttpEndpoint(rawBaseUrl: String): Boolean {
        val uri = runCatching { java.net.URI(rawBaseUrl.trim()) }.getOrNull() ?: return false
        val host = uri.host?.lowercase().orEmpty()
        return uri.scheme.equals("http", ignoreCase = true) && host in localHosts
    }
}

