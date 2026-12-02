package com.example.data.service

import com.example.data.local.ProjectEntity
import com.example.data.model.UrlImportProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class ExtractedWebsiteResource(
  val originalRef: String,
  val resolvedUrl: String,
  val targetRelativePath: String,
  val resourceType: String, // "css", "js", "image"
)

data class WebsiteUrlImportResult(
  val finalUrl: String,
  val htmlRelativePath: String,
  val importedAssetCount: Int,
  val failedAssetCount: Int,
  val totalBytes: Long,
)

class UrlWebsiteImporterService(
  private val fileManager: ProjectFileManager,
) {
  companion object {
    private const val MAX_RESOURCES = 25
    private const val MAX_RESOURCE_BYTES = 3L * 1024L * 1024L
    private const val USER_AGENT =
      "Mozilla/5.0 (Linux; Android 15; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Web2APKPro/1.0"

    fun normalizeHttpUrl(raw: String): HttpUrl? {
      val trimmed = raw.trim()
      if (trimmed.isEmpty()) return null
      val withScheme =
        if (trimmed.startsWith("http://", ignoreCase = true) ||
          trimmed.startsWith("https://", ignoreCase = true)
        ) {
          trimmed
        } else {
          "https://$trimmed"
        }
      val parsed = withScheme.toHttpUrlOrNull() ?: return null
      return if (parsed.scheme == "http" || parsed.scheme == "https") parsed else null
    }

    fun extractAssetLinksFromHtml(html: String, baseUrl: String): List<ExtractedWebsiteResource> {
      val base = baseUrl.toHttpUrlOrNull() ?: return emptyList()
      val results = mutableListOf<ExtractedWebsiteResource>()
      val seenUrls = mutableSetOf<String>()
      val usedNames = mutableSetOf<String>()

      fun addCandidate(rawRef: String, type: String, folder: String, defaultExt: String) {
        if (results.size >= MAX_RESOURCES) return
        val cleanRef = rawRef.trim()
        if (cleanRef.isEmpty() ||
          cleanRef.startsWith("data:", ignoreCase = true) ||
          cleanRef.startsWith("javascript:", ignoreCase = true) ||
          cleanRef.startsWith("blob:", ignoreCase = true) ||
          cleanRef.startsWith("#")
        ) {
          return
        }
        val resolved = base.resolve(cleanRef) ?: return
        if (resolved.scheme != "http" && resolved.scheme != "https") return
        val resolvedStr = resolved.toString()
        if (!seenUrls.add(resolvedStr)) return

        val rawName =
          resolved.pathSegments.lastOrNull { it.isNotBlank() }
            ?.substringBefore('?')
            ?.substringBefore('#')
            ?.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .orEmpty()
        var fileName = rawName.ifBlank { "${type}_${results.size + 1}.$defaultExt" }
        if (!fileName.contains('.')) fileName = "$fileName.$defaultExt"
        if (BuildConfigValidator.isDangerousBuildEntry(fileName)) return

        var uniqueRel = if (folder.isEmpty()) fileName else "$folder/$fileName"
        var counter = 1
        while (!usedNames.add(uniqueRel)) {
          val basePart = fileName.substringBeforeLast('.')
          val extPart = fileName.substringAfterLast('.')
          val candidateName = "${basePart}_$counter.$extPart"
          uniqueRel = if (folder.isEmpty()) candidateName else "$folder/$candidateName"
          counter++
        }

        results.add(
          ExtractedWebsiteResource(
            originalRef = cleanRef,
            resolvedUrl = resolvedStr,
            targetRelativePath = uniqueRel,
            resourceType = type,
          )
        )
      }

      val cssRegex =
        Regex("<link[^>]*rel=[\"'][^\"']*stylesheet[^\"']*[\"'][^>]*href=[\"']([^\"']+)[\"'][^>]*>", RegexOption.IGNORE_CASE)
      val cssAltRegex =
        Regex("<link[^>]*href=[\"']([^\"']+)[\"'][^>]*rel=[\"'][^\"']*stylesheet[^\"']*[\"'][^>]*>", RegexOption.IGNORE_CASE)
      val jsRegex =
        Regex("<script[^>]*src=[\"']([^\"']+)[\"'][^>]*>", RegexOption.IGNORE_CASE)
      val imgRegex =
        Regex("<img[^>]*src=[\"']([^\"']+)[\"'][^>]*>", RegexOption.IGNORE_CASE)

      cssRegex.findAll(html).forEach { addCandidate(it.groupValues[1], "css", "assets/css", "css") }
      cssAltRegex.findAll(html).forEach { addCandidate(it.groupValues[1], "css", "assets/css", "css") }
      jsRegex.findAll(html).forEach { addCandidate(it.groupValues[1], "js", "assets/js", "js") }
      imgRegex.findAll(html).forEach { addCandidate(it.groupValues[1], "image", "assets/images", "png") }

      return results
    }

    fun rewriteHtmlAssetLinks(html: String, replacements: Map<String, String>): String {
      var updated = html
      replacements.forEach { (originalRef, localRelPath) ->
        updated =
          updated
            .replace("\"$originalRef\"", "\"$localRelPath\"")
            .replace("'$originalRef'", "'$localRelPath'")
      }
      return updated
    }
  }

  private val client: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(12, TimeUnit.SECONDS)
      .readTimeout(18, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build()

  suspend fun importWebsiteResources(
    project: ProjectEntity,
    rawUrl: String,
    targetHtmlPath: String = "index.html",
    onProgress: (UrlImportProgress) -> Unit,
  ): Result<WebsiteUrlImportResult> =
    withContext(Dispatchers.IO) {
      runCatching {
        val normalizedUrl = normalizeHttpUrl(rawUrl)
        require(normalizedUrl != null) { "Enter a valid http:// or https:// URL." }

        onProgress(
          UrlImportProgress(
            stage = "Fetching HTML from ${normalizedUrl.host}...",
            completedItems = 0,
            totalItems = 1,
            isRunning = true,
          )
        )

        val (finalHttpUrl, htmlBody) = fetchText(normalizedUrl)
        val workspace = fileManager.ensureWorkspaceInitialized(project)
        val extracted = extractAssetLinksFromHtml(htmlBody, finalHttpUrl.toString())

        val totalSteps = 1 + extracted.size
        var completed = 1
        var importedCount = 0
        var failedCount = 0
        var totalBytes = htmlBody.toByteArray(Charsets.UTF_8).size.toLong()
        val replacements = linkedMapOf<String, String>()

        onProgress(
          UrlImportProgress(
            stage = "Discovered ${extracted.size} permitted resource(s)...",
            completedItems = completed,
            totalItems = totalSteps,
            isRunning = true,
          )
        )

        extracted.forEach { res ->
          onProgress(
            UrlImportProgress(
              stage = "Importing ${res.targetRelativePath}...",
              completedItems = completed,
              totalItems = totalSteps,
              isRunning = true,
            )
          )
          val downloadedBytes = downloadBinaryResource(res.resolvedUrl, File(workspace, res.targetRelativePath))
          if (downloadedBytes > 0L) {
            importedCount++
            totalBytes += downloadedBytes
            replacements[res.originalRef] = res.targetRelativePath
          } else {
            failedCount++
          }
          completed++
        }

        val localizedHtml = rewriteHtmlAssetLinks(htmlBody, replacements)
        val safeHtmlRel = BuildConfigValidator.sanitizeHomepageRelativePath(targetHtmlPath)
        fileManager.writeFileText(project.id, safeHtmlRel, localizedHtml).getOrThrow()

        onProgress(
          UrlImportProgress(
            stage = "Completed import ($importedCount asset(s) saved locally).",
            completedItems = totalSteps,
            totalItems = totalSteps,
            isRunning = false,
          )
        )

        WebsiteUrlImportResult(
          finalUrl = finalHttpUrl.toString(),
          htmlRelativePath = safeHtmlRel,
          importedAssetCount = importedCount,
          failedAssetCount = failedCount,
          totalBytes = totalBytes,
        )
      }
    }

  private fun fetchText(httpUrl: HttpUrl): Pair<HttpUrl, String> {
    val request =
      Request.Builder()
        .url(httpUrl)
        .header("User-Agent", USER_AGENT)
        .get()
        .build()
    client.newCall(request).execute().use { response ->
      if (!response.isSuccessful) {
        error("HTTP ${response.code}: ${response.message}")
      }
      val body = response.body?.string().orEmpty()
      return response.request.url to body
    }
  }

  private fun downloadBinaryResource(url: String, destFile: File): Long {
    val httpUrl = url.toHttpUrlOrNull() ?: return 0L
    if (httpUrl.scheme != "http" && httpUrl.scheme != "https") return 0L
    return runCatching {
      val request =
        Request.Builder()
          .url(httpUrl)
          .header("User-Agent", USER_AGENT)
          .get()
          .build()
      client.newCall(request).execute().use { response ->
        if (!response.isSuccessful) return@use 0L
        val body = response.body ?: return@use 0L
        val contentLength = body.contentLength()
        if (contentLength > MAX_RESOURCE_BYTES) return@use 0L

        destFile.parentFile?.mkdirs()
        var written = 0L
        body.byteStream().use { input ->
          FileOutputStream(destFile).use { output ->
            val buf = ByteArray(8192)
            var read = input.read(buf)
            while (read > 0) {
              written += read
              if (written > MAX_RESOURCE_BYTES) {
                output.close()
                destFile.delete()
                return@use 0L
              }
              output.write(buf, 0, read)
              read = input.read(buf)
            }
          }
        }
        written
      }
    }.getOrDefault(0L)
  }

}
