// not a suite test: prints the parse of a few sentences to read, asserts nothing
import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;

public class ParserTest {
    public static void main(String[] a) {
        String[] phrases = {
            "اتصل على محمود",
            "اتصل بمحمود",
            "كلم محمود",
            "رن على محمود",
            "اتصل على 01012345678",
            "اتصل علي محمود عبد الله",
            "افتح واتس",
            "افتح الواتساب",
            "افتح فيسبوك",
            "شغل يوتيوب",
            "افتح الكاميرا",
            "افتح الاعدادات",
            "انشر حالة صلي على النبي",
            "انشر حاله واتساب صلي على النبي",
            "انشر ستوري على واتس مبروك عليك",
            "حط حالة واتس النهاردة جميل",
            "افتح واتس وانشر حاله صلي على النبي",
            "ابعت واتس لمحمود يقول انا في الطريق",
            "ابعت رسالة واتس لمحمود انا وصلت",
            "ابعت لمحمود رسالة يقول هات الفلوس",
            "قول لمحمود على الواتس ابعتلي",
            "ابعت واتساب لمحمد علي يقول تمام",
            "السلام عليكم",
            "افتح",
            "اتصل",
            "بص يا صاحبي",
            "اتصلت بمحمود امبارح",
            "افتح واتساب",
            "انشر حالة",
        };
        int ok = 0;
        for (String p : phrases) {
            Command c = CommandParser.parse(p);
            System.out.println(String.format("%-45s -> %-11s target=[%s] text=[%s]", p, c.typeName(), c.target, c.text));
        }
    }
}
