package com.wajeeh.dictate;

import android.content.Context;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** Small helpers to build the screens in code. */
final class Ui {
    private Ui() {}

    static int dp(Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        int p = dp(c, 12);
        l.setPadding(p, p, p, p);
        return l;
    }

    static ScrollView scroll(View child) {
        ScrollView s = new ScrollView(child.getContext());
        s.setFillViewport(true);
        s.addView(child);
        return s;
    }

    static TextView text(Context c, String t) {
        TextView v = new TextView(c);
        v.setText(t);
        v.setTextSize(16);
        int p = dp(c, 6);
        v.setPadding(0, p, 0, 0);
        return v;
    }

    static Button button(Context c, String t, View.OnClickListener l) {
        Button b = new Button(c);
        b.setText(t);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }

    static EditText edit(Context c, String hint) {
        EditText e = new EditText(c);
        e.setHint(hint);
        return e;
    }

    static CheckBox check(Context c, String t, boolean on) {
        CheckBox b = new CheckBox(c);
        b.setText(t);
        b.setChecked(on);
        return b;
    }

    static Spinner spinner(Context c, List<String> items, int sel) {
        Spinner sp = new Spinner(c);
        ArrayAdapter<String> a = new ArrayAdapter<>(c, android.R.layout.simple_spinner_item, items);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(a);
        if (sel >= 0 && sel < items.size()) sp.setSelection(sel);
        return sp;
    }

    /** Toast: TalkBack and Jieshuo read it out. */
    static void say(Context c, String msg) {
        Toast.makeText(c, msg, Toast.LENGTH_LONG).show();
    }
}
