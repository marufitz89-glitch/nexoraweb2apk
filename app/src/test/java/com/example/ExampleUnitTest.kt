package com.example

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.data.local.BuildArtifactEntity
import com.example.data.local.ProjectBuildConfigEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.RemoteBuildJobEntity
import com.example.data.local.Web2ApkDao
import com.example.data.model.BackendConnectionState
import com.example.data.model.BaseTemplate
import com.example.data.model.ExportFormat
import com.example.data.model.FileCategory
import com.example.data.model.Html2ApkSourceMode
import com.example.data.model.RemoteBuildStatus
import com.example.data.model.RemoteBuildTarget
import com.example.data.model.RemoteBuildVariant
import com.example.data.service.BuildBackendClient
import com.example.data.service.BuildConfigValidator
import com.example.data.service.ProjectFileManager
import com.example.data.service.UrlInspectorService
import com.example.data.service.UrlWebsiteImporterService
import com.example.ui.editor.CodeFormattingAndIndent
import com.example.ui.editor.CodeSyntaxHighlighter
import com.example.ui.editor.DarkEditorTheme
import com.example.ui.editor.EditorTabState
import com.example.ui.editor.LightEditorTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class ExampleUnitTest {

  private fun newSampleProject(id: String = "proj1", name: String = "Demo Portal"): ProjectEntity {
    val now = System.currentTimeMillis()
    return ProjectEntity(
      id = id,
      name = name,
      packageName = "com.web2apk.demoportal",
      websiteUrl = "https://example.com",
      templateId = BaseTemplate.STANDARD_WEBVIEW.id,
      iconPresetId = "cobalt_globe",
      customIconPath = null,
      offlineSnapshotEnabled = true,
      snapshotPath = null,
      snapshotSizeBytes = 0L,
      importedAssetsSerialized = "",
      lastCheckStatusCode = 200,
      lastCheckLatencyMs = 42L,
      createdAt = now,
      updatedAt = now,
    )
  }

  @Test
  fun `normalize url prepends https when missing`() {
    val service = UrlInspectorService()
    assertEquals("https://example.com", service.normalizeUrl("example.com"))
    assertEquals("http://localhost:8080", service.normalizeUrl("http://localhost:8080"))
    assertEquals("", service.normalizeUrl("   "))
  }

  @Test
  fun `template and export format lookup defaults safely`() {
    assertEquals(BaseTemplate.IMAGE_GALLERY, BaseTemplate.fromId("image_gallery"))
    assertEquals(BaseTemplate.STANDARD_WEBVIEW, BaseTemplate.fromId("unknown"))
    assertEquals(ExportFormat.ANDROID_ZIP, ExportFormat.fromId("android_zip"))
    assertEquals(ExportFormat.OFFLINE_HTML, ExportFormat.fromId("offline_html"))
  }

  @Test
  fun `workspace initialization creates required structure`() = runTest {
    val root = Files.createTempDirectory("web2apk_test_init").toFile()
    try {
      val manager = ProjectFileManager(File(root, "files"), File(root, "cache"), null)
      val project = newSampleProject()

      val files = manager.listWorkspaceFiles(project)
      val names = files.map { it.relativePath }.toSet()

      assertTrue(names.contains("index.html"))
      assertTrue(names.contains("style.css"))
      assertTrue(names.contains("app.js"))

      val workspaceDir = manager.getWorkspaceDir(project.id)
      assertTrue(File(workspaceDir, "assets/images").isDirectory)
      assertTrue(File(workspaceDir, "assets/media").isDirectory)
    } finally {
      root.deleteRecursively()
    }
  }

  @Test
  fun `file crud operations create read autosave rename and delete safely`() = runTest {
    val root = Files.createTempDirectory("web2apk_test_file_crud").toFile()
    try {
      val manager = ProjectFileManager(File(root, "files"), File(root, "cache"), null)
      val project = newSampleProject()
      manager.ensureWorkspaceInitialized(project)

      // 1. Create new HTML file
      val created = manager.createNewFile(project, FileCategory.HTML, "about").getOrThrow()
      assertEquals("about.html", created.name)
      assertEquals(FileCategory.HTML, created.category)

      // 2. Write & read back (auto-save simulation)
      val updatedHtml = "<html><body><h1>Updated About</h1></body></html>"
      val newSize = manager.writeFileText(project.id, created.relativePath, updatedHtml).getOrThrow()
      assertTrue(newSize > 0L)
      assertEquals(updatedHtml, manager.readFileText(project.id, created.relativePath).getOrThrow())

      // 3. Rename file
      val renamed = manager.renameFile(project.id, created.relativePath, "info.html").getOrThrow()
      assertEquals("info.html", renamed.name)
      assertFalse(File(manager.getWorkspaceDir(project.id), "about.html").exists())
      assertTrue(File(manager.getWorkspaceDir(project.id), "info.html").exists())

      // 4. Delete file without deleting other project files
      manager.deleteFile(project.id, renamed.relativePath).getOrThrow()
      assertFalse(File(manager.getWorkspaceDir(project.id), "info.html").exists())
      assertTrue(File(manager.getWorkspaceDir(project.id), "index.html").exists())
    } finally {
      root.deleteRecursively()
    }
  }

  @Test
  fun `zip export and safe zip extraction block zip slip traversal`() = runTest {
    val root = Files.createTempDirectory("web2apk_test_zip").toFile()
    try {
      val manager = ProjectFileManager(File(root, "files"), File(root, "cache"), null)
      val project = newSampleProject("projzip", "Zip App")
      manager.ensureWorkspaceInitialized(project)
      manager.createNewFile(project, FileCategory.CSS, "theme.css", "body { color: #155eef; }").getOrThrow()

      // Export project as ZIP
      val exportedZip = manager.createProjectExportZip(project).getOrThrow()
      assertTrue(exportedZip.exists() && exportedZip.length() > 0L)
      ZipFile(exportedZip).use { zf ->
        assertNotNull(zf.getEntry("index.html"))
        assertNotNull(zf.getEntry("style.css"))
        assertNotNull(zf.getEntry("app.js"))
        assertNotNull(zf.getEntry("theme.css"))
        assertNotNull(zf.getEntry("web2apk-metadata.json"))
      }

      // Build malicious ZIP with Zip Slip entry + legitimate entry
      val zipBytes = ByteArrayOutputStream().use { baos ->
        ZipOutputStream(baos).use { zos ->
          zos.putNextEntry(ZipEntry("../../escaped.txt"))
          zos.write("malicious".toByteArray())
          zos.closeEntry()

          zos.putNextEntry(ZipEntry("banner.png"))
          zos.write(byteArrayOf(1, 2, 3, 4))
          zos.closeEntry()
        }
        baos.toByteArray()
      }

      val targetProject = newSampleProject("projimport", "Import Target")
      val importResult =
        manager.extractZipInputStreamSafely(targetProject, ByteArrayInputStream(zipBytes))

      assertEquals(1, importResult.extractedCount)
      assertEquals(1, importResult.skippedUnsafeCount)
      assertFalse(File(root, "escaped.txt").exists())
      assertTrue(File(manager.getWorkspaceDir(targetProject.id), "assets/images/banner.png").exists())
    } finally {
      root.deleteRecursively()
    }
  }

  @Test
  fun `project duplicate and delete preserve unrelated project files`() = runTest {
    val root = Files.createTempDirectory("web2apk_test_dup_del").toFile()
    try {
      val manager = ProjectFileManager(File(root, "files"), File(root, "cache"), null)
      val dao = InMemoryWeb2ApkDao()

      val p1 = newSampleProject("p1", "Alpha App")
      val p2 = newSampleProject("p2", "Beta App")
      dao.upsertProject(p1)
      dao.upsertProject(p2)

      manager.ensureWorkspaceInitialized(p1)
      manager.ensureWorkspaceInitialized(p2)
      manager.writeFileText("p1", "index.html", "<h1>Alpha Custom</h1>").getOrThrow()

      // Duplicate p1 -> p1copy
      manager.duplicateProjectFiles("p1", "p1copy")
      val copied = p1.copy(id = "p1copy", name = "Alpha App (Copy)")
      dao.upsertProject(copied)
      assertEquals("<h1>Alpha Custom</h1>", manager.readFileText("p1copy", "index.html").getOrThrow())

      // Rename p1 in DAO
      dao.renameProject("p1", "Alpha Renamed", "com.web2apk.alpharenamed", System.currentTimeMillis())
      assertEquals("Alpha Renamed", dao.getProjectById("p1")?.name)

      // Delete p1 and verify p1copy and p2 remain intact
      dao.deleteProjectById("p1")
      manager.deleteProjectFiles("p1")
      assertFalse(File(root, "files/projects/p1").exists())
      assertTrue(File(root, "files/projects/p1copy/workspace/index.html").exists())
      assertTrue(File(root, "files/projects/p2/workspace/index.html").exists())
    } finally {
      root.deleteRecursively()
    }
  }

  @Test
  fun `syntax highlighter produces styled spans for html css and javascript`() {
    val htmlStyled =
      CodeSyntaxHighlighter.highlight(
        text = "<div class=\"hero\"><!-- comment -->Hello</div>",
        category = FileCategory.HTML,
        colors = DarkEditorTheme,
      )
    assertTrue(htmlStyled.spanStyles.size > 2)

    val cssStyled =
      CodeSyntaxHighlighter.highlight(
        text = ".card { color: #155eef; padding: 16px; }",
        category = FileCategory.CSS,
        colors = LightEditorTheme,
      )
    assertTrue(cssStyled.spanStyles.size > 2)

    val jsStyled =
      CodeSyntaxHighlighter.highlight(
        text = "const app = () => console.log(\"ready\");",
        category = FileCategory.JS,
        colors = DarkEditorTheme,
        searchMatches = listOf(6..8),
        activeMatchIndex = 0,
      )
    assertTrue(jsStyled.spanStyles.size > 2)
  }

  @Test
  fun `auto indent preserves and increases indentation on newline`() {
    val oldJs = "function run() {"
    val typedJs = TextFieldValue("$oldJs\n", TextRange(oldJs.length + 1))
    val indentedJs = CodeFormattingAndIndent.applyAutoIndentIfNewlineInserted(oldJs, typedJs)
    assertEquals("function run() {\n  ", indentedJs.text)
    assertEquals(oldJs.length + 3, indentedJs.selection.start)

    val oldHtml = "  <section>"
    val typedHtml = TextFieldValue("$oldHtml\n", TextRange(oldHtml.length + 1))
    val indentedHtml = CodeFormattingAndIndent.applyAutoIndentIfNewlineInserted(oldHtml, typedHtml)
    assertEquals("  <section>\n    ", indentedHtml.text)
  }

  @Test
  fun `code formatter indents html css and javascript`() {
    val formattedHtml =
      CodeFormattingAndIndent.formatCode("<div><h1>Title</h1></div>", FileCategory.HTML)
    assertEquals("<div>\n  <h1>Title</h1>\n</div>", formattedHtml)

    val formattedCss =
      CodeFormattingAndIndent.formatCode(".btn{color:#fff;padding:8px;}", FileCategory.CSS)
    assertTrue(formattedCss.contains("  color:#fff;") || formattedCss.contains("  color: #fff;") || formattedCss.contains("{\n  "))

    val formattedJs =
      CodeFormattingAndIndent.formatCode("if (ok) {\nconsole.log(1);\n}", FileCategory.JS)
    assertEquals("if (ok) {\n  console.log(1);\n}", formattedJs)
  }

  @Test
  fun `find and replace supports case sensitivity single replace and replace all`() {
    val source = "Hello world, hello Web2APK"
    val insensitive = CodeFormattingAndIndent.findAllMatches(source, "hello", matchCase = false)
    assertEquals(2, insensitive.size)

    val sensitive = CodeFormattingAndIndent.findAllMatches(source, "hello", matchCase = true)
    assertEquals(1, sensitive.size)

    val singleReplaced = CodeFormattingAndIndent.replaceMatch(source, sensitive.first(), "hi")
    assertEquals("Hello world, hi Web2APK", singleReplaced)

    val (allReplaced, count) =
      CodeFormattingAndIndent.replaceAllMatches(source, "hello", "hi", matchCase = false)
    assertEquals(2, count)
    assertEquals("hi world, hi Web2APK", allReplaced)
  }

  @Test
  fun `editing saving reopening html css js and undo redo work with real storage`() = runTest {
    val root = Files.createTempDirectory("web2apk_test_phase3_editor").toFile()
    try {
      val manager = ProjectFileManager(File(root, "files"), File(root, "cache"), null)
      val project = newSampleProject("proj_ed", "Editor Test App")
      manager.ensureWorkspaceInitialized(project)

      val initialHtml = manager.readFileText(project.id, "index.html").getOrThrow()
      val initialCss = manager.readFileText(project.id, "style.css").getOrThrow()
      val initialJs = manager.readFileText(project.id, "app.js").getOrThrow()

      var htmlTab =
        EditorTabState(
          relativePath = "index.html",
          fileName = "index.html",
          category = FileCategory.HTML,
          content = initialHtml,
          savedContent = initialHtml,
          sizeBytes = initialHtml.length.toLong(),
          lastSavedTimestamp = null,
        )
      assertFalse(htmlTab.isDirty)

      // Edit + push undo
      val editedHtml = "$initialHtml\n<footer>Phase 3</footer>"
      htmlTab =
        htmlTab.copy(
          undoStack = htmlTab.undoStack + htmlTab.content,
          content = editedHtml,
        )
      assertTrue(htmlTab.isDirty)

      // Undo restores initial
      val undoTarget = htmlTab.undoStack.last()
      htmlTab =
        htmlTab.copy(
          redoStack = htmlTab.redoStack + htmlTab.content,
          content = undoTarget,
          undoStack = htmlTab.undoStack.dropLast(1),
        )
      assertEquals(initialHtml, htmlTab.content)
      assertFalse(htmlTab.isDirty)

      // Redo reapplies edit
      val redoTarget = htmlTab.redoStack.last()
      htmlTab =
        htmlTab.copy(
          undoStack = htmlTab.undoStack + htmlTab.content,
          content = redoTarget,
          redoStack = htmlTab.redoStack.dropLast(1),
        )
      assertEquals(editedHtml, htmlTab.content)
      assertTrue(htmlTab.isDirty)

      // Save HTML, CSS, JS to disk and reopen to verify persistence
      val editedCss = "$initialCss\n.footer { font-weight: 700; }"
      val editedJs = "$initialJs\nconsole.log('phase3-saved');"
      manager.writeFileText(project.id, "index.html", editedHtml).getOrThrow()
      manager.writeFileText(project.id, "style.css", editedCss).getOrThrow()
      manager.writeFileText(project.id, "app.js", editedJs).getOrThrow()

      val reopenedHtml = manager.readFileText(project.id, "index.html").getOrThrow()
      val reopenedCss = manager.readFileText(project.id, "style.css").getOrThrow()
      val reopenedJs = manager.readFileText(project.id, "app.js").getOrThrow()

      assertEquals(editedHtml, reopenedHtml)
      assertEquals(editedCss, reopenedCss)
      assertEquals(editedJs, reopenedJs)
      assertNotEquals(initialHtml, reopenedHtml)
    } finally {
      root.deleteRecursively()
    }
  }

  @Test
  fun `phase4 validator checks package names colors urls and blocks dangerous build scripts`() {
    assertNull(BuildConfigValidator.validatePackageName("com.acme.webapp"))
    assertNotNull(BuildConfigValidator.validatePackageName("InvalidPackage"))
    assertNotNull(BuildConfigValidator.validatePackageName("android.system.app"))
    assertNull(BuildConfigValidator.validateHexColor("#155EEF"))
    assertNotNull(BuildConfigValidator.validateHexColor("155EEF"))
    assertNull(BuildConfigValidator.validateWebsiteUrl("https://developer.android.com"))
    assertNotNull(BuildConfigValidator.validateWebsiteUrl("not_a_host"))

    assertTrue(BuildConfigValidator.isDangerousBuildEntry("build.gradle.kts"))
    assertTrue(BuildConfigValidator.isDangerousBuildEntry("nested/gradlew"))
    assertTrue(BuildConfigValidator.isDangerousBuildEntry("../../evil.html"))
    assertTrue(BuildConfigValidator.isDangerousBuildEntry("payload.jar"))
    assertFalse(BuildConfigValidator.isDangerousBuildEntry("assets/js/app.js"))
    assertFalse(BuildConfigValidator.isDangerousBuildEntry("index.html"))
  }

  @Test
  fun `phase4 url website importer extracts and rewrites permitted css js and image links`() {
    val html =
      """
      <html>
        <head>
          <link rel="stylesheet" href="/css/main.css">
          <script src="https://cdn.example.org/app.js"></script>
        </head>
        <body>
          <img src="images/logo.png">
          <img src="data:image/png;base64,AAAA">
        </body>
      </html>
      """.trimIndent()

    val resources = UrlWebsiteImporterService.extractAssetLinksFromHtml(html, "https://example.org/app/")
    assertEquals(3, resources.size)
    assertEquals("https://example.org/css/main.css", resources[0].resolvedUrl)
    assertEquals("assets/css/main.css", resources[0].targetRelativePath)
    assertEquals("assets/js/app.js", resources[1].targetRelativePath)
    assertEquals("assets/images/logo.png", resources[2].targetRelativePath)

    val replacements = resources.associate { it.originalRef to it.targetRelativePath }
    val rewritten = UrlWebsiteImporterService.rewriteHtmlAssetLinks(html, replacements)
    assertTrue(rewritten.contains("\"assets/css/main.css\""))
    assertTrue(rewritten.contains("\"assets/js/app.js\""))
    assertTrue(rewritten.contains("\"assets/images/logo.png\""))
  }

  @Test
  fun `phase4 build workspace zip strips dangerous build scripts and preserves edited html css js`() = runTest {
    val root = Files.createTempDirectory("web2apk_test_build_zip").toFile()
    try {
      val manager = ProjectFileManager(File(root, "files"), File(root, "cache"), null)
      val project = newSampleProject("proj_bzip", "Build Zip App")
      manager.ensureWorkspaceInitialized(project)
      manager.writeFileText(project.id, "index.html", "<h1>Ready for APK</h1>").getOrThrow()

      // Drop a rogue script inside workspace directory to ensure createBuildWorkspaceZip filters it out
      val workspaceDir = manager.getWorkspaceDir(project.id)
      File(workspaceDir, "build.gradle.kts").writeText("println(\"malicious\")")

      val buildZip = manager.createBuildWorkspaceZip(project).getOrThrow()
      ZipFile(buildZip).use { zf ->
        assertNotNull(zf.getEntry("index.html"))
        assertNotNull(zf.getEntry("style.css"))
        assertNotNull(zf.getEntry("app.js"))
        assertNull(zf.getEntry("build.gradle.kts"))
      }
    } finally {
      root.deleteRecursively()
    }
  }

  @Test
  fun `phase4 build backend reports not connected when url or token is missing and models resolve cleanly`() = runTest {
    val client = BuildBackendClient()
    assertFalse(client.isConfigured(""))
    val (connState, msg) = client.checkBackendHealth("")
    assertEquals(BackendConnectionState.NOT_CONNECTED, connState)
    assertTrue(msg.contains("Backend Not Connected"))

    val project = newSampleProject("p_cfg", "Converter App")
    val defaultCfg = ProjectBuildConfigEntity.defaultForProject(project)
    assertEquals(project.id, defaultCfg.projectId)
    assertEquals("index.html", defaultCfg.homepageRelativePath)
    assertEquals(Html2ApkSourceMode.LOCAL_HTML.id, defaultCfg.sourceMode)
    assertEquals(RemoteBuildStatus.SUCCEEDED, RemoteBuildStatus.fromId("succeeded"))
    assertEquals(RemoteBuildTarget.BOTH, RemoteBuildTarget.fromId("both"))
    assertEquals(RemoteBuildVariant.SIGNED_RELEASE, RemoteBuildVariant.fromId("signed_release"))
  }

  private class InMemoryWeb2ApkDao : Web2ApkDao {
    private val projectMap = linkedMapOf<String, ProjectEntity>()
    private val projectsFlow = MutableStateFlow<List<ProjectEntity>>(emptyList())
    private val artifactsFlow = MutableStateFlow<List<BuildArtifactEntity>>(emptyList())
    private val buildConfigMap = linkedMapOf<String, ProjectBuildConfigEntity>()
    private val buildConfigFlow = MutableStateFlow<Map<String, ProjectBuildConfigEntity>>(emptyMap())
    private val remoteJobMap = linkedMapOf<String, RemoteBuildJobEntity>()
    private val remoteJobsFlow = MutableStateFlow<List<RemoteBuildJobEntity>>(emptyList())

    override fun observeProjects(): Flow<List<ProjectEntity>> = projectsFlow

    override suspend fun getProjectById(id: String): ProjectEntity? = projectMap[id]

    override suspend fun upsertProject(project: ProjectEntity) {
      projectMap[project.id] = project
      projectsFlow.value = projectMap.values.toList()
    }

    override suspend fun renameProject(
      id: String,
      newName: String,
      newPackageName: String,
      updatedAt: Long,
    ) {
      projectMap[id]?.let { existing ->
        projectMap[id] =
          existing.copy(name = newName, packageName = newPackageName, updatedAt = updatedAt)
        projectsFlow.value = projectMap.values.toList()
      }
    }

    override suspend fun touchProjectUpdatedAt(id: String, updatedAt: Long) {
      projectMap[id]?.let { existing ->
        projectMap[id] = existing.copy(updatedAt = updatedAt)
        projectsFlow.value = projectMap.values.toList()
      }
    }

    override suspend fun deleteProjectById(id: String) {
      projectMap.remove(id)
      projectsFlow.value = projectMap.values.toList()
    }

    override fun observeBuildArtifacts(): Flow<List<BuildArtifactEntity>> = artifactsFlow

    override suspend fun insertBuildArtifact(artifact: BuildArtifactEntity) {}

    override suspend fun deleteBuildArtifactById(id: String) {}

    override suspend fun deleteBuildArtifactsByProjectId(projectId: String) {}

    override fun observeBuildConfig(projectId: String): Flow<ProjectBuildConfigEntity?> =
      buildConfigFlow.map { it[projectId] }

    override suspend fun getBuildConfig(projectId: String): ProjectBuildConfigEntity? =
      buildConfigMap[projectId]

    override suspend fun upsertBuildConfig(config: ProjectBuildConfigEntity) {
      buildConfigMap[config.projectId] = config
      buildConfigFlow.value = buildConfigMap.toMap()
    }

    override suspend fun deleteBuildConfigByProjectId(projectId: String) {
      buildConfigMap.remove(projectId)
      buildConfigFlow.value = buildConfigMap.toMap()
    }

    override suspend fun updateProjectSourceUrl(
      id: String,
      websiteUrl: String,
      offlineSnapshotEnabled: Boolean,
      updatedAt: Long,
    ) {
      projectMap[id]?.let { existing ->
        projectMap[id] =
          existing.copy(
            websiteUrl = websiteUrl,
            offlineSnapshotEnabled = offlineSnapshotEnabled,
            updatedAt = updatedAt,
          )
        projectsFlow.value = projectMap.values.toList()
      }
    }

    override suspend fun updateProjectCustomIcon(id: String, customIconPath: String?, updatedAt: Long) {
      projectMap[id]?.let { existing ->
        projectMap[id] = existing.copy(customIconPath = customIconPath, updatedAt = updatedAt)
        projectsFlow.value = projectMap.values.toList()
      }
    }

    override fun observeRemoteBuildJobs(): Flow<List<RemoteBuildJobEntity>> = remoteJobsFlow

    override fun observeRemoteBuildJobsForProject(projectId: String): Flow<List<RemoteBuildJobEntity>> =
      remoteJobsFlow.map { list -> list.filter { it.projectId == projectId } }

    override suspend fun getRemoteBuildJobById(jobId: String): RemoteBuildJobEntity? =
      remoteJobMap[jobId]

    override suspend fun upsertRemoteBuildJob(job: RemoteBuildJobEntity) {
      remoteJobMap[job.id] = job
      remoteJobsFlow.value = remoteJobMap.values.toList()
    }

    override suspend fun deleteRemoteBuildJobById(jobId: String) {
      remoteJobMap.remove(jobId)
      remoteJobsFlow.value = remoteJobMap.values.toList()
    }

    override suspend fun deleteRemoteBuildJobsByProjectId(projectId: String) {
      val toRemove = remoteJobMap.values.filter { it.projectId == projectId }.map { it.id }
      toRemove.forEach { remoteJobMap.remove(it) }
      remoteJobsFlow.value = remoteJobMap.values.toList()
    }
  }
}
