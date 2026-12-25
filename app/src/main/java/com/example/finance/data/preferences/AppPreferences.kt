package com.example.finance.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "app_settings")

@Singleton
class AppPreferences @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    companion object {
        val KEY_THEME = stringPreferencesKey("theme_mode")
        val KEY_SETUP_COMPLETE = booleanPreferencesKey("setup_complete")
        val KEY_JWT_TOKEN = stringPreferencesKey("jwt_token")
        val KEY_REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        val KEY_USER_ID = stringPreferencesKey("user_id")
        val KEY_SELECTED_GROUP_ID = stringPreferencesKey("selected_group_id")
        val KEY_LAST_SYNC_AT = longPreferencesKey("last_sync_at")
        val KEY_LAST_INCOME_READY_ANNOUNCEMENT = stringPreferencesKey("last_income_ready_announcement")
        val KEY_PROFILE_NAME = stringPreferencesKey("profile_name")
        val KEY_HANDLED_SETTLEMENTS = stringSetPreferencesKey("handled_settlements")
        val KEY_SHARED_CREATE_ATTEMPTS = stringSetPreferencesKey("shared_create_attempts")
        val KEY_TRANSLATE_CONTENT = booleanPreferencesKey("translate_content")
        val KEY_BANK_CAPTURE = booleanPreferencesKey("bank_capture")
        const val THEME_DARK   = "dark"
        const val THEME_LIGHT  = "light"
        const val THEME_SYSTEM = "system"
    }

    /** "dark" | "light" | "system" – defaults to "dark" */
    val themeMode: Flow<String> = dataStore.data.map { prefs ->
        prefs[KEY_THEME] ?: THEME_DARK
    }

    val sharedCreateAttempts: Flow<Set<String>> = dataStore.data.map { prefs ->
        prefs[KEY_SHARED_CREATE_ATTEMPTS].orEmpty()
    }

    suspend fun addSharedCreateAttempt(attempt: String) {
        dataStore.edit { it[KEY_SHARED_CREATE_ATTEMPTS] = it[KEY_SHARED_CREATE_ATTEMPTS].orEmpty() + attempt }
    }

    suspend fun removeSharedCreateAttempt(attempt: String) {
        dataStore.edit { it[KEY_SHARED_CREATE_ATTEMPTS] = it[KEY_SHARED_CREATE_ATTEMPTS].orEmpty() - attempt }
    }

    /** Traducir comentarios y categorías al idioma de la app. */
    val translateContent: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_TRANSLATE_CONTENT] ?: true
    }

    suspend fun setTranslateContent(enabled: Boolean) {
        dataStore.edit { it[KEY_TRANSLATE_CONTENT] = enabled }
    }

    /** Leer las notificaciones de los bancos para proponer movimientos. Apagado por defecto. */
    val bankCapture: Flow<Boolean> = dataStore.data.map { prefs -> prefs[KEY_BANK_CAPTURE] ?: false }

    suspend fun setBankCapture(enabled: Boolean) {
        dataStore.edit { it[KEY_BANK_CAPTURE] = enabled }
    }

    val setupComplete: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_SETUP_COMPLETE] ?: false
    }

    val jwtToken: Flow<String?> = dataStore.data.map { prefs ->
        prefs[KEY_JWT_TOKEN]
    }

    val refreshToken: Flow<String?> = dataStore.data.map { prefs ->
        prefs[KEY_REFRESH_TOKEN]
    }

    val userId: Flow<String?> = dataStore.data.map { prefs ->
        prefs[KEY_USER_ID]
    }

    val selectedGroupId: Flow<String?> = dataStore.data.map { prefs ->
        prefs[KEY_SELECTED_GROUP_ID]
    }

    val lastSyncAt: Flow<Long?> = dataStore.data.map { prefs ->
        prefs[KEY_LAST_SYNC_AT]
    }

    val lastIncomeReadyAnnouncement: Flow<String?> = dataStore.data.map { prefs ->
        prefs[KEY_LAST_INCOME_READY_ANNOUNCEMENT]
    }

    val profileName: Flow<String?> = dataStore.data.map { prefs ->
        prefs[KEY_PROFILE_NAME]
    }

    /** Liquidaciones ya asignadas a una billetera o descartadas en este dispositivo. */
    val handledSettlements: Flow<Set<String>> = dataStore.data.map { prefs ->
        prefs[KEY_HANDLED_SETTLEMENTS].orEmpty()
    }

    suspend fun addHandledSettlement(id: String) {
        dataStore.edit { it[KEY_HANDLED_SETTLEMENTS] = it[KEY_HANDLED_SETTLEMENTS].orEmpty() + id }
    }

    suspend fun setThemeMode(mode: String) {
        dataStore.edit { it[KEY_THEME] = mode }
    }

    suspend fun setSetupComplete(completed: Boolean) {
        dataStore.edit { it[KEY_SETUP_COMPLETE] = completed }
    }

    /** Stores both tokens in one write so they never get out of step. */
    suspend fun setTokens(accessToken: String, refreshToken: String?) {
        dataStore.edit {
            it[KEY_JWT_TOKEN] = accessToken
            if (refreshToken.isNullOrBlank()) {
                it.remove(KEY_REFRESH_TOKEN)
            } else {
                it[KEY_REFRESH_TOKEN] = refreshToken
            }
        }
    }

    suspend fun setUserId(id: String?) {
        dataStore.edit {
            if (id.isNullOrBlank()) it.remove(KEY_USER_ID) else it[KEY_USER_ID] = id
        }
    }

    suspend fun setSelectedGroupId(groupId: String?) {
        dataStore.edit {
            if (groupId.isNullOrBlank()) it.remove(KEY_SELECTED_GROUP_ID) else it[KEY_SELECTED_GROUP_ID] = groupId
        }
    }

    suspend fun setLastSyncAt(millis: Long) {
        dataStore.edit { it[KEY_LAST_SYNC_AT] = millis }
    }

    suspend fun setLastIncomeReadyAnnouncement(signature: String?) {
        dataStore.edit {
            if (signature.isNullOrBlank()) {
                it.remove(KEY_LAST_INCOME_READY_ANNOUNCEMENT)
            } else {
                it[KEY_LAST_INCOME_READY_ANNOUNCEMENT] = signature
            }
        }
    }

    suspend fun setProfileName(name: String?) {
        dataStore.edit {
            if (name.isNullOrBlank()) it.remove(KEY_PROFILE_NAME) else it[KEY_PROFILE_NAME] = name
        }
    }

    suspend fun clearAuthSession() {
        dataStore.edit {
            it.remove(KEY_JWT_TOKEN)
            it.remove(KEY_REFRESH_TOKEN)
            it.remove(KEY_USER_ID)
            it.remove(KEY_SELECTED_GROUP_ID)
            it.remove(KEY_PROFILE_NAME)
        }
    }
}
