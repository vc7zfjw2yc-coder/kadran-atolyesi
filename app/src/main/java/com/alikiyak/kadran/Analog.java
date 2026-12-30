package com.alikiyak.kadran;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.Calendar;

/** Analog kadranlar: saat ibreleri saatin kendisi tarafından döndürülür. Yönetici: Ali Kıyak */
class Analog {

    static final int W = FaceRenderer.W, H = FaceRenderer.H, CX = W / 2, CY = H / 2;

    /** Kadran çizgileri ve rakamları arka plana çizilir */
    static void dial(Bitmap bg, FaceRenderer.Design s, boolean numbers, boolean faint) {
        Canvas c = new Canvas(bg);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStrokeCap(Paint.Cap.ROUND);
        int acc = FaceRenderer.accent(s, 255);
        float rx = W / 2f - 14, ry = H / 2f - 14;
        for (int i = 0; i < 60; i++) {
            double a = Math.toRadians(i * 6);
            boolean big = i % 5 == 0;
            // dikdörtgen ekrana uyan kenar noktası
            double dx = Math.sin(a), dy = -Math.cos(a);
            double k = Math.min(rx / Math.max(1e-6, Math.abs(dx)), ry / Math.max(1e-6, Math.abs(dy)));
            k = Math.min(k, Math.hypot(rx, ry));
            float len = big ? 22 : 9;
            float x1 = (float) (CX + dx * k), y1 = (float) (CY + dy * k);
            float x2 = (float) (CX + dx * (k - len)), y2 = (float) (CY + dy * (k - len));
            p.setStrokeWidth(big ? 6 : 2);
            int col = big ? (i == 0 ? acc : Color.WHITE) : Color.argb(140, 255, 255, 255);
            if (faint) col = Color.argb(Color.alpha(col) / 2, Color.red(col), Color.green(col), Color.blue(col));
            p.setColor(col);
            c.drawLine(x1, y1, x2, y2, p);
        }
        if (numbers) {
            Paint t = FaceRenderer.textPaint(s.font);
            t.setTextSize(46);
            t.setColor(Color.WHITE);
            String[] n = {"12", "3", "6", "9"};
            float[][] pos = {{CX, 78}, {W - 62, CY}, {CX, H - 62}, {62, CY}};
            Rect b = new Rect();
            for (int i = 0; i < 4; i++) {
                t.getTextBounds(n[i], 0, n[i].length(), b);
                t.setColor(i == 0 ? acc : Color.WHITE);
                c.drawText(n[i], pos[i][0] - t.measureText(n[i]) / 2f, pos[i][1] + b.height() / 2f, t);
            }
        }
    }

