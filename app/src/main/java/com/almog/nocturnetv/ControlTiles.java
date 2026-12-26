package com.almog.nocturnetv;

import java.util.*;

/** Keys are stable across TV, Companion, backups and declarative packages. */
final class ControlTiles {
    static final List<String> SYSTEM = Collections.unmodifiableList(Arrays.asList(
            "wifi","bluetooth","display","audio","network","android","installed","dream","ambient"));
    private static final List<String> LEGACY = Arrays.asList("phone","media","spaces","routines","extensions","commands","stage");
    static final List<String> STYLES = Arrays.asList("glass","compact","outline");
    static final List<String> ALL;
    static {
        List<String> all = new ArrayList<>(SYSTEM);
        all.addAll(LEGACY);
        all.addAll(Arrays.asList("profiles","themes","dashboard","server","sensor","recovery","editor","wallpapers","privacy","guest"));
        ALL = Collections.unmodifiableList(all);
    }
    static List<String> visible(List<String> stored, boolean custom, boolean complete, Collection<String> supported) {
        List<String> source = custom ? stored : Arrays.asList("wifi","bluetooth","display","audio","ambient");
        Set<String> keys = new LinkedHashSet<>(source);
        if (!custom || !complete) keys.addAll(LEGACY);
        keys.retainAll(ALL);
        keys.retainAll(supported);
        return new ArrayList<>(keys);
    }
    static List<String> reposition(List<String> order, String key, int index) {
        if (!ALL.contains(key) || index<0 || index>order.size()) throw new IllegalArgumentException();
        List<String> result = new ArrayList<>(order);
        result.remove(key);
        result.add(Math.min(index,result.size()),key);
        return result;
    }
}
