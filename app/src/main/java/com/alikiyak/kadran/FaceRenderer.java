package com.alikiyak.kadran;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Random;

/** Kadran görsellerini ve yerleşimini üretir. Design: Ali Kıyak */
public class FaceRenderer {

    public static final int W = FaceBuilder.W, H = FaceBuilder.H;

    public static final String[] STYLES = {"Sıvı kenar", "Aurora", "Halkalar", "Gradyan", "Neon", "Yıldızlı", "Saf siyah", "Fotoğrafım"};
    public static final int STYLE_PHOTO = 7;
    public static final String[] COLOR_NAMES = {"Mor", "Mavi", "Turuncu", "Yeşil", "Pembe", "Buz", "Kırmızı", "Altın"};
    public static final int[][] COLORS = {
            {139, 107, 255}, {60, 140, 255}, {255, 120, 40}, {40, 220, 150}, {255, 70, 160}, {200, 220, 255},
            {235, 50, 60}, {230, 185, 80}};
    public static final String[] FONTS = {"Dar kalın", "Kalın", "Yarı kalın", "İnce", "Dijital", "Klasik"};
    static final String[] FONT_FILES = {"Anton-Regular.ttf", "ArchivoBlack-Regular.ttf", "FiraSans-SemiBold.ttf",
            "FiraSans-ExtraLight.ttf", "AnonymousPro-Bold.ttf", "CrimsonText-Bold.ttf"};
    public static final String[] FILLS = {"Gümüş", "Beyaz", "Renkli", "İki ton"};
    public static final String[] POSITIONS = {"Üstte", "Ortada", "Altta"};
    public static final String[] TEMPLATES = {"Klasik", "Modüler", "Dev rakam", "Halka", "Minimal",
            "Analog", "Analog spor", "Karma", "Gradyan rakam", "Hava durumu", "Gökyüzü", "Süper Hava"};

    static final String[] DAYS = {"PZT", "SAL", "ÇAR", "PER", "CUM", "CMT", "PAZ"};
    static final String[] MONTHS = {"OCA", "ŞUB", "MAR", "NİS", "MAY", "HAZ", "TEM", "AĞU", "EYL", "EKİ", "KAS", "ARA"};

    static android.content.res.AssetManager assets;
    public static void init(android.content.res.AssetManager a) { assets = a; }

    public static class Design {
        public int style = 0, color = 0, font = 0, fill = 0, position = 0, template = 0;
        public int size = 150;   // rakam yüksekliği (px)
        public int glow = 70;    // ışık gücü 0..100
        public boolean date = true, steps = true, heart = true, battery = true;
        public Bitmap photo;
    }

    // ---------------- yerleşim modeli ----------------
    /** Saatin çizeceği bir öğe; önizleme ve dosya aynı modelden üretilir */
    public static class Item {
        int kind;          // 4 sabit, 5 liste, 6 sayı, 8 ibre
        Bitmap minus;      // sayı: eksi işareti (sıcaklık)
        int px, py;        // ibre: resim içindeki dönme noktası (x, y = ekran merkezi)
        Bitmap[] imgs;     // sabit: 1 resim, liste: her değer için, sayı: 0..9
        int x, y, type, align, dw, dh;
        int sample;        // önizlemede gösterilecek değer
        boolean pad2;      // önizlemede iki haneli göster (saat/dakika)
    }

    public static class Layout {
        public Bitmap bg;
        public final List<Item> items = new ArrayList<>();
    }

    static int accent(Design s, int a) { int[] c = COLORS[s.color]; return Color.argb(a, c[0], c[1], c[2]); }

    static int mix(Design s, float t, int a) {
        int[] c = COLORS[s.color];
        return Color.argb(a, (int) (c[0] + (255 - c[0]) * t), (int) (c[1] + (170 - c[1]) * t), (int) (c[2] + (90 - c[2]) * t));
    }

