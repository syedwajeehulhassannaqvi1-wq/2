package com.wajeeh.dictate;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;

public class SettingsActivity extends Activity {

    private Spinner silenceSp;
    private CheckBox alwaysBox, speakBox, punctBox;
    private SeekBar gapBar, bottomBar;
    private TextView gapLabel, bottomLabel;
    private EditText folderBox;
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

        alwaysBox = Ui.check(this, "Always show the Dictate button (otherwise only when a typing field or the keyboard is open)", Cfg.showAlways(this));
        root.addView(alwaysBox);
        speakBox = Ui.check(this, "Read out the recognized text after typing", Cfg.speakResult(this));
        root.addView(speakBox);
        punctBox = Ui.check(this, "Add the full stop after the typed text", Cfg.addPunct(this));
        root.addView(punctBox);

        gapLabel = Ui.text(this, "");
        root.addView(gapLabel);
        gapBar = new SeekBar(this);
        gapBar.setMax(200);
        gapBar.setProgress(Cfg.kbGap(this));
        root.addView(gapBar);
        bottomLabel = Ui.text(this, "");
        root.addView(bottomLabel);
        bottomBar = new SeekBar(this);
        bottomBar.setMax(500);
        bottomBar.setProgress(Cfg.bottomOffset(this));
        root.addView(bottomBar);
        SeekBar.OnSeekBarChangeListener l = new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) { labels(); }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        };
        gapBar.setOnSeekBarChangeListener(l);
        bottomBar.setOnSeekBarChangeListener(l);
        labels();

        root.addView(Ui.text(this, "Folder of the dictionary TXT files (leave it as it is to use the same folder as the Lua plugin):"));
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

    private void labels() {
        gapLabel.setText("Height above the keyboard: " + gapBar.getProgress() + " dp");
        bottomLabel.setText("Height from the bottom when the keyboard is closed: " + bottomBar.getProgress() + " dp");
    }

    private void save() {
        Cfg.setSilence(this, silenceSp.getSelectedItemPosition() + Cfg.SILENCE_MIN);
        Cfg.setShowAlways(this, alwaysBox.isChecked());
        Cfg.setSpeakResult(this, speakBox.isChecked());
        Cfg.setAddPunct(this, punctBox.isChecked());
        Cfg.setKbGap(this, gapBar.getProgress());
        Cfg.setBottomOffset(this, bottomBar.getProgress());
        String fo = folderBox.getText().toString().trim();
        if (!fo.equals(Cfg.dictFolder(this))) {
            Cfg.setDictFolder(this, fo.equals(Dict.DEFAULT_DIR) ? "" : fo);
            Dict.invalidate();
        }
        for (int i = 0; i < Modes.ALL.length; i++) {
            Cfg.setCode(this, Modes.ALL[i], codes[i].getText().toString());
            Cfg.setPunct(this, Modes.ALL[i], puncts[i].getText().toString());
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        save();
    }
}
