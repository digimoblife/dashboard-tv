package id.rumah.dasbor.inti;

import org.json.JSONObject;

/** Halaman yang tampil di TV, dipilih dari tablet atau dengan tombol Kanan dan Kiri di remote. */
public enum Halaman {
    BERANDA("beranda", "Dasbor"), MINGGU("minggu", "Minggu ini"), BINGKAI("bingkai", "Bingkai foto"), CCTV("cctv", "CCTV");

    public static final String KUNCI = "tampil";
    /** Tersimpan di kedua perangkat, jadi jangan diganti. */
    public final String kode; public final String nama;
    Halaman(String kode, String nama) { this.kode = kode; this.nama = nama; }

    /** Halaman saat ini. CCTV yang waktunya sudah habis dihitung sebagai Dasbor. */
    public static Halaman dari(JSONObject data, long kini) {
        String k = Data.atur(data, KUNCI, ""); for (Halaman h : values()) if (h.kode.equals(k)) return h == CCTV && Cctv.sampai(data, kini) <= kini ? BERANDA : h; return BERANDA;
    }

    /** Membuka halaman. CCTV selalu mulai dari Ruang Tamu. */
    public static JSONObject buka(JSONObject data, Halaman h, long kini) { return h == CCTV ? Cctv.buka(data, Cctv.Pilihan.TAMU, kini) : Data.setAtur(data, KUNCI, h.kode, kini); }

    public Halaman geser(int arah) { return values()[Math.floorMod(ordinal() + arah, values().length)]; }
}
