import ai.ingobia.voice.Kin;
import ai.ingobia.voice.Contacts;
import java.util.*;
public class kinprobe {
    public static void main(String[] a) {
        String[] w = {"خالتي","خالة","خالي","عمي","عم","عمتي","ستي","بنتي","ماما","أمي"};
        for (String s : w) System.out.println(s + " root=[" + Kin.root(s) + "]");
        System.out.println("ask3: " + Kin.ask("كلم خالتي", Arrays.asList("هدى","منى","سعاد")));
        System.out.println("ask2: " + Kin.ask("كلم خالتي", Arrays.asList("هدى","منى")));
        System.out.println("score خالة vs خالتي هدى = " + Contacts.score("خالتي هدى","خالة","خالة"));
        System.out.println("score عمي vs عم سامي = " + Contacts.score("عم سامي","عمي","عمي"));
    }
}
