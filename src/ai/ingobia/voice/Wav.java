package ai.ingobia.voice;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Reads the short 16-bit PCM WAV that ships inside the app, so the model test feeds the engine the
 * same kind of samples the microphone produces. Plain Java: it can be checked off the device.
 */
public final class Wav {

    public static final class Clip {
        public final short[] pcm;
        public final int rate;
        public final int channels;
        public Clip(short[] pcm, int rate, int channels) {
            this.pcm = pcm; this.rate = rate; this.channels = channels;
        }
        public int ms() {
            int ch = channels < 1 ? 1 : channels;
            return rate <= 0 ? 0 : (int) (pcm.length * 1000L / (rate * ch));
        }
    }

    private Wav() { }

    public static Clip read(InputStream in) throws IOException {
        if (in == null) throw new IOException("مفيش ملف");
        byte[] all = readAll(in);
        if (all.length < 44) throw new IOException("الملف أصغر من إنه يكون صوت");
        if (all[0] != 'R' || all[1] != 'I' || all[2] != 'F' || all[3] != 'F') throw new IOException("مش ملف صوت معروف");
        int rate = 0, channels = 0, bits = 0;
        int dataAt = -1, dataLen = 0;
        int pos = 12;
        while (pos + 8 <= all.length) {
            String id = "" + (char) all[pos] + (char) all[pos + 1] + (char) all[pos + 2] + (char) all[pos + 3];
            int size = le32(all, pos + 4);
            int body = pos + 8;
            if (id.equals("fmt ")) {
                if (body + 16 > all.length) break;
                channels = le16(all, body + 2);
                rate = le32(all, body + 4);
                bits = le16(all, body + 14);
            } else if (id.equals("data")) {
                dataAt = body;
                dataLen = size > 0 ? Math.min(size, all.length - body) : all.length - body;
                break;
            }
            if (size < 0) break;
            pos = body + size + (size & 1);
        }
        if (dataAt < 0 || dataLen <= 0) throw new IOException("مفيش صوت جوه الملف");
        if (bits != 16) throw new IOException("الصوت مش 16 بت");
        int ch = channels < 1 ? 1 : channels;
        int frames = dataLen / (2 * ch);
        short[] pcm = new short[frames];
        for (int i = 0; i < frames; i++) pcm[i] = (short) le16(all, dataAt + i * 2 * ch);
        return new Clip(pcm, rate, ch);
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return out.toByteArray();
    }

    private static int le16(byte[] b, int at) {
        if (at + 1 >= b.length) return 0;
        return (b[at] & 0xFF) | ((b[at + 1] & 0xFF) << 8);
    }

    private static int le32(byte[] b, int at) {
        if (at + 3 >= b.length) return 0;
        return (b[at] & 0xFF) | ((b[at + 1] & 0xFF) << 8) | ((b[at + 2] & 0xFF) << 16) | ((b[at + 3] & 0xFF) << 24);
    }
}
