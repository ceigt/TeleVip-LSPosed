package com.my.televip.language;

import com.my.televip.logging.Logger;
import com.my.televip.utils.JsonAssetReader;
import com.my.televip.virtuals.messenger.LocaleController;

import org.json.JSONObject;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class Translator {

    private static final Map<String, JSONObject> langMap = new ConcurrentHashMap<>();

    private static volatile LocaleController localeController;
    private static volatile boolean initialized;

    public static synchronized void init() {
        if (initialized) return;
        try {
            loadAllLanguages();
            localeController = new LocaleController();
            initialized = true;
        } catch (Throwable e) {
            Logger.e(e);
        }
    }
    private static void loadAllLanguages() {
        Map<String, JSONObject> loaded = JsonAssetReader.readAllJsonInDir("assets/lang/");
        langMap.putAll(loaded);
        JSONObject id = loaded.get("id");
        if (id != null) langMap.put("in", id); // Android/Java legacy Indonesian code.
    }

    public static String get(String key) {
        return get(key, (Object[]) null);
    }

    public static String get(String key, Object... args) {
        if (key == null) return "";
        try {
            LocaleController controller = localeController;
            Locale locale = controller != null ? controller.getCurrentLocale() : null;
            if (locale == null) locale = Locale.getDefault();
            String lang = locale != null ? locale.getLanguage() : "en";

            String text = null;
            JSONObject langJson = langMap.get(lang);
            if (langJson != null && !langJson.isNull(key)) {
                text = langJson.optString(key, null);
            }
            if (text == null) {
                JSONObject enJson = langMap.get("en");
                if (enJson != null && !enJson.isNull(key)) {
                    text = enJson.optString(key, null);
                }
            }
            if (text == null) text = key;

            if (args != null && args.length > 0) {
                return String.format(locale != null ? locale : Locale.ROOT, text, args);
            }
            return text;
        } catch (Throwable e) {
            Logger.e(e);
        }

        return key;
    }

}
