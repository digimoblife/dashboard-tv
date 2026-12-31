package id.rumah.dasbor.tv;

import android.content.Context;
import android.util.AtomicFile;
import id.rumah.dasbor.inti.*;
import java.io.File;
import java.util.List;
import org.json.JSONObject;

/** Catatan pengingat yang sudah tampil di TV ini, supaya tidak muncul dua kali, dan alarm untuk yang berikutnya. */
final class Ingat {
    private final Context c; private final AtomicFile berkas; private final JSONObject catatan;

    Ingat(Context c) { this.c = c; berkas = new AtomicFile(new File(c.getFilesDir(), "ingat.json")); catatan = Data.baca(Toko.baca(berkas)); }

    /** Mengambil satu pengingat yang waktunya tiba dan langsung mencatatnya sebagai sudah tampil. */
    synchronized Pengingat.Butir ambil(JSONObject data, long kini) {
        Pengingat.Butir b = Pengingat.jatuhTempo(data, catatan, kini); if (b != null) { Pengingat.tampil(data, catatan, b, kini); Toko.tulis(berkas, catatan); } return b;
    }

    synchronized void selesai(Pengingat.Butir b) { Pengingat.selesai(catatan, b); Toko.tulis(berkas, catatan); }
    synchronized void tunda(Pengingat.Butir b) { Pengingat.tunda(catatan, b, System.currentTimeMillis()); Toko.tulis(berkas, catatan); }
    synchronized List<Pengingat.Butir> kotak(JSONObject data, long kini) { return Pengingat.kotak(data, catatan, kini); }

    synchronized void jadwalkan(JSONObject data) { long kini = System.currentTimeMillis(); Alarm.atur(c, Alarm.berikutnya(Pengingat.bangun(data, catatan, kini), Pengingat.jatuhTempo(data, catatan, kini) != null, kini)); }
}
