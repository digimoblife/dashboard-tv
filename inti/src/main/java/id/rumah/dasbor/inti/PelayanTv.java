package id.rumah.dasbor.inti;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Berjalan di TV: menerima tablet baru lewat kode, lalu bertukar data tersandi. */
public final class PelayanTv implements Closeable {
    public static final int PORT = 8766;
    private static final int UMUR_KODE = 5 * 60000, MAKS_SALAH = 5, MAKS_GAGAL = 10, JENDELA_GAGAL = 10 * 60000;

    public interface Toko {
        String idTv();
        String namaTv();
        byte[] kunci(String idTablet);
        void simpanTablet(String idTablet, byte[] kunci, String nama);
        JSONObject gabung(JSONObject masuk);
        /** Foto yang terdaftar tetapi berkasnya belum ada di TV. */
        List<String> fotoKurang();
        /** Menyimpan bila foto terdaftar dan sidiknya cocok; false berarti ditolak. */
        boolean simpanFoto(String idFoto, byte[] isi, String sidik);
        byte[] foto(String idFoto);
        /** Tampilkan kode di layar; null berarti tutup. */
        void kode(String kode);
    }

    private final Toko toko;
    private final ServerSocket server;
    private final ExecutorService kerja = new ThreadPoolExecutor(0, 8, 30, TimeUnit.SECONDS, new SynchronousQueue<>());
    private final Set<Socket> terbuka = ConcurrentHashMap.newKeySet();
    private final Deque<Long> gagal = new ArrayDeque<>();
    private String kode; private long kodeSampai; private int salah, sesi;

    public PelayanTv(Toko toko, int port) throws IOException {
        this.toko = toko;
        server = new ServerSocket(); server.setReuseAddress(true); server.bind(new InetSocketAddress(port));
        Thread t = new Thread(this::terima, "pelayan-tv"); t.setDaemon(true); t.start();
    }

    public int port() { return server.getLocalPort(); }

    @Override public void close() {
        try { server.close(); } catch (IOException ignored) { }
        for (Socket s : terbuka) try { s.close(); } catch (IOException ignored) { }
        kerja.shutdownNow();
    }

    private void terima() {
        while (!server.isClosed()) {
            try {
                Socket s = server.accept();
                try { kerja.execute(() -> layani(s)); } catch (RejectedExecutionException e) { s.close(); }
            } catch (IOException e) { if (server.isClosed()) return; }
        }
    }

    private void layani(Socket s) {
        terbuka.add(s);
        try (s) {
            s.setSoTimeout(8000);
            DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
            DataOutputStream out = new DataOutputStream(new BufferedOutputStream(s.getOutputStream()));
            Paket p = Paket.baca(in);
            if (p.jenis == Paket.CEK) new Paket(Paket.CEK, new JSONObject().put("id", toko.idTv()).put("nama", toko.namaTv())).tulis(out);
            else if (p.jenis == Paket.SALAM) hubungkan(s, p.json(), in, out);
            else if (p.jenis == Paket.SINKRON || p.jenis == Paket.KIRIM_FOTO || p.jenis == Paket.AMBIL_FOTO) layaniTablet(p, out);
        } catch (Exception ignored) {
            // Tamu yang salah bicara cukup diputus.
        } finally { terbuka.remove(s); }
    }

    private void layaniTablet(Paket p, DataOutputStream out) throws Exception {
        String id = p.isi.length < 16 ? "" : new String(p.isi, 0, 16, StandardCharsets.US_ASCII);
        byte[] kunci = toko.kunci(id), isi = null;
        if (kunci != null) try { isi = Sandi.buka(kunci, Arrays.copyOfRange(p.isi, 16, p.isi.length), KlienTv.konteks(p.jenis, true, id)); } catch (GeneralSecurityException ignored) { }
        if (isi == null) { tolak(out, Gagal.BELUM_TERHUBUNG); return; }
        byte[] balas;
        if (p.jenis == Paket.SINKRON) {
            JSONObject hasil = new JSONObject(toko.gabung(new JSONObject(new String(isi, StandardCharsets.UTF_8))).toString());
            balas = hasil.put("kurang", new JSONArray(toko.fotoKurang())).toString().getBytes(StandardCharsets.UTF_8);
        } else {
            String idFoto = new String(isi, 0, Math.min(36, isi.length), StandardCharsets.US_ASCII);
            if (p.jenis == Paket.KIRIM_FOTO) {
                byte[] foto = Arrays.copyOfRange(isi, idFoto.length(), isi.length);
                balas = foto.length <= Album.MAKS_UKURAN && toko.simpanFoto(idFoto, foto, Sandi.sidik(foto)) ? new byte[0] : null;
            } else balas = toko.foto(idFoto);
            if (balas == null) { tolak(out, Gagal.FOTO_DITOLAK); return; }
        }
        new Paket(p.jenis, Sandi.segel(kunci, balas, KlienTv.konteks(p.jenis, false, id))).tulis(out);
    }

