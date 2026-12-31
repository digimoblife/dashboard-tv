package id.rumah.dasbor.tv;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import id.rumah.dasbor.inti.Album;
import java.io.File;
import org.json.JSONObject;

/** Menyusun foto menjadi satu gambar siap tampil, di utas belakang. Foto lebar memenuhi bidangnya; foto tegak dan panorama ditampilkan utuh. */
final class Pelukis {
    private static final int KAYU = 0xFF6B432A, MAT = 0xFFF6F5F3, GELAP = 0xFF2B2724, TINTA = 0xFF171513;
    private final Toko toko; private final Drawable fotoAwal;
    private final Paint halus = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG), cat = new Paint(Paint.ANTI_ALIAS_FLAG);

    Pelukis(Toko toko, Drawable fotoAwal) { this.toko = toko; this.fotoAwal = fotoAwal; }

    Bitmap lukis(Adegan a) {
        Bitmap hasil = Bitmap.createBitmap(a.jenis.lebar, a.jenis.tinggi, Bitmap.Config.ARGB_8888); hasil.setDensity(Bitmap.DENSITY_NONE); Canvas k = new Canvas(hasil); k.drawColor(TINTA);
        switch (a.jenis) {
            case MINGGU: break;
            case KOLASE:
                int batas = Album.tegak(a.foto.get(1)) ? 620 : 416; // tanpa foto tegak, bidang kanan dilebarkan
                foto(k, a.foto.get(0), new Rect(12, 12, batas, 354)); foto(k, a.foto.get(1), new Rect(batas + 12, 12, 1268, 708)); foto(k, a.foto.get(2), new Rect(12, 366, batas, 708)); break;
            case BINGKAI:
                k.drawColor(KAYU);
                if (a.kayuPenuh()) {
                    int q = Adegan.TEPI_KAYU, m = Adegan.TEPI_MAT; cat.setColor(MAT); k.drawRect(q, q, 1280 - q, 720 - q, cat); Rect isi = new Rect(m, m, 1280 - m, 720 - m); if (a.foto.isEmpty()) awal(k, isi); else foto(k, a.foto.get(0), isi);
                    bayang(k, q, q, 1280 - q, q + 18, 0, q, 0, q + 18, 0x73); bayang(k, q, q, q + 14, 720 - q, q, 0, q + 14, 0, 0x50); bayang(k, 1280 - q - 14, q, 1280 - q, 720 - q, 1280 - q, 0, 1280 - q - 14, 0, 0x50);
                    gelapBawah(k, isi, 190); break;
                }
                 cat.setColor(MAT); k.drawRect(22, 22, 1258, 698, cat);
                bayang(k, 22, 22, 1258, 42, 0, 22, 0, 42, 0x73); bayang(k, 22, 22, 36, 698, 22, 0, 36, 0, 0x50); bayang(k, 1244, 22, 1258, 698, 1258, 0, 1244, 0, 0x50); bayang(k, 22, 688, 1258, 698, 0, 698, 0, 688, 0x40);
                Rect mat = new Rect(92, 76, 1188, 608);
                Bitmap b = baca(a.foto.get(0), mat); if (b != null) { k.drawBitmap(b, null, muat(b.getWidth(), b.getHeight(), mat), halus); b.recycle(); }
                break;
            default:
                Rect r = new Rect(0, 0, a.jenis.lebar, a.jenis.tinggi);
                if (a.foto.isEmpty()) awal(k, r); else foto(k, a.foto.get(0), r);
                if (a.jenis == Adegan.Jenis.PENUH) gelapBawah(k, r, 240);
        }
        return hasil;
    }

    /** Gambar bawaan 16:9, juga memenuhi bidangnya. */
    private void awal(Canvas k, Rect r) {
        float s = Math.max(r.width() / 16f, r.height() / 9f); int l = Math.round(16 * s), t = Math.round(9 * s), x = r.left - (l - r.width()) / 2, y = r.top - (t - r.height()) / 2;
        synchronized (fotoAwal) { k.save(); k.clipRect(r); fotoAwal.setBounds(x, y, x + l, y + t); fotoAwal.draw(k); k.restore(); }
    }

    /** Supaya jam dan keterangan di atas foto tetap terbaca. */
    private void gelapBawah(Canvas k, Rect r, int tinggi) { cat.setShader(new LinearGradient(0, r.bottom, 0, r.bottom - tinggi, 0xD10F0C0A, 0x000F0C0A, Shader.TileMode.CLAMP)); k.drawRect(r.left, r.bottom - tinggi, r.right, r.bottom, cat); cat.setShader(null); }

    private void bayang(Canvas k, int l, int t, int r, int b, int x0, int y0, int x1, int y1, int pekat) {
        cat.setShader(new LinearGradient(x0, y0, x1, y1, pekat << 24 | 0x28160A, 0x0028160A, Shader.TileMode.CLAMP)); k.drawRect(l, t, r, b, cat); cat.setShader(null);
    }

    /** Memenuhi bidang bila potongannya wajar. Selain itu foto utuh di tengah, dan sisi kosongnya diisi versi buram dari foto yang sama. */
    private void foto(Canvas k, JSONObject f, Rect r) {
        Bitmap b = baca(f, r); cat.setColor(GELAP); k.drawRect(r, cat); if (b == null) return;
        if (Album.penuh(b.getWidth(), b.getHeight(), r.width(), r.height())) { int[] p = Album.potong(b.getWidth(), b.getHeight(), r.width(), r.height()); k.drawBitmap(b, new Rect(p[0], p[1], p[2], p[3]), r, halus); b.recycle(); return; }
        Bitmap kabur = buram(b, r.width(), r.height()); k.save(); k.clipRect(r); k.drawBitmap(kabur, null, r, halus); k.restore(); kabur.recycle();
        k.drawBitmap(b, null, muat(b.getWidth(), b.getHeight(), r), halus); b.recycle();
    }

    private static Rect muat(int l, int t, Rect r) {
        float s = Math.min(r.width() / (float) l, r.height() / (float) t); int w = Math.round(l * s), h = Math.round(t * s), x = r.left + (r.width() - w) / 2, y = r.top + (r.height() - h) / 2;
        return new Rect(x, y, x + w, y + h);
    }

    private Bitmap baca(JSONObject f, Rect r) {
        File berkas = toko.berkasFoto(f.optString("id")); BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(berkas.getPath(), o); if (o.outWidth <= 0) return null;
        float x = r.width() / (float) o.outWidth, y = r.height() / (float) o.outHeight, s = Album.penuh(o.outWidth, o.outHeight, r.width(), r.height()) ? Math.max(x, y) : Math.min(x, y); o.inSampleSize = 1;
        while (s * o.inSampleSize * 2 <= 1) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false; return BitmapFactory.decodeFile(berkas.getPath(), o);
    }

    /** Buram yang ringan untuk TV: kecilkan, ratakan tiga kali, lalu biarkan GPU membesarkannya. */
    static Bitmap buram(Bitmap b, int lebar, int tinggi) {
        int w = 128, h = Math.max(1, Math.round(128f * tinggi / lebar)); if (h > 160) { h = 160; w = Math.max(1, Math.round(160f * lebar / tinggi)); }
        Bitmap kecil = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas k = new Canvas(kecil);
        float s = Math.max(w * 1.1f / b.getWidth(), h * 1.1f / b.getHeight()); RectF r = new RectF(0, 0, b.getWidth() * s, b.getHeight() * s); r.offset((w - r.width()) / 2, (h - r.height()) / 2);
        // Dua langkah, supaya pengecilan besar tidak menyisakan bintik.
        Bitmap tengah = Bitmap.createScaledBitmap(b, Math.max(1, b.getWidth() / 4), Math.max(1, b.getHeight() / 4), true);
        k.drawBitmap(tengah, null, r, new Paint(Paint.FILTER_BITMAP_FLAG)); if (tengah != b) tengah.recycle();
        int[] a = new int[w * h], c = new int[w * h]; kecil.getPixels(a, 0, w, 0, 0, w, h);
        for (int i = 0; i < 3; i++) { ratakan(a, c, w, h, 5); ratakan(c, a, h, w, 5); }
        for (int i = 0; i < a.length; i++) { int p = a[i]; a[i] = 0xFF000000 | (p >> 16 & 255) * 55 / 100 << 16 | (p >> 8 & 255) * 55 / 100 << 8 | (p & 255) * 55 / 100; }
        kecil.setPixels(a, 0, w, 0, 0, w, h); return kecil;
    }

    /** Rata-rata bergeser per baris; hasilnya diputar sehingga panggilan kedua meratakan kolom. */
    private static void ratakan(int[] a, int[] b, int w, int h, int q) {
        int n = 2 * q + 1;
        for (int y = 0; y < h; y++) {
            int m = y * w, R = 0, G = 0, B = 0;
            for (int i = -q; i <= q; i++) { int p = a[m + Math.min(w - 1, Math.max(0, i))]; R += p >> 16 & 255; G += p >> 8 & 255; B += p & 255; }
            for (int x = 0; x < w; x++) {
                b[x * h + y] = 0xFF000000 | R / n << 16 | G / n << 8 | B / n;
                int p = a[m + Math.min(w - 1, x + q + 1)], o = a[m + Math.max(0, x - q)];
                R += (p >> 16 & 255) - (o >> 16 & 255); G += (p >> 8 & 255) - (o >> 8 & 255); B += (p & 255) - (o & 255);
            }
        }
    }
}
