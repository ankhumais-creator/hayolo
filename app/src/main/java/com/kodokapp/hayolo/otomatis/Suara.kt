package com.kodokapp.hayolo.otomatis

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import com.kodokapp.hayolo.periksa.Hasil
import com.kodokapp.hayolo.periksa.Nilai
import com.kodokapp.hayolo.periksa.Tes
import com.kodokapp.hayolo.periksa.nilaiSuara
import com.kodokapp.hayolo.periksa.porsiNadaStabil
import com.kodokapp.hayolo.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

/** Speaker membunyikan dua nada, mik HP yang sama mendengarkan. */
class Suara(context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val nada = listOf(1000.0, 2600.0)

    @SuppressLint("MissingPermission") // Dipanggil hanya setelah izin mik diberikan.
    suspend fun periksa(): Hasil = withContext(Dispatchers.IO) {
        val volumeAwal = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val perekam = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION, LAJU, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
            maxOf(AudioRecord.getMinBufferSize(LAJU, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT), LAJU),
        )
        try {
            if (perekam.state != AudioRecord.STATE_INITIALIZED) {
                return@withContext Hasil(Tes.SUARA, Nilai.TIDAK_TERBACA, t("Mikrofonnya lagi dipakai aplikasi lain.", "Another app is using the mic."))
            }
            audio.getDevices(AudioManager.GET_DEVICES_INPUTS).firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_MIC }
                ?.let(perekam::setPreferredDevice)
            runCatching {
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) * 8 / 10, 0)
            }
            perekam.startRecording()
            rekam(perekam, LAJU / 4) // Buang bagian awal: mik baru bangun.
            val sunyi = rekam(perekam, LAJU / 2)
            val bunyi = nada.map { f ->
                bunyikan(f) {
                    rekam(perekam, LAJU * 2 / 5) // Tunggu suaranya keluar dari speaker.
                    rekam(perekam, LAJU / 2)
                }
            }
            nilaiSuara(
                sunyi = nada.map { porsiNadaStabil(sunyi, LAJU, it) },
                bunyi = nada.zip(bunyi) { f, r -> porsiNadaStabil(r, LAJU, f) },
                adaSuara = (listOf(sunyi) + bunyi).any { r -> r.any { it > 8 || it < -8 } },
            )
        } finally {
            runCatching { perekam.stop() }
            perekam.release()
            runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, volumeAwal, 0) }
        }
    }

    private fun rekam(perekam: AudioRecord, jumlah: Int): ShortArray {
        val hasil = ShortArray(jumlah)
        var isi = 0
        while (isi < jumlah) {
            val n = perekam.read(hasil, isi, jumlah - isi)
            if (n <= 0) break
            isi += n
        }
        return hasil.copyOf(isi)
    }

    private fun <T> bunyikan(frekuensi: Double, selama: () -> T): T {
        val pcm = ShortArray(LAJU * 3 / 2) { i ->
            val masuk = minOf(1.0, i / (LAJU * 0.02))
            (sin(2 * PI * frekuensi * i / LAJU) * masuk * Short.MAX_VALUE * 0.8).toInt().toShort()
        }
        val pemutar = pemutarStatis(pcm, AudioAttributes.USAGE_MEDIA)
        try {
            audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                ?.let(pemutar::setPreferredDevice)
            pemutar.play()
            return selama()
        } finally {
            runCatching { pemutar.stop() }
            pemutar.release()
        }
    }

    /**
     * Nada lewat speaker telinga, buat didengar orangnya. Mengembalikan false kalau HP-nya nggak bisa diarahkan ke sana.
     */
    suspend fun bunyikanTelinga(): Boolean = withContext(Dispatchers.IO) {
        val telinga = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
            ?: return@withContext false
        val pcm = ShortArray(LAJU * 2) { i -> (sin(2 * PI * 700.0 * i / LAJU) * Short.MAX_VALUE * 0.7).toInt().toShort() }
        val modeAwal = audio.mode
        val pemutar = pemutarStatis(pcm, AudioAttributes.USAGE_VOICE_COMMUNICATION)
        try {
            audio.mode = AudioManager.MODE_IN_COMMUNICATION
            pemutar.setPreferredDevice(telinga)
            pemutar.play()
            Thread.sleep(2000)
            true
        } finally {
            runCatching { pemutar.stop() }
            pemutar.release()
            audio.mode = modeAwal
        }
    }

    private fun pemutarStatis(pcm: ShortArray, guna: Int) = AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder().setUsage(guna).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .setAudioFormat(
            AudioFormat.Builder().setSampleRate(LAJU).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
        )
        .setTransferMode(AudioTrack.MODE_STATIC)
        .setBufferSizeInBytes(pcm.size * 2)
        .build().apply { write(pcm, 0, pcm.size) }

    private companion object {
        const val LAJU = 44_100
    }
}
