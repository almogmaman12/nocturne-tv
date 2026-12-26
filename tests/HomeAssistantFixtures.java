package com.almog.nocturnetv;

import org.json.JSONException;
import org.json.JSONObject;

public final class HomeAssistantFixtures {
    private static int checks;

    private static void check(boolean value) {
        if (!value) throw new AssertionError("Home Assistant check " + (checks + 1));
        checks++;
    }

    private static void rejects(String address, String entity) {
        try { new HomeAssistantEndpoint(address, entity); }
        catch (IllegalArgumentException expected) { checks++; return; }
        throw new AssertionError("Invalid sensor destination was accepted");
    }

    private static void rejects(HomeAssistantEndpoint endpoint, String response) {
        try { endpoint.status(response); }
        catch (JSONException expected) { checks++; return; }
        throw new AssertionError("Invalid sensor response was accepted");
    }

    public static void main(String[] args) throws Exception {
        String sensor = "sensor.temperature";
        HomeAssistantEndpoint endpoint = new HomeAssistantEndpoint("https://192.168.1.5:8123/", sensor);
        check("https://192.168.1.5:8123".equals(endpoint.origin));
        check("https://192.168.1.5:8123/api/states/sensor.temperature".equals(endpoint.address()));
        check("https://10.0.0.8/api/states/binary_sensor.door_1".equals(
                new HomeAssistantEndpoint("https://10.0.0.8", "binary_sensor.door_1").address()));
        for (String address : new String[]{"http://192.168.1.5", "https://127.0.0.1", "https://172.32.0.1", "https://192.168.1.05",
                "https://homeassistant.local", "https://[::1]", "https://192.168.1.5:65536", "https://user@192.168.1.5",
                "https://192.168.1.5/?url=foo", "https://192.168.1.5/api", "https://192.168.1.5/#x", "https://192.168.1.5/%2e%2e"})
            rejects(address, sensor);
        for (String entity : new String[]{"switch.lamp","lock.door","light.kitchen","sensor.foo/bar","sensor.foo?x","sensor.foo%2f",
                "sensor.UPPER", "sensor.", "sensor.foo.bar","sensor.foo-bar","sensor.foo\n","sensor.\u202efoo"})
            rejects("https://172.16.0.1", entity);
        check(HomeAssistantEndpoint.validToken("header.PAYLOAD.signature"));
        check(!HomeAssistantEndpoint.validToken(null));
        check(!HomeAssistantEndpoint.validToken("bad\r\nHost: elsewhere"));
        check(!HomeAssistantEndpoint.validToken("foo bar"));
        check(!HomeAssistantEndpoint.validToken(new String(new char[HomeAssistantEndpoint.MAX_TOKEN+1]).replace('\0','A')));

        JSONObject body = new JSONObject().put("entity_id",sensor).put("state","23.5")
                .put("attributes",new JSONObject().put("unit_of_measurement","°C").put("private","unused"));
        check("23.5 °C".equals(endpoint.status(body.toString())));
        check("unavailable".equals(endpoint.status(body.put("state","unavailable").toString())));
        check("unknown".equals(endpoint.status(body.put("state","unknown").toString())));
        check("טוב".equals(endpoint.status(body.put("state","טוב")
                .put("attributes",new JSONObject().put("unit_of_measurement","\u202e")).toString())));
        rejects(endpoint,body.put("state",7).toString());
        rejects(endpoint,body.put("state","line\nbreak").toString());
        rejects(endpoint,body.put("state","23.5").put("entity_id","sensor.other").toString());
        rejects(endpoint,body.put("entity_id",sensor).toString()+"[]");
        rejects(endpoint,body.put("unread",new String(new char[HomeAssistantEndpoint.MAX_RESPONSE]).replace('\0','x')).toString());
        rejects(endpoint,new String(new char[20]).replace("\0","{"));
        System.out.println("Home Assistant checks passed: " + checks);
    }
}
