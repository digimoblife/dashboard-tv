package id.rumah.dasbor.inti;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Dipakai tablet: mencari TV, menghubungkan dengan kode, dan bertukar data. */
public final class KlienTv {
    public static final class Tv {
        public final String alamat, id, nama;
        Tv(String alamat, String id, String nama) { this.alamat = alamat; this.id = id; this.nama = nama; }
    }

    private static final class Jalur implements Closeable {
        final Socket s = new Socket(); final DataInputStream in; final DataOutputStream out;
        Jalur(String alamat, int port, int sambung, int tunggu) throws IOException {
            try {
                s.connect(new InetSocketAddress(alamat, port), sambung); s.setSoTimeout(tunggu);
                in = new DataInputStream(new BufferedInputStream(s.getInputStream())); out = new DataOutputStream(new BufferedOutputStream(s.getOutputStream()));
            } catch (IOException e) { s.close(); throw e; }
        }
        Paket tanya(Paket p) throws IOException {
            p.tulis(out); Paket j = Paket.baca(in);
            if (j.jenis == Paket.GAGAL) throw new Gagal(j.json().optString("alasan"));
            if (j.jenis != p.jenis) throw new IOException("jawaban tidak sesuai");
            return j;
        }
        @Override public void close() throws IOException { s.close(); }
    }

    private KlienTv() { }

    public static Tv cek(String alamat, int port, int sambung) throws IOException {
        try (Jalur j = new Jalur(alamat, port, sambung, 3000)) {
            JSONObject o = j.tanya(new Paket(Paket.CEK, new byte[0])).json(); return new Tv(alamat, o.optString("id"), o.optString("nama", "TV"));
        }
    }

    /** Mengetuk semua alamat di jaringan rumah yang sama (/24) dan mengumpulkan TV yang menjawab. */
    public static List<Tv> cari(String alamatSendiri, int port) throws InterruptedException {
        List<Tv> hasil = Collections.synchronizedList(new ArrayList<>());
        int titik = alamatSendiri.lastIndexOf('.'); if (titik < 0) return hasil;
        String awal = alamatSendiri.substring(0, titik + 1);
        ExecutorService e = Executors.newFixedThreadPool(48);
        try {
            for (int i = 1; i < 255; i++) { String a = awal + i; if (!a.equals(alamatSendiri)) e.execute(() -> { try { hasil.add(cek(a, port, 700)); } catch (IOException ignored) { } }); }
            e.shutdown(); e.awaitTermination(8, TimeUnit.SECONDS);
        } finally { e.shutdownNow(); }
        List<Tv> l; synchronized (hasil) { l = new ArrayList<>(hasil); }
        l.sort(Comparator.comparing((Tv t) -> t.nama).thenComparing(t -> t.alamat)); return l;
    }

    /** Terbuka selama pengguna mengetik kode yang tampil di TV. */
    public static final class Sesi implements Closeable {
        private final Jalur j; private final byte[] kunci; public final String nama, idTv;
        public Sesi(String alamat, int port, String namaTablet) throws IOException {
            j = new Jalur(alamat, port, 4000, 10000);
            try {
                KeyPair kp = Sandi.pasangan(); byte[] pk = kp.getPublic().getEncoded();
                JSONObject o = j.tanya(new Paket(Paket.SALAM, new JSONObject().put("pk", Base64.getEncoder().encodeToString(pk)).put("nama", namaTablet))).json();
                byte[] pkTv = Base64.getDecoder().decode(o.getString("pk"));
                kunci = Sandi.sepakat(kp.getPrivate(), pkTv, pk, pkTv); nama = o.optString("nama", "TV"); idTv = o.optString("id");
            } catch (GeneralSecurityException | JSONException | IllegalArgumentException e) { j.close(); throw new IOException("gagal menyiapkan sambungan", e); }
            catch (IOException e) { j.close(); throw e; }
        }

        public Tablet kirimKode(String kode) throws IOException {
            try {
                JSONObject o = j.tanya(new Paket(Paket.KODE, new JSONObject().put("bukti", Base64.getEncoder().encodeToString(Sandi.bukti(kunci, "tablet", kode))))).json();
                if (!MessageDigest.isEqual(Base64.getDecoder().decode(o.getString("bukti")), Sandi.bukti(kunci, "tv", kode))) throw new IOException("TV tidak dikenal");
                return new Tablet(o.getString("id"), kunci);
            } catch (GeneralSecurityException | JSONException | IllegalArgumentException e) { throw new IOException("gagal menghubungkan", e); }
        }
        @Override public void close() throws IOException { j.close(); }
    }

    public static final class Tablet {
        public final String id; public final byte[] kunci;
        public Tablet(String id, byte[] kunci) { this.id = id; this.kunci = kunci; }
    }

    /** Balasan memuat data gabungan dan "kurang": daftar foto yang belum dimiliki TV. */
    public static JSONObject sinkron(String alamat, int port, Tablet t, JSONObject data) throws IOException {
        try { return new JSONObject(new String(tukar(alamat, port, t, Paket.SINKRON, data.toString().getBytes(StandardCharsets.UTF_8)), StandardCharsets.UTF_8)); }
        catch (JSONException e) { throw new IOException("jawaban TV tidak terbaca", e); }
    }

    public static void kirimFoto(String alamat, int port, Tablet t, String idFoto, byte[] isi) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream(isi.length + 36); b.write(idFoto.getBytes(StandardCharsets.US_ASCII)); b.write(isi);
        tukar(alamat, port, t, Paket.KIRIM_FOTO, b.toByteArray());
    }

    public static byte[] ambilFoto(String alamat, int port, Tablet t, String idFoto) throws IOException {
        return tukar(alamat, port, t, Paket.AMBIL_FOTO, idFoto.getBytes(StandardCharsets.US_ASCII));
    }

    public static String sidik(byte[] isi) {
        try { return Sandi.sidik(isi); } catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
    }

    /** Mengikat segel pada jenis pesan, arah, dan tabletnya, supaya tidak bisa dipakai di tempat lain. */
    static String konteks(byte jenis, boolean keTv, String id) { return (keTv ? "ke-tv|" : "ke-tablet|") + (jenis == Paket.SINKRON ? "" : jenis + "|") + id; }

    private static byte[] tukar(String alamat, int port, Tablet t, byte jenis, byte[] isi) throws IOException {
        try (Jalur j = new Jalur(alamat, port, 4000, 10000)) {
            ByteArrayOutputStream b = new ByteArrayOutputStream(isi.length + 44); b.write(t.id.getBytes(StandardCharsets.US_ASCII)); b.write(Sandi.segel(t.kunci, isi, konteks(jenis, true, t.id)));
            return Sandi.buka(t.kunci, j.tanya(new Paket(jenis, b.toByteArray())).isi, konteks(jenis, false, t.id));
        } catch (GeneralSecurityException e) { throw new IOException("jawaban TV tidak terbaca", e); }
    }
}
