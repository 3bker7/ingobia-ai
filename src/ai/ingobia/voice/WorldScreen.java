package ai.ingobia.voice;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/**
 * «عالم إنجوبيا»: the eight sections in big squares, a thin line icon and a big name, nothing else.
 *
 * <p>The design is Ahmed's, 16 December: cream #F6F2EA, black #17130F, big Arabic type, wide spacing, no shadows
 * and no extra colours. The rule from the twelfth still holds: nothing here writes. A money square opens the list
 * of its own rows, and a square that names another app opens that app.
 */
public class WorldScreen extends Activity {

    private static final int CREAM = 0xFFF6F2EA, INK = 0xFF17130F, CARD = 0xFFFFFDF8, LINE = 0xFFE4DCCB;

    /** His font size, wrapped around this screen's context (item 12, 19 December). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(FontScale.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(build());
        Notice.waiting();
    }

    private View build() {
        ScrollView scroll = buildCol();
        Home.face(scroll, false);
        return scroll;
    }

    private ScrollView buildCol() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(CREAM);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        col.setPadding(dp(20), dp(30), dp(20), dp(28));
        scroll.addView(col, new ViewGroup.LayoutParams(-1, -2));

        // the title row: the name, and one round way back on the far side
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("عالم إنجوبيا");
        title.setTextColor(INK);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        head.addView(roundBack());
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(head, new LinearLayout.LayoutParams(-1, -2));

        // the eight squares: money first on the right, then the apps, then the two tools
        List<Sections2.Section> shown = Sections2.shown(Records.Ledger.of(RecordStore.read(this)).lines);
        String bills = keyFor(shown, "فواتير"), wallet = keyFor(shown, "مصاريف"), inst = keyFor(shown, "أقساط");

        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(0, dp(22), 0, 0);
        // the right-hand column of the design, then the left: مصاريفي is top-right, فواتيري top-left. The pairs are
        // written in that order because the render showed the layout direction not reversing the row.
        // mirrored to the design: the render showed the first entry landing on the left, so the right-hand column
        // of the design is written second here. Right-hand column: مصاريفي، أقساطي، واتساب، الوقت.
        String[][] tiles = {
            {"فواتيري", "bill"}, {"مصاريفي", "wallet"},
            {"يوتيوب", "play"}, {"أقساطي", "cal"},
            {"فيسبوك", "face"}, {"واتساب", "chat"},
            {"حاسبة", "calc"}, {"الوقت", "clock"},
        };
        for (int i = 0; i < tiles.length; i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            for (int k = i; k < i + 2 && k < tiles.length; k++) {
                final String name = tiles[k][0], icon = tiles[k][1];
                View card = card(name, icon, new View.OnClickListener() {
                    public void onClick(View v) { go(name, icon, bills, wallet, inst); }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(113), 1f);
                lp.leftMargin = dp(6);
                lp.rightMargin = dp(6);
                row.addView(card, lp);
            }
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
            rl.topMargin = dp(10);
            grid.addView(row, rl);
        }
        col.addView(grid);

        // THE ONE NUMBER ABOUT HIM (main, 24 December): how much of his own speech the app read on its own, counted on
        // the phone from his own sentences. The line does not exist until there is something of his to count, and no
        // other number stands in for it.
        TallyStore.load(this);
        String tally = Tally.line();
        if (tally.length() > 0) {
            TextView t = new TextView(this);
            t.setText(tally);
            t.setTextColor(INK);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            t.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-1, -2);
            tl.topMargin = dp(18);
            col.addView(t, tl);
        }

        // under the money squares, the way to say what he spent: the chat that understands and records it
        TextView chat = new TextView(this);
        chat.setText("اكتب لي اللي دفعته");
        chat.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        chat.setTextColor(INK);
        chat.setGravity(Gravity.CENTER);
        android.graphics.drawable.GradientDrawable cb = new android.graphics.drawable.GradientDrawable();
        cb.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        cb.setCornerRadius(dp(22));
        cb.setColor(0xFFFFFDF8);
        cb.setStroke(dp(1), 0xFFDED4C3);
        chat.setBackground(cb);
        chat.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try { startActivity(new android.content.Intent(WorldScreen.this, SpendChatPage.class)); }
                catch (Throwable t) { }
            }
        });
        LinearLayout.LayoutParams chatLp = new LinearLayout.LayoutParams(-1, dp(84));
        chatLp.topMargin = dp(16);
        col.addView(chat, chatLp);
        return scroll;
    }

    /** Which square opens which list, in his words. */
    private static String keyFor(List<Sections2.Section> shown, String word) {
        for (int i = 0; i < shown.size(); i++) {
            if (shown.get(i).name.indexOf(word) >= 0) return shown.get(i).key;
        }
        return "";
    }

    private void go(String name, String icon, String bills, String wallet, String inst) {
        String key = "";
        if ("فواتيري".equals(name)) key = bills;
        else if ("مصاريفي".equals(name)) key = wallet;
        else if ("أقساطي".equals(name)) key = inst;
        if (key.length() > 0) { startActivity(RecordList.intent(this, key)); return; }
        String pkg = "";
        if ("واتساب".equals(name)) pkg = "com.whatsapp";
        else if ("فيسبوك".equals(name)) pkg = "com.facebook.katana";
        else if ("يوتيوب".equals(name)) pkg = "com.google.android.youtube";
        else if ("حاسبة".equals(name)) pkg = "com.google.android.calculator";
        else if ("الوقت".equals(name)) pkg = "com.google.android.deskclock";
        Intent launch = pkg.length() == 0 ? null : getPackageManager().getLaunchIntentForPackage(pkg);
        if (launch != null) { try { startActivity(launch); return; } catch (Throwable t) { } }
        // a square that cannot do its job says so instead of going quiet
        Toast.makeText(this, "«" + name + "» مش لاقي تطبيقه على التليفون ده", Toast.LENGTH_LONG).show();
    }

