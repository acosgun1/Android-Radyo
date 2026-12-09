package com.sade.radyo;

/** Ulke listesi: {kod, Turkce ad} */
final class Countries {
    private Countries() { }

    static final String[][] LIST = {
            {"ALL", "Tüm Dünya"}, {"TR", "Türkiye"}, {"DE", "Almanya"}, {"AZ", "Azerbaycan"}, {"US", "Amerika Birleşik Devletleri"},
            {"AT", "Avusturya"}, {"BE", "Belçika"}, {"BG", "Bulgaristan"}, {"CZ", "Çekya"},
            {"CN", "Çin"}, {"DK", "Danimarka"}, {"FI", "Finlandiya"}, {"FR", "Fransa"},
            {"NL", "Hollanda"}, {"GB", "Birleşik Krallık"}, {"IR", "İran"}, {"ES", "İspanya"},
            {"SE", "İsveç"}, {"CH", "İsviçre"}, {"IT", "İtalya"}, {"JP", "Japonya"},
            {"KZ", "Kazakistan"}, {"CY", "Kıbrıs"}, {"KR", "Güney Kore"}, {"HR", "Hırvatistan"},
            {"IN", "Hindistan"}, {"IQ", "Irak"}, {"IE", "İrlanda"}, {"IL", "İsrail"},
            {"CA", "Kanada"}, {"HU", "Macaristan"}, {"EG", "Mısır"}, {"MX", "Meksika"},
            {"NO", "Norveç"}, {"UZ", "Özbekistan"}, {"PL", "Polonya"}, {"PT", "Portekiz"},
            {"RO", "Romanya"}, {"RU", "Rusya"}, {"SA", "Suudi Arabistan"}, {"RS", "Sırbistan"},
            {"GR", "Yunanistan"}, {"UA", "Ukrayna"}, {"BR", "Brezilya"}, {"AR", "Arjantin"},
            {"AU", "Avustralya"}, {"BA", "Bosna-Hersek"}, {"AL", "Arnavutluk"}, {"MK", "Kuzey Makedonya"},
            {"GE", "Gürcistan"}, {"SY", "Suriye"}, {"LB", "Lübnan"}, {"AE", "Birleşik Arap Emirlikleri"},
            {"MA", "Fas"}, {"DZ", "Cezayir"}, {"ZA", "Güney Afrika"}, {"KG", "Kırgızistan"}
    };

    static String flag(String cc) {
        if ("ALL".equals(cc)) return "🌍";
        if (cc == null || cc.length() != 2) return "🌐";
        int a = Character.codePointAt(cc, 0) - 'A' + 0x1F1E6;
        int b = Character.codePointAt(cc, 1) - 'A' + 0x1F1E6;
        return new String(Character.toChars(a)) + new String(Character.toChars(b));
    }

    static String name(String cc) {
        for (String[] c : LIST) if (c[0].equals(cc)) return c[1];
        return cc;
    }
}
