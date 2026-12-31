package id.rumah.dasbor.tv;

import android.app.Activity;
import android.os.Bundle;
import android.view.*;

public final class MainActivity extends Activity {
    private LayarDasbor layar;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        layar = new LayarDasbor(this, false); setContentView(new Video(this, layar));
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) { return layar.remote(e) || super.dispatchKeyEvent(e); }

    @Override protected void onStart() { super.onStart(); layar.mulai(); }
    @Override protected void onStop() { layar.berhenti(); super.onStop(); }
}
