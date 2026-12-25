package com.kodokapp.hayolo.layar

import android.content.Context
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.kodokapp.hayolo.Bahasa
import com.kodokapp.hayolo.BuildConfig
import com.kodokapp.hayolo.Keadaan
import com.kodokapp.hayolo.Langkah
import com.kodokapp.hayolo.Pemeriksaan
import com.kodokapp.hayolo.periksa.Kelompok
import com.kodokapp.hayolo.periksa.Putusan
import com.kodokapp.hayolo.periksa.Tes
import com.kodokapp.hayolo.periksa.Vonis
import com.kodokapp.hayolo.t
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun warnaVonis(vonis: Vonis): Pair<Color, Color> = when (vonis) {
    Vonis.JANGAN_BELI -> Merah to Color.White
    Vonis.TAWAR -> Kuning to Tinta
    Vonis.BELUM_LENGKAP -> Kilat to Color.White
    Vonis.AMAN -> Hijau to Color.White
}

fun kalimatVonis(putusan: Putusan) = when (putusan.vonis) {
    Vonis.JANGAN_BELI -> t("Mending cari yang lain.", "Find another phone.")
    Vonis.TAWAR -> t("Boleh dibeli, asal harganya turun.", "Worth buying if the price comes down.")
    Vonis.BELUM_LENGKAP ->
        if (putusan.alasan.isEmpty()) t("Belum ketemu masalah, tapi masih ada yang belum dicek.", "No problems yet, but some things haven’t been checked.")
        else t("Sudah ketemu yang bisa ditawar, tapi masih ada yang belum dicek. Jangan bayar dulu.", "Found things to haggle over, but some haven’t been checked. Don’t pay yet.")
    Vonis.AMAN -> t("Semua tes pentingnya lolos.", "Passed all the key tests.")
}

private val DIPANDU = setOf(Tes.IMEI, Tes.CAS, Tes.LAYAR, Tes.SENTUH, Tes.TOMBOL, Tes.FISIK, Tes.TELINGA, Tes.DEKAT, Tes.SIDIK)
private val DARI_RIWAYAT = setOf(Tes.AKSES, Tes.RESTART, Tes.AKUN, Tes.KREDIT)

