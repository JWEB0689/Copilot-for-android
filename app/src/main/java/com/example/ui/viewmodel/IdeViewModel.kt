package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiCompletionRepository
import com.example.data.ai.AiProviderType
import com.example.data.ai.AndroidKeystoreSecretVault
import com.example.data.ai.CodeSuggestion
import com.example.data.ai.CompletionContext
import com.example.data.ai.FirebaseAiCompletionRepository
import com.example.data.ai.MultiProviderAiClient
import com.example.data.ai.ProviderRuntimeConfig
import com.example.data.ai.RoutingAiCompletionRepository
import com.example.data.local.ConnectedServiceEntity
import com.example.data.local.EditorSettings
import com.example.data.local.GitHubAuthSession
import com.example.data.local.IdeDao
import com.example.data.local.IdeDatabase
import com.example.data.local.IdeFileEntity
import com.example.data.local.SessionPreferences
import com.example.data.local.StarterWorkspaceSeed
import com.example.data.network.DeviceFlowSession
import com.example.data.network.GitHubContentDto
import com.example.data.network.GitHubRepoDto
import com.example.data.network.GitHubWorkflowDto
import com.example.data.network.GitHubWorkflowRunDto
import com.example.data.network.LoopbackOAuthServer
import com.example.data.network.McpAndOAuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "IdeViewModel"
private val FENCED_CODE_REGEX = Regex("```(?:[a-zA-Z0-9_+.-]+)?\\s*\\n([\\s\\S]*?)```")

enum class DesktopSidebarTab {
  EXPLORER,
  GITHUB,
  MCP_APIS,
  COPILOT_CHAT,
  AI_PROVIDERS,
}

data class ChatTurn(
  val id: Long,
  val isUser: Boolean,
  val text: String,
  val codeSnippet: String? = null,
  val isStreaming: Boolean = false,
  val isError: Boolean = false,
)

data class IdeWorkbenchState(
  val activeSidebarTab: DesktopSidebarTab = DesktopSidebarTab.EXPLORER,
  val isSidebarOpen: Boolean = true,
  val isBottomOutputOpen: Boolean = false,
  val isCommandPaletteOpen: Boolean = false,
  val activeFileId: Long? = null,
  val editorValue: TextFieldValue = TextFieldValue(""),
  val isDirty: Boolean = false,
  val suggestions: List<CodeSuggestion> = emptyList(),
  val selectedSuggestionIndex: Int = 0,
  val isCompleting: Boolean = false,
  val aiErrorMessage: String? = null,
  val statusBannerMessage: String? = null,
  val outputConsoleLines: List<String> =
    listOf(
      "[IDE] Copilot IDE Workbench initialized (Desktop Layout Engine).",
      "[AI] Firebase AI Logic connected — Live Gemini inline completions & streaming chat active.",
      "[CI] GitHub Actions workflow ready: .github/workflows/build-android-apk.yml",
    ),
  // GitHub OAuth & Repo Browser state
  val isGitHubLoading: Boolean = false,
  val activeDeviceFlow: DeviceFlowSession? = null,
  val publicHandleInput: String = "jweb0689",
  val repositories: List<GitHubRepoDto> = emptyList(),
  val selectedRepo: GitHubRepoDto? = null,
  val currentRepoPath: String = "",
  val repoEntries: List<GitHubContentDto> = emptyList(),
  val repoWorkflows: List<GitHubWorkflowDto> = emptyList(),
  val repoWorkflowRuns: List<GitHubWorkflowRunDto> = emptyList(),
  // MCP & API Services
  val busyServiceId: String? = null,
  // Multi-Provider BYOK AI Configuration
  val providerConfig: ProviderRuntimeConfig = ProviderRuntimeConfig(),
  val isVerifyingProvider: Boolean = false,
  // Copilot Chat Assistant
  val chatMessages: List<ChatTurn> =
    listOf(
      ChatTurn(
        id = 1L,
        isUser = false,
        text =
          "Welcome to Copilot Desktop Workbench. Built-in Gemini Live is ready out of the box, or open the AI Models & Keys icon on the left rail to enter API keys for Google AI, Kilo Code, OpenRouter, Claude, OpenAI, DeepSeek, Groq, and more.",
      )
    ),
  val isAssistantThinking: Boolean = false,
) {
  val activeSuggestion: CodeSuggestion?
    get() = suggestions.getOrNull(selectedSuggestionIndex)
}

