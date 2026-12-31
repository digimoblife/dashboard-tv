package id.rumah.dasbor.inti;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;

/** Mengambil video H.264 dari kamera lewat RTSP, seluruhnya di satu sambungan TCP. Suara kamera tidak pernah diminta. */
public final class Rtsp implements Closeable {
    /** Port RTSP kamera berbasis Tuya. */
    public static final int PORT = 5543;
    private static final int MAKS_GAMBAR = 4_000_000, JEDA_SAPA = 20_000;

    /** Kamera menjawab, tetapi nama pengguna atau kata sandinya salah. */
    public static final class Ditolak extends IOException { Ditolak() { super("kamera menolak"); } }

    public interface Penerima {
        /** Dipanggil sekali sebelum gambar pertama. Kedua isinya tanpa kode awal. */
        void siap(byte[] sps, byte[] pps) throws IOException;
        /** Satu gambar utuh berawalan 00 00 00 01. Larik dipakai ulang, jadi salin bila perlu disimpan. */
        void gambar(byte[] isi, int panjang, long waktuUs, boolean kunci) throws IOException;
    }

    private static final class Jawaban { int kode; final Map<String, String> kepala = new HashMap<>(); String isi = ""; String ambil(String k) { return kepala.getOrDefault(k, ""); } }

    private final Socket s = new Socket(); private final DataInputStream in; private final OutputStream out; private final String alamat, nama, sandi;
    private int urut; private String tantangan, sesi, kendali; private Penerima penerima;
    private byte[] sps, pps, gambar = new byte[256 * 1024]; private int panjang; private boolean adaIsi, kunci, mulai; private long cap = -1, putaran, awal = -1;

    /**
     * Alamat video kamera ini dibuat dari nama pengguna dan kata sandinya. channel1 berukuran 640 x 360.
     * Yang jernih (channel0, 2304 x 1296) tidak bisa dibaca chip video TV, yang batasnya 1920 x 1088.
     */
    public static String jalur(String nama, String sandi) { return "/" + md5(nama + sandi) + "/live/channel1"; }

    /** Menyambung dan memastikan kamera mau mengirim video. */
    public Rtsp(String host, int port, String jalur, String nama, String sandi, int tunggu) throws IOException {
        this.nama = nama; this.sandi = sandi; alamat = "rtsp://" + host + ":" + port + jalur;
        try {
            s.connect(new InetSocketAddress(host, port), tunggu); s.setSoTimeout(tunggu); s.setTcpNoDelay(true); in = new DataInputStream(new BufferedInputStream(s.getInputStream(), 64 * 1024)); out = s.getOutputStream();
            Jawaban j = minta("DESCRIBE", alamat, "Accept: application/sdp\r\n"); baca(j);
        } catch (IOException | RuntimeException e) { s.close(); throw e instanceof IOException ? (IOException) e : new IOException("jawaban kamera tidak terbaca", e); }
    }

    /** Memutar sampai sambungan putus atau ditutup dari utas lain. */
    public void putar(Penerima p) throws IOException {
        penerima = p; Jawaban j = minta("SETUP", kendali, "Transport: RTP/AVP/TCP;unicast;interleaved=0-1\r\n"); sesi = j.ambil("session").split(";")[0].trim();
        minta("PLAY", alamat, "Range: npt=0.000-\r\n"); long sapa = System.nanoTime();
        while (true) {
            int b = in.readUnsignedByte(); if (b == '$') paket(); else jawaban(b);
            if (System.nanoTime() - sapa > JEDA_SAPA * 1_000_000L) { sapa = System.nanoTime(); kirim("OPTIONS", alamat, ""); } // supaya kamera tidak menutup sesi
        }
    }

    @Override public void close() throws IOException { s.close(); }

    // --- Permintaan dan jawaban

    private void kirim(String cara, String tujuan, String kepala) throws IOException {
        StringBuilder t = new StringBuilder(cara).append(' ').append(tujuan).append(" RTSP/1.0\r\nCSeq: ").append(++urut).append("\r\nUser-Agent: Dasbor\r\n").append(kepala);
        if (sesi != null && !sesi.isEmpty()) t.append("Session: ").append(sesi).append("\r\n"); if (tantangan != null) t.append("Authorization: ").append(bukti(cara, tujuan)).append("\r\n");
        out.write(t.append("\r\n").toString().getBytes(StandardCharsets.UTF_8)); out.flush();
    }

    private Jawaban minta(String cara, String tujuan, String kepala) throws IOException {
        for (int kali = 0; ; kali++) {
            kirim(cara, tujuan, kepala); Jawaban j; while (true) { int b = in.readUnsignedByte(); if (b == '$') { paket(); continue; } j = jawaban(b); break; }
            if (j.kode == 200) return j;
            if (j.kode == 401 && kali == 0 && !j.ambil("www-authenticate").isEmpty()) { tantangan = j.ambil("www-authenticate"); continue; }
            if (j.kode == 401 || j.kode == 403 || j.kode == 404) throw new Ditolak(); // kata sandi salah berarti jalurnya pun tidak dikenal
            throw new IOException("kamera menjawab " + j.kode);
        }
    }

