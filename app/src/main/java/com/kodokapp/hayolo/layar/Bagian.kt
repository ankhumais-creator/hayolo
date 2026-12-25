package com.kodokapp.hayolo.layar

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kodokapp.hayolo.periksa.Hasil
import com.kodokapp.hayolo.periksa.Nilai
import com.kodokapp.hayolo.t

/** Isi yang bisa digulir, dengan tombol yang nempel di bawah. */
@Composable
fun Kerangka(bawah: (@Composable ColumnScope.() -> Unit)? = null, isi: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Kapur).windowInsetsPadding(WindowInsets.safeDrawing)) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = isi,
        )
        if (bawah != null) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = bawah,
            )
        }
    }
}

/** Pembesaran huruf dibatasi di judul raksasa supaya katanya nggak patah di layar 320dp. */
@Composable
fun Judul(teks: String, ukuran: Float = 52f) {
    val skala = LocalDensity.current.fontScale
    val sp = (ukuran * minOf(skala, 1.2f) / skala).sp
    Text(
        teks,
        Modifier.semantics { heading() },
        color = Merah,
        style = TextStyle(fontFamily = LondrinaTebal, fontSize = sp, lineHeight = sp * 1.05f),
    )
}

@Composable
fun Subjudul(teks: String) = Text(teks, Modifier.semantics { heading() }, style = GayaSubjudul)

@Composable
fun BilahKayu() {
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(10.dp).background(Kayu))
        Box(Modifier.fillMaxWidth().height(3.dp).background(KayuTua))
    }
}

@Composable
fun TombolUtama(teks: String, aktif: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        enabled = aktif,
        shape = Sudut,
        colors = ButtonDefaults.buttonColors(
            containerColor = Kuning, contentColor = Tinta, disabledContainerColor = KapurTua, disabledContentColor = Tinta,
        ),
    ) { Text(teks, style = GayaTombol, textAlign = TextAlign.Center) }
}

@Composable
fun TombolKedua(teks: String, modifier: Modifier = Modifier.fillMaxWidth(), onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = Sudut,
        border = BorderStroke(2.dp, Tinta),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Tinta),
    ) { Text(teks, style = GayaTombol, textAlign = TextAlign.Center) }
}

@Composable
fun TombolTeks(teks: String, modifier: Modifier = Modifier.fillMaxWidth(), onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = Sudut,
        colors = ButtonDefaults.textButtonColors(contentColor = Tinta),
    ) { Text(teks, style = GayaTombol, textAlign = TextAlign.Center, textDecoration = TextDecoration.Underline) }
}

fun namaNilai(nilai: Nilai) = when (nilai) {
    Nilai.BAGUS -> t("Bagus", "Good")
    Nilai.CATATAN -> t("Perlu dicatat", "Worth noting")
    Nilai.BAHAYA -> t("Bahaya", "Dealbreaker")
    Nilai.TIDAK_TERBACA -> t("Nggak kebaca", "Can’t read")
    Nilai.DILEWATI -> t("Belum dites", "Skipped")
}

/** Dipakai layar dan gambar laporan, jadi digambar langsung di Canvas Android. */
fun gambarTanda(kanvas: android.graphics.Canvas, nilai: Nilai, x: Float, y: Float, sisi: Float) {
    val latar = when (nilai) {
        Nilai.BAGUS -> Hijau
        Nilai.CATATAN -> Kuning
        Nilai.BAHAYA -> Merah
        Nilai.TIDAK_TERBACA, Nilai.DILEWATI -> AbuTanda
    }
    val s = sisi / 28f
    val cat = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = latar.toArgb() }
    kanvas.save()
    kanvas.translate(x, y)
    kanvas.scale(s, s)
    kanvas.drawRoundRect(0f, 0f, 28f, 28f, 4f, 4f, cat)
    cat.color = (if (nilai == Nilai.CATATAN) Tinta else Color.White).toArgb()
    cat.style = Paint.Style.STROKE
    cat.strokeWidth = 3.5f
    val garis = Path()
    when (nilai) {
        Nilai.BAGUS -> { garis.moveTo(6f, 15f); garis.lineTo(12f, 20f); garis.lineTo(22f, 8f) }
        Nilai.CATATAN -> { garis.moveTo(14f, 6f); garis.lineTo(14f, 17f); garis.moveTo(14f, 20f); garis.lineTo(14f, 23.5f) }
        Nilai.BAHAYA -> { garis.moveTo(8f, 8f); garis.lineTo(20f, 20f); garis.moveTo(20f, 8f); garis.lineTo(8f, 20f) }
        Nilai.DILEWATI -> { garis.moveTo(7f, 14f); garis.lineTo(21f, 14f) }
        Nilai.TIDAK_TERBACA -> {
            cat.style = Paint.Style.FILL
            cat.textSize = 21f
            cat.textAlign = Paint.Align.CENTER
            cat.typeface = Typeface.DEFAULT_BOLD
            kanvas.drawText("?", 14f, 21.5f, cat)
        }
    }
    kanvas.drawPath(garis, cat)
    kanvas.restore()
}

@Composable
fun Tanda(nilai: Nilai) {
    Canvas(Modifier.size(28.dp).semantics { contentDescription = namaNilai(nilai) }) {
        drawIntoCanvas { gambarTanda(it.nativeCanvas, nilai, 0f, 0f, size.width) }
    }
}

@Composable
fun BarisHasil(hasil: Hasil, muncul: Boolean = false, ulangi: (() -> Unit)? = null) {
    val pekat = remember { Animatable(if (muncul) 0f else 1f) }
    LaunchedEffect(Unit) { pekat.animateTo(1f) }
    Row(
        Modifier.fillMaxWidth().alpha(pekat.value).background(Color.White, Sudut).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Tanda(hasil.cap)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(hasil.tes.judul, style = GayaTebal)
            Text(hasil.isi)
            if (ulangi != null) TombolKedua(t("Ulangi", "Retry"), Modifier, ulangi)
        }
    }
}

@Composable
fun Tanya(judul: String?, isi: String, batal: String, lanjut: String, onBatal: () -> Unit, onLanjut: () -> Unit) {
    AlertDialog(
        onDismissRequest = onBatal,
        title = judul?.let { { Text(it, style = GayaSubjudul) } },
        text = { Text(isi, Modifier.verticalScroll(rememberScrollState()), style = GayaIsi) },
        confirmButton = { TombolTeks(lanjut, Modifier, onLanjut) },
        dismissButton = { TombolTeks(batal, Modifier, onBatal) },
        shape = Sudut,
        containerColor = Color.White,
        titleContentColor = Tinta,
        textContentColor = Tinta,
        tonalElevation = 0.dp,
    )
}

/** Sebagian HP nggak punya halaman pengaturan yang diminta, jadi jatuh ke Pengaturan biasa. */
fun Context.buka(aksi: String, data: Uri? = null, sorot: String? = null) {
    try {
        val niat = Intent(aksi, data)
        // Pengaturan Android menggulir ke baris ini dan menyorotnya. Merek yang nggak kenal mengabaikannya.
        if (sorot != null) {
            niat.putExtra(":settings:fragment_args_key", sorot)
                .putExtra(":settings:show_fragment_args", Bundle().apply { putString(":settings:fragment_args_key", sorot) })
        }
        startActivity(niat)
    } catch (_: ActivityNotFoundException) {
        runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) }
    } catch (_: SecurityException) {
        runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) }
    }
}

fun Context.bukaTautan(alamat: String) {
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(alamat))) }
}
