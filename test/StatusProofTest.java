import ai.ingobia.voice.StatusProof;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** A posted status leaves a mark; the composer closing is not a mark. */
public class StatusProofTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static List<String> labels(String... s) {
        return new ArrayList<String>(Arrays.asList(s));
    }

    public static void main(String[] a) {
        ok("a just-now stamp proves it", StatusProof.prove(labels("حالتي", "الآن")) == StatusProof.VERIFIED);
        ok("and in English too", StatusProof.prove(labels("My status", "Just now")) == StatusProof.VERIFIED);
        ok("moments ago counts", StatusProof.prove(labels("منذ لحظات")) == StatusProof.VERIFIED);
        ok("a minute ago counts", StatusProof.prove(labels("منذ دقيقة")) == StatusProof.VERIFIED);
        ok("a screen with no mark is not a success",
                StatusProof.prove(labels("المحادثات", "الحالات", "الإعدادات")) == StatusProof.ABSENT);
        ok("an empty screen is not a success", StatusProof.prove(labels()) == StatusProof.ABSENT);
        ok("an unreadable screen is unknown, not a failure and not a success",
                StatusProof.prove(null) == StatusProof.UNREADABLE);
        ok("only the verified answer is a success", StatusProof.isSuccess(StatusProof.VERIFIED)
                && !StatusProof.isSuccess(StatusProof.ABSENT) && !StatusProof.isSuccess(StatusProof.UNREADABLE));
        ok("the unknown answer says it does not know",
                StatusProof.said(StatusProof.UNREADABLE).indexOf("مش متأكد") >= 0);
        ok("the absent answer does not claim success",
                StatusProof.said(StatusProof.ABSENT).indexOf("مشفتش") >= 0);
        ok("the codes are distinct", !StatusProof.code(StatusProof.VERIFIED).equals(StatusProof.code(StatusProof.ABSENT))
                && !StatusProof.code(StatusProof.ABSENT).equals(StatusProof.code(StatusProof.UNREADABLE)));
        ok("the status text is not proof", StatusProof.prove(labels("صلي على النبي")) == StatusProof.ABSENT);

        System.out.println("StatusProofTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
