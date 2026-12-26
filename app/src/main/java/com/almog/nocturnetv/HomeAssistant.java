package com.almog.nocturnetv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.Proxy;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import javax.net.ssl.HttpsURLConnection;

import org.json.JSONObject;

/** Profile-scoped settings, manual requests and screen-local results. */
final class HomeAssistant {
    private static final String CONFIG = "configuration";
    private final Activity activity;
    private final boolean hebrew;
    private final Executor worker;
    private final Consumer<AlertDialog> style;
    private final SharedPreferences store;
    private final String profile;

    static boolean configured(Context context) {
        return context.getSharedPreferences("nocturne_home_assistant"+LocalProfiles.suffix(context),
                Context.MODE_PRIVATE).contains(CONFIG);
    }

    static void show(Activity activity, boolean hebrew, Executor worker, Consumer<AlertDialog> style) {
        new HomeAssistant(activity, hebrew, worker, style).menu();
    }

    private HomeAssistant(Activity activity, boolean hebrew, Executor worker, Consumer<AlertDialog> style) {
        this.activity = activity;
        this.hebrew = hebrew;
        this.worker = worker;
        this.style = style;
        profile = LocalProfiles.suffix(activity);
        store = activity.getSharedPreferences("nocturne_home_assistant" + profile, Context.MODE_PRIVATE);
    }

    private String t(String english, String hebrew) { return this.hebrew ? hebrew : english; }
    private String title() { return "Home Assistant"; }

    private boolean active() {
        return !activity.isDestroyed() && !activity.isFinishing() && profile.equals(LocalProfiles.suffix(activity));
    }

    private void menu() {
        if (!active()) return;
        boolean configured = store.contains(CONFIG);
        String[] labels = configured
                ? new String[]{t("Refresh sensor status", "רענון מצב החיישן"),
                        t("Replace configuration", "החלפת ההגדרות"), t("Forget connection", "שכחת החיבור")}
                : new String[]{t("Set up a sensor", "הגדרת חיישן")};
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle(title())
                .setItems(labels, (d, i) -> {
                    if (!configured || i == 1) setup();
                    else if (i == 0) refresh();
                    else forget();
                })
                .setNegativeButton(t("Close", "סגירה"), null).show();
        style.accept(dialog);
    }

