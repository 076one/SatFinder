package com.hark.satfinder;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Camera;
import android.hardware.GeomagneticField;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.net.wifi.WifiManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;
import android.media.MediaPlayer;
import android.app.Dialog;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity implements SensorEventListener, LocationListener, Gms.Events {
    static final String VERSION = "0.1.13";
    static final int BG = 0xFF0E1116, CARD = 0xFF181C24, CARD2 = 0xFF232836, TXT = 0xFFF2F4F8, SUB = 0xFF98A0B3,
            ACC = 0xFF38BDF8, OK = 0xFF4ADE80, WARN = 0xFFFBBF24, BAD = 0xFFF87171;

    final Handler ui = new Handler(Looper.getMainLooper());
    SharedPreferences prefs;
    List<Sat> sats; Sat sel;
    double lat = Double.NaN, lon = Double.NaN, alt = 0; float accM = -1; String locSrc = "";
    boolean manualLoc; float decl;

    FrameLayout content; LinearLayout tabBar; int tab = -1; View[] pages = new View[4]; TextView[] tabBtns = new TextView[4];
    Tone tone = new Tone();

    static final java.util.HashMap<String, String> FA = new java.util.HashMap<>();
    static {
        FA.put("AZIMUTH (TRUE)", "آزیموت (واقعی)");
        FA.put("All satellites", "همه ماهواره‌ها");
        FA.put("CHANNELS", "کانال‌ها");
        FA.put("CLEAR LINE OF SIGHT", "دید باز");
        FA.put("COMPASS (MAGNETIC)", "قطب‌نما (مغناطیسی)");
        FA.put("CONNECT", "اتصال");
        FA.put("Change", "تغییر");
        FA.put("Channels", "کانال‌ها");
        FA.put("Clear", "پاک کردن");
        FA.put("Close", "بستن");
        FA.put("Connect", "اتصال");
        FA.put("Copy", "کپی");
        FA.put("DISTANCE & DELAY", "فاصله و تأخیر");
        FA.put("Double-tap a channel to select it.", "برای انتخاب کانال دو بار بزن.");
        FA.put("ELEVATION", "زاویه ارتفاع");
        FA.put("Enter manually", "ورود دستی");
        FA.put("Find receiver  ·  Log ›", "یافتن رسیور  ·  لاگ ›");
        FA.put("Find receiver & log", "یافتن رسیور و لاگ");
        FA.put("For receivers that work with the G-MScreen app (Mediastar, Starsat, GTMedia …). Receiver and phone on the same Wi-Fi.", "برای رسیورهایی که با G-MScreen کار می‌کنن (مدیااستار، استارست، GTMedia …). رسیور و گوشی روی یک وای‌فای.");
        FA.put("HOW TO AIM", "روش تنظیم");
        FA.put("Hold the phone flat and away from the dish's metal, or upright to aim with the camera. Tilt shows the angle of the phone's top edge (flat) or camera (upright).", "گوشی رو صاف و دور از فلز دیش بگیر، یا ایستاده برای تنظیم با دوربین. شیب، زاویه لبه بالای گوشی (صاف) یا دوربین (ایستاده) رو نشون می‌ده.");
        FA.put("LNB SKEW", "چرخش LNB");
        FA.put("LOG", "لاگ");
        FA.put("Load", "دریافت");
        FA.put("No channel selected. Open the list and double-tap a channel.", "کانالی انتخاب نشده. لیست رو باز کن و روی کانال دو بار بزن.");
        FA.put("Not connected. On the receiver: Menu → Network → enable it, and see its IP there.", "وصل نیست. روی رسیور: منو ← شبکه ← فعالش کن و IP رو همون‌جا ببین.");
        FA.put("Nothing matches. You can add it with “Add custom”.", "چیزی پیدا نشد. با «Add custom» اضافه‌اش کن.");
        FA.put("Nothing selected", "چیزی انتخاب نشده");
        FA.put("Open in USB app", "باز کردن در اپ USB");
        FA.put("Open in VLC", "باز کردن در VLC");
        FA.put("Open list", "باز کردن لیست");
        FA.put("PICTURE", "تصویر");
        FA.put("Pick a channel in the list, then Watch.", "یه کانال از لیست انتخاب کن، بعد پخش.");
        FA.put("Quality — aim for the highest", "کیفیت — بیشترین رو پیدا کن");
        FA.put("RECEIVERS ON THIS WI-FI", "رسیورهای این وای‌فای");
        FA.put("Receiver HDMI → capture dongle → OTG → phone. Then tap Start. Tap the picture for full screen with remote keys.", "HDMI رسیور ← کپچر ← OTG ← گوشی. بعد شروع رو بزن. برای تمام‌صفحه با کلیدهای ریموت روی تصویر بزن.");
        FA.put("Hide keys", "مخفی کردن کلیدها"); FA.put("Connect to the receiver first", "اول به رسیور وصل شو"); FA.put("Menu", "منو"); FA.put("Back", "برگشت"); FA.put("Exit", "خروج");
        FA.put("Receiver", "رسیور");
        FA.put("Reload", "بارگذاری دوباره");
        FA.put("Reset peak", "صفر کردن اوج");
        FA.put("SATELLITE", "ماهواره");
        FA.put("SIGNAL (current channel)", "سیگنال (کانال فعلی)");
        FA.put("Satellite", "ماهواره");
        FA.put("Search", "جستجو");
        FA.put("Send", "ارسال");
        FA.put("Start", "شروع");
        FA.put("Stop", "توقف");
        FA.put("Strength", "قدرت");
        FA.put("TV SCREEN (HDMI capture)", "صفحه تلویزیون (کپچر HDMI)");
        FA.put("Tap Search. It takes about 8 s.", "جستجو رو بزن. حدود ۸ ثانیه طول می‌کشه.");
        FA.put("The picture comes only when the dish is locked on that channel's satellite and the channel is free-to-air. Choosing another channel in the list switches the picture too.", "تصویر فقط وقتی میاد که دیش روی ماهواره‌ی اون کانال قفل باشه و کانال رایگان باشه. انتخاب کانال دیگه تصویر رو هم عوض می‌کنه.");
        FA.put("Tip: copy coordinates from Google Maps (long-press a spot). South and West are negative.", "نکته: مختصات رو از گوگل مپ کپی کن (روی نقطه نگه دار). جنوب و غرب منفی‌اند.");
        FA.put("Use GPS", "استفاده از GPS");
        FA.put("Waiting for GPS…", "در انتظار GPS…");
        FA.put("Watch", "پخش");
        FA.put("What a normal compass shows", "عددی که قطب‌نمای معمولی نشون می‌ده");
        FA.put("YOUR LOCATION", "موقعیت شما");
        FA.put("☀  SUN METHOD (NO COMPASS NEEDED)", "☀  روش خورشید (بدون قطب‌نما)");
        FA.put("Finder", "یاب");
        FA.put("Compass", "قطب‌نما");
        FA.put("Camera", "دوربین");
        FA.put("OK", "باشه");
        FA.put("Check for updates", "بررسی آپدیت");
        FA.put("GitHub", "گیت‌هاب");
    }
    boolean fa;
    String tr(String s) { if (!fa || s == null) return s; String v = FA.get(s); return v != null ? v : s; }

    float dp(float v) { return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()); }
    int px(float v) { return (int) dp(v); }
    GradientDrawable round(int color, float r) { GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(r)); return g; }
    TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(tr(s)); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD); return t;
    }
    Button button(String s, boolean primary) {
        Button b = new Button(this); b.setText(tr(s)); b.setAllCaps(false); b.setTextSize(14);
        b.setTextColor(primary ? 0xFF001018 : TXT); b.setBackground(round(primary ? ACC : CARD2, 12));
        b.setPadding(px(14), 0, px(14), 0); b.setMinHeight(px(44)); b.setMinimumHeight(px(44)); b.setStateListAnimator(null);
        return b;
    }
    LinearLayout card() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(round(CARD, 18)); l.setPadding(px(16), px(14), px(16), px(14)); return l;
    }
    LinearLayout row() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    LinearLayout.LayoutParams lp(int w, int h, float weight, int top) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, weight); p.topMargin = px(top); return p; }
    static final int MP = ViewGroup.LayoutParams.MATCH_PARENT, WC = ViewGroup.LayoutParams.WRAP_CONTENT;
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    // ------------------------------------------------------------------ lifecycle

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("s", 0);
        fa = "fa".equals(prefs.getString("lang", "en"));
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(CARD);
        sats = Sat.all(prefs);
        String key = prefs.getString("sel", "");
        for (Sat s : sats) if (s.key().equals(key)) sel = s;
        if (sel == null) for (Sat s : sats) if (s.pos == 13.0) sel = s;
        manualLoc = prefs.getBoolean("manual", false);
        if (prefs.contains("lat")) {
            lat = prefs.getFloat("lat", 0); lon = prefs.getFloat("lon", 0); alt = prefs.getFloat("alt", 0);
            locSrc = manualLoc ? "manual" : "last known"; accM = -1;
        }

        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(BG);
        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(MP, 0, 1));
        tabBar = row(); tabBar.setBackgroundColor(CARD); tabBar.setPadding(0, px(4), 0, px(4));
        String[] names = {"Finder", "Compass", "Camera", "Receiver"};
        String[] icons = {"◎", "🧭", "📷", "📡"};
        for (int i = 0; i < 4; i++) {
            final int k = i;
            TextView t = text(icons[i] + "\n" + tr(names[i]), 12, SUB, false);
            t.setGravity(Gravity.CENTER); t.setPadding(0, px(6), 0, px(6));
            t.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { show(k); } });
            tabBar.addView(t, new LinearLayout.LayoutParams(0, WC, 1));
            tabBtns[i] = t;
        }
        root.addView(tabBar, new LinearLayout.LayoutParams(MP, WC));
        setContentView(root);
        show(prefs.getInt("tab", 0));
        askPerms();
        new Updater(this).autoCheck();
    }

    void askPerms() {
        List<String> need = new ArrayList<>();
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.ACCESS_FINE_LOCATION);
        if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), 1);
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        if (code == 1) startLocation();
        if (code == 3 && r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) startCapture();
        if (code == 2 && r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED && tab == 2) openCamera();
    }

    SensorManager sm; boolean resumed;

    @Override protected void onResume() {
        super.onResume(); resumed = true;
        sm = (SensorManager) getSystemService(SENSOR_SERVICE);
        Sensor rv = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        if (rv != null) sm.registerListener(this, rv, SensorManager.SENSOR_DELAY_GAME);
        // accelerometer + magnetometer too: used whenever the rotation sensor goes quiet
        Sensor sa = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER), smg = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
        if (sa != null) sm.registerListener(this, sa, SensorManager.SENSOR_DELAY_GAME);
        if (smg != null) sm.registerListener(this, smg, SensorManager.SENSOR_DELAY_GAME);
        Sensor mag = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
        if (rv != null && mag != null) sm.registerListener(accListener, mag, SensorManager.SENSOR_DELAY_UI);
        startLocation();
        if (tab == 2) openCamera();
        if (tab == 3 && gms.isOpen()) startPolling();
        updateTone();
    }

    @Override protected void onPause() {
        super.onPause(); resumed = false;
        if (sm != null) { sm.unregisterListener(this); sm.unregisterListener(accListener); }
        LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        try { lm.removeUpdates(this); } catch (Exception ignored) { }
        closeCamera();
        if (capDev != null) stopCapture("Paused. Tap Start again.");
        if (vidOn || video != null) stopVideo("Paused. Tap Watch to start again.");
        polling = false;
        tone.stop();
    }

    @Override protected void onDestroy() { super.onDestroy(); gms.close(); tone.stop(); }

    void show(int k) {
        if (k < 0 || k > 3) k = 0;
        if (tab == 2 && k != 2) closeCamera();
        if (tab == 3 && k != 3) { polling = false; if (vidOn || video != null) stopVideo("Pick a channel in the list, then Watch."); }
        tab = k; prefs.edit().putInt("tab", k).apply();
        for (int i = 0; i < 4; i++) {
            tabBtns[i].setTextColor(i == k ? ACC : SUB);
            tabBtns[i].setTypeface(i == k ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        if (pages[k] == null) pages[k] = k == 0 ? buildFinder() : k == 1 ? buildCompass() : k == 2 ? buildAr() : buildReceiver();
        content.removeAllViews();
        content.addView(pages[k], new FrameLayout.LayoutParams(MP, MP));
        if (k == 0) refreshFinder();
        if (k == 2) {
            if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) requestPermissions(new String[]{Manifest.permission.CAMERA}, 2);
            else openCamera();
            refreshAr();
        }
        if (k == 3 && gms.isOpen()) startPolling();
        updateTone();
    }

    // ------------------------------------------------------------------ location

    void startLocation() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return;
        LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        try {
            if (!manualLoc) {
                Location best = null;
                for (String pr : lm.getProviders(true)) {
                    Location l = lm.getLastKnownLocation(pr);
                    if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
                }
                if (best != null && (Double.isNaN(lat) || "last known".equals(locSrc))) apply(best, "last known");
            }
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this);
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 3000, 0, this);
        } catch (Exception ignored) { }
    }

    void apply(Location l, String src) {
        lat = l.getLatitude(); lon = l.getLongitude();
        if (l.hasAltitude()) alt = l.getAltitude();
        accM = l.hasAccuracy() ? l.getAccuracy() : -1; locSrc = src;
        prefs.edit().putFloat("lat", (float) lat).putFloat("lon", (float) lon).putFloat("alt", (float) alt).apply();
        locChanged();
    }

    @Override public void onLocationChanged(Location l) {
        if (manualLoc) return;
        String src = LocationManager.GPS_PROVIDER.equals(l.getProvider()) ? "GPS" : "network";
        // ignore a coarse network fix after a good GPS fix
        if ("network".equals(src) && "GPS".equals(locSrc) && accM > 0 && accM < l.getAccuracy()) return;
        apply(l, src);
    }
    @Override public void onStatusChanged(String p, int s, Bundle e) { }
    @Override public void onProviderEnabled(String p) { }
    @Override public void onProviderDisabled(String p) { }

    double[][] lookAll; double[][] belt; Geo.Look selLook;

    void locChanged() {
        if (Double.isNaN(lat)) return;
        decl = new GeomagneticField((float) lat, (float) lon, (float) alt, System.currentTimeMillis()).getDeclination();
        lookAll = new double[sats.size()][];
        for (int i = 0; i < sats.size(); i++) { Geo.Look g = Geo.look(lat, lon, alt, sats.get(i).pos); lookAll[i] = new double[]{g.az, g.el}; }
        belt = new double[361][];
        for (int i = 0; i <= 360; i++) { Geo.Look g = Geo.look(lat, lon, alt, lon - 90 + i * 0.5); belt[i] = new double[]{g.az, g.el}; }
        selLook = sel == null ? null : Geo.look(lat, lon, alt, sel.pos);
        if (tab == 0) refreshFinder();
        if (tab == 2) refreshAr();
    }

    // ------------------------------------------------------------------ finder tab

    TextView locTv, satName, satPos, azTv, azSub, magTv, elTv, elSub, skewTv, skewSub, distTv, sunTv, obsTv, visTv;

    View buildFinder() {
        ScrollView sv = new ScrollView(this);
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(px(14), px(14), px(14), px(20));
        sv.addView(l);

        LinearLayout head = row();
        TextView title = text("Sat Finder", 24, TXT, true);
        head.addView(title, new LinearLayout.LayoutParams(0, WC, 1));
        TextView lang = text(fa ? "EN" : "فا", 15, ACC, true); lang.setPadding(px(12), px(4), px(12), px(4)); lang.setBackground(round(CARD2, 10));
        lang.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { prefs.edit().putString("lang", fa ? "en" : "fa").apply(); recreate(); } });
        head.addView(lang);
        TextView about = text("ⓘ", 22, SUB, false); about.setPadding(px(10), 0, px(4), 0);
        about.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { showAbout(); } });
        head.addView(about);
        l.addView(head);

        // location
        LinearLayout lc = card(); l.addView(lc, lp(MP, WC, 0, 12));
        lc.addView(text("YOUR LOCATION", 11, SUB, true));
        locTv = text("Waiting for GPS…", 15, TXT, false); lc.addView(locTv, lp(MP, WC, 0, 4));
        LinearLayout lr = row(); lc.addView(lr, lp(MP, WC, 0, 10));
        Button gps = button("Use GPS", false), man = button("Enter manually", false);
        lr.addView(gps, new LinearLayout.LayoutParams(0, WC, 1));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0, WC, 1); mlp.leftMargin = px(8);
        lr.addView(man, mlp);
        gps.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            manualLoc = false; prefs.edit().putBoolean("manual", false).apply(); locSrc = "last known";
            if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) askPerms();
            else { startLocation(); toast("Getting a GPS fix — best under open sky"); }
            refreshFinder();
        }});
        man.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { manualDialog(); } });

        // satellite
        LinearLayout sc = card(); l.addView(sc, lp(MP, WC, 0, 12));
        sc.addView(text("SATELLITE", 11, SUB, true));
        LinearLayout sr = row(); sc.addView(sr, lp(MP, WC, 0, 4));
        LinearLayout sn = new LinearLayout(this); sn.setOrientation(LinearLayout.VERTICAL);
        satName = text("", 20, TXT, true); satPos = text("", 15, ACC, true);
        sn.addView(satName); sn.addView(satPos);
        sr.addView(sn, new LinearLayout.LayoutParams(0, WC, 1));
        Button ch = button("Change", true); sr.addView(ch);
        ch.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { pickSat(); } });
        visTv = text("", 13, SUB, false); sc.addView(visTv, lp(MP, WC, 0, 6));

        // results grid
        LinearLayout g1 = row(); l.addView(g1, lp(MP, WC, 0, 12));
        LinearLayout ca = card(), ce = card();
        g1.addView(ca, new LinearLayout.LayoutParams(0, MP, 1));
        LinearLayout.LayoutParams cep = new LinearLayout.LayoutParams(0, MP, 1); cep.leftMargin = px(10); g1.addView(ce, cep);
        ca.addView(text("AZIMUTH (TRUE)", 11, SUB, true)); azTv = text("—", 30, TXT, true); ca.addView(azTv); azSub = text("", 13, SUB, false); ca.addView(azSub);
        ce.addView(text("ELEVATION", 11, SUB, true)); elTv = text("—", 30, TXT, true); ce.addView(elTv); elSub = text("", 13, SUB, false); ce.addView(elSub);
        ce.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { offsetDialog(); } });

        LinearLayout g2 = row(); l.addView(g2, lp(MP, WC, 0, 10));
        LinearLayout cm = card(), ck = card();
        g2.addView(cm, new LinearLayout.LayoutParams(0, MP, 1));
        LinearLayout.LayoutParams ckp = new LinearLayout.LayoutParams(0, MP, 1); ckp.leftMargin = px(10); g2.addView(ck, ckp);
        cm.addView(text("COMPASS (MAGNETIC)", 11, SUB, true)); magTv = text("—", 30, TXT, true); cm.addView(magTv);
        TextView ms = text("What a normal compass shows", 13, SUB, false); cm.addView(ms);
        ck.addView(text("LNB SKEW", 11, SUB, true)); skewTv = text("—", 30, TXT, true); ck.addView(skewTv); skewSub = text("", 13, SUB, false); ck.addView(skewSub);

        LinearLayout dc = card(); l.addView(dc, lp(MP, WC, 0, 10));
        dc.addView(text("DISTANCE & DELAY", 11, SUB, true)); distTv = text("—", 15, TXT, false); dc.addView(distTv, lp(MP, WC, 0, 4));

        LinearLayout su = card(); l.addView(su, lp(MP, WC, 0, 10));
        su.addView(text("☀  SUN METHOD (NO COMPASS NEEDED)", 11, SUB, true)); sunTv = text("—", 15, TXT, false); su.addView(sunTv, lp(MP, WC, 0, 4));

        LinearLayout ob = card(); l.addView(ob, lp(MP, WC, 0, 10));
        ob.addView(text("CLEAR LINE OF SIGHT", 11, SUB, true)); obsTv = text("—", 15, TXT, false); ob.addView(obsTv, lp(MP, WC, 0, 4));

        LinearLayout tips = card(); l.addView(tips, lp(MP, WC, 0, 10));
        tips.addView(text("HOW TO AIM", 11, SUB, true));
        tips.addView(text("1. Set elevation on the dish scale (offset value for offset dishes).\n"
            + "2. Face the azimuth with the Compass tab, standing a few metres from the dish — metal disturbs the compass.\n"
            + "3. Rotate the LNB by the skew.\n"
            + "4. Fine-tune slowly with the Receiver tab's signal meter: move a degree, wait 2 s, watch quality.", 14, TXT, false), lp(MP, WC, 0, 4));
        return sv;
    }

    void refreshFinder() {
        if (locTv == null) return;
        if (Double.isNaN(lat)) locTv.setText("Waiting for location… allow location access or enter it manually.");
        else locTv.setText(String.format(Locale.US, "%.5f, %.5f   ·   %s%s", lat, lon, locSrc,
                accM > 0 ? String.format(Locale.US, " ±%.0f m", accM) : ""));
        if (sel == null) return;
        satName.setText(sel.name); satPos.setText(sel.posText());
        if (Double.isNaN(lat)) return;
        if (selLook == null) selLook = Geo.look(lat, lon, alt, sel.pos);
        Geo.Look g = selLook;
        if (!g.visible()) {
            azTv.setText(String.format(Locale.US, "%.1f°", g.az)); azSub.setText(Geo.compass16(g.az));
            elTv.setText(String.format(Locale.US, "%.1f°", g.el)); elTv.setTextColor(BAD); elSub.setText("Below your horizon");
            visTv.setText("Not visible from here — pick another satellite."); visTv.setTextColor(BAD);
            magTv.setText("—"); skewTv.setText("—"); skewSub.setText(""); distTv.setText("—"); sunTv.setText("—"); obsTv.setText("—");
            return;
        }
        elTv.setTextColor(g.el < 10 ? WARN : TXT);
        visTv.setText(g.el < 10 ? "Low in the sky: trees and buildings easily block it." : "Visible from your location.");
        visTv.setTextColor(g.el < 10 ? WARN : OK);
        azTv.setText(String.format(Locale.US, "%.1f°", g.az)); azSub.setText(Geo.compass16(g.az) + " · from true north");
        elTv.setText(String.format(Locale.US, "%.1f°", g.el));
        float off = prefs.getFloat("offset", 24f);
        elSub.setText(String.format(Locale.US, "Offset dish (%.0f°): %.1f°  ·  tap to change", off, g.el - off));
        double mag = Geo.norm(g.az - decl);
        magTv.setText(String.format(Locale.US, "%.1f°", mag));
        skewTv.setText(String.format(Locale.US, "%.1f°", Math.abs(g.skew)));
        skewSub.setText(Math.abs(g.skew) < 0.5 ? "No rotation needed" : (g.skew > 0 ? "Clockwise" : "Counter-clockwise") + ", seen from behind the dish");
        distTv.setText(String.format(Locale.US, "%,.0f km  ·  %.0f ms one way  ·  declination %.1f°%s", g.dist, g.delayMs(), Math.abs(decl), decl >= 0 ? "E" : "W"));
        List<long[]> st = Geo.sunAligned(lat, lon, g.az);
        if (st.isEmpty()) sunTv.setText("Today the sun doesn't pass the satellite's direction while it's up. Use the compass.");
        else {
            SimpleDateFormat f = new SimpleDateFormat("HH:mm", Locale.US);
            StringBuilder sb = new StringBuilder();
            for (long[] t : st) { if (sb.length() > 0) sb.append(" and "); sb.append(f.format(new Date(t[0]))); }
            sunTv.setText("Today at " + sb + " the sun stands exactly in the satellite's compass direction. At that moment a vertical pole's shadow points straight away from the satellite: line the dish up along it. No compass needed.");
        }
        double t = Math.tan(Math.toRadians(g.el));
        obsTv.setText(String.format(Locale.US, "Anything in that direction must be lower than the dish by: %.1f m at 5 m away, %.1f m at 10 m, %.0f m at 30 m. Check it in the Camera tab.", 5 * t, 10 * t, 30 * t));
    }

    void manualDialog() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(px(20), px(8), px(20), 0);
        final EditText la = new EditText(this), lo = new EditText(this);
        la.setHint("Latitude, e.g. 35.6892"); lo.setHint("Longitude, e.g. 51.3890");
        int it = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED;
        la.setInputType(it); lo.setInputType(it);
        if (!Double.isNaN(lat)) { la.setText(String.format(Locale.US, "%.5f", lat)); lo.setText(String.format(Locale.US, "%.5f", lon)); }
        l.addView(la); l.addView(lo);
        TextView hint = text("Tip: copy coordinates from Google Maps (long-press a spot). South and West are negative.", 13, 0xFF666666, false);
        l.addView(hint);
        new AlertDialog.Builder(this).setTitle("Location").setView(l)
            .setPositiveButton("Use", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
                try {
                    String a = la.getText().toString().trim().replace(',', '.'), o = lo.getText().toString().trim().replace(',', '.');
                    if (a.contains(" ") && o.isEmpty()) { String[] p = a.split("\\s+"); a = p[0]; o = p[1]; }
                    double A = Double.parseDouble(a), O = Double.parseDouble(o);
                    if (Math.abs(A) > 90 || Math.abs(O) > 180) throw new Exception();
                    lat = A; lon = O; accM = -1; locSrc = "manual"; manualLoc = true;
                    prefs.edit().putBoolean("manual", true).putFloat("lat", (float) A).putFloat("lon", (float) O).apply();
                    locChanged(); refreshFinder();
                } catch (Exception e) { toast("Check the numbers"); }
            }}).setNegativeButton("Cancel", null).show();
    }

    void offsetDialog() {
        final EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setText(String.format(Locale.US, "%.0f", prefs.getFloat("offset", 24f)));
        new AlertDialog.Builder(this).setTitle("Dish offset angle")
            .setMessage("Most oval offset dishes are 22–28° (often printed on the dish or its manual). The elevation scale on an offset dish = elevation − offset. Use 0 for a round prime-focus dish.")
            .setView(e).setPositiveButton("Save", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
                try { prefs.edit().putFloat("offset", Float.parseFloat(e.getText().toString().replace(',', '.'))).apply(); refreshFinder(); } catch (Exception ex) { toast("Not a number"); }
            }}).setNegativeButton("Cancel", null).show();
    }

    void select(Sat s) {
        sel = s; prefs.edit().putString("sel", s.key()).apply();
        selLook = Double.isNaN(lat) ? null : Geo.look(lat, lon, alt, s.pos);
        refreshFinder(); refreshAr();
    }

    void pickSat() {
        final Set<String> favs = new HashSet<>(prefs.getStringSet("favs", new HashSet<String>()));
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setBackgroundColor(BG); l.setPadding(px(12), px(12), px(12), 0);
        final EditText q = new EditText(this); q.setHint("Search name or position (13E, Yahsat…)"); q.setTextColor(TXT); q.setHintTextColor(SUB); q.setSingleLine(true);
        q.setBackground(round(CARD2, 12)); q.setPadding(px(12), px(10), px(12), px(10));
        l.addView(q);
        final CheckBox vis = new CheckBox(this); vis.setText("Only satellites I can see"); vis.setTextColor(TXT); vis.setChecked(prefs.getBoolean("onlyVis", true));
        l.addView(vis);
        ScrollView sv = new ScrollView(this);
        final LinearLayout list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        l.addView(sv, new LinearLayout.LayoutParams(MP, px(420)));
        final AlertDialog[] dlg = new AlertDialog[1];
        final Runnable fill = new Runnable() { public void run() {
            list.removeAllViews();
            String f = q.getText().toString().trim().toLowerCase(Locale.US);
            double fp = Sat.parsePos(f);
            List<Sat> order = new ArrayList<>();
            for (Sat s : sats) if (favs.contains(s.key())) order.add(s);
            for (Sat s : sats) if (!favs.contains(s.key())) order.add(s);
            int shown = 0;
            for (final Sat s : order) {
                Geo.Look g = Double.isNaN(lat) ? null : Geo.look(lat, lon, alt, s.pos);
                if (vis.isChecked() && g != null && !g.visible()) continue;
                if (!f.isEmpty() && !s.name.toLowerCase(Locale.US).contains(f) && !s.posText().toLowerCase(Locale.US).contains(f)
                        && !(!Double.isNaN(fp) && Math.abs(fp - s.pos) < 0.6)) continue;
                LinearLayout r = row(); r.setPadding(px(10), px(10), px(6), px(10));
                r.setBackground(round(s == sel ? CARD2 : CARD, 12));
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(MP, WC); rp.topMargin = px(6);
                TextView pos = text(s.posText(), 15, ACC, true); pos.setMinWidth(px(64));
                r.addView(pos);
                LinearLayout mid = new LinearLayout(MainActivity.this); mid.setOrientation(LinearLayout.VERTICAL);
                mid.addView(text(s.name + (s.custom ? "  (yours)" : ""), 14, TXT, false));
                if (g != null) mid.addView(text(g.visible() ? String.format(Locale.US, "az %.0f° %s · el %.0f°", g.az, Geo.compass16(g.az), g.el) : "below horizon", 12, g.visible() ? (g.el < 10 ? WARN : SUB) : BAD, false));
                r.addView(mid, new LinearLayout.LayoutParams(0, WC, 1));
                final boolean fav = favs.contains(s.key());
                TextView star = text(fav ? "★" : "☆", 22, fav ? WARN : SUB, false); star.setPadding(px(10), 0, px(6), 0);
                star.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                    if (favs.contains(s.key())) favs.remove(s.key()); else favs.add(s.key());
                    prefs.edit().putStringSet("favs", new HashSet<>(favs)).apply();
                    q.setText(q.getText());
                }});
                r.addView(star);
                r.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { select(s); if (dlg[0] != null) dlg[0].dismiss(); } });
                if (s.custom) r.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) {
                    Sat.removeCustom(prefs, s); sats = Sat.all(prefs); locChanged(); q.setText(q.getText()); toast("Removed"); return true; } });
                list.addView(r, rp);
                shown++;
            }
            if (shown == 0) list.addView(text("Nothing matches. You can add it with “Add custom”.", 14, SUB, false));
        }};
        q.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable e) { fill.run(); }
        });
        vis.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(android.widget.CompoundButton b, boolean c) { prefs.edit().putBoolean("onlyVis", c).apply(); fill.run(); } });
        fill.run();
        dlg[0] = new AlertDialog.Builder(this).setView(l)
            .setPositiveButton("Add custom", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) { addCustom(); } })
            .setNegativeButton("Close", null).show();
    }

    void addCustom() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(px(20), px(8), px(20), 0);
        final EditText n = new EditText(this), p = new EditText(this);
        n.setHint("Name"); p.setHint("Position, e.g. 62E or 30W");
        l.addView(n); l.addView(p);
        new AlertDialog.Builder(this).setTitle("Add satellite").setView(l)
            .setPositiveButton("Add", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
                double v = Sat.parsePos(p.getText().toString());
                String nm = n.getText().toString().trim();
                if (Double.isNaN(v)) { toast("Position like 62E or 30W"); return; }
                if (nm.isEmpty()) nm = "Satellite " + Sat.posText(v);
                Sat.addCustom(prefs, nm, v); sats = Sat.all(prefs);
                for (Sat s : sats) if (s.custom && s.pos == Math.round(v * 100) / 100.0 && s.name.equals(nm)) select(s);
                locChanged();
            }}).setNegativeButton("Cancel", null).show();
    }

    void showAbout() {
        new AlertDialog.Builder(this).setTitle("Sat Finder " + Updater.currentVersion(this))
            .setMessage(fa ? "دیش ماهواره رو بدون حدس تنظیم کن.\n\n• آزیموت، زاویه ارتفاع، زاویه دیش آفست و چرخش LNB از GPS\n• قطب‌نما با راهنمای زنده و بوق\n• نمای دوربین از قوس ماهواره‌ها برای دیدن موانع\n• روش خورشید: تنظیم با سایه، بدون قطب‌نما\n• رسیور: متر سیگنال، لیست کانال و پخش روی گوشی برای رسیورهای G-MScreen\n• صفحه تلویزیون با کپچر HDMI\n\nسازنده: vahid - 076one\nنسخه " + Updater.currentVersion(this) : "Aim a satellite dish without guesswork.\n\n"
                + "• Azimuth, elevation, offset-dish angle and LNB skew from GPS\n"
                + "• Compass with live guidance and beeps\n"
                + "• Camera view of the satellite arc to check obstacles\n"
                + "• Sun method: aim by a shadow, no compass\n"
                + "• Receiver: signal meter, channels, remote and stream to phone for G-MScreen receivers (Mediastar, Starsat …)\n\n"
                + "Satellite positions change over time; add any missing one with “Add custom”.\n\n"
                + "Developed by vahid - 076one\nVersion " + Updater.currentVersion(this))
            .setPositiveButton(tr("OK"), null)
            .setNeutralButton(tr("Check for updates"), new android.content.DialogInterface.OnClickListener() { public void onClick(android.content.DialogInterface d, int w) { new Updater(MainActivity.this).check(false); } })
            .setNegativeButton(tr("GitHub"), new android.content.DialogInterface.OnClickListener() { public void onClick(android.content.DialogInterface d, int w) {
                try { startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/076one/SatFinder"))); } catch (Exception ignored) { } } })
            .show();
    }

    // ------------------------------------------------------------------ compass tab

    CompassView compass; TextView compassHint; Button beepBtn;
    final float[] Rm = new float[9], tmpR = new float[9], grav = new float[3], geo = new float[3];
    boolean haveR, haveG, haveM; int magAcc = 3; boolean alignedOnce;

    View buildCompass() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(px(14), px(10), px(14), px(14));
        compass = new CompassView(this);
        compass.colors(TXT, SUB, CARD, ACC, OK);
        l.addView(compass, new LinearLayout.LayoutParams(MP, 0, 1));
        LinearLayout r = row();
        beepBtn = button("", false);
        beepBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            prefs.edit().putBoolean("beepCompass", !prefs.getBoolean("beepCompass", true)).apply(); updateTone(); } });
        r.addView(beepBtn, new LinearLayout.LayoutParams(0, WC, 1));
        Button pick = button("Satellite", false);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(0, WC, 1); pp.leftMargin = px(8);
        r.addView(pick, pp);
        pick.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { pickSat(); } });
        l.addView(r, lp(MP, WC, 0, 8));
        compassHint = text("Hold the phone flat and away from the dish's metal, or upright to aim with the camera. Tilt shows the angle of the phone's top edge (flat) or camera (upright).", 13, SUB, false);
        l.addView(compassHint, lp(MP, WC, 0, 8));
        return l;
    }

    final SensorEventListener accListener = new SensorEventListener() {
        public void onSensorChanged(SensorEvent e) { }
        public void onAccuracyChanged(Sensor s, int a) { magAcc = a; }
    };

    @Override public void onAccuracyChanged(Sensor s, int a) { if (s.getType() == Sensor.TYPE_MAGNETIC_FIELD) magAcc = a; }

    long lastDraw;

    @Override public void onSensorChanged(SensorEvent e) {
        int t = e.sensor.getType();
        if (t == Sensor.TYPE_ROTATION_VECTOR) {
            SensorManager.getRotationMatrixFromVector(tmpR, e.values); lastRv = System.currentTimeMillis();
        } else {
            if (System.currentTimeMillis() - lastRv < 500) {
                if (t == Sensor.TYPE_MAGNETIC_FIELD) magAcc = e.accuracy;
                return;
            }
            if (t == Sensor.TYPE_ACCELEROMETER) { System.arraycopy(e.values, 0, grav, 0, 3); haveG = true; }
            if (t == Sensor.TYPE_MAGNETIC_FIELD) { System.arraycopy(e.values, 0, geo, 0, 3); haveM = true; magAcc = e.accuracy; }
            if (!haveG || !haveM || !SensorManager.getRotationMatrix(tmpR, null, grav, geo)) return;
        }
        if (!haveR) { System.arraycopy(tmpR, 0, Rm, 0, 9); haveR = true; }
        else for (int i = 0; i < 9; i++) Rm[i] += 0.18f * (tmpR[i] - Rm[i]);
        long now = System.currentTimeMillis();
        if (now - lastDraw < 33) return;
        lastDraw = now;
        if (tab == 1 && compass != null) {
            boolean upright = Math.abs(Rm[8]) < 0.7f;
            double head = upright ? Math.toDegrees(Math.atan2(-Rm[2], -Rm[5])) : Math.toDegrees(Math.atan2(Rm[1], Rm[4]));
            head = Geo.norm(head + decl);
            double tilt = upright ? Math.toDegrees(Math.asin(clamp(-Rm[8]))) : Math.toDegrees(Math.asin(clamp(Rm[7])));
            Geo.Look g = selLook;
            compass.set((float) head, (float) Math.abs(tilt), upright, g == null ? Double.NaN : g.az, g == null ? 0 : g.el, sel == null ? "" : sel.posText(), magAcc);
            double err = compass.azError();
            if (!Double.isNaN(err) && prefs.getBoolean("beepCompass", true)) tone.set((float) (1 - Math.min(30, Math.abs(err)) / 30.0));
            boolean al = !Double.isNaN(err) && Math.abs(err) <= 1.5;
            if (al && !alignedOnce) { Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE); if (v != null) v.vibrate(60); }
            alignedOnce = al;
        }
        if (tab == 2 && arView != null) arView.setRotation(Rm, decl);
    }

    static float clamp(float v) { return Math.max(-1f, Math.min(1f, v)); }

    void updateTone() {
        if (beepBtn != null) beepBtn.setText(prefs.getBoolean("beepCompass", true) ? "🔊 Beep on" : "🔇 Beep off");
        if (sigBeepBtn != null) sigBeepBtn.setText(prefs.getBoolean("beepSignal", true) ? "🔊 Beep on" : "🔇 Beep off");
        boolean on = resumed && ((tab == 1 && prefs.getBoolean("beepCompass", true)) || (tab == 3 && gms.isOpen() && prefs.getBoolean("beepSignal", true)));
        if (on) { tone.set(-1); tone.start(); } else tone.stop();
    }

    // ------------------------------------------------------------------ camera tab

    TextureView tv; ArView arView; Camera cam; TextView arMsg;

    View buildAr() {
        FrameLayout f = new FrameLayout(this);
        tv = new TextureView(this);
        f.addView(tv, new FrameLayout.LayoutParams(MP, MP));
        arView = new ArView(this);
        f.addView(arView, new FrameLayout.LayoutParams(MP, MP));
        arMsg = text("", 14, TXT, false); arMsg.setGravity(Gravity.CENTER); arMsg.setPadding(px(30), 0, px(30), 0);
        f.addView(arMsg, new FrameLayout.LayoutParams(MP, MP));
        LinearLayout bar = row(); bar.setPadding(px(10), px(8), px(10), px(8));
        Button all = button("All satellites", false), pick = button("Satellite", true);
        all.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { arView.showAll = !arView.showAll; ((Button) v).setText(arView.showAll ? "All satellites" : "Only target"); arView.invalidate(); } });
        pick.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { pickSat(); } });
        bar.addView(all, new LinearLayout.LayoutParams(0, WC, 1));
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(0, WC, 1); pp.leftMargin = px(8); bar.addView(pick, pp);
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(MP, WC, Gravity.BOTTOM);
        f.addView(bar, blp);
        tv.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            public void onSurfaceTextureAvailable(SurfaceTexture s, int w, int h) { if (tab == 2) openCamera(); }
            public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int h) { fitPreview(); }
            public boolean onSurfaceTextureDestroyed(SurfaceTexture s) { closeCamera(); return true; }
            public void onSurfaceTextureUpdated(SurfaceTexture s) { }
        });
        return f;
    }

    void refreshAr() {
        if (arView == null) return;
        // a saved or manual location never ran locChanged(), so the camera had no satellite positions to draw
        if (lookAll == null && !Double.isNaN(lat)) { locChanged(); if (tab == 2) return; }
        int ti = sats.indexOf(sel);
        arView.setData(sats, lookAll, belt, ti);
        if (arMsg != null) arMsg.setText(Double.isNaN(lat) ? "Waiting for your location…" : "");
    }

    Camera.Size psize;

    void openCamera() {
        if (cam != null || tv == null || !tv.isAvailable() || !resumed) return;
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) { if (arMsg != null) arMsg.setText("Camera permission is needed for this view."); return; }
        try {
            int id = 0;
            Camera.CameraInfo ci = new Camera.CameraInfo();
            for (int i = 0; i < Camera.getNumberOfCameras(); i++) { Camera.getCameraInfo(i, ci); if (ci.facing == Camera.CameraInfo.CAMERA_FACING_BACK) { id = i; break; } }
            Camera.getCameraInfo(id, ci);
            cam = Camera.open(id);
            Camera.Parameters p = cam.getParameters();
            // largest preview not above 1920 wide, with the sensor's aspect
            Camera.Size best = null;
            for (Camera.Size s : p.getSupportedPreviewSizes()) {
                if (s.width > 1920) continue;
                if (best == null || s.width * s.height > best.width * best.height) best = s;
            }
            if (best != null) { p.setPreviewSize(best.width, best.height); psize = best; }
            if (p.getSupportedFocusModes().contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO)) p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO);
            cam.setParameters(p);
            int rot = getWindowManager().getDefaultDisplay().getRotation() * 90;
            cam.setDisplayOrientation((ci.orientation - rot + 360) % 360);
            cam.setPreviewTexture(tv.getSurfaceTexture());
            cam.startPreview();
            camH = p.getHorizontalViewAngle(); camV = p.getVerticalViewAngle();
            fitPreview();
            if (arMsg != null && !Double.isNaN(lat)) arMsg.setText("");
        } catch (Exception e) {
            closeCamera();
            if (arMsg != null) arMsg.setText("Camera unavailable: " + e.getMessage());
        }
    }

    float camH = 60, camV = 47;

    void fitPreview() {
        if (psize == null || tv == null || tv.getWidth() == 0) return;
        float W = tv.getWidth(), H = tv.getHeight();
        float bw = psize.height, bh = psize.width; // portrait: buffer is rotated
        float s = Math.max(W / bw, H / bh);
        Matrix m = new Matrix();
        m.setScale(bw * s / W, bh * s / H, W / 2, H / 2);
        tv.setTransform(m);
        // field of view of what is actually on screen (portrait: camera's vertical angle spans the screen width)
        double hf = camV > 1 && camV < 170 ? camV : 47, vf = camH > 1 && camH < 170 ? camH : 60;
        double sw = 2 * Math.toDegrees(Math.atan(Math.tan(Math.toRadians(hf / 2)) * (W / (bw * s))));
        double sh = 2 * Math.toDegrees(Math.atan(Math.tan(Math.toRadians(vf / 2)) * (H / (bh * s))));
        if (arView != null) arView.setFov(sw, sh);
    }

    void closeCamera() {
        if (cam != null) { try { cam.stopPreview(); } catch (Exception ignored) { } cam.release(); cam = null; }
    }

    // ------------------------------------------------------------------ receiver tab

    final Gms gms = new Gms(this);
    EditText ipEd; TextView rxStatus, strTv, qualTv, sigRaw, chCount; ProgressBar strBar, qualBar; LinearLayout boxes, sigCard, remoteCard, chCard, chList, logCard;
    Button sigBeepBtn, connectBtn; EditText chSearch; TextView logTv;
    LinearLayout vidCard; FrameLayout vidBox; VideoView video; TextView vidMsg, toolStatus; Button vidVlc; String vidUrl; Map<String, String> vidCh; boolean vidOn;
    volatile boolean sigDead; volatile int watchGen; SatIp sipStarting; SatIp sip; List<Map<String, String>> tps; boolean userDisc; int reconnects; long lastRv;
    Dialog tools; ScrollView toolsScroll;
    LinearLayout scrCard; android.widget.ImageView scrImg; TextView scrMsg; Button scrLiveBtn; volatile boolean scrLive, scrBusy, scrLogged; volatile int scrChunk = 60; Button scrQBtn, scrGrabBtn; volatile String scrNote = ""; volatile int scrDebugFor = -1; volatile long scrKick;
    Dialog chDlg; ListView chLv; BaseAdapter chAd; TextView chSel, chSelDlg; Map<String, String> selCh; final List<Map<String, String>> chShown = new ArrayList<>(); long lastTap; int lastPos = -1; WifiManager.WifiLock wifiLock;
    final List<Map<String, String>> channels = new ArrayList<>();
    volatile boolean polling; double peakQ = -1;
    final ArrayList<String> logLines = new ArrayList<>();

    View buildReceiver() {
        ScrollView sv = new ScrollView(this);
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(px(14), px(14), px(14), px(20));
        sv.addView(l);
        l.addView(text("Receiver", 24, TXT, true));
        l.addView(text("For receivers that work with the G-MScreen app (Mediastar, Starsat, GTMedia …). Receiver and phone on the same Wi-Fi.", 13, SUB, false), lp(MP, WC, 0, 4));

        LinearLayout cc = card(); l.addView(cc, lp(MP, WC, 0, 12));
        cc.addView(text("CONNECT", 11, SUB, true));
        LinearLayout r = row(); cc.addView(r, lp(MP, WC, 0, 8));
        ipEd = new EditText(this); ipEd.setHint("Receiver IP, e.g. 192.168.1.50"); ipEd.setSingleLine(true);
        ipEd.setTextColor(TXT); ipEd.setHintTextColor(SUB); ipEd.setBackground(round(CARD2, 12)); ipEd.setPadding(px(12), px(10), px(12), px(10));
        ipEd.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        ipEd.setText(prefs.getString("ip", ""));
        r.addView(ipEd, new LinearLayout.LayoutParams(0, WC, 1));
        connectBtn = button("Connect", true);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(WC, WC); cp.leftMargin = px(8); r.addView(connectBtn, cp);
        connectBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            if (gms.isOpen()) { disconnect(); return; }
            connect(ipEd.getText().toString().trim());
        }});
        Button scan = button("Find receiver  ·  Log ›", false);
        cc.addView(scan, lp(MP, WC, 0, 8));
        scan.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { openTools(true); } });
        rxStatus = text("Not connected. On the receiver: Menu → Network → enable it, and see its IP there.", 13, SUB, false);
        cc.addView(rxStatus, lp(MP, WC, 0, 8));

        // picture
        vidCard = card(); l.addView(vidCard, lp(MP, WC, 0, 12)); vidCard.setVisibility(View.GONE);
        vidCard.addView(text("PICTURE", 11, SUB, true));
        vidBox = new FrameLayout(this); vidBox.setBackgroundColor(Color.BLACK);
        int vw = getResources().getDisplayMetrics().widthPixels - px(56);
        vidCard.addView(vidBox, new LinearLayout.LayoutParams(MP, vw * 9 / 16));
        vidMsg = text("Pick a channel in the list, then Watch.", 13, SUB, false); vidMsg.setGravity(Gravity.CENTER); vidMsg.setPadding(px(16), 0, px(16), 0);
        vidBox.addView(vidMsg, new FrameLayout.LayoutParams(MP, MP, Gravity.CENTER));
        LinearLayout vr = row(); vidCard.addView(vr, lp(MP, WC, 0, 8));
        Button vstop = button("Stop", false); vr.addView(vstop, new LinearLayout.LayoutParams(0, WC, 1));
        vstop.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { stopVideo("Stopped. Pick a channel and tap Watch."); } });
        vidVlc = button("Open in VLC", false); LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(0, WC, 1); vlp.leftMargin = px(8); vr.addView(vidVlc, vlp);
        vidVlc.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { if (vidUrl != null) { String u = vidUrl; stopVideo("Playing in VLC."); external(u); } else toast("Pick a channel in the list first"); } });
        vidCard.addView(text("The picture comes only when the dish is locked on that channel's satellite and the channel is free-to-air. Choosing another channel in the list switches the picture too.", 12, SUB, false), lp(MP, WC, 0, 6));

        // signal
        sigCard = card(); l.addView(sigCard, lp(MP, WC, 0, 12)); sigCard.setVisibility(View.GONE);
        sigCard.addView(text("SIGNAL (current channel)", 11, SUB, true));
        strTv = text("—", 40, TXT, true); qualTv = text("—", 40, TXT, true);
        sigCard.addView(text("Strength", 13, SUB, false), lp(MP, WC, 0, 6));
        LinearLayout s1 = row(); s1.addView(strTv, new LinearLayout.LayoutParams(px(120), WC)); strBar = bar(); s1.addView(strBar, new LinearLayout.LayoutParams(0, px(14), 1)); sigCard.addView(s1);
        sigCard.addView(text("Quality — aim for the highest", 13, SUB, false), lp(MP, WC, 0, 6));
        LinearLayout s2 = row(); s2.addView(qualTv, new LinearLayout.LayoutParams(px(120), WC)); qualBar = bar(); s2.addView(qualBar, new LinearLayout.LayoutParams(0, px(14), 1)); sigCard.addView(s2);
        sigRaw = text("", 12, SUB, false); sigCard.addView(sigRaw, lp(MP, WC, 0, 6));
        LinearLayout s3 = row(); sigCard.addView(s3, lp(MP, WC, 0, 8));
        sigBeepBtn = button("", false);
        sigBeepBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            prefs.edit().putBoolean("beepSignal", !prefs.getBoolean("beepSignal", true)).apply(); updateTone(); } });
        s3.addView(sigBeepBtn, new LinearLayout.LayoutParams(0, WC, 1));
        Button pk = button("Reset peak", false);
        LinearLayout.LayoutParams pkp = new LinearLayout.LayoutParams(0, WC, 1); pkp.leftMargin = px(8); s3.addView(pk, pkp);
        pk.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { peakQ = -1; } });

        // HDMI capture: the receiver's HDMI goes into a USB capture dongle on the phone (OTG)
        LinearLayout capC = card(); l.addView(capC, 2, lp(MP, WC, 0, 12));
        capC.addView(text("TV SCREEN (HDMI capture)", 11, SUB, true));
        android.widget.FrameLayout cf = new android.widget.FrameLayout(this); cf.setBackgroundColor(0xFF000000);
        capTv = new TextureView(this); cf.addView(capTv, new android.widget.FrameLayout.LayoutParams(MP, MP));
        capC.addView(cf, lp(MP, px(200), 0, 8));
        capFrame = cf; capCard = capC; capList = l; capScroll = sv;
        cf.addOnLayoutChangeListener(new View.OnLayoutChangeListener() { public void onLayoutChange(final View v, int l0, int t0, int r0, int b0, int ol, int ot, int or, int ob) {
            int w = r0 - l0; if (w <= 0) return;
            int want = capFull ? getResources().getDisplayMetrics().heightPixels : w * 9 / 16;
            int tw = Math.min(w, want * 16 / 9), th = tw * 9 / 16;
            android.widget.FrameLayout.LayoutParams tp = (android.widget.FrameLayout.LayoutParams) capTv.getLayoutParams();
            boolean ch = v.getLayoutParams().height != want || tp.width != tw || tp.height != th;
            if (ch) { v.getLayoutParams().height = want; tp.width = tw; tp.height = th; tp.gravity = Gravity.CENTER;
                v.post(new Runnable() { public void run() { v.requestLayout(); capTv.requestLayout(); } }); }
        }});
        cf.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            if (!capFull) setCapFull(true); else if (capKeys != null) capKeys.setVisibility(capKeys.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE); } });
        // full screen: see-through remote keys on top of the picture (sent over IP)
        capOv = new android.widget.FrameLayout(this); capOv.setVisibility(View.GONE);
        cf.addView(capOv, new android.widget.FrameLayout.LayoutParams(MP, MP));
        capKeys = new android.widget.FrameLayout(this); capOv.addView(capKeys, new android.widget.FrameLayout.LayoutParams(MP, MP));
        int kb = px(52), kg = px(6);
        Object[][] pad = {{"▲", 1, 1, 0}, {"◀", 3, 0, 1}, {"OK", 5, 1, 1}, {"▶", 4, 2, 1}, {"▼", 2, 1, 2}};
        for (Object[] k : pad) { android.widget.FrameLayout.LayoutParams fp = new android.widget.FrameLayout.LayoutParams(kb, kb, Gravity.RIGHT | Gravity.BOTTOM);
            fp.rightMargin = px(16) + (2 - (Integer) k[2]) * (kb + kg); fp.bottomMargin = px(16) + (2 - (Integer) k[3]) * (kb + kg);
            capKeys.addView(ovBtn((String) k[0], (Integer) k[1]), fp); }
        Object[][] bot = {{"Menu", 6}, {"Back", 29}, {"Exit", 7}, {"CH+", 69}, {"CH−", 70}};
        for (int i = 0; i < bot.length; i++) { android.widget.FrameLayout.LayoutParams fp = new android.widget.FrameLayout.LayoutParams(px(64), px(44), Gravity.LEFT | Gravity.BOTTOM);
            fp.leftMargin = px(16) + i * px(70); fp.bottomMargin = px(16); capKeys.addView(ovBtn((String) bot[i][0], (Integer) bot[i][1]), fp); }
        Button hide = ovBtn("Hide keys", -1); hide.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { capKeys.setVisibility(View.GONE); } });
        android.widget.FrameLayout.LayoutParams hp = new android.widget.FrameLayout.LayoutParams(WC, px(40), Gravity.LEFT | Gravity.TOP); hp.leftMargin = px(16); hp.topMargin = px(12);
        capKeys.addView(hide, hp);
        Button cls = ovBtn("✕", -1); cls.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { setCapFull(false); } });
        android.widget.FrameLayout.LayoutParams xp = new android.widget.FrameLayout.LayoutParams(px(44), px(40), Gravity.RIGHT | Gravity.TOP); xp.rightMargin = px(16); xp.topMargin = px(12);
        capOv.addView(cls, xp);
        capMsg = text("Receiver HDMI → capture dongle → OTG → phone. Then tap Start. Tap the picture for full screen with remote keys.", 12, SUB, false); capMsg.setLines(2); capMsg.setEllipsize(android.text.TextUtils.TruncateAt.END);
        capC.addView(capMsg, lp(MP, WC, 0, 6));
        LinearLayout cr = row(); capC.addView(cr, lp(MP, WC, 0, 8));
        capBtn = button("Start", true); cr.addView(capBtn, new LinearLayout.LayoutParams(0, WC, 1));
        capBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { if (capDev != null) stopCapture("Stopped."); else startCapture(); } });
        capApp = button("Open in USB app", false); LinearLayout.LayoutParams cap2 = new LinearLayout.LayoutParams(0, WC, 1); cap2.leftMargin = px(8); cr.addView(capApp, cap2);
        capApp.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            try { startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("market://search?q=USB%20camera%20UVC"))); }
            catch (Exception e) { try { startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://play.google.com/store/search?q=USB%20camera%20UVC&c=apps"))); } catch (Exception ignored) { toast("No store app"); } }
        }});

        // TV screen (the receiver's own menu/OSD), fetched like G-MScreen's debug screenshot: request 10 then 29
        scrCard = card(); l.addView(scrCard, lp(MP, WC, 0, 12)); scrCard.setVisibility(View.GONE);
        scrCard.addView(text("TV SCREEN (receiver menu)", 11, SUB, true));
        scrImg = new android.widget.ImageView(this); scrImg.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER); scrImg.setBackgroundColor(0xFF000000);
        scrCard.addView(scrImg, lp(MP, px(200), 0, 8));
        scrImg.addOnLayoutChangeListener(new View.OnLayoutChangeListener() { public void onLayoutChange(View v, int l0, int t0, int r0, int b0, int ol, int ot, int or, int ob) {
            final int want = (r0 - l0) * 9 / 16; // fixed 16:9 box, never changes size
            if (want > 0 && v.getLayoutParams().height != want) { v.getLayoutParams().height = want; v.post(new Runnable() { public void run() { scrImg.requestLayout(); } }); }
        }});
        scrMsg = text("Shows what the receiver draws on the TV: menus, channel bar, signal screen. Tap Live and use the remote below.", 12, SUB, false);
        scrMsg.setLines(2); scrMsg.setEllipsize(android.text.TextUtils.TruncateAt.END);
        scrCard.addView(scrMsg, lp(MP, WC, 0, 6));
        LinearLayout sr = row(); scrCard.addView(sr, lp(MP, WC, 0, 8));
        Button once = scrGrabBtn = button("Grab", false); sr.addView(once, new LinearLayout.LayoutParams(0, WC, 1));
        once.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { grabScreen(false); } });
        scrLiveBtn = button("Live", true); LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, WC, 1); slp.leftMargin = px(8); sr.addView(scrLiveBtn, slp);
        scrLiveBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            if (scrLive) { scrLive = false; scrLiveBtn.setText("Live"); } else { scrLive = true; scrLiveBtn.setText("Stop live"); grabScreen(true); }
        }});

        Button p2 = button("Try screen on port 20001", false);
        scrCard.addView(p2, lp(MP, WC, 0, 8));
        p2.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { probe20001((Button) v); } });
        Button ports = button("Look for other ways in (port scan)", false);
        scrCard.addView(ports, lp(MP, WC, 0, 8));
        ports.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { portScan((Button) v); } });

        // remote
        remoteCard = card(); l.addView(remoteCard, lp(MP, WC, 0, 12)); remoteCard.setVisibility(View.GONE);
        remoteCard.addView(text("REMOTE", 11, SUB, true));
        GridLayout g = new GridLayout(this); g.setColumnCount(4);
        Object[][] keys = {{"⏻", 42}, {"Mute", 23}, {"Menu", 6}, {"Exit", 7},
            {"CH+", 69}, {"▲", 1}, {"Vol+", 35}, {"Info", 57},
            {"◀", 3}, {"OK", 5}, {"▶", 4}, {"EPG", 32},
            {"CH−", 70}, {"▼", 2}, {"Vol−", 36}, {"Sat", 30},
            {"1", 13}, {"2", 14}, {"3", 15}, {"Back", 29},
            {"4", 16}, {"5", 17}, {"6", 18}, {"TV/R", 22},
            {"7", 19}, {"8", 20}, {"9", 21}, {"0", 12}};
        for (final Object[] k : keys) {
            View b;
            if ((Integer) k[1] == 42) {
                // the ⏻ glyph is missing from many phone fonts, so the power icon is drawn: red arc and bar
                android.widget.ImageButton ib = new android.widget.ImageButton(this);
                ib.setBackground(round(CARD2, 12)); ib.setImageDrawable(powerIcon(px(22), BAD)); ib.setContentDescription("Power");
                b = ib;
            } else { Button bt = button((String) k[0], false); bt.setTextSize(13); b = bt; }
            b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { key((Integer) k[1]); } });
            GridLayout.LayoutParams gp = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED, 1f), GridLayout.spec(GridLayout.UNDEFINED, 1f));
            gp.width = 0; gp.height = px(46); gp.setMargins(px(3), px(3), px(3), px(3));
            g.addView(b, gp);
        }
        remoteCard.addView(g, lp(MP, WC, 0, 6));

        // channels
        chCard = card(); l.addView(chCard, lp(MP, WC, 0, 12)); chCard.setVisibility(View.GONE);
        LinearLayout ch = row(); chCard.addView(ch);
        chCount = text("CHANNELS", 11, SUB, true); ch.addView(chCount, new LinearLayout.LayoutParams(0, WC, 1));
        Button load = button("Load", false); ch.addView(load);
        load.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { loadChannels(); } });
        Button open = button("Open list", true); LinearLayout.LayoutParams opl = new LinearLayout.LayoutParams(WC, WC); opl.leftMargin = px(8); ch.addView(open, opl);
        open.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { openChannels(); } });
        chSel = text("No channel selected. Open the list and double-tap a channel.", 14, SUB, false); chCard.addView(chSel, lp(MP, WC, 0, 8));
        updateTone();
        return sv;
    }

    /** Separate full-screen page: receiver search results, raw request and log, scrolling on its own. */
    void openTools(boolean search) {
        if (tools == null) {
            tools = new Dialog(this, android.R.style.Theme_Material_NoActionBar);
            LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(BG);
            LinearLayout hd = row(); hd.setPadding(px(14), px(12), px(14), px(6)); root.addView(hd);
            hd.addView(text("Find receiver & log", 20, TXT, true), new LinearLayout.LayoutParams(0, WC, 1));
            Button close = button("Close", false); hd.addView(close);
            close.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { tools.dismiss(); } });
            toolsScroll = new ScrollView(this); root.addView(toolsScroll, new LinearLayout.LayoutParams(MP, 0, 1));
            LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(px(14), px(4), px(14), px(20));
            toolsScroll.addView(l);

            LinearLayout fc = card(); l.addView(fc, lp(MP, WC, 0, 8));
            LinearLayout fh = row(); fc.addView(fh);
            fh.addView(text("RECEIVERS ON THIS WI-FI", 11, SUB, true), new LinearLayout.LayoutParams(0, WC, 1));
            Button sb = button("Search", true); fh.addView(sb);
            sb.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { scan(); } });
            toolStatus = text("Tap Search. It takes about 8 s.", 13, SUB, false); fc.addView(toolStatus, lp(MP, WC, 0, 8));
            boxes = new LinearLayout(this); boxes.setOrientation(LinearLayout.VERTICAL); fc.addView(boxes);

            logCard = card(); l.addView(logCard, lp(MP, WC, 0, 12));
            LinearLayout lh = row(); logCard.addView(lh);
            lh.addView(text("LOG", 11, SUB, true), new LinearLayout.LayoutParams(0, WC, 1));
            Button clr = button("Clear", false); lh.addView(clr);
            clr.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { logLines.clear(); log("log cleared"); } });
            Button copy = button("Copy", false); LinearLayout.LayoutParams cpl = new LinearLayout.LayoutParams(WC, WC); cpl.leftMargin = px(8); lh.addView(copy, cpl);
            copy.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("log", logTv.getText())); toast("Log copied");
            }});
            final EditText raw = new EditText(this); raw.setHint("Raw request, e.g. 403 or 0 {\"FromIndex\":\"0\",\"ToIndex\":\"5\"}");
            raw.setTextColor(TXT); raw.setHintTextColor(SUB); raw.setTextSize(13); raw.setBackground(round(CARD2, 12)); raw.setPadding(px(12), px(10), px(12), px(10));
            logCard.addView(raw, lp(MP, WC, 0, 8));
            Button send = button("Send", false); logCard.addView(send, lp(MP, WC, 0, 6));
            send.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { rawRequest(raw.getText().toString().trim()); } });
            logTv = text("", 11, SUB, false); logTv.setTypeface(Typeface.MONOSPACE); logTv.setTextIsSelectable(true);
            logCard.addView(logTv, lp(MP, WC, 0, 8));
            tools.setContentView(root);
            log("ready");
        }
        tools.show();
        if (search && boxes.getChildCount() == 0) scan();
    }

    /** The player (a SurfaceView) exists only while a picture plays, so it never disturbs the camera view. */
    void ensureVideo() {
        if (video != null) return;
        video = new VideoView(this);
        vidBox.addView(video, 0, new FrameLayout.LayoutParams(MP, MP, Gravity.CENTER));
        video.setOnPreparedListener(new MediaPlayer.OnPreparedListener() { public void onPrepared(MediaPlayer mp) { vidMsg.setVisibility(View.GONE); log("picture: playing"); } });
        video.setOnErrorListener(new MediaPlayer.OnErrorListener() { public boolean onError(MediaPlayer mp, int what, int extra) {
            log("picture: player error " + what + "/" + extra + (sip != null ? ", received " + sip.bytes / 1024 + " KB" : ""));
            vidMsg.setText(sip != null && sip.bytes == 0 ? "No data from the receiver. The dish isn't locked on this channel's satellite yet, or a VPN is blocking it." : "This phone's player can't show this channel. Try Open in VLC.");
            vidMsg.setTextColor(WARN); vidMsg.setVisibility(View.VISIBLE); return true; } });
        video.setOnCompletionListener(new MediaPlayer.OnCompletionListener() { public void onCompletion(MediaPlayer mp) {
            vidMsg.setText("Stream ended. Pick a channel and tap Watch."); vidMsg.setTextColor(SUB); vidMsg.setVisibility(View.VISIBLE); } });
    }

    void stopVideo(String msg) {
        vidOn = false;
        watchGen++;
        if (sip != null) { sip.stop(); sip = null; }
        synchronized (this) { if (sipStarting != null) { sipStarting.stop(); sipStarting = null; } }
        if (video != null) { try { video.stopPlayback(); } catch (Exception ignored) { } vidBox.removeView(video); video = null; }
        if (vidMsg != null) { vidMsg.setText(msg); vidMsg.setTextColor(SUB); vidMsg.setVisibility(View.VISIBLE); }
    }

    void external(String url) {
        Intent i = new Intent(Intent.ACTION_VIEW); i.setDataAndType(Uri.parse(url), "video/*");
        try { startActivity(Intent.createChooser(i, "Play with")); }
        catch (Exception e) {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("stream", url));
            toast("Install VLC to play it. Stream address copied.");
        }
    }

    ProgressBar bar() {
        ProgressBar p = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        p.setMax(100); p.setProgressTintList(android.content.res.ColorStateList.valueOf(ACC));
        p.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(CARD2));
        return p;
    }

    @Override public void onLog(final String s) {
        ui.post(new Runnable() { public void run() { log(s); } });
    }

    void log(String s) {
        String line = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()) + "  " + s;
        logLines.add(line);
        while (logLines.size() > 80) logLines.remove(0);
        if (logTv != null) {
            StringBuilder sb = new StringBuilder();
            for (int i = logLines.size() - 1; i >= 0; i--) sb.append(logLines.get(i)).append('\n');
            logTv.setText(sb);
        }
    }

    void scan() {
        boxes.removeAllViews();
        final String me = Gms.phoneIp(this);
        if (me == null) { toolStatus.setText("This phone isn't on Wi-Fi. Connect it to the same router as the receiver."); toolStatus.setTextColor(WARN); return; }
        toolStatus.setText("Searching " + me.substring(0, me.lastIndexOf('.')) + ".x (about 8 s)…"); toolStatus.setTextColor(SUB);
        if (Gms.vpnOn(this)) log("warning: VPN is on; LAN search may fail");
        new Thread() { public void run() {
            final List<Gms.Box> heard = new ArrayList<>();
            Thread listen = new Thread() { public void run() { heard.addAll(Gms.discover(MainActivity.this, 7000)); } };
            listen.start();
            final List<String> open = Gms.sweep(MainActivity.this);
            try { listen.join(); } catch (InterruptedException ignored) { }
            final List<Gms.Box> found = new ArrayList<>(heard);
            for (String ip : open) {
                boolean dup = false; for (Gms.Box b : heard) if (b.ip.equals(ip)) dup = true;
                if (!dup) { Gms.Box b = new Gms.Box(); b.ip = ip; found.add(b); }
            }
            ui.post(new Runnable() { public void run() {
                log("scan: phone " + me + ", vpn " + Gms.vpnOn(MainActivity.this) + ", broadcast " + heard.size() + ", port 20000 open on " + open.size() + " " + (open.size() > 20 ? "(intercepted)" : open.toString()));
                if (open.size() > 20 || (found.isEmpty() && Gms.vpnOn(MainActivity.this))) {
                    toolStatus.setText("A VPN or proxy app on this phone is catching local traffic, so the receiver can't be reached. Turn the VPN off (or enable \"Bypass LAN\" in it), then search again.");
                    toolStatus.setTextColor(WARN); return;
                }
                if (found.isEmpty()) {
                    toolStatus.setText("No receiver on " + me.substring(0, me.lastIndexOf('.')) + ".x. On the receiver open Menu → Network (or System → Network) and check it shows an IP starting the same way, and that G-MScreen / network control is on. Then type that IP.");
                    toolStatus.setTextColor(WARN); return;
                }
                toolStatus.setText("Found " + found.size() + ". Tap to connect."); toolStatus.setTextColor(OK);
                for (final Gms.Box b : found) {
                    Button bt = button(b.label() + (b.busy() ? "  (busy)" : ""), false);
                    bt.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { ipEd.setText(b.ip); connect(b.ip); tools.dismiss(); } });
                    boxes.addView(bt, lp(MP, WC, 0, 6));
                }
                if (found.size() == 1 && !gms.isOpen()) { ipEd.setText(found.get(0).ip); connect(found.get(0).ip); if (tools != null) tools.dismiss(); }
            }});
        }}.start();
    }

    void connect(final String ip) {
        if (ip.isEmpty()) { toast("Type the receiver's IP or tap Find"); return; }
        prefs.edit().putString("ip", ip).apply();
        userDisc = false; tps = null; sigDead = false;
        rxStatus.setText("Connecting to " + ip + "…"); rxStatus.setTextColor(SUB);
        connectBtn.setEnabled(false);
        new Thread() { public void run() {
            try {
                final Gms.Box b = gms.connect(ip);
                String info = "";
                try {
                    Gms.Reply r = gms.request(15);
                    List<Map<String, String>> rec = Gms.records(r.body);
                    if (!rec.isEmpty()) {
                        Map<String, String> m = rec.get(0);
                        info = Gms.get(m, "ProductName") + "  ·  software " + Gms.get(m, "SoftwareVersion") + "  ·  " + Gms.get(m, "ChannelNum") + " channels";
                    }
                } catch (Exception e) { onLog("info: " + e.getMessage()); }
                final String fi = info;
                ui.post(new Runnable() { public void run() {
                    connectBtn.setEnabled(true); connectBtn.setText("Disconnect"); reconnects = 0;
                    try {
                        if (wifiLock == null) { wifiLock = ((WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE)).createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "satfinder"); wifiLock.setReferenceCounted(false); }
                        wifiLock.acquire(); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    } catch (Exception e) { onLog("wifi lock: " + e.getMessage()); }
                    rxStatus.setText("Connected: " + (fi.isEmpty() ? b.label() : fi)); rxStatus.setTextColor(OK);
                    sigCard.setVisibility(View.VISIBLE); remoteCard.setVisibility(View.VISIBLE); chCard.setVisibility(View.VISIBLE); vidCard.setVisibility(View.VISIBLE);
                    startPolling(); updateTone();
                }});
            } catch (final Exception e) {
                gms.close();
                ui.post(new Runnable() { public void run() {
                    connectBtn.setEnabled(true); connectBtn.setText("Connect");
                    String m = e.getMessage() == null ? e.toString() : e.getMessage();
                    rxStatus.setText("Couldn't connect: " + m + ". Check the IP, that the receiver is on, and that the G-MScreen app isn't connected on another phone."); rxStatus.setTextColor(BAD);
                    log("connect failed: " + m);
                }});
            }
        }}.start();
    }

    void disconnect() {
        userDisc = true;
        try { if (wifiLock != null) wifiLock.release(); } catch (Exception ignored) { }
        polling = false; gms.close();
        connectBtn.setText("Connect");
        rxStatus.setText("Disconnected."); rxStatus.setTextColor(SUB);
        sigCard.setVisibility(View.GONE); scrCard.setVisibility(View.GONE); scrLive = false; if (scrLiveBtn != null) scrLiveBtn.setText("Live"); remoteCard.setVisibility(View.GONE); chCard.setVisibility(View.GONE); vidCard.setVisibility(View.GONE); stopVideo("Pick a channel in the list, then Watch.");
        updateTone();
    }

    @Override public void onClosed(final String why) {
        ui.post(new Runnable() { public void run() {
            polling = false;
            if (connectBtn == null) return;
            connectBtn.setText("Connect"); connectBtn.setEnabled(true);
            rxStatus.setText("Connection lost: " + why); rxStatus.setTextColor(WARN);
            if (!userDisc && reconnects < 3 && !isFinishing()) {
                reconnects++;
                rxStatus.setText("Connection lost (" + why + "). Reconnecting " + reconnects + "/3…");
                final String rip = ipEd.getText().toString().trim();
                ui.postDelayed(new Runnable() { public void run() { if (!gms.isOpen() && !userDisc) connect(rip); } }, 2000);
            }
            sigCard.setVisibility(View.GONE); scrCard.setVisibility(View.GONE); scrLive = false; if (scrLiveBtn != null) scrLiveBtn.setText("Live"); remoteCard.setVisibility(View.GONE); chCard.setVisibility(View.GONE);
            if (!vidOn) vidCard.setVisibility(View.GONE); // a playing picture doesn't need the control link
            updateTone();
        }});
    }

    @Override public void onNotify(int type) {
        onLog("notify " + type);
        if (type == 2002) ui.post(new Runnable() { public void run() { if (!channels.isEmpty()) loadChannels(); } });
    }

    void startPolling() {
        if (polling || !gms.isOpen()) return;
        polling = true;
        new Thread() { public void run() {
            int fails = 0; boolean warned = false;
            while (polling && gms.isOpen()) {
                try {
                    // MS-4030 never answers 403, and unanswered 403s while a picture streams seem to crash it: ask once, never during a stream
                    if (sigDead || vidOn || sip != null) { try { Thread.sleep(1000); } catch (InterruptedException e) { return; } continue; }
                    Gms.Reply r = gms.request(403, null, null, 3000);
                    List<Map<String, String>> rec = Gms.records(r.body);
                    Map<String, String> m = rec.isEmpty() ? new java.util.HashMap<String, String>() : rec.get(0);
                    final double s = Gms.num(m, "strength", "level", "agc", "signal", "intensity");
                    final double q = Gms.num(m, "quality", "snr", "cn", "ber");
                    final String raw = r.body.length() > 160 ? r.body.substring(0, 160) + "…" : r.body;
                    final int st = r.status;
                    fails = 0;
                    ui.post(new Runnable() { public void run() { showSignal(s, q, raw, st); } });
                } catch (final Exception e) {
                    fails = 3; sigDead = true;
                    if (!warned) {
                        warned = true;
                        onLog("signal: " + e.getMessage());
                        ui.post(new Runnable() { public void run() {
                            sigRaw.setText("The receiver isn't answering the signal request. This receiver doesn't share its signal over the network, so I stopped asking (it can make it restart). Use its own signal screen on the TV while aiming."); sigRaw.setTextColor(WARN);
                        }});
                    }
                }
                // ALi boxes answer one thing at a time; hammering them drops the link
                try { Thread.sleep(fails == 0 ? 1000 : fails < 3 ? 2000 : 6000); } catch (InterruptedException e) { return; }
            }
        }}.start();
    }

    void showSignal(double s, double q, String raw, int status) {
        if (s > 100 || q > 100) { /* some firmwares report 0..255 or dB*10; scale roughly */ }
        int si = (int) Math.max(0, Math.min(100, s)), qi = (int) Math.max(0, Math.min(100, q));
        strTv.setText(s < 0 ? "—" : si + "%"); qualTv.setText(q < 0 ? "—" : qi + "%");
        strBar.setProgress(si); qualBar.setProgress(qi);
        if (q > peakQ) peakQ = q;
        int col = q < 0 ? SUB : qi >= 60 ? OK : qi >= 30 ? WARN : BAD;
        qualTv.setTextColor(col); qualBar.setProgressTintList(android.content.res.ColorStateList.valueOf(col));
        sigRaw.setTextColor(SUB);
        sigRaw.setText((peakQ >= 0 ? "Peak quality " + (int) Math.min(100, peakQ) + "%   ·   " : "") + (status != 0 ? "status " + status + "   ·   " : "") + raw);
        if (tab == 3 && prefs.getBoolean("beepSignal", true)) tone.set(q < 0 ? (s < 0 ? -1 : (float) (si / 100.0)) : (float) (qi / 100.0));
    }

    static android.graphics.drawable.Drawable powerIcon(final int size, final int color) {
        return new android.graphics.drawable.Drawable() {
            final android.graphics.Paint pa = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override public void draw(android.graphics.Canvas c) {
                android.graphics.Rect r = getBounds();
                float w = r.width(), st = w * 0.12f, cx = r.exactCenterX(), cy = r.exactCenterY(), rad = w / 2f - st;
                pa.setColor(color); pa.setStyle(android.graphics.Paint.Style.STROKE); pa.setStrokeWidth(st); pa.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                c.drawArc(new android.graphics.RectF(cx - rad, cy - rad + st * 0.4f, cx + rad, cy + rad + st * 0.4f), -60, 300, false, pa);
                c.drawLine(cx, cy - rad - st * 0.2f, cx, cy - st * 0.2f, pa);
            }
            @Override public int getIntrinsicWidth() { return size; }
            @Override public int getIntrinsicHeight() { return size; }
            @Override public void setAlpha(int a) { pa.setAlpha(a); }
            @Override public void setColorFilter(android.graphics.ColorFilter f) { pa.setColorFilter(f); }
            @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        };
    }

    static int le32(byte[] b, int o) { return (b[o] & 255) | (b[o + 1] & 255) << 8 | (b[o + 2] & 255) << 16 | (b[o + 3] & 255) << 24; }

    /** One screenshot of the receiver's display (or a loop while Live is on). */
    void grabScreen(final boolean loop) {
        if (!gms.isOpen()) { toast("Connect first"); return; }
        if (scrBusy) { toast("Still getting the picture…"); return; }
        scrBusy = true;
        if (!loop) onLog("screen: Grab pressed");
        ui.post(new Runnable() { public void run() {
            scrGrabBtn.setEnabled(false); scrGrabBtn.setText("Getting…");
            scrMsg.setText("Asking the receiver for its screen…"); scrMsg.setTextColor(SUB);
        }});
        new Thread() { public void run() {
            try {
                do {
                    long t0 = System.currentTimeMillis();
                    final android.graphics.Bitmap bm;
                    try { bm = screenshot(); }
                    catch (Restart rs) { Thread.sleep(150); continue; }
                    final long ms = System.currentTimeMillis() - t0;
                    ui.post(new Runnable() { public void run() {
                        scrImg.setImageBitmap(bm);
                        String nt = scrNote;
                        scrMsg.setText(bm.getWidth() + "×" + bm.getHeight() + " · " + ms / 100 / 10.0 + " s" + (nt.length() > 0 ? " · " + nt : "") + " · " + new java.text.SimpleDateFormat("HH:mm:ss").format(new java.util.Date()));
                        scrMsg.setTextColor(nt.startsWith("black") ? WARN : SUB);
                    }});
                    if (loop) { long until = System.currentTimeMillis() + 1500; while (scrLive && System.currentTimeMillis() < until && scrKick < t0) Thread.sleep(100); }
                } while (loop && scrLive && gms.isOpen());
            } catch (final Exception e) {
                onLog("screen: " + e.getMessage());
                ui.post(new Runnable() { public void run() {
                    scrMsg.setText("No screen: " + e.getMessage()); scrMsg.setTextColor(WARN);
                    scrLive = false; scrLiveBtn.setText("Live");
                }});
            } finally {
                scrBusy = false;
                ui.post(new Runnable() { public void run() { scrGrabBtn.setEnabled(true); scrGrabBtn.setText("Grab"); } });
            }
        }}.start();
    }

    static class Restart extends Exception { }

    TextureView capTv; TextView capMsg; Button capBtn, capApp;
    android.hardware.camera2.CameraDevice capDev; android.hardware.camera2.CameraCaptureSession capSes;

    void capStatus(final String m, final int color) { ui.post(new Runnable() { public void run() { capMsg.setText(m); capMsg.setTextColor(color); } }); onLog("capture: " + m); }

    String usbVideo() {
        try {
            android.hardware.usb.UsbManager um = (android.hardware.usb.UsbManager) getSystemService(USB_SERVICE);
            for (android.hardware.usb.UsbDevice d : um.getDeviceList().values()) {
                boolean vid = d.getDeviceClass() == 14;
                for (int i = 0; i < d.getInterfaceCount(); i++) if (d.getInterface(i).getInterfaceClass() == 14) vid = true;
                if (vid) return (d.getProductName() != null ? d.getProductName() + " " : "") + String.format(Locale.US, "%04x:%04x", d.getVendorId(), d.getProductId());
            }
            if (!um.getDeviceList().isEmpty()) onLog("capture: USB devices but no video: " + um.getDeviceList().size());
        } catch (Exception e) { onLog("capture: usb " + e.getMessage()); }
        return null;
    }

    void startCapture() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) { requestPermissions(new String[]{Manifest.permission.CAMERA}, 3); return; }
        try {
            final android.hardware.camera2.CameraManager cm = (android.hardware.camera2.CameraManager) getSystemService(CAMERA_SERVICE);
            String ext = null;
            for (String id : cm.getCameraIdList()) {
                Integer f = cm.getCameraCharacteristics(id).get(android.hardware.camera2.CameraCharacteristics.LENS_FACING);
                if (f != null && f == 2) { ext = id; break; }
            }
            String usb = usbVideo();
            if (ext == null) {
                if (usb != null) capStatus("Dongle found (" + usb + ") but this phone won't open USB cameras itself. Tap Open in USB app.", WARN);
                else capStatus("No capture dongle seen. Plug it in with an OTG adapter and turn on OTG in Settings.", WARN);
                return;
            }
            android.util.Size[] sz = cm.getCameraCharacteristics(ext).get(android.hardware.camera2.CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP).getOutputSizes(android.graphics.SurfaceTexture.class);
            android.util.Size pick = sz[0];
            for (android.util.Size z : sz) if (Math.abs(z.getWidth() - 1280) < Math.abs(pick.getWidth() - 1280)) pick = z;
            final android.util.Size use = pick;
            capStatus("Opening " + (usb != null ? usb : "camera " + ext) + " at " + use.getWidth() + "×" + use.getHeight() + "…", SUB);
            cm.openCamera(ext, new android.hardware.camera2.CameraDevice.StateCallback() {
                public void onOpened(final android.hardware.camera2.CameraDevice d) {
                    capDev = d;
                    try {
                        android.graphics.SurfaceTexture st = capTv.getSurfaceTexture();
                        if (st == null) { stopCapture("Picture box not ready, tap Start again."); return; }
                        st.setDefaultBufferSize(use.getWidth(), use.getHeight());
                        final android.view.Surface sf = new android.view.Surface(st);
                        d.createCaptureSession(java.util.Arrays.asList(sf), new android.hardware.camera2.CameraCaptureSession.StateCallback() {
                            public void onConfigured(android.hardware.camera2.CameraCaptureSession s) {
                                capSes = s;
                                try {
                                    android.hardware.camera2.CaptureRequest.Builder b = d.createCaptureRequest(android.hardware.camera2.CameraDevice.TEMPLATE_PREVIEW);
                                    b.addTarget(sf); s.setRepeatingRequest(b.build(), null, null);
                                    capStatus("Live · " + use.getWidth() + "×" + use.getHeight(), OK);
                                    ui.post(new Runnable() { public void run() { capBtn.setText("Stop"); } });
                                } catch (Exception e) { stopCapture("Couldn't start: " + e.getMessage()); }
                            }
                            public void onConfigureFailed(android.hardware.camera2.CameraCaptureSession s) { stopCapture("The dongle refused this size."); }
                        }, null);
                    } catch (Exception e) { stopCapture("Couldn't start: " + e.getMessage()); }
                }
                public void onDisconnected(android.hardware.camera2.CameraDevice d) { stopCapture("Dongle unplugged."); }
                public void onError(android.hardware.camera2.CameraDevice d, int e) { stopCapture("Camera error " + e); }
            }, null);
        } catch (Exception e) { capStatus("Couldn't open: " + e.getMessage(), BAD); }
    }

    android.widget.FrameLayout capOv, capKeys;
    Button ovBtn(String t, final int code) {
        Button b = new Button(this); b.setText(tr(t)); b.setTextColor(0xEEFFFFFF); b.setTextSize(13); b.setAllCaps(false); b.setPadding(px(8), 0, px(8), 0); b.setMinWidth(0); b.setMinimumWidth(0); b.setMinHeight(0); b.setMinimumHeight(0);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(); g.setColor(0x8C141820); g.setCornerRadius(px(12)); g.setStroke(px(1), 0x5AFFFFFF); b.setBackground(g);
        if (code >= 0) b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { if (remoteCard == null || remoteCard.getVisibility() != View.VISIBLE) toast(tr("Connect to the receiver first")); else key(code); } });
        return b;
    }
    android.widget.FrameLayout capFrame; LinearLayout capCard, capList; ScrollView capScroll; boolean capFull; final java.util.HashMap<View, Integer> capVis = new java.util.HashMap<>();
    @Override public void onBackPressed() { if (capFull) setCapFull(false); else super.onBackPressed(); }
    void setCapFull(boolean on) {
        capFull = on;
        for (int i = 0; i < capList.getChildCount(); i++) { View c = capList.getChildAt(i); if (c == capCard) continue;
            if (on) { capVis.put(c, c.getVisibility()); c.setVisibility(View.GONE); } else { Integer v = capVis.get(c); c.setVisibility(v != null ? v : View.VISIBLE); } }
        if (!on) capVis.clear();
        for (int i = 0; i < capCard.getChildCount(); i++) { View c = capCard.getChildAt(i); if (c != capFrame) c.setVisibility(on ? View.GONE : View.VISIBLE); }
        tabBar.setVisibility(on ? View.GONE : View.VISIBLE);
        capOv.setVisibility(on ? View.VISIBLE : View.GONE); capKeys.setVisibility(View.VISIBLE);
        capList.setPadding(on ? 0 : px(14), on ? 0 : px(14), on ? 0 : px(14), on ? 0 : px(20));
        capCard.setPadding(on ? 0 : px(16), on ? 0 : px(14), on ? 0 : px(16), on ? 0 : px(14));
        ((LinearLayout.LayoutParams) capCard.getLayoutParams()).topMargin = on ? 0 : px(12);
        ((LinearLayout.LayoutParams) capFrame.getLayoutParams()).topMargin = on ? 0 : px(8);
        setRequestedOrientation(on ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        getWindow().getDecorView().setSystemUiVisibility(on ? (View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE) : 0);
        capScroll.scrollTo(0, 0);
        capFrame.requestLayout();
    }

    void stopCapture(String why) {
        try { if (capSes != null) capSes.close(); } catch (Exception ignored) { }
        try { if (capDev != null) capDev.close(); } catch (Exception ignored) { }
        capSes = null; capDev = null;
        capStatus(why, SUB);
        ui.post(new Runnable() { public void run() { capBtn.setText("Start"); } });
    }

    static String dump(byte[] b, int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(n, 48); i++) sb.append(String.format(java.util.Locale.US, "%02x", b[i] & 255));
        sb.append("  ");
        for (int i = 0; i < Math.min(n, 160); i++) { int c = b[i] & 255; sb.append(c >= 32 && c < 127 ? (char) c : '.'); }
        return sb.toString();
    }

    static int readFor(java.io.InputStream in, byte[] buf, long ms) {
        int n = 0; long end = System.currentTimeMillis() + ms;
        while (System.currentTimeMillis() < end && n < buf.length) {
            try { int r = in.read(buf, n, buf.length - n); if (r < 0) break; n += r; }
            catch (java.net.SocketTimeoutException t) { }
            catch (Exception e) { break; }
        }
        return n;
    }

    void probe20001(final Button b) {
        final String ip = gms.box != null ? gms.box.ip : null;
        if (ip == null || !gms.isOpen()) { toast("Connect first"); return; }
        b.setEnabled(false); b.setText("Trying 20001…");
        new Thread() { public void run() {
            String result = "nothing on 20001";
            // A: does 20001 answer the G-MScreen login?
            boolean looksGms = false;
            try {
                java.net.Socket so = new java.net.Socket();
                so.connect(new java.net.InetSocketAddress(ip, 20001), 3000); so.setSoTimeout(300);
                java.io.InputStream in = so.getInputStream(); java.io.OutputStream out = so.getOutputStream();
                byte[] buf = new byte[4096];
                int n = readFor(in, buf, 1500);
                onLog("p20001: on connect sent " + n + " bytes" + (n > 0 ? ": " + dump(buf, n) : ""));
                String body = "<?xml version='1.0' encoding='UTF-8' standalone='yes' ?><Command request=\"998\"><data>Sat Finder</data><uuid>" + java.util.UUID.randomUUID() + "</uuid></Command>";
                byte[] bb = body.getBytes("UTF-8");
                out.write(("Start" + String.format(java.util.Locale.US, "%07d", bb.length) + "End").getBytes("UTF-8")); out.write(bb); out.flush();
                n = readFor(in, buf, 3000);
                onLog("p20001: login answer " + n + " bytes" + (n > 0 ? ": " + dump(buf, n) : ""));
                looksGms = n >= 16 && (buf[0] == 'G' && buf[1] == 'C' || n >= 100);
                so.close();
            } catch (Exception e) { onLog("p20001: A " + e.getMessage()); }
            // B: keep 20001 open and watch it while 20000 asks for the screen
            try {
                final java.net.Socket so = new java.net.Socket();
                so.connect(new java.net.InetSocketAddress(ip, 20001), 3000); so.setSoTimeout(300);
                final java.io.InputStream in = so.getInputStream();
                final byte[] buf = new byte[65536];
                final int[] got = {0};
                Thread rd = new Thread() { public void run() { got[0] = readFor(in, buf, 9000); } };
                rd.start();
                Thread.sleep(500);
                List<Map<String, String>> dbg = new ArrayList<>(); dbg.add(Gms.map("EnableDebug", "1", "RequestDataFrom", "0", "RequestDataTo", "0"));
                try { gms.request(1054, null, dbg, 3000); } catch (Exception ignored) { }
                Gms.Reply h = gms.request(10, null, null, 5000);
                onLog("p20001: B header on 20000 " + h.bin.length + " bytes");
                List<Map<String, String>> a = new ArrayList<>(); a.add(Gms.map("margin_top", "0")); a.add(Gms.map("height", "60"));
                Gms.Reply r = gms.request(29, null, a, 6000);
                onLog("p20001: B piece on 20000 " + r.bin.length + " bytes, status " + r.status);
                rd.join(10000);
                onLog("p20001: B 20001 got " + got[0] + " bytes" + (got[0] > 0 ? ": " + dump(buf, got[0]) : ""));
                if (got[0] > 1000) result = "20001 sent " + got[0] + " bytes while asking for the screen!";
                so.close();
            } catch (Exception e) { onLog("p20001: B " + e.getMessage()); }
            // C: a full G-MScreen session on 20001
            if (looksGms) {
                Gms g = new Gms(new Gms.Events() {
                    public void onNotify(int t) { } public void onClosed(String w) { } public void onLog(String l) { MainActivity.this.onLog("p20001: " + l); } });
                g.port = 20001;
                try {
                    g.connect(ip);
                    List<Map<String, String>> dbg = new ArrayList<>(); dbg.add(Gms.map("EnableDebug", "1", "RequestDataFrom", "0", "RequestDataTo", "0"));
                    try { g.request(1054, null, dbg, 3000); } catch (Exception ignored) { }
                    Gms.Reply h = g.request(10, null, null, 5000);
                    onLog("p20001: C header " + h.bin.length + " bytes, status " + h.status);
                    List<Map<String, String>> a = new ArrayList<>(); a.add(Gms.map("margin_top", "0")); a.add(Gms.map("height", "60"));
                    Gms.Reply r = g.request(29, null, a, 6000);
                    onLog("p20001: C piece " + r.bin.length + " bytes, status " + r.status);
                    if (r.bin.length > 0) result = "20001 gave " + r.bin.length + " picture bytes!";
                } catch (Exception e) { onLog("p20001: C " + e.getMessage()); }
                g.close();
            }
            final String res = result;
            onLog("p20001: done · " + res);
            ui.post(new Runnable() { public void run() {
                b.setEnabled(true); b.setText("Try screen on port 20001");
                scrMsg.setText(res + " · details in Log"); scrMsg.setTextColor(SUB);
            }});
        }}.start();
    }

    volatile boolean scanning;
    void portScan(final Button b) {
        final String ip = gms.box != null ? gms.box.ip : null;
        if (ip == null || ip.isEmpty()) { toast("Connect first"); return; }
        if (scanning) { toast("Still scanning…"); return; }
        scanning = true; b.setEnabled(false); b.setText("Scanning " + ip + "…");
        onLog("ports: scanning " + ip);
        new Thread() { public void run() {
            final java.util.List<Integer> list = new java.util.ArrayList<>();
            for (int i = 1; i <= 1024; i++) list.add(i);
            int[] extra = {1080, 1883, 2000, 2323, 3000, 3128, 4000, 4444, 5000, 5001, 5037, 5555, 5900, 6000, 6666, 6667, 7000, 7547, 7777, 8000, 8001, 8008, 8009, 8080, 8081, 8088, 8090, 8100, 8200, 8443, 8888, 8899, 9000, 9001, 9080, 9090, 9100, 9999, 10000, 12345, 20000, 20001, 20002, 20003, 20080, 30000, 37215, 49152, 49153, 50000, 50001, 52869, 60000};
            for (int e : extra) list.add(e);
            final java.util.List<Integer> open = java.util.Collections.synchronizedList(new java.util.ArrayList<Integer>());
            final java.util.concurrent.atomic.AtomicInteger next = new java.util.concurrent.atomic.AtomicInteger(), done = new java.util.concurrent.atomic.AtomicInteger();
            Thread[] ts = new Thread[48];
            for (int t = 0; t < ts.length; t++) {
                ts[t] = new Thread() { public void run() {
                    int k;
                    while ((k = next.getAndIncrement()) < list.size()) {
                        int port = list.get(k);
                        java.net.Socket so = new java.net.Socket();
                        try { so.connect(new java.net.InetSocketAddress(ip, port), 400); open.add(port); } catch (Exception ignored) { }
                        try { so.close(); } catch (Exception ignored) { }
                        final int d = done.incrementAndGet();
                        if (d % 100 == 0) ui.post(new Runnable() { public void run() { b.setText("Scanning… " + d * 100 / list.size() + "%"); } });
                    }
                }};
                ts[t].start();
            }
            for (Thread t : ts) try { t.join(); } catch (InterruptedException ignored) { }
            java.util.Collections.sort(open);
            onLog("ports: open on " + ip + ": " + open);
            for (int port : open) {
                if (port == 20000 || port == 554) continue;
                java.net.Socket so = new java.net.Socket();
                try {
                    so.connect(new java.net.InetSocketAddress(ip, port), 1500); so.setSoTimeout(1500);
                    if (port == 80 || port == 81 || port == 88 || port >= 8000 && port < 9100 || port == 9090 || port == 10000)
                        so.getOutputStream().write(("GET / HTTP/1.0\r\nHost: " + ip + "\r\n\r\n").getBytes());
                    byte[] buf = new byte[400]; int n = 0;
                    try { int r; while (n < buf.length && (r = so.getInputStream().read(buf, n, buf.length - n)) > 0) n += r; } catch (Exception ignored) { }
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < n; i++) { int c = buf[i] & 255; sb.append(c >= 32 && c < 127 ? (char) c : (c == 10 ? '|' : '.')); }
                    onLog("ports: " + port + " says: " + (n == 0 ? "(nothing)" : sb.toString()));
                } catch (Exception e) { onLog("ports: " + port + " " + e.getMessage()); }
                try { so.close(); } catch (Exception ignored) { }
            }
            final String sum = open.isEmpty() ? "nothing open" : open.toString();
            ui.post(new Runnable() { public void run() {
                scanning = false; b.setEnabled(true); b.setText("Look for other ways in (port scan)");
                scrMsg.setText("Open ports: " + sum + " · details in Log"); scrMsg.setTextColor(SUB);
            }});
        }}.start();
    }

    android.graphics.Bitmap screenshot() throws Exception {
        final long start = System.currentTimeMillis();
        if (scrDebugFor != gms.session) {
            // G-MScreen turns on the receiver's debug mode (request 1054, EnableDebug=1) before its screenshot buttons work
            List<Map<String, String>> dbg = new ArrayList<>(); dbg.add(Gms.map("EnableDebug", "1", "RequestDataFrom", "0", "RequestDataTo", "0"));
            try { Gms.Reply dr = gms.request(1054, null, dbg, 4000); onLog("screen: debug mode on, status " + dr.status + (dr.body.length() > 0 && dr.body.length() < 120 ? ", " + dr.body : "")); }
            catch (Exception e) { onLog("screen: debug mode sent (" + e.getMessage() + ")"); }
            scrDebugFor = gms.session;
        }
        Gms.Reply h = gms.request(10, null, null, 8000);
        byte[] hd = h.bin.length == 54 ? h.bin : h.raw;
        if (hd.length < 54 || hd[0] != 'B' || hd[1] != 'M') {
            onLog("screen header: status " + h.status + ", " + h.bin.length + " bytes" + (h.body.length() > 0 && h.body.length() < 200 ? ", " + h.body : ""));
            throw new Exception("this receiver didn't send a screenshot (status " + h.status + ")");
        }
        int w = le32(hd, 18), ht = Math.abs(le32(hd, 22)), bpp = (hd[28] & 255) | (hd[29] & 255) << 8;
        int rowBytes = ((w * bpp + 31) / 32) * 4;
        if (!scrLogged) { scrLogged = true; onLog("screen: " + w + "×" + ht + " " + bpp + " bit"); }
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream(54 + rowBytes * ht);
        out.write(hd, 0, 54);
        int chunk = scrChunk, left = ht, bad = 0;
        while (left > 0) {
            int n = Math.min(chunk, left), top = left - n;
            List<Map<String, String>> a = new ArrayList<>(); a.add(Gms.map("margin_top", String.valueOf(top))); a.add(Gms.map("height", String.valueOf(n)));
            Gms.Reply r;
            try { r = gms.request(29, null, a, 6000 + n * 60L); }
            catch (Exception e) { if (chunk > 60) { onLog("screen: big pieces failed, back to 60 rows"); scrChunk = chunk = 60; continue; } throw e; }
            byte[] d = r.bin.length == rowBytes * n ? r.bin : r.raw;
            if (d.length != rowBytes * n && chunk <= 60) {
                if (bad++ < 3) onLog("screen: piece rows " + top + "-" + (top + n) + ": status " + r.status + ", bin " + r.bin.length + ", raw " + r.raw.length + ", wanted " + rowBytes * n + (r.body.length() > 0 && r.body.length() < 120 ? ", " + r.body : ""));
                byte[] fix = new byte[rowBytes * n]; System.arraycopy(d, 0, fix, 0, Math.min(d.length, fix.length)); d = fix;
            }
            if (d.length != rowBytes * n && chunk > 60) { onLog("screen: receiver sent " + d.length + " of " + rowBytes * n + " bytes, back to 60 rows"); scrChunk = chunk = 60; continue; }
            out.write(d, 0, d.length);
            left -= n;
            final int pct = (ht - left) * 100 / ht;
            ui.post(new Runnable() { public void run() { if (scrBusy) scrMsg.setText("Getting the picture… " + pct + "%"); } });
            if (scrLive && left > 0 && scrKick > start) throw new Restart(); // a key was pressed: this frame is already stale
        }
        byte[] f = out.toByteArray();
        long lit = 0; int samples = 0;
        for (int i = 54; i < f.length; i += 97) { samples++; if ((f[i] & 255) > 16) lit++; }
        int litPct = samples == 0 ? 0 : (int) (lit * 100 / samples);
        String note = litPct == 0 ? "black: receiver sent an empty screen" : litPct + "% drawn";
        if (!note.equals(scrNote) || bad > 0) onLog("screen: " + f.length + " bytes, " + note + (bad > 0 ? ", " + bad + " short pieces" : ""));
        scrNote = note;
        // patch sizes in case the header left them blank
        int fs = f.length; f[2] = (byte) fs; f[3] = (byte) (fs >> 8); f[4] = (byte) (fs >> 16); f[5] = (byte) (fs >> 24);
        android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeByteArray(f, 0, f.length);
        if (bm == null) throw new Exception("couldn't read the picture (" + w + "×" + ht + ", " + bpp + " bit, " + f.length + " bytes)");
        return bm;
    }

    void key(final int code) {
        new Thread() { public void run() {
            try {
                List<Map<String, String>> a = new ArrayList<>(); a.add(Gms.map("KeyValue", String.valueOf(code)));
                gms.send(gms.build(1040, null, a));
                scrKick = System.currentTimeMillis(); // live screen: refresh right after a key
            } catch (Exception e) { onLog("key: " + e.getMessage()); }
        }}.start();
    }

    void loadChannels() {
        chCount.setText("CHANNELS · loading…");
        new Thread() { public void run() {
            final List<Map<String, String>> all = new ArrayList<>();
            String err = null;
            try {
                int n = 0;
                try {
                    Gms.Reply r = gms.request(15);
                    List<Map<String, String>> rec = Gms.records(r.body);
                    if (!rec.isEmpty()) n = Integer.parseInt(Gms.get(rec.get(0), "ChannelNum").trim());
                } catch (Exception ignored) { }
                if (n <= 0) n = 3000;
                for (int from = 0; from < n; from += 100) {
                    final int f = from;
                    ui.post(new Runnable() { public void run() { chCount.setText("CHANNELS · loading " + f + "…"); } });
                    Gms.Reply r = gms.request(0, Gms.map("FromIndex", String.valueOf(from), "ToIndex", String.valueOf(Math.min(from + 99, n - 1))), null, 12000);
                    List<Map<String, String>> rec = Gms.records(r.body);
                    int added = 0;
                    for (Map<String, String> m : rec) if (!Gms.get(m, "ServiceName", "ProgramName", "Name").isEmpty()) { all.add(m); added++; }
                    if (added == 0) break;
                }
            } catch (Exception e) { err = e.getMessage(); }
            final String fe = err;
            ui.post(new Runnable() { public void run() {
                channels.clear(); channels.addAll(all);
                chCount.setText("CHANNELS · " + channels.size() + (fe != null && channels.isEmpty() ? " · " + fe : ""));
                if (!channels.isEmpty()) log("first channel record: " + channels.get(0));
                showChannels();
            }});
        }}.start();
    }

    static String chName(Map<String, String> m) { return Gms.get(m, "ServiceName", "ProgramName", "Name"); }

    /** Full-screen channel list. Double-tap selects: the row lights up, the receiver switches to it. */
    void openChannels() {
        if (chDlg == null) {
            chDlg = new Dialog(this, android.R.style.Theme_Material_NoActionBar);
            LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(BG);
            LinearLayout hd = row(); hd.setPadding(px(14), px(12), px(14), px(6)); root.addView(hd);
            hd.addView(text("Channels", 20, TXT, true), new LinearLayout.LayoutParams(0, WC, 1));
            Button rl = button("Reload", false); hd.addView(rl);
            rl.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { loadChannels(); } });
            Button close = button("Close", false); LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(WC, WC); cl.leftMargin = px(8); hd.addView(close, cl);
            close.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { chDlg.dismiss(); } });
            chSearch = new EditText(this); chSearch.setHint("Search channel"); chSearch.setSingleLine(true);
            chSearch.setTextColor(TXT); chSearch.setHintTextColor(SUB); chSearch.setBackground(round(CARD2, 12)); chSearch.setPadding(px(12), px(10), px(12), px(10));
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(MP, WC); sl.setMargins(px(14), px(4), px(14), px(6)); root.addView(chSearch, sl);
            chSearch.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence x, int a, int b, int c) { }
                public void onTextChanged(CharSequence x, int a, int b, int c) { }
                public void afterTextChanged(Editable e) { showChannels(); }
            });
            TextView hint = text("Double-tap a channel to select it.", 12, SUB, false); hint.setPadding(px(16), 0, px(16), px(4)); root.addView(hint);
            chLv = new ListView(this); chLv.setDivider(null); chLv.setDividerHeight(px(5)); chLv.setPadding(px(14), px(4), px(14), px(8)); chLv.setClipToPadding(false);
            root.addView(chLv, new LinearLayout.LayoutParams(MP, 0, 1));
            chAd = new BaseAdapter() {
                public int getCount() { return chShown.size(); }
                public Object getItem(int i) { return chShown.get(i); }
                public long getItemId(int i) { return i; }
                public View getView(int i, View cv, ViewGroup parent) {
                    TextView t = cv instanceof TextView ? (TextView) cv : text("", 15, TXT, false);
                    Map<String, String> m = chShown.get(i);
                    boolean sel = m == selCh;
                    String idx = Gms.get(m, "ServiceIndex", "ProgramIndex", "Index");
                    t.setText((sel ? "✓  " : "") + (idx.isEmpty() ? "" : idx + "  ") + chName(m) + ("1".equals(Gms.get(m, "Radio")) ? "  ♪" : "") + ("1".equals(Gms.get(m, "Scramble")) ? "  🔒" : ""));
                    t.setTextColor(sel ? 0xFF001018 : TXT); t.setTypeface(null, sel ? Typeface.BOLD : Typeface.NORMAL);
                    t.setPadding(px(12), px(13), px(12), px(13));
                    t.setBackground(round(sel ? ACC : CARD2, 10));
                    return t;
                }
            };
            chLv.setAdapter(chAd);
            chLv.setOnItemClickListener(new AdapterView.OnItemClickListener() { public void onItemClick(AdapterView<?> a, View v, int pos, long id) {
                long now = System.currentTimeMillis();
                if (pos == lastPos && now - lastTap < 400) { lastPos = -1; selectChannel(chShown.get(pos)); }
                else { lastPos = pos; lastTap = now; }
            }});
            LinearLayout bar = row(); bar.setPadding(px(14), px(8), px(14), px(14)); bar.setBackgroundColor(CARD); root.addView(bar);
            chSelDlg = text("Nothing selected", 14, SUB, false); bar.addView(chSelDlg, new LinearLayout.LayoutParams(0, WC, 1));
            Button w = button("Watch", true); bar.addView(w);
            w.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                if (selCh == null) { toast("Double-tap a channel first"); return; }
                chDlg.dismiss(); watch(selCh);
            }});
            Button vl = button("VLC", false); LinearLayout.LayoutParams vll = new LinearLayout.LayoutParams(WC, WC); vll.leftMargin = px(8); bar.addView(vl, vll);
            vl.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                if (selCh == null) { toast("Double-tap a channel first"); return; }
                vlc(selCh);
            }});
            chDlg.setContentView(root);
        }
        showChannels();
        chDlg.show();
        if (channels.isEmpty()) loadChannels();
    }

    void selectChannel(Map<String, String> m) {
        selCh = m;
        try { ((Vibrator) getSystemService(VIBRATOR_SERVICE)).vibrate(30); } catch (Exception ignored) { }
        String n = chName(m);
        if (chSelDlg != null) { chSelDlg.setText("Selected: " + n); chSelDlg.setTextColor(ACC); }
        if (chSel != null) { chSel.setText("Selected: " + n); chSel.setTextColor(ACC); }
        if (chAd != null) chAd.notifyDataSetChanged();
        if (vidOn || sip != null) watch(m); else switchTo(m);
    }

    /** Opens the channel's SAT>IP address straight in VLC (no stream of ours holding the tuner). */
    void vlc(final Map<String, String> m) {
        if (!gms.isOpen()) { toast("Connect first"); return; }
        final String ip = ipEd.getText().toString().trim();
        if (sip != null || video != null) stopVideo("Playing in VLC.");
        new Thread() { public void run() {
            try {
                if (tps == null || tps.isEmpty()) tps = Gms.records(gms.request(24, null, null, 8000).body);
                final String u = "rtsp://" + ip + ":554/" + SatIp.query(m, tps);
                onLog("vlc: " + u);
                ui.post(new Runnable() { public void run() { vidUrl = u; external(u); } });
            } catch (final Exception e) { ui.post(new Runnable() { public void run() { toast("VLC: " + e.getMessage()); } }); }
        }}.start();
    }

    void showChannels() {
        if (chAd == null) return;
        chShown.clear();
        String f = chSearch.getText().toString().trim().toLowerCase(Locale.US);
        for (Map<String, String> m : channels) if (f.isEmpty() || chName(m).toLowerCase(Locale.US).contains(f)) chShown.add(m);
        chAd.notifyDataSetChanged();
    }

    List<Map<String, String>> prog(Map<String, String> m) {
        List<Map<String, String>> a = new ArrayList<>();
        a.add(Gms.map("TvState", "1".equals(Gms.get(m, "Radio")) ? "1" : "0", "ProgramId", Gms.get(m, "ServiceID", "ProgramId", "ServiceId")));
        return a;
    }

    void switchTo(final Map<String, String> m) {
        new Thread() { public void run() {
            try {
                Gms.Reply r = gms.request(1000, null, prog(m), 6000);
                final int st = r.status;
                ui.post(new Runnable() { public void run() {
                    if (st == 17) toast("Close the menu on the TV first");
                    else if (st != 0) toast("Receiver answered status " + st);
                    else { toast("Switched"); peakQ = -1; }
                }});
            } catch (Exception e) { onLog("switch: " + e.getMessage()); }
        }}.start();
    }


    void watch(final Map<String, String> m) {
        if (!gms.isOpen()) { toast("Connect first"); return; }
        final String ip = ipEd.getText().toString().trim();
        vidMsg.setText("Opening " + Gms.get(m, "ServiceName", "ProgramName", "Name") + "…"); vidMsg.setTextColor(SUB); vidMsg.setVisibility(View.VISIBLE);
        final boolean hadOne = sip != null || sipStarting != null;
        if (sip != null) { sip.stop(); sip = null; }
        synchronized (this) { if (sipStarting != null) { sipStarting.stop(); sipStarting = null; } }
        if (video != null) { try { video.stopPlayback(); } catch (Exception ignored) { } }
        final int gen = ++watchGen;
        new Thread() { public void run() {
            if (hadOne) try { Thread.sleep(800); } catch (InterruptedException e) { return; } // let the old session's TEARDOWN land, the box has one stream slot
            try {
                if (tps == null || tps.isEmpty()) {
                    Gms.Reply r = gms.request(24, null, null, 8000);
                    tps = Gms.records(r.body);
                    onLog("transponders: " + tps.size() + (tps.isEmpty() ? "" : ", first " + tps.get(0)));
                }
                String q = SatIp.query(m, tps);
                final SatIp s = new SatIp(ip, q, new SatIp.Log() { public void log(String x) { onLog(x); } });
                onLog("picture: " + s.rtspUrl());
                synchronized (MainActivity.this) { if (gen != watchGen) return; sipStarting = s; }
                final String local = s.start();
                if (gen != watchGen) { s.stop(); return; }
                if (!s.waitReady(12000)) {
                    final boolean none = s.bytes == 0; s.stop();
                    throw new Exception(none ? "the receiver sent nothing. Is the dish locked on this satellite, and the channel free-to-air?" : "the stream started but stalled");
                }
                ui.post(new Runnable() { public void run() {
                    synchronized (MainActivity.this) { if (sipStarting == s) sipStarting = null; }
                    if (gen != watchGen) { s.stop(); return; }
                    sip = s; vidUrl = s.rtspUrl(); vidCh = m; vidOn = true;
                    ensureVideo();
                    video.setVideoURI(Uri.parse(local)); video.start();
                }});
            } catch (final Exception e) {
                if (gen != watchGen) return;
                ui.post(new Runnable() { public void run() { vidMsg.setText("No picture: " + e.getMessage()); vidMsg.setTextColor(WARN); vidMsg.setVisibility(View.VISIBLE); log("stream: " + e.getMessage()); } });
            }
        }}.start();
    }

    void rawRequest(final String s) {
        if (!gms.isOpen()) { toast("Connect first"); return; }
        new Thread() { public void run() {
            try {
                String num = s, js = null;
                int sp = s.indexOf(' ');
                if (sp > 0) { num = s.substring(0, sp); js = s.substring(sp + 1).trim(); }
                int type = Integer.parseInt(num);
                Map<String, String> params = null; List<Map<String, String>> arr = null;
                if (js != null && js.startsWith("{")) {
                    org.json.JSONObject o = new org.json.JSONObject(js);
                    params = new java.util.LinkedHashMap<>();
                    java.util.Iterator<String> it = o.keys();
                    while (it.hasNext()) {
                        String k = it.next(); Object v = o.get(k);
                        if (v instanceof org.json.JSONArray) {
                            arr = new ArrayList<>();
                            org.json.JSONArray a = (org.json.JSONArray) v;
                            for (int i = 0; i < a.length(); i++) { org.json.JSONObject e = a.getJSONObject(i); Map<String, String> mm = new java.util.LinkedHashMap<>(); java.util.Iterator<String> ik = e.keys(); while (ik.hasNext()) { String kk = ik.next(); mm.put(kk, String.valueOf(e.get(kk))); } arr.add(mm); }
                        } else params.put(k, String.valueOf(v));
                    }
                }
                Gms.Reply r = gms.request(type, params, arr, 8000);
                onLog("→ " + type + "  status " + r.status + "  " + (r.body.length() > 1500 ? r.body.substring(0, 1500) + "…" : r.body));
            } catch (Exception e) { onLog("raw: " + e.getMessage()); }
        }}.start();
    }
}
