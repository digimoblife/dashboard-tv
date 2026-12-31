package id.rumah.dasbor.tv;

import android.media.*;
import android.util.Log;
import android.view.Surface;
import id.rumah.dasbor.inti.Rtsp;
import java.io.IOException;
import java.nio.ByteBuffer;

/** Satu kamera: sambungan dan pembaca videonya di utas sendiri, digambar langsung ke permukaan layar. Menyambung lagi sendiri bila putus. */
final class Kamera implements Rtsp.Penerima {
    enum Keadaan { MENYAMBUNG, HIDUP, PUTUS, DITOLAK }
    private static final int TUNGGU = 8000, JEDA = 3000, JEDA_DITOLAK = 60000; private static final String AVC = MediaFormat.MIMETYPE_VIDEO_AVC;

    private final String alamat, nama, sandi; private final int port; private final Surface permukaan; private final Runnable berubah; private final Thread utas = new Thread(this::jalan, "kamera");
    private volatile Keadaan keadaan = Keadaan.MENYAMBUNG; private volatile boolean berhenti; private volatile Rtsp sambungan;
    private MediaCodec pembaca; private boolean lewati; private int tampil; private final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();

    /** berubah dipanggil dari utas kamera setiap kali keadaannya berganti. */
    Kamera(String alamat, int port, String nama, String sandi, Surface permukaan, Runnable berubah) { this.alamat = alamat; this.port = port; this.nama = nama; this.sandi = sandi; this.permukaan = permukaan; this.berubah = berubah; }

    Keadaan keadaan() { return keadaan; }
    void mulai() { utas.start(); }

    /** Bila videonya sedang berjalan, menunggu sampai permukaannya benar-benar dilepas, karena sistem segera menghapusnya. */
    void tutup() {
        boolean dipakai; synchronized (this) { berhenti = true; dipakai = pembaca != null; }
        utas.interrupt(); Rtsp r = sambungan; if (r != null) try { r.close(); } catch (IOException abaikan) { }
        if (dipakai) try { utas.join(1500); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    private void ubah(Keadaan k) { if (keadaan == k || berhenti) return; keadaan = k; berubah.run(); }

    private void jalan() {
        while (!berhenti) {
            int jeda = JEDA;
            try (Rtsp r = new Rtsp(alamat, port, Rtsp.jalur(nama, sandi), nama, sandi, TUNGGU)) { sambungan = r; if (!berhenti) r.putar(this); }
            catch (Rtsp.Ditolak e) { ubah(Keadaan.DITOLAK); jeda = JEDA_DITOLAK; }
            catch (IOException | RuntimeException e) { if (!berhenti) Log.w("Dasbor", "video kamera berhenti: " + e.getClass().getSimpleName() + " " + e.getMessage()); ubah(Keadaan.PUTUS); }
            finally { sambungan = null; lepas(); }
            if (!berhenti) try { Thread.sleep(jeda); } catch (InterruptedException e) { return; }
        }
    }

    private synchronized void lepas() { if (pembaca == null) return; try { pembaca.release(); } catch (RuntimeException e) { Log.w("Dasbor", "pembaca video", e); } pembaca = null; }

    @Override public synchronized void siap(byte[] sps, byte[] pps) throws IOException {
        if (berhenti) throw new IOException("ditutup"); int[] u = Rtsp.ukuran(sps); MediaFormat f = MediaFormat.createVideoFormat(AVC, u[0], u[1]); f.setByteBuffer("csd-0", kode(sps)); f.setByteBuffer("csd-1", kode(pps)); f.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, Math.max(256 * 1024, u[0] * u[1] / 2));
        try { pembaca = MediaCodec.createDecoderByType(AVC); pembaca.configure(f, permukaan, null, 0); pembaca.start(); tampil = 0; lewati = false; }
        catch (IOException | RuntimeException e) { lepas(); throw new IOException("video " + u[0] + "x" + u[1] + " tidak bisa dibuka", e); }
    }

    private static ByteBuffer kode(byte[] n) { ByteBuffer b = ByteBuffer.allocate(n.length + 4); b.putInt(1).put(n).flip(); return b; }

    @Override public void gambar(byte[] isi, int panjang, long waktuUs, boolean kunci) throws IOException {
        if (berhenti) throw new IOException("ditutup"); keluarkan(0);
        if (lewati && !kunci) return;
        int i = pembaca.dequeueInputBuffer(60_000); lewati = i < 0; if (lewati) return; // TV sedang kewalahan: tunggu gambar kunci berikutnya supaya tidak tertinggal
        ByteBuffer b = pembaca.getInputBuffer(i); if (b.capacity() < panjang) throw new IOException("gambar terlalu besar"); b.clear(); b.put(isi, 0, panjang); pembaca.queueInputBuffer(i, 0, panjang, waktuUs, kunci ? MediaCodec.BUFFER_FLAG_KEY_FRAME : 0); keluarkan(4_000);
    }

    /** Menampilkan yang sudah selesai dibaca; kalau menumpuk, cukup yang terbaru. */
    private void keluarkan(long tunggu) {
        int siap = -1;
        while (true) {
            int i = pembaca.dequeueOutputBuffer(info, tunggu); if (i == MediaCodec.INFO_TRY_AGAIN_LATER) break; if (i < 0) continue;
            if (siap >= 0) pembaca.releaseOutputBuffer(siap, false); siap = i; tunggu = 0;
        }
        if (siap >= 0) { pembaca.releaseOutputBuffer(siap, true); if (++tampil > 1) ubah(Keadaan.HIDUP); } // gambar pertama bisa terlambat sampai di layar
    }
}
