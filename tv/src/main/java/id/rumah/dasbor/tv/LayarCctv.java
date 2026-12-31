package id.rumah.dasbor.tv;

import android.graphics.*;
import android.text.*;
import id.rumah.dasbor.inti.*;
import java.time.*;
import java.util.List;

/** Tulisan di halaman CCTV. Videonya sendiri ada di belakang (Video), jadi bidangnya tidak boleh dicat selama kamera hidup. */
final class LayarCctv {
    private static final int GELAP = 0xD9171513, HIJAU = 0xFF4CD07D;
    private final LayarDasbor l;
    LayarCctv(LayarDasbor l) { this.l = l; }

    /** sisa: menit sebelum kembali ke Dasbor, 0 bila tidak ditampilkan. */
    void lukis(Canvas k, ZonedDateTime kini, Suasana s, List<Cctv.Kamera> kamera, Video video, boolean adaSandi, long sisa) {
        boolean dua = kamera.size() > 1; k.save();
        for (int i = 0; i < kamera.size(); i++) if (hidup(video, adaSandi, i)) k.clipOutRect(Video.letak(i, kamera.size()));
        k.drawColor(dua ? s.latar : Kanvas.TINTA); if (dua) cetakan(k, s, kamera); k.restore();
        for (int i = 0; i < kamera.size(); i++) if (!hidup(video, adaSandi, i)) kosong(k, Video.letak(i, kamera.size()), kamera.get(i), adaSandi, video.keadaan(i));
        if (dua) { bawah(k, kini, s); return; }
        boolean hidup = hidup(video, adaSandi, 0); String nama = kamera.get(0).nama + (hidup ? ", live" : ""); float lebar = l.lebar(nama, 28, Kanvas.TEBAL);
        pil(k, 40, 36, 40 + lebar + (hidup ? 76 : 48), 92); if (hidup) l.titik(k, HIJAU, 68, 64, 8); l.satuBaris(k, nama, hidup ? 90 : 64, 36, 56, 28, Kanvas.TEBAL, Kanvas.PUTIH, 0, 800, Paint.Align.LEFT);
        String jam = Kanvas.jam(kini); lebar = l.lebar(jam, 40, Kanvas.TEBAL); pil(k, 40, 616, 40 + lebar + 48, 684); l.satuBaris(k, jam, 64, 616, 68, 40, Kanvas.TEBAL, Kanvas.PUTIH, 0, 300, Paint.Align.LEFT);
        if (sisa > 0) { String t = kembali(sisa); lebar = l.lebar(t, 22, Kanvas.SEMI); pil(k, 1240 - lebar - 44, 632, 1240, 684); l.satuBaris(k, t, 1218, 632, 52, 22, Kanvas.SEMI, Kanvas.PUTIH, 0, 700, Paint.Align.RIGHT); }
    }

    static String kembali(long sisa) { return "Kembali ke Dasbor " + sisa + " menit lagi"; }

    private static boolean hidup(Video v, boolean adaSandi, int ke) { return adaSandi && v.keadaan(ke) == Kamera.Keadaan.HIDUP; }

    private void pil(Canvas k, float kiri, float atas, float kanan, float bawah) { l.bidang.setStyle(Paint.Style.FILL); l.bidang.setColor(GELAP); l.kotak.set(kiri, atas, kanan, bawah); k.drawRoundRect(l.kotak, 18, 18, l.bidang); }

    /** Dua kamera tampil seperti dua cetakan foto yang berjajar. */
    private void cetakan(Canvas k, Suasana s, List<Cctv.Kamera> kamera) {
        for (int i = 0; i < 2; i++) {
            RectF v = Video.letak(i, 2); l.bidang.setStyle(Paint.Style.FILL); l.bidang.setColor(s.cetak); l.bidang.setShadowLayer(18, 0, 7, 0x522A1608); k.drawRect(v.left - 16, v.top - 16, v.right + 16, v.bottom + 58, l.bidang); l.bidang.clearShadowLayer();
            l.satuBaris(k, kamera.get(i).nama, v.left + 4, v.bottom + 4, 50, 26, Kanvas.TEBAL, 0xFF2B2118, 0, 500, Paint.Align.LEFT);
        }
    }

    private void bawah(Canvas k, ZonedDateTime kini, Suasana s) {
        LocalDate hariIni = kini.toLocalDate(); l.tulis(k, Kanvas.jam(kini), 36, 620, 124, Kanvas.EKSTRA, s.teks, -4, 380, Paint.Align.LEFT); l.tulis(k, LayarDasbor.namaHari(hariIni) + ", " + LayarDasbor.tanggal(hariIni), 42, 664, 26, Kanvas.SEMI, s.redam, 376);
        if (!l.ingat.isEmpty()) { k.save(); k.translate(0, -12); l.kotakPengingat(k, hariIni); k.restore(); }
        if (l.adaKalender) { k.save(); k.translate(0, 440); l.berikutnya(k, Kalender.berikutnya(l.acara, kini.toInstant().toEpochMilli(), Kanvas.ZONA)); k.restore(); }
    }

    /** Pengganti video selama kameranya belum atau tidak hidup, supaya gambar lama tidak dikira masih berjalan. */
    private void kosong(Canvas k, RectF r, Cctv.Kamera kamera, boolean adaSandi, Kamera.Keadaan keadaan) {
        l.bidang.setStyle(Paint.Style.FILL); l.bidang.setColor(Kanvas.TINTA); k.drawRect(r, l.bidang); String t, ket;
        if (!adaSandi) { t = "Kamera belum bisa dibuka"; ket = "Isi nama pengguna dan kata sandi kamera di tablet, tab CCTV."; }
        else switch (keadaan) {
            case DITOLAK: t = "Kamera menolak kata sandinya"; ket = "Perbaiki nama pengguna atau kata sandi di tablet, tab CCTV."; break;
            case PUTUS: t = "Kamera tidak menjawab"; ket = "Mencoba menyambung lagi…"; break;
            default: t = "Menyambung ke " + kamera.nama + "…"; ket = "";
        }
        boolean besar = r.width() > 1000; int lebar = (int) r.width() - 80; StaticLayout a = tengah(t, lebar, besar ? 40 : 28, Kanvas.TEBAL, Kanvas.PUTIH), b = tengah(ket, lebar, besar ? 26 : 22, Kanvas.SEMI, 0xFFCDBDAB); float y = r.centerY() - (a.getHeight() + 14 + b.getHeight()) / 2f;
        l.gaya(besar ? 40 : 28, Kanvas.TEBAL, Kanvas.PUTIH, 0); Kanvas.lukis(k, a, r.left + 40, y); l.gaya(besar ? 26 : 22, Kanvas.SEMI, 0xFFCDBDAB, 0); Kanvas.lukis(k, b, r.left + 40, y + a.getHeight() + 14);
    }

    private StaticLayout tengah(String t, int lebar, float ukuran, int berat, int warna) { l.gaya(ukuran, berat, warna, 0); return StaticLayout.Builder.obtain(t, 0, t.length(), l.cat, lebar).setIncludePad(false).setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(3).build(); }
}
