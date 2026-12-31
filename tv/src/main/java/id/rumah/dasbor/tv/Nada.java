package id.rumah.dasbor.tv;

import android.media.*;
import android.os.*;
import android.util.Log;

/** Satu nada pendek dua ketuk untuk pengingat; bukan alarm dan tidak berulang. */
final class Nada {
    private static final int LAJU = 44100; private static final double[][] KETUK = {{659.26, 0}, {880, .16}}; private static final double PANJANG = .5;
    private static short[] isi;
    private Nada() { }

    private static synchronized short[] isi() {
        if (isi != null) return isi;
        double[] g = new double[(int) (LAJU * (KETUK[1][1] + PANJANG))];
        for (double[] k : KETUK) for (int i = (int) (k[1] * LAJU), n = 0; n < PANJANG * LAJU && i + n < g.length; n++) { double t = n / (double) LAJU, kuat = Math.min(1, t / .015) * Math.exp(-t * 9) * Math.min(1, (PANJANG - t) / .03); g[i + n] += Math.sin(2 * Math.PI * k[0] * t) * kuat; }
        short[] h = new short[g.length]; for (int i = 0; i < h.length; i++) h[i] = (short) Math.round(Math.max(-1, Math.min(1, g[i] * .45)) * 32767); return isi = h;
    }

    static void bunyi() {
        try {
            short[] s = isi(); AudioTrack t = new AudioTrack.Builder().setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(s.length * 2)
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(LAJU).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()).build();
            t.write(s, 0, s.length); t.play(); new Handler(Looper.getMainLooper()).postDelayed(t::release, 2000);
        } catch (RuntimeException e) { Log.w("Dasbor", "nada tidak bisa dibunyikan", e); }
    }
}
