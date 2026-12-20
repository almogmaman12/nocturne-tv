package com.almog.nocturnetv;

import org.json.*;
import java.util.*;

public final class FolderTreeFixtures {
    private static int checks;

    public static void main(String[] args) throws Exception {
        AppFolders folders = new AppFolders("{}");
        for (String name : Arrays.asList("Media","Streams","Local","Utilities")) folders.create(name);
        folders.setMembers("Streams",Collections.singletonList("tv.service"));
        folders.style("Streams","color","3");
        check(folders.rootFolders().size()==4);

        folders.moveInto("Streams","Media");
        folders.moveInto("Local","Media");
        check(new HashSet<>(folders.children("Media")).equals(new HashSet<>(Arrays.asList("Streams","Local"))));
        check(!folders.rootFolders().contains("Streams") && folders.rootFolders().contains("Media"));
        check(folders.members("Streams").equals(Collections.singletonList("tv.service")));
        rejects(folders,"Media","Media");
        rejects(folders,"Media","Streams");
        rejects(folders,"Utilities","Streams");
        rejects(folders,"Media","Utilities");
        rejects(folders,"Unknown","Media");
        rejects(folders,"Local","Unknown");

        folders.rename("Media","Screen");
        folders.rename("Streams","Shows");
        folders = new AppFolders(folders.json());
        check(folders.parentOf("Shows").equals("Screen"));
        check(folders.children("Screen").size()==2);
        check(folders.members("Shows").equals(Collections.singletonList("tv.service")));
        check(new JSONObject(folders.json()).getJSONObject(AppFolders.DETAILS)
                .getJSONObject("Shows").getString("color").equals("3"));

        folders.moveInto("Local","Utilities");
        check(folders.children("Screen").equals(Collections.singletonList("Shows")));
        folders.remove("Screen");
        check(folders.parentOf("Shows").isEmpty());
        check(folders.members("Shows").equals(Collections.singletonList("tv.service")));
        folders.moveInto("Local","");
        check(folders.rootFolders().contains("Local"));
        folders.moveInto("Local","Utilities");
        folders.remove("Local");
        check(folders.children("Utilities").isEmpty());

        JSONObject data = new JSONObject().put("A",new JSONObject().put("parent","B"))
                .put("B",new JSONObject().put("parent","A"))
                .put("C",new JSONObject().put("parent","A"))
                .put("D",new JSONObject().put("parent","Unknown"))
                .put("E",new JSONObject().put("parent","E"))
                .put("F",new JSONObject().put("parent",4));
        FolderTree invalid = new FolderTree(Arrays.asList("A","B","C","D","E","F"),data);
        check(invalid.roots().size()==6);
        check(!invalid.canNest("D","A"));
        JSONObject existing = new JSONObject(folders.json());
        JSONObject metadata = existing.getJSONObject(AppFolders.DETAILS);
        metadata.getJSONObject("Shows").put("owner","STREAMING");
        metadata.put("Media",new JSONObject().put("owner","STREAMING"));
        JSONObject appGroups = existing.getJSONObject("categories");
        appGroups.put("Media", new JSONArray());
        metadata.getJSONObject("Shows").put("parent","Media");
        AppFolders imported = new AppFolders(existing.toString());
        AppFolders.Plan plan = imported.plan(Arrays.asList(
                new AppFolders.Entry("com.netflix.ninja",-1,false),
                new AppFolders.Entry("com.disney.disneyplus",-1,false)), false, null);
        check(!plan.after.containsKey("Media"));
        check(!plan.after.containsKey("Shows"));
        System.out.println("Folder tree checks passed: "+checks);
    }

    private static void rejects(AppFolders folders,String child,String parent) throws Exception {
        String before=folders.json();
        try {
            folders.moveInto(child,parent);
            throw new AssertionError("Accepted invalid link");
        } catch (JSONException expected) { check(folders.json().equals(before)); }
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Folder tree check "+(checks+1));
        checks++;
    }
}
