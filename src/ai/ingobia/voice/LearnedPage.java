package ai.ingobia.voice;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * What this phone has learned, per app, with a delete for one screen and one for everything. He owns
 * this list: anything he does not want the app to remember goes from here, and «امسح الكل» leaves
 * nothing behind.
 */
public final class LearnedPage extends Activity {

    private static final int INK = 0xFF141414;
    private static final int CREAM = 0xFFF6F0E4;
    private static final int MUTED = 0xFF6B6455;
    private static final int BAD = 0xFFB3261E;

    private LinearLayout list;
    private TextView empty;

    /** His font size, wrapped around this screen's context (item 12, 19 December). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(FontScale.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(build());
        render();
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private GradientDrawable box(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(radius));
        d.setColor(color);
        return d;
    }

    private TextView button(String text, int size, int color) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setBackground(box(INK, 12));
        t.setPadding(dp(12), dp(10), dp(12), dp(10));
        return t;
    }

    private View build() {
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(CREAM);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(dp(16), dp(22), dp(16), dp(22));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("الشاشات اللي اتعلمتها");
        title.setTextSize(24);
        title.setTextColor(INK);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView back = button("رجوع", 14, 0xFFFFFFFF);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        head.addView(back, new LinearLayout.LayoutParams(dp(92), ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(head);

        TextView sub = new TextView(this);
        sub.setText("كل ده متخزن على التليفون بس. مفيش حاجة منه بتطلع لأي مكان.");
        sub.setTextSize(18);
        sub.setTextColor(MUTED);
        sub.setPadding(0, dp(8), 0, dp(12));
        root.addView(sub);

        empty = new TextView(this);
        empty.setText("لسه مفيش شاشات اتعلمت. من جوه أي برنامج، اسحب الإشعار واضغط «علّم الشاشة دي».");
        empty.setTextSize(18);
        empty.setTextColor(MUTED);
        root.addView(empty);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list);

        sc.addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return sc;
    }

    private void render() {
        if (list == null) return;
        list.removeAllViews();
        List<AppMap.Screen> all = Maps.screens(this);
        empty.setVisibility(all.isEmpty() ? View.VISIBLE : View.GONE);
        if (all.isEmpty()) return;

        // grouped by app, in the order the screens were learned
        List<String> pkgs = new ArrayList<String>();
        for (int i = 0; i < all.size(); i++) {
            if (!pkgs.contains(all.get(i).pkg)) pkgs.add(all.get(i).pkg);
        }
        for (int p = 0; p < pkgs.size(); p++) {
            final String pkg = pkgs.get(p);
            String name = Maps.appName(this, pkg);
            LinearLayout appHead = new LinearLayout(this);
            appHead.setOrientation(LinearLayout.HORIZONTAL);
            appHead.setGravity(Gravity.CENTER_VERTICAL);
            TextView appName = new TextView(this);
            appName.setText(name);
            appName.setTextSize(20);
            appName.setTextColor(INK);
            appName.setTypeface(Typeface.DEFAULT_BOLD);
            appHead.addView(appName, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView all2 = new TextView(this);
            all2.setText("امسح البرنامج ده");
            all2.setTextSize(18);
            all2.setTextColor(BAD);
            all2.setPadding(dp(8), dp(6), dp(8), dp(6));
            all2.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    int gone = Maps.removeApp(LearnedPage.this, pkg);
                    Trail.add(LearnedPage.this, "اتمسحت شاشات " + pkg + ": " + gone);
                    render();
                }
            });
            appHead.addView(all2);
            list.addView(appHead, lp(0, dp(8)));

            for (int i = 0; i < all.size(); i++) {
                final AppMap.Screen s = all.get(i);
                if (!s.pkg.equals(pkg)) continue;
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                TextView what = new TextView(this);
                what.setText("شاشة · " + Calc.toArabicDigits(String.valueOf(s.nodes.size())) + " عنصر");
                what.setTextSize(18);
                what.setTextColor(INK);
                what.setPadding(dp(8), dp(10), dp(8), dp(10));
                row.addView(what, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView del = new TextView(this);
                del.setText("حذف");
                del.setTextSize(20);
                del.setMinHeight(dp(48));
                del.setTextColor(BAD);
                del.setPadding(dp(12), dp(10), dp(8), dp(10));
                del.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        Maps.remove(LearnedPage.this, s.pkg, s.signature);
                        render();
                    }
                });
                row.addView(del);
                list.addView(row, lp(0, dp(4)));
            }
        }

        TextView wipe = new TextView(this);
        wipe.setText("امسح كل الشاشات المتعلمة");
        wipe.setTextSize(20);
        wipe.setMinHeight(dp(48));
        wipe.setTextColor(0xFFFFFFFF);
        wipe.setGravity(Gravity.CENTER);
        wipe.setBackground(box(BAD, 12));
        wipe.setPadding(dp(12), dp(14), dp(12), dp(14));
        wipe.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                new AlertDialog.Builder(LearnedPage.this)
                        .setTitle("امسح كل الشاشات؟")
                        .setMessage("هيمسح " + Maps.count(LearnedPage.this) + " شاشة، وأي أمر محتاجها هيقف ويقول إنه مش عارف الشاشة.")
                        .setPositiveButton("امسح الكل", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) {
                                Maps.wipe(LearnedPage.this);
                                Trail.add(LearnedPage.this, "المستخدم مسح كل الشاشات المتعلمة");
                                render();
                            }
                        })
                        .setNegativeButton("إلغاء", null)
                        .show();
            }
        });
        list.addView(wipe, lp(0, dp(18)));
    }

    private LinearLayout.LayoutParams lp(int top, int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = top;
        p.bottomMargin = bottom;
        return p;
    }
}
