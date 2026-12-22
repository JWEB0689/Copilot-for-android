package com.example.data.network

import android.net.Uri
import android.util.Base64
import java.net.InetAddress
import java.net.URI
import java.security.MessageDigest
import java.security.SecureRandom

object OAuthPkceHelper {
  const val OAUTH_REDIRECT_URI = "copilotide://oauth/callback"
  private val secureRandom = SecureRandom()

  fun generateCodeVerifier(): String {
    val bytes = ByteArray(32)
    secureRandom.nextBytes(bytes)
    return Base64.encodeToString(
      bytes,
      Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
    )
  }

  fun computeCodeChallengeS256(codeVerifier: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(codeVerifier.toByteArray(Charsets.US_ASCII))
    return Base64.encodeToString(
      digest,
      Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
    )
  }

  fun generateStateToken(): String {
    val bytes = ByteArray(24)
    secureRandom.nextBytes(bytes)
    return Base64.encodeToString(
      bytes,
      Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
    )
  }

  fun constantTimeEquals(expected: String, actual: String): Boolean {
    val a = expected.toByteArray(Charsets.UTF_8)
    val b = actual.toByteArray(Charsets.UTF_8)
    return MessageDigest.isEqual(a, b)
  }

  fun isRealConfiguredSecret(value: String): Boolean {
    val trimmed = value.trim()
    if (trimmed.isBlank()) return false
    if (trimmed.startsWith("YOUR_", ignoreCase = true)) return false
    if (trimmed.startsWith("MY_", ignoreCase = true)) return false
    if (trimmed.contains("PLACEHOLDER", ignoreCase = true)) return false
    return true
  }

  /**
   * Validates user-supplied remote MCP server URLs to restrict strictly to HTTPS and
   * block loopback, link-local metadata, and private network ranges.
   */
  fun validateHttpsMcpEndpoint(rawUrl: String): Result<String> {
    val trimmed = rawUrl.trim()
    if (trimmed.isBlank()) {
      return Result.failure(IllegalArgumentException("Enter an HTTPS MCP server endpoint URL."))
    }
    val parsed =
      try {
        URI(trimmed)
      } catch (e: Exception) {
        return Result.failure(IllegalArgumentException("Malformed URL syntax."))
      }
    val scheme = parsed.scheme?.lowercase().orEmpty()
    if (scheme != "https") {
      return Result.failure(IllegalArgumentException("Remote MCP servers must use https://."))
    }
    val host = parsed.host?.lowercase()?.trim().orEmpty()
    if (host.isBlank()) {
      return Result.failure(IllegalArgumentException("Endpoint URL is missing a valid hostname."))
    }
    if (
      host == "localhost" ||
        host.endsWith(".localhost") ||
        host.endsWith(".local") ||
        host == "127.0.0.1" ||
        host == "::1" ||
        host == "0.0.0.0" ||
        host == "169.254.169.254"
    ) {
      return Result.failure(
        IllegalArgumentException("Loopback and metadata addresses are not permitted for remote MCP.")
      )
    }
    // Check literal IPv4 private ranges if host is numeric IP
    val ipv4Match = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""").matchEntire(host)
    if (ipv4Match != null) {
      val octets = ipv4Match.groupValues.drop(1).mapNotNull { it.toIntOrNull() }
      if (octets.size == 4) {
        val first = octets[0]
        val second = octets[1]
        val isPrivate =
          first == 10 ||
            first == 127 ||
            (first == 169 && second == 254) ||
            (first == 172 && second in 16..31) ||
            (first == 192 && second == 168)
        if (isPrivate) {
          return Result.failure(
            IllegalArgumentException("Private or link-local IP addresses are not permitted.")
          )
        }
      }
    }
    return Result.success(trimmed)
  }

  fun validateResolvedHostNotPrivate(host: String) {
    val addresses = InetAddress.getAllByName(host)
    for (addr in addresses) {
      if (
        addr.isLoopbackAddress ||
          addr.isSiteLocalAddress ||
          addr.isLinkLocalAddress ||
          addr.isAnyLocalAddress
      ) {
        throw SecurityException("Target MCP host resolves to a restricted private/local network address.")
      }
    }
  }

  fun buildOAuthAuthorizeUri(
    authorizeEndpoint: String,
    clientId: String,
    redirectUri: String,
    scope: String,
    state: String,
    codeChallenge: String,
  ): Uri {
    return Uri.parse(authorizeEndpoint)
      .buildUpon()
      .appendQueryParameter("client_id", clientId)
      .appendQueryParameter("redirect_uri", redirectUri)
      .appendQueryParameter("response_type", "code")
      .appendQueryParameter("scope", scope)
      .appendQueryParameter("state", state)
      .appendQueryParameter("code_challenge", codeChallenge)
      .appendQueryParameter("code_challenge_method", "S256")
      .build()
  }
}
