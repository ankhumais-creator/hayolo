package com.kodokapp.hayolo

import android.content.Context
import android.os.Build
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Hitungan pemakaian tanpa identitas, aturannya sama dengan aplikasi kodokapp.com lain. Hasil periksanya nggak ikut. */
object Hitung {
    fun kirim(context: Context) {
        if (BuildConfig.DEBUG) return
        val simpan = context.getSharedPreferences("hitung", Context.MODE_PRIVATE)
        Thread {
            runCatching {
                val hariIni = LocalDate.now()
                val mulai = simpan.getString("mulai", null)
                val perlu = buildMap {
                    if (mulai == null) put("pasang", "mulai" to "$hariIni")
                    if (simpan.getString("aktif", null) != "$hariIni") put("aktif", "aktif" to "$hariIni")
                    if (simpan.getString("bulan", null) != "$hariIni".take(7)) put("bulan", "bulan" to "$hariIni".take(7))
                    if (mulai != null && simpan.getString("tetap", null) == null &&
                        ChronoUnit.DAYS.between(LocalDate.parse(mulai), hariIni) >= 7
                    ) put("tetap", "tetap" to "1")
                }
                for ((jenis, tanda) in perlu) if (kirimSatu("${jenis}_hayolo")) simpan.edit().putString(tanda.first, tanda.second).apply()
            }
        }.start()
    }

    private fun kirimSatu(acara: String): Boolean {
        val isi = JSONObject()
            .put("event", acara).put("brand", Build.BRAND)
            .put("android", Build.VERSION.RELEASE).put("appVersion", BuildConfig.VERSION_NAME)
        val sambungan = URL("https://api.kodokapp.com/api/events").openConnection() as HttpURLConnection
        return try {
            sambungan.requestMethod = "POST"
            sambungan.connectTimeout = 8000
            sambungan.readTimeout = 8000
            sambungan.doOutput = true
            sambungan.setRequestProperty("Content-Type", "text/plain")
            sambungan.outputStream.use { it.write(isi.toString().toByteArray()) }
            sambungan.responseCode in 200..299
        } finally {
            sambungan.disconnect()
        }
    }
}
