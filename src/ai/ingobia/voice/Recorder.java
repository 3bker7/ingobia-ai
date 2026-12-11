package ai.ingobia.voice;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

import java.io.ByteArrayOutputStream;

/** Records one spoken command as 16 kHz mono PCM16 for the on-device engine. */
public final class Recorder {

    public static final int RATE = 16000;

    private Recorder() { }

    /** Blocks until the speaker stops or maxMs passes. Returns null when nothing was heard. */
    public static short[] capture(int maxMs) {
        AudioRecord r = null;
        try {
            int min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            if (min < RATE) min = RATE;
            r = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, min * 2);
            if (r.getState() != AudioRecord.STATE_INITIALIZED) return null;
            short[] buf = new short[RATE / 10];
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            long start = System.currentTimeMillis();
            boolean speech = false;
            long lastLoud = 0;
            r.startRecording();
            while (true) {
                int n = r.read(buf, 0, buf.length);
                if (n <= 0) break;
                int peak = 0;
                long sum = 0;
                for (int i = 0; i < n; i++) {
                    int v = buf[i] < 0 ? -buf[i] : buf[i];
                    if (v > peak) peak = v;
                    sum += v;
                }
                long avg = sum / Math.max(1, n);
                boolean loud = peak > 2200 || avg > 550;
                long now = System.currentTimeMillis();
                if (loud) { speech = true; lastLoud = now; }
                if (speech) {
                    byte[] b = new byte[n * 2];
                    for (int i = 0; i < n; i++) {
                        b[i * 2] = (byte) (buf[i] & 0xff);
                        b[i * 2 + 1] = (byte) ((buf[i] >> 8) & 0xff);
                    }
                    out.write(b);
                }
                if (speech && now - lastLoud > 850) break;
                if (!speech && now - start > 2500) break;   // nothing was said: do not sit here for 7 s
                if (now - start > maxMs) break;
            }
            byte[] all = out.toByteArray();
            if (all.length < RATE / 2) return null;
            short[] pcm = new short[all.length / 2];
            for (int i = 0; i < pcm.length; i++) {
                pcm[i] = (short) ((all[i * 2] & 0xff) | (all[i * 2 + 1] << 8));
            }
            return pcm;
        } catch (Throwable t) {
            return null;
        } finally {
            if (r != null) {
                try { r.stop(); } catch (Throwable ignored) { }
                try { r.release(); } catch (Throwable ignored) { }
            }
        }
    }
}
