package com.almog.nocturnetv;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.TransitionDrawable;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Objects;

/** Full-screen Android media-session surface. All track state is retained only while visible. */
final class MusicStage extends Dialog {
    private static final int INK = 0xff101827;
    private static final int TEXT = 0xfff7f9ff;
    private final Activity activity;
    private final boolean rtl, reduceMotion;
    private final int accent;
    private final MediaSessions media;
    private final Runnable ticker = this::updatePosition;

    private FrameLayout stage;
    private TextView source, title, artist, time, rate, empty, back, setup;
    private ImageView cover;
    private View artworkContent, lyricsContent;
    private TextView headingTitle, lyricsToggle, currentLyric, nextLyric;
    private TimedLyrics lyrics;
    private TimedLyrics.Range shownRange;
    private String lyricsId, lyricsPayload;
    private long lyricsDuration;
    private boolean lyricsOpen;
    private int shownLine = -2, shownNext = -2;
    private ProgressBar timeline;
    private LinearLayout controls;
    private Bitmap bitmap;
    private final Runnable finishFade = () -> cover.setImageBitmap(bitmap);
    private MediaSession.Token shownSession;
    private String shownPackage, shownSource, controlsKey = "";
    private long duration;
    private boolean visible, running, authorized;

    static void show(Activity activity, boolean rtl, boolean reduceMotion, int accent) {
        if (!activity.isFinishing() && !activity.isDestroyed())
            new MusicStage(activity, rtl, reduceMotion, accent).show();
    }

    private MusicStage(Activity activity, boolean rtl, boolean reduceMotion, int accent) {
        super(activity, android.R.style.Theme_Material_NoActionBar);
        this.activity = activity;
        this.rtl = rtl;
        this.reduceMotion = reduceMotion;
        this.accent = accent;
        this.media = new MediaSessions(activity, this::refresh);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Window window = getWindow();
        if (window != null) window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setContentView(createStage());
    }

    @Override protected void onStart() {
        super.onStart();
        Window window = getWindow();
        if (window != null) {
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }
        visible = true;
        updateObservation();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        updateObservation();
    }

    @Override protected void onStop() {
        visible = false;
        observe(false);
        super.onStop();
    }

    private void updateObservation() {
        if (stage != null) observe(visible && stage.isAttachedToWindow() && stage.isShown()
                && stage.getWindowVisibility() == View.VISIBLE && stage.hasWindowFocus());
    }

    private void observe(boolean enabled) {
        if (running == enabled) return;
        running = enabled;
        if (running) {
            media.start();
        } else {
            stage.removeCallbacks(ticker);
            media.stop();
            updateArt(null);
            controlsKey = "";
            controls.removeAllViews();
            resetLyrics();
            shownSession = null;
            shownSource = shownPackage = null;
            authorized = false;
            duration = 0;
            source.setText("");
            title.setText("");
            artist.setText("");
            time.setText("");
            rate.setText("");
            timeline.setVisibility(View.INVISIBLE);
        }
    }

