#!/bin/bash
# Video Call app - creates all project files
set -e
cat > settings.gradle <<'APPEOF'
pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); mavenCentral() } }
rootProject.name = "VideoCall"
include ':app'
APPEOF
cat > build.gradle <<'APPEOF'
plugins { id 'com.android.application' version '8.5.2' apply false }
APPEOF
cat > gradle.properties <<'APPEOF'
org.gradle.jvmargs=-Xmx2048m
android.useAndroidX=false
APPEOF
mkdir -p app
cat > app/build.gradle <<'APPEOF'
plugins { id 'com.android.application' }
android {
    namespace 'com.abdul.videocall'
    compileSdk 34
    defaultConfig {
        applicationId "com.abdul.videocall"
        minSdk 26
        targetSdk 33
        versionCode 1
        versionName "1.0"
    }
    compileOptions { sourceCompatibility JavaVersion.VERSION_17; targetCompatibility JavaVersion.VERSION_17 }
}
APPEOF
mkdir -p app/src/main
cat > app/src/main/AndroidManifest.xml <<'APPEOF'
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <uses-permission android:name="android.permission.INTERNET"/>
    <uses-permission android:name="android.permission.CAMERA"/>
    <uses-permission android:name="android.permission.RECORD_AUDIO"/>
    <uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS"/>
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE"/>
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>
    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED"/>
    <uses-permission android:name="android.permission.USE_FULL_SCREEN_INTENT"/>
    <uses-permission android:name="android.permission.WAKE_LOCK"/>
    <uses-permission android:name="android.permission.VIBRATE"/>
    <uses-permission android:name="android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS"/>
    <uses-feature android:name="android.hardware.camera" android:required="false"/>
    <application android:label="@string/app_name" android:icon="@drawable/ic_launcher" android:allowBackup="true" android:theme="@android:style/Theme.Material.Light.NoActionBar" android:supportsRtl="true" android:hardwareAccelerated="true">
        <activity android:name=".MainActivity" android:exported="true" android:launchMode="singleTask" android:configChanges="orientation|screenSize|keyboardHidden|screenLayout" android:windowSoftInputMode="adjustResize">
            <intent-filter>
                <action android:name="android.intent.action.MAIN"/>
                <category android:name="android.intent.category.LAUNCHER"/>
            </intent-filter>
        </activity>
        <service android:name=".ListenService" android:exported="false"/>
        <receiver android:name=".BootReceiver" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.BOOT_COMPLETED"/>
            </intent-filter>
        </receiver>
    </application>
</manifest>
APPEOF
mkdir -p app/src/main/res/values
cat > app/src/main/res/values/strings.xml <<'APPEOF'
<resources><string name="app_name">ویڈیو کال</string></resources>
APPEOF
mkdir -p app/src/main/res/drawable
cat > app/src/main/res/drawable/ic_launcher.xml <<'APPEOF'
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="512" android:viewportHeight="512">
    <path android:fillColor="#0E5A3A" android:pathData="M126,16h260a110,110 0 0 1 110,110v260a110,110 0 0 1 -110,110h-260a110,110 0 0 1 -110,-110v-260a110,110 0 0 1 110,-110z"/>
    <path android:fillColor="#FFFFFF" android:pathData="M140,160h150a40,40 0 0 1 40,40v112a40,40 0 0 1 -40,40h-150a40,40 0 0 1 -40,-40v-112a40,40 0 0 1 40,-40z"/>
    <path android:fillColor="#FFFFFF" android:pathData="M330,226L420,176L420,336L330,286z"/>
    <path android:fillColor="#25D366" android:pathData="M215,226a25,25 0 1 1 0,50a25,25 0 1 1 0,-50z"/>
</vector>
APPEOF
mkdir -p app/src/main/res/drawable
cat > app/src/main/res/drawable/ic_stat.xml <<'APPEOF'
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">
    <path android:fillColor="#FFFFFFFF" android:pathData="M4,6h10a2,2 0 0 1 2,2v8a2,2 0 0 1 -2,2h-10a2,2 0 0 1 -2,-2v-8a2,2 0 0 1 2,-2zM16,10l6,-3v10l-6,-3z"/>
