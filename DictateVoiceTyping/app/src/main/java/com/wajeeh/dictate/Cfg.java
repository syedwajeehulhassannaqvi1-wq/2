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

    // folder of the dictionary TXT files (default = Documents/Dictate Voice Typing)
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

    // emoji file used together with the dictionary of every language
    static boolean emojiOn(Context c) { return p(c).getBoolean("emoji_on", true); }
    static void setEmojiOn(Context c, boolean b) { p(c).edit().putBoolean("emoji_on", b).apply(); }

    // pure Urdu file used together with the Urdu + English dictionary
    static boolean pureUrduOn(Context c) { return p(c).getBoolean("pure_urdu_on", true); }
    static void setPureUrduOn(Context c, boolean b) { p(c).edit().putBoolean("pure_urdu_on", b).apply(); }

    static boolean speakResult(Context c) { return p(c).getBoolean("speak_result", true); }
    static void setSpeakResult(Context c, boolean b) { p(c).edit().putBoolean("speak_result", b).apply(); }

    static boolean addPunct(Context c) { return p(c).getBoolean("add_punct", true); }
    static void setAddPunct(Context c, boolean b) { p(c).edit().putBoolean("add_punct", b).apply(); }

    // button position (dp)
    static int kbGap(Context c) { return p(c).getInt("kb_gap", 8); }
    static void setKbGap(Context c, int v) { p(c).edit().putInt("kb_gap", v).apply(); }
    static int bottomOffset(Context c) { return p(c).getInt("bottom_offset", 130); }
    static void setBottomOffset(Context c, int v) { p(c).edit().putInt("bottom_offset", v).apply(); }

    // ===== a symbol at the start / end of every typed word (chosen in Settings) =====
    /** {symbol, name shown in the combo box} */
    static final String[][] SYMBOLS = {
        {"*", "*  star"}, {"\"", "\"  double quote"}, {"'", "'  single quote"},
        {"(", "(  round bracket open"}, {")", ")  round bracket close"},
        {"[", "[  square bracket open"}, {"]", "]  square bracket close"},
        {"{", "{  curly bracket open"}, {"}", "}  curly bracket close"},
        {"<", "<  less than"}, {">", ">  greater than"},
        {"~", "~  tilde"}, {"_", "_  underscore"}, {"-", "-  dash"}, {"=", "=  equal"},
        {"+", "+  plus"}, {"#", "#  hash"}, {"@", "@  at"}, {"|", "|  bar"}, {"/", "/  slash"},
        {"\u00AB", "\u00AB  left double angle"}, {"\u00BB", "\u00BB  right double angle"},
        {"\u201C", "\u201C  curly quote open"}, {"\u201D", "\u201D  curly quote close"},
        {"\u2018", "\u2018  curly single quote open"}, {"\u2019", "\u2019  curly single quote close"},
        {"\u300C", "\u300C  corner bracket open"}, {"\u300D", "\u300D  corner bracket close"},
        {"\u3010", "\u3010  thick bracket open"}, {"\u3011", "\u3011  thick bracket close"},
        {"\u2605", "\u2605  black star"}, {"\u2606", "\u2606  white star"},
        {"\u2665", "\u2665  heart"}, {"\u2726", "\u2726  four point star"},
        {"\u2714", "\u2714  check mark"}, {"\u2022", "\u2022  bullet"}
    };

    static boolean wrapStartOn(Context c) { return p(c).getBoolean("wrap_start_on", false); }
    static void setWrapStartOn(Context c, boolean b) { p(c).edit().putBoolean("wrap_start_on", b).apply(); }
    static boolean wrapEndOn(Context c) { return p(c).getBoolean("wrap_end_on", false); }
    static void setWrapEndOn(Context c, boolean b) { p(c).edit().putBoolean("wrap_end_on", b).apply(); }
    static String wrapStart(Context c) { return p(c).getString("wrap_start", "*"); }
    static void setWrapStart(Context c, String v) { p(c).edit().putString("wrap_start", v == null ? "*" : v).apply(); }
    static String wrapEnd(Context c) { return p(c).getString("wrap_end", "*"); }
    static void setWrapEnd(Context c, String v) { p(c).edit().putString("wrap_end", v == null ? "*" : v).apply(); }

    static int symbolIndex(String sym) {
        for (int i = 0; i < SYMBOLS.length; i++) if (SYMBOLS[i][0].equals(sym)) return i;
        return 0;
    }

    /** Puts the chosen symbols at the start and / or the end of every word. Spaces stay between the words. */
    static String decorate(Context c, String text) {
        if (text == null || text.isEmpty()) return text;
        boolean st = wrapStartOn(c), en = wrapEndOn(c);
        if (!st && !en) return text;
        String a = st ? wrapStart(c) : "";
        String z = en ? wrapEnd(c) : "";
        boolean withEmoji = wrapEmojiOn(c);
        String[] words = text.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            if (words[i].isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            if (!withEmoji && isEmojiToken(words[i])) sb.append(words[i]);
            else sb.append(a).append(words[i]).append(z);
        }
        return sb.toString();
    }

    // ===== emoji and the symbol typed when the recording is stopped =====
    /** false (default): emoji get no symbol at the start / end. true: emoji get the symbols like every other word. */
    static boolean wrapEmojiOn(Context c) { return p(c).getBoolean("wrap_emoji_on", false); }
    static void setWrapEmojiOn(Context c, boolean b) { p(c).edit().putBoolean("wrap_emoji_on", b).apply(); }

    /** Symbols for the "stop" combo box: usual end marks first, then all the other symbols. */
    static final String[][] STOP_SYMBOLS = buildStopSymbols();

    private static String[][] buildStopSymbols() {
        String[][] extra = {
            {".", ".  full stop"}, {"!", "!  exclamation mark"}, {"?", "?  question mark"},
            {",", ",  comma"}, {";", ";  semicolon"}, {":", ":  colon"},
            {"\u06D4", "\u06D4  Urdu full stop"}, {"\u060C", "\u060C  Urdu comma"},
            {"\u061F", "\u061F  Urdu question mark"}, {"\u0964", "\u0964  Hindi full stop"},
            {"\u2026", "\u2026  three dots"}
        };
        String[][] all = new String[extra.length + SYMBOLS.length][];
        System.arraycopy(extra, 0, all, 0, extra.length);
        System.arraycopy(SYMBOLS, 0, all, extra.length, SYMBOLS.length);
        return all;
    }

    static boolean stopSymOn(Context c) { return p(c).getBoolean("stop_sym_on", false); }
    static void setStopSymOn(Context c, boolean b) { p(c).edit().putBoolean("stop_sym_on", b).apply(); }
    static String stopSym(Context c) { return p(c).getString("stop_sym", "."); }
    static void setStopSym(Context c, String v) { p(c).edit().putString("stop_sym", v == null ? "." : v).apply(); }

    static int stopSymbolIndex(String sym) {
        for (int i = 0; i < STOP_SYMBOLS.length; i++) if (STOP_SYMBOLS[i][0].equals(sym)) return i;
        return 0;
    }

    /** The symbol typed at the very end when the recording stops (and a space after it), or an empty text when it is off. */
    static String stopSuffix(Context c) {
        return stopSymOn(c) ? stopSym(c) + " " : "";
    }

    /** True when the word is only an emoji (or several emoji together, with their joiners and skin colours). */
    static boolean isEmojiToken(String w) {
        boolean emoji = false;
        int i = 0;
        while (i < w.length()) {
            int cp = w.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == 0x20E3) return true;                       // keycap
            if (cp == 0xFE0F || cp == 0xFE0E || cp == 0x200D) continue;   // joiners
            if (cp >= 0xE0020 && cp <= 0xE007F) continue;        // flag tags
            if ((cp >= 0x1F000 && cp <= 0x1FAFF) || (cp >= 0x2600 && cp <= 0x27BF)
                    || (cp >= 0x2B00 && cp <= 0x2BFF) || (cp >= 0x2300 && cp <= 0x23FF)
                    || (cp >= 0x2190 && cp <= 0x21FF) || (cp >= 0x25A0 && cp <= 0x25FF)
                    || (cp >= 0x2900 && cp <= 0x297F)
                    || cp == 0xA9 || cp == 0xAE || cp == 0x203C || cp == 0x2049 || cp == 0x2122
                    || cp == 0x2139 || cp == 0x3030 || cp == 0x303D || cp == 0x3297 || cp == 0x3299) {
                emoji = true;
                continue;
            }
            if (Character.isLetterOrDigit(cp)) return false;     // a real word
        }
        return emoji;
    }

    // ===== inserting the typed text =====
    /** true (default): the new text is pasted at the cursor, the text already in the box is not read or rewritten. */
    static boolean pasteInsert(Context c) { return p(c).getBoolean("paste_insert", true); }
    static void setPasteInsert(Context c, boolean b) { p(c).edit().putBoolean("paste_insert", b).apply(); }

    // ===== Google Gemini (AI typing) with up to 7 API keys =====
    static final int GEMINI_KEYS = 7;

    static boolean geminiOn(Context c) { return p(c).getBoolean("gemini_on", false); }
    static void setGeminiOn(Context c, boolean b) { p(c).edit().putBoolean("gemini_on", b).apply(); }
    static String geminiKey(Context c, int i) { return p(c).getString("gemini_key_" + i, ""); }
    static void setGeminiKey(Context c, int i, String v) {
        p(c).edit().putString("gemini_key_" + i, v == null ? "" : v.trim()).apply();
    }
    static String geminiModel(Context c) { return p(c).getString("gemini_model", GEMINI_MODELS[0]); }
    static void setGeminiModel(Context c, String v) {
        p(c).edit().putString("gemini_model", (v == null || v.trim().isEmpty()) ? GEMINI_MODELS[0] : v.trim()).apply();
    }
    static int geminiKeyIndex(Context c) { return p(c).getInt("gemini_key_idx", 0); }
    static void setGeminiKeyIndex(Context c, int i) { p(c).edit().putInt("gemini_key_idx", i).apply(); }

    /** The keys that are filled in, in order. */
    static java.util.ArrayList<String> geminiKeys(Context c) {
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        for (int i = 0; i < GEMINI_KEYS; i++) {
            String k = geminiKey(c, i).trim();
            if (!k.isEmpty()) out.add(k);
        }
        return out;
    }

    /** The chosen model first, then two usual ones in case the first one is not found. */
    static String[] geminiModels(Context c) {
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        String[] all = {geminiModel(c), "gemini-3.5-flash-lite", "gemini-3.6-flash"};
        for (String m : all) if (!out.contains(m)) out.add(m);
        return out.toArray(new String[0]);
    }

    // ===== AI typing: Gemini (7 keys), Groq (1 key), OpenRouter (1 key) =====
    /** Models shown in the combo boxes. The first one of each list is the free one used by default. */
    static final String[] GEMINI_MODELS = {"gemini-3.5-flash-lite", "gemini-3.6-flash", "gemini-3.5-flash", "gemini-3.7-flash"};
    static final String[] GROQ_MODELS = {"whisper-large-v3-turbo", "whisper-large-v3"};
    static final String OR_AUTO = "auto - free audio model (the app picks one that works)";
    static final String[] OR_MODELS = {OR_AUTO, "nvidia/nemotron-3-nano-omni-30b-a3b-reasoning:free",
            "thinkingmachines/inkling:free", "thinkingmachines/inkling-small:free",
            "google/gemini-3.1-flash-lite", "mistralai/voxtral-small-24b-2507"};
    static final String[] AI_NAMES = {"Google Gemini", "Groq", "OpenRouter"};

    /** 0 = Gemini, 1 = Groq, 2 = OpenRouter */
    static int aiProvider(Context c) {
        int v = p(c).getInt("ai_provider", 0);
        return (v < 0 || v > 2) ? 0 : v;
    }
    static void setAiProvider(Context c, int v) { p(c).edit().putInt("ai_provider", v).apply(); }
    static String aiName(Context c) { return AI_NAMES[aiProvider(c)]; }

    static String groqKey(Context c) { return p(c).getString("groq_key", ""); }
    static void setGroqKey(Context c, String v) { p(c).edit().putString("groq_key", v == null ? "" : v.trim()).apply(); }
    static String groqModel(Context c) { return p(c).getString("groq_model", GROQ_MODELS[0]); }
    static void setGroqModel(Context c, String v) { p(c).edit().putString("groq_model", v == null ? GROQ_MODELS[0] : v).apply(); }
    static String orKey(Context c) { return p(c).getString("or_key", ""); }
    static void setOrKey(Context c, String v) { p(c).edit().putString("or_key", v == null ? "" : v.trim()).apply(); }
    static String orModel(Context c) {
        android.content.SharedPreferences sp = p(c);
        if (!sp.getBoolean("or_auto_set", false)) {      // once: move to the automatic choice
            sp.edit().putBoolean("or_auto_set", true).putString("or_model", OR_AUTO).apply();
            return OR_AUTO;
        }
        return sp.getString("or_model", OR_AUTO);
    }
    static boolean isOrAuto(String m) { return m != null && m.startsWith("auto"); }
    static String orAutoLast(Context c) { return p(c).getString("or_auto_last", ""); }
    static void setOrAutoLast(Context c, String v) { p(c).edit().putString("or_auto_last", v == null ? "" : v).apply(); }
    static String orAudioCache(Context c) { return p(c).getString("or_audio_cache", ""); }
    static long orAudioCacheTime(Context c) { return p(c).getLong("or_audio_cache_time", 0L); }
    static void setOrAudioCache(Context c, String v) {
        p(c).edit().putString("or_audio_cache", v).putLong("or_audio_cache_time", System.currentTimeMillis()).apply();
    }
    static void setOrModel(Context c, String v) { p(c).edit().putBoolean("or_auto_set", true).putString("or_model", v == null ? OR_AUTO : v).apply(); }

    /** True when the chosen AI has its API key saved. */
    static boolean aiReady(Context c) {
        switch (aiProvider(c)) {
            case 1: return !groqKey(c).trim().isEmpty();
            case 2: return !orKey(c).trim().isEmpty();
            default: return !geminiKeys(c).isEmpty();
        }
    }

    static int indexOf(String[] list, String v) {
        for (int i = 0; i < list.length; i++) if (list[i].equals(v)) return i;
        return 0;
    }

    // ===== how the AI writes the text =====
    static final String[] STYLE_NAMES = {"No change", "Formal and polite", "Short and clear", "Friendly", "WhatsApp chat style"};
    static final String[] CUE_NAMES = {"Off", "Vibration only", "Sound only", "Sound and vibration"};

    static boolean aiFix(Context c) { return p(c).getBoolean("ai_fix", false); }
    static void setAiFix(Context c, boolean b) { p(c).edit().putBoolean("ai_fix", b).apply(); }
    // ===== languages: the language I speak and the language the AI types =====
    static final String[] LANG_CODES = {"ur", "hi", "fa", "zh", "ar", "mr", "pa_shah", "pa_gur", "bn", "en", "uk", "ru"};
    static final String[] LANG_NAMES = {"Urdu - \u0627\u0631\u062f\u0648", "Hindi - \u0939\u093f\u0928\u094d\u0926\u0940", "Persian - \u0641\u0627\u0631\u0633\u06cc", "Chinese - \u4e2d\u6587", "Arabic - \u0627\u0644\u0639\u0631\u0628\u064a\u0629", "Marathi - \u092e\u0930\u093e\u0920\u0940", "Punjabi Pakistani (Shahmukhi) - \u067e\u0646\u062c\u0627\u0628\u06cc", "Punjabi Indian (Gurmukhi) - \u0a2a\u0a70\u0a1c\u0a3e\u0a2c\u0a40", "Bengali - \u09ac\u09be\u0982\u09b2\u09be", "English", "Ukrainian - \u0443\u043a\u0440\u0430\u0457\u043d\u0441\u044c\u043a\u0430", "Russian - \u0440\u0443\u0441\u0441\u043a\u0438\u0439"};
    /** How the AI is told to write each language (language and script). */
    static final String[] LANG_WRITE = {"Urdu (Urdu script)", "Hindi (Devanagari script)", "Persian (Persian script)", "Chinese (Simplified Chinese characters)", "Arabic (Arabic script)", "Marathi (Devanagari script)", "Punjabi written in the Shahmukhi script (Arabic script, as used in Pakistan)", "Punjabi written in the Gurmukhi script", "Bengali (Bengali script)", "English", "Ukrainian (Cyrillic script)", "Russian (Cyrillic script)"};
    /** How the AI is told which language is spoken. */
    static final String[] LANG_SPEAK = {"Urdu", "Hindi", "Persian", "Chinese (Mandarin)", "Arabic", "Marathi", "Punjabi as spoken in Pakistan", "Punjabi as spoken in India", "Bengali", "English", "Ukrainian", "Russian"};

    private static String[] prepend(String[] rest, String... first) {
        String[] out = new String[first.length + rest.length];
        System.arraycopy(first, 0, out, 0, first.length);
        System.arraycopy(rest, 0, out, first.length, rest.length);
        return out;
    }

    /** First combo box: the language I speak. The first choice keeps the language of the typing mode, as before. */
    static final String[] SPOKEN_CODES = prepend(LANG_CODES, "");
    static final String[] SPOKEN_NAMES = prepend(LANG_NAMES, "From the typing mode (as now)");
    /** Second combo box when Translation is OFF: the same language as spoken, or Roman Urdu, or the Punjabi script. */
    static final String[] TYPE_OFF_CODES = prepend(LANG_CODES, "", "roman_ur");
    static final String[] TYPE_OFF_NAMES = prepend(LANG_NAMES, "Same as I speak (no change)", "Roman Urdu (Urdu in English letters)");

    static boolean aiTranslate(Context c) {
        SharedPreferences sp = p(c);
        if (sp.contains("ai_translate")) return sp.getBoolean("ai_translate", false);
        String o = sp.getString("ai_out_lang", "");      // saved before this check box existed
        return !o.isEmpty() && !o.equals("roman_ur");
    }
    static void setAiTranslate(Context c, boolean b) { p(c).edit().putBoolean("ai_translate", b).apply(); }

    private static String fixPa(String v) { return "pa".equals(v) ? "pa_shah" : v; }

    /** The language I speak when AI typing is on. Empty: the language of the typing mode is used, as before. */
    static String aiSpokenCode(Context c) { return fixPa(p(c).getString("ai_spoken", "")); }
    static void setAiSpokenCode(Context c, String v) { p(c).edit().putString("ai_spoken", v == null ? "" : v).apply(); }

    /** What is chosen in the second combo box. */
    static String aiOutCode(Context c) {
        SharedPreferences sp = p(c);
        if (sp.contains("ai_out_lang")) return fixPa(sp.getString("ai_out_lang", ""));
        int old = sp.getInt("ai_out", 0);                  // saved by an older version
        return old == 1 ? "ur" : old == 2 ? "en" : old == 3 ? "roman_ur" : "";
    }
    static void setAiOutCode(Context c, String v) { p(c).edit().putString("ai_out_lang", v == null ? "" : v).apply(); }

    /**
     * The language the AI must write the text in. Empty: the text is typed as spoken.
     * Translation ON: the language of the second combo box.
     * Translation OFF: the language of the first combo box; the second one only counts for Roman Urdu (when Urdu is spoken)
     * and for the Punjabi script (Pakistani or Indian).
     */
    static String aiTargetCode(Context c) {
        String spoken = aiSpokenCode(c);
        String type = aiOutCode(c);
        if (aiTranslate(c)) return type.equals("roman_ur") ? "" : type;
        if (type.equals("roman_ur")) {
            return (spoken.isEmpty() || spoken.equals("ur")) ? "roman_ur" : (spoken.startsWith("pa_") ? spoken : "");
        }
        if (type.startsWith("pa_") && spoken.startsWith("pa_")) return type;
        if (spoken.startsWith("pa_")) return spoken;
        return "";
    }

    /** English name of a spoken language code like "ur", "ur-PK" or "pa_shah" (for the AI), or the code itself when unknown. */
    static String spokenName(String lang) {
        if (lang == null) return "";
        for (int k = 0; k < LANG_CODES.length; k++) if (LANG_CODES[k].equals(lang)) return LANG_SPEAK[k];
        String sc = lang.replace('_', '-');
        int i = sc.indexOf('-');
        if (i > 0) sc = sc.substring(0, i);
        sc = sc.toLowerCase(java.util.Locale.ROOT);
        if (sc.equals("pa")) return "Punjabi";
        for (int k = 0; k < LANG_CODES.length; k++) if (LANG_CODES[k].equals(sc)) return LANG_SPEAK[k];
        return lang;
    }

    /** Speech recognition locale for a language code of LANG_CODES (used when Translation is on and AI is off). */
    static String speechLocale(String code) {
        if (code == null) return "";
        switch (code) {
            case "ur": return "ur-PK";
            case "hi": return "hi-IN";
            case "fa": return "fa-IR";
            case "zh": return "zh-CN";
            case "ar": return "ar-SA";
            case "mr": return "mr-IN";
            case "pa_shah": return "pa-PK";
            case "pa_gur": return "pa-IN";
            case "bn": return "bn-IN";
            case "en": return "en-US";
            case "uk": return "uk-UA";
            case "ru": return "ru-RU";
            default: return "";
        }
    }

    /** The AI check box of the keyboard (same value as the "Type with AI" check box in Settings). */
    /** The text added after what was said: the full stop of the typing mode, or a plain full stop when the spoken language is Arabic. */
    static String punctFor(Context c, Modes.Mode m) {
        return "ar".equals(aiSpokenCode(c)) ? ". " : punct(c, m);
    }

    static boolean aiOn(Context c) { return geminiOn(c); }
    static void setAiOn(Context c, boolean b) { setGeminiOn(c, b); }
    static int aiStyle(Context c) {
        int v = p(c).getInt("ai_style", 0);
        return (v < 0 || v >= STYLE_NAMES.length) ? 0 : v;
    }
    static void setAiStyle(Context c, int v) { p(c).edit().putInt("ai_style", v).apply(); }
    static boolean aiNumbers(Context c) { return p(c).getBoolean("ai_numbers", false); }
    static void setAiNumbers(Context c, boolean b) { p(c).edit().putBoolean("ai_numbers", b).apply(); }
    static String aiInstr(Context c) { return p(c).getString("ai_instr", ""); }
    static void setAiInstr(Context c, String v) { p(c).edit().putString("ai_instr", v == null ? "" : v.trim()).apply(); }

    /** Remove noise: only the human voice goes to the AI. Off: everything the microphone hears goes, even the faintest speech. */
    static boolean aiNoise(Context c) { return p(c).getBoolean("ai_noise", true); }
    static void setAiNoise(Context c, boolean b) { p(c).edit().putBoolean("ai_noise", b).apply(); }

    /** My own prompt: when it is on, the text below is THE prompt of the AI (the other writing options are not used). */
    static boolean aiPromptOn(Context c) { return p(c).getBoolean("ai_prompt_on", false); }
    static void setAiPromptOn(Context c, boolean b) { p(c).edit().putBoolean("ai_prompt_on", b).apply(); }
    static String aiPromptText(Context c) { return p(c).getString("ai_prompt", ""); }
    static void setAiPromptText(Context c, String v) { p(c).edit().putString("ai_prompt", v == null ? "" : v.trim()).apply(); }
    /** The prompt to use, or "" when the check box is off or the box is empty. */
    static String aiCustomPrompt(Context c) {
        if (!aiPromptOn(c)) return "";
        String t = aiPromptText(c).trim();
        return t.length() > 4000 ? t.substring(0, 4000) : t;
    }

    /** Show keyboard: the letter keys are shown under the Dictate bar. Off: only the Dictate bar (Dictate, Stop, Settings). */
    static boolean showKeys(Context c) { return p(c).getBoolean("kb_show_keys", true); }
    static void setShowKeys(Context c, boolean b) { p(c).edit().putBoolean("kb_show_keys", b).apply(); }

    static int cuesMode(Context c) {
        int v = p(c).getInt("cues_mode", 0);
        return (v < 0 || v >= CUE_NAMES.length) ? 0 : v;
    }
    static void setCuesMode(Context c, int v) { p(c).edit().putInt("cues_mode", v).apply(); }

    static boolean autoBackup(Context c) { return p(c).getBoolean("auto_backup", true); }
    static void setAutoBackup(Context c, boolean b) { p(c).edit().putBoolean("auto_backup", b).apply(); }

    /** What the AI must do with the words, chosen in Settings. Empty when nothing is chosen. */
    static String aiOptionRules(Context c) {
        StringBuilder sb = new StringBuilder();
        String out = aiTargetCode(c);
        if (out.equals("roman_ur")) {
            sb.append("Write the final text in Roman Urdu: Urdu written with English (Latin) letters, the way people type "
                    + "Urdu in chat (for example: kya haal hai). Do not use Urdu script. ");
        } else if (!out.isEmpty()) {
            String name = out;
            for (int k = 0; k < LANG_CODES.length; k++) if (LANG_CODES[k].equals(out)) name = LANG_WRITE[k];
            sb.append("Write the final text in ").append(name).append(". If the speaker used another language, translate it; "
                    + "names, brands and technical terms may stay as they are. ");
        }
        if (aiFix(c)) {
            sb.append("Fix spelling, grammar and punctuation, keeping the meaning and the speaker's own words. ");
        }
        switch (aiStyle(c)) {
            case 1: sb.append("Make the tone formal and polite. "); break;
            case 2: sb.append("Make it short and clear: remove filler words and repetition, keep every important point. "); break;
            case 3: sb.append("Make the tone friendly and warm. "); break;
            case 4: sb.append("Write it like a casual chat message: natural, short sentences, relaxed tone. "); break;
            default: break;
        }
        if (aiNumbers(c)) {
            sb.append("Write numbers, dates, times and money amounts as digits (for example five hundred becomes 500 and "
                    + "fifteenth December becomes 15 December). ");
        }
        String ins = aiInstr(c).trim();
        if (!ins.isEmpty()) {
            if (ins.length() > 300) ins = ins.substring(0, 300);
            sb.append("Also follow this instruction from the user: ").append(ins).append(". ");
        }
        return sb.toString().trim();
    }

    // ===== Gemini key status (per day, on this phone) =====
    /** The setting numbers (0..6) of the filled keys, in the same order as geminiKeys(). */
    static java.util.ArrayList<Integer> geminiKeySlots(Context c) {
        java.util.ArrayList<Integer> out = new java.util.ArrayList<>();
        for (int i = 0; i < GEMINI_KEYS; i++) if (!geminiKey(c, i).trim().isEmpty()) out.add(i);
        return out;
    }

    private static void dayCheck(Context c) {
        String day = new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(new java.util.Date());
        if (!day.equals(p(c).getString("gstat_day", ""))) {
            resetKeyStats(c);
            p(c).edit().putString("gstat_day", day).apply();
        }
    }

    static void resetKeyStats(Context c) {
        SharedPreferences.Editor e = p(c).edit();
        for (int i = 0; i < GEMINI_KEYS; i++) {
            e.remove("gstat_req_" + i).remove("gstat_ok_" + i).remove("gstat_lim_" + i)
                    .remove("gstat_oth_" + i).remove("gstat_last_" + i).remove("gstat_time_" + i);
        }
        e.apply();
    }

    static synchronized void recordKeyUse(Context c, int slot, int code) {
        dayCheck(c);
        SharedPreferences sp = p(c);
        SharedPreferences.Editor e = sp.edit();
        e.putInt("gstat_req_" + slot, sp.getInt("gstat_req_" + slot, 0) + 1);
        if (code == 200) {
            e.putInt("gstat_ok_" + slot, sp.getInt("gstat_ok_" + slot, 0) + 1);
            e.putString("gstat_last_" + slot, "ok");
        } else if (code == 429) {
            e.putInt("gstat_lim_" + slot, sp.getInt("gstat_lim_" + slot, 0) + 1);
            e.putString("gstat_last_" + slot, "limit finished (429)");
        } else {
            e.putInt("gstat_oth_" + slot, sp.getInt("gstat_oth_" + slot, 0) + 1);
            e.putString("gstat_last_" + slot, "error " + code);
        }
        e.putLong("gstat_time_" + slot, System.currentTimeMillis());
        e.apply();
    }

    static String keyReport(Context c) {
        dayCheck(c);
        java.util.ArrayList<Integer> slots = geminiKeySlots(c);
        if (slots.isEmpty()) return "No Gemini API key is saved yet.";
        int curSlot = slots.get(Math.max(0, geminiKeyIndex(c)) % slots.size());
        SharedPreferences sp = p(c);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < slots.size(); i++) {
            int slot = slots.get(i);
            sb.append("Key ").append(slot + 1).append(slot == curSlot ? "   <- in use now" : "").append("\n");
            sb.append("  today: ").append(sp.getInt("gstat_req_" + slot, 0)).append(" requests, ")
                    .append(sp.getInt("gstat_ok_" + slot, 0)).append(" ok, ")
                    .append(sp.getInt("gstat_lim_" + slot, 0)).append(" limit finished, ")
                    .append(sp.getInt("gstat_oth_" + slot, 0)).append(" other errors\n");
            long t = sp.getLong("gstat_time_" + slot, 0L);
            if (t > 0) {
                sb.append("  last: ").append(sp.getString("gstat_last_" + slot, "-")).append(" at ")
                        .append(new java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(new java.util.Date(t)))
                        .append("\n");
            }
            sb.append("\n");
        }
        sb.append("The counts are per day on this phone. Google's own daily limit starts again at midnight Pacific time.");
        return sb.toString();
    }
}
