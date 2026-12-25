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
import com.kodokapp.hayolo.t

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
                TombolKedua(t("Balik ke hasil", "Back to results")) { vm.ke(Langkah.HASIL) }
                TombolUtama(t("Hapus Hayolo", "Uninstall Hayolo")) { copot() }
            }
            false -> {
                TombolKedua(t("Hapus Hayolo", "Uninstall Hayolo")) { copot() }
                TombolUtama(t("Matikan debugging", "Turn off debugging")) { context.buka(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, sorot = "toggle_adb_wireless") }
            }
            null -> Unit
        }
    }) {
        Judul(t("Beresin HP-nya", "Clean up this phone"))
        when (keadaan.beres) {
            true -> Text(t("Setelannya sudah balik kayak semula.", "Settings are back to how they were."))
            false -> Text(t("Debugging nirkabelnya masih nyala. Matikan sendiri lewat tombol di bawah.", "Wireless debugging is still on. Turn it off with the button below."))
            null -> Text(keadaan.sedang ?: t("Sebentar ya...", "One moment..."))
        }
        if (keadaan.beres != null) {
            Text(t("Sudah kirim hasilnya ke HP kamu? Kalau Hayolo dihapus, hasilnya ikut hilang.", "Sent the results to your phone? Uninstalling deletes them."), style = GayaTebal)
        }
    }
}
