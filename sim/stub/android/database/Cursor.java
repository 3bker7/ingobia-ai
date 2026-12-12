package android.database;

/** The small slice of a cursor the contact lookup uses. The sim fills it from a fixture. */
public interface Cursor {
    boolean moveToNext();
    boolean moveToFirst();
    String getString(int column);
    int getCount();
    void close();
}
