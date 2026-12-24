package com.kodokapp.hayolo.layar

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kodokapp.hayolo.Keadaan
import com.kodokapp.hayolo.periksa.Nilai
import com.kodokapp.hayolo.periksa.Tes

@Composable
fun TesKamera(t: Tesnya, keadaan: Keadaan) {
    val lama = keadaan.hasil[Tes.KAMERA]
    // Kamera yang nggak bisa dibuka nggak boleh ketutup jawaban "Jernih".
    val gagalBuka = lama?.takeIf { it.nilai == Nilai.CATATAN && it.isi.startsWith("Nggak bisa dibuka") }
    Kerangka(bawah = {
        TombolKedua("Ada yang jelek") {
            val jelek = "Ada kamera yang fotonya jelek."
            val awalan = gagalBuka?.isi?.removeSuffix(" $jelek")?.plus(" ").orEmpty()
            t.selesai(Nilai.CATATAN, awalan + jelek)
        }
        TombolUtama("Jernih") {
            if (gagalBuka != null) t.selesai(null)
            else t.selesai(Nilai.BAGUS, "${keadaan.foto.size} kamera, fotonya jernih.")
        }
        TombolTeks("Lewati") { if (lama?.nilai == Nilai.CATATAN) t.selesai(null) else t.lewati() }
    }) {
        Judul(t.tes.judul)
        Text("Semua fotonya jernih? Cari bercak, buram, atau garis.")
        gagalBuka?.let { Text(it.isi, style = GayaTebal) }
        for (foto in keadaan.foto) {
            Subjudul(foto.nama)
            val gambar = remember(foto) { foto.gambar.asImageBitmap() }
            Image(gambar, foto.nama, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
        }
    }
}

private val TANYA_BODI = listOf(
    "Layar atau bodi belakangnya renggang?" to "renggang",
    "Bekas dibongkar? Lihat baut sama lemnya." to "bekas dibongkar",
    "Stiker di slot SIM berubah merah? Itu tanda pernah kena air." to "pernah kena air",
    "Bodinya bengkok atau penyok parah?" to "bengkok",
)

@Composable
fun TesFisik(t: Tesnya) {
    // Satu huruf per pertanyaan: '-' belum, 'y' iya, 'n' nggak.
    var jawab by rememberSaveable { mutableStateOf("----") }
    Kerangka(bawah = {
        TombolUtama("Simpan", aktif = '-' !in jawab) {
            val ada = TANYA_BODI.filterIndexed { i, _ -> jawab[i] == 'y' }.map { it.second }
            if (ada.isEmpty()) {
                t.selesai(Nilai.BAGUS, "Bodinya oke.")
            } else {
                val kembung = if (jawab[0] == 'y') " Renggang bisa berarti baterainya kembung." else ""
                t.selesai(Nilai.CATATAN, "Catatan bodi: ${ada.joinToString(", ")}.$kembung")
            }
        }
        TombolTeks("Lewati") { t.lewati() }
    }) {
        Judul(t.tes.judul)
        TANYA_BODI.forEachIndexed { i, (tanya, _) ->
            Text(tanya, style = GayaTebal)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((huruf, nama) in listOf('n' to "Nggak", 'y' to "Iya")) {
                    val pilih = { jawab = jawab.substring(0, i) + huruf + jawab.substring(i + 1) }
                    Pilih(nama, jawab[i] == huruf, Modifier.weight(1f), pilih)
                }
            }
        }
    }
}

@Composable
private fun Pilih(teks: String, aktif: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 48.dp)
            .background(if (aktif) Kilat else Color.Transparent, Sudut)
            .border(2.dp, if (aktif) Kilat else Tinta, Sudut)
            .selectable(aktif, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(teks, style = GayaTombol, color = if (aktif) Color.White else Tinta) }
}

@Composable
fun TesImei(t: Tesnya) {
    val context = LocalContext.current
    var dus by rememberSaveable { mutableStateOf<Boolean?>(null) } // true = dusnya ada dan cocok
    var luar by rememberSaveable { mutableStateOf<String?>(null) }

    fun simpulkan(cek: String?) {
        when {
            luar == "iya" && cek == "nggak" ->
                t.selesai(Nilai.BAHAYA, "HP luar negeri yang IMEI-nya nggak terdaftar. Sinyalnya bisa diblokir kapan aja.")
            luar == "iya" && cek == "belum" -> t.selesai(Nilai.DILEWATI, "HP luar negeri, IMEI-nya belum dicek di Bea Cukai.")
            dus != true -> t.selesai(Nilai.CATATAN, "Nggak ada dusnya, jadi IMEI-nya nggak bisa dicocokin.")
            else -> {
                val terdaftar = if (cek == "terdaftar") " Terdaftar di Bea Cukai." else ""
                t.selesai(Nilai.BAGUS, "IMEI-nya cocok sama dus.$terdaftar")
            }
        }
    }

    Kerangka(bawah = {
        when {
            dus == null -> {
                TombolKedua("Nggak ada dusnya") { dus = false }
                TombolKedua("Beda") {
                    t.selesai(
                        Nilai.BAHAYA,
                        "IMEI di HP beda sama di dus. Mesinnya bisa jadi pernah ditukar, atau itu dus HP lain.",
                    )
                }
                TombolUtama("Sama") { dus = true }
            }
            luar == null -> {
                TombolKedua("Nggak tahu") { luar = "tahu" }
                TombolKedua("Iya") { luar = "iya" }
                TombolUtama("Bukan") { simpulkan(null) }
            }
            else -> {
                TombolKedua("Belum dicek") { simpulkan("belum") }
                TombolKedua("Nggak ketemu") { simpulkan("nggak") }
                TombolUtama("Terdaftar") { simpulkan("terdaftar") }
            }
        }
        TombolTeks("Lewati") { t.lewati() }
    }) {
        Judul(t.tes.judul)
        when {
            dus == null -> {
                Text("Pencet tombol ini, lalu ketik * # 0 6 # kalau belum muncul sendiri.")
                TombolKedua("Lihat IMEI") { context.buka(Intent.ACTION_DIAL, Uri.parse("tel:*%2306%23")) }
                Subjudul("Cocokin angkanya sama tulisan di dus.")
            }
            luar == null -> Subjudul("HP-nya bawaan luar negeri?")
            else -> {
                Subjudul("Cek IMEI-nya di Bea Cukai.")
                TombolKedua("Buka Bea Cukai") { context.bukaTautan("https://www.beacukai.go.id/imei") }
                Text("HP resmi Indonesia memang nggak ketemu di sana, itu wajar.")
            }
        }
    }
}
