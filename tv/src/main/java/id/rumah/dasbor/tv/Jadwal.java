package id.rumah.dasbor.tv;

import android.util.AtomicFile;
import id.rumah.dasbor.inti.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/**
 * Mengambil Google Calendar tiap 15 menit selama Dasbor tampil, dan menyimpan hasil terakhir agar tetap ada tanpa internet.
 * Urutan kunci: Toko boleh memanggil Jadwal, tetapi Jadwal tidak memanggil Toko selagi memegang kuncinya sendiri.
 */
final class Jadwal {
    private static final long BERKALA = 15 * 60000, ULANG = 2 * 60000, BASI = 2 * 3600000;
    private final Toko toko; private final AtomicFile berkas;
    private ScheduledExecutorService kerja; private ScheduledFuture<?> berikut;
    /** id kalender -> {alamat, waktu, acara: [[mulai, selesai, seharian, judul], ...]} */
    private JSONObject simpanan; private volatile List<Kalender.Acara> acara = Collections.emptyList();

    Jadwal(Toko toko, File folder) { this.toko = toko; berkas = new AtomicFile(new File(folder, "acara.json")); simpanan = Data.baca(Toko.baca(berkas)); }

    List<Kalender.Acara> acara() { return acara; }

    synchronized void mulai(JSONObject data) { if (kerja != null) return; kerja = Executors.newSingleThreadScheduledExecutor(); susun(data); jadwalkan(0); }
    synchronized void berhenti() { if (kerja != null) { kerja.shutdownNow(); kerja = null; } }

    /** Dipanggil saat isi dari tablet berubah. Hanya kalender baru yang perlu diambil dari internet. */
    synchronized void berubah(JSONObject data) {
        Set<String> pakai = new HashSet<>(); boolean baru = false;
        for (JSONObject k : aktif(data)) { JSONObject s = simpanan.optJSONObject(k.optString("id")); baru |= s == null || !s.optString("alamat").equals(k.optString("alamat")); }
        for (JSONObject k : Data.daftar(data, "kalender")) pakai.add(k.optString("id"));
        boolean buang = false; for (String id : new ArrayList<>(kunci(simpanan))) if (!pakai.contains(id)) { simpanan.remove(id); buang = true; }
        if (buang) Toko.tulis(berkas, simpanan);
        susun(data); if (baru) jadwalkan(0);
    }

    private void jadwalkan(long jeda) { if (kerja == null) return; if (berikut != null) berikut.cancel(false); berikut = kerja.schedule(this::ambil, jeda, TimeUnit.MILLISECONDS); }

    private void ambil() {
        JSONObject data = toko.data(); boolean gagal = false;
        for (JSONObject k : aktif(data)) {
            String id = k.optString("id"), alamat = k.optString("alamat");
            try {
                Ics.Isi isi = Kalender.ambil(alamat, System.currentTimeMillis()); JSONArray l = new JSONArray();
                for (Ics.Event e : isi.acara) l.put(new JSONArray().put(e.start).put(e.end).put(e.allDay).put(e.title));
                JSONObject s = new JSONObject().put("alamat", alamat).put("waktu", System.currentTimeMillis()).put("acara", l);
                synchronized (this) { simpanan.put(id, s); Toko.tulis(berkas, simpanan); }
            } catch (IOException | JSONException e) { gagal = true; }
        }
        JSONObject kini = toko.data(); synchronized (this) { susun(kini); jadwalkan(gagal ? ULANG : BERKALA); }
        toko.kabari();
    }

    private void susun(JSONObject data) {
        List<Kalender.Acara> l = new ArrayList<>();
        for (JSONObject k : aktif(data)) {
            JSONObject s = simpanan.optJSONObject(k.optString("id")); JSONArray a = s == null ? null : s.optJSONArray("acara");
            for (int i = 0; a != null && i < a.length(); i++) { JSONArray e = a.optJSONArray(i); if (e != null) l.add(new Kalender.Acara(e.optLong(0), e.optLong(1), e.optBoolean(2), e.optString(3), k.optInt("warna", Kalender.WARNA[0]))); }
        }
        acara = l;
    }

    /** Keterangan bila yang tampil mungkin sudah ketinggalan; null bila semuanya baru. */
    synchronized String peringatan(JSONObject data, long kini) {
        long lama = Long.MAX_VALUE; for (JSONObject k : aktif(data)) { JSONObject s = simpanan.optJSONObject(k.optString("id")); lama = Math.min(lama, s == null ? 0 : s.optLong("waktu")); }
        if (lama == 0) return "Mengambil Google Calendar…";
        return lama == Long.MAX_VALUE || kini - lama < BASI ? null : "Kalender terakhir dicek " + LayarDasbor.waktu(lama);
    }

    static List<JSONObject> aktif(JSONObject data) { List<JSONObject> l = Data.daftar(data, "kalender"); l.removeIf(k -> !k.optBoolean("aktif", true)); return l; }

    private static List<String> kunci(JSONObject o) { List<String> l = new ArrayList<>(); for (Iterator<String> i = o.keys(); i.hasNext(); ) l.add(i.next()); return l; }
}
