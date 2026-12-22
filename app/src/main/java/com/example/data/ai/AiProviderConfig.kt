package com.example.data.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class AiProviderType(
  val id: String,
  val displayName: String,
  val shortName: String,
  val requiresApiKey: Boolean,
  val defaultBaseUrl: String,
  val defaultModel: String,
  val presetModels: List<String>,
  val keyPlaceholder: String,
  val description: String,
) {
  FIREBASE_GEMINI(
    id = "firebase_gemini",
    displayName = "Google Gemini Live (Built-in)",
    shortName = "Gemini Live",
    requiresApiKey = false,
    defaultBaseUrl = "firebase://ai-logic",
    defaultModel = "gemini-4-hydrogen",
    presetModels = listOf("gemini-4-hydrogen", "gemini-3.5-flash-lite", "gemini-3.8-flash"),
    keyPlaceholder = "No API key needed (App Check attested)",
    description = "Zero-key built-in Google Gemini coding engine via Firebase AI Logic with automatic Flash-Lite failover.",
  ),
  GOOGLE_AI_BYOK(
    id = "google_ai_byok",
    displayName = "Google AI Studio (Gemini API Key)",
    shortName = "Google AI",
    requiresApiKey = true,
    defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
    defaultModel = "gemini-2.5-pro",
    presetModels = listOf("gemini-2.5-pro", "gemini-2.5-flash", "gemini-2.5-flash-lite"),
    keyPlaceholder = "AIzaSy...",
    description = "Use your own Google AI Studio API key directly against Google's OpenAI-compatible Gemini endpoint.",
  ),
  KILO_CODE(
    id = "kilo_code",
    displayName = "Kilo Code AI Gateway",
    shortName = "Kilo Code",
    requiresApiKey = true,
    defaultBaseUrl = "https://ai-gateway.kilo.ai/api/v1",
    defaultModel = "anthropic/claude-sonnet-4.5",
    presetModels =
      listOf(
        "anthropic/claude-sonnet-4.5",
        "anthropic/claude-3.7-sonnet",
        "openai/gpt-4o",
        "deepseek/deepseek-chat",
      ),
    keyPlaceholder = "kilo_... / Bearer API key",
    description = "Kilo Code AI Gateway (ai-gateway.kilo.ai) routing to top agentic coding models with unified billing.",
  ),
  OPENROUTER(
    id = "openrouter",
    displayName = "OpenRouter (300+ Coding Models)",
    shortName = "OpenRouter",
    requiresApiKey = true,
    defaultBaseUrl = "https://openrouter.ai/api/v1",
    defaultModel = "anthropic/claude-3.7-sonnet",
    presetModels =
      listOf(
        "anthropic/claude-3.7-sonnet",
        "deepseek/deepseek-chat",
        "qwen/qwen-2.5-coder-32b-instruct",
        "google/gemini-2.5-pro",
        "openai/gpt-4o-mini",
      ),
    keyPlaceholder = "sk-or-v1-...",
    description = "Unified gateway to Claude, Gemini, DeepSeek, Qwen Coder, Llama, and Mistral with one OpenRouter key.",
  ),
  ANTHROPIC(
    id = "anthropic",
    displayName = "Anthropic Claude API",
    shortName = "Claude",
    requiresApiKey = true,
    defaultBaseUrl = "https://api.anthropic.com/v1",
    defaultModel = "claude-3-7-sonnet-latest",
    presetModels =
      listOf(
        "claude-3-7-sonnet-latest",
        "claude-3-5-sonnet-latest",
        "claude-3-5-haiku-latest",
      ),
    keyPlaceholder = "sk-ant-api03-...",
    description = "Native Anthropic Messages API (/v1/messages) with real-time content_block_delta streaming.",
  ),
  OPENAI(
    id = "openai",
    displayName = "OpenAI API",
    shortName = "OpenAI",
    requiresApiKey = true,
    defaultBaseUrl = "https://api.openai.com/v1",
    defaultModel = "gpt-4o",
    presetModels = listOf("gpt-4o", "gpt-4o-mini", "o3-mini"),
    keyPlaceholder = "sk-proj-...",
    description = "Direct OpenAI Chat Completions & SSE streaming with your personal or organization OpenAI API key.",
  ),
  GITHUB_MODELS(
    id = "github_models",
    displayName = "GitHub Models (Copilot Marketplace)",
    shortName = "GitHub Models",
    requiresApiKey = false,
    defaultBaseUrl = "https://models.inference.ai.azure.com",
    defaultModel = "gpt-4o",
    presetModels = listOf("gpt-4o", "gpt-4o-mini", "Codestral-2501", "DeepSeek-R1"),
    keyPlaceholder = "ghp_... (or leave blank to use GitHub OAuth login)",
    description = "Run GPT-4o, Codestral, and DeepSeek via GitHub Models using a GitHub PAT (models:read) or your active GitHub sign-in.",
  ),
  DEEPSEEK(
    id = "deepseek",
    displayName = "DeepSeek Coder & Reasoner",
    shortName = "DeepSeek",
    requiresApiKey = true,
    defaultBaseUrl = "https://api.deepseek.com/v1",
    defaultModel = "deepseek-chat",
    presetModels = listOf("deepseek-chat", "deepseek-reasoner"),
    keyPlaceholder = "sk-...",
    description = "Direct DeepSeek V3 & R1 API for code completion and architectural refactoring.",
  ),
  MISTRAL_CODESTRAL(
    id = "mistral",
    displayName = "Mistral & Codestral API",
    shortName = "Codestral",
    requiresApiKey = true,
    defaultBaseUrl = "https://api.mistral.ai/v1",
    defaultModel = "codestral-latest",
    presetModels = listOf("codestral-latest", "mistral-large-latest", "ministral-8b-latest"),
    keyPlaceholder = "Mistral API key...",
    description = "High-speed fill-in-the-middle and multi-language code generation powered by Mistral Codestral.",
  ),
  GROQ(
    id = "groq",
    displayName = "Groq Ultra-Low Latency LPU",
    shortName = "Groq",
    requiresApiKey = true,
    defaultBaseUrl = "https://api.groq.com/openai/v1",
    defaultModel = "llama-3.3-70b-versatile",
    presetModels =
      listOf(
        "llama-3.3-70b-versatile",
        "qwen-2.5-coder-32b",
        "deepseek-r1-distill-llama-70b",
      ),
    keyPlaceholder = "gsk_...",
    description = "Sub-second inline ghost text completions powered by Groq LPU hardware.",
  ),
  XAI_GROK(
    id = "xai_grok",
    displayName = "xAI Grok API",
    shortName = "xAI Grok",
    requiresApiKey = true,
    defaultBaseUrl = "https://api.x.ai/v1",
    defaultModel = "grok-2-latest",
    presetModels = listOf("grok-2-latest", "grok-beta"),
    keyPlaceholder = "xai-...",
    description = "Connect xAI Grok models via their official OpenAI-compatible developer endpoint.",
  ),
  TOGETHER_AI(
    id = "together_ai",
    displayName = "Together AI",
    shortName = "Together AI",
    requiresApiKey = true,
    defaultBaseUrl = "https://api.together.xyz/v1",
    defaultModel = "Qwen/Qwen2.5-Coder-32B-Instruct",
    presetModels =
      listOf(
        "Qwen/Qwen2.5-Coder-32B-Instruct",
        "deepseek-ai/DeepSeek-V3",
        "meta-llama/Llama-3.3-70B-Instruct-Turbo",
      ),
    keyPlaceholder = "Together API key...",
    description = "Fast open-weights coding models (Qwen 2.5 Coder, DeepSeek V3, Llama 3.3) hosted on Together AI.",
  ),
  FIREWORKS_AI(
    id = "fireworks_ai",
    displayName = "Fireworks AI",
    shortName = "Fireworks",
    requiresApiKey = true,
    defaultBaseUrl = "https://api.fireworks.ai/inference/v1",
    defaultModel = "accounts/fireworks/models/qwen2p5-coder-32b-instruct",
    presetModels =
      listOf(
        "accounts/fireworks/models/qwen2p5-coder-32b-instruct",
        "accounts/fireworks/models/deepseek-v3",
      ),
    keyPlaceholder = "fw_...",
    description = "Low-latency Fireworks FireAttention inference for Qwen Coder and DeepSeek.",
  ),
  CUSTOM_OPENAI(
    id = "custom_openai",
    displayName = "Custom OpenAI-Compatible Endpoint",
    shortName = "Custom API",
    requiresApiKey = true,
    defaultBaseUrl = "https://api.perplexity.ai",
    defaultModel = "sonar-pro",
    presetModels = listOf("sonar-pro", "Qwen/Qwen2.5-Coder-32B-Instruct"),
    keyPlaceholder = "Bearer API Key...",
    description = "Enter any HTTPS OpenAI-compatible base URL (Perplexity, Cerebras, SambaNova, Azure, or remote vLLM/Ollama).",
  );

  companion object {
    fun fromId(id: String?): AiProviderType =
      entries.firstOrNull { it.id == id } ?: FIREBASE_GEMINI
  }
}

