package com.abdul.videocall;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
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

/** AQ Plan: business lists (travel agents and more) with call / WhatsApp / notes. All screens are in assets. */
public class MainActivity extends Activity {
    private WebView web;
    private static final String HOME = "file:///android_asset/index.html";
    private static final String RELEASES = "https://api.github.com/repos/Abdul0952/My-app/releases/latest";
    /** Web client ID from Google Cloud (project video-call-app-516700). Not a secret. */
    private static final String GOOGLE_WEB_CLIENT = "32727657037-jomr64a2e7r4299rgpectkn7n7a6ufj9.apps.googleusercontent.com";
    /** SHA-256 of the only Google accounts allowed to sign in. */
    private static final String[] ALLOWED = {"13a4c80d9ceec9084c40d05b7523a5bdbc1edd7f558b956fd84c34884b9c4f7a", "c37f143ad3d150b2f7dd9d8773c998ae16cea322b1e7a3c3385c9d14d085fbae"};
    private static final int REQ_SAVE = 11, REQ_OPEN = 12;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private long downloadId = -1;
    private boolean installPending = false;
    private String pendingSave = null;

    SharedPreferences prefs() {
        return getSharedPreferences("vc", Context.MODE_PRIVATE);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        installCrashReporter();
        getWindow().setStatusBarColor(0xFF1B1240);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                String u = req.getUrl().toString();
                if (u.startsWith(HOME)) return false;
                openLink(u);
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient());
        web.addJavascriptInterface(new Bridge(), "Android");
        setContentView(web);
        web.loadUrl(HOME);
        showLastCrash();
    }

    /** tel:, WhatsApp, mail and web links open in the phone's own apps. */
    private void openLink(String u) {
        try {
            Intent i = new Intent(u.startsWith("tel:") ? Intent.ACTION_DIAL : Intent.ACTION_VIEW, Uri.parse(u));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "No app can open this", Toast.LENGTH_SHORT).show();
        }
    }

    // ---------------- crash report (so problems can be fixed without a PC) ----------------

    private void installCrashReporter() {
        final Thread.UncaughtExceptionHandler def = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try {
                java.io.StringWriter sw = new java.io.StringWriter();
                e.printStackTrace(new java.io.PrintWriter(sw));
                String r = "v" + currentVersion() + " Android " + Build.VERSION.RELEASE + " " + Build.MODEL + "\n" + sw;
                prefs().edit().putString("crash", r.length() > 3000 ? r.substring(0, 3000) : r).commit();
            } catch (Throwable ignored) {
            }
            if (def != null) def.uncaughtException(t, e);
        });
    }

    private void showLastCrash() {
        final String r = prefs().getString("crash", "");
        if (r.isEmpty()) return;
        prefs().edit().remove("crash").apply();
        showError(r);
    }

    private void showError(final String r) {
        try {
            new android.app.AlertDialog.Builder(this)
                    .setTitle("AQ Plan closed because of an error")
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

    private void js(String code) {
        runOnUiThread(() -> web.evaluateJavascript(code, null));
    }

    // ---------------- bridge for the screens ----------------

    class Bridge {
        @JavascriptInterface
        public String profile() {
            try {
                JSONObject o = new JSONObject();
                o.put("name", prefs().getString("name", ""));
                o.put("email", prefs().getString("number", ""));
                o.put("photo", prefs().getString("photo", ""));
                o.put("account", prefs().getString("account", ""));
                return o.toString();
            } catch (Exception e) {
                return "{}";
            }
        }

        @JavascriptInterface
        public void setName(String name) {
            if (name != null && !name.trim().isEmpty()) prefs().edit().putString("name", name.trim()).apply();
        }

        @JavascriptInterface
        public void googleSignIn() {
            runOnUiThread(MainActivity.this::googleSignIn);
        }

        @JavascriptInterface
        public boolean allowed() {
            return isAllowed(prefs().getString("number", ""));
        }

        @JavascriptInterface
        public void signOut() {
            prefs().edit().remove("number").remove("account").remove("photo").apply();
        }

        @JavascriptInterface
        public String version() {
            return currentVersion();
        }

        @JavascriptInterface
        public void checkUpdate() {
            MainActivity.this.checkUpdate();
        }

        @JavascriptInterface
        public void installUpdate(String url) {
            runOnUiThread(() -> startDownload(url));
        }

        /** Reads a text file from the app's assets (the built-in business lists). */
        @JavascriptInterface
        public String asset(String path) {
            try (InputStream in = getAssets().open(path)) {
                return readAll(in);
            } catch (Exception e) {
                return "";
            }
        }

        @JavascriptInterface
        public void open(String url) {
            runOnUiThread(() -> openLink(url));
        }

        /** Asks where to save a file (backup or CSV), then writes the text there. */
        @JavascriptInterface
        public void saveFile(String name, String text, String mime) {
            runOnUiThread(() -> {
                pendingSave = text;
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType(mime == null || mime.isEmpty() ? "text/plain" : mime);
                i.putExtra(Intent.EXTRA_TITLE, name);
                try {
                    startActivityForResult(i, REQ_SAVE);
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Cannot save here", Toast.LENGTH_SHORT).show();
                }
            });
        }

        /** Lets the user pick a file (CSV or backup); the text goes to window.onFile(name, text). */
        @JavascriptInterface
        public void pickFile() {
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                try {
                    startActivityForResult(Intent.createChooser(i, "Choose file"), REQ_OPEN);
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Cannot open files", Toast.LENGTH_SHORT).show();
                }
            });
        }

        @JavascriptInterface
        public void share(String text) {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, text);
            startActivity(Intent.createChooser(i, "Share"));
        }

        @JavascriptInterface
        public void copy(String text) {
            runOnUiThread(() -> {
                getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("text", text));
                Toast.makeText(MainActivity.this, "Copied", Toast.LENGTH_SHORT).show();
            });
        }

        @JavascriptInterface
        public void toast(String text) {
            runOnUiThread(() -> Toast.makeText(MainActivity.this, text, Toast.LENGTH_SHORT).show());
        }
    }

    private static String readAll(InputStream in) throws Exception {
        StringBuilder sb = new StringBuilder();
        BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        char[] buf = new char[8192];
        int n;
        while ((n = r.read(buf)) > 0) sb.append(buf, 0, n);
        return sb.toString();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        Uri u = (res == RESULT_OK && data != null) ? data.getData() : null;
        if (req == REQ_SAVE) {
            String text = pendingSave;
            pendingSave = null;
            if (u == null || text == null) return;
            try (OutputStream out = getContentResolver().openOutputStream(u, "wt")) {
                out.write(text.getBytes(StandardCharsets.UTF_8));
                Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "Could not save: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        } else if (req == REQ_OPEN) {
            if (u == null) return;
            try (InputStream in = getContentResolver().openInputStream(u)) {
                String text = readAll(in);
                String name = "file";
                try (Cursor c = getContentResolver().query(u, null, null, null, null)) {
                    if (c != null && c.moveToFirst()) {
                        int i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                        if (i >= 0) name = c.getString(i);
                    }
                } catch (Exception ignored) {
                }
                js("window.onFile&&onFile(" + JSONObject.quote(name) + "," + JSONObject.quote(text) + ")");
            } catch (Exception e) {
                Toast.makeText(this, "Could not read the file", Toast.LENGTH_LONG).show();
            }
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
                            googleResult(null, m);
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
        googleResult(null, String.valueOf(e));
    }

    static boolean isAllowed(String email) {
        try {
            byte[] d = java.security.MessageDigest.getInstance("SHA-256").digest(email.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            for (String a : ALLOWED) if (a.equals(sb.toString())) return true;
        } catch (Exception ignored) {
        }
        return false;
    }

    private void onGoogleCredential(Credential c) {
        if (c instanceof CustomCredential && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(c.getType())) {
            GoogleIdTokenCredential g = GoogleIdTokenCredential.Companion.createFrom(c.getData());
            String email = g.getId().trim().toLowerCase();
            if (!isAllowed(email)) {
                googleResult(null, "This Google account is not allowed to use AQ Plan.");
                return;
            }
            String name = g.getDisplayName() != null ? g.getDisplayName() : email.substring(0, email.indexOf('@'));
            String photo = g.getProfilePictureUri() != null ? g.getProfilePictureUri().toString() : "";
            SharedPreferences.Editor ed = prefs().edit().putString("number", email).putString("photo", photo).putString("account", "google");
            if (prefs().getString("name", "").isEmpty()) ed.putString("name", name);
            ed.apply();
            googleResult(email, null);
            return;
        }
        googleResult(null, "Unexpected sign-in result");
    }

    private void googleResult(String email, String error) {
        try {
            JSONObject o = new JSONObject();
            if (error == null) {
                o.put("ok", true);
                o.put("email", email);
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

    private void checkUpdate() {
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(RELEASES).openConnection();
                c.setRequestProperty("Accept", "application/vnd.github+json");
                c.setRequestProperty("User-Agent", "AQPlan-app");
                c.setConnectTimeout(15000);
                c.setReadTimeout(15000);
                JSONObject rel = new JSONObject(readAll(c.getInputStream()));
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
                    .setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, "AQPlan-update-" + System.currentTimeMillis() + ".apk");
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
        if (!getPackageManager().canRequestPackageInstalls()) {
            installPending = true;
            Toast.makeText(this, "Allow \"Install unknown apps\" for AQ Plan, then come back", Toast.LENGTH_LONG).show();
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
    protected void onResume() {
        super.onResume();
        if (installPending && getPackageManager().canRequestPackageInstalls()) installDownloaded();
        if (web != null) js("window.onResumeApp&&onResumeApp()");
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("window.goBack?goBack():false", v -> {
            if (!"true".equals(v)) moveTaskToBack(true);
        });
    }
}
