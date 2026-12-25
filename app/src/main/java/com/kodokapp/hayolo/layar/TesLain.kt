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
import com.kodokapp.hayolo.Bahasa
import com.kodokapp.hayolo.Keadaan
import com.kodokapp.hayolo.periksa.Nilai
import com.kodokapp.hayolo.periksa.Tes
import com.kodokapp.hayolo.t

@Composable
fun TesKamera(t: Tesnya, keadaan: Keadaan) {
    val lama = keadaan.hasil[Tes.KAMERA]
    // Kamera yang nggak bisa dibuka nggak boleh ketutup jawaban "Jernih".
    val gagalBuka = lama?.takeIf { it.nilai == Nilai.CATATAN && it.isi.startsWith(t("Nggak bisa dibuka", "Couldn’t open")) }
    Kerangka(bawah = {
        TombolKedua(t("Ada yang jelek", "Some look bad")) {
            val jelek = t("Ada kamera yang fotonya jelek.", "A camera takes bad photos.")
            val awalan = gagalBuka?.isi?.removeSuffix(" $jelek")?.plus(" ").orEmpty()
            t.selesai(Nilai.CATATAN, awalan + jelek)
        }
        TombolUtama(t("Jernih", "Clear")) {
            if (gagalBuka != null) t.selesai(null)
            else {
                val n = keadaan.foto.size
                t.selesai(Nilai.BAGUS, t("$n kamera, fotonya jernih.", if (n == 1) "1 camera, clear photos." else "$n cameras, clear photos."))
            }
        }
        TombolTeks(t("Lewati", "Skip")) { if (lama?.nilai == Nilai.CATATAN) t.selesai(null) else t.lewati() }
    }) {
        Judul(t.tes.judul)
        Text(t("Semua fotonya jernih? Cari bercak, buram, atau garis.", "Are all the photos clear? Look for spots, blur, or lines."))
        gagalBuka?.let { Text(it.isi, style = GayaTebal) }
        for (foto in keadaan.foto) {
            Subjudul(foto.nama)
            val gambar = remember(foto) { foto.gambar.asImageBitmap() }
            Image(gambar, foto.nama, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
        }
    }
}

/** Pertanyaan dan catatannya kalau dijawab iya. */
private fun tanyaBodi() = listOf(
    t("Layar atau bodi belakangnya renggang?", "Screen or back panel lifting?") to t("renggang", "lifting panel"),
    t("Bekas dibongkar? Lihat baut sama lemnya.", "Been opened up? Check the screws and glue.") to t("bekas dibongkar", "opened before"),
    t("Stiker di slot SIM berubah merah? Itu tanda pernah kena air.", "SIM slot sticker turned red? That means water got in.") to
        t("pernah kena air", "water damage"),
    t("Bodinya bengkok atau penyok parah?", "Body bent or badly dented?") to t("bengkok atau penyok", "bent or dented"),
)

@Composable
fun TesFisik(t: Tesnya) {
    // Satu huruf per pertanyaan: '-' belum, 'y' iya, 'n' nggak.
    var jawab by rememberSaveable { mutableStateOf("----") }
    Kerangka(bawah = {
        TombolUtama(t("Simpan", "Save"), aktif = '-' !in jawab) {
            val ada = tanyaBodi().filterIndexed { i, _ -> jawab[i] == 'y' }.map { it.second }
            if (ada.isEmpty()) {
                t.selesai(Nilai.BAGUS, t("Bodinya oke.", "The body looks fine."))
            } else {
                val kembung = if (jawab[0] == 'y') t(" Kalau renggang, bisa jadi baterainya kembung.", " A lifting panel can mean a swollen battery.") else ""
                val daftar = ada.joinToString(", ")
                t.selesai(Nilai.CATATAN, t("Catatan bodi: $daftar.$kembung", "Body notes: $daftar.$kembung"))
            }
        }
        TombolTeks(t("Lewati", "Skip")) { t.lewati() }
    }) {
        Judul(t.tes.judul)
        tanyaBodi().forEachIndexed { i, (tanya, _) ->
            Text(tanya, style = GayaTebal)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((huruf, nama) in listOf('n' to t("Nggak", "No"), 'y' to t("Iya", "Yes"))) {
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
            dus != true ->
                t.selesai(Nilai.CATATAN, t("Nggak ada dusnya, jadi IMEI-nya nggak bisa dicocokin.", "No box, so the IMEI can’t be matched."))
            else -> {
                val terdaftar = if (cek == "terdaftar") " Terdaftar di Bea Cukai." else ""
                val blokir = if (cek == "bebas") " Not blocked." else ""
                t.selesai(Nilai.BAGUS, t("IMEI-nya cocok sama dus.$terdaftar", "IMEI matches the box.$blokir"))
            }
        }
    }

    Kerangka(bawah = {
        when {
            dus == null -> {
                TombolKedua(t("Nggak ada dusnya", "No box")) { dus = false }
                TombolKedua(t("Beda", "Different")) {
                    t.selesai(
                        Nilai.BAHAYA,
                        t(
                            "IMEI di HP beda sama di dus. Mesinnya bisa jadi pernah ditukar, atau itu dus HP lain.",
                            "The phone’s IMEI doesn’t match the box. The board may have been swapped, or it’s another phone’s box.",
                        ),
                    )
                }
                TombolUtama(t("Sama", "Same")) { dus = true }
            }
            Bahasa.inggris -> {
                TombolKedua("Not checked yet") { t.selesai(Nilai.DILEWATI, "Block status not checked yet.") }
                TombolKedua("It’s blocked") {
                    t.selesai(Nilai.BAHAYA, "This IMEI is blocked. It may be reported lost, stolen, or unpaid.")
                }
                TombolUtama("Not blocked") { simpulkan("bebas") }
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
        TombolTeks(t("Lewati", "Skip")) { t.lewati() }
    }) {
        Judul(t.tes.judul)
        when {
            dus == null -> {
                Text(t("Pencet tombol ini, lalu ketik * # 0 6 # kalau belum muncul sendiri.", "Tap the button. If the IMEI doesn’t show up, type *#06#."))
                TombolKedua(t("Lihat IMEI", "Show IMEI")) { context.buka(Intent.ACTION_DIAL, Uri.parse("tel:*%2306%23")) }
                Subjudul(t("Cocokin angkanya sama tulisan di dus.", "Match the number with the box."))
            }
            Bahasa.inggris -> {
                Subjudul("Is this IMEI blocked?")
                Text("Check it on a carrier’s website or an IMEI checker in your country.")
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
