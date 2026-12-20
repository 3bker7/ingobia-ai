import ai.ingobia.voice.Reminders;
import ai.ingobia.voice.ReminderFile;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Simulates Android's alarm key matching; does not run AlarmManager or a physical phone. */
public final class ReminderAlarmIdentityTest {
    static final long NOW = 1798000000000L, FIRST = NOW + 60000L, SECOND = FIRST + 100000L;
    static int passed;

    static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
        passed++;
    }

    static final class Fake implements Reminders.AlarmBackend {
        final Map<String, Reminders.Item> pending = new LinkedHashMap<String, Reminders.Item>();
        String disk;
        int legacyCancels, armCalls, failAtArm;
        boolean failSave;
        Fake(String disk) { this.disk = disk; }
        public void cancelLegacy(int code) {
            if (disk.contains("\t\n")) throw new AssertionError("retired old alarm before committing the new list");
            pending.remove("old:" + code); legacyCancels++;
        }
        public void cancel(Reminders.Item item) { pending.remove(item.alarmData()); }
        public void arm(Reminders.Item item) {
            if (++armCalls == failAtArm) throw new IllegalStateException("simulated arm failure");
            pending.put(item.alarmData(), item);
        }
        public void save() {
            if (failSave) throw new IllegalStateException("simulated save failure");
            disk = Reminders.encode();
        }
        Reminders.Item ring(Reminders.Item item) {
            Reminders.decode(disk);
            Reminders.Item active = pending.get(item.alarmData());
            if (active != null && active.at == item.at) pending.remove(item.alarmData());
            return Reminders.consume(item.id, item.at, item.at, this);
        }
    }

    public static void main(String[] args) throws IOException {
        String oldDisk = FIRST + "\tدوا\t\n" + SECOND + "\tالقسط\t\n";
        File active = File.createTempFile("ingobia-reminders", ".tsv");
        File backup = new File(active.getAbsolutePath() + ".before-alarm-id");
        File damagedBackup = new File(active.getAbsolutePath() + ".before-alarm-id.2");
        byte[] oldBytes = oldDisk.replace("\n", "\r\n").getBytes(StandardCharsets.UTF_8);
        try {
            ReminderFile.replace(active, oldBytes);
            String checked = ReminderFile.prepare(active);
            check(checked.equals(oldDisk.replace("\n", "\r\n")) && Arrays.equals(oldBytes, ReminderFile.read(backup)),
                  "backup is byte-identical, including CRLF and Arabic, before parsing and writing anything");
            byte[] corrupt = (oldDisk + "broken\n").getBytes(StandardCharsets.UTF_8);
            ReminderFile.replace(active, corrupt);
            boolean rejected = false;
            try { ReminderFile.prepare(active); } catch (IOException expected) { rejected = true; }
            check(rejected && Arrays.equals(corrupt, ReminderFile.read(active))
                    && Arrays.equals(corrupt, ReminderFile.read(damagedBackup)) && Arrays.equals(oldBytes, ReminderFile.read(backup)),
                  "malformed file is not changed and the first backup is not overwritten");
            byte[] invalidUtf8 = new byte[] {(byte) 0xc3, 0x28};
            ReminderFile.replace(active, invalidUtf8);
            rejected = false;
            try { ReminderFile.prepare(active); } catch (IOException expected) { rejected = true; }
            File encodingBackup = new File(active.getAbsolutePath() + ".before-alarm-id.3");
            try {
                check(rejected && Arrays.equals(invalidUtf8, ReminderFile.read(active))
                        && Arrays.equals(invalidUtf8, ReminderFile.read(encodingBackup)), "unreadable UTF-8 is preserved byte-for-byte");
            } finally { encodingBackup.delete(); }
            ReminderFile.replace(active, oldBytes);
            check(backup.delete() && backup.mkdir(), "fixture blocks the backup destination");
            rejected = false;
            try { ReminderFile.prepare(active); } catch (IOException expected) { rejected = true; }
            check(rejected && Arrays.equals(oldBytes, ReminderFile.read(active)), "failed backup leaves the old list active");
        } finally { active.delete(); backup.delete(); damagedBackup.delete(); }

        for (int failure = 0; failure < 2; failure++) {
            Reminders.decode(oldDisk);
            Fake failed = new Fake(oldDisk);
            Reminders.Item prior = Reminders.list().get(0);
            failed.pending.put("old:" + Reminders.legacyCode(prior.at), prior);
            if (failure == 0) failed.failAtArm = 2;
            else failed.failSave = true;
            boolean rejected = false;
            try { Reminders.reconcile(NOW, failed); } catch (IllegalStateException expected) { rejected = true; }
            check(rejected && failed.disk.equals(oldDisk) && failed.legacyCancels == 0 && failed.pending.size() == 1
                    && failed.pending.containsKey("old:" + Reminders.legacyCode(prior.at)) && Reminders.hasLegacy(),
                  "failed arm or commit leaves legacy disk and alarms untouched, removes trial alarms: " + failure);
        }

        Fake old = new Fake(oldDisk);
        Reminders.decode(oldDisk);
        Reminders.Item first = Reminders.list().get(0), second = Reminders.list().get(1);
        check(Reminders.legacyCode(first.at) == Reminders.legacyCode(second.at), "legacy collision is reproduced");
        old.pending.put("old:" + Reminders.legacyCode(first.at), first);
        old.pending.put("old:" + Reminders.legacyCode(second.at), second);
        check(old.pending.size() == 1, "the original identities cannot represent both alarms");
        Reminders.reconcile(NOW, old); // update in place; retain existing pending alarms and disk
        check(old.pending.size() == 2 && old.legacyCancels == 1 && !old.pending.containsKey("old:" + Reminders.legacyCode(first.at)),
              "the lingering old key is cancelled and both reminders have distinct new keys");
        Reminders.decode(old.disk);
        check(!Reminders.hasLegacy() && Reminders.byId(first.id) != null && Reminders.byId(second.id) != null,
              "upgrade identities survive process restart");
        Reminders.reconcile(NOW, old);
        check(old.pending.size() == 2 && old.legacyCancels == 1, "a second rearm does not add duplicates");
        check(Reminders.cancelSelected(Collections.singletonList(first), old) == 1 && old.pending.size() == 1,
              "cancel one of two legacy alarms after an in-place upgrade");
        check(old.ring(first) == null && old.ring(second) != null && old.ring(second) == null && old.pending.isEmpty(),
              "the second one can ring exactly once; the cancelled or stale alarm cannot ring");

        Reminders.clear();
        Fake fresh = new Fake("");
        first = Reminders.add(FIRST, "دوا", "");
        second = Reminders.add(FIRST, "القسط", ""); // even the exact same timestamp must not alias
        fresh.save(); fresh.arm(first); fresh.arm(second);
        check(!first.alarmData().equals(second.alarmData()) && fresh.pending.size() == 2, "two new same-time alarms differ");
        Reminders.decode(fresh.disk);
        check(Reminders.cancelSelected(Collections.singletonList(second), fresh) == 1 && fresh.pending.size() == 1,
              "cancel one of two new alarms at the same minute");
        check(fresh.ring(second) == null && fresh.ring(first) != null && fresh.ring(first) == null,
              "only the remaining new one can ring, once");

        Reminders.clear();
        Fake repeat = new Fake("");
        Reminders.Item firstDay = Reminders.add(FIRST, "دوا", "D:1");
        repeat.save(); repeat.arm(firstDay);
        check(repeat.ring(firstDay) != null && repeat.ring(firstDay) == null, "duplicate old due time does not rearm a repeat");
        Reminders.Item tomorrow = Reminders.byId(firstDay.id);
        check(tomorrow != null && tomorrow.at > firstDay.at && repeat.pending.get(firstDay.alarmData()).at == tomorrow.at,
              "repeat keeps its own ID and advances once");
        Reminders.clear();
        System.out.println("ReminderAlarmIdentityTest: PASS (" + passed + " assertions; simulated backend)");
    }
}
