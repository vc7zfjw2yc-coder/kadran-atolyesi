package com.alikiyak.kadran;

import android.content.Context;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/**
 * Telefonun konumuna göre hava durumunu Open-Meteo'dan (ücretsiz, anahtarsız) alır ve
 * saatin hava komutu (0x78) için veri paketini hazırlar. Paket biçimi KIE OS Bluetooth kaydından çıkarıldı.
 * Yönetici: Ali Kıyak
 */
class WeatherFetcher {

    static class Result { byte[] payload; String summary; }

    /** Open-Meteo (WMO) kodunu saatin kullandığı Yahoo hava koduna çevirir (saatte simge testiyle doğrulandı) */
    static int toWatch(int wmo) { return toWatch(wmo, true); }

    static int toWatch(int wmo, boolean day) {
        switch (wmo) {
            case 0: return day ? 32 : 31;          // açık
            case 1: return day ? 34 : 33;          // çoğunlukla açık
            case 2: return day ? 30 : 29;          // parçalı bulutlu
            case 3: return 26;                     // kapalı
            case 45: case 48: return 20;           // sis
            case 51: case 53: case 55: return 9;   // çisenti
            case 56: case 57: return 8;            // donan çisenti
            case 61: return 11;                    // hafif yağmur
            case 63: case 65: return 12;           // yağmur
            case 66: case 67: return 10;           // donan yağmur
            case 71: return 14;                    // hafif kar
            case 73: return 16;                    // kar
            case 75: return 41;                    // yoğun kar
            case 77: return 13;                    // kar taneleri
            case 80: case 81: return 40;           // sağanak
            case 82: return 12;                    // kuvvetli sağanak
            case 85: return 46;                    // kar sağanağı
            case 86: return 43;                    // yoğun kar sağanağı
            case 95: return 4;                     // gök gürültülü fırtına
            case 96: case 99: return 3;            // şiddetli fırtına / dolu
            default: return 26;
        }
    }

    static String name(int wmo) {
        if (wmo <= 1) return "Açık";
        if (wmo == 2) return "Parçalı bulutlu";
        if (wmo == 3) return "Kapalı";
        if (wmo == 45 || wmo == 48) return "Sisli";
        if (wmo >= 51 && wmo <= 67) return "Yağmurlu";
        if (wmo >= 71 && wmo <= 77) return "Karlı";
        if (wmo >= 80 && wmo <= 82) return "Sağanak";
        if (wmo == 85 || wmo == 86) return "Kar sağanağı";
        return "Fırtına";
    }

    @SuppressWarnings("MissingPermission")
    static Location location(Context c) {
        LocationManager lm = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
        Location best = null;
        for (String p : lm.getProviders(true)) {
            Location l = lm.getLastKnownLocation(p);
            if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
        }
        return best;
    }

