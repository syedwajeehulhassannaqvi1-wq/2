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
    private static final int REQ_EMOJI = 77;
    private Spinner langSp, fileSp, emojiSp, pureSp;
    private final ArrayList<String> fileNames = new ArrayList<>();
    private final ArrayList<String> emojiNames = new ArrayList<>();
    private final ArrayList<String> pureNames = new ArrayList<>();
    private Modes.Mode importTarget = Modes.EMOJI;
    private boolean filling = false;
    private boolean askedMic = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle("Dictate Voice Typing");
        LinearLayout root = Ui.col(this);

        status = Ui.text(this, "");
        root.addView(status);

        root.addView(Ui.button(this, "Turn on the Dictate keyboard", new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
                    Ui.say(MainActivity.this, "Find Dictate Voice Typing keyboard in the list and turn it on");
                } catch (Exception e) {
                    Ui.say(MainActivity.this, "Could not open the keyboard settings");
                }
            }
        }));
        root.addView(Ui.button(this, "Choose the Dictate keyboard to type with", new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    ((android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE)).showInputMethodPicker();
                } catch (Exception e) {
                    Ui.say(MainActivity.this, "Could not open the keyboard list");
                }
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

        root.addView(Ui.text(this, "Emoji TXT file (used together with the dictionary in all three languages):"));
        emojiSp = new Spinner(this);
        emojiSp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                if (filling || pos < 0 || pos >= emojiNames.size()) return;
                Cfg.setFileName(MainActivity.this, Modes.EMOJI, emojiNames.get(pos));
                Dict.invalidate();
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        root.addView(emojiSp);
        root.addView(Ui.button(this, "Import emoji file from the phone", new View.OnClickListener() {
            @Override public void onClick(View v) { pickEmojiFile(Modes.EMOJI); }
        }));

        root.addView(Ui.text(this, "Pure Urdu TXT file (used together with the Urdu + English dictionary and the emoji file, when the language is Urdu + English):"));
        pureSp = new Spinner(this);
        pureSp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                if (filling || pos < 0 || pos >= pureNames.size()) return;
                Cfg.setFileName(MainActivity.this, Modes.URDU_PURE, pureNames.get(pos));
                Dict.invalidate();
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        root.addView(pureSp);
        root.addView(Ui.button(this, "Import pure Urdu file from the phone", new View.OnClickListener() {
            @Override public void onClick(View v) { pickEmojiFile(Modes.URDU_PURE); }
        }));

        root.addView(Ui.button(this, "Add word to dictionary", new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, AddWordActivity.class)); }
        }));
        root.addView(Ui.button(this, "Search, edit and delete dictionary words", new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, DictSearchActivity.class)); }
        }));
        root.addView(Ui.button(this, "Dictionary files location", new View.OnClickListener() {
            @Override public void onClick(View v) { showLocation(); }
        }));
        root.addView(Ui.button(this, "Typing box (voice typing inside the app)", new View.OnClickListener() {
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
        if (Backup.autoRestoreIfFresh(this)) Ui.say(this, "Your settings were restored from the backup file");
        Dict.ensureDefaults(this);
        fillFiles();
        refreshStatus();
    }

    /** The Dictate keyboard is switched on in the phone's keyboard list. */
    private boolean keyboardOn() {
        try {
            android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            for (android.view.inputmethod.InputMethodInfo i : imm.getEnabledInputMethodList()) {
                if (getPackageName().equals(i.getPackageName())) return true;
            }
        } catch (Exception e) { }
        return false;
    }

    /** The Dictate keyboard is the keyboard in use now. */
    private boolean keyboardSelected() {
        try {
            String d = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
            return d != null && d.startsWith(getPackageName() + "/");
        } catch (Exception e) { }
        return false;
    }

    private void refreshStatus() {
        boolean mic = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        boolean files = Dict.hasStorageAccess(this);
        StringBuilder sb = new StringBuilder();
        sb.append("Dictate keyboard: ").append(!keyboardOn() ? "OFF, turn it on with the first button"
                : (keyboardSelected() ? "ON and in use" : "ON, choose it with the second button")).append("\n");
        sb.append("Microphone: ").append(mic ? "allowed" : "not allowed yet").append("\n");
        sb.append("Dictionary folder: ").append(Dict.dir(this).getAbsolutePath()).append("\n");
        if (!files) {
            sb.append("File access is not allowed yet, so the dictionary files are in the app's own folder. Use the third button to allow it, then the Dictate Voice Typing folder in the phone's Documents is used for all the TXT files.");
        } else if (!Dict.usingMainFolder(this)) {
            sb.append("The main dictionary folder could not be opened, so the app's own folder is used. Check the folder path in Settings.");
        }
        status.setText(sb.toString());
    }

    private void fillFiles() {
        filling = true;
        try {
            Modes.Mode m = Modes.ALL[langSp.getSelectedItemPosition()];
            fillOne(fileSp, fileNames, Cfg.fileName(this, m));
            fillOne(emojiSp, emojiNames, Cfg.fileName(this, Modes.EMOJI));
            fillOne(pureSp, pureNames, Cfg.fileName(this, Modes.URDU_PURE));
        } finally {
            filling = false;
        }
    }

    private void fillOne(Spinner sp, ArrayList<String> names, String cur) {
        names.clear();
        names.addAll(Dict.listTxt(this));
        List<String> shown = new ArrayList<>();
        for (String n : names) shown.add(n);
        if (!names.contains(cur)) {
            names.add(0, cur);
            shown.add(0, cur + " (not found)");
        }
        android.widget.ArrayAdapter<String> a = new android.widget.ArrayAdapter<>(this, android.R.layout.simple_spinner_item, shown);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(a);
        sp.setSelection(Math.max(0, names.indexOf(cur)));
    }

    // ================== Import the emoji file ==================
    private void pickEmojiFile(Modes.Mode target) {
        importTarget = target;
        try {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("*/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(Intent.createChooser(i, target == Modes.EMOJI ? "Choose your emoji TXT file" : "Choose your pure Urdu TXT file"), REQ_EMOJI);
        } catch (Exception e) {
            Ui.say(this, "Could not open the file chooser");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_EMOJI && res == RESULT_OK && data != null && data.getData() != null) {
            importEmojiFile(data.getData());
        }
    }

    /** Copies the chosen TXT file into the dictionary folder and uses it as the emoji file. */
    private void importEmojiFile(Uri uri) {
        try {
            String name = null;
            android.database.Cursor cur = null;
            try {
                cur = getContentResolver().query(uri, null, null, null, null);
                if (cur != null && cur.moveToFirst()) {
                    int ix = cur.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                    if (ix >= 0) name = cur.getString(ix);
                }
            } catch (Exception e) {
            } finally {
                if (cur != null) cur.close();
            }
            if (name == null || name.trim().isEmpty()) name = importTarget.file;
            name = name.replace("/", "").replace("\\", "").trim();
            if (!name.toLowerCase().endsWith(".txt")) name = name + ".txt";

            java.io.InputStream in = getContentResolver().openInputStream(uri);
            if (in == null) {
                Ui.say(this, "Could not read the chosen file");
                return;
            }
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            byte[] b = bo.toByteArray();
            String cs = "UTF-8";
            if (b.length >= 2 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xFE) cs = "UTF-16LE";
            else if (b.length >= 2 && (b[0] & 0xFF) == 0xFE && (b[1] & 0xFF) == 0xFF) cs = "UTF-16BE";
            String text = new String(b, cs);
            if (text.startsWith("\uFEFF")) text = text.substring(1);
            if (Dict.trim(text).isEmpty()) {
                Ui.say(this, "The chosen file is empty");
                return;
            }

            java.io.File target = new java.io.File(Dict.dir(this), name);
            if (target.exists()) {
                String old = Dict.readFile(target);
                if (old != null) Dict.writeFile(new java.io.File(target.getAbsolutePath() + ".bak"), old, false);
            }
            if (!Dict.writeFile(target, text, false)) {
                Ui.say(this, "Could not copy the file into the dictionary folder");
                return;
            }
            Cfg.setFileName(this, importTarget, name);
            if (importTarget == Modes.EMOJI) Cfg.setEmojiOn(this, true);
            else Cfg.setPureUrduOn(this, true);
            Dict.invalidate();
            fillFiles();
            if (importTarget == Modes.EMOJI) Ui.say(this, "Emoji file ready: " + name + ". It is used with all three languages");
            else Ui.say(this, "Pure Urdu file ready: " + name + ". It is used in the Urdu + English language");
        } catch (Exception e) {
            Ui.say(this, "Could not import the file");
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
        sb.append("Pure Urdu file (Urdu + English): ").append(Dict.fileFor(this, Modes.URDU_PURE).getAbsolutePath()).append("\n");
        sb.append("Emoji file (all languages): ").append(Dict.fileFor(this, Modes.EMOJI).getAbsolutePath()).append("\n");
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