    private View createStage() {
        stage = new FrameLayout(activity) {
            @Override protected void onWindowVisibilityChanged(int visibility) {
                super.onWindowVisibilityChanged(visibility);
                if (stage == this) updateObservation();
            }

            @Override protected void onDetachedFromWindow() {
                if (stage == this) observe(false);
                super.onDetachedFromWindow();
            }
        };
        stage.setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        stage.setBackground(background(accent));
        LinearLayout panel = new LinearLayout(activity);
        panel.setPaddingRelative(dp(38), dp(24), dp(38), dp(22));
        panel.setOrientation(LinearLayout.VERTICAL);
        stage.addView(panel, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout heading = new LinearLayout(activity);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        headingTitle = text(t("Now Playing", "מתנגן עכשיו"), 19, true);
        heading.addView(headingTitle, new LinearLayout.LayoutParams(0, -2, 1f));
        back = button("close", t("Close player", "סגירת הנגן"), this::dismiss);
        lyricsToggle = button("lyrics",t("Lyrics","מילים"),() -> {
            if (lyrics == null || !authorized) return;
            if (!LucentNotificationAccess.isAuthorized(activity)) { refresh(); return; }
            lyricsOpen = !lyricsOpen;
            applyLyricsVisibility();
            updatePosition();
        });
        lyricsToggle.setVisibility(View.GONE);
        LinearLayout.LayoutParams lyricsButton = new LinearLayout.LayoutParams(-2,dp(44));
        lyricsButton.setMarginEnd(dp(10));
        heading.addView(lyricsToggle,lyricsButton);
        heading.addView(back, new LinearLayout.LayoutParams(-2, dp(44)));
        panel.addView(heading, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout content = new LinearLayout(activity);
        content.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout body = new FrameLayout(activity);
        panel.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));
        artworkContent = content;
        body.addView(content,new FrameLayout.LayoutParams(-1,-1));
        FrameLayout poster = new FrameLayout(activity);
        poster.setForegroundGravity(Gravity.CENTER);
        poster.setBackground(shape(0xff1c2839, 24));
        poster.setClipToOutline(true);

        cover = new ImageView(activity);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        poster.addView(cover, new FrameLayout.LayoutParams(-1, -1));
        int space = activity.getResources().getConfiguration().screenHeightDp;
        int artworkSize = dp(Math.max(120, Math.min(310, space - 225)));
        content.addView(poster, new LinearLayout.LayoutParams(artworkSize, artworkSize));

        LinearLayout metadata = new LinearLayout(activity);
        metadata.setOrientation(LinearLayout.VERTICAL);
        metadata.setPaddingRelative(dp(26), 0, 0, 0);
        content.addView(metadata, new LinearLayout.LayoutParams(0, -2, 1));
        source = text("", 16, true);
        title = text("", 35, true);
        title.setMaxLines(2);
        title.setAccessibilityHeading(true);
        artist = text("", 20, false);
        artist.setMaxLines(2);
        empty = text("", 17, false);
        empty.setMaxLines(3);
        metadata.addView(source);
        metadata.addView(title);
        metadata.addView(artist);
        metadata.addView(empty);
        setup = button("setup", t("Open Android notification access", "פתיחת גישה להתראות ב־Android"),
                this::openAccess);
        metadata.addView(setup, new LinearLayout.LayoutParams(-2, dp(48)));

        LinearLayout lyricsPanel = new LinearLayout(activity);
        lyricsPanel.setOrientation(LinearLayout.VERTICAL);
        lyricsPanel.setGravity(Gravity.CENTER_VERTICAL);
        lyricsPanel.setPaddingRelative(dp(22),dp(6),dp(22),dp(6));
        lyricsPanel.setBackground(shape(0xa4213042,24));
        currentLyric = text("",32,true);
        currentLyric.setMaxLines(3);
        currentLyric.setGravity(Gravity.CENTER);
        nextLyric = text("",22,false);
        nextLyric.setMaxLines(2);
        nextLyric.setGravity(Gravity.CENTER);
        nextLyric.setTextColor(0xffb9c8db);
        nextLyric.setPaddingRelative(0,dp(12),0,0);
        lyricsPanel.addView(currentLyric,new LinearLayout.LayoutParams(-1,-2));
        lyricsPanel.addView(nextLyric,new LinearLayout.LayoutParams(-1,-2));
        lyricsContent = lyricsPanel;
        lyricsContent.setVisibility(View.GONE);
        body.addView(lyricsContent,new FrameLayout.LayoutParams(-1,-1));

        timeline = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        timeline.setMax(1000);
        timeline.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        timeline.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        panel.addView(timeline,new LinearLayout.LayoutParams(-1, dp(22)));

        LinearLayout information = new LinearLayout(activity);
        time = text("", 14, true);
        time.setTextDirection(View.TEXT_DIRECTION_LTR);
        rate = text("", 14, false);
        rate.setGravity(Gravity.END);
        information.addView(time, new LinearLayout.LayoutParams(0, dp(24), 1));
        information.addView(rate, new LinearLayout.LayoutParams(-2, dp(24)));
        panel.addView(information, new LinearLayout.LayoutParams(-1, -2));

        controls = new LinearLayout(activity);
        controls.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        controls.setGravity(Gravity.CENTER);
        panel.addView(controls, new LinearLayout.LayoutParams(-1, dp(58)));
        updateArt(null);
        return stage;
    }

