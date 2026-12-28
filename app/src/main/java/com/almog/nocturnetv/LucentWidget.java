package com.almog.nocturnetv;

import android.animation.ValueAnimator;
import android.app.ActivityManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiInfo;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.StatFs;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * Native Home module with a fixed external footprint. Only the inner content changes.
 * Previews use the same rendering path but never start network requests or observers.
 */
final class LucentWidget extends LinearLayout {
    final int widthDp, heightDp;
    private final String title;
    private final Profile profile;
    private final boolean preview, he, light, roomy, tall, wide;
    private final int primary, secondary, tint;
    private final Locale locale;
    private Runnable appear, disappear;
    private boolean observing;

    LucentWidget(Context context, Profile profile, String title, int width, int height, boolean preview,
                 boolean he, boolean light, int accent) {
        super(context);
        this.profile = profile;
        this.title = title;
        this.widthDp = width;
        this.heightDp = height;
        this.preview = preview;
        this.he = he;
        this.light = light;
        roomy = height >= 96;
        tall = height >= 132;
        wide = width >= 220;
        locale = he ? Locale.forLanguageTag("he-IL") : Locale.ENGLISH;
        primary = light ? 0xff14222b : 0xfff1f6fc;
        secondary = light ? 0xff40505a : 0xffc3d3df;
        tint = light ? 0xff235571 : accent;
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setLayoutDirection(he ? LAYOUT_DIRECTION_RTL : LAYOUT_DIRECTION_LTR);
        int x = dp(wide ? 15 : 11), y = dp(roomy ? 9 : 6);
        setPaddingRelative(x, y, x, y);
    }

    private String t(String english, String hebrew) { return he ? hebrew : english; }
    private int dp(float dp) { return Math.round(dp * getResources().getDisplayMetrics().density); }

    private void watch(Runnable start, Runnable stop) {
        if (preview) return;
        appear = start;
        disappear = stop;
    }

