
package com.almog.nocturnetv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Environment;
import android.util.AtomicFile;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

final class LocalArtwork {
    private static final int WALLPAPER_SIZE = 1280;
    private LocalArtwork() {}

    private static File importedWallpaper(Context context) {
        return new File(context.getFilesDir(), "lucent-wallpaper" + LocalSpaces.suffix(context) + ".jpg");
    }

    static boolean hasWallpaper(Context context) {
        File directory = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        return stableFile(importedWallpaper(context)).isFile()
                || (directory != null && new File(directory, "wallpaper.jpg").isFile());
    }

    static Bitmap wallpaper(Context context) {
        Bitmap image = load(importedWallpaper(context), WALLPAPER_SIZE);
        return image == null ? load(context, "wallpaper.jpg", WALLPAPER_SIZE) : image;
    }

    static Bitmap importWallpaper(Context context, Uri uri) throws IOException {
        return importImage(context, uri, importedWallpaper(context), WALLPAPER_SIZE);
    }

    static void importPhoto(Context context,Uri uri,File target) throws IOException {
        if (!"content".equals(uri.getScheme()) || target.exists()) throw new IOException("Image source unavailable");
        Bitmap image=importImage(context,uri,target,1920);
        image.recycle();
    }

    private static Bitmap importImage(Context context, Uri uri, File target, int limit) throws IOException {
        Bitmap image = decodeImage(context, uri, limit);
        writeImage(image, target);
        return image;
    }

    private static Bitmap decodeImage(Context context, Uri uri, int limit) throws IOException {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.getContentResolver(), uri),
                (decoder, info, source) -> {
                    int width = info.getSize().getWidth();
                    int height = info.getSize().getHeight();
                    if (width < 1 || height < 1 || width > 16384 || height > 16384) {
                        throw new IllegalArgumentException("Unsupported wallpaper dimensions");
                    }
                    float scale = Math.min(1f, limit / (float) Math.max(width, height));
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    decoder.setTargetSize(Math.max(1, Math.round(width * scale)), Math.max(1, Math.round(height * scale)));
                });
    }

    private static void writeImage(Bitmap image, File target) throws IOException {
        AtomicFile file = new AtomicFile(target);
        FileOutputStream output = file.startWrite();
        try {
            if (!image.compress(Bitmap.CompressFormat.JPEG, 88, output)) throw new IOException("Image encode failed");
            file.finishWrite(output);
        } catch (IOException | RuntimeException failure) {
            file.failWrite(output);
            throw failure;
        }
    }

    static File appDirectory(Context context, String suffix) {
        return new File(context.getFilesDir(), "space-banners" + suffix);
    }

    static File stableFile(File file) {
        File backup = new File(file.getPath() + ".bak");
        return backup.isFile() ? backup : file;
    }

    static File appArtwork(Context context, String id) {
        if (!id.matches("[A-Za-z0-9_.]{1,210}")) throw new IllegalArgumentException("Invalid package name");
        return new File(appDirectory(context,LocalSpaces.suffix(context)), id + ".jpg");
    }

    static File selectedApp(Context context, String id) {
        File scoped = stableFile(appArtwork(context,id));
        // A committed zero-byte override selects the factory banner in this Space only.
        if (scoped.exists()) return scoped;
        return stableFile(new File(new File(context.getFilesDir(),"app-artwork"),id + ".jpg"));
    }

    static Bitmap customApp(Context context, String id) { return load(selectedApp(context,id),480); }

    static boolean hasCustomApp(Context context, String id) {
        File file = selectedApp(context,id);
        return file.isFile() && file.length() > 0;
    }

    static void importApp(Context context, String id, Uri uri) throws IOException {
        File destination = appArtwork(context, id);
        Bitmap image = decodeImage(context, uri, 640);
        try {
            synchronized (LocalArtwork.class) {
                File parent = destination.getParentFile();
                if (!parent.isDirectory() && !parent.mkdirs()) throw new IOException("Could not create artwork folder");
                writeImage(image, destination);
            }
        } finally {
            image.recycle();
        }
    }

    static synchronized boolean restoreApp(Context context, String id) {
        AtomicFile marker = new AtomicFile(appArtwork(context,id));
        try {
            FileOutputStream stream = marker.startWrite();
            marker.finishWrite(stream);
            return !hasCustomApp(context,id);
        } catch (IOException failure) { return false; }
    }

    private static File folderArtwork(Context context, String token) {
        if (!token.matches("[a-f0-9]{32}")) throw new IllegalArgumentException("Invalid folder image");
        return new File(new File(context.getFilesDir(), "folder-artwork"), token + ".jpg");
    }

    static Bitmap folder(Context context, String token) { return load(folderArtwork(context, token), 320); }

    static void importFolder(Context context, String token, Uri uri) throws IOException {
        File image = folderArtwork(context, token);
        File parent = image.getParentFile();
        if (!parent.isDirectory() && !parent.mkdirs()) throw new IOException("Cannot create artwork folder");
        importImage(context, uri, image, 480);
    }

    static void removeFolder(Context context, String token) {
        if (token.matches("[a-f0-9]{32}")) new AtomicFile(folderArtwork(context, token)).delete();
    }

    static Bitmap load(Context context, String name, int maxDimension) {
        File directory = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        return directory == null ? null : load(new File(directory, name), maxDimension);
    }

    static Bitmap load(File file, int maxDimension) {
        file = stableFile(file);
        if (!file.isFile() || file.length() == 0 || file.length() > 16_000_000) return null;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), options);
        if (options.outWidth < 1 || options.outHeight < 1
                || options.outWidth > 8192 || options.outHeight > 8192) return null;
        options.inSampleSize = 1;
        while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > maxDimension) {
            options.inSampleSize *= 2;
        }
        options.inJustDecodeBounds = false;
        options.inPreferredConfig = Bitmap.Config.RGB_565;
        return BitmapFactory.decodeFile(file.getPath(), options);
    }
}
