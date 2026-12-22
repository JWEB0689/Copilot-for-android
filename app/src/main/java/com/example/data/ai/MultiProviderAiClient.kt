package com.example.data.ai

import com.example.data.network.OAuthPkceHelper
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.URI
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/**
 * Real multi-provider HTTP & SSE streaming client supporting:
 * 1. OpenAI-compatible Chat Completions (/chat/completions) — OpenAI, GitHub Models, OpenRouter, Groq, DeepSeek, Custom HTTPS
 * 2. Anthropic Messages API (/v1/messages) — Claude 3.7 / 3.5 Sonnet & Haiku
 */
class MultiProviderAiClient {

  private val httpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(45, TimeUnit.SECONDS)
      .followRedirects(false)
      .followSslRedirects(false)
      .addInterceptor { chain ->
        val req =
          chain
            .request()
            .newBuilder()
            .header("User-Agent", "Copilot-IDE-Android/1.0")
            .build()
        chain.proceed(req)
      }
      .build()
  }

  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

  suspend fun requestInlineCompletions(
    provider: AiProviderType,
    baseUrl: String,
    modelId: String,
    apiKey: String,
    context: CompletionContext,
  ): List<CodeSuggestion> =
    withContext(Dispatchers.IO) {
      val safeCursor = context.cursorOffset.coerceIn(0, context.fullCode.length)
      val lineStart = context.fullCode.lastIndexOf('\n', (safeCursor - 1).coerceAtLeast(0)) + 1
      val linePrefix = context.fullCode.substring(lineStart, safeCursor)
      if (linePrefix.trim().isEmpty()) {
        return@withContext emptyList()
      }

      if (apiKey.isBlank()) {
        throw IllegalStateException(
          "Enter an API key for ${provider.displayName} in the AI Models & Keys panel first."
        )
      }

      val validatedBase = validateProviderBaseUrl(baseUrl)
      val prefixWindow =
        context.fullCode.substring((safeCursor - 1400).coerceAtLeast(0), safeCursor)
      val suffixWindow =
        context.fullCode.substring(
          safeCursor,
          (safeCursor + 500).coerceAtMost(context.fullCode.length),
        )
      val servicesLine =
        if (context.connectedServices.isEmpty()) "None"
        else context.connectedServices.joinToString(", ")

      val systemPrompt =
        "You are an IDE inline code completion engine (like GitHub Copilot). " +
          "Return STRICT raw JSON only (no markdown fences) with shape: " +
          "{\"suggestions\":[{\"label\":\"short title\",\"insertText\":\"exact suffix code to insert at <CURSOR> without repeating characters before <CURSOR>\",\"detail\":\"4-10 word description\",\"kind\":\"COPILOT_INLINE\"}]}. " +
          "Provide 2 to 3 accurate completion candidates."

      val userPrompt =
        """File: ${context.fileName} (${context.language})
Connected MCP & API Services: $servicesLine

Code around cursor:
$prefixWindow<CURSOR>$suffixWindow"""

      val rawContent =
        if (provider == AiProviderType.ANTHROPIC) {
          executeAnthropicUnary(validatedBase, modelId, apiKey, systemPrompt, userPrompt, maxTokens = 1024)
        } else {
          executeOpenAiCompatibleUnary(
            provider = provider,
            baseUrl = validatedBase,
            modelId = modelId,
            apiKey = apiKey,
            systemPrompt = systemPrompt,
            userPrompt = userPrompt,
            jsonMode =
              provider in
                setOf(
                  AiProviderType.OPENAI,
                  AiProviderType.DEEPSEEK,
                  AiProviderType.GROQ,
                ),
            maxTokens = 1024,
          )
        }

      parseCompletionSuggestionsJson(rawContent, "${provider.shortName} • ${modelId.substringAfterLast('/')}")
    }

  suspend fun streamChatAssistant(
    provider: AiProviderType,
    baseUrl: String,
    modelId: String,
    apiKey: String,
    prompt: String,
    activeFileName: String,
    activeLanguage: String,
    activeCode: String,
    connectedServices: List<String>,
    history: List<Pair<Boolean, String>>,
    onPartialText: (String) -> Unit,
  ): String =
    withContext(Dispatchers.IO) {
      if (apiKey.isBlank()) {
        throw IllegalStateException(
          "Enter an API key for ${provider.displayName} in the AI Models & Keys panel first."
        )
      }

      val validatedBase = validateProviderBaseUrl(baseUrl)
      val systemPrompt =
        "You are Copilot IDE Assistant running inside a desktop-grade Android IDE. " +
          "Provide concise, production-quality engineering explanations and idiomatic code blocks fenced with triple backticks."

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

      if (provider == AiProviderType.ANTHROPIC) {
        executeAnthropicStream(
          baseUrl = validatedBase,
          modelId = modelId,
          apiKey = apiKey,
          systemPrompt = systemPrompt,
          history = history,
          userPrompt = contextualPrompt,
          onPartialText = onPartialText,
        )
      } else {
        executeOpenAiCompatibleStream(
          provider = provider,
          baseUrl = validatedBase,
          modelId = modelId,
          apiKey = apiKey,
          systemPrompt = systemPrompt,
          history = history,
          userPrompt = contextualPrompt,
          onPartialText = onPartialText,
        )
      }
    }

  suspend fun verifyProviderHandshake(
    provider: AiProviderType,
    baseUrl: String,
    modelId: String,
    apiKey: String,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      try {
        if (apiKey.isBlank()) {
          return@withContext Result.failure(
            IllegalArgumentException("Enter a valid API key for ${provider.displayName} first.")
          )
        }
        val validatedBase = validateProviderBaseUrl(baseUrl)
        val started = System.currentTimeMillis()
        val echo =
          if (provider == AiProviderType.ANTHROPIC) {
            executeAnthropicUnary(
              baseUrl = validatedBase,
              modelId = modelId,
              apiKey = apiKey,
              systemPrompt = "Reply with OK.",
              userPrompt = "Ping",
              maxTokens = 16,
            )
          } else {
            executeOpenAiCompatibleUnary(
              provider = provider,
              baseUrl = validatedBase,
              modelId = modelId,
              apiKey = apiKey,
              systemPrompt = "Reply with OK.",
              userPrompt = "Ping",
              jsonMode = false,
              maxTokens = 16,
            )
          }
        val latencyMs = System.currentTimeMillis() - started
        if (echo.isBlank()) {
          Result.failure(IllegalStateException("${provider.shortName} returned an empty verification response."))
        } else {
          Result.success("Verified ${provider.shortName} ($modelId) in ${latencyMs}ms")
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  private fun validateProviderBaseUrl(rawBaseUrl: String): String {
    val clean = rawBaseUrl.trim().trimEnd('/')
    val validated =
      OAuthPkceHelper.validateHttpsMcpEndpoint(clean).getOrElse { err ->
        throw IllegalArgumentException("Invalid Provider HTTPS Base URL: ${err.message}")
      }
    val host = URI(validated).host
    OAuthPkceHelper.validateResolvedHostNotPrivate(host)
    return validated.trimEnd('/')
  }

  private fun executeOpenAiCompatibleUnary(
    provider: AiProviderType,
    baseUrl: String,
    modelId: String,
    apiKey: String,
    systemPrompt: String,
    userPrompt: String,
    jsonMode: Boolean,
    maxTokens: Int,
  ): String {
    val messages =
      JSONArray()
        .put(JSONObject().put("role", "system").put("content", systemPrompt))
        .put(JSONObject().put("role", "user").put("content", userPrompt))

    val bodyObj =
      JSONObject()
        .put("model", modelId)
        .put("messages", messages)
        .put("max_tokens", maxTokens)
        .put("temperature", 0.2)

    if (jsonMode) {
      bodyObj.put("response_format", JSONObject().put("type", "json_object"))
    }

    val endpoint = "$baseUrl/chat/completions"
    val reqBuilder =
      Request.Builder()
        .url(endpoint)
        .header("Authorization", "Bearer $apiKey")
        .header("Content-Type", "application/json")
        .header("Accept", "application/json")
        .post(bodyObj.toString().toRequestBody(jsonMediaType))

    if (provider == AiProviderType.OPENROUTER) {
      reqBuilder.header("X-Title", "Copilot IDE Android")
    }

    httpClient.newCall(reqBuilder.build()).execute().use { resp ->
      val raw = resp.body?.string().orEmpty()
      if (!resp.isSuccessful) {
        throw IllegalStateException(extractApiErrorMessage(provider.shortName, resp.code, raw))
      }
      val json = JSONObject(raw)
      return json
        .optJSONArray("choices")
        ?.optJSONObject(0)
        ?.optJSONObject("message")
        ?.optString("content")
        .orEmpty()
    }
  }

  private suspend fun executeOpenAiCompatibleStream(
    provider: AiProviderType,
    baseUrl: String,
    modelId: String,
    apiKey: String,
    systemPrompt: String,
    history: List<Pair<Boolean, String>>,
    userPrompt: String,
    onPartialText: (String) -> Unit,
  ): String {
    val messages = JSONArray()
    messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
    history.takeLast(8).forEach { (isUser, msg) ->
      messages.put(
        JSONObject()
          .put("role", if (isUser) "user" else "assistant")
          .put("content", msg)
      )
    }
    messages.put(JSONObject().put("role", "user").put("content", userPrompt))

    val bodyObj =
      JSONObject()
        .put("model", modelId)
        .put("messages", messages)
        .put("stream", true)
        .put("temperature", 0.25)

    val reqBuilder =
      Request.Builder()
        .url("$baseUrl/chat/completions")
        .header("Authorization", "Bearer $apiKey")
        .header("Content-Type", "application/json")
        .header("Accept", "text/event-stream, application/json")
        .post(bodyObj.toString().toRequestBody(jsonMediaType))

    if (provider == AiProviderType.OPENROUTER) {
      reqBuilder.header("X-Title", "Copilot IDE Android")
    }

    httpClient.newCall(reqBuilder.build()).execute().use { resp ->
      if (!resp.isSuccessful) {
        val errBody = resp.body?.string().orEmpty()
        throw IllegalStateException(extractApiErrorMessage(provider.shortName, resp.code, errBody))
      }
      val stream =
        resp.body?.byteStream()
          ?: throw IllegalStateException("${provider.shortName} returned an empty stream.")

      val accumulated = StringBuilder()
      val contentType = resp.header("Content-Type").orEmpty()
      if (!contentType.contains("event-stream", ignoreCase = true)) {
        // Non-SSE JSON fallback if custom gateway returned unary JSON
        val raw = stream.bufferedReader().readText()
        val content =
          JSONObject(raw)
            .optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("message")
            ?.optString("content")
            .orEmpty()
        if (content.isNotEmpty()) {
          onPartialText(content)
          accumulated.append(content)
        }
        return accumulated.toString()
      }

      BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
        var line: String?
        while (reader.readLine().also { line = it } != null) {
          currentCoroutineContext().ensureActive()
          val trimmed = line?.trim() ?: continue
          if (!trimmed.startsWith("data:")) continue
          val payload = trimmed.removePrefix("data:").trim()
          if (payload == "[DONE]" || payload.isEmpty()) continue
          val delta =
            runCatching {
              JSONObject(payload)
                .optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("delta")
                ?.optString("content")
                .orEmpty()
            }.getOrDefault("")
          if (delta.isNotEmpty()) {
            accumulated.append(delta)
            onPartialText(accumulated.toString())
          }
        }
      }

      if (accumulated.isEmpty()) {
        throw IllegalStateException("${provider.shortName} returned an empty response.")
      }
      return accumulated.toString()
    }
  }

  private fun executeAnthropicUnary(
    baseUrl: String,
    modelId: String,
    apiKey: String,
    systemPrompt: String,
    userPrompt: String,
    maxTokens: Int,
  ): String {
    val messages =
      JSONArray().put(JSONObject().put("role", "user").put("content", userPrompt))
    val bodyObj =
      JSONObject()
        .put("model", modelId)
        .put("max_tokens", maxTokens)
        .put("system", systemPrompt)
        .put("messages", messages)

    val req =
      Request.Builder()
        .url("$baseUrl/messages")
        .header("x-api-key", apiKey)
        .header("anthropic-version", "2023-06-01")
        .header("Content-Type", "application/json")
        .post(bodyObj.toString().toRequestBody(jsonMediaType))
        .build()

    httpClient.newCall(req).execute().use { resp ->
      val raw = resp.body?.string().orEmpty()
      if (!resp.isSuccessful) {
        throw IllegalStateException(extractApiErrorMessage("Anthropic", resp.code, raw))
      }
      val contentArr = JSONObject(raw).optJSONArray("content") ?: return ""
      val sb = StringBuilder()
      for (i in 0 until contentArr.length()) {
        val block = contentArr.optJSONObject(i) ?: continue
        if (block.optString("type") == "text") {
          sb.append(block.optString("text"))
        }
      }
      return sb.toString()
    }
  }

  private suspend fun executeAnthropicStream(
    baseUrl: String,
    modelId: String,
    apiKey: String,
    systemPrompt: String,
    history: List<Pair<Boolean, String>>,
    userPrompt: String,
    onPartialText: (String) -> Unit,
  ): String {
    val messages = JSONArray()
    // Anthropic requires alternating user/assistant turns starting with user
    var expectedUser = true
    history.takeLast(8).forEach { (isUser, msg) ->
      if (isUser == expectedUser && msg.isNotBlank()) {
        messages.put(
          JSONObject()
            .put("role", if (isUser) "user" else "assistant")
            .put("content", msg)
        )
        expectedUser = !expectedUser
      }
    }
    if (!expectedUser) {
      // Last history message was user; append current prompt cleanly
      val lastIdx = messages.length() - 1
      val prev = messages.optJSONObject(lastIdx)?.optString("content").orEmpty()
      messages.put(lastIdx, JSONObject().put("role", "user").put("content", "$prev\n\n$userPrompt"))
    } else {
      messages.put(JSONObject().put("role", "user").put("content", userPrompt))
    }

    val bodyObj =
      JSONObject()
        .put("model", modelId)
        .put("max_tokens", 2048)
        .put("system", systemPrompt)
        .put("messages", messages)
        .put("stream", true)

    val req =
      Request.Builder()
        .url("$baseUrl/messages")
        .header("x-api-key", apiKey)
        .header("anthropic-version", "2023-06-01")
        .header("Content-Type", "application/json")
        .header("Accept", "text/event-stream")
        .post(bodyObj.toString().toRequestBody(jsonMediaType))
        .build()

    httpClient.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) {
        val errBody = resp.body?.string().orEmpty()
        throw IllegalStateException(extractApiErrorMessage("Anthropic", resp.code, errBody))
      }
      val stream =
        resp.body?.byteStream()
          ?: throw IllegalStateException("Anthropic returned an empty stream.")

      val accumulated = StringBuilder()
      BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
        var line: String?
        while (reader.readLine().also { line = it } != null) {
          currentCoroutineContext().ensureActive()
          val trimmed = line?.trim() ?: continue
          if (!trimmed.startsWith("data:")) continue
          val payload = trimmed.removePrefix("data:").trim()
          if (payload.isEmpty() || payload == "[DONE]") continue
          val delta =
            runCatching {
              val evt = JSONObject(payload)
              if (evt.optString("type") == "content_block_delta") {
                evt.optJSONObject("delta")?.optString("text").orEmpty()
              } else {
                ""
              }
            }.getOrDefault("")
          if (delta.isNotEmpty()) {
            accumulated.append(delta)
            onPartialText(accumulated.toString())
          }
        }
      }

      if (accumulated.isEmpty()) {
        throw IllegalStateException("Anthropic returned an empty response.")
      }
      return accumulated.toString()
    }
  }

  private fun parseCompletionSuggestionsJson(
    rawText: String,
    sourceBadge: String,
  ): List<CodeSuggestion> {
    val startBrace = rawText.indexOf('{')
    val endBrace = rawText.lastIndexOf('}')
    if (startBrace < 0 || endBrace <= startBrace) {
      throw IllegalStateException("Provider response did not contain structured completion JSON.")
    }
    val jsonSlice = rawText.substring(startBrace, endBrace + 1)
    val root = JSONObject(jsonSlice)
    val arr = root.optJSONArray("suggestions") ?: return emptyList()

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
          id = "byok_comp_$i",
          label = obj.optString("label", "Inline suggestion"),
          insertText = insertText,
          detail = obj.optString("detail", "AI code completion"),
          kind = kind,
          sourceTag = sourceBadge,
        )
    }
    return parsed
  }

  private fun extractApiErrorMessage(providerName: String, httpCode: Int, rawBody: String): String {
    val parsedMsg =
      runCatching {
        val obj = JSONObject(rawBody)
        when {
          obj.optJSONObject("error") != null ->
            obj.getJSONObject("error").optString("message").ifBlank {
              obj.getJSONObject("error").optString("type")
            }
          obj.has("message") -> obj.optString("message")
          else -> ""
        }
      }.getOrDefault("")
    val detail = parsedMsg.takeIf { it.isNotBlank() } ?: "HTTP $httpCode"
    return "$providerName API error ($httpCode): $detail"
  }
}
