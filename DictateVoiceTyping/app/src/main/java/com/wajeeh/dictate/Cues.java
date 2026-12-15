package com.wajeeh.dictate;

import android.content.Context;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;

/** Sound and / or vibration for each step, so you can feel which step the app is in. Chosen in Settings. */
final class Cues {

    static final int START = 0;   // the recording starts
    static final int SEND = 1;    // the voice is sent to the AI
    static final int DONE = 2;    // the text is written
    static final int ERROR = 3;   // something went wrong

    private static final Handler H = new Handler(Looper.getMainLooper());

    private Cues() { }

    static void play(final Context c, final int kind) {
        final int mode = Cfg.cuesMode(c);
        if (mode == 0) return;
        H.post(new Runnable() {
            @Override public void run() {
                if (mode == 2 || mode == 3) tone(kind);
                if (mode == 1 || mode == 3) vibrate(c, kind);
            }
        });
    }

    private static void tone(int kind) {
        try {
            final ToneGenerator tg = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70);
            int tone;
            int ms;
            switch (kind) {
                case START: tone = ToneGenerator.TONE_PROP_BEEP; ms = 120; break;
                case SEND: tone = ToneGenerator.TONE_PROP_PROMPT; ms = 150; break;
                case DONE: tone = ToneGenerator.TONE_PROP_ACK; ms = 200; break;
                default: tone = ToneGenerator.TONE_PROP_NACK; ms = 300; break;
            }
            tg.startTone(tone, ms);
            H.postDelayed(new Runnable() {
                @Override public void run() {
                    try { tg.release(); } catch (Exception e) { }
                }
            }, ms + 400);
        } catch (Exception e) { }
    }

    @SuppressWarnings("deprecation")
    private static void vibrate(Context c, int kind) {
        try {
            Vibrator v = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
            if (v == null || !v.hasVibrator()) return;
            long[] pat;
            switch (kind) {
                case START: pat = new long[]{0, 60}; break;
                case SEND: pat = new long[]{0, 35, 70, 35}; break;
                case DONE: pat = new long[]{0, 90}; break;
                default: pat = new long[]{0, 160, 90, 160}; break;
            }
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createWaveform(pat, -1));
            else v.vibrate(pat, -1);
        } catch (Exception e) { }
    }
}
