package com.expenseless.app

import com.expenseless.app.domain.GeminiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GeminiStreamingParserTest {

    @Test
    fun `parseSseLine ignores blank lines, comments, and DONE`() {
        assertNull(GeminiStreamingParser.parseSseLine(""))
        assertNull(GeminiStreamingParser.parseSseLine(": keep-alive"))
        assertNull(GeminiStreamingParser.parseSseLine("data: [DONE]"))
    }

    @Test
    fun `parseSseLine filters out thought parts and accumulates visible text`() {
        val acc = GeminiStreamingParser.Accumulator()
        val line1 = """data: {"candidates":[{"content":{"parts":[{"thought":true,"text":"Internal reasoning"},{"text":"Hello "}]}}]}"""
        val line2 = """data: {"candidates":[{"content":{"parts":[{"text":"world!"}]}}]}"""

        val c1 = GeminiStreamingParser.parseSseLine(line1)!!
        val c2 = GeminiStreamingParser.parseSseLine(line2)!!
        assertEquals("Hello ", acc.append(c1))
        assertEquals("Hello world!", acc.append(c2))
        assertEquals("Hello world!", acc.currentText())
    }
}
