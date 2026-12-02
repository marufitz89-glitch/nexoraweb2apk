package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Http
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ProjectEntity
import com.example.data.model.ExportFormat
import com.example.data.model.ProjectSortOption
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProjectListCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.UrlDiagnosticCard
import com.example.ui.components.Web2ApkLogoBadge
import com.example.ui.viewmodel.HomeUiState
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
  state: HomeUiState,
  recentProjects: List<ProjectEntity>,
  totalProjectCount: Int,
  searchQuery: String,
  sortOption: ProjectSortOption,
  activeExportFormat: ExportFormat,
  onUrlChange: (String) -> Unit,
  onToggleOfflineSnapshot: (Boolean) -> Unit,
  onCheckUrlClick: () -> Unit,
  onBuildUrlClick: () -> Unit,
  onCreateProjectClick: () -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onSortOptionChange: (ProjectSortOption) -> Unit,
  onOpenProjectWorkspace: (ProjectEntity) -> Unit,
  onPreviewProject: (ProjectEntity) -> Unit,
  onInspectProject: (ProjectEntity) -> Unit,
  onRenameProject: (ProjectEntity, String) -> Unit,
  onDuplicateProject: (ProjectEntity) -> Unit,
  onDeleteProject: (ProjectEntity) -> Unit,
  onPrepareExportZip: (ProjectEntity, (File) -> Unit) -> Unit,
  onExportMessage: (String) -> Unit,
  onInspectLastProbe: () -> Unit,
  onOpenHtml2Apk: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val keyboardController = LocalSoftwareKeyboardController.current
  val context = LocalContext.current

  var renameTarget by remember { mutableStateOf<ProjectEntity?>(null) }
  var deleteTarget by remember { mutableStateOf<ProjectEntity?>(null) }
  var pendingZipFile by remember { mutableStateOf<File?>(null) }

  val saveZipLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.CreateDocument("application/zip"),
      onResult = { destUri ->
        val src = pendingZipFile
        if (destUri != null && src != null && src.exists()) {
          runCatching {
            context.contentResolver.openOutputStream(destUri)?.use { out ->
              src.inputStream().use { input -> input.copyTo(out) }
            }
          }.onSuccess {
            onExportMessage("Exported project ZIP: ${src.name}")
          }.onFailure { err ->
            onExportMessage("ZIP export failed: ${err.localizedMessage}")
          }
        }
        pendingZipFile = null
      },
    )

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier =
        Modifier
          .fillMaxSize()
          .widthIn(max = 760.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // 1. Web2APK Pro Logo, Title & Create Project Hero Card (Phase 1 Preserved)
      item {
        ElevatedCard(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp),
        ) {
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .background(
                  Brush.linearGradient(
                    colors =
                      listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.secondary,
                      )
                  )
                ),
          ) {
            Image(
              painter = painterResource(id = R.drawable.img_web2apk_banner),
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier =
                Modifier
                  .matchParentSize()
                  .alpha(0.18f),
            )
            Column(
              modifier = Modifier.padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Web2ApkLogoBadge(size = 48.dp)
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Web2APK Pro",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                  )
                  Text(
                    text = "Native Android WebView & Bundle Studio",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.88f),
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Button(
                  onClick = onCreateProjectClick,
                  modifier =
                    Modifier
                      .weight(1f)
                      .height(48.dp)
                      .testTag("create_project_button"),
                  shape = RoundedCornerShape(14.dp),
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = Color.White,
                      contentColor = MaterialTheme.colorScheme.primary,
                    ),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = "Create Project",
                    style = MaterialTheme.typography.labelLarge,
                  )
                }
                FilledTonalButton(
                  onClick = onOpenHtml2Apk,
                  modifier =
                    Modifier
                      .height(48.dp)
                      .testTag("home_open_html2apk_button"),
                  shape = RoundedCornerShape(14.dp),
                  colors =
                    ButtonDefaults.filledTonalButtonColors(
                      containerColor = Color.White.copy(alpha = 0.22f),
                      contentColor = Color.White,
                    ),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Android,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("HTML 2 APK")
                }
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = Color.White.copy(alpha = 0.18f),
                ) {
                  Text(
                    text = activeExportFormat.extension.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                  )
                }
              }
            }
          }
        }
      }

      // 2. Quick URL Builder Card (Phase 1 Preserved)
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Text(
              text = "Quick URL Workspace",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )

            OutlinedTextField(
              value = state.urlInput,
              onValueChange = onUrlChange,
              modifier =
                Modifier
                  .fillMaxWidth()
                  .testTag("website_url_input"),
              label = { Text("Website URL") },
              placeholder = { Text("https://example.com") },
              singleLine = true,
              leadingIcon = {
                Icon(
                  imageVector = Icons.Filled.Http,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
              },
              trailingIcon = {
                if (state.urlInput.isNotEmpty()) {
                  IconButton(onClick = { onUrlChange("") }) {
                    Icon(
                      imageVector = Icons.Filled.Clear,
                      contentDescription = "Clear URL",
                    )
                  }
                }
              },
              keyboardOptions =
                KeyboardOptions(
                  keyboardType = KeyboardType.Uri,
                  imeAction = ImeAction.Go,
                ),
              keyboardActions =
                KeyboardActions(
                  onGo = {
                    keyboardController?.hide()
                    onCheckUrlClick()
                  }
                ),
              shape = RoundedCornerShape(14.dp),
              colors =
                OutlinedTextFieldDefaults.colors(
                  focusedBorderColor = MaterialTheme.colorScheme.primary,
                  unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
            )

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              listOf(
                "https://developer.android.com",
                "https://en.m.wikipedia.org",
                "https://example.com",
              ).forEach { sampleUrl ->
                SuggestionChip(
                  onClick = { onUrlChange(sampleUrl) },
                  label = {
                    Text(
                      text = sampleUrl.removePrefix("https://"),
                      style = MaterialTheme.typography.labelSmall,
                    )
                  },
                )
              }
            }

            Surface(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .clickable { onToggleOfflineSnapshot(!state.offlineSnapshotEnabled) },
              color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector =
                    if (state.offlineSnapshotEnabled) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                  contentDescription = null,
                  tint =
                    if (state.offlineSnapshotEnabled) {
                      MaterialTheme.colorScheme.primary
                    } else {
                      MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Offline Snapshot",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text =
                      if (state.offlineSnapshotEnabled) {
                        "Downloads HTML locally for offline WebView fallback"
                      } else {
                        "Online-only live WebView URL target"
                      },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Switch(
                  checked = state.offlineSnapshotEnabled,
                  onCheckedChange = onToggleOfflineSnapshot,
                  modifier = Modifier.testTag("offline_snapshot_toggle"),
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = {
                  keyboardController?.hide()
                  onCheckUrlClick()
                },
                enabled = !state.isCheckingUrl && !state.isBuildingUrl,
                modifier =
                  Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("check_url_button"),
                shape = RoundedCornerShape(14.dp),
              ) {
                if (state.isCheckingUrl) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                  )
                } else {
                  Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text("Check URL")
              }

              FilledTonalButton(
                onClick = {
                  keyboardController?.hide()
                  onBuildUrlClick()
                },
                enabled = !state.isCheckingUrl && !state.isBuildingUrl,
                modifier =
                  Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("build_url_button"),
                shape = RoundedCornerShape(14.dp),
                colors =
                  ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                  ),
              ) {
                if (state.isBuildingUrl) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                  )
                } else {
                  Icon(
                    imageVector = Icons.Filled.Build,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text("Build URL")
              }
            }
          }
        }
      }

      // Live Check URL Diagnostic Card
      item {
        AnimatedVisibility(visible = state.probeResult != null) {
          state.probeResult?.let { probe ->
            UrlDiagnosticCard(
              result = probe,
              onInspectDeep = onInspectLastProbe,
            )
          }
        }
      }

      // 3. Project Manager: Recent Projects + Search & Sort Controls
      item {
        SectionHeader(
          title = "Project Manager",
          subtitle = "$totalProjectCount saved project(s) • Tap to open files",
        )
      }

      if (totalProjectCount > 0) {
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = onSearchQueryChange,
              modifier =
                Modifier
                  .fillMaxWidth()
                  .testTag("project_search_input"),
              placeholder = { Text("Search projects by name, URL, or package...") },
              singleLine = true,
              leadingIcon = {
                Icon(Icons.Filled.Search, contentDescription = null)
              },
              trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                  IconButton(onClick = { onSearchQueryChange("") }) {
                    Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                  }
                }
              },
              shape = RoundedCornerShape(14.dp),
            )

            LazyRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              item {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.Sort,
                  contentDescription = "Sort projects",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp),
                )
              }
              items(ProjectSortOption.entries) { option ->
                FilterChip(
                  selected = sortOption == option,
                  onClick = { onSortOptionChange(option) },
                  label = { Text(option.label, style = MaterialTheme.typography.labelMedium) },
                  modifier = Modifier.testTag("sort_${option.name.lowercase()}"),
                )
              }
            }
          }
        }
      }

      if (totalProjectCount == 0) {
        item {
          EmptyStateCard(
            icon = Icons.Filled.FolderOpen,
            title = "No Web2APK projects yet",
            description = "Enter any URL above to check & package it, or tap Create Project for custom templates and file imports.",
            actionLabel = "Create First Project",
            onAction = onCreateProjectClick,
          )
        }
      } else if (recentProjects.isEmpty()) {
        item {
          EmptyStateCard(
            icon = Icons.Filled.Search,
            title = "No matching projects",
            description = "No projects match \"$searchQuery\". Try clearing your search filter.",
            actionLabel = "Clear Search",
            onAction = { onSearchQueryChange("") },
          )
        }
      } else {
        items(recentProjects, key = { it.id }) { project ->
          ProjectListCard(
            project = project,
            onOpenWorkspace = { onOpenProjectWorkspace(project) },
            onPreviewClick = { onPreviewProject(project) },
            onInspectClick = { onInspectProject(project) },
            onRenameClick = { renameTarget = project },
            onDuplicateClick = { onDuplicateProject(project) },
            onExportZipClick = {
              onPrepareExportZip(project) { zipFile ->
                pendingZipFile = zipFile
                saveZipLauncher.launch(zipFile.name)
              }
            },
            onDeleteClick = { deleteTarget = project },
          )
        }
      }
    }
  }

  renameTarget?.let { target ->
    RenameProjectDialog(
      currentName = target.name,
      onDismiss = { renameTarget = null },
      onConfirm = { newName ->
        onRenameProject(target, newName)
        renameTarget = null
      },
    )
  }

  deleteTarget?.let { target ->
    DeleteProjectConfirmDialog(
      projectName = target.name,
      onDismiss = { deleteTarget = null },
      onConfirm = {
        onDeleteProject(target)
        deleteTarget = null
      },
    )
  }
}

@Composable
fun RenameProjectDialog(
  currentName: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var nameInput by remember(currentName) { mutableStateOf(currentName) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Rename Project") },
    text = {
      OutlinedTextField(
        value = nameInput,
        onValueChange = { nameInput = it },
        label = { Text("Project Name") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("rename_project_input"),
      )
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(nameInput) },
        enabled = nameInput.trim().isNotEmpty(),
        modifier = Modifier.testTag("confirm_rename_project_button"),
      ) {
        Text("Rename")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
fun DeleteProjectConfirmDialog(
  projectName: String,
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Delete Project?") },
    text = {
      Text(
        "Delete \"$projectName\" and all of its app-private source files (index.html, style.css, app.js, and assets)? This cannot be undone."
      )
    },
    confirmButton = {
      Button(
        onClick = onConfirm,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
        modifier = Modifier.testTag("confirm_delete_project_button"),
      ) {
        Text("Delete")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