@Composable
fun LayarHasil(vm: Pemeriksaan, keadaan: Keadaan, alur: Alur, ulangi: (Tes) -> Unit) {
    val context = LocalContext.current
    val putusan = keadaan.putusan
    val (latar, tulisan) = warnaVonis(putusan.vonis)
    val scope = rememberCoroutineScope()
    var mengirim by remember { mutableStateOf(false) }
    val sibuk = keadaan.sedang != null || keadaan.maju < 1f

    // Ikon bilah status ikut warna vonis supaya tetap kebaca.
    val jendela = LocalActivity.current?.window
    val view = LocalView.current
    DisposableEffect(tulisan) {
        val pengatur = jendela?.let { WindowCompat.getInsetsController(it, view) }
        pengatur?.isAppearanceLightStatusBars = tulisan == Tinta
        onDispose { pengatur?.isAppearanceLightStatusBars = true }
    }

    Column(Modifier.fillMaxSize().background(Kapur)) {
        Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(latar))
        BoxWithConstraints(
            Modifier.weight(1f).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        ) {
            val tinggiVonis = maxHeight * 0.6f
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Column(
                    Modifier.fillMaxWidth().heightIn(min = tinggiVonis).background(latar).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val kata = putusan.vonis.judul.split(" ")
                    BasicText(
                        kata.joinToString("\n"),
                        Modifier.fillMaxWidth().semantics { heading() },
                        style = TextStyle(
                            fontFamily = LondrinaTebal, color = tulisan, textAlign = TextAlign.Center, lineHeight = 1.05.em,
                        ),
                        softWrap = false,
                        maxLines = kata.size,
                        autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = 72.sp),
                    )
                    Text(kalimatVonis(putusan), color = tulisan, style = GayaTebal, textAlign = TextAlign.Center)
                }
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (sibuk) Text(keadaan.sedang ?: t("Lagi ngetes ulang...", "Testing again..."), style = GayaTebal)
                    if (putusan.alasan.isNotEmpty()) {
                        Subjudul(t("Alasannya", "Why"))
                        putusan.alasan.forEach { BarisHasil(it) }
                    }
                    if (putusan.sebelumBayar.isNotEmpty()) {
                        Subjudul(t("Sebelum bayar", "Before you pay"))
                        putusan.sebelumBayar.forEach { Text("- $it") }
                    }
                    if (putusan.belum.isNotEmpty()) {
                        Subjudul(t("Belum dicek", "Not checked yet"))
                        for (tes in putusan.belum) {
                            Text(
                                tes.judul,
                                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(enabled = !sibuk) {
                                    when {
                                        tes in DARI_RIWAYAT -> vm.ke(Langkah.RIWAYAT)
                                        tes in DIPANDU || (tes == Tes.KAMERA && keadaan.foto.isNotEmpty()) -> {
                                            alur.tesAktif = tes
                                            vm.ke(Langkah.DIPANDU)
                                        }
                                        else -> ulangi(tes)
                                    }
                                }.padding(vertical = 12.dp),
                                style = GayaTombol,
                                textDecoration = TextDecoration.Underline,
                            )
                        }
                    }
                    BilahKayu()
                    for (kelompok in Kelompok.entries) {
                        val isi = keadaan.hasil.values.filter { it.tes.kelompok == kelompok }.sortedBy { it.tes.ordinal }
                        if (isi.isEmpty()) continue
                        Subjudul(kelompok.judul)
                        isi.forEach { BarisHasil(it) }
                    }
                    Text(t("Hayolo nggak bisa mastiin layar atau baterai KW. Kalau ragu, bawa ke tukang servis.", "Hayolo can’t tell if the screen or battery is a knockoff. Not sure? Ask a repair shop."))
                    TombolKedua(t("Beresin HP ini", "Clean up this phone")) { vm.ke(Langkah.BERES) }
                    TombolTeks(t("Kirim saran", "Send feedback")) {
                        context.bukaTautan("https://kodokapp.com${t("/saran", "/en/feedback")}?app=hayolo&v=${BuildConfig.VERSION_NAME}")
                    }
                }
            }
        }
        Column(
            Modifier.fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            TombolUtama(if (mengirim) t("Lagi nyiapin...", "Preparing...") else t("Kirim hasilnya", "Send results"), aktif = !mengirim) {
                mengirim = true
                scope.launch {
                    try {
                        bagikanLaporan(context, keadaan)
                    } finally {
                        mengirim = false
                    }
                }
            }
        }
    }

    // Donasinya lewat QRIS, cuma berlaku di Indonesia.
    if (!Bahasa.inggris) Donasi(alur)
}

@Composable
private fun Donasi(alur: Alur) {
    val context = LocalContext.current
    val simpan = remember { context.getSharedPreferences("donasi", Context.MODE_PRIVATE) }
    var tampil by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!alur.donasiDitanya && !simpan.getBoolean("sudah", false)) {
            delay(1500)
            alur.donasiDitanya = true
            tampil = true
        }
    }
    if (!tampil) return
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { tampil = false },
        title = { Text("Aplikasi ini gratis", style = GayaSubjudul) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Kalau kepake, boleh dukung pakai donasi. Jumlahnya bebas.", style = GayaIsi)
                TombolKedua("Donasi lewat QRIS") {
                    tampil = false
                    context.bukaTautan("https://kodokapp.com/dukung")
                }
                TombolTeks("Nanti aja") { tampil = false }
                TombolTeks("Aku sudah donasi") {
                    simpan.edit().putBoolean("sudah", true).apply()
                    tampil = false
                }
            }
        },
        confirmButton = {},
        shape = Sudut,
        containerColor = Color.White,
        titleContentColor = Tinta,
        textContentColor = Tinta,
        tonalElevation = 0.dp,
    )
}
