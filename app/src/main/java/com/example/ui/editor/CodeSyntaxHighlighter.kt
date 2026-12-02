package com.example.ui.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.example.data.model.FileCategory

data class EditorThemeColors(
  val background: Color,
  val gutterBackground: Color,
  val gutterBorder: Color,
  val lineNumberText: Color,
  val activeLineBackground: Color,
  val activeLineNumber: Color,
  val defaultText: Color,
  val keywordOrTag: Color,
  val attributeOrProperty: Color,
  val stringLiteral: Color,
  val numberOrValue: Color,
  val comment: Color,
  val operatorOrPunctuation: Color,
  val matchHighlightBackground: Color,
  val activeMatchBackground: Color,
  val cursorColor: Color,
)

val DarkEditorTheme =
  EditorThemeColors(
    background = Color(0xFF0B1220),
    gutterBackground = Color(0xFF10192B),
    gutterBorder = Color(0xFF1E293B),
    lineNumberText = Color(0xFF64748B),
    activeLineBackground = Color(0xFF162238),
    activeLineNumber = Color(0xFF60A5FA),
    defaultText = Color(0xFFE2E8F0),
    keywordOrTag = Color(0xFF60A5FA),
    attributeOrProperty = Color(0xFFA78BFA),
    stringLiteral = Color(0xFF34D399),
    numberOrValue = Color(0xFFFBBF24),
    comment = Color(0xFF64748B),
    operatorOrPunctuation = Color(0xFF94A3B8),
    matchHighlightBackground = Color(0x44FBBF24),
    activeMatchBackground = Color(0x88F59E0B),
    cursorColor = Color(0xFF38BDF8),
  )

val LightEditorTheme =
  EditorThemeColors(
    background = Color(0xFFFFFFFF),
    gutterBackground = Color(0xFFF1F5FD),
    gutterBorder = Color(0xFFE2E8F0),
    lineNumberText = Color(0xFF94A3B8),
    activeLineBackground = Color(0xFFEFF6FF),
    activeLineNumber = Color(0xFF155EEF),
    defaultText = Color(0xFF0F172A),
    keywordOrTag = Color(0xFF155EEF),
    attributeOrProperty = Color(0xFF7C3AED),
    stringLiteral = Color(0xFF059669),
    numberOrValue = Color(0xFFD97706),
    comment = Color(0xFF94A3B8),
    operatorOrPunctuation = Color(0xFF475569),
    matchHighlightBackground = Color(0x44FDE047),
    activeMatchBackground = Color(0x88F59E0B),
    cursorColor = Color(0xFF155EEF),
  )

object CodeSyntaxHighlighter {
  private val htmlCommentRegex = Regex("<!--[\\s\\S]*?-->")
  private val htmlTagRegex = Regex("</?[a-zA-Z!][a-zA-Z0-9:-]*|\\s*/?>")
  private val htmlAttrRegex = Regex("\\b([a-zA-Z_:][a-zA-Z0-9._:-]*)(?=\\s*=)")
  private val stringRegex = Regex("\"([^\"\\\\]|\\\\.)*\"|'([^'\\\\]|\\\\.)*'|`([^`\\\\]|\\\\.)*`")
  private val entityRegex = Regex("&[a-zA-Z0-9#]+;")

  private val cssCommentRegex = Regex("/\\*[\\s\\S]*?\\*/")
  private val cssAtRuleRegex = Regex("@[a-zA-Z-]+")
  private val cssSelectorRegex = Regex("(^|\\n|}|,)\\s*([.#]?[a-zA-Z_][a-zA-Z0-9_-]*(?::[a-zA-Z-]+)?)(?=\\s*[,{])")
  private val cssPropertyRegex = Regex("([a-zA-Z-]+)(?=\\s*:)")
  private val cssHexColorRegex = Regex("#[0-9a-fA-F]{3,8}\\b")
  private val numberUnitRegex = Regex("\\b\\d+(\\.\\d+)?(px|rem|em|vh|vw|%|s|ms|deg|fr)?\\b")

  private val jsLineCommentRegex = Regex("//[^\\n]*")
  private val jsKeywordsRegex =
    Regex(
      "\\b(const|let|var|function|return|if|else|for|while|do|switch|case|break|continue|async|await|import|from|export|default|class|extends|new|try|catch|finally|throw|typeof|instanceof|true|false|null|undefined|this|of|in)\\b"
    )
  private val jsBuiltinsRegex =
    Regex("\\b(document|window|console|Math|JSON|Array|Object|Promise|fetch|setTimeout|setInterval|localStorage|alert)\\b")
  private val jsFuncCallRegex = Regex("\\b([a-zA-Z_$][a-zA-Z0-9_$]*)(?=\\s*\\()")

