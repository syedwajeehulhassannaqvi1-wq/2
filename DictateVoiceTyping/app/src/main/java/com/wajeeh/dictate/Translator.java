package com.wajeeh.dictate;

import org.json.JSONArray;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

/**
 * Translation WITHOUT any AI model or API key: the text is sent to the plain Google Translate web service.
 * Used when the Translation check box is ON and the AI check box is OFF. Needs internet.
 * Must NOT be called on the main thread.
 */
final class Translator {

    private Translator() { }

    /** Language code of the app (see Cfg.LANG_CODES) to the code the translate service knows, or null when it is not supported. */
    static String serviceCode(String code) {
        if (code == null) return null;
        switch (code) {
            case "ur": return "ur";
            case "hi": return "hi";
            case "fa": return "fa";
            case "zh": return "zh-CN";
            case "ar": return "ar";
            case "mr": return "mr";
            case "pa_gur": return "pa";
            case "bn": return "bn";
            case "en": return "en";
            case "uk": return "uk";
            case "ru": return "ru";
            default: return null;      // pa_shah (Shahmukhi) and Roman Urdu are not offered by the service
        }
    }

    /** Translates the text into the language `targetCode` (a code of Cfg.LANG_CODES). Throws an Exception with a readable message. */
    static String translate(String text, String targetCode) throws Exception {
        String tl = serviceCode(targetCode);
        if (tl == null) {
            throw new Exception("this language can only be typed with AI turned on");
        }
        String url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=" + tl
                + "&dt=t&q=" + URLEncoder.encode(text, "UTF-8");
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(url).openConnection();
            con.setConnectTimeout(12000);
            con.setReadTimeout(20000);
            con.setRequestProperty("User-Agent", "Mozilla/5.0");
            int code = con.getResponseCode();
            InputStream in = code >= 400 ? con.getErrorStream() : con.getInputStream();
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            if (in != null) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                in.close();
            }
            if (code != 200) throw new Exception("translation service error " + code);
            JSONArray root = new JSONArray(bo.toString("UTF-8"));
            JSONArray parts = root.getJSONArray(0);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < parts.length(); i++) {
                JSONArray p = parts.optJSONArray(i);
                if (p != null && !p.isNull(0)) sb.append(p.getString(0));
            }
            String out = sb.toString().trim();
            if (out.isEmpty()) throw new Exception("the translation came back empty");
            return out;
        } catch (java.io.IOException e) {
            throw new Exception("no internet connection (" + e.getMessage() + ")");
        } finally {
            if (con != null) con.disconnect();
        }
    }
}
