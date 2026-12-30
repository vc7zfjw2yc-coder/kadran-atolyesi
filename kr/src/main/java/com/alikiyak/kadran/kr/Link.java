package com.alikiyak.kadran.kr;

import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothProfile;
import android.content.Context;

import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Kr'ye kadran ve hava gönderir. Sıra, GloryFit'in Kr'ye gönderdiği komutların aynısıdır (25.12.2026 günlüğü).
 * Yalnız 55FF (33F1 yaz, 33F2 bildirim) ve 56FF (34F1 yaz, 34F2 bildirim) kullanılır; yazılım güncelleme kanallarına
 * (D0FF, 6287) hiç yazılmaz. Yönetici: Ali Kıyak
 */
@SuppressWarnings({"MissingPermission", "deprecation"})
final class Link extends BluetoothGattCallback {
    interface Listener { void log(String s); void status(String s); void progress(int pct); }
    static final class Fail extends Exception { Fail(String s) { super(s); } }

    /** Aynı anda tek gönderim (ekran ve arka plan işi birbirine karışmasın) */
    static final AtomicBoolean busy = new AtomicBoolean();

    private static UUID u(String s) { return UUID.fromString("0000" + s + "-0000-1000-8000-00805f9b34fb"); }
    private static final UUID CCCD = u("2902");

    private final Context ctx; private final Listener L;
    private BluetoothGatt gatt;
    private BluetoothGattCharacteristic cmd, data;
    private volatile boolean up, lost;
    private volatile int mtu = 23;
    private final LinkedBlockingQueue<String> events = new LinkedBlockingQueue<>();   // "ad:durum"
    private final LinkedBlockingQueue<byte[]> inbox = new LinkedBlockingQueue<>();

    Link(Context c, Listener l) { ctx = c; L = l; }

    static boolean isKr(String n) { return n != null && n.toLowerCase(Locale.ROOT).startsWith("kr(id"); }

    /** file null ise yalnız hava gider. Dönüş: kullanıcıya gösterilecek yazı */
    String run(BluetoothDevice dev, byte[] file, Wx.State wx) throws Exception {
        if (file != null) {
            String p = Dial.problem(file);
            if (p != null) throw new Fail("Kadran dosyası hatalı: " + p + ". Saate hiçbir şey gönderilmedi.");
        }
        try {
            open(dev);
            if (file == null) { weather(wx); return "Hava gönderildi: " + wx.text() + ". Saatine bak."; }
            long t0 = System.currentTimeMillis();
            dial(file);
            long sec = (System.currentTimeMillis() - t0) / 1000;
            L.log("kadran " + sec + " saniyede gitti");
            String w = "";
            // hava gitmezse kadran yine gönderilmiş sayılır
            if (wx != null) try { weather(wx); w = " Hava da gönderildi: " + wx.text() + "."; } catch (Fail e) { L.log("Hava: " + e.getMessage()); w = " Hava gönderilemedi."; }
            return "Kadran gönderildi (" + sec + " sn). Saatine bak." + w;
        } finally {
            if (gatt != null) { try { gatt.disconnect(); Thread.sleep(300); } catch (Exception ignored) {} gatt.close(); }
        }
    }

    static final int[] KINDS = {1, 2, 3, 4, 5, 6, 7, 8, 9, 11, 12};
    static final String[] KIND_NAMES = {"Güneş (gece hilal)", "Parçalı bulut", "Kapalı, yağmursuz", "Sağanak", "Şimşek", "Yağmur ve kar", "Hafif yağmur", "Kuvvetli yağmur", "Kar", "Sis", "Rüzgâr"};

    /** Hava kadranı saatteyken simgeleri sırayla gösterir, sonunda gerçek havayı geri koyar */
    String icons(BluetoothDevice dev, Wx.State wx) throws Exception {
        try {
            open(dev);
            byte[] p = Wx.packets(wx).get(0);
            for (int i = 0; i < KINDS.length; i++) {
                byte[] q = p.clone(); q[2] = (byte) KINDS[i];
                ask("simge " + KINDS[i], 5, 2, null, q);
                L.status((i + 1) + " / " + KINDS.length + "\nSaatte görünmesi gereken: " + KIND_NAMES[i]);
                Thread.sleep(5000);
            }
            weather(wx);
            return "Simge denemesi bitti, gerçek hava geri gönderildi.";
        } finally {
            if (gatt != null) { try { gatt.disconnect(); Thread.sleep(300); } catch (Exception ignored) {} gatt.close(); }
        }
    }

