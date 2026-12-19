package ai.ingobia.voice;

public class Command {
    public static final int UNKNOWN = 0;
    public static final int CALL = 1;
    public static final int OPEN_APP = 2;
    public static final int WA_STATUS = 3;
    public static final int WA_MESSAGE = 4;
    public static final int DIAL = 5;
    public static final int LAST_CALL = 6;
    public static final int MISSED_CALLS = 7;
    public static final int SEARCH_IN = 8;
    public static final int POST = 9;              // post something in another app (row 17/123)
    public static final int UPDATE = 11;
    public static final int REMEMBER = 12;         // «افتكر إن …»: kept on his phone (17 December row)
    public static final int RECALL = 13;
    public static final int UNDO = 14;
    public static final int SHOT = 15;
    public static final int LOCK = 16;
    public static final int SETTING = 17;
    public static final int LAST_OUT = 18;         // «مين آخر حد كلمته»: the last call he made (S11, 19 December)
    public static final int CALLS_FROM = 19;
    public static final int SAY = 20;              // a sentence the app says out loud and does nothing else with       // «فيه مكالمات من محمود»: the calls from one person (S12)          // «افتح الإشعارات»: a setting, not an app (R41/R21, 19 December)             // «اقفل الشاشة»: the power button, said out loud (19 December)             // «خد لقطة شاشة»: the screen saved as a picture (19 December)             // «ارجع اللي عملته»: the last reminder taken back (19 December)           // «فاكر إيه عن …»: answered from what was kept           // update the app itself (17 December row)
    public static final int BROWSE = 10;           // read about something on the web, on the screen (18:04 row)              // post something in another app (row 17/123)

    public int type = UNKNOWN;
    public String target = "";
    public String text = "";
    public String raw = "";

    public String typeName() {
        switch (type) {
            case CALL: return "CALL";
            case OPEN_APP: return "OPEN_APP";
            case WA_STATUS: return "WA_STATUS";
            case WA_MESSAGE: return "WA_MESSAGE";
            case DIAL: return "DIAL";
            case LAST_CALL: return "LAST_CALL";
            case MISSED_CALLS: return "MISSED_CALLS";
            case SEARCH_IN: return "SEARCH_IN";
            case POST: return "POST";
            case UNDO: return "UNDO";
            case SHOT: return "SHOT";
            case LOCK: return "LOCK";
            case SETTING: return "SETTING";
            case LAST_OUT: return "LAST_OUT";
            case CALLS_FROM: return "CALLS_FROM";
            case SAY: return "SAY";
            default: return "UNKNOWN";
        }
    }

    @Override public String toString() {
        return typeName() + "|target=" + target + "|text=" + text;
    }
}
