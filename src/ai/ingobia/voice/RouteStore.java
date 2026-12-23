package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * A recorded route as data: the app, the place, the name he gave it, and the steps in order.
 *
 * <p>The recorder writes this and the walker reads it, so the two must agree on one format and one rule: <b>a step
 * without a recorded screen shape is not a step.</b> It is what the walker checks before every press, and a step
 * without it is a press nobody verified - the thing main's first walking rule exists to stop.
 *
 * <p>The format is a line per thing, because it can be read by eye when something goes wrong on his phone:
 *
 * <pre>
 * route  com.instagram  status  ستوري
 * step   1  القصص   الرئيسية|القصص|الرسائل
 * step   2  عمر     القصص|عمر|سارة
 * </pre>
 */
public final class RouteStore {

    private RouteStore() { }

    /** The route recorded for this app and this place, or null when there is none. */
    public static SectionWalk.Route forSection(List<SectionWalk.Route> routes, String pkg, String section) {
        if (routes == null || pkg == null || section == null) return null;
        for (int i = 0; i < routes.size(); i++) {
            SectionWalk.Route r = routes.get(i);
            if (r != null && pkg.equals(r.pkg) && section.equals(r.section) && valid(r)) return r;
        }
        return null;
    }

    /** A route is usable when it names an app and a place and every step carries the shape it was recorded on. */
    public static boolean valid(SectionWalk.Route r) {
        if (r == null || r.pkg.length() == 0 || r.section.length() == 0) return false;
        if (r.steps.isEmpty()) return false;
        for (int i = 0; i < r.steps.size(); i++) {
            SectionWalk.Step s = r.steps.get(i);
            if (s == null || s.shape.isEmpty() || s.tap.length() == 0) return false;
            // a step recorded in another app voids the route: it would replay somewhere else entirely
            if (s.pkg.length() > 0 && !s.pkg.equals(r.pkg)) return false;
        }
        return true;
    }

    public static String write(List<SectionWalk.Route> routes, String name) {
        StringBuilder out = new StringBuilder();
        if (routes == null) return "";
        for (int i = 0; i < routes.size(); i++) {
            SectionWalk.Route r = routes.get(i);
            if (r == null) continue;
            out.append("route\t").append(r.pkg).append('\t').append(r.section).append('\t')
               .append(name == null ? "" : name).append('\n');
            for (int j = 0; j < r.steps.size(); j++) {
                SectionWalk.Step s = r.steps.get(j);
                out.append("step\t").append(j + 1).append('\t').append(s.tap).append('\t')
                   .append(s.pkg).append('\t');
                for (int k = 0; k < s.shape.size(); k++) {
                    if (k > 0) out.append('|');
                    out.append(s.shape.get(k));
                }
                out.append('\n');
            }
        }
        return out.toString();
    }

    public static List<SectionWalk.Route> parse(String text) {
        List<SectionWalk.Route> out = new ArrayList<SectionWalk.Route>();
        if (text == null) return out;
        String pkg = null, section = null;
        List<SectionWalk.Step> steps = new ArrayList<SectionWalk.Step>();
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.length() == 0) continue;
            String[] f = line.split("\t", -1);
            if ("route".equals(f[0]) && f.length >= 3) {
                if (pkg != null) out.add(new SectionWalk.Route(pkg, section, steps));
                pkg = f[1].trim();
                section = f[2].trim();
                steps = new ArrayList<SectionWalk.Step>();
            } else if ("step".equals(f[0]) && f.length >= 5 && pkg != null) {
                List<String> shape = new ArrayList<String>();
                String[] parts = f[4].split("\\|");
                for (int k = 0; k < parts.length; k++) {
                    String p = parts[k].trim();
                    if (p.length() > 0) shape.add(p);
                }
                steps.add(new SectionWalk.Step(f[2].trim(), shape, f[3].trim()));
            }
        }
        if (pkg != null) out.add(new SectionWalk.Route(pkg, section, steps));
        return out;
    }
}
