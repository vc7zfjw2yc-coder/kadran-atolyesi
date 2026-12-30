package com.alikiyak.kadran;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.bluetooth.BluetoothAdapter;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;

/** Saatte bir: saati ayarlar ve hava durumunu gönderir. Yönetici: Ali Kıyak */
public class SyncJob extends JobService {

    static final int ID = 61;

    static void schedule(Context c, boolean on) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (!on) { js.cancel(ID); return; }
        JobInfo ji = new JobInfo.Builder(ID, new ComponentName(c, SyncJob.class))
                .setPeriodic(60 * 60 * 1000L)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .build();
        js.schedule(ji);
    }

    @Override public boolean onStartJob(JobParameters params) {
        new Thread(() -> {
            try {
                SharedPreferences prefs = getSharedPreferences("kadran", MODE_PRIVATE);
                String addr = prefs.getString("dev", null);
                BluetoothAdapter ad = BluetoothAdapter.getDefaultAdapter();
                if (addr != null && ad != null && ad.isEnabled()) {
                    byte[] w = null;
                    try { w = WeatherFetcher.fetch(this).payload; } catch (Exception ignored) {}
                    new Uploader(this, new Uploader.Listener() {
                        public void log(String s) {}
                        public void progress(int p) {}
                        public void done(boolean ok, String m) {}
                    }).runSync(ad.getRemoteDevice(addr), null, 0, w, null);
                }
            } finally {
                jobFinished(params, false);
            }
        }).start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) { return true; }
}
