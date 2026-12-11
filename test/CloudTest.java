import ai.ingobia.voice.Json;
import ai.ingobia.voice.Providers;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The cloud key box without a phone: the providers, the smallest-model rule, the request and the reply. */
public class CloudTest {
    static int bad = 0;
    static void ok(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) {
        // the four providers he named, each with a real endpoint
        ok(Providers.all().size() == 4, "providers: four choices");
        ok("https://api.groq.com/openai/v1/chat/completions".equals(Providers.GROQ.chatUrl()), "groq chat url");
        ok("https://integrate.api.nvidia.com/v1/models".equals(Providers.NVIDIA.modelsUrl()), "nvidia models url");
        ok("https://generativelanguage.googleapis.com/v1beta/openai/chat/completions".equals(Providers.GEMINI.chatUrl()), "gemini chat url");
        ok(Providers.byId("nvidia") == Providers.NVIDIA && Providers.byId("???") == Providers.GROQ, "provider lookup with a safe default");

        // nothing is sent without a key
        ok(!Providers.canCall(null) && !Providers.canCall("") && !Providers.canCall("abc"), "key: no key means no request");
        ok(Providers.canCall("gsk_1234567890abcdef"), "key: a real looking key passes");

        // the smallest model of a list, from real ids
        List<String> nvidia = new ArrayList<String>();
        String[] real = {"bigcode/starcoder2-15b", "fastino/gliner2-pii", "google/gemma-3-12b-it", "google/gemma-3-4b-it",
                "minimaxai/minimax-m3.1-flash", "mistralai/mistral-large-4-1t-a52b",
                "nvidia/cosmos-reason2-8b", "nvidia/nemotron-3-nano-omni-30b-a3b-reasoning",
                "thinkingmachines/inkling-2-mini", "z-ai/glm-5.3-flash"};
        for (int i = 0; i < real.length; i++) nvidia.add(real[i]);
        String pick = Providers.smallest(nvidia);
        ok(pick.contains("flash"), "smallest: Nvidia list picks a flash chat model -> " + pick);
        List<String> groq = new ArrayList<String>();
        groq.add("llama-3.3-70b-versatile");
        groq.add("llama-3.1-8b-instant");
        groq.add("mixtral-8x7b-32768");
        ok("llama-3.1-8b-instant".equals(Providers.smallest(groq)), "smallest: Groq list picks the 8b instant -> " + Providers.smallest(groq));
        List<String> gem = new ArrayList<String>();
        gem.add("gemini-1.5-pro");
        gem.add("gemini-2.0-flash");
        gem.add("gemini-2.0-flash-lite");
        ok("gemini-2.0-flash".equals(Providers.smallest(gem)), "smallest: Gemini list picks the flash -> " + Providers.smallest(gem));
        List<String> emb = new ArrayList<String>();
        emb.add("text-embedding-3-small");
        emb.add("llama-3.1-8b-instant");
        ok("llama-3.1-8b-instant".equals(Providers.smallest(emb)), "smallest: embeddings are skipped -> " + Providers.smallest(emb));
        List<String> none = new ArrayList<String>();
        none.add("model-b");
        none.add("model-a");
        ok("model-a".equals(Providers.smallest(none)), "smallest: with no hints the shortest wins -> " + Providers.smallest(none));

        // the request body is valid JSON with the model and the words
        String body = Providers.chatBody("llama-3.1-8b-instant", "قل مرحبا فقط");
        Object parsed = Json.parse(body);
        ok(parsed != null, "body: valid JSON");
        ok("llama-3.1-8b-instant".equals(Json.str(parsed, "model", "")), "body: carries the model");
        ok(body.indexOf("قل مرحبا فقط") > 0, "body: carries the words");
        String quoted = Providers.chatBody("m", "قال \"أهلا\"\\بجد");
        ok(Json.parse(quoted) != null, "body: quotes and backslashes are escaped safely");

        // the reply, from a real OpenAI-shaped answer
        String reply = "{\"id\":\"x\",\"choices\":[{\"index\":0,\"message\":{\"role\":\"assistant\",\"content\":\"أهلا يا أحمد\"}}]}";
        ok("أهلا يا أحمد".equals(Providers.replyText(reply)), "reply: the words come out -> " + Providers.replyText(reply));
        ok("".equals(Providers.replyText("{\"choices\":[]}")), "reply: an empty answer is empty, not a crash");
        ok("".equals(Providers.replyText("not json")), "reply: garbage is empty, not a crash");

        // the model list, both shapes
        List<String> ids = Providers.modelIds("{\"data\":[{\"id\":\"a\"},{\"id\":\"b\"}]}", "openai");
        ok(ids.size() == 2 && "a".equals(ids.get(0)), "models: openai shape");
        List<String> gids = Providers.modelIds("{\"models\":[{\"name\":\"models/gemini-2.0-flash\"}]}", "gemini");
        ok(gids.size() == 1 && "gemini-2.0-flash".equals(gids.get(0)), "models: gemini shape, prefix stripped -> " + gids);

        // what he reads when it fails
        ok(Providers.errorText(401, "{}").contains("المفتاح مرفوض"), "error: 401 says the key is refused");
        ok(Providers.errorText(429, "{}").contains("حد الاستخدام"), "error: 429 says the limit");
        ok(Providers.errorText(500, "{}").contains("السيرفر"), "error: 500 says the server");
        ok(Providers.errorText(0, "").contains("نت"), "error: no network says no network");
        // the server's own text never reaches the screen: some providers echo part of the key in it
        String four = Providers.errorText(400, "{\"error\":{\"message\":\"bad model key sk-abc123\"}}");
        ok(four.indexOf("sk-abc123") < 0, "error: the provider's own words never reach the screen -> " + four);
        ok(four.indexOf("400") > 0, "error: the code is still shown -> " + four);

        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
