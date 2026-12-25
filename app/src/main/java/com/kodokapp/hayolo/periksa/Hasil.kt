package com.kodokapp.hayolo.periksa

import com.kodokapp.hayolo.t

enum class Nilai {
    BAGUS,

    /** Ada kekurangan: bahan buat nawar. */
    CATATAN,

    /** Alasan buat batal beli. */
    BAHAYA,

    /** HP atau Android-nya nggak ngasih datanya. Bukan bagus, bukan jelek. */
    TIDAK_TERBACA,

    /** Belum dites, atau pemakainya melewati tesnya. */
    DILEWATI,
}

/** Satu baris hasil. [isi] ditampilkan apa adanya ke pengguna. */
data class Hasil(
    val tes: Tes,
    val nilai: Nilai,
    val isi: String,
    /** Yang harus dibereskan penjual sebelum dibayar. */
    val sebelumBayar: String? = null,
) {
    /** Cap yang ditampilkan. Yang harus dibereskan dulu nggak dicap bagus, walau bukan bahan nawar. */
    val cap get() = if (nilai == Nilai.BAGUS && sebelumBayar != null) Nilai.CATATAN else nilai
}

enum class Kelompok(private val teks: () -> String) {
    KEASLIAN({ t("Keaslian", "Authenticity") }),
    BATERAI({ t("Baterai", "Battery") }),
    RIWAYAT({ t("Riwayat", "History") }),
    BADAN({ t("Layar dan bodi", "Screen and body") }),
    KOMPONEN({ t("Komponen", "Hardware") }),
    JARINGAN({ t("Sinyal dan jaringan", "Signal and network") });

    val judul get() = teks()
}

/** [penting]: tanpa hasil yang jelas dari tes ini, putusannya nggak boleh "Aman". */
enum class Tes(private val teks: () -> String, val kelompok: Kelompok, val penting: Boolean) {
    SPEK({ t("RAM dan memori", "RAM and storage") }, Kelompok.KEASLIAN, true),
    MEREK({ t("Merek dan model", "Brand and model") }, Kelompok.KEASLIAN, false),
    BOOTLOADER({ t("Keaslian sistem", "System integrity") }, Kelompok.KEASLIAN, true),
    IMEI({ "IMEI" }, Kelompok.KEASLIAN, true),
    KREDIT({ t("Kunci cicilan atau kantor", "Finance or company lock") }, Kelompok.KEASLIAN, true),

    BEBAN({ "Stress test" }, Kelompok.BATERAI, true),
    KESEHATAN({ t("Kesehatan baterai", "Battery health") }, Kelompok.BATERAI, false),
    SIKLUS({ t("Jumlah siklus cas", "Charge cycles") }, Kelompok.BATERAI, false),
    CAS({ t("Ngecas", "Charging") }, Kelompok.BATERAI, true),

    AKSES({ t("Izin baca riwayat", "Permission to read history") }, Kelompok.RIWAYAT, true),
    RESTART({ t("Restart dan macet", "Restarts and freezes") }, Kelompok.RIWAYAT, true),
    AKUN({ t("Akun penjual", "Seller’s account") }, Kelompok.RIWAYAT, true),

    LAYAR({ t("Warna layar", "Screen colors") }, Kelompok.BADAN, true),
    SENTUH({ t("Layar sentuh", "Touchscreen") }, Kelompok.BADAN, true),
    TOMBOL({ t("Tombol", "Buttons") }, Kelompok.BADAN, true),
    FISIK({ t("Kondisi bodi", "Body condition") }, Kelompok.BADAN, true),

    SUARA({ t("Speaker dan mikrofon", "Speaker and mic") }, Kelompok.KOMPONEN, true),
    TELINGA({ t("Speaker telinga", "Earpiece") }, Kelompok.KOMPONEN, true),
    GETAR({ t("Getar", "Vibration") }, Kelompok.KOMPONEN, false),
    KAMERA({ t("Kamera", "Camera") }, Kelompok.KOMPONEN, true),
    SENTER({ t("Senter", "Flashlight") }, Kelompok.KOMPONEN, false),
    SENSOR({ t("Sensor gerak", "Motion sensors") }, Kelompok.KOMPONEN, true),
    DEKAT({ t("Sensor dekat", "Proximity sensor") }, Kelompok.KOMPONEN, false),
    SIDIK({ t("Sidik jari", "Fingerprint") }, Kelompok.KOMPONEN, false),

    SIM({ t("Kartu SIM dan sinyal", "SIM and signal") }, Kelompok.JARINGAN, true),
    WIFI({ "Wi-Fi" }, Kelompok.JARINGAN, true),
    BLUETOOTH({ "Bluetooth" }, Kelompok.JARINGAN, false),
    NFC({ "NFC" }, Kelompok.JARINGAN, false),
    GPS({ "GPS" }, Kelompok.JARINGAN, false);

    val judul get() = teks()
}
