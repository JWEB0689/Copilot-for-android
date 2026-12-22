package com.example.ui.workbench

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MenuOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ai.AiProviderType
import com.example.ui.editor.DesktopCodeEditorPane
import com.example.ui.panels.AiProvidersSettingsPanel
import com.example.ui.panels.CopilotAssistantPanel
import com.example.ui.panels.GitHubOAuthAndReposPanel
import com.example.ui.panels.McpAndApiServicesPanel
import com.example.ui.panels.WorkspaceExplorerPanel
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalIdeSyntaxColors
import com.example.ui.viewmodel.DesktopSidebarTab
import com.example.ui.viewmodel.IdeViewModel

@Composable
fun DesktopWorkbenchScreen(
  viewModel: IdeViewModel,
  onOpenExternalUri: (Uri) -> Unit,
) {
  val files by viewModel.files.collectAsStateWithLifecycle()
  val services by viewModel.services.collectAsStateWithLifecycle()
  val gitHubSession by viewModel.gitHubSession.collectAsStateWithLifecycle()
  val editorSettings by viewModel.editorSettings.collectAsStateWithLifecycle()
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  var showCreateFileDialog by rememberSaveable { mutableStateOf(false) }
  var showCommitDialog by rememberSaveable { mutableStateOf(false) }

  val openTabs = remember(files) { files.filter { it.isOpenTab }.ifEmpty { files.take(1) } }
  val activeFile = remember(files, uiState.activeFileId) {
    files.firstOrNull { it.id == uiState.activeFileId } ?: openTabs.firstOrNull()
  }
  val connectedCount = remember(services) { services.count { it.isConnected } }

  val (cursorLine, cursorCol) =
    remember(uiState.editorValue.text, uiState.editorValue.selection.end) {
      val text = uiState.editorValue.text
      val pos = uiState.editorValue.selection.end.coerceIn(0, text.length)
      val before = text.substring(0, pos)
      val line = before.count { it == '\n' } + 1
      val col = pos - (before.lastIndexOf('\n') + 1) + 1
      line to col
    }

  BoxWithConstraints(
    modifier =
      Modifier.fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .imePadding()
  ) {
    val isDesktopWide = maxWidth >= 680.dp

    // Handle system Back button when Command Palette or compact sidebar overlay is open
    BackHandler(
      enabled = uiState.isCommandPaletteOpen || (!isDesktopWide && uiState.isSidebarOpen)
    ) {
      if (uiState.isCommandPaletteOpen) {
        viewModel.setCommandPaletteOpen(false)
      } else {
        viewModel.setSidebarOpen(false)
      }
    }

    Column(modifier = Modifier.fillMaxSize()) {
      // 1. Desktop Title & Command Center Bar
      DesktopTitleBar(
        activeFileName = activeFile?.fileName ?: "Copilot IDE",
        isDarkTheme = editorSettings.darkTheme,
        isSidebarOpen = uiState.isSidebarOpen,
        isOutputOpen = uiState.isBottomOutputOpen,
        onToggleSidebar = { viewModel.setSidebarOpen(!uiState.isSidebarOpen) },
        onOpenCommandPalette = { viewModel.setCommandPaletteOpen(true) },
        onToggleOutput = viewModel::toggleBottomOutputPanel,
        onToggleTheme = viewModel::toggleIdeTheme,
      )

      // Optional Status Toast Banner
      AnimatedVisibility(visible = !uiState.statusBannerMessage.isNullOrBlank()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier =
            Modifier.fillMaxWidth()
              .background(MaterialTheme.colorScheme.primaryContainer)
              .padding(horizontal = 12.dp, vertical = 4.dp)
              .testTag("workbench_status_banner"),
        ) {
          Text(
            text = uiState.statusBannerMessage.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = viewModel::clearStatusBanner) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = stringResource(R.string.editor_dismiss_completion),
              modifier = Modifier.size(16.dp),
            )
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

      // 2. Main Desktop Workbench Area: Left Activity Bar + Side Panel + Code Editor
      Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
        // Left Slim Vertical Activity Bar (Desktop VS Code / JetBrains Rail)
        DesktopActivityRail(
          activeTab = uiState.activeSidebarTab,
          isSidebarOpen = uiState.isSidebarOpen,
          isGitHubAuthed = gitHubSession.isAuthenticated,
          connectedMcpCount = connectedCount,
          hasCustomAiOrSavedKeys =
            uiState.providerConfig.provider != AiProviderType.FIREBASE_GEMINI ||
              uiState.providerConfig.maskedKeysByProvider.isNotEmpty(),
          onSelectTab = viewModel::selectSidebarTab,
        )

        VerticalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))

        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
          if (isDesktopWide) {
            // Side-by-side persistent desktop split layout on wide screens / landscape
            Row(modifier = Modifier.fillMaxSize()) {
              if (uiState.isSidebarOpen) {
                Box(
                  modifier = Modifier.width(310.dp).fillMaxHeight()
                ) {
                  ActiveSidebarContent(
                    viewModel = viewModel,
                    activeFileName = activeFile?.fileName ?: "Workspace",
                    onNewFileClick = { showCreateFileDialog = true },
                    onOpenExternalUri = onOpenExternalUri,
                    onFileOpenedCompactClose = {},
                  )
                }
                VerticalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
              }

              Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                EditorAndOutputColumn(
                  viewModel = viewModel,
                  openTabs = openTabs,
                  activeFile = activeFile,
                  onNewFileClick = { showCreateFileDialog = true },
                  onCommitGitHubClick = { showCommitDialog = true },
                )
              }
            }
          } else {
            // Compact portrait mobile layout: Editor always mounted underneath, Side Panel slides over cleanly
            EditorAndOutputColumn(
              viewModel = viewModel,
              openTabs = openTabs,
              activeFile = activeFile,
              onNewFileClick = { showCreateFileDialog = true },
              onCommitGitHubClick = { showCommitDialog = true },
            )

            if (uiState.isSidebarOpen) {
              Row(modifier = Modifier.fillMaxSize()) {
                Surface(
                  tonalElevation = 6.dp,
                  shadowElevation = 14.dp,
                  modifier =
                    Modifier.fillMaxWidth(0.88f)
                      .fillMaxHeight(),
                ) {
                  ActiveSidebarContent(
                    viewModel = viewModel,
                    activeFileName = activeFile?.fileName ?: "Workspace",
                    onNewFileClick = { showCreateFileDialog = true },
                    onOpenExternalUri = onOpenExternalUri,
                    onFileOpenedCompactClose = { viewModel.setSidebarOpen(false) },
                  )
                }
                // Scrim area to tap and focus right back on the desktop editor
                Box(
                  modifier =
                    Modifier.weight(1f)
                      .fillMaxHeight()
                      .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.42f))
                      .clickable { viewModel.setSidebarOpen(false) }
                )
              }
            }
          }
        }
      }

      // 3. Desktop Bottom Status Bar
      DesktopBottomStatusBar(
        gitHubLogin = gitHubSession.login.takeIf { gitHubSession.isAuthenticated },
        connectedMcpCount = connectedCount,
        cursorLine = cursorLine,
        cursorCol = cursorCol,
        language = activeFile?.language ?: "Kotlin",
        providerStatusBadge = uiState.providerConfig.statusBarBadge,
        isAiBusy =
          uiState.isCompleting || uiState.isAssistantThinking || uiState.isVerifyingProvider,
        hasAiError = !uiState.aiErrorMessage.isNullOrBlank(),
        onGitHubStatusClick = {
          viewModel.selectSidebarTab(DesktopSidebarTab.GITHUB)
          viewModel.setSidebarOpen(true)
        },
        onMcpStatusClick = {
          viewModel.selectSidebarTab(DesktopSidebarTab.MCP_APIS)
          viewModel.setSidebarOpen(true)
        },
        onCopilotStatusClick = {
          viewModel.selectSidebarTab(DesktopSidebarTab.AI_PROVIDERS)
          viewModel.setSidebarOpen(true)
        },
      )
    }

    // 4. Desktop Command Palette Modal (> Ctrl+Shift+P)
    if (uiState.isCommandPaletteOpen) {
      CommandPaletteModal(
        onDismiss = { viewModel.setCommandPaletteOpen(false) },
        onRunCommand = { action ->
          viewModel.setCommandPaletteOpen(false)
          action()
        },
        commands =
          listOf(
            "AI Models: Switch Provider & Enter API Keys (Google, Kilo, OpenRouter, Claude, OpenAI)" to {
              viewModel.selectSidebarTab(DesktopSidebarTab.AI_PROVIDERS)
              viewModel.setSidebarOpen(true)
            },
            "Copilot: Trigger Inline Ghost Suggestion" to {
              viewModel.setSidebarOpen(false)
              viewModel.triggerManualCompletion()
            },
            "GitHub: Sign in with OAuth 2.0 (PKCE)" to {
              viewModel.selectSidebarTab(DesktopSidebarTab.GITHUB)
              viewModel.setSidebarOpen(true)
              viewModel.startOAuthBrowserSignIn("github")
            },
            "GitHub: Sign in via Device Code Flow (RFC 8628)" to {
              viewModel.selectSidebarTab(DesktopSidebarTab.GITHUB)
              viewModel.setSidebarOpen(true)
              viewModel.startGitHubDeviceCodeSignIn()
            },
            "GitHub Actions: View & Dispatch Android APK Workflows" to {
              viewModel.selectSidebarTab(DesktopSidebarTab.GITHUB)
              viewModel.setSidebarOpen(true)
              viewModel.loadGitHubRepositories()
            },
            "MCP & APIs: Open Service Connectors Registry" to {
              viewModel.selectSidebarTab(DesktopSidebarTab.MCP_APIS)
              viewModel.setSidebarOpen(true)
            },
            "File: New Workspace File" to { showCreateFileDialog = true },
            "View: Toggle Integrated Output Console" to viewModel::toggleBottomOutputPanel,
            "Preferences: Toggle Dark / Light IDE Theme" to viewModel::toggleIdeTheme,
          ),
      )
    }

    // 5. New File Modal
    if (showCreateFileDialog) {
      CreateWorkspaceFileDialog(
        onDismiss = { showCreateFileDialog = false },
        onCreate = { name ->
          showCreateFileDialog = false
          viewModel.createNewWorkspaceFile(name)
          if (!isDesktopWide) viewModel.setSidebarOpen(false)
        },
      )
    }

    // 6. Commit & Push to GitHub Modal
    if (showCommitDialog && activeFile != null) {
      CommitToGitHubDialog(
        filePath = activeFile.remotePath.ifBlank { activeFile.fileName },
        onDismiss = { showCommitDialog = false },
        onCommit = { msg ->
          showCommitDialog = false
          viewModel.commitActiveFileToGitHub(msg)
        },
      )
    }
  }
}

