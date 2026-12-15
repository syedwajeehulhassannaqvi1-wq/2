package com.wajeeh.dictate;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Environment;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

/**
 * Dictionary files (TXT, one per language) and the word correction.
 * Works like the Lua extension: "spoken word=typed word", several spoken spellings with |,
 * lines starting with # are comments, English / Urdu / Hindi on both sides of the = sign.
 */
final class Dict {
    private Dict() {}

    /** The app's own folder inside the phone's Documents folder. It can be changed in Settings. */
    static final String DEFAULT_DIR = "/storage/emulated/0/Documents/Dictate Voice Typing/";
    static final String APP_FOLDER = "Dictate Voice Typing";

    private static final HashMap<String, String> dict = new HashMap<>();
    private static final HashMap<String, String> dictNS = new HashMap<>();
    // the emoji file: read together with the dictionary of every language
    private static final HashMap<String, String> emo = new HashMap<>();
    private static final HashMap<String, String> emoNS = new HashMap<>();
    // the pure Urdu file: read together with the Urdu + English dictionary (Urdu + English mode only)
    private static final HashMap<String, String> pur = new HashMap<>();
    private static final HashMap<String, String> purNS = new HashMap<>();
    private static final int K_DICT = 0, K_EMOJI = 1, K_PURE = 2;
    private static int maxKeyWords = 4;
    private static String loadedStamp = null;

    // ================== Folder and files ==================
    static boolean hasStorageAccess(Context c) {
        if (Build.VERSION.SDK_INT >= 30) return Environment.isExternalStorageManager();
        return c.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    /** The app's own folder, used when the main dictionary folder can not be used. */
    static File appDir(Context c) {
        File base = c.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS);
        if (base == null) base = c.getFilesDir();
        File d = new File(base, APP_FOLDER);
        d.mkdirs();
        return d;
    }

    /** The dictionary folder (default: Documents/Dictate Voice Typing) when the phone allows it, otherwise the app's own folder. */
    static File dir(Context c) {
        if (hasStorageAccess(c)) {
            try {
                File d = new File(Cfg.dictFolder(c));
                if (d.isDirectory() || d.mkdirs()) {
                    if (d.canWrite()) return d;
                }
            } catch (Exception e) { }
        }
        return appDir(c);
    }

