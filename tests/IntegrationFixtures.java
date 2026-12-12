package com.almog.nocturnetv;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.function.Consumer;

/** Host-side fixtures for the data and transport rules shared with the launcher. */
public final class IntegrationFixtures {
    private static final String ID = "32c9fb1ab0984fad9244633bd15256ae";
    private static final String PARENT = "72c9fb1ab0984fad9244633bd15256ae";

    public static void main(String[] args) throws Exception {
        serverAddresses();
        jellyfinRows();
        releases();
        System.out.println("Integration fixtures passed");
    }

    private static void serverAddresses() {
        equal("https://media.example.org/jellyfin", Jellyfin.normalizeServer(" HTTPS://Media.Example.Org/jellyfin/ "));
        equal("http://192.168.1.45:8096", Jellyfin.normalizeServer("http://192.168.1.45:8096"));
        equal("http://172.31.8.2", Jellyfin.normalizeServer("http://172.31.8.2"));
        checkRejected(Jellyfin::normalizeServer, "http://172.32.8.2");
        checkRejected(Jellyfin::normalizeServer, "http://192.168.1.045");
        checkRejected(Jellyfin::normalizeServer, "http://media.local:8096");
        checkRejected(Jellyfin::normalizeServer, "https://example.org/?api_key=secret");
        checkRejected(Jellyfin::normalizeServer, "https://user:pass@example.org/jellyfin");
    }

    private static void jellyfinRows() throws Exception {
        String[] paths = Jellyfin.feedPaths(ID);
        equal(4, paths.length);
        check(paths[0].startsWith("UserItems/Resume?userId=" + ID));
        check(Jellyfin.legacyResumePath(paths[0]).startsWith("Items/Resume?userId=" + ID));
        equal("32c9fb1a-b098-4fad-9244-633bd15256ae", Jellyfin.clientItemId(ID));
        check(paths[1].contains("includeItemTypes=Movie"));
        check(paths[2].contains("includeItemTypes=Series&sortBy=DateCreated&sortOrder=Descending"));
        check(paths[3].startsWith("Shows/NextUp?userId=" + ID));
        JSONObject episode = new JSONObject().put("Id", ID).put("Name", "First episode")
                .put("Type", "Episode").put("SeriesName", "Example Show").put("IndexNumber", 2)
                .put("ParentIndexNumber", 1).put("RunTimeTicks", 2000L)
                .put("UserData", new JSONObject().put("PlaybackPositionTicks", 1000L))
                .put("ParentBackdropItemId", PARENT)
                .put("ParentBackdropImageTags", new JSONArray().put("tag / 1"));
        JSONArray list = new JSONArray().put(episode).put(new JSONObject().put("Id", "../wrong"));
        JSONArray rows = Jellyfin.parseItems(new JSONObject().put("Items", list).toString(), "fixture");
        equal(1, rows.length());
        Jellyfin.Feed offline = new Jellyfin.Feed(new JSONObject().put("resume", rows), true, "fixture");
        check(offline.offline);
        check(offline.movies.isEmpty());
        Jellyfin.Item row = offline.resume.get(0);
        equal("First episode", row.title);
        equal("Example Show · S01 E02", row.subtitle);
        equal(0.5f, row.progress);
        check(row.imagePath.startsWith("Items/" + PARENT + "/Images/Backdrop/0"));
        check(row.imagePath.endsWith("tag=tag%20%2F%201"));

        JSONObject movie = new JSONObject().put("Id", ID).put("Name", "Example Movie")
                .put("ProductionYear", 2025).put("ImageTags", new JSONObject().put("Primary", "poster"));
        JSONArray latest = Jellyfin.parseItems(new JSONArray().put(movie).toString(), "fixture");
        Jellyfin.Item movieRow = new Jellyfin.Feed(new JSONObject().put("movies", latest), false, "fixture").movies.get(0);
        equal("2025", movieRow.subtitle);
        check(movieRow.imagePath.startsWith("Items/" + ID + "/Images/Primary"));
    }

    private static void releases() throws Exception {
        String digest = "1".repeat(64);
        JSONObject release = new JSONObject().put("tag_name", "v1.1.0").put("body", "Release notes")
                .put("assets", new JSONArray()
                        .put(asset("nocturne-tv-2.apk", "sha256:" + digest))
                        .put(asset("nocturne-tv-3.apk", "invalid"))
                        .put(asset("other-4.apk", "sha256:" + digest)));
        Updates.Release parsed = Updates.parseRelease(release);
        equal(2L, parsed.code);
        equal(456L, parsed.assetId);
        equal(digest, parsed.digest);
        equal("Release notes", parsed.notes);
        check(Updates.allowedAssetRedirect("https://release-assets.githubusercontent.com/a?n=1"));
        check(!Updates.allowedAssetRedirect("https://release-assets.githubusercontent.com.evil.example/a"));
        check(!Updates.allowedAssetRedirect("https://user@objects.githubusercontent.com/a"));
        check(!Updates.allowedAssetRedirect("http://objects.githubusercontent.com/a"));
        release.put("draft", true);
        try {
            Updates.parseRelease(release);
            throw new AssertionError("Draft accepted");
        } catch (java.io.IOException expected) {}
    }

    private static JSONObject asset(String name, String digest) {
        return new JSONObject().put("id", 456).put("name", name).put("digest", digest)
                .put("size", 623).put("state", "uploaded");
    }

    private static void checkRejected(Consumer<String> attempt, String value) {
        try {
            attempt.accept(value);
            throw new AssertionError("Accepted invalid value " + value);
        } catch (IllegalArgumentException expected) {}
    }

    private static void check(boolean condition) {
        if (!condition) throw new AssertionError("Condition failed");
    }

    private static void equal(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
}
