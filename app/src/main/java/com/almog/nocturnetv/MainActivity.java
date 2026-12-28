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
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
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
import org.json.JSONObject;

public final class MainActivity extends Activity {
    private static final String TAG = "Nocturne";
    private static final String PROJECTIVY = "com.spocky.projengmenu";
    private static final String PROJECTIVY_HOME = PROJECTIVY + ".ui.home.MainActivity";
    private static final String AERIAL = "com.neilturner.aerialviews";
    private static final String[] HOME_ROWS = {"favorites", "apps", "resume", "next", "movies", "shows", "recent"};
    private static final String[] QUICK_KEYS = ControlTiles.ALL.toArray(new String[0]);
    private static final String[] QUICK_ACTIONS = {Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_BLUETOOTH_SETTINGS,
            Settings.ACTION_DISPLAY_SETTINGS, Settings.ACTION_SOUND_SETTINGS, null, Settings.ACTION_SETTINGS,
            Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS, Settings.ACTION_DREAM_SETTINGS, null};
    private static final int EXPORT = 120;
    private static final int IMPORT = 121;
    private static final int HOME_ROLE = 122;
    private static final int LUCENT_WALLPAPER = 123;
    private static final int IMPORT_CLIP = 872;
    private static final int IMPORT_PHOTOS=873, EXPORT_PHOTO=874;
    private String photoScope, photoSelection;
    private android.graphics.Bitmap collectionImage;
    private String collectionKey, requestedImage;
    private long imageGeneration;
    private String clipScope;
    private boolean videoMemoryPressure;
    private View movingWallpaper;
    private static final int BACKGROUND = 0xff080b13;
    private static final int WHITE = 0xfff1f6fc;
    private static final int SUBTLE = 0xffa9b9cd;
    private static final int[] TILE_COLORS = {0xff172c43, 0xff262e4e, 0xff243841, 0xff3a293f, 0xff2d384e};

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final ExecutorService healthWorker = Executors.newSingleThreadExecutor();
    private final Map<String, App> apps = new LinkedHashMap<>();
    private final Map<String, View> focusTargets = new LinkedHashMap<>();
    private final Map<String, Jellyfin.Item> focusMedia = new HashMap<>();
    private final Map<String, App> focusApps = new HashMap<>();
    private final List<String> diagnostics = new ArrayList<>();
    private final Runnable clockUpdate = this::updateClock;
    private AmbientScene ambientScene;
    private final Runnable ambientTimer=this::onAmbientIdle;
    private void onAmbientIdle() {
        if (!resumed || curtain || safe() || !"home".equals(page)) return;
        if (editingHome || editingColors || phone!=null || phonePreview!=null || !hasWindowFocus()) {
            scheduleAmbient(); return;
        }
        showAmbient();
    }
    private Profile profile;
    private ProfileShield profileShield;
    private NotificationJournal noticeHistory;
    private boolean phoneKey;
    private boolean curtain;
    private String startingScope;
    private PhoneLink phone;
    private AlertDialog pairingDialog;
    private HomeLayouts.Layout phonePreview;
    private HomeLayouts.Layout layoutPreview;
    private String phoneRevision;
    private boolean phoneClosing;
    private AlertDialog pendingPhoneLaunch;
    private android.graphics.Bitmap uploadedPhoto;
    private boolean loadingPhoto;
    private Jellyfin jellyfin;
    private Updates updates;
    private Jellyfin.Feed feed;
    private LinearLayout body;
    private TextView clock;
    private TextView lucentClockDate;
    private String calendarReturnPage = "home";
    private List<GoogleAgenda.Event> homeAgenda;
    private long agendaChecked;
    private boolean agendaBusy;
    private static final int READ_AGENDA = 124;
    private TextView date;
    private TextView status;
    private HomeLayouts compositions;
    private LocalSuggestions recommendations;
    private LucentThemes themes;
    private static final int IMPORT_THEME = 125, EXPORT_THEME=875;
    private String themeDocumentScope,themeExportName,portableScope;
    private LucentPalette palette;
    private MediaSessions paletteSessions;
    private final Runnable refreshPalette=this::refreshAlbumPalette;
    private boolean editingColors;
    private static final int IMPORT_SPACE = 762, EXPORT_SPACE = 763, IMPORT_EXTENSION = 764;
    private static final int IMPORT_APP_ART = 126;
    private String artworkTarget;
    private final LucentSounds sounds = new LucentSounds();
    private HomeLayouts.Layout composition;
    private HomeLayouts.Layout scheduledComposition;
    private String appliedSchedule = "";
    private boolean manualScheduleOverride;
    private HomeLayouts.Layout homeDraft;
    private final java.util.ArrayDeque<HomeLayouts.Layout> homeUndo = new java.util.ArrayDeque<>();
    private final java.util.ArrayDeque<HomeLayouts.Layout> homeRedo = new java.util.ArrayDeque<>();
    private boolean editingHome;
    private String activeWallpaperKey;
    private WidgetBoard widgetBoard;
    private String movingWidget;
    private HomeLayouts.Layout beforeMove;
    private TextView editHint;
    private int dockPage;
    private LinearLayout homeShell;
    private boolean isMovingDock;
    private String editedLayout;
    private static final int IMPORT_FOLDER_ART = 761;
    private final android.util.LruCache<String, android.graphics.Bitmap> folderArtwork = new android.util.LruCache<>(5);
    private Aurora heroArt;
    private FocusBackdrop backdrop;
    private ScrollView pageScroll;
    private EclipseSky eclipseSky;
    private boolean lucentExpanded;
    private String lucentSettingsGroup = "appearance";
    private String lucentCategory;
    private FrameLayout lucentWallpaper;
    private boolean lucentLight;
    private android.graphics.Bitmap luminanceTexture;
    private boolean luminanceLight;
    private View lucentShade;
    private android.graphics.Bitmap lucentTexture;
    private int lucentTextureId;
    private LucentRail lucentNavigation;
    private LucentRail lucentDock;
    private View lucentPhoto;
    private AppsDrawer appsDrawer;
    private final List<String> drawerDock = new ArrayList<>();
    private String drawerOrigin, drawerFocus;
    private boolean drawerAllowed, drawerFolders, drawerRefreshPending;
    private ZenithField zenithField;
    private View zenithStage;
    private TextView zenithTitle;
    private TextView zenithPosition;
    private List<App> zenithApps;
    private boolean zenithEntered;
    private TextView eclipseTitle;
    private TextView focusedTitle;
    private Jellyfin.Item featuredItem;
    private Jellyfin.Item previewItem;
    private android.graphics.Bitmap localWallpaper;
    private boolean localWallpaperRequested;
    private String page = "home";
    private String homeFocus = "nav:home";
    private String search = "";
    private List<Jellyfin.Item> libraryResults;
    private int searchGeneration;
    private boolean searchingLibrary;
    private String previewPreset;
    private boolean resumed;
    private boolean appsLoaded;
    private boolean firstDockFocus = true;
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
        final String originalLabel;
        String label;
        final ComponentName component;
        final Drawable icon;
        final Drawable banner;
        final int category;
        boolean system;
        long installed;

        App(String id, String label, ComponentName component, Drawable icon, Drawable banner, int category) {
            this.id = id;
            this.originalLabel=this.label = label;
            this.component = component;
            this.icon = icon;
            this.banner = banner;
            this.category = category;
        }
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        GalleryBackupCenter.start(this);
        startingScope = LocalProfiles.suffix(this);
        curtain = ProfileShield.required(this,startingScope);
        if (curtain) {
            String locale=getResources().getConfiguration().getLocales().get(0).getLanguage();
            Object language=getSharedPreferences("lucent_privacy",0).getAll().get("he"+startingScope);
            boolean he=language instanceof Boolean ? (Boolean)language : "he".equals(locale) || "iw".equals(locale);
            profileShield=new ProfileShield(this,he,worker,d->d.getWindow().getDecorView()
                    .setLayoutDirection(he?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR));
            profileShield.show();
            return;
        }
        profile = new Profile(this);
        noticeHistory=new NotificationJournal(this);
        LucentNotificationAccess.observe(this,noticeHistory,profile);
        profileShield = new ProfileShield(this,rtl(),worker,this::styleLucentDialog);
        if (state != null && !startingScope.equals(state.getString("profileScope"))) state = null;
        if (state != null) { profileDocumentScope = state.getString("profileDocumentScope"); galleryDocumentScope=state.getString("galleryDocumentScope"); clipScope=state.getString("clipScope"); photoScope=state.getString("photoScope"); photoSelection=state.getString("photoSelection"); themeDocumentScope=state.getString("themeDocumentScope"); themeExportName=state.getString("themeExportName"); portableScope=state.getString("portableScope"); }
        routines = new RoutineEngine(getApplicationContext());
        RecoveryStore recovery = new RecoveryStore(getApplicationContext());
        worker.execute(() -> {
            try { recovery.save("daily"); }
            catch (Exception invalid) { /* Leave unreadable history intact for recovery. */ }
        });
        compositions = new HomeLayouts(this);
        recommendations = new LocalSuggestions(this);
        themes = new LucentThemes(this);
        composition = compositions.active();
        refreshCompositionSchedule();
        installCrashProtection(getApplicationContext());
        jellyfin = new Jellyfin(this, this::usesHebrew, this::styleLucentDialog);
        updates = new Updates(this, this::usesHebrew);
        if (state != null) {
            firstDockFocus = false;
            homeFocus = state.getString("focus", "nav:home");
            search = state.getString("search", "");
            artworkTarget = state.getString("artworkTarget");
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
        if (profile.readOnly()) {
            toast(t("Settings are read-only. See Recovery Center.", "ההגדרות זמינות לקריאה בלבד. לפרטים, פתחו את מרכז השחזור."));
        } else if (profile.recovered()) {
            event("Restored settings from the last readable backup");
            toast(t("Settings recovered", "ההגדרות שוחזרו"));
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (curtain || !startingScope.equals(LocalProfiles.suffix(this))) return;
        state.putString("profileScope",startingScope);
        state.putString("focus", homeFocus);
        state.putString("search", search);
        state.putString("artworkTarget", artworkTarget);
        state.putString("profileDocumentScope",profileDocumentScope);
        state.putString("galleryDocumentScope",galleryDocumentScope);
        state.putString("clipScope",clipScope);
        state.putString("photoScope",photoScope);
        state.putString("photoSelection",photoSelection);
        state.putString("themeDocumentScope",themeDocumentScope);
        state.putString("themeExportName",themeExportName);
        state.putString("portableScope",portableScope);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (curtain) { profileShield.back(); return; }
        handleUpdateIntent(intent);
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            if (isLucent() && lucentExpanded) {
                closeAppsDrawer();
            } else if (!"home".equals(page)) render("home", homeFocus);
            if (zenithStage != null && animationMs() > 0) {
                zenithStage.animate().cancel();
                zenithStage.setAlpha(.88f);
                zenithStage.animate().alpha(1f).setDuration(motionDuration(170)).start();
            }
            scheduleAmbient();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (curtain) return;
        resumed = true;
        syncAlbumPalette();
        if (returnedPackage != null) returnDeadline = SystemClock.elapsedRealtime() + 8000;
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
        if ("launcher".equals(page) || "calendar".equals(page)) render(page, currentFocus());
        if ("home".equals(page)) refreshHomeAgenda();
    }

    @Override protected void onPause() {
        resumed = false;
        syncAlbumPalette();
        if (profileShield!=null) profileShield.pause();
        returnedPackage = SystemClock.elapsedRealtime() - launchedAt < 10000 ? launchedPackage : null;
        launchedPackage = null;
        handler.removeCallbacks(routineCheck);
        if (phone != null) phone.close();
        sounds.release();
        handler.removeCallbacks(clockUpdate);
        handler.removeCallbacks(ambientTimer);
        super.onPause();
    }

    @Override protected void onDestroy() {
        LucentNotificationAccess.stopObserving(noticeHistory);
        if (profileShield!=null) profileShield.destroy();
        if (galleryRecovery!=null) galleryRecovery.dispose();
        if (phone != null) phone.close();
        sounds.release();
        if (!curtain) unregisterReceiver(packageReceiver);
        handler.removeCallbacksAndMessages(null);
        worker.shutdownNow();
        healthWorker.shutdownNow();
        if (jellyfin != null) jellyfin.close();
        if (updates != null) updates.close();
        super.onDestroy();
    }

    @Override public void onUserInteraction() {
        super.onUserInteraction();
        if (curtain) return;
        firstDockFocus = false;
        scheduleAmbient();
    }

    @Override public void onBackPressed() {
        if (curtain) { profileShield.back(); return; }
        if (editingHome) {
            if (beforeMove != null) { endMove(false); return; }
            finishHomeEdit(false);
            return;
        }
        if (previewPreset != null) {
            previewPreset = null;
            if (isLucent() && !safe()) {
                lucentSettingsGroup = "home";
                render("settings", "settings:layout");
            } else render("appearance", "appearance:preset");
            return;
        }
        if (Arrays.asList("launcher", "dashboard", "troubleshoot", "layout", "appearance", "categories", "transfer").contains(page)) {
            render("settings", "settings:" + page);
        } else if ("calendar".equals(page)) {
            boolean settings = "settings".equals(calendarReturnPage);
            render(calendarReturnPage, settings ? "settings:calendar" : "nav:clock");
        } else if (!"home".equals(page)) {
            render("home", homeFocus);
        } else if (!search.isEmpty()) {
            search = "";
            render("home", "nav:search");
        } else if (isLucent() && lucentExpanded) {
            backFromDrawer();
        } else if (!"nav:home".equals(currentFocus())) {
            requestFocus("nav:home");
        } else if (!isDefaultHome()) {
            super.onBackPressed();
        }
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (curtain) return super.dispatchKeyEvent(event);
        if (phoneClosing && event.getKeyCode() >= KeyEvent.KEYCODE_DPAD_UP
                && event.getKeyCode() <= KeyEvent.KEYCODE_DPAD_CENTER) return true;
        if ("ambient".equals(page) && event.getAction() == KeyEvent.ACTION_DOWN) {
            render("home", homeFocus);
            return true;
        }
        if (phonePreview != null && event.getAction() == KeyEvent.ACTION_DOWN && event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
            phonePreview = null;
            profile.preview(null);
            render("home",null);
            return true;
        }
        if (editingHome && beforeMove != null && handleMoveKey(event)) return true;
        if (event.getKeyCode() == KeyEvent.KEYCODE_MENU && event.getAction() == KeyEvent.ACTION_UP) {
            View focused = getCurrentFocus();
            if (focused != null && focused.isLongClickable()) return focused.performLongClick();
        }
        View prior = getCurrentFocus();
        boolean handled = event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0
                && event.getKeyCode() == KeyEvent.KEYCODE_DPAD_DOWN && openDrawerFrom(prior)
                || super.dispatchKeyEvent(event);
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getKeyCode() >= KeyEvent.KEYCODE_DPAD_UP
                && event.getKeyCode() <= KeyEvent.KEYCODE_DPAD_RIGHT && prior != getCurrentFocus()
                && resumed && isLucent() && !safe()) sounds.navigation(profile);
        return handled;
    }

    private void scanApps() {
        int generation = ++packageGeneration;
        PackDesign design=PackDesign.selected(profile);
        String scope=LocalSpaces.suffix(this);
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
                    Drawable banner;
                    try {
                        banner = Intent.CATEGORY_LEANBACK_LAUNCHER.equals(category)
                                ? info.activityInfo.loadBanner(manager) : null;
                    } catch (RuntimeException unavailable) {
                        banner = null;
                    }
                    android.graphics.Bitmap custom = LocalArtwork.customApp(this, id);
                    if (custom == null) custom = LocalArtwork.load(this, id + ".jpg", 320);
                    if (custom != null) banner = new android.graphics.drawable.BitmapDrawable(getResources(), custom);
                    if (design!=null) {
                        String alias=PhoneDraft.cleanName(profile.get("appName."+id,""));
                        String title=alias.isEmpty()?label:alias;
                        if (design.banners && custom==null)
                            banner=PackArt.draw(getResources(),design,id,title,icon,true);
                        if (design.icons) icon=PackArt.draw(getResources(),design,id,title,icon,false);
                    }
                    int appCategory = info.activityInfo.applicationInfo == null ? -1 : info.activityInfo.applicationInfo.category;
                    App found = new App(id, label, new ComponentName(id, info.activityInfo.name), icon, banner, appCategory);
                    found.system = info.activityInfo.applicationInfo != null && (info.activityInfo.applicationInfo.flags &
                            (android.content.pm.ApplicationInfo.FLAG_SYSTEM | android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0;
                    try { found.installed=manager.getPackageInfo(id,0).firstInstallTime; }
                    catch (PackageManager.NameNotFoundException | SecurityException unavailable) { found.installed=0; }
                    discovered.add(found);
                }
            }
            Collator collator = Collator.getInstance(locale());
            discovered.sort((left, right) -> collator.compare(left.label, right.label));
            handler.post(() -> {
                if (isDestroyed() || generation != packageGeneration || !scope.equals(LocalSpaces.suffix(this))) return;
                java.util.Set<String> previous = new java.util.HashSet<>(apps.keySet());
                apps.clear();
                for (App app : discovered) apps.put(app.id, app);
                refreshAppNames();
                if (isLucent() && !safe() && profile.enabled("lucentAutoFolder", false)) autoGroupNewApps(discovered, previous);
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
                if ("home".equals(page)) {
                    String selected = currentFocus();
                    if (firstDockFocus && isLucent() && !editingHome && !lucentExpanded && search.isEmpty()) selected = null;
                    firstDockFocus = false;
                    render("home", selected);
                }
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
            if (!editingHome && "home".equals(page) && (!(isLucent() || "eclipse".equals(preset()) || "zenith".equals(preset()))
                    || hasMediaWidgets() || profile.enabled(isLucent() ? "lucentMedia" : "eclipseMedia", false) || !search.isEmpty())) render("home", currentFocus());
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
    private String preset() {
        return previewPreset == null ? profile.get("preset", "lucent") : previewPreset;
    }

    private boolean lowEffects() {
        return safe() || profile.enabled("performance", false)
                || "performance".equals(profile.get("motionProfile", "balanced"));
    }
    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private int accent() { return palette==null?baseAccent():palette.accent; }
    private void focusStroke(GradientDrawable shape,float width,int color) {
        if (palette!=null && palette.customFocus) shape.setStroke(Math.max(1,dp(palette.stroke)),palette.focus);
        else shape.setStroke(Math.max(1,dp(width)),color);
    }

    private void syncAlbumPalette() {
        boolean use=resumed && !curtain && profile!=null && isLucent() && !safe()
                && "home".equals(page) && "album".equals(profile.get("accentMode","base"))
                && !profile.enabled("lucentIslandPrivacy",false) && LucentNotificationAccess.isAuthorized(this);
        if (use && paletteSessions==null) {
            paletteSessions=new MediaSessions(this,()->{
                handler.removeCallbacks(refreshPalette); handler.postDelayed(refreshPalette,200);
            });
            paletteSessions.start();
        } else if (!use && paletteSessions!=null) {
            paletteSessions.stop(); paletteSessions=null;
            handler.removeCallbacks(refreshPalette);
        }
    }

    private void refreshAlbumPalette() {
        if (resumed && !isDestroyed() && paletteSessions!=null && "home".equals(page) && !curtain && !editingHome)
            render(page,currentFocus());
    }

    private static int minuteNow() { return java.time.LocalTime.now().toSecondOfDay()/60; }

    private boolean useThemeSchedule() {
        return ("home".equals(page) || "ambient".equals(page)) && !safe() && !editingHome
                && !editingColors && phonePreview==null && phone==null;
    }

    private int baseAccent() {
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
        return LucentMotion.cadence(lowEffects() || !profile.enabled("focus", true)
                || profile.enabled("reduceMotion", false) || !android.animation.ValueAnimator.areAnimatorsEnabled(),
                profile.get("motion", "standard"));
    }

    private int motionDuration(int standard) {
        return LucentMotion.duration(standard, animationMs());
    }

    private void render(String target, String focus) {
        // An asynchronous feed or package refresh must never turn the user's Save into an app launch.
        if ("home".equals(target) && lucentExpanded && appsDrawer != null && appsDrawer.arranging()
                && !editingHome && !curtain && !safe()) {
            drawerRefreshPending = true;
            return;
        }
        drawerRefreshPending = false;
        int scrollPosition = "home".equals(target) && target.equals(page) && pageScroll != null
                && !"lucent:folder-filter".equals(focus)
                ? pageScroll.getScrollY() : 0;
        page = target;
        ambientScene=null;
        palette=null;
        profile.scheduleAppearance(useThemeSchedule(),minuteNow());
        syncAlbumPalette();
        clock = null;
        lucentClockDate = null;
        date = null;
        status = null;
        heroArt = null;
        backdrop = null;
        focusedTitle = null;
        featuredItem = null;
        previewItem = null;
        focusMedia.clear();
        focusApps.clear();
        eclipseSky = null;
        eclipseTitle = null;
        zenithField = null;
        zenithStage = null;
        lucentWallpaper = null;
        widgetBoard = null;
        homeShell = null;
        appsDrawer = null;
        drawerAllowed = false;
        editHint = null;
        lucentLight = false;
        lucentShade = null;
        lucentNavigation = null;
        lucentDock = null;
        lucentPhoto = null;
        movingWallpaper = null;
        zenithTitle = null;
        zenithPosition = null;
        zenithApps = null;
        focusTargets.clear();

        if ("ambient".equals(target)) {
            renderAmbient();
            return;
        }

        LinearLayout root = vertical();
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(BACKGROUND);
        if (isLucent() && !safe()) {
            installLucentWallpaper(frame);
            android.graphics.Bitmap source="album".equals(profile.get("accentMode","base"))
                    ? paletteSessions==null?null:AlbumBackdrop.current(paletteSessions.controller()) : wallpaperSample(activeWallpaperKey);
            palette=new LucentPalette(profile,baseAccent(),lucentLight,source);
        } else if ("home".equals(target) && search.isEmpty() && "zenith".equals(preset()) && !safe()) {
            frame.setBackgroundColor(0xff12110e);
            String wallpaper = isLucent() && !safe() ? effectiveLucentWallpaper() : profile.get("wallpaper", "aurora");
            if ("local".equals(wallpaper)) showLocalWallpaper(frame);
            else if (!"solid".equals(wallpaper)) {
                zenithField = new ZenithField(this, zenithLight(null));
                zenithField.setLayoutDirection(rtl() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
                frame.addView(zenithField, new FrameLayout.LayoutParams(-1, -1));
            }
        } else if ("home".equals(target) && search.isEmpty() && "eclipse".equals(preset()) && !safe()) {
            String wallpaper = isLucent() && !safe() ? effectiveLucentWallpaper() : profile.get("wallpaper", "aurora");
            if ("local".equals(wallpaper)) showLocalWallpaper(frame);
            else if (!"solid".equals(wallpaper)) {
                eclipseSky = new EclipseSky(this, eclipseLight(null));
                eclipseSky.setLayoutDirection(rtl() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
                frame.addView(eclipseSky, new FrameLayout.LayoutParams(-1, -1));
            }
        } else if ("home".equals(target) && search.isEmpty() && !lowEffects()
                && !"classic".equals(preset()) && !"solid".equals(profile.get("wallpaper", "aurora"))) {
            String wallpaper = isLucent() && !safe() ? effectiveLucentWallpaper() : profile.get("wallpaper", "aurora");
            heroArt = new Aurora(this, wallpaper);
            frame.addView(heroArt, new FrameLayout.LayoutParams(-1, -1));
            if ("local".equals(wallpaper)) showLocalWallpaper(frame);
            if (!"local".equals(wallpaper) && !"minimal".equals(preset()) && profile.enabled("dynamicArtwork", true)) {
                int dimming = dimmingLevel();
                backdrop = new FocusBackdrop(this, handler, dimming);
                frame.addView(backdrop, new FrameLayout.LayoutParams(-1, -1));
            } else {
                View shade = new View(this);
                shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{0x4c080b13, 0xec080b13}));
                frame.addView(shade, new FrameLayout.LayoutParams(-1, -1));
            }
        }
        root.setLayoutDirection(rtl() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        LinearLayout navigation = navBar();
        HomeLayouts.Layout activeHome = "home".equals(target) && isLucent() && !safe() ? currentComposition() : null;
        boolean bottomNavigation = activeHome != null && activeHome.navigationBottom;
        if (!bottomNavigation) root.addView(navigation);
        ScrollView scroll = new ScrollView(this);
        pageScroll = scroll;
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setPadding(dp(38), dp(4), dp(38), dp(24));
        body = vertical();
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        if (bottomNavigation) root.addView(navigation);
        if ("home".equals(target) && isLucent() && !safe() && search.isEmpty() && previewPreset == null) {
            homeShell = root;
            scroll.setPadding(dp(38), dp(4), dp(38), 0);
            scroll.setClipToPadding(true);
        }
        frame.addView(root, new FrameLayout.LayoutParams(-1, -1));
        setContentView(frame);

        if (isLucent() && !safe() && Arrays.asList("launcher", "appearance", "layout",
                "categories", "dashboard", "transfer", "troubleshoot").contains(target)) {
            LinearLayout surface = vertical();
            surface.setPaddingRelative(dp(23), dp(16), dp(23), dp(23));
            surface.setBackground(lucentGlass(surface, 24, true));
            body.addView(surface, new LinearLayout.LayoutParams(-1, -2));
            body = surface;
        }
        switch (target) {
            case "home": renderHome(); break;
            case "quick": renderQuick(); break;
            case "search": renderSearch(); break;
            case "calendar": renderCalendar(); break;
            case "playing": renderNowPlaying(); break;
            case "notifications": renderNotifications(); break;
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
                || ("home".equals(target) && "nav:home".equals(focus))
                ? ("home".equals(target) ? firstHomeFocus() : firstContentFocus()) : focus;
        root.post(() -> {
            if (root.isAttachedToWindow() && target.equals(page) && !isFinishing()) {
                if ("home".equals(target) && lucentExpanded && drawerAllowed) {
                    String goal = focus != null && (focus.startsWith("app:apps:") || focus.startsWith("library:")
                            || "lucent:folder-filter".equals(focus)) ? focus : drawerFocus;
                    showAppsDrawer(goal, false);
                } else {
                    if ("home".equals(target) && !drawerAllowed && search.isEmpty()) lucentExpanded = false;
                    requestFocus(initial);
                }
                if (scrollPosition > 0 && homeShell == null) scroll.scrollTo(0, scrollPosition);
            }
        });
        updateClock();
        scheduleAmbient();
    }

    private void showLocalWallpaper(FrameLayout frame) {
        ImageView image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        frame.addView(image, new FrameLayout.LayoutParams(-1, -1));
        if (localWallpaper != null) {
            image.setImageBitmap(localWallpaper);
            if (isLucent() && !safe()) image.setColorFilter(wallpaperColorFilter("local"));
        } else if (!localWallpaperRequested) {
            localWallpaperRequested = true;
            worker.execute(() -> {
                android.graphics.Bitmap wallpaper = LocalArtwork.wallpaper(this);
                handler.post(() -> {
                    localWallpaper = wallpaper;
                    if (wallpaper != null && !isDestroyed() && ("home".equals(page) || isLucent())
                            && "local".equals(profile.get("wallpaper", "aurora"))) {
                        render(page, currentFocus());
                    }
                });
            });
        }
    }

    private String firstHomeFocus() {
        if (isLucent() && !safe() && search.isEmpty()) {
            return focusTargets.keySet().stream().filter(id -> id.startsWith("app:lucent:"))
                    .findFirst().orElse("nav:home");
        }
        return focusTargets.keySet().stream()
                .filter(id -> id.startsWith("app:") || id.startsWith("media:"))
                .findFirst().orElse("nav:home");
    }

    private String firstContentFocus() {
        if ("settings".equals(page) && isLucent() && !safe()) {
            return "first:lucent-settings-" + lucentSettingsGroup;
        }
        return focusTargets.keySet().stream().filter(key -> key.startsWith("first:"))
                .findFirst().orElse("nav:settings");
    }

    private String currentFocus() {
        View focused = getCurrentFocus();
        return focused != null && focused.getTag() instanceof String ? (String) focused.getTag() : null;
    }

    private void requestFocus(String focus) {
        if ("playing".equals(page)) {
            View play = body.findViewWithTag("toggle");
            if (play != null) { play.requestFocus(); return; }
        }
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
        if(isLucent() && !safe() && profile.enabled("lucentGreeting",false)){
            String[] greetings={t("Good morning","בוקר טוב"),t("Good afternoon","צהריים טובים"),t("Good evening","ערב טוב"),t("Good night","לילה טוב")};
            String owner=LocalProfiles.current(this);
            TextView greeting=text(greetings[period()]+("Home".equals(owner)?"":", "+owner),14,WHITE,true);
            greeting.setSingleLine(true);greeting.setEllipsize(android.text.TextUtils.TruncateAt.END);
            bar.addView(greeting,new LinearLayout.LayoutParams(dp(125),-2));
        }else if (!isLucent() || safe() || profile.enabled("lucentBrand", false)) bar.addView(brand);
        else bar.addView(new View(this), new LinearLayout.LayoutParams(dp(125), 1));

        bar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        LinearLayout navigation = isLucent() && !safe() ? horizontal() : bar;
        if (navigation != bar) {
            navigation.setPadding(dp(4), dp(3), dp(8), dp(3));
            lucentNavigation = new LucentRail(this, false, lucentLight);
            lucentNavigation.setBackground(lucentGlass(lucentNavigation, 29, false, lucentTextColor(WHITE)));
            lucentNavigation.addView(navigation, new FrameLayout.LayoutParams(-2, -2));
            bar.addView(lucentNavigation);
        }
        addNav(navigation, "home", t("Home", "בית"), () -> render("home", "nav:home"));
        addNav(navigation, "search", t("Search", "חיפוש"), () -> render("search", null));
        addNav(navigation, "quick", t("Quick controls", "בקרה מהירה"), this::showControlCenter);
        addNav(navigation, "settings", t("Settings", "הגדרות"), () -> render("settings", null));
        bar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));

        status = text("", 11, SUBTLE, true);
        status.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        status.setSingleLine(true);
        if (isLucent() && !safe()) status.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END);
        boolean showStatus = profile.enabled("status", true);
        if (isLucent() && !safe() && "home".equals(page) && profile.enabled("clock", true)) {
            LinearLayout indicators = vertical();
            indicators.setPaddingRelative(dp(13), dp(6), dp(13), dp(6));
            indicators.setGravity(Gravity.CENTER_VERTICAL);
            clock = text("", 27, WHITE, false);
            clock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            clock.setLetterSpacing(-.035f);
            clock.setFontFeatureSettings("tnum");
            clock.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            clock.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END);
            clock.setTextDirection(View.TEXT_DIRECTION_LTR);
            clock.setSingleLine(true);
            clock.setIncludeFontPadding(false);
            lucentClockDate = text("", 11, 0xffdce7f5, true);
            lucentClockDate.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END);
            lucentClockDate.setSingleLine(true);
            lucentClockDate.setEllipsize(TextUtils.TruncateAt.END);
            indicators.addView(clock, new LinearLayout.LayoutParams(-1, -2));
            indicators.addView(lucentClockDate, new LinearLayout.LayoutParams(-1, -2));
            if (showStatus) indicators.addView(status, new LinearLayout.LayoutParams(-1, -2));
            indicators.setContentDescription(t("Clock and calendar", "שעון ויומן"));
            focusable(indicators, "nav:clock", 0xff162c42, 19, false, () -> {
                if (editingHome) changeHomeDraft(() -> homeDraft.clockStart = !homeDraft.clockStart, "nav:clock");
                else openCalendar("home");
            });
            StateListDrawable clockSurface = new StateListDrawable();
            clockSurface.addState(new int[]{android.R.attr.state_focused}, shape(lucentLight ? 0xffe4edf1 : 0xff34485a, 19));
            int clockForeground = (showStatus ? status : lucentClockDate).getCurrentTextColor();
            clockSurface.addState(new int[]{}, profile.enabled("lucentClockFrame", false)
                    ? lucentGlass(indicators, 19, false, clockForeground)
                    : LucentGlass.contrastBacking(wallpaperSample(activeWallpaperKey), indicators,
                            lucentWallpaper, dp(19), lucentLight, clockForeground));
            indicators.setBackground(clockSurface);
            HomeLayouts.Layout active = currentComposition();
            if (active != null && active.clockStart) {
                bar.removeViewAt(0);
                bar.addView(new View(this), new LinearLayout.LayoutParams(dp(125), 1));
                bar.addView(indicators, 0, new LinearLayout.LayoutParams(dp(147), -2));
            } else bar.addView(indicators, new LinearLayout.LayoutParams(dp(147), -2));
        } else if (showStatus) {
            bar.addView(status, new LinearLayout.LayoutParams(dp(122), -2));
        }
        if (isLucent() && !safe() && "home".equals(page) && !editingHome
                && profile.enabled("lucentIsland",false) && phonePreview == null) {
            HomeLayouts.Layout selected = currentComposition();
            int index = profile.enabled("clock", true) && selected != null && selected.clockStart
                    ? bar.getChildCount()-1 : 0;
            bar.removeViewAt(index);
            LucentIsland island = new LucentIsland(this,profile,rtl(),lucentLight,accent(),
                    this::musicStage, () -> render("notifications",null));
            bar.addView(island,index,new LinearLayout.LayoutParams(dp(152),dp(38)));
        }
        return bar;
    }

    private void addNav(LinearLayout row, String id, String label, Runnable click) {
        boolean zenith = "zenith".equals(preset());
        int color = zenith ? id.equals(page) ? 0xffe5c792 : 0xffe9deca : id.equals(page) ? accent() : WHITE;
        TextView button = text(label, 13, color, true);
        button.setGravity(Gravity.CENTER);
        button.setSingleLine(true);
        button.setPadding(dp(13), 0, dp(13), 0);
        focusable(button, "nav:" + id, id.equals(page) ? 0xff20283b : 0xff0d121d, 20, false, editingHome ? () -> changeHomeDraft(
                () -> homeDraft.navigationBottom = !homeDraft.navigationBottom, "nav:" + id) : click);
        if (zenith) {
            StateListDrawable navState = new StateListDrawable();
            navState.addState(new int[]{android.R.attr.state_focused}, shape(0xff534934, 3));
            navState.addState(new int[]{}, shape(id.equals(page) ? 0x402e271a : Color.TRANSPARENT, 3));
            button.setBackground(navState);
        }
        if (isLucent() && !safe()) {
            button.setBackgroundColor(Color.TRANSPARENT);
            button.setTextColor(lucentTextColor(WHITE));
            int iconId;
            switch (id) {
                case "search": iconId = R.drawable.lucent_nav_search; break;
                case "quick": iconId = R.drawable.lucent_nav_quick; break;
                case "settings": iconId = R.drawable.lucent_nav_settings; break;
                default: iconId = R.drawable.lucent_nav_home;
            }
            Drawable icon = getDrawable(iconId);
            icon.setBounds(0, 0, dp(15), dp(15));
            icon.setTint(lucentTextColor(WHITE));
            button.setCompoundDrawablesRelative(icon, null, null, null);
            button.setCompoundDrawablePadding(dp(6));
            LucentRail rail = lucentNavigation;
            if (rail != null) {
                if (id.equals(page) || ("home".equals(id) && !Arrays.asList("search", "settings", "quick").contains(page))) {
                    rail.select(button, null, 0);
                }
                View.OnFocusChangeListener original = button.getOnFocusChangeListener();
                button.setOnFocusChangeListener((view, focused) -> {
                    original.onFocusChange(view, focused);
                    if (focused) rail.select(view, null, animationMs());
                });
            }
        }
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-2, dp(36));
        layout.setMarginStart(dp(5));
        row.addView(button, layout);
    }

    private boolean isLucent() {
        return "lucent".equals(preset());
    }

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level==TRIM_MEMORY_RUNNING_LOW || level==TRIM_MEMORY_RUNNING_CRITICAL || level>=TRIM_MEMORY_BACKGROUND) {
            videoMemoryPressure=true;
            if (movingWallpaper!=null) movingWallpaper.setVisibility(View.GONE);
            folderArtwork.evictAll();
            if (ambientScene!=null && !ambientScene.plan.low && resumed) render("ambient",null);
        }
    }

    private boolean allowVideo() {
        ActivityManager manager=getSystemService(ActivityManager.class);
        return !videoMemoryPressure && !lowEffects() && !profile.enabled("reduceMotion",false)
                && (manager==null || !manager.isLowRamDevice());
    }

    private void addLiveLight(FrameLayout frame) {
        if ("home".equals(page) && !editingHome && search.isEmpty() && phonePreview==null && layoutPreview==null) {
            String mode=profile.get("wallMotion","off");
            if ("video".equals(mode) && allowVideo()) {
                File file=VideoStorage.file(this,LocalSpaces.suffix(this));
                if (VideoStorage.usable(file)) movingWallpaper=new VideoWallpaper(this,file);
            } else if ("album".equals(mode) && !videoMemoryPressure && !profile.enabled("lucentIslandPrivacy",false)
                    && LucentNotificationAccess.isAuthorized(this)) movingWallpaper=new AlbumBackdrop(this);
            if (movingWallpaper!=null) frame.addView(movingWallpaper,new FrameLayout.LayoutParams(-1,-1));
        }
        String selected = profile.get("liveLight","off");
        if (movingWallpaper==null && "home".equals(page) && !editingHome && animationMs() > 0 && LucentLiveWallpaper.isSupported(selected))
            frame.addView(new LucentLiveWallpaper(this,selected),new FrameLayout.LayoutParams(-1,-1));
    }

    private void installLucentWallpaper(FrameLayout frame) {
        lucentWallpaper = frame;
        String setting = effectiveLucentWallpaper();
        activeWallpaperKey = setting;
        if (!setting.equals(requestedImage)) { requestedImage=null; imageGeneration++; }
        if ("solid".equals(setting)) {
            lucentLight = "light".equals(profile.get("lucentAppearance", "auto"));
            int canvas=ThemeColors.color(profile,"canvasHex",lucentLight?0xffe1ddd4:0xff10171a);
            if ("auto".equals(profile.get("lucentAppearance","auto"))) lucentLight=ThemePalette.luminance(canvas)>.35;
            if (ThemePalette.validHex(profile.get("canvasHex","")))
                canvas=ThemePalette.readable(canvas,lucentLight?0xff14222b:0xfff6f9ff,4.5);
            frame.setBackgroundColor(canvas);
            addLiveLight(frame);
            return;
        }
        if ("local".equals(setting) && localWallpaper != null) {
            showLocalWallpaper(frame);
        } else {
            ImageView photo = new ImageView(this);
            photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            if (setting.equals(collectionKey) && collectionImage!=null) photo.setImageBitmap(collectionImage);
            else if ("phone".equals(setting) && uploadedPhoto != null) photo.setImageBitmap(uploadedPhoto);
            else {
                photo.setImageResource(lucentWallpaperArt(setting, false));
                if (WallpaperCycle.photo(setting)!=null && !setting.equals(requestedImage)) loadCollectionImage(setting);
                if ("phone".equals(setting) && !loadingPhoto && LocalArtwork.stableFile(phoneWallpaperFile()).isFile()) {
                    loadingPhoto = true;
                    File source = LocalArtwork.stableFile(phoneWallpaperFile());
                    worker.execute(() -> {
                        android.graphics.Bitmap image = android.graphics.BitmapFactory.decodeFile(source.getAbsolutePath());
                        handler.post(() -> {
                            if (isDestroyed() || image == null || uploadedPhoto != null) return;
                            uploadedPhoto = image;
                            if ("phone".equals(activeWallpaperKey)) render(page,currentFocus());
                        });
                    });
                }
            }
            photo.setColorFilter(wallpaperColorFilter(setting));
            lucentPhoto = photo;
            if (profile.enabled("lucentDepth", false) && animationMs() > 0) {
                photo.setScaleX(1.018f);
                photo.setScaleY(1.018f);
            }
            photo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            frame.addView(photo, new FrameLayout.LayoutParams(-1, -1));
            int glassId = lucentWallpaperArt(setting, true);
            if (lucentTexture == null || glassId != lucentTextureId) {
                lucentTexture = android.graphics.BitmapFactory.decodeResource(getResources(), glassId);
                lucentTextureId = glassId;
            }
            if ("local".equals(setting)) showLocalWallpaper(frame);
        }
        if (frame.getChildCount()>0 && frame.getChildAt(frame.getChildCount()-1) instanceof ImageView) {
            ImageView image = (ImageView) frame.getChildAt(frame.getChildCount()-1);
            float zoom = 1f + Math.max(0,wallpaperTuning(setting,"zoom")-50)/50f;
            if (zoom>1f) {
                image.setScaleX(zoom); image.setScaleY(zoom);
                image.setPivotX(getResources().getDisplayMetrics().widthPixels * wallpaperTuning(setting,"panX") / 100f);
                image.setPivotY(getResources().getDisplayMetrics().heightPixels * wallpaperTuning(setting,"panY") / 100f);
            }
            int blur = Math.max(0,wallpaperTuning(setting,"blur")-50);
            if (blur>0 && Build.VERSION.SDK_INT>=31 && !lowEffects()) {
                image.setRenderEffect(android.graphics.RenderEffect.createBlurEffect(blur,blur,Shader.TileMode.CLAMP));
                image.setLayerType(View.LAYER_TYPE_HARDWARE,null);
            }
            int edge = Math.max(0,wallpaperTuning(setting,"vignette")-50)*4;
            if (edge>0) {
                GradientDrawable mask = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0,edge<<24});
                mask.setGradientType(GradientDrawable.RADIAL_GRADIENT);
                mask.setGradientRadius(getResources().getDisplayMetrics().widthPixels*.56f);
                View overlay = new View(this); overlay.setBackground(mask); frame.addView(overlay,new FrameLayout.LayoutParams(-1,-1));
            }
            int gradient = Math.max(0,wallpaperTuning(setting,"gradient")-50)*4;
            if (gradient>0) {
                View overlay = new View(this);
                overlay.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0,(gradient<<24)|0x00143256}));
                frame.addView(overlay,new FrameLayout.LayoutParams(-1,-1));
            }
        }
        addLiveLight(frame);
        updateLucentAppearance(setting);
        lucentShade = new View(this);
        updateLucentDimming(dimmingLevel());
        frame.addView(lucentShade, new FrameLayout.LayoutParams(-1, -1));
    }

    private void loadCollectionImage(String key) {
        requestedImage=key;
        File file=new PhotoLibrary(this).file(WallpaperCycle.photo(key));
        long ticket=++imageGeneration;
        worker.execute(()->{
            android.graphics.Bitmap bitmap=LocalArtwork.load(file,1920);
            handler.post(()->{
                if (isDestroyed() || ticket!=imageGeneration || !key.equals(activeWallpaperKey)) return;
                if (bitmap==null) return;
                requestedImage=null;
                collectionImage=bitmap;
                collectionKey=key;
                render(page,currentFocus());
            });
        });
    }

    private String effectiveLucentWallpaper() {
        if (profile.enabled("lucentNightWallpaper", false)) {
            int minute=java.time.LocalTime.now().toSecondOfDay()/60;
            if (WallpaperCycle.active(minute,WallpaperCycle.minutes(profile.get("wallNightFrom","22:00"),1320),
                    WallpaperCycle.minutes(profile.get("wallNightUntil","07:00"),420))) return "obsidian";
        }
        String rotation = profile.get("lucentRotation","off");
        if (rotation.startsWith("library") || ("off".equals(rotation) && "gallery".equals(profile.get("wallpaper","")))) {
            java.time.LocalDateTime current=java.time.LocalDateTime.now();
            return WallpaperCycle.resolve(profile,new PhotoLibrary(this),current.toLocalDate().toEpochDay(),current.toLocalTime().toSecondOfDay()/60);
        }
        if (!"off".equals(rotation)) {
            String[] art = {"aurora","tideline","porcelain","obsidian"};
            long index = "hour".equals(rotation) ? System.currentTimeMillis()/3600000L : java.time.LocalDate.now().toEpochDay();
            return art[(int)(index%art.length)];
        }
        return profile.get("wallpaper", "aurora");
    }

    private int lucentWallpaperArt(String key, boolean glass) {
        switch (key) {
            case "porcelain": return glass ? R.drawable.lucent_porcelain_glass : R.drawable.lucent_porcelain;
            case "obsidian": return glass ? R.drawable.lucent_obsidian_glass : R.drawable.lucent_obsidian;
            case "tideline": return glass ? R.drawable.lucent_tideline_glass : R.drawable.lucent_tideline;
            default: return glass ? R.drawable.lucent_stillwater_glass : R.drawable.lucent_stillwater;
        }
    }

    private android.graphics.Bitmap wallpaperSample(String wallpaper) {
        if (wallpaper==null || "solid".equals(wallpaper)) return null;
        if (wallpaper.equals(collectionKey) && collectionImage!=null) return collectionImage;
        if ("phone".equals(wallpaper) && uploadedPhoto!=null) return uploadedPhoto;
        if ("local".equals(wallpaper) && localWallpaper!=null) return localWallpaper;
        return lucentTexture;
    }

    private void updateLucentAppearance(String wallpaper) {
        String mode = profile.get("lucentAppearance", "auto");
        if (!"auto".equals(mode)) {
            lucentLight = "light".equals(mode);
            return;
        }
        android.graphics.Bitmap sample = wallpaperSample(wallpaper);
        if (sample == null || sample.getConfig() == android.graphics.Bitmap.Config.HARDWARE) return;
        if (luminanceTexture != sample) {
            int total = 0;
            for (int y = 1; y <= 3; y++) for (int x = 1; x <= 5; x++) {
                int pixel = sample.getPixel(sample.getWidth() * x / 6, sample.getHeight() * y / 4);
                total += 2 * Color.red(pixel) + 5 * Color.green(pixel) + Color.blue(pixel);
            }
            luminanceLight = total >= 144 * 8 * 15;
            luminanceTexture = sample;
        }
        lucentLight = luminanceLight;
    }

    private void updateLucentDimming(int level) {
        if (lucentShade == null) return;
        String wallpaper = isLucent() && !safe() ? effectiveLucentWallpaper() : profile.get("wallpaper", "aurora");
        boolean dusk = "dusk".equals(wallpaper);
        int headerShade = "porcelain".equals(wallpaper) ? 0x7808101b : 0x1c080f1b;
        int dim = 20 + Math.round((level - 45) * .88f) + (dusk ? 34 : 0);
        int[] stops = lucentLight
                ? new int[]{0x66fffaf0, Math.min(66, dim / 2) << 24 | 0x001a1e21, 0x48fffaf0}
                : new int[]{headerShade, dim << 24 | 0x0008101b, 0xa008101b};
        int custom=ThemeColors.color(profile,"canvasHex",0);
        if (custom!=0 && !TypographyStudio.highContrast(profile)) {
            for (int i=0;i<stops.length;i++)
                stops[i]=(Math.max(45,Color.alpha(stops[i]))<<24)|(0x00ffffff & custom);
        }
        lucentShade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, stops));
    }

    private Drawable lucentGlass(View anchor, int radius, boolean dense) {
        return lucentGlass(anchor, radius, dense, 0);
    }

    private Drawable lucentGlass(View anchor, int radius, boolean dense, int foreground) {
        String wallpaper = isLucent() && !safe() && activeWallpaperKey!=null ? activeWallpaperKey : profile.get("wallpaper", "aurora");
        android.graphics.Bitmap material = wallpaperSample(wallpaper);
        String corners = profile.get("lucentCorners","round");
        float factor = "crisp".equals(corners) ? .48f : "soft".equals(corners) ? .78f : 1f;
        String glass = profile.get("glassOpacity","standard");
        return new LucentGlass(material, anchor, lucentWallpaper, dp(radius*factor), dense,
                profile.get("lucentQuality", "balanced"), lucentLight,
                "soft".equals(profile.get("lucentReflection", "normal")) ? .60f : 1f,
                "clear".equals(glass) ? .67f : "airy".equals(glass) ? .83f : 1f,palette!=null && palette.tint?palette.surface:0, foreground);
    }

    private HomeLayouts.Layout currentComposition() {
        return editingHome ? homeDraft : layoutPreview != null ? layoutPreview : phonePreview != null ? phonePreview : scheduledComposition == null ? composition : scheduledComposition;
    }

    private void spacePicker() {
        if (phone != null) { managePhone(); return; }
        if (editingHome || safe()) return;
        LocalSpaces spaces = new LocalSpaces(this);
        List<String> names = spaces.names();
        String current = spaces.current();
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        for (String name : names) {
            String label = "Home".equals(name) ? t("Original Home", "הבית המקורי") : name;
            labels.add(label + (current.equals(name) ? "   ✓" : ""));
            actions.add(() -> {
                if (name.equals(current)) return;
                if (spaces.select(name)) recreate();
                else spaceError();
            });
        }
        labels.add(t("Duplicate this Space", "שכפול המרחב הנוכחי"));
        actions.add(() -> createSpace(spaces, null));
        labels.add(t("New Space from a preset", "מרחב חדש מתבנית"));
        actions.add(() -> {
            SpacePreset[] presets = SpacePreset.values();
            String[] choices = new String[presets.length];
            for (int i = 0; i < presets.length; i++) {
                SpacePreset preset = presets[i];
                List<String> widgets = new ArrayList<>();
                for (String key : preset.widgets) widgets.add(personalWidgetLabel(key));
                choices[i] = t(preset.english, preset.hebrew) + "   ·   " + TextUtils.join(" / ", widgets);
            }
            styleLucentDialog(new AlertDialog.Builder(this).setTitle(t("Starting layout", "פריסה התחלתית"))
                    .setItems(choices, (d, i) -> createSpace(spaces, presets[i])).show());
        });
        if (!"Home".equals(current)) {
            labels.add(t("Rename this Space", "שינוי שם המרחב"));
            actions.add(() -> textPrompt(t("Space name", "שם המרחב"), current, LocalSpaces.MAX_NAME_LENGTH, name -> {
                if (spaces.rename(name)) spacePicker();
                else spaceError();
            }));
            for (int delta : new int[]{-1, 1}) {
                int target = names.indexOf(current) + delta;
                if (target < 1 || target >= names.size()) continue;
                labels.add(delta < 0 ? t("Move earlier", "העברה למעלה") : t("Move later", "העברה למטה"));
                actions.add(() -> {
                    if (spaces.move(delta)) spacePicker();
                    else spaceError();
                });
            }
        }
        labels.add(t("Export current Space", "ייצוא המרחב הנוכחי"));
        actions.add(() -> styleLucentDialog(new AlertDialog.Builder(this).setTitle(t("Export Space", "ייצוא מרחב"))
                .setMessage(t("Includes the Space name, current layout, app shortcuts and appearance. Photos, private text and credentials stay here.",
                        "הייצוא כולל את שם המרחב, הפריסה, קיצורי האפליקציות והמראה. תמונות, טקסט פרטי ופרטי גישה נשארים כאן."))
                .setNegativeButton(t("Cancel","ביטול"),null).setPositiveButton(t("Export","ייצוא"),(d,w) ->
                        openDocument(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json")
                                .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"Nocturne-Space.json"),EXPORT_SPACE)).show()));
        labels.add(t("Import as new Space", "ייבוא כמרחב חדש"));
        actions.add(() -> pickJson(IMPORT_SPACE));
        if (!"Home".equals(current)) {
            labels.add(t("Move to archive", "העברה לארכיון"));
            actions.add(() -> {
                AlertDialog confirm = new AlertDialog.Builder(this).setTitle(current)
                        .setMessage(t("Remove this Space from the list and return to Original Home? You can restore it from the archive.",
                                "להסיר את המרחב מהרשימה ולחזור לבית המקורי? ניתן לשחזר מהארכיון."))
                        .setNegativeButton(t("Cancel","ביטול"),null)
                        .setPositiveButton(t("Archive","העברה לארכיון"),(d,w) -> {
                            if (spaces.archiveCurrent()) recreate(); else spaceError();
                        }).show();
                styleLucentDialog(confirm);
                confirm.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
            });
        }
        List<String> archive = spaces.archivedNames();
        if (!archive.isEmpty()) {
            labels.add(t("Restore archived Space", "שחזור מרחב מהארכיון") + "   ·   " + archive.size());
            actions.add(() -> {
                List<Runnable> restore = new ArrayList<>();
                for (String name : archive) restore.add(() -> {
                    if (spaces.restore(name)) spacePicker(); else spaceError();
                });
                menu(t("Restore to Spaces", "שחזור לרשימת המרחבים"),archive,restore);
            });
        }
        new SpaceGallery(this,rtl(),lucentLight,worker,spaces,this::personalWidgetLabel,
                key -> lucentWallpaperArt(key,false),this::styleLucentDialog).show(names,current,labels,actions);
    }

    private void createSpace(LocalSpaces spaces, SpacePreset preset) {
        createSpace(spaces,preset,()->true);
    }

    private void createSpace(LocalSpaces spaces, SpacePreset preset,java.util.function.BooleanSupplier available) {
        if (spaces.names().size() >= LocalSpaces.MAX_SPACES) {
            toast(t("This profile has reached its eight-Space limit.", "בפרופיל זה כבר יש שמונה מרחבים."));
            return;
        }
        String suggested = preset == null ? "" : t(preset.english, preset.hebrew);
        textPrompt(t("New Space name", "שם המרחב החדש"), suggested, LocalSpaces.MAX_NAME_LENGTH, name -> {
            if (!available.getAsBoolean()) return;
            AlertDialog busy = new AlertDialog.Builder(this).setCancelable(false)
                    .setMessage(t("Copying Space…", "המרחב מועתק…")).show();
            styleLucentDialog(busy);
            worker.execute(() -> {
                boolean saved;
                try { saved = spaces.create(name, preset); }
                catch (RuntimeException unavailable) { saved = false; }
                final boolean copied = saved;
                runOnUiThread(() -> {
                    if (isDestroyed() || isFinishing()) return;
                    busy.dismiss();
                    if (copied) recreate();
                    else spaceError();
                });
            });
        });
    }

    private void spaceError() {
        toast(t("Space unavailable. Check the name and available storage.",
                "המרחב אינו זמין. בדקו את השם ואת שטח האחסון."));
    }

    private String galleryDocumentScope;
    private GalleryBackupCenter galleryRecovery;

    private boolean gallerySession() {
        return !curtain && !editingHome && phone==null && phonePreview==null && !editingColors
                && startingScope.equals(LocalProfiles.suffix(this));
    }

    private GalleryBackupCenter galleryBackupCenter() {
        if (galleryRecovery!=null) galleryRecovery.dispose();
        return galleryRecovery=new GalleryBackupCenter(this,rtl(),this::styleLucentDialog,(intent,request)->{
            galleryDocumentScope=LocalSpaces.suffix(this);
            openDocument(intent,request);
        },this::gallerySession);
    }

    private void galleryBackups() {
        if (phone!=null) { managePhone(); return; }
        if (gallerySession()) galleryBackupCenter().show();
    }

    private String profileDocumentScope;

    private ProfileBackupCenter profileBackupCenter() {
        return new ProfileBackupCenter(this,rtl(),worker,this::styleLucentDialog,this::profilePicker);
    }

    private void profileBackups() {
        if (phone != null) { managePhone(); return; }
        if (editingHome || phonePreview != null) return;
        profileDocumentScope = LocalProfiles.suffix(this);
        profileBackupCenter().show();
    }

    private void profilePicker() {
        if (phone != null) { managePhone(); return; }
        profileShield.language(rtl());
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        for (String name : LocalProfiles.names(this)) {
            labels.add(name + (name.equals(LocalProfiles.current(this)) ? "   ✓" : ""));
            actions.add(() -> profileShield.select(name));
        }
        labels.add(t("New local profile", "פרופיל מקומי חדש"));
        actions.add(() -> textPrompt(t("Name","שם"),"",24,name -> {
            if (LocalProfiles.select(this,name,true)) { ProfileShield.forget(); recreate(); }
            else toast(t("Choose a unique name. Up to eight profiles.","בחרו שם ייחודי. עד שמונה פרופילים."));
        }));
        LinearLayout panel=vertical();
        panel.setPadding(dp(18),dp(20),dp(18),dp(20));
        panel.setLayoutDirection(rtl()?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
        panel.addView(text(t("Who's watching?","מי צופה עכשיו?"),24,WHITE,true));
        panel.addView(text(t("Local Home preferences · Android accounts and services stay shared",
                "העדפות בית מקומיות · חשבונות ושירותים משותפים"),13,SUBTLE,false));
        HorizontalScrollView scroll=new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout row=horizontal();
        scroll.addView(row); panel.addView(scroll);
        AlertDialog dialog=new AlertDialog.Builder(this).setView(panel).create();
        View selected=null;
        for(int i=0;i<labels.size();i++) {
            boolean add=i==labels.size()-1;
            String name=labels.get(i);
            int index=i;
            LinearLayout person=vertical(); person.setGravity(Gravity.CENTER);
            person.setFocusable(true); person.setBackground(lucentActionStyle());
            person.setOnClickListener(v->{dialog.dismiss();actions.get(index).run();});
            TextView icon=text(add?"+":name.substring(0,name.offsetByCodePoints(0,1)).toUpperCase(locale()),30,WHITE,true);
            icon.setTextColor(0xff122135);
            icon.setGravity(Gravity.CENTER);
            icon.setBackground(shape(add?0xffc8d4de:new int[]{0xffaccff2,0xffb9e2cd,0xffc9bdfa,0xfff7ccb3}[i%4],33));
            person.addView(icon,new LinearLayout.LayoutParams(dp(66),dp(66)));
            TextView caption=text(name,13,WHITE,true);
            caption.setMaxLines(2);caption.setGravity(Gravity.CENTER);caption.setPadding(dp(5),dp(9),dp(5),0);
            person.addView(caption);
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(dp(134),dp(138));
            size.setMargins(dp(4),dp(14),dp(4),dp(4));row.addView(person,size);
            if (!add && name.endsWith("✓")) selected=person;
        }
        TextView backups = text(t("Profile backups","גיבוי פרופיל"),15,WHITE,true);
        backups.setGravity(Gravity.CENTER);
        backups.setPadding(dp(16),dp(12),dp(16),dp(12));
        backups.setFocusable(true);
        backups.setBackground(lucentActionStyle());
        backups.setOnClickListener(v -> { dialog.dismiss(); profileBackups(); });
        LinearLayout footer=horizontal();
        footer.setGravity(Gravity.CENTER);
        footer.addView(backups);
        TextView privacy=text(t("Privacy and guests","פרטיות ואורחים"),15,WHITE,true);
        privacy.setPadding(dp(16),dp(12),dp(16),dp(12));
        privacy.setGravity(Gravity.CENTER);
        privacy.setFocusable(true);
        privacy.setBackground(lucentActionStyle());
        privacy.setOnClickListener(v->{ dialog.dismiss(); profileShield.options(); });
        LinearLayout.LayoutParams gap=new LinearLayout.LayoutParams(-2,-2);
        gap.setMarginStart(dp(8));
        footer.addView(privacy,gap);
        panel.addView(footer);
        dialog.show(); styleLucentDialog(dialog);
        dialog.getWindow().setLayout(dp(Math.min(690,Math.max(420,labels.size()*145+40))),-2);
        if (selected!=null) {selected.setFocusableInTouchMode(true);selected.requestFocus();}
    }

    private void managePhone() {
        if (phone != null) {
            styleLucentDialog(new AlertDialog.Builder(this).setTitle(t("Phone companion","חיבור טלפון"))
                    .setMessage(t("One local session · expires after 15 minutes","חיבור מקומי אחד · מסתיים אחרי 15 דקות"))
                    .setNegativeButton(t("Close","סגירה"),null).setPositiveButton(t("Revoke","ניתוק"),(d,w)-> {
                        PhoneLink.forget(this); if (phone != null) phone.close();
                    }).show());
            return;
        }
        if (editingHome || !resumed || safe()) return;
        android.content.SharedPreferences remembered=getSharedPreferences("lucent_companion_trust"+LocalProfiles.suffix(this),0);
        if(remembered.getLong("until",0)>System.currentTimeMillis()){
            styleLucentDialog(new AlertDialog.Builder(this).setTitle(t("Remembered phone","טלפון שמור"))
                .setMessage(t("Open the saved page on your phone after choosing Connect. Forget to revoke access.","לאחר בחירת חיבור פתחו את הדף השמור בטלפון. להסרת הגישה בחרו שכחה."))
                .setPositiveButton(t("Connect","חיבור"),(d,w)->startPhone())
                .setNegativeButton(t("Forget","שכחה"),(d,w)->PhoneLink.forget(this)).show());
        } else startPhone();
    }

    private void startPhone(){
        phoneClosing = false;
        phone = new PhoneLink(this, new PhoneLink.Host() {
            @Override public void ready(android.graphics.Bitmap code, String address, String hash) {
                if (!resumed || phone == null) return;
                LinearLayout panel = horizontal();
                panel.setGravity(Gravity.CENTER_VERTICAL);
                panel.setPadding(dp(20),dp(18),dp(20),dp(18));
                panel.setBackground(lucentGlass(panel,24,true));
                ImageView qr = new ImageView(MainActivity.this);
                qr.setImageBitmap(code);
                panel.addView(qr,new LinearLayout.LayoutParams(dp(230),dp(230)));
                LinearLayout details = vertical();
                details.setPaddingRelative(dp(20),0,dp(8),0);
                details.addView(text(t("Pair your phone","חיבור הטלפון"),24,WHITE,true));
                details.addView(text(t("Scan on your Wi-Fi within 2 minutes. Verify this TV’s self-signed certificate before continuing.",
                        "סרקו ברשת הביתית תוך שתי דקות. ודאו שטביעת האצבע של האישור המקומי תואמת לפני ההמשך."),14,SUBTLE,false));
                TextView certificate = text(address + "\nSHA-256\n" + hash.substring(0,32)+"\n"+hash.substring(32),12,WHITE,false);
                certificate.setTextDirection(View.TEXT_DIRECTION_LTR);
                certificate.setTypeface(Typeface.MONOSPACE);
                certificate.setPadding(0,dp(12),0,0);
                details.addView(certificate);
                panel.addView(details,new LinearLayout.LayoutParams(0,-2,1));
                pairingDialog = new AlertDialog.Builder(MainActivity.this).setView(panel)
                        .setOnCancelListener(d -> { if (phone != null) phone.close(); }).show();
                pairingDialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
                pairingDialog.getWindow().setLayout(dp(610),-2);
            }
            @Override public void reconnected(){
                if(pairingDialog!=null)pairingDialog.dismiss();
                search="";lucentExpanded=false;render("home",null);
                toast(t("Phone connected","הטלפון מחובר"));
            }
            @Override public void approve(String digits, Runnable accept, Runnable remember) {
                if (!resumed || phone == null) return;
                if (pairingDialog != null) pairingDialog.dismiss();
                AlertDialog.Builder prompt = new AlertDialog.Builder(MainActivity.this);
                if(remember!=null)prompt.setNeutralButton(t("Remember 7 days","שמירה לשבוע"),(d,w)->{
                    if(phone!=null){remember.run();reconnected();}
                });
                pairingDialog = prompt
                        .setTitle(t("Match this number","בדקו שהמספר תואם") + "   " + digits)
                        .setMessage(t("Allow Home images, editing, navigation and media controls for 15 minutes? Remember replaces the saved phone for this profile. Check the number first.",
                                "לאפשר תמונות מסך הבית, עריכה, ניווט ושליטה במדיה למשך 15 דקות? שמירה תחליף את הטלפון השמור בפרופיל. בדקו שהמספר תואם."))
                        .setPositiveButton(t("Allow","אישור"),(d,w)-> {
                            if (phone == null) return;
                            accept.run();
                            search = ""; lucentExpanded = false;
                            render("home",null);
                            toast(t("Connected · Revoke in Control Center","מחובר · ניתוק במרכז הבקרה"));
                        }).setNegativeButton(t("Deny","דחייה"),(d,w)-> { if (phone != null) phone.close(); })
                        .setOnCancelListener(d -> { if (phone != null) phone.close(); }).show();
                styleLucentDialog(pairingDialog);
                pairingDialog.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
            }
            @Override public JSONObject command(JSONObject request,byte[] banner) throws Exception { return phoneCommand(request,banner); }
            @Override public void stopped(boolean error) {
                phone = null;
                if (pendingPhoneLaunch != null) pendingPhoneLaunch.dismiss();
                pendingPhoneLaunch = null;
                if (pairingDialog != null) pairingDialog.dismiss();
                pairingDialog = null;
                boolean reset = phonePreview != null;
                if (reset) profile.preview(null);
                phonePreview = null;
                if (isDestroyed() || isFinishing()) return;
                if (reset && "home".equals(page)) render("home",null);
                scheduleAmbient();
                if (resumed) toast(error ? t("Could not start pairing. Check your local network.","לא ניתן להתחבר. בדקו את הרשת הביתית.")
                        : t("Phone disconnected","הטלפון נותק"));
            }
        });
        scheduleAmbient();
        phone.start();
    }

    private long lastPhoneFrame;
    private String phoneVersion() throws Exception {
        StringBuilder raw = new StringBuilder(profile.json()).append(LocalProfiles.current(this)).append(LocalSpaces.suffix(this)).append(compositions.activeName());
        LocalSpaces spaces = new LocalSpaces(this);
        raw.append(new org.json.JSONArray(spaces.names())).append(new org.json.JSONArray(spaces.archivedNames()));
        for (String name : compositions.names()) raw.append(name).append(compositions.snapshot(name).json());
        return android.util.Base64.encodeToString(java.security.MessageDigest.getInstance("SHA-256")
                .digest(raw.toString().getBytes(StandardCharsets.UTF_8)),android.util.Base64.NO_WRAP);
    }

    /** Freeze the visible base dock, excluding temporary usage-based recommendations. */
    private HomeLayouts.Layout resolvedDock(HomeLayouts.Layout selected, boolean explicit) {
        HomeLayouts.Layout snapshot=selected==null ? new HomeLayouts.Layout() : selected.copy();
        if (snapshot.customDock) return snapshot;
        List<String> hidden=profile.list("hiddenRows");
        List<App> pinned=hidden.contains("favorites")?new ArrayList<>():namedApps(profile.list("favorites"),false);
        List<App> available=pinned.isEmpty() && !hidden.contains("apps")?visibleApps():pinned;
        snapshot.apps.clear();
        for (App app:available) {
            if (snapshot.apps.size()==6) break;
            if (!snapshot.apps.contains(app.id)) snapshot.apps.add(app.id);
        }
        snapshot.customDock=explicit;
        return snapshot;
    }

    private JSONObject phoneState() throws Exception {
        JSONObject list = new JSONObject(), layouts = new JSONObject(), widgets = new JSONObject();
        for (App app : visibleApps()) list.put(app.id, app.label);
        for (String key : HomeLayouts.MODULES) widgets.put(key, personalWidgetLabel(key));
        for (String key : compositions.names()) layouts.put(key, compositions.snapshot(key).json());
        HomeLayouts.Layout current = scheduledComposition != null ? scheduledComposition : composition;
        HomeLayouts.Layout snapshot = resolvedDock(current,false);
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(info);
        JSONObject controls = new JSONObject();
        List<String> ordered = new ArrayList<>();
        for (App app : visibleApps()) ordered.add(app.id);
        for (int i=0;i<QUICK_KEYS.length;i++) if (quickAvailable(i)) controls.put(QUICK_KEYS[i],quickLabel(QUICK_KEYS[i]));
        JSONObject preferences = PhoneDraft.read(profile);
        preferences.put("tiles",new org.json.JSONArray(quickTiles()));
        preferences.put("wideTiles",new org.json.JSONArray(profile.list("wideTiles")));
        preferences.put("order",new org.json.JSONArray(ordered));
        JSONObject names=new JSONObject(),originals=new JSONObject();
        List<String> stars=profile.list("favorites");
        stars.retainAll(ordered);
        for(String id:ordered){
            App a=apps.get(id);
            originals.put(id,a.originalLabel);
            if(!a.label.equals(a.originalLabel))names.put(id,a.label);
        }
        preferences.put("names",names).put("stars",new org.json.JSONArray(stars));
        LocalSpaces catalog = new LocalSpaces(this);
        phoneRevision = phoneVersion();
        return new JSONObject().put("requestLaunch",true).put("appArtwork",!profile.readOnly()).put("originals",originals).put("effectiveWallpaper",WallpaperCycle.photo(effectiveLucentWallpaper())==null?effectiveLucentWallpaper():"gallery").put("revision",phoneRevision).put("apps",list).put("layouts",layouts)
                .put("widgets",widgets).put("layout",snapshot.json()).put("rtl",rtl())
                .put("name",scheduledComposition == null ? compositions.activeName() : appliedSchedule)
                .put("space",catalog.current()).put("spaces",new org.json.JSONArray(catalog.names()))
                .put("originalSpace","Home").put("archivedSpaces",new org.json.JSONArray(catalog.archivedNames()))
                .put("profile",LocalProfiles.current(this)).put("profiles",new org.json.JSONArray(phoneProfiles()))
                .put("controls",controls).put("settings",preferences).put("themes",new org.json.JSONArray(themes.names()))
                .put("ram",info.availMem/1048576).put("build",getPackageManager().getPackageInfo(getPackageName(),0).getLongVersionCode());
    }

    private List<String> phoneProfiles() {
        List<String> result=new ArrayList<>();
        for (String name : LocalProfiles.names(this))
            if (name.equals(LocalProfiles.current(this)) || ProfileShield.phoneSelectable(this,name)) result.add(name);
        return result;
    }

    private void dispatchPhoneKey(int code) {
        View prior=getCurrentFocus();
        phoneKey=true;
        try {
            boolean handled=dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,code));
            dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,code));
            if (!handled && prior!=null && prior==getCurrentFocus() && prior.isAttachedToWindow() && hasWindowFocus()) {
                int direction;
                switch (code) {
                    case KeyEvent.KEYCODE_DPAD_LEFT: direction=View.FOCUS_LEFT; break;
                    case KeyEvent.KEYCODE_DPAD_RIGHT: direction=View.FOCUS_RIGHT; break;
                    case KeyEvent.KEYCODE_DPAD_DOWN: direction=View.FOCUS_DOWN; break;
                    case KeyEvent.KEYCODE_DPAD_UP: direction=View.FOCUS_UP; break;
                    default: return;
                }
                View next=prior.focusSearch(direction);
                if (next!=null && next!=prior && next.isShown()) next.requestFocus(direction);
            }
        } finally { phoneKey=false; }
    }

    private void requestPhoneLaunch(String id) throws Exception {
        PhoneDraft.require(pendingPhoneLaunch == null && hasWindowFocus() && phonePreview==null
                && layoutPreview==null && previewPreset==null && "home".equals(page));
        App selected = apps.get(id);
        PhoneDraft.require(selected!=null && routineHost.apps().containsKey(id)
                && getPackageManager().getActivityInfo(selected.component,0).enabled);
        String scope = LocalSpaces.suffix(this);
        PhoneLink requester = phone;
        AlertDialog prompt = new AlertDialog.Builder(this)
                .setTitle(t("Open app from paired phone?","לפתוח אפליקציה לבקשת הטלפון המחובר?"))
                .setMessage(selected.label+"\n"+selected.originalLabel+"  ·  "+id+"\n\n"
                        +t("Opening the app ends this phone session.","פתיחת האפליקציה תסיים את החיבור לטלפון."))
                .setNegativeButton(t("Cancel","ביטול"),null)
                .setPositiveButton(t("Open","פתיחה"),(d,w) -> {
                    if (phone!=requester || !requester.connected() || !resumed || safe() || editingHome
                            || !scope.equals(LocalSpaces.suffix(this)) || !routineHost.apps().containsKey(id)
                            || !selected.component.equals(apps.get(id).component)) return;
                    launchApp(apps.get(id));
                }).create();
        pendingPhoneLaunch = prompt;
        Runnable close = prompt::dismiss;
        prompt.setOnDismissListener(d -> {
            handler.removeCallbacks(close);
            if (pendingPhoneLaunch == prompt) pendingPhoneLaunch = null;
        });
        prompt.show();
        styleLucentDialog(prompt);
        prompt.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
        handler.postDelayed(close,30000);
    }

    private JSONObject phoneCommand(JSONObject request,byte[] banner) throws Exception {
        PhoneDraft.require(!phoneClosing && phone != null && resumed && !editingHome && !safe());
        String op = request.getString("op");
        if ("state".equals(op)) return phoneState();
        if ("launch-status".equals(op)) return new JSONObject().put("pending",pendingPhoneLaunch!=null);
        PhoneDraft.require(pendingPhoneLaunch==null);
        if (PhoneRoutines.handles(op)) {
            boolean writable = !profile.readOnly() && hasWindowFocus() && phonePreview==null
                    && layoutPreview==null && previewPreset==null;
            return PhoneRoutines.command(request,routines,LocalProfiles.current(this),
                    routineHost::options,routineHost.spaces(),writable);
        }
        if("snapshot".equals(op)){
            PhoneDraft.require(phonePreview!=null && "home".equals(page) && hasWindowFocus());
            long now=android.os.SystemClock.elapsedRealtime();
            PhoneDraft.require(now-lastPhoneFrame>=500);
            lastPhoneFrame=now;
            View view=findViewById(android.R.id.content);
            PhoneDraft.require(view.getWidth()>0 && view.getHeight()>0 && !view.isLayoutRequested());
            float ratio=Math.min(800f/view.getWidth(),450f/view.getHeight());
            android.graphics.Bitmap frame=android.graphics.Bitmap.createBitmap(Math.max(1,Math.round(view.getWidth()*ratio)),
                Math.max(1,Math.round(view.getHeight()*ratio)),android.graphics.Bitmap.Config.ARGB_8888);
            try{
                android.graphics.Canvas canvas=new android.graphics.Canvas(frame);
                canvas.scale(ratio,ratio);view.draw(canvas);
                java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
                frame.compress(android.graphics.Bitmap.CompressFormat.JPEG,82,out);
                return new JSONObject().put("image",android.util.Base64.encodeToString(out.toByteArray(),android.util.Base64.NO_WRAP));
            }finally{frame.recycle();}
        }
        if ("remote".equals(op)) {
            PhoneDraft.require(hasWindowFocus() && phonePreview==null);
            String key=request.getString("key");
            int i=Arrays.asList("up","down","left","right","ok","back").indexOf(key);
            PhoneDraft.require(i>=0);
            int code=new int[]{19,20,21,22,23,4}[i];
            PhoneDraft.require(!"notifications".equals(page));
            dispatchPhoneKey(code);
            return new JSONObject();
        }
        if ("media".equals(op)) {
            MediaController c=activeMedia();
            PlaybackState state=c==null?null:c.getPlaybackState();
            PhoneDraft.require(state!=null);
            long flags=state.getActions();
            boolean playing=MediaSessions.playing(state);
            boolean toggle=(flags & (PlaybackState.ACTION_PLAY_PAUSE | (playing?PlaybackState.ACTION_PAUSE:PlaybackState.ACTION_PLAY)))!=0;
            boolean previous=(flags & PlaybackState.ACTION_SKIP_TO_PREVIOUS)!=0;
            boolean next=(flags & PlaybackState.ACTION_SKIP_TO_NEXT)!=0;
            MediaController.TransportControls transport=c.getTransportControls();
            switch(request.optString("key","status")){
                case "status":break;
                case "previous":PhoneDraft.require(previous);transport.skipToPrevious();break;
                case "next":PhoneDraft.require(next);transport.skipToNext();break;
                case "toggle":PhoneDraft.require(toggle);if(playing)transport.pause();else transport.play();break;
                default:throw new IllegalArgumentException();
            }
            return new JSONObject().put("title",mediaTitle(c)).put("playing",playing).put("previous",previous).put("next",next).put("toggle",toggle);
        }
        if ("wall".equals(op)) {
            String key = request.getString("key");
            PhoneDraft.require(Arrays.asList("stillwater","tideline","obsidian","porcelain","dusk","aurora").contains(key));
            try (InputStream stream = getResources().openRawResource(lucentWallpaperArt(key,false))) {
                java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
                byte[] block = new byte[8192];
                for (int n; (n = stream.read(block)) > 0;) buffer.write(block,0,n);
                return new JSONObject().put("jpeg",android.util.Base64.encodeToString(buffer.toByteArray(),android.util.Base64.NO_WRAP));
            }
        }
        if ("disconnect".equals(op) || "end".equals(op)) { if("disconnect".equals(op)) PhoneLink.forget(this); PhoneLink active = phone; handler.postDelayed(active::close,350); return new JSONObject(); }
        if ("cancel".equals(op)) {
            profile.preview(null);
            phonePreview = null; search = ""; lucentExpanded = false; render("home",null); return phoneState();
        }
        if ("search".equals(op)) {
            phonePreview = null; profile.preview(null);
            String query = request.getString("query").trim();
            PhoneDraft.require(!query.isEmpty() && query.length()<=80);
            performSearch(query); return new JSONObject();
        }
        PhoneDraft.require(phoneVersion().equals(phoneRevision) && phoneRevision.equals(request.getString("revision")));
        if ("app-launch".equals(op)) {
            PhoneDraft.require(request.opt("id") instanceof String && request.length()==3);
            requestPhoneLaunch(request.getString("id"));
            return new JSONObject().put("pending",true);
        }
        if ("app-art-revision".equals(op) || "app-art-save".equals(op)) {
            PhoneDraft.require(hasWindowFocus() && phonePreview==null && layoutPreview==null && previewPreset==null
                    && !profile.readOnly() && request.opt("id") instanceof String);
            String id = request.getString("id");
            PhoneDraft.require(id.matches("[A-Za-z0-9_.]{1,210}") && routineHost.apps().containsKey(id));
            PhoneDraft.require(getPackageManager().getActivityInfo(apps.get(id).component,0).enabled);
            if ("app-art-revision".equals(op))
                return new JSONObject().put("artRevision",PhoneAppArtwork.revision(this,id));
            PhoneDraft.require(request.opt("artRevision") instanceof String && banner!=null);
            PhoneAppArtwork.save(this,id,request.getString("artRevision"),banner);
            scanApps();
            return new JSONObject();
        }
        if ("profile".equals(op) || op.startsWith("space-")) {
            PhoneDraft.require(hasWindowFocus());
            LocalSpaces spaces = new LocalSpaces(this);
            if ("space-export".equals(op))
                return new JSONObject().put("file",spaces.exportCurrent(resolvedDock(scheduledComposition == null ? composition : scheduledComposition,true)));
            PhoneDraft.require(phonePreview == null);
            String name = request.getString("name");
            switch (op) {
                case "space-restore":
                    PhoneDraft.require(spaces.archivedNames().contains(name) && spaces.restore(name));
                    return phoneState();
                case "space-archive":
                    PhoneDraft.require(name.equals(spaces.current()) && spaces.archiveCurrent());
                    break;
                case "space-switch":
                    PhoneDraft.require(spaces.names().contains(name) && spaces.select(name));
                    break;
                case "space-import":
                    PhoneDraft.require(!name.trim().isEmpty() && spaces.importNew(name,request.getString("file")));
                    break;
                case "profile":
                    boolean create=request.getBoolean("create");
                    PhoneDraft.require(create || ProfileShield.phoneSelectable(this,name));
                    PhoneDraft.require(LocalProfiles.select(this,name,create));
                    ProfileShield.forget();
                    break;
                default: throw new IllegalArgumentException();
            }
            phoneClosing = true;
            PhoneLink active = phone;
            handler.postDelayed(() -> { active.close(); recreate(); },500);
            return new JSONObject();
        }
        PhoneDraft.require("save".equals(op) || "preview".equals(op));
        java.util.Set<String> allowed = new java.util.HashSet<>();
        for (App a : visibleApps()) allowed.add(a.id);
        profile.preview(null);
        PhoneDraft draft = new PhoneDraft(request,profile,compositions,allowed,themes);
        JSONObject input = request.getJSONObject("settings");
        java.util.Set<String> supported = new java.util.HashSet<>();
        for(int i=0;i<QUICK_KEYS.length;i++) if(quickAvailable(i)) supported.add(QUICK_KEYS[i]);
        if (input.has("tiles")) {
            List<String> tiles = PhoneDraft.ids(input.getJSONArray("tiles"),supported,quickTiles(),QUICK_KEYS.length);
            List<String> wide = PhoneDraft.ids(input.getJSONArray("wideTiles"),supported,profile.list("wideTiles"),QUICK_KEYS.length);
            if (!tiles.equals(quickTiles())) draft.settings.put("controlTiles",new org.json.JSONArray(tiles)).put("tileOrderCustom",true).put("controlCatalog",true);
            if (!wide.equals(profile.list("wideTiles"))) draft.settings.put("wideTiles",new org.json.JSONArray(wide));
        }
        if (input.has("order")) {
            List<String> ordered = PhoneDraft.ids(input.getJSONArray("order"),allowed,java.util.Collections.emptyList(),512);
            PhoneDraft.require(ordered.size()==allowed.size());
            List<String> original=new ArrayList<>();
            for(App app:visibleApps()) original.add(app.id);
            if(!ordered.equals(original)) {
                for(String id:profile.list("appOrder")) if(!allowed.contains(id)) ordered.add(id);
                PhoneDraft.require(ordered.size()<=512);
                draft.settings.put("appOrder",new org.json.JSONArray(ordered));
            }
        }
        search = ""; lucentExpanded = false; dockPage = 0;
        if ("preview".equals(op)) {
            String language=request.optString("previewLanguage","");
            if(language.equals("he") || language.equals("en"))draft.settings.put("language",language);
            phonePreview = draft.layout;
            profile.preview(draft.settings);
            render("home",null);
            return new JSONObject();
        }
        if (request.has("jpeg")) {
            PhoneDraft.require("phone".equals(draft.settings.optString("wallpaper")));
            byte[] bytes = android.util.Base64.decode(request.getString("jpeg"),android.util.Base64.NO_WRAP);
            android.graphics.BitmapFactory.Options bounds = new android.graphics.BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
            PhoneDraft.require("image/jpeg".equals(bounds.outMimeType) && bounds.outWidth>0 && bounds.outWidth<=1920
                    && bounds.outHeight>0 && bounds.outHeight<=1080);
            android.graphics.Bitmap decoded = android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length);
            PhoneDraft.require(decoded != null);
            AtomicFile file = new AtomicFile(phoneWallpaperFile());
            FileOutputStream out = file.startWrite();
            try { out.write(bytes); file.finishWrite(out); }
            catch (Exception failure) { file.failWrite(out); throw failure; }
            uploadedPhoto = decoded;
        }
        profile.preview(null);
        profile.importJson(draft.settings.toString());
        refreshAppNames();
        if (!draft.themeName.isEmpty()) PhoneDraft.require(themes.save(draft.themeName,LucentThemes.fromProfile(profile)));
        PhoneDraft.require(compositions.save(draft.name,draft.layout,true));
        keepDockFolders(draft.layout);
        phonePreview = null;
        activateComposition(draft.name);
        return phoneState();
    }

    private File phoneWallpaperFile() {
        return new File(getFilesDir(),"phone-wallpaper"+LocalSpaces.suffix(this)+".jpg");
    }

    private void beginHomeEdit() {
        if (!isLucent() || safe()) return;
        if (phone != null) { managePhone(); return; }
        if (!editingHome) {
            HomeLayouts.Layout edited = currentComposition();
            editedLayout = scheduledComposition == null ? compositions.activeName() : appliedSchedule;
            dockPage = 0;
            homeDraft = resolvedDock(edited,true);
            homeUndo.clear();
            homeRedo.clear();
        }
        editingHome = true;
        lucentExpanded = false;
        search = "";
        render("home", "first:edit-options");
    }

    private void finishHomeEdit(boolean saved) {
        if (saved) { composition = compositions.active(); scheduledComposition = null; manualScheduleOverride = true; }
        beforeMove = null;
        movingWidget = null;
        isMovingDock = false;
        dockPage = 0;
        homeDraft = null;
        editingHome = false;
        homeUndo.clear();
        homeRedo.clear();
        render("home", null);
    }

    private void changeHomeDraft(Runnable change, String focus) {
        if (!editingHome) return;
        if (homeUndo.size() >= 20) homeUndo.removeLast();
        homeUndo.push(homeDraft.copy());
        homeRedo.clear();
        change.run();
        render("home", focus);
    }

    private void historyHomeEdit(boolean undo) {
        java.util.ArrayDeque<HomeLayouts.Layout> from = undo ? homeUndo : homeRedo;
        java.util.ArrayDeque<HomeLayouts.Layout> to = undo ? homeRedo : homeUndo;
        if (from.isEmpty()) return;
        to.push(homeDraft.copy());
        homeDraft = from.pop();
        toast(undo ? t("Change undone","השינוי בוטל") : t("Change restored","השינוי שוחזר"));
        render("home", undo ? "edit:undo" : "edit:redo");
    }

    private void showHomeEditBar() {
        if (beforeMove != null) {
            editHint = text(isMovingDock ? t("Move app   ‹  ›     OK to place   ·   Back to undo", "הזזה  ‹  ›     אישור למיקום   ·   חזרה לביטול")
                    : t("Move with arrows   ·   OK to place   ·   Menu for size   ·   Back to undo",
                    "הזזה בחצים   ·   אישור למיקום   ·   תפריט לגודל   ·   חזרה לביטול"), 14, WHITE, true);
            editHint.setGravity(Gravity.CENTER);
            editHint.setBackground(lucentGlass(editHint, 19, true));
            body.addView(editHint, new LinearLayout.LayoutParams(-1, dp(46)));
            return;
        }
        LinearLayout rail = carousel();
        rail.setGravity(Gravity.CENTER_VERTICAL);
        rail.setPaddingRelative(dp(7), dp(5), dp(7), dp(6));
        rail.setBackground(lucentGlass(rail, 21, true));
        rail.addView(text(t("Edit Home", "עריכת הבית"), 17, WHITE, true));
        editButton(rail, t("Layout", "פריסה"), "first:edit-options", this::showHomeEditOptions);
        editButton(rail, t("Widgets", "רכיבים"), "edit:widgets", this::choosePersonalWidgets);
        editButton(rail, t("Dock", "סרגל"), "edit:dock", this::chooseDockSize);
        editButton(rail, t("Undo", "בטל"), "edit:undo", () -> historyHomeEdit(true)).setEnabled(!homeUndo.isEmpty());
        editButton(rail, t("Redo", "בצע שוב"), "edit:redo", () -> historyHomeEdit(false)).setEnabled(!homeRedo.isEmpty());
        editButton(rail, t("Save", "שמור"), "edit:save", () -> saveHomeEdit(false));
        editButton(rail, t("Cancel", "ביטול"), "edit:cancel", () -> finishHomeEdit(false));
    }

    private TextView editButton(LinearLayout rail, String label, String id, Runnable action) {
        TextView button = text(label, 14, WHITE, true);
        button.setGravity(Gravity.CENTER);
        button.setPaddingRelative(dp(12), 0, dp(12), 0);
        focusable(button, id, 0xff263647, 12, false, action);
        button.setBackground(lucentActionStyle());
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-2, dp(38));
        size.setMarginStart(dp(7));
        rail.addView(button, size);
        return button;
    }

    private void saveHomeEdit(boolean duplicate) {
        String previous = editedLayout;
        textPrompt(t("Save Home layout", "שמירת פריסת הבית"), duplicate ? "" : previous, 32, name -> {
            if (!editingHome) return;
            if (compositions.save(name, homeDraft, !duplicate && name.equals(previous))) {
                keepDockFolders(homeDraft);
                finishHomeEdit(true);
            }
            else toast(t("Check the name and free storage. Up to 12 layouts.", "בדקו את השם והאחסון הפנוי. אפשר לשמור עד 12 פריסות."));
        });
    }

    private void showHomeEditOptions() {
        menu(t("Home layout", "פריסת הבית"), Arrays.asList(
                homeDraft.dockTop ? t("Dock at bottom", "סרגל בתחתית") : t("Dock at top", "סרגל למעלה"),
                t("Switch clock side", "החלפת צד השעון"),
                t("Switch navigation edge", "החלפת מיקום הניווט"),
                t("Choose dock style", "בחירת סגנון סרגל"),
                t("Add apps to dock", "הוספת אפליקציות לסרגל"),
                t("Pin or remove folders", "הצמדה או הסרה של תיקיות"),
                t("Arrange widgets in this draft","סידור הרכיבים בטיוטה"),
                t("Save as new layout", "שמירה כפריסה חדשה"),
                t("Reset draft", "איפוס הטיוטה")),
                Arrays.asList(
                        () -> changeHomeDraft(() -> homeDraft.dockTop = !homeDraft.dockTop, "first:edit-options"),
                        () -> changeHomeDraft(() -> homeDraft.clockStart = !homeDraft.clockStart, "first:edit-options"),
                        () -> changeHomeDraft(() -> homeDraft.navigationBottom = !homeDraft.navigationBottom, "first:edit-options"),
                        this::chooseDraftDockStyle, this::chooseDraftApps, this::chooseDockFolders, this::arrangeWidgets, () -> saveHomeEdit(true),
                        () -> changeHomeDraft(() -> {
                            homeDraft = new HomeLayouts.Layout();
                            for (App app : namedApps(profile.list("favorites"), false)) {
                                if (homeDraft.apps.size() == 6) break;
                                homeDraft.apps.add(app.id);
                            }
                            dockPage = 0;
                        }, "first:edit-options")));
    }

    private void arrangeWidgets() {
        Map<String,HomeGrid.Cell> arranged = new LinkedHashMap<>();
        List<String> ordered = new ArrayList<>(homeDraft.modules);
        ordered.sort((a,b) -> {
            HomeGrid.Cell x = homeDraft.cells.get(a), y = homeDraft.cells.get(b);
            return y.width*y.height - x.width*x.height;
        });
        for (String key : ordered) {
            HomeGrid.Cell size = homeDraft.cells.get(key);
            HomeGrid.Cell slot = HomeGrid.nearest(arranged,key,size.at(0,0),HomeGrid.rows(homeDraft.cells));
            if (slot==null) { noRoom(); return; }
            arranged.put(key,slot);
        }
        changeHomeDraft(() -> homeDraft.cells.putAll(arranged),"edit:undo");
    }

    private void chooseDraftDockStyle() {
        String[] keys = {"full", "compact", "frameless", "square", "adaptive"};
        List<Runnable> actions = new ArrayList<>();
        for (String key : keys) actions.add(() -> changeHomeDraft(() -> homeDraft.dockStyle = key, "first:edit-options"));
        menu(t("Dock style", "סגנון סרגל"), Arrays.asList(t("Full width", "רוחב מלא"), t("Compact", "קומפקטי"),
                t("Frameless", "ללא מסגרת"), t("Square icons", "סמלים מרובעים"), t("Adaptive", "מותאם")), actions);
    }

    private void chooseDraftApps() {
        List<String> names = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        for (App app : visibleApps()) {
            if (homeDraft.apps.contains(app.id)) continue;
            names.add(app.label);
            actions.add(() -> changeHomeDraft(() -> {
                homeDraft.customDock = true;
                homeDraft.apps.add(0, app.id);
                if (homeDraft.apps.size() > 60) homeDraft.apps.remove(homeDraft.apps.size() - 1);
            }, "first:edit-options"));
        }
        if (names.isEmpty()) toast(t("All visible apps are already included.", "כל האפליקציות כבר נכללות."));
        else menu(t("Add app", "הוספת אפליקציה"), names, actions);
    }

    private void chooseDockSize() {
        List<String> names = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        for (int scale : new int[]{65, 80, 90, 100}) {
            names.add(scale + "%" + (homeDraft.dockScale == scale ? "   ✓" : ""));
            actions.add(() -> changeHomeDraft(() -> homeDraft.dockScale = scale, "edit:dock"));
        }
        names.add(homeDraft.dockTop ? t("Move to bottom", "העברה לתחתית") : t("Move to top", "העברה למעלה"));
        actions.add(() -> changeHomeDraft(() -> homeDraft.dockTop = !homeDraft.dockTop, "edit:dock"));
        names.add(t("Dock style", "סגנון הסרגל"));
        actions.add(this::chooseDraftDockStyle);
        menu(t("Dock", "סרגל"), names, actions);
    }

    private void chooseDockFolders() {
        List<String> names = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        for (String name : folderNames()) {
            names.add(name + (homeDraft.apps.contains("folder:" + name) ? "   ✓" : "   +"));
            actions.add(() -> pinFolder(name));
        }
        if (names.isEmpty()) toast(t("Create a folder in Apps first", "תחילה צרו תיקייה באפליקציות"));
        else menu(t("Dock folders", "תיקיות בסרגל"), names, actions);
    }

    private void pinFolder(String name) {
        if (!editingHome) beginHomeEdit();
        if (!editingHome) return;
        String key = "folder:" + name;
        if (!homeDraft.apps.contains(key) && homeDraft.apps.size() >= 60) {
            toast(t("This dock is full", "הסרגל מלא")); return;
        }
        changeHomeDraft(() -> {
            homeDraft.customDock = true;
            if (!homeDraft.apps.remove(key)) homeDraft.apps.add(0, key);
            dockPage = 0;
        }, "first:edit-options");
    }

    private void editDockItem(String token, String title, String focus) {
        if (!editingHome || !homeDraft.apps.contains(token)) return;
        menu(title, Arrays.asList(t("Move with arrows", "הזזה בעזרת החצים"),
                t("Remove from this dock", "הסרה מסרגל זה"), t("Dock size and position", "גודל ומיקום הסרגל")),
                Arrays.asList(() -> beginMove(token, true),
                        () -> changeHomeDraft(() -> { homeDraft.customDock = true; homeDraft.apps.remove(token); }, "first:edit-options"),
                        this::chooseDockSize));
    }

    private void beginMove(String key, boolean dock) {
        if (!editingHome || beforeMove != null) return;
        beforeMove = homeDraft.copy();
        isMovingDock = dock;
        movingWidget = key;
        render("home", (dock ? "app:lucent:" : "widget:") + key);
    }

    private void endMove(boolean place) {
        String focus = (isMovingDock ? "app:lucent:" : "widget:") + movingWidget;
        if (!place) homeDraft = beforeMove;
        else if (!beforeMove.apps.equals(homeDraft.apps) || !beforeMove.cells.equals(homeDraft.cells)) {
            if (homeUndo.size() >= 20) homeUndo.removeLast();
            homeUndo.push(beforeMove);
            homeRedo.clear();
        }
        if (isMovingDock) dockPage = Math.max(0, homeDraft.apps.indexOf(movingWidget)) / 6;
        beforeMove = null;
        movingWidget = null;
        isMovingDock = false;
        render("home", focus);
    }

    private boolean handleMoveKey(KeyEvent event) {
        int code = event.getKeyCode();
        boolean confirm = code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER;
        boolean options = code == KeyEvent.KEYCODE_MENU;
        boolean back = code == KeyEvent.KEYCODE_BACK;
        int dx = code == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : code == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : 0;
        int dy = code == KeyEvent.KEYCODE_DPAD_UP ? -1 : code == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : 0;
        if (confirm || options || back) {
            if (event.getAction() == KeyEvent.ACTION_UP) {
                String key = movingWidget;
                boolean dock = isMovingDock;
                endMove(!back);
                if (options) { if (dock) chooseDockSize(); else editPersonalWidget(key); }
            }
            return true;
        }
        if (dx == 0 && dy == 0) return false;
        if (event.getAction() != KeyEvent.ACTION_DOWN) return true;
        if (rtl()) dx = -dx;
        if (isMovingDock) {
            int index = homeDraft.apps.indexOf(movingWidget);
            if (index >= 0 && dx != 0 && index + dx >= 0 && index + dx < homeDraft.apps.size()) {
                java.util.Collections.swap(homeDraft.apps, index, index + dx);
                homeDraft.customDock = true;
                dockPage = (index + dx) / 6;
                render("home", "app:lucent:" + movingWidget);
            }
        } else if (widgetBoard != null) {
            HomeGrid.Cell old = homeDraft.cells.get(movingWidget);
            if (old == null) return true;
            HomeGrid.Cell next = old.at(old.x + dx, old.y + dy);
            if (next.y + next.height <= HomeGrid.rows(homeDraft.cells) && HomeGrid.fits(homeDraft.cells, movingWidget, next)) {
                homeDraft.cells.put(movingWidget, next);
                widgetBoard.place(focusTargets.get("widget:" + movingWidget), next);
            } else widgetBoard.reject();
        }
        return true;
    }

    private void browseLayouts() {
        if (phone != null) { managePhone(); return; }
        List<String> names = compositions.names();
        names.add(0,"");
        LinearLayout rail = horizontal();
        rail.setGravity(Gravity.CENTER);
        rail.setPadding(dp(10),dp(8),dp(10),dp(8));
        rail.setLayoutDirection(rtl()?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.addView(rail);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        AlertDialog dialog = new AlertDialog.Builder(this).setView(scroll).create();
        dialog.setOnDismissListener(d -> {
            layoutPreview=null;
            if (!isFinishing() && !isDestroyed()) render("settings","settings:saved-home");
        });
        search="";lucentExpanded=false;dockPage=0;
        TextView selected=null;
        for(String name:names) {
            TextView item = text((name.isEmpty()?t("Default","ברירת מחדל"):name)
                    +(name.equals(compositions.activeName())?"  ✓":""),15,WHITE,true);
            item.setBackground(lucentActionStyle());
            item.setGravity(Gravity.CENTER);
            item.setSingleLine(true); item.setMaxWidth(dp(210));item.setEllipsize(TextUtils.TruncateAt.END);
            item.setPaddingRelative(dp(14),0,dp(14),0);
            item.setFocusable(true);
            item.setOnFocusChangeListener((v,focused)->{
                if (!focused) return;
                layoutPreview=name.isEmpty()?new HomeLayouts.Layout():compositions.snapshot(name);
                render("home",null);
            });
            item.setOnClickListener(v-> {
                dialog.setOnDismissListener(null);
                dialog.dismiss();
                layoutPreview=null;
                if(name.isEmpty()) activateComposition(""); else {
                    render("settings","settings:saved-home");
                    layoutActions(name);
                }
            });
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(44));lp.setMarginStart(dp(6));
            rail.addView(item,lp);
            if(name.equals(compositions.activeName()))selected=item;
        }
        dialog.show();styleLucentDialog(dialog);
        dialog.getWindow().setGravity(Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        dialog.getWindow().setDimAmount(0);dialog.getWindow().setLayout(dp(706),-2);
        if(selected!=null){selected.setFocusableInTouchMode(true);selected.requestFocus();}
    }

    private void showSavedCompositions() { browseLayouts(); }

    private void layoutActions(String name) {
        menu(name, Arrays.asList(t("Activate", "הפעלה"), t("Duplicate", "שכפול"),
                    t("Edit","עריכה"), t("Rename","שינוי שם"), t("Delete layout", "מחיקת פריסה")), Arrays.asList(
                    () -> activateComposition(name),
                    () -> {
                        HomeLayouts.Layout source = compositions.snapshot(name);
                        if (source != null) {
                            beginHomeEdit();
                            homeDraft = source;
                            editedLayout = name;
                            render("home", "edit:save");
                            saveHomeEdit(true);
                        }
                    },
                    () -> {
                        HomeLayouts.Layout source=compositions.snapshot(name);
                        if(source==null)return;
                        beginHomeEdit();homeDraft=source;editedLayout=name;render("home","first:edit-options");
                    },
                    () -> textPrompt(t("Rename","שינוי שם"),name,32,next->{
                        if (!compositions.rename(name,next)) {toast(t("Check the name and available storage","בדקו את השם והאחסון הפנוי"));return;}
                        replaceScheduleName(name,next.trim());
                        browseLayouts();
                    }),
                    () -> {
                        AlertDialog confirmation = new AlertDialog.Builder(this).setTitle(t("Delete saved layout?", "למחוק פריסה שמורה?"))
                                .setMessage(name).setNegativeButton(t("Cancel", "ביטול"), null)
                                .setPositiveButton(t("Delete", "מחיקה"), (dialog, which) -> {
                                    if (!compositions.delete(name)) { layoutSaveFailed();return; }
                                    replaceScheduleName(name,"");
                                    composition = compositions.active();
                                    showSavedCompositions();
                                }).show();
                        styleLucentDialog(confirmation);
                    }));
    }

    private static final String[] PERIOD_KEYS={"lucentMorningLayout","lucentDayLayout","lucentDuskLayout","lucentEveningLayout"};
    private int currentPeriod=-1;
    private int period(){
        int hour=java.time.LocalTime.now().getHour();
        return hour<7 || hour>=22 ? 3 : hour<12 ? 0 : hour<18 ? 1 : 2;
    }
    private void replaceScheduleName(String old,String replacement){
        for(String key:PERIOD_KEYS)if(old.equals(profile.get(key,"")))profile.set(key,replacement);
        if(appliedSchedule.equals(old)){appliedSchedule="";scheduledComposition=null;refreshCompositionSchedule();}
    }
    private void chooseEveningLayout() {
        List<String> labels=new ArrayList<>();
        List<Runnable> actions=new ArrayList<>();
        String[] times={"07:00–12:00","12:00–18:00","18:00–22:00","22:00–07:00"};
        for(int i=0;i<4;i++){
            String key=PERIOD_KEYS[i],time=times[i],name=profile.get(key,"");
            labels.add(time+"   ·   "+(name.isEmpty()?t("Default Home","בית רגיל"):name));
            actions.add(()->choosePeriod(key,time));
        }
        menu(t("Home by time of day","בית לפי שעות היום"),labels,actions);
    }
    private void choosePeriod(String key,String time) {
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        labels.add(t("Off", "כבוי"));
        actions.add(() -> setPeriodLayout(key,""));
        String selected = profile.get(key, "");
        for (String name : compositions.names()) {
            labels.add(name + (name.equals(selected) ? "  ✓" : ""));
            actions.add(() -> setPeriodLayout(key,name));
        }
        menu(time, labels, actions);
    }

    private void setPeriodLayout(String key,String name) {
        profile.set(key, name);
        if(!key.equals(PERIOD_KEYS[period()])){chooseEveningLayout();return;}
        appliedSchedule = "";
        scheduledComposition = null;
        manualScheduleOverride = false;
        refreshCompositionSchedule();
        render("settings", "settings:schedule-home");
    }

    private boolean refreshCompositionSchedule() {
        int slot=period();
        boolean changed=currentPeriod!=slot;
        currentPeriod=slot;
        if(changed)manualScheduleOverride=false;
        String name=profile.get(PERIOD_KEYS[slot],"");
        if(name.equals(appliedSchedule) && !changed)return false;
        appliedSchedule = name;
        scheduledComposition = name.isEmpty() || manualScheduleOverride ? null : compositions.snapshot(name);
        return true;
    }

    private boolean activateComposition(String name) {
        if (!compositions.activate(name)) { layoutSaveFailed(); return false; }
        scheduledComposition = null;
        manualScheduleOverride = true;
        composition = compositions.active();
        lucentExpanded = false;
        search = "";
        render("home", null);
        return true;
    }

    private void layoutSaveFailed() {
        toast(t("Could not save the layout. Check storage and reopen the layout list.",
                "לא ניתן לשמור את הפריסה. בדקו את האחסון ופתחו מחדש את רשימת הפריסות."));
    }

    private String personalWidgetLabel(String key) {
        return WidgetCatalog.label(key,rtl());
    }

    private LucentWeather weather;
    private boolean hasMediaWidgets() {
        HomeLayouts.Layout layout = currentComposition();
        if (layout == null) return false;
        for (String key : layout.modules) {
            if ("resume".equals(key) || "latest".equals(key)) return true;
            List<String> stack = layout.stacks.get(key);
            if (stack != null && (stack.contains("resume") || stack.contains("latest"))) return true;
        }
        return false;
    }

    private void chooseCity() {
        textPrompt(t("City · Open-Meteo", "עיר · Open-Meteo"), "", 64, query -> weather.search(query, usesHebrew(), cities -> {
            if (isDestroyed() || !resumed) return;
            List<String> names = new ArrayList<>();
            List<Runnable> actions = new ArrayList<>();
            for (WeatherData.City city : cities) {
                names.add(city.name + "  " + city.region);
                actions.add(() -> weather.choose(city));
            }
            if (names.isEmpty()) toast(t("No match. Check connection and city.", "בדקו את החיבור ואת שם העיר"));
            else menu(t("Location", "מיקום"), names, actions);
        }));
    }

    private void widgetOptions(String key, List<String> labels, List<Runnable> actions) {
        if (!key.equals("shortcut")) return;
        labels.add(t("Choose app", "בחירת אפליקציה"));
        actions.add(() -> {
            List<String> names = new ArrayList<>();
            List<Runnable> choices = new ArrayList<>();
            for (App app : visibleApps()) {
                names.add(app.label);
                choices.add(() -> changeHomeDraft(() -> homeDraft.shortcut = app.id, "widget:shortcut"));
            }
            menu(personalWidgetLabel(key), names, choices);
        });
    }

    private final Map<String,Integer> stackPositions = new HashMap<>();

    private void chooseStack(String key) {
        List<String> extras = new ArrayList<>(homeDraft.stacks.getOrDefault(key, new ArrayList<>()));
        List<String> candidates = new ArrayList<>(HomeLayouts.MODULES);
        candidates.removeIf(item -> !HomeLayouts.stackLayer(key,item));
        String[] labels = new String[candidates.size()];
        boolean[] checked = new boolean[labels.length];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = personalWidgetLabel(candidates.get(i));
            checked[i] = extras.contains(candidates.get(i));
        }
        styleLucentDialog(new AlertDialog.Builder(this)
                .setTitle(t("Stack up to four more widgets", "הוספת עד ארבעה רכיבים לערימה"))
                .setMultiChoiceItems(labels, checked, (d,i,on) -> {
                    String item = candidates.get(i);
                    extras.remove(item);
                    if (on && extras.size() < 4) extras.add(item);
                    else if (on) {
                        ((AlertDialog)d).getListView().setItemChecked(i, false);
                        toast(t("Four additional widgets maximum", "עד ארבעה רכיבים נוספים"));
                    }
                }).setNegativeButton(t("Cancel","ביטול"),null)
                .setPositiveButton(t("Save","שמירה"),(d,w) -> changeHomeDraft(() -> {
                    if (extras.isEmpty()) homeDraft.stacks.remove(key);
                    else homeDraft.stacks.put(key, extras);
                    stackPositions.clear();
                }, "widget:" + key)).show());
    }

    private LinearLayout personalWidgetCard(String baseKey, HomeLayouts.Layout active, int width, int height, boolean preview) {
        List<String> layers = active.stacks.get(baseKey);
        int total = layers == null ? 1 : 1 + layers.size();
        String positionKey = compositions.activeName() + "/" + baseKey;
        int position = preview ? 0 : stackPositions.getOrDefault(positionKey, 0) % total;
        String key = position == 0 ? baseKey : layers.get(position - 1);
        String title = position == 0 ? active.titles.getOrDefault(baseKey, personalWidgetLabel(key)) : personalWidgetLabel(key);
        if (total > 1) title += "  ·  " + (position + 1) + "/" + total;
        LucentWidget card = new LucentWidget(this, profile, title, width, height, preview, usesHebrew(), lucentLight, accent());
        card.refreshEvery(active.intervals.get(key));
        Runnable click = this::beginHomeEdit;
        switch (key) {
            case "ip": card.localAddress(); click = () -> alert(quickLabel("network"),networkDetails()); break;
            case "cpu": card.cpu(); click = () -> render("dashboard",null); break;
            case "photos":
                card.photo(this,worker,animationMs()>0);
                click = () -> AmbientSlideshow.configure(this,profile,rtl(),this::styleLucentDialog);
                break;
            case "server": card.serverStatus(); click = this::serverHealth; break;
            case "sensor":
                card.actionSummary(HomeAssistant.configured(this) ? t("Refresh sensor","רענון חיישן")
                        : t("Set up a sensor","הגדרת חיישן"), t("Read only","לקריאה בלבד"));
                click = this::homeAssistant;
                break;
            case "music":
                card.playing(null);
                click = () -> {
                    if (!LucentNotificationAccess.isAuthorized(this)) render("playing",null);
                    else musicStage();
                };
                break;
            case "spaces":
                LocalSpaces spaces = new LocalSpaces(this);
                card.actionSummary(spaces.currentId()==0 ? t("Original Home","הבית המקורי") : spaces.current(),
                        t("Choose a Space","בחירת מרחב")+"  ·  "+spaces.names().size());
                click = this::spacePicker;
                break;
            case "routines":
                int enabled = 0;
                if (routines.available()) for (RoutineEngine.Rule rule : routines.rules())
                    if (rule.enabled && rule.manual) enabled++;
                card.actionSummary(enabled>0 ? t("Manual","ידניות")+"  ·  "+enabled : t("Manage","ניהול"),
                        t("Review before running","בדיקה לפני הפעלה"));
                click = this::widgetRoutines;
                break;
            case "controls":
                card.actionSummary(t("Control Center","מרכז הבקרה"),t("Open shortcuts","פתיחת קיצורים"));
                click = this::showControlCenter;
                break;
            case "network": card.network(); click = () -> openQuick(0); break;
            case "storage": case "system": card.capacity(key.equals("storage")); click = () -> render("dashboard", null); break;
            case "analog": card.analog(); click = () -> openCalendar("home"); break;
            case "clock": case "date": card.calendarFace(key.equals("clock"), profile.get("clockStyle", "device")); click = () -> openCalendar("home"); break;
            case "calendar": if (!preview) refreshHomeAgenda(); card.agenda(homeAgenda, hasCalendarPermission()); click = () -> openCalendar("home"); break;
            case "countdown": card.countdown(active.countdown); break;
            case "text": card.note(active.note); break;
            case "playing": card.playing(null); click = () -> render("playing", null); break;
            case "weather": case "temperature": case "hourly": case "forecast":
                if (weather == null) weather = new LucentWeather(this);
                card.weather(weather, key); click = this::chooseCity; break;
            case "resume": case "latest":
                List<Jellyfin.Item> items = feed == null ? null : key.equals("resume") ? feed.resume : feed.movies;
                if (items == null || items.isEmpty()) card.empty(t("No media available", "אין מדיה זמינה"));
                else if ("latest".equals(key)) {
                    Runnable movie = card.movieRotation(items, feed.offline, jellyfin, animationMs() > 0,
                            () -> resumed && "home".equals(page) && !lucentExpanded && !editingHome && !curtain
                                    && !safe() && phonePreview == null && layoutPreview == null && previewPreset == null);
                    if (movie != null) click = movie;
                } else {
                    Jellyfin.Item item = items.get(0);
                    loadVisibleArtwork(card.jellyfin(item, feed.offline), item, false);
                    click = () -> jellyfin.show(item);
                }
                break;
            case "folders":
                List<String> roots=preferredFolders(folderTree().roots());
                if (roots.isEmpty()) card.empty(t("No folders","אין תיקיות"));
                else {
                    LinearLayout strip = horizontal();
                    int max = Math.min(roots.size(),width>=245?3:2);
                    for (int i=0;i<max;i++) {
                        String folder = roots.get(i);
                        LinearLayout folderCard = vertical();
                        folderCard.addView(folderPreview(folder),new LinearLayout.LayoutParams(-1,dp(Math.min(height-39,80))));
                        TextView label = text(folder,11,WHITE,true);
                        label.setSingleLine(true); label.setEllipsize(TextUtils.TruncateAt.END);
                        folderCard.addView(label);
                        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,-2,1);lp.setMarginEnd(dp(4));
                        strip.addView(folderCard,lp);
                    }
                    card.addView(strip);
                }
                click = this::showPersonalFolders; break;
            default:
                boolean single = key.equals("shortcut");
                List<App> list = namedApps(single ? Arrays.asList(active.shortcut) : key.equals("frequent") ?
                        (suggestionsEnabled() ? recommendations.ranked() : new ArrayList<String>()) : profile.list(key.equals("recent") ? "recents" : "favorites"), false);
                List<Drawable> images = new ArrayList<>();
                for (App app : list) {
                    Drawable art = app.banner == null ? app.icon : app.banner;
                    if (art != null) images.add(cloneIcon(art));
                    if (images.size() == 5) break;
                }
                if (key.equals("frequent") && !suggestionsEnabled()) card.empty(t("Local suggestions off", "הצעות מקומיות כבויות"));
                else if (list.isEmpty()) card.empty(t("No apps yet", "אין אפליקציות עדיין"));
                else {
                    card.apps(images, list.get(0).label, single);
                    click = single ? () -> launchApp(list.get(0)) : () -> showPersonalAppOverlay(personalWidgetLabel(key), list);
                }
        }
        if (!preview) {
            Runnable open = click;
            Runnable cycle = () -> {
                stackPositions.put(positionKey, (position + 1) % total);
                render("home", "widget:" + baseKey);
            };
            focusable(card, "widget:" + baseKey, 0xff253a49, 17, false, total == 1 ? open : cycle);
            if (total > 1) {
                card.setContentDescription(title + t(". Select for next, hold to open", ". לחיצה לבא, לחיצה ארוכה לפתיחה"));
                card.setOnLongClickListener(v -> {
                    List<String> labels = new ArrayList<>();
                    List<Runnable> actions = new ArrayList<>();
                    labels.add(t("Open ", "פתיחה · ") + personalWidgetLabel(key));
                    actions.add(open);
                    for (int i = 0; i < total; i++) {
                        final int target = i;
                        labels.add(personalWidgetLabel(i == 0 ? baseKey : layers.get(i-1)) + (position == i ? "  ✓" : ""));
                        actions.add(() -> {
                            stackPositions.put(positionKey, target);
                            render("home","widget:" + baseKey);
                        });
                    }
                    labels.add(t("Edit Home", "עריכת הבית"));
                    actions.add(this::beginHomeEdit);
                    menu(t("Widget stack","ערימת רכיבים"), labels, actions);
                    return true;
                });
            }
        }
        StateListDrawable background = new StateListDrawable();
        background.addState(new int[]{android.R.attr.state_focused}, lucentActionStyle());
        String tone = active.colors.get(baseKey), opacity = active.opacity.get(baseKey);
        Drawable surface = lucentGlass(card,17,true);
        if (tone != null || opacity != null) {
            int index = HomeLayouts.Layout.COLORS.indexOf(tone);
            int[] colors = lucentLight ? new int[]{0xd9ebf7,0xceeee3,0xe5daf6,0xf8e5c6}
                    : new int[]{0x223e58,0x16473e,0x3e3156,0x503d24};
            int rgb = index<0 ? (lucentLight?0xe2e6ea:0x1a2738) : colors[index];
            int alpha = TypographyStudio.highContrast(profile) || "solid".equals(opacity) ? 255
                    : "soft".equals(opacity) ? 142 : 207;
            GradientDrawable glass = shape((alpha<<24)|rgb,17);
            glass.setStroke(Math.max(1,dp(1)),lucentLight?0x52869bac:0x52ffffff);
            surface = glass;
        }
        background.addState(new int[]{}, surface);
        card.setBackground(background);
        return card;
    }

    private void widgetRoutines() {
        if (phone != null || !routines.available()) { showRoutines(); return; }
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        for (RoutineEngine.Rule rule : routines.rules()) {
            if (!rule.enabled || !rule.manual) continue;
            labels.add(rule.name);
            actions.add(() -> RoutineEditor.openRule(this,rtl(),routines,routineHost,rule.id));
        }
        if (labels.isEmpty()) { showRoutines(); return; }
        labels.add(t("Manage routines","ניהול שגרות"));
        actions.add(this::showRoutines);
        menu(t("Manual routines","שגרות ידניות"),labels,actions);
    }

    private void choosePersonalWidgets() { choosePersonalWidgets(""); }

    private void choosePersonalWidgets(String query) {
        if (homeDraft == null || !editingHome) return;
        ScrollView scroll = new ScrollView(this);
        LinearLayout gallery = vertical();
        gallery.setLayoutDirection(rtl() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        gallery.setPadding(dp(12), dp(6), dp(12), dp(10));
        scroll.addView(gallery);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(t("Home widgets", "רכיבי מסך הבית")).setView(scroll).create();
        TextView searchWidgets = text(query.isEmpty() ? t("Search widgets","חיפוש רכיבים")
                : t("Clear search","ניקוי החיפוש")+"  ·  "+query,16,WHITE,true);
        searchWidgets.setFocusable(true);
        searchWidgets.setSingleLine(true);
        searchWidgets.setEllipsize(TextUtils.TruncateAt.END);
        searchWidgets.setPaddingRelative(dp(16),dp(12),dp(16),dp(12));
        searchWidgets.setBackground(lucentActionStyle());
        searchWidgets.setOnClickListener(v -> {
            dialog.dismiss();
            if (query.isEmpty()) textPrompt(t("Search widgets","חיפוש רכיבים"),"",48,this::choosePersonalWidgets);
            else choosePersonalWidgets();
        });
        gallery.addView(searchWidgets);
        int found = 0;
        for (WidgetCatalog.Section group : WidgetCatalog.SECTIONS) {
            List<String> section = WidgetCatalog.filter(group,query,homeDraft.titles);
            if (section.isEmpty()) continue;
            found += section.size();
            TextView heading = text(group.label(rtl()),18,WHITE,true);
            heading.setPaddingRelative(dp(8),dp(14),dp(8),dp(5));
            gallery.addView(heading);
            LinearLayout row = null;
            for (String key : section) {
            if (row == null || row.getChildCount() == 3) { row = horizontal(); gallery.addView(row); }
            boolean installed = homeDraft.modules.contains(key);
            LinearLayout item = vertical();
            item.setPadding(dp(6), dp(6), dp(6), dp(6));
            item.addView(personalWidgetCard(key, homeDraft, 213, 112, true), new LinearLayout.LayoutParams(-1, dp(112)));
            item.addView(text(personalWidgetLabel(key) + (installed ? "  ✓" : "  +"), 13, WHITE, true));
            item.setFocusable(true);
            item.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            item.setBackground(lucentActionStyle());
            item.setOnClickListener(v -> {
                dialog.dismiss();
                if (installed) editPersonalWidget(key); else chooseWidgetFootprint(key);
            });
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(225), -2);
            size.setMargins(dp(3),dp(3),dp(3),dp(3));
            row.addView(item, size);
            }
        }
        if (found==0) gallery.addView(text(t("No matching widgets","לא נמצאו רכיבים מתאימים"),16,SUBTLE,false));
        dialog.show();
        styleLucentDialog(dialog);
        dialog.getWindow().setLayout(dp(740), dp(446));
        searchWidgets.requestFocus();
        if (animationMs()>0) { gallery.setAlpha(.1f);gallery.animate().alpha(1f).setDuration(animationMs()).start(); }
    }

    private void chooseWidgetFootprint(String key) {
        LinearLayout panel=vertical();
        panel.setGravity(Gravity.CENTER);
        panel.setPadding(dp(16),dp(16),dp(16),dp(16));
        FrameLayout stage=new FrameLayout(this);
        panel.addView(stage,new LinearLayout.LayoutParams(-1,dp(176)));
        LinearLayout row=horizontal();
        panel.addView(row);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(personalWidgetLabel(key)).setView(panel).create();
        for (int[] shape : new int[][]{{4,2},{6,2},{6,3},{4,4},{8,4}}) {
            int w=shape[0],h=shape[1];
            TextView size=text(w+" × "+h,14,WHITE,true);
            size.setTextDirection(View.TEXT_DIRECTION_LTR);
            size.setGravity(Gravity.CENTER);
            size.setFocusable(true);
            size.setBackground(lucentActionStyle());
            size.setOnFocusChangeListener((v,focused)->{
                if (!focused) return;
                int width=(getResources().getConfiguration().screenWidthDp-76)*w/20-8,height=h*41-8;
                stage.removeAllViews();
                stage.addView(personalWidgetCard(key,homeDraft,width,height,true),
                        new FrameLayout.LayoutParams(dp(width),dp(height),Gravity.CENTER));
                if (animationMs()>0) { stage.setAlpha(.4f);stage.animate().alpha(1).setDuration(animationMs()).start(); }
            });
            size.setOnClickListener(v->{dialog.dismiss(); addPersonalWidget(key,w,h);});
            row.addView(size,new LinearLayout.LayoutParams(dp(78),dp(44)));
        }
        dialog.show(); styleLucentDialog(dialog); dialog.getWindow().setLayout(dp(472),-2);
        row.getChildAt(0).setFocusableInTouchMode(true);
        row.getChildAt(0).requestFocus();
    }

    private void addPersonalWidget(String key,int w,int h) {
        if (!editingHome || !HomeLayouts.MODULES.contains(key) || homeDraft.modules.contains(key)) return;
        HomeGrid.Cell cell = HomeGrid.nearest(homeDraft.cells, key, new HomeGrid.Cell(0, 0, w, h), HomeGrid.rows(homeDraft.cells));
        if (cell == null) { noRoom(); return; }
        changeHomeDraft(() -> {
            homeDraft.modules.add(key);
            homeDraft.cells.put(key, cell);
        }, "widget:" + key);
    }

    private void noRoom() {
        toast(t("No free space. Move or shrink another widget first.", "אין מקום פנוי. הזיזו או הקטינו רכיב אחר תחילה."));
    }

    private void resizeWidget(String key) {
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        HomeGrid.Cell old = homeDraft.cells.get(key);
        for (int[] dimensions : new int[][]{{4,2}, {6,2}, {6,3}, {4,4}, {8,4}}) {
            int w = dimensions[0], h = dimensions[1];
            HomeGrid.Cell next = HomeGrid.nearest(homeDraft.cells, key,
                    new HomeGrid.Cell(old.x, old.y, w, h), HomeGrid.rows(homeDraft.cells));
            labels.add("\u200e" + w + " × " + h + (w == old.width && h == old.height ? "   ✓" :
                    next == null ? t("  ·  No room", "  ·  אין מקום") : ""));
            actions.add(() -> {
                if (next == null) { noRoom(); return; }
                changeHomeDraft(() -> {
                    homeDraft.cells.put(key, next);
                    if (w > 4) homeDraft.wide.add(key); else homeDraft.wide.remove(key);
                }, "widget:" + key);
            });
        }
        menu(personalWidgetLabel(key), labels, actions);
    }

    private void editPersonalWidget(String key) {
        if (!editingHome || !homeDraft.cells.containsKey(key)) return;
        String focus = "widget:" + key;
        List<String> labels = new ArrayList<>(Arrays.asList(
                t("Move with arrows", "הזזה בעזרת החצים"),
                t("Resize", "שינוי גודל"), t("Remove widget", "הסרת רכיב")));
        List<Runnable> actions = new ArrayList<>(Arrays.asList(
                () -> beginMove(key, false), () -> resizeWidget(key),
                () -> changeHomeDraft(() -> {
                    homeDraft.modules.remove(key); homeDraft.cells.remove(key);
                    homeDraft.stacks.remove(key); homeDraft.titles.remove(key);
                    homeDraft.colors.remove(key); homeDraft.opacity.remove(key); homeDraft.intervals.remove(key);
                    homeDraft.wide.remove(key); homeDraft.bottomModules.remove(key);
                }, "edit:widgets")));
        if ("text".equals(key)) {
            labels.add(t("Edit text", "עריכת טקסט"));
            actions.add(() -> textPrompt(t("Widget text", "טקסט לרכיב"), homeDraft.note, 100,
                    text -> changeHomeDraft(() -> homeDraft.note = text, focus)));
        }
        if ("countdown".equals(key)) {
            labels.add(t("Set target date", "הגדרת תאריך יעד"));
            actions.add(() -> textPrompt(t("Target date · YYYY-MM-DD", "תאריך יעד · YYYY-MM-DD"), homeDraft.countdown, 10, input -> {
                try {
                    java.time.LocalDate target = java.time.LocalDate.parse(input);
                    changeHomeDraft(() -> homeDraft.countdown = target.toString(), focus);
                } catch (java.time.DateTimeException invalid) {
                    toast(t("Enter a calendar date in YYYY-MM-DD format.", "יש להזין תאריך בפורמט YYYY-MM-DD."));
                }
            }));
        }
        labels.add(t("Card color","צבע הכרטיס"));
        actions.add(() -> widgetSurface(key,true));
        labels.add(t("Card opacity","אטימות הכרטיס"));
        actions.add(() -> widgetSurface(key,false));
        labels.add(t("Widget stack", "ערימת רכיבים"));
        actions.add(() -> chooseStack(key));
        labels.add(t("Custom title", "כותרת מותאמת"));
        actions.add(() -> textPrompt(t("Title · clear to reset","כותרת · מחיקה לאיפוס"),
                homeDraft.titles.getOrDefault(key,""), 24, name -> changeHomeDraft(() -> {
                    String cleaned = PhoneDraft.cleanName(name);
                    if (cleaned.isEmpty()) homeDraft.titles.remove(key);
                    else homeDraft.titles.put(key, cleaned);
                }, focus)));
        if (HomeLayouts.Layout.REFRESHABLE.contains(key)) {
            String current = homeDraft.intervals.get(key);
            String period = "photos".equals(key) ? t("Time per photo","זמן לתמונה")
                    : "server".equals(key) ? t("Refresh displayed result","רענון תוצאת הבדיקה")
                    : t("Refresh interval","זמן בין רענונים");
            labels.add(period+"  ·  "+(current==null?t("Default","ברירת מחדל"):current+t(" sec"," שנ׳")));
            actions.add(() -> {
                List<String> names = new ArrayList<>();
                List<Runnable> choices = new ArrayList<>();
                names.add(t("Default","ברירת מחדל"));
                choices.add(() -> changeHomeDraft(() -> homeDraft.intervals.remove(key),focus));
                for (String seconds : HomeLayouts.Layout.SECONDS) {
                    names.add(seconds+t(" sec"," שנ׳")+(seconds.equals(current)?"  ✓":""));
                    choices.add(() -> changeHomeDraft(() -> homeDraft.intervals.put(key,seconds),focus));
                }
                menu(period,names,choices);
            });
        }
        widgetOptions(key, labels, actions);
        menu(personalWidgetLabel(key), labels, actions);
    }

    private void widgetSurface(String key, boolean color) {
        Map<String,String> values=color?homeDraft.colors:homeDraft.opacity;
        List<String> options=new ArrayList<>(color?HomeLayouts.Layout.COLORS:HomeLayouts.Layout.OPACITY);
        options.add(0,"");
        String[] labels=color?new String[]{t("Default","ברירת מחדל"),t("Ice","קרח"),t("Mint","מנטה"),
                t("Violet","סגול"),t("Amber","ענבר")}:new String[]{t("Default","ברירת מחדל"),
                t("Sheer","שקוף למחצה"),t("Balanced","מאוזן"),t("Solid","אטום")};
        AlertDialog picker=new AlertDialog.Builder(this).setTitle(personalWidgetLabel(key))
                .setSingleChoiceItems(labels,options.indexOf(values.getOrDefault(key,"")),(d,i)->{
                    d.dismiss();
                    changeHomeDraft(()->{
                        if (i==0) values.remove(key); else values.put(key,options.get(i));
                    },"widget:"+key);
                }).setNegativeButton(t("Cancel","ביטול"),null).show();
        styleLucentDialog(picker);
    }

    private void showPersonalModules(HomeLayouts.Layout active) {
        if (active == null || (!editingHome && active.modules.isEmpty())) return;
        widgetBoard = new WidgetBoard(this, active.cells, editingHome, animationMs());
        int available = getResources().getConfiguration().screenWidthDp - 76;
        for (String key : active.modules) {
            HomeGrid.Cell cell = active.cells.get(key);
            if (cell == null) continue;
            int width = cell.width * available / HomeGrid.COLUMNS - 8, height = cell.height * 41 - 8;
            LinearLayout card = personalWidgetCard(key, active, width, height, editingHome);
            if (editingHome) {
                String id = "widget:" + key;
                Drawable glass = card.getBackground();
                focusable(card, id, 0xff253a49, 17, false, () -> editPersonalWidget(key));
                if (glass != null) card.setBackground(glass);
                GradientDrawable ring = shape(Color.TRANSPARENT, 17);
                focusStroke(ring,2,0xffd8eeff);
                StateListDrawable outline = new StateListDrawable();
                outline.addState(new int[]{android.R.attr.state_focused}, ring);
                card.setForeground(outline);
                card.setOnLongClickListener(v -> { beginMove(key, false); return true; });
            }
            widgetBoard.place(card, cell);
            if (key.equals(movingWidget) && !isMovingDock) widgetBoard.select(card);
        }
        // Parallax damages the whole screen. Keep the stationary, bounded widget plane
        // on the GPU so each animation frame does not replay every glass rim and glyph.
        if (!editingHome && profile.enabled("lucentDepth",false) && animationMs()>0 &&
                HomeGrid.rows(active.cells)<=HomeGrid.ROWS && active.modules.size()>=3 &&
                (long)dp(available)*dp(246)<=1_050_000L) {
            widgetBoard.setLayerType(View.LAYER_TYPE_HARDWARE,null);
        }
        body.addView(widgetBoard, new LinearLayout.LayoutParams(-1, -2));
    }

    private void showAppSwitcher() {
        List<App> combined = namedApps(profile.list("recents"), false);
        MediaController session=activeMedia();
        if (session!=null && MediaSessions.playing(session.getPlaybackState())) {
            App playing=apps.get(session.getPackageName());
            if (playing!=null && !profile.list("hidden").contains(playing.id)) {
                combined.remove(playing);
                combined.add(0,playing);
            }
        }
        for (App app : namedApps(profile.list("favorites"), false)) if (!combined.contains(app)) combined.add(app);
        if (combined.isEmpty()) combined.addAll(visibleApps());
        showPersonalAppOverlay(t("App switcher", "מעבר בין אפליקציות"), combined);
    }

    private FolderTree folderTree() {
        JSONObject details=new JSONObject();
        try {
            for (String name:profile.categoriesList()) {
                String parent=profile.folderDetail(name,"parent");
                if (!parent.isEmpty()) details.put(name,new JSONObject().put("parent",parent));
            }
        } catch (org.json.JSONException invalid) { details=new JSONObject(); }
        return new FolderTree(profile.categoriesList(),details);
    }

    private void chooseParent(String name) {
        FolderTree tree=folderTree();
        String current=tree.parentOf(name);
        List<String> labels=new ArrayList<>();
        List<Runnable> choices=new ArrayList<>();
        List<String> candidates=tree.roots();
        candidates.add(0,"");
        for (String parent:candidates) {
            if (!tree.canNest(name,parent)) continue;
            labels.add((parent.isEmpty()?t("Top level","רמה ראשית"):parent)+(parent.equals(current)?"   ✓":""));
            choices.add(()->{
                if (parent.equals(current)) return;
                if (editFolders(state->state.moveInto(name,parent))) render("categories","category:"+name);
            });
        }
        menu(t("Move folder","העברת תיקייה")+" · "+name,labels,choices);
    }

    private List<String> folderNames() { return profile.categoriesList(); }

    private static final int[] FOLDER_COLORS = {0xff344d63, 0xff3a665f, 0xff66537d, 0xff815266, 0xff866445};
    private int folderColor(String name) {
        String choice = profile.folderDetail(name, "color");
        if (choice.matches("[0-4]")) return FOLDER_COLORS[Integer.parseInt(choice)];
        return FOLDER_COLORS[Math.floorMod(name.hashCode(), FOLDER_COLORS.length)];
    }

    private List<String> preferredFolders(List<String> source) {
        List<String> ordered=new ArrayList<>(source);
        ordered.sort(java.util.Comparator.comparingInt(name->"yes".equals(profile.folderDetail(name,"pinned"))?0:1));
        return ordered;
    }

    private List<String> folderMembers(String name) {
        String rule=profile.folderDetail(name,"smart");
        List<String> saved=profile.categoryApps(name);
        return rule.isEmpty()?saved:resolveSmart(rule,saved);
    }

    private List<String> resolveSmart(String rule,List<String> saved) {
        List<FolderRules.App> catalog=new ArrayList<>();
        for (App item:visibleApps()) catalog.add(new FolderRules.App(folderEntry(item),item.installed));
        return FolderRules.resolve(rule,saved,catalog,
                "frequent".equals(rule) && suggestionsEnabled()?recommendations.ranked():java.util.Collections.emptyList(),
                profile.list("recents"),profile.list("favorites"),System.currentTimeMillis());
    }

    private void chooseSmartRule(String name) {
        Map<String,String> rules=new LinkedHashMap<>();
        rules.put("manual",t("Manual only","בחירה ידנית בלבד"));
        rules.put("installed",t("Installed in the last 30 days","הותקנו ב־30 הימים האחרונים"));
        rules.put("favorite",t("Favorites","מועדפים"));
        rules.put("recent",t("Recently opened","נפתחו לאחרונה"));
        if (suggestionsEnabled()) rules.put("frequent",t("Frequently used","בשימוש תכוף"));
        for (AppFolders.Kind kind:AppFolders.Kind.values()) rules.put("kind:"+kind.name(),kind.label(rtl()));
        String selected=profile.folderDetail(name,"smart");
        List<String> labels=new ArrayList<>();
        List<Runnable> actions=new ArrayList<>();
        for (Map.Entry<String,String> option:rules.entrySet()) {
            String rule=option.getKey();
            labels.add(option.getValue()+(rule.equals(selected.isEmpty()?"manual":selected)?"   ✓":""));
            actions.add(()->{
                List<String> saved=profile.categoryApps(name);
                List<String> live=resolveSmart(rule,saved);
                live.removeAll(saved);
                List<String> example=new ArrayList<>();
                for (App item:namedApps(live,false)) if (example.size()<5) example.add(item.label);
                String message=t("Manually chosen apps stay first. Matching apps update when you open the folder.",
                        "אפליקציות שנבחרו ידנית נשארות ראשונות. ההתאמות מתעדכנות בפתיחת התיקייה.")
                        +"\n\n"+t("Additional matches","התאמות נוספות")+"  ·  "+live.size()+"\n"+TextUtils.join("  ·  ",example);
                styleLucentDialog(new AlertDialog.Builder(this).setTitle(option.getValue()).setMessage(message)
                        .setNegativeButton(t("Cancel","ביטול"),null)
                        .setPositiveButton(t("Apply","החלה"),(d,w)->{
                            if (!saved.equals(profile.categoryApps(name))) { showStaleFolders(); return; }
                            if (editFolders(f->f.style(name,"smart",rule))) refreshFolderPage(name);
                        }).show());
            });
        }
        menu(t("Smart folder","תיקייה חכמה")+"  ·  "+name,labels,actions);
    }

    private void folderIcon(String name) {
        String selected=profile.folderDetail(name,"icon");
        List<String> labels=new ArrayList<>();
        List<Runnable> actions=new ArrayList<>();
        String[] titles={t("None","ללא"),t("Star","כוכב"),t("Heart","לב"),t("Diamond","יהלום"),
                t("Play","הפעלה"),t("Music","מוזיקה"),t("Spark","ניצוץ")};
        int i=0;
        for (String mark:Arrays.asList("","★","♥","◆","▶","♫","✦")) {
            labels.add((mark.isEmpty()?"":mark+"   ")+titles[i++]+(mark.equals(selected)?"   ✓":""));
            actions.add(()->setFolderIcon(name,mark));
        }
        boolean custom=!selected.startsWith("app:") && !selected.isEmpty()
                && selected.codePoints().allMatch(Character::isLetterOrDigit);
        labels.add(t("Custom initials","ראשי תיבות אישיים")+(custom?"   ·   "+selected:""));
        actions.add(()->textPrompt(t("One or two letters or digits","אות אחת או שתיים, או ספרות"),
                custom?selected:"",4,value->{
                    if (!value.isEmpty() && value.codePoints().allMatch(Character::isLetterOrDigit)
                            && FolderRules.validIcon(value)) setFolderIcon(name,value);
                    else toast(t("Use one or two letters or digits","יש להזין אות אחת או שתיים, או ספרות"));
                }));
        if (!visibleApps().isEmpty()) {
            labels.add(t("Choose an app icon","בחירת סמל אפליקציה")+(selected.startsWith("app:")?"   ✓":""));
            actions.add(()->{
                List<String> names=new ArrayList<>();
                List<Runnable> choices=new ArrayList<>();
                for (App app:visibleApps()) {
                    String key="app:"+app.id;
                    if (app.icon==null || !FolderRules.validIcon(key)) continue;
                    names.add(app.label+(key.equals(selected)?"   ✓":""));
                    choices.add(()->setFolderIcon(name,key));
                }
                if (names.isEmpty()) toast(t("No app icons available","אין סמלי אפליקציות זמינים"));
                else menu(t("App icon","סמל אפליקציה"),names,choices);
            });
        }
        menu(t("Folder icon","סמל תיקייה")+"   ·   "+name,labels,actions);
    }

    private void setFolderIcon(String name,String value) {
        if (editFolders(f->f.style(name,"icon",value))) refreshFolderPage(name);
    }

    private void folderAppearance(String name) {
        List<String> labels=new ArrayList<>();
        List<Runnable> actions=new ArrayList<>();
        String[] titles={t("Automatic","אוטומטי"),t("App mosaic","פסיפס אפליקציות"),t("First app poster","כרזת האפליקציה הראשונה"),t("Initial","אות ראשונה")};
        String selected=profile.folderDetail(name,"appearance");
        int index=0;
        for (String value:Arrays.asList("","mosaic","poster","monogram")) {
            labels.add(titles[index++]+(value.equals(selected)?"   ✓":""));
            actions.add(()->{ if (editFolders(f->f.style(name,"appearance",value))) refreshFolderPage(name); });
        }
        menu(t("Folder appearance","מראה התיקייה"),labels,actions);
    }

    private View folderPreview(String name) { return folderPreview(name, folderMembers(name)); }

    private View folderPreview(String name, List<String> members) {
        List<Drawable> images = new ArrayList<>();
        String appearance=profile.folderDetail(name,"appearance");
        for (App app : namedApps(members, false)) {
            Drawable image = app.banner == null ? app.icon : app.banner;
            images.add(image == null ? getDrawable(R.drawable.launcher_icon) : cloneIcon(image));
            if (images.size()==4 || "poster".equals(appearance)) break;
        }
        FolderArt art = new FolderArt(this, images, folderColor(name));
        String badge=profile.folderDetail(name,"icon");
        if (FolderRules.validIcon(badge)) {
            if (badge.startsWith("app:")) {
                for (App app:namedApps(java.util.Collections.singletonList(badge.substring(4)),false))
                    if (app.icon!=null) art.badge("",cloneIcon(app.icon));
            } else art.badge(badge,null);
        }
        if ("monogram".equals(appearance)) art.monogram(name);
        String token = profile.folderDetail(name, "art");
        if (!token.isEmpty() && appearance.isEmpty()) {
            android.graphics.Bitmap cached = folderArtwork.get(token);
            if (cached != null) art.cover(cached);
            else worker.execute(() -> {
                android.graphics.Bitmap loaded = LocalArtwork.folder(this, token);
                if (loaded != null) handler.post(() -> {
                    if (isDestroyed() || !token.equals(profile.folderDetail(name, "art"))) return;
                    folderArtwork.put(token, loaded);
                    art.cover(loaded);
                });
            });
        }
        return art;
    }

    private void importFolderArtwork(String name, Uri uri) {
        String token = java.util.UUID.randomUUID().toString().replace("-", "");
        worker.execute(() -> {
            try {
                LocalArtwork.importFolder(this, token, uri);
                handler.post(() -> {
                    if (isDestroyed() || !folderNames().contains(name)) {
                        LocalArtwork.removeFolder(this, token);
                        return;
                    }
                    setFolderCover(name, token);
                });
            } catch (IOException | RuntimeException failure) {
                handler.post(() -> { if (!isDestroyed()) toast(t("Could not open that image", "לא ניתן לפתוח את התמונה")); });
            }
        });
    }

    private void setFolderCover(String name, String token) {
        String old = profile.folderDetail(name, "art");
        if (editFolders(folders -> {
            folders.style(name, "art", token);
            if (!token.isEmpty()) folders.style(name,"appearance","");
        })) {
            retireFolderCover(old);
            refreshFolderPage(name);
        } else retireFolderCover(token);
    }

    private void retireFolderCover(String token) {
        if (token.isEmpty()) return;
        for (String name : folderNames()) if (token.equals(profile.folderDetail(name, "art"))) return;
        folderArtwork.remove(token);
        LocalSpaces spaces = new LocalSpaces(this);
        worker.execute(() -> {
            if (!spaces.referencesArt(token)) LocalArtwork.removeFolder(this, token);
        });
    }

    private TextView folderCaption(String name) {
        TextView label = text(name, 13, WHITE, true);
        label.setGravity(Gravity.CENTER);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        return label;
    }

    private LinearLayout folderTile(String name, String id, Runnable click) {
        LinearLayout tile = vertical();
        tile.setPadding(dp(5), dp(5), dp(5), dp(5));
        tile.setContentDescription(name);
        tile.addView(folderPreview(name), new LinearLayout.LayoutParams(-1, dp(67)));
        tile.addView(folderCaption(name), new LinearLayout.LayoutParams(-1, dp(24)));
        focusable(tile, id, lucentLight ? 0xffdce5e9 : 0xff1a2c39, 15, true, click);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(134), -2);
        params.setMarginEnd(dp(10));
        tile.setLayoutParams(params);
        if (id.startsWith("panel:")) focusTargets.remove(id);
        return tile;
    }

    private LinearLayout folderSheet(String title) {
        LinearLayout panel = vertical();
        panel.setLayoutDirection(rtl() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        panel.setPaddingRelative(dp(20), dp(16), dp(20), dp(16));
        TextView heading = text(title, 23, WHITE, true);
        heading.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        heading.setSingleLine(true);
        heading.setEllipsize(TextUtils.TruncateAt.END);
        panel.addView(heading);
        return panel;
    }

    private LinearLayout folderShelf(LinearLayout panel) {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        LinearLayout strip = horizontal();
        strip.setClipChildren(false);
        strip.setClipToPadding(false);
        scroll.setClipToPadding(false);
        scroll.setPadding(0,dp(4),0,dp(7));
        strip.setPaddingRelative(dp(8), dp(12), dp(8), dp(14));
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.addView(strip);
        panel.addView(scroll, new LinearLayout.LayoutParams(-1, -2));
        return strip;
    }

    private TextView folderButton(LinearLayout parent, String label, String id, Runnable action) {
        TextView view = folderCaption(label);
        focusable(view, "panel:folder:" + id, 0xff1d3041, 13, false, action);
        focusTargets.remove("panel:folder:" + id);
        view.setBackground(lucentActionStyle());
        view.setPaddingRelative(dp(16), dp(10), dp(16), dp(10));
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-2, -2);
        size.setMarginEnd(dp(9));
        parent.addView(view, size);
        return view;
    }

    private void presentFolders(AlertDialog dialog, LinearLayout panel, View initial) {
        View origin = getCurrentFocus();
        String priorFocus = currentFocus();
        dialog.setView(panel);
        dialog.setOnDismissListener(window -> {
            if (isDestroyed() || isFinishing()) return;
            if (origin != null && origin.isAttachedToWindow()) origin.requestFocus();
            else if (priorFocus != null) requestFocus(priorFocus);
            scheduleAmbient();
        });
        dialog.setOnKeyListener((window, code, key) -> {
            scheduleAmbient();
            if (code != KeyEvent.KEYCODE_BACK || animationMs() == 0) return false;
            if (key.getAction() == KeyEvent.ACTION_UP && !key.isCanceled()) {
                panel.animate().cancel();
                panel.animate().alpha(0f).scaleX(.94f).scaleY(.91f).setDuration(motionDuration(125))
                        .withEndAction(dialog::cancel).start();
            }
            return true;
        });
        dialog.show();
        styleLucentDialog(dialog);
        if (dialog.getWindow() != null) {
            if (!lucentLight) dialog.getWindow().setBackgroundDrawable(shape(0xf21a2739,24));
            dialog.getWindow().setLayout(dp(Math.min(780, getResources().getConfiguration().screenWidthDp - 56)), -2);
        }
        initial.requestFocus();
        animateLucentOverlay(panel, origin);
    }

    private void showPersonalFolders() {
        if (folderNames().isEmpty()) { render("categories", null); return; }
        AlertDialog dialog = new AlertDialog.Builder(this).create();
        LinearLayout panel = folderSheet(t("App folders", "תיקיות אפליקציות"));
        LinearLayout strip = folderShelf(panel);
        for (String name : preferredFolders(folderTree().roots())) {
            strip.addView(folderTile(name, "panel:directory:" + name, () -> {
                dialog.dismiss();
                openFolder(name);
            }));
        }
        folderButton(panel, t("Manage folders", "ניהול תיקיות"), "manage", () -> {
            dialog.dismiss();
            render("categories", null);
        });
        presentFolders(dialog, panel, strip.getChildAt(0));
    }

    private void openFolder(String name) { openFolder(name, ""); }

    private void openFolder(String name, String selected) {
        if (!folderNames().contains(name)) return;
        List<App> members = namedApps(folderMembers(name), false);
        AlertDialog dialog = new AlertDialog.Builder(this).create();
        FolderTree tree=folderTree();
        List<String> children=preferredFolders(tree.children(name));
        String parent=tree.parentOf(name);
        LinearLayout panel = folderSheet(parent.isEmpty()?name:parent+"  /  "+name);
        if (!parent.isEmpty()) dialog.setOnCancelListener(d->openFolder(parent,"folder:"+name));
        String rule=profile.folderDetail(name,"smart");
        panel.addView(text("frequent".equals(rule) && !suggestionsEnabled() ? t("Local suggestions are off. Only manual picks are shown.","ההצעות המקומיות כבויות. מוצגות רק בחירות ידניות.")
                : !rule.isEmpty() ? t("Smart folder · Hold Select to manage a manual pick","תיקייה חכמה · לחיצה ארוכה לניהול בחירה ידנית")
                : !children.isEmpty() ? t("Select a folder or an app","בחירת תיקייה או אפליקציה") : members.isEmpty() ? t("No visible apps in this folder", "אין אפליקציות גלויות בתיקייה")
                : t("Hold Select on an app to move or remove it", "לחיצה ארוכה על אפליקציה כדי להזיז או להסיר אותה"), 14, SUBTLE, false));
        LinearLayout strip = folderShelf(panel);
        View initial = null;
        for (String child:children) {
            View tile=folderTile(child,"panel:child:"+child,()->{
                dialog.dismiss();
                openFolder(child);
            });
            strip.addView(tile);
            if (initial==null || selected.equals("folder:"+child)) initial=tile;
        }
        for (App app : members) {
            String id = "panel:folder-item:" + app.id;
            LinearLayout tile = vertical();
            tile.setPadding(dp(5), dp(5), dp(5), dp(4));
            tile.setContentDescription(app.label);
            ImageView art = new ImageView(this);
            art.setScaleType(ImageView.ScaleType.FIT_CENTER);
            Drawable artwork = app.banner == null ? app.icon : app.banner;
            art.setImageDrawable(artwork == null ? getDrawable(R.drawable.launcher_icon) : cloneIcon(artwork));
            art.setBackground(shape(0xff15232e, 9));
            art.setClipToOutline(true);
            tile.addView(art, new LinearLayout.LayoutParams(-1, dp(72)));
            tile.addView(folderCaption(app.label), new LinearLayout.LayoutParams(-1, dp(24)));
            focusable(tile, id, lucentLight ? 0xffdce5e9 : folderColor(name), 14, true, () -> {
                dialog.dismiss();
                launchApp(app);
            });
            focusTargets.remove(id);
            tile.setOnLongClickListener(view -> {
                dialog.dismiss();
                editFolderMember(name, app);
                return true;
            });
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(138), -2);
            size.setMarginEnd(dp(10));
            strip.addView(tile, size);
            if (initial == null || app.id.equals(selected)) initial = tile;
        }
        LinearLayout controls = horizontal();
        panel.addView(controls);
        TextView add = folderButton(controls, t("Choose apps", "בחירת אפליקציות"), "apps", () -> {
            dialog.dismiss();
            chooseFolderApps(name);
        });
        folderButton(controls, t("Edit folder", "עריכת תיקייה"), "edit", () -> {
            dialog.dismiss();
            manageCategory(name);
        });
        if(animationMs()>0 && selected.isEmpty()){
            for(int i=0;i<Math.min(5,strip.getChildCount());i++){
                View tile=strip.getChildAt(i);
                tile.setTranslationY(dp(7));tile.setAlpha(.78f);
                tile.animate().translationY(0).alpha(1).setStartDelay(i * motionDuration(22)).setDuration(motionDuration(225))
                    .setInterpolator(LucentRail.SETTLE).withEndAction(()->tile.animate().setStartDelay(0)).start();
            }
        }
        presentFolders(dialog, panel, initial == null ? add : initial);
    }

    private void editFolderMember(String name, App app) {
        List<String> original = profile.categoryApps(name);
        List<String> members = new ArrayList<>(original);
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        Runnable save = () -> {
            if (!original.equals(profile.categoryApps(name))) { showStaleFolders(); return; }
            if (!editFolders(state -> state.setMembers(name, members))) return;
            refreshFolderPage(name);
            openFolder(name, app.id);
        };
        if (!members.contains(app.id)) {
            labels.add(t("Keep in folder manually","השארה ידנית בתיקייה"));
            actions.add(()->{ members.add(app.id); save.run(); });
            labels.add(t("Edit smart rule","עריכת הכלל החכם"));
            actions.add(()->chooseSmartRule(name));
            menu(app.label,labels,actions);
            return;
        }
        addMoveOptions(labels, actions, members, app.id, save);
        labels.add(profile.folderDetail(name,"smart").isEmpty()?t("Remove from folder", "הסרה מהתיקייה")
                : t("Remove manual pick","הסרה מהבחירה הידנית"));
        actions.add(() -> { members.remove(app.id); save.run(); });
        menu(app.label, labels, actions);
    }

    private void showPersonalAppOverlay(String title, List<App> appsToShow) {
        if (appsToShow.isEmpty()) {
            toast(t("No applications to display", "אין אפליקציות להצגה"));
            return;
        }
        View origin = getCurrentFocus();
        LinearLayout panel = vertical();
        panel.setLayoutDirection(rtl() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        panel.setPaddingRelative(dp(19), dp(15), dp(19), dp(18));
        panel.setBackground(lucentGlass(panel, 23, true));
        panel.addView(text(title, 24, WHITE, true));
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        LinearLayout tiles = horizontal();
        tiles.setPaddingRelative(dp(3), dp(13), dp(5), dp(10));
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.addView(tiles);
        panel.addView(scroll);
        AlertDialog dialog = new AlertDialog.Builder(this).setView(panel).create();
        View initial = null;
        for (App app : appsToShow) {
            ImageView art = new ImageView(this);
            art.setScaleType(ImageView.ScaleType.FIT_CENTER);
            Drawable image = app.banner == null ? app.icon : app.banner;
            art.setImageDrawable(image == null ? getDrawable(R.drawable.launcher_icon) : cloneIcon(image));
            art.setContentDescription(app.label);
            String id = "personal-overlay:" + app.id;
            focusable(art, id, 0xff192330, 12, true, () -> { dialog.dismiss(); launchApp(app); });
            focusTargets.remove(id);
            art.setClipToOutline(true);
            LinearLayout entry=vertical();
            entry.addView(art,new LinearLayout.LayoutParams(-1,dp(72)));
            entry.addView(folderCaption(app.label),new LinearLayout.LayoutParams(-1,dp(25)));
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(128),dp(97));
            size.setMarginEnd(dp(8));
            tiles.addView(entry,size);
            if (initial == null) initial = art;
        }
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            dialog.getWindow().setLayout(dp(Math.min(785, getResources().getConfiguration().screenWidthDp - 48)), -2);
        }
        if (initial != null) initial.requestFocus();
        animateLucentOverlay(panel, origin);
    }

    private interface FolderEdit { void apply(AppFolders transaction) throws org.json.JSONException; }

    private AppFolders foldersForEdit() throws org.json.JSONException {
        AppFolders folders=new AppFolders(profile.json());
        folders.protectDocks(compositions);
        return folders;
    }

    private void keepDockFolders(HomeLayouts.Layout layout) {
        if (!layout.customDock || layout.apps.stream().noneMatch(id->id.startsWith("folder:"))) return;
        try {
            AppFolders state=new AppFolders(profile.json());
            if (state.protectDocks(compositions)) profile.importJson(state.json());
        } catch (org.json.JSONException unavailable) {
            // All organization and undo paths recheck persisted docks before making changes.
            showStaleFolders();
        }
    }

    private boolean canUndoOrganization(boolean automatic) {
        if (!profile.canUndoFolders(automatic)) return false;
        try { return foldersForEdit().hasUndo(automatic); }
        catch (org.json.JSONException unavailable) { return false; }
    }

    private boolean editFolders(FolderEdit edit) {
        try {
            AppFolders transaction = foldersForEdit();
            edit.apply(transaction);
            profile.importJson(transaction.json());
            return true;
        } catch (org.json.JSONException failure) {
            toast(t("Folder change unavailable. Check names, limits and recent edits.",
                    "השינוי בתיקיות לא נשמר. יש לבדוק שמות, מגבלות ועריכות אחרונות."));
            return false;
        }
    }

    private void showStaleFolders() {
        toast(t("Folders changed. Review the updated list.", "התיקיות השתנו. יש לבדוק את הרשימה המעודכנת."));
    }

    private void updateFolderLinks(String from, String to) {
        if (!compositions.renameFolder(from, to)) {
            toast(t("Folder saved. Dock links could not be updated.","התיקייה נשמרה אך הקישורים בסרגל לא עודכנו."));
        }
        composition = compositions.active();
        if (scheduledComposition != null) scheduledComposition = compositions.snapshot(appliedSchedule);
        if (from.equals(lucentCategory)) lucentCategory = to.isEmpty() ? null : to;
    }

    private void refreshFolderPage(String name) {
        String target = currentFocus();
        if ("categories".equals(page)) target = name.isEmpty() ? "first:add" : "category:" + name;
        else if (lucentExpanded && target != null && target.startsWith("library:folder:")) target = "library:folder:" + name;
        render(page, target);
    }

    private AppFolders.Entry folderEntry(App app) {
        return new AppFolders.Entry(app.id, app.category, app.system);
    }

    private List<AppFolders.Entry> folderEntries() {
        List<AppFolders.Entry> catalog = new ArrayList<>();
        for (App app : apps.values()) catalog.add(folderEntry(app));
        return catalog;
    }

    private void autoGroupNewApps(List<App> discovered, java.util.Set<String> previous) {
        if (discovered.isEmpty() || discovered.size() > 512) return;
        List<String> ids = new ArrayList<>(apps.keySet());
        java.util.Collections.sort(ids);
        List<String> known = profile.list(AppFolders.KNOWN);
        if (ids.equals(known)) return;
        editFolders(state -> {
            if (known.isEmpty() && !previous.isEmpty()) state.trackInstalls(new ArrayList<>(previous));
            java.util.Set<String> added = state.trackInstalls(ids);
            if (!added.isEmpty()) state.apply(state.plan(folderEntries(), usesHebrew(), added), true);
        });
    }

    private void undoFolderChanges(boolean auto) {
        List<String> removed = new ArrayList<>();
        if (editFolders(state -> removed.addAll(state.undo(auto)))) {
            for (String name : removed) updateFolderLinks(name, "");
            render("categories", "categories:suggest");
        }
    }

    private void classifyForFolders(App app) {
        AppFolders folders;
        try { folders = new AppFolders(profile.json()); }
        catch (org.json.JSONException error) { showStaleFolders(); return; }
        String current = folders.override(app.id);
        List<String> labels = new ArrayList<>(), types = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        types.add("");
        for (AppFolders.Kind kind : AppFolders.Kind.values()) types.add(kind.name());
        types.addAll(folders.customTypes());
        for (String type : types) {
            String label = type.isEmpty() ? t("Automatic", "אוטומטי") + " · " + AppFolders.classify(folderEntry(app)).label(usesHebrew())
                    : AppFolders.label(type, usesHebrew());
            labels.add((type.equals(current) ? "✓  " : "") + label);
            actions.add(() -> changeClassification(app, type));
        }
        labels.add(t("New custom category", "קטגוריה אישית חדשה"));
        actions.add(() -> textPrompt(t("Category name", "שם הקטגוריה"), "", 36, name ->
                changeClassification(app, AppFolders.CUSTOM + name)));
        menu(app.label, labels, actions);
    }

    private void changeClassification(App app, String type) {
        if (!editFolders(state -> state.setOverride(app.id, type))) return;
        for (String name : folderNames()) {
            if (profile.folderDetail(name, "owner").isEmpty() && profile.categoryApps(name).contains(app.id)) {
                toast(t("Rule saved. Manual folder assignments stay unchanged.", "הכלל נשמר. השיוך הידני לתיקיות נשמר."));
                return;
            }
        }
        previewSuggestedFolders();
    }

    private void previewSuggestedFolders() {
        AppFolders.Plan plan;
        try { plan = foldersForEdit().plan(folderEntries(), usesHebrew(), null); }
        catch (org.json.JSONException failure) { showStaleFolders(); return; }
        if (plan.after.isEmpty()) {
            toast(plan.skipped > 0 ? t("Folder limit reached", "הגעת למגבלת התיקיות")
                    : t("No new folder suggestions", "אין הצעות חדשות לתיקיות"));
            return;
        }
        LinearLayout panel = folderSheet(t("Review folders", "בדיקת תיקיות"));
        panel.addView(text(t("Manual folders, favorites and app order stay unchanged.",
                "תיקיות ידניות, מועדפים וסדר האפליקציות יישמרו."), 14, SUBTLE, false));
        ScrollView scroll = new ScrollView(this);
        LinearLayout groups = vertical();
        scroll.addView(groups);
        panel.addView(scroll, new LinearLayout.LayoutParams(-1, dp(Math.min(270,
                Math.max(100, getResources().getConfiguration().screenHeightDp - 230)))));
        for (String name : plan.after.keySet()) {
            List<String> members = plan.after.get(name);
            List<String> labels = new ArrayList<>();
            for (App app : namedApps(members, false)) labels.add(app.label);
            LinearLayout line = horizontal();
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setPaddingRelative(dp(8), dp(7), dp(8), dp(7));
            line.addView(folderPreview(name, members), new LinearLayout.LayoutParams(dp(97), dp(54)));
            LinearLayout copy = vertical();
            copy.setPaddingRelative(dp(14), 0, 0, 0);
            copy.addView(text(name + "  ·  " + (plan.before.containsKey(name) ? t("Update", "עדכון") : t("New", "חדשה")), 16, WHITE, true));
            copy.addView(text(labels.isEmpty() ? t("No visible apps", "אין אפליקציות גלויות")
                    : TextUtils.join("  ·  ", labels), 13, SUBTLE, false));
            line.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
            line.setFocusable(true);
            line.setBackground(lucentActionStyle());
            LinearLayout.LayoutParams margin = new LinearLayout.LayoutParams(-1, -2);
            margin.topMargin = dp(7);
            groups.addView(line, margin);
        }
        if (plan.skipped > 0) panel.addView(text(t("Folder limit reached. Skipped apps", "הגעת למגבלת התיקיות. אפליקציות שלא נוספו")
                + " · " + plan.skipped, 13, SUBTLE, false));
        AlertDialog dialog = new AlertDialog.Builder(this).create();
        LinearLayout controls = horizontal();
        controls.setPadding(0, dp(12), 0, 0);
        panel.addView(controls);
        TextView cancel = folderButton(controls, t("Cancel", "ביטול"), "cancel", dialog::dismiss);
        folderButton(controls, t("Apply folders", "החלת תיקיות"), "apply", () -> {
            dialog.dismiss();
            if (editFolders(state -> {
                AppFolders.Plan latest = state.plan(folderEntries(), usesHebrew(), null);
                if (!plan.matches(latest)) throw new org.json.JSONException("Stale preview");
                state.apply(latest, false);
            })) {
                render("categories", "categories:undo");
                toast(t("Folders updated. Undo is available here.", "התיקיות עודכנו. אפשר לבטל את השינוי כאן."));
            }
        });
        presentFolders(dialog, panel, cancel);
    }

    private void renderLucentHome(List<App> visible, List<String> hidden) {
        List<App> pinned = hidden.contains("favorites") ? new ArrayList<>()
                : namedApps(profile.list("favorites"), false);
        List<App> dockApps = pinned.isEmpty() && !hidden.contains("apps") ? visible : pinned;
        HomeLayouts.Layout active = currentComposition();
        List<String> dockItems = new ArrayList<>();
        if (active != null && active.customDock) {
            List<String> folders = folderNames();
            List<String> hiddenApps = profile.list("hidden");
            for (String token : active.apps) {
                if (token.startsWith("folder:") ? folders.contains(token.substring(7))
                        : apps.containsKey(token) && !hiddenApps.contains(token)) dockItems.add(token);
            }
        } else for (App app : dockApps) {
            if (dockItems.size() < 6) dockItems.add(app.id);
        }
        if (!editingHome && phonePreview == null && layoutPreview == null && suggestionsEnabled()
                && profile.enabled("smartDock", false) && !hidden.contains("apps")
                && (active == null || !active.customDock) && pinned.size() < 6) {
            List<String> smart = new ArrayList<>();
            for (App app : pinned) smart.add(app.id);
            for (App app : namedApps(recommendations.ranked(), false)) {
                if (smart.size() == 6) break;
                if (!smart.contains(app.id)) smart.add(app.id);
            }
            for (String id : dockItems) if (smart.size() < 6 && !smart.contains(id)) smart.add(id);
            dockItems.clear();
            dockItems.addAll(smart);
        }
        dockPage = Math.max(0, Math.min(dockPage, Math.max(0, dockItems.size() - 1) / 6));
        boolean dockTop = active != null && active.dockTop;
        LinearLayout content = body;
        LinearLayout fixed = homeShell == null ? body : vertical();
        if (homeShell != null) {
            fixed.setClipChildren(false);
            fixed.setPaddingRelative(dp(38), 0, dp(38), dp(dockTop ? 6 : 16));
            int slot = homeShell.indexOfChild(pageScroll) + (dockTop ? 0 : 1);
            homeShell.addView(fixed, slot, new LinearLayout.LayoutParams(-1, -2));
        }
        if (!editingHome && profile.enabled("lucentMedia", false) && !hidden.contains("resume")
                && (active == null || !active.modules.contains("resume"))
                && feed != null && !feed.resume.isEmpty()) {
            addMediaRow("resume", t("Continue Watching", "המשך צפייה"),
                    feed.resume.subList(0, Math.min(3, feed.resume.size())));
        }
        if (!editingHome && (active == null || !active.modules.contains("calendar"))) renderHomeAgenda();
        showPersonalModules(active);
        if (homeShell == null && !dockTop) body.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1));
        body = fixed;
        if (!dockItems.isEmpty()) {
            LucentRail rail = new LucentRail(this, true, lucentLight);
            lucentDock = rail;
            String dockStyle = active != null && !active.dockStyle.isEmpty()
                    ? active.dockStyle : profile.get("lucentDockWidth", "full");
            boolean squareDock = "square".equals(dockStyle);
            boolean frameless = "frameless".equals(dockStyle);
            int captionHeight = dp(34);
            if (!frameless) rail.setBackground(new android.graphics.drawable.InsetDrawable(
                    lucentGlass(rail, 25, false), 0, captionHeight, 0, 0));
            rail.setPadding(0, 0, 0, 0);
            LinearLayout dock = horizontal();
            dock.setClipChildren(false);
            dock.setClipToPadding(false);
            int inset = frameless ? 6 : 10;
            dock.setPadding(dp(inset), dp(inset), dp(inset), dp(inset));
            FrameLayout.LayoutParams dockSize = new FrameLayout.LayoutParams(-1, -2);
            dockSize.topMargin = captionHeight;
            rail.addView(dock, dockSize);
            int count = Math.min(6, dockItems.size() - dockPage * 6);
            int screen = getResources().getConfiguration().screenWidthDp;
            int fullWidth = Math.max(1, screen - 76);
            int widthDp;
            switch (dockStyle) {
                case "compact": widthDp = Math.min(fullWidth, Math.max(278, screen - 190)); break;
                case "adaptive": widthDp = Math.min(fullWidth, 24 + count * 122); break;
                case "square": widthDp = Math.min(fullWidth, 24 + count * 86); break;
                default: widthDp = fullWidth;
            }
            if (active != null) widthDp = widthDp * active.dockScale / 100;
            int height = Math.max(42, Math.min(104, Math.round(
                    (widthDp - inset * 2 - (count - 1) * 9f) / count * (squareDock ? 1f : .5625f))));
            for (int i = 0; i < count; i++) {
                int position = dockPage * 6 + i;
                String token = dockItems.get(position);
                App app = apps.get(token);
                String title = app == null ? token.substring(7) : app.label;
                View tile;
                if (app == null) {
                    tile = folderPreview(title);
                } else {
                    ImageView image = new ImageView(this);
                    image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    Drawable artwork = squareDock && app.icon != null ? app.icon : app.banner == null ? app.icon : app.banner;
                    if (squareDock && app.icon != null) image.setPadding(dp(10), dp(10), dp(10), dp(10));
                    image.setImageDrawable(artwork == null ? getDrawable(R.drawable.launcher_icon) : cloneIcon(artwork));
                    tile = image;
                }
                tile.setContentDescription(title);
                String id = "app:lucent:" + token;
                if (app != null) focusApps.put(id, app);
                Drawable folderSurface = tile.getBackground();
                focusable(tile, id, app == null || app.banner == null ? 0xff152941 : 0xff142132, 13, false, () -> {
                    if (editingHome) editDockItem(token, title, id);
                    else if (app == null) openFolder(title);
                    else launchApp(app);
                });
                if (app == null && folderSurface != null) tile.setBackground(folderSurface);
                tile.setClipToOutline(true);
                if (i == 0) rail.select(tile, title, 0);
                // A horizontal key at the rail boundary must not jump to a widget above it.
                tile.setOnKeyListener((v, keyCode, event) -> {
                    int delta = keyCode == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : keyCode == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : 0;
                    if (delta == 0) return false;
                    int next = position + (rtl() ? -delta : delta);
                    if (next < 0 || next >= dockItems.size()) return true;
                    if (next / 6 == dockPage) return false;
                    if (event.getAction() == KeyEvent.ACTION_DOWN) {
                        dockPage = next / 6;
                        render("home", "app:lucent:" + dockItems.get(next));
                    }
                    return true;
                });
                View.OnFocusChangeListener original = tile.getOnFocusChangeListener();
                tile.setOnFocusChangeListener((view, focused) -> {
                    original.onFocusChange(view, focused);
                    boolean moving = animationMs() > 0;
                    if (focused) {
                        rail.select(view, title, animationMs());
                        if (moving && lucentPhoto != null && profile.enabled("lucentDepth", false)) {
                            float shift = ((view.getLeft() + view.getWidth() / 2f) / dock.getWidth() - .5f) * dp(9);
                            lucentPhoto.animate().cancel();
                            lucentPhoto.animate().translationX(-shift).setInterpolator(LucentRail.SETTLE).setDuration(motionDuration(410)).start();
                        }
                    }
                    if (!focused) rail.reconcileFocus();
                    view.animate().cancel();
                    float lift = focused && moving ? 1.036f : 1f;
                    view.setTranslationZ(0f);
                    if (moving) view.animate().scaleX(lift).scaleY(lift)
                            .setInterpolator(LucentRail.SETTLE).setDuration(motionDuration(255)).start();
                    else { view.setScaleX(lift); view.setScaleY(lift); }
                });
                tile.setOnLongClickListener(view -> {
                    if (editingHome) beginMove(token, true);
                    else if (app == null) openFolder(title);
                    else appMenu(pinned.isEmpty() ? "apps" : "favorites", app, id);
                    return true;
                });
                LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, dp(height), 1);
                if (i + 1 < count) size.setMarginEnd(dp(9));
                dock.addView(tile, size);
            }
            int railWidth = widthDp < fullWidth ? dp(widthDp) : -1;
            LinearLayout.LayoutParams railSize = new LinearLayout.LayoutParams(railWidth, -2);
            railSize.gravity = Gravity.CENTER_HORIZONTAL;
            body.addView(rail, railSize);
        }
        if (editingHome) showHomeEditBar();
        drawerAllowed = homeShell != null && !hidden.contains("apps") && !editingHome
                && phonePreview == null && layoutPreview == null && previewPreset == null;
        drawerDock.clear();
        for (int i = dockPage * 6; i < Math.min(dockItems.size(), (dockPage + 1) * 6); i++)
            drawerDock.add(dockItems.get(i));
        if (drawerAllowed) {
            List<View> preview = new ArrayList<>();
            int columns = Math.max(5, drawerDock.size());
            for (App app : orderedLibrary(visible)) {
                if (!drawerDock.contains(app.id)) preview.add(drawerArtwork(app));
                if (preview.size() == columns) break;
            }
            int screenWidth = getResources().getConfiguration().screenWidthDp;
            int height = dp(Math.max(40, (screenWidth - 92 - 18 * (columns - 1)) * .5625f / columns));
            View edge = AppsDrawer.peek(this, preview, rtl(), columns, height);
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, dp(preview.isEmpty() ? 21 : 41));
            if (dockTop || active != null && active.navigationBottom) {
                size.setMarginStart(dp(38));
                size.setMarginEnd(dp(38));
                homeShell.addView(edge, size);
            } else {
                fixed.setPaddingRelative(dp(38), 0, dp(38), 0);
                fixed.addView(edge, size);
            }
        }
        body = content;
    }

    private List<App> orderedLibrary(List<App> visible) {
        List<App> filtered = new ArrayList<>(visible);
        String order = profile.get("lucentLibraryOrder", "manual");
        if ("name".equals(order)) {
            Collator collator = Collator.getInstance(locale());
            filtered.sort((a,b) -> collator.compare(a.label, b.label));
        } else if ("newest".equals(order)) {
            filtered.sort(java.util.Comparator.comparingLong((App a) -> a.installed).reversed());
        } else if ("recent".equals(order) || "frequent".equals(order) && suggestionsEnabled()) {
            List<App> priority = namedApps("recent".equals(order) ? profile.list("recents") : recommendations.ranked(), false);
            priority.retainAll(filtered);
            filtered.removeAll(priority);
            filtered.addAll(0, priority);
        }
        return filtered;
    }

    private ImageView drawerArtwork(App app) {
        ImageView image = new ImageView(this);
        Drawable artwork = app.banner == null ? app.icon : app.banner;
        image.setImageDrawable(artwork == null ? getDrawable(R.drawable.launcher_icon) : cloneIcon(artwork));
        image.setScaleType(app.banner == null ? ImageView.ScaleType.FIT_CENTER : ImageView.ScaleType.CENTER_CROP);
        if (app.banner == null) image.setPadding(dp(10), dp(10), dp(10), dp(10));
        return image;
    }

    private AppsDrawer.Item drawerItem(String token) {
        if (token.startsWith("folder:")) {
            String name = token.substring(7);
            return new AppsDrawer.Item("library:folder:" + name, name, folderPreview(name),
                    () -> { playConfirmation(); openFolder(name); }, () -> manageCategory(name));
        }
        App app = apps.get(token);
        String id = "app:apps:" + token;
        return new AppsDrawer.Item(id, app.label, drawerArtwork(app),
                () -> { playConfirmation(); launchApp(app); }, () -> appMenu("apps", app, id));
    }

    private boolean openDrawerFrom(View origin) {
        if (!drawerAllowed || homeShell == null || appsDrawer != null || !appsLoaded || origin == null
                || !"home".equals(page) || !search.isEmpty() || editingHome || curtain) return false;
        String id = currentFocus();
        // Bottom navigation and top-docked layouts keep every intervening row reachable.
        if (origin.focusSearch(View.FOCUS_DOWN) != null) return false;
        drawerOrigin = id;
        lucentCategory = null;
        drawerFolders = false;
        drawerFocus = null;
        lucentExpanded = true;
        showAppsDrawer(null, true);
        return true;
    }

    private void showAppsDrawer(String preferred, boolean animate) {
        if (homeShell == null || !drawerAllowed || !lucentExpanded) return;
        List<String> categories = preferredFolders(profile.categoriesList());
        if (!categories.contains(lucentCategory)) lucentCategory = null;
        if (categories.isEmpty()) drawerFolders = false;
        List<AppsDrawer.Item> dock = new ArrayList<>(), grid = new ArrayList<>(), actions = new ArrayList<>();
        String title = t("Apps", "אפליקציות");
        if (drawerFolders) {
            title = t("Folders", "תיקיות");
            for (String name : preferredFolders(folderTree().roots())) grid.add(drawerItem("folder:" + name));
        } else if (lucentCategory != null) {
            title = lucentCategory;
            for (App app : namedApps(folderMembers(lucentCategory), false)) grid.add(drawerItem(app.id));
        } else {
            for (String token : drawerDock) dock.add(drawerItem(token));
            java.util.Set<String> shown = new java.util.HashSet<>(drawerDock);
            for (App app : orderedLibrary(visibleApps())) if (shown.add(app.id)) grid.add(drawerItem(app.id));
        }
        if (drawerFolders || lucentCategory != null) {
            actions.add(new AppsDrawer.Item("library:all", t("Apps", "אפליקציות"), null, this::showAllDrawerApps, null));
            actions.add(new AppsDrawer.Item("lucent:folder-filter", t("Filter by folder", "סינון לפי תיקייה"), null,
                    this::drawerFilter, null));
        } else {
            if (!categories.isEmpty()) actions.add(new AppsDrawer.Item("library:folders", t("Folders", "תיקיות"),
                    null, () -> { drawerFolders = true; showAppsDrawer(null, false); }, this::drawerFilter));
            actions.add(new AppsDrawer.Item("library:sort", t("Sort", "מיון"), null, this::librarySort, null));
        }
        actions.add(new AppsDrawer.Item("library:search", t("Search", "חיפוש"), null,
                () -> render("search", "first:query"), null));
        int column = drawerOrigin != null && drawerOrigin.startsWith("app:lucent:")
                ? drawerDock.indexOf(drawerOrigin.substring("app:lucent:".length())) : 0;
        int top = -1;
        if (lucentDock != null && animate) {
            int[] location = new int[2];
            lucentDock.getLocationOnScreen(location);
            top = location[1] + dp(34);
        }
        FrameLayout frame = (FrameLayout) homeShell.getParent();
        if (appsDrawer != null) frame.removeView(appsDrawer);
        appsDrawer = new AppsDrawer(this, rtl(), animationMs(), TypographyStudio.highContrast(profile), title,
                dock, grid, actions, key -> { drawerFocus = key; homeFocus = key; },
                drawerFolders || lucentCategory != null || profile.readOnly() ? null : this::saveDrawerOrder,
                this::backFromDrawer, () -> { if (drawerRefreshPending) render("home", drawerFocus); });
        homeShell.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        homeShell.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        frame.addView(appsDrawer, new FrameLayout.LayoutParams(-1, -1));
        appsDrawer.show(preferred, column, top, animate);
        LinearLayout shell = homeShell;
        shell.animate().cancel();
        if (animate && animationMs() > 0) {
            shell.animate().alpha(0f).translationY(-dp(58)).setDuration(motionDuration(175))
                    .setInterpolator(LucentRail.SETTLE).withEndAction(() -> {
                        if (homeShell == shell && appsDrawer != null) shell.setVisibility(View.INVISIBLE);
                    }).start();
        } else shell.setVisibility(View.INVISIBLE);
    }

    private void drawerFilter() {
        List<String> names = new ArrayList<>();
        List<Runnable> select = new ArrayList<>();
        names.add(t("All apps", "כל האפליקציות"));
        select.add(this::showAllDrawerApps);
        for (String category : preferredFolders(profile.categoriesList())) {
            names.add(category);
            select.add(() -> { lucentCategory = category; drawerFolders = false; showAppsDrawer(null, false); });
        }
        menu(t("Filter by folder", "סינון לפי תיקייה"), names, select);
    }

    private void showAllDrawerApps() {
        drawerFolders = false;
        lucentCategory = null;
        showAppsDrawer("library:folders", false);
    }

    private void saveDrawerOrder(List<String> keys) {
        List<String> order = new ArrayList<>(), visible = new ArrayList<>();
        for (String key : keys) order.add(key.substring("app:apps:".length()));
        for (App app : visibleApps()) visible.add(app.id);
        try {
            if (!profile.saveGridOrder(DrawerGrid.mergeOrder(profile.list("appOrder"), visible, order)))
                toast(t("Could not save the new order. Your previous order is unchanged.",
                        "לא ניתן לשמור את הסדר החדש. הסדר הקודם נשמר."));
            render("home", drawerFocus);
        } catch (IllegalArgumentException stale) {
            toast(t("The app list changed. Try moving again.", "רשימת האפליקציות השתנתה. נסו להזיז שוב."));
            render("home", drawerFocus);
        }
    }

    private void backFromDrawer() {
        if (appsDrawer != null && appsDrawer.arranging()) { appsDrawer.finishMove(false); return; }
        if (drawerFolders || lucentCategory != null) { showAllDrawerApps(); return; }
        closeAppsDrawer();
    }

    private void closeAppsDrawer() {
        lucentExpanded = false;
        drawerFocus = null;
        drawerFolders = false;
        lucentCategory = null;
        AppsDrawer leaving = appsDrawer;
        appsDrawer = null;
        if (leaving == null || homeShell == null || drawerRefreshPending) { render("home", drawerOrigin); return; }
        FrameLayout frame = (FrameLayout) homeShell.getParent();
        homeShell.animate().cancel();
        homeShell.setVisibility(View.VISIBLE);
        homeShell.setDescendantFocusability(ViewGroup.FOCUS_BEFORE_DESCENDANTS);
        homeShell.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        leaving.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        leaving.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        requestFocus(focusTargets.containsKey(drawerOrigin) ? drawerOrigin : firstHomeFocus());
        leaving.animate().cancel();
        if (animationMs() > 0) {
            leaving.animate().alpha(0f).translationY(dp(64)).setDuration(motionDuration(185))
                    .setInterpolator(LucentRail.SETTLE).withEndAction(() -> frame.removeView(leaving)).start();
            homeShell.setAlpha(.1f);
            homeShell.setTranslationY(-dp(44));
            homeShell.animate().alpha(1f).translationY(0f).setDuration(motionDuration(270))
                    .setInterpolator(LucentRail.SETTLE).start();
        } else {
            frame.removeView(leaving);
            homeShell.setAlpha(1f);
            homeShell.setTranslationY(0f);
        }
    }

    private Map<String,String> libraryOrders() {
        Map<String,String> values=new LinkedHashMap<>();
        values.put("manual",t("My order","הסדר שלי"));
        values.put("name",t("App name","שם האפליקציה"));
        values.put("newest",t("Newest installs first","התקנות חדשות תחילה"));
        values.put("recent",t("Recently opened first","נפתחו לאחרונה תחילה"));
        if (suggestionsEnabled()) values.put("frequent",t("Frequently used first","שימוש תכוף תחילה"));
        return values;
    }

    private void librarySort() {
        List<String> labels=new ArrayList<>();
        List<Runnable> actions=new ArrayList<>();
        for (Map.Entry<String,String> item:libraryOrders().entrySet()) {
            String order=item.getKey();
            labels.add(item.getValue()+(order.equals(profile.get("lucentLibraryOrder","manual"))?"  ✓":""));
            actions.add(()->{
                profile.set("lucentLibraryOrder",order);
                render("home","library:sort");
            });
        }
        String recent=t("Installed in the last 30 days","הותקנו ב־30 הימים האחרונים");
        labels.add(recent);
        actions.add(()->showPersonalAppOverlay(recent,namedApps(resolveSmart("installed",
                java.util.Collections.emptyList()),false)));
        menu(t("Sort apps","מיון אפליקציות"),labels,actions);
    }

    private void renderHome() {
        if (safe()) {
            heading(t("Safe mode", "מצב בטוח"), t("Effects, media rows and custom layout are paused.", "אפקטים, שורות מדיה והפריסה המותאמת מושהים."));
            LocalSpaces spaces = new LocalSpaces(this);
            if (!"Home".equals(spaces.current())) {
                action(t("Return to Original Home", "חזרה לבית המקורי"), "first:original-home", () -> {
                    if (spaces.select("Home")) recreate();
                    else spaceError();
                });
            }
            action(t("Recovery Center", "מרכז שחזור"), "safe:recovery", this::recoveryCenter);
            action(t("Exit safe mode", "יציאה ממצב בטוח"), "first:safe", () -> setSafeMode(false));
            addAppsRow("apps", rowTitle("apps"), new ArrayList<>(apps.values()), null);
            return;
        }
        if (previewPreset != null) {
            action(t("Apply Home layout", "החלת פריסת מסך הבית"), "first:preview-apply", () -> {
                profile.set("preset", previewPreset);
                previewPreset = null;
                render("home", "nav:home");
            });
            action(t("Cancel preview", "ביטול תצוגה מקדימה"), "first:preview-cancel", this::onBackPressed);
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
                if (!profile.list("hidden").contains(app.id) && matchesApp(app,needle)) {
                    found.add(app);
                }
            }
            addAppsRow("search", rowTitle("apps"), found, t("No matching apps", "אין אפליקציות מתאימות"));
            if (libraryResults != null) {
                if (libraryResults.isEmpty()) note(t("No matching library titles", "לא נמצאו כותרים תואמים בספרייה"));
                else addMediaRow("resultMedia", "Jellyfin", libraryResults);
            } else if (feed != null) {
                addMediaRow("resultMedia", t("Jellyfin library on Home", "ספריית Jellyfin במסך הבית"), matchingMedia(needle));
            }
            if (searchingLibrary) note(t("Searching your library…", "מחפש בספרייה…"));
            if (isLucent() && !safe()) addPersonalSearchActions(needle,commandCatalog());
            return;
        }
        List<App> visible = visibleApps();
        List<String> hidden = profile.list("hiddenRows");
        if (isLucent()) {
            renderLucentHome(visible, hidden);
            return;
        }
        boolean classic = "classic".equals(preset());
        boolean minimal = "minimal".equals(preset());
        boolean zenith = "zenith".equals(preset());
        if (zenith) renderZenith(visible, hidden);
        else if (profile.enabled("hero", true) && !classic) {
            if ("eclipse".equals(preset())) renderEclipseStage();
            else renderHero();
        }
        List<String> order = rows();
        if ("media".equals(preset())) {
            List<String> mediaFirst = Arrays.asList("resume", "next", "movies", "shows");
            order.sort(java.util.Comparator.comparingInt(row -> mediaFirst.contains(row) ? mediaFirst.indexOf(row) : 4));
        }
        for (String row : order) {
            if (hidden.contains(row)) continue;
            if ((zenith || "eclipse".equals(preset())) && !profile.enabled("eclipseMedia", false)
                    && Arrays.asList("resume", "next", "movies", "shows").contains(row)) continue;
            if (zenith && "favorites".equals(row) && profile.list("favorites").size() <= 6) continue;
            if (minimal && Arrays.asList("resume", "next", "movies", "shows").contains(row)) continue;
            switch (row) {
                case "favorites":
                    List<App> favorites = namedApps(profile.list("favorites"), false);
                    String empty = t("Hold Select on an app to add it to favorites.", "להוספה למועדפים, יש ללחוץ לחיצה ארוכה על אפליקציה.");
                    addAppsRow(row, rowTitle(row), favorites, appsLoaded ? empty : t("Loading applications…", "טוען אפליקציות…"));
                    break;
                case "apps":
                    addAppsRow(row, rowTitle(row), visible, appsLoaded
                            ? t("No visible applications", "אין אפליקציות מוצגות") : t("Loading applications…", "טוען אפליקציות…"));
                    break;
                case "recent":
                    addAppsRow(row, rowTitle(row), namedApps(profile.list("recents"), false), null);
                    break;
                case "module:network":
                    action(t("Network", "רשת") + "  ·  " + network(), "first:module-network",
                            () -> alert(t("Network", "רשת"), networkDetails()));
                    sizeModule(row);
                    break;
                case "module:performance":
                    action(t("Performance dashboard", "לוח ביצועים"), "first:module-performance",
                            () -> render("dashboard", null));
                    sizeModule(row);
                    break;
                case "module:ambient":
                    action(t("Ambient preview", "תצוגת אווירה"), "first:module-ambient", this::showAmbient);
                    sizeModule(row);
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
                        addAppsRow(row, category, namedApps(folderMembers(category), false), null);
                    }
            }
        }
        if (hidden.size() >= rows().size()) {
            action(t("Configure visible rows", "הגדרת שורות מוצגות"), "first:rows", () -> render("layout", null));
        }
    }

    private void renderEclipseStage() {
        LinearLayout stage = vertical();
        stage.setGravity(Gravity.BOTTOM);
        stage.setPaddingRelative(dp(5), 0, dp(8), dp(26));
        LinearLayout time = horizontal();
        time.setGravity(Gravity.CENTER_VERTICAL);
        clock = text("", 18, WHITE, true);
        date = text(dateString(), 14, SUBTLE, false);
        if (profile.enabled("clock", true)) {
            time.addView(clock);
            LinearLayout.LayoutParams spacing = new LinearLayout.LayoutParams(-2, -2);
            spacing.setMarginStart(dp(14));
            time.addView(date, spacing);
            stage.addView(time);
        }
        eclipseTitle = text(t("Your apps", "האפליקציות שלך"), 52, WHITE, false);
        eclipseTitle.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        eclipseTitle.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        eclipseTitle.setSingleLine(true);
        eclipseTitle.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams titleSize = new LinearLayout.LayoutParams(
                Math.min(dp(490), getResources().getDisplayMetrics().widthPixels - dp(100)), -2);
        titleSize.topMargin = dp(12);
        stage.addView(eclipseTitle, titleSize);
        stage.addView(text(t("Select to open  ·  Hold for options",
                "לבחירה: פתיחה  ·  לחיצה ממושכת לאפשרויות"), 14, SUBTLE, false));
        if (profile.enabled("shortcutsConfigured", false)) {
            LinearLayout line = horizontal();
            for (String shortcut : profile.list("shortcuts")) {
                if (line.getChildCount() == 3) break;
                App app = shortcut.startsWith("app:") ? apps.get(shortcut.substring(4)) : null;
                int index = Arrays.asList(QUICK_KEYS).indexOf(shortcut);
                if (app == null && (index < 0 || !quickAvailable(index))) continue;
                TextView button = text(app == null ? quickLabel(shortcut) : app.label, 12, WHITE, true);
                button.setGravity(Gravity.CENTER);
                button.setPaddingRelative(dp(12), 0, dp(12), 0);
                focusable(button, "shortcut:" + shortcut, 0xff202a33, 9, false,
                        () -> { if (app == null) openQuick(index); else launchApp(app); });
                LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-2, dp(31));
                size.setMarginEnd(dp(8));
                size.topMargin = dp(8);
                line.addView(button, size);
            }
            if (line.getChildCount() > 0) stage.addView(line);
        }
        body.addView(stage, new LinearLayout.LayoutParams(-1, dp(252)));
    }

    private void renderZenith(List<App> visible, List<String> hidden) {
        List<App> pinned = hidden.contains("favorites") ? new ArrayList<>()
                : namedApps(profile.list("favorites"), false);
        List<App> source = pinned.isEmpty() && !hidden.contains("apps") ? visible : pinned;
        if (source.isEmpty()) return;
        zenithApps = new ArrayList<>(source.subList(0, Math.min(6, source.size())));
        LinearLayout stage = horizontal();
        zenithStage = stage;
        stage.setGravity(Gravity.CENTER_VERTICAL);
        stage.setClipChildren(false);
        stage.setPaddingRelative(dp(8), dp(12), dp(6), dp(8));
        LinearLayout editorial = vertical();
        editorial.setGravity(Gravity.CENTER_VERTICAL);
        editorial.setPaddingRelative(0, 0, dp(32), 0);
        zenithPosition = text("", 12, 0xffd8bc91, true);
        zenithPosition.setLetterSpacing(.14f);
        zenithPosition.setTextDirection(View.TEXT_DIRECTION_LTR);
        zenithPosition.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        editorial.addView(zenithPosition);
        zenithTitle = text(zenithApps.get(0).label, 63, 0xfff4e9d0, false);
        zenithTitle.setTypeface(Typeface.create("serif", Typeface.NORMAL));
        zenithTitle.setMaxLines(2);
        zenithTitle.setEllipsize(TextUtils.TruncateAt.END);
        zenithTitle.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        LinearLayout.LayoutParams headline = new LinearLayout.LayoutParams(-1, -2);
        headline.topMargin = dp(13);
        headline.bottomMargin = dp(15);
        editorial.addView(zenithTitle, headline);
        TextView hint = text(t("Select to open · Hold for options", "בחירה לפתיחה · לחיצה ממושכת לאפשרויות"),
                14, 0xffc8bba2, false);
        hint.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        editorial.addView(hint);
        if (profile.enabled("clock", true)) {
            clock = text("", 17, 0xffd8bc91, false);
            clock.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            clock.setPaddingRelative(0, dp(27), 0, 0);
            editorial.addView(clock);
        }
        stage.addView(editorial, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout rail = vertical();
        rail.setClipChildren(false);
        stage.addView(rail, new LinearLayout.LayoutParams(dp(253), -2));
        for (App app : zenithApps) {
            LinearLayout tile = horizontal();
            tile.setGravity(Gravity.CENTER_VERTICAL);
            tile.setPaddingRelative(dp(9), dp(4), dp(13), dp(4));
            ImageView art = new ImageView(this);
            art.setScaleType(ImageView.ScaleType.FIT_CENTER);
            Drawable sourceArt = app.banner == null ? app.icon : app.banner;
            art.setImageDrawable(sourceArt == null ? getDrawable(R.drawable.launcher_icon) : cloneIcon(sourceArt));
            tile.addView(art, new LinearLayout.LayoutParams(dp(58), dp(33)));
            TextView label = text(app.label, 14, 0xfff0e5d0, true);
            label.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
            colorZenithLabel(label, false);
            LinearLayout.LayoutParams labelSize = new LinearLayout.LayoutParams(0, -1, 1);
            labelSize.setMarginStart(dp(13));
            tile.addView(label, labelSize);
            String id = "app:zenith:" + app.id;
            focusApps.put(id, app);
            focusable(tile, id, 0xff1e1b17, 3, false, () -> launchApp(app));
            tile.setBackground(zenithRailSurface());
            View.OnFocusChangeListener previous = tile.getOnFocusChangeListener();
            tile.setOnFocusChangeListener((view, focused) -> {
                previous.onFocusChange(view, focused);
                colorZenithLabel(label, focused);
                view.animate().cancel();
                float position = focused ? dp(rtl() ? 8 : -8) : 0f;
                if (animationMs() == 0) view.setTranslationX(position);
                else view.animate().translationX(position).setDuration(motionDuration(145)).start();
            });
            tile.setContentDescription(app.label);
            tile.setOnLongClickListener(view -> {
                appMenu(pinned.isEmpty() ? "apps" : "favorites", app, id);
                return true;
            });
            LinearLayout.LayoutParams rowSize = new LinearLayout.LayoutParams(-1, dp(45));
            rowSize.bottomMargin = dp(6);
            rail.addView(tile, rowSize);
        }
        setZenithFocus(zenithApps.get(0), false);
        body.addView(stage, new LinearLayout.LayoutParams(-1, dp(399)));
        if (!zenithEntered && animationMs() > 0) {
            zenithEntered = true;
            editorial.setAlpha(0f);
            editorial.setTranslationX(dp(rtl() ? 20 : -20));
            editorial.animate().alpha(1f).translationX(0f).setDuration(motionDuration(290)).start();
        }
    }

    private void colorZenithLabel(TextView label, boolean focused) {
        label.setTextColor(focused ? 0xff211a12 : 0xfff0e5d0);
    }

    private StateListDrawable zenithRailSurface() {
        StateListDrawable state = new StateListDrawable();
        state.addState(new int[]{android.R.attr.state_focused}, shape(0xffe9dbbf, 3));
        state.addState(new int[]{}, shape(0xff1e1b17, 3));
        return state;
    }

    private int zenithLight(App app) {
        if (app == null) return 0xff473526;
        switch (app.id) {
            case "com.netflix.ninja": return 0xff5a2d22;
            case "com.spotify.tv.android": return 0xff264931;
            case "org.jellyfin.androidtv": return 0xff3a3e54;
            case "il.co.partnertv.atv": return 0xff234438;
            default: return 0xff473526;
        }
    }

    private void setZenithFocus(App app, boolean animation) {
        if (zenithTitle == null || zenithApps == null) return;
        int position = zenithApps.indexOf(app);
        if (position < 0) return;
        zenithPosition.setText("0" + (position + 1) + " / 0" + zenithApps.size());
        if (!app.label.contentEquals(zenithTitle.getText())) {
            zenithTitle.animate().cancel();
            zenithTitle.setText(app.label);
            if (animation && animationMs() > 0) {
                zenithTitle.setAlpha(.52f);
                zenithTitle.animate().alpha(1f).setDuration(motionDuration(155)).start();
            } else zenithTitle.setAlpha(1f);
        }
        if (zenithField != null) zenithField.light(zenithLight(app));
    }

    private int eclipseLight(App app) {
        if (app != null) {
            switch (app.id) {
                case "com.netflix.ninja": return 0xffb85b4d;
                case "com.spotify.tv.android": return 0xff70a784;
                case "org.jellyfin.androidtv": return 0xff8d83af;
                case "il.co.partnertv.atv": return 0xffa99b73;
                default: break;
            }
        }
        if ("dusk".equals(profile.get("wallpaper", "aurora"))) return 0xffb47866;
        return java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) < 18
                ? 0xff88a5ac : 0xffc0a676;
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
        Jellyfin.Item featured = null;
        if (!"minimal".equals(preset()) && feed != null) {
            featured = feed.movies.stream().filter(item -> !item.imagePath.isEmpty()).findFirst().orElse(null);
        }
        featuredItem = featured;

        LinearLayout content = vertical();
        content.setGravity(Gravity.CENTER_VERTICAL);
        content.setPaddingRelative(0, dp(5), dp(12), dp(8));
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
            TextView feature = text(item.title, 35, WHITE, true);
            focusedTitle = feature;
            feature.setSingleLine(true);
            feature.setEllipsize(TextUtils.TruncateAt.END);
            feature.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            feature.setPaddingRelative(dp(10), 0, dp(10), 0);
            focusable(feature, "hero:featured", 0x12162031, 10, false,
                    () -> jellyfin.show(previewItem == null ? item : previewItem));
            LinearLayout.LayoutParams featureLayout = new LinearLayout.LayoutParams(dp(420), dp(52));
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
        LinearLayout.LayoutParams spotlight = new LinearLayout.LayoutParams(-1,
                dp(featured == null ? 117 : "media".equals(preset()) ? 195 : 167));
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
        for (String module : Arrays.asList("network", "performance", "ambient")) {
            if (profile.enabled("module." + module, false)) valid.add("module:" + module);
        }
        List<String> rows = profile.list("rowOrder");
        rows.retainAll(valid);
        for (String row : valid) if (!rows.contains(row)) rows.add(row);
        return rows;
    }

    private String rowTitle(String row) {
        switch (row) {
            case "module:network": return t("Network", "רשת");
            case "module:performance": return t("Performance", "ביצועים");
            case "module:ambient": return t("Ambient preview", "תצוגת אווירה");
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

    private int moduleWidth(String row, int standard) {
        switch (profile.get("moduleSize." + row, "standard")) {
            case "compact": return Math.round(standard * .82f);
            case "large": return Math.round(standard * 1.18f);
            default: return standard;
        }
    }

    private void sizeModule(String row) {
        View control = body.getChildAt(body.getChildCount() - 1);
        control.getLayoutParams().width = dp(moduleWidth(row, 445));
    }

    private void addAppsRow(String row, String title, List<App> items, String empty) {
        if (items.isEmpty() && empty == null) return;
        boolean dock = "favorites".equals(row);
        boolean square = "square".equals(profile.get("appShape", "landscape")) || "minimal".equals(preset());
        if (!title.isEmpty()) rowHeader(title);
        if (items.isEmpty()) {
            note(empty);
            return;
        }
        boolean lucentGrid = isLucent() && !safe() && "apps".equals(row);
        boolean grid = ("classic".equals(preset()) || lucentGrid) && "apps".equals(row);
        LinearLayout line = grid ? null : carousel();
        int rowWidth = safe() ? 144 : moduleWidth(row, tileWidth());
        int columns = Math.max(2, (getResources().getConfiguration().screenWidthDp - 88) / (rowWidth + 12));
        int card = 0;
        for (App app : items) {
            if (grid && card++ % columns == 0) {
                line = horizontal();
                line.setClipChildren(false);
                LinearLayout.LayoutParams gridRow = new LinearLayout.LayoutParams(-1, -2);
                gridRow.bottomMargin = dp(10);
                body.addView(line, gridRow);
            }
            String id = "app:" + row + ":" + app.id;
            int width = square && !safe() ? Math.min(moduleWidth(row, 96), rowWidth) : rowWidth;
            focusApps.put(id, app);
            if ((lucentGrid || (isLucent() && "liveSearch".equals(row))) && !square) {
                addLucentGridTile(line, app, id, width, row);
                continue;
            }
            if ("eclipse".equals(preset()) && dock && !square && app.banner != null) {
                ImageView banner = new ImageView(this);
                banner.setScaleType(ImageView.ScaleType.FIT_CENTER);
                banner.setImageDrawable(cloneIcon(app.banner));
                banner.setContentDescription(app.label);
                focusable(banner, id, 0xff161d24, 10, true, () -> launchApp(app));
                banner.setClipToOutline(true);
                banner.setOnLongClickListener(view -> { appMenu(row, app, id); return true; });
                LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(width), dp(width * .5625f));
                size.setMarginEnd(dp(12));
                line.addView(banner, size);
                continue;
            }
            LinearLayout tile = vertical();
            tile.setGravity(Gravity.CENTER);
            tile.setPadding(dp(8), dp(8), dp(8), dp(7));
            ImageView icon = new ImageView(this);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            icon.setBackground(shape(dock ? 0xff1a2333 : Color.TRANSPARENT, dock ? 14 : 7));
            icon.setClipToOutline(true);
            boolean hasBanner = !safe() && !square && app.banner != null;
            Drawable art = hasBanner ? app.banner : app.icon;
            icon.setImageDrawable(art == null ? getDrawable(R.drawable.launcher_icon) : cloneIcon(art));
            int iconSize = safe() ? 48 : iconSize();
            int artHeight = square || safe() ? iconSize : (int) ((width - 16) * .5625f);
            int iconWidth = hasBanner ? -1 : dp(iconSize);
            tile.addView(icon, new LinearLayout.LayoutParams(iconWidth, dp(artHeight)));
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
            LinearLayout.LayoutParams sizing = new LinearLayout.LayoutParams(dp(width),
                    dp(Math.max(square ? width : 88, artHeight + 39)));
            sizing.setMarginEnd(dp(12));
            line.addView(tile, sizing);
        }
    }

    private void addLucentGridTile(LinearLayout line, App app, String id, int width, String row) {
        FrameLayout card = new FrameLayout(this);
        card.setContentDescription(app.label);
        card.setClipToOutline(true);
        ImageView art = new ImageView(this);
        art.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        boolean banner = app.banner != null;
        art.setScaleType(banner ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
        Drawable artwork = banner ? app.banner : app.icon;
        art.setImageDrawable(artwork == null ? getDrawable(R.drawable.launcher_icon) : cloneIcon(artwork));
        FrameLayout.LayoutParams picture = new FrameLayout.LayoutParams(banner ? -1 : dp(42), banner ? -1 : dp(42),
                banner ? Gravity.FILL : Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        if (!banner) picture.topMargin = dp(8);
        card.addView(art, picture);

        TextView caption = text(app.label, 12, WHITE, true);
        caption.setTextColor(WHITE);
        caption.setGravity(Gravity.CENTER);
        caption.setSingleLine(true);
        caption.setEllipsize(TextUtils.TruncateAt.END);
        caption.setPadding(dp(6), 0, dp(6), 0);
        caption.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        caption.setBackground(shape(banner ? 0xdd131a22 : Color.TRANSPARENT, 0));
        caption.setAlpha(banner ? 0f : 1f);
        card.addView(caption, new FrameLayout.LayoutParams(-1, dp(23), Gravity.BOTTOM));
        focusable(card, id, 0xff151e26, 12, true, () -> launchApp(app));
        View.OnFocusChangeListener original = card.getOnFocusChangeListener();
        card.setOnFocusChangeListener((view, focused) -> {
            original.onFocusChange(view, focused);
            if (banner) {
                caption.animate().cancel();
                if (animationMs() == 0) caption.setAlpha(focused ? 1f : 0f);
                else caption.animate().alpha(focused ? 1f : 0f).setDuration(motionDuration(120)).start();
            }
        });
        card.setOnLongClickListener(view -> { appMenu(row, app, id); return true; });
        LinearLayout.LayoutParams tile = new LinearLayout.LayoutParams(dp(width), dp(Math.max(76, width * .5625f)));
        tile.setMarginEnd(dp(12));
        line.addView(card, tile);
    }

    private Drawable cloneIcon(Drawable icon) {
        Drawable.ConstantState constant = icon.getConstantState();
        return constant == null ? icon : constant.newDrawable(getResources()).mutate();
    }

    private void addMediaRow(String row, String title, List<Jellyfin.Item> items) {
        if (items.isEmpty()) return;
        if (!title.isEmpty()) rowHeader(title);
        LinearLayout line = carousel();
        int index = 0;
        for (Jellyfin.Item item : items) {
            String id = "media:" + row + ":" + item.id;
            index++;
            focusMedia.put(id, item);
            LinearLayout tile = vertical();
            tile.setClipToOutline(true);
            boolean portrait = "portrait".equals(profile.get("mediaShape", "landscape"))
                    && ("shows".equals(row) || "movies".equals(row));
            int width = moduleWidth(row, portrait ? Math.max(85, tileWidth() - 33) : tileWidth() + 29);
            ImageView art = new ImageView(this);
            art.setScaleType(ImageView.ScaleType.CENTER_CROP);
            art.setBackground(shape(TILE_COLORS[index % TILE_COLORS.length], 0));
            tile.addView(art, new LinearLayout.LayoutParams(-1, dp(width * (portrait ? 1.44f : .55f))));
            loadVisibleArtwork(art, item, portrait);
            if (item.progress > 0) {
                ProgressBar progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
                progress.setMax(1000);
                progress.setProgress((int) (Math.min(1, item.progress) * 1000));
                progress.setProgressTintList(ColorStateList.valueOf(accent()));
                tile.addView(progress, new LinearLayout.LayoutParams(-1, dp(3)));
            }
            TextView label = text(item.title, 12, WHITE, true);
            label.setTextColor(WHITE);
            label.setPaddingRelative(dp(9), dp(6), dp(9), dp(1));
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
            tile.addView(label);
            if (item.subtitle != null && !item.subtitle.isEmpty()) {
                TextView subtitle = text(item.subtitle, 10, SUBTLE, false);
                subtitle.setTextColor(SUBTLE);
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

    private void loadVisibleArtwork(ImageView art, Jellyfin.Item item, boolean portrait) {
        art.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            private final android.graphics.Rect bounds = new android.graphics.Rect();
            private final android.view.ViewTreeObserver.OnPreDrawListener listener = new android.view.ViewTreeObserver.OnPreDrawListener() {
                @Override public boolean onPreDraw() {
                    if (art.getGlobalVisibleRect(bounds)) {
                        art.getViewTreeObserver().removeOnPreDrawListener(this);
                        if (portrait) jellyfin.setPoster(art, item);
                        else jellyfin.setArtwork(art, item);
                    }
                    return true;
                }
            };
            @Override public void onViewAttachedToWindow(View view) {
                art.getViewTreeObserver().addOnPreDrawListener(listener);
            }
            @Override public void onViewDetachedFromWindow(View view) {
                art.getViewTreeObserver().removeOnPreDrawListener(listener);
            }
        });
    }

    // Only a successful launcher handoff followed by a pause can produce an app-return trigger.
    private String launchedPackage, returnedPackage;
    private long launchedAt, returnDeadline;
    private String launchScope;

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused && resumed && returnedPackage != null) {
            handler.removeCallbacks(routineCheck);
            handler.postDelayed(routineCheck,350);
        }
    }

    private boolean launchApp(App app) {
        if (app == null) return false;
        if (phoneKey && phone!=null) {
            try { requestPhoneLaunch(app.id); }
            catch (Exception unavailable) { toast(t("Open this app from Home","פתחו את האפליקציה ממסך הבית")); }
            return false;
        }
        Intent intent = new Intent(Intent.ACTION_MAIN).setComponent(app.component)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        if (!start(intent)) return false;
        if (isLucent() && !safe() && routines != null && routines.hasAutomaticRules()) {
            launchedPackage = app.id;
            launchScope = LocalSpaces.suffix(this);
            launchedAt = SystemClock.elapsedRealtime();
        }
        if (suggestionsEnabled()) recommendations.record(app.id);
        if (!safe()) {
            List<String> recent = profile.list("recents");
            recent.remove(app.id);
            recent.add(0, app.id);
            profile.setList("recents", new ArrayList<>(recent.subList(0, Math.min(recent.size(), 10))));
            refreshRecents = true;
        }
        return true;
    }

    private void refreshAppNames(){
        for(App app:apps.values()){
            String alias=PhoneDraft.cleanName(profile.get("appName."+app.id,""));
            app.label=safe() || alias.isEmpty()?app.originalLabel:alias;
        }
    }

    private void appMenu(String row, App app, String focus) {
        boolean favorite = profile.list("favorites").contains(app.id);
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        if (isLucent() && !safe()) {
            if (appsDrawer != null && appsDrawer.canArrange(focus)) {
                AppsDrawer drawer = appsDrawer;
                labels.add(t("Move in grid", "הזזה ברשת"));
                actions.add(() -> { if (appsDrawer == drawer) drawer.beginMove(focus); });
            }
            labels.add(t("Edit Home visually", "עריכה חזותית של הבית"));
            actions.add(this::beginHomeEdit);
            labels.add(t("Rename app","שינוי שם האפליקציה"));
            actions.add(()->textPrompt(t("App name","שם האפליקציה"),app.label,40,name->{
                String alias=PhoneDraft.cleanName(name);
                if(alias.isEmpty())return;
                profile.set("appName."+app.id,alias);refreshAppNames();render(page,focus);
            }));
            if(!app.label.equals(app.originalLabel)){
                labels.add(t("Restore name","שחזור השם")+" · "+app.originalLabel);
                actions.add(()->{profile.set("appName."+app.id,"");refreshAppNames();render(page,focus);});
            }
            labels.add(t("App artwork", "תמונת אפליקציה"));
            actions.add(() -> showAppArtworkEditor(app));
        }
        labels.add(favorite ? t("Remove from favorites", "הסרה מהמועדפים") : t("Add to favorites", "הוספה למועדפים"));
        actions.add(() -> {
            profile.membership("favorites", app.id, !favorite);
            render("home", focus);
        });
        if (!profile.categoriesList().isEmpty()) {
            labels.add(t("Manage categories", "ניהול קטגוריות"));
            actions.add(() -> appCategories(app, focus));
        }
        if ("favorites".equals(row) || "apps".equals(row) && appsDrawer == null) {
            List<String> order = new ArrayList<>();
            if ("favorites".equals(row)) order.addAll(profile.list("favorites"));
            else for (App visible : visibleApps()) order.add(visible.id);
            addMoveOptions(labels, actions, order, app.id, () -> {
                if ("favorites".equals(row)) profile.setList("favorites", order);
                else if (!profile.saveGridOrder(DrawerGrid.mergeOrder(profile.list("appOrder"), order, order)))
                    toast(t("Could not save the new order.", "לא ניתן לשמור את הסדר החדש."));
                render("home", focus);
            });
        }
        if (isLucent() && !safe()) {
            boolean excluded = profile.list("lucentFolderExclusions").contains(app.id);
            labels.add(t("Classify for folders", "סיווג לתיקיות"));
            actions.add(() -> classifyForFolders(app));
            labels.add(excluded ? t("Include in folder suggestions", "הכללה בהצעות לתיקיות")
                    : t("Exclude from folder suggestions", "הסרה מהצעות לתיקיות"));
            actions.add(() -> profile.membership("lucentFolderExclusions", app.id, !excluded));
        }
        labels.add(t("Hide on Home", "הסתרה ממסך הבית"));
        actions.add(() -> {
            profile.membership("hidden", app.id, true);
            LucentNotificationAccess.observe(this,noticeHistory,profile);
            render("home", "nav:home");
        });
        labels.add(t("Android app information", "פרטי האפליקציה ב-Android"));
        actions.add(() -> start(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + app.id))));
        if (!isLucent() || safe()) { menu(app.label,labels,actions); return; }
        LinearLayout panel=vertical();
        panel.setPadding(dp(12),dp(12),dp(12),dp(12));
        LinearLayout header=horizontal();
        header.setGravity(Gravity.CENTER_VERTICAL);
        ImageView picture=new ImageView(this);
        Drawable art=app.banner==null?app.icon:app.banner;
        if (art!=null) picture.setImageDrawable(cloneIcon(art));
        picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
        picture.setBackground(shape(0xff17212f,10));picture.setClipToOutline(true);
        header.addView(picture,new LinearLayout.LayoutParams(dp(80),dp(45)));
        TextView title=text(app.label,19,WHITE,true);
        title.setPaddingRelative(dp(12),0,dp(12),0);title.setSingleLine(true);
        header.addView(title);header.setPadding(dp(8),dp(6),dp(8),dp(14));panel.addView(header);
        ScrollView scroll=new ScrollView(this);
        LinearLayout rows=vertical();scroll.addView(rows);panel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        AlertDialog dialog=new AlertDialog.Builder(this).setView(panel).create();
        for(int i=0;i<labels.size();i++) {
            int index=i;
            int image=i==0?android.R.drawable.ic_menu_edit:i==1?android.R.drawable.ic_menu_gallery:
                    i==2?android.R.drawable.btn_star_big_on:i==labels.size()-1?android.R.drawable.ic_menu_info_details:
                    i==labels.size()-2?android.R.drawable.ic_menu_close_clear_cancel:android.R.drawable.ic_menu_sort_by_size;
            TextView item=text(labels.get(i),15,WHITE,true);
            Drawable icon=getDrawable(image).mutate();icon.setBounds(0,0,dp(19),dp(19));icon.setTint(lucentTextColor(WHITE));
            item.setCompoundDrawablesRelative(icon,null,null,null);item.setCompoundDrawablePadding(dp(12));
            item.setPaddingRelative(dp(13),0,dp(9),0);item.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
            item.setFocusable(true);item.setBackground(lucentActionStyle());
            item.setOnClickListener(v->{dialog.dismiss();actions.get(index).run();});
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,dp(43));size.bottomMargin=dp(3);
            rows.addView(item,size);
        }
        dialog.show();styleLucentDialog(dialog);
        dialog.getWindow().setLayout(dp(365),dp(440));
        rows.getChildAt(0).setFocusableInTouchMode(true);rows.getChildAt(0).requestFocus();
        animateLucentOverlay(panel,appsDrawer == null ? focusTargets.get(focus) : appsDrawer.findViewWithTag(focus));
    }

    private void appCategories(App app, String focus) {
        List<String> names = folderNames();
        boolean[] selected = new boolean[names.size()];
        for (int i = 0; i < names.size(); i++) selected[i] = profile.categoryApps(names.get(i)).contains(app.id);
        boolean[] prior = selected.clone();
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(app.label)
                .setMultiChoiceItems(names.toArray(new String[0]), selected, (window, i, checked) -> selected[i] = checked)
                .setNegativeButton(t("Cancel", "ביטול"), null)
                .setPositiveButton(t("OK", "אישור"), (window, choice) -> {
                    if (editFolders(state -> {
                        for (int i = 0; i < names.size(); i++) {
                            if (selected[i] == prior[i]) continue;
                            String name = names.get(i);
                            List<String> members = state.members(name);
                            if (selected[i]) members.add(app.id);
                            else members.remove(app.id);
                            state.setMembers(name, members);
                        }
                    })) render("home", focus);
                }).show();
        styleLucentDialog(dialog);
    }

    private boolean suggestionsEnabled() {
        return !safe() && profile.enabled("lucentSuggestions", false);
    }

    private void explainSuggestions() {
        StringBuilder message = new StringBuilder(t(
                "Launches before and after 14:00 are counted separately. The current period counts triple. Recent use breaks ties. Counts stop at 1,000 per period.",
                "הפעלות לפני 14:00 ומשעה זו ואילך נספרות בנפרד. לתקופה הנוכחית משקל משולש. במקרה של שוויון יש עדיפות לשימוש האחרון. הספירה מוגבלת ל־1,000 לכל תקופה."));
        List<App> ranked = namedApps(recommendations.ranked(), false);
        if (ranked.isEmpty()) message.append(t("\n\nNo recorded launches yet.", "\n\nעדיין לא נרשמו הפעלות."));
        for (int i = 0; i < Math.min(5, ranked.size()); i++) {
            App app = ranked.get(i);
            int[] counts = recommendations.counts(app.id);
            message.append("\n\n").append(app.label).append("\n")
                    .append(t("Before 14:00 · ", "לפני 14:00 · ")).append(counts[0])
                    .append(t("    From 14:00 · ", "    מ־14:00 · ")).append(counts[1]);
        }
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(t("Why these apps?", "למה האפליקציות האלה?"))
                .setMessage(message).setPositiveButton(t("Close", "סגירה"), null).show();
        styleLucentDialog(dialog);
    }

    private void searchDialog() {
        textPrompt(jellyfin.configured() ? t("Search apps and media", "חיפוש אפליקציות ומדיה")
                : t("Search apps", "חיפוש אפליקציות"), search, 90, value -> {
            if (!value.isEmpty()) performSearch(value);
        });
    }

    private void openCalendar(String from) {
        calendarReturnPage = from;
        render("calendar", null);
    }

    private boolean hasCalendarPermission() {
        return checkSelfPermission(android.Manifest.permission.READ_CALENDAR) == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (curtain) return;
        if (request == READ_AGENDA && "calendar".equals(page)) render("calendar", null);
    }

    private void renderCalendar() {
        heading(t("Google Calendar", "יומן Google"), t("Today and tomorrow", "היום ומחר"));
        action(t("Connect Google account", "חיבור חשבון Google"), "first:google-account", () -> {
            Intent intent = new Intent(Settings.ACTION_ADD_ACCOUNT)
                    .putExtra(Settings.EXTRA_ACCOUNT_TYPES, new String[]{"com.google"});
            openCalendarAccountSettings(intent);
        });
        action(t("Manage accounts and sync", "ניהול חשבונות וסנכרון"), "calendar:sync", () ->
                openCalendarAccountSettings(new Intent(Settings.ACTION_SYNC_SETTINGS)));
        if (!hasCalendarPermission()) {
            action(t("Allow calendar access", "מתן גישה ליומן"), "first:calendar", () ->
                    requestPermissions(new String[]{android.Manifest.permission.READ_CALENDAR}, READ_AGENDA));
            note(t("Add or select a Google account above, then allow Lucent to read its synced calendars.",
                    "מוצגים יומני Google שכבר מסונכרנים לטלוויזיה. הגישה היא לקריאה בלבד."));
            return;
        }
        action(t("Refresh agenda", "רענון היומן"), "first:calendar", () -> {
            agendaChecked = 0;
            render("calendar", "first:calendar");
        });
        toggle("calendar:widget", "lucentAgenda", t("Calendar on Home", "יומן במסך הבית"), false);
        LinearLayout agenda = vertical();
        agenda.setPaddingRelative(dp(22), dp(16), dp(22), dp(16));
        agenda.setBackground(lucentGlass(agenda, 22, true));
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, -2);
        size.topMargin = dp(16);
        body.addView(agenda, size);
        agenda.addView(text(t("Loading agenda…", "טוען יומן…"), 15, SUBTLE, false));
        worker.execute(() -> {
            List<GoogleAgenda.Event> events = null;
            try {
                events = GoogleAgenda.upcoming(this, System.currentTimeMillis());
            } catch (RuntimeException unavailable) {
                // Calendar access or the provider can become unavailable during a query.
            }
            List<GoogleAgenda.Event> result = events;
            handler.post(() -> {
                if (isDestroyed()) return;
                homeAgenda = result;
                agendaChecked = SystemClock.elapsedRealtime();
                if (!agenda.isAttachedToWindow() || !"calendar".equals(page)) return;
                agenda.removeAllViews();
                if (result == null || result.isEmpty()) {
                    String message = result == null
                            ? t("Calendar data is unavailable.", "נתוני היומן אינם זמינים.")
                            : t("No events from a synced Google calendar.", "אין אירועים מיומן Google מסונכרן.");
                    agenda.addView(text(message, 17, WHITE, true));
                    agenda.addView(text(t("Check Google Calendar sync in Android account settings.",
                            "בדקו את סנכרון יומן Google בהגדרות החשבון של Android."), 14, SUBTLE, false));
                    return;
                }
                for (GoogleAgenda.Event event : result) {
                    String pattern = event.allDay ? "EEE, d MMM" : android.text.format.DateFormat.is24HourFormat(this)
                            ? "EEE, d MMM · HH:mm" : "EEE, d MMM · h:mm a";
                    SimpleDateFormat when = new SimpleDateFormat(pattern, locale());
                    if (event.allDay) when.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
                    TextView dateLabel = text(when.format(new Date(event.start)) + (event.allDay
                            ? t(" · All day", " · כל היום") : ""), 13, SUBTLE, true);
                    dateLabel.setPaddingRelative(0, dp(7), 0, 0);
                    agenda.addView(dateLabel);
                    TextView title = text(event.title == null || event.title.trim().isEmpty()
                            ? t("Untitled event", "אירוע ללא שם") : event.title, 19, WHITE, true);
                    title.setMaxLines(2);
                    title.setEllipsize(TextUtils.TruncateAt.END);
                    title.setPaddingRelative(0, 0, 0, dp(8));
                    agenda.addView(title);
                }
            });
        });
    }

    private void openCalendarAccountSettings(Intent intent) {
        intent.setFlags(0);
        if (!start(intent) && !Settings.ACTION_SYNC_SETTINGS.equals(intent.getAction())) {
            start(new Intent(Settings.ACTION_SYNC_SETTINGS));
        }
    }

    private boolean usesHomeAgenda() {
        HomeLayouts.Layout active = currentComposition();
        if (ambientAgenda() || profile.enabled("lucentAgenda", false)) return true;
        if (active == null) return false;
        for (List<String> layers : active.stacks.values()) if (layers.contains("calendar")) return true;
        return active.modules.contains("calendar");
    }

    private void refreshHomeAgenda() {
        if (!isLucent() || safe() || !hasCalendarPermission() || !usesHomeAgenda()
                || agendaBusy || (agendaChecked != 0 && SystemClock.elapsedRealtime() - agendaChecked < 60_000)) return;
        agendaBusy = true;
        worker.execute(() -> {
            List<GoogleAgenda.Event> events;
            try {
                events = GoogleAgenda.upcoming(this, System.currentTimeMillis());
            } catch (RuntimeException unavailable) {
                events = new ArrayList<>();
            }
            List<GoogleAgenda.Event> result = events;
            handler.post(() -> {
                agendaBusy = false;
                agendaChecked = SystemClock.elapsedRealtime();
                if (GoogleAgenda.unchanged(homeAgenda, result)) return;
                homeAgenda = result;
                if (!isDestroyed() && resumed && ambientAgenda()) {render("ambient",null);return;}
                if (!isDestroyed() && isLucent() && "home".equals(page) && !lucentExpanded && !editingHome
                        && search.isEmpty() && hasCalendarPermission() && usesHomeAgenda()) {
                    render("home", currentFocus());
                }
            });
        });
    }

    private void renderHomeAgenda() {
        if (!hasCalendarPermission() || !profile.enabled("lucentAgenda", false)) return;
        refreshHomeAgenda();
        if (homeAgenda == null) return;
        LinearLayout card = vertical();
        card.setPaddingRelative(dp(16), dp(10), dp(16), dp(12));
        java.time.LocalDate today = java.time.LocalDate.now();
        for (java.time.LocalDate day : Arrays.asList(today, today.plusDays(1))) {
            GoogleAgenda.Event first = null;
            int count = 0;
            for (GoogleAgenda.Event event : homeAgenda) {
                if (!day.equals(event.day)) continue;
                if (first == null) first = event;
                count++;
            }
            if (first == null) continue;
            TextView label = text(today.equals(day) ? t("Today", "היום") : t("Tomorrow", "מחר"),
                    11, SUBTLE, true);
            String summary = first.title == null || first.title.isEmpty() ? t("Untitled event", "אירוע ללא שם") : first.title;
            if (count > 1) summary += "  +" + (count - 1);
            TextView title = text(summary, 17, WHITE, true);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(label);
            card.addView(title);
        }
        if (card.getChildCount() == 0) return;
        focusable(card, "first:agenda-widget", 0xff263647, 18, false, () -> openCalendar("home"));
        StateListDrawable material = new StateListDrawable();
        material.addState(new int[]{android.R.attr.state_focused}, shape(lucentLight ? 0xffdce8ee : 0xff34485a, 18));
        material.addState(new int[]{}, lucentGlass(card, 18, true));
        card.setBackground(material);
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(268), -2);
        size.topMargin = dp(8);
        body.addView(card, size);
    }

    private android.media.session.MediaController activeMedia() {
        List<android.media.session.MediaController> sessions = LucentNotificationAccess.sessions(this);
        return MediaSessions.active(sessions, null);
    }

    private String mediaTitle(android.media.session.MediaController controller) {
        if (controller == null) return t("No active media", "אין מדיה פעילה");
        android.media.MediaMetadata metadata = controller.getMetadata();
        if (metadata != null) {
            CharSequence title = metadata.getDescription().getTitle();
            if (title != null && title.length() > 0) return title.toString();
        }
        App app = apps.get(controller.getPackageName());
        return app == null ? t("Media session", "הפעלת מדיה") : app.label;
    }

    private void showMediaPermissionHelp() {
        note(t("Android access shows compatible media and notifications. Optional history stores only the app and time.",
                "הגישה ב־Android מציגה מדיה והתראות תואמות. היסטוריה אופציונלית שומרת רק את האפליקציה והזמן."));
        action(t("Open Android notification access", "פתיחת גישה להתראות ב־Android"), "first:notification-permission", () ->
                start(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
    }

    /** A single observer per visible player. Never polls an inactive or paused session. */
    private final class PlayerPanel extends LinearLayout {
        final boolean compact;
        final MediaSessions sessions;
        final TextView track, byline, source, time;
        final LinearLayout controls, info;
        final ImageView cover;
        final ProgressBar progress;
        final Runnable ticker = this::tick;
        boolean observing;
        long duration;
        String actionSet = "";

        PlayerPanel(boolean compact) {
            super(MainActivity.this);
            this.compact = compact;
            sessions = new MediaSessions(MainActivity.this, this::refresh);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            int inset = dp(compact ? 5 : 26);
            setPadding(inset,inset,inset,inset);
            if (!compact) setBackground(lucentGlass(this,32,true));
            cover = new ImageView(getContext());
            cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
            cover.setBackground(shape(0xff1f3040,compact ? 9 : 20));
            cover.setClipToOutline(true);
            int art = dp(compact ? 58 : 259);
            addView(cover,new LinearLayout.LayoutParams(art,art));
            info = vertical();
            info.setGravity(Gravity.CENTER_VERTICAL);
            info.setPaddingRelative(dp(compact ? 10 : 32),0,0,0);
            source = text("",14,SUBTLE,true);
            track = text("",compact ? 14 : 31,WHITE,true);
            byline = text("",17,SUBTLE,false);
            time = text("",12,SUBTLE,true);
            time.setTextDirection(View.TEXT_DIRECTION_LTR);
            time.setGravity(Gravity.CENTER);
            for (TextView label : Arrays.asList(source,track,byline)) {
                label.setMaxLines(label == track && !compact ? 2 : 1);
                label.setEllipsize(TextUtils.TruncateAt.END);
                label.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
            }
            if (!compact) info.addView(source);
            info.addView(track);
            if (!compact) info.addView(byline);
            progress = new ProgressBar(getContext(),null,android.R.attr.progressBarStyleHorizontal);
            progress.setMax(1000);
            progress.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            if (!compact) {
                info.addView(progress,new LinearLayout.LayoutParams(-1,dp(27)));
                info.addView(time);
            }
            controls = horizontal();
            controls.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            controls.setGravity(Gravity.CENTER_VERTICAL);
            info.addView(controls,new LinearLayout.LayoutParams(-1,dp(compact ? 40 : 72)));
            addView(info,new LinearLayout.LayoutParams(0,-2,1));
        }

        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); observe(true); }
        @Override protected void onDetachedFromWindow() { observe(false); super.onDetachedFromWindow(); }
        @Override protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            if (sessions != null) observe(visibility == VISIBLE && isAttachedToWindow());
        }
        void observe(boolean on) {
            if (observing == on) return;
            observing = on;
            if (on) sessions.start();
            else { sessions.stop(); removeCallbacks(ticker); }
        }
        void tick() {
            removeCallbacks(ticker);
            PlaybackState state = sessions.state();
            long position = MediaSessions.position(state,duration);
            progress.setVisibility(position < 0 ? GONE : VISIBLE);
            time.setVisibility(position < 0 ? GONE : VISIBLE);
            if (position < 0 || compact || duration<=0) return;
            int next=(int)(1000d * position / duration);
            progress.setProgress(next,observing && next>progress.getProgress() && next-progress.getProgress()<25 && animationMs()>0);
            time.setText(MediaSessions.clock(position) + "     /     " + MediaSessions.clock(duration));
            if (observing && MediaSessions.playing(state) && position<duration) postDelayed(ticker,1000);
        }
        void refresh() {
            MediaController c = sessions.controller();
            MediaMetadata metadata = c == null ? null : c.getMetadata();
            PlaybackState state = sessions.state();
            duration = metadata == null ? 0 : metadata.getLong(MediaMetadata.METADATA_KEY_DURATION);
            android.graphics.Bitmap art = metadata == null ? null : metadata.getDescription().getIconBitmap();
            int color = accent();
            if (art!=null && !art.isRecycled() && art.getWidth()<=1600 && art.getHeight()<=1600) {
                cover.setImageBitmap(art);
                if (art.getConfig()!=android.graphics.Bitmap.Config.HARDWARE)
                    color = blend(art.getPixel(art.getWidth()/2,art.getHeight()/2),lucentLight ? 0xff132635 : WHITE,.51f);
            } else cover.setImageResource(R.drawable.lucent_nav_quick);
            progress.setProgressTintList(ColorStateList.valueOf(color));
            source.setTextColor(color);
            App app = c == null ? null : apps.get(c.getPackageName());
            source.setText(c == null ? "" : (app == null ? c.getPackageName() : app.label) + "   ·   " +
                    MediaSessions.status(state, rtl()));
            track.setText(mediaTitle(c));
            List<String> details = new ArrayList<>();
            if (metadata!=null) for(String key : Arrays.asList(MediaMetadata.METADATA_KEY_ARTIST,MediaMetadata.METADATA_KEY_ALBUM)) {
                String value = metadata.getString(key);
                if (!TextUtils.isEmpty(value)) details.add(value);
            }
            byline.setText(c==null ? t("Start playback in a compatible app.","התחילו לנגן באפליקציה תואמת.") : TextUtils.join("   ·   ",details));
            tick();
            long actions = state == null ? 0 : state.getActions();
            boolean playing = MediaSessions.playing(state);
            boolean seek = !compact && (actions & PlaybackState.ACTION_SEEK_TO) != 0 && MediaSessions.position(state,duration)>=0;
            String signature = actions + "/" + playing + "/" + seek + "/" + sessions.available().size();
            if (signature.equals(actionSet)) return;
            actionSet = signature;
            boolean restore = controls.hasFocus();
            Object tag = restore ? controls.findFocus().getTag() : null;
            controls.removeAllViews();
            if ((actions & PlaybackState.ACTION_SKIP_TO_PREVIOUS)!=0) key("previous",android.R.drawable.ic_media_previous,t("Previous","הקודם"));
            if (seek) key("back",0,"−15s");
            if ((actions & (PlaybackState.ACTION_PLAY_PAUSE | (playing ? PlaybackState.ACTION_PAUSE : PlaybackState.ACTION_PLAY)))!=0)
                key("toggle",playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
                        playing ? t("Pause","השהיה") : t("Play","ניגון"));
            if (seek) key("forward",0,"+15s");
            if ((actions & PlaybackState.ACTION_SKIP_TO_NEXT)!=0) key("next",android.R.drawable.ic_media_next,t("Next","הבא"));
            if(!compact && apps.containsKey("com.almog.spotv") && !profile.list("hidden").contains("com.almog.spotv"))
                key("spotv",0,"Spotv");
            if (!compact && sessions.available().size()>1) key("switch",android.R.drawable.ic_menu_rotate,t("Switch app","החלפת יישום"));
            if (!compact && controls.getChildCount()>0 && (restore || "playing".equals(page) && currentFocus()==null)) {
                View preferred = controls.findViewWithTag(restore ? tag : "toggle");
                View target = preferred == null ? controls.getChildAt(0) : preferred;
                target.post(target::requestFocus);
            }
        }
        void key(String id,int resource,String label) {
            TextView button = text(resource==0 ? label : "",14,WHITE,true);
            button.setGravity(Gravity.CENTER);
            button.setContentDescription(label);
            button.setTag(id);
            button.setFocusable(true);
            button.setBackground(lucentActionStyle());
            if (resource!=0) {
                Drawable icon = getDrawable(resource).mutate();
                int size = dp(compact ? 18 : 24);
                icon.setBounds(0,0,size,size);
                icon.setTint(lucentTextColor(WHITE));
                button.setCompoundDrawables(icon,null,null,null);
                button.setPadding((dp(compact ? 43 : 59)-size)/2,0,0,0);
            }
            button.setOnClickListener(v -> {
                if("spotv".equals(id)){
                    App target=apps.get("com.almog.spotv");
                    if(target!=null)launchApp(target);
                    return;
                }
                MediaController current = sessions.controller();
                if (current == null) return;
                MediaController.TransportControls commands = current.getTransportControls();
                try {
                    switch(id) {
                        case "switch":
                            sessions.selectNext();
                            break;
                        case "previous": commands.skipToPrevious(); break;
                        case "next": commands.skipToNext(); break;
                        case "toggle": if (MediaSessions.playing(sessions.state())) commands.pause(); else commands.play(); break;
                        default:
                            long pos = MediaSessions.position(sessions.state(),duration);
                            if (pos>=0) commands.seekTo(Math.min(duration,Math.max(0,pos+("back".equals(id)?-15000:15000))));
                    }
                } catch (RuntimeException unavailable) { toast(t("Playback unavailable","הניגון אינו זמין")); }
            });
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(compact ? 43 : 59),dp(compact ? 36 : 49));
            size.rightMargin = dp(6); controls.addView(button,size);
        }
    }

    private void musicStage() {
        if (!safe() && resumed) MusicStage.show(this, rtl(), animationMs() == 0, accent());
    }

    private void renderNowPlaying() {
        heading(t("Now Playing", "מתנגן עכשיו"), "");
        if (!LucentNotificationAccess.isAuthorized(this)) { showMediaPermissionHelp(); return; }
        action(t("Full-screen player","נגן במסך מלא"), "first:music-stage", this::musicStage);
        body.addView(new PlayerPanel(false),new LinearLayout.LayoutParams(-1,-2));
    }

    private void renderNotifications() {
        heading(t("Notification Center", "מרכז התראות"), t("Notification text is hidden until you open an item.", "תוכן ההתראות מוסתר עד לפתיחת פריט."));
        if (!safe() && !profile.readOnly()) action(t("Local history","היסטוריה מקומית")+"  ·  "
                +(noticeHistory.enabled()?t("On","פעיל"):t("Off","כבוי")),"notice:history",this::notificationHistory);
        if (!LucentNotificationAccess.isAuthorized(this)) {
            showMediaPermissionHelp();
            return;
        }
        android.service.notification.StatusBarNotification[] records = LucentNotificationAccess.notifications();
        List<String> muted = profile.list("mutedSources");
        List<String> sources = new ArrayList<>(muted);
        Map<String,List<String>> groups = new LinkedHashMap<>();
        for (android.service.notification.StatusBarNotification record : records) {
            String id = record.getPackageName();
            if (id.equals(getPackageName())) continue;
            if (!sources.contains(id)) sources.add(id);
            if (!muted.contains(id)) groups.computeIfAbsent(id, ignored -> new ArrayList<>()).add(record.getKey());
        }
        if (!sources.isEmpty()) action(t("Filter notification sources", "סינון מקורות התראה"),
                "first:notice-filter", () -> editNotificationFilter(sources, muted));
        if (groups.isEmpty()) note(t("No visible notifications.", "אין התראות גלויות."));
        int index = 0;
        for (Map.Entry<String,List<String>> entry : groups.entrySet()) {
            List<String> keys = entry.getValue();
            String label = notificationSource(entry.getKey());
            action(label + "  ·  " + keys.size(), "first:notice:" + index++, () -> {
                if (keys.size() == 1) openNotice(keys.get(0), label);
                else {
                    String[] items = new String[keys.size()];
                    for (int i = 0; i < items.length; i++) items[i] = t("Notification ", "התראה ") + (i + 1);
                    styleLucentDialog(new AlertDialog.Builder(this).setTitle(label)
                            .setItems(items, (dialog, i) -> openNotice(keys.get(i), label)).show());
                }
            });
            if (index == 20) break;
        }
    }

    private String notificationSource(String id) {
        App app = apps.get(id);
        return app == null ? id : app.label;
    }

    private void editNotificationFilter(List<String> sources, List<String> muted) {
        String[] labels = new String[sources.size()];
        boolean[] selected = new boolean[labels.length];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = notificationSource(sources.get(i));
            selected[i] = muted.contains(sources.get(i));
        }
        styleLucentDialog(new AlertDialog.Builder(this)
                .setTitle(t("Hide from Notification Center", "הסתרה ממרכז ההתראות"))
                .setMultiChoiceItems(labels, selected, (dialog, i, checked) -> selected[i] = checked)
                .setNegativeButton(t("Cancel", "ביטול"), null)
                .setPositiveButton(t("Save", "שמירה"), (dialog, which) -> {
                    List<String> hidden = new ArrayList<>();
                    for (int i = 0; i < labels.length; i++) if (selected[i]) hidden.add(sources.get(i));
                    try {
                        org.json.JSONObject copy = new org.json.JSONObject(profile.json());
                        copy.put("mutedSources", new org.json.JSONArray(hidden));
                        profile.importJson(copy.toString());
                    } catch (org.json.JSONException invalid) {
                        toast(t("Unable to save filter", "לא ניתן לשמור את הסינון"));
                    }
                    LucentNotificationAccess.observe(this,noticeHistory,profile);
                    render("notifications", "first:notice-filter");
                }).show());
    }

    private void notificationHistory() {
        if (safe() || profile.readOnly()) return;
        boolean enabled=noticeHistory.enabled();
        boolean authorized=LucentNotificationAccess.isAuthorized(this);
        List<String> labels=new ArrayList<>();
        List<Runnable> actions=new ArrayList<>();
        if (!enabled && !authorized) { showMediaPermissionHelpDialog(); return; }
        labels.add(enabled?t("Turn off and erase history","כיבוי ומחיקת ההיסטוריה"):t("Turn on local history","הפעלת היסטוריה מקומית"));
        actions.add(()->confirmHistory(enabled?0:1));
        if (enabled) {
            labels.add(t("Clear local history","ניקוי ההיסטוריה המקומית"));
            actions.add(()->confirmHistory(2));
            if (authorized) {
                List<String> excluded=profile.list("mutedSources");
                excluded.addAll(profile.list("hidden"));
                SimpleDateFormat stamp=new SimpleDateFormat("EEE d MMM  ·  HH:mm",locale());
                for (NotificationJournal.Entry entry:noticeHistory.entries(System.currentTimeMillis())) {
                    if (excluded.contains(entry.source)) continue;
                    String source=notificationSource(entry.source);
                    String time=stamp.format(new Date(entry.time));
                    labels.add(source+"   ·   "+time);
                    actions.add(()->alert(source,time+"\n"+t("Only the app and posting time were saved.","נשמרו רק האפליקציה ושעת ההתראה.")));
                }
            }
        }
        menu(t("Local history","היסטוריה מקומית")+(enabled && labels.size()==2?t(" · Empty"," · ריקה"):""),labels,actions);
    }

    private void showMediaPermissionHelpDialog() {
        alert(t("Notification access","גישה להתראות"),t("Grant notification access in Android first.","תחילה אפשרו גישה להתראות בהגדרות Android."));
    }

    private void confirmHistory(int operation) {
        String message=operation==1?t("Keep up to 60 app names and posting times for seven days in this Space. Message text is never saved. Turning this off clears the list.",
                "שמירת עד 60 שמות אפליקציות וזמני התראות לשבעה ימים במרחב זה. תוכן ההודעות לא נשמר. כיבוי ינקה את הרשימה."):
                operation==2?t("Erase the saved list and keep recording new entries?","למחוק את הרשימה ולהמשיך לשמור התראות חדשות?"):
                t("Stop recording and erase this Space’s history?","להפסיק לשמור ולמחוק את ההיסטוריה של מרחב זה?");
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(t("Local history","היסטוריה מקומית"))
                .setMessage(message).setNegativeButton(t("Cancel","ביטול"),null)
                .setPositiveButton(t("Confirm","אישור"),(d,w)->{
                    if (operation==1 && !LucentNotificationAccess.isAuthorized(this)) { showMediaPermissionHelpDialog(); return; }
                    LucentNotificationAccess.stopObserving(noticeHistory);
                    boolean ok=operation==2?noticeHistory.clear():noticeHistory.enabled(operation==1);
                    LucentNotificationAccess.observe(this,noticeHistory,profile);
                    if (!ok) toast(t("History could not be updated","לא ניתן לעדכן את ההיסטוריה"));
                    render("notifications","notice:history");
                }).show();
        styleLucentDialog(dialog);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
    }

    private void openNotice(String key, String label) {
        if (LucentNotificationAccess.isAuthorized(this)) {
            for (android.service.notification.StatusBarNotification record : LucentNotificationAccess.notifications()) {
                if (key.equals(record.getKey()) && !profile.list("mutedSources").contains(record.getPackageName())) {
                    showPersonalNotification(record, label);
                    return;
                }
            }
        }
        toast(t("Notification no longer available", "ההתראה כבר אינה זמינה"));
        render("notifications", null);
    }

    private void showPersonalNotification(android.service.notification.StatusBarNotification item, String label) {
        android.app.Notification notification = item.getNotification();
        CharSequence title = notification.extras.getCharSequence(android.app.Notification.EXTRA_TITLE);
        CharSequence message = notification.extras.getCharSequence(android.app.Notification.EXTRA_TEXT);
        AlertDialog.Builder builder = new AlertDialog.Builder(this).setTitle(label)
                .setMessage((title == null ? "" : title.toString()) + (message == null ? "" : "\n" + message))
                .setNegativeButton(t("Back", "חזרה"), null);
        if (item.isClearable()) builder.setNeutralButton(t("Manage","ניהול"),(d,w)->{
            List<String> labels=Arrays.asList(t("Snooze for 15 minutes","השהיה ל־15 דקות"),t("Dismiss","הסרה"));
            menu(label,labels,Arrays.asList(()->manageNotice(item,true),()->manageNotice(item,false)));
        });
        if (notification.contentIntent!=null) builder.setPositiveButton(t("Open","פתיחה"),(dialog,which)->{
            if (!currentNotice(item)) { unavailableNotice(); return; }
            try { notification.contentIntent.send(); }
            catch (android.app.PendingIntent.CanceledException | RuntimeException unavailable) { unavailableNotice(); }
        });
        styleLucentDialog(builder.show());
    }

    private boolean currentNotice(android.service.notification.StatusBarNotification item) {
        if (!resumed || !LucentNotificationAccess.isAuthorized(this) || profile.list("mutedSources").contains(item.getPackageName())) return false;
        for (android.service.notification.StatusBarNotification record:LucentNotificationAccess.notifications()) {
            if (item.getKey().equals(record.getKey()) && item.getPostTime()==record.getPostTime()
                    && item.getPackageName().equals(record.getPackageName())) return true;
        }
        return false;
    }

    private void unavailableNotice() { toast(t("Notification action unavailable","פעולת ההתראה אינה זמינה")); }
    private void manageNotice(android.service.notification.StatusBarNotification item,boolean later) {
        if (!item.isClearable() || !currentNotice(item) || !LucentNotificationAccess.dismiss(item.getKey(),later)) unavailableNotice();
        handler.postDelayed(()->{ if (resumed && "notifications".equals(page)) render("notifications",null); },350);
    }

    private void renderSearch() {
        if (isLucent() && !safe()) {
            renderLucentSearch();
            return;
        }
        heading(t("Search", "חיפוש"), jellyfin.configured()
                ? t("Find apps and Jellyfin titles", "חיפוש אפליקציות ותכנים ב־Jellyfin")
                : t("Find an app on this TV", "חיפוש אפליקציה בטלוויזיה"));
        action(t("Enter a search", "הקלדת חיפוש"), "first:query", this::searchDialog);
        List<String> recent = profile.list("searchHistory");
        if (recent.isEmpty()) return;
        rowHeader(t("Recent searches", "חיפושים אחרונים"));
        for (int i = 0; i < recent.size(); i++) {
            String query = recent.get(i);
            action(query, "search:recent:" + i, () -> performSearch(query));
        }
    }

    private void renderLucentSearch() {
        heading(t("Search", "חיפוש"), "");
        LinearLayout panel = vertical();
        panel.setPaddingRelative(dp(19), dp(12), dp(19), dp(17));
        panel.setBackground(lucentGlass(panel, 24, true));
        body.addView(panel, new LinearLayout.LayoutParams(-1, -2));

        EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setSelectAllOnFocus(false);
        field.setTextColor(lucentTextColor(WHITE));
        field.setHintTextColor(lucentTextColor(SUBTLE));
        field.setTextSize(20);
        field.setPaddingRelative(dp(15), dp(7), dp(15), dp(7));
        field.setHint(t("Find an app", "חיפוש אפליקציה"));
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        field.setBackground(lucentActionStyle());
        field.setText(search);
        field.setTag("first:query");
        focusTargets.put("first:query", field);
        panel.addView(field, new LinearLayout.LayoutParams(-1, dp(49)));
        LinearLayout results = vertical();
        panel.addView(results, new LinearLayout.LayoutParams(-1, -2));
        List<CommandPalette.Item> localActions=commandCatalog();
        java.util.function.Consumer<String> refresh = query -> {
            focusTargets.keySet().removeIf(key -> key.startsWith("app:liveSearch:") || key.startsWith("search:recent:") || key.startsWith("search:personal:"));
            focusApps.keySet().removeIf(key -> key.startsWith("app:liveSearch:"));
            results.removeAllViews();
            LinearLayout previous = body;
            body = results;
            try {
                String needle = CommandSearch.fold(query);
                if (needle.isEmpty()) {
                    List<String> history = profile.list("searchHistory");
                    if (!history.isEmpty()) {
                        rowHeader(t("Recent searches", "חיפושים אחרונים"));
                        LinearLayout chips = carousel();
                        for (int i = 0; i < Math.min(6, history.size()); i++) {
                            String term = history.get(i);
                            TextView chip = text(term, 13, WHITE, true);
                            chip.setMaxWidth(dp(195));
                            chip.setSingleLine(true);
                            chip.setEllipsize(TextUtils.TruncateAt.END);
                            chip.setGravity(Gravity.CENTER);
                            chip.setPaddingRelative(dp(14), 0, dp(14), 0);
                            focusable(chip, "search:recent:" + i, 0xff253545, 18, false, () -> {
                                field.setText(term);
                                field.setSelection(field.length());
                            });
                            chip.setBackground(lucentActionStyle());
                            LinearLayout.LayoutParams chipSize = new LinearLayout.LayoutParams(-2, dp(36));
                            chipSize.setMarginEnd(dp(8));
                            chips.addView(chip, chipSize);
                        }
                    }
                    boolean keep=profile.enabled("keepSearchHistory",true);
                    action(keep?t("Stop saving searches","הפסקת שמירת חיפושים"):t("Save recent searches","שמירת חיפושים אחרונים"),
                            "search:personal:history",()->{
                                profile.set("keepSearchHistory",!keep);
                                render("search","first:query");
                            });
                    if (!history.isEmpty()) action(t("Clear recent searches","ניקוי חיפושים אחרונים"),"search:personal:erase",()->
                            styleLucentDialog(new AlertDialog.Builder(this).setTitle(t("Clear searches in this Space?","לנקות חיפושים במרחב זה?"))
                                    .setNegativeButton(t("Cancel","ביטול"),null)
                                    .setPositiveButton(t("Clear","ניקוי"),(d,w)->{
                                        profile.setList("searchHistory",new ArrayList<>());
                                        render("search","first:query");
                                    }).show()));
                    List<App> suggestions = suggestionsEnabled()
                            ? namedApps(recommendations.ranked(), false) : new ArrayList<>();
                    if (suggestions.isEmpty()) suggestions = namedApps(profile.list("favorites"), false);
                    if (suggestions.isEmpty()) suggestions = visibleApps();
                    if (!suggestions.isEmpty()) addAppsRow("liveSearch", t("Suggested apps", "אפליקציות מוצעות"),
                            suggestions.subList(0, Math.min(5, suggestions.size())), null);
                } else {
                    List<App> matches = new ArrayList<>();
                    for (App app : visibleApps()) {
                        if (matchesApp(app,needle)) matches.add(app);
                    }
                    addAppsRow("liveSearch", t("Applications", "אפליקציות"), matches,
                            t("No matching apps", "אין אפליקציות מתאימות"));
                    addPersonalSearchActions(needle,localActions);
                }
            } finally {
                body = previous;
            }
        };
        field.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence value, int start, int before, int count) {
                refresh.accept(value.toString());
            }
            @Override public void afterTextChanged(android.text.Editable value) {}
        });
        field.setOnEditorActionListener((view, action, event) -> {
            if (action != android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) return false;
            String value = field.getText().toString().trim();
            if (!value.isEmpty()) {
                android.view.inputmethod.InputMethodManager keyboard = getSystemService(android.view.inputmethod.InputMethodManager.class);
                if (keyboard != null) keyboard.hideSoftInputFromWindow(field.getWindowToken(), 0);
                performSearch(value);
            }
            return true;
        });
        refresh.accept(field.getText().toString());
    }

    private boolean matchesApp(App app,String query) {
        return CommandSearch.matches(CommandSearch.fold(app.label+" "+app.originalLabel+" "+app.id),
                CommandSearch.fold(query).split(" "));
    }

    private void addPersonalSearchActions(String query,List<CommandPalette.Item> catalog) {
        String[] words=CommandSearch.fold(query).split(" ");
        int count=0;
        for (CommandPalette.Item item:catalog) {
            if (item.id.startsWith("app-") || !CommandSearch.matches(item.index,words)) continue;
            if (count==0) rowHeader("Nocturne");
            action(item.category+"  ·  "+item.label,"search:personal:"+count++,item.action);
            if (count==24) break;
        }
    }

    private void performSearch(String query) {
        List<String> previous = profile.list("searchHistory");
        if (profile.enabled("keepSearchHistory",true)) {
            previous.remove(query);
            previous.add(0, query);
            profile.setList("searchHistory", new ArrayList<>(previous.subList(0, Math.min(6, previous.size()))));
        }
        search = query;
        libraryResults = null;
        int generation = ++searchGeneration;
        searchingLibrary = jellyfin.configured();
        render("home", "first:clear");
        if (searchingLibrary) jellyfin.searchLibrary(query, result -> {
            if (generation != searchGeneration || !search.equals(query) || isDestroyed()) return;
            searchingLibrary = false;
            libraryResults = result;
            if ("home".equals(page)) render("home", currentFocus());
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
            styleLucentDialog(dialog);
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

    private void chooseControlShortcuts() {
        List<App> available = visibleApps();
        List<String> chosen = profile.list("lucentControlApps");
        String[] labels = new String[available.size()];
        boolean[] selected = new boolean[available.size()];
        for (int i = 0; i < available.size(); i++) {
            labels[i] = available.get(i).label;
            selected[i] = chosen.contains(available.get(i).id);
        }
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(t("Control Center shortcuts", "קיצורי מרכז הבקרה"))
                .setMultiChoiceItems(labels, selected, (window, index, checked) -> selected[index] = checked)
                .setNegativeButton(t("Cancel", "ביטול"), null)
                .setPositiveButton(t("Save", "שמור"), (window, which) -> {
                    List<String> result = new ArrayList<>();
                    for (String id : chosen) {
                        for (int i = 0; i < available.size(); i++) if (selected[i] && id.equals(available.get(i).id)) result.add(id);
                    }
                    for (int i = 0; i < available.size(); i++) {
                        if (selected[i] && !result.contains(available.get(i).id)) result.add(available.get(i).id);
                    }
                    if (result.size() > 4) toast(t("Choose up to four shortcuts.", "בחרו עד ארבעה קיצורים."));
                    else profile.setList("lucentControlApps", result);
                }).show();
        styleLucentDialog(dialog);
    }

    private List<String> quickTiles() {
        List<String> supported = new ArrayList<>();
        for (int i=0; i<QUICK_KEYS.length; i++) if (quickAvailable(i)) supported.add(QUICK_KEYS[i]);
        return ControlTiles.visible(profile.list("controlTiles"),profile.enabled("tileOrderCustom",false),
                profile.enabled("controlCatalog",false),supported);
    }

    private void saveControlTiles(List<String> order, List<String> wide) {
        try {
            List<String> large = new ArrayList<>(wide);
            large.retainAll(order);
            profile.importJson(new JSONObject(profile.json())
                    .put("controlTiles",new org.json.JSONArray(order))
                    .put("wideTiles",new org.json.JSONArray(large))
                    .put("tileOrderCustom",true).put("controlCatalog",true).toString());
            editControlTiles();
        } catch (org.json.JSONException invalid) { toast(t("Cannot save tiles","שמירת האריחים נכשלה")); }
    }

    private void editControlTiles() {
        List<String> order = quickTiles(), wide = profile.list("wideTiles");
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        labels.add(t("Preview Control Center","תצוגה מקדימה של מרכז הבקרה"));
        actions.add(this::showControlCenter);
        labels.add(t("Tile appearance","מראה האריחים"));
        actions.add(() -> menu(t("Tile appearance","מראה האריחים"),Arrays.asList(t("Glass","זכוכית"),
                t("Compact","קומפקטי"),t("Outline","מסגרת")),Arrays.asList(
                () -> setControlStyle("glass"),() -> setControlStyle("compact"),() -> setControlStyle("outline"))));
        List<String> options = new ArrayList<>(order);
        for (int i=0;i<QUICK_KEYS.length;i++) if (quickAvailable(i) && !options.contains(QUICK_KEYS[i])) options.add(QUICK_KEYS[i]);
        for (String key : options) {
            int pos = order.indexOf(key);
            labels.add((pos>=0 ? (pos+1)+"    " : "+    ")+quickLabel(key)
                    +(pos>=0 && wide.contains(key) ? t("  ·  Full width","  ·  רוחב מלא") : ""));
            actions.add(() -> {
                if (pos<0) { saveControlTiles(ControlTiles.reposition(order,key,order.size()),wide); return; }
                List<String> choices = new ArrayList<>();
                List<Runnable> changes = new ArrayList<>();
                if (pos>0) {
                    choices.add(t("Move up","הזזה למעלה"));
                    changes.add(() -> saveControlTiles(ControlTiles.reposition(order,key,pos-1),wide));
                }
                if (pos+1<order.size()) {
                    choices.add(t("Move down","הזזה למטה"));
                    changes.add(() -> saveControlTiles(ControlTiles.reposition(order,key,pos+1),wide));
                }
                choices.add(t("Choose position","בחירת מיקום"));
                changes.add(() -> {
                    List<String> rows=new ArrayList<>();
                    List<Runnable> moves=new ArrayList<>();
                    for (int i=0;i<order.size();i++) {
                        int target=i;
                        rows.add((i+1)+"    "+quickLabel(order.get(i))+(pos==i?"  ✓":""));
                        moves.add(() -> saveControlTiles(ControlTiles.reposition(order,key,target),wide));
                    }
                    menu(quickLabel(key),rows,moves);
                });
                choices.add(wide.contains(key)?t("Half width","חצי רוחב"):t("Full width","רוחב מלא"));
                changes.add(() -> { if (!wide.remove(key)) wide.add(key); saveControlTiles(order,wide); });
                choices.add(t("Remove","הסרה"));
                changes.add(() -> { order.remove(key); saveControlTiles(order,wide); });
                menu(quickLabel(key),choices,changes);
            });
        }
        menu(t("Control Center tiles","אריחי מרכז הבקרה"),labels,actions);
    }

    private void setControlStyle(String style) {
        profile.set("controlStyle",style);
        showControlCenter();
    }

    private void typographyStudio() {
        TypographyStudio.show(this, rtl(), lucentLight, accent(), profile, this::styleLucentDialog,
                () -> render(page,"settings:typography"));
    }

    private void homeAssistant() {
        if (phone != null) { managePhone(); return; }
        if (!safe() && !editingHome && phonePreview == null && !profile.readOnly())
            HomeAssistant.show(this, rtl(), healthWorker, this::styleLucentDialog);
    }

    private void serverHealth() {
        ServerHealth.show(this,rtl(),healthWorker,this::styleLucentDialog);
    }

    private void commands() {
        if (!isLucent() || safe() || editingHome || phonePreview != null) return;
        CommandPalette.show(this,rtl(),accent(),commandCatalog());
    }

    private List<CommandPalette.Item> commandCatalog() {
        List<CommandPalette.Item> catalog = new ArrayList<>();
        String home = t("Home","בית"), media = t("Media","מדיה"), style = t("Appearance","מראה");
        String tools = t("Tools","כלים"), spaces = t("Spaces","מרחבים");
        catalog.add(new CommandPalette.Item("profiles",home,t("Launcher profiles","פרופילים"),this::profilePicker));
        catalog.add(new CommandPalette.Item("control-center",tools,t("Control Center","מרכז הבקרה"),this::showControlCenter));
        catalog.add(new CommandPalette.Item("google-calendar",tools,t("Google Calendar","יומן Google"),()->openCalendar("home")));
        catalog.add(new CommandPalette.Item("jellyfin",media,"Jellyfin",()->jellyfin.configure(this::refreshMedia)));
        for (String name:folderNames()) catalog.add(new CommandPalette.Item("folder/"+name,t("Folders","תיקיות"),name,()->openFolder(name)));
        catalog.add(new CommandPalette.Item("editor",home,t("Edit Home","עריכת הבית"),this::beginHomeEdit));
        catalog.add(new CommandPalette.Item("spaces",home,spaces,this::spacePicker));
        catalog.add(new CommandPalette.Item("routines",home,t("Routines","שגרות"),this::showRoutines));
        catalog.add(new CommandPalette.Item("layouts",home,t("Saved layouts","פריסות שמורות"),this::browseLayouts));
        catalog.add(new CommandPalette.Item("switcher",home,t("App switcher","מעבר בין אפליקציות"),this::showAppSwitcher));
        catalog.add(new CommandPalette.Item("stage",media,t("Full-screen player","נגן במסך מלא"),this::musicStage));
        catalog.add(new CommandPalette.Item("ambient",media,t("Ambient display","תצוגת אווירה"),this::showAmbient));
        catalog.add(new CommandPalette.Item("notifications",home,t("Notification Center","מרכז התראות"),()->render("notifications",null)));
        catalog.add(new CommandPalette.Item("ambient-studio",style,t("Ambient Studio","סטודיו אווירה"),this::ambientStudio));
        catalog.add(new CommandPalette.Item("colors",style,t("Colors and focus","צבעים ומיקוד"),this::colors));
        catalog.add(new CommandPalette.Item("theme-hours",style,t("Daily theme schedule","תזמון ערכה יומית"),this::themeHours));
        catalog.add(new CommandPalette.Item("themes",style,t("Theme Studio","סטודיו ערכות עיצוב"),this::showThemeStudio));
        catalog.add(new CommandPalette.Item("albums",style,t("Photo library and favorites","ספריית תמונות ומועדפים"),this::gallery));
        catalog.add(new CommandPalette.Item("moving-wall",style,t("Video and album artwork","וידאו ועטיפות אלבומים"),this::motionWallpaperMenu));
        catalog.add(new CommandPalette.Item("wall",style,t("Wallpaper Studio","סטודיו טפטים"),this::showWallpaperStudio));
        catalog.add(new CommandPalette.Item("type",style,t("Typography Studio","סטודיו טיפוגרפיה"),this::typographyStudio));
        catalog.add(new CommandPalette.Item("sound",style,t("Sound Studio","סטודיו צלילים"),this::soundStudio));
        catalog.add(new CommandPalette.Item("phone",tools,t("Phone companion","חיבור טלפון"),this::managePhone));
        catalog.add(new CommandPalette.Item("extensions",tools,t("Extensions","הרחבות"),this::extensions));
        catalog.add(new CommandPalette.Item("gallery-backup",tools,t("Gallery backups","גיבוי גלריה"),this::galleryBackups));
        catalog.add(new CommandPalette.Item("profiles-backup",tools,t("Profile backups","גיבוי פרופיל"),this::profileBackups));
        catalog.add(new CommandPalette.Item("recovery",tools,t("Recovery Center","מרכז שחזור"),this::recoveryCenter));
        catalog.add(new CommandPalette.Item("ha",tools,"Home Assistant",this::homeAssistant));
        catalog.add(new CommandPalette.Item("server",tools,t("Local server status","מצב שרת מקומי"),this::serverHealth));
        catalog.add(new CommandPalette.Item("system",tools,t("Device information","מידע על המכשיר"),()->render("dashboard",null)));
        catalog.add(new CommandPalette.Item("settings",tools,t("Search settings","חיפוש בהגדרות"),this::searchSettings));
        LocalSpaces library = new LocalSpaces(this);
        if (phone == null) for (String name : library.names()) {
            int id = library.id(name);
            catalog.add(new CommandPalette.Item("space-"+id, spaces, (id == 0 ? t("Original Home","הבית המקורי") : name)
                    + (id == library.currentId() ? "   ✓" : ""), () -> {
                if (id != library.currentId() && library.select(id)) recreate();
            }));
        }
        for (App app : visibleApps()) catalog.add(new CommandPalette.Item("app-"+app.id,
                t("Apps","אפליקציות"),app.label,app.originalLabel+" "+app.id,()->launchApp(app)));
        if (routines.available()) for (RoutineEngine.Rule rule : routines.rules()) {
            catalog.add(new CommandPalette.Item("routine/" + rule.id, t("Routines","שגרות"), rule.name,
                    () -> RoutineEditor.openRule(this,rtl(),routines,routineHost,rule.id)));
        }
        if (phone == null) {
            HomeLayouts.Layout current = currentComposition();
            for (String key : HomeLayouts.MODULES) {
                String title = personalWidgetLabel(key);
                if (current != null && current.titles.containsKey(key)) title += " · " + current.titles.get(key);
                catalog.add(new CommandPalette.Item("widget/" + key, t("Widgets","רכיבים"), title, () -> {
                    beginHomeEdit();
                    if (!editingHome || homeDraft == null) return;
                    if (homeDraft.modules.contains(key)) editPersonalWidget(key);
                    else chooseWidgetFootprint(key);
                }));
            }
        }
        indexSettings((id,label,route) -> catalog.add(new CommandPalette.Item("setting/" + id,
                t("Settings","הגדרות"),label,route)));
        if (phone == null) addExtensionCommands(catalog);
        return catalog;
    }

    private void showControlCenter() {
        View origin = focusTargets.get("nav:quick");
        LinearLayout panel = vertical();
        panel.setLayoutDirection(rtl() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        panel.setPaddingRelative(dp(24), dp(22), dp(24), dp(22));
        boolean zenith = "zenith".equals(preset());
        panel.setBackground(isLucent() && !safe() ? lucentGlass(panel, 26, true) : shape(zenith ? 0xff252017 : 0xff121c2c, zenith ? 8 : 24));
        panel.addView(text(t("Control center", "מרכז הבקרה"), 27, WHITE, true));
        TextView connection = text(network(), 13, SUBTLE, false);
        connection.setPadding(0, dp(2), 0, dp(13));
        panel.addView(connection);
        ScrollView controlsScroll = new ScrollView(this);
        controlsScroll.addView(panel);
        AlertDialog dialog = new AlertDialog.Builder(this).setView(controlsScroll).create();
        View first = null;
        List<String> labels = new ArrayList<>();
        List<String> keys = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        for (String key : isLucent() && !safe() ? quickTiles() : Arrays.asList(QUICK_KEYS)) {
            int index=Arrays.asList(QUICK_KEYS).indexOf(key);
            if(index<0 || !quickAvailable(index))continue;
            labels.add(quickLabel(key));keys.add(key);actions.add(()->openQuick(index));
        }
        if ((!isLucent() || safe()) && apps.containsKey(AERIAL)) {
            labels.add("Aerial Views");
            keys.add("aerial");
            actions.add(() -> launchApp(apps.get(AERIAL)));
        }
        if (isLucent() && !safe()) {
            for (App app : namedApps(profile.list("lucentControlApps"), false)) {
                labels.add(app.label);
                keys.add("app");
                actions.add(() -> launchApp(app));
            }
        }
        labels.add(t("Appearance", "מראה"));
        keys.add("appearance");
        actions.add(() -> {
            if (isLucent() && !safe()) {
                lucentSettingsGroup = "appearance";
                render("settings", null);
            } else render("appearance", null);
        });
        boolean lucent = isLucent() && !safe();
        String tileStyle = profile.get("controlStyle","glass");
        int columns = lucent ? 2 : 3;
        if (lucent) {
            if (activeMedia()!=null) panel.addView(new PlayerPanel(true),new LinearLayout.LayoutParams(-1,-2));
            addLucentVolume(panel);
            TextView shortcuts = text(t("Quick actions", "פעולות מהירות"), 12, SUBTLE, true);
            shortcuts.setPaddingRelative(dp(5), dp(13), dp(5), dp(6));
            panel.addView(shortcuts);
        }
        LinearLayout line = null;
        for (int i = 0; i < labels.size(); i++) {
            boolean single = lucent && (i == labels.size() - 1 || profile.list("wideTiles").contains(keys.get(i))
                    || (i==0 && !profile.enabled("tileOrderCustom",false) && profile.list("wideTiles").isEmpty()));
            if (lucent ? single || line==null || line.getChildCount()>=2 : i % columns == 0) {
                line = horizontal();
                panel.addView(line, new LinearLayout.LayoutParams(-1, -2));
            }
            TextView button = text(labels.get(i), keys.get(i).equals("wifi") && lucent ? 17 : 15, WHITE, true);
            button.setGravity(Gravity.CENTER);
            button.setPaddingRelative(dp(9), 0, dp(9), 0);
            int choice = i;
            String id = "panel:" + i;
            focusable(button, id, zenith ? 0xff3b3223 : 0xff23334a, zenith ? 4 : 14, false, () -> {
                dialog.dismiss();
                actions.get(choice).run();
            });
            focusTargets.remove(id);
            if (lucent) {
                button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                button.setMaxLines(2);
                button.setEllipsize(TextUtils.TruncateAt.END);
                button.setBackground(controlTileStyle(tileStyle));
                int resource;
                switch (keys.get(i)) {
                    case "sensor": resource = android.R.drawable.ic_menu_compass; break;
                    case "server": resource = android.R.drawable.ic_menu_upload; break;
                    case "privacy": resource = android.R.drawable.ic_lock_lock; break;
            case "guest": resource = android.R.drawable.ic_menu_view; break;
            case "profiles": resource = android.R.drawable.ic_menu_myplaces; break;
                    case "themes": case "wallpapers": resource = android.R.drawable.ic_menu_gallery; break;
                    case "routines": resource = android.R.drawable.ic_menu_recent_history; break;
                    case "commands": resource = android.R.drawable.ic_menu_search; break;
                    case "editor": resource = android.R.drawable.ic_menu_edit; break;
                    case "spaces": resource = android.R.drawable.ic_menu_view; break;
                    case "phone": resource = android.R.drawable.ic_menu_share; break;
                    case "media": resource = android.R.drawable.ic_media_play; break;
                    case "wifi": resource = R.drawable.lucent_wifi; break;
                    case "audio": resource = android.R.drawable.ic_lock_silent_mode_off; break;
                    case "ambient": resource = android.R.drawable.ic_menu_gallery; break;
                    case "appearance": resource = R.drawable.lucent_nav_settings; break;
                    default: resource = R.drawable.lucent_nav_quick;
                }
                Drawable icon = getDrawable(resource).mutate();
                icon.setBounds(0, 0, dp(16), dp(16));
                icon.setTint(lucentTextColor(WHITE));
                button.setCompoundDrawablesRelative(icon, null, null, null);
                button.setCompoundDrawablePadding(dp(8));
            }
            LinearLayout.LayoutParams size = lucent ? new LinearLayout.LayoutParams(0, dp("compact".equals(tileStyle) ? 42 : single ? 48 : 52), 1)
                    : new LinearLayout.LayoutParams(dp(166), dp(58));
            size.setMargins(dp(3), dp(3), dp(3), dp(3));
            line.addView(button, size);
            if (single) line=null;
            if (first == null) first = button;
        }
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            dialog.getWindow().setLayout(dp(lucent ? 389 : 570), lucent ? dp(420) : -2);
            if (isLucent() && !safe()) {
                dialog.getWindow().setGravity(Gravity.TOP | Gravity.END);
                WindowManager.LayoutParams position = dialog.getWindow().getAttributes();
                position.x = dp(38);
                position.y = dp(63);
                position.dimAmount = .22f;
                dialog.getWindow().setAttributes(position);
            }
        }
        if (first != null) first.requestFocus();
        if (lucent) animateLucentOverlay(panel, origin);
    }

    private StateListDrawable controlTileStyle(String style) {
        if (!"outline".equals(style)) return lucentActionStyle();
        StateListDrawable states = new StateListDrawable();
        GradientDrawable focus = shape(lucentLight ? 0xffe8eff4 : 0xff344c60,12);
        focusStroke(focus,2,lucentLight ? 0xff345476 : 0xffc5e5ff);
        GradientDrawable idle = shape(lucentLight ? 0x32ffffff : 0x30101c26,12);
        idle.setStroke(dp(1),lucentLight ? 0x70345476 : 0x60c5e5ff);
        states.addState(new int[]{android.R.attr.state_focused},focus);
        states.addState(new int[]{},idle);
        return states;
    }

    private void addLucentVolume(LinearLayout panel) {
        android.media.AudioManager audio = getSystemService(android.media.AudioManager.class);
        if (audio == null || audio.isVolumeFixed()) return;
        int stream = android.media.AudioManager.STREAM_MUSIC;
        int min = audio.getStreamMinVolume(stream);
        int max = audio.getStreamMaxVolume(stream);
        if (max <= min) return;
        TextView label = text(t("Media volume", "עוצמת מדיה"), 13, WHITE, true);
        label.setPaddingRelative(dp(5), 0, dp(5), 0);
        LinearLayout levelHeader = horizontal();
        levelHeader.setGravity(Gravity.CENTER_VERTICAL);
        levelHeader.addView(label, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView percent = text(Math.round(100f * (audio.getStreamVolume(stream) - min) / (max - min)) + "%", 13, SUBTLE, true);
        levelHeader.addView(percent);
        panel.addView(levelHeader);
        android.widget.SeekBar volume = new android.widget.SeekBar(this);
        volume.setContentDescription(label.getText());
        volume.setThumbTintList(ColorStateList.valueOf(lucentLight ? 0xff3f657c : 0xffedf6fc));
        volume.setProgressTintList(ColorStateList.valueOf(lucentLight ? 0xff567f93 : 0xffb8d8e6));
        volume.setProgressBackgroundTintList(ColorStateList.valueOf(lucentLight ? 0xffa4b4bd : 0xff586976));
        GradientDrawable track = shape(lucentLight ? 0xffc0cfd7 : 0xff394957, 12);
        GradientDrawable fill = shape(lucentLight ? 0xff456e83 : 0xffb7d6e5, 12);
        android.graphics.drawable.ClipDrawable clipped = new android.graphics.drawable.ClipDrawable(
                fill, Gravity.START, android.graphics.drawable.ClipDrawable.HORIZONTAL);
        android.graphics.drawable.LayerDrawable capsule = new android.graphics.drawable.LayerDrawable(
                new Drawable[]{track, clipped});
        capsule.setId(0, android.R.id.background);
        capsule.setId(1, android.R.id.progress);
        volume.setProgressDrawable(capsule);
        GradientDrawable thumb = shape(lucentLight ? 0xfff6fafc : 0xfff0f8ff, 10);
        thumb.setSize(dp(18), dp(18));
        thumb.setStroke(dp(1), lucentLight ? 0xff486576 : 0xff7fa2b5);
        volume.setThumb(thumb);
        volume.setMax(max - min);
        volume.setProgress(audio.getStreamVolume(stream) - min);
        volume.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar bar, int value, boolean fromUser) {
                if (!fromUser) return;
                try {
                    audio.setStreamVolume(stream, min + value, 0);
                    percent.setText(Math.round(100f * value / (max - min)) + "%");
                } catch (SecurityException restricted) {
                    bar.setProgress(audio.getStreamVolume(stream) - min);
                }
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar bar) {}
            @Override public void onStopTrackingTouch(android.widget.SeekBar bar) {}
        });
        panel.addView(volume, new LinearLayout.LayoutParams(-1, dp(43)));
    }

    private String quickLabel(String key) {
        switch (key) {
            case "phone": return t("Phone companion","חיבור טלפון");
            case "media": return t("Now Playing","מתנגן עכשיו");
            case "spaces": return t("Spaces","מרחבים");
            case "routines": return t("Routines","שגרות");
            case "extensions": return t("Extensions","הרחבות");
            case "commands": return t("Command palette","לוח פקודות");
            case "stage": return t("Full-screen player","נגן במסך מלא");
            case "privacy": return t("Privacy mode","מצב פרטיות");
            case "guest": return t("Guest mode","מצב אורח");
            case "profiles": return t("Profiles","פרופילים");
            case "themes": return t("Theme Studio","סטודיו ערכות עיצוב");
            case "dashboard": return t("Device information","מידע על המכשיר");
            case "server": return t("Server status","מצב שרת");
            case "sensor": return "Home Assistant";
            case "recovery": return t("Recovery Center","מרכז שחזור");
            case "editor": return t("Edit Home","עריכת הבית");
            case "wallpapers": return t("Wallpaper Studio","סטודיו טפטים");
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
        if (index<0 || index>=QUICK_KEYS.length) return false;
        if (index>=QUICK_ACTIONS.length) return isLucent() && !safe();
        String action = QUICK_ACTIONS[index];
        if (action == null || Settings.ACTION_SETTINGS.equals(action)) return true;
        return new Intent(action).resolveActivity(getPackageManager()) != null;
    }

    private void openQuick(int index) {
        if (!quickAvailable(index)) return;
        switch (QUICK_KEYS[index]) {
            case "phone": managePhone(); break;
            case "media": render("playing",null); break;
            case "spaces": spacePicker(); break;
            case "routines": showRoutines(); break;
            case "extensions": extensions(); break;
            case "commands": commands(); break;
            case "stage": musicStage(); break;
            case "privacy":
            case "guest":
                if (phone!=null) managePhone();
                else if (!editingHome && layoutPreview==null && previewPreset==null)
                    profileShield.enter("guest".equals(QUICK_KEYS[index]));
                break;
            case "profiles": profilePicker(); break;
            case "themes": showThemeStudio(); break;
            case "dashboard": render("dashboard",null); break;
            case "server": serverHealth(); break;
            case "sensor": homeAssistant(); break;
            case "recovery": recoveryCenter(); break;
            case "editor": beginHomeEdit(); break;
            case "wallpapers": showWallpaperStudio(); break;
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
        title.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        title.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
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
        if(settingIndex!=null){settingIndex.accept(label,id);return;}
        TextView button = text(label, 15, WHITE, true);
        button.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        button.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        button.setPaddingRelative(dp(15), dp(9), dp(12), dp(9));
        focusable(button, id, 0xff192539, 11, false, command);
        if (isLucent() && !safe()) button.setBackground(lucentActionStyle());
        int width = Math.min(getResources().getConfiguration().screenWidthDp - 76, 445);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(dp(Math.max(1, width)), -2);
        layout.topMargin = dp(8);
        body.addView(button, layout);
    }


    private void renderLucentSettings() {
        boolean compact = getResources().getConfiguration().screenWidthDp < 710;
        LinearLayout shell = compact ? vertical() : horizontal();
        shell.setClipChildren(false);
        body.addView(shell, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout rail = compact ? horizontal() : vertical();
        rail.setPadding(dp(10), dp(11), dp(10), dp(11));
        rail.setBackground(lucentGlass(rail, 24, true));
        LinearLayout.LayoutParams railSize = new LinearLayout.LayoutParams(compact ? -1 : dp(215), -2);
        if (compact) railSize.bottomMargin = dp(13);
        else railSize.setMarginEnd(dp(19));
        shell.addView(rail, railSize);

        String[] labels = {t("Appearance", "מראה"), t("Home", "בית"), "Jellyfin", t("System", "מערכת")};
        String[] ids = {"appearance", "home", "jellyfin", "system"};
        LinearLayout content = vertical();
        content.setPadding(dp(23), dp(18), dp(23), dp(21));
        content.setBackground(lucentGlass(content, 25, true));
        shell.addView(content, new LinearLayout.LayoutParams(compact ? -1 : 0, -2, compact ? 0 : 1));
        for (int i = 0; i < ids.length; i++) {
            String group = ids[i];
            TextView tab = text(labels[i], 15, WHITE, true);
            tab.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            tab.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            tab.setPaddingRelative(dp(13), 0, dp(9), 0);
            String id = "first:lucent-settings-" + group;
            focusable(tab, id, 0xff253954, 15, false, () -> {
                if (!group.equals(lucentSettingsGroup)) {
                    lucentSettingsGroup = group;
                    render("settings", id);
                } else if (content.getChildCount() > 2) {
                    content.getChildAt(2).requestFocus();
                }
            });
            StateListDrawable material = new StateListDrawable();
            GradientDrawable tabFocus = shape(lucentLight ? 0xffdce8ee : 0xff394f60, 15);
            focusStroke(tabFocus,1,lucentLight ? 0xff5f7b8b : 0xffadbed0);
            material.addState(new int[]{android.R.attr.state_focused}, tabFocus);
            material.addState(new int[]{}, shape(group.equals(lucentSettingsGroup) ? lucentLight ? 0x754a7186 : 0x6246748c : Color.TRANSPARENT, 15));
            tab.setBackground(material);
            int[] sectionIcons = {R.drawable.lucent_nav_search, R.drawable.lucent_nav_home,
                    R.drawable.lucent_nav_quick, R.drawable.lucent_nav_settings};
            Drawable icon = getDrawable(sectionIcons[i]).mutate();
            icon.setBounds(0, 0, dp(15), dp(15));
            icon.setTint(lucentTextColor(WHITE));
            if (!compact) {
                tab.setCompoundDrawablesRelative(icon, null, null, null);
                tab.setCompoundDrawablePadding(dp(10));
            }
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(compact ? 0 : -1, dp(43), compact ? 1 : 0);
            if (compact) size.setMarginEnd(dp(3));
            else size.bottomMargin = dp(5);
            rail.addView(tab, size);
        }
        LinearLayout parent = body;
        body = content;
        int index = Arrays.asList(ids).indexOf(lucentSettingsGroup);
        body.addView(text(labels[Math.max(0, index)], 24, WHITE, true));
        String copy;
        switch (lucentSettingsGroup) {
            case "home":
                copy = t("Choose what appears on your Home screen.", "בחרו מה יוצג במסך הבית.");
                break;
            case "jellyfin":
                copy = jellyfin.configured() ? t("Server connected", "השרת מחובר") : t("No server connected", "אין שרת מחובר");
                break;
            case "system":
                copy = t("Updates, backups and recovery.", "עדכונים, גיבוי ושחזור.");
                break;
            default:
                copy = t("Adjust the wallpaper and glass.", "התאימו את הטפט ואת מראה הזכוכית.");
        }
        TextView description = text(copy, 13, SUBTLE, false);
        description.setPaddingRelative(0, dp(3), 0, dp(10));
        body.addView(description);
        action(t("Search settings","חיפוש בהגדרות"),"settings:find",this::searchSettings);
        settingsRows(lucentSettingsGroup);
        for (int i = 2; i < body.getChildCount(); i++) {
            View control = body.getChildAt(i);
            ViewGroup.LayoutParams sizing = control.getLayoutParams();
            if (sizing.width > 0) sizing.width = ViewGroup.LayoutParams.MATCH_PARENT;
        }
        body = parent;
    }


    private java.util.function.BiConsumer<String,String> settingIndex;
    private boolean advancedSettings;

    private interface SettingResult { void add(String key, String label, Runnable route); }

    private void indexSettings(SettingResult result) {
        try {
            for (String group : new String[]{"appearance","home","system","jellyfin"}) {
                settingIndex = (label,id) -> result.add(group + "/" + id, label, () -> {
                    lucentSettingsGroup = group;
                    if ("system".equals(group)) advancedSettings = true;
                    render("settings",id);
                });
                settingsRows(group);
            }
        } finally { settingIndex = null; }
    }

    private void searchSettings() {
        String title = t("Search settings","חיפוש בהגדרות");
        textPrompt(title,"",48,query -> {
            List<String> results = new ArrayList<>();
            List<Runnable> routes = new ArrayList<>();
            String[] words = CommandSearch.fold(query).split(" ");
            indexSettings((id,label,route) -> {
                if (!CommandSearch.matches(CommandSearch.fold(label),words)) return;
                results.add(label);
                routes.add(route);
            });
            if (results.isEmpty()) toast(t("No matching settings","לא נמצאו הגדרות מתאימות"));
            else menu(title,results,routes);
        });
    }

    private void settingsRows(String section){
        switch (section) {
            case "home":
                action(t("Phone companion", "חיבור טלפון"), "settings:phone", this::managePhone);
                action(t("Command palette","לוח פקודות"), "settings:commands", this::commands);
                action(t("Routines", "שגרות"), "settings:routines", this::showRoutines);
                action(t("Spaces", "מרחבים"), "settings:spaces", this::spacePicker);
                action(t("Launcher profiles", "פרופילים"), "settings:profiles", this::profilePicker);
                action(t("Edit Home visually", "עריכה חזותית של הבית"), "settings:edit-home", this::beginHomeEdit);
                action(t("Saved Home layouts", "פריסות בית שמורות"), "settings:saved-home", this::showSavedCompositions);
                action(t("Home by time of day", "בית לפי שעות היום"), "settings:schedule-home", this::chooseEveningLayout);
                toggle("lucent:clock", "clock", t("Clock on Home", "שעון במסך הבית"), true);
                if (profile.enabled("clock", true)) {
                    choices("lucent:clock-format", "clockStyle", t("Clock format", "פורמט שעון"), "device",
                            new String[]{"device", "12", "24"}, new String[]{t("Device setting", "הגדרת המכשיר"), "12-hour", "24-hour"});
                }
                action(t("Google Calendar", "יומן Google"), "settings:calendar", () -> openCalendar("settings"));
                toggle("lucent:greeting","lucentGreeting",t("Greeting instead of logo","ברכה במקום הסמל"),false);
                toggle("lucent:brand", "lucentBrand", t("Nocturne branding", "מיתוג Nocturne"), false);
                choices("lucent:dock-width", "lucentDockWidth", t("Dock style", "סגנון סרגל האפליקציות"), "full",
                        new String[]{"full", "compact", "frameless", "square", "adaptive"},
                        new String[]{t("Full width", "רוחב מלא"), t("Compact", "קומפקטי"), t("Frameless", "ללא מסגרת"),
                                t("Square icons", "סמלים מרובעים"), t("Adaptive width", "רוחב מותאם")});
                if (profile.enabled("clock", true)) {
                    toggle("lucent:clock-frame", "lucentClockFrame", t("Glass clock frame", "מסגרת זכוכית לשעון"), false);
                }
                action(t("App folders", "תיקיות אפליקציות"), "settings:categories", () -> render("categories", null));
                action(t("App switcher", "מעבר בין אפליקציות"), "settings:switcher", this::showAppSwitcher);
                action(t("Now Playing", "מתנגן עכשיו"), "settings:playing", () -> render("playing", null));
                toggle("lucent:island", "lucentIsland", t("Home media and notification capsule", "מדיה והתראות בראש מסך הבית"), false);
                if (profile.enabled("lucentIsland",false))
                    toggle("lucent:island-privacy","lucentIslandPrivacy",t("Hide capsule details","הסתרת פרטים בראש המסך"),false);
                action(t("Notifications", "התראות"), "settings:notifications", () -> render("notifications", null));
                action(t("Control Center tiles","אריחי מרכז הבקרה"), "settings:tiles",this::editControlTiles);
                action(t("Control Center shortcuts", "קיצורי מרכז הבקרה"), "settings:control-shortcuts", this::chooseControlShortcuts);
                toggle("lucent:suggestions", "lucentSuggestions", t("Local app suggestions", "הצעות מקומיות לאפליקציות"), false);
                if (suggestionsEnabled()) toggle("lucent:smartDock","smartDock",
                        t("Smart Dock · fill free slots", "מעגן חכם · מילוי מקומות פנויים"),false);
                if (suggestionsEnabled()) action(t("Why these apps?", "למה האפליקציות האלה?"),
                        "settings:why-suggestions", this::explainSuggestions);
                action(t("Reset suggestion history", "איפוס היסטוריית ההצעות"), "settings:reset-suggestions", () -> {
                    AlertDialog dialog = new AlertDialog.Builder(this).setTitle(t("Reset local launch counts?", "לאפס ספירות הפעלה מקומיות?"))
                            .setNegativeButton(t("Cancel", "ביטול"), null).setPositiveButton(t("Reset", "איפוס"),
                                    (window, which) -> recommendations.reset()).show();
                    styleLucentDialog(dialog);
                });
                action(t("Ambient Studio","סטודיו אווירה"),"lucent:ambient-style",this::ambientStudio);
                action(t("Slideshow settings","הגדרות מצגת"),"lucent:ambient-photos",()->AmbientSlideshow.configure(this,profile,usesHebrew(),this::styleLucentDialog));
                action(t("Hidden apps", "אפליקציות מוסתרות"), "layout:hidden", this::unhidePicker);
                action(t("Home layout", "פריסת הבית"), "settings:layout", this::chooseHomeLayout);
                break;
            case "jellyfin":
                toggle("lucent:resume", "lucentMedia", t("Continue Watching on Home", "המשך צפייה במסך הבית"), false);
                action(t("Manage Jellyfin connection", "ניהול החיבור ל־Jellyfin"), "settings:jellyfin", () -> jellyfin.configure(this::refreshMedia));
                break;
            case "system":
                action("Home Assistant", "settings:ha", this::homeAssistant);
                action(t("Local server status","מצב שרת מקומי"), "settings:health", this::serverHealth);
                action(t("Extensions", "הרחבות"), "settings:extensions", this::extensions);
                action(t("Recovery Center", "מרכז שחזור"), "settings:recovery", this::recoveryCenter);
                action(t("Updates", "עדכונים"), "settings:updates", updates::show);
                action(t("Backup and restore", "גיבוי ושחזור"), "settings:transfer", () -> render("transfer", null));
                action(advancedSettings?t("Hide advanced settings","הסתרת הגדרות מתקדמות"):t("Advanced settings","הגדרות מתקדמות"),
                        "settings:advanced",()->{advancedSettings=!advancedSettings;render("settings","settings:advanced");});
                if(!advancedSettings && settingIndex==null)break;
                action(t("Home app and Projectivy", "מסך הבית ו־Projectivy"), "settings:launcher", () -> render("launcher", null));
                action(t("Performance", "ביצועים"), "settings:dashboard", () -> render("dashboard", null));
                action(t("Troubleshooting and safe mode", "פתרון בעיות ומצב בטוח"), "settings:troubleshoot", () -> render("troubleshoot", null));
                break;
            default:
                String wallpaper = isLucent() && !safe() ? effectiveLucentWallpaper() : profile.get("wallpaper", "aurora");
                String caption = WallpaperCycle.photo(wallpaper)!=null ? t("Photo library","ספריית תמונות") : "solid".equals(wallpaper) ? t("Solid", "אחיד")
                        : "local".equals(wallpaper) && localWallpaper != null ? t("Local image", "תמונה מקומית")
                        : "obsidian".equals(wallpaper) ? t("Obsidian", "אובסידיאן")
                        : "tideline".equals(wallpaper) ? t("Tideline", "קו גאות")
                        : "porcelain".equals(wallpaper) ? t("Porcelain", "חרסינה")
                        : "dusk".equals(wallpaper) ? t("Stillwater at dusk", "אגם בדמדומים") : t("Stillwater", "אגם שקט");
                action(t("Wallpaper", "טפט") + "  ·  " + caption, "lucent:wallpaper", this::showLucentWallpaperMenu);
                choices("lucent:appearance-mode", "lucentAppearance", t("Appearance mode", "מצב מראה"), "auto",
                        new String[]{"auto", "light", "dark"}, new String[]{t("Automatic", "אוטומטי"), t("Light", "בהיר"), t("Dark", "כהה")});
                choices("lucent:reflection", "lucentReflection", t("Reflections", "השתקפויות"), "normal",
                        new String[]{"normal", "soft"}, new String[]{t("Standard", "רגיל"), t("Soft", "רך")});
                choices("lucent:glass", "lucentQuality", t("Glass quality", "איכות זכוכית"), "balanced",
                        new String[]{"efficient", "balanced", "ultra"},
                        new String[]{t("Efficient", "חסכונית"), t("Balanced", "מאוזנת"), t("Ultra", "גבוהה")});
                addDimmingControl();
                action(t("Theme Studio", "סטודיו ערכות עיצוב"), "settings:themes", this::showThemeStudio);
                action(t("Photo library and favorites","ספריית תמונות ומועדפים"),"settings:photos",this::gallery);
                action(t("App icons and banners","סמלי יישומים וכרזות"),"settings:art-pack",this::appDesign);
                action(t("Wallpaper Studio", "סטודיו טפטים"), "settings:wall-studio", this::showWallpaperStudio);
                action(t("Video and album artwork","וידאו ועטיפות אלבומים"),"settings:wall-motion",this::motionWallpaperMenu);
                toggle("lucent:reduce", "reduceMotion", t("Reduce motion", "הפחתת תנועה"), false);
                toggle("lucent:motion", "focus", t("Focus animations", "הנפשה במיקוד"), true);
                action(t("Typography Studio","סטודיו טיפוגרפיה"), "settings:typography", this::typographyStudio);
                action(t("Sound Studio","סטודיו צלילים"), "lucent:sound", this::soundStudio);
                choices("lucent:live","liveLight",t("Live wallpaper lighting","תאורה חיה לטפט"),"off",
                        new String[]{"off","drift","dawn","moonlight"},
                        new String[]{t("Off","כבוי"),t("Drift","זרימה"),t("Dawn","שחר"),t("Moonlight","אור ירח")});
                choices("lucent:rotation","lucentRotation",t("Rotate built-in wallpapers","החלפת טפטים מובנים"),"off",
                        new String[]{"off","hour","day"},new String[]{t("Off","כבוי"),t("Hourly","כל שעה"),t("Daily","כל יום")});
                toggle("lucent:night-wallpaper", "lucentNightWallpaper",t("Obsidian at night","אובסידיאן בלילה"),false);
                action(t("Night hours","שעות הלילה")+"  ·  "+profile.get("wallNightFrom","22:00")+"–"+profile.get("wallNightUntil","07:00"),
                        "settings:night-hours",this::wallpaperHours);
                toggle("lucent:depth", "lucentDepth", t("Wallpaper depth", "עומק טפט"), false);
                choices("lucent:language", "language", t("Language", "שפה"), "device",
                        new String[]{"device", "en", "he"}, new String[]{t("Device language", "שפת המכשיר"), "English", "עברית"});
        }
    }

    private void renderSettings() {
        if (isLucent() && !safe()) {
            heading(t("Settings", "הגדרות"), "");
            renderLucentSettings();
            return;
        }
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
        if (button instanceof TextView) {
            int[] icons = {android.R.drawable.ic_menu_gallery, android.R.drawable.ic_menu_sort_by_size,
                    android.R.drawable.ic_menu_agenda, android.R.drawable.ic_media_play,
                    android.R.drawable.ic_menu_compass, android.R.drawable.ic_menu_info_details,
                    android.R.drawable.ic_menu_save, android.R.drawable.ic_popup_sync,
                    android.R.drawable.ic_menu_help};
            int position = Math.max(0, body.getChildCount() - 1);
            Drawable icon = getDrawable(icons[Math.min(position, icons.length - 1)]).mutate();
            icon.setTint(accent());
            icon.setBounds(0, 0, dp(18), dp(18));
            TextView tile = (TextView) button;
            tile.setCompoundDrawablesRelative(icon, null, null, null);
            tile.setCompoundDrawablePadding(dp(12));
        }
        View.OnFocusChangeListener original = button.getOnFocusChangeListener();
        button.setOnFocusChangeListener((view, focused) -> {
            original.onFocusChange(view, focused);
            if (focused) {
                detailTitle.setText(label);
                detailCopy.setText(info);
            }
        });
    }

    private void chooseHomeLayout() {
        String[] values = {"lucent", "zenith", "eclipse", "cinematic", "minimal", "classic", "media"};
        String[] labels = {t("Lucent · Glass dock and inline apps", "לוסנט · סרגל זכוכית ואפליקציות בבית"), t("Zenith · Vertical app rail", "זנית · סרגל אפליקציות אנכי"),
                t("Eclipse · App dock and ambient lighting", "אקליפס · אפליקציות ותאורת אווירה"),
                t("Cinematic · Artwork and app shelves", "קולנועי · רקע ומדפים"),
                t("Minimal · Clock and favorite apps", "מינימלי · שעון ומועדפים"),
                t("Classic · Application grid", "קלאסי · רשת אפליקציות"),
                t("Media · Jellyfin shelves first", "מדיה · מדפי Jellyfin בראש")};
        new AlertDialog.Builder(this).setTitle(t("Home layout", "פריסת הבית"))
                .setItems(labels, (dialog, position) -> {
                    previewPreset = values[position];
                    search = "";
                    render("home", "first:preview-apply");
                }).setNegativeButton(t("Cancel", "ביטול"), null).show();

    }

    private void renderAppearance() {
        heading(t("Appearance & motion", "מראה ותנועה"), "");
        LinearLayout original = body;
        if (getResources().getConfiguration().screenWidthDp >= 790) {
            LinearLayout split = horizontal();
            original.addView(split);
            body = vertical();
            split.addView(body);
            FrameLayout preview = new FrameLayout(this);
            preview.setClipToOutline(true);
            preview.setBackground(shape(0xff142136, 23));
            if (!lowEffects() && !"solid".equals(profile.get("wallpaper", "aurora"))) {
                preview.addView(new Aurora(this, profile.get("wallpaper", "aurora")),
                        new FrameLayout.LayoutParams(-1, -1));
            }
            LinearLayout sample = vertical();
            sample.setGravity(Gravity.BOTTOM);
            sample.setPaddingRelative(dp(20), dp(16), dp(20), dp(20));
            sample.addView(text(t("Appearance preview", "תצוגת מראה מקדימה"), 21, WHITE, true));
            TextView card = text(t("Focused app", "אפליקציה מסומנת"), 13, WHITE, true);
            card.setGravity(Gravity.CENTER);
            GradientDrawable highlight = shape(blend(0xff172335, accent(), .19f), 11);
            focusStroke(highlight,2,accent());
            card.setBackground(highlight);
            LinearLayout.LayoutParams cardSize = new LinearLayout.LayoutParams(dp(130), dp(55));
            cardSize.topMargin = dp(12);
            sample.addView(card, cardSize);
            preview.addView(sample, new FrameLayout.LayoutParams(-1, -1));
            LinearLayout.LayoutParams previewSize = new LinearLayout.LayoutParams(0, dp(201), 1);
            previewSize.setMarginStart(dp(23));
            previewSize.topMargin = dp(8);
            split.addView(preview, previewSize);
        }
        action(t("Preview a Home layout", "תצוגה מקדימה של סגנון מסך הבית"), "appearance:preset", this::chooseHomeLayout);
        choices("appearance:appShape", "appShape", t("App tiles", "כרטיסי אפליקציות"), "landscape",
                new String[]{"landscape", "square"},
                new String[]{t("Landscape", "לרוחב"), t("Square", "ריבועי")});
        choices("appearance:mediaShape", "mediaShape", t("Movie and show artwork", "תמונות סרטים וסדרות"), "landscape",
                new String[]{"landscape", "portrait"},
                new String[]{t("Landscape", "לרוחב"), t("Poster", "כרזה")});
        toggle("appearance:dynamic", "dynamicArtwork", t("Focus-driven backgrounds", "רקעים לפי הפריט המסומן"), true);
        addDimmingControl();
        choices("appearance:lucent-quality", "lucentQuality", t("Lucent glass quality", "איכות זכוכית בלוסנט"), "balanced",
                new String[]{"efficient", "balanced", "ultra"},
                new String[]{t("Efficient", "חסכונית"), t("Balanced", "מאוזנת"), t("Ultra", "גבוהה")});
        choices("appearance:profile", "motionProfile", t("Motion profile", "פרופיל תנועה"), "balanced",
                new String[]{"performance", "balanced", "cinematic"},
                new String[]{t("Performance", "ביצועים"), t("Balanced", "מאוזן"), t("Cinematic", "קולנועי")});
        choices("first:theme", "theme", t("Accent color", "צבע ראשי"), "ice",
                new String[]{"ice", "violet", "mint", "amber"},
                new String[]{t("Glacier", "קרחון"), t("Iris", "אירוס"), t("Mint", "מנטה"), t("Amber", "ענבר")});
        choices("appearance:wallpaper", "wallpaper", t("Wallpaper", "טפט"), "aurora",
                new String[]{"aurora", "dusk", "solid", "local"}, new String[]{t("Aurora", "זוהר"),
                        t("Dusk", "דמדומים"), t("Solid", "אחיד"), t("Local image", "תמונה מקומית")});
        action(t("Refresh local artwork", "רענון תמונות מקומיות"), "appearance:local", () -> {
            localWallpaper = null;
            localWallpaperRequested = false;
            scanApps();
            toast(t("Local artwork reloaded. Home shows the selected wallpaper.",
                    "התמונות המקומיות רועננו. הטפט יופיע במסך הבית."));
        });
        choices("appearance:language", "language", t("Language", "שפה"), "device",
                new String[]{"device", "en", "he"}, new String[]{t("Device language", "שפת המכשיר"), "English", "עברית"});
        choices("appearance:density", "density", t("Row spacing", "מרווח בין שורות"), "spacious",
                new String[]{"spacious", "compact"}, new String[]{t("Spacious", "מרווח"), t("Compact", "צפוף")});
        choices("appearance:cards", "cards", t("Card size", "גודל כרטיס"), "normal",
                new String[]{"compact", "normal", "large"}, new String[]{t("Compact", "קומפקטי"), t("Normal", "רגיל"), t("Large", "גדול")});
        choices("appearance:icons", "icons", t("App icon size", "גודל סמל אפליקציה"), "normal",
                new String[]{"small", "normal", "large"}, new String[]{t("Small", "קטן"), t("Normal", "רגיל"), t("Large", "גדול")});
        toggle("appearance:focus", "focus", t("Focus scaling", "הגדלה במיקוד"), true);
        toggle("appearance:reduce", "reduceMotion", t("Reduce motion", "הפחתת תנועה"), false);
        choices("appearance:motion", "motion", t("Animation speed", "מהירות הנפשה"), "standard",
                new String[]{"fast", "standard", "slow"}, new String[]{t("Fast", "מהיר"), t("Standard", "רגיל"), t("Slow", "איטי")});
        toggle("appearance:performance", "performance", t("Reduce effects", "הפחתת אפקטים"), false);
        toggle("appearance:clock", "clock", t("Hero clock", "שעון במסך הבית"), true);
        choices("appearance:clockStyle", "clockStyle", t("Clock format", "פורמט שעון"), "device",
                new String[]{"device", "12", "24"}, new String[]{t("Device setting", "הגדרת המכשיר"), t("12-hour", "12 שעות"), t("24-hour", "24 שעות")});
        choices("appearance:date", "date", t("Date format", "פורמט תאריך"), "long",
                new String[]{"long", "short", "numeric"},
                new String[]{t("Weekday and month", "יום בשבוע וחודש"), t("Month and day", "חודש ויום"), t("Numeric", "מספרי")});
        body = original;
    }

    private void renderLayout() {
        heading(t("Home layout", "פריסת הבית"), t("Choose which rows appear and put them in order.", "אפשר לבחור שורות ולשנות את הסדר שלהן."));
        action(t("Order and visibility", "סדר ותצוגה"), "first:rows", this::rowPicker);
        action(t("Module sizes", "גודל רכיבים"), "layout:module-sizes", this::showModuleSizes);
        toggle("layout:lucent-media", "lucentMedia", t("Continue Watching in Lucent", "המשך צפייה בלוסנט"), false);
        toggle("layout:eclipse-media", "eclipseMedia", t("Jellyfin shelves in Eclipse", "מדפי Jellyfin באקליפס"), false);
        toggle("layout:module-network", "module.network", t("Network module", "רכיב רשת"), false);
        toggle("layout:module-performance", "module.performance", t("Performance module", "רכיב ביצועים"), false);
        toggle("layout:module-ambient", "module.ambient", t("Ambient preview module", "רכיב תצוגת אווירה"), false);
        action(t("Hidden apps", "אפליקציות מוסתרות"), "layout:hidden", this::unhidePicker);
        action(t("Hero shortcuts", "קיצורים במסך הבית"), "layout:shortcuts", this::shortcutPicker);
        toggle("layout:hero", "hero", t("Hero panel", "לוח ראשי"), true);
        toggle("layout:status", "status", t("Network status in header", "מצב הרשת בכותרת"), true);
        choices("layout:idle", "ambient", t("Ambient display while Nocturne is open", "תצוגת אווירה כש-Nocturne פתוח"), "off",
                new String[]{"off", "5", "15", "30"},
                new String[]{t("Off", "כבוי"), t("5 minutes", "5 דקות"), t("15 minutes", "15 דקות"), t("30 minutes", "30 דקות")});
    }

    private void showModuleSizes() {
        List<String> names = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        for (String row : rows()) {
            names.add(rowTitle(row));
            actions.add(() -> menu(rowTitle(row),
                    Arrays.asList(t("Compact", "קומפקטי"), t("Standard", "רגיל"), t("Large", "גדול")),
                    Arrays.asList(() -> profile.set("moduleSize." + row, "compact"),
                            () -> profile.set("moduleSize." + row, "standard"),
                            () -> profile.set("moduleSize." + row, "large"))));
        }
        menu(t("Module sizes", "גודל רכיבים"), names, actions);
    }

    private void renderCategories() {
        boolean lucent = isLucent() && !safe();
        heading(lucent ? t("App folders", "תיקיות אפליקציות") : t("App categories", "קטגוריות אפליקציות"),
                t("Hold Select on an app to assign folders or change its classification.",
                        "לחיצה ארוכה על אפליקציה לשיוך לתיקיות או לשינוי הסיווג שלה."));
        if (lucent) {
            action(t("Review automatic organization", "תצוגת סידור אוטומטי"), "categories:suggest", this::previewSuggestedFolders);
            toggle("categories:auto", "lucentAutoFolder", t("Group recognized new apps", "מיון אפליקציות חדשות מוכרות"), false);
            if (canUndoOrganization(false)) action(t("Undo last organization", "ביטול הסידור האחרון"),
                    "categories:undo", () -> undoFolderChanges(false));
            if (canUndoOrganization(true)) action(t("Undo last new-app grouping", "ביטול מיון האפליקציות החדשות האחרון"),
                    "categories:auto-undo", () -> undoFolderChanges(true));
        }
        action(t("Create a folder", "יצירת תיקייה"), "first:add", () -> textPrompt(t("Folder name", "שם התיקייה"),
                "", 36, name -> {
                    if (editFolders(state -> state.create(name))) {
                        render("categories", "category:" + name);
                        chooseFolderApps(name);
                    }
                }));
        for (String name : folderNames()) {
            if (!lucent) { action(name, "category:" + name, () -> manageCategory(name)); continue; }
            LinearLayout entry = horizontal();
            entry.setGravity(Gravity.CENTER_VERTICAL);
            entry.setPaddingRelative(dp(9), dp(7), dp(14), dp(7));
            entry.addView(folderPreview(name), new LinearLayout.LayoutParams(dp(91), dp(51)));
            LinearLayout copy = vertical();
            copy.setPaddingRelative(dp(16), 0, 0, 0);
            TextView title = text(name, 17, WHITE, true);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            copy.addView(title);
            boolean automatic = !profile.folderDetail(name, "owner").isEmpty();
            String description = automatic ? t("Automatic", "אוטומטי") : t("Manual", "ידני");
            if (!profile.folderDetail(name,"smart").isEmpty()) description=t("Smart","חכמה");
            if ("yes".equals(profile.folderDetail(name,"pinned"))) description="★  "+description;
            String parent=folderTree().parentOf(name);
            if (!parent.isEmpty()) description=parent+"  /  "+description;
            copy.addView(text(description + "  ·  " + namedApps(folderMembers(name), false).size()
                    + " " + t("apps", "אפליקציות"), 13, SUBTLE, false));
            entry.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
            focusable(entry, "category:" + name, 0xff1e3040, 14, false, () -> manageCategory(name));
            entry.setBackground(lucentActionStyle());
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, -2);
            size.topMargin = dp(9);
            body.addView(entry, size);
        }
    }

    private void chooseFolderApps(String name) {
        List<App> current = new ArrayList<>(apps.values());
        List<String> original = profile.categoryApps(name);
        String[] labels = new String[current.size()];
        boolean[] checked = new boolean[current.size()];
        for (int index = 0; index < current.size(); index++) {
            labels[index] = current.get(index).label;
            checked[index] = original.contains(current.get(index).id);
        }
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(name)
                .setMultiChoiceItems(labels, checked, (window, index, enabled) -> checked[index] = enabled)
                .setNegativeButton(t("Cancel", "ביטול"), null)
                .setPositiveButton(t("OK", "אישור"), (window, selection) -> {
                    if (!original.equals(profile.categoryApps(name))) { showStaleFolders(); return; }
                    List<String> members = new ArrayList<>(original);
                    for (int i = 0; i < current.size(); i++) {
                        String id = current.get(i).id;
                        if (!checked[i]) members.remove(id);
                        else if (!members.contains(id)) members.add(id);
                    }
                    if (editFolders(state -> state.setMembers(name, members))) refreshFolderPage(name);
                }).show();
        styleLucentDialog(dialog);
    }

    private void manageCategory(String name) {
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        if (isLucent() && !safe()) {
            labels.add(t("Open folder", "פתיחת תיקייה"));
            actions.add(() -> openFolder(name));
            FolderTree tree=folderTree();
            if (!tree.parentOf(name).isEmpty() || tree.roots().stream().anyMatch(p->tree.canNest(name,p))) {
                labels.add(t("Move folder","העברת תיקייה"));
                actions.add(()->chooseParent(name));
            }
            HomeLayouts.Layout layout = currentComposition();
            boolean pinned = layout != null && layout.apps.contains("folder:" + name);
            labels.add(pinned ? t("Remove from dock in editor", "הסרה מהמעגן בעורך")
                    : t("Add to dock in editor", "הוספה למעגן בעורך"));
            actions.add(() -> pinFolder(name));
        }
        labels.add(t("Choose apps", "בחירת אפליקציות"));
        actions.add(() -> chooseFolderApps(name));
        labels.add(t("Rename", "שינוי שם"));
        actions.add(() -> textPrompt(t("Folder name", "שם התיקייה"), name, 36, value -> {
            if (name.equals(value) || !editFolders(state -> state.rename(name, value))) return;
            updateFolderLinks(name, value);
            refreshFolderPage(value);
        }));
        if (isLucent() && !safe()) {
            labels.add(t("Smart folder","תיקייה חכמה"));
            actions.add(()->chooseSmartRule(name));
            labels.add(t("Folder appearance","מראה התיקייה"));
            actions.add(()->folderAppearance(name));
            labels.add(t("Folder icon","סמל תיקייה"));
            actions.add(()->folderIcon(name));
            boolean first="yes".equals(profile.folderDetail(name,"pinned"));
            labels.add(first?t("Unpin from top of list","ביטול הצמדה לראש הרשימה"):t("Pin to top of list","הצמדה לראש הרשימה"));
            actions.add(()->{ if (editFolders(f->f.style(name,"pinned",first?"":"yes"))) refreshFolderPage(name); });
            labels.add(t("Folder color", "צבע התיקייה"));
            actions.add(() -> chooseFolderColor(name));
            labels.add(t("Choose cover image", "בחירת תמונת שער"));
            actions.add(() -> {
                artworkTarget = name;
                Intent picker = new Intent(Build.VERSION.SDK_INT >= 33
                        ? android.provider.MediaStore.ACTION_PICK_IMAGES : Intent.ACTION_GET_CONTENT).setType("image/*");
                openDocument(picker, IMPORT_FOLDER_ART);
            });
            if (!profile.folderDetail(name, "art").isEmpty()) {
                labels.add(t("Restore live app preview", "שחזור תצוגה חיה של האפליקציות"));
                actions.add(() -> setFolderCover(name, ""));
            }
        }
        labels.add(t("Delete folder", "מחיקת תיקייה"));
        actions.add(() -> styleLucentDialog(new AlertDialog.Builder(this).setTitle(t("Delete this folder?", "למחוק תיקייה זו?"))
                .setMessage(name + "\n" + t("The folder will leave saved docks. All apps stay installed.",
                        "התיקייה תוסר מהמעגנים השמורים. כל האפליקציות יישארו מותקנות."))
                .setNegativeButton(t("Cancel", "ביטול"), null)
                .setPositiveButton(t("Delete", "מחיקה"), (dialog, which) -> {
                    String art = profile.folderDetail(name, "art");
                    if (!editFolders(state -> state.remove(name))) return;
                    updateFolderLinks(name, "");
                    retireFolderCover(art);
                    refreshFolderPage("");
                }).show()));
        menu(name, labels, actions);
    }

    private void chooseFolderColor(String name) {
        String[] names = {t("Ocean", "ים"), t("Jade", "ירקן"), t("Iris", "איריס"), t("Rose", "ורד"), t("Amber", "ענבר")};
        LinearLayout panel = folderSheet(name);
        LinearLayout strip = folderShelf(panel);
        AlertDialog dialog = new AlertDialog.Builder(this).create();
        View selected = null;
        for (int i = 0; i < names.length; i++) {
            String color = String.valueOf(i);
            TextView swatch = folderCaption(names[i]);
            swatch.setTextColor(WHITE);
            String id = "panel:color:" + i;
            focusable(swatch, id, FOLDER_COLORS[i], 13, true, () -> {
                dialog.dismiss();
                if (editFolders(state -> state.style(name, "color", color))) refreshFolderPage(name);
            });
            focusTargets.remove(id);
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(108), dp(64));
            size.setMarginEnd(dp(10));
            strip.addView(swatch, size);
            if (FOLDER_COLORS[i] == folderColor(name)) selected = swatch;
        }
        presentFolders(dialog, panel, selected == null ? strip.getChildAt(0) : selected);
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
            LucentNotificationAccess.observe(this,noticeHistory,profile);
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
        if(settingIndex!=null){settingIndex.accept(label,id);return;}
        boolean active = profile.enabled(key, fallback);
        android.widget.Switch control = new android.widget.Switch(this);
        control.setText(label);
        control.setTextColor(lucentTextColor(WHITE));
        control.setTextSize(15);
        control.setChecked(active);
        control.setPaddingRelative(dp(14), 0, dp(14), 0);
        focusable(control, id, 0xff182537, 12, false, () -> {
            profile.set(key, !active);
            render(page, id);
        });
        if (isLucent() && !safe()) {
            control.setBackground(lucentActionStyle());
            int[][] states = {new int[]{android.R.attr.state_checked}, new int[]{}};
            control.setThumbTintList(new ColorStateList(states, new int[]{0xffedf6fc, lucentLight ? 0xfff8fbfc : 0xffb0bfcd}));
            control.setTrackTintList(new ColorStateList(states, new int[]{lucentLight ? 0xff527a8d : 0xff83adc4,
                    lucentLight ? 0xff9aabb2 : 0xff465560}));
        }
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(445), dp(46));
        size.topMargin = dp(8);
        body.addView(control, size);
    }

    private int dimmingLevel() {
        int fallback = "deep".equals(profile.get("dimming", "normal")) ? 153 : 88;
        try {
            return Math.max(45, Math.min(190, Integer.parseInt(profile.get("dimmingLevel", ""))));
        } catch (NumberFormatException absent) {
            return fallback;
        }
    }

    private void addDimmingControl() {
        String label = t("Backdrop dimming", "הכהיית רקע");
        if(settingIndex!=null){settingIndex.accept(label,"appearance:dimming");return;}
        rowHeader(label);
        android.widget.SeekBar slider = new android.widget.SeekBar(this);
        slider.setContentDescription(label);
        slider.setFocusable(true);
        if (isLucent() && !safe()) {
            slider.setThumbTintList(ColorStateList.valueOf(lucentLight ? 0xff3f657c : 0xffedf6fc));
            slider.setProgressTintList(ColorStateList.valueOf(lucentLight ? 0xff567f93 : 0xffb8d8e6));
        }
        slider.setMax(145);
        slider.setProgress(dimmingLevel() - 45);
        slider.setKeyProgressIncrement(10);
        slider.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar bar, int value, boolean fromUser) {
                if (fromUser) {
                    profile.set("dimmingLevel", Integer.toString(value + 45));
                    updateLucentDimming(value + 45);
                }
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar bar) {}
            @Override public void onStopTrackingTouch(android.widget.SeekBar bar) {}
        });
        focusTargets.put("appearance:dimming", slider);
        body.addView(slider, new LinearLayout.LayoutParams(dp(445), dp(42)));
    }

    private void choices(String id, String key, String heading, String fallback, String[] values, String[] labels) {
        if(settingIndex!=null){settingIndex.accept(heading,id);return;}
        int index = Arrays.asList(values).indexOf(profile.get(key, fallback));
        if (index < 0) index = Arrays.asList(values).indexOf(fallback);
        int selected = index;
        Runnable choose = () -> {
            AlertDialog dialog = new AlertDialog.Builder(this).setTitle(heading)
                    .setSingleChoiceItems(labels, selected, (window, choice) -> {
                        window.dismiss();
                        profile.set(key, values[choice]);
                        if ("language".equals(key)) { profileShield.language(rtl()); scanApps(); }
                        render(page, id);
                    }).setNegativeButton(t("Cancel", "ביטול"), null).show();
            styleLucentDialog(dialog);
        };
        if (!isLucent() || safe()) {
            action(heading + "  ·  " + labels[selected], id, choose);
            return;
        }
        LinearLayout row = horizontal();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPaddingRelative(dp(14), dp(7), dp(14), dp(7));
        TextView title = text(heading, 15, WHITE, true);
        title.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        TextView value = text(labels[selected], 13, SUBTLE, false);
        value.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(value, new LinearLayout.LayoutParams(-2, -2));
        row.setContentDescription(heading + "  ·  " + labels[selected]);
        focusable(row, id, 0xff1b2934, 14, false, choose);
        row.setBackground(lucentActionStyle());
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(Math.min(445,
                getResources().getConfiguration().screenWidthDp - 76)), dp(43));
        size.topMargin = dp(8);
        body.addView(row, size);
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
        if (isLucent() && !safe()) {
            action(t("Rebuild cached glass", "בנייה מחדש של מטמון הזכוכית"), "dashboard:glass", () -> {
                lucentTexture = null;
                luminanceTexture = null;
                render("dashboard", "dashboard:glass");
            });
            action(t("Clear Jellyfin thumbnail cache", "ניקוי מטמון תמונות Jellyfin"), "dashboard:artwork", () -> {
                AlertDialog dialog = new AlertDialog.Builder(this).setTitle(t("Clear Nocturne’s cached Jellyfin artwork?", "לנקות תמונות Jellyfin שמורות של Nocturne?"))
                        .setNegativeButton(t("Cancel", "ביטול"), null)
                        .setPositiveButton(t("Clear", "ניקוי"), (window, which) -> worker.execute(() -> {
                            jellyfin.clearArtwork();
                            handler.post(() -> { if (!isDestroyed() && "dashboard".equals(page)) render("dashboard", "dashboard:artwork"); });
                        })).show();
                styleLucentDialog(dialog);
            });
        }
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
                + "\n" + t("Cached Jellyfin artwork", "תמונות Jellyfin במטמון") + "  ·  " + isolateLtr(mb(jellyfin.artworkCacheBytes()))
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

    private void recoveryCenter() {
        if (phone != null) { managePhone(); return; }
        if (!gallerySession()) return;
        RepairCenter repairs=new RepairCenter(this,rtl(),worker,this::styleLucentDialog,
                ()->new java.util.LinkedHashSet<>(apps.keySet()),routineHost::apps,this::gallerySession);
        new RecoveryCenter(this,rtl(),worker,this::styleLucentDialog,this::profileBackups,this::galleryBackups,repairs).show();
    }

    private void renderTransfer() {
        heading(t("Backup and restore", "גיבוי ושחזור"),
                t("Settings files contain your layout and preferences. Jellyfin credentials stay on the device.",
                        "קובצי ההגדרות מכילים את הפריסה וההעדפות. פרטי ההתחברות ל-Jellyfin נשארים במכשיר."));
        action(t("Recovery Center", "מרכז שחזור"), "transfer:recovery", this::recoveryCenter);
        action(t("Export settings file", "ייצוא קובץ הגדרות"), "first:export", () ->
                openDocument(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json")
                        .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "nocturne-settings.json"), EXPORT));
        action(t("Import settings file", "ייבוא קובץ הגדרות"), "transfer:import", () ->
                openDocument(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
                        .addCategory(Intent.CATEGORY_OPENABLE), IMPORT));
        action(t("Save a local backup", "שמירת גיבוי מקומי"), "transfer:localSave", () -> {
            getSharedPreferences("nocturne_backups" + LocalSpaces.suffix(this), MODE_PRIVATE).edit().putString("manual", profile.json()).apply();
            toast(t("Local settings backup saved.", "גיבוי הגדרות מקומי נשמר."));
        });
        action(t("Restore a local backup", "שחזור גיבוי מקומי"), "transfer:localRestore", () -> {
            String backup = getSharedPreferences("nocturne_backups" + LocalSpaces.suffix(this), MODE_PRIVATE).getString("manual", "");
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

    private android.graphics.ColorMatrixColorFilter wallpaperColorFilter(String key) {
        int saturation = wallpaperTuning(key, "saturation");
        int contrast = wallpaperTuning(key, "contrast");
        int exposure = wallpaperTuning(key, "exposure");
        int tint = wallpaperTuning(key,"tint") - 50;
        int shade = wallpaperTuning(key,"shade") - 50;
        if (saturation == 50 && contrast == 50 && exposure == 50 && tint == 0 && shade == 0) return null;
        android.graphics.ColorMatrix matrix = new android.graphics.ColorMatrix();
        tuningFilter(saturation,contrast,exposure).getColorMatrix(matrix);
        float gain = 1f - shade / 100f;
        matrix.postConcat(new android.graphics.ColorMatrix(new float[]{
                gain,0,0,0,tint, 0,gain,0,0,0, 0,0,gain,0,-tint, 0,0,0,1,0}));
        return new android.graphics.ColorMatrixColorFilter(matrix);
    }

    private int wallpaperTuning(String key, String control) {
        if (WallpaperCycle.photo(key)!=null) key="gallery";
        String preference = profile.get("wallTuning." + key + "." + control, "50");
        try { return Math.max(0, Math.min(100, Integer.parseInt(preference))); }
        catch (NumberFormatException invalid) { return 50; }
    }

    private android.graphics.ColorMatrixColorFilter tuningFilter(int saturation, int contrast, int exposure) {
        android.graphics.ColorMatrix matrix = new android.graphics.ColorMatrix();
        matrix.setSaturation(saturation / 50f);
        float gain = .7f + contrast * .006f;
        float bias = (1f - gain) * 128f + (exposure - 50) * 1.4f;
        matrix.postConcat(new android.graphics.ColorMatrix(new float[]{
                gain, 0, 0, 0, bias, 0, gain, 0, 0, bias, 0, 0, gain, 0, bias, 0, 0, 0, 1, 0}));
        return new android.graphics.ColorMatrixColorFilter(matrix);
    }

    private boolean libraryAvailable() {
        return !curtain && !editingHome && !safe() && phonePreview==null && !profile.readOnly();
    }

    private void gallery() {
        if (phone!=null) { managePhone();return; }
        if (!libraryAvailable() || !gallerySession()) {
            toast(t("Return to normal Home to edit photos","חזרו למסך הבית הרגיל כדי לערוך תמונות"));
            return;
        }
        new PhotoStudio(this,rtl(),profile,worker,new PhotoStudio.Host() {
            @Override public boolean editable() { return libraryAvailable() && gallerySession(); }
            @Override public void style(AlertDialog dialog) { styleLucentDialog(dialog); }
            @Override public void prompt(String title,String before,java.util.function.Consumer<String> save) {
                String scope=LocalSpaces.suffix(MainActivity.this);
                textPrompt(title,before,PhotoLibrary.MAX_TITLE,value->{
                    if (libraryAvailable() && scope.equals(LocalSpaces.suffix(MainActivity.this))) save.accept(value);
                });
            }
            @Override public void pick(String album) {
                photoScope=LocalSpaces.suffix(MainActivity.this);
                photoSelection=album;
                openDocument(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*")
                        .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true),IMPORT_PHOTOS);
            }
            @Override public void export(String id) {
                photoScope=LocalSpaces.suffix(MainActivity.this);
                photoSelection=id;
                openDocument(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("image/jpeg")
                        .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"Nocturne-photo.jpg"),EXPORT_PHOTO);
            }
            @Override public void applied() { render("home","nav:home"); }
        }).show();
    }

    private void importPhotos(Intent data,String album) {
        PhotoLibrary library=new PhotoLibrary(this);
        java.util.Set<Uri> sources=new java.util.LinkedHashSet<>();
        if (data.getData()!=null) sources.add(data.getData());
        android.content.ClipData items=data.getClipData();
        int selected=items==null? sources.size() : items.getItemCount();
        if (items!=null) for (int i=0;i<Math.min(PhotoLibrary.MAX_PHOTOS,items.getItemCount());i++) {
            Uri uri=items.getItemAt(i).getUri();
            if (uri!=null) sources.add(uri);
        }
        String base=t("Photo","תמונה");
        worker.execute(()->{
            int added=0;
            for (Uri uri:sources) {
                if (!library.scope.equals(LocalSpaces.suffix(this)) || isDestroyed()) break;
                String id=library.newPhotoId();
                if (id==null) break;
                File target=library.file(id);
                if (target.exists()) continue;
                boolean published=false;
                try {
                    LocalArtwork.importPhoto(this,uri,target);
                    if (library.scope.equals(LocalSpaces.suffix(this)) && !isDestroyed()) {
                        published=library.addPhoto(id,base+" "+(library.count()+1),album);
                        if (published) added++;
                    }
                } catch (IOException | RuntimeException rejected) {
                    // A bad document must not discard other selections.
                } finally {
                    if (!published && target.isFile()) target.delete();
                }
            }
            int count=added,total=Math.max(selected,sources.size());
            handler.post(()->{
                if (isDestroyed() || !library.scope.equals(LocalSpaces.suffix(this)) || !libraryAvailable()) return;
                toast(t("Imported ","יובאו ")+count+" / "+total);
                if (resumed && hasWindowFocus()) gallery();
            });
        });
    }

    private void exportPhoto(Uri destination,String id) {
        PhotoLibrary library=new PhotoLibrary(this);
        worker.execute(()->{
            boolean success=false;
            try {
                if (!"content".equals(destination.getScheme()) || !library.scope.equals(LocalSpaces.suffix(this)))
                    throw new IOException("Invalid destination");
                File source=null;
                for (PhotoLibrary.Photo photo:library.photos(null)) if (photo.id.equals(id)) source=library.file(id);
                if (source==null || !source.isFile() || source.length()<4 || source.length()>PhotoLibrary.MAX_PHOTO_BYTES)
                    throw new IOException("Photo unavailable");
                try (InputStream input=new java.io.FileInputStream(source);
                     OutputStream output=getContentResolver().openOutputStream(destination,"wt")) {
                    if (output==null) throw new IOException("Cannot open destination");
                    byte[] buffer=new byte[16384];
                    for (int n;(n=input.read(buffer))!=-1;) output.write(buffer,0,n);
                }
                success=true;
            } catch (IOException | RuntimeException failed) { /* Keep the private original. */ }
            boolean saved=success;
            handler.post(()->{
                if (isDestroyed() || !library.scope.equals(LocalSpaces.suffix(this)) || !libraryAvailable()) return;
                toast(saved?t("JPEG copy saved","עותק JPEG נשמר"):t("Could not export photo","לא ניתן לייצא את התמונה"));
                if (resumed && hasWindowFocus()) gallery();
            });
        });
    }

    private void wallpaperHours() {
        if (!libraryAvailable()) return;
        String scope=LocalSpaces.suffix(this);
        int start=WallpaperCycle.minutes(profile.get("wallNightFrom","22:00"),1320);
        int end=WallpaperCycle.minutes(profile.get("wallNightUntil","07:00"),420);
        android.app.TimePickerDialog from=new android.app.TimePickerDialog(this,(clock,h,m)->{
            android.app.TimePickerDialog until=new android.app.TimePickerDialog(this,(other,eh,em)->{
                if (!scope.equals(LocalSpaces.suffix(this)) || !libraryAvailable()) return;
                if (eh==h && em==m) { toast(t("Choose different times","בחרו שעות שונות")); return; }
                try {
                    profile.importJson(new JSONObject(profile.json())
                            .put("wallNightFrom",String.format(java.util.Locale.ROOT,"%02d:%02d",h,m))
                            .put("wallNightUntil",String.format(java.util.Locale.ROOT,"%02d:%02d",eh,em))
                            .put("lucentNightWallpaper",true).toString());
                    render(page,"settings:night-hours");
                } catch (Exception invalid) { toast(t("Could not save hours","לא ניתן לשמור את השעות")); }
            },end/60,end%60,true);
            until.setTitle(t("End night wallpaper","סיום טפט הלילה"));
            until.show();
        },start/60,start%60,true);
        from.setTitle(t("Start night wallpaper","תחילת טפט הלילה"));
        from.show();
    }

    private void motionWallpaperMenu() {
        if (editingHome || safe() || phonePreview!=null || profile.readOnly()) return;
        String mode=profile.get("wallMotion","off");
        List<String> labels=new ArrayList<>();
        List<Runnable> actions=new ArrayList<>();
        labels.add(t("Static wallpaper","טפט רגיל")+("off".equals(mode)?"  ✓":""));
        actions.add(()->applyWallMotion("off"));
        labels.add(t("Show album art during playback","הצגת עטיפה בזמן ניגון")+("album".equals(mode)?"  ✓":""));
        actions.add(()->{
            if (profile.enabled("lucentIslandPrivacy",false)) {
                alert(t("Media privacy","פרטיות מדיה"),t("Turn off Hide capsule details to show artwork on Home.",
                        "כדי להציג עטיפה בבית בטלו את הסתרת פרטי המדיה בראש המסך."));
            } else if (LucentNotificationAccess.isAuthorized(this)) applyWallMotion("album");
            else showMediaPermissionHelpDialog();
        });
        boolean saved=VideoStorage.usable(VideoStorage.file(this,LocalSpaces.suffix(this)));
        if (saved) {
            labels.add(t("Play saved silent clip","ניגון הסרטון השמור ללא קול")+("video".equals(mode)?"  ✓":""));
            actions.add(()->applyWallMotion("video"));
        }
        labels.add(saved?t("Replace saved clip","החלפת הסרטון השמור"):t("Import silent MP4","ייבוא סרטון MP4 ללא קול"));
        actions.add(()->{
            String message=t("Choose a local H.264 MP4 containing only a video track. Up to 1080p, 30 fps, 90 seconds, 32 MiB. The clip stays in this Space. Importing leaves the original document alone.",
                    "בחרו קובץ MP4 מקומי בקידוד H.264 עם רצועת וידאו בלבד. עד 1080p, עד 30 תמונות לשנייה, 90 שניות ו־32 MiB. העותק נשמר במרחב הזה. הקובץ המקורי לא ישתנה.");
            if (saved) message+="\n\n"+t("A valid import replaces the saved copy.","ייבוא תקין יחליף את העותק השמור.");
            AlertDialog dialog=new AlertDialog.Builder(this).setTitle(t("Silent video","סרטון ללא קול")).setMessage(message)
                    .setNegativeButton(t("Cancel","ביטול"),null).setPositiveButton(t("Choose file","בחירת קובץ"),(d,w)->{
                        clipScope=LocalSpaces.suffix(this);
                        openDocument(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("video/mp4"),IMPORT_CLIP);
                    }).show();
            styleLucentDialog(dialog);
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
        });
        menu(t("Video and album artwork","וידאו ועטיפות אלבומים"),labels,actions);
    }

    private void applyWallMotion(String choice) {
        if (profile.readOnly() || !resumed || isDestroyed()) return;
        videoMemoryPressure=false;
        if ("video".equals(choice) && !allowVideo()) {
            alert(t("Static wallpaper in use","מוצג טפט רגיל"),
                    t("Video is unavailable in reduced motion, performance mode or on a low-memory device. Your saved clip is retained.",
                            "וידאו אינו זמין במצב הפחתת תנועה, במצב ביצועים או במכשיר דל זיכרון. הסרטון נשמר."));
            return;
        }
        profile.set("wallMotion",choice);
        render("home","nav:home");
    }

    private void importClip(Uri uri,String scope) {
        if (!LocalSpaces.suffix(this).equals(scope) || !"content".equals(uri.getScheme()) || profile.readOnly()) return;
        toast(t("Checking clip…","בדיקת הסרטון…"));
        worker.execute(()->{
            try (InputStream input=getContentResolver().openInputStream(uri)) {
                VideoStorage.importVideo(this,scope,input,VideoWallpaper::valid);
                handler.post(()->{
                    if (!isDestroyed() && scope.equals(LocalSpaces.suffix(this))) {
                        toast(t("Clip saved for this Space","הסרטון נשמר במרחב הנוכחי"));
                        if (resumed && hasWindowFocus() && phone==null && !editingHome) motionWallpaperMenu();
                    }
                });
            } catch (IOException | RuntimeException invalid) {
                handler.post(()->{ if (!isDestroyed()) toast(t("Clip rejected. Check format, duration, size and audio tracks.",
                        "הסרטון לא התקבל. בדקו את הסוג, המשך, הגודל והיעדר רצועות שמע.")); });
            }
        });
    }

    private void showWallpaperStudio() { new Studio(false).open(); }

    /** Preview through the ordinary Home renderer. Edits stay in a short-lived override. */
    private final class Studio {
        final boolean theme;
        final String wallpaper = effectiveLucentWallpaper();
        final String[] keys;
        final String[] labels;
        final JSONObject draft = new JSONObject();
        final Map<String,String[]> choices = new LinkedHashMap<>();
        final Runnable redraw = () -> { if (this.dialog != null && this.dialog.isShowing()) preview(); };
        final LinearLayout controls = horizontal();
        AlertDialog dialog;
        TextView value;
        int index;
        boolean before;
        boolean finished;

        Studio(boolean theme) {
            this.theme = theme;
            choices.put("theme",new String[]{"ice","mint","amber","violet"});
            choices.put("lucentAppearance",new String[]{"auto","dark","light"});
            choices.put("glassOpacity",new String[]{"standard","airy","clear"});
            choices.put("lucentReflection",new String[]{"normal","soft"});
            choices.put("lucentCorners",new String[]{"round","soft","crisp"});
            choices.put("lucentType",new String[]{"system","compact","serif"});
            choices.put("lucentShadow",new String[]{"none","soft"});
            choices.put("lucentQuality",new String[]{"balanced","efficient","ultra"});
            choices.put("motion",new String[]{"standard","fast","slow"});
            keys = theme ? choices.keySet().toArray(new String[0]) : PhoneDraft.tuning;
            labels = theme ? new String[]{t("Accent","צבע"),t("Appearance","מראה"),t("Glass","זכוכית"),
                    t("Reflection","השתקפות"),t("Corners","פינות"),t("Typography","טיפוגרפיה"),t("Shadows","צללים"),
                    t("Glass quality","איכות זכוכית"),t("Motion","תנועה")} :
                    new String[]{t("Exposure","חשיפה"),t("Contrast","ניגודיות"),t("Saturation","רוויה"),
                    t("Zoom","הגדלה"),t("Horizontal position","מיקום אופקי"),t("Vertical position","מיקום אנכי"),
                    t("Tint","גוון"),t("Dim","עמעום"),t("Vignette","הכהיית שוליים"),t("Blur","טשטוש"),t("Gradient","מעבר צבע")};
            for (String key : keys) {
                String pref = pref(key);
                put(pref,theme ? profile.get(pref,choices.get(key)[0]) : String.valueOf(wallpaperTuning(wallpaper,key)));
            }
        }

        String pref(String key) { return theme ? key : "wallTuning."+(WallpaperCycle.photo(wallpaper)==null?wallpaper:"gallery")+"."+key; }
        void put(String key,String v) { try { draft.put(key,v); } catch (org.json.JSONException ignored) {} }
        TextView button(String label,Runnable click,int width) {
            TextView b = text(label,14,WHITE,true);
            b.setGravity(Gravity.CENTER); b.setFocusable(true); b.setSingleLine(true);
            b.setBackground(lucentActionStyle()); b.setOnClickListener(v->click.run());
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(dp(width),dp(41));
            params.setMarginStart(dp(5)); controls.addView(b,params); return b;
        }

        void open() {
            if (phone!=null) { managePhone(); return; }
            search=""; lucentExpanded=false;
            render("home",null);
            controls.setGravity(Gravity.CENTER);
            controls.setPaddingRelative(dp(6),dp(8),dp(11),dp(8));
            controls.setLayoutDirection(rtl()?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
            controls.setBackground(lucentGlass(controls,24,true));
            button("−",()->adjust(-1),41);
            value=button("",this::pick,186);
            button("+",()->adjust(1),41);
            button(t("Reset","איפוס"),()->{
                String key=keys[index];
                put(pref(key),theme?choices.get(key)[0]:"50");before=false;preview();
            },72);
            TextView compare=button(t("Before","לפני"),()->{},76);
            compare.setOnClickListener(v->{ before=!before;compare.setText(before?t("After","אחרי"):t("Before","לפני"));preview(); });
            button(t("Variant","גרסה"),this::saveAs,80);
            button(t("Save","שמירה"),this::save,70);
            button(t("Cancel","ביטול"),()->dialog.dismiss(),72);
            dialog=new AlertDialog.Builder(MainActivity.this).setView(controls).create();
            dialog.setOnDismissListener(d->{
                handler.removeCallbacks(redraw);profile.preview(null);
                if (!isDestroyed() && !isFinishing()) {
                    if (finished) render("home",null);
                    else {lucentSettingsGroup="appearance"; render("settings",theme?"settings:themes":"settings:wall-studio");}
                }
            });
            dialog.setOnKeyListener((d,code,event)->{
                boolean up=code==KeyEvent.KEYCODE_DPAD_UP;
                if (!up && code!=KeyEvent.KEYCODE_DPAD_DOWN) return false;
                if(event.getAction()==KeyEvent.ACTION_DOWN) adjust(up?1:-1);
                return true;
            });
            dialog.show();
            android.view.Window window=dialog.getWindow();
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.setDimAmount(0);
            window.setGravity(Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
            window.setLayout(dp(708),-2);
            value.requestFocus(); updateLabel();
        }
        void updateLabel() {
            String setting=draft.optString(pref(keys[index]));
            value.setText(labels[index]+"   ·   "+(theme?setting:Integer.toString(Integer.parseInt(setting)-50))+"   ▾");
        }
        void pick() {
            List<Runnable> actions=new ArrayList<>();
            for (int i=0;i<keys.length;i++) {
                final int choice=i;
                actions.add(()->{index=choice;updateLabel();});
            }
            menu(theme?t("Theme Studio","סטודיו ערכות עיצוב"):t("Wallpaper Studio","סטודיו טפטים"),Arrays.asList(labels),actions);
        }
        void adjust(int delta) {
            String key=keys[index], pref=pref(key), old=draft.optString(pref);
            if(theme) {
                String[] items=choices.get(key);
                int i=Math.max(0,Arrays.asList(items).indexOf(old));
                put(pref,items[(i+delta+items.length)%items.length]);
            } else {
                int min=Arrays.asList("zoom","blur","gradient","vignette").contains(key)?50:0;
                put(pref,Integer.toString(Math.max(min,Math.min(100,Integer.parseInt(old)+delta*5))));
            }
            before=false;updateLabel();handler.removeCallbacks(redraw);handler.postDelayed(redraw,100);
        }
        void preview() {
            profile.preview(before ? null : draft);
            updateLabel();
            render("home",null);
        }
        void saveAs() {
            if (!theme && (WallpaperCycle.photo(wallpaper)!=null || Arrays.asList("phone","local","gallery").contains(wallpaper))) {
                toast(t("Private photos stay outside portable themes","תמונות פרטיות אינן נכללות בערכות ניידות"));return;
            }
            textPrompt(t("New theme name","שם ערכה חדשה"),"",32,name->{
                try {
                    JSONObject record = LucentThemes.fromProfile(profile);
                    if (!theme) record.put("wallpaper",wallpaper);
                    for(String key:keys) record.put(pref(key),draft.getString(pref(key)));
                    if (themes.names().contains(name.trim())) { toast(t("Choose a unique name","בחרו שם ייחודי"));return; }
                    storeLucentTheme(name,record);
                } catch(org.json.JSONException ignored) {}
            });
        }
        void save() {
            try {
                JSONObject record=new JSONObject(profile.json());
                for(String key:keys) record.put(pref(key),draft.getString(pref(key)));
                profile.importJson(record.toString());
                finished=true;dialog.dismiss();
            } catch(org.json.JSONException error) { toast(t("Could not save","השמירה נכשלה")); }
        }
    }

    private void appDesign() {
        List<String> labels=new ArrayList<>();
        List<Runnable> actions=new ArrayList<>();
        if (!profile.get(PackDesign.KEY,"").isEmpty()) {
            labels.add(t("Restore original icons and banners","שחזור סמלים וכרזות מקוריים"));
            actions.add(()->{
                if (!libraryAvailable()) return;
                profile.set(PackDesign.KEY,null);
                scanApps(); render("home","nav:home");
            });
        }
        String scope=LocalSpaces.suffix(this);
        try {
            ExtensionOptions options=new ExtensionOptions(this);
            for (ExtensionRegistry.Package item:new ExtensionRegistry(this).list()) {
                if (!item.enabled || !"artwork".equals(item.type) || !options.allowed(item.id)) continue;
                labels.add(options.title(item,rtl()));
                actions.add(()->applyExtension(item,scope));
            }
        } catch (org.json.JSONException invalid) { /* Diagnostics remain accessible. */ }
        labels.add(t("Browse packs in Extensions","עיון בחבילות במסך ההרחבות"));
        actions.add(this::extensions);
        menu(t("App icons and banners","סמלי יישומים וכרזות"),labels,actions);
    }

    private void showAppArtworkEditor(App app) {
        LinearLayout panel = vertical();
        panel.setPaddingRelative(dp(20), dp(18), dp(20), dp(16));
        panel.addView(text(app.label, 24, WHITE, true));
        ImageView preview = new ImageView(this);
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        panel.addView(text(t("Changes apply to this Space only","השינויים חלים על המרחב הזה בלבד"), 14, SUBTLE, false));
        Drawable current = app.banner == null ? app.icon : app.banner;
        preview.setImageDrawable(current == null ? getDrawable(R.drawable.launcher_icon) : cloneIcon(current));
        panel.addView(preview, new LinearLayout.LayoutParams(-1, dp(155)));
        AlertDialog.Builder options = new AlertDialog.Builder(this).setView(panel)
                .setNegativeButton(t("Cancel", "ביטול"), null)
                .setPositiveButton(t("Choose image", "בחירת תמונה"), (dialog, which) -> {
                    artworkTarget = app.id;
                    Intent pick = new Intent(Build.VERSION.SDK_INT >= 33
                            ? android.provider.MediaStore.ACTION_PICK_IMAGES : Intent.ACTION_GET_CONTENT).setType("image/*");
                    openDocument(pick, IMPORT_APP_ART);
                });
        if (LocalArtwork.hasCustomApp(this, app.id)) options.setNeutralButton(t("Restore original", "שחזור מקורי"), (dialog, which) -> {
            if (!LocalArtwork.restoreApp(this, app.id)) {
                toast(t("Cannot restore banner","לא ניתן לשחזר את הכרזה"));
                return;
            }
            scanApps();
        });
        styleLucentDialog(options.show());
    }

    private void colors() {
        if (phone!=null) { managePhone(); return; }
        if (!libraryAvailable() || editingColors) return;
        profile.scheduleAppearance(false,0);
        try {
            new ColorStudio(this,profile,rtl(),new ColorStudio.Host() {
                @Override public void style(AlertDialog d) { styleLucentDialog(d); }
                @Override public void prompt(String initial,java.util.function.Consumer<String> patch) {
                    textPrompt(t("Color · #RRGGBB","צבע · ‎#RRGGBB"),initial,7,patch);
                }
                @Override public boolean canEdit() { return libraryAvailable() && phone==null; }
                @Override public void preview(JSONObject value) {
                    editingColors=true;
                    profile.preview(value);
                    render("home",null);
                }
                @Override public void close(boolean applied) {
                    editingColors=false;
                    profile.preview(null);
                    if (!isDestroyed() && !isFinishing() && !curtain) {
                        lucentSettingsGroup="appearance";
                        render(applied?"home":"settings",applied?"nav:home":"settings:themes");
                    }
                }
            }).show();
        } catch (org.json.JSONException failure) { toast(t("Cannot read theme colors","לא ניתן לקרוא את צבעי הערכה")); }
    }

    private void themeHours() {
        if (!libraryAvailable()) return;
        if (phone!=null) { managePhone(); return; }
        String scope=LocalSpaces.suffix(this);
        JSONObject schedule;
        try { schedule=LucentThemes.checkedSchedule(new JSONObject(profile.json()).optJSONObject("themeSchedule")); }
        catch (org.json.JSONException invalid) { schedule=null; }
        List<String> labels=new ArrayList<>();
        List<Runnable> actions=new ArrayList<>();
        if (schedule!=null) {
            labels.add(t("Turn off","כיבוי")+"  ·  "+schedule.optString("name")+"  "+
                    schedule.optString("from")+" – "+schedule.optString("until"));
            actions.add(()->{
                if (scope.equals(LocalSpaces.suffix(this)) && libraryAvailable()) {
                    profile.set("themeSchedule",null); render("home","nav:home");
                }
            });
        }
        int from=schedule==null?1200:WallpaperCycle.minutes(schedule.optString("from"),1200);
        int until=schedule==null?420:WallpaperCycle.minutes(schedule.optString("until"),420);
        for (String name:themes.names()) {
            labels.add(name);
            actions.add(()->{
                android.app.TimePickerDialog begin=new android.app.TimePickerDialog(this,(v,h,m)->{
                    android.app.TimePickerDialog end=new android.app.TimePickerDialog(this,(clock,eh,em)->{
                        if (!libraryAvailable() || !scope.equals(LocalSpaces.suffix(this))) return;
                        try {
                            String start=String.format(java.util.Locale.ROOT,"%02d:%02d",h,m);
                            String finish=String.format(java.util.Locale.ROOT,"%02d:%02d",eh,em);
                            JSONObject next=LucentThemes.schedule(name,start,finish,themes.get(name));
                            styleLucentDialog(new AlertDialog.Builder(this).setTitle(name+"  ·  "+start+" – "+finish)
                                    .setMessage(t("Use a copy of this theme on Home every day during these hours? Outside the window, your regular appearance returns.",
                                            "להציג עותק של הערכה בבית בכל יום בשעות אלו? בשאר הזמן יוצג המראה הרגיל."))
                                    .setPositiveButton(t("Set schedule","שמירת תזמון"),(d,w)->{
                                        if (!scope.equals(LocalSpaces.suffix(this)) || !libraryAvailable()) return;
                                        profile.set("themeSchedule",next);render("home","nav:home");
                                    }).setNegativeButton(t("Cancel","ביטול"),null).show());
                        } catch (org.json.JSONException invalid) { toast(t("Choose different times and a saved theme","בחרו שעות שונות וערכה שמורה")); }
                    },until/60,until%60,true);
                    end.setTitle(t("Return to regular appearance","חזרה למראה הרגיל"));
                    end.show();
                },from/60,from%60,true);
                begin.setTitle(t("Start theme","תחילת הערכה"));
                begin.show();
            });
        }
        if (actions.isEmpty()) {
            alert(t("Schedule a theme","תזמון ערכת עיצוב"),t("Save an appearance in Theme Studio, then select it here.",
                    "שמרו מראה בסטודיו ערכות העיצוב ולאחר מכן בחרו בו כאן."));
        } else menu(t("Daily theme · choose a saved copy","ערכה יומית · בחירת עותק שמור"),labels,actions);
    }

    private void showThemeStudio() {
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        labels.add(t("Colors and focus","צבעים ומיקוד"));
        actions.add(this::colors);
        labels.add(t("Daily theme schedule","תזמון ערכה יומית"));
        actions.add(this::themeHours);
        labels.add(t("Design on Home","עיצוב על מסך הבית"));
        actions.add(() -> new Studio(true).open());
        labels.add(t("Save current appearance", "שמירת המראה הנוכחי"));
        actions.add(() -> textPrompt(t("Theme name", "שם ערכת העיצוב"), "", 32, name -> {
            try { storeLucentTheme(name, LucentThemes.fromProfile(profile)); }
            catch (org.json.JSONException error) { toast(t("Unable to save theme", "לא ניתן לשמור את הערכה")); }
        }));
        labels.add(t("Import theme file", "ייבוא ערכת עיצוב"));
        actions.add(()->{
            themeDocumentScope=LocalSpaces.suffix(this);
            openDocument(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/json")
                    .addCategory(Intent.CATEGORY_OPENABLE),IMPORT_THEME);
        });
        labels.add(t("Tidal mint","גאות ומנטה"));
        actions.add(() -> {
            try { applyLucentTheme(new JSONObject().put("wallpaper","tideline").put("theme","mint")
                    .put("lucentAppearance","dark").put("lucentCorners","soft").put("glassOpacity","airy")
                    .put("lucentType","compact").put("lucentReflection","soft")); }
            catch (org.json.JSONException ignored) {}
        });
        labels.add(t("Midnight amber","ענבר בחצות"));
        actions.add(() -> {
            try { applyLucentTheme(new JSONObject().put("wallpaper","obsidian").put("theme","amber")
                    .put("lucentAppearance","dark").put("lucentCorners","crisp").put("glassOpacity","standard")
                    .put("lucentType","serif").put("lucentReflection","normal")); }
            catch (org.json.JSONException ignored) {}
        });
        labels.add(t("Violet dusk","דמדומים בסגול"));
        actions.add(()->{
            try{applyLucentTheme(new JSONObject().put("wallpaper","dusk").put("theme","violet")
                .put("lucentAppearance","dark").put("lucentCorners","round").put("lucentType","serif")
                .put("glassOpacity","airy").put("lucentReflection","soft").put("lucentShadow","soft"));}
            catch(org.json.JSONException ignored){}
        });
        labels.add(t("Apply Stillwater dark", "החלת אגם כהה"));
        actions.add(() -> applyBuiltInTheme("dark", "stillwater"));
        labels.add(t("Apply Porcelain light", "החלת חרסינה בהירה"));
        actions.add(() -> applyBuiltInTheme("light", "porcelain"));
        for (String name : themes.names()) {
            labels.add(name);
            actions.add(() -> menu(name, Arrays.asList(t("Apply theme", "החלת ערכה"), t("Duplicate theme", "שכפול ערכה"),
                    t("Export theme file","ייצוא קובץ ערכה"),
                    t("Export theme to PC transfer folder", "ייצוא ערכה לתיקיית העברה למחשב"),
                    t("Rename","שינוי שם"),t("Delete","מחיקה")),
                    Arrays.asList(() -> applyLucentTheme(themes.get(name)),
                            () -> textPrompt(t("New theme name", "שם ערכה חדשה"), "", 32, next -> storeLucentTheme(next, themes.get(name))),
                            () -> chooseThemeFile(name),
                            () -> exportLucentTheme(name),
                            () -> textPrompt(t("Theme name","שם הערכה"),name,32,next -> manageTheme(name,next)),
                            () -> styleLucentDialog(new AlertDialog.Builder(this).setTitle(t("Delete theme?","מחיקת ערכה?"))
                                    .setMessage(name).setPositiveButton(t("Delete","מחיקה"),(d,w)->manageTheme(name,null))
                                    .setNegativeButton(t("Cancel","ביטול"),null).show()))));
        }
        menu(t("Theme Studio", "סטודיו ערכות עיצוב"), labels, actions);
    }

    private void manageTheme(String name,String next) {
        try {
            if (!themes.manage(name,next)) toast(t("Check the name and available storage","בדקו את השם והאחסון הפנוי"));
            showThemeStudio();
        } catch (org.json.JSONException ignored) {}
    }

    private void applyBuiltInTheme(String mode, String art) {
        try { applyLucentTheme(new JSONObject().put("lucentAppearance", mode).put("wallpaper", art)); }
        catch (org.json.JSONException ignored) { }
    }

    private void applyLucentTheme(JSONObject theme) {
        if (theme == null) return;
        try {
            profile.applyAppearance(theme);
            render("settings", "settings:themes");
        } catch (org.json.JSONException failure) {
            toast(t("Unable to apply theme", "לא ניתן להחיל את הערכה"));
        }
    }

    private void storeLucentTheme(String name, JSONObject theme) {
        try {
            if (theme != null && themes.save(name, theme)) toast(t("Theme saved", "הערכה נשמרה"));
            else toast(t("Choose a unique name. Up to 16 themes can be saved.", "בחרו שם ייחודי. ניתן לשמור עד 16 ערכות."));
        } catch (org.json.JSONException failure) {
            toast(t("Unable to save theme", "לא ניתן לשמור את הערכה"));
        }
    }

    private void chooseThemeFile(String name) {
        if (!libraryAvailable() || themes.get(name)==null) return;
        themeDocumentScope=LocalSpaces.suffix(this);
        themeExportName=name;
        openDocument(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json")
                .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"Nocturne-theme.json"),EXPORT_THEME);
    }

    private void writeThemeFile(Uri uri,String name) {
        JSONObject theme=themes.get(name);
        if (theme==null) { toast(t("Theme unavailable","הערכה אינה זמינה")); return; }
        worker.execute(()->{
            try {
                JSONObject document=new JSONObject().put("nocturneTheme",1).put("name",name)
                        .put("appearance",LucentThemes.filter(theme));
                try (OutputStream stream=getContentResolver().openOutputStream(uri,"wt")) {
                    if (stream==null) throw new IOException("Destination unavailable");
                    stream.write(document.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }
                handler.post(()->{if (!isDestroyed()) toast(t("Theme exported","הערכה יוצאה"));});
            } catch (IOException | org.json.JSONException | RuntimeException failure) {
                handler.post(()->{if (!isDestroyed()) toast(t("Could not export theme","לא ניתן לייצא את הערכה"));});
            }
        });
    }

    private void exportLucentTheme(String name) {
        JSONObject theme = themes.get(name);
        if (theme == null) return;
        worker.execute(() -> {
            try {
                File directory = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (directory == null) throw new IOException("Transfer folder unavailable");
                JSONObject payload = new JSONObject().put("nocturneTheme", 1).put("name", name)
                        .put("appearance", LucentThemes.filter(theme));
                File target = File.createTempFile("nocturne-theme-", ".json", directory);
                try (OutputStream output = new FileOutputStream(target)) {
                    output.write(payload.toString().getBytes(StandardCharsets.UTF_8));
                }
                handler.post(() -> alert(t("Theme exported", "הערכה יוצאה"), target.getName()));
            } catch (IOException | org.json.JSONException failure) {
                handler.post(() -> toast(t("Unable to export theme", "לא ניתן לייצא את הערכה")));
            }
        });
    }

    private void importLucentTheme(Uri uri) {
        String scope=LocalSpaces.suffix(this);
        worker.execute(() -> {
            try {
                JSONObject document = new JSONObject(readSettings(getContentResolver().openInputStream(uri)));
                if (document.optInt("nocturneTheme") != 1) throw new org.json.JSONException("Unsupported theme");
                JSONObject appearance = LucentThemes.filter(document.getJSONObject("appearance"));
                if (appearance.length() == 0) throw new org.json.JSONException("Empty appearance");
                String name = document.optString("name");
                handler.post(() -> {
                    if (!isDestroyed() && libraryAvailable() && scope.equals(LocalSpaces.suffix(this))) textPrompt(t("Save imported theme as", "שם לערכת העיצוב המיובאת"),
                            name.substring(0, Math.min(32, name.length())), 32, field -> { if (libraryAvailable() && scope.equals(LocalSpaces.suffix(this))) storeLucentTheme(field,appearance); });
                });
            } catch (IOException | org.json.JSONException | SecurityException failure) {
                handler.post(() -> toast(t("Could not read that theme file", "לא ניתן לקרוא את קובץ הערכה")));
            }
        });
    }

    private void showLucentWallpaperMenu() {
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        String[] values = {"aurora", "dusk", "porcelain", "obsidian", "tideline", "solid"};
        labels.add(t("Stillwater", "אגם שקט"));
        labels.add(t("Stillwater at dusk", "אגם בדמדומים"));
        labels.add(t("Porcelain", "חרסינה"));
        labels.add(t("Obsidian", "אובסידיאן"));
        labels.add(t("Tideline", "קו גאות"));
        labels.add(t("Solid", "אחיד"));
        for (String value : values) actions.add(() -> setLucentWallpaper(value));
        if (localWallpaper != null || LocalArtwork.hasWallpaper(this)) {
            labels.add(t("Saved image", "תמונה שמורה"));
            actions.add(() -> setLucentWallpaper("local"));
        }
        labels.add(t("Choose image…", "בחירת תמונה…"));
        actions.add(() -> {
            if (Build.VERSION.SDK_INT >= 33 && startPicker(
                    new Intent(android.provider.MediaStore.ACTION_PICK_IMAGES).setType("image/*"))) return;
            Intent picker = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
            if (!startPicker(picker)) alert(t("Image picker unavailable", "בורר התמונות אינו זמין"),
                    t("Copy wallpaper.jpg into Nocturne’s Download folder, then select Saved image.",
                            "העתיקו את wallpaper.jpg לתיקיית Download של Nocturne ובחרו תמונה שמורה."));
        });
        View origin = getCurrentFocus();
        final boolean hasLocal = labels.size() > values.length + 1;
        LinearLayout shell = horizontal();
        shell.setLayoutDirection(rtl() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        shell.setPaddingRelative(dp(20), dp(20), dp(20), dp(20));
        ScrollView scroll = new ScrollView(this);
        LinearLayout options = vertical();
        scroll.addView(options);
        shell.addView(scroll, new LinearLayout.LayoutParams(dp(217), -1));
        LinearLayout preview = vertical();
        LinearLayout.LayoutParams previewSize = new LinearLayout.LayoutParams(0, -1, 1f);
        previewSize.setMarginStart(dp(18));
        shell.addView(preview, previewSize);
        ImageView artwork = new ImageView(this);
        artwork.setScaleType(ImageView.ScaleType.CENTER_CROP);
        artwork.setClipToOutline(true);
        preview.addView(artwork, new LinearLayout.LayoutParams(-1, 0, 1f));
        TextView status = text("", 15, WHITE, true);
        status.setPaddingRelative(0, dp(8), 0, dp(8));
        preview.addView(status);
        LinearLayout footer = horizontal();
        preview.addView(footer);
        TextView fullscreen = text(t("Full screen", "מסך מלא"), 14, WHITE, true);
        TextView apply = text(t("Apply wallpaper", "החלת טפט"), 14, WHITE, true);
        TextView cancel = text(t("Cancel", "ביטול"), 14, WHITE, true);
        for (TextView button : Arrays.asList(fullscreen, apply, cancel)) {
            button.setGravity(Gravity.CENTER);
            button.setFocusable(true);
            button.setBackground(lucentActionStyle());
            LinearLayout.LayoutParams buttonSize = new LinearLayout.LayoutParams(0, dp(43), 1f);
            buttonSize.setMarginEnd(dp(7));
            footer.addView(button, buttonSize);
        }
        AlertDialog picker = new AlertDialog.Builder(this).setView(shell).create();
        String current = profile.get("wallpaper", "aurora");
        int initial = "local".equals(current) && hasLocal ? values.length : Arrays.asList(values).indexOf(current);
        int[] selected = {Math.max(0, initial)};
        Runnable update = () -> {
            int index = selected[0];
            String key = index == values.length ? "local" : values[index];
            setWallpaperPreview(artwork, key, true);
            status.setText(labels.get(index) + (current.equals(key) ? "  ·  " + t("Current wallpaper", "טפט נוכחי") : ""));
        };
        apply.setOnClickListener(view -> {
            picker.dismiss();
            actions.get(selected[0]).run();
        });
        cancel.setOnClickListener(view -> picker.dismiss());
        fullscreen.setOnClickListener(view -> {
            String key = selected[0] == values.length ? "local" : values[selected[0]];
            ImageView full = new ImageView(this);
            full.setScaleType(ImageView.ScaleType.CENTER_CROP);
            showFullWallpaperPreview(full, key);
        });
        TextView initialFocus = null;
        for (int i = 0; i < labels.size(); i++) {
            int choice = i;
            if (i == 0 || i == values.length) {
                TextView group = text(i == 0 ? t("Collection", "אוסף") : t("My wallpapers", "הטפטים שלי"), 13, SUBTLE, true);
                group.setPaddingRelative(dp(8), dp(8), dp(8), dp(4));
                options.addView(group);
            }
            String key = i < values.length ? values[i] : hasLocal && i == values.length ? "local" : "";
            boolean importImage = i == labels.size() - 1;
            TextView option = text(labels.get(i), 14, WHITE, true);
            option.setPaddingRelative(dp(9), 0, dp(9), 0);
            option.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            option.setFocusable(true);
            option.setBackground(lucentActionStyle());
            if (current.equals(key)) option.setContentDescription(labels.get(i) + "  ·  " + t("Current wallpaper", "טפט נוכחי"));
            LinearLayout.LayoutParams optionSize = new LinearLayout.LayoutParams(-1, dp(39));
            optionSize.bottomMargin = dp(4);
            options.addView(option, optionSize);
            option.setOnFocusChangeListener((view, focused) -> {
                if (focused && !importImage) { selected[0] = choice; update.run(); }
            });
            option.setOnClickListener(view -> {
                if (importImage) { picker.dismiss(); actions.get(choice).run(); }
                else { selected[0] = choice; update.run(); apply.requestFocus(); }
            });
            if (i == selected[0]) initialFocus = option;
        }
        shell.setBackground(lucentGlass(shell, 23, true));
        update.run();
        picker.show();
        if (picker.getWindow() != null) {
            picker.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            int screen = getResources().getConfiguration().screenWidthDp;
            picker.getWindow().setLayout(dp(Math.min(900, screen - 42)), dp(433));
            animateLucentOverlay(shell, origin);
        }
        if (initialFocus != null) initialFocus.requestFocus();
    }

    private void setWallpaperPreview(ImageView image, String key, boolean small) {
        image.setColorFilter(null);
        image.setImageDrawable(null);
        image.setBackground(shape(Color.BLACK, 15));
        if ("solid".equals(key)) return;
        if ("local".equals(key)) {
            if (localWallpaper != null) image.setImageBitmap(localWallpaper);
            else {
                worker.execute(() -> {
                    android.graphics.Bitmap saved = LocalArtwork.wallpaper(this);
                    handler.post(() -> {
                        if (image.isAttachedToWindow() && "local".equals(image.getTag()) && saved != null) image.setImageBitmap(saved);
                    });
                });
            }
        } else {
            image.setImageResource(lucentWallpaperArt(key, small));
            if ("dusk".equals(key)) image.setColorFilter(0x39070a11, android.graphics.PorterDuff.Mode.SRC_ATOP);
        }
        image.setTag(key);
    }

    private void showFullWallpaperPreview(ImageView full, String key) {
        setWallpaperPreview(full, key, false);
        full.setContentDescription(t("Wallpaper preview. Back to close.", "תצוגת טפט. לחצו חזרה לסגירה."));
        AlertDialog dialog = new AlertDialog.Builder(this).setView(full).show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.black);
            dialog.getWindow().setLayout(-1, -1);
        }
    }

    private boolean startPicker(Intent picker) {
        try {
            startActivityForResult(picker, LUCENT_WALLPAPER);
            return true;
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            return false;
        }
    }

    private void setLucentWallpaper(String value) {
        profile.set("wallpaper", value);
        if ("local".equals(value) && localWallpaper == null) localWallpaperRequested = false;
        render("settings", "lucent:wallpaper");
    }

    private void importLucentWallpaper(Uri uri) {
        worker.execute(() -> {
            try {
                android.graphics.Bitmap image = LocalArtwork.importWallpaper(this, uri);
                handler.post(() -> {
                    if (isDestroyed() || isFinishing()) return;
                    localWallpaper = image;
                    localWallpaperRequested = true;
                    setLucentWallpaper("local");
                });
            } catch (IOException | RuntimeException invalid) {
                handler.post(() -> {
                    if (!isDestroyed()) toast(t("Could not open that image.", "לא ניתן לפתוח את התמונה."));
                });
            }
        });
    }

    private RoutineEngine routines;
    private final RoutineEditor.Host routineHost = new RoutineEditor.Host() {
        public void style(AlertDialog dialog) { styleLucentDialog(dialog); }

        public RoutineEngine.Snapshot snapshot() {
            ConnectivityManager cm = getSystemService(ConnectivityManager.class);
            boolean online = false, networkKnown = cm != null;
            try { online = cm != null && cm.getActiveNetwork() != null; }
            catch (SecurityException unavailable) { networkKnown = false; }
            boolean mediaKnown = LucentNotificationAccess.isAuthorized(MainActivity.this);
            boolean playing = false;
            if (mediaKnown) try {
                android.media.session.MediaSessionManager manager = getSystemService(android.media.session.MediaSessionManager.class);
                if (manager == null) mediaKnown = false;
                else for (MediaController c : manager.getActiveSessions(
                        new android.content.ComponentName(MainActivity.this, LucentNotificationAccess.class))) {
                    if (MediaSessions.playing(c.getPlaybackState())) { playing = true; break; }
                }
            } catch (RuntimeException unavailable) { mediaKnown = false; }
            return new RoutineEngine.Snapshot(java.time.ZonedDateTime.now(),
                    new LocalSpaces(MainActivity.this).currentId(),
                    playing, online, mediaKnown, networkKnown);
        }

        public Map<String,String> spaces() {
            LocalSpaces spaces = new LocalSpaces(MainActivity.this);
            Map<String,String> result = new LinkedHashMap<>();
            for (String name : spaces.names()) result.put(String.valueOf(spaces.id(name)),
                    "Home".equals(name) ? t("Original Home","הבית המקורי") : name);
            return result;
        }

        public Map<String,String> options(RoutineEngine.Action kind) {
            Map<String,String> result = new LinkedHashMap<>();
            switch (kind) {
                case CONTROL_SHORTCUT:
                case OPEN_APP: return apps();
                case SPACE: return spaces();
                case LAYOUT: for (String name : compositions.names()) result.put(name,name); break;
                case THEME: for (String name : themes.names()) result.put(name,name); break;
                case WALLPAPER:
                    result.put("aurora",t("Stillwater","אגם שקט"));
                    result.put("tideline",t("Tideline","קו גאות"));
                    result.put("porcelain",t("Porcelain","חרסינה"));
                    result.put("obsidian",t("Obsidian","אובסידיאן"));
                    result.put("dusk",t("Dusk","דמדומים"));
                    result.put("solid",t("Solid","אחיד"));
                    break;
                case AMBIENT:
                    result.put("landscape",t("Landscape","נוף"));
                    result.put("black",t("Night clock","שעון לילה"));
                    result.put("glass",t("Glass","זכוכית"));
                    result.put("playing",t("Now Playing","מתנגן עכשיו"));
                    result.put("weather",t("Weather","מזג אוויר"));
                    result.put("calendar",t("Calendar","יומן"));
                    result.put("photos",t("Photo slideshow","מצגת תמונות"));
                    result.put("analog",t("Analog","אנלוגי"));
                    result.put("gallery",t("Wallpaper gallery","גלריית טפטים"));
                    result.put("dashboard",t("Personal dashboard","לוח אישי"));
                    result.put("music",t("Music and light","מוזיקה ואור"));
                    break;
            }
            return result;
        }

        public Map<String,String> apps() {
            Map<String,String> labels = new LinkedHashMap<>();
            for (App app : visibleApps()) labels.put(app.id,app.label);
            return labels;
        }

        public boolean canOpenApp(String packageId) {
            return resumed && hasWindowFocus() && "home".equals(page) && isLucent()
                    && !safe() && !profile.readOnly() && !editingHome && phone == null
                    && phonePreview == null && layoutPreview == null && previewPreset == null
                    && routines.available() && apps().containsKey(packageId);
        }

        public boolean openConfirmedApp(String packageId) {
            return canOpenApp(packageId) && launchApp(MainActivity.this.apps.get(packageId));
        }

        public boolean canApply(RoutineEngine.Action action, String value) {
            if (action == RoutineEngine.Action.OPEN_APP) return false;
            if (action == RoutineEngine.Action.CONTROL_SHORTCUT) {
                List<String> shortcuts = profile.list("lucentControlApps");
                if (shortcuts.size() >= 4 && !shortcuts.contains(value)) return false;
            }
            if (safe() || profile.readOnly() || !resumed || editingHome || phone != null
                    || !options(action).containsKey(value)) return false;
            return action != RoutineEngine.Action.WALLPAPER || (!profile.enabled("lucentNightWallpaper",false)
                    && "off".equals(profile.get("lucentRotation","off")));
        }

        public boolean apply(RoutineEngine.Action action, String value) {
            if (!canApply(action,value)) return false;
            try {
                switch (action) {
                    case SPACE:
                        LocalSpaces spaces = new LocalSpaces(MainActivity.this);
                        int id = Integer.parseInt(value);
                        if (spaces.currentId() == id) return true;
                        if (!spaces.select(id)) return false;
                        recreate();
                        return true;
                    case LAYOUT: return activateComposition(value);
                    case THEME: profile.applyAppearance(themes.get(value)); break;
                    case WALLPAPER:
                        profile.set("wallpaper", value);
                        break;
                    case AMBIENT: profile.set("lucentAmbientStyle",value); break;
                    case CONTROL_SHORTCUT:
                        List<String> shortcuts = profile.list("lucentControlApps");
                        shortcuts.remove(value);
                        shortcuts.add(0,value);
                        profile.setList("lucentControlApps",shortcuts);
                        break;
                    default: return false;
                }
                if ("home".equals(page)) render("home", currentFocus());
                return true;
            } catch (Exception invalid) { return false; }
        }
    };

    private void showRoutines() {
        if (phone != null) { managePhone(); return; }
        if (!safe() && !editingHome) RoutineEditor.show(this,rtl(),routines,routineHost);
    }

    private final Runnable routineCheck = () -> {
        if (returnedPackage != null && (SystemClock.elapsedRealtime() > returnDeadline
                || !LocalSpaces.suffix(this).equals(launchScope))) returnedPackage = null;
        if (!phoneClosing && resumed && hasWindowFocus() && "home".equals(page) && isLucent() && !safe()
                && !editingHome && phone == null && layoutPreview == null && previewPreset == null
                && !lucentExpanded && routines != null && routines.hasAutomaticRules()) {
            String event = returnedPackage;
            returnedPackage = null;
            if (event != null && routineHost.apps().containsKey(event)) {
                RoutineEngine.Result result = routines.evaluateReturn(event,routineHost.snapshot(),
                        routineHost::apply,routineHost::canApply);
                if (result != RoutineEngine.Result.NONE && !LocalSpaces.suffix(this).equals(launchScope)) return;
            }
            routines.evaluate(routineHost.snapshot(),routineHost::apply,routineHost::canApply);
        }
    };

    private void importExtension(String raw) {
        if (safe() || editingHome || phone != null) return;
        ExtensionManager.importPackage(this, rtl(), raw, this::extensions, this::styleLucentDialog);
    }

    private void extensions() {
        if (phone != null) { managePhone(); return; }
        if (safe() || editingHome) return;
        String target=LocalSpaces.suffix(this);
        ExtensionManager.show(this, rtl(), () -> pickJson(IMPORT_EXTENSION), item->applyExtension(item,target), this::styleLucentDialog);
    }

    private boolean extensionReady(String scope,String id,int version) {
        return !curtain && !isFinishing() && !isDestroyed() && !safe() && resumed && !editingHome && phone == null && phonePreview == null
                && scope.equals(LocalProfiles.suffix(this)) && new ExtensionOptions(this).allowed(id) && new ExtensionRegistry(this).isEnabled(id,version);
    }

    private void addExtensionCommands(List<CommandPalette.Item> catalog) {
        String scope = LocalProfiles.suffix(this);
        try {
            Map<String,Integer> counts = new HashMap<>();
            ExtensionOptions options=new ExtensionOptions(this);
            for (ExtensionRegistry.SearchAlias alias : new ExtensionRegistry(this).searchAliases()) {
                if (!options.allowed(alias.sourceId)) continue;
                int index = counts.getOrDefault(alias.sourceId,0);
                counts.put(alias.sourceId,index+1);
                String id = "extension/"+alias.sourceId+"/"+alias.sourceVersion+"/"+index;
                String label = alias.destination.title(rtl())+"  ·  "+alias.phrase(rtl());
                catalog.add(new CommandPalette.Item(id,t("Extensions","הרחבות"),label,
                        alias.phrase+" "+alias.phraseHe,() -> {
                    if (!extensionReady(scope,alias.sourceId,alias.sourceVersion)) return;
                    switch (alias.destination) {
                        case SPACES: case GALLERY: spacePicker(); break;
                        case ROUTINES: showRoutines(); break;
                        case EDITOR: beginHomeEdit(); break;
                        case SERVER_STATUS: serverHealth(); break;
                        case HOME_ASSISTANT: homeAssistant(); break;
                        case RECOVERY: recoveryCenter(); break;
                        case MUSIC: musicStage(); break;
                    }
                }));
            }
        } catch (org.json.JSONException unavailable) { /* Built-in commands stay available during recovery. */ }
    }

    private void reviewIntegrations(ExtensionRegistry.Package item) throws org.json.JSONException {
        String scope = LocalProfiles.suffix(this);
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        for (ExtensionRegistry.IntegrationOperation op : ExtensionRegistry.integrationShortcuts(item)) {
            labels.add(op.title(rtl()));
            actions.add(() -> {
                if (!extensionReady(scope,item.id,item.version)) return;
                switch (op) {
                    case SERVER_STATUS: serverHealth(); break;
                    case HOME_ASSISTANT: homeAssistant(); break;
                    case MUSIC: musicStage(); break;
                    case JELLYFIN_CONNECTION: jellyfin.configure(this::refreshMedia); break;
                }
            });
        }
        menu(t("Review a connection","בדיקת חיבור")+"  ·  "+item.title(rtl()),labels,actions);
    }

    private void applyExtension(ExtensionRegistry.Package item) {
        applyExtension(item,LocalSpaces.suffix(this));
    }

    private void applyExtension(ExtensionRegistry.Package item,String target) {
        java.util.function.BooleanSupplier fresh=()->{
            boolean ready=item.enabled && resumed && !isDestroyed() && !isFinishing() && libraryAvailable()
                    && phone==null && target.equals(LocalSpaces.suffix(this))
                    && new ExtensionOptions(this).allowed(item.id)
                    && ExtensionDocument.current(new ExtensionRegistry(this),item)!=null;
            if (!ready && !isDestroyed()) toast(t("Extension or Space changed. Please review again.",
                    "ההרחבה או המרחב השתנו. יש לבדוק שוב."));
            return ready;
        };
        if (!fresh.getAsBoolean()) return;
        try {
            switch (item.type) {
                case "artwork":
                    String design=PackDesign.read(item.payload).json().toString();
                    AlertDialog style=new AlertDialog.Builder(this).setTitle(item.title(rtl()))
                            .setMessage(t("Use this design for app tiles in this Space? Custom banners are kept. Restore original artwork in Appearance.",
                                    "להחיל את העיצוב על אריחי היישומים במרחב הזה? כרזות אישיות נשמרות. ניתן לשחזר את המקור בהגדרות המראה."))
                            .setNegativeButton(t("Cancel","ביטול"),null)
                            .setPositiveButton(t("Apply","החלה"),(d,w)->{
                                if (!fresh.getAsBoolean()) return;
                                profile.set(PackDesign.KEY,design);scanApps();render("home","nav:home");
                            }).show();
                    styleLucentDialog(style);
                    style.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
                    break;
                case "integrations": reviewIntegrations(item); break;
                case "routine":
                    RoutineEditor.openTemplate(this,rtl(),routines,routineHost,ExtensionRegistry.routineTemplate(item,rtl()),fresh);
                    break;
                case "space":
                    createSpace(new LocalSpaces(this),SpacePreset.valueOf(item.payload.getString("preset")),fresh);
                    break;
                case "wallpapers":
                    org.json.JSONArray walls = item.payload.getJSONArray("wallpapers");
                    List<String> names = new ArrayList<>();
                    List<Runnable> choices = new ArrayList<>();
                    Map<String,String> labels = routineHost.options(RoutineEngine.Action.WALLPAPER);
                    for (int i=0; i<walls.length(); i++) {
                        String id = walls.getString(i);
                        names.add(labels.getOrDefault(id,t("Stillwater","אגם שקט")));
                        choices.add(() -> {
                            if (!fresh.getAsBoolean()) return;
                            try {
                                JSONObject updated = new JSONObject(profile.json()).put("wallpaper",id)
                                        .put("liveLight",item.payload.optString("light","off")).put("wallMotion","off")
                                        .put("lucentRotation","off").put("lucentNightWallpaper",false);
                                profile.importJson(updated.toString());
                                render("home",null);
                            } catch (org.json.JSONException invalid) { toast(t("Cannot save wallpaper","שמירת הטפט נכשלה")); }
                        });
                    }
                    menu(t("Choose a wallpaper · replaces rotation","בחירת טפט · מבטלת החלפה אוטומטית"),names,choices);
                    break;
                case "controls":
                    org.json.JSONArray tiles = item.payload.getJSONArray("tiles");
                    org.json.JSONArray wide = item.payload.getJSONArray("wide");
                    List<String> available = new ArrayList<>(), large = new ArrayList<>(), descriptions = new ArrayList<>();
                    for (int i=0; i<tiles.length(); i++) {
                        String key = tiles.getString(i);
                        int index = Arrays.asList(QUICK_KEYS).indexOf(key);
                        if (index >= 0 && quickAvailable(index)) {
                            available.add(key);
                            descriptions.add(quickLabel(key));
                        }
                    }
                    for (int i=0;i<wide.length();i++) if (available.contains(wide.getString(i))) large.add(wide.getString(i));
                    if (available.isEmpty()) { toast(t("No supported tiles","אין אריחים נתמכים")); return; }
                    AlertDialog confirm = new AlertDialog.Builder(this)
                            .setTitle(t("Replace Quick controls tiles?", "להחליף את אריחי הבקרה המהירה?"))
                            .setMessage(TextUtils.join("   ·   ",descriptions))
                            .setNegativeButton(t("Cancel","ביטול"),null)
                            .setPositiveButton(t("Apply","החלה"),(d,w) -> {
                                if (!fresh.getAsBoolean()) return;
                                try {
                                    profile.importJson(new JSONObject(profile.json())
                                            .put("controlTiles",new org.json.JSONArray(available))
                                            .put("wideTiles",new org.json.JSONArray(large))
                                            .put("tileOrderCustom",true).put("controlCatalog",false).toString());
                                    showControlCenter();
                                } catch (org.json.JSONException invalid) { toast(t("Cannot save tiles","שמירת האריחים נכשלה")); }
                            }).show();
                    styleLucentDialog(confirm);
                    confirm.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
                    break;
                case "theme":
                    profile.applyAppearance(item.payload);
                    render("home",null);
                    break;
                case "ambient":
                    profile.set("lucentAmbientStyle",item.payload.getString("style"));
                    showAmbient();
                    break;
                case "widgets":
                    HomeLayouts.Layout next = HomeLayouts.Layout.read(item.payload);
                    HomeLayouts.Layout existing = currentComposition();
                    if (existing != null) {
                        next.apps.addAll(existing.apps);
                        next.customDock = existing.customDock;
                        next.dockTop = existing.dockTop;
                        next.dockScale = existing.dockScale;
                        next.dockStyle = existing.dockStyle;
                        next.navigationBottom = existing.navigationBottom;
                        next.clockStart = existing.clockStart;
                    }
                    String suggested = rtl() ? item.nameHe : item.name;
                    textPrompt(t("Save as new layout", "שמירה כפריסה חדשה"),suggested,32,name -> {
                        if (!fresh.getAsBoolean()) return;
                        if (compositions.save(name,next,false)) activateComposition(name);
                        else toast(t("Choose a unique name or free a layout slot","בחרו שם ייחודי או פנו מקום לפריסה"));
                    });
                    break;
            }
        } catch (Exception invalid) { toast(t("Unable to apply extension","לא ניתן להחיל את ההרחבה")); }
    }

    private void pickJson(int request) {
        portableScope=LocalSpaces.suffix(this);
        openDocument(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
                .addCategory(Intent.CATEGORY_OPENABLE), request);
    }

    private void portableDocument(int request, Uri uri) {
        if (!"content".equals(uri.getScheme()) || safe() || editingHome || phone != null) {
            spaceError();
            return;
        }
        LocalSpaces spaces = new LocalSpaces(this);
        String scope = LocalSpaces.suffix(this);
        HomeLayouts.Layout current = currentComposition();
        String exported;
        try { exported = request == EXPORT_SPACE ? spaces.exportCurrent(resolvedDock(current,true)) : null; }
        catch (Exception invalid) { spaceError(); return; }
        worker.execute(() -> {
            try {
                if (exported != null) {
                    try (OutputStream out = getContentResolver().openOutputStream(uri,"wt")) {
                        if (out == null) throw new IOException();
                        out.write(exported.getBytes(StandardCharsets.UTF_8));
                    }
                    handler.post(() -> toast(t("Space exported","המרחב יוצא")));
                    return;
                }
                String raw;
                if (request==IMPORT_EXTENSION) {
                    try (InputStream stream=getContentResolver().openInputStream(uri)) { raw=ExtensionDocument.read(stream); }
                } else raw=readSettings(getContentResolver().openInputStream(uri));
                SpaceTransfer transfer = request == IMPORT_SPACE ? SpaceTransfer.read(raw) : null;
                handler.post(() -> {
                    if (isDestroyed() || isFinishing() || !scope.equals(LocalSpaces.suffix(this))) return;
                    if (transfer == null) {
                        importExtension(raw);
                        return;
                    }
                    String title = t("New Space", "מרחב חדש") + "   ·   " + transfer.layout.modules.size()
                            + t(" widgets"," רכיבים");
                    textPrompt(title,transfer.name,LocalSpaces.MAX_NAME_LENGTH,name -> {
                        if (name.isEmpty() || !spaces.importNew(name,raw)) spaceError();
                        else recreate();
                    });
                });
            } catch (Exception invalid) {
                if (request==IMPORT_EXTENSION && (invalid instanceof java.nio.charset.CharacterCodingException
                        || "Package size".equals(invalid.getMessage()))) {
                    handler.post(()->toast(t("Choose UTF-8 JSON up to 16 KiB","בחרו קובץ JSON בקידוד UTF-8 עד 16 ק״ב")));
                    return;
                }
                handler.post(() -> toast(t("Unable to read or write this document","לא ניתן לקרוא או לכתוב את המסמך")));
            }
        });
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
        if (curtain) return;
        if (request==GalleryBackupCenter.IMPORT || request==GalleryBackupCenter.EXPORT) {
            String scope=galleryDocumentScope;
            galleryDocumentScope=null;
            if (result==RESULT_OK && data!=null && data.getData()!=null) {
                if (gallerySession() && LocalSpaces.suffix(this).equals(scope))
                    galleryBackupCenter().document(request,data.getData());
                else toast(t("The active Space or session changed","המרחב הפעיל או החיבור השתנו"));
            }
            return;
        }
        if (request==IMPORT_THEME || request==EXPORT_THEME) {
            String scope=themeDocumentScope,name=themeExportName;
            themeDocumentScope=themeExportName=null;
            Uri document=data==null?null:data.getData();
            if (result==RESULT_OK && document!=null && "content".equals(document.getScheme())
                    && libraryAvailable() && LocalSpaces.suffix(this).equals(scope)) {
                if (request==IMPORT_THEME) importLucentTheme(document);
                else if (name!=null) writeThemeFile(document,name);
            }
            return;
        }
        if (request==IMPORT_PHOTOS || request==EXPORT_PHOTO) {
            String scope=photoScope,selection=photoSelection;
            photoScope=photoSelection=null;
            if (result==RESULT_OK && data!=null && selection!=null && LocalSpaces.suffix(this).equals(scope)
                    && libraryAvailable()) {
                if (request==IMPORT_PHOTOS) importPhotos(data,selection);
                else if (data.getData()!=null) exportPhoto(data.getData(),selection);
            }
            return;
        }
        if (request==IMPORT_CLIP) {
            String scope=clipScope;
            clipScope=null;
            if (result==RESULT_OK && data!=null && data.getData()!=null) importClip(data.getData(),scope);
            return;
        }
        if (request == HOME_ROLE) {
            render("launcher", "launcher:nocturne");
            if (result == RESULT_OK && !isDefaultHome()) defaultHomeSettings(false);
            return;
        }
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (request == ProfileBackupCenter.IMPORT || request == ProfileBackupCenter.EXPORT) {
            boolean match = LocalProfiles.suffix(this).equals(profileDocumentScope);
            profileDocumentScope = null;
            if (match && !editingHome && phone == null && phonePreview == null)
                profileBackupCenter().document(request,uri);
            else toast(t("The active profile or session changed","הפרופיל הפעיל או החיבור השתנו"));
            return;
        }
        if (request == IMPORT_SPACE || request == EXPORT_SPACE || request == IMPORT_EXTENSION) {
            if (request!=EXPORT_SPACE && !LocalSpaces.suffix(this).equals(portableScope)) {spaceError();return;}
            portableScope=null;
            portableDocument(request,uri);
            return;
        }
        if (request == IMPORT_FOLDER_ART) {
            String name = artworkTarget;
            artworkTarget = null;
            if (name != null) importFolderArtwork(name, uri);
            return;
        }
        if (request == IMPORT_APP_ART) {
            String id = artworkTarget;
            artworkTarget = null;
            if (id != null) worker.execute(() -> {
                try {
                    LocalArtwork.importApp(this, id, uri);
                    handler.post(() -> {
                        if (isDestroyed()) return;
                        scanApps();
                        toast(t("App artwork updated", "תמונת האפליקציה עודכנה"));
                    });
                } catch (IOException | RuntimeException invalid) {
                    handler.post(() -> toast(t("Could not open that image", "לא ניתן לפתוח את התמונה")));
                }
            });

        } else if (request == LUCENT_WALLPAPER) {
            importLucentWallpaper(uri);
        } else if (request == EXPORT) {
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
                    context.getSharedPreferences("nocturne_ui" + LocalSpaces.suffix(context), Context.MODE_PRIVATE).edit()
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
        if (!resumed || phone != null || safe() || !"home".equals(page)) return;
        String delay = profile.get("ambient", "off");
        if (Arrays.asList("5", "15", "30").contains(delay)) {
            handler.postDelayed(ambientTimer, Integer.parseInt(delay) * 60_000L);
        }
    }

    private void showAmbient() {
        if (resumed) render("ambient", null);
    }

    private void ambientStudio() {
        if (phone!=null) {managePhone();return;}
        if (!libraryAvailable()) return;
        new AmbientStudio(this,profile,rtl(),new AmbientStudio.Host(){
            @Override public void choose(String title,List<String> labels,List<Runnable> actions) {
                menu(title,labels,actions);
            }
            @Override public void preview() { showAmbient(); }
            @Override public void slides() { AmbientSlideshow.configure(MainActivity.this,profile,rtl(),MainActivity.this::styleLucentDialog); }
            @Override public String module(String key) { return personalWidgetLabel(key); }
            @Override public boolean available() { return libraryAvailable() && phone==null; }
        }).open();
    }

    private boolean ambientAgenda() {
        return "ambient".equals(page) && ambientScene!=null && ("calendar".equals(ambientScene.plan.style)
                || "dashboard".equals(ambientScene.plan.style) && ambientScene.plan.cards.contains("calendar"));
    }

    private LucentWidget ambientCard(String key,int width,int height) {
        String label="ram".equals(key)?t("Available memory","זיכרון פנוי"):personalWidgetLabel("note".equals(key)?"text":key);
        LucentWidget card=new LucentWidget(this,profile,label,width,height,false,rtl(),false,accent());
        card.refreshEvery("60");
        HomeLayouts.Layout layout=currentComposition();
        switch (key) {
            case "playing":
                if (profile.enabled("lucentIslandPrivacy",false)) card.empty(t("Playback details hidden","פרטי הניגון מוסתרים"));
                else card.playing(null);
                break;
            case "weather":
                if (weather==null) weather=new LucentWeather(this);
                card.weather(weather,"weather");break;
            case "calendar":card.agenda(homeAgenda,hasCalendarPermission());break;
            case "analog":card.analog();break;
            case "network":card.network();break;
            case "server":card.serverStatus();break;
            case "storage":case "ram":card.capacity("storage".equals(key));break;
            case "note":card.note(layout==null?"":layout.note);break;
            case "countdown":card.countdown(layout==null?"":layout.countdown);break;
            default:card.empty(t("Unavailable","לא זמין"));
        }
        return card;
    }

    private void renderAmbient() {
        handler.removeCallbacks(ambientTimer);
        AmbientPlan plan=new AmbientPlan(profile,minuteNow(),lowEffects() || videoMemoryPressure);
        ambientScene=new AmbientScene(this,profile,worker,plan,rtl(),isLucent()&&!safe(),"zenith".equals(preset()),
                animationMs()>0,new AmbientScene.Host(){
                    @Override public void wallpaper(FrameLayout canvas) { installLucentWallpaper(canvas); }
                    @Override public LucentWidget card(String key,int width,int height) { return ambientCard(key,width,height); }
                });
        clock=ambientScene.clock;
        date=ambientScene.date;
        setContentView(ambientScene.canvas);
        ambientScene.canvas.requestFocus();
        if (ambientAgenda()) refreshHomeAgenda();
        updateClock();
    }

    private void updateClock() {
        handler.removeCallbacks(clockUpdate);
        if (date != null) date.setText(dateString());
        if (heroArt != null) heroArt.updatePalette(heroArt.getWidth(), heroArt.getHeight());
        if (lucentClockDate != null) lucentClockDate.setText(new SimpleDateFormat("EEE, d MMM", locale()).format(new Date()));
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
            if (ambientScene!=null && "ambient".equals(page)) {
                if (resumed && !ambientScene.plan.style.equals(AmbientPlan.style(profile,minuteNow()))) {
                    render("ambient",null);return;
                }
                ambientScene.shift(System.currentTimeMillis()/60000L);
                if (resumed && ambientAgenda()) refreshHomeAgenda();
            }
        }
        if (status != null && status.isAttachedToWindow()) status.setText(network());
        boolean scheduleSet = currentPeriod!=period() || !appliedSchedule.isEmpty() || !profile.get(PERIOD_KEYS[period()],"").isEmpty();
        if (resumed && useThemeSchedule() && profile.scheduleAppearance(true,minuteNow())) {
            render(page,currentFocus());
            return;
        }
        if (resumed && !editingHome && phonePreview==null && scheduleSet && refreshCompositionSchedule()
                && "home".equals(page) && isLucent() && !safe()) {
            render("home", currentFocus());
            return;
        }
        if (resumed && !editingHome && phonePreview==null && "home".equals(page) && isLucent() && !safe()
                && (profile.enabled("lucentNightWallpaper", false) || !"off".equals(profile.get("lucentRotation","off"))) && activeWallpaperKey != null
                && !activeWallpaperKey.equals(effectiveLucentWallpaper())) {
            render("home", currentFocus());
            return;
        }
        handler.removeCallbacks(routineCheck);
        if (resumed && routines != null && routines.hasAutomaticRules()) handler.postDelayed(routineCheck, 800);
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
        text.setTextColor(lucentTextColor(color));
        TypographyStudio.apply(text,profile,sp,bold);
        if (sp>=15 && "soft".equals(profile.get("lucentShadow","none"))) text.setShadowLayer(dp(3),0,dp(1),0x62000000);
        return text;
    }

    private int lucentTextColor(int color) {
        if (profile != null && isLucent() && !safe() && TypographyStudio.highContrast(profile))
            return TypographyStudio.contrastColor(lucentLight);
        if (palette!=null && palette.text) {
            if (color==WHITE) return palette.primary;
            if (color==SUBTLE || color==0xffdce7f5) return palette.secondary;
        }
        if (!lucentLight) return color;
        return color == SUBTLE || color == 0xffdce7f5 ? 0xff40505a : 0xff14222b;
    }

    private void playConfirmation() {
        if (isLucent() && !safe()) sounds.confirmation(profile);
    }

    private void soundStudio() {
        sounds.show(this, rtl(), profile, this::styleLucentDialog);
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
        focusStroke(selected,1.5f,accent());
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
            focusStroke(ring,2,accent());
            StateListDrawable foreground = new StateListDrawable();
            foreground.addState(new int[]{android.R.attr.state_focused}, ring);
            foreground.addState(new int[]{}, shape(Color.TRANSPARENT, radius));
            view.setForeground(foreground);
        }
        view.setOnClickListener(v -> {
            playConfirmation();
            onClick.run();
        });
        view.setOnFocusChangeListener((v, focused) -> {
            if (focused && "home".equals(page) && !id.startsWith("panel:")) {
                homeFocus = id;
                App app = focusApps.get(id);
                if (app != null && zenithStage != null) setZenithFocus(app, true);
                if (app != null && eclipseTitle != null) {
                    if (!app.label.contentEquals(eclipseTitle.getText())) {
                        eclipseTitle.animate().cancel();
                        eclipseTitle.setText(app.label);
                        if (animationMs() > 0) {
                            eclipseTitle.setAlpha(.67f);
                            eclipseTitle.animate().alpha(1f).setDuration(motionDuration(135)).start();
                        } else eclipseTitle.setAlpha(1f);
                    }
                    if (eclipseSky != null) eclipseSky.setLight(eclipseLight(app));
                }
                if (backdrop != null && !"hero:featured".equals(id)) {
                    Jellyfin.Item item = focusMedia.get(id);
                    previewItem = item == null ? featuredItem : item;
                    if (focusedTitle != null && previewItem != null) focusedTitle.setText(previewItem.title);
                    backdrop.show(jellyfin, previewItem, motionDuration("cinematic".equals(profile.get("motionProfile", "balanced"))
                            ? 350 : 160));
                }
            }
            if (!scaling) return;
            int duration = animationMs();
            float size = focused && duration > 0
                    ? ("cinematic".equals(profile.get("motionProfile", "balanced")) ? 1.052f : 1.035f) : 1f;
            v.animate().cancel();
            if (duration == 0) {
                v.setScaleX(size);
                v.setScaleY(size);
            } else {
                v.animate().scaleX(size).scaleY(size).setDuration(duration)
                        .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
            }
            v.setTranslationZ(focused && "cinematic".equals(profile.get("motionProfile", "balanced")) ? dp(2) : 0);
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

    private StateListDrawable lucentActionStyle() {
        StateListDrawable states = new StateListDrawable();
        GradientDrawable focus = shape(lucentLight ? 0xffe8eff4 : 0xff344c60, 14);
        focusStroke(focus,1,lucentLight ? 0xff567383 : 0xff9aafbf);
        states.addState(new int[]{android.R.attr.state_focused}, focus);
        states.addState(new int[]{}, shape(lucentLight ? 0x78ffffff : 0x57121e25, 14));
        return states;
    }

    private void animateLucentOverlay(View panel, View origin) {
        if (animationMs() <= 0 || origin == null || !origin.isAttachedToWindow()) return;
        int[] start = new int[2];
        origin.getLocationOnScreen(start);
        start[0] += origin.getWidth() / 2;
        start[1] += origin.getHeight() / 2;
        panel.post(() -> {
            if (!panel.isAttachedToWindow() || panel.getWidth() == 0) return;
            int[] end = new int[2];
            panel.getLocationOnScreen(end);
            panel.setPivotX(Math.max(0, Math.min(panel.getWidth(), start[0] - end[0])));
            panel.setPivotY(Math.max(0, Math.min(panel.getHeight(), start[1] - end[1])));
            panel.setScaleX(.93f);
            panel.setScaleY(.93f);
            panel.setAlpha(.85f);
            panel.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(motionDuration(265))
                    .setInterpolator(LucentRail.SETTLE).start();
        });
    }

    private void styleLucentDialog(AlertDialog dialog) {
        android.view.Window surface = dialog.getWindow();
        if (!isLucent() || safe() || surface == null) return;
        View decor = surface.getDecorView();
        decor.setLayoutDirection(rtl() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        int titleId = getResources().getIdentifier("alertTitle","id","android");
        View heading = titleId == 0 ? null : decor.findViewById(titleId);
        if (heading instanceof TextView) {
            heading.setLayoutDirection(decor.getLayoutDirection());
            heading.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            ((TextView)heading).setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            ViewGroup.LayoutParams titleParams = heading.getLayoutParams();
            if (titleParams != null) {
                titleParams.width = ViewGroup.LayoutParams.MATCH_PARENT;
                heading.setLayoutParams(titleParams);
            }
        }
        surface.setBackgroundDrawable(lucentLight ? shape(0xfff3f1ed,24)
                : new android.graphics.drawable.LayerDrawable(new Drawable[]{lucentGlass(decor,24,true),
                        shape(0x98101d2e,24)}));
        WindowManager.LayoutParams attributes = surface.getAttributes();
        attributes.dimAmount = .28f;
        surface.setAttributes(attributes);
        if(dialog.getListView()!=null){
            android.widget.ListView rows=dialog.getListView();
            rows.setDivider(null);
            rows.setPadding(dp(8),dp(6),dp(8),dp(6));
            rows.setClipToPadding(false);
            if (rows.getCount()>6) {
                int max=dp(Math.max(230,getResources().getConfiguration().screenHeightDp-52));
                decor.post(()->{
                    if (dialog.isShowing() && decor.getHeight()>max) surface.setLayout(surface.getAttributes().width,max);
                });
            }
        }
        if (lucentLight) {
            tintLucentDialog(decor);
            if (dialog.getListView() != null) dialog.getListView().setOnHierarchyChangeListener(
                    new ViewGroup.OnHierarchyChangeListener() {
                        @Override public void onChildViewAdded(View parent, View child) { tintLucentDialog(child); }
                        @Override public void onChildViewRemoved(View parent, View child) {}
                    });
        }
        if (dialog.getListView() != null) dialog.getListView().setSelector(
                shape(lucentLight ? 0xffdbe6ed : 0xff405b76, 12));
    }

    private void tintLucentDialog(View view) {
        if (view instanceof TextView) {
            ((TextView) view).setTextColor(lucentTextColor(WHITE));
            ((TextView) view).setHintTextColor(lucentTextColor(SUBTLE));
        }
        if (view instanceof ViewGroup) {
            ViewGroup children = (ViewGroup) view;
            for (int i = 0; i < children.getChildCount(); i++) tintLucentDialog(children.getChildAt(i));
        }
    }

    private void alert(String title, String message) {
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(title).setMessage(message)
                .setPositiveButton(t("OK", "אישור"), null).show();
        styleLucentDialog(dialog);
    }

    private void menu(String title, List<String> labels, List<Runnable> actions) {
        View origin = getCurrentFocus();
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(title).setItems(labels.toArray(new String[0]),
                (window, index) -> actions.get(index).run()).setNegativeButton(t("Cancel", "ביטול"), null).create();
        dialog.setOnShowListener(window -> {
            android.view.Window surface = dialog.getWindow();
            if (surface == null) return;
            View decor = surface.getDecorView();
            decor.setLayoutDirection(rtl() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
            if (isLucent() && !safe()) {
                styleLucentDialog(dialog);
                surface.setLayout(dp(Math.min(450, getResources().getConfiguration().screenWidthDp - 55)), -2);
                animateLucentOverlay(decor, origin);
            } else if ("zenith".equals(preset()) && "home".equals(page)) {
                surface.setBackgroundDrawable(shape(0xff272015, 8));
                surface.setLayout(dp(385), -2);
                surface.setGravity(Gravity.CENTER_VERTICAL | (rtl() ? Gravity.LEFT : Gravity.RIGHT));
                WindowManager.LayoutParams attributes = surface.getAttributes();
                attributes.x = dp(38);
                surface.setAttributes(attributes);
                dialog.getListView().setSelector(shape(0xff625036, 3));
                if (animationMs() > 0) {
                    decor.setAlpha(0f);
                    decor.setTranslationX(dp(rtl() ? -15 : 15));
                    decor.animate().alpha(1f).translationX(0f).setDuration(motionDuration(170)).start();
                }
            } else {
                dialog.getListView().setSelector(shape(blend(0xff22334b, accent(), .23f), 6));
            }
        });
        dialog.show();
    }
}
