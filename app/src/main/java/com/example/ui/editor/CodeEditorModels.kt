package com.example.ui.editor

import androidx.compose.ui.text.TextRange
import com.example.data.model.FileCategory

data class EditorTabState(
  val relativePath: String,
  val fileName: String,
  val category: FileCategory,
  val content: String,
  val savedContent: String,
  val sizeBytes: Long,
  val lastSavedTimestamp: Long?,
  val selection: TextRange = TextRange.Zero,
  val composition: TextRange? = null,
  val undoStack: List<String> = emptyList(),
  val redoStack: List<String> = emptyList(),
) {
  val isDirty: Boolean
    get() = content != savedContent
}

data class MultiTabEditorUiState(
  val projectId: String = "",
  val projectName: String = "",
  val openTabs: List<EditorTabState> = emptyList(),
  val workspaceFiles: List<com.example.data.model.ProjectFileItem> = emptyList(),
  val activeTabPath: String? = null,
  val isLoading: Boolean = false,
  val isSaving: Boolean = false,
  val editorFontSizeSp: Int = 14,
  val isEditorDarkTheme: Boolean = true,
  val showFindReplaceBar: Boolean = false,
  val findQuery: String = "",
  val replaceQuery: String = "",
  val matchCase: Boolean = false,
  val activeMatchIndex: Int = 0,
  val errorMessage: String? = null,
) {
  val activeTab: EditorTabState?
    get() = openTabs.find { it.relativePath == activeTabPath } ?: openTabs.firstOrNull()

  val hasAnyUnsavedChanges: Boolean
    get() = openTabs.any { it.isDirty }
}
