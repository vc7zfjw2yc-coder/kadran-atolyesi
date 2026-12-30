package com.alikiyak.kadran.kr;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.alikiyak.kadran.FaceRenderer;

import java.util.Calendar;

/** Açılış: KS Pro ya da Kr. İkisinin kodu, ayarları ve bağlantısı ayrıdır. Yönetici: Ali Kıyak */
public class Home extends Activity {
    private static final int BG = 0xFF07070A, PANEL = 0xFF17171D, LINE = 0xFF33333D, INK = 0xFFF2F2F5, MUTE = 0xFFA6A6B2;
    private float dp;
    private Class<?> next;
    private ImageView ks, kr;
    private TextView note;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        ScrollView sv = new ScrollView(this); sv.setBackgroundColor(BG); sv.setFitsSystemWindows(true);
        LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL); col.setPadding(px(18), px(20), px(18), px(28)); sv.addView(col);
        col.addView(text("Kadran Atölyesi", 29, INK, true));
        col.addView(text("Hangi saate kadran göndereceksin?", 16, MUTE, false));
        ks = new ImageView(this); kr = new ImageView(this);
        col.addView(card(ks, false, "KS Pro", "Dikdörtgen saat: 12 şablon, renk, fotoğraf, rehber, bildirim", com.alikiyak.kadran.MainActivity.class));
        col.addView(card(kr, true, "Kr", "Yuvarlak saat: Turuncu saniye, Hava ve kendi tasarımın", MainActivity.class));
        TextView other = text("Başka saat tanı (QCY gibi)", 16, INK, true); other.setGravity(Gravity.CENTER); other.setPadding(px(16), px(16), px(16), px(16));
        GradientDrawable og = new GradientDrawable(); og.setColor(0xFF22222B); og.setCornerRadius(px(18)); other.setBackground(og);
        LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(-1, -2); ol.topMargin = px(18); other.setOnClickListener(v -> open(Probe.class)); col.addView(other, ol);
        note = text("", 15, 0xFFFFC04D, false); note.setPadding(0, px(14), 0, 0); col.addView(note);
        TextView by = text("Yönetici: Ali Kıyak", 13, MUTE, false); by.setGravity(Gravity.CENTER); by.setPadding(0, px(26), 0, 0); col.addView(by);
        setContentView(sv);
    }

    @Override protected void onResume() {
        super.onResume();
        new Thread(() -> {
            Bitmap r = Faces.make(this, Wx.prefs(this).getInt("face", Faces.ORANGE), Wx.load(this), Calendar.getInstance()).preview;
            runOnUiThread(() -> kr.setImageBitmap(r));
        }).start();
        FaceRenderer.init(getAssets());
        ks.setImageBitmap(FaceRenderer.compose(FaceRenderer.layout(new FaceRenderer.Design())));
    }

    private View card(ImageView pic, boolean round, String name, String info, Class<?> to) {
        LinearLayout c = new LinearLayout(this); c.setGravity(Gravity.CENTER_VERTICAL); c.setPadding(px(16), px(16), px(16), px(16));
        GradientDrawable g = new GradientDrawable(); g.setColor(PANEL); g.setCornerRadius(px(22)); g.setStroke(px(1.5f), LINE); c.setBackground(g);
        int w = px(116), h = round ? w : w * 502 / 410;
        pic.setScaleType(ImageView.ScaleType.FIT_XY); pic.setBackgroundColor(Color.BLACK); pic.setContentDescription(name);
        pic.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), round ? v.getWidth() / 2f : px(24)); } });
        pic.setClipToOutline(true);
        c.addView(pic, new LinearLayout.LayoutParams(w, h));
        LinearLayout t = new LinearLayout(this); t.setOrientation(LinearLayout.VERTICAL); t.setPadding(px(18), 0, 0, 0);
        t.addView(text(name, 24, INK, true)); t.addView(text(info, 15, MUTE, false));
        c.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        c.setOnClickListener(v -> open(to));
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = px(18); c.setLayoutParams(l);
        return c;
    }

    /** Bluetooth izni olmadan saat sayfaları açılmaz (KS Pro bölümü eşleşmiş saatleri okur) */
    private void open(Class<?> to) {
        next = to;
        if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN}, 1);
        else go();
    }
    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        if (Build.VERSION.SDK_INT < 31 || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) go();
        else note.setText("Saate bağlanmak için Bluetooth izni gerekiyor. İzin penceresi açılmıyorsa Ayarlar › Uygulamalar › Kadran Atölyesi › İzinler'den \"Yakındaki cihazlar\"a izin ver.");
    }
    private void go() { note.setText(""); if (next != null) startActivity(new Intent(this, next)); next = null; }

    private int px(float v) { return Math.round(v * dp); }
    private TextView text(String s, float sp, int col, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(sp); t.setTextColor(col); t.setLineSpacing(0, 1.12f);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }
}
