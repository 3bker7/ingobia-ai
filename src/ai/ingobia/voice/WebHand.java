package ai.ingobia.voice;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

/**
 * The computer's hand: a page fetched and read, a link followed by its address.
 *
 * <p>His rule, 14 December 22:06: the browsing skills are one thing on the phone and on a computer. The loop above
 * this class is {@link Loop}, unchanged; only the reading layer differs. On the phone it is the accessibility tree
 * and a real touch ({@link AndroidHand}); here it is a fetched page and a followed link. Same interface, same loop,
 * same brain record.
 *
 * <p>What this is not: a browser with JavaScript. It reads what the server sends. That is enough to measure the loop -
 * which link it chooses, whether the page it opens is the page it meant, what it gathers, and whether the answer is
 * made of sentences that were really there - without an emulator in the way.
 */
public final class WebHand implements Hand {

    private static final String UA = "Mozilla/5.0 (X11; Linux x86_64) Ingobia/1.0";

    private String url;
    private final java.util.List<String> history = new ArrayList<String>();
    private String html = "";
    private String lastTitle = "";

    public WebHand(String startUrl) {
        this.url = startUrl == null ? "" : startUrl;
    }

    /** Start from a search: the search results page becomes the first screen, its results the links to press. */
    public static WebHand search(String engineUrl, String term) {
        WebHand h = new WebHand(engineUrl.replace("{q}", encode(term)));
        h.fetch();
        return h;
    }

    public String url() { return url; }

    @Override
    public Seen read() {
        if (html.length() == 0) fetch();
        List<SafetyGate.Node> nodes = new ArrayList<SafetyGate.Node>();
        for (Link l : links()) {
            SafetyGate.Node n = new SafetyGate.Node();
            n.clickable(url, l.label, l.href);
            n.cls = "a; role=link";
            nodes.add(n);
        }
        return new Seen(SafetyGate.DESKTOP, title(), text(), url, nodes, true);
    }

    @Override
    public boolean press(String label) {
        if (label == null || label.length() == 0) return false;
        Link pick = null;
        List<Link> all = links();
        String want = clean(label);
        for (int i = 0; i < all.size(); i++) {
            if (WordMatch.is(clean(all.get(i).label), want)) { pick = all.get(i); break; }
        }
        if (pick == null) {
            for (int i = 0; i < all.size(); i++) {
                if (WordMatch.has(clean(all.get(i).label), want)) { pick = all.get(i); break; }
            }
        }
        if (pick == null) return false;
        String from = url;
        url = absolute(pick.href);
        if (fetch()) {
            history.add(from);
            return true;
        }
        url = from;
        return false;
    }

    @Override
    public boolean type(String label, String text) {
        // on the computer the search box is the address of a search: no field to fill, a URL to build
        if (text == null || text.length() == 0) return false;
        url = "https://ar.wikipedia.org/w/index.php?search=" + encode(text);
        return fetch();
    }

    @Override
    public boolean back() {
        if (history.isEmpty()) return false;
        url = history.remove(history.size() - 1);
        return fetch();
    }

    @Override
    public boolean enter() {
        // a fetched page has no keyboard: this hand can read and follow, not type into a live composer
        return false;
    }

    @Override
    public void settle(long ms) { }

    // -----------------------------------------------------------------------------------------------

