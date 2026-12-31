package id.rumah.dasbor.tablet;

import static id.rumah.dasbor.tablet.Ui.*;

import android.app.Activity;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import id.rumah.dasbor.inti.*;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;

/** Mencari TV di Wi-Fi rumah, lalu menghubungkannya dengan kode empat angka. */
public final class SambungActivity extends Activity {
    private final Handler utama = new Handler(Looper.getMainLooper());
    private final ExecutorService kerja = Executors.newCachedThreadPool();
    private LinearLayout isi; private KlienTv.Sesi sesi; private int langkah;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout akar = tumpuk(this); akar.setBackgroundColor(PUTIH);
        LinearLayout isiKepala = baris(this); isiKepala.setPadding(dp(this, 36), dp(this, 22), dp(this, 24), dp(this, 20));
        isiKepala.addView(teks(this, "Hubungkan TV", 30, 800, TINTA), ukuran(0, SEPERLUNYA, 1, 0));
        Button tutup = tombolTeks(this, "Batal", TINTA); tutup.setOnClickListener(v -> finish()); isiKepala.addView(tutup);
        FrameLayout kepala = new FrameLayout(this); kepala.setBackgroundColor(ORANYE); kepala.addView(tengah(this, isiKepala)); akar.addView(kepala, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, 0));
        isi = tumpuk(this); isi.setPadding(dp(this, 36), dp(this, 28), dp(this, 36), dp(this, 28));
        ScrollView g = new ScrollView(this); g.addView(tengah(this, isi)); akar.addView(g, ukuran(LEBAR_PENUH, 0, 1, 0));
        pasang(this, akar, kepala, null); cari();
    }

    @Override protected void onDestroy() { langkah++; lepas(); kerja.shutdown(); super.onDestroy(); }

    private void lepas() { KlienTv.Sesi s = sesi; sesi = null; if (s != null) kerja.execute(() -> { try { s.close(); } catch (IOException ignored) { } }); }

    private int mulai() { isi.removeAllViews(); return ++langkah; }
    private void judul(String t) { isi.addView(teks(this, t, 26, 700, TINTA)); }
    private void kalimat(String t) { isi.addView(teks(this, t, 18, 500, REDUP), ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(this, 10))); }
    private void tunggu() { ProgressBar p = new ProgressBar(this); LinearLayout.LayoutParams l = ukuran(dp(this, 48), dp(this, 48), 0, dp(this, 28)); isi.addView(p, l); }
    private void tombolIsi(String t, boolean utama, Runnable r) { Button b = tombol(this, t, utama); b.setOnClickListener(v -> r.run()); isi.addView(b, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(this, 16))); }

    private void cari() {
        lepas(); int n = mulai(); judul("Mencari TV…"); kalimat("Buka aplikasi Dasbor di TV. Tablet dan TV harus memakai Wi-Fi yang sama."); tunggu();
        tombolIsi("Ketik alamat TV", false, () -> alamat(null));
        kerja.execute(() -> {
            String a = Sinkron.alamatSendiri(this); List<KlienTv.Tv> l = new ArrayList<>();
            if (a != null) try { l = KlienTv.cari(a, PelayanTv.PORT); } catch (InterruptedException e) { return; }
            List<KlienTv.Tv> hasil = l; utama.post(() -> { if (n == langkah) pilih(hasil, a != null); });
        });
    }

    private void pilih(List<KlienTv.Tv> l, boolean adaWifi) {
        mulai();
        if (l.isEmpty()) {
            judul(adaWifi ? "TV belum ditemukan" : "Tablet belum memakai Wi-Fi");
            kalimat(adaWifi ? "Pastikan aplikasi Dasbor sedang terbuka di TV, dan tablet memakai Wi-Fi yang sama." : "Sambungkan tablet ke Wi-Fi yang sama dengan TV, lalu cari lagi.");
        } else {
            judul("Pilih TV"); for (KlienTv.Tv t : l) tombolIsi(t.nama + "  (" + t.alamat + ")", true, () -> hubungi(t.alamat));
        }
        tombolIsi("Cari lagi", false, this::cari); tombolIsi("Ketik alamat TV", false, () -> alamat(null));
    }

    private void alamat(String galat) {
        lepas(); mulai(); judul("Ketik alamat TV"); kalimat("Alamatnya tertulis di layar TV, misalnya 192.168.0.10.");
        EditText e = kolom(this, "192.168.0.10"); e.setInputType(InputType.TYPE_CLASS_PHONE); e.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI); e.setContentDescription("Alamat TV");
        isi.addView(e, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(this, 20)));
        TextView g = teks(this, galat == null ? "" : galat, 17, 600, BAHAYA); g.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); isi.addView(g, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(this, 10)));
        Runnable lanjut = () -> { String a = e.getText().toString().trim(); if (a.matches("\\d{1,3}(\\.\\d{1,3}){3}")) hubungi(a); else g.setText("Alamat terdiri dari empat angka yang dipisah titik."); };
        e.setOnEditorActionListener((v, aksi, ev) -> { if (ev == null || ev.getAction() == KeyEvent.ACTION_DOWN) lanjut.run(); return true; });
        tombolIsi("Lanjut", true, lanjut); tombolIsi("Cari otomatis", false, this::cari); ketik(e);
    }

    private void hubungi(String a) {
        lepas(); int n = mulai(); judul("Menghubungi TV…"); tunggu();
        String nama = Settings.Global.getString(getContentResolver(), Settings.Global.DEVICE_NAME), tablet = nama == null ? Build.MODEL : nama;
        kerja.execute(() -> {
            try {
                KlienTv.Sesi s = new KlienTv.Sesi(a, PelayanTv.PORT, tablet);
                utama.post(() -> { if (n != langkah) { KlienTv.Sesi lama = sesi; sesi = s; lepas(); sesi = lama; } else { sesi = s; kode(a); } });
            } catch (IOException e) { utama.post(() -> { if (n == langkah) gagal(e, a); }); }
        });
    }

    private void gagal(IOException e, String a) {
        lepas(); String alasan = e instanceof Gagal ? ((Gagal) e).alasan : ""; mulai();
        judul(alasan.equals(Gagal.KODE_HABIS) ? "Kode sudah tidak berlaku" : alasan.equals(Gagal.TUNGGU) ? "Terlalu banyak percobaan" : "TV tidak menjawab");
        kalimat(alasan.equals(Gagal.KODE_HABIS) ? "Minta kode baru, lalu ketik angka yang tampil di TV." : alasan.equals(Gagal.TUNGGU) ? "Demi keamanan, tunggu 10 menit sebelum mencoba lagi." : "Pastikan aplikasi Dasbor sedang terbuka di TV, lalu coba lagi.");
        tombolIsi(alasan.equals(Gagal.KODE_HABIS) ? "Minta kode baru" : "Coba lagi", true, () -> hubungi(a)); tombolIsi("Cari TV lain", false, this::cari);
    }

    private void kode(String a) {
        int n = mulai(); judul("Ketik kode dari TV"); kalimat("Empat angka sedang tampil di layar " + sesi.nama + ".");
        EditText e = kolom(this, ""); gaya(e, 44, 800, TINTA); e.setInputType(InputType.TYPE_CLASS_NUMBER); e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(4)}); e.setLetterSpacing(.3f); e.setGravity(Gravity.CENTER);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI); e.setContentDescription("Kode empat angka"); isi.addView(e, ukuran(dp(this, 260), dp(this, 84), 0, dp(this, 22)));
        TextView g = teks(this, "", 17, 600, BAHAYA); g.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_ASSERTIVE); isi.addView(g, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(this, 12)));
        KlienTv.Sesi s = sesi;
        e.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence t, int x, int y, int z) { }
            public void onTextChanged(CharSequence t, int x, int y, int z) { }
            public void afterTextChanged(Editable t) {
                if (t.length() < 4) return;
                String k = t.toString(); e.setEnabled(false); g.setText("");
                kerja.execute(() -> {
                    try {
                        KlienTv.Tablet tb = s.kirimKode(k); Toko.dari(SambungActivity.this).simpanTv(new Toko.Tv(a, s.idTv, s.nama, tb));
                        utama.post(() -> { if (n == langkah) { Toast.makeText(SambungActivity.this, "Terhubung ke " + s.nama, Toast.LENGTH_SHORT).show(); finish(); } });
                    } catch (IOException x) {
                        utama.post(() -> {
                            if (n != langkah) return;
                            if (x instanceof Gagal && ((Gagal) x).alasan.equals(Gagal.KODE_SALAH)) { e.setEnabled(true); e.setText(""); g.setText("Kodenya belum cocok. Periksa angka di TV, lalu coba lagi."); ketik(e); }
                            else gagal(x, a);
                        });
                    }
                });
            }
        });
        tombolIsi("Pilih TV lain", false, this::cari); ketik(e);
    }

    private void ketik(EditText e) { e.requestFocus(); e.postDelayed(() -> getSystemService(InputMethodManager.class).showSoftInput(e, 0), 150); }
}
