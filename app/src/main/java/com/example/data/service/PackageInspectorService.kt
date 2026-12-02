package com.example.data.service

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.webkit.WebView
import com.example.data.model.BrowserHandlerInfo
import com.example.data.model.DeviceWebEngineInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PackageInspectorService(private val context: Context) {
  suspend fun inspectDeviceWebEngine(): DeviceWebEngineInfo =
    withContext(Dispatchers.IO) {
      val pm = context.packageManager
      val selfInfo =
        runCatching {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
          } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, 0)
          }
        }.getOrNull()

      val versionCode =
        if (selfInfo == null) {
          1L
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          selfInfo.longVersionCode
        } else {
          @Suppress("DEPRECATION")
          selfInfo.versionCode.toLong()
        }

      val webViewPkg =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          WebView.getCurrentWebViewPackage()
        } else {
          null
        }

      val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))
      val defaultResolved =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.resolveActivity(browserIntent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        } else {
          @Suppress("DEPRECATION")
          pm.resolveActivity(browserIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }?.activityInfo?.packageName

      val handlers =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.queryIntentActivities(
            browserIntent,
            PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()),
          )
        } else {
          @Suppress("DEPRECATION")
          pm.queryIntentActivities(browserIntent, PackageManager.MATCH_ALL)
        }.map { info ->
          val pkg = info.activityInfo.packageName
          BrowserHandlerInfo(
            appLabel = info.loadLabel(pm).toString(),
            packageName = pkg,
            isDefault = pkg == defaultResolved,
          )
        }.distinctBy { it.packageName }

      DeviceWebEngineInfo(
        appPackageName = context.packageName,
        appVersionName = selfInfo?.versionName ?: "1.0",
        appVersionCode = versionCode,
        minSdk = context.applicationInfo.minSdkVersion,
        targetSdk = context.applicationInfo.targetSdkVersion,
        webViewPackageName = webViewPkg?.packageName ?: "com.google.android.webview",
        webViewVersionName = webViewPkg?.versionName ?: "System Default",
        browserHandlers = handlers,
      )
    }
}
