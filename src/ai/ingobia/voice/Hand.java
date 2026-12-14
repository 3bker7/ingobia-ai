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
        public Seen(String pkg, String title, String text, String signature, List<SafetyGate.Node> nodes) {
            this.pkg = pkg == null ? "" : pkg;
            this.title = title == null ? "" : title;
            this.text = text == null ? "" : text;
            this.signature = signature == null ? "" : signature;
            this.nodes = nodes;
        }
    }

    /** Read what is in front, or null when nothing can be read. */
    Seen read();

    /** Press the control with this word. True when the press was delivered. */
    boolean press(String label);

    /** Put text into the field with this word. True when it was delivered. */
    boolean type(String label, String text);

    /** Wait for the thing in front to settle. */
    void settle(long ms);
}
