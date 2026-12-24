package com.kodokapp.hayolo.periksa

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
        if (resmi != null && resmi in 1..100) return nilaiKesehatan(resmi, "kata Android")

        // Samsung: angka dari pengendali baterainya. -1 berarti nggak pernah diisi.
        val samsung = angka(dumpsysBattery, "mSavedBatteryAsoc")
        if (samsung != null && samsung in 1..100) return nilaiKesehatan(samsung, "catatan Samsung")

        val penuh = angka(sysfs, "charge_full")
        val pabrik = angka(sysfs, "charge_full_design")
        if (penuh != null && pabrik != null && penuh > 0 && pabrik > 0) {
            return nilaiKesehatan((penuh * 100.0 / pabrik).roundToInt(), "${kapasitas(penuh)} dari ${kapasitas(pabrik)}")
        }

        val belajar = angka(statistik, "Last learned battery capacity")
        val perkiraan = angka(statistik, "Estimated battery capacity")
        if (belajar != null && perkiraan != null && belajar > 0 && perkiraan > 0) {
            return nilaiKesehatan((belajar * 100.0 / perkiraan).roundToInt(), "perkiraan Android, $belajar dari $perkiraan mAh")
        }
        return Hasil(Tes.KESEHATAN, Nilai.TIDAK_TERBACA, "Merek ini nggak ngasih lihat kesehatan baterainya.")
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
                "Sering mati atau restart sendiri: ${paksa.size} kali restart paksa, $sistemMacet kali sistem macet belakangan ini.",
            )
            paksa.isNotEmpty() || sistemMacet > 0 -> Hasil(
                Tes.RESTART, Nilai.BAGUS,
                "Pernah ${paksa.size + sistemMacet} kali macet belakangan ini. Sesekali masih wajar.",
            )
            catatan.isEmpty() && boot.isEmpty() -> Hasil(
                Tes.RESTART, Nilai.TIDAK_TERBACA, "Catatannya kosong. Bisa jadi HP-nya baru direset.",
            )
            else -> Hasil(Tes.RESTART, Nilai.BAGUS, "Nggak ada catatan mati atau macet belakangan ini.")
        }
    }

    /** [jenis]: satu jenis akun per baris. Nama akunnya sudah dibuang di sisi shell. */
    fun akun(jenis: String): Hasil {
        val semua = jenis.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val pengunci = semua.mapNotNull { AKUN_PENGUNCI[it] }.distinct()
        return when {
            semua.isEmpty() -> Hasil(Tes.AKUN, Nilai.BAGUS, "Nggak ada akun yang tertinggal.")
            pengunci.isEmpty() -> Hasil(
                Tes.AKUN, Nilai.BAGUS, "Masih ada akun aplikasi biasa. Hilang sendiri waktu direset.",
                sebelumBayar = "Reset pabrik HP-nya di depan kamu.",
            )
            else -> Hasil(
                Tes.AKUN, Nilai.BAGUS,
                "Masih ada akun ${pengunci.joinToString(", ")}. HP bisa terkunci kalau direset sebelum akunnya keluar.",
                sebelumBayar = "Minta penjual keluar dari akun ${pengunci.joinToString(", ")}, lalu reset pabrik HP-nya di depan kamu.",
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
            pemilik != null -> Hasil(Tes.KREDIT, Nilai.BAHAYA, "HP ini masih dipegang aplikasi pengendali ($pemilik). Biasanya HP cicilan atau HP kantor.")
            kg.equals("Active", true) || kg.equals("Locked", true) ->
                Hasil(Tes.KREDIT, Nilai.BAHAYA, "Kunci cicilan Samsung masih aktif di HP ini.")
            pengunci != null -> Hasil(Tes.KREDIT, Nilai.BAHAYA, "Ada aplikasi pengunci cicilan ($pengunci). Minta bukti lunasnya.")
            "Device Policy" !in kebijakan ->
                Hasil(Tes.KREDIT, Nilai.TIDAK_TERBACA, "HP ini nggak ngasih lihat status kuncinya.")
            else -> Hasil(Tes.KREDIT, Nilai.BAGUS, "Nggak ketemu kunci cicilan atau kantor.")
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
                Hasil(Tes.BOOTLOADER, Nilai.CATATAN, "Segel Knox-nya sudah jebol. HP ini pernah dioprek.")
            keadaan == "orange" || terkunci == "0" || vbmeta == "unlocked" -> Hasil(Tes.BOOTLOADER, Nilai.CATATAN, BOOTLOADER_TERBUKA)
            keadaan == "green" && (terkunci == "1" || vbmeta == "locked") -> Hasil(Tes.BOOTLOADER, Nilai.BAGUS, "Terkunci, sistemnya asli bawaan pabrik.")
            else -> null
        }
    }

    const val BOOTLOADER_TERBUKA = "Sudah dibuka, sistemnya bisa diganti orang. Aplikasi bank bisa nolak jalan di sini."
}
