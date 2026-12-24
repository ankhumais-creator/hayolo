# Hayolo

Aplikasi Android buat memeriksa HP bekas sebelum dibayar. Dipasang di HP yang mau dibeli, lalu kasih putusan: aman, tawar lagi, belum lengkap, atau jangan beli. Gratis, tanpa PC, tanpa akun.

Unduhan dan cara pakai: https://kodokapp.com/hayolo

## Yang dicek

- **Sendiri:** RAM dan memori, kunci sistem, baterai, speaker dan mik, getar, kamera, senter, sensor, SIM, Wi-Fi, Bluetooth, NFC, GPS
- **Riwayat:** restart dan macet, akun yang tertinggal, kunci cicilan atau kantor, kesehatan baterai
- **Bareng kamu:** layar, sentuhan, tombol, speaker telinga, sensor dekat, sidik jari, ngecas, bodi, IMEI

Hayolo nggak bisa mastiin layar atau baterai KW. Hasilnya bahan pertimbangan, bukan jaminan.

## Cara kerjanya

Riwayat dibaca lewat Debugging nirkabel di Android 11 ke atas. Hayolo menyambung ke ADB milik HP itu sendiri, menjalankan perintah baca, lalu menilai hasilnya di HP. Selesai dicek, Debugging nirkabelnya dimatikan lagi.

Kunci sistem dicek lewat key attestation. Rantai sertifikatnya dicocokkan dengan kunci root Google.

| Folder di `app/src/main/java/com/kodokapp/hayolo` | Isi |
|---|---|
| `periksa` | Aturan putusan dan pembaca hasil perintah, tanpa Android supaya gampang diuji |
| `otomatis` | Cek yang jalan sendiri |
| `adb` | Sambungan ke ADB dan daftar perintahnya |
| `layar` | Tampilan (Jetpack Compose), tes bareng, dan gambar laporan |

## Baru diuji di mana

POCO X6 Pro (Android 16) dan emulator Android 14. Di merek lain hasilnya bisa beda. Kalau ada yang aneh, buka issue atau kirim lewat https://kodokapp.com/saran, sebut merek dan tipe HP-nya.

## Bikin sendiri

Butuh JDK 17 dan Android SDK 37.

```
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

APK-nya ada di `app/build/outputs/apk/debug`. Tanda tangannya beda dari yang di kodokapp.com, jadi nggak bisa dipasang di atasnya.

Buat APK rilis, bikin `keystore.properties` berisi `storeFile`, `storePassword`, `keyAlias`, dan `keyPassword`.

## Data

Hasil pemeriksaan, foto, rekaman, lokasi, IMEI, dan akun nggak dikirim ke mana-mana. Yang dikirim ke api.kodokapp.com cuma hitungan tanpa identitas: pertama kali dipakai, dipakai hari itu dan bulan itu, dan masih dipakai setelah 7 hari, beserta merek HP, versi Android, dan versi aplikasi. Kodenya di `Hitung.kt`.

## Lisensi

GPL-3.0, lihat [LICENSE](LICENSE). Memakai [libadb-android](https://github.com/MuntashirAkon/libadb-android), Conscrypt, Bouncy Castle, AndroidX, serta huruf Londrina Solid dan Barlow (SIL OFL 1.1).

Pertanyaan: support@kodokapp.com
