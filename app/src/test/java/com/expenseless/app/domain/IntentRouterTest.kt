package com.expenseless.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IntentRouterTest {

    @Test
    fun buildAndParseQuickLogUriWithAmountPlaceAndTrip() {
        val uri = IntentRouter.buildQuickLogUri(amount = 15.5, place = "Blue Bottle", trip = "#Tokyo")
        val route = IntentRouter.parseUri(uri)
        assertTrue(route is IntentRouter.Route.QuickLog)
        val quick = route as IntentRouter.Route.QuickLog
        assertEquals(15.5, quick.amount!!, 0.001)
        assertEquals("Blue Bottle", quick.place)
        assertEquals("#Tokyo", quick.trip)
    }

    @Test
    fun allNfcPresetsParseToKnownRoutes() {
        for ((_, uri) in IntentRouter.NFC_PRESETS) {
            val route = IntentRouter.parseUri(uri)
            assertTrue("Preset URI failed to parse: $uri", route !is IntentRouter.Route.Unknown)
        }
    }
}
