package com.almog.nocturnetv;

import android.content.Context;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.function.Predicate;

/** The caller owns the input stream. Publish only a complete, validated private clip. */
final class VideoStorage {
    private VideoStorage() {}
    static File file(Context context,String suffix) {
        if (suffix==null || !suffix.matches("(?:_p[1-7])?(?:_s[1-9][0-9]?)?"))
            throw new IllegalArgumentException("Space");
        return new File(context.getFilesDir(),"motion-wall"+suffix+".mp4");
    }

    static boolean usable(File file) {
        return file.isFile() && file.length()>0 && file.length()<=VideoLimits.MAX_BYTES;
    }

    static synchronized void importVideo(Context context,String suffix,InputStream in,Predicate<File> inspect)
            throws IOException {
        if (in==null || !LocalSpaces.suffix(context).equals(suffix)) throw new IOException("Unavailable source");
        File target=file(context,suffix);
        File temp=File.createTempFile("import-clip-",".mp4",context.getFilesDir());
        try {
            byte[] buffer=new byte[32*1024];
            long size=0;
            try (FileOutputStream out=new FileOutputStream(temp)) {
                for (int count;(count=in.read(buffer))!=-1;) {
                    if (count==0 || Thread.currentThread().isInterrupted() || (size+=count)>VideoLimits.MAX_BYTES)
                        throw new IOException("Invalid clip length");
                    out.write(buffer,0,count);
                }
                out.getFD().sync();
            }
            if (size==0 || !inspect.test(temp) || !suffix.equals(LocalSpaces.suffix(context))
                    || Thread.currentThread().isInterrupted()) throw new IOException("Clip not accepted");
            Files.move(temp.toPath(),target.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        } finally {
            if (temp.isFile()) temp.delete();
        }
    }

    static synchronized boolean copy(Context context,String from,String to) throws IOException {
        File source=file(context,from),target=file(context,to);
        if (target.exists()) return false;
        if (!source.exists()) return true;
        if (!usable(source)) return false;
        Files.copy(source.toPath(),target.toPath());
        return true;
    }
}
