package ai.ingobia.voice;

import java.util.Collections;

/**
 * The one gate a WhatsApp message passes, whether the name fitted one person or he picked it from a list.
 *
 * Row 8 of the plan: when a name matched more than one contact, the "who do you mean?" screen opened the chat
 * itself, and a single match went to the confirmation screen that names the person and the words. Same request,
 * two different gates, and the weaker one was on the path where he had already had to make a choice. That is the
 * wrong way round: the more the app has had to guess, the more it should show him before anything opens.
 *
 * So the decision lives here, once, and both paths call it. Three answers and no fourth:
 *
 *   - NOTHING: WhatsApp is not on the phone, so nothing can be sent and nothing opens.
 *   - OPEN_CHAT: there are no words yet. The chat opens empty and he types it himself. That is not a send, and
 *     there is nothing to confirm.
 *   - CONFIRM: there are words. The plan screen names the person and the words first, and only a press there
 *     opens WhatsApp with the text in the box.
 *
 * Plain Java, no Android: the rule is the part worth testing, and it is testable without a phone.
 */
public final class SendGate {

    /** WhatsApp is not on the phone: nothing can be sent. */
    public static final int NOTHING = 0;
    /** No words to send: the chat opens so he can type it himself. */
    public static final int OPEN_CHAT = 1;
    /** Words to send: the confirmation screen comes first. */
    public static final int CONFIRM = 2;

    private SendGate() { }

    /**
     * Which of the three happens. The order matters: an app that is not installed is answered before the words
     * are looked at, because "there is nothing to send it with" is the truer sentence.
     */
    public static int route(boolean whatsappInstalled, String text) {
        if (!whatsappInstalled) return NOTHING;
        if (text == null || text.trim().length() == 0) return OPEN_CHAT;
        return CONFIRM;
    }

    /**
     * The plan the confirmation screen shows: one SEND step, the person's name as it is in his contacts, the
     * number it goes to, and the words. Built here so a name he picked and a name that fitted one person produce
     * the same screen, not two that look alike.
     */
    public static Plan plan(String name, String number, String text) {
        String who = name == null ? "" : name;
        String to = number == null ? "" : number;
        String words = text == null ? "" : text;
        Plan plan = new Plan();
        Action a = new Action(Action.SEND, to, Collections.singletonList(words));
        plan.add(new Plan.Step(a, who, to, Actions.describe(a, who, to)));
        return plan;
    }
}
