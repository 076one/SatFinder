package com.hark.satfinder;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;

import java.util.List;
import java.util.Locale;

/** Draws the Clarke belt and satellites over the camera picture. */
public class ArView extends View {
    final float[] R = new float[9]; boolean hasR;
    float decl; double hfov = 50, vfov = 65;
    List<Sat> sats; double[][] look; // per sat: az, el
    double[][] belt;                 // az, el samples
    int target = -1; boolean showAll = true;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final float d;
    static final int ACC = 0xFF38BDF8, OK = 0xFF4ADE80;

    public ArView(Context c) { super(c); d = c.getResources().getDisplayMetrics().density; }

    public void setData(List<Sat> sats, double[][] look, double[][] belt, int target) { this.sats = sats; this.look = look; this.belt = belt; this.target = target; invalidate(); }
    public void setFov(double h, double v) { hfov = h; vfov = v; }
    public void setRotation(float[] r, float decl) { System.arraycopy(r, 0, R, 0, 9); hasR = true; this.decl = decl; invalidate(); }

    /** Projects true az/el to screen; returns {x, y, inFront(1/0)}. */
    float[] proj(double az, double el, int w, int h) {
        double a = Math.toRadians(az - decl), e = Math.toRadians(el);
        double wx = Math.cos(e) * Math.sin(a), wy = Math.cos(e) * Math.cos(a), wz = Math.sin(e);
        double vx = R[0] * wx + R[3] * wy + R[6] * wz;
        double vy = R[1] * wx + R[4] * wy + R[7] * wz;
        double vz = R[2] * wx + R[5] * wy + R[8] * wz;
        double fx = (w / 2.0) / Math.tan(Math.toRadians(hfov / 2)), fy = (h / 2.0) / Math.tan(Math.toRadians(vfov / 2));
        if (vz >= -1e-3) return new float[]{(float) vx, (float) vy, 0};
        return new float[]{(float) (w / 2.0 + fx * vx / -vz), (float) (h / 2.0 - fy * vy / -vz), 1};
    }

