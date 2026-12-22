package com.example.ui.panels

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.IdeFileEntity
import com.example.ui.editor.LanguageBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalIdeSyntaxColors
import com.example.ui.viewmodel.ChatTurn

@Composable
fun WorkspaceExplorerPanel(
  files: List<IdeFileEntity>,
  activeFileId: Long?,
  onSelectFile: (IdeFileEntity) -> Unit,
  onNewFileClick: () -> Unit,
  onDeleteFile: (IdeFileEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  val openEditors = files.filter { it.isOpenTab }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.surface)
        .testTag("workspace_explorer_panel")
  ) {
    // Workspace Hero Banner Header
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(92.dp)
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_copilot_hero_1797897046957),
        contentDescription = stringResource(R.string.cd_hero_banner),
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors =
                  listOf(
                    Color.Black.copy(alpha = 0.25f),
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                  )
              )
            )
      )
      Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier =
          Modifier.fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "EXPLORER",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = "GitHub-Copilot-Android",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(
          onClick = onNewFileClick,
          modifier = Modifier.testTag("explorer_new_file_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = stringResource(R.string.editor_new_file),
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
    ) {
      item {
        SectionHeaderLabel(title = "OPEN EDITORS (${openEditors.size})")
      }
      items(openEditors, key = { "open_${it.id}" }) { file ->
        ExplorerFileRow(
          file = file,
          isSelected = file.id == activeFileId,
          showDelete = false,
          onClick = { onSelectFile(file) },
          onDelete = { onDeleteFile(file) },
        )
      }

      item {
        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        SectionHeaderLabel(title = "WORKSPACE FILES (${files.size})")
      }

      items(files, key = { "tree_${it.id}" }) { file ->
        ExplorerFileRow(
          file = file,
          isSelected = file.id == activeFileId,
          showDelete = files.size > 1,
          onClick = { onSelectFile(file) },
          onDelete = { onDeleteFile(file) },
        )
      }
    }
  }
}