class IdeViewModel(
  private val ideDao: IdeDao,
  private val sessionPreferences: SessionPreferences,
  private val mcpAndOAuthRepository: McpAndOAuthRepository,
  private val aiRepository: AiCompletionRepository,
  private val secretVault: AndroidKeystoreSecretVault? = null,
) : ViewModel() {

  val files: StateFlow<List<IdeFileEntity>> =
    ideDao
      .observeAllFiles()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val services: StateFlow<List<ConnectedServiceEntity>> =
    ideDao
      .observeServices()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val gitHubSession: StateFlow<GitHubAuthSession> =
    sessionPreferences
      .gitHubSessionFlow
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GitHubAuthSession())

  val editorSettings: StateFlow<EditorSettings> =
    sessionPreferences
      .editorSettingsFlow
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EditorSettings())

  private val _uiState = MutableStateFlow(IdeWorkbenchState())
  val uiState: StateFlow<IdeWorkbenchState> = _uiState.asStateFlow()

  private val _launchBrowserUri = MutableSharedFlow<Uri>(extraBufferCapacity = 1)
  val launchBrowserUri = _launchBrowserUri.asSharedFlow()

  private var completionJob: Job? = null
  private var autoSaveJob: Job? = null
  private var devicePollJob: Job? = null

  init {
    viewModelScope.launch {
      if (ideDao.countFiles() == 0) {
        ideDao.insertFiles(StarterWorkspaceSeed.defaultFiles())
      }
      if (ideDao.countServices() == 0) {
        ideDao.seedServices(StarterWorkspaceSeed.defaultServices())
      }
    }

    viewModelScope.launch {
      files.collect { allFiles ->
        val currentId = _uiState.value.activeFileId
        if (allFiles.isNotEmpty() && (currentId == null || allFiles.none { it.id == currentId })) {
          val target = allFiles.firstOrNull { it.isOpenTab } ?: allFiles.first()
          selectFileInternal(target)
        }
      }
    }

    viewModelScope.launch {
      editorSettings.collect { prefs ->
        val selectedProvider = AiProviderType.fromId(prefs.activeAiProviderId)
        val selectedModel =
          prefs.activeAiModelId.ifBlank { selectedProvider.defaultModel }
        val maskedMap = secretVault?.getMaskedKeysMap().orEmpty()
        _uiState.update { current ->
          current.copy(
            publicHandleInput =
              if (current.publicHandleInput == "jweb0689" && prefs.lastLookupUsername.isNotBlank()) {
                prefs.lastLookupUsername
              } else {
                current.publicHandleInput
              },
            providerConfig =
              ProviderRuntimeConfig(
                provider = selectedProvider,
                modelId = selectedModel,
                customBaseUrl = prefs.customAiBaseUrl,
                maskedKeysByProvider = maskedMap,
              ),
          )
        }
      }
    }
  }

  private fun appendConsoleLog(line: String) {
    _uiState.update { state ->
      state.copy(outputConsoleLines = (state.outputConsoleLines + line).takeLast(60))
    }
  }

  fun selectSidebarTab(tab: DesktopSidebarTab) {
    _uiState.update { current ->
      val shouldToggleClosed = current.isSidebarOpen && current.activeSidebarTab == tab
      current.copy(
        activeSidebarTab = tab,
        isSidebarOpen = !shouldToggleClosed,
      )
    }
  }

  fun setSidebarOpen(open: Boolean) {
    _uiState.update { it.copy(isSidebarOpen = open) }
  }

  fun toggleBottomOutputPanel() {
    _uiState.update { it.copy(isBottomOutputOpen = !it.isBottomOutputOpen) }
  }

  fun setCommandPaletteOpen(open: Boolean) {
    _uiState.update { it.copy(isCommandPaletteOpen = open) }
  }

  fun clearStatusBanner() {
    _uiState.update { it.copy(statusBannerMessage = null) }
  }

  fun clearAiError() {
    _uiState.update { it.copy(aiErrorMessage = null) }
  }

  fun selectFile(file: IdeFileEntity) {
    saveActiveFileImmediately()
    viewModelScope.launch {
      if (!file.isOpenTab) {
        ideDao.updateFile(file.copy(isOpenTab = true))
      }
      selectFileInternal(file)
    }
  }

  private fun selectFileInternal(file: IdeFileEntity) {
    completionJob?.cancel()
    _uiState.update {
      it.copy(
        activeFileId = file.id,
        editorValue =
          TextFieldValue(
            text = file.content,
            selection = TextRange(file.content.length),
          ),
        isDirty = false,
        suggestions = emptyList(),
        selectedSuggestionIndex = 0,
        isCompleting = false,
      )
    }
  }

  fun closeFileTab(file: IdeFileEntity) {
    viewModelScope.launch {
      val openTabs = files.value.filter { it.isOpenTab }
      if (openTabs.size <= 1) {
        _uiState.update {
          it.copy(statusBannerMessage = "Keep at least one editor tab open in the workbench.")
        }
        return@launch
      }
      ideDao.updateFile(file.copy(isOpenTab = false))
      if (_uiState.value.activeFileId == file.id) {
        val next = openTabs.firstOrNull { it.id != file.id }
        if (next != null) selectFileInternal(next)
      }
    }
  }

  fun createNewWorkspaceFile(rawName: String) {
    val cleanName = rawName.trim().ifBlank { "Untitled.kt" }
    val language = inferLanguageFromFileName(cleanName)
    val starterText =
      when (language) {
        "Kotlin" -> "package com.copilot.workspace\n\n"
        "TypeScript" -> "// $cleanName\nexport "
        "Python" -> "# $cleanName\ndef "
        "YAML" -> "name: Custom Workflow\non: [workflow_dispatch]\n"
        "JSON" -> "{\n  \n}\n"
        else -> ""
      }
    viewModelScope.launch {
      val newId =
        ideDao.insertFile(
          IdeFileEntity(
            fileName = cleanName,
            language = language,
            content = starterText,
            repoOrigin = "workspace/local",
            isOpenTab = true,
          )
        )
      appendConsoleLog("[Workspace] Created $cleanName ($language)")
      val inserted =
        IdeFileEntity(
          id = newId,
          fileName = cleanName,
          language = language,
          content = starterText,
          isOpenTab = true,
        )
      selectFileInternal(inserted)
    }
  }

  fun deleteWorkspaceFile(file: IdeFileEntity) {
    viewModelScope.launch {
      if (files.value.size <= 1) {
        _uiState.update {
          it.copy(statusBannerMessage = "Cannot delete the last remaining file in workspace.")
        }
        return@launch
      }
      ideDao.deleteFileById(file.id)
      appendConsoleLog("[Workspace] Deleted ${file.fileName}")
    }
  }

  fun onEditorValueChange(newValue: TextFieldValue) {
    val previousText = _uiState.value.editorValue.text
    val textChanged = newValue.text != previousText

    _uiState.update {
      it.copy(
        editorValue = newValue,
        isDirty = it.isDirty || textChanged,
        suggestions = if (textChanged) emptyList() else it.suggestions,
        selectedSuggestionIndex = 0,
      )
    }

    if (textChanged) {
      scheduleAutoSave(newValue.text)
      if (editorSettings.value.autoGhostText) {
        requestInlineCompletions(newValue)
      }
    }
  }

  fun triggerManualCompletion() {
    requestInlineCompletions(_uiState.value.editorValue, forceTrigger = true)
  }

  private fun requestInlineCompletions(value: TextFieldValue, forceTrigger: Boolean = false) {
    completionJob?.cancel()
    if (!value.selection.collapsed) return

    val activeFile = files.value.firstOrNull { it.id == _uiState.value.activeFileId } ?: return
    completionJob =
      viewModelScope.launch {
        if (!forceTrigger) delay(450L)
        _uiState.update { it.copy(isCompleting = true, aiErrorMessage = null) }

        val connectedNames =
          services.value.filter { it.isConnected }.map { it.displayName.substringBefore(" ") }
        val context =
          CompletionContext(
            fileName = activeFile.fileName,
            language = activeFile.language,
            fullCode = value.text,
            cursorOffset = value.selection.end,
            connectedServices = connectedNames,
          )

        try {
          val candidates = aiRepository.getInlineCompletions(context)
          _uiState.update {
            it.copy(
              suggestions = candidates,
              selectedSuggestionIndex = 0,
              isCompleting = false,
              aiErrorMessage = null,
            )
          }
        } catch (e: TimeoutCancellationException) {
          Log.e(TAG, "Inline completion timed out", e)
          val activeName = _uiState.value.providerConfig.provider.shortName
          val msg = "$activeName inline completion timed out. Tap Suggest to retry."
          appendConsoleLog("[$activeName Timeout] $msg")
          _uiState.update {
            it.copy(
              isCompleting = false,
              aiErrorMessage = msg,
            )
          }
        } catch (e: CancellationException) {
          _uiState.update { it.copy(isCompleting = false) }
          throw e
        } catch (e: Exception) {
          Log.e(TAG, "Inline completion failed", e)
          val activeName = _uiState.value.providerConfig.provider.shortName
          val msg = e.localizedMessage ?: "$activeName inline completion failed."
          appendConsoleLog("[$activeName Error] $msg")
          _uiState.update {
            it.copy(
              isCompleting = false,
              aiErrorMessage = msg,
            )
          }
        }
      }
  }

  fun acceptFullCompletion(index: Int = _uiState.value.selectedSuggestionIndex) {
    val suggestion = _uiState.value.suggestions.getOrNull(index) ?: return
    insertAtCursor(suggestion.insertText, clearSuggestions = true)
    appendConsoleLog("[Copilot] Accepted inline snippet (${suggestion.kind.badge} • ${suggestion.sourceTag})")
  }

  fun acceptNextWordCompletion() {
    val active = _uiState.value.activeSuggestion ?: return
    val ghost = active.insertText
    if (ghost.isEmpty()) return

    val trimmed = ghost.trimStart()
    val leadingLen = ghost.length - trimmed.length
    val tokenEndInTrimmed =
      trimmed.indexOfFirst { it.isWhitespace() || it in "(){}[];,." }.let { idx ->
        when {
          idx < 0 -> trimmed.length
          idx == 0 -> 1
          else -> idx
        }
      }
    val splitPos = (leadingLen + tokenEndInTrimmed).coerceAtMost(ghost.length)
    val acceptedChunk = ghost.substring(0, splitPos)
    val remainingGhost = ghost.substring(splitPos)

    insertAtCursor(acceptedChunk, clearSuggestions = remainingGhost.isEmpty())
    if (remainingGhost.isNotEmpty()) {
      _uiState.update { state ->
        val updatedList =
          state.suggestions.mapIndexed { idx, item ->
            if (idx == state.selectedSuggestionIndex) item.copy(insertText = remainingGhost)
            else item
          }
        state.copy(suggestions = updatedList)
      }
    }
  }

  fun cycleSuggestion(delta: Int) {
    _uiState.update { state ->
      if (state.suggestions.isEmpty()) state
      else {
        val size = state.suggestions.size
        val next = ((state.selectedSuggestionIndex + delta) % size + size) % size
        state.copy(selectedSuggestionIndex = next)
      }
    }
  }

  fun dismissSuggestions() {
    _uiState.update { it.copy(suggestions = emptyList(), selectedSuggestionIndex = 0) }
  }

  fun insertSymbolSnippet(symbol: String, cursorBacktrack: Int = 0) {
    val current = _uiState.value.editorValue
    val start = current.selection.min.coerceIn(0, current.text.length)
    val end = current.selection.max.coerceIn(0, current.text.length)
    val updatedText = current.text.substring(0, start) + symbol + current.text.substring(end)
    val newCursor = (start + symbol.length - cursorBacktrack).coerceIn(0, updatedText.length)
    onEditorValueChange(TextFieldValue(text = updatedText, selection = TextRange(newCursor)))
  }

  private fun insertAtCursor(snippet: String, clearSuggestions: Boolean) {
    val current = _uiState.value.editorValue
    val cursor = current.selection.end.coerceIn(0, current.text.length)
    val updatedText = current.text.substring(0, cursor) + snippet + current.text.substring(cursor)
    val nextCursor = cursor + snippet.length
    _uiState.update {
      it.copy(
        editorValue = TextFieldValue(text = updatedText, selection = TextRange(nextCursor)),
        isDirty = true,
        suggestions = if (clearSuggestions) emptyList() else it.suggestions,
        selectedSuggestionIndex = if (clearSuggestions) 0 else it.selectedSuggestionIndex,
      )
    }
    scheduleAutoSave(updatedText)
  }

  private fun scheduleAutoSave(latestText: String) {
    val fileId = _uiState.value.activeFileId ?: return
    autoSaveJob?.cancel()
    autoSaveJob =
      viewModelScope.launch {
        delay(450L)
        val existing = files.value.firstOrNull { it.id == fileId } ?: return@launch
        ideDao.updateFile(
          existing.copy(
            content = latestText,
            updatedAt = System.currentTimeMillis(),
          )
        )
        _uiState.update { it.copy(isDirty = false) }
      }
  }

  fun saveActiveFileImmediately() {
    val fileId = _uiState.value.activeFileId ?: return
    val text = _uiState.value.editorValue.text
    viewModelScope.launch {
      val existing = files.value.firstOrNull { it.id == fileId } ?: return@launch
      ideDao.updateFile(
        existing.copy(
          content = text,
          updatedAt = System.currentTimeMillis(),
        )
      )
      _uiState.update { it.copy(isDirty = false) }
    }
  }

  // Settings toggles
  fun setAutoGhostText(enabled: Boolean) {
    viewModelScope.launch { sessionPreferences.setAutoGhostText(enabled) }
  }

  fun setSuggestionDropdown(enabled: Boolean) {
    viewModelScope.launch { sessionPreferences.setSuggestionDropdown(enabled) }
  }

  fun toggleIdeTheme() {
    viewModelScope.launch {
      sessionPreferences.setDarkTheme(!editorSettings.value.darkTheme)
    }
  }

  // OAuth 2.0 PKCE, Loopback 127.0.0.1:48101 & GitHub Device Flow
  fun startOAuthBrowserSignIn(serviceId: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(busyServiceId = serviceId, statusBannerMessage = null) }
      val res = mcpAndOAuthRepository.prepareOAuthAuthorizeUri(serviceId)
      _uiState.update { it.copy(busyServiceId = null) }
      res
        .onSuccess { uri ->
          appendConsoleLog("[OAuth] Launching PKCE S256 browser authorization for $serviceId...")
          _launchBrowserUri.tryEmit(uri)
        }
        .onFailure { err ->
          val msg = err.message ?: "Unable to start OAuth flow."
          appendConsoleLog("[OAuth] $msg")
          _uiState.update { it.copy(statusBannerMessage = msg) }
        }
    }
  }

  fun startGitHubLoopbackOAuthSignIn() {
    viewModelScope.launch {
      _uiState.update { it.copy(isGitHubLoading = true, statusBannerMessage = null) }
      val prep =
        mcpAndOAuthRepository.prepareOAuthAuthorizeUri(
          serviceId = "github",
          redirectUriOverride = LoopbackOAuthServer.LOOPBACK_REDIRECT_URI,
        )
      prep
        .onSuccess { authorizeUri ->
          appendConsoleLog(
            "[GitHub App OAuth] Listening on ${LoopbackOAuthServer.LOOPBACK_REDIRECT_URI} and opening GitHub..."
          )
          launch {
            val callbackRes = LoopbackOAuthServer.awaitSingleLoopbackCallback()
            callbackRes
              .onSuccess { callbackUri ->
                onOAuthDeepLinkReceived(callbackUri)
              }
              .onFailure { err ->
                _uiState.update {
                  it.copy(
                    isGitHubLoading = false,
                    statusBannerMessage =
                      "Loopback OAuth listener ended: ${err.message ?: "timeout"}",
                  )
                }
              }
          }
          _launchBrowserUri.tryEmit(authorizeUri)
        }
        .onFailure { err ->
          val msg = err.message ?: "Unable to start GitHub Loopback OAuth."
          appendConsoleLog("[GitHub OAuth] $msg")
          _uiState.update { it.copy(isGitHubLoading = false, statusBannerMessage = msg) }
        }
    }
  }

  fun onOAuthDeepLinkReceived(uri: Uri) {
    viewModelScope.launch {
      _uiState.update {
        it.copy(isGitHubLoading = true, statusBannerMessage = "Completing OAuth token exchange...")
      }
      val result = mcpAndOAuthRepository.handleOAuthRedirectCallback(uri)
      _uiState.update { it.copy(isGitHubLoading = false) }
      result
        .onSuccess { account ->
          val msg = "Authenticated via OAuth 2.0 PKCE: $account"
          appendConsoleLog("[OAuth] $msg")
          _uiState.update { it.copy(statusBannerMessage = msg) }
          loadGitHubRepositories()
        }
        .onFailure { err ->
          val msg = err.message ?: "OAuth callback failed."
          appendConsoleLog("[OAuth Error] $msg")
          _uiState.update { it.copy(statusBannerMessage = msg) }
        }
    }
  }

  fun startGitHubDeviceCodeSignIn() {
    devicePollJob?.cancel()
    viewModelScope.launch {
      _uiState.update { it.copy(isGitHubLoading = true, statusBannerMessage = null) }
      val res = mcpAndOAuthRepository.startGitHubDeviceFlow()
      _uiState.update { it.copy(isGitHubLoading = false) }
      res
        .onSuccess { session ->
          appendConsoleLog(
            "[GitHub Device Flow] Code ${session.userCode} issued. Waiting for authorization at ${session.verificationUri}"
          )
          _uiState.update { it.copy(activeDeviceFlow = session) }
          devicePollJob =
            viewModelScope.launch {
              val pollRes = mcpAndOAuthRepository.pollGitHubDeviceFlowUntilAuthorized(session)
              _uiState.update { it.copy(activeDeviceFlow = null) }
              pollRes
                .onSuccess { login ->
                  appendConsoleLog("[GitHub OAuth] Signed in as $login via Device Flow.")
                  _uiState.update {
                    it.copy(statusBannerMessage = "Signed into GitHub as $login")
                  }
                  loadGitHubRepositories()
                }
                .onFailure { err ->
                  val msg = err.message ?: "Device Flow ended."
                  appendConsoleLog("[GitHub Device Flow] $msg")
                  _uiState.update { it.copy(statusBannerMessage = msg) }
                }
            }
        }
        .onFailure { err ->
          val msg = err.message ?: "Could not start GitHub Device Flow."
          appendConsoleLog("[GitHub OAuth] $msg")
          _uiState.update { it.copy(statusBannerMessage = msg) }
        }
    }
  }

  fun cancelGitHubDeviceFlow() {
    devicePollJob?.cancel()
    _uiState.update { it.copy(activeDeviceFlow = null) }
  }

  fun updatePublicHandleInput(handle: String) {
    _uiState.update { it.copy(publicHandleInput = handle) }
  }

  fun loadGitHubRepositories() {
    viewModelScope.launch {
      _uiState.update { it.copy(isGitHubLoading = true, statusBannerMessage = null) }
      val res = mcpAndOAuthRepository.fetchRepositories(_uiState.value.publicHandleInput)
      _uiState.update { it.copy(isGitHubLoading = false) }
      res
        .onSuccess { repos ->
          appendConsoleLog("[GitHub API] Loaded ${repos.size} repositories.")
          _uiState.update {
            it.copy(
              repositories = repos,
              selectedRepo = null,
              currentRepoPath = "",
              repoEntries = emptyList(),
            )
          }
        }
        .onFailure { err ->
          val msg = err.message ?: "Failed to load GitHub repositories."
          appendConsoleLog("[GitHub API Error] $msg")
          _uiState.update { it.copy(statusBannerMessage = msg) }
        }
    }
  }

  fun openRepositoryTree(repo: GitHubRepoDto, path: String = "") {
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isGitHubLoading = true,
          selectedRepo = repo,
          currentRepoPath = path,
        )
      }
      val dirRes = mcpAndOAuthRepository.fetchRepoDirectory(repo.owner.login, repo.name, path)
      if (path.isEmpty()) {
        val actionsRes =
          mcpAndOAuthRepository.fetchRepoWorkflowsAndRuns(repo.owner.login, repo.name)
        actionsRes.onSuccess { (workflows, runs) ->
          _uiState.update {
            it.copy(repoWorkflows = workflows, repoWorkflowRuns = runs)
          }
        }
      }
      _uiState.update { it.copy(isGitHubLoading = false) }
      dirRes
        .onSuccess { items ->
          _uiState.update { it.copy(repoEntries = items) }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(statusBannerMessage = err.message ?: "Could not open directory.")
          }
        }
    }
  }

  fun navigateBackInRepo() {
    val state = _uiState.value
    val repo = state.selectedRepo ?: return
    if (state.currentRepoPath.isEmpty()) {
      _uiState.update {
        it.copy(
          selectedRepo = null,
          repoEntries = emptyList(),
          repoWorkflows = emptyList(),
          repoWorkflowRuns = emptyList(),
        )
      }
    } else {
      val parent = state.currentRepoPath.substringBeforeLast('/', missingDelimiterValue = "")
      openRepositoryTree(repo, parent)
    }
  }

  fun importGitHubFileIntoIde(entry: GitHubContentDto) {
    val repo = _uiState.value.selectedRepo ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isGitHubLoading = true) }
      val res = mcpAndOAuthRepository.fetchRepoFileText(repo.owner.login, repo.name, entry.path)
      _uiState.update { it.copy(isGitHubLoading = false) }
      res
        .onSuccess { (name, code, sha) ->
          val lang = inferLanguageFromFileName(name)
          val entity =
            IdeFileEntity(
              fileName = name,
              language = lang,
              content = code,
              repoOrigin = "${repo.fullName}/${entry.path}",
              remoteOwner = repo.owner.login,
              remoteRepo = repo.name,
              remotePath = entry.path,
              remoteSha = sha,
              remoteBranch = repo.defaultBranch,
              isOpenTab = true,
            )
          val id = ideDao.insertFile(entity)
          appendConsoleLog(
            "[GitHub Import] Opened ${repo.fullName}/${entry.path} (sha ${sha.take(7)}) in IDE."
          )
          selectFileInternal(entity.copy(id = id))
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(statusBannerMessage = err.message ?: "Failed to import file from GitHub.")
          }
        }
    }
  }

  fun commitActiveFileToGitHub(commitMessage: String) {
    val activeId = _uiState.value.activeFileId ?: return
    val file = files.value.firstOrNull { it.id == activeId } ?: return
    if (!file.isGitHubBacked) {
      _uiState.update {
        it.copy(
          statusBannerMessage = "Open a file from a GitHub repository first to commit directly."
        )
      }
      return
    }
    val latestCode = _uiState.value.editorValue.text
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isGitHubLoading = true,
          statusBannerMessage = "Pushing commit to ${file.remoteOwner}/${file.remoteRepo}...",
        )
      }
      val res =
        mcpAndOAuthRepository.commitFileToGitHub(
          owner = file.remoteOwner,
          repo = file.remoteRepo,
          path = file.remotePath,
          branch = file.remoteBranch,
          sha = file.remoteSha,
          contentText = latestCode,
          commitMessage = commitMessage,
        )
      _uiState.update { it.copy(isGitHubLoading = false) }
      res
        .onSuccess { newSha ->
          val updatedFile =
            file.copy(
              content = latestCode,
              remoteSha = newSha.ifBlank { file.remoteSha },
              updatedAt = System.currentTimeMillis(),
            )
          ideDao.updateFile(updatedFile)
          val msg =
            "Committed ${file.remotePath} to ${file.remoteOwner}/${file.remoteRepo}@${file.remoteBranch}"
          appendConsoleLog("[GitHub Commit] $msg")
          _uiState.update { it.copy(isDirty = false, statusBannerMessage = msg) }
        }
        .onFailure { err ->
          val msg = err.message ?: "GitHub commit failed."
          appendConsoleLog("[GitHub Commit Error] $msg")
          _uiState.update { it.copy(statusBannerMessage = msg) }
        }
    }
  }

  fun dispatchGitHubApkWorkflow(workflow: GitHubWorkflowDto) {
    val repo = _uiState.value.selectedRepo ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isGitHubLoading = true) }
      val res =
        mcpAndOAuthRepository.triggerWorkflowDispatch(
          owner = repo.owner.login,
          repo = repo.name,
          workflowId = workflow.id,
          branchRef = repo.defaultBranch,
        )
      _uiState.update { it.copy(isGitHubLoading = false) }
      res
        .onSuccess { msg ->
          appendConsoleLog("[GitHub Actions] $msg")
          _uiState.update { it.copy(statusBannerMessage = msg, isBottomOutputOpen = true) }
          openRepositoryTree(repo, _uiState.value.currentRepoPath)
        }
        .onFailure { err ->
          val msg = err.message ?: "Workflow dispatch failed."
          appendConsoleLog("[GitHub Actions] $msg")
          _uiState.update { it.copy(statusBannerMessage = msg) }
        }
    }
  }

  // MCP & API connectors
  fun connectServiceOrVerify(service: ConnectedServiceEntity) {
    if (service.authProtocol == "OAUTH2_PKCE") {
      startOAuthBrowserSignIn(service.serviceId)
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(busyServiceId = service.serviceId, statusBannerMessage = null) }
      val res = mcpAndOAuthRepository.verifyApiOrMcpHandshake(service)
      _uiState.update { it.copy(busyServiceId = null) }
      res
        .onSuccess { summary ->
          appendConsoleLog("[MCP/API] $summary")
          _uiState.update { it.copy(statusBannerMessage = summary) }
        }
        .onFailure { err ->
          val msg = err.message ?: "Connection handshake failed."
          appendConsoleLog("[MCP/API Error] $msg")
          _uiState.update { it.copy(statusBannerMessage = msg) }
        }
    }
  }

  fun registerCustomMcpEndpoint(label: String, url: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(busyServiceId = "custom_mcp", statusBannerMessage = null) }
      val res = mcpAndOAuthRepository.registerAndHandshakeCustomMcp(label, url)
      _uiState.update { it.copy(busyServiceId = null) }
      res
        .onSuccess { msg ->
          appendConsoleLog("[MCP JSON-RPC 2.0] $msg")
          _uiState.update { it.copy(statusBannerMessage = msg) }
        }
        .onFailure { err ->
          val msg = err.message ?: "Remote MCP handshake failed."
          appendConsoleLog("[MCP Error] $msg")
          _uiState.update { it.copy(statusBannerMessage = msg) }
        }
    }
  }

  fun disconnectService(service: ConnectedServiceEntity) {
    viewModelScope.launch {
      mcpAndOAuthRepository.disconnectService(service)
      appendConsoleLog("[Auth] Disconnected ${service.displayName}")
    }
  }

  // Multi-Provider BYOK AI Configuration & Live Verification
  fun saveAndActivateAiProvider(
    provider: AiProviderType,
    modelId: String,
    customBaseUrl: String,
    newApiKey: String,
  ) {
    val resolvedModel = modelId.trim().ifBlank { provider.defaultModel }
    val resolvedCustomUrl =
      if (provider == AiProviderType.CUSTOM_OPENAI) {
        customBaseUrl.trim().ifBlank { provider.defaultBaseUrl }
      } else {
        _uiState.value.providerConfig.customBaseUrl
      }

    viewModelScope.launch {
      if (newApiKey.isNotBlank()) {
        secretVault?.saveApiKey(provider, newApiKey.trim())
      }
      val updatedMasks = secretVault?.getMaskedKeysMap().orEmpty()
      sessionPreferences.saveAiProviderSelection(
        providerId = provider.id,
        modelId = resolvedModel,
        customBaseUrl = resolvedCustomUrl,
      )
      _uiState.update {
        it.copy(
          isVerifyingProvider = true,
          aiErrorMessage = null,
          statusBannerMessage = null,
          providerConfig =
            ProviderRuntimeConfig(
              provider = provider,
              modelId = resolvedModel,
              customBaseUrl = resolvedCustomUrl,
              maskedKeysByProvider = updatedMasks,
            ),
        )
      }

      val verifyResult =
        (aiRepository as? RoutingAiCompletionRepository)?.verifyExternalProvider(
          provider = provider,
          modelId = resolvedModel,
          customBaseUrl = resolvedCustomUrl,
        ) ?: Result.success("${provider.shortName} ($resolvedModel) activated")

      _uiState.update { it.copy(isVerifyingProvider = false) }
      verifyResult
        .onSuccess { summary ->
          appendConsoleLog("[AI Provider] $summary")
          _uiState.update {
            it.copy(
              statusBannerMessage = summary,
              aiErrorMessage = null,
            )
          }
        }
        .onFailure { err ->
          val msg = err.localizedMessage ?: "Provider verification failed."
          appendConsoleLog("[AI Provider Error] $msg")
          _uiState.update {
            it.copy(
              statusBannerMessage = msg,
              aiErrorMessage = msg,
            )
          }
        }
    }
  }

  fun clearAiProviderKey(provider: AiProviderType) {
    secretVault?.clearApiKey(provider)
    val updatedMasks = secretVault?.getMaskedKeysMap().orEmpty()
    appendConsoleLog("[Keystore] Cleared saved API key for ${provider.displayName}")
    _uiState.update {
      it.copy(
        providerConfig = it.providerConfig.copy(maskedKeysByProvider = updatedMasks),
        statusBannerMessage = "Cleared saved API key for ${provider.shortName}.",
      )
    }
  }

  // Copilot Chat Assistant (Live Streaming Gemini AI)
  fun sendAssistantPrompt(prompt: String) {
    val clean = prompt.trim()
    if (clean.isEmpty()) return
    val activeFile = files.value.firstOrNull { it.id == _uiState.value.activeFileId }
    val priorHistory =
      _uiState.value.chatMessages
        .filter { !it.isError && it.id != 1L }
        .map { turn -> turn.isUser to turn.text }

    val now = System.currentTimeMillis()
    val userTurn = ChatTurn(id = now, isUser = true, text = clean)
    val replyTurnId = now + 1L

    _uiState.update {
      it.copy(
        chatMessages = it.chatMessages + userTurn,
        isAssistantThinking = true,
        aiErrorMessage = null,
      )
    }

    viewModelScope.launch {
      val connected = services.value.filter { it.isConnected }.map { it.displayName }
      try {
        val fullReply =
          aiRepository.streamCodeAssistant(
            prompt = clean,
            activeFileName = activeFile?.fileName ?: "Scratchpad.kt",
            activeLanguage = activeFile?.language ?: "Kotlin",
            activeCode = _uiState.value.editorValue.text,
            connectedServices = connected,
            history = priorHistory,
            onPartialText = { partial ->
              _uiState.update { state ->
                val exists = state.chatMessages.any { it.id == replyTurnId }
                val updatedMessages =
                  if (exists) {
                    state.chatMessages.map { turn ->
                      if (turn.id == replyTurnId) turn.copy(text = partial, isStreaming = true)
                      else turn
                    }
                  } else {
                    state.chatMessages +
                      ChatTurn(
                        id = replyTurnId,
                        isUser = false,
                        text = partial,
                        isStreaming = true,
                      )
                  }
                state.copy(
                  chatMessages = updatedMessages,
                  // Transition out of Loading spinner once first non-empty text chunk arrives
                  isAssistantThinking = false,
                )
              }
            },
          )

        val extractedSnippet =
          FENCED_CODE_REGEX.find(fullReply)?.groupValues?.getOrNull(1)?.trim()?.takeIf {
            it.isNotEmpty()
          }

        _uiState.update { state ->
          val exists = state.chatMessages.any { it.id == replyTurnId }
          val finalized =
            ChatTurn(
              id = replyTurnId,
              isUser = false,
              text = fullReply,
              codeSnippet = extractedSnippet,
              isStreaming = false,
            )
          val updatedMessages =
            if (exists) {
              state.chatMessages.map { if (it.id == replyTurnId) finalized else it }
            } else {
              state.chatMessages + finalized
            }
          state.copy(
            chatMessages = updatedMessages,
            isAssistantThinking = false,
          )
        }
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Assistant streaming timed out", e)
        val activeName = _uiState.value.providerConfig.provider.shortName
        val msg = "$activeName response timed out. Please try again."
        appendConsoleLog("[$activeName Timeout] $msg")
        _uiState.update { state ->
          val errorTurn =
            ChatTurn(
              id = replyTurnId,
              isUser = false,
              text = msg,
              isStreaming = false,
              isError = true,
            )
          val cleaned = state.chatMessages.filterNot { it.id == replyTurnId }
          state.copy(
            chatMessages = cleaned + errorTurn,
            isAssistantThinking = false,
            aiErrorMessage = msg,
          )
        }
      } catch (e: CancellationException) {
        _uiState.update { it.copy(isAssistantThinking = false) }
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Assistant streaming failed", e)
        val activeName = _uiState.value.providerConfig.provider.shortName
        val msg = e.localizedMessage ?: "$activeName assistant request failed."
        appendConsoleLog("[$activeName Error] $msg")
        _uiState.update { state ->
          val errorTurn =
            ChatTurn(
              id = replyTurnId,
              isUser = false,
              text = msg,
              isStreaming = false,
              isError = true,
            )
          val cleaned = state.chatMessages.filterNot { it.id == replyTurnId }
          state.copy(
            chatMessages = cleaned + errorTurn,
            isAssistantThinking = false,
            aiErrorMessage = msg,
          )
        }
      }
    }
  }

  fun insertAssistantSnippetIntoEditor(snippet: String) {
    insertAtCursor("\n$snippet\n", clearSuggestions = true)
    appendConsoleLog("[Copilot] Inserted AI code block at active cursor.")
  }

  private fun inferLanguageFromFileName(name: String): String {
    val lower = name.lowercase()
    return when {
      lower.endsWith(".kt") || lower.endsWith(".kts") -> "Kotlin"
      lower.endsWith(".ts") || lower.endsWith(".tsx") -> "TypeScript"
      lower.endsWith(".js") || lower.endsWith(".jsx") -> "JavaScript"
      lower.endsWith(".py") -> "Python"
      lower.endsWith(".yml") || lower.endsWith(".yaml") -> "YAML"
      lower.endsWith(".json") -> "JSON"
      lower.endsWith(".md") -> "Markdown"
      else -> "Kotlin"
    }
  }

  companion object {
    fun factory(context: Context): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          val appContext = context.applicationContext
          val db = IdeDatabase.getInstance(appContext)
          val prefs = SessionPreferences(appContext)
          val oauthRepo = McpAndOAuthRepository(db.ideDao(), prefs)
          val vault = AndroidKeystoreSecretVault(appContext)
          val firebaseRepo = FirebaseAiCompletionRepository()
          val multiClient = MultiProviderAiClient()
          val routingAiRepo =
            RoutingAiCompletionRepository(
              firebaseRepository = firebaseRepo,
              multiProviderClient = multiClient,
              secretVault = vault,
              resolveRuntimeSelection = {
                val latest = prefs.editorSettingsFlow.first()
                val p = AiProviderType.fromId(latest.activeAiProviderId)
                Triple(
                  p,
                  latest.activeAiModelId.ifBlank { p.defaultModel },
                  latest.customAiBaseUrl,
                )
              },
              resolveGitHubOAuthToken = {
                prefs.gitHubSessionFlow.first().accessToken
              },
            )
          return IdeViewModel(db.ideDao(), prefs, oauthRepo, routingAiRepo, vault) as T
        }
      }
  }
}
