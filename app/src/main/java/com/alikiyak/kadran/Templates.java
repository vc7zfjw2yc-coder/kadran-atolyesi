package com.alikiyak.kadran;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Hazır kadran şablonları: Modüler, Dev rakam, Halka, Minimal. Yönetici: Ali Kıyak */
class Templates {

    static final int W = FaceRenderer.W, H = FaceRenderer.H;
    // Saatin 0-10 arası seviye gösterdiği göstergeler (orijinal kadranlardan)
    static final int GAUGE_STEPS = 239, GAUGE_BATTERY = 54, GAUGE_HEART = 219;

    /** Saat rakamları: hedef yükseklik ve en fazla genişlik (yan yana kaç rakam) ile */
    static class Clock {
        Bitmap[] hd, md; Bitmap colon; int dw, dh, cw;
    }

    static Clock clock(FaceRenderer.Design s, int font, int targetH, int maxW, int digitsAcross, boolean withColon) {
        int[] a = FaceRenderer.COLORS[s.color];
        int acc = Color.rgb(a[0], a[1], a[2]);
        int light = Color.rgb(Math.min(255, 150 + a[0] / 3), Math.min(255, 150 + a[1] / 3), Math.min(255, 150 + a[2] / 3));
        Paint p = FaceRenderer.textPaint(font);
        p.setTextSize(100);
        Rect zb = new Rect();
        p.getTextBounds("0", 0, 1, zb);
        float ts = 100f * targetH * 0.92f / zb.height();
        for (int pass = 0; pass < 6; pass++) {
            p.setTextSize(ts);
            float mw = 0;
            for (int i = 0; i < 10; i++) mw = Math.max(mw, p.measureText(String.valueOf(i)));
            int dw = (int) Math.ceil(mw) + 4, cw = withColon ? (int) Math.ceil(p.measureText(":")) + 10 : 0;
            if (digitsAcross * dw + cw <= maxW) break;
            ts *= (float) maxW / (digitsAcross * dw + cw);
        }
        int top = Color.WHITE, bottom = Color.WHITE;
        if (s.fill == 0) bottom = light;
        else if (s.fill == 2) { top = acc; bottom = acc; }
        Clock c = new Clock();
        int[] wh = new int[2];
        c.hd = FaceRenderer.digitSet(p, ts, wh, top, bottom);
        c.dw = wh[0]; c.dh = wh[1];
        c.md = s.fill == 3 ? FaceRenderer.digitSet(p, ts, new int[2], acc, acc) : c.hd;
        if (withColon) {
            p.setTextSize(ts);
            c.cw = (int) Math.ceil(p.measureText(":")) + 10;
            c.colon = Bitmap.createBitmap(c.cw, c.dh, Bitmap.Config.ARGB_8888);
            p.getTextBounds("0", 0, 1, zb);
            p.setShader(new LinearGradient(0, 0, 0, c.dh, top, bottom, Shader.TileMode.CLAMP));
            new Canvas(c.colon).drawText(":", (c.cw - p.measureText(":")) / 2f, (c.dh + zb.height()) / 2f - c.dh * 0.04f, p);
            p.setShader(null);
        }
        return c;
    }

    static void hhmm(FaceRenderer.Layout L, Clock c, int x0, int y) {
        Calendar now = Calendar.getInstance();
        FaceRenderer.add(L, 6, c.hd, x0, y, FaceBuilder.TYPE_HOUR, 0, c.dw, c.dh, now.get(Calendar.HOUR_OF_DAY), true);
        FaceRenderer.add(L, 4, new Bitmap[]{c.colon}, x0 + 2 * c.dw, y, 0, 0, 0, 0, 0, false);
        FaceRenderer.add(L, 6, c.md, x0 + 2 * c.dw + c.cw, y, FaceBuilder.TYPE_MINUTE, 0, c.dw, c.dh, now.get(Calendar.MINUTE), true);
    }

