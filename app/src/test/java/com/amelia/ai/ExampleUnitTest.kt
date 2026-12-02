package com.amelia.ai

import com.amelia.ai.data.ai.AiProvider
import com.amelia.ai.data.ai.AmeliaAiClient
import com.amelia.ai.data.ai.ModelCatalog
import com.amelia.ai.data.repository.AmeliaRepository
import com.amelia.ai.data.security.ApiKeyCrypto
import com.amelia.ai.ui.theme.AmeliaAccentTheme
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
    fun ameliaAiClient_detectsHindiAndEnglish() {
        assertTrue(AmeliaAiClient.looksLikeHindi("नमस्ते अमेलिया, कैसी हो?"))
        assertTrue(AmeliaAiClient.looksLikeHindi("Hey Amelia, kaise ho?"))
        assertFalse(AmeliaAiClient.looksLikeHindi("Open YouTube and play lo-fi beats"))
    }

    @Test
    fun ameliaThemesAndStorageBudget_areConfiguredForV4() {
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
