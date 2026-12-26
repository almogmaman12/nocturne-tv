package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.IOException;
import java.util.*;

/** Published profile IDs are stable. An unfinished import can reserve an unpublished slot. */
final class LocalProfiles {
    private static SharedPreferences index(Context c) {
        return c.getSharedPreferences("lucent_local_profiles",0);
    }

    private static Map<Integer,String> entries(Context c) {
        Map<String,?> data = index(c).getAll();
        Map<Integer,String> valid = new LinkedHashMap<>();
        valid.put(0,"Home");
        for (int i=1; i<=7; i++) {
            Object raw = data.get("p"+i);
            if (!(raw instanceof String)) continue;
            String name = (String)raw;
            if (!name.trim().isEmpty() && name.length()<=24 && !valid.containsValue(name))
                valid.put(i,name);
        }
        return valid;
    }

    private static int currentId(Context c) {
        try {
            int id = index(c).getInt("current",0);
            if (id == 0 || entries(c).containsKey(id)) return id;
        } catch (ClassCastException ignored) { }
        return 0;
    }

    static String suffix(Context c) {
        int id = currentId(c);
        return id == 0 ? "" : "_p" + id;
    }

    static String current(Context c) { return entries(c).getOrDefault(currentId(c),"Home"); }
    static List<String> allNames(Context c) { return new ArrayList<>(entries(c).values()); }
    static List<String> names(Context c) { return list(c,false); }
    static List<String> removed(Context c) { return list(c,true); }
    private static List<String> list(Context c,boolean removed) {
        List<String> result=new ArrayList<>();
        for (Map.Entry<Integer,String> entry:entries(c).entrySet()) {
            if (archived(c,entry.getKey()) == removed) result.add(entry.getValue());
        }
        return result;
    }

    static String scope(Context c,String name) {
        for (Map.Entry<Integer,String> entry:entries(c).entrySet()) {
            if (entry.getValue().equals(name)) return entry.getKey()==0 ? "" : "_p"+entry.getKey();
        }
        return null;
    }

    private static boolean archived(Context c,int id) {
        return id!=0 && Boolean.TRUE.equals(index(c).getAll().get("removed"+id));
    }

    /** Remove from the picker without freeing a slot or touching any of its private files. */
    static boolean archive(Context c,String name,boolean remove) {
        SharedPreferences store=index(c);
        synchronized (store) {
            String scope=scope(c,name);
            if (scope==null || scope.isEmpty()) return false;
            int id=Integer.parseInt(scope.substring(2));
            if (id==currentId(c) || archived(c,id)==remove) return false;
            String key="removed"+id;
            if (store.edit().putBoolean(key,remove).commit()) return true;
            store.edit().putBoolean(key,!remove).commit();
            return false;
        }
    }

    /** Called with the profile index locked. Never reuse unindexed files or publish across corruption. */
    static int freeSlot(Context c, Set<Integer> spaceIds) throws IOException {
        Map<Integer,String> entries = entries(c);
        Map<String,?> data = index(c).getAll();
        Object active = data.get("current");
        if (active != null && !entries.containsKey(active)) return -1;
        for (int i=1; i<=7; i++)
            if (data.containsKey("p"+i) && !entries.containsKey(i)) return -1;
        for (int i=1; i<=7; i++)
            if (!entries.containsKey(i) && !ProfileArchive.occupied(c,"_p"+i,spaceIds)) return i;
        return -1;
    }

    static boolean select(Context c, String name, boolean create) {
        if (name == null) return false;
        name = name.trim();
        if (name.isEmpty() || name.length()>24 || name.codePoints().anyMatch(Character::isISOControl)) return false;
        SharedPreferences store = index(c);
        synchronized (store) {
            int id = -1;
            for (Map.Entry<Integer,String> row : entries(c).entrySet()) {
                if (name.equals(row.getValue())) id = row.getKey();
                if (create && name.equalsIgnoreCase(row.getValue())) return false;
            }
            SharedPreferences.Editor edit = store.edit();
            if (create) {
                try { id = freeSlot(c,Collections.emptySet()); }
                catch (IOException | RuntimeException unavailable) { return false; }
                if (id < 1) return false;
                edit.putString("p"+id,name);
            }
            if (id < 0 || archived(c,id)) return false;
            int previous = currentId(c);
            if (edit.putInt("current",id).commit()) return true;
            SharedPreferences.Editor rollback = store.edit().putInt("current",previous);
            if (create) rollback.remove("p"+id);
            rollback.commit();
            return false;
        }
    }
}
