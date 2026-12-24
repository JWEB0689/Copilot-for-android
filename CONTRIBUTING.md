# Contributing to Copilot IDE

Thank you for contributing to **Copilot IDE (`Copilot-for-android`)**!

## Prerequisites

- **JDK 21** (Temurin recommended)
- **Android SDK** with `platform-tools`, `platforms;android-37.0`, `build-tools;36.0.0`, and `build-tools;37.0.0`
- **Git**

## Local Setup

1. Fork and clone the repository.
2. Create a local `.env` from the example template:
   ```bash
   cp .env.example .env
   ```
   Placeholder defaults work for compiling and running tests; fill in real OAuth client IDs or tokens only if testing live integrations.
3. Generate the local debug keystore expected by `app/build.gradle.kts`:
   ```bash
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
4. Never commit `.env`, `debug.keystore`, `my-upload-key.jks`, API keys, or OAuth secrets.
5. Do not remove or modify the `signingConfigs` assignments in `app/build.gradle.kts`—they are required for AI Studio compatibility.

## Building & Testing

Run both commands before opening a pull request:

```bash
# Assemble debug APK
./gradlew :app:assembleDebug --no-daemon --no-configuration-cache -Pandroid.builder.sdkDownload=true

# Run unit & Robolectric tests
./gradlew :app:testDebugUnitTest --no-daemon --no-configuration-cache
```

On Windows, use `.\gradlew.bat` instead of `./gradlew`.

## Code Style

- Follow the official Kotlin coding conventions (`kotlin.code.style=official`).
- Respect `.editorconfig` settings (UTF-8, LF line endings except `.bat`, 2-space indentation for Kotlin, Gradle KTS, XML, YAML, JSON, and Markdown).
- Keep UI strings in `app/src/main/res/values/strings.xml` and dependencies managed through `gradle/libs.versions.toml`.

## Pull Request Workflow

1. Create a focused branch from `main` (e.g., `fix/...` or `feat/...`).
2. Keep changes minimal and well-scoped.
3. Add or update unit/Robolectric tests in `app/src/test/` when changing behavior.
4. Ensure all GitHub Actions checks (`Build Android APK` and `CodeQL Advanced`) pass.
5. Fill out the pull request template with your changes and verification steps.

## Code of Conduct

All contributors are expected to follow the [Code of Conduct](CODE_OF_CONDUCT.md).
