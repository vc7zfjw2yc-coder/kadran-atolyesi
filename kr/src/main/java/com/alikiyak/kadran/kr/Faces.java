package com.alikiyak.kadran.kr;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Random;

/** Kr'nin iki yuvarlak kadranı; yerleşim iPhone sürümündeki KrFace ile aynıdır. Yönetici: Ali Kıyak */
final class Faces {
    static final int ORANGE = 1, SKY = 2, OWN = 3;
    static final String[] NAMES = {"", "Turuncu saniye", "Hava", "Kendi kadranım"};
    static final String[] INFO = {"", "Saat, tarih, derece ve ibreler canlı", "Hava, derece, saat, tarih, pil ve adım canlı", "Öğeleri, renkleri ve arka planı sen seçersin"};

    static final class Made { byte[] file; Bitmap preview; }

    static Made make(Context c, int face, Wx.State wx, Calendar now) { return make(c, face, face == OWN ? Own.load(c, false) : null, wx, now); }
    static Made make(Context c, int face, Own own, Wx.State wx, Calendar now) { Faces f = new Faces(c.getAssets(), wx, now); f.own = own; return f.run(face); }

    /** Düzenleme ekranı için: yalnız resim, dosya üretilmez. boxes: öğelerin yerleri */
    static Bitmap sketch(Context c, Own own, Wx.State wx, Calendar now, Map<String, RectF> boxes) {
        Faces f = new Faces(c.getAssets(), wx, now); f.own = own; f.fast = true; f.c.drawColor(Color.BLACK); f.own();
        boxes.putAll(f.boxes); return f.shot;
    }
    private Own own; private boolean fast;
    private final Map<String, RectF> boxes = new HashMap<>();

