package com.wajeeh.dictate;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Dictate Voice Typing keyboard (IME). Original code and original look. No accessibility service.
 *
 * Top bar:  [Dictate on/off]  [Stop Recording, only while dictating]  [Settings]
 * Keys:     English, Urdu, Hindi and Arabic letters, numbers and symbols, in phone-keyboard sizes.
 * Settings: panel inside the keyboard with the Translation and AI check boxes, the typing language and the language boxes,
 *           and buttons that open the app's Settings screen and the main app.
 * All keys and buttons are ordinary buttons with spoken names, so TalkBack and Jieshuo read them.
 */
public class DictateIME extends InputMethodService {

    // ---------------- keyboard layouts (written for this app) ----------------
    // A key is a word in the row string. "a|b": shown a, types b. "~x": a combining mark shown on a dotted circle.
    // "^x": a combining mark shown on a tatweel line.
    private static final class Layout {
        final String id, tag, name;
        final String[] rows, shifted;
        final String comma, period;
        final boolean latin;
        Layout(String id, String tag, String name, boolean latin, String r1, String r2, String r3,
               String s1, String s2, String s3, String comma, String period) {
            this.id = id; this.tag = tag; this.name = name; this.latin = latin;
            this.rows = new String[]{r1, r2, r3};
            this.shifted = s1 == null ? null : new String[]{s1, s2, s3};
            this.comma = comma; this.period = period;
        }
    }

    private static final Layout[] LAYOUTS = {
        new Layout("en", "EN", "English", true,
            "q w e r t y u i o p", "a s d f g h j k l", "z x c v b n m",
            null, null, null, ",", "."),
        new Layout("ur", "\u0627\u0631\u062F\u0648", "Urdu", false,
            "\u0642 \u0648 \u0639 \u0631 \u062A \u06D2 \u0621 \u06CC \u06C1 \u067E",
            "\u0627 \u0633 \u062F \u0641 \u06AF \u06BE \u062C \u06A9 \u0644 \u06BA",
            "\u0632 \u0634 \u0686 \u0637 \u0628 \u0646 \u0645",
            "\u0679 \u0624 \u063A \u0691 \u062B \u06D3 \u0626 ^\u0651 \u06C3 \u061F",
            "\u0622 \u0635 \u0688 \u0638 \u062E \u062D \u0636 \u0630 \u0698 !",
            "^\u064E ^\u064F ^\u0650 ^\u064B ^\u0652 ^\u0670 \u061B",
            "\u060C", "\u06D4"),
        new Layout("hi", "\u0939\u093F\u0928\u094D\u0926\u0940", "Hindi", false,
            "~\u094C ~\u0948 ~\u093E ~\u0940 ~\u0942 \u092C \u0939 \u0917 \u0926 \u091C \u0921",
            "~\u094B ~\u0947 ~\u094D ~\u093F ~\u0941 \u092A \u0930 \u0915 \u0924 \u091A \u091F",
            "~\u0902 \u092E \u0928 \u0935 \u0932 \u0938 \u092F ~\u093C",
            "\u0914 \u0910 \u0906 \u0908 \u090A \u092D \u0919 \u0918 \u0927 \u091D \u0922",
            "\u0913 \u090F \u0905 \u0907 \u0909 \u092B \u0931 \u0916 \u0925 \u091B \u0920",
            "\u090D ~\u0901 \u0923 \u0929 \u0934 \u0933 \u0936 \u0937",
            ",", "\u0964"),
        new Layout("ar", "\u0639\u0631\u0628\u064A", "Arabic", false,
            "\u0636 \u0635 \u062B \u0642 \u0641 \u063A \u0639 \u0647 \u062E \u062D \u062C",
            "\u0634 \u0633 \u064A \u0628 \u0644 \u0627 \u062A \u0646 \u0645 \u0643 \u0637",
            "\u0630 \u062F \u0632 \u0631 \u0648 \u0629 \u0649 \u0638 \u0626",
            "^\u064E ^\u064B ^\u064F ^\u064C ^\u0650 ^\u064D ^\u0651 ^\u0652 ^\u0670 \u061F \u060C",
            "\u0621 \u0624 \u0623 \u0625 \u0622 \u0644\u0627 \u061B ! : \" -",
            "( ) [ ] / + * \u066A '",
            "\u060C", "."),
    };

