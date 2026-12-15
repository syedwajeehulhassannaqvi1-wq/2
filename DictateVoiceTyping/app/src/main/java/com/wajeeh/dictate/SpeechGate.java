package com.wajeeh.dictate;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;

/**
 * Keeps only the human voice of a recording and throws away noise (fan, traffic, wind, a click).
 *
 * How it decides (all on the phone, nothing is sent anywhere):
 *  1. a high pass filter removes the low rumble (engines, fans, wind) below about 150 Hz;
 *  2. the sound is cut in 20 ms pieces; the noise level of the place is learned by itself and follows the place
 *     (a road is louder than a room);
 *  3. a stretch of half a second counts as speech only when it is clearly louder than the noise of the place,
 *     its loudness goes up and down like syllables (a fan or an engine stays almost the same), and its sound is
 *     neither a low rumble nor a hiss;
 *  4. only the speech stretches (with a little extra before and after) are kept and sent to the AI.
 */
final class SpeechGate {

    static final int RATE = 16000;
    private static final int FRAME = 320;          // 20 ms
    private static final int WIN = 25;             // 0.5 s
    private static final float HP = 0.944f;        // high pass about 150 Hz at 16 kHz

    private final ArrayList<short[]> frames = new ArrayList<>();
    private final ArrayList<Boolean> flags = new ArrayList<>();     // true: the half second ending here is speech
    private final float[] rmsWin = new float[WIN];
    private final float[] zcrWin = new float[WIN];
    private final short[] cur = new short[FRAME];
    private int curN = 0;
    private float floor = 100f;
    private float hpIn = 0f, hpOut = 0f;
    private int flagged = 0;
    private boolean inSpeech = false;

    /** Gives 16 bit little endian sound. Returns true when the newest sound looks like human speech. */
    boolean feed(byte[] buf, int n) {
        boolean speech = false;
        for (int i = 0; i + 1 < n; i += 2) {
            float x = (short) ((buf[i] & 0xff) | (buf[i + 1] << 8));
            float y = HP * (hpOut + x - hpIn);
            hpIn = x;
            hpOut = y;
            if (y > 32767f) y = 32767f;
            if (y < -32768f) y = -32768f;
            cur[curN++] = (short) y;
            if (curN == FRAME) {
                if (endFrame()) speech = true;
                curN = 0;
            }
        }
        return speech;
    }

    private boolean endFrame() {
        short[] f = cur.clone();
        long sum = 0;
        int zc = 0;
        for (int i = 0; i < FRAME; i++) {
            sum += (long) f[i] * f[i];
            if (i > 0 && ((f[i] >= 0) != (f[i - 1] >= 0))) zc++;
        }
        float rms = (float) Math.sqrt(sum / (double) FRAME);
        float zcr = zc / (float) FRAME;
        int idx = frames.size();
        frames.add(f);
        rmsWin[idx % WIN] = rms;
        zcrWin[idx % WIN] = zcr;
        // The noise level of the place is the QUIET level: it goes down quickly and goes up only very slowly, and not at all
        // while speech is heard. (It used to follow the loudness of the voice, so a person who started to speak at
        // once made the noise level so high that no speech was ever found and nothing was sent to the AI.)
        if (rms < floor) floor += (rms - floor) * 0.25f;
        else if (!inSpeech) floor += (rms - floor) * 0.003f;
        floor = Math.max(30f, Math.min(3000f, floor));
        boolean speech = false;
        if (idx + 1 >= WIN) {
            float mean = 0f, zmean = 0f;
            for (int k = 0; k < WIN; k++) {
                mean += rmsWin[k];
                zmean += zcrWin[k];
            }
            mean /= WIN;
            zmean /= WIN;
            float var = 0f;
            for (int k = 0; k < WIN; k++) {
                float d = rmsWin[k] - mean;
                var += d * d;
            }
            var /= WIN;
            float cv = mean > 1f ? (float) Math.sqrt(var) / mean : 0f;
            speech = mean > Math.max(floor * 1.8f, 40f) && cv > 0.20f && zmean > 0.02f && zmean < 0.32f;
        }
        inSpeech = speech;
        flags.add(speech);
        if (speech) flagged++;
        return speech;
    }

    /** The sound of the speech parts only (16 bit, 16 kHz, mono), or null when there was no human speech. */
    byte[] speechPcm() {
        int n = frames.size();
        if (flagged < 8 || n == 0) return null;
        boolean[] keep = new boolean[n];
        for (int i = 0; i < n; i++) {
            if (flags.get(i)) {
                int from = Math.max(0, i - WIN + 1 - 10);       // the whole half second and a little before it
                int to = Math.min(n - 1, i + 20);               // and a little after it
                for (int k = from; k <= to; k++) keep[k] = true;
            }
        }
        // short pauses between the words stay inside the sound
        int last = -1;
        for (int i = 0; i < n; i++) {
            if (keep[i]) {
                if (last >= 0 && i - last > 1 && i - last < 50) for (int k = last + 1; k < i; k++) keep[k] = true;
                last = i;
            }
        }
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        for (int i = 0; i < n; i++) {
            if (!keep[i]) continue;
            short[] f = frames.get(i);
            for (int k = 0; k < f.length; k++) {
                bo.write(f[k] & 0xff);
                bo.write((f[k] >> 8) & 0xff);
            }
        }
        return bo.size() == 0 ? null : bo.toByteArray();
    }
}
