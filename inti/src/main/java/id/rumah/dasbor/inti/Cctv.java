package id.rumah.dasbor.inti;

import java.util.*;
import org.json.JSONObject;

/** Aturan CCTV yang sama di TV dan tablet: kamera yang tampil, dan kapan TV kembali sendiri ke Dasbor. */
public final class Cctv {
    public enum Kamera {
        TAMU("Ruang Tamu", "alamatTamu", "192.168.0.126"), BAYI("Kamar Bayi", "alamatBayi", "192.168.0.161");
        public final String nama; private final String kunci, bawaan;
        Kamera(String nama, String kunci, String bawaan) { this.nama = nama; this.kunci = kunci; this.bawaan = bawaan; }
        private String[] alamat(JSONObject data) { return Data.atur(data, kunci, bawaan).split(":", 2); }
        public String host(JSONObject data) { return alamat(data)[0]; }
        public int port(JSONObject data) { String[] a = alamat(data); return a.length < 2 ? Rtsp.PORT : Integer.parseInt(a[1]); }
    }

    /** Urutannya mengikuti tombol Bawah di remote. Kodenya tersimpan di kedua perangkat, jadi jangan diganti. */
    public enum Pilihan {
        TAMU("tamu", Kamera.TAMU), BAYI("bayi", Kamera.BAYI), DUA("dua", Kamera.TAMU, Kamera.BAYI);
        public final String kode; public final List<Kamera> kamera;
        Pilihan(String kode, Kamera... kamera) { this.kode = kode; this.kamera = Collections.unmodifiableList(Arrays.asList(kamera)); }
        public static Pilihan dari(JSONObject data) { String k = Data.atur(data, PILIHAN, ""); for (Pilihan p : values()) if (p.kode.equals(k)) return p; return TAMU; }
    }

    public static final String PILIHAN = "kamera", KEMBALI = "kembali", NAMA = "kameraNama", SANDI = "kameraSandi";
    /** Pilihan "kembali ke Dasbor otomatis", dalam menit. */
    public static final String LIMA = "5", TIGA_PULUH = "30", TETAP = "tetap";
    private static final long MENIT = 60_000, BASI = 5 * MENIT;
    private Cctv() { }

    public static JSONObject buka(JSONObject data, Pilihan p, long kini) { return Data.setAtur(Data.setAtur(data, Halaman.KUNCI, Halaman.CCTV.kode, kini), PILIHAN, p.kode, kini); }

    /** Berganti kamera dengan tombol Atas atau Bawah; hitungan waktunya ikut mulai lagi. */
    public static JSONObject geser(JSONObject data, int arah, long kini) { Pilihan[] p = Pilihan.values(); return Data.setAtur(data, PILIHAN, p[Math.floorMod(Pilihan.dari(data).ordinal() + arah, p.length)].kode, kini); }

    /** Kapan CCTV ditutup sendiri, dihitung sejak terakhir dipilih. Jam tablet yang sedikit lebih cepat tidak memperpanjangnya. */
    public static long sampai(JSONObject data, long kini) {
        String k = Data.atur(data, KEMBALI, LIMA); if (k.equals(TETAP)) return Long.MAX_VALUE;
        return Math.min(kini, Math.max(Data.waktuAtur(data, Halaman.KUNCI), Math.max(Data.waktuAtur(data, PILIHAN), Data.waktuAtur(data, KEMBALI)))) + (k.equals(TIGA_PULUH) ? 30 : 5) * MENIT;
    }

    /** Permintaan lama yang baru sampai, atau sisa kemarin, tidak boleh membuka Kamar Bayi dengan sendirinya. */
    public static boolean basi(JSONObject data, long kini) { return Pilihan.dari(data) != Pilihan.TAMU && kini - Data.waktuAtur(data, PILIHAN) > BASI; }

    public static boolean adaSandi(JSONObject data) { return !Data.atur(data, NAMA, "").isEmpty() && !Data.atur(data, SANDI, "").isEmpty(); }

    /** Menyambung sebentar untuk memastikan kamera mau mengirim video; tidak mengambil gambarnya. */
    public static void periksa(JSONObject data, Kamera k, int tunggu) throws java.io.IOException {
        String nama = Data.atur(data, NAMA, ""), sandi = Data.atur(data, SANDI, ""); new Rtsp(k.host(data), k.port(data), Rtsp.jalur(nama, sandi), nama, sandi, tunggu).close();
    }
}
