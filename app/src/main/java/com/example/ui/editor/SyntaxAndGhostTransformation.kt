package com.example.ui.editor

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.example.ui.theme.IdeSyntaxColors

class SyntaxAndGhostTransformation(
  private val language: String,
  private val syntaxColors: IdeSyntaxColors,
  private val cursorOffset: Int,
  private val ghostText: String,
) : VisualTransformation {

  override fun filter(text: AnnotatedString): TransformedText {
    val raw = text.text
    val highlightedOrigin = highlightSourceCode(raw, language, syntaxColors)

    if (ghostText.isEmpty()) {
      return TransformedText(highlightedOrigin, OffsetMapping.Identity)
    }

    val safeCursor = cursorOffset.coerceIn(0, raw.length)
    val ghostLen = ghostText.length
    val origLen = raw.length

    val combined = buildAnnotatedString {
      append(highlightedOrigin.subSequence(0, safeCursor))
      pushStyle(
        SpanStyle(
          color = syntaxColors.ghostText,
          fontStyle = FontStyle.Italic,
        )
      )
      append(ghostText)
      pop()
      append(highlightedOrigin.subSequence(safeCursor, origLen))
    }

    val mapping =
      object : OffsetMapping {
        override fun originalToTransformed(offset: Int): Int {
          val clamped = offset.coerceIn(0, origLen)
          return if (clamped <= safeCursor) clamped else clamped + ghostLen
        }

        override fun transformedToOriginal(offset: Int): Int {
          val clamped = offset.coerceIn(0, origLen + ghostLen)
          return when {
            clamped <= safeCursor -> clamped
            clamped <= safeCursor + ghostLen -> safeCursor
            else -> (clamped - ghostLen).coerceIn(0, origLen)
          }
        }
      }

    return TransformedText(combined, mapping)
  }
}

private val KOTLIN_TS_KEYWORDS =
  Regex(
    """\b(package|import|class|interface|object|fun|val|var|private|public|internal|protected|suspend|override|return|if|else|when|for|while|try|catch|throw|data|sealed|enum|companion|by|lazy|true|false|null|export|async|await|const|let|function|type|from|def|on|jobs|steps|uses|with|run|name)\b"""
  )
private val TYPE_PATTERN = Regex("""\b([A-Z][A-Za-z0-9_]*)\b""")
private val ANNOTATION_PATTERN = Regex("""@[A-Za-z_][A-Za-z0-9_]*""")
private val NUMBER_PATTERN = Regex("""\b\d+(\.\d+)?[Lfd]?\b""")
private val STRING_PATTERN = Regex(""""([^"\\]|\\.)*"""")
private val LINE_COMMENT_PATTERN = Regex("""(//|#).*$""", RegexOption.MULTILINE)
private val BLOCK_COMMENT_PATTERN = Regex("""/\*[\s\S]*?\*/""")

fun highlightSourceCode(
  code: String,
  language: String,
  colors: IdeSyntaxColors,
): AnnotatedString {
  return buildAnnotatedString {
    append(code)
    if (code.isEmpty()) return@buildAnnotatedString

    TYPE_PATTERN.findAll(code).forEach { match ->
      addStyle(
        SpanStyle(color = colors.typeReference),
        match.range.first,
        match.range.last + 1,
      )
    }

    KOTLIN_TS_KEYWORDS.findAll(code).forEach { match ->
      addStyle(
        SpanStyle(color = colors.keyword, fontWeight = FontWeight.SemiBold),
        match.range.first,
        match.range.last + 1,
      )
    }

    NUMBER_PATTERN.findAll(code).forEach { match ->
      addStyle(
        SpanStyle(color = colors.numberLiteral),
        match.range.first,
        match.range.last + 1,
      )
    }

    ANNOTATION_PATTERN.findAll(code).forEach { match ->
      addStyle(
        SpanStyle(color = colors.annotation),
        match.range.first,
        match.range.last + 1,
      )
    }

    STRING_PATTERN.findAll(code).forEach { match ->
      addStyle(
        SpanStyle(color = colors.stringLiteral),
        match.range.first,
        match.range.last + 1,
      )
    }

    if (!language.equals("JSON", ignoreCase = true)) {
      LINE_COMMENT_PATTERN.findAll(code).forEach { match ->
        addStyle(
          SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic),
          match.range.first,
          match.range.last + 1,
        )
      }
      BLOCK_COMMENT_PATTERN.findAll(code).forEach { match ->
        addStyle(
          SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic),
          match.range.first,
          match.range.last + 1,
        )
      }
    }
  }
}
