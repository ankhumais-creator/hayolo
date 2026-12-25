package com.kodokapp.hayolo.layar

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import android.widget.Toast
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.kodokapp.hayolo.Bahasa
import com.kodokapp.hayolo.Keadaan
import com.kodokapp.hayolo.R
import com.kodokapp.hayolo.t
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val LEBAR = 1080
private const val TEPI = 56f

/** Nomor IMEI dan foto sengaja nggak ikut digambar. */
suspend fun bagikanLaporan(context: Context, keadaan: Keadaan) {
    try {
        val berkas = withContext(Dispatchers.Default) {
            val huruf = Huruf(context)
            val tinggi = gambar(Canvas(), keadaan, huruf)
            val bitmap = Bitmap.createBitmap(LEBAR, tinggi, Bitmap.Config.ARGB_8888)
            gambar(Canvas(bitmap).apply { drawColor(Kapur.toArgb()) }, keadaan, huruf)
            val folder = File(context.cacheDir, "laporan").apply { mkdirs() }
            File(folder, "hayolo.png").also { f ->
                f.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                bitmap.recycle()
            }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.berkas", berkas)
        val kirim = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        kirim.clipData = ClipData.newUri(context.contentResolver, t("Hasil Hayolo", "Hayolo results"), uri)
        context.startActivity(Intent.createChooser(kirim, t("Kirim hasilnya", "Send results")))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("Hayolo", "laporan gagal", e)
        Toast.makeText(context, t("Gambarnya gagal dibuat. Screenshot aja layar ini.", "Couldn’t make the image. Take a screenshot instead."), Toast.LENGTH_LONG).show()
    }
}

private class Huruf(private val ctx: Context) {
    private fun ambil(id: Int) = ResourcesCompat.getFont(ctx, id) ?: Typeface.DEFAULT
    val judul = ambil(R.font.londrina_tebal)
    val sub = ambil(R.font.londrina)
    val isi = ambil(R.font.barlow)
    val tebal = ambil(R.font.barlow_tebal)
}

/** Mengembalikan tinggi yang terpakai, jadi bisa dipanggil sekali buat mengukur. */
private fun gambar(kanvas: Canvas, keadaan: Keadaan, huruf: Huruf): Int {
    var y = TEPI
    fun tulis(teks: String, muka: Typeface, ukuran: Float, warna: Int = Tinta.toArgb(), x: Float = TEPI, jarak: Float = 14f) {
        val cat = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = muka
            textSize = ukuran
            color = warna
        }
        val tata = StaticLayout.Builder.obtain(teks, 0, teks.length, cat, (LEBAR - TEPI - x).toInt()).build()
        kanvas.save()
        kanvas.translate(x, y)
        tata.draw(kanvas)
        kanvas.restore()
        y += tata.height + jarak
    }

    tulis("Hayolo", huruf.judul, 110f, Merah.toArgb())
    keadaan.identitas?.let {
        tulis(it.nama, huruf.sub, 64f)
        tulis("${it.android} · ${it.chipset} · GPU ${it.namaGpu}", huruf.isi, 34f)
        val memori = com.kodokapp.hayolo.periksa.namaMemori(it.memori)
        tulis(t("RAM ${it.ram} GB, memori $memori", "${it.ram} GB RAM, $memori storage"), huruf.isi, 34f)
    }
    val tanggal = DateTimeFormatter.ofPattern(t("d MMMM yyyy", "MMMM d, yyyy"), Bahasa.lokal)
    tulis(LocalDate.now().format(tanggal), huruf.isi, 34f)

    val putusan = keadaan.putusan
    val (latar, tulisan) = warnaVonis(putusan.vonis)
    y += 20f
    val atas = y
    val tinggiPita = 250f
    kanvas.drawRect(0f, atas, LEBAR.toFloat(), atas + tinggiPita, Paint().apply { color = latar.toArgb() })
    y += 20f
    tulis(putusan.vonis.judul, huruf.judul, 110f, tulisan.toArgb(), jarak = 0f)
    tulis(kalimatVonis(putusan), huruf.tebal, 34f, tulisan.toArgb())
    y = maxOf(y, atas + tinggiPita) + 36f

    fun bagian(judul: String) {
        y += 16f
        tulis(judul, huruf.sub, 56f)
    }
    if (putusan.alasan.isNotEmpty()) {
        bagian(t("Alasannya", "Why"))
        putusan.alasan.forEach { tulis("- ${it.tes.judul}: ${it.isi}", huruf.isi, 34f) }
    }
    if (putusan.sebelumBayar.isNotEmpty()) {
        bagian(t("Sebelum bayar", "Before you pay"))
        putusan.sebelumBayar.forEach { tulis("- $it", huruf.isi, 34f) }
    }
    if (putusan.belum.isNotEmpty()) {
        bagian(t("Belum dicek", "Not checked yet"))
        tulis(putusan.belum.joinToString(", ") { it.judul }, huruf.isi, 34f)
    }
    if (keadaan.hasil.isNotEmpty()) bagian(t("Semua hasil", "All results"))
    for (hasil in keadaan.hasil.values.sortedWith(compareBy({ it.tes.kelompok }, { it.tes }))) {
        gambarTanda(kanvas, hasil.cap, TEPI, y, 48f)
        tulis(hasil.tes.judul, huruf.tebal, 34f, x = TEPI + 68f, jarak = 2f)
        tulis(hasil.isi, huruf.isi, 32f, x = TEPI + 68f, jarak = 22f)
    }
    y += 24f
    tulis(t("Dicek pakai Hayolo, kodokapp.com", "Checked with Hayolo, kodokapp.com/en"), huruf.tebal, 32f)
    return (y + TEPI).toInt()
}
