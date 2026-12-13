package com.wajeeh.dictate;

import android.Manifest;
import android.accessibilityservice.AccessibilityService;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.Button;
import android.widget.LinearLayout;

import java.util.List;

/**
 * Shows the Dictate button (and Stop Recording while listening) on the right side of the screen,
 * above the keyboard when it is open. Words are corrected from the TXT dictionary of the chosen
 * language and typed into the focused edit box.
 */
public class DictateService extends AccessibilityService {

    static DictateService instance;

    private WindowManager wm;
    private LinearLayout box;
    private Button dictateBtn, stopBtn;
    private WindowManager.LayoutParams lp;
    private boolean added = false;
    private int lastY = Integer.MIN_VALUE;
    private final Handler h = new Handler(Looper.getMainLooper());
    private VoiceEngine engine;
    private boolean listening = false;
    private float dp = 1f;

    private final Runnable updater = new Runnable() {
        @Override public void run() { updateOverlay(); }
    };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        dp = getResources().getDisplayMetrics().density;
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        engine = new VoiceEngine(this);
        Dict.ensureDefaults(this);
        buildOverlay();
        scheduleUpdate();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        scheduleUpdate();
    }

    @Override
    public void onInterrupt() { }

    @Override
    public boolean onUnbind(Intent intent) {
        teardown();
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        teardown();
        super.onDestroy();
    }

    private void teardown() {
        h.removeCallbacks(updater);
        try { if (engine != null) engine.cancel(); } catch (Exception e) { }
        listening = false;
        hideOverlay();
        instance = null;
    }

    private void scheduleUpdate() {
        h.removeCallbacks(updater);
        h.postDelayed(updater, 120);
    }

    // ================== Overlay ==================
    private Button makeButton(String label, int color, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setContentDescription(label);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTextColor(Color.WHITE);
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(24 * dp);
        b.setBackground(g);
        b.setMinHeight((int) (48 * dp));
        b.setMinimumHeight((int) (48 * dp));
        b.setOnClickListener(l);
        return b;
    }

    private void buildOverlay() {
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        dictateBtn = makeButton("Dictate", Color.parseColor("#1565C0"), new View.OnClickListener() {
            @Override public void onClick(View v) { onDictate(); }
        });
        stopBtn = makeButton("Stop Recording", Color.parseColor("#C62828"), new View.OnClickListener() {
            @Override public void onClick(View v) { onStop(); }
        });
        stopBtn.setVisibility(View.GONE);
        box.addView(stopBtn);
        box.addView(dictateBtn);
        lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.END;
        lp.x = (int) (8 * dp);
        lp.setTitle("Dictate");
    }

    private int[] screenSize() {
        DisplayMetrics dm = new DisplayMetrics();
        try {
            DisplayManager dmg = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
            Display d = dmg.getDisplay(Display.DEFAULT_DISPLAY);
            d.getRealMetrics(dm);
        } catch (Exception e) {
            dm = getResources().getDisplayMetrics();
        }
        return new int[]{dm.widthPixels, dm.heightPixels};
    }

    /** The keyboard window, or null when no keyboard is open. */
    private Rect keyboardBounds() {
        try {
            List<AccessibilityWindowInfo> ws = getWindows();
            if (ws == null) return null;
            for (AccessibilityWindowInfo w : ws) {
                if (w.getType() == AccessibilityWindowInfo.TYPE_INPUT_METHOD) {
                    Rect r = new Rect();
                    w.getBoundsInScreen(r);
                    if (r.height() > 0) return r;
                }
            }
        } catch (Exception e) { }
        return null;
    }

    private static boolean isEditable(AccessibilityNodeInfo n) {
        if (n == null) return false;
        try { if (n.isEditable()) return true; } catch (Exception e) { }
        try {
            CharSequence cn = n.getClassName();
            if (cn != null && cn.toString().contains("EditText")) return true;
        } catch (Exception e) { }
        return false;
    }

    /** The focused edit box, only if it is really an editable field. */
    private AccessibilityNodeInfo findFocusedEdit() {
        try {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root != null) {
                AccessibilityNodeInfo f = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
                if (isEditable(f)) return f;
            }
            List<AccessibilityWindowInfo> ws = getWindows();
            if (ws != null) {
                for (AccessibilityWindowInfo w : ws) {
                    if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
                    AccessibilityNodeInfo r = w.getRoot();
                    if (r == null) continue;
                    AccessibilityNodeInfo f = r.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
                    if (isEditable(f)) return f;
                }
            }
        } catch (Exception e) { }
        return null;
    }

    private void updateOverlay() {
        try {
            boolean always = Cfg.showAlways(this);
            Rect kb = keyboardBounds();
            boolean show = always || listening || kb != null || findFocusedEdit() != null;
            if (!show) {
                hideOverlay();
                return;
            }
            showOverlay(kb);
        } catch (Exception e) { }
    }

    private void showOverlay(Rect kb) {
        int[] wh = screenSize();
        box.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int bh = box.getMeasuredHeight();
        int y;
        if (kb != null) {
            y = kb.top - bh - (int) (Cfg.kbGap(this) * dp);
        } else {
            y = wh[1] - bh - (int) (Cfg.bottomOffset(this) * dp);
        }
        if (y < 0) y = 0;
        try {
            if (!added) {
                lp.y = y;
                lastY = y;
                wm.addView(box, lp);
                added = true;
            } else if (y != lastY) {
                lp.y = y;
                lastY = y;
                wm.updateViewLayout(box, lp);
            }
        } catch (Exception e) { }
    }

    private void hideOverlay() {
        if (added) {
            try { wm.removeView(box); } catch (Exception e) { }
            added = false;
            lastY = Integer.MIN_VALUE;
        }
    }

    private void announce(String msg) {
        try {
            if (box != null && added) box.announceForAccessibility(msg);
        } catch (Exception e) { }
    }

    private void setListening(boolean on) {
        listening = on;
        stopBtn.setVisibility(on ? View.VISIBLE : View.GONE);
        lastY = Integer.MIN_VALUE;
        scheduleUpdate();
    }

    // ================== Dictate / Stop ==================
    private void openMain(boolean askMic) {
        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (askMic) i.putExtra("ask_mic", true);
        try { startActivity(i); } catch (Exception e) { }
    }

    private void openTypingBox(String text, boolean auto) {
        Intent i = new Intent(this, TypingBoxActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        i.putExtra("text", text == null ? "" : text);
        i.putExtra("auto", auto);
        try { startActivity(i); } catch (Exception e) { }
    }

    private void onDictate() {
        if (listening) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            announce("Microphone permission is needed. Opening the app to allow it");
            openMain(true);
            return;
        }
        if (findFocusedEdit() == null) {
            // no edit box: the typing box opens and starts listening (like the extension's dialog)
            openTypingBox("", true);
            return;
        }
        startListening();
    }

    private void startListening() {
        final Modes.Mode m = Modes.byId(Cfg.getLang(this));
        setListening(true);
        announce("Listening, " + m.label);
        engine.start(m, new VoiceEngine.Callback() {
            @Override public void onText(String withPunct, String raw) {
                setListening(false);
                String text = Cfg.addPunct(DictateService.this) ? withPunct : raw;
                AccessibilityNodeInfo n = findFocusedEdit();
                if (n == null || !insertText(n, text)) {
                    openTypingBox(text, false);
                }
                if (Cfg.speakResult(DictateService.this)) announce(raw);
            }
            @Override public void onFail(int code) {
                setListening(false);
                announce(VoiceEngine.errorText(code));
                // the speech engine refused to work from the background: use the typing box (it works in front)
                if (code == 5 || code == 9) openTypingBox("", true);
            }
            @Override public void onWarning(String w) {
                announce(w);
            }
        });
    }

    private void onStop() {
        if (!listening) return;
        announce("Stopping");
        engine.stop();
    }

    // ================== Typing into the edit box ==================
    private boolean insertText(AccessibilityNodeInfo node, String text) {
        try {
            node.refresh();
        } catch (Exception e) { }
        try {
            boolean hint = Build.VERSION.SDK_INT >= 26 && node.isShowingHintText();
            CharSequence cur = node.getText();
            String base = (cur == null || hint) ? "" : cur.toString();
            int s = hint ? 0 : node.getTextSelectionStart();
            int e = hint ? 0 : node.getTextSelectionEnd();
            if (s < 0 || e < 0) {
                s = base.length();
                e = base.length();
            }
            if (s > e) {
                int t = s;
                s = e;
                e = t;
            }
            if (e > base.length()) e = base.length();
            if (s > base.length()) s = base.length();
            String nt = base.substring(0, s) + text + base.substring(e);
            Bundle b = new Bundle();
            b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, nt);
            boolean ok = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
            if (ok) {
                int pos = s + text.length();
                Bundle sb = new Bundle();
                sb.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, pos);
                sb.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, pos);
                node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, sb);
                return true;
            }
        } catch (Exception ex) { }
        // second way: paste from the clipboard
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("dictate", text));
            return node.performAction(AccessibilityNodeInfo.ACTION_PASTE);
        } catch (Exception ex) {
            return false;
        }
    }
}
