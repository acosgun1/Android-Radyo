package com.sade.radyo;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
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
            "/json/stations/search?countrycode=TR&hidebroken=true&order=clickcount&reverse=true&limit=600";

    private final SharedPreferences prefs;

    public StationRepository(Context ctx) {
        prefs = ctx.getSharedPreferences("stations", Context.MODE_PRIVATE);
    }

    public List<Station> loadCached() {
        List<Station> list = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs.getString("list", "[]"));
            for (int i = 0; i < arr.length(); i++) list.add(Station.fromJson(arr.getJSONObject(i)));
        } catch (Exception ignored) { }
        return list;
    }

    /** Ag uzerinden ceker (arka plan thread'inde cagirin). */
    public List<Station> fetch() throws Exception {
        Exception last = null;
        for (String server : SERVERS) {
            try {
                List<Station> list = parse(download(server + PATH));
                if (!list.isEmpty()) {
                    save(list);
                    return list;
                }
            } catch (Exception e) {
                last = e;
            }
        }
        throw last != null ? last : new Exception("Kanal bulunamadı");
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
            String key = name.toLowerCase(new Locale("tr")).replaceAll("\\s+", " ");
            if (!seen.add(key)) continue; // ayni isimli kopyalari ele

            StringBuilder info = new StringBuilder();
            String state = o.optString("state").trim();
            if (!state.isEmpty()) info.append(state);
            String tags = o.optString("tags").trim();
            if (!tags.isEmpty()) {
                String[] t = tags.split(",");
                for (int k = 0; k < Math.min(2, t.length); k++) {
                    if (t[k].trim().isEmpty()) continue;
                    if (info.length() > 0) info.append(" · ");
                    info.append(t[k].trim());
                }
            }
            list.add(new Station(o.optString("stationuuid", url), name, url, info.toString()));
        }
        return list;
    }

    private void save(List<Station> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Station s : list) arr.put(s.toJson());
            prefs.edit().putString("list", arr.toString()).apply();
        } catch (Exception ignored) { }
    }
}
