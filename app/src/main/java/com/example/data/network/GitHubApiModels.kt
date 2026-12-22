package com.example.data.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GitHubDeviceCodeResponse(
  @Json(name = "device_code") val deviceCode: String = "",
  @Json(name = "user_code") val userCode: String = "",
  @Json(name = "verification_uri") val verificationUri: String = "https://github.com/login/device",
  @Json(name = "expires_in") val expiresIn: Int = 900,
  @Json(name = "interval") val interval: Int = 5,
)

@JsonClass(generateAdapter = true)
data class OAuthTokenResponse(
  @Json(name = "access_token") val accessToken: String? = null,
  @Json(name = "token_type") val tokenType: String? = null,
  @Json(name = "scope") val scope: String? = null,
  @Json(name = "error") val error: String? = null,
  @Json(name = "error_description") val errorDescription: String? = null,
  @Json(name = "interval") val interval: Int? = null,
)

@JsonClass(generateAdapter = true)
data class GitHubUserDto(
  @Json(name = "login") val login: String = "",
  @Json(name = "name") val name: String? = null,
  @Json(name = "avatar_url") val avatarUrl: String? = null,
  @Json(name = "html_url") val htmlUrl: String? = null,
  @Json(name = "public_repos") val publicRepos: Int = 0,
  @Json(name = "total_private_repos") val totalPrivateRepos: Int? = null,
)

@JsonClass(generateAdapter = true)
data class GitHubOwnerDto(
  @Json(name = "login") val login: String = "",
)

@JsonClass(generateAdapter = true)
data class GitHubRepoDto(
  @Json(name = "id") val id: Long = 0L,
  @Json(name = "name") val name: String = "",
  @Json(name = "full_name") val fullName: String = "",
  @Json(name = "private") val isPrivate: Boolean = false,
  @Json(name = "description") val description: String? = null,
  @Json(name = "language") val language: String? = null,
  @Json(name = "stargazers_count") val stargazersCount: Int = 0,
  @Json(name = "default_branch") val defaultBranch: String = "main",
  @Json(name = "updated_at") val updatedAt: String? = null,
  @Json(name = "owner") val owner: GitHubOwnerDto = GitHubOwnerDto(),
)

@JsonClass(generateAdapter = true)
data class GitHubContentDto(
  @Json(name = "name") val name: String = "",
  @Json(name = "path") val path: String = "",
  @Json(name = "sha") val sha: String = "",
  @Json(name = "type") val type: String = "file",
  @Json(name = "size") val size: Int = 0,
  @Json(name = "content") val content: String? = null,
  @Json(name = "encoding") val encoding: String? = null,
  @Json(name = "download_url") val downloadUrl: String? = null,
)

@JsonClass(generateAdapter = true)
data class GitHubCommitFileRequest(
  @Json(name = "message") val message: String,
  @Json(name = "content") val contentBase64: String,
  @Json(name = "sha") val sha: String? = null,
  @Json(name = "branch") val branch: String = "main",
)

@JsonClass(generateAdapter = true)
data class GitHubCommitFileResponse(
  @Json(name = "content") val content: GitHubContentDto? = null,
)

@JsonClass(generateAdapter = true)
data class GitHubWorkflowDto(
  @Json(name = "id") val id: Long = 0L,
  @Json(name = "name") val name: String = "",
  @Json(name = "path") val path: String = "",
  @Json(name = "state") val state: String = "active",
  @Json(name = "html_url") val htmlUrl: String? = null,
)

@JsonClass(generateAdapter = true)
data class GitHubWorkflowsResponse(
  @Json(name = "total_count") val totalCount: Int = 0,
  @Json(name = "workflows") val workflows: List<GitHubWorkflowDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class GitHubWorkflowRunDto(
  @Json(name = "id") val id: Long = 0L,
  @Json(name = "name") val name: String? = null,
  @Json(name = "status") val status: String = "",
  @Json(name = "conclusion") val conclusion: String? = null,
  @Json(name = "head_branch") val headBranch: String? = null,
  @Json(name = "created_at") val createdAt: String? = null,
  @Json(name = "html_url") val htmlUrl: String? = null,
)

@JsonClass(generateAdapter = true)
data class GitHubWorkflowRunsResponse(
  @Json(name = "total_count") val totalCount: Int = 0,
  @Json(name = "workflow_runs") val workflowRuns: List<GitHubWorkflowRunDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class WorkflowDispatchRequest(
  @Json(name = "ref") val ref: String,
)
