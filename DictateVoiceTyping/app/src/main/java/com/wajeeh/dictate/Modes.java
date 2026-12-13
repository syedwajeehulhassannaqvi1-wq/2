package com.wajeeh.dictate;

/** The three typing languages. Each one has its own dictionary TXT file. */
final class Modes {
    private Modes() {}

    static final class Mode {
        final String id;
        final String label;
        final String code;      // default speech recognition language
        final String punct;     // text added after what you said
        final String file;      // default dictionary file name
        final String defaults;  // starter words (written once on the first start)

        Mode(String id, String label, String code, String punct, String file, String defaults) {
            this.id = id;
            this.label = label;
            this.code = code;
            this.punct = punct;
            this.file = file;
            this.defaults = defaults;
        }
    }

    // Same three modes, language codes, full stops and dictionary file names as the Lua plugin
    static final Mode[] ALL = {
        new Mode("english", "English", "en-IN", "। ", "English_Typing_Dictionary.txt", Defaults.ENGLISH),
        new Mode("urdu_english", "Urdu + English", "ur-PK", "۔ ", "Urdu_English_Typing_Dictionary.txt", Defaults.URDU),
        new Mode("hindi_english", "Hindi + English", "hi-IN", "। ", "Hindi_English_Typing_Dictionary.txt", Defaults.HINDI),
    };

    static Mode byId(String id) {
        for (Mode m : ALL) if (m.id.equals(id)) return m;
        return null;
    }

    static int indexOf(String id) {
        for (int i = 0; i < ALL.length; i++) if (ALL[i].id.equals(id)) return i;
        return 0;
    }

    static java.util.List<String> labels() {
        java.util.ArrayList<String> l = new java.util.ArrayList<>();
        for (Mode m : ALL) l.add(m.label);
        return l;
    }
}
