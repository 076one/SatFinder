package com.hark.satfinder;

import android.content.Context;
import android.net.wifi.WifiManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.zip.Inflater;

/**
 * Client for the "G-MScreen" LAN protocol spoken by many ALi / GX / HiSilicon / MStar receivers
 * (Mediastar, Starsat, Viark, GTMedia ...). TCP 20000 control, UDP 25860 discovery.
 * Based on public reverse-engineering notes (gabonator, jorgediez/ha-viark).
 */
public class Gms {
    public static final int PORT = 20000, DISCOVERY = 25860;

    public static class Box {
        public String ip, model = "", serial = "", sw = ""; public int platform, flags;
        public boolean json() { return (flags & 0x40) != 0; }
        public boolean busy() { return (flags & 0x01) != 0; }
        public String label() { return (model.isEmpty() ? "Receiver" : model) + "  ·  " + ip; }
    }

    public volatile int session;
    public static class Reply { public int type, status; public String body = ""; public byte[] bin = new byte[0]; public byte[] raw = new byte[0]; }

    public interface Events { void onNotify(int type); void onClosed(String why); void onLog(String line); }

    /** Decodes the 108-byte identity block (reversed, XOR 0x5B). Returns null when the magic doesn't match. */
    public static Box decodeIdentity(byte[] raw, int len, String fallbackIp) {
        if (len < 85) return null;
        byte[] p = new byte[len];
        for (int i = 0; i < len; i++) p[i] = (byte) (raw[len - 1 - i] ^ 0x5B);
        if (!new String(p, 0, 12).equals("39WwijOog54a")) {
            // some firmwares may send it plain
            if (!new String(raw, 0, 12).equals("39WwijOog54a")) return null;
            System.arraycopy(raw, 0, p, 0, len);
        }
        Box b = new Box();
        int s1 = ((p[12] & 255) << 16) | ((p[13] & 255) << 8) | (p[14] & 255);
        int s2 = ((p[15] & 255) << 16) | ((p[16] & 255) << 8) | (p[17] & 255);
        b.serial = String.format(Locale.US, "%06d%06d", s1, s2);
        int e = 20; while (e < 52 && p[e] != 0) e++;
        b.model = new String(p, 20, e - 20).trim();
        String ip = (p[71] & 255) + "." + (p[70] & 255) + "." + (p[69] & 255) + "." + (p[68] & 255);
        b.ip = ip.startsWith("0.") ? fallbackIp : ip;
        b.platform = p[72] & 255;
        b.sw = ((p[73] & 255) << 8 | (p[74] & 255)) + "";
        b.flags = p[84] & 255;
        return b;
    }

    /** Listens for receiver broadcasts for a few seconds. */
    public static List<Box> discover(Context c, int ms) {
        List<Box> out = new ArrayList<>();
        WifiManager wm = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        WifiManager.MulticastLock lock = null;
        DatagramSocket ds = null;
        try {
            if (wm != null) { lock = wm.createMulticastLock("satfinder"); lock.setReferenceCounted(false); lock.acquire(); }
            ds = new DatagramSocket(null);
            ds.setReuseAddress(true); ds.setBroadcast(true);
            ds.bind(new InetSocketAddress(DISCOVERY));
            long end = System.currentTimeMillis() + ms;
            byte[] buf = new byte[2048];
            while (System.currentTimeMillis() < end) {
                ds.setSoTimeout((int) Math.max(50, end - System.currentTimeMillis()));
                DatagramPacket pk = new DatagramPacket(buf, buf.length);
                try { ds.receive(pk); } catch (java.net.SocketTimeoutException t) { break; }
                Box b = decodeIdentity(pk.getData(), pk.getLength(), pk.getAddress().getHostAddress());
                if (b == null) continue;
                boolean dup = false;
                for (Box o : out) if (o.ip.equals(b.ip)) dup = true;
                if (!dup) out.add(b);
            }
        } catch (Exception ignored) {
        } finally {
            if (ds != null) ds.close();
            if (lock != null && lock.isHeld()) lock.release();
        }
        return out;
    }

