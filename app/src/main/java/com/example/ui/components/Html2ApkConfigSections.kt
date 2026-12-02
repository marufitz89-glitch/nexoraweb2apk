package com.example.ui.components

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.local.ProjectBuildConfigEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.RemoteBuildJobEntity
import com.example.data.model.ExternalLinksPolicy
import com.example.data.model.FileAccessPolicy
import com.example.data.model.FileCategory
import com.example.data.model.Html2ApkSourceMode
import com.example.data.model.NavigationRestrictionPolicy
import com.example.data.model.ProjectFileItem
import com.example.data.model.RemoteBuildStatus
import com.example.data.model.RemoteBuildTarget
import com.example.data.model.RemoteBuildVariant
import com.example.data.model.ScreenOrientationOption
import com.example.data.service.BuildConfigValidator
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Html2ApkAppConfigCard(
  project: ProjectEntity,
  config: ProjectBuildConfigEntity,
  workspaceFiles: List<ProjectFileItem>,
  validationErrors: List<String>,
  onUpdateConfig: ((ProjectBuildConfigEntity) -> ProjectBuildConfigEntity) -> Unit,
  onPickAppIcon: (android.net.Uri) -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(true) }
  var showHomepageDropdown by remember { mutableStateOf(false) }

  val iconPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia(),
      onResult = { uri ->
        if (uri != null) onPickAppIcon(uri)
      },
    )

  val htmlFiles = remember(workspaceFiles) {
    workspaceFiles.filter { it.category == FileCategory.HTML }
  }

  Card(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .testTag("toggle_app_config_section"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.SettingsApplications,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Column(modifier = Modifier.weight(1f)) {
          Text("App Configuration", style = MaterialTheme.typography.titleMedium)
          Text(
            text = "${config.appName} • ${config.packageName} • v${config.versionName} (${config.versionCode})",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Icon(
          imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
          contentDescription = if (expanded) "Collapse app config" else "Expand app config",
        )
      }

      AnimatedVisibility(visible = expanded) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          if (validationErrors.isNotEmpty()) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.errorContainer,
            ) {
              Text(
                text = validationErrors.first(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.fillMaxWidth().padding(10.dp),
              )
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            ProjectIconAvatar(
              presetId = project.iconPresetId,
              customIconPath = project.customIconPath,
              contentDescription = "App launcher icon",
              size = 52.dp,
            )
            OutlinedButton(
              onClick = {
                iconPickerLauncher.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
              },
              modifier = Modifier.testTag("html2apk_upload_icon_button"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Upload App Icon")
            }
          }

          OutlinedTextField(
            value = config.appName,
            onValueChange = { v -> onUpdateConfig { it.copy(appName = v) } },
            label = { Text("Application Name") },
            singleLine = true,
            isError = BuildConfigValidator.validateAppName(config.appName) != null,
            modifier = Modifier.fillMaxWidth().testTag("html2apk_app_name_input"),
            shape = RoundedCornerShape(12.dp),
          )

          OutlinedTextField(
            value = config.packageName,
            onValueChange = { v -> onUpdateConfig { it.copy(packageName = v.lowercase()) } },
            label = { Text("Package Name (Application ID)") },
            placeholder = { Text("com.company.myapp") },
            singleLine = true,
            isError = BuildConfigValidator.validatePackageName(config.packageName) != null,
            supportingText = {
              BuildConfigValidator.validatePackageName(config.packageName)?.let { Text(it) }
            },
            modifier = Modifier.fillMaxWidth().testTag("html2apk_package_name_input"),
            shape = RoundedCornerShape(12.dp),
          )

          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = config.versionName,
              onValueChange = { v -> onUpdateConfig { it.copy(versionName = v) } },
              label = { Text("Version Name") },
              singleLine = true,
              isError = BuildConfigValidator.validateVersionName(config.versionName) != null,
              modifier = Modifier.weight(1f).testTag("html2apk_version_name_input"),
              shape = RoundedCornerShape(12.dp),
            )
            OutlinedTextField(
              value = config.versionCode.toString(),
              onValueChange = { v ->
                val parsed = v.filter(Char::isDigit).toIntOrNull() ?: 1
                onUpdateConfig { it.copy(versionCode = parsed.coerceAtLeast(1)) }
              },
              label = { Text("Version Code") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f).testTag("html2apk_version_code_input"),
              shape = RoundedCornerShape(12.dp),
            )
          }

          // Homepage selector
          Box {
            OutlinedButton(
              onClick = { showHomepageDropdown = true },
              modifier = Modifier.fillMaxWidth().testTag("html2apk_homepage_selector"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Text(
                text = "Homepage: ${config.homepageRelativePath}",
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Icon(Icons.Filled.ExpandMore, contentDescription = null)
            }
            DropdownMenu(
              expanded = showHomepageDropdown,
              onDismissRequest = { showHomepageDropdown = false },
            ) {
              val options =
                if (htmlFiles.isEmpty()) listOf("index.html")
                else htmlFiles.map { it.relativePath }
              options.forEach { path ->
                DropdownMenuItem(
                  text = { Text(path) },
                  onClick = {
                    showHomepageDropdown = false
                    onUpdateConfig { it.copy(homepageRelativePath = path) }
                  },
                )
              }
            }
          }

          // Source mode selector
          Text("App Source Mode", style = MaterialTheme.typography.labelLarge)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Html2ApkSourceMode.entries.forEach { mode ->
              FilterChip(
                selected = config.sourceMode == mode.id,
                onClick = { onUpdateConfig { it.copy(sourceMode = mode.id) } },
                label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("source_mode_${mode.id}"),
              )
            }
          }

          // Theme & Status Bar Colors
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HexColorField(
              label = "Theme Color",
              hexValue = config.themeColorHex,
              onHexChange = { hex -> onUpdateConfig { it.copy(themeColorHex = hex) } },
              modifier = Modifier.weight(1f),
            )
            HexColorField(
              label = "Status Bar Color",
              hexValue = config.statusBarColorHex,
              onHexChange = { hex -> onUpdateConfig { it.copy(statusBarColorHex = hex) } },
              modifier = Modifier.weight(1f),
            )
          }

          // Splash Screen Settings
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Splash Screen", style = MaterialTheme.typography.titleSmall)
              Text(
                text = if (config.splashEnabled) "${config.splashDurationMs}ms startup screen" else "Disabled",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = config.splashEnabled,
              onCheckedChange = { enabled -> onUpdateConfig { it.copy(splashEnabled = enabled) } },
              modifier = Modifier.testTag("html2apk_splash_switch"),
            )
          }

          if (config.splashEnabled) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              HexColorField(
                label = "Splash Color",
                hexValue = config.splashBackgroundHex,
                onHexChange = { hex -> onUpdateConfig { it.copy(splashBackgroundHex = hex) } },
                modifier = Modifier.weight(1f),
              )
              OutlinedTextField(
                value = config.splashDurationMs.toString(),
                onValueChange = { v ->
                  val ms = (v.filter(Char::isDigit).toIntOrNull() ?: 1200).coerceIn(300, 5000)
                  onUpdateConfig { it.copy(splashDurationMs = ms) }
                },
                label = { Text("Duration (ms)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
              )
            }
          }

          // Screen Orientation
          Text("Screen Orientation", style = MaterialTheme.typography.labelLarge)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ScreenOrientationOption.entries.forEach { option ->
              FilterChip(
                selected = config.screenOrientation == option.id,
                onClick = { onUpdateConfig { it.copy(screenOrientation = option.id) } },
                label = { Text(option.label, style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("orientation_${option.id}"),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HexColorField(
  label: String,
  hexValue: String,
  onHexChange: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val parsedColor =
    remember(hexValue) {
      runCatching { Color(android.graphics.Color.parseColor(hexValue)) }
        .getOrDefault(Color(0xFF155EEF))
    }
  OutlinedTextField(
    value = hexValue,
    onValueChange = onHexChange,
    label = { Text(label) },
    singleLine = true,
    leadingIcon = {
      Box(
        modifier =
          Modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(parsedColor)
      )
    },
    isError = BuildConfigValidator.validateHexColor(hexValue) != null,
    modifier = modifier,
    shape = RoundedCornerShape(12.dp),
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Html2ApkWebViewSettingsCard(
  config: ProjectBuildConfigEntity,
  onUpdateConfig: ((ProjectBuildConfigEntity) -> ProjectBuildConfigEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }

  Card(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .testTag("toggle_webview_settings_section"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Tune,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Column(modifier = Modifier.weight(1f)) {
          Text("WebView Settings", style = MaterialTheme.typography.titleMedium)
          Text(
            text = "JS ${if (config.javaScriptEnabled) "On" else "Off"} • DOM ${if (config.domStorageEnabled) "On" else "Off"} • SafeBrowsing ${if (config.safeBrowsingEnabled) "On" else "Off"}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Icon(
          imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
          contentDescription = if (expanded) "Collapse WebView settings" else "Expand WebView settings",
        )
      }

      AnimatedVisibility(visible = expanded) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          WebViewSettingToggleRow(
            title = "JavaScript Execution",
            subtitle = "Enable ECMAScript / interactive page logic",
            checked = config.javaScriptEnabled,
            onCheckedChange = { v -> onUpdateConfig { it.copy(javaScriptEnabled = v) } },
            testTag = "wv_js_switch",
          )
          WebViewSettingToggleRow(
            title = "DOM Storage (localStorage)",
            subtitle = "Persist web app state & IndexedDB storage",
            checked = config.domStorageEnabled,
            onCheckedChange = { v -> onUpdateConfig { it.copy(domStorageEnabled = v) } },
            testTag = "wv_dom_switch",
          )
          WebViewSettingToggleRow(
            title = "Fullscreen Mode",
            subtitle = "Immersive edge-to-edge system bars",
            checked = config.fullscreenMode,
            onCheckedChange = { v -> onUpdateConfig { it.copy(fullscreenMode = v) } },
            testTag = "wv_fullscreen_switch",
          )
          WebViewSettingToggleRow(
            title = "Hide Title Bar",
            subtitle = "Use WebView content header without native ActionBar",
            checked = config.hideTitleBar,
            onCheckedChange = { v -> onUpdateConfig { it.copy(hideTitleBar = v) } },
            testTag = "wv_hide_title_switch",
          )
          WebViewSettingToggleRow(
            title = "Zoom Support",
            subtitle = "Allow pinch-to-zoom viewport scaling",
            checked = config.zoomSupport,
            onCheckedChange = { v -> onUpdateConfig { it.copy(zoomSupport = v) } },
            testTag = "wv_zoom_switch",
          )
          WebViewSettingToggleRow(
            title = "Media Autoplay",
            subtitle = "Allow video/audio playback without user gesture",
            checked = config.mediaAutoplay,
            onCheckedChange = { v -> onUpdateConfig { it.copy(mediaAutoplay = v) } },
            testTag = "wv_autoplay_switch",
          )
          WebViewSettingToggleRow(
            title = "Swipe to Refresh",
            subtitle = "Pull down gesture reloads the active page",
            checked = config.swipeRefresh,
            onCheckedChange = { v -> onUpdateConfig { it.copy(swipeRefresh = v) } },
            testTag = "wv_swipe_refresh_switch",
          )
          WebViewSettingToggleRow(
            title = "Internet Permission",
            subtitle = "Include android.permission.INTERNET in generated APK",
            checked = config.internetPermission,
            onCheckedChange = { v -> onUpdateConfig { it.copy(internetPermission = v) } },
            testTag = "wv_internet_switch",
          )
          WebViewSettingToggleRow(
            title = "Safe Browsing",
            subtitle = "Enable Chromium Safe Browsing URL protection",
            checked = config.safeBrowsingEnabled,
            onCheckedChange = { v -> onUpdateConfig { it.copy(safeBrowsingEnabled = v) } },
            testTag = "wv_safe_browsing_switch",
          )

          HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

          Text("External Links Handling", style = MaterialTheme.typography.labelLarge)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExternalLinksPolicy.entries.forEach { policy ->
              FilterChip(
                selected = config.externalLinksPolicy == policy.id,
                onClick = { onUpdateConfig { it.copy(externalLinksPolicy = policy.id) } },
                label = { Text(policy.label, style = MaterialTheme.typography.labelSmall) },
              )
            }
          }

          Text("Navigation Restrictions", style = MaterialTheme.typography.labelLarge)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NavigationRestrictionPolicy.entries.forEach { policy ->
              FilterChip(
                selected = config.navigationRestriction == policy.id,
                onClick = { onUpdateConfig { it.copy(navigationRestriction = policy.id) } },
                label = { Text(policy.label, style = MaterialTheme.typography.labelSmall) },
              )
            }
          }

          Text("File Access Restrictions", style = MaterialTheme.typography.labelLarge)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FileAccessPolicy.entries.forEach { policy ->
              FilterChip(
                selected = config.fileAccessRestriction == policy.id,
                onClick = { onUpdateConfig { it.copy(fileAccessRestriction = policy.id) } },
                label = { Text(policy.label, style = MaterialTheme.typography.labelSmall) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun WebViewSettingToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(10.dp))
        .clickable { onCheckedChange(!checked) }
        .padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
      Text(title, style = MaterialTheme.typography.bodyMedium)
      Text(
        subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemoteBuildJobCard(
  job: RemoteBuildJobEntity,
  onDownloadArtifact: (RemoteBuildJobEntity, String) -> Unit,
  onSaveExportFile: (File) -> Unit,
  onDeleteJob: (RemoteBuildJobEntity) -> Unit,
  onMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var showLogs by remember { mutableStateOf(false) }

  val status = RemoteBuildStatus.fromId(job.status)
  val target = RemoteBuildTarget.fromId(job.targetOutputs)
  val variant = RemoteBuildVariant.fromId(job.buildVariant)

  val (statusBg, statusFg, statusIcon) =
    when (status) {
      RemoteBuildStatus.SUCCEEDED ->
        Triple(EmeraldSuccessContainer, EmeraldSuccess, Icons.Filled.CheckCircle)
      RemoteBuildStatus.FAILED ->
        Triple(
          MaterialTheme.colorScheme.errorContainer,
          MaterialTheme.colorScheme.error,
          Icons.Filled.ErrorOutline,
        )
      else -> Triple(AmberWarningContainer, AmberWarning, Icons.Filled.Android)
    }

  Card(
    modifier = modifier.fillMaxWidth().testTag("remote_build_job_${job.id}"),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "${job.projectName} • v${job.versionName} (${job.versionCode})",
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${job.packageName} • #${job.id}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        IconButton(onClick = { onDeleteJob(job) }, modifier = Modifier.size(36.dp)) {
          Icon(
            imageVector = Icons.Filled.DeleteOutline,
            contentDescription = "Delete build job",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        StatusPill(
          text = status.label,
          containerColor = statusBg,
          contentColor = statusFg,
          icon = statusIcon,
        )
        StatusPill(
          text = target.label,
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        StatusPill(
          text = variant.label,
          containerColor = MaterialTheme.colorScheme.secondaryContainer,
          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )
      }

      if (!status.isTerminal) {
        LinearProgressIndicator(
          progress = { (job.progressPercent.coerceIn(0, 100)) / 100f },
          modifier = Modifier.fillMaxWidth(),
        )
      }

      if (!job.errorMessage.isNullOrBlank()) {
        Text(
          text = job.errorMessage,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
        )
      }

      if (status == RemoteBuildStatus.SUCCEEDED) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          val localApk = job.apkLocalPath?.let(::File)?.takeIf { it.exists() }
          if (job.apkRemoteAvailable || localApk != null) {
            OutlinedButton(
              onClick = {
                if (localApk != null) onSaveExportFile(localApk)
                else onDownloadArtifact(job, "apk")
              },
              shape = RoundedCornerShape(10.dp),
            ) {
              Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text(if (localApk != null) "Save APK (${formatByteSize(job.apkSizeBytes)})" else "Fetch APK")
            }

            if (localApk != null) {
              OutlinedButton(
                onClick = {
                  runCatching {
                    val uri =
                      FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        localApk,
                      )
                    val intent =
                      Intent(Intent.ACTION_SEND).apply {
                        type = "application/vnd.android.package-archive"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                      }
                    context.startActivity(Intent.createChooser(intent, "Share ${localApk.name}"))
                  }.onFailure {
                    onMessage("Unable to share APK: ${it.localizedMessage}")
                  }
                },
                shape = RoundedCornerShape(10.dp),
              ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Share APK")
              }
            }
          }

          val localAab = job.aabLocalPath?.let(::File)?.takeIf { it.exists() }
          if (job.aabRemoteAvailable || localAab != null) {
            OutlinedButton(
              onClick = {
                if (localAab != null) onSaveExportFile(localAab)
                else onDownloadArtifact(job, "aab")
              },
              shape = RoundedCornerShape(10.dp),
            ) {
              Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text(if (localAab != null) "Save AAB (${formatByteSize(job.aabSizeBytes)})" else "Fetch AAB")
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = formatTimestamp(job.createdAt),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = { showLogs = !showLogs }) {
          Icon(Icons.Filled.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(if (showLogs) "Hide Logs" else "Build Logs")
        }
      }

      AnimatedVisibility(visible = showLogs && job.logs.isNotBlank()) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLowest,
        ) {
          Text(
            text = job.logs,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(max = 180.dp)
                .verticalScroll(rememberScrollState())
                .padding(10.dp),
          )
        }
      }
    }
  }
}
