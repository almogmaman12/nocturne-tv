package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

public final class ProfileAccessFixtures {
    private static final long NOW = 1_800_000_000_000L;
    private static final String RECORD = "pin_record";
    private static int checks;

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private static SharedPreferences store(Context context, String suffix) {
        return context.getSharedPreferences("lucent_profile_access" + suffix, Context.MODE_PRIVATE);
    }

    private static String saved(Context context, String suffix) {
        return store(context, suffix).getString(RECORD, null);
    }

    private static void coversCreationAndIsolation() {
        Context context = new Context();
        check(!ProfileAccess.protectedProfile(context, ""), "Home opt-in");
        check(!ProfileAccess.verify(context, "", "0101", NOW), "unprotected scope cannot verify a PIN");
        check(ProfileAccess.protectedProfile(context, "_p0"), "invalid scope fails closed");
        check(ProfileAccess.protectedProfile(context, null), "missing scope fails closed");
        check(!ProfileAccess.create(context, "_p8", "0101"), "reject unknown slot");
        check(!ProfileAccess.create(context, "", "123"), "minimum length");
        check(!ProfileAccess.create(context, "", "123456789"), "maximum length");
        check(!ProfileAccess.create(context, "", " 1234"), "do not normalize");
        check(!ProfileAccess.create(context, "", "١٢٣٤"), "ASCII digits only");
        check(ProfileAccess.create(context, "", "0101"), "Home PIN created");
        check(ProfileAccess.create(context, "_p1", "0101"), "other profile PIN created");
        check(!saved(context, "").equals(saved(context, "_p1")), "unique salt for the same PIN");
        check(store(context, "").getAll().size() == 1, "one versioned record");
        check(saved(context, "").split(":")[1].length() == 22, "persistent salt is encoded");
        check(saved(context, "").split(":")[2].length() == 43, "persistent verifier is encoded");
        check(!ProfileAccess.create(context, "", "4321"), "cannot replace existing PIN");
        check(ProfileAccess.verify(context, "", "0101", NOW), "leading zero remains significant");
        check(!ProfileAccess.verify(context, "", "1010", NOW), "wrong PIN denied");
        check(ProfileAccess.verify(context, "_p1", "0101", NOW), "failure state confined to Home");
        check(!ProfileAccess.remove(context, "_p1", "1010"), "wrong PIN cannot remove protection");
        check(ProfileAccess.remove(context, "_p1", "0101"), "verified removal");
        check(!ProfileAccess.protectedProfile(context, "_p1"), "other profile is unprotected");
        check(ProfileAccess.protectedProfile(context, ""), "Home retains PIN");
        check(ProfileAccess.create(context, "_p7", "12345678"), "eight digits in last slot");
        check(ProfileAccess.verify(context, "_p7", "12345678", NOW), "last slot PIN usable");
    }

    private static void coversCooldown() {
        Context context = new Context();
        check(ProfileAccess.create(context, "_p2", "0123"), "protected profile created");
        long now = NOW;
        for (int attempt = 0; attempt < 4; attempt++) {
            check(!ProfileAccess.verify(context, "_p2", "bad", now), "record each mismatch");
            check(ProfileAccess.remainingMillis(context, "_p2", now) == 0, "initial tries have no cooldown");
        }
        for (long delay : new long[]{2_000, 4_000, 8_000, 16_000, 32_000, 60_000, 60_000}) {
            check(!ProfileAccess.verify(context, "_p2", "bad", now), "wrong PIN denied after previous cooldown");
            check(ProfileAccess.remainingMillis(context, "_p2", now) == delay, "cooldown increases to cap");
            String before = saved(context, "_p2");
            check(!ProfileAccess.verify(context, "_p2", "0123", now + delay - 1), "correct PIN held during cooldown");
            check(before.equals(saved(context, "_p2")), "cooldown attempts do not prolong it");
            now += delay;
        }
        check(ProfileAccess.verify(context, "_p2", "0123", now), "valid PIN accepted at cooldown deadline");
        check(saved(context, "_p2").endsWith(":0:0"), "successful verification clears failure state");
        check(!ProfileAccess.verify(context, "_p2", "1234", now), "failure counter restarts");
        check(ProfileAccess.remainingMillis(context, "_p2", now) == 0, "fresh failures do not retain the delay");

        for (int attempt = 0; attempt < 4; attempt++)
            check(!ProfileAccess.verify(context, "_p2", "bad", now), "reenter cooldown");
        long earlier = NOW - 120_000;
        check(!ProfileAccess.verify(context, "_p2", "0123", earlier), "backward clock does not bypass cooldown");
        check(ProfileAccess.remainingMillis(context, "_p2", earlier) == 2_000, "clock change keeps a bounded cooldown");
        check(ProfileAccess.verify(context, "_p2", "0123", earlier + 2_000), "bounded cooldown still expires");
    }