    private void refresh() {
        if (!running) return;
        authorized = LucentNotificationAccess.isAuthorized(activity);
        MediaController controller = authorized ? media.controller() : null;
        setup.setVisibility(authorized ? View.GONE : View.VISIBLE);
        empty.setVisibility(controller == null ? View.VISIBLE : View.GONE);
        empty.setText(authorized ? t("Start playback on this TV to display controls here.",
                "יש להתחיל לנגן בטלוויזיה כדי להציג כאן את לחצני הנגן.")
                : t("Allow notification access to read the current media session.",
                "יש לאפשר גישה להתראות כדי לקרוא את הפעלת המדיה הנוכחית."));

        MediaSession.Token token = controller == null ? null : controller.getSessionToken();
        MediaMetadata metadata = controller == null ? null : controller.getMetadata();
        PlaybackState state = controller == null ? null : controller.getPlaybackState();
        boolean switched = !Objects.equals(shownSession, token);
        shownSession = token;
        if (controller != null) {
            String pkg = controller.getPackageName();
            if (!pkg.equals(shownPackage)) {
                shownPackage = pkg;
                shownSource = appLabel(pkg);
            }
            source.setText(shownSource);
        } else source.setText("");

        CharSequence track = metadata == null ? null : metadata.getDescription().getTitle();
        title.setText(!TextUtils.isEmpty(track) ? track : controller == null
                ? t("No active media", "אין מדיה פעילה") : t("Title unavailable", "הכותרת אינה זמינה"));
        String performer = metadata == null ? "" : metadata.getString(MediaMetadata.METADATA_KEY_ARTIST);
        String record = metadata == null ? "" : metadata.getString(MediaMetadata.METADATA_KEY_ALBUM);
        if (TextUtils.isEmpty(performer) && metadata != null && metadata.getDescription().getSubtitle() != null)
            performer = metadata.getDescription().getSubtitle().toString();
        artist.setText(TextUtils.isEmpty(performer) ? record
                : TextUtils.isEmpty(record) || record.equals(performer) ? performer : performer + "  ·  " + record);
        duration = metadata == null ? 0 : metadata.getLong(MediaMetadata.METADATA_KEY_DURATION);
        Bitmap next = metadata == null ? null : metadata.getDescription().getIconBitmap();
        if (next != null && (next.isRecycled() || next.getWidth() > 2048 || next.getHeight() > 2048)) next = null;
        if (switched || bitmap != next) updateArt(next);
        updateLyrics(metadata,state,switched);
        updateControls(state, controller != null);
        updatePosition();
    }

    private void updateLyrics(MediaMetadata metadata, PlaybackState state, boolean switched) {
        if (switched) resetLyrics();
        String id = metadata == null ? null : metadata.getString(MediaMetadata.METADATA_KEY_MEDIA_ID);
        if (id != null && id.length() > 512) id = null;
        String payload = metadata == null ? null : metadata.getString(TimedLyrics.KEY);
        if (payload != null && payload.length() > TimedLyrics.MAX_BYTES) payload = null;
        if (!Objects.equals(id,lyricsId) || !Objects.equals(payload,lyricsPayload) || duration != lyricsDuration) {
            if (!Objects.equals(id,lyricsId)) lyricsOpen = false;
            lyrics = TimedLyrics.read(id,duration,payload);
            lyricsId = id;
            lyricsPayload = payload;
            lyricsDuration = duration;
            shownLine = shownNext = -2;
            shownRange = null;
        }
        if (lyrics == null || state == null || MediaSessions.position(state,duration) < 0
                || state.getState() == PlaybackState.STATE_STOPPED
                || state.getState() == PlaybackState.STATE_ERROR) lyricsOpen = false;
        applyLyricsVisibility();
    }

