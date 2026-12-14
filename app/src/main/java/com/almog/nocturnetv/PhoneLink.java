package com.almog.nocturnetv;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.*;
import android.os.*;
import android.security.keystore.*;
import android.util.Base64;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.*;
import org.json.JSONObject;

/** Explicit, foreground-only, single client. No exported service or generic filesystem routes. */
final class PhoneLink implements AutoCloseable {
    interface Host {
        void ready(Bitmap code, String address, String fingerprint);
        void approve(String digits, Runnable accept);
        JSONObject command(JSONObject request) throws Exception;
        void stopped(boolean error);
    }
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Context context;
    private final Host host;
    private final SecureRandom random = new SecureRandom();
    private final ThreadPoolExecutor pool = new ThreadPoolExecutor(2, 3, 15, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(4));
    private final Set<Socket> peers = ConcurrentHashMap.newKeySet();
    private volatile boolean closed;
    private volatile SSLServerSocket listener;
    private String origin, invitation, session, client;
    private volatile long deadline;
    private byte[] html;
    private final Runnable timeout = () -> close();

    PhoneLink(Context context, Host host) {
        this.context = context.getApplicationContext();
        this.host = host;
    }

    private String token() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.encodeToString(bytes, Base64.NO_WRAP | Base64.URL_SAFE | Base64.NO_PADDING);
    }

    void start() { new Thread(this::listen, "Lucent pairing").start(); }

    private void listen() {
        try {
            ConnectivityManager cm = context.getSystemService(ConnectivityManager.class);
            Network active = cm.getActiveNetwork();
            NetworkCapabilities nc = cm.getNetworkCapabilities(active);
            if (nc == null || !(nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) || nc.hasTransport(NetworkCapabilities.TRANSPORT_VPN))
                throw new IOException();
            InetAddress address = null;
            for (LinkAddress item : cm.getLinkProperties(active).getLinkAddresses()) {
                InetAddress a = item.getAddress();
                if (a instanceof Inet4Address && a.isSiteLocalAddress()) { address = a; break; }
            }
            if (address == null) throw new IOException();
            try (InputStream input = context.getResources().openRawResource(R.raw.companion)) {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                byte[] bytes = new byte[4096];
                for (int n; (n = input.read(bytes)) > 0;) buffer.write(bytes, 0, n);
                html = buffer.toByteArray();
            }
            String alias = "lucent-local-https-v2";
            KeyStore store = KeyStore.getInstance("AndroidKeyStore");
            store.load(null);
            if (!store.containsAlias(alias)) {
                KeyPairGenerator gen = KeyPairGenerator.getInstance("EC", "AndroidKeyStore");
                gen.initialize(new KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN | KeyProperties.PURPOSE_VERIFY)
                        .setAlgorithmParameterSpec(new ECGenParameterSpec("secp256r1"))
                        .setDigests(KeyProperties.DIGEST_NONE, KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA384, KeyProperties.DIGEST_SHA512)
                        .setCertificateSubject(new javax.security.auth.x500.X500Principal("CN=Nocturne TV")).build());
                gen.generateKeyPair();
            }
            X509Certificate cert = (X509Certificate) store.getCertificate(alias);
            PrivateKey key = (PrivateKey) store.getKey(alias, null);
            X509KeyManager manager = new X509KeyManager() {
                public String chooseServerAlias(String type, Principal[] p, Socket s) { return "EC".equals(type) ? alias : null; }
                public String[] getServerAliases(String type, Principal[] p) { return "EC".equals(type) ? new String[]{alias} : null; }
                public X509Certificate[] getCertificateChain(String name) { return new X509Certificate[]{cert}; }
                public PrivateKey getPrivateKey(String name) { return key; }
                public String[] getClientAliases(String type, Principal[] p) { return null; }
                public String chooseClientAlias(String[] types, Principal[] p, Socket s) { return null; }
            };
            SSLContext tls = SSLContext.getInstance("TLS");
            tls.init(new KeyManager[]{manager}, null, random);
            StringBuilder fingerprint = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-256").digest(cert.getEncoded()))
                fingerprint.append(String.format(Locale.ROOT, "%02X", b & 255));
            try (SSLServerSocket server = (SSLServerSocket) tls.getServerSocketFactory().createServerSocket(0, 4, address)) {
                listener = server;
                if (closed) return;
                server.setEnabledProtocols(Build.VERSION.SDK_INT >= 29 ? new String[]{"TLSv1.3","TLSv1.2"} : new String[]{"TLSv1.2"});
                origin = "https://" + address.getHostAddress() + ":" + server.getLocalPort();
                invitation = token();
                com.google.zxing.common.BitMatrix qr = new com.google.zxing.qrcode.QRCodeWriter().encode(
                        origin + "/#" + invitation, com.google.zxing.BarcodeFormat.QR_CODE, 460, 460);
                Bitmap image = Bitmap.createBitmap(460,460,Bitmap.Config.RGB_565);
                int[] row = new int[460];
                for (int y = 0; y < 460; y++) {
                    for (int x = 0; x < 460; x++) row[x] = qr.get(x,y) ? 0xff101823 : 0xffffffff;
                    image.setPixels(row,0,460,0,y,460,1);
                }
                deadline = SystemClock.elapsedRealtime() + 120000;
                ui.post(() -> { if (!closed) { host.ready(image, origin, fingerprint.toString()); ui.postDelayed(timeout,120000); } });
                while (!closed) {
                    Socket peer = server.accept();
                    if (!peer.getInetAddress().isSiteLocalAddress() || closed) { peer.close(); continue; }
                    peers.add(peer);
                    try { pool.execute(() -> serve(peer)); }
                    catch (RejectedExecutionException busy) { peers.remove(peer); peer.close(); }
                }
            }
        } catch (Exception failure) {
            ui.post(() -> { if (!closed) stop(true); });
        }
    }

    private static String line(InputStream input) throws IOException {
        StringBuilder b = new StringBuilder();
        while (b.length() < 2048) {
            int ch = input.read();
            if (ch == '\r' && input.read() == '\n') return b.toString();
            if (ch < 32 || ch > 126) throw new IOException();
            b.append((char) ch);
        }
        throw new IOException();
    }
    private void reply(Socket socket, int status, byte[] body) throws IOException {
        OutputStream out = socket.getOutputStream();
        String headers = "HTTP/1.1 " + status + (status == 200 ? " OK" : " Rejected")
                + "\r\nConnection: close\r\nCache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nX-Content-Type-Options: nosniff"
                + "\r\nContent-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; img-src data: blob:; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'"
                + "\r\nContent-Type: " + (body == html ? "text/html" : "application/json")
                + "; charset=utf-8\r\nContent-Length: " + body.length + "\r\n\r\n";
        out.write(headers.getBytes(StandardCharsets.US_ASCII));
        out.write(body); out.flush();
    }

    private void serve(Socket socket) {
        try (Socket peer = socket) {
            peer.setSoTimeout(5500);
            BufferedInputStream in = new BufferedInputStream(peer.getInputStream());
            String route = line(in);
            Map<String,String> headers = new HashMap<>();
            for (String s; !(s = line(in)).isEmpty();) {
                int colon = s.indexOf(':');
                if (colon < 1 || headers.size() >= 40 || headers.put(s.substring(0,colon).toLowerCase(Locale.ROOT),
                        s.substring(colon+1).trim()) != null) throw new IOException();
            }
            if (!origin.equals("https://" + headers.get("host")) || headers.containsKey("transfer-encoding")) {
                reply(peer,403,new byte[0]); return;
            }
            if (route.equals("GET / HTTP/1.1")) { reply(peer,200,html); return; }
            if (!route.equals("POST /api HTTP/1.1") || !origin.equals(headers.get("origin"))
                    || !"application/json".equals(headers.get("content-type"))) { reply(peer,403,new byte[0]); return; }
            String ip = peer.getInetAddress().getHostAddress();
            String auth = headers.get("authorization");
            boolean pairing;
            synchronized (this) {
                pairing = invitation != null && ("Bearer " + invitation).equals(auth);
            }
            if (closed || expired() || (!pairing && !authorized(ip,auth))) { reply(peer,403,new byte[0]); return; }
            int length = Integer.parseInt(headers.get("content-length"));
            if (length < 2 || length > (pairing ? 128 : 1650000)) { reply(peer,413,new byte[0]); return; }
            byte[] bytes = new byte[length];
            new DataInputStream(in).readFully(bytes);
            String raw = new String(bytes, StandardCharsets.UTF_8);
            if (!bounded(raw)) { reply(peer,400,new byte[0]); return; }
            JSONObject data = new JSONObject(raw);
            JSONObject result;
            if (pairing) {
                String digits = data.optString("pair");
                synchronized (this) {
                    if (invitation == null || !digits.matches("[0-9]{6}") || expired()) { reply(peer,403,new byte[0]); return; }
                    invitation = null;
                }
                CountDownLatch approved = new CountDownLatch(1);
                ui.post(() -> { if (!closed) host.approve(digits, approved::countDown); });
                if (!approved.await(45, TimeUnit.SECONDS) || closed || expired()) { close(); return; }
                synchronized (this) {
                    session = token(); client = ip;
                    deadline = SystemClock.elapsedRealtime() + 900000;
                    result = new JSONObject().put("session", session);
                }
                ui.removeCallbacks(timeout); ui.postDelayed(timeout,900000);
            } else {
                FutureTask<JSONObject> task = new FutureTask<>(() -> {
                    if (!authorized(ip, auth)) throw new IOException();
                    return host.command(data);
                });
                ui.post(task);
                try { result = task.get(8,TimeUnit.SECONDS); }
                catch (Exception e) { task.cancel(false); reply(peer,409,new byte[0]); return; }
            }
            reply(peer,200,result.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) { /* Invalid or disconnected clients receive no internal details. */ }
        finally { peers.remove(socket); }
    }

    private static boolean bounded(String s) {
        int depth = 0; boolean quoted = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (quoted && c == '\\') { i++; continue; }
            if (c == '"') quoted = !quoted;
            if ((c == '\'' || c == '/') && !quoted) return false;
            if (!quoted && c == '#') return false;
            if (!quoted && (c == '[' || c == '{') && ++depth > 10) return false;
            if (!quoted && (c == ']' || c == '}') && --depth < 0) return false;
        }
        return depth == 0 && !quoted;
    }

    private boolean expired() { return SystemClock.elapsedRealtime() >= deadline; }
    private synchronized boolean authorized(String ip, String auth) {
        return !closed && !expired() && session != null && ip.equals(client) && ("Bearer " + session).equals(auth);
    }
    @Override public void close() { stop(false); }
    private void stop(boolean error) {
        if (closed) return;
        closed = true;
        ui.removeCallbacks(timeout);
        try { if (listener != null) listener.close(); } catch (IOException ignored) {}
        for (Socket s : peers) try { s.close(); } catch (IOException ignored) {}
        pool.shutdownNow();
        ui.post(() -> host.stopped(error));
    }
}
