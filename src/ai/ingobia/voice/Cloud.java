package ai.ingobia.voice;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;

/**
 * One client for the owner's own cloud key: fetch the model list, and send one tiny message.
 * Every call is started by a button he pressed. Nothing here runs on a timer, at startup, or by itself,
 * and nothing is sent when the phone has no network or no key: it says so and the local engine stays.
 */
public final class Cloud {

    public static final class Result {
        public final boolean ok;
        public final String text;
        /** The HTTP code when the server answered, 0 when it did not, -1 when the wait ran out. */
        public final int code;
        public Result(boolean ok, String text) { this(ok, text, 0); }
        public Result(boolean ok, String text, int code) { this.ok = ok; this.text = text; this.code = code; }

        /** True only when the provider itself refused the key, so nothing else may paint the chip red. */
        public boolean rejected() { return !ok && (code == 401 || code == 403); }

        /** True when the wait ran out: the key is not proven bad, so the chip must not say it is. */
        public boolean slow() { return !ok && code == -1; }
    }

    private Cloud() { }

    /** The provider's models, newest answer only. Needs a key and a network, and says so when either is missing. */
    /**
     * One chat call, reported as facts: status, the provider's code, its message when safe, what we sent,
     * and how long it took. Nothing that could contain the key ever goes in this string.
     */
    public static Result diagnose(Context c, Providers.Provider p, String model, String key) {
        if (!Providers.canCall(key)) return new Result(false, "مفيش مفتاح");
        if (!Net.online(c)) return new Result(false, "مفيش نت");
        if (model == null || model.length() == 0) return new Result(false, "مفيش موديل");
        long t0 = System.currentTimeMillis();
        try {
            HttpURLConnection conn = open(p.chatUrl(), "POST", key, false);
            writeText(conn, Providers.chatBody(model, "قل: تمام", p.custom));
            int code = conn.getResponseCode();
            String body = read(code >= 400 ? conn.getErrorStream() : conn.getInputStream());
            long ms = System.currentTimeMillis() - t0;
            String line = "HTTP " + code + " · كود المزود: " + (Providers.errorCode(body).length() == 0 ? "مفيش" : Providers.errorCode(body))
                    + " · " + Providers.shape(model, p.custom) + " · " + ms + " مللي";
            if (code != 200) {
                String safe = Providers.clean(Providers.detailOf(body));
                line = line + (safe.length() > 0 ? " · رسالة المزود: " + safe : "");
            } else {
                line = line + " · رد: " + (Providers.replyText(body).length() > 0 ? "وصل" : "فاضي");
            }
            return new Result(code == 200, line);
        } catch (Throwable t) {
            return new Result(false, "فشل الاتصال · " + t.getClass().getSimpleName() + " · " + (System.currentTimeMillis() - t0) + " مللي");
        }
    }

    public static Result listModels(Context c, Providers.Provider p, String key) {
        if (!Providers.canCall(key)) return new Result(false, "مفيش مفتاح — الزق مفتاح الأول");
        if (!Net.online(c)) return new Result(false, "مفيش نت — دي حاجة محتاجة نت");
        // the key travels in a header, never in the URL: a query string is written into every proxy and
        // server log on the way, and a key that leaks through a log is worse than a missing feature
        String url = p.modelsUrl();
        final boolean geminiHeader = "gemini".equals(p.modelsStyle);
        long t0 = System.currentTimeMillis();
        try {
            HttpURLConnection conn = open(url, "GET", key, geminiHeader, MODELS_TIMEOUT_MS);
            int code = conn.getResponseCode();
            String body = read(code >= 400 ? conn.getErrorStream() : conn.getInputStream());
            Diagnostics.add("cloud", p.id, "models", System.currentTimeMillis() - t0, "http " + code, "");
            if (code != 200) return new Result(false, Providers.errorText(code, body), code);
            List<String> ids = Providers.modelIds(body, p.modelsStyle);
            if (ids.isEmpty()) return new Result(false, "السيرفر مارجّعش قايمة موديلات — اكتب اسم الموديل بإيدك في الخانة");
            return new Result(true, join(ids));
        } catch (java.net.SocketTimeoutException te) {
            Diagnostics.add("cloud", p.id, "models", System.currentTimeMillis() - t0, "timeout", "اتأخر");
            return new Result(false, "اتأخر — عدّى " + (MODELS_TIMEOUT_MS / 1000) + " ثواني", -1);
        } catch (Throwable t) {
            Diagnostics.add("cloud", p.id, "models", System.currentTimeMillis() - t0, "failed", t.getClass().getSimpleName());
            return new Result(false, "مش قادر أوصل — اتأكد من النت");
        }
    }

