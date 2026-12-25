package com.kodokapp.hayolo.adb

import android.content.Context
import android.os.BatteryManager
import android.provider.Settings
import com.kodokapp.hayolo.periksa.Contoh
import com.kodokapp.hayolo.periksa.Hasil
import com.kodokapp.hayolo.periksa.Nilai
import com.kodokapp.hayolo.periksa.PembacaRiwayat
import com.kodokapp.hayolo.periksa.Tes
import com.kodokapp.hayolo.periksa.arusMa
import com.kodokapp.hayolo.periksa.nilaiMerek
import com.kodokapp.hayolo.periksa.nilaiSiklus
import com.kodokapp.hayolo.periksa.teganganMv
import android.os.Build
import android.util.Log
import com.kodokapp.hayolo.t
import kotlinx.coroutines.CancellationException

/** Semua perintah di sini hanya membaca, kecuali izin untuk Hayolo sendiri dan [beresin]. */
class Riwayat(private val context: Context) {

    private val adb = AdbHayolo.ambil(context)

    private suspend fun baca(perintah: String, batasMs: Long = 15_000L): String = try {
        adb.jalankan(perintah, batasMs).teks
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("HayoloAdb", "gagal: $perintah: ${e.message}")
        ""
    }

    suspend fun periksa(kabar: (String) -> Unit): List<Hasil> = buildList {
        kabar(t("Baca identitas HP", "Reading phone details"))
        val prop = PembacaRiwayat.bacaProp(baca("getprop"))
        PembacaRiwayat.bootloader(prop)?.let(::add)
        add(nilaiMerek(Build.BRAND, Build.MODEL, prop["ro.product.vendor.brand"]))

        kabar(t("Baca catatan baterai", "Reading battery records"))
        val battery = baca("dumpsys battery")
        val sysfs = baca(
            "for d in battery bms; do for f in charge_full charge_full_design cycle_count; do " +
                "v=\$(cat /sys/class/power_supply/\$d/\$f 2>/dev/null) && echo \"\$f=\$v\"; done; done",
        )
        val statistik = baca("dumpsys batterystats | grep -m 8 -i 'battery capacity'", 30_000L)
        add(PembacaRiwayat.kesehatan(kesehatanResmi(), battery, sysfs, statistik))
        PembacaRiwayat.siklus(battery, sysfs)?.let { add(nilaiSiklus(it)) }

        kabar(t("Cari catatan restart", "Looking for restart logs"))
        add(
            PembacaRiwayat.restart(
                dropbox = baca("dumpsys dropbox", 20_000L),
                alasanBoot = baca("getprop persist.sys.boot.reason.history"),
                sekarang = System.currentTimeMillis(),
            ),
        )

        kabar(t("Cek akun yang masih nyangkut", "Checking for leftover accounts"))
        // Nama akun dibuang di sisi shell, jadi nggak pernah masuk ke aplikasi. Penanda di akhir = perintahnya jalan.
        val akun = baca("dumpsys account | grep -o 'Account {.*type=[^}]*}' | sed 's/.*type=//;s/}.*//' | sort -u; echo SELESAI")
        add(
            if (akun.endsWith("SELESAI")) PembacaRiwayat.akun(akun.removeSuffix("SELESAI"))
            else Hasil(Tes.AKUN, Nilai.TIDAK_TERBACA, t("Daftar akunnya nggak kebaca.", "Couldn’t read the account list.")),
        )

        kabar(t("Cek kunci cicilan", "Checking for finance locks"))
        add(PembacaRiwayat.kredit(baca("dumpsys device_policy"), prop, baca("pm list packages")))
    }

    /** Persen kesehatan versi Android 14+. Butuh izin yang cuma bisa diberi lewat ADB. */
    private suspend fun kesehatanResmi(): Int? {
        if (Build.VERSION.SDK_INT < 34) return null
        baca("pm grant ${context.packageName} android.permission.BATTERY_STATS")
        return runCatching {
            context.getSystemService(BatteryManager::class.java).getIntProperty(BATTERY_PROPERTY_STATE_OF_HEALTH)
        }.getOrNull()?.takeIf { it in 1..100 }
    }

    /** Tegangan langsung dari chip pengisian: jauh lebih sering berubah daripada siaran baterai Android. */
    suspend fun teganganLangsung(): Contoh? {
        val baris = baca("cat /sys/class/power_supply/battery/voltage_now /sys/class/power_supply/battery/current_now", 4_000L).lines()
        val v = baris.getOrNull(0)?.trim()?.toIntOrNull()?.let(::teganganMv) ?: return null
        return Contoh(v, baris.getOrNull(1)?.trim()?.toIntOrNull()?.let(::arusMa))
    }

    /** Mengembalikan HP penjual seperti semula. Sambungannya ikut putus, jadi galatnya diabaikan. */
    suspend fun beresin(opsiDeveloperAwalnyaNyala: Boolean): Boolean {
        val perintah = buildList {
            if (!opsiDeveloperAwalnyaNyala) add("settings put global development_settings_enabled 0")
            add("settings put global adb_wifi_enabled 0")
        }.joinToString("; ")
        baca(perintah, 5_000L)
        adb.putus()
        return Settings.Global.getInt(context.contentResolver, "adb_wifi_enabled", 0) == 0
    }

    private companion object {
        /** BatteryManager.BATTERY_PROPERTY_STATE_OF_HEALTH, belum dibuka di SDK. */
        const val BATTERY_PROPERTY_STATE_OF_HEALTH = 10
    }
}