@Composable
private fun ActiveSidebarContent(
  viewModel: IdeViewModel,
  activeFileName: String,
  onNewFileClick: () -> Unit,
  onOpenExternalUri: (Uri) -> Unit,
  onFileOpenedCompactClose: () -> Unit,
) {
  val files by viewModel.files.collectAsStateWithLifecycle()
  val services by viewModel.services.collectAsStateWithLifecycle()
  val gitHubSession by viewModel.gitHubSession.collectAsStateWithLifecycle()
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  when (uiState.activeSidebarTab) {
    DesktopSidebarTab.EXPLORER ->
      WorkspaceExplorerPanel(
        files = files,
        activeFileId = uiState.activeFileId,
        onSelectFile = { file ->
          viewModel.selectFile(file)
          onFileOpenedCompactClose()
        },
        onNewFileClick = onNewFileClick,
        onDeleteFile = viewModel::deleteWorkspaceFile,
      )
    DesktopSidebarTab.GITHUB ->
      GitHubOAuthAndReposPanel(
        session = gitHubSession,
        isLoading = uiState.isGitHubLoading,
        activeDeviceFlow = uiState.activeDeviceFlow,
        publicHandleInput = uiState.publicHandleInput,
        repositories = uiState.repositories,
        selectedRepo = uiState.selectedRepo,
        currentRepoPath = uiState.currentRepoPath,
        repoEntries = uiState.repoEntries,
        repoWorkflows = uiState.repoWorkflows,
        repoWorkflowRuns = uiState.repoWorkflowRuns,
        onStartBrowserOAuth = { viewModel.startOAuthBrowserSignIn("github") },
        onStartLoopbackOAuth = viewModel::startGitHubLoopbackOAuthSignIn,
        onStartDeviceFlow = viewModel::startGitHubDeviceCodeSignIn,
        onCancelDeviceFlow = viewModel::cancelGitHubDeviceFlow,
        onOpenVerificationUri = onOpenExternalUri,
        onSignOut = {
          services.firstOrNull { it.serviceId == "github" }?.let(viewModel::disconnectService)
        },
        onPublicHandleChange = viewModel::updatePublicHandleInput,
        onLoadRepositories = viewModel::loadGitHubRepositories,
        onSelectRepo = { repo -> viewModel.openRepositoryTree(repo) },
        onNavigateRepoEntry = { entry ->
          if (entry.type == "dir") {
            uiState.selectedRepo?.let { repo -> viewModel.openRepositoryTree(repo, entry.path) }
          } else {
            viewModel.importGitHubFileIntoIde(entry)
            onFileOpenedCompactClose()
          }
        },
        onNavigateBackRepo = viewModel::navigateBackInRepo,
        onDispatchWorkflow = viewModel::dispatchGitHubApkWorkflow,
      )
    DesktopSidebarTab.MCP_APIS ->
      McpAndApiServicesPanel(
        services = services,
        busyServiceId = uiState.busyServiceId,
        onConnectService = viewModel::connectServiceOrVerify,
        onDisconnectService = viewModel::disconnectService,
        onRegisterCustomMcp = viewModel::registerCustomMcpEndpoint,
      )
    DesktopSidebarTab.COPILOT_CHAT ->
      CopilotAssistantPanel(
        messages = uiState.chatMessages,
        isThinking = uiState.isAssistantThinking,
        activeFileName = activeFileName,
        activeProviderShortName = uiState.providerConfig.provider.shortName,
        activeModelId = uiState.providerConfig.modelId,
        aiErrorMessage = uiState.aiErrorMessage,
        onOpenProviderSettings = {
          viewModel.selectSidebarTab(DesktopSidebarTab.AI_PROVIDERS)
          viewModel.setSidebarOpen(true)
        },
        onSendPrompt = viewModel::sendAssistantPrompt,
        onInsertSnippet = { snippet ->
          viewModel.insertAssistantSnippetIntoEditor(snippet)
          onFileOpenedCompactClose()
        },
      )
    DesktopSidebarTab.AI_PROVIDERS ->
      AiProvidersSettingsPanel(
        runtimeConfig = uiState.providerConfig,
        isVerifyingProvider = uiState.isVerifyingProvider,
        isGitHubSignedIn = gitHubSession.isAuthenticated,
        onSaveAndActivateProvider = viewModel::saveAndActivateAiProvider,
        onClearProviderKey = viewModel::clearAiProviderKey,
      )
  }
}

