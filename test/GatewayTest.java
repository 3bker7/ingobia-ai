import ai.ingobia.voice.Providers;

import java.util.List;

/** His own gateway: one /v1, Bearer auth, and an OpenAI error shape that speaks for itself. */
public class GatewayTest {
    static int bad = 0;
    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }
    public static void main(String[] a) {
        String gw = "https://ingobia-api-key.a7med3bker.workers.dev/v1";
        t(gw.equals(Providers.normalizeBase(gw)), "base: a URL that already ends in /v1 is left alone");
        t(gw.equals(Providers.normalizeBase(gw + "/")), "base: a trailing slash is removed");
        t(gw.equals(Providers.normalizeBase("https://ingobia-api-key.a7med3bker.workers.dev")), "base: no /v1 gets one added");
        t(gw.equals(Providers.normalizeBase("  " + gw + "  ")), "base: spaces around it do not matter");
        t(!Providers.normalizeBase(gw + "/v1").endsWith("/v1/v1"), "base: never a double /v1");

        Providers.Provider p = new Providers.Provider("custom", "آخر", Providers.normalizeBase(gw), "openai", true);
        t((gw + "/models").equals(p.modelsUrl()), "url: models is base + /models -> " + p.modelsUrl());
        t((gw + "/chat/completions").equals(p.chatUrl()), "url: chat is base + /chat/completions");

        // his gateway's real 401 body, as it came back with no key
        String body = "{\"error\":{\"message\":\"محتاج مفتاح البوابة في الهيدر: Authorization: Bearer sk-gw-...\",\"type\":\"authentication_error\",\"code\":\"missing_api_key\"}}";
        String line = Providers.errorText(401, body);
        t(line.contains("المفتاح مرفوض"), "error: a 401 still says the key is refused -> " + line);
        t(!line.contains("sk-gw-"), "error: no key fragment reaches the screen -> " + line);
        String plain = Providers.errorText(401, "{\"error\":{\"message\":\"Unauthorized\"}}");
        t(plain.contains("المفتاح مرفوض"), "error: a short server message is shown with the Arabic line -> " + plain);

        // an OpenAI-shaped list, and one that is not a list at all
        List<String> ids = Providers.modelIds("{\"data\":[{\"id\":\"gpt-4o-mini\"},{\"id\":\"llama-3.1-8b\"}]}", "openai");
        t(ids.size() == 2 && ids.contains("gpt-4o-mini"), "models: an OpenAI list is read");
        List<String> none = Providers.modelIds("{\"ok\":true}", "openai");
        t(none.isEmpty(), "models: a shape with no list reads as empty, so the card asks him to type it");
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
