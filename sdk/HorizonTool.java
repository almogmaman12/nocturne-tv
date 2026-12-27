package com.almog.nocturnetv;

import org.json.JSONArray;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.HashSet;
import java.util.Set;
import org.json.JSONObject;

/** Offline SDK. No launcher, device or network access. */
public final class HorizonTool {
    private static String read(Path path) throws Exception {
        if (!Files.isRegularFile(path) || Files.size(path) > ExtensionRegistry.MAX_BYTES)
            throw new IllegalArgumentException("Expected a regular file up to 16384 bytes");
        try (java.io.InputStream in = Files.newInputStream(path)) {
            return ExtensionDocument.read(in);
        }
    }

    private static ExtensionRegistry.Package load(String path) throws Exception {
        return ExtensionRegistry.parse(read(Paths.get(path)));
    }

    private static void describe(ExtensionRegistry.Package p) {
        System.out.println(p.id + " v" + p.version + "  " + p.type + "  build >= " + p.minLauncherBuild);
    }

    private static void screenshot(Path source,Path image,Path output) throws Exception {
        String raw=read(source);
        ExtensionRegistry.parse(raw);
        if (!Files.isRegularFile(image) || Files.size(image)>16*1024*1024)
            throw new IllegalArgumentException("Use a local JPEG or PNG up to 16 MiB");
        java.awt.image.BufferedImage full;
        try (javax.imageio.stream.ImageInputStream input=javax.imageio.ImageIO.createImageInputStream(image.toFile())) {
            if (input==null) throw new IllegalArgumentException("Cannot read screenshot");
            java.util.Iterator<javax.imageio.ImageReader> readers=javax.imageio.ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new IllegalArgumentException("Expected a PNG or JPEG");
            javax.imageio.ImageReader reader=readers.next();
            try {
                reader.setInput(input,true,true);
                String type=reader.getFormatName();
                if (!"png".equalsIgnoreCase(type) && !"jpeg".equalsIgnoreCase(type))
                    throw new IllegalArgumentException("Expected a PNG or JPEG");
                int width=reader.getWidth(0),height=reader.getHeight(0);
                if (width<80 || height<45 || width>7680 || height>4320 || (long)width*height>16_000_000L)
                    throw new IllegalArgumentException("Choose a screenshot between 80 pixels wide and 16 megapixels");
                full=reader.read(0);
            } finally { reader.dispose(); }
        }
        JSONObject result=new JSONObject(raw);
        result.put("minLauncherBuild",Math.max(51,result.getInt("minLauncherBuild")));
        for (int width:new int[]{320,256,192,160,128,96,80}) {
            int height=width*9/16;
            if (width>full.getWidth() || height>full.getHeight()) continue;
            java.awt.image.BufferedImage scaled=new java.awt.image.BufferedImage(width,height,java.awt.image.BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D graphics=scaled.createGraphics();
            try {
                graphics.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                double zoom=Math.min(width/(double)full.getWidth(),height/(double)full.getHeight());
                int w=(int)Math.round(full.getWidth()*zoom),h=(int)Math.round(full.getHeight()*zoom);
                graphics.drawImage(full,(width-w)/2,(height-h)/2,w,h,null);
            } finally { graphics.dispose(); }
            java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
            try (java.util.zip.DeflaterOutputStream packed=new java.util.zip.DeflaterOutputStream(bytes)) {
                for (int y=0;y<height;y++) for (int x=0;x<width;x++) {
                    int pixel=scaled.getRGB(x,y);
                    int sample=((pixel>>8)&0xf800)|((pixel>>5)&0x07e0)|((pixel>>3)&31);
                    packed.write(sample>>>8);packed.write(sample&255);
                }
            }
            String encoded=java.util.Base64.getEncoder().encodeToString(bytes.toByteArray());
            if (encoded.length()>13700) continue;
            result.put("screenshot",new JSONObject().put("width",width).put("rgb565",encoded));
            String text=result.toString()+"\n";
            if (text.getBytes(StandardCharsets.UTF_8).length>ExtensionRegistry.MAX_BYTES) continue;
            ExtensionRegistry.Package item=ExtensionRegistry.parse(text);
            Files.write(output,text.getBytes(StandardCharsets.UTF_8),StandardOpenOption.CREATE_NEW);
            describe(item);
            System.out.println("Screenshot "+width+" x "+height);
            return;
        }
        throw new IllegalArgumentException("Preview and manifest exceed the package limit");
    }

    public static void main(String[] args) {
        try {
            if (args.length==4 && args[0].equals("screenshot")) {
                screenshot(Paths.get(args[1]),Paths.get(args[2]),Paths.get(args[3]));
            } else if (args.length>=3 && args[0].equals("catalog")) {
                JSONArray entries=new JSONArray();
                for (int i=2;i<args.length;i++) {
                    String raw=read(Paths.get(args[i]));
                    ExtensionRegistry.parse(raw);
                    entries.put(new JSONObject(raw));
                }
                String catalog=new JSONObject().put("catalog",1).put("packages",entries).toString()+"\n";
                for (ExtensionRegistry.Package item:ExtensionDocument.catalog(catalog)) describe(item);
                Files.write(Paths.get(args[1]),catalog.getBytes(StandardCharsets.UTF_8),StandardOpenOption.CREATE_NEW);
            } else if (args.length==2 && args[0].equals("check-catalog")) {
                for (ExtensionRegistry.Package item:ExtensionDocument.catalog(read(Paths.get(args[1])))) describe(item);
            } else if (args.length == 4 && args[0].equals("new")) {
                String template = read(Paths.get(args[1]));
                ExtensionRegistry.parse(template);
                JSONObject manifest = new JSONObject(template).put("id",args[2]).put("version",1);
                String encoded = manifest.toString(2) + "\n";
                ExtensionRegistry.Package p = ExtensionRegistry.parse(encoded);
                Files.write(Paths.get(args[3]), encoded.getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE_NEW);
                describe(p);
            } else if (args.length == 3 && args[0].equals("upgrade")) {
                ExtensionRegistry.Package old = load(args[1]), next = load(args[2]);
                if (!old.id.equals(next.id) || !old.type.equals(next.type) || old.version >= next.version)
                    throw new IllegalArgumentException("Keep ID and type and increase version");
                describe(next);
            } else if (args.length >= 2 && args[0].equals("check")) {
                Set<String> ids = new HashSet<>();
                for (int i = 1; i < args.length; i++) {
                    ExtensionRegistry.Package p = load(args[i]);
                    if (!ids.add(p.id)) throw new IllegalArgumentException("Duplicate ID in batch: " + p.id);
                    describe(p);
                }
            } else throw new IllegalArgumentException("Expected check FILES, screenshot MANIFEST IMAGE OUTPUT, catalog OUTPUT FILES, check-catalog FILE, new TEMPLATE ID OUTPUT or upgrade OLD NEW");
        } catch (Exception e) {
            System.err.println("Horizon SDK: " + e.getMessage());
            System.exit(1);
        }
    }
}
