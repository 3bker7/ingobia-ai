package ai.ingobia.voice;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;

/**
 * The lookup itself: two requests at most, one after the other, never in parallel, and a sentence at the
 * end that carries where the answer came from. It speaks; it never acts, so nothing here goes near a
 * confirmation, a plan or a gate - that is the separation the app keeps between answering and doing.
 */
public final class Search {

    public static final class Result {
        public final boolean ok;
        public final String said;      // what he hears, source included
        public final String backend;   // WIKIMEDIA or TAVILY
        public Result(boolean ok, String said, String backend) {
            this.ok = ok; this.said = said; this.backend = backend;
        }
    }

    private Search() { }

    /** The Tavily key, when he set one. Its own slot, so it is never confused with the cloud key. */
    public static String tavilyKey(Context c) {
        try { return KeyVault.load(c, "tavily_key"); } catch (Throwable t) { return ""; }
    }

    public static boolean saveTavilyKey(Context c, String key) {
        try {
            if (key == null || key.trim().length() == 0) { KeyVault.clear(c, "tavily_key"); return true; }
            return KeyVault.save(c, "tavily_key", key.trim());
        } catch (Throwable t) {
            return false;
        }
    }

    /** One lookup. Blocking: call it from a thread, never from the screen. */
    public static Result lookup(Context c, String question) {
        String q = SearchAsk.query(question);
        if (q.length() == 0) return new Result(false, SearchAsk.NOTHING, "");
        if (!Net.online(c)) return new Result(false, "مفيش نت — البحث محتاج نت", "");
        String key = tavilyKey(c);
        String backend = SearchAsk.backend(key.length() > 0);
        if (SearchAsk.TAVILY.equals(backend)) {
            Result t = tavily(c, q, key);
            if (t.ok) return t;
            // a refused Tavily key falls back to the free backend instead of leaving him without an answer
            Trail.add(c, "Tavily مردّش (" + t.said + ") — هدور على ويكيبيديا");
        }
        return wiki(c, q);
    }

    private static Result wiki(Context c, String q) {
        long t0 = System.currentTimeMillis();
        try {
            String title = SearchAsk.wikiTitle(get(SearchAsk.wikiSearchUrl(q)));
            if (title.length() == 0) {
                SafeLog.add("SEARCH", "WIKIMEDIA", "NOHIT");
                return new Result(false, SearchAsk.NOTHING, SearchAsk.WIKI);
            }
            String text = SearchAsk.wikiText(get(SearchAsk.wikiExtractUrl(title)));
            String said = SearchAsk.wikiSentence(title, text);
            if (said.length() == 0) {
                SafeLog.add("SEARCH", "WIKIMEDIA", "EMPTY");
                return new Result(false, SearchAsk.NOTHING, SearchAsk.WIKI);
            }
            SafeLog.add("SEARCH", "WIKIMEDIA", "OK " + (System.currentTimeMillis() - t0) + "MS");
            return new Result(true, said, SearchAsk.WIKI);
        } catch (Throwable t) {
            SafeLog.add("SEARCH", "WIKIMEDIA", "FAILED " + t.getClass().getSimpleName());
            return new Result(false, "مش قادر أوصل لويكيبيديا — اتأكد من النت", SearchAsk.WIKI);
        }
    }

    private static Result tavily(Context c, String q, String key) {
        long t0 = System.currentTimeMillis();
        try {
            String body = post(SearchAsk.TAVILY_URL, SearchAsk.tavilyBody(q, key));
            List<SearchAsk.Hit> hits = SearchAsk.tavily(body);
            String said = SearchAsk.tavilySentence(hits);
            if (said.length() == 0) {
                SafeLog.add("SEARCH", "TAVILY", "EMPTY");
                return new Result(false, SearchAsk.NOTHING, SearchAsk.TAVILY);
            }
            SafeLog.add("SEARCH", "TAVILY", "OK " + (System.currentTimeMillis() - t0) + "MS");
            return new Result(true, said, SearchAsk.TAVILY);
        } catch (Throwable t) {
            SafeLog.add("SEARCH", "TAVILY", "FAILED " + t.getClass().getSimpleName());
            return new Result(false, "Tavily مردّش — " + t.getClass().getSimpleName(), SearchAsk.TAVILY);
        }
    }

    /** A GET with the app's own user agent, which is what Wikimedia asks for. One at a time. */
    private static String get(String url) throws Exception {
        TurnMark.beginLong("search");                       // up to 13s of waiting: work, not a hang
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(8000);
        conn.setRequestProperty("User-Agent", SearchAsk.UA);
        conn.setRequestProperty("Accept", "application/json");
        try {
            int code = conn.getResponseCode();
            return read(code >= 400 ? conn.getErrorStream() : conn.getInputStream());
        } finally {
            conn.disconnect();
            TurnMark.endLong();
        }
    }

    private static String post(String url, String body) throws Exception {
        TurnMark.beginLong("search-post");
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(8000);
        conn.setRequestProperty("User-Agent", SearchAsk.UA);
        // the same rule as the cloud call: a body that is not text JSON never leaves this app
        if (!textJson(body)) throw new IllegalArgumentException("الجسم مش نص JSON");
        conn.setRequestProperty("Content-Type", CONTENT_TYPE);
        conn.setDoOutput(true);
        OutputStream out = conn.getOutputStream();
        try { out.write(body.getBytes("UTF-8")); } finally { out.close(); }
        try {
            int code = conn.getResponseCode();
            if (code >= 400) throw new IllegalStateException("HTTP " + code);
            return read(conn.getInputStream());
        } finally {
            conn.disconnect();
        }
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
    /** The search sends JSON text and nothing else: a body that looks like media is refused here. */
    static final String CONTENT_TYPE = "application/json";

    static boolean textJson(String body) {
        if (body == null) return false;
        String t = body.trim();
        if (t.length() < 2 || t.charAt(0) != '{' || t.charAt(t.length() - 1) != '}') return false;
        String[] refused = {"data:", "base64", "/9j/", "iVBORw0KGgo", "RIFF", "OggS", "ID3", "#!AMR",
                "multipart", "boundary", "content-disposition", "content-type:", "audio/", "image/",
                "video/", "application/octet-stream"};
        String low = t.toLowerCase(java.util.Locale.ROOT);
        for (int i = 0; i < refused.length; i++) if (low.indexOf(refused[i].toLowerCase(java.util.Locale.ROOT)) >= 0) return false;
        return true;
    }

}
