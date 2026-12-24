package com.kodokapp.hayolo.layar

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.CancellationSignal
import android.view.KeyEvent
import androidx.activity.compose.LocalActivity
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.kodokapp.hayolo.MainActivity
import com.kodokapp.hayolo.Pemeriksaan
import com.kodokapp.hayolo.periksa.Nilai
import kotlinx.coroutines.launch

@Composable
fun TesTombol(t: Tesnya) {
    var naik by rememberSaveable { mutableStateOf(false) }
    var turun by rememberSaveable { mutableStateOf(false) }
    var power by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val activity = LocalActivity.current as? MainActivity
    DisposableEffect(Unit) {
        activity?.tangkapVolume = { if (it == KeyEvent.KEYCODE_VOLUME_UP) naik = true else turun = true }
        val penerima = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                power = true
            }
        }
        ContextCompat.registerReceiver(context, penerima, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose {
            activity?.tangkapVolume = null
            context.unregisterReceiver(penerima)
        }
    }
    LaunchedEffect(naik && turun && power) {
        if (naik && turun && power) t.selesai(Nilai.BAGUS, "Volume dan power normal.")
    }
    Kerangka(bawah = {
        TombolKedua("Ada yang mati") {
            val mati = listOfNotNull(
                "volume naik".takeUnless { naik }, "volume turun".takeUnless { turun }, "power".takeUnless { power },
            )
            if (mati.isNotEmpty()) t.selesai(Nilai.CATATAN, "Tombol ${mati.joinToString(", ")} nggak jalan.")
        }
        TombolTeks("Lewati") { t.lewati() }
    }) {
        Judul(t.tes.judul)
        Text("Pencet volume naik, volume turun, lalu tombol power sekali. Habis itu nyalakan lagi layarnya.")
        Penanda("Volume naik", naik)
        Penanda("Volume turun", turun)
        Penanda("Power", power)
    }
}

@Composable
private fun Penanda(nama: String, kena: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Tanda(if (kena) Nilai.BAGUS else Nilai.DILEWATI)
        Text(nama, style = GayaSubjudul)
    }
}

@Composable
fun TesTelinga(t: Tesnya, vm: Pemeriksaan) {
    // 0 = siap, 1 = lagi bunyi, 2 = ditanya, 3 = nggak bisa dites otomatis, jadi dijawab setelah nelpon.
    var tahap by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    fun bunyikan() {
        tahap = 1
        scope.launch {
            val bisa = runCatching { vm.suara.bunyikanTelinga() }.getOrDefault(false)
            tahap = if (bisa) 2 else 3
        }
    }
    Kerangka(bawah = {
        when (tahap) {
            0 -> TombolUtama("Bunyikan") { bunyikan() }
            1 -> TombolUtama("Lagi bunyi...", aktif = false) {}
            else -> {
                TombolKedua("Nggak ada") { t.selesai(Nilai.CATATAN, "Nggak ada suaranya.") }
                TombolKedua("Pecah atau pelan") { t.selesai(Nilai.CATATAN, "Suaranya pecah atau pelan.") }
                TombolUtama("Jelas") { t.selesai(Nilai.BAGUS, "Kedengaran jelas.") }
                if (tahap == 2) TombolTeks("Bunyikan lagi") { bunyikan() }
            }
        }
        TombolTeks("Lewati") { t.lewati() }
    }) {
        Judul(t.tes.judul)
        Text("Tempel HP ke kuping, kayak lagi nelpon.")
        if (tahap == 3) Text("Speaker telinganya nggak bisa dites dari aplikasi. Coba nelpon sebentar, terus jawab di bawah.", style = GayaTebal)
        if (tahap >= 2) Subjudul("Kedengaran?")
    }
}

