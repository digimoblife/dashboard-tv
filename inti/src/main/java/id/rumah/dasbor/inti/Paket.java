package id.rumah.dasbor.inti;

import java.io.*;
import java.nio.charset.StandardCharsets;
import org.json.*;

/** Satu pesan di jaringan: penanda, jenis, panjang, isi. */
final class Paket {
    static final byte CEK = 0, SALAM = 1, KODE = 2, SINKRON = 3, KIRIM_FOTO = 4, AMBIL_FOTO = 5, GAGAL = 9;
    private static final int PENANDA = 0x44534231, MAKS = 2_000_000;
    final byte jenis; final byte[] isi;
    Paket(byte jenis, byte[] isi) { this.jenis = jenis; this.isi = isi; }
    Paket(byte jenis, JSONObject isi) { this(jenis, isi.toString().getBytes(StandardCharsets.UTF_8)); }

    JSONObject json() throws IOException {
        try { return new JSONObject(new String(isi, StandardCharsets.UTF_8)); } catch (JSONException e) { throw new IOException("isi rusak"); }
    }

    void tulis(DataOutputStream o) throws IOException { o.writeInt(PENANDA); o.writeByte(jenis); o.writeInt(isi.length); o.write(isi); o.flush(); }

    static Paket baca(DataInputStream i) throws IOException {
        if (i.readInt() != PENANDA) throw new IOException("bukan Dasbor");
        byte j = i.readByte(); int n = i.readInt();
        if (n < 0 || n > MAKS) throw new IOException("ukuran tidak wajar");
        byte[] b = new byte[n]; i.readFully(b); return new Paket(j, b);
    }
}
