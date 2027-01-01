import ai.ingobia.voice.StateAsk;
import ai.ingobia.voice.ShippedPath;
import ai.ingobia.voice.Utilities;
import ai.ingobia.voice.Volume;

/**
 * The volume, in the words he says it with.
 *
 * <p>Owner order, 17 December: «الصوت واطي» and «علي الصوت» act at once, one step per request, and a question
 * about the volume is still answered. The direction is the whole question: a verb says what to do, a wish or a
 * «خلي» makes the state word the target, and a state word on its own is a complaint - «الصوت واطي» raises.
 *
 * <p>The sentences here are the seven held-out rows that were standing on this plus the question forms, so the
 * rule is measured on the words in the corpus and not only on the ones written for it.
 */
public class VolumeTest {

    static int pass = 0, fail = 0;

    static void t(boolean ok, String what) {
        if (ok) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("BAD  " + what); }
    }

    static void id(String said, String want) {
        String got = Volume.id(said);
        t(want.equals(got), "«" + said + "» → " + (got.length() == 0 ? "not a volume request" : got)
                + (want.equals(got) ? "" : " (wanted " + (want.length() == 0 ? "not a volume request" : want) + ")"));
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();

        // ---- a verb says what to do
        id("علي الصوت", Utilities.VOLUME_UP);
        id("ارفع الصوت", Utilities.VOLUME_UP);
        id("زود الصوت", Utilities.VOLUME_UP);
        id("وطي الصوت", Utilities.VOLUME_DOWN);
        id("نزل الصوت", Utilities.VOLUME_DOWN);

        // ---- a state word on its own is a complaint: the opposite of the state is what he wants
        // owner's correction, 19 December: a state word on its own is a statement, answered with the level and the offer
        id("الصوت واطي", "");
        id("الصوت عالي", "");

        // ---- a wish or a «خلي» makes the state word the target
        id("عايز الصوت عالي", Utilities.VOLUME_UP);
        id("خلي الصوت واطي", Utilities.VOLUME_DOWN);
        id("خلاص خلي الصوت واطي", Utilities.VOLUME_DOWN);

        // ---- a question is a question, and it is answered from the phone, never acted on
        id("الصوت كام", "");
        id("الصوت على كام", "");
        id("صوت المكالمة كام", "");
        t(StateAsk.volume("الصوت كام"), "and the state rule still answers «الصوت كام»");
        t(StateAsk.volume("صوت المكالمة كام"), "and «صوت المكالمة كام»");
        t(StateAsk.volume("الصوت واطي"), "and «الصوت واطي» is a statement, answered with the level");
        t(!StateAsk.volume("عايز الصوت عالي"), "and neither is «عايز الصوت عالي»");

        // ---- something that is not about the volume at all is not caught by it
        id("شغل الواتساب", "");
        id("الصورة واطية", "");

        // ---- the sentences, through the shipped path: the same seven rows the corpus stands on
        String[] out = new String[1];
        // the statements («الصوت واطي»، «الصوت عالي») are answered, not acted: they are checked just below
        String[] rows = {"ارفع الصوت", "نزل الصوت", "خلي الصوت واطي",
                "خلاص خلي الصوت واطي", "عايز الصوت عالي", "علي الصوت", "وطي الصوت"};
        int acted = 0;
        StringBuilder missed = new StringBuilder();
        for (int i = 0; i < rows.length; i++) {
            String got = ShippedPath.act(rows[i], true, true, out);
            if ("VOLUME".equals(got)) acted++;
            else missed.append(' ').append('«').append(rows[i]).append("»→").append(got);
        }
        t(acted == rows.length, "every volume sentence acts on the shipped path: " + acted + " of " + rows.length
                + (missed.length() == 0 ? "" : " - not acting:" + missed));
        for (String st : new String[]{"الصوت واطي", "الصوت عالي"}) {
            String got = ShippedPath.act(st, true, true, out);
            t("STATE".equals(got), "«" + st + "» is answered with the level, not acted on: " + got);
        }
        String asked = ShippedPath.act("الصوت كام", true, true, out);
        t(!"VOLUME".equals(asked), "and «الصوت كام» is still answered, not acted on: " + asked);

        // ---- «الرنة» is the ringer, and it is a different stream in the phone from the music
        // (measured 31 December on the 816 foreign sentences: «زود الرنة» and «خفت الرنة» asked a question)
        id("زود الرنة", Utilities.VOLUME_UP);
        id("خفت الرنة", Utilities.VOLUME_DOWN);
        id("وطي الرنة", Utilities.VOLUME_DOWN);
        id("علي النغمة", Utilities.VOLUME_UP);
        id("نزل النغمة", Utilities.VOLUME_DOWN);
        t(Volume.ring("زود الرنة"), "«زود الرنة» names the ringer");
        t(Volume.ring("خفت الرنة"), "«خفت الرنة» names the ringer");
        t(!Volume.ring("زود الصوت"), "«زود الصوت» names the music, not the ringer");
        t(!Volume.ring("الصوت والرنة"), "naming both is read as the music, which is what «الصوت» means alone");
        t(Volume.id("الرنة كام").length() == 0, "and a question about the ringer is still a question");
        // A SENTENCE THAT IS NOT ABOUT THE SOUND IS NOT ABOUT THE RINGER (1 January, mutation M08). The ring test read
        // `has(RING) && !has(THING)`, and flipping that to `||` made every sentence the ringer: «شغل الكشاف»,
        // «ابعت رسالة لمريم», «النهاردة الجو حلو». No number moved, because every assertion above asks about a
        // sentence that already names the sound. Measured: this list is 0 BAD on the code as it is, and under the
        // flip the same sentences answer «the ringer».
        String[] notTheSound = {"شغل الكشاف", "افتح الكاميرا", "ابعت رسالة لمريم", "النهاردة الجو حلو",
                "نبهني ٧ الصبح", "اقفل الواي فاي"};
        for (int i = 0; i < notTheSound.length; i++) {
            t(!Volume.ring(notTheSound[i]), "«" + notTheSound[i] + "» is not the ringer");
        }
        for (String said : new String[]{"زود الرنة", "خفت الرنة"}) {
            String got = ShippedPath.act(said, true, true, out);
            t("VOLUME".equals(got), "«" + said + "» acts on the shipped path: " + got);
        }

        System.out.println("VolumeTest: " + pass + " pass, " + fail + " fail");
        if (fail > 0) System.exit(1);
    }
}
