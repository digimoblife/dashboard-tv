package id.rumah.dasbor.tv;

import id.rumah.dasbor.inti.*;
import java.time.Instant;
import java.util.*;
import org.json.JSONObject;

/** Apa yang sedang ditampilkan di belakang tulisan: jenis layar dan foto yang mengisinya. */
final class Adegan {
    enum Jenis {
        BERANDA(1280, 720), PENUH(1280, 720), BINGKAI(1280, 720), KOLASE(1280, 720),
        /** Tanpa foto; gambarnya cukup sepetak kecil sewarna latar. */
        MINGGU(8, 8), /** Videonya ada di belakang layar. */ CCTV(8, 8);
        final int lebar, tinggi; Jenis(int l, int t) { lebar = l; tinggi = t; }
    }

    final Jenis jenis; final List<JSONObject> foto; final Suasana suasana; final Tema tema; /** Kamera di halaman CCTV; kosong di halaman lain. */ final List<Cctv.Kamera> kamera; /** Ada kalender yang aktif; menentukan susunan kertas pada Kalender sobek. */ final boolean kalender;

    private Adegan(Jenis j, List<JSONObject> f, Suasana s, Tema t, boolean kalender, List<Cctv.Kamera> kamera) { this.kamera = kamera; jenis = j; foto = f; suasana = s; tema = t; this.kalender = kalender; }

    static Adegan dari(JSONObject data, Set<String> ada, long kini, boolean bingkaiSaja, Tema tema) {
        List<JSONObject> putar = Album.putar(data, ada, kini); Jenis j = Jenis.BERANDA; Suasana s = Suasana.pada(Instant.ofEpochMilli(kini).atZone(Kalender.ZONA)); boolean kalender = !Jadwal.aktif(data).isEmpty();
        Halaman h = bingkaiSaja ? Halaman.BINGKAI : Halaman.dari(data, kini);
        if (h == Halaman.CCTV) return new Adegan(Jenis.CCTV, Collections.emptyList(), s, tema, kalender, Cctv.Pilihan.dari(data).kamera);
        if (h == Halaman.MINGGU) return new Adegan(Jenis.MINGGU, Collections.emptyList(), s, tema, kalender, Collections.emptyList());
        if (h == Halaman.BINGKAI) {
            String g = Data.atur(data, "gaya", "penuh"); j = g.equals("bingkai") ? Jenis.BINGKAI : g.equals("kolase") && !putar.isEmpty() ? Jenis.KOLASE : Jenis.PENUH;
        }
        return new Adegan(j, j == Jenis.BERANDA && tema == Tema.ALBUM ? Album.tempel(putar) : j == Jenis.KOLASE ? Album.kolase(putar) : putar.isEmpty() ? putar : putar.subList(0, 1), s, tema, kalender, Collections.emptyList());
    }

    /** Bidang foto pada gaya bingkai kayu saat fotonya memenuhi bingkai. */
    static final int TEPI_KAYU = 30, TEPI_MAT = 46;

    /** Bingkai kayu punya dua rupa: foto memenuhi bingkai, atau foto utuh di atas kertas putih. */
    boolean kayuPenuh() { return foto.isEmpty() || Album.penuh(Math.max(1, foto.get(0).optInt("lebar")), Math.max(1, foto.get(0).optInt("tinggi")), 1280 - 2 * TEPI_MAT, 720 - 2 * TEPI_MAT); }

    /** Layar yang memakai warna siang dan malam. */
    boolean bersuasana() { return jenis == Jenis.BERANDA || jenis == Jenis.MINGGU || kamera.size() > 1; }

    /** Warna di belakang gambar, juga untuk tepi layar yang bukan 16:9. */
    int latar() { return tema == Tema.SOBEK ? Sobek.Warna.pada(suasana).dinding : suasana.latar; }

    /** Gambar latarnya sama selain bidang fotonya, jadi saat berganti foto cukup bidang itu yang dipudarkan. */
    boolean selatar(Adegan a) { return suasana == a.suasana && (tema == Tema.ALBUM || kalender == a.kalender); }

    String judul() { return foto.isEmpty() ? "" : foto.get(0).optString("judul"); }

    /** Selama kuncinya sama, gambar tidak perlu disusun ulang. */
    String kunci() {
        StringBuilder s = new StringBuilder(jenis.name()).append(kamera); if (bersuasana()) s.append(suasana).append(tema).append(tema == Tema.SOBEK && kalender);
        for (JSONObject f : foto) { s.append('|').append(f.optString("id")); if (jenis == Jenis.BERANDA) s.append(f.optString("judul")); } // di layar utama keterangannya ikut tercetak
        return s.toString();
    }
}
