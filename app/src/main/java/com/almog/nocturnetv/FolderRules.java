package com.almog.nocturnetv;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Resolves smart folder contents without changing the profile or the app catalog. */
final class FolderRules {
    private static final long THIRTY_DAYS_MILLIS = 30L * 24 * 60 * 60 * 1000;
    private static final String KIND_PREFIX = "kind:";

    static final class App {
        final AppFolders.Entry entry;
        final long firstInstallTime;

        App(AppFolders.Entry entry, long firstInstallTime) {
            this.entry = entry;
            this.firstInstallTime = firstInstallTime;
        }
    }

    private FolderRules() {}

    private static AppFolders.Kind kind(String rule) {
        if (rule != null && rule.startsWith(KIND_PREFIX)) {
            String name = rule.substring(KIND_PREFIX.length());
            for (AppFolders.Kind kind : AppFolders.Kind.values()) {
                if (kind.name().equals(name)) return kind;
            }
        }
        return null;
    }

    static boolean validRule(String rule) {
        return "".equals(rule) || "manual".equals(rule) || "frequent".equals(rule)
                || "installed".equals(rule) || "recent".equals(rule) || "favorite".equals(rule)
                || kind(rule) != null;
    }

    static boolean validPinned(String value) {
        return "".equals(value) || "yes".equals(value);
    }

    static boolean validIcon(String value) {
        if (value==null) return false;
        if (value.isEmpty() || "★♥◆▶♫✦".contains(value) && value.length()==1) return true;
        if (value.startsWith("app:")) return value.substring(4).matches("[A-Za-z0-9_.]{1,210}");
        return value.codePointCount(0,value.length())<=2 && value.codePoints().allMatch(Character::isLetterOrDigit);
    }

    static boolean validAppearance(String value) {
        return "".equals(value) || "mosaic".equals(value) || "poster".equals(value)
                || "monogram".equals(value);
    }

    /** The caller supplies only visible apps and supplies frequent apps only when suggestions are enabled. */
    static List<String> resolve(String rule, List<String> manual, List<App> visible,
            List<String> frequent, List<String> recents, List<String> favorites, long nowMillis) {
        Map<String, App> available = new LinkedHashMap<>();
        for (App app : visible) available.putIfAbsent(app.entry.id, app);

        Set<String> results = new LinkedHashSet<>();
        appendVisible(results, manual, available);
        if (rule == null) return new ArrayList<>(results);
        switch (rule) {
            case "frequent":
                appendVisible(results, frequent, available);
                break;
            case "recent":
                appendVisible(results, recents, available);
                break;
            case "favorite":
                appendVisible(results, favorites, available);
                break;
            case "installed":
                results.addAll(installed(available, nowMillis));
                break;
            default:
                AppFolders.Kind filter = kind(rule);
                if (filter != null) {
                    for (App app : available.values()) {
                        if (AppFolders.classify(app.entry) == filter) results.add(app.entry.id);
                    }
                }
        }
        return new ArrayList<>(results);
    }

    private static void appendVisible(Set<String> results, List<String> ordered, Map<String, App> available) {
        for (String id : ordered) {
            if (available.containsKey(id)) results.add(id);
        }
    }

    private static List<String> installed(Map<String, App> available, long nowMillis) {
        if (nowMillis <= 0) return Collections.emptyList();
        long cutoff = nowMillis - THIRTY_DAYS_MILLIS;
        List<App> installs = new ArrayList<>();
        for (App app : available.values()) {
            if (!app.entry.system && app.firstInstallTime > 0
                    && app.firstInstallTime > cutoff && app.firstInstallTime <= nowMillis) {
                installs.add(app);
            }
        }
        installs.sort(Comparator.comparingLong((App app) -> app.firstInstallTime)
                .reversed().thenComparing(app -> app.entry.id));
        List<String> result = new ArrayList<>();
        for (App app : installs) result.add(app.entry.id);
        return result;
    }
}
