package id.rumah.dasbor.tablet;

import static id.rumah.dasbor.tablet.Ui.*;

import android.app.AlertDialog;
import android.content.*;
import android.graphics.drawable.InsetDrawable;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import id.rumah.dasbor.inti.*;
import java.io.IOException;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Menyambungkan Google Calendar lewat alamat iCal, memilih yang tampil, dan melihat acara yang akan datang. */
final class HalamanKalender {
    private static final String PENGATURAN = "https://calendar.google.com/calendar/u/0/r/settings";
    private static final long SEGAR = 5 * 60000; private static final int MAKS_ACARA = 12;
    private static final DateTimeFormatter TANGGAL = DateTimeFormatter.ofPattern("EEEE, d MMM", new Locale("id", "ID"));

    /** Hasil pemeriksaan terakhir satu alamat; isi kosong berarti belum pernah berhasil. */
    private static final class Periksa { Ics.Isi isi; long waktu; boolean salah, gagal, sedang; }

    final View tampilan;
    private final MainActivity a; private final Toko toko; private final Handler utama = new Handler(Looper.getMainLooper()); private final ExecutorService kerja = Executors.newFixedThreadPool(2);
    private final Map<String, Periksa> hasil = new HashMap<>(); private final LinearLayout daftar, acara; private final Button libur; private String terakhir;

