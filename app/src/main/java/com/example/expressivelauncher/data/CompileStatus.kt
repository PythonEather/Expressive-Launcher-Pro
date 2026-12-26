package com.example.expressivelauncher.data

import java.util.concurrent.Future
import java.util.concurrent.TimeUnit

/**
 * Has Android compiled the app with its baseline profile? Right after an install the code runs without that, so a report
 * taken then is slower than daily use. Read by reflection from androidx.profileinstaller's ProfileVerifier, off the main thread.
 */
object CompileStatus {
    @Volatile var line = "compiled with the baseline profile: not checked yet (press Refresh)"
        private set

    fun refresh() {
        Thread { line = read() }.start()
    }

    private fun read(): String = runCatching {
        val cls = Class.forName("androidx.profileinstaller.ProfileVerifier")
        val future = cls.getMethod("getCompilationStatusAsync").invoke(null) as Future<*>
        val status = future.get(8, TimeUnit.SECONDS) ?: return@runCatching "compiled with the baseline profile: no answer"
        val type = status.javaClass
        val compiled = type.getMethod("isCompiledWithProfile").invoke(status) as Boolean
        val queued = type.getMethod("hasProfileEnqueuedForCompilation").invoke(status) as Boolean
        val code = type.getMethod("getProfileInstallResultCode").invoke(status)
        "compiled with the baseline profile: ${if (compiled) "yes" else "no"}, waiting to be compiled: ${if (queued) "yes" else "no"} (code $code)"
    }.getOrElse { "compiled with the baseline profile: could not be read (${it.javaClass.simpleName})" }
}
