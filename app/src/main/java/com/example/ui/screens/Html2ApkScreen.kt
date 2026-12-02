package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Css
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Html
import androidx.compose.material.icons.filled.Http
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Javascript
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ProjectBuildConfigEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.RemoteBuildJobEntity
import com.example.data.model.BackendConnectionState
import com.example.data.model.FileCategory
import com.example.data.model.RemoteBuildTarget
import com.example.data.model.RemoteBuildVariant
import com.example.ui.components.Html2ApkAppConfigCard
import com.example.ui.components.Html2ApkWebViewSettingsCard
import com.example.ui.components.RemoteBuildJobCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.formatByteSize
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer
import com.example.ui.viewmodel.Html2ApkUiState
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Html2ApkScreen(
  state: Html2ApkUiState,
  allProjects: List<ProjectEntity>,
  remoteBuildJobs: List<RemoteBuildJobEntity>,
  customBackendUrl: String,
  onSelectProject: (String?) -> Unit,
  onCreateNewProject: () -> Unit,
  onImportFiles: (List<Uri>, FileCategory?) -> Unit,
  onImportZip: (Uri) -> Unit,
  onImportFolder: (Uri) -> Unit,
  onUrlInputChange: (String) -> Unit,
  onImportWebsiteUrl: (offlineMode: Boolean) -> Unit,
  onPickAppIcon: (Uri) -> Unit,
  onUpdateConfig: ((ProjectBuildConfigEntity) -> ProjectBuildConfigEntity) -> Unit,
  onOpenPreview: (String) -> Unit,
  onOpenCodeEditor: (String, String?) -> Unit,
  onOpenFileManager: (String) -> Unit,
  onSelectBuildVariant: (RemoteBuildVariant) -> Unit,
  onTriggerBuild: (RemoteBuildTarget, RemoteBuildVariant) -> Unit,
  onTestBackendConnection: () -> Unit,
  onSaveBackendUrl: (String) -> Unit,
  onDownloadArtifact: (RemoteBuildJobEntity, String) -> Unit,
  onDeleteRemoteJob: (RemoteBuildJobEntity) -> Unit,
  onDismissError: () -> Unit,
  onMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current

  LaunchedEffect(Unit) {
    onSelectProject(state.selectedProjectId)
  }

  var pendingCategory by remember { mutableStateOf<FileCategory?>(null) }
  var pendingSaveFile by remember { mutableStateOf<File?>(null) }
  var showBackendUrlDialog by remember { mutableStateOf(false) }

  val importFilesLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenMultipleDocuments(),
      onResult = { uris ->
        if (uris.isNotEmpty()) {
          onImportFiles(uris, pendingCategory)
        }
        pendingCategory = null
      },
    )

  val importZipLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocument(),
      onResult = { uri ->
        if (uri != null) onImportZip(uri)
      },
    )

  val importFolderLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocumentTree(),
      onResult = { treeUri ->
        if (treeUri != null) onImportFolder(treeUri)
      },
    )

  val saveArtifactLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.CreateDocument("*/*"),
      onResult = { destUri ->
        val src = pendingSaveFile
        if (destUri != null && src != null && src.exists()) {
          runCatching {
            context.contentResolver.openOutputStream(destUri)?.use { out ->
              src.inputStream().use { input -> input.copyTo(out) }
            }
          }.onSuccess {
            onMessage("Saved ${src.name} to device.")
          }.onFailure { err ->
            onMessage("Save failed: ${err.localizedMessage}")
          }
        }
        pendingSaveFile = null
      },
    )

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 780.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // 1. Hero Header + Project Selector
      item {
        ElevatedCard(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
        ) {
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .background(
                  Brush.linearGradient(
                    listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                  )
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Icon(Icons.Filled.Android, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text("HTML 2 APK Studio", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(
                  text = "Convert HTML, ZIP, folders, or URLs into real APK & AAB apps",
                  style = MaterialTheme.typography.bodySmall,
                  color = Color.White.copy(alpha = 0.88f),
                )
              }
            }

            if (allProjects.isNotEmpty()) {
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(allProjects, key = { it.id }) { proj ->
                  val selected = proj.id == state.project?.id
                  Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) Color.White else Color.White.copy(alpha = 0.2f),
                    modifier = Modifier.clickable { onSelectProject(proj.id) },
                  ) {
                    Text(
                      text = proj.name,
                      style = MaterialTheme.typography.labelMedium,
                      color = if (selected) MaterialTheme.colorScheme.primary else Color.White,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                  }
                }
              }
            } else {
              OutlinedButton(
                onClick = onCreateNewProject,
                shape = RoundedCornerShape(12.dp),
              ) {
                Text("Create Full Project", color = Color.White)
              }
            }
          }
        }
      }

      if (!state.errorMessage.isNullOrBlank()) {
        item {
          Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
              Text(
                text = state.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
              )
              TextButton(onClick = onDismissError) { Text("Dismiss") }
            }
          }
        }
      }

      // 2. HTML, ZIP, Folder & Website URL Import Card
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("1. Import HTML Website or URL", style = MaterialTheme.typography.titleMedium)

            if (state.isBusyImporting) {
              LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Button(
                onClick = {
                  pendingCategory = FileCategory.HTML
                  importFilesLauncher.launch(arrayOf("text/html", "text/plain", "*/*"))
                },
                modifier = Modifier.testTag("html2apk_upload_html_button"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(Icons.Filled.Html, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Upload HTML")
              }

              FilledTonalButton(
                onClick = {
                  importZipLauncher.launch(
                    arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")
                  )
                },
                modifier = Modifier.testTag("html2apk_upload_zip_button"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Upload ZIP")
              }

              OutlinedButton(
                onClick = { importFolderLauncher.launch(null) },
                modifier = Modifier.testTag("html2apk_import_folder_button"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Import Folder")
              }

              OutlinedButton(
                onClick = {
                  pendingCategory = FileCategory.CSS
                  importFilesLauncher.launch(arrayOf("text/css", "text/*", "*/*"))
                },
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(Icons.Filled.Css, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("CSS")
              }

              OutlinedButton(
                onClick = {
                  pendingCategory = FileCategory.JS
                  importFilesLauncher.launch(arrayOf("application/javascript", "text/javascript", "text/*", "*/*"))
                },
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(Icons.Filled.Javascript, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("JS")
              }

              OutlinedButton(
                onClick = {
                  pendingCategory = null
                  importFilesLauncher.launch(arrayOf("image/*", "video/*", "audio/*", "*/*"))
                },
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Media")
              }
            }

            HorizontalDivider()

            OutlinedTextField(
              value = state.urlInput,
              onValueChange = onUrlInputChange,
              label = { Text("Website URL (Online or Offline Import)") },
              placeholder = { Text("https://example.com") },
              singleLine = true,
              leadingIcon = { Icon(Icons.Filled.Http, contentDescription = null) },
              modifier = Modifier.fillMaxWidth().testTag("html2apk_website_url_input"),
              shape = RoundedCornerShape(12.dp),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = { onImportWebsiteUrl(false) },
                enabled = !state.isBusyImporting,
                modifier = Modifier.weight(1f).testTag("html2apk_online_mode_button"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Text("Use Online URL")
              }
              FilledTonalButton(
                onClick = { onImportWebsiteUrl(true) },
                enabled = !state.isBusyImporting,
                modifier = Modifier.weight(1f).testTag("html2apk_offline_import_button"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Import Offline HTML")
              }
            }

            AnimatedVisibility(visible = state.urlImportProgress.isRunning) {
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  text = state.urlImportProgress.stage,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
              }
            }
          }
        }
      }

      // 3. Project File List & Live Preview Card
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("2. Workspace Files & Live Preview", style = MaterialTheme.typography.titleMedium)
                Text(
                  text = "${state.workspaceFiles.size} file(s) • ${formatByteSize(state.workspaceFiles.sumOf { it.sizeBytes })}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              val activeProj = state.project
              if (activeProj != null) {
                Button(
                  onClick = { onOpenPreview(activeProj.id) },
                  modifier = Modifier.testTag("html2apk_preview_button"),
                  shape = RoundedCornerShape(12.dp),
                ) {
                  Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Preview")
                }
              }
            }

            val activeProj = state.project
            if (activeProj != null) {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                  onClick = { onOpenCodeEditor(activeProj.id, null) },
                  modifier = Modifier.weight(1f).testTag("html2apk_open_editor_button"),
                  shape = RoundedCornerShape(10.dp),
                ) {
                  Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Code Editor")
                }
                OutlinedButton(
                  onClick = { onOpenFileManager(activeProj.id) },
                  modifier = Modifier.weight(1f).testTag("html2apk_open_files_button"),
                  shape = RoundedCornerShape(10.dp),
                ) {
                  Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("File Manager")
                }
              }
            }

            if (state.workspaceFiles.isEmpty()) {
              Text(
                text = "Upload an HTML file, ZIP archive, folder, or import a website URL above to populate your workspace.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              state.workspaceFiles.take(8).forEach { item ->
                Row(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .clickable {
                        if (item.category.isTextEditable && activeProj != null) {
                          onOpenCodeEditor(activeProj.id, item.relativePath)
                        }
                      }
                      .padding(vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  StatusPill(
                    text = item.category.badge,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                  )
                  Text(
                    text = item.relativePath,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = formatByteSize(item.sizeBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              if (state.workspaceFiles.size > 8 && activeProj != null) {
                TextButton(onClick = { onOpenFileManager(activeProj.id) }) {
                  Text("View all ${state.workspaceFiles.size} files")
                }
              }
            }
          }
        }
      }

      // 4. App Configuration & WebView Settings
      val activeProject = state.project
      val activeConfig = state.buildConfig
      if (activeProject != null && activeConfig != null) {
        item {
          Html2ApkAppConfigCard(
            project = activeProject,
            config = activeConfig,
            workspaceFiles = state.workspaceFiles,
            validationErrors = state.configValidationErrors,
            onUpdateConfig = onUpdateConfig,
            onPickAppIcon = onPickAppIcon,
          )
        }
        item {
          Html2ApkWebViewSettingsCard(
            config = activeConfig,
            onUpdateConfig = onUpdateConfig,
          )
        }
      }

      // 5. Real Build Engine (APK & AAB Compilation)
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text("3. Build APK & App Bundle (AAB)", style = MaterialTheme.typography.titleMedium)
              IconButton(
                onClick = onTestBackendConnection,
                modifier = Modifier.size(36.dp).testTag("html2apk_refresh_backend_button"),
              ) {
                Icon(Icons.Filled.Refresh, contentDescription = "Test build backend connection")
              }
            }

            // Explicit Backend Connection Banner (never fakes APK/AAB builds)
            val isConnected = state.backendConnectionState == BackendConnectionState.CONNECTED
            val bannerBg =
              if (isConnected) EmeraldSuccessContainer else AmberWarningContainer
            val bannerFg =
              if (isConnected) EmeraldSuccess else AmberWarning
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = bannerBg,
              modifier = Modifier.fillMaxWidth().testTag("backend_status_banner"),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = if (isConnected) Icons.Filled.VerifiedUser else Icons.Filled.CloudOff,
                  contentDescription = null,
                  tint = bannerFg,
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = if (isConnected) "Build Backend Connected" else "Backend Not Connected",
                    style = MaterialTheme.typography.titleSmall,
                    color = bannerFg,
                  )
                  Text(
                    text = state.backendStatusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = bannerFg,
                  )
                }
                TextButton(onClick = { showBackendUrlDialog = true }) {
                  Text("Server URL")
                }
              }
            }

            Text("Build Signing Variant", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              RemoteBuildVariant.entries.forEach { variant ->
                FilterChip(
                  selected = state.selectedBuildVariant == variant,
                  onClick = { onSelectBuildVariant(variant) },
                  label = { Text(variant.label) },
                  modifier = Modifier.testTag("build_variant_${variant.id}"),
                )
              }
            }

            if (state.isSubmittingBuild) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text("Uploading workspace to build worker...", style = MaterialTheme.typography.bodySmall)
              }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = { onTriggerBuild(RemoteBuildTarget.APK, state.selectedBuildVariant) },
                enabled = !state.isSubmittingBuild,
                modifier = Modifier.weight(1f).height(48.dp).testTag("html2apk_build_apk_button"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(Icons.Filled.Android, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Build APK")
              }

              FilledTonalButton(
                onClick = { onTriggerBuild(RemoteBuildTarget.AAB, state.selectedBuildVariant) },
                enabled = !state.isSubmittingBuild,
                modifier = Modifier.weight(1f).height(48.dp).testTag("html2apk_build_aab_button"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(Icons.Filled.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Build AAB")
              }
            }

            OutlinedButton(
              onClick = { onTriggerBuild(RemoteBuildTarget.BOTH, state.selectedBuildVariant) },
              enabled = !state.isSubmittingBuild,
              modifier = Modifier.fillMaxWidth().testTag("html2apk_build_both_button"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Text("Build Both APK + AAB (${state.selectedBuildVariant.label})")
            }
          }
        }
      }

      if (remoteBuildJobs.isNotEmpty()) {
        item {
          SectionHeader(
            title = "APK / AAB Build Status & Downloads",
            subtitle = "${remoteBuildJobs.size} build job(s)",
          )
        }
        items(remoteBuildJobs, key = { it.id }) { job ->
          RemoteBuildJobCard(
            job = job,
            onDownloadArtifact = onDownloadArtifact,
            onSaveExportFile = { file ->
              pendingSaveFile = file
              saveArtifactLauncher.launch(file.name)
            },
            onDeleteJob = onDeleteRemoteJob,
            onMessage = onMessage,
          )
        }
      }
    }
  }

  if (showBackendUrlDialog) {
    BackendServerUrlDialog(
      currentUrl = customBackendUrl,
      onDismiss = { showBackendUrlDialog = false },
      onSave = { newUrl ->
        onSaveBackendUrl(newUrl)
        showBackendUrlDialog = false
      },
    )
  }
}

@Composable
fun BackendServerUrlDialog(
  currentUrl: String,
  onDismiss: () -> Unit,
  onSave: (String) -> Unit,
) {
  var urlInput by remember(currentUrl) { mutableStateOf(currentUrl) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Remote Build Worker URL") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = urlInput,
          onValueChange = { urlInput = it },
          label = { Text("Build Backend URL") },
          placeholder = { Text("https://build.yourdomain.com") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("backend_url_dialog_input"),
        )
        Text(
          text = "Authentication token (BUILD_BACKEND_TOKEN) is read securely from AI Studio Secrets via BuildConfig and never exposed in the UI.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(urlInput) },
        modifier = Modifier.testTag("save_backend_url_button"),
      ) {
        Text("Save & Test")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
