package com.alikiyak.kadran;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

/** Kadran görsellerini çizer. Design: Ali Kıyak */
public class FaceRenderer {

    public static final int W = FaceBuilder.W, H = FaceBuilder.H;

    public static final String[] STYLES = {"Sıvı kenar", "Aurora", "Halkalar", "Saf siyah", "Fotoğrafım"};
    public static final String[] COLOR_NAMES = {"Mor", "Mavi", "Turuncu", "Yeşil", "Pembe", "Buz"};
    public static final int[][] COLORS = {
            {139, 107, 255}, {60, 140, 255}, {255, 120, 40}, {40, 220, 150}, {255, 70, 160}, {200, 220, 255}};
    public static final String[] FONTS = {"Dar kalın", "Kalın", "Yarı kalın", "İnce", "Dijital", "Klasik"};
    static final String[] FONT_FILES = {"Anton-Regular.ttf", "ArchivoBlack-Regular.ttf", "FiraSans-SemiBold.ttf", "FiraSans-ExtraLight.ttf", "AnonymousPro-Bold.ttf", "CrimsonText-Bold.ttf"};
    static android.content.res.AssetManager assets;
    public static void init(android.content.res.AssetManager a) { assets = a; }
    public static final String[] FILLS = {"Gümüş", "Beyaz", "Renkli"};
    public static final String[] POSITIONS = {"Üstte", "Ortada", "Altta"};

    public static class Design {
        public int style = 0, color = 0, font = 0, fill = 0, position = 0;
        public int size = 150;   // rakam yüksekliği (px)
        public int glow = 70;    // ışık gücü 0..100
        public Bitmap photo;
    }

    public static class Digits {
        public Bitmap[] d = new Bitmap[10];
        public Bitmap colon;
        public int dw, dh, cw, x0, y;
        public int hourX() { return x0; }
        public int colonX() { return x0 + 2 * dw; }
        public int minuteX() { return x0 + 2 * dw + cw; }
    }

    static int accent(Design s, int a) { int[] c = COLORS[s.color]; return Color.argb(a, c[0], c[1], c[2]); }

    // ---------------- arka plan ----------------
    public static Bitmap background(Design s) {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(Color.BLACK);
        float k = s.glow / 100f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        switch (s.style) {
            case 0: liquid(c, s, k, p); break;
            case 1:
                blob(c, 60, H * 0.95f, 300, accent(s, (int) (230 * k)));
                blob(c, W - 30, H * 0.85f, 260, mix(s, 0.5f, (int) (160 * k)));
                blob(c, W / 2f, H, 220, accent(s, (int) (120 * k)));
                break;
            case 2: rings(c, s, k, p); break;
            case 4:
                if (s.photo != null) {
                    Bitmap ph = s.photo;
                    float sc = Math.max((float) W / ph.getWidth(), (float) H / ph.getHeight());
                    float w = ph.getWidth() * sc, h = ph.getHeight() * sc;
                    c.drawBitmap(ph, null, new RectF((W - w) / 2, (H - h) / 2, (W + w) / 2, (H + h) / 2), new Paint(Paint.FILTER_BITMAP_FLAG));
                    c.drawColor(Color.argb((int) (255 * (1 - k) * 0.9f), 0, 0, 0));
                }
                break;
            default: break;
        }
        return b;
    }

    static int mix(Design s, float t, int a) {
        int[] c = COLORS[s.color];
        return Color.argb(a, (int) (c[0] + (255 - c[0]) * t), (int) (c[1] + (170 - c[1]) * t), (int) (c[2] + (90 - c[2]) * t));
    }

    static void blob(Canvas c, float x, float y, float r, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new RadialGradient(x, y, r, color, color & 0x00ffffff, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, p);
    }

