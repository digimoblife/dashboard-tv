package id.rumah.dasbor.tablet;

import static id.rumah.dasbor.tablet.Ui.*;

import android.app.*;
import android.graphics.drawable.InsetDrawable;
import android.text.InputFilter;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import id.rumah.dasbor.inti.*;
import java.time.*;
import java.util.*;
import org.json.JSONObject;

/** Menambah, mengubah, mencoba, dan mematikan pengingat yang muncul di TV. */
final class HalamanPengingat {
    private static final String[] ULANG = {Pengingat.SEKALI, Pengingat.HARIAN, Pengingat.KERJA}, NAMA_ULANG = {"Sekali", "Setiap hari", "Senin–Jumat"};

    final View tampilan;
    private final MainActivity a; private final Toko toko; private final LinearLayout daftar; private final Isian baru; private String terakhir;

    HalamanPengingat(MainActivity a) {
        this.a = a; toko = Toko.dari(a);
        LinearLayout isi = tumpuk(a); isi.setPadding(dp(a, 36), dp(a, 28), dp(a, 36), dp(a, 28));
        TextView h = teks(a, "Pengingat", 30, 700, TINTA); h.setAccessibilityHeading(true); isi.addView(h);
        Button tambah = tombol(a, "Tambah", true); baru = new Isian("Ingatkan tentang", jamBulat(), 0, tambah, this::tambah); isi.addView(baru.tampilan, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 20))); tambah.setOnClickListener(v -> tambah());
        daftar = tumpuk(a); isi.addView(daftar, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 18)));
        isi.addView(teks(a, "Pengingat muncul di TV selama 10 detik dengan satu nada pendek, lalu menutup sendiri, juga saat TV membuka aplikasi lain. Pengingat baru sampai ke TV begitu Dasbor terbuka di sana.", 16, 500, REDUP), ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 22)));
        ScrollView gulung = new ScrollView(a); gulung.setFillViewport(true); gulung.addView(tengah(a, isi)); tampilan = gulung;
    }

    /** Usulan awal: jam bulat berikutnya. */
    private static int jamBulat() { return (LocalTime.now(Kalender.ZONA).getHour() + 1) % 24 * 60; }

    static String jam(int menit) { return String.format(Locale.ROOT, "%02d.%02d", menit / 60, menit % 60); }

    private static int nomorUlang(JSONObject p) { return Math.max(0, Arrays.asList(ULANG).indexOf(p.optString("ulang"))); }

    /** Isian yang sama untuk menambah dan mengubah: judul, jam, dan pengulangan. */
    private final class Isian {
        final LinearLayout tampilan = tumpuk(a); final EditText judul; int menit, ulang; private final Button jam; private final Segmen pilih; private final TextView ket;

        Isian(String nama, int menit, int ulang, Button aksi, Runnable kirim) {
            TextView l = teks(a, nama, 16, 600, TINTA); judul = kolom(a, "Misalnya: minum obat"); judul.setId(View.generateViewId()); l.setLabelFor(judul.getId()); judul.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});
            judul.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI); judul.setOnEditorActionListener((v, x, e) -> { if (e == null || e.getAction() == KeyEvent.ACTION_DOWN) kirim.run(); return true; });
            tampilan.addView(l); LinearLayout b = baris(a); b.addView(judul, ukuran(0, SEPERLUNYA, 1, 0)); jam = tombol(a, "", false); jam.setMinWidth(dp(a, 120)); jam.setOnClickListener(v -> pilihJam());
            LinearLayout.LayoutParams p = ukuran(SEPERLUNYA, SEPERLUNYA, 0, 0); p.leftMargin = dp(a, 12); b.addView(jam, p); tampilan.addView(b, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 8)));
            pilih = new Segmen(a, NAMA_ULANG, this::setUlang); tampilan.addView(pilih, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 12)));
            LinearLayout c = baris(a); ket = teks(a, "", 17, 500, REDUP); c.addView(ket, ukuran(0, SEPERLUNYA, 1, 0)); if (aksi != null) c.addView(aksi); tampilan.addView(c, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 12)));
            this.menit = menit; setUlang(ulang);
        }

        private void setUlang(int n) { ulang = n; pilih.aktifkan(n); segarkan(); }

        private void pilihJam() { TimePickerDialog d = new TimePickerDialog(a, (v, j, m) -> { menit = j * 60 + m; segarkan(); }, menit / 60, menit % 60, true); d.show(); }

        void segarkan() {
            jam.setText(jam(menit)); jam.setContentDescription("Jam " + jam(menit) + ", ketuk untuk mengubah"); long kini = System.currentTimeMillis();
            ket.setText("Muncul " + (ulang == 0 ? Pengingat.tanggal(menit, kini).equals(LocalDate.now(Kalender.ZONA)) ? "hari ini" : "besok" : ulang == 1 ? "setiap hari" : "Senin sampai Jumat") + " pukul " + jam(menit));
        }
    }

    private void tambah() {
        String j = baru.judul.getText().toString().trim(); if (j.isEmpty()) { baru.judul.requestFocus(); Toast.makeText(a, "Tulis dulu apa yang perlu diingatkan", Toast.LENGTH_SHORT).show(); return; }
        long kini = System.currentTimeMillis(); toko.ubah(d -> Data.tambah(d, "pengingat", Pengingat.isi(j, baru.menit, ULANG[baru.ulang], kini), kini)); baru.judul.setText(""); a.berubah();
    }

    private void ganti(String id, JSONObject isi) { toko.ubah(d -> Data.ubah(d, "pengingat", id, isi, System.currentTimeMillis())); }

    private void aktifkan(JSONObject p, boolean ya) {
        long kini = System.currentTimeMillis();
        // Yang hanya sekali dan sudah lewat dijadwalkan lagi ke jam yang sama berikutnya.
        if (ya) ganti(p.optString("id"), Pengingat.isi(p.optString("judul"), p.optInt("menit"), p.optString("ulang"), kini)); else toko.ubah(d -> Data.ubah(d, "pengingat", p.optString("id"), "aktif", false, kini));
        a.berubah();
    }

    private static boolean sudahLewat(JSONObject p, long kini) { return p.optString("ulang").equals(Pengingat.SEKALI) && Pengingat.berikut(p, kini) < 0; }

    void gambar() {
        long kini = System.currentTimeMillis(); baru.segarkan(); List<JSONObject> l = Data.daftar(toko.data(), "pengingat");
        l.sort(Comparator.comparing((JSONObject p) -> sudahLewat(p, kini)).thenComparing(p -> p.optInt("menit")).thenComparing(p -> p.optString("id")));
        StringBuilder s = new StringBuilder(l.toString()).append(LocalDate.now(Kalender.ZONA)); for (JSONObject p : l) s.append(sudahLewat(p, kini)); if (s.toString().equals(terakhir)) return; terakhir = s.toString();
        daftar.removeAllViews();
        if (l.isEmpty()) { daftar.addView(teks(a, "Belum ada pengingat.", 18, 500, REDUP), ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 8))); return; }
        daftar.addView(teks(a, "Ketuk pengingat untuk mengubah atau menghapusnya", 17, 500, REDUP));
        for (JSONObject p : l) {
            String judul = p.optString("judul"), jam = jam(p.optInt("menit")); boolean lewat = sudahLewat(p, kini), nyala = p.optBoolean("aktif", true) && !lewat; int u = nomorUlang(p);
            String ulang = lewat ? "Sekali, sudah lewat" : u != 0 ? NAMA_ULANG[u] : "Sekali, " + (LocalDate.now(Kalender.ZONA).toString().equals(p.optString("tanggal")) ? "hari ini" : "besok");
            LinearLayout b = baris(a), t = baris(a), k = tumpuk(a); b.setMinimumHeight(dp(a, 88)); t.setMinimumHeight(dp(a, 80)); t.setBackground(riak(a, null, 0x22171513, 12)); t.setFocusable(true); t.setContentDescription(judul + ", pukul " + jam + ", " + ulang + ". Ketuk untuk mengubah"); t.setOnClickListener(v -> rincian(p));
            TextView j = teks(a, jam, 28, 700, nyala ? TINTA : REDUP); j.setMinWidth(dp(a, 92)); t.addView(j); k.addView(teks(a, judul, 20, 600, nyala ? TINTA : REDUP)); k.addView(teks(a, ulang, 16, 500, REDUP), ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 2)));
            LinearLayout.LayoutParams kp = ukuran(0, SEPERLUNYA, 1, 0); kp.leftMargin = dp(a, 12); t.addView(k, kp); b.addView(t, ukuran(0, SEPERLUNYA, 1, 0));
            Button coba = tombolTeks(a, "Coba di TV", TINTA); coba.setBackground(riak(a, kotak(a, PUTIH, TEPI, 12), 0x33171513, 12)); coba.setContentDescription("Coba di TV: " + judul); coba.setOnClickListener(v -> coba(p));
            LinearLayout.LayoutParams cp = ukuran(SEPERLUNYA, SEPERLUNYA, 0, 0); cp.leftMargin = dp(a, 12); b.addView(coba, cp);
            CheckBox c = gaya(new CheckBox(a), 16, 600, TINTA); c.setText("Aktif"); c.setContentDescription("Aktif: " + judul); c.setChecked(nyala); c.setMinHeight(dp(a, 56)); c.setPadding(dp(a, 6), 0, 0, 0); c.setOnCheckedChangeListener((v, ya) -> v.post(() -> aktifkan(p, ya)));
            LinearLayout.LayoutParams xp = ukuran(SEPERLUNYA, SEPERLUNYA, 0, 0); xp.leftMargin = dp(a, 12); b.addView(c, xp); daftar.addView(b);
            View garis = new View(a); garis.setBackgroundColor(GARIS); daftar.addView(garis, ukuran(LEBAR_PENUH, dp(a, 2), 0, 0));
        }
    }

    /** TV menampilkan contohnya segera; permintaan ini kedaluwarsa dalam dua menit. */
    private void coba(JSONObject p) {
        if (toko.tv() == null) { Toast.makeText(a, "Hubungkan TV dulu", Toast.LENGTH_SHORT).show(); return; }
        toko.ubah(d -> Data.setAtur(d, "coba", p.optString("id"), System.currentTimeMillis())); a.berubah();
    }

    private void rincian(JSONObject p) {
        String id = p.optString("id"); LinearLayout l = tumpuk(a); int q = dp(a, 28); l.setPadding(q, q, q, dp(a, 16)); TextView h = teks(a, "Ubah pengingat", 24, 700, TINTA); h.setAccessibilityHeading(true); l.addView(h);
        AlertDialog[] d = {null}; Runnable[] simpan = {null}; Isian e = new Isian("Ingatkan tentang", p.optInt("menit"), nomorUlang(p), null, () -> simpan[0].run()); e.judul.setText(p.optString("judul")); l.addView(e.tampilan, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 16)));
        Button hapus = tombolTeks(a, "Hapus", BAHAYA), batal = tombolTeks(a, "Batal", TINTA), jadi = tombol(a, "Simpan", true); LinearLayout b = baris(a); b.addView(hapus); b.addView(new View(a), ukuran(0, 1, 1, 0)); b.addView(batal); LinearLayout.LayoutParams jp = ukuran(SEPERLUNYA, SEPERLUNYA, 0, 0); jp.leftMargin = dp(a, 10); b.addView(jadi, jp); l.addView(b, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 20)));
        simpan[0] = () -> { String j = e.judul.getText().toString().trim(); if (j.isEmpty()) { e.judul.requestFocus(); return; } ganti(id, Pengingat.isi(j, e.menit, ULANG[e.ulang], System.currentTimeMillis())); d[0].dismiss(); a.berubah(); };
        boolean[] yakin = {false}; hapus.setOnClickListener(v -> { if (!yakin[0]) { yakin[0] = true; hapus.setText("Ketuk lagi untuk menghapus"); return; } toko.ubah(t -> Data.ubah(t, "pengingat", id, "hapus", true, System.currentTimeMillis())); d[0].dismiss(); a.berubah(); });
        jadi.setOnClickListener(v -> simpan[0].run()); batal.setOnClickListener(v -> d[0].dismiss());
        ScrollView s = new ScrollView(a); s.addView(l); d[0] = new AlertDialog.Builder(a).setView(s).create(); d[0].show(); d[0].getWindow().setBackgroundDrawable(new InsetDrawable(kotak(a, PUTIH, 0, 24), dp(a, 8))); d[0].getWindow().setLayout(Math.min(dp(a, 640), a.getResources().getDisplayMetrics().widthPixels - dp(a, 32)), SEPERLUNYA);
    }
}