    /** One tiny message, and the answer or the exact reason it failed. */
    public static Result chat(Context c, Providers.Provider p, String model, String key, String prompt) {
        if (!Providers.canCall(key)) return new Result(false, "مفيش مفتاح — الزق مفتاح الأول");
        if (!Net.online(c)) return new Result(false, "مفيش نت — دي حاجة محتاجة نت");
        if (model == null || model.length() == 0) return new Result(false, "اختار موديل الأول");
        long t0 = System.currentTimeMillis();
        try {
            HttpURLConnection conn = open(p.chatUrl(), "POST", key, false);
            writeText(conn, Providers.chatBody(model, prompt, p.custom));
            int code = conn.getResponseCode();
            String body = read(code >= 400 ? conn.getErrorStream() : conn.getInputStream());
            Diagnostics.add("cloud", p.id, "chat", System.currentTimeMillis() - t0, "http " + code, "");
            if (code != 200) return new Result(false, Providers.errorText(code, body), code);
            String reply = Providers.replyText(body);
            if (reply.length() == 0) return new Result(false, "رد فاضي — جرّب موديل تاني");
            return new Result(true, reply);
        } catch (java.net.SocketTimeoutException te) {
            // the socket itself carries the six second budget, so a slow model cannot hold any path open
            Diagnostics.add("cloud", p.id, model, System.currentTimeMillis() - t0, "timeout", "اتأخر");
            return new Result(false, "اتأخر — عدّى " + (Route.CLOUD_TIMEOUT_MS / 1000) + " ثواني", -1);
        } catch (Throwable t) {
            Diagnostics.add("cloud", p.id, model, System.currentTimeMillis() - t0, "failed", t.getClass().getSimpleName());
            return new Result(false, "مش قادر أوصل — اتأكد من النت");
        }
    }

    /**
     * The one place a request body leaves this app. Text JSON or nothing: there is no path here that can
     * carry audio, an image or a video, and a body that looks like one is refused before the socket opens.
     */
    private static void writeText(HttpURLConnection conn, String body) throws Exception {
        if (!Providers.isTextJson(body)) throw new IllegalArgumentException("الجسم مش نص JSON — مش هيتبعت");
        conn.setRequestProperty("Content-Type", Providers.CONTENT_TYPE);
        conn.setDoOutput(true);
        OutputStream out = conn.getOutputStream();
        try { out.write(body.getBytes("UTF-8")); }
        finally { out.close(); }
    }

    private static HttpURLConnection open(String url, String method, String key, boolean geminiHeader) throws Exception {
        return open(url, method, key, geminiHeader, Route.CLOUD_TIMEOUT_MS);
    }

    /** Listing models is a small request; a congested link deserves a little longer than a chat round trip. */
    public static final int MODELS_TIMEOUT_MS = 8000;

    private static HttpURLConnection open(String url, String method, String key, boolean geminiHeader, int readMs) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod(method);
        // the six second budget is enforced here too, so no path can hang on a socket: the mic path
        // has its own watchdog, but the text box and the key check call Cloud directly
        conn.setConnectTimeout(4000);
        conn.setReadTimeout(readMs);
        conn.setRequestProperty("Accept", "application/json");
        // Gemini's own API reads the key from its own header; every OpenAI-shaped endpoint reads a bearer
        // token. Either way it is a header, and nothing about the key ever becomes part of a URL.
        if (geminiHeader) conn.setRequestProperty("x-goog-api-key", key);
        else conn.setRequestProperty("Authorization", "Bearer " + key);
        return conn;
    }

    private static String read(InputStream in) {
        if (in == null) return "";
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new String(out.toByteArray(), "UTF-8");
        } catch (Throwable t) {
            return "";
        } finally {
            try { in.close(); } catch (Throwable ignored) { }
        }
    }

    private static String join(List<String> ids) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) sb.append('\n');
            sb.append(ids.get(i));
        }
        return sb.toString();
    }
}
