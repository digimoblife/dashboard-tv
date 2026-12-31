package id.rumah.dasbor.inti;

import java.io.IOException;

/** Penolakan dari TV, dengan alasan yang bisa ditampilkan aplikasi tablet. */
public final class Gagal extends IOException {
    public static final String KODE_SALAH = "kode_salah", KODE_HABIS = "kode_habis", TUNGGU = "tunggu", BELUM_TERHUBUNG = "belum_terhubung", FOTO_DITOLAK = "foto_ditolak";
    public final String alasan;
    public Gagal(String alasan) { super(alasan); this.alasan = alasan; }
}
