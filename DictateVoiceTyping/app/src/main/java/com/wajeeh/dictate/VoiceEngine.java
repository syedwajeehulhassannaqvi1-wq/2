package com.wajeeh.dictate;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import java.util.ArrayList;

/**
 * Listening, ported from the Lua plugin: stops by itself after the silence time (1 to 30 seconds),
 * and if the speech engine gives up early because nothing was said, listening starts again
 * until the silence time has passed. Must be used on the main thread.
 */
final class VoiceEngine {

    interface Callback {
        void onText(String withPunct, String raw);
        /** code 0 = nothing was said, otherwise the SpeechRecognizer error code */
        void onFail(int code);
        void onWarning(String warning);
    }

    private static final class S {
        boolean done, speech, stopping, ready;
        long last;
        SpeechRecognizer rec;
        Modes.Mode mode;
        Callback cb;
        long silenceMs;
    }

    private final Context ctx;
    private final Handler h = new Handler(Looper.getMainLooper());
    private S cur;

    VoiceEngine(Context c) {
        ctx = c;
    }

    private static long now() {
        return System.currentTimeMillis();
    }

    boolean isListening() {
        return cur != null && !cur.done;
    }

    void start(Modes.Mode m, Callback cb) {
        cancel();
        String w = null;
        try { w = Dict.ensure(ctx, m); } catch (Exception e) { }
        if (w != null) cb.onWarning(w);
        final S st = new S();
        st.mode = m;
        st.cb = cb;
        st.silenceMs = Cfg.silence(ctx) * 1000L;
        st.last = now();
        cur = st;
        begin(st);
        h.postDelayed(new Runnable() {
            @Override public void run() { tick(st, this); }
        }, 250);
    }

    /** The user pressed Stop Recording: the engine answers with the text so far. */
    void stop() {
        final S st = cur;
        if (st == null || st.done) return;
        st.stopping = true;
        stopEngine(st);
    }

    void cancel() {
        S st = cur;
        cur = null;
        if (st != null) {
            st.done = true;
            destroy(st.rec);
            st.rec = null;
        }
    }

    private void destroy(final SpeechRecognizer r) {
        if (r == null) return;
        h.post(new Runnable() {
            @Override public void run() {
                try { r.destroy(); } catch (Exception e) { }
            }
        });
    }

    private void stopEngine(final S st) {
        SpeechRecognizer r = st.rec;
        if (r != null) {
            try { r.stopListening(); } catch (Exception e) { }
            h.postDelayed(new Runnable() {
                @Override public void run() {
                    if (!st.done) {
                        st.done = true;
                        destroy(st.rec);
                        st.rec = null;
                        fail(st, 0);
                    }
                }
            }, 4000);
        } else {
            st.done = true;
            fail(st, 0);
        }
    }

    private void fail(S st, int code) {
        if (cur == st) cur = null;
        try { st.cb.onFail(code); } catch (Exception e) { }
    }

    // watches the silence time
    private void tick(final S st, Runnable self) {
        if (st.done) return;
        if (!st.stopping && (now() - st.last) >= st.silenceMs) {
            st.stopping = true;
            stopEngine(st);
            return;
        }
        h.postDelayed(self, 250);
    }

    // the engine ended without any text: listen again while the silence time is not over
    private void retryOrEnd(final S st) {
        destroy(st.rec);
        st.rec = null;
        if (st.done) return;
        if (st.speech || st.stopping || (now() - st.last) >= st.silenceMs) {
            st.done = true;
            fail(st, 0);
            return;
        }
        h.postDelayed(new Runnable() {
            @Override public void run() { begin(st); }
        }, 150);
    }

    private void begin(final S st) {
        if (st.done) return;
        if (st.stopping) {
            st.done = true;
            return;
        }
        final SpeechRecognizer sr;
        try {
            sr = SpeechRecognizer.createSpeechRecognizer(ctx);
        } catch (Exception e) {
            st.done = true;
            fail(st, 5);
            return;
        }
        st.rec = sr;
        sr.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle params) {
                if (st.rec != sr) return;
                if (!st.ready) {
                    st.ready = true;
                    st.last = now();
                }
            }
            @Override public void onBeginningOfSpeech() {
                if (st.rec != sr) return;
                st.speech = true;
                st.last = now();
            }
            @Override public void onRmsChanged(float rms) {
                if (st.rec != sr || !st.speech) return;
                if (rms > 3) st.last = now();
            }
            @Override public void onBufferReceived(byte[] buffer) { }
            @Override public void onEndOfSpeech() { }
            @Override public void onPartialResults(Bundle partialResults) { }
            @Override public void onEvent(int eventType, Bundle params) { }
            @Override public void onResults(Bundle results) {
                if (st.done || st.rec != sr) return;
                ArrayList<String> r = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (r != null && r.size() > 0) {
                    st.done = true;
                    String heard = r.get(0);
                    Cfg.setLastHeard(ctx, heard);
                    String fin = heard;
                    try {
                        Dict.ensure(ctx, st.mode);
                        String res = Dict.apply(heard);
                        if (res != null && !res.isEmpty()) fin = res;
                    } catch (Exception e) { }
                    st.rec = null;
                    destroy(sr);
                    if (cur == st) cur = null;
                    try { st.cb.onText(fin + Cfg.punct(ctx, st.mode), fin); } catch (Exception e) { }
                } else {
                    retryOrEnd(st);
                }
            }
            @Override public void onError(int err) {
                if (st.done || st.rec != sr) return;
                // 6 = no speech heard, 7 = nothing recognised
                if (err == SpeechRecognizer.ERROR_SPEECH_TIMEOUT || err == SpeechRecognizer.ERROR_NO_MATCH) {
                    retryOrEnd(st);
                } else {
                    st.done = true;
                    destroy(sr);
                    st.rec = null;
                    fail(st, err);
                }
            }
        });

        Intent in = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        in.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        in.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Cfg.code(ctx, st.mode));
        in.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.getPackageName());
        // ask the speech engine to wait for the silence time too (some engines ignore this)
        in.putExtra("android.speech.extra.SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS", st.silenceMs);
        in.putExtra("android.speech.extra.SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS", st.silenceMs);
        try {
            sr.startListening(in);
        } catch (Exception e) {
            st.done = true;
            fail(st, 5);
        }
    }

    static String errorText(int code) {
        switch (code) {
            case 0: return "No speech heard";
            case 9: return "Microphone permission is missing";
            case 1:
            case 2: return "Network error. Speech recognition for this language may need internet";
            case 3: return "Audio error";
            case 5: return "The speech recognizer could not start";
            case 8: return "The speech recognizer is busy, try again";
            case 12:
            case 13: return "This language is not supported by the speech engine";
            default: return "Speech recognition error " + code;
        }
    }
}
