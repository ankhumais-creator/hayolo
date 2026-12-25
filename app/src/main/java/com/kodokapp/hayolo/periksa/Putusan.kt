package com.kodokapp.hayolo.periksa

import com.kodokapp.hayolo.t

enum class Vonis(private val teks: () -> String) {
    JANGAN_BELI({ t("Jangan beli", "Don’t buy") }),
    TAWAR({ t("Tawar lagi", "Haggle") }),
    BELUM_LENGKAP({ t("Belum lengkap", "Not finished") }),
    AMAN({ t("Aman", "Looks good") });

    val judul get() = teks()
}

data class Putusan(
    val vonis: Vonis,
    /** Yang bikin vonisnya begitu, paling parah dulu. */
    val alasan: List<Hasil>,
    /** Tes penting yang belum ada hasil jelasnya. */
    val belum: List<Tes>,
    val sebelumBayar: List<String>,
)

fun putuskan(hasil: Collection<Hasil>): Putusan {
    val per = hasil.associateBy { it.tes }
    val bahaya = hasil.filter { it.nilai == Nilai.BAHAYA }.sortedBy { it.tes.ordinal }
    val catatan = hasil.filter { it.nilai == Nilai.CATATAN }.sortedBy { it.tes.ordinal }
    val belum = Tes.entries.filter { tes ->
        tes.penting && per[tes].let { it == null || it.nilai == Nilai.TIDAK_TERBACA || it.nilai == Nilai.DILEWATI }
    }
    val vonis = when {
        bahaya.isNotEmpty() -> Vonis.JANGAN_BELI
        // Sebelum TAWAR: "boleh dibeli" nggak boleh keluar selama kunci cicilan, IMEI, dan kawannya belum dicek.
        belum.isNotEmpty() -> Vonis.BELUM_LENGKAP
        catatan.isNotEmpty() -> Vonis.TAWAR
        else -> Vonis.AMAN
    }
    return Putusan(
        vonis = vonis,
        alasan = bahaya + catatan,
        belum = belum,
        sebelumBayar = hasil.sortedBy { it.tes.ordinal }.mapNotNull { it.sebelumBayar }.distinct(),
    )
}

private fun kosong(n: Nilai) = n == Nilai.TIDAK_TERBACA || n == Nilai.DILEWATI

/** Satu tes bisa punya dua sumber (aplikasi dan ADB). Yang jelas mengalahkan yang kosong, yang parah mengalahkan yang bagus. */
fun gabung(lama: Hasil?, baru: Hasil): Hasil = when {
    lama == null || kosong(lama.nilai) -> baru
    kosong(baru.nilai) -> lama
    lama.nilai > baru.nilai -> lama
    else -> baru
}
