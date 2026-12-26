package com.almog.nocturnetv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import javax.net.ssl.SSLException;

/** Profile-scoped, on-demand HTTP status check. No response body is fetched or retained. */
final class ServerHealth {
    private static final int MAX = 4;
    private static final int TIMEOUT_MS = 3000;
    private static final AtomicBoolean PROBE_ACTIVE = new AtomicBoolean();
    private static final class Check {
        final String scope;
        final int slot, code;
        final long when = System.currentTimeMillis();
        Check(String scope, int slot, int code) { this.scope=scope; this.slot=slot; this.code=code; }
    }
    private static volatile Check latest;
    private final String scope;

    static String lastStatus(Context c,boolean he) {
        Check check = latest;
        if (check==null || !check.scope.equals(LocalProfiles.suffix(c))) return he ? "בדיקה ידנית" : "Check manually";
        String time = android.text.format.DateFormat.getTimeFormat(c).format(new java.util.Date(check.when));
        String code = check.code > 0 ? "HTTP "+check.code : he ? "הבדיקה נכשלה" : "Check failed";
        return (he ? "שרת " : "Server ")+(check.slot+1)+"  ·  "+code+"  ·  "+time;
    }

    private final Activity activity;
    private final boolean hebrew;
    private final SharedPreferences store;
    private final Executor worker;
    private final Consumer<AlertDialog> style;

    static void show(Activity activity, boolean hebrew, Executor worker, Consumer<AlertDialog> style) {
        if (!activity.isFinishing() && !activity.isDestroyed()) new ServerHealth(activity, hebrew, worker, style).showList();
    }

    private ServerHealth(Activity activity, boolean hebrew, Executor worker, Consumer<AlertDialog> style) {
        this.activity = activity;
        this.hebrew = hebrew;
        this.worker = worker;
        this.style = style;
        scope = LocalProfiles.suffix(activity);
        store = activity.getSharedPreferences("lucent_server_health" + scope, Context.MODE_PRIVATE);
    }

    private String t(String english, String hebrewText) { return hebrew ? hebrewText : english; }
    private boolean usable() { return !activity.isDestroyed() && !activity.isFinishing() && scope.equals(LocalProfiles.suffix(activity)); }

    private String value(int slot) {
        try { return store.getString("endpoint" + slot, ""); }
        catch (ClassCastException invalid) { return ""; }
    }

    private void showList() {
        if (!usable()) return;
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        int free = -1;
        for (int i = 0; i < MAX; i++) {
            String value = value(i);
            if (value.isEmpty()) {
                if (free == -1) free = i;
                continue;
            }
            final int slot = i;
            try {
                URI uri = ServerHealthEndpoint.parse(value);
                labels.add("\u200e" + uri.getScheme() + "://" + uri.getRawAuthority());
            } catch (IllegalArgumentException invalid) { labels.add(t("Invalid endpoint", "כתובת לא תקינה")); }
            actions.add(() -> manage(slot));
        }
        if (free >= 0) {
            final int slot = free;
            labels.add(t("Add local endpoint", "הוספת כתובת מקומית"));
            actions.add(() -> edit(slot, ""));
        }
        show(new AlertDialog.Builder(activity).setTitle(t("Local server status", "מצב שרתים מקומיים"))
                .setItems(labels.toArray(new String[0]), (dialog, index) -> actions.get(index).run())
                .setNegativeButton(t("Close", "סגירה"), null));
    }

    private void manage(int slot) {
        String current = value(slot);
        show(new AlertDialog.Builder(activity).setTitle(t("Manage endpoint", "ניהול כתובת"))
                .setItems(new String[]{t("Check now", "בדיקה כעת"), t("Edit address", "עריכת כתובת"),
                        t("Remove address", "הסרת כתובת")}, (dialog, index) -> {
                    if (index == 0) check(slot, current);
                    else if (index == 1) edit(slot, current);
                    else show(new AlertDialog.Builder(activity)
                            .setMessage(t("Remove this endpoint?", "להסיר את הכתובת הזו?"))
                            .setNegativeButton(t("Cancel", "ביטול"), (d, w) -> manage(slot))
                            .setPositiveButton(t("Remove", "הסרה"), (d, w) -> {
                                latest = null;
                                store.edit().remove("endpoint" + slot).apply();
                                showList();
                            }));
                }).setNegativeButton(t("Back", "חזרה"), (dialog, which) -> showList()));
    }

