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
    private static final String[] HARI = {"Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu"},
            BULAN = {"Januari", "Februari", "Maret", "April", "Mei", "Juni", "Juli", "Agustus", "September", "Oktober", "November", "Desember"};
    private static final int REDUP = 0xFFC9C1B8, JAM = 0xFFDCD5CD, GARIS = 0xFF3A3531, SELESAI = 0xFFA49C93, BIRU = 0xFF8CCBFF;
    private final Paint halus = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Runnable detak = this::berdetak;
    private final Pelukis pelukis; private final boolean bingkaiSaja;

    private List<JSONObject> tugas = new ArrayList<>(); private boolean adaTablet; private String kode, namaTv = "TV", alamat, galat;
    private List<Kalender.Acara> acara = new ArrayList<>(); private boolean adaKalender; private String peringatan;
    private List<Pengingat.Butir> ingat = new ArrayList<>();
    private ExecutorService kerja; private Adegan adegan; private Bitmap gambar, lama; private String diminta; private float muncul = 1; private ValueAnimator gerak;

    /** bingkaiSaja: dipakai screensaver, selalu menampilkan foto apa pun pilihan di tablet. */
    LayarDasbor(Context c, boolean bingkaiSaja) {
        super(c); this.bingkaiSaja = bingkaiSaja; pelukis = new Pelukis(toko, c.getDrawable(R.drawable.foto_awal));
        setSystemUiVisibility(SYSTEM_UI_FLAG_FULLSCREEN | SYSTEM_UI_FLAG_HIDE_NAVIGATION | SYSTEM_UI_FLAG_IMMERSIVE_STICKY | SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    void mulai() { if (kerja != null) return; kerja = Executors.newSingleThreadExecutor(); diminta = null; toko.buka(this); berdetak(); }

    void berhenti() { if (kerja == null) return; utama.removeCallbacks(detak); lupakanPopup(); toko.tutup(this); kerja.shutdown(); kerja = null; }

    /** Cukup menggambar ulang sekali per menit, tepat saat menitnya berganti. */
    private void berdetak() { segarkan(); utama.removeCallbacks(detak); utama.postDelayed(detak, 60000 - System.currentTimeMillis() % 60000 + 20); }

    @Override public void segarkan() {
        if (kerja == null) return;
        JSONObject data = toko.data(); tugas = Data.daftar(data, "tugas"); adaTablet = toko.adaTablet(); kode = toko.kode(); namaTv = toko.namaTv(); alamat = alamat(); galat = toko.galat();
        acara = toko.jadwal().acara(); adaKalender = !Jadwal.aktif(data).isEmpty(); peringatan = toko.jadwal().peringatan(data, System.currentTimeMillis());
        if (popup() == null) periksaPengingat(data);
        ingat = toko.ingat().kotak(data, System.currentTimeMillis()); if (popup() != null) ingat.removeIf(b -> b.lewat && b.id.equals(popup().id));
        Adegan baru = Adegan.dari(data, toko.fotoAda(), System.currentTimeMillis(), bingkaiSaja);
        if (baru.kunci().equals(diminta)) { if (adegan != null && adegan.kunci().equals(diminta)) adegan = baru; } // keterangan foto bisa berubah
        else {
            String kunci = diminta = baru.kunci();
            kerja.execute(() -> {
                Bitmap b; try { b = pelukis.lukis(baru); } catch (RuntimeException | OutOfMemoryError e) { Log.e("Dasbor", "gambar gagal disusun", e); return; }
                utama.post(() -> { if (kunci.equals(diminta)) ganti(baru, b); else b.recycle(); });
            });
        }
        invalidate();
    }

    private void periksaPengingat(JSONObject data) {
        if (kode != null) return; // kode sambungan jangan tertutup; diperiksa lagi setelahnya
        Pengingat.Butir b = toko.ingat().ambil(data, System.currentTimeMillis()); if (b != null) tampilkan(b, kerja);
    }

    @Override void popupTertutup() { segarkan(); }

    private void ganti(Adegan baru, Bitmap b) {
        if (gerak != null) gerak.cancel();
        lama = gambar; gambar = b; boolean pudar = lama != null && adegan.jenis == baru.jenis; adegan = baru;
        if (!pudar) { lama = null; muncul = 1; invalidate(); return; }
        muncul = 0; gerak = ValueAnimator.ofFloat(0, 1).setDuration(900);
        gerak.addUpdateListener(g -> { muncul = (float) g.getAnimatedValue(); if (muncul >= 1) lama = null; invalidate(); }); gerak.start();
    }

    private static String alamat() {
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces()))
                if (n.isUp() && !n.isLoopback()) for (InetAddress a : Collections.list(n.getInetAddresses()))
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) return a.getHostAddress();
        } catch (SocketException ignored) { }
        return null;
    }

    @Override protected void onDraw(Canvas k) {
        float s = Math.min(getWidth() / 1280f, getHeight() / 720f);
        k.drawColor(TINTA); k.translate((getWidth() - 1280 * s) / 2, (getHeight() - 720 * s) / 2); k.scale(s, s);
        if (kode != null) { sambungkan(k); return; }
        if (adegan == null) return;
        if (lama != null) { halus.setAlpha(255); k.drawBitmap(lama, 0, 0, halus); }
        halus.setAlpha(Math.round(255 * muncul)); k.drawBitmap(gambar, 0, 0, halus);
        ZonedDateTime kini = ZonedDateTime.now(ZONA); String jam = jam(kini);
        switch (adegan.jenis) {
            case BERANDA: beranda(k, kini); break;
            case MINGGU: minggu(k, kini, jam); break;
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
        if (popup() != null) { bidang.setStyle(Paint.Style.FILL); bidang.setColor(0x9E0C0A09); k.drawRect(0, 0, 1280, 720, bidang); lukisKartu(k, Kartu.BESAR, 180, (720 - tinggiKartu(Kartu.BESAR, popup())) / 2); }
    }

    static String waktu(long ms) {
        ZonedDateTime t = Instant.ofEpochMilli(ms).atZone(ZONA); return t.toLocalDate().equals(LocalDate.now(ZONA)) ? "pukul " + jam(t) : t.getDayOfMonth() + " " + BULAN[t.getMonthValue() - 1];
    }

    private void beranda(Canvas k, ZonedDateTime kini) {
        satuBaris(k, jam(kini), 35, 514, 116, 116, TEBAL, PUTIH, -4, 700, Paint.Align.LEFT);
        satuBaris(k, HARI[kini.getDayOfWeek().getValue() - 1] + ", " + kini.getDayOfMonth() + " " + BULAN[kini.getMonthValue() - 1] + " " + kini.getYear(), 40, 638, 32, 25, SEDANG, PUTIH, 0, ingat.isEmpty() ? 700 : 350, Paint.Align.LEFT);
        if (!ingat.isEmpty()) kotakPengingat(k, kini.toLocalDate());
        if (galat != null) paragraf(k, galat, 808, 34, 436, 27, SEMI, PUTIH, 6);
        else if (!adaTablet) ajakan(k);
        else if (adaKalender) agendaDanTugas(k, kini);
        else daftarTugas(k, tugasTampil(kini.toLocalDate()), 34, 692);
    }

    private static String kapan(Pengingat.Butir b, LocalDate hariIni) { return (b.lewat ? "Tadi " : Instant.ofEpochMilli(b.waktu).atZone(ZONA).toLocalDate().equals(hariIni) ? "" : "Besok ") + jam(b.waktu); }

    private void kotakPengingat(Canvas k, LocalDate hariIni) {
        bidang.setColor(ORANYE); bidang.setStyle(Paint.Style.FILL); k.drawRect(406, 480, 768, 720, bidang); Pengingat.Butir b = ingat.get(0);
        lukisLonceng(k, 434, 500, 34, 2.2f); satuBaris(k, kapan(b, hariIni), 480, 498, 38, 30, EKSTRA, TINTA, 0, 260, Paint.Align.LEFT); float tinggi = paragraf(k, b.judul, 434, 544, 306, 29, TEBAL, TINTA, 2);
        if (ingat.size() < 2) return;
        StaticLayout l = susun(kapan(ingat.get(1), hariIni) + "  " + ingat.get(1).judul, 306, 22, SEMI, TINTA, tinggi > 50 ? 1 : 2); float y = 702 - l.getHeight(); bidang.setColor(TINTA); k.drawRect(434, y - 14, 740, y - 12, bidang); lukis(k, l, 434, y);
    }

    private void ajakan(Canvas k) {
        float y = 34;
        y += paragraf(k, "Hubungkan tablet", 808, y, 436, 40, TEBAL, PUTIH, 2) + 24;
        for (String t : new String[]{"Buka aplikasi Dasbor di tablet Android.", "Pastikan tablet memakai Wi-Fi yang sama dengan TV.", "Pilih TV ini. Kodenya akan muncul di sini."})
            y += paragraf(k, t, 808, y, 436, 27, SEDANG, PUTIH, 3) + 18;
        if (alamat != null) {
            bidang.setColor(GARIS); k.drawRect(808, y + 6, 1244, y + 8, bidang);
            y += 28; y += paragraf(k, "Alamat TV, kalau diminta", 808, y, 436, 22, SEMI, REDUP, 1) + 4;
            paragraf(k, alamat, 808, y, 436, 27, SEMI, PUTIH, 1);
        }
    }

    /** Agenda di atas, tugas di bawah. Sisa tempat dari agenda dipakai untuk tugas berikutnya. */
    private void agendaDanTugas(Canvas k, ZonedDateTime kini) {
        List<JSONObject> t = tugasTampil(kini.toLocalDate()); float kepala = 64, baris = 41; int minimal = Math.max(1, Math.min(4, t.size()));
        float y = agenda(k, kini, 34, 688 - kepala - minimal * baris - 14);
        int muat = Math.max(minimal, Math.min(t.size(), (int) ((688 - kepala - y - 14) / baris))); float atas = 688 - kepala - muat * baris;
        bidang.setColor(GARIS); bidang.setStyle(Paint.Style.FILL); k.drawRect(808, atas, 1244, atas + 2, bidang); daftarTugas(k, t, atas + 20, 700);
    }

    private float agenda(Canvas k, ZonedDateTime kini, float y, float batas) {
        if (peringatan != null) { satuBaris(k, peringatan, 808, y, 28, 22, SEMI, 0xFFFFC59C, 0, 436, Paint.Align.LEFT); y += 44; }
        long ms = kini.toInstant().toEpochMilli(); LocalDate hariIni = kini.toLocalDate();
        for (int i = 0; i < 8; i++) {
            LocalDate d = hariIni.plusDays(i); List<Kalender.Acara> l = Kalender.pada(acara, d, ZONA); if (i == 0) l.removeIf(a -> a.selesai <= ms && a.mulai < ms);
            if (l.isEmpty() && i > 0) continue;
            // Hari yang hanya muat "dan sekian lagi" tidak usah dimulai, kecuali hari ini.
            int muat = Math.min(l.size(), (int) ((batas - y - 28) / 40)); if (muat < l.size()) muat--;
            if (y + 28 + 40 > batas || i > 0 && muat < 1) return y;
            String nama = i == 0 ? "Hari ini" : (i == 1 ? "Besok, " + HARI[d.getDayOfWeek().getValue() - 1] : HARI[d.getDayOfWeek().getValue() - 1] + ", " + d.getDayOfMonth() + " " + BULAN[d.getMonthValue() - 1]);
            satuBaris(k, nama, 808, y, 28, 22, SEMI, REDUP, 0, 436, Paint.Align.LEFT); y += 28;
            if (l.isEmpty()) { satuBaris(k, "Tidak ada acara lagi", 808, y + 8, 32, 24, SEDANG, JAM, 0, 436, Paint.Align.LEFT); y += 40 + 18; continue; }
            for (Kalender.Acara a : l.subList(0, muat)) {
                y += 8; titik(k, a.warna, 814, y + 16);
                satuBaris(k, a.jam(d, ZONA), 832, y, 32, 23, SEDANG, JAM, 0, 104, Paint.Align.LEFT); satuBaris(k, a.judul, 942, y, 32, 25, SEMI, PUTIH, 0, 302, Paint.Align.LEFT); y += 32;
            }
            if (muat < l.size()) { satuBaris(k, "dan " + (l.size() - muat) + " acara lagi", 832, y + 8, 32, 23, SEDANG, JAM, 0, 412, Paint.Align.LEFT); return y + 40; }
            y += 18;
        }
        return y;
    }

    private void titik(Canvas k, int warna, float x, float y) { bidang.setColor(warna); bidang.setStyle(Paint.Style.FILL); k.drawCircle(x, y, 6, bidang); }

    private void minggu(Canvas k, ZonedDateTime kini, String jam) {
        satuBaris(k, "Minggu ini", 44, 36, 56, 44, TEBAL, PUTIH, 0, 500, Paint.Align.LEFT); satuBaris(k, jam, 1236, 36, 56, 44, TEBAL, PUTIH, 0, 300, Paint.Align.RIGHT);
        String ket = !adaKalender ? "Belum ada kalender. Sambungkan dari tablet." : peringatan; if (ket != null) satuBaris(k, ket, 1090, 44, 40, 24, SEMI, REDUP, 0, 720, Paint.Align.RIGHT);
        LocalDate hariIni = kini.toLocalDate(), senin = hariIni.minusDays(hariIni.getDayOfWeek().getValue() - 1); float lebar = (1192 - 6 * 10) / 7f;
        for (int i = 0; i < 7; i++) {
            LocalDate d = senin.plusDays(i); boolean ini = d.equals(hariIni); float x = 44 + i * (lebar + 10); int dalam = (int) lebar - 26;
            k.save(); Path p = new Path(); p.addRoundRect(new RectF(x, 118, x + lebar, 684), 16, 16, Path.Direction.CW);
            bidang.setStyle(Paint.Style.FILL); bidang.setColor(ini ? 0xFF3A2A1F : 0xFF26221F); k.drawPath(p, bidang); k.clipPath(p); bidang.setColor(ini ? ORANYE : 0xFF322D29); k.drawRect(x, 118, x + lebar, 218, bidang); k.restore();
            satuBaris(k, HARI[i], x + 13, 130, 28, 22, SEMI, ini ? TINTA : PUTIH, 0, dalam, Paint.Align.LEFT); satuBaris(k, "" + d.getDayOfMonth(), x + 13, 160, 46, 40, TEBAL, ini ? TINTA : PUTIH, 0, dalam, Paint.Align.LEFT);
            List<Kalender.Acara> l = Kalender.pada(acara, d, ZONA); float y = 232; int n = 0;
            // Hari ini yang penuh: acara yang sudah lewat mengalah.
            if (ini) { float tinggi = 0; for (Kalender.Acara a : l) tinggi += 46 + susun(a.judul, dalam, 22, SEMI, PUTIH, 3).getHeight(); long ms = kini.toInstant().toEpochMilli(); if (y + tinggi - 16 > 676) l.removeIf(a -> a.selesai <= ms && a.mulai < ms); }
            for (Kalender.Acara a : l) {
                float batas = n == l.size() - 1 ? 676 : 640; StaticLayout t = null;
                for (int b = 3; b > 0; b--) { t = susun(a.judul, dalam, 22, SEMI, PUTIH, b); if (y + 30 + t.getHeight() <= batas) break; t = null; }
                if (t == null) break;
                titik(k, a.warna, x + 19, y + 14); satuBaris(k, a.jam(d, ZONA), x + 32, y, 28, 22, SEDANG, JAM, 0, dalam - 19, Paint.Align.LEFT); gaya(22, SEMI, PUTIH, 0); lukis(k, t, x + 13, y + 30); y += 30 + t.getHeight() + 16; n++;
            }
            if (n < l.size()) satuBaris(k, (l.size() - n) + " lagi", x + 13, 646, 30, 22, SEMI, REDUP, 0, dalam, Paint.Align.LEFT);
        }
    }

    private List<JSONObject> tugasTampil(LocalDate hariIni) {
        List<JSONObject> belum = new ArrayList<>(), sudah = new ArrayList<>();
        for (JSONObject t : tugas) {
            if (!t.optBoolean("selesai")) belum.add(t);
            // Tugas selesai cukup terlihat pada hari diselesaikan.
            else if (Instant.ofEpochMilli(t.optLong("ubah")).atZone(ZONA).toLocalDate().equals(hariIni)) sudah.add(t);
        }
        belum.addAll(sudah); return belum;
    }

    private void daftarTugas(Canvas k, List<JSONObject> urut, float atas, float bawah) {
        boolean ringkas = atas > 34; int belum = 0; for (JSONObject t : urut) if (!t.optBoolean("selesai")) belum++;
        satuBaris(k, "Tugas", 808, atas, 30, ringkas ? 22 : 24, SEMI, REDUP, 0, 200, Paint.Align.LEFT);
        if (urut.isEmpty()) { if (ringkas) satuBaris(k, "Belum ada tugas", 808, atas + 40, 32, 24, SEDANG, JAM, 0, 436, Paint.Align.LEFT); else paragraf(k, "Belum ada tugas. Tambahkan dari tablet.", 808, atas + 48, 436, 28, SEMI, PUTIH, 3); return; }
        satuBaris(k, belum == 0 ? "Semua selesai" : belum + " belum selesai", 1244, atas, 30, ringkas ? 22 : 24, SEMI, REDUP, 0, 230, Paint.Align.RIGHT);
        // Judul panjang boleh dua baris bila daftarnya memakai seluruh kolom; jika tidak, diringkas satu baris.
        float ukuran = ringkas ? 25 : 27, jarak = ringkas ? 9 : 13, y = atas + (ringkas ? 40 : 46); int n = 0;
        for (JSONObject t : urut) {
            boolean beres = t.optBoolean("selesai"); StaticLayout l = susun(t.optString("judul"), 392, ukuran, beres ? SEDANG : SEMI, beres ? SELESAI : PUTIH, ringkas ? 1 : 2);
            if (y + l.getHeight() > (ringkas || n == urut.size() - 1 ? bawah : bawah - 44)) break;
            l.getPaint().setStrikeThruText(beres); lukis(k, l, 852, y); l.getPaint().setStrikeThruText(false); float c = y + (ringkas ? 3 : 4.5f);
            kotak.set(809.5f, c, 834.5f, c + 25);
            bidang.setColor(beres ? BIRU : REDUP); bidang.setStyle(beres ? Paint.Style.FILL_AND_STROKE : Paint.Style.STROKE); bidang.setStrokeWidth(3);
            k.drawRoundRect(kotak, 6.5f, 6.5f, bidang);
            if (beres) {
                bidang.setColor(TINTA); bidang.setStyle(Paint.Style.STROKE); bidang.setStrokeCap(Paint.Cap.ROUND);
                k.drawLine(815, c + 12.5f, 820, c + 17.5f, bidang); k.drawLine(820, c + 17.5f, 829, c + 7.5f, bidang);
            }
            bidang.setStyle(Paint.Style.FILL); y += l.getHeight() + jarak; n++;
        }
        if (n < urut.size() && !ringkas) satuBaris(k, "dan " + (urut.size() - n) + " lagi", 852, y, 34, 24, SEMI, REDUP, 0, 392, Paint.Align.LEFT);
    }

    private void sambungkan(Canvas k) {
        float y = 272;
        y += paragraf(k, "Hubungkan tablet", 72, y, 460, 50, EKSTRA, PUTIH, 2) + 26;
        paragraf(k, "Ketik kode ini di aplikasi Dasbor pada tablet Anda.", 72, y, 440, 28, SEDANG, PUTIH, 4);
        bidang.setColor(ORANYE); k.drawRect(560, 0, 1280, 720, bidang);
        satuBaris(k, "Kode untuk " + namaTv, 920, 232, 40, 30, SEMI, TINTA, 0, 640, Paint.Align.CENTER);
        satuBaris(k, kode, 920, 276, 185, 168, EKSTRA, TINTA, 10, 700, Paint.Align.CENTER);
        satuBaris(k, "Berlaku 5 menit", 920, 472, 32, 24, SEDANG, TINTA, 0, 640, Paint.Align.CENTER);
    }
}
