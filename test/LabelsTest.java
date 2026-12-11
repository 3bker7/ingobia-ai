import ai.ingobia.voice.Labels;

/** The four trees Ahmed's own screen produced, and the shapes WhatsApp uses. */
public class LabelsTest {
    static int bad = 0;
    static void t(String raw, String[] want, boolean expect) {
        boolean got = Labels.hit(raw, want);
        if (got != expect) bad++;
        System.out.println((got == expect ? "OK   " : "BAD  ") + "hit(\"" + raw + "\")=" + got);
    }
    public static void main(String[] a) {
        String[] status = {"إضافة إلى الحالة", "حالة جديدة", "أضف حالة", "حالتي", "Add to status", "New status"};
        String[] shortOne = {"حالة"};
        t("إضافة إلى الحالة", status, true);
        t("إضافة إلى الحالة", shortOne, true);
        t("الحالة ٣", shortOne, true);
        t("حالة", shortOne, true);
        t("Add to status", status, true);
        t("شاهد آخر التحديثات", shortOne, false);
        t("الحالات", shortOne, true);
        String[] send = {"إرسال", "Send", "نشر", "Post"};
        t("إرسال", send, true);
        t("Send", send, true);
        t("نشر الحالة", send, true);
        t("إرسال الرسالة", send, true);
        t("مشاركة", send, false);
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
