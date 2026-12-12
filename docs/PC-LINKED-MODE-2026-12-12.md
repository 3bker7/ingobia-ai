# Can the app connect to a PC on the same network?

12 December 2026, answering Ahmed's 14:23 question, in the context of the afternoon: he wants a model that understands, 200 MB cannot buy one, and a PC on the same network could hold a bigger one with no cloud, no cost and no account.

## 1. Free, no-account ways to serve a model from a PC today

All of these run offline on the PC and expose an HTTP API the phone can call. Installing each is a download and an installer or a single command, with no account anywhere.

- **Ollama** (Mac, Windows, Linux). Install, then `ollama pull` a model and `ollama serve`. It exposes an OpenAI-compatible endpoint on port 11434. Least setup of the lot for a non-technical person: one installer, one command, and it keeps the model after the first download. Licence believed MIT; **not read at source in this pass**.
- **LM Studio** (Windows, Mac, Linux). A desktop app with a model browser and a built-in local server on port 1234. The most clickable of the options, and the least command-line. Proprietary freeware; **licence not read at source in this pass**.
- **llama.cpp's `llama-server`**. One binary, one GGUF file, an OpenAI-compatible API. Smallest footprint and the most control; the least friendly to install by hand. Licence believed MIT; **not read at source in this pass**.
- **LocalAI** and **text-generation-webui**. Both work, both need more configuration, and neither is a good first experience for him.
- **vLLM**. Excellent throughput, needs a GPU and a Linux box, and is aimed at servers. Wrong shape here.

Least setup, plainly: **Ollama on Windows or Mac, or LM Studio if he wants no terminal at all.**

## 2. What the phone end looks like

A plain HTTP call. The PC exposes an OpenAI-compatible `POST /v1/chat/completions`; the app sends JSON and reads JSON back. On Android that is `HttpURLConnection` or OkHttp, both already available, no new library and no SDK.

What the app does need to add: a settings screen with the PC's address, a timeout and a fallback, and a check that the PC is reachable before a command is routed to it. That is **days, not weeks**, and the risky part is not the HTTP, it is the fallback behaviour when the PC does not answer.

## 3. Does it need the internet

No. A router with no internet still routes between its own clients, and the PC serves the model locally. Nothing has to be reachable from outside the LAN, and no traffic leaves the house. The one requirement is that the phone and the PC are on the same network and the PC's firewall allows the port.

## 4. The user experience when it fails, including the failure mode that will actually happen

- **PC off or asleep:** the call times out. The app must fall back to the on-device rules engine within about a second, or the command dies waiting. This is the common case, not the edge case.
- **Different network:** at a friend's house, on mobile data, on a cafe Wi-Fi, the PC is unreachable. Same fallback.
- **AP isolation, and this is the real one:** many home routers, including the ones Egyptian ISPs hand out, isolate wireless clients from each other by default. The phone can see the internet and cannot see the PC, and nothing in the app can tell why. It looks exactly like "the PC is off". The fix is a router setting he would have to find, and it is not obvious even to technical people.
- **The PC's IP changes** when the router reassigns it, unless it is pinned. Discovery by mDNS helps on some networks and is blocked on others.

## 5. What size model a PC could serve

A 7B model at 4-bit is about 4.5 GB of weights and needs roughly 8 GB of RAM free. Any ordinary laptop or desktop from the last five years with 8 GB can serve it, slowly on CPU (a few tokens per second) and comfortably on any discrete GPU. A 14B at 4-bit needs about 9 GB and 16 GB of RAM, which is a gaming laptop or a desktop, not a typical family PC. So the honest statement is: **a 7B is realistic on an ordinary PC; anything larger needs a machine he probably does not have.**

## 6. Licence and privacy

Nothing leaves the house, which is the genuine advantage over the cloud. What the model can see: only what the app sends it, which should be the repaired sentence, the app in front and the small amount of screen context the plan needs, never contacts, messages or the screen tree in bulk. What it cannot see: nothing else, and that restriction has to be enforced in the app rather than promised.

## 7. The judgement

**A PC-linked mode is a real answer to the size ceiling for understanding, and it is not a replacement for the on-device engine.** As a developer convenience it would work tomorrow. As a product for him it holds up only if the on-device path stays complete and the PC is a bonus that makes hard sentences better when it happens to be there.

And the line on "no intervention from him" falls here: a PC mode needs one setup, once, and then it needs him to have left the PC on. That is not zero intervention, and it is not a one-time intervention either, because the PC being off is a daily event. The honest framing to give him: the app works fully without the PC, and the PC makes it smarter when it is awake. Anything stronger than that promise will be broken the first evening the laptop is shut.

## Honest limits

I did not install or test any of these in this pass, and none of the licences above was read at source: they are named as leads, to be confirmed before anything is recommended to him. The model sizes are arithmetic from parameter counts at 4-bit, not measurements. The router-isolation claim is a well-known default on consumer routers; it was not tested on his router.

## خلاصة بالعربي

ينفع، وفيه حلول مجانية من غير أي حساب: Ollama أسهلهم (تثبيت وأمر واحد)، وبعده LM Studio لو عايز حاجة بالماوس من غير تيرمنال، وllama-server لو عايز أخف حاجة. الموبايل بيكلمهم بـHTTP عادي على نفس الشبكة، من غير أي مكتبة خاصة، والموضوع أيام شغل مش أسابيع.

ومحتاجش نت خالص: الراوتر بيفضل يوصّل الأجهزة ببعض حتى من غير إنترنت، ومفيش حاجة بتطلع من البيت.

بس فيه مصيدة حقيقية: كتير من راوترات البيت عندنا بيعزل الأجهزة عن بعض (AP isolation)، فالموبايل يشوف النت وما يشوفش الكمبيوتر، وده بيبان زي إن الكمبيوتر مقفول بالظبط. وكمان لو الكمبيوتر نايم أو إحنا على شبكة تانية، لازم التطبيق يرجع للمحرك اللي على الموبايل في أقل من ثانية، وإلا الأمر هيعلّق.

والحجم: 7B على 4-بت بياخد حوالي 4.5 جيجا ومحتاج 8 جيجا رام، فأي لابتوب من آخر خمس سنين يشيله. و14B محتاج 16 جيجا، وده مش جهاز عادي.

والحكم: الوضع ده ينفع كإضافة تخلي الفهم أحسن لما الكمبيوتر يكون صاحي، مش كبديل للمحرك اللي على الموبايل. أما "من غير أي تدخل منه" فده مستحيل مع كمبيوتر: محتاج إعداد مرة واحدة، ومحتاج الكمبيوتر يفضل شغال، والكمبيوتر بيقفل كل يوم.
