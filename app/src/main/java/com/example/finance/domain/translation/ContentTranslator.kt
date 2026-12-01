package com.example.finance.domain.translation

import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Traduce textos escritos por las personas, solo para mostrarlos: nunca se guarda ni se
 * sincroniza una traducción.
 */
@Singleton
class ContentTranslator @Inject constructor(private val engine: TranslationEngine) {

    private data class Key(val text: String, val target: String)

    /** Valor vacío: no necesita traducción. */
    private val cache = ConcurrentHashMap<Key, String>()
    private val mutex = Mutex()

    fun cached(text: String, target: String): String? = cache[Key(text, target)]?.ifEmpty { null }

    /** La traducción, o null si debe mostrarse el original. */
    suspend fun translate(text: String, target: String): String? {
        val source = when (target) {
            "es" -> "en"
            "en" -> "es"
            else -> return null
        }
        if (text.count { it.isLetter() } < MIN_LETTERS) return null

        val key = Key(text, target)
        return mutex.withLock {
            cache[key]?.let { return@withLock it.ifEmpty { null } }
            try {
                val languages = engine.identify(text)
                val confidence = languages[source] ?: 0f
                // Ante la duda (nombres propios, marcas) se deja el original.
                val result = if (confidence >= MIN_CONFIDENCE && confidence > (languages[target] ?: 0f)) {
                    engine.translate(text, source, target).takeUnless { it.equals(text, ignoreCase = true) }
                } else {
                    null
                }
                cache[key] = result.orEmpty()
                result
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null // Sin modelo o sin conexión: se reintenta la próxima vez.
            }
        }
    }

    private companion object {
        const val MIN_LETTERS = 3
        const val MIN_CONFIDENCE = 0.5f
    }
}