    private void setup() {
        if (!active()) return;
        IntegrationSupport.Form fields = new IntegrationSupport.Form(activity, hebrew);
        EditText address = fields.field(t("Private HTTPS address", "כתובת HTTPS פרטית"), "",
                InputType.TYPE_TEXT_VARIATION_URI);
        EditText entity = fields.field(t("Entity ID, e.g. sensor.room_temperature",
                "מזהה ישות, למשל sensor.room_temperature"), "", InputType.TYPE_TEXT_VARIATION_URI);
        EditText secret = fields.field(t("Long-lived access token", "אסימון גישה ארוך טווח"), "",
                InputType.TYPE_TEXT_VARIATION_PASSWORD);
        address.setFilters(new InputFilter[]{new InputFilter.LengthFilter(256)});
        entity.setFilters(new InputFilter[]{new InputFilter.LengthFilter(142)});
        secret.setFilters(new InputFilter[]{new InputFilter.LengthFilter(HomeAssistantEndpoint.MAX_TOKEN)});
        secret.setSaveEnabled(false);
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle(title())
                .setMessage(t("Use a certificate the TV trusts and a sensor or binary sensor entity.",
                        "השתמשו בתעודה שהטלוויזיה נותנת בה אמון ובישות חיישן או חיישן בינארי."))
                .setView(fields.scroll)
                .setNegativeButton(t("Cancel", "ביטול"), (d, i) -> menu())
                .setPositiveButton(t("Save", "שמירה"), null).create();
        if (dialog.getWindow() != null) dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.setOnDismissListener(d -> secret.getText().clear());
        dialog.show();
        style.accept(dialog);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (!active()) { dialog.dismiss(); return; }
            HomeAssistantEndpoint endpoint;
            String token = secret.getText().toString().trim();
            try {
                endpoint = new HomeAssistantEndpoint(address.getText().toString(), entity.getText().toString().trim());
                if (!HomeAssistantEndpoint.validToken(token)) throw new IllegalArgumentException();
            } catch (IllegalArgumentException invalid) {
                secret.setError(t("Check the private HTTPS address, entity ID and access token.",
                        "בדקו את כתובת ה־HTTPS הפרטית, מזהה הישות ואסימון הגישה."));
                return;
            }
            dialog.dismiss();
            run(t("Saving configuration…", "שומר את ההגדרות…"), false, () -> {
                JSONObject record = new JSONObject().put("origin", endpoint.origin).put("entity", endpoint.entity)
                        .put("secret", IntegrationSupport.encrypt(aad(endpoint), token));
                if (!active() || !store.edit().putString(CONFIG, record.toString()).commit())
                    throw new IOException("Save failed");
                return t("Configuration saved. Refresh to read the sensor.",
                        "ההגדרות נשמרו. רעננו כדי לקרוא את החיישן.");
            });
        });
    }

    private String aad(HomeAssistantEndpoint endpoint) {
        return "home-assistant/v1/" + profile + "/" + endpoint.address();
    }

    private void refresh() {
        run(t("Reading sensor…", "קורא את החיישן…"), true, () -> {
            JSONObject record = new JSONObject(store.getString(CONFIG, ""));
            HomeAssistantEndpoint endpoint = new HomeAssistantEndpoint(record.getString("origin"), record.getString("entity"));
            String token = IntegrationSupport.decrypt(aad(endpoint), record.getString("secret"));
            if (!active() || !HomeAssistantEndpoint.validToken(token)) throw new IOException("Invalid configuration");
            return fetch(endpoint, token);
        });
    }

    private String fetch(HomeAssistantEndpoint endpoint, String token) throws Exception {
        HttpsURLConnection connection = (HttpsURLConnection) new URL(endpoint.address()).openConnection(Proxy.NO_PROXY);
        long deadline = SystemClock.elapsedRealtime() + 9000;
        try {
            connection.setRequestMethod("GET");
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setConnectTimeout(3500);
            connection.setReadTimeout(4500);
            connection.setRequestProperty("Authorization", "Bearer " + token);
            connection.setRequestProperty("Accept", "application/json");
            if (connection.getResponseCode() != 200 || connection.getContentLength() > HomeAssistantEndpoint.MAX_RESPONSE)
                throw new IOException("Sensor unavailable");
            try (InputStream input = connection.getInputStream()) {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                byte[] chunk = new byte[4096];
                int n;
                while ((n = input.read(chunk)) != -1) {
                    if (buffer.size() + n > HomeAssistantEndpoint.MAX_RESPONSE || SystemClock.elapsedRealtime() > deadline
                            || Thread.currentThread().isInterrupted()) throw new IOException("Response limit");
                    buffer.write(chunk, 0, n);
                }
                String response = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(buffer.toByteArray())).toString();
                String state = endpoint.status(response);
                if (state.contains(token)) throw new IOException("Unusable sensor state");
                if ("unavailable".equals(state)) state = t("Unavailable", "לא זמין");
                if ("unknown".equals(state)) state = t("Unknown", "לא ידוע");
                if (endpoint.entity.startsWith("binary_sensor.")) {
                    if ("on".equals(state)) state = t("On", "פעיל");
                    if ("off".equals(state)) state = t("Off", "כבוי");
                }
                return endpoint.entity + "\n" + state;
            }
        } finally {
            connection.disconnect();
        }
    }

    private void forget() {
        if (!active()) return;
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle(t("Forget this connection?", "לשכוח את החיבור?"))
                .setMessage(t("This removes the endpoint and saved token from this profile.",
                        "הכתובת והאסימון השמור יימחקו מהפרופיל הזה."))
                .setNegativeButton(t("Cancel", "ביטול"), (d, i) -> menu())
                .setPositiveButton(t("Forget", "שכחה"), (d, i) -> run(t("Removing configuration…", "מסיר את ההגדרות…"),
                        false, () -> {
                            if (!active() || !store.edit().remove(CONFIG).commit()) throw new IOException("Removal failed");
                            return t("Connection forgotten.", "החיבור נשכח.");
                        })).show();
        style.accept(dialog);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
    }

    private interface Operation { String execute() throws Exception; }

    private void run(String message, boolean reading, Operation operation) {
        if (!active()) return;
        AlertDialog busy = new AlertDialog.Builder(activity).setTitle(title()).setMessage(message)
                .setCancelable(false).show();
        style.accept(busy);
        worker.execute(() -> {
            String result;
            try {
                result = operation.execute();
            } catch (Exception failed) {
                result = reading ? t("Sensor unavailable. Check the TLS certificate, entity and access token.",
                        "החיישן אינו זמין. בדקו את תעודת ה־TLS, מזהה הישות ואסימון הגישה.")
                        : t("Configuration could not be updated.", "לא ניתן לעדכן את ההגדרות.");
            }
            String display = result;
            activity.runOnUiThread(() -> {
                if (!activity.isDestroyed() && !activity.isFinishing()) busy.dismiss();
                if (!active()) return;
                AlertDialog status = new AlertDialog.Builder(activity).setTitle(title()).setMessage(display)
                        .setPositiveButton(t("Back", "חזרה"), (d, i) -> menu()).show();
                style.accept(status);
            });
        });
    }
}
