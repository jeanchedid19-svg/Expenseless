package com.expenseless.app

import com.expenseless.app.data.GeminiAdvisorService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiAdvisorConfigTest {

    @Test
    fun `default model id is gemini-helium`() {
        assertEquals("gemini-helium", GeminiAdvisorService.DEFAULT_MODEL_ID)
        assertEquals("gemini-helium", GeminiAdvisorService.FAST_EXTRACTION_MODEL_ID)
    }

    @Test
    fun `resolveSavedModelId migrates blank and legacy model ids and preserves gemini-4-hydrogen`() {
        assertEquals("gemini-helium", GeminiAdvisorService.resolveSavedModelId(null))
        assertEquals("gemini-helium", GeminiAdvisorService.resolveSavedModelId(""))
        assertEquals("gemini-helium", GeminiAdvisorService.resolveSavedModelId("   "))
        assertEquals("gemini-helium", GeminiAdvisorService.resolveSavedModelId("  gemini-2.5-flash  "))
        assertEquals("gemini-helium", GeminiAdvisorService.resolveSavedModelId("GEMINI-2.0-FLASH"))
        assertEquals("gemini-helium", GeminiAdvisorService.resolveSavedModelId("gemini-1.5-flash"))
        // Fixed silent downgrade bug: gemini-4-hydrogen is preserved!
        assertEquals("gemini-4-hydrogen", GeminiAdvisorService.resolveSavedModelId("gemini-4-hydrogen"))
        assertEquals("gemini-3.8-pro", GeminiAdvisorService.resolveSavedModelId("  gemini-3.8-pro  "))
    }

    @Test
    fun `isModernThinkingModel matches gemini-helium, 3_x, and 4_x`() {
        assertTrue(GeminiAdvisorService.isModernThinkingModel("gemini-helium"))
        assertTrue(GeminiAdvisorService.isModernThinkingModel("GEMINI-HELIUM"))
        assertTrue(GeminiAdvisorService.isModernThinkingModel("gemini-4-hydrogen"))
        assertTrue(GeminiAdvisorService.isModernThinkingModel("gemini-4-neon"))
        assertTrue(GeminiAdvisorService.isModernThinkingModel("gemini-3.8-flash"))
        assertFalse(GeminiAdvisorService.isModernThinkingModel("gemini-2.5-flash"))
        assertFalse(GeminiAdvisorService.isModernThinkingModel("gemini-2.0-flash"))
    }

    @Test
    fun `resolveThinkingConfigEntry supports minimal through xhigh for gemini-helium`() {
        assertEquals("thinkingLevel" to "MINIMAL", GeminiAdvisorService.resolveThinkingConfigEntry("gemini-helium", "minimal"))
        assertEquals("thinkingLevel" to "LOW", GeminiAdvisorService.resolveThinkingConfigEntry("gemini-helium", "low"))
        assertEquals("thinkingLevel" to "MEDIUM", GeminiAdvisorService.resolveThinkingConfigEntry("gemini-helium", "medium"))
        assertEquals("thinkingLevel" to "HIGH", GeminiAdvisorService.resolveThinkingConfigEntry("gemini-helium", "high"))
        assertEquals("thinkingLevel" to "XHIGH", GeminiAdvisorService.resolveThinkingConfigEntry("gemini-helium", "xhigh"))
        assertEquals("thinkingLevel" to "MEDIUM", GeminiAdvisorService.resolveThinkingConfigEntry("gemini-helium", "invalid"))

        // Clamping for models with narrower thinking ranges
        assertEquals("thinkingLevel" to "LOW", GeminiAdvisorService.resolveThinkingConfigEntry("gemini-4-hydrogen", "minimal"))
        assertEquals("thinkingLevel" to "XHIGH", GeminiAdvisorService.resolveThinkingConfigEntry("gemini-4-hydrogen", "xhigh"))
        assertEquals("thinkingLevel" to "MINIMAL", GeminiAdvisorService.resolveThinkingConfigEntry("gemini-3.5-flash-lite", "minimal"))
        assertEquals("thinkingLevel" to "HIGH", GeminiAdvisorService.resolveThinkingConfigEntry("gemini-3.5-flash-lite", "xhigh"))
        assertEquals("thinkingBudget" to 4096, GeminiAdvisorService.resolveThinkingConfigEntry("gemini-2.5-flash", "medium"))
        assertNull(GeminiAdvisorService.resolveThinkingConfigEntry("gemini-2.0-flash", "medium"))
    }

    @Test
    fun `buildModelAttemptChain prioritizes primary model and deduplicates fallback models`() {
        assertEquals(
            listOf("gemini-helium", "gemini-4-hydrogen", "gemini-3.8-flash", "gemini-3.5-flash-lite"),
            GeminiAdvisorService.buildModelAttemptChain("gemini-helium")
        )
        assertEquals(
            listOf("gemini-4-hydrogen", "gemini-helium", "gemini-3.8-flash", "gemini-3.5-flash-lite"),
            GeminiAdvisorService.buildModelAttemptChain("gemini-4-hydrogen")
        )
        assertEquals(
            listOf("gemini-4-neon", "gemini-helium", "gemini-4-hydrogen", "gemini-3.8-flash", "gemini-3.5-flash-lite"),
            GeminiAdvisorService.buildModelAttemptChain("gemini-4-neon")
        )
    }

    @Test
    fun `shouldSendTemperature omits temperature for gemini-helium, 3_x and 4_x models`() {
        assertFalse(GeminiAdvisorService.shouldSendTemperature("gemini-helium"))
        assertFalse(GeminiAdvisorService.shouldSendTemperature("gemini-4-hydrogen"))
        assertFalse(GeminiAdvisorService.shouldSendTemperature("gemini-3.8-flash"))
        assertFalse(GeminiAdvisorService.shouldSendTemperature("gemini-3.5-flash-lite"))
        assertTrue(GeminiAdvisorService.shouldSendTemperature("gemini-2.5-flash"))
        assertTrue(GeminiAdvisorService.shouldSendTemperature("gemini-2.0-flash"))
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

    @Test
    fun `resolveFastExtractionThinkingLevel uses minimal for helium and flash-lite`() {
        assertEquals("minimal", GeminiAdvisorService.resolveFastExtractionThinkingLevel("gemini-helium"))
        assertEquals("minimal", GeminiAdvisorService.resolveFastExtractionThinkingLevel("gemini-3.5-flash-lite"))
        assertEquals("low", GeminiAdvisorService.resolveFastExtractionThinkingLevel("gemini-4-hydrogen"))
        assertEquals("low", GeminiAdvisorService.resolveFastExtractionThinkingLevel("gemini-3.8-flash"))
    }
}
