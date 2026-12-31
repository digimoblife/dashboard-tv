package id.rumah.dasbor.inti;

import org.json.JSONObject;

/** Rupa layar utama dan Minggu ini di TV, dipilih dari tablet. Bingkai foto tidak ikut berubah. */
public enum Tema {
    ALBUM("album"), SOBEK("sobek");

    public static final String KUNCI = "tema";
    /** Tersimpan di kedua perangkat, jadi jangan diganti. */
    public final String kode;
    Tema(String kode) { this.kode = kode; }

    /** Tema yang belum dikenal, misalnya dari tablet yang lebih baru, tampil sebagai album. */
    public static Tema dari(JSONObject data) { String k = Data.atur(data, KUNCI, ""); for (Tema t : values()) if (t.kode.equals(k)) return t; return ALBUM; }
}
