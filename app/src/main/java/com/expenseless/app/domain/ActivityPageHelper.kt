package com.expenseless.app.domain

/**
 * Pure Kotlin SQL pagination helper for Activity search.
 * Zero `android.*` imports.
 */
object ActivityPageHelper {
    const val DEFAULT_PAGE_SIZE = 50

    fun computeOffset(pageIndex: Int, pageSize: Int = DEFAULT_PAGE_SIZE): Int {
        val safePage = pageIndex.coerceAtLeast(0)
        val safeSize = pageSize.coerceAtLeast(1)
        return safePage * safeSize
    }

    fun hasMore(loadedCount: Int, totalCount: Int): Boolean {
        return loadedCount < totalCount
    }

    fun <T> mergePage(
        existing: List<T>,
        nextPage: List<T>,
        idSelector: (T) -> String
    ): List<T> {
        if (existing.isEmpty()) return nextPage.distinctBy(idSelector)
        if (nextPage.isEmpty()) return existing
        val seen = existing.mapTo(LinkedHashSet()) { idSelector(it) }
        val result = ArrayList<T>(existing.size + nextPage.size)
        result.addAll(existing)
        for (item in nextPage) {
            if (seen.add(idSelector(item))) {
                result.add(item)
            }
        }
        return result
    }
}
