package com.example.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.KeyboardTab
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ai.CodeSuggestion
import com.example.data.ai.SuggestionKind
import com.example.ui.theme.JetBrainsMonoFamily

/**
 * Desktop-style floating Copilot Ghost Hover Bar + IntelliSense Suggestion Dropdown Overlay.
 * Anchored dynamically near the active caret inside the IDE code editor.
 */
@Composable
fun CodeCompletionOverlay(
  suggestions: List<CodeSuggestion>,
  selectedIndex: Int,
  showDropdownList: Boolean,
  activeProviderLabel: String,
  activeEngineDetail: String,
  onAcceptFull: (Int) -> Unit,
  onAcceptNextWord: () -> Unit,
  onCyclePrev: () -> Unit,
  onCycleNext: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = suggestions.isNotEmpty(),
    enter = fadeIn(),
    exit = fadeOut(),
    modifier = modifier,
  ) {
    Surface(
      shape = RoundedCornerShape(10.dp),
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 8.dp,
      shadowElevation = 12.dp,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier =
        Modifier.widthIn(min = 270.dp, max = 460.dp)
          .testTag("code_completion_overlay"),
    ) {
      Column {
        // Desktop Copilot Ghost Hover Toolbar
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier =
            Modifier.fillMaxWidth()
              .background(MaterialTheme.colorScheme.surfaceVariant)
              .padding(horizontal = 8.dp, vertical = 2.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.AutoAwesome,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = stringResource(R.string.editor_overlay_title),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Box(
              modifier =
                Modifier.clip(RoundedCornerShape(4.dp))
                  .background(MaterialTheme.colorScheme.primaryContainer)
                  .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
              Text(
                text = activeProviderLabel.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }

          Row(verticalAlignment = Alignment.CenterVertically) {
            if (suggestions.size > 1) {
              IconButton(
                onClick = onCyclePrev,
                modifier = Modifier.testTag("completion_prev_button"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                  contentDescription = stringResource(R.string.editor_prev_suggestion),
                  modifier = Modifier.size(18.dp),
                )
              }
              Text(
                text = "${selectedIndex + 1}/${suggestions.size}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              IconButton(
                onClick = onCycleNext,
                modifier = Modifier.testTag("completion_next_button"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                  contentDescription = stringResource(R.string.editor_next_suggestion),
                  modifier = Modifier.size(18.dp),
                )
              }
            }

            IconButton(
              onClick = onDismiss,
              modifier = Modifier.testTag("completion_dismiss_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.editor_dismiss_completion),
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }

        // Quick Accept Action Strip (Tab = Full, Ctrl+Right = Next Word)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
          Surface(
            onClick = { onAcceptFull(selectedIndex) },
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.testTag("accept_full_completion_button"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.KeyboardTab,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "${stringResource(R.string.editor_accept_full)} (Tab)",
                style = MaterialTheme.typography.labelLarge,
              )
            }
          }

          Surface(
            onClick = onAcceptNextWord,
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.testTag("accept_word_completion_button"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
              Text(
                text = "+ ${stringResource(R.string.editor_accept_word)} (Ctrl+→)",
                style = MaterialTheme.typography.labelLarge,
              )
            }
          }
        }

        // Desktop IntelliSense / Copilot Multi-Candidate Suggestion Dropdown
        if (showDropdownList) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(max = 190.dp)
                .verticalScroll(rememberScrollState())
                .testTag("suggestion_dropdown_list")
          ) {
            suggestions.forEachIndexed { index, item ->
              val isSelected = index == selectedIndex
              val rowBg =
                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                else MaterialTheme.colorScheme.surface
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .background(rowBg)
                    .clickable { onAcceptFull(index) }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("suggestion_item_$index"),
              ) {
                SuggestionKindIcon(kind = item.kind)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = item.insertText.trim().replace("\n", " ↵ "),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${item.detail} • ${item.sourceTag}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                  modifier =
                    Modifier.clip(RoundedCornerShape(4.dp))
                      .background(MaterialTheme.colorScheme.surfaceVariant)
                      .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                  Text(
                    text = item.kind.badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
          }
        }

        // Live Gemini AI Logic status strip
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
              .padding(horizontal = 10.dp, vertical = 6.dp)
              .testTag("gemini_ai_status_banner"),
        ) {
          Icon(
            imageVector = Icons.Filled.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(14.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = activeEngineDetail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun SuggestionKindIcon(kind: SuggestionKind) {
  val (icon, tint) =
    when (kind) {
      SuggestionKind.COPILOT_INLINE -> Icons.Filled.AutoAwesome to MaterialTheme.colorScheme.primary
      SuggestionKind.MCP_CONTEXT -> Icons.Filled.Hub to MaterialTheme.colorScheme.tertiary
      SuggestionKind.FUNCTION_TEMPLATE -> Icons.Filled.Functions to MaterialTheme.colorScheme.secondary
      SuggestionKind.SNIPPET_BLOCK -> Icons.Filled.DataObject to MaterialTheme.colorScheme.primary
    }
  Icon(
    imageVector = icon,
    contentDescription = kind.badge,
    tint = tint,
    modifier = Modifier.size(17.dp),
  )
}
