package com.kodokapp.hayolo.layar

import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kodokapp.hayolo.Keadaan
import com.kodokapp.hayolo.Langkah
import com.kodokapp.hayolo.Pemeriksaan
import com.kodokapp.hayolo.periksa.Hasil
import com.kodokapp.hayolo.periksa.Nilai
import com.kodokapp.hayolo.periksa.Tes
import com.kodokapp.hayolo.t

private fun sudah(tes: Tes, keadaan: Keadaan, alur: Alur) =
    tes in alur.dijawab || (tes != Tes.KAMERA && tes != Tes.SENTER && tes in keadaan.hasil)

/** [selesai] mencatat hasilnya lalu pindah ke tes berikutnya; null = jawabannya nggak mengubah hasil lama. */
class Tesnya(val tes: Tes, val selesai: (Hasil?) -> Unit) {
    fun selesai(nilai: Nilai, isi: String) = selesai(Hasil(tes, nilai, isi))

    fun lewati() = selesai(Nilai.DILEWATI, t("Belum dites.", "Skipped."))
}

@Composable
fun LayarDipandu(vm: Pemeriksaan, keadaan: Keadaan, alur: Alur) {
    val fitur = LocalContext.current.packageManager
    val adaDekat = remember { vm.gerak.adaSensorDekat }
    val adaSidik = remember { fitur.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT) }
    val adaSenter = remember { fitur.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH) }
    fun daftarTes(k: Keadaan) = buildList {
        add(Tes.LAYAR)
        add(Tes.SENTUH)
        add(Tes.TOMBOL)
        add(Tes.TELINGA)
        if (adaDekat) add(Tes.DEKAT)
        if (adaSidik) add(Tes.SIDIK)
        if (k.foto.isNotEmpty()) add(Tes.KAMERA)
        if (adaSenter && (k.hasil[Tes.SENTER]?.nilai == Nilai.TIDAK_TERBACA || Tes.SENTER in alur.dijawab)) add(Tes.SENTER)
        add(Tes.CAS)
        add(Tes.FISIK)
        add(Tes.IMEI)
    }

    val daftar = daftarTes(keadaan)
    val aktif = alur.tesAktif?.takeIf { it in daftar }
    if (aktif != null) {
        BackHandler { alur.tesAktif = null }
        val tesnya = Tesnya(aktif) { hasil ->
            // Sentuhan atau efek yang telat dari tes yang sudah ditinggal diabaikan.
            if (alur.tesAktif == aktif) {
                // Urutan diambil sebelum dicatat, karena SENTER bisa hilang dari daftar begitu nilainya berubah.
                val urutan = daftarTes(vm.keadaan.value)
                hasil?.let(vm::catat)
                alur.dijawab += aktif
                val i = urutan.indexOf(aktif)
                alur.tesAktif = (urutan.drop(i + 1) + urutan.take(i)).firstOrNull { !sudah(it, vm.keadaan.value, alur) }
            }
        }
        key(aktif) {
            when (aktif) {
                Tes.LAYAR -> TesWarna(tesnya)
                Tes.SENTUH -> TesSentuh(tesnya)
                Tes.TOMBOL -> TesTombol(tesnya)
                Tes.TELINGA -> TesTelinga(tesnya, vm)
                Tes.DEKAT -> TesDekat(tesnya, vm)
                Tes.SIDIK -> TesSidik(tesnya)
                Tes.KAMERA -> TesKamera(tesnya, keadaan)
                Tes.SENTER -> TesSenter(tesnya)
                Tes.CAS -> TesCas(tesnya, vm)
                Tes.FISIK -> TesFisik(tesnya)
                Tes.IMEI -> TesImei(tesnya)
                else -> Unit
            }
        }
        return
    }

    val berikut = daftar.firstOrNull { !sudah(it, keadaan, alur) }
    Kerangka(bawah = {
        if (berikut == null) {
            TombolUtama(t("Lihat hasil", "See results")) { vm.ke(Langkah.HASIL) }
        } else {
            TombolUtama(if (daftar.any { sudah(it, keadaan, alur) }) t("Lanjut", "Next") else t("Mulai", "Start")) { alur.tesAktif = berikut }
            TombolTeks(t("Lihat hasil sekarang", "See results now")) { vm.ke(Langkah.HASIL) }
        }
    }) {
        Judul(t("Tes langsung", "Guided tests"))
        for (tes in daftar) {
            val hasil = keadaan.hasil[tes]?.takeIf { sudah(tes, keadaan, alur) }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).background(Color.White, Sudut)
                    .clickable { alur.tesAktif = tes }.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasil != null) Tanda(hasil.nilai) else Box(Modifier.size(28.dp).border(2.dp, AbuTanda, Sudut))
                Text(tes.judul, Modifier.weight(1f), style = GayaTebal)
            }
        }
    }
}
