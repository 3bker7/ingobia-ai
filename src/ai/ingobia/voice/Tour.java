package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The pages the agent actually went to, with the proof for each one.
 *
 * <p>«It visited five pages» is the easiest claim in this whole app to fake, and the easiest to believe by
 * accident: an agent that presses a link, sees the screen redraw because a banner loaded, and writes down that it
 * moved on. So a page is counted only when the proof says the screen is a <b>different page</b> - not merely a
 * different screen.
 *
 * <p>Two conditions, both required: the fingerprint changed (something happened at all) and the page's own title
 * changed (it is a different page, not the same page with a banner on it). A fingerprint change with the same
 * title is the banner case, and it does not add a page.
 *
 * <p>The tour keeps the order it happened in and refuses to count the same title twice in a row, because two
 * consecutive entries with one title is one page visited twice, not two pages.
 */
public final class Tour {

    /** One page the agent says it read. */
    public static final class Page {
        public final String title;
        public final String fingerprint;
        /** The claim it made from this page, empty until the mind says something. */
        public String claim = "";
        /** Where in the page that claim came from: a phrase that must appear in the page's text. */
        public String source = "";

        Page(String title, String fingerprint) {
            this.title = title == null ? "" : title.trim();
            this.fingerprint = fingerprint == null ? "" : fingerprint;
        }
    }

    private final List<Page> pages = new ArrayList<Page>();
    private String lastTitle = "";
    private String lastFingerprint = "";
    /** Why the last step did not add a page, in his words. Empty when it did. */
    private String lastWhy = "";

    public List<Page> pages() { return pages; }
    public int count() { return pages.size(); }
    public String lastWhy() { return lastWhy; }

    /**
     * A step that claims to have arrived at a page.
     *
     * @return true only when the screen is provably a different page
     */
    public boolean arrived(String title, String fingerprint) {
        String t = title == null ? "" : title.trim();
        String f = fingerprint == null ? "" : fingerprint;
        lastWhy = "";
        if (f.length() == 0 || t.length() == 0) {
            lastWhy = "مش عارف أنا في صفحة إيه — مش هحسبها صفحة";
            return false;
        }
        if (pages.isEmpty()) {
            pages.add(new Page(t, f));
            lastTitle = t;
            lastFingerprint = f;
            return true;
        }
        if (t.equals(lastTitle)) {
            // the same page again: a redraw, a scroll, a banner. Not a new page, and saying it is would be the
            // fake tour this class exists to prevent.
            lastWhy = "لسه في نفس الصفحة — مش هعدّها صفحة جديدة";
            lastFingerprint = f;
            return false;
        }
        if (f.equals(lastFingerprint)) {
            lastWhy = "الشاشة ماتغيرتش — يمكن العنوان اتغير بس الصفحة هي هي";
            return false;
        }
        pages.add(new Page(t, f));
        lastTitle = t;
        lastFingerprint = f;
        return true;
    }

    /**
     * The claim the mind made from the current page, with the phrase it came from.
     *
     * <p>A claim with no source is not accepted: the whole difference between «it read the page» and «it said
     * something plausible» is that the second cannot be checked. The source has to be a phrase that actually
     * appears in the page's text, so a claim that came from nowhere is refused here rather than believed later.
     */
    public boolean claim(String said, String from, String pageText) {
        if (pages.isEmpty()) return false;
        if (said == null || said.trim().length() == 0) return false;
        if (from == null || from.trim().length() == 0) return false;
        String text = pageText == null ? "" : pageText;
        if (!text.contains(from.trim())) return false;      // the source is not in the page it says it read
        Page p = pages.get(pages.size() - 1);
        p.claim = said.trim();
        p.source = from.trim();
        return true;
    }

    /** What the tour says it did, in his words, with the count it can actually prove. */
    public String said() {
        if (pages.isEmpty()) return "لسه مفتحتش ولا صفحة";
        StringBuilder sb = new StringBuilder();
        sb.append(pages.size() == 1 ? "صفحة واحدة" : Records.arabic(pages.size()) + " صفحات");
        for (int i = 0; i < pages.size(); i++) {
            Page p = pages.get(i);
            sb.append("\n").append(i + 1).append(") ").append(p.title);
            if (p.claim.length() > 0) sb.append(" — ").append(p.claim);
        }
        return sb.toString();
    }

    /** The pages that carry a claim with a source: the only ones that count as understood. */
    public int understood() {
        int n = 0;
        for (int i = 0; i < pages.size(); i++) {
            Page p = pages.get(i);
            if (p.claim.length() > 0 && p.source.length() > 0) n++;
        }
        return n;
    }
}
