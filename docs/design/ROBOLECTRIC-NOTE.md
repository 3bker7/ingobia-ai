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
