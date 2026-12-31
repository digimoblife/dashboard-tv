# Dasbor TV keluarga

Proyek pribadi, tidak dijual: lewati `founder-board`. Balas dalam bahasa Indonesia. Teks aplikasi, nama kelas, dan komentar juga berbahasa Indonesia.
Baca `docs/rencana.md` untuk tahap, keputusan desain, dan cara kedua aplikasi berhubungan. Perbarui statusnya setiap tahap selesai.

## Perintah

- `export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"` sebelum `./gradlew`.
- Uji: `./gradlew --offline :inti:test`. Bangun: `./gradlew --offline :tv:assembleRelease :tablet:assembleRelease`.
- Semua alat build sudah tersimpan di Mac ini, jadi `--offline` cukup. Plugin Kotlin di `build.gradle.kts` ada hanya untuk itu.
- Pasang: `skrip/pasang-tv.sh`, `skrip/pasang-tablet.sh`.

## Aturan kode

- Java 17 tanpa AndroidX atau pustaka lain, supaya ringan. minSdk TV 26, tablet 28, targetSdk 36.
- `inti/` tidak boleh memakai kelas Android. `org.json` di sana hanya untuk kompilasi dan uji; di perangkat dipakai milik sistem.
- Layar TV digambar di satu `View` (`LayarDasbor`) pada kanvas 1280 x 720. Teks terkecil 22. Foto disusun `Pelukis` di utas belakang: di layar utama foto tampil utuh sebagai cetakan; pada Bingkai foto, foto lebar memenuhi bidangnya (`Album.penuh`). Warna layar utama dan Minggu ini diambil dari `Suasana` (tema album) atau `Sobek.Warna` (tema Kalender sobek), masing-masing siang dan malam, jangan ditulis langsung.
- Tema baru: tambah di `Tema`, tulis kelas gambarnya di TV, dan tambah pilihannya di `PilihTema`. Yang diam dan berbayang masuk gambar latar (`Pelukis`), bukan digambar di `onDraw`.
- Aplikasi ditandatangani dengan kunci debug Mac ini (`~/.android/debug.keystore`). Kalau kunci itu hilang, aplikasi harus dihapus dulu sebelum memasang versi baru.
- Halaman CCTV: videonya di belakang (`Video`), tulisannya di `LayarCctv`. Bidang video tidak boleh dicat selama kameranya hidup, dan harus ditutup selama tidak hidup. Memakai warna `Suasana` untuk tema apa pun.
- Halaman, kamera, dan batas waktunya diatur `Halaman` dan `Cctv` di `inti/`, supaya TV dan tablet selalu sepakat. Kamar Bayi tidak boleh muncul sendiri.

## TV

- TCL C06, Android 11, 32-bit, RAM 1 GB, layar 1280 x 720, `adb connect 192.168.0.159:5555`.
- Zona waktu sistemnya GMT, jadi selalu pakai `Asia/Jakarta` secara eksplisit.
- Remote TV hilang: fitur penting harus bisa dipakai tanpa remote.
- Sebelum membuka aplikasi lewat adb, cek apakah TV sedang memutar sesuatu, dan tanya dulu kalau ya.

## Tablet

- Xiaomi Pad 6, Android 14 (HyperOS 2), `adb -d`. Butuh "Instal melalui USB" aktif di Opsi pengembang.

## Uji dengan emulator

Jalankan AVD `Pixel_9a` dua kali dengan `-read-only` (port 5554 sebagai TV, 5560 sebagai tablet), lalu `adb -s emulator-5554 forward tcp:8766 tcp:8766`. Di aplikasi tablet ketik alamat `10.0.2.2`.

CCTV diuji dengan kamera tiruan: `skrip/kamera-palsu.py` (nama `uji`, kata sandi `uji-kamera`). Isi dulu `atur.alamatTamu` dan `atur.alamatBayi` dengan `10.0.2.2:5543` di data **kedua** emulator sebelum membuka aplikasinya; tanpa itu yang dihubungi kamera asli di rumah.

## Rahasia

Alamat iCal Google Calendar serta nama pengguna dan kata sandi kamera adalah rahasia. Jangan ditulis di repo, log, atau chat. Alamat video kamera juga, karena dibuat dari kata sandinya.
