package id.rumah.dasbor.tv;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.text.*;
import android.view.*;
import id.rumah.dasbor.inti.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

/** Dasar layar yang digambar pada kanvas rancangan: tulisan, lonceng, dan kartu pengingat beserta hitung mundurnya. */
abstract class Kanvas extends View {
    /** Zona waktu sistem TV ini keliru (GMT), jadi selalu disebut jelas. */
    static final ZoneId ZONA = Kalender.ZONA;
    static final int TINTA = 0xFF171513, ORANYE = 0xFFFF8A3D, PUTIH = 0xFFFFFFFF, SEDANG = 0, SEMI = 1, TEBAL = 2, EKSTRA = 3;
    private static final Path LONCENG = lonceng();

    private final Typeface[] huruf;
    final TextPaint cat = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    final Paint bidang = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF kotak = new RectF();
    final Handler utama = new Handler(Looper.getMainLooper());
    final Toko toko;
    private Pengingat.Butir popup; private long popupMulai; private final Runnable hitung = this::hitungMundur; /** Tombol yang sudah dipakai saat ditekan, jadi saat dilepas pun tidak diteruskan. */ int tombolDitelan = -1;

    Kanvas(Context c) {
        super(c); toko = Toko.dari(c);
        huruf = new Typeface[]{getResources().getFont(R.font.jakarta_500), getResources().getFont(R.font.jakarta_600), getResources().getFont(R.font.jakarta_700), getResources().getFont(R.font.jakarta_800)};
        setFocusable(true); setDefaultFocusHighlightEnabled(false);
    }

    // --- Pengingat: muncul 10 detik lalu menutup sendiri, dengan atau tanpa remote.

    /** Dipanggil setelah kartu tertutup, baik sendiri maupun lewat tombol. */
    abstract void popupTertutup();

    final Pengingat.Butir popup() { return popup; }

    final void tampilkan(Pengingat.Butir b, Executor kerja) { popup = b; popupMulai = SystemClock.elapsedRealtime(); kerja.execute(Nada::bunyi); utama.removeCallbacks(hitung); utama.post(hitung); }

    final void lupakanPopup() { popup = null; utama.removeCallbacks(hitung); }

    private void hitungMundur() {
        if (popup == null) return;
        if (sisa() <= 0) { lupakanPopup(); popupTertutup(); return; }
        invalidate(); utama.postDelayed(hitung, 100);
    }

    private long sisa() { return Math.max(0, Pengingat.TAMPIL - (SystemClock.elapsedRealtime() - popupMulai)); }

    /** OK: selesai. Kembali: tunda. Benar bila tombolnya dipakai untuk pengingat. */
    final boolean tombol(KeyEvent e) {
        int t = e.getKeyCode(); if (e.getAction() == KeyEvent.ACTION_UP && t == tombolDitelan) { tombolDitelan = -1; return true; }
        boolean ok = t == KeyEvent.KEYCODE_DPAD_CENTER || t == KeyEvent.KEYCODE_ENTER || t == KeyEvent.KEYCODE_NUMPAD_ENTER, kembali = t == KeyEvent.KEYCODE_BACK;
        if (popup == null || e.getAction() != KeyEvent.ACTION_DOWN || !ok && !kembali) return t == tombolDitelan;
        tombolDitelan = t; if (ok) toko.ingat().selesai(popup); else toko.ingat().tunda(popup);
        lupakanPopup(); popupTertutup(); return true;
    }

    /** Ukuran kartu: besar untuk layar Dasbor, ringkas untuk di atas aplikasi lain. Teks terkecil tetap 22. */
    enum Kartu {
        BESAR(920, 52, 44, 92, 30, 58, 26, 64, 24, 28), RINGKAS(680, 32, 28, 60, 24, 38, 22, 52, 22, 22);
        final int lebar, tepi, atas, ikon, kepala, judul, tombol, tinggiTombol, ket, sudut;
        Kartu(int lebar, int tepi, int atas, int ikon, int kepala, int judul, int tombol, int tinggiTombol, int ket, int sudut) { this.lebar = lebar; this.tepi = tepi; this.atas = atas; this.ikon = ikon; this.kepala = kepala; this.judul = judul; this.tombol = tombol; this.tinggiTombol = tinggiTombol; this.ket = ket; this.sudut = sudut; }
        int kiriTeks() { return tepi + ikon + (this == BESAR ? 36 : 22); }
    }

