package com.amelia.ai

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.amelia.ai.data.ai.KeyImportParser
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Amelia", appName)
    }

    @Test
    fun `key import parser loads all four free providers from sample json`() {
        val result = KeyImportParser.parseJson(KeyImportParser.sampleJsonGuide)
        assertEquals(4, result.slots.size)
        assertEquals("GEMINI", result.slots[0].provider)
        assertEquals("GROQ", result.slots[1].provider)
        assertEquals("OPENROUTER", result.slots[2].provider)
        assertEquals("HUGGINGFACE", result.slots[3].provider)
    }
}