    private static void coversFailedWrites() {
        Context context = new Context();
        SharedPreferences prefs = store(context, "_p3");
        prefs.failNextCommit();
        check(!ProfileAccess.create(context, "_p3", "2468"), "create reports commit failure");
        check(!ProfileAccess.protectedProfile(context, "_p3"), "failed creation rolls back");
        check(ProfileAccess.create(context, "_p3", "2468"), "can safely retry creation");
        String original = saved(context, "_p3");
        prefs.failNextCommit();
        check(!ProfileAccess.verify(context, "_p3", "wrong", NOW), "wrong PIN denied on failure-counter commit error");
        check(original.equals(saved(context, "_p3")), "failed counter commit restores record");
        check(!ProfileAccess.verify(context, "_p3", "wrong", NOW), "counter write can retry");
        String withFailure = saved(context, "_p3");
        prefs.failNextCommit();
        check(!ProfileAccess.verify(context, "_p3", "2468", NOW), "failed verification write denies unlock");
        check(withFailure.equals(saved(context, "_p3")), "verification restores retry state on commit error");
        prefs.failNextCommit();
        check(!ProfileAccess.remove(context, "_p3", "2468"), "remove reports commit failure");
        check(withFailure.equals(saved(context, "_p3")), "failed removal keeps protection and attempts");
        check(ProfileAccess.verify(context, "_p3", "2468", NOW), "PIN remains usable after write error");
    }

    private static void coversCorruption() {
        Context context = new Context();
        SharedPreferences prefs = store(context, "_p4");
        check(ProfileAccess.create(context, "_p4", "3210"), "protected profile created");
        String valid = saved(context, "_p4");
        String base = valid.substring(0, valid.lastIndexOf(":0:0"));
        for (String corrupt : new String[]{"", "2" + valid.substring(1), "1:bad:short:0:0",
                base + ":5:0", base + ":11:99", base + ":00:0", base + ":0:-9"}) {
            prefs.edit().putString(RECORD, corrupt).commit();
            check(ProfileAccess.protectedProfile(context, "_p4"), "malformed record remains protected");
            check(!ProfileAccess.create(context, "_p4", "3210"), "cannot replace malformed protection");
            check(!ProfileAccess.verify(context, "_p4", "3210", NOW), "malformed record cannot verify");
            check(!ProfileAccess.remove(context, "_p4", "3210"), "malformed record cannot be removed");
            check(corrupt.equals(saved(context, "_p4")), "malformed record retained");
        }
        prefs.edit().putInt(RECORD, 1).commit();
        check(ProfileAccess.protectedProfile(context, "_p4"), "wrong preference type fails closed");
        check(!ProfileAccess.verify(context, "_p4", "3210", NOW), "wrong type cannot verify");
    }

    private static void coversConcurrentCreation() throws InterruptedException {
        Context context = new Context();
        store(context, "_p5");
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        Thread[] workers = new Thread[2];
        for (int i = 0; i < workers.length; i++) {
            workers[i] = new Thread(() -> {
                try {
                    start.await();
                    if (ProfileAccess.create(context, "_p5", "3141")) successes.incrementAndGet();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            });
            workers[i].start();
        }
        start.countDown();
        for (Thread worker : workers) worker.join();
        check(successes.get() == 1, "one concurrent creation succeeds");
        check(ProfileAccess.verify(context, "_p5", "3141", NOW), "winning PIN is durable");
    }

    public static void main(String[] args) throws InterruptedException {
        coversCreationAndIsolation();
        coversCooldown();
        coversFailedWrites();
        coversCorruption();
        coversConcurrentCreation();
        System.out.println("Profile PIN checks passed (" + checks + " checks)");
    }
}
