package ai.ingobia.voice;

/**
 * The one state the voice path can be in, and the line the screen shows for it. Every change is a
 * move in this machine and every move is recorded, so a stuck screen always has a written reason.
 * Plain Java: the transitions are tested off the device.
 */
public final class VoiceSession {

    public static final int IDLE = 0;
    public static final int LISTENING = 1;
    public static final int PARTIAL = 2;
    public static final int DECIDING = 3;
    public static final int CONFIRM = 4;
    public static final int EXECUTING = 5;
    public static final int DONE = 6;
    public static final int ERROR = 7;

    /** What the owner reads on the screen in this state. Never empty. */
    public static String text(int state) {
        switch (state) {
            case IDLE: return "اتكلم";
            case LISTENING: return "بسمعك...";
            case PARTIAL: return "بسمعك...";
            case DECIDING: return "بشوف طلبك";
            case CONFIRM: return "اتأكد";
            case EXECUTING: return "بنفّذ";
            case DONE: return "تم";
            case ERROR: return "مش سامعك";
            default: return "اتكلم";
        }
    }

    public interface Screen {
        void show(int state, String text);
    }

    private int state = IDLE;
    private String engine = "";
    private long since = System.currentTimeMillis();
    private Screen screen;

    public VoiceSession() { }

    public void attach(Screen s) { screen = s; if (s != null) s.show(state, text(state)); }

    public synchronized int state() { return state; }
    public synchronized String engine() { return engine; }
    public synchronized long msInState() { return System.currentTimeMillis() - since; }

    public synchronized void setEngine(String e) {
        engine = e == null ? "" : e;
        Diagnostics.add("engine", engine, "", 0, "", "المحرك اللي بيسمع");
    }

    /** The only way the state changes. Illegal moves are refused and recorded, never silently allowed. */
    public synchronized boolean move(int to, String reason) {
        if (!allowed(state, to)) {
            Diagnostics.add("session", engine, "", msInState(), "refused", state + "->" + to + ": " + reason);
            return false;
        }
        long was = msInState();
        int from = state;
        state = to;
        since = System.currentTimeMillis();
        Diagnostics.add("session", engine, "", was, from + "->" + to, reason == null ? "" : reason);
        if (screen != null) {
            try { screen.show(to, text(to)); } catch (Throwable ignored) { }
        }
        return true;
    }

    static boolean allowed(int from, int to) {
        if (from == to) return false;
        switch (from) {
            case IDLE: return to == LISTENING || to == ERROR;
            case LISTENING: return to == PARTIAL || to == DECIDING || to == ERROR || to == IDLE;
            case PARTIAL: return to == PARTIAL || to == DECIDING || to == ERROR || to == IDLE;
            case DECIDING: return to == CONFIRM || to == EXECUTING || to == ERROR || to == IDLE || to == DONE;
            case CONFIRM: return to == EXECUTING || to == IDLE || to == ERROR;
            case EXECUTING: return to == DONE || to == ERROR || to == IDLE;
            case DONE: return to == IDLE || to == LISTENING;
            case ERROR: return to == IDLE || to == LISTENING;
            default: return false;
        }
    }

    /** Back to the beginning after a finished or failed turn. */
    public synchronized void reset(String reason) { move(IDLE, reason); }
}
