// not a suite test: prints the parse of names to read, asserts nothing
import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
public class ParserTest3 {
    public static void main(String[] a) {
        String[] p = {
            "كلم ماما", "اتصل ب ماما", "اتصل على بابا", "افتح التليفون", "افتح الكاميرا",
            "انشر حالة على الواتس فرحانة", "ابعت واتس ل ماما", "افتح الواتس وابعت لمحمود",
            "اتصل علي", "افتح الواتس اب", "انشر حالة واتس", "ابعت رسالة لمحمود",
            "open whatsapp and post status hello", "call my mother", "افتح يوتيوب",
            "شغل اغنية", "اتصل بالرقم 01012345678", "ابعت واتساب لمحمود", "قول لمحمود تمام",
            "افتح الاعدادات", "افتح جيميل", "اتصل على محمود عبد الله"
        };
        for (String s : p) {
            Command c = CommandParser.parse(s);
            System.out.println(String.format("%-42s -> %-11s [%s] [%s]", s, c.typeName(), c.target, c.text));
        }
    }
}
