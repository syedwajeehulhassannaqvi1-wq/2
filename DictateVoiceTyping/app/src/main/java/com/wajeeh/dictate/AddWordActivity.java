package com.wajeeh.dictate;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;

public class AddWordActivity extends Activity {

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle("Add word to dictionary");
        LinearLayout root = Ui.col(this);
        root.addView(Ui.text(this, "Dictionary:"));
        final Spinner modeSp = Ui.spinner(this, Modes.labelsAny(), Modes.indexOf(Cfg.getLang(this)));
        root.addView(modeSp);
        root.addView(Ui.text(this, "Last heard by the speech engine: " + Cfg.lastHeard(this)));
        final EditText u = Ui.edit(this, "Word as typed by voice (Urdu, Hindi or English spelling)");
        root.addView(u);
        final EditText e = Ui.edit(this, "Word to type instead (English, the correct Urdu / Hindi word, or an emoji)");
        root.addView(e);
        root.addView(Ui.button(this, "Save", new View.OnClickListener() {
            @Override public void onClick(View v) {
                String k = Dict.trim(u.getText().toString());
                String w = Dict.trim(e.getText().toString());
                if (k.isEmpty() || w.isEmpty()) {
                    Ui.say(AddWordActivity.this, "Fill both boxes");
                    return;
                }
                Modes.Mode m = Modes.ANY[modeSp.getSelectedItemPosition()];
                boolean inFile = Dict.saveCustomWord(AddWordActivity.this, m, k, w);
                if (inFile) {
                    Ui.say(AddWordActivity.this, "Saved in dictionary file");
                    u.setText("");
                    e.setText("");
                } else {
                    Ui.say(AddWordActivity.this, "Could not write the dictionary TXT file. The word is kept in app storage only and moves to the TXT file when the file can be written");
                }
            }
        }));
        root.addView(Ui.button(this, "Close", new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        }));
        setContentView(Ui.scroll(root));
    }
}
