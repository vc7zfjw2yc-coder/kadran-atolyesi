package com.alikiyak.kadran;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Kieslect KS Pro (KIE OS) mağaza kadranı dosya formatını üretir.
 * Android'e bağımlı değildir; pikseller ARGB int dizisi olarak verilir.
 *
 * Dosya: [başlık 20B][önizleme 200x244][resim tablosu][resimler][ayar (protobuf)][imza 62B]
 * Resim: [u32 format|w<<10|h<<21][satır uzunlukları u16 x h][RLE satırlar]
 *  format 24 = RGB565 (2 bayt, büyük-endian), format 25 = RGB565 + alfa (3 bayt)
 *  RLE: n>0 -> n kez tek piksel (n==255 ise sonraki bayt(lar) eklenir), n==0 -> sonraki bayt kadar ham piksel
 *
 * Yönetici: Ali Kıyak
 */
public class FaceBuilder {

    public static final int W = 410, H = 502, PW = 200, PH = 244;
    // Veri türleri (orijinal kadranlardan çıkarıldı)
    public static final int TYPE_STEPS = 0, TYPE_KCAL = 1, TYPE_HEART = 2, TYPE_BATTERY = 9,
            TYPE_HOUR = 12, TYPE_MINUTE = 13, TYPE_DAY = 17, TYPE_MONTH = 51, TYPE_WEEKDAY = 52,
            HAND_HOUR = 150, HAND_MINUTE = 153, HAND_SECOND = 154;
    public static final int ALIGN_LEFT = 0, ALIGN_CENTER = 1, ALIGN_RIGHT = 2;

    public static class Img {
        public final int w, h; public final int[] argb; public final boolean alpha;
        /** 0: titreşim yok, 1: yalnız satır bazlı (dosya küçük kalır) */
        public int dither = 1;
        /** true: sıkıştırmasız (format 5) — saatin döndürdüğü ibreler için */
        public boolean raw;
        public Img(int w, int h, int[] argb, boolean alpha) { this.w = w; this.h = h; this.argb = argb; this.alpha = alpha; }
    }

    /** Kadrandaki bir öğe */
    public static class Element {
        int kind; // 4 = sabit resim, 5 = veriye göre resim listesi, 6 = sayı, 8 = ibre
        int[] ids; int x, y, dataType, dw, dh, align;
        int minusId;        // sayı: eksi işareti resmi (sıcaklık için)
        int px, py, radius; // ibre: dönme noktası (resim içinde) ve yarıçap
    }

    private final List<byte[]> images = new ArrayList<>();
    private final List<Element> elements = new ArrayList<>();
    private byte[] preview;
    private int faceNo = 900;

    public void setFaceNumber(int n) { faceNo = n; }

    public void setPreview(Img p) { preview = encode(p); }

    /** Resim ekler ve 1 tabanlı kimliğini döndürür */
    public int addImage(Img img) { images.add(encode(img)); return images.size(); }

    public void addStatic(int id, int x, int y) {
        Element e = new Element(); e.kind = 4; e.ids = new int[]{id}; e.x = x; e.y = y; elements.add(e);
    }

    /** 10 rakam resmi (0..9) ile saat/dakika gibi bir sayı öğesi */
    public void addNumber(int[] digitIds, int x, int y, int dataType, int digitW, int digitH) {
        addNumber(digitIds, x, y, dataType, digitW, digitH, ALIGN_LEFT);
    }

    public void addNumber(int[] digitIds, int x, int y, int dataType, int digitW, int digitH, int align) {
        addNumber(digitIds, x, y, dataType, digitW, digitH, align, 0);
    }

    public void addNumber(int[] digitIds, int x, int y, int dataType, int digitW, int digitH, int align, int minusId) {
        Element e = new Element(); e.kind = 6; e.ids = digitIds; e.x = x; e.y = y;
        e.dataType = dataType; e.dw = digitW; e.dh = digitH; e.align = align; e.minusId = minusId; elements.add(e);
    }

    /** Saatin kendisi döndürdüğü ibre. Resim yukarı (12) bakar; (px,py) resim içindeki dönme noktası, (cx,cy) ekrandaki merkez. */
    public void addHand(int id, int cx, int cy, int px, int py, int imgH, int dataType) {
        Element e = new Element(); e.kind = 8; e.ids = new int[]{id}; e.x = cx; e.y = cy; e.px = px; e.py = py;
        e.radius = Math.max(py, imgH - py); e.dataType = dataType; elements.add(e);
    }

    /** Gün adı, ay adı gibi veriye göre seçilen resimler */
    public void addList(int[] ids, int x, int y, int dataType) {
        Element e = new Element(); e.kind = 5; e.ids = ids; e.x = x; e.y = y; e.dataType = dataType; elements.add(e);
    }