    /** Phone's own IPv4 on Wi-Fi, or null. */
    public static String phoneIp(Context c) {
        try {
            WifiManager wm = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            int ip = wm.getConnectionInfo().getIpAddress();
            if (ip != 0) return (ip & 255) + "." + (ip >> 8 & 255) + "." + (ip >> 16 & 255) + "." + (ip >> 24 & 255);
        } catch (Exception ignored) { }
        try {
            java.util.Enumeration<java.net.NetworkInterface> en = java.net.NetworkInterface.getNetworkInterfaces();
            while (en.hasMoreElements()) {
                java.net.NetworkInterface ni = en.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                java.util.Enumeration<java.net.InetAddress> as = ni.getInetAddresses();
                while (as.hasMoreElements()) {
                    java.net.InetAddress a = as.nextElement();
                    if (a instanceof java.net.Inet4Address && a.isSiteLocalAddress()) return a.getHostAddress();
                }
            }
        } catch (Exception ignored) { }
        return null;
    }

    /** True when a VPN (v2ray, proxy app, ...) is active and would swallow LAN traffic. */
    public static boolean vpnOn(Context c) {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            for (android.net.Network n : cm.getAllNetworks()) {
                android.net.NetworkCapabilities nc = cm.getNetworkCapabilities(n);
                if (nc != null && nc.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN)) return true;
            }
        } catch (Exception ignored) { }
        return false;
    }

    /** Tries TCP 20000 on every address of the phone's /24 network. Returns IPs that accept. */
    public static List<String> sweep(Context c) {
        final List<String> out = new ArrayList<>();
        String me = phoneIp(c);
        if (me == null) return out;
        final String base = me.substring(0, me.lastIndexOf('.') + 1);
        java.util.concurrent.ExecutorService ex = java.util.concurrent.Executors.newFixedThreadPool(48);
        for (int i = 1; i < 255; i++) {
            final String ip = base + i;
            if (ip.equals(me)) continue;
            ex.submit(new Runnable() { public void run() {
                Socket s = new Socket();
                try { s.connect(new InetSocketAddress(ip, PORT), 700); synchronized (out) { out.add(ip); } }
                catch (Exception ignored) { }
                finally { try { s.close(); } catch (Exception ignored) { } }
            }});
        }
        ex.shutdown();
        try { ex.awaitTermination(15, TimeUnit.SECONDS); } catch (InterruptedException ignored) { }
        return out;
    }

    Socket sock; InputStream in; OutputStream out;
    public Box box; volatile boolean open;
    final Map<Integer, BlockingQueue<Reply>> waiting = new HashMap<>();
    final Object wlock = new Object();
    Events ev;

    public int port = PORT;
    public Gms(Events ev) { this.ev = ev; }

    public boolean isOpen() { return open; }

    public Box connect(String ip) throws Exception {
        close();
        Socket s = new Socket();
        s.connect(new InetSocketAddress(ip, port), 5000);
        s.setSoTimeout(8000); s.setTcpNoDelay(true);
        sock = s; in = s.getInputStream(); out = s.getOutputStream();
        String uuid = UUID.randomUUID().toString();
        send("<?xml version='1.0' encoding='UTF-8' standalone='yes' ?><Command request=\"998\"><data>Sat Finder</data><uuid>" + uuid + "</uuid></Command>");
        byte[] id = new byte[108];
        DataInputStream di = new DataInputStream(in);
        di.readFully(id, 0, 4);
        if (id[0] == 'G' && id[1] == 'C' && id[2] == 'D' && id[3] == 'H') {
            // header-framed login answer
            byte[] h = new byte[12]; di.readFully(h);
            int len = le(h, 0), st = le(h, 8);
            byte[] body = new byte[len]; di.readFully(body);
            if (st == 9) throw new Exception("Receiver wants a password (status 9)");
            Box b = decodeIdentity(body, len, ip);
            box = b != null ? b : blank(ip);
        } else {
            di.readFully(id, 4, 104);
            Box b = decodeIdentity(id, 108, ip);
            if (b == null) throw new Exception("This doesn't look like a G-MScreen receiver");
            box = b;
        }
        if (box.ip == null || box.ip.isEmpty()) box.ip = ip;
        session++;
        log("Connected: " + box.model + " platform " + box.platform + " flags 0x" + Integer.toHexString(box.flags) + (box.json() ? " JSON" : " XML"));
        if (box.busy()) log("Receiver reports no free client slot; close G-MScreen on other phones if it stops answering.");
        s.setSoTimeout(0);
        open = true;
        Thread r = new Thread() { public void run() { readLoop(); } };
        r.setDaemon(true); r.start();
        Thread k = new Thread() { public void run() {
            while (open) {
                try { Thread.sleep(10000); } catch (InterruptedException e) { return; }
                if (open) try { fire(26, null); } catch (Exception ignored) { }
            }
        }};
        k.setDaemon(true); k.start();
        return box;
    }

    static Box blank(String ip) { Box b = new Box(); b.ip = ip; b.flags = 0x40; return b; }

    static int le(byte[] b, int o) { return (b[o] & 255) | (b[o + 1] & 255) << 8 | (b[o + 2] & 255) << 16 | (b[o + 3] & 255) << 24; }

    void log(String s) { if (ev != null) ev.onLog(s); }

    synchronized void send(String body) throws Exception {
        byte[] b = body.getBytes("UTF-8");
        String head = "Start" + String.format(Locale.US, "%07d", b.length) + "End";
        out.write(head.getBytes("UTF-8")); out.write(b); out.flush();
    }

    void readLoop() {
        String why = "Connection closed";
        try {
            DataInputStream di = new DataInputStream(in);
            byte[] h = new byte[16];
            while (open) {
                di.readFully(h);
                int skipped = 0;
                while (!(h[0] == 'G' && h[1] == 'C' && h[2] == 'D' && h[3] == 'H')) {
                    // resync one byte at a time (reading whole 16-byte blocks never realigns)
                    System.arraycopy(h, 1, h, 0, 15); h[15] = (byte) di.readUnsignedByte(); skipped++;
                }
                if (skipped > 0) log("resynced after " + skipped + " stray bytes");
                int len = le(h, 4), type = le(h, 8), st = le(h, 12);
                if (len < 0 || len > 20 * 1024 * 1024) throw new Exception("bad length " + len);
                byte[] body = new byte[len]; di.readFully(body);
                Reply r = new Reply(); r.type = type; r.status = st; r.body = decode(body); r.bin = body; r.raw = inflate(body);
                if (type >= 2000 && type < 3000) { if (ev != null) ev.onNotify(type); continue; }
                BlockingQueue<Reply> q;
                synchronized (wlock) { q = waiting.get(type); }
                if (q != null) q.offer(r);
            }
        } catch (Exception e) {
            if (open) why = e.getMessage() == null ? e.toString() : e.getMessage();
        }
        boolean was = open;
        close();
        if (was && ev != null) ev.onClosed(why);
    }

    /** zlib-inflated bytes when the body is compressed, else the body itself. */
    static byte[] inflate(byte[] b) {
        if (b.length > 2 && (b[0] & 255) == 0x78) {
            try {
                Inflater inf = new Inflater(); inf.setInput(b);
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[65536];
                while (!inf.finished()) { int n = inf.inflate(buf); if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break; bo.write(buf, 0, n); }
                boolean ok = inf.finished(); inf.end();
                if (ok) return bo.toByteArray();
            } catch (Exception ignored) { }
        }
        return b;
    }

    static String decode(byte[] b) {
        if (b.length == 0) return "";
        if (b.length > 2 && (b[0] & 255) == 0x78) {
            try {
                Inflater inf = new Inflater();
                inf.setInput(b);
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[65536];
                while (!inf.finished()) {
                    int n = inf.inflate(buf);
                    if (n == 0) { if (inf.needsInput() || inf.needsDictionary()) break; }
                    bo.write(buf, 0, n);
                }
                inf.end();
                return bo.toString("UTF-8");
            } catch (Exception ignored) { }
        }
        try { return new String(b, "UTF-8"); } catch (Exception e) { return ""; }
    }

    String build(int type, Map<String, String> params, List<Map<String, String>> array) {
        if (box == null || box.json()) {
            try {
                JSONObject j = new JSONObject();
                j.put("request", String.valueOf(type));
                if (params != null) for (Map.Entry<String, String> e : params.entrySet()) j.put(e.getKey(), e.getValue());
                if (array != null) {
                    JSONArray a = new JSONArray();
                    for (Map<String, String> m : array) { JSONObject o = new JSONObject(); for (Map.Entry<String, String> e : m.entrySet()) o.put(e.getKey(), e.getValue()); a.put(o); }
                    j.put("array", a);
                }
                return j.toString();
            } catch (Exception e) { return "{\"request\":\"" + type + "\"}"; }
        }
        StringBuilder sb = new StringBuilder("<?xml version='1.0' encoding='UTF-8' standalone='yes' ?><Command request=\"" + type + "\"");
        if ((params == null || params.isEmpty()) && (array == null || array.isEmpty())) return sb.append(" />").toString();
        sb.append('>');
        if (params != null) for (Map.Entry<String, String> e : params.entrySet()) sb.append('<').append(e.getKey()).append('>').append(esc(e.getValue())).append("</").append(e.getKey()).append('>');
        if (array != null) for (Map<String, String> m : array) {
            sb.append("<parm>");
            for (Map.Entry<String, String> e : m.entrySet()) sb.append('<').append(e.getKey()).append('>').append(esc(e.getValue())).append("</").append(e.getKey()).append('>');
            sb.append("</parm>");
        }
        return sb.append("</Command>").toString();
    }

    static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }

    void fire(int type, Map<String, String> params) throws Exception { send(build(type, params, null)); }

    /** Many requests of one type, several in flight at once; replies come back in order. */
    public List<Reply> requestMany(int type, List<List<Map<String, String>>> arrays, int window, long timeoutMs) throws Exception {
        if (!open) throw new Exception("Not connected");
        BlockingQueue<Reply> q = new java.util.concurrent.LinkedBlockingQueue<>();
        synchronized (wlock) { waiting.put(type, q); }
        List<Reply> res = new ArrayList<>();
        try {
            int n = arrays.size(), sent = 0;
            while (res.size() < n) {
                while (sent < n && sent - res.size() < window) { send(build(type, null, arrays.get(sent))); sent++; }
                Reply r = q.poll(timeoutMs, TimeUnit.MILLISECONDS);
                if (r == null) throw new Exception("No answer to request " + type + " (" + res.size() + "/" + n + ")");
                res.add(r);
            }
            return res;
        } finally {
            synchronized (wlock) { if (waiting.get(type) == q) waiting.remove(type); }
        }
    }

    public Reply request(int type, Map<String, String> params, List<Map<String, String>> array, long timeoutMs) throws Exception {
        if (!open) throw new Exception("Not connected");
        BlockingQueue<Reply> q = new ArrayBlockingQueue<>(4);
        synchronized (wlock) { waiting.put(type, q); }
        try {
            String body = build(type, params, array);
            send(body);
            Reply r = q.poll(timeoutMs, TimeUnit.MILLISECONDS);
            if (r == null) throw new Exception("No answer to request " + type);
            return r;
        } finally {
            synchronized (wlock) { if (waiting.get(type) == q) waiting.remove(type); }
        }
    }

    public Reply request(int type) throws Exception { return request(type, null, null, 6000); }

    public static Map<String, String> map(String... kv) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(kv[i], kv[i + 1]);
        return m;
    }

    public void close() {
        open = false;
        try { if (sock != null) sock.close(); } catch (Exception ignored) { }
        sock = null;
    }

    // ---------- parsing helpers (JSON or simple XML) ----------

    /** Returns a list of flat records from a JSON array/object or XML body. */
    public static List<Map<String, String>> records(String body) {
        List<Map<String, String>> out = new ArrayList<>();
        String t = body == null ? "" : body.trim();
        try {
            if (t.startsWith("[")) {
                JSONArray a = new JSONArray(t);
                for (int i = 0; i < a.length(); i++) { Object o = a.get(i); if (o instanceof JSONObject) out.add(flat((JSONObject) o)); }
                return out;
            }
            if (t.startsWith("{")) { out.add(flat(new JSONObject(t))); return out; }
        } catch (Exception ignored) { }
        if (t.startsWith("<")) {
            // naive XML: each element with only leaf children becomes a record
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("<(\\w+)>([^<]*)</\\1>").matcher(t);
            Map<String, String> cur = new LinkedHashMap<>();
            while (m.find()) {
                if (cur.containsKey(m.group(1))) { out.add(cur); cur = new LinkedHashMap<>(); }
                cur.put(m.group(1), m.group(2));
            }
            if (!cur.isEmpty()) out.add(cur);
        }
        return out;
    }

    static Map<String, String> flat(JSONObject o) {
        Map<String, String> m = new LinkedHashMap<>();
        java.util.Iterator<String> it = o.keys();
        while (it.hasNext()) { String k = it.next(); m.put(k, String.valueOf(o.opt(k))); }
        return m;
    }

    public static String get(Map<String, String> m, String... keys) {
        for (String k : keys) for (Map.Entry<String, String> e : m.entrySet()) if (e.getKey().equalsIgnoreCase(k)) return e.getValue();
        return "";
    }

    /** Finds a number in any field whose name contains one of the words. -1 if none. */
    public static double num(Map<String, String> m, String... words) {
        for (String w : words) for (Map.Entry<String, String> e : m.entrySet()) {
            if (e.getKey().toLowerCase(Locale.US).contains(w)) {
                try { return Double.parseDouble(e.getValue().replaceAll("[^0-9.\\-]", "")); } catch (Exception ignored) { }
            }
        }
        return -1;
    }
}
