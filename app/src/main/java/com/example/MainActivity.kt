package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.util.Consumer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ai.configureAppCheck
import com.example.ui.theme.CopilotIdeTheme
import com.example.ui.viewmodel.IdeViewModel
import com.example.ui.workbench.DesktopWorkbenchScreen

class MainActivity : ComponentActivity() {

  private val ideViewModel: IdeViewModel by viewModels { IdeViewModel.factory(this) }

  private val newIntentListener =
    Consumer<Intent> { incomingIntent ->
      handlePossibleOAuthCallback(incomingIntent)
    }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // STEP 1: Configure Firebase App Check with launch intent BEFORE any UI, ViewModels, or Firebase calls
    configureAppCheck(this, intent)

    enableEdgeToEdge()
    addOnNewIntentListener(newIntentListener)
    if (savedInstanceState == null) {
      handlePossibleOAuthCallback(intent)
    }

    setContent {
      val settings by ideViewModel.editorSettings.collectAsStateWithLifecycle()

      LaunchedEffect(ideViewModel) {
        ideViewModel.launchBrowserUri.collect { uri ->
          openBrowserSafely(uri)
        }
      }

      CopilotIdeTheme(darkTheme = settings.darkTheme) {
        DesktopWorkbenchScreen(
          viewModel = ideViewModel,
          onOpenExternalUri = ::openBrowserSafely,
        )
      }
    }
  }

  override fun onDestroy() {
    removeOnNewIntentListener(newIntentListener)
    super.onDestroy()
  }

  private fun handlePossibleOAuthCallback(candidate: Intent?) {
    val data: Uri = candidate?.data ?: return
    if (data.scheme.equals("copilotide", ignoreCase = true) &&
        data.host.equals("oauth", ignoreCase = true)
    ) {
      ideViewModel.onOAuthDeepLinkReceived(data)
    }
  }

  private fun openBrowserSafely(uri: Uri) {
    val scheme = uri.scheme?.lowercase()
    if (scheme != "https" && scheme != "http") return
    runCatching {
      val browserIntent =
        Intent(Intent.ACTION_VIEW, uri).apply {
          addCategory(Intent.CATEGORY_BROWSABLE)
        }
      startActivity(browserIntent)
    }
  }
}
