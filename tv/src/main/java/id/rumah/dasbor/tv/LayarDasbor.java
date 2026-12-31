package id.rumah.dasbor.tv;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.text.*;
import android.util.Log;
import android.view.*;
import id.rumah.dasbor.inti.*;
import java.net.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONObject;

/** Seluruh tampilan TV, digambar langsung pada kanvas rancangan 1280 x 720. */
final class LayarDasbor extends Kanvas implements Toko.Layar {
    static final String[] HARI = {"Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu"},
            BULAN = {"Januari", "Februari", "Maret", "April", "Mei", "Juni", "Juli", "Agustus", "September", "Oktober", "November", "Desember"};
    private final Paint halus = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Runnable detak = this::berdetak;
    private final Pelukis pelukis; private final boolean bingkaiSaja;

    private List<JSONObject> tugas = new ArrayList<>(); private boolean adaTablet; private String kode, namaTv = "TV", alamat, galat;
    List<Kalender.Acara> acara = new ArrayList<>(); boolean adaKalender; String peringatan, ketIngat = ""; private Suasana s = Suasana.SIANG; private final Sobek sobek = new Sobek(this);
    private Video video; private final LayarCctv cctv = new LayarCctv(this); private final Runnable segera = this::segarkan, redup = this::invalidate; private JSONObject data = new JSONObject(); private Halaman halaman; private long capKamera, tunjukSampai;
    List<Pengingat.Butir> ingat = new ArrayList<>();
    private ExecutorService kerja; private Adegan adegan; private Bitmap gambar, lama; private String diminta; private float muncul = 1; private boolean gantiLatar; private ValueAnimator gerak;

