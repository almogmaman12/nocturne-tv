package com.almog.nocturnetv;

import java.net.URI;
import java.net.URISyntaxException;

/** Explicit local destinations only. Validation performs no lookup. */
final class ServerHealthEndpoint {
    private ServerHealthEndpoint() {}

    static URI parse(String value) {
        if (value == null || value.length() > 256) throw invalid();
        try {
            URI uri = new URI(value.trim());
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (!("http".equals(scheme) || "https".equals(scheme)) || host == null
                    || uri.getRawUserInfo() != null || uri.getRawQuery() != null || uri.getRawFragment() != null)
                throw invalid();
            int port = uri.getPort();
            if (port == 0 || port > 65535 || !uri.getRawAuthority().equals(host + (port == -1 ? "" : ":" + port)))
                throw invalid();
            if (!host.matches("(0|[1-9][0-9]{0,2})(\\.(0|[1-9][0-9]{0,2})){3}")) throw invalid();
            String[] parts = host.split("\\.");
            int first = Integer.parseInt(parts[0]), second = Integer.parseInt(parts[1]);
            for (String part : parts) if (Integer.parseInt(part) > 255) throw invalid();
            if (!(first == 10 || first == 172 && second >= 16 && second <= 31 || first == 192 && second == 168))
                throw invalid();
            String path = uri.getRawPath();
            if (path == null || path.contains("//")) throw invalid();
            String canonical = uri.toASCIIString();
            if (canonical.length() > 256) throw invalid();
            return new URI(canonical);
        } catch (URISyntaxException e) {
            throw invalid();
        }
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("Enter a private IPv4 HTTP(S) endpoint");
    }
}
