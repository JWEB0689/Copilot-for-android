package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.ideDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "copilot_ide_session_prefs"
)

data class GitHubAuthSession(
  val accessToken: String = "",
  val login: String = "",
  val displayName: String = "",
  val avatarUrl: String = "",
  val scopes: String = "",
) {
  val isAuthenticated: Boolean
    get() = accessToken.isNotBlank() && login.isNotBlank()
}

data class PendingOAuthFlow(
  val serviceId: String,
  val state: String,
  val codeVerifier: String,
  val redirectUri: String,
)

data class EditorSettings(
  val autoGhostText: Boolean = true,
  val suggestionDropdown: Boolean = true,
  val darkTheme: Boolean = true,
  val fontSizeSp: Int = 13,
  val lastLookupUsername: String = "jweb0689",
  val activeAiProviderId: String = "firebase_gemini",
  val activeAiModelId: String = "gemini-4-hydrogen",
  val customAiBaseUrl: String = "https://api.together.xyz/v1",
)

class SessionPreferences(private val context: Context) {

  private object Keys {
    val GITHUB_TOKEN = stringPreferencesKey("github_access_token")
    val GITHUB_LOGIN = stringPreferencesKey("github_user_login")
    val GITHUB_NAME = stringPreferencesKey("github_user_name")
    val GITHUB_AVATAR = stringPreferencesKey("github_avatar_url")
    val GITHUB_SCOPES = stringPreferencesKey("github_scopes")

    val PENDING_SERVICE = stringPreferencesKey("pending_oauth_service")
    val PENDING_STATE = stringPreferencesKey("pending_oauth_state")
    val PENDING_VERIFIER = stringPreferencesKey("pending_oauth_verifier")
    val PENDING_REDIRECT = stringPreferencesKey("pending_oauth_redirect")

    val AUTO_GHOST_TEXT = booleanPreferencesKey("auto_ghost_text")
    val SUGGESTION_DROPDOWN = booleanPreferencesKey("suggestion_dropdown")
    val DARK_THEME = booleanPreferencesKey("dark_theme")
    val FONT_SIZE_SP = intPreferencesKey("font_size_sp")
    val LAST_LOOKUP_USER = stringPreferencesKey("last_lookup_username")
    val ACTIVE_AI_PROVIDER = stringPreferencesKey("active_ai_provider_id")
    val ACTIVE_AI_MODEL = stringPreferencesKey("active_ai_model_id")
    val CUSTOM_AI_BASE_URL = stringPreferencesKey("custom_ai_base_url")
  }

  private fun serviceTokenKey(serviceId: String) =
    stringPreferencesKey("oauth_token_${serviceId.lowercase()}")

  val gitHubSessionFlow: Flow<GitHubAuthSession> =
    context.ideDataStore.data.map { prefs ->
      GitHubAuthSession(
        accessToken = prefs[Keys.GITHUB_TOKEN].orEmpty(),
        login = prefs[Keys.GITHUB_LOGIN].orEmpty(),
        displayName = prefs[Keys.GITHUB_NAME].orEmpty(),
        avatarUrl = prefs[Keys.GITHUB_AVATAR].orEmpty(),
        scopes = prefs[Keys.GITHUB_SCOPES].orEmpty(),
      )
    }

  val editorSettingsFlow: Flow<EditorSettings> =
    context.ideDataStore.data.map { prefs ->
      EditorSettings(
        autoGhostText = prefs[Keys.AUTO_GHOST_TEXT] ?: true,
        suggestionDropdown = prefs[Keys.SUGGESTION_DROPDOWN] ?: true,
        darkTheme = prefs[Keys.DARK_THEME] ?: true,
        fontSizeSp = prefs[Keys.FONT_SIZE_SP] ?: 13,
        lastLookupUsername = prefs[Keys.LAST_LOOKUP_USER] ?: "jweb0689",
        activeAiProviderId = prefs[Keys.ACTIVE_AI_PROVIDER] ?: "firebase_gemini",
        activeAiModelId = prefs[Keys.ACTIVE_AI_MODEL] ?: "gemini-4-hydrogen",
        customAiBaseUrl = prefs[Keys.CUSTOM_AI_BASE_URL] ?: "https://api.together.xyz/v1",
      )
    }

