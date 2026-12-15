package com.wajeeh.dictate;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;

public class SettingsActivity extends Activity {

    private Spinner silenceSp;
    private CheckBox speakBox, punctBox, emojiBox, pureBox, wrapStartBox, wrapEndBox, wrapEmojiBox, stopBox;
    private Spinner wrapStartSp, wrapEndSp, stopSp;
    private EditText folderBox;
    private CheckBox geminiBox;
    private Spinner providerSp, geminiModelSp, groqModelSp, orModelSp;
    private EditText groqKeyBox, orKeyBox, instrBox, promptBox;
    private CheckBox noiseBox, promptOnBox;
    private CheckBox fixBox, numbersBox, backupBox, translateBox;
    private boolean outListOn;
    private Spinner outSp, spokenSp, styleSp, cuesSp;
    private final EditText[] keyBoxes = new EditText[Cfg.GEMINI_KEYS];
    private final EditText[] codes = new EditText[Modes.ALL.length];
    private final EditText[] puncts = new EditText[Modes.ALL.length];

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle("Settings");
        LinearLayout root = Ui.col(this);

        root.addView(Ui.text(this, "Stop listening after this many seconds without speech (1 to 30):"));
        ArrayList<String> vals = new ArrayList<>();
        for (int i = Cfg.SILENCE_MIN; i <= Cfg.SILENCE_MAX; i++) vals.add(String.valueOf(i));
        silenceSp = Ui.spinner(this, vals, Cfg.silence(this) - Cfg.SILENCE_MIN);
        root.addView(silenceSp);

        speakBox = Ui.check(this, "Read out the recognized text after typing", Cfg.speakResult(this));
        root.addView(speakBox);
        punctBox = Ui.check(this, "Add the full stop after the typed text", Cfg.addPunct(this));
        root.addView(punctBox);
        ArrayList<String> symNames = new ArrayList<>();
        for (String[] sy : Cfg.SYMBOLS) symNames.add(sy[1]);
        wrapStartBox = Ui.check(this, "Put a symbol at the START of every word (a space is still added between the words)", Cfg.wrapStartOn(this));
        root.addView(wrapStartBox);
        wrapStartSp = Ui.spinner(this, symNames, Cfg.symbolIndex(Cfg.wrapStart(this)));
        root.addView(wrapStartSp);
        wrapEndBox = Ui.check(this, "Put a symbol at the END of every word", Cfg.wrapEndOn(this));
        root.addView(wrapEndBox);
        wrapEndSp = Ui.spinner(this, symNames, Cfg.symbolIndex(Cfg.wrapEnd(this)));
        root.addView(wrapEndSp);
        wrapEmojiBox = Ui.check(this, "Also put these symbols on emoji (leave it off to keep emoji without symbols)", Cfg.wrapEmojiOn(this));
        root.addView(wrapEmojiBox);
        ArrayList<String> stopNames = new ArrayList<>();
        for (String[] sy : Cfg.STOP_SYMBOLS) stopNames.add(sy[1]);
        stopBox = Ui.check(this, "Put a symbol at the very end of the text when I stop the recording", Cfg.stopSymOn(this));
        root.addView(stopBox);
        stopSp = Ui.spinner(this, stopNames, Cfg.stopSymbolIndex(Cfg.stopSym(this)));
        root.addView(stopSp);
        geminiBox = Ui.check(this, "AI (same as the AI check box on the keyboard): the voice is sent to the AI chosen below, needs internet and its API key. Off: the phone's own speech recognition is used and no AI is called", Cfg.geminiOn(this));
        root.addView(geminiBox);
        root.addView(Ui.text(this, "AI to type with:"));
        providerSp = Ui.spinner(this, java.util.Arrays.asList(Cfg.AI_NAMES), Cfg.aiProvider(this));
        root.addView(providerSp);

