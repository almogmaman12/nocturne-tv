package com.almog.nocturnetv;

import android.content.ComponentName;
import android.content.Context;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.Collections;
import java.util.List;

/** Only Android can bind this service. Notification data is queried on demand. */
public final class LucentNotificationAccess extends NotificationListenerService {
    private static LucentNotificationAccess connected;

    @Override public void onListenerConnected() { connected = this; }

    @Override public void onListenerDisconnected() {
        if (connected == this) connected = null;
    }

    @Override public void onDestroy() {
        if (connected == this) connected = null;
        super.onDestroy();
    }

    static List<MediaController> sessions(Context context) {
        MediaSessionManager manager = context.getSystemService(MediaSessionManager.class);
        if (manager == null || !isAuthorized(context)) return Collections.emptyList();
        try {
            return manager.getActiveSessions(new ComponentName(context, LucentNotificationAccess.class));
        } catch (SecurityException unavailable) {
            return Collections.emptyList();
        }
    }

    static boolean isAuthorized(Context context) {
        android.app.NotificationManager manager = context.getSystemService(android.app.NotificationManager.class);
        return manager != null && manager.isNotificationListenerAccessGranted(
                new ComponentName(context, LucentNotificationAccess.class));
    }

    static StatusBarNotification[] notifications() {
        if (connected == null) return new StatusBarNotification[0];
        try {
            StatusBarNotification[] result = connected.getActiveNotifications();
            return result == null ? new StatusBarNotification[0] : result;
        } catch (SecurityException unavailable) {
            return new StatusBarNotification[0];
        }
    }

    static void dismiss(String key) {
        if (connected != null) connected.cancelNotification(key);
    }
}
