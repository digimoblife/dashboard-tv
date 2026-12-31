package id.rumah.dasbor.tablet;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Build;
import android.text.InputType;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;

/** Bentuk dasar tampilan tablet, mengikuti prototipe desain. */
final class Ui {
    static final int TINTA = 0xFF171513, ORANYE = 0xFFFF8A3D, PUTIH = 0xFFFFFFFF, REDUP = 0xFF5F5850, GARIS = 0xFFECEAE7, TEPI = 0xFF8B837A, BAHAYA = 0xFF8A2F12, BIRU_MUDA = 0xFFE3F1FC;
    static final int LEBAR_PENUH = ViewGroup.LayoutParams.MATCH_PARENT, SEPERLUNYA = ViewGroup.LayoutParams.WRAP_CONTENT;
    private Ui() { }

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static Typeface huruf(Context c, int berat) {
        return c.getResources().getFont(berat >= 800 ? R.font.jakarta_800 : berat >= 700 ? R.font.jakarta_700 : berat >= 600 ? R.font.jakarta_600 : R.font.jakarta_500);
    }

    static <T extends TextView> T gaya(T v, float sp, int berat, int warna) {
        v.setTypeface(huruf(v.getContext(), berat)); v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp); v.setTextColor(warna); return v;
    }

    static TextView teks(Context c, String t, float sp, int berat, int warna) { TextView v = gaya(new TextView(c), sp, berat, warna); v.setText(t); return v; }

    static GradientDrawable kotak(Context c, int isi, int garis, float radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(isi); d.setCornerRadius(dp(c, radius)); if (garis != 0) d.setStroke(dp(c, 2), garis); return d;
    }

    static Drawable riak(Context c, Drawable latar, int warna, float radius) { return new RippleDrawable(ColorStateList.valueOf(warna), latar, kotak(c, PUTIH, 0, radius)); }

    static Button tombol(Context c, String t, boolean utama) {
        Button b = gaya(new Button(c, null, 0, 0), 18, 700, utama ? PUTIH : TINTA);
        b.setText(t); b.setGravity(Gravity.CENTER); b.setMinHeight(dp(c, 56)); b.setPadding(dp(c, 26), 0, dp(c, 26), 0); b.setFocusable(true); b.setClickable(true);
        b.setBackground(utama ? riak(c, kotak(c, TINTA, 0, 14), 0x55FFFFFF, 14) : riak(c, kotak(c, PUTIH, TINTA, 14), 0x33171513, 14));
        return b;
    }

    static Button tombolTeks(Context c, String t, int warna) {
        Button b = gaya(new Button(c, null, 0, 0), 16, 600, warna);
        b.setText(t); b.setGravity(Gravity.CENTER); b.setMinHeight(dp(c, 48)); b.setPadding(dp(c, 14), 0, dp(c, 14), 0); b.setFocusable(true); b.setClickable(true);
        b.setBackground(riak(c, null, 0x22171513, 12)); return b;
    }

    static EditText kolom(Context c, String petunjuk) {
        EditText e = gaya(new EditText(c), 18, 500, TINTA);
        e.setHint(petunjuk); e.setHintTextColor(0xFF6F675F); e.setSingleLine(true); e.setMinHeight(dp(c, 56)); e.setPadding(dp(c, 16), 0, dp(c, 16), 0);
        e.setBackground(kotak(c, PUTIH, TEPI, 14)); e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setOnFocusChangeListener((v, ada) -> v.setBackground(kotak(c, PUTIH, ada ? c.getColor(R.color.biru) : TEPI, 14)));
        return e;
    }

    /** Pilihan berjajar; satu yang aktif. Yang namanya panjang mendapat tempat lebih lebar supaya tidak terpotong. */
    static final class Segmen extends LinearLayout {
        private final Button[] b; private int aktif = -2;
        Segmen(Context c, String[] nama, java.util.function.IntConsumer pilih) {
            super(c); setBackground(kotak(c, GARIS, 0, 16)); int q = dp(c, 3); setPadding(q, q, q, q); b = new Button[nama.length];
            for (int i = 0; i < nama.length; i++) {
                int n = i; b[i] = gaya(new Button(c, null, 0, 0), 17, 600, TINTA); b[i].setText(nama[i]); b[i].setGravity(Gravity.CENTER); b[i].setSingleLine(true); b[i].setMinHeight(dp(c, 50)); b[i].setFocusable(true); b[i].setClickable(true);
                b[i].setOnClickListener(v -> pilih.accept(n)); LayoutParams p = ukuran(0, SEPERLUNYA, b[i].getPaint().measureText(nama[i]) + dp(c, 40), q); p.leftMargin = p.rightMargin = p.bottomMargin = q; addView(b[i], p);
            }
            aktifkan(-1);
        }
        void aktifkan(int n) {
            if (n == aktif) return; aktif = n;
            for (int i = 0; i < b.length; i++) { boolean ya = i == n; b[i].setSelected(ya); b[i].setTextColor(ya ? PUTIH : TINTA); b[i].setBackground(riak(getContext(), ya ? kotak(getContext(), TINTA, 0, 11) : null, ya ? 0x55FFFFFF : 0x22171513, 11)); }
        }
    }

    static LinearLayout.LayoutParams ukuran(int lebar, int tinggi, float bobot, int atas) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(lebar, tinggi, bobot); p.topMargin = atas; return p;
    }

    static LinearLayout tumpuk(Context c) { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l; }

    static LinearLayout baris(Context c) { LinearLayout l = new LinearLayout(c); l.setGravity(Gravity.CENTER_VERTICAL); return l; }

    /** Isi dibatasi 760dp dan diletakkan di tengah, supaya nyaman dibaca saat tablet direbahkan. */
    static FrameLayout tengah(Context c, View isi) { return tengah(c, isi, SEPERLUNYA); }

    static FrameLayout tengah(Context c, View isi, int tinggi) {
        FrameLayout f = new FrameLayout(c) {
            @Override protected void onMeasure(int w, int h) {
                int sisa = Math.max(0, MeasureSpec.getSize(w) - dp(c, 760)) / 2; setPadding(sisa, 0, sisa, 0); super.onMeasure(w, h);
            }
        };
        f.addView(isi, new FrameLayout.LayoutParams(LEBAR_PENUH, tinggi)); return f;
    }

    /** Kepala oranye sampai ke balik bilah status; isi menghindari papan ketik dan bilah navigasi. */
    static void pasang(Activity a, LinearLayout akar, View kepala, View navigasi) {
        if (Build.VERSION.SDK_INT >= 30) {
            a.getWindow().setDecorFitsSystemWindows(false);
            akar.setOnApplyWindowInsetsListener((v, in) -> {
                Insets s = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                if (navigasi != null) navigasi.setVisibility(in.isVisible(WindowInsets.Type.ime()) ? View.GONE : View.VISIBLE);
                kepala.setPadding(s.left, s.top, s.right, 0); v.setPadding(0, 0, 0, s.bottom);
                for (int i = 1; i < akar.getChildCount(); i++) akar.getChildAt(i).setPadding(s.left, 0, s.right, 0);
                return WindowInsets.CONSUMED;
            });
        }
        a.setContentView(akar);
    }
}
