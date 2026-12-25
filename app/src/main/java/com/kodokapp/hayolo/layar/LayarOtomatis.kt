package com.kodokapp.hayolo.layar

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.dp
import com.kodokapp.hayolo.Keadaan
import com.kodokapp.hayolo.Langkah
import com.kodokapp.hayolo.Pemeriksaan
import com.kodokapp.hayolo.periksa.Nilai
import com.kodokapp.hayolo.periksa.Tes
import com.kodokapp.hayolo.t

private val BISA_DIULANG = setOf(
    Tes.SENSOR, Tes.GETAR, Tes.SUARA, Tes.KAMERA, Tes.SENTER, Tes.WIFI, Tes.BLUETOOTH, Tes.NFC, Tes.SIM, Tes.GPS, Tes.BEBAN,
)

@Composable
fun LayarOtomatis(vm: Pemeriksaan, keadaan: Keadaan, ulangi: (Tes) -> Unit) {
    val kelar = keadaan.sedang == null && keadaan.maju >= 1f
    val maju by animateFloatAsState(keadaan.maju, label = "maju")
    Kerangka(bawah = if (kelar) ({ TombolUtama(t("Lanjut baca riwayat", "Read history")) { vm.ke(Langkah.RIWAYAT) } }) else null) {
        Judul(if (kelar) t("Kelar", "Done") else t("Lagi dicek", "Checking"))
        if (!kelar) Text(t("Pegang HP-nya, kameranya jangan ketutup. Sekitar satu menit.", "Hold the phone and don’t cover the cameras. About a minute."))
        LinearProgressIndicator(
            progress = { maju },
            modifier = Modifier.fillMaxWidth().height(12.dp),
            color = Kilat,
            trackColor = Color.White,
            strokeCap = StrokeCap.Butt,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        keadaan.sedang?.let { Text(it, style = GayaTebal) }
        for (hasil in keadaan.hasil.values.reversed()) {
            key(hasil.tes) {
                val bisa = kelar && hasil.tes in BISA_DIULANG &&
                    (hasil.nilai == Nilai.DILEWATI || hasil.nilai == Nilai.TIDAK_TERBACA)
                BarisHasil(hasil, muncul = true, ulangi = if (bisa) ({ ulangi(hasil.tes) }) else null)
            }
        }
    }
}
