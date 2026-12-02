package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FileCategory
import com.example.ui.editor.CodeSyntaxHighlighter
import com.example.ui.editor.EditorThemeColors
import com.example.ui.theme.MonoFontFamily

@Composable
fun CodeEditorSurface(
  textFieldValue: TextFieldValue,
  onValueChange: (TextFieldValue) -> Unit,
  category: FileCategory,
  themeColors: EditorThemeColors,
  fontSizeSp: Int,
  searchMatches: List<IntRange>,
  activeMatchIndex: Int,
  onSelectAll: () -> Unit,
  onCopy: () -> Unit,
  onPaste: () -> Unit,
  onInsertSnippet: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val vScrollState = rememberScrollState()
  val hScrollState = rememberScrollState()

  val lineHeightSp = (fontSizeSp * 1.48f)
  val density = LocalDensity.current
  val lineHeightDp = with(density) { lineHeightSp.sp.toDp() }

  val text = textFieldValue.text
  val lineCount = remember(text) { text.count { it == '\n' } + 1 }
  val activeLineIndex =
    remember(text, textFieldValue.selection.start) {
      val clamped = textFieldValue.selection.start.coerceIn(0, text.length)
      var count = 0
      for (i in 0 until clamped) {
        if (text[i] == '\n') count++
      }
      count
    }

  val gutterWidthDp =
    remember(lineCount, fontSizeSp) {
      val digits = lineCount.toString().length.coerceAtLeast(2)
      (digits * (fontSizeSp * 0.68f) + 18f).dp.coerceAtLeast(38.dp)
    }

  val visualTransformation =
    remember(category, themeColors, searchMatches, activeMatchIndex) {
      VisualTransformation { input ->
        TransformedText(
          text =
            CodeSyntaxHighlighter.highlight(
              text = input.text,
              category = category,
              colors = themeColors,
              searchMatches = searchMatches,
              activeMatchIndex = activeMatchIndex,
            ),
          offsetMapping = OffsetMapping.Identity,
        )
      }
    }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .clip(RoundedCornerShape(14.dp))
        .border(1.dp, themeColors.gutterBorder, RoundedCornerShape(14.dp))
        .background(themeColors.background),
  ) {
    Row(
      modifier =
        Modifier
          .weight(1f)
          .fillMaxWidth()
          .verticalScroll(vScrollState),
    ) {
      // Line numbers gutter
      Column(
        modifier =
          Modifier
            .width(gutterWidthDp)
            .fillMaxHeight()
            .background(themeColors.gutterBackground)
            .padding(vertical = 10.dp)
            .testTag("editor_line_numbers"),
      ) {
        for (lineIdx in 0 until lineCount) {
          val isCurrent = lineIdx == activeLineIndex
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(lineHeightDp)
                .background(
                  if (isCurrent) themeColors.activeLineBackground else themeColors.gutterBackground
                )
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.CenterEnd,
          ) {
            Text(
              text = (lineIdx + 1).toString(),
              style =
                TextStyle(
                  fontFamily = MonoFontFamily,
                  fontSize = (fontSizeSp - 1).coerceAtLeast(10).sp,
                  lineHeight = lineHeightSp.sp,
                  fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                  color = if (isCurrent) themeColors.activeLineNumber else themeColors.lineNumberText,
                  textAlign = TextAlign.End,
                ),
            )
          }
        }
      }

      VerticalDivider(
        thickness = 1.dp,
        color = themeColors.gutterBorder,
      )

      // Syntax-highlighted editable code canvas
      BoxWithConstraints(
        modifier =
          Modifier
            .weight(1f)
            .fillMaxHeight(),
      ) {
        val minAreaWidth = maxWidth
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .horizontalScroll(hScrollState)
              .widthIn(min = minAreaWidth)
              .padding(vertical = 10.dp),
        ) {
          // Active line highlight band
          Box(
            modifier =
              Modifier
                .matchParentSize()
                .padding(top = lineHeightDp * activeLineIndex),
          ) {
            Box(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .height(lineHeightDp)
                  .background(themeColors.activeLineBackground),
            )
          }

          BasicTextField(
            value = textFieldValue,
            onValueChange = onValueChange,
            modifier =
              Modifier
                .widthIn(min = minAreaWidth)
                .padding(horizontal = 10.dp)
                .testTag("code_editor_input"),
            textStyle =
              TextStyle(
                fontFamily = MonoFontFamily,
                fontSize = fontSizeSp.sp,
                lineHeight = lineHeightSp.sp,
                color = themeColors.defaultText,
              ),
            cursorBrush = SolidColor(themeColors.cursorColor),
            visualTransformation = visualTransformation,
          )
        }
      }
    }

    HorizontalDivider(thickness = 1.dp, color = themeColors.gutterBorder)

    // Quick Clipboard & Code Snippets Accessory Bar
    EditorAccessoryBar(
      themeColors = themeColors,
      onSelectAll = onSelectAll,
      onCopy = onCopy,
      onPaste = onPaste,
      onInsertSnippet = onInsertSnippet,
    )
  }
}

@Composable
private fun EditorAccessoryBar(
  themeColors: EditorThemeColors,
  onSelectAll: () -> Unit,
  onCopy: () -> Unit,
  onPaste: () -> Unit,
  onInsertSnippet: (String) -> Unit,
) {
  val snippets = remember { listOf("  " to "Tab", "<>" to "<>", "{}" to "{}", "()" to "()", ";" to ";", "/" to "/", "=" to "=") }

  LazyRow(
    modifier =
      Modifier
        .fillMaxWidth()
        .background(themeColors.gutterBackground)
        .padding(vertical = 4.dp),
    contentPadding = PaddingValues(horizontal = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    item {
      AccessoryActionChip(
        label = "Select All",
        icon = Icons.Filled.SelectAll,
        themeColors = themeColors,
        onClick = onSelectAll,
        testTag = "editor_select_all_button",
      )
    }
    item {
      AccessoryActionChip(
        label = "Copy",
        icon = Icons.Filled.ContentCopy,
        themeColors = themeColors,
        onClick = onCopy,
        testTag = "editor_copy_button",
      )
    }
    item {
      AccessoryActionChip(
        label = "Paste",
        icon = Icons.Filled.ContentPaste,
        themeColors = themeColors,
        onClick = onPaste,
        testTag = "editor_paste_button",
      )
    }
    items(snippets) { (insertText, label) ->
      Surface(
        onClick = { onInsertSnippet(insertText) },
        shape = RoundedCornerShape(8.dp),
        color = themeColors.activeLineBackground,
        modifier = Modifier.height(34.dp).testTag("editor_snippet_$label"),
      ) {
        Box(
          modifier = Modifier.padding(horizontal = 10.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = label,
            style =
              MaterialTheme.typography.labelSmall.copy(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.SemiBold,
              ),
            color = themeColors.keywordOrTag,
          )
        }
      }
    }
  }
}

@Composable
private fun AccessoryActionChip(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  themeColors: EditorThemeColors,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(8.dp),
    color = themeColors.background,
    modifier = Modifier.height(34.dp).testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = themeColors.activeLineNumber,
        modifier = Modifier.height(15.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = themeColors.defaultText,
      )
    }
  }
}
