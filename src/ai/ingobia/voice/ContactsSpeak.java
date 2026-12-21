package ai.ingobia.voice;

import android.content.Context;
import android.content.pm.PackageManager;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Reading his contacts out loud, with the limits ContactsSay decides.
 *
 * <p>Main's decision, 21 December: the count and the first three names, names only, and the permission or an empty
 * book said plainly. This class is the part that touches the phone: it asks for the permission, reads the names,
 * takes the numbers away (they never reach the sentence), and hands the names to the rule.
 */
public final class ContactsSpeak {

    private ContactsSpeak() { }

    /** The sentence he hears for this question. Never a number, never a whole list. */
    public static String answer(Context c, String said) {
        if (c == null) return ContactsSay.DENIED;
        try {
            if (c.checkSelfPermission(android.Manifest.permission.READ_CONTACTS)
                    != PackageManager.PERMISSION_GRANTED) {
                return ContactsSay.DENIED;
            }
        } catch (Throwable t) {
            return ContactsSay.DENIED;
        }
        List<String> names;
        try {
            names = names(c);
        } catch (Throwable t) {
            return ContactsSay.DENIED;
        }
        String who = ContactsSay.about(said);
        if (who.length() > 0) {
            return ContactsSay.found(who, has(names, who));
        }
        return ContactsSay.list(names);
    }

    /** The names, each one once, in the phone's own order. The numbers stay here and go nowhere. */
    static List<String> names(Context c) {
        Set<String> seen = new LinkedHashSet<String>();
        List<Contacts.P> all = Contacts.all(c);
        if (all != null) {
            for (int i = 0; i < all.size(); i++) {
                String n = all.get(i) == null ? "" : all.get(i).name;
                if (n != null && n.trim().length() > 0) seen.add(n.trim());
            }
        }
        return new ArrayList<String>(seen);
    }

    /** Whether a person by that name is in the book: the whole name, or a word of it, never a substring of a word. */
    static boolean has(List<String> names, String who) {
        if (names == null || who == null) return false;
        String want = NameSlot.norm(Normalize.of(who)).trim();
        if (want.length() == 0) return false;
        for (int i = 0; i < names.size(); i++) {
            String n = NameSlot.norm(Normalize.of(names.get(i))).trim();
            if (n.equals(want)) return true;
            String[] parts = n.split("\\s+");
            for (int k = 0; k < parts.length; k++) if (parts[k].equals(want)) return true;
        }
        return false;
    }
}
