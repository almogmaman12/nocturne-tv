package com.almog.nocturnetv;

import android.content.Context;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.StandardCopyOption;

/** Three private, explicitly selected gallery slots are shared by a profile's Spaces. */
final class GalleryVault {
    static final int SLOTS = 3;
    private static final Object LOCK = new Object();
    private final Context context;
    private final String profile;
    final String scope;
    private final File directory;

    GalleryVault(Context context) {
        this.context = context;
        profile = LocalProfiles.suffix(context);
        scope = LocalSpaces.suffix(context);
        directory = new File(context.getFilesDir(), "gallery-backups" + profile);
    }

    /** Called once on the serial gallery queue before the first request in a fresh process. */
    static void removeInterruptedTransfers(Context context) {
        File[] items=context.getFilesDir().listFiles();
        if (items==null) return;
        for (File item:items) {
            try {
                if (!Files.isDirectory(item.toPath(),LinkOption.NOFOLLOW_LINKS)) continue;
                String name=item.getName();
                boolean review=name.matches("photo-archive--?[0-9]+");
                if (!review && !name.matches("gallery-backups(?:_p[1-7])?")) continue;
                File[] files=item.listFiles();
                if (files==null) continue;
                boolean empty=true;
                for (File file:files) {
                    String id=file.getName();
                    boolean temporary=review ? "incoming.zip".equals(id) || ".gallery-restore.json".equals(id)
                            || id.matches("[0-9a-f]{32}[.]jpg") : id.matches("pending--?[0-9]+[.]zip");
                    if (temporary && Files.isRegularFile(file.toPath(),LinkOption.NOFOLLOW_LINKS))
                        Files.deleteIfExists(file.toPath());
                    else empty=false;
                }
                if (review && empty) Files.deleteIfExists(item.toPath());
            } catch (IOException | RuntimeException unavailable) {
                // Private previews are never indexed as live photos. Retry on the next cold start.
            }
        }
    }

    boolean current() {
        return profile.equals(LocalProfiles.suffix(context)) && scope.equals(LocalSpaces.suffix(context));
    }

    private void check() throws IOException {
        if (!current()) throw new IOException("Gallery scope changed");
        if (Files.exists(directory.toPath(), LinkOption.NOFOLLOW_LINKS)
                && !Files.isDirectory(directory.toPath(), LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Gallery backup directory unavailable");
        }
    }

    static final class Slot {
        final int number;
        final long time, size;
        private final GalleryVault owner;
        private final File file;
        private Slot(GalleryVault owner, int number, File file) throws IOException {
            this.owner = owner;
            this.number = number;
            this.file = file;
            boolean exists = Files.exists(file.toPath(), LinkOption.NOFOLLOW_LINKS);
            if (exists && !Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("Gallery slot unavailable");
            }
            time = exists ? file.lastModified() : -1;
            size = exists ? file.length() : -1;
        }
        boolean occupied() { return size >= 0; }
    }

    Slot slot(int number) throws IOException {
        if (number < 1 || number > SLOTS) throw new IOException("Unknown gallery slot");
        check();
        return new Slot(this, number, new File(directory, "gallery-" + number + ".zip"));
    }

    private void unchanged(Slot selected) throws IOException {
        if (selected == null || selected.owner != this) throw new IOException("Unknown gallery backup");
        Slot actual = slot(selected.number);
        if (selected.time != actual.time || selected.size != actual.size) throw new IOException("Backup changed");
    }

    /** Only return a complete, synced file which passes the same checks as an import. Caller owns it. */
    File snapshot(PhotoArchive.JpegValidator validator) throws IOException {
        check();
        Files.createDirectories(directory.toPath());
        File staged = File.createTempFile("pending-", ".zip", directory);
        boolean ready = false;
        try {
            try (FileOutputStream output = new FileOutputStream(staged)) {
                PhotoArchive.exportCurrent(context, scope, output);
                output.getFD().sync();
            }
            try (InputStream source = new FileInputStream(staged);
                    PhotoArchive.Preview preview = PhotoArchive.inspect(context, source, validator)) {
                if (preview.photoCount + preview.albumCount + preview.wallpaperFavoriteCount == 0) {
                    throw new IOException("Empty gallery");
                }
            }
            check();
            ready = true;
            return staged;
        } finally {
            if (!ready) Files.deleteIfExists(staged.toPath());
        }
    }

    void save(Slot selected, PhotoArchive.JpegValidator validator) throws IOException {
        synchronized (LOCK) {
            unchanged(selected);
            File staged = snapshot(validator);
            try {
                unchanged(selected);
                Files.move(staged.toPath(), selected.file.toPath(),
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(staged.toPath());
            }
        }
    }

    PhotoArchive.Preview review(Slot selected, PhotoArchive.JpegValidator validator) throws IOException {
        synchronized (LOCK) {
            unchanged(selected);
            if (!selected.occupied()) throw new IOException("Empty slot");
            try (InputStream source = new FileInputStream(selected.file)) {
                return PhotoArchive.inspect(context, source, validator);
            }
        }
    }
}
