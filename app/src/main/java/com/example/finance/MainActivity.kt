package com.example.finance

import androidx.compose.runtime.CompositionLocalProvider
import com.example.finance.domain.translation.ContentTranslator
import com.example.finance.presentation.components.LocalContentTranslator
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.collectAsState
import com.example.finance.data.preferences.AppPreferences
import com.example.finance.data.sync.SyncScheduler
import com.example.finance.presentation.auth.LoginScreen
import com.example.finance.presentation.navigation.MainNavigation
import com.example.finance.presentation.setup.SetupScreenV2
import com.example.finance.presentation.theme.FinanceTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject lateinit var appPreferences: AppPreferences

    @Inject lateinit var syncScheduler: SyncScheduler

    @Inject lateinit var contentTranslator: ContentTranslator

    /** Sincroniza al entrar a la app, también al volver desde segundo plano. */
    override fun onStart() {
        super.onStart()
        syncScheduler.requestSync()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeMode = appPreferences.themeMode.collectAsState(initial = AppPreferences.THEME_DARK)
            val setupComplete = appPreferences.setupComplete.collectAsState(initial = false)
            val jwtToken = appPreferences.jwtToken.collectAsState(initial = null)
            val isDark = when (themeMode.value) {
                AppPreferences.THEME_LIGHT  -> false
                AppPreferences.THEME_SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
                else                        -> true   // THEME_DARK (default)
            }
            val translate = appPreferences.translateContent.collectAsState(initial = false)
            FinanceTheme(darkTheme = isDark) {
                CompositionLocalProvider(
                    LocalContentTranslator provides contentTranslator.takeIf { translate.value }
                ) {
                    when {
                        // First check: User must be logged in
                        jwtToken.value.isNullOrBlank() -> {
                            LoginScreen(onAuthCompleted = {})
                        }
                        // Second check: After login, if setup is not complete, show setup only for new users
                        !setupComplete.value -> SetupScreenV2()
                        // Finally: User is logged in and setup is complete, go to main app
                        else -> MainNavigation()
                    }
                }
            }
        }
    }
}
