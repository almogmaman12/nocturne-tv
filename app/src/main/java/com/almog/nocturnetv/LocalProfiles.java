package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;

/** The original profile retains the exact original storage names. Integrations stay device-wide. */
final class LocalProfiles {
    private static SharedPreferences index(Context c) {
        return c.getSharedPreferences("lucent_local_profiles",0);
    }
    static String suffix(Context c) {
        int id = index(c).getInt("current",0);
        return id == 0 ? "" : "_p" + id;
    }
    static String current(Context c) { return names(c).get(index(c).getInt("current",0)); }
    static List<String> names(Context c) {
        SharedPreferences data = index(c);
        List<String> names = new ArrayList<>();
        names.add("Home");
        for (int i = 1; i <= 7 && data.contains("p"+i); i++) names.add(data.getString("p"+i,""));
        return names;
    }
    static boolean select(Context c, String name, boolean create) {
        name = name.trim();
        if (name.isEmpty() || name.length()>24 || name.matches(".*\\p{Cntrl}.*")) return false;
        List<String> names = names(c);
        int id = names.indexOf(name);
        SharedPreferences.Editor edit = index(c).edit();
        if (create) {
            if (id >= 0 || names.size() >= 8) return false;
            id = names.size();
            edit.putString("p"+id,name);
        }
        if (id < 0) return false;
        edit.putInt("current",id).apply();
        return true;
    }
}
