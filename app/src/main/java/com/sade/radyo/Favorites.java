package com.sade.radyo;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** Favori kanallar; kanal bilgileriyle birlikte cihazda saklanir. */
public class Favorites {
    private final SharedPreferences prefs;
    private final LinkedHashMap<String, Station> map = new LinkedHashMap<>();

    public Favorites(Context ctx) {
        prefs = ctx.getSharedPreferences("favorites", Context.MODE_PRIVATE);
        try {
            JSONArray arr = new JSONArray(prefs.getString("list", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                Station s = Station.fromJson(arr.getJSONObject(i));
                map.put(s.id, s);
            }
        } catch (Exception ignored) { }
    }

    public boolean contains(Station s) {
        return map.containsKey(s.id);
    }

    /** @return true ise favorilere eklendi, false ise cikarildi */
    public boolean toggle(Station s) {
        boolean added;
        if (map.containsKey(s.id)) {
            map.remove(s.id);
            added = false;
        } else {
            map.put(s.id, s);
            added = true;
        }
        save();
        return added;
    }

    public void move(int from, int to) {
        List<Station> l = new ArrayList<>(map.values());
        if (from < 0 || to < 0 || from >= l.size() || to >= l.size()) return;
        l.add(to, l.remove(from));
        map.clear();
        for (Station s : l) map.put(s.id, s);
        save();
    }

    /** Taze kanal bilgisiyle (logo vb.) favorileri guncelle; sirayi korur. */
    public void refresh(List<Station> fresh) {
        boolean changed = false;
        for (Station f : fresh) {
            if (map.containsKey(f.id)) {
                map.put(f.id, f);
                changed = true;
            }
        }
        if (changed) save();
    }

    public void clear() {
        map.clear();
        save();
    }

    public List<Station> all() {
        return new ArrayList<>(map.values());
    }

    private void save() {
        try {
            JSONArray arr = new JSONArray();
            for (Station s : map.values()) arr.put(s.toJson());
            prefs.edit().putString("list", arr.toString()).apply();
        } catch (Exception ignored) { }
    }
}
