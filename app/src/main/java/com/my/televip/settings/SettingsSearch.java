package com.my.televip.settings;

import java.util.Locale;
import java.util.regex.Pattern;

/** Same matching for translated labels, descriptions and section names. */
public final class SettingsSearch {
    private static final Pattern SPLIT = Pattern.compile("\\s+");

    private SettingsSearch() {}
    public static boolean matches(String query, String... values) {
        if (query == null) return true;
        String trimmed = query.trim();
        if (trimmed.isEmpty()) return true;
        StringBuilder text = new StringBuilder();
        if (values != null) {
            for (String value : values) if (value != null) text.append(value).append(' ');
        }
        String haystack = text.toString().toLowerCase(Locale.ROOT);
        for (String word : SPLIT.split(trimmed.toLowerCase(Locale.ROOT)))
            if (!haystack.contains(word)) return false;
        return true;
    }
}
