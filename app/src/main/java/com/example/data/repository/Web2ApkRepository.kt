package com.example.data.repository

import android.net.Uri
import com.example.data.local.AppSettingsState
import com.example.data.local.BuildArtifactEntity
import com.example.data.local.ProjectBuildConfigEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.RemoteBuildJobEntity
import com.example.data.local.SettingsDataStore
import com.example.data.local.Web2ApkDao
import com.example.data.model.BackendConnectionState
import com.example.data.model.BaseTemplate
import com.example.data.model.DeviceWebEngineInfo
import com.example.data.model.ExportFormat
import com.example.data.model.FileCategory
import com.example.data.model.FolderImportResult
import com.example.data.model.ImportedAsset
import com.example.data.model.ProjectFileItem
import com.example.data.model.RemoteBuildTarget
import com.example.data.model.RemoteBuildVariant
import com.example.data.model.SigningKeyConfig
import com.example.data.model.UrlImportProgress
import com.example.data.model.UrlProbeResult
import com.example.data.model.ZipImportResult
import com.example.data.service.BuildBackendClient
import com.example.data.service.DownloadedArtifactInfo
import com.example.data.service.PackageInspectorService
import com.example.data.service.ProjectBundleGenerator
import com.example.data.service.ProjectFileManager
import com.example.data.service.RemoteBuildStatusSnapshot
import com.example.data.service.UrlInspectorService
import com.example.data.service.UrlWebsiteImporterService
import com.example.data.service.WebsiteUrlImportResult
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.util.UUID

