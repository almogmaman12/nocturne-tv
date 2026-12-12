package com.almog.nocturnetv;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.text.InputType;
import android.widget.EditText;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Updates implements AutoCloseable {
    public static final String OPEN_UPDATES = "com.almog.nocturnetv.OPEN_UPDATES";
    private static final String API = "https://api.github.com/";
    private static final String ACCEPT_JSON = "application/vnd.github+json";
    private static final long MAX_PACKAGE_BYTES = 40L * 1024 * 1024;
    private static final long CHECK_INTERVAL = 24L * 60 * 60 * 1000;
    private static final int NOTIFICATION_ID = 4082;
    private static final int NOTIFICATION_PERMISSION_REQUEST = 4067;
    private static final String CHANNEL = "launcher-updates";
    private static final String DEFAULT_REPOSITORY = "almogmaman12/nocturne-tv";
    private static final Pattern REPOSITORY = Pattern.compile("[A-Za-z0-9-]{1,39}/[A-Za-z0-9._-]{1,100}");
    private static final Pattern APK_NAME = Pattern.compile("nocturne-tv-([1-9][0-9]{0,9})\\.apk");

    private final Activity activity;
    private final BooleanSupplier useHebrew;
    private final SharedPreferences preferences;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private volatile boolean closed;
    private boolean inProgress;
    private File pendingInstall;
    private long installedCode;
    private String installedVersion;

    public Updates(Activity activity, BooleanSupplier useHebrew) {
        this.activity = activity;
        this.useHebrew = useHebrew;
        preferences = activity.getSharedPreferences("updates", Context.MODE_PRIVATE);
        try {
            PackageInfo installed = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
            installedCode = installed.getLongVersionCode();
            installedVersion = installed.versionName;
        } catch (PackageManager.NameNotFoundException e) {
            installedVersion = "?";
        }
    }

    public void show() {
        String repo = preferences.getString("repository", DEFAULT_REPOSITORY);
        boolean auto = preferences.getBoolean("notify", false);
        String[] options = {
                label("Check for updates", "בדיקת עדכונים"),
                label("Configure GitHub Releases", "הגדרת GitHub Releases"),
                auto ? label("Turn off update notifications", "כיבוי התראות עדכון")
                        : label("Turn on update notifications", "הפעלת התראות עדכון")
        };
        showDialog(new AlertDialog.Builder(activity)
                .setTitle(label("Launcher updates", "עדכוני משגר") + " · " + installedVersion)
                .setItems(options, (d, selected) -> {
                    switch (selected) {
                        case 0:
                            if (repo.isEmpty()) configure();
                            else check(true);
                            break;
                        case 1:
                            configure();
                            break;
                        case 2:
                            toggleNotifications(!auto);
                            break;
                        default:
                            break;
                    }
                })
                .setNegativeButton(label("Back", "חזרה"), null)
                .create());
    }

    private void configure() {
        if (inProgress) return;
        String oldRepository = preferences.getString("repository", DEFAULT_REPOSITORY);
        IntegrationSupport.Form form = new IntegrationSupport.Form(activity, useHebrew.getAsBoolean());
        EditText repository = form.field(label("GitHub owner/repository", "בעלים/מאגר ב־GitHub"), oldRepository,
                InputType.TYPE_TEXT_VARIATION_URI);
        EditText token = form.field(label("Optional read-only token", "אסימון אופציונלי לקריאה בלבד"), "",
                InputType.TYPE_TEXT_VARIATION_PASSWORD);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(label("GitHub release source", "מקור גרסאות ב־GitHub"))
                .setView(form.scroll)
                .setNegativeButton(label("Cancel", "ביטול"), null)
                .setNeutralButton(label("Reset", "איפוס"), (d, w) -> {
                    preferences.edit().clear().apply();
                    pendingInstall = null;
                    toast("Update source cleared.", "מקור העדכונים הוסר.");
                })
                .setPositiveButton(label("Save", "שמירה"), null)
                .create();
        dialog.setOnShowListener(d -> {
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                if (inProgress) return;
                String source = repository.getText().toString().trim();
                String secret = token.getText().toString().trim();
                if (!validRepo(source)) {
                    repository.setError(label("Enter owner/repository", "יש להזין בעלים/מאגר"));
                    repository.requestFocus();
                    return;
                }
                if (!secret.isEmpty() && !secret.matches("[A-Za-z0-9_]{8,512}")) {
                    token.setError(label("Check the access token", "יש לבדוק את האסימון"));
                    token.requestFocus();
                    return;
                }
                token.setText("");
                dialog.dismiss();
                save(source, secret);
            });
        });
        showDialog(dialog);
    }

    private void save(String source, String token) {
        inProgress = true;
        worker.execute(() -> {
            try {
                String original = preferences.getString("repository", DEFAULT_REPOSITORY);
                SharedPreferences.Editor changed = preferences.edit().putString("repository", source)
                        .remove("last-check").remove("notified-code");
                if (!token.isEmpty()) changed.putString("token", IntegrationSupport.encrypt("updates:" + source, token));
                else if (!source.equals(original)) changed.remove("token");
                if (!changed.commit()) throw new IOException("Settings write failed");
                onMain(() -> {
                    inProgress = false;
                    pendingInstall = null;
                    check(true);
                });
            } catch (Exception e) {
                onMain(() -> {
                    inProgress = false;
                    toast("The update source couldn't be saved.", "לא ניתן לשמור את מקור העדכונים.");
                });
            }
        });
    }

    private static boolean validRepo(String repository) {
        if (!REPOSITORY.matcher(repository).matches()) return false;
        String repo = repository.substring(repository.indexOf('/') + 1);
        return !".".equals(repo) && !"..".equals(repo);
    }

    private void toggleNotifications(boolean enabled) {
        preferences.edit().putBoolean("notify", enabled).remove("last-check").apply();
        if (!enabled) {
            activity.getSystemService(NotificationManager.class).cancel(NOTIFICATION_ID);
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 && activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATION_PERMISSION_REQUEST);
        } else {
            resume();
        }
    }

    /** Called when the launcher returns to the foreground. */
    public void resume() {
        if (closed) return;
        if (pendingInstall != null && activity.getPackageManager().canRequestPackageInstalls()) {
            File ready = pendingInstall;
            pendingInstall = null;
            install(ready);
            return;
        }
        String repo = preferences.getString("repository", DEFAULT_REPOSITORY);
        long elapsed = System.currentTimeMillis() - preferences.getLong("last-check", 0);
        if (validRepo(repo) && preferences.getBoolean("notify", false)
                && (elapsed < 0 || elapsed >= CHECK_INTERVAL) && notificationsAllowed()) {
            check(false);
        }
    }

    private boolean notificationsAllowed() {
        return activity.getSystemService(NotificationManager.class).areNotificationsEnabled()
                && (Build.VERSION.SDK_INT < 33 || activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED);
    }

    private void check(boolean manual) {
        if (inProgress || closed) return;
        String repo = preferences.getString("repository", DEFAULT_REPOSITORY);
        if (!validRepo(repo)) return;
        inProgress = true;
        if (manual) toast("Checking for launcher updates…", "מתבצעת בדיקת עדכונים…");
        worker.execute(() -> {
            preferences.edit().putLong("last-check", System.currentTimeMillis()).apply();
            try {
                Release release = latest(repo, token(repo));
                onMain(() -> {
                    inProgress = false;
                    if (release.code <= installedCode) {
                        if (manual) toast("No newer launcher package was found.", "לא נמצאה חבילת משגר חדשה יותר.");
                    } else if (manual) {
                        offer(release, repo);
                    } else {
                        notifyUpdate(release);
                    }
                });
            } catch (Exception e) {
                onMain(() -> {
                    inProgress = false;
                    if (manual) toast("Couldn't check GitHub. Check the repository, token, and release assets.",
                            "בדיקת GitHub נכשלה. יש לבדוק את המאגר, האסימון וקובצי הגרסה.");
                });
            }
        });
    }

    private String token(String source) throws Exception {
        String encrypted = preferences.getString("token", "");
        return encrypted.isEmpty() ? "" : IntegrationSupport.decrypt("updates:" + source, encrypted);
    }

    private Release latest(String repo, String token) throws Exception {
        HttpURLConnection connection = github("repos/" + repo + "/releases/latest", ACCEPT_JSON, token);
        try {
            IntegrationSupport.requireOk(connection);
            JSONObject release;
            try (InputStream input = connection.getInputStream()) {
                release = new JSONObject(new String(IntegrationSupport.read(input, 1_048_576), StandardCharsets.UTF_8));
            }
            return parseRelease(release);
        } finally {
            connection.disconnect();
        }
    }

    static Release parseRelease(JSONObject release) throws Exception {
        if (release.optBoolean("draft") || release.optBoolean("prerelease")) throw new IOException("Unstable release");
        JSONArray assets = release.getJSONArray("assets");
        Release candidate = null;
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.optJSONObject(i);
            if (asset == null || !"uploaded".equals(asset.optString("state"))) continue;
            Matcher name = APK_NAME.matcher(asset.optString("name"));
            if (!name.matches()) continue;
            long code = Long.parseLong(name.group(1));
            long id = asset.optLong("id");
            long size = asset.optLong("size");
            String digest = asset.optString("digest").toLowerCase(Locale.ROOT);
            if (id <= 0 || size <= 0 || size > MAX_PACKAGE_BYTES || !digest.matches("sha256:[0-9a-f]{64}")) continue;
            if (candidate == null || code > candidate.code) {
                String title = limit(release.optString("tag_name", "v" + code), 100);
                String notes = limit(release.optString("body", ""), 3500);
                candidate = new Release(code, id, size, digest.substring(7), title, notes);
            }
        }
        if (candidate == null) throw new IOException("No valid launcher asset in latest release");
        return candidate;
    }

    private static String limit(String value, int length) {
        return value.length() <= length ? value : value.substring(0, length);
    }

    private HttpURLConnection github(String path, String accept, String token) throws IOException {
        HttpURLConnection connection = IntegrationSupport.open(API + path);
        connection.setRequestProperty("User-Agent", "Nocturne-TV/" + installedVersion);
        connection.setRequestProperty("Accept", accept);
        connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
        if (!token.isEmpty()) connection.setRequestProperty("Authorization", "Bearer " + token);
        return connection;
    }

    private void offer(Release release, String repo) {
        String notes = release.notes.isEmpty() ? label("No release notes provided.", "לא סופקו הערות גרסה.") : release.notes;
        showDialog(new AlertDialog.Builder(activity)
                .setTitle(label("Launcher update", "עדכון משגר") + " · " + release.title)
                .setMessage(notes)
                .setNegativeButton(label("Later", "מאוחר יותר"), null)
                .setPositiveButton(label("Download APK", "הורדת APK"), (d, w) -> download(release, repo))
                .create());
    }

    private void notifyUpdate(Release release) {
        if (!notificationsAllowed() || preferences.getLong("notified-code", 0) >= release.code) return;
        NotificationManager manager = activity.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL,
                label("Launcher updates", "עדכוני משגר"), NotificationManager.IMPORTANCE_DEFAULT));
        Intent open = new Intent(activity, activity.getClass())
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(OPEN_UPDATES, true);
        PendingIntent destination = PendingIntent.getActivity(activity, NOTIFICATION_ID, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new Notification.Builder(activity, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(label("Nocturne TV update available", "עדכון Nocturne TV זמין"))
                .setContentText(release.title)
                .setAutoCancel(true)
                .setContentIntent(destination).build();
        try {
            manager.notify(NOTIFICATION_ID, notification);
            preferences.edit().putLong("notified-code", release.code).apply();
        } catch (SecurityException ignored) {}
    }

    private void download(Release release, String repo) {
        if (inProgress || !repo.equals(preferences.getString("repository", DEFAULT_REPOSITORY))) return;
        inProgress = true;
        toast("Downloading and verifying the update…", "העדכון יורד ועובר בדיקה…");
        worker.execute(() -> {
            File folder = UpdateFileProvider.folder(activity);
            File temporary = null;
            try {
                if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("Cannot create update directory");
                temporary = File.createTempFile("nocturne-", ".apk", folder);
                downloadTo(release, repo, token(repo), temporary);
                validate(release, temporary);
                File ready = new File(folder, release.digest + ".apk");
                if (ready.exists() && !ready.delete()) throw new IOException("Cannot replace APK");
                if (!temporary.renameTo(ready)) throw new IOException("Cannot prepare APK");
                File[] oldFiles = folder.listFiles();
                if (oldFiles != null) for (File old : oldFiles) if (!old.equals(ready)) old.delete();
                onMain(() -> {
                    inProgress = false;
                    install(ready);
                });
            } catch (Exception e) {
                onMain(() -> {
                    inProgress = false;
                    toast("The update couldn't be downloaded and verified.",
                            "לא ניתן להוריד או לאמת את העדכון.");
                });
            } finally {
                if (temporary != null && temporary.exists()) temporary.delete();
            }
        });
    }

    private void downloadTo(Release release, String repo, String token, File destination) throws Exception {
        HttpURLConnection connection = github("repos/" + repo + "/releases/assets/" + release.assetId,
                "application/octet-stream", token);
        try {
            int status = connection.getResponseCode();
            if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                String target = connection.getHeaderField("Location");
                if (!allowedAssetRedirect(target)) throw new IOException("Invalid asset redirect");
                connection.disconnect();
                connection = IntegrationSupport.open(target);
            }
            IntegrationSupport.requireOk(connection);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            long count = 0;
            try (InputStream input = connection.getInputStream(); FileOutputStream output = new FileOutputStream(destination)) {
                byte[] buffer = new byte[16384];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    count += read;
                    if (count > release.bytes || Thread.currentThread().isInterrupted()) {
                        throw new IOException("Update download exceeded expected length or was cancelled");
                    }
                    digest.update(buffer, 0, read);
                    output.write(buffer, 0, read);
                }
                output.getFD().sync();
            }
            if (count != release.bytes || !release.digest.equals(IntegrationSupport.hex(digest.digest()))) {
                throw new IOException("Update size or digest did not match");
            }
        } finally {
            connection.disconnect();
        }
    }

    static boolean allowedAssetRedirect(String target) {
        if (target == null) return false;
        try {
            URI uri = URI.create(target);
            String host = uri.getHost();
            if (host == null || !"https".equalsIgnoreCase(uri.getScheme()) || uri.getRawUserInfo() != null
                    || (uri.getPort() != -1 && uri.getPort() != 443)) return false;
            host = host.toLowerCase(Locale.ROOT);
            return "release-assets.githubusercontent.com".equals(host) || "objects.githubusercontent.com".equals(host);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private void validate(Release release, File apk) throws Exception {
        PackageManager manager = activity.getPackageManager();
        int flags = PackageManager.GET_SIGNING_CERTIFICATES;
        PackageInfo installed = manager.getPackageInfo(activity.getPackageName(), flags);
        PackageInfo candidate = manager.getPackageArchiveInfo(apk.getAbsolutePath(), flags);
        if (candidate == null || !installed.packageName.equals(candidate.packageName)
                || candidate.getLongVersionCode() != release.code || release.code <= installed.getLongVersionCode()
                || installed.signingInfo == null || candidate.signingInfo == null) {
            throw new IOException("Invalid APK identity or version");
        }
        Set<Signature> expected = new HashSet<>(Arrays.asList(installed.signingInfo.getApkContentsSigners()));
        Set<Signature> actual = new HashSet<>(Arrays.asList(candidate.signingInfo.getApkContentsSigners()));
        if (expected.isEmpty() || !expected.equals(actual)) throw new IOException("Unexpected APK signing certificate");
    }

    private void install(File ready) {
        if (!ready.isFile()) {
            toast("The download expired. Check for updates again.", "תוקף ההורדה פג. יש לבדוק שוב עדכונים.");
            return;
        }
        try {
            if (!activity.getPackageManager().canRequestPackageInstalls()) {
                showDialog(new AlertDialog.Builder(activity)
                        .setTitle(label("Allow APK installation", "מתן הרשאה להתקנת APK"))
                        .setMessage(label("Android needs your approval to let Nocturne TV open its system installer.",
                                "מערכת Android מבקשת אישור לפתיחת מתקין המערכת מתוך Nocturne TV."))
                        .setNegativeButton(label("Cancel", "ביטול"), null)
                        .setPositiveButton(label("Android settings", "הגדרות Android"), (d, w) -> {
                            try {
                                pendingInstall = ready;
                                activity.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                        Uri.parse("package:" + activity.getPackageName())));
                            } catch (RuntimeException e) {
                                pendingInstall = null;
                                toast("APK installation settings are unavailable on this device.",
                                        "הגדרות התקנת APK אינן זמינות במכשיר הזה.");
                            }
                        }).create());
                return;
            }
            Uri uri = UpdateFileProvider.uri(activity, ready);
            Intent intent = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, UpdateFileProvider.APK_TYPE)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            intent.setClipData(ClipData.newRawUri("Verified Nocturne TV update", uri));
            activity.startActivity(intent);
        } catch (RuntimeException e) {
            toast("The system APK installer couldn't open.", "לא ניתן לפתוח את מתקין ה־APK של המערכת.");
        }
    }

    private void onMain(Runnable action) {
        activity.runOnUiThread(() -> {
            if (!closed && !activity.isFinishing() && !activity.isDestroyed()) action.run();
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
        worker.shutdownNow();
    }

    static final class Release {
        final long code;
        final long assetId;
        final long bytes;
        final String digest;
        final String title;
        final String notes;

        Release(long code, long assetId, long bytes, String digest, String title, String notes) {
            this.code = code;
            this.assetId = assetId;
            this.bytes = bytes;
            this.digest = digest;
            this.title = title;
            this.notes = notes;
        }
    }
}