    /** bingkaiSaja: dipakai screensaver, selalu menampilkan foto apa pun pilihan di tablet. */
    LayarDasbor(Context c, boolean bingkaiSaja) {
        super(c); this.bingkaiSaja = bingkaiSaja; pelukis = new Pelukis(toko, c.getDrawable(R.drawable.foto_awal), huruf(SEMI));
        setSystemUiVisibility(SYSTEM_UI_FLAG_FULLSCREEN | SYSTEM_UI_FLAG_HIDE_NAVIGATION | SYSTEM_UI_FLAG_IMMERSIVE_STICKY | SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    /** Dipanggil Video; screensaver tidak memakainya karena hanya menampilkan foto. */
    void pasang(Video v) { video = v; }

    void mulai() { if (kerja != null) return; kerja = Executors.newSingleThreadExecutor(); diminta = null; halaman = null; capKamera = 0; toko.buka(this); berdetak(); }

    void berhenti() { if (kerja == null) return; utama.removeCallbacks(detak); utama.removeCallbacks(segera); lupakanPopup(); if (video != null) video.atur(Collections.emptyList(), data); toko.tutup(this); kerja.shutdown(); kerja = null; }

    /** Cukup menggambar ulang sekali per menit, tepat saat menitnya berganti. */
    private void berdetak() { segarkan(); utama.removeCallbacks(detak); utama.postDelayed(detak, 60000 - System.currentTimeMillis() % 60000 + 20); }

    @Override public void segarkan() {
        if (kerja == null) return;
        long kini = System.currentTimeMillis(); data = rapikanCctv(toko.data(), kini); tugas = Data.daftar(data, "tugas"); adaTablet = toko.adaTablet(); kode = toko.kode(); namaTv = toko.namaTv(); alamat = alamat(); galat = toko.galat();
        acara = toko.jadwal().acara(); adaKalender = !Jadwal.aktif(data).isEmpty(); peringatan = toko.jadwal().peringatan(data, System.currentTimeMillis());
        if (popup() == null) periksaPengingat(data);
        ingat = toko.ingat().kotak(data, System.currentTimeMillis()); if (popup() != null) ingat.removeIf(b -> b.lewat && b.id.equals(popup().id));
        ketIngat = ketIngat(data);
        // Ajakan menghubungkan tablet dan pesan galat hanya punya tempat di tampilan album.
        Adegan baru = Adegan.dari(data, toko.fotoAda(), System.currentTimeMillis(), bingkaiSaja, galat != null || !adaTablet ? Tema.ALBUM : Tema.dari(data));
        if (baru.kunci().equals(diminta)) { if (adegan != null && adegan.kunci().equals(diminta)) adegan = baru; } // keterangan foto bisa berubah
        else {
            if (baru.jenis != Adegan.Jenis.CCTV && video != null) video.atur(Collections.emptyList(), data); // chip video dilepas sebelum gambar baru disusun
            String kunci = diminta = baru.kunci();
            kerja.execute(() -> {
                Bitmap b; try { b = pelukis.lukis(baru); } catch (RuntimeException | OutOfMemoryError e) { Log.e("Dasbor", "gambar gagal disusun", e); return; }
                utama.post(() -> { if (kunci.equals(diminta)) ganti(baru, b); else b.recycle(); });
            });
        }
        if (!bingkaiSaja) { Halaman h = Halaman.dari(data, kini); if (halaman != null && h != halaman) tunjukkan(); halaman = h; utama.removeCallbacks(segera); if (h == Halaman.CCTV && Cctv.sampai(data, kini) != Long.MAX_VALUE) utama.postDelayed(segera, (Cctv.sampai(data, kini) - kini - 1) % 60000 + 20); }
        aturVideo(); invalidate();
    }

    // --- Halaman dan CCTV

    /** Menutup CCTV yang waktunya habis, dan mengembalikan pilihan kamera yang sudah lama ke Ruang Tamu. */
    private JSONObject rapikanCctv(JSONObject data, long kini) {
        if (bingkaiSaja || !Data.atur(data, Halaman.KUNCI, "").equals(Halaman.CCTV.kode)) return data;
        if (Halaman.dari(data, kini) != Halaman.CCTV) return toko.ubah(d -> Halaman.buka(d, Halaman.BERANDA, kini));
        long cap = Data.waktuAtur(data, Cctv.PILIHAN); boolean baru = cap != capKamera; capKamera = cap; return baru && Cctv.basi(data, kini) ? toko.ubah(d -> Cctv.buka(d, Cctv.Pilihan.TAMU, kini)) : data;
    }

    /** Kamera hanya disambung kalau yang tergambar dan yang dipilih sudah sama, jadi sisa pilihan lama tidak pernah ikut tersambung. */
    private void aturVideo() {
        if (video == null) return; boolean ya = kerja != null && kode == null && adegan != null && adegan.jenis == Adegan.Jenis.CCTV && Halaman.dari(data, System.currentTimeMillis()) == Halaman.CCTV && adegan.kamera.equals(Cctv.Pilihan.dari(data).kamera);
        video.atur(ya ? adegan.kamera : Collections.emptyList(), data);
    }

    /** Kanan dan Kiri berpindah halaman, Atas dan Bawah berganti kamera, Kembali membuka Dasbor. Tombol untuk pengingat didahulukan. */
    boolean remote(KeyEvent e) {
        if (tombol(e)) return true; if (kode != null || kerja == null) return false;
        int t = e.getKeyCode(), sisi = t == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : t == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 0, tegak = t == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : t == KeyEvent.KEYCODE_DPAD_UP ? -1 : 0;
        boolean ditekan = e.getAction() == KeyEvent.ACTION_DOWN; long kini = System.currentTimeMillis(); Halaman h = Halaman.dari(toko.data(), kini);
        if (t == KeyEvent.KEYCODE_BACK) { if (!ditekan || h == Halaman.BERANDA) return false; tombolDitelan = t; toko.ubah(d -> Halaman.buka(d, Halaman.BERANDA, kini)); return true; } // di Dasbor, Kembali tetap keluar dari aplikasi
        if (sisi == 0 && tegak == 0) return false; if (!ditekan || e.getRepeatCount() > 0 || popup() != null) return true;
        if (sisi != 0) toko.ubah(d -> Halaman.buka(d, h.geser(sisi), kini)); else if (h == Halaman.CCTV) toko.ubah(d -> Cctv.geser(d, tegak, kini)); return true;
    }

    /** Nama halaman tampil sebentar di bawah setiap kali halamannya berganti. */
    private void tunjukkan() { tunjukSampai = SystemClock.elapsedRealtime() + 3000; utama.removeCallbacks(redup); utama.postDelayed(redup, 3020); }

    private boolean menunjuk() { return SystemClock.elapsedRealtime() < tunjukSampai; }

    private void penunjuk(Canvas k) {
        float lebar = 16; for (Halaman h : Halaman.values()) lebar += lebar(h.nama, 24, TEBAL) + 44; float x = 640 - lebar / 2; bidang.setStyle(Paint.Style.FILL); bidang.setColor(0xF2171513); kotak.set(x, 624, x + lebar, 688); k.drawRoundRect(kotak, 32, 32, bidang); x += 8;
        bidang.setStyle(Paint.Style.STROKE); bidang.setStrokeWidth(2); bidang.setColor(0x40FFFFFF); k.drawRoundRect(kotak, 32, 32, bidang); bidang.setStyle(Paint.Style.FILL); // supaya tepinya terlihat di latar gelap
        for (Halaman h : Halaman.values()) {
            float w = lebar(h.nama, 24, TEBAL) + 44; boolean ini = h == halaman; if (ini) { bidang.setColor(ORANYE); kotak.set(x, 632, x + w, 680); k.drawRoundRect(kotak, 24, 24, bidang); }
            satuBaris(k, h.nama, x + w / 2, 632, 48, 24, TEBAL, ini ? TINTA : PUTIH, 0, w, Paint.Align.CENTER); x += w;
        }
    }

    private void periksaPengingat(JSONObject data) {
        if (kode != null) return; // kode sambungan jangan tertutup; diperiksa lagi setelahnya
        Pengingat.Butir b = toko.ingat().ambil(data, System.currentTimeMillis()); if (b != null) tampilkan(b, kerja);
    }

    @Override void popupTertutup() { segarkan(); }

    private void ganti(Adegan baru, Bitmap b) {
        if (gerak != null) gerak.cancel();
        lama = gambar; gambar = b; boolean pudar = lama != null && adegan.jenis == baru.jenis && baru.jenis != Adegan.Jenis.CCTV && adegan.tema == baru.tema; gantiLatar = pudar && !adegan.selatar(baru); adegan = baru; aturVideo();
        if (!pudar) { buangLama(); muncul = 1; invalidate(); return; }
        muncul = 0; gerak = ValueAnimator.ofFloat(0, 1).setDuration(900);
        gerak.addUpdateListener(g -> { muncul = (float) g.getAnimatedValue(); if (muncul >= 1) buangLama(); invalidate(); }); gerak.start();
    }

    /** Gambar selayar cukup besar untuk TV ber-RAM 1 GB, jadi tidak menunggu dibersihkan sistem. */
    private void buangLama() { if (lama != null) lama.recycle(); lama = null; }

    private static String alamat() {
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces()))
                if (n.isUp() && !n.isLoopback()) for (InetAddress a : Collections.list(n.getInetAddresses()))
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) return a.getHostAddress();
        } catch (SocketException ignored) { }
        return null;
    }

    @Override protected void onDraw(Canvas k) {
        ZonedDateTime kini = ZonedDateTime.now(ZONA); boolean bersuasana = adegan == null || adegan.bersuasana();
        s = adegan != null && bersuasana ? adegan.suasana : Suasana.pada(kini); boolean kamera = kode == null && adegan != null && adegan.jenis == Adegan.Jenis.CCTV;
        if (!kamera) k.drawColor(kode != null || adegan == null ? s.latar : bersuasana ? adegan.latar() : TINTA);
        float skala = Math.min(getWidth() / 1280f, getHeight() / 720f); k.translate((getWidth() - 1280 * skala) / 2, (getHeight() - 720 * skala) / 2); k.scale(skala, skala);
        if (kode != null) { sambungkan(k); return; }
        if (adegan == null) return;
        if (kamera) { long ms = System.currentTimeMillis(), sampai = Cctv.sampai(data, ms); cctv.lukis(k, kini, s, adegan.kamera, video, Cctv.adaSandi(data), menunjuk() || sampai == Long.MAX_VALUE ? 0 : Math.max(1, (sampai - ms + 59_999) / 60_000)); selesaikan(k); return; }
        // Di luar bidang foto, gambar lama dan baru sama; tidak perlu digambar dua kali saat foto memudar. Pada album isinya bahkan hanya warna latar.
        k.save(); boolean fotoSaja = adegan.jenis == Adegan.Jenis.BERANDA && !gantiLatar, album = adegan.tema == Tema.ALBUM; if (fotoSaja && album) k.clipRect(0, 0, 800, 575);
        if (lama != null) { halus.setAlpha(255); k.drawBitmap(lama, 0, 0, halus); if (fotoSaja && !album) k.clipRect(Sobek.BIDANG_FOTO); }
        halus.setAlpha(Math.round(255 * muncul)); k.drawBitmap(gambar, 0, 0, halus); k.restore();
        tulisan(k, kini); selesaikan(k);
    }

    /** Yang selalu di atas halaman apa pun: penunjuk halaman, lalu pengingat. */
    private void selesaikan(Canvas k) {
        if (menunjuk() && popup() == null) penunjuk(k);
        if (popup() != null) { bidang.setStyle(Paint.Style.FILL); bidang.setColor(0x9E0C0A09); k.drawRect(0, 0, 1280, 720, bidang); lukisKartu(k, Kartu.BESAR, 180, (720 - tinggiKartu(Kartu.BESAR, popup())) / 2); }
    }

    private void tulisan(Canvas k, ZonedDateTime kini) {
        String jam = jam(kini);
        switch (adegan.jenis) {
            case BERANDA: if (adegan.tema == Tema.SOBEK) sobek.beranda(k, kini, s, adegan.kalender); else beranda(k, kini); break;
            case MINGGU: String ket = !adaKalender ? "Belum ada kalender. Sambungkan dari tablet." : peringatan; if (adegan.tema == Tema.SOBEK) sobek.minggu(k, kini, s, ket); else minggu(k, kini, jam, ket); break;
            case PENUH:
                satuBaris(k, jam, 45, 610, 72, 72, TEBAL, PUTIH, -2, 400, Paint.Align.LEFT);
                satuBaris(k, adegan.judul(), 1232, 648, 34, 26, SEDANG, PUTIH, 0, 760, Paint.Align.RIGHT); break;
            case BINGKAI:
                if (adegan.kayuPenuh()) {
                    satuBaris(k, adegan.judul(), 76, 618, 36, 28, SEMI, PUTIH, 0, 900, Paint.Align.LEFT);
                    satuBaris(k, jam, 1204, 614, 44, 36, TEBAL, PUTIH, 0, 200, Paint.Align.RIGHT); break;
                }
                satuBaris(k, adegan.judul(), 92, 638, 36, 28, SEMI, 0xFF2B2724, 0, 900, Paint.Align.LEFT);
                satuBaris(k, jam, 1188, 638, 36, 28, SEMI, 0xFF2B2724, 0, 160, Paint.Align.RIGHT); break;
            case KOLASE:
                gaya(40, TEBAL, PUTIH, 0); float w = cat.measureText(jam); bidang.setColor(TINTA); bidang.setStyle(Paint.Style.FILL);
                kotak.set(1250 - w - 40, 626, 1250, 690); k.drawRoundRect(kotak, 14, 14, bidang);
                satuBaris(k, jam, 1230, 638, 40, 40, TEBAL, PUTIH, 0, 200, Paint.Align.RIGHT);
        }
    }

    static String waktu(long ms) {
        ZonedDateTime t = Instant.ofEpochMilli(ms).atZone(ZONA); return t.toLocalDate().equals(LocalDate.now(ZONA)) ? "pukul " + jam(t) : t.getDayOfMonth() + " " + BULAN[t.getMonthValue() - 1];
    }

    // --- Layar utama

    static String namaHari(LocalDate d) { return HARI[d.getDayOfWeek().getValue() - 1]; }
    static String tanggal(LocalDate d) { return d.getDayOfMonth() + " " + BULAN[d.getMonthValue() - 1]; }

    /** Kartu bersudut bulat dengan bayangan; yang tinggi terlihat lebih menonjol. */
    private void kartu(Canvas k, float l, float t, float r, float b, int warna, boolean tinggi) {
        bidang.setStyle(Paint.Style.FILL); bidang.setColor(warna); bidang.setShadowLayer(tinggi ? 24 : 10, 0, tinggi ? 10 : 3, tinggi ? 0x522A1608 : 0x292A1608);
        kotak.set(l, t, r, b); k.drawRoundRect(kotak, 22, 22, bidang); bidang.clearShadowLayer();
    }

    private void beranda(Canvas k, ZonedDateTime kini) {
        LocalDate hariIni = kini.toLocalDate(); boolean sepi = ingat.isEmpty(); float ukuran = sepi ? 146 : 124;
        tulis(k, jam(kini), sepi ? 34 : 36, 640, ukuran, EKSTRA, s.teks, -ukuran / 31, 700, Paint.Align.LEFT);
        tulis(k, namaHari(hariIni) + ", " + tanggal(hariIni), 42, sepi ? 686 : 684, sepi ? 28 : 26, SEMI, s.redam, sepi ? 700 : 376);
        if (!sepi) kotakPengingat(k, hariIni);
        if (galat != null || !adaTablet) {
            kartu(k, 800, 40, 1240, 680, s.utama, true); if (galat != null) paragraf(k, galat, 826, 66, 388, 27, SEMI, s.teks, 9); else ajakan(k);
        } else if (adaKalender) kolomKalender(k, kini);
        else { kartu(k, 800, 40, 1240, 680, s.utama, true); daftarTugas(k, tugasTampil(hariIni)); }
    }

    static String kapan(Pengingat.Butir b, LocalDate hariIni) { return (b.lewat ? "Tadi " : Instant.ofEpochMilli(b.waktu).atZone(ZONA).toLocalDate().equals(hariIni) ? "" : "Besok ") + jam(b.waktu); }

    /** Baris kecil di kartu pengingat: pengingat berikutnya, atau seberapa sering ia berulang. */
    private String ketIngat(JSONObject data) {
        if (ingat.isEmpty()) return ""; for (Pengingat.Butir b : ingat) if (!b.id.equals(ingat.get(0).id)) return kapan(b, LocalDate.now(ZONA)) + "  " + b.judul;
        for (JSONObject p : Data.daftar(data, "pengingat")) if (p.optString("id").equals(ingat.get(0).id)) { String u = p.optString("ulang"); return u.equals(Pengingat.HARIAN) ? "Setiap hari" : u.equals(Pengingat.KERJA) ? "Senin–Jumat" : "Sekali"; }
        return "";
    }

    void kotakPengingat(Canvas k, LocalDate hariIni) {
        kartu(k, 430, 540, 760, 682, s.oranye, false); Pengingat.Butir b = ingat.get(0); int tinta = 0xFF2B1206;
        if (lebar(b.judul, 28, TEBAL) <= 278) { tulis(k, kapan(b, hariIni), 456, 586, 28, TEBAL, tinta, 278); tulis(k, b.judul, 456, 626, 28, TEBAL, tinta, 278); tulis(k, ketIngat, 456, 659, 22, SEMI, 0xFF3F1C09, 278); return; }
        // Judul panjang: dua baris, dan pengingat lain cukup disebut jumlahnya.
        tulis(k, kapan(b, hariIni), 456, 581, 27, TEBAL, tinta, 190); if (ingat.size() > 1) tulis(k, "+" + (ingat.size() - 1) + " lagi", 734, 581, 22, SEMI, 0xFF3F1C09, 0, 90, Paint.Align.RIGHT);
        paragraf(k, b.judul, 456, 595, 278, 25, TEBAL, tinta, 2);
    }

    private void ajakan(Canvas k) {
        float y = 66;
        y += paragraf(k, "Hubungkan tablet", 826, y, 388, 40, TEBAL, s.teks, 2) + 24;
        for (String t : new String[]{"Buka aplikasi Dasbor di tablet Android.", "Pastikan tablet memakai Wi-Fi yang sama dengan TV.", "Pilih TV ini. Kodenya akan muncul di sini."})
            y += paragraf(k, t, 826, y, 388, 27, SEDANG, s.teks, 3) + 18;
        if (alamat != null) {
            bidang.setColor(s.redam); bidang.setStyle(Paint.Style.FILL); k.drawRect(826, y + 6, 1214, y + 8, bidang);
            y += 28; y += paragraf(k, "Alamat TV, kalau diminta", 826, y, 388, 22, SEMI, s.redam, 1) + 4;
            paragraf(k, alamat, 826, y, 388, 27, SEMI, s.teks, 1);
        }
    }

    /** Acara berikutnya, agenda, lalu tugas. Tempat yang tidak dipakai agenda diberikan ke tugas. */
    private void kolomKalender(Canvas k, ZonedDateTime kini) {
        LocalDate hariIni = kini.toLocalDate(); Kalender.Berikutnya b = Kalender.berikutnya(acara, kini.toInstant().toEpochMilli(), ZONA); berikutnya(k, b);
        List<JSONObject> t = tugasTampil(hariIni); boolean ringan = belum(t) == 0; float ruang = 410; int minimal = ringan ? 1 : Math.min(3, t.size());
        List<Baris> isi = new ArrayList<>(); float sisa = ruang - susunAgenda(isi, kini, b, ruang - 66 - 38 * minimal), tinggi = Math.min(180, sisa);
        if (!ringan) tinggi = Math.max(tinggi, 66 + 38 * Math.min(t.size(), (int) ((sisa - 66) / 38)));
        kartu(k, 800, 250, 1240, 660 - tinggi, s.kartu, false); for (Baris r : isi) r.lukis(k); kartu(k, 800, 680 - tinggi, 1240, 680, s.kartu, false); tugasRingkas(k, t, 680 - tinggi, tinggi);
    }

    void berikutnya(Canvas k, Kalender.Berikutnya b) {
        kartu(k, 800, 40, 1240, 230, s.utama, true); tulis(k, "Berikutnya", 826, 84, 22, SEMI, s.redam, 140);
        if (b == null) { tulis(k, "Belum ada acara", 826, 150, 34, TEBAL, s.teks, 388); tulis(k, "sampai sepekan ke depan", 826, 194, 24, SEMI, s.redam, 388); return; }
        String pil = b.hariLagi == 0 ? b.sisa() : b.hariLagi == 1 ? "Besok" : b.hariLagi < 7 ? namaHari(b.hari) : tanggal(b.hari); float lebar = lebar(pil, 22, SEMI) + 32;
        bidang.setStyle(Paint.Style.FILL); bidang.setColor(s.pil); kotak.set(1216 - lebar, 58, 1216, 96); k.drawRoundRect(kotak, 19, 19, bidang); tulis(k, pil, 1200, 85, 22, SEMI, s.pilTeks, 0, 300, Paint.Align.RIGHT);
        tulis(k, b.acara.jam(b.hari, ZONA), 824, 154, 62, EKSTRA, s.aksen, -1, 390, Paint.Align.LEFT); tulis(k, b.acara.judul, 826, 203, lebar(b.acara.judul, 30, TEBAL) > 388 ? 26 : 30, TEBAL, s.teks, 388);
    }

    /** Satu baris di kartu agenda, dengan garis dasar y diukur dari tepi atas kartu. */
    private final class Baris {
        final float y; final String jam, judul; final int warna;
        Baris(float y, String judul, int warna) { this(y, null, judul, warna); }
        Baris(float y, String jam, String judul, int warna) { this.y = 250 + y; this.jam = jam; this.judul = judul; this.warna = warna; }
        void lukis(Canvas k) {
            if (jam == null) { tulis(k, judul, 826, y, 22, SEMI, warna, 388); return; }
            titik(k, s.titik(warna), 833, y - 8); tulis(k, jam, 850, y, 22, SEMI, s.redam, 104); tulis(k, judul, 964, y, 24, SEMI, s.teks, 252);
        }
    }

    /** Menyusun agenda yang muat di ruang itu, tanpa acara yang sudah ditonjolkan. Hasilnya tinggi kartu yang dibutuhkan. */
    private float susunAgenda(List<Baris> isi, ZonedDateTime kini, Kalender.Berikutnya b, float ruang) {
        long ms = kini.toInstant().toEpochMilli(); LocalDate hariIni = kini.toLocalDate(); float y = -6;
        if (peringatan != null) isi.add(new Baris(y += 48, peringatan, s.aksen));
        for (int i = 0; i < 8; i++) {
            LocalDate d = hariIni.plusDays(i); List<Kalender.Acara> l = Kalender.pada(acara, d, ZONA); if (i == 0) l.removeIf(a -> a.selesai <= ms && a.mulai < ms); if (b != null && b.hariLagi == i) l.remove(b.acara);
            if (l.isEmpty()) continue;
            // Hari yang hanya muat "dan sekian lagi" tidak usah dimulai, kecuali hari ini.
            int tempat = (int) Math.floor((ruang - 24 - y - 48 - 40) / 38) + 1, muat = l.size() > tempat ? tempat - 1 : l.size(); if (tempat < 1 || i > 0 && muat < 1) break;
            isi.add(new Baris(y += 48, i == 0 ? "Hari ini" : i == 1 ? "Besok, " + namaHari(d) : namaHari(d) + ", " + tanggal(d), s.redam)); y += 2;
            for (Kalender.Acara a : l.subList(0, muat)) isi.add(new Baris(y += 38, a.jam(d, ZONA), a.judul, a.warna));
            if (muat < l.size()) { isi.add(new Baris(y += 38, "dan " + (l.size() - muat) + " acara lagi", s.redam)); break; }
        }
        if (isi.isEmpty()) isi.add(new Baris(y += 48, b == null ? "Acara baru akan tampil di sini" : "Tidak ada acara lain", s.redam)); return y + 24;
    }

    void titik(Canvas k, int warna, float x, float y) { titik(k, warna, x, y, 6); }
    void titik(Canvas k, int warna, float x, float y, float r) { bidang.setColor(warna); bidang.setStyle(Paint.Style.FILL); k.drawCircle(x, y, r, bidang); }

    private void minggu(Canvas k, ZonedDateTime kini, String jam, String ket) {
        satuBaris(k, "Minggu ini", 44, 36, 56, 44, EKSTRA, s.teks, -1, 500, Paint.Align.LEFT); satuBaris(k, jam, 1236, 36, 56, 44, EKSTRA, s.teks, -1, 300, Paint.Align.RIGHT);
        if (ket != null) satuBaris(k, ket, 1090, 44, 40, 24, SEMI, s.redam, 0, 720, Paint.Align.RIGHT);
        LocalDate hariIni = kini.toLocalDate(), senin = hariIni.minusDays(hariIni.getDayOfWeek().getValue() - 1); float lebar = (1192 - 6 * 10) / 7f;
        for (int i = 0; i < 7; i++) {
            LocalDate d = senin.plusDays(i); boolean ini = d.equals(hariIni); float x = 44 + i * (lebar + 10); int dalam = (int) lebar - 26, tinta = ini ? 0xFF2B1206 : s.teks;
            kartu(k, x, 118, x + lebar, 684, ini ? s.utama : s.kartu, ini); k.save(); Path p = new Path(); p.addRoundRect(kotak, 22, 22, Path.Direction.CW); k.clipPath(p); bidang.setColor(ini ? s.oranye : s.kepala); k.drawRect(x, 118, x + lebar, 218, bidang); k.restore();
            satuBaris(k, HARI[i], x + 13, 130, 28, 22, SEMI, tinta, 0, dalam, Paint.Align.LEFT); satuBaris(k, "" + d.getDayOfMonth(), x + 13, 160, 46, 40, EKSTRA, tinta, 0, dalam, Paint.Align.LEFT);
            acaraHari(k, kini, d, x, 232, dalam, s.teks, s.redam);
        }
    }

    /** Acara satu hari di kolom Minggu ini, mulai dari y sampai kaki kolom. */
    void acaraHari(Canvas k, ZonedDateTime kini, LocalDate d, float x, float y, int dalam, int teks, int redam) {
        List<Kalender.Acara> l = Kalender.pada(acara, d, ZONA); int n = 0; boolean ini = d.equals(kini.toLocalDate());
        // Hari ini yang penuh: acara yang sudah lewat mengalah.
        if (ini) { float tinggi = 0; for (Kalender.Acara a : l) tinggi += 46 + susun(a.judul, dalam, 22, SEMI, teks, 3).getHeight(); long ms = kini.toInstant().toEpochMilli(); if (y + tinggi - 16 > 676) l.removeIf(a -> a.selesai <= ms && a.mulai < ms); }
        for (Kalender.Acara a : l) {
            float batas = n == l.size() - 1 ? 676 : 640; StaticLayout t = null;
            for (int b = 3; b > 0; b--) { t = susun(a.judul, dalam, 22, SEMI, teks, b); if (y + 30 + t.getHeight() <= batas) break; t = null; }
            if (t == null) break;
            titik(k, s.titik(a.warna), x + 19, y + 14); satuBaris(k, a.jam(d, ZONA), x + 32, y, 28, 22, SEMI, redam, 0, dalam - 19, Paint.Align.LEFT); gaya(22, SEMI, teks, 0); lukis(k, t, x + 13, y + 30); y += 30 + t.getHeight() + 16; n++;
        }
        if (n < l.size()) satuBaris(k, (l.size() - n) + " lagi", x + 13, 646, 30, 22, SEMI, redam, 0, dalam, Paint.Align.LEFT);
    }

    List<JSONObject> tugasTampil(LocalDate hariIni) {
        List<JSONObject> belum = new ArrayList<>(), sudah = new ArrayList<>();
        for (JSONObject t : tugas) {
            if (!t.optBoolean("selesai")) belum.add(t);
            // Tugas selesai cukup terlihat pada hari diselesaikan.
            else if (Instant.ofEpochMilli(t.optLong("ubah")).atZone(ZONA).toLocalDate().equals(hariIni)) sudah.add(t);
        }
        belum.addAll(sudah); return belum;
    }

    private static int belum(List<JSONObject> l) { int n = 0; for (JSONObject t : l) if (!t.optBoolean("selesai")) n++; return n; }

    private void lingkaran(Canvas k, float x, float y, float r, boolean beres, int warna, int alas) {
        bidang.setColor(warna); bidang.setStrokeWidth(2.5f); bidang.setStyle(beres ? Paint.Style.FILL_AND_STROKE : Paint.Style.STROKE); k.drawCircle(x, y, r, bidang);
        if (beres) { bidang.setColor(alas); bidang.setStyle(Paint.Style.STROKE); bidang.setStrokeWidth(r * .24f); bidang.setStrokeCap(Paint.Cap.ROUND); k.drawLine(x - r * .45f, y, x - r * .1f, y + r * .36f, bidang); k.drawLine(x - r * .1f, y + r * .36f, x + r * .5f, y - r * .34f, bidang); }
        bidang.setStyle(Paint.Style.FILL);
    }

    /** Kartu tugas di bawah agenda: satu baris per tugas. */
    private void tugasRingkas(Canvas k, List<JSONObject> urut, float atas, float tinggi) {
        int belum = belum(urut); tulis(k, "Tugas", 826, atas + 40, 22, SEMI, s.redam, 150);
        if (belum == 0) { // tidak ada yang perlu dikerjakan
            boolean lega = tinggi >= 150, ada = !urut.isEmpty(); float y = atas + (lega ? 108 : 82); if (ada) lingkaran(k, lega ? 844 : 838, y - (lega ? 10 : 8), lega ? 16 : 10, true, s.titik(Kalender.WARNA[2]), s.kartu);
            tulis(k, ada ? "Semua selesai" : "Belum ada tugas", ada ? lega ? 876 : 864 : 826, y, lega ? 28 : 24, ada ? TEBAL : SEMI, ada ? s.teks : s.redam, 330); return;
        }
        tulis(k, belum + " belum selesai", 1214, atas + 40, 22, SEMI, s.redam, 0, 230, Paint.Align.RIGHT); float y = atas + 82;
        for (JSONObject t : urut) { if (y + 22 > atas + tinggi + 1) break; butirTugas(k, t, 838, y, 10, 24, 350); y += 38; }
    }

    private void butirTugas(Canvas k, JSONObject t, float x, float y, float r, float ukuran, float lebar) {
        boolean beres = t.optBoolean("selesai"); lingkaran(k, x, y - 8, r, beres, s.redam, s.kartu); cat.setStrikeThruText(beres); tulis(k, t.optString("judul"), x + 26, y, ukuran, SEMI, beres ? s.redam : s.teks, lebar); cat.setStrikeThruText(false);
    }

    /** Tanpa kalender, tugas memakai seluruh kolom dan judul panjang boleh dua baris. */
    private void daftarTugas(Canvas k, List<JSONObject> urut) {
        int belum = belum(urut), n = 0; tulis(k, "Tugas", 826, 84, 24, SEMI, s.redam, 150);
        if (urut.isEmpty()) { paragraf(k, "Belum ada tugas. Tambahkan dari tablet.", 826, 112, 388, 28, SEMI, s.teks, 3); return; }
        tulis(k, belum == 0 ? "Semua selesai" : belum + " belum selesai", 1214, 84, 24, SEMI, s.redam, 0, 240, Paint.Align.RIGHT); float y = 110;
        for (JSONObject t : urut) {
            boolean beres = t.optBoolean("selesai"); StaticLayout l = susun(t.optString("judul"), 344, 27, SEMI, beres ? s.redam : s.teks, 2); if (y + l.getHeight() > (n == urut.size() - 1 ? 660 : 616)) break;
            lingkaran(k, 839, y + 17, 12, beres, s.redam, s.utama); gaya(27, SEMI, beres ? s.redam : s.teks, 0); cat.setStrikeThruText(beres); lukis(k, l, 870, y); cat.setStrikeThruText(false); y += l.getHeight() + 14; n++;
        }
        if (n < urut.size()) tulis(k, "dan " + (urut.size() - n) + " lagi", 870, y + 26, 24, SEMI, s.redam, 344);
    }

    private void sambungkan(Canvas k) {
        float y = 272;
        y += paragraf(k, "Hubungkan tablet", 72, y, 460, 50, EKSTRA, s.teks, 2) + 26;
        paragraf(k, "Ketik kode ini di aplikasi Dasbor pada tablet Anda.", 72, y, 440, 28, SEDANG, s.teks, 4);
        bidang.setColor(ORANYE); k.drawRect(560, 0, 1280, 720, bidang);
        satuBaris(k, "Kode untuk " + namaTv, 920, 232, 40, 30, SEMI, TINTA, 0, 640, Paint.Align.CENTER);
        satuBaris(k, kode, 920, 276, 185, 168, EKSTRA, TINTA, 10, 700, Paint.Align.CENTER);
        satuBaris(k, "Berlaku 5 menit", 920, 472, 32, 24, SEDANG, TINTA, 0, 640, Paint.Align.CENTER);
    }
}
