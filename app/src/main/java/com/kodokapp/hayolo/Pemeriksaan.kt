package com.kodokapp.hayolo

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kodokapp.hayolo.adb.AdbHayolo
import com.kodokapp.hayolo.adb.LayananPasang
import com.kodokapp.hayolo.adb.Riwayat
import com.kodokapp.hayolo.adb.StatusAdb
import com.kodokapp.hayolo.adb.TahapAdb
import com.kodokapp.hayolo.otomatis.Baterai
import com.kodokapp.hayolo.otomatis.Foto
import com.kodokapp.hayolo.otomatis.Gembok
import com.kodokapp.hayolo.otomatis.Gerak
import com.kodokapp.hayolo.otomatis.Identitas
import com.kodokapp.hayolo.otomatis.Jaringan
import com.kodokapp.hayolo.otomatis.Kamera
import com.kodokapp.hayolo.otomatis.Suara
import com.kodokapp.hayolo.otomatis.bacaIdentitas
import com.kodokapp.hayolo.periksa.Hasil
import com.kodokapp.hayolo.periksa.Nilai
import com.kodokapp.hayolo.periksa.Putusan
import com.kodokapp.hayolo.periksa.Tes
import com.kodokapp.hayolo.periksa.gabung
import com.kodokapp.hayolo.periksa.nilaiSpek
import com.kodokapp.hayolo.periksa.putuskan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Langkah { MULAI, OTOMATIS, RIWAYAT, DIPANDU, HASIL, BERES }

data class Keadaan(
    val langkah: Langkah = Langkah.MULAI,
    val iklanRam: Int? = null,
    val iklanMemori: Int? = null,
    val identitas: Identitas? = null,
    val hasil: Map<Tes, Hasil> = emptyMap(),
    val foto: List<Foto> = emptyList(),
    /** Yang lagi dikerjakan, null kalau lagi nganggur. */
    val sedang: String? = null,
    /** Tes otomatis yang lagi jalan sampai mana, 0..1. */
    val maju: Float = 0f,
    val riwayatSelesai: Boolean = false,
    /** null = belum dibereskan, false = Debugging Nirkabel masih nyala. */
    val beres: Boolean? = null,
) {
    val putusan: Putusan get() = putuskan(hasil.values)
}

/** Satu pemeriksaan dari awal sampai beres. Tampilan hanya membaca [keadaan] dan memanggil fungsi di sini. */
class Pemeriksaan(app: Application) : AndroidViewModel(app) {

    private val _keadaan = MutableStateFlow(Keadaan())
    val keadaan: StateFlow<Keadaan> = _keadaan.asStateFlow()

    private val adb = AdbHayolo.ambil(app)
    val statusAdb: StateFlow<StatusAdb> = adb.status

    val suara = Suara(app)
    val gerak = Gerak(app)
    val baterai = Baterai(app)
    private val jaringan = Jaringan(app)
    private val riwayat = Riwayat(app)
    private var kerja: Job? = null
    private var kerjaUlang = false
    private var membaca = false

    /** Dibaca sebelum pemakainya diminta menyalakannya, supaya bisa dikembalikan. */
    private val opsiDeveloperAwal = setelan(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED)

    /** Pasangan tanpa PC baru ada di Android 11. */
    val bisaRiwayat = Build.VERSION.SDK_INT >= 30

    init {
        if (BuildConfig.DEBUG) viewModelScope.launch {
            var lama = emptyMap<Tes, Hasil>()
            keadaan.collect { k ->
                (k.hasil.values - lama.values.toSet()).forEach { Log.i("HayoloHasil", "${it.tes} ${it.nilai}: ${it.isi}") }
                lama = k.hasil
            }
        }
        viewModelScope.launch(Dispatchers.Default) {
            val id = bacaIdentitas(getApplication())
            _keadaan.update { it.copy(identitas = id) }
        }
        viewModelScope.launch {
            adb.status.collect { if (it.tahap == TahapAdb.TERSAMBUNG && keadaan.value.langkah == Langkah.RIWAYAT) bacaRiwayat() }
        }
    }

    private fun setelan(nama: String) =
        runCatching { Settings.Global.getInt(getApplication<Application>().contentResolver, nama, 0) == 1 }.getOrDefault(false)

    val opsiDeveloperNyala get() = setelan(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED)
    val debugNirkabelNyala get() = setelan("adb_wifi_enabled")
    val wifiNyambung get() = jaringan.wifi().nilai == Nilai.BAGUS

    private fun izin(nama: String) = getApplication<Application>().checkSelfPermission(nama) == PackageManager.PERMISSION_GRANTED

