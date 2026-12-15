package com.wajeeh.dictate;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * A backup of all the settings and API keys in one file inside the dictionary folder
 * (Documents/Dictate Voice Typing), which stays on the phone when the app is removed.
 * A new install restores it by itself.
 */
final class Backup {

    static final String FILE = "DictateVoiceTyping_settings_backup.json";

    private Backup() { }

    static File file(Context c) {
        return new File(Dict.dir(c), FILE);
    }

    static boolean exists(Context c) {
        try { return file(c).isFile(); } catch (Exception e) { return false; }
    }

    private static boolean skip(String k) {
        return k.startsWith("gstat_") || k.equals("or_audio_cache") || k.equals("or_audio_cache_time")
                || k.equals("settings_saved");
    }

    /** Writes the backup. Returns the file. */
    static File save(Context c) throws Exception {
        JSONObject vals = new JSONObject();
        for (Map.Entry<String, ?> e : Cfg.p(c).getAll().entrySet()) {
            String k = e.getKey();
            Object v = e.getValue();
            if (skip(k) || v == null) continue;
            JSONObject o = new JSONObject();
            if (v instanceof Boolean) { o.put("t", "b"); o.put("v", ((Boolean) v).booleanValue()); }
            else if (v instanceof Integer) { o.put("t", "i"); o.put("v", ((Integer) v).intValue()); }
            else if (v instanceof Long) { o.put("t", "l"); o.put("v", ((Long) v).longValue()); }
            else if (v instanceof Float) { o.put("t", "f"); o.put("v", ((Float) v).doubleValue()); }
            else if (v instanceof String) { o.put("t", "s"); o.put("v", (String) v); }
            else if (v instanceof Set) {
                JSONArray a = new JSONArray();
                for (Object x : (Set<?>) v) a.put(String.valueOf(x));
                o.put("t", "set");
                o.put("v", a);
            } else continue;
            vals.put(k, o);
        }
        JSONObject root = new JSONObject();
        root.put("app", "DictateVoiceTyping");
        root.put("format", 1);
        root.put("values", vals);
        File f = file(c);
        File parent = f.getParentFile();
        if (parent != null) parent.mkdirs();
        FileOutputStream os = new FileOutputStream(f, false);
        try {
            os.write(root.toString(1).getBytes("UTF-8"));
        } finally {
            os.close();
        }
        return f;
    }

    /** Reads the backup and puts every setting back. Returns how many settings were restored. */
    static int restore(Context c) throws Exception {
        File f = file(c);
        if (!f.isFile()) throw new Exception("No backup file found in " + f.getParent());
        FileInputStream is = new FileInputStream(f);
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
        } finally {
            is.close();
        }
        JSONObject root = new JSONObject(bo.toString("UTF-8"));
        JSONObject vals = root.getJSONObject("values");
        SharedPreferences.Editor ed = Cfg.p(c).edit();
        int count = 0;
        Iterator<String> it = vals.keys();
        while (it.hasNext()) {
            String k = it.next();
            JSONObject o = vals.getJSONObject(k);
            String t = o.optString("t", "");
            if (t.equals("b")) ed.putBoolean(k, o.getBoolean("v"));
            else if (t.equals("i")) ed.putInt(k, o.getInt("v"));
            else if (t.equals("l")) ed.putLong(k, o.getLong("v"));
            else if (t.equals("f")) ed.putFloat(k, (float) o.getDouble("v"));
            else if (t.equals("s")) ed.putString(k, o.getString("v"));
            else if (t.equals("set")) {
                JSONArray a = o.getJSONArray("v");
                Set<String> s = new HashSet<>();
                for (int i = 0; i < a.length(); i++) s.add(a.getString(i));
                ed.putStringSet(k, s);
            } else continue;
            count++;
        }
        ed.putBoolean("settings_saved", true);
        ed.commit();
        Dict.invalidate();
        return count;
    }

    /** A new install (nothing saved yet) takes the backup by itself when the dictionary folder has one. */
    static boolean autoRestoreIfFresh(Context c) {
        try {
            if (Cfg.p(c).getBoolean("settings_saved", false)) return false;
            if (!Dict.usingMainFolder(c)) return false;
            if (!exists(c)) return false;
            restore(c);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
