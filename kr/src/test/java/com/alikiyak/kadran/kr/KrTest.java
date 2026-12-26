package com.alikiyak.kadran.kr;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Calendar;
import java.util.List;

/** Kadranları gerçek Android çizimiyle üretir, dosyayı denetler ve kr/build/kr-out içine koyar */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w384dp-h832dp-xhdpi")
public class KrTest {
    private static File out(String n) { File d = new File("build/kr-out"); d.mkdirs(); return new File(d, n); }
    private static void png(Bitmap b, String n) throws Exception { try (FileOutputStream o = new FileOutputStream(out(n))) { b.compress(Bitmap.CompressFormat.PNG, 100, o); } }
    private static Wx.State st(int temp, int code, int lo) { Wx.State s = new Wx.State(); s.temp = temp; s.code = code; s.lo = lo; s.hi = temp + 4; s.rise = "07:50"; s.set = "17:20"; return s; }

    @Test public void faces() throws Exception {
        android.content.Context as = RuntimeEnvironment.getApplication();
        Object[][] cases = {{"a", st(-12, 3, -12), 18, 50}, {"b", st(7, 0, 1), 13, 8}, {"c", st(4, 0, -2), 21, 34}, {"d", st(9, 2, 3), 17, 45}, {"e", st(5, 63, 2), 11, 11}};
        for (Object[] k : cases) for (int f = 1; f <= 2; f++) {
            Calendar c = Calendar.getInstance(); c.set(2026, Calendar.DECEMBER, 25, (int) k[2], (int) k[3], 25);
            Faces.Made m = Faces.make(as, f, (Wx.State) k[1], c);
            assertNull(Dial.problem(m.file));
            assertTrue(m.file.length > 40_000);
            png(m.preview, "kr" + f + k[0] + ".png");
            try (FileOutputStream o = new FileOutputStream(out("kr" + f + k[0] + ".bin"))) { o.write(m.file); }
        }
    }

    @Test public void weatherPackets() {
        Wx.State s = st(-2, 61, -5); s.hi = 4;
        s.days.add(new int[]{3, 4, -5});
        for (int i = 0; i < 6; i++) s.days.add(new int[]{71, i, -i});
        List<byte[]> p = Wx.packets(s);
        assertEquals("CB01070082048500" + "0000000000000000000000", Link.hex(p.get(0)));
        assertEquals("CB02" + "09000000" + "09000181" + "09000282" + "09000383", Link.hex(p.get(1)));
        assertEquals("CB03" + "09000484" + "09000585", Link.hex(p.get(2)));
    }

    @Test public void autoDial() {
        android.content.SharedPreferences p = RuntimeEnvironment.getApplication().getSharedPreferences("t", 0);
        long m = 60_000L, t = System.currentTimeMillis();
        assertTrue(!WxJob.due(p, "Mamak", "x", t));   // elle gönderilmeden başlamaz
        Calendar noon = Calendar.getInstance(); noon.set(2026, Calendar.DECEMBER, 26, 12, 0, 0);
        Calendar night = (Calendar) noon.clone(); night.set(Calendar.HOUR_OF_DAY, 21);
        Wx.State s = st(9, 3, 4); s.place = "Altındağ, Gültepe";
        String look = Faces.look(Faces.SKY, null, s, noon);
        WxJob.sent(p, Faces.SKY, null, s, noon); p.edit().putLong("dialAt", t).apply();
        assertTrue(!WxJob.due(p, s.place, look, t + 90 * m));
        assertTrue(!WxJob.due(p, s.place, Faces.look(Faces.SKY, null, s, night), t + 30 * m));   // saat dolmadı
        assertTrue(WxJob.due(p, s.place, Faces.look(Faces.SKY, null, s, night), t + 61 * m));
        assertTrue(!WxJob.due(p, "Mamak", look, t + 90 * m));    // yeni yer ilk kez görüldü
        assertTrue(!WxJob.due(p, "Çankaya", look, t + 120 * m)); // hâlâ yolda
        assertTrue(WxJob.due(p, "Çankaya", look, t + 150 * m));  // yerleşti
        assertEquals(Faces.look(Faces.ORANGE, null, s, noon), Faces.look(Faces.ORANGE, null, s, night));
    }

    @Test public void templates() throws Exception {
        com.alikiyak.kadran.FaceRenderer.init(RuntimeEnvironment.getApplication().getAssets());
        com.alikiyak.kadran.FaceRenderer.Design d = new com.alikiyak.kadran.FaceRenderer.Design();
        for (int i = 0; i < com.alikiyak.kadran.FaceRenderer.TEMPLATES.length; i++) {
            d.template = i;
            png(com.alikiyak.kadran.FaceRenderer.compose(com.alikiyak.kadran.FaceRenderer.layout(d)), String.format("ks%02d.png", i));
            if (i == 5) for (d.font = 1; d.font < com.alikiyak.kadran.FaceRenderer.FONTS.length; d.font++) png(com.alikiyak.kadran.FaceRenderer.compose(com.alikiyak.kadran.FaceRenderer.layout(d)), "analog" + d.font + ".png");
            d.font = 0;
        }
    }

