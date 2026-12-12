package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Where things are in the apps he actually uses, and how much each of those beliefs is worth.
 *
 * <p>The point of a catalogue is that the screen read is the slow part, not the tap: knowing that the send
 * button in WhatsApp is a particular view id turns a search of the whole tree into a direct lookup. The risk is
 * the same fact going stale in silence when an app updates, so nothing here is ever treated as true on its own
 * authority. A hint is a place to look, it carries the version it was confirmed on and when, and a hint that has
 * not been confirmed on the installed version is marked unverified and never acted on without a fresh read.
 *
 * <p>Deliberately small. Six apps whose ids were each confirmed on his phone are worth more than a hundred
 * guessed ones, and a guessed map puts a false picture in front of the algorithm.
 */
public final class AppIds {

    public static final String SEND = "send", TEXT = "text", STATUS = "status", SEARCH = "search",
            BACK = "back", COMPOSER = "composer";

    public static final class Hint {
        public final String role, id;
        public final String version;     // the app version this was confirmed on, "" when never confirmed
        public final long when;          // when it was confirmed, 0 when never
        public final boolean confirmed;

        public Hint(String role, String id, String version, long when, boolean confirmed) {
            this.role = role == null ? "" : role;
            this.id = id == null ? "" : id;
            this.version = version == null ? "" : version;
            this.when = when;
            this.confirmed = confirmed && id.length() > 0 && version.length() > 0;
        }

        /** Usable without a fresh read only if it was confirmed, and on the version installed right now. */
        public boolean usable(String installedVersion) {
            if (!confirmed) return false;
            return version.equals(installedVersion == null ? "" : installedVersion);
        }
    }

    public static final class App {
        public final String pkg, name;
        private final Map<String, Hint> hints = new LinkedHashMap<String, Hint>();

        public App(String pkg, String name) {
            this.pkg = pkg == null ? "" : pkg;
            this.name = name == null ? "" : name;
        }

        public App hint(Hint h) {
            if (h != null) hints.put(h.role, h);
            return this;
        }

        public Hint get(String role) { return hints.get(role); }

        public List<Hint> all() { return new ArrayList<Hint>(hints.values()); }
    }

    private final Map<String, App> apps = new LinkedHashMap<String, App>();

    /** The six he named, with their real package names and nothing invented about their contents. */
    public static AppIds start() {
        AppIds c = new AppIds();
        c.apps.put("com.whatsapp", new App("com.whatsapp", "WhatsApp"));
        c.apps.put("com.facebook.katana", new App("com.facebook.katana", "Facebook"));
        c.apps.put("com.instagram.android", new App("com.instagram.android", "Instagram"));
        c.apps.put("com.facebook.orca", new App("com.facebook.orca", "Messenger"));
        c.apps.put("org.telegram.messenger", new App("org.telegram.messenger", "Telegram"));
        c.apps.put("com.google.android.youtube", new App("com.google.android.youtube", "YouTube"));
        return c;
    }

    public App get(String pkg) { return apps.get(pkg); }

    public List<App> all() { return new ArrayList<App>(apps.values()); }

    public int size() { return apps.size(); }

    /** A view id that may be used without a fresh read, or "" when there is none for this app and version. */
    public String trusted(String pkg, String role, String installedVersion) {
        App a = apps.get(pkg);
        if (a == null) return "";
        Hint h = a.get(role);
        return h != null && h.usable(installedVersion) ? h.id : "";
    }

    /** Every hint for an app, usable or not, so a caller can look for them and verify by reading the screen. */
    public List<Hint> hints(String pkg) {
        App a = apps.get(pkg);
        return a == null ? new ArrayList<Hint>() : a.all();
    }

    /** How many hints are trustworthy for the installed version, and how many are waiting to be confirmed. */
    public int[] trust(String pkg, String installedVersion) {
        int good = 0, waiting = 0;
        App a = apps.get(pkg);
        if (a != null) {
            for (Hint h : a.all()) {
                if (h.usable(installedVersion)) good++;
                else waiting++;
            }
        }
        return new int[]{good, waiting};
    }

    /**
     * Record that an id was seen working on the installed version. This is the only way a hint becomes trusted,
     * and it has to be called with what the screen actually showed, not with what we hoped it would show.
     */
    public void confirm(String pkg, String role, String id, String version, long when) {
        App a = apps.get(pkg);
        if (a == null || id == null || id.length() == 0) return;
        a.hint(new Hint(role, id, version, when, true));
    }

    /** An app update makes every confirmation for that app historical: the ids stay as leads, marked unverified. */
    public void appUpdated(String pkg) {
        App a = apps.get(pkg);
        if (a == null) return;
        List<Hint> old = a.all();
        for (int i = 0; i < old.size(); i++) {
            Hint h = old.get(i);
            a.hint(new Hint(h.role, h.id, h.version, h.when, false));
        }
    }

    /** One line per app for the log: how much of the catalogue is actually usable right now. */
    public String line(String installedVersion) {
        StringBuilder b = new StringBuilder("IDS");
        for (App a : all()) {
            int[] t = trust(a.pkg, installedVersion);
            b.append(' ').append(a.name).append('=').append(t[0]).append('/').append(t[0] + t[1]);
        }
        return b.toString();
    }

    /** Serialise what has been confirmed, so a confirmation survives a restart without becoming a guess. */
    public String save() {
        StringBuilder b = new StringBuilder();
        for (App a : all()) {
            for (Hint h : a.all()) {
                if (!h.confirmed) continue;
                b.append(a.pkg).append('\t').append(h.role).append('\t').append(h.id).append('\t')
                        .append(h.version).append('\t').append(h.when).append('\n');
            }
        }
        return b.toString();
    }

    /** Read back what {@link #save()} wrote. A malformed line is skipped rather than trusted. */
    public static AppIds load(String text) {
        AppIds c = start();
        if (text == null) return c;
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String[] f = lines[i].split("\t", -1);
            if (f.length < 5) continue;
            long when;
            try { when = Long.parseLong(f[4].trim()); } catch (NumberFormatException e) { continue; }
            c.confirm(f[0], f[1], f[2], f[3], when);
        }
        return c;
    }
}