    HalamanKalender(MainActivity a) {
        this.a = a; toko = Toko.dari(a);
        LinearLayout isi = tumpuk(a); isi.setPadding(dp(a, 36), dp(a, 28), dp(a, 36), dp(a, 28));
        LinearLayout judul = baris(a); TextView h = teks(a, "Kalender", 30, 700, TINTA); h.setAccessibilityHeading(true); judul.addView(h, ukuran(0, SEPERLUNYA, 1, 0));
        Button tambah = tombol(a, "Sambungkan", true); tambah.setContentDescription("Sambungkan Google Calendar"); tambah.setOnClickListener(v -> sambungkan()); judul.addView(tambah); isi.addView(judul);
        daftar = tumpuk(a); isi.addView(daftar, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 12)));
        libur = tombol(a, "Tambahkan hari libur Indonesia", false); libur.setOnClickListener(v -> tambahLibur()); isi.addView(libur, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 18)));
        LinearLayout info = tumpuk(a); info.setBackground(kotak(a, BIRU_MUDA, 0, 18)); info.setPadding(dp(a, 24), dp(a, 20), dp(a, 24), dp(a, 20));
        info.addView(teks(a, "Tambah acara di Google Calendar seperti biasa", 19, 700, TINTA)); info.addView(teks(a, "Acara baru ikut muncul di TV. TV memeriksa kalender setiap 15 menit, jadi munculnya tidak langsung.", 17, 500, TINTA), ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 6)));
        isi.addView(info, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 20)));
        acara = tumpuk(a); isi.addView(acara, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 26)));
        ScrollView gulung = new ScrollView(a); gulung.setFillViewport(true); gulung.addView(tengah(a, isi)); tampilan = gulung;
    }

    void tutup() { kerja.shutdownNow(); }

    private List<JSONObject> kalender() { List<JSONObject> l = Data.daftar(toko.data(), "kalender"); Collections.reverse(l); return l; } // urut sesuai saat disambungkan

    private boolean ada(String alamat) { for (JSONObject k : kalender()) if (k.optString("alamat").equals(alamat)) return true; return false; }

    // --- Memeriksa isi kalender dari tablet

    /** Dipanggil saat halaman ini terlihat. Yang baru saja diperiksa tidak diambil ulang. */
    void segarkan() {
        long kini = SystemClock.elapsedRealtime();
        for (JSONObject k : kalender()) {
            String alamat = k.optString("alamat"); Periksa p = hasil.computeIfAbsent(alamat, x -> new Periksa());
            if (!p.sedang && (p.waktu == 0 || kini - p.waktu > SEGAR)) periksa(alamat, x -> gambar());
        }
        gambar();
    }

    private void periksa(String alamat, java.util.function.Consumer<Periksa> selesai) {
        Periksa p = hasil.computeIfAbsent(alamat, x -> new Periksa()); p.sedang = true;
        kerja.execute(() -> {
            Ics.Isi isi = null; boolean salah = false;
            try { isi = Kalender.ambil(alamat, System.currentTimeMillis()); } catch (Kalender.AlamatSalah e) { salah = true; } catch (IOException | RuntimeException e) { }
            Ics.Isi i = isi; boolean s = salah;
            utama.post(() -> { p.sedang = false; p.waktu = SystemClock.elapsedRealtime(); p.salah = s; p.gagal = i == null && !s; if (i != null) p.isi = i; if (!a.isDestroyed()) selesai.accept(p); });
        });
    }

    private void simpan(String alamat, Periksa p, String namaCadangan) {
        Set<Integer> pakai = new HashSet<>(); for (JSONObject k : kalender()) pakai.add(k.optInt("warna")); int warna = Kalender.WARNA[kalender().size() % Kalender.WARNA.length];
        for (int w : Kalender.WARNA) if (!pakai.contains(w)) { warna = w; break; }
        String nama = p.isi.nama.trim().isEmpty() ? namaCadangan : p.isi.nama.trim(); int w = warna;
        toko.ubah(d -> { try { return Data.tambah(d, "kalender", new JSONObject().put("judul", nama).put("alamat", alamat).put("warna", w).put("aktif", true), System.currentTimeMillis()); } catch (JSONException e) { throw new IllegalStateException(e); } });
        a.berubah();
    }

    private static String alasan(Periksa p) { return p.salah ? "Google tidak mengenali alamat ini. Salin ulang alamat rahasia dalam format iCal, lalu coba lagi." : "Kalender tidak terjangkau. Periksa sambungan internet tablet, lalu coba lagi."; }

    private void tambahLibur() {
        libur.setEnabled(false); libur.setText("Memeriksa…");
        periksa(Kalender.LIBUR_INDONESIA, p -> {
            libur.setEnabled(true); libur.setText("Tambahkan hari libur Indonesia");
            if (p.salah || p.gagal) Toast.makeText(a, "Kalender hari libur tidak terjangkau. Periksa sambungan internet tablet.", Toast.LENGTH_LONG).show(); else if (!ada(Kalender.LIBUR_INDONESIA)) simpan(Kalender.LIBUR_INDONESIA, p, "Hari libur Indonesia");
        });
    }

    // --- Menyambungkan

    private void sambungkan() {
        LinearLayout l = tumpuk(a); int q = dp(a, 28); l.setPadding(q, q, q, dp(a, 16));
        TextView h = teks(a, "Sambungkan Google Calendar", 24, 700, TINTA); h.setAccessibilityHeading(true); l.addView(h);
        String[] langkah = {"Buka setelan Google Calendar di peramban, bukan di aplikasinya. Lebih mudah lewat komputer.", "Di sebelah kiri, pilih kalender yang ingin ditampilkan, lalu Integrasikan kalender.", "Salin Alamat rahasia dalam format iCal, lalu tempel di bawah."};
        for (int i = 0; i < langkah.length; i++) { LinearLayout b = new LinearLayout(a); b.addView(teks(a, (i + 1) + ".", 17, 700, TINTA), ukuran(dp(a, 28), SEPERLUNYA, 0, 0)); b.addView(teks(a, langkah[i], 17, 500, TINTA), ukuran(0, SEPERLUNYA, 1, 0)); l.addView(b, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, i == 0 ? 16 : 10))); }
        Button buka = tombolTeks(a, "Buka setelannya di tablet ini", a.getColor(R.color.biru)); buka.setPadding(0, 0, 0, 0); buka.setGravity(Gravity.CENTER_VERTICAL | Gravity.START); buka.setOnClickListener(v -> bukaPeramban()); l.addView(buka, ukuran(SEPERLUNYA, SEPERLUNYA, 0, dp(a, 6)));

        TextView label = teks(a, "Alamat rahasia dalam format iCal", 16, 600, TINTA); l.addView(label, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 10)));
        LinearLayout form = baris(a); EditText e = kolom(a, "https://calendar.google.com/…/basic.ics"); e.setId(View.generateViewId()); label.setLabelFor(e.getId()); e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING); e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO); form.addView(e, ukuran(0, SEPERLUNYA, 1, 0));
        Button tempel = tombol(a, "Tempel", false); LinearLayout.LayoutParams tp = ukuran(SEPERLUNYA, SEPERLUNYA, 0, 0); tp.leftMargin = dp(a, 10); form.addView(tempel, tp); l.addView(form, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 8)));
        TextView galat = teks(a, "", 16, 600, BAHAYA); galat.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); galat.setVisibility(View.GONE); l.addView(galat, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 10)));
        l.addView(teks(a, "Alamat ini seperti kunci: siapa pun yang memilikinya bisa membaca kalender Anda. Dasbor menyimpannya hanya di tablet ini dan di TV.", 16, 500, REDUP), ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 12)));
        LinearLayout bawah = baris(a); Button batal = tombolTeks(a, "Batal", TINTA), jadi = tombol(a, "Sambungkan", true); bawah.addView(new View(a), ukuran(0, 1, 1, 0)); bawah.addView(batal); LinearLayout.LayoutParams jp = ukuran(SEPERLUNYA, SEPERLUNYA, 0, 0); jp.leftMargin = dp(a, 10); bawah.addView(jadi, jp); l.addView(bawah, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 18)));

        ScrollView s = new ScrollView(a); s.addView(l); AlertDialog d = new AlertDialog.Builder(a).setView(s).create();
        java.util.function.Consumer<String> tulisGalat = t -> { galat.setText(t); galat.setVisibility(t.isEmpty() ? View.GONE : View.VISIBLE); };
        tempel.setOnClickListener(v -> {
            android.content.ClipboardManager m = a.getSystemService(android.content.ClipboardManager.class); ClipData c = m.getPrimaryClip(); CharSequence t = c == null || c.getItemCount() == 0 ? null : c.getItemAt(0).coerceToText(a);
            if (t == null || t.toString().trim().isEmpty()) { tulisGalat.accept("Belum ada yang disalin di tablet ini."); return; }
            e.setText(t.toString().trim()); e.setSelection(e.length()); tulisGalat.accept("");
        });
        Runnable kirim = () -> {
            if (!jadi.isEnabled()) return; String alamat = Kalender.rapikan(e.getText().toString());
            if (alamat == null) { tulisGalat.accept(e.getText().toString().trim().isEmpty() ? "Tempel dulu alamatnya di kolom ini." : "Ini bukan alamat iCal. Alamat yang benar diawali https dan berakhiran .ics."); return; }
            if (ada(alamat)) { tulisGalat.accept("Kalender ini sudah tersambung."); return; }
            tulisGalat.accept(""); jadi.setEnabled(false); jadi.setAlpha(.5f); jadi.setText("Memeriksa…");
            periksa(alamat, p -> {
                if (!d.isShowing()) return;
                jadi.setEnabled(true); jadi.setAlpha(1); jadi.setText("Sambungkan");
                if (p.salah || p.gagal) { hasil.remove(alamat); tulisGalat.accept(alasan(p)); } else { if (!ada(alamat)) simpan(alamat, p, "Google Calendar"); d.dismiss(); }
            });
        };
        jadi.setOnClickListener(v -> kirim.run()); e.setOnEditorActionListener((v, aksi, k) -> { if (k == null || k.getAction() == KeyEvent.ACTION_DOWN) kirim.run(); return true; }); batal.setOnClickListener(v -> d.dismiss());
        d.show(); d.getWindow().setBackgroundDrawable(new InsetDrawable(kotak(a, PUTIH, 0, 24), dp(a, 8))); d.getWindow().setLayout(Math.min(dp(a, 680), a.getResources().getDisplayMetrics().widthPixels - dp(a, 32)), SEPERLUNYA);
    }

    /** Lewat peramban, karena aplikasi Google Calendar tidak menampilkan alamat iCal. */
    private void bukaPeramban() {
        try { a.startActivity(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER).setData(Uri.parse(PENGATURAN)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (ActivityNotFoundException x) { Toast.makeText(a, "Tidak ada peramban di tablet ini", Toast.LENGTH_LONG).show(); }
    }

    // --- Tampilan

    void gambar() {
        List<JSONObject> l = kalender(); StringBuilder tanda = new StringBuilder(l.toString()).append(LocalDateTime.now(Kalender.ZONA).withSecond(0).withNano(0));
        for (JSONObject k : l) { Periksa p = hasil.get(k.optString("alamat")); if (p != null) tanda.append(p.waktu).append(p.salah).append(p.gagal).append(p.sedang); }
        if (tanda.toString().equals(terakhir)) return; terakhir = tanda.toString();
        libur.setVisibility(ada(Kalender.LIBUR_INDONESIA) ? View.GONE : View.VISIBLE); daftar.removeAllViews(); acara.removeAllViews();
        if (l.isEmpty()) { daftar.addView(teks(a, "Belum ada kalender. Sambungkan Google Calendar supaya acaranya tampil di TV.", 18, 500, REDUP)); return; }
        daftar.addView(teks(a, "Centang yang ingin ditampilkan di TV", 17, 500, REDUP));
        for (JSONObject k : l) {
            String id = k.optString("id"), nama = k.optString("judul"); Periksa p = hasil.get(k.optString("alamat"));
            LinearLayout b = baris(a); View titik = new View(a); titik.setBackground(kotak(a, k.optInt("warna"), 0, 10)); b.addView(titik, ukuran(dp(a, 20), dp(a, 20), 0, 0));
            CheckBox c = gaya(new CheckBox(a), 20, 600, TINTA); c.setText(nama); c.setChecked(k.optBoolean("aktif", true)); c.setMinHeight(dp(a, 66)); c.setPadding(dp(a, 14), dp(a, 10), 0, dp(a, 10)); c.setOnCheckedChangeListener((v, ya) -> v.post(() -> ubah(id, "aktif", ya)));
            LinearLayout.LayoutParams cp = ukuran(0, SEPERLUNYA, 1, 0); cp.leftMargin = dp(a, 12); b.addView(c, cp);
            Button hapus = tombolTeks(a, "Hapus", BAHAYA); hapus.setContentDescription("Hapus kalender " + nama); boolean[] yakin = {false};
            hapus.setOnClickListener(v -> { if (yakin[0]) { ubah(id, "hapus", true); return; } yakin[0] = true; hapus.setText("Ketuk lagi untuk menghapus"); hapus.setContentDescription("Ketuk lagi untuk menghapus kalender " + nama); }); b.addView(hapus);
            daftar.addView(b); if (p != null && p.salah) daftar.addView(teks(a, "Alamatnya tidak berlaku lagi. Hapus, lalu sambungkan ulang dengan alamat yang baru.", 16, 600, BAHAYA), ukuran(LEBAR_PENUH, SEPERLUNYA, 0, 0));
            View garis = new View(a); garis.setBackgroundColor(GARIS); daftar.addView(garis, ukuran(LEBAR_PENUH, dp(a, 2), 0, p != null && p.salah ? dp(a, 12) : 0));
        }
        gambarAcara(l);
    }

    private void gambarAcara(List<JSONObject> l) {
        List<Kalender.Acara> semua = new ArrayList<>(); boolean sedang = false, gagal = false, aktif = false;
        for (JSONObject k : l) {
            if (!k.optBoolean("aktif", true)) continue; aktif = true; Periksa p = hasil.get(k.optString("alamat")); if (p == null) { sedang = true; continue; }
            sedang |= p.sedang && p.isi == null; gagal |= p.gagal; if (p.isi != null) for (Ics.Event e : p.isi.acara) semua.add(new Kalender.Acara(e.start, e.end, e.allDay, e.title, k.optInt("warna")));
        }
        if (!aktif) return;
        TextView h = teks(a, "Yang akan datang", 20, 700, TINTA); h.setAccessibilityHeading(true); acara.addView(h);
        if (gagal) acara.addView(teks(a, "Sebagian kalender tidak terjangkau dari tablet. Periksa sambungan internetnya.", 17, 500, REDUP), ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 8)));
        LocalDate hariIni = LocalDate.now(Kalender.ZONA); long kini = System.currentTimeMillis(); Set<Kalender.Acara> sudah = Collections.newSetFromMap(new IdentityHashMap<>());
        for (int i = 0; i < 15 && sudah.size() < MAKS_ACARA; i++) {
            LocalDate d = hariIni.plusDays(i); String hari = i == 0 ? "Hari ini" : i == 1 ? "Besok" : TANGGAL.format(d);
            for (Kalender.Acara x : Kalender.pada(semua, d, Kalender.ZONA)) {
                if (sudah.size() >= MAKS_ACARA || x.selesai <= kini && x.mulai < kini || !sudah.add(x)) continue;
                String jam = x.jam(d, Kalender.ZONA); LinearLayout b = baris(a); b.setMinimumHeight(dp(a, 58)); View titik = new View(a); titik.setBackground(kotak(a, x.warna, 0, 7)); b.addView(titik, ukuran(dp(a, 14), dp(a, 14), 0, 0));
                TextView w = teks(a, jam.equals("Seharian") ? hari : hari + ", " + jam, 18, 500, REDUP); LinearLayout.LayoutParams wp = ukuran(dp(a, 210), SEPERLUNYA, 0, 0); wp.leftMargin = dp(a, 16); b.addView(w, wp);
                TextView j = teks(a, x.judul, 18, 600, TINTA); j.setPadding(dp(a, 12), dp(a, 8), 0, dp(a, 8)); b.addView(j, ukuran(0, SEPERLUNYA, 1, 0)); acara.addView(b); View garis = new View(a); garis.setBackgroundColor(GARIS); acara.addView(garis, ukuran(LEBAR_PENUH, dp(a, 2), 0, 0));
            }
        }
        if (sudah.isEmpty() && (sedang || !gagal)) acara.addView(teks(a, sedang ? "Memeriksa acara…" : "Tidak ada acara dalam dua minggu ke depan.", 17, 500, REDUP), ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 8)));
    }

    private void ubah(String id, String kunci, Object nilai) { toko.ubah(d -> Data.ubah(d, "kalender", id, kunci, nilai, System.currentTimeMillis())); a.berubah(); }
}
