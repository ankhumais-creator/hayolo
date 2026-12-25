package com.kodokapp.hayolo.periksa

import com.kodokapp.hayolo.t
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

/** Membaca keluaran perintah shell. Murni teks, supaya bisa diuji dengan contoh dari macam-macam merek. */
object PembacaRiwayat {

    private const val HARI_MS = 86_400_000L

    fun bacaProp(teks: String): Map<String, String> =
        Regex("""^\[([^\]]+)]: \[(.*)]$""", RegexOption.MULTILINE).findAll(teks)
            .associate { it.groupValues[1] to it.groupValues[2] }

    /** Baris "kunci: angka" atau "kunci=angka". */
    private fun angka(teks: String, kunci: String): Int? =
        Regex("""(?mi)^\s*\[?${Regex.escape(kunci)}\s*[:=]\s*\[?(-?\d+)""").find(teks)?.groupValues?.get(1)?.toLongOrNull()
            ?.takeIf { it in Int.MIN_VALUE..Int.MAX_VALUE }?.toInt()

    /**
     * Kesehatan baterai dari sumber paling tepercaya ke yang paling kasar.
     * [resmi]: angka state-of-health dari Android sendiri. [statistik]: keluaran `dumpsys batterystats`.
     */
    fun kesehatan(resmi: Int?, dumpsysBattery: String, sysfs: String, statistik: String): Hasil {
        if (resmi != null && resmi in 1..100) return nilaiKesehatan(resmi, t("kata Android", "from Android"))

        // Samsung: angka dari pengendali baterainya. -1 berarti nggak pernah diisi.
        val samsung = angka(dumpsysBattery, "mSavedBatteryAsoc")
        if (samsung != null && samsung in 1..100) return nilaiKesehatan(samsung, t("catatan Samsung", "Samsung’s record"))

        val penuh = angka(sysfs, "charge_full")
        val pabrik = angka(sysfs, "charge_full_design")
        if (penuh != null && pabrik != null && penuh > 0 && pabrik > 0) {
            val sumber = t("${kapasitas(penuh)} dari ${kapasitas(pabrik)}", "${kapasitas(penuh)} of ${kapasitas(pabrik)}")
            return nilaiKesehatan((penuh * 100.0 / pabrik).roundToInt(), sumber)
        }

        val belajar = angka(statistik, "Last learned battery capacity")
        val perkiraan = angka(statistik, "Estimated battery capacity")
        if (belajar != null && perkiraan != null && belajar > 0 && perkiraan > 0) {
            val sumber = t("perkiraan Android, $belajar dari $perkiraan mAh", "Android estimate, $belajar of $perkiraan mAh")
            return nilaiKesehatan((belajar * 100.0 / perkiraan).roundToInt(), sumber)
        }
        return Hasil(Tes.KESEHATAN, Nilai.TIDAK_TERBACA, t("Merek ini nggak ngasih lihat kesehatan baterainya.", "This brand doesn’t show battery health."))
    }

    private fun kapasitas(mentah: Int) = "${if (mentah > 100_000) mentah / 1000 else mentah} mAh"

    fun siklus(dumpsysBattery: String, sysfs: String): Int? =
        angka(sysfs, "cycle_count")?.takeIf { it > 0 }
            ?: angka(dumpsysBattery, "Cycle count")?.takeIf { it > 0 }

