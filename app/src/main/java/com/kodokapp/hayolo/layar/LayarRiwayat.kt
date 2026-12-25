package com.kodokapp.hayolo.layar

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.kodokapp.hayolo.Keadaan
import com.kodokapp.hayolo.Langkah
import com.kodokapp.hayolo.Pemeriksaan
import com.kodokapp.hayolo.adb.TahapAdb
import com.kodokapp.hayolo.periksa.Kelompok
import com.kodokapp.hayolo.periksa.Nilai
import com.kodokapp.hayolo.periksa.Tes
import com.kodokapp.hayolo.t
import kotlinx.coroutines.delay

private val DARI_ADB = setOf(Tes.KREDIT, Tes.KESEHATAN, Tes.SIKLUS, Tes.BOOTLOADER, Tes.MEREK)

@Composable
fun LayarRiwayat(vm: Pemeriksaan, keadaan: Keadaan) {
    if (!vm.bisaRiwayat) {
        Kerangka(bawah = { TombolUtama(t("Lanjut", "Next")) { vm.lewatiRiwayat() } }) {
            Pembuka()
            Text(t("HP ini Android-nya di bawah 11, jadi riwayatnya nggak bisa dibaca tanpa komputer.", "This phone is below Android 11, so its history can’t be read without a computer."))
        }
        return
    }
    val context = LocalContext.current
    val activity = LocalActivity.current
    val status by vm.statusAdb.collectAsStateWithLifecycle()
    var wifi by remember { mutableStateOf(vm.wifiNyambung) }
    var developer by remember { mutableStateOf(vm.opsiDeveloperNyala) }
    val pemilik = LocalLifecycleOwner.current
    LaunchedEffect(pemilik) {
        pemilik.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                wifi = vm.wifiNyambung
                developer = vm.opsiDeveloperNyala
                delay(1000)
            }
        }
    }

    var ditolak by rememberSaveable { mutableStateOf(false) }
    var tanyaTolak by rememberSaveable { mutableStateOf(false) }
    fun pasang() {
        vm.mulaiPasang()
        context.buka(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, sorot = "toggle_adb_wireless")
    }
    val mintaNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { boleh ->
        ditolak = !boleh
        if (boleh) pasang()
    }
    fun isiKode() {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            // Sudah ditolak permanen: dialog izinnya nggak muncul lagi, jadi buka pengaturannya.
            if (ditolak && activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == false) {
                runCatching {
                    context.startActivity(
                        android.content.Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                    )
                }
            } else {
                mintaNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            ditolak = false
            pasang()
        }
    }

    val selesai = keadaan.riwayatSelesai
    val nyambung = status.tahap == TahapAdb.TERSAMBUNG
    val aktif = when {
        !wifi -> 1
        !developer -> 2
        else -> 3
    }

    Kerangka(bawah = {
        when {
            selesai -> TombolUtama(t("Lanjut tes langsung", "Start guided tests")) { vm.ke(Langkah.DIPANDU) }
            nyambung -> Unit
            aktif == 1 -> TombolUtama(t("Buka Wi-Fi", "Open Wi-Fi")) { context.buka(Settings.ACTION_WIFI_SETTINGS) }
            aktif == 2 -> TombolUtama(t("Buka Tentang ponsel", "Open About phone")) { context.buka(Settings.ACTION_DEVICE_INFO_SETTINGS) }
            else -> TombolUtama(t("Buka pengaturannya", "Open settings")) { isiKode() }
        }
    }) {
        Pembuka()
        if (!selesai && !nyambung) {
            Langkahnya(1, aktif, t("Sambungkan Wi-Fi", "Connect to Wi-Fi"), t("Hotspot dari HP kamu juga bisa.", "Your phone’s hotspot works too."))
            Langkahnya(
                2, aktif, t("Nyalakan Opsi developer", "Turn on Developer options"),
                t("Buka Tentang ponsel, lalu pencet Nomor build 7 kali. Di Xiaomi namanya Versi OS, di Samsung Nomor versi.", "Open About phone, then tap Build number 7 times. On Xiaomi, it’s OS version."),
            )
            Langkahnya(
                3, aktif, t("Isi kodenya", "Enter the code"),
                t(
                    "Buka Proses debug nirkabel (di sebagian HP: Debugging nirkabel), nyalakan, lalu pencet Sambungkan perangkat dengan kode penyambungan. " +
                        "Kodenya diketik di notifikasi Hayolo: geser layar dari atas, pencet panahnya, lalu Isi kode. Jangan tutup jendela kodenya.",
                    "Open Wireless debugging, turn it on, then tap Pair device with pairing code. " +
                        "Type the code in the Hayolo notification: swipe down, tap the arrow, then Enter code. Keep the code window open.",
                ),
            )
            when (status.tahap) {
                TahapAdb.MENCARI -> t("Nunggu jendela kodenya dibuka", "Waiting for the code window")
                TahapAdb.SIAP_KODE -> t("Ketik kodenya di notifikasi", "Type the code in the notification")
                TahapAdb.MEMASANGKAN -> t("Lagi nyambungin", "Connecting")
                else -> null
            }?.let { Text(it, style = GayaTebal) }
            if (ditolak) Text(t("Kodenya diketik di notifikasi. Izinkan notifikasi dulu, lalu pencet lagi.", "You type the code in a notification. Allow notifications, then tap again."), style = GayaTebal)
            status.galat?.let { Text(it(), style = GayaTebal) }
        } else {
            if (nyambung && !selesai) Text(t("Nyambung", "Connected"), style = GayaTebal)
            keadaan.sedang?.let { Text(it, style = GayaTebal) }
            keadaan.hasil.values
                .filter { it.tes.kelompok == Kelompok.RIWAYAT || it.tes in DARI_ADB }
                // Sisa dari percobaan yang dilewati nggak relevan lagi.
                .filterNot { it.tes == Tes.AKSES && it.nilai == Nilai.DILEWATI }
                .sortedBy { it.tes.ordinal }
                .forEach { BarisHasil(it) }
        }
        if (!selesai) {
            TombolTeks(t("Penjualnya nggak mau", "Seller says no")) { tanyaTolak = true }
            TombolTeks(t("Nggak bisa nyambung", "Can’t connect")) { vm.lewatiRiwayat() }
        }
    }
    if (tanyaTolak) {
        Tanya(
            null,
            t(
                "Kalau penjual nggak mau riwayat HP-nya dibaca, mending jangan dibeli. Yakin dia nggak mau?",
                "If the seller won’t let you read the history, don’t buy the phone. Did they really say no?",
            ),
            t("Coba lagi", "Try again"), t("Iya, nggak mau", "Yes, they refused"),
            onBatal = { tanyaTolak = false },
            onLanjut = {
                tanyaTolak = false
                vm.penjualMenolak()
            },
        )
    }
}

@Composable
private fun Pembuka() {
    Judul(t("Baca riwayat", "Read history"))
    Text(t("Ini yang nggak kelihatan dari luar: sering restart, akun yang masih nyangkut, dan kunci cicilan.", "What you can’t see from the outside: frequent restarts, leftover accounts, and finance locks."))
}

@Composable
private fun Langkahnya(nomor: Int, aktif: Int, judul: String, petunjuk: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (nomor < aktif) Tanda(Nilai.BAGUS)
        else Text("$nomor", Modifier.size(28.dp), style = GayaSubjudul, color = if (nomor == aktif) Tinta else Redup)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(judul, style = GayaSubjudul, color = if (nomor == aktif) Tinta else Redup)
            if (nomor == aktif) Text(petunjuk)
        }
    }
}
