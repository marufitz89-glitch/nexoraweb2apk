package com.example.data.service

import com.example.BuildConfig
import com.example.data.local.ProjectBuildConfigEntity
import com.example.data.local.ProjectEntity
import com.example.data.model.BackendConnectionState
import com.example.data.model.RemoteBuildStatus
import com.example.data.model.RemoteBuildTarget
import com.example.data.model.RemoteBuildVariant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class RemoteBuildStatusSnapshot(
  val id: String,
  val status: RemoteBuildStatus,
  val progressPercent: Int,
  val logs: String,
  val apkAvailable: Boolean,
  val aabAvailable: Boolean,
  val apkSizeBytes: Long,
  val aabSizeBytes: Long,
  val apkSha256: String?,
  val aabSha256: String?,
  val errorMessage: String?,
)

data class DownloadedArtifactInfo(
  val file: File,
  val sizeBytes: Long,
  val sha256: String,
)

class BuildBackendClient {
  private val client: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(60, TimeUnit.SECONDS)
      .writeTimeout(60, TimeUnit.SECONDS)
      .build()

  fun resolveBackendUrl(customBackendUrl: String): String {
    val custom = customBackendUrl.trim()
    if (custom.isNotBlank()) return custom.trimEnd('/')
    val envUrl = BuildConfig.BUILD_BACKEND_URL.trim()
    return if (envUrl.isBlank() || envUrl.startsWith("MY_")) "" else envUrl.trimEnd('/')
  }

  fun resolveAuthToken(): String {
    val token = BuildConfig.BUILD_BACKEND_TOKEN.trim()
    return if (token.isBlank() || token.startsWith("MY_")) "" else token
  }

