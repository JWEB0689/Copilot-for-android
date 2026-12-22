package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [IdeFileEntity::class, ConnectedServiceEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class IdeDatabase : RoomDatabase() {
  abstract fun ideDao(): IdeDao

  companion object {
    @Volatile private var instance: IdeDatabase? = null

    fun getInstance(context: Context): IdeDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                IdeDatabase::class.java,
                "copilot_ide_workspace.db",
              )
              .fallbackToDestructiveMigration(dropAllTables = true)
              .build()
              .also { instance = it }
        }
    }
  }
}

object StarterWorkspaceSeed {
  fun defaultFiles(): List<IdeFileEntity> =
    listOf(
      IdeFileEntity(
        fileName = "CopilotOverlayEngine.kt",
        language = "Kotlin",
        repoOrigin = "GitHub-Copilot-Android/app",
        isOpenTab = true,
        content =
          """package com.copilot.mobile.editor

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Mobile IDE inline ghost-text & suggestion overlay controller.
 * Type below (e.g., `fun `, `val `, `viewModelScope.`, or `try `) to preview live completions!
 */
class CopilotOverlayEngine(
    private val debounceMs: Long = 180L
) {
    private val _activeGhostText = MutableStateFlow("")
    val activeGhostText: StateFlow<String> = _activeGhostText

    fun onCursorChanged(code: String, cursorOffset: Int) {
        val linePrefix = extractLinePrefix(code, cursorOffset)
        if (linePrefix.isBlank()) {
            _activeGhostText.value = ""
            return
        }
        // Try typing on the next blank line to trigger inline ghost text & dropdown suggestions:
        
    }

    private fun extractLinePrefix(text: String, offset: Int): String {
        val safeOffset = offset.coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', (safeOffset - 1).coerceAtLeast(0))
        return text.substring(lineStart + 1, safeOffset)
    }
}
""",
      ),
      IdeFileEntity(
        fileName = "GitHubOAuthSession.kt",
        language = "Kotlin",
        repoOrigin = "GitHub-Copilot-Android/auth",
        isOpenTab = true,
        content =
          """package com.copilot.mobile.auth

data class GitHubProfile(
    val login: String,
    val name: String?,
    val publicRepos: Int,
    val scopes: List<String>
)

class GitHubOAuthSession {
    fun buildAuthorizeUrl(clientId: String, codeChallenge: String, state: String): String {
        return "https://github.com/login/oauth/authorize" +
            "?client_id=${'$'}clientId" +
            "&redirect_uri=copilotide://oauth/callback" +
            "&scope=repo%20read:user" +
            "&state=${'$'}state" +
            "&code_challenge=${'$'}codeChallenge" +
            "&code_challenge_method=S256"
    }
}
""",
      ),
      IdeFileEntity(
        fileName = "McpContextRouter.ts",
        language = "TypeScript",
        repoOrigin = "GitHub-Copilot-Android/mcp",
        isOpenTab = true,
        content =
          """export interface McpToolDescriptor {
  name: string;
  server: string;
  description: string;
}

export async function initializeMcpEndpoint(endpointUrl: string): Promise<McpToolDescriptor[]> {
  const payload = {
    jsonrpc: "2.0",
    id: 1,
    method: "initialize",
    params: {
      protocolVersion: "2025-03-26",
      clientInfo: { name: "Copilot-IDE-Android", version: "1.0.0" }
    }
  };
  // Type `const response = ` or `async function ` below to test TypeScript ghost completions:
  
  return [];
}
""",
      ),
      IdeFileEntity(
        fileName = "mcp_servers.json",
        language = "JSON",
        repoOrigin = "GitHub-Copilot-Android/config",
        isOpenTab = false,
        content =
          """{
  "mcpVersion": "2025-03-26",
  "ideIntegration": {
    "inlineGhostText": true,
    "suggestionDropdown": true,
    "contextProviders": ["github", "gitlab", "huggingface", "linear", "stackexchange"]
  }
}
""",
      ),
      IdeFileEntity(
        fileName = "build-android-apk.yml",
        language = "YAML",
        repoOrigin = ".github/workflows",
        isOpenTab = true,
        content =
          """name: Build Android APK

on:
  workflow_dispatch:
  push:
    branches: [ main, master ]

permissions:
  contents: read

jobs:
  build-apk:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: "21"
      - uses: android-actions/setup-android@v3
      - name: Accept SDK Licenses & Install API 37
        run: |
          sdkmanager --update || true
          yes | sdkmanager --licenses > /dev/null || true
          sdkmanager "platform-tools" "platforms;android-37" "build-tools;37.0.0" || true
      - uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: "9.3.1"
      - name: Prepare .env & Debug Keystore
        run: |
          cp -n .env.example .env || true
          if [ ! -f debug.keystore ]; then
            keytool -genkeypair -v -keystore debug.keystore -storepass android \
              -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 \
              -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
          fi
      - name: Assemble Debug APK
        run: gradle :app:assembleDebug --no-daemon --no-configuration-cache -Pandroid.builder.sdkDownload=true
      - uses: actions/upload-artifact@v4
        with:
          name: copilot-ide-android-apk
          path: app/build/outputs/apk/debug/*.apk
""",
      ),
    )

