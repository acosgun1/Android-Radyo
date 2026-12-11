package com.sade.radyo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Favori listesi icin basit CSV okuma/yazma (UTF-8, Excel uyumlu). */
final class Csv {
    private Csv() { }

    private static final String[] HEADER =
            {"Sıra", "Ad", "URL", "Ülke", "Etiketler", "Codec", "Bitrate", "Logo", "ID"};

    static String toCsv(List<Station> list) {
        StringBuilder sb = new StringBuilder("﻿"); // BOM: Excel Turkce karakterleri dogru acar
        appendRow(sb, HEADER);
        int n = 1;
        for (Station s : list) {
            appendRow(sb, new String[]{String.valueOf(n++), s.name, s.url, s.cc, s.tags,
                    s.codec, s.bitrate > 0 ? String.valueOf(s.bitrate) : "", s.logo, s.id});
        }
        return sb.toString();
    }

    private static void appendRow(StringBuilder sb, String[] cols) {
        for (int i = 0; i < cols.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(escape(cols[i]));
        }
        sb.append("\r\n");
    }

    private static String escape(String v) {
        if (v == null) return "";
        if (v.indexOf(',') >= 0 || v.indexOf(';') >= 0 || v.indexOf('"') >= 0
                || v.indexOf('\n') >= 0 || v.indexOf('\r') >= 0) {
            return '"' + v.replace("\"", "\"\"") + '"';
        }
        return v;
    }

    /** CSV metninden kanallari okur; ad ve http(s) adresi olmayan satirlari atlar. */
    static List<Station> parse(String text) {
        if (text.startsWith("﻿")) text = text.substring(1);
        List<List<String>> rows = tokenize(text, detectDelimiter(text));
        List<Station> out = new ArrayList<>();
        if (rows.isEmpty()) return out;

        int iName = -1, iUrl = -1, iId = -1, iCc = -1, iTags = -1, iCodec = -1, iBitrate = -1, iLogo = -1;
        List<String> head = rows.get(0);
        boolean hasHeader = false;
        for (int i = 0; i < head.size(); i++) {
            String h = norm(head.get(i));
            switch (h) {
                case "ad": case "isim": case "name": case "kanal": iName = i; hasHeader = true; break;
                case "url": case "adres": case "link": case "stream": iUrl = i; hasHeader = true; break;
                case "id": iId = i; break;
                case "ulke": case "country": case "cc": iCc = i; break;
                case "etiketler": case "etiket": case "tags": case "tur": iTags = i; break;
                case "codec": iCodec = i; break;
                case "bitrate": iBitrate = i; break;
                case "logo": case "favicon": iLogo = i; break;
                default: break;
            }
        }
        int start = hasHeader ? 1 : 0;
        if (!hasHeader || iUrl < 0) { // basliksiz: "ad,url" ya da yalniz url
            iName = 0;
            iUrl = 1;
            start = 0;
            if (!rows.isEmpty() && rows.get(0).size() > 0 && !isHttp(get(rows.get(0), 1))
                    && !isHttp(get(rows.get(0), 0))) start = 1; // ilk satir baslik gibi
        }
        for (int r = start; r < rows.size(); r++) {
            List<String> row = rows.get(r);
            String url = get(row, iUrl).trim();
            String name = get(row, iName).trim();
            if (!isHttp(url) && isHttp(name)) { // tek sutun: sadece adres
                url = name;
                name = "";
            }
            if (!isHttp(url)) continue;
            if (name.isEmpty()) name = url;
            String id = get(row, iId).trim();
            if (id.isEmpty()) id = url;
            int bitrate = 0;
            try {
                bitrate = Integer.parseInt(get(row, iBitrate).trim());
            } catch (Exception ignored) { }
            out.add(new Station(id, name, url, get(row, iTags).trim(), get(row, iCodec).trim(),
                    bitrate, get(row, iCc).trim(), get(row, iLogo).trim()));
        }
        return out;
    }

    private static boolean isHttp(String s) {
        String l = s.trim().toLowerCase(Locale.ROOT);
        return l.startsWith("http://") || l.startsWith("https://");
    }

    private static String get(List<String> row, int i) {
        return i >= 0 && i < row.size() ? row.get(i) : "";
    }

    private static String norm(String s) {
        return s.trim().toLowerCase(new Locale("tr")).replace("ı", "i").replace("ü", "u")
                .replace("ö", "o").replace("ş", "s").replace("ç", "c").replace("ğ", "g")
                .replace(" ", "");
    }

    private static char detectDelimiter(String text) {
        int nl = text.indexOf('\n');
        String first = nl < 0 ? text : text.substring(0, nl);
        int semi = 0, comma = 0;
        boolean q = false;
        for (char ch : first.toCharArray()) {
            if (ch == '"') q = !q;
            else if (!q && ch == ';') semi++;
            else if (!q && ch == ',') comma++;
        }
        return semi > comma ? ';' : ',';
    }

    private static List<List<String>> tokenize(String t, char d) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder f = new StringBuilder();
        boolean q = false;
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            if (q) {
                if (ch == '"') {
                    if (i + 1 < t.length() && t.charAt(i + 1) == '"') { f.append('"'); i++; }
                    else q = false;
                } else f.append(ch);
            } else if (ch == '"') q = true;
            else if (ch == d) { row.add(f.toString()); f.setLength(0); }
            else if (ch == '\n' || ch == '\r') {
                if (ch == '\r' && i + 1 < t.length() && t.charAt(i + 1) == '\n') i++;
                row.add(f.toString()); f.setLength(0);
                if (!(row.size() == 1 && row.get(0).trim().isEmpty())) rows.add(row);
                row = new ArrayList<>();
            } else f.append(ch);
        }
        if (f.length() > 0 || !row.isEmpty()) {
            row.add(f.toString());
            if (!(row.size() == 1 && row.get(0).trim().isEmpty())) rows.add(row);
        }
        return rows;
    }
}
