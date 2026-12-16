package ai.ingobia.voice;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * The chat inside «عالم إنجوبيا»: he types or says what he spent, the app writes it into the same records the
 * sections read from, and «سجلت» appears only after the row is really there.
 */
public final class SpendChatPage extends Activity {

    private static final int CREAM = 0xFFF6F2EA;
    private static final int INK = 0xFF17130F;
    private static final int MUTED = 0xFF6E655A;
    private static final int BORDER = 0xFFDED4C3;
    private static final int CARD = 0xFFFFFDF8;

    private LinearLayout turns;
    private ScrollView scroll;
    private EditText input;
    private final Records.Press press = new Records.Press();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(build());
        say(SpendChat.NOT_MONEY.length() > 0
                ? "اكتب اللي دفعته وأنا أسجله — مثلاً «دفعت ٢٠ مواصلات ٢٦ أكل»"
                : "", false);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private View build() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        col.setBackgroundColor(CREAM);
        col.setPadding(dp(18), dp(20), dp(18), dp(14));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("اكتب لي اللي دفعته");
        title.setTextSize(24);
        title.setTextColor(INK);
        title.setGravity(Gravity.CENTER);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView back = new TextView(this);
        back.setText("›");
        back.setTextSize(20);
        back.setTextColor(INK);
        back.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(CARD);
        bg.setStroke(dp(1), BORDER);
        back.setBackground(bg);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        head.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));
        col.addView(head, new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT));

        scroll = new ScrollView(this);
        turns = new LinearLayout(this);
        turns.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(turns, new ViewGroup.LayoutParams(-1, -2));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, 0, 1f);
        slp.topMargin = dp(10);
        col.addView(scroll, slp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        input = new EditText(this);
        input.setTextSize(18);
        input.setHint("دفعت ٢٠ مواصلات");
        input.setSingleLine(true);
        input.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        GradientDrawable ib = new GradientDrawable();
        ib.setShape(GradientDrawable.RECTANGLE);
        ib.setCornerRadius(dp(18));
        ib.setColor(CARD);
        ib.setStroke(dp(1), BORDER);
        input.setBackground(ib);
        input.setPadding(dp(14), dp(10), dp(14), dp(10));
        row.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView send = new TextView(this);
        send.setText("سجل");
        send.setTextSize(18);
        send.setTextColor(0xFFFFFFFF);
        send.setGravity(Gravity.CENTER);
        GradientDrawable sb = new GradientDrawable();
        sb.setShape(GradientDrawable.RECTANGLE);
        sb.setCornerRadius(dp(18));
        sb.setColor(INK);
        send.setBackground(sb);
        send.setPadding(dp(20), dp(10), dp(20), dp(10));
        send.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { submit(); }
        });
        LinearLayout.LayoutParams sendLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sendLp.leftMargin = dp(8);
        row.addView(send, sendLp);
        col.addView(row, new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT));

        Home.face(col, false);
        return col;
    }

    /** One turn: his words, then either a question, what is recorded, or «سجلت» after the write. */
    private void submit() {
        String said = input.getText() == null ? "" : input.getText().toString().trim();
        if (said.length() == 0) { say(SpendChat.HEARD_NOTHING, false); return; }
        input.setText("");
        say(said, true);
        SpendChat.Turn turn = SpendChat.turn(said, ledgerLine());
        if (!turn.saves()) { say(turn.reply, false); return; }
        // the rows are written here, and only what the store really took is counted
        String result = press.run(turn.plan, "spend-chat", RecordStore.of(this));
        say(result, false);
    }

    /** What is already recorded, in one line, for «مصاريفي كام». */
    private String ledgerLine() {
        try {
            List<String> rows = RecordStore.read(this);
            Records.Ledger l = Records.Ledger.of(rows);
            return l.say();
        } catch (Throwable t) {
            return "";
        }
    }

    /** A turn in the chat: his words on one side, the app's answer on the other. */
    private void say(String text, boolean mine) {
        if (text == null || text.trim().length() == 0) return;
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(mine ? 18 : 17);
        t.setTextColor(mine ? 0xFFFFFFFF : INK);
        t.setPadding(dp(14), dp(10), dp(14), dp(10));
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(18));
        g.setColor(mine ? INK : CARD);
        if (!mine) g.setStroke(dp(1), BORDER);
        t.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        lp.gravity = mine ? Gravity.END : Gravity.START;
        turns.addView(t, lp);
        Home.face(t, false);
        scroll.post(new Runnable() {
            public void run() { scroll.fullScroll(View.FOCUS_DOWN); }
        });
    }
}
