package com.kodokapp.hayolo.periksa

import com.kodokapp.hayolo.t
import kotlin.math.PI
import kotlin.math.cos

/** Goertzel: bagian energi rekaman yang ada tepat di [frekuensi], 0..1. */
fun porsiNada(sampel: ShortArray, laju: Int, frekuensi: Double): Double {
    if (sampel.isEmpty()) return 0.0
    val k = 2 * cos(2 * PI * frekuensi / laju)
    var s1 = 0.0
    var s2 = 0.0
    var energi = 0.0
    for (x in sampel) {
        val v = x.toDouble()
        val s = v + k * s1 - s2
        s2 = s1
        s1 = s
        energi += v * v
    }
    if (energi == 0.0) return 0.0
    val daya = s1 * s1 + s2 * s2 - k * s1 * s2
    return (2 * daya / (sampel.size * energi)).coerceIn(0.0, 1.0)
}

/** Dipotong per 50 ms lalu diambil mediannya, supaya bunyi sesaat (motor lewat, orang ngomong) nggak menipu. */
fun porsiNadaStabil(sampel: ShortArray, laju: Int, frekuensi: Double): Double {
    val n = laju / 20
    val potongan = (0..sampel.size - n step n).map { porsiNada(sampel.copyOfRange(it, it + n), laju, frekuensi) }
    return if (potongan.isEmpty()) 0.0 else potongan.sorted()[potongan.size / 2]
}

/** Isi sunyi dan bunyi: porsi tiap nada sebelum dan waktu speaker bunyi. */
fun nilaiSuara(sunyi: List<Double>, bunyi: List<Double>, adaSuara: Boolean): Hasil {
    val kedengaran = sunyi.zip(bunyi).count { (s, b) -> b > 0.10 && b > s * 3 }
    return when {
        !adaSuara -> Hasil(Tes.SUARA, Nilai.CATATAN, t("Mikrofonnya nggak nangkap suara sama sekali.", "The mic didn’t pick up any sound."))
        kedengaran == bunyi.size ->
            Hasil(Tes.SUARA, Nilai.BAGUS, t("Speaker bunyi dan mikrofon nangkap suaranya jelas.", "The speaker played and the mic heard it clearly."))
        kedengaran > 0 -> Hasil(
            Tes.SUARA, Nilai.CATATAN,
            t(
                "Suaranya cuma kedengaran sebagian. Speaker atau mikrofonnya mungkin lemah.",
                "The sound only partly came through. The speaker or mic may be weak.",
            ),
        )
        else -> Hasil(
            Tes.SUARA, Nilai.CATATAN,
            t("Mikrofon nggak nangkap bunyi speaker. Salah satunya mungkin rusak.", "The mic didn’t hear the speaker. One of them may be broken."),
        )
    }
}
