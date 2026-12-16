package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * A skill sheet: a routine he taught by doing it once, written as data outside the code and read when it runs.
 *
 * <p>Ahmed, 16 December: the engine stays fixed and the sheets are data, so teaching a new routine never needs a new
 * build. A sheet that is wrong or incomplete is a sheet the engine <em>says</em> is wrong - it never throws and never
 * guesses at what was meant.
 *
 * <p>The shape, one field per line, tab separated (see docs/ROUTINE-PLAN.md):
 * <pre>
 * skill  رفع فاتورة
 * app    com.example.portal
 * step   1  TAP    دخول        viewId:btnLogin   x:540  y:1200  wait:1500
 * step   2  TYPE   خانة السر    viewId:edPass     secret        wait:400
 * step   3  READ   رقم الفاتورة  viewId:tvNo       var:number    wait:300
 * success  نص:تم الحفظ بنجاح
 * onmiss   ASK
 * </pre>
 */
public final class Sheet {

    /** One step of the routine: what it does, what it acts on, and how long to wait after it. */
    public static final class Step {
        public final int n;
        public final String kind;       // TAP, TYPE, READ, WAIT, CHECK
        public final String label;      // the words on the screen, exactly as they were
        public final String viewId;     // the identity that survives a move
        public final String var;        // what a READ fills, or what a TYPE writes
        public final boolean secret;    // never written, never stored: the run stops here and waits for him
        public final long waitMs;       // how long the routine waited here when he did it
        public final int x, y;          // the last resort, and only as a hint

        Step(int n, String kind, String label, String viewId, String var, boolean secret, long waitMs, int x, int y) {
            this.n = n; this.kind = kind; this.label = label; this.viewId = viewId; this.var = var;
            this.secret = secret; this.waitMs = waitMs; this.x = x; this.y = y;
        }

        public String toString() {
            return n + " " + kind + " «" + label + "»" + (secret ? " (سر)" : "");
        }
    }

    /** A sheet, or the reason it could not be read. */
    public static final class Read {
        public final String name;
        public final String app;
        public final List<Step> steps;
        public final String success;    // what proves it worked, in his words
        public final String onMiss;     // ASK when the screen is not what was recorded
        public final String why;        // "" when the sheet is whole

        Read(String name, String app, List<Step> steps, String success, String onMiss, String why) {
            this.name = name; this.app = app; this.steps = steps;
            this.success = success; this.onMiss = onMiss; this.why = why;
        }

        public boolean ok() { return why.length() == 0; }
    }

    /** The most steps one sheet may carry: a routine longer than this is a program, not a routine. */
    public static final int MAX_STEPS = 200;

    private Sheet() { }

    /** Read a sheet. A sheet that cannot be run comes back with the reason, never with an exception. */
    public static Read parse(String text) {
        List<Step> steps = new ArrayList<Step>();
        String name = "", app = "", success = "", onMiss = "ASK", why = "";
        if (text == null || text.trim().length() == 0) {
            return new Read("", "", steps, "", onMiss, "الورقة فاضية");
        }
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String raw = lines[i];
            if (raw.trim().length() == 0 || raw.trim().startsWith("#")) continue;
            String[] f = raw.split("\t");
            String kind = f[0].trim();
            if ("skill".equals(kind)) { if (f.length > 1) name = f[1].trim(); continue; }
            if ("app".equals(kind)) { if (f.length > 1) app = f[1].trim(); continue; }
            if ("success".equals(kind)) { if (f.length > 1) success = f[1].trim(); continue; }
            if ("onmiss".equals(kind)) { if (f.length > 1) onMiss = f[1].trim(); continue; }
            if (!"step".equals(kind)) {
                if (why.length() == 0) why = "سطر مش معروف في الورقة: «" + kind + "»";
                continue;
            }
            if (f.length < 4) {
                if (why.length() == 0) why = "خطوة ناقصة في الورقة (سطر " + (i + 1) + ")";
                continue;
            }
            int n;
            try { n = Integer.parseInt(f[1].trim()); }
            catch (Exception e) { if (why.length() == 0) why = "رقم الخطوة مش رقم (سطر " + (i + 1) + ")"; continue; }
            String what = f[2].trim().toUpperCase();
            if (!"TAP".equals(what) && !"TYPE".equals(what) && !"READ".equals(what)
                    && !"WAIT".equals(what) && !"CHECK".equals(what)) {
                if (why.length() == 0) why = "نوع خطوة مش معروف: «" + what + "»";
                continue;
            }
            String label = f[3].trim();
            String viewId = "", var = "";
            boolean secret = false;
            long wait = 0;
            int x = -1, y = -1;
            for (int j = 4; j < f.length; j++) {
                String cell = f[j].trim();
                if (cell.startsWith("viewId:")) viewId = cell.substring(7);
                else if (cell.startsWith("var:")) var = cell.substring(4);
                else if ("secret".equals(cell)) secret = true;
                else if (cell.startsWith("wait:")) { try { wait = Long.parseLong(cell.substring(5)); } catch (Exception e) { wait = 0; } }
                else if (cell.startsWith("x:")) { try { x = Integer.parseInt(cell.substring(2)); } catch (Exception e) { x = -1; } }
                else if (cell.startsWith("y:")) { try { y = Integer.parseInt(cell.substring(2)); } catch (Exception e) { y = -1; } }
            }
            // a step with nothing to find it by cannot be replayed: the words on the screen or the view's own id
            if (label.length() == 0 && viewId.length() == 0) {
                if (why.length() == 0) why = "خطوة " + n + " مفيهاش لا اسم ولا معرّف";
                continue;
            }
            steps.add(new Step(n, what, label, viewId, var, secret, wait, x, y));
            if (steps.size() > MAX_STEPS) { why = "الورقة طويلة أكتر من " + MAX_STEPS + " خطوة"; break; }
        }
        if (why.length() == 0 && name.length() == 0) why = "الورقة من غير اسم";
        if (why.length() == 0 && steps.isEmpty()) why = "الورقة مفيهاش خطوات";
        if (why.length() == 0 && success.length() == 0) why = "الورقة مفيهاش علامة نجاح — مش هعرف أعرف إنها نجحت";
        return new Read(name, app, steps, success, onMiss, why);
    }
}
