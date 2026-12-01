package com.example.finance.domain.translation

interface TranslationEngine {
    /** Idiomas posibles del texto con su confianza, de 0 a 1. */
    suspend fun identify(text: String): Map<String, Float>
    /** Descarga el modelo si hace falta. Lanza una excepción si no se puede traducir. */
    suspend fun translate(text: String, from: String, to: String): String
}
