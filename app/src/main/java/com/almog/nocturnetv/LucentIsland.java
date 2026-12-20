package com.almog.nocturnetv;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;

/** Home shortcuts with view-scoped media updates and opt-in notification counts. */
final class LucentIsland extends LinearLayout {
    private static final long NOTICE_INTERVAL_MS = 30_000;
    private final Profile profile;
    private final boolean rtl;
    private final boolean privacy;
    private final MediaSessions sessions;
    private final TextView media;
    private final TextView notices;
    private final Runnable refreshNotices = this::updateNotices;
    private boolean visible;
    private boolean observing;

    LucentIsland(Context context, Profile profile, boolean rtl, boolean light, int accent,
                 Runnable openMusic, Runnable openNotices) {
        super(context);
        this.profile = profile;
        this.rtl = rtl;
        privacy = profile.enabled("lucentIslandPrivacy", false);
        sessions = new MediaSessions(context, this::updateMedia);

        setLayoutDirection(rtl ? LAYOUT_DIRECTION_RTL : LAYOUT_DIRECTION_LTR);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(dp(3), dp(2), dp(3), dp(2));
        setBackground(shape(light ? 0xbcebf2f4 : 0xc21b293c, light ? 0x42647789 : 0x558da7c3));

        media = chip(light, accent);
        media.setOnClickListener(v -> openMusic.run());
        addView(media, new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));

        notices = chip(light, accent);
        notices.setOnClickListener(v -> openNotices.run());
        LayoutParams noticeSlot = new LayoutParams(dp(42), LayoutParams.MATCH_PARENT);
        noticeSlot.setMarginStart(dp(2));
        addView(notices, noticeSlot);

        media.setId(View.generateViewId());
        notices.setId(View.generateViewId());
        if (rtl) {
            media.setNextFocusLeftId(notices.getId());
            notices.setNextFocusRightId(media.getId());
        } else {
            media.setNextFocusRightId(notices.getId());
            notices.setNextFocusLeftId(media.getId());
        }
        setMediaLabel(null);
        setNoticeLabel(0);
    }

    private TextView chip(boolean light, int accent) {
        TextView chip = new TextView(getContext());
        chip.setTextSize(12);
        chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        chip.setTextColor(light ? 0xff152332 : 0xfff0f5fb);
        chip.setGravity(Gravity.CENTER);
        chip.setTextDirection(TEXT_DIRECTION_FIRST_STRONG);
        chip.setMaxLines(1);
        chip.setEllipsize(TextUtils.TruncateAt.END);
        chip.setPaddingRelative(dp(4), 0, dp(4), 0);
        chip.setFocusable(true);
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused},
                shape(light ? 0xffedf5f7 : 0xff3d5371, accent));
        states.addState(new int[0], shape(Color.TRANSPARENT, Color.TRANSPARENT));
        chip.setBackground(states);
        return chip;
    }

    private GradientDrawable shape(int fill, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(20));
        if (stroke != Color.TRANSPARENT) drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private void updateMedia() {
        if (!observing) return;
        CharSequence title = null;
        if (authorized() && MediaSessions.playing(sessions.state())) {
            MediaController controller = sessions.controller();
            MediaMetadata metadata = controller == null ? null : controller.getMetadata();
            if (metadata != null) {
                title = metadata.getText(MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
                if (TextUtils.isEmpty(title)) title = metadata.getText(MediaMetadata.METADATA_KEY_TITLE);
            }
        }
        setMediaLabel(title);
    }

    private void setMediaLabel(CharSequence title) {
        String action = t("Open full-screen player", "פתיחת נגן במסך מלא");
        String shownTitle = "";
        if (!TextUtils.isEmpty(title)) {
            shownTitle = title.subSequence(0, Math.min(title.length(), 120)).toString()
                    .replaceAll("[\\p{Cc}\\p{Cf}]", " ").trim();
        }
        media.setText(shownTitle.isEmpty() ? t("♫  Music", "♫  מוזיקה") : shownTitle);
        media.setContentDescription(shownTitle.isEmpty() ? action : action + " · " + shownTitle);
    }

    private void updateNotices() {
        removeCallbacks(refreshNotices);
        if (!observing) return;
        int count = 0;
        if (authorized()) {
            List<String> muted = profile.list("mutedSources");
            for (StatusBarNotification record : LucentNotificationAccess.notifications()) {
                String source = record.getPackageName();
                if (!source.equals(getContext().getPackageName()) && !muted.contains(source)) count++;
            }
        } else {
            setMediaLabel(null);
        }
        setNoticeLabel(count);
        postDelayed(refreshNotices, NOTICE_INTERVAL_MS);
    }

    private void setNoticeLabel(int count) {
        notices.setText(count == 0 ? "◉" : count > 99 ? "99+" : String.valueOf(count));
        String action = t("Open Notification Center", "פתיחת מרכז ההתראות");
        notices.setContentDescription(count == 0 ? action
                : action + " · " + count + t(" active notifications", " התראות פעילות"));
    }

    private boolean authorized() {
        return !privacy && LucentNotificationAccess.isAuthorized(getContext());
    }

    private void updateSubscription() {
        boolean shouldObserve = isAttachedToWindow() && visible && hasWindowFocus();
        if (shouldObserve == observing) return;
        observing = shouldObserve;
        if (observing && !privacy) {
            sessions.start();
            updateNotices();
        } else {
            stopSubscription();
        }
    }

    private void stopSubscription() {
        removeCallbacks(refreshNotices);
        sessions.stop();
        setMediaLabel(null);
        setNoticeLabel(0);
    }

    @Override public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        visible = isVisible;
        updateSubscription();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        updateSubscription();
    }

    @Override protected void onDetachedFromWindow() {
        observing = false;
        visible = false;
        stopSubscription();
        super.onDetachedFromWindow();
    }

    private String t(String english, String hebrew) { return rtl ? hebrew : english; }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
