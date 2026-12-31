package id.rumah.dasbor.inti;

import java.util.*;
import org.json.JSONObject;

/** Aturan foto yang dipakai bersama: urutan putar, foto yang sedang tampil, dan susunan kolase. */
public final class Album {
    /** Foto dikecilkan di tablet agar muat di kotak ini; layar TV hanya 1280 x 720. */
    public static final int LEBAR = 1280, TINGGI = 960, MAKS_FOTO = 300, MAKS_UKURAN = 1_500_000;
    private static final long GANTI = 60000;
    private Album() { }

    /** Mulai dari foto yang dipilih di tablet, lalu berganti tiap menit. Hasilnya diputar: yang sedang tampil di depan. */
    public static List<JSONObject> putar(JSONObject data, Collection<String> ada, long kini) {
        List<JSONObject> l = Data.daftar(data, "foto"); l.removeIf(x -> !ada.contains(x.optString("id")));
        if (l.isEmpty()) return l;
        String pilih = Data.atur(data, "foto", ""); int mulai = -1; long sejak = 0;
        for (int i = 0; i < l.size(); i++) if (l.get(i).optString("id").equals(pilih)) { mulai = i; sejak = data.optJSONObject("atur").optJSONObject("foto").optLong("ubah"); }
        long langkah = Math.max(0, kini - sejak) / GANTI;
        Collections.rotate(l, -(int) ((Math.max(0, mulai) + langkah) % l.size())); return l;
    }

    /** Foto dibuat memenuhi kotaknya bila yang hilang paling banyak 35 persen; selain itu ditampilkan utuh dengan tepi buram. */
    public static boolean penuh(int lebar, int tinggi, int lebarKotak, int tinggiKotak) {
        float a = lebar / (float) tinggi, b = lebarKotak / (float) tinggiKotak; return Math.min(a, b) / Math.max(a, b) >= .65f;
    }

    /** Bagian foto yang dipakai: {kiri, atas, kanan, bawah}. Potongan atas lebih sedikit daripada bawah, supaya kepala tidak hilang. */
    public static int[] potong(int lebar, int tinggi, int lebarKotak, int tinggiKotak) {
        float s = Math.max(lebarKotak / (float) lebar, tinggiKotak / (float) tinggi); int l = Math.min(lebar, Math.round(lebarKotak / s)), t = Math.min(tinggi, Math.round(tinggiKotak / s)), x = (lebar - l) / 2, y = Math.round((tinggi - t) * .3f);
        return new int[]{x, y, x + l, y + t};
    }

    public static boolean tegak(JSONObject f) { return f.optInt("tinggi") > f.optInt("lebar"); }

    /** Kiri atas, kanan (utama foto tegak), kiri bawah. Bila foto kurang dari tiga, yang ada diulang. */
    public static List<JSONObject> kolase(List<JSONObject> putar) {
        if (putar.isEmpty()) return putar;
        List<JSONObject> sisa = new ArrayList<>(putar);
        JSONObject kanan = null; for (JSONObject f : sisa) if (tegak(f)) { kanan = f; break; }
        if (kanan == null) kanan = sisa.get(sisa.size() > 1 ? 1 : 0);
        sisa.remove(kanan); sisa.sort(Comparator.comparing(Album::tegak)); // foto lebar didahulukan, urutan putar tetap
        JSONObject atas = sisa.isEmpty() ? kanan : sisa.get(0), bawah = sisa.size() > 1 ? sisa.get(1) : atas;
        return Arrays.asList(atas, kanan, bawah);
    }
}
