package com.example.finance.data.sync

import android.util.Log
import com.example.finance.data.preferences.AppPreferences
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Sincronización automática: la piden los repositorios tras cada cambio local y la app al abrirse.
 * Corre en su propio scope, así que no se cancela al cerrar la pantalla que hizo el cambio.
 */
@Singleton
class SyncScheduler @Inject constructor(
    private val syncManager: SyncManager,
    private val appPreferences: AppPreferences
) {
    // Conflated: las peticiones que llegan durante una sincronización se juntan en una sola posterior.
    private val requests = Channel<Unit>(Channel.CONFLATED)

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            for (request in requests) {
                delay(BATCH_DELAY_MILLIS) // Agrupa cambios seguidos, como un borrado múltiple.
                requests.tryReceive()
                try {
                    val signedIn = !appPreferences.jwtToken.first().isNullOrBlank()
                    // Durante la configuración inicial, SetupViewModel sincroniza por su cuenta.
                    if (signedIn && appPreferences.setupComplete.first()) syncManager.sync()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("SyncScheduler", "Automatic sync failed", e)
                }
            }
        }
    }

    fun requestSync() {
        requests.trySend(Unit)
    }

    private companion object {
        const val BATCH_DELAY_MILLIS = 300L
    }
}
