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
        void reconnected();
        void ready(Bitmap code, String address, String fingerprint);
        void approve(String digits, Runnable accept, Runnable remember);
        JSONObject command(JSONObject request, byte[] appBanner) throws Exception;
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
    private byte[] html,icon192,icon512;
    private final byte[] manifest=("{\"name\":\"Nocturne Lucent\",\"short_name\":\"Lucent\",\"start_url\":\"/\",\"scope\":\"/\","
            +"\"display\":\"standalone\",\"theme_color\":\"#101727\",\"background_color\":\"#101727\",\"icons\":["
            +"{\"src\":\"/192.png\",\"sizes\":\"192x192\",\"type\":\"image/png\"},"
            +"{\"src\":\"/512.png\",\"sizes\":\"512x512\",\"type\":\"image/png\"}]}").getBytes(StandardCharsets.UTF_8);
    private byte[] icon(int n){
        Bitmap b=Bitmap.createBitmap(n,n,Bitmap.Config.ARGB_8888);
        android.graphics.drawable.Drawable mark=context.getDrawable(R.drawable.launcher_icon).mutate();
        mark.setBounds(0,0,n,n);mark.draw(new android.graphics.Canvas(b));
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.PNG,100,out);b.recycle();return out.toByteArray();
    }
    private android.net.nsd.NsdManager discovery;
    private android.net.nsd.NsdManager.RegistrationListener registration;
    private synchronized void announce(int port){
        if(closed)return;
        try{
            discovery=context.getSystemService(android.net.nsd.NsdManager.class);
            android.net.nsd.NsdServiceInfo info=new android.net.nsd.NsdServiceInfo();
            info.setServiceName("Nocturne TV");info.setServiceType("_lucent._tcp.");info.setPort(port);
            registration=new android.net.nsd.NsdManager.RegistrationListener(){
                public void onRegistrationFailed(android.net.nsd.NsdServiceInfo s,int error){}
                public void onUnregistrationFailed(android.net.nsd.NsdServiceInfo s,int error){}
                public void onServiceRegistered(android.net.nsd.NsdServiceInfo s){}
                public void onServiceUnregistered(android.net.nsd.NsdServiceInfo s){}
            };
            discovery.registerService(info,android.net.nsd.NsdManager.PROTOCOL_DNS_SD,registration);
        }catch(RuntimeException unavailable){registration=null;}
    }
    private synchronized void unannounce(){
        if(registration!=null)try{discovery.unregisterService(registration);}catch(RuntimeException ignored){}
        registration=null;
    }
    private String nonce;
    private android.content.SharedPreferences trust() {
        return context.getSharedPreferences("lucent_companion_trust"+LocalProfiles.suffix(context),0);
    }
    static void forget(Context c) {
        c.getSharedPreferences("lucent_companion_trust"+LocalProfiles.suffix(c),0).edit().clear().apply();
    }
    private static PublicKey decodeKey(String value) throws Exception {
        byte[] der=Base64.decode(value,Base64.NO_WRAP);
        if(der.length!=294) throw new IOException();
        java.security.interfaces.RSAPublicKey key=(java.security.interfaces.RSAPublicKey)
                KeyFactory.getInstance("RSA").generatePublic(new java.security.spec.X509EncodedKeySpec(der));
        if(key.getModulus().bitLength()!=2048 || !key.getPublicExponent().equals(java.math.BigInteger.valueOf(65537))) throw new IOException();
        return key;
    }
    private synchronized JSONObject reconnect(JSONObject data,String ip) throws Exception {
        if(closed || expired() || invitation==null || session!=null || trust().getLong("until",0)<=System.currentTimeMillis()) return null;
        if("challenge".equals(data.optString("op"))) {
            if(nonce==null) nonce=token();
            return new JSONObject().put("nonce",nonce);
        }
        if(!"resume".equals(data.optString("op")) || nonce==null) return null;
        Signature check=Signature.getInstance("SHA256withRSA");
        check.initVerify(decodeKey(trust().getString("key","")));
        check.update((origin+"|"+nonce).getBytes(StandardCharsets.UTF_8));
        if(!check.verify(Base64.decode(data.getString("proof"),Base64.NO_WRAP))) return null;
        nonce=invitation=null; client=ip; session=token();
        deadline=SystemClock.elapsedRealtime()+900000;
        ui.removeCallbacks(timeout);ui.postDelayed(timeout,900000);
        ui.post(()->{if(!closed)host.reconnected();});
        return new JSONObject().put("session",session);
    }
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
                html = buffer.toByteArray();icon192=icon(192);icon512=icon(512);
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
            try (SSLServerSocket server = (SSLServerSocket) tls.getServerSocketFactory().createServerSocket(42837, 4, address)) {
                listener = server;
                if (closed) return;
                server.setEnabledProtocols(Build.VERSION.SDK_INT >= 29 ? new String[]{"TLSv1.3","TLSv1.2"} : new String[]{"TLSv1.2"});
                origin = "https://" + address.getHostAddress() + ":" + server.getLocalPort();
                announce(server.getLocalPort());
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
                + "\r\nContent-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; manifest-src 'self'; img-src 'self' data: blob:; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'"
                + "\r\nContent-Type: " + (body == html ? "text/html" : body==manifest?"application/manifest+json":body==icon192||body==icon512?"image/png":"application/json")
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
            if(route.equals("GET /manifest.webmanifest HTTP/1.1")){reply(peer,200,manifest);return;}
            if(route.equals("GET /192.png HTTP/1.1")){reply(peer,200,icon192);return;}
            if(route.equals("GET /512.png HTTP/1.1")){reply(peer,200,icon512);return;}
            if (route.equals("GET / HTTP/1.1")) { reply(peer,200,html); return; }
            if (!route.equals("POST /api HTTP/1.1") || !origin.equals(headers.get("origin"))
                    || !"application/json".equals(headers.get("content-type"))) { reply(peer,403,new byte[0]); return; }
            String ip = peer.getInetAddress().getHostAddress();
            String auth = headers.get("authorization");
            boolean resume="Lucent resume".equals(auth);
            boolean pairing;
            synchronized (this) {
                pairing = invitation != null && ("Bearer " + invitation).equals(auth);
            }
            if (closed || expired() || (!resume && !pairing && !authorized(ip,auth))) { reply(peer,403,new byte[0]); return; }
            int length = Integer.parseInt(headers.get("content-length"));
            if (length < 2 || length > (pairing || resume ? 1024 : 1650000)) { reply(peer,413,new byte[0]); return; }
            byte[] bytes = new byte[length];
            new DataInputStream(in).readFully(bytes);
            String raw = new String(bytes, StandardCharsets.UTF_8);
            if (!bounded(raw)) { reply(peer,400,new byte[0]); return; }
            JSONObject data = new JSONObject(raw);
            JSONObject result;
            if(resume) {
                result=reconnect(data,ip);
                if(result==null){reply(peer,403,new byte[0]);return;}
            } else if (pairing) {
                String key=data.optString("key","");
                if(!key.isEmpty()) decodeKey(key);
                String digits = data.optString("pair");
                synchronized (this) {
                    if (invitation == null || !digits.matches("[0-9]{6}") || expired()) { reply(peer,403,new byte[0]); return; }
                    invitation = null;
                }
                CountDownLatch approved = new CountDownLatch(1);
                boolean[] save={false};
                ui.post(() -> { if (!closed) host.approve(digits, approved::countDown,
                        key.isEmpty()?null:()->{save[0]=true; approved.countDown();}); });
                if (!approved.await(45, TimeUnit.SECONDS) || closed || expired()) { close(); return; }
                synchronized (this) {
                    if(closed || expired()) return;
                    if(save[0]) trust().edit().putString("key",key).putLong("until",System.currentTimeMillis()+604800000L).apply();
                    session = token(); client = ip;
                    deadline = SystemClock.elapsedRealtime() + 900000;
                    result = new JSONObject().put("session", session);
                }
                ui.removeCallbacks(timeout); ui.postDelayed(timeout,900000);
            } else {
                final byte[] appBanner;
                if ("app-art-save".equals(data.optString("op"))) {
                    try {
                        if (!(data.opt("jpeg") instanceof String)) throw new IOException();
                        appBanner = PhoneAppArtwork.prepare(data.getString("jpeg"));
                        data.remove("jpeg");
                    } catch (IOException | RuntimeException invalid) {
                        reply(peer,409,new byte[0]);
                        return;
                    }
                } else appBanner = null;
                FutureTask<JSONObject> task = new FutureTask<>(() -> {
                    if (!authorized(ip, auth)) throw new IOException();
                    return host.command(data,appBanner);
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
    synchronized boolean connected() { return !closed && !expired() && session != null; }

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
        unannounce();pool.shutdownNow();
        ui.post(() -> host.stopped(error));
    }
}
