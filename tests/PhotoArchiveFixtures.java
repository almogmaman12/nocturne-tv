package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;
import org.json.JSONObject;

public final class PhotoArchiveFixtures {
    private static final String MANIFEST = "gallery.json";
    private static int checks;

    private static void check(boolean success) {
        checks++;
        if (!success) throw new AssertionError("Photo archive check " + checks + " failed");
    }

    private interface CheckedAction { void run() throws Exception; }

    private static void rejects(CheckedAction action) throws Exception {
        try {
            action.run();
        } catch (IOException expected) {
            check(true);
            return;
        }
        throw new AssertionError("Unsafe archive operation succeeded");
    }

    private static byte[] jpeg(Color color) throws IOException {
        BufferedImage image = new BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB);
        image.setRGB(1, 1, color.getRGB());
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        check(ImageIO.write(image, "jpg", output));
        return output.toByteArray();
    }

    private static boolean decodes(File jpeg) throws IOException {
        BufferedImage image = ImageIO.read(jpeg);
        return image != null && image.getWidth() == 3 && image.getHeight() == 2;
    }

    private static String add(PhotoLibrary library, String title, String album, byte[] bytes) throws Exception {
        String id = library.newPhotoId();
        check(id != null);
        Files.write(library.file(id).toPath(), bytes);
        check(library.addPhoto(id, title, album));
        return id;
    }

    private static byte[] export(Context context, String scope) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream() {
            @Override public void close() { throw new AssertionError("Caller output was closed"); }
        };
        PhotoArchive.exportCurrent(context, scope, output);
        return output.toByteArray();
    }

    private static PhotoArchive.Preview inspect(Context context, byte[] archive) throws Exception {
        ByteArrayInputStream input = new ByteArrayInputStream(archive) {
            @Override public void close() { throw new AssertionError("Caller input was closed"); }
        };
        return PhotoArchive.inspect(context, input, PhotoArchiveFixtures::decodes);
    }

    private static int stages(Context context) {
        File[] children = context.getFilesDir().listFiles((parent, name) -> name.startsWith("photo-archive-"));
        return children == null ? 0 : children.length;
    }

    public static void main(String[] arguments) throws Exception {
        Context source = new Context();
        PhotoLibrary library = new PhotoLibrary(source);
        String album = library.createAlbum("Gallery 日本語");
        String archivedAlbum = library.createAlbum("Old collection");
        byte[] sky = jpeg(Color.BLUE);
        byte[] park = jpeg(Color.GREEN);
        String skyId = add(library, "Sky", album, sky);
        String parkId = add(library, "Park", archivedAlbum, park);
        check(library.favoritePhoto(skyId, true));
        check(library.favoritePhoto(parkId, true));
        check(library.archivePhoto(parkId, true));
        check(library.archiveAlbum(archivedAlbum, true));
        check(library.favoriteWallpaper("tideline", true));
        add(new PhotoLibrary(source, "_s1"), "Other Space", PhotoLibrary.DEFAULT_ALBUM, sky);
        source.getSharedPreferences("nocturne_ui", 0).edit().putString("token", "unrelated private data").commit();
        byte[] archive = export(source, "");
        Map<String, byte[]> entries = entries(archive);
        check(entries.keySet().equals(new java.util.LinkedHashSet<>(
                Arrays.asList(MANIFEST, skyId + ".jpg", parkId + ".jpg"))));
        check(!new String(entries.get(MANIFEST), StandardCharsets.UTF_8).contains("unrelated"));
        rejects(() -> export(source, "_s1"));

        Context destination = new Context();
        PhotoLibrary restored = new PhotoLibrary(destination);
        check(PhotoArchive.canRestore(destination, ""));
        try (PhotoArchive.Preview preview = inspect(destination, archive)) {
            check(preview.photoCount == 2 && preview.albumCount == 2 && preview.wallpaperFavoriteCount == 1);
            check(preview.archivedAlbumCount == 1 && preview.archivedPhotoCount == 1);
            check(stages(destination) == 1 && restored.count() == 0);
            rejects(() -> PhotoArchive.restore(new Context(), "", preview));
            rejects(() -> PhotoArchive.restore(destination, "_s1", preview));
            PhotoArchive.restore(destination, "", preview);
            rejects(() -> PhotoArchive.restore(destination, "", preview));
        }
        check(stages(destination) == 0 && !PhotoArchive.canRestore(destination, ""));
        check(restored.count() == 2 && restored.albums().get(0).name.equals("Gallery 日本語"));
        check(restored.archivedAlbums().get(0).id.equals(archivedAlbum));
        check(restored.favorites().get(0).id.equals(skyId));
        check(restored.archivedPhotos().get(0).favorite && restored.archivedPhotos().get(0).albumId.equals(archivedAlbum));
        check(restored.wallpaperFavorites().equals(Collections.singletonList("tideline")));
        check(Arrays.equals(sky, Files.readAllBytes(restored.file(skyId).toPath())));
        check(Arrays.equals(park, Files.readAllBytes(restored.file(parkId).toPath())));
        try (PhotoArchive.Preview preview = inspect(destination, archive)) {
            rejects(() -> PhotoArchive.restore(destination, "", preview));
            check(restored.count() == 2 && Arrays.equals(sky, Files.readAllBytes(restored.file(skyId).toPath())));
        }
        check(stages(destination) == 0);

        GalleryVault vault = new GalleryVault(source);
        GalleryVault.Slot slot = vault.slot(1);
        check(!slot.occupied() && vault.current());
        rejects(() -> vault.slot(-1));
        rejects(() -> vault.slot(4));
        rejects(() -> vault.review(slot, PhotoArchiveFixtures::decodes));
        vault.save(slot, PhotoArchiveFixtures::decodes);
        rejects(() -> vault.save(slot, PhotoArchiveFixtures::decodes));
        GalleryVault.Slot first = vault.slot(1);
        check(first.occupied() && first.size == archive.length && !vault.slot(2).occupied());
        rejects(() -> vault.save(first, file -> false));
        check(stages(source) == 0);
        try (PhotoArchive.Preview preview = vault.review(first, PhotoArchiveFixtures::decodes)) {
            check(preview.photoCount == 2 && preview.archivedPhotoCount == 1 && preview.wallpaperFavoriteCount == 1);
        }
        rejects(() -> new GalleryVault(source).save(first, PhotoArchiveFixtures::decodes));
        check(library.createAlbum("Fresh") != null);
        vault.save(first, PhotoArchiveFixtures::decodes);
        rejects(() -> vault.review(first, PhotoArchiveFixtures::decodes));
        try (PhotoArchive.Preview preview = vault.review(vault.slot(1), PhotoArchiveFixtures::decodes)) {
            check(preview.albumCount == 3);
        }
        File abandoned = Files.createTempDirectory(source.getFilesDir().toPath(),"photo-archive-").toFile();
        Files.write(new File(abandoned,"incoming.zip").toPath(),new byte[]{1,2,3});
        Files.write(new File(abandoned,skyId+".jpg").toPath(),sky);
        File backups = new File(source.getFilesDir(),"gallery-backups");
        File partial = File.createTempFile("pending-", ".zip", backups);
        File keep = new File(backups,"pending-keep.zip");
        Files.write(keep.toPath(),new byte[]{1});
        GalleryVault.removeInterruptedTransfers(source);
        check(!abandoned.exists() && !partial.exists() && keep.exists() && vault.slot(1).occupied());
        check(library.count()==2 && library.file(skyId).isFile());
        Object profiles=source.getSharedPreferences("lucent_local_profiles",0);
        Object spaces=source.getSharedPreferences("lucent_spaces",0);
        java.lang.reflect.Field field=PhotoLibrary.class.getDeclaredField("LOCK");
        field.setAccessible(true);
        Object gallery=field.get(null);
        ByteArrayOutputStream unlocked=new ByteArrayOutputStream() {
            @Override public void write(byte[] bytes,int start,int length) {
                if (Thread.holdsLock(profiles) || Thread.holdsLock(spaces) || Thread.holdsLock(gallery))
                    throw new AssertionError("archive stream called under a data lock");
                super.write(bytes,start,length);
            }
        };
        PhotoArchive.exportCurrent(source,"",unlocked);
        check(unlocked.size()>0);
        check(LocalProfiles.select(source, "Guest vault", true));
        check(!vault.current() && !new GalleryVault(source).slot(1).occupied());
        rejects(() -> vault.snapshot(PhotoArchiveFixtures::decodes));
        GalleryVault empty = new GalleryVault(source);
        rejects(() -> empty.save(empty.slot(1), PhotoArchiveFixtures::decodes));
        check(!empty.slot(1).occupied() && stages(source) == 0);
        Context interrupted = new Context();
        PhotoLibrary pending = new PhotoLibrary(interrupted);
        File root = PhotoLibrary.directory(interrupted, "");
        Files.createDirectories(root.toPath());
        File record = new File(root, ".gallery-restore.json");
        Files.write(record.toPath(), entries.get(MANIFEST));
        check(!pending.readable() && record.isFile());
        check(!PhotoArchive.canRestore(interrupted,""));
        Files.write(pending.file(skyId).toPath(), sky);
        Files.write(pending.file(parkId).toPath(), park);
        interrupted.getSharedPreferences("lucent_photo_library",0).failNextCommit();
        check(!pending.readable() && record.isFile() && pending.file(skyId).isFile());
        check(new PhotoLibrary(interrupted).count()==2 && !record.exists());
        check(pending.favorites().get(0).id.equals(skyId) && pending.archivedPhotos().size()==1);
        Files.write(record.toPath(), entries.get(MANIFEST));
        check(pending.readable() && !record.exists());
        check(pending.renamePhoto(skyId,"Saved edit"));
        Files.write(record.toPath(), entries.get(MANIFEST));
        check(pending.favorites().get(0).title.equals("Saved edit"));
        check(!PhotoArchive.canRestore(interrupted,"") && record.isFile());
        Context priorEmpty = new Context();
        PhotoLibrary emptyLibrary = new PhotoLibrary(priorEmpty);
        check(emptyLibrary.newPhotoId()!=null && PhotoArchive.canRestore(priorEmpty,""));
        try (PhotoArchive.Preview reviewed = inspect(priorEmpty,archive)) {
            PhotoArchive.restore(priorEmpty,"",reviewed);
            check(emptyLibrary.count()==2 && stages(priorEmpty)==0);
        }
        rejectionFixtures(archive, entries, skyId);
        rollbackFixtures(archive, skyId);
        System.out.println("Photo archive fixtures passed (" + checks + " checks)");
    }

    private static void rejectionFixtures(byte[] archive, Map<String, byte[]> entries, String photoId) throws Exception {
        Context context = new Context();
        checkInvalid(context, Arrays.copyOf(archive, archive.length - 1));
        checkInvalid(context, Arrays.copyOf(archive, archive.length + 1));
        byte[] corrupt = archive.clone();
        corrupt[30 + MANIFEST.length()] ^= 1;
        checkInvalid(context, corrupt);
        Map<String, byte[]> extra = new LinkedHashMap<>(entries);
        extra.put("../outside.jpg", entries.get(photoId + ".jpg"));
        checkInvalid(context, archive(extra, false));
        Map<String, byte[]> missing = new LinkedHashMap<>(entries);
        missing.remove(photoId + ".jpg");
        checkInvalid(context, archive(missing, false));
        Map<String, byte[]> malformed = new LinkedHashMap<>(entries);
        malformed.put(photoId + ".jpg", new byte[]{(byte)255, (byte)216, (byte)255, (byte)224, (byte)255, (byte)217});
        checkInvalid(context, archive(malformed, false));
        malformed.put(photoId + ".jpg", new byte[(int)PhotoLibrary.MAX_PHOTO_BYTES + 1]);
        checkInvalid(context, archive(malformed, false));
        checkInvalid(context, archive(entries, true));
        JSONObject wrongSchema = new JSONObject(new String(entries.get(MANIFEST), StandardCharsets.UTF_8));
        wrongSchema.put("schema", 2);
        Map<String, byte[]> badIndex = new LinkedHashMap<>(entries);
        badIndex.put(MANIFEST, wrongSchema.toString().getBytes(StandardCharsets.UTF_8));
        checkInvalid(context, archive(badIndex, false));
        String trusted = new String(entries.get(MANIFEST), StandardCharsets.UTF_8);
        badIndex.put(MANIFEST, ("{\"schema\":1," + trusted.substring(1)).getBytes(StandardCharsets.UTF_8));
        checkInvalid(context, archive(badIndex, false));
        badIndex.put(MANIFEST, ("/*comment*/" + trusted).getBytes(StandardCharsets.UTF_8));
        checkInvalid(context, archive(badIndex, false));
        try (PhotoArchive.Preview preview = inspect(context, archive)) {
            check(preview.photoCount == 2 && stages(context) == 1);
        }
        check(stages(context) == 0 && !PhotoLibrary.occupied(context, ""));
    }

    private static void checkInvalid(Context context, byte[] archive) throws Exception {
        rejects(() -> {
            try (PhotoArchive.Preview ignored = inspect(context, archive)) {}
        });
        check(stages(context) == 0 && !PhotoLibrary.occupied(context, ""));
    }

    private static void rollbackFixtures(byte[] archive, String photoId) throws Exception {
        Context destination = new Context();
        PhotoLibrary library = new PhotoLibrary(destination);
        SharedPreferences prefs = destination.getSharedPreferences("lucent_photo_library", Context.MODE_PRIVATE);
        try (PhotoArchive.Preview preview = inspect(destination, archive)) {
            prefs.failNextCommit();
            rejects(() -> PhotoArchive.restore(destination, "", preview));
            check(library.count() == 0 && !prefs.contains("library") && !library.file(photoId).exists());
            check(!PhotoLibrary.occupied(destination, "") && stages(destination) == 1);
            PhotoArchive.restore(destination, "", preview);
            check(library.count() == 2 && stages(destination) == 0);
        }

        Context occupied = new Context();
        PhotoLibrary orphan = new PhotoLibrary(occupied);
        check(orphan.newPhotoId() != null);
        byte[] existing = {1, 2, 3};
        Files.write(orphan.file(photoId).toPath(), existing);
        try (PhotoArchive.Preview preview = inspect(occupied, archive)) {
            check(!PhotoArchive.canRestore(occupied, ""));
            rejects(() -> PhotoArchive.restore(occupied, "", preview));
            check(Arrays.equals(existing, Files.readAllBytes(orphan.file(photoId).toPath())));
        }
        check(stages(occupied) == 0);

        Context switched = new Context();
        try (PhotoArchive.Preview preview = inspect(switched, archive)) {
            check(LocalProfiles.select(switched, "Disposable", true));
            rejects(() -> PhotoArchive.restore(switched, "", preview));
            check(!PhotoLibrary.occupied(switched, "") && !PhotoLibrary.occupied(switched, "_p1"));
            check(PhotoArchive.canRestore(switched, "_p1"));
            PhotoArchive.restore(switched, "_p1", preview);
            check(new PhotoLibrary(switched, "_p1").count() == 2 && !PhotoLibrary.occupied(switched, ""));
        }
    }

    private static Map<String, byte[]> entries(byte[] bytes) throws IOException {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null;) {
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                for (int n; (n = zip.read(buffer)) != -1;) output.write(buffer, 0, n);
                entries.put(entry.getName(), output.toByteArray());
            }
        }
        return entries;
    }

    private static byte[] archive(Map<String, byte[]> entries, boolean compressed) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            for (Map.Entry<String, byte[]> value : entries.entrySet()) {
                ZipEntry entry = new ZipEntry(value.getKey());
                byte[] bytes = value.getValue();
                if (!compressed) {
                    CRC32 crc = new CRC32();
                    crc.update(bytes);
                    entry.setMethod(ZipEntry.STORED);
                    entry.setSize(bytes.length);
                    entry.setCrc(crc.getValue());
                }
                zip.putNextEntry(entry);
                zip.write(bytes);
                zip.closeEntry();
            }
        }
        return output.toByteArray();
    }
}
