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
