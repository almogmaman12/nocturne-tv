package com.almog.nocturnetv;

import android.content.Context;
import java.time.ZonedDateTime;

public final class RoutineFixtures {
    private static int checks;

    private static void check(boolean condition) {
        checks++;
        if (!condition) throw new AssertionError("Routine check " + checks + " failed");
    }

    private static RoutineEngine.Snapshot at(String date, int space, boolean playing, boolean network) {
        return new RoutineEngine.Snapshot(ZonedDateTime.parse(date + "+02:00"), space, playing, network);
    }

    public static void main(String[] args) {
        Context context = new Context();
        RoutineEngine engine = new RoutineEngine(context);
        check(!engine.hasAutomaticRules());
        RoutineEngine.Rule rule = new RoutineEngine.Rule();
        rule.name = "Music at night";
        rule.action = RoutineEngine.Action.THEME;
        rule.value = "Midnight";
        rule.enabled = true;
        rule.manual = false;
        rule.days = 1; // Monday
        rule.start = 22 * 60;
        rule.end = 1 * 60;
        rule.playback = 1;
        rule.network = 2;
        rule.spaceId = 7;
        ZonedDateTime monday = ZonedDateTime.parse("2026-12-21T22:30+02:00");
        rule.playback = 2;
        check(rule.matchingDate(new RoutineEngine.Snapshot(monday,7,false,false,false,true)) == null);
        check(rule.matchingDate(new RoutineEngine.Snapshot(monday,7,false,false,true,false)) == null);
        check(rule.matchingDate(new RoutineEngine.Snapshot(monday,7,false,false,true,true)) != null);
        rule.playback = 1;
        check(engine.save(rule));
        check(engine.hasAutomaticRules());
        RoutineEngine.Applier applied = (action, value) -> {
            check(action == RoutineEngine.Action.THEME && value.equals("Midnight"));
            return true;
        };
        check(engine.evaluate(at("2026-12-21T21:59", 7, true, false), applied) == RoutineEngine.Result.NONE);
        check(engine.evaluate(at("2026-12-21T22:00", 3, true, false), applied) == RoutineEngine.Result.NONE);
        check(engine.evaluate(at("2026-12-21T22:00", 7, false, false), applied) == RoutineEngine.Result.NONE);
        check(engine.evaluate(at("2026-12-21T22:00", 7, true, true), applied) == RoutineEngine.Result.NONE);
        check(engine.evaluate(at("2026-12-22T01:00", 7, true, false), applied) == RoutineEngine.Result.NONE);
        check(engine.evaluate(at("2026-12-22T00:59", 7, true, false), applied) == RoutineEngine.Result.APPLIED);
        engine = new RoutineEngine(context);
        check(engine.evaluate(at("2026-12-22T00:59", 7, true, false), applied) == RoutineEngine.Result.NONE);
        check(engine.history().size() == 1 && !engine.history().get(0).manual);
        check(engine.history().get(0).result == RoutineEngine.Result.APPLIED);
        check(engine.rules().get(0).nextStart(at("2026-12-22T01:00", 7, true, false).now)
                .equals(at("2026-12-28T22:00", 7, true, false).now));
        check(engine.run(rule.id, at("2026-12-22T18:00", 1, true, false), applied) == RoutineEngine.Result.BLOCKED);
        check(engine.run(rule.id, at("2026-12-22T18:00", 7, true, false), applied) == RoutineEngine.Result.APPLIED);
        check(engine.history().get(0).manual);
        check(engine.evaluate(at("2026-12-28T22:00", 7, true, false), (a, v) -> false) == RoutineEngine.Result.FAILED);
        check(engine.evaluate(at("2026-12-28T22:05", 7, true, false), applied) == RoutineEngine.Result.NONE);
        check(engine.history().get(0).result == RoutineEngine.Result.FAILED);

        RoutineEngine.Rule unsafe = new RoutineEngine.Rule();
        unsafe.action = RoutineEngine.Action.SPACE;
        unsafe.name = "Bad target";
        unsafe.value = "../settings";
        check(!engine.save(unsafe));
        unsafe.value = "1";
        unsafe.name = "unsafe\u202ename";
        check(!engine.save(unsafe));
        unsafe.name = "Jump to Music";
        check(engine.save(unsafe));
        check(engine.run(unsafe.id, at("2026-12-29T22:00", 7, true, false), applied) == RoutineEngine.Result.BLOCKED);

        for (int i = 0; i < 30; i++) {
            check(engine.run(rule.id, at("2026-12-29T22:00", 7, true, false), (a, v) -> true) == RoutineEngine.Result.APPLIED);
        }
        check(engine.history().size() == 24);
        check(engine.clearHistory());
        check(new RoutineEngine(context).history().isEmpty());
        check(engine.evaluate(at("2026-12-28T22:05", 7, true, false), applied) == RoutineEngine.Result.NONE);
        check(LocalProfiles.select(context, "Guest", true));
        check(!engine.available());
        check(!engine.hasAutomaticRules());
        check(engine.run(rule.id, at("2026-12-29T22:00", 7, true, false), applied) == RoutineEngine.Result.BLOCKED);
        RoutineEngine guest = new RoutineEngine(context);
        check(guest.rules().isEmpty());
        check(guest.available());
        check(LocalProfiles.select(context, "Home", false));
        check(new RoutineEngine(context).rules().size() == 2);
        check(engine.remove(unsafe.id));
        check(new RoutineEngine(context).rules().size() == 1);

        context.getSharedPreferences("lucent_routines", 0).edit().putString("rules_v1", "corrupt").commit();
        RoutineEngine corrupt = new RoutineEngine(context);
        check(!corrupt.available());
        check(!corrupt.save(rule));
        check(context.getSharedPreferences("lucent_routines", 0).getString("rules_v1", "").equals("corrupt"));
        System.out.println(checks + " routine checks passed");
    }
}
