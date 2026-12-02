package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.ProjectEntity
import com.example.data.model.AppIconPreset
import com.example.data.model.BaseTemplate
import com.example.data.model.UrlProbeResult
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CrimsonErrorContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun Web2ApkLogoBadge(
  modifier: Modifier = Modifier,
  size: Dp = 44.dp,
) {
  Box(
    modifier =
      modifier
        .size(size)
        .clip(RoundedCornerShape(14.dp))
        .background(
          Brush.linearGradient(
            colors =
              listOf(
                MaterialTheme.colorScheme.primary,
                MaterialTheme.colorScheme.secondary,
              )
          )
        ),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = Icons.Filled.PhoneAndroid,
      contentDescription = "Web2APK Pro logo",
      tint = Color.White,
      modifier = Modifier.size(size * 0.56f),
    )
    Box(
      modifier =
        Modifier
          .align(Alignment.BottomEnd)
          .padding(4.dp)
          .size(size * 0.34f)
          .clip(CircleShape)
          .background(Color.White),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Filled.Language,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(size * 0.24f),
      )
    }
  }
}

fun iconForPreset(preset: AppIconPreset): ImageVector =
  when (preset) {
    AppIconPreset.COBALT_GLOBE -> Icons.Filled.Language
    AppIconPreset.CYAN_ROCKET -> Icons.Filled.RocketLaunch
    AppIconPreset.INDIGO_CODE -> Icons.Filled.Code
    AppIconPreset.EMERALD_STORE -> Icons.Filled.ShoppingBag
    AppIconPreset.AMBER_MEDIA -> Icons.Filled.Collections
    AppIconPreset.SLATE_PORTAL -> Icons.Filled.Terminal
  }

@Composable
fun ProjectIconAvatar(
  presetId: String,
  customIconPath: String?,
  contentDescription: String,
  modifier: Modifier = Modifier,
  size: Dp = 46.dp,
) {
  val preset = AppIconPreset.fromId(presetId)
  val customFile = customIconPath?.let(::File)?.takeIf { it.exists() }
  if (customFile != null) {
    AsyncImage(
      model = customFile,
      contentDescription = contentDescription,
      contentScale = ContentScale.Crop,
      modifier =
        modifier
          .size(size)
          .clip(RoundedCornerShape(14.dp))
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
    )
  } else {
    val baseColor = Color(preset.accentColorHex)
    Box(
      modifier =
        modifier
          .size(size)
          .clip(RoundedCornerShape(14.dp))
          .background(
            Brush.linearGradient(
              colors = listOf(baseColor, baseColor.copy(alpha = 0.78f))
            )
          ),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = iconForPreset(preset),
        contentDescription = contentDescription,
        tint = Color.White,
        modifier = Modifier.size(size * 0.52f),
      )
    }
  }
}

