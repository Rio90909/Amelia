package com.amelia.ai

import com.amelia.ai.data.ai.AiProvider
import com.amelia.ai.data.ai.AmeliaAiClient
import com.amelia.ai.data.ai.KeyImportParser
import com.amelia.ai.data.ai.ModelCatalog
import com.amelia.ai.data.ai.ModelJob
import com.amelia.ai.data.ai.PricingTier
import com.amelia.ai.data.repository.AmeliaRepository
import com.amelia.ai.data.security.ApiKeyCrypto
import com.amelia.ai.ui.theme.AmeliaAccentTheme
import com.amelia.ai.voice.VoiceCommandRouter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun modelCatalog_matchesRealModelIds_forFirebaseAndKeySlots() {
        assertEquals("3.8-flash", ModelCatalog.shortLabelFor("gemini-3.8-flash"))
        assertEquals("3.5-flash-lite", ModelCatalog.shortLabelFor("gemini-3.5-flash-lite"))
        assertEquals("4-argon", ModelCatalog.shortLabelFor("gemini-4-argon"))
        assertEquals("2.5-flash", ModelCatalog.shortLabelFor("gemini-2.5-flash"))
        assertEquals("2.5-flash-lite", ModelCatalog.shortLabelFor("gemini-2.5-flash-lite"))
        assertEquals(AiProvider.FIREBASE_GEMINI, ModelCatalog.builtInModels.first().provider)
        assertTrue(ModelCatalog.apiVoices.isNotEmpty())
    }

    @Test
    fun universalCatalog_coversAllJobs_andLabelsVideoHonestly() {
        val jobsPresent = ModelCatalog.builtInModels.map { it.job }.toSet()
        ModelJob.entries.forEach { job ->
            assertTrue("Missing job group: $job", job in jobsPresent)
        }

        // Pollinations image model is free with zero API key needed
        val pollinations = ModelCatalog.builtInModels.first { it.provider == AiProvider.POLLINATIONS }
        assertEquals(PricingTier.FREE, pollinations.pricingTier)
        assertFalse(pollinations.provider.requiresApiKey)

        // Video models must be honestly labeled FREE_CREDITS or PAID (never unlimited FREE)
        val videoModels = ModelCatalog.builtInModels.filter { it.job == ModelJob.VIDEO }
        assertTrue(videoModels.isNotEmpty())
        assertTrue(videoModels.none { it.pricingTier == PricingTier.FREE })
    }

    @Test
    fun voiceStopPhrases_triggerFullLiveSessionStop() {
        assertTrue(VoiceCommandRouter.isByeByeStopPhrase("okay bye bye"))
        assertTrue(VoiceCommandRouter.isByeByeStopPhrase("Ok bye bye Amelia"))
        assertTrue(VoiceCommandRouter.isByeByeStopPhrase("bye bye"))
        assertTrue(VoiceCommandRouter.isByeByeStopPhrase("alvida amelia"))
        assertTrue(VoiceCommandRouter.isByeByeStopPhrase("stop listening"))
        assertFalse(VoiceCommandRouter.isByeByeStopPhrase("Hey Amelia, open YouTube"))
    }

    @Test
    fun keyImportSlots_supportAtLeastFiftyUniversalSlots() {
        assertTrue(KeyImportParser.MAX_SLOTS >= 50)
        assertTrue(AiProvider.keySlotProviders.size >= 15)
    }

    @Test
    fun ameliaAiClient_detectsHindiAndEnglish() {
        assertTrue(AmeliaAiClient.looksLikeHindi("नमस्ते अमेलिया, कैसी हो?"))
        assertTrue(AmeliaAiClient.looksLikeHindi("Hey Amelia, kaise ho?"))
        assertFalse(AmeliaAiClient.looksLikeHindi("Open YouTube and play lo-fi beats"))
    }

    @Test
    fun ameliaThemesAndStorageBudget_areConfiguredForV5() {
        assertTrue(AmeliaAccentTheme.entries.size >= 6)
        assertEquals(AmeliaAccentTheme.AMELIA_PINK, AmeliaAccentTheme.fromId("rose_violet"))
        assertEquals(300L * 1024L * 1024L, AmeliaRepository.MAX_LOCAL_MEMORY_BYTES)
    }

    @Test
    fun apiKeyCrypto_roundTripsGracefully() {
        val sample = "AIzaSyTestExampleKey123456"
        val encrypted = ApiKeyCrypto.encrypt(sample)
        assertEquals(sample, ApiKeyCrypto.decrypt(encrypted))
        assertTrue(ApiKeyCrypto.maskForDisplay(encrypted).contains("••••"))
    }
}
