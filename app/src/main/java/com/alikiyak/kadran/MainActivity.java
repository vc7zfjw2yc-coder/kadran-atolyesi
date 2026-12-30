package com.alikiyak.kadran;

import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Set;

/** Kadran Atölyesi — Kieslect KS Pro için kendi saat kadranını tasarla ve gönder. Yönetici: Ali Kıyak */
public class MainActivity extends Activity {

    static final int FACE_ID = 61001;
    static final int PICK = 7, PICK_BIN = 8;
    static final int BG = 0xFF07070A, PANEL = 0xFF141419, LINE = 0xFF2A2A33, INK = 0xFFF2F2F5, MUTE = 0xFF9A9AA6;

    final FaceRenderer.Design d = new FaceRenderer.Design();
    final Handler ui = new Handler(Looper.getMainLooper());
    ImageView preview;
    TextView status, deviceLabel;
    ProgressBar bar;
    Button send;
    SharedPreferences prefs;
    final List<Runnable> refreshers = new ArrayList<>();
    float dp;
    List<String[]> kisiler;
    LinearLayout kisiBox;
    static final int REQ_CONTACTS = 5;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        prefs = getSharedPreferences("kadran", MODE_PRIVATE);
        FaceRenderer.init(getAssets());
        d.style = prefs.getInt("style", 0); d.color = prefs.getInt("color", 0); d.font = Math.min(prefs.getInt("font", 0), FaceRenderer.FONTS.length - 1);
        d.fill = prefs.getInt("fill", 0); d.position = prefs.getInt("pos", 0); d.size = prefs.getInt("size", 150);
        d.glow = prefs.getInt("glow", 70);
        if (d.style >= FaceRenderer.STYLES.length) d.style = 0;
        d.template = Math.min(prefs.getInt("template", 0), FaceRenderer.TEMPLATES.length - 1);
        d.date = prefs.getBoolean("date", true); d.steps = prefs.getBoolean("steps", true);
        d.heart = prefs.getBoolean("heart", true); d.battery = prefs.getBoolean("battery", true);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(px(18), px(22), px(18), px(28));
        sv.addView(col);

        TextView title = text("Kadran Atölyesi", 28, INK, true);
        col.addView(title);
        TextView sub = text("Kieslect KS Pro için saat yazısıyla birlikte kendi kadranını yap.", 14, MUTE, false);
        sub.setPadding(0, px(4), 0, px(16));
        col.addView(sub);

