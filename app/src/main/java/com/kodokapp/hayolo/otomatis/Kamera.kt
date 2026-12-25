package com.kodokapp.hayolo.otomatis

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.YuvImage
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.media.Image
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import com.kodokapp.hayolo.periksa.Hasil
import com.kodokapp.hayolo.periksa.Nilai
import com.kodokapp.hayolo.periksa.Tes
import com.kodokapp.hayolo.t
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import kotlin.math.abs

data class Foto(val nama: String, val gambar: Bitmap)

data class HasilKamera(val kamera: Hasil, val senter: Hasil, val foto: List<Foto>)

/** Membuka tiap kamera yang disediakan pabrik untuk aplikasi, lalu mengambil satu foto. */
class Kamera(context: Context) {
    private val manajer = context.getSystemService(CameraManager::class.java)

    suspend fun periksa(kabar: (String) -> Unit): HasilKamera {
        val foto = mutableListOf<Foto>()
        val gagal = mutableListOf<String>()
        val gelap = mutableListOf<String>()
        var senter = Hasil(Tes.SENTER, Nilai.TIDAK_TERBACA, t("HP ini bilang nggak punya senter.", "This phone says it has no flashlight."))
        val utas = HandlerThread("hayolo-kamera").apply { start() }
        try {
            val urut = mutableMapOf<Boolean, Int>()
            var senterDites = false
            for (id in manajer.cameraIdList) {
                val sifat = manajer.getCameraCharacteristics(id)
                val depan = sifat[CameraCharacteristics.LENS_FACING] == CameraMetadata.LENS_FACING_FRONT
                val ke = urut.merge(depan, 1, Int::plus)!!
                val dasar = if (depan) t("Kamera depan", "Front camera") else t("Kamera belakang", "Back camera")
                val nama = if (ke == 1) dasar else "$dasar $ke"
                val pakaiSenter = !senterDites && !depan && sifat[CameraCharacteristics.FLASH_INFO_AVAILABLE] == true
                kabar(t("Jepret ${nama.lowercase()}", "Snapping with the ${nama.lowercase()}"))
                val potret = runCatching { withTimeout(9000) { potret(id, sifat, Handler(utas.looper), pakaiSenter) } }
                    .onFailure { Log.w("Hayolo", "kamera $id: $it") }.getOrNull()
                if (potret == null) {
                    gagal += nama.lowercase()
                    continue
                }
                foto += Foto(nama, potret.gambar)
                if (potret.sebaran < 2.0) gelap += nama.lowercase()
                if (pakaiSenter) {
                    senterDites = true
                    senter = if (potret.terangSenter!! > potret.terang * 1.08 + 1.5) {
                        Hasil(Tes.SENTER, Nilai.BAGUS, t("Senternya nyala.", "The flashlight works."))
                    } else {
                        Hasil(Tes.SENTER, Nilai.TIDAK_TERBACA, t("Cahayanya nggak kelihatan di kamera. Coba nyalakan sendiri.", "The camera didn’t see the light. Try turning it on yourself."))
                    }
                }
            }
        } finally {
            utas.quitSafely()
        }
        val kamera = when {
            foto.isEmpty() && gagal.isEmpty() ->
                Hasil(Tes.KAMERA, Nilai.CATATAN, t("Nggak ada kamera yang kebaca.", "No camera found."))
            gagal.isNotEmpty() -> gagal.joinToString(", ").let {
                Hasil(Tes.KAMERA, Nilai.CATATAN, t("Nggak bisa dibuka: $it.", "Couldn’t open: $it."))
            }
            gelap.isNotEmpty() -> gelap.joinToString(", ").let {
                Hasil(
                    Tes.KAMERA, Nilai.TIDAK_TERBACA,
                    t("Fotonya gelap total: $it. Kalau tadi ketutup, ulangi.", "Pitch-black photo: $it. If it was covered, try again."),
                )
            }
            else -> Hasil(
                Tes.KAMERA, Nilai.BAGUS,
                t("${foto.size} kamera bisa motret.", if (foto.size == 1) "1 camera takes photos." else "${foto.size} cameras take photos."),
            )
        }
        return HasilKamera(kamera, senter, foto)
    }

    private class Potret(val gambar: Bitmap, val terang: Double, val sebaran: Double, val terangSenter: Double?)

