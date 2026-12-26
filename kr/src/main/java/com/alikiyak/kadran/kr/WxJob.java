package com.alikiyak.kadran.kr;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;

/** Yarım saatte bir havayı Kr'ye gönderir. Elle bir kez başarılı olmadan başlamaz. Design: Ali Kıyak */
public class WxJob extends JobService {
    private static final int ID = 71;

    /** Ayara göre açar ya da kapatır */
    static void apply(Context c) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        SharedPreferences p = Wx.prefs(c);
        if (!p.getBoolean("auto", true) || !p.contains("sentAt")) { js.cancel(ID); return; }
        if (js.getPendingJob(ID) != null) return;
        js.schedule(new JobInfo.Builder(ID, new ComponentName(c, WxJob.class)).setPeriodic(30 * 60_000L)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build());
    }

    @Override public boolean onStartJob(JobParameters params) {
        new Thread(() -> {
            try { work(); } catch (Exception ignored) {} finally { jobFinished(params, false); }
        }).start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters params) { return true; }

    private void work() throws Exception {
        SharedPreferences p = Wx.prefs(this);
        String dev = p.getString("dev", null);
        BluetoothAdapter ad = ((BluetoothManager) getSystemService(BLUETOOTH_SERVICE)).getAdapter();
        if (dev == null || ad == null || !ad.isEnabled()) return;
        Wx.State s = Wx.fetch(this);
        // aynı hava bir saatten yeni gönderildiyse saat boşuna uyandırılmaz
        if (s.key().equals(p.getString("sentKey", "")) && System.currentTimeMillis() - p.getLong("sentAt", 0) < 3600_000L) return;
        if (!Link.busy.compareAndSet(false, true)) return;
        try {
            new Link(this, new Link.Listener() {
                public void log(String t) {}
                public void status(String t) {}
                public void progress(int v) {}
            }).run(ad.getRemoteDevice(dev), null, s);
        } finally { Link.busy.set(false); }
    }
}
