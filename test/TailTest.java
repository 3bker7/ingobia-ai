import ai.ingobia.voice.Tail;

/** The words he adds after the request are taken off; the request itself is untouched. */
public final class TailTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        ok("a call with «وقولي لما يرد»", Tail.strip("رن على أمينة وقولي لما يرد").equals("رن على أمينة"));
        ok("the feminine form too", Tail.strip("كلم حسين وقولي لما ترد").equals("كلم حسين"));
        ok("«من التليفون ده»", Tail.strip("كلم سعيد من التليفون ده").equals("كلم سعيد"));
        ok("«من الموبايل ده»", Tail.strip("كلم لولي من الموبايل ده").equals("كلم لولي"));
        ok("«من فضلك»", Tail.strip("افتح يوتيوب من فضلك").equals("افتح يوتيوب"));
        ok("«لو سمحت»", Tail.strip("شغللي الماسنجر لو سمحت").equals("شغللي الماسنجر"));
        ok("two of them in a row", Tail.strip("كلم سارة من التليفون ده لو سمحت").equals("كلم سارة"));
        ok("a sentence with none is untouched", Tail.strip("افتح يوتيوب").equals("افتح يوتيوب"));
        ok("«من» in the middle stays", Tail.strip("ابعت رسالة من البيت").equals("ابعت رسالة من البيت"));
        ok("nothing at all is empty", Tail.strip(null).equals("") && Tail.strip("").equals(""));
        ok("a sentence that is only a tail becomes empty", Tail.strip("لو سمحت").equals(""));

        System.out.println("TailTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
