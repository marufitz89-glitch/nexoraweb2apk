package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Css
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Html
import androidx.compose.material.icons.filled.Javascript
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FileCategory
import com.example.data.model.ProjectFileItem
import com.example.ui.components.CodeEditorSurface
import com.example.ui.components.StatusPill
import com.example.ui.components.formatByteSize
import com.example.ui.editor.CodeFormattingAndIndent
import com.example.ui.editor.DarkEditorTheme
import com.example.ui.editor.EditorTabState
import com.example.ui.editor.LightEditorTheme
import com.example.ui.editor.MultiTabEditorUiState
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileEditorScreen(
  state: MultiTabEditorUiState,
  onSelectTab: (String) -> Unit,
  onCloseTab: (String) -> Unit,
  onSwitchCategory: (FileCategory) -> Unit,
  onOpenFileFromWorkspace: (ProjectFileItem) -> Unit,
  onTextFieldChange: (TextFieldValue) -> Unit,
  onSaveNow: () -> Unit,
  onFlushSave: () -> Unit,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onFormatCode: () -> Unit,
  onSelectAll: () -> Unit,
  onGetCopyText: () -> String?,
  onInsertOrPaste: (String) -> Unit,
  onIncreaseFontSize: () -> Unit,
  onDecreaseFontSize: () -> Unit,
  onToggleEditorTheme: () -> Unit,
  onToggleFindReplace: () -> Unit,
  onFindQueryChange: (String) -> Unit,
  onReplaceQueryChange: (String) -> Unit,
  onToggleMatchCase: () -> Unit,
  onFindNext: () -> Unit,
  onFindPrev: () -> Unit,
  onReplaceOne: () -> Unit,
  onReplaceAll: () -> Unit,
  onMessage: (String) -> Unit,
  onBackClick: () -> Unit,
  onPreviewAppClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val clipboardManager = LocalClipboardManager.current
  var showFilePickerDialog by remember { mutableStateOf(false) }

  DisposableEffect(Unit) {
    onDispose { onFlushSave() }
  }

  BackHandler {
    onFlushSave()
    onBackClick()
  }

  val activeTab = state.activeTab
  val editorColors = if (state.isEditorDarkTheme) DarkEditorTheme else LightEditorTheme
  val searchMatches =
    remember(activeTab?.content, state.findQuery, state.matchCase, state.showFindReplaceBar) {
      if (!state.showFindReplaceBar || state.findQuery.isEmpty() || activeTab == null) {
        emptyList()
      } else {
        CodeFormattingAndIndent.findAllMatches(activeTab.content, state.findQuery, state.matchCase)
      }
    }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        title = {
          Column {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = activeTab?.fileName ?: state.projectName.ifBlank { "Code Editor" },
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (state.hasAnyUnsavedChanges) {
                Box(
                  modifier =
                    Modifier
                      .size(8.dp)
                      .clip(CircleShape)
                      .background(AmberWarning)
                      .testTag("editor_unsaved_dot"),
                )
              }
            }
            Text(
              text =
                if (activeTab != null) "${state.projectName} • ${activeTab.relativePath}"
                else state.projectName.ifBlank { "Web2APK Pro Editor" },
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        },
        navigationIcon = {
          IconButton(
            onClick = {
              onFlushSave()
              onBackClick()
            },
            modifier = Modifier.testTag("editor_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          IconButton(
            onClick = { showFilePickerDialog = true },
            modifier = Modifier.testTag("editor_open_file_button"),
          ) {
            Icon(Icons.Filled.FolderOpen, contentDescription = "Open project file")
          }
          IconButton(
            onClick = onFormatCode,
            enabled = activeTab != null,
            modifier = Modifier.testTag("editor_format_button"),
          ) {
            Icon(Icons.Filled.AutoFixHigh, contentDescription = "Format code")
          }
          IconButton(
            onClick = onToggleEditorTheme,
            modifier = Modifier.testTag("editor_theme_toggle"),
          ) {
            Icon(
              imageVector = if (state.isEditorDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
              contentDescription =
                if (state.isEditorDarkTheme) "Switch to light editor theme" else "Switch to dark editor theme",
            )
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding),
    ) {
      // Primary Phase 3 Editor Toolbar: HTML | CSS | JavaScript | Save | Undo | Redo | Search | Preview
      EditorPrimaryToolbar(
        activeCategory = activeTab?.category,
        hasActiveTab = activeTab != null,
        hasUnsavedChanges = state.hasAnyUnsavedChanges,
        canUndo = activeTab?.undoStack?.isNotEmpty() == true,
        canRedo = activeTab?.redoStack?.isNotEmpty() == true,
        isSearchOpen = state.showFindReplaceBar,
        onHtmlClick = { onSwitchCategory(FileCategory.HTML) },
        onCssClick = { onSwitchCategory(FileCategory.CSS) },
        onJsClick = { onSwitchCategory(FileCategory.JS) },
        onSaveClick = onSaveNow,
        onUndoClick = onUndo,
        onRedoClick = onRedo,
        onSearchClick = onToggleFindReplace,
        onPreviewClick = onPreviewAppClick,
      )

      // File Tabs Row + Open File + Controls Strip
      FileTabsStrip(
        tabs = state.openTabs,
        activeTabPath = activeTab?.relativePath,
        onSelectTab = onSelectTab,
        onCloseTab = onCloseTab,
        onOpenPicker = { showFilePickerDialog = true },
      )

      // Status, Font Size Controls, & Unsaved Indicator Strip
      EditorStatusAndFontStrip(
        activeTab = activeTab,
        isSaving = state.isSaving,
        hasAnyUnsaved = state.hasAnyUnsavedChanges,
        fontSizeSp = state.editorFontSizeSp,
        onDecreaseFont = onDecreaseFontSize,
        onIncreaseFont = onIncreaseFontSize,
      )

      // Collapsible Find & Replace Bar
      AnimatedVisibility(visible = state.showFindReplaceBar) {
        FindAndReplaceBar(
          findQuery = state.findQuery,
          replaceQuery = state.replaceQuery,
          matchCase = state.matchCase,
          matchCount = searchMatches.size,
          activeMatchIndex = state.activeMatchIndex,
          onFindQueryChange = onFindQueryChange,
          onReplaceQueryChange = onReplaceQueryChange,
          onToggleMatchCase = onToggleMatchCase,
          onFindPrev = onFindPrev,
          onFindNext = onFindNext,
          onReplaceOne = onReplaceOne,
          onReplaceAll = onReplaceAll,
          onClose = onToggleFindReplace,
        )
      }

      if (!state.errorMessage.isNullOrBlank()) {
        Text(
          text = state.errorMessage,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
      }

      // Main Editor Surface
      Box(
        modifier =
          Modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
      ) {
        if (state.isLoading) {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        } else if (activeTab == null) {
          EmptyNoTabsCard(
            onOpenHtml = { onSwitchCategory(FileCategory.HTML) },
            onOpenCss = { onSwitchCategory(FileCategory.CSS) },
            onOpenJs = { onSwitchCategory(FileCategory.JS) },
            onOpenPicker = { showFilePickerDialog = true },
          )
        } else {
          val tfValue =
            TextFieldValue(
              text = activeTab.content,
              selection = activeTab.selection,
              composition = activeTab.composition,
            )
          CodeEditorSurface(
            textFieldValue = tfValue,
            onValueChange = onTextFieldChange,
            category = activeTab.category,
            themeColors = editorColors,
            fontSizeSp = state.editorFontSizeSp,
            searchMatches = searchMatches,
            activeMatchIndex = state.activeMatchIndex,
            onSelectAll = onSelectAll,
            onCopy = {
              val textToCopy = onGetCopyText()
              if (!textToCopy.isNullOrEmpty()) {
                clipboardManager.setText(AnnotatedString(textToCopy))
                onMessage("Copied to clipboard.")
              } else {
                onMessage("Nothing to copy.")
              }
            },
            onPaste = {
              val clipText = clipboardManager.getText()?.text
              if (!clipText.isNullOrEmpty()) {
                onInsertOrPaste(clipText)
              } else {
                onMessage("Clipboard is empty.")
              }
            },
            onInsertSnippet = onInsertOrPaste,
          )
        }
      }
    }
  }

  if (showFilePickerDialog) {
    OpenProjectFileDialog(
      files = state.workspaceFiles,
      openPaths = state.openTabs.map { it.relativePath }.toSet(),
      onDismiss = { showFilePickerDialog = false },
      onSelectFile = { item ->
        onOpenFileFromWorkspace(item)
        showFilePickerDialog = false
      },
    )
  }
}

@Composable
private fun EditorPrimaryToolbar(
  activeCategory: FileCategory?,
  hasActiveTab: Boolean,
  hasUnsavedChanges: Boolean,
  canUndo: Boolean,
  canRedo: Boolean,
  isSearchOpen: Boolean,
  onHtmlClick: () -> Unit,
  onCssClick: () -> Unit,
  onJsClick: () -> Unit,
  onSaveClick: () -> Unit,
  onUndoClick: () -> Unit,
  onRedoClick: () -> Unit,
  onSearchClick: () -> Unit,
  onPreviewClick: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    tonalElevation = 1.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    LazyRow(
      modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
      contentPadding = PaddingValues(horizontal = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      item {
        ToolbarButton(
          label = "HTML",
          icon = Icons.Filled.Html,
          isSelected = activeCategory == FileCategory.HTML,
          onClick = onHtmlClick,
          testTag = "toolbar_html_button",
        )
      }
      item {
        ToolbarButton(
          label = "CSS",
          icon = Icons.Filled.Css,
          isSelected = activeCategory == FileCategory.CSS,
          onClick = onCssClick,
          testTag = "toolbar_css_button",
        )
      }
      item {
        ToolbarButton(
          label = "JavaScript",
          icon = Icons.Filled.Javascript,
          isSelected = activeCategory == FileCategory.JS,
          onClick = onJsClick,
          testTag = "toolbar_js_button",
        )
      }
      item {
        ToolbarButton(
          label = "Save",
          icon = Icons.Filled.Save,
          isSelected = hasUnsavedChanges,
          enabled = hasActiveTab,
          highlightColor = if (hasUnsavedChanges) AmberWarning else null,
          onClick = onSaveClick,
          testTag = "toolbar_save_button",
        )
      }
      item {
        ToolbarButton(
          label = "Undo",
          icon = Icons.AutoMirrored.Filled.Undo,
          enabled = canUndo,
          onClick = onUndoClick,
          testTag = "toolbar_undo_button",
        )
      }
      item {
        ToolbarButton(
          label = "Redo",
          icon = Icons.AutoMirrored.Filled.Redo,
          enabled = canRedo,
          onClick = onRedoClick,
          testTag = "toolbar_redo_button",
        )
      }
      item {
        ToolbarButton(
          label = "Search",
          icon = Icons.Filled.Search,
          isSelected = isSearchOpen,
          enabled = hasActiveTab,
          onClick = onSearchClick,
          testTag = "toolbar_search_button",
        )
      }
      item {
        ToolbarButton(
          label = "Preview",
          icon = Icons.Filled.PlayArrow,
          isSelected = false,
          highlightColor = MaterialTheme.colorScheme.primary,
          onClick = onPreviewClick,
          testTag = "toolbar_preview_button",
        )
      }
    }
  }
}

@Composable
private fun ToolbarButton(
  label: String,
  icon: ImageVector,
  onClick: () -> Unit,
  testTag: String,
  isSelected: Boolean = false,
  enabled: Boolean = true,
  highlightColor: Color? = null,
) {
  val containerColor =
    when {
      !enabled -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)
      isSelected -> MaterialTheme.colorScheme.primaryContainer
      highlightColor != null -> highlightColor.copy(alpha = 0.14f)
      else -> MaterialTheme.colorScheme.surface
    }
  val contentColor =
    when {
      !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
      isSelected -> MaterialTheme.colorScheme.primary
      highlightColor != null -> highlightColor
      else -> MaterialTheme.colorScheme.onSurface
    }

  Surface(
    onClick = onClick,
    enabled = enabled,
    shape = RoundedCornerShape(10.dp),
    color = containerColor,
    modifier =
      Modifier
        .height(40.dp)
        .border(
          width = 1.dp,
          color =
            if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
          shape = RoundedCornerShape(10.dp),
        )
        .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = contentColor,
        modifier = Modifier.size(17.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = contentColor,
      )
    }
  }
}

@Composable
private fun FileTabsStrip(
  tabs: List<EditorTabState>,
  activeTabPath: String?,
  onSelectTab: (String) -> Unit,
  onCloseTab: (String) -> Unit,
  onOpenPicker: () -> Unit,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    LazyRow(
      modifier = Modifier.weight(1f),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      items(tabs, key = { it.relativePath }) { tab ->
        val isActive = tab.relativePath == activeTabPath
        val bg =
          if (isActive) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.surfaceContainerLow
        val fg =
          if (isActive) MaterialTheme.colorScheme.onPrimary
          else MaterialTheme.colorScheme.onSurface

        Surface(
          shape = RoundedCornerShape(10.dp),
          color = bg,
          modifier =
            Modifier
              .height(36.dp)
              .clip(RoundedCornerShape(10.dp))
              .clickable { onSelectTab(tab.relativePath) }
              .testTag("editor_tab_${tab.fileName}"),
        ) {
          Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Text(
              text = tab.fileName,
              style = MaterialTheme.typography.labelMedium,
              color = fg,
              maxLines = 1,
            )
            if (tab.isDirty) {
              Text(
                text = "•",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (isActive) Color(0xFFFDE047) else AmberWarning,
              )
            }
            IconButton(
              onClick = { onCloseTab(tab.relativePath) },
              modifier = Modifier.size(28.dp).testTag("close_tab_${tab.fileName}"),
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Close ${tab.fileName}",
                tint = fg.copy(alpha = 0.85f),
                modifier = Modifier.size(14.dp),
              )
            }
          }
        }
      }

      item {
        Surface(
          onClick = onOpenPicker,
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.secondaryContainer,
          modifier = Modifier.height(36.dp).testTag("editor_add_tab_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Add,
              contentDescription = "Open file",
              modifier = Modifier.size(15.dp),
            )
            Text("Files", style = MaterialTheme.typography.labelMedium)
          }
        }
      }
    }
  }
}

