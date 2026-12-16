package ai.ingobia.voice;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

/**
 * The one place that turns the names he kept into a saved screen. Both ways in - his voice and his eye - come here, so
 * a screen is saved the same way whichever way he confirmed it, and neither way can save under the floor.
 */
public final class NameSave {

    private NameSave() { }

    /** @return how many names were saved; 0 when nothing was, and then nothing was written. */
    public static int save(Context c, List<String> kept, String pkg, String title) {
        if (c == null || kept == null || !ScreenMap.canSave(kept.size())) return 0;
        List<MapBuild.Captured> caps = new ArrayList<MapBuild.Captured>();
        for (int i = 0; i < kept.size(); i++) caps.add(new MapBuild.Captured(kept.get(i), "", "CLICK"));
        AppMap.Screen screen = Capture.shot(pkg == null ? "" : pkg, title == null ? "" : title, caps);
        return screen == null ? 0 : Maps.save(c, screen);
    }
}
