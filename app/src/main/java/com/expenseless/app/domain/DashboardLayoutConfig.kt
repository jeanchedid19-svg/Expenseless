package com.expenseless.app.domain

/**
 * Pure Kotlin layout configuration for customizable Overview sections and Quick Tools rail (v4.6.1).
 * Zero `android.*` imports so serialization & forward-compatibility stay JVM-testable.
 */
enum class DashboardSectionId(val label: String) {
    HERO_BUDGET("Budget Hero Card"),
    KPI_HIGHLIGHTS("Cycle Highlights Strip"),
    CATEGORY_DONUT("Category Donut"),
    QUICK_TOOLS("Quick Tools Rail"),
    CARD_SPEND("Card Breakdown"),
    SETUP_CHECKLIST("Setup Checklist")
}

enum class QuickToolId(val label: String) {
    NDF("NDF"),
    SPLIT_IN_X("Split in X"),
    ENVELOPES("Envelopes"),
    WHAT_IF("What-If"),
    COOL_OFF("Cool-Off"),
    SPLITS("Splits"),
    MILEAGE("Mileage"),
    FX("Travel FX"),
    CALENDAR("Calendar"),
    GOALS("Goals"),
    RULES("Rules")
}

data class DashboardSectionConfig(
    val id: DashboardSectionId,
    val visible: Boolean = true
)

data class DashboardLayoutConfig(
    val sections: List<DashboardSectionConfig>,
    val pinnedQuickTools: List<QuickToolId>
) {
    fun moveSectionUp(id: DashboardSectionId): DashboardLayoutConfig {
        val idx = sections.indexOfFirst { it.id == id }
        if (idx <= 0) return this
        val mutable = sections.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(idx - 1, item)
        return copy(sections = mutable)
    }

    fun moveSectionDown(id: DashboardSectionId): DashboardLayoutConfig {
        val idx = sections.indexOfFirst { it.id == id }
        if (idx < 0 || idx >= sections.lastIndex) return this
        val mutable = sections.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(idx + 1, item)
        return copy(sections = mutable)
    }

    fun toggleSection(id: DashboardSectionId): DashboardLayoutConfig {
        return copy(
            sections = sections.map { if (it.id == id) it.copy(visible = !it.visible) else it }
        )
    }

    fun toggleQuickTool(id: QuickToolId): DashboardLayoutConfig {
        val mutable = pinnedQuickTools.toMutableList()
        if (id in mutable) {
            mutable.remove(id)
        } else if (mutable.size < MAX_PINNED_TOOLS) {
            mutable.add(id)
        }
        return copy(pinnedQuickTools = mutable)
    }

    fun toJson(): String {
        val sectionsJson = sections.joinToString(",") {
            "{\"id\":\"${it.id.name}\",\"visible\":${it.visible}}"
        }
        val toolsJson = pinnedQuickTools.joinToString(",") { "\"${it.name}\"" }
        return "{\"sections\":[$sectionsJson],\"tools\":[$toolsJson]}"
    }

    companion object {
        const val MAX_PINNED_TOOLS = 6

        fun default(): DashboardLayoutConfig = DashboardLayoutConfig(
            sections = DashboardSectionId.entries.map { DashboardSectionConfig(it, visible = true) },
            pinnedQuickTools = listOf(
                QuickToolId.NDF,
                QuickToolId.SPLIT_IN_X,
                QuickToolId.ENVELOPES,
                QuickToolId.CALENDAR,
                QuickToolId.GOALS,
                QuickToolId.RULES
            )
        )

        fun fromJson(raw: String?): DashboardLayoutConfig {
            if (raw.isNullOrBlank()) return default()
            return try {
                val parsedSections = mutableListOf<DashboardSectionConfig>()
                val seen = mutableSetOf<DashboardSectionId>()
                val sectionRegex = Regex("\"id\"\\s*:\\s*\"([A-Z_]+)\"\\s*,\\s*\"visible\"\\s*:\\s*(true|false)")
                sectionRegex.findAll(raw).forEach { m ->
                    val id = DashboardSectionId.entries.firstOrNull { it.name == m.groupValues[1] }
                    if (id != null && seen.add(id)) {
                        parsedSections.add(DashboardSectionConfig(id, m.groupValues[2] == "true"))
                    }
                }
                // Forward-safe: append any newly added section IDs missing from saved JSON
                DashboardSectionId.entries.forEach { id ->
                    if (seen.add(id)) parsedSections.add(DashboardSectionConfig(id, visible = true))
                }

                val toolsBlockRegex = Regex("\"tools\"\\s*:\\s*\\[(.*?)]")
                val toolsMatch = toolsBlockRegex.find(raw)
                val parsedTools = if (toolsMatch != null) {
                    val toolRegex = Regex("\"([A-Z_0-9]+)\"")
                    toolRegex.findAll(toolsMatch.groupValues[1])
                        .mapNotNull { m -> QuickToolId.entries.firstOrNull { it.name == m.groupValues[1] } }
                        .distinct()
                        .take(MAX_PINNED_TOOLS)
                        .toList()
                } else {
                    default().pinnedQuickTools
                }

                DashboardLayoutConfig(
                    sections = parsedSections.ifEmpty { default().sections },
                    pinnedQuickTools = parsedTools
                )
            } catch (_: Exception) {
                default()
            }
        }
    }
}
