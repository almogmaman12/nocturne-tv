package com.almog.nocturnetv;

import android.content.ComponentName;
import android.content.Context;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.List;

/** Only Android can bind this service. Message text is queried on demand. The optional journal receives only source and post time. */
public final class LucentNotificationAccess extends NotificationListenerService {
    private static volatile LucentNotificationAccess connected;
    private static volatile Policy active;
    private final ThreadPoolExecutor history=new ThreadPoolExecutor(0,1,10,TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(60),new ThreadPoolExecutor.DiscardPolicy());

    private static final class Policy {
        final String scope;
        final NotificationJournal journal;
        final Set<String> excluded;
        Policy(Context context,NotificationJournal journal,Profile profile) {
            this.scope=LocalSpaces.suffix(context);
            this.journal=journal;
            excluded=new HashSet<>(profile.list("mutedSources"));
            excluded.addAll(profile.list("hidden"));
            excluded.add(context.getPackageName());
        }
    }

    static void observe(Context context,NotificationJournal journal,Profile profile) {
        active=journal!=null && journal.enabled() && !profile.safeMode() && !profile.readOnly()
                ?new Policy(context,journal,profile):null;
    }

    static void stopObserving(NotificationJournal journal) {
        Policy current=active;
        if (current!=null && current.journal==journal) active=null;
    }

    @Override public void onNotificationPosted(StatusBarNotification notice) {
        Policy owner=active;
        if (notice==null || owner==null || connected!=this) return;
        String source=notice.getPackageName();
        if (source==null || owner.excluded.contains(source)) return;
        long posted=notice.getPostTime();
        history.execute(()->{
            try {
                if (active!=owner || connected!=this || !isAuthorized(this)
                        || getSharedPreferences("lucent_privacy",0).contains("mode"+LocalProfiles.suffix(this))
                        || !owner.scope.equals(LocalSpaces.suffix(this))) return;
                getPackageManager().getApplicationInfo(source,0);
                if (active==owner && connected==this) owner.journal.record(source,posted,System.currentTimeMillis());
            } catch (android.content.pm.PackageManager.NameNotFoundException | RuntimeException unavailable) {
                // Unknown packages and unreadable state never produce a journal entry.
            }
        });
    }

    @Override public void onListenerConnected() { connected = this; }

    @Override public void onListenerDisconnected() {
        if (connected == this) connected = null;
    }

    @Override public void onDestroy() {
        if (connected == this) connected = null;
        history.shutdownNow();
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

    static boolean dismiss(String key,boolean later) {
        LucentNotificationAccess service=connected;
        if (service==null || !isAuthorized(service)) return false;
        try {
            if (later) service.snoozeNotification(key,15*60_000L);
            else service.cancelNotification(key);
            return true;
        } catch (RuntimeException unavailable) { return false; }
    }
}
