package com.almog.nocturnetv;

import android.content.Context;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** Private per-Space archive. Only known image IDs are mapped to destinations. */
final class ArtworkRecovery {
    private static final int MAX_FILES=256;
    private static final long MAX_IMAGE=16_000_000, MAX_TOTAL=64_000_000;
    private final Context context;
    private final String scope;
    private final File folder;
    private final File snapshot, undo, alternate;
    interface Decoder { boolean valid(File file); }

    ArtworkRecovery(Context c) {
        context=c;
        scope=LocalSpaces.suffix(c);
        folder=c.getFilesDir();
        snapshot=new File(folder,"images"+scope+".zip");
        undo=new File(folder,"images"+scope+"-undo.zip");
        alternate=new File(folder,"images"+scope+"-alternate.zip");
    }

    static final class Entry {
        final String id;
        final long crc,bytes,time;
        final boolean previous;
        private final File source;
        Entry(ZipEntry e,File file,boolean previous) {
            source=file;
            id=e.getName(); crc=e.getCrc(); bytes=e.getSize();
            time=file.lastModified(); this.previous=previous;
        }
    }

    private void requireScope() throws IOException {
        if (!scope.equals(LocalSpaces.suffix(context))) throw new IOException("Changed Space");
    }

    private File destination(String id) throws IOException {
        if ("local".equals(id)) return new File(folder,"lucent-wallpaper"+scope+".jpg");
        if ("phone".equals(id)) return new File(folder,"phone-wallpaper"+scope+".jpg");
        if (id.matches("app-[A-Za-z0-9_.]{1,210}"))
            return new File(LocalArtwork.appDirectory(context,scope),id.substring(4)+".jpg");
        throw new IOException("Unknown asset");
    }

    private static void appIds(File dir,Set<String> ids) throws IOException {
        if (!dir.exists()) return;
        String[] files=dir.list();
        if (files==null) throw new IOException("Unreadable directory");
        for (String name:files) {
            if (name.endsWith(".bak")) name=name.substring(0,name.length()-4);
            if (name.matches("[A-Za-z0-9_.]{1,210}[.]jpg"))
                ids.add("app-"+name.substring(0,name.length()-4));
        }
    }

    private File current(String id) throws IOException {
        File file=LocalArtwork.stableFile(destination(id));
        if (!file.exists() && id.startsWith("app-"))
            file=LocalArtwork.stableFile(new File(new File(folder,"app-artwork"),id.substring(4)+".jpg"));
        return file;
    }

    Map<String,File> images() throws IOException {
        requireScope();
        Set<String> ids=new TreeSet<>(Arrays.asList("local","phone"));
        appIds(new File(folder,"app-artwork"),ids);
        appIds(LocalArtwork.appDirectory(context,scope),ids);
        Map<String,File> result=new LinkedHashMap<>();
        for (String id:ids) {
            File file=current(id);
            if (file.isFile() && file.length()>0) result.put(id,file);
        }
        return result;
    }

    void save(Decoder decoder) throws IOException {
        Map<String,File> files=images();
        if (files.isEmpty()) throw new IOException("No custom images");
        for (File f:files.values()) if (f.length()>MAX_IMAGE || !decoder.valid(f)) throw new IOException("Invalid image");
        write(files,snapshot);
    }

    private void write(Map<String,File> files,File archive) throws IOException {
        if (files.size()>MAX_FILES) throw new IOException("Too many images");
        File tmp=File.createTempFile("artwork-",".tmp",folder);
        try {
            long total=0;
            try (FileOutputStream raw=new FileOutputStream(tmp); ZipOutputStream zip=new ZipOutputStream(raw)) {
                zip.setLevel(Deflater.NO_COMPRESSION);
                for (Map.Entry<String,File> item:files.entrySet()) {
                    File file=item.getValue();
                    if (file.length()>MAX_IMAGE || (total+=file.length())>MAX_TOTAL) throw new IOException("Image limit");
                    zip.putNextEntry(new ZipEntry(item.getKey()));
                    try (InputStream in=new FileInputStream(file)) { copy(in,zip,file.length(),-1); }
                    zip.closeEntry();
                }
                zip.finish();
                raw.getFD().sync();
            }
            requireScope();
            replace(tmp,archive);
        } finally { tmp.delete(); }
    }

