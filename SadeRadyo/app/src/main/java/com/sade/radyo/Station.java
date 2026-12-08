package com.sade.radyo;

import org.json.JSONException;
import org.json.JSONObject;

/** Tek bir radyo kanali. */
public class Station {
    public final String id;
    public final String name;
    public final String url;
    public final String info;

    public Station(String id, String name, String url, String info) {
        this.id = id;
        this.name = name;
        this.url = url;
        this.info = info == null ? "" : info;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("name", name);
        o.put("url", url);
        o.put("info", info);
        return o;
    }

    public static Station fromJson(JSONObject o) {
        return new Station(o.optString("id"), o.optString("name"),
                o.optString("url"), o.optString("info"));
    }
}