  fun highlight(
    text: String,
    category: FileCategory,
    colors: EditorThemeColors,
    searchMatches: List<IntRange> = emptyList(),
    activeMatchIndex: Int = 0,
  ): AnnotatedString {
    if (text.isEmpty()) return AnnotatedString("")
    return buildAnnotatedString {
      append(text)
      addStyle(SpanStyle(color = colors.defaultText), 0, text.length)

      when (category) {
        FileCategory.HTML -> highlightHtml(text, colors, this)
        FileCategory.CSS -> highlightCss(text, colors, this)
        FileCategory.JS -> highlightJs(text, colors, this)
        else -> Unit
      }

      searchMatches.forEachIndexed { idx, range ->
        if (range.first >= 0 && range.last < text.length && range.first <= range.last) {
          val bg =
            if (idx == activeMatchIndex) colors.activeMatchBackground
            else colors.matchHighlightBackground
          addStyle(SpanStyle(background = bg), range.first, range.last + 1)
        }
      }
    }
  }

  private fun highlightHtml(
    text: String,
    colors: EditorThemeColors,
    builder: AnnotatedString.Builder,
  ) {
    htmlTagRegex.findAll(text).forEach { match ->
      builder.addStyle(
        SpanStyle(color = colors.keywordOrTag, fontWeight = FontWeight.SemiBold),
        match.range.first,
        match.range.last + 1,
      )
    }
    htmlAttrRegex.findAll(text).forEach { match ->
      val group = match.groups[1] ?: return@forEach
      builder.addStyle(
        SpanStyle(color = colors.attributeOrProperty),
        group.range.first,
        group.range.last + 1,
      )
    }
    entityRegex.findAll(text).forEach { match ->
      builder.addStyle(
        SpanStyle(color = colors.numberOrValue),
        match.range.first,
        match.range.last + 1,
      )
    }
    stringRegex.findAll(text).forEach { match ->
      builder.addStyle(
        SpanStyle(color = colors.stringLiteral),
        match.range.first,
        match.range.last + 1,
      )
    }
    htmlCommentRegex.findAll(text).forEach { match ->
      builder.addStyle(
        SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic),
        match.range.first,
        match.range.last + 1,
      )
    }
  }

  private fun highlightCss(
    text: String,
    colors: EditorThemeColors,
    builder: AnnotatedString.Builder,
  ) {
    cssSelectorRegex.findAll(text).forEach { match ->
      val group = match.groups[2] ?: return@forEach
      builder.addStyle(
        SpanStyle(color = colors.keywordOrTag, fontWeight = FontWeight.SemiBold),
        group.range.first,
        group.range.last + 1,
      )
    }
    cssAtRuleRegex.findAll(text).forEach { match ->
      builder.addStyle(
        SpanStyle(color = colors.keywordOrTag, fontWeight = FontWeight.Bold),
        match.range.first,
        match.range.last + 1,
      )
    }
    cssPropertyRegex.findAll(text).forEach { match ->
      val group = match.groups[1] ?: return@forEach
      builder.addStyle(
        SpanStyle(color = colors.attributeOrProperty),
        group.range.first,
        group.range.last + 1,
      )
    }
    numberUnitRegex.findAll(text).forEach { match ->
      builder.addStyle(
        SpanStyle(color = colors.numberOrValue),
        match.range.first,
        match.range.last + 1,
      )
    }
    cssHexColorRegex.findAll(text).forEach { match ->
      builder.addStyle(
        SpanStyle(color = colors.numberOrValue, fontWeight = FontWeight.Medium),
        match.range.first,
        match.range.last + 1,
      )
    }
    stringRegex.findAll(text).forEach { match ->
      builder.addStyle(
        SpanStyle(color = colors.stringLiteral),
        match.range.first,
        match.range.last + 1,
      )
    }
    cssCommentRegex.findAll(text).forEach { match ->
      builder.addStyle(
        SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic),
        match.range.first,
        match.range.last + 1,
      )
    }
  }

  private fun highlightJs(
    text: String,
    colors: EditorThemeColors,
    builder: AnnotatedString.Builder,
  ) {
    jsFuncCallRegex.findAll(text).forEach { match ->
      val group = match.groups[1] ?: return@forEach
      builder.addStyle(
        SpanStyle(color = colors.attributeOrProperty),
        group.range.first,
        group.range.last + 1,
      )
    }
    jsBuiltinsRegex.findAll(text).forEach { match ->
      builder.addStyle(
        SpanStyle(color = colors.attributeOrProperty, fontWeight = FontWeight.Medium),
        match.range.first,
        match.range.last + 1,
      )
    }
    jsKeywordsRegex.findAll(text).forEach { match ->
      builder.addStyle(
        SpanStyle(color = colors.keywordOrTag, fontWeight = FontWeight.SemiBold),
        match.range.first,
        match.range.last + 1,
      )
    }
    numberUnitRegex.findAll(text).forEach { match ->
      builder.addStyle(
        SpanStyle(color = colors.numberOrValue),
        match.range.first,
        match.range.last + 1,
      )
    }
    stringRegex.findAll(text).forEach { match ->
      builder.addStyle(
        SpanStyle(color = colors.stringLiteral),
        match.range.first,
        match.range.last + 1,
      )
    }
    jsLineCommentRegex.findAll(text).forEach { match ->
      builder.addStyle(
        SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic),
        match.range.first,
        match.range.last + 1,
      )
    }
    cssCommentRegex.findAll(text).forEach { match ->
      builder.addStyle(
        SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic),
        match.range.first,
        match.range.last + 1,
      )
    }
  }
}
