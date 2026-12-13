package com.wajeeh.dictate;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    private TextView status;
    private Spinner langSp, fileSp;
    private final ArrayList<String> fileNames = new ArrayList<>();
    private boolean filling = false;
    private boolean askedMic = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle("Dictate Voice Typing");
        LinearLayout root = Ui.col(this);

        status = Ui.text(this, "");
        root.addView(status);

        root.addView(Ui.button(this, "Turn on the Dictate accessibility service", new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                Ui.say(MainActivity.this, "Find Dictate Voice Typing in the list, open it and turn it on");
            }
        }));
        root.addView(Ui.button(this, "Allow microphone", new View.OnClickListener() {
            @Override public void onClick(View v) { askMic(); }
        }));
        root.addView(Ui.button(this, "Allow access to all files (needed for the dictionary folder)", new View.OnClickListener() {
            @Override public void onClick(View v) { askStorage(); }
        }));

        root.addView(Ui.text(this, "Typing language:"));
        langSp = Ui.spinner(this, Modes.labels(), Modes.indexOf(Cfg.getLang(this)));
        langSp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                if (filling) return;
                Cfg.setLang(MainActivity.this, Modes.ALL[pos].id);
                fillFiles();
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        root.addView(langSp);

        root.addView(Ui.text(this, "Dictionary TXT file used for this language:"));
        fileSp = new Spinner(this);
        fileSp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                if (filling || pos < 0 || pos >= fileNames.size()) return;
                Modes.Mode m = Modes.ALL[langSp.getSelectedItemPosition()];
                Cfg.setFileName(MainActivity.this, m, fileNames.get(pos));
                Dict.invalidate();
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        root.addView(fileSp);

        root.addView(Ui.button(this, "Add word to dictionary", new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, AddWordActivity.class)); }
        }));
        root.addView(Ui.button(this, "Search, edit and delete dictionary words", new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, DictSearchActivity.class)); }
        }));
        root.addView(Ui.button(this, "Dictionary files location", new View.OnClickListener() {
            @Override public void onClick(View v) { showLocation(); }
        }));
        root.addView(Ui.button(this, "Typing box (voice typing without the service)", new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(MainActivity.this, TypingBoxActivity.class);
                i.putExtra("auto", false);
                startActivity(i);
            }
        }));
        root.addView(Ui.button(this, "Settings", new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, SettingsActivity.class)); }
        }));

        setContentView(Ui.scroll(root));
        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent i) {
        if (i != null && i.getBooleanExtra("ask_mic", false) && !askedMic) {
            askedMic = true;
            askMic();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        Dict.ensureDefaults(this);
        fillFiles();
        refreshStatus();
    }

    private boolean serviceOn() {
        try {
            String s = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (s != null && s.contains(getPackageName() + "/")) return true;
        } catch (Exception e) { }
        return DictateService.instance != null;
    }

    private void refreshStatus() {
        boolean mic = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        boolean files = Dict.hasStorageAccess(this);
        StringBuilder sb = new StringBuilder();
        sb.append("Accessibility service: ").append(serviceOn() ? "ON" : "OFF, turn it on with the first button").append("\n");
        sb.append("Microphone: ").append(mic ? "allowed" : "not allowed yet").append("\n");
        sb.append("Dictionary folder: ").append(Dict.dir(this).getAbsolutePath()).append("\n");
        if (!files) {
            sb.append("File access is not allowed yet, so the dictionary files are in the app's own folder. Use the third button to allow it, then your existing dictionary files in the main folder are used.");
        } else if (!Dict.usingMainFolder(this)) {
            sb.append("The main dictionary folder could not be opened, so the app's own folder is used. Check the folder path in Settings.");
        }
        status.setText(sb.toString());
    }

    private void fillFiles() {
        filling = true;
        try {
            Modes.Mode m = Modes.ALL[langSp.getSelectedItemPosition()];
            String cur = Cfg.fileName(this, m);
            fileNames.clear();
            fileNames.addAll(Dict.listTxt(this));
            List<String> shown = new ArrayList<>();
            for (String n : fileNames) shown.add(n);
            if (!fileNames.contains(cur)) {
                fileNames.add(0, cur);
                shown.add(0, cur + " (not found)");
            }
            android.widget.ArrayAdapter<String> a = new android.widget.ArrayAdapter<>(this, android.R.layout.simple_spinner_item, shown);
            a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            fileSp.setAdapter(a);
            fileSp.setSelection(Math.max(0, fileNames.indexOf(cur)));
        } finally {
            filling = false;
        }
    }

    private void askMic() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            Ui.say(this, "Microphone is already allowed");
            return;
        }
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
    }

    private void askStorage() {
        if (Dict.hasStorageAccess(this)) {
            Ui.say(this, "File access is already allowed");
            return;
        }
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Exception e) {
                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            }
            Ui.say(this, "Turn on Allow access to manage all files, then come back");
        } else {
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE, Manifest.permission.READ_EXTERNAL_STORAGE}, 2);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        Dict.ensureDefaults(this);
        fillFiles();
        refreshStatus();
    }

    private void showLocation() {
        StringBuilder sb = new StringBuilder();
        sb.append("Main folder: ").append(Cfg.dictFolder(this)).append("\n");
        sb.append("Folder in use now: ").append(Dict.dir(this).getAbsolutePath()).append("\n");
        for (Modes.Mode m : Modes.ALL) {
            sb.append(m.label).append(": ").append(Dict.fileFor(this, m).getAbsolutePath()).append("\n");
        }
        final EditText box = new EditText(this);
        box.setText(sb.toString());
        new AlertDialog.Builder(this)
                .setTitle("Dictionary files location")
                .setView(box)
                .setPositiveButton("Copy path", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                        cm.setPrimaryClip(ClipData.newPlainText("path", box.getText().toString()));
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }
}
