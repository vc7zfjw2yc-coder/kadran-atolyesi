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

    /** Canlı kart renkleri: havaya göre (güneşli, parçalı, gece, bulutlu, yağmur, kar, fırtına, rüzgâr) */
    static final int[][][] WX_PAL = {
            {{20, 110, 230}, {60, 160, 250}, {130, 210, 255}}, {{40, 100, 200}, {80, 140, 225}, {150, 195, 240}},
            {{8, 14, 45}, {20, 35, 90}, {45, 70, 140}}, {{55, 70, 95}, {90, 108, 135}, {140, 155, 180}},
            {{30, 45, 75}, {50, 75, 115}, {85, 115, 155}}, {{70, 95, 135}, {110, 140, 180}, {165, 190, 220}},
            {{30, 20, 55}, {65, 45, 95}, {110, 85, 140}}, {{20, 90, 100}, {40, 140, 145}, {110, 195, 190}}};
    /** saatin 24 simgesinin hangi renk grubuna düştüğü */
    static final int[] WX_GROUP = {5, 2, 3, 4, 3, 5, 5, 0, 6, 4, 1, 1, 2, 6, 4, 5, 4, 5, 0, 6, 6, 3, 6, 7};

    static Bitmap cardImage(int g, int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        RectF r = new RectF(0, 0, w, h);
        int[][] p = WX_PAL[g];
        Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
        gp.setShader(new android.graphics.LinearGradient(0, 0, 0, h,
                new int[]{Color.rgb(p[0][0], p[0][1], p[0][2]), Color.rgb(p[1][0], p[1][1], p[1][2]), Color.rgb(p[2][0], p[2][1], p[2][2])},
                new float[]{0, 0.6f, 1}, android.graphics.Shader.TileMode.CLAMP));
        c.drawRoundRect(r, 30, 30, gp);
        Path clip = new Path();
        clip.addRoundRect(r, 30, 30, Path.Direction.CW);
        c.save();
        c.clipPath(clip);
        if (g == 2) {
            int[][] stars = {{300, 40}, {340, 90}, {250, 70}, {200, 30}, {360, 150}};
            for (int[] st : stars) c.drawCircle(st[0], st[1], 2, fill(Color.argb(180, 255, 255, 255)));
        } else if (g != 0) {
            cloud(c, w - 70, h - 22, 170, Color.argb(31, 255, 255, 255));
            cloud(c, 120, h + 6, 220, Color.argb(31, 255, 255, 255));
        }
        c.restore();
        return b;
    }

    /** "Gökyüzü" kadranı: üstte gökyüzü kartı (canlı simge, sıcaklık, durum yazısı, tarih), altta büyük saat ve bilgiler */
    static FaceRenderer.Layout sky(FaceRenderer.Design s) {
        FaceRenderer.Layout L = new FaceRenderer.Layout();
        L.bg = FaceRenderer.background(s);
        RectF card = new RectF(14, 14, W - 14, 224);
        int sf = Templates.smallFont(s);
        // canlı kart: rengi havaya göre değişir (simgeyle aynı veri)
        Bitmap[] cardSet = new Bitmap[8];
        for (int g = 0; g < 8; g++) cardSet[g] = cardImage(g, (int) (card.right - card.left), (int) (card.bottom - card.top));
        Bitmap[] cards = new Bitmap[24];
        for (int i = 0; i < 24; i++) cards[i] = cardSet[WX_GROUP[i]];
        FaceRenderer.add(L, 5, cards, (int) card.left, (int) card.top, TYPE_ICON, 0, 0, 0, 11, false);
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

    /** "Süper Hava" için üst gökyüzü: havaya göre renk, aşağıya doğru siyaha karışır */
    static Bitmap skyFade(int g, int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        int[][] p = WX_PAL[g];
        for (int y = 0; y < h; y++) {
            float t = y / (float) Math.max(1, h - 1);
            float k = Math.min(1, t / 0.7f);
            float al = t < 0.55f ? 1 : Math.max(0, 1 - (t - 0.55f) / 0.45f);
            int col = Color.argb(Math.round(al * 255), Math.round(p[0][0] + (p[1][0] - p[0][0]) * k),
                    Math.round(p[0][1] + (p[1][1] - p[0][1]) * k), Math.round(p[0][2] + (p[1][2] - p[0][2]) * k));
            c.drawRect(0, y, w, y + 1, fill(col));
        }
        if (g == 2) {
            int[][] stars = {{60, 50}, {110, 120}, {330, 40}, {370, 110}, {300, 150}, {40, 170}};
            for (int[] st : stars) c.drawCircle(st[0], st[1], 2, fill(Color.argb(180, 255, 255, 255)));
        }
        return b;
    }

    /** "Süper Hava": tam ekran canlı gökyüzü, ortada büyük hava resmi, durum satırı, büyük saat + saniye, altta bilgiler */
    static FaceRenderer.Layout superWx(FaceRenderer.Design s) {
        FaceRenderer.Layout L = new FaceRenderer.Layout();
        L.bg = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        new Canvas(L.bg).drawColor(Color.BLACK);
        int sf = Templates.smallFont(s);
        int acc = FaceRenderer.accent(s, 255);
        Bitmap[] skySet = new Bitmap[8];
        for (int g = 0; g < 8; g++) skySet[g] = skyFade(g, W, 290);
        Bitmap[] skies = new Bitmap[24];
        for (int i = 0; i < 24; i++) skies[i] = skySet[WX_GROUP[i]];
        FaceRenderer.add(L, 5, skies, 0, 0, TYPE_ICON, 0, 0, 0, 11, false);
        Paint sp = FaceRenderer.textPaint(sf);
        // üstte pil
        int[] sw = new int[2];
        Bitmap[] sd = FaceRenderer.digitSet(sp, 22, sw, Color.WHITE, Color.WHITE);
        Bitmap pct = FaceRenderer.textImage(sp, "%", 18, Color.WHITE);
        FaceRenderer.add(L, 4, new Bitmap[]{FaceRenderer.icon(2, 22, Color.WHITE)}, W / 2 - 46, 12, 0, 0, 0, 0, 0, false);
        FaceRenderer.add(L, 6, sd, W / 2 + 24, 12, FaceBuilder.TYPE_BATTERY, FaceBuilder.ALIGN_RIGHT, sw[0], sw[1], 85, false);
        FaceRenderer.add(L, 4, new Bitmap[]{pct}, W / 2 + 26, 12 + sw[1] - pct.getHeight() - 4, 0, 0, 0, 0, 0, false);
        // büyük hava resmi
        Bitmap[] icons = new Bitmap[24];
        for (int i = 0; i < 24; i++) icons[i] = icon(i, 140);
        FaceRenderer.add(L, 5, icons, (W - 140) / 2, 40, TYPE_ICON, 0, 0, 0, 11, false);
        // durum satırı: sıcaklık | durum | nabız
        int rowY = 192;
        int[] tw = new int[2];
        Bitmap[] td = FaceRenderer.digitSet(sp, 30, tw, Color.WHITE, Color.WHITE);
        int[] uw = new int[2];
        Bitmap[] units = FaceRenderer.wordSet(FaceRenderer.textPaint(sf), new String[]{"°C", "°F"}, 22, Color.WHITE, uw);
        Bitmap minus = Bitmap.createBitmap(tw[0] * 2 / 3, tw[1], Bitmap.Config.ARGB_8888);
        new Canvas(minus).drawRect(2, tw[1] * 0.46f, minus.getWidth() - 2, tw[1] * 0.56f, fill(Color.WHITE));
        int tRight = 96;
        FaceRenderer.Item temp = new FaceRenderer.Item();
        temp.kind = 6; temp.imgs = td; temp.x = tRight; temp.y = rowY; temp.type = TYPE_TEMP; temp.align = FaceBuilder.ALIGN_RIGHT;
        temp.dw = tw[0]; temp.dh = tw[1]; temp.sample = 24; temp.minus = minus;
        L.items.add(temp);
        FaceRenderer.add(L, 5, units, tRight + 2, rowY + 2, TYPE_UNIT, 0, 0, 0, 0, false);
        int[] ww = new int[2];
        Bitmap[] words = FaceRenderer.wordSet(FaceRenderer.textPaint(sf), NAMES, 24, Color.WHITE, ww);
        FaceRenderer.add(L, 5, words, W / 2 - ww[0] / 2, rowY + (tw[1] - ww[1]) / 2, TYPE_ICON, 0, 0, 0, 11, false);
        FaceRenderer.add(L, 4, new Bitmap[]{FaceRenderer.icon(1, 22, Color.rgb(255, 90, 100))}, W - 96, rowY + (tw[1] - 22) / 2, 0, 0, 0, 0, 0, false);
        FaceRenderer.add(L, 6, td, W - 30, rowY, FaceBuilder.TYPE_HEART, FaceBuilder.ALIGN_RIGHT, tw[0], tw[1], 72, false);
        // tarih
        Templates.date(L, s, sf, W / 2, rowY + tw[1] + 14, 24, 1);
        // büyük saat + saniye
        int[] secW = new int[2];
        Bitmap[] sec = FaceRenderer.digitSet(FaceRenderer.textPaint(s.font), 44, secW, acc, acc);
        Templates.Clock ck = Templates.clock(s, s.font, Math.min(120, s.size), W - 40 - 2 * secW[0] - 10, 4, true);
        int total = 4 * ck.dw + ck.cw + 10 + 2 * secW[0];
        int cx0 = (W - total) / 2, cy = 288;
        Templates.hhmm(L, ck, cx0, cy);
        FaceRenderer.add(L, 6, sec, cx0 + 4 * ck.dw + ck.cw + 10, cy + ck.dh - secW[1] - 4, 14, 0, secW[0], secW[1], 36, true);
        // altta adım ve kalori
        int[] nw = new int[2];
        Bitmap[] nd = FaceRenderer.digitSet(sp, 26, nw, Color.WHITE, Color.WHITE);
        int by = Math.min(H - 50, cy + ck.dh + 30);
        int[][] cols = {{0, FaceBuilder.TYPE_STEPS, 6240}, {3, FaceBuilder.TYPE_KCAL, 245}};
        int colW = (W - 60) / cols.length;
        for (int i = 0; i < cols.length; i++) {
            int cx = 30 + colW * i + colW / 2;
            FaceRenderer.add(L, 4, new Bitmap[]{FaceRenderer.icon(cols[i][0], 24, acc)}, cx - 52, by + (nw[1] - 24) / 2, 0, 0, 0, 0, 0, false);
            FaceRenderer.add(L, 6, nd, cx - 22, by, cols[i][1], 0, nw[0], nw[1], cols[i][2], false);
        }
        return L;
    }
}
