package id.rumah.dasbor.tablet;

import static id.rumah.dasbor.tablet.Ui.*;

import android.graphics.Rect;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import id.rumah.dasbor.inti.*;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONObject;

/** Memilih kamera yang tampil di TV, dan tempat mengisi nama pengguna serta kata sandinya. Videonya sendiri tidak pernah lewat tablet. */
final class HalamanCctv {
    private static final String[] NAMA = {"Ruang Tamu", "Kamar Bayi", "Keduanya"}, KET = {"Satu layar penuh", "Terlihat siapa pun di depan TV", "Berdampingan"}, KEMBALI = {Cctv.LIMA, Cctv.TIGA_PULUH, Cctv.TETAP};
    private static final int TUNGGU = 5000;

    final View tampilan;
    private final MainActivity a; private final Toko toko; private final Handler utama = new Handler(Looper.getMainLooper()); private final ExecutorService kerja = Executors.newFixedThreadPool(Cctv.Kamera.values().length);
    private final Button[] tombol = new Button[NAMA.length]; private final TextView[] ket = new TextView[NAMA.length]; private final Segmen kembali; private final EditText nama, sandi; private final Button periksa; private final TextView hasil; private boolean sedang;

    HalamanCctv(MainActivity a) {
        this.a = a; toko = Toko.dari(a);
        LinearLayout isi = tumpuk(a); isi.setPadding(dp(a, 36), dp(a, 28), dp(a, 36), dp(a, 28)); isi.addView(judul("CCTV", 30));
        isi.addView(teks(a, "Pilih kamera yang tampil di TV. Dengan remote, tekan Atas atau Bawah untuk berganti kamera.", 17, 500, REDUP), ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 6)));
        for (int i = 0; i < NAMA.length; i++) {
            Cctv.Pilihan p = Cctv.Pilihan.values()[i]; LinearLayout b = baris(a), t = tumpuk(a); b.setMinimumHeight(dp(a, 88)); t.addView(teks(a, NAMA[i], 20, 600, TINTA)); t.addView(ket[i] = teks(a, "", 17, 500, REDUP), ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 2))); b.addView(t, ukuran(0, SEPERLUNYA, 1, 0));
            tombol[i] = tombol(a, "", false); tombol[i].setMinWidth(dp(a, 150)); tombol[i].setOnClickListener(v -> pilih(p)); b.addView(tombol[i]); isi.addView(b, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, i == 0 ? dp(a, 8) : 0)); garis(isi);
        }
        isi.addView(judul("Kembali ke Dasbor otomatis", 20), ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 26)));
        kembali = new Segmen(a, new String[]{"Setelah 5 menit", "Setelah 30 menit", "Tetap tampil"}, i -> atur(d -> Data.setAtur(d, Cctv.KEMBALI, KEMBALI[i], System.currentTimeMillis()))); isi.addView(kembali, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 12)));

        LinearLayout masuk = tumpuk(a); masuk.setBackground(kotak(a, BIRU_MUDA, 0, 18)); masuk.setPadding(dp(a, 24), dp(a, 20), dp(a, 24), dp(a, 22)); masuk.addView(judul("Masuk ke kamera", 20));
        masuk.addView(teks(a, "Cukup diisi sekali untuk kedua kamera. Disimpan hanya di tablet ini dan di TV.", 17, 500, TINTA), ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 6)));
        nama = isian(masuk, "Nama pengguna", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, EditorInfo.IME_ACTION_NEXT); nama.setTypeface(huruf(a, 500));
        sandi = isian(masuk, "Kata sandi", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD, EditorInfo.IME_ACTION_DONE); sandi.setTypeface(huruf(a, 500)); sandi.setOnEditorActionListener((v, aksi, k) -> { if (k == null || k.getAction() == KeyEvent.ACTION_DOWN) periksa(); return true; });
        nama.setText(Data.atur(toko.data(), Cctv.NAMA, "")); periksa = tombol(a, "", true); periksa.setOnClickListener(v -> periksa()); masuk.addView(periksa, ukuran(SEPERLUNYA, SEPERLUNYA, 0, dp(a, 18)));
        hasil = teks(a, "", 17, 600, TINTA); hasil.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); hasil.setVisibility(View.GONE); masuk.addView(hasil, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 14))); isi.addView(masuk, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 28)));
        TextWatcher w = new TextWatcher() { @Override public void beforeTextChanged(CharSequence s, int i, int n, int m) { } @Override public void onTextChanged(CharSequence s, int i, int n, int m) { } @Override public void afterTextChanged(Editable e) { gambarMasuk(); } }; nama.addTextChangedListener(w); sandi.addTextChangedListener(w);
        ScrollView gulung = new ScrollView(a); gulung.setFillViewport(true); gulung.addView(tengah(a, isi)); tampilan = gulung;
    }

    void tutup() { kerja.shutdownNow(); }

    private TextView judul(String t, float ukuran) { TextView h = teks(a, t, ukuran, 700, TINTA); h.setAccessibilityHeading(true); return h; }

    private void garis(LinearLayout l) { View g = new View(a); g.setBackgroundColor(GARIS); l.addView(g, ukuran(LEBAR_PENUH, dp(a, 2), 0, 0)); }

    private EditText isian(LinearLayout l, String label, int jenis, int aksi) {
        TextView t = teks(a, label, 16, 600, TINTA); l.addView(t, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 16))); EditText e = kolom(a, ""); e.setId(View.generateViewId()); t.setLabelFor(e.getId()); e.setInputType(jenis);
        e.setImeOptions(aksi | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING); e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO); e.setSaveEnabled(false); l.addView(e, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 6))); return e;
    }

    private void atur(java.util.function.UnaryOperator<JSONObject> f) { toko.ubah(f); a.berubah(); }

    private Cctv.Pilihan tampil() { long kini = System.currentTimeMillis(); return Halaman.dari(toko.data(), kini) == Halaman.CCTV ? Cctv.Pilihan.dari(toko.data()) : null; }

    private void pilih(Cctv.Pilihan p) {
        if (p == tampil()) { atur(d -> Halaman.buka(d, Halaman.BERANDA, System.currentTimeMillis())); return; }
        if (!Cctv.adaSandi(toko.data())) { Toast.makeText(a, "Isi dulu nama pengguna dan kata sandi kamera", Toast.LENGTH_LONG).show(); (nama.length() == 0 ? nama : sandi).requestFocus(); return; }
        atur(d -> Cctv.buka(d, p, System.currentTimeMillis()));
    }

    // --- Masuk ke kamera

    private String namaBaru() { return nama.getText().toString().trim(); }
    private boolean diganti() { return sandi.length() > 0 || !namaBaru().equals(Data.atur(toko.data(), Cctv.NAMA, "")); }

    private void tulis(String t, boolean salah) { hasil.setText(t); hasil.setTextColor(salah ? BAHAYA : TINTA); hasil.setVisibility(t.isEmpty() ? View.GONE : View.VISIBLE); hasil.post(() -> hasil.requestRectangleOnScreen(new Rect(0, 0, hasil.getWidth(), hasil.getHeight() + dp(a, 24)))); }

    /** Isian baru disimpan hanya bila tidak ditolak kamera, jadi salah ketik tidak memutus yang sudah berjalan. */
    private void periksa() {
        if (sedang) return; String n = namaBaru(), s = sandi.length() > 0 ? sandi.getText().toString() : Data.atur(toko.data(), Cctv.SANDI, "");
        if (n.isEmpty() || s.isEmpty()) { tulis(n.isEmpty() ? "Isi nama penggunanya." : "Isi kata sandinya.", true); (n.isEmpty() ? nama : sandi).requestFocus(); return; }
        a.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(sandi.getWindowToken(), 0); sedang = true; tulis("Memeriksa kedua kamera…", false); gambarMasuk();
        long kini = System.currentTimeMillis(); JSONObject coba = Data.setAtur(Data.setAtur(toko.data(), Cctv.NAMA, n, kini), Cctv.SANDI, s, kini); Cctv.Kamera[] k = Cctv.Kamera.values(); String[] jawab = new String[k.length]; int[] sisa = {k.length}, ditolak = {0}, terhubung = {0};
        for (int i = 0; i < k.length; i++) {
            int ke = i; kerja.execute(() -> {
                String j; boolean tolak = false, ya = false; try { Cctv.periksa(coba, k[ke], TUNGGU); j = "tersambung"; ya = true; } catch (Rtsp.Ditolak e) { j = "menolak nama pengguna atau kata sandi ini"; tolak = true; } catch (IOException | RuntimeException e) { j = "tidak menjawab"; }
                String x = j; boolean t = tolak, y = ya; utama.post(() -> { jawab[ke] = k[ke].nama + ": " + x; if (t) ditolak[0]++; if (y) terhubung[0]++; if (--sisa[0] == 0) selesai(n, s, String.join("\n", jawab), ditolak[0] == 0 || terhubung[0] > 0, terhubung[0] == k.length); });
            });
        }
    }

    private void selesai(String n, String s, String jawab, boolean simpan, boolean semua) {
        sedang = false; if (a.isDestroyed()) return; boolean baru = diganti();
        if (simpan && baru) { long kini = System.currentTimeMillis(); toko.ubah(d -> Data.setAtur(Data.setAtur(d, Cctv.NAMA, n, kini), Cctv.SANDI, s, kini)); sandi.setText(""); nama.setText(n); }
        tulis(jawab + (baru ? simpan ? "\nSudah disimpan." : "\nBelum disimpan. Periksa ejaannya, termasuk huruf besar dan kecil." : ""), !semua); a.berubah();
    }

    private void gambarMasuk() {
        if (periksa == null) return; boolean ada = Cctv.adaSandi(toko.data()); periksa.setText(sedang ? "Memeriksa…" : diganti() || !ada ? "Simpan dan periksa" : "Periksa kamera"); periksa.setEnabled(!sedang); periksa.setAlpha(sedang ? .5f : 1); sandi.setHint(ada ? "Sudah tersimpan" : "");
    }

    void gambar() {
        Cctv.Pilihan kini = tampil(); String k = Data.atur(toko.data(), Cctv.KEMBALI, Cctv.LIMA); kembali.aktifkan(Math.max(0, Arrays.asList(KEMBALI).indexOf(k)));
        for (int i = 0; i < tombol.length; i++) { boolean ya = kini == Cctv.Pilihan.values()[i]; ket[i].setText(ya ? "Sedang dipilih untuk TV" : KET[i]); tombol[i].setText(ya ? "Tutup" : "Tampilkan"); tombol[i].setContentDescription((ya ? "Tutup " : "Tampilkan ") + NAMA[i]); }
        gambarMasuk();
    }
}