    private static final int S = Dial.SIZE, OR = Color.rgb(240, 120, 36);
    private final AssetManager as; private final Wx.State wx; private final Calendar now;
    private final Bitmap bg = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888);
    private final Canvas c = new Canvas(bg);
    private Bitmap shot; private Canvas sc;
    private final List<Dial.Entry> items = new ArrayList<>();
    private final String hh, mm, dd, temp;
    private final int wd, mo;

    private Faces(AssetManager as, Wx.State wx, Calendar now) {
        this.as = as; this.wx = wx; this.now = now;
        hh = two(Calendar.HOUR_OF_DAY); mm = two(Calendar.MINUTE); dd = two(Calendar.DAY_OF_MONTH);
        wd = now.get(Calendar.DAY_OF_WEEK) - 1; mo = now.get(Calendar.MONTH); temp = String.valueOf(wx.temp);
    }
    private String two(int f) { return String.format(Locale.US, "%02d", now.get(f)); }

    private Made run(int face) {
        c.drawColor(Color.BLACK);
        if (face == ORANGE) orange(); else if (face == SKY) sky(); else own();
        items.add(new Dial.Entry(Dial.BACKGROUND, S, S, 0, 0, one(Dial.raw(px(bg), 0, false)), -1));
        items.add(new Dial.Entry(Dial.PREVIEW, S, S, 0, 0, one(Dial.raw(px(shot), 0, false)), -1));
        Made m = new Made(); m.file = Dial.build(990_000_000 + face, items); m.preview = shot;
        return m;
    }

    // ---- yazı ve öğe yardımcıları

    /** Büyük harf yüksekliği cap olan yazı */
    private Paint font(String file, float cap, int col) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTypeface(Typeface.createFromAsset(as, file)); p.setTextSize(1000);
        Rect r = new Rect(); p.getTextBounds("H", 0, 1, r);
        p.setTextSize(cap * 1000 / r.height()); p.setColor(col);
        return p;
    }
    private static List<byte[]> one(byte[] b) { List<byte[]> l = new ArrayList<>(); l.add(b); return l; }
    private static int[] px(Bitmap b) { int[] p = new int[b.getWidth() * b.getHeight()]; b.getPixels(p, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight()); return p; }
    private static Bitmap bmp(int w, int h) { return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); }
    private void center(String t, Paint f, float x, float base) { c.drawText(t, x - f.measureText(t) / 2, base, f); }

    private int around(int x, int y, int w, int h) {
        int x0 = Math.max(0, x), y0 = Math.max(0, y), x1 = Math.min(S, x + w), y1 = Math.min(S, y + h);
        long r = 0, g = 0, b = 0, n = 0;
        for (int v = y0; v < y1; v++) for (int u = x0; u < x1; u++) { int p = bg.getPixel(u, v); r += Color.red(p); g += Color.green(p); b += Color.blue(p); n++; }
        return n == 0 ? Color.BLACK : Color.rgb((int) (r / n), (int) (g / n), (int) (b / n));
    }
    /** shown: önizlemede çizilecek (kare, x) çiftleri */
    private void add(int type, Bitmap[] fr, int x, int y, int span, int... shown) {
        int w = fr[0].getWidth(), h = fr[0].getHeight();
        for (int i = 0; i < shown.length; i += 2) sc.drawBitmap(fr[shown[i]], shown[i + 1], y, null);
        if (fast) return;
        int u = around(x, y, w * span, h);
        List<byte[]> l = new ArrayList<>();
        for (Bitmap b : fr) l.add(Dial.raw(px(b), u, true));
        items.add(new Dial.Entry(type, w, h, x, y, l, -1));
    }
    /** 14'lük rakam takımı; yazı çizgisi üstten cap + 3 aşağıda */
    private Bitmap[] digits(Paint f, int cap, int cell) {
        int w = cell;
        if (w == 0) { float m = 0; for (int i = 0; i < 10; i++) m = Math.max(m, f.measureText("" + i)); w = (int) Math.ceil(m); }
        Bitmap[] o = new Bitmap[14];
        for (int i = 0; i < 14; i++) {
            String g = Dial.GLYPHS.substring(i, i + 1);
            o[i] = bmp(w, cap + 6);
            new Canvas(o[i]).drawText(g, (w - f.measureText(g)) / 2, cap + 3, f);
        }
        return o;
    }
    /** Yazı çizgisi üstten cap + 8 aşağıda */
    private Bitmap[] words(String[] list, Paint f, int cap, boolean right) {
        float m = 10; for (String t : list) m = Math.max(m, f.measureText(t));
        int w = (int) Math.ceil(m) + 2;
        Bitmap[] o = new Bitmap[list.length];
        for (int i = 0; i < o.length; i++) {
            o[i] = bmp(w, cap + 15);
            new Canvas(o[i]).drawText(list[i], right ? w - 1 - f.measureText(list[i]) : 1, cap + 8, f);
        }
        return o;
    }
    /** align: saatin rakamları dayadığı yan; -1 sol, 0 orta, 1 sağ (derece, saatte görüldü) */
    private void number(int type, Bitmap[] set, int x, int base, int cap, int max, String v, int align) {
        int w = set[0].getWidth(), n = v.length(), x0 = x + (max - n) * w * (align + 1) / 2;
        int[] shown = new int[2 * n];
        for (int i = 0; i < n; i++) { shown[2 * i] = Math.max(0, Dial.GLYPHS.indexOf(v.charAt(i))); shown[2 * i + 1] = x0 + i * w; }
        add(type, set, x, base - cap - 3, max, shown);
    }
    /** Derece işaretinin yeri saatte sabit: −10 ve altı bekleniyorsa üç haneye yer açılır */
    private int tempCells() { return Math.min(wx.temp, wx.lo) <= -10 ? 3 : 2; }
    /** Aynı yedi (on iki) ad iki dil için de yazılır */
    private static String[] twice(String... l) { String[] o = Arrays.copyOf(l, l.length * 2); System.arraycopy(l, 0, o, l.length, l.length); return o; }
    private Bitmap degree(Paint f, int w, int h, int base) { Bitmap b = bmp(w, h); new Canvas(b).drawText("°", 0, base, f); return b; }

    // ---- 1: Turuncu saniye

    private void orange() {
        int W = Color.WHITE;
        Paint tick = Icons.stroke(Color.rgb(48, 48, 48), 2); tick.setStrokeCap(Paint.Cap.BUTT);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            c.drawLine((float) (180 + 150 * Math.sin(a)), (float) (180 - 150 * Math.cos(a)), (float) (180 + 173 * Math.sin(a)), (float) (180 - 173 * Math.cos(a)), tick);
        }
        for (int y : new int[]{111, 92}) c.drawRect(161, y, 167, y + 6, Icons.fill(W));   // iki nokta
        String gid = "Gidole-Regular.ttf";
        center(wx.place, fit(font(gid, 16, W), wx.place, 200), 180, 276);
        begin();
        Bitmap[] big = digits(font("BarlowSemiCondensed-Light.ttf", 45, W), 45, 33);
        number(Dial.HOUR, big, 92, 117, 45, 2, hh, -1);
        number(Dial.MINUTE, big, 170, 117, 45, 2, mm, -1);
        Paint g18 = font(gid, 18, W), g19 = font(gid, 19, W);
        Bitmap[] td = digits(g19, 19, 0);
        int tn = tempCells(), dgx = 236 + tn * td[0].getWidth();
        number(Dial.TEMP, td, 236, 91, 19, tn, temp, 1);
        Bitmap dg = degree(g19, 10, 25, 22);
        add(Dial.TEMP_UNIT, new Bitmap[]{dg, dg}, dgx, 69, 1, 0, dgx);
        Bitmap[] wn = words(twice("PAZ", "PZT", "SAL", "ÇAR", "PER", "CUM", "CMT"), font("Barlow-Bold.ttf", 18, W), 18, false),
                mn = words(twice("OCA", "ŞUB", "MAR", "NİS", "MAY", "HAZ", "TEM", "AĞU", "EYL", "EKİ", "KAS", "ARA"), g18, 18, false),
                od = digits(font(gid, 18, OR), 18, 0);
        int mx = 93 + wn[0].getWidth() + 10, nx = mx + mn[0].getWidth() + 9;
        add(Dial.WEEKDAY, wn, 93, 120, 1, wd, 93);
        add(Dial.MONTH_NAME, mn, mx, 120, 1, mo, mx);
        number(Dial.DAY, od, nx, 146, 18, 2, dd, -1);
        int h = now.get(Calendar.HOUR_OF_DAY), m = now.get(Calendar.MINUTE), s = now.get(Calendar.SECOND), dark = Color.rgb(59, 59, 59);
        hand(Dial.HOUR_HAND, 74, 5, dark, h % 12 * 30 + m / 2f, false);
        hand(Dial.MINUTE_HAND, 108, 4, dark, m * 6, false);
        hand(Dial.SECOND_HAND, 128, 2.6f, OR, s * 6, true);
    }

    /** Dönme noktası ekranın ortası. Göbek saniye ibresinin resmindedir */
    private void hand(int type, int len, float w, int col, float deg, boolean hub) {
        int W = hub ? 26 : 14, p = len + 1; float cx = W / 2f;
        Bitmap b = bmp(W, p + (hub ? 13 : 2)); Canvas k = new Canvas(b);
        k.drawRect(cx - w / 2, 1, cx + w / 2, 1 + len, Icons.fill(col));
        if (hub) { k.drawCircle(cx, p, 11, Icons.fill(Color.rgb(46, 41, 38))); k.drawCircle(cx, p, 7, Icons.fill(col)); }
        if (!fast) items.add(new Dial.Entry(type, W, b.getHeight(), 180, 180, one(Dial.raw(px(b), 0, true)), p));
        sc.save(); sc.translate(180, 180); sc.rotate(deg);
        sc.drawBitmap(b, -cx, -p, new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG)); sc.restore();
    }

    // ---- 2: Hava

    private void sky() {
        int W = Color.WHITE;
        String reg = "Inter-Regular.otf", light = "InterDisplay-Light.otf", med = "InterDisplay-Medium.otf", semi = "InterDisplay-SemiBold.otf";
        paintSky();
        c.drawColor(Color.argb(61, 0, 0, 0));
        center(wx.place, fit(font(reg, 17, W), wx.place, 210), 180, 52);
        c.drawText("adım", 257, 287, font(reg, 11, Color.rgb(219, 219, 219)));
        Paint big = font(light, 66, W);
        float m = 0; for (int i = 0; i < 10; i++) m = Math.max(m, big.measureText("" + i));
        int bw = (int) Math.ceil(m), x0 = 180 - (4 * bw + 22) / 2;
        for (int y : new int[]{202, 169}) c.drawCircle(x0 + 2 * bw + 11, y + 5, 5, Icons.fill(W));
        begin();
        Bitmap[] set = digits(big, 66, bw);
        number(Dial.HOUR, set, x0, 214, 66, 2, hh, -1);
        number(Dial.MINUTE, set, x0 + 2 * bw + 22, 214, 66, 2, mm, -1);
        // resmin sırası = gönderilen hava durumu (Wx.kind): 1 güneşli, 2 bulutlu, 3 kapalı, 4 sağanak, 5 fırtına, 6 karla karışık, 7 hafif, 8 kuvvetli yağmur, 9 kar, 10 kum, 11 pus, 12 rüzgâr
        boolean day = wx.day(now);
        int[] ids = {2, day ? 18 : 1, day ? 11 : 12, 2, 16, 19, 17, 14, 9, 15, 4, 4, 23, 2, 2, 2};
        Bitmap[] icons = new Bitmap[16];
        for (int i = 0; i < 16; i++) icons[i] = Icons.icon(ids[i], 54);
        add(Dial.WEATHER, icons, 104, 72, 1, Wx.kind(wx.code), 104);
        Paint tf = font(light, 38, W);
        Bitmap[] td = digits(tf, 38, 0);
        number(Dial.TEMP, td, 170, 118, 38, tempCells(), temp, 1);
        Bitmap dg = degree(tf, 24, 58, 55);
        int dx = 170 + tempCells() * td[0].getWidth() + 1;
        add(Dial.TEMP_UNIT, new Bitmap[]{dg, dg}, dx, 63, 1, 0, dx);
        // Cum 25 Ara
        Paint f = font(med, 17, W);
        Bitmap[] dn = digits(f, 17, 0), wn = words(twice("Paz", "Pzt", "Sal", "Çar", "Per", "Cum", "Cmt"), f, 18, true),
                mn = words(twice("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara"), f, 18, false);
        int dw = dn[0].getWidth(), x1 = 180 - dw, wx1 = x1 - 7 - wn[0].getWidth();
        add(Dial.WEEKDAY, wn, wx1, 222, 1, wd, wx1);
        number(Dial.DAY, dn, x1, 248, 17, 2, dd, -1);
        add(Dial.MONTH_NAME, mn, 180 + dw + 7, 222, 1, mo, 180 + dw + 7);
        // pil: 5 kademe
        Bitmap[] bat = new Bitmap[5];
        for (int i = 0; i < 5; i++) bat[i] = battery(i, W, 1, 38, 18);
        add(Dial.BATTERY, bat, 92, 271, 1, 4, 92);
        Bitmap[] sn = digits(font(semi, 15, W), 15, 0);
        number(Dial.BATTERY_NUM, sn, 132, 287, 15, 3, "83", 0);
        number(Dial.STEPS, sn, 182, 287, 15, 5, "6248", 0);
    }

    /** Gökyüzü resminin adı; açık gece ve açık akşamda resim yok, çizilir */
    private static String photo(Wx.State wx, Calendar now) {
        int code = wx.code;
        boolean clear = code == 0, partly = code == 1 || code == 2, rain = code >= 51 && code <= 67 || code >= 80 && code <= 82 || code >= 95;
        if (wx.twilight(now)) return clear ? null : partly ? "aksam_parcali" : "aksam_bulutlu";
        if (wx.day(now)) return clear ? "gunduz_gunesli" : partly ? "gunduz_parcali" : rain ? "gunduz_yagmurlu" : "gunduz_bulutlu";
        return clear ? null : partly ? "gece_parcali" : "gece_bulutlu";
    }
    /** Kadranın yer adı dışında sabit çizilen hali: değişirse kadranın yenilenmesi gerekir */
    static String look(int face, Own own, Wx.State wx, Calendar now) {
        String cells = Math.min(wx.temp, wx.lo) <= -10 ? "3" : "2";
        if (face == OWN) return (own.has("derece") ? cells : "") + (own.ground == Own.SKY ? "|" + photo(wx, now) + wx.twilight(now) : "")
                + (own.has("hava") ? wx.day(now) ? "g" : "n" : "");
        return face == ORANGE ? cells : cells + "|" + photo(wx, now) + "|" + (wx.day(now) ? "g" : "n") + (wx.twilight(now) ? "a" : "");
    }

    /** Kadranda yazan yer; yazmıyorsa boş (yer değişince boşuna yenilenmesin) */
    static String place(int face, Own own, Wx.State wx) { return face == OWN && !own.has("yer") ? "" : wx.place; }

    // ---- 3: kendi kadranım

    private void own() {
        if (own.ground == Own.SKY) paintSky();
        else if (own.ground == Own.PHOTO && own.picture() != null) {
            Bitmap p = own.picture();
            float k = own.zoom * S / Math.min(p.getWidth(), p.getHeight()), w = p.getWidth() * k, h = p.getHeight() * k;
            float x = Math.max(S - w, Math.min(0, (S - w) / 2 + own.px)), y = Math.max(S - h, Math.min(0, (S - h) / 2 + own.py));
            c.drawBitmap(p, null, new RectF(x, y, x + w, y + h), new Paint(Paint.FILTER_BITMAP_FLAG));
        } else {
            int[] g = Own.GROUNDS[own.ground < Own.GROUNDS.length ? own.ground : 0];
            Paint p = new Paint(Paint.DITHER_FLAG); p.setColor(g[0]);
            if (g.length > 1) p.setShader(new LinearGradient(0, 0, 0, S, g[0], g[1], Shader.TileMode.CLAMP));
            c.drawRect(0, 0, S, S, p);
        }
        if (own.dim > 0) c.drawColor(Color.argb(own.dim * 255 / 100, 0, 0, 0));
        // önce zemine işlenen parçalar, sonra canlı öğeler, en üstte ibreler
        for (Own.El e : own.els) if (e.on) el(e, true);
        begin();
        for (Own.El e : own.els) if (e.on && !e.fixed()) el(e, false);
        if (own.has("ibre")) hands(own.get("ibre"));
    }
    /** Öğenin sol üst köşesi; ekrandan taşmaz */
    private int[] spot(Own.El e, float w, float h) {
        int x = Math.round(Math.max(0, Math.min(S - w, e.x - w / 2))), y = Math.round(Math.max(0, Math.min(S - h, e.y - h / 2)));
        boxes.put(e.k, new RectF(x, y, x + w, y + h));
        return new int[]{x, y};
    }
    private static int digit(Paint f) { float m = 0; for (int i = 0; i < 10; i++) m = Math.max(m, f.measureText("" + i)); return (int) Math.ceil(m); }

    /** Canlı öğenin yaklaşık genişliği */
    private float span(String k, Paint f, int cap) {
        int d = digit(f);
        switch (k) {
            case "tarih": return 2 * d + 2 * Math.max(4, cap * 2 / 5) + f.measureText("Cmt") * 1.1f + Math.max(f.measureText("Haz"), f.measureText("Ağu")) * 1.1f + 8;
            case "derece": return tempCells() * d + f.measureText("°") + 3;
            case "pil": return 38 * (cap + 3) / 18f + 3 * d + 2;
            case "adim": return 5 * d;
            case "nabiz": return cap * 1.05f + 4 + 3 * d;
            default: return 0;
        }
    }

    /** still: zemine çizilen kısım; değilse saatin canlı değiştirdiği kısım */
    private void el(Own.El e, boolean still) {
        int cap = e.size, col = e.color;
        if (e.k.equals("cizgi")) {
            if (!still) return;
            Paint t = Icons.stroke(col, 3); t.setStrokeCap(Paint.Cap.BUTT);
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6; float in = 174 - (i % 3 == 0 ? 24 : 15) * e.size / 100f; t.setStrokeWidth(i % 3 == 0 ? 5 : 3);
                c.drawLine((float) (180 + in * Math.sin(a)), (float) (180 - in * Math.cos(a)), (float) (180 + 174 * Math.sin(a)), (float) (180 - 174 * Math.cos(a)), t);
            }
            return;
        }
        if (e.k.equals("ibre")) return;
        if (e.k.equals("hava")) {
            int[] p = spot(e, cap, cap);
            if (still) return;
            boolean day = wx.day(now);
            int[] ids = {2, day ? 18 : 1, day ? 11 : 12, 2, 16, 19, 17, 14, 9, 15, 4, 4, 23, 2, 2, 2};
            Bitmap[] ic = new Bitmap[16]; for (int i = 0; i < 16; i++) ic[i] = Icons.icon(ids[i], cap);
            add(Dial.WEATHER, ic, p[0], p[1], 1, Wx.kind(wx.code), p[0]);
            return;
        }
        Paint f = font(Own.FONTS[e.font], cap, col);
        while (cap > 9 && span(e.k, f, cap) > 350) f = font(Own.FONTS[e.font], --cap, col);   // ekrandan geniş olmasın
        switch (e.k) {
            case "yer": case "yazi": {
                String t = e.k.equals("yer") ? wx.place : e.text;
                if (t.isEmpty()) return;
                fit(f, t, 330); int[] p = spot(e, f.measureText(t), cap * 1.5f);
                if (still) c.drawText(t, p[0], p[1] + cap * 1.22f, f);
                return;
            }
            case "saat": {
                while (!e.tall && 4 * digit(f) + cap * 0.33f > 350 || e.tall && 2 * cap + 24 > 340) f = font(Own.FONTS[e.font], --cap, col);
                int bw = digit(f), gap = Math.max(8, Math.round(cap * (e.tall ? 0.16f : 0.33f)));
                int[] p = e.tall ? spot(e, 2 * bw, 2 * (cap + 6) + gap) : spot(e, 4 * bw + gap, cap + 6);
                if (still) {
                    if (!e.tall) for (float y : new float[]{0.3f, 0.76f}) c.drawCircle(p[0] + 2 * bw + gap / 2f, p[1] + 3 + cap * y, Math.max(2, cap * 0.075f), Icons.fill(col));
                    return;
                }
                Bitmap[] s = digits(f, cap, bw); int b = p[1] + 3 + cap;
                number(Dial.HOUR, s, p[0], b, cap, 2, hh, -1);
                if (e.tall) number(Dial.MINUTE, s, p[0], b + cap + 6 + gap, cap, 2, mm, -1); else number(Dial.MINUTE, s, p[0] + 2 * bw + gap, b, cap, 2, mm, -1);
                return;
            }
            case "tarih": {
                Bitmap[] wn = words(twice("Paz", "Pzt", "Sal", "Çar", "Per", "Cum", "Cmt"), f, cap, true),
                        mn = words(twice("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara"), f, cap, false);
                int dw = digit(f), g = Math.max(4, cap * 2 / 5), a = wn[0].getWidth(), m = mn[0].getWidth();
                int[] p = spot(e, a + 2 * g + 2 * dw + m, cap + 15);
                if (still) return;
                add(Dial.WEEKDAY, wn, p[0], p[1], 1, wd, p[0]);
                number(Dial.DAY, digits(f, cap, dw), p[0] + a + g, p[1] + cap + 8, cap, 2, dd, -1);
                add(Dial.MONTH_NAME, mn, p[0] + a + 2 * g + 2 * dw, p[1], 1, mo, p[0] + a + 2 * g + 2 * dw);
                return;
            }
            case "derece": {
                int n = tempCells(), dw = digit(f), uw = (int) Math.ceil(f.measureText("°")) + 2;
                int[] p = spot(e, n * dw + uw, cap + 6);
                if (still) return;
                number(Dial.TEMP, digits(f, cap, dw), p[0], p[1] + 3 + cap, cap, n, temp, 1);
                Bitmap u = degree(f, uw, cap + 6, cap + 3);
                add(Dial.TEMP_UNIT, new Bitmap[]{u, u}, p[0] + n * dw, p[1], 1, 0, p[0] + n * dw);
                return;
            }
            case "pil": {
                float k = (cap + 3) / 18f; int iw = Math.round(38 * k), ih = Math.round(18 * k), dw = digit(f);
                int[] p = spot(e, iw + 3 * dw, cap + 6);
                if (still) return;
                Bitmap[] bat = new Bitmap[5];
                for (int i = 0; i < 5; i++) bat[i] = battery(i, col, k, iw, ih);
                add(Dial.BATTERY, bat, p[0], p[1] + (cap + 6 - ih) / 2, 1, 4, p[0]);
                number(Dial.BATTERY_NUM, digits(f, cap, dw), p[0] + iw, p[1] + 3 + cap, cap, 3, "83", 0);
                return;
            }
            case "adim": {
                int dw = digit(f), lc = Math.max(9, Math.round(cap * 0.62f));
                Paint l = font(Own.FONTS[e.font], lc, col); l.setAlpha(200);
                int[] p = spot(e, 5 * dw, cap + 6 + lc * 1.7f);
                if (still) { center("adım", l, p[0] + 2.5f * dw, p[1] + cap + 6 + lc * 1.25f); return; }
                number(Dial.STEPS, digits(f, cap, dw), p[0], p[1] + 3 + cap, cap, 5, "6248", 0);
                return;
            }
            case "nabiz": {
                int dw = digit(f); float r = cap * 1.05f;
                int[] p = spot(e, r + 3 + 3 * dw, cap + 6);
                if (still) {
                    Path h = new Path(); float x = p[0], y = p[1] + 3 + (cap - r) / 2;
                    h.moveTo(x + r / 2, y + r * 0.95f); h.cubicTo(x - r * 0.35f, y + r * 0.4f, x + r * 0.12f, y - r * 0.2f, x + r / 2, y + r * 0.25f);
                    h.cubicTo(x + r * 0.88f, y - r * 0.2f, x + r * 1.35f, y + r * 0.4f, x + r / 2, y + r * 0.95f);
                    c.drawPath(h, Icons.fill(Color.rgb(255, 77, 90))); return;
                }
                number(Dial.HEART, digits(f, cap, dw), Math.round(p[0] + r + 3), p[1] + 3 + cap, cap, 3, "72", 0);
            }
        }
    }
    private void hands(Own.El e) {
        float k = e.size / 100f; int h = now.get(Calendar.HOUR_OF_DAY), m = now.get(Calendar.MINUTE);
        hand(Dial.HOUR_HAND, Math.round(74 * k), 7, e.color, h % 12 * 30 + m / 2f, false);
        hand(Dial.MINUTE_HAND, Math.round(110 * k), 5, e.color, m * 6, false);
        hand(Dial.SECOND_HAND, Math.round(128 * k), 2.6f, e.color2, now.get(Calendar.SECOND) * 6, true);
    }
    private static Bitmap battery(int i, int col, float k, int w, int h) {
        Bitmap b = bmp(w, h); Canvas q = new Canvas(b); q.scale(k, k);
        q.drawRoundRect(1, 1, 33, 17, 5, 5, Icons.stroke(col, 1.6f)); q.drawRect(34, 6, 36, 12, Icons.fill(col));
        q.drawRoundRect(4, 4, 4 + 26f * (i + 1) / 5, 14, 2.5f, 2.5f, Icons.fill(i == 0 ? Color.rgb(255, 77, 64) : Color.rgb(74, 222, 110)));
        return b;
    }

    /** Gönderildiği andaki gökyüzü (iPhone sürümündeki resimler). 410×502 resmin ortası kullanılır */
    private void paintSky() {
        int code = wx.code;
        boolean day = wx.day(now), twi = wx.twilight(now), clear = code == 0, partly = code == 1 || code == 2;
        c.save(); c.translate(-25, -56);
        String n = photo(wx, now);
        Bitmap im = null;
        if (n != null) try (InputStream in = as.open("hw_" + n + ".jpg")) { im = BitmapFactory.decodeStream(in); } catch (Exception ignored) {}
        if (im != null) c.drawBitmap(im, null, new RectF(0, 0, 410, 502), new Paint(Paint.FILTER_BITMAP_FLAG));
        else {
            int[] cols = twi ? new int[]{Color.rgb(84, 86, 140), Color.rgb(150, 120, 150), Color.rgb(200, 140, 110)}
                    : new int[]{Color.rgb(16, 24, 52), Color.rgb(29, 39, 71), Color.rgb(44, 56, 92)};
            Paint p = new Paint(); p.setShader(new LinearGradient(0, 0, 0, 502, cols, new float[]{0, 0.45f, 1}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, 410, 502, p);
            if (!twi) {
                Random r = new Random(3);
                for (int i = 0; i < 80; i++) c.drawCircle(r.nextFloat() * 410, r.nextFloat() * 250, 0.4f + r.nextFloat() * 0.7f, Icons.fill(Color.argb(90 + r.nextInt(130), 255, 255, 255)));
            }
        }
        if ((clear || partly) && (twi ? clear : !day)) {   // hilal
            float r = twi ? 18 : 24;
            Path disk = new Path(), cut = new Path();
            disk.addCircle(335, 174, r, Path.Direction.CW); cut.addCircle(335 + r * 0.5f, 174 - r * 0.1f, r * 0.95f, Path.Direction.CW);
            disk.op(cut, Path.Op.DIFFERENCE); c.drawPath(disk, Icons.fill(Color.rgb(245, 245, 240)));
        }
        c.restore();
    }

    /** Uzun yer adı ekrana sığana kadar küçülür */
    private static Paint fit(Paint p, String t, float max) { float w = p.measureText(t); if (w > max) p.setTextSize(p.getTextSize() * max / w); return p; }
    private void begin() { shot = bg.copy(Bitmap.Config.ARGB_8888, true); sc = new Canvas(shot); }
}
