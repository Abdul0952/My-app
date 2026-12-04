package com.abdul.videocall;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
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
import org.json.JSONArray;
import org.json.JSONObject;

public class ListenService extends Service {
    static final String CH_LISTEN = "listen";
    static final String CH_CALL = "calls_ring";
    static final String CH_INFO = "calls_info";
    static final String CH_MSG = "qcall_messages";
    static final int ID_LISTEN = 1;
    static final int ID_CALL = 2;
    static final int ID_INFO = 3;
    private volatile boolean running = false;
    private volatile String ringingRoom = null;
    private volatile String ringingName = null;

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel l = new NotificationChannel(CH_LISTEN, "Ready for calls", NotificationManager.IMPORTANCE_MIN);
        l.setShowBadge(false);
        nm.createNotificationChannel(l);
        NotificationChannel c = new NotificationChannel(CH_CALL, "Incoming calls", NotificationManager.IMPORTANCE_HIGH);
        Uri ring = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        c.setSound(ring, new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        c.enableVibration(true);
        c.setVibrationPattern(new long[]{0, 800, 600, 800, 600});
        c.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(c);
        NotificationChannel i = new NotificationChannel(CH_INFO, "Missed calls", NotificationManager.IMPORTANCE_DEFAULT);
        nm.createNotificationChannel(i);
        // Messages: high importance so they drop down from the top of the screen (normal phone sound).
        NotificationChannel m = new NotificationChannel(CH_MSG, "Messages", NotificationManager.IMPORTANCE_HIGH);
        m.enableVibration(true);
        nm.createNotificationChannel(m);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "DECLINE".equals(intent.getAction())) {
            stopRinging();
            String from = intent.getStringExtra("from");
            String room = intent.getStringExtra("room");
            sendBusy(this, from, room);
        }
        PendingIntent open = PendingIntent.getActivity(this, 10, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(this, CH_LISTEN)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(getString(R.string.app_name))
                .setContentText(Util.t(this, "listen_text"))
                .setContentIntent(open)
                .setOngoing(true)
                .build();
        startForeground(ID_LISTEN, n);
        if (!running) {
            running = true;
            new Thread(this::loop).start();
        }
        return START_STICKY;
    }

    static void sendBusy(android.content.Context c, String to, String room) {
        sendBusy(c, to, room, "");
    }

    static void sendBusy(android.content.Context c, String to, String room, String text) {
        if (to == null || to.isEmpty()) return;
        try {
            JSONObject o = new JSONObject();
            o.put("t", "busy");
            o.put("room", room);
            o.put("text", text == null ? "" : text);
            o.put("from", Util.prefs(c).getString("number", ""));
            o.put("name", Util.prefs(c).getString("name", ""));
            Util.send(to, o);
        } catch (Exception ignored) {
        }
    }

