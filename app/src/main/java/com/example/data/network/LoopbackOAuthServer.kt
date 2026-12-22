package com.example.data.network

import android.net.Uri
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * RFC 8252 Section 7.3 Ephemeral Loopback OAuth Callback Listener on 127.0.0.1:48101.
 * Matches GitHub OAuth Apps configured with `http://127.0.0.1:48101/callback`.
 * Binds strictly to loopback `127.0.0.1`, accepts a single callback within 180 seconds,
 * serves a static zero-interpolation HTML completion page, and closes immediately.
 */
object LoopbackOAuthServer {
  const val LOOPBACK_PORT = 48101
  const val LOOPBACK_REDIRECT_URI = "http://127.0.0.1:48101/callback"

  private const val STATIC_COMPLETION_HTML =
    """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1" />
<title>Copilot IDE — OAuth Complete</title>
<style>
  body { background:#0B1020; color:#E2E8F0; font-family:sans-serif; display:flex; align-items:center; justify-content:center; height:100vh; margin:0; }
  .card { background:#11182E; border:1px solid #2B3B66; border-radius:14px; padding:24px; max-width:340px; text-align:center; }
  a { display:inline-block; margin-top:14px; padding:10px 18px; background:#38BDF8; color:#0B1020; text-decoration:none; font-weight:bold; border-radius:8px; }
</style>
</head>
<body>
  <div class="card">
    <h3>GitHub Authorization Received</h3>
    <p>Completing token exchange inside Copilot IDE...</p>
    <a href="copilotide://oauth/return">Return to Copilot IDE</a>
  </div>
</body>
</html>"""

  suspend fun awaitSingleLoopbackCallback(timeoutMs: Int = 180_000): Result<Uri> =
    withContext(Dispatchers.IO) {
      var server: ServerSocket? = null
      try {
        server = ServerSocket(LOOPBACK_PORT, 1, InetAddress.getByName("127.0.0.1"))
        server.soTimeout = timeoutMs
        val client = server.accept()
        client.use { socket ->
          socket.soTimeout = 10_000
          val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
          val requestLine = reader.readLine().orEmpty()
          // Example: GET /callback?code=abc&state=xyz HTTP/1.1
          val pathAndQuery =
            requestLine.split(" ").getOrNull(1)
              ?: return@withContext Result.failure(
                IllegalStateException("Malformed HTTP callback on loopback port.")
              )

          val bodyBytes = STATIC_COMPLETION_HTML.toByteArray(Charsets.UTF_8)
          val headers =
            "HTTP/1.1 200 OK\r\n" +
              "Content-Type: text/html; charset=utf-8\r\n" +
              "Content-Length: ${bodyBytes.size}\r\n" +
              "Cache-Control: no-store\r\n" +
              "Connection: close\r\n\r\n"
          val out = socket.getOutputStream()
          out.write(headers.toByteArray(Charsets.UTF_8))
          out.write(bodyBytes)
          out.flush()

          val callbackUri = Uri.parse("http://127.0.0.1:$LOOPBACK_PORT$pathAndQuery")
          Result.success(callbackUri)
        }
      } catch (e: Exception) {
        Result.failure(e)
      } finally {
        runCatching { server?.close() }
      }
    }
}
