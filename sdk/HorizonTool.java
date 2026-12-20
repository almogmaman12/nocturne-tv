package com.almog.nocturnetv;

import java.nio.ByteBuffer;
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
            byte[] bytes = new byte[ExtensionRegistry.MAX_BYTES + 1];
            int n = 0;
            while (n < bytes.length) {
                int count = in.read(bytes, n, bytes.length - n);
                if (count < 0) break;
                n += count;
            }
            if (n == bytes.length) throw new IllegalArgumentException("Package too large");
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes,0,n)).toString();
        }
    }

    private static ExtensionRegistry.Package load(String path) throws Exception {
        return ExtensionRegistry.parse(read(Paths.get(path)));
    }

    private static void describe(ExtensionRegistry.Package p) {
        System.out.println(p.id + " v" + p.version + "  " + p.type + "  build >= " + p.minLauncherBuild);
    }

    public static void main(String[] args) {
        try {
            if (args.length == 4 && args[0].equals("new")) {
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
            } else throw new IllegalArgumentException("Expected check FILES, new TEMPLATE ID OUTPUT or upgrade OLD NEW");
        } catch (Exception e) {
            System.err.println("Horizon SDK: " + e.getMessage());
            System.exit(1);
        }
    }
}
