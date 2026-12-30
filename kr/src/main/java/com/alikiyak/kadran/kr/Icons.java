package com.alikiyak.kadran.kr;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** Kendi çizdiğimiz hava simgeleri (iPhone sürümündekilerle aynı). Yönetici: Ali Kıyak */
final class Icons {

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

    /** Hilal: kesen dairenin içi kırpılır, sonra ana daire boyanır */
    static void moon(Canvas c, float cx, float cy, float r) {
        Path cut = new Path(); cut.addCircle(cx + r * 0.5f, cy - r * 0.35f, r * 0.82f, Path.Direction.CW);
        Path disk = new Path(); disk.addCircle(cx, cy, r, Path.Direction.CW);
        disk.op(cut, Path.Op.DIFFERENCE);
        c.drawPath(disk, fill(MOON));
    }

    /** Dört köşeli parıltı yıldızı */
    static void sparkle(Canvas c, float x, float y, float r) {
        float k = r * 0.125f;
        Path p = new Path(); p.moveTo(x, y - r);
        p.quadTo(x + k, y - k, x + r, y); p.quadTo(x + k, y + k, x, y + r); p.quadTo(x - k, y + k, x - r, y); p.quadTo(x - k, y - k, x, y - r); p.close();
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
            case 1: moon(c, cx - s * 0.08f, cy + s * 0.06f, s * 0.34f); sparkle(c, cx + s * 0.2f, cy - s * 0.24f, s * 0.11f); sparkle(c, cx + s * 0.34f, cy - s * 0.04f, s * 0.07f); break;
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
            case 18: sun(c, cx, cy, s * 0.27f); break;
            case 19: cloud(c, cx, cy - s * 0.12f, s * 0.75f, DARK_CLOUD); bolt(c, cx, cy + s * 0.1f, s); drops(c, cx - s * 0.24f, cy + s * 0.2f, s, 1, true); drops(c, cx + s * 0.26f, cy + s * 0.2f, s, 1, true); break;
            case 20: cloud(c, cx, cy - s * 0.12f, s * 0.75f, DARK_CLOUD); bolt(c, cx - s * 0.14f, cy + s * 0.1f, s * 0.9f); bolt(c, cx + s * 0.16f, cy + s * 0.12f, s * 0.9f); break;
            case 21: { Paint p = stroke(BOLT, s * 0.06f); for (int k = 0; k < 6; k++) { float w = s * (0.36f - k * 0.055f); float y = s * (0.2f + k * 0.11f); c.drawLine(cx - w + k * s * 0.02f, y, cx + w + k * s * 0.02f, y, p); } break; }
            case 22: { Paint p = stroke(Color.rgb(255, 90, 80), s * 0.08f); c.drawArc(new RectF(cx - s * 0.26f, cy - s * 0.26f, cx + s * 0.26f, cy + s * 0.26f), 200, 130, false, p); c.drawArc(new RectF(cx - s * 0.26f, cy - s * 0.26f, cx + s * 0.26f, cy + s * 0.26f), 20, 130, false, p); c.drawCircle(cx, cy, s * 0.08f, fill(Color.rgb(255, 90, 80))); break; }
            default: wind(c, cx, cy, s * 0.95f, WIND); break;
        }
        return b;

    }
    private Icons() {}
}
