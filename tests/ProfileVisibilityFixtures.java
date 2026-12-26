package com.almog.nocturnetv;
import android.content.Context;
import android.content.SharedPreferences;
import java.util.Arrays;

public final class ProfileVisibilityFixtures {
    private static int checks;
    private static void check(boolean ok) { if (!ok) throw new AssertionError("Profile visibility "+checks); checks++; }

    public static void main(String[] args) throws Exception {
        Context c=new Context();
        check(LocalProfiles.scope(c,"missing")==null);
        check(LocalProfiles.scope(c,"Home").isEmpty());
        check(!LocalProfiles.archive(c,"Home",true));
        check(!LocalProfiles.archive(c,"unknown",true));
        check(LocalProfiles.select(c,"Library",true));
        check(!LocalProfiles.archive(c,"Library",true));
        new Profile(c).set("theme","violet");
        check(LocalProfiles.scope(c,"Library").equals("_p1"));
        check(LocalProfiles.select(c,"Home",false));
        SharedPreferences index=c.getSharedPreferences("lucent_local_profiles",0);
        index.failNextCommit();
        check(!LocalProfiles.archive(c,"Library",true));
        check(LocalProfiles.names(c).contains("Library"));
        check(LocalProfiles.archive(c,"Library",true));
        check(!LocalProfiles.archive(c,"Library",true));
        check(LocalProfiles.names(c).equals(Arrays.asList("Home")));
        check(LocalProfiles.removed(c).equals(Arrays.asList("Library")));
        check(!LocalProfiles.select(c,"Library",false));
        check(!LocalProfiles.select(c,"library",true));
        check(LocalProfiles.select(c,"Cinema",true));
        check(LocalProfiles.scope(c,"Cinema").equals("_p2"));
        check(LocalProfiles.allNames(c).size()==3);
        index.failNextCommit();
        check(!LocalProfiles.archive(c,"Library",false));
        check(LocalProfiles.removed(c).contains("Library"));
        check(LocalProfiles.archive(c,"Library",false));
        check(LocalProfiles.select(c,"Library",false));
        check(new Profile(c).get("theme","").equals("violet"));
        check(!LocalProfiles.archive(c,"Home",true));
        check(LocalProfiles.removed(c).isEmpty());
        System.out.println("Profile visibility checks: "+checks);
    }
}
