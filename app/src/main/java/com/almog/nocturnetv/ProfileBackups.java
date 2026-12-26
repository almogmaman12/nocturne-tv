package com.almog.nocturnetv;

import android.content.Context;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;

/** Three independent local copies per profile. Never rotate an unreadable copy away. */
final class ProfileBackups {
    private final Context context;
    private final String scope;
    private static final Object LOCK = new Object();

    ProfileBackups(Context context) {
        this.context = context;
        scope = LocalProfiles.suffix(context);
    }

    boolean active() { return scope.equals(LocalProfiles.suffix(context)); }

    static final class Entry {
        final int slot;
        final long time;
        final ProfileArchive.Preview preview;
        private final byte[] identity;
        private int order() { return preview == null ? -1 : preview.generation; }
        private Entry(int slot, long time, ProfileArchive.Preview preview, byte[] identity) {
            this.identity = identity;
            this.slot = slot;
            this.time = time;
            this.preview = preview;
        }
    }

    private File file(int slot) throws IOException {
        if (slot < 0 || slot > 2 || !active()) throw new IOException("Profile changed");
        return new File(context.getFilesDir(),"profile-copy" + scope + "-" + slot + ".json");
    }

    List<Entry> list() throws IOException {
        synchronized (LOCK) {
            List<Entry> entries = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                File copy = file(i);
                if (!copy.exists()) continue;
                ProfileArchive.Preview preview = null;
                byte[] identity = null;
                try (InputStream in = new FileInputStream(copy)) {
                    byte[] contents = ProfileArchive.read(in);
                    identity = java.security.MessageDigest.getInstance("SHA-256").digest(contents);
                    preview = ProfileArchive.inspect(contents);
                } catch (Exception invalid) { /* Retain for recovery with a compatible build. */ }
                entries.add(new Entry(i,copy.lastModified(),preview,identity));
            }
            entries.sort(Comparator.comparingInt(Entry::order).thenComparingLong(e -> e.time).reversed());
            return entries;
        }
    }

    byte[] read(Entry entry) throws Exception {
        synchronized (LOCK) {
            File copy = file(entry.slot);
            if (copy.lastModified()!=entry.time || entry.preview==null) throw new IOException("Stale copy");
            try (InputStream in = new FileInputStream(copy)) {
                byte[] data = ProfileArchive.read(in);
                if (!Arrays.equals(entry.identity,java.security.MessageDigest.getInstance("SHA-256").digest(data)))
                    throw new IOException("Copy changed");
                ProfileArchive.inspect(data);
                return data;
            }
        }
    }

    void save() throws Exception {
        synchronized (LOCK) {
            List<Entry> history = list();
            int slot = 0;
            while (slot < 3 && file(slot).exists()) slot++;
            if (slot == 3) {
                Entry oldest = history.get(history.size()-1);
                if (oldest.preview == null) throw new IOException("Unrecognized copy");
                slot = oldest.slot;
            }
            int generation = history.isEmpty() ? 1 : Math.addExact(Math.max(0,history.get(0).order()),1);
            byte[] buffer = ProfileArchive.exportCurrent(context,generation);
            ProfileArchive.inspect(buffer);
            File temp = File.createTempFile("profile-copy-", ".tmp",context.getFilesDir());
            try {
                try (FileOutputStream out = new FileOutputStream(temp)) {
                    out.write(buffer);
                    out.getFD().sync();
                }
                try (InputStream in = new FileInputStream(temp)) {
                    if (!Arrays.equals(buffer,ProfileArchive.read(in))) throw new IOException("Incomplete copy");
                }
                Files.move(temp.toPath(),file(slot).toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            } finally { Files.deleteIfExists(temp.toPath()); }
        }
    }
}
