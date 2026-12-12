package android.content;

/** A phone with a contact list and nothing else: the two things the contact lookup touches. */
public class Context {
    private final ContentResolver resolver = new ContentResolver();
    public ContentResolver getContentResolver() { return resolver; }
}
