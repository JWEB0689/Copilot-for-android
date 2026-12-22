package com.example.data.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "FirebaseAiCopilot"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES =
  listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
  )

enum class SuggestionKind(val badge: String) {
  COPILOT_INLINE("Copilot"),
  MCP_CONTEXT("MCP"),
  FUNCTION_TEMPLATE("Method"),
  SNIPPET_BLOCK("Snippet"),
}

data class CodeSuggestion(
  val id: String,
  val label: String,
  val insertText: String,
  val detail: String,
  val kind: SuggestionKind,
  val sourceTag: String = "Gemini Live",
)

data class CompletionContext(
  val fileName: String,
  val language: String,
  val fullCode: String,
  val cursorOffset: Int,
  val connectedServices: List<String>,
)

interface AiCompletionRepository {
  suspend fun getInlineCompletions(context: CompletionContext): List<CodeSuggestion>

  suspend fun streamCodeAssistant(
    prompt: String,
    activeFileName: String,
    activeLanguage: String,
    activeCode: String,
    connectedServices: List<String>,
    history: List<Pair<Boolean, String>>,
    onPartialText: (String) -> Unit,
  ): String
}

class FirebaseAiCompletionRepository : AiCompletionRepository {

  private val completionSystemInstruction: Content by lazy {
    content {
      text(
        "You are an expert IDE inline code completion engine (like GitHub Copilot). " +
          "Given the source file language, connected MCP/API context, code BEFORE `<CURSOR>`, and code AFTER `<CURSOR>`, " +
          "return 2 to 3 concise, syntactically accurate code completion candidates to insert strictly AT `<CURSOR>`. " +
          "CRITICAL: `insertText` must ONLY contain the new suffix characters to insert at `<CURSOR>` — never repeat characters already typed before `<CURSOR>`."
      )
    }
  }

  private val assistantSystemInstruction: Content by lazy {
    content {
      text(
        "You are Copilot IDE Assistant running inside a desktop-grade Android IDE. " +
          "Provide concise, production-quality engineering explanations and idiomatic code blocks fenced with triple backticks."
      )
    }
  }

  private val inlineCompletionSchema: Schema by lazy {
    Schema.obj(
      properties =
        mapOf(
          "suggestions" to
            Schema.array(
              items =
                Schema.obj(
                  properties =
                    mapOf(
                      "label" to Schema.string(description = "Short title of the code suggestion"),
                      "insertText" to
                        Schema.string(
                          description =
                            "Exact suffix code to insert at cursor without repeating typed prefix"
                        ),
                      "detail" to
                        Schema.string(description = "Brief 4 to 10 word technical description"),
                      "kind" to
                        Schema.enumeration(
                          values =
                            listOf(
                              "COPILOT_INLINE",
                              "MCP_CONTEXT",
                              "FUNCTION_TEMPLATE",
                              "SNIPPET_BLOCK",
                            ),
                          description = "Category of code completion",
                        ),
                    )
                ),
              description = "2 to 3 ranked inline code completion candidates",
            )
        )
    )
  }

  private fun buildCompletionConfig(level: ThinkingLevel) = generationConfig {
    responseMimeType = "application/json"
    responseSchema = inlineCompletionSchema
    maxOutputTokens = 4096
    thinkingConfig = thinkingConfig { thinkingLevel = level }
  }

  private fun buildChatConfig(level: ThinkingLevel) = generationConfig {
    thinkingConfig = thinkingConfig { thinkingLevel = level }
  }

