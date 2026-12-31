package id.rumah.dasbor.tablet;

import android.app.job.*;
import android.content.*;

/** Bila TV mati saat isi diubah, dicoba lagi tiap 15 menit sampai terkirim, walau aplikasi sudah ditutup. */
public final class KirimJob extends JobService {
    private static final int ID = 1;

    static void atur(Context c, boolean perlu) {
        JobScheduler s = c.getSystemService(JobScheduler.class);
        if (!perlu) s.cancel(ID);
        else if (s.getPendingJob(ID) == null) s.schedule(new JobInfo.Builder(ID, new ComponentName(c, KirimJob.class))
                .setPeriodic(15 * 60000).setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED).setPersisted(true).build());
    }

    @Override public boolean onStartJob(JobParameters p) {
        new Thread(() -> {
            Sinkron.jalan(getApplicationContext(), true);
            // Pekerjaan yang sudah tuntas dibatalkan di dalam Sinkron; di sini cukup melapor selesai.
            jobFinished(p, false);
        }, "kirim-tertunda").start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters p) { return false; }
}
