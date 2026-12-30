package com.alikiyak.kadran.kr;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;
import android.os.CancellationSignal;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Hava: Open-Meteo'dan alınır, saate 33F1'e CB 01 (bugün), CB 02 (2–5. gün), CB 03 (6–7. gün) olarak gider.
 * Yönetici: Ali Kıyak
 */
final class Wx {
    /** Son bilinen hava. days: {kod, en yüksek, en düşük} */
    static final class State {
        int temp = 20, code = 2, lo = 10, hi = 22;
        String place = "Mamak", rise = "", set = "";
        long at;
        final List<int[]> days = new ArrayList<>();

        private static int mins(String t) { try { return Integer.parseInt(t.substring(0, 2)) * 60 + Integer.parseInt(t.substring(3, 5)); } catch (Exception e) { return -1; } }
        private static int mins(Calendar c) { return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE); }
        boolean day(Calendar c) { int r = mins(rise), s = mins(set), m = mins(c); return r < 0 || s < 0 ? m >= 420 && m < 1080 : m >= r && m < s; }
        boolean twilight(Calendar c) { int r = mins(rise), s = mins(set), m = mins(c); return r >= 0 && s >= 0 && (m >= s && m < s + 60 || m >= r - 60 && m < r); }
        String text() { return temp + "°, " + name(code); }
        String key() { return temp + "|" + kind(code) + "|" + hi + "|" + lo; }
        boolean fresh() { return at > 0 && System.currentTimeMillis() - at < 3 * 3600_000L; }
    }

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("kr", Context.MODE_PRIVATE); }

    static State load(Context c) {
        State s = new State();
        try {
            String j = prefs(c).getString("wx", null);
            if (j == null) return s;
            JSONObject o = new JSONObject(j);
            s.temp = o.getInt("temp"); s.code = o.getInt("code"); s.lo = o.getInt("lo"); s.hi = o.getInt("hi");
            s.place = o.getString("place"); s.rise = o.getString("rise"); s.set = o.getString("set"); s.at = o.getLong("at");
            JSONArray d = o.getJSONArray("days");
            for (int i = 0; i < d.length(); i++) { JSONArray a = d.getJSONArray(i); s.days.add(new int[]{a.getInt(0), a.getInt(1), a.getInt(2)}); }
        } catch (Exception e) { return new State(); }
        return s;
    }
    private static void save(Context c, State s) throws Exception {
        JSONArray d = new JSONArray();
        for (int[] a : s.days) d.put(new JSONArray().put(a[0]).put(a[1]).put(a[2]));
        prefs(c).edit().putString("wx", new JSONObject().put("temp", s.temp).put("code", s.code).put("lo", s.lo).put("hi", s.hi)
                .put("place", s.place).put("rise", s.rise).put("set", s.set).put("at", s.at).put("days", d).toString()).apply();
    }

    // ---- saat paketleri

    /** WMO kodu → saatin 12 durumu: 1 güneşli, 2 bulutlu, 3 kapalı, 4 sağanak, 5 fırtına, 6 karla karışık, 7 hafif yağmur, 8 kuvvetli yağmur, 9 kar, 11 pus */
    static int kind(int w) {
        switch (w) {
            case 0: return 1;
            case 1: case 2: return 2;
            case 3: return 3;
            case 45: case 48: return 11;
            case 51: case 53: case 55: case 61: case 63: return 7;
            case 56: case 57: case 66: case 67: return 6;
            case 65: case 82: return 8;
            case 80: case 81: return 4;
            case 71: case 73: case 75: case 77: case 85: case 86: return 9;
            case 95: case 96: case 99: return 5;
            default: return 3;
        }
    }
    /** Eksi derece: mutlak değer + 0x80 */
    static byte deg(int t) { int v = Math.min(99, Math.abs(t)); return (byte) (t < 0 ? v | 0x80 : v); }

    static List<byte[]> packets(State s) {
        List<byte[]> out = new ArrayList<>();
        if (s.days.isEmpty()) return out;
        byte[] a = new byte[19];   // hava kirliliği ve Çince şehir adı boş kalır
        a[0] = (byte) 0xCB; a[1] = 1; a[2] = (byte) kind(s.code);
        a[4] = deg(s.temp); a[5] = deg(Math.max(s.hi, s.temp)); a[6] = deg(Math.min(s.lo, s.temp));
        out.add(a);
        if (s.days.size() >= 5) out.add(part(s, 2, 1, 5));
        if (s.days.size() >= 7) out.add(part(s, 3, 5, 7));
        return out;
    }
    private static byte[] part(State s, int no, int from, int to) {
        byte[] p = new byte[2 + 4 * (to - from)];
        p[0] = (byte) 0xCB; p[1] = (byte) no;
        for (int i = from, o = 2; i < to; i++, o += 4) { int[] d = s.days.get(i); p[o] = (byte) kind(d[0]); p[o + 2] = deg(d[1]); p[o + 3] = deg(d[2]); }
        return p;
    }

    static String name(int w) {
        if (w <= 1) return "Açık";
        if (w == 2) return "Parçalı bulutlu";
        if (w == 3) return "Kapalı";
        if (w == 45 || w == 48) return "Sisli";
        if (w >= 51 && w <= 67) return "Yağmurlu";
        if (w >= 71 && w <= 77) return "Karlı";
        if (w >= 80 && w <= 82) return "Sağanak";
        if (w == 85 || w == 86) return "Kar sağanağı";
        return "Fırtına";
    }

    // ---- internet

    static boolean located(Context c) {
        return c.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressWarnings("MissingPermission")
    private static Location location(Context c) {
        if (!located(c)) return null;
        LocationManager lm = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
        Location best = null;
        List<String> on = lm.getProviders(true);
        for (String p : on) try { Location l = lm.getLastKnownLocation(p); if (l != null && (best == null || l.getTime() > best.getTime())) best = l; } catch (Exception ignored) {}
        if (best != null && System.currentTimeMillis() - best.getTime() < 15 * 60_000L || Build.VERSION.SDK_INT < 30) return best;
        for (String p : new String[]{"fused", LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER}) {
            if (!on.contains(p)) continue;
            Location[] got = {null}; CountDownLatch done = new CountDownLatch(1); CancellationSignal stop = new CancellationSignal();
            try {
                lm.getCurrentLocation(p, stop, Runnable::run, l -> { got[0] = l; done.countDown(); });
                if (!done.await(8, TimeUnit.SECONDS)) stop.cancel();
            } catch (Exception ignored) {}
            if (got[0] != null) return got[0];
        }
        return best;
    }

    private static final String AGENT = "KadranAtolyesiKr/1.0 (Android; github.com/vc7zfjw2yc-coder/kadran-atolyesi)";
    private static JSONObject get(String u) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection();
        h.setConnectTimeout(12000); h.setReadTimeout(12000); h.setRequestProperty("User-Agent", AGENT);
        try (InputStream in = h.getInputStream()) {
            ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[4096]; int n;
            while ((n = in.read(b)) > 0) o.write(b, 0, n);
            return new JSONObject(new String(o.toByteArray(), StandardCharsets.UTF_8));
        } finally { h.disconnect(); }
    }

    /** Havayı alır ve saklar. Arka planda konum alınamazsa son bilinen yer kullanılır */
    static State fetch(Context c) throws Exception {
        SharedPreferences pr = prefs(c);
        Location l = location(c);
        double lat, lon;
        if (l != null) {
            lat = l.getLatitude(); lon = l.getLongitude();
            pr.edit().putString("lat", "" + lat).putString("lon", "" + lon).apply();
        } else if (pr.contains("lat")) { lat = Double.parseDouble(pr.getString("lat", "0")); lon = Double.parseDouble(pr.getString("lon", "0")); }
        else throw new Exception(located(c) ? "Konum bulunamadı. Telefonun konumunu açıp yeniden dene." : "Hava için konum izni gerekiyor.");
        String at = String.format(Locale.US, "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&timezone=auto", lat, lon);
        JSONObject j = get(at + "&current=temperature_2m,weather_code&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset&forecast_days=7");
        JSONObject cur = j.getJSONObject("current"), day = j.getJSONObject("daily");
        JSONArray dc = day.getJSONArray("weather_code"), mx = day.getJSONArray("temperature_2m_max"), mn = day.getJSONArray("temperature_2m_min");
        State s = new State(), old = load(c);
        double t = cur.getDouble("temperature_2m");
        // derece: iPhone sürümündeki gibi altı hava modelinin ortalaması; olmazsa ilk yanıt kalır
        try {
            String[] ms = {"ecmwf_ifs025", "icon_seamless", "gfs_seamless", "meteofrance_seamless", "ukmo_seamless", "jma_seamless"};
            JSONObject b = get(at + "&minutely_15=temperature_2m&past_minutely_15=1&forecast_minutely_15=1&daily=temperature_2m_max,temperature_2m_min&forecast_days=5&models=" + String.join(",", ms));
            JSONObject q = b.getJSONObject("minutely_15"), bd = b.getJSONObject("daily");
            JSONArray lens = q.getJSONArray("time");
            t = mean(q, "temperature_2m_", ms, lens.length() - 1, t);
            for (int i = 0; i < 5; i++) { mx.put(i, mean(bd, "temperature_2m_max_", ms, i, mx.getDouble(i))); mn.put(i, mean(bd, "temperature_2m_min_", ms, i, mn.getDouble(i))); }
        } catch (Exception ignored) {}
        s.temp = (int) Math.round(t); s.code = cur.getInt("weather_code");
        for (int i = 0; i < dc.length() && !dc.isNull(i) && !mx.isNull(i) && !mn.isNull(i); i++)
            s.days.add(new int[]{dc.getInt(i), (int) Math.round(mx.getDouble(i)), (int) Math.round(mn.getDouble(i))});
        if (s.days.isEmpty()) throw new Exception("Hava servisi eksik yanıt verdi.");
        s.hi = s.days.get(0)[1]; s.lo = s.days.get(0)[2];
        s.rise = tail(day, "sunrise"); s.set = tail(day, "sunset");
        String p = place(c, lat, lon, pr.getBoolean("semt", false), old.place);
        s.place = p != null ? p : old.place;
        s.at = System.currentTimeMillis();
        save(c, s);
        return s;
    }
    private static String tail(JSONObject d, String k) { String v = d.optJSONArray(k) == null ? "" : d.optJSONArray(k).optString(0); return v.length() >= 5 ? v.substring(v.length() - 5) : ""; }
    private static double mean(JSONObject o, String k, String[] ms, int i, double or) {
        double sum = 0; int n = 0;
        for (String m : ms) { JSONArray a = o.optJSONArray(k + m); double v = a == null ? Double.NaN : a.optDouble(i); if (!Double.isNaN(v)) { sum += v; n++; } }
        return n >= 2 ? sum / n : or;
    }

    /** İlçe; semt istenirse "Mamak, Kayaş". Android semti bilmiyorsa OpenStreetMap'e sorulur */
    @SuppressWarnings("deprecation")
    private static String place(Context c, double lat, double lon, boolean withSemt, String old) {
        boolean asked = false;
        String ilce = null, semt = null;
        try {
            List<Address> as = new Geocoder(c, new Locale("tr", "TR")).getFromLocation(lat, lon, 1);
            if (as != null && !as.isEmpty()) {
                Address a = as.get(0);
                ilce = a.getSubAdminArea() != null ? a.getSubAdminArea() : a.getLocality() != null ? a.getLocality() : a.getAdminArea();
                semt = a.getSubLocality();
            }
        } catch (Exception ignored) {}
        if (ilce == null || !withSemt) return ilce;
        if (semt == null) try {
            JSONObject a = get(String.format(Locale.US, "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=%.5f&lon=%.5f&zoom=16&addressdetails=1&accept-language=tr", lat, lon)).getJSONObject("address");
            for (String k : new String[]{"suburb", "neighbourhood", "quarter", "village"}) if (a.has(k)) { semt = a.getString(k); break; }
            asked = true;
        } catch (Exception ignored) {}
        // harita yanıt vermediyse aynı ilçedeki son ad kalsın: kadran boşuna yenilenmesin
        if (semt == null && !asked && old.startsWith(ilce + ", ")) return old;
        if (semt != null) semt = semt.replaceAll(" (Mahallesi|Mah\\.|Mh\\.)$", "");
        return semt == null || semt.isEmpty() || semt.equals(ilce) ? ilce : ilce + ", " + semt;
    }
    private Wx() {}
}