    /**
     * Başka bir saati tanır: yalnız sürüm (A1), pil (A2) ve kadran ekranı bilgisi (26 01) sorulur.
     * Kadran, ayar, hava gönderilmez.
     */
    String probe(BluetoothDevice dev) throws Exception {
        try {
            join(dev);
            for (BluetoothGattService s : gatt.getServices()) {
                StringBuilder b = new StringBuilder("servis " + s.getUuid().toString().substring(4, 8).toUpperCase(Locale.ROOT) + ":");
                for (BluetoothGattCharacteristic c : s.getCharacteristics()) b.append(' ').append(c.getUuid().toString().substring(4, 8).toUpperCase(Locale.ROOT)).append('/').append(Integer.toHexString(c.getProperties()));
                L.log(b.toString());
            }
            BluetoothGattService a = gatt.getService(u("55ff")), b = gatt.getService(u("56ff"));
            if (a == null || a.getCharacteristic(u("33f1")) == null || a.getCharacteristic(u("33f2")) == null) return "Bu saat Kr'nin sisteminden değil (55FF yok).";
            cmd = a.getCharacteristic(u("33f1")); listen(a.getCharacteristic(u("33f2")));
            if (b != null && b.getCharacteristic(u("34f2")) != null) listen(b.getCharacteristic(u("34f2")));
            Thread.sleep(300);
            String ver = "?", pil = "?";
            try { byte[] r = ask("sürüm", 5, 1, null, 0xA1); ver = new String(r, 1, r.length - 1, java.nio.charset.StandardCharsets.US_ASCII).trim(); } catch (Fail e) { if (lost) throw e; L.log(e.getMessage()); }
            try { byte[] r = ask("pil", 5, 1, null, 0xA2); if (r.length > 1) pil = "%" + (r[1] & 255); } catch (Fail e) { if (lost) throw e; L.log(e.getMessage()); }
            String head = "Sürüm: " + ver + "\nPil: " + pil + "\nKadran kanalı (56FF): " + (b != null ? "var" : "yok");
            try {
                byte[] i = ask("ekran bilgisi", 5, 2, null, 0x26, 1);
                if (i.length < 16) return head + "\nEkran bilgisi eksik geldi.";
                return head + "\nEkran: " + be(i, 6, 2) + " × " + be(i, 8, 2) + "\nEn büyük kadran: " + be(i, 11, 4) / 1024 + " KB\nKadran türü: " + i[15] + (i[15] == 2 ? " (Kr ile aynı)" : " (Kr'de 2)");
            } catch (Fail e) { if (lost) throw e; return head + "\nEkran bilgisi vermedi."; }
        } finally {
            if (gatt != null) { try { gatt.disconnect(); Thread.sleep(300); } catch (Exception ignored) {} gatt.close(); }
        }
    }

    private void join(BluetoothDevice dev) throws Exception {
        L.status("Saate bağlanılıyor…");
        for (int n = 1; ; n++) {
            up = lost = false; events.clear();
            gatt = dev.connectGatt(ctx, false, this, BluetoothDevice.TRANSPORT_LE);
            if (gatt != null && until("bagli", 20) == 0) break;
            if (gatt != null) gatt.close();
            gatt = null;
            // Android ilk denemede sık sık 133 hatası verir
            if (n == 3) throw new Fail("Saate bağlanılamadı. Saatin ekranını aç; iPhone'a bağlıysa iPhone'un Bluetooth'unu kapat.");
            L.log("bağlanamadı, yeniden deneniyor"); Thread.sleep(800);
        }
        Thread.sleep(300);
        if (gatt.requestMtu(247)) until("mtu", 5);
        L.log("mtu " + mtu);
        if (!gatt.discoverServices() || until("servis", 15) != 0) throw new Fail("Saatin servisleri okunamadı. Yeniden dene.");
    }