    static void liquid(Canvas c, Design s, float k, Paint p) {
        blob(c, W / 2f, H * 0.80f, 200, accent(s, (int) (120 * k)));
        blob(c, W / 2f, H * 0.18f, 150, accent(s, (int) (60 * k)));
        float e = 16, R = 58;
        for (int i = 0; i < 3; i++) {
            Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
            st.setStyle(Paint.Style.STROKE);
            st.setStrokeWidth(e * (1.4f - i * 0.4f));
            st.setMaskFilter(new BlurMaskFilter(e * (1.6f - i * 0.5f), BlurMaskFilter.Blur.NORMAL));
            int strong = accent(s, (int) (255 * k)), weak = accent(s, (int) (25 * k));
            st.setShader(new LinearGradient(0, 0, 0, H,
                    new int[]{strong, weak, accent(s, 0), weak, strong},
                    new float[]{0f, 0.2f, 0.5f, 0.8f, 1f}, Shader.TileMode.CLAMP));
            float in = e * 0.5f + i * 2;
            c.drawRoundRect(new RectF(in, in, W - in, H - in), R - i * 2, R - i * 2, st);
        }
        Paint hl = new Paint(Paint.ANTI_ALIAS_FLAG);
        hl.setStyle(Paint.Style.STROKE); hl.setStrokeCap(Paint.Cap.ROUND); hl.setStrokeWidth(3);
        hl.setColor(Color.argb((int) (200 * k), 255, 255, 255));
        hl.setMaskFilter(new BlurMaskFilter(2, BlurMaskFilter.Blur.NORMAL));
        c.drawLine(W * 0.32f, e * 0.8f, W * 0.72f, e * 0.8f, hl);
        c.drawLine(W * 0.24f, H - e * 0.8f, W * 0.6f, H - e * 0.8f, hl);
        hl.setColor(mix(s, 0.6f, (int) (220 * k)));
        c.drawArc(new RectF(e * 0.6f, e * 0.6f, 2 * R, 2 * R), 190, 60, false, hl);
        c.drawArc(new RectF(W - 2 * R, H - 2 * R, W - e * 0.6f, H - e * 0.6f), 10, 60, false, hl);
        Paint v = new Paint(Paint.ANTI_ALIAS_FLAG);
        v.setShader(new RadialGradient(W / 2f, H * 0.48f, 230, new int[]{0xD8000000, 0x00000000}, new float[]{0.15f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, v);
    }

    static void rings(Canvas c, Design s, float k, Paint p) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(3);
        for (int i = 0; i < 9; i++) {
            float r = 60 + i * 24;
            p.setColor(i % 2 == 0 ? accent(s, (int) (255 * k * (1 - i / 12f))) : mix(s, 0.5f, (int) (230 * k * (1 - i / 12f))));
            p.setMaskFilter(new BlurMaskFilter(3, BlurMaskFilter.Blur.SOLID));
            float st = i * 40;
            c.drawArc(new RectF(W / 2f - r, H * 0.62f - r, W / 2f + r, H * 0.62f + r), st, 110 + i * 18, false, p);
        }
    }

    // ---------------- rakamlar ----------------
    static Typeface typeface(int f) {
        // Telefonun sistem yazı tipinden bağımsız olsun diye yazı tipleri uygulamanın içinde
        if (assets != null && f >= 0 && f < FONT_FILES.length) {
            try { return Typeface.createFromAsset(assets, "fonts/" + FONT_FILES[f]); } catch (Exception ignored) {}
        }
        return Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD);
    }

