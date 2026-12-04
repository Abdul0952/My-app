package com.abdul.videocall;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.json.JSONObject;

public class Util {
    public static final String NTFY = "https://ntfy.sh/";
    public static final String SERVER = "meet.ffmuc.net";
    private static final SecureRandom RND = new SecureRandom();

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("vc", Context.MODE_PRIVATE);
    }

    /** Identity = the Google (Gmail) address in lower case. Old phone-number ids: last 9 digits. */
    public static String norm(String id) {
        if (id != null && id.contains("@")) return id.trim().toLowerCase();
        String d = id == null ? "" : id.replaceAll("[^0-9]", "");
        return d.length() > 9 ? d.substring(d.length() - 9) : d;
    }

    public static String newRoom() {
        String a = "abcdefghijkmnpqrstuvwxyz23456789";
        StringBuilder sb = new StringBuilder("UVC");
        for (int i = 0; i < 24; i++) sb.append(a.charAt(RND.nextInt(a.length())));
        return sb.toString();
    }

    private static byte[] sha(String s) throws Exception {
        return MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
    }

    public static String topic(String code) {
        try {
            byte[] h = sha("uvc3-topic:" + norm(code));
            StringBuilder sb = new StringBuilder("uvc3_");
            for (int i = 0; i < 16; i++) sb.append(String.format("%02x", h[i]));
            return sb.toString();
        } catch (Exception e) {
            return "uvc3_" + norm(code);
        }
    }

    private static SecretKeySpec key(String code) throws Exception {
        return new SecretKeySpec(sha("uvc3-key:" + norm(code)), "AES");
    }

    public static String encrypt(String code, String plain) throws Exception {
        byte[] iv = new byte[12];
        RND.nextBytes(iv);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, key(code), new GCMParameterSpec(128, iv));
        byte[] ct = c.doFinal(plain.getBytes(StandardCharsets.UTF_8));
        byte[] out = new byte[iv.length + ct.length];
        System.arraycopy(iv, 0, out, 0, iv.length);
        System.arraycopy(ct, 0, out, iv.length, ct.length);
        return Base64.encodeToString(out, Base64.NO_WRAP);
    }

    public static String decrypt(String code, String b64) throws Exception {
        byte[] in = Base64.decode(b64, Base64.NO_WRAP);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, key(code), new GCMParameterSpec(128, in, 0, 12));
        return new String(c.doFinal(in, 12, in.length - 12), StandardCharsets.UTF_8);
    }

    public static byte[] encryptBytes(String code, byte[] plain) throws Exception {
        byte[] iv = new byte[12];
        RND.nextBytes(iv);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, key(code), new GCMParameterSpec(128, iv));
        byte[] ct = c.doFinal(plain);
        byte[] out = new byte[iv.length + ct.length];
        System.arraycopy(iv, 0, out, 0, iv.length);
        System.arraycopy(ct, 0, out, iv.length, ct.length);
        return out;
    }

    public static byte[] decryptBytes(String code, byte[] in) throws Exception {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, key(code), new GCMParameterSpec(128, in, 0, 12));
        return c.doFinal(in, 12, in.length - 12);
    }

    /** Sends an encrypted voice message: the audio is an attachment, the details travel in the message text. */
    public static void sendVoice(final String code, final JSONObject meta, final byte[] audio) {
        sendVoice(code, meta, audio, null);
    }

    public static void sendVoice(final String code, final JSONObject meta, final byte[] audio, final Runnable onSent) {
        new Thread(() -> {
            try {
                byte[] body = encryptBytes(code, audio);
                HttpURLConnection con = (HttpURLConnection) new URL(NTFY + topic(code)).openConnection();
                con.setRequestMethod("PUT");
                con.setConnectTimeout(20000);
                con.setReadTimeout(60000);
                con.setDoOutput(true);
                con.setRequestProperty("X-Filename", "voice.bin");
                con.setRequestProperty("X-Message", encrypt(code, meta.toString()));
                con.setFixedLengthStreamingMode(body.length);
                OutputStream os = con.getOutputStream();
                os.write(body);
                os.close();
                int rc = con.getResponseCode();
                con.disconnect();
                if (rc / 100 == 2 && onSent != null) onSent.run();
            } catch (Exception ignored) {
            }
        }).start();
    }

    /** Sends an encrypted message to the phone registered with this number. */
    public static void send(final String code, final JSONObject msg) {
        send(code, msg, null);
    }

    /** onSent runs (on a background thread) once the message server accepted the message. */
    public static void send(final String code, final JSONObject msg, final Runnable onSent) {
        new Thread(() -> {
            try {
                String body = encrypt(code, msg.toString());
                HttpURLConnection con = (HttpURLConnection) new URL(NTFY + topic(code)).openConnection();
                con.setRequestMethod("POST");
                con.setConnectTimeout(15000);
                con.setReadTimeout(15000);
                con.setDoOutput(true);
                con.setRequestProperty("Content-Type", "text/plain; charset=utf-8");
                OutputStream os = con.getOutputStream();
                os.write(body.getBytes(StandardCharsets.UTF_8));
                os.close();
                int rc = con.getResponseCode();
                con.disconnect();
                if (rc / 100 == 2 && onSent != null) onSent.run();
            } catch (Exception ignored) {
            }
        }).start();
    }

    // ---- translations for notifications ----
    private static final Map<String, String[]> T = new HashMap<>();
    static {
        // key -> {en, ar, ur}
        T.put("listen_text", new String[]{"Ready for incoming calls", "جاهز لاستقبال المكالمات", "آنے والی کالوں کے لیے تیار"});
        T.put("video_in", new String[]{"is video calling you", "يتصل بك مكالمة فيديو", "آپ کو ویڈیو کال کر رہا ہے"});
        T.put("audio_in", new String[]{"is calling you", "يتصل بك مكالمة صوتية", "آپ کو آڈیو کال کر رہا ہے"});
        T.put("answer", new String[]{"Answer", "رد", "کال اٹھائیں"});
        T.put("decline", new String[]{"Decline", "رفض", "مسترد کریں"});
        T.put("busy", new String[]{"declined the call", "رفض المكالمة", "نے کال مسترد کر دی"});
        T.put("missed", new String[]{"Missed call", "مكالمة فائتة", "مسڈ کال"});
        T.put("someone", new String[]{"Someone", "شخص", "کوئی"});
        T.put("guest", new String[]{"Guest", "ضيف", "مہمان"});
        T.put("share", new String[]{"Share", "مشاركة", "شیئر کریں"});
        T.put("copied", new String[]{"Copied", "تم النسخ", "کاپی ہو گیا"});
    }

    public static String lang(Context c) {
        return "en";
    }

    public static String t(Context c, String key) {
        String[] v = T.get(key);
        if (v == null) return key;
        String l = lang(c);
        return "en".equals(l) ? v[0] : "ar".equals(l) ? v[1] : v[2];
    }
}