    fun ke(langkah: Langkah) {
        if (langkah == Langkah.MULAI) {
            kerja?.cancel()
            LayananPasang.berhenti(getApplication())
        }
        _keadaan.update { it.copy(langkah = langkah, sedang = if (langkah == Langkah.MULAI) null else it.sedang) }
        if (langkah == Langkah.RIWAYAT && bisaRiwayat && !keadaan.value.riwayatSelesai) {
            if (statusAdb.value.tahap == TahapAdb.TERSAMBUNG) bacaRiwayat()
            // Sudah pernah dipasangkan di HP ini: langsung nyambung, nggak perlu kode lagi.
            else if (debugNirkabelNyala) viewModelScope.launch { adb.sambung(3000) }
        }
    }

    fun pilihIklan(ram: Int?, memori: Int?) = _keadaan.update { it.copy(iklanRam = ram, iklanMemori = memori) }

    /** Hasil dari tes dipandu: jawaban terakhir yang dipakai. */
    fun catat(hasil: Hasil) = _keadaan.update { it.copy(hasil = it.hasil + (hasil.tes to hasil)) }

    private fun catatGabung(baru: Hasil) = _keadaan.update { it.copy(hasil = it.hasil + (baru.tes to gabung(it.hasil[baru.tes], baru))) }

    private fun kabar(teks: String) = _keadaan.update { it.copy(sedang = teks) }

    /** Dipanggil setelah izin ditanyakan, apa pun jawabannya. */
    fun mulaiOtomatis() {
        if (kerja?.isActive == true) return
        _keadaan.update { it.copy(langkah = Langkah.OTOMATIS, hasil = emptyMap(), foto = emptyList(), maju = 0f, riwayatSelesai = false, beres = null) }
        kerja = viewModelScope.launch {
            val gps = async { tes(Tes.GPS) }
            val urutan = listOf(
                Tes.SPEK, Tes.BOOTLOADER, Tes.SENSOR, Tes.GETAR, Tes.SUARA, Tes.KAMERA,
                Tes.WIFI, Tes.BLUETOOTH, Tes.NFC, Tes.SIM, Tes.SIKLUS, Tes.BEBAN,
            )
            urutan.forEachIndexed { i, t ->
                // Tes beban makan 45 detik dari total sekitar semenit, jadi porsinya di bilah maju juga besar.
                _keadaan.update { it.copy(maju = 0.4f * i / urutan.size) }
                tes(t)
            }
            kabar(t("Nunggu GPS", "Waiting for GPS"))
            gps.await()
            _keadaan.update { it.copy(sedang = null, maju = 1f) }
        }
    }

    /** Mengulang satu tes otomatis, dari layar mana pun. */
    fun ulangi(tes: Tes) {
        if (kerja?.isActive == true) return
        kerja = viewModelScope.launch {
            _keadaan.update { it.copy(hasil = it.hasil - tes, maju = 0f) }
            kerjaUlang = true
            try { tes(tes) } finally { kerjaUlang = false }
            _keadaan.update { it.copy(sedang = null, maju = 1f) }
        }
    }

