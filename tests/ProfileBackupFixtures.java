package com.almog.nocturnetv;

import android.content.Context;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class ProfileBackupFixtures {
    private static int checks;
    private static void check(boolean ok) { if (!ok) throw new AssertionError("Profile backup " + checks); checks++; }
    private interface Work { void run() throws Exception; }
    private static void reject(Work work) throws Exception {
        try { work.run(); } catch (IOException expected) { checks++; return; }
        throw new AssertionError("Accepted invalid operation " + checks);
    }
    public static void main(String[] args) throws Exception {
        Context c = new Context();
        Path folder = Files.createDirectories(c.getFilesDir().toPath());
        ProfileBackups history = new ProfileBackups(c);
        check(history.list().isEmpty());
        Profile p = new Profile(c);
        p.set("language","he");
        history.save();
        File original = folder.resolve("profile-copy-0.json").toFile();
        check(original.setLastModified(1000000L));
        ProfileBackups.Entry first = history.list().get(0);
        check(first.preview.sourceName.equals("Home"));
        byte[] initial = history.read(first);
        check(Arrays.equals(initial,Files.readAllBytes(original.toPath())));
        p.set("language","en");
        history.save();
        history.save();
        File newest = folder.resolve("profile-copy-2.json").toFile();
        check(newest.setLastModified(500000L));
        check(history.list().get(0).slot==2);
        check(history.list().size()==3);
        history.save();
        check(history.list().size()==3);
        check(original.setLastModified(first.time));
        reject(() -> history.read(first));
        check(history.list().get(0).preview.generation == 4);
        check(!Arrays.equals(initial,Files.readAllBytes(original.toPath())));
        Files.write(original.toPath(),new byte[]{0,1,2});
        check(original.setLastModified(1000000L));
        check(history.list().get(2).preview==null);
        reject(history::save);
        check(Arrays.equals(new byte[]{0,1,2},Files.readAllBytes(original.toPath())));
        check(LocalProfiles.select(c,"Second",true));
        reject(history::list);
        reject(history::save);
        reject(() -> history.read(first));
        ProfileBackups other = new ProfileBackups(c);
        check(other.list().isEmpty());
        other.save();
        check(other.list().get(0).preview.sourceName.equals("Second"));
        check(LocalProfiles.select(c,"Home",false));
        check(history.list().size()==3);
        Context stranded = new Context();
        stranded.getSharedPreferences("nocturne_ui_p1",0).edit().putString("profile",p.json()).commit();
        check(LocalProfiles.select(stranded,"Unrelated",true));
        check(LocalProfiles.suffix(stranded).equals("_p2"));
        check(LocalProfiles.select(stranded,"Home",false));
        check(LocalProfiles.names(stranded).equals(Arrays.asList("Home","Unrelated")));
        check(LocalProfiles.select(stranded,"www.lounge",true));
        check(ProfileArchive.inspect(ProfileArchive.exportCurrent(stranded)).sourceName.equals("www.lounge"));
        Context failed = new Context();
        failed.getSharedPreferences("lucent_local_profiles",0).failNextCommit();
        check(!LocalProfiles.select(failed,"Studio",true));
        check(LocalProfiles.names(failed).size()==1 && LocalProfiles.current(failed).equals("Home"));
        check(LocalProfiles.select(failed,"Studio",true));
        Context backup = new Context();
        backup.getSharedPreferences("nocturne_ui",0).edit().putInt("profile",8)
                .putString("last_good","{\"version\":2,\"mutedSources\":[\"android\",\"tv.hidden\"]}").commit();
        backup.getSharedPreferences("nocturne_layouts",0).edit().putInt("layouts",9)
                .putString("previous","{\"schema\":1,\"layouts\":{}}").commit();
        backup.getSharedPreferences("nocturne_themes",0).edit().putInt("themes",9)
                .putString("previous","{}").commit();
        byte[] saved = ProfileArchive.exportCurrent(backup);
        check(ProfileArchive.inspect(saved).recovered);
        check(ProfileArchive.importAsNew(backup,saved,"New") == 1);
        check(LocalProfiles.select(backup,"New",false));
        check(new Profile(backup).list("mutedSources").equals(Arrays.asList("android","tv.hidden")));
        check(backup.getSharedPreferences("nocturne_ui",0).getInt("profile",0)==8);
        System.out.println("Profile backup checks passed: "+checks);
    }
}