        // önizleme: saat gövdesi
        FrameLayout watch = new FrameLayout(this);
        GradientDrawable caseBg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFF3A3A42, 0xFF121216, 0xFF2A2A30});
        caseBg.setCornerRadius(px(46));
        watch.setBackground(caseBg);
        watch.setPadding(px(10), px(10), px(10), px(10));
        preview = new ImageView(this);
        preview.setScaleType(ImageView.ScaleType.FIT_XY);
        preview.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(36)); }
        });
        preview.setClipToOutline(true);
        int pw = Math.min(getResources().getDisplayMetrics().widthPixels - px(110), px(260));
        watch.addView(preview, new FrameLayout.LayoutParams(pw, pw * 502 / 410));
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        wl.gravity = Gravity.CENTER_HORIZONTAL; wl.bottomMargin = px(18);
        col.addView(watch, wl);

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable pb = new GradientDrawable(); pb.setColor(PANEL); pb.setCornerRadius(px(20)); pb.setStroke(px(1), LINE);
        panel.setBackground(pb);
        panel.setPadding(px(14), px(12), px(14), px(14));
        col.addView(panel);

        panel.addView(label("Şablon"));
        panel.addView(templates());
        panel.addView(label("Arka plan"));
        panel.addView(chips(FaceRenderer.STYLES, () -> d.style, v -> {
            d.style = v;
            if (v == FaceRenderer.STYLE_PHOTO && d.photo == null) pickPhoto();
        }));
        panel.addView(label("Renk"));
        panel.addView(swatches());
        panel.addView(label("Saat yazı tipi"));
        panel.addView(chips(FaceRenderer.FONTS, () -> d.font, v -> d.font = v));
        panel.addView(label("Saat rengi"));
        panel.addView(chips(FaceRenderer.FILLS, () -> d.fill, v -> d.fill = v));
        panel.addView(label("Saat konumu"));
        panel.addView(chips(FaceRenderer.POSITIONS, () -> d.position, v -> d.position = v));
        panel.addView(slider("Saat boyutu", 90, 190, d.size, v -> d.size = v));
        panel.addView(label("Kadranda göster"));
        panel.addView(toggle("Tarih (gün, ay)", () -> d.date, v -> d.date = v));
        panel.addView(toggle("Adım", () -> d.steps, v -> d.steps = v));
        panel.addView(toggle("Nabız", () -> d.heart, v -> d.heart = v));
        panel.addView(toggle("Pil", () -> d.battery, v -> d.battery = v));
        panel.addView(slider("Işık gücü", 10, 100, d.glow, v -> d.glow = v));

        // saat cihazı
        LinearLayout dev = new LinearLayout(this);
        dev.setOrientation(LinearLayout.HORIZONTAL);
        dev.setGravity(Gravity.CENTER_VERTICAL);
        dev.setPadding(0, px(18), 0, px(8));
        deviceLabel = text("", 15, INK, false);
        dev.addView(deviceLabel, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        Button pickDev = button("Saati seç", false);
        pickDev.setOnClickListener(v -> chooseDevice());
        dev.addView(pickDev);
        col.addView(dev);
        updateDeviceLabel();

        send = button("Saate gönder", true);
        send.setOnClickListener(v -> sendFace());
        col.addView(send, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, px(54)));

        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100); bar.setProgress(0);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, px(10));
        bl.topMargin = px(12);
        col.addView(bar, bl);
        status = text("Göndermeden önce KIE OS uygulamasını kapat (Ayarlar > Uygulamalar > KIE OS > Durmaya zorla).", 14, MUTE, false);
        status.setPadding(0, px(8), 0, px(8));
        col.addView(status);

        // KIE OS'suz kullanım
        TextView kh = label("KIE OS olmadan");
        kh.setPadding(0, px(22), 0, px(4));
        col.addView(kh);
        android.widget.CheckBox auto = new android.widget.CheckBox(this);
        auto.setText("Saati ve hava durumunu saatte bir otomatik güncelle");
        auto.setTextColor(INK); auto.setTextSize(15);
        auto.setChecked(prefs.getBoolean("auto", false));
        auto.setOnCheckedChangeListener((cbx, on) -> {
            if (on && !haveLocation()) { auto.setChecked(false); return; }
            prefs.edit().putBoolean("auto", on).apply();
            SyncJob.schedule(this, on);
            status.setText(on ? "Otomatik güncelleme açık. İlk güncelleme bir saat içinde." : "Otomatik güncelleme kapalı.");
        });
        col.addView(auto);
        android.widget.CheckBox nt = new android.widget.CheckBox(this);
        nt.setText("Telefon bildirimlerini saate ilet");
        nt.setTextColor(INK); nt.setTextSize(15);
        nt.setChecked(prefs.getBoolean("notif", false));
        nt.setOnCheckedChangeListener((cbx, on) -> {
            prefs.edit().putBoolean("notif", on).apply();
            if (on && !notifAccess()) {
                status.setText("Açılan listede Kadran Atölyesi'ne bildirim erişimi ver, sonra geri dön.");
                startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
            }
        });
        col.addView(nt);
        android.widget.CheckBox aodBox = new android.widget.CheckBox(this);
        aodBox.setText("Daima açık ekran");
        aodBox.setTextColor(INK);
        aodBox.setChecked(prefs.getBoolean("aod", false));
        aodBox.setOnCheckedChangeListener((cbx, on) -> {
            String addr = prefs.getString("dev", null);
            BluetoothAdapter ad = BluetoothAdapter.getDefaultAdapter();
            if (ad == null || !ad.isEnabled() || addr == null) { status.setText("Bluetooth'u aç ve saati seç."); return; }
            prefs.edit().putBoolean("aod", on).apply();
            status.setTextColor(MUTE);
            status.setText(on ? "Daima açık ekran açılıyor…" : "Daima açık ekran kapatılıyor…");
            Uploader u = new Uploader(this, new Uploader.Listener() {
                public void log(String s) { ui.post(() -> status.setText(s)); }
                public void progress(int p) {}
                public void done(boolean ok, String m) { ui.post(() -> { status.setText(m); status.setTextColor(ok ? 0xFF7CE0A6 : 0xFFFF8A80); }); }
            });
            u.aod = on;
            u.upload(ad.getRemoteDevice(addr), null, 0, null, null);
        });
        col.addView(aodBox);
        Button sync = button("Saati şimdi ayarla", false);
        sync.setOnClickListener(v -> {
            String addr = prefs.getString("dev", null);
            BluetoothAdapter ad = BluetoothAdapter.getDefaultAdapter();
            if (ad == null || !ad.isEnabled() || addr == null) { status.setText("Bluetooth'u aç ve saati seç."); return; }
            status.setTextColor(MUTE);
            status.setText("Saat ayarlanıyor…");
            new Uploader(this, new Uploader.Listener() {
                public void log(String s) { ui.post(() -> status.setText(s)); }
                public void progress(int p) {}
                public void done(boolean ok, String m) { ui.post(() -> { status.setText(m); status.setTextColor(ok ? 0xFF7CE0A6 : 0xFFFF8A80); }); }
            }).upload(ad.getRemoteDevice(addr), null, 0, null, null);
        });
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, px(48));
        sl.topMargin = px(6);
        col.addView(sync, sl);

        Button wx = button("Hava durumunu gönder", false);
        wx.setOnClickListener(v -> sendWeatherOnly());
        LinearLayout.LayoutParams wl2 = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, px(48));
        wl2.topMargin = px(6);
        col.addView(wx, wl2);

        // ---- Rehber ----
        TextView rh = text("Rehber", 15, INK, true);
        rh.setPadding(0, px(18), 0, px(2));
        col.addView(rh);
        col.addView(text("Saatten arama yaparken görünecek kişiler (en fazla " + Contacts.MAX + ").", 13, MUTE, false));
        kisiler = Contacts.load(prefs);
        kisiBox = new LinearLayout(this);
        kisiBox.setOrientation(LinearLayout.VERTICAL);
        col.addView(kisiBox);
        drawContacts();
        LinearLayout kr = new LinearLayout(this);
        Button addK = button("Kişi ekle", false);
        addK.setOnClickListener(v -> pickContacts());
        Button sendK = button("Rehberi saate gönder", true);
        sendK.setOnClickListener(v -> sendContacts());
        LinearLayout.LayoutParams k1 = new LinearLayout.LayoutParams(0, px(48), 1);
        LinearLayout.LayoutParams k2 = new LinearLayout.LayoutParams(0, px(48), 1);
        k2.leftMargin = px(8);
        kr.addView(addK, k1); kr.addView(sendK, k2);
        LinearLayout.LayoutParams krl = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        krl.topMargin = px(6);
        col.addView(kr, krl);

        Button test = button("Test dosyası gönder", false);
        test.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("*/*");
            startActivityForResult(Intent.createChooser(i, "Test dosyası seç"), PICK_BIN);
        });
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, px(48));
        tl.topMargin = px(6);
        col.addView(test, tl);

        TextView sig = text("Yönetici: Ali Kıyak", 13, 0xFF6C6C78, false);
        sig.setGravity(Gravity.CENTER);
        sig.setPadding(0, px(16), 0, 0);
        col.addView(sig);

        setContentView(sv);
        refresh();
        tick();
    }

    void tick() { ui.postDelayed(() -> { refresh(); tick(); }, 30000); }

    void refresh() {
        for (Runnable r : refreshers) r.run();
        prefs.edit().putInt("style", d.style).putInt("color", d.color).putInt("font", d.font).putInt("fill", d.fill)
                .putInt("pos", d.position).putInt("template", d.template).putInt("size", d.size).putInt("glow", d.glow)
                .putBoolean("date", d.date).putBoolean("steps", d.steps).putBoolean("heart", d.heart).putBoolean("battery", d.battery).apply();
        preview.setImageBitmap(FaceRenderer.compose(FaceRenderer.layout(d)));
    }

    // ---------------- rehber ----------------
    void drawContacts() {
        kisiBox.removeAllViews();
        for (String[] k : new ArrayList<>(kisiler)) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, px(6), 0, px(6));
            LinearLayout t = new LinearLayout(this);
            t.setOrientation(LinearLayout.VERTICAL);
            t.addView(text(k[0], 15, INK, false));
            t.addView(text(k[1], 12, MUTE, false));
            row.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            TextView x = text("✕", 18, MUTE, false);
            x.setPadding(px(14), px(6), px(6), px(6));
            x.setOnClickListener(v -> { kisiler.remove(k); Contacts.save(prefs, kisiler); drawContacts(); });
            row.addView(x);
            kisiBox.addView(row);
        }
    }

    void pickContacts() {
        if (android.os.Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.READ_CONTACTS}, REQ_CONTACTS);
            return;
        }
        List<String[]> all = Contacts.phoneContacts(this);
        if (all.isEmpty()) { status.setText("Telefon rehberinde numaralı kişi bulunamadı."); return; }
        String[] names = new String[all.size()];
        boolean[] sel = new boolean[all.size()];
        for (int i = 0; i < all.size(); i++) {
            names[i] = all.get(i)[0] + "\n" + all.get(i)[1];
            sel[i] = Contacts.contains(kisiler, all.get(i));
        }
        new AlertDialog.Builder(this)
                .setTitle("Saate gidecek kişiler")
                .setMultiChoiceItems(names, sel, (dlg, i, on) -> sel[i] = on)
                .setPositiveButton("Tamam", (dlg, w) -> {
                    List<String[]> nl = new ArrayList<>();
                    for (int i = 0; i < all.size(); i++) if (sel[i]) nl.add(all.get(i));
                    // rehberde artık olmayan ama listede kalan kişileri koru
                    for (String[] k : kisiler) if (!Contacts.contains(all, k)) nl.add(k);
                    if (nl.size() > Contacts.MAX) {
                        status.setText("Saate en fazla " + Contacts.MAX + " kişi gönderilebilir; ilk " + Contacts.MAX + " kişi alındı.");
                        nl = new ArrayList<>(nl.subList(0, Contacts.MAX));
                    }
                    kisiler = nl;
                    Contacts.save(prefs, kisiler);
                    drawContacts();
                })
                .setNegativeButton("Vazgeç", null)
                .show();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code == REQ_CONTACTS) {
            if (res.length > 0 && res[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) pickContacts();
            else status.setText("Rehbere erişim izni verilmedi.");
        }
    }

    void sendContacts() {
        String addr = prefs.getString("dev", null);
        BluetoothAdapter ad = BluetoothAdapter.getDefaultAdapter();
        if (ad == null || !ad.isEnabled() || addr == null) { status.setText("Bluetooth'u aç ve saati seç."); return; }
        if (kisiler.isEmpty()) { status.setText("Önce kişi ekle."); return; }
        status.setTextColor(MUTE);
        status.setText("Rehber gönderiliyor…");
        int n = kisiler.size();
        Uploader u = new Uploader(this, new Uploader.Listener() {
            public void log(String s) { ui.post(() -> status.setText(s)); }
            public void progress(int p) {}
            public void done(boolean ok, String m) { ui.post(() -> { status.setText(ok ? n + " kişi saate gönderildi." : m); status.setTextColor(ok ? 0xFF7CE0A6 : 0xFFFF8A80); }); }
        });
        u.contacts = Contacts.packets(kisiler);
        u.upload(ad.getRemoteDevice(addr), null, 0, null, null);
    }

    // ---------------- gönderme ----------------
    void sendBytes(byte[] file, int id, String what) {
        String addr = prefs.getString("dev", null);
        BluetoothAdapter ad = BluetoothAdapter.getDefaultAdapter();
        if (ad == null || !ad.isEnabled()) { status.setText("Bluetooth kapalı. Önce Bluetooth'u aç."); return; }
        if (addr == null) { chooseDevice(); return; }
        send.setEnabled(false);
        bar.setProgress(0);
        status.setTextColor(MUTE);
        status.setText(what);
        new Uploader(this, new Uploader.Listener() {
            public void log(String s) { ui.post(() -> status.setText(what + "\n" + s)); }
            public void progress(int p) { ui.post(() -> bar.setProgress(p)); }
            public void done(boolean ok, String m) {
                ui.post(() -> {
                    status.setText(what + "\n" + m);
                    status.setTextColor(ok ? 0xFF7CE0A6 : 0xFFFF8A80);
                    send.setEnabled(true);
                });
            }
        }).upload(ad.getRemoteDevice(addr), file, id);
    }

    boolean notifAccess() {
        String l = android.provider.Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        return l != null && l.contains(getPackageName());
    }

    boolean haveLocationQuiet() {
        return android.os.Build.VERSION.SDK_INT < 23 || checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    boolean haveLocation() {
        if (android.os.Build.VERSION.SDK_INT < 23) return true;
        if (checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) return true;
        requestPermissions(new String[]{android.Manifest.permission.ACCESS_COARSE_LOCATION, android.Manifest.permission.ACCESS_FINE_LOCATION}, 3);
        status.setText("Konum izni verince tekrar bas. (Hava durumu konumuna göre alınır.)");
        return false;
    }

    void sendWeatherOnly() {
        String addr = prefs.getString("dev", null);
        BluetoothAdapter ad = BluetoothAdapter.getDefaultAdapter();
        if (ad == null || !ad.isEnabled()) { status.setText("Bluetooth kapalı. Önce Bluetooth'u aç."); return; }
        if (addr == null) { chooseDevice(); return; }
        if (!haveLocation()) return;
        send.setEnabled(false);
        status.setTextColor(MUTE);
        status.setText("Hava durumu alınıyor…");
        new Thread(() -> {
            WeatherFetcher.Result w;
            try { w = WeatherFetcher.fetch(this); }
            catch (Exception e) { ui.post(() -> { status.setText("Hava durumu alınamadı: " + e.getMessage()); send.setEnabled(true); }); return; }
            final String sum = w.summary;
            new Uploader(this, new Uploader.Listener() {
                public void log(String s) { ui.post(() -> status.setText(sum + "\n" + s)); }
                public void progress(int p) {}
                public void done(boolean ok, String m) {
                    ui.post(() -> {
                        status.setText(sum + "\n" + m);
                        status.setTextColor(ok ? 0xFF7CE0A6 : 0xFFFF8A80);
                        send.setEnabled(true);
                    });
                }
            }).upload(ad.getRemoteDevice(addr), null, 0, w.payload);
        }).start();
    }

    void sendFace() {
        String addr = prefs.getString("dev", null);
        BluetoothAdapter ad = BluetoothAdapter.getDefaultAdapter();
        if (ad == null || !ad.isEnabled()) { status.setText("Bluetooth kapalı. Önce Bluetooth'u aç."); return; }
        if (addr == null) { chooseDevice(); return; }
        BluetoothDevice dev = ad.getRemoteDevice(addr);
        send.setEnabled(false);
        bar.setProgress(0);
        status.setText("Kadran hazırlanıyor…");
        new Thread(() -> {
            byte[] file;
            byte[] weather = null;
            if (d.template >= 9 && haveLocationQuiet()) {
                try { weather = WeatherFetcher.fetch(this).payload; } catch (Exception ignored) {}
            }
            try { file = FaceRenderer.buildFile(d); }
            catch (Exception e) { ui.post(() -> { status.setText("Kadran oluşturulamadı: " + e.getMessage()); send.setEnabled(true); }); return; }
            new Uploader(this, new Uploader.Listener() {
                public void log(String s) { ui.post(() -> status.setText(s)); }
                public void progress(int p) { ui.post(() -> bar.setProgress(p)); }
                public void done(boolean ok, String m) {
                    ui.post(() -> {
                        status.setText(ok ? m + " Saatin ekranına bak; görünmezse kadranlardan seç." : m + "\nKIE OS kapalı mı ve saat yakında mı kontrol et, sonra tekrar dene.");
                        status.setTextColor(ok ? 0xFF7CE0A6 : 0xFFFF8A80);
                        send.setEnabled(true);
                    });
                }
            }).upload(dev, file, FaceBuilder.crc16(file), weather);
        }).start();
    }

    void chooseDevice() {
        BluetoothAdapter ad = BluetoothAdapter.getDefaultAdapter();
        if (ad == null) { status.setText("Bu telefonda Bluetooth yok."); return; }
        Set<BluetoothDevice> bonded = ad.getBondedDevices();
        final List<BluetoothDevice> list = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (BluetoothDevice b : bonded) {
            String n = b.getName() == null ? b.getAddress() : b.getName();
            if (n.toLowerCase().contains("ks")) { list.add(0, b); names.add(0, n + "  (" + b.getAddress() + ")"); }
            else { list.add(b); names.add(n + "  (" + b.getAddress() + ")"); }
        }
        if (list.isEmpty()) { status.setText("Eşleşmiş cihaz yok. Saati önce telefonla eşle."); return; }
        new AlertDialog.Builder(this)
                .setTitle("Saatini seç")
                .setItems(names.toArray(new String[0]), (dl, i) -> {
                    prefs.edit().putString("dev", list.get(i).getAddress()).putString("devName", names.get(i)).apply();
                    updateDeviceLabel();
                }).show();
    }

    void updateDeviceLabel() {
        String n = prefs.getString("devName", null);
        deviceLabel.setText(n == null ? "Saat seçilmedi" : "Saat: " + n);
    }

    // ---------------- fotoğraf ----------------
    void pickPhoto() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        startActivityForResult(Intent.createChooser(i, "Fotoğraf seç"), PICK);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == PICK_BIN && res == RESULT_OK && data != null && data.getData() != null) {
            try {
                Uri u = data.getData();
                String name = "dosya";
                try (android.database.Cursor c = getContentResolver().query(u, null, null, null, null)) {
                    if (c != null && c.moveToFirst()) {
                        int ix = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                        if (ix >= 0) name = c.getString(ix);
                    }
                }
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                try (InputStream in = getContentResolver().openInputStream(u)) {
                    byte[] buf = new byte[8192]; int n;
                    while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                }
                byte[] fb = bo.toByteArray();
                if (name.toLowerCase().endsWith(".hava")) {
                    BluetoothAdapter ad = BluetoothAdapter.getDefaultAdapter();
                    String addr = prefs.getString("dev", null);
                    if (ad == null || addr == null) { status.setText("Saati seç."); return; }
                    final String nm = name;
                    status.setText("Test hava: " + nm);
                    new Uploader(this, new Uploader.Listener() {
                        public void log(String s) {}
                        public void progress(int p) {}
                        public void done(boolean ok, String m) { ui.post(() -> status.setText("Test hava: " + nm + "\n" + m)); }
                    }).upload(ad.getRemoteDevice(addr), null, 0, fb, null);
                    return;
                }
                int id = FaceBuilder.crc16(fb);
                sendBytes(fb, id, "Test: " + name + " (kimlik " + id + ")");
            } catch (Exception e) { status.setText("Dosya okunamadı: " + e.getMessage()); }
            return;
        }
        if (req != PICK || res != RESULT_OK || data == null || data.getData() == null) return;
        try {
            Uri u = data.getData();
            BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true;
            try (InputStream in = getContentResolver().openInputStream(u)) { BitmapFactory.decodeStream(in, null, o); }
            int s = 1; while (o.outWidth / (s * 2) >= 410 && o.outHeight / (s * 2) >= 502) s *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options(); o2.inSampleSize = s;
            try (InputStream in = getContentResolver().openInputStream(u)) { d.photo = BitmapFactory.decodeStream(in, null, o2); }
            d.style = FaceRenderer.STYLE_PHOTO;
            refresh();
        } catch (Exception e) { status.setText("Fotoğraf açılamadı."); }
    }

    // ---------------- arayüz parçaları ----------------
    interface Getter { int get(); }
    interface Setter { void set(int v); }

    final java.util.concurrent.ExecutorService drawer = java.util.concurrent.Executors.newSingleThreadExecutor();
    volatile int drawing;
    String drawn = "";
    @Override protected void onDestroy() { super.onDestroy(); drawing++; ui.removeCallbacksAndMessages(null); drawer.shutdownNow(); }

    /** Şablonlar küçük önizlemeleriyle; renk, yazı tipi ve öbür seçimler değişince yeniden çizilir */
    View templates() {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        hs.addView(row);
        int n = FaceRenderer.TEMPLATES.length, w = px(104), h = w * 502 / 410;
        ImageView[] pics = new ImageView[n]; FrameLayout[] rings = new FrameLayout[n]; TextView[] names = new TextView[n];
        for (int i = 0; i < n; i++) {
            final int idx = i;
            LinearLayout c = new LinearLayout(this);
            c.setOrientation(LinearLayout.VERTICAL); c.setGravity(Gravity.CENTER_HORIZONTAL);
            rings[i] = new FrameLayout(this); rings[i].setPadding(px(5), px(5), px(5), px(5));
            pics[i] = new ImageView(this); pics[i].setScaleType(ImageView.ScaleType.FIT_XY); pics[i].setBackgroundColor(Color.BLACK);
            pics[i].setContentDescription(FaceRenderer.TEMPLATES[i]);
            pics[i].setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(20)); }
            });
            pics[i].setClipToOutline(true);
            rings[i].addView(pics[i], new FrameLayout.LayoutParams(w, h));
            c.addView(rings[i]);
            names[i] = text(FaceRenderer.TEMPLATES[i], 14, MUTE, false); names[i].setGravity(Gravity.CENTER); names[i].setPadding(0, px(5), 0, 0);
            c.addView(names[i]);
            c.setOnClickListener(v -> { d.template = idx; refresh(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = px(6);
            row.addView(c, lp);
        }
        refreshers.add(() -> {
            for (int i = 0; i < n; i++) {
                boolean on = d.template == i;
                int[] a = FaceRenderer.COLORS[d.color];
                GradientDrawable g = new GradientDrawable(); g.setCornerRadius(px(25)); g.setColor(Color.TRANSPARENT);
                g.setStroke(px(on ? 3 : 1), on ? Color.rgb(a[0], a[1], a[2]) : LINE);
                rings[i].setBackground(g); names[i].setTextColor(on ? INK : MUTE);
            }
            Calendar now = Calendar.getInstance();
            String key = d.style + "," + d.color + "," + d.font + "," + d.fill + "," + d.position + "," + d.size + "," + d.glow + "," + d.date + d.steps + d.heart + d.battery
                    + System.identityHashCode(d.photo) + "," + now.get(Calendar.HOUR_OF_DAY) + ":" + now.get(Calendar.MINUTE);
            if (key.equals(drawn)) return;
            drawn = key;
            int turn = ++drawing;
            FaceRenderer.Design k = new FaceRenderer.Design();
            k.style = d.style; k.color = d.color; k.font = d.font; k.fill = d.fill; k.position = d.position; k.size = d.size; k.glow = d.glow;
            k.date = d.date; k.steps = d.steps; k.heart = d.heart; k.battery = d.battery; k.photo = d.photo;
            drawer.execute(() -> {
                for (int i = 0; i < n && turn == drawing; i++) {
                    k.template = i;
                    Bitmap b = Bitmap.createScaledBitmap(FaceRenderer.compose(FaceRenderer.layout(k)), w, h, true);
                    int at = i;
                    ui.post(() -> { if (turn == drawing) pics[at].setImageBitmap(b); });
                }
            });
        });
        return hs;
    }

    View chips(String[] items, Getter g, Setter s) {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        hs.addView(row);
        List<TextView> views = new ArrayList<>();
        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            TextView t = text(items[i], 15, INK, false);
            t.setGravity(Gravity.CENTER);
            t.setPadding(px(16), 0, px(16), 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, px(44));
            lp.rightMargin = px(8);
            row.addView(t, lp);
            t.setOnClickListener(v -> { s.set(idx); refresh(); });
            views.add(t);
        }
        refreshers.add(() -> {
            for (int i = 0; i < views.size(); i++) {
                GradientDrawable bg = new GradientDrawable();
                bg.setCornerRadius(px(22));
                boolean on = g.get() == i;
                int[] a = FaceRenderer.COLORS[d.color];
                bg.setColor(on ? Color.rgb(a[0] / 3 + 15, a[1] / 3 + 15, a[2] / 3 + 20) : 0xFF1B1B22);
                bg.setStroke(px(1), on ? Color.rgb(a[0], a[1], a[2]) : LINE);
                views.get(i).setBackground(bg);
            }
        });
        return hs;
    }

    interface BGetter { boolean get(); }
    interface BSetter { void set(boolean v); }

    View toggle(String name, BGetter g, BSetter st) {
        android.widget.CheckBox cb = new android.widget.CheckBox(this);
        cb.setText(name); cb.setTextSize(15); cb.setTextColor(INK);
        cb.setChecked(g.get());
        cb.setOnCheckedChangeListener((b, on) -> { st.set(on); refresh(); });
        return cb;
    }

    View swatches() {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        hs.addView(row);
        List<View> vs = new ArrayList<>();
        for (int i = 0; i < FaceRenderer.COLORS.length; i++) {
            final int idx = i;
            View v = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(40), px(40));
            lp.rightMargin = px(10);
            row.addView(v, lp);
            v.setContentDescription(FaceRenderer.COLOR_NAMES[i]);
            v.setOnClickListener(x -> { d.color = idx; refresh(); });
            vs.add(v);
        }
        refreshers.add(() -> {
            for (int i = 0; i < vs.size(); i++) {
                int[] a = FaceRenderer.COLORS[i];
                GradientDrawable g = new GradientDrawable();
                g.setShape(GradientDrawable.OVAL);
                g.setColor(Color.rgb(a[0], a[1], a[2]));
                if (d.color == i) g.setStroke(px(3), Color.WHITE);
                vs.get(i).setBackground(g);
            }
        });
        return hs;
    }

    View slider(String name, int min, int max, int val, Setter s) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(label(name));
        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(val - min);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int p, boolean u) { if (u) { s.set(min + p); refresh(); } }
            public void onStartTrackingTouch(SeekBar b) {}
            public void onStopTrackingTouch(SeekBar b) {}
        });
        box.addView(sb, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, px(40)));
        return box;
    }

    TextView label(String s) {
        TextView t = text(s, 14, INK, true);
        t.setPadding(0, px(14), 0, px(8));
        return t;
    }

    TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    Button button(String s, boolean primary) {
        Button b = new Button(this);
        b.setText(s); b.setAllCaps(false); b.setTextSize(16);
        b.setTextColor(Color.WHITE);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(px(27));
        g.setColor(primary ? 0xFF7A5CFF : 0xFF23232C);
        b.setBackground(g);
        b.setPadding(px(18), 0, px(18), 0);
        return b;
    }

    int px(float v) { return (int) (v * dp + 0.5f); }
}
