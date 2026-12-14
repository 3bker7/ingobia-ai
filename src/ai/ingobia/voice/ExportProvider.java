package ai.ingobia.voice;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * Hands the export file to the other app when the phone is too old to have a Downloads entry for it.
 *
 * Android 9 and below: the export is a file in this app's own external folder, and a file:// URI handed to
 * another app is refused by the system. So the share carries a content:// URI from here instead, read-only and
 * only for the one file that was just written. From Android 10 the export is already a Downloads entry with its
 * own content:// URI, and this provider is not used at all.
 *
 * It serves one directory and nothing else: no path outside the exports folder can be named through it.
 */
public final class ExportProvider extends ContentProvider {

    static final String DIR = "exports";

    static Uri uriFor(Context c, File f) {
        return new Uri.Builder()
                .scheme("content")
                .authority(c.getPackageName() + ".exports")
                .appendPath(f.getName())
                .build();
    }

    private File resolve(Uri uri) {
        Context c = getContext();
        if (c == null || uri == null) return null;
        java.util.List<String> seg = uri.getPathSegments();
        if (seg.size() != 1) return null;
        String name = seg.get(0);
        if (name == null || name.length() == 0 || name.contains("/") || name.contains("..")) return null;
        File dir = c.getExternalFilesDir(DIR);
        if (dir == null) return null;
        File f = new File(dir, name);
        // the name checks above are a denylist, and a denylist does not survive a symlink: f.isFile() follows one, so
        // the resolved file could sit anywhere the app can read. The canonical path is compared with the directory
        // it is supposed to be in, which is containment rather than a guess about spelling (SEC2-1)
        try {
            String base = dir.getCanonicalPath() + File.separator;
            if (!f.getCanonicalPath().startsWith(base)) return null;
        } catch (Throwable t) {
            return null;
        }
        return f.isFile() ? f : null;
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File f = resolve(uri);
        if (f == null) throw new FileNotFoundException("no such export: " + uri);
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public String getType(Uri uri) {
        return resolve(uri) == null ? null : "application/json";
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] args, String sort) {
        File f = resolve(uri);
        if (f == null) return null;
        MatrixCursor cur = new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
        cur.addRow(new Object[]{f.getName(), f.length()});
        return cur;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] args) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] args) {
        return 0;
    }
}
