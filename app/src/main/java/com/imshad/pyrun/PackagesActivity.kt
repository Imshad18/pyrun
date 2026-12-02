package com.imshad.pyrun

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.NestedScrollView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.imshad.pyrun.databinding.ActivityPackagesBinding
import org.json.JSONObject
import kotlin.concurrent.thread

class PackagesActivity : AppCompatActivity() {
    private lateinit var b: ActivityPackagesBinding
    private lateinit var prefs: Prefs
    private val items = ArrayList<JSONObject>()
    @Volatile private var busy = false
    private lateinit var log: Console

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        b = ActivityPackagesBinding.inflate(layoutInflater)
        setContentView(b.root)
        prefs = Prefs(this)
        ViewCompat.setOnApplyWindowInsetsListener(b.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.updatePadding(left = bars.left, top = bars.top, right = bars.right, bottom = maxOf(bars.bottom, ime.bottom))
            insets
        }
        log = Console(b.logText, b.scroll)

        b.btnBack.setOnClickListener { finish() }
        b.btnRefresh.setOnClickListener { reload() }
        b.optChaquo.isChecked = prefs.useChaquoRepo
        b.optChaquo.setOnCheckedChangeListener { _, c -> prefs.useChaquoRepo = c }
        b.btnInstall.setOnClickListener { install() }
        b.installField.setOnEditorActionListener { _, id, _ ->
            if (id == EditorInfo.IME_ACTION_GO || id == EditorInfo.IME_ACTION_DONE) { install(); true } else false
        }
        b.btnCmd.setOnClickListener { command() }
        b.cmdField.setOnEditorActionListener { _, id, _ ->
            if (id == EditorInfo.IME_ACTION_GO || id == EditorInfo.IME_ACTION_DONE) { command(); true } else false
        }

        for (name in QUICK) {
            val chip = Chip(this).apply {
                text = name
                typeface = EditorSetup.font(this@PackagesActivity)
                setTextColor(ContextCompat.getColor(context, R.color.cream))
                chipBackgroundColor = ContextCompat.getColorStateList(context, R.color.surface2)
                chipStrokeColor = ContextCompat.getColorStateList(context, R.color.stroke)
                chipStrokeWidth = resources.displayMetrics.density
                setOnClickListener {
                    val cur = b.installField.text.toString().trim()
                    b.installField.setText(if (cur.isEmpty()) name else "$cur $name")
                    b.installField.setSelection(b.installField.text.length)
                }
            }
            b.quickChips.addView(chip)
        }

        b.pkgList.layoutManager = LinearLayoutManager(this)
        b.pkgList.adapter = Adapter()

        b.pkgSubtitle.text = "starting python…"
        PyEngine.start(this)
        PyEngine.whenReady {
            if (!PyEngine.ok) {
                b.pkgSubtitle.text = "python failed: ${PyEngine.initError}"
            } else {
                b.pkgSubtitle.text = "python ${PyEngine.info?.optString("python")} · ${PyEngine.info?.optString("platform")}"
                reload()
            }
        }
    }

    private fun sink() = object : PySink {
        override fun onOutput(text: String, isErr: Boolean) = log.write(text, isErr)
        override fun onInputRequest(prompt: String) {}
        override fun onImage(path: String) {}
    }

    private fun startJob(title: String, job: () -> Int) {
        if (!PyEngine.ok) { toast("python is not ready"); return }
        if (busy) { toast("pip is busy"); return }
        busy = true
        hideKeyboard()
        b.logCard.visibility = View.VISIBLE
        b.logTitle.text = title
        b.logProgress.visibility = View.VISIBLE
        log.clear()
        b.btnInstall.isEnabled = false
        thread(name = "pyrun-pip") {
            val code = try { job() } catch (t: Throwable) { log.write(t.toString() + "\n", true); 1 }
            runOnUiThread {
                busy = false
                log.drain()
                b.logProgress.visibility = View.GONE
                b.btnInstall.isEnabled = true
                b.logTitle.text = if (code == 0) "$title · done" else "$title · failed ($code)"
                b.logTitle.setTextColor(ContextCompat.getColor(this, if (code == 0) R.color.lime else R.color.pink))
                reload()
            }
        }
        b.logTitle.setTextColor(ContextCompat.getColor(this, R.color.violet))
    }

    private fun install() {
        val spec = b.installField.text.toString().trim()
        if (spec.isEmpty()) { toast("type a package name"); return }
        val upgrade = b.optUpgrade.isChecked
        val chaquo = b.optChaquo.isChecked
        startJob("pip install $spec") {
            val c = PyEngine.pipInstall(spec, upgrade, chaquo, sink())
            if (c == 0) runOnUiThread { b.installField.setText("") }
            c
        }
    }

    private fun command() {
        val cmd = b.cmdField.text.toString().trim()
        if (cmd.isEmpty()) return
        startJob(if (cmd.startsWith("pip")) cmd else "pip $cmd") { PyEngine.pipCommand(cmd, sink()) }
    }

    private fun uninstall(name: String) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Uninstall $name?")
            .setPositiveButton("uninstall") { _, _ ->
                startJob("pip uninstall $name") { PyEngine.pipUninstall(name, sink()) }
            }
            .setNegativeButton("cancel", null)
            .show()
    }

    private fun reload() {
        if (!PyEngine.ok) return
        thread {
            val list = try { PyEngine.listPackages() } catch (t: Throwable) { null }
            val bundled = try { PyEngine.bundledPackages() } catch (t: Throwable) { null }
            runOnUiThread {
                items.clear()
                if (list != null) for (i in 0 until list.length()) items.add(list.getJSONObject(i))
                b.pkgList.adapter?.notifyDataSetChanged()
                b.installedCount.text = items.size.toString()
                b.emptyText.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
                if (bundled != null) {
                    val names = (0 until bundled.length()).joinToString(", ") {
                        val o = bundled.getJSONObject(it); "${o.optString("name")} ${o.optString("version")}"
                    }
                    b.bundledText.text = "built in: $names"
                }
            }
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun hideKeyboard() {
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(b.root.windowToken, 0)
    }

    private inner class Adapter : RecyclerView.Adapter<Adapter.VH>() {
        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val name: TextView = v.findViewById(R.id.pkg_name)
            val version: TextView = v.findViewById(R.id.pkg_version)
            val summary: TextView = v.findViewById(R.id.pkg_summary)
            val remove: ImageView = v.findViewById(R.id.pkg_remove)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            VH(LayoutInflater.from(parent.context).inflate(R.layout.item_package, parent, false))

        override fun getItemCount() = items.size

        override fun onBindViewHolder(h: VH, position: Int) {
            val o = items[position]
            val name = o.optString("name")
            h.name.text = name
            h.version.text = o.optString("version")
            val s = o.optString("summary")
            h.summary.text = s
            h.summary.visibility = if (s.isBlank()) View.GONE else View.VISIBLE
            h.remove.setOnClickListener { uninstall(name) }
            h.itemView.setOnClickListener {
                b.cmdField.setText("pip show $name")
                command()
            }
        }
    }

    companion object {
        val QUICK = listOf(
            "requests", "rich", "numpy", "pandas", "matplotlib", "beautifulsoup4",
            "pillow", "httpx", "flask", "pyyaml", "sympy", "tqdm", "colorama", "faker"
        )
    }
}
