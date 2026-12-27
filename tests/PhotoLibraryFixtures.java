package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

public final class PhotoLibraryFixtures {
    private static final String STORE = "lucent_photo_library";
    private static final String INDEX = "library";
    private static final byte[] JPEG_HEADER = {(byte)255, (byte)216, (byte)255, (byte)224};
    private static int checks;

    private static void check(boolean ok) {
        checks++;
        if (!ok) throw new AssertionError("Photo library check " + checks + " failed");
    }

    private static SharedPreferences prefs(Context context, String suffix) {
        return context.getSharedPreferences(STORE + suffix, Context.MODE_PRIVATE);
    }

    private static String add(PhotoLibrary library, String title, String album) throws Exception {
        String id = library.newPhotoId();
        check(id != null);
        Files.write(library.file(id).toPath(), JPEG_HEADER);
        check(library.addPhoto(id, title, album));
        return id;
    }

    private static void editing() throws Exception {
        Context context = new Context();
        PhotoLibrary library = new PhotoLibrary(context);
        check("".equals(library.scope));
        check(library.readable() && library.count() == 0);
        String album = library.createAlbum(" גלריה ");
        String trial = library.createAlbum("Trial");
        check(album != null && trial != null && library.albums().size() == 2);
        check("גלריה".equals(library.albums().get(0).name));
        check(library.createAlbum(" trial ") == null);
        check(library.createAlbum("Bad\nlabel") == null);
        check(library.createAlbum("\u200fHidden direction") == null);
        check(library.createAlbum("\u00a0\u00a0") == null);
        check(library.createAlbum(new String(new char[PhotoLibrary.MAX_TITLE + 1]).replace('\0', 'A')) == null);
        check(!library.renameAlbum(trial, "גלריה"));
        check(library.renameAlbum(trial, "One"));
        check(library.renameAlbum(trial, "one"));
        check(!library.archiveAlbum(PhotoLibrary.DEFAULT_ALBUM, true));

        String a = add(library, "Alpha", album);
        String b = add(library, "Beta", PhotoLibrary.DEFAULT_ALBUM);
        String c = add(library, "Gamma", album);
        check(library.count() == 3);
        List<PhotoLibrary.Photo> all = library.photos(PhotoLibrary.ALL);
        check(a.equals(all.get(0).id) && b.equals(all.get(1).id) && c.equals(all.get(2).id));
        check(library.photos(album).size() == 2);
        check(library.photos(PhotoLibrary.DEFAULT_ALBUM).size() == 1);
        check(library.photos("unknown").isEmpty());
        check(c.equals(library.next(album, a).id));
        check(a.equals(library.next(album, c).id));
        check(a.equals(library.next(album, "unknown").id));
        check(c.equals(library.rotation(album, -1).id));
        check(a.equals(library.rotation(album, Long.MIN_VALUE).id));
        check(library.next("unknown", a) == null);
        check(library.rotation("unknown", 0) == null);
        check(library.favoritePhoto(a, true));
        check(library.favoritePhoto(b, true));
        check(library.favorites().size() == 2);
        check(library.renamePhoto(a, "New α"));
        check(!library.renamePhoto(a, "no\tcontrol"));
        check("Alpha".equals(all.get(0).title));
        check("New α".equals(library.photos(album).get(0).title));
        check(library.movePhoto(a, PhotoLibrary.DEFAULT_ALBUM));
        check(!library.movePhoto(c, PhotoLibrary.FAVORITES));
        check(!library.movePhoto(c, PhotoLibrary.ALL));
        check(library.photos(PhotoLibrary.DEFAULT_ALBUM).size() == 2);
        check(!library.addPhoto(a, "Cannot replace", album));
        check(library.favoriteWallpaper("aurora", true));
        check(library.favoriteWallpaper("obsidian", true));
        check(!library.favoriteWallpaper("local", true));
        check(!library.favoriteWallpaper("https://example.test/image", true));
        check(library.wallpaperFavorites().equals(Arrays.asList("aurora", "obsidian")));
        check(library.favoriteWallpaper("aurora", false));

        check(library.archivePhoto(a, true));
        check(library.favorites().size() == 1);
        check(library.archivedPhotos().get(0).id.equals(a));
        check(library.archiveAlbum(album, true));
        check(library.archivedAlbums().get(0).id.equals(album));
        check(library.photos(album).isEmpty() && library.photos(PhotoLibrary.ALL).size() == 1);
        check(!library.movePhoto(b, album));
        check(library.archivePhoto(a, false));
        check(library.archiveAlbum(album, false));
        check(library.photos(PhotoLibrary.ALL).size() == 3);
        check(library.file(a).isFile() && library.file(c).isFile());

        try {
            all.clear();
            throw new AssertionError("Mutable snapshot");
        } catch (UnsupportedOperationException expected) {
            check(true);
        }
        PhotoLibrary later = new PhotoLibrary(context);
        check(later.photos(PhotoLibrary.ALL).size() == 3);
        check(later.wallpaperFavorites().equals(Arrays.asList("obsidian")));
        check(PhotoLibrary.occupied(context, ""));
    }

