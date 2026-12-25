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
import com.kodokapp.hayolo.t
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
        if (naik && turun && power) t.selesai(Nilai.BAGUS, t("Volume dan power normal.", "Volume and power buttons work."))
    }
    Kerangka(bawah = {
        TombolKedua(t("Ada yang mati", "A button’s dead")) {
            val mati = listOfNotNull(
                t("volume naik", "volume up").takeUnless { naik }, t("volume turun", "volume down").takeUnless { turun },
                "power".takeUnless { power },
            )
            if (mati.isNotEmpty()) {
                val daftar = mati.joinToString(", ")
                t.selesai(Nilai.CATATAN, t("Tombol $daftar nggak jalan.", "Not working: $daftar."))
            }
        }
        TombolTeks(t("Lewati", "Skip")) { t.lewati() }
    }) {
        Judul(t.tes.judul)
        Text(t("Pencet volume naik, volume turun, lalu tombol power sekali. Habis itu nyalakan lagi layarnya.", "Press volume up, volume down, then power once. Then turn the screen back on."))
        Penanda(t("Volume naik", "Volume up"), naik)
        Penanda(t("Volume turun", "Volume down"), turun)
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
            0 -> TombolUtama(t("Bunyikan", "Play sound")) { bunyikan() }
            1 -> TombolUtama(t("Lagi bunyi...", "Playing..."), aktif = false) {}
            else -> {
                TombolKedua(t("Nggak ada", "No sound")) { t.selesai(Nilai.CATATAN, t("Nggak ada suaranya.", "No sound.")) }
                TombolKedua(t("Pecah atau pelan", "Crackly or quiet")) { t.selesai(Nilai.CATATAN, t("Suaranya pecah atau pelan.", "The sound is crackly or quiet.")) }
                TombolUtama(t("Jelas", "Clear")) { t.selesai(Nilai.BAGUS, t("Kedengaran jelas.", "Sounds clear.")) }
                if (tahap == 2) TombolTeks(t("Bunyikan lagi", "Play again")) { bunyikan() }
            }
        }
        TombolTeks(t("Lewati", "Skip")) { t.lewati() }
    }) {
        Judul(t.tes.judul)
        Text(t("Tempel HP ke kuping, kayak lagi nelpon.", "Hold the phone to your ear, like on a call."))
        if (tahap == 3) Text(t("Speaker telinganya nggak bisa dites dari aplikasi. Coba nelpon sebentar, terus jawab di bawah.", "The app can’t test this earpiece. Make a quick call, then answer below."), style = GayaTebal)
        if (tahap >= 2) Subjudul(t("Kedengaran?", "Can you hear it?"))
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
            if (it) pernah = true else if (pernah) t.selesai(Nilai.BAGUS, t("Jalan normal.", "Works fine."))
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (nelpon) sudahKeluar = true }
    Kerangka(bawah = {
        when {
            !nelpon -> TombolKedua(t("Nggak bereaksi", "No reaction")) { nelpon = true }
            !sudahKeluar -> TombolUtama(t("Buka telepon", "Open Phone")) { context.buka(Intent.ACTION_DIAL) }
            else -> {
                TombolKedua(t("Tetap nyala", "Stays on")) { t.selesai(Nilai.CATATAN, t("Layarnya tetap nyala waktu nelpon, jadi bisa kepencet pipi.", "The screen stays on during calls, so your cheek can press things.")) }
                TombolUtama(t("Mati", "Turns off")) { t.selesai(Nilai.BAGUS, t("Layarnya mati waktu nempel di pipi. Normal.", "The screen turns off against your cheek. That’s normal.")) }
                TombolTeks(t("Nelpon lagi", "Call again")) { context.buka(Intent.ACTION_DIAL) }
            }
        }
        TombolTeks(t("Lewati", "Skip")) { t.lewati() }
    }) {
        Judul(t.tes.judul)
        if (nelpon) {
            Text(t("Di HP ini dicobanya sambil nelpon. Telepon siapa aja, lewat WhatsApp juga bisa, terus tempel ke pipi.", "Test this one during a call. Call anyone, WhatsApp works too, then hold it to your cheek."))
            if (sudahKeluar) Subjudul(t("Layarnya mati waktu nempel?", "Did the screen turn off?"))
        } else {
            Text(t("Tutup bagian atas layar pakai tangan, lalu angkat tangannya.", "Cover the top of the screen with your hand, then uncover it."))
            if (dekat) Subjudul(t("Ketutup. Sekarang angkat tangannya.", "Covered. Now uncover it."))
        }
    }
}

