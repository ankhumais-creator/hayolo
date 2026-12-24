package com.kodokapp.hayolo.periksa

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

enum class Kelompok(val judul: String) {
    KEASLIAN("Keaslian"),
    BATERAI("Baterai"),
    RIWAYAT("Riwayat"),
    BADAN("Layar dan bodi"),
    KOMPONEN("Komponen"),
    JARINGAN("Sinyal dan jaringan"),
}

/** [penting]: tanpa hasil yang jelas dari tes ini, putusannya nggak boleh "Aman". */
enum class Tes(val judul: String, val kelompok: Kelompok, val penting: Boolean) {
    SPEK("RAM dan memori", Kelompok.KEASLIAN, true),
    MEREK("Merek dan model", Kelompok.KEASLIAN, false),
    BOOTLOADER("Kunci sistem", Kelompok.KEASLIAN, true),
    IMEI("IMEI", Kelompok.KEASLIAN, true),
    KREDIT("Kunci cicilan atau kantor", Kelompok.KEASLIAN, true),

    BEBAN("Tahan beban", Kelompok.BATERAI, true),
    KESEHATAN("Kesehatan baterai", Kelompok.BATERAI, false),
    SIKLUS("Jumlah siklus cas", Kelompok.BATERAI, false),
    CAS("Ngecas", Kelompok.BATERAI, true),

    AKSES("Izin baca riwayat", Kelompok.RIWAYAT, true),
    RESTART("Restart dan macet", Kelompok.RIWAYAT, true),
    AKUN("Akun penjual", Kelompok.RIWAYAT, true),

    LAYAR("Warna layar", Kelompok.BADAN, true),
    SENTUH("Layar sentuh", Kelompok.BADAN, true),
    TOMBOL("Tombol", Kelompok.BADAN, true),
    FISIK("Kondisi bodi", Kelompok.BADAN, true),

    SUARA("Speaker dan mik", Kelompok.KOMPONEN, true),
    TELINGA("Speaker telinga", Kelompok.KOMPONEN, true),
    GETAR("Getar", Kelompok.KOMPONEN, false),
    KAMERA("Kamera", Kelompok.KOMPONEN, true),
    SENTER("Senter", Kelompok.KOMPONEN, false),
    SENSOR("Sensor gerak", Kelompok.KOMPONEN, true),
    DEKAT("Sensor dekat", Kelompok.KOMPONEN, false),
    SIDIK("Sidik jari", Kelompok.KOMPONEN, false),

    SIM("Kartu SIM dan sinyal", Kelompok.JARINGAN, true),
    WIFI("Wi-Fi", Kelompok.JARINGAN, true),
    BLUETOOTH("Bluetooth", Kelompok.JARINGAN, false),
    NFC("NFC", Kelompok.JARINGAN, false),
    GPS("GPS", Kelompok.JARINGAN, false),
}
