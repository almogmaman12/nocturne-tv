package com.almog.nocturnetv;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** One city and one forecast shared by all visible weather widgets. No background service. */
final class LucentWeather {
    private static final long RETRY = 5 * 60_000L;
    private final SharedPreferences store;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Set<Runnable> visible = new LinkedHashSet<>();
    private final Runnable due = this::refreshIfDue;
    private final ThreadPoolExecutor io = new ThreadPoolExecutor(0, 1, 10, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>());
    private WeatherData.City city;
    private WeatherData forecast;
    private long checked, nextAttempt;
    private boolean fetching, searching, failed;
    private int generation;

    LucentWeather(Context context) {
        store = context.getSharedPreferences("lucent_weather", Context.MODE_PRIVATE);
        try {
            city = new WeatherData.City(new JSONObject(store.getString("place", "")));
            checked = store.getLong("checked", 0);
            String saved = store.getString("forecast", "");
            if (age() <= WeatherData.MAX_AGE && !saved.isEmpty() && saved.length() <= WeatherData.MAX_BYTES)
                forecast = new WeatherData(new JSONObject(saved));
        } catch (Exception invalid) { forecast = null; }
    }

    WeatherData.City place() { return city; }
    WeatherData report() { return age() < WeatherData.MAX_AGE ? forecast : null; }
    boolean stale() { return age() >= WeatherData.FRESH; }
    boolean unavailable() { return failed; }

    private long age() {
        long delta = System.currentTimeMillis() - checked;
        return delta < 0 ? Long.MAX_VALUE : delta;
    }

    void choose(WeatherData.City location) {
        generation++;
        city = location;
        forecast = null;
        checked = nextAttempt = 0;
        fetching = failed = false;
        store.edit().clear().putString("place", city == null ? "" : city.encode()).apply();
        notifyViews();
        refreshIfDue();
    }

    void search(String query, boolean hebrew, Consumer<List<WeatherData.City>> callback) {
        if (searching) return;
        searching = true;
        int token = generation;
        io.execute(() -> {
            List<WeatherData.City> matches;
            try { matches = WeatherData.search(query, hebrew); }
            catch (Exception unavailable) { matches = null; }
            List<WeatherData.City> result = matches;
            main.post(() -> {
                searching = false;
                if (generation == token) callback.accept(result);
            });
        });
    }

    void observe(Runnable draw) {
        visible.add(draw);
        draw.run();
        refreshIfDue();
    }

    void stop(Runnable draw) {
        visible.remove(draw);
        if (visible.isEmpty()) main.removeCallbacks(due);
    }

    private void notifyViews() {
        for (Runnable draw : new ArrayList<>(visible)) draw.run();
    }

    private void refreshIfDue() {
        main.removeCallbacks(due);
        if (visible.isEmpty() || city == null || fetching) return;
        long wait = Math.max(nextAttempt - SystemClock.elapsedRealtime(),
                forecast == null ? 0 : WeatherData.FRESH - age());
        if (wait > 0) {
            main.postDelayed(due, wait);
            return;
        }
        fetching = true;
        int token = generation;
        WeatherData.City selected = city;
        io.execute(() -> {
            try {
                String raw = WeatherData.fetch(selected);
                WeatherData data = new WeatherData(new JSONObject(raw));
                main.post(() -> {
                    if (generation != token) return;
                    if (selected.encode().equals(store.getString("place", ""))) {
                        checked = System.currentTimeMillis();
                        store.edit().putString("forecast", raw).putLong("checked", checked).apply();
                        forecast = data;
                    }
                    finish(false);
                });
            } catch (Exception unavailable) {
                main.post(() -> { if (generation == token) finish(true); });
            }
        });
    }

    private void finish(boolean error) {
        fetching = false;
        failed = error;
        nextAttempt = SystemClock.elapsedRealtime() + (error ? RETRY : WeatherData.FRESH);
        notifyViews();
        refreshIfDue();
    }
}
