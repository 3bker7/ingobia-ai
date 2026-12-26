import ai.ingobia.voice.Line;

/**
 * The one line after a command: heard, understood, did - and no more than one breath.
 *
 * <p>main, 26 December: «شاشة تقول له بعد كل أمر: سمعت كذا / فهمت كذا / عملت كذا — بجملة واحدة قصيرة» and «ماتزيدش
 * عن حد النفس». The four cases are pinned as whole sentences, not as fields, because the thing he reads is the
 * sentence: a normal command, a name that is not clear, a command the app does not have, and a question.
 */
public class LineTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) {
        // 1. the four cases, as whole sentences
        String plain = Line.one("افتح واتساب", "افتح واتساب", "فتحته");
        t(plain.equals("سمعت «افتح واتساب» · فهمت افتح واتساب · عملت فتحته"),
                "a normal command reads as one line - got «" + plain + "»");

        String name = Line.one("كلم هدير", "هدير", Line.kind("فيه تلاتة باسم هدير: هدى، منى، سعاد — مين؟", true),
                "فيه تلاتة باسم هدير: هدى، منى، سعاد — مين؟");
        t(name.equals("سمعت «كلم هدير» · فهمت هدير · سألت: فيه تلاتة باسم هدير: هدى، منى، سعاد — مين؟"),
                "a name that is not clear says «سألت», not «عملت» - got «" + name + "»");
        t(Line.fits(name), "the unclear-name line fits one breath (" + name.length() + " chars)");

        String missing = Line.one("اطلع بره", "", Line.kind("مش عارف أعمل ده، قولي بكلام تاني", false),
                "مش عارف أعمل ده، قولي بكلام تاني");
        t(missing.equals("سمعت «اطلع بره» · مش عارف أعمل ده، قولي بكلام تاني"),
                "a command the app does not have takes no verb and no empty «فهمت» - got «" + missing + "»");

        String question = Line.one("الجو عامل إيه", "", Line.kind("مش عارف أجاوب على ده", false),
                "مش عارف أجاوب على ده");
        t(question.equals("سمعت «الجو عامل إيه» · مش عارف أجاوب على ده"),
                "a question the app cannot answer takes no verb either - got «" + question + "»");

        // the verb is chosen by what happened, not by the caller's guess (main, 27 December)
        t(Line.kind("فتحته", true) == Line.ACTED, "a thing done says «عملت»");
        t(Line.kind("فيه تلاتة باسم هدير: هدى، منى، سعاد — مين؟", true) == Line.ASKING,
                "a question says «سألت» even when a command ran");
        t(Line.kind("مش عارف أعمل ده", true) == Line.PLAIN, "the app saying it does not know takes no verb");
        t(Line.kind("مفهمتش — قولها تاني بكلامك", false) == Line.PLAIN, "«مفهمتش» takes no verb");
        t(Line.kind("مش لاقي برنامج اسمه «وي» على التليفون", false) == Line.PLAIN, "«مش لاقي» takes no verb");
        t(Line.kind("فتحته", false) == Line.PLAIN, "a thing not done is not said to be done");

        // 2. a part that did not happen is left out, never printed as a slot with nothing in it
        t(Line.one("", "", "").equals(""), "nothing said and nothing done prints nothing");
        t(!Line.one("افتح النور", "", "").contains("فهمت"), "no «فهمت» when the app had nothing to understand");
        t(!Line.one("افتح النور", "", "").contains("عملت"), "no «عملت» when nothing was done");

        // 3. one line: no newline and no run of spaces inside a part
        String messy = Line.one("افتح   النور", "افتح  النور", "فتحت\nالنور");
        t(messy.indexOf('\n') < 0, "no newline inside the line");
        t(messy.indexOf("  ") < 0, "no run of spaces inside the line");

        // 4. one breath: the third part is the one that gives way, and it is cut at a word, not mid-word
        String longDid = "فيه تلاتة باسم هدير: هدى، منى، سعاد، وفيه كمان واحدة تانية اسمها هدير في الشغل — مين فيهم؟";
        String cut = Line.one("كلم هدير", "هدير", longDid, true);
        t(Line.fits(cut), "a long third part is cut to fit one breath (" + cut.length() + " chars)");
        t(cut.endsWith("…"), "the cut says it was cut, with «…» - got «" + cut + "»");
        t(!cut.contains("  "), "the cut leaves no run of spaces");
        String cutWord = Line.cut("واحد اتنين تلاتة اربعة خمسة ستة سبعة تمانية تسعة عشرة", 20);
        t(!cutWord.replace("…", "").endsWith(" "), "the cut does not leave a space before «…»");
        t(cutWord.length() <= 21, "the cut respects its limit - got «" + cutWord + "» (" + cutWord.length() + ")");

        // 5. what the screen shows: three parts when they fit, the app's own sentence when they do not
        t(Line.display("افتح واتساب", "افتح واتساب", Line.kind("فتحته", true), "فتحته")
                        .startsWith("سمعت «افتح واتساب»"),
                "a short line is shown with all three parts");
        String longAsk = "فيه تلاتة باسم هدير: هدى، منى، سعاد — مين؟ وفيه كمان واحدة اسمها هدير في الشغل";
        t(Line.display("كلم هدير", "هدير", Line.kind(longAsk, true), longAsk).equals(longAsk),
                "a line too long for one breath falls back to the app's own sentence, whole");
        t(Line.fits(Line.display("كلم هدير", "هدير", Line.kind(longAsk, true), longAsk)),
                "and the fallback still fits one breath");

        // 6. the labels are the three he asked for, and they are the same every time
        t(Line.HEARD.equals("سمعت") && Line.UNDERSTOOD.equals("فهمت") && Line.DID.equals("عملت"),
                "the three labels are the three words he said");

        System.out.println(bad == 0 ? "PASS LineTest" : "FAIL LineTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
