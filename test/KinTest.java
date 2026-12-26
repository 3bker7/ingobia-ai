import ai.ingobia.voice.Kin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * «كلم خالتي» when his contacts say «خالتي هدى» (main, 26 December).
 *
 * <p>His contacts are written the way he saved them and he says the word for the person. Measured on a book made
 * here, because this is a rule about names and the mirror has no contacts at all: the score is pure, so the book is
 * a list of names and the answer is a number.
 *
 * <p>Three things are checked and nothing else: the word finds the contact that carries it, two people means a
 * question that names them, and a name that is nobody is not a match. A word the app does not know as kinship is
 * left to the name rules it already had.
 */
public final class KinTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; System.out.println("OK   " + what); return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        // 1. the word finds the contact that carries it
        ok("«خالتي» finds the contact saved as «خالتي هدى»",
                Kin.matches("خالتي هدى", "خالتي"));
        ok("«خالة» finds «خالتي هدى» too: one person, two forms",
                Kin.matches("خالتي هدى", "خالة"));
        ok("«عمي» finds «عم سامي»", Kin.matches("عم سامي", "عمي"));
        ok("«بنتي» finds «بنتي نور»", Kin.matches("بنتي نور", "بنتي"));
        ok("«ستي» finds «ستي فاطمة»", Kin.matches("ستي فاطمة", "ستي"));

        // 2. the person is not the relation: an uncle is not an aunt
        ok("«خالي» does not match «خالتي هدى»",
                !Kin.matches("خالتي هدى", "خالي"));
        ok("«عمتي» does not match «عم سامي»",
                !Kin.matches("عم سامي", "عمتي"));
        ok("«جدي» does not match «ستي فاطمة»",
                !Kin.matches("ستي فاطمة", "جدي"));

        // 3. a name that is nobody is not a match, and a plain name keeps the rules it had
        ok("«المطر» is not a kinship word", Kin.root("المطر").length() == 0);
        ok("a plain name is not a kinship word", Kin.root("طارق").length() == 0);
        ok("«طارق» still matches the contact saved as «طارق»",
                Kin.matches("طارق", "طارق") == false);

        // 4. the question names what it found, three at most, and ends on one word
        List<String> three = new ArrayList<String>(Arrays.asList("هدى", "منى", "سعاد"));
        ok("three aunts are named and the question ends on «مين؟»",
                Kin.ask("كلم خالتي", three).equals("عندك تلاتة باسم خالتي: هدى، منى، سعاد. مين؟"));
        List<String> two = new ArrayList<String>(Arrays.asList("هدى", "منى"));
        ok("two are named with «اتنين»", Kin.ask("كلم خالتي", two).equals("عندك اتنين باسم خالتي: هدى، منى. مين؟"));
        List<String> one = new ArrayList<String>(Arrays.asList("هدى"));
        ok("one is named with «واحد»", Kin.ask("كلم خالتي", one).equals("عندك واحد باسم خالتي: هدى. مين؟"));
        List<String> many = new ArrayList<String>(Arrays.asList("هدى", "منى", "سعاد", "نوال"));
        ok("more than three does not read a list",
                Kin.ask("كلم خالتي", many).equals("عندك أكتر من تلاتة باسم خالتي — قولي اسمها"));
        ok("no names means no question", Kin.ask("كلم خالتي", new ArrayList<String>()).length() == 0);

        System.out.println("KinTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