@Composable
fun StatusPill(
  text: String,
  containerColor: Color,
  contentColor: Color,
  icon: ImageVector? = null,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(999.dp),
    color = containerColor,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = contentColor,
          modifier = Modifier.size(13.dp),
        )
      }
      Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = contentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun SectionHeader(
  title: String,
  subtitle: String? = null,
  trailing: (@Composable () -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    trailing?.invoke()
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UrlDiagnosticCard(
  result: UrlProbeResult,
  onInspectDeep: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val statusBg =
    when {
      result.isSuccess -> EmeraldSuccessContainer
      result.statusCode in 300..399 -> AmberWarningContainer
      else -> CrimsonErrorContainer
    }
  val statusFg =
    when {
      result.isSuccess -> EmeraldSuccess
      result.statusCode in 300..399 -> AmberWarning
      else -> CrimsonError
    }

  Card(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surface,
      ),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector =
              if (result.isSuccess) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
            contentDescription = "Probe status",
            tint = statusFg,
            modifier = Modifier.size(20.dp),
          )
          Text(
            text = result.pageTitle.ifBlank { result.finalUrl },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        StatusPill(
          text = if (result.statusCode > 0) "${result.statusCode} • ${result.latencyMs}ms" else "Offline",
          containerColor = statusBg,
          contentColor = statusFg,
        )
      }

      Text(
        text = result.finalUrl,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      if (!result.errorMessage.isNullOrBlank()) {
        Text(
          text = result.errorMessage,
          style = MaterialTheme.typography.bodySmall,
          color = CrimsonError,
        )
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        StatusPill(
          text = if (result.isHttps) "HTTPS TLS" else "Cleartext HTTP",
          containerColor = if (result.isHttps) EmeraldSuccessContainer else AmberWarningContainer,
          contentColor = if (result.isHttps) EmeraldSuccess else AmberWarning,
          icon = if (result.isHttps) Icons.Filled.Lock else Icons.Filled.LockOpen,
        )
        StatusPill(
          text = if (result.hasViewportMeta) "Mobile Viewport" else "No Viewport Meta",
          containerColor = MaterialTheme.colorScheme.secondaryContainer,
          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        if (result.hasWebManifest) {
          StatusPill(
            text = "PWA Manifest",
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
      }

      Surface(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onInspectDeep)
            .testTag("open_deep_inspector_button"),
        color = MaterialTheme.colorScheme.surfaceContainer,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "View HTTP headers & HTML telemetry in Inspector",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          Icon(
            imageVector = Icons.Outlined.OpenInBrowser,
            contentDescription = "Open in Inspector",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectListCard(
  project: ProjectEntity,
  onOpenWorkspace: () -> Unit,
  onPreviewClick: () -> Unit,
  onInspectClick: () -> Unit,
  onRenameClick: () -> Unit,
  onDuplicateClick: () -> Unit,
  onExportZipClick: () -> Unit,
  onDeleteClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val template = BaseTemplate.fromId(project.templateId)
  var showMenu by remember { mutableStateOf(false) }

  Card(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.medium)
        .clickable(onClick = onOpenWorkspace)
        .testTag("project_card_${project.id}"),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ProjectIconAvatar(
          presetId = project.iconPresetId,
          customIconPath = project.customIconPath,
          contentDescription = "${project.name} app icon",
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          Text(
            text = project.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = project.websiteUrl.ifBlank { project.packageName },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "Created ${formatDateShort(project.createdAt)} • Modified ${formatTimestamp(project.updatedAt)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
          FilledTonalIconButton(
            onClick = onPreviewClick,
            modifier = Modifier.size(44.dp).testTag("preview_project_${project.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.PlayArrow,
              contentDescription = "Launch ${project.name} WebView preview",
              modifier = Modifier.size(20.dp),
            )
          }
          Box {
            androidx.compose.material3.IconButton(
              onClick = { showMenu = true },
              modifier = Modifier.size(44.dp).testTag("project_menu_${project.id}"),
            ) {
              Icon(
                imageVector = androidx.compose.material.icons.Icons.Filled.MoreVert,
                contentDescription = "Manage ${project.name}",
              )
            }
            androidx.compose.material3.DropdownMenu(
              expanded = showMenu,
              onDismissRequest = { showMenu = false },
            ) {
              androidx.compose.material3.DropdownMenuItem(
                text = { Text("Open Files & Workspace") },
                leadingIcon = {
                  Icon(androidx.compose.material.icons.Icons.Filled.FolderOpen, contentDescription = null)
                },
                onClick = {
                  showMenu = false
                  onOpenWorkspace()
                },
              )
              androidx.compose.material3.DropdownMenuItem(
                text = { Text("Rename Project") },
                leadingIcon = {
                  Icon(androidx.compose.material.icons.Icons.Filled.Edit, contentDescription = null)
                },
                onClick = {
                  showMenu = false
                  onRenameClick()
                },
              )
              androidx.compose.material3.DropdownMenuItem(
                text = { Text("Duplicate Project") },
                leadingIcon = {
                  Icon(androidx.compose.material.icons.Icons.Filled.ContentCopy, contentDescription = null)
                },
                onClick = {
                  showMenu = false
                  onDuplicateClick()
                },
              )
              androidx.compose.material3.DropdownMenuItem(
                text = { Text("Export as ZIP") },
                leadingIcon = {
                  Icon(androidx.compose.material.icons.Icons.Filled.FolderZip, contentDescription = null)
                },
                onClick = {
                  showMenu = false
                  onExportZipClick()
                },
              )
              androidx.compose.material3.DropdownMenuItem(
                text = { Text("Inspect Manifest") },
                leadingIcon = {
                  Icon(Icons.Filled.Build, contentDescription = null)
                },
                onClick = {
                  showMenu = false
                  onInspectClick()
                },
              )
              androidx.compose.material3.DropdownMenuItem(
                text = { Text("Delete Project", color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                  Icon(
                    androidx.compose.material.icons.Icons.Filled.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                  )
                },
                onClick = {
                  showMenu = false
                  onDeleteClick()
                },
              )
            }
          }
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        StatusPill(
          text = template.title,
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        if (project.offlineSnapshotEnabled) {
          StatusPill(
            text = "Offline ${formatByteSize(project.snapshotSizeBytes)}",
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            icon = Icons.Outlined.CloudOff,
          )
        }
        StatusPill(
          text = "Files",
          containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
          contentColor = MaterialTheme.colorScheme.primary,
          icon = androidx.compose.material.icons.Icons.Filled.FolderOpen,
        )
      }
    }
  }
}

@Composable
fun EmptyStateCard(
  icon: ImageVector,
  title: String,
  description: String,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
      ),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(28.dp),
        )
      }
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (!actionLabel.isNullOrBlank() && onAction != null) {
        Spacer(modifier = Modifier.height(4.dp))
        Surface(
          modifier =
            Modifier
              .clip(RoundedCornerShape(12.dp))
              .clickable(onClick = onAction),
          color = MaterialTheme.colorScheme.primary,
        ) {
          Text(
            text = actionLabel,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
          )
        }
      }
    }
  }
}

fun formatByteSize(bytes: Long): String =
  when {
    bytes <= 0L -> "0 B"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
  }

fun formatTimestamp(epochMs: Long): String =
  SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(epochMs))

fun formatDateShort(epochMs: Long): String =
  SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(epochMs))