    static Typeface typeface(int f) {
        // Telefonun sistem yazı tipinden bağımsız olsun diye yazı tipleri uygulamanın içinde
        if (assets != null && f >= 0 && f < FONT_FILES.length) {
            try { return Typeface.createFromAsset(assets, "fonts/" + FONT_FILES[f]); } catch (Exception ignored) {}
        }
        return Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD);
    }

    // ---------------- arka plan ----------------
    public static Bitmap background(Design s) {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(Color.BLACK);
        float k = s.glow / 100f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        switch (s.style) {
            case 0: liquid(c, s, k); break;
            case 1:
                blob(c, 60, H * 0.95f, 300, accent(s, (int) (230 * k)));
                blob(c, W - 30, H * 0.85f, 260, mix(s, 0.5f, (int) (160 * k)));
                blob(c, W / 2f, H, 220, accent(s, (int) (120 * k)));
                break;
            case 2: rings(c, s, k, p); break;
            case 3: {
                int[] a = COLORS[s.color];
                Paint g = new Paint();
                g.setShader(new LinearGradient(0, 0, W * 0.3f, H, new int[]{
                        Color.rgb((int) (a[0] * 0.55f * k), (int) (a[1] * 0.55f * k), (int) (a[2] * 0.55f * k)),
                        Color.rgb((int) (a[0] * 0.18f), (int) (a[1] * 0.18f), (int) (a[2] * 0.18f)),
                        Color.BLACK}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, W, H, g);
                break;
            }
            case 4: neon(c, s, k); break;
            case 5: stars(c, s, k); break;
            case STYLE_PHOTO:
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

    static void blob(Canvas c, float x, float y, float r, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new RadialGradient(x, y, r, color, color & 0x00ffffff, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, p);
    }

    static void liquid(Canvas c, Design s, float k) {
        blob(c, W / 2f, H * 0.80f, 210, accent(s, (int) (100 * k)));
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

    static void neon(Canvas c, Design s, float k) {
        Random r = new Random(4);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 12; i++) {
            float x0 = r.nextInt(W + 200) - 200;
            p.setStrokeWidth(1 + r.nextInt(3));
            int col = i % 3 == 0 ? mix(s, 0.6f, 255) : accent(s, 255);
            p.setShader(new LinearGradient(x0, H, x0 + 330, H - 420,
                    new int[]{Color.argb((int) (255 * k), Color.red(col), Color.green(col), Color.blue(col)), 0x00000000},
                    null, Shader.TileMode.CLAMP));
            p.setMaskFilter(new BlurMaskFilter(2, BlurMaskFilter.Blur.SOLID));
            c.drawLine(x0, H + 10, x0 + 330, H - 420, p);
        }
    }

    static void stars(Canvas c, Design s, float k) {
        blob(c, W * 0.75f, H * 0.2f, 320, accent(s, (int) (70 * k)));
        Random r = new Random(7);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < 220; i++) {
            int b = 90 + r.nextInt(166);
            p.setColor(Color.argb((int) (b * (0.4f + 0.6f * k)), 255, 255, 255));
            float rad = 0.6f + r.nextFloat() * 1.1f;
            c.drawCircle(r.nextFloat() * W, r.nextFloat() * H, rad, p);
        }
    }

    // ---------------- rakam ve yazı resimleri ----------------
    static Paint textPaint(int font) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTypeface(typeface(font));
        return p;
    }

    /** Eşit genişlikte 10 rakam resmi; outWH'ye genişlik ve yükseklik yazılır */
    static Bitmap[] digitSet(Paint p, float textSize, int[] outWH, int colorTop, int colorBottom) {
        p.setTextSize(textSize);
        Rect zb = new Rect();
        p.getTextBounds("0", 0, 1, zb);
        float mw = 0;
        for (int i = 0; i < 10; i++) mw = Math.max(mw, p.measureText(String.valueOf(i)));
        int dw = (int) Math.ceil(mw) + 4, dh = zb.height() + 8;
        float base = (dh + zb.height()) / 2f;
        p.setShader(new LinearGradient(0, 0, 0, dh, colorTop, colorBottom, Shader.TileMode.CLAMP));
        Bitmap[] out = new Bitmap[10];
        for (int i = 0; i < 10; i++) {
            Bitmap b = Bitmap.createBitmap(dw, dh, Bitmap.Config.ARGB_8888);
            String t = String.valueOf(i);
            new Canvas(b).drawText(t, (dw - p.measureText(t)) / 2f, base, p);
            out[i] = b;
        }
        p.setShader(null);
        outWH[0] = dw; outWH[1] = dh;
        return out;
    }

    /** Aynı boyutta yazı resimleri (gün ve ay adları) */
    static Bitmap[] wordSet(Paint p, String[] words, float textSize, int color, int[] outWH) {
        p.setTextSize(textSize);
        Rect b = new Rect();
        p.getTextBounds("ÇĞİŞÜAĞ", 0, 7, b);
        float mw = 0;
        for (String w : words) mw = Math.max(mw, p.measureText(w));
        int ww = (int) Math.ceil(mw) + 6, wh = b.height() + 8;
        float base = 4 - b.top;
        p.setColor(color);
        Bitmap[] out = new Bitmap[words.length];
        for (int i = 0; i < words.length; i++) {
            Bitmap bm = Bitmap.createBitmap(ww, wh, Bitmap.Config.ARGB_8888);
            new Canvas(bm).drawText(words[i], (ww - p.measureText(words[i])) / 2f, base, p);
            out[i] = bm;
        }
        outWH[0] = ww; outWH[1] = wh;
        return out;
    }

    static Bitmap icon(int which, int size, int color) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        float s = size;
        if (which == 0) { // adım: iki ayak izi
            c.drawOval(new RectF(s * 0.12f, s * 0.30f, s * 0.42f, s * 0.78f), p);
            c.drawOval(new RectF(s * 0.16f, s * 0.80f, s * 0.38f, s * 0.98f), p);
            c.drawOval(new RectF(s * 0.56f, s * 0.04f, s * 0.86f, s * 0.52f), p);
            c.drawOval(new RectF(s * 0.60f, s * 0.54f, s * 0.82f, s * 0.72f), p);
        } else if (which == 1) { // kalp
            Path h = new Path();
            h.moveTo(s * 0.5f, s * 0.92f);
            h.cubicTo(s * -0.15f, s * 0.45f, s * 0.18f, s * -0.1f, s * 0.5f, s * 0.28f);
            h.cubicTo(s * 0.82f, s * -0.1f, s * 1.15f, s * 0.45f, s * 0.5f, s * 0.92f);
            c.drawPath(h, p);
        } else if (which == 3) { // kalori: alev
            Path f = new Path();
            f.moveTo(s * 0.5f, s * 0.04f);
            f.cubicTo(s * 0.95f, s * 0.42f, s * 0.86f, s * 0.96f, s * 0.5f, s * 0.96f);
            f.cubicTo(s * 0.14f, s * 0.96f, s * 0.05f, s * 0.55f, s * 0.36f, s * 0.30f);
            f.cubicTo(s * 0.38f, s * 0.48f, s * 0.46f, s * 0.52f, s * 0.5f, s * 0.04f);
            c.drawPath(f, p);
        } else { // pil
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(s * 0.09f);
            c.drawRoundRect(new RectF(s * 0.06f, s * 0.26f, s * 0.86f, s * 0.74f), s * 0.1f, s * 0.1f, p);
            p.setStyle(Paint.Style.FILL);
            c.drawRect(s * 0.86f, s * 0.40f, s * 0.97f, s * 0.60f, p);
            c.drawRect(s * 0.16f, s * 0.36f, s * 0.62f, s * 0.64f, p);
        }
        return b;
    }

    static Bitmap textImage(Paint p, String t, float size, int color) {
        p.setTextSize(size);
        p.setColor(color);
        Rect b = new Rect();
        p.getTextBounds(t, 0, t.length(), b);
        int w = (int) Math.ceil(p.measureText(t)) + 4, h = b.height() + 6;
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        new Canvas(bm).drawText(t, 2, 3 - b.top, p);
        return bm;
    }

    // ---------------- yerleşim ----------------
    public static Layout layout(Design s) {
        switch (s.template) {
            case 1: return Templates.modular(s);
            case 2: return Templates.giant(s);
            case 3: return Templates.rings(s);
            case 4: return Templates.minimal(s);
            case 5: return Analog.classic(s);
            case 6: return Analog.sport(s);
            case 7: return Analog.hybrid(s);
            case 8: return Templates.gradient(s);
            case 9: return Weather.layout(s);
            case 10: return Weather.sky(s);
            case 11: return Weather.superWx(s);
            default: break;
        }
        Layout L = new Layout();
        L.bg = background(s);
        int[] a = COLORS[s.color];
        int acc = Color.rgb(a[0], a[1], a[2]);
        int light = Color.rgb(Math.min(255, 150 + a[0] / 3), Math.min(255, 150 + a[1] / 3), Math.min(255, 150 + a[2] / 3));

        // saat rakamları
        Paint p = textPaint(s.font);
        p.setTextSize(100);
        Rect zb = new Rect();
        p.getTextBounds("0", 0, 1, zb);
        float ts = 100f * s.size * 0.92f / zb.height();
        for (int pass = 0; pass < 6; pass++) {
            p.setTextSize(ts);
            float mw = 0;
            for (int i = 0; i < 10; i++) mw = Math.max(mw, p.measureText(String.valueOf(i)));
            int dw = (int) Math.ceil(mw) + 4, cw = (int) Math.ceil(p.measureText(":")) + 10;
            if (4 * dw + cw <= W - 16) break;
            ts *= (W - 16f) / (4 * dw + cw);
        }
        int top, bottom, top2, bottom2;
        if (s.fill == 0) { top = Color.WHITE; bottom = light; }
        else if (s.fill == 2) { top = acc; bottom = acc; }
        else { top = Color.WHITE; bottom = Color.WHITE; }
        if (s.fill == 3) { top2 = acc; bottom2 = acc; } else { top2 = top; bottom2 = bottom; }
        int[] wh = new int[2];
        Bitmap[] hd = digitSet(p, ts, wh, top, bottom);
        int dw = wh[0], dh = wh[1];
        Bitmap[] md = s.fill == 3 ? digitSet(p, ts, new int[2], top2, bottom2) : hd;
        p.setTextSize(ts);
        int cw = (int) Math.ceil(p.measureText(":")) + 10;
        Bitmap colon = Bitmap.createBitmap(cw, dh, Bitmap.Config.ARGB_8888);
        p.getTextBounds("0", 0, 1, zb);
        p.setShader(new LinearGradient(0, 0, 0, dh, top, bottom, Shader.TileMode.CLAMP));
        new Canvas(colon).drawText(":", (cw - p.measureText(":")) / 2f, (dh + zb.height()) / 2f - dh * 0.04f, p);
        p.setShader(null);

        // dikey düzen: saat bloğu + tarih satırı + bilgi satırı
        boolean info = s.steps || s.heart || s.battery;
        int dateH = 44, infoH = 76, gap = 14;
        int cy, dateY, infoY;
        if (s.position == 0) {
            cy = 40; dateY = cy + dh + gap; infoY = H - infoH - 34;
        } else if (s.position == 1) {
            cy = (H - dh) / 2; dateY = cy - dateH - gap; infoY = cy + dh + gap + 6;
        } else {
            cy = H - dh - 44; dateY = cy - dateH - gap; infoY = 40;
        }
        int x0 = (W - (4 * dw + cw)) / 2;
        Calendar now = Calendar.getInstance();
        add(L, 6, hd, x0, cy, FaceBuilder.TYPE_HOUR, 0, dw, dh, now.get(Calendar.HOUR_OF_DAY), true);
        add(L, 4, new Bitmap[]{colon}, x0 + 2 * dw, cy, 0, 0, 0, 0, 0, false);
        add(L, 6, md, x0 + 2 * dw + cw, cy, FaceBuilder.TYPE_MINUTE, 0, dw, dh, now.get(Calendar.MINUTE), true);

        Paint sp = textPaint(s.font == 3 ? 2 : s.font); // ince yazı küçükte okunmasın diye yarı kalın
        if (s.date) {
            int[] w1 = new int[2], w2 = new int[2], w3 = new int[2];
            Bitmap[] days = wordSet(sp, DAYS, 30, acc, w1);
            Bitmap[] months = wordSet(sp, MONTHS, 30, Color.WHITE, w3);
            Bitmap[] dd = digitSet(sp, 34, w2, Color.WHITE, Color.WHITE);
            int cx = W / 2, y = dateY + (dateH - w2[1]) / 2;
            int dayY = dateY + (dateH - w1[1]) / 2;
            int dow = (now.get(Calendar.DAY_OF_WEEK) + 5) % 7; // Pazartesi = 0
            add(L, 5, days, cx - w2[0] - 10 - w1[0], dayY, FaceBuilder.TYPE_WEEKDAY, 0, 0, 0, dow, false);
            add(L, 6, dd, cx, y, FaceBuilder.TYPE_DAY, FaceBuilder.ALIGN_CENTER, w2[0], w2[1], now.get(Calendar.DAY_OF_MONTH), false);
            add(L, 5, months, cx + w2[0] + 10, dayY, FaceBuilder.TYPE_MONTH, 0, 0, 0, now.get(Calendar.MONTH), false);
        }
        if (info) {
            List<Integer> which = new ArrayList<>();
            if (s.steps) which.add(0);
            if (s.heart) which.add(1);
            if (s.battery) which.add(2);
            int n = which.size(), col = (W - 40) / n;
            int[] w2 = new int[2];
            Bitmap[] nd = digitSet(sp, 30, w2, Color.WHITE, Color.WHITE);
            Bitmap pct = textImage(sp, "%", 26, Color.WHITE);
            for (int i = 0; i < n; i++) {
                int t = which.get(i), cx = 20 + col * i + col / 2;
                Bitmap ic = icon(t, 30, acc);
                add(L, 4, new Bitmap[]{ic}, cx - 15, infoY, 0, 0, 0, 0, 0, false);
                int ny = infoY + 38;
                if (t == 0) add(L, 6, nd, cx, ny, FaceBuilder.TYPE_STEPS, FaceBuilder.ALIGN_CENTER, w2[0], w2[1], 6240, false);
                else if (t == 1) add(L, 6, nd, cx, ny, FaceBuilder.TYPE_HEART, FaceBuilder.ALIGN_CENTER, w2[0], w2[1], 72, false);
                else {
                    // pil: sayı sağa yaslı, % işareti hemen sağında
                    int right = cx + pct.getWidth() / 2 - 2;
                    add(L, 6, nd, right, ny, FaceBuilder.TYPE_BATTERY, FaceBuilder.ALIGN_RIGHT, w2[0], w2[1], 85, false);
                    add(L, 4, new Bitmap[]{pct}, right + 2, ny + w2[1] - pct.getHeight() - 4, 0, 0, 0, 0, 0, false);
                }
            }
        }
        return L;
    }

    static void add(Layout L, int kind, Bitmap[] imgs, int x, int y, int type, int align, int dw, int dh, int sample, boolean pad2) {
        Item it = new Item();
        it.kind = kind; it.imgs = imgs; it.x = x; it.y = y; it.type = type; it.align = align;
        it.dw = dw; it.dh = dh; it.sample = sample; it.pad2 = pad2;
        L.items.add(it);
    }

    /** Saatin göstereceği hâli (önizleme için) */
    public static Bitmap compose(Layout L) {
        Bitmap b = L.bg.copy(Bitmap.Config.ARGB_8888, true);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        for (Item it : L.items) {
            if (it.kind == 8) {
                c.save();
                c.rotate(it.sample, it.x, it.y);
                c.drawBitmap(it.imgs[0], it.x - it.px, it.y - it.py, p);
                c.restore();
            } else if (it.kind == 4) c.drawBitmap(it.imgs[0], it.x, it.y, p);
            else if (it.kind == 5) c.drawBitmap(it.imgs[Math.max(0, Math.min(it.imgs.length - 1, it.sample))], it.x, it.y, p);
            else {
                String v = it.pad2 ? String.format("%02d", it.sample) : String.valueOf(Math.abs(it.sample));
                int mw = it.sample < 0 && it.minus != null ? it.minus.getWidth() : 0;
                int w = v.length() * it.dw + mw;
                int x = it.align == FaceBuilder.ALIGN_CENTER ? it.x - w / 2 : it.align == FaceBuilder.ALIGN_RIGHT ? it.x - w : it.x;
                if (mw > 0) { c.drawBitmap(it.minus, x, it.y, p); x += mw; }
                for (int i = 0; i < v.length(); i++) c.drawBitmap(it.imgs[v.charAt(i) - '0'], x + i * it.dw, it.y, p);
            }
        }
        return b;
    }

    static FaceBuilder.Img img(Bitmap b, boolean alpha) {
        int[] px = new int[b.getWidth() * b.getHeight()];
        b.getPixels(px, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
        return new FaceBuilder.Img(b.getWidth(), b.getHeight(), px, alpha);
    }

    /** Saate gönderilecek kadran dosyası */
    public static byte[] buildFile(Design s) {
        Layout L = layout(s);
        FaceBuilder fb = new FaceBuilder();
        fb.setFaceNumber(901);
        Bitmap full = compose(L);
        FaceBuilder.Img pv = img(Bitmap.createScaledBitmap(full, FaceBuilder.PW, FaceBuilder.PH, true), false);
        pv.dither = 0;
        fb.setPreview(pv);
        int bgId = fb.addImage(img(L.bg, false));
        fb.addStatic(bgId, 0, 0);
        java.util.IdentityHashMap<Bitmap[], int[]> done = new java.util.IdentityHashMap<>();
        java.util.IdentityHashMap<Bitmap, Integer> once = new java.util.IdentityHashMap<>(); // tekrar eden resim bir kez yazılır
        for (Item it : L.items) {
            int[] ids = done.get(it.imgs);
            if (ids == null) {
                ids = new int[it.imgs.length];
                for (int i = 0; i < ids.length; i++) {
                    Integer prev = it.kind != 8 ? once.get(it.imgs[i]) : null;
                    if (prev != null) { ids[i] = prev; continue; }
                    FaceBuilder.Img im = img(it.imgs[i], true);
                    if (it.kind == 8) { im.raw = true; im.dither = 0; }
                    ids[i] = fb.addImage(im);
                    if (it.kind != 8) once.put(it.imgs[i], ids[i]);
                }
                done.put(it.imgs, ids);
            }
            if (it.kind == 8) fb.addHand(ids[0], it.x, it.y, it.px, it.py, it.imgs[0].getHeight(), it.type);
            else if (it.kind == 4) fb.addStatic(ids[0], it.x, it.y);
            else if (it.kind == 5) fb.addList(ids, it.x, it.y, it.type);
            else {
                int minusId = it.minus != null ? fb.addImage(img(it.minus, true)) : 0;
                fb.addNumber(ids, it.x, it.y, it.type, it.dw, it.dh, it.align, minusId);
            }
        }
        return fb.build();
    }
}
