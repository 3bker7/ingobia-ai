package android.view.accessibility;

import android.graphics.Rect;

import java.util.ArrayList;
import java.util.List;

/**
 * An off-device stand-in for the one Android class the route executor touches, so a test can drive
 * RouteExec on a computer. It is not the platform class and it proves nothing about Android: it exists so the
 * gate can be tested without a phone, exactly like the other stand-ins under sim/stub.
 *
 * Fields are public and settable because the only purpose here is to build a fake screen.
 */
public class AccessibilityNodeInfo {

    public CharSequence text;
    public CharSequence desc;
    public CharSequence cls;
    public String id;
    public Rect bounds = new Rect();
    public boolean clickable;
    public boolean editable;
    public boolean scrollable;
    public final List<AccessibilityNodeInfo> children = new ArrayList<AccessibilityNodeInfo>();

    public void getBoundsInScreen(Rect r) {
        if (r == null) return;
        r.left = bounds.left;
        r.top = bounds.top;
        r.right = bounds.right;
        r.bottom = bounds.bottom;
    }

    public CharSequence getText() { return text; }

    public CharSequence getContentDescription() { return desc; }

    public String getViewIdResourceName() { return id; }

    public CharSequence getClassName() { return cls; }

    public boolean isClickable() { return clickable; }

    public boolean isEditable() { return editable; }

    public boolean isScrollable() { return scrollable; }

    public int getChildCount() { return children.size(); }

    public AccessibilityNodeInfo getChild(int i) {
        return i >= 0 && i < children.size() ? children.get(i) : null;
    }

    public AccessibilityNodeInfo add(AccessibilityNodeInfo child) {
        if (child != null) children.add(child);
        return this;
    }
}
