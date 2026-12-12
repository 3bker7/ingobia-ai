// not a suite test: a probe: it talks to a live endpoint and is run by hand
import ai.ingobia.voice.Providers;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;

/**
 * The cloud paths against the real servers, with no key and with a deliberately wrong key.
 * This proves the addresses, the shapes and the exact words the owner sees on a failure.
 * A real reply needs a real key: this cannot fake that.
 */
public class CloudLive {
    public static void main(String[] a) throws Exception {
        // 1) Nvidia lists models without a key: real list, real default pick
        HttpURLConnection conn = (HttpURLConnection) new URL(Providers.NVIDIA.modelsUrl()).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        int code = conn.getResponseCode();
        String body = read(conn.getInputStream());
        List<String> ids = Providers.modelIds(body, "openai");
        System.out.println("nvidia /models -> HTTP " + code + ", " + ids.size() + " models, default pick: " + Providers.smallest(ids));

        // 2) a wrong key on Groq: the exact words he will read
        System.out.println("groq wrong key -> " + attempt(Providers.GROQ.chatUrl(), Providers.GROQ, "llama-3.1-8b-instant"));
        // 3) a wrong key on Nvidia
        System.out.println("nvidia wrong key -> " + attempt(Providers.NVIDIA.chatUrl(), Providers.NVIDIA, "nvidia/nemotron-3-nano-omni-30b-a3b-reasoning"));
        // 4) a wrong key on Gemini's OpenAI-compatible endpoint
        System.out.println("gemini wrong key -> " + attempt(Providers.GEMINI.chatUrl(), Providers.GEMINI, "gemini-2.0-flash-lite"));
    }

    static String attempt(String url, Providers.Provider p, String model) {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setRequestMethod("POST");
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("Authorization", "Bearer wrong-key-for-testing-123456");
            c.setDoOutput(true);
            OutputStream out = c.getOutputStream();
            out.write(Providers.chatBody(model, "قل: تمام").getBytes("UTF-8"));
            out.close();
            int code = c.getResponseCode();
            String body = read(code >= 400 ? c.getErrorStream() : c.getInputStream());
            return "HTTP " + code + " -> «" + Providers.errorText(code, body) + "»";
        } catch (Throwable t) {
            return "failed: " + t.getClass().getSimpleName();
        }
    }

    static String read(InputStream in) throws Exception {
        if (in == null) return "";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return new String(out.toByteArray(), "UTF-8");
    }
}
