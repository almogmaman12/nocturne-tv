package com.almog.nocturnetv;

import android.app.Activity;
import android.app.AlertDialog;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.text.InputType;
import android.util.Base64;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Key;
import java.security.KeyStore;
import java.security.MessageDigest;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.spec.GCMParameterSpec;

final class IntegrationSupport {
    private static final String KEY_ALIAS = "nocturne-integration-secrets-v1";

    private IntegrationSupport() {}

    private static synchronized Key key() throws GeneralSecurityException, IOException {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        Key existing = store.getKey(KEY_ALIAS, null);
        if (existing != null) return existing;
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return generator.generateKey();
    }

    static String encrypt(String scope, String text) throws GeneralSecurityException, IOException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key());
        cipher.updateAAD(scope.getBytes(StandardCharsets.UTF_8));
        byte[] iv = cipher.getIV();
        byte[] data = cipher.doFinal(text.getBytes(StandardCharsets.UTF_8));
        ByteBuffer output = ByteBuffer.allocate(1 + iv.length + data.length);
        output.put((byte) iv.length).put(iv).put(data);
        return Base64.encodeToString(output.array(), Base64.NO_WRAP);
    }

    static String decrypt(String scope, String text) throws GeneralSecurityException, IOException {
        ByteBuffer input = ByteBuffer.wrap(Base64.decode(text, Base64.NO_WRAP));
        if (input.remaining() < 30 || input.get() != 12) throw new IOException("Invalid secret envelope");
        byte[] iv = new byte[12];
        input.get(iv);
        byte[] data = new byte[input.remaining()];
        input.get(data);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, iv));
        cipher.updateAAD(scope.getBytes(StandardCharsets.UTF_8));
        return new String(cipher.doFinal(data), StandardCharsets.UTF_8);
    }

    static HttpURLConnection open(String address) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setUseCaches(false);
        connection.setConnectTimeout(3500);
        connection.setReadTimeout(4500);
        return connection;
    }

    static void requireOk(HttpURLConnection connection) throws IOException {
        int status = connection.getResponseCode();
        if (status < 200 || status >= 300) throw new HttpStatus(status);
    }

    static final class HttpStatus extends IOException {
        final int status;
        HttpStatus(int status) {
            super("HTTP " + status);
            this.status = status;
        }
    }

    static byte[] read(InputStream input, int limit) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        while ((count = input.read(buffer)) != -1) {
            if (output.size() + count > limit || Thread.currentThread().isInterrupted()) {
                throw new IOException("Response exceeds limit or was cancelled");
            }
            output.write(buffer, 0, count);
        }
        return output.toByteArray();
    }

    static String digest(String value) {
        try {
            return hex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    static String hex(byte[] digest) {
        StringBuilder value = new StringBuilder(digest.length * 2);
        for (byte digit : digest) {
            value.append(Character.forDigit((digit & 0xff) >>> 4, 16));
            value.append(Character.forDigit(digit & 0xf, 16));
        }
        return value.toString();
    }

    static String encode(String value) {
        try {
            return java.net.URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20");
        } catch (java.io.UnsupportedEncodingException e) {
            throw new AssertionError(e);
        }
    }

    static void showDialog(AlertDialog dialog, boolean rtl) {
        dialog.show();
        dialog.getWindow().getDecorView().setLayoutDirection(direction(rtl));
    }

    private static int direction(boolean rtl) {
        return rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR;
    }

    static final class Form {
        final ScrollView scroll;
        final LinearLayout fields;
        final Activity activity;

        Form(Activity activity, boolean rtl) {
            this.activity = activity;
            scroll = new ScrollView(activity);
            scroll.setLayoutDirection(direction(rtl));
            fields = new LinearLayout(activity);
            fields.setOrientation(LinearLayout.VERTICAL);
            int inset = (int) (24 * activity.getResources().getDisplayMetrics().density);
            fields.setPadding(inset, 0, inset, inset / 2);
            scroll.addView(fields);
        }

        EditText field(String hint, String value, int variation) {
            EditText field = new EditText(activity);
            field.setInputType(InputType.TYPE_CLASS_TEXT | variation);
            field.setSingleLine(true);
            field.setTextSize(16);
            field.setHint(hint);
            field.setText(value);
            field.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
            field.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            if (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD) {
                field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
                field.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
            }
            fields.addView(field, new LinearLayout.LayoutParams(-1, -2));
            return field;
        }
    }
}