@Composable
fun TesSidik(t: Tesnya) {
    if (Build.VERSION.SDK_INT < 28) {
        SidikBuntu(t, t("Coba sendiri di Pengaturan.", "Try it yourself in Settings."))
    } else {
        SidikDicoba(t)
    }
}

@Composable
private fun SidikBuntu(t: Tesnya, pesan: String) {
    Kerangka(bawah = {
        TombolUtama(t("Lanjut", "Next")) { t.selesai(Nilai.TIDAK_TERBACA, pesan) }
        TombolTeks(t("Lewati", "Skip")) { t.lewati() }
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
                t.selesai(Nilai.BAGUS, t("Sidik jarinya kebaca.", "The fingerprint was read."))
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                if (errorCode == BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS) kosong = true else gagal = true
            }
        }
        runCatching {
            BiometricPrompt.Builder(context)
                .setTitle(t("Tes sidik jari", "Fingerprint test"))
                .setDescription(t("Tempel jari yang sudah terdaftar.", "Touch the sensor with a registered finger."))
                .setNegativeButton(t("Batal", "Cancel"), utas) { _, _ -> gagal = true }
                // Wajah di kebanyakan HP nggak masuk kelas ini, jadi yang dites benar sidik jarinya.
                .apply { if (Build.VERSION.SDK_INT >= 30) setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG) }
                .build()
                .authenticate(sinyal, utas, jawab)
        }.onFailure { gagal = true }
    }
    if (kosong) {
        SidikBuntu(t, t("Belum ada sidik jari terdaftar. Coba daftarkan dulu di Pengaturan.", "No fingerprint saved. Add one in Settings to test it."))
        return
    }
    Kerangka(bawah = {
        if (gagal) {
            TombolKedua(t("Nggak bisa", "Doesn’t work")) { t.selesai(Nilai.CATATAN, t("Sidik jarinya nggak kebaca.", "The fingerprint wasn’t read.")) }
            TombolUtama(t("Coba lagi", "Try again")) { coba() }
        } else {
            TombolUtama(t("Tes sidik jari", "Test fingerprint")) { coba() }
        }
        TombolTeks(t("Lewati", "Skip")) { t.lewati() }
    }) {
        Judul(t.tes.judul)
        Text(t("Minta penjualnya tempel jari yang sudah terdaftar.", "Ask the seller to scan a registered finger."))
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
        TombolKedua(t("Mati", "No light")) { t.selesai(Nilai.CATATAN, t("Senternya mati.", "The flashlight doesn’t work.")) }
        TombolUtama(t("Nyala", "It’s on")) { t.selesai(Nilai.BAGUS, t("Senternya nyala.", "The flashlight works.")) }
        TombolTeks(t("Lewati", "Skip")) { t.lewati() }
    }) {
        Judul(t.tes.judul)
        Subjudul(t("Senternya nyala?", "Is the flashlight on?"))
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
            TombolKedua(t("Putus-putus", "Cuts out")) { t.selesai(Nilai.CATATAN, t("Colokan casnya longgar.", "The charging port is loose.")) }
            TombolUtama(t("Aman", "Steady")) {
                val angka = arus?.takeIf { it > 0 }?.let { t(" Arusnya $it mA.", " Current: $it mA.") }.orEmpty()
                t.selesai(Nilai.BAGUS, t("Ngisi normal.$angka", "Charges normally.$angka"))
            }
        } else {
            TombolKedua(t("Sudah dicolok, nggak ngisi", "Plugged in, no charge")) { t.selesai(Nilai.CATATAN, t("Dicolok tapi nggak ngisi.", "Plugged in, but not charging.")) }
        }
        TombolTeks(t("Lewati", "Skip")) { t.lewati() }
    }) {
        Judul(t.tes.judul)
        if (pernahNgisi) {
            Text(t("Goyang dikit kabelnya. Kalau putus-putus, colokannya longgar.", "Wiggle the cable a bit. If charging cuts out, the port is loose."))
            Subjudul(if (ngisi) t("Lagi ngisi", "Charging") else t("Putus", "Cut out"))
        } else {
            Text(t("Colok casnya.", "Plug in the charger."))
        }
    }
}