    public static Digits digits(Design s) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTypeface(typeface(s.font));
        int dh = s.size;
        p.setTextSize(100);
        Rect zb = new Rect();
        p.getTextBounds("0", 0, 1, zb);
        float ts = 100f * dh * 0.92f / zb.height();
        Digits r = new Digits();
        for (int pass = 0; pass < 6; pass++) {
            p.setTextSize(ts);
            float mw = 0;
            for (int i = 0; i < 10; i++) mw = Math.max(mw, p.measureText(String.valueOf(i)));
            r.dw = (int) Math.ceil(mw) + 4;
            r.cw = (int) Math.ceil(p.measureText(":")) + 10;
            if (4 * r.dw + r.cw <= W - 16) break;
            ts *= (W - 16f) / (4 * r.dw + r.cw);
        }
        p.getTextBounds("0", 0, 1, zb);
        r.dh = Math.min(dh, Math.max(zb.height() + 8, 20));
        float base = (r.dh + zb.height()) / 2f;
        Shader sh;
        int[] a = COLORS[s.color];
        if (s.fill == 0) {
            int light = Color.rgb(Math.min(255, 150 + a[0] / 3), Math.min(255, 150 + a[1] / 3), Math.min(255, 150 + a[2] / 3));
            sh = new LinearGradient(0, 0, 0, r.dh, Color.WHITE, light, Shader.TileMode.CLAMP);
            p.setShader(sh);
        } else if (s.fill == 1) p.setColor(Color.WHITE);
        else p.setColor(Color.rgb(a[0], a[1], a[2]));
        for (int i = 0; i < 10; i++) {
            Bitmap b = Bitmap.createBitmap(r.dw, r.dh, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            String t = String.valueOf(i);
            c.drawText(t, (r.dw - p.measureText(t)) / 2f, base, p);
            r.d[i] = b;
        }
        r.colon = Bitmap.createBitmap(r.cw, r.dh, Bitmap.Config.ARGB_8888);
        new Canvas(r.colon).drawText(":", (r.cw - p.measureText(":")) / 2f, base - r.dh * 0.04f, p);
        r.x0 = (W - (4 * r.dw + r.cw)) / 2;
        if (s.position == 0) r.y = 44;
        else if (s.position == 1) r.y = (H - r.dh) / 2;
        else r.y = H - r.dh - 56;
        return r;
    }

    /** Saatin göstereceği hâli (önizleme için) */
    public static Bitmap compose(Bitmap bg, Digits d, int hh, int mm) {
        Bitmap b = bg.copy(Bitmap.Config.ARGB_8888, true);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        c.drawBitmap(d.d[hh / 10], d.hourX(), d.y, p);
        c.drawBitmap(d.d[hh % 10], d.hourX() + d.dw, d.y, p);
        c.drawBitmap(d.colon, d.colonX(), d.y, p);
        c.drawBitmap(d.d[mm / 10], d.minuteX(), d.y, p);
        c.drawBitmap(d.d[mm % 10], d.minuteX() + d.dw, d.y, p);
        return b;
    }

    static FaceBuilder.Img img(Bitmap b, boolean alpha) {
        int[] px = new int[b.getWidth() * b.getHeight()];
        b.getPixels(px, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
        return new FaceBuilder.Img(b.getWidth(), b.getHeight(), px, alpha);
    }

    /** Saate gönderilecek kadran dosyası */
    public static byte[] buildFile(Design s, int hh, int mm) {
        Bitmap bg = background(s);
        Digits d = digits(s);
        FaceBuilder fb = new FaceBuilder();
        fb.setFaceNumber(901);
        Bitmap full = compose(bg, d, hh, mm);
        fb.setPreview(img(Bitmap.createScaledBitmap(full, FaceBuilder.PW, FaceBuilder.PH, true), false));
        int bgId = fb.addImage(img(bg, false));
        int[] ids = new int[10];
        for (int i = 0; i < 10; i++) ids[i] = fb.addImage(img(d.d[i], true));
        int colon = fb.addImage(img(d.colon, true));
        fb.addStatic(bgId, 0, 0);
        fb.addNumber(ids, d.hourX(), d.y, FaceBuilder.TYPE_HOUR, d.dw, d.dh);
        fb.addStatic(colon, d.colonX(), d.y);
        fb.addNumber(ids, d.minuteX(), d.y, FaceBuilder.TYPE_MINUTE, d.dw, d.dh);
        return fb.build();
    }
}
