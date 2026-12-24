package com.kodokapp.hayolo.periksa

import kotlin.math.abs

private val UKURAN_RAM = listOf(1, 2, 3, 4, 6, 8, 12, 16, 18, 24, 32)
private val UKURAN_MEMORI = listOf(8, 16, 32, 64, 128, 256, 512, 1024, 2048)

/** Sistem selalu menyisihkan sebagian RAM, jadi dibulatkan ke atas ke ukuran yang dijual. */
fun ramDijual(byte: Long): Int {
    val gib = byte / (1024.0 * 1024 * 1024)
    return UKURAN_RAM.firstOrNull { it >= gib - 0.05 } ?: UKURAN_RAM.last()
}

fun memoriDijual(byte: Long): Int {
    val gb = byte / 1e9
    return UKURAN_MEMORI.minBy { abs(it - gb) }
}

fun namaMemori(gb: Int) = if (gb >= 1024) "${gb / 1024} TB" else "$gb GB"

/** [iklanRam]/[iklanMemori] null = pembeli nggak ngisi. */
fun nilaiSpek(ram: Int, memori: Int, iklanRam: Int?, iklanMemori: Int?): Hasil {
    val asli = "RAM $ram GB, memori ${namaMemori(memori)}"
    val beda = buildList {
        if (iklanRam != null && ram < iklanRam) add("RAM-nya cuma $ram GB, bukan $iklanRam GB")
        if (iklanMemori != null && memori < iklanMemori) add("memorinya cuma ${namaMemori(memori)}, bukan ${namaMemori(iklanMemori)}")
    }
    return when {
        beda.isNotEmpty() -> Hasil(Tes.SPEK, Nilai.BAHAYA, "Nggak sesuai iklan: ${beda.joinToString(", ")}.")
        iklanRam == null && iklanMemori == null -> Hasil(Tes.SPEK, Nilai.BAGUS, "$asli. Cocokkan sendiri sama iklannya ya.")
        else -> Hasil(Tes.SPEK, Nilai.BAGUS, "$asli, sesuai iklan.")
    }
}

/** Merek yang memang satu keluarga dan biasa saling pinjam nama di bagian pabriknya. */
private val KELUARGA = listOf(
    setOf("samsung"),
    setOf("google"),
    setOf("xiaomi", "redmi", "poco", "blackshark"),
    setOf("oppo", "realme", "oneplus"),
    setOf("vivo", "iqoo"),
    setOf("infinix", "tecno", "itel", "transsion"),
    setOf("huawei", "honor"),
    setOf("asus"), setOf("sony"), setOf("nokia", "hmd"), setOf("motorola", "lenovo"), setOf("advan"), setOf("evercoss"),
)

private fun keluarga(merek: String) = KELUARGA.indexOfFirst { merek.trim().lowercase() in it }

/** Merek yang tampil dibandingkan dengan merek di partisi pabrik. Nama yang nggak dikenal diabaikan. */
fun nilaiMerek(merek: String, model: String, merekPabrik: String?): Hasil {
    val tampil = keluarga(merek)
    val pabrik = merekPabrik?.let(::keluarga) ?: -1
    val nama = if (model.startsWith(merek, ignoreCase = true)) model else "$merek $model"
    return if (tampil >= 0 && pabrik >= 0 && tampil != pabrik) {
        Hasil(Tes.MEREK, Nilai.BAHAYA, "Ngakunya $nama, tapi bagian pabriknya tertulis $merekPabrik. Bisa jadi HP tiruan.")
    } else {
        Hasil(Tes.MEREK, Nilai.BAGUS, "$nama. Cocokkan sama tulisan di dus.")
    }
}