    @Override public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        if (visible && !observing && appear != null) {
            observing = true;
            appear.run();
        } else if (!visible) suspend();
    }

    @Override protected void onDetachedFromWindow() {
        suspend();
        super.onDetachedFromWindow();
    }

    private void suspend() {
        if (!observing) return;
        observing = false;
        disappear.run();
    }

    private void timed(Runnable refresh, long interval) {
        refresh.run();
        Runnable tick = new Runnable() {
            @Override public void run() {
                if (!observing) return;
                refresh.run();
                schedule();
            }
            private void schedule() {
                long now = System.currentTimeMillis();
                long next = interval == 0
                        ? LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        : now - now % interval + interval;
                postDelayed(this, Math.max(250, next - now + 100));
            }
        };
        watch(() -> post(tick), () -> removeCallbacks(tick));
    }

    private TextView line(CharSequence value, int size, int color, boolean medium) {
        TextView text = new TextView(getContext());
        text.setText(value);
        TypographyStudio.applyWidget(text,profile,size,medium);
        text.setTextColor(TypographyStudio.highContrast(profile) ? TypographyStudio.contrastColor(light) : color);
        text.setIncludeFontPadding(false);
        text.setSingleLine(true);
        text.setEllipsize(TextUtils.TruncateAt.END);
        text.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        text.setTextAlignment(TEXT_ALIGNMENT_VIEW_START);
        return text;
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(HORIZONTAL);
        row.setBaselineAligned(false);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private LinearLayout column() {
        LinearLayout column = new LinearLayout(getContext());
        column.setOrientation(VERTICAL);
        column.setGravity(Gravity.CENTER_VERTICAL);
        return column;
    }

    private TextView detail(String label) { return line(label, roomy ? 13 : 11, secondary, false); }
    private TextView heading(String label) { return line(label, roomy ? 13 : 11, tint, true); }
    private TextView value(String text) { return line(text, roomy ? 20 : 15, primary, true); }

    private long refreshMillis;
    void refreshEvery(String seconds) {
        if (HomeLayouts.Layout.SECONDS.contains(seconds)) refreshMillis=Long.parseLong(seconds)*1000;
    }
    private long frequency(long fallback) { return refreshMillis==0 ? fallback : refreshMillis; }

    void actionSummary(String valueText, String hint) {
        addView(heading(title));
        addView(value(valueText));
        if (roomy && !hint.isEmpty()) addView(detail(hint));
    }

    void serverStatus() {
        timed(() -> {
            removeAllViews();
            addView(heading(title));
            String last = ServerHealth.lastStatus(getContext(),he);
            TextView status = line(last,wide ? 15 : 13,primary,true);
            status.setSingleLine(false);
            status.setMaxLines(2);
            addView(status);
            if (roomy) addView(detail(t("Open local endpoints","פתיחת כתובות מקומיות")));
        },frequency(5000));
    }

    void localAddress() {
        timed(() -> {
            removeAllViews();
            String found = null;
            try {
                ConnectivityManager manager = getContext().getSystemService(ConnectivityManager.class);
                Network active = manager == null ? null : manager.getActiveNetwork();
                android.net.LinkProperties link = active == null ? null : manager.getLinkProperties(active);
                if (link!=null) for (android.net.LinkAddress item : link.getLinkAddresses()) {
                    java.net.InetAddress address = item.getAddress();
                    if (address instanceof java.net.Inet4Address && !address.isLoopbackAddress()
                            && !address.isLinkLocalAddress()) { found = address.getHostAddress(); break; }
                }
            } catch (SecurityException ignored) { }
            if (found == null) empty(t("No local IPv4 address","אין כתובת IPv4 מקומית"));
            else {
                addView(heading(title));
                TextView address = line(found,wide ? 19 : 14,primary,true);
                address.setTextDirection(TEXT_DIRECTION_LTR);
                addView(address);
                if (roomy) addView(detail(t("Active network","הרשת הפעילה")));
            }
        },frequency(30000));
    }

    void cpu() {
        int count = Runtime.getRuntime().availableProcessors();
        String architecture = Build.SUPPORTED_ABIS.length==0 ? "" : Build.SUPPORTED_ABIS[0];
        actionSummary(Integer.toString(count)+t(" available CPUs"," מעבדים זמינים"),architecture);
    }

    void photo(android.app.Activity activity,java.util.concurrent.Executor worker, boolean animate) {
        if (preview) { empty(t("Imported wallpapers","טפטים מיובאים")); return; }
        addView(heading(title));
        android.widget.FrameLayout frame = new android.widget.FrameLayout(activity);
        TextView message = detail(t("Import a wallpaper","ייבאו טפט"));
        frame.addView(message);
        AmbientSlideshow slideshow = new AmbientSlideshow(activity,profile,worker,animate,refreshMillis);
        slideshow.setOnPhotoVisible(() -> message.setVisibility(GONE));
        frame.addView(slideshow,new android.widget.FrameLayout.LayoutParams(-1,-1));
        addView(frame,new LayoutParams(-1,0,1));
    }

    void empty(String message) {
        addView(heading(title));
        TextView hint = line(message, roomy ? 15 : 13, primary, true);
        hint.setSingleLine(false);
        hint.setMaxLines(roomy ? 3 : 2);
        addView(hint);
    }

    private ImageView artwork(Drawable icon, int width, int height, boolean crop) {
        ImageView art = new ImageView(getContext());
        styleArtwork(art, width, height, crop);
        art.setImageDrawable(icon);
        return art;
    }

    private void styleArtwork(ImageView art, int width, int height, boolean crop) {
        LayoutParams size = new LayoutParams(dp(width), dp(height));
        size.setMarginEnd(dp(wide ? 9 : 6));
        art.setLayoutParams(size);
        art.setScaleType(crop ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
        GradientDrawable backing = new GradientDrawable();
        backing.setCornerRadius(dp(9));
        backing.setColor(light ? 0x15002540 : 0x2900101a);
        art.setBackground(backing);
        art.setClipToOutline(true);
    }

    private ProgressBar meter(LinearLayout view, double fraction) {
        ProgressBar progress = new ProgressBar(getContext(), null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(1000);
        progress.setProgress((int) Math.min(1000, Math.max(0, fraction * 1000)));
        progress.setProgressTintList(ColorStateList.valueOf(tint));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(light ? 0x38213c4a : 0x30ffffff));
        view.addView(progress, new LayoutParams(-1, dp(roomy ? 9 : 6)));
        return progress;
    }

    void note(String text) {
        if (text.isEmpty()) { empty(t("Add text in Edit Home", "הוסיפו טקסט בעריכת הבית")); return; }
        TextView note = line(text, roomy ? 18 : 14, primary, true);
        note.setSingleLine(false);
        note.setMaxLines(tall ? 5 : roomy ? 3 : 2);
        note.setLineSpacing(dp(2), 1);
        LinearLayout quote = row();
        View rule = new View(getContext());
        rule.setBackgroundColor(tint);
        LayoutParams rail = new LayoutParams(dp(2), -1);
        rail.setMarginEnd(dp(9));
        quote.addView(rule, rail);
        quote.addView(note);
        addView(quote);
    }

    void analog() {
        LinearLayout face = row();
        int diameter = Math.min(heightDp-20,widthDp/2-10);
        View dial = new View(getContext()) {
            final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                float r = getWidth()/2f;
                canvas.translate(r,r);
                paint.setColor(light ? 0x82ffffff : 0x79001223);
                canvas.drawCircle(0,0,r,paint);
                paint.setStrokeCap(Paint.Cap.ROUND);
                for(int i=0;i<60;i++) {
                    paint.setColor(i%5==0 ? primary : secondary);
                    paint.setStrokeWidth(i%5==0?r*.038f:r*.009f);
                    canvas.drawLine(0,-r*.91f,0,-r*(i%5==0?.80f:.87f),paint);
                    canvas.rotate(6);
                }
                java.time.LocalTime time=java.time.LocalTime.now();
                canvas.save();
                canvas.rotate(30*(time.getHour()%12)+time.getMinute()*.5f);
                paint.setStrokeWidth(r*.085f);paint.setColor(primary);
                canvas.drawLine(0,r*.08f,0,-r*.48f,paint);
                canvas.restore();
                canvas.rotate(6*time.getMinute());
                paint.setStrokeWidth(r*.05f); paint.setColor(tint);
                canvas.drawLine(0,r*.12f,0,-r*.72f,paint);
                canvas.drawCircle(0,0,r*.065f,paint);
            }
        };
        face.addView(dial,new LayoutParams(dp(diameter),dp(diameter)));
        LinearLayout words=column();
        TextView day=heading(""), number=value(""), time=detail("");
        words.addView(day); words.addView(number);
        if(roomy) words.addView(time);
        face.addView(words,new LayoutParams(0,-2,1));
        addView(face);
        timed(()->{
            ZonedDateTime now=ZonedDateTime.now();
            day.setText(now.format(DateTimeFormatter.ofPattern("EEEE",locale)));
            number.setText(now.format(DateTimeFormatter.ofPattern("d MMM",locale)));
            time.setText(android.text.format.DateFormat.getTimeFormat(getContext()).format(new java.util.Date()));
            dial.invalidate();
        },60000);
    }

    void calendarFace(boolean clock, String format) {
        boolean twentyFour = "24".equals(format)
                || (!"12".equals(format) && android.text.format.DateFormat.is24HourFormat(getContext()));
        DateTimeFormatter hour = DateTimeFormatter.ofPattern(twentyFour ? "HH:mm" : "h:mm a", locale);
        DateTimeFormatter date = DateTimeFormatter.ofPattern("EEEE, d MMM", locale);
        if(clock){
            TextView time=line("",roomy?36:25,primary,true),day=detail("");
            time.setTextDirection(TEXT_DIRECTION_LTR);
            addView(time);addView(day);
            timed(()->{
                ZonedDateTime now=ZonedDateTime.now();
                time.setText(now.format(hour));
                day.setText(now.format(date));
            },60000);
        }else{
            LinearLayout group=row(),words=column();
            TextView number=line("",roomy?44:32,tint,true),day=value(""),month=detail("");
            DateTimeFormatter weekday=DateTimeFormatter.ofPattern("EEEE",locale);
            DateTimeFormatter yearMonth=DateTimeFormatter.ofPattern("MMMM yyyy",locale);
            words.setPaddingRelative(dp(9),0,0,0);
            words.addView(day);words.addView(month);
            group.addView(number);group.addView(words);addView(group);
            timed(()->{
                LocalDate now=LocalDate.now();
                number.setText(Integer.toString(now.getDayOfMonth()));
                day.setText(now.format(weekday));
                month.setText(now.format(yearMonth));
            },0);
        }
    }

    void countdown(String date) {
        LocalDate target;
        try { target = LocalDate.parse(date); }
        catch (java.time.DateTimeException missing) {
            empty(t("Set a date in Edit Home", "בחרו תאריך בעריכת הבית"));
            return;
        }
        timed(() -> {
            removeAllViews();
            long days = ChronoUnit.DAYS.between(LocalDate.now(), target);
            addView(heading(target.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale))));
            if (days <= 0) addView(value(days == 0 ? t("Today", "היום") : t("Date reached", "התאריך הגיע")));
            else {
                LinearLayout row = row();
                row.addView(line(Long.toString(days), roomy ? 35 : 22, primary, true));
                TextView label = detail(days == 1 ? t("day left", "יום נותר") : t("days left", "ימים נותרו"));
                label.setPaddingRelative(dp(6), 0, 0, 0);
                row.addView(label);
                addView(row);
            }
        }, 0);
    }

    void agenda(List<GoogleAgenda.Event> events, boolean permitted) {
        if (!permitted) { empty(t("Allow calendar access", "מתן גישה ליומן")); return; }
        if (events == null) { empty(t("Open agenda", "פתיחת היומן")); return; }
        LocalDate today = LocalDate.now();
        int shown = 0;
        for (GoogleAgenda.Event event : events) {
            if (event.day.isBefore(today)) continue;
            String when = event.day.equals(today) ? t("Today", "היום") : event.day.equals(today.plusDays(1))
                    ? t("Tomorrow", "מחר") : event.day.format(DateTimeFormatter.ofPattern("EEE d MMM",locale));
            when += "  ·  " + (event.allDay ? t("All day", "כל היום")
                    : android.text.format.DateFormat.getTimeFormat(getContext()).format(new java.util.Date(event.start)));
            TextView stamp = heading(when);
            if (shown > 0) stamp.setPadding(0, dp(6), 0, 0);
            addView(stamp);
            addView(value(TextUtils.isEmpty(event.title) ? t("Untitled event", "אירוע ללא שם") : event.title));
            if (++shown >= (tall ? 2 : 1)) break;
        }
        if (shown == 0) empty(t("Nothing scheduled", "אין אירועים מתוכננים"));
    }

    void apps(List<Drawable> images, String first, boolean shortcut) {
        LinearLayout row = row();
        int count = Math.min(images.size(), Math.max(1, (widthDp - 16) / (roomy ? 57 : 40)));
        int size = Math.min(roomy ? 50 : 35, (widthDp - 24) / count - 8);
        if (shortcut) {
            int h = Math.min(heightDp - 18, 78);
            row.addView(artwork(images.get(0), wide ? (int) (h * 1.43f) : h, h, false));
            LinearLayout label = column();
            label.addView(heading(title));
            label.addView(value(first));
            row.addView(label);
        } else {
            addView(heading(title + "   " + images.size()));
            row.setPadding(0, dp(3), 0, 0);
            for (int i = 0; i < count; i++) row.addView(artwork(images.get(i), size, size, false));
        }
        addView(row);
        if (tall && !shortcut) addView(detail(first));
    }

    ImageView jellyfin(Jellyfin.Item item, boolean offline) {
        int height = Math.min(heightDp - 17, 90);
        LinearLayout row = row();
        ImageView art = artwork(null, wide ? (int) (height * 1.25f) : 44, height, true);
        row.addView(art);
        LinearLayout details = column();
        details.addView(heading(offline ? t("Offline", "לא מחובר") : title));
        details.addView(value(item.title));
        if (roomy && !TextUtils.isEmpty(item.subtitle)) details.addView(detail(item.subtitle));
        if (item.progress > 0) meter(details, item.progress);
        row.addView(details, new LayoutParams(0, -2, 1));
        addView(row);
        return art;
    }

    private static final long MOVIE_ROTATION_MS = 9_000;
    private MovieRotation movies;

    Runnable movieRotation(List<Jellyfin.Item> items, boolean offline, Jellyfin jellyfin,
                           boolean animate, BooleanSupplier active) {
        List<Jellyfin.Item> distinct = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        if (items != null) for (Jellyfin.Item item : items) {
            if (ids.add(item.id)) distinct.add(item);
        }
        if (distinct.isEmpty()) {
            empty(t("No media available", "אין מדיה זמינה"));
            return null;
        }
        if (preview) {
            jellyfin(distinct.get(0), offline);
            return null;
        }
        movies = new MovieRotation(distinct, offline, jellyfin, animate, active);
        watch(movies::start, movies::stop);
        return movies::open;
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (movies != null) movies.sync();
    }

    private final class MovieRotation implements ViewTreeObserver.OnPreDrawListener {
        private final List<Jellyfin.Item> items;
        private final Jellyfin jellyfin;
        private final boolean animate;
        private final BooleanSupplier active;
        private final Rect visibleBounds = new Rect();
        private final LinearLayout content = row();
        private final LinearLayout caption = column();
        private final TextView name = value("");
        private final TextView subtitle = detail("");
        private final ProgressBar progress;
        private final Runnable tick = this::advance;
        private ImageView art;
        private int position;
        private boolean pending, requested;

        MovieRotation(List<Jellyfin.Item> items, boolean offline, Jellyfin jellyfin,
                      boolean animate, BooleanSupplier active) {
            this.items = items;
            this.jellyfin = jellyfin;
            this.animate = animate;
            this.active = active;
            caption.addView(name);
            if (roomy) caption.addView(subtitle);
            progress = meter(caption, 0);
            LinearLayout details = column();
            details.addView(heading(offline ? t("Offline", "לא מחובר") : title));
            details.addView(caption);
            content.addView(details, new LayoutParams(0, -2, 1));
            bind(false);
            addView(content);
        }

        void open() { jellyfin.show(items.get(position)); }

        void start() {
            getViewTreeObserver().addOnPreDrawListener(this);
            sync();
        }

        void stop() {
            getViewTreeObserver().removeOnPreDrawListener(this);
            freeze();
            // Pending Jellyfin results target this view by tag. An unfilled image can retry on return.
            art.setTag(null);
            requested = art.getDrawable() != null;
        }

        @Override public boolean onPreDraw() {
            sync();
            return true;
        }

        private boolean visible() {
            return observing && hasWindowFocus() && active.getAsBoolean() && getGlobalVisibleRect(visibleBounds);
        }

        void sync() {
            boolean visible = visible();
            if (visible && !requested) {
                requested = true;
                jellyfin.setArtwork(art, items.get(position));
            }
            if (!visible || hasFocus()) {
                freeze();
            } else if (!pending && items.size() > 1) {
                pending = postDelayed(tick, MOVIE_ROTATION_MS);
            }
        }

        private void freeze() {
            if (pending) removeCallbacks(tick);
            pending = false;
            finishFade(caption);
            finishFade(art);
        }

        private void advance() {
            pending = false;
            if (visible() && !hasFocus()) {
                position = (position + 1) % items.size();
                bind(true);
            }
            sync();
        }

        private void bind(boolean transitioning) {
            Jellyfin.Item item = items.get(position);
            if (art != null) {
                art.setTag(null);
                finishFade(art);
                content.removeView(art);
            }
            int height = Math.min(heightDp - 17, 90);
            art = new ImageView(getContext()) {
                @Override public void setImageBitmap(Bitmap bitmap) {
                    super.setImageBitmap(bitmap);
                    if (bitmap != null && transitioning && this == art && visible() && !LucentWidget.this.hasFocus())
                        fade(this);
                }
            };
            styleArtwork(art, wide ? (int) (height * 1.25f) : 44, height, true);
            art.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            content.addView(art, 0);
            requested = false;
            name.setText(item.title);
            if (roomy) {
                subtitle.setText(item.subtitle);
                subtitle.setVisibility(TextUtils.isEmpty(item.subtitle) ? GONE : VISIBLE);
            }
            progress.setProgress((int) (item.progress * progress.getMax()));
            progress.setVisibility(item.progress > 0 ? VISIBLE : GONE);
            if (transitioning) fade(caption);
        }

        private void fade(View view) {
            if (!animate || !ValueAnimator.areAnimatorsEnabled()) return;
            view.setAlpha(.72f);
            view.animate().alpha(1f).setDuration(220).start();
        }

        private void finishFade(View view) {
            if (view.getAlpha() == 1f) return;
            view.animate().cancel();
            view.setAlpha(1f);
        }
    }

    void network() {
        ConnectivityManager cm = getContext().getSystemService(ConnectivityManager.class);
        if (cm == null) { empty(t("Unavailable", "לא זמין")); return; }
        Runnable snapshot = () -> {
            try {
                Network active = cm.getActiveNetwork();
                showNetwork(active == null ? null : cm.getNetworkCapabilities(active));
            } catch (SecurityException unavailable) { showNetwork(null); }
        };
        snapshot.run();
        if (preview) return;
        ConnectivityManager.NetworkCallback callback = new ConnectivityManager.NetworkCallback() {
            @Override public void onCapabilitiesChanged(Network network, NetworkCapabilities caps) {
                if (observing) showNetwork(caps);
            }
            @Override public void onLost(Network network) {
                if (observing) showNetwork(null);
            }
        };
        watch(() -> {
            try { cm.registerDefaultNetworkCallback(callback, new Handler(Looper.getMainLooper())); }
            catch (RuntimeException unavailable) { snapshot.run(); }
        }, () -> {
            try { cm.unregisterNetworkCallback(callback); }
            catch (RuntimeException unavailable) { }
        });
    }

    private void showNetwork(NetworkCapabilities caps) {
        removeAllViews();
        if (caps == null) { empty(t("Offline · Open Wi-Fi", "אין חיבור · פתיחת רשת")); return; }
        boolean wifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        boolean verified = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        boolean metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED);
        String transport = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ? "VPN" : wifi ? "Wi-Fi"
                : caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ? "Ethernet" : title;
        TextView status = value(transport);
        if (wifi) {
            Drawable icon = getContext().getDrawable(R.drawable.lucent_wifi).mutate();
            icon.setBounds(0, 0, dp(18), dp(18));
            icon.setTint(tint);
            status.setCompoundDrawablesRelative(icon, null, null, null);
            status.setCompoundDrawablePadding(dp(5));
        }
        addView(status);
        addView(heading(verified ? t("Internet connected", "מחובר לאינטרנט")
                : caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)
                    ? t("Sign-in required", "נדרשת כניסה לרשת") : t("Internet unverified", "החיבור לאינטרנט לא אומת")));
        String detail = metered ? t("Metered", "רשת בתשלום לפי שימוש") : t("Unmetered", "רשת ללא הגבלה");
        if (wifi && Build.VERSION.SDK_INT >= 29 && caps.getTransportInfo() instanceof WifiInfo) {
            WifiInfo info = (WifiInfo) caps.getTransportInfo();
            String link = info.getLinkSpeed() > 0 ? t("Link ", "קישור ") + info.getLinkSpeed() + " Mbps" : "";
            int db = info.getRssi();
            if (db > -127 && db < 0) link += (link.isEmpty() ? "" : "  ·  ") + db + " dBm";
            if (!link.isEmpty()) detail = link;
            if (roomy && db > -127 && db < 0) {
                LinearLayout bars = row();
                for (int i=0;i<5;i++) {
                    View bar = new View(getContext());
                    bar.setBackgroundColor(db >= -90+9*i ? tint : 0x5072899b);
                    LayoutParams span = new LayoutParams(0,dp(4),1);
                    span.setMarginEnd(dp(4)); bars.addView(bar,span);
                }
                addView(bars,new LayoutParams(-1,dp(10)));
            }
            if (roomy && info.getFrequency() > 0)
                addView(detail(info.getFrequency() + " MHz"));
        }
        addView(detail(detail));
    }

    void capacity(boolean storage) {
        timed(() -> {
            removeAllViews();
            long free, total;
            try {
                if (storage) {
                    StatFs disk = new StatFs(Environment.getDataDirectory().getAbsolutePath());
                    free = disk.getAvailableBytes();
                    total = disk.getTotalBytes();
                } else {
                    ActivityManager manager = getContext().getSystemService(ActivityManager.class);
                    ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
                    if (manager == null) { empty(t("Unavailable", "לא זמין")); return; }
                    manager.getMemoryInfo(memory);
                    free = memory.availMem;
                    total = memory.totalMem;
                }
            } catch (RuntimeException unavailable) { empty(t("Unavailable", "לא זמין")); return; }
            if (total <= 0) { empty(t("Unavailable", "לא זמין")); return; }
            long percent = Math.round(100d * free / total);
            if (storage && roomy) {
                LinearLayout content = row();
                View gauge = new View(getContext()) {
                    final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
                    @Override protected void onDraw(Canvas canvas) {
                        float edge = getWidth()*.09f;
                        ring.setStyle(Paint.Style.STROKE); ring.setStrokeWidth(edge);
                        ring.setStrokeCap(Paint.Cap.ROUND); ring.setColor(0x407c97b3);
                        canvas.drawCircle(getWidth()/2f,getHeight()/2f,getWidth()/2f-edge,ring);
                        ring.setColor(tint);
                        canvas.drawArc(edge,edge,getWidth()-edge,getHeight()-edge,-90,percent*3.6f,false,ring);
                    }
                };
                int diameter = dp(tall && wide ? 96 : 56);
                content.addView(gauge,new LayoutParams(diameter,diameter));
                LinearLayout text = column();
                text.addView(heading(title));
                text.addView(value(percent+"% "+t("free","פנוי")));
                text.addView(detail(String.format(locale,"%.1f GiB",free/1073741824d)));
                if(wide) text.addView(detail(t("Total ","סך הכול ")+String.format(locale,"%.1f GiB",total/1073741824d)));
                content.addView(text,new LayoutParams(0,-2,1));
                addView(content); return;
            }
            addView(heading((storage ? title : "RAM") + "  ·  " + percent + "% " + t("free", "פנוי")));
            String units = storage ? String.format(locale, "%.1f / %.1f GiB", free / 1073741824d, total / 1073741824d)
                    : String.format(locale, "%d / %d MiB", free / 1048576L, total / 1048576L);
            TextView amount = line(units, roomy ? 19 : 14, primary, true);
            amount.setTextDirection(TEXT_DIRECTION_LTR);
            addView(amount);
            meter(this, (double) free / total);
            if (roomy && !storage && Build.VERSION.SDK_INT >= 29) {
                PowerManager power = getContext().getSystemService(PowerManager.class);
                if (power == null) return;
                try {
                    int pressure = power.getCurrentThermalStatus();
                    String level = pressure == PowerManager.THERMAL_STATUS_NONE ? t("Normal", "תקין")
                            : pressure == PowerManager.THERMAL_STATUS_LIGHT ? t("Light", "קל")
                            : pressure == PowerManager.THERMAL_STATUS_MODERATE ? t("Moderate", "בינוני")
                            : t("High", "גבוה");
                    addView(detail(t("Thermal load", "עומס חום") + "  ·  " + level));
                } catch (RuntimeException unavailable) { }
            }
        }, frequency(120_000));
    }

    void weather(LucentWeather service, String key) {
        Runnable draw = () -> {
            removeAllViews();
            WeatherData.City city = service.place();
            WeatherData data = service.report();
            if (city == null) {
                empty(preview ? t("Choose city after saving", "בחרו עיר לאחר השמירה")
                        : t("Choose a city", "בחירת עיר"));
            } else if (data == null) {
                empty(service.unavailable() ? t("Forecast unavailable", "התחזית אינה זמינה")
                        : t("Loading forecast…", "טוען תחזית…"));
            } else {
                String stamp = service.stale()
                        ? t("Saved", "שמור") + " " + data.asOf.toLocalTime().toString() : city.name;
                LinearLayout top = row();
                top.addView(heading(stamp), new LayoutParams(0, -2, 1));
                top.addView(line("Open-Meteo", roomy ? 11 : 10, secondary, false));
                addView(top);
                if ("hourly".equals(key) || "forecast".equals(key)) {
                    boolean hourly = "hourly".equals(key);
                    List<WeatherData.Point> points = hourly ? data.hourly : data.daily;
                    LinearLayout strip = row();
                    int slots = Math.min(points.size(), Math.min(5, Math.max(2, (widthDp - 16) / 54)));
                    for (int i = 0; i < slots; i++) {
                        WeatherData.Point point = points.get(i);
                        LinearLayout column = column();
                        column.addView(detail(point.time.format(DateTimeFormatter.ofPattern(hourly ? "HH:mm" : "EEE", locale))));
                        if (roomy) column.addView(new Sky(getContext(), point.code, tint), new LayoutParams(dp(19), dp(19)));
                        TextView degree = line(point.temperature + "°" + (hourly ? "" : " / " + point.low + "°"),
                                hourly ? 15 : 12, primary, true);
                        degree.setTextDirection(TEXT_DIRECTION_LTR);
                        column.addView(degree);
                        if (tall && hourly && point.rain >= 0) column.addView(detail(point.rain + "%"));
                        strip.addView(column, new LayoutParams(0, -2, 1));
                    }
                    addView(strip);
                } else {
                    LinearLayout main = row();
                    int size = dp(tall && wide ? 58 : roomy ? 37 : 21);
                    main.addView(new Sky(getContext(), !data.day && data.code == 0 ? -1 : data.code, tint),
                            new LayoutParams(size, size));
                    TextView number = line(data.temperature + "°C", roomy ? 30 : 18, primary, true);
                    number.setPaddingRelative(dp(5), 0, dp(5), 0);
                    number.setTextDirection(TEXT_DIRECTION_LTR);
                    main.addView(number);
                    if ("weather".equals(key)) main.addView(detail(WeatherData.condition(data.code, he)));
                    addView(main);
                    if (roomy || "temperature".equals(key)) addView(detail(t("Feels like ", "מרגיש כמו ") + data.feels + "°"));
                    if (tall) {
                        WeatherData.Point today = data.daily.get(0);
                        addView(detail(t("High ", "מקס׳ ") + today.temperature + "°  ·  " + t("Low ", "מינ׳ ") + today.low + "°"));
                    }
                }
            }
        };
        draw.run();
        watch(() -> service.observe(draw), () -> service.stop(draw));
    }

    /** Monochrome weather marks, drawn once with the card's accent. */
    private static final class Sky extends View {
        private final int code;
        private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
        Sky(Context context, int code, int color) {
            super(context);
            this.code = code;
            pen.setColor(color);
            pen.setStrokeCap(Paint.Cap.ROUND);
            pen.setStrokeWidth(1.6f);
            pen.setStyle(Paint.Style.STROKE);
        }
        @Override protected void onDraw(Canvas canvas) {
            canvas.save();
            canvas.scale(getWidth() / 24f, getHeight() / 24f);
            if (code == -1) {
                canvas.drawArc(3, 3, 21, 21, -10, 205, false, pen);
                canvas.drawArc(3, -6, 21, 12, 16, 145, false, pen);
            } else if (code == 0) {
                canvas.drawCircle(12, 12, 5, pen);
                for (int i = 0; i < 8; i++) {
                    canvas.drawLine(12, 1.5f, 12, 4, pen);
                    canvas.rotate(45, 12, 12);
                }
            } else {
                canvas.drawArc(2, 8, 10, 16, 90, 185, false, pen);
                canvas.drawArc(6, 3, 18, 15, 180, 180, false, pen);
                canvas.drawArc(14, 8, 22, 16, 270, 180, false, pen);
                canvas.drawLine(6, 16, 18, 16, pen);
                if (code >= 51) for (int i = 7; i < 20; i += 5) canvas.drawLine(i, 19, i - 1, 21, pen);
            }
            canvas.restore();
        }
    }

    private MediaSessions sessions;
    private Runnable tick;

    void playing(java.util.function.Consumer<MediaSessions> controls) {
        if (preview) {
            drawPlayback(MediaSessions.active(LucentNotificationAccess.sessions(getContext()), null));
            return;
        }
        sessions = new MediaSessions(getContext(), () -> {
            drawPlayback(sessions.controller());
            if (controls != null) controls.accept(sessions);
        });
        watch(sessions::start, () -> {
            if (tick != null) removeCallbacks(tick);
            tick = null;
            sessions.stop();
        });
    }

    private String mediaPackage="",mediaLabel="";
    private void drawPlayback(MediaController source) {
        if (tick != null) removeCallbacks(tick);
        tick = null;
        removeAllViews();
        if (source == null || !LucentNotificationAccess.isAuthorized(getContext())) {
            empty(LucentNotificationAccess.isAuthorized(getContext())
                    ? t("Play something in a compatible app", "התחילו לנגן באפליקציה תואמת")
                    : t("Allow notification access", "מתן גישה להתראות"));
            return;
        }
        MediaMetadata data = source.getMetadata();
        PlaybackState state = source.getPlaybackState();
        Bitmap album = data == null ? null : data.getDescription().getIconBitmap();
        String app = source.getPackageName();
        if(!mediaPackage.equals(app)){
            mediaPackage=mediaLabel=app;
            try{
                android.content.pm.PackageManager pm=getContext().getPackageManager();
                mediaLabel=pm.getApplicationLabel(pm.getApplicationInfo(app,0)).toString();
            }catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
        }
        app=mediaLabel;
        CharSequence song = data == null ? null : data.getDescription().getTitle();
        CharSequence artist = data == null ? null : data.getDescription().getSubtitle();
        if (data != null && TextUtils.isEmpty(artist)) artist = data.getString(MediaMetadata.METADATA_KEY_ARTIST);
        String record = data == null ? null : data.getString(MediaMetadata.METADATA_KEY_ALBUM);
        long duration = data == null ? 0 : data.getLong(MediaMetadata.METADATA_KEY_DURATION);
        LinearLayout main = row();
        if (album != null && !album.isRecycled() && album.getWidth() <= 1600 && album.getHeight() <= 1600) {
            int size = Math.min(heightDp - 20, widthDp / 3);
            ImageView cover = artwork(null, size, size, true);
            cover.setImageBitmap(album);
            main.addView(cover);
        }
        LinearLayout label = column();
        String status = MediaSessions.status(state, he);
        boolean hasTitle = !TextUtils.isEmpty(song);
        label.addView(heading(hasTitle ? app + "   ·   " + status : status));
        label.addView(value(hasTitle ? song.toString() : app));
        if (!TextUtils.isEmpty(artist)) label.addView(detail(artist.toString()));
        if (tall && !TextUtils.isEmpty(record)) label.addView(detail(record));
        if (MediaSessions.position(state, duration) >= 0) {
            ProgressBar timeline = new ProgressBar(getContext(), null, android.R.attr.progressBarStyleHorizontal);
            timeline.setMax(1000);
            timeline.setProgressTintList(ColorStateList.valueOf(tint));
            label.addView(timeline, new LayoutParams(-1, dp(roomy ? 9 : 5)));
            TextView stamp = detail("");
            stamp.setTextDirection(TEXT_DIRECTION_LTR);
            if (roomy) label.addView(stamp);
            tick = new Runnable() {
                @Override public void run() {
                    long position = MediaSessions.position(state, duration);
                    timeline.setProgress((int) (1000d * position / duration));
                    if (roomy) stamp.setText(MediaSessions.clock(position) + " / " + MediaSessions.clock(duration));
                    if (observing && MediaSessions.playing(state) && position < duration)
                        postDelayed(this, roomy ? 1000 : 5000);
                }
            };
            tick.run();
        }
        main.addView(label, new LayoutParams(0, -2, 1));
        addView(main);
    }
}
