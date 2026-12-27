package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Local preferences are separate from package manifests and never grant capabilities. */
final class ExtensionOptions {
    private final Context context;
    private final SharedPreferences store;
    private final String scope;
    ExtensionOptions(Context context) {
        this.context=context;
        scope=LocalSpaces.suffix(context);
        store=context.getSharedPreferences("horizon_extensions"+LocalProfiles.suffix(context),Context.MODE_PRIVATE);
    }

    private static String prefix(String id) { return "package/"+id+"/"; }
    boolean live() { return scope.equals(LocalSpaces.suffix(context)); }
    boolean allowed(String id) {
        Object flag=store.getAll().get(prefix(id)+"blocked"+scope);
        return live() && (flag==null || Boolean.FALSE.equals(flag));
    }
    boolean pinned(String id) { return live() && Boolean.TRUE.equals(store.getAll().get(prefix(id)+"pinned")); }
    String title(ExtensionRegistry.Package item,boolean hebrew) {
        Object label=store.getAll().get(prefix(item.id)+"name");
        return live() && label instanceof String && LucentThemes.validName((String)label)?(String)label:item.title(hebrew);
    }
    boolean configure(ExtensionRegistry registry,ExtensionRegistry.Package target,String action,String value) {
        if (!live() || ExtensionDocument.current(registry,target)==null || value==null) return false;
        SharedPreferences.Editor edit=store.edit();
        String base=prefix(target.id);
        if ("name".equals(action)) {
            String label=value.trim();
            if (label.isEmpty()) edit.remove(base+"name");
            else if (LucentThemes.validName(label)) edit.putString(base+"name",label);
            else return false;
        } else if (("pin".equals(action) || "block".equals(action)) && ("on".equals(value) || "off".equals(value))) {
            String key=base+("pin".equals(action)?"pinned":"blocked"+scope);
            if ("on".equals(value)) edit.putBoolean(key,true); else edit.remove(key);
        } else return false;
        return edit.commit();
    }
    void removed(String id) {
        if (!live()) return;
        SharedPreferences.Editor edit=store.edit();
        for (String key:store.getAll().keySet()) if (key.startsWith(prefix(id))) edit.remove(key);
        edit.apply();
    }
    List<ExtensionRegistry.Package> sorted(List<ExtensionRegistry.Package> source) {
        List<ExtensionRegistry.Package> copy=new ArrayList<>(source);
        Collections.sort(copy,Comparator.comparingInt(item->pinned(item.id)?0:1));
        return copy;
    }
}