</vector>
APPEOF
mkdir -p app/src/main/java/com/abdul/videocall
cat > app/src/main/java/com/abdul/videocall/Util.java <<'APPEOF'
package com.abdul.videocall;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public class Util {
    public static final String NTFY = "https://ntfy.sh/";
    public static final String SERVER = "meet.ffmuc.net";

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("vc", Context.MODE_PRIVATE);
    }

    public static String key(String number) {
        String d = number == null ? "" : number.replaceAll("[^0-9]", "");
        return d.length() > 9 ? d.substring(d.length() - 9) : d;
    }

    public static String topic(String number) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] h = md.digest(("urdu-video-call:" + key(number)).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder("uvc_");
            for (int i = 0; i < 12; i++) sb.append(String.format("%02x", h[i]));
            return sb.toString();
        } catch (Exception e) {
            return "uvc_" + key(number);
        }
    }

    public static void post(final String number, final String body) {
        new Thread(() -> {
            try {
                HttpURLConnection con = (HttpURLConnection) new URL(NTFY + topic(number)).openConnection();
                con.setRequestMethod("POST");
                con.setConnectTimeout(15000);
                con.setReadTimeout(15000);
                con.setDoOutput(true);
                con.setRequestProperty("Content-Type", "text/plain; charset=utf-8");
                OutputStream os = con.getOutputStream();
                os.write(body.getBytes(StandardCharsets.UTF_8));
                os.close();
                con.getResponseCode();
                con.disconnect();
            } catch (Exception ignored) {
            }
        }).start();
    }
}
APPEOF
mkdir -p app/src/main/java/com/abdul/videocall
cat > app/src/main/java/com/abdul/videocall/BootReceiver.java <<'APPEOF'
package com.abdul.videocall;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Util.prefs(context).getString("number", "").isEmpty()) {
            context.startForegroundService(new Intent(context, ListenService.class));
        }
    }
}
APPEOF
mkdir -p app/src/main/java/com/abdul/videocall
cat > app/src/main/java/com/abdul/videocall/ListenService.java <<'APPEOF'
package com.abdul.videocall;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.IBinder;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

public class ListenService extends Service {
    static final String CH_LISTEN = "listen";
    static final String CH_CALL = "calls_ring";
    static final int ID_LISTEN = 1;
    static final int ID_CALL = 2;
    private volatile boolean running = false;
    private Thread worker;

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel l = new NotificationChannel(CH_LISTEN, "کالیں سننا", NotificationManager.IMPORTANCE_MIN);
        l.setShowBadge(false);
        nm.createNotificationChannel(l);
        NotificationChannel c = new NotificationChannel(CH_CALL, "آنے والی کالیں", NotificationManager.IMPORTANCE_HIGH);
        Uri ring = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        c.setSound(ring, new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        c.enableVibration(true);
        c.setVibrationPattern(new long[]{0, 800, 600, 800, 600});
        c.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(c);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "DECLINE".equals(intent.getAction())) {
            getSystemService(NotificationManager.class).cancel(ID_CALL);
            String from = intent.getStringExtra("from");
            String room = intent.getStringExtra("room");
            if (from != null) {
                try {
                    JSONObject o = new JSONObject();
                    o.put("t", "busy");
                    o.put("room", room);
                    Util.post(from, o.toString());
                } catch (Exception ignored) {
                }
            }
        }
        PendingIntent open = PendingIntent.getActivity(this, 10, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(this, CH_LISTEN)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("ویڈیو کال")
                .setContentText("آنے والی کالوں کے لیے تیار")
                .setContentIntent(open)
                .setOngoing(true)
                .build();
        startForeground(ID_LISTEN, n);
        if (!running) {
            running = true;
            worker = new Thread(this::loop);
            worker.start();
        }
        return START_STICKY;
    }

    private void loop() {
        while (running) {
            String number = Util.prefs(this).getString("number", "");
            if (number.isEmpty()) {
                sleep(5000);
                continue;
            }
            HttpURLConnection con = null;
            try {
                con = (HttpURLConnection) new URL(Util.NTFY + Util.topic(number) + "/json").openConnection();
                con.setConnectTimeout(20000);
                con.setReadTimeout(120000);
                BufferedReader r = new BufferedReader(new InputStreamReader(con.getInputStream(), StandardCharsets.UTF_8));
                String line;
                while (running && (line = r.readLine()) != null) {
                    handle(line);
                }
            } catch (Exception e) {
                sleep(5000);
            } finally {
                if (con != null) con.disconnect();
            }
        }
    }

    private void handle(String line) {
        try {
            JSONObject ev = new JSONObject(line);
            if (!"message".equals(ev.optString("event"))) return;
            long age = System.currentTimeMillis() / 1000 - ev.optLong("time", 0);
            if (age > 60) return;
            JSONObject m = new JSONObject(ev.optString("message", "{}"));
            String t = m.optString("t");
            if ("call".equals(t)) {
                ring(m);
            } else if ("cancel".equals(t)) {
                getSystemService(NotificationManager.class).cancel(ID_CALL);
            }
        } catch (Exception ignored) {
        }
    }