    private static final String[] SYM1 = {"1 2 3 4 5 6 7 8 9 0", "@ # $ % & - + ( ) /", "* \" ' : ; ! ?"};

    private static final int KEY_H = 52;     // dp, one key row (plus 2 dp gap above and below): about 56 dp a row
    private static final int BAR_H = 50;     // dp, the top bar

    private final Handler h = new Handler(Looper.getMainLooper());
    private VoiceEngine engine;
    private boolean listening = false;
    private float dp = 1f;

    private LinearLayout rootView, keysBox;
    private ScrollView panel;
    private Button dictateBtn, stopBtn, settingsBtn;
    private TextView status;
    private CheckBox translateBox, aiBox, noiseBox, promptBox, keysBoxCheck;
    private Button modeBtn, spokenBtn, typeBtn;
    private boolean binding = false;

    private int layoutIx = 0;
    private boolean symbols = false;
    private int shift = 0;            // 0 off, 1 next letter, 2 caps lock (English only)

    // ================== lifecycle ==================
    @Override
    public void onCreate() {
        super.onCreate();
        dp = getResources().getDisplayMetrics().density;
        engine = new VoiceEngine(this);
        try { Dict.ensureDefaults(this); } catch (Exception e) { }
        layoutIx = Math.max(0, Math.min(LAYOUTS.length - 1, Cfg.p(this).getInt("kb_layout", 0)));
    }

    @Override
    public void onDestroy() {
        try { if (engine != null) engine.cancel(); } catch (Exception e) { }
        h.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override
    public boolean onEvaluateFullscreenMode() { return false; }

    @Override
    public View onCreateInputView() {
        buildView();
        return rootView;
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        if (rootView == null) return;
        if (!restarting) {
            showPanel(false);
            int cls = info == null ? 0 : (info.inputType & InputType.TYPE_MASK_CLASS);
            symbols = (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE
                    || cls == InputType.TYPE_CLASS_DATETIME);
            shift = 0;
            buildKeys();
            syncDictationLanguage();
        }
        refreshPanel();
    }

    @Override
    public void onFinishInputView(boolean finishingInput) {
        // the keyboard goes away (another app, another screen): the recording stops, the saved choices stay
        try { engine.cancel(); } catch (Exception e) { }
        if (listening) setListening(false);
        super.onFinishInputView(finishingInput);
    }

    // ================== small view helpers ==================
    private int px(int v) { return (int) (v * dp + 0.5f); }

    private GradientDrawable shape(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusDp * dp);
        return g;
    }

    private Button makeButton(String label, String desc, int color, int textColor, int textSp, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setContentDescription(desc != null ? desc : label);
        b.setAllCaps(false);
        b.setTextSize(textSp);
        b.setTextColor(textColor);
        b.setBackground(shape(color, 10));
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(px(2), 0, px(2), 0);
        b.setStateListAnimator(null);
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout.LayoutParams cell(float w, int heightDp, int marginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, px(heightDp), w);
        lp.setMargins(px(marginDp), px(marginDp), px(marginDp), px(marginDp));
        return lp;
    }

    private void paint(Button b, int color) { b.setBackground(shape(color, 10)); }

