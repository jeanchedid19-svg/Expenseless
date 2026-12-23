package com.expenseless.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityPageHelperTest {

    @Test
    fun paginationOffsetHasMoreAndDedupMergeWork() {
        assertEquals(0, ActivityPageHelper.computeOffset(0, 50))
        assertEquals(50, ActivityPageHelper.computeOffset(1, 50))
        assertEquals(0, ActivityPageHelper.computeOffset(-2, 50))
        assertTrue(ActivityPageHelper.hasMore(50, 120))
        assertFalse(ActivityPageHelper.hasMore(120, 120))

        val merged = ActivityPageHelper.mergePage(
            existing = listOf("a", "b", "c"),
            nextPage = listOf("b", "c", "d", "e"),
            idSelector = { it }
        )
        assertEquals(listOf("a", "b", "c", "d", "e"), merged)
    }
}
