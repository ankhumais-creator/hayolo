package com.kodokapp.hayolo.otomatis

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import com.kodokapp.hayolo.periksa.Contoh
import com.kodokapp.hayolo.periksa.Hasil
import com.kodokapp.hayolo.periksa.Nilai
import com.kodokapp.hayolo.periksa.Tes
import com.kodokapp.hayolo.periksa.arusMa
import com.kodokapp.hayolo.periksa.nilaiBeban
import com.kodokapp.hayolo.periksa.nilaiSiklus
import com.kodokapp.hayolo.periksa.teganganMv
import com.kodokapp.hayolo.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

data class KeadaanCas(val dicolok: Boolean, val mengisi: Boolean, val arusMa: Int?)

class Baterai(private val context: Context) {
    private val manajer = context.getSystemService(BatteryManager::class.java)
    private val saringan = IntentFilter(Intent.ACTION_BATTERY_CHANGED)

    private fun siaran(): Intent? = ContextCompat.registerReceiver(context, null, saringan, ContextCompat.RECEIVER_NOT_EXPORTED)
    private fun Intent.angka(kunci: String) = getIntExtra(kunci, 0)
    private fun arus() = arusMa(manajer.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW))
    private fun contoh() = siaran()?.angka(BatteryManager.EXTRA_VOLTAGE)?.let(::teganganMv)?.let { Contoh(it, arus()) }

    val dicolok get() = (siaran()?.angka(BatteryManager.EXTRA_PLUGGED) ?: 0) != 0

    /** Android 14+ membagikan jumlah siklus ke semua aplikasi, kalau HP-nya mencatat. */
    fun siklus(): Hasil = nilaiSiklus(siaran()?.getIntExtra("android.os.extra.CYCLE_COUNT", 0) ?: 0)

    /**
     * Semua inti prosesor dikebut sambil tegangan baterai dicatat.
     * [ukur] bisa diganti sumber lain (ADB) kalau siaran Android-nya jarang diperbarui.
     */
    suspend fun beban(
        beratMs: Long = 45_000,
        ukur: suspend () -> Contoh? = { contoh() },
        maju: (Float) -> Unit = {},
    ): Hasil = withContext(Dispatchers.IO) {
        if (dicolok) return@withContext Hasil(Tes.BEBAN, Nilai.DILEWATI, t("HP-nya lagi dicas. Cabut dulu, lalu ulangi.", "The phone is charging. Unplug it, then run this again."))
        val levelAwal = siaran()?.angka(BatteryManager.EXTRA_LEVEL) ?: 0
        val santai = catat(4_000, ukur) {}
        val jalan = AtomicBoolean(true)
        // Utas sendiri, bukan coroutine: kalau Dispatchers.Default penuh, perintah berhentinya nggak kebagian giliran.
        val batas = System.nanoTime() + (beratMs * 2 + 5_000) * 1_000_000
        repeat(Runtime.getRuntime().availableProcessors()) {
            thread(name = "hayolo-beban", isDaemon = true) { while (jalan.get() && System.nanoTime() < batas) putar() }
        }
        val berat = try {
            val awal = catat(beratMs, ukur, maju = maju)
            // HyperOS jarang memperbarui angka tegangannya. Kalau belum berubah juga, ditunggu sampai berubah.
            val v = santai.firstOrNull()?.teganganMv
            if ((santai + awal).any { it.teganganMv != v }) awal
            else awal + catat(beratMs, ukur, sampai = { it.teganganMv != v }) {}
        } finally {
            jalan.set(false)
        }
        val akhir = siaran()
        nilaiBeban(
            santai, berat,
            turunPersen = levelAwal - (akhir?.angka(BatteryManager.EXTRA_LEVEL) ?: levelAwal),
            suhuC = (akhir?.angka(BatteryManager.EXTRA_TEMPERATURE) ?: 0) / 10.0,
        )
    }

    private suspend fun catat(
        ms: Long, ukur: suspend () -> Contoh?, sampai: (Contoh) -> Boolean = { false }, maju: (Float) -> Unit,
    ): List<Contoh> {
        val mulai = System.currentTimeMillis()
        return buildList {
            while (true) {
                val lewat = System.currentTimeMillis() - mulai
                if (lewat >= ms) break
                val c = ukur()
                c?.let(::add)
                if (c != null && sampai(c)) break
                maju(lewat / ms.toFloat())
                delay(500)
            }
        }
    }

    @Volatile private var buangan = 0.0

    private fun putar() {
        var x = 1.0001
        repeat(200_000) { x = kotlin.math.sqrt(x * 1.7 + it) }
        buangan = x // Disimpan supaya hitungannya nggak dibuang kompiler.
    }

    fun cas(): Flow<KeadaanCas> = callbackFlow {
        val penerima = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                val status = i.angka(BatteryManager.EXTRA_STATUS)
                trySend(
                    KeadaanCas(
                        dicolok = i.angka(BatteryManager.EXTRA_PLUGGED) != 0,
                        mengisi = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL,
                        arusMa = arus(),
                    ),
                )
            }
        }
        ContextCompat.registerReceiver(context, penerima, saringan, ContextCompat.RECEIVER_NOT_EXPORTED)
        awaitClose { context.unregisterReceiver(penerima) }
    }
}