    private void open(BluetoothDevice dev) throws Exception {
        join(dev);
        BluetoothGattService a = gatt.getService(u("55ff")), b = gatt.getService(u("56ff"));
        if (a == null || b == null) throw new Fail("Bu saatte Kr'nin kadran servisi yok.");
        cmd = a.getCharacteristic(u("33f1")); data = b.getCharacteristic(u("34f1"));
        BluetoothGattCharacteristic n1 = a.getCharacteristic(u("33f2")), n2 = b.getCharacteristic(u("34f2"));
        if (cmd == null || data == null || n1 == null || n2 == null) throw new Fail("Kr'nin kadran kanalı bulunamadı.");
        listen(n1); listen(n2);
        gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH);
        Thread.sleep(300);
        // saat ayarı: bağlantının çalıştığını da gösterir
        Calendar c = Calendar.getInstance();
        int y = c.get(Calendar.YEAR);
        ask("saat ayarı", 5, 1, null, 0xA3, y >> 8, y & 255, c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), c.get(Calendar.SECOND));
    }

    private void listen(BluetoothGattCharacteristic n) throws Exception {
        BluetoothGattDescriptor d = n.getDescriptor(CCCD);
        if (!gatt.setCharacteristicNotification(n, true) || d == null) throw new Fail("Kr'nin yanıt kanalı açılamadı.");
        d.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
        if (!gatt.writeDescriptor(d) || until("bildirim", 6) != 0) throw new Fail("Kr'nin yanıt kanalı açılamadı.");
    }

    private void dial(byte[] file) throws Exception {
        byte[] i = ask("ekran bilgisi", 5, 2, null, 0x26, 1);
        if (i.length < 16) throw new Fail("Kr ekran bilgisini vermedi.");
        int w = be(i, 6, 2), h = be(i, 8, 2), cap = be(i, 11, 4);
        if (w != Dial.SIZE || h != Dial.SIZE || i[15] != 2) throw new Fail("Bu saatin kadran türü farklı (" + w + "×" + h + ", tür " + i[15] + "). Saate hiçbir şey gönderilmedi.");
        if (file.length > cap) throw new Fail("Kadran bu saat için büyük.");
        byte[] bat = ask("pil", 5, 1, null, 0xA2);
        if (bat.length >= 2 && (bat[1] & 255) < 15) throw new Fail("Kr'nin pili %" + (bat[1] & 255) + ". Yükleme yarıda kalmasın diye önce şarja tak, %15'i geçince yeniden dene.");
        L.status("Kadran gönderiliyor…");
        ask("yüklemeye başlama", 8, 2, null, 0x26, 2);
        int step = Math.min(241, Math.max(17, mtu - 6)), at = 0, no = 0, mark = 0;
        L.log("parça " + step + " bayt, " + file.length / 1024 + " KB");
        data.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE);
        while (at < file.length) {
            int n = Math.min(step, file.length - at);
            byte[] p = new byte[n + 3];
            p[0] = 0x27; p[1] = (byte) (no >> 8); p[2] = (byte) no;
            System.arraycopy(file, at, p, 3, n);
            push(p);
            at += n; no++;
            // sondaki yarım parçadan sonra saat onay göndermez
            boolean tail = at == file.length && n < step;
            if (!tail && at / 4096 > mark && take(new byte[]{0x26, 3, 4}, null, 12) == null)
                throw new Fail(lost ? "Gönderirken Kr'nin bağlantısı koptu. Yakınında tutup yeniden gönder." : "Kr yüklemeyi %" + at * 100L / file.length + "'de onaylamadı. Yeniden gönder.");
            mark = at / 4096;
            if (no % 8 == 0) L.progress((int) (at * 100L / file.length));
        }
        L.progress(100);
        Thread.sleep(500);
        byte[] end = ask("bitirme", 15, 2, new byte[]{0x26, 3, 4}, 0x26, 3, 0);
        if (end.length < 3 || end[2] != 0) throw new Fail("Kr kadranı kabul etmedi (" + hex(end) + ").");
    }

    private void weather(Wx.State s) throws Exception {
        List<byte[]> ps = Wx.packets(s);
        if (ps.isEmpty()) throw new Fail("Hava bilgisi yok.");
        for (byte[] p : ps) ask("hava " + p[1], 5, 2, null, p);
        Wx.prefs(ctx).edit().putLong("sentAt", System.currentTimeMillis()).putString("sentText", s.text()).putString("sentKey", s.key()).apply();
    }

    // ---- komut ve yanıt

    private byte[] ask(String name, int sec, int head, byte[] skip, int... v) throws Exception {
        byte[] b = new byte[v.length]; for (int i = 0; i < b.length; i++) b[i] = (byte) v[i];
        return ask(name, sec, head, skip, b);
    }
    /** head: yanıtın komutla aynı olması gereken ilk bayt sayısı */
    private byte[] ask(String name, int sec, int head, byte[] skip, byte[] b) throws Exception {
        inbox.clear(); events.clear();
        L.log("→ " + hex(b));
        cmd.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT); cmd.setValue(b);
        for (int i = 0; !gatt.writeCharacteristic(cmd); i++) { if (lost || i > 60) throw dead(name); Thread.sleep(50); }
        if (until("yazildi", 6) != 0) throw dead(name);
        byte[] r = take(Arrays.copyOf(b, head), skip, sec);
        if (r == null) throw dead(name);
        L.log("← " + hex(r));
        return r;
    }
    private Fail dead(String name) { return new Fail(lost ? "Kr'nin bağlantısı koptu (" + name + ")." : "Kr yanıt vermedi (" + name + ")."); }

    private void push(byte[] p) throws Exception {
        events.clear(); data.setValue(p);
        for (int i = 0; !gatt.writeCharacteristic(data); i++) {
            if (lost) throw new Fail("Gönderirken Kr'nin bağlantısı koptu. Yakınında tutup yeniden gönder.");
            if (i > 1000) throw new Fail("Kr veriyi almayı bıraktı. Yeniden dene.");
            Thread.sleep(5);
        }
        if (until("yazildi", 10) != 0) throw new Fail(lost ? "Gönderirken Kr'nin bağlantısı koptu. Yakınında tutup yeniden gönder." : "Kr veriyi almayı bıraktı. Yeniden dene.");
    }

    private byte[] take(byte[] head, byte[] skip, int sec) throws InterruptedException {
        long end = System.currentTimeMillis() + sec * 1000L;
        while (true) {
            byte[] f = inbox.poll(100, TimeUnit.MILLISECONDS);
            if (f == null) { if (lost || System.currentTimeMillis() > end) return null; continue; }
            if (skip != null && Arrays.equals(f, skip)) continue;
            if (f.length >= head.length && Arrays.equals(Arrays.copyOf(f, head.length), head)) return f;
        }
    }
    /** Olayın durumu (0 iyi); gelmezse ya da bağlantı koparsa -1 */
    private int until(String name, int sec) throws InterruptedException {
        long end = System.currentTimeMillis() + sec * 1000L;
        while (System.currentTimeMillis() < end) {
            String e = events.poll(100, TimeUnit.MILLISECONDS);
            if (e == null) { if (lost) return -1; continue; }
            if (e.startsWith(name + ":")) return Integer.parseInt(e.substring(name.length() + 1));
        }
        return -1;
    }
    private void fire(String n, int st) { events.add(n + ":" + st); }
    private static int be(byte[] b, int o, int n) { int v = 0; for (int i = 0; i < n; i++) v = v << 8 | b[o + i] & 255; return v; }
    static String hex(byte[] b) { StringBuilder s = new StringBuilder(); for (byte x : b) s.append(String.format("%02X", x)); return s.toString(); }

    // ---- Android'in bildirdikleri

    @Override public void onConnectionStateChange(BluetoothGatt g, int st, int now) {
        if (g != gatt && gatt != null) return;
        if (now == BluetoothProfile.STATE_CONNECTED && st == 0) { up = true; fire("bagli", 0); }
        else if (now == BluetoothProfile.STATE_DISCONNECTED) { lost = true; if (!up) L.log("bağlantı durumu " + st); }
    }
    @Override public void onMtuChanged(BluetoothGatt g, int m, int st) { if (st == 0) mtu = m; fire("mtu", st); }
    @Override public void onServicesDiscovered(BluetoothGatt g, int st) { fire("servis", st); }
    @Override public void onDescriptorWrite(BluetoothGatt g, BluetoothGattDescriptor d, int st) { fire("bildirim", st); }
    @Override public void onCharacteristicWrite(BluetoothGatt g, BluetoothGattCharacteristic c, int st) { fire("yazildi", st); }
    @Override public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c) { byte[] v = c.getValue(); if (v != null) inbox.add(v.clone()); }
}
