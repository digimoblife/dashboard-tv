package id.rumah.dasbor.tablet;

import static id.rumah.dasbor.tablet.Ui.*;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import id.rumah.dasbor.inti.*;

/** Memilih tema layar TV. TV langsung berganti selama Dasbor terbuka di sana, jadi jendelanya tetap terbuka supaya bisa dibandingkan. */
final class PilihTema {
    private static final Tema[] TEMA = {Tema.ALBUM, Tema.SOBEK};
    private static final String[] NAMA = {"Album", "Kalender sobek"}, KET = {"Foto besar seperti cetakan di album", "Kalender dinding dan kertas catatan"};
    private PilihTema() { }

    static void buka(MainActivity a) {
        Toko toko = Toko.dari(a); LinearLayout l = tumpuk(a), pilihan = new LinearLayout(a); int q = dp(a, 24); l.setPadding(q, q, q, dp(a, 12)); LinearLayout[] kartu = new LinearLayout[TEMA.length];
        TextView h = teks(a, "Tema layar TV", 26, 700, TINTA); h.setAccessibilityHeading(true); l.addView(h); l.addView(teks(a, "Berlaku untuk Dasbor dan Minggu ini. Bingkai foto dan CCTV tidak berubah.", 17, 500, REDUP), ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 4)));
        Runnable tandai = () -> { Tema kini = Tema.dari(toko.data()); for (int i = 0; i < kartu.length; i++) { boolean ya = TEMA[i] == kini; kartu[i].setSelected(ya); kartu[i].setBackground(riak(a, bingkai(a, ya), 0x22171513, 18)); ((TextView) kartu[i].getChildAt(1)).setText(ya ? NAMA[i] + " (dipakai)" : NAMA[i]); } };
        for (int i = 0; i < TEMA.length; i++) {
            Tema t = TEMA[i]; LinearLayout k = kartu[i] = tumpuk(a); int p = dp(a, 12); k.setPadding(p, p, p, p); k.setFocusable(true); k.setClickable(true);
            k.addView(new Pratinjau(a, t), ukuran(LEBAR_PENUH, SEPERLUNYA, 0, 0)); k.addView(teks(a, NAMA[i], 18, 700, TINTA), ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 10))); k.addView(teks(a, KET[i], 16, 500, REDUP), ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 2)));
            k.setOnClickListener(v -> {
                toko.ubah(d -> {
                    long kini = System.currentTimeMillis(); d = Data.setAtur(d, Tema.KUNCI, t.kode, kini);
                    Halaman dulu = Halaman.dari(d, kini); return dulu == Halaman.BINGKAI || dulu == Halaman.CCTV ? Halaman.buka(d, Halaman.BERANDA, kini) : d; // supaya temanya terlihat
                });
                tandai.run(); a.berubah();
            });
            LinearLayout.LayoutParams u = ukuran(0, LEBAR_PENUH, 1, 0); u.leftMargin = i == 0 ? 0 : dp(a, 14); pilihan.addView(k, u);
        }
        tandai.run(); l.addView(pilihan, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 18)));
        Button tutup = tombolTeks(a, "Selesai", TINTA); LinearLayout bawah = baris(a); bawah.setGravity(Gravity.END); bawah.addView(tutup); l.addView(bawah, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 8)));
        ScrollView s = new ScrollView(a); s.addView(l); AlertDialog d = new AlertDialog.Builder(a).setView(s).create(); tutup.setOnClickListener(v -> d.dismiss()); d.show();
        d.getWindow().setBackgroundDrawable(new InsetDrawable(kotak(a, PUTIH, 0, 24), dp(a, 8))); d.getWindow().setLayout(Math.min(dp(a, 680), a.getResources().getDisplayMetrics().widthPixels - dp(a, 32)), SEPERLUNYA);
    }

    private static Drawable bingkai(Context c, boolean ya) { GradientDrawable d = kotak(c, PUTIH, 0, 18); d.setStroke(dp(c, ya ? 3 : 2), ya ? TINTA : GARIS); return d; }

    /** Gambar kecil layar TV, dilukis pada kanvas 320 x 180. */
    private static final class Pratinjau extends View {
        private final Tema tema; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final Path sudut = new Path();
        Pratinjau(Context c, Tema t) { super(c); tema = t; p.setTypeface(huruf(c, 800)); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }

        @Override protected void onMeasure(int w, int h) { int l = MeasureSpec.getSize(w); setMeasuredDimension(l, l * 9 / 16); }

        @Override protected void onDraw(Canvas k) {
            k.scale(getWidth() / 320f, getWidth() / 320f); sudut.rewind(); sudut.addRoundRect(0, 0, 320, 180, 10, 10, Path.Direction.CW); k.clipPath(sudut);
            if (tema == Tema.SOBEK) {
                k.drawColor(0xFF2C6660); isi(k, 10, 8, 101, 173, 0xFFFFFDF7, 0); isi(k, 9, 7, 102, 24, 0xFFC4262E, 0); tulis(k, "17", 55, 84, 62, 0xFF22201D, Paint.Align.CENTER); isi(k, 18, 106, 52, 116, 0xFFC4262E, 0); isi(k, 18, 124, 90, 130, 0xFF6A6258, 0); isi(k, 18, 138, 76, 144, 0xFFCFC6B6, 0);
                tulis(k, "17.30", 108, 45, 44, 0xFFFFF9EC, Paint.Align.LEFT); foto(k, 112, 66, 226, 156, -1.6f); isi(k, 239, 12, 311, 87, 0xFFF8DA72, 1.6f); baris(k, 246, 30, 3, 0xFF3A2C05); isi(k, 239, 97, 311, 169, 0xFFCFE6EA, -1.3f); baris(k, 246, 114, 3, 0xFF0F3540);
            } else {
                k.drawColor(0xFFE9DDCA); foto(k, 22, 12, 188, 126, -1.6f); tulis(k, "17.30", 9, 166, 38, 0xFF2B2118, Paint.Align.LEFT);
                kartu(k, 10, 58); isi(k, 207, 24, 245, 38, 0xFFA8420C, 0); isi(k, 207, 45, 285, 51, 0xFF2B2118, 0); kartu(k, 63, 120); baris(k, 207, 74, 3, 0xFF5E4C3C); kartu(k, 125, 170); baris(k, 207, 136, 2, 0xFF5E4C3C);
            }
        }

        private void isi(Canvas k, float l, float t, float r, float b, int warna, float miring) { p.setColor(warna); k.save(); k.rotate(miring, (l + r) / 2, (t + b) / 2); k.drawRect(l, t, r, b, p); k.restore(); }
        private void kartu(Canvas k, float t, float b) { p.setColor(0xFFFFFDF8); k.drawRoundRect(200, t, 310, b, 6, 6, p); }
        private void baris(Canvas k, float x, float y, int n, int warna) { for (int i = 0; i < n; i++) isi(k, x, y + i * 14, x + (i % 2 == 0 ? 56 : 42), y + i * 14 + 5, warna, 0); }
        private void tulis(Canvas k, String t, float x, float y, float ukuran, int warna, Paint.Align rata) { p.setColor(warna); p.setTextSize(ukuran); p.setTextAlign(rata); k.drawText(t, x, y, p); }

        private void foto(Canvas k, float l, float t, float r, float b, float miring) {
            k.save(); k.rotate(miring, (l + r) / 2, (t + b) / 2); isi(k, l, t, r, b, 0xFFFFFDF8, 0); l += 4; t += 4; r -= 4; b -= 11; float s = t + (b - t) * .56f;
            isi(k, l, t, r, s, 0xFFF1936F, 0); p.setColor(0xFFFFE3A3); k.drawCircle(l + (r - l) * .68f, s - 6, 11, p); isi(k, l, s, r, b - (b - t) * .2f, 0xFF8A4A66, 0); isi(k, l, b - (b - t) * .2f, r, b, 0xFFC97B5E, 0); k.restore();
        }
    }
}
