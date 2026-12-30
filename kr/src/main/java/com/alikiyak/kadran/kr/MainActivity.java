package com.alikiyak.kadran.kr;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Kadran Atölyesi Kr: yuvarlak Kieslect Kr için kadran seçme ve gönderme. Yönetici: Ali Kıyak */
@SuppressWarnings("MissingPermission")
public class MainActivity extends Activity {
    private static final int BG = 0xFF07070A, PANEL = 0xFF17171D, LINE = 0xFF33333D, INK = 0xFFF2F2F5, MUTE = 0xFFA6A6B2, ACC = 0xFF7A5CFF, BAD = 0xFFFF6B60;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private BluetoothAdapter ad;
    private final Map<String, String> found = new LinkedHashMap<>();   // adres → ad
    private final StringBuilder log = new StringBuilder();
    private LinearLayout devBox;
    private final ImageView[] pics = new ImageView[4];
    private final FrameLayout[] rings = new FrameLayout[4];
    private TextView bgHint, bgText, iconText, status, wxText, sentText, logText;
    private ProgressBar bar;
    private Button send, sendWx, refresh, icons;
    private int face;
    private boolean scanning;
    private float dp;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        prefs = Wx.prefs(this);
        face = prefs.getInt("face", Faces.ORANGE);
        BluetoothManager bm = (BluetoothManager) getSystemService(BLUETOOTH_SERVICE);
        ad = bm == null ? null : bm.getAdapter();
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        setContentView(build());
        String dev = prefs.getString("dev", null);
        if (dev != null) found.put(dev, prefs.getString("devName", "Kr"));
        showDevices(); showWx(); draw();
        WxJob.apply(this);
        List<String> need = new ArrayList<>();
        for (String p : wanted()) if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) need.add(p);
        if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), 1); else loadWx();
    }
    private static String[] wanted() {
        return Build.VERSION.SDK_INT >= 31
                ? new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}
                : new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION};
    }
    private boolean canBle() {
        return checkSelfPermission(Build.VERSION.SDK_INT >= 31 ? Manifest.permission.BLUETOOTH_CONNECT : Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                && (Build.VERSION.SDK_INT < 31 || checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED);
    }
    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { if (c == 2) { showWx(); return; } scan(); loadWx(); }
    @Override protected void onResume() { super.onResume(); scan(); showWx(); int f = prefs.getInt("face", face); if (f != face) choose(f); draw(); }
    @Override protected void onPause() { super.onPause(); stopScan(); }

    // ---- saat arama

    private final ScanCallback seen = new ScanCallback() {
        @Override public void onScanResult(int t, ScanResult r) {
            String n = r.getScanRecord() == null ? null : r.getScanRecord().getDeviceName();
            note(r.getDevice(), n != null ? n : r.getDevice().getName());
        }
        @Override public void onScanFailed(int e) { say("arama başlamadı (" + e + ")"); }
    };
    private final Runnable endScan = this::stopScan;

    private void scan() {
        if (!canBle()) { if (found.isEmpty()) showDevices(); return; }
        if (ad == null || !ad.isEnabled()) { showDevices(); return; }
        for (BluetoothDevice d : ad.getBondedDevices()) note(d, d.getName());
        BluetoothManager bm = (BluetoothManager) getSystemService(BLUETOOTH_SERVICE);
        for (BluetoothDevice d : bm.getConnectedDevices(BluetoothProfile.GATT)) note(d, d.getName());
        BluetoothLeScanner s = ad.getBluetoothLeScanner();
        if (s == null || scanning || Link.busy.get()) return;
        scanning = true;
        s.startScan(null, new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), seen);
        ui.postDelayed(endScan, 30_000);
        showDevices();
    }
    private void stopScan() {
        ui.removeCallbacks(endScan);
        if (!scanning) return;
        scanning = false;
        try { if (ad.isEnabled()) ad.getBluetoothLeScanner().stopScan(seen); } catch (Exception ignored) {}
        showDevices();
    }
    private void note(BluetoothDevice d, String n) {
        if (!Link.isKr(n) || n.equals(found.get(d.getAddress()))) return;
        found.put(d.getAddress(), n);
        if (!prefs.contains("dev")) pick(d.getAddress());
        showDevices();
    }
    private void pick(String a) { prefs.edit().putString("dev", a).putString("devName", found.get(a)).apply(); showDevices(); }

    private void showDevices() {
        devBox.removeAllViews();
        String cur = prefs.getString("dev", null);
        for (Map.Entry<String, String> e : found.entrySet()) {
            boolean on = e.getKey().equals(cur);
            TextView t = text((on ? "●  " : "○  ") + e.getValue(), 17, on ? INK : MUTE, on);
            t.setBackground(panel(on ? ACC : LINE)); t.setPadding(px(16), px(14), px(16), px(14));
            t.setOnClickListener(v -> { if (!Link.busy.get()) pick(e.getKey()); });
            devBox.addView(t, wide(8));
        }
        if (found.isEmpty() || cur == null) {
            boolean off = ad == null || !ad.isEnabled();
            devBox.addView(text(!canBle() ? "Kr'yi bulmak için Bluetooth izni gerekiyor. Buraya dokunup izin ver."
                    : off ? "Bluetooth kapalı. Açıp buraya dokun." : scanning ? "Kr aranıyor. Saatin ekranını açıp telefona yaklaştır." : "Kr bulunamadı. Aramak için buraya dokun.", 15, MUTE, false), wide(4));
            devBox.getChildAt(devBox.getChildCount() - 1).setOnClickListener(v -> askAgain());
        }
        enable();
    }
    private void askAgain() {
        if (canBle()) { scan(); return; }
        if (Build.VERSION.SDK_INT >= 31 && !shouldShowRequestPermissionRationale(Manifest.permission.BLUETOOTH_CONNECT) && prefs.getBoolean("asked", false))
            startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + getPackageName())));
        else { prefs.edit().putBoolean("asked", true).apply(); requestPermissions(wanted(), 1); }
    }

    // ---- hava

    private void loadWx() {
        refresh.setEnabled(false); wxText.setText("Hava alınıyor…");
        new Thread(() -> {
            String err = null;
            try { Wx.fetch(this); } catch (Exception e) { err = e instanceof java.io.IOException ? "Hava alınamadı, internet bağlantısını denetle." : e.getMessage(); }
            String f = err;
            ui.post(() -> { refresh.setEnabled(true); showWx(); if (f != null) wxText.setText(f); draw(); });
        }).start();
    }
    private void showWx() {
        Wx.State s = Wx.load(this);
        wxText.setText(s.at == 0 ? "Hava henüz alınmadı." : s.place + ": " + s.text() + " (" + s.lo + "° / " + s.hi + "°), " + hm(s.at));
        bgHint.setVisibility(Build.VERSION.SDK_INT >= 29 && prefs.getBoolean("autoDial", true) && Wx.located(this)
                && checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) != PackageManager.PERMISSION_GRANTED ? View.VISIBLE : View.GONE);
        String bg = prefs.getString("bg", "");
        bgText.setText(bg.isEmpty() ? "Arka planda henüz bir şey gönderilmedi." : "Arka planda:\n" + bg);
        long at = prefs.getLong("sentAt", 0);
        sentText.setText(at == 0 ? "Kr'ye hava henüz gönderilmedi. İlk gönderimden sonra uygulama havayı yaklaşık yarım saatte bir kendisi gönderir."
                : "Kr'ye son gönderim: " + new SimpleDateFormat("d MMM HH:mm", new Locale("tr")).format(new Date(at)) + ", " + prefs.getString("sentText", ""));
    }
    private static String hm(long t) { return new SimpleDateFormat("HH:mm", Locale.US).format(new Date(t)); }

    private void draw() {
        new Thread(() -> {
            Wx.State s = Wx.load(this);
            for (int f = 1; f <= 3; f++) {
                Bitmap m = f == Faces.OWN ? Faces.sketch(this, Own.load(this, false), s, Calendar.getInstance(), new java.util.HashMap<>()) : Faces.make(this, f, s, Calendar.getInstance()).preview;
                int k = f; ui.post(() -> pics[k].setImageBitmap(m));
            }
        }).start();
    }

    // ---- gönderme

    private void send(boolean dial) { send(dial, false); }
    /** test: hava simgelerini sırayla gösterir */
    private void send(boolean dial, boolean test) {
        String dev = prefs.getString("dev", null);
        if (dev == null) return;
        if (ad == null || !ad.isEnabled()) { show("Bluetooth kapalı.", true); return; }
        if (!Link.busy.compareAndSet(false, true)) { show("Arka planda hava gönderiliyor, birazdan yeniden dene.", true); return; }
        stopScan();
        log.setLength(0); logText.setText("");
        show("Hazırlanıyor…", false); bar.setProgress(0); bar.setVisibility(dial ? View.VISIBLE : View.GONE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        enable();
        int f = face;
        iconText.setVisibility(test ? View.VISIBLE : View.GONE);
        new Thread(() -> {
            String msg; boolean bad = false;
            try {
                Wx.State s = Wx.load(this);
                if (!s.fresh()) try { s = Wx.fetch(this); } catch (Exception e) { if (!dial) throw e; }
                if (test && s.days.isEmpty()) throw new Exception("Önce havayı yenile.");
                Calendar c = Calendar.getInstance();
                Own own = f == Faces.OWN ? Own.load(this, false) : null;
                byte[] file = dial ? Faces.make(this, f, own, s, c).file : null;
                if (dial) say(Faces.NAMES[f] + ": " + file.length / 1024 + " KB");
                Link l = new Link(this, new Link.Listener() {
                    public void log(String t) { say(t); }
                    public void status(String t) { ui.post(() -> show(t, false)); }
                    public void progress(int v) { ui.post(() -> bar.setProgress(v)); }
                });
                msg = test ? l.icons(ad.getRemoteDevice(dev), s) : l.run(ad.getRemoteDevice(dev), file, s.fresh() ? s : null);
                if (dial) { if (own != null) Own.markSent(this, own); WxJob.sent(prefs, f, own, s, c); }
            } catch (Exception e) {
                bad = true;
                msg = e instanceof SecurityException ? "Bluetooth izni verilmemiş." : e.getMessage() == null ? "Beklenmeyen hata: " + e : e.getMessage();
                say("HATA: " + msg);
            } finally { Link.busy.set(false); }
            String m = msg; boolean b = bad;
            ui.post(() -> {
                show(m, b); bar.setVisibility(View.GONE);
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                enable(); showWx(); WxJob.apply(this);
            });
        }).start();
    }
    private void show(String t, boolean bad) { status.setText(t); status.setTextColor(bad ? BAD : INK); status.setVisibility(View.VISIBLE); iconText.setText(t); }
    private void say(String t) {
        String s = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()) + "  " + t + "\n";
        ui.post(() -> { log.append(s); logText.setText(log); });
    }
    private void enable() {
        boolean on = prefs.getString("dev", null) != null && !Link.busy.get();
        for (Button b : new Button[]{send, sendWx, icons}) { b.setEnabled(on); b.setAlpha(on ? 1 : 0.45f); }
        send.setText(Link.busy.get() ? "Gönderiliyor…" : "Kr'ye gönder");
    }
    private void choose(int f) {
        if (Link.busy.get()) return;
        face = f; prefs.edit().putInt("face", f).apply();
        for (int i = 1; i <= 3; i++) rings[i].setBackground(oval(i == face ? ACC : LINE, i == face ? 4 : 1));
    }

    // ---- görünüm

    private View build() {
        ScrollView sv = new ScrollView(this); sv.setBackgroundColor(BG); sv.setFitsSystemWindows(true);
        LinearLayout col = box(); col.setPadding(px(18), px(20), px(18), px(28)); sv.addView(col);
        col.addView(text("Kadran Atölyesi Kr", 27, INK, true));
        col.addView(text("Yuvarlak Kieslect Kr için", 15, MUTE, false), wide(4));
        head(col, "Saat");
        devBox = box(); col.addView(devBox);
        TextView hint = text("Kr GloryFit'e ya da iPhone'a bağlıysa bulunmayabilir. GloryFit'i zorla durdur, iPhone'un Bluetooth'unu kapat.", 13, MUTE, false);
        col.addView(hint, wide(8));

        head(col, "Kadran");
        LinearLayout row = new LinearLayout(this); col.addView(row, wide(4));
        for (int f = 1; f <= 3; f++) {
            if (f == 3) { row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL); col.addView(row, wide(16)); }
            LinearLayout card = box(); card.setGravity(Gravity.CENTER_HORIZONTAL);
            int d = (getResources().getDisplayMetrics().widthPixels - px(50)) / 2;
            rings[f] = new FrameLayout(this); rings[f].setPadding(px(7), px(7), px(7), px(7));
            pics[f] = new ImageView(this); pics[f].setScaleType(ImageView.ScaleType.FIT_CENTER); pics[f].setBackground(oval(0, 0));
            pics[f].setOutlineProvider(ViewOutlineProvider.BACKGROUND); pics[f].setClipToOutline(true);
            pics[f].setContentDescription(Faces.NAMES[f]);
            rings[f].addView(pics[f]); card.addView(rings[f], new LinearLayout.LayoutParams(d, d));
            TextView n = text(Faces.NAMES[f], 16, INK, true), i = text(Faces.INFO[f], 13, MUTE, false);
            n.setGravity(Gravity.CENTER); i.setGravity(Gravity.CENTER);
            card.addView(n, wide(8)); card.addView(i, wide(2));
            int k = f; card.setOnClickListener(v -> choose(k));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (f == 2) lp.leftMargin = px(14);
            row.addView(card, lp);
        }
        Button edit = button("Tasarla", false); edit.setOnClickListener(v -> { if (!Link.busy.get()) startActivity(new Intent(this, Editor.class)); });
        LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(0, px(56), 1); el.leftMargin = px(14); row.addView(edit, el);
        send = button("Kr'ye gönder", true); send.setOnClickListener(v -> send(true)); col.addView(send, wide(18));
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setProgressTintList(ColorStateList.valueOf(ACC)); bar.setVisibility(View.GONE); col.addView(bar, wide(8));
        status = text("", 16, INK, true); status.setVisibility(View.GONE); col.addView(status, wide(10));
        col.addView(text("Gönderirken uygulamayı kapatma. Kr dışarıdan tek kadran tutar, yeni gönderdiğin eskisinin yerine geçer. Yer adı ve gökyüzü kadranın içine çizilir.", 13, MUTE, false), wide(10));
        LinearLayout ap = box(); ap.setBackground(panel(LINE)); ap.setPadding(px(16), px(10), px(16), px(12)); col.addView(ap, wide(12));
        ap.addView(toggle("Yer ve gökyüzü değişince kadranı yenile", "autoDial", true, () -> { WxJob.apply(this); showWx(); }));
        ap.addView(text("Kadranı bir kez elle gönderdikten sonra başlar. Yeni yerde en az 20 dakika kalınca ya da gökyüzü değişince, en fazla saatte bir gönderir.", 13, MUTE, false), wide(4));
        bgHint = text("Uygulama kapalıyken yeri bulması için konum izni \"Her zaman izin ver\" olmalı. Ayarlamak için buraya dokun.", 14, 0xFFFFC04D, true);
        bgHint.setOnClickListener(v -> requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION}, 2));
        ap.addView(bgHint, wide(8));

        head(col, "Hava");
        LinearLayout p = box(); p.setBackground(panel(LINE)); p.setPadding(px(16), px(14), px(16), px(14)); col.addView(p, wide(4));
        wxText = text("", 16, INK, false); p.addView(wxText);
        sentText = text("", 13, MUTE, false); p.addView(sentText, wide(6));
        LinearLayout r2 = new LinearLayout(this); p.addView(r2, wide(12));
        refresh = button("Havayı yenile", false); refresh.setOnClickListener(v -> {
            if (!Wx.located(this)) requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 1); else loadWx(); });
        sendWx = button("Yalnız havayı gönder", false); sendWx.setOnClickListener(v -> send(false));
        r2.addView(refresh, new LinearLayout.LayoutParams(0, px(50), 1));
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, px(50), 1.35f); l2.leftMargin = px(10); r2.addView(sendWx, l2);
        p.addView(toggle("Havayı kendiliğinden gönder", "auto", true, () -> WxJob.apply(this)), wide(12));
        p.addView(toggle("Kadranda semti de yaz (Mamak, Kayaş)", "semt", false, this::loadWx), wide(8));

        icons = button("Hava simgelerini dene", false); icons.setOnClickListener(v -> send(false, true)); p.addView(icons, wide(12));
        p.addView(text("Saatte Hava kadranı açıkken bas. 11 simge 5'er saniye arayla geçer, adları burada yazar.", 13, MUTE, false), wide(6));
        iconText = text("", 17, INK, true); iconText.setVisibility(View.GONE); p.addView(iconText, wide(8));

        head(col, "Kayıt");
        logText = text("", 12, MUTE, false); logText.setTypeface(Typeface.MONOSPACE); logText.setTextIsSelectable(true);
        logText.setHint("Gönderince saatle konuşma burada görünür."); logText.setHintTextColor(MUTE);
        col.addView(logText, wide(4));
        bgText = text("", 12, MUTE, false); bgText.setTypeface(Typeface.MONOSPACE); col.addView(bgText, wide(10));
        Button copy = button("Kaydı kopyala", false); col.addView(copy, wide(10));
        copy.setOnClickListener(v -> {
            ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Kr kaydı", status.getText() + "\n" + log + bgText.getText()));
            Toast.makeText(this, "Kayıt kopyalandı", Toast.LENGTH_SHORT).show();
        });
        TextView by = text("Yönetici: Ali Kıyak", 13, MUTE, false); by.setGravity(Gravity.CENTER); col.addView(by, wide(22));
        choose(face);
        return sv;
    }
    private int px(float v) { return Math.round(v * dp); }
    private LinearLayout box() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout.LayoutParams wide(int top) { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = px(top); return l; }
    private void head(LinearLayout c, String t) { c.addView(text(t, 15, MUTE, true), wide(24)); }
    private TextView text(String s, float sp, int col, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(sp); t.setTextColor(col); t.setLineSpacing(0, 1.12f);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }
    private GradientDrawable panel(int line) { GradientDrawable g = new GradientDrawable(); g.setColor(PANEL); g.setCornerRadius(px(16)); g.setStroke(px(1.5f), line); return g; }
    private GradientDrawable oval(int line, int w) { GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(Color.BLACK); if (w > 0) g.setStroke(px(w), line); return g; }
    private Button button(String t, boolean main) {
        Button b = new Button(this); b.setText(t); b.setAllCaps(false); b.setTextColor(main ? Color.WHITE : INK); b.setTextSize(main ? 18 : 15);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); b.setStateListAnimator(null); b.setMinHeight(px(main ? 56 : 48)); b.setPadding(px(8), 0, px(8), 0);
        GradientDrawable g = new GradientDrawable(); g.setColor(main ? 0xFF6A48F0 : 0xFF292933); g.setCornerRadius(px(main ? 18 : 14)); b.setBackground(g);
        return b;
    }
    private Switch toggle(String t, String key, boolean def, Runnable done) {
        Switch s = new Switch(this); s.setText(t); s.setTextColor(INK); s.setTextSize(15); s.setMinHeight(px(44)); s.setChecked(prefs.getBoolean(key, def));
        s.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
        s.setTrackTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{ACC, 0xFF777783}));
        s.setOnCheckedChangeListener((v, on) -> { prefs.edit().putBoolean(key, on).apply(); done.run(); });
        return s;
    }
}
