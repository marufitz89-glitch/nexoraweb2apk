package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppSettingsState
import com.example.data.local.BuildArtifactEntity
import com.example.data.local.ProjectBuildConfigEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.RemoteBuildJobEntity
import com.example.data.local.SettingsDataStore
import com.example.data.local.Web2ApkDatabase
import com.example.data.model.AppIconPreset
import com.example.data.model.BackendConnectionState
import com.example.data.model.BaseTemplate
import com.example.data.model.DeviceWebEngineInfo
import com.example.data.model.ExportFormat
import com.example.data.model.FileCategory
import com.example.data.model.Html2ApkSourceMode
import com.example.data.model.ProjectFileItem
import com.example.data.model.ProjectSortOption
import com.example.data.model.RemoteBuildStatus
import com.example.data.model.RemoteBuildTarget
import com.example.data.model.RemoteBuildVariant
import com.example.data.model.SigningKeyConfig
import com.example.data.model.UrlImportProgress
import com.example.data.model.UrlProbeResult
import com.example.data.repository.Web2ApkRepository
import com.example.data.service.BuildConfigValidator
import com.example.data.service.PackageInspectorService
import com.example.data.service.ProjectBundleGenerator
import com.example.data.service.ProjectFileManager
import com.example.data.service.UrlInspectorService
import com.example.ui.editor.CodeFormattingAndIndent
import com.example.ui.editor.EditorTabState
import com.example.ui.editor.MultiTabEditorUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class HomeUiState(
  val urlInput: String = "",
  val offlineSnapshotEnabled: Boolean = true,
  val isCheckingUrl: Boolean = false,
  val isBuildingUrl: Boolean = false,
  val probeResult: UrlProbeResult? = null,
)

data class CreateProjectUiState(
  val projectName: String = "",
  val websiteUrl: String = "",
  val selectedIconPreset: AppIconPreset = AppIconPreset.COBALT_GLOBE,
  val customIconUri: Uri? = null,
  val selectedBaseTemplate: BaseTemplate = BaseTemplate.STANDARD_WEBVIEW,
  val useImageGalleryTemplate: Boolean = false,
  val offlineSnapshotEnabled: Boolean = true,
  val importedUris: List<Uri> = emptyList(),
  val isCreating: Boolean = false,
)

data class InspectorUiState(
  val inspectUrl: String = "https://developer.android.com",
  val isInspectingUrl: Boolean = false,
  val probeResult: UrlProbeResult? = null,
  val selectedProjectId: String? = null,
  val deviceWebEngineInfo: DeviceWebEngineInfo? = null,
  val isInspectingDevice: Boolean = false,
)

data class ProjectWorkspaceUiState(
  val project: ProjectEntity? = null,
  val files: List<ProjectFileItem> = emptyList(),
  val isLoading: Boolean = false,
  val isBusy: Boolean = false,
  val errorMessage: String? = null,
  val selectedCategoryFilter: FileCategory? = null,
)

data class Html2ApkUiState(
  val selectedProjectId: String? = null,
  val project: ProjectEntity? = null,
  val buildConfig: ProjectBuildConfigEntity? = null,
  val workspaceFiles: List<ProjectFileItem> = emptyList(),
  val urlInput: String = "",
  val urlImportProgress: UrlImportProgress = UrlImportProgress(),
  val isBusyImporting: Boolean = false,
  val selectedBuildTarget: RemoteBuildTarget = RemoteBuildTarget.APK,
  val selectedBuildVariant: RemoteBuildVariant = RemoteBuildVariant.DEBUG,
  val backendConnectionState: BackendConnectionState = BackendConnectionState.UNKNOWN,
  val backendStatusMessage: String = "Backend Not Connected",
  val isSubmittingBuild: Boolean = false,
  val configValidationErrors: List<String> = emptyList(),
  val errorMessage: String? = null,
)

class Web2ApkViewModel(application: Application) : AndroidViewModel(application) {
  private val repository: Web2ApkRepository = run {
    val db = Web2ApkDatabase.getInstance(application)
    val settingsStore = SettingsDataStore(application)
    Web2ApkRepository(
      dao = db.web2ApkDao(),
      settingsDataStore = settingsStore,
      urlInspectorService = UrlInspectorService(),
      bundleGenerator = ProjectBundleGenerator(application),
      packageInspectorService = PackageInspectorService(application),
      fileManager = ProjectFileManager(application),
    )
  }

