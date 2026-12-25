package com.kodokapp.hayolo.otomatis

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import com.kodokapp.hayolo.Bahasa
import com.kodokapp.hayolo.periksa.Hasil
import com.kodokapp.hayolo.periksa.Nilai
import com.kodokapp.hayolo.periksa.Tes
import com.kodokapp.hayolo.t
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.sqrt

class Gerak(private val context: Context) {
    private val sensor = context.getSystemService(SensorManager::class.java)

    private fun aliran(jenis: Int, tunda: Int = SensorManager.SENSOR_DELAY_GAME): Flow<FloatArray> = callbackFlow {
        val pendengar = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) { trySend(e.values.clone()) }
            override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
        }
        val s = sensor.getDefaultSensor(jenis)
        if (s == null || !sensor.registerListener(pendengar, s, tunda)) close()
        awaitClose { sensor.unregisterListener(pendengar) }
    }

    private suspend fun kumpulkan(jenis: Int, ms: Long, tunda: Int = SensorManager.SENSOR_DELAY_GAME): List<FloatArray> {
        val hasil = mutableListOf<FloatArray>()
        withTimeoutOrNull(ms) { aliran(jenis, tunda).collect { hasil += it } }
        return hasil
    }

    private fun panjang(v: FloatArray) = sqrt(v.sumOf { (it * it).toDouble() })

    suspend fun sensor(): Hasil {
        val gerak = kumpulkan(Sensor.TYPE_ACCELEROMETER, 1200)
        if (gerak.isEmpty()) return Hasil(Tes.SENSOR, Nilai.CATATAN, t("Sensor geraknya mati. Putar layar otomatis nggak bakal jalan.", "The motion sensor is dead. Auto-rotate won’t work."))
        val gravitasi = gerak.map(::panjang).sorted()[gerak.size / 2]
        if (abs(gravitasi - 9.8) > 2.0) {
            val pesan = t("Angka sensor geraknya ngaco (%.1f, harusnya 9,8).", "The motion sensor reading is wrong (%.1f, should be 9.8).")
            return Hasil(Tes.SENSOR, Nilai.CATATAN, pesan.format(Bahasa.lokal, gravitasi))
        }
        val mati = buildList {
            for ((jenis, nama) in listOf(Sensor.TYPE_GYROSCOPE to t("giroskop", "gyroscope"), Sensor.TYPE_MAGNETIC_FIELD to t("kompas", "compass"))) {
                if (sensor.getDefaultSensor(jenis) != null && kumpulkan(jenis, 1200).isEmpty()) add(nama)
            }
        }
        val tanpa = buildList {
            if (sensor.getDefaultSensor(Sensor.TYPE_GYROSCOPE) == null) add(t("giroskop", "gyroscope"))
            if (sensor.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) == null) add(t("kompas", "compass"))
        }
        return when {
            mati.isNotEmpty() -> mati.joinToString(t(" dan ", " and ")).let {
                Hasil(Tes.SENSOR, Nilai.CATATAN, t("Ada sensor yang nggak ngirim data: $it.", "No data from the $it."))
            }
            tanpa.isNotEmpty() -> tanpa.joinToString(t(" dan ", " or ")).let {
                Hasil(Tes.SENSOR, Nilai.BAGUS, t("Normal. HP ini nggak punya $it.", "Normal. This phone has no $it."))
            }
            else -> Hasil(
                Tes.SENSOR, Nilai.BAGUS,
                t("Sensor gerak, giroskop, dan kompas normal.", "Motion sensor, gyroscope, and compass are normal."),
            )
        }
    }

    /** Getaran dibaca sensor gerak: goyangannya harus naik jelas dibanding waktu diam. */
    suspend fun getar(): Hasil {
        @Suppress("DEPRECATION")
        val penggetar = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        if (!penggetar.hasVibrator()) return Hasil(Tes.GETAR, Nilai.TIDAK_TERBACA, t("HP ini bilang nggak punya motor getar.", "This phone says it has no vibration motor."))
        // Motor bergetar 150-250 kali per detik, jadi sensornya harus dibaca secepat mungkin.
        val diam = goyangan(kumpulkan(Sensor.TYPE_ACCELEROMETER, 800, SensorManager.SENSOR_DELAY_FASTEST))
        // Dianggap alarm supaya tetap bergetar walau HP-nya disenyapkan.
        @Suppress("DEPRECATION")
        penggetar.vibrate(
            VibrationEffect.createOneShot(1200, VibrationEffect.DEFAULT_AMPLITUDE),
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
        )
        delay(150)
        val bergetar = goyangan(kumpulkan(Sensor.TYPE_ACCELEROMETER, 900, SensorManager.SENSOR_DELAY_FASTEST))
        penggetar.cancel()
        return when {
            diam == null || bergetar == null -> Hasil(Tes.GETAR, Nilai.TIDAK_TERBACA, t("Sensor geraknya nggak bisa dipakai buat ngecek.", "The motion sensor can’t be used to check this."))
            bergetar > diam * 2 && bergetar > 0.05 -> Hasil(Tes.GETAR, Nilai.BAGUS, t("Getarnya kerasa.", "Vibration works."))
            diam > 0.6 -> Hasil(Tes.GETAR, Nilai.TIDAK_TERBACA, t("HP-nya lagi goyang. Taruh di meja, lalu ulangi.", "The phone was moving. Set it on a table and try again."))
            else -> Hasil(
                Tes.GETAR, Nilai.CATATAN,
                t(
                    "Getarnya nggak kerasa. Motornya mungkin mati, atau getarnya dimatikan di Pengaturan.",
                    "No vibration felt. The motor may be dead, or vibration is off in Settings.",
                ),
            )
        }
    }

    /** Dihitung per sumbu: getaran ke samping nyaris nggak mengubah besar totalnya karena kalah sama gravitasi. */
    private fun goyangan(data: List<FloatArray>): Double? {
        if (data.size < 10) return null
        return sqrt((0..2).sumOf { s ->
            val rata = data.sumOf { it[s].toDouble() } / data.size
            data.sumOf { (it[s] - rata) * (it[s] - rata) } / data.size
        })
    }

    val adaSensorDekat get() = sensor.getDefaultSensor(Sensor.TYPE_PROXIMITY) != null

    /**
     * Sensor ultrasonik (Elliptic Labs, dipakai Xiaomi dan lainnya) cuma bisa diandalkan waktu nelpon beneran.
     * Di POCO X6 Pro, dari aplikasi dia hampir selalu bilang "jauh" walau jalur teleponnya ditiru.
     */
    val sensorDekatUltrasonik get() = sensor.getDefaultSensor(Sensor.TYPE_PROXIMITY)
        ?.let { Regex("elliptic|ultraso|virtual", RegexOption.IGNORE_CASE).containsMatchIn("${it.name} ${it.vendor}") } == true

    /** true = ada yang menutupi bagian atas layar. */
    fun dekat(): Flow<Boolean> {
        val batas = sensor.getDefaultSensor(Sensor.TYPE_PROXIMITY)?.maximumRange ?: 0f
        return aliran(Sensor.TYPE_PROXIMITY, SensorManager.SENSOR_DELAY_NORMAL).map { it[0] < batas }
    }
}