    private void applyLyricsVisibility() {
        PlaybackState state = authorized ? media.state() : null;
        boolean available = lyrics != null && state != null && MediaSessions.position(state,duration) >= 0
                && state.getState() != PlaybackState.STATE_STOPPED && state.getState() != PlaybackState.STATE_ERROR;
        if (!available) lyricsOpen = false;
        if (!available && lyricsToggle.hasFocus()) back.requestFocus();
        lyricsToggle.setVisibility(available ? View.VISIBLE : View.GONE);
        String label = lyricsOpen ? t("Artwork","עטיפה") : t("Lyrics","מילים");
        lyricsToggle.setText(label);
        lyricsToggle.setContentDescription(label);
        headingTitle.setText(lyricsOpen ? title.getText() : t("Now Playing", "מתנגן עכשיו"));
        artworkContent.setVisibility(lyricsOpen ? View.GONE : View.VISIBLE);
        lyricsContent.setVisibility(lyricsOpen ? View.VISIBLE : View.GONE);
        if (!lyricsOpen) {
            currentLyric.setText("");
            nextLyric.setText("");
            shownLine = shownNext = -2;
            shownRange = null;
        }
    }

    private void resetLyrics() {
        lyrics = null;
        lyricsId = lyricsPayload = null;
        lyricsDuration = 0;
        applyLyricsVisibility();
    }

