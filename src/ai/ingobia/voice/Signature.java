package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The screen signature: our own hash, defined here rather than left as a name, so two implementations
 * cannot disagree. It is built only from structural anchors — the package, the roles of the things on the
 * screen and their labels — never from titles, badges, timestamps, feed content, node order or coordinates,
 * because those change while the screen stays the same screen.
 */
public final class Signature {

    private Signature() { }

    /** FNV-1a over the package and the sorted anchors: stable for the same screen, different when it changes. */
    public static String of(String pkg, List<String> anchors) {
        if (pkg == null) pkg = "";
        List<String> sorted = new ArrayList<String>();
        for (int i = 0; i < anchors.size(); i++) {
            String a = NameSlot.norm(anchors.get(i));
            if (a.length() > 0) sorted.add(a);
        }
        Collections.sort(sorted);
        String seed = pkg.trim() + "|" + join(sorted);
        long h = 0xcbf29ce484222325L;
        for (int i = 0; i < seed.length(); i++) {
            h ^= seed.charAt(i);
            h *= 0x100000001b3L;
        }
        String hex = Long.toHexString(h);
        return "s1-" + hex;
    }

    private static String join(List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append('\u0001');
            sb.append(list.get(i));
        }
        return sb.toString();
    }

    /** The anchors a screen is recognised by: what kind of thing it is, and what it says. */
    public static List<String> anchors(List<AppMap.Node> nodes) {
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < nodes.size(); i++) {
            AppMap.Node n = nodes.get(i);
            out.add(n.kind + ":" + n.label);
        }
        return out;
    }
}