    /**
     * Fetch the page, but never wait on it forever.
     *
     * <p>His rule, 15 December: a page that does not come back must become a named dead end, not a standing screen.
     * The connect and read timeouts alone were not enough - a server that sends one byte every nineteen seconds stays
     * inside them - so the fetch itself is held to {@link Limits#PAGE_MS} from outside: past that the connection is
     * dropped and the page counts as not arrived. Measured 15 December: the Youm7 fetch stood for over four minutes.
     */
    private boolean fetch() {
        if (url.length() == 0) return false;
        final String target = url;
        final String[] got = new String[2];             // html, title
        final boolean[] ok = new boolean[1];
        final HttpURLConnection[] conn = new HttpURLConnection[1];
        Thread worker = new Thread(new Runnable() {
            public void run() {
                try {
                    TurnMark.beginLong("page");             // a page that takes 25 seconds is work, not a hang
                    HttpURLConnection c = (HttpURLConnection) new URL(target).openConnection();
                    conn[0] = c;
                    c.setRequestProperty("User-Agent", UA);
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(20000);
                    c.setInstanceFollowRedirects(true);
                    int code = c.getResponseCode();
                    InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
                    String body = in == null ? "" : read(in);
                    got[0] = body;
                    got[1] = pick(body, "<title[^>]*>(.*?)</title>");
                    ok[0] = code < 400 && body.length() > 0;
                } catch (Throwable t) {
                    got[0] = null;
                } finally {
                    TurnMark.endLong();
                }
            }
        });
        worker.setDaemon(true);
        worker.start();
        try {
            worker.join(Limits.PAGE_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (worker.isAlive()) {
            if (conn[0] != null) { try { conn[0].disconnect(); } catch (Throwable ignored) { } }
            html = "";
            lastTitle = "";
            return false;
        }
        html = got[0] == null ? "" : got[0];
        lastTitle = got[1] == null ? "" : got[1];
        return ok[0];
    }

    /** No page is allowed to be bigger than this: a stream with no end is the same hang as a server with no answer. */
    static final int MAX_BYTES = 4 * 1024 * 1024;

    private static String read(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            if (out.size() >= MAX_BYTES) break;
        }
        return new String(out.toByteArray(), "UTF-8");
    }

    String title() {
        String t = lastTitle;
        int bar = t.indexOf(" - ");
        return bar > 3 ? t.substring(0, bar).trim() : t.trim();
    }

    /** The page as a person reads it: no scripts, no styles, no markup, one space where a tag was. */
    String text() {
        String s = html;
        s = s.replaceAll("(?is)<script.*?</script>", " ");
        s = s.replaceAll("(?is)<style.*?</style>", " ");
        s = s.replaceAll("(?is)<!--.*?-->", " ");
        // the navigation boxes and the infobox are not the page's writing, and leaving them in is what made the first
        // computer answer a title and a row of spaces. But not every table: httpbin's form IS a table, and stripping
        // all of them turned a real form into «الشاشة فاضية» (measured 15 December). So only the boxes go.
        s = s.replaceAll("(?is)<table[^>]*class=\"[^\"]*(navbox|infobox|vertical-navbox|metadata|sidebar)[^\"]*\".*?</table>", " ");
        s = s.replaceAll("(?is)<sup.*?</sup>", " ");
        s = s.replaceAll("(?s)<[^>]+>", " ");
        s = s.replace("&nbsp;", " ").replace("&amp;", "&").replace("&quot;", "\"")
                .replace("&lt;", "<").replace("&gt;", ">").replace("&#39;", "'");
        s = s.replaceAll("[ \\t\\x0B\\f\\r]+", " ").replaceAll("( ?\\n ?)+", "\n");
        s = s.replaceAll(" {2,}", " ");
        return s.trim();
    }

    static final class Link {
        final String label;
        final String href;
        Link(String label, String href) {
            this.label = label == null ? "" : label.trim();
            this.href = href == null ? "" : href;
        }
    }

    /** The links on the page, each with the words a person would read on it. */
    List<Link> links() {
        List<Link> out = new ArrayList<Link>();
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(?is)<a\\s[^>]*href\\s*=\\s*[\"']([^\"']+)[\"'][^>]*>(.*?)</a>").matcher(html);
        while (m.find() && out.size() < 500) {
            String href = m.group(1);
            String label = m.group(2).replaceAll("(?s)<[^>]+>", " ").replace("&nbsp;", " ").trim();
            label = label.replaceAll("\\s+", " ");
            // «الصفحة الحالية, أخبار» is what a screen reader adds to the link you are already on: the words that
            // matter are the ones after the comma, and pressing the whole thing pressed nothing (15 December)
            if (label.startsWith("الصفحة الحالية")) {
                int comma = label.indexOf(',');
                if (comma < 0) comma = label.indexOf('،');
                if (comma > 0) label = label.substring(comma + 1).trim();
            }
            if (label.length() == 0 || label.length() > 80) continue;
            if (href.startsWith("#") || href.startsWith("javascript:")) continue;
            // the address says what the link is even when its words do not: a link to «بوابة:تعلم الآلة» can be
            // labelled «تعلم الآلة» and look exactly like an article. A shelf is not a page about the subject, so it
            // is not offered as a way forward. (Measured 14 December: the walk's last two hops were a portal and a
            // category while its path read like five articles.)
            if (shelfHref(href)) continue;
            out.add(new Link(label, href));
        }
        return out;
    }

    /** Whether an address is a Wikipedia shelf: a portal, a category, a special page, a talk page. */
    static boolean shelfHref(String href) {
        if (href == null || href.length() == 0) return false;
        String h = decode(href);
        int wiki = h.indexOf("/wiki/");
        if (wiki >= 0) h = h.substring(wiki + 6);
        else if (h.indexOf("title=") >= 0) h = h.substring(h.indexOf("title=") + 6);
        h = h.replace('_', ' ').trim();
        String[] shelves = {"بوابة:", "تصنيف:", "خاص:", "ملحق:", "نقاش:", "مستخدم:", "قالب:", "ويكيبيديا:",
                "Portal:", "Category:", "Special:", "Talk:", "Wikipedia:", "Template:"};
        for (int i = 0; i < shelves.length; i++) {
            if (h.toLowerCase(java.util.Locale.ROOT).startsWith(shelves[i].toLowerCase(java.util.Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    /** The words as a person reads them: no invisible marks, no runs of spaces. Two labels that look the same must
     *  compare the same, or the loop decides on one string and presses with another. */
    static String clean(String s) {
        if (s == null) return "";
        return s.replaceAll("[\u200e\u200f\u061c\u202a-\u202e]", "").replaceAll("\\s+", " ").trim();
    }

    private String absolute(String href) {
        try {
            String full = new URL(new URL(url), href).toString();
            return encodeNonAscii(full);
        } catch (Throwable t) {
            return encodeNonAscii(href);
        }
    }

    /**
     * Percent-encode everything outside ASCII in an address.
     *
     * <p>An Arabic site writes its links as «/Section/أخبار-الرياضة/298/1», and Java's URL refuses to open that:
     * the press on Youm7 was reported as «الدوسة مامشيتش» while the truth was that the address was never valid
     * (measured 15 December). The address is what it is; the way to fetch it is encoded.
     */
    static String encodeNonAscii(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 0x80) {
                sb.append(c);
            } else {
                byte[] bytes = String.valueOf(c).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                for (int b = 0; b < bytes.length; b++) {
                    sb.append('%').append(String.format("%02X", bytes[b]));
                }
            }
        }
        return sb.toString();
    }

    private static String pick(String s, String re) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(re).matcher(s);
        return m.find() ? m.group(1).replaceAll("(?s)<[^>]+>", " ").trim() : "";
    }

    static String encode(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (Exception e) {
            return s;
        }
    }

    static String decode(String s) {
        try {
            return URLDecoder.decode(s, "UTF-8");
        } catch (Exception e) {
            return s;
        }
    }
}
