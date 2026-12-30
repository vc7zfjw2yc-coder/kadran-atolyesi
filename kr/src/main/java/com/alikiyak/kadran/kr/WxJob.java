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

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Yarım saatte bir havaya bakar, gerekirse Kr'ye gönderir. Yer ya da gökyüzü değiştiyse kadranı da yeniler.
 * İkisi de elle bir kez başarılı olmadan başlamaz. Yönetici: Ali Kıyak
 */
public class WxJob extends JobService {
    private static final int ID = 71;

    /** Ayara göre açar ya da kapatır */
    static void apply(Context c) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        SharedPreferences p = Wx.prefs(c);
        if (!(p.getBoolean("auto", true) && p.contains("sentAt")) && !(p.getBoolean("autoDial", true) && p.contains("dialAt"))) { js.cancel(ID); return; }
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
        long now = System.currentTimeMillis();
        int face = p.getInt("dialFace", Faces.ORANGE);
        Own own = face == Faces.OWN ? Own.load(this, true) : null;
        boolean dial = p.getBoolean("autoDial", true) && due(p, Faces.place(face, own, s), Faces.look(face, own, s, Calendar.getInstance()), now);
        // aynı hava bir saatten yeni gönderildiyse saat boşuna uyandırılmaz
        boolean wx = p.getBoolean("auto", true) && p.contains("sentAt") && !(s.key().equals(p.getString("sentKey", "")) && now - p.getLong("sentAt", 0) < 3600_000L);
        if (!dial && !wx || !Link.busy.compareAndSet(false, true)) return;
        String what = dial ? "kadran (" + s.place + ")" : "hava (" + s.text() + ")";
        try {
            Calendar c = Calendar.getInstance();
            byte[] file = dial ? Faces.make(this, face, own, s, c).file : null;
            new Link(this, new Link.Listener() {
                public void log(String t) {}
                public void status(String t) {}
                public void progress(int v) {}
            }).run(ad.getRemoteDevice(dev), file, s);
            if (dial) sent(p, face, own, s, c);
            note(p, what + " gönderildi");
        } catch (Exception e) { note(p, what + " gönderilemedi: " + e.getMessage()); } finally { Link.busy.set(false); }
    }

    /** Saatteki kadranın neyle çizildiğini saklar */
    static void sent(SharedPreferences p, int face, Own own, Wx.State s, Calendar c) {
        p.edit().putInt("dialFace", face).putString("dialPlace", Faces.place(face, own, s)).putString("dialLook", Faces.look(face, own, s, c))
                .putLong("dialAt", System.currentTimeMillis()).remove("newPlace").remove("newAt").apply();
    }

    /** Kadran yenilensin mi: gökyüzü değişti ya da yeni yerde en az 20 dakikadır duruluyor; en fazla saatte bir */
    static boolean due(SharedPreferences p, String place, String look, long now) {
        if (!p.contains("dialAt")) return false;
        boolean moved = !place.equals(p.getString("dialPlace", "")), stay = false;
        if (!moved) p.edit().remove("newPlace").remove("newAt").apply();
        else if (place.equals(p.getString("newPlace", null))) stay = now - p.getLong("newAt", now) >= 20 * 60_000L;
        else p.edit().putString("newPlace", place).putLong("newAt", now).apply();
        return (stay || !look.equals(p.getString("dialLook", ""))) && now - p.getLong("dialAt", 0) >= 3600_000L;
    }

    /** Arka planda olanların son 12 satırı */
    private static void note(SharedPreferences p, String t) {
        String[] old = p.getString("bg", "").split("\n");
        StringBuilder b = new StringBuilder(new SimpleDateFormat("dd.MM HH:mm", Locale.US).format(new Date()) + "  " + t);
        for (int i = 0; i < Math.min(11, old.length); i++) if (!old[i].isEmpty()) b.append('\n').append(old[i]);
        p.edit().putString("bg", b.toString()).apply();
    }
}
