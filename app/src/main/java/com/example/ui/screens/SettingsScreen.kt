package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettingsState
import com.example.data.model.ExportFormat
import com.example.data.model.SigningKeyConfig
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.formatByteSize
import java.security.SecureRandom

@Composable
fun SettingsScreen(
  settings: AppSettingsState,
  cacheSizeBytes: Long,
  onToggleDarkMode: (Boolean) -> Unit,
  onSelectExportFormat: (ExportFormat) -> Unit,
  onSaveSigningKey: (SigningKeyConfig) -> Unit,
  onToggleDeepInspection: (Boolean) -> Unit,
  onOpenPackageInspector: () -> Unit,
  onClearCache: () -> Unit,
  onSaveBackendUrl: (String) -> Unit = {},
  onTestBackendConnection: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var showSigningDialog by remember { mutableStateOf(false) }
  var showBackendUrlDialog by remember { mutableStateOf(false) }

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
          title = "Settings",
          subtitle = "Appearance, export format, signing profile, and storage",
        )
      }

      // 1. Dark Mode
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clickable { onToggleDarkMode(!settings.darkMode) }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.DarkMode,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text("Dark Mode", style = MaterialTheme.typography.titleMedium)
              Text(
                text =
                  if (settings.darkMode) "Midnight Sapphire dark theme active"
                  else "Modern Blue & White light theme active",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = settings.darkMode,
              onCheckedChange = onToggleDarkMode,
              modifier = Modifier.testTag("settings_dark_mode_switch"),
            )
          }
        }
      }

      // 2. Export Format
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.FolderZip,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Text("Export Format", style = MaterialTheme.typography.titleMedium)
            }

            ExportFormat.entries.forEach { format ->
              val selected = settings.exportFormat == format
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectExportFormat(format) }
                    .padding(vertical = 6.dp, horizontal = 4.dp)
                    .testTag("export_format_${format.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                RadioButton(
                  selected = selected,
                  onClick = { onSelectExportFormat(format) },
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(format.label, style = MaterialTheme.typography.titleSmall)
                  Text(
                    format.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      }

      // 3. Signing Key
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
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Key,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text("Signing Key", style = MaterialTheme.typography.titleMedium)
                Text(
                  text = "${settings.signingKey.mode} • Alias: ${settings.signingKey.alias}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              StatusPill(
                text = settings.signingKey.organization,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }

            Text(
              text = "SHA-256: ${settings.signingKey.sha256Fingerprint}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedButton(
              onClick = { showSigningDialog = true },
              modifier = Modifier.fillMaxWidth().testTag("configure_signing_key_button"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Text("Configure Signing Key Profile")
            }
          }
        }
      }

      // 4. Package Inspector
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
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Policy,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text("Package Inspector", style = MaterialTheme.typography.titleMedium)
                Text(
                  text = "Show full AndroidManifest.xml & asset tree in Inspector",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = settings.deepPackageInspection,
                onCheckedChange = onToggleDeepInspection,
                modifier = Modifier.testTag("settings_package_inspector_switch"),
              )
            }
            HorizontalDivider()
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(10.dp))
                  .clickable(onClick = onOpenPackageInspector)
                  .padding(vertical = 8.dp, horizontal = 4.dp)
                  .testTag("open_package_inspector_row"),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Launch Package & WebView Inspector",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
              )
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open Package Inspector",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }

      // 5. Remote Build Worker Endpoint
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
              Icon(
                imageVector = Icons.Filled.CloudUpload,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text("Remote Build Worker (APK / AAB)", style = MaterialTheme.typography.titleMedium)
                Text(
                  text = settings.customBackendUrl.ifBlank { "Using BuildConfig.BUILD_BACKEND_URL (or unconfigured)" },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = { showBackendUrlDialog = true },
                modifier = Modifier.weight(1f).testTag("settings_backend_url_button"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Text("Configure URL")
              }
              OutlinedButton(
                onClick = onTestBackendConnection,
                modifier = Modifier.weight(1f).testTag("settings_test_backend_button"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Text("Test Connection")
              }
            }
          }
        }
      }

      // 6. Clear Cache
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.CleaningServices,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.error,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text("Clear Cache", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "Cached snapshots & HTTP cache: ${formatByteSize(cacheSizeBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Button(
              onClick = onClearCache,
              modifier = Modifier.testTag("clear_cache_button"),
              shape = RoundedCornerShape(12.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.errorContainer,
                  contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
              Text("Clear")
            }
          }
        }
      }
    }
  }

  if (showSigningDialog) {
    SigningKeyDialog(
      current = settings.signingKey,
      onDismiss = { showSigningDialog = false },
      onSave = { updated ->
        onSaveSigningKey(updated)
        showSigningDialog = false
      },
    )
  }

  if (showBackendUrlDialog) {
    BackendServerUrlDialog(
      currentUrl = settings.customBackendUrl,
      onDismiss = { showBackendUrlDialog = false },
      onSave = { url ->
        onSaveBackendUrl(url)
        showBackendUrlDialog = false
      },
    )
  }
}

@Composable
private fun SigningKeyDialog(
  current: SigningKeyConfig,
  onDismiss: () -> Unit,
  onSave: (SigningKeyConfig) -> Unit,
) {
  var mode by remember { mutableStateOf(current.mode) }
  var alias by remember { mutableStateOf(current.alias) }
  var organization by remember { mutableStateOf(current.organization) }
  var fingerprint by remember { mutableStateOf(current.sha256Fingerprint) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Signing Key Profile") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf("Debug Keystore", "Upload Key").forEach { option ->
            val selected = mode == option
            OutlinedButton(
              onClick = { mode = option },
              modifier = Modifier.weight(1f),
              shape = RoundedCornerShape(10.dp),
            ) {
              Text(
                text = if (selected) "✓ $option" else option,
                style = MaterialTheme.typography.labelMedium,
              )
            }
          }
        }
        OutlinedTextField(
          value = alias,
          onValueChange = { alias = it },
          label = { Text("Key Alias") },
          singleLine = true,
        )
        OutlinedTextField(
          value = organization,
          onValueChange = { organization = it },
          label = { Text("Organization (OU)") },
          singleLine = true,
        )
        OutlinedTextField(
          value = fingerprint,
          onValueChange = { fingerprint = it },
          label = { Text("SHA-256 Fingerprint") },
          singleLine = true,
        )
        TextButton(
          onClick = { fingerprint = generateRandomSha256Fingerprint() },
        ) {
          Text("Rotate Fingerprint")
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            SigningKeyConfig(
              mode = mode,
              alias = alias.ifBlank { "web2apk-upload" },
              organization = organization.ifBlank { "Web2APK Studio" },
              sha256Fingerprint = fingerprint,
            )
          )
        }
      ) {
        Text("Save Profile")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

private fun generateRandomSha256Fingerprint(): String {
  val random = SecureRandom()
  val bytes = ByteArray(16)
  random.nextBytes(bytes)
  return bytes.joinToString(":") { "%02X".format(it) }
}
