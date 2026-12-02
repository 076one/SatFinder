package com.hark.satfinder;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

import java.util.Locale;

/** Rotating compass dial with the satellite's direction and a tilt gauge. */
public class CompassView extends View {
    float heading = Float.NaN, tilt; boolean upright; double tAz = Double.NaN, tEl; String sat = ""; int accuracy = 3;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final float d;
    int txt = 0xFFF2F2F7, sub = 0xFF9A9AAE, card = 0xFF1C1C27, acc = 0xFF38BDF8, ok = 0xFF4ADE80, warn = 0xFFFBBF24;

    public CompassView(Context c) { super(c); d = c.getResources().getDisplayMetrics().density; }

    public void colors(int txt, int sub, int card, int acc, int ok) { this.txt = txt; this.sub = sub; this.card = card; this.acc = acc; this.ok = ok; invalidate(); }

    public void set(float heading, float tilt, boolean upright, double tAz, double tEl, String sat, int accuracy) {
        this.heading = heading; this.tilt = tilt; this.upright = upright; this.tAz = tAz; this.tEl = tEl; this.sat = sat; this.accuracy = accuracy;
        invalidate();
    }

    public double azError() { return Double.isNaN(heading) || Double.isNaN(tAz) ? Double.NaN : Geo.diff(tAz, heading); }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        float cx = w / 2f, r = Math.min(w * 0.42f, h * 0.30f), cy = r + 70 * d;
        double err = azError();
        boolean aligned = !Double.isNaN(err) && Math.abs(err) <= 1.5;

        // dial
        p.setStyle(Paint.Style.FILL); p.setColor(card); c.drawCircle(cx, cy, r + 14 * d, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3 * d); p.setColor(aligned ? ok : sub); c.drawCircle(cx, cy, r + 14 * d, p);
        float hd = Float.isNaN(heading) ? 0 : heading;
        c.save();
        c.rotate(-hd, cx, cy);
        p.setTextAlign(Paint.Align.CENTER);
        for (int a = 0; a < 360; a += 5) {
            boolean big = a % 30 == 0, mid = a % 10 == 0;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth((big ? 2.5f : 1.2f) * d);
            p.setColor(big ? txt : sub);
            float len = (big ? 16 : mid ? 10 : 6) * d;
            double ra = Math.toRadians(a);
            float sx = cx + (float) Math.sin(ra) * r, sy = cy - (float) Math.cos(ra) * r;
            float ex = cx + (float) Math.sin(ra) * (r - len), ey = cy - (float) Math.cos(ra) * (r - len);
            c.drawLine(sx, sy, ex, ey, p);
            if (big) {
                String lab = a == 0 ? "N" : a == 90 ? "E" : a == 180 ? "S" : a == 270 ? "W" : String.valueOf(a);
                p.setStyle(Paint.Style.FILL);
                p.setTextSize((a % 90 == 0 ? 18 : 12) * d);
                p.setColor(a == 0 ? 0xFFF87171 : txt);
                p.setTypeface(a % 90 == 0 ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                float tx = cx + (float) Math.sin(ra) * (r - 34 * d), ty = cy - (float) Math.cos(ra) * (r - 34 * d) + 6 * d;
                c.save(); c.rotate(a, tx, ty - 6 * d); c.drawText(lab, tx, ty, p); c.restore();
            }
        }
        // satellite marker on the dial
        if (!Double.isNaN(tAz)) {
            double ra = Math.toRadians(tAz);
            float mx = cx + (float) Math.sin(ra) * (r - 62 * d), my = cy - (float) Math.cos(ra) * (r - 62 * d);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4 * d); p.setColor(aligned ? ok : acc);
            c.drawLine(cx, cy, mx, my, p);
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(mx, my, 11 * d, p);
            p.setColor(0xFF000000); p.setTextSize(11 * d); p.setTypeface(Typeface.DEFAULT_BOLD);
            c.drawText("S", mx, my + 4 * d, p);
        }
        c.restore();

        // fixed heading pointer
        Path tri = new Path();
        tri.moveTo(cx, cy - r - 22 * d); tri.lineTo(cx - 12 * d, cy - r - 2 * d); tri.lineTo(cx + 12 * d, cy - r - 2 * d); tri.close();
        p.setStyle(Paint.Style.FILL); p.setColor(aligned ? ok : txt); c.drawPath(tri, p);
        p.setColor(txt); c.drawCircle(cx, cy, 5 * d, p);

        // readouts
        p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(30 * d); p.setColor(txt);
        c.drawText(Float.isNaN(heading) ? "—" : String.format(Locale.US, "%.0f°", Geo.norm(heading)), cx, 44 * d, p);
        float y = cy + r + 56 * d;
        p.setTextSize(22 * d);
        if (Double.isNaN(err)) { p.setColor(sub); c.drawText("Waiting for compass…", cx, y, p); }
        else if (aligned) { p.setColor(ok); c.drawText("✓ On target  " + String.format(Locale.US, "%.0f°", tAz), cx, y, p); }
        else {
            p.setColor(Math.abs(err) < 5 ? warn : txt);
            c.drawText(String.format(Locale.US, "%s %.0f°  %s", err > 0 ? "Turn right" : "Turn left", Math.abs(err), err > 0 ? "→" : "←"), cx, y, p);
        }
        p.setTypeface(Typeface.DEFAULT); p.setTextSize(14 * d); p.setColor(sub);
        c.drawText(sat + "  ·  azimuth " + (Double.isNaN(tAz) ? "—" : String.format(Locale.US, "%.1f°", tAz)), cx, y + 26 * d, p);
        c.drawText(upright ? "Phone upright: camera direction is measured" : "Phone flat: top edge direction is measured", cx, y + 46 * d, p);

        // tilt gauge
        float gy = y + 78 * d, gx0 = 28 * d, gx1 = w - 28 * d;
        RectF bar = new RectF(gx0, gy, gx1, gy + 14 * d);
        p.setStyle(Paint.Style.FILL); p.setColor(card); c.drawRoundRect(bar, 7 * d, 7 * d, p);
        float k = (gx1 - gx0) / 90f;
        float tx = gx0 + (float) Math.max(0, Math.min(90, tEl)) * k;
        p.setColor(acc); c.drawRect(tx - 2 * d, gy - 6 * d, tx + 2 * d, gy + 20 * d, p);
        float cxp = gx0 + Math.max(0, Math.min(90, tilt)) * k;
        boolean tOk = Math.abs(tilt - tEl) <= 1.0;
        p.setColor(tOk ? ok : txt); c.drawCircle(cxp, gy + 7 * d, 9 * d, p);
        p.setColor(sub); p.setTextSize(13 * d);
        p.setTextAlign(Paint.Align.LEFT); c.drawText("0°", gx0, gy + 36 * d, p);
        p.setTextAlign(Paint.Align.RIGHT); c.drawText("90°", gx1, gy + 36 * d, p);
        p.setTextAlign(Paint.Align.CENTER); p.setColor(tOk ? ok : txt); p.setTextSize(15 * d);
        c.drawText(String.format(Locale.US, "Tilt %.1f°  ·  target elevation %.1f°", tilt, tEl), cx, gy + 36 * d, p);

        if (accuracy < 2) {
            p.setColor(warn); p.setTextSize(14 * d);
            c.drawText("Compass needs calibration: wave the phone in a figure-8", cx, gy + 62 * d, p);
        }
    }
}