    /** Gün adı + gün + ay; align: 0 sol (x başlangıç), 1 orta (x merkez) */
    static int date(FaceRenderer.Layout L, FaceRenderer.Design s, int font, int x, int y, int size, int align) {
        return date(L, s, font, x, y, size, align, FaceRenderer.accent(s, 255));
    }

    static int date(FaceRenderer.Layout L, FaceRenderer.Design s, int font, int x, int y, int size, int align, int acc) {
        Paint sp = FaceRenderer.textPaint(font);
        int[] w1 = new int[2], w2 = new int[2], w3 = new int[2];
        Bitmap[] days = FaceRenderer.wordSet(sp, FaceRenderer.DAYS, size, acc, w1);
        Bitmap[] months = FaceRenderer.wordSet(sp, FaceRenderer.MONTHS, size, Color.WHITE, w3);
        Bitmap[] dd = FaceRenderer.digitSet(sp, size * 1.13f, w2, Color.WHITE, Color.WHITE);
        int total = w1[0] + 10 + 2 * w2[0] + 10 + w3[0];
        int left = align == 1 ? x - total / 2 : x;
        int h = Math.max(w1[1], w2[1]);
        Calendar now = Calendar.getInstance();
        int dow = (now.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        FaceRenderer.add(L, 5, days, left, y + (h - w1[1]) / 2, FaceBuilder.TYPE_WEEKDAY, 0, 0, 0, dow, false);
        FaceRenderer.add(L, 6, dd, left + w1[0] + 10 + w2[0], y + (h - w2[1]) / 2, FaceBuilder.TYPE_DAY, FaceBuilder.ALIGN_CENTER, w2[0], w2[1], now.get(Calendar.DAY_OF_MONTH), false);
        FaceRenderer.add(L, 5, months, left + w1[0] + 10 + 2 * w2[0] + 10, y + (h - w3[1]) / 2, FaceBuilder.TYPE_MONTH, 0, 0, 0, now.get(Calendar.MONTH), false);
        return h;
    }

    static void label(Bitmap bg, String t, int font, float size, int color, float x, float y) {
        Paint p = FaceRenderer.textPaint(font);
        p.setTextSize(size); p.setColor(color);
        Rect b = new Rect();
        p.getTextBounds(t, 0, t.length(), b);
        new Canvas(bg).drawText(t, x, y - b.top, p);
    }

    static int smallFont(FaceRenderer.Design s) { return s.font == 3 ? 2 : s.font; }

    // ---------------- Modüler ----------------
    static FaceRenderer.Layout modular(FaceRenderer.Design s) {
        FaceRenderer.Layout L = new FaceRenderer.Layout();
        L.bg = FaceRenderer.background(s);
        int acc = FaceRenderer.accent(s, 255);
        int sf = smallFont(s);
        Clock c = clock(s, s.font, Math.min(130, Math.max(80, s.size * 2 / 3)), W - 48, 4, true);
        hhmm(L, c, 24, 34);
        int y = 34 + c.dh + 8;
        if (s.date) y += date(L, s, sf, 26, y, 26, 0) + 12;
        List<Integer> tiles = new ArrayList<>();
        if (s.steps) { tiles.add(0); tiles.add(3); }
        if (s.heart) tiles.add(1);
        if (s.battery) tiles.add(2);
        if (tiles.isEmpty()) return L;
        int rows = (tiles.size() + 1) / 2;
        int top = Math.max(y + 6, H - 30 - rows * 108);
        int th = Math.min(100, (H - 30 - top) / rows - 10), tw = (W - 50) / 2;
        Canvas cv = new Canvas(L.bg);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        String[] names = {"ADIM", "NABIZ", "PİL", "KALORİ"};
        Paint sp = FaceRenderer.textPaint(sf);
        int[] wh = new int[2];
        Bitmap[] nd = FaceRenderer.digitSet(sp, 40, wh, Color.WHITE, Color.WHITE);
        Bitmap pct = FaceRenderer.textImage(sp, "%", 28, Color.WHITE);
        for (int i = 0; i < tiles.size(); i++) {
            int t = tiles.get(i);
            int tx = 20 + (i % 2) * (tw + 10), ty = top + (i / 2) * (th + 10);
            tp.setShader(new LinearGradient(tx, ty, tx, ty + th, Color.argb(70, 255, 255, 255), Color.argb(30, 255, 255, 255), Shader.TileMode.CLAMP));
            cv.drawRoundRect(new RectF(tx, ty, tx + tw, ty + th), 22, 22, tp);
            tp.setShader(null);
            FaceRenderer.add(L, 4, new Bitmap[]{FaceRenderer.icon(t, 26, acc)}, tx + 12, ty + 12, 0, 0, 0, 0, 0, false);
            label(L.bg, names[t], sf, 17, Color.argb(200, 255, 255, 255), tx + 46, ty + 16);
            int ny = ty + th - wh[1] - 10;
            int type = t == 0 ? FaceBuilder.TYPE_STEPS : t == 1 ? FaceBuilder.TYPE_HEART : t == 2 ? FaceBuilder.TYPE_BATTERY : FaceBuilder.TYPE_KCAL;
            int sample = t == 0 ? 6240 : t == 1 ? 72 : t == 2 ? 85 : 245;
            int right = tx + tw - 14 - (t == 2 ? pct.getWidth() + 2 : 0);
            FaceRenderer.add(L, 6, nd, right, ny, type, FaceBuilder.ALIGN_RIGHT, wh[0], wh[1], sample, false);
            if (t == 2) FaceRenderer.add(L, 4, new Bitmap[]{pct}, right + 2, ny + wh[1] - pct.getHeight() - 5, 0, 0, 0, 0, 0, false);
        }
        return L;
    }

    // ---------------- Dev rakam ----------------
    static FaceRenderer.Layout giant(FaceRenderer.Design s) {
        FaceRenderer.Layout L = new FaceRenderer.Layout();
        L.bg = FaceRenderer.background(s);
        int sf = smallFont(s);
        int dateH = s.date ? 40 : 0;
        int avail = H - 60 - dateH;
        Clock c = clock(s, s.font, Math.min(220, (avail - 10) / 2), W - 40, 2, false);
        int x0 = (W - 2 * c.dw) / 2;
        int y0 = 26 + (avail - (2 * c.dh + 6)) / 2;
        Calendar now = Calendar.getInstance();
        FaceRenderer.add(L, 6, c.hd, x0, y0, FaceBuilder.TYPE_HOUR, 0, c.dw, c.dh, now.get(Calendar.HOUR_OF_DAY), true);
        FaceRenderer.add(L, 6, c.md, x0, y0 + c.dh + 6, FaceBuilder.TYPE_MINUTE, 0, c.dw, c.dh, now.get(Calendar.MINUTE), true);
        if (s.date) date(L, s, sf, W / 2, H - 30 - dateH + 6, 26, 1);
        return L;
    }

    // ---------------- Halka ----------------
    static Bitmap[] ring(int size, int acc, int track) {
        Bitmap[] out = new Bitmap[11];
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        float sw = size * 0.11f;
        p.setStrokeWidth(sw);
        RectF r = new RectF(sw / 2 + 1, sw / 2 + 1, size - sw / 2 - 1, size - sw / 2 - 1);
        for (int i = 0; i <= 10; i++) {
            Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            p.setColor(track);
            c.drawArc(r, 135, 270, false, p);
            if (i > 0) { p.setColor(acc); c.drawArc(r, 135, 27 * i, false, p); }
            out[i] = b;
        }
        return out;
    }

    static FaceRenderer.Layout rings(FaceRenderer.Design s) {
        FaceRenderer.Layout L = new FaceRenderer.Layout();
        L.bg = FaceRenderer.background(s);
        int acc = FaceRenderer.accent(s, 255);
        int sf = smallFont(s);
        Clock c = clock(s, s.font, Math.min(130, Math.max(80, s.size * 2 / 3)), W - 40, 4, true);
        int y = 34;
        hhmm(L, c, (W - (4 * c.dw + c.cw)) / 2, y);
        y += c.dh + 10;
        if (s.date) y += date(L, s, sf, W / 2, y, 26, 1) + 10;
        List<Integer> which = new ArrayList<>();
        if (s.steps) which.add(0);
        if (s.battery) which.add(2);
        if (s.heart) which.add(1);
        if (which.isEmpty()) return L;
        int n = which.size();
        int size = Math.min(122, Math.min((W - 30) / n - 10, H - y - 30));
        int top = y + (H - y - 20 - size) / 2;
        Paint sp = FaceRenderer.textPaint(sf);
        int[] wh = new int[2];
        Bitmap[] nd = FaceRenderer.digitSet(sp, size * 0.22f, wh, Color.WHITE, Color.WHITE);
        Bitmap pct = FaceRenderer.textImage(sp, "%", size * 0.18f, Color.WHITE);
        int col = (W - 20) / n;
        for (int i = 0; i < n; i++) {
            int t = which.get(i);
            int cx = 10 + col * i + col / 2, x = cx - size / 2;
            int gauge = t == 0 ? GAUGE_STEPS : t == 2 ? GAUGE_BATTERY : GAUGE_HEART;
            int ringCol = t == 1 ? Color.rgb(255, 80, 100) : acc;
            FaceRenderer.add(L, 5, ring(size, ringCol, Color.argb(70, 255, 255, 255)), x, top, gauge, 0, 0, 0, t == 0 ? 6 : t == 2 ? 8 : 7, false);
            int is = size / 5;
            FaceRenderer.add(L, 4, new Bitmap[]{FaceRenderer.icon(t, is, ringCol)}, cx - is / 2, top + size / 2 - is - 2, 0, 0, 0, 0, 0, false);
            int ny = top + size / 2 + 2;
            int type = t == 0 ? FaceBuilder.TYPE_STEPS : t == 1 ? FaceBuilder.TYPE_HEART : FaceBuilder.TYPE_BATTERY;
            int sample = t == 0 ? 6240 : t == 1 ? 72 : 85;
            if (t == 2) {
                int right = cx + pct.getWidth() / 2 - 2;
                FaceRenderer.add(L, 6, nd, right, ny, type, FaceBuilder.ALIGN_RIGHT, wh[0], wh[1], sample, false);
                FaceRenderer.add(L, 4, new Bitmap[]{pct}, right + 2, ny + wh[1] - pct.getHeight() - 3, 0, 0, 0, 0, 0, false);
            } else {
                FaceRenderer.add(L, 6, nd, cx, ny, type, FaceBuilder.ALIGN_CENTER, wh[0], wh[1], sample, false);
            }
        }
        return L;
    }

    // ---------------- Minimal ----------------
    static FaceRenderer.Layout minimal(FaceRenderer.Design s) {
        FaceRenderer.Layout L = new FaceRenderer.Layout();
        L.bg = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        new Canvas(L.bg).drawColor(Color.BLACK); // pil dostu: tamamen siyah
        Clock c = clock(s, s.font, s.size, W - 30, 4, true);
        int y = (H - c.dh) / 2 - (s.date ? 20 : 0);
        hhmm(L, c, (W - (4 * c.dw + c.cw)) / 2, y);
        if (s.date) date(L, s, smallFont(s), W / 2, y + c.dh + 14, 24, 1);
        if (s.battery) {
            Paint sp = FaceRenderer.textPaint(smallFont(s));
            int[] wh = new int[2];
            Bitmap[] nd = FaceRenderer.digitSet(sp, 22, wh, Color.argb(200, 255, 255, 255), Color.argb(200, 255, 255, 255));
            Bitmap pct = FaceRenderer.textImage(sp, "%", 18, Color.argb(200, 255, 255, 255));
            int right = W - 34 - pct.getWidth();
            FaceRenderer.add(L, 6, nd, right, 30, FaceBuilder.TYPE_BATTERY, FaceBuilder.ALIGN_RIGHT, wh[0], wh[1], 85, false);
            FaceRenderer.add(L, 4, new Bitmap[]{pct}, right + 2, 30 + wh[1] - pct.getHeight() - 3, 0, 0, 0, 0, 0, false);
        }
        return L;
    }

    // ---------------- Gradyan rakam ----------------
    static FaceRenderer.Layout gradient(FaceRenderer.Design s) {
        FaceRenderer.Layout L = new FaceRenderer.Layout();
        L.bg = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(L.bg);
        cv.drawColor(Color.BLACK);
        int c1 = FaceRenderer.accent(s, 255), c2 = FaceRenderer.mix(s, 0.75f, 255);
        float k = s.glow / 100f;
        // yumuşak dalgalar
        Paint wp = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < 5; i++) {
            android.graphics.Path path = new android.graphics.Path();
            float base = H * (0.55f + i * 0.09f), amp = 26 + i * 6;
            path.moveTo(0, H);
            path.lineTo(0, base);
            for (int x = 0; x <= W; x += 10)
                path.lineTo(x, (float) (base + amp * Math.sin((x / (float) W) * Math.PI * 2 + i * 0.9)));
            path.lineTo(W, H);
            path.close();
            int col = i % 2 == 0 ? c1 : c2;
            wp.setShader(new LinearGradient(0, base - amp, 0, H,
                    Color.argb((int) (90 * k), Color.red(col), Color.green(col), Color.blue(col)), Color.argb(0, 0, 0, 0), Shader.TileMode.CLAMP));
            cv.drawPath(path, wp);
        }
        // rakamlar: üstten alta iki renk arası geçiş
        Paint p = FaceRenderer.textPaint(s.font);
        int targetH = s.size;
        p.setTextSize(100);
        Rect zb = new Rect();
        p.getTextBounds("0", 0, 1, zb);
        float ts = 100f * targetH * 0.92f / zb.height();
        for (int pass = 0; pass < 6; pass++) {
            p.setTextSize(ts);
            float mw = 0;
            for (int i = 0; i < 10; i++) mw = Math.max(mw, p.measureText(String.valueOf(i)));
            int dw = (int) Math.ceil(mw) + 4, cw = (int) Math.ceil(p.measureText(":")) + 10;
            if (4 * dw + cw <= W - 24) break;
            ts *= (W - 24f) / (4 * dw + cw);
        }
        Clock c = new Clock();
        int[] wh = new int[2];
        c.hd = FaceRenderer.digitSet(p, ts, wh, FaceRenderer.mix(s, 0.2f, 255), c2);
        c.md = c.hd; c.dw = wh[0]; c.dh = wh[1];
        p.setTextSize(ts);
        c.cw = (int) Math.ceil(p.measureText(":")) + 10;
        c.colon = Bitmap.createBitmap(c.cw, c.dh, Bitmap.Config.ARGB_8888);
        p.getTextBounds("0", 0, 1, zb);
        p.setShader(new LinearGradient(0, 0, 0, c.dh, FaceRenderer.mix(s, 0.2f, 255), c2, Shader.TileMode.CLAMP));
        new Canvas(c.colon).drawText(":", (c.cw - p.measureText(":")) / 2f, (c.dh + zb.height()) / 2f - c.dh * 0.04f, p);
        p.setShader(null);
        int y = s.position == 0 ? 50 : s.position == 1 ? (H - c.dh) / 2 - 40 : H - c.dh - 140;
        hhmm(L, c, (W - (4 * c.dw + c.cw)) / 2, y);
        if (s.date) date(L, s, smallFont(s), W / 2, y + c.dh + 14, 26, 1);
        return L;
    }
}
