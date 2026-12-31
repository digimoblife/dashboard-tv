package id.rumah.dasbor.tv;

import android.content.Context;
import android.graphics.RectF;
import android.view.*;
import id.rumah.dasbor.inti.*;
import java.util.*;
import org.json.JSONObject;

/** Wadah layar TV: video kamera di belakang, dan LayarDasbor di depannya dengan bidang video dibiarkan tembus. */
final class Video extends ViewGroup {
    private static final RectF PENUH = new RectF(0, 0, 1280, 720); private static final RectF[] DUA = {new RectF(56, 56, 614, 370), new RectF(666, 56, 1224, 370)};
    private final LayarDasbor layar; private final Bidang[] bidang; private int jumlah;

    Video(Context c, LayarDasbor layar) { super(c); this.layar = layar; bidang = new Bidang[]{new Bidang(c), new Bidang(c)}; for (Bidang b : bidang) addView(b.v); addView(layar); layar.pasang(this); }

    /** Letak video pada kanvas 1280 x 720. */
    static RectF letak(int ke, int jumlah) { return jumlah < 2 ? PENUH : DUA[ke]; }

    /** Tanpa kamera, semua sambungan ditutup. Aman dipanggil berulang dengan isi yang sama. */
    void atur(List<Cctv.Kamera> kamera, JSONObject data) {
        boolean ada = Cctv.adaSandi(data); int n = ada ? kamera.size() : 0; if (n != jumlah) { jumlah = n; requestLayout(); }
        for (int i = 0; i < bidang.length; i++) bidang[i].atur(i >= n ? null : Arrays.asList(kamera.get(i).host(data), "" + kamera.get(i).port(data), Data.atur(data, Cctv.NAMA, ""), Data.atur(data, Cctv.SANDI, "")));
    }

    Kamera.Keadaan keadaan(int ke) { Kamera k = bidang[ke].kamera; return k == null ? Kamera.Keadaan.MENYAMBUNG : k.keadaan(); }

    @Override protected void onMeasure(int w, int h) {
        int l = MeasureSpec.getSize(w), t = MeasureSpec.getSize(h); setMeasuredDimension(l, t); layar.measure(MeasureSpec.makeMeasureSpec(l, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(t, MeasureSpec.EXACTLY)); float s = Math.min(l / 1280f, t / 720f);
        for (int i = 0; i < bidang.length; i++) { RectF r = letak(i, jumlah); bidang[i].v.measure(MeasureSpec.makeMeasureSpec(Math.round(r.width() * s), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(Math.round(r.height() * s), MeasureSpec.EXACTLY)); }
    }

    @Override protected void onLayout(boolean berubah, int kiri, int atas, int kanan, int bawah) {
        int l = kanan - kiri, t = bawah - atas; layar.layout(0, 0, l, t); float s = Math.min(l / 1280f, t / 720f);
        for (int i = 0; i < bidang.length; i++) { RectF r = letak(i, jumlah); SurfaceView v = bidang[i].v; int x = Math.round((l - 1280 * s) / 2 + r.left * s), y = Math.round((t - 720 * s) / 2 + r.top * s); v.layout(x, y, x + v.getMeasuredWidth(), y + v.getMeasuredHeight()); }
    }

    /** Satu bidang video. Kameranya hidup hanya selama bidangnya tampil di layar. */
    private final class Bidang implements SurfaceHolder.Callback {
        final SurfaceView v; private boolean siap; private List<String> mau; Kamera kamera;
        Bidang(Context c) { v = new SurfaceView(c); v.setVisibility(GONE); v.setFocusable(false); v.getHolder().addCallback(this); }

        void atur(List<String> baru) { if (Objects.equals(baru, mau)) return; tutup(); mau = baru; v.setVisibility(baru == null ? GONE : VISIBLE); mulai(); }

        private void mulai() {
            if (!siap || mau == null || kamera != null) return;
            kamera = new Kamera(mau.get(0), Integer.parseInt(mau.get(1)), mau.get(2), mau.get(3), v.getHolder().getSurface(), layar::postInvalidate); kamera.mulai(); layar.invalidate();
        }

        private void tutup() { if (kamera != null) kamera.tutup(); kamera = null; }

        @Override public void surfaceCreated(SurfaceHolder h) { siap = true; mulai(); }
        @Override public void surfaceChanged(SurfaceHolder h, int f, int l, int t) { }
        @Override public void surfaceDestroyed(SurfaceHolder h) { siap = false; tutup(); }
    }
}
