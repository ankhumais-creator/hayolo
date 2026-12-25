# Hayolo

[Bahasa Indonesia](#bahasa-indonesia)

An Android app that checks a used phone before you pay for it. Install it on the phone you want to buy and it gives you a verdict: looks good, haggle, not finished, or don’t buy. Free, no PC, no account, in English and Indonesian.

Download and how to use it: https://kodokapp.com/en/hayolo

## What it checks

- **On its own:** RAM and storage, system integrity, battery, speaker and mic, vibration, cameras, flashlight, sensors, SIM, Wi-Fi, Bluetooth, NFC, GPS
- **History:** restarts and crashes, leftover accounts, finance or company locks, battery health
- **With your help:** screen, touch, buttons, earpiece, proximity sensor, fingerprint, charging, body, IMEI

Hayolo can’t tell whether the screen or battery is a cheap replacement. Use the result as one input, not a guarantee.

## How it works

History is read over Wireless debugging on Android 11 and up. Hayolo connects to the phone’s own ADB, runs read commands, and scores the results on the phone. When it’s done, Wireless debugging is turned off again.

System integrity is checked with key attestation. The certificate chain is matched against Google’s root keys.

| Folder in `app/src/main/java/com/kodokapp/hayolo` | What’s in it |
|---|---|
| `periksa` | Verdict rules and command output parsers, free of Android code so they’re easy to test |
| `otomatis` | Checks that run on their own |
| `adb` | The ADB connection and its list of commands |
| `layar` | Screens (Jetpack Compose), guided tests, and the report image |

Text in both languages sits side by side in the code, as `t("Indonesian", "English")`.

## Where it’s been tested

POCO X6 Pro (Android 16) and an Android 14 emulator. Other brands may behave differently. If something looks off, open an issue or write to https://kodokapp.com/en/feedback with the phone’s brand and model.

## Build it yourself

You need JDK 17 and Android SDK 37.

```
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

The APK ends up in `app/build/outputs/apk/debug`. It’s signed differently from the one on kodokapp.com, so it can’t be installed over it.

For a release APK, create `keystore.properties` with `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`.

## Data

Check results, photos, recordings, location, IMEI, and accounts are never sent anywhere. The only thing sent to api.kodokapp.com is an anonymous count: first use, used that day and that month, and still used after 7 days, along with the phone brand, Android version, and app version. The code is in `Hitung.kt`.

## License

GPL-3.0, see [LICENSE](LICENSE). Uses [libadb-android](https://github.com/MuntashirAkon/libadb-android), Conscrypt, Bouncy Castle, AndroidX, and the Londrina Solid and Barlow fonts (SIL OFL 1.1).

Questions: support@kodokapp.com

## Bahasa Indonesia

Aplikasi Android buat memeriksa HP bekas sebelum dibayar. Dipasang di HP yang mau dibeli, lalu ketahuan hasilnya: aman, tawar lagi, belum lengkap, atau jangan beli. Gratis, tanpa PC, tanpa akun, dalam bahasa Indonesia dan Inggris.

Unduhan dan cara pakai: https://kodokapp.com/hayolo

### Yang dicek

- **Sendiri:** RAM dan memori, keaslian sistem, baterai, speaker dan mikrofon, getar, kamera, senter, sensor, SIM, Wi-Fi, Bluetooth, NFC, GPS
- **Riwayat:** restart dan macet, akun yang tertinggal, kunci cicilan atau kantor, kesehatan baterai
- **Bareng kamu:** layar, sentuhan, tombol, speaker telinga, sensor dekat, sidik jari, ngecas, bodi, IMEI

Hayolo nggak bisa mastiin layar atau baterai KW. Hasilnya bahan pertimbangan, bukan jaminan.

### Cara kerjanya

Riwayat dibaca lewat Debugging nirkabel di Android 11 ke atas. Hayolo menyambung ke ADB milik HP itu sendiri, menjalankan perintah baca, lalu menilai hasilnya di HP. Selesai dicek, Debugging nirkabelnya dimatikan lagi.

Keaslian sistem dicek lewat key attestation. Rantai sertifikatnya dicocokkan dengan kunci root Google.

| Folder di `app/src/main/java/com/kodokapp/hayolo` | Isi |
|---|---|
| `periksa` | Aturan kesimpulan dan pembaca hasil perintah, tanpa Android supaya gampang diuji |
| `otomatis` | Cek yang jalan sendiri |
| `adb` | Sambungan ke ADB dan daftar perintahnya |
| `layar` | Tampilan (Jetpack Compose), tes langsung, dan gambar laporan |

Teks dua bahasanya ditulis bersebelahan di kode, `t("Indonesia", "Inggris")`.

### Baru diuji di mana

POCO X6 Pro (Android 16) dan emulator Android 14. Di merek lain hasilnya bisa beda. Kalau ada yang aneh, buka issue atau kirim lewat https://kodokapp.com/saran, sebut merek dan tipe HP-nya.

### Bikin sendiri

Butuh JDK 17 dan Android SDK 37.

```
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

APK-nya ada di `app/build/outputs/apk/debug`. Tanda tangannya beda dari yang di kodokapp.com, jadi nggak bisa dipasang di atasnya.

Buat APK rilis, bikin `keystore.properties` berisi `storeFile`, `storePassword`, `keyAlias`, dan `keyPassword`.

### Data

Hasil pemeriksaan, foto, rekaman, lokasi, IMEI, dan akun nggak dikirim ke mana-mana. Yang dikirim ke api.kodokapp.com cuma hitungan tanpa identitas: pertama kali dipakai, dipakai hari itu dan bulan itu, dan masih dipakai setelah 7 hari, beserta merek HP, versi Android, dan versi aplikasi. Kodenya di `Hitung.kt`.

### Lisensi

GPL-3.0, lihat [LICENSE](LICENSE). Memakai [libadb-android](https://github.com/MuntashirAkon/libadb-android), Conscrypt, Bouncy Castle, AndroidX, serta huruf Londrina Solid dan Barlow (SIL OFL 1.1).

Pertanyaan: support@kodokapp.com