@Composable
private fun EditorAndOutputColumn(
  viewModel: IdeViewModel,
  openTabs: List<com.example.data.local.IdeFileEntity>,
  activeFile: com.example.data.local.IdeFileEntity?,
  onNewFileClick: () -> Unit,
  onCommitGitHubClick: () -> Unit,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val editorSettings by viewModel.editorSettings.collectAsStateWithLifecycle()
  val syntaxColors = LocalIdeSyntaxColors.current
  val engineSummary =
    remember(uiState.providerConfig) {
      if (uiState.providerConfig.provider == AiProviderType.FIREBASE_GEMINI) {
        "Gemini Live — Powered by Firebase AI Logic (App Check attested)"
      } else {
        "${uiState.providerConfig.provider.displayName} • ${uiState.providerConfig.modelId}"
      }
    }

  Column(modifier = Modifier.fillMaxSize()) {
    DesktopCodeEditorPane(
      openTabs = openTabs,
      activeFile = activeFile,
      editorValue = uiState.editorValue,
      isDirty = uiState.isDirty,
      editorSettings = editorSettings,
      suggestions = uiState.suggestions,
      selectedSuggestionIndex = uiState.selectedSuggestionIndex,
      isCompleting = uiState.isCompleting,
      aiErrorMessage = uiState.aiErrorMessage,
      activeProviderLabel = uiState.providerConfig.provider.shortName,
      activeEngineDetail = engineSummary,
      onDismissAiError = viewModel::clearAiError,
      onSelectTab = viewModel::selectFile,
      onCloseTab = viewModel::closeFileTab,
      onNewFileClick = onNewFileClick,
      onSaveClick = viewModel::saveActiveFileImmediately,
      onCommitGitHubClick = onCommitGitHubClick,
      onEditorValueChange = viewModel::onEditorValueChange,
      onTriggerSuggest = viewModel::triggerManualCompletion,
      onToggleGhostText = viewModel::setAutoGhostText,
      onToggleDropdown = viewModel::setSuggestionDropdown,
      onAcceptFull = viewModel::acceptFullCompletion,
      onAcceptWord = viewModel::acceptNextWordCompletion,
      onCyclePrev = { viewModel.cycleSuggestion(-1) },
      onCycleNext = { viewModel.cycleSuggestion(1) },
      onDismissSuggestions = viewModel::dismissSuggestions,
      onInsertSymbol = viewModel::insertSymbolSnippet,
      modifier = Modifier.weight(1f),
    )

    // Integrated Desktop Output / CI Console Drawer
    if (uiState.isBottomOutputOpen) {
      HorizontalDivider(color = MaterialTheme.colorScheme.outline)
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .height(145.dp)
            .background(syntaxColors.gutterBackground)
            .testTag("integrated_output_console")
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier =
            Modifier.fillMaxWidth()
              .background(MaterialTheme.colorScheme.surface)
              .padding(horizontal = 12.dp, vertical = 2.dp),
        ) {
          Text(
            text = "OUTPUT • COPILOT & GITHUB ACTIONS LOG",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
          IconButton(onClick = viewModel::toggleBottomOutputPanel) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = "Close output console",
              modifier = Modifier.size(16.dp),
            )
          }
        }
        LazyColumn(
          modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
          items(uiState.outputConsoleLines) { logLine ->
            Text(
              text = logLine,
              fontFamily = JetBrainsMonoFamily,
              fontSize = 11.sp,
              lineHeight = 16.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DesktopTitleBar(
  activeFileName: String,
  isDarkTheme: Boolean,
  isSidebarOpen: Boolean,
  isOutputOpen: Boolean,
  onToggleSidebar: () -> Unit,
  onOpenCommandPalette: () -> Unit,
  onToggleOutput: () -> Unit,
  onToggleTheme: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    modifier =
      Modifier.fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface)
        .windowInsetsPadding(WindowInsets.statusBars)
        .padding(horizontal = 8.dp, vertical = 4.dp),
  ) {
    IconButton(
      onClick = onToggleSidebar,
      modifier = Modifier.testTag("toggle_sidebar_button"),
    ) {
      Icon(
        imageVector = Icons.Filled.MenuOpen,
        contentDescription = "Toggle Sidebar",
        tint =
          if (isSidebarOpen) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    // Desktop Command Center Search Bar (> Command Palette)
    Surface(
      onClick = onOpenCommandPalette,
      shape = RoundedCornerShape(8.dp),
      color = MaterialTheme.colorScheme.surfaceVariant,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
      modifier = Modifier.weight(1f).testTag("command_palette_trigger"),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Search,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(15.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "$activeFileName — Commands (⌘P)",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    IconButton(
      onClick = onToggleOutput,
      modifier = Modifier.testTag("toggle_output_console_button"),
    ) {
      Icon(
        imageVector = Icons.Filled.Terminal,
        contentDescription = "Toggle Integrated Output",
        tint =
          if (isOutputOpen) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    IconButton(
      onClick = onToggleTheme,
      modifier = Modifier.testTag("toggle_theme_button"),
    ) {
      Icon(
        imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
        contentDescription = "Toggle Dark/Light Theme",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun DesktopActivityRail(
  activeTab: DesktopSidebarTab,
  isSidebarOpen: Boolean,
  isGitHubAuthed: Boolean,
  connectedMcpCount: Int,
  hasCustomAiOrSavedKeys: Boolean,
  onSelectTab: (DesktopSidebarTab) -> Unit,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp),
    modifier =
      Modifier.width(54.dp)
        .fillMaxHeight()
        .background(MaterialTheme.colorScheme.surface)
        .padding(vertical = 8.dp)
        .testTag("desktop_activity_rail"),
  ) {
    ActivityRailItem(
      icon = Icons.Filled.FolderCopy,
      label = stringResource(R.string.nav_editor),
      selected = isSidebarOpen && activeTab == DesktopSidebarTab.EXPLORER,
      badgeDot = false,
      testTag = "rail_explorer",
      onClick = { onSelectTab(DesktopSidebarTab.EXPLORER) },
    )
    ActivityRailItem(
      icon = Icons.Filled.AccountTree,
      label = stringResource(R.string.nav_repos),
      selected = isSidebarOpen && activeTab == DesktopSidebarTab.GITHUB,
      badgeDot = isGitHubAuthed,
      testTag = "rail_github",
      onClick = { onSelectTab(DesktopSidebarTab.GITHUB) },
    )
    ActivityRailItem(
      icon = Icons.Filled.Hub,
      label = stringResource(R.string.nav_mcp_services),
      selected = isSidebarOpen && activeTab == DesktopSidebarTab.MCP_APIS,
      badgeDot = connectedMcpCount > 0,
      testTag = "rail_mcp_apis",
      onClick = { onSelectTab(DesktopSidebarTab.MCP_APIS) },
    )
    ActivityRailItem(
      icon = Icons.Filled.AutoAwesome,
      label = stringResource(R.string.nav_assistant),
      selected = isSidebarOpen && activeTab == DesktopSidebarTab.COPILOT_CHAT,
      badgeDot = false,
      testTag = "rail_copilot_chat",
      onClick = { onSelectTab(DesktopSidebarTab.COPILOT_CHAT) },
    )
    ActivityRailItem(
      icon = Icons.Filled.Key,
      label = stringResource(R.string.nav_ai_providers),
      selected = isSidebarOpen && activeTab == DesktopSidebarTab.AI_PROVIDERS,
      badgeDot = hasCustomAiOrSavedKeys,
      testTag = "rail_ai_providers",
      onClick = { onSelectTab(DesktopSidebarTab.AI_PROVIDERS) },
    )
  }
}

@Composable
private fun ActivityRailItem(
  icon: ImageVector,
  label: String,
  selected: Boolean,
  badgeDot: Boolean,
  testTag: String,
  onClick: () -> Unit,
) {
  val syntaxColors = LocalIdeSyntaxColors.current
  Box(contentAlignment = Alignment.Center) {
    if (selected) {
      Box(
        modifier =
          Modifier.align(Alignment.CenterStart)
            .width(3.dp)
            .height(26.dp)
            .background(MaterialTheme.colorScheme.primary)
      )
    }
    IconButton(
      onClick = onClick,
      modifier = Modifier.testTag(testTag),
    ) {
      Box {
        Icon(
          imageVector = icon,
          contentDescription = label,
          tint =
            if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(22.dp),
        )
        if (badgeDot) {
          Box(
            modifier =
              Modifier.size(8.dp)
                .align(Alignment.TopEnd)
                .clip(CircleShape)
                .background(syntaxColors.connectedBadge)
          )
        }
      }
    }
  }
}

@Composable
private fun DesktopBottomStatusBar(
  gitHubLogin: String?,
  connectedMcpCount: Int,
  cursorLine: Int,
  cursorCol: Int,
  language: String,
  providerStatusBadge: String,
  isAiBusy: Boolean,
  hasAiError: Boolean,
  onGitHubStatusClick: () -> Unit,
  onMcpStatusClick: () -> Unit,
  onCopilotStatusClick: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier =
      Modifier.fillMaxWidth()
        .background(MaterialTheme.colorScheme.primaryContainer)
        .windowInsetsPadding(WindowInsets.navigationBars)
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 8.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      StatusBarClickableItem(
        text = if (gitHubLogin != null) "⎇ @$gitHubLogin" else "⎇ GitHub: Sign In",
        onClick = onGitHubStatusClick,
        testTag = "status_bar_github",
      )
      StatusBarClickableItem(
        text = "⚡ $connectedMcpCount MCP/APIs",
        onClick = onMcpStatusClick,
        testTag = "status_bar_mcp",
      )
    }

    Spacer(modifier = Modifier.width(12.dp))

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = stringResource(R.string.editor_cursor_status, cursorLine, cursorCol, language),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
      )
      val copilotLabel =
        when {
          isAiBusy -> "✦ Copilot: Thinking…"
          hasAiError -> "✦ Copilot: AI Error"
          else -> "✦ Copilot: $providerStatusBadge"
        }
      StatusBarClickableItem(
        text = copilotLabel,
        onClick = onCopilotStatusClick,
        testTag = "status_bar_copilot",
      )
    }
  }
}

@Composable
private fun StatusBarClickableItem(
  text: String,
  onClick: () -> Unit,
  testTag: String,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(6.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 6.dp)
        .testTag(testTag),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onPrimaryContainer,
    )
  }
}

@Composable
private fun CommandPaletteModal(
  commands: List<Pair<String, () -> Unit>>,
  onDismiss: () -> Unit,
  onRunCommand: (() -> Unit) -> Unit,
) {
  var query by rememberSaveable { mutableStateOf("") }
  val filtered =
    remember(query, commands) {
      if (query.isBlank()) commands
      else commands.filter { it.first.contains(query.trim(), ignoreCase = true) }
    }

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      tonalElevation = 10.dp,
      modifier = Modifier.fillMaxWidth().testTag("command_palette_dialog"),
    ) {
      Column(modifier = Modifier.padding(12.dp)) {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text("> Type a command to run...") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("command_palette_search_input"),
        )
        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(modifier = Modifier.height(260.dp)) {
          items(filtered) { (title, action) ->
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(8.dp))
                  .clickable { onRunCommand(action) }
                  .padding(horizontal = 10.dp, vertical = 12.dp),
            ) {
              Text(
                text = "> $title",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CreateWorkspaceFileDialog(
  onDismiss: () -> Unit,
  onCreate: (String) -> Unit,
) {
  var fileName by rememberSaveable { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.editor_create_file_title)) },
    text = {
      OutlinedTextField(
        value = fileName,
        onValueChange = { fileName = it },
        label = { Text(stringResource(R.string.editor_file_name_label)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("new_file_name_input"),
      )
    },
    confirmButton = {
      TextButton(
        onClick = { onCreate(fileName) },
        modifier = Modifier.testTag("confirm_create_file_button"),
      ) {
        Text(stringResource(R.string.editor_create_action))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.editor_cancel_action))
      }
    },
  )
}

@Composable
private fun CommitToGitHubDialog(
  filePath: String,
  onDismiss: () -> Unit,
  onCommit: (String) -> Unit,
) {
  var message by rememberSaveable { mutableStateOf("Update $filePath via Copilot IDE") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.editor_commit_dialog_title)) },
    text = {
      OutlinedTextField(
        value = message,
        onValueChange = { message = it },
        label = { Text(stringResource(R.string.editor_commit_msg_label)) },
        modifier = Modifier.fillMaxWidth().testTag("commit_message_input"),
      )
    },
    confirmButton = {
      TextButton(
        onClick = { onCommit(message) },
        modifier = Modifier.testTag("confirm_commit_github_button"),
      ) {
        Text(stringResource(R.string.editor_commit_github))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.editor_cancel_action))
      }
    },
  )
}
