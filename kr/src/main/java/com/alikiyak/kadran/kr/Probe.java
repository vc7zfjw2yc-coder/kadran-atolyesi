package com.alikiyak.kadran.kr;

import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Başka bir saati tanır; saate kadran ya da ayar göndermez. Yönetici: Ali Kıyak */
@SuppressWarnings("MissingPermission")
public class Probe extends Activity {
    private static final int BG = 0xFF07070A, PANEL = 0xFF17171D, LINE = 0xFF33333D, INK = 0xFFF2F2F5, MUTE = 0xFFA6A6B2;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Map<String, String> found = new LinkedHashMap<>();
    private final StringBuilder log = new StringBuilder();
    private BluetoothAdapter ad; private LinearLayout list; private TextView hint, result, logText; private boolean scanning; private float dp;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        BluetoothManager bm = (BluetoothManager) getSystemService(BLUETOOTH_SERVICE); ad = bm == null ? null : bm.getAdapter();
        ScrollView sv = new ScrollView(this); sv.setBackgroundColor(BG); sv.setFitsSystemWindows(true);
        LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL); col.setPadding(px(18), px(20), px(18), px(28)); sv.addView(col);
        col.addView(text("Saati tanı", 27, INK, true));
        col.addView(text("Yalnız bilgi okur. Saate kadran göndermez, ayarını değiştirmez.", 15, MUTE), wide(4));
        hint = text("", 15, MUTE); col.addView(hint, wide(18)); hint.setOnClickListener(v -> scan());
        list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL); col.addView(list, wide(4));
        result = text("", 18, INK); result.setLineSpacing(0, 1.25f); col.addView(result, wide(20));
        logText = text("", 12, MUTE); logText.setTypeface(Typeface.MONOSPACE); logText.setTextIsSelectable(true); col.addView(logText, wide(14));
        TextView copy = text("Sonucu kopyala", 16, INK, true); box(copy); copy.setGravity(Gravity.CENTER); col.addView(copy, wide(14));
        copy.setOnClickListener(v -> {
            ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Saat bilgisi", result.getText() + "\n" + log));
            Toast.makeText(this, "Kopyalandı", Toast.LENGTH_SHORT).show();
        });
        setContentView(sv); scanText();
    }
    @Override protected void onResume() { super.onResume(); scan(); }
    @Override protected void onPause() { super.onPause(); stop(); }

    private final ScanCallback seen = new ScanCallback() {
        @Override public void onScanResult(int t, ScanResult r) {
            String n = r.getScanRecord() == null ? null : r.getScanRecord().getDeviceName();
            note(r.getDevice(), n != null ? n : r.getDevice().getName());
        }
    };
    private final Runnable end = this::stop;
    private void scan() {
        if (ad != null && ad.isEnabled() && !scanning && !Link.busy.get()) try {
            for (BluetoothDevice d : ad.getBondedDevices()) if (d.getType() != BluetoothDevice.DEVICE_TYPE_CLASSIC) note(d, d.getName());
            BluetoothLeScanner s = ad.getBluetoothLeScanner();
            if (s != null) { s.startScan(null, new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), seen); scanning = true; ui.postDelayed(end, 25_000); }
        } catch (SecurityException e) { hint.setText("Bluetooth izni verilmemiş."); return; }
        scanText();
    }
    private void stop() {
        ui.removeCallbacks(end); if (!scanning) return; scanning = false;
        try { if (ad.isEnabled()) ad.getBluetoothLeScanner().stopScan(seen); } catch (Exception ignored) {}
        scanText();
    }
    private void scanText() { hint.setText(ad == null || !ad.isEnabled() ? "Bluetooth kapalı. Açıp buraya dokun." : scanning ? "Aranıyor. Saatini görünce adına dokun." : "Yeniden aramak için buraya dokun."); }
    private void note(BluetoothDevice d, String n) {
        if (n == null || n.isEmpty() || found.containsKey(d.getAddress())) return;
        found.put(d.getAddress(), n);
        TextView t = text(n, 17, INK, true); box(t); t.setOnClickListener(v -> ask(d.getAddress(), n));
        // QCY ve Kr üstte
        String l = n.toLowerCase(Locale.ROOT);
        list.addView(t, l.contains("qcy") || Link.isKr(n) ? 0 : list.getChildCount(), wide(8));
    }

    private void ask(String address, String name) {
        if (!Link.busy.compareAndSet(false, true)) { result.setText("Bir gönderim sürüyor, birazdan dene."); return; }
        stop(); log.setLength(0); logText.setText(""); result.setText(name + "\nBağlanılıyor…"); say(name);
        new Thread(() -> {
            String m;
            try {
                m = new Link(this, new Link.Listener() {
                    public void log(String s) { say(s); }
                    public void status(String s) { ui.post(() -> result.setText(name + "\n" + s)); }
                    public void progress(int v) {}
                }).probe(ad.getRemoteDevice(address));
            } catch (Exception e) { m = e.getMessage() == null ? e.toString() : e.getMessage(); say("HATA: " + m); } finally { Link.busy.set(false); }
            String r = m; ui.post(() -> result.setText(name + "\n" + r));
        }).start();
    }
    private void say(String s) { ui.post(() -> { log.append(s).append('\n'); logText.setText(log); }); }

    private int px(float v) { return Math.round(v * dp); }
    private LinearLayout.LayoutParams wide(int top) { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = px(top); return l; }
    private void box(TextView t) { GradientDrawable g = new GradientDrawable(); g.setColor(PANEL); g.setCornerRadius(px(16)); g.setStroke(px(1), LINE); t.setBackground(g); t.setPadding(px(16), px(15), px(16), px(15)); }
    private TextView text(String s, float sp, int col) { return text(s, sp, col, false); }
    private TextView text(String s, float sp, int col, boolean bold) { TextView t = new TextView(this); t.setText(s); t.setTextSize(sp); t.setTextColor(col); if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); return t; }
}
