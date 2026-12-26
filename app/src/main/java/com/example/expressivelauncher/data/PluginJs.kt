package com.example.expressivelauncher.data

/** The QuickJS engine (jni/js_jni.c). One handle is one plugin; use every handle from one thread only. */
internal class PluginJs {
    external fun nativeCreate(): Long
    external fun nativeEval(handle: Long, code: ByteArray): ByteArray?
    external fun nativeClose(handle: Long)

    init {
        System.loadLibrary("launcher_js")
    }
}
