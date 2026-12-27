package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** A bounded, Space-local ZIP with a schema-1 gallery manifest and only its referenced JPEGs. */
final class PhotoArchive {
    private static final String MANIFEST = "gallery.json";
    private static final int MAX_ENTRIES = PhotoLibrary.MAX_PHOTOS + 1;
    private static final int MAX_MANIFEST_BYTES = 4 * PhotoLibrary.MAX_INDEX_LENGTH;
    private static final Pattern PHOTO_NAME = Pattern.compile("[0-9a-f]{32}[.]jpg");
    static final long MAX_BYTES = PhotoLibrary.MAX_PHOTOS * PhotoLibrary.MAX_PHOTO_BYTES
            + MAX_MANIFEST_BYTES + 4096;

    private PhotoArchive() {}

    interface JpegValidator {
        boolean isValid(File jpeg) throws IOException;
    }

    static final class Preview implements AutoCloseable {
        final int photoCount, albumCount, archivedPhotoCount, archivedAlbumCount, wallpaperFavoriteCount;
        private final PhotoLibrary.State state;
        private final Path stage;
        private boolean closed;

        private Preview(PhotoLibrary.State state, Path stage) {
            this.state = state;
            this.stage = stage;
            photoCount = state.photos.size();
            albumCount = state.albums.size();
            wallpaperFavoriteCount = state.wallpapers.size();
            int archivedPhotos = 0;
            int archivedAlbums = 0;
            for (PhotoLibrary.Photo photo : state.photos.values()) if (photo.archived) archivedPhotos++;
            for (PhotoLibrary.Album album : state.albums.values()) if (album.archived) archivedAlbums++;
            archivedPhotoCount = archivedPhotos;
            archivedAlbumCount = archivedAlbums;
        }

        @Override public synchronized void close() throws IOException {
            closed = true;
            discard(stage);
        }
    }

    /** Indexed JPEGs are immutable. Rename, favorite and archive operations only change metadata. */
    static final class Source {
        private final String manifest;
        private final Map<String,File> files;
        Source(String manifest, Map<String,File> files) {
            this.manifest=manifest;
            this.files=new LinkedHashMap<>(files);
        }
    }

    /** The caller owns the output stream. */
    static void exportCurrent(Context context, String expectedScope, OutputStream output) throws IOException {
        if (output == null) throw new IOException("Archive destination is unavailable");
        Source snapshot=inCurrentSpace(context, expectedScope, PhotoLibrary::archiveSource);
        // Neither provider calls nor JPEG reads may hold launcher preference or gallery monitors.
        write(output, snapshot.manifest, snapshot.files);
        if (!expectedScope.equals(LocalSpaces.suffix(context))) throw new IOException("Gallery scope changed");
    }

    static boolean canRestore(Context context, String expectedScope) {
        try {
            return inCurrentSpace(context, expectedScope, PhotoLibrary::canRestoreArchive);
        } catch (IOException | RuntimeException unavailable) {
            return false;
        }
    }

    /** The caller owns the input and must close the returned preview if it abandons the restore. */
    static Preview inspect(Context context, InputStream input, JpegValidator validator) throws IOException {
        if (input == null || validator == null) throw new IOException("Archive or JPEG decoder is unavailable");
        Path root = context.getFilesDir().toPath().toAbsolutePath();
        Files.createDirectories(root);
        Path stage = Files.createTempDirectory(root, "photo-archive-");
        Path archive = stage.resolve("incoming.zip");
        try {
            try (OutputStream output = Files.newOutputStream(archive, StandardOpenOption.CREATE_NEW,
                    StandardOpenOption.WRITE)) {
                transfer(input, output, MAX_BYTES, null);
            }
            PhotoLibrary.State state = extract(archive, stage, validator);
            Files.delete(archive);
            return new Preview(state, stage);
        } catch (IOException | RuntimeException failure) {
            try {
                discard(stage);
            } catch (IOException cleanup) {
                failure.addSuppressed(cleanup);
            }
            throw failure;
        }
    }

    /** Publish a reviewed gallery into the specified empty active Space. */
    static void restore(Context context, String expectedScope, Preview preview) throws IOException {
        if (preview == null) throw new IOException("Archive review is unavailable");
        synchronized (preview) {
            if (preview.closed || !preview.stage.getParent().equals(context.getFilesDir().toPath().toAbsolutePath())) {
                throw new IOException("Archive review is unavailable");
            }
            inCurrentSpace(context, expectedScope, library -> {
                library.restoreArchive(preview.state, preview.stage.toFile());
                return null;
            });
            try {
                preview.close();
            } catch (IOException cleanup) {
                // The gallery is already published. The owner can retry close.
            }
        }
    }

