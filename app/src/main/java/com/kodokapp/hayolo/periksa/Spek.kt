package com.kodokapp.hayolo.periksa

import com.kodokapp.hayolo.t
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
    val asli = t("RAM $ram GB, memori ${namaMemori(memori)}", "$ram GB RAM, ${namaMemori(memori)} storage")
    val beda = buildList {
        if (iklanRam != null && ram < iklanRam) add(t("RAM-nya cuma $ram GB, bukan $iklanRam GB", "RAM is only $ram GB, not $iklanRam GB"))
        if (iklanMemori != null && memori < iklanMemori) add(
                t(
                    "memorinya cuma ${namaMemori(memori)}, bukan ${namaMemori(iklanMemori)}",
                    "storage is only ${namaMemori(memori)}, not ${namaMemori(iklanMemori)}",
                ),
            )
    }
    return when {
        beda.isNotEmpty() -> beda.joinToString(t(", ", "; ")).let {
            Hasil(Tes.SPEK, Nilai.BAHAYA, t("Nggak sesuai iklan: $it.", "Doesn’t match the listing: $it."))
        }
        iklanRam == null && iklanMemori == null ->
            Hasil(Tes.SPEK, Nilai.BAGUS, t("$asli. Cocokkan sendiri sama iklannya ya.", "$asli. Compare it with the listing yourself."))
        else -> Hasil(Tes.SPEK, Nilai.BAGUS, t("$asli, sesuai iklan.", "$asli, matches the listing."))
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
        Hasil(
            Tes.MEREK, Nilai.BAHAYA,
            t(
                "Ngakunya $nama, tapi data pabriknya nyebut $merekPabrik. Bisa jadi HP tiruan.",
                "It calls itself $nama, but its factory files say $merekPabrik. It may be a knockoff.",
            ),
        )
    } else {
        Hasil(Tes.MEREK, Nilai.BAGUS, t("$nama. Cocokkan sama tulisan di dus.", "$nama. Check it against the box."))
    }
}
