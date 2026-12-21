package ai.ingobia.voice;

import android.Manifest;
import android.app.Activity;
import android.app.AppOpsManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * The «اختبر نفسك» screen: one press, the app runs every check it can run without his hands.
 *
 * <p>Main's instruction, 21 December. It reads and shows only - no call, no send, no setting changed - and each line
 * is one of three words he already knows: «تمام»، «لأ»، «محتاج إذن».
 */
public class SelfCheckPage extends Activity {

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(FontScale.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        List<SelfCheck.Row> rows = SelfCheck.all(
                contactCount(), contactsAllowed(),
                EmergencyDial.country(this), EmergencyDial.numberFor(this, EmergencySay.AMBULANCE),
                micAllowed(), usageAllowed(), Build.VERSION.RELEASE, "واتساب", hasApp("com.whatsapp"));

        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(0xFFF6F0E4);
        sc.setFillViewport(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        col.setPadding(dp(18), dp(24), dp(18), dp(24));

        TextView title = new TextView(this);
        title.setText(SelfCheck.TITLE);
        title.setTextSize(26);
        title.setTextColor(0xFF23301F);
        col.addView(title);

        TextView sum = new TextView(this);
        sum.setText(SelfCheck.summary(rows));
        sum.setTextSize(18);
        sum.setTextColor(0xFF3B4A33);
        sum.setPadding(0, dp(8), 0, dp(14));
        col.addView(sum);

        for (int i = 0; i < rows.size(); i++) {
            SelfCheck.Row r = rows.get(i);
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.VERTICAL);
            line.setBackgroundColor(0xFFFFFFFF);
            line.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(10);
            line.setLayoutParams(lp);

            TextView head = new TextView(this);
            head.setText(r.what + " — " + r.state);
            head.setTextSize(19);
            head.setTextColor(SelfCheck.OK.equals(r.state) ? 0xFF1B5E20
                    : SelfCheck.NEEDS.equals(r.state) ? 0xFF8D6E00 : 0xFF8E2A2A);
            line.addView(head);

            TextView body = new TextView(this);
            body.setText(r.line);
            body.setTextSize(17);
            body.setTextColor(0xFF33402E);
            body.setPadding(0, dp(4), 0, 0);
            line.addView(body);

            col.addView(line);
        }

        TextView under = new TextView(this);
        under.setText(SelfCheck.UNDER);
        under.setTextSize(15);
        under.setTextColor(0xFF5B5B4E);
        under.setGravity(Gravity.CENTER);
        under.setPadding(0, dp(10), 0, dp(10));
        col.addView(under);

        sc.addView(col);
        setContentView(sc);
        SafeLog.add("SELFCHECK", "OPEN", SelfCheck.summary(rows));
    }

    // ---- the checks: each one reads, and none of them acts ------------------------------------------------------

    private boolean contactsAllowed() {
        return checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED;
    }

    private int contactCount() {
        if (!contactsAllowed()) return 0;
        try {
            return Contacts.all(this).size();
        } catch (Throwable t) {
            return 0;
        }
    }

    private boolean micAllowed() {
        return checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    /** The usage-access permission is granted in the phone's settings, not by a dialog: it is read, never requested here. */
    private boolean usageAllowed() {
        try {
            AppOpsManager ops = (AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
            if (ops == null) return false;
            int mode = Build.VERSION.SDK_INT >= 29
                    ? ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(),
                        getPackageName())
                    : ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(),
                        getPackageName());
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean hasApp(String pkg) {
        try {
            return getPackageManager().getLaunchIntentForPackage(pkg) != null;
        } catch (Throwable t) {
            return false;
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
