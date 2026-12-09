package com.sade.radyo;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;

/** Tek bir radyo kanali. */
public class Station {
    private static final Locale TR = new Locale("tr");

    public final String id;
    public final String name;
    public final String url;
    public final String tags;
    public final String codec;
    public final int bitrate;
    public final String cc;
    public final String logo;

    public Station(String id, String name, String url, String tags, String codec, int bitrate, String cc, String logo) {
        this.id = id;
        this.name = name;
        this.url = url;
        this.tags = tags == null ? "" : tags;
        this.codec = codec == null ? "" : codec;
        this.bitrate = bitrate;
        this.cc = cc == null ? "" : cc;
        this.logo = logo == null ? "" : logo;
    }

    /** Pop, Rock, Türkü, Slow veya "" */
    public String category() {
        String t = (tags + " " + name).toLowerCase(TR);
        if (has(t, "türkü", "turku", "türk halk", "halk müzi", "folk", "thm", "anadolu", "arabesk")) return "Türkü";
        if (has(t, "rock", "alternati", "metal", "punk", "indie")) return "Rock";
        if (has(t, "slow", "jazz", "caz", "klasik", "classical", "akustik", "acoustic", "blues", "lounge", "chill", "easy listening")) return "Slow";
        if (has(t, "pop", "hit", "dance")) return "Pop";
        return "";
    }

    public String icon() {
        switch (category()) {
            case "Pop": return "🎵";
            case "Rock": return "🎸";
            case "Türkü": return "🪕";
            case "Slow": return "🎧";
        }
        String t = (tags + " " + name).toLowerCase(TR);
        if (has(t, "haber", "news", "talk", "spor", "sport")) return "🎙️";
        if (has(t, "dini", "religio", "islam", "kuran")) return "🕌";
        return "📻";
    }

    /** "Rock, Alternatif" bicimi */
    public String tagText() {
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (String raw : tags.split(",")) {
            String t = raw.trim();
            if (t.isEmpty()) continue;
            if (sb.length() > 0) sb.append(", ");
            sb.append(t.substring(0, 1).toUpperCase(TR)).append(t.substring(1));
            if (++n == 2) break;
        }
        return sb.length() == 0 ? "Canlı yayın" : sb.toString();
    }

    public String codecText() {
        StringBuilder sb = new StringBuilder();
        if (!codec.isEmpty()) sb.append(codec.toUpperCase(Locale.ROOT));
        if (bitrate > 0) {
            if (sb.length() > 0) sb.append(" • ");
            sb.append(bitrate).append(" kbps");
        }
        return sb.length() == 0 ? "Canlı yayın akışı" : sb.toString();
    }

    private static boolean has(String text, String... words) {
        for (String w : words) if (text.contains(w)) return true;
        return false;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("name", name);
        o.put("url", url);
        o.put("tags", tags);
        o.put("codec", codec);
        o.put("bitrate", bitrate);
        o.put("cc", cc);
        o.put("logo", logo);
        return o;
    }

    public static Station fromJson(JSONObject o) {
        return new Station(o.optString("id"), o.optString("name"), o.optString("url"),
                o.optString("tags", o.optString("info")), o.optString("codec"), o.optInt("bitrate"), o.optString("cc"), o.optString("logo"));
    }
}
