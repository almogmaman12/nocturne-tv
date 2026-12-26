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

    private static RoutineEngine.Rule rule(String name, RoutineEngine.Action action, String target) {
        RoutineEngine.Rule rule = new RoutineEngine.Rule();
        rule.name = name;
        rule.enabled = true;
        rule.action = action;
        rule.value = target;
        return rule;
    }

    private static void scenes() throws Exception {
        Context c = new Context();
        RoutineEngine engine = new RoutineEngine(c);
        RoutineEngine.Rule schedule = rule("Dusk",RoutineEngine.Action.WALLPAPER,"dusk");
        schedule.manual = false;
        check(engine.save(schedule));
        RoutineEngine.Rule scene = rule("Cinema",RoutineEngine.Action.THEME,"Indigo");
        scene.additionalSteps.add(new RoutineEngine.Step(RoutineEngine.Action.WALLPAPER,"tideline"));
        scene.additionalSteps.add(new RoutineEngine.Step(RoutineEngine.Action.AMBIENT,"black"));
        scene.priority = 2;
        scene.manual = false;
        check(engine.save(scene));
        RoutineEngine.Snapshot state = at("2026-12-20T20:00",0,false,true);
        java.util.List<String> applied = new java.util.ArrayList<>();
        RoutineEngine.Applier collect = (a,v) -> applied.add(v);
        check(engine.evaluate(state,collect,(a,v) -> true) == RoutineEngine.Result.APPLIED);
        check(applied.equals(java.util.Arrays.asList("Indigo","tideline","black")));
        check(engine.history().get(1).result == RoutineEngine.Result.CONFLICT);
        String raw = c.getSharedPreferences("lucent_routines",0).getString("rules_v1","");
        check(new org.json.JSONObject(raw).getInt("schema") == 2);
        check(!RoutineEngine.checkpoint(raw,true).getJSONArray("rules").getJSONObject(1).getBoolean("enabled"));
        check(RoutineEngine.checkpoint(raw,true).getJSONArray("rules").getJSONObject(1).getJSONArray("additionalSteps").length() == 2);
        engine = new RoutineEngine(c);
        check(engine.evaluate(state,collect) == RoutineEngine.Result.NONE);
        check(engine.rules().get(1).priority == 2);
        check(engine.history().get(0).applied == 3);
        applied.clear();
        check(engine.run(scene.id,state,collect,(a,v) -> a != RoutineEngine.Action.AMBIENT) == RoutineEngine.Result.FAILED);
        check(applied.isEmpty());
        check(engine.run(scene.id,state,(a,v) -> a == RoutineEngine.Action.THEME) == RoutineEngine.Result.PARTIAL);
        check(engine.history().get(0).applied == 1 && engine.history().get(0).total == 3);
        scene.additionalSteps.add(new RoutineEngine.Step(RoutineEngine.Action.SPACE,"2"));
        check(!engine.save(scene));
        scene.additionalSteps.set(2,new RoutineEngine.Step(RoutineEngine.Action.THEME,"Other"));
        check(!engine.save(scene));

        Context old = new Context();
        org.json.JSONObject legacy = new org.json.JSONObject(raw).put("schema",1);
        legacy.getJSONArray("rules").getJSONObject(1).remove("additionalSteps");
        legacy.getJSONArray("rules").getJSONObject(1).remove("priority");
        org.json.JSONObject legacyEvent = legacy.getJSONArray("history").getJSONObject(0);
        legacyEvent.remove("total");
        legacyEvent.remove("applied");
        legacy.getJSONArray("history").remove(1);
        old.getSharedPreferences("lucent_routines",0).edit().putString("rules_v1",legacy.toString()).commit();
        RoutineEngine migrated = new RoutineEngine(old);
        check(migrated.available() && migrated.rules().get(1).steps().size() == 1);
        check(migrated.history().get(0).total == 1 && migrated.history().get(0).applied == 1);

        Context triggerContext = new Context();
        RoutineEngine events = new RoutineEngine(triggerContext);
        RoutineEngine.Rule onReturn = rule("On return",RoutineEngine.Action.AMBIENT,"glass");
        onReturn.manual = false;
        onReturn.returnedFrom = "com.example.player";
        check(events.save(onReturn));
        RoutineEngine.Rule other = rule("Layout on return",RoutineEngine.Action.LAYOUT,"Evening");
        other.manual = false;
        other.returnedFrom = onReturn.returnedFrom;
        check(events.save(other));
        check(events.hasAutomaticRules());
        check(events.evaluate(state,collect) == RoutineEngine.Result.NONE);
        check(events.evaluateReturn("com.example.other",state,collect,collect) == RoutineEngine.Result.NONE);
        applied.clear();
        check(events.evaluateReturn(onReturn.returnedFrom,state,collect,(a,v) -> true) == RoutineEngine.Result.APPLIED);
        check(applied.equals(java.util.Arrays.asList("glass","Evening")));
        check(new RoutineEngine(triggerContext).evaluateReturn(onReturn.returnedFrom,state,collect,collect) == RoutineEngine.Result.NONE);
        onReturn.returnedFrom = "../unsupported";
        check(!events.save(onReturn));
    }

    private static void appActions() throws Exception {
        Context context = new Context();
        RoutineEngine engine = new RoutineEngine(context);
        RoutineEngine.Rule rule = rule("Open player",RoutineEngine.Action.OPEN_APP,"tv.player");
        RoutineEngine.Snapshot state = at("2026-12-20T20:00",0,false,true);
        rule.manual = false;
        check(!engine.save(rule));
        rule.manual = true;
        rule.additionalSteps.add(new RoutineEngine.Step(RoutineEngine.Action.WALLPAPER,"dusk"));
        check(!engine.save(rule));
        rule.additionalSteps.clear();
        check(engine.save(rule));
        check(engine.run(rule.id,state,(action,value) -> { throw new AssertionError(); }) == RoutineEngine.Result.BLOCKED);
        check(engine.evaluate(state,(action,value) -> { throw new AssertionError(); }) == RoutineEngine.Result.NONE);
        check(engine.runConfirmedApp(rule.id,"tv.other",state,value -> { throw new AssertionError(); },value -> true)
                == RoutineEngine.Result.BLOCKED);
        check(engine.runConfirmedApp(rule.id,rule.value,state,value -> { throw new AssertionError(); },value -> false)
                == RoutineEngine.Result.FAILED);
        check(engine.runConfirmedApp(rule.id,rule.value,state,"tv.player"::equals,value -> true)
                == RoutineEngine.Result.APPLIED);
        String stored = context.getSharedPreferences("lucent_routines",0).getString("rules_v1","");
        check(!RoutineEngine.checkpoint(stored,true).getJSONArray("rules").getJSONObject(0).getBoolean("enabled"));

        RoutineEngine.Rule pin = rule("Pin player",RoutineEngine.Action.CONTROL_SHORTCUT,"../system");
        check(!engine.save(pin));
        pin.value = "tv.player";
        pin.manual = false;
        check(engine.save(pin));
        check(engine.evaluate(state,(action,value) -> action == RoutineEngine.Action.CONTROL_SHORTCUT
                && value.equals("tv.player")) == RoutineEngine.Result.APPLIED);
        check(new RoutineEngine(context).history().get(0).action == RoutineEngine.Action.CONTROL_SHORTCUT);
    }

    private static void schedulePreview() {
        RoutineEngine.Rule rule = rule("Clock",RoutineEngine.Action.AMBIENT,"photos");
        rule.manual = false;
        rule.spaceId = 4;
        rule.start = 22 * 60;
        rule.end = 1 * 60;
        RoutineEngine.Snapshot current = at("2026-12-22T00:30",0,false,true);
        check(rule.windowOpen(current.now));
        check(rule.matchingDate(current) == null);
        check(rule.matchingDate(at("2026-12-22T00:30",4,false,true)).toString().equals("2026-12-21"));
        check(!rule.windowOpen(at("2026-12-22T01:00",4,false,true).now));
        rule.start = 2 * 60 + 30;
        rule.end = 4 * 60;
        ZonedDateTime spring = ZonedDateTime.parse("2026-03-29T01:00+01:00[Europe/Paris]");
        check(rule.nextStart(spring).equals(ZonedDateTime.parse("2026-03-29T03:00+02:00[Europe/Paris]")));
        rule.end = 2 * 60 + 45;
        check(rule.nextStart(spring).toLocalDate().equals(spring.toLocalDate().plusDays(1)));
        ZonedDateTime fall = ZonedDateTime.parse("2026-10-25T02:45+02:00[Europe/Paris]");
        check(rule.nextStart(fall).equals(ZonedDateTime.parse("2026-10-25T02:30+01:00[Europe/Paris]")));
    }

    public static void main(String[] args) throws Exception {
        appActions();
        schedulePreview();
        scenes();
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
