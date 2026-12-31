# Dasbor TV keluarga

Dua aplikasi Android yang mengubah Android TV menjadi papan keluarga:

- **Aplikasi TV** menampilkan foto, jam, Google Calendar, tugas, dan pengingat.
- **Aplikasi tablet** dipakai untuk mengisinya. Tablet tidak perlu selalu menyala.

Keduanya berhubungan langsung lewat Wi-Fi rumah, tanpa server dan tanpa membuat akun. Aplikasi TV dibuat ringan supaya lancar di TV dengan RAM 1 GB.

Dibuat dan dicoba pada TV TCL C06 (Android 11, 1280 x 720) dan Xiaomi Pad 6 (Android 14). Perangkat lain belum dicoba.

**Isi:** [Fitur](#fitur) · [Yang dibutuhkan](#yang-dibutuhkan) · [Instalasi](#instalasi) · [Penggunaan](#penggunaan) · [Memperbarui dan menghapus](#memperbarui-dan-menghapus) · [Kalau ada masalah](#kalau-ada-masalah) · [Privasi](#privasi) · [Untuk pengembang](#untuk-pengembang) · [Lisensi](#lisensi)

## Fitur

| Fitur | Keterangan |
|---|---|
| Dasbor | Foto, jam, acara berikutnya, agenda, tugas, dan pengingat dalam satu layar |
| Minggu ini | Acara sepekan dari Google Calendar |
| Bingkai foto | Tiga gaya: layar penuh, bingkai kayu, dan kolase. Foto berganti tiap menit |
| Tema | Dua rupa untuk Dasbor dan Minggu ini: Album dan Kalender sobek. Dipilih dari tablet |
| Siang dan malam | Dasbor dan Minggu ini berwarna terang di siang hari, dan menjadi gelap sendiri pukul 18.00 sampai 06.00 WIB |
| Pengingat | Muncul 10 detik dengan satu nada pendek, lalu menutup sendiri. Juga tampil di atas aplikasi lain, misalnya YouTube |
| CCTV | Kamera di Wi-Fi rumah tampil langsung di TV, satu atau dua sekaligus, tanpa suara. Lihat [batasannya](#cctv) |
| Remote | Berpindah halaman dan kamera dengan tombol panah. Semuanya juga bisa dari tablet |
| Screensaver | Bingkai foto keluarga bisa dipakai sebagai screensaver TV |

## Yang dibutuhkan

- **TV:** Android TV atau Google TV dengan Android 8.0 atau lebih baru.
- **Tablet:** Android 9 atau lebih baru.
- **Wi-Fi:** TV, tablet, dan komputer berada di jaringan yang sama.
- **Komputer** untuk memasang aplikasi, dengan:
  - [Android Studio](https://developer.android.com/studio), yang sudah membawa Java;
  - Android SDK Platform 36, dipasang lewat **SDK Manager** di Android Studio;
  - `adb`. Di Mac: `brew install android-platform-tools`.

Contoh perintah di bawah ditulis untuk Mac. Di Linux, sesuaikan letak Java dan Android SDK. Di Windows, pakai `gradlew.bat` dan jalankan perintah `adb` secara manual, karena skrip di `skrip/` memerlukan `sh`.

## Instalasi

Belum ada APK siap unduh, jadi aplikasinya dibangun dulu di komputer.

### 1. Ambil dan bangun aplikasinya

```bash
git clone https://github.com/digimoblife/dashboard-tv.git
cd dashboard-tv
```

Beri tahu letak Java dan Android SDK. Kalau proyek ini sudah pernah dibuka di Android Studio, `local.properties` sudah dibuat otomatis dan baris kedua boleh dilewati.

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties
```

Bangun kedua aplikasi. Yang pertama kali butuh internet dan bisa memakan beberapa menit:

```bash
./gradlew :tv:assembleRelease :tablet:assembleRelease
```

Hasilnya:

- `tv/build/outputs/apk/release/tv-release.apk`
- `tablet/build/outputs/apk/release/tablet-release.apk`

### 2. Pasang di TV

Nama menu bisa sedikit berbeda di tiap merek.

1. Di TV, buka **Setelan > Preferensi perangkat > Tentang**, lalu tekan OK tujuh kali pada **Versi build** sampai mode pengembang aktif.
2. Buka **Opsi pengembang**, lalu nyalakan **Debugging USB** (di sebagian TV: **Debugging jaringan**).
3. Catat alamat IP TV di **Setelan > Jaringan & Internet**, misalnya `192.168.0.10`.
4. Di komputer, jalankan perintah ini dengan alamat TV Anda:

   ```bash
   TV=192.168.0.10 skrip/pasang-tv.sh
   ```

5. Saat pertama kali tersambung, TV menanyakan izin debugging. Pilih **Selalu izinkan**. Kalau skripnya sudah berhenti karena menunggu izin itu, jalankan sekali lagi.

Skrip itu juga memberi izin "tampil di atas aplikasi lain", supaya pengingat terlihat saat menonton YouTube.

<details>
<summary>Cara manual tanpa skrip</summary>

```bash
adb connect 192.168.0.10:5555
adb -s 192.168.0.10:5555 install -r tv/build/outputs/apk/release/tv-release.apk
adb -s 192.168.0.10:5555 shell appops set id.rumah.dasbor.tv SYSTEM_ALERT_WINDOW allow
```

</details>

### 3. Pasang di tablet

1. Di tablet, buka **Setelan > Tentang tablet**, lalu ketuk **Nomor build** tujuh kali. Di Xiaomi, ketuk **Versi OS**.
2. Buka **Opsi pengembang**, lalu nyalakan **Debugging USB**. Di Xiaomi, nyalakan juga **Instal melalui USB**.
3. Sambungkan tablet ke komputer dengan kabel USB, lalu setujui izin yang muncul di tablet.
4. Di komputer, jalankan:

   ```bash
   skrip/pasang-tablet.sh
   ```

   Cara manualnya: `adb -d install -r tablet/build/outputs/apk/release/tablet-release.apk`

### 4. Hubungkan tablet dengan TV

Cukup sekali.

1. Buka aplikasi **Dasbor** di TV. Tanpa remote, aplikasinya bisa dibuka dari komputer:

   ```bash
   TV=192.168.0.10 skrip/pasang-tv.sh --buka
   ```

2. Buka aplikasi **Dasbor** di tablet, lalu ketuk **Hubungkan**.
3. Pilih TV Anda. Kalau tidak ditemukan, pilih **Ketik alamat TV** dan isi alamat yang tertulis di layar TV.
4. Ketik empat angka yang muncul di TV. Kode berlaku 5 menit.

## Penggunaan

Semua diisi dari tablet, dan perubahannya langsung tampil di TV selama Dasbor terbuka di sana. Kalau TV sedang mati atau membuka aplikasi lain, tablet menyimpan perubahan dan mencoba mengirimnya lagi tiap 15 menit.

### Memilih tampilan TV

Di bagian atas aplikasi tablet, pada **Yang tampil di TV**, pilih **Dasbor**, **Minggu ini**, **Bingkai foto**, atau **CCTV**.

Dengan remote TV:

| Tombol | Yang terjadi |
|---|---|
| Kanan, Kiri | Berpindah halaman |
| Atas, Bawah | Berganti kamera, di halaman CCTV |
| Kembali | Kembali ke Dasbor. Kalau sudah di Dasbor, keluar dari aplikasi |
| OK, Kembali | Menjawab pengingat, selama pengingatnya tampil |

Untuk mengganti rupanya, ketuk **Tema**, lalu pilih **Album** atau **Kalender sobek**. TV langsung berganti, jadi keduanya bisa dibandingkan sebelum menutup jendelanya. Tema berlaku untuk Dasbor dan Minggu ini.

### Tugas

- **Menambah:** buka tab **Tugas**, ketik tugasnya, lalu ketuk **Tambah**.
- **Menyelesaikan:** centang tugasnya. Tugas itu tampil dicoret di TV sampai hari itu berakhir.
- **Menghapus:** ketuk **Hapus** di tablet.

### Pengingat

1. Buka tab **Pengingat**, lalu tulis isinya, misalnya "minum obat".
2. Ketuk jamnya untuk mengubah waktu, lalu pilih **Sekali**, **Setiap hari**, atau **Senin–Jumat**.
3. Ketuk **Tambah**.

Untuk mengubah atau menghapus, ketuk pengingatnya di daftar. **Coba di TV** menampilkan contohnya saat itu juga, dan **Aktif** mematikannya sementara.

Saat pengingat muncul di TV:

- Ia menutup sendiri setelah 10 detik, jadi remote tidak wajib.
- **OK** menandainya selesai, dan **Kembali** menundanya 10 menit.
- Kalau layar TV mati, pengingat tidak menyalakan TV. Ia tetap muncul kalau layar dinyalakan dalam 15 menit; lewat dari itu pengingat dilewatkan.

Pengingat **baru** hanya sampai ke TV selama Dasbor terbuka di sana. Setelah tersimpan di TV, pengingat tetap muncul walau TV sedang membuka aplikasi lain.

### Foto

1. Buka tab **Foto**, ketuk **Tambah foto**, lalu pilih satu atau beberapa foto.
2. Pilih gaya: **Layar penuh**, **Bingkai kayu**, atau **Kolase**.
3. Ketuk sebuah foto untuk memberi keterangan, menampilkannya sekarang, atau menghapusnya dari Dasbor.

Di **Dasbor**, foto selalu tampil utuh seperti foto cetak. Di **Bingkai foto**, foto landscape dibuat memenuhi layar, jadi sebagian kecil tepinya bisa terpotong; foto tegak dan panorama tampil utuh, kecuali di dalam kolase. Paling banyak 300 foto. Yang disalin adalah versi kecil seukuran layar TV; foto asli di galeri tidak berubah.

### Google Calendar

Dasbor hanya membaca kalender. Acara tetap ditambahkan lewat Google Calendar.

1. Buka setelan [Google Calendar](https://calendar.google.com/calendar/r/settings) di peramban, bukan di aplikasinya. Lebih mudah lewat komputer.
2. Di sebelah kiri, pilih kalender yang ingin ditampilkan, lalu **Integrasikan kalender**.
3. Salin **Alamat rahasia dalam format iCal**.
4. Di tablet, buka tab **Kalender**, ketuk **Sambungkan**, lalu tempel alamatnya.

Ulangi untuk setiap kalender. Untuk hari libur nasional, ketuk **Tambahkan hari libur Indonesia**. TV memeriksa kalender tiap 15 menit, jadi acara baru tidak langsung muncul.

> [!WARNING]
> Alamat rahasia itu seperti kunci: siapa pun yang memilikinya bisa membaca kalender Anda. Jangan kirim ke orang lain dan jangan tulis di repo ini. Kalau telanjur tersebar, setel ulang alamatnya dari halaman setelan yang sama, lalu sambungkan lagi.

### CCTV

1. Di tablet, buka tab **CCTV**, isi **Nama pengguna** dan **Kata sandi** kamera, lalu ketuk **Simpan dan periksa**. Cukup sekali.
2. Ketuk **Tampilkan** pada kamera yang ingin dilihat. **Tutup** mengembalikan TV ke Dasbor.
3. Di **Kembali ke Dasbor otomatis**, pilih 5 menit, 30 menit, atau tetap tampil.

Halaman CCTV selalu dibuka dengan Ruang Tamu. Kamar Bayi hanya tampil kalau dipilih, karena terlihat oleh siapa pun di depan TV.

> [!NOTE]
> Bagian ini dibuat untuk dua kamera tertentu. Yang didukung hanya kamera dengan alamat video RTSP `/<kode>/live/channel1` berformat H.264, seperti sebagian kamera berbasis Tuya. Nama dan alamat IP kameranya diubah di `inti/src/main/java/id/rumah/dasbor/inti/Cctv.java`, lalu kedua aplikasi dibangun ulang.

### Screensaver TV (pilihan)

Buka **Setelan > Preferensi perangkat > Screensaver** di TV, lalu pilih **Bingkai foto keluarga**. Kalau menunya tidak ada, atau remote tidak tersedia, jalankan dari komputer:

```bash
adb -s 192.168.0.10:5555 shell settings put secure screensaver_components id.rumah.dasbor.tv/.BingkaiDream
```

Bagian ini baru dicoba di emulator, belum di TV asli.

## Memperbarui dan menghapus

**Memperbarui:** ambil kode terbaru, bangun, lalu jalankan lagi kedua skrip. Isi Dasbor tidak hilang.

```bash
git pull
./gradlew :tv:assembleRelease :tablet:assembleRelease
```

Selalu perbarui dari komputer yang sama. Aplikasi ditandatangani dengan kunci debug di komputer itu (`~/.android/debug.keystore`), dan Android menolak pembaruan dengan kunci yang berbeda. Kalau terpaksa memakai komputer lain, salin berkas kunci itu, atau hapus dulu aplikasinya.

**Menghapus** (semua isinya ikut terhapus):

```bash
adb -s 192.168.0.10:5555 uninstall id.rumah.dasbor.tv
adb -d uninstall id.rumah.dasbor.tablet
```

## Kalau ada masalah

| Masalah | Yang bisa dicoba |
|---|---|
| Tablet tidak menemukan TV | Pastikan Dasbor sedang terbuka di TV dan keduanya memakai Wi-Fi yang sama, bukan jaringan tamu. Lalu coba **Ketik alamat TV** |
| `adb connect` gagal | Periksa alamat IP TV, karena bisa berubah setelah router dinyalakan ulang. Pastikan debugging masih aktif |
| `INSTALL_FAILED_USER_RESTRICTED` di Xiaomi | Nyalakan **Instal melalui USB** di Opsi pengembang |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | Versi lama dipasang dari komputer lain. Lihat [Memperbarui dan menghapus](#memperbarui-dan-menghapus) |
| `SDK location not found` | Buat `local.properties` seperti pada langkah 1 |
| Skrip gagal dengan pesan tentang `offline` | Jalankan `./gradlew :tv:assembleRelease :tablet:assembleRelease` sekali dengan internet, lalu ulangi skripnya |
| Pengingat tidak muncul di atas aplikasi lain | Jalankan lagi `skrip/pasang-tv.sh`, atau perintah `appops` pada cara manual |
| Pengingat baru tidak muncul | Buka Dasbor di TV sebentar supaya pengingatnya terkirim |
| "Kamera tidak menjawab" | Pastikan kamera menyala dan memakai Wi-Fi yang sama. Kalau alamat IP-nya berubah, tetapkan alamatnya di router atau ubah di `Cctv.java`. TV mencoba lagi sendiri |
| "Kamera menolak kata sandinya" | Isi ulang di tab **CCTV** di tablet. Huruf besar dan kecil dibedakan |
| Acara lama masih tampil | TV mungkin tidak tersambung internet. Setelah dua jam, TV menampilkan kapan kalender terakhir dicek |

Zona waktu aplikasi selalu Asia/Jakarta (WIB), apa pun setelan TV. Untuk zona lain, ubah `Kalender.ZONA` di `inti/`.

## Privasi

- Tugas, pengingat, dan foto hanya berpindah antara tablet dan TV di Wi-Fi rumah, dalam keadaan tersandi (AES-256-GCM).
- Satu-satunya layanan luar yang dihubungi adalah Google Calendar, dan hanya kalau Anda menyambungkannya.
- Alamat iCal disimpan hanya di penyimpanan aplikasi tablet dan TV.
- Video kamera berjalan langsung dari kamera ke TV, tidak direkam, dan tidak lewat tablet atau internet. Di antara kamera dan TV, videonya tidak disandikan, karena kameranya tidak mendukungnya.
- Nama pengguna dan kata sandi kamera disimpan hanya di penyimpanan aplikasi tablet dan TV.
- Tablet hanya melihat foto yang Anda pilih, bukan seluruh galeri.

Kode empat angka cukup untuk Wi-Fi rumah, tetapi tidak menahan penyerang yang sudah menguasai jaringan tepat saat tablet dan TV dihubungkan. Matikan debugging di TV setelah selesai memasang kalau tidak dipakai lagi.

## Untuk pengembang

| Folder | Isi |
|---|---|
| `tv/` | Aplikasi TV |
| `tablet/` | Aplikasi tablet |
| `inti/` | Kode bersama tanpa kelas Android: penggabungan data, sambungan tersandi, pembaca kalender, sambungan kamera, dan ujinya |
| `skrip/` | Skrip pemasangan, dan kamera tiruan untuk menguji CCTV |
| `docs/` | [Rencana, status, dan keputusan desain](docs/rencana.md) |
| `prototipe/` | Rancangan awal tampilan |
| `founder/` | Penilaian ide di awal proyek |

Ditulis dengan Java 17 tanpa AndroidX atau pustaka lain, supaya tetap ringan.

```bash
./gradlew :inti:test
```

Untuk mencoba pengingat di TV tanpa tablet, tutup Dasbor di TV lalu jalankan:

```bash
adb -s 192.168.0.10:5555 shell am broadcast -a id.rumah.dasbor.tv.COBA -n id.rumah.dasbor.tv/.Alarm
```

## Lisensi

Huruf [Plus Jakarta Sans](https://github.com/tokotype/PlusJakartaSans) memakai [SIL Open Font License 1.1](docs/lisensi-huruf.txt). Kode proyek ini belum diberi lisensi sumber terbuka.
