// not a suite test: prints the parse of English sentences to read, asserts nothing
import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;

public class ParserTest2 {
    public static void main(String[] a) {
        String[] p = {
            "open whatsapp",
            "call mahmoud",
            "call Mahmoud",
            "post status on whatsapp good morning",
            "send whatsapp to mahmoud saying I am on my way",
            "open instagram",
            "افتح whatsapp",
            "اتصل على Mahmoud",
            "انشر حالة على الواتس Good morning",
            "send message to mahmoud",
            "open the camera",
            "post status good morning",
        };
        for (String s : p) {
            Command c = CommandParser.parse(s);
            System.out.println(String.format("%-50s -> %-11s target=[%s] text=[%s]", s, c.typeName(), c.target, c.text));
        }
    }
}
