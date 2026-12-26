package com.almog.nocturnetv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Validates Companion banners and commits one Space-scoped override at a time. */
final class PhoneAppArtwork {
    private static final int MAX_DIMENSION = 640;
    private static final int MAX_BASE64_LENGTH = 600_000;
    private static final int MAX_EXISTING_FILE = 16_000_000;

    private PhoneAppArtwork() {}

    static byte[] prepare(String jpeg) throws IOException {
        if (jpeg.length() < 4 || jpeg.length() > MAX_BASE64_LENGTH
                || jpeg.length() % 4 != 0) throw new IOException("Invalid app banner");
        byte[] encoded = Base64.decode(jpeg, Base64.NO_WRAP);
        if (!Base64.encodeToString(encoded, Base64.NO_WRAP).equals(jpeg)
                || encoded.length < 4
                || encoded[0] != (byte) 0xff || encoded[1] != (byte) 0xd8
                || encoded[encoded.length - 2] != (byte) 0xff || encoded[encoded.length - 1] != (byte) 0xd9) {
            throw new IOException("Invalid app banner");
        }

        Bitmap bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(encoded)),
                (decoder, info, source) -> {
                    int width = info.getSize().getWidth();
                    int height = info.getSize().getHeight();
                    if (!"image/jpeg".equals(info.getMimeType()) || width < 1 || height < 1
                            || width > MAX_DIMENSION || height > MAX_DIMENSION) {
                        throw new IllegalArgumentException("Invalid app banner format or dimensions");
                    }
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    decoder.setOnPartialImageListener(error -> false);
                });
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 88, output)
                    || output.size() > MAX_BASE64_LENGTH / 4 * 3) throw new IOException("Cannot encode app banner");
            return output.toByteArray();
        } finally {
            bitmap.recycle();
        }
    }

    static String revision(Context context, String id) throws IOException {
        synchronized (LocalArtwork.class) {
            return readRevision(context, id);
        }
    }

    private static String readRevision(Context context, String id) throws IOException {
        File destination = LocalArtwork.appArtwork(context, id);
        File selected = LocalArtwork.selectedApp(context, id);
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException impossible) {
            throw new IOException(impossible);
        }
        digest.update(destination.getPath().getBytes(StandardCharsets.UTF_8));
        digest.update((byte) 0);
        digest.update(selected.getPath().getBytes(StandardCharsets.UTF_8));
        if (selected.exists()) {
            if (!selected.isFile() || selected.length() > MAX_EXISTING_FILE) throw new IOException("Cannot read app banner");
            digest.update((byte) 0);
            try (FileInputStream input = new FileInputStream(selected)) {
                byte[] buffer = new byte[8192];
                int total = 0;
                for (int count; (count = input.read(buffer)) != -1;) {
                    total += count;
                    if (total > MAX_EXISTING_FILE) throw new IOException("Cannot read app banner");
                    digest.update(buffer, 0, count);
                }
            }
        }
        return Base64.encodeToString(digest.digest(), Base64.NO_WRAP);
    }

    static void save(Context context, String id, String expectedRevision, byte[] prepared) throws IOException {
        synchronized (LocalArtwork.class) {
            if (prepared == null || !readRevision(context, id).equals(expectedRevision)) {
                throw new IOException("App banner changed");
            }
            File destination = LocalArtwork.appArtwork(context, id);
            if (!LocalArtwork.stableFile(destination).equals(destination)) {
                throw new IOException("App banner requires recovery");
            }
            File directory = destination.getParentFile();
            if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("Cannot create app banner directory");
            File temp = File.createTempFile("companion-banner-", ".tmp", directory);
            try {
                try (FileOutputStream output = new FileOutputStream(temp)) {
                    output.write(prepared);
                    output.getFD().sync();
                }
                Files.move(temp.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } finally {
                if (temp.exists()) temp.delete();
            }
        }
    }
}
