package id.rumah.dasbor.tv;

import android.graphics.*;
import android.text.StaticLayout;
import id.rumah.dasbor.inti.*;
import java.time.*;
import java.util.*;
import org.json.JSONObject;

/**
 * Tema Kalender sobek: lembar kalender dinding, foto yang ditempel, dan kertas catatan.
 * Semua yang diam dan berbayang dilukis sekali di gambar latar; yang digambar tiap kali hanya tulisannya, supaya pergantian foto tetap ringan.
 */
final class Sobek {
    enum Warna {
        SIANG(0xFF2C6660, 0xFFFFF9EC, 0xFFFFFDF7, 0xFFECE6DA, 0xFFD5CDBE, 0xFF22201D, 0xFF6A6258, 0xFFC4262E, 0xFFC4262E, 0xFF9C1B22, 0xFFFFFFFF, 0xFFCFC6B6, 0xFFF8DA72, 0xFF3A2C05, 0xFF66530F, 0xFFCFE6EA, 0xFF0F3540, 0xFF0C5A6B, 0xFFFF8A3D, 0xD9E9D9A6),
        MALAM(0xFF101D1B, 0xFFEFE6D6, 0xFF35302A, 0xFF2A2621, 0xFF211E1A, 0xFFF5ECDD, 0xFFC4B8A5, 0xFFFF9C8F, 0xFF7E1E24, 0xFF5E1418, 0xFFFFE9E4, 0xFF5C544A, 0xFF57481B, 0xFFFBEBB5, 0xFFD2BE7C, 0xFF1D3D46, 0xFFDDF0F4, 0xFF9AD3E0, 0xFFE67C33, 0xD96E6446);

        /** diDinding: tulisan yang langsung di atas dinding. tumpuk: tepi lembar di bawahnya. pita: jepitan merah di atas kalender. */
        final int dinding, diDinding, kertas, tumpuk, tumpukBawah, teks, redam, merah, pita, pitaGelap, diPita, garis, kuning, diKuning, redamKuning, biru, diBiru, jamBiru, label, selotip;
        Warna(int dinding, int diDinding, int kertas, int tumpuk, int tumpukBawah, int teks, int redam, int merah, int pita, int pitaGelap, int diPita, int garis, int kuning, int diKuning, int redamKuning, int biru, int diBiru, int jamBiru, int label, int selotip) {
            this.dinding = dinding; this.diDinding = diDinding; this.kertas = kertas; this.tumpuk = tumpuk; this.tumpukBawah = tumpukBawah; this.teks = teks; this.redam = redam; this.merah = merah; this.pita = pita; this.pitaGelap = pitaGelap; this.diPita = diPita; this.garis = garis;
            this.kuning = kuning; this.diKuning = diKuning; this.redamKuning = redamKuning; this.biru = biru; this.diBiru = diBiru; this.jamBiru = jamBiru; this.label = label; this.selotip = selotip;
        }
        static Warna pada(Suasana s) { return s == Suasana.MALAM ? MALAM : SIANG; }
    }

    /** Bidang yang berubah saat foto berganti, termasuk bayangannya; di luar itu gambar latarnya selalu sama. */
    static final Rect BIDANG_FOTO = new Rect(405, 186, 948, 720);
    /** Kertas catatan: kiri, atas, lebar, tinggi, kemiringan. Tanpa kalender, satu kertas panjang untuk tugas. */
    private static final float[] KUNING = {954, 46, 294, 306, 1.6f}, BIRU = {954, 386, 294, 288, -1.3f}, PANJANG = {954, 46, 294, 626, 1};
    private static final int KIRI = 68, KANAN = 376, TENGAH = 222, TINTA_LABEL = 0xFF2B1206;

    // --- Gambar latar, dilukis di utas belakang