@Composable
private fun EditorStatusAndFontStrip(
  activeTab: EditorTabState?,
  isSaving: Boolean,
  hasAnyUnsaved: Boolean,
  fontSizeSp: Int,
  onDecreaseFont: () -> Unit,
  onIncreaseFont: () -> Unit,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 2.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (activeTab != null) {
        StatusPill(
          text = activeTab.category.badge,
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        StatusPill(
          text = formatByteSize(activeTab.content.toByteArray(Charsets.UTF_8).size.toLong()),
          containerColor = MaterialTheme.colorScheme.secondaryContainer,
          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )
      }

      val (statusText, container, content, icon) =
        when {
          isSaving ->
            StatusVisual("Saving...", AmberWarningContainer, AmberWarning, Icons.Filled.Save)
          activeTab?.isDirty == true || hasAnyUnsaved ->
            StatusVisual("Unsaved", AmberWarningContainer, AmberWarning, Icons.Filled.Edit)
          else ->
            StatusVisual("Saved", EmeraldSuccessContainer, EmeraldSuccess, Icons.Filled.CheckCircle)
        }
      StatusPill(
        text = statusText,
        containerColor = container,
        contentColor = content,
        icon = icon,
        modifier = Modifier.testTag("editor_autosave_status"),
      )
    }

    // Font Size Controls
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      IconButton(
        onClick = onDecreaseFont,
        modifier = Modifier.size(34.dp).testTag("editor_font_decrease"),
      ) {
        Icon(
          imageVector = Icons.Filled.TextDecrease,
          contentDescription = "Decrease font size",
          modifier = Modifier.size(18.dp),
        )
      }
      Text(
        text = "${fontSizeSp}sp",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      IconButton(
        onClick = onIncreaseFont,
        modifier = Modifier.size(34.dp).testTag("editor_font_increase"),
      ) {
        Icon(
          imageVector = Icons.Filled.TextIncrease,
          contentDescription = "Increase font size",
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

private data class StatusVisual(
  val text: String,
  val containerColor: Color,
  val contentColor: Color,
  val icon: ImageVector,
)

@Composable
private fun FindAndReplaceBar(
  findQuery: String,
  replaceQuery: String,
  matchCase: Boolean,
  matchCount: Int,
  activeMatchIndex: Int,
  onFindQueryChange: (String) -> Unit,
  onReplaceQueryChange: (String) -> Unit,
  onToggleMatchCase: () -> Unit,
  onFindPrev: () -> Unit,
  onFindNext: () -> Unit,
  onReplaceOne: () -> Unit,
  onReplaceAll: () -> Unit,
  onClose: () -> Unit,
) {
  Card(
    modifier =
      Modifier
        .fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 4.dp)
        .testTag("editor_find_replace_bar"),
    shape = RoundedCornerShape(12.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
  ) {
    Column(
      modifier = Modifier.padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        OutlinedTextField(
          value = findQuery,
          onValueChange = onFindQueryChange,
          placeholder = { Text("Find...", style = MaterialTheme.typography.bodySmall) },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("editor_find_input"),
        )
        Text(
          text =
            if (matchCount == 0) "0/0"
            else "${(activeMatchIndex + 1).coerceAtMost(matchCount)}/$matchCount",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
          onClick = onToggleMatchCase,
          shape = RoundedCornerShape(8.dp),
          color =
            if (matchCase) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surface,
          modifier = Modifier.height(38.dp).testTag("editor_match_case_button"),
        ) {
          Box(modifier = Modifier.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            Text(
              text = "Aa",
              style = MaterialTheme.typography.labelMedium,
              color =
                if (matchCase) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        IconButton(
          onClick = onFindPrev,
          enabled = matchCount > 0,
          modifier = Modifier.size(36.dp).testTag("editor_find_prev"),
        ) {
          Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Previous match")
        }
        IconButton(
          onClick = onFindNext,
          enabled = matchCount > 0,
          modifier = Modifier.size(36.dp).testTag("editor_find_next"),
        ) {
          Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Next match")
        }
        IconButton(
          onClick = onClose,
          modifier = Modifier.size(36.dp).testTag("editor_find_close"),
        ) {
          Icon(Icons.Filled.Close, contentDescription = "Close search")
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        OutlinedTextField(
          value = replaceQuery,
          onValueChange = onReplaceQueryChange,
          placeholder = { Text("Replace with...", style = MaterialTheme.typography.bodySmall) },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("editor_replace_input"),
        )
        FilledTonalButton(
          onClick = onReplaceOne,
          enabled = matchCount > 0,
          contentPadding = PaddingValues(horizontal = 10.dp),
          modifier = Modifier.testTag("editor_replace_one"),
        ) {
          Text("Replace", fontSize = 12.sp)
        }
        OutlinedButton(
          onClick = onReplaceAll,
          enabled = matchCount > 0,
          contentPadding = PaddingValues(horizontal = 10.dp),
          modifier = Modifier.testTag("editor_replace_all"),
        ) {
          Text("All", fontSize = 12.sp)
        }
      }
    }
  }
}

@Composable
private fun EmptyNoTabsCard(
  onOpenHtml: () -> Unit,
  onOpenCss: () -> Unit,
  onOpenJs: () -> Unit,
  onOpenPicker: () -> Unit,
) {
  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Card(
      shape = MaterialTheme.shapes.large,
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
      modifier = Modifier.padding(24.dp),
    ) {
      Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text("No File Open", style = MaterialTheme.typography.titleMedium)
        Text(
          text = "Open index.html, style.css, app.js, or choose any source file in this project.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilledTonalButton(onClick = onOpenHtml) { Text("HTML") }
          FilledTonalButton(onClick = onOpenCss) { Text("CSS") }
          FilledTonalButton(onClick = onOpenJs) { Text("JS") }
        }
        Button(onClick = onOpenPicker) {
          Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Open Project File")
        }
      }
    }
  }
}

@Composable
private fun OpenProjectFileDialog(
  files: List<ProjectFileItem>,
  openPaths: Set<String>,
  onDismiss: () -> Unit,
  onSelectFile: (ProjectFileItem) -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Open Code File") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (files.isEmpty()) {
          Text("No editable HTML, CSS, or JS files in this project.")
        } else {
          files.forEachIndexed { idx, fileItem ->
            if (idx > 0) {
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            }
            val alreadyOpen = fileItem.relativePath in openPaths
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(8.dp))
                  .clickable { onSelectFile(fileItem) }
                  .padding(vertical = 8.dp, horizontal = 6.dp)
                  .testTag("picker_file_${fileItem.name}"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(fileItem.name, style = MaterialTheme.typography.titleSmall)
                Text(
                  text = "${fileItem.relativePath} • ${formatByteSize(fileItem.sizeBytes)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (alreadyOpen) {
                StatusPill(
                  text = "Open",
                  containerColor = MaterialTheme.colorScheme.primaryContainer,
                  contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    },
  )
}
