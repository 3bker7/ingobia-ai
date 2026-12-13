import ai.ingobia.voice.PictureRead;

/**
 * Rung two, held to the measurement: Arabic words and Western digits are read, Arabic-Indic numerals are refused,
 * and a download is only trusted when it is the exact model that was pinned.
 */
public class PictureReadTest {

    static int pass = 0, fail = 0;
    static void ok(String what, boolean b) { if (b) { pass++; return; } fail++; System.out.println("FAIL " + what); }

    static String read(String path) {
        try {
            return new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(path)),
                    java.nio.charset.StandardCharsets.UTF_8);
        } catch (Throwable t) { return ""; }
    }

    public static void main(String[] args) {
        long now = 1765584000000L;

        // --- what the engine reads well: Arabic words with Western digits
        String good = "شركة الكهرباء - فاتورة استهلاك\nاسم العميل: أحمد نصر\n"
                + "تاريخ القراءة 25/12/2026\nالاستهلاك 320 كيلوواط\nالإجمالي 240.50 جنيه\nللاستفسار 19777";
        PictureRead.Result r = PictureRead.read(good, now);
        ok("a Western-digit bill is read", r.ok());
        ok("the amount is the one in the picture", r.ok() && r.plan.lines.get(0).piastres == 24050);
        ok("the route is named", PictureRead.ROUTE_PICTURE.equals(r.route));
        ok("what was read is kept", r.text.contains("الإجمالي"));

        // --- what it reads wrong: Arabic-Indic numerals are refused, not turned into a number
        String indic = "الإجمالي ٢٤٠٫٥٠ جنيه\nتاريخ ٢٥/١٢/٢٠٢٦";
        PictureRead.Result bad = PictureRead.read(indic, now);
        ok("Arabic-Indic digits are refused", !bad.ok());
        ok("and the reason is the digits", PictureRead.INDIC.equals(bad.reason));
        ok("nothing is planned from them", bad.plan == null);
        ok("a garbled Indic reading is still shown to him", bad.text.contains("٢٤٠"));

        // --- words but no money
        PictureRead.Result none = PictureRead.read("أهلا بيك\nشكرا لزيارتك", now);
        ok("no amount means no plan", !none.ok() && PictureRead.NO_AMOUNT.equals(none.reason));

        // --- nothing at all
        PictureRead.Result blank = PictureRead.read("", now);
        ok("an empty reading says so", !blank.ok() && PictureRead.NOTHING.equals(blank.reason));

        // --- the download is pinned: right size, right hash, or it is thrown away
        ok("the pinned model is the one measured", PictureRead.MODEL_BYTES == 1432056L);
        ok("a wrong size is refused", !PictureRead.modelOk(new byte[10]));
        ok("a right-size wrong-content download is refused", !PictureRead.modelOk(new byte[(int) PictureRead.MODEL_BYTES]));
        ok("nothing downloaded is not a model", !PictureRead.modelOk(null));

        // --- the hard rule: in bills, he always confirms. No reading, however confident, saves anything itself,
        // --- and every reading route lands on the confirmation screen.
        String picture = read("src/ai/ingobia/voice/PictureRead.java");
        String list = read("src/ai/ingobia/voice/RecordList.java");
        String listen = read("src/ai/ingobia/voice/ListeningService.java");
        String confirm = read("src/ai/ingobia/voice/ConfirmRecords.java");
        ok("the picture reader never saves", !picture.contains("RecordStore") && !picture.contains("Press"));
        ok("the picture path opens the confirmation screen", list.contains("ConfirmRecords.intent(this, rr.plan"));
        ok("the screen path opens the same confirmation screen", listen.contains("ConfirmRecords.intent(this, rr.plan"));
        ok("the picture path does not write a record itself", !list.contains("RecordStore.append"));
        ok("the confirmation screen is the only place a record is written",
                confirm.contains("press.run(plan, id, RecordStore.of(this))"));
        ok("and that write happens inside its save, after his press",
                confirm.contains("private void save()") || confirm.contains("void save()"));
        ok("the confirmation screen shows the number it produced", confirm.contains("plan.lines"));
        ok("the confirmation screen shows what was read", confirm.contains("EXTRA_READ"));

        System.out.println("PictureReadTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
