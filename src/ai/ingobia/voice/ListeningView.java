package ai.ingobia.voice;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The listening screen of the design: «بيسمعك…», the circle with the wave inside it, his sentence growing letter
 * by letter with the cursor at its end, «فهمت: …» when the sentence resolved, and one way out.
 *
 * <p>It sits over the first screen while the microphone is on and goes away when it stops, so the design's two
 * states are two screens and never one crowded one.
 */
public final class ListeningView extends FrameLayout {

    private static final int CREAM = 0xFFF6F2EA;
    private static final int INK = 0xFF17130F;
    private static final int MUTED = 0xFF6E655A;
    private static final int BORDER = 0xFFDED4C3;

    private final TextView live;
    private final TextView understood;
    private final Wave wave;

    public ListeningView(Context c, View.OnClickListener cancel) {
        super(c);
        setBackgroundColor(CREAM);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        col.setPadding(dp(20), dp(40), dp(20), dp(28));
        addView(col, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView title = new TextView(c);
        title.setText(ListeningPlan.TITLE);
        title.setTextSize(34);
        title.setTextColor(INK);
        title.setGravity(Gravity.CENTER);
        col.addView(title);

        wave = new Wave(c);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(dp(220), dp(220));
        wlp.topMargin = dp(40);
        wlp.bottomMargin = dp(40);
        col.addView(wave, wlp);

        // the space between the circle and the words, so the sentence sits at the bottom where a thumb is not
        View gap = new View(c);
        col.addView(gap, new LinearLayout.LayoutParams(1, 0, 1f));

        live = new TextView(c);
        live.setTextSize(24);
        live.setTextColor(INK);
        live.setGravity(Gravity.CENTER);
        live.setVisibility(View.GONE);
        col.addView(live);

        understood = new TextView(c);
        understood.setTextSize(19);
        understood.setTextColor(MUTED);
        understood.setGravity(Gravity.CENTER);
        understood.setPadding(0, dp(8), 0, 0);
        understood.setVisibility(View.GONE);
        col.addView(understood);

        TextView leave = new TextView(c);
        leave.setText(ListeningPlan.LEAVE);
        leave.setTextSize(15);
        leave.setTextColor(MUTED);
        leave.setGravity(Gravity.CENTER);
        leave.setPadding(0, dp(18), 0, dp(12));
        col.addView(leave);

        TextView cancelBtn = new TextView(c);
        cancelBtn.setText(ListeningPlan.CANCEL);
        cancelBtn.setTextSize(20);
        cancelBtn.setTextColor(INK);
        cancelBtn.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(24));
        bg.setColor(0xFFFFFDF8);
        bg.setStroke(dp(1), BORDER);
        cancelBtn.setBackground(bg);
        cancelBtn.setPadding(dp(30), dp(12), dp(30), dp(12));
        cancelBtn.setOnClickListener(cancel);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        col.addView(cancelBtn, clp);

        Home.face(col, false);
    }

    private int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    /** What he heard so far, letter by letter, and what was understood once the sentence resolves. */
    public void heard(String sentence, String resolved) {
        heard(sentence, resolved, "");
    }

    public void heard(String sentence, String resolved, String breakdown) {
        boolean any = ListeningPlan.showsSentence(sentence);
        live.setText(any ? ListeningPlan.live(sentence) : "");
        live.setVisibility(any ? View.VISIBLE : View.GONE);
        String line = ListeningPlan.understood(sentence, resolved, breakdown);
        understood.setText(line);
        understood.setVisibility(line.length() > 0 ? View.VISIBLE : View.GONE);
    }

    /** The wave answers the voice: it is drawn at rest here, and moves while the microphone is open. */
    static final class Wave extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float phase;

        Wave(Context c) {
            super(c);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        }

        private int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f;
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(dp(1));
            ring.setColor(0xFFE7DECD);
            for (int i = 1; i <= 2; i++) c.drawCircle(cx, cy, dp(52) + dp(22) * i, ring);
            p.setColor(INK);
            c.drawCircle(cx, cy, dp(52), p);
            p.setColor(0xFFFFFDF8);
            p.setStrokeWidth(dp(4));
            p.setStrokeCap(Paint.Cap.ROUND);
            int bars = 9;
            float step = dp(11);
            float startX = cx - step * (bars - 1) / 2f;
            for (int i = 0; i < bars; i++) {
                float mid = Math.abs(i - (bars - 1) / 2f) / ((bars - 1) / 2f);
                float hgt = dp(14) + dp(22) * (1 - mid) * (0.7f + 0.3f * (float) Math.sin(phase + i));
                c.drawLine(startX + step * i, cy - hgt / 2f, startX + step * i, cy + hgt / 2f, p);
            }
        }
    }
}
