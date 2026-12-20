package com.almog.nocturnetv;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

final class CommandSearch {
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern SPACE = Pattern.compile("[\\s\\p{Z}\\p{Pd}]+");
    static String fold(String text) {
        String lower = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return SPACE.matcher(MARKS.matcher(lower).replaceAll("")).replaceAll(" ").trim();
    }

    static boolean matches(String index, String[] words) {
        for (String word : words) if (!index.contains(word)) return false;
        return true;
    }
}
