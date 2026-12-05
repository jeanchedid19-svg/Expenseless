package com.expenseless.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.expenseless.app.domain.MarkdownBlock
import com.expenseless.app.domain.MarkdownFormatter
import com.expenseless.app.domain.MarkdownSpan

@Composable
fun GeminiMarkdownContent(
    markdown: String,
    accentColor: Color,
    isNothingTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val blocks = remember(markdown) { MarkdownFormatter.parseBlocks(markdown) }
    val baseColor = MaterialTheme.colorScheme.onSurface
    val codeBackground = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)
    val cardCorner = if (isNothingTheme) 8.dp else 12.dp
    val bodyStyle = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp)

    SelectionContainer(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            blocks.forEachIndexed { index, block ->
                when (block) {
                    is MarkdownBlock.Heading -> {
                        val topPad = if (index > 0) 4.dp else 0.dp
                        val fontSize = if (block.level <= 2) 15.sp else 14.sp
                        Text(
                            text = buildMarkdownAnnotatedString(
                                spans = block.spans,
                                baseColor = accentColor,
                                accentColor = accentColor,
                                codeBackground = codeBackground
                            ),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = fontSize,
                                fontWeight = FontWeight.Bold,
                                fontFamily = if (isNothingTheme) FontFamily.Monospace else FontFamily.SansSerif,
                                lineHeight = 20.sp
                            ),
                            color = accentColor,
                            modifier = Modifier.padding(top = topPad)
                        )
                    }

                    is MarkdownBlock.Paragraph -> {
                        Text(
                            text = buildMarkdownAnnotatedString(
                                spans = block.spans,
                                baseColor = baseColor,
                                accentColor = accentColor,
                                codeBackground = codeBackground
                            ),
                            style = bodyStyle,
                            color = baseColor
                        )
                    }

                    is MarkdownBlock.BulletItem -> {
                        val bulletGlyph = when {
                            isNothingTheme && block.indentLevel > 0 -> "·"
                            isNothingTheme -> "▪"
                            block.indentLevel > 0 -> "◦"
                            else -> "•"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = if (block.indentLevel > 0) 16.dp else 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = bulletGlyph,
                                style = bodyStyle.copy(fontWeight = FontWeight.Bold),
                                color = accentColor
                            )
                            Text(
                                text = buildMarkdownAnnotatedString(
                                    spans = block.spans,
                                    baseColor = baseColor,
                                    accentColor = accentColor,
                                    codeBackground = codeBackground
                                ),
                                style = bodyStyle,
                                color = baseColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    is MarkdownBlock.NumberedItem -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = if (block.indentLevel > 0) 16.dp else 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${block.number}.",
                                style = bodyStyle.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                ),
                                color = accentColor
                            )
                            Text(
                                text = buildMarkdownAnnotatedString(
                                    spans = block.spans,
                                    baseColor = baseColor,
                                    accentColor = accentColor,
                                    codeBackground = codeBackground
                                ),
                                style = bodyStyle,
                                color = baseColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    is MarkdownBlock.Quote -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(cardCorner),
                            color = accentColor.copy(alpha = 0.08f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .fillMaxHeight()
                                        .background(accentColor)
                                )
                                Text(
                                    text = buildMarkdownAnnotatedString(
                                        spans = block.spans,
                                        baseColor = baseColor,
                                        accentColor = accentColor,
                                        codeBackground = codeBackground
                                    ),
                                    style = bodyStyle,
                                    color = baseColor,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    is MarkdownBlock.CodeBlock -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(cardCorner),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                text = block.code,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 18.sp
                                ),
                                color = baseColor,
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(10.dp)
                            )
                        }
                    }

                    is MarkdownBlock.Table -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(cardCorner),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(accentColor.copy(alpha = 0.12f))
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    block.headers.forEach { cellSpans ->
                                        Text(
                                            text = buildMarkdownAnnotatedString(
                                                spans = cellSpans,
                                                baseColor = baseColor,
                                                accentColor = accentColor,
                                                codeBackground = codeBackground
                                            ),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = baseColor,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                block.rows.forEach { rowCells ->
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowCells.forEach { cellSpans ->
                                            Text(
                                                text = buildMarkdownAnnotatedString(
                                                    spans = cellSpans,
                                                    baseColor = baseColor,
                                                    accentColor = accentColor,
                                                    codeBackground = codeBackground
                                                ),
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    lineHeight = 18.sp
                                                ),
                                                color = baseColor,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    MarkdownBlock.Divider -> {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        )
                    }
                }
            }
        }
    }
}

private fun buildMarkdownAnnotatedString(
    spans: List<MarkdownSpan>,
    baseColor: Color,
    accentColor: Color,
    codeBackground: Color
): AnnotatedString = buildAnnotatedString {
    spans.forEach { span ->
        val needsStyle = span.bold || span.italic || span.code || span.strikethrough || span.linkUrl != null
        if (!needsStyle) {
            append(span.text)
        } else {
            val decoration = when {
                span.strikethrough && span.linkUrl != null ->
                    TextDecoration.combine(listOf(TextDecoration.LineThrough, TextDecoration.Underline))
                span.strikethrough -> TextDecoration.LineThrough
                span.linkUrl != null -> TextDecoration.Underline
                else -> null
            }
            withStyle(
                SpanStyle(
                    color = if (span.linkUrl != null) accentColor else baseColor,
                    fontWeight = if (span.bold) FontWeight.Bold else null,
                    fontStyle = if (span.italic) FontStyle.Italic else null,
                    fontFamily = if (span.code) FontFamily.Monospace else null,
                    background = if (span.code) codeBackground else Color.Unspecified,
                    textDecoration = decoration
                )
            ) {
                append(span.text)
            }
        }
    }
}
