package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.io.FileInputStream;
import java.io.OutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.DirectoryStream;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Space-local index for private JPEGs and built-in wallpaper favorites. */
final class PhotoLibrary {
    static final String ALL = null;
    static final String DEFAULT_ALBUM = "";
    static final String FAVORITES = "*";
    static final int MAX_PHOTOS = 32;
    static final int MAX_ALBUMS = 12;
    static final int MAX_TITLE = 48;
    static final long MAX_PHOTO_BYTES = 8L * 1024 * 1024;

    private static final String STORE = "lucent_photo_library";
    private static final String INDEX = "library";
    static final int MAX_INDEX_LENGTH = 16_384;
    private static final Object LOCK = new Object();
    private static final Pattern SCOPE = Pattern.compile("(?:_p[1-7])?(?:_s(?:[1-9]|[1-5][0-9]|6[0-4]))?");
    private static final Pattern ID = Pattern.compile("[0-9a-f]{32}");
    private static final Set<String> BUILT_IN = new LinkedHashSet<>(Arrays.asList(
            "aurora", "dusk", "porcelain", "obsidian", "tideline", "solid"));

    final String scope;
    private final File directory;
    private final SharedPreferences prefs;

    PhotoLibrary(Context context) {
        this(context, LocalSpaces.suffix(context));
    }

    PhotoLibrary(Context context, String suffix) {
        scope = suffix;
        directory = directory(context, suffix);
        prefs = context.getSharedPreferences(STORE + suffix, Context.MODE_PRIVATE);
    }

    static final class Album {
        final String id;
        final String name;
        final boolean archived;

        private Album(String id, String name, boolean archived) {
            this.id = id;
            this.name = name;
            this.archived = archived;
        }
    }

    static final class Photo {
        final String id;
        final String title;
        final String albumId;
        final boolean favorite;
        final boolean archived;

        private Photo(String id, String title, String albumId, boolean favorite, boolean archived) {
            this.id = id;
            this.title = title;
            this.albumId = albumId;
            this.favorite = favorite;
            this.archived = archived;
        }
    }

    static File directory(Context context, String suffix) {
        if (suffix == null || !SCOPE.matcher(suffix).matches()) {
            throw new IllegalArgumentException("Invalid Space scope");
        }
        return new File(context.getFilesDir(), "photo-library" + suffix);
    }

    static boolean occupied(Context context, String suffix) {
        synchronized (LOCK) {
            PhotoLibrary library = new PhotoLibrary(context, suffix);
            return library.occupied();
        }
    }

    private boolean occupied() {
        try {
            return Files.exists(directory.toPath(), LinkOption.NOFOLLOW_LINKS) || !prefs.getAll().isEmpty();
        } catch (RuntimeException unavailable) {
            return true;
        }
    }

    File file(String id) {
        if (!validId(id)) throw new IllegalArgumentException("Invalid photo ID");
        return new File(directory, id + ".jpg");
    }

    boolean readable() {
        synchronized (LOCK) {
            return read() != null;
        }
    }

    int count() {
        synchronized (LOCK) {
            State state = read();
            return state == null ? MAX_PHOTOS : state.photos.size();
        }
    }

    /** A caller may encode a private JPEG to file(id) and publish it with addPhoto. */
    String newPhotoId() {
        synchronized (LOCK) {
            State state = read();
            if (state == null || state.photos.size() >= MAX_PHOTOS) return null;
            if (!directory.isDirectory() && !directory.mkdirs()) return null;
            if (!Files.isDirectory(directory.toPath(), LinkOption.NOFOLLOW_LINKS)) return null;
            String id;
            do {
                id = freshId();
            } while (state.photos.containsKey(id) || Files.exists(file(id).toPath(), LinkOption.NOFOLLOW_LINKS));
            return id;
        }
    }

    String createAlbum(String name) {
        String label = label(name);
        if (label == null) return null;
        synchronized (LOCK) {
            State state = read();
            if (state == null || state.albums.size() >= MAX_ALBUMS || state.hasName(label, null)) return null;
            String id;
            do {
                id = freshId();
            } while (state.albums.containsKey(id));
            state.albums.put(id, new Album(id, label, false));
            return save(state) ? id : null;
        }
    }

    boolean renameAlbum(String id, String name) {
        String label = label(name);
        return label != null && modify(state -> {
            Album album = state.albums.get(id);
            if (album == null || state.hasName(label, id)) return false;
            state.albums.put(id, new Album(id, label, album.archived));
            return true;
        });
    }

