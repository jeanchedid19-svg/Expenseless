package com.expenseless.app

import com.expenseless.app.data.GeminiAdvisorService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiAdvisorConfigTest {

    @Test
    fun `default model id is gemini-3_8-flash`() {
        assertEquals("gemini-3.8-flash", GeminiAdvisorService.DEFAULT_MODEL_ID)
    }

    @Test
    fun `resolveSavedModelId migrates blank and legacy model ids to gemini-3_8-flash`() {
        assertEquals("gemini-3.8-flash", GeminiAdvisorService.resolveSavedModelId(null))
        assertEquals("gemini-3.8-flash", GeminiAdvisorService.resolveSavedModelId(""))
        assertEquals("gemini-3.8-flash", GeminiAdvisorService.resolveSavedModelId("   "))
        assertEquals("gemini-3.8-flash", GeminiAdvisorService.resolveSavedModelId("gemini-4-hydrogen"))
        assertEquals("gemini-3.8-flash", GeminiAdvisorService.resolveSavedModelId("GEMINI-4-HYDROGEN"))
        assertEquals("gemini-3.8-flash", GeminiAdvisorService.resolveSavedModelId("  gemini-2.5-flash  "))
        assertEquals("gemini-3.8-flash", GeminiAdvisorService.resolveSavedModelId("GEMINI-2.5-FLASH"))
        assertEquals("gemini-3.8-pro", GeminiAdvisorService.resolveSavedModelId("gemini-3.8-pro"))
        assertEquals("gemini-3.8-pro", GeminiAdvisorService.resolveSavedModelId("  gemini-3.8-pro  "))
    }

    @Test
    fun `resolveThinkingConfigEntry uses thinkingLevel for 3_x and 4_x, thinkingBudget for 2_5, and omits others`() {
        assertEquals("thinkingLevel" to "LOW", GeminiAdvisorService.resolveThinkingConfigEntry("gemini-3.8-flash", "low"))
        assertEquals("thinkingLevel" to "MEDIUM", GeminiAdvisorService.resolveThinkingConfigEntry("gemini-3.8-flash", "medium"))
        assertEquals("thinkingLevel" to "HIGH", GeminiAdvisorService.resolveThinkingConfigEntry("gemini-3.8-flash", "high"))
        assertEquals("thinkingLevel" to "MEDIUM", GeminiAdvisorService.resolveThinkingConfigEntry("gemini-3.8-flash", "invalid"))

        assertEquals("thinkingLevel" to "MEDIUM", GeminiAdvisorService.resolveThinkingConfigEntry("gemini-4-hydrogen", "medium"))
        assertEquals("thinkingBudget" to 4096, GeminiAdvisorService.resolveThinkingConfigEntry("gemini-2.5-flash", "medium"))

        assertNull(GeminiAdvisorService.resolveThinkingConfigEntry("gemini-2.0-flash", "medium"))
    }

    @Test
    fun `buildModelAttemptChain prioritizes primary model and deduplicates fallback models`() {
        assertEquals(
            listOf("gemini-3.8-flash", "gemini-3.6-flash", "gemini-3.5-flash-lite"),
            GeminiAdvisorService.buildModelAttemptChain("gemini-3.8-flash")
        )
        assertEquals(
            listOf("gemini-3.6-flash", "gemini-3.8-flash", "gemini-3.5-flash-lite"),
            GeminiAdvisorService.buildModelAttemptChain("gemini-3.6-flash")
        )
        assertEquals(
            listOf("gemini-3.8-pro", "gemini-3.8-flash", "gemini-3.6-flash", "gemini-3.5-flash-lite"),
            GeminiAdvisorService.buildModelAttemptChain("gemini-3.8-pro")
        )
    }

    @Test
    fun `overload and fallback rules retry 503 and spare auth or client errors`() {
        assertTrue(GeminiAdvisorService.isTransientOverloadStatus(503))
        assertTrue(GeminiAdvisorService.isTransientOverloadStatus(500))
        assertTrue(GeminiAdvisorService.isTransientOverloadStatus(502))
        assertTrue(GeminiAdvisorService.isTransientOverloadStatus(504))
        assertFalse(GeminiAdvisorService.isTransientOverloadStatus(429))
        assertFalse(GeminiAdvisorService.isTransientOverloadStatus(404))
        assertFalse(GeminiAdvisorService.isTransientOverloadStatus(403))
        assertFalse(GeminiAdvisorService.isTransientOverloadStatus(401))
        assertFalse(GeminiAdvisorService.isTransientOverloadStatus(400))

        assertTrue(GeminiAdvisorService.shouldFallbackToNextModel(503, isPrimaryModel = true, isKnownFallbackModel = true))
        assertTrue(GeminiAdvisorService.shouldFallbackToNextModel(429, isPrimaryModel = true, isKnownFallbackModel = true))
        assertFalse(GeminiAdvisorService.shouldFallbackToNextModel(401, isPrimaryModel = true, isKnownFallbackModel = true))
        assertFalse(GeminiAdvisorService.shouldFallbackToNextModel(403, isPrimaryModel = true, isKnownFallbackModel = true))
        assertFalse(GeminiAdvisorService.shouldFallbackToNextModel(400, isPrimaryModel = true, isKnownFallbackModel = true))
        assertFalse(GeminiAdvisorService.shouldFallbackToNextModel(404, isPrimaryModel = true, isKnownFallbackModel = false))
        assertTrue(GeminiAdvisorService.shouldFallbackToNextModel(404, isPrimaryModel = true, isKnownFallbackModel = true))
        assertTrue(GeminiAdvisorService.shouldFallbackToNextModel(404, isPrimaryModel = false, isKnownFallbackModel = true))
    }

    @Test
    fun `shouldSendTemperature omits temperature for Gemini 3 and 4 models`() {
        assertFalse(GeminiAdvisorService.shouldSendTemperature("gemini-3.8-flash"))
        assertFalse(GeminiAdvisorService.shouldSendTemperature("gemini-3.6-flash"))
        assertFalse(GeminiAdvisorService.shouldSendTemperature("gemini-3.5-flash-lite"))
        assertTrue(GeminiAdvisorService.shouldSendTemperature("gemini-2.5-flash"))
        assertTrue(GeminiAdvisorService.shouldSendTemperature("gemini-2.0-flash"))
    }

    @Test
    fun `shouldRetryWithoutGroundingTools retries HTTP 400, 429, and 403 when grounding is enabled`() {
        assertTrue(GeminiAdvisorService.shouldRetryWithoutGroundingTools(400, groundingEnabled = true))
        assertTrue(GeminiAdvisorService.shouldRetryWithoutGroundingTools(429, groundingEnabled = true))
        assertTrue(GeminiAdvisorService.shouldRetryWithoutGroundingTools(403, groundingEnabled = true))
        assertFalse(GeminiAdvisorService.shouldRetryWithoutGroundingTools(400, groundingEnabled = false))
        assertFalse(GeminiAdvisorService.shouldRetryWithoutGroundingTools(429, groundingEnabled = false))
        assertFalse(GeminiAdvisorService.shouldRetryWithoutGroundingTools(503, groundingEnabled = true))
        assertFalse(GeminiAdvisorService.shouldRetryWithoutGroundingTools(404, groundingEnabled = true))
        assertFalse(GeminiAdvisorService.shouldRetryWithoutGroundingTools(401, groundingEnabled = true))
    }
}
