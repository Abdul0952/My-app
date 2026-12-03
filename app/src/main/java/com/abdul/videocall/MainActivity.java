package com.abdul.videocall;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import java.net.URLEncoder;
import java.util.ArrayList;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private static volatile MainActivity inst;
    private WebView web;
    private static final String HOME = "file:///android_asset/index.html";
    /** The call screen is served from a private https address so the call service can be embedded. */
    private static final String ASSET_HOST = "appassets.androidplatform.net";
    private static final String CALL = "https://" + ASSET_HOST + "/assets/call.html";
    private AudioManager am;
    private PowerManager.WakeLock prox;
    private boolean inCall = false, answered = false, curVideo = false, speakerOn = false;
    private String curPeer = null, curRoom = null;
    private ToneGenerator tone;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ringTimeout = this::stopRing;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        inst = this;
        getWindow().setStatusBarColor(0xFF0A5FD1);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        }
        askPermissions();
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(true);
        s.setUserAgentString(s.getUserAgentString().replace("; wv", ""));
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest req) {
                Uri u = req.getUrl();
                if (ASSET_HOST.equals(u.getHost()) && u.getPath() != null && u.getPath().startsWith("/assets/")) {
                    try {
                        String path = u.getPath().substring(8);
                        String mime = path.endsWith(".html") ? "text/html" : path.endsWith(".js") ? "application/javascript"
                                : path.endsWith(".css") ? "text/css" : "application/octet-stream";
                        return new WebResourceResponse(mime, "utf-8", getAssets().open(path));
                    } catch (Exception e) {
                        return null;
                    }
                }
                return null;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(() -> request.grant(request.getResources()));
            }
        });
        web.addJavascriptInterface(new Bridge(), "Android");
        am = getSystemService(AudioManager.class);
        setContentView(web);
        if (!Util.prefs(this).getString("number", "").isEmpty()) startListen();
        if (!handleCall(getIntent())) web.loadUrl(HOME);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleCall(intent);
    }

    /** Called by the background service when the other phone answers or declines. */
    static void remote(final String t) {
        final MainActivity a = inst;
        if (a == null) return;
        a.runOnUiThread(() -> {
            if ("inbox".equals(t)) {
                if (a.web != null) a.web.evaluateJavascript("window.onInbox&&onInbox()", null);
                return;
            }
            if (t.startsWith("end:")) {
                if (a.inCall && t.substring(4).equals(a.curRoom)) a.endCall(false);
                return;
            }
            a.stopRing();
            if ("ans".equals(t)) a.answered = true;
            if ("busy".equals(t)) {
                Toast.makeText(a, Util.t(a, "busy"), Toast.LENGTH_LONG).show();
                if (a.inCall && !a.answered) a.endCall(false);
            }
        });
    }

    private void startRing() {
        stopRing();
        try {
            tone = new ToneGenerator(AudioManager.STREAM_VOICE_CALL, 70);
            tone.startTone(ToneGenerator.TONE_SUP_RINGTONE);
        } catch (Exception ignored) {
        }
        handler.postDelayed(ringTimeout, 45000);
    }

    private void stopRing() {
        handler.removeCallbacks(ringTimeout);
        if (tone != null) {
            try {
                tone.stopTone();
                tone.release();
            } catch (Exception ignored) {
            }
            tone = null;
        }
    }

    private boolean handleCall(Intent i) {
        if (i == null || i.getStringExtra("room") == null) return false;
        getSystemService(NotificationManager.class).cancel(ListenService.ID_CALL);
        String room = i.getStringExtra("room");
        String from = i.getStringExtra("from");
        boolean video = i.getBooleanExtra("video", true);
        if (i.getBooleanExtra("answer", false)) {
            sendAnswered(from, room);
            startCall(from, i.getStringExtra("name"), room, video, true);
        } else {
            try {
                JSONObject o = new JSONObject();
                o.put("room", room);
                o.put("name", i.getStringExtra("name"));
                o.put("from", from);
                o.put("video", video);
                web.loadUrl(HOME + "#in=" + URLEncoder.encode(o.toString(), "UTF-8").replace("+", "%20"));
            } catch (Exception e) {
                web.loadUrl(HOME);
            }
        }
        i.removeExtra("room");
        return true;
    }

    private void sendAnswered(String to, String room) {
        if (to == null || to.isEmpty()) return;
        try {
            JSONObject o = new JSONObject();
            o.put("t", "ans");
            o.put("room", room);
            Util.send(to, o);
        } catch (Exception ignored) {
        }
    }

    private void askPermissions() {
        ArrayList<String> need = new ArrayList<>();
        String[] perms = {Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO};
        for (String p : perms) if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) need.add(p);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED)
            need.add("android.permission.POST_NOTIFICATIONS");
        if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), 1);
    }

    private void startListen() {
        startForegroundService(new Intent(this, ListenService.class));
    }

    private String myName() {
        String n = Util.prefs(this).getString("name", "");
        return n.isEmpty() ? Util.t(this, "guest") : n;
    }

    private String callUrl(String peer, String peerName, String room, boolean video, boolean out) {
        try {
            JSONObject o = new JSONObject();
            o.put("server", Util.SERVER);
            o.put("room", room);
            o.put("video", video);
            o.put("out", out);
            o.put("peer", peer == null ? "" : peer);
            o.put("name", peerName == null || peerName.isEmpty() ? (peer == null ? "" : peer) : peerName);
            o.put("me", myName());
            return CALL + "#" + URLEncoder.encode(o.toString(), "UTF-8").replace("+", "%20");
        } catch (Exception e) {
            return HOME;
        }
    }

    class Bridge {
        @JavascriptInterface
        public String profile() {
            try {
                JSONObject o = new JSONObject();
                o.put("name", Util.prefs(MainActivity.this).getString("name", ""));
                o.put("number", Util.prefs(MainActivity.this).getString("number", ""));
                o.put("lang", Util.prefs(MainActivity.this).getString("lang", ""));
                return o.toString();
            } catch (Exception e) {
                return "{}";
            }
        }

        @JavascriptInterface
        public void setLang(String lang) {
            Util.prefs(MainActivity.this).edit().putString("lang", lang).apply();
        }

        @JavascriptInterface
        public void register(String name, String number) {
            Util.prefs(MainActivity.this).edit().putString("name", name).putString("number", number).apply();
            runOnUiThread(() -> {
                startListen();
                askBattery();
            });
        }

        @JavascriptInterface
        public void call(String number, boolean video, String peerName) {
            final String room = Util.newRoom();
            try {
                JSONObject o = new JSONObject();
                o.put("t", "call");
                o.put("from", Util.prefs(MainActivity.this).getString("number", ""));
                o.put("name", myName());
                o.put("room", room);
                o.put("video", video);
                Util.send(number, o);
            } catch (Exception ignored) {
            }
            runOnUiThread(() -> {
                startCall(number, peerName, room, video, false);
                startRing();
            });
        }

        @JavascriptInterface
        public void join(String room, boolean video, String from, String peerName) {
            sendAnswered(from, room);
            runOnUiThread(() -> startCall(from, peerName, room, video, true));
        }

        /** Call screen: end button pressed. */
        @JavascriptInterface
        public void hangup() {
            runOnUiThread(() -> endCall(true));
        }

        /** Call screen: the other person left the call. */
        @JavascriptInterface
        public void remoteLeft() {
            runOnUiThread(() -> endCall(true));
        }

        /** Call screen: the other person is in the call, stop the ringing tone. */
        @JavascriptInterface
        public void connected() {
            runOnUiThread(() -> {
                stopRing();
                answered = true;
            });
        }

        @JavascriptInterface
        public void speaker(boolean on) {
            runOnUiThread(() -> setSpeaker(on));
        }

        @JavascriptInterface
        public void decline(String from, String room, String text) {
            getSystemService(NotificationManager.class).cancel(ListenService.ID_CALL);
            ListenService.sendBusy(MainActivity.this, from, room, text);
        }

        @JavascriptInterface
        public void sendMsg(String to, String text) {
            try {
                JSONObject o = new JSONObject();
                o.put("t", "msg");
                o.put("from", Util.prefs(MainActivity.this).getString("number", ""));
                o.put("name", myName());
                o.put("text", text);
                Util.send(to, o);
            } catch (Exception ignored) {
            }
        }

        @JavascriptInterface
        public void clearNotes() {
            getSystemService(NotificationManager.class).cancel(ListenService.ID_INFO);
        }

        /** Returns calls received by the background service since the last check, then clears them. */
        @JavascriptInterface
        public String inbox() {
            String v = Util.prefs(MainActivity.this).getString("inbox", "[]");
            Util.prefs(MainActivity.this).edit().putString("inbox", "[]").apply();
            return v;
        }

        @JavascriptInterface
        public void copy(String text) {
            runOnUiThread(() -> {
                ClipboardManager cm = getSystemService(ClipboardManager.class);
                cm.setPrimaryClip(ClipData.newPlainText("text", text));
                Toast.makeText(MainActivity.this, Util.t(MainActivity.this, "copied"), Toast.LENGTH_SHORT).show();
            });
        }

        @JavascriptInterface
        public void share(String text) {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, text);
            startActivity(Intent.createChooser(i, Util.t(MainActivity.this, "share")));
        }
    }

    private void askBattery() {
        try {
            PowerManager pm = getSystemService(PowerManager.class);
            if (!pm.isIgnoringBatteryOptimizations(getPackageName())) {
                Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                i.setData(Uri.parse("package:" + getPackageName()));
                startActivity(i);
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onBackPressed() {
        if (inCall) {
            endCall(true);
        } else {
            web.evaluateJavascript("window.goBack?goBack():false", v -> {
                if (!"true".equals(v)) moveTaskToBack(true);
            });
        }
    }

    // ---------------- calls: audio routing and ending ----------------

    private void startCall(String peer, String peerName, String room, boolean video, boolean isAnswered) {
        inCall = true;
        answered = isAnswered;
        curPeer = peer;
        curRoom = room;
        curVideo = video;
        try {
            am.setMode(AudioManager.MODE_IN_COMMUNICATION);
        } catch (Exception ignored) {
        }
        setSpeaker(video); // video calls start on loudspeaker, voice calls on the earpiece (like WhatsApp)
        web.loadUrl(callUrl(peer, peerName, room, video, !isAnswered));
    }

    private void setSpeaker(boolean on) {
        speakerOn = on;
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                AudioDeviceInfo pick = null;
                for (AudioDeviceInfo d : am.getAvailableCommunicationDevices()) {
                    int ty = d.getType();
                    if (on && ty == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) pick = d;
                    if (!on && (ty == AudioDeviceInfo.TYPE_WIRED_HEADSET || ty == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
                            || ty == AudioDeviceInfo.TYPE_BLUETOOTH_SCO)) pick = d;
                    if (!on && pick == null && ty == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE) pick = d;
                }
                if (pick != null) am.setCommunicationDevice(pick);
            }
            am.setSpeakerphoneOn(on);
        } catch (Exception ignored) {
        }
        updateProximity();
    }

    /** Voice call on the earpiece: screen turns off when the phone is held to the ear. */
    private void updateProximity() {
        try {
            if (prox == null) {
                PowerManager pm = getSystemService(PowerManager.class);
                if (!pm.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) return;
                prox = pm.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "videocall:prox");
            }
            boolean want = inCall && !speakerOn && !curVideo;
            if (want && !prox.isHeld()) prox.acquire(3 * 60 * 60 * 1000L);
            if (!want && prox.isHeld()) prox.release();
        } catch (Exception ignored) {
        }
    }

    private void endCall(boolean notify) {
        stopRing();
        if (notify && inCall && curPeer != null && !curPeer.isEmpty()) {
            try {
                JSONObject o = new JSONObject();
                o.put("t", "cancel");
                o.put("room", curRoom);
                Util.send(curPeer, o);
            } catch (Exception ignored) {
            }
        }
        inCall = false;
        curPeer = null;
        curRoom = null;
        updateProximity();
        try {
            if (Build.VERSION.SDK_INT >= 31) am.clearCommunicationDevice();
            am.setSpeakerphoneOn(false);
            am.setMode(AudioManager.MODE_NORMAL);
        } catch (Exception ignored) {
        }
        web.loadUrl(HOME);
    }

    @Override
    protected void onDestroy() {
        if (inCall) endCall(true);
        stopRing();
        if (inst == this) inst = null;
        if (web != null) web.destroy();
        super.onDestroy();
    }
}
