package com.amelia.ai

import com.amelia.ai.data.ai.AmeliaAiClient
import com.amelia.ai.voice.SpokenNumberParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun spokenNumberParser_parsesDigitsWordsCompoundAndHindi() {
        assertEquals(7, SpokenNumberParser.parseNumber("7"))
        assertEquals(7, SpokenNumberParser.parseNumber("seven"))
        assertEquals(24, SpokenNumberParser.parseNumber("twenty four"))
        assertEquals(32, SpokenNumberParser.parseNumber("thirty-two"))
        assertEquals(7, SpokenNumberParser.parseNumber("सात"))
        assertEquals(14, SpokenNumberParser.parseNumber("चौदह"))
        assertEquals(4, SpokenNumberParser.parseNumber("for", allowHomophones = true))
        assertNull(SpokenNumberParser.parseNumber("for", allowHomophones = false))
        assertNull(SpokenNumberParser.parseNumber("hello amelia"))
    }

    @Test
    fun ameliaAiClient_detectsHindiAndEnglish() {
        assertTrue(AmeliaAiClient.looksLikeHindi("नमस्ते अमेलिया, कैसी हो?"))
        assertTrue(AmeliaAiClient.looksLikeHindi("Hey Amelia, kaise ho?"))
        assertFalse(AmeliaAiClient.looksLikeHindi("Open YouTube and show numbers"))
    }
}