    private StaticLayout judulKartu(Kartu u, Pengingat.Butir b) {
        gaya(u.judul, EKSTRA, TINTA, -u.judul / 58f);
        return StaticLayout.Builder.obtain(b.judul, 0, b.judul.length(), cat, u.lebar - u.tepi - u.kiriTeks()).setIncludePad(false).setMaxLines(3).setEllipsize(TextUtils.TruncateAt.END).setLineSpacing(0, .94f).build();
    }

    private static float tinggi(Kartu u, StaticLayout judul) { return u.atas + u.kepala + 16 + judul.getHeight() + u.atas * .68f + u.tinggiTombol + u.atas * .55f + u.ket + 8 + u.atas; }

    final float tinggiKartu(Kartu u, Pengingat.Butir b) { return tinggi(u, judulKartu(u, b)); }

    /** Menggambar kartu dengan sudut kiri atas di (x, y). */
    final void lukisKartu(Canvas k, Kartu u, float x, float y) {
        StaticLayout j = judulKartu(u, popup); float tinggi = tinggi(u, j), kanan = x + u.lebar, bawah = y + tinggi, teks = x + u.kiriTeks(); long sisa = sisa(); int lebar = u.lebar - u.tepi - u.kiriTeks();
        k.save(); Path p = new Path(); kotak.set(x, y, kanan, bawah); p.addRoundRect(kotak, u.sudut, u.sudut, Path.Direction.CW); bidang.setStyle(Paint.Style.FILL); bidang.setColor(ORANYE); k.drawPath(p, bidang); k.clipPath(p);
        bidang.setColor(0xFFD96A20); k.drawRect(x, bawah - 12, kanan, bawah, bidang); bidang.setColor(TINTA); k.drawRect(x, bawah - 12, x + (float) u.lebar * sisa / Pengingat.TAMPIL, bawah, bidang); k.restore();
        lukisLonceng(k, x + u.tepi, y + u.atas, u.ikon, 2); y += u.atas; String kepala = popup.coba ? "Mencoba pengingat" : "Pengingat pukul " + jam(popup.asli) + (popup.waktu == popup.asli ? "" : ", tadi ditunda");
        satuBaris(k, kepala, teks, y, u.kepala + 8, u.kepala, SEMI, TINTA, 0, lebar, Paint.Align.LEFT); y += u.kepala + 16;
        gaya(u.judul, EKSTRA, TINTA, -u.judul / 58f); lukis(k, j, teks, y); y += j.getHeight() + u.atas * .68f;
        float x2 = tombolKartu(k, u, "OK: selesai", teks, y, true) + 14; tombolKartu(k, u, "Kembali: tunda 10 menit", x2, y, false); y += u.tinggiTombol + u.atas * .55f;
        satuBaris(k, "Menutup sendiri dalam " + Math.max(1, (sisa + 999) / 1000) + " detik", teks, y, u.ket + 8, u.ket, SEMI, TINTA, 0, lebar, Paint.Align.LEFT);
    }

    private float tombolKartu(Canvas k, Kartu u, String t, float x, float y, boolean isi) {
        gaya(u.tombol, TEBAL, TINTA, 0); float kanan = x + cat.measureText(t) + u.tepi; kotak.set(x + 1.5f, y + 1.5f, kanan - 1.5f, y + u.tinggiTombol - 1.5f);
        bidang.setColor(TINTA); bidang.setStrokeWidth(3); bidang.setStyle(isi ? Paint.Style.FILL_AND_STROKE : Paint.Style.STROKE); k.drawRoundRect(kotak, 13, 13, bidang); bidang.setStyle(Paint.Style.FILL);
        satuBaris(k, t, (x + kanan) / 2, y, u.tinggiTombol, u.tombol, TEBAL, isi ? PUTIH : TINTA, 0, 500, Paint.Align.CENTER); return kanan;
    }

