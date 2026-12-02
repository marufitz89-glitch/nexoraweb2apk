package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.local.ProjectBuildConfigEntity
import com.example.data.local.ProjectEntity
import com.example.data.model.BaseTemplate
import com.example.data.model.ExternalLinksPolicy
import com.example.data.model.FileAccessPolicy
import com.example.data.model.Html2ApkSourceMode
import com.example.data.model.NavigationRestrictionPolicy
import com.example.ui.components.StatusPill
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PreviewWebViewScreen(
  projectId: String,
  preferWorkspace: Boolean = false,
  loadProject: suspend (String) -> ProjectEntity?,
  loadBuildConfig: suspend (String) -> ProjectBuildConfigEntity? = { null },
  getWorkspaceEntryHtml: (String, String) -> File,
  onBackClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current

  var project by remember { mutableStateOf<ProjectEntity?>(null) }
  var buildConfig by remember { mutableStateOf<ProjectBuildConfigEntity?>(null) }
  var progress by remember { mutableIntStateOf(0) }
  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var loadOffline by remember { mutableStateOf(preferWorkspace) }
  var jsEnabled by remember { mutableStateOf(true) }
  var zoomPercent by remember { mutableIntStateOf(100) }
  var isFullscreen by remember { mutableStateOf(false) }
  var rendererCrashed by remember { mutableStateOf(false) }
  var webErrorMessage by remember { mutableStateOf<String?>(null) }
  var webViewGeneration by remember { mutableIntStateOf(0) }
  var lastRequestedUrl by remember { mutableStateOf<String?>(null) }

  BackHandler(enabled = isFullscreen) {
    isFullscreen = false
  }

  LaunchedEffect(projectId) {
    val loaded = loadProject(projectId)
    val cfg = loadBuildConfig(projectId)
    project = loaded
    buildConfig = cfg
    if (cfg != null) {
      jsEnabled = cfg.javaScriptEnabled
      isFullscreen = cfg.fullscreenMode
    }
    if (loaded != null) {
      val homepage = cfg?.homepageRelativePath ?: "index.html"
      val workspaceHtmlExists = getWorkspaceEntryHtml(projectId, homepage).exists()
      val snapExists = loaded.snapshotPath?.let { File(it).exists() } == true
      val cfgWantsOffline =
        cfg?.sourceMode == Html2ApkSourceMode.LOCAL_HTML.id ||
          cfg?.sourceMode == Html2ApkSourceMode.OFFLINE_HTML_URL.id
      loadOffline =
        (preferWorkspace && workspaceHtmlExists) ||
          (cfgWantsOffline && workspaceHtmlExists) ||
          ((loaded.templateId == BaseTemplate.IMAGE_GALLERY.id || loaded.websiteUrl.isBlank()) &&
            (workspaceHtmlExists || snapExists))
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      webViewRef?.let { wv ->
        wv.stopLoading()
        wv.webChromeClient = null
        wv.destroy()
      }
      webViewRef = null
    }
  }

  val homepagePath = buildConfig?.homepageRelativePath ?: "index.html"
  val targetUrl =
    remember(project, buildConfig, loadOffline, homepagePath) {
      val p = project ?: return@remember "about:blank"
      val workspaceFile = getWorkspaceEntryHtml(p.id, homepagePath)
      val snapFile = p.snapshotPath?.let(::File)
      when {
        (loadOffline || p.websiteUrl.isBlank()) && workspaceFile.exists() ->
          "file://${workspaceFile.absolutePath}"
        (loadOffline || p.websiteUrl.isBlank()) && snapFile != null && snapFile.exists() ->
          "file://${snapFile.absolutePath}"
        else -> p.websiteUrl.ifBlank { "about:blank" }
      }
    }

  val primaryHost =
    remember(project?.websiteUrl) {
      runCatching { Uri.parse(project?.websiteUrl.orEmpty()).host?.lowercase().orEmpty() }
        .getOrDefault("")
    }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      if (!isFullscreen) {
        TopAppBar(
          title = {
            Column {
              Text(
                text = buildConfig?.appName?.ifBlank { null } ?: project?.name ?: "WebView Preview",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text =
                  if (loadOffline) "Local: $homepagePath"
                  else project?.websiteUrl.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          },
          navigationIcon = {
            IconButton(onClick = onBackClick) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close preview")
            }
          },
          actions = {
            val hasLocal =
              getWorkspaceEntryHtml(projectId, homepagePath).exists() ||
                project?.snapshotPath?.let { File(it).exists() } == true
            if (hasLocal && !project?.websiteUrl.isNullOrBlank()) {
              IconButton(
                onClick = {
                  rendererCrashed = false
                  webErrorMessage = null
                  loadOffline = !loadOffline
                },
                modifier = Modifier.testTag("preview_toggle_source_button"),
              ) {
                Icon(
                  imageVector = if (loadOffline) Icons.Filled.Language else Icons.Filled.CloudOff,
                  contentDescription =
                    if (loadOffline) "Switch to live URL" else "Switch to local workspace",
                )
              }
            }
            IconButton(
              onClick = { isFullscreen = !isFullscreen },
              modifier = Modifier.testTag("preview_fullscreen_button"),
            ) {
              Icon(Icons.Filled.Fullscreen, contentDescription = "Fullscreen preview")
            }
            IconButton(
              onClick = {
                webErrorMessage = null
                if (rendererCrashed) {
                  rendererCrashed = false
                  lastRequestedUrl = null
                  webViewGeneration++
                } else {
                  webViewRef?.reload()
                }
              },
              modifier = Modifier.testTag("preview_refresh_button"),
            ) {
              Icon(Icons.Filled.Refresh, contentDescription = "Reload page")
            }
          },
        )
      }
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding),
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        if (progress in 1..99 && !rendererCrashed) {
          LinearProgressIndicator(
            progress = { progress / 100f },
            modifier = Modifier.fillMaxWidth(),
          )
        }

        val currentProject = project
        if (currentProject == null) {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Loading WebView runtime...")
          }
        } else {
          if (!isFullscreen) {
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 6.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              StatusPill(
                text = if (loadOffline) "Local HTML" else "Live Network",
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
              )

              FilterChip(
                selected = jsEnabled,
                onClick = {
                  jsEnabled = !jsEnabled
                  webViewRef?.settings?.javaScriptEnabled = jsEnabled
                  webErrorMessage = null
                  webViewRef?.reload()
                },
                label = { Text(if (jsEnabled) "JS On" else "JS Off") },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Filled.Code,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                },
                modifier = Modifier.testTag("preview_js_toggle"),
              )

              Spacer(modifier = Modifier.weight(1f))

              Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                  onClick = {
                    zoomPercent = (zoomPercent - 15).coerceAtLeast(55)
                    webViewRef?.settings?.textZoom = zoomPercent
                  },
                  modifier = Modifier.size(36.dp).testTag("preview_zoom_out_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.ZoomOut,
                    contentDescription = "Zoom out",
                    modifier = Modifier.size(18.dp),
                  )
                }
                Text(
                  text = "$zoomPercent%",
                  style = MaterialTheme.typography.labelMedium,
                )
                IconButton(
                  onClick = {
                    zoomPercent = (zoomPercent + 15).coerceAtMost(200)
                    webViewRef?.settings?.textZoom = zoomPercent
                  },
                  modifier = Modifier.size(36.dp).testTag("preview_zoom_in_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.ZoomIn,
                    contentDescription = "Zoom in",
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }

          if (rendererCrashed || webErrorMessage != null) {
            Box(
              modifier = Modifier.fillMaxSize().padding(24.dp),
              contentAlignment = Alignment.Center,
            ) {
              Card(
                colors =
                  CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                  ),
              ) {
                Column(
                  modifier = Modifier.padding(24.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                  )
                  Text(
                    text = if (rendererCrashed) "WebView Renderer Restarted" else "Preview Load Error",
                    style = MaterialTheme.typography.titleMedium,
                  )
                  Text(
                    text =
                      if (rendererCrashed) {
                        "The embedded Chromium renderer exited cleanly. Tap below to reload the preview."
                      } else {
                        webErrorMessage.orEmpty()
                      },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Spacer(modifier = Modifier.height(4.dp))
                  Button(
                    onClick = {
                      webErrorMessage = null
                      if (rendererCrashed) {
                        rendererCrashed = false
                        lastRequestedUrl = null
                        webViewGeneration++
                      } else {
                        webViewRef?.reload()
                      }
                    }
                  ) {
                    Text("Reload Preview")
                  }
                }
              }
            }
          } else {
            val cfg = buildConfig
            key(webViewGeneration) {
              AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                  WebView(ctx).apply {
                    applyPreviewWebSettings(
                      webView = this,
                      cfg = cfg,
                      jsEnabled = jsEnabled,
                      zoomPercent = zoomPercent,
                    )
                    webViewClient =
                      object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                          view: WebView?,
                          request: WebResourceRequest?,
                        ): Boolean {
                          val uri = request?.url ?: return false
                          val scheme = uri.scheme?.lowercase().orEmpty()
                          if (scheme == "file" || scheme == "about" || scheme == "data") {
                            return false
                          }
                          val navPolicy =
                            NavigationRestrictionPolicy.fromId(
                              cfg?.navigationRestriction ?: NavigationRestrictionPolicy.UNRESTRICTED.id
                            )
                          if (navPolicy == NavigationRestrictionPolicy.LOCAL_ASSETS_ONLY) {
                            return true
                          }
                          val targetHost = uri.host?.lowercase().orEmpty()
                          val isSameHost =
                            primaryHost.isNotBlank() &&
                              (targetHost == primaryHost || targetHost.endsWith(".$primaryHost"))
                          if (navPolicy == NavigationRestrictionPolicy.SAME_HOST_ONLY && !isSameHost) {
                            return handleExternalNavigation(ctx, uri, cfg)
                          }
                          val externalPolicy =
                            ExternalLinksPolicy.fromId(
                              cfg?.externalLinksPolicy ?: ExternalLinksPolicy.OPEN_BROWSER.id
                            )
                          return if (!isSameHost && primaryHost.isNotBlank() && !loadOffline) {
                            when (externalPolicy) {
                              ExternalLinksPolicy.IN_APP -> false
                              ExternalLinksPolicy.BLOCK -> true
                              ExternalLinksPolicy.OPEN_BROWSER -> handleExternalNavigation(ctx, uri, cfg)
                            }
                          } else {
                            false
                          }
                        }

                        override fun onReceivedError(
                          view: WebView?,
                          request: WebResourceRequest?,
                          error: WebResourceError?,
                        ) {
                          if (request?.isForMainFrame == true) {
                            webErrorMessage =
                              error?.description?.toString() ?: "Unable to load preview URL."
                          }
                        }

                        override fun onReceivedHttpError(
                          view: WebView?,
                          request: WebResourceRequest?,
                          errorResponse: WebResourceResponse?,
                        ) {
                          if (request?.isForMainFrame == true && (errorResponse?.statusCode ?: 0) >= 400) {
                            webErrorMessage =
                              "HTTP ${errorResponse?.statusCode}: ${errorResponse?.reasonPhrase ?: "Page error"}"
                          }
                        }

                        override fun onRenderProcessGone(
                          view: WebView?,
                          detail: RenderProcessGoneDetail?,
                        ): Boolean {
                          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            view?.stopLoading()
                            view?.destroy()
                          }
                          if (webViewRef == view) {
                            webViewRef = null
                          }
                          rendererCrashed = true
                          return true
                        }
                      }
                    webChromeClient =
                      object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                          progress = newProgress
                        }
                      }
                    webViewRef = this
                    lastRequestedUrl = targetUrl
                    loadUrl(targetUrl)
                  }
                },
                update = { webView ->
                  applyPreviewWebSettings(
                    webView = webView,
                    cfg = cfg,
                    jsEnabled = jsEnabled,
                    zoomPercent = zoomPercent,
                  )
                  if (lastRequestedUrl != targetUrl && targetUrl != "about:blank") {
                    lastRequestedUrl = targetUrl
                    webErrorMessage = null
                    webView.loadUrl(targetUrl)
                  }
                },
                onRelease = { webView ->
                  webView.stopLoading()
                  webView.webChromeClient = null
                  webView.destroy()
                  if (webViewRef == webView) {
                    webViewRef = null
                  }
                },
              )
            }
          }
        }
      }

      if (isFullscreen) {
        Surface(
          modifier =
            Modifier
              .align(Alignment.TopEnd)
              .padding(14.dp),
          shape = RoundedCornerShape(24.dp),
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
          tonalElevation = 4.dp,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            FilledTonalIconButton(
              onClick = { webViewRef?.reload() },
              modifier = Modifier.size(36.dp),
            ) {
              Icon(Icons.Filled.Refresh, contentDescription = "Reload", modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(4.dp))
            FilledTonalIconButton(
              onClick = { isFullscreen = false },
              modifier = Modifier.size(36.dp).testTag("exit_fullscreen_preview_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.FullscreenExit,
                contentDescription = "Exit fullscreen",
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
    }
  }
}

@SuppressLint("SetJavaScriptEnabled")
private fun applyPreviewWebSettings(
  webView: WebView,
  cfg: ProjectBuildConfigEntity?,
  jsEnabled: Boolean,
  zoomPercent: Int,
) {
  webView.settings.apply {
    javaScriptEnabled = jsEnabled
    domStorageEnabled = cfg?.domStorageEnabled ?: true
    val filePolicy =
      FileAccessPolicy.fromId(cfg?.fileAccessRestriction ?: FileAccessPolicy.APP_ASSETS_ONLY.id)
    allowFileAccess = filePolicy != FileAccessPolicy.BLOCK_ALL_FILES
    val allowZoom = cfg?.zoomSupport ?: true
    setSupportZoom(allowZoom)
    builtInZoomControls = allowZoom
    displayZoomControls = false
    textZoom = zoomPercent
    mediaPlaybackRequiresUserGesture = !(cfg?.mediaAutoplay ?: false)
    loadWithOverviewMode = true
    useWideViewPort = true
    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      safeBrowsingEnabled = cfg?.safeBrowsingEnabled ?: true
    }
  }
}

private fun handleExternalNavigation(
  context: android.content.Context,
  uri: Uri,
  cfg: ProjectBuildConfigEntity?,
): Boolean {
  val policy =
    ExternalLinksPolicy.fromId(cfg?.externalLinksPolicy ?: ExternalLinksPolicy.OPEN_BROWSER.id)
  if (policy == ExternalLinksPolicy.OPEN_BROWSER) {
    runCatching {
      context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    }
  }
  return policy != ExternalLinksPolicy.IN_APP
}