    private suspend fun tes(tes: Tes) {
        fun kalauBoleh(izin: String, apa: String) =
            if (izin(izin)) null else Hasil(tes, Nilai.DILEWATI, t("Izin $apa belum dikasih.", "No $apa permission yet."))
        try {
            when (tes) {
                Tes.SPEK -> {
                    kabar(t("Cek RAM dan memori", "Checking RAM and storage"))
                    val id = keadaan.value.identitas ?: keadaan.first { it.identitas != null }.identitas!!
                    catat(nilaiSpek(id.ram, id.memori, keadaan.value.iklanRam, keadaan.value.iklanMemori))
                }
                Tes.BOOTLOADER -> { kabar(t("Cek chip keamanan", "Asking the security chip")); catatGabung(withContext(Dispatchers.IO) { Gembok.periksa() }) }
                Tes.SENSOR -> { kabar(t("Cek sensor gerak", "Checking motion sensors")); catat(gerak.sensor()) }
                Tes.GETAR -> { kabar(t("Getarin HP", "Vibrating the phone")); catat(gerak.getar()) }
                Tes.SUARA -> {
                    kabar(t("Bunyikan speaker, rekam lewat mikrofon", "Playing a sound and listening with the mic"))
                    catat(kalauBoleh(Manifest.permission.RECORD_AUDIO, t("mikrofon", "mic")) ?: suara.periksa())
                }
                Tes.KAMERA, Tes.SENTER -> {
                    val tolak = kalauBoleh(Manifest.permission.CAMERA, t("kamera", "camera"))
                    if (tolak != null) catat(tolak.copy(tes = Tes.KAMERA)) else {
                        val h = Kamera(getApplication()).periksa(::kabar)
                        _keadaan.update { it.copy(foto = h.foto) }
                        catat(h.kamera)
                        catat(h.senter)
                    }
                }
                Tes.WIFI -> { kabar(t("Cek Wi-Fi", "Checking Wi-Fi")); catat(jaringan.wifi()) }
                Tes.BLUETOOTH -> { kabar(t("Cek Bluetooth", "Checking Bluetooth")); catat(jaringan.bluetooth()) }
                Tes.NFC -> { kabar(t("Cek NFC", "Checking NFC")); catat(jaringan.nfc()) }
                Tes.SIM -> { kabar(t("Cek sinyal", "Checking signal")); catat(jaringan.sim()) }
                Tes.GPS -> { if (kerjaUlang) kabar(t("Cari satelit", "Looking for satellites")); catat(kalauBoleh(Manifest.permission.ACCESS_FINE_LOCATION, t("lokasi", "location")) ?: jaringan.gps()) }
                Tes.SIKLUS -> { kabar(t("Baca catatan baterai", "Reading battery records")); catatGabung(baterai.siklus()) }
                Tes.BEBAN -> {
                    kabar(t("Kebut prosesor, pantau baterai", "Stressing the processor, watching the battery"))
                    catatGabung(baterai.beban { p -> _keadaan.update { it.copy(maju = maxOf(it.maju, 0.4f + 0.6f * p)) } })
                }
                else -> Unit
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Hayolo", "tes $tes gagal", e)
            catatGabung(Hasil(tes, Nilai.TIDAK_TERBACA, t("Tesnya gagal jalan di HP ini.", "This test couldn’t run on this phone.")))
        }
    }

    fun mulaiPasang() = LayananPasang.mulai(getApplication())

    fun penjualMenolak() {
        LayananPasang.berhenti(getApplication())
        val pesan = t(
            "Penjualnya nggak mau riwayat HP-nya dibaca. Mending cari yang lain.",
            "The seller won’t let you read the phone’s history. Find another phone.",
        )
        catat(Hasil(Tes.AKSES, Nilai.BAHAYA, pesan))
        _keadaan.update { it.copy(langkah = Langkah.HASIL) }
    }

    /** Bukan salah penjual: Android-nya terlalu lama, atau sambungannya gagal terus. */
    fun lewatiRiwayat() {
        LayananPasang.berhenti(getApplication())
        catat(
            if (bisaRiwayat) Hasil(Tes.AKSES, Nilai.DILEWATI, t("Belum berhasil nyambung, jadi riwayatnya belum kebaca.", "Couldn’t connect, so the history wasn’t read."))
            else Hasil(Tes.AKSES, Nilai.TIDAK_TERBACA, t("Android di bawah 11 nggak bisa dibaca riwayatnya tanpa komputer.", "Below Android 11, history can’t be read without a computer.")),
        )
        _keadaan.update { it.copy(langkah = Langkah.DIPANDU) }
    }

    private fun bacaRiwayat() {
        if (membaca || keadaan.value.riwayatSelesai) return
        membaca = true
        val sebelumnya = kerja
        kerja = viewModelScope.launch {
            try {
                sebelumnya?.join()
                val hasil = riwayat.periksa(::kabar)
                hasil.forEach(::catatGabung)
                // Kalau nggak satu pun kebaca, sambungannya yang bermasalah.
                if (hasil.all { it.nilai == Nilai.TIDAK_TERBACA || it.tes == Tes.MEREK }) {
                    adb.putus()
                    adb.ubahTahap(TahapAdb.PUTUS) {
                        t(
                            "Sempat nyambung, tapi riwayatnya nggak kebaca. Matikan lalu nyalakan lagi Debugging nirkabel, terus ulangi.",
                            "Connected, but the history couldn’t be read. Turn Wireless debugging off and on, then try again.",
                        )
                    }
                    return@launch
                }
                if (keadaan.value.hasil[Tes.BEBAN]?.nilai == Nilai.TIDAK_TERBACA && riwayat.teganganLangsung() != null) {
                    kabar(t("Ngulang tes baterai pakai data langsung", "Redoing the battery test with live data"))
                    catatGabung(baterai.beban(beratMs = 20_000, ukur = { riwayat.teganganLangsung() }))
                }
                catat(Hasil(Tes.AKSES, Nilai.BAGUS, t("Penjualnya ngizinin, riwayatnya kebaca.", "The seller allowed it, and the history was read.")))
                _keadaan.update { it.copy(riwayatSelesai = true) }
            } finally {
                membaca = false
                _keadaan.update { it.copy(sedang = null) }
            }
        }
    }

    fun beresin() {
        if (kerja?.isActive == true) return
        kerja = viewModelScope.launch {
            LayananPasang.berhenti(getApplication())
            kabar(t("Balikin setelan HP", "Restoring the phone’s settings"))
            val beres = if (debugNirkabelNyala) riwayat.beresin(opsiDeveloperAwal) else true
            _keadaan.update { it.copy(sedang = null, beres = beres) }
        }
    }

    override fun onCleared() {
        LayananPasang.berhenti(getApplication())
    }
}
