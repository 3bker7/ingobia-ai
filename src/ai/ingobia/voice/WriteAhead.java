package ai.ingobia.voice;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A line on disk before an action that cannot be taken back, and a line after it.
 *
 * Android can kill the app between his press and the thing actually happening. Without a record, the next start
 * cannot tell the two cases apart: the message went out and the app died before saying so, or the app died before
 * the message left. So it either says nothing (the command is lost) or he presses again and it goes twice. Both
 * make him look careless in front of other people, and the second one cannot be undone.
 *
 * The rule this keeps: the intent is on disk and flushed BEFORE the action starts, and the outcome is written
 * after it. An action with a start and no outcome is not repeated quietly; it becomes a question, because only he
 * can say whether the thing happened.
 *
 * The format is one tab separated line per event, appended, and the file is synced on every write. A torn last
 * line is ignored, and that is the safe direction: an intent whose line did not survive never reached the disk
 * before the action, so the action never started.
 */
public final class WriteAhead {

    public static final String STARTED = "started";
    public static final String DONE = "done";
    public static final String FAILED = "failed";

    /** One action, from its intent to its outcome. */
    public static final class Record {
        public final String id;
        public final String action;
        public final String detail;
        public final long at;
        public final String state;
        public final String observed;

        Record(String id, String action, String detail, long at, String state, String observed) {
            this.id = id;
            this.action = action;
            this.detail = detail;
            this.at = at;
            this.state = state;
            this.observed = observed == null ? "" : observed;
        }

        public boolean settled() {
            return DONE.equals(state) || FAILED.equals(state);
        }

        @Override public String toString() {
            return action + " " + state + " " + detail;
        }
    }

    private final File file;
    private final Map<String, Record> byId = new LinkedHashMap<String, Record>();
    private final List<String> torn = new ArrayList<String>();

    public WriteAhead(File file) throws IOException {
        this.file = file;
        load();
    }

    private void load() throws IOException {
        if (file == null || !file.isFile()) {
            return;
        }
        byte[] raw = new byte[(int) file.length()];
        FileInputStream in = new FileInputStream(file);
        try {
            int off = 0;
            while (off < raw.length) {
                int n = in.read(raw, off, raw.length - off);
                if (n < 0) {
                    break;
                }
                off += n;
            }
        } finally {
            in.close();
        }
        String all = new String(raw, "UTF-8");
        String[] lines = all.split("\n", -1);
        int count = lines.length;
        // A file that does not end with a newline ends in a record the crash cut in half. It is not read, and that
        // is the safe direction: an intent whose line did not survive was never on disk before the action.
        if (count > 0 && lines[count - 1].length() > 0) {
            torn.add(lines[count - 1]);
            count--;
        }
        for (int i = 0; i < count; i++) {
            String line = lines[i];
            if (line.length() == 0) {
                continue;
            }
            String[] p = line.split("\t", -1);
            if (p.length < 5) {
                torn.add(line);
                continue;
            }
            long at;
            try {
                at = Long.parseLong(p[3]);
            } catch (NumberFormatException e) {
                torn.add(line);
                continue;
            }
            Record before = byId.get(p[0]);
            if (before != null && before.settled()) {
                continue;   // the first outcome is the one that counts; a later line cannot rewrite it
            }
            byId.put(p[0], new Record(p[0], p[2], p[4], at, p[1], p.length > 5 ? p[5] : ""));
        }
    }

    /** How many lines could not be read. Reported, never silently dropped. */
    public int tornLines() {
        return torn.size();
    }

    /** The intent, on disk and synced, before the action is allowed to start. Returns the id of this attempt. */
    public String begin(String id, String action, String detail, long now) throws IOException {
        if (id == null || id.length() == 0) {
            throw new IllegalArgumentException("an action needs an id");
        }
        Record before = byId.get(id);
        if (before != null && before.settled()) {
            throw new IllegalStateException("this action already has an outcome: " + before);
        }
        append(id, STARTED, action, now, detail, "");
        byId.put(id, new Record(id, action, detail, now, STARTED, ""));
        return id;
    }

    /** What was seen afterwards. The first outcome wins, so a repeated call cannot turn a failure into a success. */
    public void finish(String id, boolean ok, String observed, long now) throws IOException {
        Record before = byId.get(id);
        if (before == null) {
            throw new IllegalStateException("no intent on disk for " + id);
        }
        if (before.settled()) {
            return;
        }
        String state = ok ? DONE : FAILED;
        append(id, state, before.action, now, before.detail, observed);
        byId.put(id, new Record(id, before.action, before.detail, now, state, observed));
    }

    /** One record by id, or null. The state it carries is the first outcome that was written for it. */
    public Record record(String id) {
        return byId.get(id);
    }

    /** Actions that started and never said how they ended: the ones the app must ask about, not repeat. */
    public List<Record> unsettled() {
        List<Record> out = new ArrayList<Record>();
        for (Record r : byId.values()) {
            if (!r.settled()) {
                out.add(r);
            }
        }
        return out;
    }

    /**
     * May this action start now, or does it already have an attempt whose end nobody saw?
     *
     * The comparison is on the action and the thing it acts on, not on a fresh id: pressing send twice on the
     * same message must not send it twice because the first attempt has a different id.
     */
    public boolean safeToStart(String action, String detail) {
        for (Record r : byId.values()) {
            if (r.settled()) {
                continue;
            }
            if (eq(r.action, action) && eq(r.detail, detail)) {
                return false;
            }
        }
        return true;
    }

    /** The question to put in front of him when an attempt has no ending. */
    public String ask(Record r) {
        return "عملية «" + r.action + "» بدأت وماعرفتش خلصت ولا لأ. حصلت فعلًا؟";
    }

    private void append(String id, String state, String action, long now, String detail, String observed)
            throws IOException {
        File parent = file.getParentFile();
        if (parent != null && !parent.isDirectory()) {
            parent.mkdirs();
        }
        StringBuilder line = new StringBuilder();
        line.append(escape(id)).append('\t').append(state).append('\t').append(escape(action)).append('\t')
            .append(now).append('\t').append(escape(detail)).append('\t').append(escape(observed)).append('\n');
        FileOutputStream out = new FileOutputStream(file, true);
        try {
            out.write(line.toString().getBytes("UTF-8"));
            out.flush();
            out.getFD().sync();     // the point of the whole class: on disk before the action, not after
        } finally {
            out.close();
        }
    }

    private static boolean eq(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }

    private static String escape(String s) {
        if (s == null) {
            return "";
        }
        return s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
    }

    private static String unescape(String s) {
        return s == null ? "" : s;
    }
}