    private void hubungkan(Socket s, JSONObject salam, DataInputStream in, DataOutputStream out) throws Exception {
        if (terkunci()) { tolak(out, Gagal.TUNGGU); return; }
        byte[] pkTablet = Base64.getDecoder().decode(salam.getString("pk"));
        KeyPair kp = Sandi.pasangan(); byte[] pkTv = kp.getPublic().getEncoded(), kunci = Sandi.sepakat(kp.getPrivate(), pkTablet, pkTablet, pkTv);
        mulaiKode();
        try {
            new Paket(Paket.SALAM, new JSONObject().put("pk", Base64.getEncoder().encodeToString(pkTv)).put("nama", toko.namaTv()).put("id", toko.idTv())).tulis(out);
            s.setSoTimeout(UMUR_KODE);
            while (true) {
                Paket p = Paket.baca(in);
                if (p.jenis != Paket.KODE) return;
                String hasil = periksa(kunci, Base64.getDecoder().decode(p.json().getString("bukti")));
                if (hasil.equals(Gagal.KODE_SALAH)) { tolak(out, hasil); continue; }
                if (hasil.equals(Gagal.KODE_HABIS)) { tolak(out, hasil); return; }
                byte[] acak = new byte[8]; Sandi.ACAK.nextBytes(acak); String id = Sandi.heks(acak);
                String nama = salam.optString("nama", "Tablet");
                toko.simpanTablet(id, kunci, nama.substring(0, Math.min(40, nama.length())));
                new Paket(Paket.KODE, new JSONObject().put("id", id).put("bukti", Base64.getEncoder().encodeToString(Sandi.bukti(kunci, "tv", hasil)))).tulis(out);
                return;
            }
        } finally { selesaiKode(); }
    }

    private synchronized void mulaiKode() {
        sesi++;
        if (kode == null || System.currentTimeMillis() > kodeSampai) { kode = String.format(Locale.ROOT, "%04d", Sandi.ACAK.nextInt(10000)); kodeSampai = System.currentTimeMillis() + UMUR_KODE; salah = 0; }
        toko.kode(kode);
    }

    private synchronized void selesaiKode() { if (--sesi == 0) { kode = null; toko.kode(null); } }

    /** Mengembalikan kode bila benar, atau alasan penolakan. */
    private synchronized String periksa(byte[] kunci, byte[] bukti) throws GeneralSecurityException {
        if (kode == null || System.currentTimeMillis() > kodeSampai) return Gagal.KODE_HABIS;
        if (MessageDigest.isEqual(bukti, Sandi.bukti(kunci, "tablet", kode))) { gagal.clear(); String k = kode; kode = null; return k; }
        gagal.addLast(System.currentTimeMillis());
        if (++salah >= MAKS_SALAH) { kode = null; return Gagal.KODE_HABIS; }
        return Gagal.KODE_SALAH;
    }

    private synchronized boolean terkunci() {
        while (!gagal.isEmpty() && gagal.peekFirst() < System.currentTimeMillis() - JENDELA_GAGAL) gagal.removeFirst();
        return gagal.size() >= MAKS_GAGAL;
    }

    private static void tolak(DataOutputStream out, String alasan) throws IOException, JSONException { new Paket(Paket.GAGAL, new JSONObject().put("alasan", alasan)).tulis(out); }
}