    private void edit(int slot, String current) {
        EditText input = new EditText(activity);
        input.setSingleLine(true);
        input.setTextDirection(View.TEXT_DIRECTION_LTR);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(256)});
        input.setText(current);
        input.setHint("https://192.168.1.10/health");
        AlertDialog dialog = show(new AlertDialog.Builder(activity).setTitle(t("Local endpoint", "כתובת מקומית"))
                .setMessage(t("Enter a private IPv4 HTTP or HTTPS address. Use HTTPS when supported.",
                        "הזינו כתובת IPv4 פרטית ב־HTTP או HTTPS. השתמשו ב־HTTPS כאשר ניתן."))
                .setView(input).setNegativeButton(t("Cancel", "ביטול"), (d, w) -> showList())
                .setPositiveButton(t("Save", "שמירה"), null));
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            URI uri;
            try { uri = ServerHealthEndpoint.parse(input.getText().toString()); }
            catch (IllegalArgumentException invalid) {
                input.setError(t("Use a private IPv4 address without credentials, query or fragment.",
                        "יש להזין כתובת IPv4 פרטית ללא פרטי כניסה, שאילתה או מקטע."));
                return;
            }
            latest = null;
            store.edit().putString("endpoint" + slot, uri.toASCIIString()).apply();
            dialog.dismiss();
            manage(slot);
        });
    }

    private void check(int slot, String value) {
        URI uri;
        try { uri = ServerHealthEndpoint.parse(value); }
        catch (IllegalArgumentException invalid) { edit(slot, value); return; }
        AlertDialog pending = show(new AlertDialog.Builder(activity)
                .setTitle(t("Checking local endpoint…", "הכתובת המקומית נבדקת…"))
                .setNegativeButton(t("Close", "סגירה"), null));
        AtomicBoolean dismissed = new AtomicBoolean();
        android.os.Handler timer = new android.os.Handler(android.os.Looper.getMainLooper());
        java.util.concurrent.atomic.AtomicReference<HttpURLConnection> connection = new java.util.concurrent.atomic.AtomicReference<>();
        Runnable deadline = () -> {
            if (!pending.isShowing()) return;
            pending.dismiss();
            if (usable()) { latest = new Check(scope,slot,0); report(slot,t("Check timed out","תם הזמן לבדיקה")); }
        };
        pending.setOnDismissListener(dialog -> {
            dismissed.set(true);
            timer.removeCallbacks(deadline);
            HttpURLConnection active = connection.getAndSet(null);
            if (active != null) new Thread(active::disconnect, "Nocturne health cleanup").start();
        });
        timer.postDelayed(deadline,6500);
        try {
            worker.execute(() -> {
                if (dismissed.get()) return;
                String status;
                int[] response = {-1};
                if (PROBE_ACTIVE.compareAndSet(false, true)) {
                    try { response[0]=0; status = probe(uri,connection,dismissed,response); }
                    finally { PROBE_ACTIVE.set(false); }
                } else {
                    status = t("A check is already running. Try again in a moment.",
                            "כבר מתבצעת בדיקה. נסו שוב בעוד רגע.");
                }
                final String result = status;
                activity.runOnUiThread(() -> {
                    if (!usable() || !pending.isShowing()) return;
                    pending.dismiss();
                    if (response[0]>=0 && value.equals(value(slot))) latest = new Check(scope,slot,response[0]);
                    report(slot, result);
                });
            });
        } catch (RejectedExecutionException unavailable) {
            pending.dismiss();
        }
    }

    private String probe(URI uri, java.util.concurrent.atomic.AtomicReference<HttpURLConnection> holder, AtomicBoolean dismissed, int[] response) {
        HttpURLConnection connection = null;
        long start = SystemClock.elapsedRealtime();
        try {
            connection = (HttpURLConnection) uri.toURL().openConnection(Proxy.NO_PROXY);
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setRequestMethod("HEAD");
            connection.setRequestProperty("Connection", "close");
            holder.set(connection);
            if (dismissed.get()) return "";
            int status = connection.getResponseCode();
            if (status < 100 || status > 599) return t("The server did not return an HTTP status.", "השרת לא החזיר קוד מצב HTTP.");
            response[0] = status;
            String message = status >= 200 && status < 300 ? t("Healthy", "תקין")
                    : status >= 300 && status < 400 ? t("Redirect skipped", "ההפניה לא בוצעה")
                    : status == 405 || status == 501 ? t("HEAD unsupported. Configure a health route that supports HEAD.",
                        "בדיקת HEAD אינה נתמכת. הגדירו נתיב בדיקה שתומך ב־HEAD.")
                    : t("Server returned an error status", "השרת החזיר קוד שגיאה");
            return message + "\n\nHTTP " + status + "   ·   " + (SystemClock.elapsedRealtime() - start) + " ms";
        } catch (SocketTimeoutException timeout) {
            return t("Timed out. Check the address and local connection.", "הבדיקה חרגה מהזמן. בדקו את הכתובת ואת הרשת המקומית.");
        } catch (SSLException tls) {
            return t("HTTPS verification failed. Check the server certificate and address.", "אימות HTTPS נכשל. בדקו את אישור השרת ואת הכתובת.");
        } catch (IOException | SecurityException unavailable) {
            return t("Server unavailable. Check that it is running and reachable.", "השרת אינו זמין. בדקו שהוא פועל ונגיש ברשת המקומית.");
        } finally {
            holder.set(null);
            if (connection != null) connection.disconnect();
        }
    }

    private void report(int slot, String result) {
        show(new AlertDialog.Builder(activity).setTitle(t("Server status", "מצב שרת"))
                .setMessage(result).setPositiveButton(t("Done", "סיום"), (dialog, which) -> manage(slot)));
    }

    private AlertDialog show(AlertDialog.Builder builder) {
        AlertDialog dialog = builder.show();
        style.accept(dialog);
        return dialog;
    }
}
