package ai.ingobia.voice;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The draggable strip of his everyday commands, inside the app.
 *
 * <p>He asked for it on 14 December: «وغيرهم» in a strip he drags, inside the program and not a menu in the
 * conversation list, with big targets and the label read out. What is on it, what each button says and where it
 * may sit are decided in {@link Strip}; this is only the part that needs a screen.
 *
 * <p>One path: a tap sends the button's sentence to {@link ListeningService} with ACTION_SAID, which is the same
 * method the recogniser hands its words to, so the strip cannot drift into a second way of running a command.
 *
 * <p>Dragging moves it up and down only, and it stops where {@link Strip#place} says, so it never sits over the
 * microphone and never runs off the screen. The position is saved, so it comes back where he left it.
 */
public class StripView extends FrameLayout {

    private int stripH;
    private int rowsPerStrip;
    private int perRow;

    public StripView(Context c) {
        super(c);
        setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        // twenty buttons in one row is five swipes to reach the last one, and the man this is for does not
        // swipe five times to reach a button he cannot see. Two rows, half each, so the whole strip is two
        // swipes at most and his three are both on the first row.
        rowsPerStrip = 2;
        perRow = (Strip.ITEMS.length + rowsPerStrip - 1) / rowsPerStrip;
        stripH = dp(96) * rowsPerStrip;

        LinearLayout stack = new LinearLayout(c);
        stack.setOrientation(LinearLayout.VERTICAL);
        stack.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        for (int r = 0; r < rowsPerStrip; r++) {
            HorizontalScrollView sc = new HorizontalScrollView(c);
            sc.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            int from = r * perRow;
            int to = Math.min(from + perRow, Strip.ITEMS.length);
            for (int i = from; i < to; i++) row.addView(button(Strip.ITEMS[i]));
            sc.addView(row, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
            stack.addView(sc, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(96)));
        }
        addView(stack, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, stripH));
        setAlpha(0.96f);
    }

    private TextView button(final Strip.Item it) {
        TextView b = new TextView(getContext());
        b.setText(it.label);
        b.setTextSize(22);
        b.setTextColor(Color.WHITE);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1F1D1A);
        bg.setCornerRadius(dp(18));
        b.setBackground(bg);
        b.setPadding(dp(26), 0, dp(26), 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(96) - dp(16));
        lp.setMargins(dp(8), dp(8), dp(8), dp(8));
        b.setLayoutParams(lp);
        // a big target: the whole button is the target, and it is never smaller than the 48dp rule
        b.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { run(it.phrase); }
        });
        return b;
    }

    /** The same door the recogniser's words go through: one command path, not two. */
    private void run(String phrase) {
        try {
            Intent i = new Intent(getContext(), ListeningService.class);
            i.setAction(ListeningService.ACTION_SAID);
            i.putExtra(ListeningService.EXTRA_SAID, phrase);
            getContext().startService(i);
        } catch (Throwable ignored) { }
    }

    /**
     * Where it sits now, in pixels from the top of the screen, clamped so it stays on the screen, off the
     * microphone, and never flush against the system bar at the bottom.
     *
     * <p>It is placed with setY rather than a layout margin: the first device run showed the strip sitting at
     * the bottom of the screen while the margin said 1007, and a position that the layout can quietly overrule
     * is not a position. setY is the view's own top edge inside its parent, so what the log says is where it is.
     */
    public void place(int wantedY) {
        int screenH = getResources().getDisplayMetrics().heightPixels;
        int micH = dp(230);
        int barH = dp(28);
        int y = Strip.place(wantedY, screenH, stripH, micH + barH);
        setY(y);
        // written down where a device run can read it: a drag is proved by this number changing, not by two
        // screenshots that look different for some other reason
        SafeLog.add("STRIP", "y=" + y + " want=" + wantedY);
        android.util.Log.i("INGOBIA_STRIP", "y=" + y + " want=" + wantedY);
        prefs().edit().putInt(Strip.KEY_Y, y).putBoolean(Strip.KEY_SEEN, true).commit();
    }

    /** It comes back where he left it, and the first time it sits just above the microphone. */
    public void restore() {
        int screenH = getResources().getDisplayMetrics().heightPixels;
        int saved = prefs().getInt(Strip.KEY_Y, -1);
        // the first-run place leaves room for the message field and the system bar under it: with 28dp of
        // clearance the strip sat on top of them (review of 16 December, item 7)
        place(saved < 0 ? screenH - dp(230) - stripH - dp(120) : saved);
    }

    private SharedPreferences prefs() {
        return getContext().getSharedPreferences("ingobia", Context.MODE_PRIVATE);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    /**
     * The drag: vertical only, and it must survive the buttons being clickable.
     *
     * <p>The first version intercepted only the move, so the down went to a button and the strip's own touch
     * handler never learned where the finger started: a drag either did nothing or jumped to the top. This is
     * the ordinary shape for a draggable thing with clickable children: remember the start on the down, take the
     * gesture over only once the finger has actually moved past the touch slop, and treat anything shorter as
     * the tap it is.
     */
    private float downAt;
    private float downY;
    private boolean dragging;

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                start(e);
                return false;
            case MotionEvent.ACTION_MOVE:
                if (Math.abs(e.getRawY() - downAt) > dp(12)) {
                    dragging = true;
                    return true;
                }
                return false;
            default:
                return false;
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                // nothing under the finger took the touch, so the strip itself carries the drag from here
                start(e);
                return true;
            case MotionEvent.ACTION_MOVE:
                // the drive through this path showed moved=false: the down had gone to a child that then
                // refused it, the strip's own handler never learned where the finger started, and every move
                // was ignored because dragging was still false. The slop is checked here as well now.
                if (!dragging && Math.abs(e.getRawY() - downAt) > dp(12)) dragging = true;
                if (dragging) place((int) (downY + (e.getRawY() - downAt)));
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging) {
                    place((int) getY());
                    dragging = false;
                }
                return true;
            default:
                return true;
        }
    }

    /** Where the finger started, from whichever handler sees the down first. */
    private void start(MotionEvent e) {
        downAt = e.getRawY();
        downY = getY();
        dragging = false;
    }
}