    static void replace(File temp,File target) throws IOException {
        Files.move(temp.toPath(),target.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
    }

    private static void copy(InputStream in,OutputStream out,long expected,long crc) throws IOException {
        if (expected<0 || expected>MAX_IMAGE) throw new IOException("Size");
        CRC32 digest=new CRC32();
        long n=0;
        byte[] buffer=new byte[16384];
        for (int r;(r=in.read(buffer))!=-1;) {
            if ((n+=r)>expected) throw new IOException("Oversize");
            digest.update(buffer,0,r);
            out.write(buffer,0,r);
        }
        if (expected!=n || (crc>=0 && crc!=digest.getValue())) throw new IOException("Damaged image");
    }

    List<Entry> list(boolean previous) throws IOException {
        if (!previous) return archiveEntries(snapshot);
        List<Entry> items=new ArrayList<>(archiveEntries(undo));
        items.addAll(archiveEntries(alternate));
        items.sort((a,b)->Long.compare(b.time,a.time));
        return items;
    }

    List<Entry> inspect(int slot) throws IOException {
        return archiveEntries(slot==0?snapshot:slot==1?undo:alternate);
    }

    private List<Entry> archiveEntries(File archive) throws IOException {
        requireScope();
        boolean previous=!archive.equals(snapshot);
        List<Entry> items=new ArrayList<>();
        if (!archive.exists()) return items;
        if (archive.length()>MAX_TOTAL+1_000_000) throw new IOException("Archive too large");
        try (ZipFile zip=new ZipFile(archive)) {
            if (zip.size()>MAX_FILES) throw new IOException("Too many entries");
            Enumeration<? extends ZipEntry> rows=zip.entries();
            Set<String> seen=new HashSet<>();
            long total=0;
            while(rows.hasMoreElements()) {
                ZipEntry e=rows.nextElement();
                destination(e.getName());
                if (!seen.add(e.getName()) || e.getCrc()<0 || e.getSize()<0 || e.getSize()>MAX_IMAGE
                        || (total+=e.getSize())>MAX_TOTAL) throw new IOException("Invalid archive");
                items.add(new Entry(e,archive,previous));
            }
        }
        return items;
    }

    void restore(Entry item,Decoder decoder) throws IOException {
        requireScope();
        File target=destination(item.id);
        File parent=target.getParentFile();
        if (!parent.isDirectory() && !parent.mkdirs()) throw new IOException("Storage");
        if (new File(target+".bak").exists() || new File(target+".new").exists())
            throw new IOException("Interrupted write");
        File tmp=File.createTempFile("restoring-",".tmp",parent);
        try {
            File archive=item.source;
            if (!archive.equals(snapshot) && !archive.equals(undo) && !archive.equals(alternate))
                throw new IOException("Wrong Space");
            try (ZipFile zip=new ZipFile(archive)) {
                ZipEntry e=zip.getEntry(item.id);
                if (e==null || e.getCrc()!=item.crc || e.getSize()!=item.bytes || archive.lastModified()!=item.time)
                    throw new IOException("Changed archive");
                try (InputStream in=zip.getInputStream(e); FileOutputStream out=new FileOutputStream(tmp)) {
                    copy(in,out,item.bytes,item.crc);
                    out.getFD().sync();
                }
            }
            if (item.bytes==0 ? !item.id.startsWith("app-") : !decoder.valid(tmp)) throw new IOException("Unreadable image");
            requireScope();
            File prior=current(item.id);
            // Retain the source even if replacing the destination fails or the process exits.
            File next = item.previous ? (archive.equals(undo) ? alternate : undo)
                    : (undo.lastModified()<=alternate.lastModified() ? undo : alternate);
            if (prior.exists()) write(Collections.singletonMap(item.id,prior),next);
            requireScope();
            replace(tmp,target);
        } finally { tmp.delete(); }
    }
}
