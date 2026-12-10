#include <jni.h>
#include <stdlib.h>
#include <string.h>
#include "whisper.h"

static struct whisper_context *g_ctx = NULL;

JNIEXPORT jint JNICALL Java_ai_ingobia_voice_Whisper_nativeInit(JNIEnv *env, jclass cls, jstring jpath) {
    if (g_ctx) { whisper_free(g_ctx); g_ctx = NULL; }
    const char *path = (*env)->GetStringUTFChars(env, jpath, 0);
    struct whisper_context_params cp = whisper_context_default_params();
    cp.use_gpu = false;
    g_ctx = whisper_init_from_file_with_params(path, cp);
    (*env)->ReleaseStringUTFChars(env, jpath, path);
    return g_ctx ? 1 : 0;
}

JNIEXPORT void JNICALL Java_ai_ingobia_voice_Whisper_nativeFree(JNIEnv *env, jclass cls) {
    if (g_ctx) { whisper_free(g_ctx); g_ctx = NULL; }
}

JNIEXPORT jstring JNICALL Java_ai_ingobia_voice_Whisper_nativeTranscribe(JNIEnv *env, jclass cls, jshortArray pcm, jint len, jstring jlang) {
    if (!g_ctx || len <= 0) return NULL;
    jshort *data = (*env)->GetShortArrayElements(env, pcm, 0);
    if (!data) return NULL;
    float *f = (float *) malloc((size_t) len * sizeof(float));
    if (!f) { (*env)->ReleaseShortArrayElements(env, pcm, data, JNI_ABORT); return NULL; }
    for (int i = 0; i < len; i++) f[i] = data[i] / 32768.0f;
    (*env)->ReleaseShortArrayElements(env, pcm, data, JNI_ABORT);

    struct whisper_full_params wp = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    wp.print_progress = false;
    wp.print_special = false;
    wp.print_realtime = false;
    wp.print_timestamps = false;
    wp.translate = false;
    wp.no_context = true;
    wp.n_threads = 4;
    const char *lang = (*env)->GetStringUTFChars(env, jlang, 0);
    wp.language = lang;

    int rc = whisper_full(g_ctx, wp, f, len);
    (*env)->ReleaseStringUTFChars(env, jlang, lang);
    free(f);
    if (rc != 0) return NULL;

    int n = whisper_full_n_segments(g_ctx);
    size_t cap = 1;
    for (int i = 0; i < n; i++) cap += strlen(whisper_full_get_segment_text(g_ctx, i)) + 1;
    char *out = (char *) malloc(cap);
    if (!out) return NULL;
    out[0] = 0;
    for (int i = 0; i < n; i++) strcat(out, whisper_full_get_segment_text(g_ctx, i));
    jstring res = (*env)->NewStringUTF(env, out);
    free(out);
    return res;
}
