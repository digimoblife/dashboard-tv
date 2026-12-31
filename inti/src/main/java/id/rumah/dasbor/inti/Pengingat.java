package id.rumah.dasbor.inti;

import java.time.*;
import java.util.*;
import org.json.*;

/**
 * Aturan pengingat. Satu pengingat berisi judul, menit (sejak tengah malam), ulang, aktif, dan tanggal bila hanya sekali.
 * TV mencatat sendiri yang sudah ditampilkan: id -> {waktu, tampil, tunda, selesai}. Semua waktu jatuh tepat pada menit.
 */
public final class Pengingat {
    public static final String SEKALI = "sekali", HARIAN = "harian", KERJA = "kerja";
    public static final long TAMPIL = 10000, TUNDA = 10 * 60000, TERLEWAT = 15 * 60000;
    private static final long COBA = 2 * 60000, SEHARI = 24 * 3600000L; private static final String KUNCI_COBA = "coba";
    private static final ZoneId Z = Kalender.ZONA;

    public static final class Butir {
        public final String id, judul; /** Saat harus muncul, dan jam aslinya bila ini hasil tunda. */
        public final long waktu, asli; public final boolean lewat, coba;
        Butir(JSONObject p, long waktu, long asli, boolean lewat, boolean coba) { this(p.optString("id"), p.optString("judul"), waktu, asli, lewat, coba); }
        private Butir(String id, String judul, long waktu, long asli, boolean lewat, boolean coba) { this.id = id; this.judul = judul; this.waktu = waktu; this.asli = asli; this.lewat = lewat; this.coba = coba; }
    }

    private Pengingat() { }

    // --- Jadwal

    private static LocalDate hari(long ms) { return Instant.ofEpochMilli(ms).atZone(Z).toLocalDate(); }

    private static long pada(JSONObject p, LocalDate d) {
        String u = p.optString("ulang", SEKALI); int m = p.optInt("menit", -1); if (m < 0 || m >= 1440) return -1;
        if (u.equals(SEKALI) ? !d.toString().equals(p.optString("tanggal")) : u.equals(KERJA) && d.getDayOfWeek().getValue() > 5) return -1;
        return d.atTime(m / 60, m % 60).atZone(Z).toInstant().toEpochMilli();
    }

    /** Saat berikutnya setelah kini; -1 bila tidak ada lagi. */
    public static long berikut(JSONObject p, long kini) {
        if (p.optString("ulang", SEKALI).equals(SEKALI)) { try { long t = pada(p, LocalDate.parse(p.optString("tanggal"))); return t > kini ? t : -1; } catch (DateTimeException e) { return -1; } }
        for (int i = 0; i < 8; i++) { long t = pada(p, hari(kini).plusDays(i)); if (t > kini) return t; }
        return -1;
    }

    private static long terakhir(JSONObject p, long kini) { for (int i = 0; i < 2; i++) { long t = pada(p, hari(kini).minusDays(i)); if (t >= 0 && t <= kini) return t; } return -1; }

    /** Tanggal untuk pengingat sekali: hari ini bila jamnya belum lewat, selain itu besok. */
    public static LocalDate tanggal(int menit, long kini) {
        LocalDate d = hari(kini); return d.atTime(menit / 60, menit % 60).atZone(Z).toInstant().toEpochMilli() > kini ? d : d.plusDays(1);
    }

    public static JSONObject isi(String judul, int menit, String ulang, long kini) {
        try { return new JSONObject().put("judul", judul).put("menit", menit).put("ulang", ulang).put("tanggal", ulang.equals(SEKALI) ? tanggal(menit, kini).toString() : "").put("aktif", true); } catch (JSONException e) { throw new IllegalStateException(e); }
    }

    /** Contoh untuk menguji popup tanpa menyentuh pengingat keluarga. */
    public static Butir contoh(String judul, long kini) { return new Butir("", judul, kini, kini, false, true); }

    /** Saat TV perlu bangun untuk pengingat berikutnya, termasuk yang ditunda; -1 bila tidak ada. */
    public static long bangun(JSONObject data, JSONObject c, long kini) {
        long b = -1;
        for (JSONObject p : aktif(data)) { JSONObject x = catatan(c, p); long t = berikut(p, kini), tunda = x == null ? 0 : x.optLong("tunda"); if (tunda > kini && (t < 0 || tunda < t)) t = tunda; if (t > 0 && (b < 0 || t < b)) b = t; }
        return b;
    }

