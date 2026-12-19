package com.almog.nocturnetv;

public final class ServerHealthFixtures {
    private static int cases;

    private static void verify(String input, boolean expected) {
        boolean accepted;
        try {
            ServerHealthEndpoint.parse(input);
            accepted = true;
        } catch (IllegalArgumentException rejected) {
            accepted = false;
        }
        if (accepted != expected) throw new AssertionError("Unexpected validation result for case " + cases);
        cases++;
    }

    public static void main(String[] args) {
        for (String good : new String[]{
                "http://10.0.0.2", "https://172.16.5.20:443/status", "http://172.31.255.254:8080/",
                "https://192.168.0.11/ready", " http://192.168.1.20/check%20status "
        }) verify(good, true);
        for (String bad : new String[]{
                null, "", "ftp://192.168.1.1", "http://example.org", "http://192.169.1.1", "http://172.32.1.1",
                "http://172.15.1.1", "http://100.64.0.1", "http://169.254.169.254", "http://127.0.0.1",
                "http://[::1]/", "http://192.168.001.1", "http://192.168.0.256", "http://3232235777",
                "http://10.1", "http://192.168.1.1:0/a", "http://192.168.1.1:65536/a",
                "http://192.168.1.1:/a", "http://192.168.1.1:080/a", "http://192.168.1.1@8.8.8.8/a",
                "http://user:pass@192.168.1.1", "http://192.168.1.1?q=x", "http://192.168.1.1#fragment",
                "http://192.168.1.1//other-host", "http://192.168.1.1\\foo", "http://192.168.1.1:foo/a"
        }) verify(bad, false);
        StringBuilder oversize = new StringBuilder("http://10.0.0.2/");
        while (oversize.length() <= 256) oversize.append('a');
        verify(oversize.toString(), false);
        System.out.println("Server endpoint fixtures passed (" + cases + " checks)");
    }
}
