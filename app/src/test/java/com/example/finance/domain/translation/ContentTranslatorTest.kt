package com.example.finance.domain.translation

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContentTranslatorTest {

    private var calls = 0
    private var fail = false
    private var languages = mapOf("es" to 0.9f)
    private val translator = ContentTranslator(object : TranslationEngine {
        override suspend fun identify(text: String) = languages
        override suspend fun translate(text: String, from: String, to: String): String {
            calls++
            check(!fail)
            return "$from>$to:$text"
        }
    })

    private fun translate(text: String, target: String) = runBlocking { translator.translate(text, target) }

    @Test
    fun translatesOnceIntoTheOtherLanguage() {
        assertEquals("es>en:Comida", translate("Comida", "en"))
        assertEquals("es>en:Comida", translate("Comida", "en"))
        assertEquals(1, calls)
    }

    @Test
    fun keepsTextAlreadyInTheTargetLanguage() {
        assertNull(translate("Comida", "es"))
        assertEquals(0, calls)
    }

    @Test
    fun keepsTextWithDoubtfulLanguage() {
        languages = mapOf("es" to 0.3f, "und" to 0.6f)
        assertNull(translate("Walmart", "en"))
        assertEquals(0, calls)
    }

    @Test
    fun retriesAfterAFailure() {
        fail = true
        assertNull(translate("Comida", "en"))
        fail = false
        assertEquals("es>en:Comida", translate("Comida", "en"))
    }
}
