package com.almog.nocturnetv;

import android.content.Context;
import java.io.*;
import java.nio.file.Files;
import java.util.Arrays;

public final class VideoStorageFixtures {
    static int checks;
    static void check(boolean value) { if (!value) throw new AssertionError("Video storage "+checks); checks++; }
    interface Run {void run() throws Exception;}
    static void rejected(Run test) throws Exception {
        try { test.run(); throw new AssertionError("Expected rejection"); }
        catch (IOException | IllegalArgumentException expected) { checks++; }
    }
    public static void main(String[] args) throws Exception {
        Context c=new Context();
        c.getFilesDir().mkdirs();
        byte[] first={1,2,3,4};
        byte[] next={4,5,6,7};
        File target=VideoStorage.file(c,"");
        check(!VideoStorage.usable(target));
        rejected(()->VideoStorage.file(c,"../other"));
        rejected(()->VideoStorage.file(c,"_p8"));
        rejected(()->VideoStorage.importVideo(c,"_p2",new ByteArrayInputStream(first),f->true));
        rejected(()->VideoStorage.importVideo(c,"",new ByteArrayInputStream(new byte[0]),f->true));
        VideoStorage.importVideo(c,"",new ByteArrayInputStream(first),f->true);
        check(VideoStorage.usable(target));
        check(Arrays.equals(first,Files.readAllBytes(target.toPath())));
        rejected(()->VideoStorage.importVideo(c,"",new ByteArrayInputStream(next),f->false));
        check(Arrays.equals(first,Files.readAllBytes(target.toPath())));
        rejected(()->VideoStorage.importVideo(c,"",new InputStream(){
            public int read() {return 0;}
            public int read(byte[] b) {return b.length;}
        },f->true));
        check(Arrays.equals(first,Files.readAllBytes(target.toPath())));
        check(VideoStorage.copy(c,"","_s1"));
        check(!VideoStorage.copy(c,"","_s1"));
        VideoStorage.importVideo(c,"",new ByteArrayInputStream(next),f->true);
        check(Arrays.equals(next,Files.readAllBytes(target.toPath())));
        check(Arrays.equals(first,Files.readAllBytes(VideoStorage.file(c,"_s1").toPath())));
        check(c.getFilesDir().list((d,n)->n.startsWith("import-clip-")).length==0);
        System.out.println("Video storage checks: "+checks);
    }
}
