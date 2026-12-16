# Robolectric NATIVE screenshots — where this got to

21 jars fetched from Maven Central into /tmp/robo/lib (robolectric 4.14.1, shadows-framework, resources,
sandbox, utils, pluginapi, junit, hamcrest, asm 9.7 x4, guava 32.1.3, snakeyaml, bcprov, javax.inject,
javax.annotation, test-parameter-injector, shadowapi).

Two of the fetched files are 554-byte error pages, not jars: plugin-maven-4.14.1.jar, monitor-1.7.2.aar,
espresso-idling-resource-3.6.1.aar. The first breaks javac ("zip END header not found") and must be deleted
or re-fetched from the right path (androidx artifacts are .aar and need unzipping, classes.jar inside).

Next: delete the broken ones, add androidx monitor classes.jar + espresso idling, then run
java -Drobolectric.dependency.dir=/tmp/robo/lib -cp out:$JAR:/tmp/and4:$CP org.junit.runner.JUnitCore RenderTest
The first run downloads android-all-instrumented (~150MB) unless the dependency dir already holds it.

## Where it stopped (16 December, 18:13)

The whole classpath now loads and the run reaches the native runtime, then dies here:

    Native registration unable to find class 'org/robolectric/nativeruntime/BitmapRegionDecoderNatives'
    JNIHelp F ... Native registration unable to find class ... aborting...

So the sandbox starts and the JNI layer is up; what is missing is one Java class the .so expects to register
against. That is a version mismatch, not a missing dependency: `nativeruntime-4.14.1.jar` holds 73 `*Natives`
classes and `BitmapRegionDecoderNatives` is not one of them, while the .so in
`nativeruntime-dist-compat-1.0.20.jar` (164MB, two `.so` files) asks for it. Next: pin the dist-compat version
that belongs to 4.14.1 (try 1.0.11, 1.0.13, 1.0.15 in turn and re-run) instead of taking `latest`.

Also known and settled: Java 11 is the only JDK here, so the render must run at `@Config(sdk = 33)`; SDK 34
refuses Java 11. The androidx artifacts come from `https://dl.google.com/dl/android/maven2` (not Maven Central,
which returns a 554-byte error page), and their `classes.jar` has to be unzipped out of the `.aar`.