    static String get(String u) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection();
        h.setConnectTimeout(15000); h.setReadTimeout(15000);
        try (InputStream in = h.getInputStream()) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[4096]; int n;
            while ((n = in.read(b)) > 0) o.write(b, 0, n);
            return new String(o.toByteArray(), StandardCharsets.UTF_8);
        } finally { h.disconnect(); }
    }

    static Result fetch(Context ctx) throws Exception {
        android.content.SharedPreferences prefs = ctx.getSharedPreferences("kadran", Context.MODE_PRIVATE);
        Location l = null;
        try { l = location(ctx); } catch (Exception ignored) {}
        double lat, lon;
        if (l != null) {
            lat = l.getLatitude(); lon = l.getLongitude();
            // arka planda konum alınamayabilir; son konumu sakla
            prefs.edit().putString("lat", String.valueOf(lat)).putString("lon", String.valueOf(lon)).apply();
        } else if (prefs.getString("lat", null) != null) {
            lat = Double.parseDouble(prefs.getString("lat", "0")); lon = Double.parseDouble(prefs.getString("lon", "0"));
        } else throw new Exception("konum bulunamadı (konumu açıp bir haritada konumunu göster, sonra tekrar dene)");
        String url = String.format(Locale.US, "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
                "&current=temperature_2m,apparent_temperature,is_day,relative_humidity_2m,weather_code,pressure_msl,wind_speed_10m,visibility,uv_index" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min&forecast_days=3&timezone=auto", lat, lon);
        JSONObject j = new JSONObject(get(url));
        JSONObject cur = j.getJSONObject("current");
        JSONObject daily = j.getJSONObject("daily");
        JSONArray dc = daily.getJSONArray("weather_code"), mx = daily.getJSONArray("temperature_2m_max"), mn = daily.getJSONArray("temperature_2m_min");
        String city = "Konum";
        try {
            List<Address> as = new Geocoder(ctx, new Locale("tr", "TR")).getFromLocation(lat, lon, 1);
            if (as != null && !as.isEmpty()) {
                Address a = as.get(0);
                city = a.getSubAdminArea() != null ? a.getSubAdminArea() : a.getLocality() != null ? a.getLocality() : a.getAdminArea();
                if (city == null) city = "Konum";
            }
        } catch (Exception ignored) {}

        int code = cur.getInt("weather_code");
        int temp = (int) Math.round(cur.getDouble("temperature_2m"));
        int hum = (int) Math.round(cur.getDouble("relative_humidity_2m"));
        int press = (int) Math.round(cur.getDouble("pressure_msl"));
        double wind = cur.getDouble("wind_speed_10m");
        int vis = (int) Math.round(cur.optDouble("visibility", 10000));
        int uv = (int) Math.round(cur.optDouble("uv_index", 0));

        ByteArrayOutputStream o = new ByteArrayOutputStream();
        // paket doğrudan TLV ile başlar (ilk 00 komut uzunluğunun yüksek baytıydı)
        byte[] cb = city.getBytes(StandardCharsets.UTF_8);
        if (cb.length > 24) { city = city.substring(0, 10); cb = city.getBytes(StandardCharsets.UTF_8); }
        tlv(o, 0x02, cb);
        int feels = (int) Math.round(cur.optDouble("apparent_temperature", temp));
        // Saatte denenerek bulunan alanlar: 03 hava kodu, 04 şimdiki sıcaklık, 05 nem, 08 en düşük, 09 en yüksek, 0a hissedilen
        boolean isDay = cur.optDouble("is_day", 1) == 1;
        tlv(o, 0x03, new byte[]{(byte) toWatch(code, isDay)});
        tlv(o, 0x04, new byte[]{(byte) temp});
        tlv(o, 0x08, new byte[]{(byte) Math.round(mn.getDouble(0))});
        tlv(o, 0x09, new byte[]{(byte) Math.round(mx.getDouble(0))});
        tlv(o, 0x05, new byte[]{(byte) hum});
        tlv(o, 0x0a, new byte[]{(byte) feels});
        tlv(o, 0x0b, new byte[]{(byte) uv});
        tlv(o, 0x11, le32(Math.max(0, Math.min(vis, 50000))));
        tlv(o, 0x0c, le32(press));
        tlv(o, 0x1f, new byte[]{(byte) beaufort(wind)});
        for (int d = 0; d < Math.min(3, dc.length()); d++) {
            int wc = toWatch(dc.getInt(d));
            tlv(o, 0x1d, new byte[]{(byte) (d + 1), (byte) wc, (byte) (wc >> 8),
                    (byte) Math.round(mn.getDouble(d)), (byte) Math.round(mx.getDouble(d))});
        }
        Result r = new Result();
        r.payload = o.toByteArray();
        r.summary = city + ": " + temp + "°C, " + name(code) + " (" + Math.round(mn.getDouble(0)) + "° / " + Math.round(mx.getDouble(0)) + "°)";
        return r;
    }

    static int beaufort(double kmh) {
        double[] lim = {1, 6, 12, 20, 29, 39, 50, 62, 75, 89, 103, 118};
        int b = 0;
        while (b < lim.length && kmh >= lim[b]) b++;
        return b;
    }

    static void tlv(ByteArrayOutputStream o, int tag, byte[] v) { o.write(tag); o.write(v.length); o.write(v, 0, v.length); }
    static byte[] le32(int v) { return new byte[]{(byte) v, (byte) (v >> 8), (byte) (v >> 16), (byte) (v >> 24)}; }
}