    private String baris(int awal) throws IOException {
        StringBuilder t = new StringBuilder(); if (awal >= 0) t.append((char) awal);
        for (int b; (b = in.readUnsignedByte()) != '\n'; ) { if (b != '\r') t.append((char) b); if (t.length() > 8192) throw new IOException("jawaban kamera terlalu panjang"); }
        return t.toString();
    }

    private Jawaban jawaban(int awal) throws IOException {
        String b = baris(awal); while (b.trim().isEmpty()) b = baris(-1); Jawaban j = new Jawaban(); if (!b.startsWith("RTSP/")) throw new IOException("bukan RTSP");
        String[] p = b.split(" ", 3); try { j.kode = Integer.parseInt(p[1]); } catch (RuntimeException e) { throw new IOException("bukan RTSP"); }
        while (!(b = baris(-1)).isEmpty()) { int t = b.indexOf(':'); if (t < 0) continue; String k = b.substring(0, t).trim().toLowerCase(Locale.ROOT), n = b.substring(t + 1).trim(); if (!k.equals("www-authenticate") || !j.kepala.containsKey(k) || n.startsWith("Digest")) j.kepala.put(k, n); }
        int n = angka(j.ambil("content-length")); if (n < 0 || n > 100_000) throw new IOException("jawaban kamera terlalu panjang"); byte[] isi = new byte[n]; in.readFully(isi); j.isi = new String(isi, StandardCharsets.UTF_8); return j;
    }

    private static int angka(String t) { try { return t.isEmpty() ? 0 : Integer.parseInt(t); } catch (NumberFormatException e) { return -1; } }

    private String bukti(String cara, String tujuan) {
        if (!tantangan.startsWith("Digest")) return "Basic " + Base64.getEncoder().encodeToString((nama + ":" + sandi).getBytes(StandardCharsets.UTF_8));
        String wilayah = isian("realm"), acak = isian("nonce"), a = md5(nama + ":" + wilayah + ":" + sandi), b = md5(cara + ":" + tujuan), t = "Digest username=\"" + nama + "\", realm=\"" + wilayah + "\", nonce=\"" + acak + "\", uri=\"" + tujuan + "\"";
        if (!isian("qop").contains("auth")) return t + ", response=\"" + md5(a + ":" + acak + ":" + b) + "\"";
        String ke = String.format("%08x", urut); return t + ", qop=auth, nc=" + ke + ", cnonce=\"dasbor\", response=\"" + md5(a + ":" + acak + ":" + ke + ":dasbor:auth:" + b) + "\"";
    }

