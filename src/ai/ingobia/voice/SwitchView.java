package ai.ingobia.voice;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * The switch in the design: a dark track with a light knob, drawn instead of borrowed from the platform so it
 * looks the same on every phone. On is knob-right, and it moves the moment it is pressed, before anything saves.
 */
public final class SwitchView extends View {

    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knob = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private boolean on;

    public SwitchView(Context c, boolean on) {
        super(c);
        this.on = on;
        setClickable(true);
        setContentDescription(on ? "شغال" : "مقفول");
    }

    public boolean isOn() { return on; }

    public void setOn(boolean v) {
        on = v;
        setContentDescription(v ? "شغال" : "مقفول");
        invalidate();
    }

    private int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(dp(52), dp(30));
    }

    @Override protected void onDraw(Canvas c) {
        float r = dp(15);
        box.set(0, 0, dp(52), dp(30));
        track.setColor(on ? 0xFF17130F : 0xFFD9D0C1);
        c.drawRoundRect(box, r, r, track);
        knob.setColor(0xFFFFFDF8);
        float kr = dp(11);
        // the screen is right to left, so "on" pushes the knob to the left, the way the design has it
        float cx = on ? dp(15) : dp(52) - dp(15);
        c.drawCircle(cx, dp(15), kr, knob);
    }
}