@Composable
fun TesDekat(t: Tesnya, vm: Pemeriksaan) {
    var dekat by remember { mutableStateOf(false) }
    var pernah by remember { mutableStateOf(false) }
    // Diam di sini belum tentu rusak, jadi yang menentukan telepon beneran.
    var nelpon by rememberSaveable { mutableStateOf(vm.gerak.sensorDekatUltrasonik) }
    var sudahKeluar by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    LaunchedEffect(nelpon) {
        if (!nelpon) vm.gerak.dekat().collect {
            dekat = it
            if (it) pernah = true else if (pernah) t.selesai(Nilai.BAGUS, "Jalan normal.")
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (nelpon) sudahKeluar = true }
    Kerangka(bawah = {
        when {
            !nelpon -> TombolKedua("Nggak bereaksi") { nelpon = true }
            !sudahKeluar -> TombolUtama("Buka telepon") { context.buka(Intent.ACTION_DIAL) }
            else -> {
                TombolKedua("Tetap nyala") { t.selesai(Nilai.CATATAN, "Layarnya tetap nyala waktu nelpon, jadi bisa kepencet pipi.") }
                TombolUtama("Mati") { t.selesai(Nilai.BAGUS, "Layarnya mati waktu nempel di pipi. Normal.") }
                TombolTeks("Nelpon lagi") { context.buka(Intent.ACTION_DIAL) }
            }
        }
        TombolTeks("Lewati") { t.lewati() }
    }) {
        Judul(t.tes.judul)
        if (nelpon) {
            Text("Di HP ini dicobanya sambil nelpon. Telepon siapa aja, lewat WhatsApp juga bisa, terus tempel ke pipi.")
            if (sudahKeluar) Subjudul("Layarnya mati waktu nempel?")
        } else {
            Text("Tutup bagian atas layar pakai tangan, lalu lepas.")
            if (dekat) Subjudul("Ketutup. Sekarang lepas.")
        }
    }
}

@Composable
fun TesSidik(t: Tesnya) {
    if (Build.VERSION.SDK_INT < 28) {
        SidikBuntu(t, "Coba sendiri di Pengaturan.")
    } else {
        SidikDicoba(t)
    }
}

@Composable
private fun SidikBuntu(t: Tesnya, pesan: String) {
    Kerangka(bawah = {
        TombolUtama("Lanjut") { t.selesai(Nilai.TIDAK_TERBACA, pesan) }
        TombolTeks("Lewati") { t.lewati() }
    }) {
        Judul(t.tes.judul)
        Text(pesan)
    }
}

@RequiresApi(28)
@Composable
private fun SidikDicoba(t: Tesnya) {
    val context = LocalContext.current
    var gagal by remember { mutableStateOf(false) }
    var kosong by remember { mutableStateOf(false) }
    val batal = remember { arrayOfNulls<CancellationSignal>(1) }
    DisposableEffect(Unit) { onDispose { batal[0]?.cancel() } }
    fun coba() {
        gagal = false
        val sinyal = CancellationSignal().also { batal[0] = it }
        val utas = context.mainExecutor
        val jawab = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                t.selesai(Nilai.BAGUS, "Sidik jarinya kebaca.")
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                if (errorCode == BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS) kosong = true else gagal = true
            }
        }
        runCatching {
            BiometricPrompt.Builder(context)
                .setTitle("Tes sidik jari")
                .setDescription("Tempel jari yang sudah terdaftar.")
                .setNegativeButton("Batal", utas) { _, _ -> gagal = true }
                // Wajah di kebanyakan HP nggak masuk kelas ini, jadi yang dites benar sidik jarinya.
                .apply { if (Build.VERSION.SDK_INT >= 30) setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG) }
                .build()
                .authenticate(sinyal, utas, jawab)
        }.onFailure { gagal = true }
    }
    if (kosong) {
        SidikBuntu(t, "Belum ada sidik jari terdaftar. Coba daftarkan satu di Pengaturan.")
        return
    }
    Kerangka(bawah = {
        if (gagal) {
            TombolKedua("Nggak bisa") { t.selesai(Nilai.CATATAN, "Sidik jarinya nggak kebaca.") }
            TombolUtama("Coba lagi") { coba() }
        } else {
            TombolUtama("Tes sidik jari") { coba() }
        }
        TombolTeks("Lewati") { t.lewati() }
    }) {
        Judul(t.tes.judul)
        Text("Minta penjualnya tempel jari yang sudah terdaftar.")
    }
}

@Composable
fun TesSenter(t: Tesnya) {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val kamera = context.getSystemService(CameraManager::class.java)
        val id = runCatching {
            kamera.cameraIdList.firstOrNull { kamera.getCameraCharacteristics(it)[CameraCharacteristics.FLASH_INFO_AVAILABLE] == true }
        }.getOrNull()
        fun nyalakan(nyala: Boolean) {
            if (id != null) runCatching { kamera.setTorchMode(id, nyala) }
        }
        nyalakan(true)
        onDispose { nyalakan(false) }
    }
    Kerangka(bawah = {
        TombolKedua("Mati") { t.selesai(Nilai.CATATAN, "Senternya mati.") }
        TombolUtama("Nyala") { t.selesai(Nilai.BAGUS, "Senternya nyala.") }
        TombolTeks("Lewati") { t.lewati() }
    }) {
        Judul(t.tes.judul)
        Subjudul("Senternya nyala?")
    }
}

@Composable
fun TesCas(t: Tesnya, vm: Pemeriksaan) {
    var pernahNgisi by rememberSaveable { mutableStateOf(false) }
    var ngisi by remember { mutableStateOf(false) }
    var arus by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) {
        vm.baterai.cas().collect {
            ngisi = it.dicolok && it.mengisi
            if (ngisi) {
                pernahNgisi = true
                arus = it.arusMa ?: arus
            }
        }
    }
    Kerangka(bawah = {
        if (pernahNgisi) {
            TombolKedua("Putus-putus") { t.selesai(Nilai.CATATAN, "Colokan casnya longgar.") }
            TombolUtama("Aman") {
                val angka = arus?.takeIf { it > 0 }?.let { " Arusnya $it mA." }.orEmpty()
                t.selesai(Nilai.BAGUS, "Ngisi normal.$angka")
            }
        } else {
            TombolKedua("Sudah dicolok, nggak ngisi") { t.selesai(Nilai.CATATAN, "Dicolok tapi nggak ngisi.") }
        }
        TombolTeks("Lewati") { t.lewati() }
    }) {
        Judul(t.tes.judul)
        if (pernahNgisi) {
            Text("Goyang dikit kabelnya. Kalau putus-putus, colokannya longgar.")
            Subjudul(if (ngisi) "Lagi ngisi" else "Putus")
        } else {
            Text("Colok casnya.")
        }
    }
}
