import ai.ingobia.voice.Dest;
import java.util.ArrayList;
import java.util.List;

/** The four places he asks for inside an app: profile, search, writing (story/post), the chat list, and a person. */
public final class DestPlacesTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static Dest.Cand n(String id, String label, String desc, boolean clickable, int group) {
        return new Dest.Cand(id, label, desc, "", "", clickable, group);
    }

    public static void main(String[] a) {
        // --- the chat list is found by its own names, Arabic and English
        List<Dest.Cand> home = new ArrayList<Dest.Cand>();
        home.add(n("com.x:id/tab_feed", "الرئيسية", "", true, 0));
        home.add(n("com.x:id/tab_chats", "المحادثات", "", true, 1));
        home.add(n("com.x:id/tab_profile", "حسابي", "", true, 2));
        Dest.Pick chat = Dest.find(home, Dest.CHAT);
        ok("the chat tab is found: " + (chat.found() ? chat.node.label : chat.say),
                chat.found() && chat.node.label.equals("المحادثات"));
        ok("and it is not the profile tab", chat.found() && !chat.node.label.equals("حسابي"));

        List<Dest.Cand> english = new ArrayList<Dest.Cand>();
        english.add(n("com.y:id/bottom_chats", "Chats", "", true, 1));
        english.add(n("com.y:id/bottom_me", "Me", "", true, 3));
        ok("an English app's chat tab is found too", Dest.find(english, Dest.CHAT).found());

        // --- writing (story/post) and the chat list are different places
        List<Dest.Cand> writeOnly = new ArrayList<Dest.Cand>();
        writeOnly.add(n("com.z:id/new_post", "بوست", "", true, -1));
        ok("a post button is not the chat list", !Dest.find(writeOnly, Dest.CHAT).found());
        List<Dest.Cand> chatOnly = new ArrayList<Dest.Cand>();
        chatOnly.add(n("com.z:id/chats", "المحادثات", "", true, -1));
        ok("the chat list is not a post button", !Dest.find(chatOnly, Dest.COMPOSE).found());
        List<Dest.Cand> story = new ArrayList<Dest.Cand>();
        story.add(n("com.z:id/add_story", "ستوري", "", true, -1));
        ok("a story button is found as writing", Dest.find(story, Dest.COMPOSE).found());

        // --- a person by the name he said
        List<Dest.Cand> results = new ArrayList<Dest.Cand>();
        results.add(n("com.x:id/row", "محمود سيد", "", true, -1));
        results.add(n("com.x:id/row", "سيد علي", "", true, -1));
        Dest.Pick person = Dest.findNamed(results, "محمود سيد");
        ok("the person he named is found", person.found() && person.node.label.equals("محمود سيد"));
        Dest.Pick wrong = Dest.findNamed(results, "محمد");
        ok("a name that is not on the screen is not guessed: " + wrong.say,
                !wrong.found() && wrong.say.contains("محمد"));
        List<Dest.Cand> two = new ArrayList<Dest.Cand>();
        two.add(n("com.x:id/row", "محمود", "", true, -1));
        two.add(n("com.x:id/row2", "محمود", "", true, -1));
        Dest.Pick tie = Dest.findNamed(two, "محمود");
        ok("two rows with the same name are asked about, never picked", tie.ambiguous && !tie.found());
        List<Dest.Cand> partial = new ArrayList<Dest.Cand>();
        partial.add(n("com.x:id/row", "أحمد محمود سيد", "", true, -1));
        ok("a name inside a longer label counts", Dest.findNamed(partial, "محمود").found());
        List<Dest.Cand> piece = new ArrayList<Dest.Cand>();
        piece.add(n("com.x:id/row", "سيدة", "", true, -1));
        ok("a piece of a word is not the name: «سيد» is not «سيدة»", !Dest.findNamed(piece, "سيد").found());

        System.out.println("DestPlacesTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