  // Lazy initialization prevents evaluating Firebase.ai prior to configureAppCheck in MainActivity
  private val primaryCompletionModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-4-hydrogen",
      generationConfig = buildCompletionConfig(ThinkingLevel.LOW),
      systemInstruction = completionSystemInstruction,
    )
  }

  private val fallbackCompletionModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-3.5-flash-lite",
      generationConfig = buildCompletionConfig(ThinkingLevel.MINIMAL),
      systemInstruction = completionSystemInstruction,
    )
  }

  private val primaryChatModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-4-hydrogen",
      generationConfig = buildChatConfig(ThinkingLevel.LOW),
      systemInstruction = assistantSystemInstruction,
    )
  }

  private val fallbackChatModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-3.5-flash-lite",
      generationConfig = buildChatConfig(ThinkingLevel.MINIMAL),
      systemInstruction = assistantSystemInstruction,
    )
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private suspend fun <T> runWithFallback(
    primary: GenerativeModel,
    fallback: GenerativeModel,
    block: suspend (GenerativeModel) -> T,
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary model hit transient error; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
  }

  override suspend fun getInlineCompletions(context: CompletionContext): List<CodeSuggestion> {
    val safeCursor = context.cursorOffset.coerceIn(0, context.fullCode.length)
    val lineStart = context.fullCode.lastIndexOf('\n', (safeCursor - 1).coerceAtLeast(0)) + 1
    val linePrefix = context.fullCode.substring(lineStart, safeCursor)
    if (linePrefix.trim().isEmpty()) {
      return emptyList()
    }

    val prefixWindow =
      context.fullCode.substring((safeCursor - 1400).coerceAtLeast(0), safeCursor)
    val suffixWindow =
      context.fullCode.substring(safeCursor, (safeCursor + 500).coerceAtMost(context.fullCode.length))
    val servicesLine =
      if (context.connectedServices.isEmpty()) "None"
      else context.connectedServices.joinToString(", ")

    val prompt =
      """File: ${context.fileName} (${context.language})
Connected MCP & API Services: $servicesLine

Code around cursor:
$prefixWindow<CURSOR>$suffixWindow"""

    val jsonString =
      runWithFallback(
        primary = primaryCompletionModel,
        fallback = fallbackCompletionModel,
      ) { model ->
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
          buffer.append(chunk.text.orEmpty())
        }
        buffer.toString()
      }

    if (jsonString.isBlank()) {
      throw IllegalStateException("Gemini returned an empty completion payload.")
    }

    // Parse raw guaranteed JSON directly without regex or markdown fence stripping
    val root = JSONObject(jsonString)
    val arr = root.optJSONArray("suggestions") ?: return emptyList()
    val sourceBadge =
      if (context.connectedServices.isNotEmpty()) "Gemini • ${context.connectedServices.first()}"
      else "Gemini Live"

    val parsed = mutableListOf<CodeSuggestion>()
    for (i in 0 until arr.length()) {
      val obj = arr.optJSONObject(i) ?: continue
      val insertText = obj.optString("insertText")
      if (insertText.isEmpty()) continue
      val kindRaw = obj.optString("kind", "COPILOT_INLINE")
      val kind =
        SuggestionKind.entries.firstOrNull { it.name.equals(kindRaw, ignoreCase = true) }
          ?: SuggestionKind.COPILOT_INLINE
      parsed +=
        CodeSuggestion(
          id = "gemini_comp_$i",
          label = obj.optString("label", "Inline suggestion"),
          insertText = insertText,
          detail = obj.optString("detail", "Gemini code completion"),
          kind = kind,
          sourceTag = sourceBadge,
        )
    }
    return parsed
  }

  override suspend fun streamCodeAssistant(
    prompt: String,
    activeFileName: String,
    activeLanguage: String,
    activeCode: String,
    connectedServices: List<String>,
    history: List<Pair<Boolean, String>>,
    onPartialText: (String) -> Unit,
  ): String {
    val chatHistory =
      history.takeLast(8).map { (isUser, msg) ->
        content(if (isUser) "user" else "model") { text(msg) }
      }
    val servicesContext =
      if (connectedServices.isEmpty()) "None" else connectedServices.joinToString(", ")
    val contextualPrompt =
      """Active File: $activeFileName ($activeLanguage)
Connected MCP/APIs: $servicesContext
Current Source Code:
```${activeLanguage.lowercase()}
${activeCode.take(3000)}
```

Developer Request: $prompt"""

    val fullReply =
      runWithFallback(
        primary = primaryChatModel,
        fallback = fallbackChatModel,
      ) { model ->
        val chat = model.startChat(history = chatHistory)
        val accumulated = StringBuilder()
        chat.sendMessageStream(contextualPrompt).collect { chunk ->
          val delta = chunk.text
          if (!delta.isNullOrEmpty()) {
            accumulated.append(delta)
            onPartialText(accumulated.toString())
          }
        }
        accumulated.toString()
      }

    if (fullReply.isBlank()) {
      throw IllegalStateException("Gemini returned an empty assistant response.")
    }
    return fullReply
  }
}

