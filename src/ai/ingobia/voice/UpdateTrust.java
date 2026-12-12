package ai.ingobia.voice;

/**
 * Whether a downloaded update may be handed to the installer: the pure part, so it can be tested without a phone.
 *
 * The updater used to accept any file that started with PK, parsed as a package and carried a higher version
 * number. That is a check on the shape of a file, not on whose file it is. Two things make it his file: it is
 * signed by the same key as the app already on his phone, and its bytes are the bytes the site published a hash
 * for. Both are checked here, in that order, because identity outranks freshness: a newer build signed by
 * someone else is not an update, it is a replacement.
 *
 * The hash we publish has to mean something, so a missing published hash is a refusal and not a shrug.
 */
public final class UpdateTrust {

    public static final int OK = 0;
    public static final int NOT_NEWER = 1;
    public static final int NO_HASH_PUBLISHED = 2;
    public static final int HASH_MISMATCH = 3;
    public static final int SIGNER_DIFFERS = 4;
    public static final int UNREADABLE = 5;

    private UpdateTrust() { }

    /**
     * @param sameSigner true when the archive's signer equals the running app's, false when it differs,
     *                   null when either side could not be read at all
     */
    public static int judge(int declaredCode, int runningCode, String declaredSha, String actualSha,
                            Boolean sameSigner) {
        if (sameSigner == null) return UNREADABLE;
        if (!sameSigner.booleanValue()) return SIGNER_DIFFERS;
        if (blank(declaredSha)) return NO_HASH_PUBLISHED;
        if (blank(actualSha)) return UNREADABLE;
        if (!normalise(declaredSha).equals(normalise(actualSha))) return HASH_MISMATCH;
        if (declaredCode <= runningCode) return NOT_NEWER;
        return OK;
    }

    /** True only for OK. Nothing else may reach the installer. */
    public static boolean allowed(int verdict) {
        return verdict == OK;
    }

    /** What he reads. A refusal always says the file will not be installed, never just "error". */
    public static String sentence(int verdict) {
        if (verdict == OK) return "الملف سليم";
        if (verdict == NOT_NEWER) return "الملف مش أحدث من اللي عندك";
        if (verdict == NO_HASH_PUBLISHED) return "مفيش بصمة منشورة للنسخة، ومش هثبّت ملف من غيرها";
        if (verdict == HASH_MISMATCH) return "الملف اللي نزل مش هو اللي منشور، ومش هثبّته";
        if (verdict == SIGNER_DIFFERS) return "الملف مش موقّع بتوقيع البرنامج، ومش هثبّته";
        return "مش قادر أتأكد من الملف، ومش هثبّته";
    }

    /** One token for the log, so a refusal is visible later without guessing from a sentence. */
    public static String code(int verdict) {
        if (verdict == OK) return "ok";
        if (verdict == NOT_NEWER) return "not-newer";
        if (verdict == NO_HASH_PUBLISHED) return "no-hash";
        if (verdict == HASH_MISMATCH) return "hash-mismatch";
        if (verdict == SIGNER_DIFFERS) return "signer-differs";
        return "unreadable";
    }

    /** Lower case, no spaces, no colons: the same hash written two ways must compare equal. */
    public static String normalise(String sha) {
        if (sha == null) return "";
        StringBuilder b = new StringBuilder(sha.length());
        for (int i = 0; i < sha.length(); i++) {
            char ch = sha.charAt(i);
            if (ch == ':' || ch == ' ' || ch == '\t' || ch == '\n' || ch == '\r' || ch == '-') continue;
            b.append(Character.toLowerCase(ch));
        }
        return b.toString();
    }

    private static boolean blank(String s) {
        return s == null || s.trim().length() == 0;
    }
}
