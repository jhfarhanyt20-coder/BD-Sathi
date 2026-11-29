package com.bdcoder.sathi.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.bdcoder.sathi.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * GitHub/test build only: updates BD Sathi from this project's own GitHub releases.
 * latest.json -> APK -> size + SHA-256 + same app + newer version -> the phone's installer.
 */
object Updater {
    const val enabled = true
    private const val REPO = "/jhfarhanyt20-coder/BD-Sathi/"
    private const val LATEST = "https://github.com${REPO}releases/latest/download/latest.json"
    /** often, because test versions come out often */
    private const val INTERVAL = 30L * 60 * 1000
    private const val MAX_APK = 80L * 1024 * 1024

    private data class Release(val version: String, val url: String, val size: Long, val sha256: String)

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state
    private var release: Release? = null
    private var lastCheck = 0L

    private fun apkFile(context: Context, version: String) =
        File(File(context.cacheDir, "update").apply { mkdirs() }, "BD-Sathi-$version.apk")

    /** On every app start / return: checks at most every 30 minutes and downloads a new version quietly. */
    suspend fun checkIfDue(context: Context) {
        if (System.currentTimeMillis() - lastCheck < INTERVAL) return
        check(context, quiet = true)
        // on mobile data only tell the user; the download waits for a tap or Wi-Fi
        if (_state.value is UpdateState.Available && !metered(context)) download(context)
    }

    private fun metered(context: Context): Boolean = runCatching {
        context.getSystemService(android.net.ConnectivityManager::class.java).isActiveNetworkMetered
    }.getOrDefault(true)

    suspend fun check(context: Context, quiet: Boolean = false): Unit = withContext(Dispatchers.IO) {
        val s = _state.value
        if (s is UpdateState.Downloading || s is UpdateState.Installing) return@withContext
        if (!quiet && s !is UpdateState.Ready) _state.value = UpdateState.Checking
        try {
            val o = JSONObject(fetch(LATEST).use { it.bufferedReader().readText() })
            val r = Release(o.getString("version").trim().removePrefix("v"), o.getString("url"),
                o.getLong("size"), o.getString("sha256").lowercase())
            checkUrl(r.url)
            lastCheck = System.currentTimeMillis()
            // a version already downloaded stays ready unless an even newer one came out
            if (s is UpdateState.Ready && !isNewerVersion(r.version, s.version)) return@withContext
            release = r
            _state.value = if (isNewerVersion(r.version, BuildConfig.VERSION_NAME)) UpdateState.Available(r.version) else UpdateState.UpToDate
        } catch (_: Exception) {
            _state.value = if (quiet) UpdateState.Idle
            else UpdateState.Problem("আপডেট দেখা গেল না। ইন্টারনেট দেখে আবার চেষ্টা করুন।", "Could not check for updates. Check the internet and try again.")
        }
    }

    suspend fun download(context: Context): Boolean = withContext(Dispatchers.IO) {
        val r = release ?: return@withContext false
        if (_state.value is UpdateState.Ready) return@withContext true
        try {
            if (r.size <= 0 || r.size > MAX_APK) throw IOException("size")
            val apk = apkFile(context, r.version)
            apk.parentFile?.listFiles()?.forEach { if (it != apk) it.delete() }
            _state.value = UpdateState.Downloading(r.version, 0f)
            fetch(r.url).use { input ->
                apk.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        total += n
                        if (total > r.size) throw IOException("bigger than announced")
                        _state.value = UpdateState.Downloading(r.version, total.toFloat() / r.size)
                    }
                }
            }
            if (apk.length() != r.size) throw IOException("size mismatch")
            if (!sha256(apk.inputStream()).equals(r.sha256, true)) throw IOException("sha mismatch")
            verifyPackage(context, apk)
            _state.value = UpdateState.Ready(r.version)
            true
        } catch (_: Exception) {
            _state.value = UpdateState.Problem("আপডেট নামানো গেল না। আবার চেষ্টা করুন।", "The update could not be downloaded. Try again.")
            false
        }
    }

    /** "Install now": the phone's own installer opens (Android always asks once). */
    suspend fun installNow(context: Context) {
        val s = _state.value
        val version = when (s) {
            is UpdateState.Ready -> s.version
            is UpdateState.NeedsPermission -> s.version
            else -> { if (!download(context)) return; (_state.value as? UpdateState.Ready)?.version ?: return }
        }
        withContext(Dispatchers.Main) { install(context, version) }
    }

    private fun install(context: Context, version: String) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            _state.value = UpdateState.NeedsPermission(version)
            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + context.packageName))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        val apk = apkFile(context, version)
        if (!apk.isFile) { _state.value = UpdateState.Available(version); return }
        _state.value = UpdateState.Installing(version)
        val uri = FileProvider.getUriForFile(context, "com.bdcoder.sathi.files", apk)
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            _state.value = UpdateState.Problem("ইনস্টল শুরু করা গেল না।", "Could not start the installer.")
        }
    }

    /** Back in the app: after allowing "Install unknown apps", or after closing the installer without installing. */
    fun onResume(context: Context) {
        when (val s = _state.value) {
            is UpdateState.NeedsPermission -> if (context.packageManager.canRequestPackageInstalls()) install(context, s.version)
            is UpdateState.Installing -> _state.value = UpdateState.Ready(s.version)
            else -> Unit
        }
    }

    /** Only this project's GitHub releases, over https. */
    private fun checkUrl(url: String) {
        val u = Uri.parse(url)
        if (u.scheme != "https" || u.host != "github.com" || u.path?.startsWith(REPO + "releases/download/") != true) {
            throw IOException("not the official release")
        }
    }

    /** Follows redirects only to GitHub's own hosts, https only. */
    private fun fetch(start: String): InputStream {
        var url = start
        for (hop in 0 until 8) {
            val u = URL(url)
            val okHost = (u.host == "github.com" && u.path.startsWith(REPO)) ||
                (hop > 0 && u.host.endsWith(".githubusercontent.com"))
            if (u.protocol != "https" || !okHost) throw IOException("refused ${u.host}")
            val c = u.openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.setRequestProperty("User-Agent", "BDSathi/${BuildConfig.VERSION_NAME}")
            val code = c.responseCode
            if (code in 300..399) {
                url = URL(u, c.getHeaderField("Location") ?: throw IOException("redirect")).toString()
                c.disconnect()
                continue
            }
            if (code !in 200..299) { c.disconnect(); throw IOException("HTTP $code") }
            return c.inputStream
        }
        throw IOException("too many redirects")
    }

    private fun sha256(input: InputStream): String = input.use {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(64 * 1024)
        while (true) { val n = it.read(buf); if (n < 0) break; md.update(buf, 0, n) }
        md.digest().joinToString("") { b -> "%02x".format(b) }
    }

    /** The same app, and really newer: never a downgrade or a different app. */
    @Suppress("DEPRECATION")
    private fun verifyPackage(context: Context, apk: File) {
        val pm = context.packageManager
        val info = pm.getPackageArchiveInfo(apk.path, 0) ?: throw IOException("damaged")
        if (info.packageName != context.packageName) throw IOException("other app")
        val current = pm.getPackageInfo(context.packageName, 0)
        // works on every Android version (longVersionCode needs Android 9)
        if (androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info) <=
            androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(current)) throw IOException("not newer")
    }
}