  val projects: StateFlow<List<ProjectEntity>> =
    repository.projectsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
    )

  private val _projectSearchQuery = MutableStateFlow("")
  val projectSearchQuery: StateFlow<String> = _projectSearchQuery.asStateFlow()

  private val _projectSortOption = MutableStateFlow(ProjectSortOption.LAST_MODIFIED)
  val projectSortOption: StateFlow<ProjectSortOption> = _projectSortOption.asStateFlow()

  val filteredProjects: StateFlow<List<ProjectEntity>> =
    combine(projects, _projectSearchQuery, _projectSortOption) { list, query, sort ->
      val q = query.trim().lowercase()
      val filtered =
        if (q.isEmpty()) list
        else {
          list.filter {
            it.name.lowercase().contains(q) ||
              it.websiteUrl.lowercase().contains(q) ||
              it.packageName.lowercase().contains(q)
          }
        }
      when (sort) {
        ProjectSortOption.LAST_MODIFIED -> filtered.sortedByDescending { it.updatedAt }
        ProjectSortOption.NAME_ASC -> filtered.sortedBy { it.name.lowercase() }
        ProjectSortOption.CREATED_DESC -> filtered.sortedByDescending { it.createdAt }
        ProjectSortOption.CREATED_ASC -> filtered.sortedBy { it.createdAt }
      }
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
    )

  val buildArtifacts: StateFlow<List<BuildArtifactEntity>> =
    repository.buildArtifactsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
    )

  val remoteBuildJobs: StateFlow<List<RemoteBuildJobEntity>> =
    repository.remoteBuildJobsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
    )

  val settings: StateFlow<AppSettingsState> =
    repository.settingsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = AppSettingsState(),
    )

  private val _homeState = MutableStateFlow(HomeUiState())
  val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

  private val _createState = MutableStateFlow(CreateProjectUiState())
  val createState: StateFlow<CreateProjectUiState> = _createState.asStateFlow()

  private val _inspectorState = MutableStateFlow(InspectorUiState())
  val inspectorState: StateFlow<InspectorUiState> = _inspectorState.asStateFlow()

  private val _workspaceState = MutableStateFlow(ProjectWorkspaceUiState())
  val workspaceState: StateFlow<ProjectWorkspaceUiState> = _workspaceState.asStateFlow()

  private val _editorState = MutableStateFlow(MultiTabEditorUiState())
  val editorState: StateFlow<MultiTabEditorUiState> = _editorState.asStateFlow()

  private val _html2ApkState = MutableStateFlow(Html2ApkUiState())
  val html2ApkState: StateFlow<Html2ApkUiState> = _html2ApkState.asStateFlow()

  private val _cacheSizeBytes = MutableStateFlow(0L)
  val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

  private val _snackbarMessage = MutableSharedFlow<String>()
  val snackbarMessage = _snackbarMessage.asSharedFlow()

  private var autoSaveJob: Job? = null
  private var saveConfigJob: Job? = null
  private var buildPollingJob: Job? = null

  init {
    refreshCacheSize()
    refreshDeviceInspection()
  }

  // --- Phase 1 Home & URL Actions ---

  fun updateHomeUrl(url: String) {
    _homeState.update { it.copy(urlInput = url) }
  }

  fun toggleHomeOfflineSnapshot(enabled: Boolean) {
    _homeState.update { it.copy(offlineSnapshotEnabled = enabled) }
  }

  fun checkHomeUrl() {
    val raw = _homeState.value.urlInput
    if (raw.isBlank()) {
      emitMessage("Enter a website URL to inspect.")
      return
    }
    viewModelScope.launch {
      _homeState.update { it.copy(isCheckingUrl = true) }
      val result = repository.checkUrl(raw)
      _homeState.update { it.copy(isCheckingUrl = false, probeResult = result) }
      if (result.isSuccess) {
        emitMessage("Verified ${result.finalUrl} (${result.statusCode} in ${result.latencyMs}ms)")
      } else {
        emitMessage("URL check returned: ${result.errorMessage ?: result.statusMessage}")
      }
    }
  }

  fun buildHomeUrl(onBuilt: (ProjectEntity) -> Unit = {}) {
    val raw = _homeState.value.urlInput
    if (raw.isBlank()) {
      emitMessage("Enter a website URL before building.")
      return
    }
    val currentSettings = settings.value
    viewModelScope.launch {
      _homeState.update { it.copy(isBuildingUrl = true) }
      runCatching {
        repository.createOrBuildUrlProject(
          projectName = "",
          websiteUrl = raw,
          template = BaseTemplate.STANDARD_WEBVIEW,
          iconPresetId = AppIconPreset.COBALT_GLOBE.id,
          customIconUri = null,
          offlineSnapshotEnabled = _homeState.value.offlineSnapshotEnabled,
          importedUris = emptyList(),
          exportFormat = currentSettings.exportFormat,
          signingKey = currentSettings.signingKey,
        )
      }.onSuccess { (project, artifact) ->
        _homeState.update { it.copy(isBuildingUrl = false) }
        refreshCacheSize()
        emitMessage("Generated ${project.name} (${currentSettings.exportFormat.extension.uppercase()}) • ${artifact.artifactSizeBytes / 1024} KB")
        onBuilt(project)
      }.onFailure { err ->
        _homeState.update { it.copy(isBuildingUrl = false) }
        emitMessage("Build error: ${err.localizedMessage ?: "Unknown error"}")
      }
    }
  }

  fun prefillCreateFromHomeUrl() {
    val currentUrl = _homeState.value.urlInput
    if (currentUrl.isNotBlank()) {
      _createState.update {
        it.copy(
          websiteUrl = currentUrl,
          offlineSnapshotEnabled = _homeState.value.offlineSnapshotEnabled,
        )
      }
    }
  }

  // --- Phase 1 Create Project Actions ---

  fun updateCreateProjectName(name: String) {
    _createState.update { it.copy(projectName = name) }
  }

  fun updateCreateWebsiteUrl(url: String) {
    _createState.update { it.copy(websiteUrl = url) }
  }

  fun selectCreateIconPreset(preset: AppIconPreset) {
    _createState.update { it.copy(selectedIconPreset = preset, customIconUri = null) }
  }

  fun setCreateCustomIconUri(uri: Uri?) {
    _createState.update { it.copy(customIconUri = uri) }
  }

  fun selectCreateBaseTemplate(template: BaseTemplate) {
    _createState.update {
      it.copy(
        selectedBaseTemplate = template,
        useImageGalleryTemplate = template == BaseTemplate.IMAGE_GALLERY,
      )
    }
  }

  fun toggleImageGalleryTemplate(enabled: Boolean) {
    _createState.update {
      it.copy(
        useImageGalleryTemplate = enabled,
        selectedBaseTemplate =
          if (enabled) BaseTemplate.IMAGE_GALLERY else BaseTemplate.STANDARD_WEBVIEW,
      )
    }
  }

  fun toggleCreateOfflineSnapshot(enabled: Boolean) {
    _createState.update { it.copy(offlineSnapshotEnabled = enabled) }
  }

  fun addImportedUris(uris: List<Uri>) {
    if (uris.isEmpty()) return
    _createState.update { current ->
      val combined = (current.importedUris + uris).distinct()
      current.copy(importedUris = combined)
    }
    emitMessage("Added ${uris.size} file(s) to project assets.")
  }

  fun removeImportedUri(uri: Uri) {
    _createState.update { current ->
      current.copy(importedUris = current.importedUris.filterNot { it == uri })
    }
  }

  fun createProject(onCreated: (ProjectEntity) -> Unit) {
    val state = _createState.value
    val effectiveTemplate =
      if (state.useImageGalleryTemplate) BaseTemplate.IMAGE_GALLERY else state.selectedBaseTemplate
    if (state.projectName.isBlank() && state.websiteUrl.isBlank() && state.importedUris.isEmpty()) {
      emitMessage("Provide a project name, URL, or imported files.")
      return
    }
    val currentSettings = settings.value
    viewModelScope.launch {
      _createState.update { it.copy(isCreating = true) }
      runCatching {
        repository.createOrBuildUrlProject(
          projectName = state.projectName,
          websiteUrl = state.websiteUrl,
          template = effectiveTemplate,
          iconPresetId = state.selectedIconPreset.id,
          customIconUri = state.customIconUri,
          offlineSnapshotEnabled = state.offlineSnapshotEnabled,
          importedUris = state.importedUris,
          exportFormat = currentSettings.exportFormat,
          signingKey = currentSettings.signingKey,
        )
      }.onSuccess { (project, _) ->
        _createState.value = CreateProjectUiState()
        refreshCacheSize()
        emitMessage("Project \"${project.name}\" created & packaged.")
        onCreated(project)
      }.onFailure { err ->
        _createState.update { it.copy(isCreating = false) }
        emitMessage("Creation failed: ${err.localizedMessage ?: "Unknown error"}")
      }
    }
  }

  // --- Phase 2 Project Manager CRUD (Search, Sort, Rename, Duplicate, Delete) ---

  fun updateProjectSearchQuery(query: String) {
    _projectSearchQuery.value = query
  }

  fun updateProjectSortOption(option: ProjectSortOption) {
    _projectSortOption.value = option
  }

  fun renameProject(project: ProjectEntity, newName: String) {
    viewModelScope.launch {
      repository.renameProject(project, newName)
        .onSuccess { updated ->
          if (_workspaceState.value.project?.id == updated.id) {
            _workspaceState.update { it.copy(project = updated) }
          }
          emitMessage("Renamed project to \"${updated.name}\".")
        }
        .onFailure { err ->
          emitMessage(err.localizedMessage ?: "Unable to rename project.")
        }
    }
  }

  fun duplicateProject(project: ProjectEntity) {
    viewModelScope.launch {
      repository.duplicateProject(project)
        .onSuccess { copy ->
          refreshCacheSize()
          emitMessage("Duplicated \"${project.name}\" as \"${copy.name}\".")
        }
        .onFailure { err ->
          emitMessage("Duplicate failed: ${err.localizedMessage ?: "Unknown error"}")
        }
    }
  }

  fun deleteProject(project: ProjectEntity, onDeleted: () -> Unit = {}) {
    viewModelScope.launch {
      repository.deleteProject(project.id)
      if (_workspaceState.value.project?.id == project.id) {
        _workspaceState.value = ProjectWorkspaceUiState()
      }
      refreshCacheSize()
      emitMessage("Deleted \"${project.name}\" and its project files.")
      onDeleted()
    }
  }

  // --- Phase 2 File Manager Actions ---

  fun loadProjectWorkspace(projectId: String) {
    viewModelScope.launch {
      _workspaceState.update { it.copy(isLoading = true, errorMessage = null) }
      runCatching {
        val project = repository.getProjectById(projectId)
          ?: error("Project not found.")
        val files = repository.listProjectFiles(project)
        project to files
      }.onSuccess { (project, files) ->
        _workspaceState.update {
          it.copy(
            project = project,
            files = files,
            isLoading = false,
            errorMessage = null,
          )
        }
      }.onFailure { err ->
        _workspaceState.update {
          it.copy(
            isLoading = false,
            errorMessage = err.localizedMessage ?: "Unable to open project workspace.",
          )
        }
      }
    }
  }

  fun dismissWorkspaceError() {
    _workspaceState.update { it.copy(errorMessage = null) }
  }

  fun setWorkspaceCategoryFilter(category: FileCategory?) {
    _workspaceState.update { it.copy(selectedCategoryFilter = category) }
  }

  fun createWorkspaceFile(category: FileCategory, fileName: String) {
    val project = _workspaceState.value.project ?: return
    viewModelScope.launch {
      _workspaceState.update { it.copy(isBusy = true, errorMessage = null) }
      repository.createProjectFile(project, category, fileName)
        .onSuccess { created ->
          val refreshedProject = repository.getProjectById(project.id) ?: project
          val files = repository.listProjectFiles(refreshedProject)
          _workspaceState.update {
            it.copy(project = refreshedProject, files = files, isBusy = false)
          }
          emitMessage("Created ${created.relativePath}")
        }
        .onFailure { err ->
          _workspaceState.update {
            it.copy(isBusy = false, errorMessage = err.localizedMessage ?: "Failed to create file.")
          }
        }
    }
  }

  fun renameWorkspaceFile(fileItem: ProjectFileItem, newFileName: String) {
    val project = _workspaceState.value.project ?: return
    viewModelScope.launch {
      _workspaceState.update { it.copy(isBusy = true, errorMessage = null) }
      repository.renameProjectFile(project.id, fileItem.relativePath, newFileName)
        .onSuccess { renamed ->
          val refreshedProject = repository.getProjectById(project.id) ?: project
          val files = repository.listProjectFiles(refreshedProject)
          _workspaceState.update {
            it.copy(project = refreshedProject, files = files, isBusy = false)
          }
          emitMessage("Renamed to ${renamed.name}")
        }
        .onFailure { err ->
          _workspaceState.update {
            it.copy(isBusy = false, errorMessage = err.localizedMessage ?: "Rename failed.")
          }
        }
    }
  }

  fun deleteWorkspaceFile(fileItem: ProjectFileItem) {
    val project = _workspaceState.value.project ?: return
    viewModelScope.launch {
      _workspaceState.update { it.copy(isBusy = true, errorMessage = null) }
      repository.deleteProjectFile(project.id, fileItem.relativePath)
        .onSuccess {
          val refreshedProject = repository.getProjectById(project.id) ?: project
          val files = repository.listProjectFiles(refreshedProject)
          _workspaceState.update {
            it.copy(project = refreshedProject, files = files, isBusy = false)
          }
          emitMessage("Deleted ${fileItem.name}")
        }
        .onFailure { err ->
          _workspaceState.update {
            it.copy(isBusy = false, errorMessage = err.localizedMessage ?: "Delete failed.")
          }
        }
    }
  }

  fun importFilesIntoWorkspace(uris: List<Uri>, forcedCategory: FileCategory? = null) {
    if (uris.isEmpty()) return
    val project = _workspaceState.value.project ?: return
    viewModelScope.launch {
      _workspaceState.update { it.copy(isBusy = true, errorMessage = null) }
      repository.importFilesToWorkspace(project, uris, forcedCategory)
        .onSuccess { imported ->
          val refreshedProject = repository.getProjectById(project.id) ?: project
          val files = repository.listProjectFiles(refreshedProject)
          _workspaceState.update {
            it.copy(project = refreshedProject, files = files, isBusy = false)
          }
          emitMessage("Imported ${imported.size} file(s) into project.")
        }
        .onFailure { err ->
          _workspaceState.update {
            it.copy(isBusy = false, errorMessage = err.localizedMessage ?: "File import failed.")
          }
        }
    }
  }

  fun importZipIntoWorkspace(zipUri: Uri) {
    val project = _workspaceState.value.project ?: return
    viewModelScope.launch {
      _workspaceState.update { it.copy(isBusy = true, errorMessage = null) }
      repository.importZipToWorkspace(project, zipUri)
        .onSuccess { result ->
          val refreshedProject = repository.getProjectById(project.id) ?: project
          val files = repository.listProjectFiles(refreshedProject)
          _workspaceState.update {
            it.copy(project = refreshedProject, files = files, isBusy = false)
          }
          val unsafeNote =
            if (result.skippedUnsafeCount > 0) " (${result.skippedUnsafeCount} unsafe entry skipped)"
            else ""
          emitMessage("Extracted ${result.extractedCount} file(s)$unsafeNote.")
        }
        .onFailure { err ->
          _workspaceState.update {
            it.copy(isBusy = false, errorMessage = err.localizedMessage ?: "ZIP extraction failed.")
          }
        }
    }
  }

  fun prepareProjectZipExport(project: ProjectEntity, onZipReady: (File) -> Unit) {
    viewModelScope.launch {
      _workspaceState.update { it.copy(isBusy = true, errorMessage = null) }
      repository.exportProjectWorkspaceAsZip(project)
        .onSuccess { zipFile ->
          _workspaceState.update { it.copy(isBusy = false) }
          onZipReady(zipFile)
        }
        .onFailure { err ->
          _workspaceState.update {
            it.copy(isBusy = false, errorMessage = err.localizedMessage ?: "ZIP export failed.")
          }
          emitMessage("ZIP export failed: ${err.localizedMessage}")
        }
    }
  }

  // --- Phase 3 Advanced HTML / CSS / JavaScript Code Editor ---

  fun openFileInEditor(projectId: String, fileItem: ProjectFileItem) {
    openProjectInCodeEditor(projectId = projectId, initialRelativePath = fileItem.relativePath)
  }

  fun openProjectInCodeEditor(projectId: String, initialRelativePath: String? = null) {
    autoSaveJob?.cancel()
    val prevFont = _editorState.value.editorFontSizeSp
    val prevDark = _editorState.value.isEditorDarkTheme

    viewModelScope.launch {
      _editorState.update {
        MultiTabEditorUiState(
          projectId = projectId,
          isLoading = true,
          editorFontSizeSp = prevFont,
          isEditorDarkTheme = prevDark,
        )
      }
      runCatching {
        val project = repository.getProjectById(projectId) ?: error("Project not found.")
        val files = repository.listProjectFiles(project)
        val editableFiles = files.filter { it.category.isTextEditable }

        val defaultPaths = listOf("index.html", "style.css", "app.js")
        val orderedToOpen = mutableListOf<ProjectFileItem>()
        defaultPaths.forEach { corePath ->
          editableFiles.find { it.relativePath == corePath }?.let { orderedToOpen.add(it) }
        }
        if (initialRelativePath != null) {
          editableFiles.find { it.relativePath == initialRelativePath }?.let { requested ->
            if (orderedToOpen.none { it.relativePath == requested.relativePath }) {
              orderedToOpen.add(requested)
            }
          }
        }
        if (orderedToOpen.isEmpty() && editableFiles.isNotEmpty()) {
          orderedToOpen.add(editableFiles.first())
        }

        val tabs =
          orderedToOpen.mapNotNull { item ->
            val text = repository.readProjectFileText(projectId, item.relativePath).getOrNull()
              ?: return@mapNotNull null
            EditorTabState(
              relativePath = item.relativePath,
              fileName = item.name,
              category = item.category,
              content = text,
              savedContent = text,
              sizeBytes = item.sizeBytes,
              lastSavedTimestamp = item.lastModified,
            )
          }

        val selectedPath =
          initialRelativePath?.takeIf { target -> tabs.any { it.relativePath == target } }
            ?: tabs.firstOrNull()?.relativePath

        Triple(project, editableFiles, tabs to selectedPath)
      }.onSuccess { (project, editableFiles, tabsPair) ->
        val (tabs, selectedPath) = tabsPair
        _editorState.update {
          it.copy(
            projectId = project.id,
            projectName = project.name,
            openTabs = tabs,
            workspaceFiles = editableFiles,
            activeTabPath = selectedPath,
            isLoading = false,
            errorMessage = null,
          )
        }
      }.onFailure { err ->
        _editorState.update {
          it.copy(
            isLoading = false,
            errorMessage = err.localizedMessage ?: "Unable to open code editor.",
          )
        }
      }
    }
  }

  fun selectEditorTab(relativePath: String) {
    _editorState.update { state ->
      if (state.openTabs.any { it.relativePath == relativePath }) {
        state.copy(activeTabPath = relativePath, activeMatchIndex = 0)
      } else {
        state
      }
    }
  }

  fun switchQuickCategoryTab(category: FileCategory) {
    val state = _editorState.value
    val projectId = state.projectId
    if (projectId.isBlank()) return

    val preferredName =
      when (category) {
        FileCategory.HTML -> "index.html"
        FileCategory.CSS -> "style.css"
        FileCategory.JS -> "app.js"
        else -> return
      }

    val openPreferred =
      state.openTabs.find { it.relativePath == preferredName }
        ?: state.openTabs.find { it.category == category }
    if (openPreferred != null) {
      selectEditorTab(openPreferred.relativePath)
      return
    }

    val workspaceMatch =
      state.workspaceFiles.find { it.relativePath == preferredName }
        ?: state.workspaceFiles.find { it.category == category }
    if (workspaceMatch != null) {
      openWorkspaceFileTab(workspaceMatch)
      return
    }

    viewModelScope.launch {
      val project = repository.getProjectById(projectId) ?: return@launch
      repository.createProjectFile(project, category, preferredName)
        .onSuccess { created ->
          val refreshed = repository.listProjectFiles(project).filter { it.category.isTextEditable }
          _editorState.update { it.copy(workspaceFiles = refreshed) }
          openWorkspaceFileTab(created)
        }
        .onFailure { err ->
          emitMessage(err.localizedMessage ?: "Unable to open $preferredName")
        }
    }
  }

  fun openWorkspaceFileTab(fileItem: ProjectFileItem) {
    val state = _editorState.value
    if (state.openTabs.any { it.relativePath == fileItem.relativePath }) {
      selectEditorTab(fileItem.relativePath)
      return
    }
    if (!fileItem.category.isTextEditable || state.projectId.isBlank()) return

    viewModelScope.launch {
      repository.readProjectFileText(state.projectId, fileItem.relativePath)
        .onSuccess { text ->
          val newTab =
            EditorTabState(
              relativePath = fileItem.relativePath,
              fileName = fileItem.name,
              category = fileItem.category,
              content = text,
              savedContent = text,
              sizeBytes = fileItem.sizeBytes,
              lastSavedTimestamp = fileItem.lastModified,
            )
          _editorState.update { current ->
            if (current.openTabs.any { it.relativePath == fileItem.relativePath }) {
              current.copy(activeTabPath = fileItem.relativePath)
            } else {
              current.copy(
                openTabs = current.openTabs + newTab,
                activeTabPath = newTab.relativePath,
                activeMatchIndex = 0,
              )
            }
          }
        }
        .onFailure { err ->
          emitMessage(err.localizedMessage ?: "Unable to read ${fileItem.name}")
        }
    }
  }

  fun closeEditorTab(relativePath: String) {
    val state = _editorState.value
    val closingTab = state.openTabs.find { it.relativePath == relativePath } ?: return
    val idx = state.openTabs.indexOfFirst { it.relativePath == relativePath }

    if (closingTab.isDirty && state.projectId.isNotBlank()) {
      viewModelScope.launch {
        repository.saveProjectFileText(state.projectId, closingTab.relativePath, closingTab.content)
      }
    }

    _editorState.update { current ->
      val remaining = current.openTabs.filterNot { it.relativePath == relativePath }
      val nextActive =
        if (current.activeTabPath == relativePath) {
          remaining.getOrNull(idx.coerceAtMost(remaining.lastIndex))?.relativePath
        } else {
          current.activeTabPath
        }
      current.copy(
        openTabs = remaining,
        activeTabPath = nextActive,
        activeMatchIndex = 0,
      )
    }
  }

  fun onEditorTextFieldChange(newValue: TextFieldValue) {
    val state = _editorState.value
    val active = state.activeTab ?: return

    if (newValue.text == active.content) {
      updateActiveTab { it.copy(selection = newValue.selection, composition = newValue.composition) }
      return
    }

    val processed = CodeFormattingAndIndent.applyAutoIndentIfNewlineInserted(active.content, newValue)
    val autoIndented = processed.text != newValue.text

    updateActiveTab { tab ->
      tab.copy(
        content = processed.text,
        selection = processed.selection,
        composition = if (autoIndented) null else newValue.composition,
        undoStack = (tab.undoStack + tab.content).takeLast(80),
        redoStack = emptyList(),
      )
    }
    scheduleAutoSave()
  }

  fun undoEditor() {
    val active = _editorState.value.activeTab ?: return
    val previous = active.undoStack.lastOrNull() ?: return
    val clampedCursor = active.selection.start.coerceIn(0, previous.length)

    updateActiveTab { tab ->
      tab.copy(
        content = previous,
        selection = TextRange(clampedCursor),
        composition = null,
        undoStack = tab.undoStack.dropLast(1),
        redoStack = (tab.redoStack + tab.content).takeLast(80),
      )
    }
    scheduleAutoSave()
  }

  fun redoEditor() {
    val active = _editorState.value.activeTab ?: return
    val next = active.redoStack.lastOrNull() ?: return
    val clampedCursor = active.selection.start.coerceIn(0, next.length)

    updateActiveTab { tab ->
      tab.copy(
        content = next,
        selection = TextRange(clampedCursor),
        composition = null,
        undoStack = (tab.undoStack + tab.content).takeLast(80),
        redoStack = tab.redoStack.dropLast(1),
      )
    }
    scheduleAutoSave()
  }

  fun formatActiveTabCode() {
    val active = _editorState.value.activeTab ?: return
    val formatted = CodeFormattingAndIndent.formatCode(active.content, active.category)
    if (formatted == active.content) {
      emitMessage("${active.fileName} is already formatted.")
      return
    }
    val clampedCursor = active.selection.start.coerceIn(0, formatted.length)
    updateActiveTab { tab ->
      tab.copy(
        content = formatted,
        selection = TextRange(clampedCursor),
        composition = null,
        undoStack = (tab.undoStack + tab.content).takeLast(80),
        redoStack = emptyList(),
      )
    }
    scheduleAutoSave()
    emitMessage("Formatted ${active.fileName}")
  }

  fun selectAllEditorText() {
    val active = _editorState.value.activeTab ?: return
    updateActiveTab { tab ->
      tab.copy(selection = TextRange(0, tab.content.length), composition = null)
    }
  }

  fun getSelectedOrCurrentLineForCopy(): String? {
    val active = _editorState.value.activeTab ?: return null
    val text = active.content
    if (text.isEmpty()) return null
    val sel = active.selection
    return if (!sel.collapsed) {
      val min = sel.min.coerceIn(0, text.length)
      val max = sel.max.coerceIn(0, text.length)
      text.substring(min, max)
    } else {
      val cursor = sel.start.coerceIn(0, text.length)
      val lineStart = text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
      val lineEnd = text.indexOf('\n', cursor).let { if (it < 0) text.length else it }
      text.substring(lineStart, lineEnd)
    }
  }

  fun insertOrPasteEditorText(insertText: String) {
    val active = _editorState.value.activeTab ?: return
    val text = active.content
    val min = active.selection.min.coerceIn(0, text.length)
    val max = active.selection.max.coerceIn(0, text.length)
    val updated = text.substring(0, min) + insertText + text.substring(max)
    val nextCursor =
      if (insertText == "<>" || insertText == "{}" || insertText == "()") {
        min + 1
      } else {
        min + insertText.length
      }

    updateActiveTab { tab ->
      tab.copy(
        content = updated,
        selection = TextRange(nextCursor),
        composition = null,
        undoStack = (tab.undoStack + tab.content).takeLast(80),
        redoStack = emptyList(),
      )
    }
    scheduleAutoSave()
  }

  fun increaseEditorFontSize() {
    _editorState.update { it.copy(editorFontSizeSp = (it.editorFontSizeSp + 1).coerceAtMost(24)) }
  }

  fun decreaseEditorFontSize() {
    _editorState.update { it.copy(editorFontSizeSp = (it.editorFontSizeSp - 1).coerceAtLeast(10)) }
  }

  fun toggleEditorTheme() {
    _editorState.update { it.copy(isEditorDarkTheme = !it.isEditorDarkTheme) }
  }

  // --- Find & Replace ---

  fun toggleFindReplaceBar() {
    _editorState.update { state ->
      val opening = !state.showFindReplaceBar
      state.copy(showFindReplaceBar = opening, activeMatchIndex = 0)
    }
    if (_editorState.value.showFindReplaceBar) {
      jumpToMatch(0)
    }
  }

  fun updateFindQuery(query: String) {
    _editorState.update { it.copy(findQuery = query, activeMatchIndex = 0) }
    jumpToMatch(0)
  }

  fun updateReplaceQuery(query: String) {
    _editorState.update { it.copy(replaceQuery = query) }
  }

  fun toggleFindMatchCase() {
    _editorState.update { it.copy(matchCase = !it.matchCase, activeMatchIndex = 0) }
    jumpToMatch(0)
  }

  fun findNextMatch() {
    val matches = currentEditorMatches()
    if (matches.isEmpty()) return
    val nextIdx = (_editorState.value.activeMatchIndex + 1) % matches.size
    jumpToMatch(nextIdx)
  }

  fun findPreviousMatch() {
    val matches = currentEditorMatches()
    if (matches.isEmpty()) return
    val prevIdx = (_editorState.value.activeMatchIndex - 1 + matches.size) % matches.size
    jumpToMatch(prevIdx)
  }

  fun replaceCurrentMatch() {
    val state = _editorState.value
    val active = state.activeTab ?: return
    val matches = currentEditorMatches()
    if (matches.isEmpty()) return
    val safeIdx = state.activeMatchIndex.coerceIn(0, matches.lastIndex)
    val range = matches[safeIdx]
    val updated = CodeFormattingAndIndent.replaceMatch(active.content, range, state.replaceQuery)
    val newCursor = (range.first + state.replaceQuery.length).coerceIn(0, updated.length)

    updateActiveTab { tab ->
      tab.copy(
        content = updated,
        selection = TextRange(newCursor),
        composition = null,
        undoStack = (tab.undoStack + tab.content).takeLast(80),
        redoStack = emptyList(),
      )
    }
    val remaining = CodeFormattingAndIndent.findAllMatches(updated, state.findQuery, state.matchCase)
    val nextIdx = if (remaining.isEmpty()) 0 else safeIdx.coerceAtMost(remaining.lastIndex)
    _editorState.update { it.copy(activeMatchIndex = nextIdx) }
    scheduleAutoSave()
  }

  fun replaceAllMatches() {
    val state = _editorState.value
    val active = state.activeTab ?: return
    if (state.findQuery.isEmpty()) return
    val (updated, count) =
      CodeFormattingAndIndent.replaceAllMatches(
        text = active.content,
        query = state.findQuery,
        replacement = state.replaceQuery,
        matchCase = state.matchCase,
      )
    if (count == 0) {
      emitMessage("No matches found.")
      return
    }
    val clampedCursor = active.selection.start.coerceIn(0, updated.length)
    updateActiveTab { tab ->
      tab.copy(
        content = updated,
        selection = TextRange(clampedCursor),
        composition = null,
        undoStack = (tab.undoStack + tab.content).takeLast(80),
        redoStack = emptyList(),
      )
    }
    _editorState.update { it.copy(activeMatchIndex = 0) }
    scheduleAutoSave()
    emitMessage("Replaced $count occurrence(s).")
  }

  private fun currentEditorMatches(): List<IntRange> {
    val state = _editorState.value
    val active = state.activeTab ?: return emptyList()
    return CodeFormattingAndIndent.findAllMatches(active.content, state.findQuery, state.matchCase)
  }

  private fun jumpToMatch(index: Int) {
    val matches = currentEditorMatches()
    if (matches.isEmpty()) {
      _editorState.update { it.copy(activeMatchIndex = 0) }
      return
    }
    val safeIdx = index.coerceIn(0, matches.lastIndex)
    val range = matches[safeIdx]
    _editorState.update { it.copy(activeMatchIndex = safeIdx) }
    updateActiveTab { tab ->
      tab.copy(selection = TextRange(range.first, range.last + 1), composition = null)
    }
  }

  private fun updateActiveTab(transform: (EditorTabState) -> EditorTabState) {
    _editorState.update { state ->
      val targetPath = state.activeTab?.relativePath ?: return@update state
      state.copy(
        errorMessage = null,
        openTabs =
          state.openTabs.map { tab ->
            if (tab.relativePath == targetPath) transform(tab) else tab
          },
      )
    }
  }

  private fun scheduleAutoSave() {
    autoSaveJob?.cancel()
    autoSaveJob =
      viewModelScope.launch {
        delay(550L)
        saveAllOpenTabsInternal(showToast = false)
      }
  }

  fun saveActiveTabNow() {
    autoSaveJob?.cancel()
    viewModelScope.launch {
      saveAllOpenTabsInternal(showToast = true)
    }
  }

  fun flushEditorSave() {
    autoSaveJob?.cancel()
    viewModelScope.launch {
      saveAllOpenTabsInternal(showToast = false)
    }
  }

  fun saveAllAndThen(onSaved: () -> Unit) {
    autoSaveJob?.cancel()
    viewModelScope.launch {
      saveAllOpenTabsInternal(showToast = false)
      onSaved()
    }
  }

  private suspend fun saveAllOpenTabsInternal(showToast: Boolean) {
    val state = _editorState.value
    if (state.projectId.isBlank() || state.isLoading) return
    val dirtyTabs = state.openTabs.filter { it.isDirty }
    if (dirtyTabs.isEmpty()) {
      if (showToast) emitMessage("All files already saved.")
      return
    }

    _editorState.update { it.copy(isSaving = true, errorMessage = null) }
    var failedError: String? = null
    val savedUpdates = mutableMapOf<String, Pair<String, Long>>()
    val now = System.currentTimeMillis()

    dirtyTabs.forEach { tab ->
      repository.saveProjectFileText(state.projectId, tab.relativePath, tab.content)
        .onSuccess { newSize ->
          savedUpdates[tab.relativePath] = tab.content to newSize
        }
        .onFailure { err ->
          failedError = err.localizedMessage ?: "Failed to save ${tab.fileName}."
        }
    }

    _editorState.update { current ->
      current.copy(
        isSaving = false,
        errorMessage = failedError,
        openTabs =
          current.openTabs.map { tab ->
            val savedInfo = savedUpdates[tab.relativePath]
            if (savedInfo != null) {
              val (savedText, newSize) = savedInfo
              tab.copy(
                savedContent = savedText,
                sizeBytes = newSize,
                lastSavedTimestamp = now,
              )
            } else {
              tab
            }
          },
      )
    }

    if (_workspaceState.value.project?.id == state.projectId) {
      val proj = repository.getProjectById(state.projectId)
      if (proj != null) {
        val files = repository.listProjectFiles(proj)
        _workspaceState.update { it.copy(project = proj, files = files) }
      }
    }

    if (showToast && failedError == null) {
      emitMessage("Saved ${savedUpdates.size} file(s) to project storage.")
    }
  }

  fun getWorkspaceEntryHtml(
    projectId: String,
    homepageRelativePath: String = "index.html",
  ): File = repository.getWorkspaceEntryHtml(projectId, homepageRelativePath)

  // --- Phase 4: HTML 2 APK / HTML to Android App Converter ---

  fun selectHtml2ApkProject(projectId: String? = null) {
    viewModelScope.launch {
      val resolvedProject =
        when {
          !projectId.isNullOrBlank() -> repository.getProjectById(projectId)
          else -> {
            val currentId = _html2ApkState.value.selectedProjectId
            currentId?.let { repository.getProjectById(it) } ?: projects.value.firstOrNull()
          }
        }

      if (resolvedProject == null) {
        _html2ApkState.update {
          it.copy(
            selectedProjectId = null,
            project = null,
            buildConfig = null,
            workspaceFiles = emptyList(),
            configValidationErrors = emptyList(),
          )
        }
      } else {
        loadHtml2ApkForProject(resolvedProject)
      }
      refreshBackendHealthInternal()
    }
  }

  private suspend fun loadHtml2ApkForProject(project: ProjectEntity) {
    val config = repository.getOrCreateBuildConfig(project)
    val files = repository.listProjectFiles(project)
    _html2ApkState.update {
      it.copy(
        selectedProjectId = project.id,
        project = project,
        buildConfig = config,
        workspaceFiles = files,
        urlInput = project.websiteUrl.ifBlank { it.urlInput },
        configValidationErrors = BuildConfigValidator.validateBuildConfig(config),
        errorMessage = null,
      )
    }
  }

  private suspend fun ensureActiveHtml2ApkProject(
    suggestedName: String = "",
    websiteUrl: String = "",
    offlineSnapshotEnabled: Boolean = true,
  ): ProjectEntity {
    val existingId = _html2ApkState.value.selectedProjectId
    val existing = existingId?.let { repository.getProjectById(it) } ?: projects.value.firstOrNull()
    if (existing != null) return existing

    val currentSettings = settings.value
    val (created, _) =
      repository.createOrBuildUrlProject(
        projectName = suggestedName.ifBlank { "HTML2APK App" },
        websiteUrl = websiteUrl,
        template = BaseTemplate.STANDARD_WEBVIEW,
        iconPresetId = AppIconPreset.COBALT_GLOBE.id,
        customIconUri = null,
        offlineSnapshotEnabled = offlineSnapshotEnabled,
        importedUris = emptyList(),
        exportFormat = currentSettings.exportFormat,
        signingKey = currentSettings.signingKey,
      )
    loadHtml2ApkForProject(created)
    return created
  }

  fun importFilesIntoHtml2Apk(uris: List<Uri>, forcedCategory: FileCategory? = null) {
    if (uris.isEmpty()) return
    viewModelScope.launch {
      _html2ApkState.update { it.copy(isBusyImporting = true, errorMessage = null) }
      runCatching {
        val project = ensureActiveHtml2ApkProject(suggestedName = "HTML Web App")
        val imported = repository.importFilesToWorkspace(project, uris, forcedCategory).getOrThrow()
        val refreshed = repository.getProjectById(project.id) ?: project
        val files = repository.listProjectFiles(refreshed)
        var config = repository.getOrCreateBuildConfig(refreshed)

        val uploadedHtml = imported.firstOrNull { it.category == FileCategory.HTML }
        if (uploadedHtml != null && config.sourceMode != Html2ApkSourceMode.LOCAL_HTML.id) {
          config = config.copy(sourceMode = Html2ApkSourceMode.LOCAL_HTML.id)
        }
        if (uploadedHtml != null && uploadedHtml.relativePath != "index.html" &&
          imported.none { it.relativePath == "index.html" }
        ) {
          config = config.copy(homepageRelativePath = uploadedHtml.relativePath)
        }
        repository.saveBuildConfig(config)
        Triple(refreshed, config, files) to imported.size
      }.onSuccess { (triple, count) ->
        val (refreshed, config, files) = triple
        _html2ApkState.update {
          it.copy(
            selectedProjectId = refreshed.id,
            project = refreshed,
            buildConfig = config,
            workspaceFiles = files,
            isBusyImporting = false,
            configValidationErrors = BuildConfigValidator.validateBuildConfig(config),
          )
        }
        if (_workspaceState.value.project?.id == refreshed.id) {
          _workspaceState.update { it.copy(project = refreshed, files = files) }
        }
        emitMessage("Imported $count file(s) into ${refreshed.name}.")
      }.onFailure { err ->
        _html2ApkState.update {
          it.copy(
            isBusyImporting = false,
            errorMessage = err.localizedMessage ?: "File import failed.",
          )
        }
      }
    }
  }

  fun importZipIntoHtml2Apk(zipUri: Uri) {
    viewModelScope.launch {
      _html2ApkState.update { it.copy(isBusyImporting = true, errorMessage = null) }
      runCatching {
        val project = ensureActiveHtml2ApkProject(suggestedName = "Imported Website")
        val result = repository.importZipToWorkspace(project, zipUri).getOrThrow()
        val refreshed = repository.getProjectById(project.id) ?: project
        val files = repository.listProjectFiles(refreshed)
        var config = repository.getOrCreateBuildConfig(refreshed)
        val hasCurrentHome = files.any { it.relativePath == config.homepageRelativePath }
        val resolvedHome =
          if (hasCurrentHome) config.homepageRelativePath
          else files.firstOrNull { it.category == FileCategory.HTML }?.relativePath ?: "index.html"
        config =
          config.copy(
            sourceMode = Html2ApkSourceMode.LOCAL_HTML.id,
            homepageRelativePath = resolvedHome,
          )
        repository.saveBuildConfig(config)
        Triple(refreshed, config, files) to result
      }.onSuccess { (triple, result) ->
        val (refreshed, config, files) = triple
        _html2ApkState.update {
          it.copy(
            selectedProjectId = refreshed.id,
            project = refreshed,
            buildConfig = config,
            workspaceFiles = files,
            isBusyImporting = false,
            configValidationErrors = BuildConfigValidator.validateBuildConfig(config),
          )
        }
        if (_workspaceState.value.project?.id == refreshed.id) {
          _workspaceState.update { it.copy(project = refreshed, files = files) }
        }
        val skippedNote =
          if (result.skippedUnsafeCount > 0) " (${result.skippedUnsafeCount} unsafe entry skipped)"
          else ""
        emitMessage("Extracted ${result.extractedCount} website file(s)$skippedNote.")
      }.onFailure { err ->
        _html2ApkState.update {
          it.copy(
            isBusyImporting = false,
            errorMessage = err.localizedMessage ?: "ZIP extraction failed.",
          )
        }
      }
    }
  }

  fun importFolderIntoHtml2Apk(treeUri: Uri) {
    viewModelScope.launch {
      _html2ApkState.update { it.copy(isBusyImporting = true, errorMessage = null) }
      runCatching {
        val project = ensureActiveHtml2ApkProject(suggestedName = "Folder Website")
        val result = repository.importFolderToWorkspace(project, treeUri).getOrThrow()
        val refreshed = repository.getProjectById(project.id) ?: project
        val files = repository.listProjectFiles(refreshed)
        var config = repository.getOrCreateBuildConfig(refreshed)
        val hasCurrentHome = files.any { it.relativePath == config.homepageRelativePath }
        val resolvedHome =
          if (hasCurrentHome) config.homepageRelativePath
          else files.firstOrNull { it.category == FileCategory.HTML }?.relativePath ?: "index.html"
        config =
          config.copy(
            sourceMode = Html2ApkSourceMode.LOCAL_HTML.id,
            homepageRelativePath = resolvedHome,
          )
        repository.saveBuildConfig(config)
        Triple(refreshed, config, files) to result
      }.onSuccess { (triple, result) ->
        val (refreshed, config, files) = triple
        _html2ApkState.update {
          it.copy(
            selectedProjectId = refreshed.id,
            project = refreshed,
            buildConfig = config,
            workspaceFiles = files,
            isBusyImporting = false,
            configValidationErrors = BuildConfigValidator.validateBuildConfig(config),
          )
        }
        if (_workspaceState.value.project?.id == refreshed.id) {
          _workspaceState.update { it.copy(project = refreshed, files = files) }
        }
        val skippedNote =
          if (result.skippedUnsafeCount > 0) " (${result.skippedUnsafeCount} skipped)"
          else ""
        emitMessage("Imported ${result.importedCount} file(s) from folder$skippedNote.")
      }.onFailure { err ->
        _html2ApkState.update {
          it.copy(
            isBusyImporting = false,
            errorMessage = err.localizedMessage ?: "Folder import failed.",
          )
        }
      }
    }
  }

  fun updateHtml2ApkUrlInput(url: String) {
    _html2ApkState.update { it.copy(urlInput = url) }
  }

  fun importWebsiteUrlToHtml2Apk(offlineMode: Boolean) {
    val rawUrl = _html2ApkState.value.urlInput.trim()
    val urlErr = BuildConfigValidator.validateWebsiteUrl(rawUrl)
    if (urlErr != null) {
      _html2ApkState.update { it.copy(errorMessage = urlErr) }
      emitMessage(urlErr)
      return
    }

    viewModelScope.launch {
      _html2ApkState.update {
        it.copy(
          isBusyImporting = true,
          errorMessage = null,
          urlImportProgress =
            UrlImportProgress(
              stage = if (offlineMode) "Starting URL download..." else "Configuring online URL...",
              isRunning = true,
            ),
        )
      }
      runCatching {
        val project =
          ensureActiveHtml2ApkProject(
            suggestedName =
              rawUrl.removePrefix("https://").removePrefix("http://").substringBefore("/"),
            websiteUrl = rawUrl,
            offlineSnapshotEnabled = offlineMode,
          )
        if (!offlineMode) {
          repository.updateProjectSourceUrl(
            projectId = project.id,
            websiteUrl = rawUrl,
            offlineSnapshotEnabled = false,
          )
          val refreshed = repository.getProjectById(project.id) ?: project
          val files = repository.listProjectFiles(refreshed)
          val config =
            repository.getOrCreateBuildConfig(refreshed).copy(
              sourceMode = Html2ApkSourceMode.ONLINE_URL.id,
            )
          repository.saveBuildConfig(config)
          Triple(refreshed, config, files) to "Online website mode enabled for ${refreshed.websiteUrl}"
        } else {
          val currentCfg = repository.getOrCreateBuildConfig(project)
          val targetHome = BuildConfigValidator.sanitizeHomepageRelativePath(currentCfg.homepageRelativePath)
          val importResult =
            repository.importWebsiteUrlToWorkspace(
              project = project,
              rawUrl = rawUrl,
              targetHtmlPath = targetHome,
              onProgress = { progress ->
                _html2ApkState.update { it.copy(urlImportProgress = progress) }
              },
            ).getOrThrow()
          val refreshed = repository.getProjectById(project.id) ?: project
          val files = repository.listProjectFiles(refreshed)
          val updatedConfig =
            currentCfg.copy(
              sourceMode = Html2ApkSourceMode.OFFLINE_HTML_URL.id,
              homepageRelativePath = importResult.htmlRelativePath,
            )
          repository.saveBuildConfig(updatedConfig)
          Triple(refreshed, updatedConfig, files) to
            "Imported HTML + ${importResult.importedAssetCount} asset(s) from ${importResult.finalUrl}"
        }
      }.onSuccess { (triple, message) ->
        val (refreshed, config, files) = triple
        _html2ApkState.update {
          it.copy(
            selectedProjectId = refreshed.id,
            project = refreshed,
            buildConfig = config,
            workspaceFiles = files,
            urlInput = refreshed.websiteUrl.ifBlank { it.urlInput },
            isBusyImporting = false,
            urlImportProgress = UrlImportProgress(stage = "Completed", isRunning = false),
            configValidationErrors = BuildConfigValidator.validateBuildConfig(config),
          )
        }
        if (_workspaceState.value.project?.id == refreshed.id) {
          _workspaceState.update { it.copy(project = refreshed, files = files) }
        }
        emitMessage(message)
      }.onFailure { err ->
        val msg = err.localizedMessage ?: "Website import failed."
        _html2ApkState.update {
          it.copy(
            isBusyImporting = false,
            urlImportProgress = UrlImportProgress(stage = "Failed", isRunning = false, errorMessage = msg),
            errorMessage = msg,
          )
        }
      }
    }
  }

  fun updateHtml2ApkCustomIcon(uri: Uri) {
    viewModelScope.launch {
      val project = ensureActiveHtml2ApkProject()
      repository.updateProjectCustomIcon(project.id, uri)
        .onSuccess {
          val refreshed = repository.getProjectById(project.id) ?: project
          _html2ApkState.update { it.copy(project = refreshed) }
          emitMessage("Updated app icon for ${refreshed.name}.")
        }
        .onFailure { err ->
          emitMessage("Icon upload failed: ${err.localizedMessage}")
        }
    }
  }

  fun updateBuildConfig(transform: (ProjectBuildConfigEntity) -> ProjectBuildConfigEntity) {
    val current = _html2ApkState.value.buildConfig ?: return
    val updated = transform(current).copy(updatedAt = System.currentTimeMillis())
    val errors = BuildConfigValidator.validateBuildConfig(updated)
    _html2ApkState.update {
      it.copy(buildConfig = updated, configValidationErrors = errors, errorMessage = null)
    }
    saveConfigJob?.cancel()
    saveConfigJob =
      viewModelScope.launch {
        delay(250L)
        repository.saveBuildConfig(updated)
      }
  }

  fun selectBuildTarget(target: RemoteBuildTarget) {
    _html2ApkState.update { it.copy(selectedBuildTarget = target) }
  }

  fun selectBuildVariant(variant: RemoteBuildVariant) {
    _html2ApkState.update { it.copy(selectedBuildVariant = variant) }
  }

  fun checkBuildBackendConnection() {
    viewModelScope.launch {
      refreshBackendHealthInternal()
    }
  }

  private suspend fun refreshBackendHealthInternal(): Pair<BackendConnectionState, String> {
    _html2ApkState.update {
      it.copy(
        backendConnectionState = BackendConnectionState.CHECKING,
        backendStatusMessage = "Checking build backend...",
      )
    }
    val customUrl = settings.value.customBackendUrl
    val (state, msg) = repository.checkBuildBackendHealth(customUrl)
    _html2ApkState.update {
      it.copy(
        backendConnectionState = state,
        backendStatusMessage = msg,
      )
    }
    return state to msg
  }

  fun saveCustomBackendUrl(url: String) {
    viewModelScope.launch {
      repository.setCustomBackendUrl(url)
      delay(80L)
      val (_, msg) = refreshBackendHealthInternal()
      emitMessage(msg)
    }
  }

  fun triggerRemoteBuild(
    target: RemoteBuildTarget = _html2ApkState.value.selectedBuildTarget,
    variant: RemoteBuildVariant = _html2ApkState.value.selectedBuildVariant,
  ) {
    viewModelScope.launch {
      val project = _html2ApkState.value.project ?: ensureActiveHtml2ApkProject()
      val config = _html2ApkState.value.buildConfig ?: repository.getOrCreateBuildConfig(project)
      repository.saveBuildConfig(config)

      val validationErrors = BuildConfigValidator.validateBuildConfig(config)
      if (validationErrors.isNotEmpty()) {
        _html2ApkState.update {
          it.copy(configValidationErrors = validationErrors, errorMessage = validationErrors.first())
        }
        emitMessage(validationErrors.first())
        return@launch
      }

      if (config.sourceMode == Html2ApkSourceMode.ONLINE_URL.id) {
        val urlErr = BuildConfigValidator.validateWebsiteUrl(project.websiteUrl.ifBlank { _html2ApkState.value.urlInput })
        if (urlErr != null) {
          _html2ApkState.update { it.copy(errorMessage = urlErr) }
          emitMessage(urlErr)
          return@launch
        }
      }

      _html2ApkState.update {
        it.copy(
          selectedBuildTarget = target,
          selectedBuildVariant = variant,
          isSubmittingBuild = true,
          errorMessage = null,
        )
      }

      val (healthState, healthMsg) = refreshBackendHealthInternal()
      if (healthState != BackendConnectionState.CONNECTED) {
        _html2ApkState.update {
          it.copy(
            isSubmittingBuild = false,
            errorMessage = "Backend Not Connected — real APK/AAB compilation requires an active Build Worker.",
          )
        }
        emitMessage(healthMsg)
        return@launch
      }

      val customUrl = settings.value.customBackendUrl
      repository.submitRemoteBuild(
        customBackendUrl = customUrl,
        project = project,
        config = config,
        target = target,
        variant = variant,
      ).onSuccess { job ->
        _html2ApkState.update { it.copy(isSubmittingBuild = false) }
        emitMessage("Queued ${target.label} (${variant.label}) build #${job.id}.")
        startPollingRemoteBuild(customUrl, job)
      }.onFailure { err ->
        val msg = err.localizedMessage ?: "Failed to submit remote build."
        _html2ApkState.update { it.copy(isSubmittingBuild = false, errorMessage = msg) }
        emitMessage(msg)
      }
    }
  }

  private fun startPollingRemoteBuild(customUrl: String, initialJob: RemoteBuildJobEntity) {
    buildPollingJob?.cancel()
    buildPollingJob =
      viewModelScope.launch {
        var current = initialJob
        repeat(180) {
          val status = RemoteBuildStatus.fromId(current.status)
          if (status.isTerminal) {
            if (status == RemoteBuildStatus.SUCCEEDED) {
              if (current.apkRemoteAvailable && current.apkLocalPath == null) {
                repository.downloadRemoteArtifact(customUrl, current, "apk")
                  .onSuccess { (updated, _) -> current = updated }
              }
              if (current.aabRemoteAvailable && current.aabLocalPath == null) {
                repository.downloadRemoteArtifact(customUrl, current, "aab")
                  .onSuccess { (updated, _) -> current = updated }
              }
              emitMessage("Build #${current.id} succeeded! Artifacts ready.")
            } else {
              emitMessage("Build #${current.id} failed: ${current.errorMessage ?: "See build logs"}")
            }
            return@launch
          }
          delay(2_000L)
          repository.pollRemoteBuild(customUrl, current)
            .onSuccess { updated -> current = updated }
        }
      }
  }

  fun downloadRemoteArtifact(job: RemoteBuildJobEntity, type: String) {
    viewModelScope.launch {
      val customUrl = settings.value.customBackendUrl
      repository.downloadRemoteArtifact(customUrl, job, type)
        .onSuccess { (_, info) ->
          emitMessage("Downloaded ${info.file.name} (${formatBytesHelper(info.sizeBytes)})")
        }
        .onFailure { err ->
          emitMessage("Download failed: ${err.localizedMessage ?: "Backend unavailable"}")
        }
    }
  }

  fun deleteRemoteBuildJob(job: RemoteBuildJobEntity) {
    viewModelScope.launch {
      repository.deleteRemoteBuildJob(job)
      emitMessage("Removed build #${job.id}")
    }
  }

  fun dismissHtml2ApkError() {
    _html2ApkState.update { it.copy(errorMessage = null) }
  }

  suspend fun getBuildConfigForPreview(projectId: String): ProjectBuildConfigEntity? {
    val project = repository.getProjectById(projectId) ?: return null
    return repository.getOrCreateBuildConfig(project)
  }

  // --- Builds, Inspector & Settings (Phase 1 Preserved) ---

  fun rebuildProject(project: ProjectEntity) {
    val currentSettings = settings.value
    viewModelScope.launch {
      runCatching {
        repository.rebuildProject(project, currentSettings.exportFormat, currentSettings.signingKey)
      }.onSuccess { artifact ->
        refreshCacheSize()
        emitMessage("Rebuilt ${project.name} (${currentSettings.exportFormat.extension.uppercase()}) • ${artifact.artifactSizeBytes / 1024} KB")
      }.onFailure { err ->
        emitMessage("Rebuild error: ${err.localizedMessage ?: "Failed"}")
      }
    }
  }

  fun deleteBuildArtifact(artifact: BuildArtifactEntity) {
    viewModelScope.launch {
      repository.deleteBuildArtifact(artifact)
      emitMessage("Deleted build ${artifact.id}")
    }
  }

  fun updateInspectorUrl(url: String) {
    _inspectorState.update { it.copy(inspectUrl = url) }
  }

  fun selectInspectorProject(projectId: String?) {
    _inspectorState.update { it.copy(selectedProjectId = projectId) }
    val proj = projects.value.find { it.id == projectId }
    if (proj != null && proj.websiteUrl.isNotBlank()) {
      _inspectorState.update { it.copy(inspectUrl = proj.websiteUrl) }
      runInspectorUrlProbe(proj.websiteUrl)
    }
  }

  fun runInspectorUrlProbe(overrideUrl: String? = null) {
    val target = overrideUrl ?: _inspectorState.value.inspectUrl
    if (target.isBlank()) {
      emitMessage("Enter a URL to inspect.")
      return
    }
    viewModelScope.launch {
      _inspectorState.update { it.copy(isInspectingUrl = true) }
      val result = repository.checkUrl(target)
      _inspectorState.update { it.copy(isInspectingUrl = false, probeResult = result) }
    }
  }

  fun refreshDeviceInspection() {
    viewModelScope.launch {
      _inspectorState.update { it.copy(isInspectingDevice = true) }
      val info = repository.inspectDeviceWebEngine()
      _inspectorState.update { it.copy(isInspectingDevice = false, deviceWebEngineInfo = info) }
    }
  }

  fun setDarkMode(enabled: Boolean) {
    viewModelScope.launch { repository.setDarkMode(enabled) }
  }

  fun setExportFormat(format: ExportFormat) {
    viewModelScope.launch {
      repository.setExportFormat(format)
      emitMessage("Export format set to ${format.label}")
    }
  }

  fun updateSigningKey(config: SigningKeyConfig) {
    viewModelScope.launch {
      repository.updateSigningKey(config)
      emitMessage("Signing profile \"${config.alias}\" saved.")
    }
  }

  fun setDeepPackageInspection(enabled: Boolean) {
    viewModelScope.launch { repository.setDeepPackageInspection(enabled) }
  }

  fun refreshCacheSize() {
    viewModelScope.launch {
      _cacheSizeBytes.value = repository.getCacheSizeBytes()
    }
  }

  fun clearCache() {
    viewModelScope.launch {
      val freed = repository.clearCaches()
      _cacheSizeBytes.value = repository.getCacheSizeBytes()
      emitMessage("Cleared ${formatBytesHelper(freed)} from local cache & snapshots.")
    }
  }

  suspend fun getProjectById(id: String): ProjectEntity? = repository.getProjectById(id)

  fun buildManifestPreview(project: ProjectEntity): String =
    repository.buildManifestPreview(project)

  fun getParsedAssets(project: ProjectEntity) =
    repository.parseAssets(project.importedAssetsSerialized)

  fun sanitizePackagePreview(name: String): String =
    "com.web2apk.${repository.bundleGenerator.sanitizePackageSlug(name)}"

  fun emitMessage(message: String) {
    viewModelScope.launch { _snackbarMessage.emit(message) }
  }

  private fun formatBytesHelper(bytes: Long): String =
    when {
      bytes < 1024L -> "$bytes B"
      bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
      else -> String.format("%.2f MB", bytes / (1024.0 * 1024.0))
    }
}
