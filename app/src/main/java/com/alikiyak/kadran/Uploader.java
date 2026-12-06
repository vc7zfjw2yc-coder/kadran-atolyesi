package com.alikiyak.kadran;

import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.os.Build;

import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * KS Pro'ya kadran dosyası gönderir. KIE OS uygulamasının Bluetooth kaydından çıkarılan akış:
 *  komut kanalı 6006/8001 (yaz) + 8002 (bildirim), dosya kanalı 1530/1531 (kontrol) + 1532 (veri).
 * Design: Ali Kıyak
 */
public class Uploader {

    public interface Listener { void log(String s); void progress(int pct); void done(boolean ok, String msg); }

    static UUID u16(int v) { return UUID.fromString(String.format("0000%04x-0000-1000-8000-00805f9b34fb", v)); }
    static final UUID S_CMD = u16(0x6006), C_CMD_W = u16(0x8001), C_CMD_N = u16(0x8002), C_AUX_N = u16(0x8004);
    static final UUID S_FILE = u16(0x1530), C_FILE_CTRL = u16(0x1531), C_FILE_DATA = u16(0x1532);
    static final UUID CCCD = u16(0x2902);

    private final Context ctx; private final Listener L;
    private BluetoothGatt gatt;
    private final Semaphore op = new Semaphore(0);
    private volatile int opStatus;
    private final BlockingQueue<byte[]> cmdQ = new LinkedBlockingQueue<>();
    private final BlockingQueue<byte[]> fileQ = new LinkedBlockingQueue<>();
    private volatile boolean connected;
    private int mtu = 23;
    public static int lastSize;
    /** İsteğe bağlı: saate gönderilecek rehber paketleri (komut 0x06) */
    byte[][] contacts;

    public Uploader(Context c, Listener l) { ctx = c; L = l; }

    public void upload(BluetoothDevice dev, byte[] file, int faceId) { upload(dev, file, faceId, null); }

    /** file null ise yalnız hava durumu gönderilir */
    public void upload(BluetoothDevice dev, byte[] file, int faceId, byte[] weather) {
        upload(dev, file, faceId, weather, null);
    }

    /** Hepsi isteğe bağlı: kadran, hava durumu, bildirim. Saat her bağlantıda telefonla eşitlenir. */
    public void upload(BluetoothDevice dev, byte[] file, int faceId, byte[] weather, byte[] notif) {
        new Thread(() -> runSync(dev, file, faceId, weather, notif)).start();
    }

    /** Aynı iş parçacığında çalışır (arka plan işleri için) */
    public void runSync(BluetoothDevice dev, byte[] file, int faceId, byte[] weather, byte[] notif) {
        {
            try {
                run(dev, file, faceId, weather, notif);
                L.done(true, contacts != null ? "Rehber saate gönderildi." : file != null ? (weather != null ? "Kadran ve hava durumu saate gönderildi." : "Kadran saate gönderildi.")
                        : weather != null ? "Hava durumu saate gönderildi." : notif != null ? "Bildirim iletildi." : "Saat ayarlandı.");
            } catch (Exception e) {
                L.done(false, "Hata: " + e.getMessage());
            } finally {
                if (gatt != null) { try { gatt.disconnect(); gatt.close(); } catch (Exception ignored) {} }
            }
        }
    }

    private void run(BluetoothDevice dev, byte[] file, int faceId, byte[] weather, byte[] notif) throws Exception {
        L.log("Saate bağlanılıyor…");
        if (Build.VERSION.SDK_INT >= 23) gatt = dev.connectGatt(ctx, false, cb, BluetoothDevice.TRANSPORT_LE);
        else gatt = dev.connectGatt(ctx, false, cb);
        waitOp(20, "bağlantı kurulamadı");
        if (!connected) throw new Exception("bağlantı kurulamadı");
        Thread.sleep(300);
        gatt.requestMtu(247);
        try { waitOp(5, "mtu"); } catch (Exception ignored) {}
        L.log("MTU: " + mtu);
        if (mtu < 243) throw new Exception("MTU çok küçük (" + mtu + ")");
        gatt.discoverServices();
        waitOp(15, "servisler bulunamadı");
        BluetoothGattService sc = gatt.getService(S_CMD), sf = gatt.getService(S_FILE);
        if (sc == null || sf == null) throw new Exception("saat servisleri bulunamadı");
        BluetoothGattCharacteristic cw = sc.getCharacteristic(C_CMD_W), cn = sc.getCharacteristic(C_CMD_N),
                an = sc.getCharacteristic(C_AUX_N), fc = sf.getCharacteristic(C_FILE_CTRL), fd = sf.getCharacteristic(C_FILE_DATA);
        if (cw == null || cn == null || fc == null || fd == null) throw new Exception("saat özellikleri eksik");
        enableNotify(cn); if (an != null) enableNotify(an); enableNotify(fc);
        if (Build.VERSION.SDK_INT >= 21) gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH);
        Thread.sleep(400);
        cmdQ.clear(); fileQ.clear();

