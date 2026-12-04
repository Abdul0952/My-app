package com.abdul.videocall;

import android.Manifest;
import android.app.Activity;
import android.app.DownloadManager;
import android.app.NotificationManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.IntentFilter;
import android.database.Cursor;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Environment;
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
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private static volatile MainActivity inst;
    private WebView web;
    private static final String HOME = "file:///android_asset/index.html";
    /** The call screen is served from a private https address so the call service can be embedded. */
    private static final String ASSET_HOST = "appassets.androidplatform.net";
    private static final String CALL = "https://" + ASSET_HOST + "/assets/call.html";
    private AudioManager am;
    private PowerManager.WakeLock prox, voiceProx;
    private static final StringBuilder LOG = new StringBuilder();
    private android.media.MediaPlayer vp;
    private String vpSrc;
    private boolean vpEar = false;
    private android.hardware.SensorEventListener vpSensor;
    private boolean inCall = false, answered = false, curVideo = false, speakerOn = false;
    private String curPeer = null, curRoom = null, curParams = "{}";
    /** True while the app's own screen is shown; the bridge only answers app pages there. */
    private volatile boolean onHome = true;
    private ToneGenerator tone;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ringTimeout = this::stopRing;
    private static final String RELEASES = "https://api.github.com/repos/Abdul0952/My-app/releases/latest";
    private long downloadId = -1;
    private boolean installPending = false;
    private android.webkit.ValueCallback<Uri[]> fileCb;
    /** Web client ID from Google Cloud (project "Video call app"). Not a secret. */
    private static final String GOOGLE_WEB_CLIENT = "32727657037-jomr64a2e7r4299rgpectkn7n7a6ufj9.apps.googleusercontent.com";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        inst = this;
        installCrashReporter();
        getWindow().setStatusBarColor(0xFF1B1240);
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
        // The call service runs inside a frame; it needs its cookies to keep the call on one server.
        try {
            android.webkit.CookieManager.getInstance().setAcceptCookie(true);
            android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
        } catch (Throwable ignored) {
        }
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView v, String url, android.graphics.Bitmap icon) {
                onHome = url != null && url.startsWith(HOME);
                // The call service left the call room (e.g. went to its home or close page): end the call.
                if (inCall && url != null && !url.startsWith(callBase())) handler.post(() -> {
                    if (inCall) endCall(true);
                });
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                if (inCall && url != null && url.startsWith(callBase())) injectCallScreen();
            }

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
                runOnUiThread(() -> {
                    if (inCall || onHome) request.grant(request.getResources());
                    else request.deny();
                });
            }

            @Override
            public boolean onConsoleMessage(android.webkit.ConsoleMessage m) {
                synchronized (LOG) {
                    LOG.append(m.messageLevel().name().charAt(0)).append(": ").append(m.message());
                    String src = m.sourceId();
                    if (src != null && !src.isEmpty()) LOG.append(" [").append(src.substring(src.lastIndexOf('/') + 1)).append(':').append(m.lineNumber()).append(']');
                    LOG.append('\n');
                    if (LOG.length() > 6000) LOG.delete(0, LOG.length() - 6000);
                }
                return true;
            }

            @Override
            public boolean onShowFileChooser(WebView v, android.webkit.ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                try {
                    Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("image/*");
                    startActivityForResult(Intent.createChooser(i, "Choose photo"), 7);
                } catch (Exception e) {
                    fileCb = null;
                    return false;
                }
                return true;
            }
        });
        web.addJavascriptInterface(new Bridge(), "Android");
        am = getSystemService(AudioManager.class);
        setContentView(web);
        if (!Util.prefs(this).getString("number", "").isEmpty()) startListen();
        if (!handleCall(getIntent())) web.loadUrl(HOME);
        showLastCrash();
    }

    // ---------------- crash report (so problems can be fixed without a PC) ----------------

    private void installCrashReporter() {
        final Thread.UncaughtExceptionHandler def = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try {
                java.io.StringWriter sw = new java.io.StringWriter();
                e.printStackTrace(new java.io.PrintWriter(sw));
                String r = "v" + currentVersion() + " Android " + Build.VERSION.RELEASE + " " + Build.MODEL + "\n" + sw;
                Util.prefs(this).edit().putString("crash", r.length() > 3000 ? r.substring(0, 3000) : r).commit();
            } catch (Throwable ignored) {
            }
            if (def != null) def.uncaughtException(t, e);
        });
    }

    private void showLastCrash() {
        final String r = Util.prefs(this).getString("crash", "");
        if (r.isEmpty()) return;
        Util.prefs(this).edit().remove("crash").apply();
        showError(r);
    }

    private void showError(final String r) {
        try {
            new android.app.AlertDialog.Builder(this)
                    .setTitle("Q Call closed because of an error")
                    .setMessage("Please take a screenshot of this and send it so it can be fixed:\n\n" + r)
                    .setPositiveButton("Copy", (d, w) -> {
                        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("error", r));
                        Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
                    })
                    .setNegativeButton("Close", null)
                    .show();
        } catch (Throwable ignored) {
        }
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
        if (Build.VERSION.SDK_INT >= 34 && !Util.prefs(this).getBoolean("fsiAsked", false)
                && !getSystemService(NotificationManager.class).canUseFullScreenIntent()) {
            Util.prefs(this).edit().putBoolean("fsiAsked", true).apply();
            try {
                Toast.makeText(this, "Allow full-screen calls so incoming calls show like a phone call", Toast.LENGTH_LONG).show();
                startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + getPackageName())));
            } catch (Exception ignored) {
            }
        }
    }

    private void startListen() {
        try {
            startForegroundService(new Intent(this, ListenService.class));
        } catch (Throwable ignored) {
        }
    }

    private String myName() {
        String n = Util.prefs(this).getString("name", "");
        return n.isEmpty() ? Util.t(this, "guest") : n;
    }

    /** The call opens the call service page directly (it does not allow being shown inside another page). */
    private String callBase() {
        return "https://" + Util.SERVER + "/" + (curRoom == null ? "" : curRoom);
    }

    private String callUrl(String peer, String peerName, String room, boolean video, boolean out) {
        try {
            JSONObject o = new JSONObject();
            o.put("video", video);
            o.put("out", out);
            o.put("peer", peer == null ? "" : peer);
            o.put("name", peerName == null || peerName.isEmpty() ? (peer == null ? "" : peer) : peerName);
            curParams = o.toString();
            StringBuilder h = new StringBuilder("#");
            String[][] cfg = {
                    {"config.prejoinConfig.enabled", "false"}, {"config.prejoinPageEnabled", "false"},
                    {"config.disableDeepLinking", "true"}, {"config.startWithAudioMuted", "false"},
                    {"config.startWithVideoMuted", video ? "false" : "true"}, {"config.toolbarButtons", "[]"},
                    {"config.notifications", "[]"}, {"config.disableInviteFunctions", "true"},
                    {"config.hideConferenceSubject", "true"}, {"config.hideConferenceTimer", "true"},
                    {"config.disableReactions", "true"}, {"config.enableClosePage", "false"},
                    {"config.defaultLanguage", "\"en\""}, {"config.disableProfile", "true"},
                    {"config.p2p.enabled", "true"}, {"config.connectionIndicators.disabled", "true"},
                    {"config.requireDisplayName", "false"}, {"config.enableWelcomePage", "false"},
                    {"interfaceConfig.SHOW_JITSI_WATERMARK", "false"}, {"interfaceConfig.MOBILE_APP_PROMO", "false"},
                    {"interfaceConfig.DISABLE_JOIN_LEAVE_NOTIFICATIONS", "true"},
                    {"userInfo.displayName", JSONObject.quote(myName())}};
            for (String[] kv : cfg) {
                if (h.length() > 1) h.append('&');
                h.append(kv[0]).append('=').append(URLEncoder.encode(kv[1], "UTF-8").replace("+", "%20"));
            }
            return "https://" + Util.SERVER + "/" + room + h;
        } catch (Exception e) {
            return HOME;
        }
    }

    /** Puts the Q Call screen (name, timer, buttons) on top of the call service page. */
    private void injectCallScreen() {
        try {
            java.io.InputStream in = getAssets().open("inject.js");
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            web.evaluateJavascript("window.__QP=" + curParams + ";" + bo.toString("UTF-8"), null);
        } catch (Exception ignored) {
        }
    }

    class Bridge {
        @JavascriptInterface
        public String profile() {
            if (!onHome) return "{}";
            try {
                JSONObject o = new JSONObject();
                o.put("name", Util.prefs(MainActivity.this).getString("name", ""));
                o.put("number", Util.prefs(MainActivity.this).getString("number", ""));
                o.put("lang", Util.prefs(MainActivity.this).getString("lang", ""));
                o.put("photo", Util.prefs(MainActivity.this).getString("photo", ""));
                o.put("account", Util.prefs(MainActivity.this).getString("account", ""));
                return o.toString();
            } catch (Exception e) {
                return "{}";
            }
        }

        @JavascriptInterface
        public void setName(String name) {
            if (!onHome) return;
            saveName(name);
        }

        @JavascriptInterface
        public void setLang(String lang) {
            if (!onHome) return;
            Util.prefs(MainActivity.this).edit().putString("lang", lang).apply();
        }

        @JavascriptInterface
        public void register(String name, String number) {
            if (!onHome) return;
            Util.prefs(MainActivity.this).edit().putString("name", name).putString("number", number).apply();
            runOnUiThread(() -> {
                startListen();
                askBattery();
            });
        }

        @JavascriptInterface
        public void call(String number, boolean video, String peerName) {
            if (!onHome) return;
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
            if (!onHome) return;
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

        /** Opens Google's account picker; the result goes to window.onGoogle(). */
        @JavascriptInterface
        public void googleSignIn() {
            if (!onHome) return;
            runOnUiThread(MainActivity.this::googleSignIn);
        }

        @JavascriptInterface
        public String version() {
            return currentVersion();
        }

        /** Looks for a newer release on GitHub and tells the page (window.onUpdate). */
        @JavascriptInterface
        public void checkUpdate() {
            if (!onHome) return;
            MainActivity.this.checkUpdate();
        }

        /** Downloads the new APK and opens Android's install screen when it is ready. */
        @JavascriptInterface
        public void installUpdate(String url) {
            if (!onHome) return;
            runOnUiThread(() -> startDownload(url));
        }

        @JavascriptInterface
        public void battery() {
            if (!onHome) return;
            runOnUiThread(MainActivity.this::askBattery);
        }

        @JavascriptInterface
        public void decline(String from, String room, String text) {
            if (!onHome) return;
            getSystemService(NotificationManager.class).cancel(ListenService.ID_CALL);
            ListenService.sendBusy(MainActivity.this, from, room, text);
        }

        @JavascriptInterface
        public void sendMsg(String to, String text, String id) {
            if (!onHome) return;
            try {
                JSONObject o = new JSONObject();
                o.put("t", "msg");
                o.put("from", Util.prefs(MainActivity.this).getString("number", ""));
                o.put("name", myName());
                o.put("text", text);
                o.put("id", id);
                Util.send(to, o, () -> tick(to, id));
            } catch (Exception ignored) {
            }
        }

        /** Tells the other phone that I opened the chat (blue ticks). */
        @JavascriptInterface
        public void markRead(String to) {
            if (!onHome) return;
            try {
                JSONObject o = new JSONObject();
                o.put("t", "read");
                o.put("from", Util.prefs(MainActivity.this).getString("number", ""));
                Util.send(to, o);
            } catch (Exception ignored) {
            }
        }

        /** Plays a voice message; holding the phone to the ear switches to the earpiece. */
        @JavascriptInterface
        public void playVoice(String src) {
            if (!onHome) return;
            runOnUiThread(() -> MainActivity.this.playVoice(src));
        }

        @JavascriptInterface
        public void stopVoice() {
            if (!onHome) return;
            runOnUiThread(() -> MainActivity.this.stopVoice());
        }

        /** Recent messages from the call service, to find out why a call does not connect. */
        @JavascriptInterface
        public String logs() {
            synchronized (LOG) {
                return LOG.toString();
            }
        }

        /** Saves a recorded voice message, sends it encrypted, and returns the local file for playback. */
        @JavascriptInterface
        public String sendVoice(String to, String base64, long durMs, String id) {
            if (!onHome) return "";
            try {
                byte[] audio = android.util.Base64.decode(base64, android.util.Base64.DEFAULT);
                java.io.File dir = new java.io.File(getFilesDir(), "voice");
                dir.mkdirs();
                java.io.File f = new java.io.File(dir, "out_" + System.currentTimeMillis() + ".webm");
                java.io.FileOutputStream fo = new java.io.FileOutputStream(f);
                fo.write(audio);
                fo.close();
                JSONObject o = new JSONObject();
                o.put("t", "voice");
                o.put("from", Util.prefs(MainActivity.this).getString("number", ""));
                o.put("name", myName());
                o.put("dur", durMs);
                o.put("id", id);
                Util.sendVoice(to, o, audio, () -> tick(to, id));
                return "file://" + f.getAbsolutePath();
            } catch (Exception e) {
                return "";
            }
        }

        @JavascriptInterface
        public void clearNotes() {
            if (!onHome) return;
            getSystemService(NotificationManager.class).cancel(ListenService.ID_INFO);
        }

        /** Returns calls received by the background service since the last check, then clears them. */
        @JavascriptInterface
        public String inbox() {
            if (!onHome) return "[]";
            String v = Util.prefs(MainActivity.this).getString("inbox", "[]");
            Util.prefs(MainActivity.this).edit().putString("inbox", "[]").apply();
            return v;
        }

        @JavascriptInterface
        public void copy(String text) {
            if (!onHome) return;
            runOnUiThread(() -> {
                ClipboardManager cm = getSystemService(ClipboardManager.class);
                cm.setPrimaryClip(ClipData.newPlainText("text", text));
                Toast.makeText(MainActivity.this, Util.t(MainActivity.this, "copied"), Toast.LENGTH_SHORT).show();
            });
        }

        @JavascriptInterface
        public void share(String text) {
            if (!onHome) return;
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

    // ---------------- Google sign-in ----------------

    private void googleSignIn() {
        try {
            GetSignInWithGoogleOption opt = new GetSignInWithGoogleOption.Builder(GOOGLE_WEB_CLIENT).build();
            GetCredentialRequest req = new GetCredentialRequest.Builder().addCredentialOption(opt).build();
            CredentialManager.create(this).getCredentialAsync(this, req, new CancellationSignal(), handler::post,
                    new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                        @Override
                        public void onResult(GetCredentialResponse r) {
                            try {
                                onGoogleCredential(r.getCredential());
                            } catch (Throwable e) {
                                googleFailed(e);
                            }
                        }

                        @Override
                        public void onError(GetCredentialException e) {
                            String m = e instanceof GetCredentialCancellationException ? "" : e.getClass().getSimpleName() + ": " + e.getMessage();
                            googleResult(null, null, null, m);
                        }
                    });
        } catch (Throwable e) {
            googleFailed(e);
        }
    }

    private void googleFailed(Throwable e) {
        java.io.StringWriter sw = new java.io.StringWriter();
        e.printStackTrace(new java.io.PrintWriter(sw));
        String r = sw.toString();
        showError(r.length() > 2500 ? r.substring(0, 2500) : r);
        googleResult(null, null, null, String.valueOf(e));
    }

    private void onGoogleCredential(Credential c) {
        try {
            if (c instanceof CustomCredential && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(c.getType())) {
                GoogleIdTokenCredential g = GoogleIdTokenCredential.Companion.createFrom(c.getData());
                String email = Util.norm(g.getId());
                String name = g.getDisplayName() != null ? g.getDisplayName() : email.substring(0, email.indexOf('@'));
                String photo = g.getProfilePictureUri() != null ? g.getProfilePictureUri().toString() : "";
                Util.prefs(this).edit().putString("number", email).putString("name", name).putString("photo", photo)
                        .putString("account", "google").putLong("since", 0).putString("lastId", "").apply();
                try {
                    startListen();
                } catch (Throwable ignored) {
                }
                googleResult(email, name, photo, null);
                handler.postDelayed(this::askBattery, 1500);
                return;
            }
            googleResult(null, null, null, "Unexpected sign-in result");
        } catch (Throwable e) {
            googleFailed(e);
        }
    }

    private void googleResult(String email, String name, String photo, String error) {
        try {
            JSONObject o = new JSONObject();
            if (error == null) {
                o.put("ok", true);
                o.put("email", email);
                o.put("name", name);
                o.put("photo", photo);
            } else {
                o.put("error", error);
            }
            js("window.onGoogle&&onGoogle(" + o + ")");
        } catch (Exception ignored) {
        }
    }

    // ---------------- in-app update ----------------

    private String currentVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "1.0";
        }
    }

    /** "1.12" -> 12 ; "v1.12" -> 12 */
    private static int build(String v) {
        try {
            String s = v.replaceAll("[^0-9.]", "");
            return Integer.parseInt(s.substring(s.lastIndexOf('.') + 1));
        } catch (Exception e) {
            return 0;
        }
    }

    private void js(String code) {
        runOnUiThread(() -> {
            String u = web.getUrl();
            if (u != null && u.startsWith(HOME)) web.evaluateJavascript(code, null);
        });
    }

    private void checkUpdate() {
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(RELEASES).openConnection();
                c.setRequestProperty("Accept", "application/vnd.github+json");
                c.setRequestProperty("User-Agent", "VideoCall-app");
                c.setConnectTimeout(15000);
                c.setReadTimeout(15000);
                StringBuilder sb = new StringBuilder();
                BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream()));
                String line;
                while ((line = r.readLine()) != null) sb.append(line);
                r.close();
                JSONObject rel = new JSONObject(sb.toString());
                String tag = rel.optString("tag_name");
                String url = null;
                JSONArray as = rel.optJSONArray("assets");
                for (int i = 0; as != null && i < as.length(); i++) {
                    JSONObject a = as.getJSONObject(i);
                    if (a.optString("name").endsWith(".apk")) url = a.optString("browser_download_url");
                }
                JSONObject o = new JSONObject();
                if (url != null && build(tag) > build(currentVersion())) {
                    o.put("latest", tag.replaceFirst("^v", ""));
                    o.put("url", url);
                }
                js("window.onUpdate&&onUpdate(" + o + ")");
            } catch (Exception e) {
                js("window.onUpdate&&onUpdate({})");
            }
        }).start();
    }

    private final BroadcastReceiver downloadDone = new BroadcastReceiver() {
        @Override
        public void onReceive(Context ctx, Intent i) {
            if (i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -2) == downloadId) installDownloaded();
        }
    };

    private void startDownload(String url) {
        try {
            DownloadManager dm = getSystemService(DownloadManager.class);
            DownloadManager.Request rq = new DownloadManager.Request(Uri.parse(url))
                    .setTitle(getString(R.string.app_name) + " update")
                    .setMimeType("application/vnd.android.package-archive")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                    .setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, "VideoCall-update-" + System.currentTimeMillis() + ".apk");
            downloadId = dm.enqueue(rq);
            try {
                unregisterReceiver(downloadDone);
            } catch (Exception ignored) {
            }
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(downloadDone, new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), Context.RECEIVER_EXPORTED);
            else registerReceiver(downloadDone, new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE));
            js("window.onUpdateProgress&&onUpdateProgress('Downloading… 0%')");
            handler.postDelayed(progress, 700);
        } catch (Exception e) {
            Toast.makeText(this, "Download failed, try again", Toast.LENGTH_LONG).show();
        }
    }

    private final Runnable progress = new Runnable() {
        @Override
        public void run() {
            if (downloadId < 0) return;
            try (Cursor cur = getSystemService(DownloadManager.class).query(new DownloadManager.Query().setFilterById(downloadId))) {
                if (cur != null && cur.moveToFirst()) {
                    int st = cur.getInt(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                    long done = cur.getLong(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                    long total = cur.getLong(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                    if (st == DownloadManager.STATUS_FAILED) {
                        js("window.onUpdateProgress&&onUpdateProgress('Download failed — tap Update to retry')");
                        return;
                    }
                    if (st != DownloadManager.STATUS_SUCCESSFUL) {
                        int pc = total > 0 ? (int) (done * 100 / total) : 0;
                        js("window.onUpdateProgress&&onUpdateProgress('Downloading… " + pc + "%')");
                        handler.postDelayed(this, 700);
                    }
                }
            } catch (Exception ignored) {
            }
        }
    };

    private void installDownloaded() {
        if (downloadId < 0) return;
        // Android asks once: "Allow this app to install updates?"
        if (!getPackageManager().canRequestPackageInstalls()) {
            installPending = true;
            Toast.makeText(this, "Allow \"Install unknown apps\" for Video Call, then come back", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
            return;
        }
        installPending = false;
        try {
            Uri apk = getSystemService(DownloadManager.class).getUriForDownloadedFile(downloadId);
            if (apk == null) return;
            js("window.onUpdateProgress&&onUpdateProgress('Ready — tap Install')");
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(apk, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "Could not open the installer", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == 7 && fileCb != null) {
            Uri u = (res == RESULT_OK && data != null) ? data.getData() : null;
            fileCb.onReceiveValue(u == null ? null : new Uri[]{u});
            fileCb = null;
        }
    }

    /** Saves the name the user typed on the profile screen. */
    void saveName(String name) {
        if (name != null && !name.trim().isEmpty()) Util.prefs(this).edit().putString("name", name.trim()).apply();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (installPending && getPackageManager().canRequestPackageInstalls()) installDownloaded();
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

    // ---------------- message ticks ----------------

    private void tick(String to, String id) {
        js("window.onTick&&onTick(" + JSONObject.quote(to) + "," + JSONObject.quote(id) + ",1)");
    }

    // ---------------- voice message playback (speaker, or earpiece when held to the ear) ----------------

    private void playVoice(String src) {
        boolean same = src.equals(vpSrc) && vp != null;
        stopVoice();
        if (same) return; // second tap = stop
        vpSrc = src;
        if (!startVp(0, false)) return;
        try {
            android.hardware.SensorManager sm = getSystemService(android.hardware.SensorManager.class);
            final android.hardware.Sensor ps = sm.getDefaultSensor(android.hardware.Sensor.TYPE_PROXIMITY);
            if (ps != null) {
                vpSensor = new android.hardware.SensorEventListener() {
                    @Override
                    public void onSensorChanged(android.hardware.SensorEvent e) {
                        boolean near = e.values[0] < Math.min(5f, ps.getMaximumRange());
                        if (vp != null && near != vpEar) {
                            int pos = 0;
                            try {
                                pos = vp.getCurrentPosition();
                            } catch (Exception ignored) {
                            }
                            startVp(pos, near);
                        }
                    }

                    @Override
                    public void onAccuracyChanged(android.hardware.Sensor s, int a) {
                    }
                };
                sm.registerListener(vpSensor, ps, android.hardware.SensorManager.SENSOR_DELAY_NORMAL);
            }
        } catch (Exception ignored) {
        }
        handler.post(vpProgress);
    }

    private boolean startVp(int pos, boolean ear) {
        try {
            if (vp != null) {
                try {
                    vp.release();
                } catch (Exception ignored) {
                }
                vp = null;
            }
            vpEar = ear;
            if (ear) {
                am.setMode(AudioManager.MODE_IN_COMMUNICATION);
                if (Build.VERSION.SDK_INT >= 31) {
                    for (AudioDeviceInfo d : am.getAvailableCommunicationDevices())
                        if (d.getType() == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE) am.setCommunicationDevice(d);
                }
                am.setSpeakerphoneOn(false);
                try {
                    if (voiceProx == null)
                        voiceProx = getSystemService(PowerManager.class).newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "qcall:voice");
                    if (!voiceProx.isHeld()) voiceProx.acquire(10 * 60 * 1000L);
                } catch (Exception ignored) {
                }
            } else {
                restoreAudioAfterVoice();
            }
            android.media.MediaPlayer m = new android.media.MediaPlayer();
            m.setAudioAttributes(new android.media.AudioAttributes.Builder()
                    .setUsage(ear ? android.media.AudioAttributes.USAGE_VOICE_COMMUNICATION : android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build());
            m.setDataSource(vpSrc.startsWith("file://") ? vpSrc.substring(7) : vpSrc);
            m.prepare();
            if (pos > 0) m.seekTo(pos);
            m.setOnCompletionListener(x -> stopVoice());
            m.start();
            vp = m;
            return true;
        } catch (Exception e) {
            Toast.makeText(this, "Could not play this voice message", Toast.LENGTH_SHORT).show();
            stopVoice();
            return false;
        }
    }

    private final Runnable vpProgress = new Runnable() {
        @Override
        public void run() {
            if (vp == null) return;
            try {
                js("window.onVoice&&onVoice(" + JSONObject.quote(vpSrc) + ",'play'," + vp.getCurrentPosition() + "," + vp.getDuration() + ")");
            } catch (Exception ignored) {
            }
            handler.postDelayed(this, 250);
        }
    };

    private void restoreAudioAfterVoice() {
        try {
            if (voiceProx != null && voiceProx.isHeld()) voiceProx.release();
        } catch (Exception ignored) {
        }
        if (inCall) return;
        try {
            if (Build.VERSION.SDK_INT >= 31) am.clearCommunicationDevice();
            am.setSpeakerphoneOn(false);
            am.setMode(AudioManager.MODE_NORMAL);
        } catch (Exception ignored) {
        }
    }

    private void stopVoice() {
        handler.removeCallbacks(vpProgress);
        String src = vpSrc;
        vpSrc = null;
        if (vpSensor != null) {
            try {
                getSystemService(android.hardware.SensorManager.class).unregisterListener(vpSensor);
            } catch (Exception ignored) {
            }
            vpSensor = null;
        }
        if (vp != null) {
            try {
                vp.release();
            } catch (Exception ignored) {
            }
            vp = null;
        }
        boolean wasEar = vpEar;
        vpEar = false;
        if (wasEar || (voiceProx != null && voiceProx.isHeld())) restoreAudioAfterVoice();
        if (src != null) js("window.onVoice&&onVoice(" + JSONObject.quote(src) + ",'stop',0,0)");
    }

    // ---------------- calls: audio routing and ending ----------------

    private void startCall(String peer, String peerName, String room, boolean video, boolean isAnswered) {
        stopVoice();
        synchronized (LOG) {
            LOG.setLength(0);
        }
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
        stopVoice();
        if (inCall) endCall(true);
        stopRing();
        if (inst == this) inst = null;
        try {
            unregisterReceiver(downloadDone);
        } catch (Exception ignored) {
        }
        if (web != null) web.destroy();
        super.onDestroy();
    }
}
