package ai.ingobia.voice;

import android.app.SearchManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.MediaStore;

/**
 * Playing or searching for something by name. Android lets an app hand a search to whichever app
 * declares it can play or search; where an app has its own deep link, we use that instead. Apps that
 * declare neither cannot be searched from outside, and this says so instead of pretending.
 */
public final class Media {

    public static final int OK = 1;
    public static final int NO_APP = 2;
    public static final int CANNOT = 3;

    private Media() { }

    public static class Result {
        public final int code;
        public final String message;
        public Result(int c, String m) { code = c; message = m; }
    }

    public static final int NEEDS_PICK = 4;

    /** «شغل قرآن»: hands the words to the app he picked for songs and Quran. */
    public static Result play(Context c, String query) {
        if (query == null || query.trim().length() == 0) return new Result(CANNOT, "مفيش حاجة مطلوبة");
        String pkg = Music.chosen(c);
        if (pkg == null) {
            java.util.List<Music.App> apps = Music.candidates(c);
            if (apps.isEmpty()) return new Result(CANNOT, "مفيش برنامج أغاني على التليفون");
            // never pick for him and never save a choice he did not make: he chooses once, then it is kept
            return new Result(NEEDS_PICK, "فيه " + apps.size() + " برامج أغاني — محتاج تختار واحد");
        }
        String label = Music.chosenLabel(c);
        if (label.length() == 0) label = pkg;

        try {
            Intent i = new Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH);
            i.setPackage(pkg);
            i.putExtra(SearchManager.QUERY, query);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (i.resolveActivity(c.getPackageManager()) != null) {
                c.startActivity(i);
                return new Result(OK, "بشغل «" + query + "» في " + label);
            }
        } catch (Throwable ignored) { }

        try {
            Intent i = new Intent(Intent.ACTION_SEARCH);
            i.setPackage(pkg);
            i.putExtra(SearchManager.QUERY, query);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (i.resolveActivity(c.getPackageManager()) != null) {
                c.startActivity(i);
                return new Result(OK, "بدوّر على «" + query + "» في " + label);
            }
        } catch (Throwable ignored) { }

        try {
            Intent open = c.getPackageManager().getLaunchIntentForPackage(pkg);
            if (open != null) {
                open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(open);
                return new Result(CANNOT, "«" + label + "» مش بيقبل بحث من برّه — فتحته، دوّر جوّاه على «" + query + "»");
            }
        } catch (Throwable ignored) { }
        return new Result(CANNOT, "مش قادر أفتح «" + label + "» — يمكن اتشال من التليفون، اختار برنامج تاني");
    }

    public static Result youTubeSearch(Context c, String query) {
        if (!Net.online(c)) return new Result(CANNOT, "دي حاجة محتاجة نت — مش شغالة من غير نت");
        try {
            Intent i = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(query)));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            return new Result(OK, "فتحت بحث يوتيوب عن «" + query + "»");
        } catch (Throwable t) {
            return new Result(CANNOT, "مش لاقي برنامج يبحث عن «" + query + "»");
        }
    }

    /** «دور في يوتيوب على ...»: only works where the app exposes a search of its own. */
    public static Result searchIn(Context c, String appName, String query) {
        if (query == null || query.trim().length() == 0) return new Result(CANNOT, "مفيش كلمة للبحث");
        if (!Net.online(c)) return new Result(CANNOT, "البحث جوّه البرامج محتاج نت — مش شغال من غير نت");
        AppIndex.Hit hit = AppIndex.resolve(c, appName);
        if (hit == null) return new Result(NO_APP, "مش لاقي تطبيق «" + appName + "» على التليفون");
        String pkg = hit.intent.getComponent() == null ? "" : hit.intent.getComponent().getPackageName();
        String q = Uri.encode(query);
        String[] deep = null;
        if (pkg.contains("youtube")) deep = new String[]{"https://www.youtube.com/results?search_query=" + q};
        else if (pkg.contains("spotify")) deep = new String[]{"spotify:search:" + q};
        else if (pkg.contains("facebook.katana")) deep = new String[]{"fb://search?q=" + q};
        else if (pkg.contains("instagram")) deep = new String[]{"https://www.instagram.com/explore/tags/" + q + "/"};
        else if (pkg.contains("telegram")) deep = new String[]{"https://t.me/s/" + q};
        else if (pkg.contains("whatsapp")) deep = null; // WhatsApp has no outside search entry
        else if (pkg.contains("musicolet") || pkg.contains("vlc") || pkg.contains("music")) {
            try {
                Intent i = new Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH);
                i.setPackage(pkg);
                i.putExtra(SearchManager.QUERY, query);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (i.resolveActivity(c.getPackageManager()) != null) {
                    c.startActivity(i);
                    return new Result(OK, "بشغل «" + query + "» في " + hit.label);
                }
            } catch (Throwable ignored) { }
        }
        if (deep != null) {
            for (int k = 0; k < deep.length; k++) {
                try {
                    Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(deep[k]));
                    i.setPackage(pkg);   // only the app he named may answer; never a browser instead
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    if (i.resolveActivity(c.getPackageManager()) == null) continue;
                    c.startActivity(i);
                    return new Result(OK, "فتحت بحث «" + query + "» في " + hit.label);
                } catch (Throwable ignored) { }
            }
        }
        try {
            Intent i = new Intent(Intent.ACTION_SEARCH);
            i.setPackage(pkg);
            i.putExtra(SearchManager.QUERY, query);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (i.resolveActivity(c.getPackageManager()) != null) {
                c.startActivity(i);
                return new Result(OK, "فتحت بحث «" + query + "» في " + hit.label);
            }
        } catch (Throwable ignored) { }
        // last resort: open the app and say plainly that the search itself is not possible
        try {
            c.startActivity(hit.intent);
        } catch (Throwable ignored) { }
        return new Result(CANNOT, "«" + hit.label + "» مش بيسمح بالبحث من برّه — فتحته، دوّر جوّاه بنفسك");
    }
}
