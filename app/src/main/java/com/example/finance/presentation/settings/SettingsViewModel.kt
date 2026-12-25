package com.example.finance.presentation.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.finance.data.preferences.AppPreferences
import com.example.finance.data.sync.SyncManager
import com.example.finance.data.sync.SyncResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val themeMode: String = AppPreferences.THEME_DARK,
    val language: String = LANG_SYSTEM,
    val lastSyncAt: Long? = null,
    val isSyncing: Boolean = false,
    val lastSyncResult: SyncResult? = null,
    val profileName: String? = null,
    val translateContent: Boolean = true,
    val bankCapture: Boolean = false
)

const val LANG_SYSTEM = "system"
const val LANG_EN     = "en"
const val LANG_ES     = "es"

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: AppPreferences,
    private val syncManager: SyncManager
) : ViewModel() {

    private val _syncState = MutableStateFlow(SyncExtra())

    val uiState: StateFlow<SettingsUiState> = combine(
        prefs.themeMode,
        prefs.lastSyncAt,
        prefs.profileName,
        _syncState,
        combine(prefs.translateContent, prefs.bankCapture) { translate, bank -> translate to bank }
    ) { theme, lastSync, profile, extra, (translate, bank) ->
        SettingsUiState(
            themeMode = theme,
            language = currentLanguageTag(),
            lastSyncAt = lastSync,
            isSyncing = extra.isSyncing,
            lastSyncResult = extra.result,
            profileName = profile,
            translateContent = translate,
            bankCapture = bank
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    fun setThemeMode(mode: String) = viewModelScope.launch {
        prefs.setThemeMode(mode)
    }

    fun setLanguage(lang: String) {
        val localeList = when (lang) {
            LANG_EN -> LocaleListCompat.forLanguageTags("en")
            LANG_ES -> LocaleListCompat.forLanguageTags("es")
            else    -> LocaleListCompat.getEmptyLocaleList()
        }
        AppCompatDelegate.setApplicationLocales(localeList)
    }

    fun setTranslateContent(enabled: Boolean) = viewModelScope.launch {
        prefs.setTranslateContent(enabled)
    }

    fun setBankCapture(enabled: Boolean) = viewModelScope.launch {
        prefs.setBankCapture(enabled)
    }

    fun syncNow() {
        viewModelScope.launch {
            _syncState.update { SyncExtra(isSyncing = true) }
            try {
                val result = syncManager.sync()
                _syncState.update { SyncExtra(result = result) }
            } catch (e: Exception) {
                _syncState.update {
                    SyncExtra(result = SyncResult(errors = listOf(e.message ?: "Unknown error")))
                }
            }
        }
    }

    private fun currentLanguageTag(): String {
        val locales = AppCompatDelegate.getApplicationLocales()
        return when {
            locales.isEmpty -> LANG_SYSTEM
            locales[0]?.language == "es" -> LANG_ES
            locales[0]?.language == "en" -> LANG_EN
            else -> LANG_SYSTEM
        }
    }

    private data class SyncExtra(
        val isSyncing: Boolean = false,
        val result: SyncResult? = null
    )
}
