package com.almog.nocturnetv;

import java.util.*;

public final class WidgetCatalogFixtures {
    private static int checks;
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Widget catalog "+checks);
        checks++;
    }
    private static List<String> find(String query) {
        List<String> found = new ArrayList<>();
        for (WidgetCatalog.Section group : WidgetCatalog.SECTIONS)
            found.addAll(WidgetCatalog.filter(group,query,Collections.singletonMap("server","My café")));
        return found;
    }
    public static void main(String[] args) throws Exception {
        List<String> choices = find("");
        check(choices.size()==30 && new HashSet<>(choices).size()==30);
        check(choices.containsAll(HomeLayouts.MODULES) && HomeLayouts.MODULES.containsAll(choices));
        for (String id : choices) {
            check(!WidgetCatalog.label(id,false).equals(id) && !WidgetCatalog.label(id,true).equals(id));
            check(find(WidgetCatalog.label(id,true)).contains(id));
            HomeLayouts.Layout draft = new HomeLayouts.Layout();
            draft.modules.add(id);
            draft.colors.put(id,"mint");
            draft.intervals.put(id,"30");
            draft.opacity.put(id,"soft");
            draft.cells.put(id,new HomeGrid.Cell(0,0,6,2));
            HomeLayouts.Layout copy = HomeLayouts.Layout.read(draft.json());
            check(HomeLayouts.Layout.REFRESHABLE.contains(id) == "30".equals(copy.copy().intervals.get(id)));
            check(copy.modules.contains(id) && copy.cells.containsKey(id)
                    && "mint".equals(copy.colors.get(id)) && "soft".equals(copy.opacity.get(id)));
        }
        check(find("  café  ").equals(Collections.singletonList("server")));
        check(find("cafe שרת").equals(Collections.singletonList("server")));
        check(find("PHOTO").contains("photos"));
        check(find("פעולות").size()==6);
        check(find("no matching results").isEmpty());
        check(find("music").contains("music"));
        check(find("כתובת ip").contains("ip"));
        System.out.println("Widget catalog checks passed: "+checks);
    }
}
