package com.example.data.service

import com.example.data.local.ProjectBuildConfigEntity

object BuildConfigValidator {
  private val packageRegex = Regex("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$")
  private val hexColorRegex = Regex("^#[0-9A-Fa-f]{6}$")
  private val dangerousExtensions =
    setOf("gradle", "kts", "jar", "dex", "so", "class", "sh", "bat", "cmd", "exe", "dll", "apk")
  private val dangerousFileNames =
    setOf("gradlew", "gradlew.bat", "settings.gradle", "settings.gradle.kts", "build.gradle", "build.gradle.kts")

  fun validatePackageName(pkg: String): String? {
    val clean = pkg.trim()
    if (clean.isEmpty()) return "Package name is required."
    if (clean.length > 128) return "Package name exceeds 128 characters."
    if (!packageRegex.matches(clean)) {
      return "Use lowercase dot-separated segments (e.g. com.company.myapp)."
    }
    if (clean.startsWith("android.") || clean.startsWith("com.android.") || clean.startsWith("java.")) {
      return "Reserved Android/Java package prefixes are not permitted."
    }
    return null
  }

  fun validateVersionName(versionName: String): String? {
    val clean = versionName.trim()
    if (clean.isEmpty()) return "Version name is required."
    if (clean.length > 32) return "Version name must be 32 characters or fewer."
    if (clean.any { it.isISOControl() }) return "Version name contains invalid characters."
    return null
  }

  fun validateVersionCode(versionCode: Int): String? =
    if (versionCode in 1..2_147_483_647) null
    else "Version code must be a positive integer."

  fun validateHexColor(hex: String, fieldLabel: String = "Color"): String? =
    if (hexColorRegex.matches(hex.trim())) null
    else "$fieldLabel must be a 6-digit hex color like #155EEF."

  fun validateAppName(name: String): String? {
    val clean = name.trim()
    if (clean.isEmpty()) return "Application name is required."
    if (clean.length > 30) return "Application name must be 30 characters or fewer."
    return null
  }

  fun validateWebsiteUrl(rawUrl: String): String? {
    val clean = rawUrl.trim()
    if (clean.isEmpty()) return "Website URL is required."
    val normalized =
      if (clean.startsWith("http://", ignoreCase = true) || clean.startsWith("https://", ignoreCase = true)) {
        clean
      } else {
        "https://$clean"
      }
    val host = normalized.substringAfter("://").substringBefore('/').substringBefore(':').trim()
    if (host.isEmpty() || !host.contains('.') && !host.equals("localhost", ignoreCase = true)) {
      return "Enter a valid http:// or https:// website URL."
    }
    return null
  }

  fun sanitizeHomepageRelativePath(path: String): String {
    val normalized = path.replace('\\', '/').trim().trimStart('/')
    if (normalized.isBlank() || normalized.contains("..")) return "index.html"
    return normalized
  }

  fun isDangerousBuildEntry(relativePath: String): Boolean {
    val clean = relativePath.replace('\\', '/').trim().lowercase()
    if (clean.contains("..")) return true
    val fileName = clean.substringAfterLast('/')
    if (fileName in dangerousFileNames) return true
    val ext = fileName.substringAfterLast('.', "")
    return ext in dangerousExtensions
  }

  fun validateBuildConfig(config: ProjectBuildConfigEntity): List<String> {
    val errors = mutableListOf<String>()
    validateAppName(config.appName)?.let { errors.add(it) }
    validatePackageName(config.packageName)?.let { errors.add(it) }
    validateVersionName(config.versionName)?.let { errors.add(it) }
    validateVersionCode(config.versionCode)?.let { errors.add(it) }
    validateHexColor(config.themeColorHex, "Theme color")?.let { errors.add(it) }
    validateHexColor(config.statusBarColorHex, "Status bar color")?.let { errors.add(it) }
    if (config.splashEnabled) {
      validateHexColor(config.splashBackgroundHex, "Splash color")?.let { errors.add(it) }
    }
    return errors
  }
}
