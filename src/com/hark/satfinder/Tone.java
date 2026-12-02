package com.hark.satfinder;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

/** Satfinder-style beeper: higher level = higher pitch and faster beeps. */
public class Tone {
    static final int SR = 22050;
    volatile float level = -1; // 0..1, <0 silent
    volatile boolean run;
    Thread t;

    public void set(float l) { level = l; }

    public synchronized void start() {
        if (run) return;
        run = true;
        t = new Thread() { public void run() { loop(); } };
        t.setDaemon(true); t.start();
    }

    public synchronized void stop() { run = false; level = -1; }

    void loop() {
        int min = AudioTrack.getMinBufferSize(SR, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        AudioTrack at = new AudioTrack(AudioManager.STREAM_MUSIC, SR, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(min, 4096), AudioTrack.MODE_STREAM);
        at.play();
        short[] buf = new short[SR / 50]; // 20 ms chunks
        double ph = 0; int pos = 0;
        try {
            while (run) {
                float l = level;
                if (l < 0) { java.util.Arrays.fill(buf, (short) 0); at.write(buf, 0, buf.length); pos = 0; continue; }
                l = Math.max(0, Math.min(1, l));
                double f = 280 + l * 1500;
                int period = (int) (SR * (0.55 - 0.47 * l)); // beep cycle
                int on = l > 0.97 ? period : period / 2;       // continuous tone when nearly perfect
                for (int i = 0; i < buf.length; i++) {
                    boolean sound = (pos % period) < on;
                    ph += 2 * Math.PI * f / SR;
                    if (ph > 2 * Math.PI) ph -= 2 * Math.PI;
                    buf[i] = sound ? (short) (Math.sin(ph) * 9000) : 0;
                    pos++;
                }
                at.write(buf, 0, buf.length);
            }
        } finally {
            try { at.stop(); } catch (Exception ignored) { }
            at.release();
        }
    }
}
