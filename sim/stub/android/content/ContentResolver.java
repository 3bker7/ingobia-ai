package android.content;

import android.database.Cursor;
import android.net.Uri;
import java.util.ArrayList;
import java.util.List;

/**
 * The contact database, as a fixture. Rows are {name, number} in the order the phone would return them.
 * This is the one piece of the phone the sim replaces with data, and it is printed in the report so a
 * result can never be blamed on it silently.
 */
public class ContentResolver {
    public static final List<String[]> ROWS = new ArrayList<String[]>();

    public Cursor query(Uri uri, String[] projection, String selection, String[] args, String sort) {
        final List<String[]> rows = new ArrayList<String[]>(ROWS);
        return new Cursor() {
            int at = -1;
            public boolean moveToNext() { at++; return at < rows.size(); }
            public boolean moveToFirst() { at = 0; return !rows.isEmpty(); }
            public String getString(int column) {
                String[] r = rows.get(at);
                return column < r.length ? r[column] : null;
            }
            public int getCount() { return rows.size(); }
            public void close() { }
        };
    }
}
