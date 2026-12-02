package com.hark.satfinder;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SAT>IP streaming as G-MScreen does it on ALi receivers: the app builds the tuning URL itself
 * from the channel and transponder records, then RTSP SETUP/PLAY on port 554; the receiver sends
 * MPEG-TS over RTP/UDP. This relays the TS to http://127.0.0.1:port/live.ts for the phone's player.
 */
public class SatIp {
    public interface Log { void log(String s); }

    /** Builds "?alisatid=..." from a channel record and the transponder list (request 24). */
    public static String query(Map<String, String> ch, List<Map<String, String>> tps) throws Exception {
        String sid = Gms.get(ch, "ServiceID", "ProgramId", "ServiceId");
        Map<String, String> tp = null;
        String tpIdx = Gms.get(ch, "TPIndex", "TpIndex");
        if (tpIdx.isEmpty() && sid.length() >= 9) tpIdx = String.valueOf(Integer.parseInt(sid.substring(4, 9)));
        for (Map<String, String> t : tps) if (n(Gms.get(t, "TPIndex", "TpIndex")) == n(tpIdx)) { tp = t; break; }
        if (tp == null) throw new Exception("transponder " + tpIdx + " not in the receiver's list");
        String apid = first(Gms.get(ch, "AudioArray"), "PID");
        if (apid.isEmpty()) apid = Gms.get(ch, "AudioPID", "APID");
        String vpid = z(Gms.get(ch, "VideoPID", "VPID")), ttx = z(Gms.get(ch, "TTXPID")), pmt = z(Gms.get(ch, "PMTPID", "PmtPID"));
        String pol = Gms.get(tp, "POL", "Pol");
        StringBuilder b = new StringBuilder("?");
        b.append("alisatid=").append(z(Gms.get(tp, "SatIndex"))).append('&');
        b.append("freq=").append(z(Gms.get(tp, "Freq"))).append('&');
        b.append("pol=").append("1".equals(pol) || "v".equalsIgnoreCase(pol) ? "v" : "h").append('&');
        b.append("msys=").append(n(Gms.get(ch, "ModulationSystem")) == 0 ? "dvbs" : "dvbs2").append('&');
        b.append("mtype=").append(n(Gms.get(ch, "ModulationType")) == 0 ? "qpsk" : "8psk").append('&');
        b.append("ro=").append(String.format(Locale.US, "%.2f", n(Gms.get(ch, "RollOff")) / 100.0)).append('&');
        b.append("plts=").append(n(Gms.get(ch, "PilotTones")) == 0 ? "off" : "on").append('&');
        b.append("sr=").append(z(Gms.get(tp, "SR"))).append('&');
        b.append("fec=").append(z(Gms.get(tp, "FEC"))).append('&');
        b.append("camode=").append(z(Gms.get(ch, "Scramble"))).append('&');
        b.append("vpid=").append(vpid).append('&');
        b.append("apid=").append(z(apid)).append('&');
        b.append("ttxpid=").append(ttx).append('&');
        b.append("subtpid=0&");
        b.append("pmt=").append(pmt).append('&');
        b.append("prognumber=").append(sid.length() >= 4 ? String.valueOf(n(sid.substring(sid.length() - 4))) : "0").append('&');
        b.append("pids=").append(vpid).append(',').append(z(apid)).append(',').append(ttx).append(",0,").append(pmt);
        return b.toString();
    }

