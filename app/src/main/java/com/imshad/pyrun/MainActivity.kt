package com.imshad.pyrun

import android.annotation.SuppressLint
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ImageView
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.imshad.pyrun.databinding.ActivityMainBinding
import com.imshad.pyrun.databinding.DialogSettingsBinding
import io.github.rosemoe.sora.event.ContentChangeEvent
import io.github.rosemoe.sora.event.PublishSearchResultEvent
import io.github.rosemoe.sora.event.SelectionChangeEvent
import io.github.rosemoe.sora.text.Content
import io.github.rosemoe.sora.widget.EditorSearcher
import io.github.rosemoe.sora.widget.SelectionMovement
import io.github.rosemoe.sora.widget.subscribeAlways
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private lateinit var prefs: Prefs
    private lateinit var ws: Workspace
    private lateinit var console: Console

    private class Tab(val file: File, val content: Content) {
        var dirty = false
    }

    private val tabs = ArrayList<Tab>()
    private var current = -1
    private val main = Handler(Looper.getMainLooper())
    private var running = false
    private var switching = false
    private val saveRunnable = Runnable { saveAll() }
    private var stopCheck: Runnable? = null

    private val importLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { importUri(it) } }
    private val exportLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("text/x-python")) { uri ->
            uri?.let { exportTo(it) }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)
        prefs = Prefs(this)
        ws = Workspace(this)
        console = Console(b.consoleText, b.consoleScroll)

        setupInsets()
        setupEditor()
        setupKeys()
        setupConsole()
        setupTopBar()
        setupSearch()
        setupDrawer()
        setupBack()

        restoreTabs()
        handleIntent(intent)

        b.subtitle.text = "starting python…"
        PyEngine.start(this)
        PyEngine.whenReady { onPythonReady() }
    }

    // ------------------------------------------------------------------ setup

    private fun setupInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(b.coord) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.updatePadding(left = bars.left, top = bars.top, right = bars.right, bottom = maxOf(bars.bottom, ime.bottom))
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(b.drawerPanel) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updatePadding(top = bars.top, bottom = bars.bottom)
            insets
        }
    }

    private fun setupEditor() {
        EditorSetup.configure(b.editor, this, prefs)
        b.editor.subscribeAlways<ContentChangeEvent> { e ->
            if (switching || e.action == ContentChangeEvent.ACTION_SET_NEW_TEXT) return@subscribeAlways
            val t = tabs.getOrNull(current) ?: return@subscribeAlways
            if (!t.dirty) {
                t.dirty = true
                updateTitle()
                b.tabs.adapter?.notifyItemChanged(current)
            }
            if (prefs.autosave) {
                main.removeCallbacks(saveRunnable)
                main.postDelayed(saveRunnable, 1200)
            }
            updateUndoButtons()
        }
        b.editor.subscribeAlways<SelectionChangeEvent> { updateSubtitle() }
        b.editor.subscribeAlways<PublishSearchResultEvent> { updateSearchCount() }
    }

    private fun setupKeys() {
        val keys = listOf(
            "⇥", "←", "→", "↑", "↓", "#⇄", "(", ")", ":", "=", "\"", "'", "[", "]", "{", "}",
            ".", ",", "_", "#", "+", "-", "*", "/", "<", ">", "!", "%", "&", "|", "@", "\\", "^", "~", ";",
            "⇤", "⇥|"
        )
        val font = EditorSetup.font(this)
        for (k in keys) {
            val tv = LayoutInflater.from(this).inflate(R.layout.item_key, b.keys, false) as TextView
            tv.text = when (k) {
                "⇤" -> "home"
                "⇥|" -> "end"
                "#⇄" -> "# toggle"
                else -> k
            }
            tv.typeface = font
            if (k in setOf("⇥", "←", "→", "↑", "↓", "⇤", "⇥|", "#⇄")) tv.setTextColor(ContextCompat.getColor(this, R.color.lime))
            tv.setOnClickListener { onKey(k) }
            if (k in setOf("←", "→", "↑", "↓")) {
                tv.setOnTouchListener(RepeatListener { onKey(k) })
            }
            b.keys.addView(tv)
        }
    }

    private fun onKey(k: String) {
        val e = b.editor
        when (k) {
            "⇥" -> if (e.cursor.isSelected) e.indentSelection() else e.commitText("    ")
            "←" -> e.moveSelection(SelectionMovement.LEFT)
            "→" -> e.moveSelection(SelectionMovement.RIGHT)
            "↑" -> e.moveSelection(SelectionMovement.UP)
            "↓" -> e.moveSelection(SelectionMovement.DOWN)
            "⇤" -> e.moveSelection(SelectionMovement.LINE_START)
            "⇥|" -> e.moveSelection(SelectionMovement.LINE_END)
            "#⇄" -> toggleComment()
            "(" -> e.insertText("()", 1)
            "[" -> e.insertText("[]", 1)
            "{" -> e.insertText("{}", 1)
            "\"" -> e.insertText("\"\"", 1)
            "'" -> e.insertText("''", 1)
            else -> e.insertText(k, k.length)
        }
    }

    private fun toggleComment() {
        val e = b.editor
        val text = e.text
        val c = e.cursor
        val first = c.leftLine
        var last = c.rightLine
        if (c.isSelected && last > first && c.rightColumn == 0) last--
        val lines = (first..last).map { text.getLineString(it) }
        val nonEmpty = lines.filter { it.isNotBlank() }
        if (nonEmpty.isEmpty()) return
        val allCommented = nonEmpty.all { it.trimStart().startsWith("#") }
        val indent = nonEmpty.minOf { it.length - it.trimStart().length }
        text.beginBatchEdit()
        for ((i, line) in lines.withIndex()) {
            if (line.isBlank()) continue
            val ln = first + i
            if (allCommented) {
                val at = line.indexOf('#')
                val len = if (line.startsWith("# ", at)) 2 else 1
                text.delete(ln, at, ln, at + len)
            } else {
                text.insert(ln, indent, "# ")
            }
        }
        text.endBatchEdit()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    /** Height of the console when it is folded down to its header. */
    private val consoleMin get() = dp(62)
    private var consoleWanted = -1      // the height the user dragged to (px)
    private var consoleFolded = true

    private fun maxConsole(): Int = (b.coord.height - b.coord.paddingTop - b.coord.paddingBottom - dp(56 + 40 + 46 + 80))
        .coerceAtLeast(consoleMin)

    private fun applyConsoleHeight() {
        val target = if (consoleFolded) consoleMin else consoleWanted.coerceIn(consoleMin, maxConsole())
        val lp = b.consoleSheet.layoutParams
        if (lp.height != target) {
            lp.height = target
            b.consoleSheet.layoutParams = lp
        }
        b.consoleToggle.setImageResource(if (consoleFolded) R.drawable.ic_expand_less else R.drawable.ic_expand_more)
    }

    private fun openConsole() {
        if (!consoleFolded) return
        consoleFolded = false
        if (consoleWanted < dp(140)) consoleWanted = (b.coord.height * 0.42f).toInt()
        applyConsoleHeight()
    }

    private fun foldConsole() {
        consoleFolded = true
        applyConsoleHeight()
    }

    private fun toggleConsole() = if (consoleFolded) openConsole() else foldConsole()

    @SuppressLint("ClickableViewAccessibility")
    private fun setupConsole() {
        consoleWanted = prefs.consoleHeight
        consoleFolded = prefs.consoleFolded
        b.coord.post {
            if (consoleWanted < dp(140)) consoleWanted = (b.coord.height * 0.35f).toInt()
            applyConsoleHeight()
        }
        // keep the console inside the screen when the keyboard opens/closes
        b.coord.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (bottom - top != oldBottom - oldTop) b.coord.post { applyConsoleHeight() }
        }
        val slop = android.view.ViewConfiguration.get(this).scaledTouchSlop
        val drag = object : View.OnTouchListener {
            var startY = 0f
            var startH = 0
            var dragging = false
            override fun onTouch(v: View, e: android.view.MotionEvent): Boolean {
                when (e.actionMasked) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        startY = e.rawY; startH = b.consoleSheet.height; dragging = false
                        return true
                    }
                    android.view.MotionEvent.ACTION_MOVE -> {
                        val dy = startY - e.rawY
                        if (!dragging && kotlin.math.abs(dy) > slop) dragging = true
                        if (dragging) {
                            val h = (startH + dy).toInt().coerceIn(consoleMin, maxConsole())
                            consoleFolded = h <= consoleMin + dp(8)
                            if (!consoleFolded) consoleWanted = h
                            val lp = b.consoleSheet.layoutParams
                            lp.height = h
                            b.consoleSheet.layoutParams = lp
                        }
                        return true
                    }
                    android.view.MotionEvent.ACTION_UP -> {
                        if (!dragging) toggleConsole() else applyConsoleHeight()
                        prefs.consoleHeight = consoleWanted
                        prefs.consoleFolded = consoleFolded
                        return true
                    }
                    android.view.MotionEvent.ACTION_CANCEL -> { applyConsoleHeight(); return true }
                }
                return false
            }
        }
        b.consoleGrip.setOnTouchListener(drag)
        b.consoleHeader.setOnTouchListener(drag)
        b.consoleToggle.setOnClickListener { toggleConsole(); prefs.consoleFolded = consoleFolded }
        b.consoleClear.setOnClickListener { console.clear() }
        b.consoleClear.setOnLongClickListener {
            copyText(console.plainText()); true
        }
        b.consoleSend.setOnClickListener { sendInput() }
        b.consoleSend.setOnLongClickListener {
            if (running) {
                console.system("^D (EOF)", Console.COLOR_SYS); PyEngine.feedEof()
            }
            true
        }
        b.consoleInput.setOnEditorActionListener { _, id, _ ->
            if (id == EditorInfo.IME_ACTION_SEND || id == EditorInfo.IME_ACTION_DONE) {
                sendInput(); true
            } else false
        }
        b.fabRun.setOnClickListener { if (running) stopRun() else runCurrent() }
        b.gotoError.setOnClickListener {
            val line = (it.tag as? Int) ?: return@setOnClickListener
            gotoLine(line)
        }
    }

    private fun setupTopBar() {
        b.btnDrawer.setOnClickListener { refreshFiles(); b.drawer.openDrawer(GravityCompat.START) }
        b.btnUndo.setOnClickListener { if (b.editor.canUndo()) b.editor.undo(); updateUndoButtons() }
        b.btnRedo.setOnClickListener { if (b.editor.canRedo()) b.editor.redo(); updateUndoButtons() }
        b.btnSearch.setOnClickListener { toggleSearch(true) }
        b.btnMore.setOnClickListener { showMoreMenu(it) }
        b.titleBox.setOnClickListener { currentTab()?.let { renameDialog(it.file) } }
        b.tabs.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        b.tabs.itemAnimator = null
        b.tabs.adapter = TabAdapter()
    }

    private fun setupSearch() {
        b.searchText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, c: Int, d: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, c: Int, d: Int) {}
            override fun afterTextChanged(s: Editable?) = doSearch()
        })
        b.searchText.setOnEditorActionListener { _, _, _ -> b.editor.searcher.takeIf { it.hasQuery() }?.gotoNext(); true }
        b.searchNext.setOnClickListener { if (b.editor.searcher.hasQuery()) b.editor.searcher.gotoNext() }
        b.searchPrev.setOnClickListener { if (b.editor.searcher.hasQuery()) b.editor.searcher.gotoPrevious() }
        b.searchClose.setOnClickListener { toggleSearch(false) }
        b.replaceOne.setOnClickListener {
            val s = b.editor.searcher
            if (s.hasQuery()) {
                if (s.isMatchedPositionSelected) s.replaceCurrentMatch(b.replaceText.text.toString()) else s.gotoNext()
            }
        }
        b.replaceAll.setOnClickListener {
            val s = b.editor.searcher
            if (s.hasQuery()) s.replaceAll(b.replaceText.text.toString())
        }
    }

    private fun doSearch() {
        val q = b.searchText.text.toString()
        if (q.isEmpty()) {
            b.editor.searcher.stopSearch(); b.searchCount.text = ""; return
        }
        try {
            b.editor.searcher.search(q, EditorSearcher.SearchOptions(true, false))
        } catch (_: Exception) {
        }
    }

    private fun updateSearchCount() {
        val s = b.editor.searcher
        if (!s.hasQuery()) {
            b.searchCount.text = ""; return
        }
        val n = s.matchedPositionCount
        val i = s.currentMatchedPositionIndex
        b.searchCount.text = if (n == 0) "0" else if (i >= 0) "${i + 1}/$n" else "$n"
    }

    private fun toggleSearch(show: Boolean) {
        b.searchPanel.visibility = if (show) View.VISIBLE else View.GONE
        if (show) {
            b.searchText.requestFocus()
            val sel = b.editor.cursor
            if (sel.isSelected && sel.leftLine == sel.rightLine) {
                val t = b.editor.text.subSequence(sel.left, sel.right).toString()
                b.searchText.setText(t); b.searchText.setSelection(t.length)
            }
            showKeyboard(b.searchText)
        } else {
            b.editor.searcher.stopSearch()
            hideKeyboard(b.searchText)
        }
    }

    private fun setupDrawer() {
        b.fileList.layoutManager = LinearLayoutManager(this)
        b.fileList.adapter = FileAdapter()
        b.drawerNew.setOnClickListener { newFileDialog() }
        b.drawerImport.setOnClickListener { importLauncher.launch(arrayOf("*/*")) }
        b.drawerExamples.setOnClickListener { examplesDialog() }
        b.drawerPackages.setOnClickListener {
            b.drawer.closeDrawers(); startActivity(Intent(this, PackagesActivity::class.java))
        }
        b.drawerLearn.setOnClickListener {
            b.drawer.closeDrawers(); startActivity(Intent(this, LearnActivity::class.java))
        }
        b.drawerSettings.setOnClickListener { b.drawer.closeDrawers(); settingsDialog() }
    }

    private fun setupBack() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    b.drawer.isDrawerOpen(GravityCompat.START) -> b.drawer.closeDrawers()
                    b.searchPanel.visibility == View.VISIBLE -> toggleSearch(false)
                    else -> {
                        saveAll()
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                        isEnabled = true
                    }
                }
            }
        })
    }

    private fun onPythonReady() {
        val err = PyEngine.initError
        if (err != null) {
            b.subtitle.text = "python failed to start"
            console.system("Python failed to start:\n$err", Console.COLOR_ERR)
            openConsole()
            return
        }
        updateSubtitle()
        val info = PyEngine.info
        b.drawerInfo.text = "Python ${info?.optString("python")} · ${info?.optString("platform")}"
        b.statusText.text = "ready · python ${info?.optString("python")}"
    }

    // ------------------------------------------------------------------ tabs

    private fun currentTab(): Tab? = tabs.getOrNull(current)

    private fun restoreTabs() {
        if (!prefs.firstRunDone) {
            val welcome = assets.open("examples/welcome.py").bufferedReader().readText()
            val f = File(ws.root, "main.py")
            if (!f.exists()) ws.write(f, welcome)
            prefs.openTabs = listOf("main.py")
            prefs.currentTab = 0
            prefs.firstRunDone = true
        }
        for (rel in prefs.openTabs) {
            val f = ws.file(rel)
            if (f.exists()) tabs.add(Tab(f, Content(ws.read(f))))
        }
        if (tabs.isEmpty()) {
            val f = ws.file("main.py").takeIf { it.exists() } ?: ws.create("main.py", "print(\"hello from PyRun\")\n")
            tabs.add(Tab(f, Content(ws.read(f))))
        }
        switchTo(prefs.currentTab.coerceIn(0, tabs.size - 1))
    }

    private fun persistTabs() {
        prefs.openTabs = tabs.map { ws.rel(it.file) }
        prefs.currentTab = current
    }

    private fun switchTo(index: Int) {
        if (index !in tabs.indices) return
        switching = true
        current = index
        val t = tabs[index]
        b.editor.setText(t.content, true, null)
        switching = false
        updateTitle()
        updateSubtitle()
        updateUndoButtons()
        b.tabs.adapter?.notifyDataSetChanged()
        b.tabs.scrollToPosition(index)
        persistTabs()
        if (b.searchPanel.visibility == View.VISIBLE) doSearch()
    }

    private fun openFile(f: File) {
        val existing = tabs.indexOfFirst { it.file.absolutePath == f.absolutePath }
        if (existing >= 0) {
            switchTo(existing)
        } else {
            tabs.add(Tab(f, Content(ws.read(f))))
            switchTo(tabs.size - 1)
        }
        b.drawer.closeDrawers()
    }

    private fun closeTab(index: Int) {
        val t = tabs.getOrNull(index) ?: return
        saveTab(t)
        tabs.removeAt(index)
        if (tabs.isEmpty()) {
            val f = ws.uniqueName()
            ws.write(f, "")
            tabs.add(Tab(f, Content("")))
        }
        val next = when {
            index < current -> current - 1
            index == current -> index.coerceAtMost(tabs.size - 1)
            else -> current
        }
        current = -1
        switchTo(next.coerceIn(0, tabs.size - 1))
    }

    private fun saveTab(t: Tab) {
        if (!t.dirty && t.file.exists()) return
        try {
            ws.write(t.file, t.content.toString())
            t.dirty = false
        } catch (e: Exception) {
            toast("save failed: ${e.message}")
        }
    }

    private fun saveAll() {
        main.removeCallbacks(saveRunnable)
        var changed = false
        for (t in tabs) if (t.dirty) {
            saveTab(t); changed = true
        }
        if (changed) {
            updateTitle(); b.tabs.adapter?.notifyItemRangeChanged(0, tabs.size)
        }
    }

    private fun updateTitle() {
        val t = currentTab() ?: return
        b.title.text = if (t.dirty) "${t.file.name} ●" else t.file.name
    }

    private fun updateSubtitle() {
        val c = b.editor.cursor
        val py = PyEngine.info?.optString("python")?.let { "py $it" } ?: if (PyEngine.ready) "python error" else "starting…"
        b.subtitle.text = "$py · Ln ${c.leftLine + 1}, Col ${c.leftColumn + 1}"
    }

    private fun updateUndoButtons() {
        b.btnUndo.alpha = if (b.editor.canUndo()) 1f else 0.35f
        b.btnRedo.alpha = if (b.editor.canRedo()) 1f else 0.35f
    }

    private fun gotoLine(line: Int) {
        val e = b.editor
        val l = (line - 1).coerceIn(0, e.text.lineCount - 1)
        e.setSelection(l, e.text.getColumnCount(l))
        e.ensureSelectionVisible()
        e.requestFocus()
    }

    // ------------------------------------------------------------------ running

    private fun runCurrent() {
        if (!PyEngine.ready) {
            toast("python is still starting…"); return
        }
        if (!PyEngine.ok) {
            toast("python failed to start"); return
        }
        val t = currentTab() ?: return
        saveAll()
        saveTab(t)
        val code = t.content.toString()
        if (prefs.clearOnRun) console.clear()
        console.system("▶ ${t.file.name}  ·  ${SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())}", Console.COLOR_VIOLET)
        b.gotoError.visibility = View.GONE
        openConsole()
        setRunning(true)
        val sink = object : PySink {
            override fun onOutput(text: String, isErr: Boolean) = console.write(text, isErr)
            override fun onInputRequest(prompt: String) {
                runOnUiThread { onInputRequested() }
            }

            override fun onImage(path: String) {
                runOnUiThread { console.image(path) }
            }
        }
        val path = t.file.absolutePath
        val dir = t.file.parentFile!!.absolutePath
        Thread(null, {
            val res = try {
                PyEngine.run(code, path, dir, sink)
            } catch (e: Throwable) {
                JSONObject().put("status", -1).put("error", e.toString())
            }
            runOnUiThread { onRunDone(res, t) }
        }, "pyrun-user", 64L * 1024 * 1024).start()
    }

    private fun onRunDone(res: JSONObject, tab: Tab) {
        console.drain()
        setRunning(false)
        stopCheck?.let { main.removeCallbacks(it) }
        val status = res.optInt("status", -1)
        val secs = res.optDouble("elapsed", 0.0)
        res.optString("error").takeIf { it.isNotEmpty() }?.let { console.system(it, Console.COLOR_ERR) }
        val ok = status == 0
        val label = when (status) {
            0 -> "✓ done"
            130 -> "■ stopped"
            else -> "✗ exit $status"
        }
        console.system("$label · ${"%.2f".format(Locale.US, secs)}s", if (ok) Console.COLOR_OK else Console.COLOR_ERR)
        b.statusText.text = "$label · ${"%.2f".format(Locale.US, secs)}s"
        setDot(if (ok) R.color.lime else R.color.pink)
        if (!res.isNull("line") && res.has("line") && currentTab() === tab) {
            val line = res.optInt("line")
            b.gotoError.text = "line $line"
            b.gotoError.tag = line
            b.gotoError.visibility = View.VISIBLE
        }
    }

    private fun setRunning(r: Boolean) {
        running = r
        if (r) {
            b.fabRun.text = "STOP"
            b.fabRun.setIconResource(R.drawable.ic_stop)
            b.fabRun.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.pink))
            b.statusText.text = "running…"
            setDot(R.color.yellow)
            if (prefs.keepAwake) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            b.fabRun.text = "RUN"
            b.fabRun.setIconResource(R.drawable.ic_play)
            b.fabRun.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.lime))
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            b.consoleInput.hint = "stdin · input() goes here"
        }
    }

    private fun setDot(color: Int) {
        b.statusDot.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, color))
    }

    private fun stopRun() {
        b.statusText.text = "stopping…"
        PyEngine.stop()
        val check = Runnable {
            if (running) {
                Snackbar.make(b.coord, "Still running (busy inside native code)", Snackbar.LENGTH_INDEFINITE)
                    .setAction("restart python") { restartPython() }
                    .show()
            }
        }
        stopCheck = check
        main.postDelayed(check, 2500)
    }

    private fun restartPython() {
        saveAll()
        PhoenixActivity.restart(this)
    }

    private fun onInputRequested() {
        console.drain()
        openConsole()
        b.statusText.text = "waiting for input…"
        setDot(R.color.lime)
        b.consoleInput.hint = "type and press send"
        b.consoleInput.requestFocus()
        showKeyboard(b.consoleInput)
    }

    private fun sendInput() {
        val line = b.consoleInput.text.toString()
        if (!running) {
            toast("nothing is running"); return
        }
        b.consoleInput.setText("")
        console.echo(line)
        b.statusText.text = "running…"
        setDot(R.color.yellow)
        PyEngine.feedInput(line)
    }

    // ------------------------------------------------------------------ menus & dialogs

    private fun showMoreMenu(anchor: View) {
        val pm = PopupMenu(this, anchor)
        val m = pm.menu
        m.add(0, 1, 0, "New file")
        m.add(0, 2, 1, "Open from device")
        m.add(0, 3, 2, "Save")
        m.add(0, 4, 3, "Export / save as…")
        m.add(0, 5, 4, "Share code")
        m.add(0, 6, 5, "Rename")
        m.add(0, 7, 6, "Go to line")
        m.add(0, 13, 7, "Learn Python")
        m.add(0, 8, 7, "Examples")
        m.add(0, 9, 8, "Packages (pip)")
        m.add(0, 10, 9, "Settings")
        m.add(0, 11, 10, "Restart Python")
        m.add(0, 12, 11, "About")
        pm.setOnMenuItemClickListener {
            when (it.itemId) {
                1 -> newFileDialog()
                2 -> importLauncher.launch(arrayOf("*/*"))
                3 -> { currentTab()?.let { t -> t.dirty = true; saveTab(t) }; updateTitle(); toast("saved") }
                4 -> currentTab()?.let { t -> exportLauncher.launch(t.file.name) }
                5 -> shareCode()
                6 -> currentTab()?.let { t -> renameDialog(t.file) }
                7 -> gotoLineDialog()
                8 -> examplesDialog()
                9 -> startActivity(Intent(this, PackagesActivity::class.java))
                10 -> settingsDialog()
                11 -> confirm("Restart Python?", "Clears imported modules and stops anything running.") { restartPython() }
                12 -> aboutDialog()
                13 -> startActivity(Intent(this, LearnActivity::class.java))
            }
            true
        }
        pm.show()
    }

    private fun input(title: String, initial: String, hint: String, numeric: Boolean = false, onOk: (String) -> Unit) {
        val et = EditText(this).apply {
            setText(initial)
            setSelection(initial.substringBeforeLast('.').length.coerceAtMost(initial.length))
            this.hint = hint
            typeface = EditorSetup.font(this@MainActivity)
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.cream))
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_field)
            setPadding(36, 28, 36, 28)
            isSingleLine = true
            if (numeric) inputType = InputType.TYPE_CLASS_NUMBER
        }
        val wrap = FrameLayout(this).apply {
            setPadding(60, 20, 60, 0)
            addView(et)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setView(wrap)
            .setPositiveButton("ok") { _, _ -> onOk(et.text.toString().trim()) }
            .setNegativeButton("cancel", null)
            .show()
        et.requestFocus()
        et.postDelayed({ showKeyboard(et) }, 150)
    }

    private fun confirm(title: String, msg: String, onYes: () -> Unit) {
        MaterialAlertDialogBuilder(this).setTitle(title).setMessage(msg)
            .setPositiveButton("yes") { _, _ -> onYes() }
            .setNegativeButton("cancel", null).show()
    }

    private fun newFileDialog() {
        input("New file", ws.uniqueName().name, "name.py") { name ->
            if (name.isNotEmpty()) {
                val f = ws.create(if ('.' in name) name else "$name.py", "")
                openFile(f)
                refreshFiles()
            }
        }
    }

    private fun renameDialog(f: File) {
        input("Rename", f.name, "name.py") { name ->
            if (name.isEmpty() || name == f.name) return@input
            val target = File(f.parentFile, name)
            if (target.exists()) {
                toast("a file with that name exists"); return@input
            }
            val idx = tabs.indexOfFirst { it.file.absolutePath == f.absolutePath }
            if (idx >= 0) saveTab(tabs[idx])
            if (f.renameTo(target)) {
                if (idx >= 0) {
                    val old = tabs[idx]
                    tabs[idx] = Tab(target, old.content).also { it.dirty = old.dirty }
                    if (idx == current) updateTitle()
                    b.tabs.adapter?.notifyDataSetChanged()
                    persistTabs()
                }
                refreshFiles()
            } else toast("rename failed")
        }
    }

    private fun gotoLineDialog() {
        input("Go to line", "", "line number", numeric = true) { s -> s.toIntOrNull()?.let { gotoLine(it) } }
    }

    private fun examplesDialog() {
        val names = (assets.list("examples") ?: emptyArray()).sorted()
        MaterialAlertDialogBuilder(this)
            .setTitle("Examples")
            .setItems(names.toTypedArray()) { _, which ->
                val n = names[which]
                val text = assets.open("examples/$n").bufferedReader().readText()
                val f = File(ws.root, "examples/$n")
                if (!f.exists()) ws.write(f, text)
                openFile(f)
                refreshFiles()
            }
            .show()
    }

    private fun aboutDialog() {
        val info = PyEngine.info
        MaterialAlertDialogBuilder(this)
            .setTitle("PyRun ${BuildConfig.VERSION_NAME}")
            .setMessage(
                "Python ${info?.optString("python") ?: "?"} on ${info?.optString("platform") ?: "?"}\n\n" +
                    "Full CPython with pip. Pure-Python packages install from PyPI (sdists are built on the device). " +
                    "Native packages (numpy, pandas, …) come from Android wheels on PyPI or the Chaquopy repository.\n\n" +
                    "Editor: sora-editor · Runtime: Chaquopy"
            )
            .setPositiveButton("ok", null)
            .show()
    }

    @SuppressLint("SetTextI18n")
    private fun settingsDialog() {
        val d = DialogSettingsBinding.inflate(layoutInflater)
        d.fontSlider.value = prefs.fontSize.coerceIn(9f, 26f)
        d.fontLabel.text = "font size · ${prefs.fontSize.toInt()}"
        d.fontSlider.addOnChangeListener { _, v, _ -> d.fontLabel.text = "font size · ${v.toInt()}" }
        d.swWrap.isChecked = prefs.wordWrap
        d.swLines.isChecked = prefs.lineNumbers
        d.swWhitespace.isChecked = prefs.showWhitespace
        d.swComplete.isChecked = prefs.autocomplete
        d.swSticky.isChecked = prefs.stickyScroll
        d.swClear.isChecked = prefs.clearOnRun
        d.swAutosave.isChecked = prefs.autosave
        d.swAwake.isChecked = prefs.keepAwake
        MaterialAlertDialogBuilder(this)
            .setTitle("Settings")
            .setView(d.root)
            .setPositiveButton("apply") { _, _ ->
                prefs.fontSize = d.fontSlider.value
                prefs.wordWrap = d.swWrap.isChecked
                prefs.lineNumbers = d.swLines.isChecked
                prefs.showWhitespace = d.swWhitespace.isChecked
                prefs.autocomplete = d.swComplete.isChecked
                prefs.stickyScroll = d.swSticky.isChecked
                prefs.clearOnRun = d.swClear.isChecked
                prefs.autosave = d.swAutosave.isChecked
                prefs.keepAwake = d.swAwake.isChecked
                EditorSetup.applyPrefs(b.editor, prefs)
                b.consoleText.textSize = (prefs.fontSize - 1).coerceAtLeast(10f)
            }
            .setNegativeButton("cancel", null)
            .show()
    }

    private fun fileActions(f: File, anchor: View) {
        val pm = PopupMenu(this, anchor, Gravity.END)
        pm.menu.add(0, 1, 0, "Open")
        pm.menu.add(0, 2, 1, "Rename")
        pm.menu.add(0, 3, 2, "Duplicate")
        pm.menu.add(0, 4, 3, "Delete")
        pm.setOnMenuItemClickListener {
            when (it.itemId) {
                1 -> openFile(f)
                2 -> renameDialog(f)
                3 -> {
                    val c = ws.create(f.name, ws.read(f)); refreshFiles(); openFile(c)
                }
                4 -> confirm("Delete ${f.name}?", "This can't be undone.") {
                    val idx = tabs.indexOfFirst { t -> t.file.absolutePath == f.absolutePath }
                    if (idx >= 0) {
                        tabs[idx].dirty = false
                        tabs.removeAt(idx)
                        if (tabs.isEmpty()) {
                            val nf = ws.uniqueName(); ws.write(nf, ""); tabs.add(Tab(nf, Content("")))
                        }
                        current = -1
                        switchTo(0)
                    }
                    f.delete()
                    refreshFiles()
                }
            }
            true
        }
        pm.show()
    }

    // ------------------------------------------------------------------ import / export / intents

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun openLesson(asset: String, reset: Boolean) {
        val f = File(ws.root, asset)
        val idx = tabs.indexOfFirst { it.file.absolutePath == f.absolutePath }
        if (reset || !f.exists()) {
            val text = assets.open(asset).bufferedReader().use { it.readText() }
            if (idx >= 0) {
                tabs[idx].dirty = false
                tabs.removeAt(idx)
                if (idx < current) current--
                if (current >= tabs.size) current = tabs.size - 1
            }
            ws.write(f, text)
        }
        openFile(f)
        refreshFiles()
    }

    private fun handleIntent(intent: Intent?) {
        intent ?: return
        intent.getStringExtra(EXTRA_LESSON)?.let { asset ->
            openLesson(asset, intent.getBooleanExtra(EXTRA_RESET, false))
            intent.removeExtra(EXTRA_LESSON)
            return
        }
        when (intent.action) {
            Intent.ACTION_VIEW, Intent.ACTION_EDIT -> intent.data?.let { importUri(it) }
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)?.let { text ->
                val f = ws.create("shared.py", text)
                openFile(f)
            }
        }
        intent.action = null
    }

    private fun importUri(uri: Uri) {
        try {
            var name = "imported.py"
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0)?.let { name = it }
            }
            val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
            val f = ws.create(name, text)
            openFile(f)
            refreshFiles()
            toast("imported ${f.name}")
        } catch (e: Exception) {
            toast("import failed: ${e.message}")
        }
    }

    private fun exportTo(uri: Uri) {
        val t = currentTab() ?: return
        try {
            contentResolver.openOutputStream(uri, "wt")?.use { it.write(t.content.toString().toByteArray()) }
            toast("exported")
        } catch (e: Exception) {
            toast("export failed: ${e.message}")
        }
    }

    private fun shareCode() {
        val t = currentTab() ?: return
        val i = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, t.file.name)
            .putExtra(Intent.EXTRA_TEXT, t.content.toString())
        startActivity(Intent.createChooser(i, "Share ${t.file.name}"))
    }

    private fun copyText(s: String) {
        val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("console", s))
        toast("console copied")
    }

    // ------------------------------------------------------------------ lifecycle

    override fun onPause() {
        super.onPause()
        saveAll()
        persistTabs()
    }

    override fun onResume() {
        super.onResume()
        if (::console.isInitialized) b.consoleText.textSize = (prefs.fontSize - 1).coerceAtLeast(10f)
    }

    override fun onDestroy() {
        super.onDestroy()
        b.editor.release()
    }

    // ------------------------------------------------------------------ helpers

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun showKeyboard(v: View) {
        v.requestFocus()
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(v, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun hideKeyboard(v: View) {
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(v.windowToken, 0)
    }

    private fun refreshFiles() {
        (b.fileList.adapter as FileAdapter).reload()
    }

    // ------------------------------------------------------------------ adapters

    private inner class TabAdapter : RecyclerView.Adapter<TabAdapter.VH>() {
        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val name: TextView = v.findViewById(R.id.tab_name)
            val close: ImageView = v.findViewById(R.id.tab_close)
            val dot: View = v.findViewById(R.id.tab_dot)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            VH(LayoutInflater.from(parent.context).inflate(R.layout.item_tab, parent, false))

        override fun getItemCount() = tabs.size

        override fun onBindViewHolder(h: VH, position: Int) {
            val t = tabs[position]
            if (h.name.text.toString() != t.file.name) h.name.text = t.file.name
            h.dot.visibility = if (t.dirty) View.VISIBLE else View.INVISIBLE
            val sel = position == current
            h.itemView.isSelected = sel
            h.name.setTextColor(ContextCompat.getColor(this@MainActivity, if (sel) R.color.lime else R.color.cream))
            h.itemView.setOnClickListener { h.bindingAdapterPosition.takeIf { it >= 0 }?.let { switchTo(it) } }
            h.close.setOnClickListener { h.bindingAdapterPosition.takeIf { it >= 0 }?.let { closeTab(it) } }
            h.itemView.setOnLongClickListener {
                fileActions(t.file, it); true
            }
        }
    }

    private inner class FileAdapter : RecyclerView.Adapter<FileAdapter.VH>() {
        var files: List<File> = emptyList()
        private val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.US)

        fun reload() {
            files = ws.list()
            notifyDataSetChanged()
        }

        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val name: TextView = v.findViewById(R.id.file_name)
            val meta: TextView = v.findViewById(R.id.file_meta)
            val icon: ImageView = v.findViewById(R.id.file_icon)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            VH(LayoutInflater.from(parent.context).inflate(R.layout.item_file, parent, false))

        override fun getItemCount() = files.size

        override fun onBindViewHolder(h: VH, position: Int) {
            val f = files[position]
            h.name.text = ws.rel(f)
            h.meta.text = "${fmt.format(Date(f.lastModified()))} · ${f.length()} B"
            h.icon.setColorFilter(
                ContextCompat.getColor(this@MainActivity, if (f.extension == "py") R.color.lime else R.color.violet)
            )
            h.itemView.setOnClickListener { openFile(f) }
            h.itemView.setOnLongClickListener { fileActions(f, it); true }
        }
    }

    companion object {
        const val EXTRA_LESSON = "lesson"
        const val EXTRA_RESET = "reset"
    }
}
