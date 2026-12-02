package com.example.data.model

enum class Html2ApkSourceMode(val id: String, val label: String, val description: String) {
  LOCAL_HTML(
    id = "local_html",
    label = "Local HTML Workspace",
    description = "Packages your project's HTML, CSS, JS, and media assets directly inside the app.",
  ),
  ONLINE_URL(
    id = "online_url",
    label = "Online Website URL",
    description = "Loads the live HTTPS website URL inside the configured Android WebView.",
  ),
  OFFLINE_HTML_URL(
    id = "offline_html_url",
    label = "Offline Imported Website",
    description = "Imports website HTML & permitted assets locally for offline-first WebView execution.",
  );

  companion object {
    fun fromId(id: String): Html2ApkSourceMode = entries.find { it.id == id } ?: LOCAL_HTML
  }
}

enum class ScreenOrientationOption(val id: String, val label: String, val manifestValue: String) {
  AUTO("auto", "Auto (Sensor)", "unspecified"),
  PORTRAIT("portrait", "Portrait", "portrait"),
  LANDSCAPE("landscape", "Landscape", "landscape");

  companion object {
    fun fromId(id: String): ScreenOrientationOption = entries.find { it.id == id } ?: AUTO
  }
}

enum class ExternalLinksPolicy(val id: String, val label: String) {
  OPEN_BROWSER("open_browser", "Open in External Browser"),
  IN_APP("in_app", "Open Inside WebView"),
  BLOCK("block", "Block External Links");

  companion object {
    fun fromId(id: String): ExternalLinksPolicy = entries.find { it.id == id } ?: OPEN_BROWSER
  }
}

enum class NavigationRestrictionPolicy(val id: String, val label: String) {
  UNRESTRICTED("unrestricted", "Allow All Permitted Hosts"),
  SAME_HOST_ONLY("same_host", "Restrict to Primary Domain"),
  LOCAL_ASSETS_ONLY("local_only", "Local Workspace Only");

  companion object {
    fun fromId(id: String): NavigationRestrictionPolicy =
      entries.find { it.id == id } ?: UNRESTRICTED
  }
}

enum class FileAccessPolicy(val id: String, val label: String) {
  APP_ASSETS_ONLY("app_assets_only", "App Assets Only (Strict)"),
  ALLOW_LOCAL_FILES("allow_local_files", "Allow Local File URIs"),
  BLOCK_ALL_FILES("block_all_files", "Disable All File Access");

  companion object {
    fun fromId(id: String): FileAccessPolicy = entries.find { it.id == id } ?: APP_ASSETS_ONLY
  }
}

enum class RemoteBuildTarget(val id: String, val label: String) {
  APK("apk", "APK"),
  AAB("aab", "AAB"),
  BOTH("both", "APK + AAB");

  companion object {
    fun fromId(id: String): RemoteBuildTarget = entries.find { it.id == id } ?: APK
  }
}

enum class RemoteBuildVariant(val id: String, val label: String, val description: String) {
  DEBUG("debug", "Debug Build", "Signed with ephemeral debug key for local testing"),
  RELEASE("release", "Release Build", "Minified/optimized release without upload signature"),
  SIGNED_RELEASE("signed_release", "Signed Release", "Signed securely on the worker using server keystore");

  companion object {
    fun fromId(id: String): RemoteBuildVariant = entries.find { it.id == id } ?: DEBUG
  }
}

enum class RemoteBuildStatus(val id: String, val label: String) {
  QUEUED("queued", "Queued"),
  PREPARING("preparing", "Preparing Workspace"),
  COMPILING("compiling", "Compiling Gradle"),
  SIGNING("signing", "Signing Artifact"),
  SUCCEEDED("succeeded", "Build Succeeded"),
  FAILED("failed", "Build Failed");

  val isTerminal: Boolean
    get() = this == SUCCEEDED || this == FAILED

  companion object {
    fun fromId(id: String): RemoteBuildStatus =
      entries.find { it.id.equals(id, ignoreCase = true) } ?: QUEUED
  }
}

enum class BackendConnectionState {
  UNKNOWN,
  CHECKING,
  CONNECTED,
  NOT_CONNECTED,
  UNAUTHORIZED,
}

data class UrlImportProgress(
  val stage: String = "",
  val completedItems: Int = 0,
  val totalItems: Int = 0,
  val isRunning: Boolean = false,
  val errorMessage: String? = null,
)

data class FolderImportResult(
  val importedCount: Int,
  val skippedUnsafeCount: Int,
  val totalBytes: Long,
)
