import ai.ingobia.voice.Roles;
import ai.ingobia.voice.ShippedPath;

/**
 * A role is not a name.
 *
 * <p>Owner's seventh set, U22 (19 December): «كلم الدكتور» went into a call. A role describes a man he has in mind and has not
 * named, so the app asks «أنهي دكتور؟».
 */
public final class RoleTest {

    static int pass = 0, fail = 0;

    static void ok(boolean c, String what) {
        if (c) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        ok(Roles.of("الدكتور").length() > 0, "«الدكتور» is a role");
        ok(Roles.of("البواب").length() > 0, "«البواب» is a role");
        ok(Roles.of("ماما").length() == 0, "«ماما» is a name, not a role");
        ok(Roles.of("محمود").length() == 0, "«محمود» is a name");

        String[] out = new String[1];
        // THE RULE CHANGED ON 23 DECEMBER, AND THE OLD INTENT IS KEPT IN A NEW PLACE (main's decision, from the set
        // nobody here wrote). «كلم الدكتور» used to ask «أنهي دكتور؟» without looking. It now goes to the address book:
        // one match comes back as the call confirmation with the name in it, several as the choose screen, none as
        // «مش لاقي حد اسمه كذا» plus the question he can answer. The 19 December decision - a role must never ring
        // whoever the app finds first - is kept by the confirmation screen that stands between a match and the ring,
        // for every call. So this assertion is not deleted, it is turned around: the sentence is no longer refused.
        ok("PHONE".equals(ShippedPath.act("كلم الدكتور", true, true, out)),
                "«كلم الدكتور» goes to the address book, which confirms before it rings");
        ok(ShippedPath.detail("كلم الدكتور").indexOf("contact") >= 0, "and the detail says the phone looks him up");
        ok(ai.ingobia.voice.Roles.notFound("الدكتور").indexOf("بتنده عليه إيه") >= 0,
                "when nobody matches, the app asks what he calls him");
        ok("CALL".equals(ShippedPath.act("كلم محمود", true, true, out)), "«كلم محمود» is still a call");

        // bedtime is an hour he has in mind, not eleven at night (U49)
        ok("ASK".equals(ShippedPath.act("فكرني قبل ما أنام أشحن التليفون", true, true, out)), "bedtime is asked, not assumed");
        ok(ShippedPath.detail("فكرني قبل ما أنام أشحن التليفون").indexOf("الساعة كام") >= 0, "and the question asks for the hour");

        // closing a program: the home screen and the truth, not a refusal (owner's decision, 20 December, U37)
        ok("HOME".equals(ShippedPath.act("اقفل واتساب", true, true, out)), "«اقفل واتساب» takes him home, not a refusal");
        ok(ShippedPath.detail("اقفل واتساب").indexOf("لسه مفتوح") >= 0, "and the line says the program is still open");
        ok("LOCK".equals(ShippedPath.act("قفل الشاشة", true, true, out)), "«قفل الشاشة» is still the lock");

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