        root.addView(Ui.text(this, "--- Google Gemini ---"));
        root.addView(Ui.button(this, "Make a Gemini API key (opens Google)", opener("https://aistudio.google.com/app/apikey")));
        root.addView(Ui.text(this, "Gemini model (the first one is the free one):"));
        geminiModelSp = Ui.spinner(this, java.util.Arrays.asList(Cfg.GEMINI_MODELS), Cfg.indexOf(Cfg.GEMINI_MODELS, Cfg.geminiModel(this)));
        root.addView(geminiModelSp);
        root.addView(Ui.text(this, "Gemini API keys (up to 7). When one key has no limit left, the next key is used by itself:"));
        for (int i = 0; i < Cfg.GEMINI_KEYS; i++) {
            keyBoxes[i] = Ui.edit(this, "Gemini API key " + (i + 1));
            keyBoxes[i].setText(Cfg.geminiKey(this, i));
            root.addView(keyBoxes[i]);
        }
        root.addView(Ui.button(this, "Test the Gemini keys", tester(0)));

        root.addView(Ui.text(this, "--- Groq (Whisper speech to text, free) ---"));
        root.addView(Ui.button(this, "Make a Groq API key (opens Groq)", opener("https://console.groq.com/keys")));
        root.addView(Ui.text(this, "Groq model:"));
        groqModelSp = Ui.spinner(this, java.util.Arrays.asList(Cfg.GROQ_MODELS), Cfg.indexOf(Cfg.GROQ_MODELS, Cfg.groqModel(this)));
        root.addView(groqModelSp);
        groqKeyBox = Ui.edit(this, "Groq API key");
        groqKeyBox.setText(Cfg.groqKey(this));
        root.addView(groqKeyBox);
        root.addView(Ui.button(this, "Test the Groq key", tester(1)));

        root.addView(Ui.text(this, "--- OpenRouter ---"));
        root.addView(Ui.button(this, "Make an OpenRouter API key (opens OpenRouter)", opener("https://openrouter.ai/settings/keys")));
        root.addView(Ui.text(this, "OpenRouter model (the first one, auto, finds a free model that takes audio by itself; free models have a small daily limit):"));
        orModelSp = Ui.spinner(this, java.util.Arrays.asList(Cfg.OR_MODELS), Cfg.indexOf(Cfg.OR_MODELS, Cfg.orModel(this)));
        root.addView(orModelSp);
        orKeyBox = Ui.edit(this, "OpenRouter API key");
        orKeyBox.setText(Cfg.orKey(this));
        root.addView(orKeyBox);
        root.addView(Ui.button(this, "Test the OpenRouter key", tester(2)));

        root.addView(Ui.text(this, "--- The voice sent to the AI ---"));
        noiseBox = Ui.check(this, "Remove noise (same as the noise check box on the keyboard): checked, only the human voice is sent to the AI and noise of a fan or traffic is thrown away. Unchecked, everything the microphone hears is sent, even the faintest and slowest speech, and it is made louder", Cfg.aiNoise(this));
        root.addView(noiseBox);

