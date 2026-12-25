package com.kodokapp.hayolo.adb

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.kodokapp.hayolo.HayoloApp
import com.kodokapp.hayolo.MainActivity
import com.kodokapp.hayolo.R
import com.kodokapp.hayolo.t
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Kode penyambungan hilang begitu jendela Pengaturan ditinggal, jadi kodenya diketik di notifikasi.
 * Layanan ini mencari port-nya lewat mDNS dan menunggu balasan. Diringkas dari AdbPairingService milik Kakas.
 */
class LayananPasang : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var gembok: WifiManager.MulticastLock? = null
    private var mdns: LocalAdbMdns? = null
    private val sedangPasang = AtomicBoolean(false)
    @Volatile private var berhentiSendiri: Job? = null
    @Volatile private var host: String? = null
    @Volatile private var port = -1

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            AKSI_KODE -> {
                keDepan(notifCari(t("Lagi nyambungin...", "Connecting...")))
                terimaKode(intent.getStringExtra(EKSTRA_KODE).orEmpty())
            }
            else -> {
                keDepan(notifCari(petunjuk()))
                cari()
            }
        }
        return START_NOT_STICKY
    }

    private fun keDepan(n: Notification) {
        if (Build.VERSION.SDK_INT >= 34) startForeground(NOTIF, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(NOTIF, n)
    }

    private fun selesai() {
        berhentiCari()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun aturBatas() {
        berhentiSendiri?.cancel()
        berhentiSendiri = scope.launch {
            delay(10 * 60_000L)
            AdbHayolo.ambil(this@LayananPasang).ubahTahap(TahapAdb.PUTUS)
            selesai()
        }
    }

    private fun cari() {
        aturBatas()
        val adb = AdbHayolo.ambil(this)
        host = null
        port = -1
        adb.ubahTahap(TahapAdb.MENCARI)
        if (gembok == null) {
            gembok = (applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager)
                ?.createMulticastLock("hayolo_pasang")?.apply {
                    setReferenceCounted(false)
                    runCatching { acquire() }
                }
        }
        mdns?.stop()
        mdns = LocalAdbMdns(this, "_adb-tls-pairing._tcp") { h, p ->
            if (p > 0) {
                host = h ?: PairingLogic.LOOPBACK_HOST
                port = p
                adb.ubahTahap(TahapAdb.SIAP_KODE)
                if (!sedangPasang.get()) kabari(notifKode(t("Ketik 6 angka yang muncul di layar. Jangan tutup jendelanya.", "Type the 6 digits on screen. Keep that window open.")))
            } else {
                port = -1
                if (!sedangPasang.get()) {
                    adb.ubahTahap(TahapAdb.MENCARI)
                    kabari(notifCari(petunjuk()))
                }
            }
        }.also { it.start() }
    }

    private fun petunjuk() = t(
        "Pencet \"Sambungkan perangkat dengan kode penyambungan\".",
        "Tap \"Pair device with pairing code\".",
    )

    private fun terimaKode(mentah: String) {
        aturBatas()
        val kode = PairingLogic.sanitizePairingCode(mentah)
        val p = port
        when {
            p <= 0 -> {
                kabari(notifCari(t("Jendela kodenya sudah ketutup. Buka lagi, nanti muncul kode baru.", "The code window closed. Open it again for a new code.")))
                cari()
            }
            kode.length != 6 -> kabari(notifKode(t("Kodenya harus 6 angka. Coba lagi.", "The code needs 6 digits. Try again.")))
            sedangPasang.compareAndSet(false, true) -> scope.launch {
                try {
                    pasangkan(host ?: PairingLogic.LOOPBACK_HOST, p, kode)
                } finally {
                    sedangPasang.set(false)
                }
            }
        }
    }

    private suspend fun pasangkan(h: String, p: Int, kode: String) {
        val adb = AdbHayolo.ambil(this)
        if (adb.pasangkan(h, p, kode).isFailure) {
            adb.ubahTahap(TahapAdb.MENCARI) {
                t("Kodenya ditolak. Buka lagi jendela kodenya, lalu ketik yang baru.", "Code rejected. Open the code window again and type the new one.")
            }
            kabari(notifCari(t("Kodenya ditolak. Tutup jendelanya, buka lagi, lalu ketik kode baru.", "Code rejected. Close the window, reopen it, and type the new code.")))
            cari()
            return
        }
        // adbd kadang butuh sebentar setelah pemasangan.
        if (adb.sambung().isFailure) {
            delay(1500)
            adb.sambung().onFailure {
                adb.ubahTahap(TahapAdb.PUTUS) {
                    t(
                        "Kodenya cocok, tapi belum nyambung. Matikan lalu nyalakan lagi Debugging nirkabel.",
                        "The code worked, but it hasn’t connected. Turn Wireless debugging off and on.",
                    )
                }
            }
        }
        selesai()
        if (adb.status.value.tahap == TahapAdb.TERSAMBUNG) {
            getSystemService(NotificationManager::class.java)?.notify(
                NOTIF + 1,
                dasar(HayoloApp.SALURAN_KODE).setContentTitle(t("Sudah nyambung", "Connected"))
                    .setContentText(t("Balik ke Hayolo buat lanjut.", "Go back to Hayolo to continue.")).setAutoCancel(true).build(),
            )
        }
    }

    private fun berhentiCari() {
        berhentiSendiri?.cancel()
        runCatching { mdns?.stop() }
        mdns = null
        runCatching { if (gembok?.isHeld == true) gembok?.release() }
        gembok = null
    }

    override fun onDestroy() {
        berhentiCari()
        scope.cancel()
        super.onDestroy()
    }

    private fun kabari(n: Notification) {
        getSystemService(NotificationManager::class.java)?.notify(NOTIF, n)
    }

    private fun dasar(saluran: String) = NotificationCompat.Builder(this, saluran)
        .setSmallIcon(R.drawable.ic_notif)
        .setContentIntent(
            PendingIntent.getActivity(
                this, 0,
                Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE,
            ),
        )

    private fun notifCari(teks: String) = dasar(HayoloApp.SALURAN_STATUS)
        .setContentTitle(t("Nunggu jendela kode", "Waiting for the code window"))
        .setContentText(teks)
        .setStyle(NotificationCompat.BigTextStyle().bigText(teks))
        .setOngoing(true)
        .build()

    private fun notifKode(teks: String): Notification {
        val balas = PendingIntent.getBroadcast(
            this, 1, Intent(this, PenerimaKode::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        val aksi = NotificationCompat.Action.Builder(R.drawable.ic_notif, t("Isi kode", "Enter code"), balas)
            .addRemoteInput(RemoteInput.Builder(EKSTRA_KODE).setLabel(t("6 angka", "6 digits")).build())
            .setAllowGeneratedReplies(false)
            .build()
        return dasar(HayoloApp.SALURAN_KODE)
            .setContentTitle(t("Isi kodenya di sini", "Enter the code here"))
            .setContentText(teks)
            .setStyle(NotificationCompat.BigTextStyle().bigText(teks))
            .addAction(aksi)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
    }

    companion object {
        const val AKSI_KODE = "kode"
        const val EKSTRA_KODE = "kode"
        private const val NOTIF = 41

        fun mulai(context: Context) =
            ContextCompat.startForegroundService(context, Intent(context, LayananPasang::class.java))

        fun berhenti(context: Context) {
            context.stopService(Intent(context, LayananPasang::class.java))
        }
    }
}

class PenerimaKode : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val kode = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(LayananPasang.EKSTRA_KODE)?.toString() ?: return
        ContextCompat.startForegroundService(
            context,
            Intent(context, LayananPasang::class.java).setAction(LayananPasang.AKSI_KODE).putExtra(LayananPasang.EKSTRA_KODE, kode),
        )
    }
}