class Web2ApkRepository(
  private val dao: Web2ApkDao,
  private val settingsDataStore: SettingsDataStore,
  val urlInspectorService: UrlInspectorService,
  val bundleGenerator: ProjectBundleGenerator,
  private val packageInspectorService: PackageInspectorService,
  val fileManager: ProjectFileManager,
  val urlWebsiteImporterService: UrlWebsiteImporterService = UrlWebsiteImporterService(fileManager),
  val buildBackendClient: BuildBackendClient = BuildBackendClient(),
) {
  val projectsFlow: Flow<List<ProjectEntity>> = dao.observeProjects()
  val buildArtifactsFlow: Flow<List<BuildArtifactEntity>> = dao.observeBuildArtifacts()
  val remoteBuildJobsFlow: Flow<List<RemoteBuildJobEntity>> = dao.observeRemoteBuildJobs()
  val settingsFlow: Flow<AppSettingsState> = settingsDataStore.settingsFlow

  suspend fun getProjectById(id: String): ProjectEntity? = dao.getProjectById(id)

  suspend fun checkUrl(rawUrl: String): UrlProbeResult = urlInspectorService.probeUrl(rawUrl)

  suspend fun inspectDeviceWebEngine(): DeviceWebEngineInfo =
    packageInspectorService.inspectDeviceWebEngine()

  suspend fun createOrBuildUrlProject(
    projectName: String,
    websiteUrl: String,
    template: BaseTemplate,
    iconPresetId: String,
    customIconUri: Uri?,
    offlineSnapshotEnabled: Boolean,
    importedUris: List<Uri>,
    exportFormat: ExportFormat,
    signingKey: SigningKeyConfig,
  ): Pair<ProjectEntity, BuildArtifactEntity> {
    val projectId = UUID.randomUUID().toString().take(8)
    val normalizedUrl =
      if (websiteUrl.isBlank()) "" else urlInspectorService.normalizeUrl(websiteUrl)
    val cleanName =
      projectName.trim().ifBlank {
        normalizedUrl.removePrefix("https://").removePrefix("http://")
          .substringBefore("/").ifBlank { "Web2APK App" }
      }
    val packageName = "com.web2apk.${bundleGenerator.sanitizePackageSlug(cleanName)}"

    val importedAssets =
      if (importedUris.isNotEmpty()) {
        bundleGenerator.importUrisToProject(projectId, importedUris)
      } else {
        emptyList()
      }

    val customIconPath =
      customIconUri?.let { bundleGenerator.copyCustomIconToProject(projectId, it) }

    val probe = if (normalizedUrl.isNotBlank()) urlInspectorService.probeUrl(normalizedUrl) else null

    var snapshotPath: String? = null
    var snapshotSize = 0L

    if (template == BaseTemplate.IMAGE_GALLERY) {
      val (path, size) =
        bundleGenerator.generateImageGalleryHtml(projectId, cleanName, importedAssets)
      snapshotPath = path
      snapshotSize = size
    } else if (offlineSnapshotEnabled) {
      val htmlResult =
        if (normalizedUrl.isNotBlank()) {
          urlInspectorService.fetchHtmlBody(normalizedUrl).getOrNull()
        } else {
          null
        }
      val (path, size) =
        bundleGenerator.saveOfflineSnapshotHtml(projectId, cleanName, normalizedUrl, htmlResult)
      snapshotPath = path
      snapshotSize = size
    }

    val now = System.currentTimeMillis()
    val project =
      ProjectEntity(
        id = projectId,
        name = cleanName,
        packageName = packageName,
        websiteUrl = normalizedUrl,
        templateId = template.id,
        iconPresetId = iconPresetId,
        customIconPath = customIconPath,
        offlineSnapshotEnabled = offlineSnapshotEnabled || template == BaseTemplate.IMAGE_GALLERY,
        snapshotPath = snapshotPath,
        snapshotSizeBytes = snapshotSize,
        importedAssetsSerialized = bundleGenerator.serializeAssets(importedAssets),
        lastCheckStatusCode = probe?.statusCode,
        lastCheckLatencyMs = probe?.latencyMs,
        createdAt = now,
        updatedAt = now,
      )

    fileManager.ensureWorkspaceInitialized(project)
    dao.upsertProject(project)
    val artifact = bundleGenerator.generateBuildArtifact(project, exportFormat, signingKey)
    dao.insertBuildArtifact(artifact)
    return project to artifact
  }

  suspend fun renameProject(project: ProjectEntity, newName: String): Result<ProjectEntity> {
    val trimmed = newName.trim()
    if (trimmed.isBlank()) {
      return Result.failure(IllegalArgumentException("Project name cannot be empty."))
    }
    val newPkg = "com.web2apk.${bundleGenerator.sanitizePackageSlug(trimmed)}"
    val now = System.currentTimeMillis()
    dao.renameProject(project.id, trimmed, newPkg, now)
    return Result.success(
      project.copy(name = trimmed, packageName = newPkg, updatedAt = now)
    )
  }

  suspend fun duplicateProject(project: ProjectEntity): Result<ProjectEntity> =
    runCatching {
      fileManager.ensureWorkspaceInitialized(project)
      val newId = UUID.randomUUID().toString().take(8)
      val copyName = "${project.name} (Copy)"
      val newPkg = "com.web2apk.${bundleGenerator.sanitizePackageSlug(copyName)}"
      val now = System.currentTimeMillis()

      fileManager.duplicateProjectFiles(project.id, newId)

      val newCustomIcon =
        project.customIconPath?.let { oldPath ->
          val migrated = oldPath.replace(project.id, newId)
          if (File(migrated).exists()) migrated else null
        }
      val newSnapshotPath =
        project.snapshotPath?.let { oldPath ->
          val migrated = oldPath.replace(project.id, newId)
          if (File(migrated).exists()) migrated else null
        }

      val duplicated =
        project.copy(
          id = newId,
          name = copyName,
          packageName = newPkg,
          customIconPath = newCustomIcon,
          snapshotPath = newSnapshotPath,
          createdAt = now,
          updatedAt = now,
        )
      dao.upsertProject(duplicated)
      duplicated
    }

  suspend fun rebuildProject(
    project: ProjectEntity,
    exportFormat: ExportFormat,
    signingKey: SigningKeyConfig,
  ): BuildArtifactEntity {
    var updatedProject = project.copy(updatedAt = System.currentTimeMillis())
    if (updatedProject.offlineSnapshotEnabled && updatedProject.websiteUrl.isNotBlank() &&
      updatedProject.templateId != BaseTemplate.IMAGE_GALLERY.id
    ) {
      val html = urlInspectorService.fetchHtmlBody(updatedProject.websiteUrl).getOrNull()
      val (path, size) =
        bundleGenerator.saveOfflineSnapshotHtml(
          updatedProject.id,
          updatedProject.name,
          updatedProject.websiteUrl,
          html,
        )
      updatedProject = updatedProject.copy(snapshotPath = path, snapshotSizeBytes = size)
      dao.upsertProject(updatedProject)
    }
    val artifact = bundleGenerator.generateBuildArtifact(updatedProject, exportFormat, signingKey)
    dao.insertBuildArtifact(artifact)
    return artifact
  }

  suspend fun deleteProject(projectId: String) {
    dao.deleteBuildArtifactsByProjectId(projectId)
    dao.deleteBuildConfigByProjectId(projectId)
    dao.deleteRemoteBuildJobsByProjectId(projectId)
    dao.deleteProjectById(projectId)
    fileManager.deleteProjectFiles(projectId)
  }

  suspend fun deleteBuildArtifact(artifact: BuildArtifactEntity) {
    bundleGenerator.deleteArtifactFile(artifact.artifactPath)
    dao.deleteBuildArtifactById(artifact.id)
  }

  // --- Phase 2 File Manager Operations ---

  suspend fun listProjectFiles(project: ProjectEntity): List<ProjectFileItem> =
    fileManager.listWorkspaceFiles(project)

  suspend fun createProjectFile(
    project: ProjectEntity,
    category: FileCategory,
    fileName: String,
  ): Result<ProjectFileItem> {
    val result = fileManager.createNewFile(project, category, fileName)
    if (result.isSuccess) {
      dao.touchProjectUpdatedAt(project.id, System.currentTimeMillis())
    }
    return result
  }

  suspend fun readProjectFileText(projectId: String, relativePath: String): Result<String> =
    fileManager.readFileText(projectId, relativePath)

  suspend fun saveProjectFileText(
    projectId: String,
    relativePath: String,
    content: String,
  ): Result<Long> {
    val result = fileManager.writeFileText(projectId, relativePath, content)
    if (result.isSuccess) {
      dao.touchProjectUpdatedAt(projectId, System.currentTimeMillis())
    }
    return result
  }

  suspend fun renameProjectFile(
    projectId: String,
    relativePath: String,
    newFileName: String,
  ): Result<ProjectFileItem> {
    val result = fileManager.renameFile(projectId, relativePath, newFileName)
    if (result.isSuccess) {
      dao.touchProjectUpdatedAt(projectId, System.currentTimeMillis())
    }
    return result
  }

  suspend fun deleteProjectFile(projectId: String, relativePath: String): Result<Unit> {
    val result = fileManager.deleteFile(projectId, relativePath)
    if (result.isSuccess) {
      dao.touchProjectUpdatedAt(projectId, System.currentTimeMillis())
    }
    return result
  }

  suspend fun importFilesToWorkspace(
    project: ProjectEntity,
    uris: List<Uri>,
    forcedCategory: FileCategory? = null,
  ): Result<List<ProjectFileItem>> {
    val result = fileManager.importFilesFromUris(project, uris, forcedCategory)
    if (result.isSuccess) {
      dao.touchProjectUpdatedAt(project.id, System.currentTimeMillis())
    }
    return result
  }

  suspend fun importZipToWorkspace(
    project: ProjectEntity,
    zipUri: Uri,
  ): Result<ZipImportResult> {
    val result = fileManager.importZipSafely(project, zipUri)
    if (result.isSuccess) {
      dao.touchProjectUpdatedAt(project.id, System.currentTimeMillis())
    }
    return result
  }

  suspend fun exportProjectWorkspaceAsZip(project: ProjectEntity): Result<File> =
    fileManager.createProjectExportZip(project)

  fun getWorkspaceEntryHtml(projectId: String, homepageRelativePath: String = "index.html"): File =
    fileManager.getWorkspaceEntryHtml(projectId, homepageRelativePath)

  // --- Phase 4: HTML 2 APK Import, App Config, WebView Settings & Build Backend ---

  fun observeBuildConfig(projectId: String): Flow<ProjectBuildConfigEntity?> =
    dao.observeBuildConfig(projectId)

  suspend fun getOrCreateBuildConfig(project: ProjectEntity): ProjectBuildConfigEntity {
    val existing = dao.getBuildConfig(project.id)
    if (existing != null) return existing
    val created = ProjectBuildConfigEntity.defaultForProject(project)
    dao.upsertBuildConfig(created)
    return created
  }

  suspend fun saveBuildConfig(config: ProjectBuildConfigEntity) {
    dao.upsertBuildConfig(config.copy(updatedAt = System.currentTimeMillis()))
  }

  suspend fun updateProjectSourceUrl(
    projectId: String,
    websiteUrl: String,
    offlineSnapshotEnabled: Boolean,
  ) {
    val normalized =
      if (websiteUrl.isBlank()) "" else urlInspectorService.normalizeUrl(websiteUrl)
    dao.updateProjectSourceUrl(
      id = projectId,
      websiteUrl = normalized,
      offlineSnapshotEnabled = offlineSnapshotEnabled,
      updatedAt = System.currentTimeMillis(),
    )
  }

  suspend fun updateProjectCustomIcon(projectId: String, uri: Uri): Result<String> =
    runCatching {
      val path = bundleGenerator.copyCustomIconToProject(projectId, uri)
        ?: error("Unable to import selected icon image.")
      dao.updateProjectCustomIcon(projectId, path, System.currentTimeMillis())
      path
    }

  suspend fun importFolderToWorkspace(
    project: ProjectEntity,
    treeUri: Uri,
  ): Result<FolderImportResult> {
    val result = fileManager.importFolderFromTreeUri(project, treeUri)
    if (result.isSuccess) {
      dao.touchProjectUpdatedAt(project.id, System.currentTimeMillis())
    }
    return result
  }

  suspend fun importWebsiteUrlToWorkspace(
    project: ProjectEntity,
    rawUrl: String,
    targetHtmlPath: String,
    onProgress: (UrlImportProgress) -> Unit,
  ): Result<WebsiteUrlImportResult> {
    val result =
      urlWebsiteImporterService.importWebsiteResources(
        project = project,
        rawUrl = rawUrl,
        targetHtmlPath = targetHtmlPath,
        onProgress = onProgress,
      )
    result.onSuccess { imported ->
      dao.updateProjectSourceUrl(
        id = project.id,
        websiteUrl = imported.finalUrl,
        offlineSnapshotEnabled = true,
        updatedAt = System.currentTimeMillis(),
      )
    }
    return result
  }

  suspend fun checkBuildBackendHealth(customBackendUrl: String): Pair<BackendConnectionState, String> =
    buildBackendClient.checkBackendHealth(customBackendUrl)

  suspend fun submitRemoteBuild(
    customBackendUrl: String,
    project: ProjectEntity,
    config: ProjectBuildConfigEntity,
    target: RemoteBuildTarget,
    variant: RemoteBuildVariant,
  ): Result<RemoteBuildJobEntity> {
    val workspaceZip = fileManager.createBuildWorkspaceZip(project).getOrElse {
      return Result.failure(it)
    }
    val customIconFile = project.customIconPath?.let(::File)?.takeIf { it.exists() }
    val submitResult =
      buildBackendClient.submitBuild(
        customBackendUrl = customBackendUrl,
        project = project,
        config = config,
        target = target,
        variant = variant,
        workspaceZip = workspaceZip,
        customIconFile = customIconFile,
      )
    return submitResult.map { snapshot ->
      val now = System.currentTimeMillis()
      val entity =
        RemoteBuildJobEntity(
          id = snapshot.id,
          projectId = project.id,
          projectName = config.appName.trim().ifBlank { project.name },
          packageName = config.packageName.trim(),
          versionName = config.versionName.trim(),
          versionCode = config.versionCode,
          targetOutputs = target.id,
          buildVariant = variant.id,
          status = snapshot.status.id,
          progressPercent = snapshot.progressPercent,
          logs = snapshot.logs,
          apkRemoteAvailable = snapshot.apkAvailable,
          aabRemoteAvailable = snapshot.aabAvailable,
          apkSizeBytes = snapshot.apkSizeBytes,
          aabSizeBytes = snapshot.aabSizeBytes,
          apkSha256 = snapshot.apkSha256,
          aabSha256 = snapshot.aabSha256,
          errorMessage = snapshot.errorMessage,
          createdAt = now,
          updatedAt = now,
        )
      dao.upsertRemoteBuildJob(entity)
      entity
    }
  }

  suspend fun pollRemoteBuild(
    customBackendUrl: String,
    existingJob: RemoteBuildJobEntity,
  ): Result<RemoteBuildJobEntity> =
    buildBackendClient.getBuildStatus(customBackendUrl, existingJob.id).map { snapshot ->
      val updated =
        existingJob.copy(
          status = snapshot.status.id,
          progressPercent = snapshot.progressPercent,
          logs = snapshot.logs.ifBlank { existingJob.logs },
          apkRemoteAvailable = snapshot.apkAvailable,
          aabRemoteAvailable = snapshot.aabAvailable,
          apkSizeBytes = if (snapshot.apkSizeBytes > 0L) snapshot.apkSizeBytes else existingJob.apkSizeBytes,
          aabSizeBytes = if (snapshot.aabSizeBytes > 0L) snapshot.aabSizeBytes else existingJob.aabSizeBytes,
          apkSha256 = snapshot.apkSha256 ?: existingJob.apkSha256,
          aabSha256 = snapshot.aabSha256 ?: existingJob.aabSha256,
          errorMessage = snapshot.errorMessage,
          updatedAt = System.currentTimeMillis(),
        )
      dao.upsertRemoteBuildJob(updated)
      updated
    }

  suspend fun downloadRemoteArtifact(
    customBackendUrl: String,
    job: RemoteBuildJobEntity,
    type: String, // "apk" or "aab"
  ): Result<Pair<RemoteBuildJobEntity, DownloadedArtifactInfo>> {
    val slug = bundleGenerator.sanitizePackageSlug(job.projectName)
    val ext = if (type == "aab") "aab" else "apk"
    val destFile = File(fileManager.getRemoteArtifactsDir(), "${slug}_v${job.versionCode}_${job.id}.$ext")
    return buildBackendClient.downloadArtifact(customBackendUrl, job.id, type, destFile).map { info ->
      val updated =
        if (type == "aab") {
          job.copy(
            aabLocalPath = info.file.absolutePath,
            aabSizeBytes = info.sizeBytes,
            aabSha256 = info.sha256,
            updatedAt = System.currentTimeMillis(),
          )
        } else {
          job.copy(
            apkLocalPath = info.file.absolutePath,
            apkSizeBytes = info.sizeBytes,
            apkSha256 = info.sha256,
            updatedAt = System.currentTimeMillis(),
          )
        }
      dao.upsertRemoteBuildJob(updated)
      updated to info
    }
  }

  suspend fun deleteRemoteBuildJob(job: RemoteBuildJobEntity) {
    job.apkLocalPath?.let { runCatching { File(it).delete() } }
    job.aabLocalPath?.let { runCatching { File(it).delete() } }
    dao.deleteRemoteBuildJobById(job.id)
  }

  // --- Settings & Diagnostics ---

  suspend fun setDarkMode(enabled: Boolean) = settingsDataStore.setDarkMode(enabled)

  suspend fun setExportFormat(format: ExportFormat) = settingsDataStore.setExportFormat(format)

  suspend fun updateSigningKey(config: SigningKeyConfig) = settingsDataStore.updateSigningKey(config)

  suspend fun setDeepPackageInspection(enabled: Boolean) =
    settingsDataStore.setDeepPackageInspection(enabled)

  suspend fun setCustomBackendUrl(url: String) = settingsDataStore.setCustomBackendUrl(url)

  suspend fun getCacheSizeBytes(): Long = bundleGenerator.calculateCacheSizeBytes()

  suspend fun clearCaches(): Long = bundleGenerator.clearCaches()

  fun parseAssets(serialized: String): List<ImportedAsset> = bundleGenerator.parseAssets(serialized)

  fun buildManifestPreview(project: ProjectEntity): String =
    bundleGenerator.buildGeneratedManifestXml(project)
}
