import ai.ingobia.voice.AppMap;
import ai.ingobia.voice.InsideMap;
import ai.ingobia.voice.Sections;

/**
 * The way into a place, from the map and never from a guess.
 *
 * <p>The map is hand-made here on purpose: no phone is involved, and the question is only whether a section's
 * button is found when it is in the map and refused when it is not. The refusal is the important half - a section
 * with no button must come back unknown and be said out loud, not pressed at the nearest word.
 */
public class InsideMapTest {

    static int bad = 0;
    static Sections sec;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) throws Exception {
        sec = Sections.shipped();
        AppMap map = new AppMap();
        AppMap.Screen home = new AppMap.Screen("com.instagram.android", "sig-home", "Instagram");
        home.add(new AppMap.Node("الستوري", "id_story", "button", ""));
        home.add(new AppMap.Node("الرسايل", "id_dm", "button", ""));
        home.add(new AppMap.Node("البحث", "id_search", "button", ""));
        map.add(home);
        AppMap.Screen fb = new AppMap.Screen("com.facebook.katana", "sig-fb", "Facebook");
        fb.add(new AppMap.Node("البوستات", "id_posts", "button", ""));
        map.add(fb);

        InsideMap.Step story = InsideMap.entry(map, "com.instagram.android", "status", sec);
        t(story.known(), "the story button is found in Instagram's map: " + story);
        t("الستوري".equals(story.node), "and it is the button whose own label is the section: " + story.node);
        t(InsideMap.knows(map, "com.instagram.android", "chat", sec), "the chat section is found too");
        t(!InsideMap.knows(map, "com.instagram.android", "comment", sec), "a section with no button is not known");
        t(!InsideMap.knows(map, "com.whatsapp", "status", sec), "an app with no map is not known");
        t(!InsideMap.knows(map, "com.instagram.android", "", sec), "no section, no step");

        // the second step: the person himself (owner review, 17 December: the map is what makes «افتح ستوري عمر»
        // work - the way in is not the whole way)
        AppMap.Screen tray = new AppMap.Screen("com.instagram.android", "sig-tray", "Instagram");
        tray.add(new AppMap.Node("عمر", "id_omar", "button", ""));
        tray.add(new AppMap.Node("عمرو", "id_amr", "button", ""));
        tray.add(new AppMap.Node("نور", "id_noor", "button", ""));
        map.add(tray);
        InsideMap.Step omar = InsideMap.person(map, "com.instagram.android", "status", "عمر", sec);
        t(omar.known(), "the person's own name is found on the screen: " + omar);
        t("عمر".equals(omar.node), "and it is his name, not the one beside it: " + omar.node);
        t(!InsideMap.person(map, "com.instagram.android", "status", "سارة", sec).known(),
                "a name that is not on the screen is not found");
        t(!InsideMap.person(map, "com.instagram.android", "status", "عمران", sec).known(),
                "and a longer word that starts the same is not his name");
        t(!InsideMap.person(map, "com.whatsapp", "status", "عمر", sec).known(),
                "and an app with no map has no second step");
        String path = InsideMap.plan(map, "com.instagram.android", "status", "عمر", sec);
        t(path.indexOf("الستوري") >= 0 && path.indexOf("عمر") >= 0, "the path names both buttons: " + path);
        t(InsideMap.entry(map, null, "status", sec) != null && !InsideMap.entry(map, null, "status", sec).known(),
                "a missing map answers unknown rather than throwing");

        String said = InsideMap.unknown("انستجرام", "كومنت");
        t(said.indexOf("ماعرفش") >= 0 && said.indexOf("أعلّمه") >= 0, "the unknown way is said out loud: " + said);
        t(InsideMap.unknown("", "").length() == 0, "nothing to say when there is no section");

        System.out.println(bad == 0 ? "INSIDEMAP: PASS" : "INSIDEMAP: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
