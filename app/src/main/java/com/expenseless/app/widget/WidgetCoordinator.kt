package com.expenseless.app.widget

import android.content.Context

/**
 * Coordinates refreshes across all Expenseless home screen widget providers.
 */
object WidgetCoordinator {
    fun updateAllWidgets(context: Context) {
        ExpenselessWidgetProvider.updateAllWidgets(context)
        QuickLogWidgetProvider.updateAll(context)
        EnvelopesWidgetProvider.updateAll(context)
        NetWorthSparklineWidgetProvider.updateAll(context)
    }
}
