package com.hark.satfinder;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Geostationary TV satellites. Position in degrees, east positive, west negative. */
public class Sat {
    public final String name; public final double pos; public final boolean custom;
    public Sat(String name, double pos, boolean custom) { this.name = name; this.pos = pos; this.custom = custom; }

    public String posText() { return posText(pos); }
    public static String posText(double p) {
        double a = Math.abs(p);
        String n = (a == Math.floor(a)) ? String.valueOf((int) a) : String.format(Locale.US, "%.1f", a);
        return n + "°" + (p < 0 ? "W" : "E");
    }
    public String key() { return String.format(Locale.US, "%.2f|%s", pos, name); }

    /** Parses "13E", "7W", "-7", "28.2 e", "4.8°E". Returns NaN on failure. */
    public static double parsePos(String s) {
        if (s == null) return Double.NaN;
        String t = s.trim().toUpperCase(Locale.US).replace("°", "").replace(",", ".").replace(" ", "");
        if (t.isEmpty()) return Double.NaN;
        double sign = 1;
        if (t.endsWith("W")) { sign = -1; t = t.substring(0, t.length() - 1); }
        else if (t.endsWith("E")) t = t.substring(0, t.length() - 1);
        try {
            double v = Double.parseDouble(t) * sign;
            if (v < -180 || v > 180) return Double.NaN;
            return v;
        } catch (Exception e) { return Double.NaN; }
    }

    static final Object[][] BUILTIN = {
        {"EchoStar / DISH 129W", -129.0}, {"Galaxy 14", -125.0}, {"EchoStar 14 / DISH", -119.0}, {"Eutelsat 117 West A/B", -117.0},
        {"Eutelsat 113 West A", -113.0}, {"Anik F2", -111.1}, {"Anik G1 / F1R", -107.3}, {"SES-11 / AMC-15", -105.0},
        {"SES-3", -103.0}, {"SES-1 / DirecTV", -101.0}, {"Galaxy 16", -99.0}, {"Galaxy 19", -97.0},
        {"Galaxy 17", -91.0}, {"SES-2", -87.0}, {"Star One D2", -70.0}, {"Eutelsat 65 West A", -65.0},
        {"Amazonas Nexus", -61.0}, {"Intelsat 21", -58.0}, {"Intelsat 34", -55.5}, {"Intelsat 23", -53.0},
        {"Intelsat 14", -45.0}, {"SES-6", -40.5}, {"Intelsat 35e", -34.5}, {"Hispasat 30W-5 / 30W-6", -30.0},
        {"SES-4", -22.0}, {"Intelsat 37e", -18.0}, {"Telstar 12 Vantage", -15.0}, {"Express AM8", -14.0},
        {"Eutelsat 8 West B", -8.0}, {"Nilesat 201/301 · Eutelsat 7 West A", -7.0}, {"Eutelsat 5 West B", -5.0},
        {"Amos 3/7", -4.0}, {"Thor 5/6/7 · Intelsat 10-02", -0.8}, {"Eutelsat 3B", 3.0}, {"Astra 4A · SES-5", 4.8},
        {"Eutelsat 7B/7C", 7.0}, {"Eutelsat 9B", 9.0}, {"Eutelsat 10B", 10.0}, {"Hot Bird 13F/13G", 13.0},
        {"Eutelsat 16A", 16.0}, {"Astra 1KR/1L/1M/1N/1P", 19.2}, {"Eutelsat 21B", 21.5}, {"Astra 3C", 23.5},
        {"Es'hail 1 · Eutelsat 25B", 25.5}, {"Badr 4/5/6/7/8 (Arabsat)", 26.0}, {"Astra 2E/2F/2G", 28.2},
        {"Arabsat 5A", 30.5}, {"Türksat 5A", 31.0}, {"Astra 5B", 31.5}, {"Eutelsat 36B/36D · Express AMU1", 36.0},
        {"Hellas Sat 3/4", 39.0}, {"Express AM7", 40.0}, {"Türksat 3A/4A/6A", 42.0}, {"Intelsat 38 · Azerspace 2", 45.0},
        {"Azerspace 1", 46.0}, {"Türksat 4B", 50.0}, {"TürkmenÄlem 52E / MonacoSAT", 52.0}, {"Al Yah 1 (Yahsat)", 52.5},
        {"Express AM6", 53.0}, {"Yamal 402", 54.9}, {"Express AT1", 56.0}, {"NSS 12", 57.0},
        {"Intelsat 33e", 60.0}, {"Intelsat 39", 62.0}, {"Intelsat 17", 66.0}, {"Intelsat 20/36", 68.5},
        {"Eutelsat 70B", 70.5}, {"GSAT-24 / Insat", 74.0}, {"ABS 2/2A", 75.0}, {"Apstar 7", 76.5},
        {"Thaicom 6/8", 78.5}, {"GSAT-30 / GSAT-10", 83.0}, {"Intelsat 15 · Horizons 2", 85.2}, {"ChinaSat 12", 87.5},
        {"ST-2", 88.0}, {"Yamal 401", 90.0}, {"MEASAT 3/3a/3b", 91.5}, {"GSAT-15/17", 93.5},
        {"SES-8 / SES-12", 95.0}, {"AsiaSat 5", 100.5}, {"AsiaSat 7", 105.5}, {"SES-9 / Telkom", 108.2},
        {"BSAT / JCSAT 110", 110.0}, {"Palapa D / Koreasat", 113.0}, {"ChinaSat 6B", 115.5}, {"AsiaSat 9", 122.0},
        {"JCSAT-4B", 124.0}, {"JCSAT-3A", 128.0}, {"Express AM5", 140.0}, {"Superbird C2", 144.0},
        {"Optus D3 / Optus 10", 156.0}, {"Optus D1", 160.0}, {"Intelsat 19", 166.0}, {"Intelsat 18", 180.0},
    };

    public static List<Sat> all(SharedPreferences p) {
        List<Sat> l = new ArrayList<>();
        for (Object[] o : BUILTIN) l.add(new Sat((String) o[0], (Double) o[1], false));
        String c = p.getString("custom", "");
        for (String line : c.split("\n")) {
            int i = line.indexOf('|');
            if (i <= 0) continue;
            try { l.add(new Sat(line.substring(i + 1), Double.parseDouble(line.substring(0, i)), true)); } catch (Exception ignored) { }
        }
        Collections.sort(l, new Comparator<Sat>() { public int compare(Sat a, Sat b) { return Double.compare(a.pos, b.pos); } });
        return l;
    }

    public static void addCustom(SharedPreferences p, String name, double pos) {
        String c = p.getString("custom", "");
        c += String.format(Locale.US, "%.2f|%s\n", pos, name.replace("\n", " ").replace("|", "/"));
        p.edit().putString("custom", c).apply();
    }

    public static void removeCustom(SharedPreferences p, Sat s) {
        StringBuilder sb = new StringBuilder();
        for (String line : p.getString("custom", "").split("\n")) {
            if (line.trim().isEmpty()) continue;
            if (line.equals(String.format(Locale.US, "%.2f|%s", s.pos, s.name))) continue;
            sb.append(line).append('\n');
        }
        p.edit().putString("custom", sb.toString()).apply();
    }
}
