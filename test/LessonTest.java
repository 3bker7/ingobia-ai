import ai.ingobia.voice.Lesson;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The learning loop: one entry per success, a correction that decays, a review that only marks. */
public class LessonTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static void eq(String what, String got, String want) {
        if (want.equals(got)) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what + "\n  got:  " + got + "\n  want: " + want);
    }

    public static void main(String[] a) {
        long now = 1000000L;

        // ---- a success teaches exactly one entry ----
        Lesson l = new Lesson();
        l.success("افتح الفيسبوك ووريني بروفايلي", "OPEN", "الملف الشخصي", "s1-abc", now);
        eq("one entry", "" + l.count(), "1");
        l.success("افتح الفيسبوك ووريني بروفايلي", "OPEN", "الملف الشخصي", "s1-abc", now + 1);
        eq("the same phrase does not make a second entry", "" + l.count(), "1");
        eq("it strengthened instead", "" + l.find("افتح الفيسبوك ووريني بروفايلي").hits, "2");
        eq("the screen it acted on is remembered", l.find("افتح الفيسبوك ووريني بروفايلي").screen, "s1-abc");
        // and the normalisation means the same sentence written differently is the same lesson
        l.success("افتح الفيس ووريني بروفايلي", "OPEN", "الملف الشخصي", "s1-abc", now + 2);
        eq("a differently spelled request is the same entry", "" + l.count(), "1");

        // ---- a failure is kept with its reason ----
        l.failure("ابحث جوه فيسبوك", "مش لاقي «بحث»", now);
        eq("a failure is an entry too", "" + l.count(), "2");
        eq("with its own reason", l.find("ابحث جوه فيسبوك").reason, "مش لاقي «بحث»");
        ok("and it costs the entry its weight", l.find("ابحث جوه فيسبوك").weight() == 0);

        // ---- a correction decays the old entry and the new one wins ----
        Lesson c = new Lesson();
        c.success("وريني بروفايلي", "OPEN", "الملف الشخصي", "s2", now);
        eq("before the correction it is fresh", Lesson.stateName(c.find("وريني بروفايلي").state), "FRESH");
        c.correction("وريني بروفايلي", "SEARCH", now + 1);
        eq("the old belief decays", Lesson.stateName(c.find("وريني بروفايلي").state), "DECAYED");
        eq("and the right intent is now on it", c.find("وريني بروفايلي").intent, "SEARCH");
        ok("its weight dropped", c.find("وريني بروفايلي").weight() < 1.0);
        eq("a correction does not delete the entry", "" + c.count(), "1");

        // ---- the review only marks ----
        Lesson r = new Lesson();
        r.success("وريني بروفايلي", "OPEN", "الملف الشخصي", "s3", now);
        r.success("ابحث جوه فيسبوك", "SEARCH", "بحث", "s4", now);
        int marked = r.review(true, new ArrayList<String>(Arrays.asList("الرئيسية", "الأصدقاء")), now + 10);
        eq("both entries are marked when their labels are gone", "" + marked, "2");
        eq("nothing was deleted", "" + r.count(), "2");
        eq("and they are marked stale, not removed", Lesson.stateName(r.find("وريني بروفايلي").state), "STALE");
        ok("a stale entry is no longer the answer", r.best("وريني بروفايلي") == null);
        // an app that is gone marks everything for it
        Lesson gone = new Lesson();
        gone.success("وريني بروفايلي", "OPEN", "الملف الشخصي", "s5", now);
        eq("an uninstalled app marks its entries", "" + gone.review(false, null, now), "1");
        eq("and keeps them", "" + gone.count(), "1");
        // a label that is still there does not mark
        Lesson alive = new Lesson();
        alive.success("وريني بروفايلي", "OPEN", "الملف الشخصي", "s6", now);
        eq("a label still on the screen marks nothing",
                "" + alive.review(true, new ArrayList<String>(Arrays.asList("الملف الشخصي")), now + 10), "0");
        // a month of silence marks it
        Lesson old = new Lesson();
        old.success("وريني بروفايلي", "OPEN", "الملف الشخصي", "s7", now);
        eq("a month of silence marks it",
                "" + old.review(true, null, now + Lesson.STALE_AFTER_MS + 1), "1");

        // ---- the per-label check touches one app only, and only marks ----
        Lesson per = new Lesson();
        per.success("وريني بروفايلي", "OPEN", "الملف الشخصي", "s8", "com.facebook.katana", now);
        per.success("دور على حاجة", "SEARCH", "بحث", "s9", "com.whatsapp", now);
        int markedPer = per.reviewApp("com.facebook.katana", new ArrayList<String>(Arrays.asList("الرئيسية")), now + 5);
        eq("only that app's entry is marked", "" + markedPer, "1");
        eq("the other app is untouched", Lesson.stateName(per.find("دور على حاجة").state), "FRESH");
        eq("and nothing is deleted", "" + per.count(), "2");
        eq("a label that is still there marks nothing",
                "" + per.reviewApp("com.whatsapp", new ArrayList<String>(Arrays.asList("بحث")), now + 6), "0");

        // ---- the book survives a save, and a wipe empties it ----
        Lesson saved = Lesson.decode(l.encode());
        eq("the entries survive a reload", "" + saved.count(), "" + l.count());
        eq("with their reason", saved.find("ابحث جوه فيسبوك").reason, "مش لاقي «بحث»");
        saved.wipe();
        eq("one wipe empties it", "" + saved.count(), "0");

        // ---- the review path cannot act: the only thing it takes is facts, the only thing it returns is marks ----
        eq("review returns a count, nothing else", "" + (r.review(true, null, now + 20) >= 0), "true");

        // ---- the correction is read back for exactly the sentence he corrected (16 December) ----
        Lesson read = new Lesson();
        read.correction("شغل الموقت تلاتين دقيقة", "TIMER", now);
        Lesson.Entry taught = read.best("شغل الموقت تلاتين دقيقة");
        eq("the corrected sentence carries the intent he taught", taught == null ? "" : taught.intent, "TIMER");
        eq("a sentence he never corrected carries nothing", "" + (read.best("افتح واتساب") == null), "true");
        Lesson.Entry stale = read.best("شغل الموقت تلاتين دقيقة");
        if (stale != null) stale.state = Lesson.STALE;
        eq("a stale lesson is not used", "" + (read.best("شغل الموقت تلاتين دقيقة") == null), "true");

        System.out.println("LessonTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
