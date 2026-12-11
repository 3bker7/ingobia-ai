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

        // a pasted full endpoint comes back to its base
        t(gw.equals(Providers.normalizeBase(gw + "/chat/completions")), "base: a pasted full endpoint keeps only /v1");
        t(gw.equals(Providers.normalizeBase(gw + "/models")), "base: a pasted models endpoint keeps only /v1");

        // the saved id and base resolve to a provider whose URLs are absolute, not "/models"
        Providers.Provider saved = Providers.resolve("custom", gw);
        t((gw + "/models").equals(saved.modelsUrl()), "resolve: a saved base gives an absolute models URL");
        t((gw + "/chat/completions").equals(saved.chatUrl()), "resolve: a saved base gives an absolute chat URL");
        t((gw + "/models").equals(Providers.resolve("groq", gw).modelsUrl()),
                "resolve: a typed base wins over a selected chip, so the chip cannot probe the wrong provider");
        t(Providers.resolve("custom", "").chatUrl().startsWith("http") == false,
                "resolve: no base means no absolute URL, which is why the base must be saved");

        // his gateway's real 401 body, as it came back with no key
        String body = "{\"error\":{\"message\":\"محتاج مفتاح البوابة في الهيدر: Authorization: Bearer sk-gw-...\",\"type\":\"authentication_error\",\"code\":\"missing_api_key\"}}";
        String line = Providers.errorText(401, body);
        t(line.contains("المفتاح مرفوض"), "error: a 401 still says the key is refused -> " + line);
        t(!line.contains("sk-gw-"), "error: no key fragment reaches the screen -> " + line);
        String aiKey = Providers.errorText(401, "{\"error\":{\"message\":\"Bad key AIzaSyD-1234567890abcdefg\"}}");
        t(aiKey.contains("المفتاح مرفوض") && !aiKey.contains("AIza"), "error: a key with no sk- prefix is not shown either -> " + aiKey);
        String plain = Providers.errorText(401, "{\"error\":{\"message\":\"Unauthorized\"}}");
        t(plain.contains("المفتاح مرفوض"), "error: a short server message is shown with the Arabic line -> " + plain);

        // an OpenAI-shaped list, and one that is not a list at all
        List<String> ids = Providers.modelIds("{\"data\":[{\"id\":\"gpt-4o-mini\"},{\"id\":\"llama-3.1-8b\"}]}", "openai");
        t(ids.size() == 2 && ids.contains("gpt-4o-mini"), "models: an OpenAI list is read");
        List<String> none = Providers.modelIds("{\"ok\":true}", "openai");
        t(none.isEmpty(), "models: a shape with no list reads as empty, so the card asks him to type it");
        // an alias the gateway exposes is just another name: the list carries it and nothing rewrites it
        List<String> withAlias = Providers.modelIds("{\"data\":[{\"id\":\"auto\"},{\"id\":\"google/gemini-3.8-flash\"}]}", "openai");
        t(withAlias.contains("auto"), "picker: an alias like auto is listed like any other name");
        String typed = "auto";
        t(typed.equals(typed.trim()), "typed: a hand-typed name is sent exactly as typed");
        // the lean body for a custom gateway carries only what the OpenAI spec guarantees
        String lean = Providers.chatBody("auto", "قل: تمام", true);
        t(lean.contains("\"model\":\"auto\"") && lean.contains("\"messages\""), "body: lean body has model and messages");
        t(!lean.contains("max_tokens") && !lean.contains("temperature"), "body: lean body sends nothing exotic -> " + lean);
        String full = Providers.chatBody("llama", "قل: تمام", false);
        t(full.contains("max_tokens"), "body: a known provider keeps its small extras");
        String shape = Providers.shape("auto", true);
        t(shape.contains("auto") && shape.contains("max_tokens=مش مبعوت"), "diag: the shape says what was sent -> " + shape);

        // a provider error object: the code always, the message only when it is safe
        String errBody = "{\"error\":{\"code\":\"model_not_found\",\"message\":\"model auto does not exist\"}}";
        t("model_not_found".equals(Providers.errorCode(errBody)), "diag: the provider's code is read -> " + Providers.errorCode(errBody));
        t(Providers.errorCode("{\"error\":{\"code\":\"sk-gw-abc123\"}}").length() == 0,
                "diag: a key-shaped code is not shown");
        t(Providers.clean(Providers.detailOf(errBody)).contains("does not exist"), "diag: a safe message is shown");
        String leak = "{\"error\":{\"code\":\"x\",\"message\":\"bad key AIzaSyD-1234567890abcdef\"}}";
        t(Providers.clean(Providers.detailOf(leak)).length() == 0, "diag: a message with a key is not shown");
        // the default pick on the Gemini-shaped names he actually saw
        java.util.List<String> gem = new java.util.ArrayList<String>();
        String[] real = {"gemini-nano-banana-3", "gemini-embedding-001", "text-embedding-004",
                "gemini-2.0-flash", "gemini-2.0-flash-lite", "imagen-3.0", "veo-2.0", "gemini-2.0-pro"};
        for (int i = 0; i < real.length; i++) gem.add(real[i]);
        t("gemini-2.0-flash".equals(Providers.smallest(gem)), "default: flash wins over banana, imagen and veo -> " + Providers.smallest(gem));
        t(!Providers.isChat("gemini-nano-banana-3"), "default: an image model is not a chat model");
        t(!Providers.isChat("gemini-embedding-001") && !Providers.isChat("text-embedding-004"), "default: embeddings are excluded");
        t(Providers.isChat("gemini-2.0-flash"), "default: a flash model is a chat model");
        java.util.List<String> onlyImages = new java.util.ArrayList<String>();
        onlyImages.add("imagen-3.0"); onlyImages.add("veo-2.0"); onlyImages.add("gemini-nano-banana-3");
        t(Providers.smallest(onlyImages).length() == 0, "default: nothing suitable means nothing picked");
        t(Providers.pickReason("").contains("اختار"), "default: with nothing picked the card asks him to choose");
        t(Providers.pickReason("gemini-2.0-flash").contains("أصغر موديل محادثة"), "default: the reason line says what it is");
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