        root.addView(Ui.text(this, "--- Translation and how the AI writes your words ---"));
        fixBox = Ui.check(this, "Fix spelling, grammar and punctuation", Cfg.aiFix(this));
        root.addView(fixBox);
        translateBox = Ui.check(this, "Translation (same as the Translation check box on the keyboard): what I speak is translated into the language chosen in the second box. Works with AI on (by the AI) and with AI off (by a plain translation service, needs internet). Unchecked: I type in the language I speak", Cfg.aiTranslate(this));
        root.addView(translateBox);
        root.addView(Ui.text(this, "Language I speak:"));
        spokenSp = Ui.spinner(this, java.util.Arrays.asList(Cfg.SPOKEN_NAMES), Cfg.indexOf(Cfg.SPOKEN_CODES, Cfg.aiSpokenCode(this)));
        root.addView(spokenSp);
        root.addView(Ui.text(this, "Language to type:"));
        outSp = Ui.spinner(this, java.util.Arrays.asList(Cfg.LANG_NAMES), 0);
        outListOn = translateBox.isChecked();
        fillOutSpinner(outListOn, Cfg.aiOutCode(this));
        root.addView(outSp);
        root.addView(Ui.text(this, "Translation unchecked: the text is typed in the language chosen in the first box. Here only Roman Urdu (when you speak Urdu, AI on) and the two Punjabi choices count. Translation checked: choose the language the text is translated into (Roman Urdu is not used then). Without AI, Punjabi in the Shahmukhi script and Roman Urdu can not be the language to type."));
        translateBox.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton btn, boolean checked) {
                String keep = currentOutCode();
                outListOn = checked;
                fillOutSpinner(checked, keep);
            }
        });
        root.addView(Ui.text(this, "Style:"));
        styleSp = Ui.spinner(this, java.util.Arrays.asList(Cfg.STYLE_NAMES), Cfg.aiStyle(this));
        root.addView(styleSp);
        numbersBox = Ui.check(this, "Write numbers and dates as digits (five hundred = 500, fifteenth December = 15 December)", Cfg.aiNumbers(this));
        root.addView(numbersBox);
        root.addView(Ui.text(this, "My own instruction for the AI (optional), for example: always write numbers in digits"));
        instrBox = Ui.edit(this, "My own instruction");
        instrBox.setText(Cfg.aiInstr(this));
        root.addView(instrBox);
        promptOnBox = Ui.check(this, "Use my own prompt (same as the prompt check box on the keyboard): the text below becomes THE prompt of the AI. The writing options above (fix, translation, style, numbers, my own instruction) are then not used. Unchecked: the normal options are used", Cfg.aiPromptOn(this));
        root.addView(promptOnBox);
        promptBox = Ui.edit(this, "Write my own prompt here, for example: Write what I say as a polite email in English");
        promptBox.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        promptBox.setMinLines(5);
        promptBox.setGravity(android.view.Gravity.TOP);
        promptBox.setText(Cfg.aiPromptText(this));
        root.addView(promptBox);

        root.addView(Ui.text(this, "--- Gemini keys ---"));
        root.addView(Ui.button(this, "Show Gemini key status (today)", keyStatus()));

        root.addView(Ui.text(this, "--- Sound / vibration at each step (recording starts, sent to the AI, text written, problem) ---"));
        cuesSp = Ui.spinner(this, java.util.Arrays.asList(Cfg.CUE_NAMES), Cfg.cuesMode(this));
        root.addView(cuesSp);

        root.addView(Ui.text(this, "--- Backup of the settings and API keys ---"));
        backupBox = Ui.check(this, "Keep a backup file in the dictionary folder, saved every time I press Save. A new install takes it back by itself (the file holds your API keys, keep it private)", Cfg.autoBackup(this));
        root.addView(backupBox);
        root.addView(Ui.button(this, "Save a backup now", new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    saveSettingsNow();
                    java.io.File f = Backup.save(SettingsActivity.this);
                    Ui.say(SettingsActivity.this, "Backup saved: " + f.getAbsolutePath());
                } catch (Exception e) {
                    Ui.say(SettingsActivity.this, "Could not save the backup: " + e.getMessage());
                }
            }
        }));
        root.addView(Ui.button(this, "Restore the settings from the backup", new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    int n = Backup.restore(SettingsActivity.this);
                    Ui.say(SettingsActivity.this, n + " settings restored");
                    recreate();
                } catch (Exception e) {
                    Ui.say(SettingsActivity.this, "Could not restore: " + e.getMessage());
                }
            }
        }));

        emojiBox = Ui.check(this, "Use the emoji TXT file together with the dictionary in all three languages", Cfg.emojiOn(this));
        root.addView(emojiBox);
        pureBox = Ui.check(this, "Use the pure Urdu TXT file together with the Urdu + English dictionary (Urdu + English mode only)", Cfg.pureUrduOn(this));
        root.addView(pureBox);

        root.addView(Ui.text(this, "Folder of the dictionary TXT files (leave it as it is to use the Dictate Voice Typing folder in Documents):"));
        folderBox = Ui.edit(this, Dict.DEFAULT_DIR);
        folderBox.setText(Cfg.dictFolder(this));
        root.addView(folderBox);

        for (int i = 0; i < Modes.ALL.length; i++) {
            Modes.Mode m = Modes.ALL[i];
            root.addView(Ui.text(this, m.label + ": speech recognition language code (for example " + m.code + ")"));
            codes[i] = Ui.edit(this, m.code);
            codes[i].setText(Cfg.code(this, m));
            root.addView(codes[i]);
            root.addView(Ui.text(this, m.label + ": text added after what you said"));
            puncts[i] = Ui.edit(this, "full stop");
            puncts[i].setText(Cfg.punct(this, m));
            root.addView(puncts[i]);
        }

        root.addView(Ui.button(this, "Save", new View.OnClickListener() {
            @Override public void onClick(View v) {
                save();
                Ui.say(SettingsActivity.this, "Saved");
                finish();
            }
        }));
        setContentView(Ui.scroll(root));
    }

    private void save() {
        saveSettingsNow();
        if (Cfg.autoBackup(this) && Dict.usingMainFolder(this)) {
            try { Backup.save(this); } catch (Exception e) { }
        }
    }

    private void saveSettingsNow() {
        Cfg.setSilence(this, silenceSp.getSelectedItemPosition() + Cfg.SILENCE_MIN);
        Cfg.setSpeakResult(this, speakBox.isChecked());
        Cfg.setAddPunct(this, punctBox.isChecked());
        Cfg.setWrapStartOn(this, wrapStartBox.isChecked());
        Cfg.setGeminiOn(this, geminiBox.isChecked());
        Cfg.setAiProvider(this, providerSp.getSelectedItemPosition());
        Cfg.setGeminiModel(this, Cfg.GEMINI_MODELS[geminiModelSp.getSelectedItemPosition()]);
        for (int i = 0; i < Cfg.GEMINI_KEYS; i++) Cfg.setGeminiKey(this, i, keyBoxes[i].getText().toString());
        Cfg.setGroqModel(this, Cfg.GROQ_MODELS[groqModelSp.getSelectedItemPosition()]);
        Cfg.setGroqKey(this, groqKeyBox.getText().toString());
        Cfg.setOrModel(this, Cfg.OR_MODELS[orModelSp.getSelectedItemPosition()]);
        Cfg.setOrKey(this, orKeyBox.getText().toString());
        Cfg.setWrapEmojiOn(this, wrapEmojiBox.isChecked());
        Cfg.setStopSymOn(this, stopBox.isChecked());
        Cfg.setStopSym(this, Cfg.STOP_SYMBOLS[stopSp.getSelectedItemPosition()][0]);
        Cfg.setWrapEndOn(this, wrapEndBox.isChecked());
        Cfg.setWrapStart(this, Cfg.SYMBOLS[wrapStartSp.getSelectedItemPosition()][0]);
        Cfg.setWrapEnd(this, Cfg.SYMBOLS[wrapEndSp.getSelectedItemPosition()][0]);
        if (pureBox.isChecked() != Cfg.pureUrduOn(this)) {
            Cfg.setPureUrduOn(this, pureBox.isChecked());
            Dict.invalidate();
        }
        if (emojiBox.isChecked() != Cfg.emojiOn(this)) {
            Cfg.setEmojiOn(this, emojiBox.isChecked());
            Dict.invalidate();
        }
        String fo = folderBox.getText().toString().trim();
        if (!fo.equals(Cfg.dictFolder(this))) {
            Cfg.setDictFolder(this, fo.equals(Dict.DEFAULT_DIR) ? "" : fo);
            Dict.invalidate();
        }
        for (int i = 0; i < Modes.ALL.length; i++) {
            Cfg.setCode(this, Modes.ALL[i], codes[i].getText().toString());
            Cfg.setPunct(this, Modes.ALL[i], puncts[i].getText().toString());
        }
            Cfg.setAiFix(this, fixBox.isChecked());
        Cfg.setAiSpokenCode(this, Cfg.SPOKEN_CODES[spokenSp.getSelectedItemPosition()]);
        Cfg.setAiTranslate(this, translateBox.isChecked());
        Cfg.setAiOutCode(this, currentOutCode());
        Cfg.setAiStyle(this, styleSp.getSelectedItemPosition());
        Cfg.setAiNumbers(this, numbersBox.isChecked());
        Cfg.setAiInstr(this, instrBox.getText().toString());
        Cfg.setAiNoise(this, noiseBox.isChecked());
        Cfg.setAiPromptOn(this, promptOnBox.isChecked());
        Cfg.setAiPromptText(this, promptBox.getText().toString());
        Cfg.setCuesMode(this, cuesSp.getSelectedItemPosition());
        Cfg.setAutoBackup(this, backupBox.isChecked());
        Cfg.p(this).edit().putBoolean("settings_saved", true).apply();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // the AI and Translation check boxes of the keyboard may have been changed while this screen was waiting
        try {
            if (geminiBox != null && geminiBox.isChecked() != Cfg.geminiOn(this)) geminiBox.setChecked(Cfg.geminiOn(this));
            if (translateBox != null && translateBox.isChecked() != Cfg.aiTranslate(this)) translateBox.setChecked(Cfg.aiTranslate(this));
            if (noiseBox != null && noiseBox.isChecked() != Cfg.aiNoise(this)) noiseBox.setChecked(Cfg.aiNoise(this));
            if (promptOnBox != null && promptOnBox.isChecked() != Cfg.aiPromptOn(this)) promptOnBox.setChecked(Cfg.aiPromptOn(this));
        } catch (Exception e) { }
    }

    @Override
    protected void onPause() {
        super.onPause();
        save();
    }

    /** Opens a web page (where the API key is made). */
    private View.OnClickListener opener(final String url) {
        return new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)));
                } catch (Exception e) {
                    Ui.say(SettingsActivity.this, "Could not open the browser");
                }
            }
        };
    }

    /** Test button: tries the typed key(s) with the chosen model and shows the result. */
    private View.OnClickListener tester(final int provider) {
        return new View.OnClickListener() {
            @Override public void onClick(View v) {
                final ArrayList<String> keys = new ArrayList<>();
                final String model;
                if (provider == 0) {
                    for (EditText e : keyBoxes) keys.add(e.getText().toString().trim());
                    model = Cfg.GEMINI_MODELS[geminiModelSp.getSelectedItemPosition()];
                } else if (provider == 1) {
                    keys.add(groqKeyBox.getText().toString().trim());
                    model = Cfg.GROQ_MODELS[groqModelSp.getSelectedItemPosition()];
                } else {
                    keys.add(orKeyBox.getText().toString().trim());
                    model = Cfg.OR_MODELS[orModelSp.getSelectedItemPosition()];
                }
                Ui.say(SettingsActivity.this, "Testing, please wait...");
                new Thread(new Runnable() {
                    @Override public void run() {
                        final String report = AiClient.test(SettingsActivity.this, provider, keys, model);
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                try {
                                    new android.app.AlertDialog.Builder(SettingsActivity.this)
                                            .setTitle("Test result").setMessage(report)
                                            .setPositiveButton("OK", null).show();
                                } catch (Exception e) {
                                    Ui.say(SettingsActivity.this, report);
                                }
                            }
                        });
                    }
                }).start();
            }
        };
    }

    /** Shows how many requests every Gemini key had today and which key is in use. */
    private View.OnClickListener keyStatus() {
        return new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    new android.app.AlertDialog.Builder(SettingsActivity.this)
                            .setTitle("Gemini keys (saved keys)")
                            .setMessage(Cfg.keyReport(SettingsActivity.this))
                            .setPositiveButton("OK", null)
                            .setNeutralButton("Reset counters", new android.content.DialogInterface.OnClickListener() {
                                @Override public void onClick(android.content.DialogInterface d, int w) {
                                    Cfg.resetKeyStats(SettingsActivity.this);
                                }
                            }).show();
                } catch (Exception e) {
                    Ui.say(SettingsActivity.this, Cfg.keyReport(SettingsActivity.this));
                }
            }
        };
    }

    private String[] outCodes(boolean translation) { return translation ? Cfg.LANG_CODES : Cfg.TYPE_OFF_CODES; }
    private String[] outNames(boolean translation) { return translation ? Cfg.LANG_NAMES : Cfg.TYPE_OFF_NAMES; }

    /** The language code chosen in the second combo box now. */
    private String currentOutCode() {
        String[] codes = outCodes(outListOn);
        int i = outSp.getSelectedItemPosition();
        return (i >= 0 && i < codes.length) ? codes[i] : "";
    }

    /** Fills the second combo box: with Translation on it has only languages, with Translation off it also has Roman Urdu. */
    private void fillOutSpinner(boolean translation, String wantedCode) {
        String[] names = outNames(translation);
        int sel = Cfg.indexOf(outCodes(translation), wantedCode);
        android.widget.ArrayAdapter<String> a = new android.widget.ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, java.util.Arrays.asList(names));
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        outSp.setAdapter(a);
        outSp.setSelection(sel);
    }
}