    // --- Yang ditampilkan TV

    private static List<JSONObject> aktif(JSONObject data) { List<JSONObject> l = Data.daftar(data, "pengingat"); l.removeIf(p -> !p.optBoolean("aktif", true)); return l; }

    /** Catatan hanya berlaku selama pengingatnya belum diubah lagi di tablet. */
    private static JSONObject catatan(JSONObject c, JSONObject p) { JSONObject x = c.optJSONObject(p.optString("id")); return x == null || p.optLong("ubah") > x.optLong("tampil") ? null : x; }

    /** Pengingat yang harus muncul sekarang, atau null. Yang waktunya lewat lebih dari 15 menit saat Dasbor tertutup tidak dimunculkan lagi. */
    public static Butir jatuhTempo(JSONObject data, JSONObject c, long kini) {
        JSONObject atur = data.optJSONObject("atur"), coba = atur == null ? null : atur.optJSONObject(KUNCI_COBA);
        if (coba != null && coba.optLong("ubah") > c.optLong(KUNCI_COBA) && Math.abs(kini - coba.optLong("ubah")) < COBA)
            for (JSONObject p : Data.daftar(data, "pengingat")) if (p.optString("id").equals(coba.optString("nilai"))) return new Butir(p, kini, kini, false, true);
        Butir b = null;
        for (JSONObject p : aktif(data)) {
            JSONObject x = catatan(c, p); long t = terakhir(p, kini), tunda = x == null ? 0 : x.optLong("tunda"); Butir y = null;
            if (t >= p.optLong("ubah") && kini - t < TERLEWAT && (x == null || x.optLong("waktu") < t)) y = new Butir(p, t, t, false, false);
            else if (tunda > 0 && tunda <= kini && kini - tunda < TERLEWAT) y = new Butir(p, tunda, x.optLong("waktu"), false, false);
            if (y != null && (b == null || y.waktu < b.waktu)) b = y;
        }
        return b;
    }

    public static void tampil(JSONObject data, JSONObject c, Butir b, long kini) {
        try {
            if (b.coba) { c.put(KUNCI_COBA, data.getJSONObject("atur").getJSONObject(KUNCI_COBA).optLong("ubah")); return; }
            c.put(b.id, new JSONObject().put("waktu", b.asli).put("tampil", kini));
            Set<String> ada = new HashSet<>(); for (JSONObject p : Data.daftar(data, "pengingat")) ada.add(p.optString("id"));
            for (Iterator<String> i = c.keys(); i.hasNext(); ) { String k = i.next(); if (!k.equals(KUNCI_COBA) && !ada.contains(k)) i.remove(); }
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }

    /** Tombol OK. */
    public static void selesai(JSONObject c, Butir b) { JSONObject x = c.optJSONObject(b.id); if (!b.coba && x != null) try { x.put("selesai", true); } catch (JSONException e) { throw new IllegalStateException(e); } }

    /** Tombol Kembali. */
    public static void tunda(JSONObject c, Butir b, long kini) { JSONObject x = c.optJSONObject(b.id); if (!b.coba && x != null) try { x.put("tunda", (kini + TUNDA) / 60000 * 60000); } catch (JSONException e) { throw new IllegalStateException(e); } }

    /** Isi kotak oranye: yang baru terlewat, lalu yang berikutnya dalam 24 jam. */
    public static List<Butir> kotak(JSONObject data, JSONObject c, long kini) {
        List<Butir> lewat = new ArrayList<>(), nanti = new ArrayList<>();
        for (JSONObject p : aktif(data)) {
            JSONObject x = catatan(c, p); long tunda = x == null ? 0 : x.optLong("tunda"), t = berikut(p, kini);
            if (tunda > kini) nanti.add(new Butir(p, tunda, x.optLong("waktu"), false, false));
            else if (x != null && tunda == 0 && !x.optBoolean("selesai") && kini >= x.optLong("tampil") && kini - x.optLong("tampil") < TERLEWAT) lewat.add(new Butir(p, x.optLong("waktu"), x.optLong("waktu"), true, false));
            if (t > 0 && t - kini < SEHARI) nanti.add(new Butir(p, t, t, false, false));
        }
        lewat.sort((a, b) -> Long.compare(b.waktu, a.waktu)); nanti.sort(Comparator.comparingLong(b -> b.waktu)); lewat.addAll(nanti); return lewat;
    }
}
