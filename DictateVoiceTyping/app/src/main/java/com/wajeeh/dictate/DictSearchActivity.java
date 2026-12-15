package com.wajeeh.dictate;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

/**
 * Search, edit and delete dictionary words (same way as the extension):
 *  - the lines found are in the combo box; the chosen line is shown in the edit box above it
 *  - edit it, then choose the next line: the edited line gets "[edited]"
 *  - "mark / unmark line for deletion" puts "[delete]" on the chosen line
 *  - "done" saves all edited lines and deletes all marked lines together
 */
public class DictSearchActivity extends Activity {

    private Spinner modeSp, listSp;
    private EditText queryBox, oneEdit;
    private List<String> current = new ArrayList<>();
    private final HashMap<Integer, String> pending = new HashMap<>();
    private final HashSet<Integer> delMark = new HashSet<>();
    private int curIdx = -1;
    private final ArrayList<String> labels = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private String lastQuery = "";
    private Modes.Mode lastMode;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle("Search, edit and delete dictionary words");
        lastMode = Modes.byId(Cfg.getLang(this));
        LinearLayout root = Ui.col(this);

        root.addView(Ui.text(this, "Dictionary:"));
        modeSp = Ui.spinner(this, Modes.labelsAny(), Modes.indexOf(Cfg.getLang(this)));
        root.addView(modeSp);

        queryBox = Ui.edit(this, "Search a word (English, Urdu or Hindi)");
        queryBox.setSingleLine(true);
        root.addView(queryBox);

        root.addView(Ui.button(this, "Search", new View.OnClickListener() {
            @Override public void onClick(View v) { doSearch(); }
        }));

        oneEdit = Ui.edit(this, "Chosen line, edit it here (spoken word=typed word)");
        root.addView(oneEdit);

        adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        listSp = new Spinner(this);
        listSp.setAdapter(adapter);
        listSp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                if (pos == curIdx) return;
                commitCurrent();
                showLine(pos);
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        root.addView(listSp);

        root.addView(Ui.button(this, "Mark / unmark line for deletion", new View.OnClickListener() {
            @Override public void onClick(View v) { mark(); }
        }));
        root.addView(Ui.button(this, "Delete selected line", new View.OnClickListener() {
            @Override public void onClick(View v) { deleteSelected(); }
        }));
        root.addView(Ui.button(this, "Done (save edits and delete marked lines)", new View.OnClickListener() {
            @Override public void onClick(View v) { done(); }
        }));
        root.addView(Ui.button(this, "Close", new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        }));

        fillList(new ArrayList<String>());
        setContentView(Ui.scroll(root));
    }

    private String labelFor(int i) {
        if (delMark.contains(i)) return "[delete] " + current.get(i);
        if (pending.get(i) != null) return "[edited] " + pending.get(i);
        return current.get(i);
    }

    private void updateLabel(int i) {
        if (i >= 0 && i < current.size() && i < labels.size()) {
            labels.set(i, labelFor(i));
            adapter.notifyDataSetChanged();
        }
    }

    // the text of the edit box is kept for line curIdx (shown with [edited] in the combo box)
    private void commitCurrent() {
        int i = curIdx;
        if (i < 0 || i >= current.size()) return;
        if (delMark.contains(i)) return;
        String t = Dict.normLine(oneEdit.getText().toString());
        String np = null;
        if (!t.isEmpty() && !t.equals(current.get(i))) np = t;
        String old = pending.get(i);
        boolean same = (old == null && np == null) || (old != null && old.equals(np));
        if (!same) {
            if (np == null) pending.remove(i); else pending.put(i, np);
            updateLabel(i);
        }
    }

    private void showLine(int i) {
        curIdx = i;
        if (i >= 0 && i < current.size()) {
            String p = pending.get(i);
            oneEdit.setText(p != null ? p : current.get(i));
        } else {
            oneEdit.setText("");
        }
    }

    private void fillList(List<String> lines) {
        current = lines;
        pending.clear();
        delMark.clear();
        curIdx = -1;
        labels.clear();
        if (lines.isEmpty()) labels.add("no line");
        else labels.addAll(lines);
        adapter.notifyDataSetChanged();
        try { listSp.setSelection(0); } catch (Exception e) { }
        showLine(0);
    }

    private void doSearch() {
        String text = Dict.trim(queryBox.getText().toString());
        if (text.isEmpty()) {
            Ui.say(this, "Type a word to search");
            return;
        }
        lastQuery = text;
        lastMode = Modes.ANY[modeSp.getSelectedItemPosition()];
        List<String> res = Dict.search(this, text, lastMode);
        fillList(res);
        if (res.isEmpty()) Ui.say(this, "No line found");
        else if (res.size() >= 300) Ui.say(this, "300 lines found, showing the first 300, type more letters to narrow down");
        else if (res.size() == 1) Ui.say(this, "1 line found");
        else Ui.say(this, res.size() + " lines found");
    }

    private void refresh() {
        fillList(Dict.search(this, lastQuery, lastMode));
    }

    private void mark() {
        if (current.isEmpty()) {
            Ui.say(this, "No line");
            return;
        }
        int i = listSp.getSelectedItemPosition();
        if (i < 0 || i >= current.size()) return;
        if (i == curIdx) commitCurrent();
        if (delMark.contains(i)) {
            delMark.remove(i);
            updateLabel(i);
            Ui.say(this, "Deletion mark removed");
        } else {
            delMark.add(i);
            updateLabel(i);
            Ui.say(this, "Marked for deletion");
        }
    }

    private void deleteSelected() {
        if (current.isEmpty()) {
            Ui.say(this, "Nothing to delete");
            return;
        }
        int i = listSp.getSelectedItemPosition();
        if (i < 0 || i >= current.size()) return;
        Dict.Result r = Dict.deleteLine(this, lastMode, current.get(i));
        if (r.ok) {
            Ui.say(this, "Deleted from the dictionary file");
            refresh();
        } else {
            Ui.say(this, "Delete failed, " + r.info);
        }
    }

    private void done() {
        if (current.isEmpty()) {
            Ui.say(this, "No lines to save");
            return;
        }
        commitCurrent();
        ArrayList<String[]> changes = new ArrayList<>();
        int deleted = 0, edited = 0;
        for (int i = 0; i < current.size(); i++) {
            if (delMark.contains(i)) {
                changes.add(new String[]{current.get(i), null});
                deleted++;
            } else if (pending.get(i) != null) {
                if (!Dict.isValidWordLine(pending.get(i))) {
                    Ui.say(this, "Line " + (i + 1) + " is not correct. It must be like: spoken word equals typed word");
                    return;
                }
                changes.add(new String[]{current.get(i), pending.get(i)});
                edited++;
            }
        }
        if (changes.isEmpty()) {
            Ui.say(this, "No change");
            return;
        }
        Dict.Result r = Dict.applyLineChanges(this, lastMode, changes);
        if (r.ok) {
            StringBuilder sb = new StringBuilder();
            if (edited > 0) sb.append(edited).append(" lines edited");
            if (deleted > 0) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(deleted).append(" lines deleted");
            }
            Ui.say(this, sb.toString());
            refresh();
        } else {
            Ui.say(this, "Save failed, " + r.info);
        }
    }
}
