package com.abdul.videocall;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.net.URLEncoder;
import java.security.SecureRandom;
import java.util.ArrayList;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private WebView web;
    private static final String HOME = "file:///android_asset/index.html";
    private String lastCallNumber = null;
    private String lastCallRoom = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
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

    private boolean handleCall(Intent i) {
        if (i == null || i.getStringExtra("room") == null) return false;
        getSystemService(NotificationManager.class).cancel(ListenService.ID_CALL);
        String room = i.getStringExtra("room");
        boolean video = i.getBooleanExtra("video", true);
        if (i.getBooleanExtra("answer", false)) {
            web.loadUrl(jitsi(room, video));
        } else {
            try {
                JSONObject o = new JSONObject();
                o.put("room", room);
                o.put("name", i.getStringExtra("name"));
                o.put("from", i.getStringExtra("from"));
                o.put("video", video);
                web.loadUrl(HOME + "#in=" + URLEncoder.encode(o.toString(), "UTF-8").replace("+", "%20"));
            } catch (Exception e) {
                web.loadUrl(HOME);
            }
        }
        i.removeExtra("room");
        return true;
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
        return Util.prefs(this).getString("name", "مہمان");
    }

    private String jitsi(String room, boolean video) {
        String n;
        try {
            n = URLEncoder.encode("\"" + myName().replace("\"", "") + "\"", "UTF-8").replace("+", "%20");
        } catch (Exception e) {
            n = "%22User%22";
        }
        String u = "https://" + Util.SERVER + "/" + room
                + "#config.prejoinConfig.enabled=false&config.prejoinPageEnabled=false"
                + "&config.disableDeepLinking=true&config.enableClosePage=false"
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
                return o.toString();
            } catch (Exception e) {
                return "{}";
            }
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
            String chars = "abcdefghijkmnpqrstuvwxyz23456789";
            SecureRandom r = new SecureRandom();
            StringBuilder sb = new StringBuilder("UVC");
            for (int k = 0; k < 12; k++) sb.append(chars.charAt(r.nextInt(chars.length())));
            final String room = sb.toString();
            try {
                JSONObject o = new JSONObject();
                o.put("t", "call");
                o.put("from", Util.prefs(MainActivity.this).getString("number", ""));
                o.put("name", myName());
                o.put("room", room);
                o.put("video", video);
                Util.post(number, o.toString());
            } catch (Exception ignored) {
            }
            lastCallNumber = number;
            lastCallRoom = room;
            runOnUiThread(() -> web.loadUrl(jitsi(room, video)));
        }

        @JavascriptInterface
        public void join(String room, boolean video) {
            runOnUiThread(() -> web.loadUrl(jitsi(room, video)));
        }

        @JavascriptInterface
        public void decline(String from, String room) {
            getSystemService(NotificationManager.class).cancel(ListenService.ID_CALL);
            try {
                JSONObject o = new JSONObject();
                o.put("t", "busy");
                o.put("room", room);
                if (from != null && !from.isEmpty()) Util.post(from, o.toString());
            } catch (Exception ignored) {
            }
        }

        @JavascriptInterface
        public void share(String text) {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, text);
            startActivity(Intent.createChooser(i, "شیئر کریں"));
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
            if (lastCallNumber != null) {
                try {
                    JSONObject o = new JSONObject();
                    o.put("t", "cancel");
                    o.put("room", lastCallRoom);
                    Util.post(lastCallNumber, o.toString());
                } catch (Exception ignored) {
                }
                lastCallNumber = null;
                lastCallRoom = null;
            }
            web.loadUrl(HOME);
        } else {
            moveTaskToBack(true);
        }
    }

    @Override
    protected void onDestroy() {
        if (web != null) web.destroy();
        super.onDestroy();
    }
}
