package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Css
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Html
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Javascript
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.data.local.ProjectEntity
import com.example.data.model.FileCategory
import com.example.data.model.ProjectFileItem
import com.example.ui.components.ProjectIconAvatar
import com.example.ui.components.StatusPill
import com.example.ui.components.formatByteSize
import com.example.ui.components.formatDateShort
import com.example.ui.components.formatTimestamp
import com.example.ui.viewmodel.ProjectWorkspaceUiState
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProjectWorkspaceScreen(
  projectId: String,
  state: ProjectWorkspaceUiState,
  onLoadWorkspace: (String) -> Unit,
  onBackClick: () -> Unit,
  onFilterCategory: (FileCategory?) -> Unit,
  onCreateFile: (FileCategory, String) -> Unit,
  onRenameFile: (ProjectFileItem, String) -> Unit,
  onDeleteFile: (ProjectFileItem) -> Unit,
  onOpenTextFile: (ProjectFileItem) -> Unit,
  onOpenCodeEditor: () -> Unit,
  onImportFiles: (List<Uri>, FileCategory?) -> Unit,
  onImportZip: (Uri) -> Unit,
  onPrepareExportZip: (ProjectEntity, (File) -> Unit) -> Unit,
  onRenameProject: (ProjectEntity, String) -> Unit,
  onDuplicateProject: (ProjectEntity) -> Unit,
  onDeleteProject: (ProjectEntity) -> Unit,
  onPreviewProject: (ProjectEntity) -> Unit,
  onOpenHtml2Apk: (ProjectEntity) -> Unit = {},
  onDismissError: () -> Unit,
  onMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current

  LaunchedEffect(projectId) {
    onLoadWorkspace(projectId)
  }

  var showProjectMenu by remember { mutableStateOf(false) }
  var showRenameProjectDialog by remember { mutableStateOf(false) }
  var showDeleteProjectDialog by remember { mutableStateOf(false) }
  var createCategoryTarget by remember { mutableStateOf<FileCategory?>(null) }
  var renameFileTarget by remember { mutableStateOf<ProjectFileItem?>(null) }
  var deleteFileTarget by remember { mutableStateOf<ProjectFileItem?>(null) }
  var previewImageFile by remember { mutableStateOf<ProjectFileItem?>(null) }
  var previewPdfFile by remember { mutableStateOf<ProjectFileItem?>(null) }
  var previewMediaFile by remember { mutableStateOf<ProjectFileItem?>(null) }
  var pendingImportCategory by remember { mutableStateOf<FileCategory?>(null) }
  var pendingZipFile by remember { mutableStateOf<File?>(null) }

  val importMultiFilesLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenMultipleDocuments(),
      onResult = { uris ->
        if (uris.isNotEmpty()) {
          onImportFiles(uris, pendingImportCategory)
        }
        pendingImportCategory = null
      },
    )

  val importZipLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocument(),
      onResult = { uri ->
        if (uri != null) onImportZip(uri)
      },
    )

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
            onMessage("Exported project ZIP: ${src.name}")
          }.onFailure { err ->
            onMessage("Export failed: ${err.localizedMessage}")
          }
        }
        pendingZipFile = null
      },
    )

  val project = state.project

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text(
              text = project?.name ?: "Project Workspace",
              style = MaterialTheme.typography.titleLarge,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (project != null) {
              Text(
                text = project.packageName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        },
        navigationIcon = {
          IconButton(
            onClick = onBackClick,
            modifier = Modifier.testTag("workspace_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          if (project != null) {
            IconButton(
              onClick = { onPreviewProject(project) },
              modifier = Modifier.testTag("workspace_preview_button"),
            ) {
              Icon(Icons.Filled.PlayArrow, contentDescription = "Run in WebView")
            }
            Box {
              IconButton(
                onClick = { showProjectMenu = true },
                modifier = Modifier.testTag("workspace_more_menu"),
              ) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Project actions")
              }
              DropdownMenu(
                expanded = showProjectMenu,
                onDismissRequest = { showProjectMenu = false },
              ) {
                DropdownMenuItem(
                  text = { Text("Rename Project") },
                  leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                  onClick = {
                    showProjectMenu = false
                    showRenameProjectDialog = true
                  },
                )
                DropdownMenuItem(
                  text = { Text("Duplicate Project") },
                  leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                  onClick = {
                    showProjectMenu = false
                    onDuplicateProject(project)
                  },
                )
                DropdownMenuItem(
                  text = { Text("Export Project as ZIP") },
                  leadingIcon = { Icon(Icons.Filled.FolderZip, contentDescription = null) },
                  onClick = {
                    showProjectMenu = false
                    onPrepareExportZip(project) { zip ->
                      pendingZipFile = zip
                      saveZipLauncher.launch(zip.name)
                    }
                  },
                )
                DropdownMenuItem(
                  text = { Text("Delete Project", color = MaterialTheme.colorScheme.error) },
                  leadingIcon = {
                    Icon(
                      Icons.Filled.DeleteOutline,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.error,
                    )
                  },
                  onClick = {
                    showProjectMenu = false
                    showDeleteProjectDialog = true
                  },
                )
              }
            }
          }
        },
      )
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      if (state.isLoading && project == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            CircularProgressIndicator()
            Text("Loading project files...", style = MaterialTheme.typography.bodyMedium)
          }
        }
      } else if (project == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Text(
            text = state.errorMessage ?: "Project not found.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.error,
          )
        }
      } else {
        Column(
          modifier =
            Modifier
              .fillMaxSize()
              .widthIn(max = 780.dp),
        ) {
          if (state.isBusy) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
          }

          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            // Error state banner if any operation failed
            if (!state.errorMessage.isNullOrBlank()) {
              item {
                Card(
                  shape = MaterialTheme.shapes.medium,
                  colors =
                    CardDefaults.cardColors(
                      containerColor = MaterialTheme.colorScheme.errorContainer,
                    ),
                ) {
                  Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.ErrorOutline,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.error,
                    )
                    Text(
                      text = state.errorMessage,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onErrorContainer,
                      modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onDismissError) {
                      Text("Dismiss")
                    }
                  }
                }
              }
            }

            // Project Summary & Timestamps Card
            item {
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              ) {
                Column(
                  modifier = Modifier.padding(16.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    ProjectIconAvatar(
                      presetId = project.iconPresetId,
                      customIconPath = project.customIconPath,
                      contentDescription = "${project.name} icon",
                      size = 50.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                      Text(project.name, style = MaterialTheme.typography.titleMedium)
                      Text(
                        text = "Created ${formatDateShort(project.createdAt)} • Modified ${formatTimestamp(project.updatedAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      Text(
                        text = "${state.files.size} file(s) • ${formatByteSize(state.files.sumOf { it.sizeBytes })}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                      )
                    }
                  }

                  // Code Editor / SAF Import / ZIP Import / Export ZIP Toolbar
                  FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Button(
                      onClick = onOpenCodeEditor,
                      modifier = Modifier.testTag("workspace_open_code_editor_button"),
                      shape = RoundedCornerShape(12.dp),
                    ) {
                      Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Code Editor")
                    }

                    FilledTonalButton(
                      onClick = { onOpenHtml2Apk(project) },
                      modifier = Modifier.testTag("workspace_open_html2apk_button"),
                      shape = RoundedCornerShape(12.dp),
                    ) {
                      Icon(Icons.Filled.Android, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("HTML 2 APK")
                    }

                    FilledTonalButton(
                      onClick = {
                        pendingImportCategory = null
                        importMultiFilesLauncher.launch(
                          arrayOf("text/*", "image/*", "video/*", "audio/*", "application/pdf", "*/*")
                        )
                      },
                      modifier = Modifier.testTag("workspace_import_files_button"),
                      shape = RoundedCornerShape(12.dp),
                    ) {
                      Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Import Files")
                    }

                    OutlinedButton(
                      onClick = {
                        importZipLauncher.launch(
                          arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")
                        )
                      },
                      modifier = Modifier.testTag("workspace_import_zip_button"),
                      shape = RoundedCornerShape(12.dp),
                    ) {
                      Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Import ZIP")
                    }

                    OutlinedButton(
                      onClick = {
                        onPrepareExportZip(project) { zip ->
                          pendingZipFile = zip
                          saveZipLauncher.launch(zip.name)
                        }
                      },
                      modifier = Modifier.testTag("workspace_export_zip_button"),
                      shape = RoundedCornerShape(12.dp),
                    ) {
                      Icon(Icons.Filled.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Export ZIP")
                    }
                  }
                }
              }
            }

            // Category Filter Bar
            item {
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                  FilterChip(
                    selected = state.selectedCategoryFilter == null,
                    onClick = { onFilterCategory(null) },
                    label = { Text("All (${state.files.size})") },
                  )
                }
                items(FileCategory.entries) { category ->
                  val count = state.files.count { it.category == category }
                  FilterChip(
                    selected = state.selectedCategoryFilter == category,
                    onClick = {
                      onFilterCategory(
                        if (state.selectedCategoryFilter == category) null else category
                      )
                    },
                    label = { Text("${category.label} ($count)") },
                    modifier = Modifier.testTag("filter_category_${category.name.lowercase()}"),
                  )
                }
              }
            }

            // Category Sections (HTML, CSS, JS, Image, Media, PDF) with (+) button beside each category
            val visibleCategories =
              state.selectedCategoryFilter?.let { listOf(it) } ?: FileCategory.entries

            items(visibleCategories, key = { it.name }) { category ->
              val categoryFiles = state.files.filter { it.category == category }
              FileCategorySectionCard(
                category = category,
                files = categoryFiles,
                onAddClick = {
                  if (category.isTextEditable) {
                    createCategoryTarget = category
                  } else {
                    pendingImportCategory = category
                    val mimes =
                      when (category) {
                        FileCategory.IMAGE -> arrayOf("image/*")
                        FileCategory.MEDIA -> arrayOf("video/*", "audio/*")
                        FileCategory.PDF -> arrayOf("application/pdf")
                        else -> arrayOf("*/*")
                      }
                    importMultiFilesLauncher.launch(mimes)
                  }
                },
                onOpenFile = { item ->
                  when (item.category) {
                    FileCategory.HTML, FileCategory.CSS, FileCategory.JS -> onOpenTextFile(item)
                    FileCategory.IMAGE -> previewImageFile = item
                    FileCategory.PDF -> previewPdfFile = item
                    FileCategory.MEDIA -> previewMediaFile = item
                  }
                },
                onRenameFile = { item -> renameFileTarget = item },
                onDeleteFile = { item -> deleteFileTarget = item },
              )
            }
          }
        }
      }
    }
  }

  // Create New File Dialog (for HTML, CSS, JS)
  createCategoryTarget?.let { category ->
    CreateNewFileDialog(
      category = category,
      onDismiss = { createCategoryTarget = null },
      onConfirm = { fileName ->
        onCreateFile(category, fileName)
        createCategoryTarget = null
      },
      onImportInstead = {
        createCategoryTarget = null
        pendingImportCategory = category
        importMultiFilesLauncher.launch(arrayOf("text/*", "*/*"))
      },
    )
  }

  // Rename File Dialog
  renameFileTarget?.let { item ->
    RenameFileDialog(
      currentName = item.name,
      onDismiss = { renameFileTarget = null },
      onConfirm = { newName ->
        onRenameFile(item, newName)
        renameFileTarget = null
      },
    )
  }

  // Delete File Confirmation Dialog
  deleteFileTarget?.let { item ->
    AlertDialog(
      onDismissRequest = { deleteFileTarget = null },
      title = { Text("Delete File?") },
      text = { Text("Delete \"${item.relativePath}\" from this project? This cannot be undone.") },
      confirmButton = {
        Button(
          onClick = {
            onDeleteFile(item)
            deleteFileTarget = null
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
          modifier = Modifier.testTag("confirm_delete_file_button"),
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { deleteFileTarget = null }) { Text("Cancel") }
      },
    )
  }

  // Image File Preview Dialog
  previewImageFile?.let { item ->
    AlertDialog(
      onDismissRequest = { previewImageFile = null },
      title = { Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          AsyncImage(
            model = File(item.absolutePath),
            contentDescription = item.name,
            contentScale = ContentScale.Fit,
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
                .clip(RoundedCornerShape(12.dp)),
          )
          Text(
            text = "${item.mimeTypeLabel} • ${formatByteSize(item.sizeBytes)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      confirmButton = {
        TextButton(onClick = { previewImageFile = null }) { Text("Close") }
      },
    )
  }

  // In-App PDF Renderer Preview Dialog
  previewPdfFile?.let { item ->
    PdfViewerDialog(
      fileItem = item,
      onDismiss = { previewPdfFile = null },
      onOpenExternal = {
        runCatching {
          val uri =
            FileProvider.getUriForFile(
              context,
              "${context.packageName}.fileprovider",
              File(item.absolutePath),
            )
          val intent =
            Intent(Intent.ACTION_VIEW).apply {
              setDataAndType(uri, "application/pdf")
              addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
          context.startActivity(Intent.createChooser(intent, "Open PDF"))
        }.onFailure {
          onMessage("No external PDF app available; previewing built-in renderer.")
        }
      },
    )
  }

  // Media File Opener / Info Dialog
  previewMediaFile?.let { item ->
    AlertDialog(
      onDismissRequest = { previewMediaFile = null },
      title = { Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Path: ${item.relativePath}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = "Type: ${item.mimeTypeLabel} • Size: ${formatByteSize(item.sizeBytes)}",
            style = MaterialTheme.typography.bodySmall,
          )
          Text(
            text = "Reference this file in HTML via <video src=\"${item.relativePath}\" controls></video> or <audio src=\"${item.relativePath}\" controls></audio>.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            runCatching {
              val uri =
                FileProvider.getUriForFile(
                  context,
                  "${context.packageName}.fileprovider",
                  File(item.absolutePath),
                )
              val intent =
                Intent(Intent.ACTION_VIEW).apply {
                  setDataAndType(uri, "*/*")
                  addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
              context.startActivity(Intent.createChooser(intent, "Open Media"))
            }.onFailure {
              onMessage("No external media player found on device.")
            }
          }
        ) {
          Text("Open Player")
        }
      },
      dismissButton = {
        TextButton(onClick = { previewMediaFile = null }) { Text("Close") }
      },
    )
  }

  if (showRenameProjectDialog && project != null) {
    RenameProjectDialog(
      currentName = project.name,
      onDismiss = { showRenameProjectDialog = false },
      onConfirm = { newName ->
        onRenameProject(project, newName)
        showRenameProjectDialog = false
      },
    )
  }

  if (showDeleteProjectDialog && project != null) {
    DeleteProjectConfirmDialog(
      projectName = project.name,
      onDismiss = { showDeleteProjectDialog = false },
      onConfirm = {
        showDeleteProjectDialog = false
        onDeleteProject(project)
      },
    )
  }
}

