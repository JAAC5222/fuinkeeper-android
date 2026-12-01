package com.example.finance.presentation.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.finance.R
import com.example.finance.domain.translation.ContentTranslator

/** null cuando la traducción está desactivada. */
val LocalContentTranslator = staticCompositionLocalOf<ContentTranslator?> { null }

/** La traducción de [text] al idioma de la app, o null mientras deba verse el original. */
@Composable
private fun translationOf(text: String): String? {
    val translator = LocalContentTranslator.current ?: return null
    val language = LocalConfiguration.current.locales[0].language
    return key(translator, text, language) {
        val translation by produceState(translator.cached(text, language)) {
            value = translator.translate(text, language)
        }
        translation
    }
}

/**
 * Muestra textos traducidos y, junto a ellos, la atribución que exige Google
 * (https://cloud.google.com/translate/attribution). Toda traducción visible debe pasar por aquí.
 * [content] recibe los textos en el mismo orden que [texts].
 */
@Composable
fun TranslatedContent(
    texts: List<String>,
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    /** Fondo sobre el que va el distintivo; decide si se usa la versión a color o la blanca. */
    onDarkBackground: Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f,
    /** En false se muestra el original; úsalo si algo va a cubrir el distintivo. */
    enabled: Boolean = true,
    content: @Composable ColumnScope.(shown: List<String>) -> Unit
) {
    val translations = texts.map { text -> key(text) { translationOf(text).takeIf { enabled } } }
    var showOriginal by rememberSaveable { mutableStateOf(false) }

    Column(modifier, verticalArrangement = verticalArrangement) {
        content(texts.mapIndexed { index, text -> translations[index].takeUnless { showOriginal } ?: text })
        if (translations.any { it != null }) {
            // El distintivo oficial se muestra completo y sin alterar (colores, proporción).
            if (!showOriginal) {
                Image(
                    painter = painterResource(
                        if (onDarkBackground) R.drawable.google_translate_white
                        else R.drawable.google_translate_color
                    ),
                    contentDescription = "powered by Google Translate",
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            Text(
                stringResource(
                    if (showOriginal) R.string.translation_translate_with_google
                    else R.string.translation_show_original
                ),
                style = MaterialTheme.typography.labelSmall,
                color = if (onDarkBackground) Color.White else MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable { showOriginal = !showOriginal }
                    .padding(vertical = 4.dp)
            )
        }
    }
}
