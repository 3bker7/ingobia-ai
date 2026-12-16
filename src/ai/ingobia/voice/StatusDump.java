package ai.ingobia.voice;

import android.content.Context;
import android.view.accessibility.AccessibilityNodeInfo;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * What the status screen was made of, written to a file he can send us.
 *
 * <p>Ahmed, 16 December: the flow stopped on WhatsApp's status screen and we could not see why. The ids and labels
 * of that screen are the difference between guessing and matching next time. Labels and view ids only - the text
 * inside a field is never written, because that is his words.
 */
public final class StatusDump {

    public static final String FILE_NAME = "ingobia-wa-screen.txt";

    private StatusDump() {
    }

    /** Writes the tree beside the app's own files, so it travels with the UX log he already can send. */
    public static File save(Context c, AccessibilityNodeInfo root, String step) {
        if (c == null || root == null) return null;
        StringBuilder b = new StringBuilder();
        b.append("# ingobia: what the screen looked like\n");
        b.append("# step: ").append(step == null ? "" : step).append('\n');
        try {
            b.append("# package: ").append(root.getPackageName()).append('\n');
        } catch (Throwable ignored) { }
        walk(root, 0, b, 0);
        File out = new File(c.getFilesDir(), FILE_NAME);
        FileOutputStream o = null;
        try {
            o = new FileOutputStream(out);
            o.write(b.toString().getBytes(StandardCharsets.UTF_8));
            o.flush();
            return out;
        } catch (Throwable t) {
            return null;
        } finally {
            try { if (o != null) o.close(); } catch (Throwable ignored) { }
        }
    }

    private static int walk(AccessibilityNodeInfo n, int depth, StringBuilder b, int guard) {
        if (n == null || guard > 4000) return guard;
        StringBuilder pad = new StringBuilder();
        for (int i = 0; i < depth && i < 24; i++) pad.append("  ");
        b.append(pad);
        try { b.append(n.getClassName() == null ? "?" : n.getClassName()); } catch (Throwable t) { b.append("?"); }
        try {
            String id = n.getViewIdResourceName();
            if (id != null) b.append(" id=").append(id);
        } catch (Throwable ignored) { }
        try {
            CharSequence d = n.getContentDescription();
            if (d != null) b.append(" desc=").append(d);
        } catch (Throwable ignored) { }
        try {
            // only for buttons and labels: a text field's content is his words, and it is never written
            CharSequence t = n.getText();
            boolean editable = false;
            try { editable = (n.getClassName() != null && n.getClassName().toString().contains("EditText")); } catch (Throwable ignored) { }
            if (t != null && !editable) b.append(" text=").append(t);
        } catch (Throwable ignored) { }
        b.append(n.isClickable() ? " [clickable]" : "").append('\n');
        int g = guard + 1;
        for (int i = 0; i < n.getChildCount(); i++) {
            g = walk(n.getChild(i), depth + 1, b, g);
        }
        return g;
    }
}
