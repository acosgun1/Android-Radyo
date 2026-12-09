package com.sade.radyo;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Turkiye kanallarini Radio Browser (radio-browser.info) acik veritabanindan ceker.
 * Bu sayede yayin adresleri guncel kalir. Son basarili liste cihazda saklanir.
 */
public class StationRepository {

    private static final String[] SERVERS = {
            "https://de1.api.radio-browser.info",
            "https://fi1.api.radio-browser.info",
            "https://de2.api.radio-browser.info",
            "https://all.api.radio-browser.info"
    };
    private static final String PATH =
            "/json/stations/search?hidebroken=true&order=clickcount&reverse=true";

    private final SharedPreferences prefs;

    public StationRepository(Context ctx) {
        prefs = ctx.getSharedPreferences("stations", Context.MODE_PRIVATE);
    }

    public List<Station> loadCached(String cc) {
        List<Station> list = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs.getString("list2_" + cc, "[]"));
            for (int i = 0; i < arr.length(); i++) list.add(Station.fromJson(arr.getJSONObject(i)));
        } catch (Exception ignored) { }
        return list;
    }

    /** Ag uzerinden ceker (arka plan thread'inde cagirin). */
    public List<Station> fetch(String cc) throws Exception {
        Exception last = null;
        for (String server : SERVERS) {
            try {
                List<Station> list = parse(download(server + PATH + "&limit=600" + ccParam(cc)));
                if (!list.isEmpty()) {
                    save(cc, list);
                    return list;
                }
            } catch (Exception e) {
                last = e;
            }
        }
        throw last != null ? last : new Exception("Kanal bulunamadı");
    }

    private static String ccParam(String cc) {
        return "ALL".equals(cc) ? "" : "&countrycode=" + cc;
    }

    /** Ad veya etiket (tur) ile arar; cc "ALL" ise tum dunyada. Arka plan thread'inde cagirin. */
    public List<Station> search(String cc, String query) throws Exception {
        String q = URLEncoder.encode(query, "UTF-8");
        Exception last = null;
        for (String server : SERVERS) {
            try {
                String base = server + PATH + "&limit=300" + ccParam(cc);
                List<Station> byName = parse(download(base + "&name=" + q));
                List<Station> byTag = parse(download(base + "&tag=" + q));
                List<Station> merged = new ArrayList<>(byName);
                Set<String> ids = new HashSet<>();
                for (Station s : byName) ids.add(s.id);
                for (Station s : byTag) if (ids.add(s.id)) merged.add(s);
                return merged;
            } catch (Exception e) {
                last = e;
            }
        }
        throw last != null ? last : new Exception("Arama başarısız");
    }

    private String download(String address) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", "SadeRadyo/1.0");
        try {
            if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) sb.append(line);
            }
            return sb.toString();
        } finally {
            c.disconnect();
        }
    }

    private List<Station> parse(String json) throws Exception {
        JSONArray arr = new JSONArray(json);
        List<Station> list = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            String name = o.optString("name").trim();
            String url = o.optString("url_resolved");
            if (url.isEmpty()) url = o.optString("url");
            if (name.isEmpty() || url.isEmpty()) continue;
            String key = name.toLowerCase(new Locale("tr")).replaceAll("\\s+", " ") + "|" + o.optString("countrycode");
            if (!seen.add(key)) continue; // ayni isimli kopyalari ele

            list.add(new Station(o.optString("stationuuid", url), name, url,
                    o.optString("tags").trim(), o.optString("codec").trim(), o.optInt("bitrate"), o.optString("countrycode").trim(), o.optString("favicon").trim()));
        }
        return list;
    }

    private void save(String cc, List<Station> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Station s : list) arr.put(s.toJson());
            prefs.edit().putString("list2_" + cc, arr.toString()).apply();
        } catch (Exception ignored) { }
    }
}
