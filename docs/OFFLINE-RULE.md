# The offline rule

Ahmed, 12 December 2026, in his own words:

«اوفلاين انه يقدر بعدم وجود نت نستغله وكبا السن يستخدموه بدون قيود وكمان نقد. نستفيد منه ف حاجات اساسية زي
منبة و مفكره و اعدادات اساسية»

Read as a build rule, it is four sentences, and every one of them is checkable:

1. **The basics work with no network, at no cost, without asking him for anything.** The alarm, the notebook,
   the calculator, the timer, the reminder, the basic settings, and understanding his short commands. The
   cost is zero because nothing on that path reaches for the network at all.
2. **A feature that needs the network by nature uses it normally.** Search, the online model he can switch
   on, the update check, the voice pack download. No pretending, and no pretending otherwise.
3. **With the network off, the basic path must not stall and must not show a network error.** If a basic
   command only works because the cloud answered, that is a defect against this rule, not a feature.
4. **An app that will not install on his phone is harm too**, which is why both ABIs ship.

## How it is held

`test/OfflineTest.java`, in the suite, turns the radio off for the code that answers him: a security manager
refuses every outbound connection, and the test then asks for the alarm, the note, the calculator, the timer,
the reminder and eight of his short commands. If anything on that path tried to open a socket it would throw
and the test would fail on the throw. It also asserts:

* no connection was attempted while the basics were answered (counted, and printed);
* the whole basic run took well under a second, so nothing waited on a network;
* the lookup's network sentence lives inside the lookup and nowhere else, and the only other place the word
  «نت» appears answers him locally («مفيش نت — فهمت محلي»), which is not an error and not a stop;
* the answering classes import no network at all, and the assistant path never consults `Net`;
* with the switch on, a key saved and no connection, the route is still local.

## What is not proven

The last step of an alarm or a note is Android's own `AlarmManager` and the app's own storage, which are not
on this box. The test proves everything up to the answer with the radio off; the write itself is proven by
the device run, and until then it is a claim, not a result.

The radio-off part depends on the JVM allowing a security manager. When it does not, the test says so in its
output and the structural checks still run, so the suite never reports a radio-off run that did not happen.
