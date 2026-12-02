package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "project_build_configs")
data class ProjectBuildConfigEntity(
  @PrimaryKey val projectId: String,
  // App Configuration
  val appName: String,
  val packageName: String,
  val versionName: String = "1.0.0",
  val versionCode: Int = 1,
  val splashEnabled: Boolean = true,
  val splashDurationMs: Int = 1200,
  val splashBackgroundHex: String = "#155EEF",
  val themeColorHex: String = "#155EEF",
  val statusBarColorHex: String = "#0F46B5",
  val screenOrientation: String = "auto",
  val homepageRelativePath: String = "index.html",
  val sourceMode: String = "local_html",
  // WebView Settings
  val javaScriptEnabled: Boolean = true,
  val domStorageEnabled: Boolean = true,
  val fullscreenMode: Boolean = false,
  val hideTitleBar: Boolean = true,
  val zoomSupport: Boolean = true,
  val mediaAutoplay: Boolean = false,
  val swipeRefresh: Boolean = true,
  val externalLinksPolicy: String = "open_browser",
  val internetPermission: Boolean = true,
  val safeBrowsingEnabled: Boolean = true,
  val navigationRestriction: String = "unrestricted",
  val fileAccessRestriction: String = "app_assets_only",
  val updatedAt: Long = System.currentTimeMillis(),
) {
  companion object {
    fun defaultForProject(project: ProjectEntity): ProjectBuildConfigEntity =
      ProjectBuildConfigEntity(
        projectId = project.id,
        appName = project.name,
        packageName = project.packageName,
        sourceMode =
          if (project.websiteUrl.isNotBlank() && !project.offlineSnapshotEnabled) "online_url"
          else "local_html",
        fullscreenMode = project.templateId == "fullscreen_kiosk",
        updatedAt = project.updatedAt,
      )
  }
}
