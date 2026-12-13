package android.graphics;

/**
 * An off-device stand-in for the rectangle the screen reader fills in, so a test can build a fake screen.
 * Not the platform class: four edges and the two sizes the reader asks for.
 */
public class Rect {

    public int left, top, right, bottom;

    public Rect() { }

    public Rect(int left, int top, int right, int bottom) {
        this.left = left; this.top = top; this.right = right; this.bottom = bottom;
    }

    public int width() { return right - left; }

    public int height() { return bottom - top; }
}
