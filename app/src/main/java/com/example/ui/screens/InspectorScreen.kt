package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Http
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ProjectEntity
import com.example.data.model.ImportedAsset
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.formatByteSize
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer
import com.example.ui.viewmodel.InspectorUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InspectorScreen(
  state: InspectorUiState,
  projects: List<ProjectEntity>,
  deepManifestEnabled: Boolean,
  onUrlChange: (String) -> Unit,
  onRunUrlProbe: () -> Unit,
  onSelectProject: (String?) -> Unit,
  onRefreshDeviceEngine: () -> Unit,
  getManifestPreview: (ProjectEntity) -> String,
  getParsedAssets: (ProjectEntity) -> List<ImportedAsset>,
  modifier: Modifier = Modifier,
) {
  var selectedTab by rememberSaveable { mutableIntStateOf(0) }
  val tabs = listOf("URL & Headers", "Bundle Manifest", "Device Engine")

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
          title = "Package & Web Inspector",
          subtitle = "Live HTTP telemetry, generated AndroidManifest, and WebView runtime",
        )
      }

      item {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          tabs.forEachIndexed { index, label ->
            SegmentedButton(
              selected = selectedTab == index,
              onClick = { selectedTab = index },
              shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
              modifier = Modifier.testTag("inspector_tab_$index"),
            ) {
              Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }

      when (selectedTab) {
        0 -> {
          item {
            Card(
              modifier = Modifier.fillMaxWidth(),
              shape = MaterialTheme.shapes.large,
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                OutlinedTextField(
                  value = state.inspectUrl,
                  onValueChange = onUrlChange,
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .testTag("inspector_url_input"),
                  label = { Text("Target URL") },
                  leadingIcon = { Icon(Icons.Filled.Http, contentDescription = null) },
                  singleLine = true,
                  shape = RoundedCornerShape(14.dp),
                )
                Button(
                  onClick = onRunUrlProbe,
                  enabled = !state.isInspectingUrl,
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .height(48.dp)
                      .testTag("inspector_probe_button"),
                  shape = RoundedCornerShape(12.dp),
                ) {
                  if (state.isInspectingUrl) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(18.dp),
                      strokeWidth = 2.dp,
                      color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Inspecting...")
                  } else {
                    Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Inspect Live Response")
                  }
                }
              }
            }
          }

          state.probeResult?.let { probe ->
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
                  Text("HTTP Telemetry", style = MaterialTheme.typography.titleMedium)
                  FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    StatusPill(
                      text = "HTTP ${probe.statusCode} ${probe.statusMessage}",
                      containerColor = MaterialTheme.colorScheme.primaryContainer,
                      contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    StatusPill(
                      text = "${probe.latencyMs} ms",
                      containerColor = MaterialTheme.colorScheme.secondaryContainer,
                      contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    if (probe.hasViewportMeta) {
                      StatusPill(
                        text = "Responsive Viewport",
                        containerColor = EmeraldSuccessContainer,
                        contentColor = EmeraldSuccess,
                      )
                    }
                  }
                  if (probe.metaDescription.isNotBlank()) {
                    Text(
                      text = probe.metaDescription,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  HorizontalDivider()
                  Text(
                    text = "Response Headers (${probe.headers.size})",
                    style = MaterialTheme.typography.titleSmall,
                  )
                  probe.headers.entries.take(12).forEach { (key, value) ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                      Text(
                        text = key,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                      )
                      Text(
                        text = value,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }

                  if (probe.htmlSnippet.isNotBlank()) {
                    HorizontalDivider()
                    Text("HTML Source Preview", style = MaterialTheme.typography.titleSmall)
                    Surface(
                      modifier = Modifier.fillMaxWidth(),
                      shape = RoundedCornerShape(12.dp),
                      color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                      Text(
                        text = probe.htmlSnippet,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier =
                          Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(12.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }

        1 -> {
          if (projects.isEmpty()) {
            item {
              EmptyStateCard(
                icon = Icons.Filled.Code,
                title = "No Project Bundles to Inspect",
                description = "Create or build a URL project first to inspect its AndroidManifest.xml and bundled assets.",
              )
            }
          } else {
            item {
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                projects.forEach { project ->
                  val active =
                    (state.selectedProjectId ?: projects.first().id) == project.id
                  FilterChip(
                    selected = active,
                    onClick = { onSelectProject(project.id) },
                    label = { Text(project.name) },
                  )
                }
              }
            }

            val selectedProject =
              projects.find { it.id == state.selectedProjectId } ?: projects.first()
            val assets = getParsedAssets(selectedProject)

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
                  Text(
                    text = "Package: ${selectedProject.packageName}",
                    style = MaterialTheme.typography.titleMedium,
                  )
                  Text(
                    text = "Bundled Assets: ${assets.size} file(s) • Offline Snapshot: ${formatByteSize(selectedProject.snapshotSizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  if (assets.isNotEmpty()) {
                    assets.forEach { asset ->
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                      ) {
                        Text(
                          text = "assets/${asset.name}",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                          text = formatByteSize(asset.sizeBytes),
                          style = MaterialTheme.typography.labelSmall,
                        )
                      }
                    }
                  }
                  if (deepManifestEnabled) {
                    HorizontalDivider()
                    Text("Generated AndroidManifest.xml", style = MaterialTheme.typography.titleSmall)
                    Surface(
                      modifier = Modifier.fillMaxWidth(),
                      shape = RoundedCornerShape(12.dp),
                      color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                      Text(
                        text = getManifestPreview(selectedProject),
                        style = MaterialTheme.typography.labelSmall,
                        modifier =
                          Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(12.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }

        2 -> {
          val info = state.deviceWebEngineInfo
          item {
            Card(
              modifier = Modifier.fillMaxWidth(),
              shape = MaterialTheme.shapes.large,
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.DeveloperBoard,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                    )
                    Text("Android WebView & Package Info", style = MaterialTheme.typography.titleMedium)
                  }
                  IconButton(onClick = onRefreshDeviceEngine) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh package info")
                  }
                }

                if (info == null) {
                  CircularProgressIndicator(modifier = Modifier.size(24.dp))
                } else {
                  InfoKeyValueRow("Host Package", info.appPackageName)
                  InfoKeyValueRow("Version", "${info.appVersionName} (${info.appVersionCode})")
                  InfoKeyValueRow("SDK Targets", "minSdk ${info.minSdk} • targetSdk ${info.targetSdk}")
                  InfoKeyValueRow("WebView Engine", info.webViewPackageName)
                  InfoKeyValueRow("WebView Version", info.webViewVersionName)

                  HorizontalDivider()
                  Text(
                    text = "Installed HTTP/HTTPS Handlers (${info.browserHandlers.size})",
                    style = MaterialTheme.typography.titleSmall,
                  )
                  if (info.browserHandlers.isEmpty()) {
                    Text(
                      text = "No external browser packages visible on this build.",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  } else {
                    info.browserHandlers.forEach { handler ->
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Column(modifier = Modifier.weight(1f)) {
                          Text(handler.appLabel, style = MaterialTheme.typography.bodyMedium)
                          Text(
                            handler.packageName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                        }
                        if (handler.isDefault) {
                          StatusPill(
                            text = "Default",
                            containerColor = EmeraldSuccessContainer,
                            contentColor = EmeraldSuccess,
                          )
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun InfoKeyValueRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}