    /**
     * [dropbox]: `dumpsys dropbox`, isinya catatan beberapa hari terakhir.
     * [alasanBoot]: `persist.sys.boot.reason.history`, beberapa nyala terakhir berikut sebabnya.
     */
    fun restart(dropbox: String, alasanBoot: String, sekarang: Long): Hasil {
        val batas = sekarang - 14 * HARI_MS
        val tanggal = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val catatan = Regex("""(?m)^\s*(\d{4}-\d\d-\d\d \d\d:\d\d:\d\d)\s+(\S+)""").findAll(dropbox)
            .mapNotNull { m -> tanggal.parse(m.groupValues[1])?.time?.let { it to m.groupValues[2] } }
            .filter { it.first >= batas }
            .toList()
        // Satu kejadian bisa menulis beberapa catatan sekaligus, jadi dihitung per 10 menit.
        fun kejadian(cocok: (String) -> Boolean) = catatan.filter { cocok(it.second) }.map { it.first / 600_000 }.distinct().size
        val sistemMacet = kejadian { it in setOf("SYSTEM_RESTART", "system_server_watchdog", "system_server_crash", "system_server_pre_watchdog") }

        val boot = alasanBoot.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val paksa = boot.filter { baris ->
            val b = baris.lowercase()
            "panic" in b || "watchdog" in b || "thermal" in b || "undervoltage" in b || "hard_reset" in b
        }.filter { baris ->
            val kapan = baris.substringAfterLast(',').toLongOrNull()
            kapan == null || kapan * 1000 >= sekarang - 30 * HARI_MS
        }
        return when {
            paksa.size >= 2 || paksa.size + sistemMacet >= 3 -> Hasil(
                Tes.RESTART, Nilai.CATATAN,
                t(
                    "Sering mati atau restart sendiri: ${paksa.size} kali restart paksa, $sistemMacet kali sistem macet belakangan ini.",
                    "Keeps shutting down or restarting: ${jamak(paksa.size, "forced restart")}, ${jamak(sistemMacet, "system freeze")} lately.",
                ),
            )
            paksa.isNotEmpty() || sistemMacet > 0 -> (paksa.size + sistemMacet).let { n ->
                Hasil(
                    Tes.RESTART, Nilai.BAGUS,
                    t(
                        "Pernah $n kali macet belakangan ini. Sesekali masih wajar.",
                        "Froze ${if (n == 1) "once" else "$n times"} lately. Once in a while is normal.",
                    ),
                )
            }
            catatan.isEmpty() && boot.isEmpty() -> Hasil(
                Tes.RESTART, Nilai.TIDAK_TERBACA,
                t("Catatannya kosong. Bisa jadi HP-nya baru direset.", "The logs are empty. The phone may have just been reset."),
            )
            else -> Hasil(
                Tes.RESTART, Nilai.BAGUS,
                t("Nggak ada catatan mati atau macet belakangan ini.", "No recent shutdowns or freezes on record."),
            )
        }
    }

    private fun jamak(n: Int, satu: String) = if (n == 1) "1 $satu" else "$n ${satu}s"

    /** [jenis]: satu jenis akun per baris. Nama akunnya sudah dibuang di sisi shell. */
    fun akun(jenis: String): Hasil {
        val semua = jenis.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val pengunci = semua.mapNotNull { AKUN_PENGUNCI[it] }.distinct()
        val nama = pengunci.joinToString(", ")
        return when {
            semua.isEmpty() -> Hasil(Tes.AKUN, Nilai.BAGUS, t("Nggak ada akun yang masih nyangkut.", "No accounts left on it."))
            pengunci.isEmpty() -> Hasil(
                Tes.AKUN, Nilai.BAGUS,
                t("Masih ada akun aplikasi biasa. Hilang sendiri waktu direset.", "Only regular app accounts left. A reset removes them."),
                sebelumBayar = t("Reset pabrik HP-nya di depan kamu.", "Factory reset the phone in front of you."),
            )
            else -> Hasil(
                Tes.AKUN, Nilai.BAGUS,
                t(
                    "Masih ada akun $nama. HP bisa terkunci kalau direset sebelum akunnya keluar.",
                    "Still signed in to $nama. A reset before signing out can lock the phone.",
                ),
                sebelumBayar = t(
                    "Minta penjual keluar dari akun $nama, lalu reset pabrik HP-nya di depan kamu.",
                    "Have the seller sign out of $nama. Then factory reset the phone in front of you.",
                ),
            )
        }
    }

    private val AKUN_PENGUNCI = mapOf(
        "com.google" to "Google",
        "com.xiaomi" to "Xiaomi",
        "com.osp.app.signin" to "Samsung",
        "com.oppo.usercenter" to "OPPO",
        "com.heytap.account" to "HeyTap",
        "com.huawei.hwid" to "Huawei",
        "com.hihonor.id" to "Honor",
        "BBKOnLineService" to "vivo",
    )

