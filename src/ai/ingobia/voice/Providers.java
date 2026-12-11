package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The cloud providers Ahmed named, described as data: where the model list lives, where the chat lives,
 * and how the answer comes back. All of them speak the OpenAI chat shape, which is why one client covers
 * all four. Nothing here sends anything or holds a key: these are the rules, tested off the device.
 */
public final class Providers {

    /** "openai" = GET /models with a Bearer key; "gemini" = GET /v1beta/models?key=… on Google's own API. */
    public static final class Provider {
        public final String id;
        public final String label;
        public final String base;
        public final String modelsStyle;
        public final boolean custom;
        public Provider(String id, String label, String base, String modelsStyle, boolean custom) {
            this.id = id; this.label = label; this.base = base; this.modelsStyle = modelsStyle; this.custom = custom;
        }
        public String modelsUrl() {
            // Gemini's OpenAI-compatible base serves chat but not a models list: /v1beta/openai/models is a 404.
            // The list lives on Google's own path, which answers 400 "API key not valid" for a bad key.
            if ("gemini".equals(modelsStyle)) return "https://generativelanguage.googleapis.com/v1beta/models";
            return base + "/models";
        }
        public String chatUrl() { return base + "/chat/completions"; }
    }

    public static final Provider GEMINI = new Provider("gemini", "Gemini",
            "https://generativelanguage.googleapis.com/v1beta/openai", "gemini", false);
    public static final Provider GROQ = new Provider("groq", "Groq",
            "https://api.groq.com/openai/v1", "openai", false);
    public static final Provider NVIDIA = new Provider("nvidia", "Nvidia",
            "https://integrate.api.nvidia.com/v1", "openai", false);
    /**
     * Whatever he pastes, the base ends in exactly one /v1 and no trailing slash. A gateway URL that
     * already carries /v1 must not become /v1/v1, and one without it must still work.
     */
    public static String normalizeBase(String raw) {
        String b = raw == null ? "" : raw.trim();
        while (b.endsWith("/")) b = b.substring(0, b.length() - 1);
        if (b.length() == 0) return "";
        int at = b.indexOf("/v1/");
        if (at > 0) b = b.substring(0, at + 3);                          // a pasted full endpoint keeps only the base
        while (b.endsWith("/v1/v1")) b = b.substring(0, b.length() - 3);   // a pasted double /v1 collapses
        if (!b.endsWith("/v1")) b = b + "/v1";
        return b;
    }

    public static final Provider CUSTOM = new Provider("custom", "آخر (OpenAI-compatible)",
            "", "openai", true);

    private Providers() { }

    public static List<Provider> all() {
        List<Provider> out = new ArrayList<Provider>();
        out.add(GEMINI);
        out.add(GROQ);
        out.add(NVIDIA);
        out.add(CUSTOM);
        return out;
    }

    public static Provider byId(String id) {
        for (int i = 0; i < all().size(); i++) if (all().get(i).id.equals(id)) return all().get(i);
        return GROQ;
    }

    /** Nothing is sent without a key: this is checked before any request is built. */
    public static boolean canCall(String key) {
        return key != null && key.trim().length() >= 8;
    }

    /**
     * The smallest model of the list, because that is what he asked for: a cheap default he can change.
     * Names carry the size hints; when nothing hints, the shortest id wins.
     */
    public static String smallest(List<String> ids) {
        List<String> usable = new ArrayList<String>();
        for (int i = 0; i < ids.size(); i++) {
            String id = ids.get(i);
            if (id == null || id.trim().length() == 0) continue;
            String low = id.toLowerCase();
            if (low.contains("embed") || low.contains("rerank") || low.contains("guard")
                    || low.contains("whisper") || low.contains("tts") || low.contains("moderation")) continue;
            usable.add(id);
        }
        if (usable.isEmpty()) usable.addAll(ids);
        String best = "";
        int bestScore = Integer.MAX_VALUE;
        for (int i = 0; i < usable.size(); i++) {
            String id = usable.get(i);
            int score = hintScore(id.toLowerCase());
            if (score < bestScore
                    || (score == bestScore && (best.length() == 0 || id.length() < best.length()))
                    || (score == bestScore && id.length() == best.length() && id.compareTo(best) < 0)) {
                bestScore = score;
                best = id;
            }
        }
        return best;
    }

