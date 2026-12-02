package com.example.data.service

import com.example.data.model.UrlProbeResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

class UrlInspectorService {
  private val client: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(12, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build()

  fun normalizeUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    return if (trimmed.startsWith("http://", ignoreCase = true) ||
      trimmed.startsWith("https://", ignoreCase = true)
    ) {
      trimmed
    } else {
      "https://$trimmed"
    }
  }

  suspend fun probeUrl(rawUrl: String): UrlProbeResult =
    withContext(Dispatchers.IO) {
      val normalized = normalizeUrl(rawUrl)
      if (normalized.isBlank()) {
        return@withContext UrlProbeResult(
          requestedUrl = rawUrl,
          finalUrl = "",
          statusCode = 0,
          statusMessage = "Invalid URL",
          latencyMs = 0L,
          isHttps = false,
          pageTitle = "",
          metaDescription = "",
          hasViewportMeta = false,
          hasWebManifest = false,
          serverHeader = "",
          contentType = "",
          headers = emptyMap(),
          htmlSnippet = "",
          isSuccess = false,
          errorMessage = "Please enter a valid website URL.",
        )
      }

      val startNs = System.nanoTime()
      try {
        val request =
          Request.Builder()
            .url(normalized)
            .header(
              "User-Agent",
              "Mozilla/5.0 (Linux; Android 15; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Web2APKPro/1.0",
            )
            .get()
            .build()

        client.newCall(request).execute().use { response ->
          val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
          val bodyString = response.body?.string().orEmpty()
          val headersMap = linkedMapOf<String, String>()
          for (i in 0 until response.headers.size) {
            headersMap[response.headers.name(i)] = response.headers.value(i)
          }

          val title = extractTagContent(bodyString, "<title[^>]*>(.*?)</title>")
          val description = extractMetaContent(bodyString, "description")
          val hasViewport =
            bodyString.contains("name=\"viewport\"", ignoreCase = true) ||
              bodyString.contains("name='viewport'", ignoreCase = true)
          val hasManifest =
            bodyString.contains("rel=\"manifest\"", ignoreCase = true) ||
              bodyString.contains("rel='manifest'", ignoreCase = true)
          val finalUrl = response.request.url.toString()

          UrlProbeResult(
            requestedUrl = normalized,
            finalUrl = finalUrl,
            statusCode = response.code,
            statusMessage = response.message.ifBlank { httpStatusText(response.code) },
            latencyMs = elapsedMs,
            isHttps = finalUrl.startsWith("https://", ignoreCase = true),
            pageTitle = title.ifBlank { response.request.url.host },
            metaDescription = description,
            hasViewportMeta = hasViewport,
            hasWebManifest = hasManifest,
            serverHeader = response.header("Server").orEmpty(),
            contentType = response.header("Content-Type").orEmpty(),
            headers = headersMap,
            htmlSnippet = bodyString.take(2400),
            isSuccess = response.isSuccessful,
            errorMessage = if (response.isSuccessful) null else "HTTP ${response.code} ${response.message}",
          )
        }
      } catch (e: Exception) {
        val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
        UrlProbeResult(
          requestedUrl = normalized,
          finalUrl = normalized,
          statusCode = 0,
          statusMessage = "Connection Failed",
          latencyMs = elapsedMs,
          isHttps = normalized.startsWith("https://", ignoreCase = true),
          pageTitle = "",
          metaDescription = "",
          hasViewportMeta = false,
          hasWebManifest = false,
          serverHeader = "",
          contentType = "",
          headers = emptyMap(),
          htmlSnippet = "",
          isSuccess = false,
          errorMessage = e.localizedMessage ?: "Unable to reach host",
        )
      }
    }

  suspend fun fetchHtmlBody(rawUrl: String): Result<String> =
    withContext(Dispatchers.IO) {
      val normalized = normalizeUrl(rawUrl)
      if (normalized.isBlank()) {
        return@withContext Result.failure(IllegalArgumentException("Blank URL"))
      }
      runCatching {
        val request =
          Request.Builder()
            .url(normalized)
            .header(
              "User-Agent",
              "Mozilla/5.0 (Linux; Android 15; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Web2APKPro/1.0",
            )
            .get()
            .build()
        client.newCall(request).execute().use { response ->
          if (!response.isSuccessful) {
            error("HTTP ${response.code}: ${response.message}")
          }
          response.body?.string().orEmpty()
        }
      }
    }

  private fun extractTagContent(html: String, regex: String): String {
    val pattern = Pattern.compile(regex, Pattern.CASE_INSENSITIVE or Pattern.DOTALL)
    val matcher = pattern.matcher(html)
    return if (matcher.find()) {
      matcher.group(1)?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
    } else {
      ""
    }
  }

  private fun extractMetaContent(html: String, metaName: String): String {
    val pattern =
      Pattern.compile(
        "<meta[^>]*name=[\"']$metaName[\"'][^>]*content=[\"']([^\"']*)[\"'][^>]*>",
        Pattern.CASE_INSENSITIVE,
      )
    val matcher = pattern.matcher(html)
    return if (matcher.find()) matcher.group(1)?.trim().orEmpty() else ""
  }

  private fun httpStatusText(code: Int): String =
    when (code) {
      200 -> "OK"
      301 -> "Moved Permanently"
      302 -> "Found"
      403 -> "Forbidden"
      404 -> "Not Found"
      500 -> "Internal Server Error"
      else -> "Response $code"
    }
}