    @SuppressLint("MissingPermission") // Dipanggil hanya setelah izin kamera diberikan.
    private suspend fun potret(id: String, sifat: CameraCharacteristics, handler: Handler, senter: Boolean): Potret {
        val ukuran = sifat[CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP]!!.getOutputSizes(ImageFormat.YUV_420_888)
            .minBy { abs(it.width - 960) + abs(it.height - 720) }
        val pembaca = ImageReader.newInstance(ukuran.width, ukuran.height, ImageFormat.YUV_420_888, 3)
        var alat: CameraDevice? = null
        val terbuka = CompletableDeferred<CameraDevice>()
        try {
            manajer.openCamera(id, object : CameraDevice.StateCallback() {
                override fun onOpened(c: CameraDevice) { alat = c; terbuka.complete(c) }
                override fun onDisconnected(c: CameraDevice) { c.close(); terbuka.completeExceptionally(IllegalStateException("putus")) }
                override fun onError(c: CameraDevice, e: Int) { c.close(); terbuka.completeExceptionally(IllegalStateException("galat $e")) }
            }, handler)
            val kamera = terbuka.await()
            val siap = CompletableDeferred<CameraCaptureSession>()
            @Suppress("DEPRECATION")
            kamera.createCaptureSession(listOf(pembaca.surface), object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(s: CameraCaptureSession) { siap.complete(s) }
                override fun onConfigureFailed(s: CameraCaptureSession) { siap.completeExceptionally(IllegalStateException("sesi gagal")) }
            }, handler)
            val sesi = siap.await()
            val minta = kamera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                addTarget(pembaca.surface)
                set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_AUTO)
            }
            sesi.setRepeatingRequest(minta.build(), null, handler)
            val pertama = bingkaiSetelah(pembaca, 1300)
            val terangSenter = if (senter) {
                // Pencahayaan dikunci supaya tambahan cahaya dari senter kelihatan.
                minta.set(CaptureRequest.CONTROL_AE_LOCK, true)
                sesi.setRepeatingRequest(minta.build(), null, handler)
                delay(250)
                minta.set(CaptureRequest.FLASH_MODE, CameraMetadata.FLASH_MODE_TORCH)
                sesi.setRepeatingRequest(minta.build(), null, handler)
                bingkaiSetelah(pembaca, 700).let { terang(it.nv21, it.lebar * it.tinggi).first }
            } else null
            sesi.stopRepeating()
            val (rata, sebaran) = terang(pertama.nv21, pertama.lebar * pertama.tinggi)
            val putar = sifat[CameraCharacteristics.SENSOR_ORIENTATION] ?: 0
            return Potret(jadiBitmap(pertama, putar), rata, sebaran, terangSenter)
        } finally {
            alat?.close()
            pembaca.close()
        }
    }

    private class Bingkai(val nv21: ByteArray, val lebar: Int, val tinggi: Int)

    /** Membuang bingkai awal (kamera masih menyesuaikan cahaya), lalu mengambil yang terbaru. */
    private suspend fun bingkaiSetelah(pembaca: ImageReader, ms: Long): Bingkai {
        val mulai = System.currentTimeMillis()
        var akhir: Bingkai? = null
        while (true) {
            val lewat = System.currentTimeMillis() - mulai >= ms
            pembaca.acquireLatestImage()?.use { if (lewat) akhir = salin(it) }
            akhir?.let { return it }
            delay(30)
        }
    }

    private fun salin(g: Image): Bingkai {
        val w = g.width
        val h = g.height
        val hasil = ByteArray(w * h * 3 / 2)
        val y = g.planes[0]
        for (b in 0 until h) {
            y.buffer.position(b * y.rowStride)
            y.buffer.get(hasil, b * w, w)
        }
        val u = g.planes[1]
        val v = g.planes[2]
        var i = w * h
        for (b in 0 until h / 2) for (k in 0 until w / 2) {
            hasil[i++] = v.buffer.get(b * v.rowStride + k * v.pixelStride)
            hasil[i++] = u.buffer.get(b * u.rowStride + k * u.pixelStride)
        }
        return Bingkai(hasil, w, h)
    }

    private fun terang(nv21: ByteArray, jumlah: Int): Pair<Double, Double> {
        var n = 0
        var total = 0.0
        var kuadrat = 0.0
        for (i in 0 until jumlah step 17) {
            val v = (nv21[i].toInt() and 0xff).toDouble()
            n++
            total += v
            kuadrat += v * v
        }
        val rata = total / n
        return rata to kotlin.math.sqrt((kuadrat / n - rata * rata).coerceAtLeast(0.0))
    }

    private fun jadiBitmap(b: Bingkai, putar: Int): Bitmap {
        val keluar = ByteArrayOutputStream()
        YuvImage(b.nv21, ImageFormat.NV21, b.lebar, b.tinggi, null).compressToJpeg(Rect(0, 0, b.lebar, b.tinggi), 85, keluar)
        val mentah = BitmapFactory.decodeByteArray(keluar.toByteArray(), 0, keluar.size())
        return Bitmap.createBitmap(mentah, 0, 0, mentah.width, mentah.height, Matrix().apply { postRotate(putar.toFloat()) }, true)
    }
}
