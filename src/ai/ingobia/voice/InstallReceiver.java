package ai.ingobia.voice;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

/** Listens for the package installer's answer and says what happened. */
public class InstallReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context c, Intent i) {
        if (i == null) {
            Trail.add(c, "المثبّت رد برد فاضي");
            return;
        }
        int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, Integer.MIN_VALUE);
        String msg;
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = (Intent) i.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) {
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try { c.startActivity(confirm); } catch (Throwable t) {
                    Trail.add(c, "مش قادر أفتح شاشة الموافقة على التثبيت: " + t.getClass().getSimpleName());
                }
            }
            return;
        } else if (status == PackageInstaller.STATUS_SUCCESS) {
            msg = "اتحدّث";
            Profile.current(c);   // an install change is a reason to ask the phone again
            Trail.add(c, "التحديث اشتغل");
            try {
                Intent open = new Intent(c, Home.class);
                open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(open);
            } catch (Throwable t) {
                // the update landed and the app did not come back up in front of him: he would think it broke
                Toast.makeText(c, "التحديث اشتغل — افتح إنجوبيا من الأيقونة", Toast.LENGTH_LONG).show();
            }
        } else {
            String reason = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
            msg = "التحديث مكملش" + (reason == null ? "" : " (" + reason + ")");
            Trail.add(c, "التحديث مكملش — status=" + status + (reason == null ? "" : " " + reason));
        }
        Toast.makeText(c, msg, Toast.LENGTH_LONG).show();
    }
}
