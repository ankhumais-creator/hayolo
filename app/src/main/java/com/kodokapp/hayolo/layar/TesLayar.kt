package com.kodokapp.hayolo.layar

import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.kodokapp.hayolo.periksa.Nilai
import com.kodokapp.hayolo.t
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Bilah sistem disembunyikan selama ini tampil; [terang] memaksa kecerahan penuh. */
@Composable
private fun LayarPenuh(terang: Boolean) {
    val jendela = LocalActivity.current?.window ?: return
    val view = LocalView.current
    DisposableEffect(Unit) {
        val pengatur = WindowCompat.getInsetsController(jendela, view)
        val perilakuAwal = pengatur.systemBarsBehavior
        pengatur.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        pengatur.hide(WindowInsetsCompat.Type.systemBars())
        fun kecerahan(nilai: Float) {
            jendela.attributes = jendela.attributes.apply { screenBrightness = nilai }
        }
        if (terang) kecerahan(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL)
        onDispose {
            pengatur.show(WindowInsetsCompat.Type.systemBars())
            pengatur.systemBarsBehavior = perilakuAwal
            if (terang) kecerahan(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
        }
    }
}

private fun warnaTes() = listOf(
    t("merah", "red") to Color.Red, t("hijau", "green") to Color.Green, t("biru", "blue") to Color.Blue,
    t("putih", "white") to Color.White, t("hitam", "black") to Color.Black,
)

@Composable
fun TesWarna(t: Tesnya) {
    // -1 = petunjuk, 0..4 = warna, 5 = pertanyaan.
    var ke by rememberSaveable { mutableIntStateOf(-1) }
    val daftar = warnaTes()
    if (ke in daftar.indices) {
        LayarPenuh(terang = true)
        val (nama, warna) = daftar[ke]
        Box(
            Modifier.fillMaxSize().background(warna)
                .semantics { contentDescription = t("Layar $nama, pencet buat ganti warna", "Solid $nama screen, tap to change color") }
                .clickable(remember { MutableInteractionSource() }, indication = null) { ke++ },
        )
        return
    }
    Kerangka(bawah = {
        if (ke < 0) {
            TombolUtama(t("Mulai", "Start")) { ke = 0 }
        } else {
            TombolKedua(t("Ada cacatnya", "Found a flaw")) { t.selesai(Nilai.CATATAN, t("Ada cacat di layarnya.", "The screen has a flaw.")) }
            TombolUtama(t("Mulus", "Flawless")) { t.selesai(Nilai.BAGUS, t("Warnanya mulus.", "Colors look clean.")) }
            TombolTeks(t("Ulangi warnanya", "Show colors again")) { ke = 0 }
        }
        TombolTeks(t("Lewati", "Skip")) { t.lewati() }
    }) {
        Judul(t.tes.judul)
        Text(
            if (ke < 0) t("Bersihin layarnya, terangin paling terang. Pencet layar buat ganti warna.", "Wipe the screen and turn the brightness all the way up. Tap it to change color.")
            else t("Ada titik mati, garis, bercak, atau bekas bayangan?", "Any dead pixels, lines, blotches, or burn-in?"),
        )
    }
}

@Composable
fun TesSentuh(t: Tesnya) {
    // 0 = petunjuk, 1 = usap kotak, 2 = dua jari.
    var tahap by rememberSaveable { mutableIntStateOf(0) }
    if (tahap == 0) {
        Kerangka(bawah = {
            TombolUtama(t("Mulai", "Start")) { tahap = 1 }
            TombolTeks(t("Lewati", "Skip")) { t.lewati() }
        }) {
            Judul(t.tes.judul)
            Text(t("Usap semua kotaknya.", "Swipe over every square."))
        }
        return
    }
    LayarPenuh(terang = false)
    Kotak(t, tahap) { tahap = 2 }
}

private class Kisi(val kolom: Int = 0, val baris: Int = 0) {
    val jumlah get() = kolom * baris
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun Kotak(t: Tesnya, tahap: Int, duaJari: () -> Unit) {
    var kisi by remember { mutableStateOf(Kisi()) }
    var kena by remember { mutableStateOf(emptySet<Int>()) }
    var tombol by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(8000)
        tombol = true
    }
    // Penangan sentuhan dipasang di induk, jadi kotak di bawah tombol tetap kena.
    Box(
        Modifier.fillMaxSize().background(Color.White).systemGestureExclusion().pointerInput(tahap) {
            val sisi = 40.dp.toPx()
            awaitPointerEventScope {
                while (true) {
                    val peristiwa = awaitPointerEvent(PointerEventPass.Initial)
                    if (tahap == 2) {
                        if (peristiwa.changes.count { it.pressed } >= 2) t.selesai(Nilai.BAGUS, t("Semua bagian layar bisa disentuh.", "Every part of the screen responds to touch."))
                        continue
                    }
                    val k = Kisi((size.width / sisi).roundToInt().coerceAtLeast(1), (size.height / sisi).roundToInt().coerceAtLeast(1))
                    kisi = k
                    val lebar = size.width.toFloat() / k.kolom
                    val tinggi = size.height.toFloat() / k.baris
                    val baru = HashSet<Int>()
                    fun tandai(p: Offset) {
                        val x = (p.x / lebar).toInt().coerceIn(0, k.kolom - 1)
                        val y = (p.y / tinggi).toInt().coerceIn(0, k.baris - 1)
                        baru += y * k.kolom + x
                    }
                    for (c in peristiwa.changes) {
                        if (!c.pressed && !c.previousPressed) continue
                        var awal = if (c.previousPressed) c.previousPosition else c.position
                        // Usapan cepat: sambungkan semua titik antara supaya jalurnya nggak bolong.
                        for (titik in c.historical.map { it.position } + c.position) {
                            val langkah = ceil(hypot(titik.x - awal.x, titik.y - awal.y) / (minOf(lebar, tinggi) / 4)).toInt()
                                .coerceAtLeast(1)
                            for (i in 0..langkah) tandai(awal + (titik - awal) * (i / langkah.toFloat()))
                            awal = titik
                        }
                    }
                    if (!kena.containsAll(baru)) kena = kena + baru
                    if (kena.size >= k.jumlah) duaJari()
                }
            }
        },
    ) {
        if (tahap == 1) {
            Canvas(Modifier.fillMaxSize()) {
                val sisi = 40.dp.toPx()
                val kolom = (size.width / sisi).roundToInt().coerceAtLeast(1)
                val baris = (size.height / sisi).roundToInt().coerceAtLeast(1)
                val kotak = Size(size.width / kolom, size.height / baris)
                for (y in 0 until baris) for (x in 0 until kolom) {
                    val pojok = Offset(x * kotak.width, y * kotak.height)
                    drawRect(if (y * kolom + x in kena) Hijau else Color.White, pojok, kotak)
                    drawRect(AbuTanda, pojok, kotak, style = Stroke(1.dp.toPx()))
                }
            }
        }
        // Tombolnya ditaruh di bagian layar yang terbukti bisa disentuh, supaya titik mati nggak menutup jalan keluar.
        fun hidup(baris: Int) = baris * kisi.kolom + kisi.kolom / 2 in kena
        val posisi = when {
            !tombol || hidup(kisi.baris / 2) -> Alignment.Center
            hidup(kisi.baris / 6) -> Alignment.TopCenter
            hidup(kisi.baris * 5 / 6) -> Alignment.BottomCenter
            else -> Alignment.Center
        }
        Column(
            Modifier.align(posisi).widthIn(max = 280.dp).padding(horizontal = 16.dp, vertical = 64.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                if (tahap == 1) t("Usap semua kotaknya.", "Swipe over every square.") else t("Sekarang tempel dua jari.", "Now touch with two fingers."),
                Modifier.background(Color.White, Sudut).padding(8.dp),
                style = GayaSubjudul,
                textAlign = TextAlign.Center,
            )
            if (tahap == 2 || tombol) {
                TombolKedua(t("Ada yang nggak bisa", "Something won’t respond"), Modifier.background(Color.White, Sudut)) {
                    if (tahap == 2) {
                        t.selesai(Nilai.CATATAN, t("Nggak bisa disentuh dua jari sekaligus.", "It can’t read two fingers at once."))
                    } else {
                        val n = (kisi.jumlah - kena.size).coerceAtLeast(1)
                        val en = if (n == 1) "1 square didn’t respond to touch." else "$n squares didn’t respond to touch."
                        t.selesai(Nilai.CATATAN, t("Ada $n kotak yang nggak mau disentuh.", en))
                    }
                }
            }
        }
    }
}
