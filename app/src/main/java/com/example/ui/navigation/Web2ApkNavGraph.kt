package com.example.ui.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.AppSettingsState
import com.example.data.local.BuildArtifactEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.RemoteBuildJobEntity
import com.example.data.model.ProjectSortOption
import com.example.ui.screens.BuildsScreen
import com.example.ui.screens.CreateProjectScreen
import com.example.ui.screens.FileEditorScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.Html2ApkScreen
import com.example.ui.screens.InspectorScreen
import com.example.ui.screens.PreviewWebViewScreen
import com.example.ui.screens.ProjectWorkspaceScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.editor.MultiTabEditorUiState
import com.example.ui.viewmodel.CreateProjectUiState
import com.example.ui.viewmodel.HomeUiState
import com.example.ui.viewmodel.Html2ApkUiState
import com.example.ui.viewmodel.InspectorUiState
import com.example.ui.viewmodel.ProjectWorkspaceUiState
import com.example.ui.viewmodel.Web2ApkViewModel

object AppRoutes {
  const val HOME = "home"
  const val HTML_TO_APK = "html2apk"
  const val BUILDS = "builds"
  const val INSPECTOR = "inspector"
  const val SETTINGS = "settings"
  const val CREATE_PROJECT = "create_project"
  const val WORKSPACE = "workspace/{projectId}"
  const val FILE_EDITOR = "editor/{projectId}"
  const val PREVIEW = "preview/{projectId}?local={local}"

  fun workspaceRoute(projectId: String): String = "workspace/$projectId"
  fun fileEditorRoute(projectId: String): String = "editor/$projectId"
  fun previewRoute(projectId: String, preferLocal: Boolean = false): String =
    "preview/$projectId?local=$preferLocal"
}