    @Test public void own() throws Exception {
        android.content.Context x = RuntimeEnvironment.getApplication();
        Calendar c = Calendar.getInstance(); c.set(2026, Calendar.DECEMBER, 26, 10, 9, 36);
        Wx.State s = st(9, 0, 4); s.place = "Altındağ, Gültepe";
        Own a = new Own();
        Own b = new Own(); b.ground = 6; for (String k : new String[]{"pil", "adim", "derece"}) b.get(k).on = false;
        Own.El t = b.get("saat"); t.tall = true; t.font = 5; t.size = 110; t.y = 178; t.color = 0xFFFFC43C; b.get("tarih").y = 330; b.get("tarih").size = 18; b.get("yer").y = 26; b.get("yer").size = 14;
        Own d = new Own(); d.ground = 1; for (String k : new String[]{"ibre", "cizgi", "nabiz", "hava"}) d.get(k).on = true;
        d.get("saat").on = false; d.get("yer").y = 250; d.get("tarih").y = 225; d.get("adim").on = false; d.get("pil").on = false; d.get("hava").y = 95; d.get("hava").x = 150; d.get("derece").x = 212; d.get("nabiz").y = 285;
        Own e = new Own(); e.ground = Own.SKY; for (Own.El q : e.els) q.on = true; e.get("ibre").on = false; e.get("cizgi").on = false; e.get("yazi").text = "İyi günler Ali"; e.get("nabiz").y = 300; e.get("yazi").y = 335; e.dim = 20;
        // fotoğraf yerine gürültülü resim: en büyük dosya
        java.io.File f = new java.io.File(x.getFilesDir(), "own.jpg"); f.getParentFile().mkdirs();
        Bitmap n = Bitmap.createBitmap(900, 1200, Bitmap.Config.ARGB_8888); java.util.Random r = new java.util.Random(1);
        for (int i = 0; i < 1080000; i++) n.setPixel(i % 900, i / 900, 0xFF000000 | r.nextInt(0xFFFFFF)); try (FileOutputStream o = new FileOutputStream(f)) { n.compress(Bitmap.CompressFormat.JPEG, 92, o); }
        Own g = new Own(); g.ground = Own.PHOTO; g.zoom = 1.4f; g.photo = f; for (Own.El q : g.els) { q.on = true; q.size = q.max(); }
        Own[] all = {a, b, d, e, g};
        for (int i = 0; i < all.length; i++) {
            Own o = Own.parse(all[i].json(), f);
            Faces.Made m = Faces.make(x, Faces.OWN, o, s, c);
            System.out.println("OWN " + i + " " + m.file.length + " " + Dial.problem(m.file));
            assertNull(Dial.problem(m.file));
            java.util.Map<String, android.graphics.RectF> bx = new java.util.HashMap<>();
            assertTrue(Faces.sketch(x, o, s, c, bx).sameAs(m.preview));
            png(m.preview, "own" + i + ".png");
            try (FileOutputStream q = new FileOutputStream(out("own" + i + ".bin"))) { q.write(m.file); }
        }
        f.delete();
    }
    private static void editor() throws Exception {
        android.app.Activity a = Robolectric.buildActivity(Editor.class).setup().get();
        Thread.sleep(3000); org.robolectric.shadows.ShadowLooper.idleMainLooper();
        View v = ((android.view.ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0);
        v.measure(View.MeasureSpec.makeMeasureSpec(768, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2200, View.MeasureSpec.EXACTLY)); v.layout(0, 0, 768, 2200);
        // saati sürükle
        View st = ((android.view.ViewGroup) v).getChildAt(1); float k = st.getWidth() / 360f; String before = Own.load(a, false).json();
        for (int[] m : new int[][]{{0, 180, 160}, {2, 178, 170}, {2, 160, 190}, {1, 160, 190}}) st.dispatchTouchEvent(android.view.MotionEvent.obtain(0, 0, m[0], m[1] * k, m[2] * k, 0));
        assertTrue(!before.equals(Own.load(a, false).json())); assertEquals(190, Own.load(a, false).get("saat").y, 1);
        Thread.sleep(1500); org.robolectric.shadows.ShadowLooper.idleMainLooper();
        Bitmap b = Bitmap.createBitmap(768, 2200, Bitmap.Config.ARGB_8888); v.draw(new Canvas(b)); png(b, "tasarla.png");
    }

    @Test public void screens() throws Exception {
        org.robolectric.Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions("android.permission.BLUETOOTH_CONNECT", "android.permission.BLUETOOTH_SCAN", "android.permission.ACCESS_COARSE_LOCATION");
        shot(Home.class, "acilis.png");
        shot(Probe.class, "tani.png");
        shot(MainActivity.class, "ekran.png");
        editor();
        shot(com.alikiyak.kadran.MainActivity.class, "kspro.png");
    }
    private static void shot(Class<? extends android.app.Activity> k, String name) throws Exception {
        android.app.Activity a = Robolectric.buildActivity(k).setup().get();
        Thread.sleep(6000);
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        android.view.ViewGroup sv = (android.view.ViewGroup) ((android.view.ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0);
        View col = sv.getChildAt(0);
        col.measure(View.MeasureSpec.makeMeasureSpec(768, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        col.layout(0, 0, 768, col.getMeasuredHeight());
        Bitmap b = Bitmap.createBitmap(768, col.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b); c.drawColor(0xFF07070A); col.draw(c);
        png(b, name);
    }
}
