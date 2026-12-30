package com.alikiyak.kadran.kr;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Kendi kadranını tasarla: öğeye dokun, sürükle; boyut, renk, yazı tipi, arka plan. Yönetici: Ali Kıyak */
public class Editor extends Activity {
    private static final int BG = 0xFF07070A, LINE = 0xFF33333D, INK = 0xFFF2F2F5, MUTE = 0xFFA6A6B2, ACC = 0xFF7A5CFF, PICK = 9;

    private Own own; private Wx.State wx;
    private String sel = "saat";
    private final List<String> past = new ArrayList<>();   // geri al
    private Map<String, RectF> boxes = new HashMap<>();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService drawer = Executors.newSingleThreadExecutor();
    private volatile int turn;
    private Stage stage; private LinearLayout tools; private Button undo; private TextView note;
    private float dp;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        own = Own.load(this, false); wx = Wx.load(this); past.add(own.json());
        if (!own.has(sel)) for (Own.El e : own.els) if (e.on) { sel = e.k; break; }
        LinearLayout all = box(); all.setBackgroundColor(BG); all.setFitsSystemWindows(true); all.setPadding(px(18), px(12), px(18), 0);
        LinearLayout top = new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(text("Kendi kadranım", 22, INK, true), new LinearLayout.LayoutParams(0, -2, 1));
        undo = button("Geri al", false); undo.setOnClickListener(v -> back()); top.addView(undo, new LinearLayout.LayoutParams(-2, px(46)));
        Button ok = button("Bitti", true); ok.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(-2, px(46)); ol.leftMargin = px(8); top.addView(ok, ol);
        all.addView(top);
        // kadran üstte sabit durur, araçlar altında kayar
        stage = new Stage();
        int d = Math.min(getResources().getDisplayMetrics().widthPixels - px(36), (int) (getResources().getDisplayMetrics().heightPixels * 0.42f));
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(d, d); sl.gravity = Gravity.CENTER_HORIZONTAL; sl.topMargin = px(10); all.addView(stage, sl);
        note = text("Öğeye dokun, parmağınla sürükle.", 13, MUTE, false); note.setGravity(Gravity.CENTER); all.addView(note, wide(8));
        ScrollView sv = new ScrollView(this); tools = box(); tools.setPadding(0, 0, 0, px(28)); sv.addView(tools);
        all.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(all);
        show(); redraw();
    }
    @Override protected void onPause() { super.onPause(); own.save(this); Wx.prefs(this).edit().putInt("face", Faces.OWN).apply(); }
    @Override protected void onDestroy() { super.onDestroy(); turn++; drawer.shutdownNow(); }

    // ---- değişiklikler

    /** Yalnız ekranı yeniler (sürüklerken) */
    private void redraw() {
        int t = ++turn;
        String s = own.json(); File f = own.photo;
        drawer.execute(() -> {
            if (t != turn) return;
            Map<String, RectF> m = new HashMap<>();
            Bitmap b = Faces.sketch(this, Own.parse(s, f), wx, Calendar.getInstance(), m);
            ui.post(() -> { boxes = m; stage.pic = b; stage.invalidate(); });
        });
    }
    /** Bitmiş değişiklik: geri alınabilir */
    private void done() {
        String s = own.json();
        if (!s.equals(past.get(past.size() - 1))) { past.add(s); if (past.size() > 40) past.remove(0); }
        own.save(this); redraw(); undo.setAlpha(past.size() > 1 ? 1 : 0.4f);
    }
    private void back() {
        if (past.size() < 2) return;
        past.remove(past.size() - 1); own = Own.parse(past.get(past.size() - 1), own.photo); own.save(this);
        if (!own.has(sel)) sel = ""; redraw(); show(); undo.setAlpha(past.size() > 1 ? 1 : 0.4f);
    }
    private void select(String k) { if (k.equals(sel)) return; sel = k; show(); stage.invalidate(); }

    // ---- araçlar

    private void show() {
        undo.setAlpha(past.size() > 1 ? 1 : 0.4f);
        // satırlar yeniden kurulurken kaydırıldıkları yerde kalsın
        Map<String, Integer> at = new HashMap<>();
        for (HorizontalScrollView h : strips) at.put((String) h.getTag(), h.getScrollX());
        strips.clear(); title = ""; tools.removeAllViews();
        head("Öğeler");
        LinearLayout r = strip();
        for (int i = 0; i < Own.KINDS.length; i++) {
            Own.El e = own.get(Own.KINDS[i]);
            TextView c = chip((e.on ? "" : "+ ") + Own.NAMES[i], e.k.equals(sel), e.on ? INK : MUTE);
            c.setOnClickListener(v -> { if (!e.on) { e.on = true; sel = e.k; done(); show(); } else select(e.k); });
            r.addView(c, gap());
        }
        if (!sel.isEmpty() && own.has(sel)) {
            Own.El e = own.get(sel);
            head(e.name());
            if (e.k.equals("yazi")) {
                EditText t = new EditText(this); t.setText(e.text); t.setTextColor(INK); t.setTextSize(17); t.setSingleLine(true); t.setHint("Yazını gir"); t.setHintTextColor(MUTE);
                t.setFilters(new InputFilter[]{new InputFilter.LengthFilter(28)});
                t.addTextChangedListener(new TextWatcher() {
                    public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                    public void onTextChanged(CharSequence s, int a, int b, int c) {}
                    public void afterTextChanged(Editable s) { e.text = s.toString(); done(); }
                });
                tools.addView(t, wide(2));
            }
            slider(e.k.equals("cizgi") ? "Uzunluk" : "Boyut", e.min(), e.max(), e.size, v -> e.size = v);
            if (!e.k.equals("hava")) { label(e.k.equals("ibre") ? "Akrep ve yelkovan rengi" : "Renk"); colors(e.color, c -> e.color = c); }
            if (e.k.equals("ibre")) { label("Saniye rengi"); colors(e.color2, c -> e.color2 = c); }
            if (e.written()) {
                label("Yazı tipi"); LinearLayout q = strip();
                for (int i = 0; i < Own.FONTS.length; i++) {
                    int k = i; TextView c = chip(Own.FONT_NAMES[i], e.font == i, INK); c.setTypeface(Typeface.createFromAsset(getAssets(), Own.FONTS[i]));
                    c.setOnClickListener(v -> { e.font = k; done(); show(); }); q.addView(c, gap());
                }
            }
            LinearLayout q = strip();
            if (e.k.equals("saat")) { TextView c = chip(e.tall ? "Yan yana yap" : "Alt alta yap", false, INK); c.setOnClickListener(v -> { e.tall = !e.tall; done(); show(); }); q.addView(c, gap()); }
            if (!e.fixed()) { TextView c = chip("Ortala", false, INK); c.setOnClickListener(v -> { e.x = 180; done(); }); q.addView(c, gap()); }
            TextView c = chip("Kaldır", false, 0xFFFF8A80); c.setOnClickListener(v -> { e.on = false; sel = ""; done(); show(); }); q.addView(c, gap());
        }
        head("Arka plan");
        LinearLayout g = strip();
        TextView ph = chip("Fotoğraf seç", own.ground == Own.PHOTO, INK);
        ph.setOnClickListener(v -> startActivityForResult(Intent.createChooser(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), "Fotoğraf seç"), PICK));
        g.addView(ph, gap());
        TextView sk = chip("Hava durumu gökyüzü", own.ground == Own.SKY, INK); sk.setOnClickListener(v -> { own.ground = Own.SKY; done(); show(); }); g.addView(sk, gap());
        LinearLayout w = strip();
        for (int i = 0; i < Own.GROUNDS.length; i++) { int k = i; int[] c = Own.GROUNDS[i]; w.addView(dot(c, own.ground == i, () -> { own.ground = k; done(); show(); }), dotSize()); }
        if (own.ground == Own.PHOTO) {
            slider("Yakınlaştır", 100, 400, Math.round(own.zoom * 100), v -> own.zoom = v / 100f);
            tools.addView(text("Fotoğrafı kaydırmak için kadranın boş yerinden sürükle.", 13, MUTE, false), wide(2));
        }
        slider("Karartma", 0, 80, own.dim, v -> own.dim = v);
        Button z = button("Baştan başla", false); z.setOnClickListener(v -> { File f = own.photo; own = new Own(); own.photo = f; sel = "saat"; done(); show(); }); tools.addView(z, wide(20));
        tools.post(() -> { for (HorizontalScrollView h : strips) { Integer x = at.get((String) h.getTag()); if (x != null) h.scrollTo(x, 0); } });
        tools.addView(text("Bitti'ye basınca tasarımın kaydedilir ve Kr sayfasında seçili gelir. Saate oradan gönderirsin.", 13, MUTE, false), wide(10));
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req != PICK || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri u = data.getData(); note.setText("Fotoğraf hazırlanıyor…");
        drawer.execute(() -> {
            String err = null;
            try { keep(u); } catch (Exception e) { err = "Bu fotoğraf açılamadı, başka bir tane dene."; }
            String m = err;
            ui.post(() -> {
                note.setText(m != null ? m : "Öğeye dokun, parmağınla sürükle.");
                if (m != null) return;
                own.ground = Own.PHOTO; own.zoom = 1; own.px = own.py = 0; done(); show();
            });
        });
    }
    /** Kısa kenarı 900 piksele indirir, yönünü düzeltir, uygulamanın içine kaydeder */
    private void keep(Uri u) throws Exception {
        BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true;
        try (InputStream in = getContentResolver().openInputStream(u)) { BitmapFactory.decodeStream(in, null, o); }
        int s = Math.min(o.outWidth, o.outHeight); if (s <= 0) throw new Exception("resim yok");
        o.inJustDecodeBounds = false; o.inSampleSize = Math.max(1, Integer.highestOneBit(Math.max(1, s / 900)));
        Bitmap b; try (InputStream in = getContentResolver().openInputStream(u)) { b = BitmapFactory.decodeStream(in, null, o); }
        int turn = 0;
        try (InputStream in = getContentResolver().openInputStream(u)) {
            int k = new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1); turn = k == 6 ? 90 : k == 3 ? 180 : k == 8 ? 270 : 0;
        } catch (Exception ignored) {}
        Matrix m = new Matrix(); float k = Math.min(1, 900f / Math.min(b.getWidth(), b.getHeight())); m.postScale(k, k); m.postRotate(turn);
        b = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
        File t = new File(getFilesDir(), "own.tmp");
        try (FileOutputStream f = new FileOutputStream(t)) { b.compress(Bitmap.CompressFormat.JPEG, 92, f); }
        if (!t.renameTo(own.photo)) throw new Exception("kaydedilemedi");
    }

    // ---- kadran: dokunma ve sürükleme

    private class Stage extends View {
        Bitmap pic; private float lx, ly, sx, sy; private String drag; private boolean moved, snap;
        private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG), line = Icons.stroke(ACC, 2);
        private final Path round = new Path();
        Stage() { super(Editor.this); setContentDescription("Kadran önizlemesi"); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), k = w / 360;
            round.reset(); round.addCircle(w / 2, w / 2, w / 2 - 1, Path.Direction.CW);
            c.save(); c.clipPath(round); c.drawColor(Color.BLACK); if (pic != null) c.drawBitmap(pic, null, new RectF(0, 0, w, w), p); c.restore();
            line.setStrokeWidth(px(1.5f)); line.setColor(LINE); c.drawCircle(w / 2, w / 2, w / 2 - px(1), line);
            RectF r = boxes.get(sel);
            line.setColor(ACC);
            if (r != null) c.drawRoundRect(new RectF(r.left * k - px(4), r.top * k - px(4), r.right * k + px(4), r.bottom * k + px(4)), px(8), px(8), line);
            if (snap) c.drawLine(w / 2, 0, w / 2, w, line);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            float k = 360f / getWidth(), x = e.getX() * k, y = e.getY() * k;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: {
                    drag = null; moved = false; float best = 1e9f;
                    for (Map.Entry<String, RectF> m : boxes.entrySet()) {
                        RectF r = new RectF(m.getValue()); r.inset(-10, -10);
                        float a = r.width() * r.height();
                        if (r.contains(x, y) && a < best) { best = a; drag = m.getKey(); }
                    }
                    if (drag != null) { select(drag); RectF r = boxes.get(drag); Own.El el = own.get(drag); el.x = r.centerX(); el.y = r.centerY(); sx = el.x - x; sy = el.y - y; }
                    lx = x; ly = y;
                    return true;
                }
                case MotionEvent.ACTION_MOVE:
                    if (!moved && Math.hypot(x - lx, y - ly) < 5) return true;
                    moved = true;
                    if (drag != null) {
                        Own.El el = own.get(drag); el.x = Math.max(0, Math.min(360, x + sx)); el.y = Math.max(0, Math.min(360, y + sy));
                        snap = Math.abs(el.x - 180) < 5; if (snap) el.x = 180;
                    } else if (own.ground == Own.PHOTO) { own.px += x - lx; own.py += y - ly; lx = x; ly = y; }
                    redraw(); return true;
                case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                    snap = false; if (moved) done(); else performClick(); invalidate(); return true;
            }
            return true;
        }
        @Override public boolean performClick() { return super.performClick(); }
    }

    // ---- küçük parçalar

    private interface Num { void set(int v); }
    private void slider(String t, int min, int max, int val, Num n) {
        LinearLayout r = new LinearLayout(this); r.setGravity(Gravity.CENTER_VERTICAL);
        r.addView(text(t, 15, INK, false), new LinearLayout.LayoutParams(px(96), -2));
        SeekBar s = new SeekBar(this); s.setMax(max - min); s.setProgress(Math.max(0, Math.min(max, val) - min)); s.setContentDescription(t);
        s.setProgressTintList(ColorStateList.valueOf(ACC)); s.setThumbTintList(ColorStateList.valueOf(Color.WHITE)); s.setPadding(px(14), px(12), px(14), px(12));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int v, boolean user) { if (user) { n.set(min + v); redraw(); } }
            public void onStartTrackingTouch(SeekBar b) {}
            public void onStopTrackingTouch(SeekBar b) { done(); }
        });
        r.addView(s, new LinearLayout.LayoutParams(0, -2, 1)); tools.addView(r, wide(6));
    }
    private void colors(int cur, Num n) { LinearLayout r = strip(); for (int c : Own.COLORS) r.addView(dot(new int[]{c}, c == cur, () -> { n.set(c); done(); show(); }), dotSize()); }
    private View dot(int[] c, boolean on, Runnable go) {
        GradientDrawable in = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{c[0], c[c.length - 1]}); in.setShape(GradientDrawable.OVAL); in.setStroke(px(on ? 3 : 1), on ? (c[0] == Color.WHITE ? ACC : Color.WHITE) : 0xFF555560);
        View v = new View(this); v.setBackground(in); v.setOnClickListener(x -> go.run()); return v;
    }
    private LinearLayout.LayoutParams dotSize() { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(42), px(42)); l.rightMargin = px(10); return l; }
    private LinearLayout.LayoutParams gap() { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, px(46)); l.rightMargin = px(8); return l; }
    private final List<HorizontalScrollView> strips = new ArrayList<>(); private String title = "";
    private LinearLayout strip() { HorizontalScrollView h = new HorizontalScrollView(this); h.setTag(title + strips.size()); strips.add(h); h.setHorizontalScrollBarEnabled(false); LinearLayout r = new LinearLayout(this); h.addView(r); tools.addView(h, wide(8)); return r; }
    private TextView chip(String t, boolean on, int col) {
        TextView c = text(t, 15, col, false); c.setGravity(Gravity.CENTER); c.setPadding(px(16), 0, px(16), 0);
        GradientDrawable g = new GradientDrawable(); g.setCornerRadius(px(23)); g.setColor(on ? 0xFF3A2D78 : 0xFF1C1C23); g.setStroke(px(1), on ? ACC : LINE); c.setBackground(g); return c;
    }
    private void head(String t) { title = t; tools.addView(text(t, 16, INK, true), wide(20)); }
    private void label(String t) { tools.addView(text(t, 14, MUTE, false), wide(10)); }
    private int px(float v) { return Math.round(v * dp); }
    private LinearLayout box() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout.LayoutParams wide(int top) { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = px(top); return l; }
    private TextView text(String s, float sp, int col, boolean bold) { TextView t = new TextView(this); t.setText(s); t.setTextSize(sp); t.setTextColor(col); if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); return t; }
    private Button button(String t, boolean main) {
        Button b = new Button(this); b.setText(t); b.setAllCaps(false); b.setTextColor(main ? Color.WHITE : INK); b.setTextSize(15); b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); b.setStateListAnimator(null);
        b.setMinWidth(0); b.setMinimumWidth(0); b.setPadding(px(16), 0, px(16), 0); GradientDrawable g = new GradientDrawable(); g.setColor(main ? 0xFF6A48F0 : 0xFF292933); g.setCornerRadius(px(15)); b.setBackground(g); return b;
    }
}
