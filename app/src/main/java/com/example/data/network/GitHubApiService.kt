package com.example.data.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface GitHubOAuthApi {
  @FormUrlEncoded
  @Headers("Accept: application/json")
  @POST("login/device/code")
  suspend fun requestDeviceCode(
    @Field("client_id") clientId: String,
    @Field("scope") scope: String = "repo workflow read:user",
  ): GitHubDeviceCodeResponse

  @FormUrlEncoded
  @Headers("Accept: application/json")
  @POST("login/oauth/access_token")
  suspend fun exchangeAuthorizationCode(
    @Field("client_id") clientId: String,
    @Field("client_secret") clientSecret: String?,
    @Field("code") code: String,
    @Field("redirect_uri") redirectUri: String,
    @Field("code_verifier") codeVerifier: String,
  ): OAuthTokenResponse

  @FormUrlEncoded
  @Headers("Accept: application/json")
  @POST("login/oauth/access_token")
  suspend fun pollDeviceAccessToken(
    @Field("client_id") clientId: String,
    @Field("device_code") deviceCode: String,
    @Field("grant_type") grantType: String = "urn:ietf:params:oauth:grant-type:device_code",
  ): OAuthTokenResponse
}

interface GitHubRestApi {
  @Headers("Accept: application/vnd.github+json", "X-GitHub-Api-Version: 2022-11-28")
  @GET("user")
  suspend fun getAuthenticatedUser(
    @Header("Authorization") bearerToken: String,
  ): GitHubUserDto

  @Headers("Accept: application/vnd.github+json", "X-GitHub-Api-Version: 2022-11-28")
  @GET("user/repos")
  suspend fun getAuthenticatedRepos(
    @Header("Authorization") bearerToken: String,
    @Query("sort") sort: String = "updated",
    @Query("per_page") perPage: Int = 40,
    @Query("affiliation") affiliation: String = "owner,collaborator,organization_member",
  ): List<GitHubRepoDto>

  @Headers("Accept: application/vnd.github+json", "X-GitHub-Api-Version: 2022-11-28")
  @GET("users/{username}/repos")
  suspend fun getPublicUserRepos(
    @Path("username") username: String,
    @Header("Authorization") bearerToken: String? = null,
    @Query("sort") sort: String = "updated",
    @Query("per_page") perPage: Int = 40,
  ): List<GitHubRepoDto>

  @Headers("Accept: application/vnd.github+json", "X-GitHub-Api-Version: 2022-11-28")
  @GET("repos/{owner}/{repo}/contents/{path}")
  suspend fun getDirectoryContents(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path(value = "path", encoded = true) path: String = "",
    @Header("Authorization") bearerToken: String? = null,
  ): List<GitHubContentDto>

  @Headers("Accept: application/vnd.github+json", "X-GitHub-Api-Version: 2022-11-28")
  @GET("repos/{owner}/{repo}/contents/{path}")
  suspend fun getFileContent(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path(value = "path", encoded = true) path: String,
    @Header("Authorization") bearerToken: String? = null,
  ): GitHubContentDto

  @Headers("Accept: application/vnd.github+json", "X-GitHub-Api-Version: 2022-11-28")
  @GET("repos/{owner}/{repo}/actions/workflows")
  suspend fun getRepoWorkflows(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Header("Authorization") bearerToken: String? = null,
  ): GitHubWorkflowsResponse

  @Headers("Accept: application/vnd.github+json", "X-GitHub-Api-Version: 2022-11-28")
  @GET("repos/{owner}/{repo}/actions/runs")
  suspend fun getRepoWorkflowRuns(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("per_page") perPage: Int = 8,
    @Header("Authorization") bearerToken: String? = null,
  ): GitHubWorkflowRunsResponse

  @Headers("Accept: application/vnd.github+json", "X-GitHub-Api-Version: 2022-11-28")
  @POST("repos/{owner}/{repo}/actions/workflows/{workflowId}/dispatches")
  suspend fun dispatchWorkflow(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("workflowId") workflowId: Long,
    @Header("Authorization") bearerToken: String,
    @Body body: WorkflowDispatchRequest,
  ): Response<Unit>

  @Headers("Accept: application/vnd.github+json", "X-GitHub-Api-Version: 2022-11-28")
  @PUT("repos/{owner}/{repo}/contents/{path}")
  suspend fun commitOrUpdateFile(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path(value = "path", encoded = true) path: String,
    @Header("Authorization") bearerToken: String,
    @Body body: GitHubCommitFileRequest,
  ): GitHubCommitFileResponse
}
