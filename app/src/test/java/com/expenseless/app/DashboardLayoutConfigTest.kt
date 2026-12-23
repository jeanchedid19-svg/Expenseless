package com.expenseless.app

import com.expenseless.app.domain.DashboardLayoutConfig
import com.expenseless.app.domain.DashboardSectionId
import com.expenseless.app.domain.QuickToolId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardLayoutConfigTest {

    @Test
    fun roundTripPreservesOrderVisibilityAndTools() {
        val modified = DashboardLayoutConfig.default()
            .moveSectionUp(DashboardSectionId.CATEGORY_DONUT)
            .toggleSection(DashboardSectionId.SETUP_CHECKLIST)
        val restored = DashboardLayoutConfig.fromJson(modified.toJson())
        assertEquals(modified.sections, restored.sections)
        assertEquals(modified.pinnedQuickTools, restored.pinnedQuickTools)
        assertFalse(restored.sections.first { it.id == DashboardSectionId.SETUP_CHECKLIST }.visible)
    }

    @Test
    fun forwardSafeImportAppendsMissingSections() {
        val partial = """{"sections":[{"id":"CATEGORY_DONUT","visible":true}],"tools":["NDF","RULES"]}"""
        val parsed = DashboardLayoutConfig.fromJson(partial)
        assertEquals(DashboardSectionId.CATEGORY_DONUT, parsed.sections.first().id)
        assertEquals(DashboardSectionId.entries.size, parsed.sections.size)
        assertEquals(listOf(QuickToolId.NDF, QuickToolId.RULES), parsed.pinnedQuickTools)
    }

    @Test
    fun pinnedQuickToolsCappedAtSix() {
        var config = DashboardLayoutConfig.default().copy(pinnedQuickTools = emptyList())
        QuickToolId.entries.forEach { config = config.toggleQuickTool(it) }
        assertTrue(config.pinnedQuickTools.size == DashboardLayoutConfig.MAX_PINNED_TOOLS)
    }
}
