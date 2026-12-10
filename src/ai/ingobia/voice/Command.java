package ai.ingobia.voice;

public class Command {
    public static final int UNKNOWN = 0;
    public static final int CALL = 1;
    public static final int OPEN_APP = 2;
    public static final int WA_STATUS = 3;
    public static final int WA_MESSAGE = 4;
    public static final int DIAL = 5;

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
            default: return "UNKNOWN";
        }
    }

    @Override public String toString() {
        return typeName() + "|target=" + target + "|text=" + text;
    }
}
