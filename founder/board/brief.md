# Dashboard TV (nama sementara)

- Apa ini: aplikasi Android TV native (APK) yang ringan, menampilkan dashboard kerja harian, kalender, tugas, dan galeri foto.
- Untuk siapa: pemiliknya sendiri, di rumah. Belum ada rencana menjual yang dinyatakan.
- Yang dijual dan harganya: tidak dijual. Harga Rp0; biayanya adalah waktu pembuatan dan perawatan.
- Di mana dan bagaimana: dipasang lewat ADB dari Mac ke TV di jaringan Wi-Fi rumah, tanpa server terpisah.
- Anggaran dan batasan: anggaran belum disebutkan. TV TCL, Android 11, RAM sekitar 1 GB, ARM 32-bit, sisa penyimpanan 1,2 GB.

## Konteks tambahan

- Pemilik ingin TV menampilkan pekerjaan sehari-hari, kalender, dan galeri foto lewat aplikasi, bukan situs web.
- TV sudah memakai launcher CleanYourTV sebagai layar utama. Mac pemilik sudah terhubung ke TV lewat ADB dan punya Android Studio serta Android SDK.
- Remote TV sedang hilang. TV sudah dinyalakan; HP bisa menjadi remote lewat aplikasi Google TV, tetapi ini belum dipastikan berhasil.
- Pemilik pernah gagal memasang Google Photos di TV; pesan errornya tidak diketahui.
- Pemilik semula mau mencoba Homeframe, lalu mengusulkan membuat sendiri karena khawatir RAM 1 GB membuatnya lemot. Kekhawatiran ini belum diuji.
- Pengerjaan akan dibantu asisten coding AI.
- Bagian "pekerjaan sehari-hari" belum dirinci: sumber datanya (Google Tasks, Notion, atau lainnya) belum diketahui.

## Fakta yang sudah diperiksa (dari dokumentasi, bukan uji coba)

- Sejak 31 Maret 2025 Google menutup akses baca aplikasi pihak ketiga ke seluruh galeri Google Photos. Jalur lain: folder lokal, server Immich, atau tautan berbagi album (tidak resmi, bisa berhenti berfungsi).
- Google Calendar menyediakan alamat iCal rahasia per kalender, hanya baca, tanpa login.
- Alternatif gratis:
  - Homeframe: 83 bintang, aktif; kalender, daftar, foto; butuh server yang selalu menyala; ada mode demo tanpa server.
  - LifeBoard: 1 bintang, satu rilis (November 2026); kalender, Google Tasks, foto; berjalan penuh di Android TV 7+; APK sekitar 60 MB; lisensi MIT.
  - HomeBoard: 0 bintang; kalender, tugas, catatan; tanpa foto; belum diuji pembuatnya di Android TV.
  - Fork CleanYourTV (shivamsingh262): agenda iCal, cuaca, catatan lewat bot Telegram, foto dan screensaver; launcher native kecil; dibuat untuk Sony BRAVIA.
- Belum ada alternatif yang diuji di TV ini.

Ini proyek pribadi. Nilai kelayakannya sebagai proyek pribadi, dan sebutkan terpisah jika penilaian berubah bila kelak dijadikan produk.
