package com.kodokapp.hayolo

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import org.conscrypt.Conscrypt
import java.security.Security

class HayoloApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Pemasangan ADB butuh TLS 1.3 dengan ekspor kunci, yang nggak ada di penyedia bawaan Android.
        runCatching {
            if (Security.getProvider("Conscrypt") == null) Security.insertProviderAt(Conscrypt.newProvider(), 1)
        }
        getSystemService(NotificationManager::class.java)?.createNotificationChannels(
            listOf(
                NotificationChannel(SALURAN_KODE, "Isi kode", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(SALURAN_STATUS, "Status sambungan", NotificationManager.IMPORTANCE_LOW),
            ),
        )
    }

    companion object {
        const val SALURAN_KODE = "kode"
        const val SALURAN_STATUS = "status"
    }
}