    /**
     * [kebijakan]: `dumpsys device_policy`. [paket]: `pm list packages`.
     * Pemilik perangkat (device owner) dipasang waktu HP pertama dinyalakan: oleh kantor atau pemberi cicilan.
     */
    fun kredit(kebijakan: String, prop: Map<String, String>, paket: String): Hasil {
        val pemilik = Regex("""(?s)Device Owner[^\n]*:\s*\n?.{0,400}?(?:package=|ComponentInfo\{)([\w.]+)""").find(kebijakan)?.groupValues?.get(1)
        val kg = prop["knox.kg.state"].orEmpty()
        val terpasang = paket.lines().map { it.removePrefix("package:").trim() }
        val pengunci = terpasang.firstOrNull { p -> PAKET_PENGUNCI.any { it.containsMatchIn(p) } }
        return when {
            pemilik != null -> Hasil(
                Tes.KREDIT, Nilai.BAHAYA,
                t(
                    "HP ini masih dipegang aplikasi pengelola ($pemilik). Biasanya HP cicilan atau HP kantor.",
                    "A device manager app still controls this phone ($pemilik). Usually a financed or company phone.",
                ),
            )
            kg.equals("Active", true) || kg.equals("Locked", true) -> Hasil(
                Tes.KREDIT, Nilai.BAHAYA,
                t("Kunci cicilan Samsung masih aktif di HP ini.", "Samsung’s finance lock is still active on this phone."),
            )
            pengunci != null -> Hasil(
                Tes.KREDIT, Nilai.BAHAYA,
                t(
                    "Ada aplikasi pengunci cicilan ($pengunci). Minta bukti lunasnya.",
                    "Found a finance lock app ($pengunci). Ask for proof it’s paid off.",
                ),
            )
            "Device Policy" !in kebijakan -> Hasil(
                Tes.KREDIT, Nilai.TIDAK_TERBACA,
                t("HP ini nggak ngasih lihat status kuncinya.", "This phone doesn’t show its lock status."),
            )
            else -> Hasil(Tes.KREDIT, Nilai.BAGUS, t("Nggak ketemu kunci cicilan atau kantor.", "No finance or company lock found."))
        }
    }

    /**
     * Hanya aplikasi yang memang dipasang untuk cicilan. Komponen bawaan seperti
     * com.google.android.devicelockcontroller dan com.samsung.android.kgclient ada di HP normal juga.
     */
    private val PAKET_PENGUNCI = listOf(
        Regex("""^com\.google\.android\.apps\.devicelock$"""),
        Regex("""payjoy"""),
    )

    fun bootloader(prop: Map<String, String>): Hasil? {
        val keadaan = prop["ro.boot.verifiedbootstate"].orEmpty()
        val terkunci = prop["ro.boot.flash.locked"].orEmpty()
        val vbmeta = prop["ro.boot.vbmeta.device_state"].orEmpty()
        return when {
            prop["ro.boot.warranty_bit"] == "1" || prop["ro.warranty_bit"] == "1" ->
                Hasil(
                    Tes.BOOTLOADER, Nilai.CATATAN,
                    t("Segel Knox-nya sudah jebol. HP ini pernah dioprek.", "The Knox seal is tripped. Someone has tinkered with this phone."),
                )
            keadaan == "orange" || terkunci == "0" || vbmeta == "unlocked" -> Hasil(Tes.BOOTLOADER, Nilai.CATATAN, BOOTLOADER_TERBUKA)
            keadaan == "green" && (terkunci == "1" || vbmeta == "locked") -> Hasil(Tes.BOOTLOADER, Nilai.BAGUS, BOOTLOADER_TERKUNCI)
            else -> null
        }
    }

    val BOOTLOADER_TERBUKA
        get() = t(
            "Sudah dibuka, sistemnya bisa diganti orang. Aplikasi bank bisa nggak mau jalan di sini.",
            "Unlocked, so someone could replace the system. Banking apps may refuse to run on it.",
        )

    val BOOTLOADER_TERKUNCI get() = t("Terkunci, sistemnya asli bawaan pabrik.", "Locked, with the original factory system.")
}