    private void ring(JSONObject m) {
        String name = m.optString("name", "کوئی");
        String from = m.optString("from", "");
        String room = m.optString("room", "");
        boolean video = m.optBoolean("video", true);

        Intent show = new Intent(this, MainActivity.class);
        show.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        show.putExtra("room", room).putExtra("name", name).putExtra("from", from).putExtra("video", video).putExtra("answer", false);
        PendingIntent full = PendingIntent.getActivity(this, 20, show, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Intent ans = new Intent(this, MainActivity.class);
        ans.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        ans.putExtra("room", room).putExtra("name", name).putExtra("from", from).putExtra("video", video).putExtra("answer", true);
        PendingIntent answer = PendingIntent.getActivity(this, 21, ans, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Intent dec = new Intent(this, ListenService.class);
        dec.setAction("DECLINE");
        dec.putExtra("from", from).putExtra("room", room);
        PendingIntent decline = PendingIntent.getService(this, 22, dec, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Icon ic = Icon.createWithResource(this, R.drawable.ic_stat);
        Notification n = new Notification.Builder(this, CH_CALL)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(name)
                .setContentText(video ? "آپ کو ویڈیو کال کر رہا ہے" : "آپ کو آڈیو کال کر رہا ہے")
                .setCategory(Notification.CATEGORY_CALL)
                .setFullScreenIntent(full, true)
                .setContentIntent(full)
                .setOngoing(true)
                .setAutoCancel(true)
                .setTimeoutAfter(45000)
                .addAction(new Notification.Action.Builder(ic, "مسترد کریں", decline).build())
                .addAction(new Notification.Action.Builder(ic, "کال اٹھائیں", answer).build())
                .build();
        n.flags |= Notification.FLAG_INSISTENT;
        getSystemService(NotificationManager.class).notify(ID_CALL, n);
    }

    private void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
        }
    }

    @Override
    public void onDestroy() {
        running = false;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
APPEOF
mkdir -p app/src/main/java/com/abdul/videocall
cat > app/src/main/java/com/abdul/videocall/MainActivity.java <<'APPEOF'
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
        getWindow().setStatusBarColor(0xFF0E5A3A);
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
APPEOF
mkdir -p app/src/main/assets
cat > app/src/main/assets/index.html <<'APPEOF'
<!doctype html>
<html lang="ur" dir="rtl">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1">
<title>ویڈیو کال</title>
<style>
*{box-sizing:border-box;-webkit-tap-highlight-color:transparent}
body{margin:0;font-family:'Noto Nastaliq Urdu','Noto Naskh Arabic',serif;background:#f2f5f3;color:#1d1d1d;min-height:100vh}
.hide{display:none!important}
.head{background:#0e5a3a;color:#fff;padding:18px 18px 22px;display:flex;align-items:center;gap:14px}
.head .t{flex:1}
.head h1{margin:0;font-size:30px;font-weight:400;line-height:1.7}
.head p{margin:0;font-size:17px;opacity:.85;line-height:1.7}
.logo{width:56px;height:56px;border-radius:18px;background:#fff;display:flex;align-items:center;justify-content:center;flex:none}
.card{background:#fff;margin:14px;border-radius:20px;padding:16px;box-shadow:0 4px 16px rgba(0,0,0,.08)}
label{display:block;font-size:19px;line-height:1.9}
input{width:100%;font-size:21px;padding:12px 14px;border:2px solid #d9e2dc;border-radius:14px;outline:none;font-family:system-ui,sans-serif}
input.num{direction:ltr;text-align:center;letter-spacing:2px}
input.ur{font-family:inherit;padding:6px 14px}
input:focus{border-color:#0e5a3a}
.btn{display:flex;align-items:center;justify-content:center;gap:10px;width:100%;border:0;border-radius:16px;font-family:inherit;font-size:22px;line-height:1.8;padding:8px;margin-top:12px;color:#fff;background:#16a34a}
.btn.blue{background:#1f6fb5}.btn.wa{background:#25d366}.btn.gray{background:#e8ecea;color:#1d1d1d}
.two{display:flex;gap:10px}.two .btn{flex:1}
.btn:active{transform:scale(.98)}
.sec{font-size:20px;margin:6px 4px 2px;line-height:1.8;display:flex;justify-content:space-between;align-items:center}
.add{border:2px solid #0e5a3a;color:#0e5a3a;background:#fff;border-radius:12px;font-family:inherit;font-size:17px;padding:0 12px;line-height:1.8}
.c{display:flex;align-items:center;gap:10px;padding:10px 4px;border-bottom:1px solid #eef1ef}
.c:last-child{border-bottom:0}
.av{width:46px;height:46px;border-radius:50%;background:#0e5a3a;color:#fff;display:flex;align-items:center;justify-content:center;font-size:22px;flex:none}
.c .n{flex:1;min-width:0}
.c .n b{display:block;font-weight:400;font-size:20px;line-height:1.6}
.c .n span{font-family:system-ui;font-size:14px;color:#667;direction:ltr;display:inline-block}
.ic{width:46px;height:46px;border-radius:50%;border:0;display:flex;align-items:center;justify-content:center;flex:none}
.ic.v{background:#16a34a}.ic.a{background:#1f6fb5}.ic.d{background:#fff;border:1px solid #e5e5e5}
.empty{color:#778;font-size:17px;text-align:center;line-height:1.9;padding:10px}
.note{font-size:16px;color:#566;line-height:1.9;margin-top:8px}
.err{color:#c62828;font-size:17px;line-height:1.8}
#incoming{position:fixed;inset:0;background:linear-gradient(180deg,#0e5a3a,#06281a);color:#fff;display:flex;flex-direction:column;align-items:center;justify-content:space-between;padding:70px 20px 80px;z-index:9}
#incoming .big{width:130px;height:130px;border-radius:50%;background:rgba(255,255,255,.15);display:flex;align-items:center;justify-content:center;font-size:56px;margin:0 auto 18px;animation:pulse 1.6s infinite}
@keyframes pulse{0%{box-shadow:0 0 0 0 rgba(255,255,255,.35)}100%{box-shadow:0 0 0 30px rgba(255,255,255,0)}}
#incoming h2{margin:0;font-weight:400;font-size:38px;line-height:1.7;text-align:center}
#incoming p{margin:0;font-size:22px;opacity:.85;text-align:center;line-height:1.8}
.rb{display:flex;gap:70px}
.round{width:84px;height:84px;border-radius:50%;border:0;display:flex;align-items:center;justify-content:center}
.round.no{background:#e53935}.round.yes{background:#22c55e}
.rl{text-align:center;font-size:18px;margin-top:6px}
#dlg{position:fixed;inset:0;background:rgba(0,0,0,.45);display:flex;align-items:center;justify-content:center;z-index:8;padding:20px}
#dlg .card{width:100%;margin:0}
</style>
</head>
<body>

<div class="head">
  <div class="logo"><svg width="34" height="34" viewBox="0 0 24 24" fill="none" stroke="#0e5a3a" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><rect x="2" y="6" width="14" height="12" rx="3"/><path d="M16 10l6-3v10l-6-3z"/></svg></div>
  <div class="t"><h1>ویڈیو کال</h1><p id="me">اپنوں سے آمنے سامنے بات کریں</p></div>
</div>

<!-- Registration -->
<div id="reg" class="hide">
  <div class="card">
    <label>آپ کا نام</label>
    <input id="rname" class="ur" placeholder="اپنا نام لکھیں" maxlength="30">
    <label style="margin-top:8px">آپ کا موبائل نمبر</label>
    <input id="rnum" class="num" type="tel" placeholder="03001234567">
    <div class="err" id="rerr"></div>
    <button class="btn" id="rbtn">رجسٹر کریں</button>
    <div class="note">یہی نمبر آپ کی پہچان ہوگا۔ جن کے پاس یہ ایپ ہے وہ اسی نمبر پر آپ کو کال کر سکیں گے۔ رجسٹر کے بعد "بیٹری" کی اجازت مانگی جائے تو "Allow" دبائیں، تاکہ ایپ بند ہونے پر بھی کال کی گھنٹی بجے۔</div>
  </div>
</div>

<!-- Home -->
<div id="home" class="hide">
  <div class="card">
    <label>نمبر ملائیں</label>
    <input id="dial" class="num" type="tel" placeholder="03001234567">
    <div class="err" id="derr"></div>
    <div class="two">
      <button class="btn" id="dv"><svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="#fff" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><rect x="2" y="6" width="14" height="12" rx="3"/><path d="M16 10l6-3v10l-6-3z"/></svg>ویڈیو</button>
      <button class="btn blue" id="da"><svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#fff" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 16.9v3a2 2 0 0 1-2.2 2 19.8 19.8 0 0 1-8.6-3.1 19.5 19.5 0 0 1-6-6A19.8 19.8 0 0 1 2.1 4.2 2 2 0 0 1 4.1 2h3a2 2 0 0 1 2 1.7c.1.9.4 1.8.7 2.7a2 2 0 0 1-.5 2.1L8 9.8a16 16 0 0 0 6 6l1.3-1.3a2 2 0 0 1 2.1-.4c.9.3 1.8.6 2.7.7a2 2 0 0 1 1.7 2z"/></svg>آڈیو</button>
    </div>
  </div>

  <div class="card">
    <div class="sec"><span>رابطے</span><button class="add" id="addc">+ نیا رابطہ</button></div>
    <div id="list"></div>
  </div>

  <div class="card">
    <button class="btn wa" id="inv">ایپ دوستوں کو بھیجیں</button>
    <div class="note">جسے کال کرنی ہے، اس کے فون میں بھی یہ ایپ ہونی چاہیے اور اس نے اپنے نمبر سے رجسٹر کیا ہو۔</div>
    <button class="btn gray" id="edit">اپنا نام یا نمبر بدلیں</button>
  </div>
</div>

<!-- Add contact dialog -->
<div id="dlg" class="hide">
  <div class="card">
    <label>نام</label>
    <input id="cname" class="ur" maxlength="30">
    <label style="margin-top:8px">نمبر</label>
    <input id="cnum" class="num" type="tel">
    <div class="err" id="cerr"></div>
    <div class="two"><button class="btn gray" id="ccancel">واپس</button><button class="btn" id="csave">محفوظ کریں</button></div>
  </div>
</div>

<!-- Incoming call -->
<div id="incoming" class="hide">
  <div>
    <div class="big" id="inav">؟</div>
    <h2 id="inname"></h2>
    <p id="intype"></p>
  </div>
  <div class="rb">
    <div><button class="round no" id="inno"><svg width="38" height="38" viewBox="0 0 24 24" fill="none" stroke="#fff" stroke-width="2.4" stroke-linecap="round"><path d="M6 6l12 12M18 6L6 18"/></svg></button><div class="rl">مسترد</div></div>
    <div><button class="round yes" id="inyes"><svg width="38" height="38" viewBox="0 0 24 24" fill="none" stroke="#fff" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 16.9v3a2 2 0 0 1-2.2 2 19.8 19.8 0 0 1-8.6-3.1 19.5 19.5 0 0 1-6-6A19.8 19.8 0 0 1 2.1 4.2 2 2 0 0 1 4.1 2h3a2 2 0 0 1 2 1.7c.1.9.4 1.8.7 2.7a2 2 0 0 1-.5 2.1L8 9.8a16 16 0 0 0 6 6l1.3-1.3a2 2 0 0 1 2.1-.4c.9.3 1.8.6 2.7.7a2 2 0 0 1 1.7 2z"/></svg></button><div class="rl">اٹھائیں</div></div>
  </div>
</div>

<script>
const $=id=>document.getElementById(id);
const A=window.Android||{profile:()=>JSON.stringify(JSON.parse(localStorage.getItem('p')||'{}')),register:(n,m)=>localStorage.setItem('p',JSON.stringify({name:n,number:m})),call:(n,v)=>alert('call '+n+' '+v),join:()=>alert('join'),decline:()=>{},share:t=>alert(t)};
const store={get(k,d){try{return JSON.parse(localStorage.getItem(k))??d}catch(e){return d}},set(k,v){try{localStorage.setItem(k,JSON.stringify(v))}catch(e){}}};
const APK='https://github.com/Abdul0952/My-app/releases/latest';
const digits=s=>(s||'').replace(/[^0-9]/g,'');
const key=s=>{const d=digits(s);return d.length>9?d.slice(-9):d};
function show(id){['reg','home'].forEach(x=>$(x).classList.toggle('hide',x!==id))}
function profile(){try{return JSON.parse(A.profile())}catch(e){return{}}}
function esc(s){return String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]))}

function renderHome(){const p=profile();$('me').textContent=p.name+' · '+p.number;
  const L=store.get('contacts',[]);
  $('list').innerHTML=L.length?L.map((c,i)=>`<div class="c"><div class="av">${esc((c.name||'؟').trim().charAt(0))}</div><div class="n"><b>${esc(c.name)}</b><span>${esc(c.number)}</span></div>
   <button class="ic v" data-i="${i}" data-v="1"><svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="#fff" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><rect x="2" y="6" width="14" height="12" rx="3"/><path d="M16 10l6-3v10l-6-3z"/></svg></button>
   <button class="ic a" data-i="${i}" data-v="0"><svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#fff" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="M22 16.9v3a2 2 0 0 1-2.2 2 19.8 19.8 0 0 1-8.6-3.1 19.5 19.5 0 0 1-6-6A19.8 19.8 0 0 1 2.1 4.2 2 2 0 0 1 4.1 2h3a2 2 0 0 1 2 1.7c.1.9.4 1.8.7 2.7a2 2 0 0 1-.5 2.1L8 9.8a16 16 0 0 0 6 6l1.3-1.3a2 2 0 0 1 2.1-.4c.9.3 1.8.6 2.7.7a2 2 0 0 1 1.7 2z"/></svg></button>
   <button class="ic d" data-del="${i}"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#999" stroke-width="2.2" stroke-linecap="round"><path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13"/></svg></button></div>`).join('')
   :'<div class="empty">ابھی کوئی رابطہ نہیں۔ "+ نیا رابطہ" دبا کر نام اور نمبر محفوظ کریں۔</div>';
  document.querySelectorAll('[data-i]').forEach(b=>b.onclick=()=>{const c=L[+b.dataset.i];call(c.number,b.dataset.v==='1')});
  document.querySelectorAll('[data-del]').forEach(b=>b.onclick=()=>{const c=L[+b.dataset.del];if(confirm(c.name+' کو ہٹا دیں؟')){L.splice(+b.dataset.del,1);store.set('contacts',L);renderHome()}});
  show('home')}

function call(num,video){const p=profile();if(key(num).length<9){$('derr').textContent='پورا موبائل نمبر لکھیں';return}
  if(key(num)===key(p.number)){$('derr').textContent='یہ آپ کا اپنا نمبر ہے';return}
  $('derr').textContent='';A.call(digits(num),video)}

$('rbtn').onclick=()=>{const n=$('rname').value.trim(),m=digits($('rnum').value);
  if(!n){$('rerr').textContent='اپنا نام لکھیں';return} if(m.length<10){$('rerr').textContent='پورا موبائل نمبر لکھیں';return}
  A.register(n,m);renderHome()};
$('dv').onclick=()=>call($('dial').value,true);
$('da').onclick=()=>call($('dial').value,false);
$('addc').onclick=()=>{$('cname').value='';$('cnum').value=$('dial').value;$('cerr').textContent='';$('dlg').classList.remove('hide')};
$('ccancel').onclick=()=>$('dlg').classList.add('hide');
$('csave').onclick=()=>{const n=$('cname').value.trim(),m=digits($('cnum').value);if(!n||m.length<10){$('cerr').textContent='نام اور پورا نمبر لکھیں';return}
  const L=store.get('contacts',[]).filter(c=>key(c.number)!==key(m));L.unshift({name:n,number:m});store.set('contacts',L);$('dlg').classList.add('hide');renderHome()};
$('inv').onclick=()=>{const p=profile();A.share('📞 "ویڈیو کال" ایپ انسٹال کریں، پھر مجھے فری ویڈیو اور آڈیو کال کریں۔\nمیرا نمبر: '+p.number+'\n\nایپ یہاں سے ڈاؤن لوڈ کریں:\n'+APK)};
$('edit').onclick=()=>{const p=profile();$('rname').value=p.name||'';$('rnum').value=p.number||'';show('reg')};

let IN=null;
function incoming(o){IN=o;$('inname').textContent=o.name||'کوئی';$('inav').textContent=(o.name||'؟').trim().charAt(0);
  $('intype').textContent=o.video?'ویڈیو کال آ رہی ہے':'آڈیو کال آ رہی ہے';$('incoming').classList.remove('hide')}
$('inyes').onclick=()=>{$('incoming').classList.add('hide');A.join(IN.room,!!IN.video)};
$('inno').onclick=()=>{$('incoming').classList.add('hide');A.decline(IN.from||'',IN.room);history.replaceState(null,'',location.pathname)};

function checkHash(){const h=location.hash;if(h.startsWith('#in=')){try{incoming(JSON.parse(decodeURIComponent(h.slice(4))))}catch(e){}}}
window.addEventListener('hashchange',checkHash);
(function init(){const p=profile();
  if(p.number){renderHome()}else{show('reg')}
  checkHash()})();
</script>
</body>
</html>
APPEOF
echo "App files created"
