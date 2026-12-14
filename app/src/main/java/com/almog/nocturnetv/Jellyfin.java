package com.almog.nocturnetv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.text.InputType;
import android.util.AtomicFile;
import android.util.LruCache;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Consumer;

public final class Jellyfin implements AutoCloseable {
    private static final int ROW_LIMIT = 10;
    private static final int JSON_LIMIT = 1_048_576;
    private static final int ART_LIMIT = 786_432;
    private static final int ART_DISK_LIMIT = 16 * 1024 * 1024;
    private static final String PACKAGE = "org.jellyfin.androidtv";
    private static final String JELLYFIN = "Jellyfin";
    private static final String CONNECTION = "connection";
    private static final String SERVER = "server";

    private final Activity activity;
    private final BooleanSupplier useHebrew;
    private final Consumer<AlertDialog> styleDetails;
    private final SharedPreferences preferences;
    private final File artworkDirectory;
    private final AtomicFile cachedFeed;
    private final ExecutorService network = Executors.newSingleThreadExecutor();
    private final ExecutorService artwork = Executors.newFixedThreadPool(2);
    private final LruCache<String, Bitmap> images = new LruCache<String, Bitmap>(3 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap bitmap) { return bitmap.getAllocationByteCount(); }
    };
    private final Map<String, List<WeakReference<ImageView>>> imageRequests = new HashMap<>();
    private final Set<String> unavailableArtwork = new HashSet<>();
    private volatile boolean closed;
    private volatile boolean offline;
    private volatile Session session;
    private boolean signingIn;

    public Jellyfin(Activity activity, BooleanSupplier useHebrew, Consumer<AlertDialog> styleDetails) {
        this.activity = activity;
        this.useHebrew = useHebrew;
        this.styleDetails = styleDetails;
        preferences = activity.getSharedPreferences("jellyfin", Context.MODE_PRIVATE);
        artworkDirectory = new File(activity.getCacheDir(), "jellyfin-artwork");
        cachedFeed = new AtomicFile(new File(activity.getCacheDir(), "jellyfin-feed.json"));
    }

    public boolean configured() {
        return preferences.contains(CONNECTION);
    }

    public void configure(Runnable refresh) {
        if (signingIn) return;
        IntegrationSupport.Form form = new IntegrationSupport.Form(activity, useHebrew.getAsBoolean());
        EditText address = form.field(label("Server URL", "כתובת השרת"),
                preferences.getString(SERVER, ""), InputType.TYPE_TEXT_VARIATION_URI);
        EditText username = form.field(label("Username", "שם משתמש"), "", InputType.TYPE_TEXT_VARIATION_NORMAL);
        EditText password = form.field(label("Password", "סיסמה"), "", InputType.TYPE_TEXT_VARIATION_PASSWORD);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(JELLYFIN)
                .setView(form.scroll)
                .setNegativeButton(configured() ? label("Disconnect", "ניתוק") : label("Cancel", "ביטול"),
                        (d, w) -> { if (configured()) disconnect(refresh); })
                .setNeutralButton(label("Quick Connect", "חיבור מהיר"), null)
                .setPositiveButton(label("Sign in", "כניסה"), null)
                .create();
        dialog.setOnShowListener(d -> {
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                String server = readServer(address);
                if (server == null) return;
                permitConnection(server, () -> { dialog.dismiss(); quickConnect(server, refresh); });
            });
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String server = readServer(address);
                if (server == null) return;
                String name = username.getText().toString().trim();
                if (name.isEmpty()) {
                    username.setError(label("Enter a username", "יש להזין שם משתמש"));
                    username.requestFocus();
                    return;
                }
                permitConnection(server, () -> {
                    String secret = password.getText().toString();
                    password.setText("");
                    dialog.dismiss();
                    authenticate(server, name, secret, refresh);
                });
            });
        });
        showDialog(dialog);
    }

    private String readServer(EditText address) {
        try {
            return normalizeServer(address.getText().toString());
        } catch (IllegalArgumentException e) {
            address.setError(label("Use HTTPS or an HTTP address on your private IPv4 network",
                    "יש להשתמש ב־HTTPS או בכתובת HTTP פרטית ברשת המקומית"));
            address.requestFocus();
            return null;
        }
    }

    private void permitConnection(String server, Runnable proceed) {
        if (!server.startsWith("http://")) {
            proceed.run();
            return;
        }
        showDialog(new AlertDialog.Builder(activity).setTitle(label("Use local HTTP?", "להשתמש ב־HTTP מקומי?"))
                .setMessage(label("Jellyfin traffic, including sign-in, is unencrypted on HTTP. Use this only on a trusted network.",
                        "תעבורת Jellyfin, כולל הכניסה, אינה מוצפנת ב־HTTP. יש להשתמש רק ברשת מהימנה."))
                .setNegativeButton(label("Cancel", "ביטול"), null)
                .setPositiveButton(label("Connect", "חיבור"), (d, w) -> proceed.run()).create());
    }

    static String normalizeServer(String value) {
        try {
            URI input = URI.create(value.trim()).normalize();
            String scheme = input.getScheme();
            String host = input.getHost();
            if (host == null || input.getRawUserInfo() != null || input.getRawQuery() != null
                    || input.getRawFragment() != null || input.getPort() > 65535 || input.getPort() == 0) {
                throw new IllegalArgumentException("Invalid server URL");
            }
            if (!"https".equalsIgnoreCase(scheme)
                    && !("http".equalsIgnoreCase(scheme) && privateIpv4(host))) {
                throw new IllegalArgumentException("HTTPS or private IPv4 required");
            }
            String path = input.getRawPath();
            if (path.contains("\\") || path.toLowerCase(Locale.ROOT).contains("%2f")) {
                throw new IllegalArgumentException("Invalid server path");
            }
            return scheme.toLowerCase(Locale.ROOT) + "://" + host.toLowerCase(Locale.ROOT)
                    + (input.getPort() < 0 ? "" : ":" + input.getPort()) + path.replaceAll("/+$", "");
        } catch (NullPointerException e) {
            throw new IllegalArgumentException("Invalid server URL");
        }
    }

    private static boolean privateIpv4(String host) {
        if (!host.matches("(?:0|[1-9][0-9]{0,2})(?:\\.(?:0|[1-9][0-9]{0,2})){3}")) return false;
        String[] parts = host.split("\\.");
        int first = Integer.parseInt(parts[0]);
        int second = Integer.parseInt(parts[1]);
        for (String part : parts) if (Integer.parseInt(part) > 255) return false;
        return first == 10 || (first == 192 && second == 168) || (first == 172 && second >= 16 && second <= 31);
    }

    private void quickConnect(String server, Runnable refresh) {
        signingIn = true;
        network.execute(() -> {
            try {
                JSONObject result = new JSONObject(request(server, "QuickConnect/Initiate", null, new JSONObject()));
                String code = result.getString("Code");
                String secret = result.getString("Secret");
                onMain(() -> {
                    signingIn = false;
                    if (!code.matches("[0-9]{6}") || secret.length() > 256) {
                        toast("Jellyfin returned an invalid sign-in code.", "השרת החזיר קוד כניסה לא תקין.");
                        return;
                    }
                    quickConnectDialog(server, code, secret, refresh);
                });
            } catch (Exception e) {
                signInError(e);
            }
        });
    }

    private void quickConnectDialog(String server, String code, String secret, Runnable refresh) {
        AtomicBoolean dismissed = new AtomicBoolean();
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle(label("Quick Connect", "חיבור מהיר"))
                .setMessage(code + "\n\n" + label("Approve this code in the Jellyfin client you already use. Then select Check approval.",
                        "יש לאשר את הקוד בלקוח Jellyfin שכבר בשימוש, ואז לבחור בדיקת אישור."))
                .setNegativeButton(label("Cancel", "ביטול"), null)
                .setPositiveButton(label("Check approval", "בדיקת אישור"), null)
                .create();
        dialog.setOnDismissListener(d -> dismissed.set(true));
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (signingIn) return;
            signingIn = true;
            network.execute(() -> {
                try {
                    JSONObject status = new JSONObject(request(server,
                            "QuickConnect/Connect?secret=" + IntegrationSupport.encode(secret), null, null));
                    if (!status.optBoolean("Authenticated")) {
                        onMain(() -> {
                            signingIn = false;
                            toast("The code is still waiting for approval.", "הקוד עדיין ממתין לאישור.");
                        });
                        return;
                    }
                    if (dismissed.get()) {
                        onMain(() -> signingIn = false);
                        return;
                    }
                    JSONObject body = new JSONObject().put("Secret", secret);
                    saveLogin(server, request(server, "Users/AuthenticateWithQuickConnect", null, body));
                    onMain(() -> { dialog.dismiss(); signedIn(refresh); });
                } catch (Exception e) {
                    signInError(e);
                }
            });
        }));
        showDialog(dialog);
    }

    private void authenticate(String server, String username, String password, Runnable refresh) {
        signingIn = true;
        network.execute(() -> {
            try {
                JSONObject body = new JSONObject().put("Username", username).put("Pw", password);
                saveLogin(server, request(server, "Users/AuthenticateByName", null, body));
                onMain(() -> signedIn(refresh));
            } catch (Exception e) {
                signInError(e);
            }
        });
    }

    private void signedIn(Runnable refresh) {
        signingIn = false;
        toast("Jellyfin connected.", "החיבור ל־Jellyfin הצליח.");
        refresh.run();
    }

    private void signInError(Exception failure) {
        onMain(() -> {
            signingIn = false;
            if (failure instanceof IntegrationSupport.HttpStatus
                    && ((IntegrationSupport.HttpStatus) failure).status == 401) {
                toast("Jellyfin declined sign-in. Check credentials or Quick Connect settings.",
                        "Jellyfin דחה את הכניסה. יש לבדוק את פרטי הכניסה או את הגדרות החיבור המהיר.");
            } else {
                toast("Couldn't connect to Jellyfin. Check the server address and try again.",
                        "לא ניתן להתחבר ל־Jellyfin. יש לבדוק את כתובת השרת ולנסות שוב.");
            }
        });
    }

    private void saveLogin(String server, String response) throws Exception {
        JSONObject auth = new JSONObject(response);
        String token = auth.getString("AccessToken");
        String userId = auth.getJSONObject("User").getString("Id");
        if (!isItemId(userId) || !token.matches("[A-Za-z0-9._-]{16,512}")) {
            throw new IOException("Unexpected sign-in response");
        }
        JSONObject credentials = new JSONObject().put("user", userId).put("token", token);
        String encrypted = IntegrationSupport.encrypt("jellyfin:" + server, credentials.toString());
        if (!preferences.edit().putString(CONNECTION, encrypted).putString(SERVER, server).commit()) {
            throw new IOException("Unable to save Jellyfin connection");
        }
        session = new Session(server, userId, token);
        cachedFeed.delete();
        images.evictAll();
        offline = false;
        onMain(unavailableArtwork::clear);
    }

    private void disconnect(Runnable refresh) {
        signingIn = true;
        network.execute(() -> {
            Session old = session;
            try {
                if (old == null) old = restoreSession();
            } catch (Exception ignored) {}
            if (!preferences.edit().remove(CONNECTION).commit()) {
                onMain(() -> {
                    signingIn = false;
                    toast("Couldn't remove the connection.", "לא ניתן להסיר את החיבור.");
                });
                return;
            }
            session = null;
            cachedFeed.delete();
            images.evictAll();
            clearArtwork();
            onMain(() -> {
                signingIn = false;
                unavailableArtwork.clear();
                refresh.run();
            });
            if (old != null) {
                try { request(old.server, "Sessions/Logout", old.token, new JSONObject()); }
                catch (Exception ignored) {}
            }
        });
    }

    private Session restoreSession() throws Exception {
        String envelope = preferences.getString(CONNECTION, null);
        if (envelope == null) return null;
        String server = normalizeServer(preferences.getString(SERVER, ""));
        JSONObject settings = new JSONObject(IntegrationSupport.decrypt("jellyfin:" + server, envelope));
        return new Session(server, settings.getString("user"), settings.getString("token"));
    }

    public void load(Consumer<Feed> callback) {
        if (closed) return;
        if (!configured()) {
            onMain(() -> callback.accept(new Feed(null, false, "")));
            return;
        }
        network.execute(() -> {
            Feed result;
            try {
                Session current = session == null ? restoreSession() : session;
                session = current;
                if (current == null) {
                    result = new Feed(null, false, "");
                } else {
                    result = refresh(current);
                }
            } catch (Exception e) {
                android.util.Log.w("NocturneJellyfin", "Library session unavailable: " + e.getClass().getSimpleName());
                offline = true;
                result = new Feed(null, true, "");
            }
            Feed ready = result;
            onMain(() -> {
                unavailableArtwork.clear();
                callback.accept(ready);
            });
        });
    }

    public void searchLibrary(String query, Consumer<List<Item>> callback) {
        if (closed || !configured()) return;
        network.execute(() -> {
            List<Item> matches = null;
            try {
                Session current = session == null ? restoreSession() : session;
                if (current != null) {
                    String path = "Items?recursive=true&includeItemTypes=Movie,Series,Episode&limit=" + ROW_LIMIT
                            + "&fields=Overview&searchTerm=" + IntegrationSupport.encode(query)
                            + "&userId=" + IntegrationSupport.encode(current.userId);
                    JSONArray items = parseItems(request(current.server, path, current.token, null), current.scope);
                    matches = new ArrayList<>();
                    for (int i = 0; i < items.length(); i++) matches.add(new Item(items.getJSONObject(i), current.scope));
                }
            } catch (Exception unavailable) {
                android.util.Log.i("NocturneJellyfin", "Library search unavailable");
            }
            List<Item> result = matches;
            onMain(() -> callback.accept(result));
        });
    }

    private Feed refresh(Session current) {
        JSONObject rows = cached(current.scope);
        boolean usedCache = false;
        int refreshedSections = 0;
        String[] sections = {"resume", "movies", "shows", "nextUp"};
        String[] paths = feedPaths(current.userId);
        for (int index = 0; index < paths.length; index++) {
            try {
                String response;
                try {
                    response = request(current.server, paths[index], current.token, null);
                } catch (IntegrationSupport.HttpStatus failure) {
                    if (index != 0 || (failure.status != 400 && failure.status != 404)) throw failure;
                    response = request(current.server, legacyResumePath(paths[0]), current.token, null);
                }
                rows.put(sections[index], parseItems(response, current.scope));
                refreshedSections++;
            } catch (IntegrationSupport.HttpStatus e) {
                android.util.Log.w("NocturneJellyfin", "Library section " + sections[index] + " returned HTTP " + e.status);
                usedCache = true;
                if (e.status == 401 || e.status == 403) break;
            } catch (IOException e) {
                android.util.Log.w("NocturneJellyfin", "Library transport unavailable: " + e.getClass().getSimpleName());
                usedCache = true;
                break;
            } catch (JSONException e) {
                android.util.Log.w("NocturneJellyfin", "Library section " + sections[index] + " returned unreadable data");
                usedCache = true;
            }
        }
        offline = refreshedSections == 0;
        persist(current.scope, rows);
        return new Feed(rows, usedCache, current.scope);
    }

    static String[] feedPaths(String userId) {
        String query = "?userId=" + IntegrationSupport.encode(userId)
                + "&limit=" + ROW_LIMIT + "&fields=Overview&enableImages=true"
                + "&enableUserData=true&imageTypeLimit=1";
        return new String[] {
                "UserItems/Resume" + query + "&mediaTypes=Video",
                "Items/Latest" + query + "&includeItemTypes=Movie&groupItems=false",
                "Items" + query + "&recursive=true&includeItemTypes=Series&sortBy=DateCreated&sortOrder=Descending",
                "Shows/NextUp" + query + "&enableResumable=false"
        };
    }

    static String legacyResumePath(String path) {
        return "Items/Resume" + path.substring(path.indexOf('?'));
    }

    static JSONArray parseItems(String response, String scope) throws JSONException {
        JSONArray source = response.trim().startsWith("[") ? new JSONArray(response)
                : new JSONObject(response).getJSONArray("Items");
        JSONArray reduced = new JSONArray();
        for (int i = 0; i < Math.min(source.length(), ROW_LIMIT); i++) {
            JSONObject item = source.optJSONObject(i);
            if (item == null || !isItemId(item.optString("Id"))) continue;
            reduced.put(new Item(item, scope).json());
        }
        return reduced;
    }

    private static boolean isItemId(String id) {
        return id.matches("(?i)[0-9a-f]{32}|[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}");
    }

    private JSONObject cached(String scope) {
        try (FileInputStream input = cachedFeed.openRead()) {
            JSONObject root = new JSONObject(new String(IntegrationSupport.read(input, JSON_LIMIT), StandardCharsets.UTF_8));
            if (scope.equals(root.optString("scope"))) return root.getJSONObject("rows");
        } catch (IOException | JSONException ignored) {}
        return new JSONObject();
    }

    private void persist(String scope, JSONObject rows) {
        FileOutputStream output = null;
        try {
            byte[] data = new JSONObject().put("scope", scope).put("rows", rows)
                    .toString().getBytes(StandardCharsets.UTF_8);
            output = cachedFeed.startWrite();
            output.write(data);
            cachedFeed.finishWrite(output);
        } catch (IOException | JSONException e) {
            if (output != null) cachedFeed.failWrite(output);
        }
    }

    public void setArtwork(ImageView view, Item item) {
        setArtwork(view, item, false);
    }

    public void setArtwork(ImageView view, Item item, boolean spotlight) {
        String path = spotlight ? item.imagePath.replace("maxWidth=480&maxHeight=320",
                "maxWidth=1080&maxHeight=610") : item.imagePath;
        setArtwork(view, item, path, spotlight ? 1080 : 640);
    }

    public void setPoster(ImageView view, Item item) {
        String path = item.posterTag.isEmpty() ? item.imagePath : "Items/" + item.id
                + "/Images/Primary?maxWidth=320&maxHeight=480&quality=78&tag="
                + IntegrationSupport.encode(item.posterTag);
        setArtwork(view, item, path, 640);
    }

    private void setArtwork(ImageView view, Item item, String path, int maxDimension) {
        String key = IntegrationSupport.digest(item.scope + "/" + path);
        view.setTag(key);
        view.setImageDrawable(null);
        if (closed || path.isEmpty()) return;
        Bitmap ready = images.get(key);
        if (ready != null) {
            view.setImageBitmap(ready);
            return;
        }
        if (!offline && unavailableArtwork.contains(key)) return;
        List<WeakReference<ImageView>> waiting = imageRequests.get(key);
        if (waiting != null) {
            waiting.add(new WeakReference<>(view));
            return;
        }
        waiting = new ArrayList<>();
        waiting.add(new WeakReference<>(view));
        imageRequests.put(key, waiting);
        artwork.execute(() -> {
            Session source = session;
            Bitmap result = imageFor(key, item, source, path, maxDimension);
            onMain(() -> {
                List<WeakReference<ImageView>> targets = imageRequests.remove(key);
                if (source == null || source != session) return;
                if (result == null) {
                    if (!offline && unavailableArtwork.size() < 128) unavailableArtwork.add(key);
                    return;
                }
                images.put(key, result);
                if (targets == null) return;
                for (WeakReference<ImageView> target : targets) {
                    ImageView image = target.get();
                    if (image != null && key.equals(image.getTag())) image.setImageBitmap(result);
                }
            });
        });
    }

    private Bitmap imageFor(String key, Item item, Session source, String path, int maxDimension) {
        if (source == null || !item.scope.equals(source.scope)) return null;
        File file = new File(artworkDirectory, key + ".image");
        try {
            if (file.isFile()) {
                byte[] prior;
                try (FileInputStream input = new FileInputStream(file)) {
                    prior = IntegrationSupport.read(input, ART_LIMIT);
                }
                Bitmap existing = decode(prior, maxDimension);
                if (existing != null) {
                    file.setLastModified(System.currentTimeMillis());
                    return existing;
                }
                file.delete();
            }
            if (offline) return null;
            HttpURLConnection connection = open(source.server, path, source.token, "image/*");
            try {
                IntegrationSupport.requireOk(connection);
                byte[] data;
                try (InputStream input = connection.getInputStream()) {
                    data = IntegrationSupport.read(input, ART_LIMIT);
                }
                Bitmap decoded = decode(data, maxDimension);
                if (decoded != null && source == session && !closed) cacheArtwork(file, data);
                return decoded;
            } finally {
                connection.disconnect();
            }
        } catch (IOException | RuntimeException ignored) {
            return null;
        }
    }

    private static Bitmap decode(byte[] data, int maxDimension) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, options);
        if (options.outWidth <= 0 || options.outHeight <= 0
                || options.outWidth > 4096 || options.outHeight > 4096) return null;
        options.inSampleSize = 1;
        while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > maxDimension) {
            options.inSampleSize *= 2;
        }
        options.inJustDecodeBounds = false;
        options.inPreferredConfig = Bitmap.Config.RGB_565;
        return BitmapFactory.decodeByteArray(data, 0, data.length, options);
    }

    private synchronized void cacheArtwork(File file, byte[] data) {
        if (!artworkDirectory.isDirectory() && !artworkDirectory.mkdirs()) return;
        AtomicFile atomic = new AtomicFile(file);
        FileOutputStream output = null;
        try {
            output = atomic.startWrite();
            output.write(data);
            atomic.finishWrite(output);
        } catch (IOException e) {
            if (output != null) atomic.failWrite(output);
        }
        File[] files = artworkDirectory.listFiles((d, n) -> n.endsWith(".image"));
        if (files == null) return;
        long size = Arrays.stream(files).mapToLong(File::length).sum();
        if (size <= ART_DISK_LIMIT) return;
        Arrays.sort(files, Comparator.comparingLong(File::lastModified));
        for (File old : files) {
            long length = old.length();
            if (old.delete()) size -= length;
            if (size <= ART_DISK_LIMIT) break;
        }
    }

    synchronized long artworkCacheBytes() {
        File[] files = artworkDirectory.listFiles();
        long size = 0;
        if (files != null) for (File file : files) if (file.isFile()) size += file.length();
        return size;
    }

    synchronized void clearArtwork() {
        File[] files = artworkDirectory.listFiles();
        if (files != null) for (File file : files) file.delete();
    }

    public void show(Item item) {
        String message = item.subtitle.isEmpty() ? item.overview
                : item.subtitle + (item.overview.isEmpty() ? "" : "\n\n" + item.overview);
        if (item.progress > 0f) {
            message += (message.isEmpty() ? "" : "\n\n")
                    + label("Watched", "נצפו") + " " + Math.round(item.progress * 100) + "%";
        }
        if (item.rating > 0f) {
            message += (message.isEmpty() ? "" : "\n\n") + label("Community rating", "דירוג הקהילה")
                    + "  " + String.format(Locale.ROOT, "%.1f / 10", item.rating);
        }
        LinearLayout details = new LinearLayout(activity);
        details.setOrientation(LinearLayout.VERTICAL);
        details.setPadding(detailDp(24), detailDp(19), detailDp(24), detailDp(8));
        if (!item.imagePath.isEmpty()) {
            ImageView art = new ImageView(activity);
            art.setScaleType(ImageView.ScaleType.CENTER_CROP);
            art.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            details.addView(art, new LinearLayout.LayoutParams(-1, detailDp(170)));
            setArtwork(art, item, true);
        }
        TextView title = new TextView(activity);
        title.setText(item.title);
        title.setTextSize(28);
        title.setTextColor(0xfff2f6ff);
        title.setPadding(0, detailDp(10), 0, detailDp(5));
        details.addView(title);
        TextView description = new TextView(activity);
        description.setText(message.isEmpty() ? label("No description available.", "אין תיאור זמין.") : message);
        description.setTextSize(15);
        description.setTextColor(0xffc8d5e6);
        description.setLineSpacing(detailDp(3), 1f);
        details.addView(description);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(details);
        AlertDialog dialog = new AlertDialog.Builder(activity).setView(scroll)
                .setNegativeButton(label("Back", "חזרה"), null)
                .setPositiveButton(label("Open on Jellyfin", "פתיחה ב־Jellyfin"), (d, w) -> openInClient(item))
                .create();
        showDialog(dialog);
        styleDetails.accept(dialog);
        if (dialog.getWindow() != null) {
            int width = Math.min(650, activity.getResources().getConfiguration().screenWidthDp - 56);
            dialog.getWindow().setLayout(detailDp(width), detailDp(430));
        }
    }

    private int detailDp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    private void openInClient(Item item) {
        ComponentName startup = new ComponentName(PACKAGE, PACKAGE + ".ui.startup.StartupActivity");
        try {
            ActivityInfo details = activity.getPackageManager().getActivityInfo(startup, 0);
            if (details.exported && details.enabled) {
                Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse(clientItemId(item.id)));
                view.setComponent(startup);
                view.addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
                activity.startActivity(view);
                return;
            }
        } catch (Exception ignored) {}
        Intent launcher = activity.getPackageManager().getLeanbackLaunchIntentForPackage(PACKAGE);
        if (launcher != null) {
            try {
                activity.startActivity(launcher);
                toast("Item shortcut unavailable. Open the title in Jellyfin.",
                        "הקיצור לפריט אינו זמין. יש לפתוח אותו ב־Jellyfin.");
                return;
            } catch (ActivityNotFoundException | SecurityException ignored) {}
        }
        toast("The official Jellyfin TV app is unavailable.", "אפליקציית Jellyfin ל־TV אינה זמינה.");
    }

    static String clientItemId(String id) {
        if (id.length() != 32) return id;
        return id.substring(0, 8) + "-" + id.substring(8, 12) + "-" + id.substring(12, 16)
                + "-" + id.substring(16, 20) + "-" + id.substring(20);
    }

    private String request(String server, String path, String token, JSONObject body) throws IOException {
        HttpURLConnection connection = open(server, path, token, "application/json");
        try {
            if (body != null) {
                connection.setRequestMethod("POST");
                connection.setDoOutput(true);
                byte[] data = body.toString().getBytes(StandardCharsets.UTF_8);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                connection.setFixedLengthStreamingMode(data.length);
                try (java.io.OutputStream output = connection.getOutputStream()) { output.write(data); }
            }
            IntegrationSupport.requireOk(connection);
            try (InputStream input = connection.getInputStream()) {
                return new String(IntegrationSupport.read(input, JSON_LIMIT), StandardCharsets.UTF_8);
            }
        } finally {
            connection.disconnect();
        }
    }

    private HttpURLConnection open(String server, String path, String token, String accept) throws IOException {
        HttpURLConnection connection = IntegrationSupport.open(server + "/" + path);
        connection.setRequestProperty("Accept", accept);
        connection.setRequestProperty("Authorization", authorization(token));
        return connection;
    }

    private String authorization(String token) {
        String deviceId = preferences.getString("device-id", null);
        if (deviceId == null) {
            deviceId = UUID.randomUUID().toString();
            preferences.edit().putString("device-id", deviceId).apply();
        }
        String device = Build.MODEL.replaceAll("[^A-Za-z0-9 _-]", "");
        String header = "MediaBrowser Client=\"Nocturne TV\", Device=\"" + device
                + "\", DeviceId=\"" + deviceId + "\", Version=\"1.0\"";
        return token == null ? header : header + ", Token=\"" + token + "\"";
    }

    private void onMain(Runnable callback) {
        activity.runOnUiThread(() -> {
            if (!closed && !activity.isFinishing() && !activity.isDestroyed()) callback.run();
        });
    }

    private String label(String english, String hebrew) {
        return useHebrew.getAsBoolean() ? hebrew : english;
    }

    private void showDialog(AlertDialog dialog) {
        IntegrationSupport.showDialog(dialog, useHebrew.getAsBoolean());
    }

    private void toast(String english, String hebrew) {
        Toast.makeText(activity, label(english, hebrew), Toast.LENGTH_LONG).show();
    }

    @Override public void close() {
        closed = true;
        network.shutdownNow();
        artwork.shutdownNow();
        imageRequests.clear();
        images.evictAll();
    }

    private static final class Session {
        final String server;
        final String userId;
        final String token;
        final String scope;

        Session(String server, String userId, String token) {
            this.server = server;
            this.userId = userId;
            this.token = token;
            this.scope = IntegrationSupport.digest(server + "\n" + userId + "\n" + token);
        }
    }

    public static final class Feed {
        public final List<Item> resume;
        public final List<Item> movies;
        public final List<Item> shows;
        public final List<Item> nextUp;
        public final boolean offline;

        Feed(JSONObject rows, boolean offline, String scope) {
            this.offline = offline;
            resume = items(rows, "resume", scope);
            movies = items(rows, "movies", scope);
            shows = items(rows, "shows", scope);
            nextUp = items(rows, "nextUp", scope);
        }

        private static List<Item> items(JSONObject rows, String name, String scope) {
            JSONArray array = rows == null ? null : rows.optJSONArray(name);
            if (array == null) return Collections.emptyList();
            List<Item> items = new ArrayList<>();
            for (int i = 0; i < Math.min(array.length(), ROW_LIMIT); i++) {
                JSONObject data = array.optJSONObject(i);
                if (data != null && isItemId(data.optString("id"))) items.add(new Item(data, scope));
            }
            return Collections.unmodifiableList(items);
        }
    }

    public static final class Item {
        public final String id;
        public final String title;
        public final String subtitle;
        public final String overview;
        public final float progress;
        final float rating;
        final String scope;
        final String imageId;
        final String imageType;
        final String tagline;
        final String imagePath;
        final String posterTag;

        Item(JSONObject value, String scope) {
            this.scope = scope;
            if (value.has("id")) {
                id = value.optString("id");
                title = limit(value.optString("title"), 180);
                subtitle = limit(value.optString("subtitle"), 180);
                overview = limit(value.optString("overview"), 1400);
                progress = clamp(value.optDouble("progress", 0));
                rating = (float) value.optDouble("rating", 0);
                imageId = value.optString("imageId");
                imageType = value.optString("imageType");
                tagline = value.optString("tag");
                posterTag = value.optString("posterTag");
            } else {
                id = value.optString("Id");
                title = limit(value.optString("Name"), 180);
                overview = limit(value.optString("Overview"), 1400);
                int year = value.optInt("ProductionYear");
                String series = value.optString("SeriesName");
                String type = value.optString("Type");
                int season = value.optInt("ParentIndexNumber");
                int episode = value.optInt("IndexNumber");
                subtitle = "Episode".equals(type) && !series.isEmpty()
                        ? limit(series + (episode > 0 ? String.format(Locale.ROOT, " · S%02d E%02d", season, episode) : ""), 180)
                        : (year > 0 ? Integer.toString(year) : "");
                JSONObject user = value.optJSONObject("UserData");
                long runtime = value.optLong("RunTimeTicks");
                double position = user == null || runtime <= 0 ? 0 : user.optLong("PlaybackPositionTicks") / (double) runtime;
                progress = clamp(user == null ? 0 : user.optDouble("PlayedPercentage", position * 100) / 100);
                rating = (float) value.optDouble("CommunityRating", 0);
                JSONArray backdrops = value.optJSONArray("BackdropImageTags");
                JSONObject tags = value.optJSONObject("ImageTags");
                String primary = tags == null ? "" : tags.optString("Primary");
                posterTag = primary;
                String backdrop = backdrops == null ? "" : backdrops.optString(0);
                String inherited = value.optString("ParentBackdropItemId");
                JSONArray parentTags = value.optJSONArray("ParentBackdropImageTags");
                String parent = parentTags == null ? "" : parentTags.optString(0);
                imageId = backdrop.isEmpty() && !parent.isEmpty() && isItemId(inherited) ? inherited : id;
                imageType = backdrop.isEmpty() && imageId.equals(id) ? "Primary" : "Backdrop/0";
                tagline = imageType.equals("Primary") ? primary : (imageId.equals(id) ? backdrop : parent);
            }
            imagePath = isItemId(imageId) && ("Primary".equals(imageType) || "Backdrop/0".equals(imageType))
                    && !tagline.isEmpty() ? "Items/" + imageId + "/Images/" + imageType
                    + "?maxWidth=480&maxHeight=320&quality=78&tag=" + IntegrationSupport.encode(tagline) : "";
        }

        private static String limit(String value, int length) {
            return value.length() <= length ? value : value.substring(0, length);
        }

        private static float clamp(double value) {
            return Double.isNaN(value) ? 0f : (float) Math.max(0, Math.min(1, value));
        }

        JSONObject json() throws JSONException {
            return new JSONObject().put("id", id).put("title", title).put("subtitle", subtitle)
                    .put("overview", overview).put("progress", progress).put("imageId", imageId)
                    .put("imageType", imageType).put("tag", tagline).put("posterTag", posterTag)
                    .put("rating", rating);
        }
    }
}
