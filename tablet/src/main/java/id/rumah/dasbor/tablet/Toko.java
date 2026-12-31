package id.rumah.dasbor.tablet;

import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.util.AtomicFile;
import android.util.Log;
import id.rumah.dasbor.inti.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.function.UnaryOperator;
import org.json.*;

/** Penyimpanan di tablet: isi dasbor, berkas foto, TV yang terhubung, dan penanda "belum terkirim". */
final class Toko {
    static final class Tv {
        final String alamat, idTv, nama; final KlienTv.Tablet tablet;
        Tv(String alamat, String idTv, String nama, KlienTv.Tablet tablet) { this.alamat = alamat; this.idTv = idTv; this.nama = nama; this.tablet = tablet; }
    }

    private static Toko satu;
    static synchronized Toko dari(Context c) { return satu == null ? satu = new Toko(c.getApplicationContext()) : satu; }

    enum Tambah { BARU, SUDAH_ADA, PENUH, GAGAL }

    private final File folderFoto; private final AtomicFile berkas; private final SharedPreferences p; private JSONObject data; private long versi;

    private Toko(Context c) {
        folderFoto = new File(c.getFilesDir(), "foto"); folderFoto.mkdirs();
        berkas = new AtomicFile(new File(c.getFilesDir(), "data.json")); p = c.getSharedPreferences("sambungan", Context.MODE_PRIVATE);
        String t = null; try { t = new String(berkas.readFully(), StandardCharsets.UTF_8); } catch (IOException baru) { }
        data = Data.baca(t);
    }

    synchronized JSONObject data() { return data; }
    synchronized long versi() { return versi; }
    boolean belumTerkirim() { return p.getBoolean("tunda", false) || !fotoMenunggu().isEmpty(); }

    synchronized void ubah(UnaryOperator<JSONObject> f) {
        data = f.apply(data); versi++; p.edit().putBoolean("tunda", true).apply(); tulis(); bersihkanFoto();
    }

    /** Menerima jawaban TV. Perubahan yang dibuat selagi mengirim tetap ditandai belum terkirim. */
    synchronized void terima(JSONObject dariTv, long versiDikirim) {
        JSONObject baru = Data.gabung(data, dariTv, System.currentTimeMillis());
        boolean beda = !baru.toString().equals(data.toString()); data = baru;
        if (versi == versiDikirim) p.edit().putBoolean("tunda", false).apply();
        if (beda) { tulis(); bersihkanFoto(); }
    }

    // --- Foto

    File berkasFoto(String id) { return new File(folderFoto, id + ".jpg"); }

    byte[] isiFoto(String id) { try { return Files.readAllBytes(berkasFoto(id).toPath()); } catch (IOException e) { return null; } }

    /** Foto yang berkasnya belum sampai di TV. */
    Set<String> fotoMenunggu() { return new HashSet<>(p.getStringSet("menunggu", Collections.emptySet())); }

    /** Mencatat daftar dari TV, dan mengembalikan yang bisa dikirim dari tablet ini. */
    synchronized List<String> tandaiMenunggu(JSONArray kurang) {
        List<String> l = new ArrayList<>(); for (int i = 0; kurang != null && i < kurang.length(); i++) if (berkasFoto(kurang.optString(i)).exists()) l.add(kurang.optString(i));
        p.edit().putStringSet("menunggu", new HashSet<>(l)).apply(); return l;
    }

    synchronized void fotoTerkirim(String id) { Set<String> s = fotoMenunggu(); s.remove(id); p.edit().putStringSet("menunggu", s).apply(); }