    boolean archiveAlbum(String id, boolean archived) {
        return modify(state -> {
            Album album = state.albums.get(id);
            if (album == null) return false;
            state.albums.put(id, new Album(id, album.name, archived));
            return true;
        });
    }

    List<Album> albums() { return albums(false); }

    List<Album> archivedAlbums() { return albums(true); }

    private List<Album> albums(boolean archived) {
        synchronized (LOCK) {
            State state = read();
            if (state == null) return Collections.emptyList();
            List<Album> results = new ArrayList<>();
            for (Album album : state.albums.values()) {
                if (album.archived == archived) results.add(album);
            }
            return Collections.unmodifiableList(results);
        }
    }

    boolean addPhoto(String id, String title, String albumId) {
        String label = label(title);
        if (!validId(id) || label == null) return false;
        return modify(state -> {
            if (state.photos.size() >= MAX_PHOTOS || state.photos.containsKey(id) || !state.activeAlbum(albumId)
                    || !Files.isDirectory(directory.toPath(), LinkOption.NOFOLLOW_LINKS) || !validFile(file(id))) {
                return false;
            }
            state.photos.put(id, new Photo(id, label, albumId, false, false));
            return true;
        });
    }

    boolean renamePhoto(String id, String title) {
        String label = label(title);
        return label != null && editPhoto(id, (state, photo) ->
                new Photo(id, label, photo.albumId, photo.favorite, photo.archived));
    }

    boolean movePhoto(String id, String albumId) {
        return editPhoto(id, (state, photo) -> state.activeAlbum(albumId)
                ? new Photo(id, photo.title, albumId, photo.favorite, photo.archived) : null);
    }

    boolean favoritePhoto(String id, boolean favorite) {
        return editPhoto(id, (state, photo) -> new Photo(id, photo.title, photo.albumId, favorite, photo.archived));
    }

    boolean archivePhoto(String id, boolean archived) {
        return editPhoto(id, (state, photo) -> new Photo(id, photo.title, photo.albumId, photo.favorite, archived));
    }

    boolean favoriteWallpaper(String key, boolean favorite) {
        if (!BUILT_IN.contains(key)) return false;
        return modify(state -> {
            if (favorite) state.wallpapers.add(key);
            else state.wallpapers.remove(key);
            return true;
        });
    }

