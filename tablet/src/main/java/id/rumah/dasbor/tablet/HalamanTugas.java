package id.rumah.dasbor.tablet;

import static id.rumah.dasbor.tablet.Ui.*;

import android.graphics.Paint;
import android.os.*;
import android.text.InputFilter;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import id.rumah.dasbor.inti.Data;
import java.util.*;
import org.json.*;

final class HalamanTugas {
    final View tampilan;
    private final MainActivity a; private final Toko toko; private final EditText baru; private final LinearLayout daftar; private String terakhir;

    HalamanTugas(MainActivity a) {
        this.a = a; toko = Toko.dari(a);
        LinearLayout isi = tumpuk(a); isi.setPadding(dp(a, 36), dp(a, 28), dp(a, 36), dp(a, 28));
        TextView h = teks(a, "Tugas", 30, 700, TINTA); h.setAccessibilityHeading(true); isi.addView(h);
        TextView label = teks(a, "Tugas baru", 16, 600, TINTA); isi.addView(label, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 20)));
        LinearLayout form = baris(a); baru = kolom(a, "Misalnya: beli galon"); baru.setId(View.generateViewId()); label.setLabelFor(baru.getId());
        baru.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI); baru.setFilters(new InputFilter[]{new InputFilter.LengthFilter(120)});
        baru.setOnEditorActionListener((v, aksi, e) -> { if (e == null || e.getAction() == KeyEvent.ACTION_DOWN) tambah(); return true; });
        form.addView(baru, ukuran(0, SEPERLUNYA, 1, 0));
        Button t = tombol(a, "Tambah", true); t.setOnClickListener(v -> tambah());
        LinearLayout.LayoutParams p = ukuran(SEPERLUNYA, SEPERLUNYA, 0, 0); p.leftMargin = dp(a, 12); form.addView(t, p);
        isi.addView(form, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 8)));
        daftar = tumpuk(a); isi.addView(daftar, ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 16)));
        ScrollView gulung = new ScrollView(a); gulung.setFillViewport(true); gulung.addView(tengah(a, isi)); tampilan = gulung;
    }

    private void tambah() {
        String j = baru.getText().toString().trim(); if (j.isEmpty()) return;
        toko.ubah(d -> { try { return Data.tambah(d, "tugas", new JSONObject().put("judul", j).put("selesai", false), System.currentTimeMillis()); } catch (JSONException e) { throw new IllegalStateException(e); } });
        baru.setText(""); a.berubah();
    }

    private void ubah(String id, String kunci, Object nilai) { toko.ubah(d -> Data.ubah(d, "tugas", id, kunci, nilai, System.currentTimeMillis())); a.berubah(); }

    void gambar() {
        List<JSONObject> l = Data.daftar(toko.data(), "tugas"); l.sort(Comparator.comparing(x -> x.optBoolean("selesai")));
        String kini = l.toString(); if (kini.equals(terakhir)) return; terakhir = kini;
        daftar.removeAllViews();
        if (l.isEmpty()) { daftar.addView(teks(a, "Belum ada tugas. Tugas yang Anda tambahkan akan muncul di TV.", 18, 500, REDUP), ukuran(LEBAR_PENUH, SEPERLUNYA, 0, dp(a, 12))); return; }
        for (JSONObject x : l) {
            String id = x.optString("id"), judul = x.optString("judul"); boolean selesai = x.optBoolean("selesai");
            LinearLayout b = baris(a); CheckBox c = gaya(new CheckBox(a), 20, 500, selesai ? REDUP : TINTA);
            c.setText(judul); c.setChecked(selesai); c.setMinHeight(dp(a, 66)); c.setPadding(dp(a, 14), dp(a, 10), 0, dp(a, 10));
            if (selesai) c.setPaintFlags(c.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            c.setOnCheckedChangeListener((v, ya) -> v.post(() -> ubah(id, "selesai", ya)));
            b.addView(c, ukuran(0, SEPERLUNYA, 1, 0));
            Button hapus = tombolTeks(a, "Hapus", BAHAYA); hapus.setContentDescription("Hapus tugas " + judul); hapus.setOnClickListener(v -> ubah(id, "hapus", true));
            b.addView(hapus, ukuran(SEPERLUNYA, SEPERLUNYA, 0, 0)); daftar.addView(b);
            View garis = new View(a); garis.setBackgroundColor(GARIS); daftar.addView(garis, ukuran(LEBAR_PENUH, dp(a, 2), 0, 0));
        }
    }
}