    static void latar(Canvas k, Warna w, boolean kalender) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); k.drawColor(w.dinding);
        lembar(k, p, 56, 80, 404, 692, w.tumpukBawah, 16, 8); p.setColor(w.tumpuk); k.drawRect(52, 80, 400, 687, p);
        Path a = new Path(); a.moveTo(48, 80); a.lineTo(396, 80); a.lineTo(396, 642); a.lineTo(356, 682); a.lineTo(48, 682); a.close(); p.setColor(w.kertas); k.drawPath(a, p);
        a.rewind(); a.moveTo(356, 682); a.lineTo(358, 644); a.lineTo(396, 642); a.close(); p.setColor(w.tumpukBawah); k.drawPath(a, p);
        p.setColor(w.pita); k.drawRoundRect(40, 30, 404, 92, 8, 8, p); p.setColor(w.pitaGelap); k.drawRect(40, 84, 404, 98, p); k.drawCircle(70, 58, 9, p); k.drawCircle(374, 58, 9, p);
        if (kalender) { putus(k, p, w.garis, KIRI, KANAN, 388); catatan(k, p, KUNING, w.kuning, 0xFFC4262E); catatan(k, p, BIRU, w.biru, 0xFF1C5FA8); } else catatan(k, p, PANJANG, w.kuning, 0xFFC4262E);
    }

    /** Selotip di tepi atas foto; kanvasnya sudah miring mengikuti foto. */
    static void selotip(Canvas k, Warna w, float tengah, float atas) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(w.selotip); k.save(); k.rotate(-3, tengah, atas); k.drawRect(tengah - 58, atas - 19, tengah + 58, atas + 15, p); k.restore();
    }

    private static void lembar(Canvas k, Paint p, float l, float t, float r, float b, int warna, float sebar, float turun) { p.setColor(warna); p.setShadowLayer(sebar, 0, turun, 0x59000000); k.drawRect(l, t, r, b, p); p.clearShadowLayer(); }

    private static void putus(Canvas k, Paint p, int warna, float l, float r, float y) { p.setColor(warna); for (float x = l + 2; x <= r - 2; x += 12) k.drawCircle(x, y, 1.8f, p); }

    private static void catatan(Canvas k, Paint p, float[] c, int warna, int paku) {
        k.save(); putar(k, c); lembar(k, p, c[0], c[1], c[0] + c[2], c[1] + c[3], warna, 10, 5); k.restore(); float x = c[0] + c[2] / 2, y = c[1] + 5;
        p.setColor(paku); p.setShadowLayer(4, 1, 3, 0x66000000); k.drawCircle(x, y, 11, p); p.clearShadowLayer(); p.setColor(0x73FFFFFF); k.drawCircle(x - 3, y - 3, 4, p);
    }

    private static void putar(Canvas k, float[] c) { k.rotate(c[4], c[0] + c[2] / 2, c[1] + c[3] / 2); }

    // --- Tulisan

    private final LayarDasbor y; private Warna w;

    Sobek(LayarDasbor y) { this.y = y; }

    void beranda(Canvas k, ZonedDateTime kini, Suasana s, boolean kalender) {
        w = Warna.pada(s); LocalDate hariIni = kini.toLocalDate(); boolean minggu = hariIni.getDayOfWeek() == DayOfWeek.SUNDAY;
        y.tulis(k, LayarDasbor.jam(kini), 420, 174, 168, Kanvas.EKSTRA, w.diDinding, -5.5f, 540, Paint.Align.LEFT);
        tengah(k, LayarDasbor.BULAN[hariIni.getMonthValue() - 1] + " " + hariIni.getYear(), 67, 28, Kanvas.TEBAL, w.diPita);
        if (kalender) {
            tengah(k, LayarDasbor.namaHari(hariIni), 142, 40, Kanvas.EKSTRA, minggu ? w.merah : w.teks); angka(k, hariIni.getDayOfMonth(), 332, 240, minggu ? w.merah : w.teks); tengah(k, Kalender.pasaran(hariIni), 371, 24, Kanvas.SEMI, w.redam);
            hariIni(k, kini, s); mendatang(k, hariIni, s);
        } else { tengah(k, LayarDasbor.namaHari(hariIni), 188, 54, Kanvas.EKSTRA, minggu ? w.merah : w.teks); angka(k, hariIni.getDayOfMonth(), 460, 320, minggu ? w.merah : w.teks); tengah(k, Kalender.pasaran(hariIni), 524, 32, Kanvas.SEMI, w.redam); }
        if (!y.ingat.isEmpty()) pengingat(k, hariIni);
        tugas(k, kalender ? KUNING : PANJANG, hariIni);
    }

    private void tengah(Canvas k, String t, float dasar, float ukuran, int berat, int warna) { y.tulis(k, t, TENGAH, dasar, ukuran, berat, warna, 0, 320, Paint.Align.CENTER); }

    /** Angka lebar seperti 28 dikecilkan supaya tetap di dalam lembarnya. */
    private void angka(Canvas k, int n, float dasar, float ukuran, int warna) { ukuran = Math.min(ukuran, ukuran * 300 / y.lebar("" + n, ukuran, Kanvas.EKSTRA)); y.tulis(k, "" + n, TENGAH - ukuran / 40, dasar, ukuran, Kanvas.EKSTRA, warna, -ukuran / 20, 400, Paint.Align.CENTER); }

    /** Sisa hari ini di lembar kalender: acara berikutnya ditonjolkan, lalu acara lain yang belum selesai. */
    private void hariIni(Canvas k, ZonedDateTime kini, Suasana s) {
        long ms = kini.toInstant().toEpochMilli(); LocalDate d = kini.toLocalDate(); Kalender.Berikutnya b = Kalender.berikutnya(y.acara, ms, Kanvas.ZONA); if (b != null && b.hariLagi > 0) b = null;
        List<Kalender.Acara> l = Kalender.pada(y.acara, d, Kanvas.ZONA); l.removeIf(a -> a.selesai <= ms && a.mulai < ms); boolean label = !y.ingat.isEmpty(); float dasar = 430, batas = label ? 582 : 638;
        if (b != null) {
            l.remove(b.acara); y.tulis(k, b.sisa(), KIRI, 424, 22, Kanvas.SEMI, w.redam, KANAN - KIRI); y.tulis(k, b.acara.jam(d, Kanvas.ZONA), KIRI - 2, 476, 54, Kanvas.EKSTRA, w.merah, -1, 300, Paint.Align.LEFT);
            float lebar = y.lebar(b.acara.judul, 28, Kanvas.TEBAL); if (lebar <= KANAN - KIRI) { y.tulis(k, b.acara.judul, KIRI, 514, 28, Kanvas.TEBAL, w.teks, KANAN - KIRI); dasar = 558; } else dasar = Math.min(batas, 488 + y.paragraf(k, b.acara.judul, KIRI, 488, KANAN - KIRI, 25, Kanvas.TEBAL, w.teks, 2) + (label ? 28 : 34));
        } else if (l.isEmpty()) { y.paragraf(k, "Tidak ada acara lagi\nhari ini", KIRI, 408, KANAN - KIRI, 26, Kanvas.SEMI, w.redam, 2); return; }
        for (int i = 0; i < l.size() && dasar <= batas; i++, dasar += 38) {
            if (dasar + 38 > batas && i < l.size() - 1) { y.tulis(k, (i == 0 ? "" : "dan ") + (l.size() - i) + (i == 0 && b == null ? " acara" : " acara lagi"), KIRI, dasar, 22, Kanvas.SEMI, w.redam, KANAN - KIRI); return; }
            Kalender.Acara a = l.get(i); String jam = a.jam(d, Kanvas.ZONA); float x = KIRI + 20 + y.lebar(jam, 22, Kanvas.SEMI) + 12; y.titik(k, s.titik(a.warna), KIRI + 6, dasar - 8); y.tulis(k, jam, KIRI + 20, dasar, 22, Kanvas.SEMI, w.redam, 110); y.tulis(k, a.judul, x, dasar, 24, Kanvas.SEMI, w.teks, KANAN - x);
        }
    }

    /** Label oranye yang menempel di kaki lembar kalender. */
    private void pengingat(Canvas k, LocalDate hariIni) {
        Pengingat.Butir b = y.ingat.get(0); String t = LayarDasbor.kapan(b, hariIni) + "  " + b.judul; k.save(); k.rotate(-1.2f, TENGAH, 634);
        y.bidang.setStyle(Paint.Style.FILL); y.bidang.setColor(w.label); k.drawRect(56, 594, 388, 674, y.bidang);
        if (y.lebar(t, 25, Kanvas.TEBAL) <= 304) { y.tulis(k, t, 70, 627, 25, Kanvas.TEBAL, TINTA_LABEL, 304); y.tulis(k, y.ketIngat, 70, 659, 22, Kanvas.SEMI, 0xFF3F1C09, 304); } else y.paragraf(k, t, 70, 602, 304, 24, Kanvas.TEBAL, TINTA_LABEL, 2);
        k.restore();
    }

    private void tugas(Canvas k, float[] c, LocalDate hariIni) {
        k.save(); putar(k, c); float x = c[0] + 22, atas = c[1] + 72, batas = c[1] + c[3] - 16; int dalam = (int) c[2] - 44, n = 0; y.tulis(k, "Tugas", x, c[1] + 52, 30, Kanvas.EKSTRA, w.diKuning, dalam);
        List<JSONObject> l = y.tugasTampil(hariIni); if (l.isEmpty()) y.paragraf(k, "Belum ada tugas. Tambahkan dari tablet.", x, atas, dalam, 24, Kanvas.SEMI, w.redamKuning, 3);
        for (JSONObject t : l) {
            boolean beres = t.optBoolean("selesai"); int warna = beres ? w.redamKuning : w.diKuning; StaticLayout s = null;
            for (int baris = 2; baris > 0; baris--) { s = y.susun(t.optString("judul"), dalam - 34, 24, Kanvas.SEMI, warna, baris); if (atas + s.getHeight() <= (n == l.size() - 1 ? batas : batas - 32)) break; s = null; }
            if (s == null) break;
            centang(k, x, atas + 4, beres, warna); y.gaya(24, Kanvas.SEMI, warna, 0); y.cat.setStrikeThruText(beres); LayarDasbor.lukis(k, s, x + 34, atas); y.cat.setStrikeThruText(false); atas += s.getHeight() + 10; n++;
        }
        if (n < l.size()) y.tulis(k, "dan " + (l.size() - n) + " lagi", x + 34, atas + 21, 22, Kanvas.SEMI, w.redamKuning, dalam - 34); k.restore();
    }

    private void centang(Canvas k, float x, float t, boolean beres, int warna) {
        Paint p = y.bidang; p.setColor(warna); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f); k.drawRoundRect(x + 1, t + 1, x + 21, t + 21, 4, 4, p);
        if (beres) { p.setStrokeWidth(3.5f); p.setStrokeCap(Paint.Cap.ROUND); k.drawLine(x + 5, t + 11, x + 10, t + 17, p); k.drawLine(x + 10, t + 17, x + 23, t - 1, p); } p.setStyle(Paint.Style.FILL);
    }

    /** Acara mulai besok di kertas biru: jam di atas, judul di bawahnya, supaya judul panjang tetap terbaca. */
    private void mendatang(Canvas k, LocalDate hariIni, Suasana s) {
        float[] c = BIRU; k.save(); putar(k, c); float x = c[0] + 22, atas = c[1] + 24, batas = c[1] + c[3] - 12; int dalam = (int) c[2] - 44; boolean ada = false;
        if (y.peringatan != null) atas += y.paragraf(k, y.peringatan, x, atas, dalam, 22, Kanvas.SEMI, w.jamBiru, 2) + 8;
        for (int i = 1; i < 8; i++) {
            LocalDate d = hariIni.plusDays(i); List<Kalender.Acara> l = Kalender.pada(y.acara, d, Kanvas.ZONA); if (l.isEmpty()) continue;
            if (atas + 34 + 58 + (l.size() > 1 ? 30 : 0) > batas) break; // hari yang tidak muat satu acara pun tidak usah dimulai
            ada = true; y.tulis(k, i == 1 ? "Besok, " + LayarDasbor.namaHari(d) : LayarDasbor.namaHari(d) + ", " + LayarDasbor.tanggal(d), x, atas + 20, 23, Kanvas.EKSTRA, w.diBiru, dalam); atas += 34; int n = 0;
            for (Kalender.Acara a : l) {
                StaticLayout t = null; for (int baris = 2; baris > 0; baris--) { t = y.susun(a.judul, dalam, 24, Kanvas.SEMI, w.diBiru, baris); if (atas + 28 + t.getHeight() <= (n == l.size() - 1 ? batas : batas - 30)) break; t = null; }
                if (t == null) break;
                y.titik(k, s.titik(a.warna), x + 6, atas + 14); y.tulis(k, a.jam(d, Kanvas.ZONA), x + 20, atas + 22, 22, Kanvas.TEBAL, w.jamBiru, dalam - 20); y.gaya(24, Kanvas.SEMI, w.diBiru, 0); LayarDasbor.lukis(k, t, x, atas + 28); atas += 28 + t.getHeight() + 8; n++;
            }
            if (n < l.size()) { y.tulis(k, "dan " + (l.size() - n) + " acara lagi", x, atas + 20, 22, Kanvas.SEMI, w.jamBiru, dalam); break; } atas += 6;
        }
        if (!ada && y.peringatan == null) y.paragraf(k, "Belum ada acara sampai sepekan ke depan", x, atas, dalam, 24, Kanvas.SEMI, w.diBiru, 3); k.restore();
    }

    /** Tujuh lembar kalender kecil; hari ini berkepala merah. */
    void minggu(Canvas k, ZonedDateTime kini, Suasana s, String ket) {
        w = Warna.pada(s); y.satuBaris(k, "Minggu ini", 44, 34, 56, 46, Kanvas.EKSTRA, w.diDinding, -1, 500, Paint.Align.LEFT); y.satuBaris(k, LayarDasbor.jam(kini), 1236, 34, 56, 46, Kanvas.EKSTRA, w.diDinding, -1, 300, Paint.Align.RIGHT);
        if (ket != null) y.satuBaris(k, ket, 1080, 42, 40, 24, Kanvas.SEMI, w.diDinding, 0, 700, Paint.Align.RIGHT);
        LocalDate hariIni = kini.toLocalDate(), senin = hariIni.minusDays(hariIni.getDayOfWeek().getValue() - 1); float lebar = (1192 - 6 * 10) / 7f; Paint p = y.bidang; p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 7; i++) {
            LocalDate d = senin.plusDays(i); boolean ini = d.equals(hariIni); float x = 44 + i * (lebar + 10); int dalam = (int) lebar - 26, tinta = ini ? w.diPita : i == 6 ? w.merah : w.teks;
            lembar(k, p, x, 114, x + lebar, 684, w.kertas, ini ? 16 : 8, ini ? 8 : 4); p.setColor(w.pita); k.drawRect(x, 112, x + lebar, ini ? 226 : 128, p); p.setColor(w.pitaGelap); k.drawRect(x, ini ? 222 : 124, x + lebar, ini ? 226 : 128, p);
            y.satuBaris(k, LayarDasbor.HARI[i], x + 13, 134, 28, 22, Kanvas.SEMI, tinta, 0, dalam, Paint.Align.LEFT); y.satuBaris(k, "" + d.getDayOfMonth(), x + 12, 162, 54, 50, Kanvas.EKSTRA, tinta, -1, dalam, Paint.Align.LEFT); if (!ini) putus(k, p, w.garis, x + 13, x + lebar - 13, 225);
            y.acaraHari(k, kini, d, x, 238, dalam, w.teks, w.redam);
        }
    }
}