    private interface SpaceOperation<T> {
        T run(PhotoLibrary library) throws IOException;
    }

    private static <T> T inCurrentSpace(Context context, String expectedScope, SpaceOperation<T> operation)
            throws IOException {
        // Match the order used by ProfileArchive: profile index, Space index, then gallery.
        SharedPreferences profiles = context.getSharedPreferences("lucent_local_profiles", Context.MODE_PRIVATE);
        synchronized (profiles) {
            String profile = LocalProfiles.suffix(context);
            SharedPreferences spaces = context.getSharedPreferences("lucent_spaces" + profile, Context.MODE_PRIVATE);
            synchronized (spaces) {
                if (expectedScope == null || !expectedScope.equals(LocalSpaces.suffix(context))) {
                    throw new IOException("The active Space changed");
                }
                return operation.run(new PhotoLibrary(context, expectedScope));
            }
        }
    }

    static void write(OutputStream target, String manifest, Map<String, File> photos) throws IOException {
        byte[] metadata = manifest.getBytes(StandardCharsets.UTF_8);
        if (metadata.length > MAX_MANIFEST_BYTES) throw new IOException("Gallery manifest exceeds its size limit");
        // Close the ZIP writer without taking ownership of the caller's destination.
        try (ZipOutputStream zip = new ZipOutputStream(new FilterOutputStream(target) {
            @Override public void write(byte[] bytes, int offset, int length) throws IOException {
                out.write(bytes, offset, length);
            }
            @Override public void close() throws IOException { flush(); }
        })) {
            CRC32 crc = new CRC32();
            crc.update(metadata);
            writeEntry(zip, MANIFEST, new ByteArrayInputStream(metadata), metadata.length, crc.getValue());
            for (Map.Entry<String, File> photo : photos.entrySet()) {
                crc.reset();
                if (!completeJpeg(photo.getValue())) throw new IOException("A gallery JPEG is unavailable");
                Path path = photo.getValue().toPath();
                long size;
                try (InputStream input = Files.newInputStream(path)) {
                    size = transfer(input, null, PhotoLibrary.MAX_PHOTO_BYTES, crc);
                }
                try (InputStream input = Files.newInputStream(path)) {
                    writeEntry(zip, photo.getKey() + ".jpg", input, size, crc.getValue());
                }
            }
        }
    }

    private static void writeEntry(ZipOutputStream zip, String name, InputStream input, long size, long crc)
            throws IOException {
        ZipEntry entry = new ZipEntry(name);
        entry.setMethod(ZipEntry.STORED);
        entry.setSize(size);
        entry.setCompressedSize(size);
        entry.setCrc(crc);
        entry.setTime(315_662_400_000L); // 1980-01-02 UTC, inside the ZIP timestamp range in every time zone.
        zip.putNextEntry(entry);
        transfer(input, zip, size, null);
        zip.closeEntry();
    }