class RoutingAiCompletionRepository(
  private val firebaseRepository: FirebaseAiCompletionRepository,
  private val multiProviderClient: MultiProviderAiClient,
  private val secretVault: AndroidKeystoreSecretVault,
  private val resolveRuntimeSelection: suspend () -> Triple<AiProviderType, String, String>,
  private val resolveGitHubOAuthToken: suspend () -> String,
) : AiCompletionRepository {

  override suspend fun getInlineCompletions(context: CompletionContext): List<CodeSuggestion> {
    val (provider, modelId, customBaseUrl) = resolveRuntimeSelection()
    if (provider == AiProviderType.FIREBASE_GEMINI) {
      return firebaseRepository.getInlineCompletions(context)
    }
    val effectiveBaseUrl =
      if (provider == AiProviderType.CUSTOM_OPENAI) customBaseUrl else provider.defaultBaseUrl
    val resolvedKey = resolveKeyForProvider(provider)
    return multiProviderClient.requestInlineCompletions(
      provider = provider,
      baseUrl = effectiveBaseUrl,
      modelId = modelId.ifBlank { provider.defaultModel },
      apiKey = resolvedKey,
      context = context,
    )
  }

  override suspend fun streamCodeAssistant(
    prompt: String,
    activeFileName: String,
    activeLanguage: String,
    activeCode: String,
    connectedServices: List<String>,
    history: List<Pair<Boolean, String>>,
    onPartialText: (String) -> Unit,
  ): String {
    val (provider, modelId, customBaseUrl) = resolveRuntimeSelection()
    if (provider == AiProviderType.FIREBASE_GEMINI) {
      return firebaseRepository.streamCodeAssistant(
        prompt = prompt,
        activeFileName = activeFileName,
        activeLanguage = activeLanguage,
        activeCode = activeCode,
        connectedServices = connectedServices,
        history = history,
        onPartialText = onPartialText,
      )
    }
    val effectiveBaseUrl =
      if (provider == AiProviderType.CUSTOM_OPENAI) customBaseUrl else provider.defaultBaseUrl
    val resolvedKey = resolveKeyForProvider(provider)
    return multiProviderClient.streamChatAssistant(
      provider = provider,
      baseUrl = effectiveBaseUrl,
      modelId = modelId.ifBlank { provider.defaultModel },
      apiKey = resolvedKey,
      prompt = prompt,
      activeFileName = activeFileName,
      activeLanguage = activeLanguage,
      activeCode = activeCode,
      connectedServices = connectedServices,
      history = history,
      onPartialText = onPartialText,
    )
  }

  suspend fun verifyExternalProvider(
    provider: AiProviderType,
    modelId: String,
    customBaseUrl: String,
  ): Result<String> {
    if (provider == AiProviderType.FIREBASE_GEMINI) {
      return Result.success("Gemini Live active via Firebase AI Logic (App Check attested)")
    }
    val effectiveBaseUrl =
      if (provider == AiProviderType.CUSTOM_OPENAI) customBaseUrl else provider.defaultBaseUrl
    val resolvedKey = resolveKeyForProvider(provider)
    return multiProviderClient.verifyProviderHandshake(
      provider = provider,
      baseUrl = effectiveBaseUrl,
      modelId = modelId.ifBlank { provider.defaultModel },
      apiKey = resolvedKey,
    )
  }

  private suspend fun resolveKeyForProvider(provider: AiProviderType): String {
    val storedKey = secretVault.getApiKey(provider)
    if (storedKey.isNotBlank()) return storedKey
    if (provider == AiProviderType.GITHUB_MODELS) {
      return resolveGitHubOAuthToken()
    }
    return ""
  }
}
