import ai.ingobia.voice.Action;
import ai.ingobia.voice.Actions;
import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;

import java.util.ArrayList;
import java.util.List;

/**
 * Row 17 and row 123: «انشر بوست ع الفيسبوك» is a post in another app, not a WhatsApp status.
 *
 * <p>Measured before this: the parser did not understand it at all, and the model answered STATUS - so with the
 * model on, a man asking to post on Facebook would have got a WhatsApp status instead, the wrong app and no
 * warning. The verb exists in the tree as Action.PUBLISH_POST and is refused from the model path on purpose, so
 * the parser is the only way in and this test is what holds that door.
 *
 * <p>What the app can do today is the honest half: it opens the app the post would go in, and the describe line
 * says the post itself is his press. What it cannot do yet is walk the composer and post, and that is written in
 * the row rather than pretended here.
 */
public class PostTest {

    static int pass = 0, fail = 0;

    static void ok(String label, boolean c) {
        if (c) { pass++; return; }
        fail++;
        System.out.println("FAIL " + label);
    }

    public static void main(String[] a) {
        Command p = CommandParser.parse("انشر بوست ع الفيسبوك");
        ok("a post on Facebook is a post", p.type == Command.POST);
        ok("and the app it goes to is the target", p.target != null && p.target.indexOf("فيسبوك") >= 0);
        ok("with nothing invented as its words", p.text == null || p.text.length() == 0);

        Command p2 = CommandParser.parse("انشر بوست على فيسبوك");
        ok("the same sentence with على is the same request", p2.type == Command.POST);
        Command p3 = CommandParser.parse("بوست في تويتر");
        ok("and a short form still names the app", p3.type == Command.POST && p3.target.indexOf("تويتر") >= 0);

        // a WhatsApp status is not a post, and keeps its words
        Command s = CommandParser.parse("انشر حالة صلي على النبي");
        ok("a WhatsApp status is still a status", s.type == Command.WA_STATUS);
        ok("and keeps what he said", s.text != null && s.text.indexOf("صلي على النبي") >= 0);

        // the describe line says what will happen and what will not
        List<String> args = new ArrayList<String>();
        String line = Actions.describe(new Action(Action.PUBLISH_POST, "com.facebook.katana", args), "فيسبوك", "");
        ok("the line names the app", line.indexOf("فيسبوك") >= 0);
        ok("and says the post is his press", line.indexOf("ضغطتك") >= 0);

        // what the app does today: opens the app, does not post
        Command exec = Actions.toCommand(new Action(Action.PUBLISH_POST, "com.facebook.katana", args), "com.facebook.katana", "");
        ok("executing it opens the app", exec != null && exec.type == Command.OPEN_APP);
        ok("and carries the package it was resolved to", exec != null && "com.facebook.katana".equals(exec.target));

        System.out.println("PostTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
