package com.example

import android.content.Context
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ApplicationProvider
import com.example.data.network.OAuthPkceHelper
import com.example.ui.editor.SyntaxAndGhostTransformation
import com.example.ui.theme.DarkIdeSyntaxColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `app name matches Copilot IDE`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("Copilot IDE", context.getString(R.string.app_name))
  }

  @Test
  fun `inline ghost text visual transformation maintains valid monotonic offset mapping`() {
    val original = "fun compute() {\n    val x = \n}"
    val ghost = "42 // [Sample]"
    val cursor = original.indexOf("= ") + 2
    val transformation =
      SyntaxAndGhostTransformation(
        language = "Kotlin",
        syntaxColors = DarkIdeSyntaxColors,
        cursorOffset = cursor,
        ghostText = ghost,
      )
    val transformed = transformation.filter(AnnotatedString(original))
    assertEquals(original.length + ghost.length, transformed.text.length)

    var prevMapped = -1
    for (i in 0..original.length) {
      val mapped = transformed.offsetMapping.originalToTransformed(i)
      assertTrue("Mapping must be non-decreasing at $i", mapped >= prevMapped)
      assertTrue("Mapped offset must be in bounds", mapped in 0..transformed.text.length)
      prevMapped = mapped
    }

    var prevOrig = -1
    for (j in 0..transformed.text.length) {
      val orig = transformed.offsetMapping.transformedToOriginal(j)
      assertTrue("Reverse mapping must be non-decreasing at $j", orig >= prevOrig)
      assertTrue("Reverse offset must be in bounds", orig in 0..original.length)
      prevOrig = orig
    }
  }

  @Test
  fun `pkce and remote mcp url validation enforce security boundaries`() {
    val verifier = OAuthPkceHelper.generateCodeVerifier()
    val challenge = OAuthPkceHelper.computeCodeChallengeS256(verifier)
    assertTrue(verifier.length >= 43)
    assertTrue(challenge.isNotBlank() && challenge != verifier)

    assertTrue(OAuthPkceHelper.validateHttpsMcpEndpoint("https://huggingface.co/mcp").isSuccess)
    assertFalse(OAuthPkceHelper.validateHttpsMcpEndpoint("http://huggingface.co/mcp").isSuccess)
    assertFalse(OAuthPkceHelper.validateHttpsMcpEndpoint("https://127.0.0.1:8080/mcp").isSuccess)
    assertFalse(OAuthPkceHelper.validateHttpsMcpEndpoint("https://169.254.169.254/latest").isSuccess)
    assertFalse(OAuthPkceHelper.validateHttpsMcpEndpoint("https://192.168.1.15/mcp").isSuccess)
  }

  @Test
  fun `configureAppCheck stores debug secret synchronously from launch intent`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val testToken = "test-debug-token-98765"
    val launchIntent =
      android.content.Intent().apply {
        putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", testToken)
      }
    com.example.data.ai.configureAppCheck(context, launchIntent)

    val persistenceKey = com.google.firebase.FirebaseApp.getInstance().persistenceKey
    val prefs =
      context.getSharedPreferences(
        "com.google.firebase.appcheck.debug.store.$persistenceKey",
        Context.MODE_PRIVATE,
      )
    assertEquals(testToken, prefs.getString("com.google.firebase.appcheck.debug.DEBUG_SECRET", null))
  }

  @Test
  fun `multi-provider BYOK catalog and keystore vault round-trip and mask keys`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val vault = com.example.data.ai.AndroidKeystoreSecretVault(context)

    val providerIds = com.example.data.ai.AiProviderType.entries.map { it.id }.toSet()
    assertTrue(providerIds.containsAll(setOf("firebase_gemini", "google_ai_byok", "kilo_code", "openrouter", "anthropic", "openai", "github_models")))

    vault.saveApiKey(com.example.data.ai.AiProviderType.KILO_CODE, "kilo_live_secret_key_9988")
    assertEquals("kilo_live_secret_key_9988", vault.getApiKey(com.example.data.ai.AiProviderType.KILO_CODE))

    val masked = vault.getMaskedKeysMap()[com.example.data.ai.AiProviderType.KILO_CODE].orEmpty()
    assertTrue(masked.contains("••••"))
    assertFalse(masked.contains("live_secret"))

    vault.clearApiKey(com.example.data.ai.AiProviderType.KILO_CODE)
    assertEquals("", vault.getApiKey(com.example.data.ai.AiProviderType.KILO_CODE))
  }
}
