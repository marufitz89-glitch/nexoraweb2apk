package com.example.data.model

enum class BaseTemplate(
  val id: String,
  val title: String,
  val subtitle: String,
  val description: String,
) {
  STANDARD_WEBVIEW(
    id = "standard_webview",
    title = "Standard WebView",
    subtitle = "Clean App Shell",
    description = "Responsive WebView with pull-to-refresh, progress bar, and back navigation.",
  ),
  FULLSCREEN_KIOSK(
    id = "fullscreen_kiosk",
    title = "Full-Screen Kiosk",
    subtitle = "Immersive Edge-to-Edge",
    description = "Hides browser chrome for SaaS dashboards, web games, and digital signage.",
  ),
  DRAWER_PORTAL(
    id = "drawer_portal",
    title = "Navigation Drawer",
    subtitle = "Native M3 Sidebar",
    description = "Pairs a native Material 3 side drawer with quick-jump web routes.",
  ),
  IMAGE_GALLERY(
    id = "image_gallery",
    title = "Image Gallery",
    subtitle = "Offline Media Grid",
    description = "Packages imported photos into a responsive offline HTML5 lightbox gallery.",
  );

  companion object {
    fun fromId(id: String): BaseTemplate = entries.find { it.id == id } ?: STANDARD_WEBVIEW
  }
}

enum class ExportFormat(
  val id: String,
  val label: String,
  val extension: String,
  val mimeType: String,
  val description: String,
) {
  ANDROID_ZIP(
    id = "android_zip",
    label = "Android Source Bundle (.zip)",
    extension = "zip",
    mimeType = "application/zip",
    description = "Complete Gradle + Kotlin WebView project source ready for Android Studio.",
  ),
  OFFLINE_HTML(
    id = "offline_html",
    label = "Offline Web Archive (.html)",
    extension = "html",
    mimeType = "text/html",
    description = "Standalone offline HTML5 snapshot or generated Image Gallery bundle.",
  ),
  PROJECT_JSON(
    id = "project_json",
    label = "Project Config (.json)",
    extension = "json",
    mimeType = "application/json",
    description = "Portable Web2APK Pro manifest, headers, and signing metadata.",
  );

  companion object {
    fun fromId(id: String): ExportFormat = entries.find { it.id == id } ?: ANDROID_ZIP
  }
}

enum class AppIconPreset(
  val id: String,
  val label: String,
  val accentColorHex: Long,
) {
  COBALT_GLOBE("cobalt_globe", "Cobalt Web", 0xFF155EEF),
  CYAN_ROCKET("cyan_rocket", "Launch Pro", 0xFF0284C7),
  INDIGO_CODE("indigo_code", "Dev Shell", 0xFF4F46E5),
  EMERALD_STORE("emerald_store", "Commerce", 0xFF059669),
  AMBER_MEDIA("amber_media", "Gallery", 0xFFD97706),
  SLATE_PORTAL("slate_portal", "Enterprise", 0xFF334155);

  companion object {
    fun fromId(id: String): AppIconPreset = entries.find { it.id == id } ?: COBALT_GLOBE
  }
}

data class ImportedAsset(
  val name: String,
  val localPath: String,
  val sizeBytes: Long,
  val mimeType: String,
)

data class UrlProbeResult(
  val requestedUrl: String,
  val finalUrl: String,
  val statusCode: Int,
  val statusMessage: String,
  val latencyMs: Long,
  val isHttps: Boolean,
  val pageTitle: String,
  val metaDescription: String,
  val hasViewportMeta: Boolean,
  val hasWebManifest: Boolean,
  val serverHeader: String,
  val contentType: String,
  val headers: Map<String, String>,
  val htmlSnippet: String,
  val isSuccess: Boolean,
  val errorMessage: String? = null,
)

data class SigningKeyConfig(
  val mode: String = "Debug Keystore",
  val alias: String = "web2apk-upload",
  val organization: String = "Web2APK Studio",
  val sha256Fingerprint: String = "A4:9F:3B:71:E2:08:4C:5D:88:1A:B2:90:C4:7E:31:55",
)

data class DeviceWebEngineInfo(
  val appPackageName: String,
  val appVersionName: String,
  val appVersionCode: Long,
  val minSdk: Int,
  val targetSdk: Int,
  val webViewPackageName: String,
  val webViewVersionName: String,
  val browserHandlers: List<BrowserHandlerInfo>,
)

data class BrowserHandlerInfo(
  val appLabel: String,
  val packageName: String,
  val isDefault: Boolean,
)
