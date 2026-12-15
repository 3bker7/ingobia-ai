import ai.ingobia.voice.Memory;

/**
 * One place for what it learned, and the newest answer is the only answer.
 *
 * <p>Ahmed, 15 December: when a name or a way through a screen changes, the new one replaces the old - a memory
 * holding two answers will act on the wrong one.
 */
public class MemoryTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) {
        Memory m = new Memory();
        m.put("app", "whatsapp", "واتساب", 100);
        t(m.get("app", "whatsapp").equals("واتساب"), "what it learned is there");
        t(m.size() == 1, "one record for one fact: " + m.size());

        // the fact changes: the new answer replaces the old, it does not sit beside it
        m.correct("app", "whatsapp", "الواتس", 200);
        t(m.get("app", "whatsapp").equals("الواتس"), "the new name is the one it answers with");
        t(m.size() == 1, "and the old one is gone, not kept beside it: " + m.size());

        m.put("person", "محمود", "01000000000", 100);
        m.put("screen", "com.whatsapp:status", "TAP status", 100);
        t(m.size() == 3, "different kinds and keys live together: " + m.size());
        t(m.of("person").size() == 1, "and can be listed by kind");
        t(m.get("person", "سارة").equals(""), "something it never learned is empty, not guessed");

        // what is saved comes back, and a broken line is not trusted
        Memory back = Memory.load(m.save());
        t(back.size() == 3, "what was saved comes back: " + back.size());
        t(back.get("app", "whatsapp").equals("الواتس"), "with the current answer");
        Memory junk = Memory.load("junk\nx\ty\napp\twhatsapp\tواتساب\tnotanumber");
        t(junk.size() == 0, "a malformed line is dropped: " + junk.size());

        // a screen learned again for the same place replaces the old way in
        m.correct("screen", "com.whatsapp:الحالة", "sig-old", 100);
        m.correct("screen", "com.whatsapp:الحالة", "sig-new", 200);
        t(m.get("screen", "com.whatsapp:الحالة").equals("sig-new"), "the newest way into a screen wins");
        t(m.of("screen").size() == 2, "one record per place, not one per learning: " + m.of("screen").size());

        int before = m.size();
        m.put("app", "", "x", 300);
        t(m.size() == before, "a record with no key is not saved");
        System.out.println(bad == 0 ? "MEMORY: PASS" : "MEMORY: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