    private void stopRinging() {
        getSystemService(NotificationManager.class).cancel(ID_CALL);
        ringingRoom = null;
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
                long since = Util.prefs(this).getLong("since", 0);
                String q = since > 0 ? "?since=" + since : "?since=10m";
                con = (HttpURLConnection) new URL(Util.NTFY + Util.topic(number) + "/json" + q).openConnection();
                con.setConnectTimeout(20000);
                con.setReadTimeout(120000);
                BufferedReader r = new BufferedReader(new InputStreamReader(con.getInputStream(), StandardCharsets.UTF_8));
                String line;
                while (running && (line = r.readLine()) != null) {
                    if (!number.equals(Util.prefs(this).getString("number", ""))) break;
                    handle(number, line);
                }
            } catch (Exception e) {
                sleep(5000);
            } finally {
                if (con != null) con.disconnect();
            }
        }
    }

    private void handle(String myNumber, String line) {
        try {
            JSONObject ev = new JSONObject(line);
            if (!"message".equals(ev.optString("event"))) return;
            long evTime = ev.optLong("time", 0);
            String evId = ev.optString("id");
            SharedPreferences p = Util.prefs(this);
            if (evId.equals(p.getString("lastId", ""))) return;
            p.edit().putLong("since", evTime).putString("lastId", evId).apply();
            long age = System.currentTimeMillis() / 1000 - evTime;
            JSONObject m = new JSONObject(Util.decrypt(myNumber, ev.optString("message", "")));
            String t = m.optString("t");
            // Delivery (✓✓) and read (blue ✓✓) receipts for messages I sent.
            if ("ack".equals(t) || "read".equals(t)) {
                remember(m, t);
                MainActivity.remote("inbox");
                return;
            }
            if ("msg".equals(t)) {
                m.put("time", evTime * 1000);
                ack(myNumber, m);
                remember(m, "msg");
                info(CH_MSG, m.optString("name", Util.t(this, "someone")), m.optString("text"));
                MainActivity.remote("inbox");
                return;
            }
            if ("voice".equals(t)) {
                JSONObject att = ev.optJSONObject("attachment");
                if (att == null) return;
                byte[] audio = Util.decryptBytes(myNumber, download(att.optString("url")));
                java.io.File dir = new java.io.File(getFilesDir(), "voice");
                dir.mkdirs();
                java.io.File f = new java.io.File(dir, "in_" + evId + ".webm");
                java.io.FileOutputStream fo = new java.io.FileOutputStream(f);
                fo.write(audio);
                fo.close();
                m.put("time", evTime * 1000);
                m.put("file", "file://" + f.getAbsolutePath());
                ack(myNumber, m);
                remember(m, "voice");
                info(CH_MSG, m.optString("name", Util.t(this, "someone")), "🎤 Voice message");
                MainActivity.remote("inbox");
                return;
            }
            if (age > 60) return;
            if ("call".equals(t)) {
                remember(m, "in");
                ring(m);
            } else if ("cancel".equals(t)) {
                if (ringingRoom != null && ringingRoom.equals(m.optString("room"))) {
                    String who = ringingName;
                    stopRinging();
                    info(CH_INFO, Util.t(this, "missed"), who);
                    markMissed(m.optString("room"));
                }
                MainActivity.remote("end:" + m.optString("room"));
            } else if ("busy".equals(t)) {
                MainActivity.remote("busy");
                String txt = m.optString("text", "");
                if (!txt.isEmpty()) {
                    m.put("time", evTime * 1000);
                    remember(m, "msg");
                    MainActivity.remote("inbox");
                }
                info(txt.isEmpty() ? CH_INFO : CH_MSG, m.optString("name", Util.t(this, "someone")), txt.isEmpty() ? Util.t(this, "busy") : txt);
            } else if ("ans".equals(t)) {
                MainActivity.remote("ans");
            }
        } catch (Exception ignored) {
        }
    }

    /** Tells the sender that the message arrived on this phone (second tick). */
    private void ack(String myNumber, JSONObject m) {
        try {
            String id = m.optString("id", ""), from = m.optString("from", "");
            if (id.isEmpty() || from.isEmpty()) return;
            JSONObject o = new JSONObject();
            o.put("t", "ack");
            o.put("id", id);
            o.put("from", myNumber);
            Util.send(from, o);
        } catch (Exception ignored) {
        }
    }

    /** Keeps the last calls so the app can show history and add new callers to contacts. */
    private synchronized void remember(JSONObject m, String kind) {
        try {
            SharedPreferences p = Util.prefs(this);
            JSONArray a = new JSONArray(p.getString("inbox", "[]"));
            JSONObject e = new JSONObject();
            e.put("name", m.optString("name"));
            e.put("number", m.optString("from"));
            e.put("video", m.optBoolean("video", true));
            e.put("room", m.optString("room"));
            e.put("kind", kind);
            e.put("text", m.optString("text", ""));
            e.put("time", m.optLong("time", System.currentTimeMillis()));
            e.put("file", m.optString("file", ""));
            e.put("dur", m.optLong("dur", 0));
            e.put("id", m.optString("id", ""));
            a.put(e);
            while (a.length() > 200) a.remove(0);
            p.edit().putString("inbox", a.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    private synchronized void markMissed(String room) {
        try {
            SharedPreferences p = Util.prefs(this);
            JSONArray a = new JSONArray(p.getString("inbox", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject e = a.getJSONObject(i);
                if (room.equals(e.optString("room"))) e.put("kind", "missed");
            }
            p.edit().putString("inbox", a.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    private static byte[] download(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(60000);
        java.io.InputStream in = c.getInputStream();
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        c.disconnect();
        return bo.toByteArray();
    }

    private void info(String channel, String title, String text) {
        PendingIntent open = PendingIntent.getActivity(this, 11, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(this, channel)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(title)
                .setContentText(text == null ? "" : text)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build();
        getSystemService(NotificationManager.class).notify(ID_INFO, n);
    }

    private void ring(JSONObject m) {
        String name = m.optString("name", Util.t(this, "someone"));
        String from = m.optString("from", "");
        String room = m.optString("room", "");
        boolean video = m.optBoolean("video", true);
        ringingRoom = room;
        ringingName = name;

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
                .setContentText(Util.t(this, video ? "video_in" : "audio_in"))
                .setCategory(Notification.CATEGORY_CALL)
                .setFullScreenIntent(full, true)
                .setContentIntent(full)
                .setOngoing(true)
                .setAutoCancel(true)
                .setTimeoutAfter(45000)
                .addAction(new Notification.Action.Builder(ic, Util.t(this, "decline"), decline).build())
                .addAction(new Notification.Action.Builder(ic, Util.t(this, "answer"), answer).build())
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