    // --- Alat gambar

    private static Path lonceng() {
        Path p = new Path(); p.moveTo(6, 9); p.arcTo(new RectF(6, 3, 18, 15), 180, 180); p.cubicTo(18, 15, 20.5f, 16.5f, 20.5f, 16.5f); p.lineTo(3.5f, 16.5f); p.cubicTo(3.5f, 16.5f, 6, 15, 6, 9);
        p.moveTo(10, 20.5f); p.quadTo(12, 23.07f, 14, 20.5f); return p;
    }

    final void lukisLonceng(Canvas k, float x, float y, float ukuran, float tebal) {
        k.save(); k.translate(x, y); k.scale(ukuran / 24, ukuran / 24); bidang.setColor(TINTA); bidang.setStyle(Paint.Style.STROKE); bidang.setStrokeWidth(tebal); bidang.setStrokeCap(Paint.Cap.ROUND); bidang.setStrokeJoin(Paint.Join.ROUND);
        k.drawPath(LONCENG, bidang); bidang.setStyle(Paint.Style.FILL); k.restore();
    }

    /** Satu baris pada garis dasar y; yang terlalu panjang diringkas. */
    final void tulis(Canvas k, String t, float x, float y, float ukuran, int berat, int warna, float lebar) { tulis(k, t, x, y, ukuran, berat, warna, 0, lebar, Paint.Align.LEFT); }
    final void tulis(Canvas k, String t, float x, float y, float ukuran, int berat, int warna, float jarak, float lebar, Paint.Align rata) {
        gaya(ukuran, berat, warna, jarak); cat.setTextAlign(rata); k.drawText(TextUtils.ellipsize(t, cat, lebar, TextUtils.TruncateAt.END).toString(), x, y, cat); cat.setTextAlign(Paint.Align.LEFT);
    }

    final float lebar(String t, float ukuran, int berat) { gaya(ukuran, berat, TINTA, 0); return cat.measureText(t); }

    final Typeface huruf(int berat) { return huruf[berat]; }

    static String jam(ZonedDateTime t) { return String.format(Locale.ROOT, "%02d.%02d", t.getHour(), t.getMinute()); }
    static String jam(long ms) { return jam(Instant.ofEpochMilli(ms).atZone(ZONA)); }

    final void gaya(float ukuran, int berat, int warna, float jarak) {
        cat.setTypeface(huruf[berat]); cat.setTextSize(ukuran); cat.setColor(warna); cat.setLetterSpacing(jarak / ukuran);
    }

    final void satuBaris(Canvas k, String t, float x, float atas, float tinggi, float ukuran, int berat, int warna, float jarak, float lebar, Paint.Align rata) {
        gaya(ukuran, berat, warna, jarak); cat.setTextAlign(rata);
        Paint.FontMetrics m = cat.getFontMetrics();
        k.drawText(TextUtils.ellipsize(t, cat, lebar, TextUtils.TruncateAt.END).toString(), x, atas + (tinggi - (m.descent - m.ascent)) / 2 - m.ascent, cat);
        cat.setTextAlign(Paint.Align.LEFT);
    }

    final float paragraf(Canvas k, String t, float x, float y, int lebar, float ukuran, int berat, int warna, int maks) {
        StaticLayout l = susun(t, lebar, ukuran, berat, warna, maks); lukis(k, l, x, y); return l.getHeight();
    }

    final StaticLayout susun(String t, int lebar, float ukuran, int berat, int warna, int maks) {
        gaya(ukuran, berat, warna, 0);
        return StaticLayout.Builder.obtain(t, 0, t.length(), cat, lebar).setIncludePad(false).setMaxLines(maks).setEllipsize(TextUtils.TruncateAt.END).build();
    }

    static void lukis(Canvas k, StaticLayout l, float x, float y) { k.save(); k.translate(x, y); l.draw(k); k.restore(); }
}
