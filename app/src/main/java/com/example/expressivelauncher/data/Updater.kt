package com.example.expressivelauncher.data

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import com.example.expressivelauncher.BuildConfig
import com.example.expressivelauncher.R
import com.example.expressivelauncher.ui.components.LauncherToast
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Updates the launcher from its own GitHub releases. Android still asks before it installs. */
object Updater {
    private const val REPO = "https://github.com/PythonEather/Expressive-Launcher-Pro"
    private const val EVERY_MS = 6 * 60 * 60 * 1000L

    enum class Step { IDLE, CHECKING, LATEST, DOWNLOADING, READY, FAILED }

    var step by mutableStateOf(Step.IDLE)
        private set
    var version by mutableStateOf("")
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private fun prefs(c: Context) = c.getSharedPreferences("updater", Context.MODE_PRIVATE)
    private fun apk(c: Context) = File(c.cacheDir, "update.apk")

    /** Runs when Home comes to the front: checks every 6 hours and shows the installer once per version. */
    fun autoCheck(context: Context, canPrompt: () -> Boolean) {
        if (BuildConfig.DEBUG) return
        val app = context.applicationContext
        scope.launch {
            if (step != Step.READY) {
                if (System.currentTimeMillis() - prefs(app).getLong("checked", 0L) < EVERY_MS) return@launch
                fetch(app)
            }
            if (step != Step.READY || !canPrompt() || prefs(app).getString("asked", null) == version) return@launch
            prefs(app).edit().putString("asked", version).apply()
            if (app.packageManager.canRequestPackageInstalls()) install(app)
            else LauncherToast.show(app.getString(R.string.update_ready_toast, version))
        }
    }

    /** The row on the About page. */
    fun tap(context: Context) {
        val app = context.applicationContext
        if (step == Step.CHECKING || step == Step.DOWNLOADING) return
        scope.launch {
            if (step != Step.READY) {
                fetch(app)
                return@launch
            }
            if (app.packageManager.canRequestPackageInstalls()) install(app)
            else runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + app.packageName))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    private suspend fun fetch(app: Context) {
        if (step == Step.CHECKING || step == Step.DOWNLOADING) return
        step = Step.CHECKING
        runCatching {
            val found = withContext(Dispatchers.IO) { newest() }
            prefs(app).edit().putLong("checked", System.currentTimeMillis()).apply()
            if (found == null) {
                apk(app).delete()
                step = Step.LATEST
            } else {
                version = found
                step = Step.DOWNLOADING
                withContext(Dispatchers.IO) { download(app, found) }
                step = Step.READY
            }
        }.onFailure { step = Step.FAILED }
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        if (responseCode != 200) error("HTTP $responseCode")
    }

    /** The release feed has no rate limit, unlike the GitHub API. */
    private fun newest(): String? {
        val feed = open("$REPO/releases.atom").inputStream.bufferedReader().use { it.readText() }
        val current = BuildConfig.VERSION_NAME
        val stableOnly = rank(current)[3] == 3
        return Regex("releases/tag/v([0-9A-Za-z.]+)\"").findAll(feed)
            .map { it.groupValues[1] }
            .filter { !stableOnly || rank(it)[3] == 3 }
            .filter { compare(it, current) > 0 }
            .maxWithOrNull(::compare)
    }

    /** "1.0beta20" -> [1, 0, 0, stage, 20]; stage: alpha 0, beta 1, rc 2, stable 3. */
    private fun rank(v: String): List<Int> {
        val m = Regex("""(\d+)(?:\.(\d+))?(?:\.(\d+))?(?:(alpha|beta|rc)(\d*))?""").matchEntire(v)
            ?: return listOf(0, 0, 0, 0, 0)
        val g = m.groupValues
        val stage = when (g[4]) { "alpha" -> 0; "beta" -> 1; "rc" -> 2; else -> 3 }
        return listOf(g[1].toInt(), g[2].toIntOrNull() ?: 0, g[3].toIntOrNull() ?: 0, stage, g[5].toIntOrNull() ?: 0)
    }

    private fun compare(a: String, b: String): Int {
        val x = rank(a)
        val y = rank(b)
        for (i in x.indices) if (x[i] != y[i]) return x[i].compareTo(y[i])
        return 0
    }

    private fun download(app: Context, v: String) {
        val part = File(app.cacheDir, "update.part")
        val c = open("$REPO/releases/download/v$v/ExpressiveLauncherPro-$v.apk")
        c.inputStream.use { input -> part.outputStream().use { input.copyTo(it) } }
        val size = c.contentLengthLong
        if (size > 0 && part.length() != size) error("short download")
        apk(app).delete()
        if (!part.renameTo(apk(app))) error("rename failed")
    }

    private suspend fun install(app: Context) {
        runCatching {
            withContext(Dispatchers.IO) {
                val file = apk(app)
                val installer = app.packageManager.packageInstaller
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                params.setAppPackageName(app.packageName)
                val id = installer.createSession(params)
                installer.openSession(id).use { session ->
                    session.openWrite("base.apk", 0, file.length()).use { out ->
                        file.inputStream().use { it.copyTo(out) }
                        session.fsync(out)
                    }
                    val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                        (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                    val done = PendingIntent.getBroadcast(app, id, Intent(app, UpdateReceiver::class.java), flags)
                    session.commit(done.intentSender)
                }
            }
        }.onFailure {
            step = Step.FAILED
        }
    }
}

/** Gets the answer from the system installer. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val ask = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java) ?: return
                runCatching { context.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            PackageInstaller.STATUS_SUCCESS, PackageInstaller.STATUS_FAILURE_ABORTED -> Unit
            else -> LauncherToast.show(context.getString(R.string.update_failed))
        }
    }
}
