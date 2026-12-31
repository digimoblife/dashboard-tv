package id.rumah.dasbor.tv;

import android.graphics.Color;
import id.rumah.dasbor.inti.Kalender;
import java.time.ZonedDateTime;

/** Warna layar utama dan Minggu ini: krem di siang hari, cokelat gelap di malam hari supaya tidak silau. */
enum Suasana {
    SIANG(0xFFE9DDCA, 0xFFFFFDF8, 0xFFFFFDF8, 0xFFF6EDDF, 0xFFE6D6BF, 0xFF2B2118, 0xFF5E4C3C, 0xFFA8420C, 0xFFFBE0CA, 0xFF7A330A, 0xFFFF8A3D, 0),
    MALAM(0xFF1B1512, 0xFFCFC2AF, 0xFF43362C, 0xFF2C231D, 0xFF3A2F27, 0xFFF7EEE3, 0xFFCDBDAB, 0xFFFFB27A, 0xFF5E4433, 0xFFFFD9BF, 0xFFE67C33, 41);

    /** utama: kartu yang paling menonjol. gelap: seberapa jauh foto diredupkan, 0 sampai 255. */
    final int latar, cetak, utama, kartu, kepala, teks, redam, aksen, pil, pilTeks, oranye, gelap;

    Suasana(int latar, int cetak, int utama, int kartu, int kepala, int teks, int redam, int aksen, int pil, int pilTeks, int oranye, int gelap) {
        this.latar = latar; this.cetak = cetak; this.utama = utama; this.kartu = kartu; this.kepala = kepala; this.teks = teks; this.redam = redam; this.aksen = aksen; this.pil = pil; this.pilTeks = pilTeks; this.oranye = oranye; this.gelap = gelap;
    }

    static Suasana pada(ZonedDateTime t) { return Kalender.malam(t.toLocalTime()) ? MALAM : SIANG; }

    /** Warna kalender dibuat untuk latar gelap; di atas krem perlu dipekatkan supaya terlihat. */
    int titik(int warna) {
        if (this == MALAM) return warna;
        float[] h = new float[3]; Color.colorToHSV(warna, h); h[1] = Math.min(1, h[1] * 1.3f + .3f); h[2] = .68f; return Color.HSVToColor(h);
    }
}
