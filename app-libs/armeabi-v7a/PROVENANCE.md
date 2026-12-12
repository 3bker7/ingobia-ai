# Ingobia AI — armeabi-v7a (32-bit ARM) native libraries

Built 2026-12-12 for `3bker7/ingobia-ai`, so one APK can install on both 64-bit and 32-bit
Android. Layout is the app's jniLibs layout: `armeabi-v7a/` holds the seven libraries the
arm64-v8a set already has, nothing else.

Total: **10,940,500 bytes** (7 files, 10.4 MiB).

## The files

| File | ELF class | Machine | Bytes | SHA-256 |
|---|---|---|---|---|
| `libvosk.so` | ELF32 | ARM | 8,279,808 | `36cb51f57225c3bbe39a516af9886e6b9c4b78d7d47c3109d98f839c0a2ef1d1` |
| `libjnidispatch.so` | ELF32 | ARM | 122,296 | `e262e528436960b51259a62d2a44deb914d00804b25a0a295c089b739ffe8445` |
| `libwhisper.so` | ELF32 | ARM | 882,920 | `862d0354608ca353631b3a30746af67555db01b584ff66627e451f5981e30c55` |
| `libggml.so` | ELF32 | ARM | 81,192 | `1024315793678f9c0d178c53396a2526caeca6457772e85c9e5c19ed29e99fbc` |
| `libggml-base.so` | ELF32 | ARM | 841,924 | `c87f8b489136ba50a6c2b5e52415f730cf786601b9ac4d652f75eb20b9718b72` |
| `libggml-cpu.so` | ELF32 | ARM | 727,908 | `4ff929ded45cb07fdf0f00605c1fc8e7e05373bd1cd82a09bc55c63dd48bc7db` |
| `libingobia_whisper.so` | ELF32 | ARM | 4,452 | `1a00d2a09a88a3b94c22662cba9097ba9bba81e02e9c9191e4b02f5e05b8f836` |

Every one verified with `readelf -h`: ELF32, Machine ARM (EM_ARM, e_machine 40), EABI5,
type DYN. None is 64-bit.

## Where each came from

**1. `libvosk.so` — published Vosk Android package, not rebuilt.**
`com.alphacephei:vosk-android:0.3.47` (Maven Central),
`jni/armeabi-v7a/libvosk.so`, SHA-256 `36cb51f5…c0a2ef1d1`.
The arm64 file the app ships today is byte-identical to the same AAR's
`jni/arm64-v8a/libvosk.so` (`29ddc0282af7e44c790f2a7dfbcf7ed9e557361dc1acf609142c89b792d714e1`,
also identical in 0.3.46), and `app-libs/vosk-classes.jar` is byte-identical to the AAR's
`classes.jar`. So this is the same Vosk build the app already carries, only 32-bit.

**2. `libjnidispatch.so` — published JNA Android package, not rebuilt.**
`net.java.dev.jna:jna:5.13.0` AAR (the jar itself has no Android binaries),
`jni/armeabi-v7a/libjnidispatch.so`, SHA-256 `e262e528…3de5`.
The shipped arm64 `libjnidispatch.so` is byte-identical to that AAR's `jni/arm64-v8a` file
(`95fd6129757ceae73472b014c0c7e23a27a193adc4c355693706998aa4757be8`), and
`app-libs/jna-classes.jar` matches the AAR's `classes.jar`, so the version is pinned by
evidence rather than guessed.