data class ProviderRuntimeConfig(
  val provider: AiProviderType = AiProviderType.FIREBASE_GEMINI,
  val modelId: String = AiProviderType.FIREBASE_GEMINI.defaultModel,
  val customBaseUrl: String = AiProviderType.CUSTOM_OPENAI.defaultBaseUrl,
  val maskedKeysByProvider: Map<AiProviderType, String> = emptyMap(),
) {
  val effectiveBaseUrl: String
    get() =
      if (provider == AiProviderType.CUSTOM_OPENAI) {
        customBaseUrl.trim().ifBlank { provider.defaultBaseUrl }
      } else {
        provider.defaultBaseUrl
      }

  val statusBarBadge: String
    get() =
      if (provider == AiProviderType.FIREBASE_GEMINI) {
        "Gemini Live"
      } else {
        "${provider.shortName} • ${modelId.substringAfterLast('/').take(18)}"
      }
}

/**
 * Hardware-backed AES-256-GCM credential vault using AndroidKeyStore for user-entered BYOK API keys.
 * Falls back cleanly in local JVM unit test environments where AndroidKeyStore is absent.
 */
class AndroidKeystoreSecretVault(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(VAULT_PREFS_NAME, Context.MODE_PRIVATE)

  fun saveApiKey(provider: AiProviderType, rawKey: String) {
    val trimmed = rawKey.trim()
    if (trimmed.isEmpty()) {
      clearApiKey(provider)
      return
    }
    val encryptedPayload = encryptOrEncode(trimmed)
    prefs.edit().putString(prefKeyFor(provider), encryptedPayload).apply()
  }

  fun getApiKey(provider: AiProviderType): String {
    val stored = prefs.getString(prefKeyFor(provider), null) ?: return ""
    return decryptOrDecode(stored)
  }

  fun clearApiKey(provider: AiProviderType) {
    prefs.edit().remove(prefKeyFor(provider)).apply()
  }

  fun getMaskedKeysMap(): Map<AiProviderType, String> {
    val map = mutableMapOf<AiProviderType, String>()
    for (p in AiProviderType.entries) {
      val raw = getApiKey(p)
      if (raw.isNotBlank()) {
        map[p] = maskSecret(raw)
      }
    }
    return map
  }

  private fun prefKeyFor(provider: AiProviderType): String = "byok_enc_${provider.id}"

  private fun getOrCreateAesKey(): SecretKey? {
    return try {
      val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
      val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
      if (existing != null) {
        return existing.secretKey
      }
      val keyGenerator =
        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
      val spec =
        KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
          )
          .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
          .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
          .setKeySize(256)
          .build()
      keyGenerator.init(spec)
      keyGenerator.generateKey()
    } catch (_: Exception) {
      null
    }
  }

  private fun encryptOrEncode(plainText: String): String {
    val secretKey = getOrCreateAesKey()
    if (secretKey != null) {
      try {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val cipherB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
        return "gcm:$iv:$cipherB64"
      } catch (_: Exception) {
        // Fall through to JVM test fallback
      }
    }
    return "jvm:" + Base64.encodeToString(plainText.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
  }

  private fun decryptOrDecode(payload: String): String {
    return try {
      if (payload.startsWith("gcm:")) {
        val parts = payload.split(":", limit = 3)
        if (parts.size != 3) return ""
        val secretKey = getOrCreateAesKey() ?: return ""
        val iv = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipherBytes = Base64.decode(parts[2], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
      } else if (payload.startsWith("jvm:")) {
        val raw = Base64.decode(payload.removePrefix("jvm:"), Base64.NO_WRAP)
        String(raw, Charsets.UTF_8)
      } else {
        ""
      }
    } catch (_: Exception) {
      ""
    }
  }

  companion object {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "copilot_ide_byok_aes_v1"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val VAULT_PREFS_NAME = "copilot_ide_byok_vault"

    fun maskSecret(secret: String): String {
      val clean = secret.trim()
      if (clean.length <= 8) return "••••••••"
      return "${clean.take(4)}••••${clean.takeLast(4)}"
    }
  }
}
