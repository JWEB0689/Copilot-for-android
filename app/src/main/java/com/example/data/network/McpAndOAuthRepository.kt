package com.example.data.network

import android.net.Uri
import android.util.Base64
import com.example.BuildConfig
import com.example.data.local.ConnectedServiceEntity
import com.example.data.local.GitHubAuthSession
import com.example.data.local.IdeDao
import com.example.data.local.PendingOAuthFlow
import com.example.data.local.SessionPreferences
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.net.URI
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

data class DeviceFlowSession(
  val deviceCode: String,
  val userCode: String,
  val verificationUri: String,
  val intervalSeconds: Int,
  val expiresInSeconds: Int,
)

class McpAndOAuthRepository(
  private val ideDao: IdeDao,
  private val sessionPreferences: SessionPreferences,
) {
  private val okHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(20, TimeUnit.SECONDS)
      .followRedirects(false)
      .followSslRedirects(false)
      .addInterceptor { chain ->
        val req =
          chain
            .request()
            .newBuilder()
            .header("User-Agent", "Copilot-IDE-Android/1.0")
            .build()
        chain.proceed(req)
      }
      .build()
  }

  private val moshi: Moshi by lazy {
    Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
  }

  private val gitHubOAuthApi: GitHubOAuthApi by lazy {
    Retrofit.Builder()
      .baseUrl("https://github.com/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(GitHubOAuthApi::class.java)
  }

  private val gitHubRestApi: GitHubRestApi by lazy {
    Retrofit.Builder()
      .baseUrl("https://api.github.com/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(GitHubRestApi::class.java)
  }

  fun isGitHubClientConfigured(): Boolean =
    OAuthPkceHelper.isRealConfiguredSecret(BuildConfig.GITHUB_CLIENT_ID)

  suspend fun prepareOAuthAuthorizeUri(
    serviceId: String,
    redirectUriOverride: String? = null,
  ): Result<Uri> {
    val activeRedirectUri = redirectUriOverride ?: OAuthPkceHelper.OAUTH_REDIRECT_URI
    val (authorizeUrl, clientId, scope) =
      when (serviceId) {
        "github" ->
          Triple(
            "https://github.com/login/oauth/authorize",
            BuildConfig.GITHUB_CLIENT_ID,
            "repo workflow read:user",
          )
        "gitlab" ->
          Triple(
            "https://gitlab.com/oauth/authorize",
            BuildConfig.GITLAB_CLIENT_ID,
            "read_user read_api",
          )
        "huggingface" ->
          Triple(
            "https://huggingface.co/oauth/authorize",
            BuildConfig.HUGGINGFACE_CLIENT_ID,
            "openid profile read-repos",
          )
        "linear" ->
          Triple(
            "https://linear.app/oauth/authorize",
            BuildConfig.LINEAR_CLIENT_ID,
            "read",
          )
        else ->
          return Result.failure(
            IllegalArgumentException("Unsupported OAuth provider: $serviceId")
          )
      }

    if (!OAuthPkceHelper.isRealConfiguredSecret(clientId)) {
      val envName =
        when (serviceId) {
          "github" -> "GITHUB_CLIENT_ID"
          "gitlab" -> "GITLAB_CLIENT_ID"
          "huggingface" -> "HUGGINGFACE_CLIENT_ID"
          "linear" -> "LINEAR_CLIENT_ID"
          else -> "CLIENT_ID"
        }
      return Result.failure(
        IllegalStateException(
          "Configure $envName in the AI Studio Secrets panel (supports ${LoopbackOAuthServer.LOOPBACK_REDIRECT_URI}, ${OAuthPkceHelper.OAUTH_REDIRECT_URI}, and Device Flow)."
        )
      )
    }

    val verifier = OAuthPkceHelper.generateCodeVerifier()
    val challenge = OAuthPkceHelper.computeCodeChallengeS256(verifier)
    val state = OAuthPkceHelper.generateStateToken()

    sessionPreferences.savePendingOAuthFlow(
      PendingOAuthFlow(
        serviceId = serviceId,
        state = state,
        codeVerifier = verifier,
        redirectUri = activeRedirectUri,
      )
    )

    val uri =
      OAuthPkceHelper.buildOAuthAuthorizeUri(
        authorizeEndpoint = authorizeUrl,
        clientId = clientId.trim(),
        redirectUri = activeRedirectUri,
        scope = scope,
        state = state,
        codeChallenge = challenge,
      )
    return Result.success(uri)
  }

  suspend fun handleOAuthRedirectCallback(callbackUri: Uri): Result<String> =
    withContext(Dispatchers.IO) {
      try {
        val errorParam = callbackUri.getQueryParameter("error")
        if (!errorParam.isNullOrBlank()) {
          val desc = callbackUri.getQueryParameter("error_description") ?: errorParam
          sessionPreferences.consumePendingOAuthFlow()
          return@withContext Result.failure(IllegalStateException("OAuth denied: $desc"))
        }

        val code = callbackUri.getQueryParameter("code").orEmpty()
        val returnedState = callbackUri.getQueryParameter("state").orEmpty()
        val pending =
          sessionPreferences.consumePendingOAuthFlow()
            ?: return@withContext Result.failure(
              IllegalStateException("No active OAuth handshake found or callback already consumed.")
            )

        if (code.isBlank() || !OAuthPkceHelper.constantTimeEquals(pending.state, returnedState)) {
          return@withContext Result.failure(
            SecurityException("OAuth state verification failed. Please retry signing in.")
          )
        }

        when (pending.serviceId) {
          "github" -> completeGitHubCodeExchange(code, pending)
          "gitlab" ->
            completeGenericPkceExchange(
              serviceId = "gitlab",
              tokenEndpoint = "https://gitlab.com/oauth/token",
              clientId = BuildConfig.GITLAB_CLIENT_ID.trim(),
              code = code,
              pending = pending,
              profileUrl = "https://gitlab.com/api/v4/user",
              usernameJsonField = "username",
            )
          "huggingface" ->
            completeGenericPkceExchange(
              serviceId = "huggingface",
              tokenEndpoint = "https://huggingface.co/oauth/token",
              clientId = BuildConfig.HUGGINGFACE_CLIENT_ID.trim(),
              code = code,
              pending = pending,
              profileUrl = "https://huggingface.co/api/whoami-v2",
              usernameJsonField = "name",
            )
          "linear" ->
            completeGenericPkceExchange(
              serviceId = "linear",
              tokenEndpoint = "https://api.linear.app/oauth/token",
              clientId = BuildConfig.LINEAR_CLIENT_ID.trim(),
              code = code,
              pending = pending,
              profileUrl = null,
              usernameJsonField = null,
            )
          else -> Result.failure(IllegalStateException("Unknown OAuth provider ${pending.serviceId}"))
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  private suspend fun completeGitHubCodeExchange(
    code: String,
    pending: PendingOAuthFlow,
  ): Result<String> {
    val secret =
      BuildConfig.GITHUB_CLIENT_SECRET.trim().takeIf { OAuthPkceHelper.isRealConfiguredSecret(it) }
    val tokenRes =
      gitHubOAuthApi.exchangeAuthorizationCode(
        clientId = BuildConfig.GITHUB_CLIENT_ID.trim(),
        clientSecret = secret,
        code = code,
        redirectUri = pending.redirectUri,
        codeVerifier = pending.codeVerifier,
      )
    val token = tokenRes.accessToken
    if (token.isNullOrBlank()) {
      val reason = tokenRes.errorDescription ?: tokenRes.error ?: "GitHub token exchange failed."
      return Result.failure(IllegalStateException(reason))
    }
    return finalizeGitHubLogin(token, tokenRes.scope.orEmpty())
  }

  suspend fun startGitHubDeviceFlow(): Result<DeviceFlowSession> =
    withContext(Dispatchers.IO) {
      try {
        if (!isGitHubClientConfigured()) {
          return@withContext Result.failure(
            IllegalStateException(
              "Set GITHUB_CLIENT_ID in the AI Studio Secrets panel (with Device Flow enabled on your GitHub OAuth/GitHub App) to start Device Code sign-in."
            )
          )
        }
        val res =
          gitHubOAuthApi.requestDeviceCode(
            clientId = BuildConfig.GITHUB_CLIENT_ID.trim(),
            scope = "repo read:user",
          )
        if (res.deviceCode.isBlank() || res.userCode.isBlank()) {
          return@withContext Result.failure(
            IllegalStateException("GitHub did not return a valid device code.")
          )
        }
        Result.success(
          DeviceFlowSession(
            deviceCode = res.deviceCode,
            userCode = res.userCode,
            verificationUri = res.verificationUri,
            intervalSeconds = res.interval.coerceAtLeast(5),
            expiresInSeconds = res.expiresIn,
          )
        )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun pollGitHubDeviceFlowUntilAuthorized(session: DeviceFlowSession): Result<String> =
    withContext(Dispatchers.IO) {
      var pollIntervalMs = session.intervalSeconds.coerceAtLeast(5) * 1000L
      val deadline = System.currentTimeMillis() + (session.expiresInSeconds * 1000L)

      while (System.currentTimeMillis() < deadline) {
        delay(pollIntervalMs)
        val tokenRes =
          gitHubOAuthApi.pollDeviceAccessToken(
            clientId = BuildConfig.GITHUB_CLIENT_ID.trim(),
            deviceCode = session.deviceCode,
          )
        val accessToken = tokenRes.accessToken
        if (!accessToken.isNullOrBlank()) {
          return@withContext finalizeGitHubLogin(accessToken, tokenRes.scope.orEmpty())
        }
        when (tokenRes.error) {
          "authorization_pending" -> continue
          "slow_down" -> {
            val nextSec = tokenRes.interval ?: ((pollIntervalMs / 1000L).toInt() + 5)
            pollIntervalMs = nextSec.coerceAtLeast(10) * 1000L
          }
          "expired_token" ->
            return@withContext Result.failure(
              IllegalStateException("Device code expired. Start a new GitHub Device Code flow.")
            )
          "access_denied" ->
            return@withContext Result.failure(
              IllegalStateException("GitHub authorization was cancelled by the user.")
            )
          else -> {
            val desc = tokenRes.errorDescription ?: tokenRes.error ?: "GitHub OAuth error"
            return@withContext Result.failure(IllegalStateException(desc))
          }
        }
      }
      Result.failure(IllegalStateException("GitHub Device Flow timed out before authorization."))
    }

  private suspend fun finalizeGitHubLogin(accessToken: String, scopes: String): Result<String> {
    val profile = gitHubRestApi.getAuthenticatedUser("Bearer $accessToken")
    val authSession =
      GitHubAuthSession(
        accessToken = accessToken,
        login = profile.login,
        displayName = profile.name ?: profile.login,
        avatarUrl = profile.avatarUrl.orEmpty(),
        scopes = scopes.ifBlank { "repo, read:user" },
      )
    sessionPreferences.saveGitHubSession(authSession)
    val existing = ideDao.getServiceById("github")
    if (existing != null) {
      ideDao.upsertService(
        existing.copy(
          isConnected = true,
          accountLabel = "@${profile.login}",
          capabilitiesSummary =
            "OAuth verified • ${profile.publicRepos + (profile.totalPrivateRepos ?: 0)} repos accessible",
          lastVerifiedAt = System.currentTimeMillis(),
        )
      )
    }
    return Result.success("@${profile.login}")
  }

  private suspend fun completeGenericPkceExchange(
    serviceId: String,
    tokenEndpoint: String,
    clientId: String,
    code: String,
    pending: PendingOAuthFlow,
    profileUrl: String?,
    usernameJsonField: String?,
  ): Result<String> {
    val formBody =
      FormBody.Builder()
        .add("client_id", clientId)
        .add("code", code)
        .add("grant_type", "authorization_code")
        .add("redirect_uri", pending.redirectUri)
        .add("code_verifier", pending.codeVerifier)
        .build()

    val tokenReq =
      Request.Builder()
        .url(tokenEndpoint)
        .header("Accept", "application/json")
        .post(formBody)
        .build()

    val tokenJson =
      okHttpClient.newCall(tokenReq).execute().use { resp ->
        val raw = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) {
          return Result.failure(
            IllegalStateException("Token exchange HTTP ${resp.code} from $serviceId")
          )
        }
        JSONObject(raw)
      }

    val accessToken = tokenJson.optString("access_token")
    if (accessToken.isBlank()) {
      return Result.failure(IllegalStateException("No access_token returned by $serviceId"))
    }
    sessionPreferences.saveServiceAccessToken(serviceId, accessToken)

    var accountName = "OAuth Connected"
    if (profileUrl != null && usernameJsonField != null) {
      val profileReq =
        Request.Builder()
          .url(profileUrl)
          .header("Authorization", "Bearer $accessToken")
          .header("Accept", "application/json")
          .get()
          .build()
      okHttpClient.newCall(profileReq).execute().use { resp ->
        if (resp.isSuccessful) {
          val obj = JSONObject(resp.body?.string().orEmpty())
          val extracted = obj.optString(usernameJsonField)
          if (extracted.isNotBlank()) {
            accountName = "@$extracted"
          }
        }
      }
    }

    val existing = ideDao.getServiceById(serviceId)
    if (existing != null) {
      ideDao.upsertService(
        existing.copy(
          isConnected = true,
          accountLabel = accountName,
          lastVerifiedAt = System.currentTimeMillis(),
        )
      )
    }
    return Result.success("${existing?.displayName ?: serviceId} ($accountName)")
  }

  suspend fun verifyApiOrMcpHandshake(service: ConnectedServiceEntity): Result<String> =
    withContext(Dispatchers.IO) {
      try {
        when (service.serviceId) {
          "stackexchange_api" -> {
            val req =
              Request.Builder()
                .url(service.endpointUrl)
                .header("Accept", "application/json")
                .get()
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
              if (!resp.isSuccessful) {
                return@withContext Result.failure(
                  IllegalStateException("StackExchange API returned HTTP ${resp.code}")
                )
              }
              val body = JSONObject(resp.body?.string().orEmpty())
              val items = body.optJSONArray("items")
              val totalQ =
                items?.optJSONObject(0)?.optLong("total_questions", 0L) ?: 0L
              val summary =
                if (totalQ > 0) "Live REST v2.3 • ${totalQ / 1_000_000}M+ Q&A indexed"
                else "Live REST v2.3 connected"
              ideDao.upsertService(
                service.copy(
                  isConnected = true,
                  accountLabel = "Live Public Telemetry",
                  capabilitiesSummary = summary,
                  lastVerifiedAt = System.currentTimeMillis(),
                )
              )
              Result.success("StackExchange context API verified ($summary)")
            }
          }
          "sentry_mcp" -> {
            val token = BuildConfig.SENTRY_API_TOKEN.trim()
            if (!OAuthPkceHelper.isRealConfiguredSecret(token)) {
              return@withContext Result.failure(
                IllegalStateException(
                  "Configure SENTRY_API_TOKEN in the AI Studio Secrets panel to authenticate Sentry diagnostics."
                )
              )
            }
            val req =
              Request.Builder()
                .url(service.endpointUrl)
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
                .get()
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
              if (!resp.isSuccessful) {
                return@withContext Result.failure(
                  IllegalStateException("Sentry API returned HTTP ${resp.code}")
                )
              }
              val obj = JSONObject(resp.body?.string().orEmpty())
              val userObj = obj.optJSONObject("user")
              val email = userObj?.optString("email").orEmpty().ifBlank { "Sentry Token Active" }
              ideDao.upsertService(
                service.copy(
                  isConnected = true,
                  accountLabel = email,
                  lastVerifiedAt = System.currentTimeMillis(),
                )
              )
              Result.success("Sentry API verified ($email)")
            }
          }
          else -> performMcpJsonRpcHandshake(service.displayName, service.endpointUrl, service.serviceId)
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun registerAndHandshakeCustomMcp(
    label: String,
    rawUrl: String,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      val cleanLabel = label.trim().ifBlank { "Custom MCP Server" }
      val validUrl =
        OAuthPkceHelper.validateHttpsMcpEndpoint(rawUrl).getOrElse { err ->
          return@withContext Result.failure(err)
        }
      val serviceId = "custom_mcp_${UUID.randomUUID().toString().take(8)}"
      performMcpJsonRpcHandshake(cleanLabel, validUrl, serviceId, isCustom = true)
    }

  private suspend fun performMcpJsonRpcHandshake(
    label: String,
    endpointUrl: String,
    serviceId: String,
    isCustom: Boolean = false,
  ): Result<String> {
    val validUrl =
      OAuthPkceHelper.validateHttpsMcpEndpoint(endpointUrl).getOrElse { err ->
        return Result.failure(err)
      }
    val host = URI(validUrl).host
    OAuthPkceHelper.validateResolvedHostNotPrivate(host)

    val initializePayload =
      JSONObject()
        .put("jsonrpc", "2.0")
        .put("id", 1)
        .put("method", "initialize")
        .put(
          "params",
          JSONObject()
            .put("protocolVersion", "2025-03-26")
            .put("capabilities", JSONObject())
            .put(
              "clientInfo",
              JSONObject().put("name", "Copilot-IDE-Android").put("version", "1.0.0"),
            ),
        )
        .toString()

    val reqBuilder =
      Request.Builder()
        .url(validUrl)
        .header("Accept", "application/json, text/event-stream")
        .header("Content-Type", "application/json")
        .post(initializePayload.toRequestBody("application/json".toMediaType()))

    val optionalBearer = BuildConfig.CUSTOM_MCP_BEARER_TOKEN.trim()
    if (OAuthPkceHelper.isRealConfiguredSecret(optionalBearer)) {
      reqBuilder.header("Authorization", "Bearer $optionalBearer")
    } else if (host.equals("api.githubcopilot.com", ignoreCase = true)) {
      val ghToken = sessionPreferences.gitHubSessionFlow.first().accessToken.trim()
      if (ghToken.isNotBlank()) {
        reqBuilder.header("Authorization", "Bearer $ghToken")
      }
    }

    okHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
      if (!resp.isSuccessful) {
        return Result.failure(
          IllegalStateException(
            "MCP initialize handshake returned HTTP ${resp.code} from $host"
          )
        )
      }
      val rawBody = resp.body?.string().orEmpty()
      val serverTitle = extractMcpServerName(rawBody) ?: host
      val entity =
        ConnectedServiceEntity(
          serviceId = serviceId,
          displayName = label,
          category = "MCP_SERVER",
          endpointUrl = validUrl,
          authProtocol = "JSON_RPC_2_0",
          description = "Remote Model Context Protocol JSON-RPC 2.0 Streamable HTTP endpoint.",
          isConnected = true,
          accountLabel = serverTitle,
          capabilitiesSummary = "JSON-RPC 2.0 initialized • Streamable HTTP",
          isCustomMcp = isCustom,
          lastVerifiedAt = System.currentTimeMillis(),
        )
      ideDao.upsertService(entity)
      return Result.success("Connected to MCP server: $serverTitle")
    }
  }

  private fun extractMcpServerName(rawBody: String): String? {
    return try {
      val jsonLine =
        rawBody
          .lineSequence()
          .map { it.trim() }
          .firstOrNull { it.startsWith("{") || it.startsWith("data: {") }
          ?.removePrefix("data:")
          ?.trim()
          ?: return null
      val root = JSONObject(jsonLine)
      root.optJSONObject("result")?.optJSONObject("serverInfo")?.optString("name")?.takeIf {
        it.isNotBlank()
      }
    } catch (_: Exception) {
      null
    }
  }

  suspend fun disconnectService(service: ConnectedServiceEntity) {
    if (service.serviceId == "github") {
      sessionPreferences.clearGitHubSession()
    } else {
      sessionPreferences.clearServiceAccessToken(service.serviceId)
    }
    if (service.isCustomMcp) {
      ideDao.deleteCustomMcpService(service.serviceId)
    } else {
      ideDao.upsertService(
        service.copy(
          isConnected = false,
          accountLabel = "",
          lastVerifiedAt = 0L,
        )
      )
    }
  }

  suspend fun fetchRepositories(publicUsernameFallback: String): Result<List<GitHubRepoDto>> =
    withContext(Dispatchers.IO) {
      try {
        val session = sessionPreferences.gitHubSessionFlow.first()
        val repos =
          if (session.isAuthenticated) {
            gitHubRestApi.getAuthenticatedRepos("Bearer ${session.accessToken}")
          } else {
            val handle = publicUsernameFallback.trim()
            if (handle.isBlank()) {
              return@withContext Result.failure(
                IllegalArgumentException("Sign in with GitHub OAuth or enter a GitHub handle.")
              )
            }
            sessionPreferences.setLastLookupUsername(handle)
            gitHubRestApi.getPublicUserRepos(username = handle)
          }
        Result.success(repos)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun fetchRepoDirectory(
    owner: String,
    repo: String,
    path: String,
  ): Result<List<GitHubContentDto>> =
    withContext(Dispatchers.IO) {
      try {
        val session = sessionPreferences.gitHubSessionFlow.first()
        val authHeader =
          session.accessToken.takeIf { it.isNotBlank() }?.let { "Bearer $it" }
        val items =
          gitHubRestApi.getDirectoryContents(
            owner = owner,
            repo = repo,
            path = path,
            bearerToken = authHeader,
          )
        Result.success(
          items.sortedWith(compareBy<GitHubContentDto> { it.type != "dir" }.thenBy { it.name.lowercase() })
        )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun fetchRepoFileText(
    owner: String,
    repo: String,
    path: String,
  ): Result<Triple<String, String, String>> =
    withContext(Dispatchers.IO) {
      try {
        val session = sessionPreferences.gitHubSessionFlow.first()
        val authHeader =
          session.accessToken.takeIf { it.isNotBlank() }?.let { "Bearer $it" }
        val dto =
          gitHubRestApi.getFileContent(
            owner = owner,
            repo = repo,
            path = path,
            bearerToken = authHeader,
          )
        val decoded =
          if (dto.encoding.equals("base64", ignoreCase = true) && !dto.content.isNullOrBlank()) {
            val cleanBase64 = dto.content.replace("\n", "").replace("\r", "")
            String(Base64.decode(cleanBase64, Base64.DEFAULT), Charsets.UTF_8)
          } else if (!dto.downloadUrl.isNullOrBlank()) {
            val reqBuilder = Request.Builder().url(dto.downloadUrl).get()
            if (authHeader != null) reqBuilder.header("Authorization", authHeader)
            okHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
              if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code} downloading ${dto.name}")
              }
              resp.body?.string().orEmpty()
            }
          } else {
            dto.content.orEmpty()
          }
        Result.success(Triple(dto.name, decoded, dto.sha))
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun commitFileToGitHub(
    owner: String,
    repo: String,
    path: String,
    branch: String,
    sha: String,
    contentText: String,
    commitMessage: String,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      try {
        val session = sessionPreferences.gitHubSessionFlow.first()
        if (!session.isAuthenticated) {
          return@withContext Result.failure(
            IllegalStateException("Sign in with your GitHub App OAuth session to commit changes.")
          )
        }
        val encoded =
          Base64.encodeToString(contentText.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val res =
          gitHubRestApi.commitOrUpdateFile(
            owner = owner,
            repo = repo,
            path = path,
            bearerToken = "Bearer ${session.accessToken}",
            body =
              GitHubCommitFileRequest(
                message = commitMessage.trim().ifBlank { "Update $path from Copilot IDE Android" },
                contentBase64 = encoded,
                sha = sha.takeIf { it.isNotBlank() },
                branch = branch.ifBlank { "main" },
              ),
          )
        Result.success(res.content?.sha.orEmpty())
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun fetchRepoWorkflowsAndRuns(
    owner: String,
    repo: String,
  ): Result<Pair<List<GitHubWorkflowDto>, List<GitHubWorkflowRunDto>>> =
    withContext(Dispatchers.IO) {
      try {
        val session = sessionPreferences.gitHubSessionFlow.first()
        val authHeader =
          session.accessToken.takeIf { it.isNotBlank() }?.let { "Bearer $it" }
        val workflowsRes =
          gitHubRestApi.getRepoWorkflows(
            owner = owner,
            repo = repo,
            bearerToken = authHeader,
          )
        val runsRes =
          gitHubRestApi.getRepoWorkflowRuns(
            owner = owner,
            repo = repo,
            perPage = 6,
            bearerToken = authHeader,
          )
        Result.success(workflowsRes.workflows to runsRes.workflowRuns)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun triggerWorkflowDispatch(
    owner: String,
    repo: String,
    workflowId: Long,
    branchRef: String,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      try {
        val session = sessionPreferences.gitHubSessionFlow.first()
        if (!session.isAuthenticated) {
          return@withContext Result.failure(
            IllegalStateException(
              "Sign in with GitHub OAuth (with repo & workflow scopes) to dispatch Actions APK builds."
            )
          )
        }
        val response =
          gitHubRestApi.dispatchWorkflow(
            owner = owner,
            repo = repo,
            workflowId = workflowId,
            bearerToken = "Bearer ${session.accessToken}",
            body = WorkflowDispatchRequest(ref = branchRef.ifBlank { "main" }),
          )
        if (response.isSuccessful || response.code() == 204) {
          Result.success("Dispatched workflow #$workflowId on branch '$branchRef'. APK build queued on GitHub Actions.")
        } else {
          Result.failure(
            IllegalStateException(
              "GitHub Actions dispatch returned HTTP ${response.code()}. Ensure the workflow declares workflow_dispatch."
            )
          )
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Result.failure(e)
      }
    }
}