        // saat ve tarihi telefonla eşitle (KIE OS her bağlantıda bunu yapıyor)
        cmd(cw, 0x04, 0x71, timePayload());
        try { waitCmd(0x01, 5); } catch (Exception ignored) {}
        if (notif != null) {
            cmd(cw, 0x79, 0x71, notif);
            try { waitCmd(0x01, 5); } catch (Exception ignored) {}
        }
        if (file != null) sendFile(cw, fc, fd, file, faceId);
        if (weather != null) {
            L.log("Hava durumu gönderiliyor…");
            cmd(cw, 0x22, 0x71, new byte[]{1, 0});
            waitCmd(0x01, 8);
            cmd(cw, 0x78, 0x71, weather);
            waitCmd(0x01, 8);
        }
        if (contacts != null) {
            // KIE OS "eşleştir" adımı: saatin Bluetooth arama özelliğini açar; kapalıyken saat rehberi reddediyor
            // KIE OS'un rehberden önceki sırası (kayıttan, birebir)
            byte[][] seq = {{0x1a, 0x25, 0x01}, {(byte) 0x91, 0x01, 0x01}, {(byte) 0x93, 0x01}, {0x0c, 0x00},
                    null, {0x0b, 0x25}, {0x30, 0x00, 0x1a, (byte) 0xb4, (byte) 0x8a, 0x02}, {(byte) 0x94, 0x01}};
            for (byte[] e : seq) {
                if (e == null) { cmd(cw, 0x04, 0x71, timePayload()); }
                else { cmd(cw, e[0] & 0xff, 0x71, java.util.Arrays.copyOfRange(e, 1, e.length)); }
                try { waitCmd(0x01, 4); } catch (Exception ignored) {}
                if (e != null && (e[0] & 0xff) == 0x91) Thread.sleep(1000);
            }
            Thread.sleep(1000);
            for (int i = 0; i < contacts.length; i++) {
                L.log("Rehber gönderiliyor… (" + (i + 1) + "/" + contacts.length + ")");
                cmd(cw, 0x06, 0x71, contacts[i]);
                byte[] r = waitCmd(0x01, 8);
                if (r != null && r.length >= 2 && r[1] != 0) throw new Exception("saat rehberi kabul etmedi (" + hex(r) + "). Telefonun Bluetooth ayarlarından \"Ks Pro\"yu eşleştirip tekrar dene.");
            }
        }
    }

    private void sendFile(BluetoothGattCharacteristic cw, BluetoothGattCharacteristic fc, BluetoothGattCharacteristic fd,
                          byte[] file, int faceId) throws Exception {
        L.log("Saat hazırlanıyor…");
        cmd(cw, 0x19, 0x70, new byte[]{2});
        waitCmd(0x19, 8);

        byte[] idb = le32(faceId);
        cmd(cw, 0x1e, 0x70, new byte[]{1, idb[0], idb[1], idb[2], idb[3]});
        byte[] r = waitCmd(0x1e, 8);
        if (r.length < 4) throw new Exception("adres alınamadı");
        byte[] addr = {r[r.length - 4], r[r.length - 3], r[r.length - 2], r[r.length - 1]};
        L.log("Saat yanıtı: " + hex(r));

        cmd(cw, 0x0e, 0x71, new byte[]{0, addr[0], addr[1], addr[2], addr[3]});
        waitCmd(0x01, 8);

        int size = file.length;
        lastSize = size;
        byte[] s4 = le32(size + 4), sz = le32(size);
        write(fc, new byte[]{1, s4[0], s4[1], s4[2], s4[3]}, false);
        expectFile((byte) 1, 10);
        write(fc, new byte[]{2, 4, addr[0], addr[1], addr[2], addr[3], sz[0], sz[1], sz[2], sz[3],
                idb[0], idb[1], idb[2], idb[3], 0x14}, false);
        expectFile((byte) 2, 10);

        L.log("Kadran gönderiliyor (" + (size / 1024) + " KB)…");
        lastSize = size;
        int sent = 0;
        boolean fin = false;
        while (sent < size) {
            int blockEnd = Math.min(size, sent + 2048);
            while (sent < blockEnd) {
                int n = Math.min(240, blockEnd - sent);
                byte[] chunk = new byte[n];
                System.arraycopy(file, sent, chunk, 0, n);
                write(fd, chunk, true);
                sent += n;
            }
            byte[] a = pollFile(15);
            if (a == null) throw new Exception("saat yanıt vermedi (" + sent + ")");
            if (a.length >= 3 && a[0] == 3 && a[1] != 1) throw new Exception("saat veriyi reddetti");
            L.progress((int) (100L * sent / size));
            if (a.length >= 3 && a[0] == 3 && a[2] == 4) { fin = true; break; } // son onay
        }
        long end = System.currentTimeMillis() + 20000;
        while (!fin && System.currentTimeMillis() < end) {
            byte[] a = pollFile(2);
            if (a != null && a.length >= 3 && a[0] == 3 && a[2] == 4) fin = true;
        }
        if (!fin) throw new Exception("saat dosyayı onaylamadı");
        L.log("Tamamlanıyor…");
        write(fc, new byte[]{4}, false);
        expectFile((byte) 4, 15);
        write(fc, new byte[]{5}, false);
        expectFile((byte) 5, 15);
        L.progress(100);
    }

    // ---------- yardımcılar ----------
    private void cmd(BluetoothGattCharacteristic c, int code, int type, byte[] payload) throws Exception {
        byte[] f = new byte[payload.length + 6];
        f[0] = 0x6f; f[1] = (byte) code; f[2] = (byte) type;
        f[3] = (byte) payload.length; f[4] = (byte) (payload.length >> 8);
        System.arraycopy(payload, 0, f, 5, payload.length);
        f[f.length - 1] = (byte) 0x8f;
        write(c, f, true);
    }

    /** cmd kodu ile gelen yanıtın yükünü döndürür; 0x01 ise onay (ack) bekler */
    private byte[] waitCmd(int code, int sec) throws Exception {
        long end = System.currentTimeMillis() + sec * 1000L;
        while (System.currentTimeMillis() < end) {
            byte[] m = cmdQ.poll(end - System.currentTimeMillis(), TimeUnit.MILLISECONDS);
            if (m == null) break;
            if (m.length >= 6 && (m[0] & 0xff) == 0x6f && (m[1] & 0xff) == code) {
                int len = (m[3] & 0xff) | ((m[4] & 0xff) << 8);
                byte[] p = new byte[Math.max(0, Math.min(len, m.length - 6))];
                System.arraycopy(m, 5, p, 0, p.length);
                return p;
            }
        }
        throw new Exception(String.format("komut 0x%02x yanıtsız", code));
    }

    private void expectFile(byte code, int sec) throws Exception {
        long end = System.currentTimeMillis() + sec * 1000L;
        while (System.currentTimeMillis() < end) {
            byte[] m = fileQ.poll(end - System.currentTimeMillis(), TimeUnit.MILLISECONDS);
            if (m == null) break;
            if (m.length >= 2 && m[0] == code) {
                if (m[1] != 1) throw new Exception("saat adımı reddetti (" + code + ", yanıt " + hex(m) + ", dosya " + (lastSize / 1024) + " KB)");
                return;
            }
            if (m.length >= 3 && m[0] == 3 && m[2] == 4) continue; // geç kalan son onay
        }
        throw new Exception("dosya adımı " + code + " yanıtsız");
    }

    private byte[] pollFile(int sec) throws InterruptedException {
        return fileQ.poll(sec, TimeUnit.SECONDS);
    }

    @SuppressWarnings("deprecation")
    private void write(BluetoothGattCharacteristic c, byte[] v, boolean noResp) throws Exception {
        // KIE OS tüm yazmaları yanıtsız (write command) yapıyor
        c.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE);
        c.setValue(v);
        for (int tries = 0; tries < 50; tries++) {
            if (gatt.writeCharacteristic(c)) { waitOp(10, "yazma zaman aşımı"); return; }
            Thread.sleep(20);
        }
        throw new Exception("yazılamadı");
    }

    @SuppressWarnings("deprecation")
    private void enableNotify(BluetoothGattCharacteristic c) throws Exception {
        gatt.setCharacteristicNotification(c, true);
        BluetoothGattDescriptor d = c.getDescriptor(CCCD);
        if (d == null) return;
        d.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
        if (!gatt.writeDescriptor(d)) throw new Exception("bildirim açılamadı");
        waitOp(5, "bildirim açılamadı");
    }

    private void waitOp(int sec, String err) throws Exception {
        if (!op.tryAcquire(sec, TimeUnit.SECONDS)) throw new Exception(err);
        if (!connected) throw new Exception("bağlantı koptu");
    }

    static String hex(byte[] b) { StringBuilder sb = new StringBuilder(); for (byte x : b) sb.append(String.format("%02x", x)); return sb.toString(); }

    /** Yerel saat: yıl(2) ay gün saat dakika saniye 01 00 01 saat_dilimi 00 (KIE OS kaydından) */
    static byte[] timePayload() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        int y = c.get(java.util.Calendar.YEAR);
        int tz = c.getTimeZone().getOffset(c.getTimeInMillis()) / 3600000;
        return new byte[]{(byte) y, (byte) (y >> 8), (byte) (c.get(java.util.Calendar.MONTH) + 1), (byte) c.get(java.util.Calendar.DAY_OF_MONTH),
                (byte) c.get(java.util.Calendar.HOUR_OF_DAY), (byte) c.get(java.util.Calendar.MINUTE), (byte) c.get(java.util.Calendar.SECOND),
                1, 0, 1, (byte) tz, 0};
    }

    /** Bildirim paketi: [kalan uzunluk(2)][5 sıfır] + kayıtlar [uzunluk(2)][etiket][değer]: 1 tür, 2 başlık, 3 metin, 4 zaman */
    static byte[] notifPayload(String title, String text) {
        java.io.ByteArrayOutputStream e = new java.io.ByteArrayOutputStream();
        entry(e, 1, new byte[]{0x0e});
        entry(e, 2, cut(title, 60));
        entry(e, 3, cut(text, 200));
        entry(e, 4, new java.text.SimpleDateFormat("yyyyMMdd'T'HHmmss", java.util.Locale.US).format(new java.util.Date()).getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        byte[] body = e.toByteArray();
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        int rest = body.length + 5;
        o.write(rest); o.write(rest >> 8);
        for (int i = 0; i < 5; i++) o.write(0);
        o.write(body, 0, body.length);
        return o.toByteArray();
    }

    static void entry(java.io.ByteArrayOutputStream o, int tag, byte[] v) {
        int l = v.length + 1;
        o.write(l); o.write(l >> 8); o.write(tag); o.write(v, 0, v.length);
    }

    /** UTF-8 sınırında keserek en fazla n bayt */
    static byte[] cut(String s, int n) {
        if (s == null) s = "";
        byte[] b = s.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        if (b.length <= n) return b;
        int end = n;
        while (end > 0 && (b[end] & 0xC0) == 0x80) end--;
        return java.util.Arrays.copyOf(b, end);
    }

    static byte[] le32(int v) { return new byte[]{(byte) v, (byte) (v >> 8), (byte) (v >> 16), (byte) (v >> 24)}; }

    private final BluetoothGattCallback cb = new BluetoothGattCallback() {
        @Override public void onConnectionStateChange(BluetoothGatt g, int status, int newState) {
            boolean was = connected;
            connected = newState == BluetoothProfile.STATE_CONNECTED;
            if (connected && !was) op.release();
            if (!connected) op.release();
        }
        @Override public void onMtuChanged(BluetoothGatt g, int m, int status) { mtu = m; op.release(); }
        @Override public void onServicesDiscovered(BluetoothGatt g, int status) { op.release(); }
        @Override public void onDescriptorWrite(BluetoothGatt g, BluetoothGattDescriptor d, int status) { op.release(); }
        @Override public void onCharacteristicWrite(BluetoothGatt g, BluetoothGattCharacteristic c, int status) { opStatus = status; op.release(); }
        @SuppressWarnings("deprecation")
        @Override public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c) {
            byte[] v = c.getValue();
            if (v == null) return;
            v = v.clone();
            if (C_FILE_CTRL.equals(c.getUuid())) fileQ.offer(v);
            else if (C_CMD_N.equals(c.getUuid())) cmdQ.offer(v);
        }
    };
}
