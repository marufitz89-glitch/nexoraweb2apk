package com.example.data.service

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.BuildArtifactEntity
import com.example.data.local.ProjectEntity
import com.example.data.model.BaseTemplate
import com.example.data.model.ExportFormat
import com.example.data.model.ImportedAsset
import com.example.data.model.SigningKeyConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ProjectBundleGenerator(private val context: Context) {
  private val projectsRootDir: File
    get() = File(context.filesDir, "projects").apply { mkdirs() }

  private val snapshotsRootDir: File
    get() = File(context.filesDir, "snapshots").apply { mkdirs() }

  private val buildsRootDir: File
    get() = File(context.filesDir, "builds").apply { mkdirs() }

  fun sanitizePackageSlug(name: String): String {
    val slug =
      name.lowercase()
        .replace(Regex("[^a-z0-9]"), "")
        .take(24)
        .ifBlank { "webapp" }
    return if (slug.first().isDigit()) "app$slug" else slug
  }

  fun serializeAssets(assets: List<ImportedAsset>): String =
    assets.joinToString("\n") { "${it.name}|${it.localPath}|${it.sizeBytes}|${it.mimeType}" }

  fun parseAssets(serialized: String): List<ImportedAsset> {
    if (serialized.isBlank()) return emptyList()
    return serialized.lines().mapNotNull { line ->
      val parts = line.split("|")
      if (parts.size >= 4) {
        ImportedAsset(
          name = parts[0],
          localPath = parts[1],
          sizeBytes = parts[2].toLongOrNull() ?: 0L,
          mimeType = parts[3],
        )
      } else {
        null
      }
    }
  }

  suspend fun importUrisToProject(projectId: String, uris: List<Uri>): List<ImportedAsset> =
    withContext(Dispatchers.IO) {
      val assetDir = File(projectsRootDir, "$projectId/assets").apply { mkdirs() }
      val results = mutableListOf<ImportedAsset>()
      uris.forEachIndexed { index, uri ->
        val displayName = resolveDisplayName(uri) ?: "asset_${System.currentTimeMillis()}_$index"
        val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val destFile = File(assetDir, safeName)
        val mimeType = context.contentResolver.getType(uri) ?: guessMimeType(safeName)
        context.contentResolver.openInputStream(uri)?.use { input ->
          FileOutputStream(destFile).use { output -> input.copyTo(output) }
        }
        if (destFile.exists()) {
          results.add(
            ImportedAsset(
              name = safeName,
              localPath = destFile.absolutePath,
              sizeBytes = destFile.length(),
              mimeType = mimeType,
            )
          )
        }
      }
      results
    }

  suspend fun copyCustomIconToProject(projectId: String, uri: Uri): String? =
    withContext(Dispatchers.IO) {
      runCatching {
        val projectDir = File(projectsRootDir, projectId).apply { mkdirs() }
        val iconFile = File(projectDir, "custom_icon.png")
        context.contentResolver.openInputStream(uri)?.use { input ->
          FileOutputStream(iconFile).use { output -> input.copyTo(output) }
        }
        if (iconFile.exists() && iconFile.length() > 0L) iconFile.absolutePath else null
      }.getOrNull()
    }

  suspend fun saveOfflineSnapshotHtml(
    projectId: String,
    projectName: String,
    websiteUrl: String,
    htmlContent: String?,
  ): Pair<String, Long> =
    withContext(Dispatchers.IO) {
      val snapshotDir = File(snapshotsRootDir, projectId).apply { mkdirs() }
      val snapshotFile = File(snapshotDir, "index.html")
      val contentToWrite =
        if (!htmlContent.isNullOrBlank()) {
          htmlContent
        } else {
          buildFallbackOfflineHtml(projectName, websiteUrl)
        }
      snapshotFile.writeText(contentToWrite, Charsets.UTF_8)
      snapshotFile.absolutePath to snapshotFile.length()
    }

  suspend fun generateImageGalleryHtml(
    projectId: String,
    projectName: String,
    assets: List<ImportedAsset>,
  ): Pair<String, Long> =
    withContext(Dispatchers.IO) {
      val snapshotDir = File(snapshotsRootDir, projectId).apply { mkdirs() }
      val galleryFile = File(snapshotDir, "index.html")
      val imageAssets = assets.filter { it.mimeType.startsWith("image/") || isImageFile(it.name) }
      val galleryCards =
        if (imageAssets.isEmpty()) {
          """
          <div class="empty-card">
            <h3>No gallery images imported yet</h3>
            <p>Import local photos in Project Creation to build an interactive offline gallery.</p>
          </div>
          """.trimIndent()
        } else {
          imageAssets.joinToString("\n") { asset ->
            val fileUrl = "file://${asset.localPath}"
            """
            <figure class="card" onclick="openModal('$fileUrl', '${escapeHtml(asset.name)}')">
              <img src="$fileUrl" alt="${escapeHtml(asset.name)}" loading="lazy" />
              <figcaption>${escapeHtml(asset.name)}</figcaption>
            </figure>
            """.trimIndent()
          }
        }

      val html =
        """
        <!DOCTYPE html>
        <html lang="en">
        <head>
          <meta charset="UTF-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <title>${escapeHtml(projectName)} — Gallery</title>
          <style>
            * { box-sizing: border-box; margin: 0; padding: 0; }
            body { font-family: -apple-system, BlinkMacSystemFont, sans-serif; background: #f4f7ff; color: #0f172a; padding: 16px; }
            header { background: linear-gradient(135deg, #155eef, #0284c7); color: #fff; padding: 20px; border-radius: 18px; margin-bottom: 16px; }
            header h1 { font-size: 20px; margin-bottom: 4px; }
            header p { font-size: 13px; opacity: 0.9; }
            .grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(140px, 1fr)); gap: 12px; }
            .card { background: #fff; border-radius: 14px; overflow: hidden; box-shadow: 0 4px 14px rgba(15,23,42,0.08); cursor: pointer; }
            .card img { width: 100%; height: 140px; object-fit: cover; display: block; }
            .card figcaption { padding: 8px 10px; font-size: 12px; font-weight: 600; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
            .empty-card { background: #fff; border-radius: 16px; padding: 24px; text-align: center; color: #475569; }
            .modal { display: none; position: fixed; inset: 0; background: rgba(8,15,30,0.92); align-items: center; justify-content: center; flex-direction: column; padding: 20px; z-index: 99; }
            .modal.open { display: flex; }
            .modal img { max-width: 100%; max-height: 80vh; border-radius: 12px; }
            .modal p { color: #e2e8f0; margin-top: 12px; font-size: 14px; }
          </style>
        </head>
        <body>
          <header>
            <h1>${escapeHtml(projectName)}</h1>
            <p>${imageAssets.size} bundled media item(s) • Offline Image Gallery</p>
          </header>
          <main class="grid">
            $galleryCards
          </main>
          <div id="modal" class="modal" onclick="this.classList.remove('open')">
            <img id="modalImg" src="" alt="" />
            <p id="modalCaption"></p>
          </div>
          <script>
            function openModal(src, title) {
              document.getElementById('modalImg').src = src;
              document.getElementById('modalCaption').textContent = title;
              document.getElementById('modal').classList.add('open');
            }
          </script>
        </body>
        </html>
        """.trimIndent()

      galleryFile.writeText(html, Charsets.UTF_8)
      galleryFile.absolutePath to galleryFile.length()
    }

  suspend fun generateBuildArtifact(
    project: ProjectEntity,
    exportFormat: ExportFormat,
    signingKey: SigningKeyConfig,
  ): BuildArtifactEntity =
    withContext(Dispatchers.IO) {
      val buildId = UUID.randomUUID().toString().take(8)
      val safeSlug = sanitizePackageSlug(project.name)
      val fileName = "${safeSlug}_${buildId}.${exportFormat.extension}"
      val outFile = File(buildsRootDir, fileName)
      val assets = parseAssets(project.importedAssetsSerialized)

      when (exportFormat) {
        ExportFormat.ANDROID_ZIP -> writeAndroidSourceZip(outFile, project, assets, signingKey)
        ExportFormat.OFFLINE_HTML -> writeOfflineHtmlArtifact(outFile, project)
        ExportFormat.PROJECT_JSON -> writeProjectJsonArtifact(outFile, project, assets, signingKey)
      }

      val sha256 = computeSha256(outFile)
      BuildArtifactEntity(
        id = buildId,
        projectId = project.id,
        projectName = project.name,
        packageName = project.packageName,
        websiteUrl = project.websiteUrl,
        templateId = project.templateId,
        exportFormatId = exportFormat.id,
        artifactPath = outFile.absolutePath,
        artifactSizeBytes = outFile.length(),
        sha256 = sha256,
        signingAlias = signingKey.alias,
        offlineSnapshotIncluded = project.offlineSnapshotEnabled && !project.snapshotPath.isNullOrBlank(),
        createdAt = System.currentTimeMillis(),
      )
    }

  private fun writeAndroidSourceZip(
    outFile: File,
    project: ProjectEntity,
    assets: List<ImportedAsset>,
    signingKey: SigningKeyConfig,
  ) {
    val pkgPath = project.packageName.replace('.', '/')
    val template = BaseTemplate.fromId(project.templateId)
    ZipOutputStream(FileOutputStream(outFile)).use { zip ->
      fun addTextEntry(path: String, content: String) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
      }

      addTextEntry(
        "settings.gradle.kts",
        """
        rootProject.name = "${project.name}"
        include(":app")
        """.trimIndent(),
      )

      addTextEntry(
        "app/build.gradle.kts",
        """
        plugins {
          id("com.android.application")
          id("org.jetbrains.kotlin.android")
        }

        android {
          namespace = "${project.packageName}"
          compileSdk = 35
          defaultConfig {
            applicationId = "${project.packageName}"
            minSdk = 24
            targetSdk = 35
            versionCode = 1
            versionName = "1.0.0"
          }
        }
        """.trimIndent(),
      )

      addTextEntry(
        "app/src/main/AndroidManifest.xml",
        buildGeneratedManifestXml(project),
      )

      addTextEntry(
        "app/src/main/res/values/strings.xml",
        """
        <resources>
            <string name="app_name">${escapeXml(project.name)}</string>
        </resources>
        """.trimIndent(),
      )

      val entryUrl =
        if (project.offlineSnapshotEnabled && !project.snapshotPath.isNullOrBlank()) {
          "file:///android_asset/index.html"
        } else {
          project.websiteUrl.ifBlank { "file:///android_asset/index.html" }
        }

      addTextEntry(
        "app/src/main/java/$pkgPath/MainActivity.kt",
        """
        package ${project.packageName}

        import android.annotation.SuppressLint
        import android.os.Bundle
        import android.webkit.WebView
        import android.webkit.WebViewClient
        import androidx.activity.ComponentActivity

        class MainActivity : ComponentActivity() {
          @SuppressLint("SetJavaScriptEnabled")
          override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            val webView = WebView(this).apply {
              settings.javaScriptEnabled = true
              settings.domStorageEnabled = true
              webViewClient = WebViewClient()
              loadUrl("$entryUrl")
            }
            setContentView(webView)
          }
        }
        """.trimIndent(),
      )

      addTextEntry(
        "signing-config.properties",
        """
        signingMode=${signingKey.mode}
        keyAlias=${signingKey.alias}
        organization=${signingKey.organization}
        sha256=${signingKey.sha256Fingerprint}
        template=${template.id}
        """.trimIndent(),
      )

      addTextEntry(
        "web2apk-project.json",
        buildProjectJsonString(project, assets, signingKey),
      )

      project.snapshotPath?.let { path ->
        val snapFile = File(path)
        if (snapFile.exists()) {
          zip.putNextEntry(ZipEntry("app/src/main/assets/index.html"))
          FileInputStream(snapFile).use { it.copyTo(zip) }
          zip.closeEntry()
        }
      }

      assets.forEach { asset ->
        val f = File(asset.localPath)
        if (f.exists()) {
          zip.putNextEntry(ZipEntry("app/src/main/assets/${asset.name}"))
          FileInputStream(f).use { it.copyTo(zip) }
          zip.closeEntry()
        }
      }
    }
  }

  private fun writeOfflineHtmlArtifact(outFile: File, project: ProjectEntity) {
    val snapFile = project.snapshotPath?.let(::File)
    if (snapFile != null && snapFile.exists()) {
      snapFile.copyTo(outFile, overwrite = true)
    } else {
      outFile.writeText(buildFallbackOfflineHtml(project.name, project.websiteUrl), Charsets.UTF_8)
    }
  }

  private fun writeProjectJsonArtifact(
    outFile: File,
    project: ProjectEntity,
    assets: List<ImportedAsset>,
    signingKey: SigningKeyConfig,
  ) {
    outFile.writeText(buildProjectJsonString(project, assets, signingKey), Charsets.UTF_8)
  }

  fun buildGeneratedManifestXml(project: ProjectEntity): String {
    val fullScreenTheme =
      if (project.templateId == BaseTemplate.FULLSCREEN_KIOSK.id) {
        "@android:style/Theme.DeviceDefault.NoActionBar.Fullscreen"
      } else {
        "@android:style/Theme.DeviceDefault.NoActionBar"
      }
    return """
      <?xml version="1.0" encoding="utf-8"?>
      <manifest xmlns:android="http://schemas.android.com/apk/res/android"
          package="${project.packageName}">

          <uses-permission android:name="android.permission.INTERNET" />
          <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />

          <application
              android:allowBackup="true"
              android:label="${escapeXml(project.name)}"
              android:supportsRtl="true"
              android:theme="$fullScreenTheme">
              <activity
                  android:name=".MainActivity"
                  android:exported="true">
                  <intent-filter>
                      <action android:name="android.intent.action.MAIN" />
                      <category android:name="android.intent.category.LAUNCHER" />
                  </intent-filter>
              </activity>
          </application>
      </manifest>
    """.trimIndent()
  }

  private fun buildProjectJsonString(
    project: ProjectEntity,
    assets: List<ImportedAsset>,
    signingKey: SigningKeyConfig,
  ): String {
    val assetsArray =
      assets.joinToString(",\n    ") {
        """{"name": "${escapeJson(it.name)}", "sizeBytes": ${it.sizeBytes}, "mimeType": "${escapeJson(it.mimeType)}"}"""
      }
    return """
      {
        "schemaVersion": 1,
        "id": "${project.id}",
        "name": "${escapeJson(project.name)}",
        "packageName": "${escapeJson(project.packageName)}",
        "websiteUrl": "${escapeJson(project.websiteUrl)}",
        "template": "${project.templateId}",
        "iconPreset": "${project.iconPresetId}",
        "offlineSnapshotEnabled": ${project.offlineSnapshotEnabled},
        "snapshotSizeBytes": ${project.snapshotSizeBytes},
        "signing": {
          "mode": "${escapeJson(signingKey.mode)}",
          "alias": "${escapeJson(signingKey.alias)}",
          "organization": "${escapeJson(signingKey.organization)}",
          "sha256": "${escapeJson(signingKey.sha256Fingerprint)}"
        },
        "importedAssets": [
          $assetsArray
        ]
      }
    """.trimIndent()
  }

  private fun buildFallbackOfflineHtml(projectName: String, websiteUrl: String): String =
    """
    <!DOCTYPE html>
    <html lang="en">
    <head>
      <meta charset="UTF-8" />
      <meta name="viewport" content="width=device-width, initial-scale=1.0" />
      <title>${escapeHtml(projectName)}</title>
      <style>
        body { font-family: system-ui, sans-serif; background: #f8fafc; color: #0f172a; display: flex; align-items: center; justify-content: center; min-height: 100vh; margin: 0; padding: 24px; }
        .card { max-width: 440px; width: 100%; background: #fff; border-radius: 20px; padding: 28px; box-shadow: 0 12px 32px rgba(21,94,239,0.1); border: 1px solid #dbeafe; }
        .badge { display: inline-block; background: #dbeafe; color: #1d4ed8; font-size: 12px; font-weight: 700; padding: 4px 10px; border-radius: 999px; margin-bottom: 12px; }
        h1 { font-size: 22px; margin: 0 0 8px; }
        p { font-size: 14px; color: #475569; line-height: 1.5; margin: 0 0 16px; }
        code { display: block; background: #f1f5f9; padding: 10px 12px; border-radius: 10px; font-size: 12px; word-break: break-all; }
      </style>
    </head>
    <body>
      <div class="card">
        <span class="badge">Web2APK Pro • Offline Shell</span>
        <h1>${escapeHtml(projectName)}</h1>
        <p>Configured offline fallback shell. Live endpoint target:</p>
        <code>${escapeHtml(websiteUrl.ifBlank { "local://assets/index.html" })}</code>
      </div>
    </body>
    </html>
    """.trimIndent()

  suspend fun calculateCacheSizeBytes(): Long =
    withContext(Dispatchers.IO) {
      dirSize(context.cacheDir) + dirSize(snapshotsRootDir)
    }

  suspend fun clearCaches(): Long =
    withContext(Dispatchers.IO) {
      val freed = calculateCacheSizeBytes()
      context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
      snapshotsRootDir.listFiles()?.forEach { it.deleteRecursively() }
      freed
    }

  fun deleteArtifactFile(path: String) {
    runCatching { File(path).delete() }
  }

  private fun dirSize(dir: File): Long {
    if (!dir.exists()) return 0L
    return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
  }

  private fun computeSha256(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    FileInputStream(file).use { fis ->
      val buffer = ByteArray(8192)
      var read = fis.read(buffer)
      while (read > 0) {
        digest.update(buffer, 0, read)
        read = fis.read(buffer)
      }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
  }

  private fun resolveDisplayName(uri: Uri): String? {
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
      val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
      if (nameIndex >= 0 && cursor.moveToFirst()) {
        return cursor.getString(nameIndex)
      }
    }
    return uri.lastPathSegment
  }

  private fun guessMimeType(name: String): String =
    when (name.substringAfterLast('.', "").lowercase()) {
      "html", "htm" -> "text/html"
      "css" -> "text/css"
      "js" -> "application/javascript"
      "json" -> "application/json"
      "png" -> "image/png"
      "jpg", "jpeg" -> "image/jpeg"
      "webp" -> "image/webp"
      else -> "application/octet-stream"
    }

  private fun isImageFile(name: String): Boolean =
    name.substringAfterLast('.', "").lowercase() in setOf("png", "jpg", "jpeg", "webp", "gif")

  private fun escapeHtml(input: String): String =
    input.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

  private fun escapeXml(input: String): String = escapeHtml(input).replace("'", "&apos;")

  private fun escapeJson(input: String): String =
    input.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
}
