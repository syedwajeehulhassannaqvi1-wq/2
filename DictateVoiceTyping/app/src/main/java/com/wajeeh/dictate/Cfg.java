package com.wajeeh.dictate;

import android.content.Context;
import android.content.SharedPreferences;

/** All saved settings. */
final class Cfg {
    private Cfg() {}

    static final int SILENCE_MIN = 1, SILENCE_MAX = 30, SILENCE_DEFAULT = 5;

    static SharedPreferences p(Context c) {
        return c.getApplicationContext().getSharedPreferences("typing_plugin", 0);
    }

    static String getLang(Context c) {
        String v = p(c).getString("lang", "");
        if (Modes.byId(v) != null) return v;
        // names saved by older versions are moved to the new modes
        if (v.equals("roman_urdu")) { setLang(c, "english"); return "english"; }
        if (v.equals("urdu")) { setLang(c, "urdu_english"); return "urdu_english"; }
        if (v.equals("hindi")) { setLang(c, "hindi_english"); return "hindi_english"; }
        return Modes.ALL[0].id;
    }

    static void setLang(Context c, String id) {
        p(c).edit().putString("lang", id).apply();
    }

    static int silence(Context c) {
        int v = SILENCE_DEFAULT;
        try { v = Integer.parseInt(p(c).getString("silence", String.valueOf(SILENCE_DEFAULT))); } catch (Exception e) { }
        if (v < SILENCE_MIN) v = SILENCE_MIN;
        if (v > SILENCE_MAX) v = SILENCE_MAX;
        return v;
    }

    static void setSilence(Context c, int v) {
        p(c).edit().putString("silence", String.valueOf(v)).apply();
    }

    static String lastHeard(Context c) { return p(c).getString("last_heard", ""); }
    static void setLastHeard(Context c, String s) { p(c).edit().putString("last_heard", s).apply(); }

    // which TXT file a language uses (default = its standard file)
    static String fileName(Context c, Modes.Mode m) {
        String v = p(c).getString("dfile_" + m.id, "");
        return v.isEmpty() ? m.file : v;
    }
    static void setFileName(Context c, Modes.Mode m, String name) {
        p(c).edit().putString("dfile_" + m.id, name).apply();
    }

    // folder of the dictionary TXT files (default = the same folder the Lua plugin uses)
    static String dictFolder(Context c) {
        String v = p(c).getString("dict_folder", "").trim();
        return v.isEmpty() ? Dict.DEFAULT_DIR : v;
    }
    static void setDictFolder(Context c, String v) {
        p(c).edit().putString("dict_folder", v == null ? "" : v.trim()).apply();
    }

    static String code(Context c, Modes.Mode m) {
        String v = p(c).getString("code_" + m.id, "").trim();
        return v.isEmpty() ? m.code : v;
    }
    static void setCode(Context c, Modes.Mode m, String v) {
        p(c).edit().putString("code_" + m.id, v == null ? "" : v.trim()).apply();
    }

    static String punct(Context c, Modes.Mode m) {
        return p(c).getString("punct_" + m.id, m.punct);
    }
    static void setPunct(Context c, Modes.Mode m, String v) {
        p(c).edit().putString("punct_" + m.id, v == null ? "" : v).apply();
    }

    static boolean showAlways(Context c) { return p(c).getBoolean("show_always", false); }
    static void setShowAlways(Context c, boolean b) { p(c).edit().putBoolean("show_always", b).apply(); }

    static boolean speakResult(Context c) { return p(c).getBoolean("speak_result", true); }
    static void setSpeakResult(Context c, boolean b) { p(c).edit().putBoolean("speak_result", b).apply(); }

    static boolean addPunct(Context c) { return p(c).getBoolean("add_punct", true); }
    static void setAddPunct(Context c, boolean b) { p(c).edit().putBoolean("add_punct", b).apply(); }

    // button position (dp)
    static int kbGap(Context c) { return p(c).getInt("kb_gap", 8); }
    static void setKbGap(Context c, int v) { p(c).edit().putInt("kb_gap", v).apply(); }
    static int bottomOffset(Context c) { return p(c).getInt("bottom_offset", 130); }
    static void setBottomOffset(Context c, int v) { p(c).edit().putInt("bottom_offset", v).apply(); }
}
