package com.alikiyak.kadran.kr;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.zip.CRC32;

/**
 * Kieslect Kr (yuvarlak, 360×360) kadran dosyası; iPhone sürümündeki KrDial.swift ile aynı biçim.
 * 24 baytlık başlık, her öğe için 24 baytlık kayıt, 2 boş bayt, RGB565 (büyük uçlu) resimler. 0x0000 saydamdır.
 * İbreler ham, öbür resimler satır satır sıkıştırılmış durur. Yönetici: Ali Kıyak
 */
final class Dial {
    static final int SIZE = 360, MAX = 1_048_576;
    static final int HOUR_HAND = 1, MINUTE_HAND = 2, SECOND_HAND = 3, HOUR = 4, MINUTE = 5, BATTERY = 8, PREVIEW = 10, MONTH_NAME = 12, DAY = 13,
            WEEKDAY = 15, BACKGROUND = 17, HEART = 19, WEATHER = 20, TEMP = 21, TEMP_UNIT = 22, STEPS = 25, BATTERY_NUM = 33;
    /** Rakam öğelerinin 14 resmi, saatin beklediği sırayla */
    static final String GLYPHS = "-./0123456789:";
    private static final byte[] HEAD_TAIL = {0, 1, (byte) 0xff, 2, 7, (byte) 0xff, (byte) 0xff, (byte) 0xff};

    static final class Entry {
        final int type, w, h, x, y, pivot;   // pivot: ibrenin dönme noktası, yoksa -1
        final List<byte[]> frames;           // w*h*2 bayt
        Entry(int type, int w, int h, int x, int y, List<byte[]> frames, int pivot) {
            this.type = type; this.w = w; this.h = h; this.x = x; this.y = y; this.frames = frames; this.pivot = pivot;
        }
    }

    /** ARGB → RGB565. under: yazı kenarlarının karışacağı zemin (saatte yarı saydamlık yok); see: saydamlık var mı */
    static byte[] raw(int[] px, int under, boolean see) {
        byte[] out = new byte[px.length * 2];
        for (int i = 0; i < px.length; i++) {
            double a = (px[i] >>> 24) / 255.0;
            if (see && a < 0.08) continue;
            int r = mix(px[i] >> 16, under >> 16, a), g = mix(px[i] >> 8, under >> 8, a), b = mix(px[i], under, a);
            int v = Math.min(31, (r * 31 + 127) / 255) << 11 | Math.min(63, (g * 63 + 127) / 255) << 5 | Math.min(31, (b * 31 + 127) / 255);
            if (v == 0 && see && a > 0.5) v = 0x0841;   // siyah boya saydam sayılmasın
            out[2 * i] = (byte) (v >> 8); out[2 * i + 1] = (byte) v;
        }
        return out;
    }
    private static int mix(int c, int u, double a) { return (int) Math.round((c & 0xff) * a + (u & 0xff) * (1 - a)); }

    /** Kare: [uzunluk u32][satır başları u32 × h][satırlar: adet, tekrar, adet × piksel] */
    static byte[] pack(byte[] f, int w, int h) {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        int[] rows = new int[h], col = new int[w], len = new int[w];
        for (int y = 0; y < h; y++) {
            rows[y] = 4 * h + body.size();
            int o = y * w * 2, n = 0;
            for (int x = 0; x < w; x++) {
                int v = (f[o + 2 * x] & 0xff) << 8 | f[o + 2 * x + 1] & 0xff;
                if (n > 0 && col[n - 1] == v && len[n - 1] < 255) len[n - 1]++; else { col[n] = v; len[n++] = 1; }
            }
            for (int i = 0; i < n; ) {
                int j = i + 1;
                while (j < n && len[j] == len[i] && j - i < 255) j++;
                body.write(j - i); body.write(len[i]);
                for (; i < j; i++) { body.write(col[i] >> 8); body.write(col[i]); }
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        le32(out, 4 * h + body.size());
        for (int r : rows) le32(out, r);
        put(out, body.toByteArray());
        return out.toByteArray();
    }

    static byte[] build(int id, List<Entry> list) {
        List<Entry> es = new ArrayList<>(list);
        es.sort(Comparator.comparingInt(e -> e.type));
        int at = 24 + 24 * es.size() + 2;
        ByteArrayOutputStream body = new ByteArrayOutputStream(), pics = new ByteArrayOutputStream();
        for (Entry e : es) {
            int before = pics.size();
            for (byte[] f : e.frames) put(pics, e.type <= 3 ? f : pack(f, e.w, e.h));
            le16(body, e.type); le16(body, e.w); le32(body, at + before);
            le16(body, e.h); le16(body, e.x); le16(body, e.y); le16(body, 0);
            byte[] tail = new byte[8];
            tail[0] = (byte) e.frames.size();
            if (e.pivot >= 0) { tail[5] = (byte) e.h; tail[6] = (byte) e.pivot; tail[7] = (byte) e.w; }
            put(body, tail);
        }
        le16(body, 0); put(body, pics.toByteArray());
        byte[] b = body.toByteArray();
        CRC32 crc = new CRC32(); crc.update(b);
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        le32(file, id); le32(file, b.length); le32(file, (int) crc.getValue()); le16(file, SIZE); le16(file, SIZE);
        put(file, HEAD_TAIL); put(file, b);
        return file.toByteArray();
    }

    /** Göndermeden önce dosyayı baştan okuyup denetler; sorun yoksa null */
    static String problem(byte[] b) {
        if (b.length <= 50 || b.length > MAX) return "dosya boyu uygun değil (" + b.length + ")";
        CRC32 crc = new CRC32(); crc.update(b, 24, b.length - 24);
        boolean head = u32(b, 4) == b.length - 24 && (int) u32(b, 8) == (int) crc.getValue() && u16(b, 12) == SIZE && u16(b, 14) == SIZE;
        for (int i = 0; i < 8; i++) head &= b[16 + i] == HEAD_TAIL[i];
        if (!head) return "başlık yanlış";
        int prev = 0; long next = -1;
        for (int o = 24; u16(b, o) != 0; o += 24) {
            int t = u16(b, o), w = u16(b, o + 2), h = u16(b, o + 8), n = b[o + 16] & 0xff;
            long p = u32(b, o + 4);
            if (t <= prev || w == 0 || h == 0 || n == 0 || next >= 0 && next != p) return "öğe " + t + " yanlış";
            if (t > 3 && (u16(b, o + 10) + w > SIZE || u16(b, o + 12) + h > SIZE)) return "öğe " + t + " ekrandan taşıyor";
            for (int k = 0; k < n; k++) {
                if (t <= 3) p += (long) w * h * 2; else p = p + 4 <= b.length ? p + 4 + u32(b, (int) p) : b.length + 1L;
                if (p > b.length) return "öğe " + t + " taşıyor";
            }
            prev = t; next = p;
        }
        return next == b.length ? null : "dosya sonu tutmuyor";
    }

    private static int u16(byte[] b, int o) { return b[o] & 0xff | (b[o + 1] & 0xff) << 8; }
    private static long u32(byte[] b, int o) { return u16(b, o) | (long) u16(b, o + 2) << 16; }
    private static void le16(ByteArrayOutputStream o, int v) { o.write(v); o.write(v >> 8); }
    private static void le32(ByteArrayOutputStream o, int v) { le16(o, v); le16(o, v >> 16); }
    private static void put(ByteArrayOutputStream o, byte[] b) { o.write(b, 0, b.length); }
    private Dial() {}
}
