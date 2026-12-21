package ai.ingobia.voice;

import android.content.Context;
import android.content.Intent;
import android.os.Build;

/**
 * One way to hand a sentence to the listening service.
 *
 * The elder screen used to be the only caller, and it starts the service as a foreground service from API 26 on.
 * The measurement door in Home copied the intent but not that call, so on an emulator the service was started the
 * plain way: two paths to the same service is how one of them stops working without anyone noticing. Both callers
 * go through here now, so a driven sentence is started exactly the way his own confirmed sentence is.
 */
public final class Listen {
    private Listen() { }

    public static void say(Context c, String sentence) {
        Intent i = new Intent(c, ListeningService.class);
        i.setAction(ListeningService.ACTION_SAID);
        i.putExtra(ListeningService.EXTRA_SAID, sentence);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    }
}
