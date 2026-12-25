package com.kodokapp.hayolo.periksa

import com.kodokapp.hayolo.t
import kotlin.math.abs
import kotlin.math.roundToInt

/** Sebagian HP melapor miliampere, bukan mikroampere, dan tandanya beda-beda. Hasilnya mA, selalu positif. */
fun arusMa(mentah: Int): Int? = when {
    mentah == Int.MIN_VALUE || mentah == 0 -> null
    abs(mentah) < 15_000 -> abs(mentah)
    else -> abs(mentah) / 1000
}

/** Sebagian HP melapor mikrovolt. */
fun teganganMv(mentah: Int): Int? = when {
    mentah <= 0 -> null
    mentah > 100_000 -> mentah / 1000
    mentah < 10 -> mentah * 1000
    else -> mentah
}

data class Contoh(val teganganMv: Int, val arusMa: Int?)

/**
 * Tegangan baterai soak ambles waktu prosesor dikebut. Batasnya sengaja longgar:
 * hanya yang jelas-jelas parah yang ditandai.
 */
fun nilaiBeban(santai: List<Contoh>, berat: List<Contoh>, turunPersen: Int, suhuC: Double): Hasil {
    // Satu nilai tegangan yang sama terus artinya HP-nya nggak memperbarui angkanya, bukan baterainya kuat.
    if (santai.isEmpty() || berat.isEmpty() || (santai + berat).map { it.teganganMv }.distinct().size < 2) {
        return Hasil(Tes.BEBAN, Nilai.TIDAK_TERBACA, t("HP ini nggak ngasih data tegangan yang cukup.", "This phone doesn’t share enough voltage data."))
    }
    val v0 = santai.map { it.teganganMv }.sorted().let { it[it.size / 2] }
    val v1 = berat.minOf { it.teganganMv }
    val turun = (v0 - v1).coerceAtLeast(0)
    val i0 = santai.mapNotNull { it.arusMa }.average()
    val i1 = berat.mapNotNull { it.arusMa }.average()
    val hambatan = if (i0.isNaN() || i1.isNaN() || i1 - i0 < 300) null else turun / (i1 - i0) * 1000
    val angka = t(
        "Tegangan turun $turun mV waktu dikebut, suhu ${suhuC.roundToInt()}°C.",
        "Voltage dropped $turun mV under load. Temperature: ${suhuC.roundToInt()}°C.",
    )
    return when {
        turunPersen >= 3 -> Hasil(
            Tes.BEBAN, Nilai.CATATAN,
            t(
                "Baterai ambles $turunPersen% padahal cuma dikebut sebentar. Kemungkinan soak.",
                "Battery dropped $turunPersen% in a short stress test. It’s likely worn out.",
            ),
        )
        turun > 500 || (hambatan != null && hambatan > 400 && turun > 150) -> Hasil(
            Tes.BEBAN, Nilai.CATATAN,
            t("$angka Turunnya parah, kemungkinan baterainya soak.", "$angka That’s a big drop. The battery is likely worn out."),
        )
        suhuC >= 48 -> Hasil(Tes.BEBAN, Nilai.CATATAN, t("$angka Kepanasan buat tes sesingkat ini.", "$angka Too hot for such a short test."))
        else -> Hasil(Tes.BEBAN, Nilai.BAGUS, t("$angka Masih wajar.", "$angka That’s normal."))
    }
}

fun nilaiSiklus(siklus: Int): Hasil = when {
    siklus <= 0 -> Hasil(Tes.SIKLUS, Nilai.TIDAK_TERBACA, t("HP ini nggak nyatat jumlah casnya.", "This phone doesn’t count charge cycles."))
    siklus >= 800 -> Hasil(
        Tes.SIKLUS, Nilai.CATATAN,
        t("Sudah $siklus siklus cas. Siap-siap ganti baterai.", "$siklus charge cycles already. Plan on a new battery."),
    )
    else -> Hasil(Tes.SIKLUS, Nilai.BAGUS, t("$siklus siklus cas.", if (siklus == 1) "1 charge cycle." else "$siklus charge cycles."))
}

fun nilaiKesehatan(persen: Int, sumber: String): Hasil {
    fun isi(angka: Int) = t("Sisa $angka% dari waktu baru ($sumber).", "Holds $angka% of what it did when new ($sumber).")
    return when {
        persen !in 20..115 -> Hasil(
            Tes.KESEHATAN, Nilai.TIDAK_TERBACA,
            t("Angka dari HP-nya nggak masuk akal, jadi nggak dipakai.", "The battery reading makes no sense, so it’s ignored."),
        )
        persen < 80 -> Hasil(
            Tes.KESEHATAN, Nilai.CATATAN,
            t("${isi(persen)} Di bawah 80%, waktunya ganti baterai.", "${isi(persen)} Below 80%, so it’s time for a new battery."),
        )
        else -> Hasil(Tes.KESEHATAN, Nilai.BAGUS, isi(persen.coerceAtMost(100)))
    }
}