    static int n(String s) { try { return Integer.parseInt(s.trim()); } catch (Exception e) { return 0; } }
    static String z(String s) { return s == null || s.isEmpty() || "null".equals(s) ? "0" : s; }
    static String first(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*\"?(\\d+)").matcher(json == null ? "" : json);
        return m.find() ? m.group(1) : "";
    }

    // ------------------------------------------------------------ session

    final String ip; final String q; final Log log;
    Socket rtsp; DatagramSocket udp; ServerSocket http;
    volatile boolean run; String session = "", streamId = ""; int cseq = 1;
    // live HLS made from the TS: the phone's MediaPlayer plays HLS reliably, raw TS over HTTP it doesn't
    final java.util.LinkedHashMap<Integer, byte[]> segs = new java.util.LinkedHashMap<>();
    java.io.ByteArrayOutputStream cur = new java.io.ByteArrayOutputStream(); long curStart; int seq;
    byte[] pat, pmt; int pmtPid = -1; final byte[] carry = new byte[188]; int carryLen;
    public volatile long bytes;

    public SatIp(String ip, String query, Log log) { this.ip = ip; this.q = query; this.log = log; }

    public String rtspUrl() { return "rtsp://" + ip + ":554/" + q; }

    /** Starts the session and returns the local http URL for the player. */
    public String start() throws Exception {
        run = true;
        udp = new DatagramSocket(0);
        udp.setReceiveBufferSize(2 * 1024 * 1024);
        int port = udp.getLocalPort();
        if (port % 2 == 1) { udp.close(); udp = new DatagramSocket(port + 1); udp.setReceiveBufferSize(2 * 1024 * 1024); port = udp.getLocalPort(); }
        rtsp = new Socket();
        rtsp.connect(new java.net.InetSocketAddress(ip, 554), 5000);
        rtsp.setSoTimeout(8000);
        String r = send("SETUP " + rtspUrl() + " RTSP/1.0\r\nTransport: RTP/AVP;unicast;client_port=" + port + "-" + (port + 1) + "\r\n");
        Matcher s = Pattern.compile("(?im)^Session:\\s*([^;\\r\\n]+)").matcher(r);
        if (!s.find()) throw new Exception("receiver refused the stream: " + r.split("\r\n")[0]);
        session = s.group(1).trim();
        Matcher id = Pattern.compile("(?im)^com\\.ses\\.streamID:\\s*(\\d+)").matcher(r);
        streamId = id.find() ? id.group(1) : "";
        String playUrl = "rtsp://" + ip + ":554/" + (streamId.isEmpty() ? q : "stream=" + streamId);
        r = send("PLAY " + playUrl + " RTSP/1.0\r\n");
        if (!r.startsWith("RTSP/1.0 200")) throw new Exception("PLAY: " + r.split("\r\n")[0]);
        final String ka = playUrl;
        http = new ServerSocket(0, 2, InetAddress.getByName("127.0.0.1"));
        new Thread("rtp") { public void run() { rtpLoop(); } }.start();
        new Thread("http") { public void run() { httpLoop(); } }.start();
        new Thread("rtsp-ka") { public void run() {
            while (run) {
                try { Thread.sleep(20000); } catch (InterruptedException e) { return; }
                if (!run) return;
                try { send("OPTIONS " + ka + " RTSP/1.0\r\n"); } catch (Exception e) { log.log("rtsp keepalive: " + e.getMessage()); }
            }
        }}.start();
        return "http://127.0.0.1:" + http.getLocalPort() + "/live.m3u8";
    }

    synchronized String send(String head) throws Exception {
        String msg = head + "CSeq: " + (cseq++) + "\r\n" + (session.isEmpty() ? "" : "Session: " + session + "\r\n") + "User-Agent: SatFinder\r\n\r\n";
        OutputStream o = rtsp.getOutputStream(); o.write(msg.getBytes("US-ASCII")); o.flush();
        InputStream in = rtsp.getInputStream();
        StringBuilder sb = new StringBuilder();
        int c, nl = 0;
        while ((c = in.read()) >= 0) {
            sb.append((char) c);
            if (c == '\n') { if (++nl == 2) break; } else if (c != '\r') nl = 0;
        }
        String r = sb.toString();
        Matcher cl = Pattern.compile("(?im)^Content-Length:\\s*(\\d+)").matcher(r);
        if (cl.find()) { int len = Integer.parseInt(cl.group(1)); for (int i = 0; i < len && in.read() >= 0; i++) { } }
        log.log("rtsp: " + head.split("\r\n")[0].split(" ")[0] + " → " + (r.isEmpty() ? "(nothing)" : r.split("\r\n")[0]));
        return r;
    }

    void rtpLoop() {
        byte[] buf = new byte[65536];
        DatagramPacket p = new DatagramPacket(buf, buf.length);
        boolean first = true;
        while (run) {
            try {
                udp.setSoTimeout(1000);
                udp.receive(p);
                int len = p.getLength();
                if (len < 12) continue;
                int off = 12 + 4 * (buf[0] & 0x0F);
                if ((buf[0] & 0x10) != 0 && len >= off + 4) off += 4 + 4 * (((buf[off + 2] & 255) << 8) | (buf[off + 3] & 255));
                if (off >= len) continue;
                if (first) { first = false; log.log("rtp: first packet, " + len + " bytes"); }
                byte[] ts = new byte[len - off];
                System.arraycopy(buf, off, ts, 0, ts.length);
                bytes += ts.length;
                feed(ts);
            } catch (java.net.SocketTimeoutException e) {
                if (first) log.log("rtp: no data yet (dish not locked, or a VPN blocks UDP)");
            } catch (Exception e) { if (run) log.log("rtp: " + e.getMessage()); return; }
        }
    }

    void feed(byte[] d) {
        int i = 0;
        if (carryLen > 0) {
            int need = 188 - carryLen, take = Math.min(need, d.length);
            System.arraycopy(d, 0, carry, carryLen, take); carryLen += take; i = take;
            if (carryLen < 188) return;
            packet(carry, 0); carryLen = 0;
        }
        while (i < d.length && d[i] != 0x47) i++;
        for (; i + 188 <= d.length; i += 188) packet(d, i);
        if (i < d.length) { carryLen = d.length - i; System.arraycopy(d, i, carry, 0, carryLen); }
    }

    void packet(byte[] d, int o) {
        if (d[o] != 0x47) return;
        int pid = ((d[o + 1] & 0x1F) << 8) | (d[o + 2] & 255);
        boolean start = (d[o + 1] & 0x40) != 0;
        if (pid == 0 && start) {
            pat = java.util.Arrays.copyOfRange(d, o, o + 188);
            int p = o + 4 + 1 + (d[o + 4] & 255); // pointer field
            // first program entry after the 8-byte section header
            for (int e = p + 8; e + 4 <= o + 188 - 4; e += 4) {
                int prog = ((d[e] & 255) << 8) | (d[e + 1] & 255);
                if (prog != 0) { pmtPid = ((d[e + 2] & 0x1F) << 8) | (d[e + 3] & 255); break; }
            }
        } else if (pid == pmtPid && start) pmt = java.util.Arrays.copyOfRange(d, o, o + 188);
        synchronized (segs) {
            long now = System.currentTimeMillis();
            if (cur.size() == 0) {
                curStart = now;
                if (pat != null) cur.write(pat, 0, 188);
                if (pmt != null) cur.write(pmt, 0, 188);
            }
            cur.write(d, o, 188);
            if (now - curStart >= 2000 && pat != null) {
                segs.put(seq++, cur.toByteArray());
                while (segs.size() > 8) segs.remove(segs.keySet().iterator().next());
                cur = new java.io.ByteArrayOutputStream(cur.size() + 4096);
                segs.notifyAll();
            }
        }
    }

    /** Waits until the first segments exist so the player starts with something to read. */
    public boolean waitReady(long ms) throws InterruptedException {
        long end = System.currentTimeMillis() + ms;
        synchronized (segs) { while (segs.size() < 2 && run && System.currentTimeMillis() < end) segs.wait(500); return segs.size() >= 2; }
    }

    void httpLoop() {
        while (run) {
            try {
                final Socket c = http.accept();
                new Thread("http-c") { public void run() { serve(c); } }.start();
            } catch (Exception e) { if (run) log.log("player link: " + e.getMessage()); }
        }
    }

    void serve(Socket c) {
        try {
            InputStream in = c.getInputStream();
            StringBuilder sb = new StringBuilder();
            int b, nl = 0; while ((b = in.read()) >= 0) { sb.append((char) b); if (b == '\n') { if (++nl == 2) break; } else if (b != '\r') nl = 0; }
            String path = sb.toString().split(" ").length > 1 ? sb.toString().split(" ")[1] : "/";
            byte[] body; String type;
            if (path.endsWith(".m3u8")) {
                StringBuilder m = new StringBuilder("#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-TARGETDURATION:4\n");
                synchronized (segs) {
                    int firstSeq = segs.isEmpty() ? seq : segs.keySet().iterator().next();
                    m.append("#EXT-X-MEDIA-SEQUENCE:").append(firstSeq).append('\n');
                    for (Integer k : segs.keySet()) m.append("#EXTINF:2.0,\nseg").append(k).append(".ts\n");
                }
                body = m.toString().getBytes("US-ASCII"); type = "application/vnd.apple.mpegurl";
            } else {
                Matcher mm = Pattern.compile("seg(\\d+)\\.ts").matcher(path);
                byte[] sg = null;
                if (mm.find()) synchronized (segs) { sg = segs.get(Integer.parseInt(mm.group(1))); }
                if (sg == null) { c.getOutputStream().write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".getBytes("US-ASCII")); c.close(); return; }
                body = sg; type = "video/mp2t";
            }
            OutputStream o = c.getOutputStream();
            o.write(("HTTP/1.1 200 OK\r\nContent-Type: " + type + "\r\nContent-Length: " + body.length + "\r\nCache-Control: no-cache\r\nConnection: close\r\n\r\n").getBytes("US-ASCII"));
            o.write(body); o.flush();
        } catch (Exception e) {
            if (run) log.log("player link: " + e.getMessage());
        } finally { try { c.close(); } catch (Exception ignored) { } }
    }

    public void stop() {
        if (!run) return;
        run = false;
        new Thread() { public void run() {
            try { if (rtsp != null && !session.isEmpty()) send("TEARDOWN rtsp://" + ip + ":554/" + (streamId.isEmpty() ? q : "stream=" + streamId) + " RTSP/1.0\r\n"); } catch (Exception ignored) { }
            try { if (rtsp != null) rtsp.close(); } catch (Exception ignored) { }
            try { if (udp != null) udp.close(); } catch (Exception ignored) { }
            try { if (http != null) http.close(); } catch (Exception ignored) { }
        }}.start();
    }
}
