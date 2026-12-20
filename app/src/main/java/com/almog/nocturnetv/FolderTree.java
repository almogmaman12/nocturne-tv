package com.almog.nocturnetv;

import org.json.JSONObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Parent links between existing folder names. Supports one level of child folders. */
final class FolderTree {
    static final String PARENT = "parent";
    private final List<String> names;
    private final Map<String,String> candidates = new LinkedHashMap<>();
    private final Map<String,String> parents = new LinkedHashMap<>();

    FolderTree(List<String> names, JSONObject details) {
        this.names = new ArrayList<>(names);
        for (String name : names) {
            JSONObject detail = details.optJSONObject(name);
            if (detail == null) continue;
            Object parent = detail.opt(PARENT);
            if (parent instanceof String && !name.equals(parent) && names.contains(parent)) {
                candidates.put(name,(String)parent);
            }
        }
        for (Map.Entry<String,String> edge : candidates.entrySet()) {
            // Reject every edge in a cycle and chains between non-root folders.
            // The surviving edges always lead directly to a root.
            if (!candidates.containsKey(edge.getValue())) parents.put(edge.getKey(),edge.getValue());
        }
    }

    String parentOf(String name) { return parents.getOrDefault(name,""); }

    List<String> roots() {
        List<String> result = new ArrayList<>(names);
        result.removeAll(parents.keySet());
        return result;
    }

    List<String> children(String parent) {
        List<String> result = new ArrayList<>();
        for (String name : names) if (parent.equals(parents.get(name))) result.add(name);
        return result;
    }

    boolean canNest(String child, String parent) {
        if (!names.contains(child) || parent == null) return false;
        if (parent.isEmpty()) return true;
        return names.contains(parent) && !child.equals(parent)
                && !candidates.containsKey(parent) && !candidates.containsValue(child);
    }

    static void updateReferences(JSONObject details, String from, String to) throws org.json.JSONException {
        for (java.util.Iterator<String> keys = details.keys(); keys.hasNext();) {
            JSONObject detail = details.optJSONObject(keys.next());
            if (detail == null || !from.equals(detail.opt(PARENT))) continue;
            if (to.isEmpty()) detail.remove(PARENT);
            else detail.put(PARENT,to);
        }
    }
}