    private View card(String name, String icon, View.OnClickListener click) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(22));
        bg.setColor(CARD);
        bg.setStroke(dp(1), LINE);
        box.setBackground(bg);
        box.setOnClickListener(click);
        box.addView(new LineIcon(this, icon), new LinearLayout.LayoutParams(dp(46), dp(46)));
        TextView t = new TextView(this);
        t.setText(name);
        t.setTextColor(INK);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 23);
        t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(12), 0, 0);
        box.addView(t);
        return box;
    }

    private View roundBack() {
        TextView t = new TextView(this);
        t.setText("‹");
        t.setTextColor(INK);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        t.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(CARD);
        bg.setStroke(dp(1), LINE);
        t.setBackground(bg);
        t.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { finish(); } });
        t.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        return t;
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    /** The eight marks, drawn as one thin black line: no image files, no colour, no fill. */
    static final class LineIcon extends View {
        private final String kind;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        LineIcon(android.content.Context c, String kind) {
            super(c);
            this.kind = kind;
            p.setStyle(Paint.Style.STROKE);
            p.setColor(INK);
            p.setStrokeWidth(dp(2.2f));
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
        }

        private float dp(float v) {
            return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), x = w * 0.16f, y = h * 0.16f, rw = w * 0.68f, rh = h * 0.68f;
            RectF box = new RectF(x, y, x + rw, y + rh);
            if ("wallet".equals(kind)) {
                c.drawRoundRect(box, dp(5), dp(5), p);
                c.drawLine(x, y + rh * 0.34f, x + rw, y + rh * 0.34f, p);
                c.drawCircle(x + rw * 0.74f, y + rh * 0.64f, dp(2.2f), p);
            } else if ("bill".equals(kind)) {
                Path path = new Path();
                path.moveTo(x, y);
                path.lineTo(x + rw, y);
                path.lineTo(x + rw, y + rh);
                for (int i = 1; i <= 6; i++) {
                    float px = x + rw - (rw / 6f) * i;
                    path.lineTo(px, y + rh - (i % 2 == 0 ? dp(6) : 0));
                }
                path.close();
                c.drawPath(path, p);
                c.drawLine(x + rw * 0.22f, y + rh * 0.34f, x + rw * 0.78f, y + rh * 0.34f, p);
                c.drawLine(x + rw * 0.22f, y + rh * 0.56f, x + rw * 0.6f, y + rh * 0.56f, p);
            } else if ("cal".equals(kind)) {
                c.drawRoundRect(box, dp(4), dp(4), p);
                c.drawLine(x, y + rh * 0.3f, x + rw, y + rh * 0.3f, p);
                c.drawLine(x + rw * 0.3f, y - dp(3), x + rw * 0.3f, y + dp(6), p);
                c.drawLine(x + rw * 0.7f, y - dp(3), x + rw * 0.7f, y + dp(6), p);
                c.drawCircle(x + rw * 0.5f, y + rh * 0.62f, dp(3.2f), p);
            } else if ("play".equals(kind)) {
                c.drawRoundRect(box, dp(9), dp(9), p);
                Path tri = new Path();
                tri.moveTo(x + rw * 0.42f, y + rh * 0.33f);
                tri.lineTo(x + rw * 0.42f, y + rh * 0.67f);
                tri.lineTo(x + rw * 0.68f, y + rh * 0.5f);
                tri.close();
                c.drawPath(tri, p);
            } else if ("chat".equals(kind)) {
                c.drawCircle(w / 2f, h / 2f - dp(1), w * 0.34f, p);
                Path tail = new Path();
                tail.moveTo(w * 0.3f, h * 0.72f);
                tail.lineTo(w * 0.2f, h * 0.86f);
                tail.lineTo(w * 0.38f, h * 0.8f);
                c.drawPath(tail, p);
                c.drawCircle(w * 0.42f, h * 0.46f, dp(1.6f), p);
                c.drawCircle(w * 0.5f, h * 0.46f, dp(1.6f), p);
                c.drawCircle(w * 0.58f, h * 0.46f, dp(1.6f), p);
            } else if ("face".equals(kind)) {
                c.drawCircle(w / 2f, h / 2f, w * 0.34f, p);
                c.drawLine(w * 0.54f, h * 0.66f, w * 0.54f, h * 0.36f, p);
                c.drawLine(w * 0.54f, h * 0.36f, w * 0.44f, h * 0.36f, p);
                c.drawLine(w * 0.54f, h * 0.5f, w * 0.68f, h * 0.5f, p);
            } else if ("calc".equals(kind)) {
                c.drawRoundRect(box, dp(5), dp(5), p);
                c.drawLine(x + rw * 0.2f, y + rh * 0.26f, x + rw * 0.8f, y + rh * 0.26f, p);
                for (int row = 0; row < 2; row++) {
                    for (int col = 0; col < 3; col++) {
                        c.drawCircle(x + rw * (0.28f + col * 0.22f), y + rh * (0.52f + row * 0.22f), dp(2f), p);
                    }
                }
            } else {
                c.drawCircle(w / 2f, h / 2f, w * 0.34f, p);
                c.drawLine(w / 2f, h * 0.3f, w / 2f, h / 2f, p);
                c.drawLine(w / 2f, h / 2f, w * 0.66f, h * 0.58f, p);
            }
        }
    }
}