  suspend fun saveGitHubSession(session: GitHubAuthSession) {
    context.ideDataStore.edit { prefs ->
      prefs[Keys.GITHUB_TOKEN] = session.accessToken
      prefs[Keys.GITHUB_LOGIN] = session.login
      prefs[Keys.GITHUB_NAME] = session.displayName
      prefs[Keys.GITHUB_AVATAR] = session.avatarUrl
      prefs[Keys.GITHUB_SCOPES] = session.scopes
      prefs[serviceTokenKey("github")] = session.accessToken
    }
  }

  suspend fun clearGitHubSession() {
    context.ideDataStore.edit { prefs ->
      prefs.remove(Keys.GITHUB_TOKEN)
      prefs.remove(Keys.GITHUB_LOGIN)
      prefs.remove(Keys.GITHUB_NAME)
      prefs.remove(Keys.GITHUB_AVATAR)
      prefs.remove(Keys.GITHUB_SCOPES)
      prefs.remove(serviceTokenKey("github"))
    }
  }

  suspend fun saveServiceAccessToken(serviceId: String, token: String) {
    context.ideDataStore.edit { prefs ->
      prefs[serviceTokenKey(serviceId)] = token
    }
  }

  suspend fun clearServiceAccessToken(serviceId: String) {
    context.ideDataStore.edit { prefs ->
      prefs.remove(serviceTokenKey(serviceId))
    }
  }

  suspend fun savePendingOAuthFlow(flow: PendingOAuthFlow) {
    context.ideDataStore.edit { prefs ->
      prefs[Keys.PENDING_SERVICE] = flow.serviceId
      prefs[Keys.PENDING_STATE] = flow.state
      prefs[Keys.PENDING_VERIFIER] = flow.codeVerifier
      prefs[Keys.PENDING_REDIRECT] = flow.redirectUri
    }
  }

  suspend fun consumePendingOAuthFlow(): PendingOAuthFlow? {
    val prefs = context.ideDataStore.data.first()
    val serviceId = prefs[Keys.PENDING_SERVICE].orEmpty()
    val state = prefs[Keys.PENDING_STATE].orEmpty()
    val verifier = prefs[Keys.PENDING_VERIFIER].orEmpty()
    val redirect = prefs[Keys.PENDING_REDIRECT].orEmpty()
    context.ideDataStore.edit { mutable ->
      mutable.remove(Keys.PENDING_SERVICE)
      mutable.remove(Keys.PENDING_STATE)
      mutable.remove(Keys.PENDING_VERIFIER)
      mutable.remove(Keys.PENDING_REDIRECT)
    }
    if (serviceId.isBlank() || state.isBlank() || verifier.isBlank()) {
      return null
    }
    return PendingOAuthFlow(
      serviceId = serviceId,
      state = state,
      codeVerifier = verifier,
      redirectUri = redirect,
    )
  }

  suspend fun setAutoGhostText(enabled: Boolean) {
    context.ideDataStore.edit { it[Keys.AUTO_GHOST_TEXT] = enabled }
  }

  suspend fun setSuggestionDropdown(enabled: Boolean) {
    context.ideDataStore.edit { it[Keys.SUGGESTION_DROPDOWN] = enabled }
  }

  suspend fun setDarkTheme(dark: Boolean) {
    context.ideDataStore.edit { it[Keys.DARK_THEME] = dark }
  }

  suspend fun setLastLookupUsername(username: String) {
    context.ideDataStore.edit { it[Keys.LAST_LOOKUP_USER] = username.trim() }
  }

  suspend fun saveAiProviderSelection(
    providerId: String,
    modelId: String,
    customBaseUrl: String? = null,
  ) {
    context.ideDataStore.edit { prefs ->
      prefs[Keys.ACTIVE_AI_PROVIDER] = providerId.trim()
      prefs[Keys.ACTIVE_AI_MODEL] = modelId.trim()
      if (customBaseUrl != null && customBaseUrl.isNotBlank()) {
        prefs[Keys.CUSTOM_AI_BASE_URL] = customBaseUrl.trim()
      }
    }
  }
}
