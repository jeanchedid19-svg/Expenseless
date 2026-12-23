package com.expenseless.app

import com.expenseless.app.widget.EnvelopeWidgetRow
import com.expenseless.app.widget.WidgetDataLoader
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetDataLoaderTest {

    @Test
    fun masksWidgetAmountWhenEnabled() {
        assertEquals("•••• €", WidgetDataLoader.formatWidgetAmount(42.5, "€", masked = true))
        assertEquals("42.50 €", WidgetDataLoader.formatWidgetAmount(42.5, "€", masked = false))
    }

    @Test
    fun prioritizesHighestUtilizationEnvelopes() {
        val rows = listOf(
            EnvelopeWidgetRow("Food", 50.0, 200.0, 150.0, 25),
            EnvelopeWidgetRow("Dining", 190.0, 200.0, 10.0, 95),
            EnvelopeWidgetRow("Travel", 120.0, 200.0, 80.0, 60)
        )
        val top = WidgetDataLoader.selectTopEnvelopes(rows, limit = 2)
        assertEquals(listOf("Dining", "Travel"), top.map { it.name })
    }
}
