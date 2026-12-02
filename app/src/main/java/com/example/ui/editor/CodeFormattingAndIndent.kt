package com.example.ui.editor

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.data.model.FileCategory

object CodeFormattingAndIndent {
  private val htmlVoidTags =
    setOf(
      "area", "base", "br", "col", "embed", "hr", "img", "input",
      "link", "meta", "param", "source", "track", "wbr", "!doctype",
    )

  /**
   * Detects when a single newline '\n' was inserted by the user and applies smart auto-indentation
   * preserving the previous line's indent plus +2 spaces after '{', '(', '[' or open HTML tags.
   */
  fun applyAutoIndentIfNewlineInserted(
    oldText: String,
    newValue: TextFieldValue,
  ): TextFieldValue {
    val newText = newValue.text
    if (newText.length != oldText.length + 1) return newValue
    val cursor = newValue.selection.start
    if (cursor <= 0 || cursor > newText.length) return newValue
    if (newText[cursor - 1] != '\n') return newValue

    // Verify insertion at cursor - 1
    val before = newText.substring(0, cursor - 1)
    val after = newText.substring(cursor)
    if (before + after != oldText) return newValue

    val prevLineStart = before.lastIndexOf('\n').let { if (it < 0) 0 else it + 1 }
    val prevLine = before.substring(prevLineStart)
    val baseIndent = prevLine.takeWhile { it == ' ' || it == '\t' }
    val trimmedPrev = prevLine.trimEnd()

    val shouldIncreaseIndent =
      trimmedPrev.endsWith("{") ||
        trimmedPrev.endsWith("(") ||
        trimmedPrev.endsWith("[") ||
        isOpeningHtmlTagLine(trimmedPrev)

    val extraIndent = if (shouldIncreaseIndent) "  " else ""
    val indentToInsert = baseIndent + extraIndent
    if (indentToInsert.isEmpty()) return newValue

    val resultText = before + "\n" + indentToInsert + after
    val newCursor = cursor + indentToInsert.length
    return TextFieldValue(
      text = resultText,
      selection = TextRange(newCursor),
    )
  }

  private fun isOpeningHtmlTagLine(line: String): Boolean {
    val clean = line.trim()
    if (!clean.startsWith("<") || clean.startsWith("</") || clean.startsWith("<!")) {
      return false
    }
    if (clean.endsWith("/>")) return false
    val tagMatch = Regex("^<([a-zA-Z0-9-]+)").find(clean) ?: return false
    val tagName = tagMatch.groupValues[1].lowercase()
    if (tagName in htmlVoidTags) return false
    // Only indent if not closed on the same line
    return !clean.contains("</$tagName>")
  }

  fun formatCode(content: String, category: FileCategory): String =
    when (category) {
      FileCategory.HTML -> formatHtml(content)
      FileCategory.CSS -> formatCssOrJs(content, isCss = true)
      FileCategory.JS -> formatCssOrJs(content, isCss = false)
      else -> content
    }

  private fun formatHtml(raw: String): String {
    val lines =
      raw.replace("\r\n", "\n")
        .replace(Regex(">\\s*<"), ">\n<")
        .lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    val sb = StringBuilder()
    var indentLevel = 0
    lines.forEach { line ->
      val isClosing = line.startsWith("</")
      if (isClosing && indentLevel > 0) {
        indentLevel--
      }
      sb.append("  ".repeat(indentLevel)).append(line).append('\n')
      if (!isClosing && isOpeningHtmlTagLine(line) && !line.endsWith("/>")) {
        indentLevel++
      }
    }
    return sb.toString().trimEnd()
  }

  private fun formatCssOrJs(raw: String, isCss: Boolean): String {
    val normalized =
      raw.replace("\r\n", "\n")
        .let { text ->
          if (isCss) {
            text.replace(Regex("\\s*\\{\\s*"), " {\n")
              .replace(Regex(";\\s*(?!\\n)"), ";\n")
              .replace(Regex("\\s*}\\s*"), "\n}\n")
          } else {
            text
          }
        }

    val sb = StringBuilder()
    var indent = 0
    normalized.lines().forEach { rawLine ->
      val line = rawLine.trim()
      if (line.isEmpty()) return@forEach
      if (line.startsWith("}") || line.startsWith("]")) {
        indent = (indent - 1).coerceAtLeast(0)
      }
      sb.append("  ".repeat(indent)).append(line).append('\n')
      if (line.endsWith("{") || line.endsWith("[")) {
        indent++
      }
    }
    return sb.toString().trimEnd()
  }

  fun findAllMatches(
    text: String,
    query: String,
    matchCase: Boolean,
  ): List<IntRange> {
    if (query.isEmpty() || text.isEmpty()) return emptyList()
    val matches = mutableListOf<IntRange>()
    var index = text.indexOf(query, startIndex = 0, ignoreCase = !matchCase)
    while (index >= 0) {
      matches.add(index until (index + query.length))
      index = text.indexOf(query, startIndex = index + query.length.coerceAtLeast(1), ignoreCase = !matchCase)
    }
    return matches
  }

  fun replaceMatch(
    text: String,
    range: IntRange,
    replacement: String,
  ): String {
    if (range.first < 0 || range.last >= text.length || range.first > range.last) return text
    return text.substring(0, range.first) + replacement + text.substring(range.last + 1)
  }

  fun replaceAllMatches(
    text: String,
    query: String,
    replacement: String,
    matchCase: Boolean,
  ): Pair<String, Int> {
    val matches = findAllMatches(text, query, matchCase)
    if (matches.isEmpty()) return text to 0
    val sb = StringBuilder()
    var lastEnd = 0
    matches.forEach { range ->
      sb.append(text, lastEnd, range.first)
      sb.append(replacement)
      lastEnd = range.last + 1
    }
    sb.append(text, lastEnd, text.length)
    return sb.toString() to matches.size
  }
}
