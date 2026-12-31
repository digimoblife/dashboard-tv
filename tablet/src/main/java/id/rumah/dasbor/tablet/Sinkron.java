package id.rumah.dasbor.tablet;

import android.content.Context;
import android.net.*;
import id.rumah.dasbor.inti.*;
import java.io.IOException;
import java.net.*;
import java.util.*;
import org.json.JSONObject;

/** Mengirim isi tablet ke TV dan menerima balasannya. Jangan dipanggil dari utas utama. */
final class Sinkron {
    enum Hasil { TERSAMBUNG, TIDAK_TERJANGKAU, BELUM_TERHUBUNG, DITOLAK }
    interface Kabar { void foto(int ke, int dari); }
    static volatile Kabar kabar = (ke, dari) -> { };
    private static final Set<String> tidakAda = new HashSet<>();
    private Sinkron() { }

    static synchronized Hasil jalan(Context c, boolean bolehCari) {
        Toko toko = Toko.dari(c); Toko.Tv tv = toko.tv();
        if (tv == null) return Hasil.BELUM_TERHUBUNG;
        Hasil h;
        try { h = kirim(toko, tv, tv.alamat); }
        catch (IOException e) {
            h = Hasil.TIDAK_TERJANGKAU;
            String baru = bolehCari ? cariLagi(c, tv) : null;
            if (baru != null) try { h = kirim(toko, tv, baru); toko.alamatBaru(baru); } catch (IOException tetap) { }
        }
        KirimJob.atur(c, toko.belumTerkirim() && h == Hasil.TIDAK_TERJANGKAU);
        return h;
    }

    private static Hasil kirim(Toko toko, Toko.Tv tv, String alamat) throws IOException {
        Set<String> gagal = new HashSet<>();
        try {
            while (true) {
                long versi; JSONObject data;
                synchronized (toko) { versi = toko.versi(); data = toko.data(); }
                JSONObject balas = KlienTv.sinkron(alamat, PelayanTv.PORT, tv.tablet, data); toko.terima(balas, versi);
                List<String> kirim = toko.tandaiMenunggu(balas.optJSONArray("kurang")); kirim.removeAll(gagal);
                if (kirim.isEmpty()) { ambil(toko, tv, alamat); return Hasil.TERSAMBUNG; }
                int n = 0;
                for (String id : kirim) {
                    if (toko.versi() != versi) break; // ada perubahan baru: dahulukan, lalu lanjutkan foto
                    kabar.foto(++n, kirim.size()); byte[] isi = toko.isiFoto(id);
                    try { if (isi == null) gagal.add(id); else { KlienTv.kirimFoto(alamat, PelayanTv.PORT, tv.tablet, id, isi); toko.fotoTerkirim(id); } }
                    catch (Gagal g) { if (!g.alasan.equals(Gagal.FOTO_DITOLAK)) throw g; gagal.add(id); }
                }
            }
        } catch (Gagal g) { return Hasil.DITOLAK; }
    }

    private static void ambil(Toko toko, Toko.Tv tv, String alamat) throws IOException {
        for (JSONObject f : Data.daftar(toko.data(), "foto")) {
            String id = f.optString("id"); if (toko.berkasFoto(id).exists() || tidakAda.contains(id)) continue;
            try { toko.simpanFoto(f, KlienTv.ambilFoto(alamat, PelayanTv.PORT, tv.tablet, id)); } catch (Gagal g) { if (!g.alasan.equals(Gagal.FOTO_DITOLAK)) throw g; }
            if (!toko.berkasFoto(id).exists()) tidakAda.add(id);
        }
    }

    /** Alamat TV bisa berganti setelah router dinyalakan ulang. */
    private static String cariLagi(Context c, Toko.Tv tv) {
        String a = alamatSendiri(c); if (a == null) return null;
        try { for (KlienTv.Tv t : KlienTv.cari(a, PelayanTv.PORT)) if (t.id.equals(tv.idTv)) return t.alamat; } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        return null;
    }

    static String alamatSendiri(Context c) {
        ConnectivityManager m = c.getSystemService(ConnectivityManager.class);
        for (Network n : m.getAllNetworks()) {
            NetworkCapabilities k = m.getNetworkCapabilities(n); LinkProperties l = m.getLinkProperties(n);
            if (k == null || l == null || k.hasTransport(NetworkCapabilities.TRANSPORT_VPN) || !(k.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || k.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))) continue;
            for (LinkAddress a : l.getLinkAddresses()) if (a.getAddress() instanceof Inet4Address && a.getAddress().isSiteLocalAddress()) return a.getAddress().getHostAddress();
        }
        return null;
    }
}
