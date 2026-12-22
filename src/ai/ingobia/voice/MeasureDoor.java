package ai.ingobia.voice;

/**
 * The measurement door, in the build that is published: there is none.
 *
 * <p>Main, 22 December: «سيب الباب في النهاية يتشال من بناء النشر خالص، مش يتقفل بتوكن … الباب اللي مش موجود أحسن من
 * باب مقفول.» A token compiled into an APK is a lock whose key is in the same box: any app on the phone can read the
 * APK. So this file is what the release build compiles - it reads no extra, starts nothing, and returns false, which
 * leaves the home screen exactly as it was. The door itself lives in {@code src/debug/} and is compiled only into a
 * measurement build, which is the same code with the same sentence path, so what is measured is what ships.
 */
public final class MeasureDoor {

    private MeasureDoor() { }

    /** False, always: this build has no measurement door. */
    public static boolean ask(Home home) {
        return false;
    }
}
