package id.rumah.dasbor.inti;

import java.util.*;
import org.json.*;

/**
 * Data bersama TV dan tablet. Setiap butir punya "id" dan "ubah" (waktu ubah terakhir).
 * Saat digabung, versi terbaru yang menang; butir yang dihapus ditandai dulu supaya tidak muncul lagi.
 */
public final class Data {
    private static final String[] DAFTAR = {"tugas", "pengingat", "kalender", "foto"};
    private static final long SIMPAN_HAPUS = 30L * 86400000L;
    private Data() { }

    public static JSONObject baca(String teks) {
        try { return teks == null ? new JSONObject() : new JSONObject(teks); } catch (JSONException e) { return new JSONObject(); }
    }

    public static JSONObject gabung(JSONObject a, JSONObject b, long kini) {
        try {
            JSONObject hasil = new JSONObject();
            for (String jenis : DAFTAR) {
                Map<String, JSONObject> m = new LinkedHashMap<>();
                for (JSONObject sumber : new JSONObject[]{a, b}) {
                    JSONArray l = sumber.optJSONArray(jenis);
                    for (int i = 0; l != null && i < l.length(); i++) {
                        JSONObject x = l.optJSONObject(i);
                        if (x == null || x.optString("id").isEmpty()) continue;
                        if (x.optBoolean("hapus") && kini - x.optLong("ubah") > SIMPAN_HAPUS) continue;
                        m.merge(x.optString("id"), x, Data::terbaru);
                    }
                }
                hasil.put(jenis, new JSONArray(m.values()));
            }
            JSONObject atur = new JSONObject();
            for (JSONObject sumber : new JSONObject[]{a, b}) {
                JSONObject s = sumber.optJSONObject("atur");
                if (s == null) continue;
                for (Iterator<String> k = s.keys(); k.hasNext(); ) {
                    String kunci = k.next(); JSONObject x = s.optJSONObject(kunci), lama = atur.optJSONObject(kunci);
                    if (x != null) atur.put(kunci, lama == null ? x : terbaru(lama, x));
                }
            }
            return hasil.put("atur", atur);
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }

    private static JSONObject terbaru(JSONObject a, JSONObject b) {
        long x = a.optLong("ubah"), y = b.optLong("ubah");
        if (x != y) return x > y ? a : b;
        return sidik(a).compareTo(sidik(b)) >= 0 ? a : b;
    }

    /** Penentu bila waktunya persis sama, agar kedua perangkat memilih versi yang sama. */
    private static String sidik(JSONObject x) {
        return x.optBoolean("hapus") + "|" + x.optBoolean("selesai") + "|" + x.optString("judul") + "|" + x.optString("nilai");
    }

    /** Butir yang masih ada, yang terbaru dibuat lebih dulu. */
    public static List<JSONObject> daftar(JSONObject d, String jenis) {
        List<JSONObject> l = new ArrayList<>(); JSONArray a = d.optJSONArray(jenis);
        for (int i = 0; a != null && i < a.length(); i++) { JSONObject x = a.optJSONObject(i); if (x != null && !x.optBoolean("hapus")) l.add(x); }
        l.sort((p, q) -> p.optLong("buat") != q.optLong("buat") ? Long.compare(q.optLong("buat"), p.optLong("buat")) : p.optString("id").compareTo(q.optString("id")));
        return l;
    }

    public static JSONObject tambah(JSONObject d, String jenis, JSONObject isi, long kini) {
        try {
            isi.put("id", UUID.randomUUID().toString()).put("buat", kini).put("ubah", kini);
            return gabung(d, new JSONObject().put(jenis, new JSONArray().put(isi)), kini);
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }

    public static JSONObject ubah(JSONObject d, String jenis, String id, String kunci, Object nilai, long kini) {
        try { return ubah(d, jenis, id, new JSONObject().put(kunci, nilai), kini); } catch (JSONException e) { throw new IllegalStateException(e); }
    }

    /** Mengganti beberapa isian sekaligus dalam satu perubahan. */
    public static JSONObject ubah(JSONObject d, String jenis, String id, JSONObject isi, long kini) {
        try {
            JSONArray a = d.optJSONArray(jenis);
            for (int i = 0; a != null && i < a.length(); i++) {
                JSONObject x = a.optJSONObject(i);
                if (x == null || !x.optString("id").equals(id)) continue;
                JSONObject y = new JSONObject(x.toString()).put("ubah", Math.max(kini, x.optLong("ubah") + 1));
                for (Iterator<String> k = isi.keys(); k.hasNext(); ) { String n = k.next(); y.put(n, isi.get(n)); }
                return gabung(d, new JSONObject().put(jenis, new JSONArray().put(y)), kini);
            }
            return d;
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }

    public static String atur(JSONObject d, String kunci, String bawaan) {
        JSONObject s = d.optJSONObject("atur"), x = s == null ? null : s.optJSONObject(kunci);
        return x == null ? bawaan : x.optString("nilai", bawaan);
    }

    /** Kapan pilihan itu terakhir dibuat; 0 bila belum pernah. */
    public static long waktuAtur(JSONObject d, String kunci) { JSONObject s = d.optJSONObject("atur"), x = s == null ? null : s.optJSONObject(kunci); return x == null ? 0 : x.optLong("ubah"); }

    public static JSONObject setAtur(JSONObject d, String kunci, String nilai, long kini) {
        try {
            JSONObject s = d.optJSONObject("atur"), x = s == null ? null : s.optJSONObject(kunci);
            JSONObject y = new JSONObject().put("nilai", nilai).put("ubah", Math.max(kini, x == null ? 0 : x.optLong("ubah") + 1));
            return gabung(d, new JSONObject().put("atur", new JSONObject().put(kunci, y)), kini);
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }
}