@Composable
private fun FileCategorySectionCard(
  category: FileCategory,
  files: List<ProjectFileItem>,
  onAddClick: () -> Unit,
  onOpenFile: (ProjectFileItem) -> Unit,
  onRenameFile: (ProjectFileItem) -> Unit,
  onDeleteFile: (ProjectFileItem) -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = iconForCategory(category),
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
          }
          Column {
            Text(
              text = "${category.label} Files",
              style = MaterialTheme.typography.titleSmall,
            )
            Text(
              text =
                if (category.targetSubdir.isBlank()) "Workspace root • ${files.size} item(s)"
                else "${category.targetSubdir}/ • ${files.size} item(s)",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        // (+) Add Button beside file category
        FilledTonalIconButton(
          onClick = onAddClick,
          modifier =
            Modifier
              .size(44.dp)
              .testTag("add_file_${category.name.lowercase()}"),
        ) {
          Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = "Add ${category.label} file",
          )
        }
      }

      if (files.isEmpty()) {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
          Text(
            text = "No ${category.label} files yet — tap + to ${if (category.isTextEditable) "create" else "import"}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(14.dp),
          )
        }
      } else {
        files.forEachIndexed { idx, fileItem ->
          if (idx > 0) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
          }
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { onOpenFile(fileItem) }
                .padding(vertical = 8.dp, horizontal = 4.dp)
                .testTag("file_row_${fileItem.name}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            StatusPill(
              text = category.badge,
              containerColor = MaterialTheme.colorScheme.secondaryContainer,
              contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = fileItem.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${fileItem.mimeTypeLabel} • ${formatByteSize(fileItem.sizeBytes)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(
              onClick = { onRenameFile(fileItem) },
              modifier = Modifier.size(40.dp).testTag("rename_file_${fileItem.name}"),
            ) {
              Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = "Rename ${fileItem.name}",
                modifier = Modifier.size(18.dp),
              )
            }
            IconButton(
              onClick = { onDeleteFile(fileItem) },
              modifier = Modifier.size(40.dp).testTag("delete_file_${fileItem.name}"),
            ) {
              Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription = "Delete ${fileItem.name}",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CreateNewFileDialog(
  category: FileCategory,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
  onImportInstead: () -> Unit,
) {
  var fileName by remember(category) { mutableStateOf("new_file.${category.defaultExtension}") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("New ${category.label} File") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = fileName,
          onValueChange = { fileName = it },
          label = { Text("File Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("new_file_name_input"),
        )
        TextButton(onClick = onImportInstead) {
          Text("Or import existing ${category.label} file via SAF")
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(fileName) },
        enabled = fileName.trim().isNotEmpty(),
        modifier = Modifier.testTag("confirm_create_file_button"),
      ) {
        Text("Create")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
private fun RenameFileDialog(
  currentName: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var name by remember(currentName) { mutableStateOf(currentName) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Rename File") },
    text = {
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("New File Name") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("rename_file_input"),
      )
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(name) },
        enabled = name.trim().isNotEmpty(),
        modifier = Modifier.testTag("confirm_rename_file_button"),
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
private fun PdfViewerDialog(
  fileItem: ProjectFileItem,
  onDismiss: () -> Unit,
  onOpenExternal: () -> Unit,
) {
  var pageIndex by remember { mutableIntStateOf(0) }
  var pageCount by remember { mutableIntStateOf(0) }
  var renderedBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var renderError by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(fileItem.absolutePath, pageIndex) {
    runCatching {
      val file = File(fileItem.absolutePath)
      val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
      pfd.use { descriptor ->
        PdfRenderer(descriptor).use { renderer ->
          pageCount = renderer.pageCount
          if (renderer.pageCount > 0) {
            val safeIdx = pageIndex.coerceIn(0, renderer.pageCount - 1)
            renderer.openPage(safeIdx).use { page ->
              val bmp =
                Bitmap.createBitmap(
                  (page.width * 2).coerceAtLeast(1),
                  (page.height * 2).coerceAtLeast(1),
                  Bitmap.Config.ARGB_8888,
                )
              bmp.eraseColor(android.graphics.Color.WHITE)
              page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
              bmp
            }
          } else {
            null
          }
        }
      }
    }.onSuccess { bmp ->
      renderedBitmap = bmp
      renderError = if (bmp == null) "PDF has 0 pages." else null
    }.onFailure { err ->
      renderError = err.localizedMessage ?: "Unable to render PDF."
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(fileItem.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val bmp = renderedBitmap
        if (renderError != null) {
          Text(renderError.orEmpty(), color = MaterialTheme.colorScheme.error)
        } else if (bmp != null) {
          Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = "PDF Page ${pageIndex + 1}",
            contentScale = ContentScale.Fit,
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White),
          )
        } else {
          Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        }

        if (pageCount > 1) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            TextButton(
              onClick = { if (pageIndex > 0) pageIndex-- },
              enabled = pageIndex > 0,
            ) {
              Text("Prev")
            }
            Text("Page ${pageIndex + 1} / $pageCount", style = MaterialTheme.typography.labelMedium)
            TextButton(
              onClick = { if (pageIndex < pageCount - 1) pageIndex++ },
              enabled = pageIndex < pageCount - 1,
            ) {
              Text("Next")
            }
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = onOpenExternal) { Text("Open External") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    },
  )
}

private fun iconForCategory(category: FileCategory): ImageVector =
  when (category) {
    FileCategory.HTML -> Icons.Filled.Html
    FileCategory.CSS -> Icons.Filled.Css
    FileCategory.JS -> Icons.Filled.Javascript
    FileCategory.IMAGE -> Icons.Filled.Image
    FileCategory.MEDIA -> Icons.Filled.Movie
    FileCategory.PDF -> Icons.Filled.PictureAsPdf
  }