    /** True when the files are in the real dictionary folder (not in the app's own folder). */
    static boolean usingMainFolder(Context c) {
        try {
            return dir(c).getAbsolutePath().equals(new File(Cfg.dictFolder(c)).getAbsolutePath());
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean hasText(String s) {
        return s != null && !trim(s).isEmpty();
    }

    /** Creates the TXT file of a language with the small starter list (only used when it is missing or empty). */
    static File createDictionaryFile(Context c, Modes.Mode m) {
        File f = fileFor(c, m);
        // the person's own file is NEVER overwritten: only a missing or really empty (0 bytes) file gets the starter list
        if (f.exists() && f.length() > 0) return null;
        // the main folder is not available (no file access yet): do not scatter starter files in the app's own folder,
        // the built in words are used from memory and added words wait in the app storage until the real folder opens
        if (!usingMainFolder(c)) return null;
        if (writeFile(f, m.defaults, false) && f.exists()) return f;
        return null;
    }

    /** Creates the TXT files that are missing or empty. Existing files are never touched. */
    static void ensureDefaults(Context c) {
        try {
            for (Modes.Mode m : Modes.ANY) {
                if (m == Modes.EMOJI && !Cfg.emojiOn(c)) continue;
                if (m == Modes.URDU_PURE && !Cfg.pureUrduOn(c)) continue;
                File f = fileFor(c, m);
                if (f.exists() && f.length() > 0) continue;   // the person's file: never touched
                createDictionaryFile(c, m);
            }
        } catch (Exception e) { }
    }

    /** All TXT files in the folder (the user can put his own files there). */
    static List<String> listTxt(Context c) {
        ArrayList<String> out = new ArrayList<>();
        try {
            File[] fs = dir(c).listFiles();
            if (fs != null) {
                for (File f : fs) {
                    String n = f.getName();
                    if (f.isFile() && n.toLowerCase().endsWith(".txt")) out.add(n);
                }
            }
        } catch (Exception e) { }
        java.util.Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    static File fileFor(Context c, Modes.Mode m) {
        String name = Cfg.fileName(c, m).replace("/", "").replace("\\", "");
        return new File(dir(c), name);
    }

    static boolean writeFile(File f, String text, boolean append) {
        try {
            File p = f.getParentFile();
            if (p != null) p.mkdirs();
            FileOutputStream fos = new FileOutputStream(f, append);
            OutputStreamWriter w = new OutputStreamWriter(fos, "UTF-8");
            w.write(text);
            w.flush();
            w.close();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    static String readFile(File f) {
        try {
            if (!f.exists()) return null;
            FileInputStream in = new FileInputStream(f);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            return new String(bo.toByteArray(), "UTF-8");
        } catch (Exception e) {
            return null;
        }
    }

    // ================== Text cleaning ==================
    static String trim(String s) {
        if (s == null) return "";
        return s.replaceAll("^\\s+|\\s+$", "");
    }

    /** Light normalize (used for the typed output): same Arabic/Urdu letter variants. */
    static String normalize(String s) {
        if (s == null) return "";
        return s.replace('\u064A', '\u06CC').replace('\u0649', '\u06CC').replace('\u0643', '\u06A9');
    }

    /** Invisible / odd spaces become normal spaces or nothing. */
    static String cleanInvisible(String s) {
        return cleanInvisible(s, false);
    }

    /** keepJoiner = true keeps the zero width joiner (U+200D) that joins parts of one emoji (family, flags, skin colours). */
    static String cleanInvisible(String s, boolean keepJoiner) {
        if (s == null) return "";
        s = s.replace("\uFEFF", "");
        if (keepJoiner) s = s.replaceAll("[\u200B\u200C\u200E\u200F\u202A-\u202E\u2060]", "");
        else s = s.replaceAll("[\u200B-\u200F\u202A-\u202E\u2060]", "");
        s = s.replaceAll("[\u00A0\u202F\u2000-\u200A\u3000]", " ");
        s = s.replace('\t', ' ');
        return s;
    }

    /** Strong normalize, used ONLY to compare words. */
    static String matchKey(String s) {
        s = cleanInvisible(s);
        boolean arabic = false, deva = false;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '\u0600' && ch <= '\u06FF') arabic = true;
            if (ch >= '\u0900' && ch <= '\u097F') deva = true;
        }
        if (arabic) {
            s = s.replaceAll("[\u064B-\u065F]", "");
            s = s.replace("\u0670", "").replace("\u0640", "");
            s = s.replace('\u064A', '\u06CC').replace('\u0649', '\u06CC').replace('\u06D0', '\u06CC');
            s = s.replace('\u0643', '\u06A9');
            s = s.replace('\u0647', '\u06C1').replace('\u06C3', '\u06C1').replace('\u06C0', '\u06C1')
                 .replace('\u0629', '\u06C1').replace('\u06BE', '\u06C1');
            s = s.replace('\u06D3', '\u06D2');
            s = s.replace('\u0623', '\u0627').replace('\u0625', '\u0627').replace('\u0671', '\u0627');
            s = s.replace("\u060C", "").replace("\u061F", "").replace("\u061B", "").replace("\u06D4", "");
        }
        if (deva) {
            s = s.replace("\u093C", "");
            s = s.replace('\u0901', '\u0902');
            s = s.replace('\u0958', '\u0915').replace('\u0959', '\u0916').replace('\u095A', '\u0917')
                 .replace('\u095B', '\u091C').replace('\u095C', '\u0921').replace('\u095D', '\u0922')
                 .replace('\u095E', '\u092B').replace('\u095F', '\u092F');
            s = s.replace("\u0964", "").replace("\u0965", "");
        }
        s = s.replaceAll("[.,!?;:\"]", "");
        s = s.toLowerCase();
        s = s.replaceAll("\\s+", " ");
        return trim(s);
    }

    private static int countWords(String s) {
        String t = trim(s);
        if (t.isEmpty()) return 0;
        return t.split("\\s+").length;
    }

    private static boolean hasNonAscii(String s) {
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) > 127) return true;
        return false;
    }

    private static void addEntry(int kind, String k, String v) {
        HashMap<String, String> d = kind == K_EMOJI ? emo : (kind == K_PURE ? pur : dict);
        HashMap<String, String> dns = kind == K_EMOJI ? emoNS : (kind == K_PURE ? purNS : dictNS);
        d.put(k, v);
        int n = countWords(k);
        if (n > maxKeyWords) maxKeyWords = n;
        if (hasNonAscii(k)) {
            String ns = k.replace(" ", "");
            if (!ns.isEmpty()) dns.put(ns, v);
        }
    }

    // ================== Loading ==================
    private static String prefKey(String fileName) {
        return "dict_" + fileName;
    }

    /** Reads dictionary text. Returns how many lines could not be understood. */
    private static int parseLines(String data, int kind) {
        boolean emoji = kind == K_EMOJI;
        int skipped = 0;
        data = data == null ? "" : data.replace("\uFF1D", "=");
        for (String line : data.split("[\r\n]+")) {
            line = trim(cleanInvisible(line, emoji));
            if (line.isEmpty() || line.startsWith("#")) continue;
            int eq = line.indexOf('=');
            boolean good = false;
            if (eq >= 0) {
                String k = line.substring(0, eq);
                String v = trim(cleanInvisible(line.substring(eq + 1), emoji));
                if (!v.isEmpty()) {
                    for (String part : k.split("\\|")) {
                        String mk = matchKey(part);
                        if (!mk.isEmpty()) {
                            addEntry(kind, mk, v);
                            good = true;
                        }
                    }
                }
            }
            if (!good) skipped++;
        }
        return skipped;
    }

    private static String stampFor(Context c, Modes.Mode m, File f) {
        String backup = Cfg.p(c).getString(prefKey(f.getName()), "");
        return m.id + "|" + f.getAbsolutePath() + "|" + (f.exists() ? f.lastModified() + "/" + f.length() : "none") + "|" + backup.hashCode();
    }

    private static String fullStamp(Context c, Modes.Mode m, File f, File ef, File pf) {
        return stampFor(c, m, f) + "##" + (ef == null ? "emoji-off" : stampFor(c, Modes.EMOJI, ef))
                + "##" + (pf == null ? "pure-off" : stampFor(c, Modes.URDU_PURE, pf));
    }

    /** Loads one TXT file (words kept in the app storage first, so the TXT words win). A missing or empty file is created with its starter words. */
    private static void loadOne(Context c, Modes.Mode m, File f, int kind, StringBuilder warn) {
        boolean emoji = kind == K_EMOJI;
        String label = kind == K_EMOJI ? "emoji" : (kind == K_PURE ? "pure Urdu" : "dictionary");
        String backup = Cfg.p(c).getString(prefKey(f.getName()), "");
        for (String line : backup.split("\n")) {
            int t = line.indexOf('\t');
            if (t > 0) {
                String k = matchKey(line.substring(0, t));
                String v = trim(cleanInvisible(line.substring(t + 1), emoji));
                if (!k.isEmpty() && !v.isEmpty()) addEntry(kind, k, v);
            }
        }

        String data = f.exists() ? readFile(f) : null;
        if (!hasText(data)) {
            data = m.defaults;
            if (f.exists() && f.length() > 0) {
                // the file has content but can not be read now: keep it untouched, use the built in words for now
                warn.append("The ").append(label).append(" file could not be read, it was NOT changed. Using built in words for now. ");
            } else {
                // file missing or empty: create it with the starter words (only in the real dictionary folder)
                File created = createDictionaryFile(c, m);
                if (created != null) warn.append("File created at ").append(created.getAbsolutePath()).append(". ");
                else warn.append("The ").append(label).append(" file is not available yet, using built in words. ");
            }
        }
        int skipped = parseLines(data, kind);
        if (skipped > 0) {
            warn.append(skipped).append(" lines in the ").append(label).append(" file")
                .append(" could not be read. Each line must be like: spoken word equals typed word. ");
        }
    }

    /**
     * Makes sure the dictionary of this language AND the emoji file are loaded (reloads when a file changed).
     * Like the Lua plugin: a missing or empty file is created with the starter words.
     * The emoji file is the same for all three languages and is read together with the language dictionary.
     * Returns a message to read out, or null.
     */
    static synchronized String ensure(Context c, Modes.Mode m) {
        File f = fileFor(c, m);
        File ef = Cfg.emojiOn(c) ? fileFor(c, Modes.EMOJI) : null;
        // the pure Urdu file is read only when the typing language is Urdu + English
        File pf = (m.id.equals("urdu_english") && Cfg.pureUrduOn(c)) ? fileFor(c, Modes.URDU_PURE) : null;
        if (fullStamp(c, m, f, ef, pf).equals(loadedStamp)) return null;
        dict.clear();
        dictNS.clear();
        emo.clear();
        emoNS.clear();
        pur.clear();
        purNS.clear();
        maxKeyWords = 4;
        loadedStamp = null;
        StringBuilder warn = new StringBuilder();

        loadOne(c, m, f, K_DICT, warn);
        if (pf != null) loadOne(c, Modes.URDU_PURE, pf, K_PURE, warn);
        if (ef != null) loadOne(c, Modes.EMOJI, ef, K_EMOJI, warn);

        boolean moved = flushPrefWords(c, f);
        if (ef != null) {
            boolean moved2 = flushPrefWords(c, ef);
            if (moved2) moved = true;
        }
        if (pf != null && flushPrefWords(c, pf)) moved = true;
        loadedStamp = moved ? null : fullStamp(c, m, f, ef, pf);
        return warn.length() == 0 ? null : warn.toString();
    }

    static synchronized void invalidate() {
        loadedStamp = null;
    }

    /** Words kept in the app storage are moved into the TXT file as soon as it can be written. */
    private static boolean flushPrefWords(Context c, File f) {
        try {
            if (!f.exists()) return false;
            String pk = prefKey(f.getName());
            String old = Cfg.p(c).getString(pk, "");
            if (old.isEmpty()) return false;
            ArrayList<String> lines = new ArrayList<>();
            for (String line : old.split("\n")) {
                int t = line.indexOf('\t');
                if (t > 0) lines.add(line.substring(0, t) + "=" + line.substring(t + 1));
            }
            if (lines.isEmpty()) return false;
            if (!writeFile(f, "\n" + join(lines, "\n") + "\n", true)) return false;
            String back = readFile(f);
            if (back == null) return false;
            for (String l : lines) if (!back.contains(l)) return false;
            Cfg.p(c).edit().putString(pk, "").apply();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static String join(List<String> l, String sep) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < l.size(); i++) {
            if (i > 0) sb.append(sep);
            sb.append(l.get(i));
        }
        return sb.toString();
    }

    private static String joinRange(String[] a, int from, int to, String sep) {
        StringBuilder sb = new StringBuilder();
        for (int i = from; i < to; i++) {
            if (i > from) sb.append(sep);
            sb.append(a[i]);
        }
        return sb.toString();
    }

    // ================== Correction ==================
    /** Replaces spoken spellings with the words of the loaded dictionary. */
    static synchronized String apply(String text) {
        text = trim(normalize(cleanInvisible(text)));
        if (text.isEmpty()) return "";
        String[] tokens = text.split("\\s+");
        String[] keys = new String[tokens.length];
        for (int i = 0; i < tokens.length; i++) keys[i] = matchKey(tokens[i]);
        ArrayList<String> out = new ArrayList<>();
        int i = 0, n = tokens.length;
        while (i < n) {
            boolean matched = false;
            int top = Math.min(maxKeyWords, n - i);
            for (int len = top; len >= 1; len--) {
                String key = joinRange(keys, i, i + len, " ");
                String rep = dict.get(key);
                if (rep == null && len > 1) {
                    // the speech engine may split an Urdu word in pieces: compare without spaces
                    rep = dictNS.get(joinRange(keys, i, i + len, ""));
                }
                if (rep == null) {
                    // pure Urdu file (Urdu + English mode only)
                    rep = pur.get(key);
                    if (rep == null && len > 1) rep = purNS.get(joinRange(keys, i, i + len, ""));
                }
                if (rep == null) {
                    // same words are also looked up in the emoji file (all three languages)
                    rep = emo.get(key);
                    if (rep == null && len > 1) rep = emoNS.get(joinRange(keys, i, i + len, ""));
                }
                if (rep != null) {
                    out.add(rep);
                    i += len;
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                out.add(tokens[i]);
                i++;
            }
        }
        return join(out, " ");
    }

    // ================== Add a word ==================
    /** Adds "spoken=typed" to the language's TXT file. Returns true if it is really in the file. */
    static boolean saveCustomWord(Context c, Modes.Mode m, String k, String v) {
        k = normalize(trim(cleanInvisible(k)));
        v = trim(cleanInvisible(v, m == Modes.EMOJI));
        File f = fileFor(c, m);
        if (!f.exists() || f.length() == 0) createDictionaryFile(c, m);
        String line = k + "=" + v;
        if (f.exists()) {
            for (int attempt = 0; attempt < 2; attempt++) {
                if (writeFile(f, "\n" + line + "\n", true)) {
                    String back = readFile(f);
                    if (back != null && back.contains(line)) {
                        invalidate();
                        return true;
                    }
                }
            }
        }
        // file not writable: keep the word in the app's own storage until the file can be written
        String pk = prefKey(f.getName());
        String old = Cfg.p(c).getString(pk, "");
        Cfg.p(c).edit().putString(pk, old + k + "\t" + v + "\n").apply();
        invalidate();
        return false;
    }

    // ================== Search, edit and delete ==================
    static String normLine(String line) {
        return trim(cleanInvisible(line, true)).replace("\uFF1D", "=");
    }

    private static List<String> splitLines(String data) {
        data = data == null ? "" : data.replace("\r\n", "\n").replace("\r", "\n");
        return new ArrayList<>(Arrays.asList(data.split("\n", -1)));
    }

    /** Every word line (not comments) of the file that contains the search text. */
    static List<String> search(Context c, String query, Modes.Mode m) {
        ArrayList<String> results = new ArrayList<>();
        String q = trim(cleanInvisible(query));
        if (q.isEmpty()) return results;
        String data = readFile(fileFor(c, m));
        if (data == null) return results;
        String ql = q.toLowerCase();
        String qk = matchKey(q);
        for (String line : splitLines(data)) {
            String t = normLine(line);
            if (!t.isEmpty() && !t.startsWith("#") && t.contains("=")) {
                boolean hit = t.toLowerCase().contains(ql);
                if (!hit && !qk.isEmpty()) hit = matchKey(t).contains(qk);
                if (hit) {
                    results.add(t);
                    if (results.size() >= 300) break;
                }
            }
        }
        return results;
    }

    static boolean isValidWordLine(String t) {
        if (t.isEmpty() || t.startsWith("#")) return false;
        int eq = t.indexOf('=');
        if (eq < 0) return false;
        return !trim(t.substring(0, eq)).isEmpty() && !trim(t.substring(eq + 1)).isEmpty();
    }

    private static void removeFromPrefStorage(Context c, String target, Modes.Mode m) {
        try {
            int eq = target.indexOf('=');
            if (eq < 0) return;
            String mk = matchKey(target.substring(0, eq));
            String pk = prefKey(fileFor(c, m).getName());
            String old = Cfg.p(c).getString(pk, "");
            if (old.isEmpty()) return;
            StringBuilder keep = new StringBuilder();
            for (String l : old.split("\n")) {
                int t = l.indexOf('\t');
                if (t > 0 && matchKey(l.substring(0, t)).equals(mk)) continue;
                if (!l.isEmpty()) keep.append(l).append("\n");
            }
            Cfg.p(c).edit().putString(pk, keep.toString()).apply();
        } catch (Exception e) { }
    }

    static final class Result {
        final boolean ok;
        final String info;
        Result(boolean ok, String info) { this.ok = ok; this.info = info; }
    }

    /**
     * Changes many lines of the language's TXT file in ONE write. changes: {oldLine, newLine or null to delete}.
     * A .bak backup is written first.
     */
    static Result applyLineChanges(Context c, Modes.Mode m, List<String[]> changes) {
        File f = fileFor(c, m);
        if (changes == null || changes.isEmpty()) return new Result(false, "nothing to change");
        String data = readFile(f);
        if (data == null) return new Result(false, "could not read the dictionary file");

        HashMap<String, ArrayDeque<String[]>> queues = new HashMap<>();
        for (String[] ch : changes) {
            ArrayDeque<String[]> q = queues.get(ch[0]);
            if (q == null) {
                q = new ArrayDeque<>();
                queues.put(ch[0], q);
            }
            q.add(ch);
        }

        ArrayList<String> out = new ArrayList<>();
        int changed = 0;
        for (String line : splitLines(data)) {
            String t = normLine(line);
            ArrayDeque<String[]> q = queues.get(t);
            if (q != null && !q.isEmpty()) {
                String[] ch = q.poll();
                changed++;
                if (ch[1] != null) out.add(ch[1]);
            } else {
                out.add(line);
            }
        }
        if (changed == 0) return new Result(false, "line not found in the file");

        writeFile(new File(f.getAbsolutePath() + ".bak"), data, false);
        String text = join(out, "\n");
        if (!writeFile(f, text, false)) {
            writeFile(f, data, false);
            return new Result(false, "could not write the dictionary file");
        }
        String back = readFile(f);
        if (back == null || !back.equals(text)) {
            writeFile(f, data, false);
            return new Result(false, "file check failed, old file restored");
        }
        for (String[] ch : changes) removeFromPrefStorage(c, ch[0], m);
        invalidate();
        return new Result(true, String.valueOf(changed));
    }

    static Result deleteLine(Context c, Modes.Mode m, String target) {
        ArrayList<String[]> l = new ArrayList<>();
        l.add(new String[]{target, null});
        return applyLineChanges(c, m, l);
    }
}
