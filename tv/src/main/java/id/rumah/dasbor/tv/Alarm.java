package id.rumah.dasbor.tv;

import android.app.*;
import android.content.*;
import android.os.*;
import android.util.Log;
import id.rumah.dasbor.inti.Pengingat;

/**
 * Membangunkan aplikasi saat pengingat jatuh tempo selagi Dasbor tidak tampil, jadi tidak perlu layanan yang terus menyala.
 * Alarmnya tidak menyalakan TV: saat layar mati, pengingat menunggu sampai 15 menit lalu dilewatkan.
 * Pengirimnya hanya sistem, aplikasi ini sendiri, dan adb (lihat izin di manifest).
 */
public final class Alarm extends BroadcastReceiver {
    private static final String TIBA = "id.rumah.dasbor.tv.TIBA", COBA = "id.rumah.dasbor.tv.COBA"; private static final long ULANG = 60000, BATAS = 50000;

    static void atur(Context c, long waktu) {
        AlarmManager m = c.getSystemService(AlarmManager.class); PendingIntent p = PendingIntent.getBroadcast(c, 0, new Intent(TIBA, null, c, Alarm.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (waktu < 0) m.cancel(p); else if (Build.VERSION.SDK_INT >= 31 && !m.canScheduleExactAlarms()) m.setWindow(AlarmManager.RTC, waktu, ULANG, p); else m.setExact(AlarmManager.RTC, waktu, p);
    }

    @Override public void onReceive(Context c0, Intent i) {
        Context c = c0.getApplicationContext(); Toko t = Toko.dari(c); long kini = System.currentTimeMillis(); boolean bisa = !t.adaLayar() && !Tumpang.sedangTampil() && Tumpang.boleh(c) && c.getSystemService(PowerManager.class).isInteractive();
        Pengingat.Butir b = !bisa ? null : COBA.equals(i.getAction()) ? Pengingat.contoh("Pengingat di atas aplikasi lain", kini) : t.ingat().ambil(t.data(), kini);
        if (COBA.equals(i.getAction())) Log.i("Dasbor", b != null ? "contoh pengingat ditampilkan" : "contoh tidak tampil: layar Dasbor " + t.adaLayar() + ", izin " + Tumpang.boleh(c));
        t.ingat().jadwalkan(t.data());
        if (b == null) return;
        PendingResult tunggu = goAsync(); Handler h = new Handler(Looper.getMainLooper()); boolean[] sudah = {false}; Runnable lepas = () -> { if (!sudah[0]) { sudah[0] = true; tunggu.finish(); } };
        h.postDelayed(lepas, BATAS); Tumpang.tampilkan(c, b, () -> { t.ingat().jadwalkan(t.data()); h.removeCallbacks(lepas); lepas.run(); });
    }

    /** Bila ada yang sudah jatuh tempo tetapi belum bisa tampil (layar mati), periksa lagi semenit kemudian. */
    static long berikutnya(long bangun, boolean tertunda, long kini) { return tertunda && (bangun < 0 || bangun > kini + ULANG) ? kini + ULANG : bangun; }
}
