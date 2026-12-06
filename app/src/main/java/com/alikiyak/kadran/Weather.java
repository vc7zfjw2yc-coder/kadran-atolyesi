package com.alikiyak.kadran;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** Hava durumu kadranı ve kendi çizdiğimiz 24 hava simgesi. Design: Ali Kıyak */
class Weather {

    static final int W = FaceRenderer.W, H = FaceRenderer.H;
    // Saatin veri türleri (orijinal kadrandan): simge listesi, sıcaklık, birim (°C/°F)
    static final int TYPE_ICON = 248, TYPE_TEMP = 4, TYPE_UNIT = 73;

    static final int SUN = Color.rgb(255, 196, 60), MOON = Color.rgb(250, 226, 120), CLOUD = Color.rgb(236, 240, 248),
            DARK_CLOUD = Color.rgb(170, 180, 196), RAIN = Color.rgb(90, 170, 255), SNOW = Color.rgb(170, 220, 255),
            BOLT = Color.rgb(255, 214, 60), WIND = Color.rgb(160, 230, 210);

    static Paint fill(int c) { Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(c); return p; }

    static Paint stroke(int c, float w) {
        Paint p = fill(c); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
        return p;
    }

    static void sun(Canvas c, float cx, float cy, float r) {
        Paint ray = stroke(SUN, r * 0.16f);
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i;
            c.drawLine((float) (cx + Math.cos(a) * r * 1.3), (float) (cy + Math.sin(a) * r * 1.3),
                    (float) (cx + Math.cos(a) * r * 1.65), (float) (cy + Math.sin(a) * r * 1.65), ray);
        }
        c.drawCircle(cx, cy, r, fill(SUN));
    }

    static void moon(Canvas c, float cx, float cy, float r) {
        Path p = new Path();
        p.addCircle(cx, cy, r, Path.Direction.CW);
        Path cut = new Path();
        cut.addCircle(cx + r * 0.55f, cy - r * 0.4f, r * 0.85f, Path.Direction.CW);
        p.op(cut, Path.Op.DIFFERENCE);
        c.drawPath(p, fill(MOON));
    }

    static void cloud(Canvas c, float cx, float cy, float s, int col) {
        Paint p = fill(col);
        c.drawCircle(cx - s * 0.32f, cy + s * 0.05f, s * 0.26f, p);
        c.drawCircle(cx + s * 0.02f, cy - s * 0.12f, s * 0.36f, p);
        c.drawCircle(cx + s * 0.36f, cy + s * 0.06f, s * 0.24f, p);
        c.drawRoundRect(new RectF(cx - s * 0.58f, cy + s * 0.02f, cx + s * 0.6f, cy + s * 0.3f), s * 0.15f, s * 0.15f, p);
    }

    static void drops(Canvas c, float cx, float y, float s, int n, boolean slant) {
        Paint p = stroke(RAIN, s * 0.07f);
        float gap = s * 0.22f, x0 = cx - gap * (n - 1) / 2f;
        for (int i = 0; i < n; i++) {
            float x = x0 + gap * i;
            c.drawLine(x, y, x - (slant ? s * 0.08f : 0), y + s * 0.16f, p);
        }
    }

    static void flake(Canvas c, float cx, float cy, float r, int col) {
        Paint p = stroke(col, r * 0.18f);
        for (int i = 0; i < 3; i++) {
            double a = Math.PI / 3 * i;
            float dx = (float) (Math.cos(a) * r), dy = (float) (Math.sin(a) * r);
            c.drawLine(cx - dx, cy - dy, cx + dx, cy + dy, p);
        }
    }

    static void bolt(Canvas c, float cx, float y, float s) {
        Path p = new Path();
        p.moveTo(cx + s * 0.05f, y);
        p.lineTo(cx - s * 0.12f, y + s * 0.2f);
        p.lineTo(cx + s * 0.02f, y + s * 0.2f);
        p.lineTo(cx - s * 0.08f, y + s * 0.4f);
        p.lineTo(cx + s * 0.16f, y + s * 0.14f);
        p.lineTo(cx + s * 0.02f, y + s * 0.14f);
        p.close();
        c.drawPath(p, fill(BOLT));
    }

    static void wind(Canvas c, float cx, float cy, float s, int col) {
        Paint p = stroke(col, s * 0.07f);
        float[][] l = {{-0.4f, -0.18f, 0.25f}, {-0.45f, 0.02f, 0.4f}, {-0.35f, 0.22f, 0.15f}};
        for (float[] a : l) {
            Path w = new Path();
            w.moveTo(cx + s * a[0], cy + s * a[1]);
            w.lineTo(cx + s * a[2], cy + s * a[1]);
            w.quadTo(cx + s * (a[2] + 0.14f), cy + s * a[1], cx + s * (a[2] + 0.14f), cy + s * (a[1] - 0.08f));
            c.drawPath(w, p);
        }
    }

    /** 0..23: saatin hava durumu sırası */
    static Bitmap icon(int i, int size) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        float s = size, cx = s / 2, cy = s / 2;
        switch (i) {
            case 0: flake(c, cx - s * 0.12f, cy - s * 0.1f, s * 0.24f, SNOW); wind(c, cx + s * 0.05f, cy + s * 0.22f, s * 0.6f, WIND); break;
            case 1: moon(c, cx, cy, s * 0.3f); break;
            case 2: cloud(c, cx + s * 0.12f, cy - s * 0.14f, s * 0.55f, DARK_CLOUD); cloud(c, cx - s * 0.04f, cy + s * 0.04f, s * 0.7f, CLOUD); break;
            case 3: cloud(c, cx, cy - s * 0.1f, s * 0.75f, CLOUD); drops(c, cx, cy + s * 0.22f, s, 2, false); break;
            case 4: { Paint p = stroke(CLOUD, s * 0.06f); for (int k = 0; k < 4; k++) c.drawLine(s * (0.18f + (k % 2) * 0.08f), s * (0.3f + k * 0.13f), s * (0.82f - (k % 2) * 0.06f), s * (0.3f + k * 0.13f), p); break; }
            case 5: cloud(c, cx, cy - s * 0.1f, s * 0.75f, CLOUD); drops(c, cx - s * 0.1f, cy + s * 0.22f, s, 2, false); flake(c, cx + s * 0.2f, cy + s * 0.3f, s * 0.07f, SNOW); break;
            case 6: cloud(c, cx, cy - s * 0.1f, s * 0.75f, CLOUD); for (int k = 0; k < 3; k++) c.drawCircle(cx + (k - 1) * s * 0.2f, cy + s * (0.27f + (k % 2) * 0.08f), s * 0.045f, fill(SNOW)); break;
            case 7: sun(c, cx, cy, s * 0.24f); c.drawCircle(cx, cy, s * 0.14f, fill(Color.rgb(255, 140, 40))); break;
            case 8: wind(c, cx, cy, s * 0.95f, Color.rgb(255, 110, 90)); break;
            case 9: cloud(c, cx, cy - s * 0.1f, s * 0.75f, DARK_CLOUD); drops(c, cx, cy + s * 0.22f, s, 4, true); break;
            case 10: { cloud(c, cx, cy, s * 0.8f, DARK_CLOUD); Paint t = fill(Color.rgb(255, 150, 60)); t.setTextSize(s * 0.4f); t.setFakeBoldText(true); c.drawText("?", cx - t.measureText("?") / 2, cy + s * 0.2f, t); break; }
            case 11: sun(c, cx + s * 0.14f, cy - s * 0.14f, s * 0.16f); cloud(c, cx - s * 0.04f, cy + s * 0.08f, s * 0.72f, CLOUD); break;
            case 12: moon(c, cx + s * 0.16f, cy - s * 0.16f, s * 0.17f); cloud(c, cx - s * 0.04f, cy + s * 0.08f, s * 0.72f, CLOUD); break;
            case 13: cloud(c, cx, cy - s * 0.12f, s * 0.75f, DARK_CLOUD); bolt(c, cx, cy + s * 0.1f, s); break;
            case 14: cloud(c, cx, cy - s * 0.1f, s * 0.75f, CLOUD); drops(c, cx, cy + s * 0.22f, s, 3, false); break;
            case 15: flake(c, cx, cy, s * 0.34f, SNOW); break;
            case 16: cloud(c, cx, cy - s * 0.1f, s * 0.75f, CLOUD); drops(c, cx, cy + s * 0.22f, s, 3, true); break;
            case 17: cloud(c, cx, cy - s * 0.1f, s * 0.75f, CLOUD); drops(c, cx - s * 0.12f, cy + s * 0.22f, s, 2, true); flake(c, cx + s * 0.2f, cy + s * 0.3f, s * 0.07f, SNOW); break;
            case 18: sun(c, cx, cy, s * 0.24f); break;
            case 19: cloud(c, cx, cy - s * 0.12f, s * 0.75f, DARK_CLOUD); bolt(c, cx, cy + s * 0.1f, s); drops(c, cx - s * 0.24f, cy + s * 0.2f, s, 1, true); drops(c, cx + s * 0.26f, cy + s * 0.2f, s, 1, true); break;
            case 20: cloud(c, cx, cy - s * 0.12f, s * 0.75f, DARK_CLOUD); bolt(c, cx - s * 0.14f, cy + s * 0.1f, s * 0.9f); bolt(c, cx + s * 0.16f, cy + s * 0.12f, s * 0.9f); break;
            case 21: { Paint p = stroke(BOLT, s * 0.06f); for (int k = 0; k < 6; k++) { float w = s * (0.36f - k * 0.055f); float y = s * (0.2f + k * 0.11f); c.drawLine(cx - w + k * s * 0.02f, y, cx + w + k * s * 0.02f, y, p); } break; }
            case 22: { Paint p = stroke(Color.rgb(255, 90, 80), s * 0.08f); c.drawArc(new RectF(cx - s * 0.26f, cy - s * 0.26f, cx + s * 0.26f, cy + s * 0.26f), 200, 130, false, p); c.drawArc(new RectF(cx - s * 0.26f, cy - s * 0.26f, cx + s * 0.26f, cy + s * 0.26f), 20, 130, false, p); c.drawCircle(cx, cy, s * 0.08f, fill(Color.rgb(255, 90, 80))); break; }
            default: wind(c, cx, cy, s * 0.95f, WIND); break;
        }
        return b;
    }

    static FaceRenderer.Layout layout(FaceRenderer.Design s) {
        FaceRenderer.Layout L = new FaceRenderer.Layout();
        L.bg = FaceRenderer.background(s);
        int sf = Templates.smallFont(s);
        // üst: hava simgesi + sıcaklık
        Bitmap[] icons = new Bitmap[24];
        for (int i = 0; i < 24; i++) icons[i] = icon(i, 104);
        FaceRenderer.add(L, 5, icons, 30, 30, TYPE_ICON, 0, 0, 0, 11, false);
        Paint tp = FaceRenderer.textPaint(s.font);
        int[] wh = new int[2];
        Bitmap[] td = FaceRenderer.digitSet(tp, 64, wh, Color.WHITE, Color.WHITE);
        int[] uw = new int[2];
        Bitmap[] units = FaceRenderer.wordSet(FaceRenderer.textPaint(sf), new String[]{"°C", "°F"}, 30, FaceRenderer.accent(s, 255), uw);
        Bitmap minus = Bitmap.createBitmap(wh[0] * 2 / 3, wh[1], Bitmap.Config.ARGB_8888);
        new Canvas(minus).drawRect(3, wh[1] * 0.46f, minus.getWidth() - 3, wh[1] * 0.56f, fill(Color.WHITE));
        int right = W - 34 - uw[0];
        int ty = 30 + (104 - wh[1]) / 2;
        FaceRenderer.Item temp = new FaceRenderer.Item();
        temp.kind = 6; temp.imgs = td; temp.x = right; temp.y = ty; temp.type = TYPE_TEMP; temp.align = FaceBuilder.ALIGN_RIGHT;
        temp.dw = wh[0]; temp.dh = wh[1]; temp.sample = 24; temp.minus = minus;
        L.items.add(temp);
        FaceRenderer.add(L, 5, units, right + 2, ty + 4, TYPE_UNIT, 0, 0, 0, 0, false);
        // orta: büyük saat
        Templates.Clock c = Templates.clock(s, s.font, Math.min(150, s.size), W - 30, 4, true);
        int cy = 160 + Math.max(0, (150 - c.dh) / 2);
        Templates.hhmm(L, c, (W - (4 * c.dw + c.cw)) / 2, cy);
        int y = cy + c.dh + 12;
        if (s.date) y += Templates.date(L, s, sf, W / 2, y, 26, 1) + 10;
        // alt: bilgiler
        java.util.List<Integer> which = new java.util.ArrayList<>();
        if (s.steps) which.add(0);
        if (s.heart) which.add(1);
        if (s.battery) which.add(2);
        if (!which.isEmpty()) {
            int n = which.size(), col = (W - 40) / n, iy = Math.max(y + 6, H - 96);
            Paint sp = FaceRenderer.textPaint(sf);
            int[] nw = new int[2];
            Bitmap[] nd = FaceRenderer.digitSet(sp, 28, nw, Color.WHITE, Color.WHITE);
            Bitmap pct = FaceRenderer.textImage(sp, "%", 24, Color.WHITE);
            for (int i = 0; i < n; i++) {
                int t = which.get(i), cx = 20 + col * i + col / 2;
                FaceRenderer.add(L, 4, new Bitmap[]{FaceRenderer.icon(t, 26, FaceRenderer.accent(s, 255))}, cx - 13, iy, 0, 0, 0, 0, 0, false);
                int ny = iy + 32;
                if (t == 2) {
                    int r = cx + pct.getWidth() / 2 - 2;
                    FaceRenderer.add(L, 6, nd, r, ny, FaceBuilder.TYPE_BATTERY, FaceBuilder.ALIGN_RIGHT, nw[0], nw[1], 85, false);
                    FaceRenderer.add(L, 4, new Bitmap[]{pct}, r + 2, ny + nw[1] - pct.getHeight() - 4, 0, 0, 0, 0, 0, false);
                } else FaceRenderer.add(L, 6, nd, cx, ny, t == 0 ? FaceBuilder.TYPE_STEPS : FaceBuilder.TYPE_HEART, FaceBuilder.ALIGN_CENTER, nw[0], nw[1], t == 0 ? 6240 : 72, false);
            }
        }
        return L;
    }

    /** Saatin 24 hava simgesine karşılık gelen kısa durum yazıları (aynı sırayla) */
    static final String[] NAMES = {"Tipi", "Açık", "Bulutlu", "Çisenti", "Sisli", "Karla karışık", "Dolu", "Sıcak",
            "Fırtına", "Sağanak", "Bilinmiyor", "Parçalı bulutlu", "Parçalı bulutlu", "Gök gürültülü",
            "Yağmurlu", "Karlı", "Sağanak", "Karla karışık", "Güneşli", "Gök gürültülü",
            "Şiddetli fırtına", "Tozlu", "Kasırga", "Rüzgarlı"};

    /** Kart renkleri, "Renk" seçimine göre (Mor: alacakaranlık, Mavi: gündüz, Turuncu: gün batımı, Buz: gece …) */
    static final int[][][] SKY = {
            {{58, 30, 140}, {118, 80, 225}, {185, 150, 255}}, {{26, 84, 204}, {69, 148, 242}, {140, 204, 255}},
            {{120, 40, 90}, {230, 90, 60}, {255, 175, 90}}, {{10, 90, 80}, {30, 160, 130}, {120, 220, 190}},
            {{110, 30, 90}, {220, 70, 150}, {255, 150, 200}}, {{12, 22, 60}, {30, 55, 120}, {70, 100, 170}},
            {{110, 15, 25}, {200, 40, 50}, {250, 110, 100}}, {{120, 80, 20}, {210, 150, 50}, {250, 210, 120}}};

    static int[] skyPalette(int color) {
        int[][] p = SKY[Math.max(0, Math.min(color, SKY.length - 1))];
        return new int[]{Color.rgb(p[0][0], p[0][1], p[0][2]), Color.rgb(p[1][0], p[1][1], p[1][2]), Color.rgb(p[2][0], p[2][1], p[2][2])};
    }

    /** "Gökyüzü" kadranı: üstte gökyüzü kartı (canlı simge, sıcaklık, durum yazısı, tarih), altta büyük saat ve bilgiler */
    static FaceRenderer.Layout sky(FaceRenderer.Design s) {
        FaceRenderer.Layout L = new FaceRenderer.Layout();
        L.bg = FaceRenderer.background(s);
        Canvas c = new Canvas(L.bg);
        RectF card = new RectF(14, 14, W - 14, 224);
        Paint g = new Paint(Paint.ANTI_ALIAS_FLAG);
        g.setShader(new android.graphics.LinearGradient(0, card.top, 0, card.bottom,
                skyPalette(s.color), new float[]{0, 0.6f, 1},
                android.graphics.Shader.TileMode.CLAMP));
        c.drawRoundRect(card, 30, 30, g);
        c.save();
        Path clip = new Path();
        clip.addRoundRect(card, 30, 30, Path.Direction.CW);
        c.clipPath(clip);
        cloud(c, card.right - 70, card.bottom - 22, 170, Color.argb(33, 255, 255, 255));
        cloud(c, card.left + 120, card.bottom + 6, 220, Color.argb(33, 255, 255, 255));
        cloud(c, card.right - 40, card.top + 30, 110, Color.argb(20, 255, 255, 255));
        c.restore();

        int sf = Templates.smallFont(s);
        Bitmap[] icons = new Bitmap[24];
        for (int i = 0; i < 24; i++) icons[i] = icon(i, 124);
        FaceRenderer.add(L, 5, icons, 30, 34, TYPE_ICON, 0, 0, 0, 11, false);
        Paint tp = FaceRenderer.textPaint(s.font);
        int[] wh = new int[2];
        Bitmap[] td = FaceRenderer.digitSet(tp, 78, wh, Color.WHITE, Color.WHITE);
        int[] uw = new int[2];
        Bitmap[] units = FaceRenderer.wordSet(FaceRenderer.textPaint(sf), new String[]{"°C", "°F"}, 32, Color.WHITE, uw);
        Bitmap minus = Bitmap.createBitmap(wh[0] * 2 / 3, wh[1], Bitmap.Config.ARGB_8888);
        new Canvas(minus).drawRect(3, wh[1] * 0.46f, minus.getWidth() - 3, wh[1] * 0.56f, fill(Color.WHITE));
        int right = (int) card.right - 26 - uw[0];
        int ty = 36;
        FaceRenderer.Item temp = new FaceRenderer.Item();
        temp.kind = 6; temp.imgs = td; temp.x = right; temp.y = ty; temp.type = TYPE_TEMP; temp.align = FaceBuilder.ALIGN_RIGHT;
        temp.dw = wh[0]; temp.dh = wh[1]; temp.sample = 24; temp.minus = minus;
        L.items.add(temp);
        FaceRenderer.add(L, 5, units, right + 2, ty + 6, TYPE_UNIT, 0, 0, 0, 0, false);
        // canlı durum yazısı (simgeyle aynı veri)
        int[] ww = new int[2];
        Bitmap[] words = FaceRenderer.wordSet(FaceRenderer.textPaint(sf), NAMES, 27, Color.WHITE, ww);
        int colCx = (170 + (int) card.right - 20) / 2;
        FaceRenderer.add(L, 5, words, colCx - ww[0] / 2, ty + wh[1] + 10, TYPE_ICON, 0, 0, 0, 11, false);
        if (s.date) Templates.date(L, s, sf, W / 2, (int) card.bottom - 44, 24, 1, Color.argb(217, 255, 255, 255));
        // büyük saat
        Templates.Clock ck = Templates.clock(s, s.font, Math.min(140, s.size), W - 30, 4, true);
        int cy = (int) card.bottom + 22 + Math.max(0, (140 - ck.dh) / 2);
        Templates.hhmm(L, ck, (W - (4 * ck.dw + ck.cw)) / 2, cy);
        // alt bilgiler
        java.util.List<Integer> which = new java.util.ArrayList<>();
        if (s.steps) which.add(0);
        if (s.heart) which.add(1);
        if (s.battery) which.add(2);
        if (!which.isEmpty()) {
            int n = which.size(), col = (W - 40) / n, iy = H - 92;
            Paint sp = FaceRenderer.textPaint(sf);
            int[] nw = new int[2];
            Bitmap[] nd = FaceRenderer.digitSet(sp, 28, nw, Color.WHITE, Color.WHITE);
            Bitmap pct = FaceRenderer.textImage(sp, "%", 24, Color.WHITE);
            for (int i = 0; i < n; i++) {
                int t = which.get(i), cx = 20 + col * i + col / 2;
                FaceRenderer.add(L, 4, new Bitmap[]{FaceRenderer.icon(t, 26, FaceRenderer.accent(s, 255))}, cx - 13, iy, 0, 0, 0, 0, 0, false);
                int ny = iy + 32;
                if (t == 2) {
                    int r = cx + pct.getWidth() / 2 - 2;
                    FaceRenderer.add(L, 6, nd, r, ny, FaceBuilder.TYPE_BATTERY, FaceBuilder.ALIGN_RIGHT, nw[0], nw[1], 85, false);
                    FaceRenderer.add(L, 4, new Bitmap[]{pct}, r + 2, ny + nw[1] - pct.getHeight() - 4, 0, 0, 0, 0, 0, false);
                } else FaceRenderer.add(L, 6, nd, cx, ny, t == 0 ? FaceBuilder.TYPE_STEPS : FaceBuilder.TYPE_HEART, FaceBuilder.ALIGN_CENTER, nw[0], nw[1], t == 0 ? 6240 : 72, false);
            }
        }
        return L;
    }
}
