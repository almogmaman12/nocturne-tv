package com.almog.nocturnetv;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.role.RoleManager;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.StatFs;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.AtomicFile;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final String TAG = "Nocturne";
    private static final String PROJECTIVY = "com.spocky.projengmenu";
    private static final String PROJECTIVY_HOME = PROJECTIVY + ".ui.home.MainActivity";
    private static final String AERIAL = "com.neilturner.aerialviews";
    private static final String[] HOME_ROWS = {"favorites", "apps", "resume", "next", "movies", "shows", "recent"};
    private static final String[] QUICK_KEYS = {"wifi", "bluetooth", "display", "audio", "network", "android", "installed", "dream", "ambient"};
    private static final String[] QUICK_ACTIONS = {Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_BLUETOOTH_SETTINGS,
            Settings.ACTION_DISPLAY_SETTINGS, Settings.ACTION_SOUND_SETTINGS, null, Settings.ACTION_SETTINGS,
            Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS, Settings.ACTION_DREAM_SETTINGS, null};
    private static final int EXPORT = 120;
    private static final int IMPORT = 121;
    private static final int HOME_ROLE = 122;
    private static final int BACKGROUND = 0xff080b13;
    private static final int WHITE = 0xfff1f6fc;
    private static final int SUBTLE = 0xffa9b9cd;
    private static final int[] TILE_COLORS = {0xff172c43, 0xff262e4e, 0xff243841, 0xff3a293f, 0xff2d384e};

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Map<String, App> apps = new LinkedHashMap<>();
    private final Map<String, View> focusTargets = new HashMap<>();
    private final List<String> diagnostics = new ArrayList<>();
    private final Runnable clockUpdate = this::updateClock;
    private final Runnable ambientTimer = this::showAmbient;
    private Profile profile;
    private Jellyfin jellyfin;
    private Updates updates;
    private Jellyfin.Feed feed;
    private LinearLayout body;
    private TextView clock;
    private TextView date;
    private TextView status;
    private Aurora heroArt;
    private String page = "home";
    private String homeFocus = "nav:home";
    private String search = "";
    private boolean resumed;
    private boolean appsLoaded;
    private boolean refreshRecents;
    private static boolean crashHandlerInstalled;
    private long lastMediaLoad;
    private long lastDashboardCpu = -1;
    private long lastDashboardTime;
    private int packageGeneration;
    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { scanApps(); }
    };

    private static final class App {
        final String id;
        final String label;
        final ComponentName component;
        final Drawable icon;

        App(String id, String label, ComponentName component, Drawable icon) {
            this.id = id;
            this.label = label;
            this.component = component;
            this.icon = icon;
        }
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        profile = new Profile(this);
        installCrashProtection(getApplicationContext());
        jellyfin = new Jellyfin(this, this::usesHebrew);
        updates = new Updates(this, this::usesHebrew);
        if (state != null) {
            homeFocus = state.getString("focus", "nav:home");
            search = state.getString("search", "");
        }
        IntentFilter packages = new IntentFilter();
        packages.addAction(Intent.ACTION_PACKAGE_ADDED);
        packages.addAction(Intent.ACTION_PACKAGE_REMOVED);
        packages.addAction(Intent.ACTION_PACKAGE_CHANGED);
        packages.addDataScheme("package");
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(packageReceiver, packages, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(packageReceiver, packages);
        }
        render("home", homeFocus);
        scanApps();
        handleUpdateIntent(getIntent());
        if (profile.recovered()) {
            event("Restored settings from the last readable backup");
            toast(t("Settings recovered", "ההגדרות שוחזרו"));
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("focus", homeFocus);
        state.putString("search", search);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleUpdateIntent(intent);
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            if (!"home".equals(page)) render("home", homeFocus);
            scheduleAmbient();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        updates.resume();
        if (refreshRecents && "home".equals(page)) {
            refreshRecents = false;
            render("home", homeFocus);
        }
        updateClock();
        scheduleAmbient();
        if ("home".equals(page) && (lastMediaLoad == 0
                || SystemClock.elapsedRealtime() - lastMediaLoad > 5 * 60_000)) {
            refreshMedia();
        }
        if ("launcher".equals(page)) render("launcher", currentFocus());
    }

    @Override protected void onPause() {
        resumed = false;
        handler.removeCallbacks(clockUpdate);
        handler.removeCallbacks(ambientTimer);
        super.onPause();
    }

    @Override protected void onDestroy() {
        unregisterReceiver(packageReceiver);
        handler.removeCallbacksAndMessages(null);
        worker.shutdownNow();
        jellyfin.close();
        updates.close();
        super.onDestroy();
    }

    @Override public void onUserInteraction() {
        super.onUserInteraction();
        scheduleAmbient();
    }

    @Override public void onBackPressed() {
        if (Arrays.asList("launcher", "dashboard", "troubleshoot", "layout", "appearance", "categories", "transfer").contains(page)) {
            render("settings", "settings:" + page);
        } else if (!"home".equals(page)) {
            render("home", homeFocus);
        } else if (!search.isEmpty()) {
            search = "";
            render("home", "nav:search");
        } else if (!"nav:home".equals(currentFocus())) {
            requestFocus("nav:home");
        } else if (!isDefaultHome()) {
            super.onBackPressed();
        }
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if ("ambient".equals(page) && event.getAction() == KeyEvent.ACTION_DOWN) {
            render("home", homeFocus);
            return true;
        }
        if (event.getKeyCode() == KeyEvent.KEYCODE_MENU && event.getAction() == KeyEvent.ACTION_UP) {
            View focused = getCurrentFocus();
            if (focused != null && focused.isLongClickable()) return focused.performLongClick();
        }
        return super.dispatchKeyEvent(event);
    }

    private void scanApps() {
        int generation = ++packageGeneration;
        worker.execute(() -> {
            List<App> discovered = new ArrayList<>();
            PackageManager manager = getPackageManager();
            for (String category : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
                Intent query = new Intent(Intent.ACTION_MAIN).addCategory(category);
                for (ResolveInfo info : manager.queryIntentActivities(query, 0)) {
                    String id = info.activityInfo.packageName;
                    if (id.equals(getPackageName()) || discovered.stream().anyMatch(app -> app.id.equals(id))) continue;
                    String label = info.loadLabel(manager).toString();
                    Drawable icon;
                    try {
                        icon = info.loadIcon(manager);
                    } catch (RuntimeException unavailable) {
                        icon = null;
                    }
                    discovered.add(new App(id, label, new ComponentName(id, info.activityInfo.name), icon));
                }
            }
            Collator collator = Collator.getInstance(locale());
            discovered.sort((left, right) -> collator.compare(left.label, right.label));
            handler.post(() -> {
                if (isDestroyed() || generation != packageGeneration) return;
                apps.clear();
                for (App app : discovered) apps.put(app.id, app);
                if (!safe() && !profile.enabled("favoritesInitialized", false)) {
                    List<String> favorites = profile.list("favorites");
                    for (String id : Arrays.asList("il.co.partnertv.atv", "org.jellyfin.androidtv",
                            "com.netflix.ninja", "com.spotify.tv.android", "com.almog.spotv")) {
                        if (apps.containsKey(id) && !favorites.contains(id)) favorites.add(id);
                    }
                    profile.setList("favorites", favorites);
                    profile.set("favoritesInitialized", true);
                }
                appsLoaded = true;
                if ("home".equals(page)) render("home", currentFocus());
            });
        });
    }

    private void refreshMedia() {
        if (profile.safeMode() || !jellyfin.configured()) {
            feed = null;
            return;
        }
        lastMediaLoad = SystemClock.elapsedRealtime();
        jellyfin.load(result -> {
            if (isDestroyed()) return;
            feed = result;
            if ("home".equals(page)) render("home", currentFocus());
        });
    }

    boolean usesHebrew() {
        String language = profile.get("language", "device");
        if ("he".equals(language)) return true;
        if ("en".equals(language)) return false;
        String systemLanguage = getResources().getConfiguration().getLocales().get(0).getLanguage();
        return "he".equals(systemLanguage) || "iw".equals(systemLanguage);
    }

    private boolean rtl() { return usesHebrew(); }
    private Locale locale() { return rtl() ? Locale.forLanguageTag("he-IL") : Locale.ENGLISH; }
    private String t(String english, String hebrew) { return rtl() ? hebrew : english; }
    private boolean safe() { return profile.safeMode(); }
    private boolean lowEffects() { return safe() || profile.enabled("performance", false); }
    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private int accent() {
        switch (safe() ? "ice" : profile.get("theme", "ice")) {
            case "violet": return 0xffc5b6ff;
            case "mint": return 0xff8ef2cd;
            case "amber": return 0xffffd09a;
            default: return 0xffade5fb;
        }
    }

    private int tileWidth() {
        switch (profile.get("cards", "normal")) {
            case "compact": return 120;
            case "large": return 172;
            default: return 144;
        }
    }

    private int iconSize() {
        switch (profile.get("icons", "normal")) {
            case "small": return 36;
            case "large": return 62;
            default: return 48;
        }
    }

    private int rowMargin() {
        return "compact".equals(profile.get("density", "spacious")) ? 11 : 20;
    }

    private int animationMs() {
        if (lowEffects() || !profile.enabled("focus", true)) return 0;
        switch (profile.get("motion", "standard")) {
            case "fast": return 95;
            case "slow": return 225;
            default: return 150;
        }
    }

    private void render(String target, String focus) {
        page = target;
        clock = null;
        date = null;
        status = null;
        heroArt = null;
        focusTargets.clear();

        if ("ambient".equals(target)) {
            renderAmbient();
            return;
        }

        LinearLayout root = vertical();
        root.setBackground("home".equals(target) && !lowEffects()
                ? new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{blend(BACKGROUND, accent(), .085f), BACKGROUND, BACKGROUND})
                : new android.graphics.drawable.ColorDrawable(BACKGROUND));
        root.setLayoutDirection(rtl() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        root.addView(navBar());
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setPadding(dp(38), dp(4), dp(38), dp(24));
        body = vertical();
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);

        switch (target) {
            case "home": renderHome(); break;
            case "quick": renderQuick(); break;
            case "settings": renderSettings(); break;
            case "launcher": renderLauncher(); break;
            case "appearance": renderAppearance(); break;
            case "layout": renderLayout(); break;
            case "categories": renderCategories(); break;
            case "dashboard": renderDashboard(); break;
            case "transfer": renderTransfer(); break;
            case "troubleshoot": renderTroubleshoot(); break;
            default: throw new IllegalArgumentException(target);
        }
        String initial = focus == null || !focusTargets.containsKey(focus)
                ? ("home".equals(target) ? "nav:home" : firstContentFocus()) : focus;
        root.post(() -> {
            if (root.isAttachedToWindow() && target.equals(page) && !isFinishing()) requestFocus(initial);
        });
        updateClock();
        scheduleAmbient();
    }

    private String firstContentFocus() {
        return focusTargets.keySet().stream().filter(key -> key.startsWith("first:"))
                .findFirst().orElse("nav:settings");
    }

    private String currentFocus() {
        View focused = getCurrentFocus();
        return focused != null && focused.getTag() instanceof String ? (String) focused.getTag() : null;
    }

    private void requestFocus(String focus) {
        View view = focusTargets.get(focus);
        if (view != null) view.requestFocus();
    }

    private LinearLayout navBar() {
        LinearLayout bar = horizontal();
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPaddingRelative(dp(36), dp(9), dp(37), dp(7));
        LinearLayout brand = horizontal();
        brand.setGravity(Gravity.CENTER_VERTICAL);
        ImageView badge = new ImageView(this);
        badge.setImageResource(com.almog.nocturnetv.R.drawable.launcher_icon);
        brand.addView(badge, new LinearLayout.LayoutParams(dp(26), dp(26)));
        TextView logo = text("NOCTURNE", 13, WHITE, true);
        logo.setLetterSpacing(.2f);
        LinearLayout.LayoutParams logoLayout = new LinearLayout.LayoutParams(-2, -2);
        logoLayout.setMarginStart(dp(8));
        brand.addView(logo, logoLayout);
        bar.addView(brand);

        bar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        addNav(bar, "home", t("Home", "בית"), () -> render("home", "nav:home"));
        addNav(bar, "search", t("Search", "חיפוש"), this::searchDialog);
        addNav(bar, "quick", t("Quick controls", "בקרה מהירה"), () -> render("quick", null));
        addNav(bar, "settings", t("Settings", "הגדרות"), () -> render("settings", null));
        bar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));

        status = text("", 11, SUBTLE, true);
        status.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        status.setSingleLine(true);
        if (profile.enabled("status", true)) bar.addView(status, new LinearLayout.LayoutParams(dp(122), -2));
        return bar;
    }

    private void addNav(LinearLayout row, String id, String label, Runnable click) {
        TextView button = text(label, 13, id.equals(page) ? accent() : WHITE, true);
        button.setGravity(Gravity.CENTER);
        button.setSingleLine(true);
        button.setPadding(dp(13), 0, dp(13), 0);
        focusable(button, "nav:" + id, id.equals(page) ? 0xff20283b : 0xff0d121d, 20, false, click);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-2, dp(36));
        layout.setMarginStart(dp(5));
        row.addView(button, layout);
    }

    private void renderHome() {
        if (safe()) {
            heading(t("Safe mode", "מצב בטוח"), t("Effects, media rows and custom layout are paused.", "אפקטים, שורות מדיה והפריסה המותאמת מושהים."));
            action(t("Exit safe mode", "יציאה ממצב בטוח"), "first:safe", () -> setSafeMode(false));
            addAppsRow("apps", rowTitle("apps"), new ArrayList<>(apps.values()), null);
            return;
        }
        if (!search.isEmpty()) {
            heading(t("Search results", "תוצאות חיפוש"), search);
            action(t("Clear search", "ניקוי חיפוש"), "first:clear", () -> {
                search = "";
                render("home", "nav:search");
            });
            String needle = search.toLowerCase(locale());
            List<App> found = new ArrayList<>();
            for (App app : apps.values()) {
                if (!profile.list("hidden").contains(app.id) && app.label.toLowerCase(locale()).contains(needle)) {
                    found.add(app);
                }
            }
            addAppsRow("search", rowTitle("apps"), found, t("No matching apps", "אין אפליקציות מתאימות"));
            if (feed != null) addMediaRow("resultMedia", t("Jellyfin library on Home", "ספריית Jellyfin במסך הבית"), matchingMedia(needle));
            return;
        }
        List<App> visible = visibleApps();
        List<String> hidden = profile.list("hiddenRows");
        boolean showSpotlight = profile.enabled("hero", true);
        if (showSpotlight && (hidden.contains("favorites") || !rows().get(0).equals("favorites"))) {
            renderHero();
            showSpotlight = false;
        }
        for (String row : rows()) {
            if (hidden.contains(row)) continue;
            switch (row) {
                case "favorites":
                    List<App> favorites = namedApps(profile.list("favorites"), false);
                    String empty = t("Hold Select on an app to add it to favorites.", "להוספה למועדפים, יש ללחוץ לחיצה ארוכה על אפליקציה.");
                    addAppsRow(row, rowTitle(row), favorites, appsLoaded ? empty : t("Loading applications…", "טוען אפליקציות…"));
                    if (showSpotlight) renderHero();
                    break;
                case "apps":
                    addAppsRow(row, rowTitle(row), visible, appsLoaded
                            ? t("No visible applications", "אין אפליקציות מוצגות") : t("Loading applications…", "טוען אפליקציות…"));
                    break;
                case "recent":
                    addAppsRow(row, rowTitle(row), namedApps(profile.list("recents"), false), null);
                    break;
                case "resume":
                    if (feed == null && jellyfin.configured()) {
                        rowHeader(rowTitle(row));
                        note(t("Loading your library…", "טוען את הספרייה…"));
                    } else if (feed != null) {
                        if (feed.offline) {
                            rowHeader(t("Library refresh incomplete", "רענון הספרייה טרם הושלם"));
                            note(t("Saved items are shown when available.", "פריטים שמורים מוצגים כשאפשר."));
                        }
                        addMediaRow(row, rowTitle(row), feed.resume);
                    }
                    break;
                case "next": if (feed != null) addMediaRow(row, rowTitle(row), feed.nextUp); break;
                case "movies": if (feed != null) addMediaRow(row, rowTitle(row), feed.movies); break;
                case "shows": if (feed != null) addMediaRow(row, rowTitle(row), feed.shows); break;
                default:
                    if (row.startsWith("category:")) {
                        String category = row.substring(9);
                        addAppsRow(row, category, namedApps(profile.categoryApps(category), false), null);
                    }
            }
        }
        if (hidden.size() >= rows().size()) {
            action(t("Configure visible rows", "הגדרת שורות מוצגות"), "first:rows", () -> render("layout", null));
        }
    }

    private List<Jellyfin.Item> matchingMedia(String query) {
        List<Jellyfin.Item> matches = new ArrayList<>();
        for (List<Jellyfin.Item> row : Arrays.asList(feed.resume, feed.nextUp, feed.movies, feed.shows)) {
            for (Jellyfin.Item item : row) {
                if (item.title.toLowerCase(locale()).contains(query) && !matches.contains(item)) matches.add(item);
            }
        }
        return matches;
    }

    private void renderHero() {
        FrameLayout hero = new FrameLayout(this);
        hero.setBackground(shape(0xff142137, 21));
        hero.setClipToOutline(true);
        String wallpaper = profile.get("wallpaper", "aurora");
        if (!lowEffects() && !"solid".equals(wallpaper)) {
            heroArt = new Aurora(this, wallpaper);
            hero.addView(heroArt, new FrameLayout.LayoutParams(-1, -1));
        }
        Jellyfin.Item featured = null;
        if (!lowEffects() && !"solid".equals(wallpaper) && feed != null) {
            featured = feed.movies.stream().filter(item -> !item.imagePath.isEmpty()).findFirst().orElse(null);
        }
        if (featured != null) {
            ImageView artwork = new ImageView(this) {
                @Override protected void onMeasure(int width, int height) {
                    super.onMeasure(MeasureSpec.makeMeasureSpec(
                            Math.round(MeasureSpec.getSize(width) * .61f), MeasureSpec.EXACTLY), height);
                }
            };
            artwork.setScaleType(ImageView.ScaleType.CENTER_CROP);
            artwork.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            hero.addView(artwork, new FrameLayout.LayoutParams(-1, -1, Gravity.END));
            jellyfin.setArtwork(artwork, featured, true);

            View scrim = new View(this);
            scrim.setBackground(new GradientDrawable(rtl() ? GradientDrawable.Orientation.RIGHT_LEFT
                    : GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{0xff10172a, 0xff141c30, 0xff141c30, 0xb0141c30, 0x4910172a, 0x2210172a}));
            hero.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
        }

        LinearLayout content = vertical();
        content.setGravity(Gravity.CENTER_VERTICAL);
        content.setPaddingRelative(dp(29), dp(10), dp(29), dp(10));
        date = text(dateString(), 13, accent(), true);
        date.setLetterSpacing(rtl() ? 0f : .07f);
        content.addView(date);
        clock = text("", featured == null ? 48 : 25, WHITE, false);
        clock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        clock.setIncludeFontPadding(false);
        content.addView(clock);
        if (!profile.enabled("clock", true)) {
            clock.setVisibility(View.GONE);
        }
        if (featured != null) {
            Jellyfin.Item item = featured;
            TextView feature = text(item.title + (rtl() ? "  ‹" : "  ›"), 29, WHITE, true);
            feature.setSingleLine(true);
            feature.setEllipsize(TextUtils.TruncateAt.END);
            feature.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            feature.setPaddingRelative(dp(10), 0, dp(10), 0);
            focusable(feature, "hero:featured", 0xff161e30, 12, false, () -> jellyfin.show(item));
            LinearLayout.LayoutParams featureLayout = new LinearLayout.LayoutParams(dp(310), dp(47));
            featureLayout.topMargin = dp(5);
            content.addView(feature, featureLayout);
        }
        LinearLayout shortcuts = horizontal();
        List<String> chosen = profile.list("shortcuts");
        if (!profile.enabled("shortcutsConfigured", false)) chosen = Arrays.asList("network", "ambient");
        for (String shortcut : chosen) {
            if (shortcuts.getChildCount() >= 3) break;
            int index = Arrays.asList(QUICK_KEYS).indexOf(shortcut);
            App app = shortcut.startsWith("app:") ? apps.get(shortcut.substring(4)) : null;
            if (app == null && (index < 0 || !quickAvailable(index))) continue;
            TextView button = text(app == null ? quickLabel(shortcut) : app.label, 12, WHITE, true);
            button.setSingleLine(true);
            button.setMaxWidth(dp(150));
            button.setEllipsize(TextUtils.TruncateAt.END);
            button.setGravity(Gravity.CENTER);
            button.setPadding(dp(13), 0, dp(13), 0);
            focusable(button, "shortcut:" + shortcut, 0xff1d324a, 18, false, () -> {
                if (app == null) openQuick(index);
                else launchApp(app);
            });
            LinearLayout.LayoutParams buttonLayout = new LinearLayout.LayoutParams(-2, dp(31));
            buttonLayout.setMarginEnd(dp(7));
            shortcuts.addView(button, buttonLayout);
        }
        if (shortcuts.getChildCount() > 0) {
            LinearLayout.LayoutParams line = new LinearLayout.LayoutParams(-1, -2);
            line.topMargin = dp(featured == null ? 12 : 8);
            content.addView(shortcuts, line);
        }
        hero.addView(content, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams spotlight = new LinearLayout.LayoutParams(-1, dp(featured == null ? 147 : 192));
        spotlight.topMargin = dp(12);
        body.addView(hero, spotlight);
    }

    private final class Aurora extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final String variant;
        private RadialGradient bloom;
        private LinearGradient ribbon;
        private LinearGradient depth;
        private int appliedHour = -1;

        Aurora(Context context, String variant) {
            super(context);
            this.variant = variant;
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
            appliedHour = -1;
            updatePalette(width, height);
        }

        void updatePalette(int width, int height) {
            if (width < 1 || height < 1) return;
            int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
            if (hour == appliedHour) return;
            appliedHour = hour;
            float midpoint = rtl() ? width * .21f : width * .79f;
            int hue = "dusk".equals(variant) ? 0xffab5d87 : accent();
            int depthColor = hour >= 6 && hour < 17 ? 0xff273c59 : 0xff272942;
            depth = new LinearGradient(rtl() ? width : 0, height, rtl() ? 0 : width, 0,
                    0xff10182a, depthColor, Shader.TileMode.CLAMP);
            bloom = new RadialGradient(midpoint, height * .12f, width * .47f,
                    new int[]{0x49000000 | (hue & 0x00ffffff), 0x052a4466}, null, Shader.TileMode.CLAMP);
            ribbon = new LinearGradient(0, height, width, 0,
                    new int[]{0x00122134, 0x1f7b98db, 0x53000000 | (hue & 0x00ffffff)},
                    null, Shader.TileMode.CLAMP);
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (depth == null) return;
            float w = getWidth();
            float h = getHeight();
            paint.setShader(depth);
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(bloom);
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(ribbon);
            if (rtl()) {
                canvas.save();
                canvas.translate(w, 0);
                canvas.scale(-1, 1);
            }
            for (int index = 0; index < 5; index++) {
                float shift = index * h * .18f;
                path.reset();
                path.moveTo(w * .24f, h * 1.05f + shift);
                path.cubicTo(w * .55f, h * .82f + shift, w * .57f, h * .03f + shift, w, -h * .34f + shift);
                path.lineTo(w, h * .27f + shift);
                path.cubicTo(w * .65f, h * .17f + shift, w * .67f, h * 1.19f + shift, w * .31f, h * 1.19f + shift);
                path.close();
                canvas.drawPath(path, paint);
            }
            if (rtl()) canvas.restore();
            paint.setShader(null);
        }
    }

    private List<String> rows() {
        List<String> valid = new ArrayList<>(Arrays.asList(HOME_ROWS));
        for (String category : profile.categoriesList()) valid.add("category:" + category);
        List<String> rows = profile.list("rowOrder");
        rows.retainAll(valid);
        for (String row : valid) if (!rows.contains(row)) rows.add(row);
        return rows;
    }

    private String rowTitle(String row) {
        switch (row) {
            case "favorites": return t("Favorites", "מועדפים");
            case "apps": return t("All apps", "כל האפליקציות");
            case "recent": return t("Recently opened", "נפתחו לאחרונה");
            case "resume": return t("Continue watching", "המשך צפייה");
            case "next": return t("Up next", "הפרקים הבאים");
            case "movies": return t("Recently added movies", "סרטים שנוספו לאחרונה");
            case "shows": return t("Recently added shows", "סדרות שנוספו לאחרונה");
            default: return row.startsWith("category:") ? row.substring(9) : row;
        }
    }

    private List<App> visibleApps() {
        List<App> visible = namedApps(profile.list("appOrder"), false);
        List<String> hidden = profile.list("hidden");
        for (App app : apps.values()) if (!hidden.contains(app.id) && !visible.contains(app)) visible.add(app);
        return visible;
    }

    private List<App> namedApps(List<String> ids, boolean includeHidden) {
        List<App> result = new ArrayList<>();
        List<String> hidden = profile.list("hidden");
        for (String id : ids) {
            App app = apps.get(id);
            if (app != null && (includeHidden || !hidden.contains(id))) result.add(app);
        }
        return result;
    }

    private LinearLayout carousel() {
        HorizontalScrollView carousel = new HorizontalScrollView(this);
        carousel.setHorizontalScrollBarEnabled(false);
        carousel.setClipChildren(false);
        carousel.setClipToPadding(false);
        carousel.setPadding(dp(4), dp(5), dp(5), dp(6));
        LinearLayout content = horizontal();
        content.setClipChildren(false);
        content.setClipToPadding(false);
        carousel.addView(content);
        body.addView(carousel, new LinearLayout.LayoutParams(-1, -2));
        return content;
    }

    private void addAppsRow(String row, String title, List<App> items, String empty) {
        if (items.isEmpty() && empty == null) return;
        boolean dock = "favorites".equals(row);
        rowHeader(title);
        if (items.isEmpty()) {
            note(empty);
            return;
        }
        LinearLayout line = carousel();
        for (App app : items) {
            String id = "app:" + row + ":" + app.id;
            int width = safe() ? 144 : dock ? Math.min(118, tileWidth()) : tileWidth();
            LinearLayout tile = vertical();
            tile.setGravity(Gravity.CENTER);
            tile.setPadding(dp(8), dp(8), dp(8), dp(7));
            ImageView icon = new ImageView(this);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            icon.setBackground(shape(dock ? 0xff1a2333 : Color.TRANSPARENT, dock ? 14 : 7));
            icon.setClipToOutline(true);
            icon.setImageDrawable(app.icon == null ? getDrawable(com.almog.nocturnetv.R.drawable.launcher_icon)
                    : cloneIcon(app.icon));
            int iconSize = safe() ? 48 : dock ? Math.min(48, iconSize()) : iconSize();
            tile.addView(icon, new LinearLayout.LayoutParams(dp(iconSize), dp(iconSize)));
            TextView label = text(app.label, 13, WHITE, true);
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
            label.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams labelLayout = new LinearLayout.LayoutParams(-1, -2);
            labelLayout.topMargin = dp(5);
            tile.addView(label, labelLayout);
            tile.setContentDescription(app.label);
            int surface = dock ? 0xff111827 : TILE_COLORS[Math.floorMod(app.id.hashCode(), TILE_COLORS.length)];
            focusable(tile, id, surface, dock ? 17 : 13, true, () -> launchApp(app));
            tile.setOnLongClickListener(view -> {
                appMenu(row, app, id);
                return true;
            });
            LinearLayout.LayoutParams sizing = new LinearLayout.LayoutParams(dp(width), dp(Math.max(88, iconSize + 39)));
            sizing.setMarginEnd(dp(12));
            line.addView(tile, sizing);
        }
    }

    private Drawable cloneIcon(Drawable icon) {
        Drawable.ConstantState constant = icon.getConstantState();
        return constant == null ? icon : constant.newDrawable(getResources()).mutate();
    }

    private void addMediaRow(String row, String title, List<Jellyfin.Item> items) {
        if (items.isEmpty()) return;
        rowHeader(title);
        LinearLayout line = carousel();
        int index = 0;
        for (Jellyfin.Item item : items) {
            String id = "media:" + row + ":" + index++;
            LinearLayout tile = vertical();
            tile.setClipToOutline(true);
            int width = tileWidth() + 22;
            ImageView art = new ImageView(this);
            art.setScaleType(ImageView.ScaleType.CENTER_CROP);
            art.setBackground(shape(TILE_COLORS[index % TILE_COLORS.length], 0));
            tile.addView(art, new LinearLayout.LayoutParams(-1, dp(width * .50f)));
            jellyfin.setArtwork(art, item);
            if (item.progress > 0) {
                ProgressBar progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
                progress.setMax(1000);
                progress.setProgress((int) (Math.min(1, item.progress) * 1000));
                progress.setProgressTintList(ColorStateList.valueOf(accent()));
                tile.addView(progress, new LinearLayout.LayoutParams(-1, dp(3)));
            }
            TextView label = text(item.title, 12, WHITE, true);
            label.setPaddingRelative(dp(9), dp(6), dp(9), dp(1));
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
            tile.addView(label);
            if (item.subtitle != null && !item.subtitle.isEmpty()) {
                TextView subtitle = text(item.subtitle, 10, SUBTLE, false);
                subtitle.setPaddingRelative(dp(9), 0, dp(9), dp(5));
                subtitle.setSingleLine(true);
                subtitle.setEllipsize(TextUtils.TruncateAt.END);
                tile.addView(subtitle);
            } else {
                label.setPaddingRelative(dp(9), dp(6), dp(9), dp(7));
            }
            tile.setContentDescription(item.title);
            focusable(tile, id, 0xff1a2538, 12, true, () -> jellyfin.show(item));
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(width), -2);
            size.setMarginEnd(dp(12));
            line.addView(tile, size);
        }
    }

    private void launchApp(App app) {
        Intent intent = new Intent(Intent.ACTION_MAIN).setComponent(app.component)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        if (!start(intent)) return;
        if (!safe()) {
            List<String> recent = profile.list("recents");
            recent.remove(app.id);
            recent.add(0, app.id);
            profile.setList("recents", new ArrayList<>(recent.subList(0, Math.min(recent.size(), 10))));
            refreshRecents = true;
        }
    }

    private void appMenu(String row, App app, String focus) {
        boolean favorite = profile.list("favorites").contains(app.id);
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        labels.add(favorite ? t("Remove from favorites", "הסרה מהמועדפים") : t("Add to favorites", "הוספה למועדפים"));
        actions.add(() -> {
            profile.membership("favorites", app.id, !favorite);
            render("home", focus);
        });
        if (!profile.categoriesList().isEmpty()) {
            labels.add(t("Manage categories", "ניהול קטגוריות"));
            actions.add(() -> appCategories(app, focus));
        }
        if ("favorites".equals(row) || "apps".equals(row)) {
            List<String> order = new ArrayList<>();
            if ("favorites".equals(row)) order.addAll(profile.list("favorites"));
            else for (App visible : visibleApps()) order.add(visible.id);
            addMoveOptions(labels, actions, order, app.id, () -> {
                profile.setList("favorites".equals(row) ? "favorites" : "appOrder", order);
                render("home", focus);
            });
        }
        labels.add(t("Hide on Home", "הסתרה ממסך הבית"));
        actions.add(() -> {
            profile.membership("hidden", app.id, true);
            render("home", "nav:home");
        });
        labels.add(t("Android app information", "פרטי האפליקציה ב-Android"));
        actions.add(() -> start(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + app.id))));
        menu(app.label, labels, actions);
    }

    private void appCategories(App app, String focus) {
        List<String> names = profile.categoriesList();
        boolean[] selected = new boolean[names.size()];
        for (int index = 0; index < names.size(); index++) {
            selected[index] = profile.categoryApps(names.get(index)).contains(app.id);
        }
        new AlertDialog.Builder(this).setTitle(app.label)
                .setMultiChoiceItems(names.toArray(new String[0]), selected, (dialog, index, checked) -> selected[index] = checked)
                .setNegativeButton(t("Cancel", "ביטול"), null)
                .setPositiveButton(t("OK", "אישור"), (dialog, choice) -> {
                    for (int index = 0; index < names.size(); index++) profile.categoryMembership(names.get(index), app.id, selected[index]);
                    render("home", focus);
                }).show();
    }

    private void searchDialog() {
        textPrompt(t("Search apps and media", "חיפוש אפליקציות ומדיה"), search, 90, value -> {
            search = value;
            render("home", search.isEmpty() ? "nav:search" : "first:clear");
        });
    }

    private void textPrompt(String title, String current, int max, java.util.function.Consumer<String> accept) {
        FrameLayout holder = new FrameLayout(this);
        holder.setPaddingRelative(dp(20), 0, dp(20), 0);
        EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(max)});
        field.setText(current);
        holder.addView(field, new FrameLayout.LayoutParams(-1, -2));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(title).setView(holder)
                .setNegativeButton(t("Cancel", "ביטול"), null)
                .setPositiveButton(t("OK", "אישור"), (ignored, which) -> accept.accept(field.getText().toString().trim()))
                .create();
        field.setOnEditorActionListener((view, action, event) -> {
            if (action == android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                    || action == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                accept.accept(field.getText().toString().trim());
                dialog.dismiss();
                return true;
            }
            return false;
        });
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        dialog.setOnShowListener(ignored -> {
            dialog.getWindow().getDecorView().setLayoutDirection(rtl() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
            field.requestFocus();
            field.setSelection(field.length());
        });
        if (dialog.getWindow() != null) dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        dialog.show();
    }

    private void renderQuick() {
        heading(t("Quick controls", "בקרה מהירה"), t("Device settings and shortcuts", "הגדרות מכשיר וקיצורים"));
        boolean first = true;
        for (int index = 0; index < QUICK_KEYS.length; index++) {
            if (!quickAvailable(index)) continue;
            final int selection = index;
            action(quickLabel(QUICK_KEYS[index]), (first ? "first:" : "quick:") + QUICK_KEYS[index], () -> openQuick(selection));
            first = false;
        }
        note(t("Power, sleep and input switching use the TV remote on this device.",
                "לכיבוי, שינה והחלפת קלט במכשיר זה יש להשתמש בשלט הטלוויזיה."));
        App aerial = apps.get(AERIAL);
        if (aerial != null) {
            action(t("Open Aerial Views", "פתיחת Aerial Views"), "quick:aerial", () -> launchApp(aerial));
            note(t("Use Aerial Views to preview its screensaver. Android Settings manages the system screensaver.",
                    "ב-Aerial Views אפשר להציג תצוגה מקדימה. הגדרות Android מנהלות את שומר המסך של המערכת."));
        }
    }

    private String quickLabel(String key) {
        switch (key) {
            case "wifi": return t("Wi-Fi", "רשת אלחוטית");
            case "bluetooth": return t("Bluetooth and remotes", "Bluetooth ושלטים");
            case "display": return t("Display", "תצוגה");
            case "audio": return t("Audio", "שמע");
            case "network": return t("Network status", "מצב רשת");
            case "android": return t("Android settings", "הגדרות Android");
            case "installed": return t("Installed applications", "אפליקציות מותקנות");
            case "dream": return t("Screensaver settings", "הגדרות שומר המסך");
            default: return t("Ambient display", "תצוגת אווירה");
        }
    }

    private boolean quickAvailable(int index) {
        String action = QUICK_ACTIONS[index];
        if (action == null || Settings.ACTION_SETTINGS.equals(action)) return true;
        return new Intent(action).resolveActivity(getPackageManager()) != null;
    }

    private void openQuick(int index) {
        switch (QUICK_KEYS[index]) {
            case "network":
                alert(quickLabel("network"), networkDetails());
                break;
            case "ambient":
                showAmbient();
                break;
            default:
                start(new Intent(QUICK_ACTIONS[index]));
        }
    }

    private void heading(String title, String subtitle) {
        TextView name = text(title, 34, WHITE, true);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        body.addView(name);
        if (!subtitle.isEmpty()) note(subtitle);
    }

    private void rowHeader(String label) {
        TextView title = text(label, 20, WHITE, true);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, -2);
        layout.topMargin = dp(rowMargin());
        layout.bottomMargin = dp(3);
        body.addView(title, layout);
    }

    private void note(String message) {
        TextView note = text(message, 14, SUBTLE, false);
        note.setPadding(0, dp(1), 0, dp(9));
        note.setLineSpacing(dp(3), 1);
        body.addView(note);
    }

    private void action(String label, String id, Runnable command) {
        TextView button = text(label, 15, WHITE, true);
        button.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        button.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        button.setPaddingRelative(dp(15), dp(9), dp(12), dp(9));
        focusable(button, id, 0xff192539, 11, false, command);
        int width = Math.min(getResources().getConfiguration().screenWidthDp - 76, 445);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(dp(Math.max(1, width)), -2);
        layout.topMargin = dp(8);
        body.addView(button, layout);
    }

    private void renderSettings() {
        heading(t("Settings", "הגדרות"), "");
        LinearLayout original = body;
        TextView detailTitle = text("", 26, WHITE, true);
        TextView detailCopy = text("", 15, SUBTLE, false);
        if (getResources().getConfiguration().screenWidthDp >= 795) {
            LinearLayout columns = horizontal();
            original.addView(columns);
            LinearLayout options = vertical();
            columns.addView(options);
            LinearLayout detail = vertical();
            detail.setGravity(Gravity.CENTER_VERTICAL);
            detail.setPaddingRelative(dp(23), dp(25), dp(23), dp(25));
            GradientDrawable panel = shape(0xff131e31, 18);
            panel.setOrientation(GradientDrawable.Orientation.TL_BR);
            panel.setColors(new int[]{0xff1a2b44, 0xff101827});
            panel.setStroke(dp(1), 0xff2b3e58);
            detail.setBackground(panel);
            ImageView badge = new ImageView(this);
            badge.setImageResource(R.drawable.launcher_icon);
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(39), dp(39));
            size.bottomMargin = dp(14);
            detail.addView(badge, size);
            detailTitle.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            detailCopy.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            detailCopy.setPadding(0, dp(8), 0, 0);
            detailCopy.setLineSpacing(dp(4), 1);
            detail.addView(detailTitle);
            detail.addView(detailCopy);
            LinearLayout.LayoutParams space = new LinearLayout.LayoutParams(0, dp(186), 1);
            space.setMarginStart(dp(20));
            space.topMargin = dp(8);
            columns.addView(detail, space);
            body = options;
        }
        settingsAction(t("Appearance & motion", "מראה ותנועה"), "first:appearance",
                t("Change colors, wallpaper, card sizes, language and animations.",
                        "שינוי צבעים, טפט, גודל כרטיסים, שפה והנפשה."),
                detailTitle, detailCopy, () -> render("appearance", null));
        settingsAction(t("Home layout & shortcuts", "פריסת הבית וקיצורים"), "settings:layout",
                t("Reorder Home rows, choose shortcut buttons, or bring back a hidden app.",
                        "סידור שורות, בחירת לחצני קיצור והצגה מחדש של אפליקציות מוסתרות."),
                detailTitle, detailCopy, () -> render("layout", null));
        settingsAction(t("App categories", "קטגוריות אפליקציות"), "settings:categories",
                t("Create groups of apps and give each group its own row on Home.",
                        "יצירת קבוצות אפליקציות והצגת כל קבוצה בשורה משלה במסך הבית."),
                detailTitle, detailCopy, () -> render("categories", null));
        settingsAction("Jellyfin", "settings:jellyfin", jellyfin.configured()
                        ? t("Manage the connected server and sign-in.", "ניהול השרת המחובר ופרטי ההתחברות.")
                        : t("Connect your library to see recently added content and resume playback.",
                        "חיבור הספרייה להצגת תכנים שנוספו לאחרונה ולהמשך צפייה."),
                detailTitle, detailCopy, () -> jellyfin.configure(this::refreshMedia));
        settingsAction(t("Launcher management", "ניהול מסכי בית"), "settings:launcher",
                t("Open Projectivy or change which app appears when you press Home.",
                        "פתיחת Projectivy או בחירת האפליקציה שתופיע בלחיצה על כפתור הבית."),
                detailTitle, detailCopy, () -> render("launcher", null));
        settingsAction(t("Performance dashboard", "לוח ביצועים"), "settings:dashboard",
                t("See available RAM, launcher memory, network status and storage.",
                        "הצגת זיכרון פנוי, שימוש בזיכרון של מסך הבית, מצב רשת ואחסון."),
                detailTitle, detailCopy, () -> render("dashboard", null));
        settingsAction(t("Backup and restore", "גיבוי ושחזור"), "settings:transfer",
                t("Save your Home layout or restore it from an earlier backup.",
                        "שמירת פריסת מסך הבית או שחזורה מגיבוי קודם."),
                detailTitle, detailCopy, () -> render("transfer", null));
        settingsAction(t("Updates", "עדכונים"), "settings:updates",
                t("Check for a signed release from your configured GitHub repository.",
                        "חיפוש גרסה חתומה במאגר GitHub שהוגדר."),
                detailTitle, detailCopy, updates::show);
        settingsAction(t("Troubleshooting & safe mode", "פתרון בעיות ומצב בטוח"), "settings:troubleshoot",
                t("See recent launcher events or open Home with effects and media temporarily paused.",
                        "הצגת אירועים אחרונים או פתיחת מסך בית כשהאפקטים והמדיה מושהים זמנית."),
                detailTitle, detailCopy, () -> render("troubleshoot", null));
        body = original;
    }

    private void settingsAction(String label, String id, String info, TextView detailTitle, TextView detailCopy,
            Runnable command) {
        action(label, id, command);
        View button = focusTargets.get(id);
        View.OnFocusChangeListener original = button.getOnFocusChangeListener();
        button.setOnFocusChangeListener((view, focused) -> {
            original.onFocusChange(view, focused);
            if (focused) {
                detailTitle.setText(label);
                detailCopy.setText(info);
            }
        });
    }

    private void renderAppearance() {
        heading(t("Appearance & motion", "מראה ותנועה"), "");
        choices("first:theme", "theme", t("Accent color", "צבע ראשי"), "ice",
                new String[]{"ice", "violet", "mint", "amber"},
                new String[]{t("Glacier", "קרחון"), t("Iris", "אירוס"), t("Mint", "מנטה"), t("Amber", "ענבר")});
        choices("appearance:wallpaper", "wallpaper", t("Wallpaper", "טפט"), "aurora",
                new String[]{"aurora", "dusk", "solid"}, new String[]{t("Aurora", "זוהר"), t("Dusk", "דמדומים"), t("Solid", "אחיד")});
        choices("appearance:language", "language", t("Language", "שפה"), "device",
                new String[]{"device", "en", "he"}, new String[]{t("Device language", "שפת המכשיר"), "English", "עברית"});
        choices("appearance:density", "density", t("Row spacing", "מרווח בין שורות"), "spacious",
                new String[]{"spacious", "compact"}, new String[]{t("Spacious", "מרווח"), t("Compact", "צפוף")});
        choices("appearance:cards", "cards", t("Card size", "גודל כרטיס"), "normal",
                new String[]{"compact", "normal", "large"}, new String[]{t("Compact", "קומפקטי"), t("Normal", "רגיל"), t("Large", "גדול")});
        choices("appearance:icons", "icons", t("App icon size", "גודל סמל אפליקציה"), "normal",
                new String[]{"small", "normal", "large"}, new String[]{t("Small", "קטן"), t("Normal", "רגיל"), t("Large", "גדול")});
        toggle("appearance:focus", "focus", t("Focus scaling", "הגדלה במיקוד"), true);
        choices("appearance:motion", "motion", t("Animation speed", "מהירות הנפשה"), "standard",
                new String[]{"fast", "standard", "slow"}, new String[]{t("Fast", "מהיר"), t("Standard", "רגיל"), t("Slow", "איטי")});
        toggle("appearance:performance", "performance", t("Reduce effects", "הפחתת אפקטים"), false);
        toggle("appearance:clock", "clock", t("Hero clock", "שעון במסך הבית"), true);
        choices("appearance:clockStyle", "clockStyle", t("Clock format", "פורמט שעון"), "device",
                new String[]{"device", "12", "24"}, new String[]{t("Device setting", "הגדרת המכשיר"), t("12-hour", "12 שעות"), t("24-hour", "24 שעות")});
        choices("appearance:date", "date", t("Date format", "פורמט תאריך"), "long",
                new String[]{"long", "short", "numeric"},
                new String[]{t("Weekday and month", "יום בשבוע וחודש"), t("Month and day", "חודש ויום"), t("Numeric", "מספרי")});
    }

    private void renderLayout() {
        heading(t("Home layout", "פריסת הבית"), t("Choose which rows appear and put them in order.", "אפשר לבחור שורות ולשנות את הסדר שלהן."));
        action(t("Order and visibility", "סדר ותצוגה"), "first:rows", this::rowPicker);
        action(t("Hidden apps", "אפליקציות מוסתרות"), "layout:hidden", this::unhidePicker);
        action(t("Hero shortcuts", "קיצורים במסך הבית"), "layout:shortcuts", this::shortcutPicker);
        toggle("layout:hero", "hero", t("Hero panel", "לוח ראשי"), true);
        toggle("layout:status", "status", t("Network status in header", "מצב הרשת בכותרת"), true);
        choices("layout:idle", "ambient", t("Ambient display while Nocturne is open", "תצוגת אווירה כש-Nocturne פתוח"), "off",
                new String[]{"off", "5", "15", "30"},
                new String[]{t("Off", "כבוי"), t("5 minutes", "5 דקות"), t("15 minutes", "15 דקות"), t("30 minutes", "30 דקות")});
    }

    private void renderCategories() {
        heading(t("App categories", "קטגוריות אפליקציות"), t("Hold Select on an app to assign it to categories.",
                "כדי לשייך אפליקציה לקטגוריות, יש ללחוץ עליה לחיצה ארוכה."));
        action(t("Create a category", "יצירת קטגוריה"), "first:add", () -> textPrompt(t("Name of category", "שם הקטגוריה"),
                "", 36, name -> {
                    if (profile.addCategory(name)) render("categories", "category:" + name);
                    else toast(t("Category name is empty, in use, or limit reached.", "שם הקטגוריה ריק, בשימוש, או שהגעת למגבלה."));
                }));
        for (String name : profile.categoriesList()) {
            action(name, "category:" + name, () -> manageCategory(name));
        }
    }

    private void manageCategory(String category) {
        menu(category, Arrays.asList(t("Choose apps", "בחירת אפליקציות"), t("Remove category", "מחיקת קטגוריה")),
                Arrays.asList(() -> {
                    List<App> current = new ArrayList<>(apps.values());
                    List<String> selected = profile.categoryApps(category);
                    String[] labels = new String[current.size()];
                    boolean[] checked = new boolean[current.size()];
                    for (int index = 0; index < current.size(); index++) {
                        labels[index] = current.get(index).label;
                        checked[index] = selected.contains(current.get(index).id);
                    }
                    new AlertDialog.Builder(this).setTitle(category)
                            .setMultiChoiceItems(labels, checked, (dialog, index, enabled) -> checked[index] = enabled)
                            .setNegativeButton(t("Cancel", "ביטול"), null)
                            .setPositiveButton(t("OK", "אישור"), (dialog, selectedButton) -> {
                                for (int index = 0; index < current.size(); index++) {
                                    profile.categoryMembership(category, current.get(index).id, checked[index]);
                                }
                            }).show();
                }, () -> new AlertDialog.Builder(this).setTitle(t("Remove this category?", "למחוק את הקטגוריה?"))
                        .setMessage(category).setNegativeButton(t("Cancel", "ביטול"), null)
                        .setPositiveButton(t("OK", "אישור"), (dialog, which) -> {
                            profile.removeCategory(category);
                            render("categories", "first:add");
                        }).show()));
    }

    private void rowPicker() {
        List<String> list = rows();
        List<String> hidden = profile.list("hiddenRows");
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        for (String row : list) {
            boolean isHidden = hidden.contains(row);
            labels.add(rowTitle(row) + (isHidden ? t("  ·  Hidden", "  ·  מוסתר") : ""));
            actions.add(() -> {
                List<String> commands = new ArrayList<>();
                List<Runnable> handlers = new ArrayList<>();
                commands.add(isHidden ? t("Show row", "הצגת שורה") : t("Hide row", "הסתרת שורה"));
                handlers.add(() -> {
                    profile.membership("hiddenRows", row, !isHidden);
                    rowPicker();
                });
                addMoveOptions(commands, handlers, list, row, () -> {
                    profile.setList("rowOrder", list);
                    rowPicker();
                });
                menu(rowTitle(row), commands, handlers);
            });
        }
        menu(t("Home rows", "שורות במסך הבית"), labels, actions);
    }

    private void addMoveOptions(List<String> labels, List<Runnable> actions, List<String> list, String row, Runnable save) {
        int index = list.indexOf(row);
        if (index > 0) {
            labels.add(t("Move earlier", "העברה מוקדם יותר"));
            actions.add(() -> {
                java.util.Collections.swap(list, index, index - 1);
                save.run();
            });
        }
        if (index >= 0 && index < list.size() - 1) {
            labels.add(t("Move later", "העברה מאוחר יותר"));
            actions.add(() -> {
                java.util.Collections.swap(list, index, index + 1);
                save.run();
            });
        }
    }

    private void unhidePicker() {
        List<App> hidden = namedApps(profile.list("hidden"), true);
        if (hidden.isEmpty()) {
            alert(t("Hidden apps", "אפליקציות מוסתרות"), t("All installed apps are visible.", "כל האפליקציות המותקנות מוצגות."));
            return;
        }
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        for (App app : hidden) {
            labels.add(app.label);
            actions.add(() -> {
                profile.membership("hidden", app.id, false);
                toast(t("Shown on Home", "מוצג במסך הבית"));
                unhidePicker();
            });
        }
        menu(t("Pick an app to show", "בחירת אפליקציה להצגה"), labels, actions);
    }

    private void shortcutPicker() {
        List<String> supported = new ArrayList<>();
        for (int index = 0; index < QUICK_KEYS.length; index++) if (quickAvailable(index)) supported.add(QUICK_KEYS[index]);
        for (App app : apps.values()) supported.add("app:" + app.id);
        List<String> chosen = profile.enabled("shortcutsConfigured", false)
                ? profile.list("shortcuts") : Arrays.asList("network", "ambient");
        String[] labels = new String[supported.size()];
        boolean[] selected = new boolean[supported.size()];
        for (int index = 0; index < selected.length; index++) {
            String key = supported.get(index);
            labels[index] = key.startsWith("app:") ? apps.get(key.substring(4)).label : quickLabel(key);
            selected[index] = chosen.contains(key);
        }
        new AlertDialog.Builder(this).setTitle(t("Choose up to 3 shortcuts", "בחירת עד 3 קיצורים"))
                .setMultiChoiceItems(labels, selected, (dialog, index, enabled) -> selected[index] = enabled)
                .setNegativeButton(t("Cancel", "ביטול"), null)
                .setPositiveButton(t("OK", "אישור"), (dialog, button) -> {
                    List<String> keys = new ArrayList<>();
                    for (int index = 0; index < selected.length; index++) if (selected[index]) keys.add(supported.get(index));
                    if (keys.size() > 3) {
                        toast(t("Choose three shortcuts or fewer.", "יש לבחור עד שלושה קיצורים."));
                        return;
                    }
                    profile.setList("shortcuts", keys);
                    profile.set("shortcutsConfigured", true);
                }).show();
    }

    private void toggle(String id, String key, String label, boolean fallback) {
        boolean active = profile.enabled(key, fallback);
        action(label + "  ·  " + (active ? t("On", "פעיל") : t("Off", "כבוי")), id, () -> {
            profile.set(key, !active);
            render(page, id);
        });
    }

    private void choices(String id, String key, String heading, String fallback, String[] values, String[] labels) {
        int index = Arrays.asList(values).indexOf(profile.get(key, fallback));
        if (index < 0) index = Arrays.asList(values).indexOf(fallback);
        int selected = index;
        action(heading + "  ·  " + labels[selected], id, () -> new AlertDialog.Builder(this).setTitle(heading)
                .setSingleChoiceItems(labels, selected, (dialog, choice) -> {
                    dialog.dismiss();
                    profile.set(key, values[choice]);
                    if ("language".equals(key)) scanApps();
                    render(page, id);
                }).setNegativeButton(t("Cancel", "ביטול"), null).show());
    }

    private void renderLauncher() {
        heading(t("Launcher management", "ניהול מסכי בית"), activeLauncher());
        action(t("Open Projectivy", "פתיחת Projectivy"), "first:projectivy", () -> {
            Intent projectivy = new Intent(Intent.ACTION_MAIN)
                    .setClassName(PROJECTIVY, PROJECTIVY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            start(projectivy);
        });
        note(t("Opening Projectivy launches the app once. Use the default Home settings to switch.",
                "פתיחת Projectivy מפעילה את האפליקציה פעם אחת. להחלפה יש להשתמש בהגדרות מסך הבית כברירת מחדל."));
        action(t("Switch default Home to Projectivy", "החלפת מסך הבית ל-Projectivy"),
                "launcher:projectivy", () -> defaultHomeSettings(true));
        action(t("Set Nocturne as default Home", "הגדרת Nocturne כמסך הבית"),
                "launcher:nocturne", this::requestHomeRole);
        action(t("Android default Home settings", "הגדרות מסך הבית ב-Android"),
                "launcher:settings", () -> defaultHomeSettings(false));
        action(t("PC recovery instructions", "הוראות שחזור מהמחשב"),
                "launcher:recovery", () -> alert(t("PC recovery instructions", "הוראות שחזור מהמחשב"),
                        t("From the paired Windows PC, open device/README.md in the project. Run Maintenance.ps1 with SetHome and Projectivy. EmergencyGoogle is available if Projectivy is unavailable.",
                                "במחשב Windows המותאם יש לפתוח את device/README.md בפרויקט. הפעילו את Maintenance.ps1 עם SetHome ו-Projectivy. אם Projectivy אינו זמין, אפשר להשתמש ב-EmergencyGoogle.")));
    }

    private ResolveInfo resolvedHome() {
        return getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                PackageManager.MATCH_DEFAULT_ONLY);
    }

    private boolean isDefaultHome() {
        ResolveInfo resolved = resolvedHome();
        return resolved != null && getPackageName().equals(resolved.activityInfo.packageName);
    }

    private String activeLauncher() {
        ResolveInfo resolved = resolvedHome();
        if (resolved == null || "android".equals(resolved.activityInfo.packageName)) {
            return t("Default Home app could not be identified.", "לא ניתן לזהות את מסך הבית כברירת מחדל.");
        }
        return t("Current Home  ·  ", "מסך הבית הנוכחי  ·  ") + resolved.loadLabel(getPackageManager());
    }

    private void defaultHomeSettings(boolean preferProjectivy) {
        Intent settings = new Intent(Settings.ACTION_HOME_SETTINGS);
        if (settings.resolveActivity(getPackageManager()) != null && start(settings)) {
            if (preferProjectivy) toast(t("Choose Projectivy in Android settings.", "יש לבחור Projectivy בהגדרות Android."));
            return;
        }
        alert(t("Default Home settings", "הגדרות מסך הבית"),
                t("This firmware hides the Home chooser. Use the launcher switching script from your paired PC.",
                        "בגרסת קושחה זו מסך בחירת הבית מוסתר. יש להשתמש בסקריפט ההחלפה מהמחשב המותאם."));
    }

    private void requestHomeRole() {
        if (isDefaultHome()) {
            toast(t("Nocturne is already your Home app.", "Nocturne כבר מוגדר כמסך הבית."));
            return;
        }
        if (Build.VERSION.SDK_INT >= 29) {
            RoleManager manager = getSystemService(RoleManager.class);
            if (manager != null && manager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                try {
                    startActivityForResult(manager.createRequestRoleIntent(RoleManager.ROLE_HOME), HOME_ROLE);
                    return;
                } catch (ActivityNotFoundException | SecurityException unavailable) {
                    event("Home role chooser unavailable");
                }
            }
        }
        defaultHomeSettings(false);
    }

    private void renderDashboard() {
        heading(t("Performance dashboard", "לוח ביצועים"), t("Metrics are collected when you open or refresh this page.",
                "הנתונים נאספים בפתיחת המסך או ברענון ידני."));
        action(t("Refresh metrics", "רענון מדדים"), "first:refresh", () -> render("dashboard", "first:refresh"));
        TextView metrics = text(t("Collecting metrics…", "אוסף מדדים…"), 16, WHITE, false);
        metrics.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        metrics.setTextDirection(rtl() ? View.TEXT_DIRECTION_RTL : View.TEXT_DIRECTION_LTR);
        metrics.setPadding(0, dp(15), 0, dp(8));
        metrics.setLineSpacing(dp(6), 1);
        body.addView(metrics);
        worker.execute(() -> {
            String snapshot = dashboardMetrics();
            handler.post(() -> {
                if (metrics.isAttachedToWindow() && !isDestroyed()) metrics.setText(snapshot);
            });
        });
    }

    private String dashboardMetrics() {
        ActivityManager manager = getSystemService(ActivityManager.class);
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        if (manager != null) manager.getMemoryInfo(info);
        android.os.Debug.MemoryInfo self = new android.os.Debug.MemoryInfo();
        android.os.Debug.getMemoryInfo(self);
        StatFs storage = new StatFs(Environment.getDataDirectory().getAbsolutePath());
        long cpu = android.os.Process.getElapsedCpuTime();
        long time = SystemClock.elapsedRealtime();
        String cpuSample = lastDashboardCpu >= 0 && time > lastDashboardTime
                ? String.format(locale(), "%.1f%%", (cpu - lastDashboardCpu) * 100.0 / (time - lastDashboardTime))
                : t("Refresh to sample", "יש לרענן לדגימה");
        lastDashboardCpu = cpu;
        lastDashboardTime = time;
        PowerManager power = getSystemService(PowerManager.class);
        String thermal = t("Unavailable", "לא זמין");
        if (Build.VERSION.SDK_INT >= 29 && power != null) {
            switch (power.getCurrentThermalStatus()) {
                case PowerManager.THERMAL_STATUS_NONE: thermal = t("Normal", "תקין"); break;
                case PowerManager.THERMAL_STATUS_LIGHT: thermal = t("Light throttling", "האטה קלה"); break;
                case PowerManager.THERMAL_STATUS_MODERATE: thermal = t("Moderate throttling", "האטה בינונית"); break;
                default: thermal = t("High thermal pressure", "עומס חום גבוה");
            }
        }
        return isolateLtr(Build.MANUFACTURER + " " + Build.MODEL + "  ·  Android " + Build.VERSION.RELEASE)
                + "\n" + t("Available RAM", "זיכרון פנוי") + "  ·  " + isolateLtr(mb(info.availMem) + " / " + mb(info.totalMem))
                + "\n" + t("Launcher memory (PSS)", "זיכרון מסך הבית (PSS)") + "  ·  " + isolateLtr(mb(self.getTotalPss() * 1024L))
                + "\n" + t("Launcher CPU (one core = 100%)", "מעבד מסך הבית (ליבה אחת = 100%)") + "  ·  "
                + (cpuSample.endsWith("%") ? isolateLtr(cpuSample) : cpuSample)
                + "\n" + t("Available storage", "אחסון פנוי") + "  ·  "
                + isolateLtr(gb(storage.getAvailableBytes()) + " / " + gb(storage.getTotalBytes()))
                + "\n" + t("Thermal status", "מצב חום") + "  ·  " + thermal
                + "\n" + t("Network", "רשת") + "  ·  " + network();
    }

    private String isolateLtr(String text) { return rtl() ? "\u2066" + text + "\u2069" : text; }

    private String mb(long bytes) { return String.format(locale(), "%.0f MiB", bytes / 1048576.0); }
    private String gb(long bytes) { return String.format(locale(), "%.1f GiB", bytes / 1073741824.0); }

    private String network() {
        ConnectivityManager connectivity = getSystemService(ConnectivityManager.class);
        if (connectivity == null) return t("Unavailable", "לא זמין");
        try {
            Network active = connectivity.getActiveNetwork();
            NetworkCapabilities caps = active == null ? null : connectivity.getNetworkCapabilities(active);
            if (caps == null) return t("Offline", "לא מחובר");
            String transport = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? "Wi-Fi"
                    : caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ? "Ethernet" : t("Connected", "מחובר");
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ? transport
                    : transport + t(" · Local", " · מקומי");
        } catch (SecurityException unavailable) {
            return t("Unavailable", "לא זמין");
        }
    }

    private String networkDetails() {
        StringBuilder details = new StringBuilder(network());
        ConnectivityManager connectivity = getSystemService(ConnectivityManager.class);
        if (connectivity == null) return details.toString();
        try {
            Network active = connectivity.getActiveNetwork();
            LinkProperties links = active == null ? null : connectivity.getLinkProperties(active);
            if (links == null) return details.toString();
            for (LinkAddress link : links.getLinkAddresses()) {
                if (!link.getAddress().isLinkLocalAddress()) {
                    details.append("\n").append(link.getAddress().getHostAddress());
                }
            }
        } catch (SecurityException unavailable) {
            return details.toString();
        }
        return details.toString();
    }

    private void renderTransfer() {
        heading(t("Backup and restore", "גיבוי ושחזור"),
                t("Settings files contain your layout and preferences. Jellyfin credentials stay on the device.",
                        "קובצי ההגדרות מכילים את הפריסה וההעדפות. פרטי ההתחברות ל-Jellyfin נשארים במכשיר."));
        action(t("Export settings file", "ייצוא קובץ הגדרות"), "first:export", () ->
                openDocument(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json")
                        .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "nocturne-settings.json"), EXPORT));
        action(t("Import settings file", "ייבוא קובץ הגדרות"), "transfer:import", () ->
                openDocument(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
                        .addCategory(Intent.CATEGORY_OPENABLE), IMPORT));
        action(t("Save a local backup", "שמירת גיבוי מקומי"), "transfer:localSave", () -> {
            getSharedPreferences("nocturne_backups", MODE_PRIVATE).edit().putString("manual", profile.json()).apply();
            toast(t("Local settings backup saved.", "גיבוי הגדרות מקומי נשמר."));
        });
        action(t("Restore a local backup", "שחזור גיבוי מקומי"), "transfer:localRestore", () -> {
            String backup = getSharedPreferences("nocturne_backups", MODE_PRIVATE).getString("manual", "");
            if (backup.isEmpty()) {
                toast(t("Save a local backup first.", "יש לשמור תחילה גיבוי מקומי."));
                return;
            }
            confirmImport(backup);
        });
        action(t("Export to PC transfer folder", "ייצוא לתיקיית העברה למחשב"),
                "transfer:pcExport", () -> pcTransfer(true));
        action(t("Import from PC transfer folder", "ייבוא מתיקיית העברה מהמחשב"),
                "transfer:pcImport", () -> pcTransfer(false));
    }

    private void pcTransfer(boolean export) {
        String snapshot = export ? profile.json() : null;
        worker.execute(() -> {
            try {
                File directory = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (directory == null) throw new IOException("Transfer folder unavailable");
                AtomicFile file = new AtomicFile(new File(directory, "nocturne-settings.json"));
                if (export) {
                    FileOutputStream output = file.startWrite();
                    try {
                        output.write(snapshot.getBytes(StandardCharsets.UTF_8));
                        file.finishWrite(output);
                    } catch (IOException failure) {
                        file.failWrite(output);
                        throw failure;
                    }
                    handler.post(() -> {
                        if (isDestroyed() || isFinishing()) return;
                        alert(t("Settings exported", "ההגדרות יוצאו"),
                                "Android/data/" + getPackageName() + "/files/Download/nocturne-settings.json");
                    });
                } else {
                    String imported = readSettings(file.openRead());
                    handler.post(() -> confirmImport(imported));
                }
            } catch (IOException | SecurityException failure) {
                handler.post(() -> toast(t("Could not open the PC transfer file.", "לא ניתן לפתוח את קובץ ההעברה למחשב.")));
            }
        });
    }

    private static String readSettings(InputStream input) throws IOException {
        if (input == null) throw new IOException("Empty stream");
        StringBuilder value = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            char[] buffer = new char[2048];
            int count;
            while ((count = reader.read(buffer)) != -1) {
                if (value.length() + count > Profile.MAX_SIZE) throw new IOException("Settings file too large");
                value.append(buffer, 0, count);
            }
        }
        return value.toString();
    }

    private void openDocument(Intent intent, int request) {
        try {
            startActivityForResult(intent, request);
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            alert(t("File picker unavailable", "בורר הקבצים אינו זמין"),
                    t("Use local backup or the PC transfer folder.", "אפשר להשתמש בגיבוי מקומי או בתיקיית העברה מהמחשב."));
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == HOME_ROLE) {
            render("launcher", "launcher:nocturne");
            if (result == RESULT_OK && !isDefaultHome()) defaultHomeSettings(false);
            return;
        }
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (request == EXPORT) {
            String snapshot = profile.json();
            worker.execute(() -> {
                try (OutputStream output = getContentResolver().openOutputStream(uri, "wt")) {
                    if (output == null) throw new java.io.IOException("Empty stream");
                    output.write(snapshot.getBytes(StandardCharsets.UTF_8));
                    handler.post(() -> toast(t("Settings exported.", "ההגדרות יוצאו.")));
                } catch (IOException | SecurityException failure) {
                    handler.post(() -> toast(t("Could not export settings.", "לא ניתן לייצא הגדרות.")));
                }
            });
        } else if (request == IMPORT) {
            worker.execute(() -> {
                try {
                    String imported = readSettings(getContentResolver().openInputStream(uri));
                    handler.post(() -> confirmImport(imported));
                } catch (IOException | SecurityException failure) {
                    handler.post(() -> toast(t("Could not read settings file.", "לא ניתן לקרוא את קובץ ההגדרות.")));
                }
            });
        }
    }

    private void confirmImport(String json) {
        if (isDestroyed() || isFinishing()) return;
        new AlertDialog.Builder(this).setTitle(t("Restore launcher settings?", "לשחזר את הגדרות מסך הבית?"))
                .setMessage(t("The selected backup will replace your current Nocturne layout.",
                        "הגיבוי שנבחר יחליף את הפריסה הנוכחית של Nocturne."))
                .setNegativeButton(t("Cancel", "ביטול"), null).setPositiveButton(t("OK", "אישור"), (dialog, which) -> {
                    try {
                        profile.importJson(json);
                        event("Restored a settings file");
                        render("transfer", "first:export");
                        toast(t("Settings restored.", "ההגדרות שוחזרו."));
                    } catch (org.json.JSONException invalid) {
                        event("Rejected an invalid settings file");
                        toast(t("This settings file is damaged or unsupported.", "קובץ ההגדרות פגום או שאינו נתמך."));
                    }
                }).show();
    }

    private void renderTroubleshoot() {
        heading(t("Troubleshooting", "פתרון בעיות"), "");
        action(safe() ? t("Exit safe mode", "יציאה ממצב בטוח") : t("Start safe mode", "הפעלת מצב בטוח"),
                "first:safe", () -> setSafeMode(!safe()));
        action(t("Refresh Jellyfin library", "רענון ספריית Jellyfin"), "troubleshoot:media", () -> {
            if (!jellyfin.configured()) {
                jellyfin.configure(this::refreshMedia);
            } else {
                refreshMedia();
                toast(t("Refreshing your library.", "מרענן את הספרייה."));
            }
        });
        action(t("Diagnostics", "אבחון"), "troubleshoot:diagnostics", () -> {
            String lastCrash = getSharedPreferences("nocturne_health", MODE_PRIVATE).getString("last_crash", "");
            String recent = String.join("\n", diagnostics);
            if (!lastCrash.isEmpty()) recent = t("Last crash type  ·  ", "סוג התקלה האחרונה  ·  ") + lastCrash + "\n" + recent;
            if (recent.isEmpty()) recent = t("No launcher events recorded this session.", "לא נרשמו אירועים בהפעלה זו.");
            alert(t("Launcher diagnostics", "אבחון מסך הבית"), recent);
        });
        note(t("Safe mode temporarily hides media rows and uses a simple app list.",
                "מצב בטוח מסתיר זמנית את שורות המדיה ומציג רשימת אפליקציות פשוטה."));
    }

    private static synchronized void installCrashProtection(Context context) {
        if (crashHandlerInstalled) return;
        crashHandlerInstalled = true;
        Thread.UncaughtExceptionHandler fallback = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                android.content.SharedPreferences health = context.getSharedPreferences("nocturne_health", Context.MODE_PRIVATE);
                long now = System.currentTimeMillis();
                long last = health.getLong("crash_time", 0);
                health.edit().putLong("crash_time", now).putString("last_crash", error.getClass().getSimpleName()).commit();
                if (last <= now && now - last <= 90_000) {
                    context.getSharedPreferences("nocturne_ui", Context.MODE_PRIVATE).edit()
                            .putBoolean("safe_mode", true).commit();
                }
            } finally {
                if (fallback != null) fallback.uncaughtException(thread, error);
                else android.os.Process.killProcess(android.os.Process.myPid());
            }
        });
    }

    private void setSafeMode(boolean value) {
        profile.setSafeMode(value);
        search = "";
        event(value ? "Entered safe mode" : "Exited safe mode");
        if (!value) refreshMedia();
        render("home", value ? "first:safe" : "nav:home");
    }

    private void scheduleAmbient() {
        handler.removeCallbacks(ambientTimer);
        if (!resumed || safe() || !"home".equals(page)) return;
        String delay = profile.get("ambient", "off");
        if (Arrays.asList("5", "15", "30").contains(delay)) {
            handler.postDelayed(ambientTimer, Integer.parseInt(delay) * 60_000L);
        }
    }

    private void showAmbient() {
        if (resumed) render("ambient", null);
    }

    private void renderAmbient() {
        FrameLayout canvas = new FrameLayout(this);
        canvas.setBackgroundColor(Color.BLACK);
        LinearLayout panel = vertical();
        panel.setGravity(Gravity.CENTER);
        clock = text("", 52, 0xff798aa2, false);
        clock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        panel.addView(clock);
        TextView exit = text(t("Press any key to return", "לחזרה יש ללחוץ על מקש כלשהו"), 13, 0xff68778c, false);
        panel.addView(exit);
        canvas.addView(panel, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        canvas.setLayoutDirection(rtl() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        canvas.setFocusableInTouchMode(true);
        setContentView(canvas);
        canvas.requestFocus();
        updateClock();
    }

    private void updateClock() {
        handler.removeCallbacks(clockUpdate);
        if (date != null) date.setText(dateString());
        if (heroArt != null) heroArt.updatePalette(heroArt.getWidth(), heroArt.getHeight());
        if (clock != null) {
            String format = profile.get("clockStyle", "device");
            if ("24".equals(format)) {
                clock.setText(new SimpleDateFormat("HH:mm", locale()).format(new Date()));
            } else if ("12".equals(format)) {
                clock.setText(new SimpleDateFormat("h:mm a", locale()).format(new Date()));
            } else {
                String pattern = android.text.format.DateFormat.is24HourFormat(this) ? "HH:mm" : "h:mm a";
                clock.setText(new SimpleDateFormat(pattern, locale()).format(new Date()));
            }
            if ("ambient".equals(page)) {
                View panel = (View) clock.getParent();
                long minute = System.currentTimeMillis() / 60_000;
                panel.setTranslationX(dp((minute % 7 - 3) * 27));
                panel.setTranslationY(dp((minute % 5 - 2) * 20));
            }
        }
        if (status != null && status.isAttachedToWindow()) status.setText(network());
        if (resumed) handler.postDelayed(clockUpdate, 60_000 - System.currentTimeMillis() % 60_000 + 100);
    }

    private String dateString() {
        switch (profile.get("date", "long")) {
            case "short": return new SimpleDateFormat(rtl() ? "d MMM" : "MMM d", locale()).format(new Date());
            case "numeric": return new SimpleDateFormat(rtl() ? "dd.MM.yyyy" : "yyyy-MM-dd", locale()).format(new Date());
            default: return new SimpleDateFormat(rtl() ? "EEEE, d MMMM" : "EEEE, MMMM d", locale()).format(new Date());
        }
    }

    private LinearLayout vertical() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout horizontal() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setBaselineAligned(false);
        return layout;
    }

    private TextView text(String label, int sp, int color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(label);
        text.setTextColor(color);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return text;
    }

    private GradientDrawable shape(int base, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(radius));
        background.setColor(base);
        return background;
    }

    private void focusable(View view, String id, int base, int radius, boolean scaling, Runnable onClick) {
        view.setFocusable(true);
        view.setClickable(true);
        view.setTag(id);
        if (view instanceof ViewGroup) ((ViewGroup) view).setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        StateListDrawable states = new StateListDrawable();
        int light = blend(base, accent(), .16f);
        GradientDrawable selected = shape(light, radius);
        selected.setStroke(dp(1.5f), accent());
        states.addState(new int[]{android.R.attr.state_focused}, selected);
        GradientDrawable surface = shape(base, radius);
        if (scaling && !lowEffects()) {
            surface.setColors(new int[]{blend(base, WHITE, .065f), base});
            surface.setOrientation(GradientDrawable.Orientation.TL_BR);
        }
        states.addState(new int[]{}, surface);
        view.setBackground(states);
        if (scaling) {
            GradientDrawable ring = shape(Color.TRANSPARENT, radius);
            ring.setStroke(dp(2), accent());
            StateListDrawable foreground = new StateListDrawable();
            foreground.addState(new int[]{android.R.attr.state_focused}, ring);
            foreground.addState(new int[]{}, shape(Color.TRANSPARENT, radius));
            view.setForeground(foreground);
        }
        view.setOnClickListener(v -> onClick.run());
        view.setOnFocusChangeListener((v, focused) -> {
            if (focused && "home".equals(page)) homeFocus = id;
            if (!scaling) return;
            int duration = animationMs();
            float size = focused && duration > 0 ? 1.033f : 1f;
            v.animate().cancel();
            if (duration == 0) {
                v.setScaleX(size);
                v.setScaleY(size);
            } else {
                v.animate().scaleX(size).scaleY(size).setDuration(duration).start();
            }
            v.setTranslationZ(focused ? dp(2) : 0);
        });
        focusTargets.put(id, view);
    }

    private int blend(int base, int with, float weight) {
        return Color.rgb((int) (Color.red(base) * (1f - weight) + Color.red(with) * weight),
                (int) (Color.green(base) * (1f - weight) + Color.green(with) * weight),
                (int) (Color.blue(base) * (1f - weight) + Color.blue(with) * weight));
    }

    private void event(String message) {
        if (diagnostics.size() >= 16) diagnostics.remove(0);
        diagnostics.add(message);
        Log.i(TAG, message);
    }

    private void handleUpdateIntent(Intent intent) {
        if (intent != null && intent.getBooleanExtra(Updates.OPEN_UPDATES, false)) {
            intent.removeExtra(Updates.OPEN_UPDATES);
            handler.post(() -> {
                if (!isFinishing() && !isDestroyed()) updates.show();
            });
        }
    }

    private boolean start(Intent intent) {
        try {
            startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException error) {
            event("An Android activity was unavailable");
            toast(t("This action is unavailable on this device.", "פעולה זו אינה זמינה במכשיר."));
            return false;
        }
    }

    private void toast(String text) {
        if (!isDestroyed()) Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    private void alert(String title, String message) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(message)
                .setPositiveButton(t("OK", "אישור"), null).show();
    }

    private void menu(String title, List<String> labels, List<Runnable> actions) {
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(title).setItems(labels.toArray(new String[0]),
                (window, index) -> actions.get(index).run()).setNegativeButton(t("Cancel", "ביטול"), null).create();
        dialog.setOnShowListener(window -> {
            dialog.getWindow().getDecorView().setLayoutDirection(rtl() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
            dialog.getListView().setSelector(shape(blend(0xff22334b, accent(), .23f), 6));
        });
        dialog.show();
    }
}
