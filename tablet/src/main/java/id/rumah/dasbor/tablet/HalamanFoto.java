package id.rumah.dasbor.tablet;

import static id.rumah.dasbor.tablet.Ui.*;

import android.app.AlertDialog;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.text.*;
import android.util.LruCache;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import id.rumah.dasbor.inti.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONObject;

/** Menambah, menamai, dan menghapus foto keluarga, serta memilih gaya bingkai di TV. */
final class HalamanFoto extends BaseAdapter {
    static final int PILIH = 7;
    private static final String[] GAYA = {"penuh", "bingkai", "kolase"};
    // Tetap berjalan walau layar diputar atau aplikasi ditinggalkan saat menyalin banyak foto.
    private static final ExecutorService salin = Executors.newSingleThreadExecutor();

    final View tampilan;
    private final MainActivity a; private final Toko toko; private final Handler utama = new Handler(Looper.getMainLooper());
    private final ExecutorService muat = Executors.newFixedThreadPool(2);
    private final LruCache<String, Bitmap> gambar = new LruCache<String, Bitmap>(48 << 20) { @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); } };
    private final Segmen gaya; private final TextView info; private final Button tambah;
    private List<JSONObject> foto = new ArrayList<>(); private Set<String> menunggu = new HashSet<>(); private String terakhir;

    HalamanFoto(MainActivity a) {
        this.a = a; toko = Toko.dari(a);
        LinearLayout atas = tumpuk(a); atas.setPadding(0, dp(a, 28), 0, dp(a, 6));
        LinearLayout judul = baris(a); TextView h = teks(a, "Foto keluarga", 30, 700, TINTA); h.setAccessibilityHeading(true); judul.addView(h, ukuran(0, SEPERLUNYA, 1, 0));
        tambah = tombol(a, "Tambah foto", true); tambah.setOnClickListener(v -> pilih()); judul.addView(tambah); atas.addView(judul);
        LinearLayout label = baris(a); label.addView(teks(a, "Gaya bingkai", 17, 600, TINTA), ukuran(0, SEPERLUNYA, 1, 0)); label.addView(teks(a, "Foto lebar memenuhi layar TV, foto tegak tampil utuh", 17, 500, REDUP)); atas.addView(label, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 20)));
        gaya = new Segmen(a, new String[]{"Layar penuh", "Bingkai kayu", "Kolase"}, i -> { atur("gaya", GAYA[i]); atur("tampil", "bingkai"); a.berubah(); }); atas.addView(gaya, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 10)));
        info = teks(a, "", 18, 500, REDUP); info.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); atas.addView(info, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 18)));
        ListView l = new ListView(a); l.setDivider(null); l.setSelector(android.R.color.transparent); l.setItemsCanFocus(true); l.setPadding(dp(a, 36), 0, dp(a, 36), dp(a, 20)); l.setClipToPadding(false); l.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_OVERLAY);
        l.addHeaderView(atas, null, false); l.setAdapter(this); tampilan = tengah(a, l, LEBAR_PENUH);
    }

    private void atur(String kunci, String nilai) { toko.ubah(d -> Data.setAtur(d, kunci, nilai, System.currentTimeMillis())); }

    void gambar() {
        foto = Data.daftar(toko.data(), "foto"); menunggu = toko.fotoMenunggu(); gaya.aktifkan(Arrays.asList(GAYA).indexOf(Data.atur(toko.data(), "gaya", "penuh")));
        if (tambah.isEnabled()) info.setText(foto.isEmpty() ? "Belum ada foto. Foto yang Anda tambahkan akan tampil bergantian di TV." : foto.size() == 1 ? "1 foto" : foto.size() + " foto, berganti setiap menit di TV");
        String kini = foto + "|" + menunggu; if (!kini.equals(terakhir)) { terakhir = kini; notifyDataSetChanged(); }
    }

    void tutup() { muat.shutdownNow(); }

    // --- Menambah foto

    private void pilih() {
        Intent i;
        if (Build.VERSION.SDK_INT >= 33) i = new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*").putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX, Math.min(100, MediaStore.getPickImagesMaxLimit()));
        else i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try { a.startActivityForResult(i, PILIH); }
        catch (ActivityNotFoundException e) { try { a.startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), PILIH); } catch (ActivityNotFoundException x) { Toast.makeText(a, "Tablet ini tidak punya pemilih foto", Toast.LENGTH_LONG).show(); } }
    }

    void terpilih(Intent d) {
        List<Uri> l = new ArrayList<>(); ClipData c = d.getClipData();
        if (c != null) for (int i = 0; i < c.getItemCount(); i++) l.add(c.getItemAt(i).getUri()); else if (d.getData() != null) l.add(d.getData());
        if (l.isEmpty()) return;
        tambah.setEnabled(false); tambah.setAlpha(.5f); info.setText("Menyiapkan " + l.size() + " foto…");
        ContentResolver r = a.getApplicationContext().getContentResolver();
        salin.execute(() -> {
            int baru = 0, ada = 0, gagal = 0; boolean penuh = false;
            for (int i = l.size() - 1; i >= 0; i--) { // yang pertama dipilih berakhir paling depan
                Toko.Tambah h = toko.tambahFoto(r, l.get(i)); if (h == Toko.Tambah.BARU) baru++; else if (h == Toko.Tambah.SUDAH_ADA) ada++; else if (h == Toko.Tambah.PENUH) { penuh = true; break; } else gagal++;
                int n = l.size() - i; utama.post(() -> { if (!a.isDestroyed()) { info.setText("Menyiapkan foto " + n + " dari " + l.size() + "…"); } });
            }
            if (baru > 0) atur("foto", Data.daftar(toko.data(), "foto").get(0).optString("id")); // langsung terlihat di TV
            String pesan = (penuh ? "Batasnya " + Album.MAKS_FOTO + " foto. Hapus beberapa foto dulu. " : "") + (gagal > 0 ? gagal + " foto tidak bisa dibaca. " : "") + (ada > 0 ? ada + " foto sudah ada sebelumnya." : "");
            utama.post(() -> { if (a.isDestroyed()) return; tambah.setEnabled(true); tambah.setAlpha(1); if (!pesan.isEmpty()) Toast.makeText(a, pesan.trim(), Toast.LENGTH_LONG).show(); a.berubah(); });
        });
    }

    // --- Daftar foto

    private int jumlahKolom() { return a.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE ? 3 : 2; }
    @Override public int getCount() { return (foto.size() + jumlahKolom() - 1) / jumlahKolom(); }
    @Override public Object getItem(int i) { return i; }
    @Override public long getItemId(int i) { return i; }
    @Override public boolean isEnabled(int i) { return false; }
    @Override public int getViewTypeCount() { return 2; }
    @Override public int getItemViewType(int i) { return jumlahKolom() - 2; }

    private static final class Petak { FrameLayout kotak; ImageView gambar; TextView judul, status; String id; }

    @Override public View getView(int brs, View lama, ViewGroup induk) {
        int n = jumlahKolom(), jarak = dp(a, 16), lebar = (induk.getWidth() - induk.getPaddingLeft() - induk.getPaddingRight() - jarak * (n - 1)) / n; LinearLayout b = (LinearLayout) lama;
        if (b == null) {
            b = new LinearLayout(a); b.setPadding(0, dp(a, 14), 0, 0);
            for (int i = 0; i < n; i++) {
                Petak p = new Petak(); LinearLayout t = tumpuk(a); p.kotak = new FrameLayout(a); p.kotak.setBackground(kotak(a, GARIS, 0, 16)); p.kotak.setClipToOutline(true);
                p.gambar = new ImageView(a); p.gambar.setScaleType(ImageView.ScaleType.CENTER_CROP); p.kotak.addView(p.gambar, new FrameLayout.LayoutParams(LEBAR_PENUH, LEBAR_PENUH)); p.kotak.setForeground(riak(a, null, 0x55171513, 16));
                t.addView(p.kotak, ukuran(LEBAR_PENUH, 1, 0, 0)); LinearLayout ket = baris(a); p.judul = teks(a, "", 16, 600, TINTA); p.judul.setSingleLine(true); p.judul.setEllipsize(TextUtils.TruncateAt.END); ket.addView(p.judul, ukuran(0, SEPERLUNYA, 1, 0));
                p.status = teks(a, "Menunggu TV", 15, 600, 0xFFA33F0B); ket.addView(p.status); t.addView(ket, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 8)));
                t.setTag(p); t.setFocusable(true); LinearLayout.LayoutParams u = ukuran(0, SEPERLUNYA, 1, 0); u.leftMargin = i == 0 ? 0 : jarak; b.addView(t, u);
            }
        }
        for (int i = 0; i < n; i++) {
            View t = b.getChildAt(i); Petak p = (Petak) t.getTag(); int k = brs * n + i; if (k >= foto.size()) { t.setVisibility(View.INVISIBLE); p.id = null; continue; }
            JSONObject f = foto.get(k); String j = f.optString("judul"); t.setVisibility(View.VISIBLE); p.id = f.optString("id"); p.judul.setText(j); p.status.setVisibility(menunggu.contains(p.id) ? View.VISIBLE : View.GONE);
            p.kotak.getLayoutParams().height = Math.max(1, lebar * 9 / 16); t.setContentDescription((j.isEmpty() ? "Foto tanpa keterangan" : "Foto " + j) + (menunggu.contains(p.id) ? ", menunggu TV" : "")); t.setOnClickListener(v -> rincian(f)); pasangGambar(p, lebar);
        }
        return b;
    }

    private void pasangGambar(Petak p, int lebar) {
        String id = p.id; Bitmap b = gambar.get(id); p.gambar.setImageBitmap(b); if (b != null || muat.isShutdown()) return;
        muat.execute(() -> { Bitmap g = baca(id, lebar); if (g != null) utama.post(() -> { gambar.put(id, g); if (id.equals(p.id)) p.gambar.setImageBitmap(g); }); });
    }

    private Bitmap baca(String id, int lebar) {
        File f = toko.berkasFoto(id); if (!f.exists()) return null;
        try { return ImageDecoder.decodeBitmap(ImageDecoder.createSource(f), (d, info, s) -> { int l = info.getSize().getWidth(), t = info.getSize().getHeight(); float k = Math.min(1, Math.max(lebar / (float) l, lebar * 9 / 16f / t)); d.setTargetSize(Math.max(1, Math.round(l * k)), Math.max(1, Math.round(t * k))); }); }
        catch (IOException | RuntimeException e) { return null; }
    }

    // --- Satu foto

    private void rincian(JSONObject f) {
        String id = f.optString("id"), judulLama = f.optString("judul"); LinearLayout l = tumpuk(a); int q = dp(a, 24); l.setPadding(q, q, q, dp(a, 12));
        ImageView g = new ImageView(a); g.setAdjustViewBounds(true); g.setMaxHeight(dp(a, 260)); g.setContentDescription(judulLama.isEmpty() ? "Foto" : judulLama); l.addView(g, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, 0));
        muat.execute(() -> { Bitmap b = baca(id, dp(a, 420)); utama.post(() -> g.setImageBitmap(b)); });
        TextView label = teks(a, "Keterangan, tampil di TV", 16, 600, TINTA); l.addView(label, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 16)));
        EditText e = kolom(a, "Misalnya: Liburan di pantai"); e.setId(View.generateViewId()); label.setLabelFor(e.getId()); e.setText(judulLama); e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(60)}); e.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI); l.addView(e, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 8)));
        Button lihat = tombol(a, "Tampilkan di TV sekarang", true), hapus = tombolTeks(a, "Hapus dari Dasbor", BAHAYA), tutup = tombolTeks(a, "Selesai", TINTA);
        l.addView(lihat, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 16))); LinearLayout bawah = baris(a); bawah.addView(hapus, ukuran(SEPERLUNYA, SEPERLUNYA, 0, 0)); bawah.addView(new View(a), ukuran(0, 1, 1, 0)); bawah.addView(tutup); l.addView(bawah, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 8)));
        ScrollView s = new ScrollView(a); s.addView(l); boolean[] dihapus = {false}, yakin = {false};
        AlertDialog d = new AlertDialog.Builder(a).setView(s).create();
        d.setOnDismissListener(x -> { String j = e.getText().toString().trim(); if (!dihapus[0] && !j.equals(judulLama)) toko.ubah(t -> Data.ubah(t, "foto", id, "judul", j, System.currentTimeMillis())); a.berubah(); });
        lihat.setOnClickListener(v -> { atur("foto", id); atur("tampil", "bingkai"); d.dismiss(); });
        hapus.setOnClickListener(v -> { if (!yakin[0]) { yakin[0] = true; hapus.setText("Ketuk lagi untuk menghapus"); return; } dihapus[0] = true; toko.ubah(t -> Data.ubah(t, "foto", id, "hapus", true, System.currentTimeMillis())); gambar.remove(id); d.dismiss(); });
        tutup.setOnClickListener(v -> d.dismiss()); d.show(); d.getWindow().setBackgroundDrawable(new android.graphics.drawable.InsetDrawable(kotak(a, PUTIH, 0, 24), dp(a, 8))); d.getWindow().setLayout(Math.min(dp(a, 560), a.getResources().getDisplayMetrics().widthPixels - dp(a, 32)), SEPERLUNYA);
    }
}
