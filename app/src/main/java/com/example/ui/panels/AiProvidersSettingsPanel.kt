package com.example.ui.panels

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.AiProviderType
import com.example.data.ai.ProviderRuntimeConfig
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalIdeSyntaxColors

@Composable
fun AiProvidersSettingsPanel(
  runtimeConfig: ProviderRuntimeConfig,
  isVerifyingProvider: Boolean,
  isGitHubSignedIn: Boolean,
  onSaveAndActivateProvider: (AiProviderType, String, String, String) -> Unit,
  onClearProviderKey: (AiProviderType) -> Unit,
  modifier: Modifier = Modifier,
) {
  val syntaxColors = LocalIdeSyntaxColors.current
  var expandedProviderId by rememberSaveable(runtimeConfig.provider.id) {
    mutableStateOf(runtimeConfig.provider.id)
  }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  val filteredProviders =
    AiProviderType.entries.filter { p ->
      searchQuery.isBlank() ||
        p.displayName.contains(searchQuery.trim(), ignoreCase = true) ||
        p.shortName.contains(searchQuery.trim(), ignoreCase = true) ||
        p.description.contains(searchQuery.trim(), ignoreCase = true)
    }

  LazyColumn(
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier =
      modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.surface)
        .padding(12.dp)
        .testTag("ai_providers_settings_panel"),
  ) {
    // Header & Active Engine Summary
    item {
      Text(
        text = stringResource(R.string.byok_panel_title),
        style = MaterialTheme.typography.titleMedium,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = stringResource(R.string.byok_panel_subtitle),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(10.dp))

      Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(10.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "ACTIVE ENGINE • ${runtimeConfig.provider.shortName.uppercase()}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = runtimeConfig.modelId,
              fontFamily = JetBrainsMonoFamily,
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
          Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = "Android Keystore AES-256",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        label = { Text("Filter AI Providers (Google, Kilo, OpenRouter, Claude, OpenAI…)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("ai_provider_filter_input"),
      )
    }

    // Provider Cards
    items(filteredProviders, key = { it.id }) { provider ->
      val isActive = runtimeConfig.provider == provider
      val isExpanded = expandedProviderId == provider.id
      val savedMaskedKey = runtimeConfig.maskedKeysByProvider[provider]

      ProviderConfigCard(
        provider = provider,
        isActive = isActive,
        isExpanded = isExpanded,
        isVerifying = isVerifyingProvider && isExpanded,
        savedMaskedKey = savedMaskedKey,
        isGitHubSignedIn = isGitHubSignedIn,
        initialModel =
          if (isActive) runtimeConfig.modelId else provider.defaultModel,
        initialCustomUrl = runtimeConfig.customBaseUrl,
        syntaxConnectedColor = syntaxColors.connectedBadge,
        syntaxConnectedBg = syntaxColors.connectedBadgeBg,
        onExpandClick = { expandedProviderId = provider.id },
        onActivate = { modelInput, baseUrlInput, apiKeyInput ->
          onSaveAndActivateProvider(provider, modelInput, baseUrlInput, apiKeyInput)
        },
        onClearKey = { onClearProviderKey(provider) },
      )
    }
  }
}

@Composable
private fun ProviderConfigCard(
  provider: AiProviderType,
  isActive: Boolean,
  isExpanded: Boolean,
  isVerifying: Boolean,
  savedMaskedKey: String?,
  isGitHubSignedIn: Boolean,
  initialModel: String,
  initialCustomUrl: String,
  syntaxConnectedColor: androidx.compose.ui.graphics.Color,
  syntaxConnectedBg: androidx.compose.ui.graphics.Color,
  onExpandClick: () -> Unit,
  onActivate: (String, String, String) -> Unit,
  onClearKey: () -> Unit,
) {
  var modelInput by rememberSaveable(provider.id, isActive) { mutableStateOf(initialModel) }
  var baseUrlInput by rememberSaveable(provider.id) {
    mutableStateOf(
      if (provider == AiProviderType.CUSTOM_OPENAI) initialCustomUrl else provider.defaultBaseUrl
    )
  }
  var keyInput by rememberSaveable(provider.id) { mutableStateOf("") }
  var showRawKey by rememberSaveable(provider.id) { mutableStateOf(false) }

  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    border =
      BorderStroke(
        width = if (isActive) 1.5.dp else 1.dp,
        color =
          if (isActive) syntaxConnectedColor
          else MaterialTheme.colorScheme.outline,
      ),
    modifier = Modifier.fillMaxWidth().testTag("ai_provider_card_${provider.id}"),
  ) {
    Column {
      // Clickable Card Header
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier =
          Modifier.fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onExpandClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector =
              if (isActive) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
            contentDescription = provider.displayName,
            tint =
              if (isActive) syntaxConnectedColor
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = provider.displayName,
              style = MaterialTheme.typography.titleSmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                when {
                  provider == AiProviderType.FIREBASE_GEMINI -> "Zero-key • App Check Attested"
                  !savedMaskedKey.isNullOrBlank() -> "Key saved: $savedMaskedKey"
                  provider == AiProviderType.GITHUB_MODELS && isGitHubSignedIn ->
                    "Ready via GitHub OAuth session (or custom PAT)"
                  else -> "BYOK API Key"
                },
              style = MaterialTheme.typography.labelSmall,
              color =
                if (isActive || !savedMaskedKey.isNullOrBlank()) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        if (isActive) {
          Box(
            modifier =
              Modifier.clip(RoundedCornerShape(5.dp))
                .background(syntaxConnectedBg)
                .padding(horizontal = 6.dp, vertical = 3.dp)
          ) {
            Text(
              text = "ACTIVE",
              style = MaterialTheme.typography.labelSmall,
              color = syntaxConnectedColor,
            )
          }
        }
      }

      if (isExpanded) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        Column(modifier = Modifier.padding(12.dp)) {
          Text(
            text = provider.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          // Preset Model Chips
          if (provider.presetModels.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier =
                Modifier.fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
            ) {
              provider.presetModels.forEach { presetModel ->
                val selected = modelInput.trim() == presetModel
                Surface(
                  onClick = { modelInput = presetModel },
                  shape = RoundedCornerShape(8.dp),
                  color =
                    if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surface,
                  border =
                    BorderStroke(
                      1.dp,
                      if (selected) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                    ),
                ) {
                  Text(
                    text = presetModel,
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color =
                      if (selected) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                  )
                }
              }
            }
          }

          // Custom OpenAI-Compatible Gateway Presets + Base URL Input
          if (provider == AiProviderType.CUSTOM_OPENAI) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier =
                Modifier.fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
            ) {
              val gatewayPresets =
                listOf(
                  "Together AI" to ("https://api.together.xyz/v1" to "Qwen/Qwen2.5-Coder-32B-Instruct"),
                  "Mistral AI" to ("https://api.mistral.ai/v1" to "codestral-latest"),
                  "xAI Grok" to ("https://api.x.ai/v1" to "grok-2-latest"),
                  "Fireworks" to ("https://api.fireworks.ai/inference/v1" to "accounts/fireworks/models/qwen2p5-coder-32b-instruct"),
                  "Perplexity" to ("https://api.perplexity.ai" to "sonar-pro"),
                )
              gatewayPresets.forEach { (gwName, urlAndModel) ->
                Surface(
                  onClick = {
                    baseUrlInput = urlAndModel.first
                    modelInput = urlAndModel.second
                  },
                  shape = RoundedCornerShape(8.dp),
                  color = MaterialTheme.colorScheme.surface,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                ) {
                  Text(
                    text = gwName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                  )
                }
              }
            }

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
              value = baseUrlInput,
              onValueChange = { baseUrlInput = it },
              label = { Text("HTTPS OpenAI-Compatible Base URL") },
              placeholder = { Text("https://api.together.xyz/v1") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("custom_provider_base_url_input"),
            )
          }

          // Model ID Input
          if (provider != AiProviderType.FIREBASE_GEMINI) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
              value = modelInput,
              onValueChange = { modelInput = it },
              label = { Text("Model ID") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("provider_model_input_${provider.id}"),
            )
          }

          // Encrypted BYOK API Key Input
          if (provider != AiProviderType.FIREBASE_GEMINI) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
              value = keyInput,
              onValueChange = { keyInput = it },
              label = {
                Text(
                  if (!savedMaskedKey.isNullOrBlank()) {
                    "Replace Saved Key ($savedMaskedKey)"
                  } else {
                    "API Key (Encrypted in Android Keystore)"
                  }
                )
              },
              placeholder = { Text(provider.keyPlaceholder) },
              singleLine = true,
              visualTransformation =
                if (showRawKey) VisualTransformation.None else PasswordVisualTransformation(),
              leadingIcon = {
                Icon(
                  imageVector = Icons.Filled.Key,
                  contentDescription = null,
                  modifier = Modifier.size(17.dp),
                )
              },
              trailingIcon = {
                IconButton(onClick = { showRawKey = !showRawKey }) {
                  Icon(
                    imageVector =
                      if (showRawKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription =
                      if (showRawKey) "Hide API key" else "Reveal API key",
                    modifier = Modifier.size(18.dp),
                  )
                }
              },
              modifier = Modifier.fillMaxWidth().testTag("provider_api_key_input_${provider.id}"),
            )
          }

          Spacer(modifier = Modifier.height(10.dp))
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Button(
              onClick = {
                onActivate(modelInput.trim(), baseUrlInput.trim(), keyInput.trim())
                keyInput = ""
              },
              enabled = !isVerifying,
              modifier = Modifier.weight(1f).testTag("activate_provider_button_${provider.id}"),
            ) {
              if (isVerifying) {
                CircularProgressIndicator(
                  modifier = Modifier.size(16.dp),
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(modifier = Modifier.width(8.dp))
              }
              Text(
                text =
                  if (provider == AiProviderType.FIREBASE_GEMINI) {
                    stringResource(R.string.byok_activate_builtin)
                  } else {
                    stringResource(R.string.byok_activate_verify)
                  }
              )
            }

            if (!savedMaskedKey.isNullOrBlank()) {
              OutlinedButton(
                onClick = onClearKey,
                modifier = Modifier.testTag("clear_provider_key_${provider.id}"),
              ) {
                Icon(
                  imageVector = Icons.Filled.DeleteOutline,
                  contentDescription = stringResource(R.string.byok_clear_key),
                  modifier = Modifier.size(17.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}