  fun defaultServices(): List<ConnectedServiceEntity> =
    listOf(
      ConnectedServiceEntity(
        serviceId = "github",
        displayName = "GitHub OAuth & Copilot Repo API",
        category = "OAUTH_API",
        endpointUrl = "https://api.github.com",
        authProtocol = "OAUTH2_PKCE",
        description = "OAuth 2.0 PKCE & RFC 8628 Device Flow for private/public repositories, file tree sync, and repository-aware completions.",
        capabilitiesSummary = "repo, read:user • Repository tree & code import",
      ),
      ConnectedServiceEntity(
        serviceId = "gitlab",
        displayName = "GitLab Source & Merge Request API",
        category = "OAUTH_API",
        endpointUrl = "https://gitlab.com/api/v4",
        authProtocol = "OAUTH2_PKCE",
        description = "OAuth 2.0 PKCE sign-in for GitLab repositories, snippets, and CI pipeline status context.",
        capabilitiesSummary = "read_user, read_api • GitLab v4 REST",
      ),
      ConnectedServiceEntity(
        serviceId = "huggingface",
        displayName = "Hugging Face Hub & MCP Tools",
        category = "MCP_SERVER",
        endpointUrl = "https://huggingface.co/mcp",
        authProtocol = "OAUTH2_PKCE",
        description = "Connect Hugging Face OAuth / Remote MCP server for model cards, datasets, and code space search.",
        capabilitiesSummary = "MCP Streamable HTTP • Model & dataset context",
      ),
      ConnectedServiceEntity(
        serviceId = "linear",
        displayName = "Linear Issues & Sprint MCP",
        category = "MCP_SERVER",
        endpointUrl = "https://mcp.linear.app/mcp",
        authProtocol = "OAUTH2_PKCE",
        description = "OAuth 2.0 PKCE connector to reference issue specs and acceptance criteria directly inside inline completions.",
        capabilitiesSummary = "read • Issue & PR ticket context",
      ),
      ConnectedServiceEntity(
        serviceId = "sentry_mcp",
        displayName = "Sentry Crash & Stacktrace API",
        category = "MCP_SERVER",
        endpointUrl = "https://sentry.io/api/0/",
        authProtocol = "BEARER_SECRET",
        description = "Verifies SENTRY_API_TOKEN from AI Studio Secrets against Sentry REST v0 to surface crash context in the IDE.",
        capabilitiesSummary = "event:read • Crash stacktrace diagnostics",
      ),
      ConnectedServiceEntity(
        serviceId = "stackexchange_api",
        displayName = "StackOverflow / Docs Context API",
        category = "REST_API",
        endpointUrl = "https://api.stackexchange.com/2.3/info?site=stackoverflow",
        authProtocol = "PUBLIC_HANDSHAKE",
        description = "Zero-key public developer Q&A knowledge API with live telemetry handshake for Android & Kotlin API references.",
        capabilitiesSummary = "StackExchange v2.3 • Live Android/Kotlin reference",
      ),
    )
}
