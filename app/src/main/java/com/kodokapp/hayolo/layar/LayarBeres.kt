package com.kodokapp.hayolo.layar

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.kodokapp.hayolo.Keadaan
import com.kodokapp.hayolo.Langkah
import com.kodokapp.hayolo.Pemeriksaan

@Composable
fun LayarBeres(vm: Pemeriksaan, keadaan: Keadaan) {
    val context = LocalContext.current
    // beresin() diabaikan kalau mesinnya masih sibuk, jadi ditunggu sampai nganggur.
    val bisaMulai = keadaan.sedang == null && keadaan.beres == null
    LaunchedEffect(bisaMulai) { if (bisaMulai) vm.beresin() }
    fun copot() {
        runCatching { context.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${context.packageName}"))) }
            .onFailure { context.buka(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")) }
    }
    Kerangka(bawah = {
        when (keadaan.beres) {
            true -> {
                TombolKedua("Balik ke hasil") { vm.ke(Langkah.HASIL) }
                TombolUtama("Copot Hayolo") { copot() }
            }
            false -> {
                TombolKedua("Copot Hayolo") { copot() }
                TombolUtama("Matikan Debugging") { context.buka(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, sorot = "toggle_adb_wireless") }
            }
            null -> Unit
        }
    }) {
        Judul("Beresin HP-nya")
        when (keadaan.beres) {
            true -> Text("Setelannya sudah balik kayak semula.")
            false -> Text("Debugging nirkabelnya masih nyala. Matikan sendiri lewat tombol ini.")
            null -> Text(keadaan.sedang ?: "Sebentar ya...")
        }
        if (keadaan.beres != null) {
            Text("Sudah kirim hasilnya ke HP kamu? Kalau dicopot, hasilnya ikut hilang.", style = GayaTebal)
        }
    }
}
