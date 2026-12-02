package com.imshad.pyrun

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.chaquo.python.PyObject
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.concurrent.thread

object PyEngine {
    @Volatile var info: JSONObject? = null
        private set
    @Volatile var initError: String? = null
        private set
    @Volatile var ready = false
        private set

    private lateinit var core: PyObject
    private val main = Handler(Looper.getMainLooper())
    private val waiters = mutableListOf<() -> Unit>()
    @Volatile private var started = false

    fun start(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        thread(name = "pyrun-init") {
            try {
                if (!Python.isStarted()) Python.start(AndroidPlatform(app))
                val wheels = copyWheels(app)
                core = Python.getInstance().getModule("pyrun_core")
                val r = core.callAttr(
                    "init", app.filesDir.absolutePath, app.cacheDir.absolutePath,
                    wheels.absolutePath, BuildConfig.VERSION_CODE.toString()
                ).toString()
                info = JSONObject(r)
            } catch (t: Throwable) {
                initError = t.toString()
            } finally {
                ready = true
                main.post {
                    val list = synchronized(waiters) { waiters.toList().also { waiters.clear() } }
                    list.forEach { it() }
                }
            }
        }
    }

    /** Runs [block] on the main thread once Python has started (or failed to). */
    fun whenReady(block: () -> Unit) {
        synchronized(waiters) {
            if (!ready) {
                waiters.add(block); return
            }
        }
        main.post(block)
    }

    private fun copyWheels(context: Context): File {
        val dir = File(context.filesDir, "wheels")
        val prefs = Prefs(context)
        if (prefs.wheelsVersion != BuildConfig.VERSION_CODE || !dir.exists()) {
            dir.deleteRecursively()
            dir.mkdirs()
            val names = context.assets.list("wheels") ?: emptyArray()
            for (n in names) {
                context.assets.open("wheels/$n").use { input ->
                    File(dir, n).outputStream().use { input.copyTo(it) }
                }
            }
            prefs.wheelsVersion = BuildConfig.VERSION_CODE
        }
        return dir
    }

    val ok: Boolean get() = ready && initError == null

    /** Blocking. Call from a worker thread. */
    fun run(code: String, filename: String, workdir: String, sink: PySink): JSONObject {
        val r = core.callAttr("run_code", code, filename, workdir, sink).toString()
        return JSONObject(r)
    }

    fun stop(): Boolean = try {
        core.callAttr("request_stop").toBoolean()
    } catch (t: Throwable) {
        false
    }

    fun isRunning(): Boolean = ok && core.callAttr("is_running").toBoolean()

    fun feedInput(line: String) {
        if (ok) core.callAttr("feed_input", line)
    }

    fun feedEof() {
        if (ok) core.callAttr("feed_eof")
    }

    /** Blocking pip helpers. Call from a worker thread. */
    fun pipInstall(spec: String, upgrade: Boolean, chaquo: Boolean, sink: PySink): Int =
        core.callAttr("pip_install", spec, upgrade, chaquo, sink).toInt()

    fun pipCommand(command: String, sink: PySink): Int =
        core.callAttr("pip_command", command, sink).toInt()

    fun pipUninstall(names: String, sink: PySink): Int =
        core.callAttr("pip_uninstall", names, sink).toInt()

    fun listPackages(): JSONArray = JSONArray(core.callAttr("list_packages").toString())

    fun bundledPackages(): JSONArray = JSONArray(core.callAttr("bundled_packages").toString())
}
