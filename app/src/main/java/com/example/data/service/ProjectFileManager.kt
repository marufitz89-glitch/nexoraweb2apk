package com.example.data.service

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.example.data.local.ProjectEntity
import com.example.data.model.BaseTemplate
import com.example.data.model.FileCategory
import com.example.data.model.FolderImportResult
import com.example.data.model.ProjectFileItem
import com.example.data.model.ZipImportResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ProjectFileManager internal constructor(
  private val appFilesDir: File,
  private val appCacheDir: File,
  private val contentResolver: android.content.ContentResolver?,
) {
  constructor(context: Context) : this(
    appFilesDir = context.filesDir,
    appCacheDir = context.cacheDir,
    contentResolver = context.contentResolver,
  )

  companion object {
    private const val MAX_ZIP_ENTRIES = 500
    private const val MAX_ZIP_ENTRY_BYTES = 20L * 1024L * 1024L
    private const val MAX_ZIP_TOTAL_BYTES = 50L * 1024L * 1024L
  }

  private val projectsRootDir: File
    get() = File(appFilesDir, "projects").apply { mkdirs() }

  private val snapshotsRootDir: File
    get() = File(appFilesDir, "snapshots").apply { mkdirs() }

  private val exportsCacheDir: File
    get() = File(appCacheDir, "exports").apply { mkdirs() }

  fun getRemoteArtifactsDir(): File =
    File(appFilesDir, "builds/remote").apply { mkdirs() }

  fun getProjectRootDir(projectId: String): File =
    File(projectsRootDir, sanitizeSegment(projectId)).apply { mkdirs() }

  fun getWorkspaceDir(projectId: String): File =
    File(getProjectRootDir(projectId), "workspace").apply { mkdirs() }

  fun getWorkspaceEntryHtml(projectId: String, homepageRelativePath: String = "index.html"): File {
    val workspace = getWorkspaceDir(projectId)
    val safeRel = BuildConfigValidator.sanitizeHomepageRelativePath(homepageRelativePath)
    val candidate =
      runCatching { resolveSafeRelativeFile(workspace, safeRel) }.getOrNull()
    return if (candidate != null && candidate.exists() && candidate.isFile) {
      candidate
    } else {
      File(workspace, "index.html")
    }
  }

  suspend fun ensureWorkspaceInitialized(project: ProjectEntity): File =
    withContext(Dispatchers.IO) {
      val workspace = getWorkspaceDir(project.id)
      File(workspace, "assets/images").mkdirs()
      File(workspace, "assets/media").mkdirs()

      val indexFile = File(workspace, "index.html")
      val cssFile = File(workspace, "style.css")
      val jsFile = File(workspace, "app.js")

      if (!cssFile.exists()) {
        cssFile.writeText(defaultStarterCss(), Charsets.UTF_8)
      }
      if (!jsFile.exists()) {
        jsFile.writeText(defaultStarterJs(project.name), Charsets.UTF_8)
      }
      if (!indexFile.exists()) {
        val snapshotFile = project.snapshotPath?.let(::File)?.takeIf { it.exists() }
        if (snapshotFile != null && snapshotFile.length() > 0L) {
          snapshotFile.copyTo(indexFile, overwrite = true)
        } else {
          indexFile.writeText(defaultStarterHtml(project), Charsets.UTF_8)
        }
      }

      // Copy any Phase 1 imported assets that aren't in workspace yet
      val assetsDir = File(getProjectRootDir(project.id), "assets")
      if (assetsDir.exists()) {
        assetsDir.listFiles()?.forEach { legacyAsset ->
          if (legacyAsset.isFile) {
            val category = FileCategory.fromFileName(legacyAsset.name)
            val targetDir =
              when (category) {
                FileCategory.IMAGE -> File(workspace, "assets/images")
                FileCategory.MEDIA -> File(workspace, "assets/media")
                FileCategory.PDF -> File(workspace, "assets/docs")
                else -> workspace
              }.apply { mkdirs() }
            val dest = File(targetDir, legacyAsset.name)
            if (!dest.exists()) {
              legacyAsset.copyTo(dest)
            }
          }
        }
      }

      workspace
    }

  suspend fun listWorkspaceFiles(project: ProjectEntity): List<ProjectFileItem> =
    withContext(Dispatchers.IO) {
      val workspace = ensureWorkspaceInitialized(project)
      val items = mutableListOf<ProjectFileItem>()
      workspace.walkTopDown()
        .filter { it.isFile }
        .forEach { file ->
          val rel = file.relativeTo(workspace).invariantSeparatorsPath
          val category = categorizeFile(file.name, rel)
          items.add(
            ProjectFileItem(
              name = file.name,
              relativePath = rel,
              absolutePath = file.absolutePath,
              category = category,
              mimeTypeLabel = describeFileType(file.name, category),
              sizeBytes = file.length(),
              lastModified = file.lastModified(),
            )
          )
        }
      items.sortedWith(compareBy<ProjectFileItem> { it.category.ordinal }.thenBy { it.name.lowercase() })
    }

  suspend fun createNewFile(
    project: ProjectEntity,
    category: FileCategory,
    rawFileName: String,
    initialContent: String? = null,
  ): Result<ProjectFileItem> =
    withContext(Dispatchers.IO) {
      runCatching {
        val workspace = ensureWorkspaceInitialized(project)
        val cleanName = sanitizeFileName(rawFileName)
        require(cleanName.isNotBlank()) { "File name cannot be empty." }
        val finalName =
          if (cleanName.contains('.')) cleanName else "$cleanName.${category.defaultExtension}"

        val targetDir =
          if (category.targetSubdir.isBlank()) workspace
          else File(workspace, category.targetSubdir).apply { mkdirs() }
        val destFile = safeChildFile(workspace, targetDir, finalName)
        require(!destFile.exists()) { "A file named \"$finalName\" already exists." }

        val content =
          initialContent ?: when (category) {
            FileCategory.HTML -> defaultPageHtml(finalName.substringBeforeLast('.'), project.name)
            FileCategory.CSS -> "/* Stylesheet: $finalName */\n"
            FileCategory.JS -> "// Script: $finalName\nconsole.log('${escapeJs(finalName)} loaded');\n"
            else -> ""
          }
        destFile.writeText(content, Charsets.UTF_8)

        val rel = destFile.relativeTo(workspace).invariantSeparatorsPath
        ProjectFileItem(
          name = destFile.name,
          relativePath = rel,
          absolutePath = destFile.absolutePath,
          category = category,
          mimeTypeLabel = describeFileType(destFile.name, category),
          sizeBytes = destFile.length(),
          lastModified = destFile.lastModified(),
        )
      }
    }

  suspend fun readFileText(projectId: String, relativePath: String): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val workspace = getWorkspaceDir(projectId)
        val target = resolveSafeRelativeFile(workspace, relativePath)
        require(target.exists() && target.isFile) { "File not found: $relativePath" }
        target.readText(Charsets.UTF_8)
      }
    }

  suspend fun writeFileText(
    projectId: String,
    relativePath: String,
    content: String,
  ): Result<Long> =
    withContext(Dispatchers.IO) {
      runCatching {
        val workspace = getWorkspaceDir(projectId)
        val target = resolveSafeRelativeFile(workspace, relativePath)
        target.parentFile?.mkdirs()
        target.writeText(content, Charsets.UTF_8)
        target.length()
      }
    }

  suspend fun renameFile(
    projectId: String,
    relativePath: String,
    rawNewName: String,
  ): Result<ProjectFileItem> =
    withContext(Dispatchers.IO) {
      runCatching {
        val workspace = getWorkspaceDir(projectId)
        val src = resolveSafeRelativeFile(workspace, relativePath)
        require(src.exists() && src.isFile) { "File no longer exists." }

        val cleanName = sanitizeFileName(rawNewName)
        require(cleanName.isNotBlank()) { "File name cannot be empty." }

        val parentDir = src.parentFile ?: workspace
        val dest = safeChildFile(workspace, parentDir, cleanName)
        require(!dest.exists()) { "A file named \"$cleanName\" already exists." }
        check(src.renameTo(dest)) { "Unable to rename file." }

        val rel = dest.relativeTo(workspace).invariantSeparatorsPath
        val category = categorizeFile(dest.name, rel)
        ProjectFileItem(
          name = dest.name,
          relativePath = rel,
          absolutePath = dest.absolutePath,
          category = category,
          mimeTypeLabel = describeFileType(dest.name, category),
          sizeBytes = dest.length(),
          lastModified = dest.lastModified(),
        )
      }
    }

  suspend fun deleteFile(projectId: String, relativePath: String): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        val workspace = getWorkspaceDir(projectId)
        val target = resolveSafeRelativeFile(workspace, relativePath)
        if (target.exists()) {
          check(target.delete()) { "Failed to delete ${target.name}." }
        }
      }
    }

  suspend fun importFilesFromUris(
    project: ProjectEntity,
    uris: List<Uri>,
    forcedCategory: FileCategory? = null,
  ): Result<List<ProjectFileItem>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val workspace = ensureWorkspaceInitialized(project)
        val imported = mutableListOf<ProjectFileItem>()
        uris.forEachIndexed { index, uri ->
          val resolver = contentResolver ?: error("ContentResolver unavailable.")
          val displayName = resolveDisplayName(uri) ?: "imported_${System.currentTimeMillis()}_$index"
          val safeName = sanitizeFileName(displayName).ifBlank { "file_$index" }
          val mime = resolver.getType(uri).orEmpty()
          val category =
            forcedCategory
              ?: FileCategory.fromFileName(safeName)
              ?: categoryFromMime(mime)
              ?: FileCategory.HTML

          val targetDir =
            if (category.targetSubdir.isBlank()) workspace
            else File(workspace, category.targetSubdir).apply { mkdirs() }
          val destFile = uniqueTargetFile(workspace, targetDir, safeName)

          val inputStream = resolver.openInputStream(uri)
            ?: error("Cannot open selected file: $safeName")
          inputStream.use { input ->
            FileOutputStream(destFile).use { output -> input.copyTo(output) }
          }

          val rel = destFile.relativeTo(workspace).invariantSeparatorsPath
          imported.add(
            ProjectFileItem(
              name = destFile.name,
              relativePath = rel,
              absolutePath = destFile.absolutePath,
              category = category,
              mimeTypeLabel = describeFileType(destFile.name, category),
              sizeBytes = destFile.length(),
              lastModified = destFile.lastModified(),
            )
          )
        }
        imported
      }
    }

  suspend fun importZipSafely(project: ProjectEntity, zipUri: Uri): Result<ZipImportResult> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resolver = contentResolver ?: error("ContentResolver unavailable.")
        val inputStream = resolver.openInputStream(zipUri)
          ?: error("Unable to open ZIP archive.")
        extractZipInputStreamSafely(project, inputStream)
      }
    }

  suspend fun extractZipInputStreamSafely(
    project: ProjectEntity,
    inputStream: java.io.InputStream,
  ): ZipImportResult =
    withContext(Dispatchers.IO) {
      val workspace = ensureWorkspaceInitialized(project)
      val workspaceCanonical = workspace.canonicalFile

      var entryCount = 0
      var extractedCount = 0
      var skippedUnsafeCount = 0
      var totalBytes = 0L

      ZipInputStream(BufferedInputStream(inputStream)).use { zis ->
        var entry: ZipEntry? = zis.nextEntry
        while (entry != null) {
          entryCount++
          if (entryCount > MAX_ZIP_ENTRIES) {
            error("ZIP archive exceeds safe limit of $MAX_ZIP_ENTRIES entries.")
          }

          val rawName = entry.name.replace('\\', '/').trimStart('/')
          if (rawName.isBlank() || rawName.contains("..") || rawName.startsWith("__MACOSX/")) {
            if (rawName.contains("..")) skippedUnsafeCount++
            zis.closeEntry()
            entry = zis.nextEntry
            continue
          }

          if (entry.isDirectory) {
            val dirTarget = File(workspaceCanonical, rawName).canonicalFile
            if (dirTarget.path.startsWith(workspaceCanonical.path + File.separator)) {
              dirTarget.mkdirs()
            } else {
              skippedUnsafeCount++
            }
            zis.closeEntry()
            entry = zis.nextEntry
            continue
          }

          val fileName = sanitizeFileName(rawName.substringAfterLast('/'))
          val normalizedRelPath = routeZipEntryPath(rawName, fileName)
          val destFile = File(workspaceCanonical, normalizedRelPath).canonicalFile

          if (!destFile.path.startsWith(workspaceCanonical.path + File.separator)) {
            skippedUnsafeCount++
            zis.closeEntry()
            entry = zis.nextEntry
            continue
          }

          destFile.parentFile?.mkdirs()
          val buffer = ByteArray(8192)
          var entryBytes = 0L
          FileOutputStream(destFile).use { out ->
            var read = zis.read(buffer)
            while (read > 0) {
              entryBytes += read
              totalBytes += read
              if (entryBytes > MAX_ZIP_ENTRY_BYTES || totalBytes > MAX_ZIP_TOTAL_BYTES) {
                out.close()
                destFile.delete()
                error("ZIP archive exceeds safe uncompressed size limit (50 MB).")
              }
              out.write(buffer, 0, read)
              read = zis.read(buffer)
            }
          }
          extractedCount++
          zis.closeEntry()
          entry = zis.nextEntry
        }
      }

      ZipImportResult(
        extractedCount = extractedCount,
        skippedUnsafeCount = skippedUnsafeCount,
        totalBytes = totalBytes,
      )
    }

  suspend fun createProjectExportZip(project: ProjectEntity): Result<File> =
    withContext(Dispatchers.IO) {
      runCatching {
        val workspace = ensureWorkspaceInitialized(project)
        val slug = project.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "project" }
        val outFile = File(exportsCacheDir, "${slug}_${project.id}.zip")
        if (outFile.exists()) outFile.delete()

        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
          workspace.walkTopDown()
            .filter { it.isFile }
            .forEach { file ->
              val rel = file.relativeTo(workspace).invariantSeparatorsPath
              zip.putNextEntry(ZipEntry(rel))
              FileInputStream(file).use { it.copyTo(zip) }
              zip.closeEntry()
            }

          // Include project metadata manifest alongside web source files
          zip.putNextEntry(ZipEntry("web2apk-metadata.json"))
          val metadataJson =
            """
            {
              "id": "${project.id}",
              "name": "${escapeJson(project.name)}",
              "packageName": "${escapeJson(project.packageName)}",
              "websiteUrl": "${escapeJson(project.websiteUrl)}",
              "templateId": "${project.templateId}",
              "createdAt": ${project.createdAt},
              "updatedAt": ${project.updatedAt}
            }
            """.trimIndent()
          zip.write(metadataJson.toByteArray(Charsets.UTF_8))
          zip.closeEntry()
        }
        outFile
      }
    }

  suspend fun createBuildWorkspaceZip(project: ProjectEntity): Result<File> =
    withContext(Dispatchers.IO) {
      runCatching {
        val workspace = ensureWorkspaceInitialized(project)
        val outFile = File(exportsCacheDir, "build_payload_${project.id}.zip")
        if (outFile.exists()) outFile.delete()

        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
          workspace.walkTopDown()
            .filter { it.isFile }
            .forEach { file ->
              val rel = file.relativeTo(workspace).invariantSeparatorsPath
              if (!BuildConfigValidator.isDangerousBuildEntry(rel)) {
                zip.putNextEntry(ZipEntry(rel))
                FileInputStream(file).use { it.copyTo(zip) }
                zip.closeEntry()
              }
            }
        }
        outFile
      }
    }

  suspend fun importFolderFromTreeUri(
    project: ProjectEntity,
    treeUri: Uri,
  ): Result<FolderImportResult> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resolver = contentResolver ?: error("ContentResolver unavailable.")
        val workspace = ensureWorkspaceInitialized(project)
        val workspaceCanonical = workspace.canonicalFile
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)

        var importedCount = 0
        var skippedCount = 0
        var totalBytes = 0L

        fun walkFolder(docId: String, relativePrefix: String, depth: Int) {
          if (depth > 8 || importedCount >= MAX_ZIP_ENTRIES) return
          val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
          val projection =
            arrayOf(
              DocumentsContract.Document.COLUMN_DOCUMENT_ID,
              DocumentsContract.Document.COLUMN_DISPLAY_NAME,
              DocumentsContract.Document.COLUMN_MIME_TYPE,
            )
          resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)

            while (cursor.moveToNext()) {
              if (importedCount >= MAX_ZIP_ENTRIES) break
              val childDocId = if (idIdx >= 0) cursor.getString(idIdx) else continue
              val rawName = if (nameIdx >= 0) cursor.getString(nameIdx) else continue
              val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""

              val cleanSegment = sanitizeFileName(rawName)
              if (cleanSegment.isBlank() || cleanSegment.startsWith(".")) {
                skippedCount++
                continue
              }

              val childRel =
                if (relativePrefix.isEmpty()) cleanSegment else "$relativePrefix/$cleanSegment"

              if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                val dirTarget = File(workspaceCanonical, childRel).canonicalFile
                if (dirTarget.path.startsWith(workspaceCanonical.path + File.separator)) {
                  dirTarget.mkdirs()
                  walkFolder(childDocId, childRel, depth + 1)
                } else {
                  skippedCount++
                }
              } else {
                if (BuildConfigValidator.isDangerousBuildEntry(childRel)) {
                  skippedCount++
                  continue
                }
                val destFile = File(workspaceCanonical, childRel).canonicalFile
                if (!destFile.path.startsWith(workspaceCanonical.path + File.separator)) {
                  skippedCount++
                  continue
                }
                destFile.parentFile?.mkdirs()
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childDocId)
                val inputStream = resolver.openInputStream(docUri)
                if (inputStream == null) {
                  skippedCount++
                  continue
                }
                var entryBytes = 0L
                val buf = ByteArray(8192)
                var aborted = false
                inputStream.use { input ->
                  FileOutputStream(destFile).use { output ->
                    var read = input.read(buf)
                    while (read > 0) {
                      entryBytes += read
                      totalBytes += read
                      if (entryBytes > MAX_ZIP_ENTRY_BYTES || totalBytes > MAX_ZIP_TOTAL_BYTES) {
                        aborted = true
                        break
                      }
                      output.write(buf, 0, read)
                      read = input.read(buf)
                    }
                  }
                }
                if (aborted) {
                  destFile.delete()
                  error("Selected folder exceeds safe 50 MB import limit.")
                }
                importedCount++
              }
            }
          }
        }

        walkFolder(rootDocId, "", 0)
        FolderImportResult(
          importedCount = importedCount,
          skippedUnsafeCount = skippedCount,
          totalBytes = totalBytes,
        )
      }
    }

  suspend fun duplicateProjectFiles(srcProjectId: String, destProjectId: String) =
    withContext(Dispatchers.IO) {
      val srcDir = getProjectRootDir(srcProjectId)
      val destDir = getProjectRootDir(destProjectId)
      if (srcDir.exists()) {
        srcDir.copyRecursively(destDir, overwrite = true)
      }
      val srcSnap = File(snapshotsRootDir, sanitizeSegment(srcProjectId))
      if (srcSnap.exists()) {
        val destSnap = File(snapshotsRootDir, sanitizeSegment(destProjectId))
        srcSnap.copyRecursively(destSnap, overwrite = true)
      }
    }

  suspend fun deleteProjectFiles(projectId: String) =
    withContext(Dispatchers.IO) {
      val safeId = sanitizeSegment(projectId)
      File(projectsRootDir, safeId).deleteRecursively()
      File(snapshotsRootDir, safeId).deleteRecursively()
    }

  private fun routeZipEntryPath(rawRelPath: String, fileName: String): String {
    val cleanSegments =
      rawRelPath.split('/')
        .filter { it.isNotBlank() && it != "." && it != ".." }
        .map { sanitizeFileName(it) }
        .filter { it.isNotBlank() }

    if (cleanSegments.isEmpty()) return fileName
    if (cleanSegments.size == 1) {
      val category = FileCategory.fromFileName(fileName)
      return when (category) {
        FileCategory.IMAGE -> "assets/images/$fileName"
        FileCategory.MEDIA -> "assets/media/$fileName"
        FileCategory.PDF -> "assets/docs/$fileName"
        else -> fileName
      }
    }
    return cleanSegments.joinToString("/")
  }

  private fun categorizeFile(fileName: String, relativePath: String): FileCategory {
    FileCategory.fromFileName(fileName)?.let { return it }
    return when {
      relativePath.startsWith("assets/images/") -> FileCategory.IMAGE
      relativePath.startsWith("assets/media/") -> FileCategory.MEDIA
      relativePath.startsWith("assets/docs/") -> FileCategory.PDF
      else -> FileCategory.HTML
    }
  }

  private fun categoryFromMime(mime: String): FileCategory? =
    when {
      mime.startsWith("image/") -> FileCategory.IMAGE
      mime.startsWith("video/") || mime.startsWith("audio/") -> FileCategory.MEDIA
      mime == "application/pdf" -> FileCategory.PDF
      mime.contains("html") -> FileCategory.HTML
      mime.contains("css") -> FileCategory.CSS
      mime.contains("javascript") || mime.contains("json") -> FileCategory.JS
      else -> null
    }

  private fun describeFileType(fileName: String, category: FileCategory): String {
    val ext = fileName.substringAfterLast('.', "").uppercase()
    return if (ext.isNotBlank() && ext != fileName.uppercase()) {
      "${category.label} ($ext)"
    } else {
      category.label
    }
  }

  private fun resolveSafeRelativeFile(workspace: File, relativePath: String): File {
    val workspaceCanonical = workspace.canonicalFile
    val target = File(workspaceCanonical, relativePath).canonicalFile
    require(target.path.startsWith(workspaceCanonical.path + File.separator)) {
      "Unsafe path rejected: $relativePath"
    }
    return target
  }

  private fun safeChildFile(workspace: File, parentDir: File, fileName: String): File {
    val workspaceCanonical = workspace.canonicalFile
    val target = File(parentDir, fileName).canonicalFile
    require(target.path.startsWith(workspaceCanonical.path + File.separator)) {
      "Unsafe file name rejected: $fileName"
    }
    return target
  }

  private fun uniqueTargetFile(workspace: File, parentDir: File, fileName: String): File {
    var candidate = safeChildFile(workspace, parentDir, fileName)
    if (!candidate.exists()) return candidate
    val base = fileName.substringBeforeLast('.', fileName)
    val ext = fileName.substringAfterLast('.', "")
    var counter = 1
    while (candidate.exists()) {
      val nextName = if (ext.isNotBlank() && base != fileName) "${base}_$counter.$ext" else "${fileName}_$counter"
      candidate = safeChildFile(workspace, parentDir, nextName)
      counter++
    }
    return candidate
  }

  private fun resolveDisplayName(uri: Uri): String? {
    contentResolver?.query(uri, null, null, null, null)?.use { cursor ->
      val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
      if (idx >= 0 && cursor.moveToFirst()) {
        return cursor.getString(idx)
      }
    }
    return uri.lastPathSegment?.substringAfterLast('/')
  }

  private fun sanitizeSegment(input: String): String =
    input.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "default" }

  private fun sanitizeFileName(input: String): String =
    input.trim()
      .replace('/', '_')
      .replace('\\', '_')
      .replace("..", "")
      .replace(Regex("[^a-zA-Z0-9._\\- ]"), "_")
      .trim()

  private fun defaultStarterHtml(project: ProjectEntity): String {
    val subtitle =
      if (project.websiteUrl.isNotBlank()) "Connected endpoint: ${escapeHtml(project.websiteUrl)}"
      else "Template: ${BaseTemplate.fromId(project.templateId).title}"
    return """
      <!DOCTYPE html>
      <html lang="en">
      <head>
        <meta charset="UTF-8" />
        <meta name="viewport" content="width=device-width, initial-scale=1.0" />
        <title>${escapeHtml(project.name)}</title>
        <link rel="stylesheet" href="style.css" />
      </head>
      <body>
        <main class="shell">
          <span class="badge">Web2APK Pro Workspace</span>
          <h1>${escapeHtml(project.name)}</h1>
          <p>$subtitle</p>
          <button id="pingBtn" class="btn">Test App Script</button>
          <p id="statusMsg" class="status"></p>
        </main>
        <script src="app.js"></script>
      </body>
      </html>
    """.trimIndent()
  }

  private fun defaultPageHtml(title: String, projectName: String): String =
    """
    <!DOCTYPE html>
    <html lang="en">
    <head>
      <meta charset="UTF-8" />
      <meta name="viewport" content="width=device-width, initial-scale=1.0" />
      <title>${escapeHtml(title)} • ${escapeHtml(projectName)}</title>
      <link rel="stylesheet" href="style.css" />
    </head>
    <body>
      <main class="shell">
        <h1>${escapeHtml(title)}</h1>
        <p>Created inside ${escapeHtml(projectName)}.</p>
      </main>
      <script src="app.js"></script>
    </body>
    </html>
    """.trimIndent()

  private fun defaultStarterCss(): String =
    """
    * { box-sizing: border-box; margin: 0; padding: 0; }
    body {
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      background: #f6f9ff;
      color: #0f172a;
      min-height: 100vh;
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 20px;
    }
    .shell {
      max-width: 440px;
      width: 100%;
      background: #ffffff;
      border-radius: 20px;
      padding: 24px;
      box-shadow: 0 10px 30px rgba(21, 94, 239, 0.08);
      border: 1px solid #dbeafe;
    }
    .badge {
      display: inline-block;
      background: #dce7ff;
      color: #155eef;
      font-size: 12px;
      font-weight: 700;
      padding: 4px 10px;
      border-radius: 999px;
      margin-bottom: 12px;
    }
    h1 { font-size: 22px; margin-bottom: 8px; }
    p { font-size: 14px; color: #475569; margin-bottom: 16px; line-height: 1.5; }
    .btn {
      background: #155eef;
      color: #ffffff;
      border: none;
      border-radius: 12px;
      padding: 12px 18px;
      font-size: 14px;
      font-weight: 600;
      cursor: pointer;
    }
    .status { margin-top: 12px; font-weight: 600; color: #059669; }
    """.trimIndent()

  private fun defaultStarterJs(projectName: String): String =
    """
    document.addEventListener("DOMContentLoaded", () => {
      const btn = document.getElementById("pingBtn");
      const status = document.getElementById("statusMsg");
      if (btn && status) {
        btn.addEventListener("click", () => {
          status.textContent = "${escapeJs(projectName)} runtime ready!";
        });
      }
    });
    """.trimIndent()

  private fun escapeHtml(input: String): String =
    input.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

  private fun escapeJs(input: String): String =
    input.replace("\\", "\\\\").replace("'", "\\'").replace("\"", "\\\"").replace("\n", " ")

  private fun escapeJson(input: String): String =
    input.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
}