    /** Camera axis direction (true az, el). */
    public double[] cameraDir() {
        double vx = -R[2], vy = -R[5], vz = -R[8];
        double az = Geo.norm(Math.toDegrees(Math.atan2(vx, vy)) + decl);
        double el = Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, vz))));
        return new double[]{az, el};
    }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        float cx = w / 2f, cy = h / 2f;
        if (!hasR) {
            p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(15 * d); p.setColor(0xFFFFFFFF);
            c.drawText("Waiting for the motion sensors…", cx, cy, p);
            return;
        }
        // horizon
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f * d); p.setColor(0x88FFFFFF);
        drawCurve(c, w, h, true);
        // Clarke belt
        p.setStrokeWidth(3 * d); p.setColor(0xCCFBBF24);
        drawCurve(c, w, h, false);

        // satellites
        if (sats != null && look != null) {
            p.setTextAlign(Paint.Align.LEFT);
            for (int i = 0; i < sats.size(); i++) {
                if (look[i][1] < -2) continue;
                boolean t = i == target;
                if (!showAll && !t) continue;
                float[] s = proj(look[i][0], look[i][1], w, h);
                if (s[2] == 0 || s[0] < -50 || s[0] > w + 50 || s[1] < -50 || s[1] > h + 50) continue;
                p.setStyle(Paint.Style.FILL);
                p.setColor(t ? ACC : 0xDDFFFFFF);
                c.drawCircle(s[0], s[1], (t ? 9 : 5) * d, p);
                if (t) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3 * d); c.drawCircle(s[0], s[1], 22 * d, p); p.setStyle(Paint.Style.FILL); }
                p.setTextSize((t ? 16 : 11) * d); p.setTypeface(t ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                String lab = sats.get(i).posText() + (t || showAll ? "  " + shortName(sats.get(i).name) : "");
                p.setColor(0xAA000000); c.drawText(lab, s[0] + 11 * d + 1, s[1] - 7 * d + 1, p);
                p.setColor(t ? ACC : 0xFFFFFFFF); c.drawText(lab, s[0] + 11 * d, s[1] - 7 * d, p);
            }
        }

        // crosshair
        double[] cam = cameraDir();
        boolean on = false;
        if (target >= 0 && look != null) {
            double daz = Geo.diff(look[target][0], cam[0]), del = look[target][1] - cam[1];
            on = Math.abs(daz) < 1.5 && Math.abs(del) < 1.5;
            float[] s = proj(look[target][0], look[target][1], w, h);
            boolean visible = s[2] == 1 && s[0] >= 0 && s[0] <= w && s[1] >= 0 && s[1] <= h;
            if (!visible) {
                // arrow towards the target
                double ang = Math.atan2(-del, daz); // screen angle: right = 0, down = +
                float ax = cx + (float) Math.cos(ang) * Math.min(w, h) * 0.36f, ay = cy + (float) Math.sin(ang) * Math.min(w, h) * 0.36f;
                c.save(); c.rotate((float) Math.toDegrees(ang), ax, ay);
                Path pa = new Path(); pa.moveTo(ax + 26 * d, ay); pa.lineTo(ax - 10 * d, ay - 18 * d); pa.lineTo(ax - 10 * d, ay + 18 * d); pa.close();
                p.setStyle(Paint.Style.FILL); p.setColor(ACC); c.drawPath(pa, p); c.restore();
            }
            p.setTextAlign(Paint.Align.CENTER); p.setTextSize(15 * d); p.setTypeface(Typeface.DEFAULT_BOLD);
            String hint = on ? "✓ Pointing at " + sats.get(target).posText()
                : String.format(Locale.US, "%s %.0f°   %s %.0f°", daz > 0 ? "→" : "←", Math.abs(daz), del > 0 ? "↑" : "↓", Math.abs(del));
            p.setColor(0xAA000000); c.drawRect(0, h - 92 * d, w, h - 50 * d, p);
            p.setColor(on ? OK : 0xFFFFFFFF); c.drawText(hint, cx, h - 64 * d, p);
        }
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * d); p.setColor(on ? OK : 0xFFFFFFFF);
        c.drawCircle(cx, cy, 16 * d, p);
        c.drawLine(cx - 30 * d, cy, cx - 18 * d, cy, p); c.drawLine(cx + 18 * d, cy, cx + 30 * d, cy, p);
        c.drawLine(cx, cy - 30 * d, cx, cy - 18 * d, p); c.drawLine(cx, cy + 18 * d, cx, cy + 30 * d, p);
        p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(13 * d); p.setTypeface(Typeface.DEFAULT);
        p.setColor(0xAA000000); c.drawRect(0, 0, w, 30 * d, p);
        p.setColor(0xFFFFFFFF);
        c.drawText(String.format(Locale.US, "Camera  az %.0f° %s   el %.0f°", cam[0], Geo.compass16(cam[0]), cam[1]), cx, 20 * d, p);
    }

    static String shortName(String n) { int i = n.indexOf(" · "); n = i > 0 ? n.substring(0, i) : n; return n.length() > 18 ? n.substring(0, 18) + "…" : n; }

    void drawCurve(Canvas c, int w, int h, boolean horizon) {
        Path path = new Path(); boolean pen = false;
        int n = horizon ? 360 : (belt == null ? 0 : belt.length);
        for (int i = 0; i <= n; i++) {
            double az, el;
            if (horizon) { az = i; el = 0; }
            else { if (i >= n) break; az = belt[i][0]; el = belt[i][1]; if (el < -1) { pen = false; continue; } }
            float[] s = proj(az, el, w, h);
            if (s[2] == 0 || s[0] < -w || s[0] > 2 * w || s[1] < -h || s[1] > 2 * h) { pen = false; continue; }
            if (!pen) { path.moveTo(s[0], s[1]); pen = true; } else path.lineTo(s[0], s[1]);
        }
        c.drawPath(path, p);
    }
}
