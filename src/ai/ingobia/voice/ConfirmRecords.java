package ai.ingobia.voice;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * The records he said, on one screen, before anything is written.
 *
 * Every line is shown in his words with its amount, and every line can be changed on its own: tap «تعديل»,
 * say the amount again, and the line is marked as edited so the record keeps what he actually said next to
 * what was saved. The save button is dead while any line is missing an amount or a word, so a press can
 * never save half a sentence, and one press writes every line once and no line twice.
 *
 * Nothing here invents anything. The amounts came from the sentence, the words are his, and the only thing
 * this screen adds is his chance to correct both before they become money in a record.
 */
public class ConfirmRecords extends Activity {

    public static final String EXTRA_ID = "id";
    public static final String EXTRA_PLAN = "plan";
    /** What was read off the screen, word for word, when that is where the plan came from. */
    public static final String EXTRA_READ = "read_text";
    /** Which rung produced this reading, so a wrong number can be traced to the route that made it. */
    public static final String EXTRA_ROUTE = "read_route";

    /** The caller's way in, the same shape as ConfirmAssist's: a service starts an activity with extras. */
    public static Intent intent(android.content.Context c, Records.Plan plan, String id) {
        Intent i = new Intent(c, ConfirmRecords.class);
        i.putExtra(EXTRA_ID, id);
        i.putExtra(EXTRA_MEASURE, ListeningService.measuring);
        i.putExtra(EXTRA_PLAN, plan == null ? "" : plan.encode());
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return i;
    }

    /** Set by the service while a measurement run drives the app: the rows are printed for the run to read. */
    public static final String EXTRA_MEASURE = "measure_rows";

    private Records.Plan plan;
    private final Records.Press press = new Records.Press();
    private final java.util.List<TextView> lineViews = new java.util.ArrayList<TextView>();
    private TextView title;
    private TextView go;
    private boolean done;

    /** His font size, wrapped around this screen's context (item 12, 19 December). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(FontScale.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Intent in = getIntent();
        String encoded = in == null ? "" : in.getStringExtra(EXTRA_PLAN);
        plan = Records.Plan.decode(encoded);
        if (plan == null || plan.empty()) { finish(); return; }
        setContentView(build());
        Notice.waiting();
        Speak.say(this, plan.headline());
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private GradientDrawable box(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private View build() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#101418"));
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(dp(20), dp(28), dp(20), dp(24));
        scroll.addView(outer, new ViewGroup.LayoutParams(-1, -2));

        title = new TextView(this);
        title.setTextColor(Color.WHITE);
        title.setTextSize(22);
        title.setGravity(Gravity.CENTER);
        outer.addView(title);

        /* اللي اتقري من الشاشة بيتعرض قبل السطور: هو اللي بيحكم على الرقم اللي تحت، ومن غير ما يشوفه
           مايقدرش يعرف إذا كان المبلغ صح ولا الرقم اللي جنبه. */
        String read = getIntent() == null ? "" : getIntent().getStringExtra(EXTRA_READ);
        if (read != null && read.length() > 0) {
            TextView from = new TextView(this);
            String route = getIntent().getStringExtra(EXTRA_ROUTE);
            String where = route == null || route.length() == 0 ? "الشاشة" : route;
            from.setText("اللي قريته من " + where + ": " + ReadScreen.preview(read, 4, 40));
            from.setTextColor(Color.parseColor("#B8BEC6"));
            from.setTextSize(18);
            from.setGravity(Gravity.CENTER);
            from.setPadding(0, dp(10), 0, dp(6));
            outer.addView(from);
        }

        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        outer.addView(rows);
        for (int i = 0; i < plan.lines.size(); i++) addRow(rows, i);