    private void renderLyrics(long position) {
        int index = lyrics.activeLine(position);
        int upcoming = lyrics.upcomingLine(position);
        TimedLyrics.Line line = index < 0 ? null : lyrics.lines[index];
        TimedLyrics.Range range = line == null ? null : line.activeRange(position);
        if (shownLine != index || shownRange != range) {
            if (line == null) currentLyric.setText("");
            else if (range == null) currentLyric.setText(line.text);
            else {
                SpannableString highlighted = new SpannableString(line.text);
                highlighted.setSpan(new ForegroundColorSpan(0xffaeddff),range.from,range.to,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                currentLyric.setText(highlighted);
            }
            shownLine = index;
            shownRange = range;
        }
        if (shownNext != upcoming) {
            nextLyric.setText(upcoming < 0 ? "" : lyrics.lines[upcoming].text);
            shownNext = upcoming;
        }
    }

    private void updateArt(Bitmap next) {
        cover.removeCallbacks(finishFade);
        int tint = next == null ? accent : artworkTint(next);
        stage.setBackground(background(tint));
        source.setTextColor(mix(tint, TEXT, 0.7f));
        timeline.setProgressTintList(ColorStateList.valueOf(mix(tint, TEXT, 0.45f)));
        if (next == null) {
            cover.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            cover.setImageDrawable(null);
            cover.setBackground(background(tint));
        } else {
            cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
            cover.setBackground(null);
            if (!reduceMotion && android.animation.ValueAnimator.areAnimatorsEnabled()
                    && running && bitmap != null && bitmap != next && !bitmap.isRecycled()) {
                TransitionDrawable fade = new TransitionDrawable(new android.graphics.drawable.Drawable[]{
                        new BitmapDrawable(activity.getResources(), bitmap),
                        new BitmapDrawable(activity.getResources(), next)});
                fade.setCrossFadeEnabled(true);
                cover.setImageDrawable(fade);
                fade.startTransition(240);
                cover.postDelayed(finishFade, 250);
            } else cover.setImageBitmap(next);
        }
        bitmap = next;
    }

    private int artworkTint(Bitmap art) {
        if (art.getConfig() == Bitmap.Config.HARDWARE) return accent;
        try {
            int r = 0, g = 0, b = 0;
            for (int row = 1; row <= 3; row++) for (int col = 1; col <= 3; col++) {
                int px = art.getPixel((art.getWidth() - 1) * col / 4, (art.getHeight() - 1) * row / 4);
                r += Color.red(px);
                g += Color.green(px);
                b += Color.blue(px);
            }
            return mix(Color.rgb(r / 9, g / 9, b / 9), accent, 0.15f);
        } catch (RuntimeException unavailable) { return accent; }
    }

    private void updateControls(PlaybackState state, boolean hasSession) {
        long capabilities = state == null ? 0 : state.getActions();
        boolean playing = MediaSessions.playing(state);
        boolean canSeek = canSeek(state);
        boolean multiple = hasSession && media.available().size() > 1;
        String signature = capabilities + "/" + playing + "/" + canSeek + "/" + multiple + "/" + authorized;
        if (signature.equals(controlsKey)) return;
        controlsKey = signature;
        View focused = controls.findFocus();
        Object selected = focused == null ? null : focused.getTag();
        controls.removeAllViews();
        if ((capabilities & PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0)
            addControl("previous", t("Previous", "הקודם"), () -> command("previous"));
        if (canSeek) addControl("back", t("−15 sec", "15 שנ׳ אחורה"), () -> command("back"));
        if (canToggle(state))
            addControl("toggle", playing ? t("Pause", "השהיה") : t("Play", "ניגון"), () -> command("toggle"));
        if (canSeek) addControl("forward", t("+15 sec", "15 שנ׳ קדימה"), () -> command("forward"));
        if ((capabilities & PlaybackState.ACTION_SKIP_TO_NEXT) != 0)
            addControl("next", t("Next", "הבא"), () -> command("next"));
        if (multiple) addControl("source", t("Switch app", "החלפת יישום"), this::nextSession);

        for (int i = 0; i < controls.getChildCount(); i++) {
            View button = controls.getChildAt(i);
            button.setNextFocusLeftId(i == 0 ? button.getId() : controls.getChildAt(i - 1).getId());
            button.setNextFocusRightId(i + 1 == controls.getChildCount() ? button.getId() : controls.getChildAt(i + 1).getId());
            button.setNextFocusUpId(back.getId());
        }
        View play = controls.findViewWithTag("toggle");
        if (play == null && controls.getChildCount() > 0) play = controls.getChildAt(0);
        if (play != null) back.setNextFocusDownId(play.getId());
        else if (setup.isShown()) back.setNextFocusDownId(setup.getId());
        else back.setNextFocusDownId(back.getId());
        setup.setNextFocusUpId(back.getId());
        if (selected != null || stage.findFocus() == null) {
            View target = selected == null ? play : controls.findViewWithTag(selected);
            if (target == null) target = play != null ? play : setup.isShown() ? setup : back;
            target.requestFocus();
        }
    }

    private boolean canSeek(PlaybackState playback) {
        return playback != null && (playback.getActions() & PlaybackState.ACTION_SEEK_TO) != 0
                && MediaSessions.position(playback, duration) >= 0;
    }

    private boolean canToggle(PlaybackState playback) {
        if (playback == null) return false;
        long action = MediaSessions.playing(playback) ? PlaybackState.ACTION_PAUSE : PlaybackState.ACTION_PLAY;
        return (playback.getActions() & (PlaybackState.ACTION_PLAY_PAUSE | action)) != 0;
    }

    private void command(String action) {
        if (!canControl()) return;
        MediaController controller = media.controller();
        PlaybackState playback = media.state();
        if (controller == null || playback == null) return;
        long available = playback.getActions();
        try {
            MediaController.TransportControls transport = controller.getTransportControls();
            switch (action) {
                case "toggle":
                    if (canToggle(playback)) {
                        if (MediaSessions.playing(playback)) transport.pause();
                        else transport.play();
                    }
                    break;
                case "next":
                    if ((available & PlaybackState.ACTION_SKIP_TO_NEXT) != 0) transport.skipToNext();
                    break;
                case "previous":
                    if ((available & PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0) transport.skipToPrevious();
                    break;
                case "forward":
                case "back":
                    if (canSeek(playback)) {
                        long pos = MediaSessions.position(playback, duration);
                        boolean forward = "forward".equals(action);
                        transport.seekTo(forward ? pos + Math.min(duration - pos, 15000L) : Math.max(0L, pos - 15000L));
                    }
                    break;
                default: break;
            }
        } catch (RuntimeException unavailable) {
            Toast.makeText(activity, t("Playback unavailable", "הניגון אינו זמין"), Toast.LENGTH_SHORT).show();
        }
    }

    private boolean canControl() {
        if (!running) return false;
        if (!LucentNotificationAccess.isAuthorized(activity)) {
            refresh();
            return false;
        }
        return true;
    }

    private void nextSession() {
        if (!canControl()) return;
        try {
            media.selectNext();
        } catch (RuntimeException unavailable) {
            Toast.makeText(activity, t("Could not switch media apps", "לא ניתן להחליף יישום מדיה"),
                    Toast.LENGTH_SHORT).show();
        }
    }

    private void updatePosition() {
        stage.removeCallbacks(ticker);
        if (!running) return;
        if (authorized && !LucentNotificationAccess.isAuthorized(activity)) {
            refresh();
            return;
        }
        PlaybackState playback = authorized ? media.state() : null;
        long position = MediaSessions.position(playback, duration);
        boolean known = position >= 0;
        timeline.setVisibility(known ? View.VISIBLE : View.INVISIBLE);
        if (known) timeline.setProgress((int) (1000.0 * position / duration));
        time.setText(known ? MediaSessions.clock(position) + "   /   " + MediaSessions.clock(duration) : "");
        rate.setText(stateLabel(playback));
        if (lyricsOpen && lyrics != null && known) renderLyrics(position);
        if (known && MediaSessions.playing(playback) && position < duration)
            stage.postDelayed(ticker, lyricsOpen ? 50 : 1000);
        else if (authorized && lyrics != null) stage.postDelayed(ticker, 1000);
    }

    private String stateLabel(PlaybackState playback) {
        if (playback == null) return "";
        switch (playback.getState()) {
            case PlaybackState.STATE_PLAYING: return t("Playing", "מתנגן");
            case PlaybackState.STATE_PAUSED: return t("Paused", "מושהה");
            case PlaybackState.STATE_BUFFERING: return t("Buffering", "ממתין לטעינה");
            case PlaybackState.STATE_CONNECTING: return t("Connecting", "מתחבר");
            case PlaybackState.STATE_STOPPED: return t("Stopped", "נעצר");
            default: return "";
        }
    }

    private void openAccess() {
        try {
            activity.startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            dismiss();
        } catch (RuntimeException unsupported) {
            Toast.makeText(activity, t("Notification settings are unavailable", "הגדרות ההתראות אינן זמינות"),
                    Toast.LENGTH_SHORT).show();
        }
    }

    private void addControl(String id, String label, Runnable action) {
        TextView control = button(id,label,action);
        control.setTextSize(15);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,dp(48),1f);
        params.setMargins(dp(4),0,dp(4),0);
        controls.addView(control,params);
    }

    private TextView button(String id, String label, Runnable action) {
        TextView button = text(label, 15, true);
        button.setId(View.generateViewId());
        button.setTag(id);
        button.setGravity(Gravity.CENTER);
        button.setPaddingRelative(dp(8),0,dp(8),0);
        button.setMaxLines(2);
        button.setFocusable(true);
        button.setClickable(true);
        button.setContentDescription(label);
        button.setOnClickListener(view -> action.run());
        android.graphics.drawable.StateListDrawable states = new android.graphics.drawable.StateListDrawable();
        GradientDrawable focused = shape(0xff45647d, 14);
        focused.setStroke(dp(2), 0xffd4edff);
        states.addState(new int[]{android.R.attr.state_focused}, focused);
        states.addState(new int[0], shape(0xff263a51,14));
        button.setBackground(states);
        return button;
    }

    private TextView text(String label, int size, boolean bold) {
        TextView text = new TextView(activity);
        text.setText(label);
        text.setTextColor(TEXT);
        text.setTextSize(size);
        text.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        text.setMaxLines(1);
        text.setEllipsize(TextUtils.TruncateAt.END);
        if (bold) text.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return text;
    }

    private String appLabel(String packageName) {
        try {
            ApplicationInfo description = activity.getPackageManager().getApplicationInfo(packageName, 0);
            return activity.getPackageManager().getApplicationLabel(description).toString();
        } catch (android.content.pm.PackageManager.NameNotFoundException unavailable) {
            return packageName;
        }
    }

    private GradientDrawable background(int tint) {
        return new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{mix(INK,tint,0.36f), INK, mix(INK,tint,0.16f)});
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private String t(String english, String hebrew) { return rtl ? hebrew : english; }
    private int dp(int size) { return Math.round(size * activity.getResources().getDisplayMetrics().density); }

    private static int mix(int from, int to, float fraction) {
        return Color.rgb(Math.round(Color.red(from) * (1f - fraction) + Color.red(to) * fraction),
                Math.round(Color.green(from) * (1f - fraction) + Color.green(to) * fraction),
                Math.round(Color.blue(from) * (1f - fraction) + Color.blue(to) * fraction));
    }
}
