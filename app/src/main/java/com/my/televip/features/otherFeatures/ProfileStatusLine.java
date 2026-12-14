package com.my.televip.features.otherFeatures;

/** Telegram 13.1 moved visible profile status out of its formerly populated overlay. */
public final class ProfileStatusLine {
    private ProfileStatusLine() {}

    public static int index(int length, boolean primaryPresent, CharSequence overlayText) {
        return index(length, primaryPresent, overlayText, false, true);
    }

    public static int index(int length, boolean primaryPresent, CharSequence overlayText,
                            boolean primaryShown, boolean overlayShown) {
        if (length < 2) return -1;
        boolean populated = overlayText != null && !overlayText.toString().trim().isEmpty()
                && !overlayText.toString().trim().startsWith("ID: ");
        return length > 3 && (populated && !(primaryShown && !overlayShown) || !primaryPresent) ? 3 : 1;
    }

    public static boolean hasId(CharSequence text, String id) {
        if (text == null || id == null || id.isEmpty()) return false;
        String value = text.toString();
        String needle = "ID: " + id;
        int pos = 0;
        while ((pos = value.indexOf(needle, pos)) >= 0) {
            if (pos == 0 || value.charAt(pos - 1) == '\n') {
                int end = pos + needle.length();
                if (end == value.length()) return true;
                if (value.startsWith(", DC: ", end) && isPositiveDigits(value, end + 6, value.length())) return true;
            }
            pos++;
        }
        return false;
    }

    public static CharSequence withoutId(CharSequence text) {
        if (text == null) return "";
        String value = text.toString();
        int start = value.lastIndexOf("\nID: ");
        if (start >= 0 && isIdAndOptionalDc(value, start + 5, value.length())) return text.subSequence(0, start);
        if (value.startsWith("ID: ") && isIdAndOptionalDc(value, 4, value.length())) return "";
        return text;
    }

    private static boolean isIdAndOptionalDc(String s, int from, int to) {
        int comma = s.indexOf(", DC: ", from);
        if (comma >= 0) {
            return isSignedDigits(s, from, comma) && isPositiveDigits(s, comma + 6, to);
        }
        return isSignedDigits(s, from, to);
    }

    private static boolean isSignedDigits(String s, int from, int to) {
        if (from >= to) return false;
        int i = s.charAt(from) == '-' ? from + 1 : from;
        if (i >= to) return false;
        for (; i < to; i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    private static boolean isPositiveDigits(String s, int from, int to) {
        if (from >= to) return false;
        char first = s.charAt(from);
        if (first < '1' || first > '9') return false;
        for (int i = from + 1; i < to; i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }
}
