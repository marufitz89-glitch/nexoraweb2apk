import fs from 'node:fs';
import path from 'node:path';
import { detectImageExtension } from './securityValidator.mjs';

function escapeXml(str) {
  return String(str)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&apos;');
}

function escapeKotlinString(str) {
  return String(str)
    .replace(/\\/g, '\\\\')
    .replace(/"/g, '\\"')
    .replace(/\$/g, '\\$');
}

const DEFAULT_VECTOR_ICON_XML = `<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
  <path
      android:fillColor="#155EEF"
      android:pathData="M0,0h108v108h-108z"/>
  <path
      android:fillColor="#FFFFFF"
      android:pathData="M54,24a30,30 0 1,0 0,60a30,30 0 1,0 0,-60zM54,32a22,22 0 0,1 20.6,14h-41.2a22,22 0 0,1 20.6,-14zM32.2,54c0,-1.4 0.2,-2.7 0.5,-4h42.6c0.3,1.3 0.5,2.6 0.5,4s-0.2,2.7 -0.5,4H32.7c-0.3,-1.3 -0.5,-2.6 -0.5,-4zM54,76a22,22 0 0,1 -20.6,-14h41.2a22,22 0 0,1 -20.6,14z"/>
</vector>
`;

export function generateAndroidProject(jobDir, config, iconBuffer) {
  const pkgSegments = config.packageName.split('.');
  const kotlinSrcDir = path.join(jobDir, 'app', 'src', 'main', 'java', ...pkgSegments);
  const resDir = path.join(jobDir, 'app', 'src', 'main', 'res');
  const assetsDir = path.join(jobDir, 'app', 'src', 'main', 'assets');

  fs.mkdirSync(kotlinSrcDir, { recursive: true });
  fs.mkdirSync(path.join(resDir, 'values'), { recursive: true });
  fs.mkdirSync(path.join(resDir, 'drawable'), { recursive: true });
  fs.mkdirSync(path.join(resDir, 'mipmap-xxxhdpi'), { recursive: true });
  fs.mkdirSync(assetsDir, { recursive: true });

  // Fixed, audited Gradle build files (never overwritten by uploaded files)
  fs.writeFileSync(
    path.join(jobDir, 'settings.gradle.kts'),
    `pluginManagement {
  repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
  }
}
dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    mavenCentral()
  }
}
rootProject.name = "GeneratedWebApp"
include(":app")
`
  );

  fs.writeFileSync(
    path.join(jobDir, 'build.gradle.kts'),
    `plugins {
  id("com.android.application") version "8.7.3" apply false
  id("org.jetbrains.kotlin.android") version "2.1.0" apply false
}
`
  );

  fs.writeFileSync(
    path.join(jobDir, 'gradle.properties'),
    `org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
android.useAndroidX=true
kotlin.code.style=official
`
  );

  fs.writeFileSync(
    path.join(jobDir, 'app', 'build.gradle.kts'),
    `plugins {
  id("com.android.application")
  id("org.jetbrains.kotlin.android")
}

android {
  namespace = "${escapeKotlinString(config.packageName)}"
  compileSdk = 35

  defaultConfig {
    applicationId = "${escapeKotlinString(config.packageName)}"
    minSdk = 24
    targetSdk = 35
    versionCode = ${config.versionCode}
    versionName = "${escapeKotlinString(config.versionName)}"
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  kotlinOptions {
    jvmTarget = "17"
  }
}

dependencies {
  implementation("androidx.core:core-ktx:1.15.0")
  implementation("androidx.appcompat:appcompat:1.7.0")
  implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
}
`
  );

  fs.writeFileSync(
    path.join(jobDir, 'app', 'proguard-rules.pro'),
    `-keep class ${config.packageName}.MainActivity { *; }\n`
  );

  const orientationAttr =
    config.screenOrientation === 'portrait'
      ? 'android:screenOrientation="portrait"'
      : config.screenOrientation === 'landscape'
        ? 'android:screenOrientation="landscape"'
        : 'android:screenOrientation="unspecified"';

  const internetPerm = config.webViewSettings.internetPermission
    ? '  <uses-permission android:name="android.permission.INTERNET" />\n  <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />'
    : '';

  const iconExt = detectImageExtension(iconBuffer);
  let iconAttr = 'android:icon="@drawable/ic_launcher_default"';
  if (iconExt) {
    fs.writeFileSync(path.join(resDir, 'mipmap-xxxhdpi', `ic_launcher.${iconExt}`), iconBuffer);
    iconAttr = 'android:icon="@mipmap/ic_launcher"';
  } else {
    fs.writeFileSync(path.join(resDir, 'drawable', 'ic_launcher_default.xml'), DEFAULT_VECTOR_ICON_XML);
  }

  const allowCleartext =
    config.sourceMode === 'online_url' && /^http:\/\//i.test(config.websiteUrl || '');

  fs.writeFileSync(
    path.join(jobDir, 'app', 'src', 'main', 'AndroidManifest.xml'),
    `<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
${internetPerm}
  <application
      android:allowBackup="true"
      android:label="@string/app_name"
      ${iconAttr}
      android:supportsRtl="true"
      android:usesCleartextTraffic="${allowCleartext ? 'true' : 'false'}"
      android:theme="@style/Theme.GeneratedWebApp">
    <activity
        android:name=".MainActivity"
        android:exported="true"
        ${orientationAttr}
        android:configChanges="orientation|screenSize|keyboardHidden">
      <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.LAUNCHER" />
      </intent-filter>
    </activity>
  </application>
</manifest>
`
  );

  fs.writeFileSync(
    path.join(resDir, 'values', 'strings.xml'),
    `<resources>\n  <string name="app_name">${escapeXml(config.appName)}</string>\n</resources>\n`
  );

  fs.writeFileSync(
    path.join(resDir, 'values', 'themes.xml'),
    `<resources>
  <style name="Theme.GeneratedWebApp" parent="Theme.AppCompat.Light.${config.webViewSettings.hideTitleBar ? 'NoActionBar' : 'DarkActionBar'}">
    <item name="colorPrimary">${config.themeColorHex}</item>
    <item name="colorPrimaryDark">${config.statusBarColorHex}</item>
    <item name="colorAccent">${config.themeColorHex}</item>
  </style>
</resources>
`
  );

  const entryUrl =
    config.sourceMode === 'online_url' && config.websiteUrl
      ? config.websiteUrl
      : `file:///android_asset/${config.homepage}`;

  const wv = config.webViewSettings;

  fs.writeFileSync(
    path.join(kotlinSrcDir, 'MainActivity.kt'),
    `package ${config.packageName}

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout

class MainActivity : AppCompatActivity() {
  private lateinit var webView: WebView
  private val startUrl = "${escapeKotlinString(entryUrl)}"
  private val primaryHost = runCatching { Uri.parse(startUrl).host?.lowercase().orEmpty() }.getOrDefault("")

  @SuppressLint("SetJavaScriptEnabled")
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    @Suppress("DEPRECATION")
    window.statusBarColor = Color.parseColor("${config.statusBarColorHex}")

    val root = FrameLayout(this)
    val swipeRefresh = SwipeRefreshLayout(this).apply {
      isEnabled = ${wv.swipeRefresh}
    }

    webView = WebView(this).apply {
      settings.javaScriptEnabled = ${wv.javaScriptEnabled}
      settings.domStorageEnabled = ${wv.domStorageEnabled}
      settings.allowFileAccess = ${wv.fileAccessRestriction !== 'block_all_files'}
      settings.setSupportZoom(${wv.zoomSupport})
      settings.builtInZoomControls = ${wv.zoomSupport}
      settings.displayZoomControls = false
      settings.mediaPlaybackRequiresUserGesture = ${!wv.mediaAutoplay}
      settings.loadWithOverviewMode = true
      settings.useWideViewPort = true
      settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        settings.safeBrowsingEnabled = ${wv.safeBrowsingEnabled}
      }

      webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
          val uri = request?.url ?: return false
          val scheme = uri.scheme?.lowercase().orEmpty()
          if (scheme == "file" || scheme == "about" || scheme == "data") return false
          val navPolicy = "${wv.navigationRestriction}"
          if (navPolicy == "local_only") return true
          val host = uri.host?.lowercase().orEmpty()
          val sameHost = primaryHost.isNotBlank() && (host == primaryHost || host.endsWith(".$primaryHost"))
          if (navPolicy == "same_host" && !sameHost) {
            if ("${wv.externalLinksPolicy}" == "open_browser") {
              runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            }
            return true
          }
          if (!sameHost && primaryHost.isNotBlank()) {
            return handleExternal(uri)
          }
          return false
        }

        override fun onPageFinished(view: WebView?, url: String?) {
          swipeRefresh.isRefreshing = false
        }
      }
      webChromeClient = WebChromeClient()
    }

    swipeRefresh.setOnRefreshListener { webView.reload() }
    swipeRefresh.addView(webView)
    root.addView(swipeRefresh)

    if (${config.splashEnabled}) {
      val splashOverlay = LinearLayout(this).apply {
        setBackgroundColor(Color.parseColor("${config.splashBackgroundHex}"))
        gravity = android.view.Gravity.CENTER
        addView(TextView(context).apply {
          text = "${escapeKotlinString(config.appName)}"
          textSize = 24f
          setTextColor(Color.WHITE)
        })
      }
      root.addView(splashOverlay)
      splashOverlay.postDelayed({
        if (splashOverlay.parent == root) {
          root.removeView(splashOverlay)
        }
      }, ${config.splashDurationMs}L)
    }

    setContentView(root)
    applyFullscreenIfRequested()
    webView.loadUrl(startUrl)

    onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
      override fun handleOnBackPressed() {
        if (webView.canGoBack()) webView.goBack() else finish()
      }
    })
  }

  private fun handleExternal(uri: Uri): Boolean {
    return when ("${wv.externalLinksPolicy}") {
      "in_app" -> false
      "block" -> true
      else -> {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)) }
        true
      }
    }
  }

  private fun applyFullscreenIfRequested() {
    if (!${wv.fullscreenMode}) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      window.insetsController?.let {
        it.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
        it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      }
    } else {
      @Suppress("DEPRECATION")
      window.decorView.systemUiVisibility =
        View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }
  }
}
`
  );
}
