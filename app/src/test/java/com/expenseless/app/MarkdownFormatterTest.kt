package com.expenseless.app

import com.expenseless.app.domain.MarkdownBlock
import com.expenseless.app.domain.MarkdownFormatter
import com.expenseless.app.domain.MarkdownSpan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownFormatterTest {

    @Test
    fun `parses headings including nested bold spans`() {
        val blocks = MarkdownFormatter.parseBlocks(
            """
            # Top Overview
            ### **Budget Pacing** ###
            """.trimIndent()
        )
        assertEquals(2, blocks.size)
        val first = blocks[0] as MarkdownBlock.Heading
        assertEquals(1, first.level)
        assertEquals(listOf(MarkdownSpan("Top Overview")), first.spans)

        val second = blocks[1] as MarkdownBlock.Heading
        assertEquals(3, second.level)
        assertEquals(listOf(MarkdownSpan("Budget Pacing", bold = true)), second.spans)
    }

    @Test
    fun `parses unordered bullets with indents and does not confuse leading italic line as bullet`() {
        val blocks = MarkdownFormatter.parseBlocks(
            """
            - **Groceries**: €120
              * Fresh market
            * *Note*: stay below daily pace

            *Italic standalone line* stays a paragraph
            """.trimIndent()
        )
        assertEquals(4, blocks.size)

        val b0 = blocks[0] as MarkdownBlock.BulletItem
        assertEquals(0, b0.indentLevel)
        assertEquals(
            listOf(
                MarkdownSpan("Groceries", bold = true),
                MarkdownSpan(": €120")
            ),
            b0.spans
        )

        val b1 = blocks[1] as MarkdownBlock.BulletItem
        assertEquals(1, b1.indentLevel)
        assertEquals(listOf(MarkdownSpan("Fresh market")), b1.spans)

        val b2 = blocks[2] as MarkdownBlock.BulletItem
        assertEquals(0, b2.indentLevel)
        assertEquals(
            listOf(
                MarkdownSpan("Note", italic = true),
                MarkdownSpan(": stay below daily pace")
            ),
            b2.spans
        )

        val p = blocks[3] as MarkdownBlock.Paragraph
        assertEquals(
            listOf(
                MarkdownSpan("Italic standalone line", italic = true),
                MarkdownSpan(" stays a paragraph")
            ),
            p.spans
        )
    }

    @Test
    fun `parses numbered lists, quotes, dividers, and fenced code blocks`() {
        val blocks = MarkdownFormatter.parseBlocks(
            """
            1. Cut discretionary café spend
            2) Hold purchase until Nov 26

            > Safe daily limit drops by **€12/day**.

            ---

            ```json
            {"status": "ok"}
            ```
            """.trimIndent()
        )

        assertEquals(5, blocks.size)
        val n1 = blocks[0] as MarkdownBlock.NumberedItem
        assertEquals("1", n1.number)
        assertEquals(listOf(MarkdownSpan("Cut discretionary café spend")), n1.spans)

        val n2 = blocks[1] as MarkdownBlock.NumberedItem
        assertEquals("2", n2.number)
        assertEquals(listOf(MarkdownSpan("Hold purchase until Nov 26")), n2.spans)

        val quote = blocks[2] as MarkdownBlock.Quote
        assertEquals(
            listOf(
                MarkdownSpan("Safe daily limit drops by "),
                MarkdownSpan("€12/day", bold = true),
                MarkdownSpan(".")
            ),
            quote.spans
        )

        assertTrue(blocks[3] is MarkdownBlock.Divider)

        val code = blocks[4] as MarkdownBlock.CodeBlock
        assertEquals("json", code.language)
        assertEquals("""{"status": "ok"}""", code.code)
    }

    @Test
    fun `parses pipe tables and pads missing trailing cells`() {
        val blocks = MarkdownFormatter.parseBlocks(
            """
            | Merchant | Amount | Status |
            | :--- | ---: | :--- |
            | **Smartwatch** | €250 | Scheduled
            | Netflix | €17.99 |
            """.trimIndent()
        )
        assertEquals(1, blocks.size)
        val table = blocks[0] as MarkdownBlock.Table
        assertEquals(3, table.headers.size)
        assertEquals(listOf(MarkdownSpan("Merchant")), table.headers[0])
        assertEquals(2, table.rows.size)
        assertEquals(listOf(MarkdownSpan("Smartwatch", bold = true)), table.rows[0][0])
        assertEquals(listOf(MarkdownSpan("Scheduled")), table.rows[0][2])
        assertEquals(3, table.rows[1].size)
        assertTrue(table.rows[1][2].isEmpty())
    }

    @Test
    fun `parses inline spans, preserves snake_case identifiers, and handles unclosed markers gracefully`() {
        val spans = MarkdownFormatter.parseInlineSpans(
            "**Bold**, *italic*, ***both***, `gemini_3_8_flash`, ~~old~~, [Budget](https://example.com), snake_case_id, and **unclosed"
        )
        assertTrue(spans.any { it.text == "Bold" && it.bold && !it.italic })
        assertTrue(spans.any { it.text == "italic" && it.italic && !it.bold })
        assertTrue(spans.any { it.text == "both" && it.bold && it.italic })
        assertTrue(spans.any { it.text == "gemini_3_8_flash" && it.code })
        assertTrue(spans.any { it.text == "old" && it.strikethrough })
        assertTrue(spans.any { it.text == "Budget" && it.linkUrl == "https://example.com" })
        assertTrue(spans.any { !it.italic && it.text.contains("snake_case_id") })
        assertTrue(spans.any { !it.bold && it.text.contains("**unclosed") })
    }

    @Test
    fun `preserves single line breaks inside stacked key value paragraphs`() {
        val blocks = MarkdownFormatter.parseBlocks(
            """
            Remaining: **€900**
            Daily limit: **€85/day**
            """.trimIndent()
        )
        assertEquals(1, blocks.size)
        val paragraph = blocks[0] as MarkdownBlock.Paragraph
        val joinedText = paragraph.spans.joinToString("") { it.text }
        assertTrue(joinedText.contains("\n"))
        assertEquals("Remaining: €900\nDaily limit: €85/day", joinedText)
    }
}
