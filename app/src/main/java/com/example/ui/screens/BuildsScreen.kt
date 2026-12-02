package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.local.BuildArtifactEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.RemoteBuildJobEntity
import com.example.data.model.BaseTemplate
import com.example.data.model.ExportFormat
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.RemoteBuildJobCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.formatByteSize
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuildsScreen(
  artifacts: List<BuildArtifactEntity>,
  projects: List<ProjectEntity>,
  remoteBuildJobs: List<RemoteBuildJobEntity> = emptyList(),
  onLaunchPreview: (String) -> Unit,
  onRebuildProject: (ProjectEntity) -> Unit,
  onDeleteArtifact: (BuildArtifactEntity) -> Unit,
  onGoToCreateProject: () -> Unit,
  onOpenHtml2Apk: () -> Unit = {},
  onDownloadRemoteArtifact: (RemoteBuildJobEntity, String) -> Unit = { _, _ -> },
  onDeleteRemoteJob: (RemoteBuildJobEntity) -> Unit = {},
  onExportMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var pendingExportArtifact by remember { mutableStateOf<BuildArtifactEntity?>(null) }
  var pendingSaveRemoteFile by remember { mutableStateOf<File?>(null) }

  val saveDocumentLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.CreateDocument("*/*"),
      onResult = { destUri ->
        val artifact = pendingExportArtifact
        val remoteFile = pendingSaveRemoteFile
        val src = remoteFile ?: artifact?.artifactPath?.let(::File)
        if (destUri != null && src != null && src.exists()) {
          runCatching {
            context.contentResolver.openOutputStream(destUri)?.use { out ->
              src.inputStream().use { input -> input.copyTo(out) }
            }
          }.onSuccess {
            onExportMessage("Exported ${src.name} successfully.")
          }.onFailure { err ->
            onExportMessage("Export failed: ${err.localizedMessage}")
          }
        }
        pendingExportArtifact = null
        pendingSaveRemoteFile = null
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
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        SectionHeader(
          title = "APK / AAB Builds",
          subtitle = "${remoteBuildJobs.size} remote build(s)",
        )
      }

      if (remoteBuildJobs.isEmpty()) {
        item {
          EmptyStateCard(
            icon = Icons.Filled.Build,
            title = "No APK / AAB builds yet",
            description = "Open HTML 2 APK Studio to configure package settings and compile APK or AAB builds.",
            actionLabel = "Open HTML 2 APK",
            onAction = onOpenHtml2Apk,
          )
        }
      } else {
        items(remoteBuildJobs, key = { "remote_${it.id}" }) { job ->
          RemoteBuildJobCard(
            job = job,
            onDownloadArtifact = onDownloadRemoteArtifact,
            onSaveExportFile = { file ->
              pendingSaveRemoteFile = file
              saveDocumentLauncher.launch(file.name)
            },
            onDeleteJob = onDeleteRemoteJob,
            onMessage = onExportMessage,
          )
        }
      }

      item {
        SectionHeader(
          title = "Generated Bundles",
          subtitle = "${artifacts.size} exportable artifact(s) on device",
        )
      }

      if (artifacts.isEmpty()) {
        item {
          EmptyStateCard(
            icon = Icons.Filled.Build,
            title = "No project bundles generated yet",
            description = "Use Build URL on Home or Create Project to generate an Android Source Bundle (.zip), Offline HTML, or JSON manifest.",
            actionLabel = "Create Project",
            onAction = onGoToCreateProject,
          )
        }
      } else {
        items(artifacts, key = { it.id }) { artifact ->
          val format = ExportFormat.fromId(artifact.exportFormatId)
          val template = BaseTemplate.fromId(artifact.templateId)
          val matchingProject = projects.find { it.id == artifact.projectId }

          Card(
            modifier =
              Modifier
                .fillMaxWidth()
                .testTag("build_card_${artifact.id}"),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = artifact.projectName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = artifact.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
                IconButton(
                  onClick = { onDeleteArtifact(artifact) },
                  modifier = Modifier.size(40.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Delete build artifact",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }

              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                StatusPill(
                  text = "${format.extension.uppercase()} • ${formatByteSize(artifact.artifactSizeBytes)}",
                  containerColor = MaterialTheme.colorScheme.primaryContainer,
                  contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                StatusPill(
                  text = template.title,
                  containerColor = MaterialTheme.colorScheme.secondaryContainer,
                  contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                StatusPill(
                  text = "Key: ${artifact.signingAlias}",
                  containerColor = EmeraldSuccessContainer,
                  contentColor = EmeraldSuccess,
                  icon = Icons.Filled.VerifiedUser,
                )
                if (artifact.offlineSnapshotIncluded) {
                  StatusPill(
                    text = "Offline Ready",
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    icon = Icons.Filled.CloudOff,
                  )
                }
              }

              Text(
                text = "SHA-256: ${artifact.sha256.take(20)}… • ${formatTimestamp(artifact.createdAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Button(
                  onClick = { onLaunchPreview(artifact.projectId) },
                  modifier =
                    Modifier
                      .weight(1f)
                      .height(44.dp)
                      .testTag("launch_preview_${artifact.id}"),
                  shape = RoundedCornerShape(12.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Live Preview")
                }

                OutlinedButton(
                  onClick = {
                    val file = File(artifact.artifactPath)
                    if (file.exists()) {
                      pendingExportArtifact = artifact
                      saveDocumentLauncher.launch(file.name)
                    } else {
                      onExportMessage("Artifact file missing on disk. Tap Rebuild.")
                    }
                  },
                  modifier = Modifier.height(44.dp).testTag("export_artifact_${artifact.id}"),
                  shape = RoundedCornerShape(12.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Download,
                    contentDescription = "Save bundle",
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Save")
                }

                IconButton(
                  onClick = {
                    val file = File(artifact.artifactPath)
                    if (file.exists()) {
                      val uri =
                        FileProvider.getUriForFile(
                          context,
                          "${context.packageName}.fileprovider",
                          file,
                        )
                      val shareIntent =
                        Intent(Intent.ACTION_SEND).apply {
                          type = format.mimeType
                          putExtra(Intent.EXTRA_STREAM, uri)
                          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                      context.startActivity(Intent.createChooser(shareIntent, "Share ${file.name}"))
                    } else {
                      onExportMessage("Artifact file missing.")
                    }
                  },
                  modifier = Modifier.size(44.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = "Share bundle",
                    tint = MaterialTheme.colorScheme.primary,
                  )
                }
              }

              if (matchingProject != null) {
                OutlinedButton(
                  onClick = { onRebuildProject(matchingProject) },
                  modifier = Modifier.fillMaxWidth(),
                  shape = RoundedCornerShape(12.dp),
                ) {
                  Text("Regenerate Bundle with Current Settings")
                }
              }
            }
          }
        }
      }
    }
  }
}
