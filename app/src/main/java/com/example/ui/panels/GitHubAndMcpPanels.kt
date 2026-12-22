package com.example.ui.panels

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.local.ConnectedServiceEntity
import com.example.data.local.GitHubAuthSession
import com.example.data.network.DeviceFlowSession
import com.example.data.network.GitHubContentDto
import com.example.data.network.GitHubRepoDto
import com.example.data.network.GitHubWorkflowDto
import com.example.data.network.GitHubWorkflowRunDto
import com.example.data.network.OAuthPkceHelper
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalIdeSyntaxColors

@Composable
fun GitHubOAuthAndReposPanel(
  session: GitHubAuthSession,
  isLoading: Boolean,
  activeDeviceFlow: DeviceFlowSession?,
  publicHandleInput: String,
  repositories: List<GitHubRepoDto>,
  selectedRepo: GitHubRepoDto?,
  currentRepoPath: String,
  repoEntries: List<GitHubContentDto>,
  repoWorkflows: List<GitHubWorkflowDto>,
  repoWorkflowRuns: List<GitHubWorkflowRunDto>,
  onStartBrowserOAuth: () -> Unit,
  onStartLoopbackOAuth: () -> Unit,
  onStartDeviceFlow: () -> Unit,
  onCancelDeviceFlow: () -> Unit,
  onOpenVerificationUri: (Uri) -> Unit,
  onSignOut: () -> Unit,
  onPublicHandleChange: (String) -> Unit,
  onLoadRepositories: () -> Unit,
  onSelectRepo: (GitHubRepoDto) -> Unit,
  onNavigateRepoEntry: (GitHubContentDto) -> Unit,
  onNavigateBackRepo: () -> Unit,
  onDispatchWorkflow: (GitHubWorkflowDto) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val syntaxColors = LocalIdeSyntaxColors.current
  val isClientIdConfigured =
    OAuthPkceHelper.isRealConfiguredSecret(BuildConfig.GITHUB_CLIENT_ID)

  LazyColumn(
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier =
      modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.surface)
        .padding(12.dp)
        .testTag("github_oauth_repos_panel"),
  ) {
    // 1. GitHub OAuth 2.0 Authentication Card
    item {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(12.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Filled.AccountTree,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = stringResource(R.string.github_oauth_title),
                style = MaterialTheme.typography.titleSmall,
              )
            }
            if (isLoading) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            }
          }

          Spacer(modifier = Modifier.height(6.dp))

          if (session.isAuthenticated) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Box(
                    modifier =
                      Modifier.size(8.dp)
                        .clip(CircleShape)
                        .background(syntaxColors.connectedBadge)
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = "@${session.login} (${session.displayName})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
                Text(
                  text = "Scopes: ${session.scopes}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.testTag("github_sign_out_button"),
              ) {
                Text(text = stringResource(R.string.github_sign_out))
              }
            }
          } else {
            Text(
              text = stringResource(R.string.github_oauth_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!isClientIdConfigured) {
              Spacer(modifier = Modifier.height(8.dp))
              Box(
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(syntaxColors.noticeBannerBg)
                    .padding(8.dp)
              ) {
                Text(
                  text = stringResource(R.string.github_client_id_missing),
                  style = MaterialTheme.typography.bodySmall,
                  color = syntaxColors.noticeBannerText,
                )
              }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Button(
              onClick = onStartDeviceFlow,
              modifier = Modifier.fillMaxWidth().testTag("github_device_flow_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.QrCode2,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(text = stringResource(R.string.github_sign_in_device))
            }

            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
              onClick = onStartLoopbackOAuth,
              modifier = Modifier.fillMaxWidth().testTag("github_loopback_oauth_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.Login,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(text = stringResource(R.string.github_sign_in_loopback))
            }

            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
              onClick = onStartBrowserOAuth,
              modifier = Modifier.fillMaxWidth().testTag("github_oauth_pkce_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.Login,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(text = stringResource(R.string.github_sign_in_browser))
            }
          }

          // Active RFC 8628 Device Code Flow Panel
          if (activeDeviceFlow != null) {
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = stringResource(R.string.github_device_code_instruction),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(8.dp))
                  .background(syntaxColors.editorBackground)
                  .padding(vertical = 10.dp),
            ) {
              Text(
                text = activeDeviceFlow.userCode,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = {
                  val clipboard =
                    context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                  clipboard?.setPrimaryClip(
                    ClipData.newPlainText("GitHub Device Code", activeDeviceFlow.userCode)
                  )
                  onOpenVerificationUri(Uri.parse(activeDeviceFlow.verificationUri))
                },
                modifier = Modifier.weight(1f).testTag("copy_open_device_code_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.ContentCopy,
                  contentDescription = null,
                  modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.github_copy_open_device),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              OutlinedButton(onClick = onCancelDeviceFlow) {
                Text(text = stringResource(R.string.github_cancel_polling))
              }
            }
          }
        }
      }
    }

    // 2. Repository Tree & GitHub Actions APK Workflows Explorer
    if (selectedRepo != null) {
      item {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          IconButton(
            onClick = onNavigateBackRepo,
            modifier = Modifier.testTag("repo_tree_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.github_back_to_repos),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = selectedRepo.fullName,
              style = MaterialTheme.typography.titleSmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "/${currentRepoPath.ifEmpty { "(root)" }} • branch ${selectedRepo.defaultBranch}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }

      // GitHub Actions Workflows & APK Dispatch Card
      if (repoWorkflows.isNotEmpty() || repoWorkflowRuns.isNotEmpty()) {
        item {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(10.dp)) {
              Text(
                text = "GITHUB ACTIONS • APK WORKFLOWS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
              Spacer(modifier = Modifier.height(6.dp))
              repoWorkflows.forEach { wf ->
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                  modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = wf.name,
                      style = MaterialTheme.typography.labelLarge,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = wf.path,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Surface(
                    onClick = { onDispatchWorkflow(wf) },
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("dispatch_workflow_${wf.id}"),
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                      )
                      Spacer(modifier = Modifier.width(4.dp))
                      Text(text = "Build APK", style = MaterialTheme.typography.labelSmall)
                    }
                  }
                }
              }

              if (repoWorkflowRuns.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(6.dp))
                repoWorkflowRuns.take(3).forEach { run ->
                  Text(
                    text = "• ${run.name ?: "Workflow"} [${run.status}/${run.conclusion ?: "running"}] (${run.headBranch.orEmpty()})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }

      items(repoEntries, key = { it.path }) { entry ->
        val isDir = entry.type == "dir"
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(8.dp))
              .clickable { onNavigateRepoEntry(entry) }
              .padding(horizontal = 10.dp, vertical = 10.dp)
              .testTag("repo_entry_${entry.name}"),
        ) {
          Icon(
            imageVector = if (isDir) Icons.Filled.Folder else Icons.Filled.Description,
            contentDescription = entry.type,
            tint =
              if (isDir) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Text(
            text = entry.name,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (!isDir) {
            Text(
              text = stringResource(R.string.github_import_to_ide),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    } else {
      // Public handle lookup & Repo list
      item {
        if (!session.isAuthenticated) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            OutlinedTextField(
              value = publicHandleInput,
              onValueChange = onPublicHandleChange,
              label = {
                Text(
                  text = stringResource(R.string.github_public_lookup_label),
                  style = MaterialTheme.typography.bodySmall,
                )
              },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("github_public_handle_input"),
            )
            IconButton(
              onClick = onLoadRepositories,
              modifier = Modifier.testTag("github_load_repos_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = stringResource(R.string.github_fetch_repos),
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }
        } else {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "YOUR REPOSITORIES (${repositories.size})",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            IconButton(onClick = onLoadRepositories) {
              Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = stringResource(R.string.github_fetch_repos),
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }

      if (repositories.isEmpty()) {
        item {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Code,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = stringResource(R.string.github_empty_repos),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
              onClick = onLoadRepositories,
              modifier = Modifier.testTag("load_public_repos_cta"),
            ) {
              Text(text = "${stringResource(R.string.github_fetch_repos)} (@$publicHandleInput)")
            }
          }
        }
      } else {
        items(repositories, key = { it.id }) { repo ->
          Surface(
            onClick = { onSelectRepo(repo) },
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth().testTag("repo_card_${repo.name}"),
          ) {
            Column(modifier = Modifier.padding(12.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(
                    imageVector = if (repo.isPrivate) Icons.Filled.Lock else Icons.Filled.Public,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = repo.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(13.dp),
                  )
                  Spacer(modifier = Modifier.width(3.dp))
                  Text(
                    text = "${repo.stargazersCount}",
                    style = MaterialTheme.typography.labelSmall,
                  )
                }
              }
              if (!repo.description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = repo.description,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = "${repo.language ?: "Source"} • ${repo.defaultBranch}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun McpAndApiServicesPanel(
  services: List<ConnectedServiceEntity>,
  busyServiceId: String?,
  onConnectService: (ConnectedServiceEntity) -> Unit,
  onDisconnectService: (ConnectedServiceEntity) -> Unit,
  onRegisterCustomMcp: (String, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val syntaxColors = LocalIdeSyntaxColors.current
  var customLabel by rememberSaveable { mutableStateOf("") }
  var customUrl by rememberSaveable { mutableStateOf("") }

  LazyColumn(
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier =
      modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.surface)
        .padding(12.dp)
        .testTag("mcp_and_api_services_panel"),
  ) {
    item {
      Text(
        text = stringResource(R.string.mcp_hub_title),
        style = MaterialTheme.typography.titleMedium,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = stringResource(R.string.mcp_hub_subtitle),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    items(services, key = { it.serviceId }) { service ->
      val isBusy = busyServiceId == service.serviceId
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border =
          BorderStroke(
            1.dp,
            if (service.isConnected) syntaxColors.connectedBadge.copy(alpha = 0.7f)
            else MaterialTheme.colorScheme.outline,
          ),
        modifier = Modifier.fillMaxWidth().testTag("service_card_${service.serviceId}"),
      ) {
        Column(modifier = Modifier.padding(12.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector =
                  if (service.isConnected) Icons.Filled.CheckCircle else Icons.Filled.Hub,
                contentDescription = stringResource(R.string.cd_service_status),
                tint =
                  if (service.isConnected) syntaxColors.connectedBadge
                  else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = service.displayName,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Box(
              modifier =
                Modifier.clip(RoundedCornerShape(5.dp))
                  .background(
                    if (service.isConnected) syntaxColors.connectedBadgeBg
                    else MaterialTheme.colorScheme.surface
                  )
                  .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
              Text(
                text = if (service.isConnected) "CONNECTED" else service.authProtocol,
                style = MaterialTheme.typography.labelSmall,
                color =
                  if (service.isConnected) syntaxColors.connectedBadge
                  else MaterialTheme.colorScheme.secondary,
              )
            }
          }

          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = service.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text =
              if (service.isConnected && service.accountLabel.isNotBlank()) {
                "${service.accountLabel} • ${service.capabilitiesSummary}"
              } else {
                service.capabilitiesSummary
              },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )

          Spacer(modifier = Modifier.height(10.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
            modifier = Modifier.fillMaxWidth(),
          ) {
            if (isBusy) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
              Spacer(modifier = Modifier.width(10.dp))
            }
            if (service.isConnected) {
              OutlinedButton(
                onClick = { onDisconnectService(service) },
                modifier = Modifier.testTag("disconnect_service_${service.serviceId}"),
              ) {
                Text(text = stringResource(R.string.mcp_disconnect))
              }
            } else {
              Button(
                onClick = { onConnectService(service) },
                enabled = !isBusy,
                modifier = Modifier.testTag("connect_service_${service.serviceId}"),
              ) {
                Text(
                  text =
                    if (service.authProtocol == "OAUTH2_PKCE")
                      stringResource(R.string.mcp_connect_oauth)
                    else stringResource(R.string.mcp_verify_endpoint)
                )
              }
            }
          }
        }
      }
    }

    // Add Custom Remote HTTPS MCP Server (JSON-RPC 2.0 Streamable HTTP)
    item {
      Spacer(modifier = Modifier.height(4.dp))
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(12.dp)) {
          Text(
            text = stringResource(R.string.mcp_add_custom_title),
            style = MaterialTheme.typography.titleSmall,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier =
              Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
          ) {
            val presets =
              listOf(
                "DeepWiki MCP" to "https://mcp.deepwiki.com/mcp",
                "Context7 Docs" to "https://mcp.context7.com/mcp",
                "GitHub Remote MCP" to "https://api.githubcopilot.com/mcp/",
                "MS Learn MCP" to "https://learn.microsoft.com/api/mcp",
                "Cloudflare Docs" to "https://docs.mcp.cloudflare.com/mcp",
              )
            presets.forEach { (presetName, presetUrl) ->
              Surface(
                onClick = {
                  customLabel = presetName
                  customUrl = presetUrl
                },
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
              ) {
                Text(
                  text = "+ $presetName",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                )
              }
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedTextField(
            value = customLabel,
            onValueChange = { customLabel = it },
            label = { Text(stringResource(R.string.mcp_server_name_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("custom_mcp_name_input"),
          )
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedTextField(
            value = customUrl,
            onValueChange = { customUrl = it },
            label = { Text(stringResource(R.string.mcp_server_url_label)) },
            placeholder = { Text("https://huggingface.co/mcp") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("custom_mcp_url_input"),
          )
          Spacer(modifier = Modifier.height(10.dp))
          Button(
            onClick = {
              onRegisterCustomMcp(customLabel, customUrl)
            },
            enabled = busyServiceId != "custom_mcp" && customUrl.isNotBlank(),
            modifier = Modifier.fillMaxWidth().testTag("register_custom_mcp_button"),
          ) {
            if (busyServiceId == "custom_mcp") {
              CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
              )
              Spacer(modifier = Modifier.width(8.dp))
            }
            Text(text = stringResource(R.string.mcp_add_server_button))
          }
        }
      }
    }
  }
}