        go = new TextView(this);
        go.setTextColor(Color.WHITE);
        go.setTextSize(24);
        go.setGravity(Gravity.CENTER);
        go.setPadding(0, dp(18), 0, dp(18));
        go.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { save(); }
        });
        LinearLayout.LayoutParams goLp = new LinearLayout.LayoutParams(-1, -2);
        goLp.topMargin = dp(14);
        outer.addView(go, goLp);

        TextView no = new TextView(this);
        no.setText("إلغاء");
        no.setTextColor(Ink.CANCEL_DARK);
        no.setMinHeight(dp(88));
        GradientDrawable cancelBg = new GradientDrawable();
        cancelBg.setShape(GradientDrawable.RECTANGLE);
        cancelBg.setCornerRadius(dp(18));
        cancelBg.setColor(Color.TRANSPARENT);
        cancelBg.setStroke(dp(2), Ink.CANCEL_DARK);
        no.setBackground(cancelBg);
        no.setTextSize(20);
        no.setGravity(Gravity.CENTER);
        no.setPadding(0, dp(16), 0, dp(8));
        no.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                done = true;
                Notice.result("مفيش حاجة اتسجلت");
                finish();
            }
        });
        outer.addView(no);

        refresh();
        return scroll;
    }

    /** One line on the screen: what it is, and its own edit button. The text is set in refresh(). */
    private void addRow(LinearLayout parent, final int at) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(10), 0, dp(10));

        TextView text = new TextView(this);
        text.setTextSize(20);
        row.addView(text, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView edit = new TextView(this);
        edit.setText("تعديل");
        edit.setTextColor(Color.parseColor("#8AB4F8"));
        edit.setTextSize(18);
        edit.setPadding(dp(12), 0, 0, 0);
        edit.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { editAmount(at); }
        });
        row.addView(edit);

        parent.addView(row);
        lineViews.add(text);
    }

    /** What is on the screen is always the plan: every line's text, and whether the press can go. */
    private void refresh() {
        boolean ready = plan.savable();
        title.setText(plan.headline());
        for (int i = 0; i < lineViews.size() && i < plan.lines.size(); i++) {
            Records.Line line = plan.lines.get(i);
            lineViews.get(i).setText((plan.lines.size() > 1 ? (i + 1) + ") " : "") + line.text()
                    + (line.edited ? "  (اتعدّل)" : ""));
            lineViews.get(i).setTextColor(line.sure()
                    ? Color.parseColor("#E8EAED") : Color.parseColor("#FFB74D"));
        }
        go.setText(ready ? "احفظ" : "كمّل السطور الأول");
        go.setEnabled(ready);
        go.setBackground(box(Color.parseColor(ready ? "#1E7B3C" : "#3A4148"), 16));
    }

    /** The one thing that stops a line being saved: its amount. */
    private void editAmount(final int at) {
        final Records.Line line = plan.lines.get(at);
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        if (line.piastres > 0) input.setText(pounds(line.piastres));
        new AlertDialog.Builder(this)
                .setTitle("المبلغ بكام؟")
                .setView(input)
                .setPositiveButton("تمام", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        long piastres = Records.amount(input.getText().toString().trim());
                        if (piastres > 0) plan.edit(at, line.withAmount(piastres));
                        refresh();
                    }
                })
                .setNegativeButton("سيبها", null)
                .show();
    }

    private void save() {
        if (done) {
            // a second press that reaches the button and is refused: without this line, "three rows" cannot be told
            // apart from "the second tap missed the button" (main's review, 21 December)
            android.util.Log.i("INGOBIA_STORE", "second press ignored");
            return;
        }
        if (!plan.savable()) { Notice.failed("في سطر ناقص — كمّل المبلغ"); return; }
        done = true;
        Intent in = getIntent();
        String id = in == null ? null : in.getStringExtra(EXTRA_ID);
        String said = press.run(plan, id, RecordStore.of(this));
        // how many rows the store holds after his press: the device run has to see the rows, not the sentence that
        // promised them (main's rule, 21 December). A code and a count, never a word of his.
        int rows = 0;
        java.util.List<String> stored = null;
        try { stored = RecordStore.read(this); rows = stored.size(); } catch (Throwable ignored) { }
        SafeLog.add("STORE", rows + "ROWS");
        // the count on its own line: the second-press question is answered by how many rows the store holds, not by
        // how many lines a log happens to have (main's review, 21 December)
        android.util.Log.i("INGOBIA_STORE", "count " + rows + " rows");
        // a measurement run reads the rows themselves, not a count: the amount and the item of every row in the
        // store after his press (main's rule, 21 December). This prints only while the app is being driven, and the
        // sentence is the run's own, not something he said.
        boolean measure = getIntent() != null && getIntent().getBooleanExtra(EXTRA_MEASURE, false);
        if (measure && stored != null) {
            for (int i = 0; i < stored.size(); i++) android.util.Log.i("INGOBIA_STORE", "row " + stored.get(i));
        }
        Notice.result(said);
        Speak.say(this, said);
        finish();
    }

    /** Whole pounds for the field he edits, with a fraction only when there is one. */
    private String pounds(long piastres) {
        long whole = piastres / 100;
        long rest = piastres % 100;
        return rest == 0 ? String.valueOf(whole) : whole + "." + (rest < 10 ? "0" : "") + rest;
    }
}
