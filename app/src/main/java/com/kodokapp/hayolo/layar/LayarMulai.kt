package com.kodokapp.hayolo.layar

import android.Manifest
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kodokapp.hayolo.Bahasa
import com.kodokapp.hayolo.Keadaan
import com.kodokapp.hayolo.Pemeriksaan
import com.kodokapp.hayolo.periksa.namaMemori
import com.kodokapp.hayolo.t

@Composable
fun LayarMulai(vm: Pemeriksaan, keadaan: Keadaan) {
    val minta = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { vm.mulaiOtomatis() }
    val context = LocalContext.current
    val activity = LocalActivity.current
    Kerangka(bawah = {
        TombolUtama(t("Periksa HP ini", "Check this phone")) {
            val izin = buildList {
                add(Manifest.permission.RECORD_AUDIO)
                add(Manifest.permission.CAMERA)
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
                if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
            }
            minta.launch(izin.toTypedArray())
        }
    }) {
        Judul("Hayolo", 72f)
        Text(t("Cek HP bekas sebelum dibayar.", "Check a used phone before you pay."), style = GayaSubjudul)
        val id = keadaan.identitas
        if (id == null) {
            Text(t("Lagi baca HP-nya...", "Reading the phone..."))
        } else {
            Text(id.nama, style = GayaSubjudul)
            Text("${id.android} · ${id.chipset} · GPU ${id.namaGpu}")
        }
        Subjudul(t("Siapin dulu", "Before you start"))
        Text(t("1. Cabut casnya.", "1. Unplug the charger."))
        Text(t("2. Pasang kartu SIM kamu. Dapat sinyal berarti IMEI-nya nggak diblokir.", "2. Put in your SIM. Getting a signal means your carrier isn’t blocking the phone."))
        Text(t("3. Sambungkan ke Wi-Fi atau hotspot HP kamu.", "3. Connect to Wi-Fi or your phone’s hotspot."))
        Text(t("4. Pegang HP-nya, kamera belakangnya jangan ketutup.", "4. Hold the phone. Don’t cover the back cameras."))
        BilahKayu()
        Subjudul(t("Kata penjual, RAM-nya berapa?", "How much RAM does the seller claim?"))
        Pilihan(listOf(3, 4, 6, 8, 12, 16), keadaan.iklanRam, { "$it GB" }) { vm.pilihIklan(it, keadaan.iklanMemori) }
        Subjudul(t("Memorinya berapa?", "How much storage?"))
        Pilihan(listOf(32, 64, 128, 256, 512, 1024), keadaan.iklanMemori, ::namaMemori) { vm.pilihIklan(keadaan.iklanRam, it) }
        Text(t("Boleh dikosongin.", "You can leave these blank."))
        BilahKayu()
        Text(t("Bahasa", "Language"), Modifier.semantics { heading() }, style = GayaTebal)
        Pilihan(listOf("auto", "id", "en"), Bahasa.pilihan, ::namaPilihanBahasa) { baru ->
            // null = pilihan yang lagi aktif dipencet lagi.
            if (baru != null) {
                Bahasa.simpan(context, baru)
                activity?.recreate()
            }
        }
    }
}

private fun namaPilihanBahasa(kode: String) = when (kode) {
    "id" -> "Indonesia"
    "en" -> "English"
    else -> t("Otomatis", "Automatic")
}

@Composable
private fun <T> Pilihan(daftar: List<T>, terpilih: T?, nama: (T) -> String, pilih: (T?) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (n in daftar) {
            val aktif = n == terpilih
            Box(
                Modifier.heightIn(min = 48.dp).widthIn(min = 72.dp)
                    .background(if (aktif) Kilat else Color.Transparent, Sudut)
                    .border(2.dp, if (aktif) Kilat else Tinta, Sudut)
                    .toggleable(aktif, role = Role.Checkbox) { pilih(if (it) n else null) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) { Text(nama(n), style = GayaTombol, color = if (aktif) Color.White else Tinta) }
        }
    }
}
