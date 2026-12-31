# Rencana

Prototipe desain: https://claude.ai/artifact/JyATL8LiRfsLo5DEiWrku5

| Tahap | Isi | Status |
|---|---|---|
| 1 | Tampilan TV, tugas, sambungan ke tablet | Selesai, teruji di TV dan Xiaomi Pad 6 |
| 2 | Foto keluarga, gaya bingkai (penuh, bingkai kayu, kolase), screensaver | Selesai, foto asli sudah tampil di TV (memori 45 sampai 48 MB). Pergantian foto dan kolase dengan foto asli belum diukur; screensaver belum diaktifkan di TV |
| 3 | Google Calendar lewat alamat rahasia iCal, tampilan Minggu ini | Selesai, kalender sudah tampil di TV |
| 4 | Pengingat, juga di atas aplikasi lain, lalu uji memori dan kelancaran | Lolos di emulator. Di TV asli, pengingat contoh tampil di atas YouTube (memori 36 MB). Pengingat sungguhan yang dipicu alarm TV belum terlihat hasilnya |
| 5 | Tampilan album terang untuk layar utama dan Minggu ini, versi siang dan malam | Selesai, versi siang sudah tampil di TV. Versi malam, foto tegak, dan Minggu ini baru diperiksa di emulator |

## Keputusan

- **Layar utama bergaya album terang.** Foto tampil utuh seperti cetakan yang sedikit miring, dengan keterangan di kakinya dan foto berikutnya di belakang. Foto tegak ditemani foto lebar terdekat (`Album.tempel`). Konsekuensinya, foto lebih kecil daripada saat memenuhi bidang.
- **Warna siang dan malam** (`Suasana`) berganti sendiri pukul 18.00 dan 06.00 WIB, untuk layar utama dan Minggu ini. Bingkai foto tidak ikut berubah.
- **Kartu "Berikutnya"** menonjolkan acara berjam terdekat yang belum mulai hari ini; kalau sudah tidak ada, acara pertama di hari berikutnya (`Kalender.berikutnya`). Acara itu tidak diulang di agenda.
- **Pada Bingkai foto, foto lebar memenuhi layar.** Foto dipotong hanya bila yang hilang paling banyak 35 persen, dan bagian atas dipotong lebih sedikit supaya kepala tidak hilang. Foto tegak dan panorama tetap utuh dengan tepi buram (atau kertas putih pada bingkai kayu).
- **Kelancaran di TV asli:** saat foto memudar, sekitar 55 gambar per detik; memori 54 sampai 58 MB. Menyimpan foto sebagai bitmap `HARDWARE` atau merekam kartu ke `RenderNode` pernah dicoba dan tidak membuatnya lebih lancar.
- **Foto berganti tiap menit**, dimulai dari yang dipilih di tablet. Memilih gaya atau foto di tablet langsung mengganti layar TV ke Bingkai foto.
- **Foto disalin dalam ukuran layar TV** (paling besar 1280 x 960), paling banyak 300. Foto asli di galeri tidak disentuh, dan aplikasi hanya melihat foto yang dipilih.
- **Pengingat di TV** menutup sendiri setelah 10 detik dengan satu nada pendek, bukan alarm. OK berarti selesai, Kembali menunda 10 menit; keduanya tidak wajib.
- **Pengingat yang menutup sendiri** tetap tampil di kotak oranye sebagai "Tadi ..." selama 15 menit. Kalau Dasbor baru dibuka dalam 15 menit setelah jamnya, pengingat tetap dimunculkan; lebih dari itu dilewatkan.
- **Pengingat di atas aplikasi lain** memakai alarm sistem (`Alarm`) dan jendela sementara (`Tumpang`), jadi tidak ada layanan yang terus menyala. Butuh izin `SYSTEM_ALERT_WINDOW`, diberikan `skrip/pasang-tv.sh`. Alarm dipasang ulang saat TV dinyalakan.
- **Layar TV mati:** pengingat tidak menyalakan TV; ia menunggu sampai 15 menit, lalu dilewatkan.
- **Pengingat baru dari tablet** sampai ke TV hanya selama Dasbor terbuka, karena pelayan sambungan hidup bersama layarnya.
- **Mencoba popup tanpa tablet** saat Dasbor tidak tampil: `adb shell am broadcast -a id.rumah.dasbor.tv.COBA -n id.rumah.dasbor.tv/.Alarm`.
- **Catatan "sudah tampil"** disimpan di TV saja (`ingat.json`), jadi tablet tidak perlu tahu mana yang ditunda.
- **Google Calendar hanya dibaca.** Acara ditambah lewat aplikasi Google Calendar. TV memeriksa tiap 15 menit. TV mengambil sendiri dari Google, jadi tablet boleh mati. Tanpa internet, acara terakhir tetap tampil; setelah dua jam muncul keterangan kapan terakhir dicek.
- **Alamat iCal** ditempel di tablet, diperiksa dulu, lalu disimpan hanya di penyimpanan aplikasi tablet dan TV. Pesan galat tidak pernah memuat alamatnya.
- **Yang diambil** hanya dari awal pekan ini sampai 15 hari ke depan.
- **CleanYourTV tetap menjadi layar utama TV.** Dasbor dibuka sebagai aplikasi atau screensaver.
- **Tugas selesai** tampil dicoret di TV pada hari diselesaikan saja; di tablet tetap ada sampai dihapus.
- **Batas memori** aplikasi TV: di bawah 80 MB.

## Cara kedua aplikasi berhubungan

1. TV mendengarkan di port 8766 selama Dasbor terbuka. Tablet mencari TV dengan mengetuk alamat di jaringan yang sama.
2. Saat dihubungkan, keduanya membuat kunci bersama (ECDH P-256), lalu dicocokkan dengan kode empat angka di layar TV. Kode berlaku 5 menit; lima kali salah kodenya hangus, sepuluh kali salah TV menolak selama 10 menit.
3. Setelah itu semua isi disandikan (AES-256-GCM). Perangkat tanpa kunci ditolak.
4. Setiap butir punya waktu ubah; saat digabung, yang terbaru menang.
5. Foto dikirim satu per satu setelah data. TV menolak foto yang tidak terdaftar atau yang sidiknya (SHA-256) tidak cocok. Bila aplikasi tablet dipasang ulang, foto diambil kembali dari TV.
6. Bila TV mati, tablet mencoba lagi tiap 15 menit sampai terkirim.

Batasnya: kode empat angka cukup untuk Wi-Fi rumah, tetapi tidak menahan penyerang yang sudah menguasai jaringan dan mencegat sambungan tepat saat proses menghubungkan.