    // ================== top bar, status, panel ==================
    private void buildView() {
        rootView = new LinearLayout(this);
        rootView.setOrientation(LinearLayout.VERTICAL);
        rootView.setBackgroundColor(Color.parseColor("#E8ECEF"));
        rootView.setPadding(px(3), px(2), px(3), px(4));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        dictateBtn = makeButton("Dictate", "Dictate, off. Double tap to start", Color.parseColor("#1565C0"), Color.WHITE, 18,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { if (listening) onStop(); else onDictate(); }
                });
        stopBtn = makeButton("Stop Recording", "Stop Recording", Color.parseColor("#C62828"), Color.WHITE, 17,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { onStop(); }
                });
        stopBtn.setVisibility(View.GONE);
        settingsBtn = makeButton("Settings", "Settings", Color.parseColor("#546E7A"), Color.WHITE, 17,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { showPanel(panel.getVisibility() != View.VISIBLE); }
                });
        bar.addView(dictateBtn, cell(2f, BAR_H, 2));
        bar.addView(stopBtn, cell(2f, BAR_H, 2));
        bar.addView(settingsBtn, cell(1.4f, BAR_H, 2));
        rootView.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        status = new TextView(this);
        status.setTextSize(13);
        status.setTextColor(Color.parseColor("#37474F"));
        status.setSingleLine(true);
        status.setEllipsize(TextUtils.TruncateAt.END);
        status.setPadding(px(6), 0, px(6), 0);
        status.setMinHeight(px(18));
        rootView.addView(status, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        keysBox = new LinearLayout(this);
        keysBox.setOrientation(LinearLayout.VERTICAL);
        rootView.addView(keysBox, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        buildPanel();
        buildKeys();
        refreshPanel();
    }

    private CheckBox makeCheck(String label, CompoundButton.OnCheckedChangeListener l) {
        CheckBox c = new CheckBox(this);
        c.setText(label);
        c.setContentDescription(label);
        c.setTextSize(18);
        c.setTextColor(Color.parseColor("#102027"));
        c.setButtonTintList(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{Color.parseColor("#1565C0"), Color.parseColor("#455A64")}));
        c.setOnCheckedChangeListener(l);
        c.setMinHeight(px(48));
        return c;
    }

    private Button panelButton(String label, View.OnClickListener l) {
        return makeButton(label, label, Color.WHITE, Color.parseColor("#102027"), 16, l);
    }

    private void buildPanel() {
        panel = new ScrollView(this);
        panel.setVisibility(View.GONE);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(px(4), px(2), px(4), px(2));

        translateBox = makeCheck("Translation", new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                if (binding) return;
                Cfg.setAiTranslate(DictateIME.this, on);
                syncDictationLanguage();
                // keep the "language to type" valid for the list that belongs to the new state
                String[] codes = on ? Cfg.LANG_CODES : Cfg.TYPE_OFF_CODES;
                Cfg.setAiOutCode(DictateIME.this, codes[Cfg.indexOf(codes, Cfg.aiOutCode(DictateIME.this))]);
                refreshPanel();
                say(on ? "Translation on" : "Translation off");
            }
        });
        aiBox = makeCheck("AI", new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                if (binding) return;
                Cfg.setAiOn(DictateIME.this, on);
                say(on ? "AI on" : "AI off");
            }
        });
        noiseBox = makeCheck("Remove noise", new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                if (binding) return;
                Cfg.setAiNoise(DictateIME.this, on);
                say(on ? "Remove noise on" : "Remove noise off, every faint sound is sent");
            }
        });
        promptBox = makeCheck("My own AI prompt", new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                if (binding) return;
                Cfg.setAiPromptOn(DictateIME.this, on);
                say(on ? "My own prompt on" : "My own prompt off");
            }
        });
        keysBoxCheck = makeCheck("Show keyboard", new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                if (binding) return;
                Cfg.setShowKeys(DictateIME.this, on);
                say(on ? "Keyboard keys shown" : "Keyboard keys hidden, only Dictate and Settings are shown");
            }
        });
        col.addView(translateBox);
        col.addView(aiBox);
        col.addView(noiseBox);
        col.addView(promptBox);
        col.addView(keysBoxCheck);

        modeBtn = panelButton("", new View.OnClickListener() {
            @Override public void onClick(View v) { pickMode(); }
        });
        spokenBtn = panelButton("", new View.OnClickListener() {
            @Override public void onClick(View v) { pickSpoken(); }
        });
        typeBtn = panelButton("", new View.OnClickListener() {
            @Override public void onClick(View v) { pickType(); }
        });
        col.addView(modeBtn, cell1(46));
        col.addView(spokenBtn, cell1(46));
        col.addView(typeBtn, cell1(46));

        LinearLayout r1 = new LinearLayout(this);
        r1.addView(makeButton("Settings", "Open the app Settings", Color.parseColor("#1565C0"), Color.WHITE, 16,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { openApp(SettingsActivity.class); }
                }), cell(1f, 46, 2));
        r1.addView(makeButton("Open app", "Open the main application", Color.parseColor("#1565C0"), Color.WHITE, 16,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { openApp(MainActivity.class); }
                }), cell(1f, 46, 2));
        col.addView(r1);

        LinearLayout r2 = new LinearLayout(this);
        r2.addView(panelButton("Switch keyboard", new View.OnClickListener() {
            @Override public void onClick(View v) { switchKeyboard(); }
        }), cell(1f, 46, 2));
        r2.addView(panelButton("Back to keys", new View.OnClickListener() {
            @Override public void onClick(View v) { showPanel(false); }
        }), cell(1f, 46, 2));
        col.addView(r2);

        panel.addView(col);
        rootView.addView(panel, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, px(4 * (KEY_H + 4))));
    }

    private LinearLayout.LayoutParams cell1(int heightDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, px(heightDp));
        lp.setMargins(px(2), px(2), px(2), px(2));
        return lp;
    }

    /**
     * The keyboard language is the language that is dictated (phone recognition and AI alike), for English, Urdu, Hindi and Arabic.
     * With Translation ON the language I speak stays as chosen in Settings (for example speak Urdu, type English).
     */
    private void syncDictationLanguage() {
        if (Cfg.aiTranslate(this)) return;
        String id = LAYOUTS[layoutIx].id;
        if (id.equals("en")) Cfg.setLang(this, "english");
        else if (id.equals("ur")) Cfg.setLang(this, "urdu_english");
        else if (id.equals("hi")) Cfg.setLang(this, "hindi_english");
        Cfg.setAiSpokenCode(this, id.equals("ar") ? "ar" : "");
    }

    private void showPanel(boolean on) {
        if (panel == null) return;
        panel.setVisibility(on ? View.VISIBLE : View.GONE);
        // the letter keys show only when the panel is closed and Show keyboard is checked
        keysBox.setVisibility(on || !Cfg.showKeys(this) ? View.GONE : View.VISIBLE);
        settingsBtn.setContentDescription(on ? "Settings, open. Double tap to go back to the keys" : "Settings");
        if (on) refreshPanel();
    }

    /** Reads the saved choices again (they are the same ones as in the app's Settings). */
    private void refreshPanel() {
        if (translateBox == null) return;
        binding = true;
        try {
            translateBox.setChecked(Cfg.aiTranslate(this));
            aiBox.setChecked(Cfg.aiOn(this));
            noiseBox.setChecked(Cfg.aiNoise(this));
            promptBox.setChecked(Cfg.aiPromptOn(this));
            keysBoxCheck.setChecked(Cfg.showKeys(this));
        } finally {
            binding = false;
        }
        Modes.Mode m = Modes.byId(Cfg.getLang(this));
        modeBtn.setText("Typing language: " + m.label);
        spokenBtn.setText("I speak: " + Cfg.SPOKEN_NAMES[Cfg.indexOf(Cfg.SPOKEN_CODES, Cfg.aiSpokenCode(this))]);
        boolean tr = Cfg.aiTranslate(this);
        String[] codes = tr ? Cfg.LANG_CODES : Cfg.TYPE_OFF_CODES;
        String[] names = tr ? Cfg.LANG_NAMES : Cfg.TYPE_OFF_NAMES;
        typeBtn.setText((tr ? "Translate into: " : "Type in: ") + names[Cfg.indexOf(codes, Cfg.aiOutCode(this))]);
    }

    private void pickList(String title, final String[] names, final int current, final Picked p) {
        try {
            AlertDialog.Builder b = new AlertDialog.Builder(new ContextThemeWrapper(this, android.R.style.Theme_DeviceDefault_Light_Dialog_Alert));
            b.setTitle(title);
            b.setSingleChoiceItems(names, current, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int which) {
                    d.dismiss();
                    p.pick(which);
                    refreshPanel();
                }
            });
            b.setNegativeButton("Cancel", null);
            AlertDialog d = b.create();
            WindowManager.LayoutParams lp = d.getWindow().getAttributes();
            lp.token = rootView.getWindowToken();
            lp.type = WindowManager.LayoutParams.TYPE_APPLICATION_ATTACHED_DIALOG;
            d.getWindow().setAttributes(lp);
            d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
            d.show();
        } catch (Exception e) {
            say("Could not open the list. Use the app Settings button");
        }
    }

    private interface Picked { void pick(int which); }

    private void pickMode() {
        if (listening) return;
        pickList("Typing language", Modes.labels().toArray(new String[0]), Modes.indexOf(Cfg.getLang(this)), new Picked() {
            @Override public void pick(int w) { Cfg.setLang(DictateIME.this, Modes.ALL[w].id); }
        });
    }

    private void pickSpoken() {
        pickList("Language I speak", Cfg.SPOKEN_NAMES, Cfg.indexOf(Cfg.SPOKEN_CODES, Cfg.aiSpokenCode(this)), new Picked() {
            @Override public void pick(int w) { Cfg.setAiSpokenCode(DictateIME.this, Cfg.SPOKEN_CODES[w]); }
        });
    }

    private void pickType() {
        final boolean tr = Cfg.aiTranslate(this);
        final String[] codes = tr ? Cfg.LANG_CODES : Cfg.TYPE_OFF_CODES;
        String[] names = tr ? Cfg.LANG_NAMES : Cfg.TYPE_OFF_NAMES;
        pickList(tr ? "Translate into" : "Language to type", names, Cfg.indexOf(codes, Cfg.aiOutCode(this)), new Picked() {
            @Override public void pick(int w) { Cfg.setAiOutCode(DictateIME.this, codes[w]); }
        });
    }

    /** Shows a short message and lets the screen reader read it. */
    private void say(String msg) {
        if (status == null) return;
        status.setText(msg);
        if (msg != null && !msg.isEmpty()) {
            try { status.announceForAccessibility(msg); } catch (Exception e) { }
        }
    }

    private void setListening(boolean on) {
        listening = on;
        if (stopBtn == null) return;
        stopBtn.setVisibility(on ? View.VISIBLE : View.GONE);
        dictateBtn.setText(on ? "Dictate: ON" : "Dictate");
        dictateBtn.setContentDescription(on ? "Dictate, on. Double tap to stop" : "Dictate, off. Double tap to start");
        paint(dictateBtn, Color.parseColor(on ? "#2E7D32" : "#1565C0"));
    }

    // ================== other screens ==================
    private void openApp(Class<?> cls) {
        Intent i = new Intent(this, cls);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { startActivity(i); } catch (Exception e) { say("Could not open the app"); }
    }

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

    private void switchKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showInputMethodPicker();
        } catch (Exception e) { }
    }

    // ================== Dictate / Stop ==================
    private void onDictate() {
        if (listening) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            say("Microphone permission is needed. Opening the app to allow it");
            openMain(true);
            return;
        }
        if (getCurrentInputConnection() == null) {
            openTypingBox("", true);       // no text field: the typing box opens and listens
            return;
        }
        showPanel(false);
        startListening();
    }

    private void startListening() {
        final Modes.Mode m = Modes.byId(Cfg.getLang(this));
        setListening(true);
        String sp = Cfg.aiSpokenCode(this);
        say("Listening, " + (sp.isEmpty() ? m.label : Cfg.spokenName(sp)));
        engine.start(m, new VoiceEngine.Callback() {
            @Override public void onText(String withPunct, String raw) {
                setListening(false);
                String text = Cfg.addPunct(DictateIME.this) ? withPunct
                        : Cfg.decorate(DictateIME.this, raw) + Cfg.stopSuffix(DictateIME.this);
                InputConnection ic = getCurrentInputConnection();
                if (ic != null) ic.commitText(text, 1);
                else openTypingBox(text, false);
                if (Cfg.speakResult(DictateIME.this)) say(raw); else say("");
            }
            @Override public void onFail(int code) {
                setListening(false);
                say(VoiceEngine.errorText(code));
                if (code == 5 || code == 9) openTypingBox("", true);
            }
            @Override public void onWarning(String w) { say(w); }
        });
    }

    /** Stop: the microphone is stopped and the buttons go back at once; the words already heard are still typed. */
    private void onStop() {
        if (!listening) return;
        try { engine.stop(); } catch (Exception e) { }
        setListening(false);
        say("Stopped");
    }

    // ================== keys ==================
    private static String spoken(String k) {
        switch (k) {
            case ",": return "comma";
            case ".": return "full stop";
            case "@": return "at";
            case "#": return "hash";
            case "$": return "dollar";
            case "%": return "percent";
            case "&": return "and sign";
            case "-": return "dash";
            case "+": return "plus";
            case "(": return "open bracket";
            case ")": return "close bracket";
            case "[": return "open square bracket";
            case "]": return "close square bracket";
            case "/": return "slash";
            case "*": return "star";
            case "\"": return "double quote";
            case "'": return "single quote";
            case ":": return "colon";
            case ";": return "semicolon";
            case "!": return "exclamation mark";
            case "?": return "question mark";
            case "\u06D4": return "Urdu full stop";
            case "\u0964": return "Hindi full stop";
            case "\u060C": return "Arabic comma";
            case "\u061F": return "Arabic question mark";
            case "\u061B": return "Arabic semicolon";
            case "\u066A": return "percent";
            default: return k;
        }
    }

    private LinearLayout newRow() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER);
        keysBox.addView(r, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return r;
    }

    private void spacer(LinearLayout row, float w) {
        if (w <= 0) return;
        row.addView(new View(this), new LinearLayout.LayoutParams(0, px(KEY_H), w));
    }

    /** One key from a row word (see the notes at the top). */
    private void addKey(LinearLayout row, String token, boolean letter) {
        String shown, typed;
        int bar = token.indexOf('|');
        if (token.startsWith("~")) {
            typed = token.substring(1);
            shown = "\u25CC" + typed;
        } else if (token.startsWith("^")) {
            typed = token.substring(1);
            shown = "\u0640" + typed;
        } else if (bar > 0) {
            shown = token.substring(0, bar);
            typed = token.substring(bar + 1);
        } else {
            shown = typed = token;
            if (letter && LAYOUTS[layoutIx].latin && !symbols && shift != 0) {
                shown = typed = token.toUpperCase();
            }
        }
        final String out = typed;
        Button b = makeButton(shown, spoken(typed), Color.WHITE, Color.parseColor("#102027"), 22, new View.OnClickListener() {
            @Override public void onClick(View v) { typeKey(out); }
        });
        row.addView(b, cell(1f, KEY_H, 2));
    }

    private Button special(LinearLayout row, String label, String desc, float w, View.OnClickListener l) {
        Button b = makeButton(label, desc, Color.parseColor("#B8C4CC"), Color.parseColor("#102027"), 16, l);
        row.addView(b, cell(w, KEY_H, 2));
        return b;
    }

    private void buildKeys() {
        if (keysBox == null) return;
        keysBox.removeAllViews();
        Layout L = LAYOUTS[layoutIx];
        String[] rows;
        if (symbols) rows = SYM1;
        else if (shift != 0 && L.shifted != null) rows = L.shifted;
        else rows = L.rows;
        int cols = rows[0].split(" ").length;

        // rows 1 and 2
        for (int r = 0; r < 2; r++) {
            LinearLayout row = newRow();
            String[] t = rows[r].split(" ");
            spacer(row, (cols - t.length) / 2f);
            for (String k : t) addKey(row, k, true);
            spacer(row, (cols - t.length) / 2f);
        }

        // row 3: shift, keys, backspace
        LinearLayout r3 = newRow();
        String[] t3 = rows[2].split(" ");
        float side = Math.max(1f, Math.min(1.5f, (cols - t3.length) / 2f));
        if (!symbols) {
            String sd = shift == 0 ? "Shift, off" : shift == 1 ? "Shift, on for one key" : "Caps lock on";
            special(r3, shift == 2 ? "\u21EA" : "\u21E7", sd, side, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Layout cur = LAYOUTS[layoutIx];
                    int max = cur.latin ? 3 : 2;
                    shift = (shift + 1) % max;
                    buildKeys();
                    say(shift == 0 ? "Shift off" : shift == 1 ? "Shift on" : "Caps lock on");
                }
            });
        } else {
            spacer(r3, side);
        }
        float used = side * 2 + t3.length;
        float rest = Math.max(0f, cols - used);
        spacer(r3, rest / 2f);
        for (String k : t3) addKey(r3, k, true);
        spacer(r3, rest / 2f);
        Button back = special(r3, "\u232B", "Backspace", side, null);
        attachBackspace(back);

        // row 4: symbols, language, comma, space, full stop, enter
        LinearLayout r4 = newRow();
        special(r4, symbols ? "ABC" : "123", symbols ? "Letters" : "Numbers and symbols", 1.5f, new View.OnClickListener() {
            @Override public void onClick(View v) {
                symbols = !symbols;
                shift = 0;
                buildKeys();
                say(symbols ? "Numbers and symbols" : LAYOUTS[layoutIx].name + " letters");
            }
        });
        special(r4, L.tag, "Keyboard language " + L.name + ". Double tap for the next language", 1.3f, new View.OnClickListener() {
            @Override public void onClick(View v) {
                layoutIx = (layoutIx + 1) % LAYOUTS.length;
                Cfg.p(DictateIME.this).edit().putInt("kb_layout", layoutIx).apply();
                syncDictationLanguage();
                refreshPanel();
                symbols = false;
                shift = 0;
                buildKeys();
                say(LAYOUTS[layoutIx].name + " keyboard");
            }
        });
        addKey(r4, L.comma, false);
        Button sp = makeButton(L.name, "Space", Color.WHITE, Color.parseColor("#607D8B"), 14, new View.OnClickListener() {
            @Override public void onClick(View v) { typeKey(" "); }
        });
        r4.addView(sp, cell(4f, KEY_H, 2));
        addKey(r4, L.period, false);
        special(r4, "\u21B5", "Enter", 1.5f, new View.OnClickListener() {
            @Override public void onClick(View v) { pressEnter(); }
        });
    }

    private void typeKey(String s) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        ic.commitText(s, 1);
        if (shift == 1) {
            shift = 0;
            buildKeys();
        }
    }

    private void pressEnter() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        EditorInfo ei = getCurrentInputEditorInfo();
        if (ei != null) {
            int action = ei.imeOptions & EditorInfo.IME_MASK_ACTION;
            boolean noAction = (ei.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0;
            if (!noAction && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
                ic.performEditorAction(action);
                return;
            }
        }
        sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER);
    }

    private void deleteOne() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        CharSequence sel = ic.getSelectedText(0);
        if (sel != null && sel.length() > 0) ic.commitText("", 1);
        else ic.deleteSurroundingTextInCodePoints(1, 0);
    }

    /** Backspace: a tap deletes one character, holding it keeps deleting. A screen reader double tap is a normal click. */
    private void attachBackspace(Button b) {
        final Runnable repeat = new Runnable() {
            @Override public void run() {
                deleteOne();
                h.postDelayed(this, 55);
            }
        };
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { deleteOne(); }
        });
        b.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                AccessibilityManager am = (AccessibilityManager) getSystemService(Context.ACCESSIBILITY_SERVICE);
                if (am != null && am.isTouchExplorationEnabled()) return false;
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        v.setPressed(true);
                        deleteOne();
                        h.postDelayed(repeat, 420);
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        v.setPressed(false);
                        h.removeCallbacks(repeat);
                        return true;
                    default:
                        return true;
                }
            }
        });
    }
}
