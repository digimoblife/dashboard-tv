package id.rumah.dasbor.tv;

import android.service.dreams.DreamService;
import android.view.*;

/** Screensaver: foto keluarga saat TV dibiarkan di layar utama. */
public final class BingkaiDream extends DreamService {
    private LayarDasbor layar;

    // Interaktif hanya agar OK dan Kembali bisa menjawab pengingat; masukan lain tetap menutup screensaver.
    @Override public void onAttachedToWindow() { super.onAttachedToWindow(); setInteractive(true); setFullscreen(true); layar = new LayarDasbor(this, true); setContentView(layar); }
    @Override public void onDreamingStarted() { super.onDreamingStarted(); layar.mulai(); }
    @Override public void onDreamingStopped() { layar.berhenti(); super.onDreamingStopped(); }

    @Override public boolean dispatchKeyEvent(KeyEvent e) { if (layar == null || !layar.tombol(e)) wakeUp(); return true; }
    @Override public boolean dispatchTouchEvent(MotionEvent e) { wakeUp(); return true; }
    @Override public boolean dispatchTrackballEvent(MotionEvent e) { wakeUp(); return true; }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) { wakeUp(); return true; }
}
