package com.almog.nocturnetv;

import java.net.URI;
import java.util.regex.Pattern;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

/** A single explicit HTTPS sensor request with no discovery or action routes. */
final class HomeAssistantEndpoint {
    static final int MAX_RESPONSE = 32_768;
    static final int MAX_TOKEN = 4096;
    private static final Pattern ENTITY = Pattern.compile("(?:sensor|binary_sensor)\\.[a-z0-9_]{1,128}");
    private static final Pattern TOKEN = Pattern.compile("[a-zA-Z0-9._~+/-]{1," + MAX_TOKEN + "}");

    final String origin;
    final String entity;

    HomeAssistantEndpoint(String address, String entity) {
        URI uri = ServerHealthEndpoint.parse(address);
        String path = uri.getRawPath();
        if (!"https".equals(uri.getScheme()) || !(path.isEmpty() || "/".equals(path))
                || entity == null || !ENTITY.matcher(entity).matches()) {
            throw new IllegalArgumentException("Invalid Home Assistant configuration");
        }
        origin = "https://" + uri.getRawAuthority();
        this.entity = entity;
    }

    String address() { return origin + "/api/states/" + entity; }

    static boolean validToken(String token) {
        return token != null && TOKEN.matcher(token).matches();
    }

    String status(String response) throws JSONException {
        if (response == null || response.length() > MAX_RESPONSE) throw new JSONException("Invalid response size");
        boundDepth(response);
        JSONTokener parser = new JSONTokener(response);
        Object value = parser.nextValue();
        if (!(value instanceof JSONObject) || parser.nextClean() != 0) throw new JSONException("Invalid response");
        JSONObject document = (JSONObject) value;
        if (!entity.equals(document.opt("entity_id"))) throw new JSONException("Unexpected sensor");
        String state = display(document.get("state"), 96);
        if (state.isEmpty()) throw new JSONException("Invalid sensor state");
        JSONObject properties = document.optJSONObject("attributes");
        Object rawUnit = properties == null ? null : properties.opt("unit_of_measurement");
        if (rawUnit == null || rawUnit == JSONObject.NULL || "unknown".equals(state) || "unavailable".equals(state)) return state;
        String unit = display(rawUnit, 24);
        return unit.isEmpty() ? state : state + " " + unit;
    }

    private static String display(Object value, int limit) {
        if (!(value instanceof String)) return "";
        String text = (String) value;
        if (text.length() > limit || text.codePoints().anyMatch(c -> Character.isISOControl(c)
                || Character.getType(c) == Character.FORMAT
                || Character.getType(c) == Character.LINE_SEPARATOR
                || Character.getType(c) == Character.PARAGRAPH_SEPARATOR)) return "";
        return text.trim();
    }

    private static void boundDepth(String response) throws JSONException {
        int depth = 0;
        boolean quoted = false, escaped = false;
        for (int i = 0; i < response.length(); i++) {
            char c = response.charAt(i);
            if (quoted) {
                if (escaped) escaped = false;
                else if (c == '\\') escaped = true;
                else if (c == '"') quoted = false;
            } else if (c == '"') quoted = true;
            else if (c == '{' || c == '[') {
                if (++depth > 12) throw new JSONException("Response depth");
            } else if (c == '}' || c == ']') {
                if (--depth < 0) throw new JSONException("Response syntax");
            } else if (c == '\'' || c == '/' || c == '#' || c == 0) {
                throw new JSONException("Response syntax");
            }
        }
        if (quoted || depth != 0) throw new JSONException("Response syntax");
    }
}