    static Bitmap handImage(int w, int len, int tail, int color, boolean outline) {
        Bitmap b = Bitmap.createBitmap(w, len + tail, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (outline) {
            // geniş gövde + ince sap
            p.setColor(Color.argb(255, 30, 30, 34));
            c.drawRoundRect(new RectF(0, 0, w, len * 0.78f), w / 2f, w / 2f, p);
            p.setShader(new LinearGradient(0, 0, w, 0, Color.WHITE, Color.rgb(200, 200, 210), Shader.TileMode.CLAMP));
            c.drawRoundRect(new RectF(1.5f, 1.5f, w - 1.5f, len * 0.78f - 1.5f), w / 2f, w / 2f, p);
            p.setShader(null);
            p.setColor(Color.rgb(230, 230, 236));
            c.drawRect(w / 2f - 2.5f, len * 0.7f, w / 2f + 2.5f, len + tail, p);
        } else {
            p.setColor(color);
            c.drawRoundRect(new RectF(w / 2f - 2, 0, w / 2f + 2, len + tail), 2, 2, p);
            c.drawCircle(w / 2f, len + tail - w / 2f, w / 2f, p);
        }
        return b;
    }

    static void hands(FaceRenderer.Layout L, FaceRenderer.Design s, float scale) {
        Calendar now = Calendar.getInstance();
        int h = now.get(Calendar.HOUR), m = now.get(Calendar.MINUTE), sec = now.get(Calendar.SECOND);
        int acc = FaceRenderer.accent(s, 255);
        Bitmap hb = handImage(16, (int) (118 * scale), 0, Color.WHITE, true);
        Bitmap mb = handImage(14, (int) (180 * scale), 0, Color.WHITE, true);
        Bitmap sb = handImage(12, (int) (190 * scale), (int) (34 * scale), acc, false);
        addHand(L, hb, hb.getWidth() / 2, hb.getHeight(), FaceBuilder.HAND_HOUR, h * 30 + m / 2);
        addHand(L, mb, mb.getWidth() / 2, mb.getHeight(), FaceBuilder.HAND_MINUTE, m * 6);
        addHand(L, sb, sb.getWidth() / 2, (int) (190 * scale), FaceBuilder.HAND_SECOND, sec * 6);
        // ortadaki kapak ibrelerin üstünde kalsın diye en sona eklenir
        Bitmap cap = Bitmap.createBitmap(18, 18, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(cap);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(acc); c.drawCircle(9, 9, 9, p);
        p.setColor(Color.rgb(20, 20, 24)); c.drawCircle(9, 9, 3.5f, p);
        FaceRenderer.add(L, 4, new Bitmap[]{cap}, CX - 9, CY - 9, 0, 0, 0, 0, 0, false);
    }

    static void addHand(FaceRenderer.Layout L, Bitmap b, int px, int py, int type, int angle) {
        FaceRenderer.Item it = new FaceRenderer.Item();
        it.kind = 8; it.imgs = new Bitmap[]{b}; it.x = CX; it.y = CY; it.px = px; it.py = py; it.type = type; it.sample = angle;
        L.items.add(it);
    }

    /** Gün adı + gün numarası kutusu (3 yönünde) */
    static void dateWindow(FaceRenderer.Layout L, FaceRenderer.Design s, int x, int y) {
        Paint sp = FaceRenderer.textPaint(Templates.smallFont(s));
        int[] w1 = new int[2], w2 = new int[2];
        Bitmap[] days = FaceRenderer.wordSet(sp, FaceRenderer.DAYS, 22, FaceRenderer.accent(s, 255), w1);
        Bitmap[] dd = FaceRenderer.digitSet(sp, 25, w2, Color.WHITE, Color.WHITE);
        int bw = w1[0] + 2 * w2[0] + 22, bh = Math.max(w1[1], w2[1]) + 12;
        if (x > CX) x = Math.min(x, 324 - bw);   // "3" rakamına binmesin
        Canvas c = new Canvas(L.bg);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.argb(70, 255, 255, 255));
        c.drawRoundRect(new RectF(x, y, x + bw, y + bh), 10, 10, p);
        Calendar now = Calendar.getInstance();
        int dow = (now.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        FaceRenderer.add(L, 5, days, x + 8, y + (bh - w1[1]) / 2, FaceBuilder.TYPE_WEEKDAY, 0, 0, 0, dow, false);
        FaceRenderer.add(L, 6, dd, x + 12 + w1[0] + w2[0], y + (bh - w2[1]) / 2, FaceBuilder.TYPE_DAY, FaceBuilder.ALIGN_CENTER, w2[0], w2[1], now.get(Calendar.DAY_OF_MONTH), false);
    }

    // ---------------- Analog klasik ----------------
    static FaceRenderer.Layout classic(FaceRenderer.Design s) {
        FaceRenderer.Layout L = new FaceRenderer.Layout();
        L.bg = FaceRenderer.background(s);
        dial(L.bg, s, true, false);
        if (s.date) dateWindow(L, s, CX + 46, CY - 22);
        hands(L, s, 1f);
        return L;
    }

    // ---------------- Analog spor ----------------
    static FaceRenderer.Layout sport(FaceRenderer.Design s) {
        FaceRenderer.Layout L = new FaceRenderer.Layout();
        L.bg = FaceRenderer.background(s);
        dial(L.bg, s, false, false);
        int acc = FaceRenderer.accent(s, 255);
        Paint sp = FaceRenderer.textPaint(Templates.smallFont(s));
        int[] wh = new int[2];
        Bitmap[] nd = FaceRenderer.digitSet(sp, 19, wh, Color.WHITE, Color.WHITE);
        Bitmap pct = FaceRenderer.textImage(sp, "%", 15, Color.WHITE);
        int size = 96;
        int[][] spots = {{CX - 104, CY}, {CX, CY + 112}, {CX + 104, CY}};
        int[] kinds = {0, 2, 1};
        boolean[] on = {s.steps, s.battery, s.heart};
        for (int i = 0; i < 3; i++) {
            if (!on[i]) continue;
            int t = kinds[i], cx = spots[i][0], cy = spots[i][1];
            int col = t == 1 ? Color.rgb(255, 80, 100) : acc;
            int gauge = t == 0 ? Templates.GAUGE_STEPS : t == 2 ? Templates.GAUGE_BATTERY : Templates.GAUGE_HEART;
            FaceRenderer.add(L, 5, Templates.ring(size, col, Color.argb(60, 255, 255, 255)), cx - size / 2, cy - size / 2, gauge, 0, 0, 0, t == 0 ? 6 : t == 2 ? 8 : 7, false);
            FaceRenderer.add(L, 4, new Bitmap[]{FaceRenderer.icon(t, 18, col)}, cx - 9, cy - 24, 0, 0, 0, 0, 0, false);
            int type = t == 0 ? FaceBuilder.TYPE_STEPS : t == 1 ? FaceBuilder.TYPE_HEART : FaceBuilder.TYPE_BATTERY;
            int sample = t == 0 ? 6240 : t == 1 ? 72 : 85;
            if (t == 2) {
                int right = cx + pct.getWidth() / 2 - 1;
                FaceRenderer.add(L, 6, nd, right, cy, type, FaceBuilder.ALIGN_RIGHT, wh[0], wh[1], sample, false);
                FaceRenderer.add(L, 4, new Bitmap[]{pct}, right + 1, cy + wh[1] - pct.getHeight() - 3, 0, 0, 0, 0, 0, false);
            } else FaceRenderer.add(L, 6, nd, cx, cy, type, FaceBuilder.ALIGN_CENTER, wh[0], wh[1], sample, false);
        }
        if (s.date) dateWindow(L, s, CX - 62, CY - 132);
        hands(L, s, 1f);
        return L;
    }

    // ---------------- Karma ----------------
    static FaceRenderer.Layout hybrid(FaceRenderer.Design s) {
        FaceRenderer.Layout L = new FaceRenderer.Layout();
        L.bg = FaceRenderer.background(s);
        dial(L.bg, s, false, true);
        Templates.Clock c = Templates.clock(s, s.font, 70, W - 120, 4, true);
        int y = CY + 70;
        Templates.hhmm(L, c, (W - (4 * c.dw + c.cw)) / 2, y);
        if (s.date) Templates.date(L, s, Templates.smallFont(s), W / 2, CY - 110, 24, 1);
        hands(L, s, 0.92f);
        return L;
    }
}