    // ---------- RLE kodlama ----------
    static byte[] encode(Img img) {
        if (img.raw) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            u32(o, 5 | ((img.w & 0x7ff) << 10) | ((img.h & 0x7ff) << 21));
            for (int y = 0; y < img.h; y++)
                for (int x = 0; x < img.w; x++) { byte[] p = pixel(img.argb[y * img.w + x], true, x, y, 0); o.write(p, 0, 3); }
            return o.toByteArray();
        }
        int bpp = img.alpha ? 3 : 2;
        int fmt = img.alpha ? 25 : 24;
        ByteArrayOutputStream rows = new ByteArrayOutputStream();
        int[] lens = new int[img.h];
        for (int y = 0; y < img.h; y++) {
            byte[][] px = new byte[img.w][];
            for (int x = 0; x < img.w; x++) px[x] = pixel(img.argb[y * img.w + x], img.alpha, x, y, img.dither);
            ByteArrayOutputStream r = new ByteArrayOutputStream();
            int x = 0;
            while (x < img.w) {
                int run = 1;
                while (x + run < img.w && same(px[x + run], px[x])) run++;
                if (run >= 3 || x + run == img.w && run >= 2) {
                    writeRun(r, run, px[x]);
                    x += run;
                } else {
                    // ham piksel dizisi: 3 aynı piksel görene kadar (en fazla 255)
                    int s = x, n = 0;
                    while (x < img.w && n < 255) {
                        int k = 1;
                        while (x + k < img.w && k < 3 && same(px[x + k], px[x])) k++;
                        if (k >= 3) break;
                        x++; n++;
                    }
                    r.write(0); r.write(n);
                    for (int i = s; i < s + n; i++) r.write(px[i], 0, bpp);
                }
            }
            byte[] rb = r.toByteArray();
            if (rb.length > 0xFFFF) throw new IllegalStateException("satır çok uzun");
            lens[y] = rb.length;
            rows.write(rb, 0, rb.length);
        }
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        u32(o, (fmt & 0x3ff) | ((img.w & 0x7ff) << 10) | ((img.h & 0x7ff) << 21));
        for (int l : lens) u16(o, l);
        byte[] rb = rows.toByteArray();
        o.write(rb, 0, rb.length);
        return o.toByteArray();
    }

    private static void writeRun(ByteArrayOutputStream r, int n, byte[] p) {
        if (n < 255) { r.write(n); }
        else {
            r.write(255); n -= 255;
            while (n >= 255) { r.write(255); n -= 255; }
            r.write(n);
        }
        r.write(p, 0, p.length);
    }

    private static boolean same(byte[] a, byte[] b) {
        for (int i = 0; i < a.length; i++) if (a[i] != b[i]) return false;
        return true;
    }

    // 4x4 Bayer matrisi: RGB565'e geçerken renk geçişlerinde bant (halka) oluşmasın
    static final int[] BAYER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};

    // Satır bazlı eşik: aynı satırdaki aynı renkler aynı kalır, böylece RLE sıkıştırması bozulmaz
    static final int[] ROWS = {0, 8, 4, 12, 2, 10, 6, 14};

    static byte[] pixel(int argb, boolean alpha, int x, int y, int dither) {
        int a = (argb >>> 24) & 0xff, r = (argb >> 16) & 0xff, g = (argb >> 8) & 0xff, b = argb & 0xff;
        if (alpha && a == 0) { r = g = b = 0; }
        int t = dither == 0 ? 8 : ROWS[y & 7];
        int r5 = Math.min(31, (r + t / 2) >> 3), g6 = Math.min(63, (g + t / 4) >> 2), b5 = Math.min(31, (b + t / 2) >> 3);
        int c = (r5 << 11) | (g6 << 5) | b5;
        if (alpha) return new byte[]{(byte) (c >> 8), (byte) c, (byte) a};
        return new byte[]{(byte) (c >> 8), (byte) c};
    }

    // ---------- protobuf ayar ----------
    private byte[] config() {
        ByteArrayOutputStream cfg = new ByteArrayOutputStream();
        for (Element e : elements) {
            ByteArrayOutputStream inner = new ByteArrayOutputStream();
            if (e.kind == 4) {
                pbVarint(inner, 1, e.ids[0]);
                pbBytes(inner, 2, pos(e.x, e.y));
            } else if (e.kind == 8) {
                pbVarint(inner, 1, e.ids[0]);
                ByteArrayOutputStream r = new ByteArrayOutputStream();
                int rx = e.x - e.radius, ry = e.y - e.radius;
                if (rx != 0) pbVarint(r, 1, rx);
                if (ry != 0) pbVarint(r, 2, ry);
                pbVarint(r, 3, 2 * e.radius);
                pbVarint(r, 4, 2 * e.radius);
                pbBytes(inner, 2, r.toByteArray());
                pbBytes(inner, 3, pos(e.px, e.py));
                pbVarint(inner, 5, 360);
                pbVarint(inner, 6, e.dataType);
            } else if (e.kind == 5) {
                pbBytes(inner, 1, ids(e.ids));
                pbBytes(inner, 2, pos(e.x, e.y));
                pbVarint(inner, 3, e.dataType);
            } else {
                pbBytes(inner, 1, ids(e.ids));
                pbBytes(inner, 3, pos(e.x, e.y));
                if (e.align != 0) pbVarint(inner, 4, e.align);
                if (e.dataType != 0) pbVarint(inner, 5, e.dataType);
                if (e.minusId != 0) pbVarint(inner, 6, e.minusId);
                pbVarint(inner, 21, e.dw);
                pbVarint(inner, 22, e.dh);
                pbVarint(inner, 23, 25);
            }
            ByteArrayOutputStream wrap = new ByteArrayOutputStream();
            pbBytes(wrap, e.kind, inner.toByteArray());
            pbBytes(cfg, 1, wrap.toByteArray());
        }
        pbVarint(cfg, 5, 1);
        return cfg.toByteArray();
    }

    private static byte[] ids(int[] a) {
        byte[] b = new byte[a.length];
        for (int i = 0; i < a.length; i++) b[i] = (byte) a[i];
        return b;
    }

    private static byte[] pos(int x, int y) {
        ByteArrayOutputStream p = new ByteArrayOutputStream();
        if (x != 0) pbVarint(p, 1, x);
        if (y != 0) pbVarint(p, 2, y);
        return p.toByteArray();
    }

    private static void pbVarint(ByteArrayOutputStream o, int field, int v) { varint(o, field << 3); varint(o, v); }
    private static void pbBytes(ByteArrayOutputStream o, int field, byte[] b) { varint(o, (field << 3) | 2); varint(o, b.length); o.write(b, 0, b.length); }
    private static void varint(ByteArrayOutputStream o, int v) {
        while ((v & ~0x7f) != 0) { o.write((v & 0x7f) | 0x80); v >>>= 7; }
        o.write(v);
    }

    // ---------- dosya ----------
    public byte[] build() {
        if (preview == null) throw new IllegalStateException("önizleme yok");
        int n = images.size();
        int A = 20 + preview.length, B = 4 * n;
        ByteArrayOutputStream table = new ByteArrayOutputStream();
        int off = B;
        for (byte[] im : images) { u32(table, off); off += im.length; }
        int C = A + off;
        byte[] cfg = config();
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        u32(o, 20); u32(o, A); u32(o, B); u32(o, C); u32(o, cfg.length);
        o.write(preview, 0, preview.length);
        byte[] t = table.toByteArray(); o.write(t, 0, t.length);
        for (byte[] im : images) o.write(im, 0, im.length);
        o.write(cfg, 0, cfg.length);
        byte[] tr = trailer(); o.write(tr, 0, tr.length);
        return o.toByteArray();
    }

    private byte[] trailer() {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        String num = String.format("%03d", faceNo % 1000);
        o.write('I'); o.write('D'); u32(o, 10000 + faceNo % 1000);
        o.write('V'); o.write('N'); o.write(0); o.write(1);
        o.write('E'); o.write('N'); fixed(o, "KW311WF" + num, 20);
        o.write('C'); o.write('N'); fixed(o, "WF" + num, 20);
        byte[] end = "UCPDOLWF".getBytes(StandardCharsets.US_ASCII); o.write(end, 0, end.length);
        return o.toByteArray();
    }

    private static void fixed(ByteArrayOutputStream o, String s, int len) {
        byte[] b = s.getBytes(StandardCharsets.US_ASCII);
        for (int i = 0; i < len; i++) o.write(i < b.length ? b[i] : 0);
    }

    /** Saatin dosyayı doğrulamak için beklediği kimlik: tüm dosyanın CRC16-CCITT (0xFFFF başlangıç) değeri */
    public static int crc16(byte[] d) {
        int crc = 0xFFFF;
        for (byte b : d) {
            crc ^= (b & 0xff) << 8;
            for (int i = 0; i < 8; i++) crc = (crc & 0x8000) != 0 ? ((crc << 1) ^ 0x1021) & 0xFFFF : (crc << 1) & 0xFFFF;
        }
        return crc;
    }

    static void u32(ByteArrayOutputStream o, int v) { o.write(v); o.write(v >> 8); o.write(v >> 16); o.write(v >> 24); }
    static void u16(ByteArrayOutputStream o, int v) { o.write(v); o.write(v >> 8); }
}
