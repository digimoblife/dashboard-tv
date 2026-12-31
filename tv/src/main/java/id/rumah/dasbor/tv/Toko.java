package id.rumah.dasbor.tv;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.*;
import android.provider.Settings;
import android.util.AtomicFile;
import android.util.Log;
import id.rumah.dasbor.inti.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.json.*;

/** Penyimpanan di TV: isi dasbor, berkas foto, dan daftar tablet yang boleh mengirim. */
final class Toko implements PelayanTv.Toko {
    interface Layar { void segarkan(); }

    private static Toko satu;
    static synchronized Toko dari(Context c) { return satu == null ? satu = new Toko(c.getApplicationContext()) : satu; }

    private final Context c;
    private final AtomicFile berkasData, berkasTablet;
    private final File folderFoto;
    private final Jadwal jadwal; private final Ingat ingat;
    private final Handler utama = new Handler(Looper.getMainLooper());
    private final Set<Layar> layar = new LinkedHashSet<>();
    private JSONObject data, tablet; private String kode, galat; private PelayanTv pelayan;

    private Toko(Context c) {
        this.c = c; folderFoto = new File(c.getFilesDir(), "foto"); folderFoto.mkdirs();
        berkasData = new AtomicFile(new File(c.getFilesDir(), "data.json")); berkasTablet = new AtomicFile(new File(c.getFilesDir(), "tablet.json"));
        data = Data.baca(baca(berkasData)); tablet = Data.baca(baca(berkasTablet)); bersihkanFoto(); jadwal = new Jadwal(this, c.getFilesDir()); ingat = new Ingat(c); ingat.jadwalkan(data);
    }

    /** Pelayan hidup selama ada layar Dasbor yang tampil, baik aplikasi maupun screensaver. */
    synchronized void buka(Layar l) {
        layar.add(l); jadwal.mulai(data);
        if (pelayan == null) try { pelayan = new PelayanTv(this, PelayanTv.PORT); galat = null; }
        catch (IOException e) { Log.e("Dasbor", "pelayan gagal", e); galat = "Tablet belum bisa terhubung. Tutup lalu buka lagi aplikasi ini."; }
    }

    synchronized void tutup(Layar l) { layar.remove(l); if (!layar.isEmpty()) return; ingat.jadwalkan(data); jadwal.berhenti(); if (pelayan != null) { pelayan.close(); pelayan = null; } }

    Jadwal jadwal() { return jadwal; }
    Ingat ingat() { return ingat; }
    synchronized boolean adaLayar() { return !layar.isEmpty(); }
    synchronized JSONObject data() { return data; }
    synchronized boolean adaTablet() { return tablet.length() > 0; }
    synchronized String kode() { return kode; }
    synchronized String galat() { return galat; }

    @Override public synchronized String idTv() {
        SharedPreferences p = c.getSharedPreferences("tv", Context.MODE_PRIVATE); String id = p.getString("id", null);
        if (id == null) p.edit().putString("id", id = UUID.randomUUID().toString()).apply();
        return id;
    }

    @Override public String namaTv() {
        String n = Settings.Global.getString(c.getContentResolver(), Settings.Global.DEVICE_NAME);
        return n == null || n.trim().isEmpty() ? "TV" : n.trim();
    }

    @Override public synchronized byte[] kunci(String id) {
        JSONObject t = tablet.optJSONObject(id); return t == null ? null : Base64.getDecoder().decode(t.optString("kunci"));
    }

    @Override public synchronized void simpanTablet(String id, byte[] kunci, String nama) {
        try { tablet.put(id, new JSONObject().put("kunci", Base64.getEncoder().encodeToString(kunci)).put("nama", nama)); } catch (JSONException e) { throw new IllegalStateException(e); }
        tulis(berkasTablet, tablet); kabari();
    }

    @Override public synchronized JSONObject gabung(JSONObject masuk) {
        String lama = data.toString(); data = Data.gabung(data, masuk, System.currentTimeMillis());
        if (!lama.equals(data.toString())) { tulis(berkasData, data); bersihkanFoto(); jadwal.berubah(data); ingat.jadwalkan(data); kabari(); }
        return data;
    }

    /** Perubahan yang dibuat di TV sendiri, misalnya dengan remote. Tablet menerimanya saat menyinkronkan. */
    synchronized JSONObject ubah(java.util.function.UnaryOperator<JSONObject> f) { return gabung(f.apply(data)); }

    @Override public synchronized void kode(String k) { kode = k; kabari(); }

    // --- Foto. Nama berkas selalu diambil dari daftar, bukan dari kiriman, jadi tidak bisa menunjuk ke tempat lain.

    File berkasFoto(String id) { return new File(folderFoto, id + ".jpg"); }

    /** Id foto yang berkasnya sudah ada di TV. */
    synchronized Set<String> fotoAda() {
        Set<String> ada = new HashSet<>(); String[] l = folderFoto.list();
        if (l != null) for (String n : l) if (n.endsWith(".jpg")) ada.add(n.substring(0, n.length() - 4));
        return ada;
    }

    private JSONObject cariFoto(String id) { for (JSONObject f : Data.daftar(data, "foto")) if (f.optString("id").equals(id) && id.matches("[0-9a-f-]{36}")) return f; return null; }

    @Override public synchronized List<String> fotoKurang() {
        Set<String> ada = fotoAda(); List<String> l = new ArrayList<>();
        for (JSONObject f : Data.daftar(data, "foto")) if (!ada.contains(f.optString("id")) && l.size() < Album.MAKS_FOTO) l.add(f.optString("id"));
        return l;
    }

    @Override public synchronized boolean simpanFoto(String id, byte[] isi, String sidik) {
        JSONObject f = cariFoto(id); if (f == null || !sidik.equals(f.optString("sidik"))) return false;
        File sementara = new File(folderFoto, id + ".baru");
        try { Files.write(sementara.toPath(), isi); Files.move(sementara.toPath(), berkasFoto(id).toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
        catch (IOException e) { Log.e("Dasbor", "foto gagal disimpan", e); sementara.delete(); return false; }
        kabari(); return true;
    }

    @Override public byte[] foto(String id) {
        synchronized (this) { if (cariFoto(id) == null) return null; }
        try { return Files.readAllBytes(berkasFoto(id).toPath()); } catch (IOException e) { return null; }
    }

    private void bersihkanFoto() {
        Set<String> pakai = new HashSet<>(); for (JSONObject f : Data.daftar(data, "foto")) pakai.add(f.optString("id") + ".jpg");
        File[] l = folderFoto.listFiles(); if (l != null) for (File f : l) if (!pakai.contains(f.getName())) f.delete();
    }

    void kabari() { utama.post(() -> { List<Layar> l; synchronized (this) { l = new ArrayList<>(layar); } for (Layar x : l) x.segarkan(); }); }

    static String baca(AtomicFile f) {
        try { return new String(f.readFully(), StandardCharsets.UTF_8); } catch (IOException e) { return null; }
    }

    static void tulis(AtomicFile f, JSONObject o) {
        FileOutputStream s = null;
        try { s = f.startWrite(); s.write(o.toString().getBytes(StandardCharsets.UTF_8)); f.finishWrite(s); }
        catch (IOException e) { Log.e("Dasbor", "gagal menyimpan", e); if (s != null) f.failWrite(s); }
    }
}
