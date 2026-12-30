package com.alikiyak.kadran.kr;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/** Kullanıcının kendi tasarladığı Kr kadranı. Yönetici: Ali Kıyak */
final class Own {
    static final String[] KINDS = {"saat", "tarih", "derece", "hava", "pil", "adim", "nabiz", "yer", "yazi", "ibre", "cizgi"};
    static final String[] NAMES = {"Saat", "Tarih", "Derece", "Hava simgesi", "Pil", "Adım", "Nabız", "Yer adı", "Kendi yazım", "İbreler", "Saat çizgileri"};
    static final String[] FONTS = {"InterDisplay-Light.otf", "InterDisplay-SemiBold.otf", "BarlowSemiCondensed-Light.ttf", "Barlow-Bold.ttf", "Gidole-Regular.ttf",
            "fonts/Anton-Regular.ttf", "fonts/AnonymousPro-Bold.ttf", "fonts/CrimsonText-Bold.ttf"};
    static final String[] FONT_NAMES = {"İnce", "Kalın", "Dar ince", "Yuvarlak kalın", "Sade", "Dev", "Daktilo", "Kitap"};
    static final int[] COLORS = {0xFFFFFFFF, 0xFFB9BCC6, 0xFF6E727E, 0xFFF0782A, 0xFFFFC43C, 0xFFFF4D4D, 0xFFFF5FA8, 0xFF9B7BFF, 0xFF4DA3FF, 0xFF45D6E8, 0xFF4ADE6E, 0xFFB6E34B, 0xFF1A1A1A};
    /** Tek renk ya da yukarıdan aşağı geçiş */
    static final int[][] GROUNDS = {{0xFF000000}, {0xFF16181D}, {0xFF0B1B3A}, {0xFF102A1E}, {0xFF3A0F16}, {0xFFF1EEE6},
            {0xFF1B1140, 0xFF6A2C8C}, {0xFF0A2A5E, 0xFF3C8DD9}, {0xFF2B1330, 0xFFE07A4B}, {0xFF062B2B, 0xFF1F9C86}, {0xFF000000, 0xFF3A3D47}, {0xFF3A0A2A, 0xFFE0457B}};
    static final int PHOTO = 100, SKY = 101;

    static final class El {
        String k, text = ""; boolean on; float x = 180, y = 180; int size = 24, color = Color.WHITE, color2 = 0xFFF0782A, font;
        boolean tall;   // saat: rakamlar alt alta
        El(String k) { this.k = k; }
        El at(float x, float y, int size, int font, boolean on) { this.x = x; this.y = y; this.size = size; this.font = font; this.on = on; return this; }
        String name() { for (int i = 0; i < KINDS.length; i++) if (KINDS[i].equals(k)) return NAMES[i]; return k; }
        boolean fixed() { return k.equals("ibre") || k.equals("cizgi"); }
        boolean written() { return !fixed() && !k.equals("hava"); }
        int min() { return k.equals("saat") ? 28 : k.equals("hava") ? 30 : fixed() ? 50 : 11; }
        int max() { return k.equals("saat") ? 120 : k.equals("hava") ? 130 : fixed() ? 130 : 60; }
    }

    int ground = 0, dim = 0; float zoom = 1, px = 0, py = 0;   // px, py: fotoğrafın kayması
    final List<El> els = new ArrayList<>();
    File photo;

    Own() {
        els.add(new El("saat").at(180, 160, 66, 0, true));
        els.add(new El("tarih").at(180, 222, 17, 1, true));
        els.add(new El("derece").at(180, 92, 26, 0, true));
        els.add(new El("hava").at(120, 92, 48, 0, false));
        els.add(new El("pil").at(120, 272, 15, 1, true));
        els.add(new El("adim").at(228, 274, 16, 1, true));
        els.add(new El("nabiz").at(180, 318, 15, 1, false));
        els.add(new El("yer").at(180, 46, 16, 1, true));
        els.add(new El("yazi").at(180, 318, 16, 1, false));
        els.add(new El("ibre").at(180, 180, 100, 0, false));
        els.add(new El("cizgi").at(180, 180, 100, 0, false));
        get("yazi").text = "Yazım"; get("cizgi").color = 0xFF6E727E;
    }
    El get(String k) { for (El e : els) if (e.k.equals(k)) return e; throw new IllegalArgumentException(k); }
    boolean has(String k) { return get(k).on; }

    String json() {
        try {
            JSONArray a = new JSONArray();
            for (El e : els) a.put(new JSONObject().put("k", e.k).put("on", e.on).put("x", e.x).put("y", e.y).put("size", e.size).put("color", e.color)
                    .put("color2", e.color2).put("font", e.font).put("tall", e.tall).put("text", e.text));
            return new JSONObject().put("ground", ground).put("dim", dim).put("zoom", zoom).put("px", px).put("py", py).put("els", a).toString();
        } catch (JSONException x) { return "{}"; }
    }
    static Own parse(String s, File photo) {
        Own o = new Own(); o.photo = photo;
        if (s != null) try {
            JSONObject j = new JSONObject(s);
            o.ground = j.getInt("ground"); o.dim = j.getInt("dim"); o.zoom = (float) j.getDouble("zoom"); o.px = (float) j.getDouble("px"); o.py = (float) j.getDouble("py");
            JSONArray a = j.getJSONArray("els");
            for (int i = 0; i < a.length(); i++) {
                JSONObject q = a.getJSONObject(i); El e = o.get(q.getString("k"));
                e.on = q.getBoolean("on"); e.x = (float) q.getDouble("x"); e.y = (float) q.getDouble("y"); e.size = q.getInt("size"); e.color = q.getInt("color");
                e.color2 = q.getInt("color2"); e.font = Math.min(q.getInt("font"), FONTS.length - 1); e.tall = q.getBoolean("tall"); e.text = q.getString("text");
            }
        } catch (Exception x) { o = new Own(); o.photo = photo; }
        return o;
    }

    private static File file(Context c, boolean sent) { return new File(c.getFilesDir(), sent ? "own_sent.jpg" : "own.jpg"); }
    /** sent: saate en son gönderilen hali (arka planda yenilenen odur, yarım kalan düzenleme gitmez) */
    static Own load(Context c, boolean sent) { return parse(Wx.prefs(c).getString(sent ? "ownSent" : "own", null), file(c, sent)); }
    void save(Context c) { Wx.prefs(c).edit().putString("own", json()).apply(); }
    static void markSent(Context c, Own o) {
        SharedPreferences.Editor e = Wx.prefs(c).edit().putString("ownSent", o.json());
        try { if (o.ground == PHOTO) Files.copy(file(c, false).toPath(), file(c, true).toPath(), StandardCopyOption.REPLACE_EXISTING); } catch (Exception ignored) {}
        e.apply();
    }

    private static Bitmap cache; private static String cacheKey;
    synchronized Bitmap picture() {
        if (photo == null || !photo.exists()) return null;
        String k = photo.getPath() + photo.lastModified();
        if (!k.equals(cacheKey)) { cache = BitmapFactory.decodeFile(photo.getPath()); cacheKey = k; }
        return cache;
    }
}
