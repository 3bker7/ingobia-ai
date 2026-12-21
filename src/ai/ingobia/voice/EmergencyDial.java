package ai.ingobia.voice;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.telephony.TelephonyManager;

import java.util.List;

/**
 * The number to call for an emergency, from the phone's own country - never from this code.
 *
 * <p>Main's ruling, 21 December: 123 is an ambulance in Egypt and nothing outside it, and a wrong emergency number in an
 * emergency is worse than no number. So the number comes from Android's own emergency-number database (the platform's
 * {@code emergencyNumberList}, built from the country of the SIM or the network), and Egypt keeps the numbers that were
 * checked against official sources (ambulance 123, fire 180, police 122, general 112) because that is Ahmed's country.
 *
 * <p>When the country is unknown or the platform cannot name a number, this class returns "" and the app does not guess:
 * it offers the system's emergency screen ({@link Intent#ACTION_DIAL} with no number), which is the component that knows.
 */
public final class EmergencyDial {

    private EmergencyDial() { }

    /** Egypt's numbers live in {@link EmergencySay#egypt} so the rule stays pure and testable. */
    static String egypt(String kind) { return EmergencySay.egypt(kind); }

    /** The country the phone is in, as the platform reports it: the network first, the SIM second. */
    static String country(Context c) {
        try {
            TelephonyManager tm = (TelephonyManager) c.getSystemService(Context.TELEPHONY_SERVICE);
            if (tm == null) return "";
            String net = tm.getNetworkCountryIso();
            if (net != null && net.length() > 0) return net.toUpperCase(java.util.Locale.ROOT);
            String sim = tm.getSimCountryIso();
            return sim == null ? "" : sim.toUpperCase(java.util.Locale.ROOT);
        } catch (Throwable t) {
            return "";
        }
    }

    /**
     * The number for this kind of emergency on this phone, or "" when the phone cannot say - in which case the app opens
     * the system's emergency screen instead of dialling a number it made up.
     */
    public static String numberFor(Context c, String kind) {
        if (kind == null || kind.length() == 0) return "";
        String cc = country(c);
        if ("EG".equals(cc)) return egypt(kind);
        // the platform's own list, when this Android has one (29 and up): it carries the service categories. The map is
        // keyed by subscription, and a phone with two SIMs has one entry per SIM.
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                TelephonyManager tm = (TelephonyManager) c.getSystemService(Context.TELEPHONY_SERVICE);
                if (tm != null) {
                    java.util.Map<Integer, List<android.telephony.emergency.EmergencyNumber>> all = tm.getEmergencyNumberList();
                    if (all != null) {
                        int want = EmergencySay.FIRE.equals(kind)
                                ? android.telephony.emergency.EmergencyNumber.EMERGENCY_SERVICE_CATEGORY_FIRE_BRIGADE
                                : EmergencySay.POLICE.equals(kind)
                                ? android.telephony.emergency.EmergencyNumber.EMERGENCY_SERVICE_CATEGORY_POLICE
                                : EmergencySay.AMBULANCE.equals(kind)
                                ? android.telephony.emergency.EmergencyNumber.EMERGENCY_SERVICE_CATEGORY_AMBULANCE
                                : android.telephony.emergency.EmergencyNumber.EMERGENCY_SERVICE_CATEGORY_UNSPECIFIED;
                        for (List<android.telephony.emergency.EmergencyNumber> list : all.values()) {
                            if (list == null) continue;
                            for (android.telephony.emergency.EmergencyNumber n : list) {
                                if (n == null || n.getNumber() == null || n.getNumber().length() == 0) continue;
                                java.util.List<Integer> cats = n.getEmergencyServiceCategories();
                                if (cats != null && cats.contains(Integer.valueOf(want))) return n.getNumber();
                            }
                        }
                        for (List<android.telephony.emergency.EmergencyNumber> list : all.values()) {
                            if (list == null) continue;
                            for (android.telephony.emergency.EmergencyNumber n : list) {
                                if (n != null && n.getNumber() != null && n.getNumber().length() > 0) return n.getNumber();
                            }
                        }
                    }
                }
            }
        } catch (Throwable t) {
            // an old platform or a refused permission: fall through to the emergency screen
        }
        return "";
    }

    /** The system's own emergency screen, with no number filled in: the phone knows its numbers, this app does not. */
    public static void openEmergencyDialer(Context c) {
        Intent i = new Intent(Intent.ACTION_DIAL);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        c.startActivity(i);
    }

    /** A real call, used only after his explicit yes. */
    public static void dial(Context c, String number) {
        Intent i = new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(number)));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        c.startActivity(i);
    }
}
