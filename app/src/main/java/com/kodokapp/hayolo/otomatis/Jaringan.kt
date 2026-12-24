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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

class Jaringan(private val context: Context) {

    fun wifi(): Hasil {
        val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
        if (!wifi.isWifiEnabled) return Hasil(Tes.WIFI, Nilai.DILEWATI, "Wi-Fi-nya mati. Nyalakan, lalu ulangi.")
        @Suppress("DEPRECATION")
        val kuat = wifi.connectionInfo?.rssi ?: -127
        return if (kuat > -127 && kuat < 0) Hasil(Tes.WIFI, Nilai.BAGUS, "Nyambung, kekuatannya $kuat dBm.")
        else Hasil(Tes.WIFI, Nilai.DILEWATI, "Wi-Fi nyala tapi belum nyambung. Sambungkan ke hotspot kamu, lalu ulangi.")
    }

    fun bluetooth(): Hasil {
        val bt = context.getSystemService(BluetoothManager::class.java)?.adapter
            ?: return Hasil(Tes.BLUETOOTH, Nilai.CATATAN, "Bluetooth-nya nggak ketemu.")
        return if (bt.isEnabled) Hasil(Tes.BLUETOOTH, Nilai.BAGUS, "Nyala normal.")
        else Hasil(Tes.BLUETOOTH, Nilai.DILEWATI, "Bluetooth-nya mati. Nyalakan kalau mau dicek.")
    }

    fun nfc(): Hasil {
        val nfc = NfcAdapter.getDefaultAdapter(context)
        return when {
            nfc != null && nfc.isEnabled -> Hasil(Tes.NFC, Nilai.BAGUS, "Ada dan nyala.")
            nfc != null -> Hasil(Tes.NFC, Nilai.BAGUS, "Ada, tapi lagi dimatikan.")
            else -> Hasil(Tes.NFC, Nilai.TIDAK_TERBACA, "HP ini nggak punya NFC. Kalau iklannya bilang ada, tanya penjualnya.")
        }
    }

    /** Dapat sinyal dari kartu Indonesia = IMEI-nya nggak diblokir. */
    fun sim(): Hasil {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) {
            return Hasil(Tes.SIM, Nilai.TIDAK_TERBACA, "Perangkat ini nggak punya slot SIM.")
        }
        val tel = context.getSystemService(TelephonyManager::class.java)
        val slot = if (Build.VERSION.SDK_INT >= 30) tel.activeModemCount else @Suppress("DEPRECATION") tel.phoneCount
        val keadaan = (0 until slot).map { tel.getSimState(it) }
        if (TelephonyManager.SIM_STATE_NETWORK_LOCKED in keadaan) {
            return Hasil(Tes.SIM, Nilai.BAHAYA, "HP ini dikunci buat operator tertentu. Kartu kamu nggak bakal kepake.")
        }
        if (TelephonyManager.SIM_STATE_PIN_REQUIRED in keadaan || TelephonyManager.SIM_STATE_PUK_REQUIRED in keadaan) {
            return Hasil(Tes.SIM, Nilai.DILEWATI, "Kartunya minta PIN. Buka dulu, lalu ulangi.")
        }
        if (TelephonyManager.SIM_STATE_READY !in keadaan) {
            return Hasil(Tes.SIM, Nilai.DILEWATI, "Belum ada kartu SIM. Pasang kartu kamu, tunggu sebentar, lalu ulangi.")
        }
        val operator = tel.networkOperatorName.orEmpty()
        val batang = if (Build.VERSION.SDK_INT >= 28) tel.signalStrength?.level ?: 0 else if (operator.isNotEmpty()) 1 else 0
        return if (operator.isNotEmpty() && batang > 0) Hasil(Tes.SIM, Nilai.BAGUS, "Dapat sinyal $operator, jadi IMEI-nya sekarang nggak diblokir.")
        else Hasil(Tes.SIM, Nilai.CATATAN, "Kartunya kebaca, tapi nggak ada sinyal. IMEI-nya bisa jadi diblokir. Coba kartu lain buat mastiin.")
    }

    /** Cukup menangkap sinyal satelit, nggak perlu sampai ketemu lokasinya. Lokasinya nggak dibaca. */
    @SuppressLint("MissingPermission") // Dipanggil hanya setelah izin lokasi diberikan.
    suspend fun gps(batasMs: Long = 40_000): Hasil {
        val lokasi = context.getSystemService(LocationManager::class.java)
        if (LocationManager.GPS_PROVIDER !in lokasi.allProviders) return Hasil(Tes.GPS, Nilai.TIDAK_TERBACA, "HP ini nggak punya GPS.")
        if (!lokasi.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            return Hasil(Tes.GPS, Nilai.DILEWATI, "Lokasinya mati. Nyalakan kalau mau dicek.")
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
            if (n != null) Hasil(Tes.GPS, Nilai.BAGUS, "Nangkap sinyal $n satelit.")
            else Hasil(Tes.GPS, Nilai.TIDAK_TERBACA, "Belum nangkap satelit. Wajar kalau di dalam ruangan, coba lagi di luar.")
        } finally {
            lokasi.removeUpdates(pendengar)
            lokasi.unregisterGnssStatusCallback(status)
        }
    }
}
