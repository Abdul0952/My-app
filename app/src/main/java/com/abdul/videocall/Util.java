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
