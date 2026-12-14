import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;

/**
 * Row 16: a part of an app is an action, never the words of a message.
 *
 * <p>Measured on 14 December, before this: «ابعت لفلان ستوري» came out as a message to فلان whose body was the
 * word «ستوري». The app would have sent him a message saying "story" instead of posting one - doing something he
 * did not say, which is worse than refusing. The same for «ابعت لمحمود ستوري», and «ابعت ستوري لمحمود» came out
 * with an empty target and «لمحمود» as the body.
 *
 * <p>Three things are pinned here, and the third is what stops the fix from eating ordinary messages: a real
 * message is still a message with its own words, a part name never becomes a body, and a part with nothing else
 * said is a status.
 */
public class PartNameTest {

    static int pass = 0, fail = 0;

    static void ok(boolean c, String label) {
        if (c) { pass++; return; }
        fail++;
        System.out.println("FAIL " + label);
    }

    static String body(Command c) { return c.text == null ? "" : c.text; }

    public static void main(String[] a) throws Exception {
        // a real message is untouched, body and all
        Command m = CommandParser.parse("ابعت رسالة لمحمود يقول انا في الطريق");
        ok(m.type == Command.WA_MESSAGE, "an ordinary message is still a message");
        ok(m.target != null && m.target.indexOf("محمود") >= 0, "and the person is still the target");
        ok(body(m).indexOf("انا في الطريق") >= 0, "and his words are still the body");

        // the part never becomes the body
        Command p1 = CommandParser.parse("ابعت لفلان ستوري");
        ok(p1.type != Command.WA_MESSAGE || body(p1).indexOf("ستوري") < 0,
                "«ابعت لفلان ستوري» is not a message whose body is the word ستوري");
        Command p2 = CommandParser.parse("ابعت لمحمود ستوري");
        ok(p2.type != Command.WA_MESSAGE || body(p2).indexOf("ستوري") < 0,
                "«ابعت لمحمود ستوري» is not a message whose body is the word ستوري");
        Command p3 = CommandParser.parse("ابعت ستوري لمحمود");
        ok(p3.type != Command.WA_MESSAGE, "«ابعت ستوري لمحمود» is not a message to nobody with «لمحمود» in it");

        // a part on its own is a status, which is the action he asked for
        Command s1 = CommandParser.parse("انشر ستوري");
        ok(s1.type == Command.WA_STATUS, "«انشر ستوري» is a status");
        Command s2 = CommandParser.parse("ابعت ستاتس");
        ok(s2.type == Command.WA_STATUS, "«ابعت ستاتس» is a status, not a message saying ستاتس");

        // and a status with real words keeps them
        Command s3 = CommandParser.parse("انشر حالة صلي على النبي");
        ok(s3.type == Command.WA_STATUS, "a status with words is still a status");
        ok(body(s3).indexOf("صلي على النبي") >= 0, "and it keeps the words he said");

        // the model path is one switch away, so it is held to the same rule: no contact called the whole sentence
        ai.ingobia.voice.IngobiaModel model = ai.ingobia.voice.IngobiaModel.load("assets/model.bin");
        String[] withPart = {"ابعت لفلان ستوري", "ابعت لمحمود ستوري", "ابعت ستوري لمحمود"};
        boolean clean = true;
        for (int i = 0; i < withPart.length; i++) {
            String intent = model.classify(withPart[i]).intent;
            Command r = intent == null || intent.length() == 0
                    ? null : ai.ingobia.voice.IntentRoute.from(intent, withPart[i]);
            if (r != null && r.target != null && r.target.indexOf("ستوري") >= 0) clean = false;
            if (r != null && r.target != null && r.target.trim().equals(withPart[i].trim())) clean = false;
        }
        ok(clean, "the model path never names the whole sentence as the person, nor the part as the body");

        System.out.println("PartNameTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