    private static void isolationAndCopy() throws Exception {
        Context context = new Context();
        PhotoLibrary original = new PhotoLibrary(context);
        String album = original.createAlbum("Collection");
        String id = add(original, "Published", album);
        check(original.favoritePhoto(id, true));
        check(original.archivePhoto(id, true));
        check(original.favoriteWallpaper("tideline", true));
        check(!PhotoLibrary.occupied(context, "_s2"));
        check(PhotoLibrary.copy(context, "", "_s2"));
        check(!PhotoLibrary.copy(context, "", "_s2"));
        check(!PhotoLibrary.copy(context, "", ""));
        PhotoLibrary second = new PhotoLibrary(context, "_s2");
        check(second.archivedPhotos().get(0).id.equals(id));
        check(second.archivedPhotos().get(0).albumId.equals(album));
        check(Arrays.equals(Files.readAllBytes(second.file(id).toPath()), Files.readAllBytes(original.file(id).toPath())));
        check(PhotoLibrary.occupied(context, "_s2"));
        check(!PhotoLibrary.occupied(context, "_p1_s2"));
        check(new PhotoLibrary(context, "_p1_s2").photos(PhotoLibrary.ALL).isEmpty());
        check(second.archivePhoto(id, false));
        check(second.favorites().size() == 1 && original.favorites().isEmpty());
        check(PhotoLibrary.directory(context, "_s3").mkdir());
        check(!PhotoLibrary.copy(context, "", "_s3"));
        prefs(context, "_s4").failNextCommit();
        check(!PhotoLibrary.copy(context, "", "_s4"));
        check(!PhotoLibrary.occupied(context, "_s4"));
        check(PhotoLibrary.copy(context, "", "_s4"));
        Files.write(original.file(id).toPath(), new byte[]{1, 2, 3, 4});
        check(!PhotoLibrary.copy(context, "", "_s5"));
        check(!PhotoLibrary.occupied(context, "_s5"));

        PhotoLibrary onlyFavorites = new PhotoLibrary(context, "_p1");
        check(onlyFavorites.favoriteWallpaper("solid", true));
        check(PhotoLibrary.copy(context, "_p1", "_p2"));
        check(new PhotoLibrary(context, "_p2").wallpaperFavorites().equals(Arrays.asList("solid")));

        try {
            new PhotoLibrary(context, "../../unsafe");
            throw new AssertionError("Unsafe scope");
        } catch (IllegalArgumentException expected) {
            check(true);
        }
        try {
            second.file("../other");
            throw new AssertionError("Unsafe photo ID");
        } catch (IllegalArgumentException expected) {
            check(true);
        }
    }

    private static void limitsAndRecovery() throws Exception {
        Context context = new Context();
        PhotoLibrary library = new PhotoLibrary(context);
        for (int slot = 0; slot < PhotoLibrary.MAX_ALBUMS; slot++) check(library.createAlbum("Album " + slot) != null);
        check(library.createAlbum("At cap") == null);
        check(library.archiveAlbum(library.albums().get(0).id, true));
        check(library.createAlbum("Still at cap") == null);

        String invalid = library.newPhotoId();
        check(!library.addPhoto(invalid, "Missing", ""));
        File file = library.file(invalid);
        Files.write(file.toPath(), new byte[]{1, 2, 3, 4});
        check(!library.addPhoto(invalid, "Corrupt", ""));
        Files.write(file.toPath(), JPEG_HEADER);
        try (RandomAccessFile oversized = new RandomAccessFile(file, "rw")) {
            oversized.setLength(PhotoLibrary.MAX_PHOTO_BYTES + 1);
        }
        check(!library.addPhoto(invalid, "Too large", ""));
        Files.delete(file.toPath());

        String first = add(library, "First", "");
        for (int index = 1; index < PhotoLibrary.MAX_PHOTOS; index++) add(library, "Photo " + index, "");
        check(library.count() == PhotoLibrary.MAX_PHOTOS && library.newPhotoId() == null);
        check(library.archivePhoto(first, true));
        check(library.newPhotoId() == null);

        SharedPreferences store = prefs(context, "");
        String durable = store.getString(INDEX, "");
        store.failNextCommit();
        check(!library.archivePhoto(first, false));
        check(store.getString(INDEX, "").equals(durable));
        check(library.archivedPhotos().size() == 1);

        Context corrupted = new Context();
        PhotoLibrary unusable = new PhotoLibrary(corrupted);
        SharedPreferences broken = prefs(corrupted, "");
        for (String invalidIndex : new String[]{"{}", "{", durable.replace("\"schema\":1", "\"schema\":\"1\""),
                durable.replace("\"archived\":true", "\"archived\":\"true\"")}) {
            broken.edit().putString(INDEX, invalidIndex).commit();
            check(!unusable.readable());
            check(unusable.albums().isEmpty() && unusable.photos(PhotoLibrary.ALL).isEmpty());
            check(unusable.createAlbum("Failure") == null && unusable.newPhotoId() == null);
            check(!unusable.favoriteWallpaper("obsidian", true));
            check(!PhotoLibrary.copy(corrupted, "", "_s6"));
            check(broken.getString(INDEX, "").equals(invalidIndex));
            check(PhotoLibrary.occupied(corrupted, ""));
        }
    }

    public static void main(String[] args) throws Exception {
        editing();
        isolationAndCopy();
        limitsAndRecovery();
        System.out.println("Photo library checks passed (" + checks + " checks)");
    }
}
