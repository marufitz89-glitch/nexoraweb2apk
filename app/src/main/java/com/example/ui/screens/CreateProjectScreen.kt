package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.AppIconPreset
import com.example.data.model.BaseTemplate
import com.example.ui.components.iconForPreset
import com.example.ui.viewmodel.CreateProjectUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateProjectScreen(
  state: CreateProjectUiState,
  packagePreview: String,
  onBackClick: () -> Unit,
  onProjectNameChange: (String) -> Unit,
  onWebsiteUrlChange: (String) -> Unit,
  onSelectIconPreset: (AppIconPreset) -> Unit,
  onCustomIconPicked: (Uri?) -> Unit,
  onSelectBaseTemplate: (BaseTemplate) -> Unit,
  onToggleImageGallery: (Boolean) -> Unit,
  onToggleOfflineSnapshot: (Boolean) -> Unit,
  onFilesImported: (List<Uri>) -> Unit,
  onRemoveImportedUri: (Uri) -> Unit,
  onCreateClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val iconPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia(),
      onResult = { uri -> if (uri != null) onCustomIconPicked(uri) },
    )

  val fileImportLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenMultipleDocuments(),
      onResult = { uris -> onFilesImported(uris) },
    )

  val galleryPhotosLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20),
      onResult = { uris ->
        onToggleImageGallery(true)
        onFilesImported(uris)
      },
    )

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Create Project", style = MaterialTheme.typography.titleLarge)
            Text(
              text = packagePreview,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        },
        navigationIcon = {
          IconButton(
            onClick = onBackClick,
            modifier = Modifier.testTag("create_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
            )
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
      LazyColumn(
        modifier =
          Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // 1. Project Name & Website URL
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
              Text(
                text = "App Identity",
                style = MaterialTheme.typography.titleMedium,
              )
              OutlinedTextField(
                value = state.projectName,
                onValueChange = onProjectNameChange,
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .testTag("project_name_input"),
                label = { Text("Project Name") },
                placeholder = { Text("e.g. Acme Portal") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
              )
              OutlinedTextField(
                value = state.websiteUrl,
                onValueChange = onWebsiteUrlChange,
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .testTag("create_url_input"),
                label = { Text("Website URL (optional for local/gallery apps)") },
                placeholder = { Text("https://app.example.com") },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Filled.Language,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                  )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
              )
            }
          }
        }

        // 2. App Icon Selection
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
                Text(
                  text = "App Icon Selection",
                  style = MaterialTheme.typography.titleMedium,
                )
                OutlinedButton(
                  onClick = {
                    iconPickerLauncher.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                  },
                  modifier = Modifier.testTag("pick_custom_icon_button"),
                  shape = RoundedCornerShape(12.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.AddPhotoAlternate,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Custom Photo")
                }
              }

              if (state.customIconUri != null) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  AsyncImage(
                    model = state.customIconUri,
                    contentDescription = "Selected custom app icon",
                    contentScale = ContentScale.Crop,
                    modifier =
                      Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp)),
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text("Custom icon selected", style = MaterialTheme.typography.titleSmall)
                    Text(
                      "Will be bundled into res/drawable of exported project.",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  IconButton(onClick = { onCustomIconPicked(null) }) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove custom icon")
                  }
                }
              }

              LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(AppIconPreset.entries) { preset ->
                  val selected = state.customIconUri == null && state.selectedIconPreset == preset
                  val color = Color(preset.accentColorHex)
                  Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier =
                      Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectIconPreset(preset) }
                        .padding(4.dp)
                        .testTag("icon_preset_${preset.id}"),
                  ) {
                    Box(
                      modifier =
                        Modifier
                          .size(54.dp)
                          .clip(RoundedCornerShape(16.dp))
                          .background(
                            Brush.linearGradient(listOf(color, color.copy(alpha = 0.75f)))
                          )
                          .then(
                            if (selected) {
                              Modifier.border(
                                3.dp,
                                MaterialTheme.colorScheme.onSurface,
                                RoundedCornerShape(16.dp),
                              )
                            } else {
                              Modifier
                            }
                          ),
                      contentAlignment = Alignment.Center,
                    ) {
                      Icon(
                        imageVector = iconForPreset(preset),
                        contentDescription = preset.label,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
                      )
                    }
                    Text(
                      text = preset.label,
                      style = MaterialTheme.typography.labelSmall,
                      color =
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }

        // 3. Base Template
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
                text = "Base Template",
                style = MaterialTheme.typography.titleMedium,
              )
              listOf(
                BaseTemplate.STANDARD_WEBVIEW,
                BaseTemplate.FULLSCREEN_KIOSK,
                BaseTemplate.DRAWER_PORTAL,
              ).forEach { template ->
                val selected = !state.useImageGalleryTemplate && state.selectedBaseTemplate == template
                Surface(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(14.dp))
                      .border(
                        width = if (selected) 2.dp else 1.dp,
                        color =
                          if (selected) MaterialTheme.colorScheme.primary
                          else MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(14.dp),
                      )
                      .clickable { onSelectBaseTemplate(template) }
                      .testTag("template_${template.id}"),
                  color =
                    if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                  Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(template.title, style = MaterialTheme.typography.titleSmall)
                      Text(
                        template.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    if (selected) {
                      Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                      )
                    }
                  }
                }
              }
            }
          }
        }

        // 4. Image Gallery Template Card
        item {
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors =
              CardDefaults.cardColors(
                containerColor =
                  if (state.useImageGalleryTemplate) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                  } else {
                    MaterialTheme.colorScheme.surface
                  }
              ),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Collections,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Image Gallery Template",
                    style = MaterialTheme.typography.titleMedium,
                  )
                  Text(
                    text = "Generates an offline responsive HTML5 photo grid with lightbox viewer.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Switch(
                  checked = state.useImageGalleryTemplate,
                  onCheckedChange = onToggleImageGallery,
                  modifier = Modifier.testTag("image_gallery_template_switch"),
                )
              }

              OutlinedButton(
                onClick = {
                  galleryPhotosLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                  )
                },
                modifier = Modifier.fillMaxWidth().testTag("pick_gallery_photos_button"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.AddPhotoAlternate,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Select Photos for Gallery Template")
              }
            }
          }
        }

        // 5. Import Files & Offline Snapshot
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
                Column(modifier = Modifier.weight(1f)) {
                  Text("Import Files", style = MaterialTheme.typography.titleMedium)
                  Text(
                    text = "Bundle local HTML, CSS, JS, JSON, or media into app/assets/",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                OutlinedButton(
                  onClick = {
                    fileImportLauncher.launch(arrayOf("text/*", "image/*", "application/json", "*/*"))
                  },
                  modifier = Modifier.testTag("import_files_button"),
                  shape = RoundedCornerShape(12.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.AttachFile,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Import Files")
                }
              }

              if (state.importedUris.isNotEmpty()) {
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  state.importedUris.forEach { uri ->
                    InputChip(
                      selected = true,
                      onClick = { onRemoveImportedUri(uri) },
                      label = {
                        Text(
                          text = uri.lastPathSegment?.substringAfterLast('/') ?: "asset",
                          style = MaterialTheme.typography.labelSmall,
                        )
                      },
                      trailingIcon = {
                        Icon(
                          imageVector = Icons.Filled.Close,
                          contentDescription = "Remove imported file",
                          modifier = Modifier.size(16.dp),
                        )
                      },
                    )
                  }
                }
              }

              Surface(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.CloudDone,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                  )
                  Text(
                    text = "Include Offline HTML Snapshot",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                  )
                  Switch(
                    checked = state.offlineSnapshotEnabled,
                    onCheckedChange = onToggleOfflineSnapshot,
                  )
                }
              }
            }
          }
        }

        // 6. Create Button
        item {
          Button(
            onClick = onCreateClick,
            enabled = !state.isCreating,
            modifier =
              Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("create_submit_button"),
            shape = RoundedCornerShape(16.dp),
          ) {
            if (state.isCreating) {
              CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text("Packaging Project...")
            } else {
              Icon(
                imageVector = Icons.Filled.CreateNewFolder,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text("Create Project", style = MaterialTheme.typography.titleSmall)
            }
          }
          Spacer(modifier = Modifier.height(16.dp))
        }
      }
    }
  }
}
