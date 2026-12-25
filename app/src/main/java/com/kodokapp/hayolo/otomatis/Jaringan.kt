package com.kodokapp.hayolo.otomatis

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.location.GnssStatus
import android.location.LocationListener
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.nfc.NfcAdapter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telephony.TelephonyManager
import com.kodokapp.hayolo.periksa.Hasil
import com.kodokapp.hayolo.periksa.Nilai
import com.kodokapp.hayolo.periksa.Tes
import com.kodokapp.hayolo.t
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

class Jaringan(private val context: Context) {

    fun wifi(): Hasil {
        val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
        if (!wifi.isWifiEnabled) return Hasil(Tes.WIFI, Nilai.DILEWATI, t("Wi-Fi-nya mati. Nyalakan, lalu ulangi.", "Wi-Fi is off. Turn it on, then try again."))
        @Suppress("DEPRECATION")
        val kuat = wifi.connectionInfo?.rssi ?: -127
        return if (kuat > -127 && kuat < 0) Hasil(Tes.WIFI, Nilai.BAGUS, t("Nyambung, kekuatannya $kuat dBm.", "Connected, signal $kuat dBm."))
        else Hasil(Tes.WIFI, Nilai.DILEWATI, t("Wi-Fi nyala tapi belum nyambung. Sambungkan ke hotspot kamu, lalu ulangi.", "Wi-Fi is on but not connected. Join your hotspot, then try again."))
    }

    fun bluetooth(): Hasil {
        val bt = context.getSystemService(BluetoothManager::class.java)?.adapter
            ?: return Hasil(Tes.BLUETOOTH, Nilai.CATATAN, t("Bluetooth-nya nggak ketemu.", "No Bluetooth found."))
        return if (bt.isEnabled) Hasil(Tes.BLUETOOTH, Nilai.BAGUS, t("Nyala normal.", "On and working."))
        else Hasil(Tes.BLUETOOTH, Nilai.DILEWATI, t("Bluetooth-nya mati. Nyalakan kalau mau dicek.", "Bluetooth is off. Turn it on to check it."))
    }

    fun nfc(): Hasil {
        val nfc = NfcAdapter.getDefaultAdapter(context)
        return when {
            nfc != null && nfc.isEnabled -> Hasil(Tes.NFC, Nilai.BAGUS, t("Ada dan nyala.", "Present and on."))
            nfc != null -> Hasil(Tes.NFC, Nilai.BAGUS, t("Ada, tapi lagi mati.", "Present, but turned off."))
            else -> Hasil(Tes.NFC, Nilai.TIDAK_TERBACA, t("HP ini nggak punya NFC. Kalau iklannya bilang ada, tanya penjualnya.", "This phone has no NFC. If the listing says it does, ask the seller."))
        }
    }

    /** Dapat sinyal dari kartu Indonesia = IMEI-nya nggak diblokir. */
    fun sim(): Hasil {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) {
            return Hasil(Tes.SIM, Nilai.TIDAK_TERBACA, t("Perangkat ini nggak punya slot SIM.", "This device has no SIM slot."))
        }
        val tel = context.getSystemService(TelephonyManager::class.java)
        val slot = if (Build.VERSION.SDK_INT >= 30) tel.activeModemCount else @Suppress("DEPRECATION") tel.phoneCount
        val keadaan = (0 until slot).map { tel.getSimState(it) }
        if (TelephonyManager.SIM_STATE_NETWORK_LOCKED in keadaan) {
            return Hasil(Tes.SIM, Nilai.BAHAYA, t("HP ini dikunci buat operator tertentu. Kartu kamu nggak bakal bisa dipakai.", "This phone is locked to one carrier. Your SIM won’t work."))
        }
        if (TelephonyManager.SIM_STATE_PIN_REQUIRED in keadaan || TelephonyManager.SIM_STATE_PUK_REQUIRED in keadaan) {
            return Hasil(Tes.SIM, Nilai.DILEWATI, t("Kartunya minta PIN. Buka dulu, lalu ulangi.", "The SIM wants a PIN. Unlock it, then try again."))
        }
        if (TelephonyManager.SIM_STATE_READY !in keadaan) {
            return Hasil(Tes.SIM, Nilai.DILEWATI, t("Belum ada kartu SIM. Pasang kartu kamu, tunggu sebentar, lalu ulangi.", "No SIM card yet. Put yours in, wait a bit, then try again."))
        }
        val operator = tel.networkOperatorName.orEmpty()
        val batang = if (Build.VERSION.SDK_INT >= 28) tel.signalStrength?.level ?: 0 else if (operator.isNotEmpty()) 1 else 0
        return if (operator.isNotEmpty() && batang > 0) Hasil(Tes.SIM, Nilai.BAGUS, t("Dapat sinyal $operator, jadi IMEI-nya sekarang nggak diblokir.", "Got a signal from $operator, so it isn’t blocking this IMEI right now."))
        else Hasil(Tes.SIM, Nilai.CATATAN, t("Kartunya kebaca, tapi nggak ada sinyal. IMEI-nya bisa jadi diblokir. Coba kartu lain buat mastiin.", "SIM detected, but no signal. The IMEI may be blocked. Try another SIM to make sure."))
    }

    /** Cukup menangkap sinyal satelit, nggak perlu sampai ketemu lokasinya. Lokasinya nggak dibaca. */
    @SuppressLint("MissingPermission") // Dipanggil hanya setelah izin lokasi diberikan.
    suspend fun gps(batasMs: Long = 40_000): Hasil {
        val lokasi = context.getSystemService(LocationManager::class.java)
        if (LocationManager.GPS_PROVIDER !in lokasi.allProviders) return Hasil(Tes.GPS, Nilai.TIDAK_TERBACA, t("HP ini nggak punya GPS.", "This phone has no GPS."))
        if (!lokasi.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            return Hasil(Tes.GPS, Nilai.DILEWATI, t("Lokasinya mati. Nyalakan kalau mau dicek.", "Location is off. Turn it on to check it."))
        }
        val satelit = CompletableDeferred<Int>()
        val status = object : GnssStatus.Callback() {
            override fun onSatelliteStatusChanged(s: GnssStatus) {
                val kuat = (0 until s.satelliteCount).count { s.getCn0DbHz(it) > 15f }
                if (kuat >= 2) satelit.complete(kuat)
            }
        }
        val pendengar = LocationListener { }
        val utama = Handler(Looper.getMainLooper())
        return try {
            lokasi.registerGnssStatusCallback(status, utama)
            lokasi.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, pendengar, Looper.getMainLooper())
            val n = withTimeoutOrNull(batasMs) { satelit.await() }
            if (n != null) Hasil(Tes.GPS, Nilai.BAGUS, t("Nangkap sinyal $n satelit.", "Picked up $n satellites."))
            else Hasil(Tes.GPS, Nilai.TIDAK_TERBACA, t("Belum nangkap satelit. Wajar kalau di dalam ruangan, coba lagi di luar.", "No satellites yet. That’s normal indoors. Try again outside."))
        } finally {
            lokasi.removeUpdates(pendengar)
            lokasi.unregisterGnssStatusCallback(status)
        }
    }
}
