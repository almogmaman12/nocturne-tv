package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.function.LongSupplier;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Optional launcher-only PINs. Keep this store out of profile and Space transfers. */
final class ProfileAccess {
    private static final String STORE_PREFIX = "lucent_profile_access";
    private static final String RECORD = "pin_record";
    private static final String VERSION = "1";
    private static final int SALT_BYTES = 16;
    private static final int HASH_BYTES = 32;
    private static final int ITERATIONS = 300_000;
    private static final int MAX_FAILURES = 10;
    private static final long MAX_WAIT_MS = 60_000;
    private static final SecureRandom RANDOM = new SecureRandom();

    private ProfileAccess() {}

    static boolean protectedProfile(Context context, String suffix) {
        SharedPreferences store = preferences(context, suffix);
        return store == null || store.contains(RECORD);
    }

    static boolean create(Context context, String suffix, String pin) {
        SharedPreferences store = preferences(context, suffix);
        if (store == null || !validPin(pin)) return false;
        synchronized (store) {
            if (store.contains(RECORD)) return false;
            byte[] salt = new byte[SALT_BYTES];
            RANDOM.nextBytes(salt);
            byte[] hash = null;
            try {
                hash = derive(pin, salt);
                return replace(store, null, new Entry(salt, hash, 0, 0).encode());
            } catch (GeneralSecurityException unavailable) {
                return false;
            } finally {
                if (hash != null) Arrays.fill(hash, (byte) 0);
            }
        }
    }

    static boolean verify(Context context, String suffix, String pin) {
        return match(context, suffix, pin, System::currentTimeMillis, false);
    }

    static boolean remove(Context context, String suffix, String pin) {
        return match(context, suffix, pin, System::currentTimeMillis, true);
    }

    static long remainingMillis(Context context, String suffix) {
        return remainingMillis(context, suffix, System.currentTimeMillis());
    }

    // Explicit clock values support deterministic cooldown tests.
    static boolean verify(Context context, String suffix, String pin, long now) {
        return match(context, suffix, pin, () -> now, false);
    }

    static long remainingMillis(Context context, String suffix, long now) {
        SharedPreferences store = preferences(context, suffix);
        if (store == null) return 0;
        synchronized (store) {
            Entry entry = Entry.read(store.getAll().get(RECORD));
            return entry == null ? 0 : entry.remaining(now);
        }
    }

    private static boolean match(Context context, String suffix, String pin,
            LongSupplier clock, boolean remove) {
        SharedPreferences store = preferences(context, suffix);
        if (store == null) return false;
        synchronized (store) {
            Object saved = store.getAll().get(RECORD);
            Entry entry = Entry.read(saved);
            if (entry == null) return false;
            String original = (String) saved;
            long now = clock.getAsLong();
            long wait = entry.remaining(now);
            if (wait > 0) {
                // If the wall clock moves back, restart the bounded cooldown from the new time.
                if (entry.retryAt - now > delay(entry.failures))
                    replace(store, original, entry.withCooldown(entry.failures, now + delay(entry.failures)).encode());
                return false;
            }
            if (!matches(pin, entry)) {
                int failures = Math.min(entry.failures + 1, MAX_FAILURES);
                long delay = delay(failures);
                long retryAt = delay == 0 ? 0 : now + delay;
                replace(store, original, entry.withCooldown(failures, retryAt).encode());
                return false;
            }
            if (remove) return replace(store, original, null);
            return entry.failures == 0 || replace(store, original, entry.withCooldown(0, 0).encode());
        }
    }

    private static boolean matches(String pin, Entry entry) {
        if (!validPin(pin)) return false;
        byte[] supplied = null;
        try {
            supplied = derive(pin, entry.salt);
            return MessageDigest.isEqual(entry.hash, supplied);
        } catch (GeneralSecurityException unavailable) {
            return false;
        } finally {
            if (supplied != null) Arrays.fill(supplied, (byte) 0);
        }
    }

    private static byte[] derive(String pin, byte[] salt) throws GeneralSecurityException {
        char[] password = pin.toCharArray();
        try {
            PBEKeySpec spec = new PBEKeySpec(password, salt, ITERATIONS, HASH_BYTES * 8);
            try {
                return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            } finally {
                spec.clearPassword();
            }
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private static SharedPreferences preferences(Context context, String suffix) {
        if (suffix == null || !suffix.matches("(?:|_p[1-7])")) return null;
        return context.getSharedPreferences(STORE_PREFIX + suffix, Context.MODE_PRIVATE);
    }

    private static boolean validPin(String pin) {
        return pin != null && pin.matches("[0-9]{4,8}");
    }

    private static long delay(int failures) {
        return failures < 5 ? 0 : Math.min(MAX_WAIT_MS, 2_000L << (failures - 5));
    }

    private static boolean replace(SharedPreferences store, String original, String next) {
        if (write(store, next)) return true;
        // Android can expose a failed commit in memory. Restore the last value before returning.
        write(store, original);
        return false;
    }

    private static boolean write(SharedPreferences store, String value) {
        SharedPreferences.Editor editor = store.edit();
        if (value == null) editor.remove(RECORD);
        else editor.putString(RECORD, value);
        return editor.commit();
    }

    private static final class Entry {
        final byte[] salt;
        final byte[] hash;
        final int failures;
        final long retryAt;

        Entry(byte[] salt, byte[] hash, int failures, long retryAt) {
            this.salt = salt;
            this.hash = hash;
            this.failures = failures;
            this.retryAt = retryAt;
        }

        Entry withCooldown(int count, long deadline) {
            return new Entry(salt, hash, count, deadline);
        }

        long remaining(long now) {
            return retryAt > now ? Math.min(delay(failures), retryAt - now) : 0;
        }

        String encode() {
            Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
            return VERSION + ":" + encoder.encodeToString(salt) + ":" + encoder.encodeToString(hash)
                    + ":" + failures + ":" + retryAt;
        }

        static Entry read(Object stored) {
            if (!(stored instanceof String) || ((String) stored).length() > 96) return null;
            String[] fields = ((String) stored).split(":", -1);
            if (fields.length != 5 || !VERSION.equals(fields[0])) return null;
            try {
                Base64.Decoder decoder = Base64.getUrlDecoder();
                byte[] salt = decoder.decode(fields[1]);
                byte[] hash = decoder.decode(fields[2]);
                int failures = Integer.parseInt(fields[3]);
                long retryAt = Long.parseLong(fields[4]);
                if (salt.length != SALT_BYTES || hash.length != HASH_BYTES
                        || failures < 0 || failures > MAX_FAILURES || retryAt < 0
                        || (delay(failures) == 0) != (retryAt == 0)) return null;
                Entry entry = new Entry(salt, hash, failures, retryAt);
                return entry.encode().equals(stored) ? entry : null;
            } catch (IllegalArgumentException invalid) {
                return null;
            }
        }
    }
}