private data class BottomNavTab(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val BottomNavTabs =
  listOf(
    BottomNavTab(AppRoutes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    BottomNavTab(AppRoutes.HTML_TO_APK, "HTML2APK", Icons.Filled.Android, Icons.Outlined.Android, "nav_html2apk"),
    BottomNavTab(AppRoutes.BUILDS, "Builds", Icons.Filled.Build, Icons.Outlined.Build, "nav_builds"),
    BottomNavTab(AppRoutes.INSPECTOR, "Inspector", Icons.Filled.Policy, Icons.Outlined.Policy, "nav_inspector"),
    BottomNavTab(AppRoutes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings"),
  )

@Composable
fun Web2ApkRootScreen(
  viewModel: Web2ApkViewModel,
  modifier: Modifier = Modifier,
) {
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination
  val currentRoute = currentDestination?.route

  val showBottomBar =
    currentRoute in
      setOf(
        AppRoutes.HOME,
        AppRoutes.HTML_TO_APK,
        AppRoutes.BUILDS,
        AppRoutes.INSPECTOR,
        AppRoutes.SETTINGS,
      )

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(Unit) {
    viewModel.snackbarMessage.collect { msg ->
      snackbarHostState.currentSnackbarData?.dismiss()
      snackbarHostState.showSnackbar(msg)
    }
  }

  val homeState by viewModel.homeState.collectAsStateWithLifecycle()
  val createState by viewModel.createState.collectAsStateWithLifecycle()
  val inspectorState by viewModel.inspectorState.collectAsStateWithLifecycle()
  val workspaceState by viewModel.workspaceState.collectAsStateWithLifecycle()
  val editorState by viewModel.editorState.collectAsStateWithLifecycle()
  val html2ApkState by viewModel.html2ApkState.collectAsStateWithLifecycle()
  val allProjects by viewModel.projects.collectAsStateWithLifecycle()
  val filteredProjects by viewModel.filteredProjects.collectAsStateWithLifecycle()
  val searchQuery by viewModel.projectSearchQuery.collectAsStateWithLifecycle()
  val sortOption by viewModel.projectSortOption.collectAsStateWithLifecycle()
  val buildArtifacts by viewModel.buildArtifacts.collectAsStateWithLifecycle()
  val remoteBuildJobs by viewModel.remoteBuildJobs.collectAsStateWithLifecycle()
  val settings by viewModel.settings.collectAsStateWithLifecycle()
  val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()

  fun navigateTopLevel(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val useNavigationRail = maxWidth >= 840.dp

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        if (showBottomBar && !useNavigationRail) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
          ) {
            BottomNavTabs.forEach { tab ->
              val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
              NavigationBarItem(
                selected = selected,
                onClick = { navigateTopLevel(tab.route) },
                modifier = Modifier.testTag(tab.testTag),
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = tab.label,
                  )
                },
                label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                colors =
                  NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                  ),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier =
          Modifier
            .fillMaxSize()
            .padding(innerPadding),
      ) {
        if (showBottomBar && useNavigationRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.windowInsetsPadding(WindowInsets(0.dp)),
          ) {
            BottomNavTabs.forEach { tab ->
              val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
              NavigationRailItem(
                selected = selected,
                onClick = { navigateTopLevel(tab.route) },
                modifier = Modifier.testTag(tab.testTag),
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = tab.label,
                  )
                },
                label = { Text(tab.label) },
              )
            }
          }
        }

        Web2ApkNavHost(
          navController = navController,
          viewModel = viewModel,
          homeState = homeState,
          createState = createState,
          inspectorState = inspectorState,
          workspaceState = workspaceState,
          editorState = editorState,
          html2ApkState = html2ApkState,
          allProjects = allProjects,
          filteredProjects = filteredProjects,
          searchQuery = searchQuery,
          sortOption = sortOption,
          buildArtifacts = buildArtifacts,
          remoteBuildJobs = remoteBuildJobs,
          settings = settings,
          cacheSizeBytes = cacheSizeBytes,
          onNavigateTopLevel = ::navigateTopLevel,
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun Web2ApkNavHost(
  navController: NavHostController,
  viewModel: Web2ApkViewModel,
  homeState: HomeUiState,
  createState: CreateProjectUiState,
  inspectorState: InspectorUiState,
  workspaceState: ProjectWorkspaceUiState,
  editorState: MultiTabEditorUiState,
  html2ApkState: Html2ApkUiState,
  allProjects: List<ProjectEntity>,
  filteredProjects: List<ProjectEntity>,
  searchQuery: String,
  sortOption: ProjectSortOption,
  buildArtifacts: List<BuildArtifactEntity>,
  remoteBuildJobs: List<RemoteBuildJobEntity>,
  settings: AppSettingsState,
  cacheSizeBytes: Long,
  onNavigateTopLevel: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  NavHost(
    navController = navController,
    startDestination = AppRoutes.HOME,
    modifier = modifier.fillMaxSize(),
  ) {
    composable(AppRoutes.HOME) {
      HomeScreen(
        state = homeState,
        recentProjects = filteredProjects,
        totalProjectCount = allProjects.size,
        searchQuery = searchQuery,
        sortOption = sortOption,
        activeExportFormat = settings.exportFormat,
        onUrlChange = viewModel::updateHomeUrl,
        onToggleOfflineSnapshot = viewModel::toggleHomeOfflineSnapshot,
        onCheckUrlClick = viewModel::checkHomeUrl,
        onBuildUrlClick = {
          viewModel.buildHomeUrl {
            onNavigateTopLevel(AppRoutes.BUILDS)
          }
        },
        onCreateProjectClick = {
          viewModel.prefillCreateFromHomeUrl()
          navController.navigate(AppRoutes.CREATE_PROJECT)
        },
        onSearchQueryChange = viewModel::updateProjectSearchQuery,
        onSortOptionChange = viewModel::updateProjectSortOption,
        onOpenProjectWorkspace = { project ->
          navController.navigate(AppRoutes.workspaceRoute(project.id))
        },
        onPreviewProject = { project ->
          navController.navigate(AppRoutes.previewRoute(project.id, preferLocal = false))
        },
        onInspectProject = { project ->
          viewModel.selectInspectorProject(project.id)
          onNavigateTopLevel(AppRoutes.INSPECTOR)
        },
        onRenameProject = viewModel::renameProject,
        onDuplicateProject = viewModel::duplicateProject,
        onDeleteProject = { project -> viewModel.deleteProject(project) },
        onPrepareExportZip = viewModel::prepareProjectZipExport,
        onExportMessage = viewModel::emitMessage,
        onInspectLastProbe = {
          homeState.probeResult?.finalUrl?.let { url ->
            viewModel.updateInspectorUrl(url)
            viewModel.runInspectorUrlProbe(url)
          }
          onNavigateTopLevel(AppRoutes.INSPECTOR)
        },
        onOpenHtml2Apk = {
          viewModel.selectHtml2ApkProject(null)
          onNavigateTopLevel(AppRoutes.HTML_TO_APK)
        },
      )
    }

    composable(AppRoutes.HTML_TO_APK) {
      Html2ApkScreen(
        state = html2ApkState,
        allProjects = allProjects,
        remoteBuildJobs = remoteBuildJobs,
        customBackendUrl = settings.customBackendUrl,
        onSelectProject = viewModel::selectHtml2ApkProject,
        onCreateNewProject = { navController.navigate(AppRoutes.CREATE_PROJECT) },
        onImportFiles = viewModel::importFilesIntoHtml2Apk,
        onImportZip = viewModel::importZipIntoHtml2Apk,
        onImportFolder = viewModel::importFolderIntoHtml2Apk,
        onUrlInputChange = viewModel::updateHtml2ApkUrlInput,
        onImportWebsiteUrl = viewModel::importWebsiteUrlToHtml2Apk,
        onPickAppIcon = viewModel::updateHtml2ApkCustomIcon,
        onUpdateConfig = viewModel::updateBuildConfig,
        onOpenPreview = { projectId ->
          navController.navigate(AppRoutes.previewRoute(projectId, preferLocal = true))
        },
        onOpenCodeEditor = { projectId, initialPath ->
          viewModel.openProjectInCodeEditor(projectId, initialPath)
          navController.navigate(AppRoutes.fileEditorRoute(projectId))
        },
        onOpenFileManager = { projectId ->
          navController.navigate(AppRoutes.workspaceRoute(projectId))
        },
        onSelectBuildVariant = viewModel::selectBuildVariant,
        onTriggerBuild = viewModel::triggerRemoteBuild,
        onTestBackendConnection = viewModel::checkBuildBackendConnection,
        onSaveBackendUrl = viewModel::saveCustomBackendUrl,
        onDownloadArtifact = viewModel::downloadRemoteArtifact,
        onDeleteRemoteJob = viewModel::deleteRemoteBuildJob,
        onDismissError = viewModel::dismissHtml2ApkError,
        onMessage = viewModel::emitMessage,
      )
    }

    composable(AppRoutes.CREATE_PROJECT) {
      CreateProjectScreen(
        state = createState,
        packagePreview =
          viewModel.sanitizePackagePreview(
            createState.projectName.ifBlank {
              createState.websiteUrl.removePrefix("https://").removePrefix("http://")
                .substringBefore("/")
            }
          ),
        onBackClick = { navController.popBackStack() },
        onProjectNameChange = viewModel::updateCreateProjectName,
        onWebsiteUrlChange = viewModel::updateCreateWebsiteUrl,
        onSelectIconPreset = viewModel::selectCreateIconPreset,
        onCustomIconPicked = viewModel::setCreateCustomIconUri,
        onSelectBaseTemplate = viewModel::selectCreateBaseTemplate,
        onToggleImageGallery = viewModel::toggleImageGalleryTemplate,
        onToggleOfflineSnapshot = viewModel::toggleCreateOfflineSnapshot,
        onFilesImported = viewModel::addImportedUris,
        onRemoveImportedUri = viewModel::removeImportedUri,
        onCreateClick = {
          viewModel.createProject { created ->
            navController.popBackStack()
            navController.navigate(AppRoutes.workspaceRoute(created.id))
          }
        },
      )
    }

    composable(
      route = AppRoutes.WORKSPACE,
      arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
    ) { backStackEntry ->
      val projectId = backStackEntry.arguments?.getString("projectId").orEmpty()
      ProjectWorkspaceScreen(
        projectId = projectId,
        state = workspaceState,
        onLoadWorkspace = viewModel::loadProjectWorkspace,
        onBackClick = { navController.popBackStack() },
        onFilterCategory = viewModel::setWorkspaceCategoryFilter,
        onCreateFile = viewModel::createWorkspaceFile,
        onRenameFile = viewModel::renameWorkspaceFile,
        onDeleteFile = viewModel::deleteWorkspaceFile,
        onOpenTextFile = { fileItem ->
          viewModel.openFileInEditor(projectId, fileItem)
          navController.navigate(AppRoutes.fileEditorRoute(projectId))
        },
        onOpenCodeEditor = {
          viewModel.openProjectInCodeEditor(projectId)
          navController.navigate(AppRoutes.fileEditorRoute(projectId))
        },
        onImportFiles = viewModel::importFilesIntoWorkspace,
        onImportZip = viewModel::importZipIntoWorkspace,
        onPrepareExportZip = viewModel::prepareProjectZipExport,
        onRenameProject = viewModel::renameProject,
        onDuplicateProject = viewModel::duplicateProject,
        onDeleteProject = { proj ->
          viewModel.deleteProject(proj) {
            navController.popBackStack()
          }
        },
        onPreviewProject = { proj ->
          navController.navigate(AppRoutes.previewRoute(proj.id, preferLocal = true))
        },
        onOpenHtml2Apk = { proj ->
          viewModel.selectHtml2ApkProject(proj.id)
          onNavigateTopLevel(AppRoutes.HTML_TO_APK)
        },
        onDismissError = viewModel::dismissWorkspaceError,
        onMessage = viewModel::emitMessage,
      )
    }

    composable(
      route = AppRoutes.FILE_EDITOR,
      arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
    ) { backStackEntry ->
      val projectId = backStackEntry.arguments?.getString("projectId").orEmpty()
      FileEditorScreen(
        state = editorState,
        onSelectTab = viewModel::selectEditorTab,
        onCloseTab = viewModel::closeEditorTab,
        onSwitchCategory = viewModel::switchQuickCategoryTab,
        onOpenFileFromWorkspace = viewModel::openWorkspaceFileTab,
        onTextFieldChange = viewModel::onEditorTextFieldChange,
        onSaveNow = viewModel::saveActiveTabNow,
        onFlushSave = viewModel::flushEditorSave,
        onUndo = viewModel::undoEditor,
        onRedo = viewModel::redoEditor,
        onFormatCode = viewModel::formatActiveTabCode,
        onSelectAll = viewModel::selectAllEditorText,
        onGetCopyText = viewModel::getSelectedOrCurrentLineForCopy,
        onInsertOrPaste = viewModel::insertOrPasteEditorText,
        onIncreaseFontSize = viewModel::increaseEditorFontSize,
        onDecreaseFontSize = viewModel::decreaseEditorFontSize,
        onToggleEditorTheme = viewModel::toggleEditorTheme,
        onToggleFindReplace = viewModel::toggleFindReplaceBar,
        onFindQueryChange = viewModel::updateFindQuery,
        onReplaceQueryChange = viewModel::updateReplaceQuery,
        onToggleMatchCase = viewModel::toggleFindMatchCase,
        onFindNext = viewModel::findNextMatch,
        onFindPrev = viewModel::findPreviousMatch,
        onReplaceOne = viewModel::replaceCurrentMatch,
        onReplaceAll = viewModel::replaceAllMatches,
        onMessage = viewModel::emitMessage,
        onBackClick = { navController.popBackStack() },
        onPreviewAppClick = {
          viewModel.saveAllAndThen {
            navController.navigate(AppRoutes.previewRoute(projectId, preferLocal = true))
          }
        },
      )
    }

    composable(AppRoutes.BUILDS) {
      BuildsScreen(
        artifacts = buildArtifacts,
        projects = allProjects,
        remoteBuildJobs = remoteBuildJobs,
        onLaunchPreview = { projectId ->
          navController.navigate(AppRoutes.previewRoute(projectId, preferLocal = false))
        },
        onRebuildProject = viewModel::rebuildProject,
        onDeleteArtifact = viewModel::deleteBuildArtifact,
        onGoToCreateProject = { navController.navigate(AppRoutes.CREATE_PROJECT) },
        onOpenHtml2Apk = {
          viewModel.selectHtml2ApkProject(null)
          onNavigateTopLevel(AppRoutes.HTML_TO_APK)
        },
        onDownloadRemoteArtifact = viewModel::downloadRemoteArtifact,
        onDeleteRemoteJob = viewModel::deleteRemoteBuildJob,
        onExportMessage = viewModel::emitMessage,
      )
    }

    composable(AppRoutes.INSPECTOR) {
      InspectorScreen(
        state = inspectorState,
        projects = allProjects,
        deepManifestEnabled = settings.deepPackageInspection,
        onUrlChange = viewModel::updateInspectorUrl,
        onRunUrlProbe = { viewModel.runInspectorUrlProbe() },
        onSelectProject = viewModel::selectInspectorProject,
        onRefreshDeviceEngine = viewModel::refreshDeviceInspection,
        getManifestPreview = viewModel::buildManifestPreview,
        getParsedAssets = viewModel::getParsedAssets,
      )
    }

    composable(AppRoutes.SETTINGS) {
      SettingsScreen(
        settings = settings,
        cacheSizeBytes = cacheSizeBytes,
        onToggleDarkMode = viewModel::setDarkMode,
        onSelectExportFormat = viewModel::setExportFormat,
        onSaveSigningKey = viewModel::updateSigningKey,
        onToggleDeepInspection = viewModel::setDeepPackageInspection,
        onOpenPackageInspector = { onNavigateTopLevel(AppRoutes.INSPECTOR) },
        onClearCache = viewModel::clearCache,
        onSaveBackendUrl = viewModel::saveCustomBackendUrl,
        onTestBackendConnection = viewModel::checkBuildBackendConnection,
      )
    }

    composable(
      route = AppRoutes.PREVIEW,
      arguments =
        listOf(
          navArgument("projectId") { type = NavType.StringType },
          navArgument("local") {
            type = NavType.BoolType
            defaultValue = false
          },
        ),
    ) { backStackEntry ->
      val projectId = backStackEntry.arguments?.getString("projectId").orEmpty()
      val preferLocal = backStackEntry.arguments?.getBoolean("local") ?: false
      PreviewWebViewScreen(
        projectId = projectId,
        preferWorkspace = preferLocal,
        loadProject = viewModel::getProjectById,
        loadBuildConfig = viewModel::getBuildConfigForPreview,
        getWorkspaceEntryHtml = viewModel::getWorkspaceEntryHtml,
        onBackClick = { navController.popBackStack() },
      )
    }
  }
}
