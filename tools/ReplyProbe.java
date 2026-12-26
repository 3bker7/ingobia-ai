package ai.ingobia.voice;
public class ReplyProbe {
    public static void main(String[] a) {
        String[] t = {"صباح الخر", "صباح الخير", "الحمد لله", "أكد"};
        for (int i = 0; i < t.length; i++) System.out.println(t[i] + " -> «" + Reply.to(t[i]) + "» dist="
                + KnownApps.dist(Reply.clean(t[i]), Reply.clean("صباح الخير")));
    }
}
