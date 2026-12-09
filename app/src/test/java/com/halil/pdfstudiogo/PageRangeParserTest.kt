package com.halil.pdfstudiogo

import com.halil.pdfstudiogo.engine.PageRangeParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PageRangeParserTest {

    @Test
    fun parsesSimpleRangesAndSingles() {
        val result = PageRangeParser.parse("1-3, 5, 8-9", totalPages = 10)
        assertTrue(result.isSuccess)
        assertEquals(listOf(0, 1, 2, 4, 7, 8), result.getOrThrow())
    }

    @Test
    fun blankExpressionReturnsAllPages() {
        val result = PageRangeParser.parse("   ", totalPages = 4)
        assertTrue(result.isSuccess)
        assertEquals(listOf(0, 1, 2, 3), result.getOrThrow())
    }

    @Test
    fun rejectsOutOfBoundsRange() {
        val result = PageRangeParser.parse("1-12", totalPages = 5)
        assertTrue(result.isFailure)
    }

    @Test
    fun rejectsInvalidTokens() {
        val result = PageRangeParser.parse("1-a, 2", totalPages = 5)
        assertTrue(result.isFailure)
    }
}
