package com.hark.satfinder;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/** Pointing math on the WGS84 ellipsoid. Angles in degrees. */
public class Geo {
    static final double A = 6378.137, E2 = 6.69437999014e-3, GEO_R = 42164.17;

    public static class Look {
        public double az, el, dist, skew; // az true from north, skew + = clockwise seen from behind the dish
        public boolean visible() { return el > 0; }
        public double delayMs() { return dist / 299792.458 * 1000.0; }
    }

    /** ECEF to local east/north/up at (lat, lon). */
    static double[] enu(double dx, double dy, double dz, double latR, double lonR) {
        double sl = Math.sin(latR), cl = Math.cos(latR), so = Math.sin(lonR), co = Math.cos(lonR);
        double e = -so * dx + co * dy;
        double n = -sl * co * dx - sl * so * dy + cl * dz;
        double u = cl * co * dx + cl * so * dy + sl * dz;
        return new double[]{e, n, u};
    }

    public static Look look(double lat, double lon, double hMeters, double satLon) {
        double la = Math.toRadians(lat), lo = Math.toRadians(lon), sL = Math.toRadians(satLon);
        double h = hMeters / 1000.0;
        double N = A / Math.sqrt(1 - E2 * Math.sin(la) * Math.sin(la));
        double px = (N + h) * Math.cos(la) * Math.cos(lo), py = (N + h) * Math.cos(la) * Math.sin(lo), pz = (N * (1 - E2) + h) * Math.sin(la);
        double sx = GEO_R * Math.cos(sL), sy = GEO_R * Math.sin(sL);
        double dx = sx - px, dy = sy - py, dz = -pz;
        double[] v = enu(dx, dy, dz, la, lo);
        Look r = new Look();
        r.dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double hz = Math.sqrt(v[0] * v[0] + v[1] * v[1]);
        r.az = norm(Math.toDegrees(Math.atan2(v[0], v[1])));
        r.el = Math.toDegrees(Math.atan2(v[2], hz));
        // polarisation skew: angle between the local vertical and the satellite's "vertical" (Earth's axis),
        // both projected on the plane facing the satellite, seen from behind the dish
        double[] d = {v[0] / r.dist, v[1] / r.dist, v[2] / r.dist};
        double[] up = proj(new double[]{0, 0, 1}, d);
        double[] ax = proj(new double[]{0, Math.cos(la), Math.sin(la)}, d);
        double[] right = cross(d, up);
        double s = Math.toDegrees(Math.atan2(dot(ax, right), dot(ax, up)));
        if (s > 90) s -= 180; if (s < -90) s += 180;
        r.skew = s;
        return r;
    }

    static double[] proj(double[] a, double[] d) {
        double k = dot(a, d);
        double[] r = {a[0] - k * d[0], a[1] - k * d[1], a[2] - k * d[2]};
        double n = Math.sqrt(dot(r, r));
        if (n < 1e-9) return r;
        r[0] /= n; r[1] /= n; r[2] /= n; return r;
    }
    static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    static double[] cross(double[] a, double[] b) { return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]}; }
    public static double norm(double a) { a %= 360; if (a < 0) a += 360; return a; }
    public static double diff(double target, double cur) { double d = (target - cur) % 360; if (d > 180) d -= 360; if (d < -180) d += 360; return d; }

    public static String compass16(double az) {
        String[] n = {"N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW"};
        return n[(int) Math.round(norm(az) / 22.5) % 16];
    }

    /** Sun azimuth/elevation (NOAA approximation), time in ms UTC. */
    public static double[] sun(double lat, double lon, long ms) {
        double jd = ms / 86400000.0 + 2440587.5;
        double t = (jd - 2451545.0) / 36525.0;
        double l0 = norm(280.46646 + t * (36000.76983 + t * 0.0003032));
        double m = 357.52911 + t * (35999.05029 - 0.0001537 * t);
        double e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t);
        double mr = Math.toRadians(m);
        double c = Math.sin(mr) * (1.914602 - t * (0.004817 + 0.000014 * t)) + Math.sin(2 * mr) * (0.019993 - 0.000101 * t) + Math.sin(3 * mr) * 0.000289;
        double tl = l0 + c;
        double om = 125.04 - 1934.136 * t;
        double lam = tl - 0.00569 - 0.00478 * Math.sin(Math.toRadians(om));
        double eps0 = 23 + (26 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60) / 60;
        double eps = eps0 + 0.00256 * Math.cos(Math.toRadians(om));
        double decl = Math.asin(Math.sin(Math.toRadians(eps)) * Math.sin(Math.toRadians(lam)));
        double y = Math.tan(Math.toRadians(eps / 2)); y *= y;
        double l0r = Math.toRadians(l0);
        double eqt = 4 * Math.toDegrees(y * Math.sin(2 * l0r) - 2 * e * Math.sin(mr) + 4 * e * y * Math.sin(mr) * Math.cos(2 * l0r)
                - 0.5 * y * y * Math.sin(4 * l0r) - 1.25 * e * e * Math.sin(2 * mr));
        double minutes = ((ms % 86400000L) + 86400000L) % 86400000L / 60000.0;
        double tst = minutes + eqt + 4 * lon;
        double ha = Math.toRadians(tst / 4 - 180);
        double la = Math.toRadians(lat);
        double cz = Math.sin(la) * Math.sin(decl) + Math.cos(la) * Math.cos(decl) * Math.cos(ha);
        cz = Math.max(-1, Math.min(1, cz));
        double zen = Math.acos(cz);
        double az = Math.toDegrees(Math.atan2(Math.sin(ha), Math.cos(ha) * Math.sin(la) - Math.tan(decl) * Math.cos(la))) + 180;
        return new double[]{norm(az), 90 - Math.toDegrees(zen)};
    }

    /** Local times today (ms) when the sun stands exactly in the satellite's direction, sun above horizon. */
    public static List<long[]> sunAligned(double lat, double lon, double satAz) {
        List<long[]> out = new ArrayList<>();
        Calendar c = Calendar.getInstance(TimeZone.getDefault());
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        long start = c.getTimeInMillis();
        double prev = Double.NaN;
        for (int i = 0; i <= 24 * 60; i++) {
            long t = start + i * 60000L;
            double[] s = sun(lat, lon, t);
            double d = diff(s[0], satAz);
            if (!Double.isNaN(prev) && Math.abs(d) < 30 && Math.abs(prev) < 30 && (prev <= 0 && d > 0 || prev >= 0 && d < 0) && s[1] > 0) {
                out.add(new long[]{t, Math.round(s[1])});
            }
            prev = d;
        }
        return out;
    }
}
