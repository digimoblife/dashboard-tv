package id.rumah.dasbor.tv;

import android.content.Context;
import android.graphics.*;
import android.provider.Settings;
import android.util.Log;
import android.view.*;
import id.rumah.dasbor.inti.Pengingat;
import java.util.concurrent.*;

/** Kartu pengingat di atas aplikasi lain, misalnya YouTube. Hanya ada selama kartunya tampil. */
final class Tumpang extends Kanvas {
    private static Tumpang satu;
    private final WindowManager wm; private final ExecutorService kerja = Executors.newSingleThreadExecutor(); private final Runnable selesai; private final float skala; private boolean terpasang;

    private Tumpang(Context c, Runnable selesai) { super(c); this.selesai = selesai; wm = c.getSystemService(WindowManager.class); skala = Math.min(getResources().getDisplayMetrics().widthPixels / 1280f, getResources().getDisplayMetrics().heightPixels / 720f); }

    static boolean boleh(Context c) { return Settings.canDrawOverlays(c); }

    static boolean sedangTampil() { return satu != null; }

    /** Dari utas utama. Selesai dipanggil sekali, setelah semua kartu tertutup atau bila tidak bisa ditampilkan. */
    static void tampilkan(Context c, Pengingat.Butir b, Runnable selesai) { satu = new Tumpang(c, selesai); satu.muncul(b); }

    private void muncul(Pengingat.Butir b) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams((int) Math.ceil(Kartu.RINGKAS.lebar * skala), (int) Math.ceil(tinggiKartu(Kartu.RINGKAS, b) * skala), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.RIGHT; p.x = p.y = Math.round(40 * skala); p.setTitle("Pengingat Dasbor");
        try { if (terpasang) wm.updateViewLayout(this, p); else wm.addView(this, p); terpasang = true; tampilkan(b, kerja); }
        catch (RuntimeException e) { Log.e("Dasbor", "pengingat tidak bisa tampil di atas aplikasi lain", e); tutup(); }
    }

    @Override void popupTertutup() { Pengingat.Butir b = toko.adaLayar() ? null : toko.ingat().ambil(toko.data(), System.currentTimeMillis()); if (b != null) muncul(b); else tutup(); }

    private void tutup() { lupakanPopup(); if (terpasang) wm.removeView(this); terpasang = false; kerja.shutdown(); satu = null; selesai.run(); }

    @Override public boolean dispatchKeyEvent(KeyEvent e) { return tombol(e) || super.dispatchKeyEvent(e); }

    @Override protected void onDraw(Canvas k) { if (popup() == null) return; k.scale(skala, skala); lukisKartu(k, Kartu.RINGKAS, 0, 0); }
}
