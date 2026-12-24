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

    private VoiceEngine voice;
    private TextView micBtn;
    private LinearLayout turns;
    private ScrollView scroll;
    private EditText input;
    private final Records.Press press = new Records.Press();

    /** His font size, wrapped around this screen's context (item 12, 19 December). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(FontScale.wrap(base));
    }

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

        // the microphone sits in the same bar, and what it hears lands in the box first: he sees what was heard
        // and can fix it before anything is written (Ahmed, 16 December)
        micBtn = new TextView(this);
        micBtn.setText("مايك");
        micBtn.setTextSize(16);
        micBtn.setTextColor(INK);
        micBtn.setGravity(Gravity.CENTER);
        GradientDrawable mb = new GradientDrawable();
        mb.setShape(GradientDrawable.RECTANGLE);
        mb.setCornerRadius(dp(18));
        mb.setColor(0xFFFFFDF8);
        mb.setStroke(dp(1), BORDER);
        micBtn.setBackground(mb);
        micBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { toggleMic(); }
        });
        micBtn.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams micLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(56));
        micLp.leftMargin = dp(8);
        row.addView(micBtn, micLp);
        col.addView(row, new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT));

        Home.face(col, false);
        return col;
    }

    /** The microphone in the chat: what he says becomes the same turn a typed sentence makes. */
    private void toggleMic() {
        if (voice == null) {
            voice = new VoiceEngine(this, new VoiceEngine.Listener() {
                public void onListening(final boolean listening) {
                    runOnUiThread(new Runnable() {
                        public void run() {
                            micBtn.setText(listening ? "بسمعك" : "مايك");
                        }
                    });
                }
                public void onResults(final List<String> candidates) {
                    runOnUiThread(new Runnable() {
                        public void run() {
                            micBtn.setText("مايك");
                            if (candidates == null || candidates.isEmpty()) { say(SpendChat.HEARD_NOTHING, false); return; }
                            // his words land in the box: he reads them, fixes them if the ear got them wrong, and
                            // only then does «سجل» write anything
                            input.setText(candidates.get(0));
                            input.setSelection(input.getText() == null ? 0 : input.getText().length());
                            input.requestFocus();
                        }
                    });
                }
                public void onProblem(final String message) {
                    runOnUiThread(new Runnable() {
                        public void run() {
                            micBtn.setText("مايك");
                            say(message, false);
                        }
                    });
                }
                public void onPartial(String text) { }
                public void onStage(String stage) { }
            });
            voice.setLanguage("ar-EG");
        }
        voice.start();
    }

    /** One spoken or typed sentence, handled exactly the same way. */
    private void take(String said) {
        if (said == null || said.trim().length() == 0) { say(SpendChat.HEARD_NOTHING, false); return; }
        say(said, true);
        // the same movement twice: a yes writes it again (two coffees are two coffees), anything else drops it and the
        // sentence is read as what it is (main's rule, 21 December)
        if (SpendChat.repeatWaiting()) {
            if (Yes.commit(said)) {
                Records.Plan again = SpendChat.again(System.currentTimeMillis());
                if (again != null) {
                    String wrote = press.run(again, "spend-chat", RecordStore.of(this));
                    SpendChat.saved(said, again, System.currentTimeMillis());
                    say(wrote.startsWith("مفيش") || wrote.startsWith("في سطر") ? wrote
                            : SpendChat.savedLine(said, again), false);
                    return;
                }
            }
            SpendChat.clearRepeat();
        }
        // a correction lands on the newest row before anything else reads the sentence (main, 23 December):
        // «لأ، ١٥ مش ٥٠» changes the row he just made, and it never becomes a second row
        java.util.List<String> rows = null;
        try { rows = RecordStore.read(this); } catch (Throwable ignored) { }
        // «خلص القسط»: the plan stops, the months already made stay (main, 23 December)
        java.util.List<String> stop = Dues.stop(rows, said);
        if (!stop.isEmpty()) {
            boolean all = true;
            for (int i = 0; i < stop.size(); i++) all = RecordStore.drop(this, stop.get(i)) && all;
            say(all ? "وقف القسط. الشهور اللي فاتت فضلت عليك." : "مش لاقي القسط. مفيش حاجة اتغيرت", false);
            return;
        }
        // the month's own debt is made here, once, with the key that stops it being made twice
        try {
            java.util.List<String> fresh = Dues.roll(rows, System.currentTimeMillis());
            for (int i = 0; i < fresh.size(); i++) RecordStore.of(this).write(fresh.get(i));
            if (!fresh.isEmpty()) rows = RecordStore.read(this);
        } catch (Throwable ignored) { }
        SpendChat.Fix fix = SpendChat.fix(said, rows);
        if (fix != null) {
            if (!fix.ok) { say(fix.reply, false); return; }
            boolean done = fix.newLine == null
                    ? RecordStore.drop(this, fix.oldLine)
                    : RecordStore.replace(this, fix.oldLine, fix.newLine);
            say(done ? fix.reply : "مش لاقي الحركة اللي تصححها. مفيش حاجة اتغيرت", false);
            return;
        }
        // «دفعتها»: the bill he owes becomes the expense that left, in the same row (main, 23 December)
        BillPay.Out paid = SpendChat.paid(said, rows);
        if (paid != null) {
            if (!paid.ok) { say(paid.reply, false); return; }
            boolean done = RecordStore.replace(this, paid.oldLine, paid.newLine);
            say(done ? paid.reply : "مش لاقي الفاتورة دي. مفيش حاجة اتغيرت", false);
            return;
        }
        // «فاضل عليّ كام؟»: what he owes, on its own, before anything reads the sentence as spending (main, 23 December)
        String owed = SpendChat.owed(said, rows);
        if (owed != null) { say(owed, false); return; }
        SpendChat.Turn turn = SpendChat.turn(said, ledgerLine());
        if (!turn.saves()) { say(turn.reply, false); return; }
        if (SpendChat.needsPreview(turn.plan)) {
            // a list is shown before it is written: the lines, then one press
            say(turn.plan.describe(), false);
            offerSave(turn.plan, said);
            return;
        }
        // his sentence back, with what was written: main's rule, 21 December
        String wrote = press.run(turn.plan, "spend-chat", RecordStore.of(this));
        if (!wrote.startsWith("مفيش") && !wrote.startsWith("في سطر")) SpendChat.saved(said, turn.plan, System.currentTimeMillis());
        say(wrote.startsWith("مفيش") || wrote.startsWith("في سطر") ? wrote : SpendChat.savedLine(said, turn.plan), false);
    }

    /** The one press that writes a list he has just seen. */
    private void offerSave(final Records.Plan plan, final String said) {
        final TextView save = new TextView(this);
        save.setText("سجلهم");
        save.setTextSize(18);
        save.setTextColor(0xFFFFFFFF);
        save.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(18));
        g.setColor(INK);
        save.setBackground(g);
        save.setPadding(dp(22), dp(10), dp(22), dp(10));
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                save.setEnabled(false);
                String wrote = press.run(plan, "spend-chat", RecordStore.of(SpendChatPage.this));
                if (!wrote.startsWith("مفيش") && !wrote.startsWith("في سطر")) SpendChat.saved(said, plan, System.currentTimeMillis());
                say(wrote.startsWith("مفيش") || wrote.startsWith("في سطر") ? wrote : SpendChat.savedLine(said, plan), false);
                save.setVisibility(View.GONE);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        lp.gravity = Gravity.START;
        turns.addView(save, lp);
        Home.face(save, false);
        scroll.post(new Runnable() {
            public void run() { scroll.fullScroll(View.FOCUS_DOWN); }
        });
    }

    @Override protected void onPause() {
        super.onPause();
        try { if (voice != null) voice.stop(); } catch (Throwable ignored) { }
    }

    /** One turn: his words, then either a question, what is recorded, or «سجلت» after the write. */
    private void submit() {
        String said = input.getText() == null ? "" : input.getText().toString().trim();
        if (said.length() == 0) { say(SpendChat.HEARD_NOTHING, false); return; }
        input.setText("");
        take(said);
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
