package ai.ingobia.voice;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import java.io.File;

/**
 * The export, handed to Ingobia in one press instead of a folder he has to find.
 *
 * The file is written first, then sent as an explicit share addressed to Ingobia's own package, so the phone
 * never asks him to pick an app. What the other app gets is a read grant on that one file, nothing else.
 *
 * It is only offered when Ingobia is installed and its share filter actually takes this kind of file: a press
 * that ends in "no app can do that" is worse than no button. That is what available() answers, and it is
 * checked again in send() so a button left on screen after an uninstall cannot lie.
 *
 * What it does not do: save anything. The other side opens its import sheet and he presses to save there,
 * exactly as when he picks the file by hand.
 */
public final class Share {

    /** Ingobia's own package, the app this file exists for. */
    public static final String INGOBIA = "com.daftar.app";

    /** The type Ingobia accepts for this file. It is the type the export is written as. */
    public static final String TYPE = "application/json";

    private Share() { }

    /** Is there an app on this phone that will take the export right now? */
    public static boolean available(Context c) {
        if (c == null) return false;
        try {
            Intent i = intent(c, null);
            return i != null && !c.getPackageManager().queryIntentActivities(i, 0).isEmpty();
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Writes the file, sends it to Ingobia, and returns the sentence to say. Never says it was sent when it was
     * not: a failed write and a failed hand-off each get their own words.
     */
    public static String send(Context c) {
        if (c == null) return "مش قادر أبعت دلوقتي";
        if (!available(c)) return "إنجوبيا مش بتاخد الملف ده على التليفون ده — استخدم ملف التنزيلات";
        RecordStore.Export e = RecordStore.export(c, System.currentTimeMillis());
        if (e == null) return "الملف ماتكتبش";
        Uri uri = e.uri;
        if (uri == null && e.file != null) uri = ExportProvider.uriFor(c, e.file);
        if (uri == null) return "الملف ماتكتبش";
        try {
            Intent i = intent(c, uri);
            if (i == null) return "إنجوبيا مش بتاخد الملف ده على التليفون ده — استخدم ملف التنزيلات";
            c.startActivity(i);
            return "بعتّ الحركات لإنجوبيا — راجعها واحفظ";
        } catch (Throwable t) {
            return "مش قادر أفتح إنجوبيا — استخدم ملف التنزيلات";
        }
    }

    /** The one intent shape this app ever sends, so availability and the send cannot disagree. */
    static Intent intent(Context c, Uri uri) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType(TYPE);
        i.setPackage(INGOBIA);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if (uri != null) i.putExtra(Intent.EXTRA_STREAM, uri);
        if (c != null) {
            File dir = c.getExternalFilesDir(ExportProvider.DIR);
            i.putExtra(Intent.EXTRA_SUBJECT, "حركات إنجوبيا AI");
        }
        return i;
    }
}
