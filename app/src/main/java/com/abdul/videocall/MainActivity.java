package com.abdul.videocall;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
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
    private String lastCallNumber = null;
    private String lastCallRoom = null;
    private ToneGenerator tone;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ringTimeout = this::stopRing;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        inst = this;
        getWindow().setStatusBarColor(0xFF0A4B32);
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
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(() -> request.grant(request.getResources()));
            }
        });
        web.addJavascriptInterface(new Bridge(), "Android");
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
            a.stopRing();
            if ("busy".equals(t)) {
                Toast.makeText(a, Util.t(a, "busy"), Toast.LENGTH_LONG).show();
                a.lastCallNumber = null;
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
            web.loadUrl(jitsi(room, video));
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

    private String jitsi(String room, boolean video) {
        String n;
        try {
            n = URLEncoder.encode("\"" + myName().replace("\"", "") + "\"", "UTF-8").replace("+", "%20");
        } catch (Exception e) {
            n = "%22User%22";
        }
        String lang = "ar".equals(Util.lang(this)) ? "ar" : "en";
        String u = "https://" + Util.SERVER + "/" + room
                + "#config.prejoinConfig.enabled=false&config.prejoinPageEnabled=false"
                + "&config.disableDeepLinking=true&config.enableClosePage=false"
                + "&config.defaultLanguage=%22" + lang + "%22"
                + "&userInfo.displayName=" + n;
        if (!video) u += "&config.startWithVideoMuted=true&config.startAudioOnly=true";
        return u;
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
        public void call(String number, boolean video) {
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
            lastCallNumber = number;
            lastCallRoom = room;
            runOnUiThread(() -> {
                startRing();
                web.loadUrl(jitsi(room, video));
            });
        }

        @JavascriptInterface
        public void join(String room, boolean video, String from) {
            sendAnswered(from, room);
            runOnUiThread(() -> web.loadUrl(jitsi(room, video)));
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
        String url = web.getUrl();
        if (url != null && !url.startsWith(HOME)) {
            stopRing();
            if (lastCallNumber != null) {
                try {
                    JSONObject o = new JSONObject();
                    o.put("t", "cancel");
                    o.put("room", lastCallRoom);
                    Util.send(lastCallNumber, o);
                } catch (Exception ignored) {
                }
                lastCallNumber = null;
                lastCallRoom = null;
            }
            web.loadUrl(HOME);
        } else {
            web.evaluateJavascript("window.goBack?goBack():false", v -> {
                if (!"true".equals(v)) moveTaskToBack(true);
            });
        }
    }

    @Override
    protected void onDestroy() {
        stopRing();
        if (inst == this) inst = null;
        if (web != null) web.destroy();
        super.onDestroy();
    }
}
