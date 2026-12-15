package ai.ingobia.voice;

import java.util.List;

/**
 * The reading layer, and only the reading layer.
 *
 * <p>His rule, 14 December 22:06: the browsing skills are one thing on the phone and on a computer, not two
 * implementations. So everything that decides lives in pure classes - {@link Walker}, {@link Browsing}, {@link Deep},
 * {@link Memory} - and the only thing that changes between a phone and a computer is how a page is read and how a
 * press is delivered. That is this interface.
 *
 * <p>On the phone it is the accessibility tree and a real touch; on a computer it would be the browser's own page
 * object and a real click. The loop above it cannot tell the difference, which is the point.
 */
public interface Hand {

    /** One reading of whatever is in front: what it is, what is on it, and the app it belongs to. */
    final class Seen {
        public final String pkg;
        public final String title;
        public final String text;
        public final String signature;
        public final List<SafetyGate.Node> nodes;
        /** Whether what was read is a page at all. The phone's hand decides it from the package in front; the
         *  computer's hand knows it, because it fetched the page itself. The loop asks this, not the package name,
         *  so one loop serves both without either hand teaching it about the other's world. */
        public final boolean page;

        public Seen(String pkg, String title, String text, String signature, List<SafetyGate.Node> nodes) {
            this(pkg, title, text, signature, nodes, SafetyGate.browserPackage(pkg));
        }

        public Seen(String pkg, String title, String text, String signature, List<SafetyGate.Node> nodes,
                    boolean page) {
            this.pkg = pkg == null ? "" : pkg;
            this.title = title == null ? "" : title;
            this.text = text == null ? "" : text;
            this.signature = signature == null ? "" : signature;
            this.nodes = nodes;
            this.page = page;
        }
    }

    /** Read what is in front, or null when nothing can be read. */
    Seen read();

    /** Press the control with this word. True when the press was delivered. */
    boolean press(String label);

    /** Put text into the field with this word. True when it was delivered. */
    boolean type(String label, String text);

    /**
     * Go back the way a person does: to the page before this one.
     *
     * <p>His decision, 15 December: when a site runs out of links about the subject, the walk goes back to the search
     * results and opens another source - it does not dig deeper into the same site. On the phone that is the back
     * button; on the computer it is the previous address.
     */
    boolean back();

    /**
     * Press the keyboard's Enter where the caret is.
     *
     * <p>Measured on the real assistant page, 14 December 23:24: the composer has no send button at all - the only
     * way to send is Enter. A hand that can only press buttons can type a question and never ask it, which is what
     * the fast mode did. On the phone this is the field's own Enter; on a computer without a browser it is nothing.
     */
    boolean enter();

    /** Wait for the thing in front to settle. */
    void settle(long ms);
}
