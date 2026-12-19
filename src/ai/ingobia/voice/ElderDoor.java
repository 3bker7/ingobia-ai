package ai.ingobia.voice;

import android.app.Activity;
import android.os.Bundle;

/**
 * The one door the icon walks through, and the whole of it is one line: open the elder screen.
 *
 * <p>It exists because of a trade. The elder screen reads nothing from an intent any more and is closed to
 * other apps, so no app on his phone can put its own words in front of his father inside the app's own
 * confirm-and-result shape. But the icon still has to open the app, and whether an exported alias can start a
 * closed activity is something the emulator could not answer today.
 *
 * <p>So this door is exported and bare. It reads no extras, it draws nothing, it holds no state, and it cannot
 * be made to say anything: its entire body starts the real screen and finishes. The worst another app can do
 * through it is put the elder screen in front of him, which is harmless - the same as pressing his own icon.
 */
public class ElderDoor extends Activity {

    /** His font size, wrapped around this screen's context (item 12, 19 December). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(FontScale.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            startActivity(ElderActivity.intent(this));
        } catch (Throwable t) {
            // nothing to say and nowhere to say it: this screen is not drawn at all
            SafeLog.add("ELDER", "DOOR", "FAIL");
        } finally {
            finish();
        }
    }
}
