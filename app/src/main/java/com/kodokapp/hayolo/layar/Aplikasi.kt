package com.kodokapp.hayolo.layar

import android.Manifest
import android.net.Uri
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kodokapp.hayolo.Langkah
import com.kodokapp.hayolo.Pemeriksaan
import com.kodokapp.hayolo.periksa.Tes
import com.kodokapp.hayolo.t

/** Status layar yang harus bertahan saat bolak-balik antar langkah. */
class Alur(
    tesAwal: androidx.compose.runtime.MutableState<Tes?>,
    dijawabAwal: androidx.compose.runtime.MutableState<Set<Tes>>,
    donasiAwal: androidx.compose.runtime.MutableState<Boolean>,
) {
    /** Tes dipandu yang lagi dibuka, null = daftar tes. */
    var tesAktif by tesAwal

    /** KAMERA dan SENTER sudah punya hasil dari tes otomatis, jadi "sudah dijawab" dicatat terpisah. */
    var dijawab by dijawabAwal
    var donasiDitanya by donasiAwal
}

@Composable
fun Aplikasi(vm: Pemeriksaan) = TemaHayolo {
    val keadaan by vm.keadaan.collectAsStateWithLifecycle()
    val alur = Alur(
        rememberSaveable { mutableStateOf<Tes?>(null) },
        rememberSaveable { mutableStateOf(emptySet()) },
        rememberSaveable { mutableStateOf(false) },
    )
    var tanyaBerhenti by rememberSaveable { mutableStateOf(false) }
    val langkah = keadaan.langkah

    LaunchedEffect(langkah == Langkah.MULAI) {
        if (langkah == Langkah.MULAI) {
            alur.tesAktif = null
            alur.dijawab = emptySet()
            alur.donasiDitanya = false
        }
    }
    val jendela = LocalActivity.current?.window
    DisposableEffect(langkah == Langkah.MULAI) {
        if (langkah != Langkah.MULAI) jendela?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { jendela?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    // Ditaruh sebelum isi layar supaya penangan Kembali di dalam layar yang menang.
    BackHandler(langkah != Langkah.MULAI) {
        if (langkah == Langkah.BERES) vm.ke(Langkah.HASIL) else tanyaBerhenti = true
    }

    val ulangi = rememberUlangi(vm, alur)
    Surface(color = Kapur, contentColor = Tinta) {
        when (langkah) {
            Langkah.MULAI -> LayarMulai(vm, keadaan)
            Langkah.OTOMATIS -> LayarOtomatis(vm, keadaan, ulangi)
            Langkah.RIWAYAT -> LayarRiwayat(vm, keadaan)
            Langkah.DIPANDU -> LayarDipandu(vm, keadaan, alur)
            Langkah.HASIL -> LayarHasil(vm, keadaan, alur, ulangi)
            Langkah.BERES -> LayarBeres(vm, keadaan)
        }
    }
    if (tanyaBerhenti) {
        Tanya(
            null, t("Berhenti periksa? Hasilnya hilang.", "Stop checking? You’ll lose the results."), t("Lanjut periksa", "Keep checking"), t("Berhenti", "Stop"),
            onBatal = { tanyaBerhenti = false },
            onLanjut = {
                tanyaBerhenti = false
                vm.ke(Langkah.MULAI)
            },
        )
    }
}

/** Mengulang tes otomatis; kalau izinnya belum ada, diminta dulu. */
@Composable
private fun rememberUlangi(vm: Pemeriksaan, alur: Alur): (Tes) -> Unit {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var menunggu by rememberSaveable { mutableStateOf<Tes?>(null) }
    fun jalankan(tes: Tes) {
        alur.dijawab -= if (tes == Tes.KAMERA || tes == Tes.SENTER) setOf(Tes.KAMERA, Tes.SENTER) else setOf(tes)
        vm.ulangi(tes)
    }
    fun izinUntuk(tes: Tes) = when (tes) {
        Tes.SUARA -> Manifest.permission.RECORD_AUDIO
        Tes.KAMERA, Tes.SENTER -> Manifest.permission.CAMERA
        Tes.GPS -> Manifest.permission.ACCESS_FINE_LOCATION
        else -> null
    }
    val minta = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { jawaban ->
        val tes = menunggu ?: return@rememberLauncherForActivityResult
        menunggu = null
        val izin = izinUntuk(tes) ?: return@rememberLauncherForActivityResult
        if (jawaban[izin] == true) {
            jalankan(tes)
        } else if (activity?.shouldShowRequestPermissionRationale(izin) == false) {
            context.buka(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        }
    }
    return { tes ->
        val izin = izinUntuk(tes)
        if (izin == null || context.checkSelfPermission(izin) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            jalankan(tes)
        } else {
            menunggu = tes
            // Lokasi persis harus diminta barengan sama yang kira-kira.
            minta.launch(
                if (tes == Tes.GPS) arrayOf(izin, Manifest.permission.ACCESS_COARSE_LOCATION) else arrayOf(izin),
            )
        }
    }
}
