package com.kodokapp.hayolo.layar

import android.Manifest
import android.os.Build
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.kodokapp.hayolo.Keadaan
import com.kodokapp.hayolo.Pemeriksaan
import com.kodokapp.hayolo.periksa.namaMemori

@Composable
fun LayarMulai(vm: Pemeriksaan, keadaan: Keadaan) {
    val minta = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { vm.mulaiOtomatis() }
    Kerangka(bawah = {
        TombolUtama("Periksa HP ini") {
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
        Text("Cek HP bekas sebelum dibayar.", style = GayaSubjudul)
        val id = keadaan.identitas
        if (id == null) {
            Text("Lagi baca HP-nya...")
        } else {
            Text(id.nama, style = GayaSubjudul)
            Text("${id.android} · ${id.chipset} · GPU ${id.gpu}")
        }
        Subjudul("Siapin dulu")
        Text("1. Cabut casnya.")
        Text("2. Pasang kartu SIM kamu. Dapat sinyal berarti IMEI-nya nggak diblokir.")
        Text("3. Sambungkan ke Wi-Fi atau hotspot HP kamu.")
        Text("4. Pegang HP-nya, kamera belakangnya jangan ketutup.")
        BilahKayu()
        Subjudul("Kata penjual, RAM-nya berapa?")
        Pilihan(listOf(3, 4, 6, 8, 12, 16), keadaan.iklanRam, { "$it GB" }) { vm.pilihIklan(it, keadaan.iklanMemori) }
        Subjudul("Memorinya berapa?")
        Pilihan(listOf(32, 64, 128, 256, 512, 1024), keadaan.iklanMemori, ::namaMemori) { vm.pilihIklan(keadaan.iklanRam, it) }
        Text("Boleh dikosongin.")
    }
}

@Composable
private fun Pilihan(daftar: List<Int>, terpilih: Int?, nama: (Int) -> String, pilih: (Int?) -> Unit) {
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