  fun isConfigured(customBackendUrl: String): Boolean {
    val url = resolveBackendUrl(customBackendUrl)
    val token = resolveAuthToken()
    return url.isNotBlank() &&
      (url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)) &&
      token.isNotBlank()
  }

  suspend fun checkBackendHealth(customBackendUrl: String): Pair<BackendConnectionState, String> =
    withContext(Dispatchers.IO) {
      val baseUrl = resolveBackendUrl(customBackendUrl)
      val token = resolveAuthToken()
      if (baseUrl.isBlank()) {
        return@withContext BackendConnectionState.NOT_CONNECTED to
          "Backend Not Connected — configure BUILD_BACKEND_URL in Secrets or Build Server Settings."
      }
      if (token.isBlank() || token.startsWith("MY_")) {
        return@withContext BackendConnectionState.NOT_CONNECTED to
          "Backend Not Connected — configure BUILD_BACKEND_TOKEN in AI Studio Secrets."
      }

      runCatching {
        val request =
          Request.Builder()
            .url("$baseUrl/api/health")
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
          when (response.code) {
            200 -> {
              val body = response.body?.string().orEmpty()
              val sdkInfo = runCatching { JSONObject(body).optString("androidSdk", "Ready") }.getOrDefault("Ready")
              BackendConnectionState.CONNECTED to "Connected to Build Worker (SDK: $sdkInfo)"
            }
            401, 403 ->
              BackendConnectionState.UNAUTHORIZED to "Authentication rejected (HTTP ${response.code}). Check BUILD_BACKEND_TOKEN."
            else ->
              BackendConnectionState.NOT_CONNECTED to "Backend Not Connected (HTTP ${response.code})."
          }
        }
      }.getOrElse { err ->
        BackendConnectionState.NOT_CONNECTED to
          "Backend Not Connected — ${err.localizedMessage ?: "host unreachable"}"
      }
    }

  suspend fun submitBuild(
    customBackendUrl: String,
    project: ProjectEntity,
    config: ProjectBuildConfigEntity,
    target: RemoteBuildTarget,
    variant: RemoteBuildVariant,
    workspaceZip: File,
    customIconFile: File?,
  ): Result<RemoteBuildStatusSnapshot> =
    withContext(Dispatchers.IO) {
      runCatching {
        val baseUrl = resolveBackendUrl(customBackendUrl)
        val token = resolveAuthToken()
        require(baseUrl.isNotBlank() && token.isNotBlank() && !token.startsWith("MY_")) {
          "Backend Not Connected: Configure BUILD_BACKEND_URL and BUILD_BACKEND_TOKEN first."
        }
        val validationErrors = BuildConfigValidator.validateBuildConfig(config)
        require(validationErrors.isEmpty()) { validationErrors.first() }
        require(workspaceZip.exists() && workspaceZip.length() > 0L) {
          "Workspace bundle is empty."
        }

        // Security: never serialize signing passwords in client payloads.
        val configJson =
          JSONObject().apply {
            put("projectId", project.id)
            put("appName", config.appName.trim())
            put("packageName", config.packageName.trim())
            put("versionName", config.versionName.trim())
            put("versionCode", config.versionCode)
            put("websiteUrl", project.websiteUrl)
            put("sourceMode", config.sourceMode)
            put("homepage", BuildConfigValidator.sanitizeHomepageRelativePath(config.homepageRelativePath))
            put("themeColorHex", config.themeColorHex)
            put("statusBarColorHex", config.statusBarColorHex)
            put("splashEnabled", config.splashEnabled)
            put("splashDurationMs", config.splashDurationMs)
            put("splashBackgroundHex", config.splashBackgroundHex)
            put("screenOrientation", config.screenOrientation)
            put("targetOutputs", target.id)
            put("buildVariant", variant.id)
            put(
              "webViewSettings",
              JSONObject().apply {
                put("javaScriptEnabled", config.javaScriptEnabled)
                put("domStorageEnabled", config.domStorageEnabled)
                put("fullscreenMode", config.fullscreenMode)
                put("hideTitleBar", config.hideTitleBar)
                put("zoomSupport", config.zoomSupport)
                put("mediaAutoplay", config.mediaAutoplay)
                put("swipeRefresh", config.swipeRefresh)
                put("externalLinksPolicy", config.externalLinksPolicy)
                put("internetPermission", config.internetPermission)
                put("safeBrowsingEnabled", config.safeBrowsingEnabled)
                put("navigationRestriction", config.navigationRestriction)
                put("fileAccessRestriction", config.fileAccessRestriction)
              },
            )
          }.toString()

        val multipart =
          MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
              "config",
              null,
              configJson.toRequestBody("application/json; charset=utf-8".toMediaType()),
            )
            .addFormDataPart(
              "workspace_zip",
              workspaceZip.name,
              workspaceZip.asRequestBody("application/zip".toMediaType()),
            )
            .apply {
              if (customIconFile != null && customIconFile.exists()) {
                addFormDataPart(
                  "app_icon",
                  customIconFile.name,
                  customIconFile.asRequestBody("image/png".toMediaType()),
                )
              }
            }
            .build()

        val request =
          Request.Builder()
            .url("$baseUrl/api/builds")
            .header("Authorization", "Bearer $token")
            .post(multipart)
            .build()

        client.newCall(request).execute().use { response ->
          val bodyText = response.body?.string().orEmpty()
          if (!response.isSuccessful) {
            val serverErr =
              runCatching { JSONObject(bodyText).optString("error") }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
            error(serverErr ?: "Build API returned HTTP ${response.code}")
          }
          parseBuildSnapshot(JSONObject(bodyText))
        }
      }
    }

  suspend fun getBuildStatus(
    customBackendUrl: String,
    buildId: String,
  ): Result<RemoteBuildStatusSnapshot> =
    withContext(Dispatchers.IO) {
      runCatching {
        val baseUrl = resolveBackendUrl(customBackendUrl)
        val token = resolveAuthToken()
        require(baseUrl.isNotBlank() && token.isNotBlank()) { "Backend Not Connected." }

        val request =
          Request.Builder()
            .url("$baseUrl/api/builds/$buildId")
            .header("Authorization", "Bearer $token")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
          val bodyText = response.body?.string().orEmpty()
          if (!response.isSuccessful) {
            error("HTTP ${response.code} polling build $buildId")
          }
          parseBuildSnapshot(JSONObject(bodyText))
        }
      }
    }

  suspend fun downloadArtifact(
    customBackendUrl: String,
    buildId: String,
    type: String, // "apk" or "aab"
    destFile: File,
  ): Result<DownloadedArtifactInfo> =
    withContext(Dispatchers.IO) {
      runCatching {
        val baseUrl = resolveBackendUrl(customBackendUrl)
        val token = resolveAuthToken()
        require(baseUrl.isNotBlank() && token.isNotBlank()) { "Backend Not Connected." }
        require(type == "apk" || type == "aab") { "Unsupported artifact type: $type" }

        val request =
          Request.Builder()
            .url("$baseUrl/api/builds/$buildId/artifact?type=$type")
            .header("Authorization", "Bearer $token")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
          if (!response.isSuccessful) {
            error("Artifact download failed (HTTP ${response.code})")
          }
          val body = response.body ?: error("Empty artifact response")
          destFile.parentFile?.mkdirs()
          body.byteStream().use { input ->
            FileOutputStream(destFile).use { output -> input.copyTo(output) }
          }
        }

        require(destFile.exists() && destFile.length() > 0L) { "Downloaded artifact file is empty." }
        DownloadedArtifactInfo(
          file = destFile,
          sizeBytes = destFile.length(),
          sha256 = computeSha256(destFile),
        )
      }
    }

  private fun parseBuildSnapshot(json: JSONObject): RemoteBuildStatusSnapshot {
    val artifactsObj = json.optJSONObject("artifacts")
    val apkObj = artifactsObj?.optJSONObject("apk")
    val aabObj = artifactsObj?.optJSONObject("aab")
    return RemoteBuildStatusSnapshot(
      id = json.getString("id"),
      status = RemoteBuildStatus.fromId(json.optString("status", "queued")),
      progressPercent = json.optInt("progress", 0).coerceIn(0, 100),
      logs = json.optString("logs", ""),
      apkAvailable = apkObj?.optBoolean("available", false) == true,
      aabAvailable = aabObj?.optBoolean("available", false) == true,
      apkSizeBytes = apkObj?.optLong("sizeBytes", 0L) ?: 0L,
      aabSizeBytes = aabObj?.optLong("sizeBytes", 0L) ?: 0L,
      apkSha256 = apkObj?.optString("sha256", "")?.ifBlank { null },
      aabSha256 = aabObj?.optString("sha256", "")?.ifBlank { null },
      errorMessage = json.optString("error", "").ifBlank { null },
    )
  }

  private fun computeSha256(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    FileInputStream(file).use { fis ->
      val buf = ByteArray(8192)
      var read = fis.read(buf)
      while (read > 0) {
        digest.update(buf, 0, read)
        read = fis.read(buf)
      }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
  }
}