@Composable
private fun SectionHeaderLabel(title: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
  ) {
    Icon(
      imageVector = Icons.Filled.FolderOpen,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(14.dp),
    )
    Spacer(modifier = Modifier.width(6.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun ExplorerFileRow(
  file: IdeFileEntity,
  isSelected: Boolean,
  showDelete: Boolean,
  onClick: () -> Unit,
  onDelete: () -> Unit,
) {
  val bg =
    if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
    else Color.Transparent
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .minimumInteractiveComponentSize()
        .background(bg)
        .clickable(onClick = onClick)
        .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
        .testTag("explorer_file_${file.fileName}"),
  ) {
    LanguageBadge(language = file.language)
    Spacer(modifier = Modifier.width(8.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = file.fileName,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = file.repoOrigin,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    if (showDelete) {
      IconButton(
        onClick = onDelete,
        modifier = Modifier.testTag("delete_file_${file.fileName}"),
      ) {
        Icon(
          imageVector = Icons.Filled.DeleteOutline,
          contentDescription = stringResource(R.string.editor_delete_file),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(17.dp),
        )
      }
    }
  }
}

@Composable
fun CopilotAssistantPanel(
  messages: List<ChatTurn>,
  isThinking: Boolean,
  activeFileName: String,
  activeProviderShortName: String,
  activeModelId: String,
  aiErrorMessage: String?,
  onOpenProviderSettings: () -> Unit,
  onSendPrompt: (String) -> Unit,
  onInsertSnippet: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val syntaxColors = LocalIdeSyntaxColors.current
  var promptInput by rememberSaveable { mutableStateOf("") }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.surface)
        .testTag("copilot_assistant_panel")
  ) {
    // Header with clickable Provider / Model Switcher
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.fillMaxWidth()
          .background(MaterialTheme.colorScheme.surfaceVariant)
          .padding(horizontal = 12.dp, vertical = 6.dp),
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
          text = stringResource(R.string.assistant_title),
          style = MaterialTheme.typography.titleSmall,
        )
        Text(
          text = "Context: $activeFileName",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Surface(
        onClick = onOpenProviderSettings,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        modifier = Modifier.testTag("assistant_switch_provider_button"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Key,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(13.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = activeProviderShortName,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }

    // Live AI Engine or Error Status Banner
    if (!aiErrorMessage.isNullOrBlank()) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("assistant_ai_error_banner"),
      ) {
        Icon(
          imageVector = Icons.Filled.ErrorOutline,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onErrorContainer,
          modifier = Modifier.size(15.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = aiErrorMessage,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onErrorContainer,
        )
      }
    } else {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.AutoAwesome,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(14.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "Engine: $activeProviderShortName ($activeModelId) • Tap top-right to switch provider/key",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
      }
    }

    // Quick Slash Prompt Chips
    Row(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
      QuickPromptChip(
        label = stringResource(R.string.assistant_quick_explain),
        onClick = { onSendPrompt("/explain Explain $activeFileName architecture") },
      )
      QuickPromptChip(
        label = stringResource(R.string.assistant_quick_refactor),
        onClick = { onSendPrompt("/refactor Optimize inline completion latency") },
      )
      QuickPromptChip(
        label = stringResource(R.string.assistant_quick_tests),
        onClick = { onSendPrompt("/tests Generate unit tests for $activeFileName") },
      )
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

    // Conversation turns
    LazyColumn(
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier =
        Modifier.weight(1f)
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      items(messages, key = { it.id }) { turn ->
        val cardColor =
          when {
            turn.isError -> MaterialTheme.colorScheme.errorContainer
            turn.isUser -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceVariant
          }
        val borderColor =
          when {
            turn.isError -> MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
            turn.isUser -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
          }
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = cardColor,
          border = BorderStroke(1.dp, borderColor),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(10.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text =
                  when {
                    turn.isUser -> "You"
                    turn.isError -> "$activeProviderShortName Error"
                    else -> "Copilot • $activeProviderShortName"
                  },
                style = MaterialTheme.typography.labelLarge,
                color =
                  if (turn.isError) MaterialTheme.colorScheme.onErrorContainer
                  else MaterialTheme.colorScheme.primary,
              )
              if (!turn.isUser && !turn.isError) {
                Box(
                  modifier =
                    Modifier.clip(RoundedCornerShape(4.dp))
                      .background(MaterialTheme.colorScheme.primaryContainer)
                      .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                  Text(
                    text = if (turn.isStreaming) "STREAMING" else activeProviderShortName.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = turn.text,
              style = MaterialTheme.typography.bodyMedium,
              color =
                if (turn.isError) MaterialTheme.colorScheme.onErrorContainer
                else MaterialTheme.colorScheme.onSurface,
            )

            if (!turn.codeSnippet.isNullOrBlank()) {
              Spacer(modifier = Modifier.height(8.dp))
              Box(
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(syntaxColors.editorBackground)
                    .padding(10.dp)
              ) {
                Text(
                  text = turn.codeSnippet,
                  fontFamily = JetBrainsMonoFamily,
                  fontSize = 11.sp,
                  lineHeight = 16.sp,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
              Spacer(modifier = Modifier.height(6.dp))
              Surface(
                onClick = { onInsertSnippet(turn.codeSnippet) },
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("insert_assistant_snippet_${turn.id}"),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.SubdirectoryArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = stringResource(R.string.assistant_insert_snippet),
                    style = MaterialTheme.typography.labelLarge,
                  )
                }
              }
            }
          }
        }
      }

      if (isThinking) {
        item {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(8.dp),
          ) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.assistant_thinking_live),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    // Prompt input bar
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.fillMaxWidth()
          .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
          .padding(8.dp),
    ) {
      OutlinedTextField(
        value = promptInput,
        onValueChange = { promptInput = it },
        placeholder = {
          Text(
            text = stringResource(R.string.assistant_prompt_hint),
            style = MaterialTheme.typography.bodySmall,
          )
        },
        maxLines = 3,
        modifier = Modifier.weight(1f).testTag("copilot_chat_input"),
      )
      Spacer(modifier = Modifier.width(6.dp))
      IconButton(
        onClick = {
          if (promptInput.isNotBlank()) {
            onSendPrompt(promptInput)
            promptInput = ""
          }
        },
        modifier = Modifier.testTag("copilot_chat_send_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.Send,
          contentDescription = stringResource(R.string.assistant_send),
          tint = MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}

@Composable
private fun QuickPromptChip(
  label: String,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(8.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.primary,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
    )
  }
}