**3–6. `libwhisper.so`, `libggml.so`, `libggml-base.so`, `libggml-cpu.so` — built from source.**
- Source: `https://github.com/ggerganov/whisper.cpp`, commit
  `c331e9ca30b539cb5104150cabd654b6d6cd011c` (2026-12-11, "examples : reject invalid n_dims
  in ggml_common_quantize_0 (#4240)"). ggml version reported by its own CMake: 1.2.0.
- Toolchain: Android NDK **26.1.10909125 (r26b)**, clang 17.0.2 — the same NDK the arm64 set
  was built with (its `.comment` sections say clang 17.0.2, and `docs/PACK-AR.md` records
  "NDK 26.1").
- Target: `armeabi-v7a`, `android-28`, `Release`, `BUILD_SHARED_LIBS=ON`, examples/tests/server
  off, `GGML_OPENMP=OFF`, **`-mfpu=neon`**.
- Stripped with the NDK's `llvm-strip --strip-unneeded`.

**Why this revision is the arm64 set's revision.** The repo does not record the whisper.cpp
commit, so it was identified by rebuilding arm64-v8a from this commit with NDK 26.1 and
comparing with `app-libs/arm64-v8a`:

| Library | Exported symbols, shipped arm64 | Exported symbols, rebuild | Symbol diff | Stripped size, shipped | Stripped size, rebuild |
|---|---|---|---|---|---|
| libwhisper.so | 1813 | 1813 | none | 1,139,232 | 1,139,216 |
| libggml.so | 87 | 87 | none | 127,504 | 127,504 |
| libggml-base.so | 1382 | 1382 | none | 1,187,168 | 1,187,088 |
| libggml-cpu.so | 629 | 629 | none | 886,984 | 886,936 |

Identical exported symbol sets and sizes within 80 bytes. The armeabi-v7a set below was built
from that same commit with the same options, with the 32-bit ABI and NEON added.

**7. `libingobia_whisper.so` — the project's own JNI glue.**
Compiled from `native/whisper_jni.c` at `3bker7/ingobia-ai` commit `9b00dc0c03369d74c0c18ba9e9843e4f9e758b88` (repo HEAD
today), against the headers of the same whisper.cpp commit, linked against the four libraries
above. Exported JNI entry points match the arm64 glue exactly:
`Java_ai_ingobia_voice_Whisper_nativeInit`, `…_nativeFree`, `…_nativeTranscribe`.

## Exact commands

```sh
NDK=/tmp/dl/android-ndk-r26b            # 26.1.10909125
TC=$NDK/build/cmake/android.toolchain.cmake
BIN=$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin

# 1) whisper.cpp shared libraries, armeabi-v7a
cmake -S whisper.cpp -B b32 \
  -DCMAKE_TOOLCHAIN_FILE=$TC \
  -DANDROID_ABI=armeabi-v7a -DANDROID_PLATFORM=android-28 \
  -DCMAKE_C_FLAGS="-mfpu=neon" -DCMAKE_CXX_FLAGS="-mfpu=neon" \
  -DCMAKE_BUILD_TYPE=Release -DBUILD_SHARED_LIBS=ON \
  -DWHISPER_BUILD_EXAMPLES=OFF -DWHISPER_BUILD_TESTS=OFF -DWHISPER_BUILD_SERVER=OFF \
  -DGGML_OPENMP=OFF -DWHISPER_ALL_WARNINGS=OFF -DGGML_ALL_WARNINGS=OFF -DGGML_CCACHE=OFF
cmake --build b32 -j 4

# 2) JNI glue
$BIN/armv7a-linux-androideabi28-clang -shared -fPIC -O2 \
  -I whisper.cpp/include -I whisper.cpp/ggml/include \
  native/whisper_jni.c \
  -L b32/bin -lwhisper -lggml -lggml-cpu -lggml-base -llog -ldl \
  -Wl,-soname,libingobia_whisper.so -o armeabi-v7a/libingobia_whisper.so

# 3) strip (the whisper/ggml libs and the glue only; Vosk and JNA stay as published)
$BIN/llvm-strip --strip-unneeded armeabi-v7a/libwhisper.so armeabi-v7a/libggml.so \
  armeabi-v7a/libggml-base.so armeabi-v7a/libggml-cpu.so armeabi-v7a/libingobia_whisper.so
```

The same command set with `-DANDROID_ABI=arm64-v8a` and without `-mfpu=neon` reproduces the
arm64 set (see the table above), which is how the revision was confirmed.

## One deliberate difference from the arm64 build: NEON

ggml's 32-bit ARM kernels have a scalar fallback but no NEON-free fast path: a first build
without NEON produced a `libggml-cpu.so` with zero vector instructions, which would be
unusable for speech on a 2 GHz Cortex-A53. With `-mfpu=neon` the built library contains ~7,200 NEON instructions in
`libggml-cpu.so` and ~2,900 in `libwhisper.so`.

Consequence: this `libggml-cpu.so` needs a NEON-capable CPU. Every ARMv8 CPU running a
32-bit Android has NEON, and so does every ARMv7 device new enough to run Android 9 (API 28).
A pre-2011 NEON-less device would trap on the first vector instruction; nothing else in the
set depends on NEON.

`libparakeet.so` (a newer engine inside whisper.cpp) is produced by the build and deliberately
left out, because the arm64 set does not ship it either.

## What is not done here

1. **Not run on a 32-bit device.** There is no ARM32 device or emulator in this environment,
   so the set is verified structurally (ELF class, machine, symbols, dependencies), not by
   loading it. The first install on a 32-bit phone should confirm both engines open and that
   whisper transcribes; expect it to be slower than arm64.
2. **The app still refuses to use them.** `src/ai/ingobia/voice/Abi.java` hard-codes
   `NEEDED = "arm64-v8a"` and shows 32-bit phones "محرك الحزمة مش هينفع". Until that gate and
   its tests (`test/AbiTest.java`, `test/ReportTest.java`) change, these libraries are dead
   weight on a 32-bit phone. Source changes were out of scope for this task.
3. **`build.sh` copies only `app-libs/arm64-v8a`.** To ship both ABIs it needs the matching
   `app-libs/armeabi-v7a` copy and a second `zip` line for `lib/armeabi-v7a/*.so` (a single
   APK with both directories is fine; Android picks the right one at install).