    private String isian(String kunci) { java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\b" + kunci + "=\"?([^\",]*)").matcher(tantangan); return m.find() ? m.group(1) : ""; }

    /** Mencari jalur video H.264 di keterangan kamera. */
    private void baca(Jawaban j) throws IOException {
        boolean video = false, cocok = false; String k = "";
        for (String b : j.isi.split("\r?\n")) {
            if (b.startsWith("m=")) { if (cocok) break; video = b.startsWith("m=video"); k = ""; } else if (!video) continue;
            else if (b.startsWith("a=control:")) k = b.substring(10).trim(); else if (b.startsWith("a=rtpmap:")) cocok = b.toUpperCase(Locale.ROOT).contains("H264/90000");
            else if (b.startsWith("a=fmtp:") && b.contains("sprop-parameter-sets=")) for (String x : b.substring(b.indexOf("sprop-parameter-sets=") + 21).split(";")[0].trim().split(",")) try { simpan(Base64.getDecoder().decode(x)); } catch (IllegalArgumentException abaikan) { }
            if (cocok) kendali = k;
        }
        if (!cocok) throw new IOException("video kamera bukan H.264");
        String dasar = j.ambil("content-base").isEmpty() ? alamat : j.ambil("content-base"); if (kendali.isEmpty() || kendali.equals("*")) kendali = alamat; else if (!kendali.startsWith("rtsp://")) kendali = dasar + (dasar.endsWith("/") ? "" : "/") + kendali;
    }

    private void simpan(byte[] n) { if (n.length < 4) return; int j = n[0] & 31; if (j == 7) sps = n; else if (j == 8) pps = n; }

    // --- Paket video (RFC 6184)

    private void paket() throws IOException {
        int jalur = in.readUnsignedByte(), n = in.readUnsignedShort(); byte[] p = new byte[n]; in.readFully(p); if (jalur != 0 || penerima == null || n < 12) return;
        int i = 12 + 4 * (p[0] & 15), akhir = n; if ((p[0] & 32) != 0) akhir -= p[n - 1] & 255; if ((p[0] & 16) != 0 && i + 4 <= n) i += 4 + 4 * ((p[i + 2] & 255) << 8 | p[i + 3] & 255); if (i >= akhir) return;
        long t = (p[4] & 255L) << 24 | (p[5] & 255) << 16 | (p[6] & 255) << 8 | p[7] & 255; if (cap >= 0 && t != cap && adaIsi) selesai(); if (cap >= 0 && t < cap && cap - t > 1L << 31) putaran += 1L << 32; cap = t;
        int jenis = p[i] & 31;
        if (jenis >= 1 && jenis <= 23) nal(p, i, akhir - i);
        else if (jenis == 24) { for (int q = i + 1; q + 2 < akhir; ) { int u = (p[q] & 255) << 8 | p[q + 1] & 255; q += 2; if (u == 0 || q + u > akhir) break; nal(p, q, u); q += u; } } // beberapa bagian sekaligus
        else if (jenis == 28 && i + 2 < akhir) { // satu bagian yang dipecah ke banyak paket
            if ((p[i + 1] & 128) != 0) { p[i + 1] = (byte) (p[i] & 224 | p[i + 1] & 31); nal(p, i + 1, akhir - i - 1); } else if (panjang > 0) tambah(p, i + 2, akhir - i - 2);
        }
        if ((p[1] & 128) != 0 && adaIsi) selesai();
    }

    private void nal(byte[] p, int dari, int n) throws IOException {
        int j = p[dari] & 31; if (j == 7 || j == 8) simpan(Arrays.copyOfRange(p, dari, dari + n)); if (j == 5) kunci = true; if (j >= 1 && j <= 5) adaIsi = true;
        tambah(new byte[]{0, 0, 0, 1}, 0, 4); tambah(p, dari, n);
    }

    private void tambah(byte[] p, int dari, int n) throws IOException {
        if (panjang + n > gambar.length) { if (panjang + n > MAKS_GAMBAR) throw new IOException("gambar kamera terlalu besar"); gambar = Arrays.copyOf(gambar, Math.max(panjang + n, gambar.length * 2)); }
        System.arraycopy(p, dari, gambar, panjang, n); panjang += n;
    }

    /** Gambar pertama harus gambar kunci, karena yang lain hanya berisi perubahannya. */
    private void selesai() throws IOException {
        if (!mulai && kunci && sps != null && pps != null) { mulai = true; penerima.siap(sps, pps); }
        if (mulai) { long w = putaran + cap; if (awal < 0) awal = w; penerima.gambar(gambar, panjang, (w - awal) * 100 / 9, kunci); }
        panjang = 0; adaIsi = kunci = false;
    }

    // --- Ukuran video dari SPS

    /** Lebar dan tinggi video menurut SPS, sudah dikurangi tepi yang tidak ditampilkan. */
    public static int[] ukuran(byte[] sps) {
        byte[] b = new byte[sps.length]; int n = 0; for (int i = 1, nol = 0; i < sps.length; i++) { if (nol >= 2 && sps[i] == 3) { nol = 0; continue; } b[n++] = sps[i]; nol = sps[i] == 0 ? nol + 1 : 0; }
        Bit r = new Bit(b); int profil = r.ambil(8); r.ambil(16); r.ue(); int warna = 1;
        if (profil == 100 || profil == 110 || profil == 122 || profil == 244 || profil == 44 || profil == 83 || profil == 86 || profil == 118 || profil == 128) {
            warna = r.ue(); if (warna == 3) r.ambil(1); r.ue(); r.ue(); r.ambil(1);
            if (r.ambil(1) == 1) for (int i = 0; i < (warna == 3 ? 12 : 8); i++) if (r.ambil(1) == 1) for (int j = 0, lama = 8, baru = 8; j < (i < 6 ? 16 : 64); j++) { if (baru != 0) baru = (lama + r.se() + 256) % 256; if (baru != 0) lama = baru; }
        }
        r.ue(); int urutan = r.ue(); if (urutan == 0) r.ue(); else if (urutan == 1) { r.ambil(1); r.se(); r.se(); for (int i = r.ue(); i > 0; i--) r.se(); }
        r.ue(); r.ambil(1); int l = 16 * (r.ue() + 1), t = r.ue() + 1, utuh = r.ambil(1); t *= 16 * (2 - utuh); if (utuh == 0) r.ambil(1); r.ambil(1);
        if (r.ambil(1) == 1) { int x = warna == 1 || warna == 2 ? 2 : 1, y = (warna == 1 ? 2 : 1) * (2 - utuh), kiri = r.ue(), kanan = r.ue(), atas = r.ue(), bawah = r.ue(); l -= x * (kiri + kanan); t -= y * (atas + bawah); }
        return new int[]{l, t};
    }

    private static final class Bit {
        private final byte[] b; private int i; Bit(byte[] b) { this.b = b; }
        int ambil(int n) { int x = 0; while (n-- > 0) { x = x << 1 | (i / 8 < b.length ? b[i / 8] >> 7 - i % 8 & 1 : 0); i++; } return x; }
        int ue() { int n = 0; while (n < 31 && ambil(1) == 0) n++; return n >= 31 ? 0 : (1 << n) - 1 + ambil(n); }
        int se() { int x = ue(); return (x & 1) == 1 ? (x + 1) / 2 : -x / 2; }
    }

    static String md5(String t) { try { return Sandi.heks(MessageDigest.getInstance("MD5").digest(t.getBytes(StandardCharsets.UTF_8))); } catch (GeneralSecurityException e) { throw new IllegalStateException(e); } }
}