    private static PhotoLibrary.State extract(Path archive, Path stage, JpegValidator validator) throws IOException {
        Map<String, DirectoryEntry> entries = new LinkedHashMap<>();
        long directoryStart = readDirectory(archive, entries);
        try (ZipInputStream local = new ZipInputStream(Files.newInputStream(archive))) {
            ZipEntry manifest = local.getNextEntry();
            if (manifest == null || !MANIFEST.equals(manifest.getName())) throw new IOException("Missing gallery manifest");
            long position = localLength(manifest, entries.remove(MANIFEST), 0);
            ByteArrayOutputStream metadata = new ByteArrayOutputStream();
            transfer(local, metadata, MAX_MANIFEST_BYTES, null);
            local.closeEntry();
            String index = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(metadata.toByteArray())).toString();
            PhotoLibrary.State state = PhotoLibrary.parseIndex(index);
            if (state == null || entries.size() != state.photos.size()) throw new IOException("Invalid gallery manifest");
            for (String id : state.photos.keySet()) {
                if (!entries.containsKey(id + ".jpg")) throw new IOException("Missing gallery JPEG");
            }
            for (ZipEntry photo; (photo = local.getNextEntry()) != null;) {
                String name = photo.getName();
                position += localLength(photo, entries.remove(name), position);
                Path jpeg = stage.resolve(name);
                try (OutputStream output = Files.newOutputStream(jpeg, StandardOpenOption.CREATE_NEW,
                        StandardOpenOption.WRITE)) {
                    transfer(local, output, PhotoLibrary.MAX_PHOTO_BYTES, null);
                }
                local.closeEntry();
                if (!completeJpeg(jpeg.toFile()) || !validator.isValid(jpeg.toFile())) {
                    throw new IOException("Invalid gallery JPEG");
                }
            }
            if (!entries.isEmpty() || position != directoryStart) throw new IOException("Invalid gallery directory layout");
            return state;
        }
    }

    private static boolean completeJpeg(File jpeg) throws IOException {
        if (!PhotoLibrary.validFile(jpeg)) return false;
        try (RandomAccessFile input = new RandomAccessFile(jpeg, "r")) {
            input.seek(input.length() - 2);
            return input.readUnsignedShort() == 0xffd9;
        }
    }

    private static final class DirectoryEntry {
        final long position, size, crc;

        DirectoryEntry(long position, long size, long crc) {
            this.position = position;
            this.size = size;
            this.crc = crc;
        }
    }

    private static long localLength(ZipEntry local, DirectoryEntry central, long position) throws IOException {
        if (central == null || central.position != position || local.getMethod() != ZipEntry.STORED
                || local.getSize() != central.size || local.getCompressedSize() != central.size
                || local.getCrc() != central.crc || (local.getExtra() != null && local.getExtra().length != 0)) {
            throw new IOException("Invalid gallery ZIP entry");
        }
        // All allowed names are ASCII, with fixed headers and no extra fields or descriptors.
        return 30 + local.getName().length() + local.getSize();
    }

    private static long readDirectory(Path archive, Map<String, DirectoryEntry> entries) throws IOException {
        try (RandomAccessFile input = new RandomAccessFile(archive.toFile(), "r")) {
            long end = input.length() - 22;
            if (end < 0) throw new IOException("Incomplete gallery ZIP");
            input.seek(end);
            if (input.readInt() != 0x504b0506 || input.readInt() != 0) {
                throw new IOException("Invalid gallery ZIP trailer");
            }
            int diskEntries = Short.toUnsignedInt(Short.reverseBytes(input.readShort()));
            int count = Short.toUnsignedInt(Short.reverseBytes(input.readShort()));
            long length = Integer.toUnsignedLong(Integer.reverseBytes(input.readInt()));
            long position = Integer.toUnsignedLong(Integer.reverseBytes(input.readInt()));
            if (count < 1 || count > MAX_ENTRIES || diskEntries != count || input.readShort() != 0
                    || position + length != end) {
                throw new IOException("Invalid gallery ZIP trailer");
            }
            input.seek(position);
            byte[] header = new byte[46];
            ByteBuffer fields = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
            for (int i = 0; i < count; i++) {
                input.readFully(header);
                int flags = fields.getShort(8);
                int nameLength = Short.toUnsignedInt(fields.getShort(28));
                long size = Integer.toUnsignedLong(fields.getInt(24));
                long offset = Integer.toUnsignedLong(fields.getInt(42));
                if (fields.getInt(0) != 0x02014b50 || (flags & ~0x800) != 0
                        || fields.getShort(10) != ZipEntry.STORED || size != Integer.toUnsignedLong(fields.getInt(20))
                        || fields.getShort(30) != 0 || fields.getShort(32) != 0 || fields.getShort(34) != 0
                        || (nameLength != MANIFEST.length() && nameLength != 36) || offset >= position) {
                    throw new IOException("Invalid gallery directory entry");
                }
                byte[] nameBytes = new byte[nameLength];
                input.readFully(nameBytes);
                String name = new String(nameBytes, StandardCharsets.US_ASCII);
                long limit = MANIFEST.equals(name) ? MAX_MANIFEST_BYTES : PhotoLibrary.MAX_PHOTO_BYTES;
                DirectoryEntry entry = new DirectoryEntry(offset, size, Integer.toUnsignedLong(fields.getInt(16)));
                if ((!MANIFEST.equals(name) && !PHOTO_NAME.matcher(name).matches())
                        || size < 1 || size > limit || entries.put(name, entry) != null) {
                    throw new IOException("Invalid or duplicate gallery entry");
                }
            }
            if (input.getFilePointer() != end) throw new IOException("Invalid gallery directory length");
            return position;
        }
    }

    private static long transfer(InputStream input, OutputStream output, long limit, CRC32 crc) throws IOException {
        byte[] buffer = new byte[16_384];
        long total = 0;
        for (int size; (size = input.read(buffer)) != -1;) {
            if (size == 0) {
                int next = input.read();
                if (next == -1) break;
                buffer[0] = (byte) next;
                size = 1;
            }
            if (size > limit - total) throw new IOException("Gallery archive exceeds its size limit");
            total += size;
            if (crc != null) crc.update(buffer, 0, size);
            if (output != null) output.write(buffer, 0, size);
        }
        return total;
    }

    private static void discard(Path stage) throws IOException {
        if (!Files.exists(stage)) return;
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(stage)) {
            for (Path entry : entries) Files.deleteIfExists(entry);
        }
        Files.deleteIfExists(stage);
    }
}
