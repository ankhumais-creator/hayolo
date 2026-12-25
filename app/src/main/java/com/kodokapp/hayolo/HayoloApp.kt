package com.kodokapp.hayolo

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import org.conscrypt.Conscrypt
import java.security.Security

class HayoloApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Bahasa.muat(this)
        // Pemasangan ADB butuh TLS 1.3 dengan ekspor kunci, yang nggak ada di penyedia bawaan Android.
        runCatching {
            if (Security.getProvider("Conscrypt") == null) Security.insertProviderAt(Conscrypt.newProvider(), 1)
        }
        buatSaluran(this)
    }

    companion object {
        const val SALURAN_KODE = "kode"
        const val SALURAN_STATUS = "status"

        /** Dipanggil lagi setelah bahasa ganti, supaya nama saluran yang sudah ada ikut berubah. */
        fun buatSaluran(context: Context) {
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannels(
                listOf(
                    NotificationChannel(SALURAN_KODE, t("Isi kode", "Code entry"), NotificationManager.IMPORTANCE_HIGH),
                    NotificationChannel(SALURAN_STATUS, t("Status sambungan", "Connection status"), NotificationManager.IMPORTANCE_LOW),
                ),
            )
        }
    }
}
