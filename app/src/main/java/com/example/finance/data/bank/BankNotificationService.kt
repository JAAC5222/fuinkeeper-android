package com.example.finance.data.bank

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.finance.data.preferences.AppPreferences
import com.example.finance.data.repository.BankCaptureRepository
import com.example.finance.domain.bank.Bank
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Lee las notificaciones de las apps de los bancos compatibles y guarda los movimientos como pendientes.
 * Solo mira esas apps y solo trabaja en el teléfono: nada del texto sale de aquí.
 */
@AndroidEntryPoint
class BankNotificationService : NotificationListenerService() {

    @Inject lateinit var repository: BankCaptureRepository
    @Inject lateinit var preferences: AppPreferences

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val bank = Bank.fromPackage(sbn.packageName) ?: return
        val notification = sbn.notification
        // El resumen de un grupo repite el texto de las notificaciones que agrupa.
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val postedAt = sbn.postTime
        scope.launch {
            runCatching {
                if (preferences.bankCapture.first()) repository.ingest(bank, title, text, postedAt)
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
