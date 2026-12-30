package com.alikiyak.kadran;

import android.app.Notification;
import android.bluetooth.BluetoothAdapter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Telefon bildirimlerini saate iletir (KIE OS yerine). Yönetici: Ali Kıyak */
public class NotifService extends NotificationListenerService {

    private static final ExecutorService Q = Executors.newSingleThreadExecutor();
    private final Map<String, Long> last = new HashMap<>();

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        SharedPreferences prefs = getSharedPreferences("kadran", MODE_PRIVATE);
        if (!prefs.getBoolean("notif", false)) return;
        String addr = prefs.getString("dev", null);
        if (addr == null) return;
        if (sbn.getPackageName().equals(getPackageName()) || sbn.isOngoing()) return;
        Notification n = sbn.getNotification();
        if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        Bundle ex = n.extras;
        CharSequence t = ex.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence x = ex.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (x == null) x = ex.getCharSequence(Notification.EXTRA_TEXT);
        if (t == null && x == null) return;
        String app = sbn.getPackageName();
        try {
            PackageManager pm = getPackageManager();
            app = pm.getApplicationLabel(pm.getApplicationInfo(sbn.getPackageName(), 0)).toString();
        } catch (Exception ignored) {}
        String title = t == null ? app : app + ": " + t;
        String text = x == null ? "" : x.toString();
        // aynı bildirim birkaç kez güncellenirse saati meşgul etme
        String key = title + "|" + text;
        long now = System.currentTimeMillis();
        Long prev = last.get(key);
        if (prev != null && now - prev < 15000) return;
        last.put(key, now);
        final byte[] payload = Uploader.notifPayload(title, text);
        Q.execute(() -> {
            BluetoothAdapter ad = BluetoothAdapter.getDefaultAdapter();
            if (ad == null || !ad.isEnabled()) return;
            new Uploader(this, new Uploader.Listener() {
                public void log(String s) {}
                public void progress(int p) {}
                public void done(boolean ok, String m) {}
            }).runSync(ad.getRemoteDevice(addr), null, 0, null, payload);
        });
    }
}
