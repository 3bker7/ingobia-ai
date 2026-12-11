package ai.ingobia.voice;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** The mic icon, drawn in code so it cannot depend on any image or emoji font being present. */
public class MicView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    public MicView(Context c) {
        super(c);
        p.setColor(0xFF141414);
        p.setStrokeCap(Paint.Cap.ROUND);
    }

    /** Lets the screen pick a colour that actually shows on its background. */
    public void setInk(int color) {
        p.setColor(color);
        invalidate();
    }

    @Override protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight();
        float cx = w / 2f;
        float stroke = w * 0.055f;
        p.setStrokeWidth(stroke);

        p.setStyle(Paint.Style.FILL);
        float capW = w * 0.20f;
        float capTop = h * 0.16f;
        float capH = h * 0.44f;
        cv.drawRoundRect(cx - capW / 2f, capTop, cx + capW / 2f, capTop + capH, capW / 2f, capW / 2f, p);

        p.setStyle(Paint.Style.STROKE);
        float r = w * 0.27f;
        float arcTop = capTop + h * 0.10f;
        cv.drawArc(cx - r, arcTop, cx + r, arcTop + 2 * r, 0, 180, false, p);
        cv.drawLine(cx, arcTop + r, cx, h * 0.84f, p);
        cv.drawLine(cx - w * 0.13f, h * 0.86f, cx + w * 0.13f, h * 0.86f, p);
    }
}
