package com.kodokapp.hayolo

import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.kodokapp.hayolo.layar.Aplikasi

class MainActivity : ComponentActivity() {
    private val pemeriksaan: Pemeriksaan by viewModels()

    /** Diisi selama tes tombol tampil; di luar itu tombol volume jalan seperti biasa. */
    var tangkapVolume: ((Int) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Bahasa atau zona waktu HP bisa berubah selama prosesnya masih hidup.
        Bahasa.muat(this)
        HayoloApp.buatSaluran(this)
        val bilah = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bilah, navigationBarStyle = bilah)
        Hitung.kirim(this)
        setContent { Aplikasi(pemeriksaan) }
    }

    private fun volume(kode: Int) = kode == KeyEvent.KEYCODE_VOLUME_UP || kode == KeyEvent.KEYCODE_VOLUME_DOWN

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val tangkap = tangkapVolume
        if (tangkap != null && volume(keyCode)) {
            tangkap(keyCode)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean =
        (tangkapVolume != null && volume(keyCode)) || super.onKeyUp(keyCode, event)
}