    /** Menyalin foto dalam ukuran layar TV. Foto asli di galeri tidak disentuh. */
    Tambah tambahFoto(ContentResolver r, Uri u) {
        File sementara = null;
        try {
            Bitmap b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(r, u), (d, info, s) -> {
                int l = info.getSize().getWidth(), t = info.getSize().getHeight(); float k = Math.min(1, Math.min(Album.LEBAR / (float) l, Album.TINGGI / (float) t));
                d.setTargetSize(Math.max(1, Math.round(l * k)), Math.max(1, Math.round(t * k))); d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); d.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB));
            });
            ByteArrayOutputStream o = new ByteArrayOutputStream(); int mutu = 88;
            do { o.reset(); b.compress(Bitmap.CompressFormat.JPEG, mutu, o); mutu -= 15; } while (o.size() > Album.MAKS_UKURAN && mutu > 30);
            byte[] isi = o.toByteArray(); String sidik = KlienTv.sidik(isi);
            sementara = File.createTempFile("foto", ".baru", folderFoto); Files.write(sementara.toPath(), isi);
            synchronized (this) {
                List<JSONObject> l = Data.daftar(data, "foto"); if (l.size() >= Album.MAKS_FOTO) return Tambah.PENUH;
                for (JSONObject f : l) if (f.optString("sidik").equals(sidik)) return Tambah.SUDAH_ADA;
                JSONObject f = new JSONObject().put("judul", "").put("lebar", b.getWidth()).put("tinggi", b.getHeight()).put("sidik", sidik);
                JSONObject baru = Data.tambah(data, "foto", f, System.currentTimeMillis()); String id = f.getString("id"); // id diisi oleh tambah()
                Files.move(sementara.toPath(), berkasFoto(id).toPath(), StandardCopyOption.REPLACE_EXISTING);
                Set<String> s = fotoMenunggu(); s.add(id); p.edit().putStringSet("menunggu", s).apply(); ubah(x -> baru);
            }
            return Tambah.BARU;
        } catch (IOException | JSONException | RuntimeException | OutOfMemoryError e) { Log.w("Dasbor", "foto tidak terbaca", e); return Tambah.GAGAL; }
        finally { if (sementara != null) sementara.delete(); }
    }

    /** Dipakai setelah aplikasi dipasang ulang: foto diambil kembali dari TV. */
    synchronized void simpanFoto(JSONObject f, byte[] isi) throws IOException {
        if (!KlienTv.sidik(isi).equals(f.optString("sidik")) || !f.optString("id").matches("[0-9a-f-]{36}")) return;
        java.nio.file.Path s = new File(folderFoto, f.optString("id") + ".baru").toPath(); Files.write(s, isi); Files.move(s, berkasFoto(f.optString("id")).toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    private void bersihkanFoto() {
        Set<String> pakai = new HashSet<>(); for (JSONObject f : Data.daftar(data, "foto")) pakai.add(f.optString("id") + ".jpg");
        File[] l = folderFoto.listFiles((d, n) -> n.endsWith(".jpg")); if (l != null) for (File f : l) if (!pakai.contains(f.getName())) f.delete();
        Set<String> s = fotoMenunggu(); if (s.removeIf(id -> !pakai.contains(id + ".jpg"))) p.edit().putStringSet("menunggu", s).apply();
    }

    Tv tv() {
        String kunci = p.getString("kunci", null);
        return kunci == null ? null : new Tv(p.getString("alamat", ""), p.getString("idTv", ""), p.getString("nama", "TV"), new KlienTv.Tablet(p.getString("id", ""), Base64.getDecoder().decode(kunci)));
    }

    void simpanTv(Tv t) {
        p.edit().putString("alamat", t.alamat).putString("idTv", t.idTv).putString("nama", t.nama).putString("id", t.tablet.id)
                .putString("kunci", Base64.getEncoder().encodeToString(t.tablet.kunci)).putBoolean("tunda", true).apply();
    }

    void alamatBaru(String a) { p.edit().putString("alamat", a).apply(); }

    private void tulis() {
        FileOutputStream s = null;
        try { s = berkas.startWrite(); s.write(data.toString().getBytes(StandardCharsets.UTF_8)); berkas.finishWrite(s); }
        catch (IOException e) { Log.e("Dasbor", "gagal menyimpan", e); if (s != null) berkas.failWrite(s); }
    }
}
