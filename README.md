# Copilot IDE (`Copilot-for-android`)

[![Build Android APK](https://github.com/JWEB0689/Copilot-for-android/actions/workflows/build-android-apk.yml/badge.svg)](https://github.com/JWEB0689/Copilot-for-android/actions/workflows/build-android-apk.yml)
[![CodeQL Advanced](https://github.com/JWEB0689/Copilot-for-android/actions/workflows/codeql.yml/badge.svg)](https://github.com/JWEB0689/Copilot-for-android/actions/workflows/codeql.yml)

Mobile Android IDE with real-time AI inline code completion, multi-file workspace sync, a streaming AI coding assistant, GitHub repository explorer, and Model Context Protocol (MCP) integrations.

## Features

- **Mobile IDE Workbench**
  - Jetpack Compose Material 3 workbench with dark and light themes (`Space Grotesk` UI typography and `JetBrains Mono` editor font).
  - Tabbed multi-file code editor persisted locally with Room (`copilot_ide_workspace.db`), seeded with starter workspace files.
- **Inline Ghost Text & Copilot Assistant**
  - Debounced inline code suggestions (`SyntaxAndGhostTransformation`, `CodeCompletionOverlay`) supporting full accept, word accept, dismiss, and cycling through candidates.
  - Streaming Copilot Chat assistant with quick actions (**Explain File**, **Optimize Code**, **Generate Tests**) and **Insert at Cursor**.
- **Multi-Provider AI & BYOK Keystore Vault**
  - Built-in zero-key **Google Gemini Live** via Firebase AI Logic (attested with Firebase App Check).
  - Bring-Your-Own-Key (BYOK) support for 13 external providers: Google AI Studio (Gemini API key), Kilo Code AI Gateway, OpenRouter, Anthropic Claude, OpenAI, GitHub Models, DeepSeek, Mistral / Codestral, Groq, xAI Grok, Together AI, Fireworks AI, and custom HTTPS OpenAI-compatible endpoints.
  - User-supplied API keys are encrypted with AES-256-GCM backed by `AndroidKeyStore`.
- **GitHub OAuth 2.0 & Repository Workflows**
  - OAuth 2.0 Authorization Code + PKCE browser redirect (`copilotide://oauth/callback`).
  - Ephemeral RFC 8252 loopback OAuth listener (`http://127.0.0.1:48101/callback`).
  - RFC 8628 GitHub Device Code Flow.
  - Browse public repositories by GitHub handle, open repository files in the IDE, and **Commit & Push** changes back to GitHub.
- **MCP Servers & Developer API Hub**
  - Connect remote Model Context Protocol (JSON-RPC 2.0) endpoints over HTTPS with strict loopback, link-local, and private-network SSRF filtering.
  - Built-in presets for GitHub, GitLab, Hugging Face, Linear, Sentry, Stack Exchange, and custom MCP endpoints.

## Requirements & Tech Stack

| Component | Version / Spec |
| --- | --- |
| JDK | 21 (Temurin recommended) |
| Gradle | 9.3.1 |
| Android Gradle Plugin | 9.1.1 |
| Kotlin | 2.4.21 |
| Jetpack Compose BOM | `2026.06.01` |
| Android SDK | `compileSdk 37` (`platforms;android-37.0`, `build-tools;36.0.0`), `minSdk 24`, `targetSdk 37` |
| Persistence | Room 2.7.0 + KSP 2.3.14, DataStore Preferences 1.1.7 |
| Networking | Retrofit 2.12.0, OkHttp 4.10.0, Moshi 1.15.2 |
| Firebase | Firebase BOM 35.1.0 (AI Logic & App Check) |
| Testing | JUnit 4.13.2, Robolectric 4.16.1 (pinned to SDK 36) |

## Project Structure

```text
.
├── .github/
│   ├── ISSUE_TEMPLATE/         # Bug report and feature request templates
│   ├── workflows/              # APK build, CodeQL, PR-Agent, Auto PR
│   ├── PULL_REQUEST_TEMPLATE.md
│   └── dependabot.yml
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/java/com/example/
│       │   ├── MainActivity.kt
│       │   ├── data/
│       │   │   ├── ai/         # Gemini Live, multi-provider client, BYOK vault, App Check
│       │   │   ├── local/      # Room database, DAO, entities, DataStore preferences
│       │   │   └── network/    # GitHub REST/OAuth API, PKCE, loopback server, MCP repo
│       │   └── ui/
│       │       ├── editor/     # Code editor pane, ghost text transformation, overlay
│       │       ├── panels/     # AI providers, explorer/assistant, GitHub & MCP panels
│       │       ├── theme/      # Material 3 colors, typography, theme
│       │       ├── viewmodel/  # IdeViewModel
│       │       └── workbench/  # DesktopWorkbenchScreen
│       ├── test/               # Unit and Robolectric tests
│       └── androidTest/        # Instrumented tests
├── gradle/
│   ├── libs.versions.toml      # Version catalog
│   └── wrapper/                # Gradle wrapper files
├── .editorconfig
├── .env.example
├── .gitattributes
├── build.gradle.kts
├── gradlew / gradlew.bat
└── settings.gradle.kts
```

## Local Development & Building

### 1. Prerequisites

- Install **JDK 21**.
- Install Android SDK packages:
  ```bash
  sdkmanager "platform-tools" "platforms;android-37.0" "build-tools;36.0.0" "build-tools;37.0.0"
  ```

### 2. Configure `.env` and Debug Keystore

The [Secrets Gradle Plugin](https://github.com/google/secrets-gradle-plugin) reads `.env` (falling back to `.env.example` defaults if values are unset), and the debug signing configuration expects `debug.keystore` at the repository root:

```bash
cp .env.example .env

keytool -genkeypair -v \
  -keystore debug.keystore \
  -storepass android \
  -alias androiddebugkey \
  -keypass android \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -dname "CN=Android Debug,O=Android,C=US"
```

> **Note:** Both `.env` and `debug.keystore` are gitignored—never commit secrets or keystores. Keep the `signingConfigs` block in `app/build.gradle.kts` intact, as it is required for AI Studio builds and installs.

### 3. Build & Test

**Linux / macOS:**

```bash
# Build debug APK (app/build/outputs/apk/debug/app-debug.apk)
./gradlew :app:assembleDebug --no-daemon --no-configuration-cache -Pandroid.builder.sdkDownload=true

# Run unit & Robolectric tests
./gradlew :app:testDebugUnitTest --no-daemon --no-configuration-cache
```

**Windows (PowerShell / CMD):**

```bat
.\gradlew.bat :app:assembleDebug --no-daemon --no-configuration-cache -Pandroid.builder.sdkDownload=true
.\gradlew.bat :app:testDebugUnitTest --no-daemon --no-configuration-cache
```

**Release APK:**

Provide a release keystore via environment variables (the key alias must match `upload` in `app/build.gradle.kts`):

```bash
export KEYSTORE_PATH=/path/to/my-upload-key.jks
export STORE_PASSWORD=...
export KEY_PASSWORD=...
./gradlew :app:assembleRelease --no-daemon --no-configuration-cache -Pandroid.builder.sdkDownload=true
```

## GitHub Actions CI/CD & Secrets

- **`Build Android APK`** (`.github/workflows/build-android-apk.yml`): Builds the debug APK on pushes to `main`/`master`, `v*` tags, pull requests, and `workflow_dispatch` (default `build_variant=debug`). Selecting `build_variant=release` on `workflow_dispatch` decodes `KEYSTORE_BASE64` and builds the release APK (falling back to debug if the secret is unset). Uploads the APK as the `copilot-ide-android-apk` artifact.
- **`CodeQL Advanced`** (`.github/workflows/codeql.yml`): Runs static analysis for `actions` and `java-kotlin` (compiling debug Kotlin/Java sources without requiring signing keystores).

### Optional Repository Secrets

| Secret | Mapped `.env` Key / Purpose |
| --- | --- |
| `GH_OAUTH_CLIENT_ID` | `GITHUB_CLIENT_ID` (GitHub OAuth App client ID) |
| `GH_OAUTH_CLIENT_SECRET` | `GITHUB_CLIENT_SECRET` (GitHub OAuth App client secret) |
| `GITLAB_CLIENT_ID` | `GITLAB_CLIENT_ID` (GitLab OAuth client ID) |
| `HUGGINGFACE_CLIENT_ID` | `HUGGINGFACE_CLIENT_ID` (Hugging Face OAuth client ID) |
| `LINEAR_CLIENT_ID` | `LINEAR_CLIENT_ID` (Linear OAuth client ID) |
| `SENTRY_API_TOKEN` | `SENTRY_API_TOKEN` (Sentry REST API bearer token) |
| `CUSTOM_MCP_BEARER_TOKEN` | `CUSTOM_MCP_BEARER_TOKEN` (Bearer token for custom MCP server) |
| `KEYSTORE_BASE64` | Base64-encoded release upload keystore (`my-upload-key.jks`) |
| `STORE_PASSWORD` | Release keystore store password |
| `KEY_PASSWORD` | Release keystore key password |

## Contributing & Community

- [Contributing Guide](CONTRIBUTING.md)
- [Security Policy](SECURITY.md)
- [Code of Conduct](CODE_OF_CONDUCT.md)