    List<String> wallpaperFavorites() {
        synchronized (LOCK) {
            State state = read();
            return state == null ? Collections.emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(state.wallpapers));
        }
    }

    List<Photo> photos(String filter) { return photos(filter, false); }

    List<Photo> favorites() { return photos(FAVORITES); }

    List<Photo> archivedPhotos() { return photos(ALL, true); }

    private List<Photo> photos(String filter, boolean archived) {
        synchronized (LOCK) {
            State state = read();
            if (state == null) return Collections.emptyList();
            List<Photo> results = new ArrayList<>();
            for (Photo photo : state.photos.values()) {
                if (archived) {
                    if (photo.archived) results.add(photo);
                    continue;
                }
                if (photo.archived || !state.activeAlbum(photo.albumId)) continue;
                if (filter == ALL || (FAVORITES.equals(filter) ? photo.favorite : photo.albumId.equals(filter))) {
                    results.add(photo);
                }
            }
            return Collections.unmodifiableList(results);
        }
    }

    /** Photos retain their insertion order, even when their title, favorite flag or album changes. */
    Photo next(String filter, String previousId) {
        List<Photo> photos = photos(filter);
        for (int index = 0; index < photos.size(); index++) {
            if (photos.get(index).id.equals(previousId)) return photos.get((index + 1) % photos.size());
        }
        return photos.isEmpty() ? null : photos.get(0);
    }

    Photo rotation(String filter, long sequence) {
        List<Photo> photos = photos(filter);
        return photos.isEmpty() ? null : photos.get((int) Math.floorMod(sequence, (long)photos.size()));
    }

    /**
     * Copy installed photos and publish the destination index only after every photo is written.
     * Existing data and orphan directories reserve their suffix and cannot be overwritten.
     */
    static boolean copy(Context context, String source, String target) throws IOException {
        if (source == null || source.equals(target)) return false;
        synchronized (LOCK) {
            PhotoLibrary from = new PhotoLibrary(context, source);
            PhotoLibrary to = new PhotoLibrary(context, target);
            State state = from.read();
            if (state == null || to.occupied()) return false;
            if (state.original == null) return true;
            List<File> written = new ArrayList<>();
            boolean created = false;
            boolean published = false;
            try {
                if (!state.photos.isEmpty()) {
                    if (!Files.isDirectory(from.directory.toPath(), LinkOption.NOFOLLOW_LINKS)
                            || !to.directory.mkdir()) return false;
                    created = true;
                    for (Photo photo : state.photos.values()) {
                        File origin = from.file(photo.id);
                        if (!validFile(origin)) return false;
                        File destination = to.file(photo.id);
                        if (!copyPhoto(origin, destination, written) || !validFile(destination)) return false;
                    }
                }
                published = to.write(null, state.original);
                return published;
            } finally {
                if (!published && created && !to.prefs.contains(INDEX)) {
                    for (File file : written) Files.deleteIfExists(file.toPath());
                    Files.deleteIfExists(to.directory.toPath());
                }
            }
        }
    }

    PhotoArchive.Source archiveSource() throws IOException {
        synchronized (LOCK) {
            State state = read();
            if (state == null) throw new IOException("Photo library index is unavailable");
            if (!state.photos.isEmpty() && !Files.isDirectory(directory.toPath(), LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("Photo library directory is unavailable");
            }
            Map<String, File> photos = new LinkedHashMap<>();
            for (String id : state.photos.keySet()) {
                File photo = file(id);
                photos.put(id, photo);
            }
            try {
                return new PhotoArchive.Source(encode(state), photos);
            } catch (JSONException invalid) {
                throw new IOException("Photo library index could not be encoded", invalid);
            }
        }
    }

    boolean canRestoreArchive() throws IOException {
        synchronized (LOCK) {
            return emptyForRestore(read());
        }
    }

    private boolean emptyForRestore(State state) throws IOException {
        if (state == null || !state.photos.isEmpty() || !state.albums.isEmpty() || !state.wallpapers.isEmpty()) {
            return false;
        }
        if (!Files.exists(directory.toPath(), LinkOption.NOFOLLOW_LINKS)) return true;
        if (!Files.isDirectory(directory.toPath(), LinkOption.NOFOLLOW_LINKS)) return false;
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(directory.toPath())) {
            return !entries.iterator().hasNext();
        }
    }

    // A validated preview and its recovery record move as one directory on the same private volume.
    // After process death an empty index can be republished from this complete directory.
    private static final String RESTORING = ".gallery-restore.json";

    void restoreArchive(State archive, File staged) throws IOException {
        synchronized (LOCK) {
            State current = read();
            if (!emptyForRestore(current)) throw new IOException("The active Space gallery is not empty");
            if (archive.photos.isEmpty() && archive.albums.isEmpty() && archive.wallpapers.isEmpty()) return;
            String encoded;
            try {
                encoded = encode(archive);
            } catch (JSONException invalid) {
                throw new IOException("Photo library index could not be encoded", invalid);
            }
            if (encoded.length() > MAX_INDEX_LENGTH) throw new IOException("Gallery index size");
            if (archive.photos.isEmpty()) {
                if (!write(current.original, encoded)) throw new IOException("Could not publish gallery index");
                return;
            }
            Path target = directory.toPath(), source = staged.toPath();
            Path record = source.resolve(RESTORING);
            validateImages(archive, source);
            Files.write(record, encoded.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE, StandardOpenOption.SYNC);
            boolean hadDirectory = Files.isDirectory(target, LinkOption.NOFOLLOW_LINKS);
            boolean moved = false;
            try {
                // The directory may already exist after a canceled image picker. Never remove its contents.
                if (hadDirectory) Files.delete(target);
                Files.move(source, target);
                moved = true;
                if (!write(current.original, encoded)) {
                    if (java.util.Objects.equals(current.original, prefs.getAll().get(INDEX))) {
                        Files.move(target, source);
                        moved = false;
                    }
                    throw new IOException("Could not publish gallery index");
                }
                clearRecord(target);
            } finally {
                if (!moved) {
                    clearRecord(source);
                    if (hadDirectory && Files.notExists(target, LinkOption.NOFOLLOW_LINKS)) Files.createDirectory(target);
                }
            }
        }
    }

    private static void clearRecord(Path root) {
        try { Files.deleteIfExists(root.resolve(RESTORING)); }
        catch (IOException | RuntimeException ignored) { /* Safe to retry after publication. */ }
    }

    private static void validateImages(State state, Path root) throws IOException {
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Missing image directory");
        for (String id : state.photos.keySet()) {
            if (!validFile(root.resolve(id + ".jpg").toFile())) throw new IOException("Missing gallery image");
        }
    }

    private State finishInterruptedRestore(State state) throws IOException {
        Path root = directory.toPath();
        Path record = root.resolve(RESTORING);
        if (state == null || Files.notExists(record, LinkOption.NOFOLLOW_LINKS)) return state;
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)
                || !Files.isRegularFile(record, LinkOption.NOFOLLOW_LINKS)
                || Files.size(record) > 4L * MAX_INDEX_LENGTH) return null;
        String encoded = java.nio.charset.StandardCharsets.UTF_8.newDecoder()
                .decode(java.nio.ByteBuffer.wrap(Files.readAllBytes(record))).toString();
        if (encoded.equals(state.original)) {
            clearRecord(root);
            return state;
        }
        // Existing published metadata wins. A stale record must never replace a later manual edit.
        if (!state.photos.isEmpty() || !state.albums.isEmpty() || !state.wallpapers.isEmpty()) return state;
        State pending = parseIndex(encoded);
        if (pending == null || pending.photos.isEmpty()) return null;
        validateImages(pending, root);
        if (!write(state.original, encoded)) return null;
        clearRecord(root);
        return pending;
    }

    private interface Mutation { boolean apply(State state); }

    private interface PhotoEdit { Photo apply(State state, Photo photo); }

    private boolean editPhoto(String id, PhotoEdit change) {
        return modify(state -> {
            Photo old = state.photos.get(id);
            if (old == null) return false;
            Photo updated = change.apply(state, old);
            if (updated == null) return false;
            state.photos.put(id, updated);
            return true;
        });
    }

    private boolean modify(Mutation change) {
        synchronized (LOCK) {
            State state = read();
            return state != null && change.apply(state) && save(state);
        }
    }

    private State read() {
        try {
            Object value = prefs.getAll().get(INDEX);
            State state = value == null ? new State(null) : value instanceof String ? parseIndex((String)value) : null;
            return finishInterruptedRestore(state);
        } catch (IOException | RuntimeException unavailable) {
            return null;
        }
    }

    static State parseIndex(String raw) {
        try {
            if (raw.length() > MAX_INDEX_LENGTH) return null;
            Object parsed = new ExtensionRegistry.RegistryJson(raw).read();
            if (!(parsed instanceof JSONObject)) return null;
            JSONObject root = (JSONObject)parsed;
            if (root.length() != 4 || !Integer.valueOf(1).equals(root.opt("schema"))) return null;
            JSONArray albums = root.getJSONArray("albums");
            JSONArray photos = root.getJSONArray("photos");
            JSONArray wallpapers = root.getJSONArray("wallpapers");
            if (albums.length() > MAX_ALBUMS || photos.length() > MAX_PHOTOS || wallpapers.length() > BUILT_IN.size()) return null;

            State state = new State(raw);
            for (int i = 0; i < albums.length(); i++) {
                JSONObject entry = albums.getJSONObject(i);
                String id = value(entry, "id");
                String name = value(entry, "name");
                if (entry.length() != 3 || !validId(id) || !clean(name) || state.hasName(name, null)
                        || state.albums.containsKey(id)) return null;
                state.albums.put(id, new Album(id, name, flag(entry, "archived")));
            }
            for (int i = 0; i < photos.length(); i++) {
                JSONObject entry = photos.getJSONObject(i);
                String id = value(entry, "id");
                String title = value(entry, "title");
                String album = value(entry, "album");
                if (entry.length() != 5 || !validId(id) || !clean(title) || state.photos.containsKey(id)
                        || (!DEFAULT_ALBUM.equals(album) && !state.albums.containsKey(album))) return null;
                state.photos.put(id, new Photo(id, title, album, flag(entry, "favorite"), flag(entry, "archived")));
            }
            for (int i = 0; i < wallpapers.length(); i++) {
                Object key = wallpapers.get(i);
                if (!BUILT_IN.contains(key) || !state.wallpapers.add((String)key)) return null;
            }
            return state;
        } catch (JSONException | RuntimeException | StackOverflowError invalid) {
            return null;
        }
    }

    private boolean save(State state) {
        try {
            String updated = encode(state);
            return updated.length() <= MAX_INDEX_LENGTH && write(state.original, updated);
        } catch (JSONException invalid) {
            return false;
        }
    }

    private static String encode(State state) throws JSONException {
        JSONArray albums = new JSONArray();
        JSONArray photos = new JSONArray();
        for (Album value : state.albums.values()) {
            albums.put(new JSONObject().put("id", value.id).put("name", value.name).put("archived", value.archived));
        }
        for (Photo value : state.photos.values()) {
            photos.put(new JSONObject().put("id", value.id).put("title", value.title).put("album", value.albumId)
                    .put("favorite", value.favorite).put("archived", value.archived));
        }
        return new JSONObject().put("schema", 1).put("albums", albums)
                .put("photos", photos).put("wallpapers", new JSONArray(state.wallpapers)).toString();
    }

    private boolean write(String original, String next) {
        if (next.equals(original)) return true;
        try {
            if (prefs.edit().putString(INDEX, next).commit()) return true;
        } catch (RuntimeException unavailable) {
            // A failed Android commit can still update the in-memory preference map.
        }
        try {
            SharedPreferences.Editor rollback = prefs.edit();
            if (original == null) rollback.remove(INDEX);
            else rollback.putString(INDEX, original);
            rollback.commit();
        } catch (RuntimeException unavailable) {
            // Keep any written photo files available for recovery.
        }
        return false;
    }

    private static boolean copyPhoto(File origin, File destination, List<File> writtenFiles) throws IOException {
        try (FileInputStream input = new FileInputStream(origin);
             OutputStream output = Files.newOutputStream(destination.toPath(), StandardOpenOption.CREATE_NEW,
                     StandardOpenOption.WRITE)) {
            writtenFiles.add(destination);
            byte[] buffer = new byte[16_384];
            long written = 0;
            int size;
            while ((size = input.read(buffer)) != -1) {
                written += size;
                if (written > MAX_PHOTO_BYTES) return false;
                output.write(buffer, 0, size);
            }
            return true;
        }
    }

    static boolean validFile(File file) {
        if (!Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS) || file.length() < 4
                || file.length() > MAX_PHOTO_BYTES) return false;
        try (FileInputStream stream = new FileInputStream(file)) {
            return stream.read() == 0xff && stream.read() == 0xd8 && stream.read() == 0xff;
        } catch (IOException unavailable) {
            return false;
        }
    }

    private static String value(JSONObject object, String key) throws JSONException {
        Object value = object.opt(key);
        if (!(value instanceof String)) throw new JSONException("Invalid photo index text");
        return (String)value;
    }

    private static boolean flag(JSONObject object, String key) throws JSONException {
        Object value = object.opt(key);
        if (!(value instanceof Boolean)) throw new JSONException("Invalid photo index boolean");
        return (Boolean)value;
    }

    private static boolean validId(String value) { return value != null && ID.matcher(value).matches(); }

    private static String freshId() { return UUID.randomUUID().toString().replace("-", ""); }

    private static boolean clean(String input) { return input.equals(label(input)); }

    private static String label(String input) {
        if (input == null || input.codePoints().anyMatch(PhotoLibrary::forbiddenText)) return null;
        String name = input.trim();
        if (name.isEmpty() || name.length() > MAX_TITLE || name.codePoints().allMatch(Character::isSpaceChar)) return null;
        return name;
    }

    private static boolean forbiddenText(int code) {
        int type = Character.getType(code);
        return Character.isISOControl(code) || type == Character.FORMAT || type == Character.SURROGATE
                || type == Character.LINE_SEPARATOR || type == Character.PARAGRAPH_SEPARATOR;
    }

    static final class State {
        final String original;
        final Map<String,Album> albums = new LinkedHashMap<>();
        final Map<String,Photo> photos = new LinkedHashMap<>();
        final Set<String> wallpapers = new LinkedHashSet<>();

        State(String original) { this.original = original; }

        boolean activeAlbum(String id) {
            if (DEFAULT_ALBUM.equals(id)) return true;
            Album album = albums.get(id);
            return album != null && !album.archived;
        }

        boolean hasName(String name, String except) {
            String needle = name.toLowerCase(Locale.ROOT);
            for (Album album : albums.values()) {
                if (!album.id.equals(except) && needle.equals(album.name.toLowerCase(Locale.ROOT))) return true;
            }
            return false;
        }
    }
}
