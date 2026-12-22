package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.KeyboardTab
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ai.CodeSuggestion
import com.example.data.local.EditorSettings
import com.example.data.local.IdeFileEntity
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalIdeSyntaxColors
import kotlin.math.roundToInt

@Composable
fun DesktopCodeEditorPane(
  openTabs: List<IdeFileEntity>,
  activeFile: IdeFileEntity?,
  editorValue: TextFieldValue,
  isDirty: Boolean,
  editorSettings: EditorSettings,
  suggestions: List<CodeSuggestion>,
  selectedSuggestionIndex: Int,
  isCompleting: Boolean,
  aiErrorMessage: String?,
  activeProviderLabel: String,
  activeEngineDetail: String,
  onDismissAiError: () -> Unit,
  onSelectTab: (IdeFileEntity) -> Unit,
  onCloseTab: (IdeFileEntity) -> Unit,
  onNewFileClick: () -> Unit,
  onSaveClick: () -> Unit,
  onCommitGitHubClick: () -> Unit,
  onEditorValueChange: (TextFieldValue) -> Unit,
  onTriggerSuggest: () -> Unit,
  onToggleGhostText: (Boolean) -> Unit,
  onToggleDropdown: (Boolean) -> Unit,
  onAcceptFull: (Int) -> Unit,
  onAcceptWord: () -> Unit,
  onCyclePrev: () -> Unit,
  onCycleNext: () -> Unit,
  onDismissSuggestions: () -> Unit,
  onInsertSymbol: (String, Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val syntaxColors = LocalIdeSyntaxColors.current
  val density = LocalDensity.current
  val verticalScrollState = rememberScrollState()
  var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

  val activeGhostText =
    if (editorSettings.autoGhostText || suggestions.isNotEmpty()) {
      suggestions.getOrNull(selectedSuggestionIndex)?.insertText.orEmpty()
    } else {
      ""
    }

  val visualTransformation =
    remember(
      activeFile?.language,
      syntaxColors,
      editorValue.selection.end,
      activeGhostText,
    ) {
      SyntaxAndGhostTransformation(
        language = activeFile?.language ?: "Kotlin",
        syntaxColors = syntaxColors,
        cursorOffset = editorValue.selection.end,
        ghostText = activeGhostText,
      )
    }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(syntaxColors.editorBackground)
  ) {
    // 1. Desktop Editor Tab Bar
    DesktopTabStrip(
      tabs = openTabs,
      activeFileId = activeFile?.id,
      isDirty = isDirty,
      onSelectTab = onSelectTab,
      onCloseTab = onCloseTab,
      onNewFileClick = onNewFileClick,
    )

    // 2. Desktop Breadcrumbs & Inline Copilot Controls Strip
    DesktopBreadcrumbToolbar(
      activeFile = activeFile,
      editorSettings = editorSettings,
      isCompleting = isCompleting,
      onToggleGhostText = onToggleGhostText,
      onToggleDropdown = onToggleDropdown,
      onTriggerSuggest = onTriggerSuggest,
      onSaveClick = onSaveClick,
      onCommitGitHubClick = onCommitGitHubClick,
    )

    if (!aiErrorMessage.isNullOrBlank()) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier =
          Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("editor_ai_error_banner"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Filled.ErrorOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = aiErrorMessage,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(onClick = onDismissAiError) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(R.string.editor_dismiss_completion),
            tint = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

    // 3. Main Desktop Monospace Code Editor + Line Gutter + Floating Completion Overlay
    BoxWithConstraints(
      modifier =
        Modifier.weight(1f)
          .fillMaxWidth()
          .background(syntaxColors.editorBackground)
    ) {
      val containerWidthPx = with(density) { maxWidth.toPx() }
      val containerHeightPx = with(density) { maxHeight.toPx() }
      val gutterWidth = 46.dp
      val gutterWidthPx = with(density) { gutterWidth.toPx() }

      val lineCount = remember(editorValue.text) { editorValue.text.count { it == '\n' } + 1 }
      val activeLineIndex =
        remember(editorValue.text, editorValue.selection.end) {
          val safe = editorValue.selection.end.coerceIn(0, editorValue.text.length)
          editorValue.text.substring(0, safe).count { it == '\n' }
        }
      val lineHeightSp = (editorSettings.fontSizeSp + 7).sp

      Row(
        modifier =
          Modifier.fillMaxSize()
            .verticalScroll(verticalScrollState)
            .padding(bottom = 120.dp)
      ) {
        // Line Number Gutter
        Column(
          horizontalAlignment = Alignment.End,
          modifier =
            Modifier.width(gutterWidth)
              .background(syntaxColors.gutterBackground)
              .padding(top = 12.dp, bottom = 12.dp, end = 8.dp),
        ) {
          for (i in 0 until lineCount) {
            val isCurrent = i == activeLineIndex
            Text(
              text = "${i + 1}",
              fontFamily = JetBrainsMonoFamily,
              fontSize = editorSettings.fontSizeSp.sp,
              lineHeight = lineHeightSp,
              fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
              color =
                if (isCurrent) MaterialTheme.colorScheme.primary
                else syntaxColors.gutterText,
              textAlign = TextAlign.End,
            )
          }
        }

        // Code Editor Canvas
        Box(
          modifier =
            Modifier.weight(1f)
              .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
          BasicTextField(
            value = editorValue,
            onValueChange = onEditorValueChange,
            textStyle =
              TextStyle(
                fontFamily = JetBrainsMonoFamily,
                fontSize = editorSettings.fontSizeSp.sp,
                lineHeight = lineHeightSp,
                color = MaterialTheme.colorScheme.onSurface,
              ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            visualTransformation = visualTransformation,
            onTextLayout = { result -> textLayoutResult = result },
            modifier =
              Modifier.fillMaxWidth()
                .height((lineCount * (editorSettings.fontSizeSp + 9) + 140).dp)
                .testTag("ide_code_editor_input"),
          )
        }
      }

      // 4. Floating Code Completion Overlay positioned at the active caret coordinates
      if (suggestions.isNotEmpty()) {
        val cursorRect =
          remember(textLayoutResult, editorValue.selection.end) {
            val layout = textLayoutResult
            if (layout != null) {
              val safeOffset =
                editorValue.selection.end.coerceIn(0, layout.layoutInput.text.length)
              runCatching { layout.getCursorRect(safeOffset) }.getOrNull()
            } else {
              null
            }
          } ?: Rect(0f, 24f, 0f, 48f)

        val rawX = gutterWidthPx + cursorRect.left
        val rawYBelow =
          cursorRect.bottom - verticalScrollState.value + with(density) { 18.dp.toPx() }
        val overlayMaxWidthPx = with(density) { 340.dp.toPx() }
        val overlayEstHeightPx =
          with(density) { (if (editorSettings.suggestionDropdown) 270.dp else 120.dp).toPx() }

        val clampedX =
          rawX
            .coerceAtLeast(with(density) { 8.dp.toPx() })
            .coerceAtMost((containerWidthPx - overlayMaxWidthPx).coerceAtLeast(16f))

        val clampedY =
          if (rawYBelow + overlayEstHeightPx > containerHeightPx && containerHeightPx > overlayEstHeightPx + 40f) {
            (cursorRect.top - verticalScrollState.value - overlayEstHeightPx + with(density) { 8.dp.toPx() })
              .coerceAtLeast(with(density) { 8.dp.toPx() })
          } else {
            rawYBelow.coerceIn(
              with(density) { 8.dp.toPx() },
              (containerHeightPx - with(density) { 96.dp.toPx() }).coerceAtLeast(16f),
            )
          }

        CodeCompletionOverlay(
          suggestions = suggestions,
          selectedIndex = selectedSuggestionIndex,
          showDropdownList = editorSettings.suggestionDropdown,
          activeProviderLabel = activeProviderLabel,
          activeEngineDetail = activeEngineDetail,
          onAcceptFull = onAcceptFull,
          onAcceptNextWord = onAcceptWord,
          onCyclePrev = onCyclePrev,
          onCycleNext = onCycleNext,
          onDismiss = onDismissSuggestions,
          modifier =
            Modifier.offset {
              IntOffset(clampedX.roundToInt(), clampedY.roundToInt())
            },
        )
      }
    }

    // 5. Desktop Quick-Key & Touch Completion Toolbar
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    EditorSymbolAndCompletionBar(
      hasActiveSuggestion = suggestions.isNotEmpty(),
      onAcceptFull = { onAcceptFull(selectedSuggestionIndex) },
      onAcceptWord = onAcceptWord,
      onTriggerSuggest = onTriggerSuggest,
      onInsertSymbol = onInsertSymbol,
    )
  }
}

@Composable
private fun DesktopTabStrip(
  tabs: List<IdeFileEntity>,
  activeFileId: Long?,
  isDirty: Boolean,
  onSelectTab: (IdeFileEntity) -> Unit,
  onCloseTab: (IdeFileEntity) -> Unit,
  onNewFileClick: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface)
        .horizontalScroll(rememberScrollState()),
  ) {
    tabs.forEach { file ->
      val selected = file.id == activeFileId
      val tabBg =
        if (selected) LocalIdeSyntaxColors.current.editorBackground
        else MaterialTheme.colorScheme.surface

      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .background(tabBg)
            .clickable { onSelectTab(file) }
            .padding(start = 12.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
            .testTag("editor_tab_${file.fileName}"),
      ) {
        LanguageBadge(language = file.language)
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = file.fileName,
          style = MaterialTheme.typography.labelMedium,
          color =
            if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
        )
        if (selected && isDirty) {
          Spacer(modifier = Modifier.width(5.dp))
          Box(
            modifier =
              Modifier.size(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
          )
        }
        IconButton(
          onClick = { onCloseTab(file) },
          modifier = Modifier.testTag("close_tab_${file.fileName}"),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(R.string.cd_close_tab),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
          )
        }
      }
    }

    IconButton(
      onClick = onNewFileClick,
      modifier = Modifier.testTag("new_file_tab_button"),
    ) {
      Icon(
        imageVector = Icons.Filled.Add,
        contentDescription = stringResource(R.string.editor_new_file),
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
private fun DesktopBreadcrumbToolbar(
  activeFile: IdeFileEntity?,
  editorSettings: EditorSettings,
  isCompleting: Boolean,
  onToggleGhostText: (Boolean) -> Unit,
  onToggleDropdown: (Boolean) -> Unit,
  onTriggerSuggest: () -> Unit,
  onSaveClick: () -> Unit,
  onCommitGitHubClick: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier =
      Modifier.fillMaxWidth()
        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 10.dp, vertical = 2.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        text = activeFile?.repoOrigin ?: "workspace",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Icon(
        imageVector = Icons.Filled.ChevronRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = activeFile?.fileName ?: "Untitled.kt",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Spacer(modifier = Modifier.width(12.dp))

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      FilterChip(
        selected = editorSettings.autoGhostText,
        onClick = { onToggleGhostText(!editorSettings.autoGhostText) },
        label = {
          Text(
            text = stringResource(R.string.editor_ghost_toggle),
            style = MaterialTheme.typography.labelSmall,
          )
        },
        modifier = Modifier.testTag("toggle_ghost_text_chip"),
      )

      FilterChip(
        selected = editorSettings.suggestionDropdown,
        onClick = { onToggleDropdown(!editorSettings.suggestionDropdown) },
        label = {
          Text(
            text = stringResource(R.string.editor_dropdown_toggle),
            style = MaterialTheme.typography.labelSmall,
          )
        },
        modifier = Modifier.testTag("toggle_dropdown_chip"),
      )

      Surface(
        onClick = onTriggerSuggest,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        modifier = Modifier.testTag("manual_suggest_button"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
          if (isCompleting) {
            CircularProgressIndicator(
              modifier = Modifier.size(13.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.primary,
            )
          } else {
            Icon(
              imageVector = Icons.Filled.AutoAwesome,
              contentDescription = null,
              modifier = Modifier.size(14.dp),
            )
          }
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = stringResource(R.string.editor_trigger_completion),
            style = MaterialTheme.typography.labelSmall,
          )
        }
      }

      if (activeFile?.isGitHubBacked == true) {
        Surface(
          onClick = onCommitGitHubClick,
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.tertiaryContainer,
          contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
          modifier = Modifier.testTag("commit_github_file_button"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.CloudUpload,
              contentDescription = null,
              modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = stringResource(R.string.editor_commit_github),
              style = MaterialTheme.typography.labelSmall,
            )
          }
        }
      }

      IconButton(
        onClick = onSaveClick,
        modifier = Modifier.testTag("save_file_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Save,
          contentDescription = stringResource(R.string.editor_save_file),
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
private fun EditorSymbolAndCompletionBar(
  hasActiveSuggestion: Boolean,
  onAcceptFull: () -> Unit,
  onAcceptWord: () -> Unit,
  onTriggerSuggest: () -> Unit,
  onInsertSymbol: (String, Int) -> Unit,
) {
  val symbols =
    remember {
      listOf(
        "    " to ("Tab" to 0),
        "{}" to ("{ }" to 1),
        "()" to ("( )" to 1),
        "[]" to ("[ ]" to 1),
        " -> " to ("->" to 0),
        " = " to ("=" to 0),
        ": " to (":" to 0),
        "\"\"" to ("\" \"" to 1),
        "." to ("." to 0),
        ";" to (";" to 0),
      )
    }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    modifier =
      Modifier.fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface)
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 8.dp, vertical = 4.dp),
  ) {
    if (hasActiveSuggestion) {
      Surface(
        onClick = onAcceptFull,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.testTag("keybar_accept_tab_button"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.KeyboardTab,
            contentDescription = null,
            modifier = Modifier.size(15.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = "Accept Ghost",
            style = MaterialTheme.typography.labelMedium,
          )
        }
      }

      Surface(
        onClick = onAcceptWord,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.testTag("keybar_accept_word_button"),
      ) {
        Text(
          text = "+Word",
          style = MaterialTheme.typography.labelMedium,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
        )
      }
    } else {
      Surface(
        onClick = onTriggerSuggest,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.testTag("keybar_trigger_suggest_button"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.AutoAwesome,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = "Copilot",
            style = MaterialTheme.typography.labelMedium,
          )
        }
      }
    }

    symbols.forEach { (insertText, labelAndBacktrack) ->
      val (label, backtrack) = labelAndBacktrack
      Surface(
        onClick = { onInsertSymbol(insertText, backtrack) },
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.testTag("symbol_key_$label"),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
          Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
          )
        }
      }
    }
  }
}

@Composable
fun LanguageBadge(language: String) {
  val shortTag =
    when (language.lowercase()) {
      "kotlin" -> "KT"
      "typescript" -> "TS"
      "javascript" -> "JS"
      "python" -> "PY"
      "yaml" -> "YML"
      "json" -> "{}"
      else -> "TXT"
    }
  val syntaxColors = LocalIdeSyntaxColors.current
  val badgeTint =
    when (shortTag) {
      "KT" -> syntaxColors.keyword
      "TS", "JS" -> syntaxColors.typeReference
      "YML" -> syntaxColors.annotation
      "{}" -> syntaxColors.stringLiteral
      else -> MaterialTheme.colorScheme.primary
    }
  Text(
    text = shortTag,
    fontFamily = JetBrainsMonoFamily,
    fontSize = 10.sp,
    fontWeight = FontWeight.Bold,
    color = badgeTint,
  )
}
