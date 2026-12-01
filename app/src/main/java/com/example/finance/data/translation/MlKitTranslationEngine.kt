package com.example.finance.data.translation

import com.example.finance.domain.translation.TranslationEngine
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentificationOptions
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

@Singleton
class MlKitTranslationEngine @Inject constructor() : TranslationEngine {

    private val identifier by lazy {
        LanguageIdentification.getClient(
            LanguageIdentificationOptions.Builder().setConfidenceThreshold(0.01f).build()
        )
    }

    private val translators = mutableMapOf<Pair<String, String>, Translator>()

    override suspend fun identify(text: String): Map<String, Float> =
        identifier.identifyPossibleLanguages(text).await()
            .associate { it.languageTag to it.confidence }

    override suspend fun translate(text: String, from: String, to: String): String {
        val translator = synchronized(translators) {
            translators.getOrPut(from to to) {
                Translation.getClient(
                    TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build()
                )
            }
        }
        // Los modelos pesan unos 30 MB: solo por Wi-Fi. Sin él, la tarea quedaría esperando.
        val downloaded = withTimeoutOrNull(DOWNLOAD_TIMEOUT_MILLIS) {
            translator.downloadModelIfNeeded(DownloadConditions.Builder().requireWifi().build()).await()
            true
        }
        check(downloaded == true) { "El modelo de idioma aún no está disponible" }
        return translator.translate(text).await()
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { continuation.resume(it) }
        addOnFailureListener { continuation.resumeWithException(it) }
        addOnCanceledListener { continuation.cancel() }
    }

    private companion object {
        const val DOWNLOAD_TIMEOUT_MILLIS = 60_000L
    }
}
