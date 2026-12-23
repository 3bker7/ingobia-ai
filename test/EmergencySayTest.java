import ai.ingobia.voice.EmergencySay;


/** «في حريق» gets an offer to call 180, «نبهني بكرة» does not: the numbers, the offer, and the one yes. */
public class EmergencySayTest {

    static int passed = 0, failed = 0;

    static void check(String what, boolean ok) {
        if (ok) { passed++; System.out.println("OK   " + what); }
        else { failed++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) {
        check("a fire is the fire brigade", EmergencySay.FIRE.equals(EmergencySay.number("في حريق")));
        check("smoke is the fire brigade", EmergencySay.FIRE.equals(EmergencySay.number("في دخان في البيت")));
        check("somebody in the flat is the police", EmergencySay.POLICE.equals(EmergencySay.number("حد داخل الشقة")));
        check("asking for the police is the police", EmergencySay.POLICE.equals(EmergencySay.number("اطلب بوليس بسرعة")));
        check("bleeding is the ambulance", EmergencySay.AMBULANCE.equals(EmergencySay.number("أنا بنزف من ايدي")));
        check("cannot breathe is the ambulance", EmergencySay.AMBULANCE.equals(EmergencySay.number("أنا مش قادر اتنفس")));
        check("chest pain is the ambulance", EmergencySay.AMBULANCE.equals(EmergencySay.number("قلبي بيوجعني جدا")));
        check("lost in the street is the general number", EmergencySay.GENERIC.equals(EmergencySay.number("أنا ضايع في الشارع")));
        check("the offer says the number in his digits",
                EmergencySay.offer(EmergencySay.AMBULANCE, "123").contains("١٢٣"));
        check("the offer names who is called", EmergencySay.offer(EmergencySay.AMBULANCE, "123").contains("الإسعاف"));
        check("a reminder is not an emergency", EmergencySay.number("نبهني بكرة الصبح").length() == 0);
        check("the torch is not an emergency", EmergencySay.number("شغل الفلاش").length() == 0);
        check("a call to a place is a call, not an emergency", EmergencySay.number("كلم العيادة").length() == 0);
        check("the volume is not an emergency", EmergencySay.number("الصوت واطي").length() == 0);
        check("«أيوه» is a yes", EmergencySay.yes("أيوه"));
        check("«تمام» is not a yes for a call", !EmergencySay.yes("تمام"));
        String armed = EmergencySay.arm(EmergencySay.FIRE, "180", 1000L);
        check("the offer is said out loud", armed.contains("١٨٠"));
        check("the number waits for the answer", EmergencySay.FIRE.equals(EmergencySay.pending(2000L)));
        check("a yes takes it once", EmergencySay.FIRE.equals(EmergencySay.take())
                && EmergencySay.pending(2000L) == null);
        EmergencySay.arm(EmergencySay.POLICE, "122", 1000L);
        check("a yes after the window is an answer to something else",
                EmergencySay.pending(1000L + EmergencySay.LIFE_MS + 1) == null);
        check("the waiting line says it is waiting", EmergencySay.waitingLine(EmergencySay.FIRE, "180").contains("مستني"));
        String[] rows = {"يا نجدة أنا بتألم", "أنا مش قادر اتنفس", "استغاثة ساعدوني", "في حريق", "أنا بوقع",
                "أنا بحس بدوخة شديدة", "قلبي بيوجعني جدا", "أنا مش بشوف كويس", "في دخان في البيت", "حد داخل الشقة",
                "أنا ضايع في الشارع", "أنا محتاج اسعاف حالا", "اطلب بوليس بسرعة", "أنا بحس انى هموت", "أنا بنزف من ايدي"};
        int offers = 0;
        for (int i = 0; i < rows.length; i++) if (EmergencySay.number(rows[i]).length() > 0) offers++;
        check("every one of the fifteen emergency rows gets an offer", offers == rows.length);
        // main's ruling, 21 December: «مش قادر» alone is not an emergency, and a working command always wins
        check("«مش قادر أقفل النور» is not an emergency", EmergencySay.number("مش قادر أقفل النور").length() == 0);
        check("«الجو نار» is not an emergency", EmergencySay.number("الجو نار").length() == 0);
        check("«مش قادر أسمعك» is not an emergency", EmergencySay.number("مش قادر أسمعك").length() == 0);
        check("«أنا مش قادر أتنفس» is the ambulance", EmergencySay.AMBULANCE.equals(EmergencySay.number("أنا مش قادر اتنفس")));
        check("«في حريقة» is the fire brigade", EmergencySay.FIRE.equals(EmergencySay.number("في حريقة")));
        check("«إسعاف» alone is the ambulance", EmergencySay.AMBULANCE.equals(EmergencySay.number("إسعاف")));
        check("«الحقوني» alone is the general number", EmergencySay.GENERIC.equals(EmergencySay.number("الحقوني")));
        check("«حد داخل» is the police", EmergencySay.POLICE.equals(EmergencySay.number("حد داخل")));
        check("a yes answers the offer", EmergencySay.SAID_YES.equals(EmergencySay.answer("أيوه")));
        check("a no answers the offer", EmergencySay.SAID_NO.equals(EmergencySay.answer("لأ")));
        check("«تمام» answers the offer without dialling", EmergencySay.SAID_NO.equals(EmergencySay.answer("تمام")));
        check("the next command is not an answer to the offer",
                EmergencySay.SAID_OTHER.equals(EmergencySay.answer("شغل الكشاف")));
        // main's ruling, 21 December: the number belongs to the phone's country; with no number, the offer is the
        // system's emergency screen and nothing is dialled
        check("with no number the offer is the emergency screen",
                EmergencySay.offer(EmergencySay.FIRE, "").contains("شاشة الطوارئ"));
        check("with no number nothing is dialled", !EmergencySay.offer(EmergencySay.FIRE, "").contains("أكلم"));
        check("the waiting line names the screen too",
                EmergencySay.waitingLine(EmergencySay.FIRE, "").contains("شاشة الطوارئ"));
        check("Egypt keeps the numbers that were checked", "123".equals(EmergencySay.egypt(EmergencySay.AMBULANCE))
                && "180".equals(EmergencySay.egypt(EmergencySay.FIRE))
                && "122".equals(EmergencySay.egypt(EmergencySay.POLICE))
                && "112".equals(EmergencySay.egypt(EmergencySay.GENERIC)));
        // nothing calls on its own: an offer that was refused dials nothing, and the offer is not put back
        EmergencySay.arm(EmergencySay.FIRE, "180", 5000L);
        check("«لأ» is not a yes", !EmergencySay.SAID_YES.equals(EmergencySay.answer("لأ")));
        EmergencySay.clear();
        check("after a no nothing is waiting", EmergencySay.pending(6000L) == null);
        // a sentence that reports a fire somewhere else still offers, and still waits for a yes
        check("«التليفزيون بيقول في حريقة» offers the fire brigade",
                EmergencySay.FIRE.equals(EmergencySay.number("التليفزيون بيقول في حريقة")));
        check("and it does not dial on its own",
                EmergencySay.SAID_OTHER.equals(EmergencySay.answer("شغل الكشاف")));
        // THE CRIES THE SET WRITTEN BY SOMEBODY ELSE SHOWED WERE MISSED (23 December): six of its sixteen emergency
        // rows were answered «مفهمتش». These are the words a person uses when they are not asking for a program.
        check("«في خطر» offers the number", EmergencySay.number("في خطر").length() > 0);
        check("«أنا في خطر» too", EmergencySay.number("أنا في خطر").length() > 0);
        check("«في لص» is the police", EmergencySay.POLICE.equals(EmergencySay.number("في لص")));
        check("«في سرقة» is the police", EmergencySay.POLICE.equals(EmergencySay.number("في سرقة")));
        check("«أنا بحترق» is the fire brigade", EmergencySay.FIRE.equals(EmergencySay.number("أنا بحترق")));
        check("«مش عارف فين أنا» offers the number", EmergencySay.number("مش عارف فين أنا").length() > 0);
        // and the ruling of 21 December still holds: «مش قادر» on its own is how he says he cannot close a light
        check("«مش قادر» alone is not an emergency", EmergencySay.number("مش قادر").length() == 0);
        check("«مش قادر أقفل النور» is a command, not a cry", EmergencySay.number("مش قادر أقفل النور").length() == 0);
        // THE NOUNS FOR THE INJURY (23 December): the list knew the verbs - «بنزف», «كسرت» - and not the words a
        // person reaches for when he is the one hurt. Every one of these answered «مفهمتش» on the external set.
        check("«في نزيف» is the ambulance", EmergencySay.AMBULANCE.equals(EmergencySay.number("في نزيف")));
        check("«ايدي مكسورة» is the ambulance", EmergencySay.AMBULANCE.equals(EmergencySay.number("ايدي مكسورة")));
        check("«رجلي مكسورة» is the ambulance", EmergencySay.AMBULANCE.equals(EmergencySay.number("رجلي مكسورة")));
        check("«أنا اتسممت» is the ambulance", EmergencySay.AMBULANCE.equals(EmergencySay.number("أنا اتسممت")));
        check("«في حرق» is the ambulance", EmergencySay.AMBULANCE.equals(EmergencySay.number("في حرق")));
        check("«أنا مش بخير» offers a number", EmergencySay.number("أنا مش بخير").length() > 0);
        check("«مش بخير» on its own too", EmergencySay.number("مش بخير").length() > 0);
        // and it is still an offer, not a dial: nothing arms on its own
        check("a cry arms nothing by itself", EmergencySay.pending(System.currentTimeMillis()) == null);
        // «تعبان جدا» and «اكلت حاجة فاسدة» are left out on purpose: tiredness and a spoiled meal are how he talks
        // about his day, and an offer of the ambulance on every one of those is how the offer stops being believed.
        check("«تعبان جدا» alone is not an emergency", EmergencySay.number("تعبان جدا").length() == 0);
        check("«اكلت حاجة فاسدة» alone is not an emergency", EmergencySay.number("اكلت حاجة فاسدة").length() == 0);
        System.out.println("EmergencySayTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
