package com.almog.nocturnetv;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.net.ssl.HttpsURLConnection;

/** Free non-commercial Open-Meteo endpoints. No device location, account or API key. */
final class WeatherData {
    static final int MAX_BYTES = 48 * 1024;
    static final long FRESH = 30 * 60_000L;
    static final long MAX_AGE = 6 * 60 * 60_000L;

    static final class City {
        final String name, region;
        final double latitude, longitude;

        City(JSONObject place) throws JSONException {
            name = clean(place.optString("name"));
            region = clean(place.optString("admin1") + " " + place.optString("country"));
            latitude = place.getDouble("latitude");
            longitude = place.getDouble("longitude");
            if (name.isEmpty() || !(Math.abs(latitude) <= 90 && Math.abs(longitude) <= 180))
                throw new JSONException("Invalid location");
        }

        String encode() {
            try {
                return new JSONObject().put("name", name).put("admin1", region)
                        .put("latitude", latitude).put("longitude", longitude).toString();
            } catch (JSONException invalid) { return ""; }
        }

        String forecastUrl() {
            return "https://api.open-meteo.com/v1/forecast?latitude=" + latitude + "&longitude=" + longitude
                    + "&current=temperature_2m,weather_code,is_day,apparent_temperature"
                    + "&hourly=temperature_2m,precipitation_probability,weather_code"
                    + "&daily=temperature_2m_min,temperature_2m_max,weather_code"
                    + "&timezone=auto&forecast_days=5";
        }

        private static String clean(String input) {
            String name = input.replaceAll("[\\p{Cntrl}\\p{Cf}]", "").trim();
            return name.substring(0, Math.min(70, name.length()));
        }
    }

    static final class Point {
        final LocalDateTime time;
        final int temperature, code, rain, low;

        Point(LocalDateTime time, int temperature, int code, int rain, int low) {
            this.time = time;
            this.temperature = temperature;
            this.code = code;
            this.rain = rain;
            this.low = low;
        }
    }

    final LocalDateTime asOf;
    final int temperature, feels, code;
    final boolean day;
    final List<Point> hourly = new ArrayList<>();
    final List<Point> daily = new ArrayList<>();

    WeatherData(JSONObject response) throws JSONException {
        JSONObject current = response.getJSONObject("current");
        asOf = LocalDateTime.parse(current.getString("time"));
        temperature = degrees(current.getDouble("temperature_2m"));
        feels = degrees(current.optDouble("apparent_temperature", temperature));
        code = current.getInt("weather_code");
        day = current.optInt("is_day", 1) == 1;
        JSONObject hours = response.getJSONObject("hourly");
        JSONArray times = hours.getJSONArray("time");
        for (int i = 0; i < Math.min(128, times.length()) && hourly.size() < 12; i++) {
            LocalDateTime time = LocalDateTime.parse(times.getString(i));
            if (!time.isAfter(asOf)) continue;
            int rain = hours.getJSONArray("precipitation_probability").optInt(i, -1);
            hourly.add(new Point(time, degrees(hours.getJSONArray("temperature_2m").getDouble(i)),
                    hours.getJSONArray("weather_code").getInt(i), rain >= 0 && rain <= 100 ? rain : -1, 0));
        }
        JSONObject days = response.getJSONObject("daily");
        times = days.getJSONArray("time");
        for (int i = 0; i < Math.min(5, times.length()); i++) {
            LocalDate date = LocalDate.parse(times.getString(i));
            if (date.isBefore(asOf.toLocalDate())) continue;
            daily.add(new Point(date.atStartOfDay(), degrees(days.getJSONArray("temperature_2m_max").getDouble(i)),
                    days.getJSONArray("weather_code").getInt(i), -1,
                    degrees(days.getJSONArray("temperature_2m_min").getDouble(i))));
        }
        if (hourly.isEmpty() || daily.isEmpty()) throw new JSONException("Incomplete forecast");
    }

    private static int degrees(double value) throws JSONException {
        if (!(Math.abs(value) <= 110)) throw new JSONException("Invalid temperature");
        return (int) Math.round(value);
    }

    static List<City> cities(JSONObject data) {
        List<City> results = new ArrayList<>();
        JSONArray items = data.optJSONArray("results");
        if (items != null) for (int i = 0; i < Math.min(items.length(), 6); i++) {
            try { results.add(new City(items.getJSONObject(i))); }
            catch (JSONException ignored) { }
        }
        return results;
    }

    static List<City> search(String query, boolean hebrew) throws IOException, JSONException {
        String url = "https://geocoding-api.open-meteo.com/v1/search?count=6&language=" + (hebrew ? "he" : "en")
                + "&name=" + URLEncoder.encode(query, "UTF-8");
        return cities(new JSONObject(read(url)));
    }

    static String fetch(City city) throws IOException {
        return read(city.forecastUrl());
    }

    private static String read(String endpoint) throws IOException {
        HttpsURLConnection connection = (HttpsURLConnection) new URL(endpoint).openConnection();
        try {
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(4500);
            connection.setReadTimeout(5000);
            connection.setUseCaches(false);
            if (connection.getResponseCode() != 200) throw new IOException("Weather unavailable");
            try (InputStream stream = connection.getInputStream()) {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream(4096);
                byte[] bytes = new byte[4096];
                int count;
                while ((count = stream.read(bytes)) != -1) {
                    if (buffer.size() + count > MAX_BYTES || Thread.currentThread().isInterrupted())
                        throw new IOException("Forecast interrupted");
                    buffer.write(bytes, 0, count);
                }
                return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
            }
        } finally { connection.disconnect(); }
    }

    static String condition(int code, boolean hebrew) {
        switch (code) {
            case 0: return hebrew ? "בהיר" : "Clear";
            case 1: case 2: return hebrew ? "מעונן חלקית" : "Partly cloudy";
            case 3: return hebrew ? "מעונן" : "Cloudy";
            case 45: case 48: return hebrew ? "ערפל" : "Fog";
            case 51: case 53: case 55: case 56: case 57: return hebrew ? "טפטוף" : "Drizzle";
            case 61: case 63: case 65: case 66: case 67: case 80: case 81: case 82:
                return hebrew ? "גשם" : "Rain";
            case 71: case 73: case 75: case 77: case 85: case 86: return hebrew ? "שלג" : "Snow";
            case 95: case 96: case 99: return hebrew ? "סופת רעמים" : "Thunderstorm";
            default: return "";
        }
    }
}
