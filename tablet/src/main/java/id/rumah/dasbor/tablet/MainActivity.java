package id.rumah.dasbor.tablet;

import static id.rumah.dasbor.tablet.Ui.*;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.os.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import id.rumah.dasbor.inti.Halaman;
import java.util.*;
import java.util.concurrent.*;

/** Kerangka aplikasi tablet: status sambungan, pilihan layar TV, dan perpindahan halaman. */
public final class MainActivity extends Activity {
    private static final long JEDA = 20000, JEDA_CARI = 60000;
    private static final String[] NAMA_TAB = {"Tugas", "Pengingat", "Foto", "Kalender", "CCTV"};
    private static final int[] IKON_TAB = {R.drawable.ikon_tugas, R.drawable.ikon_pengingat, R.drawable.ikon_foto, R.drawable.ikon_kalender, R.drawable.ikon_cctv};
    private final Handler utama = new Handler(Looper.getMainLooper());
    private final ExecutorService kerja = Executors.newSingleThreadExecutor();
    private final Runnable berkala = () -> sinkron(false);
    private Toko toko; private HalamanTugas tugas; private HalamanPengingat pengingat; private HalamanFoto foto; private HalamanKalender kalender; private HalamanCctv cctv; private View[] isiTab; private FrameLayout halaman; private Segmen tampil; private TextView status; private Button tombolTv; private final Button[] nav = new Button[NAMA_TAB.length];
    private boolean sibuk, ulang, terlihat; private long cariTerakhir; private int tab;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); toko = Toko.dari(this); tugas = new HalamanTugas(this); pengingat = new HalamanPengingat(this); foto = new HalamanFoto(this); kalender = new HalamanKalender(this); cctv = new HalamanCctv(this); isiTab = new View[]{tugas.tampilan, pengingat.tampilan, foto.tampilan, kalender.tampilan, cctv.tampilan};
        LinearLayout akar = tumpuk(this); akar.setBackgroundColor(PUTIH);

        LinearLayout isiKepala = tumpuk(this); isiKepala.setPadding(dp(this, 36), dp(this, 20), dp(this, 36), dp(this, 18));
        LinearLayout atas = baris(this), judul = tumpuk(this); atas.setMinimumHeight(dp(this, 58)); judul.addView(teks(this, "Dasbor keluarga", 30, 800, TINTA));
        status = teks(this, "", 17, 600, TINTA); status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); judul.addView(status, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(this, 2)));
        atas.addView(judul, ukuran(0, SEPERLUNYA, 1, 0));
        tombolTv = tombol(this, "", true); tombolTv.setOnClickListener(v -> {
            if (toko.tv() == null || "Hubungkan".contentEquals(tombolTv.getText())) startActivity(new Intent(this, SambungActivity.class)); else { cariTerakhir = 0; sinkron(true); }
        });
        atas.addView(tombolTv, ukuran(SEPERLUNYA, SEPERLUNYA, 0, 0)); isiKepala.addView(atas);
        LinearLayout pilih = baris(this); TextView l = teks(this, "Yang tampil di TV", 17, 600, TINTA); l.setPadding(0, 0, dp(this, 20), 0); pilih.addView(l);
        tampil = new Segmen(this, Arrays.stream(Halaman.values()).map(h -> h.nama).toArray(String[]::new), i -> { toko.ubah(d -> Halaman.buka(d, Halaman.values()[i], System.currentTimeMillis())); berubah(); }); pilih.addView(tampil, ukuran(0, SEPERLUNYA, 1, 0));
        Button tema = tombol(this, "Tema", false); tema.setContentDescription("Tema layar TV"); tema.setOnClickListener(v -> PilihTema.buka(this)); LinearLayout.LayoutParams jarak = ukuran(SEPERLUNYA, SEPERLUNYA, 0, 0); jarak.leftMargin = dp(this, 12); pilih.addView(tema, jarak);
        isiKepala.addView(pilih, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(this, 14)));
        FrameLayout kepala = new FrameLayout(this); kepala.setBackgroundColor(ORANYE); kepala.addView(tengah(this, isiKepala)); akar.addView(kepala, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, 0));

        halaman = new FrameLayout(this); for (View v : isiTab) halaman.addView(v); akar.addView(halaman, ukuran(LEBAR_PENUH, 0, 1, 0));

        LinearLayout isiNav = new LinearLayout(this); isiNav.setPadding(dp(this, 32), dp(this, 8), dp(this, 32), dp(this, 8));
        for (int i = 0; i < nav.length; i++) {
            int n = i; Button t = nav[i] = gaya(new Button(this, null, 0, 0), 16, 600, TINTA); Drawable g = getDrawable(IKON_TAB[i]).mutate(); g.setBounds(0, 0, dp(this, 28), dp(this, 28));
            t.setText(NAMA_TAB[i]); t.setCompoundDrawables(null, g, null, null); t.setCompoundDrawablePadding(dp(this, 4)); t.setGravity(Gravity.CENTER); t.setMinHeight(dp(this, 68)); t.setPadding(0, dp(this, 8), 0, dp(this, 8)); t.setFocusable(true); t.setClickable(true);
            t.setOnClickListener(v -> buka(n)); LinearLayout.LayoutParams p = ukuran(0, SEPERLUNYA, 1, 0); p.leftMargin = p.rightMargin = dp(this, 4); isiNav.addView(t, p);
        }
        LinearLayout navigasi = tumpuk(this); View garis = new View(this); garis.setBackgroundColor(GARIS); navigasi.addView(garis, ukuran(LEBAR_PENUH, dp(this, 2), 0, 0)); navigasi.addView(tengah(this, isiNav)); akar.addView(navigasi, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, 0));
        pasang(this, akar, kepala, navigasi); buka(b == null ? 0 : b.getInt("tab")); gambar();
    }

    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("tab", tab); }
    @Override protected void onResume() { super.onResume(); terlihat = true; Sinkron.kabar = (ke, dari) -> utama.post(() -> { if (terlihat) { status.setText("Mengirim foto " + ke + " dari " + dari + "…"); gambar(); } }); gambar(); if (isiTab[tab] == kalender.tampilan) kalender.segarkan(); sinkron(true); }
    @Override protected void onPause() { terlihat = false; Sinkron.kabar = (ke, dari) -> { }; utama.removeCallbacks(berkala); super.onPause(); }
    @Override protected void onDestroy() { kerja.shutdown(); foto.tutup(); kalender.tutup(); cctv.tutup(); super.onDestroy(); }
    @Override protected void onActivityResult(int kode, int hasil, Intent d) { super.onActivityResult(kode, hasil, d); if (kode == HalamanFoto.PILIH && hasil == RESULT_OK && d != null) foto.terpilih(d); }

    private void buka(int n) {
        tab = n; for (int i = 0; i < isiTab.length; i++) isiTab[i].setVisibility(i == n ? View.VISIBLE : View.GONE);
        if (isiTab[n] == kalender.tampilan) kalender.segarkan();
        for (int i = 0; i < nav.length; i++) { boolean ya = i == n; int w = ya ? 0xFF7A2E07 : REDUP; nav[i].setSelected(ya); nav[i].setTextColor(w); nav[i].setCompoundDrawableTintList(ColorStateList.valueOf(w)); nav[i].setBackground(riak(this, ya ? kotak(this, 0xFFFFE4D1, 0, 18) : null, 0x22171513, 18)); }
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(halaman.getWindowToken(), 0);
    }

    /** Dipanggil setelah isi diubah di tablet. */
    void berubah() { gambar(); sinkron(false); }

    private void gambar() { tugas.gambar(); pengingat.gambar(); foto.gambar(); kalender.gambar(); cctv.gambar(); tampil.aktifkan(Halaman.dari(toko.data(), System.currentTimeMillis()).ordinal()); }

    private void sinkron(boolean cari) {
        utama.removeCallbacks(berkala);
        if (toko.tv() == null) { tulisStatus(Sinkron.Hasil.BELUM_TERHUBUNG); return; }
        if (sibuk) { ulang = true; return; }
        if (kerja.isShutdown()) return;
        sibuk = true; long kini = SystemClock.elapsedRealtime(); boolean boleh = cari && (cariTerakhir == 0 || kini - cariTerakhir > JEDA_CARI); if (boleh) cariTerakhir = kini;
        if (status.length() == 0 || cari) { status.setText("Menghubungi " + toko.tv().nama + "…"); tombolTv.setVisibility(View.GONE); }
        kerja.execute(() -> {
            Sinkron.Hasil h = Sinkron.jalan(getApplicationContext(), boleh);
            utama.post(() -> {
                sibuk = false; if (isDestroyed()) return;
                gambar(); tulisStatus(h);
                if (ulang) { ulang = false; sinkron(false); } else if (terlihat) utama.postDelayed(berkala, JEDA);
            });
        });
    }

    private void tulisStatus(Sinkron.Hasil h) {
        Toko.Tv tv = toko.tv(); String nama = tv == null ? "TV" : tv.nama, tombol = null, s;
        switch (h) {
            case TERSAMBUNG: s = "Tersambung ke " + nama; break;
            case TIDAK_TERJANGKAU: s = toko.belumTerkirim() ? "Dasbor di " + nama + " sedang tidak terbuka. Perubahan dikirim nanti." : "Dasbor di " + nama + " sedang tidak terbuka."; tombol = "Coba lagi"; break;
            case DITOLAK: s = nama + " tidak lagi mengenali tablet ini."; tombol = "Hubungkan"; break;
            default: s = "Belum terhubung ke TV"; tombol = "Hubungkan";
        }
        if (!s.contentEquals(status.getText())) status.setText(s);
        tombolTv.setVisibility(tombol == null ? View.GONE : View.VISIBLE); if (tombol != null) tombolTv.setText(tombol);
    }
}
