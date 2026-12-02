package com.example.data.model

enum class FileCategory(
  val label: String,
  val badge: String,
  val defaultExtension: String,
  val targetSubdir: String,
) {
  HTML(
    label = "HTML",
    badge = "HTML",
    defaultExtension = "html",
    targetSubdir = "",
  ),
  CSS(
    label = "CSS",
    badge = "CSS",
    defaultExtension = "css",
    targetSubdir = "",
  ),
  JS(
    label = "JS",
    badge = "JS",
    defaultExtension = "js",
    targetSubdir = "",
  ),
  IMAGE(
    label = "Image",
    badge = "IMG",
    defaultExtension = "png",
    targetSubdir = "assets/images",
  ),
  MEDIA(
    label = "Media",
    badge = "MEDIA",
    defaultExtension = "mp4",
    targetSubdir = "assets/media",
  ),
  PDF(
    label = "PDF",
    badge = "PDF",
    defaultExtension = "pdf",
    targetSubdir = "assets/docs",
  );

  val isTextEditable: Boolean
    get() = this == HTML || this == CSS || this == JS

  companion object {
    fun fromFileName(name: String): FileCategory? {
      val ext = name.substringAfterLast('.', "").lowercase()
      return when (ext) {
        "html", "htm", "xhtml" -> HTML
        "css", "scss" -> CSS
        "js", "mjs", "json" -> JS
        "png", "jpg", "jpeg", "webp", "gif", "svg", "bmp", "ico" -> IMAGE
        "mp4", "webm", "mov", "mkv", "mp3", "wav", "ogg", "m4a", "aac" -> MEDIA
        "pdf" -> PDF
        else -> null
      }
    }

    fun fromFileNameOrDefault(name: String): FileCategory = fromFileName(name) ?: HTML
  }
}

enum class ProjectSortOption(val label: String) {
  LAST_MODIFIED("Last Modified"),
  NAME_ASC("Name (A–Z)"),
  CREATED_DESC("Newest Created"),
  CREATED_ASC("Oldest Created"),
}

data class ProjectFileItem(
  val name: String,
  val relativePath: String,
  val absolutePath: String,
  val category: FileCategory,
  val mimeTypeLabel: String,
  val sizeBytes: Long,
  val lastModified: Long,
)

data class ZipImportResult(
  val extractedCount: Int,
  val skippedUnsafeCount: Int,
  val totalBytes: Long,
)