    /**
     * Lower is smaller. The hints are read as whole words, because «gemini» is not a «mini» model,
     * and an unknown name lands in the middle so any hinted one beats it.
     */
    static int hintScore(String low) {
        String[] tokens = low.split("[^a-z0-9]+");
        int best = 12;
        for (int i = 0; i < tokens.length; i++) {
            String t = tokens[i];
            int score = 12;
            if (t.equals("nano")) score = 1;
            else if (t.equals("mini")) score = 2;
            else if (t.equals("small")) score = 3;
            else if (t.equals("lite")) score = 4;
            else if (t.equals("flash")) score = 5;
            else if (t.equals("instant")) score = 6;
            else if (t.matches("\\d+b")) {
                int n = Integer.parseInt(t.substring(0, t.length() - 1));
                score = n <= 8 ? 7 : n <= 12 ? 9 : n <= 32 ? 11 : n <= 72 ? 20 : 30;
            }
            if (score < best) best = score;
        }
        return best;
    }

    /** The body for one tiny chat call. One user message, no history, nothing hidden. */
    public static String chatBody(String model, String prompt) {
        return chatBody(model, prompt, false);
    }

    /**
     * The body we send. A custom gateway gets only what the OpenAI spec guarantees, model and messages,
     * because a gateway is free to reject anything else. The known providers keep the small extras.
     */
    public static String chatBody(String model, String prompt, boolean lean) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"model\":\"").append(esc(model)).append("\",\"messages\":[{\"role\":\"user\",\"content\":\"")
          .append(esc(prompt)).append("\"}]");
        if (!lean) sb.append(",\"max_tokens\":64,\"temperature\":0.2");
        return sb.append('}').toString();
    }

    /** What we sent, in words, for the diagnostics screen. Never the prompt, never the key. */
    public static String shape(String model, boolean lean) {
        return "model=" + model + " · stream=لا · رسايل=1 · max_tokens=" + (lean ? "مش مبعوت" : "64") + " · temperature=" + (lean ? "مش مبعوت" : "0.2");
    }

    /**
     * An error code is shown only when it looks like a code: lowercase letters, digits-free, short.
     * Every real code («model_not_found», «rate_limit_exceeded») passes; anything key-shaped does not.
     */
    public static String cleanCode(String code) {
        if (code == null) return "";
        String c = code.trim();
        if (c.length() == 0 || c.length() > 40) return "";
        for (int i = 0; i < c.length(); i++) {
            char ch = c.charAt(i);
            boolean plain = (ch >= 'a' && ch <= 'z') || ch == '_' || ch == '.' || ch == '-';
            if (!plain) return "";      // a digit or a capital means it could be a key fragment
        }
        return c;
    }

    /** The provider's own error code, when it gives one, without its text. */
    public static String errorCode(String body) {
        try {
            Object root = Json.parse(body);
            if (root instanceof List) {
                List<Object> l = Json.arr(root);
                root = l.isEmpty() ? null : l.get(0);
            }
            Object err = Json.obj(root).get("error");
            if (err == null) return "";
            String code = Json.str(err, "code", "");
            if (code.length() == 0) code = Json.str(err, "status", "");
            return cleanCode(code);  // a code field can be abused too: only plain lowercase identifiers pass
        } catch (Throwable t) {
            return "";
        }
    }

    /** choices[0].message.content, or "" when the answer is shaped differently. */
    public static String replyText(String json) {
        Object root = Json.parse(json);
        List<Object> choices = Json.arr(Json.obj(root).get("choices"));
        if (choices.isEmpty()) return "";
        Object first = choices.get(0);
        Object message = Json.obj(first).get("message");
        String text = Json.str(message, "content", "");
        if (text.length() == 0) text = Json.str(first, "text", "");
        return Grammar.clean(text);
    }

    /** The model ids out of a list answer, whichever of the two shapes came back. */
    /** The server's message, only when it is short and carries no key-looking text. */
    public static String clean(String detail) {
        if (detail == null) return "";
        String d = detail.trim();
        if (d.length() == 0 || d.length() > 120) return "";
        String low = d.toLowerCase();
        if (low.contains("api key") || low.contains("api_key")) return "";
        // any long run of Latin letters or digits is treated as a possible key fragment and never shown
        int run = 0;
        for (int i = 0; i < d.length(); i++) {
            char c = d.charAt(i);
            boolean latin = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_' || c == '-';
            run = latin ? run + 1 : 0;
            if (run >= 12) return "";
        }
        return d;
    }

    /** One place that turns the saved provider id and base into the provider every caller uses. */
    public static Provider resolve(String id, String base) {
        // a base he typed is itself the decision: whatever chip is selected, that URL is what he wants
        if (base != null && base.trim().length() > 0) {
            return new Provider("custom", "آخر", normalizeBase(base), "openai", true);
        }
        return byId(id);
    }

    public static List<String> modelIds(String json, String style) {
        List<String> out = new ArrayList<String>();
        Object root = Json.parse(json);
        if ("gemini".equals(style)) {
            List<Object> models = Json.arr(Json.obj(root).get("models"));
            for (int i = 0; i < models.size(); i++) {
                String name = Json.str(models.get(i), "name", "");
                if (name.startsWith("models/")) name = name.substring("models/".length());
                if (name.length() > 0) out.add(name);
            }
            return out;
        }
        List<Object> data = Json.arr(Json.obj(root).get("data"));
        for (int i = 0; i < data.size(); i++) {
            String id = Json.str(data.get(i), "id", "");
            if (id.length() > 0) out.add(id);
        }
        return out;
    }

    /** What the owner reads when a call fails: the reason in his words, never a stack trace. */
    /** The provider's own message, before any filtering. */
    public static String detailOf(String body) {
        try {
            Object root = Json.parse(body);
            if (root instanceof List) {
                List<Object> l = Json.arr(root);
                root = l.isEmpty() ? null : l.get(0);
            }
            Object err = Json.obj(root).get("error");
            if (err instanceof String) return (String) err;
            if (err != null) return Json.str(err, "message", "");
            return Json.str(root, "message", "");
        } catch (Throwable t) {
            return "";
        }
    }

    public static String errorText(int code, String body) {
        String detail = "";
        try {
            Object root = Json.parse(body);
            // Gemini's OpenAI-compatible layer answers errors inside a one-item array
            if (root instanceof List) {
                List<Object> list = Json.arr(root);
                root = list.isEmpty() ? null : list.get(0);
            }
            Object err = Json.obj(root).get("error");
            if (err instanceof String) detail = (String) err;
            else if (err != null) detail = Json.str(err, "message", "");
            if (detail.length() == 0) detail = Json.str(root, "message", "");
        } catch (Throwable ignored) { }
        String low = detail.toLowerCase();
        boolean keyProblem = low.contains("api key") || low.contains("api_key") || low.contains("authoriz")
                || low.contains("unauthorized") || low.contains("invalid key");
        if (code == 401 || code == 403 || keyProblem) {
            // the gateway's own words, when it gives a short clean one; otherwise the plain Arabic line
            String own = clean(detail);
            return own.length() > 0 ? "المفتاح مرفوض: " + own : "المفتاح مرفوض — اتأكد إنه صح وإنه للحساب ده";
        }
        // the server's own words never reach the screen or the log: some providers echo part of the key
        if (code == 404) return "الموديل أو العنوان مش موجود — جرّب موديل تاني";
        if (code == 429) return "وصلت حد الاستخدام — استنى شوية";
        if (code >= 500) return "السيرفر عنده مشكلة — جرّب بعد شوية";
        if (code == 0) return detail.length() > 0 ? detail : "مفيش نت";
        return "مش راضي (" + code + ")";
    }

    static String esc(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') sb.append('\\').append(c);
            else if (c == '\n') sb.append("\\n");
            else if (c == '\r') sb.append("\\r");
            else if (c == '\t') sb.append("\\t");
            else sb.append(c);
        }
        return sb.toString();
    }
}
