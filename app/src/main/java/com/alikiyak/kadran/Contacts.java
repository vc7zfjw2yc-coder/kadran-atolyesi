package com.alikiyak.kadran;

import android.content.Context;
import android.database.Cursor;
import android.provider.ContactsContract;

import org.json.JSONArray;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** Saatin rehberi (KIE OS'un "Sık kullanılan kişiler" paketi, komut 0x06). Yönetici: Ali Kıyak */
final class Contacts {
    static final int MAX = 50;

    /** [00 01 toplam] + her kişi [01 01 sıra][02 uz ad][03 uz numara]; büyük listeler birden çok pakete bölünür */
    static byte[][] packets(List<String[]> list) {
        int n = Math.min(list.size(), MAX);
        byte[] head = {0, 1, (byte) n};
        List<byte[]> out = new ArrayList<>();
        ByteArrayOutputStream cur = new ByteArrayOutputStream();
        cur.write(head, 0, head.length);
        for (int i = 0; i < n; i++) {
            String name = list.get(i)[0];
            if (name.codePointCount(0, name.length()) > 20) name = name.substring(0, name.offsetByCodePoints(0, 20));
            byte[] nb = Uploader.cut(name, 40);
            byte[] tb = Uploader.cut(clean(list.get(i)[1]), 20);
            ByteArrayOutputStream e = new ByteArrayOutputStream();
            e.write(1); e.write(1); e.write(i + 1);
            e.write(2); e.write(nb.length); e.write(nb, 0, nb.length);
            e.write(3); e.write(tb.length); e.write(tb, 0, tb.length);
            if (cur.size() + e.size() > 230 && cur.size() > head.length) { out.add(cur.toByteArray()); cur = new ByteArrayOutputStream(); cur.write(head, 0, head.length); }
            byte[] eb = e.toByteArray(); cur.write(eb, 0, eb.length);
        }
        out.add(cur.toByteArray());
        return out.toArray(new byte[0][]);
    }

    static String clean(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) if ("0123456789+*#()".indexOf(c) >= 0) b.append(c);
        return b.toString();
    }

    /** Telefon rehberindeki numaralı kişiler (ad, numara), ada göre sıralı */
    static List<String[]> phoneContacts(Context ctx) {
        LinkedHashMap<String, String[]> map = new LinkedHashMap<>();
        try (Cursor c = ctx.getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                new String[]{ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER},
                null, null, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " COLLATE LOCALIZED ASC")) {
            while (c != null && c.moveToNext()) {
                String name = c.getString(0), num = c.getString(1);
                if (num == null) continue;
                if (name == null || name.isEmpty()) name = num;
                String key = name + "|" + clean(num);
                if (!map.containsKey(key)) map.put(key, new String[]{name, num});
            }
        } catch (Exception ignored) {}
        return new ArrayList<>(map.values());
    }

    static List<String[]> load(android.content.SharedPreferences p) {
        List<String[]> l = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(p.getString("kisiler", "[]"));
            for (int i = 0; i < a.length(); i++) { JSONArray e = a.getJSONArray(i); l.add(new String[]{e.getString(0), e.getString(1)}); }
        } catch (Exception ignored) {}
        return l;
    }

    static void save(android.content.SharedPreferences p, List<String[]> l) {
        JSONArray a = new JSONArray();
        for (String[] k : l) { JSONArray e = new JSONArray(); e.put(k[0]); e.put(k[1]); a.put(e); }
        p.edit().putString("kisiler", a.toString()).apply();
    }

    static boolean contains(List<String[]> l, String[] k) {
        for (String[] x : l) if (x[0].equals(k[0]) && clean(x[1]).equals(clean(k[1]))) return true;
        return false;
    }

    static byte[] utf8(String s) { return s.getBytes(StandardCharsets.UTF_8); }
}
