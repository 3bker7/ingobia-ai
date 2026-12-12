package ai.ingobia.voice;

/**
 * The question a model is asked when it has to plan inside an app the app has never seen.
 *
 * What goes: his sentence, what he asked for, the app's package, and the skeleton of the screen in front.
 * Nothing else - no message text, no names, no numbers, no screen content of any kind, because the skeleton
 * is structure only by construction.
 */
public final class RoutePrompt {

    /** Bumped when the shape of the answer changes, so a stored answer can be told apart. */
    public static final String VERSION = "route-1";

    private RoutePrompt() { }

    public static String build(String said, String goal, String pkg, Skel skel) {
        StringBuilder sb = new StringBuilder();
        sb.append("أنت تخطط لخطوات جوّه برنامج على تليفون. مش بتنفذ حاجة: بترجع خطة، والتليفون هو اللي بيشوفها ")
          .append("ويأكدها وينفذها ويتأكد بعد كل ضغطة إن الشاشة بقت اللي إنت قلت عليها. ")
          .append("رد بـJSON بس بالشكل: {\"pkg\":\"...\",\"ask_end\":1,\"steps\":[{\"tap_id\":\"...\",\"tap_role\":\"...\",")
          .append("\"tap_cell\":\"x,y\",\"expect_id\":\"...\",\"expect_role\":\"...\",\"why\":\"جملة قصيرة بالمصري\"}]}. ")
          .append("كل خطوة لازم يكون فيها حاجة تتأكد بعد الضغطة (expect_id أو expect_role)، وإلا الخطة مرفوضة. ")
          .append("وask_end هو رقم آخر خطوة داخلة في طلبه: أي خطوة بعده بتتسأل عليها ومش بتتنفذ لوحدها، فخليها عند آخر حاجة هو طلبها بالظبط. ")
          .append("ممنوع تطلب من التطبيق إنه يحفظ أو يتعلم الطريق، وممنوع تكتب نص محتوى أو أسماء أو أرقام: ")
          .append("الشاشة اللي تحت إيدك وصفها بالشكل بس. ")
          .append("لو مش قادر تخطط من غير ما تشوف محتوى، رد {\"pkg\":\"\",\"steps\":[]} وخلاص. ")
          .append("أقصى عدد خطوات ").append(Calc.toArabicDigits(String.valueOf(RoutePlan.MAX_STEPS))).append(".\n");
        sb.append("البرنامج: ").append(pkg == null ? "" : pkg).append('\n');
        sb.append("اللي هو عايزه: ").append(goal == null ? "" : goal).append('\n');
        sb.append("كلامه: «").append(said == null ? "" : said).append("»\n");
        sb.append("الشاشة اللي قدامه (role|id|cell|flags|marker):\n");
        sb.append(skel == null ? "" : skel.encode()).append('\n');
        return sb.toString();
    }
}
