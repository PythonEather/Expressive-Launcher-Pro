#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include "js_host.h"
#define FN(name) Java_com_example_expressivelauncher_data_PluginJs_##name

JNIEXPORT jlong JNICALL FN(nativeCreate)(JNIEnv *env, jobject self) {
    return (jlong)(intptr_t)host_new();
}

/* Byte arrays both ways, so emoji and other non-BMP text stay real UTF-8. */
JNIEXPORT jbyteArray JNICALL FN(nativeEval)(JNIEnv *env, jobject self, jlong handle, jbyteArray code) {
    jsize n = (*env)->GetArrayLength(env, code);
    char *src = malloc((size_t)n + 1);
    if (!src) return NULL;
    (*env)->GetByteArrayRegion(env, code, 0, n, (jbyte *)src);
    src[n] = 0;
    char *out = host_eval((struct Host *)(intptr_t)handle, src, (size_t)n);
    free(src);
    if (!out) return NULL;
    jsize m = (jsize)strlen(out);
    jbyteArray result = (*env)->NewByteArray(env, m);
    if (result) (*env)->SetByteArrayRegion(env, result, 0, m, (const jbyte *)out);
    free(out);
    return result;
}

JNIEXPORT void JNICALL FN(nativeClose)(JNIEnv *env, jobject self, jlong handle) {
    host_free((struct Host *)(intptr_t)handle);
}
