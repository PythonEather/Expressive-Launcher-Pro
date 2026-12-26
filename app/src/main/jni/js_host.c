#include <stdlib.h>
#include <string.h>
#include <time.h>
#include "quickjs.h"
#include "js_host.h"

struct Host { JSRuntime *rt; JSContext *ctx; long long deadline; };

static long long now_ms(void) {
    struct timespec t;
    clock_gettime(CLOCK_MONOTONIC, &t);
    return (long long)t.tv_sec * 1000 + t.tv_nsec / 1000000;
}

/* A plugin that runs longer than one budget is interrupted, so it cannot freeze the home screen. */
static int interrupt(JSRuntime *rt, void *opaque) {
    return now_ms() > ((struct Host *)opaque)->deadline;
}

struct Host *host_new(void) {
    struct Host *h = calloc(1, sizeof *h);
    if (!h) return NULL;
    h->rt = JS_NewRuntime();
    if (!h->rt) { free(h); return NULL; }
    JS_SetMemoryLimit(h->rt, 16 * 1024 * 1024);
    JS_SetMaxStackSize(h->rt, 256 * 1024);
    JS_SetInterruptHandler(h->rt, interrupt, h);
    h->ctx = JS_NewContext(h->rt);
    if (!h->ctx) { JS_FreeRuntime(h->rt); free(h); return NULL; }
    return h;
}

/* Returns 'K' + result or 'E' + message. The caller frees it. */
char *host_eval(struct Host *h, const char *code, size_t len) {
    JSContext *ctx = h->ctx, *jobs;
    JS_UpdateStackTop(h->rt);
    h->deadline = now_ms() + 100;
    JSValue v = JS_Eval(ctx, code, len, "plugin.js", JS_EVAL_TYPE_GLOBAL);
    int failed = JS_IsException(v);
    if (failed) { JS_FreeValue(ctx, v); v = JS_GetException(ctx); }
    const char *s = JS_ToCString(ctx, v);
    size_t n = s ? strlen(s) : 0;
    char *out = malloc(n + 2);
    if (out) {
        out[0] = failed ? 'E' : 'K';
        memcpy(out + 1, s ? s : "", n);
        out[n + 1] = 0;
    }
    if (s) JS_FreeCString(ctx, s);
    JS_FreeValue(ctx, v);
    while (JS_ExecutePendingJob(h->rt, &jobs) > 0) {
        if (now_ms() > h->deadline) break;
    }
    return out;
}

void host_free(struct Host *h) {
    JS_FreeContext(h->ctx);
    JS_FreeRuntime(h->rt);
    free(h);
}
